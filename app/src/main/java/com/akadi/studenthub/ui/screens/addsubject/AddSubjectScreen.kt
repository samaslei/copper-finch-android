package com.akadi.studenthub.ui.screens.addsubject

import com.akadi.studenthub.ui.screens.start.Target
import com.akadi.studenthub.ui.screens.start.coachTarget
import androidx.compose.ui.graphics.Color

import com.akadi.studenthub.data.Subject
import com.akadi.studenthub.ui.components.shake
import com.akadi.studenthub.ui.components.Sfx
import com.akadi.studenthub.ui.components.LocalSfx
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import com.akadi.studenthub.ui.components.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.akadi.studenthub.data.Limits
import com.akadi.studenthub.data.NewSubject
import com.akadi.studenthub.data.SubjectErrors
import com.akadi.studenthub.data.validate
import com.akadi.studenthub.grading.Weights
import com.akadi.studenthub.ui.screens.subject.Stepper
import com.akadi.studenthub.ui.screens.subject.weightsText
import com.akadi.studenthub.ui.shapes.ShapeBadge
import com.akadi.studenthub.ui.shapes.SubjectShape
import com.akadi.studenthub.ui.theme.AkColor
import com.akadi.studenthub.ui.theme.AkadiTheme
import java.math.BigDecimal

/** Initials shown inside the preview badge, "DS" for Data Structures. */
internal fun initials(name: String): String =
    name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2)
        .joinToString("") { it.first().uppercase() }.ifEmpty { "?" }

@Composable
fun AddSubjectScreen(
    termLabel: String,
    onAdd: (NewSubject) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    initial: NewSubject = NewSubject(""),
    editing: Boolean = false,
    others: List<Subject> = emptyList(),
) {
    var name by rememberSaveable { mutableStateOf(initial.name) }
    var code by rememberSaveable { mutableStateOf(initial.code) }
    var units by rememberSaveable { mutableIntStateOf(initial.units) }
    var shapeIndex by rememberSaveable { mutableIntStateOf(initial.shape.ordinal) }
    var midterm by rememberSaveable { mutableIntStateOf(initial.weights.midterm.toInt()) }
    var tried by rememberSaveable { mutableStateOf(false) }

    val shape = SubjectShape.entries[shapeIndex]
    val input = NewSubject(name, code, units, shape, Weights(BigDecimal(midterm), BigDecimal(100 - midterm)))
    val errors = if (tried) input.validate(others) else SubjectErrors()
    var fails by rememberSaveable { mutableIntStateOf(0) }
    val sfx = LocalSfx.current

    Column(
        modifier
            .fillMaxSize()
            .imePadding()
            .coachTarget(Target.SubjectForm)
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
            }
            Text(if (editing) "Edit subject" else "New subject", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
        }

        Surface(shape = RoundedCornerShape(28.dp), color = AkColor.SurfaceLow) {
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                ShapeBadge(shape, 64.dp) {
                    Text(initials(name), style = MaterialTheme.typography.titleLarge, color = shape.onFill)
                }
                Column {
                    Text(name.trim().ifEmpty { "Subject name" }, style = MaterialTheme.typography.titleMedium)
                    Text(
                        listOfNotNull(code.trim().ifEmpty { null }, "$units units", termLabel).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = AkColor.Muted,
                    )
                }
            }
        }

        Field("Subject name", name, { name = it.take(Limits.NAME_MAX + 10) }, errors.name, KeyboardCapitalization.Words, fails)
        Field("Course code (optional)", code, { code = it.take(Limits.CODE_MAX + 10) }, errors.code, KeyboardCapitalization.Characters, fails)

        Counter(
            title = "Units",
            value = "$units",
            less = "Fewer units", more = "More units",
            canLess = units > Limits.UNITS_MIN, canMore = units < Limits.UNITS_MAX,
            onLess = { units-- }, onMore = { units++ },
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Its shape", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SubjectShape.entries.forEachIndexed { i, s ->
                    ShapeOption(s, selected = i == shapeIndex, onClick = { shapeIndex = i }, modifier = Modifier.weight(1f))
                }
            }
            Text("Each subject keeps its shape everywhere in the app.", style = MaterialTheme.typography.bodySmall, color = AkColor.Muted)
        }

        Counter(
            title = "Grade weights",
            value = weightsText(input.weights),
            less = "Less midterm weight", more = "More midterm weight",
            canLess = midterm > 0, canMore = midterm < 100,
            onLess = { midterm = (midterm - 5).coerceAtLeast(0) }, onMore = { midterm = (midterm + 5).coerceAtMost(100) },
            note = "Midterm / final. Match it to this subject's syllabus.",
        )

        Button(
            onClick = {
                tried = true
                if (input.validate(others).isEmpty) onAdd(input) else { fails++; sfx(Sfx.Error) }
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AkColor.Primary),
        ) { Text(if (editing) "Save changes" else "Add subject", style = MaterialTheme.typography.labelLarge) }
    }
}

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit, error: String?, caps: KeyboardCapitalization, fails: Int) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { { Text(it, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) } },
        keyboardOptions = KeyboardOptions(capitalization = caps, imeAction = ImeAction.Next),
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = AkColor.Primary, focusedLabelColor = AkColor.Primary, cursorColor = AkColor.Primary),
        modifier = Modifier.fillMaxWidth().shake(if (error != null) fails else 0),
    )
}

@Composable
internal fun Counter(
    title: String,
    value: String,
    less: String,
    more: String,
    canLess: Boolean,
    canMore: Boolean,
    onLess: () -> Unit,
    onMore: () -> Unit,
    note: String? = null,
    color: Color = AkColor.SurfaceLow,
) {
    Surface(shape = RoundedCornerShape(24.dp), color = color) {
        Column(Modifier.padding(start = 18.dp, end = 12.dp, top = 12.dp, bottom = 12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                    Text(title, style = MaterialTheme.typography.bodySmall, color = AkColor.Muted)
                    Text(value, style = MaterialTheme.typography.titleLarge)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Cream buttons vanish on a white row, so they take the peach container there.
                    val stepper = if (color == Color.White) AkColor.PrimaryContainer else AkColor.Bg
                    Stepper("−", less, enabled = canLess, onClick = onLess, container = stepper)
                    Stepper("+", more, enabled = canMore, onClick = onMore, container = stepper)
                }
            }
            if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = AkColor.Muted, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun ShapeOption(shape: SubjectShape, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = AkColor.Bg,
        border = if (selected) BorderStroke(3.dp, AkColor.Primary) else BorderStroke(1.dp, AkColor.Outline),
        modifier = modifier
            .heightIn(min = 52.dp)
            .semantics {
                role = Role.RadioButton
                this.selected = selected
                contentDescription = "${shape.label} shape"
            },
    ) {
        Box(Modifier.padding(6.dp), contentAlignment = Alignment.Center) { ShapeBadge(shape, 36.dp) }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFF8F5, widthDp = 412, heightDp = 900)
@Composable
private fun AddSubjectPreview() {
    AkadiTheme { AddSubjectScreen("1st Sem 2026–27", onAdd = {}, onBack = {}) }
}
