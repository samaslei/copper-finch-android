package com.akadi.studenthub.data.sync

import com.akadi.studenthub.data.local.ClassTimeEntity
import com.akadi.studenthub.data.local.SubjectEntity
import com.akadi.studenthub.data.local.SubjectGradeEntity
import com.akadi.studenthub.data.local.TermEntity
import com.akadi.studenthub.data.local.WorkItemEntity
import com.akadi.studenthub.grading.Semester
import com.akadi.studenthub.ui.screens.profile.syncedAgo
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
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
    fun aDroppedSubjectKeepsItsIncThroughSync() {
        val row = SubjectGradeEntity("g", "s", SubjectGradeEntity.DRP, midtermGrade = "2.00", midtermWeight = "0.4000", finalWeight = "0.6000",
            incPeriod = SubjectGradeEntity.PERIOD_FINAL, drpAt = "2026-12-01T10:00:00Z", createdAt = "2026-12-01T10:00:00Z", updatedAt = "2026-12-01T10:00:00Z")
        assertEquals(row, GRADES.fromJson(GRADES.toJson(row), row))
        // another phone knows the period only once the INC has its grade
        assertNull(GRADES.fromJson(GRADES.toJson(row), null).incPeriod)
        val resolved = row.copy(incResolvedGrade = "2.25", incResolvedAt = "2026-12-01T10:00:00Z")
        assertEquals(resolved, GRADES.fromJson(GRADES.toJson(resolved), null))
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
    fun workItemEndDateAndLengthGoBothWays() {
        val todo = WorkItemEntity("w1", itemType = "task", title = "Study", dueAt = "2026-12-21T07:00:00Z", status = "pending",
            createdAt = "2026-12-01T10:00:00Z", updatedAt = "2026-12-01T10:00:00Z", endDate = "2026-12-23", lengthMinutes = 90)
        val sent = WORK_ITEMS.toJson(todo)
        assertEquals("2026-12-23", sent["end_date"]!!.jsonPrimitive.content)
        assertEquals(90, sent["length_minutes"]!!.jsonPrimitive.int)
        assertEquals(todo, WORK_ITEMS.fromJson(sent, null))
        val cleared = WORK_ITEMS.toJson(todo.copy(endDate = null, lengthMinutes = null))
        assertEquals(JsonNull, cleared["end_date"])
        // The server cleared them: null wins over this phone's values.
        assertEquals(todo.copy(endDate = null, lengthMinutes = null), WORK_ITEMS.fromJson(cleared, todo))
    }

    @Test
    fun workItemKeepsEndDateFromAServerWithoutTheColumn() {
        val todo = WorkItemEntity("w1", itemType = "task", title = "Study", dueAt = "2026-12-21T07:00:00Z", status = "pending",
            createdAt = "2026-12-01T10:00:00Z", updatedAt = "2026-12-01T10:00:00Z", endDate = "2026-12-23", lengthMinutes = 90)
        val old = JsonObject(WORK_ITEMS.toJson(todo) - "end_date" - "length_minutes")
        assertEquals(todo, WORK_ITEMS.fromJson(old, todo))
        assertNull(WORK_ITEMS.fromJson(old, null).endDate)
    }

    @Test
    fun classTimeDaysAreAJsonArray() {
        val c = ClassTimeEntity("c1", "s1", days = "1,3", startMinute = 540, lengthMinutes = 90, room = "LH 2", remindMinutes = 10,
            createdAt = "2026-12-01T10:00:00Z", updatedAt = "2026-12-01T10:00:00Z")
        val sent = CLASS_TIMES.toJson(c)
        assertEquals("[1,3]", sent["days"].toString())
        assertEquals(10, sent["remind_minutes"]!!.jsonPrimitive.int)
        assertEquals(JsonNull, sent["archived_at"])
        assertEquals(c, CLASS_TIMES.fromJson(sent, null))
    }

    @Test
    fun classTimeFromServerIsNormalised() {
        val server = json("""{"class_uuid":"c1","subject_uuid":"s1","days":[5,1,3],"start_minute":480,"length_minutes":60,
            "room":null,"remind_minutes":null,"created_at":"2026-12-01T10:00:00+00:00","updated_at":"2026-12-01T10:05:00+00:00",
            "archived_at":"2026-12-02T08:00:00+08:00"}""")
        val c = CLASS_TIMES.fromJson(server, null)
        assertEquals("1,3,5", c.days)
        assertNull(c.room)
        assertEquals(0, c.remindMinutes) // no reminder
        assertEquals("2026-12-02T00:00:00Z", c.archivedAt)
    }

    @Test
    fun classTimeWithoutAReminderSendsNull() {
        val c = ClassTimeEntity("c1", "s1", days = "2", startMinute = 600, lengthMinutes = 60, remindMinutes = 0,
            createdAt = "2026-12-01T10:00:00Z", updatedAt = "2026-12-01T10:00:00Z", archivedAt = "2026-12-03T10:00:00Z")
        val sent = CLASS_TIMES.toJson(c)
        assertEquals(JsonNull, sent["remind_minutes"])
        assertEquals(JsonNull, sent["room"])
        assertEquals("2026-12-03T10:00:00Z", sent["archived_at"]!!.jsonPrimitive.content)
        assertEquals(120, CLASS_TIMES.toJson(c.copy(remindMinutes = 1440))["remind_minutes"]!!.jsonPrimitive.int)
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
