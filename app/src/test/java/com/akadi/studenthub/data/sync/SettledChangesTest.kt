package com.akadi.studenthub.data.sync

import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class SettledChangesTest {
    @Test
    fun syncsOnceAfterABurstOfEditsAndNotForTheFirstLoad() = runTest {
        val records = MutableStateFlow(0)
        val fired = mutableListOf<Int>()
        val job = launch { records.settledChanges(3.seconds).toList(fired) }
        runCurrent()
        advanceTimeBy(10_000) // the first load alone never syncs
        assertEquals(emptyList<Int>(), fired)

        records.value = 1; advanceTimeBy(1_000)
        records.value = 2; advanceTimeBy(1_000)
        records.value = 3; advanceTimeBy(3_001)
        assertEquals(listOf(3), fired)
        job.cancel()
    }
}
