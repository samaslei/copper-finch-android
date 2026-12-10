package com.akadi.studenthub.grading

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Offline (guest) grading engine for the Philippine 1.00–5.00 scale.
 *
 * Ported from the Python engine in samaslei/Akadi-student-hub
 * (backend/app/services/grading.py) and verified against the shared grading
 * vectors in src/test/resources/grading-vectors. Any rule change must update
 * the vectors first so the API and the app stay in agreement.
 *
 * All values are [BigDecimal] with two decimals; rounding is half-up.
 */
object GradingEngine {

    val GRADE_1_00: BigDecimal = BigDecimal("1.00")
    val GRADE_3_00: BigDecimal = BigDecimal("3.00")
    val GRADE_5_00: BigDecimal = BigDecimal("5.00")
    private val STEP = BigDecimal("0.01")

    /** Quarter marks from best to the lowest pass; used for "next milestone". */
    val MILESTONES: List<BigDecimal> =
        listOf("1.00", "1.25", "1.50", "1.75", "2.00", "2.25", "2.50", "2.75", "3.00").map(::BigDecimal)

    fun roundHalfUp(value: BigDecimal, places: Int = 2): BigDecimal =
        value.setScale(places, RoundingMode.HALF_UP)

    /** Weighted subject grade: round_half_up(mid × w_mid + fin × w_fin). */
    private fun weighted(midterm: BigDecimal, final: BigDecimal, weights: Weights): BigDecimal =
        roundHalfUp(midterm * weights.midtermFraction + final * weights.finalFraction)

    /** Next better quarter mark strictly below [grade] (2.37 → 2.25); null at 1.00. */
    fun nextMilestoneUp(grade: BigDecimal): BigDecimal? = MILESTONES.filter { it < grade }.maxOrNull()

    fun subjectGrade(
        midterm: PeriodGrade?,
        final: PeriodGrade?,
        weights: Weights = Weights.DEFAULT,
        passingGrade: BigDecimal = GRADE_3_00,
        lapse: IncLapse = IncLapse.Disabled,
    ): SubjectGradeResult {
        if (midterm == PeriodGrade.Inc || final == PeriodGrade.Inc) {
            return if (lapse.applies) {
                SubjectGradeResult(GRADE_5_00, false, SubjectStatus.LAPSED_INC, isInc = true, isLapsed = true)
            } else {
                SubjectGradeResult(null, null, SubjectStatus.PENDING_INC, isInc = true, isLapsed = false)
            }
        }
        val mid = (midterm as? PeriodGrade.Value)?.grade
        val fin = (final as? PeriodGrade.Value)?.grade
        return when {
            mid != null && fin != null -> {
                val grade = weighted(mid, fin, weights)
                SubjectGradeResult(grade, grade <= passingGrade, SubjectStatus.GRADED, isInc = false, isLapsed = false)
            }
            mid != null -> SubjectGradeResult(null, null, SubjectStatus.MIDTERM_ONLY, isInc = false, isLapsed = false)
            else -> SubjectGradeResult(null, null, SubjectStatus.UNGRADED, isInc = false, isLapsed = false)
        }
    }

    /**
     * The largest two-decimal final-term grade g in 1.00–3.00 such that the
     * rounded subject grade is at or better than [target].
     */
    fun neededFinalGrade(
        midterm: BigDecimal,
        target: BigDecimal,
        weights: Weights = Weights.DEFAULT,
        passingGrade: BigDecimal = GRADE_3_00,
    ): NeededGradeResult {
        if (weighted(midterm, GRADE_1_00, weights) > target) {
            return NeededGradeResult(null, NeededStatus.NOT_REACHABLE)
        }
        if (weighted(midterm, GRADE_3_00, weights) <= target && target >= passingGrade) {
            return NeededGradeResult(GRADE_3_00, NeededStatus.ANY_PASSING_GRADE)
        }
        var g = GRADE_3_00
        while (g >= GRADE_1_00) {
            if (weighted(midterm, g, weights) <= target) return NeededGradeResult(g, NeededStatus.REACHABLE)
            g -= STEP
        }
        return NeededGradeResult(null, NeededStatus.NOT_REACHABLE)
    }

    /**
     * GWA = round_half_up(Σ(grade × units) / Σ(units)) over graded subjects.
     * Dropped, pending-INC and ungraded subjects are excluded; a lapsed INC
     * counts as 5.00.
     */
    fun gwa(subjects: List<GwaSubject>): GwaResult {
        var totalUnits = BigDecimal.ZERO
        var gradedUnits = BigDecimal.ZERO
        var weightedSum = BigDecimal.ZERO
        for (s in subjects) {
            totalUnits += s.units
            val grade = s.finalGrade
            if (s.isDropped || s.isIncPending || grade == null) continue
            gradedUnits += s.units
            weightedSum += grade * s.units
        }
        val gwa = if (gradedUnits.signum() == 0) null else weightedSum.divide(gradedUnits, 2, RoundingMode.HALF_UP)
        return GwaResult(gwa, roundHalfUp(totalUnits), roundHalfUp(gradedUnits))
    }

    /** The "where do I stand / what do I need" card for one subject. */
    fun standing(
        midterm: PeriodGrade?,
        final: PeriodGrade?,
        weights: Weights = Weights.DEFAULT,
        passingGrade: BigDecimal = GRADE_3_00,
        lapse: IncLapse = IncLapse.Disabled,
    ): Standing {
        if (midterm == PeriodGrade.Inc || final == PeriodGrade.Inc) {
            return if (lapse.applies) Standing.IncLapsed else Standing.IncCurrent
        }
        val mid = (midterm as? PeriodGrade.Value)?.grade
        val fin = (final as? PeriodGrade.Value)?.grade
        return when {
            mid != null && fin != null -> standingFor(weighted(mid, fin, weights), passingGrade)
            mid != null -> midtermOnlyStanding(mid, weights, passingGrade)
            else -> Standing.Ungraded
        }
    }

