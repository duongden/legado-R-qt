package io.legado.app.lib.theme

import io.legado.app.lib.theme.appearance.AppAppearance
import io.legado.app.ui.widget.compose.AppControlDefaults
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow
import kotlin.math.roundToInt

class AppAppearanceTest {

    @Test
    fun normalSizeTextMeetsContrastTargetOnDayAndNightSurfaces() {
        for (style in AppAppearance.Style.entries) {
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

    @Test
    fun inkControlTextRemainsReadableWhenHoveredAndPressed() {
        for (night in listOf(false, true)) {
            val p = AppAppearance.palette(AppAppearance.Style.DEFAULT, night)
            for ((ink, base) in listOf(p.onAccent to p.accent, p.ink to p.field, p.accent to p.field)) {
                for (amount in listOf(AppControlDefaults.HoverOverlay, AppControlDefaults.PressOverlay)) {
                    fun channel(shift: Int): Int {
                        val bg = (base ushr shift) and 255
                        val fg = (ink ushr shift) and 255
                        return (bg + amount * (fg - bg)).roundToInt() shl shift
                    }
                    val background = 0xff000000.toInt() or channel(16) or channel(8) or channel(0)
                    assertReadable(ink, background)
                }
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
