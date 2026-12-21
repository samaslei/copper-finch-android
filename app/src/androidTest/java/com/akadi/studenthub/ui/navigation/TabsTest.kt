package com.akadi.studenthub.ui.navigation

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TabsTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var nav: NavHostController

    private fun start() = compose.setContent {
        nav = rememberNavController()
        NavHost(nav, startDestination = Destination.Home.route) {
            Destination.entries.forEach { d -> composable(d.route) {} }
            composable("subject/{id}") {}
        }
    }

    private fun go(step: NavHostController.() -> Unit) { compose.runOnIdle { nav.step() }; compose.waitForIdle() }
    private fun at() = compose.runOnIdle { nav.currentDestination?.route }

    private fun tapHome() {
        go { openTab(Destination.Home) }
        assertEquals(Destination.Home.route, at())
    }

    @Test
    fun homeOpensHomeAfterTheAccountChangesOnProfile() {
        start()
        go { openTab(Destination.Subjects) }
        go { openTab(Destination.Profile) }
        go { forgetTabs() }
        tapHome()
        tapHome()
        go { openTab(Destination.Profile) }
        assertEquals(Destination.Profile.route, at())
        tapHome()
    }

    @Test
    fun homeStaysOpenWhenTheAccountChangesOnHome() {
        start()
        go { openTab(Destination.Profile) }
        go { forgetTabs() }
        tapHome()
        go { forgetTabs() }
        assertEquals(Destination.Home.route, at())
        go { openTab(Destination.Profile) }
        assertEquals(Destination.Profile.route, at())
        tapHome()
    }

    @Test
    fun homeOpensHomeAfterStartingOver() {
        start()
        go { openTab(Destination.Profile) }
        go { startOver() }
        assertEquals(Destination.Home.route, at())
        go { openTab(Destination.Profile) }
        tapHome()
    }
}
