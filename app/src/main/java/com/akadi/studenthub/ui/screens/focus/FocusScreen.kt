package com.akadi.studenthub.ui.screens.focus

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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusScreen(state: AkadiState, workMinutes: Int, actions: FocusActions, modifier: Modifier = Modifier) {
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

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Focus", style = MaterialTheme.typography.displayMedium, modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() })

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FocusMode.entries.forEach { m ->
                MorphChip(
                    m.label,
                    selected = m == shownMode,
                    onClick = { if (active == null) mode = m },
                    modifier = Modifier.weight(1f),
                )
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
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val shape = shownSubject?.shape ?: SubjectShape.Arch
            ShapeBadge(shape, 240.dp) {
                Text(clock, style = MaterialTheme.typography.displayLarge, color = shape.onFill)
            }
            Text(caption, style = MaterialTheme.typography.titleMedium, color = AkColor.Muted, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = {
                    when {
                        active == null -> actions.start(mode, subjectId)
                        else -> actions.setRunning(active.id, !active.running)
                    }
                },
                modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AkColor.Primary),
            ) {
                Text(
                    when {
                        active == null -> "Start"
                        active.running -> "Pause"
                        else -> "Resume"
                    },
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            if (active != null) {
                OutlinedButton(onClick = { actions.end(active.id) }, modifier = Modifier.weight(1f).heightIn(min = 56.dp)) {
                    Text("End", style = MaterialTheme.typography.labelLarge, color = AkColor.Ink)
                }
            }
        }

        if (subjects.isNotEmpty()) {
            Text("Studying", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val pickId = active?.subjectId ?: subjectId
                MorphChip("No subject", selected = pickId == null, onClick = { if (active == null) subjectId = null }, minHeight = 44.dp)
                subjects.forEach { s ->
                    MorphChip(s.name, selected = s.id == pickId, onClick = { if (active == null) subjectId = s.id }, minHeight = 44.dp)
                }
            }
        }

        TodayLog(todays.filter { !it.active }.reversed(), todaySeconds, state, now, zone)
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
        Surface(shape = RoundedCornerShape(20.dp), color = AkColor.SurfaceLow, modifier = Modifier.fillMaxWidth()) {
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
        "Logged when a session ends. The timer keeps time while you're away from the app.",
        style = MaterialTheme.typography.bodySmall,
        color = AkColor.Muted,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}
