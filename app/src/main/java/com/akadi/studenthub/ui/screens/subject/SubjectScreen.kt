package com.akadi.studenthub.ui.screens.subject

import com.akadi.studenthub.ui.screens.start.Target
import com.akadi.studenthub.ui.screens.start.coachTarget
import com.akadi.studenthub.ui.components.RollingText
import com.akadi.studenthub.ui.screens.start.LocalCoach
import com.akadi.studenthub.ui.screens.start.CoachEvent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.AlertDialog
import com.akadi.studenthub.ui.components.Button
import androidx.compose.material3.ButtonDefaults
import com.akadi.studenthub.ui.components.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.akadi.studenthub.ui.components.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.akadi.studenthub.data.AkadiState
import com.akadi.studenthub.data.SampleData
import com.akadi.studenthub.data.ScorePeriod
import com.akadi.studenthub.data.ScoreSheet
import com.akadi.studenthub.data.Subject
import com.akadi.studenthub.data.SubjectState
import com.akadi.studenthub.grading.GradingEngine
import com.akadi.studenthub.grading.NeededStatus
import com.akadi.studenthub.grading.PeriodGrade
import com.akadi.studenthub.grading.Weights
import com.akadi.studenthub.ui.components.MetaTag
import com.akadi.studenthub.ui.components.MorphChip
import com.akadi.studenthub.ui.components.SectionCard
import com.akadi.studenthub.ui.components.gradeText
import com.akadi.studenthub.ui.shapes.ShapeBadge
import com.akadi.studenthub.ui.theme.AkColor
import com.akadi.studenthub.ui.theme.AkadiTheme
import java.math.BigDecimal

/** Callbacks into the store, so the screen stays previewable. */
data class SubjectActions(
    val setMidterm: (String, PeriodGrade?) -> Unit = { _, _ -> },
    val setFinal: (String, PeriodGrade?) -> Unit = { _, _ -> },
    val resolveInc: (String, PeriodGrade.Value) -> Unit = { _, _ -> },
    val setWeights: (String, Weights) -> Unit = { _, _ -> },
    val setDropped: (String, Boolean) -> Unit = { _, _ -> },
    val edit: (String) -> Unit = {},
    val delete: (String) -> Unit = {},
    val saveScores: (String, ScoreSheet) -> Unit = { _, _ -> },
)

private enum class SheetKind { None, Grade, AimFor, Completion, Weights, Scores, Permutation }

