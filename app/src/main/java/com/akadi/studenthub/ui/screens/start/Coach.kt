package com.akadi.studenthub.ui.screens.start

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.akadi.studenthub.data.AkadiState
import com.akadi.studenthub.ui.shapes.ShapeBadge
import com.akadi.studenthub.ui.shapes.SubjectShape
import com.akadi.studenthub.ui.theme.AkColor

/** Things a student does that the tutorial waits for. Screens report them through [LocalCoach]. */
enum class CoachEvent {
    TermCreated, SubjectAdded, DatesSaved, GradeSet, TargetPicked, DropAsked, FilterChanged,
    FinishAsked, ScopeChanged, WorkSaved, WorkTicked, FocusStarted, SettingChanged,
}

/** Where "Show me" takes the student for a step. */
enum class CoachPlace { NewTerm, Subjects, AddSubject, Subject, MidtermOnlySubject, Home, Tasks, Focus, Profile }

/**
 * One tutorial step: the student does it in the real app, and it's done when [event] happens.
 * Steps that would change records (drop, finish) only ask the student to open the control and cancel.
 * [already] skips a step the student has clearly done before, for example on a replay.
 */
data class CoachStep(
    val event: CoachEvent,
    val title: String,
    val body: String,
    val place: CoachPlace,
    val already: (AkadiState) -> Boolean = { false },
)

/** Reports a [CoachEvent]; a no-op outside the app, such as in previews and screen tests. */
val LocalCoach = staticCompositionLocalOf<(CoachEvent) -> Unit> { {} }

val COACH_STEPS = listOf(
    CoachStep(
        CoachEvent.TermCreated, "Start your semester",
        "Tap Start a semester, pick 1st Sem, 2nd Sem or Midyear and the school year, then Create.",
        CoachPlace.NewTerm, already = { it.currentOrNull != null },
    ),
    CoachStep(
        CoachEvent.SubjectAdded, "Add a subject",
        "Tap Add subject and give it a name, code and units. It gets its own shape and colour.",
        CoachPlace.AddSubject, already = { s -> s.currentOrNull?.subjects?.isNotEmpty() == true },
    ),
    CoachStep(
        CoachEvent.DatesSaved, "Add its dates",
        "On Subjects, tap Add dates under the title, pick a start and an end, then Save dates. Both are optional.",
        CoachPlace.Subjects, already = { s -> s.currentOrNull?.let { it.startsOn != null || it.endsOn != null } == true },
    ),
    CoachStep(
        CoachEvent.GradeSet, "Enter a grade",
        "Open a subject and tap Midterm grade. 1.00 is best and 3.00 passes. If a period is incomplete, pick INC: " +
            "it stays out of your GWA until you record the completion grade.",
        CoachPlace.Subject, already = { s -> s.currentOrNull?.subjects?.any { it.midterm != null } == true },
    ),
    CoachStep(
        CoachEvent.TargetPicked, "Plan your final",
        "On a subject with only a midterm, pick a grade under Aim for. Akadi shows the final-term grade you need, or says it's out of reach.",
        CoachPlace.MidtermOnlySubject,
    ),
    CoachStep(
        CoachEvent.DropAsked, "Dropping a subject",
        "On a subject, scroll down and tap Drop subject to see what it does, then tap Keep it. A dropped subject is left out of your GWA.",
        CoachPlace.Subject,
    ),
    CoachStep(
        CoachEvent.FilterChanged, "Filter your subjects",
        "On Subjects, tap a filter such as Passing, INC or Dropped.",
        CoachPlace.Subjects,
    ),
    CoachStep(
        CoachEvent.FinishAsked, "Finishing a semester",
        "At the bottom of Subjects, tap Finish this semester to see what it does, then Not yet. Finishing locks its grades.",
        CoachPlace.Subjects,
    ),
    CoachStep(
        CoachEvent.ScopeChanged, "See your GWA",
        "On Home, tap the GWA card to switch between this term and all terms.",
        CoachPlace.Home,
    ),
    CoachStep(
        CoachEvent.WorkSaved, "Add something due",
        "On Tasks, add a task, deadline, exam or quiz with its date. A time and a subject are optional.",
        CoachPlace.Tasks, already = { it.workItems.isNotEmpty() },
    ),
    CoachStep(
        CoachEvent.WorkTicked, "Tick it off",
        "Tick an item when it's done, and tap again to undo. Exams and quizzes unlock once they start.",
        CoachPlace.Tasks,
    ),
    CoachStep(
        CoachEvent.FocusStarted, "Focus",
        "Pick Pomodoro or Stopwatch, link a subject if you like, and start. Pause or end it any time.",
        CoachPlace.Focus, already = { it.focusSessions.isNotEmpty() },
    ),
    CoachStep(
        CoachEvent.SettingChanged, "Make it yours",
        "In Profile, change the default midterm and final weights. Profile is also where you sign in to back up, send feedback, and replay this tutorial.",
        CoachPlace.Profile,
    ),
)

