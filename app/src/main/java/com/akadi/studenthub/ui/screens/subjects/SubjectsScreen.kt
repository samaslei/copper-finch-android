package com.akadi.studenthub.ui.screens.subjects

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.akadi.studenthub.data.AkadiState
import com.akadi.studenthub.data.Term
import com.akadi.studenthub.ui.screens.subject.AkSheet
import com.akadi.studenthub.data.SampleData
import com.akadi.studenthub.data.Subject
import com.akadi.studenthub.data.SubjectState
import com.akadi.studenthub.grading.Standing
import com.akadi.studenthub.ui.components.MorphChip
import com.akadi.studenthub.ui.components.gradeText
import com.akadi.studenthub.ui.shapes.ShapeBadge
import com.akadi.studenthub.ui.theme.AkColor
import com.akadi.studenthub.ui.theme.AkadiTheme

private enum class Filter(val label: String, val matches: (Subject) -> Boolean) {
    All("All", { true }),
    Passing("Passing", { it.standing is Standing.Passing && !it.dropped }),
    InProgress("In progress", { it.status == SubjectState.MidtermOnly || it.status == SubjectState.Ungraded }),
    Inc("INC", { it.status == SubjectState.Inc }),
    Dropped("Dropped", { it.status == SubjectState.Dropped }),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubjectsScreen(
    state: AkadiState,
    onOpenSubject: (String) -> Unit,
    onAddSubject: () -> Unit,
    onNewTerm: () -> Unit,
    onFinishTerm: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var viewingId by rememberSaveable { mutableStateOf<String?>(null) }
    val term = state.terms.firstOrNull { it.id == viewingId } ?: state.currentOrNull ?: state.terms.first()
    var sheet by rememberSaveable { mutableStateOf(TermSheet.None) }
    var filter by rememberSaveable { mutableStateOf(Filter.All) }
    val rows = term.subjects.filter(filter.matches)

    Box(modifier.fillMaxSize()) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Text("Subjects", style = MaterialTheme.typography.displayMedium, modifier = Modifier.semantics { heading() })
                Surface(
                    onClick = { sheet = TermSheet.Terms },
                    shape = RoundedCornerShape(50),
                    color = AkColor.Surface,
                    contentColor = AkColor.OnPrimaryContainer,
                    modifier = Modifier.semantics { contentDescription = "${term.label}. Change semester" },
                ) {
                    Text(
                        "${term.label} ▾",
                        Modifier.heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 14.dp),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
        item {
            FlowRow(
                Modifier.padding(top = 8.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Filter.entries.forEach { f ->
                    val label = if (f == Filter.All) "All ${term.subjects.size}" else f.label
                    MorphChip(label, selected = f == filter, onClick = { filter = f }, minHeight = 44.dp)
                }
            }
        }
        if (term.archived) item { LockedBanner() }
        items(rows, key = { it.id }) { SubjectRow(it, onClick = { onOpenSubject(it.id) }) }
        if (rows.isEmpty()) {
            item {
                Text(
                    "Nothing here. Nice.",
                    Modifier.fillMaxWidth().padding(24.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AkColor.Muted,
                    textAlign = TextAlign.Center,
                )
            }
        }
        item {
            Text(
                "Each subject keeps its shape everywhere in the app, so you can spot it without reading.",
                Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = AkColor.Muted,
            )
        }
        if (!term.archived) {
            item {
                OutlinedButton(
                    onClick = { sheet = TermSheet.Finish },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    border = BorderStroke(2.dp, AkColor.Outline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AkColor.Muted),
                ) { Text("Finish this semester", style = MaterialTheme.typography.labelLarge) }
            }
        }
    }
    if (!term.archived) ExtendedFloatingActionButton(
        onClick = onAddSubject,
        icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
        text = { Text("Add subject", style = MaterialTheme.typography.labelLarge) },
        containerColor = AkColor.Primary,
        contentColor = AkColor.OnPrimary,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
    )
    }

    when (sheet) {
        TermSheet.Terms -> AkSheet("Semesters", onDismiss = { sheet = TermSheet.None }) {
            state.terms.forEach { t ->
                Surface(
                    onClick = { viewingId = t.id; sheet = TermSheet.None },
                    shape = RoundedCornerShape(20.dp),
                    color = if (t.id == term.id) AkColor.PrimaryContainer else AkColor.SurfaceLow,
                    modifier = Modifier.fillMaxWidth().semantics { selected = t.id == term.id },
                ) {
                    Column(Modifier.heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Text(t.label, style = MaterialTheme.typography.titleMedium)
                        Text(termStatus(t), style = MaterialTheme.typography.bodySmall, color = AkColor.Muted)
                    }
                }
            }
            TextButton(onClick = { sheet = TermSheet.None; onNewTerm() }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Start a new semester", style = MaterialTheme.typography.labelLarge, color = AkColor.Primary)
            }
        }
        TermSheet.Finish -> AkSheet("Finish ${term.label}?", onDismiss = { sheet = TermSheet.None }) {
            Text(
                "Its subjects move to the archive. Grades get locked so your history can't change by accident. You can still resolve an INC.",
                style = MaterialTheme.typography.bodyMedium,
                color = AkColor.Muted,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { sheet = TermSheet.None }, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                    Text("Not yet", style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = { sheet = TermSheet.None; onFinishTerm(term.id) },
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AkColor.Inverse, contentColor = AkColor.OnInverse),
                ) { Text("Archive", style = MaterialTheme.typography.labelLarge) }
            }
        }
        TermSheet.None -> Unit
    }
}

private enum class TermSheet { None, Terms, Finish }

private fun termStatus(t: Term): String {
    val gwa = t.gwa
    val units = "${gwa.gradedUnits.toInt()} of ${t.subjects.filter { !it.dropped }.sumOf { it.units }} units graded"
    return if (t.archived) "Archived · locked · $units" else "Current · $units"
}

/** Shown on an archived semester and its subjects. */
@Composable
internal fun LockedBanner(modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(20.dp), color = AkColor.Surface, modifier = modifier.fillMaxWidth()) {
        Text(
            "Archived. Grades are locked. Only an INC can still be resolved.",
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = AkColor.OnPrimaryContainer,
        )
    }
}

