package com.akadi.studenthub.data

import com.akadi.studenthub.grading.Semester
import com.akadi.studenthub.grading.TermKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpaceRepositoryTest {
    private val guest = FakeAkadiRepository(initial = emptyList())
    private val account = FakeAkadiRepository(initial = emptyList())
    private val user = MutableStateFlow<String?>(null)
    private var cleared = false
    private val repo = SpaceRepository(user, { if (it == null) guest else account }, { cleared = true })

    @Test
    fun signingInNeverMergesGuestRecordsAndSigningOutBringsThemBack() = runTest {
        repo.createTerm(TermKey(2026, Semester.FIRST))
        assertEquals(1, repo.terms.first().size)

        user.value = "user-1"
        assertEquals(0, repo.terms.first().size) // the account sees only its own records
        repo.createTerm(TermKey(2026, Semester.SECOND))
        assertEquals(1, account.terms.value.size)
        assertEquals(1, guest.terms.value.size) // the write went to the account, not the guest

        user.value = null
        assertEquals(Semester.FIRST, repo.terms.first().single().key.semester)
    }

    @Test
    fun clearAllDataClearsEverySpace() = runTest {
        repo.clearAll()
        assertTrue(cleared)
    }
}
