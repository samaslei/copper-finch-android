package com.akadi.studenthub.ui.screens.subjects

import com.akadi.studenthub.ui.shapes.withText
import com.akadi.studenthub.ui.screens.start.Target
import com.akadi.studenthub.ui.screens.start.coachTarget
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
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
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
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
import com.akadi.studenthub.ui.components.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import com.akadi.studenthub.ui.components.OutlinedButton
import com.akadi.studenthub.ui.components.TextButton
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.akadi.studenthub.data.AkadiState
import com.akadi.studenthub.data.Term
import com.akadi.studenthub.ui.screens.subject.AkSheet
import com.akadi.studenthub.data.SampleData
import com.akadi.studenthub.data.Subject
import com.akadi.studenthub.data.SubjectState
import com.akadi.studenthub.grading.Standing
import com.akadi.studenthub.ui.components.gradeText
import com.akadi.studenthub.ui.shapes.ShapeBadge
import com.akadi.studenthub.ui.theme.AkColor
import com.akadi.studenthub.ui.theme.AkadiTheme

/** The groups Subjects shows, in order; empty ones are left out. Dropped subjects get their own folded group. */
internal fun subjectGroups(subjects: List<Subject>): List<Pair<String, List<Subject>>> = listOf(
    "To watch" to subjects.filter { it.toWatch },
    "Passing" to subjects.filter { !it.toWatch && it.status == SubjectState.Graded },
    "No grades yet" to subjects.filter { it.status == SubjectState.Ungraded },
).filter { it.second.isNotEmpty() }

