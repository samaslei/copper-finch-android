package com.akadi.studenthub.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * How the student's study days are going: [days] in a row, the seconds studied [todaySeconds],
 * and [week], one flag per day for the last seven days with today last.
 */
data class FocusStreak(val days: Int, val todaySeconds: Long, val week: List<Boolean>)

/**
 * A day counts with at least [MIN_LOGGED_SECONDS] of study, summed over the sessions that started that day.
 * The streak stays alive through today: until today has study, it counts back from yesterday.
 */
fun focusStreak(sessions: List<FocusSession>, zone: ZoneId, today: LocalDate, now: Instant): FocusStreak {
    val perDay = sessions.groupBy { it.startedAt.atZone(zone).toLocalDate() }
        .mapValues { (_, day) -> day.sumOf { it.focusedSeconds(now) } }
    fun studied(day: LocalDate) = (perDay[day] ?: 0L) >= MIN_LOGGED_SECONDS

    var day = if (studied(today)) today else today.minusDays(1)
    var days = 0
    while (studied(day)) { days++; day = day.minusDays(1) }
    return FocusStreak(days, perDay[today] ?: 0L, (6 downTo 0).map { studied(today.minusDays(it.toLong())) })
}
