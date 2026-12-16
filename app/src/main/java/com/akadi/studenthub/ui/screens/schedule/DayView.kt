package com.akadi.studenthub.ui.screens.schedule

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.akadi.studenthub.data.AkadiState
import com.akadi.studenthub.data.ClassTime
import com.akadi.studenthub.data.WorkItem
import com.akadi.studenthub.ui.components.StrikeText
import com.akadi.studenthub.ui.components.pop
import com.akadi.studenthub.ui.shapes.ShapeBadge
import com.akadi.studenthub.ui.theme.AkColor
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** A dashed rounded outline, for free gaps and planned to-dos. */
internal fun Modifier.dashed(color: Color, radius: Dp = 20.dp, width: Dp = 1.5.dp) = drawWithContent {
    drawContent()
    val px = width.toPx()
    drawRoundRect(
        color,
        topLeft = androidx.compose.ui.geometry.Offset(px / 2, px / 2),
        size = androidx.compose.ui.geometry.Size(size.width - px, size.height - px),
        cornerRadius = CornerRadius(radius.toPx()),
        style = Stroke(px, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))),
    )
}

/** "1 h 30 min", "45 min". */
internal fun lengthText(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return listOfNotNull(if (h > 0) "$h h" else null, if (m > 0) "$m min" else null).joinToString(" ")
}

@Composable
internal fun DayView(
    state: AkadiState,
    classes: List<ClassTime>,
    day: LocalDate,
    now: Instant,
    zone: ZoneId,
    actions: ScheduleActions,
    onDay: (LocalDate) -> Unit,
    onOpen: (SheetRequest) -> Unit,
) {
    val today = now.atZone(zone).toLocalDate()
    val nowMinute = now.atZone(zone).toLocalTime().let { it.hour * 60 + it.minute }
    val stripMonday = day.with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
    DayStrip(stripMonday, day, today, has = { d -> dayEntries(classes, state.workItems, d, zone).isNotEmpty() }, onDay)

    val entries = dayEntries(classes, state.workItems, day, zone)
    val allDay = entries.filter { it.start == null }
    val timed = entries.filter { it.start != null }
    fun past(e: Entry) = day < today || (day == today && (e.end ?: e.start!!) <= nowMinute)
    val gaps = when {
        day < today -> emptyList()
        day == today -> freeGaps(timed, nowMinute)
        else -> freeGaps(timed)
    }
    val next = if (day == today) timed.filterIsInstance<Entry.Meeting>().firstOrNull { it.start > nowMinute } else null

    if (entries.isEmpty()) {
        Text(
            "Nothing on ${day.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())}. Tap + to add a class or something due.",
            style = MaterialTheme.typography.bodyLarge,
            color = AkColor.Muted,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
    }
    if (day < today && entries.isNotEmpty()) {
        Text("This day is over.", style = MaterialTheme.typography.bodyLarge, color = AkColor.Muted, modifier = Modifier.padding(horizontal = 2.dp))
    }
    allDay.forEach { e -> TimeRow("All day") { WorkCard((e as Entry.Work).w, state, zone, now, past = day < today, actions, onOpen) } }

    // A to-do with an end time frames the classes and assignments that start within it.
    val held = timed.associateWith { e -> timed.firstOrNull { it.frames(e) } }.filterValues { it != null }
    @Composable
    fun Card(e: Entry, framed: Boolean = false) = when (e) {
        is Entry.Meeting ->
            if (e == next) NextClassCard(e.c, state, nowMinute) { onOpen(SheetRequest(Kind.Class, classId = e.c.id)) }
            else ClassCard(e.c, state, past(e)) { onOpen(SheetRequest(Kind.Class, classId = e.c.id)) }
        is Entry.Work -> WorkCard(e.w, state, zone, now, past(e), actions, onOpen, framed)
    }

    // timed entries and gaps in time order, with the now line before the first thing still to come
    val rows: List<Pair<Int, Any>> = (timed.filter { it !in held }.map { it.start!! to (it as Any) } + gaps.map { it.first to (it as Any) }).sortedBy { it.first }
    var nowShown = day != today
    rows.forEach { (start, item) ->
        val isGap = item is IntRange
        if (!nowShown && (isGap || !past(item as Entry))) { NowLine(nowMinute); nowShown = true }
        val inside = held.filterValues { it == item }.keys.toList()
        when {
            item is IntRange -> TimeRow(clock(start)) { GapCard(item) { onOpen(SheetRequest(Kind.Todo, day = day, minute = item.first)) } }
            inside.isEmpty() -> TimeRow(clock(start)) { Card(item as Entry) }
            else -> Column(
                // the frame's lines run around the to-do and what it holds, right of the time column
                Modifier.alpha(if (past(item as Entry)) 0.6f else 1f).drawBehind {
                    val x = (TimeWidth + 8.dp).toPx()
                    val edge = 2.dp.toPx()
                    drawRoundRect(TodoFrame, topLeft = Offset(x + edge / 2, edge / 2), size = Size(size.width - x - edge, size.height - edge), cornerRadius = CornerRadius(22.dp.toPx()), style = Stroke(edge))
                }.padding(bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TimeRow(clock(start)) { Card(item, framed = true) }
                inside.forEach { e -> TimeRow(clock(e.start!!)) { Box(Modifier.padding(horizontal = 6.dp)) { Card(e) } } }
            }
        }
    }
    if (!nowShown) NowLine(nowMinute)
}

@Composable
private fun DayStrip(monday: LocalDate, day: LocalDate, today: LocalDate, has: (LocalDate) -> Boolean, onDay: (LocalDate) -> Unit) {
    Surface(shape = RoundedCornerShape(22.dp), color = AkColor.SurfaceLow, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(3.dp)) {
            (0L..6L).map { monday.plusDays(it) }.forEach { d ->
                val on = d == day
                Surface(
                    onClick = { onDay(d) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (on) AkColor.Inverse else Color.Transparent,
                    modifier = Modifier.weight(1f).semantics {
                        role = Role.Tab
                        selected = on
                        contentDescription = d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault()) + ", " + d.format(MONTH_DAY) + if (d == today) ", today" else ""
                    },
                ) {
                    Column(Modifier.heightIn(min = 52.dp).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (on) AkColor.InverseMuted else AkColor.Muted,
                        )
                        Text(
                            "${d.dayOfMonth}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = if (d == today) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = if (on) AkColor.OnInverse else if (d == today) AkColor.Primary else AkColor.Ink,
                        )
                        Box(Modifier.padding(top = 2.dp).size(4.dp).background(if (has(d)) (if (on) AkColor.PrimaryLight else AkColor.Primary) else Color.Transparent, CircleShape))
                    }
                }
            }
        }
    }
}

