package com.akadi.studenthub.ui.screens.tasks

import com.akadi.studenthub.ui.components.AddTile
import com.akadi.studenthub.ui.components.Tile
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import com.akadi.studenthub.data.endOfWeek
import java.time.temporal.WeekFields
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.runtime.mutableIntStateOf
import com.akadi.studenthub.ui.components.Sfx
import com.akadi.studenthub.ui.components.LocalSfx
import com.akadi.studenthub.ui.components.shake
import com.akadi.studenthub.ui.components.pop
import com.akadi.studenthub.ui.components.StrikeText
import com.akadi.studenthub.ui.components.AkFab
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akadi.studenthub.data.AkadiState
import com.akadi.studenthub.data.Subject
import com.akadi.studenthub.data.WorkInput
import com.akadi.studenthub.data.WorkItem
import com.akadi.studenthub.data.WorkType
import com.akadi.studenthub.data.named
import com.akadi.studenthub.data.titleError
import com.akadi.studenthub.data.workSections
import com.akadi.studenthub.ui.components.MorphChip
import com.akadi.studenthub.ui.screens.subject.AkSheet
import com.akadi.studenthub.ui.shapes.ShapeBadge
import com.akadi.studenthub.ui.shapes.SubjectShape
import com.akadi.studenthub.ui.theme.AkColor
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val DAY = DateTimeFormatter.ofPattern("EEE")
private val MONTH_DAY = DateTimeFormatter.ofPattern("MMM d")
private val TIME = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)

/** "Today", "Tomorrow" or "Dec 12", plus the time for timed entries. */
internal fun dueLabel(item: WorkItem, zone: ZoneId, today: LocalDate): String {
    val day = item.dueDay(zone)
    val date = when (day) {
        today -> "Today"
        today.plusDays(1) -> "Tomorrow"
        else -> day.format(MONTH_DAY)
    }
    val time = item.dueAt?.atZone(zone)?.toLocalTime()?.format(TIME) ?: "all day"
    return "$date · $time"
}

/** The earliest open item due today or later, and a line for Home such as "Exam · 8:00 AM · and Lab 4 due tomorrow". */
internal fun nextUp(items: List<WorkItem>, zone: ZoneId, today: LocalDate): Pair<WorkItem, String>? {
    val open = items.filter { !it.done && !it.dueDay(zone).isBefore(today) }.sortedBy { it.dueInstant(zone) }
    val first = open.firstOrNull() ?: return null
    val time = first.dueAt?.atZone(zone)?.toLocalTime()?.format(TIME)
    val then = open.getOrNull(1)?.let { n ->
        val day = dueLabel(n, zone, today).substringBefore(" · ")
        "and ${n.title} due ${if (day == "Today" || day == "Tomorrow") day.lowercase() else day}"
    }
    return first to listOfNotNull(first.type.label, time ?: dueLabel(first, zone, today).substringBefore(" · "), then).joinToString(" · ")
}

data class TaskActions(
    val toggle: (String, Boolean) -> Unit = { _, _ -> },
    val save: (String?, WorkInput, () -> Unit) -> Unit = { _, _, _ -> },
    val delete: (String) -> Unit = {},
)

