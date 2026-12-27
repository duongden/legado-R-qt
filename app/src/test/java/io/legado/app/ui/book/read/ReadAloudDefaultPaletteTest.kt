package io.legado.app.ui.book.read

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import io.legado.app.lib.theme.appearance.AppAppearance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadAloudDefaultPaletteTest {

    @Test
    fun selectedEngineAndPlaybackUseDistinctColorPairsDayAndNight() {
        for (night in listOf(false, true)) {
            val style = AppAppearance.Style.DEFAULT
            val palette = AppAppearance.palette(style, night)
            val colors = palette.asPlayerColors(style, night, Color.Red)

            assertEquals(Color(palette.field), colors.selectedEngineFill)
            assertEquals(Color(palette.accent), colors.selectedEngineInk)
            assertEquals(Color(palette.mutedInk), colors.selectedEngineDetailInk)
            assertEquals(Color(palette.accent), colors.capsulePlayFill)
            assertEquals(Color(palette.onAccent), colors.capsulePlayInk)
            assertReadable(colors.selectedEngineInk, colors.selectedEngineFill)
            assertReadable(colors.selectedEngineDetailInk, colors.selectedEngineFill)
            assertReadable(colors.capsulePlayInk, colors.capsulePlayFill)
            for (emphasis in listOf(0f, .5f, 1f)) {
                assertReadable(colors.cueInk(emphasis), colors.background)
            }
        }
    }

    private fun assertReadable(ink: Color, surface: Color) {
        val first = ink.compositeOver(surface).luminance()
        val second = surface.luminance()
        val contrast = (maxOf(first, second) + .05f) / (minOf(first, second) + .05f)
        assertTrue("Rendered text contrast is $contrast", contrast >= 4.5f)
    }
}
