package com.akadi.studenthub.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em

private val AkadiColors = lightColorScheme(
    primary = CfColor.Accent,
    onPrimary = CfColor.TextInverse,
    primaryContainer = CfColor.AccentSoft,
    onPrimaryContainer = CfColor.AccentInk,
    secondary = CfColor.Secondary,
    onSecondary = CfColor.TextInverse,
    secondaryContainer = CfColor.SecondarySoft,
    onSecondaryContainer = CfColor.Secondary,
    background = CfColor.Bg,
    onBackground = CfColor.Text,
    surface = CfColor.Surface,
    onSurface = CfColor.Text,
    surfaceVariant = CfColor.SurfaceSubtle,
    onSurfaceVariant = CfColor.TextMuted,
    surfaceContainer = CfColor.SurfaceSubtle,
    surfaceContainerHigh = CfColor.SurfaceHover,
    outline = CfColor.BorderStrong,
    outlineVariant = CfColor.Border,
    error = CfColor.Danger,
    onError = CfColor.TextInverse,
    errorContainer = CfColor.DangerSoft,
    onErrorContainer = CfColor.Danger,
)

// The spec uses the system font stack; FontFamily.Default is Roboto on Android.
private fun style(size: Pair<TextUnit, Float>, weight: FontWeight) = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = weight,
    fontSize = size.first,
    lineHeight = size.second.em,
)

private val AkadiTypography = Typography(
    displayLarge = style(CfText.Xxxxl, FontWeight.Bold),
    displayMedium = style(CfText.Xxxl, FontWeight.Bold),
    headlineLarge = style(CfText.Xxxl, FontWeight.Bold),
    headlineMedium = style(CfText.Xxl, FontWeight.SemiBold),
    headlineSmall = style(CfText.Xl, FontWeight.SemiBold),
    titleLarge = style(CfText.Xl, FontWeight.SemiBold),
    titleMedium = style(CfText.Lg, FontWeight.Medium),
    titleSmall = style(CfText.Sm, FontWeight.Medium),
    bodyLarge = style(CfText.Base, FontWeight.Normal),
    bodyMedium = style(CfText.Sm, FontWeight.Normal),
    bodySmall = style(CfText.Xs, FontWeight.Normal),
    labelLarge = style(CfText.Sm, FontWeight.Medium),
    labelMedium = style(CfText.Xs, FontWeight.Medium),
    labelSmall = style(CfText.Xs, FontWeight.Medium),
)

private val AkadiShapes = Shapes(
    extraSmall = RoundedCornerShape(CfRadius.Sm),
    small = RoundedCornerShape(CfRadius.Sm),
    medium = RoundedCornerShape(CfRadius.Md),
    large = RoundedCornerShape(CfRadius.Lg),
    extraLarge = RoundedCornerShape(CfRadius.Lg),
)

/** Light theme only for now; the design system defines no dark palette yet. */
@Composable
fun AkadiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AkadiColors,
        typography = AkadiTypography,
        shapes = AkadiShapes,
        content = content,
    )
}