@Composable
private fun SubjectRow(subject: Subject, onClick: () -> Unit) {
    val (badge, note, noteColor) = rowText(subject)
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().alpha(if (subject.dropped) 0.6f else 1f),
        shape = RoundedCornerShape(24.dp),
        color = AkColor.SurfaceLow,
    ) {
        Row(
            Modifier.padding(start = 12.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ShapeBadge(subject.shape, 64.dp) {
                Text(badge, style = MaterialTheme.typography.titleMedium, color = subject.shape.onFill)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(subject.name, style = MaterialTheme.typography.titleMedium)
                val extra = if (subject.status == SubjectState.MidtermOnly) " · midterm only" else ""
                Text(listOf(subject.code, "${subject.units} units").filter { it.isNotEmpty() }.joinToString(" · ") + extra, style = MaterialTheme.typography.bodySmall, color = AkColor.Muted)
                Text(note, style = MaterialTheme.typography.labelMedium, color = noteColor)
            }
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = AkColor.Muted)
        }
    }
}

private data class RowText(val badge: String, val note: String, val color: Color)

private fun rowText(s: Subject): RowText {
    if (s.dropped) return RowText("DRP", "Dropped · not in GWA", AkColor.Muted)
    return when (val st = s.standing) {
        is Standing.Passing -> {
            val note = if (st.nextMilestone != null && st.gapToMilestone != null) {
                "${st.gapToMilestone.gradeText()} from ${st.nextMilestone.gradeText()}"
            } else {
                "Top mark"
            }
            RowText(st.current.gradeText(), note, AkColor.Success)
        }
        is Standing.Failing -> RowText(st.current.gradeText(), "${st.gapToPassing.gradeText()} below passing", AkColor.Error)
        is Standing.MidtermOnly -> {
            val need = st.neededForNextMilestone
            val note = if (need != null && st.nextMilestone != null) {
                "Needs ${need.gradeText()} on the final for ${st.nextMilestone.gradeText()}"
            } else {
                "Waiting for the final"
            }
            RowText(st.midterm.gradeText(), note, AkColor.Primary)
        }
        Standing.IncCurrent, Standing.IncLapsed -> RowText("INC", "Pending · not in GWA", AkColor.IncText)
        Standing.Ungraded -> RowText("—", "No grades yet", AkColor.Muted)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFF8F5, widthDp = 390, heightDp = 844)
@Composable
private fun SubjectsPreview() {
    AkadiTheme { SubjectsScreen(AkadiState(SampleData.terms), {}, {}, {}, {}) }
}
