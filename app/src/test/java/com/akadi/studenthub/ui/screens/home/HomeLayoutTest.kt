package com.akadi.studenthub.ui.screens.home

import com.akadi.studenthub.ui.screens.home.HomeCard.Due
import com.akadi.studenthub.ui.screens.home.HomeCard.Exam
import com.akadi.studenthub.ui.screens.home.HomeCard.Focus
import com.akadi.studenthub.ui.screens.home.HomeCard.Gwa
import com.akadi.studenthub.ui.screens.home.HomeCard.Subjects
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeLayoutTest {
    @Test
    fun movingSkipsHiddenCardsAndStopsAtTheEnds() {
        val l = HomeLayout.DEFAULT.hide(Exam)
        assertEquals(listOf(Gwa, Exam, Due, Subjects, Focus), l.move(Subjects, 1).order)
        assertEquals(listOf(Gwa, Due, Subjects, Focus), l.move(Subjects, 1).shown)
        assertEquals(listOf(Subjects, Gwa, Exam, Due, Focus), l.move(Subjects, -1).order)
        assertEquals(l, l.move(Gwa, -1))
        assertEquals(l, l.move(Focus, 1))
    }

    @Test
    fun aLayoutSurvivesSavingAndBadValuesFallBack() {
        val l = HomeLayout(listOf(Focus, Gwa, Due, Subjects, Exam), setOf(Exam, Gwa))
        val (order, hidden) = l.encode()
        assertEquals(l, HomeLayout.decode(order, hidden))
        assertEquals(HomeLayout.DEFAULT, HomeLayout.decode(0, 0))
        assertEquals(HomeCard.entries, HomeLayout.decode(11234, 0).order)
        assertEquals(HomeCard.entries, HomeLayout.decode(123, 0).order)
    }
}
