package com.akadi.studenthub.ui.screens.schedule

import com.akadi.studenthub.data.ClassTime
import com.akadi.studenthub.data.WorkItem
import com.akadi.studenthub.data.WorkType
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** The four kinds on the schedule; each keeps one colour everywhere. */
internal enum class Kind(val label: String, val plural: String) {
    Class("Class", "Classes"),
    Assignment("Assignment", "Assignments"),
    Exam("Exam", "Exams"),
    Todo("To-do", "To-dos"),
}

internal val WorkItem.kind
    get() = when (type) {
        WorkType.Exam, WorkType.Quiz -> Kind.Exam
        WorkType.Deadline -> Kind.Assignment
        WorkType.Task -> Kind.Todo
    }

// shortcut: exams, and to-dos without an end time, keep only a start, so they count as an hour long
// for gaps; store an exam's end once the add sheet asks for one.
internal const val ASSUMED_MINUTES = 60

/** One thing on a day: a class meeting, or a work item due that day. [start] is null for all-day items. */
internal sealed interface Entry {
    val start: Int?
    val end: Int?
    val kind: Kind

    data class Meeting(val c: ClassTime) : Entry {
        override val start get() = c.startMinute
        override val end get() = c.endMinute
        override val kind get() = Kind.Class
    }

    data class Work(val w: WorkItem, override val start: Int?) : Entry {
        override val kind get() = w.kind

        /** Deadlines are a moment; exams and to-dos hold their slot. */
        override val end get() = start?.let { if (kind == Kind.Assignment) it else it + (w.lengthMinutes ?: ASSUMED_MINUTES) }
    }
}

internal fun WorkItem.startMinute(zone: ZoneId): Int? = dueAt?.atZone(zone)?.toLocalTime()?.let { it.hour * 60 + it.minute }

/**
 * What's on [date]: all-day items first, then by time. At the same minute a to-do with an end
 * time comes first (it frames what follows), then classes, then other work.
 */
internal fun dayEntries(classes: List<ClassTime>, work: List<WorkItem>, date: LocalDate, zone: ZoneId): List<Entry> {
    val meetings = classes.filter { date.dayOfWeek in it.days }.map { Entry.Meeting(it) }
    val due = work.filter { it.covers(date, zone) }.map { Entry.Work(it, it.startMinute(zone)) }
    return (meetings + due).sortedWith(compareBy({ it.start ?: -1 }, { if (it.isFrame) -1 else if (it is Entry.Meeting) 0 else 1 }))
}

/** The edge of a to-do's frame, a shade deeper than the to-do colour so its thin lines read. */
internal val TodoFrame = androidx.compose.ui.graphics.Color(0xFF7CC4AE)

/** "2:30 PM" as "2:30", for tight spaces. */
internal fun String.hourMinute() = takeWhile { it.isDigit() || it == ':' || it == '.' }

/** A to-do with a time and an end time: drawn as a frame around the classes and assignments in it. */
internal val Entry.isFrame get() = this is Entry.Work && w.kind == Kind.Todo && w.lengthMinutes != null && start != null

/** Whether this to-do's frame holds [other]: anything but another to-do that starts within its time. */
internal fun Entry.frames(other: Entry): Boolean {
    val from = start ?: return false
    val at = other.start ?: return false
    return isFrame && other.kind != Kind.Todo && at >= from && at < end!!
}

/**
 * Another to-do that a to-do on [days] from [start] to [end] would run into (to-dos may sit over
 * classes and assignments, not over each other). One without an end time holds just its start;
 * done ones and [except] (the one being edited) don't count.
 */
internal fun todoDuring(work: List<WorkItem>, days: List<LocalDate>, start: Int, end: Int, zone: ZoneId, except: String?): WorkItem? =
    work.firstOrNull { w ->
        w.kind == Kind.Todo && !w.done && w.id != except && days.any { w.covers(it, zone) } &&
            w.planned(zone)?.let { start < it.last + 1 && it.first < end } == true
    }
/** Where a to-do with a time sits: from its start to its end time, or just its start when it has none. */
internal fun WorkItem.planned(zone: ZoneId): IntRange? = startMinute(zone)?.let { s -> s until s + (lengthMinutes ?: 1) }

