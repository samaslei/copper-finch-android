package com.akadi.studenthub.ui.screens.profile

import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import com.akadi.studenthub.data.GradeScale
import com.akadi.studenthub.data.Term
import com.akadi.studenthub.data.termProgress
import com.akadi.studenthub.ui.screens.subject.ScaleDialog
import com.akadi.studenthub.ui.screens.subjects.TermDatesSheet
import java.time.LocalDate
import com.akadi.studenthub.ui.screens.start.Target
import com.akadi.studenthub.ui.screens.start.coachTarget
import kotlinx.coroutines.delay
import com.akadi.studenthub.ui.components.animationsOff
import androidx.compose.ui.draw.rotate
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Check
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.LinearEasing
import com.akadi.studenthub.ui.components.OutlinedButton
import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.setValue

import androidx.compose.runtime.getValue

import com.akadi.studenthub.ui.components.Button

import androidx.compose.ui.semantics.clearAndSetSemantics

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi

import androidx.compose.material3.toShape

import androidx.compose.material3.MaterialShapes

import androidx.compose.ui.draw.clip

import androidx.compose.foundation.layout.size

import androidx.compose.foundation.layout.Box

import androidx.compose.foundation.background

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
import com.akadi.studenthub.ui.components.akSwitchColors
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
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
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
import com.akadi.studenthub.ui.components.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.akadi.studenthub.ui.components.LocalSfx
import com.akadi.studenthub.ui.components.Sfx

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
    /** The semester being worked on; null before the first one. */
    term: Term?,
    onSetDates: (String, LocalDate?, LocalDate?) -> Unit,
    onClearAll: () -> Unit,
    onDeleteAccount: suspend () -> Unit,
    onSendFeedback: suspend (FeedbackReport) -> Unit,
    onReplayTour: () -> Unit,
    /** Which side shows: the account, or Settings. */
    inSettings: Boolean,
    onSettings: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var askDelete by rememberSaveable { mutableStateOf(false) }
    // not saved: rotating cancels the request, so a saved true would never clear
    var deleting by remember { mutableStateOf(false) }
    var deleteError by rememberSaveable { mutableStateOf<String?>(null) }
    var askClear by rememberSaveable { mutableStateOf(false) }
    // true creates an account, false signs in to one
    var signing by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var dating by rememberSaveable { mutableStateOf(false) }
    var editScale by rememberSaveable { mutableStateOf(false) }
    var giving by rememberSaveable { mutableStateOf(false) }
    var reading by rememberSaveable { mutableStateOf<LegalDoc?>(null) }
    var thanked by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val sfx = LocalSfx.current
    val coach = LocalCoach.current
    val uri = LocalUriHandler.current

    BackHandler(inSettings) { onSettings(false) }
    // Each side keeps its own scroll, so coming back lands where you left.
    val sides = modifier.fillMaxSize()
    val inside = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 24.dp)
    val mainScroll = rememberScrollState()
    if (!inSettings) Column(sides.verticalScroll(mainScroll).then(inside), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Profile", style = MaterialTheme.typography.displayMedium, modifier = Modifier.weight(1f).padding(horizontal = 4.dp).semantics { heading() })
            IconButton(
                onClick = { onSettings(true) },
                colors = IconButtonDefaults.iconButtonColors(containerColor = AkColor.Surface, contentColor = AkColor.Ink),
            ) { Icon(Icons.Outlined.Settings, contentDescription = "Settings") }
        }

        AccountCard {
            val session = account.session
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar((session?.email ?: "Guest").first().uppercaseChar())
                Column {
                    Text(if (session != null) "Signed in" else "Guest", style = MaterialTheme.typography.titleLarge)
                    Text(
                        session?.email ?: if (account.ended) "You were signed out. Sign in again to see your account's records." else "Everything stays on this phone.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            if (session != null) {
                val status = when {
                    !sync.configured -> "Sync isn't set up in this build. Your records are on this phone."
                    sync.running -> "Syncing…"
                    sync.error != null -> sync.error!!
                    sync.waiting > 0 -> "Backed up, except ${sync.waiting} record(s) Akadi's server can't take yet. They're safe on this phone and will back up after its next update."
                    sync.lastSynced != null -> "Backed up · last synced ${syncedAgo(sync.lastSynced!!)}"
                    else -> "Not synced yet."
                }
                Text(
                    status,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (sync.error != null && !sync.running) AkColor.Error else AkColor.OnPrimaryContainer,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                // Real buttons, not text links: Sync now is filled, Sign out stays outlined so the riskier action is the quieter one.
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (sync.configured) {
                        Button(
                            onClick = { scope.launch { sync.run(); sfx(if (sync.error == null) Sfx.Synced else Sfx.Error) } },
                            enabled = !sync.running,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = AkColor.Primary, contentColor = AkColor.OnPrimary),
                        ) { SyncLabel(sync.running, ok = sync.error == null) }
                    }
                    OutlinedButton(
                        onClick = { scope.launch { account.signOut() } },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.5.dp, AkColor.Primary),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AkColor.Primary),
                    ) { Text("Sign out", style = MaterialTheme.typography.labelLarge) }
                }
            } else if (account.configured) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { signing = false },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = AkColor.Primary, contentColor = AkColor.OnPrimary),
                    ) { Text("Sign in", style = MaterialTheme.typography.labelLarge) }
                    OutlinedButton(
                        onClick = { signing = true },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.5.dp, AkColor.Primary),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AkColor.Primary),
                    ) { Text("Create account", style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center) }
                }
            } else {
                Text("Sign-in isn't set up in this build.", style = MaterialTheme.typography.bodyMedium)
            }
        }

        if (term != null) Semester(term, onDates = { dating = true })

        Group("Grading") {
            val w = settings.midtermWeight
            Box(Modifier.coachTarget(Target.Weights)) { Counter(
                "Default weights", "$w / ${100 - w}", "Less midterm weight", "More midterm weight",
                canLess = w > 0, canMore = w < 100,
                onLess = { settings.midtermWeight = w - 5; coach(CoachEvent.SettingChanged) }, onMore = { settings.midtermWeight = w + 5; coach(CoachEvent.SettingChanged) },
                note = "Midterm / final for new subjects. Each subject can still change its own.",
                color = Color.White,
            ) }
            Card {
                LinkRow("Default permutation", if (settings.scale == GradeScale.DEFAULT) "The percent you need for each grade, for new subjects." else "Your own percents, for new subjects.") { editScale = true }
            }
        }

    } else Column(sides.verticalScroll(rememberScrollState()).then(inside), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconButton(
                onClick = { onSettings(false) },
                colors = IconButtonDefaults.iconButtonColors(containerColor = AkColor.Surface, contentColor = AkColor.Ink),
            ) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back to Profile") }
            Text("Settings", style = MaterialTheme.typography.displaySmall, modifier = Modifier.semantics { heading() })
        }

        Group("Sound and touch") {
            Card {
                val on = settings.sound == 1
                SwitchRow("Sounds", "Short sounds for ticks, grades and focus. Off when your phone is on silent.", on) { settings.sound = if (it) 1 else 0 }
                HorizontalDivider(color = RowLine)
                SwitchRow("Haptic feedback", "Small vibrations when you tap, tick and save.", settings.haptics == 1) { settings.haptics = if (it) 1 else 0 }
            }
        }

        Group("Accessibility") {
            val size = settings.textSize
            Counter(
                "Text size", Settings.TEXT_SIZES[size.coerceIn(Settings.TEXT_SIZES.indices)], "Smaller text", "Bigger text",
                canLess = size > 0, canMore = size < Settings.TEXT_SIZES.lastIndex,
                onLess = { settings.textSize = size - 1 }, onMore = { settings.textSize = size + 1 },
                note = "Adds to your phone's own font size.",
                color = Color.White,
            )
            Card {
                SwitchRow("High contrast", "Darker text, accents and borders.", settings.highContrast == 1) { settings.highContrast = if (it) 1 else 0 }
            }
        }

        Group("Help and feedback") {
            val canSend = account.session != null && sync.configured
            Card {
                LinkRow("Replay the guide", "Walk through every feature again.") { onSettings(false); onReplayTour() }
                HorizontalDivider(color = RowLine)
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
        }

        Group("Your data") {
            Card {
                Text(
                    "Your terms, grades, tasks and focus sessions are stored in this app's private storage. " +
                        "Akadi uses the network only if you sign in: then your email goes to its sign-in provider, " +
                        "Supabase, and your records are backed up to your Akadi account so they can sync. Nothing is " +
                        "shared, sold or tracked. Clearing data removes the records from this phone and signs you out; " +
                        "deleting your account also removes the backup.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 8.dp),
                )
                CardActions {
                    CardTextButton("Privacy Policy") { reading = LegalDoc.Privacy }
                    CardTextButton("Terms of Use") { reading = LegalDoc.Terms }
                }
            }
            Card {
                CardActions { CardTextButton("Clear all data…", color = AkColor.Error) { askClear = true } }
                if (account.session != null && sync.configured) {
                    CardActions { CardTextButton("Delete account…", color = AkColor.Error) { askDelete = true; deleteError = null } }
                }
            }
        }

        Group("Open-source notices") {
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
                        CardActions { CardTextButton("Read the license") { uri.openUri(libs.first().link) } }
                    }
                }
            }
        }

        Text(
            "Akadi: Student Hub · ${BuildConfig.VERSION_NAME}\nMade by Team Copper Finch · akadii.team@gmail.com",
            style = MaterialTheme.typography.bodySmall,
            color = AkColor.Muted,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }

    signing?.let { create -> SignInSheet(account, create, onDismiss = { signing = null }) }
    if (dating && term != null) TermDatesSheet(term, onSave = { start, end -> dating = false; onSetDates(term.id, start, end) }, onDismiss = { dating = false })
    if (editScale) ScaleDialog(
        settings.scale,
        note = "For new subjects, and ones without scores yet. Each subject can still have its own.",
        onSave = { settings.scale = it; editScale = false },
        onDismiss = { editScale = false },
        onReset = if (settings.scale == GradeScale.DEFAULT) null else { { settings.scale = GradeScale.DEFAULT; editScale = false } },
    )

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

