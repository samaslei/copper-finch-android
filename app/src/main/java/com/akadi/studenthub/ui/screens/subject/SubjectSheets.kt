package com.akadi.studenthub.ui.screens.subject

import androidx.compose.ui.graphics.Color

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import com.akadi.studenthub.ui.components.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import com.akadi.studenthub.ui.components.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.akadi.studenthub.grading.GradingEngine
import com.akadi.studenthub.grading.PeriodGrade
import com.akadi.studenthub.grading.Weights
import com.akadi.studenthub.ui.components.MorphChip
import com.akadi.studenthub.ui.components.gradeText
import com.akadi.studenthub.ui.theme.AkColor
import java.math.BigDecimal
import com.akadi.studenthub.ui.components.LocalSfx
import com.akadi.studenthub.ui.components.Sfx

/** Quarter marks 1.00–3.00 plus 5.00; what a registrar actually releases. */
private val GRADE_OPTIONS: List<PeriodGrade> =
    GradingEngine.MILESTONES.map { PeriodGrade.Value(it) } + PeriodGrade.Value(GradingEngine.GRADE_5_00)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AkSheet(title: String, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val sfx = LocalSfx.current
    LaunchedEffect(Unit) { sfx(Sfx.Open) }
    ModalBottomSheet(
        onDismissRequest = { sfx(Sfx.Close); onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = AkColor.Bg,
        contentColor = AkColor.Ink,
    ) {
        Column(
            // Scrolls so the action buttons stay reachable with large text.
            Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 24.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            content()
        }
    }
}

@Composable
internal fun GradePickerSheet(
    title: String,
    current: PeriodGrade?,
    allowInc: Boolean,
    onClear: (() -> Unit)?,
    onPick: (PeriodGrade) -> Unit,
    onDismiss: () -> Unit,
    header: @Composable () -> Unit = {},
) {
    val options = if (allowInc) GRADE_OPTIONS + PeriodGrade.Inc else GRADE_OPTIONS
    AkSheet(title, onDismiss) {
        header()
        Text("1.00 is best, 3.00 passes, 5.00 fails.", style = MaterialTheme.typography.bodyMedium, color = AkColor.Muted)
        options.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { opt ->
                    MorphChip(
                        label = opt.gradeText(),
                        selected = opt == current,
                        onClick = { onPick(opt) },
                        modifier = Modifier.weight(1f),
                        idleColor = if (opt == PeriodGrade.Inc) AkColor.IncContainer else AkColor.SurfaceLow,
                        onIdleColor = AkColor.Ink,
                        minHeight = 52.dp,
                    )
                }
                repeat(4 - row.size) { Box(Modifier.weight(1f)) }
            }
        }
        if (onClear != null) {
            FilledTonalButton(
                onClick = onClear,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = AkColor.Surface, contentColor = AkColor.Muted),
            ) { Text("Remove this grade", style = MaterialTheme.typography.labelLarge) }
        }
    }
}

@Composable
internal fun WeightsSheet(subjectName: String, weights: Weights, onChange: (Weights) -> Unit, onDismiss: () -> Unit) {
    val mid = weights.midterm.toInt()
    fun set(m: Int) = onChange(Weights(BigDecimal(m), BigDecimal(100 - m)))

    AkSheet("Grade weights", onDismiss) {
        Text("Use the split on your syllabus. This only changes $subjectName.", style = MaterialTheme.typography.bodyMedium, color = AkColor.Muted)
        Surface(shape = RoundedCornerShape(24.dp), color = AkColor.SurfaceLow) {
            Row(
                Modifier.fillMaxWidth().padding(start = 18.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                    Text(weightsText(weights), style = MaterialTheme.typography.headlineMedium)
                    Text("midterm / final", style = MaterialTheme.typography.bodySmall, color = AkColor.Muted)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Stepper("−", "Less midterm weight", enabled = mid > 0) { set((mid - 5).coerceAtLeast(0)) }
                    Stepper("+", "More midterm weight", enabled = mid < 100) { set((mid + 5).coerceAtMost(100)) }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(40, 50, 30).forEach { m ->
                MorphChip("$m / ${100 - m}", selected = m == mid, onClick = { set(m) }, modifier = Modifier.weight(1f), minHeight = 44.dp)
            }
        }
        Button(
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AkColor.Primary),
        ) { Text("Done", style = MaterialTheme.typography.labelLarge) }
    }
}

@Composable
internal fun Stepper(symbol: String, description: String, enabled: Boolean, container: Color = AkColor.Bg, onClick: () -> Unit) {
    FilledTonalIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(48.dp).semantics { contentDescription = description },
        colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = container, contentColor = AkColor.Primary),
    ) { Text(symbol, style = MaterialTheme.typography.headlineSmall) }
}
