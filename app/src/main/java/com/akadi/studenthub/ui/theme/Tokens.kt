package com.akadi.studenthub.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Copper Finch design tokens, mirrored 1-to-1 from
 * copper-finch-specs/Design/UI/UX/design-system.md (`--cf-*` custom properties).
 * Change the spec first, then this file.
 */
object CfColor {
    // Brand & surfaces
    val Bg = Color(0xFFFAF8F5)
    val Surface = Color(0xFFFFFFFF)
    val SurfaceSubtle = Color(0xFFF2EEE8)
    val SurfaceHover = Color(0xFFEAE4DB)
    val Text = Color(0xFF182026)
    val TextMuted = Color(0xFF4B5563)
    val TextInverse = Color(0xFFFFFFFF)

    // Brand accents
    val Accent = Color(0xFFA84A24)
    val AccentHover = Color(0xFF8C3B1B)
    val AccentSoft = Color(0xFFF9EBE4)
    val AccentInk = Color(0xFF7C3215)
    val Secondary = Color(0xFF1B5E5A)
    val SecondarySoft = Color(0xFFE6F2F1)

    // Borders & focus
    val Border = Color(0xFFDFD8CE)
    val BorderStrong = Color(0xFFC5BCB0)
    val Focus = Color(0xFFA84A24)

    // Semantic status
    val Success = Color(0xFF166534)
    val SuccessSoft = Color(0xFFECFDF5)
    val SuccessBorder = Color(0xFFBBF7D0)
    val Warning = Color(0xFF92400E)
    val WarningSoft = Color(0xFFFFFBEB)
    val WarningBorder = Color(0xFFFDE68A)
    val Danger = Color(0xFF991B1B)
    val DangerHover = Color(0xFF7F1D1D)
    val DangerSoft = Color(0xFFFEF2F2)
    val DangerBorder = Color(0xFFFECACA)
    val Info = Color(0xFF1E40AF)
    val InfoSoft = Color(0xFFEFF6FF)
    val InfoBorder = Color(0xFFBFDBFE)
}

/** `--cf-space-*` (4dp base unit). */
object CfSpace {
    val S1 = 4.dp
    val S2 = 8.dp
    val S3 = 12.dp
    val S4 = 16.dp
    val S5 = 20.dp
    val S6 = 24.dp
    val S8 = 32.dp
    val S10 = 40.dp
    val S12 = 48.dp
    val S16 = 64.dp
}

/** `--cf-radius-*`. */
object CfRadius {
    val Sm = 6.dp
    val Md = 10.dp
    val Lg = 14.dp
    val Pill = 9999.dp
}

/** `--cf-text-*` sizes paired with their `--cf-leading-*` line heights. */
object CfText {
    val Xs = 12.sp to 1.35f
    val Sm = 14.sp to 1.5f
    val Base = 16.sp to 1.65f
    val Lg = 18.sp to 1.5f
    val Xl = 20.sp to 1.35f
    val Xxl = 24.sp to 1.25f
    val Xxxl = 32.sp to 1.2f
    val Xxxxl = 40.sp to 1.12f
}
