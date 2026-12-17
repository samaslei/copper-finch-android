package com.akadi.studenthub.ui.screens.schedule

import com.akadi.studenthub.ui.screens.start.Target
import com.akadi.studenthub.ui.screens.start.coachTarget
import com.akadi.studenthub.ui.components.settleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.TaskAlt
import com.akadi.studenthub.ui.components.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.akadi.studenthub.ui.components.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.akadi.studenthub.data.AkadiState
import com.akadi.studenthub.data.ClassInput
import com.akadi.studenthub.data.ClassTime
import com.akadi.studenthub.data.Subject
import com.akadi.studenthub.data.WorkInput
import com.akadi.studenthub.data.WorkItem
import com.akadi.studenthub.data.WorkType
import com.akadi.studenthub.data.clashes
import com.akadi.studenthub.data.named
import com.akadi.studenthub.data.titleError
import com.akadi.studenthub.ui.components.LocalSfx
import com.akadi.studenthub.ui.components.MorphChip
import com.akadi.studenthub.ui.components.Sfx
import com.akadi.studenthub.ui.components.shake
import com.akadi.studenthub.ui.screens.subject.Stepper
import com.akadi.studenthub.ui.shapes.ShapeBadge
import com.akadi.studenthub.ui.theme.AkColor
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.TextStyle
import java.util.Locale

private val Kind.tabIcon: ImageVector
    get() = when (this) {
        Kind.Class -> Icons.Outlined.School
        Kind.Assignment -> Icons.AutoMirrored.Outlined.Assignment
        Kind.Exam -> Icons.Outlined.Lock
        Kind.Todo -> Icons.Outlined.TaskAlt
    }

