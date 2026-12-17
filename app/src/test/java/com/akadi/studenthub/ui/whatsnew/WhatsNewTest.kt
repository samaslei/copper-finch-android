package com.akadi.studenthub.ui.whatsnew

import org.junit.Assert.assertEquals
import org.junit.Test

class WhatsNewTest {
    private val releases = listOf(Release(10_005, "5", listOf("e")), Release(10_004, "4", listOf("d")), Release(10_003, "3", listOf("c")))

    @Test
    fun showsEveryReleaseSinceTheLastSeenUpToTheInstalledOne() {
        assertEquals(listOf("5", "4"), unseen(10_003, 10_005, releases).map { it.name })
        assertEquals(listOf("4"), unseen(10_003, 10_004, releases).map { it.name })
        assertEquals(emptyList<Release>(), unseen(10_005, 10_005, releases))
    }

    @Test
    fun releasesAreNewestFirstAndHaveNotes() {
        assertEquals(RELEASES.sortedByDescending { it.code }, RELEASES)
        RELEASES.forEach { assert(it.notes.isNotEmpty()) { it.name } }
    }
}
