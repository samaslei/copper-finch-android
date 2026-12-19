package com.akadi.studenthub.ui.screens.home

import com.akadi.studenthub.data.Subject
import com.akadi.studenthub.data.WorkItem
import com.akadi.studenthub.data.WorkType
import com.akadi.studenthub.grading.Standing
import com.akadi.studenthub.ui.components.gradeText
import com.akadi.studenthub.ui.screens.schedule.overdue
import com.akadi.studenthub.ui.screens.schedule.upcoming
import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneId

/** What the hero card says and lists, worked out apart from how it is drawn. */

/** The midterm grade and the grade the student is aiming for, drawn on a scale from passing (left) to best (right). */
internal data class HeroScale(val midterm: BigDecimal, val goal: BigDecimal) {
    /** Where [grade] sits from 0 (3.00 or worse) to 1 (1.00). */
    fun position(grade: BigDecimal): Float = ((PASSING - grade).toFloat() / 2f).coerceIn(0f, 1f)

    private companion object {
        val PASSING = BigDecimal("3.00")
    }
}

/** The hero's sentence is [before] + [accent] + [after]; [accent] is the number that matters. */
internal data class HeroFacts(
    val caption: String,
    val before: String,
    val accent: String = "",
    val after: String = "",
    val scale: HeroScale? = null,
)

internal fun heroFacts(s: Subject): HeroFacts {
    val units = if (s.units == 1) "1 unit" else "${s.units} units"
    return when (val st = s.standing) {
        is Standing.MidtermOnly -> {
            val need = st.neededForNextMilestone
            val goal = st.nextMilestone
            if (need != null && goal != null) {
                HeroFacts("Midterm only · $units", "Needs ", need.gradeText(), " on the final to reach ${goal.gradeText()}", HeroScale(st.midterm, goal))
            } else {
                HeroFacts("Midterm only · $units", "Midterm in at ", st.midterm.gradeText())
            }
        }
        is Standing.Passing -> HeroFacts("Passing · $units", "On track at ", st.current.gradeText())
        is Standing.Failing -> HeroFacts("Below passing · $units", "Below passing at ", st.current.gradeText())
        Standing.IncCurrent -> HeroFacts("Pending · $units", "INC is not in your GWA yet")
        Standing.IncLapsed -> HeroFacts("Lapsed · $units", "INC has lapsed. Add the released grade")
        Standing.Ungraded -> HeroFacts(units, "No grades yet")
    }
}

/** The rows of the Upcoming card, in order. */
internal enum class UpcomingKind(val label: String) {
    Overdue("Overdue"), Today("Today"), Exam("Next exam"), Due("Next assignment"), Task("Next to-do")
}

/** A row's first item, and how many [more] it stands for; no item reads "None yet". */
internal data class UpcomingRow(val kind: UpcomingKind, val item: WorkItem?, val more: Int = 0)

/**
 * What's late and what's on today, when there is any, then the next of each kind after today,
 * so nothing is listed twice.
 */
internal fun upcoming(items: List<WorkItem>, zone: ZoneId, now: Instant): List<UpcomingRow> {
    val today = now.atZone(zone).toLocalDate()
    val open = items.filter { !it.done }.sortedBy { it.dueInstant(zone) }
    val late = open.filter { !it.type.isEvent && it.overdue(now, zone) }
    val onToday = open.filter { it !in late && it.covers(today, zone) && it.upcoming(now, zone) }
    val next = open.filter { it.dueDay(zone) > today }
    return listOf(UpcomingKind.Overdue to late, UpcomingKind.Today to onToday).filter { it.second.isNotEmpty() }
        .map { (kind, some) -> UpcomingRow(kind, some.first(), some.size - 1) } +
        UpcomingRow(UpcomingKind.Exam, next.firstOrNull { it.type.isEvent }) +
        UpcomingRow(UpcomingKind.Due, next.firstOrNull { it.type == WorkType.Deadline }) +
        UpcomingRow(UpcomingKind.Task, next.firstOrNull { it.type == WorkType.Task })
}

/** Two letters for a subject's shape: "IM" for Information Management, "DS" for DSA. */
internal fun initials(name: String): String {
    val words = name.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
    return (if (words.size > 1) words.take(2).joinToString("") { it.take(1) } else words.firstOrNull().orEmpty().take(2)).uppercase().ifEmpty { "?" }
}
