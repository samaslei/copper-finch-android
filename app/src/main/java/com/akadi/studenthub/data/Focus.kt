package com.akadi.studenthub.data

import java.time.Duration
import java.time.Instant

/** Server `focus_sessions.mode`. */
enum class FocusMode(val column: String, val label: String) {
    Pomodoro("pomodoro", "Pomodoro"),
    Stopwatch("stopwatch", "Stopwatch"),
}

enum class FocusPhase(val column: String, val label: String) { Work("work", "Focus"), Break("break", "Break") }

/**
 * A focus session. Time is always derived from [bankedSeconds] (time before the last pause)
 * plus the span since [resumedAt], so it stays right after the app was backgrounded or killed.
 */
data class FocusSession(
    val id: String,
    val mode: FocusMode,
    val subjectId: String?,
    val workSeconds: Int?,
    val breakSeconds: Int?,
    val bankedSeconds: Long,
    val startedAt: Instant,
    val resumedAt: Instant?,
    val endedAt: Instant? = null,
) {
    val active get() = endedAt == null
    val running get() = active && resumedAt != null

    fun elapsed(now: Instant): Long =
        bankedSeconds + (if (running) Duration.between(resumedAt, now).seconds.coerceAtLeast(0) else 0)

    private val cycle get() = (workSeconds ?: 0) + (breakSeconds ?: 0)

    /** Pomodoro repeats work then break; a stopwatch is always work. */
    fun phase(now: Instant): FocusPhase =
        if (mode == FocusMode.Stopwatch || cycle == 0) FocusPhase.Work
        else if (elapsed(now) % cycle < workSeconds!!) FocusPhase.Work else FocusPhase.Break

    /** Seconds left in the current Pomodoro phase; null for a stopwatch. */
    fun remaining(now: Instant): Long? {
        if (mode == FocusMode.Stopwatch || cycle == 0) return null
        val pos = elapsed(now) % cycle
        return if (pos < workSeconds!!) workSeconds - pos else cycle - pos
    }

    /** How far round the hour a stopwatch is, from 0 to 1; one lap each hour. */
    fun hourLap(now: Instant): Float = (elapsed(now) % 3600) / 3600f

    /** Less than a minute of study time: discarded on ending rather than logged. */
    fun tooShortToLog(now: Instant): Boolean = focusedSeconds(now) < MIN_LOGGED_SECONDS

    /** Study time: all of a stopwatch, only the work phases of a Pomodoro. */
    fun focusedSeconds(now: Instant): Long {
        val e = elapsed(now)
        if (mode == FocusMode.Stopwatch || cycle == 0) return e
        return (e / cycle) * workSeconds!! + minOf(e % cycle, workSeconds.toLong())
    }
}

const val MIN_LOGGED_SECONDS = 60L

/** "1 h 15 m" or "25 m". */
fun minutesLabel(seconds: Long): String {
    val m = seconds / 60
    return if (m >= 60) "${m / 60} h ${m % 60} m" else "$m m"
}