@Composable
fun SubjectScreen(
    state: AkadiState,
    startId: String,
    actions: SubjectActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var currentId by rememberSaveable { mutableStateOf(startId) }
    val subject = state.subject(currentId) ?: return
    val term = state.termOf(subject.id) ?: return
    val locked = term.archived
    var sheet by rememberSaveable { mutableStateOf(SheetKind.None) }
    var askDrop by rememberSaveable { mutableStateOf(false) }
    val coach = LocalCoach.current
    var askDelete by rememberSaveable { mutableStateOf(false) }
    val defaultTarget = (subject.midterm as? PeriodGrade.Value)?.grade
        ?.let { GradingEngine.nextMilestoneUp(it) } ?: GradingEngine.GRADE_3_00
    var targetText by rememberSaveable(subject.id) { mutableStateOf(defaultTarget.gradeText()) }
    val target = BigDecimal(targetText)
    val scores = state.scores[subject.id]

    Column(modifier.fillMaxSize()) {
        TopRow(term.subjects, subject, onBack, onPick = { currentId = it; sheet = SheetKind.None }) {
            if (!locked) SubjectMenu(
                subject,
                target,
                onOpen = { sheet = it },
                onEdit = { actions.edit(subject.id) },
                onDrop = { askDrop = true; coach(CoachEvent.DropAsked) },
                onDelete = { askDelete = true },
            )
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // The weights tag only shows when the menu doesn't have them.
            Header(subject, showWeights = locked || subject.status == SubjectState.Dropped)
            if (locked) com.akadi.studenthub.ui.screens.subjects.LockedBanner()
            Hero(subject, target)
            if (subject.status != SubjectState.Dropped) {
                GradeCards(subject, scores)
            }
            when (subject.status) {
                SubjectState.Graded -> Breakdown(subject)
                SubjectState.Inc -> IncCard(onResolve = { sheet = SheetKind.Completion })
                SubjectState.Dropped -> DroppedCard(onUndo = if (locked) null else { { actions.setDropped(subject.id, false) } })
                SubjectState.Ungraded, SubjectState.MidtermOnly -> Unit
            }
            if (subject.status != SubjectState.Dropped && (scores != null || !locked)) {
                ScoresCard(scores ?: ScoreSheet(), onOpen = if (locked) null else { { sheet = SheetKind.Scores } })
            }
            Text(
                "Rounded half-up to the hundredth. A planning estimate, not your official grade.",
                Modifier.padding(horizontal = 4.dp),
                style = MaterialTheme.typography.bodySmall,
                color = AkColor.Muted,
            )
        }
    }

    when (sheet) {
        SheetKind.Grade -> {
            var midterm by rememberSaveable(subject.id) { mutableStateOf(subject.midterm == null || subject.final != null) }
            val set = if (midterm) actions.setMidterm else actions.setFinal
            val current = if (midterm) subject.midterm else subject.final
            GradePickerSheet(
                title = "Set grade or INC",
                current = current,
                allowInc = true,
                onClear = current?.let { { set(subject.id, null); sheet = SheetKind.None } },
                onPick = { set(subject.id, it); sheet = SheetKind.None },
                onDismiss = { sheet = SheetKind.None },
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MorphChip("Midterm", selected = midterm, onClick = { midterm = true }, modifier = Modifier.weight(1f))
                    MorphChip("Final", selected = !midterm, onClick = { midterm = false }, modifier = Modifier.weight(1f))
                }
                val fromScores = scores?.let { it.term(if (midterm) ScorePeriod.Midterm else ScorePeriod.Finals).percent } != null
                if (fromScores) Text(
                    "This grade comes from your scores. One you set here stays until you change them.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        SheetKind.AimFor -> AimForSheet(
            subject, target,
            onTarget = { targetText = it.gradeText(); coach(CoachEvent.TargetPicked); sheet = SheetKind.None },
            onDismiss = { sheet = SheetKind.None },
        )
        SheetKind.Completion -> GradePickerSheet(
            title = "Completion grade",
            current = null,
            allowInc = false,
            onClear = null,
            onPick = { (it as? PeriodGrade.Value)?.let { v -> actions.resolveInc(subject.id, v) }; sheet = SheetKind.None },
            onDismiss = { sheet = SheetKind.None },
        )
        SheetKind.Weights -> WeightsSheet(
            subjectName = subject.name,
            weights = subject.weights,
            onChange = { actions.setWeights(subject.id, it) },
            onDismiss = { sheet = SheetKind.None },
        )
        SheetKind.Scores -> ScoreTrackerSheet(
            subjectName = subject.name,
            sheet = scores ?: ScoreSheet(),
            onChange = { actions.saveScores(subject.id, it) },
            onDismiss = { sheet = SheetKind.None },
        )
        SheetKind.Permutation -> ScaleDialog(
            scale = (scores ?: ScoreSheet()).scale,
            note = "The percent you need for each grade in ${subject.name}.",
            onSave = { actions.saveScores(subject.id, (scores ?: ScoreSheet()).copy(scale = it)); sheet = SheetKind.None },
            onDismiss = { sheet = SheetKind.None },
        )
        SheetKind.None -> Unit
    }

    if (askDelete) {
        AlertDialog(
            onDismissRequest = { askDelete = false },
            title = { Text("Delete ${subject.name}?") },
            text = { Text("It and its grades leave this semester and your GWA. To keep it out of your GWA but on record, drop it instead.") },
            confirmButton = {
                TextButton(onClick = { askDelete = false; actions.delete(subject.id) }) {
                    Text("Delete", color = AkColor.Error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { askDelete = false }) { Text("Keep it") } },
            containerColor = AkColor.Bg,
        )
    }

    if (askDrop) {
        AlertDialog(
            onDismissRequest = { askDrop = false },
            title = { Text("Drop ${subject.name}?") },
            text = { Text("It leaves your GWA and shows as DRP. Grades are kept, and you can undo this until the semester is archived.") },
            confirmButton = {
                TextButton(onClick = { actions.setDropped(subject.id, true); askDrop = false }) {
                    Text("Drop", color = AkColor.Error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { askDrop = false }) { Text("Keep it") } },
            containerColor = AkColor.Bg,
        )
    }
}

internal fun weightsText(w: Weights) =
    "${w.midterm.stripTrailingZeros().toPlainString()} / ${w.final.stripTrailingZeros().toPlainString()}"

@Composable
private fun TopRow(subjects: List<Subject>, subject: Subject, onBack: () -> Unit, onPick: (String) -> Unit, menu: @Composable () -> Unit) {
    val scroll = rememberScrollState()
    val index = subjects.indexOfFirst { it.id == subject.id }
    // Scrolling by the open subject's share of the row always leaves its icon fully in view.
    LaunchedEffect(index, scroll.maxValue) {
        // maxValue is Int.MAX_VALUE until the row is laid out.
        if (scroll.maxValue in 1 until Int.MAX_VALUE) scroll.animateScrollTo(scroll.maxValue * index / (subjects.size - 1))
    }
    Row(
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onBack,
            colors = IconButtonDefaults.iconButtonColors(containerColor = AkColor.Surface, contentColor = AkColor.Ink),
        ) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back to subjects") }
        Row(
            Modifier.weight(1f).padding(start = 12.dp).horizontalScroll(scroll),
            horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.End),
        ) {
            subjects.forEach { s ->
                val on = s.id == subject.id
                Surface(
                    onClick = { onPick(s.id) },
                    modifier = Modifier
                        .size(48.dp)
                        .semantics {
                            selected = on
                            contentDescription = s.name + if (s.dropped) ", dropped" else ""
                        },
                    shape = RoundedCornerShape(16.dp),
                    color = if (on) AkColor.Inverse else Color.Transparent,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        ShapeBadge(s.shape, 30.dp, alpha = if (s.dropped && !on) 0.45f else 1f)
                    }
                }
            }
        }
        menu()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Header(subject: Subject, showWeights: Boolean) {
    Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(subject.name, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MetaTag(subject.code)
            MetaTag("${subject.units} units")
            if (showWeights) MetaTag(weightsText(subject.weights))
        }
    }
}

private data class HeroText(val kicker: String?, val value: String, val title: String, val line: String)

private fun heroText(s: Subject, target: BigDecimal): HeroText = when (s.status) {
    SubjectState.Dropped -> HeroText(null, "DRP", "Dropped", "Left out of your GWA.")
    SubjectState.Inc -> HeroText(null, "INC", "Pending", "Not in your GWA until it’s completed.")
    SubjectState.Ungraded -> HeroText(null, "—", "No grades yet", "Add your midterm scores to start planning.")
    SubjectState.Graded -> {
        val r = s.result
        HeroText(
            "FINAL", r.finalGrade!!.gradeText(),
            if (r.isPassing == true) "Passed" else "Not passed",
            "${s.units} units count toward your GWA.",
        )
    }
    SubjectState.MidtermOnly -> {
        val mid = (s.midterm as PeriodGrade.Value).grade
        val need = GradingEngine.neededFinalGrade(mid, target, s.weights)
        val (value, line) = when (need.status) {
            NeededStatus.REACHABLE -> {
                val give = need.releasable!!
                val lands = GradingEngine.subjectGrade(s.midterm, PeriodGrade.Value(give), s.weights).finalGrade!!
                give.gradeText() to
                    "That or better on the final lands you at ${lands.gradeText()}. Exactly ${need.neededGrade!!.gradeText()} meets it."
            }
            NeededStatus.ANY_PASSING_GRADE -> "Pass" to "Even a 3.00 final keeps you at or above ${target.gradeText()}."
            NeededStatus.NOT_REACHABLE -> {
                val best = GradingEngine.subjectGrade(s.midterm, PeriodGrade.Value(GradingEngine.GRADE_1_00), s.weights).finalGrade!!
                "—" to "Out of reach. A perfect 1.00 final gives ${best.gradeText()}. Try a lower target."
            }
        }
        HeroText(if (need.status == NeededStatus.REACHABLE) "NEED" else null, value, "Aiming for ${target.gradeText()}", line)
    }
}

@Composable
private fun Hero(subject: Subject, target: BigDecimal) {
    val h = heroText(subject, target)
    Surface(shape = RoundedCornerShape(32.dp), color = subject.shape.soft, contentColor = subject.shape.onSoft) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 16.dp, top = 14.dp, bottom = 14.dp)
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ShapeBadge(subject.shape, 112.dp) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (h.kicker != null) Text(h.kicker, style = MaterialTheme.typography.labelSmall, color = subject.shape.onFill)
                    RollingText(h.value, MaterialTheme.typography.headlineMedium, color = subject.shape.onFill)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(h.title, style = MaterialTheme.typography.headlineSmall)
                Text(h.line, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** Everything that changes the subject but isn't needed on most visits. */
@Composable
private fun SubjectMenu(subject: Subject, target: BigDecimal, onOpen: (SheetKind) -> Unit, onEdit: () -> Unit, onDrop: () -> Unit, onDelete: () -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    @Composable
    fun Item(label: String, value: String? = null, color: Color = AkColor.Ink, enabled: Boolean = true, modifier: Modifier = Modifier, onClick: () -> Unit) =
        DropdownMenuItem(
            text = { Text(label, style = MaterialTheme.typography.labelLarge) },
            trailingIcon = value?.let { { Text(it, style = MaterialTheme.typography.labelMedium) } },
            onClick = { open = false; onClick() },
            enabled = enabled,
            modifier = modifier,
            colors = MenuDefaults.itemColors(textColor = color, trailingIconColor = AkColor.Muted),
        )
    Box(Modifier.padding(start = 8.dp)) {
        IconButton(
            onClick = { open = true },
            modifier = Modifier.coachTarget(Target.SubjectMenu),
            colors = IconButtonDefaults.iconButtonColors(containerColor = AkColor.Surface, contentColor = AkColor.Ink),
        ) { Icon(Icons.Outlined.MoreVert, contentDescription = "More for ${subject.name}") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, shape = RoundedCornerShape(20.dp), containerColor = AkColor.Bg) {
            if (!subject.dropped) {
                val canAim = subject.status == SubjectState.MidtermOnly
                val aim = when {
                    canAim -> target.gradeText()
                    subject.status == SubjectState.Ungraded -> "Needs a midterm"
                    else -> null
                }
                Item("Aim for", aim, enabled = canAim, modifier = Modifier.coachTarget(Target.AimFor)) { onOpen(SheetKind.AimFor) }
                Item("Weights", weightsText(subject.weights)) { onOpen(SheetKind.Weights) }
                Item("Edit permutation") { onOpen(SheetKind.Permutation) }
                Item("Set grade or INC") { onOpen(SheetKind.Grade) }
            }
            Item("Edit subject", onClick = onEdit)
            HorizontalDivider(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), color = AkColor.Outline)
            if (!subject.dropped) Item("Drop subject…", color = AkColor.Muted, modifier = Modifier.coachTarget(Target.Drop), onClick = onDrop)
            Item("Delete subject…", color = AkColor.Error, onClick = onDelete)
        }
    }
}

@Composable
private fun GradeCards(subject: Subject, scores: ScoreSheet?) {
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GradeCard("Midterm · ${subject.weights.midterm.stripTrailingZeros().toPlainString()}%", subject.midterm, scores, ScorePeriod.Midterm, Modifier.weight(1f))
        GradeCard("Final · ${subject.weights.final.stripTrailingZeros().toPlainString()}%", subject.final, scores, ScorePeriod.Finals, Modifier.weight(1f))
    }
}

