package com.akadi.studenthub.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.akadi.studenthub.data.auth.Account
import com.akadi.studenthub.data.auth.AuthSession
import com.akadi.studenthub.data.auth.Http
import com.akadi.studenthub.data.auth.SessionStore
import com.akadi.studenthub.data.auth.SupabaseAuth
import com.akadi.studenthub.ui.screens.profile.SignInSheet
import com.akadi.studenthub.ui.theme.AkadiTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ConsentTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun noCodeIsSentUntilEveryBoxIsTicked() {
        val bodies = mutableListOf<String>()
        val account = Account(
            SupabaseAuth("https://auth.test", "key", Http { _, _, _, body -> bodies += body.orEmpty(); 200 to "{}" }),
            object : SessionStore {
                override fun load(): AuthSession? = null
                override fun save(session: AuthSession?) = Unit
            },
        )
        compose.setContent { AkadiTheme { SignInSheet(account, onDismiss = {}) } }

        compose.onNodeWithText("Email").performTextInput("sam@example.com")
        compose.onNodeWithText("Send code").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("I agree to the Terms of Use and the Privacy Policy.").performScrollTo().performClick()
        compose.onNodeWithText("I agree that Akadi keeps", substring = true).performScrollTo().performClick()
        compose.onNodeWithText("Send code").assertIsNotEnabled()
        compose.onNodeWithText("I'm 18 or older", substring = true).performScrollTo().performClick()
        compose.onNodeWithText("Send code").performScrollTo().assertIsEnabled().performClick()

        compose.waitUntil(5_000) { bodies.isNotEmpty() }
        assertTrue(bodies.single().contains("\"consent\""))
        compose.onNodeWithText("Check your email").assertIsDisplayed()
    }

    @Test
    fun thePrivacyPolicyOpensInTheApp() {
        val account = Account(
            SupabaseAuth("https://auth.test", "key", Http { _, _, _, _ -> 200 to "{}" }),
            object : SessionStore {
                override fun load(): AuthSession? = null
                override fun save(session: AuthSession?) = Unit
            },
        )
        compose.setContent { AkadiTheme { SignInSheet(account, onDismiss = {}) } }
        compose.onNodeWithText("Read the Privacy Policy").performClick()
        compose.onNodeWithText("Akadi Privacy Policy").assertIsDisplayed()
        compose.onNodeWithText("Close").performClick()
        compose.onNodeWithText("Sign in or create an account").assertIsDisplayed()
    }
}
