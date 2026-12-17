package com.akadi.studenthub.ui.screens.profile

import org.junit.Assert.assertEquals
import org.junit.Test

class NoticesTest {
    @Test
    fun sharedLicenseIsListedOnceWithEveryLibraryKept() {
        val a = Notice("A", "Copyright A.", "OFL 1.1", "https://ofl")
        val b = Notice("B", "Copyright B.", "Apache 2.0", "https://apache")
        val c = Notice("C", "Copyright C.", "OFL 1.1", "https://ofl")

        val grouped = noticesByLicense(listOf(a, b, c))

        assertEquals(listOf("OFL 1.1", "Apache 2.0"), grouped.keys.toList())
        assertEquals(listOf(a, c), grouped["OFL 1.1"])
        assertEquals(listOf(b), grouped["Apache 2.0"])
    }
}
