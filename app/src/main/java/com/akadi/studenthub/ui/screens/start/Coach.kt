package com.akadi.studenthub.ui.screens.start

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.akadi.studenthub.ui.components.OutlinedButton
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
import com.akadi.studenthub.ui.components.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.akadi.studenthub.ui.components.TextButton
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
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.akadi.studenthub.data.AkadiState
import com.akadi.studenthub.ui.shapes.ShapeBadge
import com.akadi.studenthub.ui.shapes.SubjectShape
import com.akadi.studenthub.ui.theme.AkColor

/** Things a student does that the tutorial waits for. Screens report them through [LocalCoach]. */
enum class CoachEvent {
    TermCreated, SubjectAdded, ClassSaved, DatesSaved, GradeSet, TargetPicked, DropAsked,
    FinishAsked, ScopeChanged, WorkSaved, WorkTicked, FocusStarted, SettingChanged,
}

/** Where "Show me" takes the student for a step. */
enum class CoachPlace { NewTerm, Subjects, AddSubject, Subject, MidtermOnlySubject, Home, Tasks, Focus, Profile }

/** Controls the guide points at. Screens mark them with [coachTarget]; a tab is "tab." and its route. */
object Target {
    const val StartTerm = "term.start"
    const val TermForm = "term.form"
    const val TermChip = "term.chip"
    const val TermDates = "term.dates"
    const val FinishTerm = "term.finish"
    const val AddSubject = "subject.add"
    const val SubjectForm = "subject.form"
    const val SubjectRow = "subject.row"
    const val Midterm = "subject.midterm"
    const val AimFor = "subject.aim"
    const val Drop = "subject.drop"
    const val Gwa = "home.gwa"
    const val AddToSchedule = "schedule.add"
    const val Views = "schedule.views"
    const val ClassForm = "schedule.class"
    const val WorkForm = "schedule.work"
    const val Tick = "schedule.tick"
    const val FocusSetup = "focus.setup"
    const val Weights = "profile.weights"
    fun tab(route: String) = "tab.$route"
}

/** One thing to do within a step. The student is on it while one of its [targets] is on screen. */
data class CoachPart(val text: String, val targets: Set<String>)

private fun part(text: String, vararg targets: String) = CoachPart(text, targets.toSet())
private fun open(route: String, label: String) = part("Open $label", Target.tab(route))

/**
 * One tutorial step: the student does it in the real app, and it's done when [event] happens.
 * [parts] are its checklist. [note] is anything worth knowing that isn't a thing to tap.
 * Steps that would change records (drop, finish) only ask the student to open the control and cancel.
 * [already] skips a step the student has clearly done before, for example on a replay.
 */
data class CoachStep(
    val event: CoachEvent,
    val title: String,
    val parts: List<CoachPart>,
    val place: CoachPlace,
    val note: String = "",
    val already: (AkadiState) -> Boolean = { false },
)

/** Reports a [CoachEvent]; a no-op outside the app, such as in previews and screen tests. */
val LocalCoach = staticCompositionLocalOf<(CoachEvent) -> Unit> { {} }

