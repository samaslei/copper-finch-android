package com.akadi.studenthub.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * B3 "Shape library" palette: Material 3 tonal roles built around the
 * Copper Finch accent (#A84A24), as approved in the B3 mockup.
 * The design-system spec should adopt these before they change here.
 */
object AkColor {
    val Bg = Color(0xFFFFF8F5)
    val Ink = Color(0xFF231914)
    val Muted = Color(0xFF53433D)
    val Faint = Color(0xFF8A7770)

    val Primary = Color(0xFFA84A24)
    val OnPrimary = Color(0xFFFFFFFF)
    val PrimaryContainer = Color(0xFFFFDBCF)
    val OnPrimaryContainer = Color(0xFF390C00)
    val PrimaryLight = Color(0xFFFFB59A)

    /** Cards and list rows. */
    val SurfaceLow = Color(0xFFFCEDE7)

    /** Nav bar, neutral chips, back buttons. */
    val Surface = Color(0xFFF7E4DC)
    val Outline = Color(0xFFD8C2B9)

    /** Dark pills: GWA, selected chips. */
    val Inverse = Color(0xFF231914)
    val OnInverse = Color(0xFFFFF8F5)
    val InverseMuted = Color(0xFFE7D6CF)
    val InverseRaised = Color(0xFF3B2D29)

    val Tertiary = Color(0xFF006A63)
    val TertiaryContainer = Color(0xFFC4ECE6)
    val OnTertiaryContainer = Color(0xFF00201D)

    val Success = Color(0xFF166534)
    val IncContainer = Color(0xFFFFF4CC)
    val OnIncContainer = Color(0xFF4A3500)
    val IncText = Color(0xFF7A4F00)
    val Error = Color(0xFFBA1A1A)
    val ErrorOutline = Color(0xFFF2B8B5)
}
