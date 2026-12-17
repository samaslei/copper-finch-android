package com.akadi.studenthub.data

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import com.akadi.studenthub.grading.PeriodGrade
import com.akadi.studenthub.grading.TermKey
import java.time.LocalDate

/**
 * The records of whoever is using the app: the guest's, or the signed-in account's. Each lives
 * in its own space ([spaceOf]), so signing in never merges guest records into an account, and
 * signing out brings the guest's records back as they were.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SpaceRepository(
    private val userId: StateFlow<String?>,
    private val spaceOf: (String?) -> AkadiRepository,
    private val clearEverySpace: suspend () -> Unit,
) : AkadiRepository {
    private val now get() = spaceOf(userId.value)
    private fun <T> follow(pick: AkadiRepository.() -> Flow<T>): Flow<T> = userId.flatMapLatest { spaceOf(it).pick() }

    override val terms = follow { terms }
    override val workItems = follow { workItems }
    override val focusSessions = follow { focusSessions }
    override val scoreSheets = follow { scoreSheets }
    override val classTimes = follow { classTimes }

    override suspend fun saveWorkItem(id: String?, input: WorkInput) = now.saveWorkItem(id, input)
    override suspend fun setWorkDone(id: String, done: Boolean) = now.setWorkDone(id, done)
    override suspend fun deleteWorkItem(id: String) = now.deleteWorkItem(id)
    override suspend fun startFocus(mode: FocusMode, subjectId: String?, workSeconds: Int, breakSeconds: Int) = now.startFocus(mode, subjectId, workSeconds, breakSeconds)
    override suspend fun setFocusRunning(id: String, run: Boolean) = now.setFocusRunning(id, run)
    override suspend fun endFocus(id: String) = now.endFocus(id)
    override suspend fun saveScores(subjectId: String, sheet: ScoreSheet) = now.saveScores(subjectId, sheet)
    override suspend fun saveClassTime(id: String?, input: ClassInput) = now.saveClassTime(id, input)
    override suspend fun deleteClassTime(id: String) = now.deleteClassTime(id)
    override suspend fun createTerm(key: TermKey) = now.createTerm(key)
    override suspend fun addSubject(termId: String, subject: NewSubject) = now.addSubject(termId, subject)
    override suspend fun editSubject(id: String, change: (Subject) -> Subject) = now.editSubject(id, change)
    override suspend fun resolveInc(id: String, grade: PeriodGrade.Value) = now.resolveInc(id, grade)
    override suspend fun updateSubject(id: String, subject: NewSubject) = now.updateSubject(id, subject)
    override suspend fun deleteSubject(id: String) = now.deleteSubject(id)
    override suspend fun finishTerm(id: String) = now.finishTerm(id)
    override suspend fun setTermDates(id: String, startsOn: LocalDate?, endsOn: LocalDate?) = now.setTermDates(id, startsOn, endsOn)
    override suspend fun loadSample() = now.loadSample()

    /** Clear all data: every space on this phone, the guest's and each account's. */
    override suspend fun clearAll() = clearEverySpace()
}
