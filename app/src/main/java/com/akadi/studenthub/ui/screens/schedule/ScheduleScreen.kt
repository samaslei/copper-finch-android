package com.akadi.studenthub.ui.screens.schedule

import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.layout.BoxWithConstraints
import com.akadi.studenthub.ui.components.rememberNow
import androidx.compose.runtime.saveable.Saver
import com.akadi.studenthub.ui.components.OneLineText
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import com.akadi.studenthub.ui.components.TextButton
import java.time.temporal.ChronoUnit
import com.akadi.studenthub.ui.screens.start.Target
import com.akadi.studenthub.ui.screens.start.coachTarget
import androidx.compose.ui.draw.rotate
import androidx.compose.animation.core.animateFloatAsState
import com.akadi.studenthub.ui.components.slideInFrom
import com.akadi.studenthub.ui.components.animationsOff
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.akadi.studenthub.data.AkadiState
import com.akadi.studenthub.data.ClassInput
import com.akadi.studenthub.data.Subject
import com.akadi.studenthub.data.WorkInput
import com.akadi.studenthub.ui.theme.AkColor
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.TemporalAdjusters
import com.akadi.studenthub.ui.components.LocalSfx
import com.akadi.studenthub.ui.components.Sfx

data class ScheduleActions(
    val toggle: (String, Boolean) -> Unit = { _, _ -> },
    val saveWork: (String?, WorkInput, () -> Unit) -> Unit = { _, _, _ -> },
    val deleteWork: (String) -> Unit = {},
    val saveClass: (String?, ClassInput, () -> Unit) -> Unit = { _, _, _ -> },
    val deleteClass: (String) -> Unit = {},
)

internal enum class View(val label: String) { Upcoming("Upcoming"), Day("Day"), Week("Week") }

internal val TIME: DateTimeFormatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
internal val MONTH_DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d", java.util.Locale.ENGLISH)

/** "7:30 AM" for minutes after midnight. */
internal fun clock(minute: Int): String = java.time.LocalTime.of(minute / 60 % 24, minute % 60).format(TIME)

/** The short name used where space is tight: the course code, else the name. */
internal val Subject.short get() = code.ifBlank { name }

/** What the add sheet opens on, or which record it edits. */
internal data class SheetRequest(
    val kind: Kind,
    val workId: String? = null,
    val classId: String? = null,
    val day: LocalDate? = null,
    val minute: Int? = null,
) {
    companion object {
        /** Keeps the sheet open on the same record through a rotation, with what was typed. */
        val Saver = Saver<SheetRequest?, Any>(
            save = { r -> r?.let { arrayListOf(it.kind.name, it.workId, it.classId, it.day?.toEpochDay(), it.minute) } },
            restore = {
                val v = it as List<*>
                SheetRequest(Kind.valueOf(v[0] as String), v[1] as String?, v[2] as String?, (v[3] as Long?)?.let(LocalDate::ofEpochDay), v[4] as Int?)
            },
        )
    }
}

/**
 * Schedule: Upcoming groups what's ahead into exams, assignments and to-dos; Day shows one
 * day with classes and free gaps; Week shows any week as morning, afternoon and evening.
 * Pass [fixedNow] to freeze the clock (screenshots, tests).
 */
