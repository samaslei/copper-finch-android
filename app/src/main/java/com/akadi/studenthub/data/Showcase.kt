package com.akadi.studenthub.data

import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.Mutex
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.THURSDAY
import java.time.DayOfWeek.TUESDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first

/**
 * The guide runs on a sample semester in its own space, so every step has grades, classes and
 * to-dos to show, and nothing the student tries lands in their own records. [end] deletes it.
 */
class Showcase(private val spaces: Spaces, running: Boolean) {
    private val on = MutableStateFlow(running)
    val running: StateFlow<Boolean> = on
    /** One at a time: each of these empties or fills the sample. */
    private val lock = Mutex()

    /** Fills a fresh sample space and switches the app to it. */
    suspend fun start() = lock.withLock {
        spaces.drop(Spaces.SAMPLE)
        fill(spaces.of(Spaces.SAMPLE).repo)
        on.value = true
    }

    /** Back to the student's own space; the sample is emptied now and its file deleted at the next start. */
    suspend fun end() {
        on.value = false
        // shortcut: not closed here, as screens may still be reading it for a moment; settle() deletes the file.
        lock.withLock { spaces.of(Spaces.SAMPLE).repo.clearAll() }
    }

    /** At app start: refills a sample the guide still needs, or deletes one left behind. */
    suspend fun settle() = lock.withLock {
        if (!on.value) spaces.drop(Spaces.SAMPLE)
        else if (spaces.of(Spaces.SAMPLE).repo.terms.first().isEmpty()) fill(spaces.of(Spaces.SAMPLE).repo)
    }

    companion object {
        /** The sample semesters, plus a week of classes and things due around [today]. */
        suspend fun fill(repo: AkadiRepository, today: LocalDate = LocalDate.now()) {
            repo.loadSample()
            val ids = repo.terms.first().firstOrNull { it.isCurrent }?.subjects.orEmpty().associate { it.name to it.id }
            fun id(name: String) = ids.getValue(name)
            listOf(
                ClassInput(id("Data Structures"), setOf(MONDAY, WEDNESDAY), 8 * 60, 90, "CS 201"),
                ClassInput(id("Calculus II"), setOf(TUESDAY, THURSDAY), 9 * 60, 90, "Math 104"),
                ClassInput(id("Purposive Communication"), setOf(MONDAY, WEDNESDAY), 13 * 60, 90, "GE 12"),
                ClassInput(id("Physics for Engineers"), setOf(TUESDAY, THURSDAY), 13 * 60 + 30, 120, "Phys Lab"),
                ClassInput(id("Data Structures"), setOf(FRIDAY), 10 * 60, 180, "CS Lab 2"),
            ).forEach { repo.saveClassTime(null, it) }
            listOf(
                WorkInput(WorkType.Deadline, "Linked list lab report", id("Data Structures"), today.plusDays(1), 23 * 60 + 59),
                WorkInput(WorkType.Exam, "Calculus II final", id("Calculus II"), today.plusDays(4), 9 * 60),
                WorkInput(WorkType.Deadline, "Speech outline", id("Purposive Communication"), today.plusDays(2)),
                WorkInput(WorkType.Task, "Review integration by parts", id("Calculus II"), today, endDate = today.plusDays(2)),
                WorkInput(WorkType.Task, "Physics problem set 4", id("Physics for Engineers"), today.plusDays(1), 16 * 60, lengthMinutes = 90),
            ).forEach { repo.saveWorkItem(null, it) }
        }
    }
}
