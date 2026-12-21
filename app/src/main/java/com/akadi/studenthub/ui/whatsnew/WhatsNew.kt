package com.akadi.studenthub.ui.whatsnew

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.akadi.studenthub.ui.components.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.akadi.studenthub.ui.theme.AkColor

/** One app version's notes; [code] is its versionCode. */
data class Release(val code: Int, val name: String, val notes: List<String>)

/** Newest first. When you bump the version in app/build.gradle.kts, add its entry here in plain words. */
val RELEASES = listOf(
    Release(
        10_010, "ACN.01.0.010",
        listOf("Fixed: after signing in or out, the Home button could open Profile."),
    ),
    Release(
        10_009, "ACN.01.0.009",
        listOf(
            "Fixed: Akadi could say your records were backed up when the server hadn't taken them. Your phone sends them once more to be sure.",
            "Fixed: the Focus clock had flat edges on Android 8.",
        ),
    ),
    Release(
        10_008, "ACN.01.0.008",
        listOf(
            "Upcoming on Home now starts with what's overdue and what's on today.",
            "Home's subject shapes show initials. Tap one to see its grade.",
            "Adding something: To-do comes first, and one Date button sets the day and time.",
            "The month on Week has dots on days with an exam, assignment or to-do.",
            "The Show only icons have their names again.",
            "Sounds, text size, feedback, your data and more moved to the settings button on Profile.",
            "A plainer subject page, with Edit subject next to Drop and Delete in its settings.",
            "Fixed: ending the guide could leave you without the bottom bar.",
            "Fixed: signing out on one phone signed you out on your other phones too.",
            "Fixed: a sync could undo an edit, and dropping a subject lost its INC.",
            "Fixed: turning the phone while editing could mix up two items.",
        ),
    ),
    Release(
        10_007, "ACN.01.0.007",
        listOf(
            "The guide now uses a sample semester, so you can try everything without entering your own grades. The sample is removed when the guide ends.",
            "Every guide step has a Next button.",
            "Fixed: the fields in the add sheet overlapped.",
            "A new Akadi logo and app icon.",
            "Profile shows how far through the semester you are. Add its dates to start.",
            "Your midterm and final grades now come straight from your scores. Aim for, Weights, Set grade or INC, Drop and more are behind the settings button on each subject.",
            "Edit permutation: set the percent you need for each grade, per subject or as your default.",
            "Week: swipe between weeks, scroll to the weekend, and open a month to jump to any week.",
            "Sign in and Create account are now separate, and you can turn off haptic feedback.",
            "The Terms and Privacy Policy now name Team Copper Finch and its new email.",
        ),
    ),
    Release(
        10_006, "ACN.01.0.006",
        listOf(
            "The guide now shows each step as a short checklist and points at what to tap next.",
            "The guide teaches you to add your class times in Schedule.",
            "Home shows the new Akadi wordmark.",
        ),
    ),
    Release(
        10_005, "ACN.01.0.005",
        listOf(
            "Sync works again, and your class schedule now backs up to your account.",
            "If Akadi's server ever falls behind the app, sync keeps going and backs up the rest later.",
            "What you make as a guest stays apart from your account, and comes back when you sign out.",
            "The tabs at the top of the add and edit sheet fill the full width again.",
        ),
    ),
    Release(
        10_004, "ACN.01.0.004",
        listOf(
            "Schedule: add your classes, see them by Upcoming, Day or Week, and get a reminder before each class.",
            "Assignments and to-dos can run over several days, and a to-do can have an end time.",
            "Tick something off by mistake? Tap Undo.",
            "Track scores in each subject and let Akadi work out the grade.",
            "Hold a card on Home to move or hide it.",
            "A new look, a new icon, and sounds and motion all through the app.",
        ),
    ),
    Release(
        10_003, "ACN.01.0.003",
        listOf(
            "Bigger text and high contrast: find them on Profile under Accessibility.",
            "Set your focus and break lengths right on the Focus tab.",
        ),
    ),
)

/** Releases after the one the student last saw, up to the installed one, newest first. */
fun unseen(seen: Int, installed: Int, releases: List<Release> = RELEASES): List<Release> =
    releases.filter { it.code in (seen + 1)..installed }

@Composable
fun WhatsNewDialog(releases: List<Release>, onDone: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text("What's new") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                releases.forEach { release ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(release.name, style = MaterialTheme.typography.labelLarge, color = AkColor.Muted)
                        release.notes.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDone, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Got it", color = AkColor.Primary)
            }
        },
    )
}
