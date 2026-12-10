package com.akadi.studenthub.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.akadi.studenthub.data.AkadiViewModel
import com.akadi.studenthub.ui.screens.PlaceholderScreen
import com.akadi.studenthub.ui.screens.home.HomeScreen
import com.akadi.studenthub.ui.screens.subject.SubjectActions
import com.akadi.studenthub.ui.screens.subject.SubjectScreen
import com.akadi.studenthub.ui.screens.subjects.SubjectsScreen
import com.akadi.studenthub.ui.theme.AkColor

private const val SUBJECT_ROUTE = "subject/{id}"

private fun NavController.openTab(dest: Destination) = navigate(dest.route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
fun AkadiApp(vm: AkadiViewModel = viewModel()) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val current = backStackEntry?.destination
    val state by vm.state.collectAsStateWithLifecycle()
    val showBar = current?.route != SUBJECT_ROUTE
    val openSubject: (String) -> Unit = { navController.navigate("subject/$it") }

    Scaffold(
        containerColor = AkColor.Bg,
        bottomBar = {
            if (showBar) {
                NavigationBar(containerColor = AkColor.Surface) {
                    Destination.entries.forEach { dest ->
                        val selected = current?.hierarchy?.any { it.route == dest.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navController.openTab(dest) },
                            icon = { Icon(dest.icon, contentDescription = null) },
                            label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = AkColor.OnPrimaryContainer,
                                selectedTextColor = AkColor.OnPrimaryContainer,
                                indicatorColor = AkColor.PrimaryLight,
                                unselectedIconColor = AkColor.Muted,
                                unselectedTextColor = AkColor.Muted,
                            ),
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Destination.Home.route,
            modifier = Modifier.padding(padding),
        ) {
            composable(Destination.Home.route) {
                HomeScreen(
                    state = state,
                    onOpenSubject = openSubject,
                    onOpenProfile = { navController.openTab(Destination.Profile) },
                    onStartFocus = { navController.openTab(Destination.Focus) },
                )
            }
            composable(Destination.Subjects.route) { SubjectsScreen(state, onOpenSubject = openSubject) }
            composable(SUBJECT_ROUTE) { entry ->
                SubjectScreen(
                    state = state,
                    startId = entry.arguments?.getString("id").orEmpty(),
                    actions = SubjectActions(
                        setMidterm = vm::setMidterm,
                        setFinal = vm::setFinal,
                        resolveInc = vm::resolveInc,
                        setWeights = vm::setWeights,
                        setDropped = vm::setDropped,
                    ),
                    onBack = { navController.popBackStack() },
                )
            }
            listOf(Destination.Focus, Destination.Tasks, Destination.Profile).forEach { dest ->
                composable(dest.route) { PlaceholderScreen(dest) }
            }
        }
    }
}
