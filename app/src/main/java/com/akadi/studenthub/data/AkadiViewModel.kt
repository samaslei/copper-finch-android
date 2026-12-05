package com.akadi.studenthub.data

import androidx.lifecycle.ViewModel
import com.akadi.studenthub.grading.PeriodGrade
import com.akadi.studenthub.grading.Weights
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class AkadiState(val terms: List<Term>) {
    /** The term being worked on: the first one not archived. */
    val current: Term get() = terms.first { !it.archived }

    fun subject(id: String): Subject? = current.subjects.firstOrNull { it.id == id }
}

/**
 * In-memory guest store for the app session. Grade math stays in
 * GradingEngine; this only records what the student entered.
 */
class AkadiViewModel : ViewModel() {
    private val _state = MutableStateFlow(AkadiState(SampleData.terms))
    val state: StateFlow<AkadiState> = _state.asStateFlow()

    fun setMidterm(id: String, grade: PeriodGrade?) = edit(id) { it.copy(midterm = grade) }

    fun setFinal(id: String, grade: PeriodGrade?) = edit(id) { it.copy(final = grade) }

    /** Replaces whichever period is INC with the released completion grade. */
    fun resolveInc(id: String, grade: PeriodGrade.Value) = edit(id) {
        it.copy(
            midterm = if (it.midterm == PeriodGrade.Inc) grade else it.midterm,
            final = if (it.final == PeriodGrade.Inc) grade else it.final,
        )
    }

    fun setWeights(id: String, weights: Weights) = edit(id) { it.copy(weights = weights) }

    fun setDropped(id: String, dropped: Boolean) = edit(id) { it.copy(dropped = dropped) }

    private fun edit(id: String, change: (Subject) -> Subject) = _state.update { s ->
        s.copy(
            terms = s.terms.map { term ->
                if (term.archived) term
                else term.copy(subjects = term.subjects.map { if (it.id == id) change(it) else it })
            },
        )
    }
}
