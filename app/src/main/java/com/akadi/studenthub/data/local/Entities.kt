package com.akadi.studenthub.data.local

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

/*
 * On-device tables for guest data. Names, keys and columns mirror the server
 * tables in copper-finch-specs/Design/db-schema/v1.0.0.sql so a later sync can
 * push and pull rows unchanged. Decimals are stored as exact text ("2.50"),
 * timestamps as ISO-8601 UTC text. Columns marked LOCAL have no server column
 * yet (see copper-finch-specs/Development/android-baseline.md, D5, D11).
 */

@Entity(tableName = "terms")
data class TermEntity(
    @PrimaryKey @ColumnInfo(name = "term_uuid") val termUuid: String,
    @ColumnInfo(name = "setup_uuid") val setupUuid: String,
    val name: String,
    @ColumnInfo(name = "starts_on") val startsOn: String? = null,
    @ColumnInfo(name = "ends_on") val endsOn: String? = null,
    /** `active` or `archived` (a finished semester), as in the server check constraint. */
    val state: String = STATE_ACTIVE,
    @ColumnInfo(name = "is_current") val isCurrent: Boolean = false,
    /** LOCAL: first year of the school year, for ordering (2026 for 2026–27). */
    @ColumnInfo(name = "school_year_start") val schoolYearStart: Int? = null,
    /** LOCAL: FIRST, SECOND or MIDYEAR. */
    val semester: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: String,
    @ColumnInfo(name = "updated_at") val updatedAt: String,
    /** Soft delete. Not the same as a finished semester ([state]). */
    @ColumnInfo(name = "archived_at") val archivedAt: String? = null,
) {
    companion object {
        const val STATE_ACTIVE = "active"
        const val STATE_ARCHIVED = "archived"
    }
}

