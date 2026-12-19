package com.akadi.studenthub.data

import java.time.LocalDate
import androidx.room.withTransaction
import com.akadi.studenthub.data.local.AkadiDatabase
import com.akadi.studenthub.data.local.SubjectEntity
import com.akadi.studenthub.data.local.SubjectGradeEntity
import com.akadi.studenthub.data.local.SubjectScoresEntity
import com.akadi.studenthub.data.local.SubjectWithGrades
import com.akadi.studenthub.data.local.TermEntity
import com.akadi.studenthub.data.local.WorkItemEntity
import com.akadi.studenthub.data.local.FocusSessionEntity
import com.akadi.studenthub.data.local.ClassTimeEntity
import com.akadi.studenthub.data.local.toClassTime
import com.akadi.studenthub.data.local.toFocusSession
import com.akadi.studenthub.data.local.toWorkItem
import com.akadi.studenthub.data.local.workStatus
import com.akadi.studenthub.data.local.gradeColumn
import com.akadi.studenthub.data.local.toGradeEntity
import com.akadi.studenthub.data.local.toSubject
import com.akadi.studenthub.data.local.toTerm
import com.akadi.studenthub.grading.PeriodGrade
import com.akadi.studenthub.grading.TermKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.ZoneId
import java.util.UUID

/** Setup `PH_STANDARD_1_5` seeded by copper-finch-specs db-schema v1.0.0. */
const val PH_STANDARD_SETUP_UUID = "10000000-0000-4000-8000-000000000001"

