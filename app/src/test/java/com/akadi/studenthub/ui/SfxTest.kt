package com.akadi.studenthub.ui

import android.media.AudioManager
import android.view.HapticFeedbackConstants
import com.akadi.studenthub.ui.components.Sfx
import com.akadi.studenthub.ui.components.hapticFor
import com.akadi.studenthub.ui.components.soundAllowed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SfxTest {
    @Test
    fun soundsPlayOnlyWhenOnAndTheRingerIsNormal() {
        assertTrue(soundAllowed(1, AudioManager.RINGER_MODE_NORMAL))
        assertFalse(soundAllowed(0, AudioManager.RINGER_MODE_NORMAL))
        assertFalse(soundAllowed(1, AudioManager.RINGER_MODE_SILENT))
        assertFalse(soundAllowed(1, AudioManager.RINGER_MODE_VIBRATE))
    }

    @Test
    fun hapticsFallBackOnOlderPhones() {
        assertEquals(HapticFeedbackConstants.CONFIRM, hapticFor(Sfx.Finish, sdk = 30))
        assertEquals(HapticFeedbackConstants.CONTEXT_CLICK, hapticFor(Sfx.Finish, sdk = 26))
        assertEquals(HapticFeedbackConstants.REJECT, hapticFor(Sfx.Error, sdk = 34))
        assertEquals(HapticFeedbackConstants.LONG_PRESS, hapticFor(Sfx.Error, sdk = 29))
        assertNull(hapticFor(Sfx.Chime, sdk = 34))
        assertNull(hapticFor(Sfx.Intro, sdk = 34))
        assertEquals(HapticFeedbackConstants.CONFIRM, hapticFor(Sfx.Synced, sdk = 30))
        assertEquals(HapticFeedbackConstants.CLOCK_TICK, hapticFor(Sfx.Tap, sdk = 34))
    }
}
