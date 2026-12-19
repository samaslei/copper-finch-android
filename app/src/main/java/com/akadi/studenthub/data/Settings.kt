package com.akadi.studenthub.data

import android.content.SharedPreferences
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.edit
import com.akadi.studenthub.grading.Weights
import java.math.BigDecimal
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/** Small user preferences, kept in SharedPreferences and observable by Compose. */
class Settings(private val prefs: SharedPreferences) {
    // Declared before the delegates below, which register their reset here.
    private val all = mutableListOf<() -> Unit>()

    var midtermWeight by pref("midterm_weight", 40)
    var pomodoroMinutes by pref("pomodoro_minutes", 25)
    var breakMinutes by pref("break_minutes", 5)

    /** 1 once the first-run guide was finished or skipped; clearing all data shows it again. */
    var tourDone by pref("tour_done", 0)

    /** 0 while the guide's welcome is showing, else the 1-based guide step the student is on. */
    var tourStep by pref("tour_step", 0)

    /** versionCode whose What's new the student last saw; set on first run so new installs skip it. */
    var seenVersion by pref("seen_version", 0)

    /** 1 plays the app's short sounds; they're still skipped when the phone is on silent or vibrate. */
    var sound by pref("sound", 1)

    /** 1 lets the app's taps and confirmations vibrate; the phone's own touch feedback setting still applies. */
    var haptics by pref("haptics", 1)

    private val savedScale = mutableStateOf(
        prefs.getString("default_scale", null)?.let { runCatching { ScoreSheet.fromJson(it).scale }.getOrNull() } ?: GradeScale.DEFAULT,
    ).also { s -> all += { s.value = GradeScale.DEFAULT } }

    /** The permutation (percent to grade) subjects use until they have their own. */
    var scale: GradeScale
        get() = savedScale.value
        set(value) {
            savedScale.value = value
            // kept in a score sheet's JSON, which already knows how to write a scale
            prefs.edit { putString("default_scale", ScoreSheet(scale = value).toJson()) }
        }

    /** 0 Default, 1 Large, 2 Largest; scales all text on top of the phone's font size. */
    var textSize by pref("text_size", 0)

    /** 1 darkens secondary text, accents and borders for stronger contrast. */
    var highContrast by pref("high_contrast", 0)

    /** Home's card order and hidden cards, as packed by HomeLayout.encode; 0 means the usual layout. */
    var homeOrder by pref("home_order", 0)
    var homeHidden by pref("home_hidden", 0)

    /** 1 once the student has held a Home card, so the tip about it stops showing. */
    var homeEditSeen by pref("home_edit_seen", 0)

    /** 1 once Android 13+ asked about notifications for class reminders, so saving a class doesn't ask again. */
    var notifyAsked by pref("notify_asked", 0)

    val textScale get() = TEXT_SCALES[textSize.coerceIn(TEXT_SCALES.indices)]

    val weights get() = Weights(BigDecimal(midtermWeight), BigDecimal(100 - midtermWeight))

    fun reset() {
        prefs.edit { clear() }
        all.forEach { it() }
    }

    private fun pref(key: String, default: Int) = object : ReadWriteProperty<Any?, Int> {
        private val state = mutableIntStateOf(prefs.getInt(key, default)).also { s -> all += { s.intValue = default } }
        override fun getValue(thisRef: Any?, property: KProperty<*>) = state.intValue
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: Int) {
            state.intValue = value
            prefs.edit { putInt(key, value) }
        }
    }

    companion object {
        val TEXT_SCALES = listOf(1f, 1.15f, 1.3f)
        val TEXT_SIZES = listOf("Default", "Large", "Largest")
    }
}
