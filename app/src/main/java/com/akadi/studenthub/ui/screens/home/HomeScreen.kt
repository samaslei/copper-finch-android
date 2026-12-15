package com.akadi.studenthub.ui.screens.home

import androidx.activity.compose.BackHandler
import androidx.compose.material3.TextButton
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import com.akadi.studenthub.ui.components.AddTile
import com.akadi.studenthub.ui.screens.tasks.dueLabel
import com.akadi.studenthub.ui.components.Tile
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Button
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.IntrinsicSize
import com.akadi.studenthub.ui.components.RollingText
import com.akadi.studenthub.ui.screens.start.LocalCoach
import com.akadi.studenthub.ui.screens.start.CoachEvent
import com.akadi.studenthub.ui.screens.tasks.nextUp
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.akadi.studenthub.data.AkadiState
import com.akadi.studenthub.data.SampleData
import com.akadi.studenthub.data.Subject
import com.akadi.studenthub.data.SubjectState
import com.akadi.studenthub.data.cumulativeGwa
import com.akadi.studenthub.grading.Standing
import com.akadi.studenthub.ui.components.MorphChip
import com.akadi.studenthub.ui.components.gradeText
import com.akadi.studenthub.ui.shapes.ShapeBadge
import com.akadi.studenthub.ui.screens.subjects.subjectBadge
import com.akadi.studenthub.ui.theme.AkColor
import com.akadi.studenthub.ui.theme.AkadiTheme

/** Home's account button. Profile has the details. */
internal fun accountLabel(signedIn: Boolean, failed: Boolean, synced: Boolean): String = when {
    !signedIn -> "Guest · Sync"
    failed -> "Sync failed"
    synced -> "Backed up"
    else -> "Signed in"
}

