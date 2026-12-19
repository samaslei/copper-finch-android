package com.akadi.studenthub.ui.components

import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalContext

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.akadi.studenthub.ui.theme.AkColor
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin
import com.akadi.studenthub.R
import kotlinx.coroutines.launch
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.foundation.background
import androidx.compose.foundation.Image

// Every animation here runs on Compose's clock, so the phone's "Remove animations" setting turns them off.

/** Shakes sideways each time [trigger] changes to a value above 0, as after a failed save. */
fun Modifier.shake(trigger: Int): Modifier = composed {
    val x = remember { Animatable(0f) }
    LaunchedEffect(trigger) {
        if (trigger > 0) for (to in listOf(-8f, 7f, -4f, 2f, 0f)) x.animateTo(to, tween(70))
    }
    graphicsLayer { translationX = x.value * density }
}

/**
 * Slides in from the side of the new [index] when it changes (from the right when it went up),
 * fading up from nothing. Never on first show; still when animations are off.
 */
fun Modifier.slideInFrom(index: Int): Modifier = composed {
    val still = animationsOff()
    val x = remember { Animatable(0f) }
    val a = remember { Animatable(1f) }
    var last by remember { mutableStateOf(index) }
    LaunchedEffect(index) {
        if (index != last && !still) {
            val from = if (index > last) 40f else -40f
            x.snapTo(from); a.snapTo(0f)
            launch { a.animateTo(1f, tween(220)) }
            x.animateTo(0f, tween(320, easing = FastOutSlowInEasing))
        }
        last = index
    }
    graphicsLayer { translationX = x.value * density; alpha = a.value }
}

/** Rises 12dp into place once, when first shown, [order] × 50ms after the others; still when animations are off. */
fun Modifier.settleIn(order: Int, delayMs: Int = 120): Modifier = composed {
    val still = animationsOff()
    val p = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { p.animateTo(1f, tween(300, delayMillis = delayMs + order * 50, easing = FastOutSlowInEasing)) }
    graphicsLayer { translationY = (1f - p.value) * 12f * density; alpha = p.value }
}

/** Pops in with a small overshoot when [on] turns true; never on first show. */
fun Modifier.pop(on: Boolean): Modifier = composed {
    val scale = remember { Animatable(1f) }
    var seen by remember { mutableStateOf(on) }
    LaunchedEffect(on) {
        if (on && !seen) {
            scale.snapTo(0.6f)
            scale.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 600f))
        }
        seen = on
    }
    graphicsLayer { scaleX = scale.value; scaleY = scale.value }
}

/** Text whose new value rolls up from below, like the GWA after a grade is saved. */
@Composable
fun RollingText(text: String, style: TextStyle, modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
    AnimatedContent(
        targetState = text,
        transitionSpec = {
            (slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it * 7 / 10 } + fadeIn(tween(260))) togetherWith
                fadeOut(tween(120)) using SizeTransform(clip = true)
        },
        modifier = modifier,
        label = "rolling",
    ) { Text(it, style = style, color = color) }
}

/** Text with a strike line that draws through it, line by line, when [struck] turns true. */
@Composable
fun StrikeText(text: String, struck: Boolean, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    val progress by animateFloatAsState(if (struck) 1f else 0f, tween(220), label = "strike")
    val shown by animateColorAsState(color, tween(220), label = "strikeColor")
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        text,
        style = style,
        color = shown,
        onTextLayout = { layout = it },
        modifier = modifier.drawWithContent {
            drawContent()
            val l = layout ?: return@drawWithContent
            val widths = (0 until l.lineCount).map { l.getLineRight(it) - l.getLineLeft(it) }
            var left = widths.sum() * progress
            for (i in 0 until l.lineCount) {
                if (left <= 0f) break
                val y = (l.getLineTop(i) + l.getLineBottom(i)) / 2
                val run = minOf(widths[i], left)
                drawLine(shown, Offset(l.getLineLeft(i), y), Offset(l.getLineLeft(i) + run, y), 1.5.dp.toPx())
                left -= run
            }
        },
    )
}

