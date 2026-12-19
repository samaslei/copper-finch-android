package com.akadi.studenthub.ui.screens.schedule

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import com.akadi.studenthub.ui.components.slideInFrom
import kotlin.math.abs
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.runtime.CompositionLocalProvider
import com.akadi.studenthub.ui.theme.DisplayFont
import androidx.compose.foundation.border
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akadi.studenthub.data.AkadiState
import com.akadi.studenthub.data.ClassTime
import com.akadi.studenthub.ui.components.animationsOff
import com.akadi.studenthub.ui.theme.AkColor
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import com.akadi.studenthub.ui.components.LocalSfx
import com.akadi.studenthub.ui.components.Sfx

private val TileColor = Color(0xFFFFFDFB)
private val TileEdge = Color(0xB3EBD9D1)
private val Lane = Color(0x0B53433D)
private val LabelWidth = 34.dp
private val Gap = 4.dp

/**
 * Turns its content a quarter to read bottom to top, swapping width and height, and reports
 * the swapped size when a row asks for its natural height too.
 */
private object Sideways : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val p = measurables.first().measure(Constraints(maxWidth = if (constraints.hasBoundedHeight) constraints.maxHeight else Constraints.Infinity))
        return layout(p.height, p.width) { p.placeWithLayer((p.height - p.width) / 2, (p.width - p.height) / 2) { rotationZ = -90f } }
    }

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) = measurables.first().maxIntrinsicWidth(Constraints.Infinity)
    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) = measurables.first().maxIntrinsicWidth(Constraints.Infinity)
    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) = measurables.first().maxIntrinsicHeight(Constraints.Infinity)
    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) = measurables.first().maxIntrinsicHeight(Constraints.Infinity)
}

