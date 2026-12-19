package com.akadi.studenthub.ui.screens.home

import com.akadi.studenthub.data.Subject
import com.akadi.studenthub.data.WorkItem
import com.akadi.studenthub.data.WorkType
import com.akadi.studenthub.grading.PeriodGrade
import com.akadi.studenthub.ui.shapes.SubjectShape
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class HomeFactsTest {
    private fun grade(v: String) = PeriodGrade.Value(BigDecimal(v))
    private fun subject(midterm: PeriodGrade? = null, final: PeriodGrade? = null) =
        Subject("s", "Calculus II", "MATH 102", 4, SubjectShape.Arch, midterm, final)

    @Test
    fun aMidtermOnlySubjectSaysWhatTheFinalNeedsAndDrawsTheScale() {
        val facts = heroFacts(subject(midterm = grade("2.50")))
        assertEquals("Needs ", facts.before)
        assertEquals("Midterm only · 4 units", facts.caption)
        assertNotNull(facts.scale)
    }

    @Test
    fun otherStandingsSayWhereTheSubjectIsWithoutAScale() {
        assertEquals("No grades yet", heroFacts(subject()).before)
        assertEquals("1.50", heroFacts(subject(grade("1.50"), grade("1.50"))).accent)
        assertNull(heroFacts(subject(grade("5.00"), grade("5.00"))).scale)
        assertNull(heroFacts(subject(grade("2.00"), PeriodGrade.Inc)).scale)
    }

    @Test
    fun theScaleRunsFromPassingToBest() {
        val scale = HeroScale(BigDecimal("2.50"), BigDecimal("2.00"))
        assertEquals(0.25f, scale.position(scale.midterm), 0.001f)
        assertEquals(0.5f, scale.position(scale.goal), 0.001f)
        assertEquals(0f, scale.position(BigDecimal("5.00")), 0.001f)
        assertEquals(1f, scale.position(BigDecimal("1.00")), 0.001f)
    }

    @Test
    fun upcomingTakesTheEarliestOpenItemOfEachKindAfterToday() {
        val today = LocalDate.of(2026, 12, 16)
        fun item(id: String, type: WorkType, days: Long, done: Boolean = false) =
            WorkItem(id, type, id, dueDate = today.plusDays(days), completedAt = if (done) java.time.Instant.EPOCH else null)
        val rows = upcoming(
            listOf(
                item("later quiz", WorkType.Quiz, 9), item("exam", WorkType.Exam, 5), item("past exam", WorkType.Exam, -1),
                item("done lab", WorkType.Deadline, 1, done = true), item("lab", WorkType.Deadline, 2),
            ),
            ZoneOffset.UTC, today.atTime(9, 0).toInstant(ZoneOffset.UTC),
        )
        assertEquals(listOf("exam", "lab", null), rows.map { it.item?.id })
        assertEquals(listOf(UpcomingKind.Exam, UpcomingKind.Due, UpcomingKind.Task), rows.map { it.kind })
    }

    @Test
    fun lateAndTodayLeadWithoutRepeating() {
        val today = LocalDate.of(2026, 12, 16)
        fun at(hour: Int) = today.atTime(hour, 0).toInstant(ZoneOffset.UTC)
        val rows = upcoming(
            listOf(
                WorkItem("due at 8", WorkType.Deadline, "a", dueAt = at(8)), WorkItem("old", WorkType.Task, "b", dueDate = today.minusDays(2)),
                WorkItem("due at 10", WorkType.Deadline, "c", dueAt = at(10)), WorkItem("tomorrow", WorkType.Task, "d", dueDate = today.plusDays(1)),
            ),
            ZoneOffset.UTC, at(9),
        )
        assertEquals(listOf("old" to 1, "due at 10" to 0, null to 0, null to 0, "tomorrow" to 0), rows.map { it.item?.id to it.more })
    }

    @Test
    fun initialsAreTwoLetters() {
        assertEquals("IM", initials("Information Management"))
        assertEquals("DS", initials("DSA"))
        assertEquals("C1", initials("Calculus 1"))
        assertEquals("?", initials("")) // and a name that is only emoji
    }
}