private val TimeWidth = 64.dp

@Composable
private fun TimeRow(time: String, content: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            time,
            style = MaterialTheme.typography.labelSmall,
            color = AkColor.Muted,
            modifier = Modifier.width(TimeWidth).padding(top = 14.dp),
            maxLines = 1,
            softWrap = false,
        )
        Box(Modifier.weight(1f)) { content() }
    }
}

@Composable
private fun NowLine(minute: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.semantics(mergeDescendants = true) {}) {
        Text(clock(minute), style = MaterialTheme.typography.labelSmall, color = AkColor.Primary, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, modifier = Modifier.width(64.dp).semantics { contentDescription = "Now, ${clock(minute)}" })
        Box(Modifier.size(10.dp).background(AkColor.Primary, CircleShape))
        Box(Modifier.weight(1f).height(2.dp).background(AkColor.Primary))
    }
}

@Composable
private fun ClassCard(c: ClassTime, state: AkadiState, past: Boolean, onOpen: () -> Unit) {
    val s = state.subject(c.subjectId) ?: return
    Surface(onClick = onOpen, shape = RoundedCornerShape(20.dp), color = AkColor.SurfaceLow, modifier = Modifier.fillMaxWidth().alpha(if (past) 0.55f else 1f)) {
        Row(Modifier.heightIn(min = 52.dp).padding(horizontal = 12.dp, vertical = 9.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            ShapeBadge(s.shape, 22.dp)
            Column(Modifier.weight(1f)) {
                Text(s.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(classLine(c), style = MaterialTheme.typography.bodySmall, color = AkColor.Quiet)
            }
        }
    }
}

internal fun classLine(c: ClassTime) = "${clock(c.startMinute)}–${clock(c.endMinute)}" + if (c.room.isNotBlank()) " · ${c.room}" else ""

@Composable
private fun NextClassCard(c: ClassTime, state: AkadiState, nowMinute: Int, onOpen: () -> Unit) {
    val s = state.subject(c.subjectId) ?: return
    val inMinutes = c.startMinute - nowMinute
    Surface(onClick = onOpen, shape = RoundedCornerShape(26.dp), color = s.shape.soft, contentColor = s.shape.onSoft, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 10.dp, end = 14.dp, top = 10.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            ShapeBadge(s.shape, 64.dp) {
                Text("${(c.startMinute / 60 + 11) % 12 + 1}:${"%02d".format(c.startMinute % 60)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = s.shape.onFill)
            }
            Column(Modifier.weight(1f)) {
                Text("Next class · in ${if (inMinutes >= 60) lengthText(inMinutes) else "$inMinutes min"}", style = MaterialTheme.typography.labelMedium)
                Text(s.name, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(classLine(c), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun WorkCard(w: WorkItem, state: AkadiState, zone: ZoneId, now: Instant, past: Boolean, actions: ScheduleActions, onOpen: (SheetRequest) -> Unit, framed: Boolean = false) {
    val subject = w.subjectId?.let(state::subject)
    val time = w.startMinute(zone)?.let { s -> clock(s) + (w.lengthMinutes?.let { "–" + clock(s + it) } ?: "") }
    val open = { onOpen(SheetRequest(w.kind, workId = w.id)) }
    when (w.kind) {
        Kind.Exam -> Surface(onClick = open, shape = RoundedCornerShape(20.dp), color = AkColor.KindExam, contentColor = AkColor.OnKindExam, modifier = Modifier.fillMaxWidth().alpha(if (past && !w.done) 0.7f else 1f)) {
            Row(Modifier.heightIn(min = 52.dp).padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (w.canComplete(now) || w.done) {
                    Checkbox(w.done, { actions.toggle(w.id, it) }, Modifier.pop(w.done).semantics { contentDescription = "Mark ${w.title} ${if (w.done) "not taken" else "taken"}" }, colors = CheckboxDefaults.colors(checkedColor = AkColor.Inverse, uncheckedColor = AkColor.OnKindExam))
                } else {
                    LockRing(Modifier.semantics { contentDescription = "Locked until it starts" })
                }
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    StrikeText(w.title, w.done, MaterialTheme.typography.titleSmall, AkColor.OnKindExam)
                    Text(listOfNotNull(w.type.label, time, subject?.short).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = Color(0xFF5A4300))
                }
            }
        }
        else -> {
            val todo = w.kind == Kind.Todo
            // To-dos and assignments are white cards edged in their kind's colour, as on the Week board;
            // a to-do framing others is just the top of its frame.
            Surface(
                onClick = open,
                shape = RoundedCornerShape(20.dp),
                color = if (framed) Color.Transparent else Color.White,
                contentColor = w.kind.onColor,
                border = if (framed) null else BorderStroke(2.dp, w.kind.color),
                modifier = Modifier.fillMaxWidth().alpha(if (!framed && (past || w.done)) 0.6f else if (framed && w.done) 0.6f else 1f),
            ) {
                Row(Modifier.heightIn(min = 52.dp).padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(w.done, { actions.toggle(w.id, it) }, Modifier.pop(w.done).semantics { contentDescription = "Mark ${w.title} ${if (w.done) "not done" else "done"}" }, colors = CheckboxDefaults.colors(checkedColor = AkColor.Inverse, uncheckedColor = w.kind.onColor))
                    Column(Modifier.weight(1f)) {
                        StrikeText(w.title, w.done, MaterialTheme.typography.titleSmall, w.kind.onColor)
                        Text(
                            listOfNotNull(
                                subject?.short,
                                when {
                                    // over several days: say which ("Today–Thu 2:30 PM"), not "due today"
                                    w.lastDay(zone) != w.dueDay(zone) -> whenText(w, zone, now.atZone(zone).toLocalDate())
                                    todo -> time?.let { "planned $it" } ?: "To-do"
                                    else -> "due ${time ?: "today"}"
                                },
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = w.kind.onColor.copy(alpha = 0.75f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GapCard(gap: IntRange, onClick: () -> Unit) {
    val minutes = gap.last + 1 - gap.first
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
        contentColor = AkColor.Muted,
        modifier = Modifier.fillMaxWidth().dashed(AkColor.Outline).semantics { contentDescription = "Free ${lengthText(minutes)} from ${clock(gap.first)}. Add a to-do here." },
    ) {
        Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
            Text(if (gap.last + 1 >= DAY_END) "Free for the rest of the day" else "Free ${lengthText(minutes)}", style = MaterialTheme.typography.bodyMedium)
        }
    }
}
