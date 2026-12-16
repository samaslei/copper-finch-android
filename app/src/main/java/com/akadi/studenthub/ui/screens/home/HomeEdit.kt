package com.akadi.studenthub.ui.screens.home

import android.provider.Settings
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.akadi.studenthub.ui.theme.AkColor

/** Holding a card (without moving) calls [onHold] and swallows the rest of that touch, so the card's own tap doesn't fire. */
@Composable
internal fun Modifier.holdToEdit(onHold: () -> Unit): Modifier {
    val haptic = LocalHapticFeedback.current
    val hold = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onHold() }
    return semantics { onLongClick("Rearrange Home cards") { hold(); true } }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val released = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                    while (true) {
                        val c = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                        if (!c.pressed || (c.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                    }
                    true
                }
                if (released == null) {
                    hold()
                    do {
                        val e = awaitPointerEvent(PointerEventPass.Initial)
                        e.changes.forEach { it.consume() }
                    } while (e.changes.any { it.pressed })
                }
            }
        }
}

/** True when the phone has animations turned off; the wiggle then stays still. */
@Composable
private fun animationsOff(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

/**
 * A card in edit mode: it wiggles, shows a remove button, ignores its own taps, and is dragged after a hold.
 * [onDragBy] gets the finger's travel and returns how much of it was spent moving the card to a new slot;
 * [onHeight] reports the card's height so neighbours know when to swap.
 */
@Composable
internal fun EditableCard(
    card: HomeCard,
    index: Int,
    count: Int,
    onHide: () -> Unit,
    onMove: (Int) -> Unit,
    onDragBy: (Float) -> Float,
    onHeight: (Int) -> Unit,
    content: @Composable () -> Unit,
) {
    var drag by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableFloatStateOf(0f) }
    val dragBy by rememberUpdatedState(onDragBy)
    val still = animationsOff()
    val tilt by rememberInfiniteTransition(label = "wiggle").animateFloat(
        initialValue = -0.6f, targetValue = 0.6f,
        animationSpec = infiniteRepeatable(tween(140 + index % 2 * 30), RepeatMode.Reverse), label = "tilt",
    )
    Box(
        Modifier
            .zIndex(dragging)
            .onSizeChanged { onHeight(it.height) }
            .graphicsLayer {
                translationY = drag
                rotationZ = if (still || dragging > 0f) 0f else tilt
                val s = if (dragging > 0f) 1.03f else 1f
                scaleX = s; scaleY = s
            }
            .semantics {
                customActions = listOfNotNull(
                    CustomAccessibilityAction("Move ${card.label} up") { onMove(-1); true }.takeIf { index > 0 },
                    CustomAccessibilityAction("Move ${card.label} down") { onMove(1); true }.takeIf { index < count - 1 },
                    CustomAccessibilityAction("Hide ${card.label}") { onHide(); true },
                )
            },
    ) {
        // Contents at 70% so the badges and Done lead; the cards can't be used while editing.
        Box(Modifier.graphicsLayer { alpha = 0.7f }) { content() }
        // Covers the card so its buttons don't react while editing; a hold then drag moves it.
        Box(
            Modifier.matchParentSize().pointerInput(card) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { dragging = 1f },
                    onDragEnd = { drag = 0f; dragging = 0f },
                    onDragCancel = { drag = 0f; dragging = 0f },
                ) { change, amount ->
                    change.consume()
                    drag += amount.y
                    drag -= dragBy(drag)
                }
            },
        )
        // 48dp touch target around a small badge on the card's corner. The page-coloured ring keeps it
        // visible on the dark GWA card, which is the same colour as the badge.
        IconButton(onClick = onHide, modifier = Modifier.align(Alignment.TopStart).offset((-16).dp, (-16).dp).size(48.dp)) {
            // A drawn bar, centred exactly; the icon font's minus sits off-centre and is short.
            Box(
                Modifier.size(26.dp).border(2.dp, AkColor.Bg, CircleShape).background(AkColor.Ink, CircleShape)
                    .semantics { contentDescription = "Hide ${card.label}" },
                contentAlignment = Alignment.Center,
            ) { Box(Modifier.size(width = 14.dp, height = 3.dp).background(AkColor.Bg, RoundedCornerShape(50))) }
        }
    }
}
