package com.akadi.studenthub.data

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
