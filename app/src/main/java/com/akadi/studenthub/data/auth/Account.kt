package com.akadi.studenthub.data.auth

import kotlinx.coroutines.withContext
import kotlinx.coroutines.NonCancellable
import javax.crypto.AEADBadTagException
import java.security.ProviderException
import android.security.keystore.KeyPermanentlyInvalidatedException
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

    /** True when the last session ended without the student signing out, so the app can say so. */
    var ended: Boolean
        get() = false
        set(_) = Unit
}

/**
 * The signed-in account, observable by Compose. Guests have no session; every feature still works.
 */
class Account(private val auth: SupabaseAuth, private val store: SessionStore, private val now: () -> Long = { System.currentTimeMillis() / 1000 }) {
    var session by mutableStateOf(store.load())
        private set

    /** The server ended the session, or it couldn't be read; cleared by signing in or out. */
    var ended by mutableStateOf(store.ended)
        private set

    /** Who is signed in, for code outside Compose; null for a guest. */
    val userId = MutableStateFlow(session?.userId)
    val configured get() = auth.configured
    private val refreshing = Mutex()

    suspend fun sendCode(email: String, consent: JsonObject? = null) = auth.sendCode(email.trim(), consent)

    suspend fun verify(email: String, code: String) {
        set(auth.verify(email.trim(), code.filter(Char::isDigit)))
    }

    /**
     * A current access token, refreshed when it expires within a minute or when the API [rejected]
     * it; null for guests.
     */
    suspend fun accessToken(rejected: String? = null): String? = refreshing.withLock {
        val current = session ?: return null
        if (current.expiresAt - now() > 60 && current.accessToken != rejected) return current.accessToken
        // A refresh token works once, so a refresh that has started always gets to save the new one.
        withContext(NonCancellable) {
            try {
                val fresh = auth.refresh(current.refreshToken)
                if (session === current) {
                    set(fresh).accessToken
                } else {
                    // signed out while it ran: stay signed out
                    auth.signOut(fresh.accessToken)
                    null
                }
            } catch (e: AuthException) {
                if (e.signedOut && session === current) {
                    set(null)
                    markEnded(true)
                }
                throw e
            }
        }
    }

    suspend fun signOut() {
        markEnded(false)
        val current = session ?: return
        set(null)
        auth.signOut(current.accessToken)
    }

    private fun <T : AuthSession?> set(value: T): T {
        // If the phone can't store it, the sign-in still works until the app closes.
        runCatching { store.save(value) }
        session = value
        userId.value = value?.userId
        if (value != null) markEnded(false)
        return value
    }

    private fun markEnded(value: Boolean) {
        ended = value
        store.ended = value
    }
}

/**
 * Keeps the session in SharedPreferences, encrypted with an AES-GCM key that never leaves the
 * Android Keystore. Backups are off for the whole app, so the session stays on this device.
 */
class KeystoreSessionStore(private val prefs: SharedPreferences) : SessionStore {
    override var ended: Boolean
        get() = prefs.getBoolean(ENDED, false)
        set(value) = prefs.edit { putBoolean(ENDED, value) }

    override fun load(): AuthSession? {
        val stored = prefs.getString(KEY, null) ?: return null
        return try {
            open(stored)
        } catch (_: Exception) {
            // The Keystore can fail for a moment, such as just after boot, so try again.
            try {
                open(stored)
            } catch (e: Exception) {
                // Only a session that can never be read again is dropped; otherwise the next launch tries.
                if (unreadable(e)) prefs.edit { remove(KEY); putBoolean(ENDED, true) }
                null
            }
        }
    }

    private fun open(stored: String): AuthSession {
        val bytes = Base64.decode(stored, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, IV_SIZE))
        return decode(String(cipher.doFinal(bytes, IV_SIZE, bytes.size - IV_SIZE)))
    }

    /** The key was reset or the data is corrupt, rather than the Keystore being busy. */
    private fun unreadable(e: Exception) = e is AEADBadTagException || e is KeyPermanentlyInvalidatedException ||
        e is RuntimeException && e !is ProviderException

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
        const val ENDED = "ended"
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