    /** Standing once the subject grade is known. */
    fun standingFor(current: BigDecimal, passingGrade: BigDecimal = GRADE_3_00): Standing =
        if (current <= passingGrade) {
            val next = nextMilestoneUp(current)
            Standing.Passing(current, next, next?.let { roundHalfUp(current - it) })
        } else {
            Standing.Failing(current, roundHalfUp(current - passingGrade))
        }

    private fun midtermOnlyStanding(midterm: BigDecimal, weights: Weights, passingGrade: BigDecimal): Standing {
        val toPass = neededFinalGrade(midterm, passingGrade, weights, passingGrade)
        val next = nextMilestoneUp(midterm)
        val forNext = next?.let { neededFinalGrade(midterm, it, weights, passingGrade).releasable }
        return Standing.MidtermOnly(midterm, toPass, next, forNext)
    }

    /** Term order: academic year, then 1st < 2nd < Midyear. */
    fun isLaterTerm(a: TermKey, b: TermKey): Boolean = b > a

    /** Whether any non-deleted term is later than [term]; the INC lapse trigger. */
    fun hasLaterActiveTerm(term: TermKey, allTerms: List<TermRef>): Boolean =
        allTerms.any { !it.isDeleted && isLaterTerm(term, it.key) }
}

/** A midterm or final-term entry: a numeric grade or INC. Null means not entered. */
sealed interface PeriodGrade {
    data class Value(val grade: BigDecimal) : PeriodGrade {
        init {
            require(grade >= GradingEngine.GRADE_1_00 && grade <= GradingEngine.GRADE_5_00) {
                "Grade must be between 1.00 and 5.00"
            }
        }
    }

    data object Inc : PeriodGrade
}

/** Midterm/final weights in percent (0–100), summing to exactly 100. */
data class Weights(val midterm: BigDecimal, val final: BigDecimal) {
    init {
        require(midterm.signum() >= 0 && final.signum() >= 0) { "Weights must be between 0 and 100 percent" }
        require((midterm + final).compareTo(HUNDRED) == 0) { "Midterm and final weights must equal 100" }
    }

    internal val midtermFraction: BigDecimal get() = midterm.divide(HUNDRED)
    internal val finalFraction: BigDecimal get() = final.divide(HUNDRED)

    companion object {
        private val HUNDRED = BigDecimal(100)

        /** PH_STANDARD_1_5 setup in copper-finch-specs db-schema v1.0.0. */
        val DEFAULT = Weights(BigDecimal("40.00"), BigDecimal("60.00"))
    }
}

/**
 * Whether an INC lapses to 5.00. Lapsing stays off in the app until the specs
 * define the trigger, student notice and correction path (business logic
 * v1.1, rule 6). [Enabled] only lapses when a later active term exists.
 */
sealed interface IncLapse {
    val applies: Boolean

    data object Disabled : IncLapse {
        override val applies = false
    }

    data class Enabled(val hasLaterTerm: Boolean) : IncLapse {
        override val applies get() = hasLaterTerm
    }
}

enum class SubjectStatus { GRADED, MIDTERM_ONLY, UNGRADED, PENDING_INC, LAPSED_INC }

data class SubjectGradeResult(
    val finalGrade: BigDecimal?,
    val isPassing: Boolean?,
    val status: SubjectStatus,
    val isInc: Boolean,
    val isLapsed: Boolean,
)

enum class NeededStatus { REACHABLE, ANY_PASSING_GRADE, NOT_REACHABLE }

data class NeededGradeResult(val neededGrade: BigDecimal?, val status: NeededStatus) {
    /**
     * The worst grade a teacher can release (a quarter mark) that still meets the target;
     * [neededGrade] stays as the exact basis. Mirrors the API's `requiredGrade` (baseline D7).
     */
    val releasable: BigDecimal? get() = neededGrade?.let { n -> GradingEngine.MILESTONES.lastOrNull { it <= n } }
}

data class GwaSubject(
    val units: BigDecimal,
    val finalGrade: BigDecimal?,
    val isDropped: Boolean = false,
    val isIncPending: Boolean = false,
)

data class GwaResult(val gwa: BigDecimal?, val totalUnits: BigDecimal, val gradedUnits: BigDecimal)

sealed interface Standing {
    /** Whether the student may resolve an INC with the released grade. */
    val resolveAllowed: Boolean get() = false

    data object Ungraded : Standing
    data object IncCurrent : Standing
    data object IncLapsed : Standing {
        override val resolveAllowed = true
    }

    data class Passing(val current: BigDecimal, val nextMilestone: BigDecimal?, val gapToMilestone: BigDecimal?) : Standing
    data class Failing(val current: BigDecimal, val gapToPassing: BigDecimal) : Standing
    data class MidtermOnly(
        val midterm: BigDecimal,
        val toPass: NeededGradeResult,
        val nextMilestone: BigDecimal?,
        val neededForNextMilestone: BigDecimal?,
    ) : Standing
}

enum class Semester { FIRST, SECOND, MIDYEAR }

/** Orders terms by starting academic year, then semester. */
data class TermKey(val startYear: Int, val semester: Semester) : Comparable<TermKey> {
    override fun compareTo(other: TermKey): Int =
        compareValuesBy(this, other, TermKey::startYear, TermKey::semester)
}

data class TermRef(val key: TermKey, val isDeleted: Boolean)
