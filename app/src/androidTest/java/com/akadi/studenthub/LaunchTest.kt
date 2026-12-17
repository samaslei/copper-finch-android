package com.akadi.studenthub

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
import kotlinx.coroutines.runBlocking
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement
import org.junit.runner.RunWith

/** Starts every test from a clean install: signed out, no guest database and default settings, so the tour shows. */
class CleanDatabase : TestRule {
    override fun apply(base: Statement, description: Description) = object : Statement() {
        override fun evaluate() {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            // The app container outlives each test and keeps the database open, so clear it there.
            val container = (context.applicationContext as AkadiApplication).container
            container.spaces.of(null).db.clearAllTables()
            container.settings.reset()
            // A clean install is signed out too; a build with Supabase may have a session from manual testing.
            runBlocking { runCatching { container.account.signOut() } }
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

    @Test
    fun theGuideMovesOnWhenTheStudentDoesEachStep() {
        compose.onNodeWithText("Start the guide").performClick()
        compose.onNodeWithText("Guide 1 of", substring = true).assertIsDisplayed()

        // Step 1 is done by doing it, not by pressing next.
        compose.onNodeWithText("Start a semester").performClick()
        compose.onNode(androidx.compose.ui.test.hasClickAction() and androidx.compose.ui.test.hasText("Create", substring = true)).performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTextCount("Guide 2 of 13 · Add a subject") > 0 }

        compose.onNodeWithText("Show me").performClick()
        compose.onNode(androidx.compose.ui.test.hasSetTextAction() and androidx.compose.ui.test.hasText("Subject name")).performTextInput("Data Structures")
        compose.onNodeWithText("Add subject").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTextCount("Guide 3 of 13 · Add its dates") > 0 }

        compose.onNodeWithText("Skip step").performClick()
        compose.onNodeWithText("Guide 4 of 13 · Enter a grade").assertIsDisplayed()

        compose.onNodeWithText("End guide").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTextCount("Guide", substring = true) == 0 }
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Data Structures").assertIsDisplayed()
        assertEquals(0, compose.onAllNodesWithTextCount("Guide", substring = true))
    }

    @Test
    fun theGuideEndsOnTheAccountScreenWithAnEqualWayOut() {
        compose.onNodeWithText("Start the guide").performClick()
        val settings = (compose.activity.application as AkadiApplication).container.settings
        compose.runOnUiThread { settings.tourStep = com.akadi.studenthub.ui.screens.start.COACH_STEPS.size }
        compose.onNodeWithText("Skip step").performClick()
        compose.onNodeWithText("You've seen it all").assertIsDisplayed()
        // A build without a Supabase project says so and offers Finish; one with a project offers Not now.
        val configured = (compose.activity.application as AkadiApplication).container.account.configured
        if (!configured) compose.onNodeWithText("Accounts aren't set up in this build yet.").assertIsDisplayed()
        compose.onNodeWithText(if (configured) "Not now" else "Finish").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTextCount("Start your semester") > 0 }
        assertEquals(1, settings.tourDone)
    }

    @Test
    fun theSoundsSwitchTurnsSoundsOffAndOn() {
        compose.onNodeWithText("Skip, I'll explore").performClick()
        compose.onNodeWithContentDescription("Profile").performClick()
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