class RoomAkadiRepository(
    private val db: AkadiDatabase,
    private val clock: () -> Instant = Instant::now,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) : AkadiRepository {

    private val dao = db.dao()

    override val terms: Flow<List<Term>> = dao.observeTerms().map { rows ->
        rows.map { it.toTerm() }.sortedByDescending { it.key }
    }

    private fun now() = clock().toString()

    override val workItems: Flow<List<WorkItem>> = dao.observeWorkItems().map { rows ->
        rows.map { it.toWorkItem() }.sortedBy { it.dueInstant(zone()) }
    }

    override suspend fun saveWorkItem(id: String?, input: WorkInput): String {
        input.titleError()?.let { throw RecordRuleException(it) }
        val previous = id?.let { dao.workItem(it) ?: throw RecordRuleException("That item no longer exists.") }
        val dueAt = input.dueMinutes?.let { input.dueDate.atStartOfDay(zone()).plusMinutes(it.toLong()).toInstant() }
        val now = now()
        val uuid = previous?.workUuid ?: newId()
        val dueDate = if (dueAt == null) input.dueDate else null
        val endDate = input.endDate?.takeIf { !input.type.isEvent && it > input.dueDate }
        // only a to-do with a time has an end, and it stays within its day
        val length = input.lengthMinutes?.takeIf { input.type == WorkType.Task && input.dueMinutes != null && it > 0 && input.dueMinutes + it <= 24 * 60 }
        // An edit keeps "done" only if the item could have been done then (server check constraint).
        val completedAt = previous?.completedAt?.takeIf {
            WorkItem(uuid, input.type, input.title, dueDate = dueDate, dueAt = dueAt).canComplete(Instant.parse(it))
        }
        val done = completedAt != null
        dao.upsertWorkItem(
            WorkItemEntity(
                workUuid = uuid,
                subjectUuid = input.subjectId,
                itemType = input.type.column,
                title = input.title.trim(),
                dueDate = dueDate?.toString(),
                dueAt = dueAt?.toString(),
                status = workStatus(input.type, done),
                completedAt = completedAt,
                createdAt = previous?.createdAt ?: now,
                updatedAt = now,
                endDate = endDate?.toString(),
                lengthMinutes = length,
            ),
        )
        return uuid
    }

    override suspend fun setWorkDone(id: String, done: Boolean) {
        val row = dao.workItem(id) ?: throw RecordRuleException("That item no longer exists.")
        val item = row.toWorkItem()
        val now = clock()
        if (done && !item.canComplete(now)) throw RecordRuleException("You can tick this off once it starts.")
        dao.upsertWorkItem(
            row.copy(
                status = workStatus(item.type, done),
                completedAt = if (done) now.toString() else null,
                updatedAt = now.toString(),
            ),
        )
    }

    override val focusSessions: Flow<List<FocusSession>> =
        dao.observeFocusSessions().map { rows -> rows.map { it.toFocusSession() } }

    override suspend fun startFocus(mode: FocusMode, subjectId: String?, workSeconds: Int, breakSeconds: Int): String =
        db.withTransaction {
            dao.activeFocusSession()?.let { endFocus(it.sessionUuid) }
            val now = now()
            val pomodoro = mode == FocusMode.Pomodoro
            val id = newId()
            dao.upsertFocusSession(
                FocusSessionEntity(
                    sessionUuid = id,
                    subjectUuid = subjectId,
                    mode = mode.column,
                    state = "running",
                    currentPhase = if (pomodoro) FocusPhase.Work.column else null,
                    workSeconds = if (pomodoro) workSeconds else null,
                    breakSeconds = if (pomodoro) breakSeconds else null,
                    startedAt = now,
                    resumedAt = now,
                    createdAt = now,
                    updatedAt = now,
                ),
            )
            id
        }

    override suspend fun setFocusRunning(id: String, run: Boolean) {
        val row = dao.focusSession(id)?.takeIf { it.endedAt == null } ?: throw RecordRuleException("That session has ended.")
        val session = row.toFocusSession()
        if (session.running == run) return
        val now = clock()
        dao.upsertFocusSession(
            row.copy(
                state = if (run) "running" else "paused",
                elapsedSeconds = session.elapsed(now),
                resumedAt = if (run) now.toString() else null,
                pausedAt = if (run) null else now.toString(),
                currentPhase = row.currentPhase?.let { session.phase(now).column },
                updatedAt = now.toString(),
            ),
        )
    }

    override suspend fun endFocus(id: String) {
        val row = dao.focusSession(id)?.takeIf { it.endedAt == null } ?: return
        val now = clock()
        val session = row.toFocusSession()
        val elapsed = session.elapsed(now)
        dao.upsertFocusSession(
            row.copy(
                state = if (session.tooShortToLog(now)) "cancelled" else "ended",
                elapsedSeconds = elapsed,
                resumedAt = null,
                endedAt = now.toString(),
                updatedAt = now.toString(),
            ),
        )
    }

    override val scoreSheets: Flow<Map<String, ScoreSheet>> = dao.observeScores().map { rows ->
        rows.mapNotNull { row -> runCatching { ScoreSheet.fromJson(row.sheet) }.getOrNull()?.let { row.subjectUuid to it } }.toMap()
    }

    override suspend fun saveScores(subjectId: String, sheet: ScoreSheet) = db.withTransaction {
        editable(subjectId)
        dao.upsertScores(SubjectScoresEntity(subjectId, sheet.toJson(), now()))
    }

    override val classTimes: Flow<List<ClassTime>> = dao.observeClassTimes().map { rows ->
        rows.map { it.toClassTime() }.sortedBy { it.startMinute }
    }

    override suspend fun saveClassTime(id: String?, input: ClassInput): String = db.withTransaction {
        input.error()?.let { throw RecordRuleException(it) }
        editable(input.subjectId)
        val previous = id?.let { dao.classTime(it) ?: throw RecordRuleException("That class time no longer exists.") }
        val now = now()
        val uuid = previous?.classUuid ?: newId()
        dao.upsertClassTime(
            ClassTimeEntity(
                classUuid = uuid,
                subjectUuid = input.subjectId,
                days = input.days.toColumn(),
                startMinute = input.startMinute,
                lengthMinutes = input.lengthMinutes,
                room = input.room.trim().ifEmpty { null },
                remindMinutes = input.remindMinutes,
                createdAt = previous?.createdAt ?: now,
                updatedAt = now,
            ),
        )
        uuid
    }

    override suspend fun deleteClassTime(id: String) = dao.deleteClassTime(id, now())

    override suspend fun clearAll() = withContext(Dispatchers.IO) { db.clearAllTables() }

    override suspend fun deleteWorkItem(id: String) {
        val row = dao.workItem(id) ?: return
        val now = now()
        dao.upsertWorkItem(row.copy(archivedAt = now, updatedAt = now))
    }

    override suspend fun createTerm(key: TermKey): String {
        val existing = dao.liveTerms()
        if (existing.any { it.schoolYearStart == key.startYear && it.semester == key.semester.name }) {
            throw RecordRuleException("You already have ${key.label()}.")
        }
        val id = newId()
        val now = now()
        dao.insertCurrentTerm(newTerm(id, key, now), now)
        return id
    }

    override suspend fun addSubject(termId: String, subject: NewSubject): String {
        val errors = subject.validate()
        if (!errors.isEmpty) throw RecordRuleException(listOfNotNull(errors.name, errors.code, errors.units).first())
        val term = dao.term(termId) ?: throw RecordRuleException("That semester no longer exists.")
        if (term.state == TermEntity.STATE_ARCHIVED) throw RecordRuleException(ARCHIVED)
        val id = newId()
        val now = now()
        val entity = SubjectEntity(
            subjectUuid = id,
            termUuid = termId,
            name = subject.name.trim(),
            code = subject.code.trim().ifEmpty { null },
            units = subject.units.toBigDecimal().gradeColumn(),
            position = dao.nextPosition(termId),
            shape = subject.shape.name,
            createdAt = now,
            updatedAt = now,
        )
        val model = Subject(id, entity.name, subject.code.trim(), subject.units, subject.shape, weights = subject.weights)
        dao.insertSubjectWithGrade(entity, model.toGradeEntity(previous = null, gradeUuid = newId(), now = now))
        return id
    }

    override suspend fun editSubject(id: String, change: (Subject) -> Subject) = db.withTransaction {
        val row = editable(id)
        val updated = change(row.toSubject())
        // a grade row holds one INC, as on the server
        if (updated.midterm == PeriodGrade.Inc && updated.final == PeriodGrade.Inc) {
            throw RecordRuleException("This subject already has an INC. Clear or complete it first.")
        }
        dao.upsertGrade(updated.toGradeEntity(row.grade, newId(), now()))
    }

    /** Allowed in archived terms too: history stays locked except a documented INC resolution. */
    override suspend fun resolveInc(id: String, grade: PeriodGrade.Value) = db.withTransaction {
        val row = dao.subject(id) ?: throw RecordRuleException("That subject no longer exists.")
        val current = row.grade
        if (current?.gradeStatus != SubjectGradeEntity.INC) throw RecordRuleException("This subject has no INC to resolve.")
        val now = now()
        dao.upsertGrade(
            current.copy(incResolvedGrade = grade.grade.gradeColumn(), incResolvedAt = now, updatedAt = now),
        )
    }

    override suspend fun updateSubject(id: String, subject: NewSubject) = db.withTransaction {
        val errors = subject.validate()
        if (!errors.isEmpty) throw RecordRuleException(listOfNotNull(errors.name, errors.code, errors.units).first())
        val row = editable(id)
        val now = now()
        dao.updateSubject(id, subject.name.trim(), subject.code.trim().ifEmpty { null }, subject.units.toBigDecimal().gradeColumn(), subject.shape.name, now)
        dao.upsertGrade(row.toSubject().copy(weights = subject.weights).toGradeEntity(row.grade, newId(), now))
    }

    override suspend fun deleteSubject(id: String) = db.withTransaction {
        editable(id)
        val now = now()
        dao.deleteGrades(id, now)
        dao.deleteSubject(id, now)
    }

    override suspend fun finishTerm(id: String) {
        dao.term(id) ?: throw RecordRuleException("That semester no longer exists.")
        dao.archiveTerm(id, now())
    }

    override suspend fun setTermDates(id: String, startsOn: LocalDate?, endsOn: LocalDate?) {
        dao.term(id) ?: throw RecordRuleException("That semester no longer exists.")
        termDatesError(startsOn, endsOn)?.let { throw RecordRuleException(it) }
        dao.setTermDates(id, startsOn?.toString(), endsOn?.toString(), now())
    }

    override suspend fun loadSample() = db.withTransaction {
        val now = now()
        SampleData.terms.forEach { term ->
            if (dao.liveTerms().any { it.name == term.label }) return@forEach
            val termId = newId()
            if (term.isCurrent) dao.clearCurrent(now)
            dao.insertTerm(
                newTerm(termId, term.key, now).copy(
                    isCurrent = term.isCurrent,
                    state = if (term.archived) TermEntity.STATE_ARCHIVED else TermEntity.STATE_ACTIVE,
                ),
            )
            term.subjects.forEachIndexed { index, s ->
                val subjectId = newId()
                dao.insertSubjectWithGrade(
                    SubjectEntity(
                        subjectUuid = subjectId,
                        termUuid = termId,
                        name = s.name,
                        code = s.code.ifEmpty { null },
                        units = s.units.toBigDecimal().gradeColumn(),
                        position = index,
                        shape = s.shape.name,
                        createdAt = now,
                        updatedAt = now,
                    ),
                    s.copy(id = subjectId).toGradeEntity(previous = null, gradeUuid = newId(), now = now),
                )
            }
        }
    }

    private suspend fun editable(id: String): SubjectWithGrades {
        val row = dao.subject(id) ?: throw RecordRuleException("That subject no longer exists.")
        val term = dao.term(row.subject.termUuid)
        if (term == null || term.state == TermEntity.STATE_ARCHIVED) throw RecordRuleException(ARCHIVED)
        return row
    }

    private fun newTerm(id: String, key: TermKey, now: String) = TermEntity(
        termUuid = id,
        setupUuid = PH_STANDARD_SETUP_UUID,
        name = key.label(),
        schoolYearStart = key.startYear,
        semester = key.semester.name,
        createdAt = now,
        updatedAt = now,
    )

    private companion object {
        const val ARCHIVED = "This semester is archived, so its grades are locked."
    }
}
