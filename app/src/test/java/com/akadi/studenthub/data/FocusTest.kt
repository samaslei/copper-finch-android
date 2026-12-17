package com.akadi.studenthub.data

import com.akadi.studenthub.ui.screens.focus.clockText
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusTest {
    private val t0 = Instant.parse("2026-12-10T01:00:00Z")
    private fun at(seconds: Long) = t0.plusSeconds(seconds)
    private val pomo = FocusSession("f", FocusMode.Pomodoro, null, 25 * 60, 5 * 60, 0, t0, t0)

    @Test
    fun timeComesFromTimestampsAfterBeingAway() {
        // App closed for 40 minutes: 25 work, then 5 break, then 10 into the next work phase.
        val now = at(40 * 60)
        assertEquals(40 * 60L, pomo.elapsed(now))
        assertEquals(FocusPhase.Work, pomo.phase(now))
        assertEquals(15 * 60L, pomo.remaining(now))
        assertEquals(35 * 60L, pomo.focusedSeconds(now))
    }

    @Test
    fun underAMinuteOfStudyIsNotLogged() {
        assertTrue(pomo.tooShortToLog(at(59)))
        assertFalse(pomo.tooShortToLog(at(60)))
        // Break time isn't study: a session that is only in its break still counts its work.
        val shortWork = pomo.copy(workSeconds = 30, breakSeconds = 300)
        assertTrue(shortWork.tooShortToLog(at(200)))
    }

    @Test
    fun stopwatchLapsOnceAnHour() {
        val watch = pomo.copy(mode = FocusMode.Stopwatch, workSeconds = null, breakSeconds = null)
        assertEquals(0.25f, watch.hourLap(at(15 * 60)), 0.0001f)
        assertEquals(0f, watch.hourLap(at(3600)), 0.0001f)
        assertEquals(0.5f, watch.hourLap(at(3600 + 30 * 60)), 0.0001f)
    }

    @Test
    fun breakPhaseCountsDownTheBreak() {
        assertEquals(FocusPhase.Break, pomo.phase(at(26 * 60)))
        assertEquals(4 * 60L, pomo.remaining(at(26 * 60)))
        assertEquals(25 * 60L, pomo.focusedSeconds(at(26 * 60)))
    }

    @Test
    fun pausedSessionHoldsItsBankedTime() {
        val paused = FocusSession("s", FocusMode.Stopwatch, null, null, null, 90, t0, resumedAt = null)
        assertEquals(90L, paused.elapsed(at(10_000)))
        assertEquals(null, paused.remaining(at(10_000)))
    }

    @Test
    fun labels() {
        assertEquals("25:00", clockText(1500))
        assertEquals("1:05:09", clockText(3909))
        assertEquals("1 h 15 m", minutesLabel(75 * 60))
    }
}
