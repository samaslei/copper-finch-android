package com.akadi.studenthub.data.auth

import kotlinx.serialization.json.JsonObject
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Where the session is kept between launches. */
interface SessionStore {
    fun load(): AuthSession?
    fun save(session: AuthSession?)
}

/**
 * The signed-in account, observable by Compose. Guests have no session; every feature still works.
 */
class Account(private val auth: SupabaseAuth, private val store: SessionStore, private val now: () -> Long = { System.currentTimeMillis() / 1000 }) {
    var session by mutableStateOf(store.load())
        private set

    /** Who is signed in, for code outside Compose; null for a guest. */
    val userId = MutableStateFlow(session?.userId)
    val configured get() = auth.configured
    private val refreshing = Mutex()

    suspend fun sendCode(email: String, consent: JsonObject? = null) = auth.sendCode(email.trim(), consent)

    suspend fun verify(email: String, code: String) {
        set(auth.verify(email.trim(), code.filter(Char::isDigit)))
    }

    /** A current access token, refreshed when it expires within a minute; null for guests. */
    suspend fun accessToken(): String? = refreshing.withLock {
        val current = session ?: return null
        if (current.expiresAt - now() > 60) return current.accessToken
        try {
            set(auth.refresh(current.refreshToken)).accessToken
        } catch (e: AuthException) {
            if (e.signedOut) set(null)
            throw e
        }
    }

    suspend fun signOut() {
        val current = session ?: return
        set(null)
        auth.signOut(current.accessToken)
    }

    private fun <T : AuthSession?> set(value: T): T {
        store.save(value)
        session = value
        userId.value = value?.userId
        return value
    }
}

/**
 * Keeps the session in SharedPreferences, encrypted with an AES-GCM key that never leaves the
 * Android Keystore. Backups are off for the whole app, so the session stays on this device.
 */
class KeystoreSessionStore(private val prefs: SharedPreferences) : SessionStore {
    override fun load(): AuthSession? = runCatching {
        val stored = prefs.getString(KEY, null) ?: return null
        val bytes = Base64.decode(stored, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, IV_SIZE))
        decode(String(cipher.doFinal(bytes, IV_SIZE, bytes.size - IV_SIZE)))
    }.getOrElse {
        // Unreadable (key reset, corrupted data): start signed out rather than crash.
        prefs.edit { remove(KEY) }
        null
    }

    override fun save(session: AuthSession?) {
        if (session == null) {
            prefs.edit { remove(KEY) }
            return
        }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val sealed = cipher.iv + cipher.doFinal(encode(session).toByteArray())
        prefs.edit { putString(KEY, Base64.encodeToString(sealed, Base64.NO_WRAP)) }
    }

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
        }.generateKey()
    }

    private companion object {
        const val KEY = "session"
        const val ALIAS = "akadi_session"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
    }
}

internal fun encode(s: AuthSession) = buildJsonObject {
    put("access_token", s.accessToken)
    put("refresh_token", s.refreshToken)
    put("expires_at", s.expiresAt)
    put("user_id", s.userId)
    put("email", s.email)
}.toString()

internal fun decode(text: String): AuthSession {
    val o = Json.parseToJsonElement(text).jsonObject
    fun s(k: String) = o.getValue(k).jsonPrimitive.content
    return AuthSession(s("access_token"), s("refresh_token"), o.getValue("expires_at").jsonPrimitive.long, s("user_id"), s("email"))
}