@Composable
fun ScheduleScreen(
    state: AkadiState,
    actions: ScheduleActions,
    modifier: Modifier = Modifier,
    zone: ZoneId = ZoneId.systemDefault(),
    fixedNow: Instant? = null,
) {
    val now = fixedNow ?: rememberNow()
    val today = now.atZone(zone).toLocalDate()

    var view by rememberSaveable { mutableStateOf(View.Upcoming) }
    var dayEpoch by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    var sheet by rememberSaveable(stateSaver = SheetRequest.Saver) { mutableStateOf(null) }
    val day = LocalDate.ofEpochDay(dayEpoch)
    val thisMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    var weekOffset by rememberSaveable { mutableIntStateOf(0) }
    val monday = thisMonday.plusWeeks(weekOffset.toLong())
    // Past midnight, Day moves on if it was on today, and Week stays on the week it shows.
    var lastToday by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    LaunchedEffect(today) {
        val before = LocalDate.ofEpochDay(lastToday)
        if (dayEpoch == lastToday) dayEpoch = today.toEpochDay()
        if (weekOffset != 0) weekOffset -= ChronoUnit.WEEKS.between(before.with(DayOfWeek.MONDAY), thisMonday).toInt()
        lastToday = today.toEpochDay()
    }
    val month = remember { MutableTransitionState(false) }
    val classes = state.weekClasses
    val dots = remember(state.workItems, zone) { workDots(state.workItems, zone) }

    // The Schedule area ends where the nav bar starts; the Week board fits itself above that, 8dp clear.
    val density = LocalDensity.current
    var viewBottom by remember { mutableFloatStateOf(Float.NaN) }
    val scroll = rememberScrollState()
    // Upcoming's Show only is its own; Week keeps a separate one
    var upcomingOnly by rememberSaveable { mutableStateOf(listOf<String>()) }
    var filtersPx by remember { mutableIntStateOf(0) }
    Box(modifier.fillMaxSize().onGloballyPositioned { viewBottom = it.positionInRoot().y + it.size.height - with(density) { 8.dp.toPx() } }) {
        Column(
            // Week already stops 8dp above the nav bar, so it adds no room below: it scrolls only if something is off screen.
            Modifier.fillMaxSize().verticalScroll(scroll).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = when (view) {
                View.Week -> 0.dp
                // the pinned Show only buttons sit over the end of the list
                View.Upcoming -> with(density) { filtersPx.toDp() } + 12.dp
                View.Day -> 100.dp
            }),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Header(view, adding = sheet != null, onView = { view = it }, onAdd = { sheet = SheetRequest(Kind.Todo, day = when {
                view == View.Day -> day
                // adding while looking at a later week means that week
                view == View.Week && weekOffset > 0 -> monday
                else -> null
            }) })
            val title = when (view) {
                View.Upcoming -> "Upcoming"
                View.Day -> "${day.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH)}, ${day.format(MONTH_DAY)}"
                View.Week -> weekTitle(monday)
            }
            Column(Modifier.slideInFrom(view.ordinal), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // one line always, so paging through weeks never moves the board
                    OneLineText(title, style = MaterialTheme.typography.displaySmall, modifier = Modifier.weight(1f).padding(horizontal = 2.dp).semantics { heading() })
                    if (view == View.Week) {
                        if (weekOffset != 0) TextButton(onClick = { weekOffset = 0 }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("Today", style = MaterialTheme.typography.labelLarge, color = AkColor.Primary)
                        }
                        val turn by animateFloatAsState(if (month.targetState) 180f else 0f, if (animationsOff()) snap() else spring(), label = "monthTurn")
                        IconButton(
                            onClick = { month.targetState = !month.targetState },
                            colors = IconButtonDefaults.iconButtonColors(containerColor = AkColor.Surface, contentColor = AkColor.Ink),
                        ) { Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = if (month.targetState) "Hide the month" else "Pick a week from the month", modifier = Modifier.rotate(turn)) }
                    }
                }
                if (view == View.Week) AnimatedVisibility(
                    month,
                    enter = if (animationsOff()) EnterTransition.None else fadeIn() + expandVertically(),
                    exit = if (animationsOff()) ExitTransition.None else fadeOut() + shrinkVertically(),
                ) {
                    MonthPicker(today, dots, monday = monday) { d ->
                        weekOffset = ChronoUnit.WEEKS.between(thisMonday, d.with(DayOfWeek.MONDAY)).toInt()
                        month.targetState = false
                    }
                }
                when (view) {
                    View.Upcoming -> Upcoming(state, now, zone, upcomingOnly, actions, onOpen = { sheet = it })
                    View.Day -> DayView(state, classes, day, now, zone, actions, onDay = { dayEpoch = it.toEpochDay() }, onOpen = { sheet = it })
                    View.Week -> WeekBoard(state, classes, monday, now, zone, viewBottom, scroll, pushedDown = month.currentState || month.targetState, onWeek = { weekOffset += it }, onDay = { dayEpoch = it.toEpochDay(); view = View.Day }, onOpen = { sheet = it }, onMore = { view = View.Upcoming })
                }
            }
        }
        if (view == View.Upcoming) {
            // Pinned above the nav bar like Week's, so the buttons never move as cards fold away;
            // the list fades out under them.
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .onSizeChanged { filtersPx = it.height }
                    .background(Brush.verticalGradient(0f to AkColor.Bg.copy(alpha = 0f), 0.18f to AkColor.Bg))
                    .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp),
            ) { Filters(upcomingOnly, onChange = { upcomingOnly = it }, kinds = listOf(Kind.Exam, Kind.Todo, Kind.Assignment)) }
        }
    }

    sheet?.let { req ->
        AddSheet(
            request = req,
            state = state,
            classes = classes,
            today = today,
            zone = zone,
            now = now,
            actions = actions,
            onSaved = { d -> sheet = null; if (d != null) dayEpoch = d.toEpochDay() },
            onDismiss = { sheet = null },
        )
    }
}

