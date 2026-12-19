package com.akadi.studenthub.ui.components

import kotlinx.coroutines.delay
import java.time.Instant
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.layout.Arrangement

import androidx.compose.foundation.layout.Row

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.Icon
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.akadi.studenthub.grading.PeriodGrade
import com.akadi.studenthub.ui.theme.AkColor
import java.math.BigDecimal
import java.math.RoundingMode

/** App switch colours: the off border and thumb use Quiet so the control stays 3:1 on its card. */
@Composable
fun akSwitchColors(): SwitchColors = SwitchDefaults.colors(
    checkedTrackColor = AkColor.Primary,
    uncheckedBorderColor = AkColor.Quiet,
    uncheckedThumbColor = AkColor.Quiet,
)

/** "2.09" style label for any grade value. */
fun BigDecimal.gradeText(): String = setScale(2, RoundingMode.HALF_UP).toPlainString()

fun PeriodGrade?.gradeText(): String = when (this) {
    null -> "—"
    PeriodGrade.Inc -> "INC"
    is PeriodGrade.Value -> grade.gradeText()
}

/**
 * A selectable chip whose corners morph from rounded square (off) to full
 * pill (on), the B3 selection cue. Selection is also exposed to TalkBack.
 */
@Composable
fun MorphChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectedColor: Color = AkColor.Inverse,
    onSelectedColor: Color = AkColor.OnInverse,
    idleColor: Color = AkColor.Surface,
    onIdleColor: Color = AkColor.Muted,
    minHeight: Dp = 48.dp,
    leading: (@Composable () -> Unit)? = null,
) {
    // One rule app-wide so a selected chip never looks unselected on another screen.
    val corner by animateDpAsState(if (selected) 50.dp else 12.dp, label = "chipCorner")
    Surface(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = minHeight)
            .semantics { this.selected = selected },
        shape = RoundedCornerShape(corner),
        color = if (selected) selectedColor else idleColor,
        contentColor = if (selected) onSelectedColor else onIdleColor,
    ) {
        Row(
            Modifier.heightIn(min = minHeight).padding(start = if (leading != null) 6.dp else 10.dp, end = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leading?.invoke()
            // Shrink rather than clip: a cut-off "2.25" reads as "2.2" on narrow screens.
            val style = MaterialTheme.typography.labelLarge
            Text(label, style = style, maxLines = 1, autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = style.fontSize))
        }
    }
}

/** Text that stays on one line, shrinking to fit the width it is given. */
@Composable
fun OneLineText(text: String, style: TextStyle, modifier: Modifier = Modifier, color: Color = Color.Unspecified) =
    Text(text, modifier, color, autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = style.fontSize), style = style, maxLines = 1, softWrap = false)

/** Tonal card used for sections; big radius per B3. */
@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    color: Color = AkColor.SurfaceLow,
    contentColor: Color = AkColor.Ink,
    radius: Dp = 28.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(modifier = modifier, shape = RoundedCornerShape(radius), color = color, contentColor = contentColor) {
        androidx.compose.foundation.layout.Column(
            Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

/**
 * The app's extended FAB. Its label is set as the button's description because the Material
 * extended FAB leaves the text slot out of the merged node, so TalkBack read "Button" only.
 */
@Composable
fun AkFab(label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ExtendedFloatingActionButton(
        onClick = onClick,
        icon = { Icon(icon, contentDescription = null) },
        text = { Text(label, style = MaterialTheme.typography.labelLarge) },
        containerColor = AkColor.Primary,
        contentColor = AkColor.OnPrimary,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier.semantics { contentDescription = label },
    )
}

/** The time, kept within half a minute while the screen is in front and right as soon as it comes back. */
@Composable
internal fun rememberNow(): Instant {
    var now by remember { mutableStateOf(Instant.now()) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                now = Instant.now()
                delay(30_000)
            }
        }
    }
    return now
}
