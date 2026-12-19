package com.akadi.studenthub.data.local

import com.akadi.studenthub.data.daysFromColumn

import com.akadi.studenthub.data.ClassTime

import com.akadi.studenthub.data.Subject
import com.akadi.studenthub.data.Term
import com.akadi.studenthub.data.WorkItem
import com.akadi.studenthub.data.FocusMode
import com.akadi.studenthub.data.FocusSession
import com.akadi.studenthub.data.WorkType
import com.akadi.studenthub.grading.PeriodGrade
import com.akadi.studenthub.grading.Semester
import com.akadi.studenthub.grading.TermKey
import com.akadi.studenthub.grading.Weights
import com.akadi.studenthub.ui.shapes.SubjectShape
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate

/*
 * Row <-> app model rules, following the server's subject_grades columns:
 *  - grade_status is `completed` once both periods have a grade, otherwise
 *    `in_progress` (so the server's "counts toward GWA" agrees with the app, D6).
 *  - INC is `grade_status = inc` with the INC period's grade left null; the
 *    released grade goes in `inc_resolved_grade` and replaces only that period (D5).
 *  - DRP keeps any grades entered, an INC included, and stamps `drp_at`.
 */

private val HUNDRED = BigDecimal(100)

internal fun String.toGrade(): PeriodGrade.Value = PeriodGrade.Value(BigDecimal(this).setScale(2))

internal fun BigDecimal.gradeColumn(): String = setScale(2, RoundingMode.HALF_UP).toPlainString()

internal fun Weights.toColumns(): Pair<String, String> =
    midterm.divide(HUNDRED).setScale(4).toPlainString() to final.divide(HUNDRED).setScale(4).toPlainString()

internal fun weightsOf(midterm: String?, final: String?): Weights =
    if (midterm == null || final == null) {
        Weights.DEFAULT
    } else {
        Weights(
            BigDecimal(midterm).multiply(HUNDRED).setScale(2, RoundingMode.HALF_UP),
            BigDecimal(final).multiply(HUNDRED).setScale(2, RoundingMode.HALF_UP),
        )
    }

fun SubjectWithGrades.toSubject(): Subject {
    val row = grade
    var midterm: PeriodGrade? = row?.midtermGrade?.toGrade()
    var final: PeriodGrade? = row?.finalGrade?.toGrade()
    if (row?.gradeStatus == SubjectGradeEntity.INC || row?.gradeStatus == SubjectGradeEntity.DRP && row.incPeriod != null) {
        val period: PeriodGrade = row.incResolvedGrade?.toGrade() ?: PeriodGrade.Inc
        when (row.incPeriod) {
            SubjectGradeEntity.PERIOD_MIDTERM -> midterm = period
            else -> final = period
        }
    }
    return Subject(
        id = subject.subjectUuid,
        name = subject.name,
        code = subject.code.orEmpty(),
        units = BigDecimal(subject.units).toInt(),
        shape = SubjectShape.entries.firstOrNull { it.name == subject.shape } ?: SubjectShape.Cookie,
        midterm = midterm,
        final = final,
        weights = weightsOf(row?.midtermWeight, row?.finalWeight),
        dropped = row?.gradeStatus == SubjectGradeEntity.DRP,
    )
}

fun TermWithSubjects.toTerm(): Term {
    val key = TermKey(
        term.schoolYearStart ?: 0,
        term.semester?.let { s -> Semester.entries.firstOrNull { it.name == s } } ?: Semester.FIRST,
    )
    return Term(
        id = term.termUuid,
        key = key,
        startsOn = term.startsOn?.let(LocalDate::parse),
        endsOn = term.endsOn?.let(LocalDate::parse),
        label = term.name,
        subjects = subjects
            .filter { it.subject.archivedAt == null }
            .sortedBy { it.subject.position }
            .map { it.toSubject() },
        archived = term.state == TermEntity.STATE_ARCHIVED,
        isCurrent = term.isCurrent,
    )
}