@Composable
internal fun WeekBoard(
    state: AkadiState,
    classes: List<ClassTime>,
    monday: LocalDate,
    now: Instant,
    zone: ZoneId,
    viewBottom: Float,
    scroll: ScrollState,
    /** The month is open above the board, so it keeps its size and is pushed down instead of refitting. */
    pushedDown: Boolean,
    onWeek: (Int) -> Unit,
    onDay: (LocalDate) -> Unit,
    onOpen: (SheetRequest) -> Unit,
    onMore: () -> Unit,
) {
    val today = now.atZone(zone).toLocalDate()
    val nowMinute = now.atZone(zone).toLocalTime().let { it.hour * 60 + it.minute }
    val days = (0L..6L).map(monday::plusDays)
    var only by rememberSaveable { mutableStateOf(listOf<String>()) }
    val shows = { k: Kind -> only.isEmpty() || k.name in only }
    val perDay = days.associateWith { dayEntries(classes, state.workItems, it, zone) }
    // Only things with a time sit on the board; all-day items live in Day and Upcoming.
    val rows = Part.entries.map { part -> days.map { d -> perDay.getValue(d).filter { it.start != null && Part.of(it.start) == part } } }

    // The rows share the room between the day headers and Show only, so the whole board stays
    // above the nav bar: lines that don't fit become "+N more".
    val density = LocalDensity.current
    var top by remember { mutableFloatStateOf(Float.NaN) }
    var headerPx by remember { mutableIntStateOf(0) }
    var filtersPx by remember { mutableIntStateOf(0) }
    val full = rows.map { cells -> boardRow(days, cells, Int.MAX_VALUE) }
    val need = full.map { tiles -> tiles.maxOfOrNull { it.lines } ?: 0 }
    // the room a to-do's frame adds below what it holds
    val pads = full.map { tiles -> tiles.maxOfOrNull { it.frameEnds.size } ?: 0 }
    val roomPx = viewBottom - top - headerPx - filtersPx - with(density) { (Gap * 4).toPx() }
    val measured = !viewBottom.isNaN() && !top.isNaN() && headerPx > 0 && filtersPx > 0
    // A row's height when it gets [got] of the [need] lines it wants: the tile's edge and padding,
    // its blocks (33dp each, 3dp apart), and a "+N more" line when it's cut.
    fun rowDp(i: Int, got: Int): Float {
        val cut = got < need[i]
        val blocks = maxOf(1, if (cut) got - 1 else need[i])
        return 6f + blocks * 33f + (blocks - 1) * 3f + pads[i] * FramePad.value + if (cut) 27f else 0f
    }
    val fits = { got: List<Int> -> got.indices.sumOf { i -> rowDp(i, got[i]).toDouble() } * density.density <= roomPx }
    val allowed = if (measured) fitLines(need, fits) else need
    val base = Part.entries.indices.map { i -> maxOf(Part.entries[i].minTile.value, rowDp(i, need[i])) }
    val roomy = !measured || base.sum() * density.density <= roomPx
    // Room left above the nav bar is shared equally, so the board reaches down to it on a light week
    // (blocks stay packed at the top of their cells); 1dp a row absorbs rounding.
    val share = if (measured && roomy) ((roomPx / density.density - base.sum()) / base.size - 1f).coerceAtLeast(0f) else 0f

    // Blocks pack 3dp apart like the approved demo. Each is a full column wide and about 33dp tall,
    // so Material's 48dp touch padding (which left a dead band under every block) is turned off here.
    // The days scroll sideways together, past the fixed times of day: five fill the width, with the
    // edge of Saturday showing that there is more.
    val sideways = rememberScrollState()
    LaunchedEffect(monday) { sideways.scrollTo(if (today in days.drop(5)) Int.MAX_VALUE else 0) }
    val swipe = rememberWeekSwipe(onWeek)
    val weekIndex = Math.floorDiv(monday.toEpochDay(), 7L).toInt()
    val lane = Modifier.horizontalScroll(sideways).slideInFrom(weekIndex)
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
        BoxWithConstraints {
        val dayWidth = (maxWidth - LabelWidth - Gap * 6) / DaysInView * density.fontScale.coerceIn(1f, 1.6f)
        Column(Modifier.onGloballyPositioned { if (!pushedDown || top.isNaN()) top = it.positionInRoot().y + scroll.value }.nestedScroll(swipe), verticalArrangement = Arrangement.spacedBy(Gap)) {
            Row(Modifier.onSizeChanged { headerPx = it.height }, horizontalArrangement = Arrangement.spacedBy(Gap)) {
                Box(Modifier.width(LabelWidth))
                Row(Modifier.weight(1f).then(lane), horizontalArrangement = Arrangement.spacedBy(Gap)) { days.forEach { d ->
                    val on = d == today
                    // Same tile as the board's cells, 40dp tall as in the approved demo.
                    Surface(
                        onClick = { onDay(d) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (on) AkColor.Inverse else TileColor,
                        border = if (on) null else BorderStroke(1.dp, TileEdge),
                        modifier = Modifier.width(dayWidth).semantics {
                            contentDescription = d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH) + ", " + d.format(MONTH_DAY) + (if (on) ", today" else "") + ". Open the day."
                        },
                    ) {
                        Column(Modifier.padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH), fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold, color = if (on) AkColor.InverseMuted else AkColor.Muted)
                            Text("${d.dayOfMonth}", fontFamily = DisplayFont, fontSize = 16.sp, lineHeight = 19.sp, fontWeight = FontWeight.ExtraBold, color = if (on) AkColor.OnInverse else AkColor.Ink)
                        }
                    }
                } }
            }
            Part.entries.forEachIndexed { i, part ->
                // a cut row keeps its last line for "+N more"
                val maxLines = if (allowed[i] < need[i]) (allowed[i] - 1).coerceAtLeast(1) else Int.MAX_VALUE
                val tiles = boardRow(days, rows[i], maxLines)
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Gap), verticalAlignment = Alignment.CenterVertically) {
                    // the time of day sits in a pill, the same tile as the cells beside it
                    Box(
                        Modifier
                            .width(LabelWidth)
                            .fillMaxHeight()
                            .background(TileColor, RoundedCornerShape(16.dp))
                            .border(1.dp, TileEdge, RoundedCornerShape(16.dp))
                            .semantics(mergeDescendants = true) { heading() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Layout(
                            content = {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(part.label, fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold, color = AkColor.Ink, maxLines = 1)
                                    Text(part.range, fontSize = 9.sp, lineHeight = 11.sp, fontWeight = FontWeight.SemiBold, color = AkColor.Muted, maxLines = 1)
                                }
                            },
                            measurePolicy = Sideways,
                        )
                    }
                    Row(Modifier.weight(1f).fillMaxHeight().then(lane), horizontalArrangement = Arrangement.spacedBy(Gap)) { tiles.forEach { tile ->
                        TileView(
                            tile, today, nowMinute, shows, classes, state,
                            minHeight = if (roomy) (base[part.ordinal] + share).dp else 56.dp,
                            onOpen = onOpen, onMore = onMore,
                            modifier = Modifier.width(dayWidth * tile.days.size + Gap * (tile.days.size - 1)).fillMaxHeight(),
                        )
                    } }
                }
            }
            Column(Modifier.onSizeChanged { filtersPx = it.height }) { Filters(only, onChange = { only = it }) }
        }
        }
    }
}

