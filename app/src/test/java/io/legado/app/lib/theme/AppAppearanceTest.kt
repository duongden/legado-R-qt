package io.legado.app.lib.theme

import io.legado.app.lib.theme.appearance.AppAppearance
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class AppAppearanceTest {

    @Test
    fun normalSizeTextMeetsContrastTargetOnDayAndNightSurfaces() {
        for (style in listOf(AppAppearance.Style.EDITORIAL, AppAppearance.Style.NEUMORPHISM)) {
            for (nightMode in listOf(false, true)) {
                val palette = AppAppearance.palette(style, nightMode)
                val surfaces = listOf(palette.canvas, palette.paper, palette.panel, palette.field)
                for (surface in surfaces) {
                    assertReadable(palette.ink, surface)
                    assertReadable(palette.mutedInk, surface)
                    assertReadable(palette.accent, surface)
                }
                assertReadable(palette.onAccent, palette.accent)
            }
        }
    }

    private fun assertReadable(foreground: Int, background: Int) {
        val first = luminance(foreground)
        val second = luminance(background)
        val contrast = (maxOf(first, second) + 0.05) / (minOf(first, second) + 0.05)
        assertTrue("Contrast $contrast for ${foreground.toUInt().toString(16)} on ${background.toUInt().toString(16)}", contrast >= 4.5)
    }

    private fun luminance(color: Int): Double {
        fun channel(shift: Int): Double {
            val srgb = (color ushr shift and 255) / 255.0
            return if (srgb <= 0.04045) srgb / 12.92 else ((srgb + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
    }
}
