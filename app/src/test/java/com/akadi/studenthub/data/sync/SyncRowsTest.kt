package com.akadi.studenthub.data.sync

import com.akadi.studenthub.data.local.SubjectEntity
import com.akadi.studenthub.data.local.SubjectGradeEntity
import com.akadi.studenthub.data.local.TermEntity
import com.akadi.studenthub.grading.Semester
import com.akadi.studenthub.ui.screens.profile.syncedAgo
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class SyncRowsTest {
    private fun json(s: String) = Json.parseToJsonElement(s).jsonObject

    @Test
    fun termNamesTheAppWritesGiveBackTheirKey() {
        assertEquals(2026 to Semester.FIRST, termKeyFromName("1st Sem 2026–27"))
        assertEquals(2025 to Semester.MIDYEAR, termKeyFromName("Midyear 2025–26"))
        assertNull(termKeyFromName("First semester"))
    }

    @Test
    fun serverRowsAreNormalisedAndLocalColumnsKept() {
        val server = json("""{"subject_uuid":"s1","term_uuid":"t1","name":"Calc","code":null,"units":3,"position":2,
            "created_at":"2026-12-01T10:00:00+00:00","updated_at":"2026-12-01T10:05:00.5+00:00","archived_at":null}""")
        val kept = SUBJECTS.fromJson(server, SubjectEntity("s1", "t1", "Old", units = "3.00", shape = "Clover", createdAt = "x", updatedAt = "x"))
        assertEquals("3.00", kept.units)
        assertEquals("Clover", kept.shape)
        assertEquals("2026-12-01T10:05:00.500Z", kept.updatedAt)
        val fresh = SUBJECTS.fromJson(server, null)
        assertEquals(shapeFor("s1").name, fresh.shape)
    }

    @Test
    fun incPeriodIsTheOneWithoutAGrade() {
        fun grade(midterm: String?, final: String?) = GRADES.fromJson(json("""{"grade_uuid":"g","subject_uuid":"s",
            "grade_status":"inc","midterm_grade":$midterm,"final_grade":$final,"midterm_weight":"0.4","final_weight":"0.6",
            "created_at":"2026-12-01T10:00:00Z","updated_at":"2026-12-01T10:00:00Z"}"""), null)
        assertEquals(SubjectGradeEntity.PERIOD_FINAL, grade("2.00", null).incPeriod)
        assertEquals(SubjectGradeEntity.PERIOD_MIDTERM, grade(null, "1.75").incPeriod)
        assertEquals("0.4000", grade(null, null).midtermWeight)
    }

    @Test
    fun onlyServerColumnsArePushed() {
        val term = TermEntity("t1", "setup", "1st Sem 2026–27", schoolYearStart = 2026, semester = "FIRST",
            createdAt = "2026-12-01T10:00:00Z", updatedAt = "2026-12-01T10:00:00Z")
        val sent = TERMS.toJson(term)
        assertTrue("school_year_start" !in sent && "semester" !in sent)
        assertEquals(term, TERMS.fromJson(sent, null))
    }

    @Test
    fun syncedAgoReadsNaturally() {
        val now = Instant.parse("2026-12-10T12:00:00Z")
        assertEquals("just now", syncedAgo("2026-12-10T11:59:30Z", now))
        assertEquals("5 min ago", syncedAgo("2026-12-10T11:55:00Z", now))
        assertEquals("3 h ago", syncedAgo("2026-12-10T09:00:00Z", now))
        assertEquals("2026-12-08", syncedAgo("2026-12-08T09:00:00Z", now))
    }
}
