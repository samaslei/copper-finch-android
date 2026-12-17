package com.akadi.studenthub.data.sync

import org.junit.Assert.assertEquals
import org.junit.Test

class UnwritableColumnsTest {
    @Test
    fun readsTheColumnsAnOlderServerCantWrite() {
        assertEquals(
            setOf("end_date", "length_minutes"),
            unwritableColumns("The record contains columns that cannot be written: end_date, length_minutes."),
        )
        assertEquals(setOf("room"), unwritableColumns("The record contains columns that cannot be written: room."))
    }

    @Test
    fun anyOtherRefusalIsNotAboutColumns() {
        assertEquals(emptySet<String>(), unwritableColumns("Parent record has not arrived yet."))
        assertEquals(emptySet<String>(), unwritableColumns(null))
    }
}
