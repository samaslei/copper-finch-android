package com.akadi.studenthub.data

import com.akadi.studenthub.grading.PeriodGrade
import com.akadi.studenthub.grading.Semester
import com.akadi.studenthub.grading.TermKey
import com.akadi.studenthub.ui.shapes.SubjectShape
import java.math.BigDecimal

/**
 * Guest sample data matching the approved B3 mockup. Replaced by the
 * on-device database once it lands.
 */
object SampleData {
    private fun g(value: String) = PeriodGrade.Value(BigDecimal(value))

    /** A finished subject recorded with the same midterm and final grade. */
    private fun done(id: String, name: String, code: String, units: Int, shape: SubjectShape, grade: String) =
        Subject(id, name, code, units, shape, midterm = g(grade), final = g(grade))

    val terms: List<Term> = listOf(
        Term(
            key = TermKey(2026, Semester.FIRST),
            label = "1st Sem 2026–27",
            archived = false,
            subjects = listOf(
                Subject("ds", "Data Structures", "CS 211", 3, SubjectShape.Cookie, g("1.75"), g("1.50")),
                Subject("calc2", "Calculus II", "MATH 102", 4, SubjectShape.Arch, g("2.50")),
                Subject("pc", "Purposive Communication", "GE 5", 3, SubjectShape.Clover, g("2.00"), g("2.25")),
                Subject("phys", "Physics for Engineers", "PHYS 101", 4, SubjectShape.Sunny, g("2.00"), PeriodGrade.Inc),
                Subject("art", "Art Appreciation", "GE 6", 3, SubjectShape.Pill, g("2.25"), dropped = true),
            ),
        ),
        Term(
            key = TermKey(2025, Semester.SECOND),
            label = "2nd Sem 2025–26",
            archived = true,
            subjects = listOf(
                done("prog2", "Programming 2", "CS 112", 3, SubjectShape.Flower, "1.25"),
                done("discrete", "Discrete Mathematics", "MATH 104", 3, SubjectShape.Cookie, "1.75"),
                done("rph", "Readings in PH History", "GE 3", 3, SubjectShape.Clover, "2.00"),
                done("stats", "Statistics", "MATH 105", 3, SubjectShape.Pill, "1.50"),
            ),
        ),
        Term(
            key = TermKey(2025, Semester.FIRST),
            label = "1st Sem 2025–26",
            archived = true,
            subjects = listOf(
                done("prog1", "Programming 1", "CS 111", 3, SubjectShape.Flower, "1.50"),
                done("calc1", "Calculus I", "MATH 101", 4, SubjectShape.Arch, "1.75"),
                done("uts", "Understanding the Self", "GE 1", 3, SubjectShape.Clover, "1.75"),
                done("mmw", "Math in the Modern World", "GE 2", 3, SubjectShape.Sunny, "2.25"),
            ),
        ),
    )
}
