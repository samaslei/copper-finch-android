package com.akadi.studenthub.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.akadi.studenthub.data.sync.FeedbackReport
import com.akadi.studenthub.data.sync.SyncException
import com.akadi.studenthub.ui.screens.profile.FeedbackSheet
import com.akadi.studenthub.ui.theme.AkadiTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FeedbackSheetTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun aFailedSendKeepsTheTextAndRetriesWithTheSameReport() {
        val sent = mutableListOf<FeedbackReport>()
        var sentOk = false
        compose.setContent {
            AkadiTheme {
                FeedbackSheet(
                    onSend = { sent += it; if (sent.size == 1) throw SyncException("Your report wasn't sent. Check your connection and try again.") },
                    onSent = { sentOk = true },
                    onDismiss = {},
                )
            }
        }
        compose.onNodeWithText("Bug").performClick()
        compose.onNodeWithText("Send bug report").performScrollTo().performClick()
        compose.onNodeWithText("Add a short title.").assertIsDisplayed()
        assertTrue(sent.isEmpty())

        compose.onNodeWithText("Title").performTextInput("Timer stops")
        compose.onNodeWithText("What happened, and what did you expect?").performTextInput("It stopped after a call.")
        compose.onNodeWithText("Send bug report").performScrollTo().performClick()
        compose.waitUntil { sent.size == 1 }
        compose.onNodeWithText("Your report wasn't sent. Check your connection and try again.").assertIsDisplayed()
        compose.onNodeWithText("Send bug report").performScrollTo().performClick()
        compose.waitUntil { sentOk }

        assertEquals(2, sent.size)
        assertEquals(sent[0], sent[1])
        assertEquals(FeedbackReport(sent[0].reportUuid, true, "Timer stops", "It stopped after a call.", ""), sent[1])
    }
}
