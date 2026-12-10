package com.akadi.studenthub

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.akadi.studenthub.data.local.AkadiDatabase
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement
import org.junit.runner.RunWith

/** Starts every test from a clean install: no guest database on the device. */
class CleanDatabase : TestRule {
    override fun apply(base: Statement, description: Description) = object : Statement() {
        override fun evaluate() {
            InstrumentationRegistry.getInstrumentation().targetContext.deleteDatabase(AkadiDatabase.NAME)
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
        compose.onNodeWithText("Start your semester").assertIsDisplayed()
        compose.onNodeWithText("Start a semester").performClick()
        compose.onNodeWithText("Create", substring = true).performClick()

        compose.waitUntil(5_000) { compose.onAllNodesWithTextCount("Add a subject") > 0 }
        compose.onNodeWithText("Add a subject").performClick()
        compose.onNode(androidx.compose.ui.test.hasSetTextAction() and androidx.compose.ui.test.hasText("Subject name")).performTextInput("Data Structures")
        compose.onNodeWithText("Add subject").performClick()

        compose.waitUntil(5_000) { compose.onAllNodesWithTextCount("Data Structures") > 0 }
    }

    private fun androidx.compose.ui.test.junit4.AndroidComposeTestRule<*, *>.onAllNodesWithTextCount(text: String) =
        onAllNodes(androidx.compose.ui.test.hasText(text)).fetchSemanticsNodes().size
}
