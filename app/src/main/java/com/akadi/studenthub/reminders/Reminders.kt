package com.akadi.studenthub.reminders

import com.akadi.studenthub.data.AkadiState
import com.akadi.studenthub.data.ClassTime
import com.akadi.studenthub.data.DAY_MINUTES
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/** The heads-up for one class meeting: when to show it and when the class starts. */
data class Reminder(val classTime: ClassTime, val at: Instant, val starts: ZonedDateTime)

/** What reminders are worked out from: the current term's classes, their subject labels and the term's dates. */
data class ReminderPlan(
    val classes: List<ClassTime>,
    val labels: Map<String, String>,
    val firstDay: LocalDate? = null,
    val lastDay: LocalDate? = null,
) {
    /** The next reminders strictly after [after], all due at the same moment, or empty when none are left. */
    fun next(after: Instant, zone: ZoneId): List<Reminder> {
        val all = classes.mapNotNull { nextReminder(it, after, zone, firstDay, lastDay) }
        val soonest = all.minOfOrNull { it.at } ?: return emptyList()
        return all.filter { it.at == soonest }
    }

    /** The reminders an alarm set for [at] should show at [now]: skips classes that already started. */
    fun due(at: Instant, now: Instant, zone: ZoneId): List<Reminder> =
        next(at.minusMillis(1), zone).filter { it.at == at && it.starts.toInstant() > now }

    companion object {
        fun of(state: AkadiState): ReminderPlan {
            val term = state.currentOrNull
            val labels = term?.subjects.orEmpty().associate { it.id to it.code.ifBlank { it.name } }
            return ReminderPlan(state.weekClasses, labels, term?.startsOn, term?.endsOn)
        }
    }
}

/** The furthest ahead of a class a reminder goes, in minutes; the server keeps 0–120. */
const val REMIND_LIMIT = 120

/** [c]'s next reminder strictly after [after], skipping meetings outside [firstDay]..[lastDay]; null when off (0 or less). */
fun nextReminder(c: ClassTime, after: Instant, zone: ZoneId, firstDay: LocalDate? = null, lastDay: LocalDate? = null): Reminder? {
    if (c.remindMinutes <= 0 || c.startMinute !in 0 until DAY_MINUTES) return null
    val today = after.atZone(zone).toLocalDate()
    val from = if (firstDay != null && firstDay > today) firstDay else today
    val start = LocalTime.of(c.startMinute / 60, c.startMinute % 60)
    // A reminder is at most two hours early, so the next one belongs to a meeting within eight days.
    return (0L..8L).asSequence()
        .map(from::plusDays)
        .filter { it.dayOfWeek in c.days && (lastDay == null || it <= lastDay) }
        .map { day ->
            val starts = ZonedDateTime.of(day, start, zone)
            Reminder(c, starts.toInstant().minusSeconds(c.remindMinutes.coerceAtMost(REMIND_LIMIT) * 60L), starts)
        }
        .firstOrNull { it.at > after }
}

/** "CSci 122 starts at 2:30 PM · H101", or "starts tomorrow at" when the reminder comes the day before. */
fun Reminder.title(label: String, time: DateTimeFormatter): String {
    val day = if (at.atZone(starts.zone).toLocalDate() < starts.toLocalDate()) "tomorrow " else ""
    val room = classTime.room.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
    return "$label starts ${day}at ${starts.format(time)}$room"
}
