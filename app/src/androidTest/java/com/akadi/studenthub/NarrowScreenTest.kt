package com.akadi.studenthub

import com.akadi.studenthub.ui.screens.start.CoachWelcome
import com.akadi.studenthub.ui.navigation.InkPillBar
import com.akadi.studenthub.ui.navigation.Destination
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import com.akadi.studenthub.ui.screens.schedule.ScheduleScreen
import com.akadi.studenthub.ui.screens.schedule.ScheduleActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.akadi.studenthub.data.AkadiState
import com.akadi.studenthub.data.SampleData
import com.akadi.studenthub.ui.screens.subject.SubjectActions
import com.akadi.studenthub.ui.screens.subject.SubjectScreen
import com.akadi.studenthub.ui.theme.AkadiTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithText as text
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** M4: at 360dp the planner's target chips once clipped "2.25" to "2.2". */
@RunWith(AndroidJUnit4::class)
class NarrowScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun plannerChipsFitAt360dp() {
        compose.setContent {
            AkadiTheme {
                Box(Modifier.width(360.dp)) { SubjectScreen(AkadiState(SampleData.terms), "calc2", SubjectActions(), {}) }
            }
        }
        compose.onNodeWithContentDescription("Settings for Calculus II").performSemanticsAction(SemanticsActions.OnClick)
        compose.text("Aim for").performSemanticsAction(SemanticsActions.OnClick)
        listOf("1.00", "2.25", "3.00").forEach { label ->
            val node = compose.onAllNodesWithText(label, useUnmergedTree = true)[0].fetchSemanticsNode()
            val layouts = mutableListOf<TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action!!(layouts)
            assertFalse("$label is clipped", layouts.first().hasVisualOverflow)
        }
    }

    @Test
    fun subjectSwitcherReachesEverySubject() {
        val term = SampleData.terms.first()
        val many = (1..9).map { term.subjects.first().copy(id = "s$it", name = "Subject $it") }
        compose.setContent {
            AkadiTheme {
                Box(Modifier.size(360.dp, 640.dp)) {
                    SubjectScreen(AkadiState(listOf(term.copy(subjects = many))), "s9", SubjectActions(), {})
                }
            }
        }
        // The open subject is brought into view, and the first can still be scrolled to.
        compose.onNodeWithContentDescription("Subject 9").assertIsDisplayed().assertWidthIsEqualTo(48.dp)
        compose.onNodeWithContentDescription("Subject 1").performScrollTo().assertIsDisplayed()
    }

    /** The last tab once got only what the others left, down to nothing. */
    @Test
    fun everyTabKeepsItsRoomAt360dp() {
        val selected = mutableStateOf(Destination.Home)
        val scale = mutableFloatStateOf(1f)
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale = scale.floatValue)) {
                AkadiTheme { Box(Modifier.width(360.dp)) { InkPillBar(selected.value, {}) } }
            }
        }
        listOf(1f, 2f).forEach { s ->
            scale.floatValue = s
            Destination.entries.forEach { on ->
                selected.value = on
                compose.waitForIdle()
                Destination.entries.filter { it != on }.forEach {
                    val b = compose.onNodeWithContentDescription(it.label).getBoundsInRoot()
                    assertTrue("${it.label} is ${b.right - b.left} wide at ${s}x with ${on.label} open", b.right - b.left >= 47.5.dp)
                }
            }
        }
    }

    @Test
    fun scheduleViewsAndTheWelcomeFitLargeText() {
        val welcome = mutableStateOf(false)
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale = 2f)) {
                AkadiTheme {
                    Box(Modifier.size(360.dp, 640.dp)) {
                        if (welcome.value) CoachWelcome({}, {}) else ScheduleScreen(AkadiState(SampleData.terms), ScheduleActions())
                    }
                }
            }
        }
        listOf("Upcoming", "Day", "Week").forEach { label ->
            val node = compose.onNode(hasText(label) and hasAnyAncestor(isSelectable()), useUnmergedTree = true).fetchSemanticsNode()
            val layouts = mutableListOf<TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action!!(layouts)
            assertTrue("$label is cut off", layouts.first().getLineRight(0) <= node.size.width + 1)
        }
        welcome.value = true
        compose.onNodeWithText("Skip, I'll explore").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun sheetActionsReachableWithLargeText() {
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale = 2f)) {
                AkadiTheme {
                    Box(Modifier.size(360.dp, 640.dp)) { ScheduleScreen(AkadiState(SampleData.terms), ScheduleActions()) }
                }
            }
        }
        // Found by its accessible label, which TalkBack also reads.
        compose.onNodeWithContentDescription("Add a class, assignment, exam or to-do").performSemanticsAction(SemanticsActions.OnClick)
        compose.text("Class").performSemanticsAction(SemanticsActions.OnClick)
        // The class form's own button (it shows what is missing), below the fold at 2x text; it needs a scrollable sheet.
        compose.onNodeWithText("Pick at least one day").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun sheetFieldsStackTopToBottom() {
        compose.setContent {
            AkadiTheme { Box(Modifier.size(412.dp, 900.dp)) { ScheduleScreen(AkadiState(SampleData.terms), ScheduleActions()) } }
        }
        compose.onNodeWithContentDescription("Add a class, assignment, exam or to-do").performSemanticsAction(SemanticsActions.OnClick)
        fun below(upper: String, lower: String) {
            val a = compose.text(upper, useUnmergedTree = true).getBoundsInRoot()
            val b = compose.text(lower, useUnmergedTree = true).getBoundsInRoot()
            assertTrue("$lower should sit below $upper", b.top >= a.bottom)
        }
        below("Subject (optional)", "Date")
        compose.text("Class").performSemanticsAction(SemanticsActions.OnClick)
        // A wrapper Box once drew every field of the form on top of each other.
        below("Subject", "Days"); below("Days", "Starts"); below("Starts", "How long")
    }
}
