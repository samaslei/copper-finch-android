package com.akadi.studenthub.ui.screens.subject

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import com.akadi.studenthub.ui.components.Button
import androidx.compose.material3.ButtonDefaults
import com.akadi.studenthub.ui.components.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.akadi.studenthub.ui.components.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.akadi.studenthub.data.GradeScale
import com.akadi.studenthub.data.GradeStep
import com.akadi.studenthub.data.ScoreCategory
import com.akadi.studenthub.data.ScorePeriod
import com.akadi.studenthub.data.ScoreSheet
import com.akadi.studenthub.data.ScoreTerm
import com.akadi.studenthub.data.parseAssessment
import com.akadi.studenthub.data.parseScaleGrade
import com.akadi.studenthub.data.parseScoreNumber
import com.akadi.studenthub.data.roundPercent
import com.akadi.studenthub.ui.components.MorphChip
import com.akadi.studenthub.ui.components.SectionCard
import com.akadi.studenthub.ui.components.gradeText
import com.akadi.studenthub.ui.screens.start.Target
import com.akadi.studenthub.ui.screens.start.coachTarget
import com.akadi.studenthub.ui.theme.AkColor
import java.math.BigDecimal

internal fun numText(d: Double): String = BigDecimal.valueOf(d).stripTrailingZeros().toPlainString()

internal fun percentText(p: Double?): String = p?.let { "${roundPercent(it).toPlainString()}%" } ?: "—"

/** "84.12% · 1.75", or "—" before any scores. */
internal fun ScoreSheet.resultText(percent: Double?): String =
    percent?.let { "${percentText(it)} · ${grade(it)!!.gradeText()}" } ?: "—"

private enum class ScoreTab(val label: String) { Midterm("Midterm"), Finals("Finals"), Scale("Permutation") }

/** Which category dialog is open: [index] -1 adds a new one. */
private data class CategoryEdit(val period: ScorePeriod, val index: Int)

@Composable
internal fun ScoreTrackerSheet(subjectName: String, sheet: ScoreSheet, defaultScale: GradeScale, onChange: (ScoreSheet) -> Unit, onDismiss: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf(ScoreTab.Midterm) }
    var category by remember { mutableStateOf<CategoryEdit?>(null) }
    var editScale by remember { mutableStateOf(false) }
    var editWeights by remember { mutableStateOf(false) }

    AkSheet("Scores · $subjectName", onDismiss) {
        Row(Modifier.coachTarget(Target.ScoreForm), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ScoreTab.entries.forEach { t ->
                MorphChip(t.label, selected = t == tab, onClick = { tab = t }, modifier = Modifier.weight(1f))
            }
        }
        when (tab) {
            ScoreTab.Midterm, ScoreTab.Finals -> {
                val period = if (tab == ScoreTab.Midterm) ScorePeriod.Midterm else ScorePeriod.Finals
                TermEditor(
                    label = tab.label,
                    sheet = sheet,
                    term = sheet.term(period),
                    onTerm = { onChange(sheet.withTerm(period, it)) },
                    onEdit = { category = CategoryEdit(period, it) },
                )
            }
            ScoreTab.Scale -> ScaleView(sheet, defaultScale, onWeights = { editWeights = true }, onEdit = { editScale = true }, onReset = { onChange(sheet.copy(scale = defaultScale)) })
        }
        Button(
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AkColor.Primary),
        ) { Text("Done", style = MaterialTheme.typography.labelLarge) }
    }

    category?.let { edit ->
        val term = sheet.term(edit.period)
        CategoryDialog(
            current = term.categories.getOrNull(edit.index),
            onSave = { c ->
                val list = if (edit.index < 0) term.categories + c else term.categories.mapIndexed { i, old -> if (i == edit.index) c else old }
                onChange(sheet.withTerm(edit.period, ScoreTerm(list)))
                category = null
            },
            onRemove = if (edit.index < 0) null else { {
                onChange(sheet.withTerm(edit.period, ScoreTerm(term.categories.filterIndexed { i, _ -> i != edit.index })))
                category = null
            } },
            onDismiss = { category = null },
        )
    }
    if (editScale) ScaleDialog(sheet.scale, "For $subjectName only. New subjects start from your default in Profile.", onSave = { onChange(sheet.copy(scale = it)); editScale = false }, onDismiss = { editScale = false })
    if (editWeights) {
        WeightsDialog(
            midterm = sheet.midtermWeight,
            onSave = { onChange(sheet.copy(midtermWeight = it, finalsWeight = 100 - it)); editWeights = false },
            onDismiss = { editWeights = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TermEditor(label: String, sheet: ScoreSheet, term: ScoreTerm, onTerm: (ScoreTerm) -> Unit, onEdit: (Int) -> Unit) {
    Surface(shape = RoundedCornerShape(24.dp), color = AkColor.Inverse, contentColor = AkColor.OnInverse) {
        Column(Modifier.fillMaxWidth().padding(16.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
            Text("$label grade", style = MaterialTheme.typography.labelLarge)
            Text(sheet.resultText(term.percent), style = MaterialTheme.typography.headlineMedium)
        }
    }
    term.categories.forEachIndexed { index, c ->
        key(index, c.name) {
            SectionCard(color = AkColor.SurfaceLow) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${c.name} · ${numText(c.weight)}%", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                        Text(c.average?.let { "Average ${percentText(it)}" } ?: "No scores yet", style = MaterialTheme.typography.bodySmall, color = AkColor.Muted)
                    }
                    TextButton(onClick = { onEdit(index) }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Edit", color = AkColor.Primary, style = MaterialTheme.typography.labelLarge)
                    }
                }
                if (c.items.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        c.items.forEachIndexed { i, a ->
                            val text = "${numText(a.score)}/${numText(a.max)}"
                            Surface(shape = RoundedCornerShape(50), color = AkColor.Surface) {
                                Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(text, style = MaterialTheme.typography.labelLarge)
                                    IconButton(
                                        onClick = { onTerm(term.replace(index, c.copy(items = c.items.filterIndexed { j, _ -> j != i }))) },
                                        modifier = Modifier.size(48.dp),
                                    ) { Icon(Icons.Outlined.Close, contentDescription = "Remove $text from ${c.name}") }
                                }
                            }
                        }
                    }
                }
                AddScoreRow(c.name) { onTerm(term.replace(index, c.copy(items = c.items + it))) }
            }
        }
    }
    FilledTonalButton(
        onClick = { onEdit(-1) },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = AkColor.Surface, contentColor = AkColor.OnPrimaryContainer),
    ) { Text("Add category", style = MaterialTheme.typography.labelLarge) }
    Text(
        "Each category averages its scores as percents (bonus over 100% counts). The term grade weighs those averages; categories without scores are left out.",
        style = MaterialTheme.typography.bodySmall,
        color = AkColor.Muted,
    )
}

