package com.akadi.studenthub.data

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

    override suspend fun finishTerm(id: String) {
        check()
        store.update { terms -> terms.map { if (it.id == id) it.copy(archived = true, isCurrent = false) else it } }
    }

    private fun check() {
        if (failWrites) throw java.io.IOException("disk full")
    }
}
