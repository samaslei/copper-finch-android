package com.akadi.studenthub.ui.screens.schedule

import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import com.akadi.studenthub.ui.screens.start.Target
import com.akadi.studenthub.ui.screens.start.coachTarget
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import com.akadi.studenthub.ui.components.animationsOff
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.expandVertically
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.akadi.studenthub.data.AkadiState
import com.akadi.studenthub.data.WorkItem
import com.akadi.studenthub.ui.components.StrikeText
import com.akadi.studenthub.ui.components.pop
import com.akadi.studenthub.ui.shapes.ShapeBadge
import com.akadi.studenthub.ui.theme.AkColor
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import com.akadi.studenthub.ui.components.RollingText

internal val Kind.color
    get() = when (this) {
        Kind.Class -> AkColor.KindClass
        Kind.Assignment -> AkColor.KindAssignment
        Kind.Exam -> AkColor.KindExam
        Kind.Todo -> AkColor.KindTodo
    }

internal val Kind.onColor
    get() = when (this) {
        Kind.Class -> AkColor.OnKindClass
        Kind.Assignment -> AkColor.OnKindAssignment
        Kind.Exam -> AkColor.OnKindExam
        Kind.Todo -> AkColor.OnKindTodo
    }

/** A shade of the kind's colour strong enough for a small dot on a light background. */
internal val Kind.dot get() = lerp(color, onColor, 0.4f)

private val WEEKDAY = DateTimeFormatter.ofPattern("EEE", java.util.Locale.ENGLISH)
private val RowLine = Color(0xFFF1E4DE)

/** "Today · 4:00 PM", "Tomorrow · all day" or "Dec 12 · 9:00 AM"; Home's next-up card uses it. */
internal fun dueLabel(item: WorkItem, zone: ZoneId, today: LocalDate): String {
    val date = span(item, zone, today) { day ->
        when (day) {
            today -> "Today"
            today.plusDays(1) -> "Tomorrow"
            else -> day.format(MONTH_DAY)
        }
    }
    return "$date · ${item.startMinute(zone)?.let(::clock) ?: "all day"}"
}

/** One day as [word] gives it; work over several days as "Mon–Wed", or "Until Wed" once it has started. */
private fun span(w: WorkItem, zone: ZoneId, today: LocalDate, word: (LocalDate) -> String): String {
    val first = w.dueDay(zone)
    val last = w.lastDay(zone)
    return when {
        last == first -> word(first)
        // "until today", "until tomorrow"; a weekday or date keeps its capital ("Until Wed")
        first < today -> "Until " + word(last).let { if (last == today || last == today.plusDays(1)) it.replaceFirstChar(Char::lowercase) else it }
        else -> "${word(first)}–${word(last)}"
    }
}

/** "Today", "Tomorrow", "Wed" this week, else "Dec 22"; with the time for timed items. */
internal fun whenText(w: WorkItem, zone: ZoneId, today: LocalDate): String {
    val date = span(w, zone, today) { day ->
        when {
            day == today -> "Today"
            day == today.plusDays(1) -> "Tomorrow"
            day > today && day < today.plusDays(7) -> day.format(WEEKDAY)
            else -> day.format(MONTH_DAY)
        }
    }
    return w.startMinute(zone)?.let { "$date ${clock(it)}" } ?: date
}

@Composable
internal fun Upcoming(state: AkadiState, now: Instant, zone: ZoneId, only: List<String>, actions: ScheduleActions, onOpen: (SheetRequest) -> Unit) {
    val still = animationsOff()
    val today = now.atZone(zone).toLocalDate()
    var open by rememberSaveable { mutableStateOf(listOf<String>()) }
    // a row just ticked holds its place while its tick and strike play, then drops to the done ones
    var settling by remember { mutableStateOf(setOf<String>()) }
    val scope = rememberCoroutineScope()
    val tick: (String, Boolean) -> Unit = { id, done ->
        actions.toggle(id, done)
        if (done && !still) { settling = settling + id; scope.launch { delay(900); settling = settling - id } }
    }
    val ticking = actions.copy(toggle = tick)
    fun items(k: Kind): Pair<List<WorkItem>, Int> {
        val mine = state.workItems.filter { it.kind == k }
        val ahead = mine.filter { it.upcoming(now, zone) || it.id in settling }.sortedBy { it.dueInstant(zone) }
        // ticked today or later stays, struck through, so a mis-tap can be undone
        val done = mine.filter { it.done && it.id !in settling && it.lastDay(zone) >= today }.sortedBy { it.dueInstant(zone) }
        return ahead + done to ahead.size
    }
    listOf(
        Kind.Exam to "No exams coming up.",
        Kind.Assignment to "Nothing due. Add one with +.",
        Kind.Todo to "Nothing to do. Add one with +.",
    ).forEach { (kind, empty) ->
        val (list, count) = items(kind)
        // filtering is for seeing a kind in full, so a card still showing lists everything
        val filtered = only.isNotEmpty()
        val expanded = filtered || kind.name in open
        AnimatedVisibility(
            visible = !filtered || kind.name in only,
            enter = if (still) EnterTransition.None else fadeIn() + expandVertically(),
            exit = if (still) ExitTransition.None else fadeOut() + shrinkVertically(),
        ) {
        KindCard(kind, count, list, empty, expanded, canFold = !filtered, onToggle = { open = if (expanded) open - kind.name else open + kind.name }) { w, first ->
            val subject = w.subjectId?.let(state::subject)
            val openIt = { onOpen(SheetRequest(w.kind, workId = w.id)) }
            if (kind == Kind.Exam) {
                ExamRow(w, subject?.name, today, zone, canTick = w.canComplete(now), next = first, ticking, openIt)
            } else {
                DueRow(w, subject, now, today, zone, ticking, openIt)
            }
        }
        }
    }
}

