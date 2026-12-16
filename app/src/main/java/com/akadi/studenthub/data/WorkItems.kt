package com.akadi.studenthub.data

import java.time.temporal.TemporalAdjusters
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/** Server `work_items.item_type`. Exams and quizzes are events; tasks and deadlines are to-dos. */
enum class WorkType(val column: String, val label: String, val plural: String) {
    Task("task", "To-do", "To-dos"),
    Deadline("deadline", "Assignment", "Assignments"),
    Exam("exam", "Exam", "Exams"),
    Quiz("quiz", "Quiz", "Quizzes");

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
    /** Last day of a to-do or assignment that runs over several days in a row; kept on this phone only for now. */
    val endDate: LocalDate? = null,
    /** How long a timed to-do runs, in minutes; null when no end time was set. Kept on this phone only for now. */
    val lengthMinutes: Int? = null,
) {
    val done get() = completedAt != null

    /** Sort key: date-only entries count from the start of their day. */
    fun dueInstant(zone: ZoneId): Instant = dueAt ?: dueDate!!.atStartOfDay(zone).toInstant()

    fun dueDay(zone: ZoneId): LocalDate = dueAt?.atZone(zone)?.toLocalDate() ?: dueDate!!

    /** The last day it's on; the due day unless it runs over several days (an end before the start is ignored). */
    fun lastDay(zone: ZoneId): LocalDate = endDate?.takeIf { it > dueDay(zone) } ?: dueDay(zone)

    fun covers(day: LocalDate, zone: ZoneId) = day >= dueDay(zone) && day <= lastDay(zone)

    /** For a timed entry, its time on the last day: when an assignment over several days falls due. */
    fun lastDueAt(zone: ZoneId): Instant? = dueAt?.atZone(zone)?.with(lastDay(zone))?.toInstant()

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

private val SECTION_ORDER = listOf(WorkType.Exam, WorkType.Quiz, WorkType.Deadline, WorkType.Task)

/** The list's non-empty sections, one per type. Done to-dos sink to the end of theirs. */
fun workSections(items: List<WorkItem>): List<Pair<WorkType, List<WorkItem>>> =
    SECTION_ORDER.map { type -> type to items.filter { it.type == type }.sortedBy { it.done && !type.isEvent } }
        .filter { it.second.isNotEmpty() }

/** What the add sheet saves. */
data class WorkInput(
    val type: WorkType,
    val title: String,
    val subjectId: String?,
    val dueDate: LocalDate,
    /** Minutes after midnight, local time; null for a date-only entry. */
    val dueMinutes: Int? = null,
    /** Last day of a to-do or assignment over several days in a row; null for one day. */
    val endDate: LocalDate? = null,
    /** For a timed to-do: minutes until it ends; null for no end time. */
    val lengthMinutes: Int? = null,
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
