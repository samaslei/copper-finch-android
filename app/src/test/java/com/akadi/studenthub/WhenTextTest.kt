package com.akadi.studenthub

import com.akadi.studenthub.data.WorkItem
import com.akadi.studenthub.data.WorkType
import com.akadi.studenthub.ui.screens.schedule.Kind
import com.akadi.studenthub.ui.screens.schedule.clock
import com.akadi.studenthub.ui.screens.schedule.whenText
import com.akadi.studenthub.ui.screens.schedule.workDots
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class WhenTextTest {
    private val today = LocalDate.of(2026, 12, 19)

    @Test
    fun saysTheDayThenTheTime() {
        assertEquals("Today, all day", whenText(today, today, null, null, today))
        assertEquals("Tomorrow, ${clock(540)}", whenText(today.plusDays(1), today.plusDays(1), 540, null, today))
        assertEquals("Mon, Dec 21, ${clock(540)}–${clock(600)}", whenText(today.plusDays(2), today.plusDays(2), 540, 60, today))
        assertEquals("Dec 21 – Dec 23, all day", whenText(today.plusDays(2), today.plusDays(4), null, null, today))
    }

    @Test
    fun dotsCoverEveryDayOfUnfinishedWork() {
        val work = listOf(
            WorkItem("a", WorkType.Deadline, "Essay", dueDate = today, endDate = today.plusDays(1)),
            WorkItem("b", WorkType.Quiz, "Quiz", dueDate = today),
            WorkItem("c", WorkType.Exam, "Final", dueDate = today),
            WorkItem("d", WorkType.Task, "Done", dueDate = today, completedAt = Instant.EPOCH),
        )
        assertEquals(mapOf(today to listOf(Kind.Assignment, Kind.Exam), today.plusDays(1) to listOf(Kind.Assignment)), workDots(work, ZoneOffset.UTC))
    }
}