@Composable
fun TasksScreen(state: AkadiState, actions: TaskActions, modifier: Modifier = Modifier) {
    val zone = ZoneId.systemDefault()
    val now = Instant.now()
    val today = LocalDate.now(zone)
    var only by rememberSaveable { mutableStateOf<WorkType?>(null) }
    val sections = workSections(state.workItems).filter { only == null || it.first == only }
    val lastEvent = sections.lastOrNull { it.first.isEvent }?.first
    val open = state.workItems.count { !it.type.isEvent && !it.done }
    val weekEnd = endOfWeek(today, WeekFields.of(LocalLocale.current.platformLocale).firstDayOfWeek)
    val examsThisWeek = state.workItems.count { it.type.isEvent && !it.done && it.dueDay(zone) in today..weekEnd }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }

    Box(modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Text("Tasks", style = MaterialTheme.typography.displayMedium, modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() })
            }
            item {
                val done = state.workItems.count { it.done }
                Row(Modifier.height(IntrinsicSize.Min).padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Counter("$open", "To do", AkColor.Inverse, AkColor.OnInverse, Modifier.weight(1f).fillMaxHeight())
                    Counter("$examsThisWeek", if (examsThisWeek == 1) "Exam this week" else "Exams this week", AkColor.TertiaryContainer, AkColor.OnTertiaryContainer, Modifier.weight(1f).fillMaxHeight())
                    Counter("$done", "Done", AkColor.PrimaryContainer, AkColor.OnPrimaryContainer, Modifier.weight(1f).fillMaxHeight())
                }
            }
            if (state.workItems.isEmpty()) {
                item {
                    Text(
                        "Nothing due yet. Add a deadline, an exam or a quiz.",
                        Modifier.fillMaxWidth().padding(vertical = 32.dp, horizontal = 4.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        color = AkColor.Muted,
                    )
                }
            }
            if (state.workItems.isNotEmpty()) {
                item {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MorphChip("All", selected = only == null, onClick = { only = null })
                        WorkType.entries.forEach { t -> MorphChip(t.plural, selected = only == t, onClick = { only = t }) }
                    }
                }
                if (sections.isEmpty()) {
                    item {
                        Text(
                            "No ${only?.plural?.lowercase()} yet.",
                            Modifier.padding(vertical = 24.dp, horizontal = 4.dp),
                            style = MaterialTheme.typography.bodyLarge,
                            color = AkColor.Muted,
                        )
                    }
                }
            }
            sections.forEach { (type, rows) ->
                item(key = type) { Section(type.plural) }
                items(rows, key = { it.id }) { w ->
                    val subject = state.subject(w.subjectId.orEmpty())
                    if (type.isEvent) {
                        ExamRow(w, subject, zone, today, canTick = w.canComplete(now), actions, onOpen = { editing = w.id })
                    } else {
                        TodoRow(w, subject, zone, today, actions, onOpen = { editing = w.id })
                    }
                }
                if (type == lastEvent) {
                    item {
                        Text(
                            "Exams and quizzes unlock once they start, so you can't tick one off early.",
                            Modifier.padding(horizontal = 4.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = AkColor.Muted,
                        )
                    }
                }
            }
            item { AddTile("Add", onClick = { adding = true }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) }
        }
    }

    val subjects = state.currentOrNull?.subjects.orEmpty().filter { !it.dropped }
    val item = state.workItems.firstOrNull { it.id == editing }
    if (adding || item != null) {
        WorkSheet(
            initial = item,
            subjects = subjects,
            zone = zone,
            onSave = { input ->
                actions.save(item?.id, input) {
                    adding = false
                    editing = null
                    // Otherwise what was just saved would be missing from the list.
                    if (only != input.type) only = null
                }
            },
            onDelete = item?.let { { actions.delete(it.id); editing = null } },
            onDismiss = { adding = false; editing = null },
        )
    }
}

@Composable
private fun Counter(value: String, label: String, color: Color, onColor: Color, modifier: Modifier = Modifier) {
    Tile(modifier.semantics(mergeDescendants = true) {}, color = color, contentColor = onColor) {
        Text(value, style = MaterialTheme.typography.headlineMedium)
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun Section(title: String) {
    Text(
        title,
        Modifier.padding(start = 4.dp, top = 16.dp, bottom = 4.dp).semantics { heading() },
        style = MaterialTheme.typography.titleLarge,
    )
}

private val itemName @Composable get() = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp)

@Composable
private fun ExamRow(e: WorkItem, subject: Subject?, zone: ZoneId, today: LocalDate, canTick: Boolean, actions: TaskActions, onOpen: () -> Unit) {
    val shape = subject?.shape ?: SubjectShape.Arch
    val day = e.dueDay(zone)
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(24.dp),
        color = AkColor.SurfaceLow,
        modifier = Modifier.fillMaxWidth().alpha(if (e.done) 0.65f else 1f),
    ) {
        Row(
            Modifier.padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ShapeBadge(shape, 60.dp) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(day.format(DAY).uppercase(), style = MaterialTheme.typography.labelSmall, color = shape.onFill)
                    Text("${day.dayOfMonth}", style = MaterialTheme.typography.titleLarge, color = shape.onFill)
                }
            }
            Column(Modifier.weight(1f)) {
                StrikeText(e.title, e.done, itemName, AkColor.Ink)
                Text(
                    if (e.done) "Taken" else "${e.type.label} · ${dueLabel(e, zone, today)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = AkColor.Quiet,
                )
            }
            if (canTick || e.done) {
                Checkbox(
                    checked = e.done,
                    onCheckedChange = { actions.toggle(e.id, it) },
                    modifier = Modifier.pop(e.done).semantics { contentDescription = "Mark ${e.title} ${if (e.done) "not taken" else "taken"}" },
                    colors = CheckboxDefaults.colors(checkedColor = AkColor.Inverse),
                )
            } else {
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Outlined.Lock,
                        contentDescription = "Can be marked done after ${dueLabel(e, zone, today)}",
                        tint = AkColor.Faint,
                    )
                }
            }
        }
    }
}