/** View only: the grade comes from the score tracker, or from Set grade or INC in the menu. */
@Composable
private fun GradeCard(label: String, grade: PeriodGrade?, scores: ScoreSheet?, period: ScorePeriod, modifier: Modifier) {
    val isInc = grade == PeriodGrade.Inc
    val percent = scores?.term(period)?.percent
    val source = when {
        grade == null -> "No scores yet"
        isInc -> "Pending"
        percent != null && grade == PeriodGrade.Value(scores.scale.grade(percent)) -> "${percentText(percent)} from scores"
        else -> "Set by you"
    }
    Surface(
        modifier = modifier.fillMaxHeight().semantics(mergeDescendants = true) {}.then(if (grade == null) Modifier.dashedBorder(AkColor.Outline, 28.dp) else Modifier),
        shape = RoundedCornerShape(28.dp),
        color = if (isInc) AkColor.IncContainer else if (grade == null) Color.Transparent else AkColor.SurfaceLow,
        contentColor = if (isInc) AkColor.OnIncContainer else AkColor.Ink,
    ) {
        val quiet = if (isInc) AkColor.OnIncContainer else AkColor.Muted
        Column(Modifier.padding(vertical = 14.dp, horizontal = 10.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = quiet)
            Text(grade?.gradeText() ?: "—", style = MaterialTheme.typography.displaySmall)
            Text(source, style = MaterialTheme.typography.labelMedium, color = quiet, textAlign = TextAlign.Center)
        }
    }
}

