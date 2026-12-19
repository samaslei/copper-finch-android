package com.akadi.studenthub.ui

import com.akadi.studenthub.ui.screens.start.COACH_STEPS
import com.akadi.studenthub.ui.screens.start.CoachEvent
import com.akadi.studenthub.ui.screens.start.CoachPlace
import com.akadi.studenthub.ui.screens.start.Target
import com.akadi.studenthub.ui.screens.start.coachPart
import org.junit.Assert.assertEquals
import org.junit.Test

class CoachTest {
    @Test
    fun everyEventIsTaughtOnce() {
        assertEquals(CoachEvent.entries.toSet(), COACH_STEPS.map { it.event }.toSet())
        assertEquals(COACH_STEPS.size, COACH_STEPS.map { it.event }.distinct().size)
    }

    @Test
    fun everyTabIsVisited() {
        val places = COACH_STEPS.map { it.place }.toSet()
        listOf(CoachPlace.Home, CoachPlace.Subjects, CoachPlace.Tasks, CoachPlace.Focus, CoachPlace.Profile).forEach {
            assertEquals("no step on $it", true, it in places)
        }
    }

    @Test
    fun theChecklistFollowsWhatIsOnScreen() {
        val step = COACH_STEPS.first { it.event == CoachEvent.ClassSaved }
        assertEquals("off the path: no part, nothing held", null, coachPart(step, emptySet()))
        assertEquals(0, coachPart(step, setOf(Target.tab("schedule"), Target.tab("home"))))
        assertEquals("on Schedule, + is next", 1, coachPart(step, setOf(Target.tab("schedule"), Target.AddToSchedule)))
        assertEquals("the sheet opens on To-do, so Class is next", 2, coachPart(step, setOf(Target.tab("schedule"), Target.AddToSchedule, Target.ClassTab, Target.WorkForm)))
        assertEquals("the class form is open", 3, coachPart(step, setOf(Target.tab("schedule"), Target.AddToSchedule, Target.ClassTab, Target.ClassForm)))
    }

    @Test
    fun everyStepHasAThingToTap() {
        COACH_STEPS.forEach { s -> assertEquals("${s.title} has no checklist", true, s.parts.isNotEmpty() && s.parts.all { it.targets.isNotEmpty() }) }
    }
}
