package com.akadi.studenthub.data.sync

import com.akadi.studenthub.data.daysFromColumn
import com.akadi.studenthub.data.local.ClassTimeEntity
import com.akadi.studenthub.data.local.FocusSessionEntity
import com.akadi.studenthub.data.local.SubjectEntity
import com.akadi.studenthub.data.local.SubjectGradeEntity
import com.akadi.studenthub.data.local.TermEntity
import com.akadi.studenthub.data.local.WorkItemEntity
import com.akadi.studenthub.data.toColumn
import com.akadi.studenthub.grading.Semester
import com.akadi.studenthub.ui.shapes.SubjectShape
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.OffsetDateTime
import kotlin.math.absoluteValue

/*
 * Room rows <-> server rows for /api/sync. Only server columns are sent. Columns the server
 * doesn't have (marked LOCAL in Entities.kt) are kept from the local row, or derived for a row
 * this phone hasn't seen.
 */

/** ISO-8601 UTC as the app writes it (Instant.toString), whatever offset the server used. */
internal fun instant(value: String): Instant = OffsetDateTime.parse(value).toInstant()
internal fun normal(value: String?): String? = value?.let { instant(it).toString() }

private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.takeUnless { it is JsonNull }?.content
private fun JsonObject.need(key: String): String = str(key) ?: error("Missing $key")
private fun JsonObject.decimal(key: String, scale: Int): String? =
    str(key)?.let { BigDecimal(it).setScale(scale, RoundingMode.HALF_UP).toPlainString() }
private fun JsonObject.int(key: String): Int? = str(key)?.let { BigDecimal(it).toInt() }
private fun JsonObject.time(key: String): String? = normal(str(key))

private fun row(vararg pairs: Pair<String, Any?>) = buildJsonObject {
    pairs.forEach { (k, v) ->
        put(k, when (v) {
            null -> JsonNull
            is Boolean -> JsonPrimitive(v)
            is Number -> JsonPrimitive(v)
            is JsonArray -> v
            else -> JsonPrimitive(v.toString())
        })
    }
}

/** "1st Sem 2026–27" -> (2026, FIRST). Null for names the app didn't write. */
internal fun termKeyFromName(name: String): Pair<Int, Semester>? {
    val year = Regex("(\\d{4})").find(name)?.value?.toInt() ?: return null
    val semester = when {
        name.startsWith("1st") -> Semester.FIRST
        name.startsWith("2nd") -> Semester.SECOND
        name.startsWith("Midyear") -> Semester.MIDYEAR
        else -> return null
    }
    return year to semester
}

/** A stable shape for a subject first seen through sync. */
internal fun shapeFor(uuid: String) = SubjectShape.entries[uuid.hashCode().absoluteValue % SubjectShape.entries.size]

/** One synced table: its server name and key, and how its rows convert. */
internal class SyncTable<E : Any>(
    val name: String,
    val key: String,
    val id: (E) -> String,
    val updatedAt: (E) -> String,
    val toJson: (E) -> JsonObject,
    /** Builds the local row from a server row, keeping LOCAL columns from [existing]. */
    val fromJson: (JsonObject, existing: E?) -> E,
)

internal val TERMS = SyncTable<TermEntity>(
    "terms", "term_uuid", { it.termUuid }, { it.updatedAt },
    toJson = {
        row(
            "term_uuid" to it.termUuid, "setup_uuid" to it.setupUuid, "name" to it.name,
            "starts_on" to it.startsOn, "ends_on" to it.endsOn, "state" to it.state, "is_current" to it.isCurrent,
            "created_at" to it.createdAt, "updated_at" to it.updatedAt, "archived_at" to it.archivedAt,
        )
    },
    fromJson = { j, old ->
        val name = j.need("name")
        val key = termKeyFromName(name)
        TermEntity(
            termUuid = j.need("term_uuid"), setupUuid = j.need("setup_uuid"), name = name,
            startsOn = j.str("starts_on"), endsOn = j.str("ends_on"), state = j.need("state"),
            isCurrent = (j["is_current"] as? JsonPrimitive)?.booleanOrNull ?: false,
            schoolYearStart = old?.schoolYearStart ?: key?.first ?: j.str("starts_on")?.take(4)?.toIntOrNull(),
            semester = old?.semester ?: key?.second?.name,
            createdAt = j.time("created_at")!!, updatedAt = j.time("updated_at")!!, archivedAt = j.time("archived_at"),
        )
    },
)

