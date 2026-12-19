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
    fun aMonthListsEveryWeekItTouches() {
        // Feb 2027 is exactly four weeks; Aug 2026 runs over six
        assertEquals(listOf(1, 8, 15, 22), monthWeeks(java.time.YearMonth.of(2027, 2)).map { it.dayOfMonth })
        val august = monthWeeks(java.time.YearMonth.of(2026, 8))
        assertEquals(6, august.size)
        assertEquals(LocalDate.of(2026, 7, 27), august.first())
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

    private val tue = LocalDate.of(2026, 12, 15)
    private fun at(minute: Int) = tue.atStartOfDay(ZoneOffset.UTC).plusMinutes(minute.toLong()).toInstant()
    private fun todo(id: String, minute: Int, length: Int? = null) = WorkItem(id, WorkType.Task, id, dueAt = at(minute), lengthMinutes = length)

    @Test fun aToDoWithAnEndTimeKeepsItsLength() {
        val study = todo("s", 9 * 60, 150)
        assertEquals(9 * 60 until 11 * 60 + 30, study.planned(ZoneOffset.UTC))
        assertEquals(11 * 60 + 30, Entry.Work(study, 9 * 60).end)                // the gap after it starts at 11:30
        assertEquals(10 * 60, Entry.Work(study.copy(lengthMinutes = null), 9 * 60).end) // no end time: an hour, as before
    }

    @Test fun toDosMayNotOverlapEachOther() {
        val study = todo("study", 9 * 60, 120)                                   // 9:00 to 11:00
        val work = listOf(study, todo("call", 14 * 60))                         // 2:00 PM, no end time
        fun clash(from: Int, to: Int, except: String? = null) = todoDuring(work, listOf(tue), from, to, ZoneOffset.UTC, except)?.id
        assertEquals("study", clash(10 * 60, 12 * 60))                           // starts inside it
        assertEquals("study", clash(8 * 60, 9 * 60 + 15))                        // runs into it
        assertEquals(null, clash(11 * 60, 12 * 60))                              // back to back is fine
        assertEquals(null, clash(8 * 60, 9 * 60))                                // ends as it starts
        assertEquals("call", clash(14 * 60, 14 * 60 + 1))                        // same minute as one with no end
        assertEquals(null, clash(10 * 60, 12 * 60, except = "study"))            // editing itself
        assertEquals(null, todoDuring(work, listOf(tue.plusDays(1)), 10 * 60, 12 * 60, ZoneOffset.UTC, null)) // another day
        val done = listOf(study.copy(completedAt = at(0)))
        assertEquals(null, todoDuring(done, listOf(tue), 10 * 60, 12 * 60, ZoneOffset.UTC, null))           // done ones don't count
    }

    @Test fun aToDoWithAnEndTimeFramesWhatStartsInIt() {
        // calc meets 10:00-11:30 Tuesday; study runs 10:00-12:00, with an assignment due at 11:00
        // and a short to-do at 11:30 that it must not frame; a class at 12:00 is after it
        val study = todo("study", 10 * 60, 120)
        val due = WorkItem("due", WorkType.Deadline, "Report", dueAt = at(11 * 60))
        val quick = todo("quick", 11 * 60 + 30)
        val noon = ClassTime("noon", "pe", setOf(TUESDAY), 12 * 60, 60)
        val entries = dayEntries(listOf(calc, noon), listOf(study, due, quick), tue, ZoneOffset.UTC)
        assertEquals("study", (entries.first() as Entry.Work).w.id)              // the frame comes before calc at 10:00
        val frame = entries.first()
        assertEquals(listOf("calc", "due"), entries.filter { frame.frames(it) }.map { (it as? Entry.Meeting)?.c?.id ?: (it as Entry.Work).w.id })
        val tile = boardRow(listOf(tue), listOf(entries), Int.MAX_VALUE).single()
        val byId = tile.blocks.associateBy { (it.entry as? Entry.Meeting)?.c?.id ?: (it.entry as Entry.Work).w.id }
        assertEquals(2, byId.getValue("study").frameTo)                          // its frame ends on the due line
        assertEquals(listOf(true, true, false, false), listOf("calc", "due", "quick", "noon").map { byId.getValue(it).inset })
        assertEquals(listOf(2), tile.frameEnds)
        assertEquals(false, Entry.Work(study.copy(lengthMinutes = null), 10 * 60).frames(entries[1])) // no end time: a plain block
    }


    @Test fun workAlreadyUnderWaySaysUntilInLowerCase() {
        val today = LocalDate.of(2026, 12, 17)
        fun until(last: LocalDate) = whenText(WorkItem("s", WorkType.Task, "Study", dueDate = today.minusDays(1), endDate = last), ZoneOffset.UTC, today)
        assertEquals("Until today", until(today))
        assertEquals("Until tomorrow", until(today.plusDays(1)))
        assertEquals("Until Sat", until(today.plusDays(2)))
    }
}
