package com.akadi.studenthub.data

import com.akadi.studenthub.ui.screens.tasks.dueLabel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkItemTest {
    private val manila = ZoneId.of("Asia/Manila")
    private val now = Instant.parse("2026-12-10T03:00:00Z") // Dec 10, 11:00 in Manila

    @Test
    fun tasksCanBeTickedAnytime() {
        assertTrue(WorkItem("t", WorkType.Deadline, "Lab", dueDate = LocalDate.of(2027, 1, 1)).canComplete(now))
    }

    @Test
    fun timedExamUnlocksAtItsStart() {
        val exam = WorkItem("e", WorkType.Exam, "Final", dueAt = Instant.parse("2026-12-10T05:00:00Z"))
        assertFalse(exam.canComplete(now))
        assertTrue(exam.canComplete(Instant.parse("2026-12-10T05:00:00Z")))
    }

    @Test
    fun dateOnlyQuizUsesTheUtcDate() {
        val quiz = WorkItem("q", WorkType.Quiz, "Quiz", dueDate = LocalDate.of(2026, 12, 10))
        assertTrue(quiz.canComplete(now))
        assertFalse(quiz.canComplete(Instant.parse("2026-12-09T23:00:00Z")))
    }

    @Test
    fun blankTitleIsRefused() {
        assertEquals("Say what's due.", WorkInput(WorkType.Task, "  ", null, LocalDate.of(2026, 12, 10)).titleError())
    }

    @Test
    fun dueLabelNamesNearDays() {
        val today = LocalDate.of(2026, 12, 10)
        val item = WorkItem("x", WorkType.Deadline, "Lab", dueDate = today.plusDays(1))
        assertEquals("Tomorrow · all day", dueLabel(item, manila, today))
        assertEquals("Dec 12 · all day", dueLabel(item.copy(dueDate = today.plusDays(2)), manila, today))
    }
}
