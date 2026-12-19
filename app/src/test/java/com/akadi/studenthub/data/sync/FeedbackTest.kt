package com.akadi.studenthub.data.sync

import com.akadi.studenthub.data.auth.Account
import com.akadi.studenthub.data.auth.AuthSession
import com.akadi.studenthub.data.auth.Http
import com.akadi.studenthub.data.auth.SessionStore
import com.akadi.studenthub.data.auth.SupabaseAuth
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

class FeedbackTest {
    private fun report(title: String = "Timer", message: String = "It stopped.", email: String = "") =
        FeedbackReport("0b6c6a2e-5d6b-4a53-9f43-8b4b5f0f6f00", bug = true, title, message, email)

    private fun api(path: String = "/api/feedback", reply: () -> Pair<Int, String>): Pair<AkadiApi, MutableList<String>> {
        val bodies = mutableListOf<String>()
        val http = Http { _, url, headers, body ->
            assertEquals("https://api.test$path", url)
            assertEquals("Bearer access", headers["Authorization"])
            bodies += body!!
            reply()
        }
        val store = object : SessionStore {
            override fun load() = AuthSession("access", "refresh", Long.MAX_VALUE / 2, "user-1", "e@x.co")
            override fun save(session: AuthSession?) = Unit
        }
        val account = Account(SupabaseAuth("https://auth.test", "key", { _, _, _, _ ->
            // a refresh after a 401
            200 to """{"access_token":"access","refresh_token":"r","expires_in":3600,"user":{"id":"user-1"}}"""
        }), store)
        return AkadiApi("https://api.test", account, http) to bodies
    }

    private suspend fun failure(block: suspend () -> Unit): String {
        try {
            block()
        } catch (e: SyncException) {
            return e.message!!
        }
        fail("expected a SyncException")
        error("unreachable")
    }

    @Test
    fun checksTheSameLimitsAsTheApi() {
        assertNull(feedbackError(report()))
        assertEquals("Add a short title.", feedbackError(report(title = "  ")))
        assertEquals("Tell us what happened.", feedbackError(report(message = "")))
        assertEquals("Keep the title under 200 characters.", feedbackError(report(title = "x".repeat(201))))
        assertEquals("Keep the message under 2000 characters.", feedbackError(report(message = "x".repeat(2001))))
        assertEquals("Enter an email address, or leave it empty.", feedbackError(report(email = "sam@")))
        assertNull(feedbackError(report(email = " sam@example.com ")))
    }

    @Test
    fun sendsATrimmedBugReportWithoutAnEmptyEmail() = runTest {
        val (api, bodies) = api { 200 to """{"data":{"received":true}}""" }
        api.sendFeedback(report(title = " Timer ", message = " It stopped. "))
        val sent = Json.parseToJsonElement(bodies.single()).jsonObject
        assertEquals("bug", sent.getValue("category").jsonPrimitive.content)
        assertEquals("Timer", sent.getValue("title").jsonPrimitive.content)
        assertEquals("It stopped.", sent.getValue("message").jsonPrimitive.content)
        assertEquals("0b6c6a2e-5d6b-4a53-9f43-8b4b5f0f6f00", sent.getValue("report_uuid").jsonPrimitive.content)
        assertFalse("contact_email" in sent)
    }

    /** A page from the host isn't Akadi's answer, so nothing counts as sent or deleted. */
    @Test
    fun aReplyInTheWrongFormatIsNotASuccess() = runTest {
        val page = "<html>Not here</html>"
        assertEquals("Your report wasn't sent. Check your connection and try again.", failure { api { 200 to page }.first.sendFeedback(report()) })
        val delete = "/api/account/delete"
        listOf(200, 404).forEach { status ->
            assertEquals("Akadi's server sent a reply the app can't read. Try again later.", failure { api(delete) { status to page }.first.deleteAccount() })
        }
        api(delete) { 200 to """{"data":{"deleted":true}}""" }.first.deleteAccount()
        api(delete) { 404 to """{"data":null}""" }.first.deleteAccount() // already gone
    }

    @Test
    fun failuresSayTheReportWasntSent() = runTest {
        assertEquals("Your report wasn't sent. Check your connection and try again.", failure { api { throw IOException() }.first.sendFeedback(report()) })
        assertEquals("Your report wasn't sent. Check your connection and try again.", failure { api { 503 to "{}" }.first.sendFeedback(report()) })
        assertEquals("Your report wasn't sent. Try again.", failure { api { 404 to "{}" }.first.sendFeedback(report()) })
        assertEquals("Your sign-in has expired. Sign in again to sync.", failure { api { 401 to "{}" }.first.sendFeedback(report()) })
    }
}
