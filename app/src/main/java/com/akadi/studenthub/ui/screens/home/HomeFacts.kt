package com.akadi.studenthub.ui.screens.home

import com.akadi.studenthub.data.Subject
import com.akadi.studenthub.data.WorkItem
import com.akadi.studenthub.data.WorkType
import com.akadi.studenthub.grading.Standing
import com.akadi.studenthub.ui.components.gradeText
import java.math.BigDecimal
import java.time.LocalDate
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

/** The three kinds of work the Upcoming card lists. */
internal enum class UpcomingKind(val label: String, val matches: (WorkType) -> Boolean) {
    Exam("Next exam", { it.isEvent }),
    Due("Next assignment", { it == WorkType.Deadline }),
    Task("Next to-do", { it == WorkType.Task }),
}

/** For each kind, the earliest open item due today or later, or null when there is none. */
internal fun upcoming(items: List<WorkItem>, zone: ZoneId, today: LocalDate): List<Pair<UpcomingKind, WorkItem?>> {
    val open = items.filter { !it.done && it.lastDay(zone) >= today }
    return UpcomingKind.entries.map { kind ->
        kind to open.filter { kind.matches(it.type) }.minByOrNull { it.dueInstant(zone) }
    }
}
