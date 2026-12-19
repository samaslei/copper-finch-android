package com.akadi.studenthub.data

import java.time.format.DateTimeFormatter
import java.time.LocalDate
import com.akadi.studenthub.grading.GradingEngine
import com.akadi.studenthub.grading.GwaResult
import com.akadi.studenthub.grading.GwaSubject
import com.akadi.studenthub.grading.PeriodGrade
import com.akadi.studenthub.grading.Standing
import com.akadi.studenthub.grading.Semester
import com.akadi.studenthub.grading.TermKey
import com.akadi.studenthub.grading.Weights
import com.akadi.studenthub.ui.shapes.SubjectShape
import java.math.BigDecimal
import java.util.Locale

data class Subject(
    val id: String,
    val name: String,
    val code: String,
    val units: Int,
    val shape: SubjectShape,
    val midterm: PeriodGrade? = null,
    val final: PeriodGrade? = null,
    val weights: Weights = Weights.DEFAULT,
    val dropped: Boolean = false,
) {
    val result get() = GradingEngine.subjectGrade(midterm, final, weights)
    val standing: Standing get() = GradingEngine.standing(midterm, final, weights)

    /** The one bucket the UI files a subject under. */
    val status: SubjectState
        get() = when {
            dropped -> SubjectState.Dropped
            midterm == PeriodGrade.Inc || final == PeriodGrade.Inc -> SubjectState.Inc
            result.finalGrade != null -> SubjectState.Graded
            midterm != null -> SubjectState.MidtermOnly
            else -> SubjectState.Ungraded
        }

    /** Needs attention: only a midterm, an INC, or failing. Home counts these; Subjects lists them first. */
    val toWatch: Boolean
        get() = !dropped && (status == SubjectState.MidtermOnly || status == SubjectState.Inc || standing is Standing.Failing)

    fun toGwaSubject() = GwaSubject(
        units = BigDecimal(units),
        finalGrade = result.finalGrade,
        isDropped = dropped,
        isIncPending = status == SubjectState.Inc,
    )
}

enum class SubjectState { Graded, MidtermOnly, Ungraded, Inc, Dropped }

data class Term(
    val id: String,
    val key: TermKey,
    val label: String,
    val subjects: List<Subject>,
    val archived: Boolean,
    val isCurrent: Boolean = false,
    val startsOn: LocalDate? = null,
    val endsOn: LocalDate? = null,
) {
    val gwa: GwaResult get() = GradingEngine.gwa(subjects.map { it.toGwaSubject() })
}

/** GWA over every term, the "All terms" figure on Home. */
fun cumulativeGwa(terms: List<Term>): GwaResult =
    GradingEngine.gwa(terms.flatMap { t -> t.subjects.map { it.toGwaSubject() } })

/** Display name for a new term, e.g. "1st Sem 2026–27". */
fun TermKey.label(): String {
    val years = String.format(Locale.ROOT, "%d–%02d", startYear, (startYear + 1) % 100)
    return when (semester) {
        Semester.FIRST -> "1st Sem $years"
        Semester.SECOND -> "2nd Sem $years"
        Semester.MIDYEAR -> "Midyear $years"
    }
}

/** How far through its dates a term is. [percent] is 0 before it starts and 100 once it has ended. */
data class TermProgress(val percent: Int, val note: String)

/** Null until the term has both dates. */
fun termProgress(startsOn: LocalDate?, endsOn: LocalDate?, today: LocalDate, locale: Locale = Locale.getDefault()): TermProgress? {
    if (startsOn == null || endsOn == null || endsOn < startsOn) return null
    val day = DateTimeFormatter.ofPattern("MMM d", locale)
    val total = endsOn.toEpochDay() - startsOn.toEpochDay() + 1
    val gone = today.toEpochDay() - startsOn.toEpochDay()
    return when {
        gone < 0 -> TermProgress(0, "Starts ${day.format(startsOn)}")
        gone >= total -> TermProgress(100, "Ended ${day.format(endsOn)}")
        else -> TermProgress((gone * 100 / total).toInt(), "Week ${gone / 7 + 1} of ${(total + 6) / 7} · ends ${day.format(endsOn)}")
    }
}

/** Why these dates can't be saved, or null. Either may be empty; the end can't come first. */
fun termDatesError(startsOn: LocalDate?, endsOn: LocalDate?): String? =
    if (startsOn != null && endsOn != null && endsOn < startsOn) "The end date can't be before the start date." else null

/** "Aug 12 – Dec 20, 2026", "Starts Aug 12, 2026", or null when neither date is set. */
fun termDatesLabel(startsOn: LocalDate?, endsOn: LocalDate?, locale: Locale = Locale.getDefault()): String? {
    val full = DateTimeFormatter.ofPattern("MMM d, yyyy", locale)
    return when {
        startsOn != null && endsOn != null -> {
            val first = if (startsOn.year == endsOn.year) DateTimeFormatter.ofPattern("MMM d", locale).format(startsOn) else full.format(startsOn)
            "$first – ${full.format(endsOn)}"
        }
        startsOn != null -> "Starts ${full.format(startsOn)}"
        endsOn != null -> "Ends ${full.format(endsOn)}"
        else -> null
    }
}