/** Five days and a sliver of the next; fewer, wider ones with large text. */
private const val DaysInView = 5.12f

/**
 * Swiping past the first or last day calls [onWeek] with -1 or 1. Only a swipe that starts at that
 * edge counts, so scrolling over to the weekend never runs on into the next week.
 */
@Composable
private fun rememberWeekSwipe(onWeek: (Int) -> Unit): NestedScrollConnection {
    val go by rememberUpdatedState(onWeek)
    val enough = with(LocalDensity.current) { 48.dp.toPx() }
    return remember(enough) {
        object : NestedScrollConnection {
            var pull = 0f
            var scrolled = false
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) {
                    if (consumed.x != 0f) scrolled = true
                    pull += available.x
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (!scrolled && abs(pull) >= enough) go(if (pull > 0) -1 else 1)
                pull = 0f
                scrolled = false
                return Velocity.Zero
            }
        }
    }
}

/** A row's resting height when the week has room to spare. */
private val Part.minTile get() = if (this == Part.Evening) 64.dp else 112.dp
private val BlockPad = 4.dp
/** How far a to-do's frame sits around what it holds. */
private val FramePad = 3.dp
private val BlockText = 12.5.sp

@Composable
private fun TileView(
    tile: Tile,
    today: LocalDate,
    nowMinute: Int,
    shows: (Kind) -> Boolean,
    classes: List<ClassTime>,
    state: AkadiState,
    minHeight: Dp,
    onOpen: (SheetRequest) -> Unit,
    onMore: () -> Unit,
    modifier: Modifier,
) {
    val n = tile.days.size
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = TileColor,
        border = BorderStroke(1.dp, TileEdge),
        modifier = modifier.heightIn(min = minHeight).alpha(if (tile.days.all { it < today }) 0.45f else 1f),
    ) {
        val gap = 3.dp
        Column(
            Modifier
                .padding(3.dp)
                .drawBehind {
                    if (n > 1) {
                        // soft lanes mark each day inside a merged tile
                        val g = gap.toPx()
                        val w = (size.width - g * (n - 1)) / n
                        repeat(n) { i ->
                            drawRoundRect(Lane, topLeft = Offset(i * (w + g), 0f), size = Size(w, size.height), cornerRadius = CornerRadius(9.dp.toPx()))
                        }
                    }
                },
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            // Blocks sit on their line, across the lanes they cover; a custom layout keeps this
            // working inside the row's equal-height (intrinsic) measuring.
            Layout(
                content = {
                    tile.blocks.forEach { b ->
                        BlockView(b.entry, tile.days.subList(b.from, b.to + 1), today, nowMinute, visible = shows(b.entry.kind), frame = b.frameTo >= 0, classes, state, onOpen, Modifier)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { measurables, c ->
                val g = gap.roundToPx()
                val pad = FramePad.roundToPx()
                val lane = (c.maxWidth - g * (n - 1)) / n
                fun width(b: Block) = (b.to - b.from + 1).let { span -> lane * span + g * (span - 1) }
                // what a frame holds sits inside its lines
                val placeables = measurables.mapIndexed { i, m ->
                    val b = tile.blocks[i]
                    if (b.frameTo >= 0) null else m.measure(Constraints.fixedWidth(width(b) - if (b.inset) pad * 2 else 0))
                }
                val lineHeights = IntArray(tile.lines)
                tile.blocks.forEachIndexed { i, b ->
                    val h = placeables[i]?.height ?: measurables[i].minIntrinsicHeight(width(b))
                    lineHeights[b.line] = maxOf(lineHeights[b.line], h)
                }
                val ends = tile.frameEnds
                val tops = IntArray(tile.lines)
                for (l in 1 until tile.lines) tops[l] = tops[l - 1] + lineHeights[l - 1] + g + if (l - 1 in ends) pad else 0
                val height = if (tile.lines == 0) 0 else tops.last() + lineHeights.last() + if (tile.lines - 1 in ends) pad else 0
                val frames = tile.blocks.mapIndexed { i, b ->
                    if (b.frameTo < 0) null else measurables[i].measure(Constraints.fixed(width(b), tops[b.frameTo] + lineHeights[b.frameTo] + pad - tops[b.line]))
                }
                layout(c.maxWidth, height) {
                    // frames first, so what they hold is drawn (and tapped) on top
                    frames.forEachIndexed { i, p -> p?.place(tile.blocks[i].from * (lane + g), tops[tile.blocks[i].line]) }
                    placeables.forEachIndexed { i, p -> val b = tile.blocks[i]; p?.place(b.from * (lane + g) + if (b.inset) pad else 0, tops[b.line]) }
                }
            }
            if (tile.hidden > 0) {
                Text(
                    "+${tile.hidden} more",
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = AkColor.Primary,
                    modifier = Modifier
                        .clickable(role = Role.Button, onClickLabel = "Open Upcoming", onClick = onMore)
                        .padding(horizontal = 2.dp, vertical = 5.dp),
                )
            }
        }
    }
}

@Composable
private fun BlockView(
    e: Entry,
    days: List<LocalDate>,
    today: LocalDate,
    nowMinute: Int,
    visible: Boolean,
    frame: Boolean,
    classes: List<ClassTime>,
    state: AkadiState,
    onOpen: (SheetRequest) -> Unit,
    modifier: Modifier,
) {
    // an all-day item today isn't over until the day ends
    val over = days.all { it < today || (it == today && (e.end ?: e.start ?: 24 * 60) <= nowMinute) }
    val time = e.start?.let { clock(it) } ?: "All day"
    val shape = RoundedCornerShape(8.dp)
    val dayText = if (days.size > 1) "${days.first().dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)} to ${days.last().dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)}" else days.first().dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
    val base = modifier.then(if (visible) Modifier.alpha(if (over) 0.5f else 1f) else Modifier.alpha(0f).clearAndSetSemantics {})
    when (e) {
        is Entry.Meeting -> {
            val s = state.subject(e.c.subjectId) ?: return
            val clash = classes.any { it.id != e.c.id && it.overlaps(e.c) && days.any { d -> d.dayOfWeek in it.days } }
            Surface(
                onClick = { onOpen(SheetRequest(Kind.Class, classId = e.c.id)) },
                enabled = visible,
                shape = shape,
                color = s.shape.soft,
                contentColor = s.shape.onSoft,
                border = if (clash) BorderStroke(1.5.dp, Color(0xFF8C1D18)) else null,
                modifier = base.semantics { contentDescription = "${s.name}, $dayText, ${classLine(e.c)}" + if (clash) ", overlaps another class" else "" },
            ) {
                // The code in full; the block's fill already carries the subject colour, so no shape dot.
                Column(Modifier.padding(horizontal = BlockPad, vertical = BlockPad)) {
                    Text(s.short, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp, maxLines = 1, overflow = TextOverflow.Ellipsis, lineHeight = BlockText)
                    Text(if (clash) "$time · overlap" else time, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, lineHeight = BlockText, color = if (clash) Color(0xFF8C1D18) else Color.Unspecified)
                }
            }
        }
        is Entry.Work -> {
            val w = e.w
            val label = when (w.kind) { Kind.Exam -> w.type.label; Kind.Assignment -> "Due"; else -> "To-do" }
            // A frame is just lines around what it holds, its times short to fit a column ("2:30–4:30").
            val shown = if (frame) "${e.start!!.let(::clock).hourMinute()}–${e.end!!.let(::clock).hourMinute()}" else time
            Surface(
                onClick = { onOpen(SheetRequest(w.kind, workId = w.id)) },
                enabled = visible,
                shape = if (frame) RoundedCornerShape(10.dp) else shape,
                // Work is a white block edged in its kind's colour (as on Show only), so it stands apart
                // from the filled class blocks; an exam keeps its gold fill.
                color = if (frame) Color.Transparent else if (w.kind == Kind.Exam) w.kind.color else Color.White,
                contentColor = w.kind.onColor,
                border = if (frame) BorderStroke(2.dp, TodoFrame) else if (w.kind == Kind.Exam) null else BorderStroke(2.dp, w.kind.color),
                modifier = base.alpha(if (w.done) 0.45f else 1f).semantics {
                    contentDescription = "$label: ${w.title}, $dayText, " + (if (frame) "${clock(e.start!!)} to ${clock(e.end!!)}" else time) + if (w.done) ", done" else ""
                },
            ) {
                Column(Modifier.padding(horizontal = BlockPad, vertical = BlockPad)) {
                    Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, lineHeight = BlockText, textDecoration = if (w.done) TextDecoration.LineThrough else null)
                    Text(shown, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, lineHeight = BlockText)
                }
            }
        }
    }
}

private val Kind.icon: ImageVector
    get() = when (this) {
        Kind.Class -> Icons.Outlined.School
        Kind.Assignment -> Icons.AutoMirrored.Outlined.Assignment
        Kind.Exam -> Icons.Outlined.Lock
        Kind.Todo -> Icons.Outlined.TaskAlt
    }

/** Show only: several kinds can be on. Three share one row, four go two to a row. Hidden kinds wear a closed eye. */
@Composable
internal fun Filters(only: List<String>, onChange: (List<String>) -> Unit, kinds: List<Kind> = listOf(Kind.Class, Kind.Exam, Kind.Todo, Kind.Assignment)) {
    val sfx = LocalSfx.current
    // as tall as Show all, so the board above keeps its size when that appears
    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Show only", style = MaterialTheme.typography.labelLarge, color = AkColor.Muted, modifier = Modifier.weight(1f).semantics { heading() })
        if (only.isNotEmpty()) {
            Text(
                "Show all",
                style = MaterialTheme.typography.labelLarge,
                color = AkColor.Primary,
                modifier = Modifier.clickable(role = Role.Button) { sfx(Sfx.Blip); onChange(emptyList()) }.heightIn(min = 40.dp).padding(horizontal = 4.dp, vertical = 10.dp),
            )
        }
    }
    val one = kinds.size == 3
    kinds.chunked(if (one) 3 else 2).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(if (one) 4.dp else 8.dp)) {
            row.forEach { k ->
                val on = k.name in only
                val hidden = only.isNotEmpty() && !on
                // in one row a longer name gets a wider share; the 10 stands for the icon
                FilterButton(k, on, hidden, Modifier.weight(if (one) 10f + k.plural.length else 1f)) {
                    sfx(Sfx.Blip)
                    val next = if (on) only - k.name else only + k.name
                    onChange(if (next.size == kinds.size) emptyList() else next)
                }
            }
        }
    }
}

