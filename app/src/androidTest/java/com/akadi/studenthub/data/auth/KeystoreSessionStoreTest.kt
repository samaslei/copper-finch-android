package com.akadi.studenthub.data.auth

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class KeystoreSessionStoreTest {
    private val prefs = ApplicationProvider.getApplicationContext<Context>()
        .getSharedPreferences("session-test", Context.MODE_PRIVATE).also { it.edit().clear().commit() }
    private val session = AuthSession("secret-access", "secret-refresh", 1_800_000_000, "user-1", "sam@example.com")

    @Test
    fun roundTripsAndStoresNoPlainText() {
        KeystoreSessionStore(prefs).save(session)
        assertEquals(session, KeystoreSessionStore(prefs).load())
        val raw = prefs.all.values.joinToString()
        assertFalse(raw.contains("secret") || raw.contains("sam@example.com"))
    }

    @Test
    fun clearingAndCorruptDataGiveNoSession() {
        val store = KeystoreSessionStore(prefs)
        store.save(session)
        store.save(null)
        assertNull(store.load())
        prefs.edit().putString("session", "not-encrypted").commit()
        assertNull(store.load())
    }
}