private val RowLine = Color(0xFFF1E4DE)

/** The semester at a glance: which one, its subjects, and how far through its dates today is. */
@Composable
private fun Semester(term: Term, onDates: () -> Unit) {
    val taking = term.subjects.filter { !it.dropped }
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Fact("Current semester", term.label.substringBeforeLast(' '), term.label.substringAfterLast(' '), Modifier.weight(1f))
        Fact("Subjects", "${taking.size}", "${taking.sumOf { it.units }} units", Modifier.weight(1f))
    }
    val progress = termProgress(term.startsOn, term.endsOn, LocalDate.now())
    Surface(
        onClick = onDates,
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            contentDescription = if (progress == null) "Semester progress. Add semester dates" else "Semester progress: ${progress.percent} percent. ${progress.note}. Change dates"
        },
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp).clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Semester progress", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (progress != null) Text("${progress.percent}%", style = MaterialTheme.typography.titleMedium, color = AkColor.Tertiary)
            }
            val filled = (progress?.percent ?: 0) / 100f
            Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)).background(AkColor.TertiaryContainer)) {
                if (filled > 0f) Box(Modifier.fillMaxWidth(filled).fillMaxHeight().background(AkColor.Tertiary, RoundedCornerShape(50)))
            }
            if (progress != null) Text(progress.note, style = MaterialTheme.typography.bodySmall, color = AkColor.Muted)
            else Text("Add semester dates", style = MaterialTheme.typography.labelLarge, color = AkColor.Primary)
        }
    }
}

