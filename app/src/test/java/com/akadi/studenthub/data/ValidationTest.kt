package com.akadi.studenthub.data

import com.akadi.studenthub.grading.Semester
import com.akadi.studenthub.grading.TermKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidationTest {
    @Test
    fun termLabels() {
        assertEquals("1st Sem 2026–27", TermKey(2026, Semester.FIRST).label())
        assertEquals("2nd Sem 2025–26", TermKey(2025, Semester.SECOND).label())
        assertEquals("Midyear 2008–09", TermKey(2008, Semester.MIDYEAR).label())
        assertEquals("1st Sem 2099–00", TermKey(2099, Semester.FIRST).label())
    }

    @Test
    fun duplicateTermIsRefused() {
        assertEquals("You already have 1st Sem 2026–27.", validateNewTerm(TermKey(2026, Semester.FIRST), SampleData.terms))
        assertNull(validateNewTerm(TermKey(2026, Semester.SECOND), SampleData.terms))
        assertNotNull(validateNewTerm(TermKey(1999, Semester.FIRST), emptyList()))
    }

    @Test
    fun validSubjectHasNoErrors() {
        assertTrue(NewSubject("Data Structures", "CS 211", 3).validate().isEmpty)
    }

    @Test
    fun blankNameIsAnError() {
        assertEquals("Enter the subject's name.", NewSubject("   ").validate().name)
    }

    @Test
    fun longNameAndCodeAreErrors() {
        val errors = NewSubject("x".repeat(81), "y".repeat(21)).validate()
        assertNotNull(errors.name)
        assertNotNull(errors.code)
    }

    @Test
    fun unitsOutOfRangeAreErrors() {
        assertNotNull(NewSubject("Thesis", units = 0).validate().units)
        assertNotNull(NewSubject("Thesis", units = 7).validate().units)
        assertNull(NewSubject("Thesis", units = 6).validate().units)
    }
}
