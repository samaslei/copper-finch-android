package com.akadi.studenthub.ui.screens.home

import com.akadi.studenthub.ui.components.rememberNow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.aspectRatio
import com.akadi.studenthub.R
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import com.akadi.studenthub.ui.screens.start.Target
import com.akadi.studenthub.ui.screens.start.coachTarget
import com.akadi.studenthub.ui.components.animationsOff
import com.akadi.studenthub.ui.components.riseIn
import androidx.activity.compose.BackHandler
import com.akadi.studenthub.ui.components.TextButton
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import com.akadi.studenthub.ui.components.AddTile
import com.akadi.studenthub.ui.components.Button
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.IntrinsicSize
import com.akadi.studenthub.ui.screens.start.LocalCoach
import com.akadi.studenthub.ui.screens.start.CoachEvent
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.akadi.studenthub.data.AkadiState
import com.akadi.studenthub.data.SampleData
import com.akadi.studenthub.data.Subject
import com.akadi.studenthub.data.SubjectState
import com.akadi.studenthub.data.cumulativeGwa
import com.akadi.studenthub.data.focusStreak
import com.akadi.studenthub.ui.components.gradeText
import com.akadi.studenthub.ui.theme.AkColor
import com.akadi.studenthub.ui.theme.AkadiTheme

/** Home's account button. Profile has the details. */
internal fun accountLabel(signedIn: Boolean, failed: Boolean, synced: Boolean, ended: Boolean = false): String = when {
    !signedIn && ended -> "Signed out"
    !signedIn -> "Guest · Sync"
    failed -> SYNC_FAILED
    synced -> "Backed up"
    else -> "Signed in"
}

private const val SYNC_FAILED = "Sync failed"

private fun accountIcon(account: String): ImageVector? = when (account) {
    "Backed up" -> Icons.Outlined.CloudDone
    SYNC_FAILED -> Icons.Outlined.CloudOff
    "Signed in" -> Icons.Outlined.Cloud
    else -> null
}