@Composable
fun HomeScreen(
    state: AkadiState,
    onOpenSubject: (String) -> Unit,
    onOpenProfile: () -> Unit,
    onStartFocus: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenTasks: () -> Unit = {},
    focusMinutes: Int = 25,
    account: String = accountLabel(signedIn = false, failed = false, synced = false),
    layout: HomeLayout = HomeLayout.DEFAULT,
    onLayoutChange: (HomeLayout) -> Unit = {},
    editHintSeen: Boolean = true,
    onEditUsed: () -> Unit = {},
) {
    val term = state.current
    val active = term.subjects.filter { it.status != SubjectState.Dropped }
    var allTerms by rememberSaveable { mutableIntStateOf(0) }
    val coach = LocalCoach.current
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val counted = term.gwa.gradedUnits.toInt()
    val units = term.gwa.totalUnits.toInt() - droppedUnits(term.subjects)

    var editing by rememberSaveable { mutableStateOf(false) }
    BackHandler(editing) { editing = false }
    val startEdit = { if (!editing) { editing = true; onEditUsed() } }
    val heights = remember { mutableStateMapOf<HomeCard, Int>() }
    val gap = with(LocalDensity.current) { 12.dp.toPx() }
    val next = nextUp(state.workItems, zone, today)
    val exam = state.workItems.filter { it.type.isEvent && !it.done && it.dueDay(zone) >= today }.minByOrNull { it.dueDay(zone) }

    /** Whether a card has something to say; in edit mode every card shows so it can be moved or hidden. */
    fun hasContent(c: HomeCard) = editing || when (c) {
        HomeCard.Subjects -> active.isNotEmpty()
        // The next due item may already be this exam.
        HomeCard.Exam -> exam != null && exam.id != next?.first?.id
        else -> true
    }

    @Composable
    fun Card(c: HomeCard, m: Modifier) {
        when (c) {
            HomeCard.Gwa -> {
                val showAll = allTerms == 1
                val all = cumulativeGwa(state.terms)
                GwaTile(
                    modifier = m,
                    showAll = showAll,
                    onScope = { allTerms = it; coach(CoachEvent.ScopeChanged) },
                    gwa = (if (showAll) all.gwa else term.gwa.gwa)?.gradeText(),
                    note = if (showAll) "${state.terms.size} semesters · ${all.gradedUnits.toInt()} units" else "$counted of $units units counted",
                    hint = gwaHint(active),
                    progress = if (showAll || units == 0) null else counted.toFloat() / units,
                )
            }
            HomeCard.Subjects -> {
                val watch = active.filter(::toWatch)
                Tile(m) {
                    // Counts live in the headline and GWA tile; this label only names the list.
                    Text(if (watch.isEmpty()) "Your subjects" else "To watch", style = MaterialTheme.typography.labelMedium, color = AkColor.Muted)
                    if (active.isEmpty()) Text("No subjects yet", style = MaterialTheme.typography.titleSmall)
                    watch.ifEmpty { active }.forEach { WatchRow(it, onClick = { onOpenSubject(it.id) }) }
                }
            }
            HomeCard.Exam -> {
                Tile(m, onClick = onOpenTasks) {
                    Text("Next exam", style = MaterialTheme.typography.labelMedium, color = AkColor.Muted)
                    Text(
                        exam?.let { "${it.title} · ${dueLabel(it, zone, today).substringBefore(" · ")}" } ?: "None on your list",
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
            }
            HomeCard.Due -> {
                Tile(m, onClick = onOpenTasks) {
                    Text("Next due", style = MaterialTheme.typography.labelMedium, color = AkColor.Muted)
                    if (next != null) {
                        val day = next.first.dueDay(zone)
                        Text("${day.dayOfWeek.getDisplayName(TextStyle.SHORT, LocalLocale.current.platformLocale)} ${day.dayOfMonth}", style = MaterialTheme.typography.headlineSmall)
                        Text(next.first.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(next.second, style = MaterialTheme.typography.bodySmall, color = AkColor.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    } else {
                        Text("Nothing due", style = MaterialTheme.typography.titleSmall)
                        Text("Add a task", style = MaterialTheme.typography.labelLarge, color = AkColor.Primary)
                    }
                }
            }
            HomeCard.Focus -> {
                Tile(m) {
                    Text("Focus", style = MaterialTheme.typography.labelMedium, color = AkColor.Muted)
                    Text("$focusMinutes-minute session", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = onStartFocus,
                        colors = ButtonDefaults.buttonColors(containerColor = AkColor.Tertiary, contentColor = AkColor.OnPrimary),
                        modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Start focus" },
                    ) { Text("Start", style = MaterialTheme.typography.labelLarge) }
                }
            }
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
            Text("akadi", style = MaterialTheme.typography.headlineSmall, color = AkColor.Primary, modifier = Modifier.padding(start = 4.dp))
            Surface(onClick = onOpenProfile, shape = RoundedCornerShape(50), color = AkColor.PrimaryContainer, contentColor = AkColor.OnPrimaryContainer) {
                Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                    Text(account, style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        Text(
            headline(active),
            style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp).semantics { heading() },
        )

            val cards = layout.shown.filter(::hasContent)
            var i = 0
            while (i < cards.size) {
                val c = cards[i]
                val pair = cards.getOrNull(i + 1)
                // Next due and Focus share a row when they sit next to each other.
                if (setOf(c, pair) == setOf(HomeCard.Due, HomeCard.Focus)) {
                    Row(Modifier.height(IntrinsicSize.Min).holdToEdit(startEdit), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Card(c, Modifier.weight(1f).fillMaxHeight())
                        Card(pair!!, Modifier.weight(1f).fillMaxHeight())
                    }
                    i += 2
                } else {
                    Box(Modifier.holdToEdit(startEdit)) { Card(c, Modifier.fillMaxWidth()) }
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
        ?.let { "Add a final grade to ${it.name} to see your estimate." }
        ?: if (active.isEmpty()) "Add your subjects on the Subjects tab to see your estimate." else "Finish a subject's grades to see your estimate."

private fun toWatch(s: Subject) =
    s.status == SubjectState.MidtermOnly || s.status == SubjectState.Inc || s.standing is Standing.Failing

private val WORDS = listOf("No", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten")

private fun headline(active: List<Subject>): String {
    val watch = active.count(::toWatch)
    val n = WORDS.getOrElse(active.size) { active.size.toString() }
    val noun = if (active.size == 1) "subject" else "subjects"
    return if (watch == 0) "$n $noun. All on track." else "$n $noun. ${WORDS.getOrElse(watch) { "$watch" }} to watch."
}

@Composable
private fun GwaTile(modifier: Modifier, showAll: Boolean, onScope: (Int) -> Unit, gwa: String?, note: String, hint: String, progress: Float?) {
    Tile(modifier, color = AkColor.Inverse, contentColor = AkColor.OnInverse) {
        Surface(shape = RoundedCornerShape(50), color = AkColor.InverseRaised) {
            Row(Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                listOf("This term", "All terms").forEachIndexed { i, label ->
                    MorphChip(
                        label = label,
                        selected = (i == 1) == showAll,
                        onClick = { onScope(i) },
                        selectedColor = AkColor.OnInverse,
                        onSelectedColor = AkColor.Ink,
                        idleColor = AkColor.InverseRaised,
                        onIdleColor = AkColor.InverseMuted,
                        minHeight = 40.dp,
                    )
                }
            }
        }
        Text("Estimated GWA · $note", style = MaterialTheme.typography.labelMedium, color = AkColor.InverseMuted, modifier = Modifier.padding(top = 6.dp))
        if (gwa != null) {
            RollingText(
                gwa,
                style = MaterialTheme.typography.displayMedium,
                modifier = Modifier.semantics {
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = "GWA $gwa"
                },
            )
        } else {
            Text("No estimate yet", style = MaterialTheme.typography.headlineSmall)
            Text(hint, style = MaterialTheme.typography.bodyMedium, color = AkColor.InverseMuted)
        }
        if (progress != null && gwa != null) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(6.dp),
                color = AkColor.PrimaryLight,
                trackColor = AkColor.InverseRaised,
                drawStopIndicator = {},
            )
        }
    }
}

@Composable
private fun WatchRow(subject: Subject, onClick: () -> Unit) {
    val (kicker, value, caption) = tileText(subject)
    Surface(onClick = onClick, color = Color.Transparent, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.heightIn(min = 56.dp).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            ShapeBadge(subject.shape, 48.dp) {
                Text(subjectBadge(subject), style = MaterialTheme.typography.labelLarge, color = subject.shape.onFill)
            }
            Column(Modifier.weight(1f)) {
                Text(subject.name, style = MaterialTheme.typography.titleSmall)
                Text(
                    if (kicker != null) "Needs $value $caption" else caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (kicker != null) AkColor.Primary else if (subject.status == SubjectState.Inc) AkColor.IncText else AkColor.Muted,
                )
            }
        }
    }
}

private data class TileText(val kicker: String?, val value: String, val caption: String)

private fun tileText(s: Subject): TileText = when (val st = s.standing) {
    is Standing.MidtermOnly -> {
        val need = st.neededForNextMilestone
        if (need != null && st.nextMilestone != null) {
            TileText("NEED", need.gradeText(), "to reach ${st.nextMilestone.gradeText()} · ${s.units} units")
        } else {
            TileText(null, st.midterm.gradeText(), "Midterm only · ${s.units} units")
        }
    }
    is Standing.Passing -> TileText(null, st.current.gradeText(), "Passing · ${s.units} units")
    is Standing.Failing -> TileText(null, st.current.gradeText(), "Below passing · ${s.units} units")
    Standing.IncCurrent, Standing.IncLapsed -> TileText(null, "INC", "Pending · not in GWA")
    Standing.Ungraded -> TileText(null, "—", "No grades yet · ${s.units} units")
}

@Preview(showBackground = true, backgroundColor = 0xFFFFF8F5, widthDp = 390, heightDp = 844)
@Composable
private fun HomePreview() {
    AkadiTheme { HomeScreen(AkadiState(SampleData.terms), {}, {}, {}) }
}
