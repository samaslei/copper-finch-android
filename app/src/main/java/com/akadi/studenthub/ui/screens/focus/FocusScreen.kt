package com.akadi.studenthub.ui.screens.focus

import com.akadi.studenthub.ui.screens.start.Target
import com.akadi.studenthub.ui.screens.start.coachTarget
import com.akadi.studenthub.ui.components.animationsOff

import androidx.compose.animation.core.RepeatMode

import androidx.compose.animation.core.infiniteRepeatable

import androidx.compose.animation.core.animateFloat

import androidx.compose.animation.core.rememberInfiniteTransition

import androidx.compose.ui.graphics.graphicsLayer

import androidx.compose.ui.graphics.Color

import androidx.compose.foundation.background

import com.akadi.studenthub.ui.screens.addsubject.Counter
import kotlin.math.abs
import com.akadi.studenthub.ui.shapes.toComposeShape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.Path
import com.akadi.studenthub.ui.components.Sfx
import com.akadi.studenthub.ui.components.LocalSfx
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.akadi.studenthub.ui.components.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import com.akadi.studenthub.ui.components.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.akadi.studenthub.data.AkadiState
import com.akadi.studenthub.data.FocusMode
import com.akadi.studenthub.data.FocusPhase
import com.akadi.studenthub.data.FocusSession
import com.akadi.studenthub.data.minutesLabel
import com.akadi.studenthub.ui.components.MorphChip
import com.akadi.studenthub.ui.shapes.ShapeBadge
import com.akadi.studenthub.ui.shapes.SubjectShape
import com.akadi.studenthub.ui.theme.AkColor
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlinx.coroutines.delay
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.akadi.studenthub.data.Subject
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import kotlin.math.PI
import kotlin.math.sin

/** "25:00", or "1:05:00" past an hour. */
internal fun clockText(seconds: Long): String {
    val h = seconds / 3600
    val m = seconds % 3600 / 60
    val s = seconds % 60
    return if (h > 0) String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s) else String.format(Locale.ROOT, "%02d:%02d", m, s)
}