/** The finished-semester moment: a badge pops and eight dots burst out, then [onDone]. Doesn't block taps. */
@Composable
fun Celebration(onDone: () -> Unit) {
    val burst = remember { Animatable(0f) }
    val badge = remember { Animatable(0.5f) }
    LaunchedEffect(Unit) { badge.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 500f)) }
    LaunchedEffect(Unit) {
        burst.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
        delay(500)
        onDone()
    }
    val colors = listOf(AkColor.Primary, AkColor.Tertiary, AkColor.PrimaryLight)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(240.dp)) {
            val t = burst.value
            repeat(8) { i ->
                val a = Math.toRadians(i * 45.0)
                val d = 96.dp.toPx() * t
                drawCircle(
                    colors[i % 3].copy(alpha = 1f - t),
                    radius = 5.dp.toPx() * (1f - 0.7f * t),
                    center = center + Offset((cos(a) * d).toFloat(), (sin(a) * d * 0.8).toFloat()),
                )
            }
        }
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = AkColor.Primary,
            contentColor = AkColor.OnPrimary,
            modifier = Modifier
                .size(96.dp)
                .graphicsLayer { scaleX = badge.value; scaleY = badge.value }
                .semantics { liveRegion = LiveRegionMode.Polite; contentDescription = "Semester finished" },
        ) {
            Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(48.dp)) }
        }
    }
}

/** True when the phone has animations turned off; moving things then stay still. */
@Composable
fun animationsOff(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember { android.provider.Settings.Global.getFloat(resolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

/**
 * The opening moment: on copper, the A's cap is tossed and its tassel swings with a ding, then the screen fades
 * away over the app. Doesn't block taps; skipped when animations are off.
 */
@Composable
fun LaunchIntro(onDone: () -> Unit, onChime: () -> Unit = {}) {
    val drop = remember { Animatable(0f) }
    val swing = remember { Animatable(0f) }
    val gone = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { drop.animateTo(1f, tween(480, easing = FastOutSlowInEasing)) }
        delay(240)
        onChime()
        launch { for (to in listOf(16f, -8f, 4f, 0f)) swing.animateTo(to, tween(170)) }
        delay(650)
        gone.animateTo(1f, tween(320, easing = FastOutSlowInEasing))
        onDone()
    }
    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = 1f - gone.value; scaleX = 1f + gone.value * 0.12f; scaleY = scaleX }.background(Color(0xFFA84A24)),
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(R.drawable.intro_letter), contentDescription = null, modifier = Modifier.size(288.dp))
        Box(Modifier.size(288.dp).graphicsLayer {
            // a small toss up and back down, from where the system splash left the icon
            val up = kotlin.math.sin(drop.value * kotlin.math.PI).toFloat()
            translationY = -up * 26.dp.toPx(); rotationZ = -up * 8f
        }) {
            Image(painterResource(R.drawable.intro_cap), contentDescription = null, modifier = Modifier.fillMaxSize())
            // the tassel hangs from the button in the middle of the board
            Image(painterResource(R.drawable.intro_tassel), contentDescription = null, modifier = Modifier.fillMaxSize().graphicsLayer {
                transformOrigin = TransformOrigin(0.42f, 0.338f); rotationZ = swing.value
            })
        }
    }
}

/** Rises 14dp into place once, [order] × 60ms after the cards before it, when [play]; for Home's cards on launch. */
fun Modifier.riseIn(order: Int, play: Boolean, delayMs: Int = 0): Modifier = if (!play) this else composed {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) { p.animateTo(1f, tween(380, delayMillis = delayMs + order * 60, easing = FastOutSlowInEasing)) }
    graphicsLayer { translationY = (1f - p.value) * 14f * density; alpha = p.value }
}

