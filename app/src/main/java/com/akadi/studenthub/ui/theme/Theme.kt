package com.akadi.studenthub.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.akadi.studenthub.R
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

private fun akadiColors() = lightColorScheme(
    primary = AkColor.Primary,
    onPrimary = AkColor.OnPrimary,
    primaryContainer = AkColor.PrimaryContainer,
    onPrimaryContainer = AkColor.OnPrimaryContainer,
    secondary = AkColor.Tertiary,
    onSecondary = AkColor.OnPrimary,
    secondaryContainer = AkColor.PrimaryLight,
    onSecondaryContainer = AkColor.OnPrimaryContainer,
    tertiary = AkColor.Tertiary,
    onTertiary = AkColor.OnPrimary,
    tertiaryContainer = AkColor.TertiaryContainer,
    onTertiaryContainer = AkColor.OnTertiaryContainer,
    background = AkColor.Bg,
    onBackground = AkColor.Ink,
    surface = AkColor.Bg,
    onSurface = AkColor.Ink,
    surfaceVariant = AkColor.Surface,
    onSurfaceVariant = AkColor.Muted,
    surfaceContainerLowest = AkColor.OnPrimary,
    surfaceContainerLow = AkColor.SurfaceLow,
    surfaceContainer = AkColor.Surface,
    surfaceContainerHigh = AkColor.Surface,
    surfaceContainerHighest = AkColor.PrimaryContainer,
    inverseSurface = AkColor.Inverse,
    inverseOnSurface = AkColor.OnInverse,
    inversePrimary = AkColor.PrimaryLight,
    outline = AkColor.Outline,
    outlineVariant = AkColor.Outline,
    error = AkColor.Error,
    onError = AkColor.OnPrimary,
)

/**
 * Display voice: Bricolage Grotesque, condensed (wdth 85) and extra bold.
 * Variable font in res/font; OFL license in licenses/fonts.
 */
private fun bricolage(weight: Int, width: Float, opticalSize: Float) = Font(
    R.font.bricolage_grotesque,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(
        FontVariation.weight(weight),
        FontVariation.width(width),
        FontVariation.Setting("opsz", opticalSize),
    ),
)

/** Body voice: Figtree, variable weight. */
private fun figtree(weight: Int) = Font(
    R.font.figtree,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

val DisplayFont: FontFamily = FontFamily(
    bricolage(800, 85f, 48f),
    bricolage(700, 90f, 24f),
)

val BodyFont: FontFamily = FontFamily(
    figtree(400),
    figtree(500),
    figtree(600),
    figtree(700),
    figtree(800),
)

private fun display(size: Int, line: Float, tracking: Float = -0.02f) = TextStyle(
    fontFamily = DisplayFont,
    fontWeight = FontWeight.ExtraBold,
    fontSize = size.sp,
    lineHeight = line.em,
    letterSpacing = tracking.em,
)

private fun body(size: Int, weight: FontWeight, line: Float = 1.45f) = TextStyle(
    fontFamily = BodyFont,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.em,
)

private val AkadiTypography = Typography(
    displayLarge = display(56, 0.95f, -0.03f),
    displayMedium = display(40, 1.0f, -0.03f),
    displaySmall = display(34, 1.0f),
    headlineLarge = display(36, 1.0f, -0.03f),
    headlineMedium = display(28, 1.05f),
    headlineSmall = display(24, 1.1f),
    titleLarge = display(20, 1.2f, 0f),
    titleMedium = body(16, FontWeight.Bold, 1.35f),
    titleSmall = body(15, FontWeight.Bold, 1.35f),
    bodyLarge = body(16, FontWeight.Normal, 1.5f),
    bodyMedium = body(15, FontWeight.Normal, 1.5f),
    bodySmall = body(13, FontWeight.Normal, 1.4f),
    labelLarge = body(15, FontWeight.Bold, 1.3f),
    labelMedium = body(13, FontWeight.Bold, 1.3f),
    labelSmall = body(12, FontWeight.SemiBold, 1.3f),
)

private val AkadiShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/** Light theme only for now; B4 is the candidate dark palette. */
@Composable
fun AkadiTheme(textScale: Float = 1f, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    // textScale stacks on the phone's own font size setting.
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale * textScale)) {
        MaterialTheme(
            colorScheme = akadiColors(),
            typography = AkadiTypography,
            shapes = AkadiShapes,
            content = content,
        )
    }
}
