package com.akadi.studenthub.grading

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

/** App-specific behaviour not covered by the shared vectors. */
class GradingEngineTest {

    private fun d(s: String) = BigDecimal(s)

    @Test
    fun defaultWeightsAre40_60() {
        assertEquals(0, d("40").compareTo(Weights.DEFAULT.midterm))
        assertEquals(0, d("60").compareTo(Weights.DEFAULT.final))
        // 2.00 × 0.4 + 1.50 × 0.6 = 1.70
        val result = GradingEngine.subjectGrade(PeriodGrade.Value(d("2.00")), PeriodGrade.Value(d("1.50")))
        assertEquals(0, d("1.70").compareTo(result.finalGrade))
    }

    @Test
    fun incStaysPendingWhenLapseIsDisabled() {
        val result = GradingEngine.subjectGrade(PeriodGrade.Value(d("2.00")), PeriodGrade.Inc)
        assertEquals(SubjectStatus.PENDING_INC, result.status)
        assertNull(result.finalGrade)
        assertEquals(Standing.IncCurrent, GradingEngine.standing(PeriodGrade.Inc, null))
    }

    @Test
    fun incLapsesOnlyWhenEnabledAndLaterTermExists() {
        val noLaterTerm = GradingEngine.subjectGrade(PeriodGrade.Inc, null, lapse = IncLapse.Enabled(false))
        assertEquals(SubjectStatus.PENDING_INC, noLaterTerm.status)

        val lapsed = GradingEngine.subjectGrade(PeriodGrade.Inc, null, lapse = IncLapse.Enabled(true))
        assertEquals(SubjectStatus.LAPSED_INC, lapsed.status)
        assertEquals(0, d("5.00").compareTo(lapsed.finalGrade))
    }

    @Test(expected = IllegalArgumentException::class)
    fun weightsMustSumTo100() {
        Weights(d("50"), d("40"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun gradesOutsideTheScaleAreRejected() {
        PeriodGrade.Value(d("0.75"))
    }

    @Test
    fun neededGradeRoundsDownToAReleasableQuarter() {
        // Calculus II sample: midterm 2.50, 40/60, aiming for 2.25.
        val need = GradingEngine.neededFinalGrade(BigDecimal("2.50"), BigDecimal("2.25"))
        assertEquals(BigDecimal("2.09"), need.neededGrade)
        assertEquals(BigDecimal("2.00"), need.releasable)
        val st = GradingEngine.standing(PeriodGrade.Value(BigDecimal("2.50")), null) as Standing.MidtermOnly
        assertEquals(BigDecimal("2.00"), st.neededForNextMilestone)
        assertNull(GradingEngine.neededFinalGrade(BigDecimal("3.00"), BigDecimal("1.00")).releasable)
    }

    @Test
    fun neededGradeAllowsForRounding() {
        // 2.00*0.4 + 1.59*0.6 = 1.754, which rounds to 1.75: the exact need is 1.59, not 1.58.
        val need = GradingEngine.neededFinalGrade(BigDecimal("2.00"), BigDecimal("1.75"))
        assertEquals(BigDecimal("1.59"), need.neededGrade)
        assertEquals(BigDecimal("1.50"), need.releasable)
    }
}
