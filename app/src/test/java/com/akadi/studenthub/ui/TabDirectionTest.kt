package com.akadi.studenthub.ui

import com.akadi.studenthub.ui.navigation.tabDirection
import org.junit.Assert.assertEquals
import org.junit.Test

class TabDirectionTest {
    @Test
    fun tabsSlideTowardWhereTheySitInTheBar() {
        assertEquals(1, tabDirection("home", "tasks"))
        assertEquals(-1, tabDirection("profile", "subjects"))
        assertEquals(0, tabDirection("focus", "focus"))
        assertEquals(0, tabDirection("subject/{id}", "home")) // not a tab
    }
}
