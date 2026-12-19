package com.akadi.studenthub.ui.screens.home

import com.akadi.studenthub.ui.components.OneLineText
import androidx.compose.ui.text.font.FontWeight
import com.akadi.studenthub.ui.shapes.withText
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.akadi.studenthub.data.FocusStreak
import com.akadi.studenthub.data.Subject
import com.akadi.studenthub.data.WorkItem
import com.akadi.studenthub.ui.components.RollingText
import com.akadi.studenthub.ui.components.Tile
import com.akadi.studenthub.ui.components.gradeText
import com.akadi.studenthub.ui.screens.subjects.subjectBadge
import com.akadi.studenthub.ui.screens.schedule.dueLabel
import com.akadi.studenthub.ui.shapes.toComposeShape
import com.akadi.studenthub.ui.theme.AkColor
import java.time.LocalDate
import java.time.ZoneId
import com.akadi.studenthub.ui.components.squeeze

/**
 * One subject in focus, with every subject's shape joined to the bottom to switch between them.
 * Tapping the upper part opens the subject in focus.
 */
@Composable
internal fun HeroCard(
    subjects: List<Subject>,
    selected: Subject?,
    emptyHint: String,
    onSelect: (String) -> Unit,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier = modifier, shape = RoundedCornerShape(28.dp), color = AkColor.Primary, contentColor = AkColor.OnPrimary) {
        if (selected == null) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("No subjects yet", style = MaterialTheme.typography.headlineSmall)
                Text(emptyHint, style = MaterialTheme.typography.bodyMedium)
            }
            return@Surface
        }
        val facts = heroFacts(selected)
        // Small text stays close to white: the lighter container tone is under 4.5:1 on copper.
        val soft = AkColor.OnPrimary.copy(alpha = 0.92f)
        Column {
            Column(
                Modifier.fillMaxWidth()
                    .squeeze(0.98f)
                    .clickable(onClickLabel = "Open ${selected.name}") { onOpen(selected.id) }
                    .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column {
                    Text(selected.name, style = MaterialTheme.typography.titleLarge)
                    Text(facts.caption, style = MaterialTheme.typography.bodySmall, color = soft)
                }
                Text(
                    buildAnnotatedString {
                        append(facts.before)
                        withStyle(SpanStyle(color = AkColor.PrimaryLight)) { append(facts.accent) }
                        append(facts.after)
                    },
                    style = MaterialTheme.typography.headlineSmall,
                )
                facts.scale?.let { GradeScale(it, soft) }
            }
            // With one subject there is nothing to switch to.
            if (subjects.size > 1) SubjectStrip(subjects, selected.id, onSelect)
        }
    }
}

@Composable
private fun GradeScale(scale: HeroScale, labelColor: Color) {
    val ring = AkColor.Primary
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(16.dp)) {
            val track = 8.dp.toPx()
            drawRoundRect(
                AkColor.OnPrimary.copy(alpha = 0.22f),
                topLeft = Offset(0f, (size.height - track) / 2),
                size = Size(size.width, track),
                cornerRadius = CornerRadius(track / 2),
            )
            listOf(scale.midterm to AkColor.OnPrimary, scale.goal to AkColor.PrimaryLight).forEach { (grade, fill) ->
                // Right to left layouts mirror the scale so "better" still follows the reading direction.
                val p = scale.position(grade)
                val x = size.width * if (layoutDirection == LayoutDirection.Rtl) 1 - p else p
                val center = Offset(x, size.height / 2)
                drawCircle(fill, 8.dp.toPx(), center)
                drawCircle(ring, 8.dp.toPx(), center, style = Stroke(3.dp.toPx()))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Midterm ${scale.midterm.gradeText()}", style = MaterialTheme.typography.labelSmall, color = labelColor)
            Text("Goal ${scale.goal.gradeText()}", style = MaterialTheme.typography.labelSmall, color = labelColor)
        }
    }
}

/** The darker band under the hero: one shape per subject, the one in focus ringed. */
@Composable
private fun SubjectStrip(subjects: List<Subject>, selectedId: String, onSelect: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .background(lerp(AkColor.Primary, Color.Black, 0.2f))
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        subjects.forEach { s ->
            val on = s.id == selectedId
            val badge = subjectBadge(s)
            val outline = s.shape.toComposeShape()
            // The ring and the press ripple follow the subject's own shape.
            Box(
                Modifier.size(52.dp.withText())
                    .clip(outline)
                    .border(2.dp, if (on) AkColor.OnPrimary else Color.Transparent, outline)
                    .selectable(selected = on, role = Role.Tab) { onSelect(s.id) }
                    .semantics { contentDescription = "${s.name}, $badge" },
                contentAlignment = Alignment.Center,
            ) {
                // The subject's light tint: several full fills (copper, teal, brown) vanish on this band.
                Box(Modifier.size(42.dp.withText()).clip(outline).background(s.shape.soft), contentAlignment = Alignment.Center) {
                    Text(initials(s.name), style = MaterialTheme.typography.labelLarge, color = s.shape.onSoft)
                }
            }
        }
    }
}

/** A half-width tile that is a button; [behind] draws under the text. */
@Composable
private fun StatTile(
    color: Color,
    contentColor: Color,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    behind: @Composable BoxScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 136.dp).semantics { contentDescription = description },
        shape = RoundedCornerShape(24.dp),
        color = color,
        contentColor = contentColor,
    ) {
        Box {
            behind()
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp), content = content)
        }
    }
}

