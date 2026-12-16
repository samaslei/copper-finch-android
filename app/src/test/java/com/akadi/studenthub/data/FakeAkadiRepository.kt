package com.akadi.studenthub.data

import java.time.LocalDate
import com.akadi.studenthub.grading.PeriodGrade
import com.akadi.studenthub.grading.TermKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** In-memory repository with the same refusal rules as the Room one, for JVM tests. */
class FakeAkadiRepository(initial: List<Term> = SampleData.terms) : AkadiRepository {
    private val store = MutableStateFlow(initial)
    override val terms: StateFlow<List<Term>> = store
    var failWrites = false
    val work = MutableStateFlow<List<WorkItem>>(emptyList())
    override val workItems: StateFlow<List<WorkItem>> = work
    var now: java.time.Instant = java.time.Instant.parse("2026-12-10T00:00:00Z")

    override suspend fun saveWorkItem(id: String?, input: WorkInput): String {
        check()
        input.titleError()?.let { throw RecordRuleException(it) }
        val itemId = id ?: "work-${nextId++}"
        val item = WorkItem(itemId, input.type, input.title.trim(), input.subjectId, dueDate = input.dueDate)
        work.update { list -> list.filter { it.id != itemId } + item }
        return itemId
    }

    override suspend fun setWorkDone(id: String, done: Boolean) {
        check()
        val item = work.value.first { it.id == id }
        if (done && !item.canComplete(now)) throw RecordRuleException("You can tick this off once it starts.")
        work.update { list -> list.map { if (it.id == id) it.copy(completedAt = if (done) now else null) else it } }
    }

    val focus = MutableStateFlow<List<FocusSession>>(emptyList())
    override val focusSessions: StateFlow<List<FocusSession>> = focus

    override suspend fun startFocus(mode: FocusMode, subjectId: String?, workSeconds: Int, breakSeconds: Int): String {
        check()
        focus.value.filter { it.active }.forEach { endFocus(it.id) }
        val id = "focus-${nextId++}"
        focus.update { it + FocusSession(id, mode, subjectId, workSeconds, breakSeconds, 0, now, now) }
        return id
    }

    override suspend fun setFocusRunning(id: String, run: Boolean) = focus.update { list ->
        list.map { if (it.id == id) it.copy(bankedSeconds = it.elapsed(now), resumedAt = if (run) now else null) else it }
    }

    override suspend fun endFocus(id: String) = focus.update { list ->
        list.map { if (it.id == id) it.copy(bankedSeconds = it.elapsed(now), resumedAt = null, endedAt = now) else it }
    }

    val scores = MutableStateFlow<Map<String, ScoreSheet>>(emptyMap())
    override val scoreSheets: StateFlow<Map<String, ScoreSheet>> = scores

    override suspend fun saveScores(subjectId: String, sheet: ScoreSheet) {
        check()
        scores.update { it + (subjectId to sheet) }
    }

    val classes = MutableStateFlow<List<ClassTime>>(emptyList())
    override val classTimes: StateFlow<List<ClassTime>> = classes

    override suspend fun saveClassTime(id: String?, input: ClassInput): String {
        check()
        input.error()?.let { throw RecordRuleException(it) }
        val classId = id ?: "class-${nextId++}"
        classes.update { list -> list.filter { it.id != classId } + input.toClassTime(classId) }
        return classId
    }

    override suspend fun deleteClassTime(id: String) = classes.update { list -> list.filter { it.id != id } }

    override suspend fun clearAll() {
        store.value = emptyList()
        work.value = emptyList()
        focus.value = emptyList()
        classes.value = emptyList()
    }

    override suspend fun deleteWorkItem(id: String) = work.update { list -> list.filter { it.id != id } }
    private var nextId = 0

    override suspend fun createTerm(key: TermKey): String {
        check()
        if (store.value.any { it.key == key }) throw RecordRuleException("You already have ${key.label()}.")
        val id = "term-${nextId++}"
        store.update { terms -> listOf(Term(id, key, key.label(), emptyList(), archived = false, isCurrent = true)) + terms.map { it.copy(isCurrent = false) } }
        return id
    }

    override suspend fun addSubject(termId: String, subject: NewSubject): String {
        check()
        val id = "subject-${nextId++}"
        val model = Subject(id, subject.name.trim(), subject.code.trim(), subject.units, subject.shape, weights = subject.weights)
        store.update { terms -> terms.map { if (it.id == termId) it.copy(subjects = it.subjects + model) else it } }
        return id
    }

    override suspend fun editSubject(id: String, change: (Subject) -> Subject) {
        check()
        val term = store.value.first { t -> t.subjects.any { it.id == id } }
        if (term.archived) throw RecordRuleException("This semester is archived, so its grades are locked.")
        store.update { terms -> terms.map { t -> t.copy(subjects = t.subjects.map { if (it.id == id) change(it) else it }) } }
    }

    override suspend fun resolveInc(id: String, grade: PeriodGrade.Value) = editSubject(id) {
        it.copy(
            midterm = if (it.midterm == PeriodGrade.Inc) grade else it.midterm,
            final = if (it.final == PeriodGrade.Inc) grade else it.final,
        )
    }

    override suspend fun loadSample() = store.update { SampleData.terms }

    override suspend fun updateSubject(id: String, subject: NewSubject) = editSubject(id) {
        it.copy(name = subject.name.trim(), code = subject.code.trim(), units = subject.units, shape = subject.shape, weights = subject.weights)
    }

    override suspend fun deleteSubject(id: String) {
        editSubject(id) { it }
        store.update { terms -> terms.map { t -> t.copy(subjects = t.subjects.filter { it.id != id }) } }
    }

    override suspend fun setTermDates(id: String, startsOn: LocalDate?, endsOn: LocalDate?) {
        check()
        termDatesError(startsOn, endsOn)?.let { throw RecordRuleException(it) }
        store.update { terms -> terms.map { if (it.id == id) it.copy(startsOn = startsOn, endsOn = endsOn) else it } }
    }

    override suspend fun finishTerm(id: String) {
        check()
        store.update { terms -> terms.map { if (it.id == id) it.copy(archived = true, isCurrent = false) else it } }
    }

    private fun check() {
        if (failWrites) throw java.io.IOException("disk full")
    }
}
