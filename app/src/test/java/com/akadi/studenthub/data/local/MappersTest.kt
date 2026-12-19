package com.akadi.studenthub.data.local

import com.akadi.studenthub.data.Subject
import com.akadi.studenthub.data.SubjectState
import com.akadi.studenthub.grading.PeriodGrade
import com.akadi.studenthub.grading.Weights
import com.akadi.studenthub.ui.shapes.SubjectShape
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Rows must use the server's subject_grades columns the way the baseline (D5, D6) records. */
class MappersTest {
    private val now = "2026-12-10T08:00:00Z"
    private fun g(v: String) = PeriodGrade.Value(BigDecimal(v))
    private fun subject(mid: PeriodGrade? = null, fin: PeriodGrade? = null, dropped: Boolean = false, weights: Weights = Weights.DEFAULT) =
        Subject("s1", "Physics", "PHYS 101", 4, SubjectShape.Sunny, mid, fin, weights, dropped)

    private fun roundTrip(row: SubjectGradeEntity) = SubjectWithGrades(
        SubjectEntity("s1", "t1", "Physics", "PHYS 101", "4.00", 0, "Sunny", now, now),
        listOf(row),
    ).toSubject()

    @Test
    fun bothGradesMeansCompleted() {
        val row = subject(g("2.00"), g("1.75")).toGradeEntity(null, "g1", now)
        assertEquals(SubjectGradeEntity.COMPLETED, row.gradeStatus)
        assertEquals("2.00", row.midtermGrade)
        assertEquals("1.75", row.finalGrade)
        assertEquals("0.4000" to "0.6000", row.midtermWeight to row.finalWeight)
    }

    @Test
    fun midtermOnlyIsInProgress() {
        val row = subject(g("2.50")).toGradeEntity(null, "g1", now)
        assertEquals(SubjectGradeEntity.IN_PROGRESS, row.gradeStatus)
        assertNull(row.finalGrade)
        assertEquals(SubjectState.MidtermOnly, roundTrip(row).status)
    }

    @Test
    fun incFinalLeavesThatPeriodEmpty() {
        val row = subject(g("2.00"), PeriodGrade.Inc).toGradeEntity(null, "g1", now)
        assertEquals(SubjectGradeEntity.INC, row.gradeStatus)
        assertEquals(SubjectGradeEntity.PERIOD_FINAL, row.incPeriod)
        assertNull(row.finalGrade)
        assertNull(row.incResolvedGrade)
        assertEquals(PeriodGrade.Inc, roundTrip(row).final)
    }

    @Test
    fun resolvedIncReplacesOnlyItsPeriod() {
        // Shared vector: midterm 2.00, final INC resolved to 2.25, 50/50 -> 2.13.
        val inc = subject(g("2.00"), PeriodGrade.Inc, weights = Weights(BigDecimal(50), BigDecimal(50))).toGradeEntity(null, "g1", now)
        val resolved = inc.copy(incResolvedGrade = "2.25", incResolvedAt = now)
        val model = roundTrip(resolved)
        assertEquals(g("2.25"), model.final)
        assertEquals(0, BigDecimal("2.13").compareTo(model.result.finalGrade))

        // Later edits keep the INC history instead of rewriting it as a plain grade.
        val edited = model.copy(midterm = g("1.75")).toGradeEntity(resolved, "ignored", now)
        assertEquals(SubjectGradeEntity.INC, edited.gradeStatus)
        assertEquals("2.25", edited.incResolvedGrade)
        assertEquals("1.75", edited.midtermGrade)
        assertNull(edited.finalGrade)
        assertEquals("g1", edited.gradeUuid)
    }

    @Test
    fun droppedKeepsGradesAndStampsDrpAt() {
        val row = subject(g("2.25"), dropped = true).toGradeEntity(null, "g1", now)
        assertEquals(SubjectGradeEntity.DRP, row.gradeStatus)
        assertEquals(now, row.drpAt)
        assertEquals("2.25", row.midtermGrade)
        val undone = roundTrip(row).copy(dropped = false).toGradeEntity(row, "g2", "2026-12-11T00:00:00Z")
        assertEquals(SubjectGradeEntity.IN_PROGRESS, undone.gradeStatus)
        assertNull(undone.drpAt)
        assertEquals(now, undone.createdAt)
    }

    @Test
    fun droppingKeepsAnInc() {
        val inc = subject(g("2.00"), PeriodGrade.Inc).toGradeEntity(null, "g1", now)
        val dropped = roundTrip(inc).copy(dropped = true).toGradeEntity(inc, "x", now)
        assertEquals(SubjectState.Dropped, roundTrip(dropped).status)
        val undone = roundTrip(dropped).copy(dropped = false).toGradeEntity(dropped, "x", now)
        assertEquals(inc, undone)

        val resolved = inc.copy(incResolvedGrade = "2.25", incResolvedAt = now)
        val droppedResolved = roundTrip(resolved).copy(dropped = true).toGradeEntity(resolved, "x", now)
        assertEquals(resolved, roundTrip(droppedResolved).copy(dropped = false).toGradeEntity(droppedResolved, "x", now))
    }

    @Test
    fun customWeightsRoundTrip() {
        val row = subject(g("1.75"), g("1.50"), weights = Weights(BigDecimal(30), BigDecimal(70))).toGradeEntity(null, "g1", now)
        assertEquals("0.3000" to "0.7000", row.midtermWeight to row.finalWeight)
        assertEquals(0, BigDecimal(30).compareTo(roundTrip(row).weights.midterm))
    }

    @Test
    fun missingWeightsUseTheSetupDefault() {
        assertEquals(Weights.DEFAULT, weightsOf(null, null))
    }
}