private fun weekTitle(monday: LocalDate): String {
    val sunday = monday.plusDays(6)
    return if (sunday.month == monday.month) "${monday.format(MONTH_DAY)}–${sunday.dayOfMonth}" else "${monday.format(MONTH_DAY)} – ${sunday.format(MONTH_DAY)}"
}

@Composable
private fun Header(view: View, adding: Boolean, onView: (View) -> Unit, onAdd: () -> Unit) {
    val sfx = LocalSfx.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Surface(shape = RoundedCornerShape(50), color = AkColor.Surface, modifier = Modifier.weight(1f, fill = false).coachTarget(Target.Views)) {
            // the dark pill glides to the picked tab, overshooting a little
            val spots = remember { mutableStateMapOf<View, Pair<Int, Int>>() }
            val still = animationsOff()
            val glide = if (still) snap<Dp>() else spring<Dp>(dampingRatio = 0.62f, stiffness = 500f)
            val density = LocalDensity.current
            val (x, w) = spots[view] ?: (0 to 0)
            val pillX by animateDpAsState(with(density) { x.toDp() }, glide, label = "pillX")
            val pillW by animateDpAsState(with(density) { w.toDp() }, glide, label = "pillW")
            BoxWithConstraints(Modifier.padding(4.dp)) {
                // Large text on a narrow phone: all three names shrink together, or Week would be pushed out.
                val measurer = rememberTextMeasurer()
                val label = MaterialTheme.typography.labelLarge
                val words = View.entries.sumOf { measurer.measure(it.label, label).size.width }
                val room = constraints.maxWidth - with(density) { (28.dp * View.entries.size).roundToPx() }
                val fit = if (words > room) label.copy(fontSize = label.fontSize * (0.96f * room / words), letterSpacing = 0.sp) else label
                if (w > 0) Box(Modifier.offset(x = pillX).width(pillW).height(44.dp).background(AkColor.Inverse, RoundedCornerShape(50)))
            Row {
                View.entries.forEach { v ->
                    val on = v == view
                    val ink by animateColorAsState(if (on) AkColor.OnInverse else AkColor.Muted, label = "tabInk")
                    Surface(
                        onClick = { if (!on) sfx(Sfx.Tap); onView(v) },
                        shape = RoundedCornerShape(50),
                        color = Color.Transparent,
                        contentColor = ink,
                        modifier = Modifier.heightIn(min = 44.dp).onPlaced { spots[v] = it.positionInParent().x.toInt() to it.size.width }.semantics { role = Role.Tab; selected = on },
                    ) {
                        Box(Modifier.heightIn(min = 44.dp).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                            Text(v.label, style = fit, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
            }
        }
        Box(Modifier.width(12.dp))
        Surface(
            onClick = onAdd,
            shape = RoundedCornerShape(18.dp),
            color = AkColor.Primary,
            contentColor = AkColor.OnPrimary,
            modifier = Modifier.size(56.dp).coachTarget(Target.AddToSchedule).shadow(10.dp, RoundedCornerShape(18.dp), ambientColor = AkColor.Primary, spotColor = AkColor.Primary),
        ) {
            // the + turns a little past a quarter into a × while the add sheet is open
            val turn by animateFloatAsState(if (adding) 135f else 0f, if (animationsOff()) snap() else spring(dampingRatio = 0.55f, stiffness = 400f), label = "addTurn")
            Box(contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Add, contentDescription = "Add a class, assignment, exam or to-do", modifier = Modifier.rotate(turn)) }
        }
    }
}