@Composable
private fun KindCard(
    kind: Kind,
    count: Int,
    items: List<WorkItem>,
    empty: String,
    expanded: Boolean,
    canFold: Boolean,
    onToggle: () -> Unit,
    row: @Composable (WorkItem, Boolean) -> Unit,
) {
    val shown = if (expanded) items else items.take(2)
    val more = items.size - 2
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(kind.plural, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).semantics { heading() })
            RollingText("$count", style = MaterialTheme.typography.labelLarge, modifier = Modifier.semantics { contentDescription = "$count open" })
        }
        Surface(shape = RoundedCornerShape(21.dp), color = Color.White, contentColor = AkColor.Ink, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 12.dp)) {
                if (items.isEmpty()) {
                    Text(empty, style = MaterialTheme.typography.bodyMedium, color = AkColor.Muted, modifier = Modifier.padding(vertical = 14.dp))
                }
                var firstOpen = true
                shown.forEachIndexed { i, w ->
                    if (i > 0) HorizontalDivider(color = RowLine)
                    row(w, firstOpen && !w.done)
                    if (!w.done) firstOpen = false
                }
                if (more > 0 && canFold) {
                    Text(
                        if (expanded) "Show less" else "$more more",
                        style = MaterialTheme.typography.labelLarge,
                        color = AkColor.Primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .clickable(role = Role.Button, onClick = onToggle)
                            .semantics { stateDescription = if (expanded) "Expanded" else "Collapsed" }
                            .padding(top = 12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ExamRow(
    w: WorkItem,
    subject: String?,
    today: LocalDate,
    zone: ZoneId,
    canTick: Boolean,
    next: Boolean,
    actions: ScheduleActions,
    onOpen: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(onClick = onOpen).alpha(if (w.done) 0.6f else 1f),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (canTick || w.done) {
            Checkbox(
                checked = w.done,
                onCheckedChange = { actions.toggle(w.id, it) },
                modifier = Modifier.coachTarget(Target.Tick).pop(w.done).semantics { contentDescription = "Mark ${w.title} ${if (w.done) "not taken" else "taken"}" },
                colors = CheckboxDefaults.colors(checkedColor = AkColor.Primary),
            )
        } else {
            LockRing(Modifier.semantics { contentDescription = "Locked until it starts" })
        }
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            StrikeText(w.title, w.done, MaterialTheme.typography.titleSmall, AkColor.Ink)
            Text(listOfNotNull(whenText(w, zone, today), subject).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = AkColor.Quiet, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (!w.done) Countdown(daysUntil(w.dueDay(zone), today), next)
    }
}

@Composable
internal fun LockRing(modifier: Modifier = Modifier) {
    Box(
        modifier.size(48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(shape = CircleShape, color = Color.Transparent, border = BorderStroke(2.dp, AkColor.OnKindExam.copy(alpha = 0.55f)), modifier = Modifier.size(34.dp)) {
            Box(contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Lock, contentDescription = null, tint = Color(0xFF6B4E00), modifier = Modifier.size(18.dp)) }
        }
    }
}

/** Days to go; the next exam's pill is dark. */
@Composable
private fun Countdown(days: Int, next: Boolean) {
    Surface(shape = RoundedCornerShape(50), color = if (next) AkColor.OnKindExam else Color(0xFFFBF0CC), contentColor = if (next) Color(0xFFFCEBB6) else Color(0xFF5A4300)) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.Bottom) {
            if (days <= 0) {
                Text("Today", style = MaterialTheme.typography.titleSmall)
            } else {
                Text("$days", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.width(3.dp))
                Text(if (days == 1) "day" else "days", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun DueRow(w: WorkItem, subject: com.akadi.studenthub.data.Subject?, now: Instant, today: LocalDate, zone: ZoneId, actions: ScheduleActions, onOpen: () -> Unit) {
    val day = w.dueDay(zone)
    // An assignment is late the moment its due time passes (on its last day, if it runs over several);
    // a to-do's time is only a plan, so it is late from the day after its last.
    val overdue = !w.done && if (w.kind == Kind.Assignment && w.dueAt != null) w.lastDueAt(zone)!!.isBefore(now) else w.lastDay(zone) < today
    // beside the title the date would squeeze it with large text, so it goes under it
    val below = LocalDensity.current.fontScale >= 1.2f
    val due = @Composable {
        Text(
            if (overdue) "Overdue · ${whenText(w, zone, today)}" else whenText(w, zone, today),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = if (overdue || (!w.done && day <= today.plusDays(1))) AkColor.Primary else AkColor.Muted,
            modifier = Modifier.padding(end = 4.dp),
        )
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(onClick = onOpen),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = w.done,
            onCheckedChange = { actions.toggle(w.id, it) },
            modifier = Modifier.coachTarget(Target.Tick).pop(w.done).semantics { contentDescription = "Mark ${w.title} ${if (w.done) "not done" else "done"}" },
            colors = CheckboxDefaults.colors(checkedColor = AkColor.Primary),
        )
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            StrikeText(w.title, w.done, MaterialTheme.typography.titleSmall, if (w.done) AkColor.Faint else AkColor.Ink)
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                if (subject != null) ShapeBadge(subject.shape, 12.dp)
                Text(subject?.short ?: "No subject", style = MaterialTheme.typography.bodySmall, color = AkColor.Quiet, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (below) due()
        }
        if (!below) due()
    }
}
