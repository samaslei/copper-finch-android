package com.akadi.studenthub.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test

class HighContrastTest {
    private fun ratio(a: Color, b: Color): Float {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05f) / (lo + 0.05f)
    }

    @After fun normal() { AkColor.highContrast = { false } }

    @Test
    fun highContrastTextReachesAaaAndBordersStandOut() {
        AkColor.highContrast = { true }
        for (bg in listOf(AkColor.Bg, AkColor.SurfaceLow, AkColor.Surface)) {
            for (text in listOf(AkColor.Muted, AkColor.Faint, AkColor.Primary, AkColor.Tertiary, AkColor.IncText)) {
                assertTrue("$text on $bg", ratio(text, bg) >= 7f)
            }
            assertTrue("outline on $bg", ratio(AkColor.Outline, bg) >= 3f)
        }
        assertTrue(ratio(AkColor.InverseMuted, AkColor.Inverse) >= 7f)
    }
}
