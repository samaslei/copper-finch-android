package com.akadi.studenthub.data

import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShowcaseTest {
    @Test
    fun theSampleHasSomethingForEveryStep() = runTest {
        val repo = FakeAkadiRepository(emptyList())
        Showcase.fill(repo, LocalDate.of(2026, 12, 17))
        val state = AkadiState(repo.terms.first(), repo.workItems.first(), classTimes = repo.classTimes.first())
        val live = state.current.subjects.filter { !it.dropped }
        assertTrue("Plan your final needs a midterm-only subject", live.any { it.midterm != null && it.final == null })
        // Dropping one in the Drop step must leave grades for the GWA step.
        assertTrue(live.count { it.midterm != null } >= 3)
        assertEquals(5, state.weekClasses.size)
        assertTrue("Upcoming has an exam, assignments and to-dos", WorkType.entries.filter { it != WorkType.Quiz }.all { t -> state.workItems.any { it.type == t } })
    }
}
