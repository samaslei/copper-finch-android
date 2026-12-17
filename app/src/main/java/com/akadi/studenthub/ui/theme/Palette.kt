package com.akadi.studenthub.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * B3 "Shape library" palette: Material 3 tonal roles built around the
 * Copper Finch accent (#A84A24), as approved in the B3 mockup.
 * The design-system spec should adopt these before they change here.
 */
object AkColor {
    /** Read on every color lookup below, so flipping it recomposes the app. Set from Settings at start. */
    var highContrast: () -> Boolean = { false }
    private fun pick(normal: Long, strong: Long) = Color(if (highContrast()) strong else normal)

    val Bg = Color(0xFFFFF8F5)
    val Ink = Color(0xFF231914)
    val Muted get() = pick(0xFF53433D, 0xFF2E211C)
    /** Supporting text under a name: quieter than Muted, still 4.5:1 on SurfaceLow. */
    val Quiet get() = pick(0xFF75635C, 0xFF53433D)
    val Faint get() = pick(0xFF8A7770, 0xFF53433D)

    val Primary get() = pick(0xFFA84A24, 0xFF7A2E0E)
    val OnPrimary = Color(0xFFFFFFFF)
    val PrimaryContainer = Color(0xFFFFDBCF)
    val OnPrimaryContainer = Color(0xFF390C00)
    val PrimaryLight = Color(0xFFFFB59A)

    /** Cards and list rows. */
    val SurfaceLow = Color(0xFFFCEDE7)

    /** Nav bar, neutral chips, back buttons. */
    val Surface = Color(0xFFF7E4DC)
    val Outline get() = pick(0xFFD8C2B9, 0xFF6F5B53)

    /** Dark pills: GWA, selected chips. */
    val Inverse = Color(0xFF231914)
    val OnInverse = Color(0xFFFFF8F5)
    val InverseMuted get() = pick(0xFFE7D6CF, 0xFFFFF8F5)
    val InverseRaised = Color(0xFF3B2D29)

    val Tertiary get() = pick(0xFF006A63, 0xFF004D47)
    val TertiaryContainer = Color(0xFFC4ECE6)
    val OnTertiaryContainer = Color(0xFF00201D)

    /**
     * Schedule kinds (palette B "Highlighter"): each kind keeps one colour everywhere.
     * Light fills with dark text; terracotta stays for actions and urgency.
     */
    val KindClass = Color(0xFF9CC3D9)
    val OnKindClass = Color(0xFF0C3A50)
    val KindAssignment = Color(0xFFF4BFA6)
    val OnKindAssignment = Color(0xFF4A1B0C)
    val KindExam = Color(0xFFF2CF6B)
    val OnKindExam = Color(0xFF3D2B00)
    val KindTodo = Color(0xFFA9DACB)
    val OnKindTodo = Color(0xFF04342C)

    /** Upcoming work on Home: the same kind colours as Schedule. Dots only; the text beside them names the kind. */
    val WorkExam = KindExam
    val WorkDue = Color(0xFFF4BFA6)
    val WorkTask = Color(0xFFA9DACB)

    val Success = Color(0xFF166534)
    val IncContainer = Color(0xFFFFF4CC)
    val OnIncContainer = Color(0xFF4A3500)
    val IncText get() = pick(0xFF7A4F00, 0xFF5A3A00)
    val Error = Color(0xFFBA1A1A)
    val ErrorOutline = Color(0xFFF2B8B5)
}
