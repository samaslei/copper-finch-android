package com.akadi.studenthub

import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement
import org.junit.runner.RunWith

/** Starts every test from a clean install: no guest database and default settings, so the tour shows. */
class CleanDatabase : TestRule {
    override fun apply(base: Statement, description: Description) = object : Statement() {
        override fun evaluate() {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            // The app container outlives each test and keeps the database open, so clear it there.
            val container = (context.applicationContext as AkadiApplication).container
            // Never touch a real account: these tests clear the app they run in.
            check(container.account.session == null) { "This app is signed in. Run the tests on a copy with another applicationId." }
            container.spaces.of(null).db.clearAllTables()
            container.settings.reset()
            base.evaluate()
        }
    }
}

@RunWith(AndroidJUnit4::class)
class LaunchTest {
    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule val rules: RuleChain = RuleChain.outerRule(CleanDatabase()).around(compose)

    @Test
    fun cleanLaunchToFirstSubject() {
        compose.onNodeWithText("Welcome to Akadi").assertIsDisplayed()
        compose.onNodeWithText("Skip, I'll explore").performClick()
        compose.onNodeWithText("Start your semester").assertIsDisplayed()
        compose.onNodeWithText("Start a semester").performClick()
        compose.onNodeWithText("Create", substring = true).performClick()

        compose.waitUntil(5_000) { compose.onAllNodesWithTextCount("Add a subject") > 0 }
        compose.onNodeWithText("Add a subject").performClick()
        compose.onNode(androidx.compose.ui.test.hasSetTextAction() and androidx.compose.ui.test.hasText("Subject name")).performTextInput("Data Structures")
        compose.onNodeWithText("Add subject").performClick()

        compose.waitUntil(5_000) { compose.onAllNodesWithTextCount("Data Structures") > 0 }
    }

    private fun startTheGuide() {
        compose.onNodeWithText("Start the guide").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTextCount("Guide 1 of", substring = true) > 0 }
    }

    @Test
    fun showMeNeverLeavesATabOnASubjectPage() {
        startTheGuide()
        repeat(3) { compose.onNodeWithText("Next").performClick() }
        // steps 4 to 6 each open a subject, 7 opens Subjects, 8 opens Home
        repeat(5) { i ->
            compose.onNodeWithText("Guide ${i + 4} of", substring = true).assertIsDisplayed()
            compose.onNodeWithText("Show me").performClick()
            compose.waitForIdle()
            if (i < 4) compose.onNodeWithText("Next").performClick()
        }
        compose.onNodeWithContentDescription("Profile").assertIsDisplayed() // the bottom bar
        compose.onNode(hasText("Home") and isSelected()).assertIsDisplayed()
    }

    @Test
    fun endingTheGuideReturnsToTheStudentsOwnRecords() {
        startTheGuide()
        repeat(3) { compose.onNodeWithText("Next").performClick() }
        compose.onNodeWithText("Show me").performClick() // inside a sample subject
        compose.onNodeWithText("End guide").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTextCount("Start your semester") > 0 }
        compose.onNodeWithContentDescription("Profile").assertIsDisplayed()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Start your semester").assertIsDisplayed()
        assertEquals(0, compose.onAllNodesWithTextCount("Guide", substring = true))
    }

    @Test
    fun theGuideEndsOnTheAccountScreenWithAnEqualWayOut() {
        startTheGuide()
        val container = (compose.activity.application as AkadiApplication).container
        compose.runOnUiThread { container.settings.tourStep = com.akadi.studenthub.ui.screens.start.COACH_STEPS.size }
        compose.onNodeWithText("Finish").performClick()
        compose.onNodeWithText("You've seen it all").assertIsDisplayed()
        // A build without a Supabase project says so and offers Finish; one with a project offers Not now.
        val configured = container.account.configured
        if (!configured) compose.onNodeWithText("Accounts aren't set up in this build yet.").assertIsDisplayed()
        compose.onNodeWithText(if (configured) "Not now" else "Finish").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTextCount("Start your semester") > 0 }
        assertEquals(1, container.settings.tourDone)
    }

    @Test
    fun profileOpensOnTheAccountAfterLeavingSettings() {
        compose.onNodeWithText("Skip, I'll explore").performClick()
        compose.onNodeWithContentDescription("Profile").performClick()
        compose.onNodeWithContentDescription("Settings").performClick()
        compose.onNodeWithText("Sounds").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Home").performClick()
        compose.onNodeWithContentDescription("Profile").performClick()
        compose.onNodeWithText("Guest").assertIsDisplayed()
    }

    @Test
    fun theSoundsSwitchTurnsSoundsOffAndOn() {
        compose.onNodeWithText("Skip, I'll explore").performClick()
        compose.onNodeWithContentDescription("Profile").performClick()
        compose.onNodeWithContentDescription("Settings").performClick()
        val settings = (compose.activity.application as AkadiApplication).container.settings
        assertEquals(1, settings.sound)
        compose.onNodeWithText("Sounds").performScrollTo().performClick()
        compose.waitUntil(5_000) { settings.sound == 0 }
        compose.onNodeWithText("Sounds").performClick()
        compose.waitUntil(5_000) { settings.sound == 1 }
    }

    private fun androidx.compose.ui.test.junit4.AndroidComposeTestRule<*, *>.onAllNodesWithTextCount(text: String, substring: Boolean = false) =
        onAllNodes(androidx.compose.ui.test.hasText(text, substring = substring)).fetchSemanticsNodes().size
}
