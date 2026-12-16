package com.akadi.studenthub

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
        setContent {
            AkadiTheme(textScale = settings.textScale) {
                AkadiApp(openRoute = openRoute, onOpened = { openRoute = null })
            }
        }
    }
}
