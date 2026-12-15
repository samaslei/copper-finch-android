package com.akadi.studenthub.ui.screens.profile

import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Switch
import com.akadi.studenthub.ui.screens.start.LocalCoach
import com.akadi.studenthub.ui.screens.start.CoachEvent
import com.akadi.studenthub.data.sync.FeedbackReport
import java.time.Instant
import java.time.Duration
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import com.akadi.studenthub.data.sync.SyncException
import com.akadi.studenthub.data.sync.Sync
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
import androidx.compose.runtime.rememberCoroutineScope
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
import com.akadi.studenthub.data.auth.Account
import com.akadi.studenthub.ui.screens.addsubject.Counter
import com.akadi.studenthub.ui.theme.AkColor
import kotlinx.coroutines.launch

/** Notices for what the app ships; the fonts also carry theirs in their metadata (OFL 1.1). */
private val NOTICES = listOf(
    Notice("Bricolage Grotesque", "Copyright 2022 The Bricolage Grotesque Project Authors.", "SIL Open Font License 1.1", "https://openfontlicense.org"),
    Notice("Figtree", "Copyright 2022 The Figtree Project Authors.", "SIL Open Font License 1.1", "https://openfontlicense.org"),
    Notice("AndroidX, Jetpack Compose, Room, Kotlin", "Copyright The Android Open Source Project and JetBrains.", "Apache License 2.0", "https://www.apache.org/licenses/LICENSE-2.0"),
)

internal data class Notice(val name: String, val copyright: String, val license: String, val link: String)

/** One entry per licence, in first-seen order, so a shared licence is listed once. */
internal fun noticesByLicense(notices: List<Notice>): Map<String, List<Notice>> = notices.groupBy { it.license }