internal const val DAY_START = 7 * 60
internal const val DAY_END = 21 * 60

/** Free stretches of an hour or more between 7 AM and 9 PM; on today they start from [nowMinute]. */
internal fun freeGaps(entries: List<Entry>, nowMinute: Int? = null): List<IntRange> {
    var from = maxOf(DAY_START, nowMinute?.let { (it + 29) / 30 * 30 } ?: 0)
    val out = mutableListOf<IntRange>()
    entries.filter { it.start != null && it.end!! > it.start!! }.sortedBy { it.start }.forEach { e ->
        if (e.start!! - from >= 60) out += from until e.start!!
        from = maxOf(from, e.end!!)
    }
    if (DAY_END - from >= 60) out += from until DAY_END
    return out
}

/** Morning, afternoon and evening rows of the week board. */
internal enum class Part(val label: String, val range: String) {
    Morning("Morning", "6 AM–12 PM"),
    Afternoon("Afternoon", "12–5 PM"),
    Evening("Evening", "5–11 PM");

    companion object {
        /** All-day items sit in the morning, where the day starts. */
        fun of(minute: Int?) = when {
            minute == null || minute < 12 * 60 -> Morning
            minute < 17 * 60 -> Afternoon
            else -> Evening
        }
    }
}

/** Monday to Friday, plus a weekend day only when something falls on it. */
internal fun boardDays(monday: LocalDate, classes: List<ClassTime>, work: List<WorkItem>, zone: ZoneId): List<LocalDate> =
    (0L..6L).map { monday.plusDays(it) }.filter { d ->
        d.dayOfWeek < DayOfWeek.SATURDAY || classes.any { d.dayOfWeek in it.days } || work.any { it.covers(d, zone) }
    }

/** A block on the board covering columns [from]..[to] of its tile, on line [line]. */
internal data class Block(val entry: Entry, val from: Int, val to: Int, val line: Int, val frameTo: Int = -1, val inset: Boolean = false)

/** The same thing across days: a class, or a to-do or assignment that runs over several days. */
private val Entry.key: String
    get() = when (this) {
        is Entry.Meeting -> "c" + c.id
        is Entry.Work -> "w" + w.id
    }

/** One tile: a day, or days in a row that share a class or a to-do or assignment, which then spans them. */
internal data class Tile(val days: List<LocalDate>, val blocks: List<Block>, val hidden: Int) {
    val lines get() = (blocks.maxOfOrNull { it.line } ?: -1) + 1

    /** Frames end on these lines; each adds a little room below it. */
    val frameEnds get() = blocks.filter { it.frameTo >= 0 }.map { it.frameTo }.distinct()
}

/**
 * Lays out one board row. Days next to each other that share a class or work over several days merge into one tile;
 * each day's column stacks its blocks in time order, and a shared block sits below
 * everything earlier in every column it covers. Past [maxLines], one-day to-dos go first,
 * then one-day assignments, then work over several days, latest first; classes and exams always stay.
 */
internal fun boardRow(days: List<LocalDate>, cells: List<List<Entry>>, maxLines: Int, links: (String) -> Boolean = { true }): List<Tile> {
    fun keys(i: Int) = cells[i].map { it.key }.filter(links).toSet()
    val tiles = mutableListOf<Tile>()
    var i = 0
    while (i < days.size) {
        var j = i
        while (j + 1 < days.size && days[j + 1] == days[j].plusDays(1) && (keys(j) intersect keys(j + 1)).isNotEmpty()) j++
        val t = tile(days.subList(i, j + 1), cells.subList(i, j + 1), maxLines)
        // When what linked two of the days didn't fit, split there and lay the parts out again.
        val shown = t.blocks.map { it.entry.key }.toSet()
        val linked = (i until j).all { k -> (keys(k) intersect keys(k + 1) intersect shown).isNotEmpty() }
        tiles += if (linked) listOf(t) else boardRow(days.subList(i, j + 1), cells.subList(i, j + 1), maxLines) { it in shown && links(it) }
        i = j + 1
    }
    return tiles
}