internal val SUBJECTS = SyncTable<SubjectEntity>(
    "subjects", "subject_uuid", { it.subjectUuid }, { it.updatedAt },
    toJson = {
        row(
            "subject_uuid" to it.subjectUuid, "term_uuid" to it.termUuid, "name" to it.name, "code" to it.code,
            "units" to it.units, "position" to it.position,
            "created_at" to it.createdAt, "updated_at" to it.updatedAt, "archived_at" to it.archivedAt,
        )
    },
    fromJson = { j, old ->
        val id = j.need("subject_uuid")
        SubjectEntity(
            subjectUuid = id, termUuid = j.need("term_uuid"), name = j.need("name"), code = j.str("code"),
            units = j.decimal("units", 2)!!, position = j.int("position") ?: 0,
            shape = old?.shape ?: shapeFor(id).name,
            createdAt = j.time("created_at")!!, updatedAt = j.time("updated_at")!!, archivedAt = j.time("archived_at"),
        )
    },
)

internal val GRADES = SyncTable<SubjectGradeEntity>(
    "subject_grades", "grade_uuid", { it.gradeUuid }, { it.updatedAt },
    toJson = {
        row(
            "grade_uuid" to it.gradeUuid, "subject_uuid" to it.subjectUuid, "grade_status" to it.gradeStatus,
            "midterm_grade" to it.midtermGrade, "final_grade" to it.finalGrade,
            "midterm_weight" to it.midtermWeight, "final_weight" to it.finalWeight,
            "inc_resolved_at" to it.incResolvedAt, "inc_resolved_grade" to it.incResolvedGrade, "drp_at" to it.drpAt,
            "created_at" to it.createdAt, "updated_at" to it.updatedAt, "archived_at" to it.archivedAt,
        )
    },
    fromJson = { j, old ->
        val status = j.need("grade_status")
        val midterm = j.decimal("midterm_grade", 2)
        val final = j.decimal("final_grade", 2)
        SubjectGradeEntity(
            gradeUuid = j.need("grade_uuid"), subjectUuid = j.need("subject_uuid"), gradeStatus = status,
            midtermGrade = midterm, finalGrade = final,
            midtermWeight = j.decimal("midterm_weight", 4), finalWeight = j.decimal("final_weight", 4),
            // The INC period is the one without a grade (the server stores INC per subject).
            // A dropped subject keeps its INC: known here, or by its released grade on another phone.
            incPeriod = when {
                status == SubjectGradeEntity.DRP && j.str("inc_resolved_grade") == null ->
                    old?.incPeriod?.takeIf { (if (it == SubjectGradeEntity.PERIOD_MIDTERM) midterm else final) == null }
                status != SubjectGradeEntity.INC && status != SubjectGradeEntity.DRP -> null
                else -> old?.incPeriod ?: if (midterm == null) SubjectGradeEntity.PERIOD_MIDTERM else SubjectGradeEntity.PERIOD_FINAL
            },
            incResolvedAt = j.time("inc_resolved_at"), incResolvedGrade = j.decimal("inc_resolved_grade", 2),
            drpAt = j.time("drp_at"),
            createdAt = j.time("created_at")!!, updatedAt = j.time("updated_at")!!, archivedAt = j.time("archived_at"),
        )
    },
)

