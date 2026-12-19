package com.akadi.studenthub.ui.screens.schedule

import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.NextWeek
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.Weekend
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.akadi.studenthub.ui.components.Button
import com.akadi.studenthub.ui.components.TextButton
import com.akadi.studenthub.ui.theme.AkColor
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private val DAY_DATE = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH)

/** "Today, all day", "Mon, Dec 21, 9:00 AM" or "Dec 21 – Dec 23, all day". */
internal fun whenText(day: LocalDate, last: LocalDate, minutes: Int?, length: Int?, today: LocalDate): String {
    val date = when {
        last > day -> "${day.format(MONTH_DAY)} – ${last.format(MONTH_DAY)}"
        day == today -> "Today"
        day == today.plusDays(1) -> "Tomorrow"
        else -> day.format(DAY_DATE)
    }
    val time = if (minutes == null) "all day" else clock(minutes) + (length?.let { "–" + clock(minutes + it) } ?: "")
    return "$date, $time"
}

/** The row on the add sheet that says the date and opens [DateSheet]. */
@Composable
internal fun DateButton(value: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(16.dp), color = AkColor.SurfaceLow, contentColor = AkColor.Ink, modifier = Modifier.fillMaxWidth()) {
        PickRow(Icons.Outlined.CalendarMonth, "Date", value, strong = true)
    }
}

/** Picks a day, from shortcuts or the month, and a time; [extra] adds fields under the time. */
@Composable
internal fun DateSheet(
    day: LocalDate,
    minutes: Int?,
    today: LocalDate,
    dots: Map<LocalDate, List<Kind>>,
    onDay: (LocalDate) -> Unit,
    onTime: () -> Unit,
    onAllDay: () -> Unit,
    onDone: () -> Unit,
    extra: @Composable ColumnScope.() -> Unit = {},
) {
    var jump by remember { mutableIntStateOf(0) }
    val onShortcut: (LocalDate) -> Unit = { onDay(it); jump++ }
    Dialog(onDismissRequest = onDone, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = RoundedCornerShape(28.dp), color = AkColor.Bg, contentColor = AkColor.Ink, modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp).fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Done stays in reach while the rest scrolls.
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Date", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(start = 4.dp).semantics { heading() })
                    Surface(shape = RoundedCornerShape(20.dp), color = Color.White, contentColor = AkColor.Ink) {
                        Column {
                            Quick(Icons.Outlined.Today, "Today", today, day, onShortcut)
                            Quick(Icons.Outlined.Event, "Tomorrow", today.plusDays(1), day, onShortcut)
                            Quick(Icons.Outlined.NextWeek, "Next week", today.with(TemporalAdjusters.next(DayOfWeek.MONDAY)), day, onShortcut)
                            Quick(Icons.Outlined.Weekend, "Next weekend", today.with(TemporalAdjusters.next(DayOfWeek.SATURDAY)), day, onShortcut)
                        }
                    }
                    MonthPicker(today, dots, picked = day, jump = jump, onDay = onDay)
                    Surface(shape = RoundedCornerShape(16.dp), color = Color.White, contentColor = AkColor.Ink) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PickRow(Icons.Outlined.Schedule, "Time", minutes?.let(::clock) ?: "All day", strong = minutes != null, modifier = Modifier.weight(1f).clickable(role = Role.Button, onClick = onTime))
                            if (minutes != null) TextButton(onClick = onAllDay, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text("All day", style = MaterialTheme.typography.labelLarge, color = AkColor.Primary)
                            }
                        }
                    }
                    extra()
                }
                Button(
                    onClick = onDone,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AkColor.Primary),
                ) { Text("Done", style = MaterialTheme.typography.labelLarge) }
            }
        }
    }
}

@Composable
private fun Quick(icon: ImageVector, label: String, to: LocalDate, picked: LocalDate, onDay: (LocalDate) -> Unit) = PickRow(
    icon, label, to.format(DAY_DATE), strong = to == picked, arrow = false,
    modifier = Modifier.clickable(role = Role.Button) { onDay(to) }.semantics { selected = to == picked },
)

@Composable
private fun PickRow(icon: ImageVector, label: String, value: String, strong: Boolean, modifier: Modifier = Modifier, arrow: Boolean = true) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = AkColor.Primary, modifier = Modifier.size(22.dp))
        Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        Text(value, style = if (strong) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium, color = if (strong) AkColor.Primary else AkColor.Muted)
        if (arrow) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = AkColor.Muted)
    }
}
