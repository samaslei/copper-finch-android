package com.akadi.studenthub.ui.screens.subjects

import com.akadi.studenthub.ui.components.AddTile
import com.akadi.studenthub.ui.components.Tile
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import com.akadi.studenthub.ui.screens.start.LocalCoach
import com.akadi.studenthub.ui.screens.start.CoachEvent
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import com.akadi.studenthub.data.termDatesError
import com.akadi.studenthub.data.termDatesLabel
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePicker
import java.time.format.DateTimeFormatter
import java.time.LocalDate
import com.akadi.studenthub.ui.components.AkFab
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.size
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
    onSetDates: (String, LocalDate?, LocalDate?) -> Unit,
    modifier: Modifier = Modifier,
    listView: Boolean = false,
    onListViewChange: (Boolean) -> Unit = {},
) {
    var viewingId by rememberSaveable { mutableStateOf<String?>(null) }
    val term = state.terms.firstOrNull { it.id == viewingId } ?: state.currentOrNull ?: state.terms.first()
    var sheet by rememberSaveable { mutableStateOf(TermSheet.None) }
    var filter by rememberSaveable { mutableStateOf(Filter.All) }
    val rows = term.subjects.filter(filter.matches)
    val coach = LocalCoach.current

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
                    Row(
                        Modifier.heightIn(min = 48.dp).padding(start = 16.dp, end = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(term.label, style = MaterialTheme.typography.labelLarge)
                        Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null)
                    }
                }
            }
        }
        item {
            val dates = termDatesLabel(term.startsOn, term.endsOn)
            Row(Modifier.fillMaxWidth().padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    val units = term.subjects.filter { !it.dropped }.sumOf { it.units }
                    Text(
                        "${term.subjects.size} ${if (term.subjects.size == 1) "subject" else "subjects"} · $units units",
                        style = MaterialTheme.typography.bodyLarge,
                        color = AkColor.Muted,
                    )
                    TextButton(
                        onClick = { sheet = TermSheet.Dates },
                        modifier = Modifier.heightIn(min = 48.dp).semantics {
                            contentDescription = if (dates == null) "Add semester dates" else "Semester dates: $dates. Change"
                        },
                    ) {
                        Text(dates ?: "Add dates", style = MaterialTheme.typography.labelLarge, color = if (dates == null) AkColor.Primary else AkColor.Muted)
                    }
                }
                IconButton(onClick = { onListViewChange(!listView) }, modifier = Modifier.size(48.dp)) {
                    Icon(
                        if (listView) Icons.Outlined.GridView else Icons.AutoMirrored.Outlined.ViewList,
                        contentDescription = if (listView) "Show as grid" else "Show as list",
                        tint = AkColor.Muted,
                    )
                }
            }
        }
        item {
            // One scrolling row, so the chips never wrap into a block above a short list.
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Filter.entries.forEach { f ->
                    val label = if (f == Filter.All) "All ${term.subjects.size}" else f.label
                    MorphChip(label, selected = f == filter, onClick = { filter = f; coach(CoachEvent.FilterChanged) }, minHeight = 44.dp)
                }
            }
        }
        if (term.archived) item { LockedBanner() }
        if (listView) {
            items(rows, key = { it.id }) { subject -> SubjectRow(subject, onClick = { onOpenSubject(subject.id) }) }
            if (!term.archived) item { AddTile("Add subject", onClick = onAddSubject, modifier = Modifier.fillMaxWidth()) }
        } else {
            // Two tiles a row; the add tile fills the last gap, so one subject never leaves half the row empty.
            val cells: List<Subject?> = if (term.archived) rows else rows + null
            items(cells.chunked(2), key = { row -> row.joinToString { it?.id ?: "add" } }) { row ->
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { subject ->
                        val cell = Modifier.weight(1f).fillMaxHeight()
                        if (subject != null) {
                            SubjectTile(subject, onClick = { onOpenSubject(subject.id) }, modifier = cell)
                        } else {
                            AddTile("Add subject", onClick = onAddSubject, modifier = cell, minHeight = 148.dp)
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        if (rows.isEmpty() && filter != Filter.All) {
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
        if (!term.archived && term.subjects.isNotEmpty()) {
            item {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TextButton(
                        onClick = { sheet = TermSheet.Finish; coach(CoachEvent.FinishAsked) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Finish this semester…", style = MaterialTheme.typography.labelLarge, color = AkColor.Muted, textDecoration = TextDecoration.Underline)
                    }
                }
            }
        }
    }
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
        TermSheet.Dates -> TermDatesSheet(
            term,
            onSave = { start, end -> sheet = TermSheet.None; onSetDates(term.id, start, end) },
            onDismiss = { sheet = TermSheet.None },
        )
        TermSheet.None -> Unit
    }
}

private enum class TermSheet { None, Terms, Finish, Dates }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TermDatesSheet(term: Term, onSave: (LocalDate?, LocalDate?) -> Unit, onDismiss: () -> Unit) {
    // Epoch days survive rotation; null means not set.
    var start by rememberSaveable { mutableStateOf(term.startsOn?.toEpochDay()) }
    var end by rememberSaveable { mutableStateOf(term.endsOn?.toEpochDay()) }
    var picking by rememberSaveable { mutableStateOf<String?>(null) }
    val startDate = start?.let(LocalDate::ofEpochDay)
    val endDate = end?.let(LocalDate::ofEpochDay)
    val error = termDatesError(startDate, endDate)
    val format = DateTimeFormatter.ofPattern("MMM d, yyyy")

    AkSheet("${term.label} dates", onDismiss) {
        listOf("Starts" to startDate, "Ends" to endDate).forEach { (label, date) ->
            Surface(shape = RoundedCornerShape(20.dp), color = AkColor.SurfaceLow) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = { picking = label },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Column(Modifier.fillMaxWidth()) {
                            Text(label, style = MaterialTheme.typography.bodySmall, color = AkColor.Muted)
                            Text(date?.let(format::format) ?: "Not set", style = MaterialTheme.typography.titleMedium, color = AkColor.Ink)
                        }
                    }
                    if (date != null) {
                        TextButton(
                            onClick = { if (label == "Starts") start = null else end = null },
                            modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Clear $label date" },
                        ) { Text("Clear", style = MaterialTheme.typography.labelLarge, color = AkColor.Primary) }
                    }
                }
            }
        }
        if (error != null) {
            Text(error, style = MaterialTheme.typography.bodyMedium, color = AkColor.Error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        Text(
            "Optional. They help you see where you are in the semester.",
            style = MaterialTheme.typography.bodyMedium,
            color = AkColor.Muted,
        )
        Button(
            onClick = { onSave(startDate, endDate) },
            enabled = error == null,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AkColor.Primary),
        ) { Text("Save dates", style = MaterialTheme.typography.labelLarge) }
    }

    picking?.let { which ->
        val current = if (which == "Starts") start else end
        val fallback = if (which == "Ends") start else end
        // DatePicker works in UTC millis; the picked day is a calendar date, not an instant.
        val picker = rememberDatePickerState(initialSelectedDateMillis = (current ?: fallback ?: LocalDate.now().toEpochDay()) * 86_400_000L)
        DatePickerDialog(
            onDismissRequest = { picking = null },
            confirmButton = {
                TextButton(onClick = {
                    picker.selectedDateMillis?.let { ms -> if (which == "Starts") start = ms / 86_400_000L else end = ms / 86_400_000L }
                    picking = null
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { picking = null }) { Text("Cancel") } },
        ) { DatePicker(picker) }
    }
}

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
private fun SubjectTile(subject: Subject, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val (note, noteColor) = rowText(subject)
    val badge = subjectBadge(subject)
    Tile(modifier.alpha(if (subject.dropped) 0.6f else 1f), onClick = onClick) {
        ShapeBadge(subject.shape, 56.dp) {
            Text(badge, style = MaterialTheme.typography.titleMedium, color = subject.shape.onFill)
        }
        Text(subject.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
        Text(caption(subject), style = MaterialTheme.typography.bodySmall, color = AkColor.Muted)
        Spacer(Modifier.weight(1f))
        Text(note, style = MaterialTheme.typography.labelMedium, color = noteColor)
    }
}

@Composable
private fun SubjectRow(subject: Subject, onClick: () -> Unit) {
    val (note, noteColor) = rowText(subject)
    val badge = subjectBadge(subject)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = AkColor.SurfaceLow,
        contentColor = AkColor.Ink,
        modifier = Modifier.fillMaxWidth().alpha(if (subject.dropped) 0.6f else 1f),
    ) {
        Row(
            Modifier.heightIn(min = 64.dp).padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ShapeBadge(subject.shape, 44.dp) {
                Text(badge, style = MaterialTheme.typography.labelLarge, color = subject.shape.onFill)
            }
            Column(Modifier.weight(1f)) {
                Text(subject.name, style = MaterialTheme.typography.titleSmall)
                Text(caption(subject), style = MaterialTheme.typography.bodySmall, color = AkColor.Muted)
            }
            Text(note, Modifier.widthIn(max = 128.dp), style = MaterialTheme.typography.labelMedium, color = noteColor, textAlign = TextAlign.End)
        }
    }
}

private fun caption(subject: Subject): String {
    val extra = if (subject.status == SubjectState.MidtermOnly) " · midterm only" else ""
    return listOf(subject.code, "${subject.units} units").filter { it.isNotBlank() }.joinToString(" · ") + extra
}

private data class RowText(val note: String, val color: Color)

/** What a subject's ShapeBadge shows on every list: its current grade, or DRP / INC / — when it has none. */
internal fun subjectBadge(s: Subject): String {
    if (s.dropped) return "DRP"
    return when (val st = s.standing) {
        is Standing.Passing -> st.current.gradeText()
        is Standing.Failing -> st.current.gradeText()
        is Standing.MidtermOnly -> st.midterm.gradeText()
        Standing.IncCurrent, Standing.IncLapsed -> "INC"
        Standing.Ungraded -> "—"
    }
}

private fun rowText(s: Subject): RowText {
    if (s.dropped) return RowText("Dropped · not in GWA", AkColor.Muted)
    return when (val st = s.standing) {
        is Standing.Passing -> {
            val note = if (st.nextMilestone != null && st.gapToMilestone != null) {
                "${st.gapToMilestone.gradeText()} from ${st.nextMilestone.gradeText()}"
            } else {
                "Top mark"
            }
            RowText(note, AkColor.Success)
        }
        is Standing.Failing -> RowText("${st.gapToPassing.gradeText()} below passing", AkColor.Error)
        is Standing.MidtermOnly -> {
            val need = st.neededForNextMilestone
            val note = if (need != null && st.nextMilestone != null) {
                "Needs ${need.gradeText()} on the final for ${st.nextMilestone.gradeText()}"
            } else {
                "Waiting for the final"
            }
            RowText(note, AkColor.Primary)
        }
        Standing.IncCurrent, Standing.IncLapsed -> RowText("Pending · not in GWA", AkColor.IncText)
        Standing.Ungraded -> RowText("No grades yet", AkColor.Muted)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFF8F5, widthDp = 390, heightDp = 844)
@Composable
private fun SubjectsPreview() {
    AkadiTheme { SubjectsScreen(AkadiState(SampleData.terms), {}, {}, {}, {}, { _, _, _ -> }) }
}
