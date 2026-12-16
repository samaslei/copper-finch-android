package com.akadi.studenthub.ui.screens.subjects

import com.akadi.studenthub.data.Subject
import com.akadi.studenthub.grading.PeriodGrade
import com.akadi.studenthub.grading.Weights
import com.akadi.studenthub.ui.shapes.SubjectShape
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

class SubjectBadgeTest {
    private fun g(v: String) = PeriodGrade.Value(BigDecimal(v))
    private fun subject(mid: PeriodGrade? = null, fin: PeriodGrade? = null, dropped: Boolean = false) =
        Subject("s1", "Physics", "PHYS 101", 4, SubjectShape.Sunny, mid, fin, Weights.DEFAULT, dropped)

    @Test
    fun badgeShowsTheSubjectsOwnGrade() {
        // Midterm only: the badge is the midterm, never the grade still needed on the final.
        assertEquals("2.50", subjectBadge(subject(g("2.50"))))
        assertEquals("—", subjectBadge(subject()))
        assertEquals("DRP", subjectBadge(subject(g("2.50"), dropped = true)))
    }
}
