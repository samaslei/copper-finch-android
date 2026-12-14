package com.akadi.studenthub.data

import com.akadi.studenthub.ui.screens.tasks.dueLabel
import com.akadi.studenthub.ui.screens.tasks.nextUp
import java.time.DayOfWeek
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
    fun thisWeekEndsOnTheCalendarWeekNotSevenDaysOut() {
        val friday = LocalDate.of(2026, 12, 11)
        // Weeks starting Sunday (the Philippines) end Saturday; weeks starting Monday end Sunday.
        assertEquals(LocalDate.of(2026, 12, 12), endOfWeek(friday, DayOfWeek.SUNDAY))
        assertEquals(LocalDate.of(2026, 12, 13), endOfWeek(friday, DayOfWeek.MONDAY))
        // The tester's case: an exam on Monday Dec 14 is next week.
        assertFalse(LocalDate.of(2026, 12, 14) in friday..endOfWeek(friday, DayOfWeek.SUNDAY))
        // On the week's last day, the week ends today; on its first day, six days out.
        assertEquals(LocalDate.of(2026, 12, 12), endOfWeek(LocalDate.of(2026, 12, 12), DayOfWeek.SUNDAY))
        assertEquals(LocalDate.of(2026, 12, 19), endOfWeek(LocalDate.of(2026, 12, 13), DayOfWeek.SUNDAY))
    }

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
    fun examsAndQuizzesCanUseTheirSubjectsName() {
        val day = LocalDate.of(2026, 12, 10)
        val exam = WorkInput(WorkType.Exam, " ", "s", day)
        assertEquals("Calculus II", exam.named("Calculus II").title)
        assertEquals("Final", exam.copy(title = "Final").named("Calculus II").title)
        assertEquals("Name the exam or pick its subject.", exam.named(null).titleError())
        assertEquals("Say what's due.", WorkInput(WorkType.Deadline, "", "s", day).named("Calculus II").titleError())
    }

    @Test
    fun eachTypeGetsItsOwnSection() {
        val day = LocalDate.of(2026, 12, 10)
        val items = listOf(
            WorkItem("read", WorkType.Task, "Read", dueDate = day, completedAt = now),
            WorkItem("lab", WorkType.Deadline, "Lab", dueDate = day),
            WorkItem("buy", WorkType.Task, "Buy", dueDate = day),
            WorkItem("final", WorkType.Exam, "Final", dueDate = day),
        )
        assertEquals(
            listOf(WorkType.Exam to listOf("final"), WorkType.Deadline to listOf("lab"), WorkType.Task to listOf("buy", "read")),
            workSections(items).map { (type, rows) -> type to rows.map { it.id } },
        )
    }

    @Test
    fun dueLabelNamesNearDays() {
        val today = LocalDate.of(2026, 12, 10)
        val item = WorkItem("x", WorkType.Deadline, "Lab", dueDate = today.plusDays(1))
        assertEquals("Tomorrow · all day", dueLabel(item, manila, today))
        assertEquals("Dec 12 · all day", dueLabel(item.copy(dueDate = today.plusDays(2)), manila, today))
    }

    @Test
    fun nextUpSkipsDoneAndPastItems() {
        val today = LocalDate.of(2026, 12, 11)
        val exam = WorkItem("e", WorkType.Exam, "Calculus II final", dueAt = Instant.parse("2026-12-12T00:00:00Z")) // 8:00 AM Manila
        val items = listOf(
            WorkItem("old", WorkType.Deadline, "Old lab", dueDate = today.minusDays(1)),
            WorkItem("done", WorkType.Deadline, "Done lab", dueDate = today, completedAt = now),
            WorkItem("lab", WorkType.Deadline, "Lab 4", dueDate = today.plusDays(2)),
            exam,
        )
        val (item, line) = nextUp(items, manila, today)!!
        assertEquals("e", item.id)
        assertTrue(line, line.startsWith("Exam · ") && line.endsWith(" · and Lab 4 due Dec 13"))
        assertEquals(null, nextUp(items.take(2), manila, today))
    }
}