@Composable
fun SubjectsScreen(
    state: AkadiState,
    onOpenSubject: (String) -> Unit,
    onAddSubject: () -> Unit,
    onNewTerm: () -> Unit,
    onFinishTerm: (String) -> Unit,
    onSetDates: (String, LocalDate?, LocalDate?) -> Unit,
    modifier: Modifier = Modifier,
    /** False during the guide, so the sample semester can't be archived. */
    canFinish: Boolean = true,
    /** True once the guide is past choosing a semester, as its later steps need the current one. */
    onlyCurrent: Boolean = false,
) {
    var viewingId by rememberSaveable { mutableStateOf<String?>(null) }
    val term = state.terms.firstOrNull { it.id == viewingId && !onlyCurrent } ?: state.currentOrNull ?: state.terms.first()
    var sheet by rememberSaveable { mutableStateOf(TermSheet.None) }
    var showDropped by rememberSaveable { mutableStateOf(false) }
    val dropped = term.subjects.filter { it.dropped }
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
                    color = Color.Transparent,
                    contentColor = AkColor.OnPrimaryContainer,
                    modifier = Modifier.coachTarget(Target.TermChip).semantics { contentDescription = "${term.label}. Change semester" },
                ) {
                    Row(
                        Modifier.heightIn(min = 48.dp).padding(start = 12.dp, end = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(term.label, style = MaterialTheme.typography.labelLarge)
                        Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null)
                    }
                }
            }
        }
        if (term.archived) item { LockedBanner() }
        // Grouped like Schedule's Upcoming: the group says the state, so each row gives only the detail.
        items(subjectGroups(term.subjects), key = { it.first }) { (title, subjects) ->
            SubjectGroup(title, count = subjects.size) {
                subjects.forEach { SubjectRow(it, onClick = { onOpenSubject(it.id) }) }
            }
        }
        if (dropped.isNotEmpty()) {
            item(key = "Dropped") {
                SubjectGroup(
                    "Dropped",
                    count = dropped.size,
                    expanded = showDropped,
                    onToggle = { showDropped = !showDropped },
                ) {
                    if (showDropped) dropped.forEach { SubjectRow(it, onClick = { onOpenSubject(it.id) }) }
                }
            }
        }
        if (!term.archived) {
            item {
                Box(Modifier.fillMaxWidth().padding(top = 4.dp), contentAlignment = Alignment.Center) {
                    Button(
                        onClick = onAddSubject,
                        modifier = Modifier.heightIn(min = 52.dp).coachTarget(Target.AddSubject),
                        colors = ButtonDefaults.buttonColors(containerColor = AkColor.Primary, contentColor = AkColor.OnPrimary),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                        Text("Add subject", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
        if (!term.archived && term.subjects.isNotEmpty()) {
            item {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TextButton(
                        onClick = { sheet = TermSheet.Finish; coach(CoachEvent.FinishAsked) },
                        modifier = Modifier.heightIn(min = 48.dp).coachTarget(Target.FinishTerm),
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
            // Dates live with the semester they belong to, one tap from the title.
            val dates = termDatesLabel(term.startsOn, term.endsOn)
            Surface(
                onClick = { sheet = TermSheet.Dates },
                shape = RoundedCornerShape(20.dp),
                color = Color.Transparent,
                border = BorderStroke(1.5.dp, AkColor.Outline),
                modifier = Modifier.fillMaxWidth().coachTarget(Target.TermDates).semantics {
                    contentDescription = if (dates == null) "Add ${term.label} dates" else "${term.label} dates: $dates. Change"
                },
            ) {
                Row(
                    Modifier.heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.DateRange, contentDescription = null, tint = AkColor.Primary)
                    Column(Modifier.weight(1f)) {
                        Text(if (dates == null) "Add semester dates" else "${term.label} dates", style = MaterialTheme.typography.titleSmall)
                        Text(dates ?: "Optional. They show your progress on Profile.", style = MaterialTheme.typography.bodySmall, color = AkColor.Muted)
                    }
                }
            }
            // an empty new semester would leave the guide with nothing to point at
            if (canFinish) TextButton(onClick = { sheet = TermSheet.None; onNewTerm() }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Start a new semester", style = MaterialTheme.typography.labelLarge, color = AkColor.Primary)
            }
        }
        TermSheet.Finish -> AkSheet("Finish ${term.label}?", onDismiss = { sheet = TermSheet.None }) {
            Text(
                "Its subjects move to the archive. Grades get locked so your history can't change by accident. You can still resolve an INC.",
                style = MaterialTheme.typography.bodyMedium,
                color = AkColor.Muted,
            )
            if (!canFinish) Text(
                "Archiving is off in the guide's sample. You can finish your own semesters once the guide ends.",
                style = MaterialTheme.typography.bodyMedium,
                color = AkColor.Primary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { sheet = TermSheet.None }, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                    Text("Not yet", style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = { sheet = TermSheet.None; onFinishTerm(term.id) },
                    enabled = canFinish,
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
internal fun TermDatesSheet(term: Term, onSave: (LocalDate?, LocalDate?) -> Unit, onDismiss: () -> Unit) {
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
            Surface(shape = RoundedCornerShape(20.dp), color = AkColor.SurfaceLow, modifier = Modifier.coachTarget(Target.TermDates)) {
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
            "Optional. They show your semester progress on Profile.",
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

/**
 * One group of subjects as white rows under its title. With [onToggle] the header is a
 * button that shows or hides the rows (the Dropped group).
 */
@Composable
private fun SubjectGroup(
    title: String,
    count: Int,
    expanded: Boolean = true,
    onToggle: (() -> Unit)? = null,
    rows: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val header = Modifier.fillMaxWidth().heightIn(min = 48.dp).let {
            if (onToggle == null) {
                it.semantics { heading() }
            } else {
                it.clickable(onClickLabel = if (expanded) "Hide" else "Show", role = Role.Button, onClick = onToggle)
                    .semantics { stateDescription = if (expanded) "Shown" else "Hidden" }
            }
        }
        Row(header.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            Text(
                if (onToggle == null) "$count" else "$count · ${if (expanded) "Hide" else "Show"}",
                style = MaterialTheme.typography.labelLarge,
                color = AkColor.Muted,
            )
            if (onToggle != null) {
                Icon(
                    if (expanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                    contentDescription = null,
                    tint = AkColor.Muted,
                )
            }
        }
        rows()
    }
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

@Composable
private fun SubjectRow(subject: Subject, onClick: () -> Unit) {
    val (note, noteColor) = rowText(subject)
    val badge = subjectBadge(subject)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        contentColor = AkColor.Ink,
        modifier = Modifier.fillMaxWidth().coachTarget(Target.SubjectRow).alpha(if (subject.dropped) 0.6f else 1f),
    ) {
        Row(
            Modifier.heightIn(min = 64.dp).padding(start = 8.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ShapeBadge(subject.shape, 46.dp.withText()) {
                Text(badge, style = MaterialTheme.typography.labelLarge, color = subject.shape.onFill)
            }
            Column(Modifier.weight(1f)) {
                Text(subject.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                Text(caption(subject), style = MaterialTheme.typography.bodySmall, color = AkColor.Muted)
                Text(note, style = MaterialTheme.typography.labelMedium, color = noteColor)
            }
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = AkColor.Muted)
        }
    }
}

private fun caption(subject: Subject): String =
    listOf(subject.code, "${subject.units} units").filter { it.isNotBlank() }.joinToString(" · ")

private fun rowText(s: Subject): RowText {
    if (s.dropped) return RowText("Not in your GWA", AkColor.Muted)
    return when (val st = s.standing) {
        is Standing.Passing -> {
            val note = if (st.nextMilestone != null && st.gapToMilestone != null) {
                "${st.gapToMilestone.gradeText()} off a ${st.nextMilestone.gradeText()}"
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
        Standing.IncCurrent, Standing.IncLapsed -> RowText("INC · not in your GWA yet", AkColor.IncText)
        Standing.Ungraded -> RowText("No grades yet", AkColor.Muted)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFF8F5, widthDp = 390, heightDp = 844)
@Composable
private fun SubjectsPreview() {
    AkadiTheme { SubjectsScreen(AkadiState(SampleData.terms), {}, {}, {}, {}, { _, _, _ -> }) }
}