val COACH_STEPS = listOf(
    CoachStep(
        CoachEvent.TermCreated, "Start your semester",
        listOf(
            part("Tap Start a semester", Target.StartTerm),
            part("Pick the semester and school year, then Create", Target.TermForm),
        ),
        CoachPlace.NewTerm, already = { it.currentOrNull != null },
    ),
    CoachStep(
        CoachEvent.SubjectAdded, "Add a subject",
        listOf(
            part("Tap Add subject", Target.AddSubject),
            part("Give it a name, code and units, then Add subject", Target.SubjectForm),
        ),
        CoachPlace.AddSubject, note = "Each subject gets its own shape and colour.",
        already = { s -> s.currentOrNull?.subjects?.isNotEmpty() == true },
    ),
    CoachStep(
        CoachEvent.ClassSaved, "Add its class times",
        listOf(
            open("schedule", "Schedule"),
            part("Tap +", Target.AddToSchedule),
            part("On Class, pick its days and times, then Save", Target.ClassForm),
        ),
        CoachPlace.Tasks, note = "Akadi reminds you before each class.",
        already = { it.classTimes.isNotEmpty() },
    ),
    CoachStep(
        CoachEvent.DatesSaved, "Set your semester's dates",
        listOf(
            open("subjects", "Subjects"),
            part("Tap the semester next to the title", Target.TermChip),
            part("Tap Add semester dates, pick a start and an end, then Save dates", Target.TermDates),
        ),
        CoachPlace.Subjects, note = "Both are optional.",
        already = { s -> s.currentOrNull?.let { it.startsOn != null || it.endsOn != null } == true },
    ),
    CoachStep(
        CoachEvent.GradeSet, "Enter a grade",
        listOf(
            open("subjects", "Subjects"),
            part("Open a subject", Target.SubjectRow),
            part("Tap Midterm grade and pick a grade", Target.Midterm),
        ),
        CoachPlace.Subject,
        note = "1.00 is best and 3.00 passes. INC stays out of your GWA until you record the completion grade.",
        already = { s -> s.currentOrNull?.subjects?.any { it.midterm != null } == true },
    ),
    CoachStep(
        CoachEvent.TargetPicked, "Plan your final",
        listOf(
            open("subjects", "Subjects"),
            part("Open a subject with only a midterm", Target.SubjectRow),
            part("Pick a grade under Aim for", Target.AimFor),
        ),
        CoachPlace.MidtermOnlySubject, note = "Akadi shows the final-term grade you need, or says it's out of reach.",
    ),
    CoachStep(
        CoachEvent.DropAsked, "Dropping a subject",
        listOf(
            open("subjects", "Subjects"),
            part("Open a subject", Target.SubjectRow),
            part("Scroll down, tap Drop subject, then Keep it", Target.Drop),
        ),
        CoachPlace.Subject, note = "A dropped subject is left out of your GWA.",
    ),
    CoachStep(
        CoachEvent.FinishAsked, "Finishing a semester",
        listOf(
            open("subjects", "Subjects"),
            part("Scroll down, tap Finish this semester, then Not yet", Target.FinishTerm),
        ),
        CoachPlace.Subjects, note = "Finishing locks its grades.",
    ),
    CoachStep(
        CoachEvent.ScopeChanged, "See your GWA",
        listOf(
            open("home", "Home"),
            part("Tap the GWA card", Target.Gwa),
        ),
        CoachPlace.Home, note = "It switches between this term and all terms.",
    ),
    CoachStep(
        CoachEvent.WorkSaved, "Add something due",
        listOf(
            open("schedule", "Schedule"),
            part("Tap +", Target.AddToSchedule),
            part("Pick Assignment, Exam or To-do, name it, set its date, then Save", Target.WorkForm),
        ),
        CoachPlace.Tasks, note = "A time and a subject are optional.",
        already = { it.workItems.isNotEmpty() },
    ),
    CoachStep(
        CoachEvent.WorkTicked, "Tick it off",
        listOf(
            open("schedule", "Schedule"),
            part("On Upcoming, tick an item", Target.Views, Target.Tick),
        ),
        CoachPlace.Tasks, note = "Tap again to undo. Exams and quizzes unlock once they start.",
    ),
    CoachStep(
        CoachEvent.FocusStarted, "Focus",
        listOf(
            open("focus", "Focus"),
            part("Pick Pomodoro or Stopwatch, then start", Target.FocusSetup),
        ),
        CoachPlace.Focus, note = "Link a subject if you like. Pause or end it any time.",
        already = { it.focusSessions.isNotEmpty() },
    ),
    CoachStep(
        CoachEvent.SettingChanged, "Make it yours",
        listOf(
            open("profile", "Profile"),
            part("Change the default midterm and final weights", Target.Weights),
        ),
        CoachPlace.Profile, note = "Profile is also where you sign in to back up, send feedback, and replay this guide.",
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

/**
 * The guide's card, shown between the screen and the navigation bar so it never covers a control.
 * [part] is the checklist item the student is on: earlier ones are ticked.
 */
@Composable
fun CoachCard(
    index: Int,
    part: Int,
    onShowMe: () -> Unit,
    onSkipStep: () -> Unit,
    onEnd: () -> Unit,
    modifier: Modifier = Modifier,
    steps: List<CoachStep> = COACH_STEPS,
) {
    val step = steps[index]
    var open by rememberSaveable { mutableStateOf(true) }
    Surface(
        modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).animateContentSize().coachTarget(COACH_UI),
        shape = RoundedCornerShape(20.dp),
        color = AkColor.Inverse,
        contentColor = AkColor.OnInverse,
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Guide ${index + 1} of ${steps.size} · ${step.title}",
                    Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleSmall,
                )
                TextButton(onClick = { open = !open }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (open) "Hide" else "Show", color = AkColor.OnInverse, style = MaterialTheme.typography.labelLarge)
                }
            }
            if (open) {
                Column(Modifier.padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    step.parts.forEachIndexed { i, p -> CheckRow(i, p.text, done = i < part, now = i == part) }
                    if (step.note.isNotEmpty()) Text(step.note, style = MaterialTheme.typography.bodySmall, color = AkColor.InverseMuted)
                }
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

@Composable
private fun CheckRow(i: Int, text: String, done: Boolean, now: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.semantics(mergeDescendants = true) {
            stateDescription = when { done -> "Done"; now -> "Now"; else -> "To do" }
            if (now) liveRegion = LiveRegionMode.Polite
        },
    ) {
        val tint = if (done || now) AkColor.OnInverse else AkColor.InverseMuted
        Box(
            Modifier.size(20.dp)
                .then(if (done) Modifier.background(AkColor.PrimaryLight, CircleShape) else Modifier.border(1.5.dp, tint, CircleShape)),
            contentAlignment = Alignment.Center,
        ) {
            if (done) Icon(Icons.Rounded.Check, contentDescription = null, tint = AkColor.Inverse, modifier = Modifier.size(14.dp))
            else Text("${i + 1}", style = MaterialTheme.typography.labelSmall, color = tint)
        }
        Text(
            text,
            style = if (now) MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold) else MaterialTheme.typography.bodyMedium,
            color = tint,
        )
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
