package com.akadi.studenthub.ui.screens.subjects

import com.akadi.studenthub.data.Subject
import com.akadi.studenthub.grading.PeriodGrade
import com.akadi.studenthub.ui.shapes.SubjectShape
import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

class SubjectGroupsTest {
    private fun g(v: String) = PeriodGrade.Value(BigDecimal(v))
    private fun subject(id: String, mid: PeriodGrade? = null, fin: PeriodGrade? = null, dropped: Boolean = false) =
        Subject(id, id, "", 3, SubjectShape.Cookie, midterm = mid, final = fin, dropped = dropped)

    @Test
    fun groupsInOrderAndLeavesOutDroppedAndEmptyGroups() {
        val groups = subjectGroups(
            listOf(
                subject("passed", g("1.50"), g("1.75")),
                subject("midterm", g("2.50")),
                subject("inc", PeriodGrade.Inc),
                subject("failing", g("5.00"), g("5.00")),
                subject("new"),
                subject("dropped", g("2.00"), dropped = true),
            ),
        )
        assertEquals(
            listOf(
                "To watch" to listOf("midterm", "inc", "failing"),
                "Passing" to listOf("passed"),
                "No grades yet" to listOf("new"),
            ),
            groups.map { (title, list) -> title to list.map { it.id } },
        )
    }

    @Test
    fun emptyTermHasNoGroups() {
        assertEquals(emptyList<Pair<String, List<Subject>>>(), subjectGroups(emptyList()))
    }
}
