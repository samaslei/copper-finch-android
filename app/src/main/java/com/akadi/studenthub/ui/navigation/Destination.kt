package com.akadi.studenthub.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.ui.graphics.vector.ImageVector

/** The five top-level destinations from the Akadi proposal. */
enum class Destination(val route: String, val label: String, val icon: ImageVector) {
    Home("home", "Home", Icons.Outlined.Home),
    Subjects("subjects", "Subjects", Icons.Outlined.MenuBook),
    Focus("focus", "Focus", Icons.Outlined.Timer),
    Schedule("schedule", "Schedule", Icons.Outlined.CalendarMonth),
    Profile("profile", "Profile", Icons.Outlined.Person),
}