data class FocusActions(
    val start: (FocusMode, String?) -> Unit = { _, _ -> },
    val setRunning: (String, Boolean) -> Unit = { _, _ -> },
    val end: (String) -> Unit = {},
    val setWorkMinutes: (Int) -> Unit = {},
    val setBreakMinutes: (Int) -> Unit = {},
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusScreen(state: AkadiState, workMinutes: Int, actions: FocusActions, modifier: Modifier = Modifier, breakMinutes: Int = 5) {
    val active = state.focusSessions.lastOrNull { it.active }
    var now by remember { mutableStateOf(Instant.now()) }
    // Redraw only; the time itself comes from stored timestamps.
    LaunchedEffect(Unit) {
        while (true) {
            now = Instant.now()
            delay(250)
        }
    }
    var mode by rememberSaveable { mutableStateOf(FocusMode.Pomodoro) }
    var subjectId by rememberSaveable { mutableStateOf<String?>(null) }
    val shownMode = active?.mode ?: mode
    val shownSubject = state.subject(active?.subjectId ?: subjectId.orEmpty())
    val subjects = state.currentOrNull?.subjects.orEmpty().filter { !it.dropped }

    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val todays = state.focusSessions.filter { it.startedAt.atZone(zone).toLocalDate() == today }
    val todaySeconds = todays.sumOf { it.focusedSeconds(now) }

    // The whole screen takes the colour of the subject being studied.
    val screen by animateColorAsState(shownSubject?.shape?.soft ?: AkColor.Bg, tween(350), label = "screen")
    Column(
        modifier.fillMaxSize().background(screen).coachTarget(Target.FocusSetup).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Focus", style = MaterialTheme.typography.displayMedium, modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() })

        // Mode and subject are set before a session starts, so a running one doesn't offer them.
        if (active == null) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FocusMode.entries.forEach { m ->
                    MorphChip(m.label, selected = m == mode, onClick = { mode = m }, modifier = Modifier.weight(1f), idleColor = Color.White, onIdleColor = AkColor.Ink)
                }
            }
        }

        val clock = when {
            active == null -> clockText(if (shownMode == FocusMode.Pomodoro) workMinutes * 60L else 0)
            else -> clockText(active.remaining(now) ?: active.elapsed(now))
        }
        val caption = when {
            active == null -> "Ready when you are"
            !active.running -> "Paused"
            active.mode == FocusMode.Stopwatch -> "Studying"
            active.phase(now) == FocusPhase.Break -> "Break · back to work after this"
            else -> "Focus · break after this"
        }
        val phase = active?.phase(now)
        val sfx = LocalSfx.current
        var lastPhase by remember { mutableStateOf(phase) }
        // the ring swells once with the break's chime
        val pulse = remember { Animatable(0f) }
        LaunchedEffect(phase) {
            val toBreak = lastPhase == FocusPhase.Work && phase == FocusPhase.Break
            lastPhase = phase
            if (toBreak) {
                sfx(Sfx.Chime)
                pulse.snapTo(0f); pulse.animateTo(1f, tween(600, easing = LinearEasing))
            }
        }
        // How far through the current Pomodoro phase; a stopwatch laps once an hour.
        val ringTarget = active?.remaining(now)?.let { left ->
            val length = if (phase == FocusPhase.Break) active.breakSeconds else active.workSeconds
            if (length == null || length == 0) 0f else 1f - left.toFloat() / length
        } ?: active?.hourLap(now) ?: 0f
        val eased by animateFloatAsState(ringTarget, tween(700, easing = FastOutSlowInEasing), label = "ring")
        // The stopwatch moves a tenth of a degree a second, so it needs no easing, and easing would sweep it backwards at each new hour.
        val ring = if (shownMode == FocusMode.Stopwatch) ringTarget else eased
        val ringColor by animateColorAsState(if (phase == FocusPhase.Break) AkColor.Tertiary else AkColor.Primary, label = "ringColor")
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // No subject: a plain round clock face in the Arch colors, so no subject's shape is borrowed.
            val shape = shownSubject?.shape ?: SubjectShape.Arch
            val outline = if (shownSubject == null) clockFace() else shape.toComposeShape()
            // Tilted like the B3 timer; it breathes slowly while a session runs.
            val breathing = active?.running == true && !animationsOff()
            val breath by rememberInfiniteTransition(label = "breath").animateFloat(
                0f, 1f, infiniteRepeatable(tween(2000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breathT",
            )
            val k = if (breathing) breath else 0f
            Box(
                Modifier.graphicsLayer {
                    rotationZ = -4f + 3f * k
                    val swell = if (pulse.value in 0.001f..0.999f) 0.1f * sin(pulse.value * PI.toFloat()) else 0f
                    scaleX = 1f + 0.04f * k + swell
                    scaleY = scaleX
                },
                contentAlignment = Alignment.Center,
            ) {
                // The ring follows the badge's own shape, a little larger, so no corner crosses it.
                Canvas(Modifier.size(276.dp)) {
                    val stroke = 8.dp.toPx()
                    val path = Path().apply {
                        addOutline(outline.createOutline(Size(size.width - stroke, size.height - stroke), layoutDirection, this@Canvas))
                        translate(Offset(stroke / 2, stroke / 2))
                    }
                    drawPath(path, Color.White.copy(alpha = 0.6f), style = Stroke(stroke))
                    if (ring > 0f) drawPath(ringPart(path, ring, size.width / 2), ringColor, style = Stroke(stroke, cap = StrokeCap.Round))
                }
                ShapeBadge(shape, 240.dp, outline = outline) {
                    Text(clock, style = MaterialTheme.typography.displayLarge, color = shape.onFill)
                }
            }
            Crossfade(caption, animationSpec = tween(300), label = "caption") {
                Text(it, style = MaterialTheme.typography.titleMedium, color = AkColor.Muted, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
            if (active != null) {
                Text(
                    listOfNotNull(active.mode.label, shownSubject?.name).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AkColor.Muted,
                )
            }
        }

        // Lengths are set before a Pomodoro starts; a running one keeps the lengths it started with.
        if (active == null && shownMode == FocusMode.Pomodoro) {
            Counter(
                "Focus length", "$workMinutes minutes", "Shorter focus", "Longer focus",
                canLess = workMinutes > 5, canMore = workMinutes < 90,
                onLess = { actions.setWorkMinutes(workMinutes - 5) }, onMore = { actions.setWorkMinutes(workMinutes + 5) },
                color = Color.White,
            )
            Counter(
                "Break length", "$breakMinutes minutes", "Shorter break", "Longer break",
                canLess = breakMinutes > 1, canMore = breakMinutes < 30,
                onLess = { actions.setBreakMinutes(breakMinutes - 1) }, onMore = { actions.setBreakMinutes(breakMinutes + 1) },
                color = Color.White,
            )
        }

        if (active == null && subjects.isNotEmpty()) {
            Text("Studying", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 4.dp))
            SubjectPicker(subjects, subjectId) { subjectId = it }
        }

        // Start comes after the choices it uses, so it is the last control before a session.
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = {
                    when {
                        active == null -> actions.start(mode, subjectId)
                        else -> actions.setRunning(active.id, !active.running)
                    }
                },
                modifier = Modifier.weight(1f).heightIn(min = 64.dp),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = AkColor.Primary),
            ) {
                Text(
                    when {
                        active == null -> "Start"
                        active.running -> "Pause"
                        else -> "Resume"
                    },
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            if (active != null) {
                OutlinedButton(
                    onClick = { actions.end(active.id) },
                    modifier = Modifier.weight(1f).heightIn(min = 64.dp),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White),
                ) {
                    Text("End", style = MaterialTheme.typography.labelLarge, color = AkColor.Ink)
                }
            }
        }

        TodayLog(todays.filter { !it.active }.reversed(), todaySeconds, state, now, zone)
    }
}

