package com.akadi.studenthub.ui.screens.home

import com.akadi.studenthub.ui.screens.home.HomeCard.Gwa
import com.akadi.studenthub.ui.screens.home.HomeCard.Streak
import com.akadi.studenthub.ui.screens.home.HomeCard.Subjects
import com.akadi.studenthub.ui.screens.home.HomeCard.Upcoming
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeLayoutTest {
    @Test
    fun movingSkipsHiddenCardsAndStopsAtTheEnds() {
        val l = HomeLayout.DEFAULT.hide(Gwa)
        assertEquals(listOf(Gwa, Streak, Subjects, Upcoming), l.move(Subjects, 1).order)
        assertEquals(listOf(Streak, Subjects, Upcoming), l.move(Subjects, 1).shown)
        assertEquals(listOf(Subjects, Gwa, Upcoming, Streak), l.move(Streak, 1).order)
        assertEquals(l, l.move(Subjects, -1))
        assertEquals(l, l.move(Upcoming, 1))
    }

    @Test
    fun aLayoutSurvivesSavingAndBadValuesFallBack() {
        val l = HomeLayout(listOf(Upcoming, Gwa, Streak, Subjects), setOf(Upcoming, Gwa))
        val (order, hidden) = l.encode()
        assertEquals(l, HomeLayout.decode(order, hidden))
        assertEquals(HomeLayout.DEFAULT, HomeLayout.decode(0, 0))
        assertEquals(HomeLayout.DEFAULT, HomeLayout.decode(1123, 0))
        // Saved while Home had five cards: the hidden bits named those cards, so they go too.
        assertEquals(HomeLayout.DEFAULT, HomeLayout.decode(12345, 16))
    }
}