private fun ScoreTerm.replace(index: Int, c: ScoreCategory) = ScoreTerm(categories.mapIndexed { i, old -> if (i == index) c else old })

@Composable
private fun AddScoreRow(categoryName: String, onAdd: (com.akadi.studenthub.data.Assessment) -> Unit) {
    var score by rememberSaveable { mutableStateOf("") }
    var max by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf(false) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        NumberField("Score", score, { score = it; error = false }, error, Modifier.weight(1f))
        Text("/", style = MaterialTheme.typography.titleLarge)
        NumberField("Out of", max, { max = it; error = false }, error, Modifier.weight(1f))
        FilledTonalButton(
            onClick = {
                val a = parseAssessment(score, max)
                if (a == null) error = true else { onAdd(a); score = ""; max = "" }
            },
            modifier = Modifier.heightIn(min = 48.dp),
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = AkColor.PrimaryContainer, contentColor = AkColor.OnPrimaryContainer),
        ) { Text("Add", style = MaterialTheme.typography.labelLarge) }
    }
    if (error) {
        Text(
            "Enter a score and a total above 0 for $categoryName.",
            style = MaterialTheme.typography.bodySmall,
            color = AkColor.Error,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

@Composable
private fun NumberField(label: String, value: String, onChange: (String) -> Unit, isError: Boolean, modifier: Modifier = Modifier, decimal: Boolean = true) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        isError = isError,
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Text),
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = AkColor.Primary, focusedLabelColor = AkColor.Primary, cursorColor = AkColor.Primary),
        modifier = modifier,
    )
}

