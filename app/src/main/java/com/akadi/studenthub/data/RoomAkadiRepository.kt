package com.akadi.studenthub.data

import androidx.room.withTransaction
import com.akadi.studenthub.data.local.AkadiDatabase
import com.akadi.studenthub.data.local.SubjectEntity
import com.akadi.studenthub.data.local.SubjectGradeEntity
import com.akadi.studenthub.data.local.SubjectWithGrades
import com.akadi.studenthub.data.local.TermEntity
import com.akadi.studenthub.data.local.gradeColumn
import com.akadi.studenthub.data.local.toGradeEntity
import com.akadi.studenthub.data.local.toSubject
import com.akadi.studenthub.data.local.toTerm
import com.akadi.studenthub.grading.PeriodGrade
import com.akadi.studenthub.grading.TermKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.util.UUID

/** Setup `PH_STANDARD_1_5` seeded by copper-finch-specs db-schema v1.0.0. */
const val PH_STANDARD_SETUP_UUID = "10000000-0000-4000-8000-000000000001"

class RoomAkadiRepository(
    private val db: AkadiDatabase,
    private val clock: () -> Instant = Instant::now,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) : AkadiRepository {

    private val dao = db.dao()

    override val terms: Flow<List<Term>> = dao.observeTerms().map { rows ->
        rows.map { it.toTerm() }.sortedByDescending { it.key }
    }

    private fun now() = clock().toString()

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
