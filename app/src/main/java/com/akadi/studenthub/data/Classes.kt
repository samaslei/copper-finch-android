package com.akadi.studenthub.data

import java.time.DayOfWeek

/** A subject's weekly class meeting: the same days and time every week. */
data class ClassTime(
    val id: String,
    val subjectId: String,
    val days: Set<DayOfWeek>,
    /** Minutes after midnight, local time. */
    val startMinute: Int,
    val lengthMinutes: Int,
    val room: String = "",
    /** Minutes before the start; 0 is off. */
    val remindMinutes: Int = 10,
) {
    val endMinute get() = startMinute + lengthMinutes

    fun overlaps(other: ClassTime) =
        days.any { it in other.days } && startMinute < other.endMinute && other.startMinute < endMinute
}

/** What the class sheet saves. */
data class ClassInput(
    val subjectId: String,
    val days: Set<DayOfWeek>,
    val startMinute: Int,
    val lengthMinutes: Int,
    val room: String = "",
    val remindMinutes: Int = 10,
) {
    fun error(): String? = when {
        days.isEmpty() -> "Pick at least one day."
        lengthMinutes < 15 -> "A class lasts at least 15 minutes."
        startMinute !in 0 until DAY_MINUTES || startMinute + lengthMinutes > DAY_MINUTES -> "A class has to end by midnight."
        room.trim().length > ROOM_MAX -> "Keep the room under $ROOM_MAX characters."
        remindMinutes !in 0..REMIND_MAX -> "Pick a reminder up to a day before."
        else -> null
    }

    fun toClassTime(id: String) = ClassTime(id, subjectId, days, startMinute, lengthMinutes, room.trim(), remindMinutes)
}

const val DAY_MINUTES = 24 * 60
const val ROOM_MAX = 60
const val REMIND_MAX = DAY_MINUTES

/** The classes [input] would overlap, leaving out the one being edited. */
fun clashes(classes: List<ClassTime>, input: ClassInput, editing: String? = null): List<ClassTime> {
    val probe = input.toClassTime(editing ?: "")
    return classes.filter { it.id != editing && it.overlaps(probe) }
}

/** Days are stored as ISO numbers ("1,3,5" is Monday, Wednesday, Friday). */
fun Set<DayOfWeek>.toColumn() = sorted().joinToString(",") { "${it.value}" }

fun daysFromColumn(column: String): Set<DayOfWeek> =
    column.split(",").mapNotNull { it.trim().toIntOrNull()?.takeIf { n -> n in 1..7 }?.let(DayOfWeek::of) }.toSet()
