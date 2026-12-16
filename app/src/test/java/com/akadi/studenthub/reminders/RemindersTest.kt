package com.akadi.studenthub.reminders

import com.akadi.studenthub.data.ClassTime
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.TUESDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RemindersTest {
    private val manila = ZoneId.of("Asia/Manila")

    // 2026-12-14 is a Monday.
    private fun at(day: Int, h: Int, m: Int, zone: ZoneId = manila) = LocalDateTime.of(2026, 12, day, h, m).atZone(zone).toInstant()

    private fun cls(vararg days: java.time.DayOfWeek, start: Int = 14 * 60 + 30, remind: Int = 10, id: String = "c", room: String = "H101") =
        ClassTime(id, "s", days.toSet(), start, 90, room, remind)

    @Test
    fun laterTodayFiresTheSameDay() {
        val r = nextReminder(cls(MONDAY, WEDNESDAY), at(14, 9, 0), manila)!!
        assertEquals(at(14, 14, 20), r.at)
        assertEquals(at(14, 14, 30), r.starts.toInstant())
    }

    @Test
    fun reminderAlreadyPastTodayMovesToTheNextMeeting() {
        // 2:25 PM: today's 2:20 reminder is gone, though class hasn't started.
        assertEquals(at(16, 14, 20), nextReminder(cls(MONDAY, WEDNESDAY), at(14, 14, 25), manila)!!.at)
    }

    @Test
    fun exactlyAtTheReminderMovesOn() {
        assertEquals(at(16, 14, 20), nextReminder(cls(MONDAY, WEDNESDAY), at(14, 14, 20), manila)!!.at)
    }

    @Test
    fun weekWrapsToNextMonday() {
        // Friday evening, class only Monday and Wednesday.
        assertEquals(at(21, 14, 20), nextReminder(cls(MONDAY, WEDNESDAY), at(18, 18, 0), manila)!!.at)
        // Monday after the reminder, class only Monday: a week later.
        assertEquals(at(21, 14, 20), nextReminder(cls(MONDAY), at(14, 15, 0), manila)!!.at)
    }

    @Test
    fun earlyClassRemindsTheNightBefore() {
        val r = nextReminder(cls(TUESDAY, start = 30, remind = 60), at(14, 12, 0), manila)!!
        assertEquals(at(14, 23, 30), r.at)
        assertEquals("CSci 122 starts tomorrow at 12:30 AM · H101", r.title("CSci 122", US_TIME))
    }

    @Test
    fun offWhenZeroOrLess() {
        assertNull(nextReminder(cls(MONDAY, remind = 0), at(14, 9, 0), manila))
        assertNull(nextReminder(cls(MONDAY, remind = -5), at(14, 9, 0), manila))
    }

    @Test
    fun neverMoreThanTwoHoursAhead() {
        assertEquals(at(14, 12, 30), nextReminder(cls(MONDAY, remind = 1440), at(14, 9, 0), manila)!!.at)
    }

    @Test
    fun followsTheZone() {
        val tokyo = ZoneId.of("Asia/Tokyo")
        assertEquals(at(14, 14, 20, tokyo), nextReminder(cls(MONDAY), at(14, 9, 0, tokyo), tokyo)!!.at)
    }

    @Test
    fun keepsWithinTermDates() {
        val c = cls(MONDAY)
        assertEquals(at(28, 14, 20), nextReminder(c, at(14, 9, 0), manila, firstDay = LocalDate.of(2026, 12, 28))!!.at)
        assertNull(nextReminder(c, at(14, 15, 0), manila, lastDay = LocalDate.of(2026, 12, 20)))
    }

    @Test
    fun planGroupsClassesDueTogether() {
        val a = cls(MONDAY, id = "a")
        val b = cls(MONDAY, id = "b", start = 14 * 60 + 40, remind = 20)
        val later = cls(FRIDAY, id = "later")
        val plan = ReminderPlan(listOf(a, b, later), emptyMap())
        assertEquals(setOf("a", "b"), plan.next(at(14, 9, 0), manila).map { it.classTime.id }.toSet())
        assertEquals(listOf("later"), plan.next(at(14, 14, 20), manila).map { it.classTime.id })
        assertTrue(ReminderPlan(emptyList(), emptyMap()).next(at(14, 9, 0), manila).isEmpty())
    }

    @Test
    fun dueSkipsClassesThatAlreadyStarted() {
        val plan = ReminderPlan(listOf(cls(MONDAY)), emptyMap())
        val alarm = at(14, 14, 20)
        assertEquals(1, plan.due(alarm, at(14, 14, 21), manila).size)
        // The alarm came late, after the class began.
        assertTrue(plan.due(alarm, at(14, 14, 31), manila).isEmpty())
    }

    @Test
    fun titleLeavesOutAnEmptyRoom() {
        val r = nextReminder(cls(MONDAY, room = ""), at(14, 9, 0), manila)!!
        assertEquals("Math 1 starts at 2:30 PM", r.title("Math 1", US_TIME))
    }

    private companion object {
        val US_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
    }
}
