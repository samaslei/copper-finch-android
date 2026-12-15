package com.akadi.studenthub.data

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScoresTest {
    private val scale = GradeScale.DEFAULT

    private fun grade(p: Double) = scale.grade(p).toPlainString()

    @Test
    fun categoryAverageIsTheMeanOfPercentsAndKeepsBonus() {
        val c = ScoreCategory("Quizzes", 15.0, listOf(Assessment(50.0, 61.0), Assessment(12.0, 10.0)))
        assertEquals((50.0 / 61 * 100 + 120.0) / 2, c.average!!, 1e-9)
        assertNull(ScoreCategory("Empty", 10.0).average)
    }

    @Test
    fun termWeightsCategoriesAndIgnoresEmptyOnes() {
        val term = ScoreTerm(
            listOf(
                ScoreCategory("Quizzes", 15.0, listOf(Assessment(80.0, 100.0))),
                ScoreCategory("Labs", 10.0, listOf(Assessment(9.0, 10.0))),
                ScoreCategory("Exams", 15.0),
            ),
        )
        assertEquals((80.0 * 15 + 90.0 * 10) / 25, term.percent!!, 1e-9)
        assertNull(ScoreSheet.DEFAULT_TERM.percent)
    }

    @Test
    fun overallUsesTermWeightsAndNeedsBothTerms() {
        fun term(p: Double) = ScoreTerm(listOf(ScoreCategory("All", 1.0, listOf(Assessment(p, 100.0)))))
        val sheet = ScoreSheet(midterm = term(80.0), finals = term(90.0))
        assertEquals(80.0 * 0.475 + 90.0 * 0.525, sheet.overallPercent!!, 1e-9)
        assertEquals("1.75", sheet.grade(sheet.overallPercent)!!.toPlainString())
        assertNull(sheet.copy(finals = ScoreSheet.DEFAULT_TERM).overallPercent)
    }

    @Test
    fun gradeTableBoundaries() {
        assertEquals("1.00", grade(120.0))
        assertEquals("1.00", grade(96.0))
        assertEquals("1.00", grade(95.999))
        assertEquals("1.25", grade(95.99))
        assertEquals("1.25", grade(91.0))
        assertEquals("2.75", grade(61.0))
        assertEquals("3.00", grade(60.0))
        assertEquals("5.00", grade(59.99))
        assertEquals("5.00", grade(0.0))
    }

    @Test
    fun editedScaleIsUsed() {
        val custom = GradeScale(listOf(GradeStep(75.0, BigDecimal("3.00")), GradeStep(90.0, BigDecimal("1.00"))), BigDecimal("5.00"))
        assertEquals("1.00", custom.grade(90.0).toPlainString())
        assertEquals("3.00", custom.grade(89.0).toPlainString())
        assertEquals("5.00", custom.grade(74.99).toPlainString())
    }

    @Test
    fun jsonRoundTrips() {
        val sheet = ScoreSheet(midtermWeight = 40.0, finalsWeight = 60.0).withTerm(
            ScorePeriod.Finals,
            ScoreTerm(listOf(ScoreCategory("Quizzes", 7.5, listOf(Assessment(50.0, 61.0))))),
        )
        assertEquals(sheet, ScoreSheet.fromJson(sheet.toJson()))
    }

    @Test
    fun parsesEntries() {
        assertEquals(Assessment(50.0, 61.0), parseAssessment("50", " 61 "))
        assertEquals(Assessment(12.0, 10.0), parseAssessment("12", "10"))
        assertNull(parseAssessment("5", "0"))
        assertNull(parseAssessment("-1", "10"))
        assertNull(parseAssessment("x", "10"))
        assertEquals("1.25", parseScaleGrade("1.25")!!.toPlainString())
        assertNull(parseScaleGrade("0.5"))
        assertNull(parseScaleGrade("6"))
    }
}
