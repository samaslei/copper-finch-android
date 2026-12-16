package com.akadi.studenthub.data

import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class FocusStreakTest {
    private val today = LocalDate.of(2026, 12, 16)
    private val now = today.atTime(20, 0).toInstant(ZoneOffset.UTC)

    /** A finished stopwatch session of [seconds], [daysAgo] days back. */
    private fun session(daysAgo: Long, seconds: Long): FocusSession {
        val start = today.minusDays(daysAgo).atTime(9, 0).toInstant(ZoneOffset.UTC)
        return FocusSession("$daysAgo-$seconds", FocusMode.Stopwatch, null, null, null, seconds, start, resumedAt = null, endedAt = start)
    }

    private fun streak(vararg sessions: FocusSession) = focusStreak(sessions.toList(), ZoneOffset.UTC, today, now)

    @Test
    fun countsDaysInARowAndStopsAtAGap() {
        val s = streak(session(0, 600), session(1, 600), session(2, 600), session(4, 600))
        assertEquals(3, s.days)
        assertEquals(600L, s.todaySeconds)
        assertEquals(listOf(false, false, true, false, true, true, true), s.week)
    }

    @Test
    fun yesterdayKeepsTheStreakAliveUntilTodayEnds() {
        assertEquals(2, streak(session(1, 600), session(2, 600)).days)
        assertEquals(0, streak(session(2, 600)).days)
    }

    @Test
    fun aDayNeedsAMinuteSummedOverItsSessions() {
        assertEquals(0, streak(session(0, 59)).days)
        assertEquals(1, streak(session(0, 30), session(0, 31)).days)
    }
}