@Composable
fun HomeScreen(
    state: AkadiState,
    onOpenSubject: (String) -> Unit,
    onOpenProfile: () -> Unit,
    onStartFocus: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenTasks: () -> Unit = {},
    account: String = accountLabel(signedIn = false, failed = false, synced = false),
    layout: HomeLayout = HomeLayout.DEFAULT,
    onLayoutChange: (HomeLayout) -> Unit = {},
    editHintSeen: Boolean = true,
    onEditUsed: () -> Unit = {},
    canEdit: Boolean = true,
) {
    val term = state.current
    val active = term.subjects.filter { it.status != SubjectState.Dropped }
    var allTerms by rememberSaveable { mutableIntStateOf(0) }
    val coach = LocalCoach.current
    val zone = ZoneId.systemDefault()
    val now = rememberNow()
    val today = now.atZone(zone).toLocalDate()
    val counted = term.gwa.gradedUnits.toInt()
    val units = term.gwa.totalUnits.toInt() - droppedUnits(term.subjects)

    var editing by rememberSaveable { mutableStateOf(false) }
    BackHandler(editing) { editing = false }
    val startEdit = { if (canEdit && !editing) { editing = true; onEditUsed() } }
    val heights = remember { mutableStateMapOf<HomeCard, Int>() }
    val gap = with(LocalDensity.current) { 12.dp.toPx() }
    // The hero starts on the first subject that needs watching; a tap on another shape moves it.
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val inFocus = active.firstOrNull { it.id == picked } ?: active.firstOrNull { it.toWatch } ?: active.firstOrNull()

    /** Whether a card has something to say; in edit mode every card shows so it can be moved or hidden. */
    fun hasContent(c: HomeCard) = editing || c != HomeCard.Subjects || active.isNotEmpty()

    @Composable
    fun Card(c: HomeCard, m: Modifier) {
        when (c) {
            HomeCard.Subjects -> HeroCard(
                subjects = active,
                selected = inFocus,
                emptyHint = gwaHint(active),
                onSelect = { picked = it },
                onOpen = onOpenSubject,
                modifier = m,
            )
            HomeCard.Gwa -> {
                val showAll = allTerms == 1
                val all = cumulativeGwa(state.terms)
                GwaTile(
                    showAll = showAll,
                    gwa = (if (showAll) all.gwa else term.gwa.gwa)?.gradeText(),
                    note = if (showAll) "${state.terms.size} ${if (state.terms.size == 1) "semester" else "semesters"} · ${all.gradedUnits.toInt()} units" else "$counted of $units units counted",
                    hint = gwaHint(active),
                    onToggle = { allTerms = 1 - allTerms; coach(CoachEvent.ScopeChanged) },
                    modifier = m.coachTarget(Target.Gwa),
                )
            }
            HomeCard.Streak -> StreakTile(focusStreak(state.focusSessions, zone, today, now), onClick = onStartFocus, modifier = m)
            HomeCard.Upcoming -> UpcomingCard(upcoming(state.workItems, zone, now), zone, today, onClick = onOpenTasks, modifier = m)
        }
    }

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (editing) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Edit Home", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(start = 4.dp).semantics { heading() })
                Button(onClick = { editing = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Done", style = MaterialTheme.typography.labelLarge) }
            }
            Text("Hold a card, then drag it to move it. Tap − to hide it.", style = MaterialTheme.typography.bodyMedium, color = AkColor.Muted, modifier = Modifier.padding(horizontal = 4.dp))
            val cards = layout.shown
            cards.forEachIndexed { i, c ->
                key(c) {
                    EditableCard(
                        card = c, index = i, count = cards.size,
                        onHide = { onLayoutChange(layout.hide(c)) },
                        onMove = { onLayoutChange(layout.move(c, it)) },
                        onDragBy = { d ->
                            // Swap with a neighbour once the card has passed its middle; report the distance used.
                            val vis = layout.shown
                            val at = vis.indexOf(c)
                            val n = vis.getOrNull(if (d > 0) at + 1 else at - 1)
                            val h = n?.let { (heights[it] ?: 0) + gap } ?: 0f
                            if (n == null || kotlin.math.abs(d) < h / 2) 0f
                            else { onLayoutChange(layout.move(c, if (d > 0) 1 else -1)); if (d > 0) h else -h }
                        },
                        onHeight = { heights[c] = it },
                    ) { Card(c, Modifier.fillMaxWidth()) }
                }
            }
            layout.order.filter { it in layout.hidden }.forEach { c ->
                AddTile("Show ${c.label}", onClick = { onLayoutChange(layout.show(c)) }, modifier = Modifier.fillMaxWidth())
            }
            if (layout != HomeLayout.DEFAULT) {
                TextButton(onClick = { onLayoutChange(HomeLayout.DEFAULT) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Reset to the usual order", style = MaterialTheme.typography.labelLarge, color = AkColor.Primary)
                }
            }
        } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.akadi_wordmark), contentDescription = "Akadi", modifier = Modifier.padding(start = 4.dp).height(40.dp).aspectRatio(361.1f / 141.5f))
            // A guest gets words, as signing in is theirs to do; an account only needs its state.
            val icon = accountIcon(account)
            Surface(onClick = onOpenProfile, shape = RoundedCornerShape(50), color = if (account == SYNC_FAILED) AkColor.Error else AkColor.PrimaryContainer, contentColor = if (account == SYNC_FAILED) Color.White else AkColor.OnPrimaryContainer) {
                if (icon != null) Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = "$account. Opens Profile")
                } else Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                    Text(account, style = MaterialTheme.typography.labelLarge)
                }
            }
        }

            val cards = layout.shown.filter(::hasContent)
            // on launch the cards rise in one after another, as the opening intro fades
            val rise = remember { !homeRisen }.also { homeRisen = true } && !animationsOff()
            var i = 0
            while (i < cards.size) {
                val c = cards[i]
                val pair = cards.getOrNull(i + 1)
                // The GWA and streak tiles share a row, and a height, when they sit next to each other.
                if (setOf(c, pair) == setOf(HomeCard.Gwa, HomeCard.Streak)) {
                    Row(Modifier.riseIn(i, rise, 1000).height(IntrinsicSize.Min).holdToEdit(startEdit), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Card(c, Modifier.weight(1f).fillMaxHeight())
                        Card(pair!!, Modifier.weight(1f).fillMaxHeight())
                    }
                    i += 2
                } else {
                    Box(Modifier.riseIn(i, rise, 1000).holdToEdit(startEdit)) { Card(c, Modifier.fillMaxWidth()) }
                    i++
                }
            }
            if (!editHintSeen) {
                Text("Tip: hold a card to move or hide it.", style = MaterialTheme.typography.bodySmall, color = AkColor.Muted, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            }
        }
    }
}

private fun droppedUnits(subjects: List<Subject>) = subjects.filter { it.dropped }.sumOf { it.units }

/** What to do to get a GWA estimate, when the term has none yet. */
private fun gwaHint(active: List<Subject>): String =
    active.firstOrNull { it.status == SubjectState.MidtermOnly || it.status == SubjectState.Ungraded }
        ?.let { "Add your final scores in ${it.name} to see your estimate." }
        ?: if (active.isEmpty()) "Add your subjects on the Subjects tab to see your estimate." else "Finish a subject's grades to see your estimate."

@Preview(showBackground = true, backgroundColor = 0xFFFFF8F5, widthDp = 390, heightDp = 844)
@Composable
private fun HomePreview() {
    AkadiTheme { HomeScreen(AkadiState(SampleData.terms), {}, {}, {}) }
}

/** Home's cards rise in only the first time Home shows in this run of the app. */
private var homeRisen = false