@Entity(
    tableName = "subjects",
    foreignKeys = [
        ForeignKey(
            entity = TermEntity::class,
            parentColumns = ["term_uuid"],
            childColumns = ["term_uuid"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("term_uuid")],
)
data class SubjectEntity(
    @PrimaryKey @ColumnInfo(name = "subject_uuid") val subjectUuid: String,
    @ColumnInfo(name = "term_uuid") val termUuid: String,
    val name: String,
    val code: String? = null,
    /** numeric(4,2) on the server, e.g. "3.00". */
    val units: String,
    val position: Int = 0,
    /** LOCAL: the subject's badge shape (SubjectShape name). */
    val shape: String,
    @ColumnInfo(name = "created_at") val createdAt: String,
    @ColumnInfo(name = "updated_at") val updatedAt: String,
    @ColumnInfo(name = "archived_at") val archivedAt: String? = null,
)

@Entity(
    tableName = "subject_grades",
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["subject_uuid"],
            childColumns = ["subject_uuid"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("subject_uuid")],
)
data class SubjectGradeEntity(
    @PrimaryKey @ColumnInfo(name = "grade_uuid") val gradeUuid: String,
    @ColumnInfo(name = "subject_uuid") val subjectUuid: String,
    /** `in_progress`, `completed`, `inc` or `drp`. */
    @ColumnInfo(name = "grade_status") val gradeStatus: String,
    @ColumnInfo(name = "midterm_grade") val midtermGrade: String? = null,
    @ColumnInfo(name = "final_grade") val finalGrade: String? = null,
    /** Fractions summing to 1 ("0.4000"), or both null for the setup default. */
    @ColumnInfo(name = "midterm_weight") val midtermWeight: String? = null,
    @ColumnInfo(name = "final_weight") val finalWeight: String? = null,
    /** LOCAL: which period is INC, `midterm` or `final`. */
    @ColumnInfo(name = "inc_period") val incPeriod: String? = null,
    @ColumnInfo(name = "inc_resolved_at") val incResolvedAt: String? = null,
    @ColumnInfo(name = "inc_resolved_grade") val incResolvedGrade: String? = null,
    @ColumnInfo(name = "drp_at") val drpAt: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: String,
    @ColumnInfo(name = "updated_at") val updatedAt: String,
    @ColumnInfo(name = "archived_at") val archivedAt: String? = null,
) {
    companion object {
        const val IN_PROGRESS = "in_progress"
        const val COMPLETED = "completed"
        const val INC = "inc"
        const val DRP = "drp"
        const val PERIOD_MIDTERM = "midterm"
        const val PERIOD_FINAL = "final"
    }
}

@Entity(tableName = "work_items", indices = [Index("subject_uuid")])
data class WorkItemEntity(
    @PrimaryKey @ColumnInfo(name = "work_uuid") val workUuid: String,
    @ColumnInfo(name = "subject_uuid") val subjectUuid: String? = null,
    /** `task`, `deadline`, `exam` or `quiz`. */
    @ColumnInfo(name = "item_type") val itemType: String,
    val title: String,
    val description: String? = null,
    /** ISO date ("2026-12-12") for date-only entries. */
    @ColumnInfo(name = "due_date") val dueDate: String? = null,
    @ColumnInfo(name = "due_at") val dueAt: String? = null,
    /** `pending` / `scheduled` (events), `completed` or `cancelled`. */
    val status: String,
    @ColumnInfo(name = "completed_at") val completedAt: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: String,
    @ColumnInfo(name = "updated_at") val updatedAt: String,
    @ColumnInfo(name = "archived_at") val archivedAt: String? = null,
    /** Last day (ISO date) of a to-do or assignment over several days in a row. */
    @ColumnInfo(name = "end_date") val endDate: String? = null,
    /** How long a timed to-do runs, in minutes; null means no end time set. */
    @ColumnInfo(name = "length_minutes") val lengthMinutes: Int? = null,
)

@Entity(tableName = "focus_sessions", indices = [Index("subject_uuid")])
data class FocusSessionEntity(
    @PrimaryKey @ColumnInfo(name = "session_uuid") val sessionUuid: String,
    @ColumnInfo(name = "subject_uuid") val subjectUuid: String? = null,
    /** `pomodoro` or `stopwatch`. */
    val mode: String,
    /** `running`, `paused`, `ended` or `cancelled`. */
    val state: String,
    @ColumnInfo(name = "current_phase") val currentPhase: String? = null,
    @ColumnInfo(name = "work_seconds") val workSeconds: Int? = null,
    @ColumnInfo(name = "break_seconds") val breakSeconds: Int? = null,
    /** Seconds banked before the last pause; the final total once ended. */
    @ColumnInfo(name = "elapsed_seconds") val elapsedSeconds: Long = 0,
    @ColumnInfo(name = "started_at") val startedAt: String,
    @ColumnInfo(name = "paused_at") val pausedAt: String? = null,
    @ColumnInfo(name = "ended_at") val endedAt: String? = null,
    /** Local only: when the clock last started running. */
    @ColumnInfo(name = "resumed_at") val resumedAt: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: String,
    @ColumnInfo(name = "updated_at") val updatedAt: String,
    @ColumnInfo(name = "archived_at") val archivedAt: String? = null,
)

/** LOCAL: a subject's score tracker as one JSON document (ScoreSheet). No server table yet. */
@Entity(
    tableName = "subject_scores",
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["subject_uuid"],
            childColumns = ["subject_uuid"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class SubjectScoresEntity(
    @PrimaryKey @ColumnInfo(name = "subject_uuid") val subjectUuid: String,
    val sheet: String,
    @ColumnInfo(name = "updated_at") val updatedAt: String,
)

/** A subject's weekly class meeting. Deleting one sets [archivedAt] so the delete syncs. */
@Entity(
    tableName = "class_times",
    indices = [Index("subject_uuid")],
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["subject_uuid"],
            childColumns = ["subject_uuid"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class ClassTimeEntity(
    @PrimaryKey @ColumnInfo(name = "class_uuid") val classUuid: String,
    @ColumnInfo(name = "subject_uuid") val subjectUuid: String,
    /** ISO day numbers, "1,3" for Monday and Wednesday. */
    val days: String,
    @ColumnInfo(name = "start_minute") val startMinute: Int,
    @ColumnInfo(name = "length_minutes") val lengthMinutes: Int,
    val room: String? = null,
    @ColumnInfo(name = "remind_minutes") val remindMinutes: Int,
    @ColumnInfo(name = "created_at") val createdAt: String,
    @ColumnInfo(name = "updated_at") val updatedAt: String,
    @ColumnInfo(name = "archived_at") val archivedAt: String? = null,
)

data class SubjectWithGrades(
    @Embedded val subject: SubjectEntity,
    @Relation(parentColumn = "subject_uuid", entityColumn = "subject_uuid")
    val grades: List<SubjectGradeEntity>,
) {
    /** One live grade row per subject, as the server's unique index requires. */
    val grade: SubjectGradeEntity? get() = grades.firstOrNull { it.archivedAt == null }
}

data class TermWithSubjects(
    @Embedded val term: TermEntity,
    @Relation(entity = SubjectEntity::class, parentColumn = "term_uuid", entityColumn = "term_uuid")
    val subjects: List<SubjectWithGrades>,
)