@Composable
private fun TodoRow(d: WorkItem, subject: Subject?, zone: ZoneId, today: LocalDate, actions: TaskActions, onOpen: () -> Unit) {
    Surface(onClick = onOpen, shape = RoundedCornerShape(24.dp), color = AkColor.SurfaceLow, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(start = 4.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = d.done,
                onCheckedChange = { actions.toggle(d.id, it) },
                modifier = Modifier.pop(d.done).semantics { contentDescription = "Mark ${d.title} ${if (d.done) "not done" else "done"}" },
                colors = CheckboxDefaults.colors(checkedColor = AkColor.Inverse),
            )
            Column(Modifier.weight(1f)) {
                StrikeText(d.title, d.done, itemName, if (d.done) AkColor.Faint else AkColor.Ink)
                Text(
                    listOfNotNull(d.type.label, subject?.name, if (d.done) "Done" else dueLabel(d, zone, today)).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = AkColor.Quiet,
                )
            }
            if (subject != null) ShapeBadge(subject.shape, 28.dp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun WorkSheet(
    initial: WorkItem?,
    subjects: List<Subject>,
    zone: ZoneId,
    onSave: (WorkInput) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val today = LocalDate.now(zone)
    var type by rememberSaveable { mutableStateOf(initial?.type ?: WorkType.Deadline) }
    var title by rememberSaveable { mutableStateOf(initial?.title.orEmpty()) }
    var subjectId by rememberSaveable { mutableStateOf(initial?.subjectId) }
    var dueEpochDay by rememberSaveable { mutableStateOf((initial?.dueDay(zone) ?: today.plusDays(1)).toEpochDay()) }
    var minutes by rememberSaveable { mutableStateOf(initial?.dueAt?.atZone(zone)?.toLocalTime()?.toSecondOfDay()?.div(60)) }
    var tried by rememberSaveable { mutableStateOf(false) }
    var pickDate by rememberSaveable { mutableStateOf(false) }
    var pickTime by rememberSaveable { mutableStateOf(false) }
    val due = LocalDate.ofEpochDay(dueEpochDay)
    val input = WorkInput(type, title, subjectId, due, minutes).named(subjects.firstOrNull { it.id == subjectId }?.name)
    val error = if (tried) input.titleError() else null
    var fails by rememberSaveable { mutableIntStateOf(0) }
    val sfx = LocalSfx.current

    AkSheet("${if (initial == null) "New" else "Edit"} ${type.label.lowercase()}", onDismiss) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            WorkType.entries.forEach { t ->
                MorphChip(t.label, selected = t == type, onClick = { type = t })
            }
        }
        OutlinedTextField(
            value = title,
            onValueChange = { title = it.take(220) },
            label = { Text(if (type == WorkType.Deadline) "What's due?" else "What's the ${type.label.lowercase()}?") },
            singleLine = true,
            isError = error != null,
            supportingText = when {
                error != null -> { { Text(error, Modifier.semantics { liveRegion = LiveRegionMode.Polite }) } }
                type.isEvent -> { { Text("Optional if you pick a subject.") } }
                else -> null
            },
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = AkColor.Primary, focusedLabelColor = AkColor.Primary, cursorColor = AkColor.Primary),
            modifier = Modifier.fillMaxWidth().shake(if (error != null) fails else 0),
        )
        if (subjects.isNotEmpty()) {
            Text("Subject", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                MorphChip("None", selected = subjectId == null, onClick = { subjectId = null }, minHeight = 44.dp)
                subjects.forEach { s ->
                    MorphChip(s.name, selected = s.id == subjectId, onClick = { subjectId = s.id }, minHeight = 44.dp)
                }
            }
        }
        Text("Due", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Today" to today, "Tomorrow" to today.plusDays(1), "In a week" to today.plusDays(7)).forEach { (label, day) ->
                MorphChip(label, selected = due == day, onClick = { dueEpochDay = day.toEpochDay() }, minHeight = 44.dp)
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val custom = due != today && due != today.plusDays(1) && due != today.plusDays(7)
            MorphChip(if (custom) due.format(MONTH_DAY) else "Pick a date", selected = custom, onClick = { pickDate = true }, minHeight = 44.dp)
            MorphChip(
                minutes?.let { LocalTime.ofSecondOfDay(it * 60L).format(TIME) } ?: "Set a time",
                selected = minutes != null,
                onClick = { pickTime = true },
                minHeight = 44.dp,
            )
            MorphChip("All day", selected = minutes == null, onClick = { minutes = null }, minHeight = 44.dp)
        }
        Button(
            onClick = {
                tried = true
                if (input.titleError() == null) onSave(input) else { fails++; sfx(Sfx.Error) }
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AkColor.Primary),
        ) { Text(if (initial == null) "Add ${type.label.lowercase()}" else "Save changes", style = MaterialTheme.typography.labelLarge) }
        if (onDelete != null) {
            TextButton(onClick = onDelete, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("Delete", style = MaterialTheme.typography.labelLarge, color = AkColor.Error)
            }
        }
    }

    if (pickDate) {
        // DatePicker works in UTC millis; the picked day is a calendar date, not an instant.
        val picker = rememberDatePickerState(initialSelectedDateMillis = due.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    picker.selectedDateMillis?.let { dueEpochDay = it / 86_400_000L }
                    pickDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Cancel") } },
        ) { DatePicker(picker) }
    }
    if (pickTime) {
        val start = minutes ?: (8 * 60)
        val picker = rememberTimePickerState(initialHour = start / 60, initialMinute = start % 60)
        DatePickerDialog(
            onDismissRequest = { pickTime = false },
            confirmButton = {
                TextButton(onClick = { minutes = picker.hour * 60 + picker.minute; pickTime = false }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text("Cancel") } },
        ) { Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { TimePicker(picker) } }
    }
}
