package com.akadi.studenthub.ui.components

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.annotation.RawRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import com.akadi.studenthub.R

/** The app's short sounds, each with the touch feedback that goes with it. Made by tools/make_sfx.py. */
enum class Sfx(@RawRes val res: Int) {
    Tick(R.raw.sfx_tick),
    Save(R.raw.sfx_save),
    Start(R.raw.sfx_start),
    Chime(R.raw.sfx_chime),
    Finish(R.raw.sfx_finish),
    Error(R.raw.sfx_error),
    Blip(R.raw.sfx_blip),
    Tap(R.raw.sfx_tap),
    Open(R.raw.sfx_open),
    Close(R.raw.sfx_close),
    Undo(R.raw.sfx_undo),
    Delete(R.raw.sfx_delete),
    Synced(R.raw.sfx_synced),
    Intro(R.raw.sfx_intro),
}

/** Sounds play only when the student left Sounds on and the phone isn't on silent or vibrate. */
fun soundAllowed(soundSetting: Int, ringerMode: Int) = soundSetting == 1 && ringerMode == AudioManager.RINGER_MODE_NORMAL

/** The haptic for a sound, or null for none; the phone's own touch feedback setting still applies. */
fun hapticFor(sfx: Sfx, sdk: Int = Build.VERSION.SDK_INT): Int? = when (sfx) {
    Sfx.Tick, Sfx.Save, Sfx.Tap, Sfx.Undo, Sfx.Blip -> HapticFeedbackConstants.CLOCK_TICK
    Sfx.Start, Sfx.Open, Sfx.Close -> HapticFeedbackConstants.CONTEXT_CLICK
    Sfx.Delete -> HapticFeedbackConstants.LONG_PRESS
    Sfx.Finish, Sfx.Synced -> if (sdk >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.CONTEXT_CLICK
    Sfx.Error -> if (sdk >= Build.VERSION_CODES.R) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
    Sfx.Chime, Sfx.Intro -> null
}

private class SfxPlayer(context: Context) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()
    private val ids = Sfx.entries.associateWith { pool.load(context, it.res, 1) }

    fun play(sfx: Sfx) {
        pool.play(ids.getValue(sfx), VOLUME, VOLUME, 1, 0, 1f)
    }

    fun release() = pool.release()

    private companion object {
        const val VOLUME = 0.6f
    }
}

/** Plays a sound and its haptic. Screens call it through [LocalSfx]. */
val LocalSfx = staticCompositionLocalOf<(Sfx) -> Unit> { {} }

@Composable
fun rememberSfx(soundSetting: () -> Int): (Sfx) -> Unit {
    val context = LocalContext.current.applicationContext
    val view = LocalView.current
    val player = remember { SfxPlayer(context) }
    DisposableEffect(player) { onDispose { player.release() } }
    val audio = remember { context.getSystemService(AudioManager::class.java) }
    return remember(view) {
        { sfx ->
            if (soundAllowed(soundSetting(), audio.ringerMode)) player.play(sfx)
            hapticFor(sfx)?.let { view.performHapticFeedback(it) }
        }
    }
}
