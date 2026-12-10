package com.akadi.studenthub.ui.screens.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.akadi.studenthub.BuildConfig
import com.akadi.studenthub.data.Settings
import com.akadi.studenthub.ui.screens.addsubject.Counter
import com.akadi.studenthub.ui.theme.AkColor

/** Notices for what the app ships; the fonts also carry theirs in their metadata (OFL 1.1). */
private val NOTICES = listOf(
    Triple("Bricolage Grotesque", "Copyright 2022 The Bricolage Grotesque Project Authors. SIL Open Font License 1.1.", "https://openfontlicense.org"),
    Triple("Figtree", "Copyright 2022 The Figtree Project Authors. SIL Open Font License 1.1.", "https://openfontlicense.org"),
    Triple("AndroidX, Jetpack Compose, Room, Kotlin", "Copyright The Android Open Source Project and JetBrains. Apache License 2.0.", "https://www.apache.org/licenses/LICENSE-2.0"),
)

@Composable
fun ProfileScreen(settings: Settings, onClearAll: () -> Unit, modifier: Modifier = Modifier) {
    var askClear by rememberSaveable { mutableStateOf(false) }
    val uri = LocalUriHandler.current

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Profile", style = MaterialTheme.typography.displayMedium, modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() })

        Card {
            Text("Guest", style = MaterialTheme.typography.titleLarge)
            Text("Everything stays on this phone.", style = MaterialTheme.typography.bodyLarge)
            Text(
                "Sign-in, backup and sync arrive in a later release. Your records are safe here until then.",
                style = MaterialTheme.typography.bodyMedium,
                color = AkColor.Muted,
            )
        }

        Section("Grading")
        Card {
            Row2("Scale", "1.00 best · 5.00 fail")
            Row2("Passing grade", "3.00")
        }
        val w = settings.midtermWeight
        Counter(
            "Default weights", "$w / ${100 - w}", "Less midterm weight", "More midterm weight",
            canLess = w > 0, canMore = w < 100,
            onLess = { settings.midtermWeight = w - 5 }, onMore = { settings.midtermWeight = w + 5 },
            note = "Midterm / final for new subjects. Each subject can still change its own.",
        )

        Section("Focus")
        val p = settings.pomodoroMinutes
        Counter(
            "Pomodoro length", "$p minutes", "Shorter", "Longer",
            canLess = p > 5, canMore = p < 90,
            onLess = { settings.pomodoroMinutes = p - 5 }, onMore = { settings.pomodoroMinutes = p + 5 },
        )
        val b = settings.breakMinutes
        Counter(
            "Break length", "$b minutes", "Shorter break", "Longer break",
            canLess = b > 1, canMore = b < 30,
            onLess = { settings.breakMinutes = b - 1 }, onMore = { settings.breakMinutes = b + 1 },
            note = "Used by sessions you start from now on.",
        )

        Section("Your data")
        Card {
            Text(
                "Akadi has no account yet and doesn't use the network. Your terms, grades, tasks and focus sessions " +
                    "are stored only in this app's private storage. Nothing is collected, shared or tracked. " +
                    "Uninstalling the app or clearing its data removes them.",
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(onClick = { askClear = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Clear all data…", style = MaterialTheme.typography.labelLarge, color = AkColor.Error)
            }
        }

        Section("Open-source notices")
        Card {
            NOTICES.forEach { (name, notice, link) ->
                Column {
                    Text(name, style = MaterialTheme.typography.titleSmall)
                    Text(notice, style = MaterialTheme.typography.bodySmall, color = AkColor.Muted)
                    TextButton(onClick = { uri.openUri(link) }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Read the license", style = MaterialTheme.typography.labelLarge, color = AkColor.Primary)
                    }
                }
            }
        }

        Text(
            "Akadi: Student Hub · ${BuildConfig.VERSION_NAME}\nGrades shown are planning estimates, not your official record.",
            style = MaterialTheme.typography.bodySmall,
            color = AkColor.Muted,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }

    if (askClear) {
        AlertDialog(
            onDismissRequest = { askClear = false },
            title = { Text("Clear all data?") },
            text = { Text("Every semester, grade, task and focus session on this phone is deleted, and settings go back to their defaults. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = { askClear = false; onClearAll() }) {
                    Text("Clear everything", color = AkColor.Error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { askClear = false }) { Text("Keep my data") } },
            containerColor = AkColor.Bg,
        )
    }
}

@Composable
private fun Section(title: String) {
    Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 4.dp, top = 4.dp).semantics { heading() })
}

@Composable
private fun Card(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(28.dp), color = AkColor.SurfaceLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
private fun Row2(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.titleSmall)
    }
}