private fun Modifier.dashedBorder(color: Color, radius: Dp) = drawBehind {
    val stroke = 2.dp.toPx()
    drawRoundRect(
        color = color,
        cornerRadius = CornerRadius(radius.toPx()),
        style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))),
    )
}

@Composable
private fun AimForSheet(subject: Subject, target: BigDecimal, onTarget: (BigDecimal) -> Unit, onDismiss: () -> Unit) {
    val mid = (subject.midterm as? PeriodGrade.Value)?.grade ?: return
    val toPass = GradingEngine.neededFinalGrade(mid, GradingEngine.GRADE_3_00, subject.weights)

    AkSheet("Aim for", onDismiss) {
        GradingEngine.MILESTONES.chunked(5).forEach { row ->
            Row(Modifier.coachTarget(Target.AimFor), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { m ->
                    MorphChip(
                        m.gradeText(), selected = m.compareTo(target) == 0, onClick = { onTarget(m) },
                        modifier = Modifier.weight(1f),
                        selectedColor = subject.shape.fill, onSelectedColor = subject.shape.onFill,
                        idleColor = AkColor.SurfaceLow, onIdleColor = AkColor.Ink,
                    )
                }
                repeat(5 - row.size) { Box(Modifier.weight(1f)) }
            }
        }
        val passText = when (toPass.status) {
            NeededStatus.ANY_PASSING_GRADE -> "any passing final."
            NeededStatus.REACHABLE -> "a ${toPass.releasable!!.gradeText()} final or better."
            NeededStatus.NOT_REACHABLE -> "not possible with this midterm."
        }
        Text("To pass: $passText", style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Breakdown(subject: Subject) {
    val r = subject.result
    val w = subject.weights
    SectionCard {
        Text("How it adds up", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        Text(
            "${w.midterm.stripTrailingZeros().toPlainString()}% of ${subject.midterm.gradeText()} + " +
                "${w.final.stripTrailingZeros().toPlainString()}% of ${subject.final.gradeText()} = ${r.finalGrade!!.gradeText()}, rounded half-up.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            when {
                r.isPassing != true -> "Above 3.00 is below passing for this subject."
                r.finalGrade <= BigDecimal("1.75") -> "Dean’s list range for this subject. Nice work."
                else -> "Comfortably passing. 3.00 is the line."
            },
            style = MaterialTheme.typography.bodySmall,
            color = AkColor.Muted,
        )
    }
}

@Composable
private fun ScoresCard(scores: ScoreSheet, onOpen: (() -> Unit)?) {
    SectionCard(Modifier.coachTarget(Target.Scores)) {
        Text("Scores", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        Text(
            if (onOpen == null) "The scores recorded for this subject." else "Add your quiz, lab and exam scores. Your grades are worked out from them.",
            style = MaterialTheme.typography.bodyMedium,
        )
        if (scores.overallPercent != null) ScoreLine("Overall", scores.resultText(scores.overallPercent))
        if (onOpen != null) {
            Button(
                onClick = onOpen,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AkColor.Primary),
            ) { Text("Open score tracker", style = MaterialTheme.typography.labelLarge) }
        }
    }
}

@Composable
private fun ScoreLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun IncCard(onResolve: () -> Unit) {
    SectionCard(color = AkColor.IncContainer, contentColor = AkColor.OnIncContainer) {
        Text("What INC means here", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        Text(
            "It stays out of your GWA until you record the completion grade. Your school’s lapse rule is off, so it won’t turn into 5.00 on its own.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Button(onClick = onResolve, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), colors = ButtonDefaults.buttonColors(containerColor = AkColor.Primary)) {
            Text("Record completion grade", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun DroppedCard(onUndo: (() -> Unit)?) {
    SectionCard(color = Color(0xFFEDE0DB)) {
        Text("Dropped", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        Text("This subject is left out of your GWA. Its grades are kept in case you change your mind.", style = MaterialTheme.typography.bodyMedium)
        if (onUndo != null) FilledTonalButton(
            onClick = onUndo,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = AkColor.PrimaryContainer, contentColor = AkColor.OnPrimaryContainer),
        ) { Text("Undo drop", style = MaterialTheme.typography.labelLarge) }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFF8F5, widthDp = 390, heightDp = 1000)
@Composable
private fun SubjectPlannerPreview() {
    AkadiTheme { SubjectScreen(AkadiState(SampleData.terms), "calc2", SubjectActions(), {}) }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFF8F5, widthDp = 390, heightDp = 844)
@Composable
private fun SubjectIncPreview() {
    AkadiTheme { SubjectScreen(AkadiState(SampleData.terms), "phys", SubjectActions(), {}) }
}

