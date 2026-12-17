package com.akadi.studenthub.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class TermDatesTest {
    private val aug = LocalDate.of(2026, 8, 12)
    private val dec = LocalDate.of(2026, 12, 20)

    @Test
    fun endCantComeBeforeStart() {
        assertNull(termDatesError(aug, dec))
        assertNull(termDatesError(aug, aug))
        assertNull(termDatesError(null, dec))
        assertEquals("The end date can't be before the start date.", termDatesError(dec, aug))
    }

    @Test
    fun labelShowsWhatIsSet() {
        val en = Locale.US
        assertEquals("Aug 12 – Dec 20, 2026", termDatesLabel(aug, dec, en))
        assertEquals("Aug 12, 2026 – Jan 5, 2027", termDatesLabel(aug, LocalDate.of(2027, 1, 5), en))
        assertEquals("Starts Aug 12, 2026", termDatesLabel(aug, null, en))
        assertEquals("Ends Dec 20, 2026", termDatesLabel(null, dec, en))
        assertNull(termDatesLabel(null, null, en))
    }
}