private fun tile(days: List<LocalDate>, cells: List<List<Entry>>, maxLines: Int): Tile {
    data class Span(val entry: Entry, val from: Int, val to: Int)
    val spans = mutableListOf<Span>()
    cells.forEachIndexed { x, cell ->
        cell.forEach { e ->
            // something already placed from the day before continues; don't place it twice
            if (x > 0 && cells[x - 1].any { it.key == e.key }) return@forEach
            var y = x
            while (y + 1 < cells.size && cells[y + 1].any { it.key == e.key }) y++
            spans += Span(e, x, y)
        }
    }
    val order = compareBy<Span>({ it.entry.start ?: -1 }, { it.from })
    var kept = spans.sortedWith(order)
    var hidden = 0
    fun place(list: List<Span>): List<Block> {
        val bottom = IntArray(days.size)
        return list.map { s ->
            val line = (s.from..s.to).maxOf { bottom[it] }
            for (k in s.from..s.to) bottom[k] = line + 1
            Block(s.entry, s.from, s.to, line)
        }
    }
    var blocks = place(kept)
    while (blocks.any { it.line >= maxLines }) {
        // one-day to-dos go first, then one-day assignments; work over several days is what the merge is for, so it goes last
        val drop = kept.lastOrNull { it.entry.kind == Kind.Todo && it.from == it.to }
            ?: kept.lastOrNull { it.entry.kind == Kind.Assignment && it.from == it.to }
            ?: kept.lastOrNull { it.entry.kind == Kind.Todo }
            ?: kept.lastOrNull { it.entry.kind == Kind.Assignment }
            ?: break
        kept = kept - drop
        hidden++
        blocks = place(kept)
    }
    return Tile(days, framed(blocks), hidden)
}

/**
 * Marks each to-do with an end time that holds something as a frame ([Block.frameTo] = the last
 * line inside it), and what it holds as [Block.inset].
 * shortcut: a block from a merged neighbour day that starts in the frame's time but reaches past
 * its lanes sits on the frame's lines without being inside it; split frames per lane if that shows up.
 */
private fun framed(blocks: List<Block>): List<Block> {
    val out = blocks.toMutableList()
    blocks.forEachIndexed { i, t ->
        val inside = blocks.indices.filter { j ->
            val b = blocks[j]
            b.line > t.line && b.from >= t.from && b.to <= t.to && t.entry.frames(b.entry)
        }
        if (inside.isEmpty()) return@forEachIndexed
        out[i] = out[i].copy(frameTo = inside.maxOf { blocks[it].line })
        inside.forEach { out[it] = out[it].copy(inset = true) }
    }
    return out
}

/**
 * Lines each board row may use so the rows together [fit]: the tallest row gives up a line
 * first (of equals, the lower one: mornings hold all-day and multi-day items), and no row
 * drops below one. A row that gets fewer lines than it [need]s shows
 * "+N more" in its last line.
 */
internal fun fitLines(need: List<Int>, fit: (List<Int>) -> Boolean): List<Int> {
    val got = need.toMutableList()
    while (!fit(got)) {
        val i = got.indices.filter { got[it] > 1 }.reversed().maxByOrNull { got[it] } ?: break
        got[i]--
    }
    return got
}

/** Whole days until [day], for an exam's countdown pill. */
internal fun daysUntil(day: LocalDate, today: LocalDate) = (day.toEpochDay() - today.toEpochDay()).toInt()

/** Still to come, or not done yet: past deadlines and to-dos stay until they're ticked. */
internal fun WorkItem.upcoming(now: Instant, zone: ZoneId): Boolean = when {
    kind == Kind.Exam -> !done && (dueAt?.plusSeconds(ASSUMED_MINUTES * 60L)?.isAfter(now) ?: (dueDay(zone) >= now.atZone(zone).toLocalDate()))
    else -> !done
}

/** The next [count] times [subjectId] meets after [from], for "due next class" suggestions. */
internal fun nextMeetings(classes: List<ClassTime>, subjectId: String, from: java.time.LocalDateTime, count: Int = 2): List<java.time.LocalDateTime> =
    (0L..13L).asSequence()
        .map { from.toLocalDate().plusDays(it) }
        .flatMap { d -> classes.filter { it.subjectId == subjectId && d.dayOfWeek in it.days }.sortedBy { it.startMinute }.map { d.atStartOfDay().plusMinutes(it.startMinute.toLong()) } }
        .filter { it.isAfter(from) }
        .take(count)
        .toList()
