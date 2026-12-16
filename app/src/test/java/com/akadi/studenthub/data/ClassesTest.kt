package com.akadi.studenthub.data

import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.TUESDAY
import java.time.DayOfWeek.WEDNESDAY
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClassesTest {
    private val ds = ClassInput("ds", setOf(MONDAY, WEDNESDAY), startMinute = 7 * 60 + 30, lengthMinutes = 90)

    @Test
    fun inputNeedsADayAndHasToEndByMidnight() {
        assertNull(ds.error())
        assertEquals("Pick at least one day.", ds.copy(days = emptySet()).error())
        assertEquals("A class has to end by midnight.", ds.copy(startMinute = 23 * 60, lengthMinutes = 90).error())
        assertEquals("A class lasts at least 15 minutes.", ds.copy(lengthMinutes = 10).error())
    }

    @Test
    fun clashesNeedASharedDayAndOverlappingTimes() {
        val existing = listOf(
            ClassTime("a", "calc", setOf(MONDAY), 8 * 60, 60),
            ClassTime("b", "pc", setOf(TUESDAY), 8 * 60, 60),
            ClassTime("c", "ph", setOf(WEDNESDAY), 9 * 60, 60),
        )
        assertEquals(listOf("a"), clashes(existing, ds).map { it.id })
        assertEquals(emptyList<String>(), clashes(existing, ds.copy(days = setOf(FRIDAY))).map { it.id })
        assertEquals(emptyList<String>(), clashes(existing, ds, editing = "a").map { it.id })
    }

    @Test
    fun daysRoundTripThroughTheColumn() {
        val days = setOf(FRIDAY, MONDAY, WEDNESDAY)
        assertEquals("1,3,5", days.toColumn())
        assertEquals(days, daysFromColumn("1,3,5"))
        assertEquals(setOf(MONDAY), daysFromColumn("1,9,x"))
    }
}
