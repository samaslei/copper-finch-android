package com.akadi.studenthub.data.auth

import kotlinx.coroutines.runBlocking
import com.akadi.studenthub.ui.screens.profile.validCode
import com.akadi.studenthub.ui.screens.profile.validEmail
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

private const val URL = "https://project.supabase.co"
private const val USER = "00000000-0000-4000-8000-0000000000aa"

private fun sessionJson(access: String = "access-1", expiresAt: Long = 10_000) =
    """{"access_token":"$access","refresh_token":"refresh-1","expires_at":$expiresAt,"token_type":"bearer",
       "user":{"id":"$USER","email":"sam@example.com"}}"""

/** Records requests and answers with the queued responses. */
private class FakeHttp(vararg replies: Pair<Int, String>) : Http {
    val calls = mutableListOf<Triple<String, Map<String, String>, String>>()
    private val queue = ArrayDeque(replies.toList())
    var fail: IOException? = null
    override fun send(method: String, url: String, headers: Map<String, String>, body: String?): Pair<Int, String> {
        calls += Triple(url, headers, body.orEmpty())
        fail?.let { throw it }
        return queue.removeFirst()
    }
}

private class MemoryStore(var saved: AuthSession? = null) : SessionStore {
    override fun load() = saved
    override fun save(session: AuthSession?) { saved = session }
}

class AuthTest {
    private fun auth(http: Http, now: Long = 1_000) = SupabaseAuth(URL, "sb_publishable_x", http) { now }

    private suspend fun message(block: suspend () -> Unit): String {
        try { block() } catch (e: AuthException) { return e.message!! }
        fail("expected AuthException"); error("unreachable")
    }

    @Test
    fun sendCodePostsEmailWithPublishableKeyOnly() = runTest {
        val http = FakeHttp(200 to "{}")
        auth(http).sendCode("sam@example.com", kotlinx.serialization.json.JsonObject(emptyMap()))
        val (url, headers, body) = http.calls.single()
        assertEquals("$URL/auth/v1/otp", url)
        assertEquals("sb_publishable_x", headers["apikey"])
        assertNull(headers["Authorization"])
        assertTrue(body.contains("\"email\":\"sam@example.com\"") && body.contains("\"create_user\":true"))
    }

    @Test
    fun signingInNeverCreatesAnAccount() = runTest {
        val http = FakeHttp(422 to """{"error_code":"otp_disabled","msg":"Signups not allowed for otp"}""")
        assertTrue(message { auth(http).sendCode("new@example.com") }.startsWith("No Akadi account uses that email"))
        assertTrue(http.calls.single().third.contains("\"create_user\":false"))
    }

    @Test
    fun verifyReturnsTheSession() = runTest {
        val http = FakeHttp(200 to sessionJson())
        val s = auth(http).verify("sam@example.com", "123456")
        assertEquals(AuthSession("access-1", "refresh-1", 10_000, USER, "sam@example.com"), s)
        assertTrue(http.calls.single().third.contains("\"type\":\"email\""))
    }

    @Test
    fun expiryFollowsThisPhonesClock() = runTest {
        val body = """{"access_token":"a","refresh_token":"r","expires_in":3600,"expires_at":99,"user":{"id":"$USER"}}"""
        assertEquals(4_600L, auth(FakeHttp(200 to body), now = 1_000).verify("e@x.co", "123456").expiresAt)
    }

    @Test
    fun errorsBecomeMessagesThePersonCanActOn() = runTest {
        suspend fun msg(status: Int, body: String) = message { auth(FakeHttp(status to body)).verify("e@x.co", "123456") }
        assertTrue(msg(403, """{"error_code":"otp_expired","msg":"Token has expired"}""").startsWith("That code is wrong"))
        assertTrue(msg(429, """{"error_code":"over_email_send_rate_limit"}""").startsWith("Too many tries"))
        assertTrue(msg(503, "not json").startsWith("The sign-in service is having trouble"))
        assertTrue(msg(200, """{"user":{}}""").startsWith("Sign-in failed"))
    }

    @Test
    fun noNetworkIsReportedPlainly() = runTest {
        val http = FakeHttp().apply { fail = IOException("offline") }
        assertTrue(message { auth(http).sendCode("e@x.co") }.startsWith("Couldn't reach"))
    }

