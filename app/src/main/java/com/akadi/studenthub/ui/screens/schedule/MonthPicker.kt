package com.akadi.studenthub.ui.screens.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.akadi.studenthub.ui.theme.AkColor
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val MONTH_YEAR = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)

/** The weeks [month] touches, each as its Monday. */
internal fun monthWeeks(month: YearMonth): List<LocalDate> {
    val first = month.atDay(1).with(DayOfWeek.MONDAY)
    return generateSequence(first) { it.plusWeeks(1) }.takeWhile { it <= month.atEndOfMonth() }.toList()
}

/** A month to jump to any week from; the week on the board, starting [monday], is shaded. */
@Composable
internal fun MonthPicker(monday: LocalDate, today: LocalDate, onDay: (LocalDate) -> Unit) {
    // a week over two months opens on the one most of it is in, and the month follows a swipe to another week
    var month by remember(monday) { mutableStateOf(YearMonth.from(monday.plusDays(3))) }
    Surface(shape = RoundedCornerShape(26.dp), color = AkColor.SurfaceLow, contentColor = AkColor.Ink, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    month.format(MONTH_YEAR),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f).padding(start = 10.dp).semantics { heading() },
                )
                IconButton(onClick = { month = month.minusMonths(1) }) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Previous month") }
                IconButton(onClick = { month = month.plusMonths(1) }) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Next month") }
            }
            Row(Modifier.clearAndSetSemantics {}) {
                DayOfWeek.entries.forEach {
                    Text(
                        it.getDisplayName(TextStyle.NARROW, Locale.ENGLISH),
                        style = MaterialTheme.typography.labelMedium,
                        color = AkColor.Muted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f).padding(bottom = 4.dp),
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                monthWeeks(month).forEach { week ->
                    val shape = RoundedCornerShape(14.dp)
                    Row(Modifier.background(if (week == monday) AkColor.PrimaryContainer else Color.Transparent, shape)) {
                        (0L..6L).map(week::plusDays).forEach { d ->
                            val isToday = d == today
                            Box(
                                Modifier
                                    .weight(1f)
                                    .heightIn(min = 40.dp)
                                    .clip(shape)
                                    .background(if (isToday) AkColor.Inverse else Color.Transparent)
                                    .clickable(role = Role.Button, onClickLabel = "Show this week") { onDay(d) }
                                    .semantics { contentDescription = d.format(MONTH_DAY) + if (isToday) ", today" else "" },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "${d.dayOfMonth}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (week == monday || isToday) FontWeight.Bold else null,
                                    color = if (isToday) AkColor.OnInverse else if (YearMonth.from(d) == month) AkColor.Ink else AkColor.Faint,
                                    modifier = Modifier.clearAndSetSemantics {},
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