@Composable
fun ProfileScreen(
    settings: Settings,
    account: Account,
    sync: Sync,
    onClearAll: () -> Unit,
    onDeleteAccount: suspend () -> Unit,
    onSendFeedback: suspend (FeedbackReport) -> Unit,
    onReplayTour: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var askDelete by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var deleteError by rememberSaveable { mutableStateOf<String?>(null) }
    var askClear by rememberSaveable { mutableStateOf(false) }
    var signingIn by rememberSaveable { mutableStateOf(false) }
    var giving by rememberSaveable { mutableStateOf(false) }
    var reading by rememberSaveable { mutableStateOf<LegalDoc?>(null) }
    var thanked by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val coach = LocalCoach.current
    val uri = LocalUriHandler.current

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Profile", style = MaterialTheme.typography.displayMedium, modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() })

        Card {
            val session = account.session
            if (session != null) {
                Text("Signed in", style = MaterialTheme.typography.titleLarge)
                Text(session.email, style = MaterialTheme.typography.bodyLarge)
                val status = when {
                    !sync.configured -> "Sync isn't set up in this build. Your records are on this phone."
                    sync.running -> "Syncing…"
                    sync.error != null -> sync.error!!
                    sync.lastSynced != null -> "Backed up · last synced ${syncedAgo(sync.lastSynced!!)}"
                    else -> "Not synced yet."
                }
                Text(
                    status,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (sync.error != null && !sync.running) AkColor.Error else AkColor.Muted,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (sync.configured) {
                        TextButton(onClick = { scope.launch { sync.run() } }, enabled = !sync.running, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("Sync now", style = MaterialTheme.typography.labelLarge, color = AkColor.Primary)
                        }
                    }
                    TextButton(onClick = { scope.launch { account.signOut() } }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Sign out", style = MaterialTheme.typography.labelLarge, color = AkColor.Primary)
                    }
                }
            } else {
                Text("Guest", style = MaterialTheme.typography.titleLarge)
                Text("Everything stays on this phone.", style = MaterialTheme.typography.bodyLarge)
                if (account.configured) {
                    TextButton(onClick = { signingIn = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Sign in with email", style = MaterialTheme.typography.labelLarge, color = AkColor.Primary)
                    }
                } else {
                    Text("Sign-in isn't set up in this build.", style = MaterialTheme.typography.bodyMedium, color = AkColor.Muted)
                }
            }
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
            onLess = { settings.midtermWeight = w - 5; coach(CoachEvent.SettingChanged) }, onMore = { settings.midtermWeight = w + 5; coach(CoachEvent.SettingChanged) },
            note = "Midterm / final for new subjects. Each subject can still change its own.",
        )

        Section("Sound")
        Card {
            val on = settings.sound == 1
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(on, role = Role.Switch) { settings.sound = if (it) 1 else 0 },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Sounds", style = MaterialTheme.typography.bodyLarge)
                    Text("Short sounds for ticks, grades and focus. Off when your phone is on silent.", style = MaterialTheme.typography.bodySmall, color = AkColor.Muted)
                }
                Switch(on, onCheckedChange = null, colors = SwitchDefaults.colors(checkedTrackColor = AkColor.Primary))
            }
        }

        Section("Accessibility")
        val size = settings.textSize
        Counter(
            "Text size", Settings.TEXT_SIZES[size.coerceIn(Settings.TEXT_SIZES.indices)], "Smaller text", "Bigger text",
            canLess = size > 0, canMore = size < Settings.TEXT_SIZES.lastIndex,
            onLess = { settings.textSize = size - 1 }, onMore = { settings.textSize = size + 1 },
            note = "Adds to your phone's own font size.",
        )
        Card {
            val on = settings.highContrast == 1
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(on, role = Role.Switch) { settings.highContrast = if (it) 1 else 0 },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("High contrast", style = MaterialTheme.typography.bodyLarge)
                    Text("Darker text, accents and borders.", style = MaterialTheme.typography.bodySmall, color = AkColor.Muted)
                }
                Switch(on, onCheckedChange = null, colors = SwitchDefaults.colors(checkedTrackColor = AkColor.Primary))
            }
        }

        Section("Help and feedback")
        Card {
            LinkRow("Replay the guide", "Walk through every feature again.", onReplayTour)
            HorizontalDivider(color = AkColor.Outline)
            val canSend = account.session != null && sync.configured
            LinkRow(
                "Send feedback or report a bug",
                when {
                    canSend -> "Found a bug or have an idea? Tell the team."
                    account.session == null -> "Sign in to send a report from the app."
                    else -> "Sending reports isn't set up in this build."
                },
                onClick = if (canSend) ({ giving = true; thanked = false }) else null,
            )
            if (thanked) {
                Text("Thank you, your report was received.", style = MaterialTheme.typography.bodyMedium, color = AkColor.Muted, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
        }

        Section("Your data")
        Card {
            Text(
                "Your terms, grades, tasks and focus sessions are stored in this app's private storage. " +
                    "Akadi uses the network only if you sign in: then your email goes to its sign-in provider, " +
                    "Supabase, and your records are backed up to your Akadi account so they can sync. Nothing is " +
                    "shared, sold or tracked. Clearing data removes the records from this phone and signs you out; " +
                    "deleting your account also removes the backup.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Row {
                TextButton(onClick = { reading = LegalDoc.Privacy }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Privacy Policy", style = MaterialTheme.typography.labelLarge, color = AkColor.Primary)
                }
                TextButton(onClick = { reading = LegalDoc.Terms }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Terms of Use", style = MaterialTheme.typography.labelLarge, color = AkColor.Primary)
                }
            }
            TextButton(onClick = { askClear = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Clear all data…", style = MaterialTheme.typography.labelLarge, color = AkColor.Error)
            }
            if (account.session != null && sync.configured) {
                TextButton(onClick = { askDelete = true; deleteError = null }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Delete account…", style = MaterialTheme.typography.labelLarge, color = AkColor.Error)
                }
            }
        }

        Section("Open-source notices")
        Card {
            noticesByLicense(NOTICES).entries.forEachIndexed { i, (license, libs) ->
                if (i > 0) HorizontalDivider(color = AkColor.Outline)
                var open by rememberSaveable(license) { mutableStateOf(false) }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable(role = Role.Button, onClickLabel = if (open) "Hide notices" else "Show notices") { open = !open }
                        .semantics { stateDescription = if (open) "Expanded" else "Collapsed" },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                        Text(license, style = MaterialTheme.typography.bodyLarge)
                        Text(libs.joinToString(", ") { it.name }, style = MaterialTheme.typography.bodySmall, color = AkColor.Muted)
                    }
                    Icon(if (open) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown, contentDescription = null, tint = AkColor.Muted)
                }
                if (open) {
                    libs.forEach {
                        Text(it.name, style = MaterialTheme.typography.titleSmall)
                        Text(it.copyright, style = MaterialTheme.typography.bodySmall, color = AkColor.Muted)
                    }
                    TextButton(onClick = { uri.openUri(libs.first().link) }, modifier = Modifier.heightIn(min = 48.dp)) {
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

    if (signingIn) SignInSheet(account, onDismiss = { signingIn = false })

    if (askDelete) {
        AlertDialog(
            onDismissRequest = { if (!deleting) askDelete = false },
            title = { Text("Delete your account?") },
            text = {
                Text(
                    deleteError ?: "Your Akadi account and its backup are deleted for good, and this phone is cleared " +
                        "and signed out. This can't be undone.",
                    color = if (deleteError != null) AkColor.Error else AkColor.Ink,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !deleting,
                    onClick = {
                        deleting = true
                        scope.launch {
                            try {
                                onDeleteAccount()
                                askDelete = false
                            } catch (e: SyncException) {
                                deleteError = e.message
                            } finally {
                                deleting = false
                            }
                        }
                    },
                ) { Text(if (deleting) "Deleting…" else "Delete account", color = AkColor.Error, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { askDelete = false }, enabled = !deleting) { Text("Keep my account") } },
            containerColor = AkColor.Bg,
        )
    }

    if (askClear) {
        AlertDialog(
            onDismissRequest = { askClear = false },
            title = { Text("Clear all data?") },
            text = { Text("Every semester, grade, task and focus session on this phone is deleted, settings go back to their defaults, and you're signed out. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = { askClear = false; onClearAll() }) {
                    Text("Clear everything", color = AkColor.Error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { askClear = false }) { Text("Keep my data") } },
            containerColor = AkColor.Bg,
        )
    }
    reading?.let { LegalDocDialog(it, onClose = { reading = null }) }
    if (giving) {
        FeedbackSheet(onSend = onSendFeedback, onSent = { giving = false; thanked = true }, onDismiss = { giving = false })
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

/** A tappable settings row: title, a short note and a chevron. Without [onClick] it's shown as unavailable. */
@Composable
private fun LinkRow(title: String, note: String, onClick: (() -> Unit)?) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = if (onClick != null) AkColor.Ink else AkColor.Muted)
            Text(note, style = MaterialTheme.typography.bodySmall, color = AkColor.Muted)
        }
        if (onClick != null) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = AkColor.Muted)
    }
}

@Composable
private fun Row2(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.titleSmall)
    }
}

/** "just now", "5 min ago", "3 h ago", or the date. */
internal fun syncedAgo(iso: String, now: Instant = Instant.now()): String {
    val minutes = Duration.between(Instant.parse(iso), now).toMinutes()
    return when {
        minutes < 1 -> "just now"
        minutes < 60 -> "$minutes min ago"
        minutes < 24 * 60 -> "${minutes / 60} h ago"
        else -> iso.take(10)
    }
}
