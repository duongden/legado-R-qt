package io.legado.app.ui.widget.compose

import android.graphics.Color
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import io.legado.app.lib.theme.appearance.AppAppearance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [28], application = android.app.Application::class, manifest = org.robolectric.annotation.Config.NONE)
class ComposeControlColorsTest {
    @Test
    fun selectedControlsAndPrimaryButtonsUseDifferentReadableColorPairs() {
        for (style in AppAppearance.Style.entries) {
            for (night in listOf(false, true)) {
                val palette = AppAppearance.palette(style, night)
                val colors = lightColorScheme().withAppearanceColors(palette)
                assertEquals(palette.accent, colors.primary.toArgb())
                assertEquals(palette.onAccent, colors.onPrimary.toArgb())
                assertNotEquals(colors.primary, colors.secondaryContainer)
                assertEquals(palette.field, colors.secondaryContainer.toArgb())
                assertTrue(ColorUtils.calculateContrast(colors.onSecondaryContainer.toArgb(), palette.field) >= 4.5)
            }
        }
    }

    @Test
    fun customAccentOnAMatchingTintFallsBackToReadableInk() {
        val custom = AppAppearance.palette(AppAppearance.Style.DEFAULT, false)
            .copy(accent = Color.YELLOW, field = Color.YELLOW, ink = Color.BLACK)
        val colors = lightColorScheme().withAppearanceColors(custom)
        assertEquals(Color.BLACK, colors.onSecondaryContainer.toArgb())
    }
}
