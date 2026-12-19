package com.akadi.studenthub.ui.screens.start

import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.FlowRow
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
    SubjectAdded, ClassSaved, TermChanged, GradeSet, TargetPicked, DropAsked,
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
    const val SubjectMenu = "subject.menu"
    const val Scores = "subject.scores"
    const val ScoreForm = "subject.scoreform"
    const val AimFor = "subject.aim"
    const val Drop = "subject.drop"
    const val Gwa = "home.gwa"
    const val AddToSchedule = "schedule.add"
    const val Views = "schedule.views"
    const val ClassTab = "schedule.classtab"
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
 * One tutorial step, shown on the guide's sample semester. Trying it ([event]) or tapping Next
 * moves on, so no step ever waits on the student's own records. [parts] are its checklist;
 * [note] is anything worth knowing that isn't a thing to tap.
 */
data class CoachStep(
    val event: CoachEvent,
    val title: String,
    val parts: List<CoachPart>,
    val place: CoachPlace,
    val note: String = "",
)

/** Reports a [CoachEvent]; a no-op outside the app, such as in previews and screen tests. */
val LocalCoach = staticCompositionLocalOf<(CoachEvent) -> Unit> { {} }

val COACH_STEPS = listOf(
    CoachStep(
        CoachEvent.TermChanged, "Your semester",
        listOf(
            open("subjects", "Subjects"),
            part("Tap the semester next to the title", Target.TermChip),
            part("Switch semesters, or add its dates", Target.TermDates),
        ),
        CoachPlace.Subjects, note = "Dates are optional. They show your semester progress on Profile, and stop class reminders when it ends.",
    ),
    CoachStep(
        CoachEvent.SubjectAdded, "Add a subject",
        listOf(
            open("subjects", "Subjects"),
            part("Tap Add subject", Target.AddSubject),
            part("Give it a name, code and units, then Add subject", Target.SubjectForm),
        ),
        CoachPlace.AddSubject, note = "Each subject gets its own shape and colour.",
    ),
    CoachStep(
        CoachEvent.ClassSaved, "Class times",
        listOf(
            open("schedule", "Schedule"),
            part("Tap +", Target.AddToSchedule),
            part("Switch to Class", Target.ClassTab),
            part("Pick its days and times, then Save", Target.ClassForm),
        ),
        CoachPlace.Tasks, note = "Akadi reminds you before each class.",
    ),
    CoachStep(
        CoachEvent.GradeSet, "Enter your scores",
        listOf(
            open("subjects", "Subjects"),
            part("Open a subject", Target.SubjectRow),
            part("Scroll down and tap Open score tracker", Target.Scores),
            part("Add a score, like 45 out of 50, then Done", Target.ScoreForm),
        ),
        CoachPlace.Subject,
        note = "Akadi works out your grade from them. Only have the grade, or an INC? Use Set grade or INC in the subject's settings.",
    ),
    CoachStep(
        CoachEvent.TargetPicked, "Plan your final",
        listOf(
            open("subjects", "Subjects"),
            part("Open Calculus II, which has only a midterm", Target.SubjectRow),
            part("Tap the settings button at the top", Target.SubjectMenu),
            part("Tap Aim for and pick a grade", Target.AimFor),
        ),
        CoachPlace.MidtermOnlySubject, note = "Akadi shows the final grade you need, or says it's out of reach.",
    ),
    CoachStep(
        CoachEvent.DropAsked, "Dropping a subject",
        listOf(
            open("subjects", "Subjects"),
            part("Open a subject", Target.SubjectRow),
            part("Tap the settings button at the top", Target.SubjectMenu),
            part("Tap Drop subject", Target.Drop),
        ),
        CoachPlace.Subject, note = "A dropped subject is left out of your GWA. Go ahead and try it: this is only the sample.",
    ),
    CoachStep(
        CoachEvent.FinishAsked, "Finishing a semester",
        listOf(
            open("subjects", "Subjects"),
            part("Scroll down and tap Finish this semester", Target.FinishTerm),
        ),
        CoachPlace.Subjects, note = "Finishing moves a semester to the archive and locks its grades. It's off for the sample, so tap Not yet.",
    ),
    CoachStep(
        CoachEvent.ScopeChanged, "See your GWA",
        listOf(
            open("home", "Home"),
            part("Tap the GWA card", Target.Gwa),
        ),
        CoachPlace.Home, note = "It switches between this semester and all semesters.",
    ),
    CoachStep(
        CoachEvent.WorkSaved, "Add something due",
        listOf(
            open("schedule", "Schedule"),
            part("Tap +", Target.AddToSchedule),
            part("Pick To-do, Assignment or Exam, name it, set its date, then Save", Target.WorkForm),
        ),
        CoachPlace.Tasks, note = "A time and a subject are optional.",
    ),
    CoachStep(
        CoachEvent.WorkTicked, "Tick it off",
        listOf(
            open("schedule", "Schedule"),
            part("Switch to Upcoming", Target.Views),
            part("Tick an item", Target.Tick),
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
    ),
    CoachStep(
        CoachEvent.SettingChanged, "Make it yours",
        listOf(
            open("profile", "Profile"),
            part("Change the default midterm and final weights", Target.Weights),
        ),
        CoachPlace.Profile, note = "Profile is also where you sign in to back up. Its settings button has sounds, text size, feedback and this guide. These are your own, not the sample's.",
    ),
)

@Composable
fun CoachWelcome(onStart: () -> Unit, onSkip: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Column(
        modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 24.dp),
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
            "A short guide shows you around with a sample semester: grades, classes, things due and the focus timer, " +
                "one step at a time. Try anything, or just tap Next. The sample is removed when the guide ends. " +
                "Grades here are planning estimates, not your official record.",
            style = MaterialTheme.typography.bodyLarge,
            color = AkColor.Muted,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.size(24.dp))
        Button(
            onClick = onStart,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AkColor.Primary),
        ) { Text("Start the guide", style = MaterialTheme.typography.labelLarge) }
        TextButton(onClick = onSkip, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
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
    onNext: () -> Unit,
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
                // With large text the list scrolls, so the buttons below always fit.
                val most = with(LocalDensity.current) { (LocalWindowInfo.current.containerSize.height * 0.4f).toDp() }
                Column(Modifier.padding(end = 8.dp).heightIn(max = most).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    step.parts.forEachIndexed { i, p -> CheckRow(i, p.text, done = i < part, now = i == part) }
                    if (step.note.isNotEmpty()) Text(step.note, style = MaterialTheme.typography.bodySmall, color = AkColor.InverseMuted)
                    Text("Sample semester · removed when the guide ends", style = MaterialTheme.typography.labelSmall, color = AkColor.PrimaryLight)
                }
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
                    Row {
                        TextButton(onClick = onShowMe, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("Show me", color = AkColor.PrimaryLight, style = MaterialTheme.typography.labelLarge)
                        }
                        TextButton(onClick = onEnd, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("End guide", color = AkColor.OnInverse, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    Button(
                        onClick = onNext,
                        modifier = Modifier.padding(end = 4.dp).heightIn(min = 48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AkColor.Primary),
                    ) { Text(if (index == steps.lastIndex) "Finish" else "Next", style = MaterialTheme.typography.labelLarge) }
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
fun CoachAccount(configured: Boolean, onCreate: () -> Unit, onSignIn: () -> Unit, onNotNow: () -> Unit, modifier: Modifier = Modifier) {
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
            OutlinedButton(onClick = onSignIn, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text("I already have one", style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.size(12.dp))
        } else {
            Text("Accounts aren't set up in this build yet.", style = MaterialTheme.typography.bodyMedium, color = AkColor.Muted, textAlign = TextAlign.Center)
            Spacer(Modifier.size(12.dp))
        }
        TextButton(onClick = onNotNow, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text(if (configured) "Not now" else "Finish", style = MaterialTheme.typography.labelLarge, color = AkColor.Primary)
        }
        Text("You can do this later in Profile.", style = MaterialTheme.typography.bodySmall, color = AkColor.Muted)
    }
}