@Composable
private fun Fact(label: String, value: String, note: String, modifier: Modifier) {
    Surface(shape = RoundedCornerShape(24.dp), color = AkColor.TertiaryContainer, contentColor = AkColor.OnTertiaryContainer, modifier = modifier.fillMaxHeight().semantics(mergeDescendants = true) {}) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(value, style = MaterialTheme.typography.headlineSmall)
            Text(note, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** A soft panel with its heading inside and white rows under it, as in the redesign. */
@Composable
private fun Group(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(28.dp), color = AkColor.SurfaceLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 12.dp, top = 6.dp, bottom = 2.dp).semantics { heading() })
            content()
        }
    }
}

/** A white row inside a [Group]. */
@Composable
private fun Card(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), content = content)
    }
}

/** The account on a peach card, the one warm block at the top. */
@Composable
private fun AccountCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(30.dp), color = AkColor.PrimaryContainer, contentColor = AkColor.OnPrimaryContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

/** A soft star with the account's initial. Decorative: the name beside it says who it is. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Avatar(initial: Char) {
    Box(
        Modifier.size(64.dp).clip(MaterialShapes.SoftBurst.toShape()).background(AkColor.PrimaryLight).clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) { Text(initial.toString(), style = MaterialTheme.typography.headlineSmall, color = AkColor.OnPrimaryContainer) }
}

@Composable
private fun SwitchRow(title: String, note: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).toggleable(on, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp, top = 6.dp, bottom = 6.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(note, style = MaterialTheme.typography.bodySmall, color = AkColor.Muted)
        }
        Switch(on, onCheckedChange = null, colors = akSwitchColors())
    }
}

/** A row of [CardTextButton]s, shifted back by the button's own start padding so labels line up with the card's text. */
@Composable
private fun CardActions(content: @Composable RowScope.() -> Unit) {
    val inset = ButtonDefaults.TextButtonContentPadding.calculateStartPadding(LocalLayoutDirection.current)
    Row(Modifier.offset(x = -inset), content = content)
}

@Composable
private fun CardTextButton(label: String, color: Color = AkColor.Primary, enabled: Boolean = true, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = color)
    }
}

/** A tappable settings row: title, a short note and a chevron. Without [onClick] it's shown as unavailable. */
@Composable
private fun LinkRow(title: String, note: String, onClick: (() -> Unit)?) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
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

/** Sync now's label: the arrows turn while it runs, then a tick and "Up to date" for two seconds. */
@Composable
private fun SyncLabel(running: Boolean, ok: Boolean) {
    var justDone by remember { mutableStateOf(false) }
    var wasRunning by remember { mutableStateOf(running) }
    LaunchedEffect(running) {
        if (wasRunning && !running && ok) { justDone = true; delay(2000); justDone = false }
        wasRunning = running
    }
    val still = animationsOff()
    Row(verticalAlignment = Alignment.CenterVertically) {
        when {
            running -> {
                val turn = if (still) 0f else rememberInfiniteTransition(label = "sync").animateFloat(0f, 360f, infiniteRepeatable(tween(800, easing = LinearEasing)), label = "syncTurn").value
                Icon(Icons.Outlined.Sync, contentDescription = null, modifier = Modifier.size(18.dp).rotate(-turn))
                Text("  Syncing…", style = MaterialTheme.typography.labelLarge)
            }
            justDone -> {
                Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("  Up to date", style = MaterialTheme.typography.labelLarge)
            }
            else -> Text("Sync now", style = MaterialTheme.typography.labelLarge)
        }
    }
}
