package com.akadi.studenthub.data

import com.akadi.studenthub.grading.GradingEngine
import com.akadi.studenthub.grading.NeededStatus
import com.akadi.studenthub.grading.PeriodGrade
import com.akadi.studenthub.grading.Weights
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The sample data must show the same numbers as the approved B3 mockup. */
class AkadiStateTest {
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
    fun resolvingIncMovesPhysicsIntoGwa() {
        val vm = AkadiViewModel()
        vm.resolveInc("phys", PeriodGrade.Value(BigDecimal("2.00")))
        val s = vm.state.value
        assertEquals(SubjectState.Graded, s.subject("phys")!!.status)
        assertGrade("10", s.current.gwa.gradedUnits)
    }

    @Test
    fun droppingRemovesFromGwaAndUndoRestores() {
        val vm = AkadiViewModel()
        vm.setDropped("ds", true)
        assertGrade("2.15", vm.state.value.current.gwa.gwa)
        vm.setDropped("ds", false)
        assertGrade("1.88", vm.state.value.current.gwa.gwa)
    }

    @Test
    fun weightsChangeTheGrade() {
        val vm = AkadiViewModel()
        vm.setWeights("ds", Weights(BigDecimal(50), BigDecimal(50)))
        assertGrade("1.63", vm.state.value.subject("ds")!!.result.finalGrade)
    }

    @Test
    fun archivedTermsAreNotEdited() {
        val vm = AkadiViewModel()
        vm.setFinal("prog2", null)
        val archived = vm.state.value.terms.first { it.archived }
        assertGrade("1.25", archived.subjects.first { it.id == "prog2" }.result.finalGrade)
        assertNull(vm.state.value.subject("prog2"))
    }
}
