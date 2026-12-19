package com.akadi.studenthub.data

import com.akadi.studenthub.grading.GradingEngine
import com.akadi.studenthub.grading.NeededStatus
import com.akadi.studenthub.grading.PeriodGrade
import com.akadi.studenthub.grading.Weights
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

/** The sample data must show the same numbers as the approved B3 mockup. */
class AkadiStateTest {
    @get:Rule val main = MainDispatcherRule()

    private val repo = FakeAkadiRepository()
    private val vm by lazy { AkadiViewModel(repo) }

    /** The latest loaded state, with the ids sample data uses. */
    private fun state(): AkadiState = AkadiState(repo.terms.value)
    private fun assertGrade(expected: String, actual: BigDecimal?) =
        assertEquals(0, BigDecimal(expected).compareTo(actual), "expected $expected, was $actual")

    private fun assertEquals(expected: Int, actual: Int, message: String) =
        org.junit.Assert.assertEquals(message, expected.toLong(), actual.toLong())

    @Test
    fun termGwaMatchesMockup() {
        val gwa = AkadiState(SampleData.terms).current.gwa
        assertGrade("1.88", gwa.gwa)
        assertGrade("6", gwa.gradedUnits)
    }

    @Test
    fun cumulativeGwaMatchesMockup() {
        val all = cumulativeGwa(SampleData.terms)
        assertGrade("1.75", all.gwa)
        assertGrade("31", all.gradedUnits)
    }

    @Test
    fun calculusNeeds209ForA225() {
        val calc = AkadiState(SampleData.terms).subject("calc2")!!
        val need = GradingEngine.neededFinalGrade(BigDecimal("2.50"), BigDecimal("2.25"), calc.weights)
        assertEquals(NeededStatus.REACHABLE, need.status)
        assertGrade("2.09", need.neededGrade)
    }

    @Test
    fun scoresSetTheirOwnPeriodsGradeOnly() {
        val scored = ScoreSheet(finals = ScoreTerm(listOf(ScoreCategory("All", 1.0, listOf(Assessment(82.0, 100.0))))))
        vm.saveScores("calc2", scored)
        val calc = state().subject("calc2")!!
        org.junit.Assert.assertEquals(PeriodGrade.Value(BigDecimal("2.50")), calc.midterm)
        org.junit.Assert.assertEquals(PeriodGrade.Value(BigDecimal("1.75")), calc.final)
        // removing the last score takes back the grade it gave, not the one typed in
        vm.saveScores("calc2", ScoreSheet())
        org.junit.Assert.assertEquals(PeriodGrade.Value(BigDecimal("2.50")), state().subject("calc2")!!.midterm)
        org.junit.Assert.assertNull(state().subject("calc2")!!.final)
        // an INC waits for its completion grade, whatever the scores say
        vm.saveScores("phys", scored)
        org.junit.Assert.assertEquals(PeriodGrade.Inc, state().subject("phys")!!.final)
    }

    @Test
    fun resolvingIncMovesPhysicsIntoGwa() {
        vm.resolveInc("phys", PeriodGrade.Value(BigDecimal("2.00")))
        val s = state()
        assertEquals(SubjectState.Graded, s.subject("phys")!!.status)
        assertGrade("10", s.current.gwa.gradedUnits)
    }

    @Test
    fun droppingRemovesFromGwaAndUndoRestores() {
        vm.setDropped("ds", true)
        assertGrade("2.15", state().current.gwa.gwa)
        vm.setDropped("ds", false)
        assertGrade("1.88", state().current.gwa.gwa)
    }

    @Test
    fun weightsChangeTheGrade() {
        vm.setWeights("ds", Weights(BigDecimal(50), BigDecimal(50)))
        assertGrade("1.63", state().subject("ds")!!.result.finalGrade)
    }

    @Test
    fun archivedTermsAreNotEdited() {
        vm.setFinal("prog2", null)
        val archived = state().terms.first { it.archived }
        assertGrade("1.25", archived.subjects.first { it.id == "prog2" }.result.finalGrade)
        assertEquals("2nd Sem 2025–26", state().termOf("prog2")!!.label)
    }
}

class AkadiViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    @Test
    fun startsLoadingThenShowsRecords() = runTest(main.dispatcher) {
        val vm = AkadiViewModel(FakeAkadiRepository())
        org.junit.Assert.assertEquals(AkadiUiState.Loading, vm.state.value)
        val ready = vm.state.filterIsInstance<AkadiUiState.Ready>().first()
        org.junit.Assert.assertEquals("1st Sem 2026–27", ready.data.current.label)
    }

    @Test
    fun emptyRepositoryHasNoCurrentTerm() = runTest(main.dispatcher) {
        val vm = AkadiViewModel(FakeAkadiRepository(emptyList()))
        val ready = vm.state.filterIsInstance<AkadiUiState.Ready>().first()
        assertNull(ready.data.currentOrNull)
    }

    @Test
    fun refusedEditShowsTheRule() = runTest(main.dispatcher) {
        val vm = AkadiViewModel(FakeAkadiRepository())
        val messages = mutableListOf<String>()
        backgroundScope.launch { vm.messages.collect { messages += it } }
        vm.setFinal("prog2", null)
        org.junit.Assert.assertEquals(listOf("This semester is archived, so its grades are locked."), messages)
    }

    @Test
    fun failedWriteAsksToRetry() = runTest(main.dispatcher) {
        val repo = FakeAkadiRepository().apply { failWrites = true }
        val vm = AkadiViewModel(repo)
        val messages = mutableListOf<String>()
        backgroundScope.launch { vm.messages.collect { messages += it } }
        vm.setMidterm("ds", null)
        org.junit.Assert.assertEquals(listOf(AkadiViewModel.SAVE_FAILED), messages)
    }

    @Test
    fun finishingTheOnlyTermLeavesNoCurrent() = runTest(main.dispatcher) {
        val repo = FakeAkadiRepository()
        AkadiViewModel(repo).finishTerm("term-2026-1")
        assertNull(AkadiState(repo.terms.value).currentOrNull)
    }

    @Test
    fun createTermThenAddSubject() = runTest(main.dispatcher) {
        val repo = FakeAkadiRepository(emptyList())
        val vm = AkadiViewModel(repo)
        var created = false
        vm.createTerm(com.akadi.studenthub.grading.TermKey(2026, com.akadi.studenthub.grading.Semester.SECOND)) { created = true }
        org.junit.Assert.assertTrue(created)
        val term = AkadiState(repo.terms.value).current
        var added: String? = null
        vm.addSubject(term.id, NewSubject("Data Structures", "CS 211", 3)) { added = it }
        org.junit.Assert.assertEquals("Data Structures", AkadiState(repo.terms.value).subject(added!!)!!.name)
    }
}
