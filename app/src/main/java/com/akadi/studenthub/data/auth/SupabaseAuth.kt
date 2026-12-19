package com.akadi.studenthub.data.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** A signed-in Supabase Auth session. [expiresAt] is in epoch seconds. */
data class AuthSession(
    val accessToken: String,
    val refreshToken: String,
    val expiresAt: Long,
    val userId: String,
    val email: String,
)

/** A failure the person can act on; [message] is shown as is. */
class AuthException(message: String, val signedOut: Boolean = false) : Exception(message)

/** One HTTP request: returns the status code and the response body. [body] null means no body. */
fun interface Http {
    fun send(method: String, url: String, headers: Map<String, String>, body: String?): Pair<Int, String>
}

/**
 * Email one-time-code sign-in against Supabase Auth's REST API (`/auth/v1`).
 * [key] is the project's publishable (anon) key, which is meant to ship in apps.
 */
class SupabaseAuth(
    private val url: String,
    private val key: String,
    private val http: Http = UrlHttp,
    private val now: () -> Long = { System.currentTimeMillis() / 1000 },
) {
    val configured get() = url.isNotEmpty() && key.isNotEmpty()

    /**
     * Emails a one-time code. With [consent] a new email gets an account, and the consent becomes its
     * user metadata (ignored for an existing account); without it, only an existing account gets a code.
     */
    suspend fun sendCode(email: String, consent: JsonObject? = null) {
        call("otp", buildJsonObject {
            put("email", email)
            put("create_user", consent != null)
            if (consent != null) put("data", buildJsonObject { put("consent", consent) })
        })
    }

    suspend fun verify(email: String, code: String): AuthSession =
        session(call("verify", buildJsonObject { put("type", "email"); put("email", email); put("token", code) }))

    suspend fun refresh(refreshToken: String): AuthSession =
        session(call("token?grant_type=refresh_token", buildJsonObject { put("refresh_token", refreshToken) }))

    /** Ends this phone's session on the server, not the account's other phones. Best effort: the local session is cleared regardless. */
    suspend fun signOut(accessToken: String) {
        runCatching { call("logout?scope=local", JsonObject(emptyMap()), bearer = accessToken) }
    }

    private suspend fun call(path: String, body: JsonObject, bearer: String? = null): JsonObject {
        if (!configured) throw AuthException("Sign-in isn't set up in this build.")
        val headers = buildMap {
            put("apikey", key)
            put("Content-Type", "application/json")
            bearer?.let { put("Authorization", "Bearer $it") }
        }
        val (status, text) = try {
            withContext(Dispatchers.IO) { http.send("POST", "$url/auth/v1/$path", headers, body.toString()) }
        } catch (e: IOException) {
            throw AuthException("Couldn't reach the sign-in service. Check your connection and try again.")
        }
        val json = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull()
        // Signing out answers with nothing; anything else unreadable isn't the sign-in service.
        if (status in 200..299) return json ?: throw AuthException("The sign-in service sent a reply Akadi can't read. Try again later.")
        throw failure(status, json ?: JsonObject(emptyMap()))
    }

    private fun session(json: JsonObject): AuthSession {
        val user = json["user"] as? JsonObject
        fun str(o: JsonObject?, k: String) = (o?.get(k) as? JsonPrimitive)?.takeIf { it.isString }?.content
        val access = str(json, "access_token")
        val refresh = str(json, "refresh_token")
        val id = str(user, "id")
        if (access == null || refresh == null || id == null) {
            throw AuthException("Sign-in failed. Try again.")
        }
        // By this phone's clock, which may be off from the server's.
        val expiresAt = (json["expires_in"] as? JsonPrimitive)?.longOrNull?.let { now() + it }
            ?: (json["expires_at"] as? JsonPrimitive)?.longOrNull ?: (now() + 3600)
        return AuthSession(access, refresh, expiresAt, id, str(user, "email").orEmpty())
    }

    companion object {
        internal fun failure(status: Int, json: JsonObject): AuthException {
            val code = ((json["error_code"] ?: json["error"]) as? JsonPrimitive)?.content.orEmpty()
            return when {
                status == 429 || code.startsWith("over_") ->
                    AuthException("Too many tries. Wait a minute, then try again.")
                code == "otp_expired" || code == "invalid_grant" && status == 403 ->
                    AuthException("That code is wrong or has expired. Check it or send a new one.")
                code == "refresh_token_not_found" || code == "refresh_token_already_used" || code == "session_not_found" ->
                    AuthException("You were signed out. Sign in again.", signedOut = true)
                code == "email_address_invalid" || code == "validation_failed" ->
                    AuthException("Enter a valid email address.")
                code == "otp_disabled" || code == "signup_disabled" || code == "user_not_found" ->
                    AuthException("No Akadi account uses that email. Check it, or create an account.")
                status >= 500 -> AuthException("The sign-in service is having trouble. Try again later.")
                status == 400 || status == 401 || status == 403 ->
                    AuthException("That code is wrong or has expired. Check it or send a new one.")
                else -> AuthException("Sign-in failed. Try again.")
            }
        }
    }
}

object UrlHttp : Http {
    override fun send(method: String, url: String, headers: Map<String, String>, body: String?): Pair<Int, String> {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = 10_000
            connection.readTimeout = 15_000
            headers.forEach(connection::setRequestProperty)
            if (body != null) {
                connection.doOutput = true
                connection.outputStream.use { it.write(body.toByteArray()) }
            }
            val status = connection.responseCode
            val stream = if (status < 400) connection.inputStream else connection.errorStream
            return status to (stream?.bufferedReader()?.use { it.readText() }.orEmpty())
        } finally {
            connection.disconnect()
        }
    }
}
