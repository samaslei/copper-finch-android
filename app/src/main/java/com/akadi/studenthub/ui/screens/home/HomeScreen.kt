package com.akadi.studenthub.ui.screens.home

import com.akadi.studenthub.data.WorkItem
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.style.TextAlign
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
import com.akadi.studenthub.ui.theme.AkColor
import com.akadi.studenthub.ui.theme.AkadiTheme

@Composable
fun HomeScreen(
    state: AkadiState,
    onOpenSubject: (String) -> Unit,
    onOpenProfile: () -> Unit,
    onStartFocus: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenTasks: () -> Unit = {},
) {
    val term = state.current
    val active = term.subjects.filter { it.status != SubjectState.Dropped }
    var allTerms by rememberSaveable { mutableIntStateOf(0) }

    Box(modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("akadi", style = MaterialTheme.typography.headlineSmall, color = AkColor.Primary, modifier = Modifier.padding(start = 4.dp))
                Surface(onClick = onOpenProfile, shape = RoundedCornerShape(50), color = AkColor.PrimaryContainer, contentColor = AkColor.OnPrimaryContainer) {
                    Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                        Text("Guest · Sync", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            Text(
                headline(active),
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() },
            )

            GwaPill(
                showAll = allTerms == 1,
                onScope = { allTerms = it },
                termGwa = term.gwa.gwa?.gradeText() ?: "—",
                termNote = "${term.gwa.gradedUnits.toInt()} of ${term.gwa.totalUnits.toInt() - droppedUnits(term.subjects)} units counted",
                allGwa = cumulativeGwa(state.terms).gwa?.gradeText() ?: "—",
                allNote = "${state.terms.size} semesters · ${cumulativeGwa(state.terms).gradedUnits.toInt()} units",
            )

            active.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { SubjectTile(it, onClick = { onOpenSubject(it.id) }, modifier = Modifier.weight(1f)) }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }

            val zone = ZoneId.systemDefault()
            nextUp(state.workItems, zone, LocalDate.now(zone))?.let { (item, line) -> NextUpCard(item, line, zone, onOpenTasks) }
        }

        ExtendedFloatingActionButton(
            onClick = onStartFocus,
            icon = { Icon(Icons.Outlined.Timer, contentDescription = null) },
            text = { Text("Focus", style = MaterialTheme.typography.labelLarge) },
            containerColor = AkColor.Primary,
            contentColor = AkColor.OnPrimary,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }
}

private fun droppedUnits(subjects: List<Subject>) = subjects.filter { it.dropped }.sumOf { it.units }

private val WORDS = listOf("No", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten")

private fun headline(active: List<Subject>): String {
    val watch = active.count { s ->
        s.status == SubjectState.MidtermOnly || (s.standing as? Standing.Failing) != null
    }
    val n = WORDS.getOrElse(active.size) { active.size.toString() }
    val noun = if (active.size == 1) "subject" else "subjects"
    return if (watch == 0) "$n $noun. All on track." else "$n $noun. ${WORDS.getOrElse(watch) { "$watch" }} to watch."
}

@Composable
private fun GwaPill(
    showAll: Boolean,
    onScope: (Int) -> Unit,
    termGwa: String,
    termNote: String,
    allGwa: String,
    allNote: String,
) {
    Surface(shape = RoundedCornerShape(32.dp), color = AkColor.Inverse, contentColor = AkColor.OnInverse) {
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                selectedIsPill = true,
                                minHeight = 40.dp,
                            )
                        }
                    }
                }
                Text(if (showAll) allNote else termNote, style = MaterialTheme.typography.labelSmall, color = AkColor.InverseMuted, modifier = Modifier.padding(start = 8.dp))
            }
            Surface(shape = RoundedCornerShape(50), color = AkColor.Primary, contentColor = AkColor.OnPrimary) {
                Text(
                    if (showAll) allGwa else termGwa,
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier
                        .padding(horizontal = 18.dp, vertical = 6.dp)
                        .semantics {
                            liveRegion = LiveRegionMode.Polite
                            contentDescription = "GWA ${if (showAll) allGwa else termGwa}"
                        },
                )
            }
        }
    }
}

@Composable
private fun NextUpCard(item: WorkItem, line: String, zone: ZoneId, onClick: () -> Unit) {
    val day = item.dueDay(zone)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(28.dp),
        color = AkColor.Inverse,
        contentColor = AkColor.OnInverse,
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Next up: ${item.title}, $line. Open tasks" },
    ) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(18.dp), color = AkColor.InverseRaised) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(day.month.getDisplayName(TextStyle.SHORT, LocalLocale.current.platformLocale).uppercase(), style = MaterialTheme.typography.labelSmall, color = AkColor.InverseMuted)
                    Text("${day.dayOfMonth}", style = MaterialTheme.typography.titleLarge)
                }
            }
            Column(Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.titleMedium)
                Text(line, style = MaterialTheme.typography.bodySmall, color = AkColor.InverseMuted)
            }
        }
    }
}

@Composable
private fun SubjectTile(subject: Subject, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val (kicker, value, caption) = tileText(subject)
    Surface(
        onClick = onClick,
        modifier = modifier.semantics(mergeDescendants = true) {},
        shape = RoundedCornerShape(28.dp),
        color = AkColor.SurfaceLow,
    ) {
        Column(
            Modifier.padding(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 14.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ShapeBadge(subject.shape, 108.dp) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (kicker != null) Text(kicker, style = MaterialTheme.typography.labelSmall, color = subject.shape.onFill)
                    Text(value, style = MaterialTheme.typography.headlineMedium, color = subject.shape.onFill)
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(subject.name, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
                Text(
                    caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (subject.status == SubjectState.Inc) AkColor.IncText else AkColor.Muted,
                    textAlign = TextAlign.Center,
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
