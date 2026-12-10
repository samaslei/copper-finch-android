package com.akadi.studenthub.grading

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import java.math.BigDecimal

/**
 * Runs the shared grading vectors through the Kotlin engine. subject_grades,
 * needed_grades and gwa_calculations are copies of copper-finch-specs
 * Testing/grading-vectors, which the API also runs; update them there first.
 * standing and term_ordering are app-only. The vectors assume INC lapsing is
 * switched on, so lapse is enabled here; the app default is covered in
 * [GradingEngineTest].
 */
class GradingVectorsTest {

    @Test
    fun subjectGrades() = eachVector("subject_grades.json") { v ->
        val lapse = IncLapse.Enabled(v.bool("has_later_term"))
        val result = GradingEngine.subjectGrade(
            midterm = period(v, "midterm"),
            final = period(v, "final"),
            weights = weights(v),
            passingGrade = v.dec("passing_grade")!!,
            lapse = lapse,
        )
        assertDec("final_grade", v.dec("expected_final_grade"), result.finalGrade)
        assertEquals("is_passing", v.boolOrNull("expected_is_passing"), result.isPassing)
        assertEquals("status", v.str("expected_status"), result.status.name.lowercase())
    }

    @Test
    fun neededGrades() = eachVector("needed_grades.json") { v ->
        val result = GradingEngine.neededFinalGrade(
            midterm = v.dec("midterm")!!,
            target = v.dec("target")!!,
            weights = weights(v),
            passingGrade = v.dec("passing_grade")!!,
        )
        assertDec("required_grade", v.dec("expected_required_grade"), result.releasable)
        assertEquals("status", v.str("expected_status"), result.status.name.lowercase())
    }

    @Test
    fun gwaCalculations() = eachVector("gwa_calculations.json") { v ->
        val subjects = v.getValue("subjects").jsonArray.map {
            val s = it.jsonObject
            GwaSubject(
                units = s.dec("units")!!,
                finalGrade = s.dec("final_grade"),
                isDropped = s.bool("is_dropped"),
                isIncPending = s.bool("is_inc_pending"),
            )
        }
        val result = GradingEngine.gwa(subjects)
        assertDec("gwa", v.dec("expected_gwa"), result.gwa)
        assertDec("total_units", v.dec("expected_total_units"), result.totalUnits)
        assertDec("graded_units", v.dec("expected_graded_units"), result.gradedUnits)
    }

    @Test
    fun standings() = eachVector("standing.json") { v ->
        val passing = v.dec("passing_grade") ?: GradingEngine.GRADE_3_00
        val standing = when {
            v.containsKey("current_grade") -> GradingEngine.standingFor(v.dec("current_grade")!!, passing)
            v.bool("has_inc") -> GradingEngine.standing(
                midterm = PeriodGrade.Inc,
                final = null,
                lapse = IncLapse.Enabled(v.bool("has_later_term")),
            )
            else -> GradingEngine.standing(
                midterm = period(v, "midterm"),
                final = period(v, "final"),
                weights = weights(v),
                passingGrade = passing,
            )
        }
        assertEquals("situation", v.str("situation"), situationOf(standing))
        assertEquals("resolve_allowed", v.bool("expected_resolve_allowed"), standing.resolveAllowed)
        v.str("expected_message")?.let { assertEquals("message", it, standing.message()) }
        when (standing) {
            is Standing.Passing -> {
                assertDec("next_milestone", v.dec("expected_next_milestone"), standing.nextMilestone)
                assertDec("gap_to_milestone", v.dec("expected_gap_to_milestone"), standing.gapToMilestone)
            }
            is Standing.Failing -> assertDec("gap_to_passing", v.dec("expected_gap_to_passing"), standing.gapToPassing)
            is Standing.MidtermOnly -> {
                assertEquals("needed_to_pass", v.str("expected_needed_to_pass"), standing.toPass.label())
                assertDec("next_milestone", v.dec("expected_next_milestone"), standing.nextMilestone)
                assertDec(
                    "needed_for_next_milestone",
                    v.dec("expected_needed_for_next_milestone"),
                    standing.neededForNextMilestone,
                )
            }
            else -> Unit
        }
    }

    @Test
    fun termOrdering() = eachVector("term_ordering.json") { v ->
        if (v.containsKey("term_a")) {
            val a = term(v.getValue("term_a").jsonObject)
            val b = term(v.getValue("term_b").jsonObject)
            assertEquals("b_is_later_than_a", v.bool("b_is_later_than_a"), GradingEngine.isLaterTerm(a, b))
        } else {
            val incTerm = term(v.getValue("inc_term").jsonObject)
            val all = v.getValue("all_terms").jsonArray.map {
                val t = it.jsonObject
                TermRef(term(t), isDeleted = t["deleted_at"] !is JsonNull)
            }
            assertEquals(
                "has_later_active_term",
                v.bool("expected_has_later_active_term"),
                GradingEngine.hasLaterActiveTerm(incTerm, all),
            )
        }
    }

    // --- helpers ---------------------------------------------------------

    private fun eachVector(file: String, check: (JsonObject) -> Unit) {
        val text = javaClass.getResource("/grading-vectors/$file")?.readText()
            ?: error("Missing vector file $file")
        val vectors = Json.parseToJsonElement(text) as JsonArray
        val failures = vectors.mapNotNull { element ->
            val v = element.jsonObject
            runCatching { check(v) }.exceptionOrNull()?.let { "${v.str("id")}: ${it.message}" }
        }
        if (failures.isNotEmpty()) fail("$file: ${failures.size} vector(s) failed\n" + failures.joinToString("\n"))
    }

    private fun situationOf(s: Standing) = when (s) {
        Standing.Ungraded -> "ungraded"
        Standing.IncCurrent -> "inc_current"
        Standing.IncLapsed -> "inc_lapsed"
        is Standing.Passing -> "passing"
        is Standing.Failing -> "failing"
        is Standing.MidtermOnly -> "midterm_only"
    }

    private fun period(v: JsonObject, key: String): PeriodGrade? = when {
        v.bool("${key}_is_inc") -> PeriodGrade.Inc
        else -> v.dec(key)?.let { PeriodGrade.Value(it) }
    }

    private fun weights(v: JsonObject) = Weights(v.dec("midterm_weight")!!, v.dec("final_weight")!!)

    private fun term(t: JsonObject): TermKey {
        val year = t.str("academic_year")!!.substringBefore("-").trim().toInt()
        val semester = when (t.str("semester")) {
            "1st" -> Semester.FIRST
            "2nd" -> Semester.SECOND
            "Midyear" -> Semester.MIDYEAR
            else -> error("Unknown semester ${t.str("semester")}")
        }
        return TermKey(year, semester)
    }

    private fun assertDec(field: String, expected: BigDecimal?, actual: BigDecimal?) {
        val same = if (expected == null || actual == null) expected == actual else expected.compareTo(actual) == 0
        if (!same) throw AssertionError("$field expected <$expected> but was <$actual>")
    }

    private fun JsonObject.prim(key: String): JsonElement? = this[key]?.takeUnless { it is JsonNull }
    private fun JsonObject.str(key: String): String? = prim(key)?.jsonPrimitive?.content
    private fun JsonObject.dec(key: String): BigDecimal? = str(key)?.let(::BigDecimal)
    private fun JsonObject.bool(key: String): Boolean = prim(key)?.jsonPrimitive?.boolean ?: false
    private fun JsonObject.boolOrNull(key: String): Boolean? = prim(key)?.jsonPrimitive?.boolean
}
