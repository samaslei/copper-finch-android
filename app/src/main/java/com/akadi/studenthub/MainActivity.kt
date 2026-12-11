package com.akadi.studenthub

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.akadi.studenthub.ui.navigation.AkadiApp
import com.akadi.studenthub.ui.theme.AkColor
import com.akadi.studenthub.ui.theme.AkadiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val settings = (application as AkadiApplication).container.settings
        AkColor.highContrast = { settings.highContrast == 1 }
        setContent {
            AkadiTheme(textScale = settings.textScale) {
                AkadiApp()
            }
        }
    }
}
