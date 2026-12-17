package com.akadi.studenthub.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.akadi.studenthub.data.local.AkadiDatabase
import com.akadi.studenthub.grading.PeriodGrade
import com.akadi.studenthub.grading.Semester
import com.akadi.studenthub.grading.TermKey
import java.math.BigDecimal
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomAkadiRepositoryTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val dbName = "repo-test.db"
    private lateinit var db: AkadiDatabase
    private lateinit var repo: RoomAkadiRepository

    private fun open() {
        db = Room.databaseBuilder(context, AkadiDatabase::class.java, dbName).build()
        repo = RoomAkadiRepository(db)
    }

    @Before fun setUp() {
        context.deleteDatabase(dbName)
        open()
    }

    @After fun tearDown() {
        db.close()
        context.deleteDatabase(dbName)
    }

    private suspend fun state() = AkadiState(repo.terms.first())
    private fun g(v: String) = PeriodGrade.Value(BigDecimal(v))
    private suspend fun expectRefusal(block: suspend () -> Unit) {
        try {
            block()
            fail("expected a refusal")
        } catch (_: RecordRuleException) {
        }
    }

    @Test
    fun cleanStartHasNoTerm() = runTest {
        assertEquals(null, state().currentOrNull)
    }

    @Test
    fun guestJourneyReachesTermGwaAndSurvivesRestart() = runTest {
        val termId = repo.createTerm(TermKey(2026, Semester.FIRST))
        val ds = repo.addSubject(termId, NewSubject("Data Structures", "CS 211", 3))
        val pc = repo.addSubject(termId, NewSubject("Purposive Communication", "GE 5", 3))
        repo.editSubject(ds) { it.copy(midterm = g("1.75"), final = g("1.50")) }
        repo.editSubject(pc) { it.copy(midterm = g("2.00"), final = g("2.25")) }

        assertEquals("1st Sem 2026–27", state().current.label)
        assertEquals(0, BigDecimal("1.88").compareTo(state().current.gwa.gwa))

        db.close()
        open()
        val reopened = state().current
        assertEquals(listOf("Data Structures", "Purposive Communication"), reopened.subjects.map { it.name })
        assertEquals(0, BigDecimal("1.88").compareTo(reopened.gwa.gwa))
    }

    @Test
    fun newTermBecomesTheOnlyCurrentOne() = runTest {
        repo.createTerm(TermKey(2025, Semester.SECOND))
        val second = repo.createTerm(TermKey(2026, Semester.FIRST))
        val terms = repo.terms.first()
        assertEquals(listOf(second), terms.filter { it.isCurrent }.map { it.id })
        assertEquals(second, state().current.id)
    }

    @Test
    fun duplicateTermAndInvalidSubjectAreRefused() = runTest {
        val termId = repo.createTerm(TermKey(2026, Semester.FIRST))
        expectRefusal { repo.createTerm(TermKey(2026, Semester.FIRST)) }
        expectRefusal { repo.addSubject(termId, NewSubject("  ")) }
        assertTrue(state().current.subjects.isEmpty())
    }

    @Test
    fun incResolvesOnlyItsPeriod() = runTest {
        val termId = repo.createTerm(TermKey(2026, Semester.FIRST))
        val phys = repo.addSubject(termId, NewSubject("Physics", units = 4))
        repo.editSubject(phys) { it.copy(midterm = g("2.00"), final = PeriodGrade.Inc) }
        assertEquals(SubjectState.Inc, state().subject(phys)!!.status)

        repo.resolveInc(phys, g("1.75"))
        val resolved = state().subject(phys)!!
        assertEquals(g("1.75"), resolved.final)
        // 2.00 × 0.40 + 1.75 × 0.60 = 1.85
        assertEquals(0, BigDecimal("1.85").compareTo(resolved.result.finalGrade))
    }

    @Test
    fun droppedSubjectLeavesGwa() = runTest {
        val termId = repo.createTerm(TermKey(2026, Semester.FIRST))
        val a = repo.addSubject(termId, NewSubject("A", units = 3))
        repo.editSubject(a) { it.copy(midterm = g("1.00"), final = g("1.00")) }
        repo.editSubject(a, SubjectEdits.setDropped(true))
        assertTrue(state().subject(a)!!.dropped)
        assertEquals(null, state().current.gwa.gwa)
        repo.editSubject(a, SubjectEdits.setDropped(false))
        assertFalse(state().subject(a)!!.dropped)
    }

    @Test
    fun archivedTermsStayLocked() = runTest {
        repo.loadSample()
        val archived = repo.terms.first().first { it.archived }
        val subject = archived.subjects.first()
        expectRefusal { repo.editSubject(subject.id, SubjectEdits.setFinal(null)) }
        val after = repo.terms.first().first { it.id == archived.id }.subjects.first()
        assertEquals(subject.final, after.final)
    }

    @Test
    fun sampleDataMatchesTheMockup() = runTest {
        repo.loadSample()
        repo.loadSample() // a second load adds nothing
        val s = state()
        assertEquals(3, s.terms.size)
        assertEquals(0, BigDecimal("1.88").compareTo(s.current.gwa.gwa))
        assertEquals(0, BigDecimal("1.75").compareTo(cumulativeGwa(s.terms).gwa))
    }

    @Test
    fun finishingATermLocksItButAllowsInc() = runTest {
        val termId = repo.createTerm(TermKey(2026, Semester.FIRST))
        val phys = repo.addSubject(termId, NewSubject("Physics", units = 4))
        repo.editSubject(phys) { it.copy(midterm = g("2.00"), final = PeriodGrade.Inc) }

        repo.finishTerm(termId)
        val s = state()
        assertEquals(null, s.currentOrNull)
        assertTrue(s.termOf(phys)!!.archived)
        expectRefusal { repo.editSubject(phys, SubjectEdits.setMidterm(g("1.00"))) }

        repo.resolveInc(phys, g("1.75"))
        assertEquals(g("1.75"), state().subject(phys)!!.final)
    }

    @Test
    fun editAndDeleteSubject() = runTest {
        val termId = repo.createTerm(TermKey(2026, Semester.FIRST))
        val id = repo.addSubject(termId, NewSubject("Data Structres", "CS 211", 3))
        repo.editSubject(id) { it.copy(midterm = g("1.75"), final = g("1.50")) }

        repo.updateSubject(id, NewSubject("Data Structures", "CS 211", 4, weights = com.akadi.studenthub.grading.Weights(BigDecimal(50), BigDecimal(50))))
        val edited = state().subject(id)!!
        assertEquals("Data Structures", edited.name)
        assertEquals(4, edited.units)
        assertEquals(g("1.50"), edited.final)
        assertEquals(0, BigDecimal("1.63").compareTo(edited.result.finalGrade))
        expectRefusal { repo.updateSubject(id, NewSubject("")) }

        repo.deleteSubject(id)
        assertEquals(null, state().subject(id))
        assertEquals(null, state().current.gwa.gwa)
    }

    @Test
    fun examCantBeTickedBeforeItStarts() = runTest {
        val day = java.time.LocalDate.now().plusDays(2)
        val exam = repo.saveWorkItem(null, WorkInput(WorkType.Exam, "Calculus II final", null, day, dueMinutes = 8 * 60))
        expectRefusal { repo.setWorkDone(exam, true) }

        val lab = repo.saveWorkItem(null, WorkInput(WorkType.Deadline, "Lab 4", null, day))
        repo.setWorkDone(lab, true)
        assertTrue(repo.workItems.first().first { it.id == lab }.done)

        repo.deleteWorkItem(lab)
        assertEquals(listOf(exam), repo.workItems.first().map { it.id })
    }

    @Test
    fun focusSessionPausesResumesAndEnds() = runTest {
        var now = java.time.Instant.parse("2026-12-10T01:00:00Z")
        val repo = RoomAkadiRepository(db, clock = { now })
        val id = repo.startFocus(FocusMode.Pomodoro, null, 25 * 60, 5 * 60)
        now = now.plusSeconds(600)
        repo.setFocusRunning(id, false)
        now = now.plusSeconds(3600) // paused time doesn't count
        repo.setFocusRunning(id, true)
        now = now.plusSeconds(60)
        val second = repo.startFocus(FocusMode.Stopwatch, null, 0, 0) // ends the first

        val sessions = repo.focusSessions.first()
        assertEquals(660L, sessions.first { it.id == id }.bankedSeconds)
        assertFalse(sessions.first { it.id == id }.active)
        assertTrue(sessions.first { it.id == second }.running)

        now = now.plusSeconds(59)
        repo.endFocus(second) // under a minute: cancelled, so it leaves the log
        assertEquals(listOf(id), repo.focusSessions.first().map { it.id })
    }

    @Test
    fun clearAllDeletesEverything() = runTest {
        val termId = repo.createTerm(TermKey(2026, Semester.FIRST))
        repo.addSubject(termId, NewSubject("Physics"))
        repo.saveWorkItem(null, WorkInput(WorkType.Task, "Read", null, java.time.LocalDate.now()))
        repo.startFocus(FocusMode.Stopwatch, null, 0, 0)

        repo.clearAll()
        assertTrue(repo.terms.first().isEmpty())
        assertTrue(repo.workItems.first().isEmpty())
        assertTrue(repo.focusSessions.first().isEmpty())
    }

    @Test
    fun termDatesSaveClearAndSurviveFinishing() = runTest {
        val id = repo.createTerm(TermKey(2026, Semester.FIRST))
        val start = java.time.LocalDate.of(2026, 8, 12)
        val end = java.time.LocalDate.of(2026, 12, 20)
        repo.finishTerm(id)
        repo.setTermDates(id, start, end)
        val term = state().terms.single { it.id == id }
        assertEquals(start, term.startsOn)
        assertEquals(end, term.endsOn)
        expectRefusal { repo.setTermDates(id, end, start) }
        repo.setTermDates(id, null, end)
        assertEquals(null, state().terms.single { it.id == id }.startsOn)
    }
}