internal val WORK_ITEMS = SyncTable<WorkItemEntity>(
    "work_items", "work_uuid", { it.workUuid }, { it.updatedAt },
    toJson = {
        row(
            "work_uuid" to it.workUuid, "subject_uuid" to it.subjectUuid, "item_type" to it.itemType,
            "title" to it.title, "description" to it.description, "due_date" to it.dueDate, "due_at" to it.dueAt,
            "status" to it.status, "completed_at" to it.completedAt,
            "end_date" to it.endDate, "length_minutes" to it.lengthMinutes,
            "created_at" to it.createdAt, "updated_at" to it.updatedAt, "archived_at" to it.archivedAt,
        )
    },
    fromJson = { j, existing ->
        WorkItemEntity(
            workUuid = j.need("work_uuid"), subjectUuid = j.str("subject_uuid"), itemType = j.need("item_type"),
            title = j.need("title"), description = j.str("description"), dueDate = j.str("due_date"),
            dueAt = j.time("due_at"), status = j.need("status"), completedAt = j.time("completed_at"),
            createdAt = j.time("created_at")!!, updatedAt = j.time("updated_at")!!, archivedAt = j.time("archived_at"),
            // A server without these columns yet leaves them out; keep this phone's values then.
            endDate = if ("end_date" in j) j.str("end_date") else existing?.endDate,
            lengthMinutes = if ("length_minutes" in j) j.int("length_minutes") else existing?.lengthMinutes,
        )
    },
)

internal val FOCUS_SESSIONS = SyncTable<FocusSessionEntity>(
    "focus_sessions", "session_uuid", { it.sessionUuid }, { it.updatedAt },
    toJson = {
        row(
            "session_uuid" to it.sessionUuid, "subject_uuid" to it.subjectUuid, "mode" to it.mode, "state" to it.state,
            "current_phase" to it.currentPhase, "work_seconds" to it.workSeconds, "break_seconds" to it.breakSeconds,
            "elapsed_seconds" to it.elapsedSeconds, "started_at" to it.startedAt, "paused_at" to it.pausedAt,
            "ended_at" to it.endedAt, "created_at" to it.createdAt, "updated_at" to it.updatedAt, "archived_at" to it.archivedAt,
        )
    },
    fromJson = { j, old ->
        val state = j.need("state")
        val updated = j.time("updated_at")!!
        FocusSessionEntity(
            sessionUuid = j.need("session_uuid"), subjectUuid = j.str("subject_uuid"), mode = j.need("mode"), state = state,
            currentPhase = j.str("current_phase"), workSeconds = j.int("work_seconds"), breakSeconds = j.int("break_seconds"),
            elapsedSeconds = j.int("elapsed_seconds")?.toLong() ?: 0, startedAt = j.time("started_at")!!,
            pausedAt = j.time("paused_at"), endedAt = j.time("ended_at"),
            // Best guess for a session running on another phone: it last resumed at its last change.
            resumedAt = if (state == "running") old?.resumedAt ?: updated else null,
            createdAt = j.time("created_at")!!, updatedAt = updated, archivedAt = j.time("archived_at"),
        )
    },
)

/** The server's "no reminder" is null; this phone stores it as 0. */
internal val CLASS_TIMES = SyncTable<ClassTimeEntity>(
    "class_times", "class_uuid", { it.classUuid }, { it.updatedAt },
    toJson = {
        row(
            "class_uuid" to it.classUuid, "subject_uuid" to it.subjectUuid,
            "days" to JsonArray(daysFromColumn(it.days).sorted().map { d -> JsonPrimitive(d.value) }),
            "start_minute" to it.startMinute, "length_minutes" to it.lengthMinutes, "room" to it.room,
            "remind_minutes" to it.remindMinutes.takeIf { m -> m > 0 }?.coerceAtMost(SERVER_REMIND_MAX),
            "created_at" to it.createdAt, "updated_at" to it.updatedAt, "archived_at" to it.archivedAt,
        )
    },
    fromJson = { j, _ ->
        val days = daysFromColumn((j["days"] as JsonArray).joinToString(",") { it.jsonPrimitive.content })
        ClassTimeEntity(
            classUuid = j.need("class_uuid"), subjectUuid = j.need("subject_uuid"), days = days.toColumn(),
            startMinute = j.int("start_minute")!!, lengthMinutes = j.int("length_minutes")!!, room = j.str("room"),
            remindMinutes = j.int("remind_minutes") ?: 0,
            createdAt = j.time("created_at")!!, updatedAt = j.time("updated_at")!!, archivedAt = j.time("archived_at"),
        )
    },
)

/** The longest reminder the server takes; longer ones are sent as this. */
private const val SERVER_REMIND_MAX = 120