/** The step to show from [index] on: steps the records already show as done are skipped. Returns the size when finished. */
fun nextCoachStep(index: Int, state: AkadiState?, steps: List<CoachStep> = COACH_STEPS): Int {
    var i = index
    while (i < steps.size && state != null && steps[i].already(state)) i++
    return i
}

@Composable
fun CoachWelcome(onStart: () -> Unit, onSkip: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ShapeBadge(SubjectShape.Cookie, 112.dp) {
            Text("hi", style = MaterialTheme.typography.titleLarge, color = SubjectShape.Cookie.onFill)
        }
        Spacer(Modifier.size(24.dp))
        Text("Welcome to Akadi", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.size(8.dp))
        Text(
            "Learn it by doing it. A short guide walks you through setting up your semester, grades, tasks and focus timer, " +
                "one step at a time, in the app itself. Grades here are planning estimates, not your official record.",
            style = MaterialTheme.typography.bodyLarge,
            color = AkColor.Muted,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.size(24.dp))
        Button(
            onClick = onStart,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AkColor.Primary),
        ) { Text("Start the guide", style = MaterialTheme.typography.labelLarge) }
        TextButton(onClick = onSkip, modifier = Modifier.heightIn(min = 48.dp)) {
            Text("Skip, I'll explore", style = MaterialTheme.typography.labelLarge, color = AkColor.Primary)
        }
    }
}

/** The guide's card, shown between the screen and the navigation bar so it never covers a control. */
@Composable
fun CoachCard(
    index: Int,
    onShowMe: () -> Unit,
    onSkipStep: () -> Unit,
    onEnd: () -> Unit,
    modifier: Modifier = Modifier,
    steps: List<CoachStep> = COACH_STEPS,
) {
    val step = steps[index]
    var open by rememberSaveable { mutableStateOf(true) }
    Surface(
        modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).animateContentSize(),
        shape = RoundedCornerShape(20.dp),
        color = AkColor.Inverse,
        contentColor = AkColor.OnInverse,
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Guide ${index + 1} of ${steps.size} · ${step.title}",
                    Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite; heading() },
                    style = MaterialTheme.typography.titleSmall,
                )
                TextButton(onClick = { open = !open }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (open) "Hide" else "Show", color = AkColor.OnInverse, style = MaterialTheme.typography.labelLarge)
                }
            }
            if (open) {
                Text(step.body, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(end = 8.dp))
                Row {
                    TextButton(onClick = onShowMe, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Show me", color = AkColor.PrimaryLight, style = MaterialTheme.typography.labelLarge)
                    }
                    TextButton(onClick = onSkipStep, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Skip step", color = AkColor.OnInverse, style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onEnd, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("End guide", color = AkColor.OnInverse, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

/**
 * The guide's last screen. Creating an account is optional, so "Not now" is the same size as the main
 * action: the NPC's deceptive-design advisory forbids making refusal harder to find.
 */
@Composable
fun CoachAccount(configured: Boolean, onCreate: () -> Unit, onNotNow: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ShapeBadge(SubjectShape.Arch, 112.dp) {
            Text("✓", style = MaterialTheme.typography.titleLarge, color = SubjectShape.Arch.onFill)
        }
        Spacer(Modifier.size(24.dp))
        Text("You've seen it all", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.size(8.dp))
        Text(
            "Create a free account to back up your records and keep them in sync, so a lost or new phone doesn't mean " +
                "starting over. It's optional: Akadi works fully without one, and your records stay on this phone.",
            style = MaterialTheme.typography.bodyLarge,
            color = AkColor.Muted,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.size(24.dp))
        if (configured) {
            Button(
                onClick = onCreate,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AkColor.Primary),
            ) { Text("Create my account", style = MaterialTheme.typography.labelLarge) }
            Spacer(Modifier.size(12.dp))
        } else {
            Text("Accounts aren't set up in this build yet.", style = MaterialTheme.typography.bodyMedium, color = AkColor.Muted, textAlign = TextAlign.Center)
            Spacer(Modifier.size(12.dp))
        }
        OutlinedButton(onClick = onNotNow, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text(if (configured) "Not now" else "Finish", style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.size(12.dp))
        Text("You can create one later in Profile.", style = MaterialTheme.typography.bodySmall, color = AkColor.Muted)
    }
}
