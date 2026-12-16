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
    fun upcomingTakesTheEarliestOpenItemOfEachKind() {
        val today = LocalDate.of(2026, 12, 16)
        fun item(id: String, type: WorkType, days: Long, done: Boolean = false) =
            WorkItem(id, type, id, dueDate = today.plusDays(days), completedAt = if (done) java.time.Instant.EPOCH else null)
        val rows = upcoming(
            listOf(
                item("later quiz", WorkType.Quiz, 9), item("exam", WorkType.Exam, 5), item("past exam", WorkType.Exam, -1),
                item("done lab", WorkType.Deadline, 1, done = true), item("lab", WorkType.Deadline, 2),
            ),
            ZoneOffset.UTC, today,
        )
        assertEquals(listOf("exam", "lab", null), rows.map { it.second?.id })
        assertEquals(UpcomingKind.entries, rows.map { it.first })
    }
}
