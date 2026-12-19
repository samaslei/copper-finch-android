package com.akadi.studenthub

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.akadi.studenthub.data.AkadiState
import com.akadi.studenthub.data.SampleData
import com.akadi.studenthub.data.WorkItem
import com.akadi.studenthub.data.WorkType
import com.akadi.studenthub.ui.screens.schedule.ScheduleActions
import com.akadi.studenthub.ui.screens.schedule.ScheduleScreen
import com.akadi.studenthub.ui.theme.AkadiTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** What is typed on the add sheet belongs to the record it was opened on, and isn't lost. */
@RunWith(AndroidJUnit4::class)
class SheetStateTest {
    @get:Rule
    val compose = createComposeRule()

    private val work = listOf("Essay A", "Essay B").map { WorkItem(it, WorkType.Deadline, it, dueDate = LocalDate.now().plusDays(2)) }
    private var saved: Pair<String?, String>? = null
    private val actions = ScheduleActions(saveWork = { id, input, done -> saved = id to input.title; done() })

    @Test
    fun rotatingKeepsTheSheetOnItsOwnRecord() {
        val restore = StateRestorationTester(compose)
        restore.setContent { AkadiTheme { ScheduleScreen(AkadiState(SampleData.terms, workItems = work), actions) } }
        compose.onNodeWithText("Essay A").performClick()
        restore.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Save changes").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals("Essay A" to "Essay A", saved)

        // and the next record opens as itself
        compose.onNodeWithText("Essay B").performClick()
        compose.onNodeWithText("Save changes").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals("Essay B" to "Essay B", saved)
    }

    @Test
    fun switchingToClassAndBackKeepsWhatWasTyped() {
        compose.setContent { AkadiTheme { ScheduleScreen(AkadiState(SampleData.terms), actions) } }
        compose.onNodeWithContentDescription("Add a class, assignment, exam or to-do").performClick()
        compose.onNode(hasSetTextAction() and hasText("What do you want to do?")).performTextInput("Read chapter 3")
        compose.onNodeWithText("Class").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithText("To-do").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNode(hasSetTextAction() and hasText("Read chapter 3")).assertIsDisplayed()
    }
}
