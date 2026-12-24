package io.legado.app.lib.theme

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.appearance.SoftReliefDrawable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import splitties.init.injectAsAppCtx
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, manifest = Config.NONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SoftReliefDrawableTest {
    @Before
    fun setUp() {
        RuntimeEnvironment.getApplication().injectAsAppCtx()
    }

    @Test
    fun raisedShadowFadesToTransparentAtBottomAndRightEdges() {
        for (night in listOf(false, true)) {
            AppConfig.themeMode = if (night) "2" else "1"
            val frame = render(450, 132)
            val bottom = (0..20).map { distance -> Color.alpha(frame.getPixel(225, 131 - distance)) }
            val right = (0..20).map { distance -> Color.alpha(frame.getPixel(449 - distance, 66)) }
            for (edge in listOf(bottom, right)) {
                assertEquals(0, edge.first())
                assertTrue(edge[2] <= 4)
                assertTrue(edge[14] > edge[6] + 10)
                assertTrue(edge.zipWithNext().all { (outer, inner) -> outer <= inner })
            }
            assertEquals(0, Color.alpha(frame.getPixel(449, 131)))
            assertEquals(0, Color.alpha(frame.getPixel(440, 122)))
            assertTrue(Color.alpha(frame.getPixel(411, 102)) > 20)
        }
    }

    @Test
    fun shortNavigationBarRetainsSameBottomRightCornerAsTallPanel() {
        val bar = render(760, 144)
        val panel = render(760, 420)
        for (x in 709..757 step 4) {
            for (offsetFromBottom in 3..34 step 4) {
                val barAlpha = Color.alpha(bar.getPixel(x, bar.height - offsetFromBottom))
                val panelAlpha = Color.alpha(panel.getPixel(x, panel.height - offsetFromBottom))
                assertTrue(
                    "Shadow alpha at x=$x, bottom offset $offsetFromBottom: bar $barAlpha, panel $panelAlpha",
                    abs(barAlpha - panelAlpha) <= 6
                )
            }
        }
    }

    @Test
    fun recessedTabKeepsItsShadowInsideRoundedFace() {
        val tab = render(422, 90, recessed = true)
        assertEquals(0, Color.alpha(tab.getPixel(0, 0)))
        assertEquals(0, Color.alpha(tab.getPixel(421, 89)))
        assertEquals(255, Color.alpha(tab.getPixel(210, 45)))
        assertTrue(tab.getPixel(210, 2) != tab.getPixel(210, 87))
    }

    @Test
    fun transparentInactiveTabDoesNotCastAVisibleShadow() {
        val tab = render(422, 90, color = Color.TRANSPARENT)
        assertEquals(Color.TRANSPARENT, tab.getPixel(211, 45))
        assertEquals(Color.TRANSPARENT, tab.getPixel(211, 80))
    }

    private fun render(
        width: Int,
        height: Int,
        recessed: Boolean = false,
        color: Int = Color.rgb(231, 237, 247)
    ): Bitmap {
        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        SoftReliefDrawable(color, 34f, 18f, recessed).apply {
            setBounds(0, 0, width, height)
            draw(Canvas(result))
        }
        return result
    }
}
