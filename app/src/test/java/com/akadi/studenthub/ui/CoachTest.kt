package com.akadi.studenthub.ui

import com.akadi.studenthub.data.AkadiState
import com.akadi.studenthub.data.SampleData
import com.akadi.studenthub.ui.screens.start.COACH_STEPS
import com.akadi.studenthub.ui.screens.start.CoachEvent
import com.akadi.studenthub.ui.screens.start.CoachPlace
import com.akadi.studenthub.ui.screens.start.nextCoachStep
import com.akadi.studenthub.ui.screens.start.Target
import com.akadi.studenthub.ui.screens.start.coachPart
import org.junit.Assert.assertEquals
import org.junit.Test

class CoachTest {
    @Test
    fun everyEventIsTaughtOnce() {
        assertEquals(CoachEvent.entries.toList(), COACH_STEPS.map { it.event })
    }

    @Test
    fun everyTabIsVisited() {
        val places = COACH_STEPS.map { it.place }.toSet()
        listOf(CoachPlace.Home, CoachPlace.Subjects, CoachPlace.Tasks, CoachPlace.Focus, CoachPlace.Profile).forEach {
            assertEquals("no step on $it", true, it in places)
        }
    }

    @Test
    fun aFreshStudentStartsAtTheFirstStep() {
        assertEquals(0, nextCoachStep(0, AkadiState(emptyList())))
        assertEquals("records still loading: wait on the step", 0, nextCoachStep(0, null))
    }

    @Test
    fun stepsTheRecordsShowAsDoneAreSkipped() {
        // The sample has a current term with dates unset, subjects and a midterm entered.
        val sample = AkadiState(SampleData.terms)
        val next = nextCoachStep(0, sample)
        assertEquals("no class times yet", CoachEvent.ClassSaved, COACH_STEPS[next].event)
        assertEquals(CoachEvent.DatesSaved, COACH_STEPS[nextCoachStep(next + 1, sample)].event)
        val afterDates = COACH_STEPS.indexOfFirst { it.event == CoachEvent.DatesSaved } + 1
        assertEquals(CoachEvent.TargetPicked, COACH_STEPS[nextCoachStep(afterDates, sample)].event)
    }

    @Test
    fun theChecklistFollowsWhatIsOnScreen() {
        val step = COACH_STEPS.first { it.event == CoachEvent.ClassSaved }
        assertEquals("off the path: no part, nothing held", null, coachPart(step, emptySet()))
        assertEquals(0, coachPart(step, setOf(Target.tab("schedule"), Target.tab("home"))))
        assertEquals("on Schedule, + is next", 1, coachPart(step, setOf(Target.tab("schedule"), Target.AddToSchedule)))
        assertEquals("the class form is open", 2, coachPart(step, setOf(Target.tab("schedule"), Target.AddToSchedule, Target.ClassForm)))
    }

    @Test
    fun everyStepHasAThingToTap() {
        COACH_STEPS.forEach { s -> assertEquals("${s.title} has no checklist", true, s.parts.isNotEmpty() && s.parts.all { it.targets.isNotEmpty() }) }
    }

    @Test
    fun runningPastTheLastStepFinishes() {
        assertEquals(COACH_STEPS.size, nextCoachStep(COACH_STEPS.size, AkadiState(emptyList())))
    }
}
