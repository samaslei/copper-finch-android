package com.akadi.studenthub.ui.screens.home

import org.junit.Assert.assertEquals
import org.junit.Test

class AccountLabelTest {
    @Test
    fun saysWhatTheAccountIsDoing() {
        // A guest stays a guest, whatever an earlier account left behind.
        assertEquals("Guest · Sync", accountLabel(signedIn = false, failed = true, synced = true))
        assertEquals("Signed out", accountLabel(signedIn = false, failed = false, synced = false, ended = true))
        assertEquals("Signed in", accountLabel(signedIn = true, failed = false, synced = false))
        assertEquals("Backed up", accountLabel(signedIn = true, failed = false, synced = true))
        assertEquals("Sync failed", accountLabel(signedIn = true, failed = true, synced = true))
    }
}