@Composable
private fun ScaleView(sheet: ScoreSheet, defaultScale: GradeScale, onWeights: () -> Unit, onEdit: () -> Unit, onReset: () -> Unit) {
    SectionCard(color = AkColor.SurfaceLow) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Overall", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                Text(
                    "Midterm ${numText(sheet.midtermWeight)}% + Finals ${numText(sheet.finalsWeight)}%",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            TextButton(onClick = onWeights, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Edit", color = AkColor.Primary, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
    SectionCard(color = AkColor.SurfaceLow) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Permutation", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).semantics { heading() })
            TextButton(onClick = onEdit, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Edit", color = AkColor.Primary, style = MaterialTheme.typography.labelLarge)
            }
        }
        sheet.scale.steps.sortedByDescending { it.minPercent }.forEach {
            ScaleLine("${numText(it.minPercent)}% and up", it.grade.gradeText())
        }
        ScaleLine("Below that", sheet.scale.below.gradeText())
    }
    if (sheet.scale != defaultScale) {
        TextButton(onClick = onReset, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("Reset to your default permutation", color = AkColor.Primary, style = MaterialTheme.typography.labelLarge)
        }
    }
    Text(
        "Percents are rounded to two decimals before the lookup. This only changes this subject.",
        style = MaterialTheme.typography.bodySmall,
        color = AkColor.Muted,
    )
}

@Composable
private fun ScaleLine(left: String, right: String) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        Text(left, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(right, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun CategoryDialog(current: ScoreCategory?, onSave: (ScoreCategory) -> Unit, onRemove: (() -> Unit)?, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(current?.name.orEmpty()) }
    var weight by rememberSaveable { mutableStateOf(current?.weight?.let(::numText).orEmpty()) }
    var error by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (current == null) "Add category" else "Edit category") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField("Name", name, { name = it; error = false }, error && name.isBlank(), Modifier.fillMaxWidth(), decimal = false)
                NumberField("Weight (%)", weight, { weight = it; error = false }, error && parseScoreNumber(weight) == null, Modifier.fillMaxWidth())
                if (error) Text("Give it a name and a weight of 0 or more.", color = AkColor.Error, style = MaterialTheme.typography.bodySmall)
                if (onRemove != null) {
                    TextButton(onClick = onRemove, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Remove category and its scores", color = AkColor.Error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val w = parseScoreNumber(weight)
                if (name.isBlank() || w == null) error = true
                else onSave(ScoreCategory(name.trim(), w, current?.items.orEmpty()))
            }) { Text("Save", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        containerColor = AkColor.Bg,
    )
}

@Composable
private fun WeightsDialog(midterm: Double, onSave: (Double) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(numText(midterm)) }
    val value = parseScoreNumber(text)?.takeIf { it <= 100 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Midterm and finals split") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField("Midterm (%)", text, { text = it }, value == null, Modifier.fillMaxWidth())
                Text(value?.let { "Finals: ${numText(100 - it)}%" } ?: "Enter 0 to 100.", style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = {
            TextButton(onClick = { value?.let(onSave) }, enabled = value != null) { Text("Save", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        containerColor = AkColor.Bg,
    )
}

@Composable
internal fun ScaleDialog(scale: GradeScale, note: String, onSave: (GradeScale) -> Unit, onDismiss: () -> Unit, onReset: (() -> Unit)? = null) {
    val steps = scale.steps.sortedByDescending { it.minPercent }
    var mins by remember { mutableStateOf(steps.map { numText(it.minPercent) }) }
    var grades by remember { mutableStateOf(steps.map { it.grade.gradeText() }) }
    var below by remember { mutableStateOf(scale.below.gradeText()) }
    var error by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit permutation") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(note, style = MaterialTheme.typography.bodyMedium)
                mins.indices.forEach { i ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberField("From %", mins[i], { v -> mins = mins.toMutableList().also { it[i] = v } }, error && parseScoreNumber(mins[i]) == null, Modifier.weight(1f))
                        NumberField("Grade", grades[i], { v -> grades = grades.toMutableList().also { it[i] = v } }, error && parseScaleGrade(grades[i]) == null, Modifier.weight(1f))
                    }
                }
                NumberField("Grade below that", below, { below = it }, error && parseScaleGrade(below) == null, Modifier.fillMaxWidth())
                if (onReset != null) TextButton(onClick = onReset, modifier = Modifier.heightIn(min = 48.dp)) { Text("Back to Akadi's own", color = AkColor.Primary) }
                if (error) Text("Percents must be 0 or more and grades 1.00 to 5.00.", color = AkColor.Error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val parsed = mins.indices.map { i -> parseScoreNumber(mins[i])?.let { m -> parseScaleGrade(grades[i])?.let { GradeStep(m, it) } } }
                val b = parseScaleGrade(below)
                if (parsed.any { it == null } || b == null) error = true else onSave(GradeScale(parsed.filterNotNull(), b))
            }) { Text("Save", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        containerColor = AkColor.Bg,
    )
}
