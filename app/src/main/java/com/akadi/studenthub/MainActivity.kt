package com.akadi.studenthub

import com.akadi.studenthub.ui.components.animationsOff
import com.akadi.studenthub.ui.components.LaunchIntro
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.Box
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.akadi.studenthub.reminders.ClassReminders
import com.akadi.studenthub.ui.navigation.AkadiApp
import com.akadi.studenthub.ui.theme.AkColor
import com.akadi.studenthub.ui.theme.AkadiTheme
import com.akadi.studenthub.ui.components.Sfx
import com.akadi.studenthub.ui.components.rememberSfx

class MainActivity : ComponentActivity() {
    /** A tab to open, from a tapped reminder. */
    private var openRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val settings = (application as AkadiApplication).container.settings
        AkColor.highContrast = { settings.highContrast == 1 }
        if (savedInstanceState == null) openRoute = intent.getStringExtra(ClassReminders.EXTRA_OPEN)
        addOnNewIntentListener { openRoute = it.getStringExtra(ClassReminders.EXTRA_OPEN) }
        val fresh = savedInstanceState == null
        setContent {
            AkadiTheme(textScale = settings.textScale) {
                var intro by rememberSaveable { mutableStateOf(fresh && openRoute == null) }
                val still = animationsOff()
                Box {
                    AkadiApp(openRoute = openRoute, onOpened = { openRoute = null })
                    if (intro && !still) {
                        val sfx = rememberSfx { settings.sound }
                        LaunchIntro(onDone = { intro = false }, onChime = { sfx(Sfx.Intro) })
                    }
                }
            }
        }
    }
}
