package com.akadi.studenthub.data

import java.time.temporal.TemporalAdjusters
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/** Server `work_items.item_type`. Exams and quizzes are events; tasks and deadlines are to-dos. */
enum class WorkType(val column: String, val label: String) {
    Task("task", "Task"),
    Deadline("deadline", "Deadline"),
    Exam("exam", "Exam"),
    Quiz("quiz", "Quiz");

    val isEvent get() = this == Exam || this == Quiz
}

data class WorkItem(
    val id: String,
    val type: WorkType,
    val title: String,
    val subjectId: String? = null,
    /** Date-only entries keep [dueDate]; timed entries keep [dueAt] (business rule 7). */
    val dueDate: LocalDate? = null,
    val dueAt: Instant? = null,
    val completedAt: Instant? = null,
) {
    val done get() = completedAt != null

    /** Sort key: date-only entries count from the start of their day. */
    fun dueInstant(zone: ZoneId): Instant = dueAt ?: dueDate!!.atStartOfDay(zone).toInstant()

    fun dueDay(zone: ZoneId): LocalDate = dueAt?.atZone(zone)?.toLocalDate() ?: dueDate!!

    /**
     * Exams and quizzes can't be ticked before they happen. Date-only events follow the
     * server's check (`due_date <= completed_at` in UTC, specs baseline D12).
     */
    fun canComplete(now: Instant): Boolean = when {
        !type.isEvent -> true
        dueAt != null -> !dueAt.isAfter(now)
        else -> !dueDate!!.isAfter(now.atOffset(ZoneOffset.UTC).toLocalDate())
    }
}

/** What the add sheet saves. */
data class WorkInput(
    val type: WorkType,
    val title: String,
    val subjectId: String?,
    val dueDate: LocalDate,
    /** Minutes after midnight, local time; null for a date-only entry. */
    val dueMinutes: Int? = null,
)

const val TITLE_MAX = 200

/** An exam or quiz left without a name takes its subject's name. */
fun WorkInput.named(subject: String?): WorkInput =
    if (type.isEvent && title.isBlank() && subject != null) copy(title = subject) else this

fun WorkInput.titleError(): String? = when {
    title.isBlank() && type.isEvent -> "Name the ${type.label.lowercase()} or pick its subject."
    title.isBlank() -> "Say what's due."
    title.trim().length > TITLE_MAX -> "Keep it under $TITLE_MAX characters."
    else -> null
}

/** The last day of [today]'s calendar week, for a week that starts on [firstDay] (Sunday in the Philippines). */
fun endOfWeek(today: LocalDate, firstDay: DayOfWeek): LocalDate =
    today.with(TemporalAdjusters.nextOrSame(firstDay.minus(1)))
