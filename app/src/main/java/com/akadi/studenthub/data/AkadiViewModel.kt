package com.akadi.studenthub.data

import java.math.BigDecimal
import java.time.LocalDate
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.akadi.studenthub.AkadiApplication
import com.akadi.studenthub.grading.PeriodGrade
import com.akadi.studenthub.grading.TermKey
import com.akadi.studenthub.grading.Weights
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AkadiState(
    val terms: List<Term>,
    val workItems: List<WorkItem> = emptyList(),
    val focusSessions: List<FocusSession> = emptyList(),
    val scores: Map<String, ScoreSheet> = emptyMap(),
    val classTimes: List<ClassTime> = emptyList(),
) {
    /** Class times of the current term's subjects that are still being taken. */
    val weekClasses: List<ClassTime>
        get() {
            val live = currentOrNull?.subjects.orEmpty().filter { !it.dropped }.map { it.id }.toSet()
            return classTimes.filter { it.subjectId in live }
        }

    /** The term being worked on: the one marked current, else the newest active one. */
    val currentOrNull: Term?
        get() = terms.firstOrNull { it.isCurrent && !it.archived } ?: terms.firstOrNull { !it.archived }

    /** Screens that show a term are only reached when one exists. */
    val current: Term get() = checkNotNull(currentOrNull) { "No active term" }

    fun subject(id: String): Subject? = terms.firstNotNullOfOrNull { t -> t.subjects.firstOrNull { it.id == id } }

    fun termOf(subjectId: String): Term? = terms.firstOrNull { t -> t.subjects.any { it.id == subjectId } }
}

sealed interface AkadiUiState {
    data object Loading : AkadiUiState
    data class Ready(val data: AkadiState) : AkadiUiState
    data class Failed(val message: String) : AkadiUiState
}

/**
 * Screen state for the whole app. Reads come from [AkadiRepository] as a flow;
 * writes run off the main thread and report refusals through [messages].
 * Grade math stays in GradingEngine.
 */
class AkadiViewModel(private val repo: AkadiRepository) : ViewModel() {

    val state: StateFlow<AkadiUiState> = combine(repo.terms, repo.workItems, repo.focusSessions, repo.scoreSheets, repo.classTimes) { terms, work, focus, scores, classes ->
        AkadiUiState.Ready(AkadiState(terms, work, focus, scores, classes)) as AkadiUiState
    }
        .catch { emit(AkadiUiState.Failed(LOAD_FAILED)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AkadiUiState.Loading)

    private val _messages = Channel<String>(Channel.BUFFERED)

    /** One-off messages for a snackbar: refused edits and failed writes. */
    val messages: Flow<String> = _messages.receiveAsFlow()

    fun setMidterm(id: String, grade: PeriodGrade?) = launchSave { repo.editSubject(id, SubjectEdits.setMidterm(grade)) }

    fun setFinal(id: String, grade: PeriodGrade?) = launchSave { repo.editSubject(id, SubjectEdits.setFinal(grade)) }

    fun resolveInc(id: String, grade: PeriodGrade.Value) = launchSave { repo.resolveInc(id, grade) }

    fun setWeights(id: String, weights: Weights) = launchSave { repo.editSubject(id, SubjectEdits.setWeights(weights)) }

    fun setDropped(id: String, dropped: Boolean) = launchSave { repo.editSubject(id, SubjectEdits.setDropped(dropped)) }

    fun saveScores(id: String, sheet: ScoreSheet) = launchSave { repo.saveScores(id, sheet) }

    /** Copies the tracker's term grades into the subject; a term without scores keeps its grade. */
    fun useScoreGrades(id: String, midterm: BigDecimal?, final: BigDecimal?) = launchSave {
        repo.editSubject(id) { s ->
            s.copy(midterm = midterm?.let { PeriodGrade.Value(it) } ?: s.midterm, final = final?.let { PeriodGrade.Value(it) } ?: s.final)
        }
    }

    fun createTerm(key: TermKey, onCreated: () -> Unit = {}) = launchSave {
        repo.createTerm(key)
        onCreated()
    }

    fun addSubject(termId: String, subject: NewSubject, onAdded: (String) -> Unit = {}) = launchSave {
        onAdded(repo.addSubject(termId, subject))
    }

    fun loadSample() = launchSave { repo.loadSample() }

    fun updateSubject(id: String, subject: NewSubject, onSaved: () -> Unit = {}) = launchSave {
        repo.updateSubject(id, subject)
        onSaved()
    }

    fun deleteSubject(id: String, onDeleted: () -> Unit = {}) = launchSave {
        repo.deleteSubject(id)
        onDeleted()
    }

    fun saveWorkItem(id: String?, input: WorkInput, onSaved: () -> Unit = {}) = launchSave {
        repo.saveWorkItem(id, input)
        onSaved()
    }

    fun setWorkDone(id: String, done: Boolean) = launchSave { repo.setWorkDone(id, done) }

    fun deleteWorkItem(id: String) = launchSave { repo.deleteWorkItem(id) }

    fun saveClassTime(id: String?, input: ClassInput, onSaved: () -> Unit = {}) = launchSave {
        repo.saveClassTime(id, input)
        onSaved()
    }

    fun deleteClassTime(id: String) = launchSave { repo.deleteClassTime(id) }

    fun startFocus(mode: FocusMode, subjectId: String?, workSeconds: Int, breakSeconds: Int) =
        launchSave { repo.startFocus(mode, subjectId, workSeconds, breakSeconds) }

    fun setFocusRunning(id: String, run: Boolean) = launchSave { repo.setFocusRunning(id, run) }

    fun endFocus(id: String) = launchSave { repo.endFocus(id) }

    fun clearAll(onCleared: () -> Unit) = launchSave {
        repo.clearAll()
        onCleared()
    }

    fun finishTerm(id: String) = launchSave { repo.finishTerm(id) }

    fun setTermDates(id: String, startsOn: LocalDate?, endsOn: LocalDate?) = launchSave { repo.setTermDates(id, startsOn, endsOn) }

    private fun launchSave(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: RecordRuleException) {
                _messages.send(e.message ?: SAVE_FAILED)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _messages.send(SAVE_FAILED)
            }
        }
    }

    companion object {
        const val LOAD_FAILED = "Your records couldn't be opened."
        const val SAVE_FAILED = "That change wasn't saved. Try again."

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as AkadiApplication
                AkadiViewModel(app.container.repository)
            }
        }
    }
}