/** The GWA estimate. Tapping it switches between this semester and all semesters. */
@Composable
internal fun GwaTile(showAll: Boolean, gwa: String?, note: String, hint: String, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val label = if (showAll) "All Semesters GWA" else "Semester GWA"
    val swap = if (showAll) "Shows this semester" else "Shows all semesters"
    StatTile(
        color = AkColor.PrimaryContainer,
        contentColor = AkColor.OnPrimaryContainer,
        description = "$label: ${if (gwa != null) "$gwa. $note." else "no estimate yet. $hint"} $swap.",
        onClick = onToggle,
        modifier = modifier,
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
            OneLineText(label, MaterialTheme.typography.titleLarge, Modifier.weight(1f))
            Icon(Icons.Outlined.SwapHoriz, contentDescription = null, modifier = Modifier.size(20.dp))
        }
        if (gwa != null) {
            RollingText(gwa, style = MaterialTheme.typography.displayMedium)
            Text(note, style = MaterialTheme.typography.bodySmall)
        } else {
            Text("No estimate yet", style = MaterialTheme.typography.titleMedium)
            Text(hint, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Days in a row with study time, over a flame; opens Focus. */
@Composable
internal fun StreakTile(streak: FocusStreak, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val unit = if (streak.days == 1) "day" else "days"
    val minutes = streak.todaySeconds / 60
    val today = if (minutes > 0) "$minutes min focused today" else "No focus yet today"
    StatTile(
        color = AkColor.TertiaryContainer,
        contentColor = AkColor.OnTertiaryContainer,
        description = "Streak: ${streak.days} $unit. $today. Opens Focus.",
        onClick = onClick,
        modifier = modifier,
        behind = {
            Icon(
                Icons.Filled.LocalFireDepartment,
                contentDescription = null,
                tint = AkColor.Tertiary.copy(alpha = 0.3f),
                modifier = Modifier.align(Alignment.TopEnd).offset(x = 18.dp, y = 6.dp).size(100.dp),
            )
        },
    ) {
        Text("Streak", style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            RollingText("${streak.days}", style = MaterialTheme.typography.displayMedium, modifier = Modifier.alignByBaseline())
            Text(unit, style = MaterialTheme.typography.titleMedium, modifier = Modifier.alignByBaseline())
        }
        Text(today, style = MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            val missed = AkColor.OnTertiaryContainer.copy(alpha = 0.16f)
            streak.week.forEach { studied ->
                Box(Modifier.weight(1f).height(8.dp).background(if (studied) AkColor.Tertiary else missed, RoundedCornerShape(4.dp)))
            }
        }
    }
}

/** What's late, on today, and next of each kind, on one connected timeline; opens Schedule. */
@Composable
internal fun UpcomingCard(
    rows: List<UpcomingRow>,
    zone: ZoneId,
    today: LocalDate,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Tile(modifier, onClick = onClick) {
        Text("Upcoming", style = MaterialTheme.typography.titleLarge)
        if (rows.all { it.item == null }) {
            Text("Nothing coming up", style = MaterialTheme.typography.titleSmall)
            Text("Add a task", style = MaterialTheme.typography.labelLarge, color = AkColor.Primary)
        } else {
            Column {
                rows.forEachIndexed { i, row ->
                    TimelineRow(row, zone, today, first = i == 0, last = i == rows.lastIndex)
                }
            }
        }
    }
}

@Composable
private fun TimelineRow(row: UpcomingRow, zone: ZoneId, today: LocalDate, first: Boolean, last: Boolean) {
    val (kind, item, more) = row
    val dot = when (kind) {
        UpcomingKind.Overdue -> AkColor.Error
        UpcomingKind.Today -> AkColor.Inverse
        UpcomingKind.Exam -> AkColor.WorkExam
        UpcomingKind.Due -> AkColor.WorkDue
        UpcomingKind.Task -> AkColor.WorkTask
    }
    val line = AkColor.Outline
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
        // Each row draws its own stretch of the line, so the rows must touch.
        Canvas(Modifier.width(20.dp).fillMaxHeight()) {
            val c = Offset(size.width / 2, size.height / 2)
            val stroke = 3.dp.toPx()
            if (!first) drawLine(line, Offset(c.x, 0f), c, stroke)
            if (!last) drawLine(line, c, Offset(c.x, size.height), stroke)
            drawCircle(AkColor.SurfaceLow, 10.dp.toPx(), c)
            if (item != null) drawCircle(dot, 7.dp.toPx(), c) else drawCircle(line, 6.dp.toPx(), c, style = Stroke(2.dp.toPx()))
        }
        Column(Modifier.weight(1f).padding(start = 10.dp, top = 8.dp, bottom = 8.dp)) {
            Text(kind.label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = if (kind == UpcomingKind.Overdue) AkColor.Error else AkColor.Ink)
            if (item != null) {
                Text(item.title, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            } else {
                Text("None yet", style = MaterialTheme.typography.bodySmall, color = AkColor.Muted)
            }
        }
        if (item != null) {
            val whenDue = dueLabel(item, zone, today)
            Column(Modifier.padding(start = 8.dp), horizontalAlignment = Alignment.End) {
                // the Today row already says the day, so its time takes the bold line
                val (day, time) = whenDue.split(" · ", limit = 2)
                val onToday = kind == UpcomingKind.Today
                Text(if (onToday) time.replaceFirstChar { it.uppercase() } else day, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.End)
                val under = if (more > 0) "and $more more" else time.takeIf { !onToday }
                if (under != null) Text(under, style = MaterialTheme.typography.labelSmall, color = AkColor.Muted)
            }
        }
    }
}