/**
 * Add or edit with folder-divider tabs: the open tab is full colour and flows into a band of
 * the same colour; closed tabs are paler and tuck behind it, the one nearer the open tab on top.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddSheet(
    request: SheetRequest,
    state: AkadiState,
    classes: List<ClassTime>,
    today: LocalDate,
    zone: ZoneId,
    now: Instant,
    actions: ScheduleActions,
    onSaved: (LocalDate?) -> Unit,
    onDismiss: () -> Unit,
) {
    val editingClass = request.classId?.let { id -> state.classTimes.firstOrNull { it.id == id } }
    val editingWork = request.workId?.let { id -> state.workItems.firstOrNull { it.id == id } }
    val tabs = when {
        editingClass != null -> listOf(Kind.Class)
        editingWork != null -> listOf(Kind.Assignment, Kind.Exam, Kind.Todo)
        else -> Kind.entries
    }
    var kind by rememberSaveable { mutableStateOf(request.kind) }
    val subjects = state.currentOrNull?.subjects.orEmpty().filter { !it.dropped }
    val first = tabs.first() == kind
    val last = tabs.last() == kind

    val sfx = LocalSfx.current
    LaunchedEffect(Unit) { sfx(Sfx.Open) }
    ModalBottomSheet(
        onDismissRequest = { sfx(Sfx.Close); onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.Transparent,
        contentColor = AkColor.Ink,
        dragHandle = null,
        shape = RoundedCornerShape(0.dp),
        tonalElevation = 0.dp,
    ) {
        Column(Modifier.fillMaxHeight(0.8f)) {
            FolderTabs(tabs, kind, onPick = { kind = it })
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(kind.color, RoundedCornerShape(topStart = if (first) 0.dp else 16.dp, topEnd = if (last) 0.dp else 16.dp))
                    .padding(top = 10.dp),
            ) {
                Surface(shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp), color = AkColor.Bg, modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                    Column(
                        Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 24.dp).navigationBarsPadding().imePadding(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (kind == Kind.Class) Column(Modifier.coachTarget(Target.ClassForm), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ClassForm(
                                initial = editingClass,
                                subjects = subjects,
                                classes = classes,
                                onSave = { input ->
                                    actions.saveClass(editingClass?.id, input) {
                                        onSaved((0L..6L).map { today.plusDays(it) }.firstOrNull { it.dayOfWeek in input.days })
                                    }
                                },
                                onDelete = editingClass?.let { c -> { actions.deleteClass(c.id); onDismiss() } },
                            )
                        } else Column(Modifier.coachTarget(Target.WorkForm), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            WorkForm(
                                kind = kind,
                                initial = editingWork,
                                prefillDay = request.day,
                                prefillMinute = request.minute,
                                subjects = subjects,
                                classes = classes,
                                work = state.workItems,
                                today = today,
                                zone = zone,
                                now = now,
                                onSave = { input -> actions.saveWork(editingWork?.id, input) { onSaved(input.dueDate) } },
                                onDelete = editingWork?.let { w -> { actions.deleteWork(w.id); onDismiss() } },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderTabs(tabs: List<Kind>, open: Kind, onPick: (Kind) -> Unit) {
    val openAt = tabs.indexOf(open)
    Layout(
        content = {
            tabs.forEachIndexed { i, k ->
                // the tab must still fill the slot the layout gives it
                Box(Modifier.settleIn(i), propagateMinConstraints = true) { FolderTab(k, k == open, fillLeft = i > 0, fillRight = i < tabs.lastIndex) { onPick(k) } }
            }
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) { measurables, c ->
        val overlap = 10.dp.roundToPx()
        val n = measurables.size
        // the open tab gets half again the room, so its label fits
        val total = c.maxWidth + overlap * (n - 1)
        val unit = total / (n + 0.5f)
        val widths = List(n) { i -> if (i == openAt) (unit * 1.5f).toInt() else unit.toInt() }
        val h = maxOf(c.minHeight, 48.dp.roundToPx())
        val placeables = measurables.mapIndexed { i, m -> m.measure(Constraints.fixed(if (i == n - 1) total - widths.dropLast(1).sum() else widths[i], h)) }
        layout(c.maxWidth, h) {
            var x = 0
            placeables.forEachIndexed { i, p ->
                // open tab on top; among closed ones, the one nearer the open tab sits higher
                p.place(x, 0, zIndex = if (i == openAt) 10f else 5f - kotlin.math.abs(i - openAt))
                x += p.width - overlap
            }
        }
    }
}

@Composable
private fun FolderTab(kind: Kind, open: Boolean, fillLeft: Boolean, fillRight: Boolean, onClick: () -> Unit) {
    val color = if (open) kind.color else lerp(kind.color, AkColor.Bg, 0.4f)
    val drop = if (open) 0.dp else 6.dp
    Box(
        Modifier
            .drawBehind {
                val top = drop.toPx()
                val r = 12.dp.toPx()
                drawRoundRect(color, topLeft = androidx.compose.ui.geometry.Offset(0f, top), size = androidx.compose.ui.geometry.Size(size.width, size.height - top + 1f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(r))
                // square off the bottom so the tab runs straight into the band; a closed tab runs on
                // under the band, so it shows where the band's top corner rounds away
                val under = if (open) 1f else 20.dp.toPx()
                drawRect(color, topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - r), size = androidx.compose.ui.geometry.Size(size.width, r + under))
                if (open) {
                    val h = size.height
                    // concave fillets where the open tab meets the band
                    if (fillLeft) drawPath(
                        Path().apply {
                            moveTo(0f, h - r); lineTo(0f, h); lineTo(-r, h)
                            arcTo(Rect(-2 * r, h - 2 * r, 0f, h), 90f, -90f, false); close()
                        },
                        color,
                    )
                    if (fillRight) drawPath(
                        Path().apply {
                            moveTo(size.width, h - r); lineTo(size.width, h); lineTo(size.width + r, h)
                            arcTo(Rect(size.width, h - 2 * r, size.width + 2 * r, h), 90f, 90f, false); close()
                        },
                        color,
                    )
                }
            }
            .semantics { role = Role.Tab; selected = open }
            .then(if (open) Modifier else Modifier.clickable(role = Role.Tab, onClick = onClick)),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.padding(start = 12.dp, end = 12.dp, top = drop),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(kind.tabIcon, contentDescription = null, tint = kind.onColor, modifier = Modifier.size(16.dp))
            Text(kind.label, style = MaterialTheme.typography.labelLarge, color = kind.onColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
}

@Composable
private fun Help(text: String, live: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = AkColor.Muted,
        modifier = if (live) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubjectChips(subjects: List<Subject>, selected: String?, allowNone: Boolean, onPick: (String?) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (allowNone) MorphChip("No subject", selected = selected == null, onClick = { onPick(null) }, minHeight = 44.dp)
        subjects.forEach { s ->
            MorphChip(s.short, selected = s.id == selected, onClick = { onPick(s.id) }, minHeight = 44.dp, leading = { ShapeBadge(s.shape, 20.dp) })
        }
    }
}

private val LENGTHS = listOf(60, 90, 120, 180)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun ClassForm(
    initial: ClassTime?,
    subjects: List<Subject>,
    classes: List<ClassTime>,
    onSave: (ClassInput) -> Unit,
    onDelete: (() -> Unit)?,
) {
    if (subjects.isEmpty()) {
        Help("Class times belong to a subject. Add your subjects first, then come back to set their times.")
        return
    }
    var subjectId by rememberSaveable { mutableStateOf(initial?.subjectId ?: (subjects.firstOrNull { s -> classes.none { it.subjectId == s.id } } ?: subjects.first()).id) }
    var days by rememberSaveable { mutableStateOf(initial?.days?.map { it.value } ?: emptyList()) }
    val used = classes.filter { it.id != initial?.id }.map { it.startMinute }.distinct().sorted()
    var start by rememberSaveable { mutableIntStateOf(initial?.startMinute ?: used.firstOrNull() ?: (8 * 60)) }
    var length by rememberSaveable { mutableIntStateOf(initial?.lengthMinutes ?: 90) }
    var other by rememberSaveable { mutableStateOf(initial != null && initial.lengthMinutes !in LENGTHS) }
    var room by rememberSaveable { mutableStateOf(initial?.room.orEmpty()) }
    var pickTime by rememberSaveable { mutableStateOf(false) }
    val subject = subjects.firstOrNull { it.id == subjectId } ?: subjects.first()
    val input = ClassInput(subject.id, days.map(DayOfWeek::of).toSet(), start, length, room, initial?.remindMinutes ?: 10)
    val error = input.error()
    val clash = clashes(classes, input, initial?.id)

    Label("Subject")
    val has = classes.any { it.subjectId == subject.id && it.id != initial?.id }
    if (initial == null) Help(if (has) "${subject.short} already has class times; this adds another." else "${subject.short} has no class times yet.", live = true)
    SubjectChips(subjects, subject.id, allowNone = false) { id -> id?.let { subjectId = it } }

    Label("Days")
    Surface(shape = RoundedCornerShape(14.dp), color = AkColor.SurfaceLow, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(3.dp)) {
            DayOfWeek.entries.forEach { d ->
                val on = d.value in days
                Surface(
                    onClick = { days = if (on) days - d.value else days + d.value },
                    shape = RoundedCornerShape(11.dp),
                    color = if (on) AkColor.Inverse else Color.Transparent,
                    contentColor = if (on) AkColor.OnInverse else AkColor.Muted,
                    modifier = Modifier.weight(1f).semantics { role = Role.Checkbox; selected = on },
                ) {
                    Box(Modifier.heightIn(min = 44.dp), contentAlignment = Alignment.Center) {
                        Text(d.getDisplayName(TextStyle.NARROW, Locale.ENGLISH), style = MaterialTheme.typography.labelLarge, modifier = Modifier.semantics { contentDescription = d.getDisplayName(TextStyle.FULL, Locale.ENGLISH) })
                    }
                }
            }
        }
    }

    Label("Starts")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        used.forEach { m -> MorphChip(clock(m), selected = start == m, onClick = { start = m }, minHeight = 44.dp) }
        val custom = start !in used
        MorphChip(if (custom) clock(start) else "Pick a time", selected = custom, onClick = { pickTime = true }, minHeight = 44.dp)
    }
    if (used.isNotEmpty()) Help("Times you already use, or pick another.")

    Label("How long")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LENGTHS.forEach { m -> MorphChip(lengthText(m), selected = !other && length == m, onClick = { other = false; length = m }, minHeight = 44.dp) }
        MorphChip("Other", selected = other, onClick = { other = true }, minHeight = 44.dp)
    }
    if (other) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stepper("−", "15 minutes shorter", enabled = length > 15, container = AkColor.SurfaceLow) { length -= 15 }
            Text(lengthText(length), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            Stepper("+", "15 minutes longer", enabled = start + length + 15 <= 24 * 60, container = AkColor.SurfaceLow) { length += 15 }
        }
    }
    Text("${clock(start)} to ${clock((start + length).coerceAtMost(24 * 60 - 1))}", style = MaterialTheme.typography.titleSmall)

    OutlinedTextField(
        value = room,
        onValueChange = { room = it.take(80) },
        label = { Text("Room (optional)") },
        placeholder = { Text("e.g. Room 110") },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = fieldColors(),
        modifier = Modifier.fillMaxWidth(),
    )

    if (clash.isNotEmpty()) {
        val text = clash.joinToString(" and ") { c ->
            val name = subjects.firstOrNull { it.id == c.subjectId }?.short ?: "Another class"
            val shared = c.days.intersect(input.days).sorted().joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Locale.ENGLISH) }
            "$name on $shared, ${clock(c.startMinute)}–${clock(c.endMinute)}"
        }
        Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFFFCE3DF), contentColor = Color(0xFF8C1D18), modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
            Text("Overlaps $text.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp))
        }
    }

    val dayList = input.days.sorted().joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Locale.ENGLISH) }
    Button(
        onClick = { onSave(input) },
        enabled = error == null,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(top = 6.dp),
        colors = ButtonDefaults.buttonColors(containerColor = AkColor.Primary),
    ) {
        Text(
            when {
                error != null -> error.removeSuffix(".")
                initial != null -> "Save changes"
                else -> "Add ${subject.short} on $dayList"
            },
            style = MaterialTheme.typography.labelLarge,
        )
    }
    if (onDelete != null) DeleteButton(onDelete)

    if (pickTime) {
        val picker = rememberTimePickerState(initialHour = start / 60, initialMinute = start % 60)
        DatePickerDialog(
            onDismissRequest = { pickTime = false },
            confirmButton = { TextButton(onClick = { start = picker.hour * 60 + picker.minute; pickTime = false }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text("Cancel") } },
        ) { Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { TimePicker(picker) } }
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(focusedBorderColor = AkColor.Primary, focusedLabelColor = AkColor.Primary, cursorColor = AkColor.Primary)

@Composable
private fun DeleteButton(onDelete: () -> Unit) {
    TextButton(onClick = onDelete, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text("Delete", style = MaterialTheme.typography.labelLarge, color = AkColor.Error)
    }
}

private fun Kind.defaultType(quiz: Boolean) = when (this) {
    Kind.Assignment -> WorkType.Deadline
    Kind.Exam -> if (quiz) WorkType.Quiz else WorkType.Exam
    else -> WorkType.Task
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun WorkForm(
    kind: Kind,
    initial: WorkItem?,
    prefillDay: LocalDate?,
    prefillMinute: Int?,
    subjects: List<Subject>,
    classes: List<ClassTime>,
    work: List<WorkItem>,
    today: LocalDate,
    zone: ZoneId,
    now: Instant,
    onSave: (WorkInput) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var quiz by rememberSaveable { mutableStateOf(initial?.type == WorkType.Quiz) }
    var title by rememberSaveable { mutableStateOf(initial?.title.orEmpty()) }
    var subjectId by rememberSaveable { mutableStateOf(initial?.subjectId) }
    var dueEpochDay by rememberSaveable { mutableStateOf((initial?.dueDay(zone) ?: prefillDay ?: if (kind == Kind.Todo) today else today.plusDays(1)).toEpochDay()) }
    var minutes by rememberSaveable { mutableStateOf(initial?.startMinute(zone) ?: prefillMinute) }
    // a to-do's end time, as minutes after its start; null for none
    var length by rememberSaveable { mutableStateOf(initial?.lengthMinutes) }
    var pickEndTime by rememberSaveable { mutableStateOf(false) }
    var tried by rememberSaveable { mutableStateOf(false) }
    var fails by rememberSaveable { mutableIntStateOf(0) }
    var pickDate by rememberSaveable { mutableStateOf(false) }
    var pickTime by rememberSaveable { mutableStateOf(false) }
    // How many days in a row a to-do or assignment runs; the end moves with the start date.
    var span by rememberSaveable { mutableIntStateOf(initial?.let { (it.lastDay(zone).toEpochDay() - it.dueDay(zone).toEpochDay()).toInt() + 1 } ?: 1) }
    var pickEnd by rememberSaveable { mutableStateOf(false) }
    val sfx = LocalSfx.current
    val type = kind.defaultType(quiz)
    val due = LocalDate.ofEpochDay(dueEpochDay)
    val ends = length?.takeIf { kind == Kind.Todo && minutes != null && minutes!! + it <= 24 * 60 }
    val input = WorkInput(type, title, subjectId, due, minutes, endDate = if (kind != Kind.Exam && span > 1) due.plusDays(span - 1L) else null, lengthMinutes = ends).named(subjects.firstOrNull { it.id == subjectId }?.name)
    val error = if (tried) input.titleError() else null
    val clash = if (kind == Kind.Todo) minutes?.let { m -> todoDuring(work, (0 until span).map { due.plusDays(it.toLong()) }, m, m + (ends ?: 1), zone, initial?.id) } else null

    if (kind == Kind.Exam) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MorphChip("Exam", selected = !quiz, onClick = { quiz = false }, minHeight = 44.dp)
            MorphChip("Quiz", selected = quiz, onClick = { quiz = true }, minHeight = 44.dp)
        }
    }
    OutlinedTextField(
        value = title,
        onValueChange = { title = it.take(220) },
        label = {
            Text(
                when (kind) {
                    Kind.Assignment -> "What's due?"
                    Kind.Exam -> "What's the ${type.label.lowercase()}?"
                    else -> "What do you want to do?"
                },
            )
        },
        singleLine = true,
        isError = error != null,
        supportingText = when {
            error != null -> { { Text(error, Modifier.semantics { liveRegion = LiveRegionMode.Polite }) } }
            kind == Kind.Exam -> { { Text("Optional if you pick a subject.") } }
            else -> null
        },
        shape = RoundedCornerShape(14.dp),
        colors = fieldColors(),
        modifier = Modifier.fillMaxWidth().shake(if (error != null) fails else 0),
    )
    if (subjects.isNotEmpty()) {
        Label(if (kind == Kind.Todo) "Subject (optional)" else "Subject")
        SubjectChips(subjects, subjectId, allowNone = true) { subjectId = it }
    }

    Label(if (kind == Kind.Assignment) "Due" else "When")
    val nowLocal = now.atZone(zone).toLocalDateTime()
    val suggestions = if (kind == Kind.Assignment && subjectId != null) nextMeetings(classes, subjectId!!, nowLocal) else emptyList()
    if (suggestions.isNotEmpty()) {
        Help("Suggested from your ${subjects.firstOrNull { it.id == subjectId }?.short} classes.")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            suggestions.forEachIndexed { i, t ->
                val m = t.hour * 60 + t.minute
                // a weekday alone is ambiguous past this week (a class meeting once a week gave "Thu" twice)
                val d = t.toLocalDate()
                val dayText = when {
                    d == today -> "Today"
                    d == today.plusDays(1) -> "Tomorrow"
                    d < today.plusDays(7) -> t.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
                    else -> d.format(MONTH_DAY)
                }
                MorphChip(
                    "${if (i == 0) "Next class" else "Class after"} · $dayText ${clock(m)}",
                    selected = due == t.toLocalDate() && minutes == m,
                    onClick = { dueEpochDay = t.toLocalDate().toEpochDay(); minutes = m },
                    minHeight = 44.dp,
                )
            }
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("Today" to today, "Tomorrow" to today.plusDays(1), "In a week" to today.plusDays(7)).forEach { (label, day) ->
            MorphChip(label, selected = due == day, onClick = { dueEpochDay = day.toEpochDay() }, minHeight = 44.dp)
        }
    }
    // Second row: Pick a date, Set a time, All day (tester report R-006).
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val custom = due != today && due != today.plusDays(1) && due != today.plusDays(7)
        MorphChip(if (custom) due.format(MONTH_DAY) else "Pick a date", selected = custom, onClick = { pickDate = true }, minHeight = 44.dp)
        MorphChip(minutes?.let(::clock) ?: "Set a time", selected = minutes != null, onClick = { pickTime = true }, minHeight = 44.dp)
        MorphChip("All day", selected = minutes == null, onClick = { minutes = null }, minHeight = 44.dp)
    }
    // A to-do with a time can also end at a set time.
    if (kind == Kind.Todo && minutes != null) {
        val from = minutes!!
        Label("Ends")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MorphChip("No end time", selected = ends == null, onClick = { length = null }, minHeight = 44.dp)
            listOf(30, 60, 120).filter { from + it <= 24 * 60 }.forEach { m -> MorphChip(lengthText(m), selected = ends == m, onClick = { length = m }, minHeight = 44.dp) }
            val custom = ends != null && ends !in listOf(30, 60, 120)
            MorphChip(if (custom) "Until ${clock(from + ends!!)}" else "Pick a time", selected = custom, onClick = { pickEndTime = true }, minHeight = 44.dp)
        }
        if (ends != null) Text("${clock(from)} to ${clock(from + ends)}", style = MaterialTheme.typography.titleSmall)
    }
    // A to-do may sit over classes and assignments, not over another to-do: say which, and offer the time after it.
    if (clash != null) {
        val r = clash.planned(zone)!!
        val after = r.first + (clash.lengthMinutes ?: ASSUMED_MINUTES)
        Text(
            "Runs into your to-do \"${clash.title}\" (" + (if (clash.lengthMinutes != null) "${clock(r.first)}–${clock(r.last + 1)}" else clock(r.first)) + ").",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF8C1D18),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (after < 24 * 60) MorphChip("After it · ${clock(after)}", selected = false, onClick = { minutes = after }, minHeight = 44.dp)
    }
    if (kind != Kind.Exam) {
        Label("How long")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            (1..3).forEach { n -> MorphChip(if (n == 1) "1 day" else "$n days", selected = span == n, onClick = { span = n }, minHeight = 44.dp) }
            val longer = span > 3
            MorphChip(if (longer) "Until ${due.plusDays(span - 1L).format(MONTH_DAY)}" else "Until a date", selected = longer, onClick = { pickEnd = true }, minHeight = 44.dp)
        }
    }

    Button(
        onClick = {
            tried = true
            if (input.titleError() == null) onSave(input) else { fails++; sfx(Sfx.Error) }
        },
        enabled = clash == null,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(top = 6.dp),
        colors = ButtonDefaults.buttonColors(containerColor = AkColor.Primary),
    ) { Text(if (initial == null) "Add ${type.label.lowercase()}" else "Save changes", style = MaterialTheme.typography.labelLarge) }
    if (onDelete != null) DeleteButton(onDelete)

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
    if (pickEnd) {
        val first = due.plusDays(1)
        val picker = rememberDatePickerState(
            initialSelectedDateMillis = due.plusDays(maxOf(span, 2) - 1L).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis / 86_400_000L >= first.toEpochDay()
            },
        )
        DatePickerDialog(
            onDismissRequest = { pickEnd = false },
            confirmButton = {
                TextButton(onClick = {
                    picker.selectedDateMillis?.let { span = (it / 86_400_000L - dueEpochDay).toInt() + 1 }
                    pickEnd = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickEnd = false }) { Text("Cancel") } },
        ) { DatePicker(picker, title = { Text("Last day", Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp)) }) }
    }
    if (pickTime) {
        val startAt = minutes ?: (8 * 60)
        val picker = rememberTimePickerState(initialHour = startAt / 60, initialMinute = startAt % 60)
        DatePickerDialog(
            onDismissRequest = { pickTime = false },
            confirmButton = { TextButton(onClick = { minutes = picker.hour * 60 + picker.minute; pickTime = false }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text("Cancel") } },
        ) { Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { TimePicker(picker) } }
    }
    if (pickEndTime && minutes != null) {
        val from = minutes!!
        val endAt = (from + (ends ?: 60)).coerceAtMost(24 * 60 - 1)
        val picker = rememberTimePickerState(initialHour = endAt / 60, initialMinute = endAt % 60)
        DatePickerDialog(
            onDismissRequest = { pickEndTime = false },
            // an end at or before the start isn't an end; keep what was there
            confirmButton = { TextButton(onClick = { (picker.hour * 60 + picker.minute - from).takeIf { it > 0 }?.let { length = it }; pickEndTime = false }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { pickEndTime = false }) { Text("Cancel") } },
        ) { Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { TimePicker(picker) } }
    }
}