    /** Such as a hosting error page sent as 200, or JSON of another shape. */
    @Test
    fun aReplyInTheWrongFormatNeitherPassesNorCrashes() = runTest {
        val page = "<html>Service unavailable</html>"
        val odd = "The sign-in service sent a reply Akadi can't read. Try again later."
        assertEquals(odd, message { auth(FakeHttp(200 to page)).sendCode("sam@example.com") })
        assertEquals(odd, message { auth(FakeHttp(200 to page)).verify("sam@example.com", "123456") })
        listOf("""{"user":"sam"}""", """{"access_token":{},"refresh_token":[],"user":{"id":1}}""").forEach {
            assertEquals("Sign-in failed. Try again.", message { auth(FakeHttp(200 to it)).verify("sam@example.com", "123456") })
        }
        assertEquals("Sign-in failed. Try again.", message { auth(FakeHttp(418 to """{"error_code":{"a":1}}""")).sendCode("sam@example.com") })
        // an unreadable refresh isn't a sign-out
        val store = MemoryStore(AuthSession("a", "r", 900, USER, "e@x.co"))
        val account = Account(auth(FakeHttp(200 to page)), store) { 1_000 }
        message { account.accessToken() }
        assertEquals("a", account.session?.accessToken)
    }

    @Test
    fun unconfiguredBuildNeverCallsOut() = runTest {
        val http = FakeHttp()
        val unconfigured = SupabaseAuth("", "", http)
        assertFalse(unconfigured.configured)
        assertEquals("Sign-in isn't set up in this build.", message { unconfigured.sendCode("e@x.co") })
        assertTrue(http.calls.isEmpty())
    }

    @Test
    fun accountKeepsTheSessionAndRefreshesBeforeExpiry() = runTest {
        val http = FakeHttp(200 to sessionJson(expiresAt = 1_030), 200 to sessionJson("access-2", 5_000))
        val store = MemoryStore()
        val account = Account(auth(http), store) { 1_000 }
        account.verify(" sam@example.com ", "12 34 56")
        assertEquals("access-1", store.saved?.accessToken)
        assertTrue(http.calls[0].third.contains("\"token\":\"123456\""))
        // 30 s left is inside the one-minute margin, so it refreshes.
        assertEquals("access-2", account.accessToken())
        assertEquals("$URL/auth/v1/token?grant_type=refresh_token", http.calls[1].first)
        assertEquals("access-2", account.accessToken()) // still fresh: no third call
        assertEquals(2, http.calls.size)
    }

    @Test
    fun revokedRefreshTokenSignsOut() = runTest {
        val store = MemoryStore(AuthSession("a", "r", 900, USER, "e@x.co"))
        val account = Account(auth(FakeHttp(400 to """{"error_code":"refresh_token_not_found"}""")), store) { 1_000 }
        message { account.accessToken() }
        assertNull(account.session)
        assertNull(store.saved)
        assertTrue("the app can say why", account.ended)
    }

    @Test
    fun aRejectedTokenIsRefreshedThoughItLooksFresh() = runTest {
        val http = FakeHttp(200 to sessionJson("access-2", 9_999))
        val account = Account(auth(http), MemoryStore(AuthSession("a", "r", 9_999, USER, "e@x.co"))) { 1_000 }
        assertEquals("a", account.accessToken())
        assertEquals("access-2", account.accessToken(rejected = "a"))
    }

    @Test
    fun signingOutDuringARefreshStaysSignedOut() = runTest {
        val store = MemoryStore(AuthSession("a", "r", 900, USER, "e@x.co"))
        lateinit var account: Account
        val http = Http { _, url, _, _ ->
            if ("refresh_token" in url) runBlocking { account.signOut() }
            200 to sessionJson("access-2", 9_999)
        }
        account = Account(auth(http), store) { 1_000 }
        assertNull(account.accessToken())
        assertNull(account.session)
        assertNull(store.saved)
        assertFalse(account.ended)
    }

    @Test
    fun signOutClearsLocallyEvenWhenTheServerFails() = runTest {
        val store = MemoryStore(AuthSession("a", "r", 9_999, USER, "e@x.co"))
        val http = FakeHttp().apply { fail = IOException("offline") }
        val account = Account(auth(http), store)
        account.signOut()
        assertNull(account.session)
        assertNull(store.saved)
        assertEquals("Bearer a", http.calls.single().second["Authorization"])
    }

    @Test
    fun guestsHaveNoToken() = runTest {
        assertNull(Account(auth(FakeHttp()), MemoryStore()).accessToken())
    }

    @Test
    fun inputChecks() {
        assertTrue(validEmail(" sam@example.com "))
        assertFalse(validEmail("sam@example"))
        assertFalse(validEmail("sam example.com"))
        assertTrue(validCode("123456") && validCode("12345678"))
        assertFalse(validCode("12345") || validCode("12345a"))
    }
}
