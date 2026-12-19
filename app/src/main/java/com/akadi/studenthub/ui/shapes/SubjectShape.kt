package com.akadi.studenthub.ui.shapes

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.graphics.shapes.RoundedPolygon

/**
 * Every subject owns one shape and its colors, used everywhere it appears
 * (badges, focus timer, tasks) so it can be spotted without reading.
 *
 * [fill]/[onFill] color the shape itself; [soft]/[onSoft] tint the surfaces
 * around it, such as the subject's hero card.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
enum class SubjectShape(
    val label: String,
    internal val polygon: () -> RoundedPolygon,
    val fill: Color,
    val onFill: Color,
    val soft: Color,
    val onSoft: Color,
) {
    Cookie("Cookie", { MaterialShapes.Cookie12Sided }, Color(0xFFA84A24), Color.White, Color(0xFFFFDBCF), Color(0xFF390C00)),
    Arch("Arch", { MaterialShapes.Arch }, Color(0xFF006A63), Color.White, Color(0xFFC4ECE6), Color(0xFF00201D)),
    Clover("Clover", { MaterialShapes.Clover4Leaf }, Color(0xFFFFB59A), Color(0xFF390C00), Color(0xFFFFEDE6), Color(0xFF390C00)),
    Sunny("Sunny", { MaterialShapes.Sunny }, Color(0xFFFFE08A), Color(0xFF4A3500), Color(0xFFFFF4CC), Color(0xFF4A3500)),
    Pill("Pill", { MaterialShapes.Pill }, Color(0xFF3B2D29), Color.White, Color(0xFFEDE0DB), Color(0xFF231914)),
    Flower("Flower", { MaterialShapes.Flower }, Color(0xFF9FD8CF), Color(0xFF00201D), Color(0xFFDDF3EF), Color(0xFF00201D)),
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SubjectShape.toComposeShape(): Shape = polygon().toShape()

/** This size, grown with the text size so a grade still fits inside its shape. */
@Composable
fun Dp.withText(): Dp = this * LocalDensity.current.fontScale.coerceIn(1f, 1.6f)

/**
 * A subject's shape with centered content (a grade, INC, a date).
 * Purely visual: give the surrounding control the accessible label.
 */
@Composable
fun ShapeBadge(
    shape: SubjectShape,
    size: Dp,
    modifier: Modifier = Modifier,
    alpha: Float = 1f,
    outline: Shape = shape.toComposeShape(),
    content: @Composable () -> Unit = {},
) {
    Box(
        modifier = modifier
            .size(size)
            // Drawn, not clipped: Android 8 cuts a clip wrongly on the tilted focus clock.
            .background(shape.fill.copy(alpha = shape.fill.alpha * alpha), outline),
        contentAlignment = Alignment.Center,
    ) { content() }
}
