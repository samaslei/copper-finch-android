package com.akadi.studenthub.ui.screens.start

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import com.akadi.studenthub.ui.components.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.akadi.studenthub.ui.components.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.akadi.studenthub.data.Term
import com.akadi.studenthub.data.label
import com.akadi.studenthub.data.validateNewTerm
import com.akadi.studenthub.grading.Semester
import com.akadi.studenthub.grading.TermKey
import com.akadi.studenthub.ui.components.MorphChip
import com.akadi.studenthub.ui.screens.subject.AkSheet
import com.akadi.studenthub.ui.screens.subject.Stepper
import com.akadi.studenthub.ui.shapes.ShapeBadge
import com.akadi.studenthub.ui.shapes.SubjectShape
import com.akadi.studenthub.ui.theme.AkColor
import com.akadi.studenthub.ui.theme.AkadiTheme
import java.time.LocalDate

/** Full-screen message with one main action, used for every empty and error state. */
@Composable
fun EmptyState(
    shape: SubjectShape,
    title: String,
    body: String,
    action: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    secondary: String? = null,
    onSecondary: () -> Unit = {},
    actionTarget: String? = null,
) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ShapeBadge(shape, 96.dp)
        Spacer(Modifier.size(24.dp))
        Text(title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.size(8.dp))
        Text(body, style = MaterialTheme.typography.bodyLarge, color = AkColor.Muted, textAlign = TextAlign.Center)
        Spacer(Modifier.size(24.dp))
        Button(
            onClick = onAction,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).then(if (actionTarget != null) Modifier.coachTarget(actionTarget) else Modifier),
            colors = ButtonDefaults.buttonColors(containerColor = AkColor.Primary),
        ) { Text(action, style = MaterialTheme.typography.labelLarge) }
        if (secondary != null) {
            TextButton(onClick = onSecondary, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(secondary, style = MaterialTheme.typography.labelLarge, color = AkColor.Primary)
            }
        }
    }
}

@Composable
fun LoadingState(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = AkColor.Primary, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
}

@Composable
fun NoTermState(onStartTerm: () -> Unit, onLoadSample: (() -> Unit)?, modifier: Modifier = Modifier) = EmptyState(
    shape = SubjectShape.Cookie,
    title = "Start your semester",
    body = "Add a semester, then its subjects. Everything stays on this phone until you choose to sign in.",
    action = "Start a semester",
    onAction = onStartTerm,
    secondary = if (onLoadSample != null) "Load sample semesters" else null,
    onSecondary = { onLoadSample?.invoke() },
    modifier = modifier,
    actionTarget = Target.StartTerm,
)

@Composable
fun NoSubjectsState(term: Term, onAddSubject: () -> Unit, modifier: Modifier = Modifier) = EmptyState(
    shape = SubjectShape.Clover,
    title = "No subjects in ${term.label} yet",
    body = "Add each subject with its units. Grades come later, whenever you get them.",
    action = "Add a subject",
    onAction = onAddSubject,
    modifier = modifier,
    actionTarget = Target.AddSubject,
)

/** The school year a new semester most likely belongs to: June starts a new one. */
fun defaultSchoolYear(today: LocalDate = LocalDate.now()): Int =
    if (today.monthValue >= 6) today.year else today.year - 1

@Composable
fun NewTermSheet(existing: List<Term>, onCreate: (TermKey) -> Unit, onDismiss: () -> Unit) {
    var year by rememberSaveable { mutableIntStateOf(defaultSchoolYear()) }
    var semester by rememberSaveable { mutableStateOf(Semester.FIRST) }
    val key = TermKey(year, semester)
    val error = validateNewTerm(key, existing)

    AkSheet("New semester", onDismiss) {
        Row(Modifier.coachTarget(Target.TermForm), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Semester.entries.forEach { s ->
                MorphChip(
                    label = when (s) {
                        Semester.FIRST -> "1st Sem"
                        Semester.SECOND -> "2nd Sem"
                        Semester.MIDYEAR -> "Midyear"
                    },
                    selected = s == semester,
                    onClick = { semester = s },
                    modifier = Modifier.weight(1f),
                    minHeight = 48.dp,
                )
            }
        }
        Surface(shape = RoundedCornerShape(24.dp), color = AkColor.SurfaceLow) {
            Row(
                Modifier.fillMaxWidth().padding(start = 18.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                    Text(key.label(), style = MaterialTheme.typography.titleLarge)
                    Text("school year", style = MaterialTheme.typography.bodySmall, color = AkColor.Muted)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Stepper("−", "Earlier school year", enabled = year > 2000) { year-- }
                    Stepper("+", "Later school year", enabled = year < 2100) { year++ }
                }
            }
        }
        if (error != null) {
            Text(error, style = MaterialTheme.typography.bodyMedium, color = AkColor.Error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        Text(
            "It becomes your current semester. You can finish it later to lock its grades.",
            style = MaterialTheme.typography.bodyMedium,
            color = AkColor.Muted,
        )
        Button(
            onClick = { onCreate(key) },
            enabled = error == null,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AkColor.Primary),
        ) { Text("Create ${key.label()}", style = MaterialTheme.typography.labelLarge) }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFF8F5, widthDp = 412, heightDp = 700)
@Composable
private fun NoTermPreview() {
    AkadiTheme { NoTermState(onStartTerm = {}, onLoadSample = {}) }
}