private enum class Face { Kind, Closed, Opening }

@Composable
private fun FilterButton(kind: Kind, on: Boolean, hidden: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val still = animationsOff()
    var opening by remember { mutableStateOf(false) }
    var wasHidden by remember { mutableStateOf(hidden) }
    LaunchedEffect(hidden) {
        // coming back into view: the eye opens, then the kind's own icon returns
        if (wasHidden && !hidden && !still) { opening = true; delay(420); opening = false }
        wasHidden = hidden
    }
    val face = when { hidden -> Face.Closed; opening -> Face.Opening; else -> Face.Kind }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        contentColor = AkColor.Ink,
        modifier = modifier.alpha(if (hidden) 0.5f else 1f).semantics {
            stateDescription = when { on -> "Showing"; hidden -> "Hidden"; else -> "Shown" }
        },
    ) {
        Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 2.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            val tile = RoundedCornerShape(13.dp)
            Box(Modifier.size(40.dp).background(kind.color, tile).then(if (on) Modifier.border(2.dp, kind.onColor, tile) else Modifier), contentAlignment = Alignment.Center) {
                AnimatedContent(face, transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.4f)) togetherWith fadeOut() }, label = "filterIcon") { f ->
                    Icon(
                        when (f) { Face.Closed -> Icons.Outlined.VisibilityOff; Face.Opening -> Icons.Outlined.Visibility; Face.Kind -> kind.icon },
                        contentDescription = null,
                        tint = kind.onColor,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            // shrinks to stay on one line with large text; "Assignments" is the longest
            Text(
                kind.plural,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = MaterialTheme.typography.labelLarge.fontSize),
            )
        }
    }
}
