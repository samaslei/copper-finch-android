package com.akadi.studenthub.ui.screens.start

import android.view.View
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.akadi.studenthub.ui.theme.AkColor

/** Where the guide's controls are on screen, so it can ring the one to tap and hold the rest. */
class CoachTargets {
    internal class Placed(val key: String, val bounds: Rect, val view: View)
    internal val placed = mutableStateMapOf<Any, Placed>()

    /** Keys of every target on screen now, in any window, scrolled into view or not. */
    val present: Set<String> get() = placed.values.mapTo(HashSet()) { it.key }
}

val LocalCoachTargets = staticCompositionLocalOf<CoachTargets?> { null }

/** The guide card and the snackbar: always tappable, never faded. */
const val COACH_UI = "coach.ui"

/** Marks a control the guide can point at. Does nothing outside the app, such as in previews and screen tests. */
fun Modifier.coachTarget(key: String): Modifier = composed {
    val targets = LocalCoachTargets.current ?: return@composed this
    val view = LocalView.current
    val token = remember { Any() }
    DisposableEffect(targets) { onDispose { targets.placed.remove(token) } }
    onGloballyPositioned { targets.placed[token] = CoachTargets.Placed(key, it.boundsInWindow(), view) }
}

/**
 * Holds [content] to the guide while [keys] is set: the targets with those keys are ringed, the rest
 * is faded, and a tap outside them does nothing but call [onBlocked]. Scrolling still works, so a
 * target below the fold can be reached. Sheets and dialogs are their own windows, so they stay free.
 */
@Composable
fun CoachLock(targets: CoachTargets, keys: Set<String>?, onBlocked: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val view = LocalView.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    val held by rememberUpdatedState(keys)
    val blocked by rememberUpdatedState(onBlocked)
    val fade by animateFloatAsState(if (keys != null) 1f else 0f, label = "coachFade")
    fun holes(withUi: Boolean): List<Pair<Rect, Boolean>> {
        val k = held ?: return emptyList()
        val shown = targets.placed.values.filter { it.view === view && it.bounds.width > 0f && it.bounds.height > 0f }
        // One ring per control: where a list marks every row (each checkbox, each subject), only the top one.
        val ringed = shown.filter { it.key in k }.groupBy { it.key }.values.map { same -> same.minBy { it.bounds.top } }
        val ui = if (withUi) shown.filter { it.key == COACH_UI } else emptyList()
        return ringed.map { it.bounds.translate(-origin) to true } + ui.map { it.bounds.translate(-origin) to false }
    }
    Box(
        modifier
            .onGloballyPositioned { origin = it.positionInWindow() }
            .pointerInput(Unit) {
                awaitEachGesture {
                    // Initial pass: seen before the screen's own buttons, so a held tap never reaches them.
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (held == null || holes(withUi = true).any { (r, _) -> r.inflate(6.dp.toPx()).contains(down.position) }) return@awaitEachGesture
                    var moved = false
                    while (true) {
                        val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                        if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) moved = true
                        if (!change.pressed) {
                            // a drag was a scroll: let it be
                            if (!moved) { change.consume(); blocked() }
                            break
                        }
                    }
                }
            },
    ) {
        content()
        if (fade > 0f) {
            Canvas(Modifier.matchParentSize().graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
                drawRect(AkColor.Bg.copy(alpha = 0.62f * fade))
                val pad = 6.dp.toPx()
                val corner = CornerRadius(16.dp.toPx())
                holes(withUi = true).forEach { (r, ring) ->
                    val box = if (ring) r.inflate(pad) else r
                    drawRoundRect(Color.Black, box.topLeft, box.size, corner, blendMode = BlendMode.Clear)
                    if (ring) drawRoundRect(AkColor.Primary.copy(alpha = fade), box.topLeft, box.size, corner, style = Stroke(3.dp.toPx()))
                }
            }
        }
    }
}

/** The part of [step] the student is on: the last one with a target on screen, or null when none is. */
fun coachPart(step: CoachStep, present: Set<String>): Int? =
    step.parts.indices.lastOrNull { i -> step.parts[i].targets.any { it in present } }