/** A circle drawn clockwise from the top, like the subject shapes, so the ring runs the same way. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun clockFace(): Shape = MaterialShapes.Circle.toShape()

/** The part of [outline] a fraction [part] long, clockwise from its top middle, as the timer fills. */
private fun ringPart(outline: Path, part: Float, middleX: Float): Path {
    val measure = PathMeasure().apply { setPath(outline, false) }
    val total = measure.length
    // Find where the outline crosses the top middle by sampling along it.
    val start = (0 until 120).map { it * total / 120 }.minBy { d ->
        val p = measure.getPosition(d)
        abs(p.x - middleX) + p.y
    }
    val end = start + total * part.coerceIn(0f, 1f)
    return Path().apply {
        measure.getSegment(start, minOf(end, total), this, true)
        if (end > total) measure.getSegment(0f, end - total, this, true)
    }
}

private val AT = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)

@Composable
private fun TodayLog(ended: List<FocusSession>, todaySeconds: Long, state: AkadiState, now: Instant, zone: ZoneId) {
    Text(
        "Today · ${minutesLabel(todaySeconds)}",
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp).semantics { heading() },
    )
    if (ended.isEmpty()) {
        Text("Sessions show here when they end.", style = MaterialTheme.typography.bodyMedium, color = AkColor.Muted, modifier = Modifier.padding(horizontal = 4.dp))
    }
    ended.forEach { f ->
        val subject = state.subject(f.subjectId.orEmpty())
        Surface(shape = RoundedCornerShape(20.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (subject != null) ShapeBadge(subject.shape, 28.dp)
                Column(Modifier.weight(1f)) {
                    Text(subject?.name ?: "No subject", style = MaterialTheme.typography.titleSmall)
                    Text("${f.mode.label} · ${f.startedAt.atZone(zone).format(AT)}", style = MaterialTheme.typography.bodySmall, color = AkColor.Muted)
                }
                Text(minutesLabel(f.focusedSeconds(now)), style = MaterialTheme.typography.titleSmall)
            }
        }
    }
    Text(
        "Logged when a session ends, if it had at least a minute of study. The timer keeps time while you're away from the app.",
        style = MaterialTheme.typography.bodySmall,
        color = AkColor.Muted,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

/**
 * One row naming the subject; it opens a list in place. Chips sized by long names left ragged rows,
 * so each subject gets a full-width line with its code in a fixed column.
 */
@Composable
private fun SubjectPicker(subjects: List<Subject>, selectedId: String?, onPick: (String?) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val picked = subjects.firstOrNull { it.id == selectedId }
    val turn by animateFloatAsState(if (open) 180f else 0f, tween(if (animationsOff()) 0 else 200), label = "chevron")
    Surface(shape = RoundedCornerShape(16.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clickable(onClickLabel = if (open) "Close the subject list" else "Choose a subject") { open = !open }
                    .semantics { stateDescription = if (open) "List open" else "List closed" }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                picked?.let { ShapeBadge(it.shape, 24.dp) }
                Column(Modifier.weight(1f)) {
                    if (picked != null && picked.code.isNotBlank()) {
                        Text(picked.code, style = MaterialTheme.typography.labelMedium, color = AkColor.Muted)
                    }
                    Text(
                        picked?.name ?: "No subject",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(Icons.Outlined.ExpandMore, contentDescription = null, tint = AkColor.Muted, modifier = Modifier.graphicsLayer { rotationZ = turn })
            }
            AnimatedVisibility(open) {
                Column(Modifier.selectableGroup().padding(bottom = 6.dp)) {
                    HorizontalDivider(color = AkColor.SurfaceLow)
                    PickerRow(null, "No subject", "", selectedId == null) { onPick(null); open = false }
                    subjects.forEach { s ->
                        PickerRow(s.shape, s.code, s.name, s.id == selectedId) { onPick(s.id); open = false }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerRow(shape: SubjectShape?, code: String, name: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(if (selected) AkColor.SurfaceLow else Color.Transparent)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (shape != null) ShapeBadge(shape, 22.dp)
        // codes line up in one column; a subject with no code shows its name there instead
        val first = code.ifBlank { name }
        Text(
            first,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = if (name.isNotBlank() && code.isNotBlank()) Modifier.width(76.dp) else Modifier.weight(1f),
        )
        if (name.isNotBlank() && code.isNotBlank()) {
            Text(name, style = MaterialTheme.typography.bodyMedium, color = AkColor.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        }
    }
}
