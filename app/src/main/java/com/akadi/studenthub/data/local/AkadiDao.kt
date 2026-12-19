package com.akadi.studenthub.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface AkadiDao {

    /** Every live term with its subjects and grade rows; emits again on any change. */
    @Transaction
    @Query("SELECT * FROM terms WHERE archived_at IS NULL")
    fun observeTerms(): Flow<List<TermWithSubjects>>

    @Query("SELECT * FROM terms WHERE archived_at IS NULL")
    suspend fun liveTerms(): List<TermEntity>

    @Query("SELECT * FROM terms WHERE term_uuid = :termUuid")
    suspend fun term(termUuid: String): TermEntity?

    @Transaction
    @Query("SELECT * FROM subjects WHERE subject_uuid = :subjectUuid AND archived_at IS NULL")
    suspend fun subject(subjectUuid: String): SubjectWithGrades?

    @Query("SELECT COALESCE(MAX(position) + 1, 0) FROM subjects WHERE term_uuid = :termUuid")
    suspend fun nextPosition(termUuid: String): Int

    @Query("UPDATE terms SET is_current = 0, updated_at = :now WHERE is_current = 1")
    suspend fun clearCurrent(now: String)

    @Query("UPDATE terms SET starts_on = :startsOn, ends_on = :endsOn, updated_at = :now WHERE term_uuid = :termUuid")
    suspend fun setTermDates(termUuid: String, startsOn: String?, endsOn: String?, now: String)

    @Query("UPDATE terms SET state = 'archived', is_current = 0, updated_at = :now WHERE term_uuid = :termUuid")
    suspend fun archiveTerm(termUuid: String, now: String)

    @Query("UPDATE subjects SET name = :name, code = :code, units = :units, shape = :shape, updated_at = :now WHERE subject_uuid = :id")
    suspend fun updateSubject(id: String, name: String, code: String?, units: String, shape: String, now: String)

    @Query("UPDATE subjects SET archived_at = :now, updated_at = :now WHERE subject_uuid = :id")
    suspend fun deleteSubject(id: String, now: String)

    @Query("UPDATE subject_grades SET archived_at = :now, updated_at = :now WHERE subject_uuid = :id AND archived_at IS NULL")
    suspend fun deleteGrades(id: String, now: String)

    @Query("SELECT * FROM work_items WHERE archived_at IS NULL")
    fun observeWorkItems(): Flow<List<WorkItemEntity>>

    @Query("SELECT * FROM work_items WHERE work_uuid = :id AND archived_at IS NULL")
    suspend fun workItem(id: String): WorkItemEntity?

    @Upsert
    suspend fun upsertWorkItem(item: WorkItemEntity)

    @Query("SELECT * FROM focus_sessions WHERE archived_at IS NULL AND state != 'cancelled' ORDER BY started_at")
    fun observeFocusSessions(): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions WHERE session_uuid = :id")
    suspend fun focusSession(id: String): FocusSessionEntity?

    @Query("SELECT * FROM focus_sessions WHERE state IN ('running', 'paused') AND archived_at IS NULL LIMIT 1")
    suspend fun activeFocusSession(): FocusSessionEntity?

    @Upsert
    suspend fun upsertFocusSession(session: FocusSessionEntity)

    @Query("SELECT * FROM subject_scores")
    fun observeScores(): Flow<List<SubjectScoresEntity>>

    @Upsert
    suspend fun upsertScores(row: SubjectScoresEntity)

    @Query("SELECT * FROM class_times WHERE archived_at IS NULL")
    fun observeClassTimes(): Flow<List<ClassTimeEntity>>

    @Query("SELECT * FROM class_times WHERE class_uuid = :id AND archived_at IS NULL")
    suspend fun classTime(id: String): ClassTimeEntity?

    @Upsert
    suspend fun upsertClassTime(row: ClassTimeEntity)

    @Query("UPDATE class_times SET archived_at = :now, updated_at = :now WHERE class_uuid = :id AND archived_at IS NULL")
    suspend fun deleteClassTime(id: String, now: String)

    @Insert
    suspend fun insertTerm(term: TermEntity)

    @Insert
    suspend fun insertSubject(subject: SubjectEntity)

    @Upsert
    suspend fun upsertGrade(grade: SubjectGradeEntity)

    @Transaction
    suspend fun insertCurrentTerm(term: TermEntity, now: String) {
        clearCurrent(now)
        insertTerm(term.copy(isCurrent = true))
    }

    @Transaction
    suspend fun insertSubjectWithGrade(subject: SubjectEntity, grade: SubjectGradeEntity) {
        insertSubject(subject)
        upsertGrade(grade)
    }

    // --- sync: every row, archived included ---

    @Query("SELECT * FROM subjects WHERE subject_uuid = :id")
    suspend fun anySubject(id: String): SubjectEntity?

    @Query("SELECT * FROM subject_grades WHERE grade_uuid = :id")
    suspend fun anyGrade(id: String): SubjectGradeEntity?

    @Query("SELECT * FROM work_items WHERE work_uuid = :id")
    suspend fun anyWorkItem(id: String): WorkItemEntity?

    @Query("SELECT * FROM class_times WHERE class_uuid = :id")
    suspend fun anyClassTime(id: String): ClassTimeEntity?

    @Query("SELECT * FROM terms")
    suspend fun allTerms(): List<TermEntity>

    @Query("SELECT * FROM subjects")
    suspend fun allSubjects(): List<SubjectEntity>

    @Query("SELECT * FROM subject_grades")
    suspend fun allGrades(): List<SubjectGradeEntity>

    @Query("SELECT * FROM work_items")
    suspend fun allWorkItems(): List<WorkItemEntity>

    @Query("SELECT * FROM focus_sessions")
    suspend fun allFocusSessions(): List<FocusSessionEntity>

    @Query("SELECT * FROM class_times")
    suspend fun allClassTimes(): List<ClassTimeEntity>

    @Upsert
    suspend fun upsertTerm(term: TermEntity)

    @Upsert
    suspend fun upsertSubject(subject: SubjectEntity)
}
