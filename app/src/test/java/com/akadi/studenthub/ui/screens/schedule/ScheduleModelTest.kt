package com.akadi.studenthub.ui.screens.schedule

import com.akadi.studenthub.data.ClassTime
import com.akadi.studenthub.data.WorkItem
import com.akadi.studenthub.data.WorkType
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.TUESDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class ScheduleModelTest {
    private val zone = ZoneOffset.UTC
    private val monday = LocalDate.of(2026, 12, 14)
    private val ds = ClassTime("ds", "ds", setOf(MONDAY, TUESDAY, WEDNESDAY, FRIDAY), 7 * 60 + 30, 90)
    private val calc = ClassTime("calc", "calc2", setOf(TUESDAY), 10 * 60, 90)

    private fun at(day: LocalDate, h: Int, m: Int = 0) = day.atTime(h, m).toInstant(zone)

    @Test
    fun dayPutsAllDayFirstThenTimeOrder() {
        val tue = monday.plusDays(1)
        val work = listOf(
            WorkItem("ps", WorkType.Deadline, "Problem set", "calc2", dueAt = at(tue, 16)),
            WorkItem("read", WorkType.Task, "Read", dueDate = tue),
        )
        val e = dayEntries(listOf(calc, ds), work, tue, zone)
        assertEquals(listOf("read", "ds", "calc", "ps"), e.map { (it as? Entry.Meeting)?.c?.id ?: (it as Entry.Work).w.id })
    }

    @Test
    fun gapsAreAnHourOrMoreBetweenSevenAndNine() {
        val e = dayEntries(listOf(calc, ds), emptyList(), monday.plusDays(1), zone)
        // 7:30-9:00 DS, 10:00-11:30 Calc: 9-10 is a free hour, 11:30-9 PM the rest
        assertEquals(listOf(9 * 60 until 10 * 60, 11 * 60 + 30 until 21 * 60), freeGaps(e))
        // at 9:10 the first gap is under an hour once rounded up to 9:30
        assertEquals(listOf(11 * 60 + 30 until 21 * 60), freeGaps(e, nowMinute = 9 * 60 + 10))
    }

    @Test
    fun aClassOnDaysInARowMergesIntoOneTile() {
        val days = (0L..4L).map { monday.plusDays(it) }
        val cells = days.map { d -> dayEntries(listOf(ds, calc), emptyList(), d, zone).filter { Part.of(it.start) == Part.Morning } }
        val tiles = boardRow(days, cells, maxLines = 4)
        // Mon-Wed share DS; Thu is empty; Fri alone
        assertEquals(listOf(3, 1, 1), tiles.map { it.days.size })
        val first = tiles.first()
        val dsBlock = first.blocks.single { (it.entry as? Entry.Meeting)?.c?.id == "ds" }
        assertEquals(0 to 2, dsBlock.from to dsBlock.to)
        // Calc on Tuesday sits below DS in the Tuesday column
        val calcBlock = first.blocks.single { (it.entry as? Entry.Meeting)?.c?.id == "calc" }
        assertEquals(1, calcBlock.from)
        assertEquals(1, calcBlock.line)
    }

    @Test
    fun aToDoOverDaysInARowShowsOnEachAndMergesIntoOneTile() {
        val days = (0L..4L).map { monday.plusDays(it) }
        // Wed to Fri, all day; DS meets Wed and Fri but not Thu
        val pack = WorkItem("pack", WorkType.Task, "Pack for the field trip", dueDate = monday.plusDays(2), endDate = monday.plusDays(4))
        assertEquals(listOf(false, false, true, true, true), days.map { pack.covers(it, zone) })
        val cells = days.map { d -> dayEntries(listOf(ds), listOf(pack), d, zone).filter { Part.of(it.start) == Part.Morning } }
        val tiles = boardRow(days, cells, maxLines = 4)
        // Mon-Wed share DS, and Wed-Fri share the to-do, so the whole week is one tile
        assertEquals(listOf(5), tiles.map { it.days.size })
        val block = tiles.single().blocks.single { (it.entry as? Entry.Work)?.w?.id == "pack" }
        assertEquals(2 to 4, block.from to block.to)
        // short of room, a one-day to-do goes before the one that spans the days
        val read = WorkItem("read", WorkType.Task, "Read", dueDate = monday.plusDays(3))
        val lab = ClassTime("lab", "lab", setOf(java.time.DayOfWeek.THURSDAY), 9 * 60, 120)
        val tight = days.map { d -> dayEntries(listOf(ds, lab), listOf(pack, read), d, zone).filter { Part.of(it.start) == Part.Morning } }
        val kept = boardRow(days, tight, maxLines = 2).flatMap { t -> t.blocks.map { (it.entry as? Entry.Work)?.w?.id } }
        assertEquals(true, "pack" in kept && "read" !in kept)
        // with no room for it at all, the days split where it linked them: DS still joins Mon-Wed
        assertEquals(listOf(3, 1, 1), boardRow(days, cells, maxLines = 1).map { it.days.size })
        // an assignment over days in a row merges the same way, and falls due at its time on the last day
        val essay = WorkItem("essay", WorkType.Deadline, "Essay", dueAt = at(monday.plusDays(2), 14), endDate = monday.plusDays(4))
        val essayCells = days.map { d -> dayEntries(emptyList(), listOf(essay), d, zone).filter { Part.of(it.start) == Part.Afternoon } }
        assertEquals(listOf(1, 1, 3), boardRow(days, essayCells, maxLines = 4).map { it.days.size })
        assertEquals(at(monday.plusDays(4), 14), essay.lastDueAt(zone))
        // an end before the start counts as one day
        assertEquals(monday, pack.copy(dueDate = monday, endDate = monday.minusDays(1)).lastDay(zone))
    }

    @Test
    fun aFullTileDropsToDosFirstAndKeepsClasses() {
        val mon = listOf(monday)
        val todos = (1..4).map { WorkItem("t$it", WorkType.Task, "Todo $it", dueAt = at(monday, 8 + it)) }
        val cell = dayEntries(listOf(ds), todos, monday, zone)
        val tile = boardRow(mon, listOf(cell), maxLines = 3).single()
        assertEquals(2, tile.hidden)
        assertEquals(listOf("ds", "t1", "t2"), tile.blocks.map { (it.entry as? Entry.Meeting)?.c?.id ?: (it.entry as Entry.Work).w.id })
    }

    @Test
    fun weekendShowsOnlyWhenSomethingFallsOnIt() {
        assertEquals(5, boardDays(monday, listOf(ds), emptyList(), zone).size)
        val sat = ClassTime("nstp", "pc", setOf(java.time.DayOfWeek.SATURDAY), 8 * 60, 180)
        assertEquals(6, boardDays(monday, listOf(ds, sat), emptyList(), zone).size)
    }

    @Test
    fun nextMeetingsSkipTheOneAlreadyStarted() {
        val from = LocalDateTime.of(monday, java.time.LocalTime.of(8, 0))
        val next = nextMeetings(listOf(ds), "ds", from)
        assertEquals(listOf(monday.plusDays(1).atTime(7, 30), monday.plusDays(2).atTime(7, 30)), next)
    }

    @Test fun rowsShareTheRoomOnScreen() {
        // everything fits: each row keeps what it needs
        assertEquals(listOf(4, 4, 2), fitLines(listOf(4, 4, 2)) { it.sum() <= 10 })
        // too little room: the tallest rows give up lines first
        assertEquals(listOf(3, 3, 2), fitLines(listOf(4, 4, 2)) { it.sum() <= 8 })
        assertEquals(listOf(2, 1, 1), fitLines(listOf(6, 1, 1)) { it.sum() <= 4 })
        // of rows equally tall, the lower one gives up a line first
        assertEquals(listOf(4, 3, 2), fitLines(listOf(4, 4, 2)) { it.sum() <= 9 })
        // never below one line, even when the room is smaller still
        assertEquals(listOf(1, 1, 1), fitLines(listOf(5, 5, 5)) { it.sum() <= 1 })
    }

    @Test fun aToDoDuringAClassFindsThatClass() {
        val tue = LocalDate.of(2026, 12, 15)
        assertEquals(calc, classDuring(listOf(ds, calc), tue, 10 * 60))          // at the start
        assertEquals(calc, classDuring(listOf(ds, calc), tue, 11 * 60 + 29))     // a minute before the end
        assertEquals(null, classDuring(listOf(ds, calc), tue, 11 * 60 + 30))     // as it ends: free
        assertEquals(null, classDuring(listOf(ds, calc), tue.plusDays(1), 10 * 60)) // calc doesn't meet Wednesday
    }

    @Test fun aToDoWithAnEndTimeClashesOverItsWholeRange() {
        val tue = LocalDate.of(2026, 12, 15)
        assertEquals(null, classDuring(listOf(calc), tue, 9 * 60))               // 9:00, no end: free
        assertEquals(calc, classDuring(listOf(calc), tue, 9 * 60, 10 * 60 + 15))  // 9:00 to 10:15 runs into calc
        assertEquals(null, classDuring(listOf(calc), tue, 9 * 60, 10 * 60))       // ends as calc starts: free
        val at9 = tue.atStartOfDay(ZoneOffset.UTC).plusMinutes(9 * 60L).toInstant()
        val study = WorkItem("s", WorkType.Task, "Study", dueAt = at9, lengthMinutes = 150)
        assertEquals(9 * 60 until 11 * 60 + 30, study.planned(ZoneOffset.UTC))
        assertEquals(11 * 60 + 30, Entry.Work(study, 9 * 60).end)                // the gap after it starts at 11:30
        assertEquals(10 * 60, Entry.Work(study.copy(lengthMinutes = null), 9 * 60).end) // no end time: an hour, as before
    }

}
