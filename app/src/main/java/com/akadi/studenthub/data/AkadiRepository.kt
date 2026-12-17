package com.akadi.studenthub.data

import java.time.LocalDate
import com.akadi.studenthub.grading.PeriodGrade
import com.akadi.studenthub.grading.TermKey
import com.akadi.studenthub.grading.Weights
import com.akadi.studenthub.ui.shapes.SubjectShape
import kotlinx.coroutines.flow.Flow

/** What a student types to add a subject. Validated by [validate] before saving. */
data class NewSubject(
    val name: String,
    val code: String = "",
    val units: Int = 3,
    val shape: SubjectShape = SubjectShape.Cookie,
    val weights: Weights = Weights.DEFAULT,
)

/** Guest academic records. Every write stamps `updated_at` so rows can sync later. */
interface AkadiRepository {
    /** Live terms with their subjects, newest first. */
    val terms: Flow<List<Term>>

    /** Live tasks, deadlines, exams and quizzes. */
    val workItems: Flow<List<WorkItem>>

    /** Adds ([id] null) or updates a work item; returns its id. */
    suspend fun saveWorkItem(id: String?, input: WorkInput): String

    /** Ticks or unticks an item. Events refuse before they happen. */
    suspend fun setWorkDone(id: String, done: Boolean)

    /** Soft-deletes a work item. */
    suspend fun deleteWorkItem(id: String)

    /** Focus sessions, oldest first; at most one is active. */
    val focusSessions: Flow<List<FocusSession>>

    /** Starts a session, ending any active one first. Lengths are for Pomodoro only. */
    suspend fun startFocus(mode: FocusMode, subjectId: String?, workSeconds: Int, breakSeconds: Int): String

    /** Pauses ([run] false) or resumes a session. */
    suspend fun setFocusRunning(id: String, run: Boolean)

    /** Ends a session; one with under a minute of study time is cancelled instead, so it isn't logged. */
    suspend fun endFocus(id: String)

    /** Each subject's score tracker, by subject id; subjects without one are absent. */
    val scoreSheets: Flow<Map<String, ScoreSheet>>

    /** Saves a subject's score tracker. Refused in archived terms. */
    suspend fun saveScores(subjectId: String, sheet: ScoreSheet)

    /** Live weekly class times. Kept on this phone only until the server has a table for them. */
    val classTimes: Flow<List<ClassTime>>

    /** Adds ([id] null) or updates a class time; returns its id. Refused in archived terms. */
    suspend fun saveClassTime(id: String?, input: ClassInput): String

    /** Removes a class time. */
    suspend fun deleteClassTime(id: String)

    /** Deletes every record on this device. */
    suspend fun clearAll()

    /** Creates a term, makes it the current one, and returns its id. */
    suspend fun createTerm(key: TermKey): String

    /** Adds a subject at the end of [termId] and returns its id. */
    suspend fun addSubject(termId: String, subject: NewSubject): String

    /** Applies [change] to a subject in an active term. */
    suspend fun editSubject(id: String, change: (Subject) -> Subject)

    /** Records the released grade for a subject's INC period. */
    suspend fun resolveInc(id: String, grade: PeriodGrade.Value)

    /** Updates a subject's details and weights in an active term. */
    suspend fun updateSubject(id: String, subject: NewSubject)

    /** Soft-deletes a subject and its grade row (`archived_at`). */
    suspend fun deleteSubject(id: String)

    /** Archives a term: it stops being current and its grades lock (INC can still be resolved). */
    suspend fun finishTerm(id: String)

    /** Sets or clears a term's dates; allowed in finished terms too. */
    suspend fun setTermDates(id: String, startsOn: LocalDate?, endsOn: LocalDate?)

    /** Inserts the B3 sample semesters (debug builds only). */
    suspend fun loadSample()
}

/** Thrown for an edit the rules refuse; the message is safe to show. */
class RecordRuleException(message: String) : IllegalStateException(message)

object SubjectEdits {
    fun setMidterm(grade: PeriodGrade?): (Subject) -> Subject = { it.copy(midterm = grade) }
    fun setFinal(grade: PeriodGrade?): (Subject) -> Subject = { it.copy(final = grade) }
    fun setWeights(weights: Weights): (Subject) -> Subject = { it.copy(weights = weights) }
    fun setDropped(dropped: Boolean): (Subject) -> Subject = { it.copy(dropped = dropped) }
}