/**
 * The grade row for [subject] after an edit. [previous] keeps identity, creation
 * time and an already resolved INC; [now] stamps `updated_at`.
 */
fun Subject.toGradeEntity(previous: SubjectGradeEntity?, gradeUuid: String, now: String): SubjectGradeEntity {
    val (mw, fw) = weights.toColumns()
    val resolvedInc = previous?.takeIf { it.incPeriod != null && it.incResolvedGrade != null }
    val incPeriod = when {
        midterm == PeriodGrade.Inc -> SubjectGradeEntity.PERIOD_MIDTERM
        final == PeriodGrade.Inc -> SubjectGradeEntity.PERIOD_FINAL
        else -> resolvedInc?.incPeriod
    }
    fun column(period: String, value: PeriodGrade?): String? =
        if (incPeriod == period) null else (value as? PeriodGrade.Value)?.grade?.gradeColumn()

    val midtermColumn = column(SubjectGradeEntity.PERIOD_MIDTERM, midterm)
    val finalColumn = column(SubjectGradeEntity.PERIOD_FINAL, final)
    val resolvedGrade = if (incPeriod != null && resolvedInc != null) {
        val value = if (incPeriod == SubjectGradeEntity.PERIOD_MIDTERM) midterm else final
        (value as? PeriodGrade.Value)?.grade?.gradeColumn()
    } else {
        null
    }
    val status = when {
        dropped -> SubjectGradeEntity.DRP
        incPeriod != null -> SubjectGradeEntity.INC
        midtermColumn != null && finalColumn != null -> SubjectGradeEntity.COMPLETED
        else -> SubjectGradeEntity.IN_PROGRESS
    }
    return SubjectGradeEntity(
        gradeUuid = previous?.gradeUuid ?: gradeUuid,
        subjectUuid = id,
        gradeStatus = status,
        midtermGrade = midtermColumn,
        finalGrade = finalColumn,
        midtermWeight = mw,
        finalWeight = fw,
        // kept while dropped, so undoing the drop brings the INC back
        incPeriod = incPeriod,
        incResolvedAt = if (resolvedGrade != null) resolvedInc?.incResolvedAt ?: now else null,
        incResolvedGrade = resolvedGrade,
        drpAt = if (dropped) previous?.drpAt ?: now else null,
        createdAt = previous?.createdAt ?: now,
        updatedAt = now,
        archivedAt = null,
    )
}

fun ClassTimeEntity.toClassTime() = ClassTime(
    id = classUuid,
    subjectId = subjectUuid,
    days = daysFromColumn(days),
    startMinute = startMinute,
    lengthMinutes = lengthMinutes,
    room = room.orEmpty(),
    remindMinutes = remindMinutes,
)

fun WorkItemEntity.toWorkItem() = WorkItem(
    id = workUuid,
    type = WorkType.entries.firstOrNull { it.column == itemType } ?: WorkType.Task,
    title = title,
    subjectId = subjectUuid,
    dueDate = dueDate?.let(LocalDate::parse),
    dueAt = dueAt?.let(Instant::parse),
    completedAt = completedAt?.let(Instant::parse),
    endDate = endDate?.let(LocalDate::parse),
    lengthMinutes = lengthMinutes,
)

/** Server status for a type: events are `scheduled`, to-dos `pending`, either `completed`. */
fun workStatus(type: WorkType, done: Boolean) = when {
    done -> "completed"
    type.isEvent -> "scheduled"
    else -> "pending"
}

fun FocusSessionEntity.toFocusSession() = FocusSession(
    id = sessionUuid,
    mode = FocusMode.entries.firstOrNull { it.column == mode } ?: FocusMode.Stopwatch,
    subjectId = subjectUuid,
    workSeconds = workSeconds,
    breakSeconds = breakSeconds,
    bankedSeconds = elapsedSeconds,
    startedAt = Instant.parse(startedAt),
    resumedAt = resumedAt?.let(Instant::parse),
    endedAt = endedAt?.let(Instant::parse),
)
