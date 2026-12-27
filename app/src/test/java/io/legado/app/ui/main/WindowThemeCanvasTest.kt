package io.legado.app.ui.main

import android.app.Application
import android.content.res.Configuration
import android.graphics.Color
import android.view.ContextThemeWrapper
import io.legado.app.R
import io.legado.app.lib.theme.appearance.AppAppearance
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class WindowThemeCanvasTest {
    @Test
    fun windowAndSystemSplashUseTheSameCanvasAsTheFirstPage() {
        val app = RuntimeEnvironment.getApplication()
        for (night in listOf(false, true)) {
            val configuration = Configuration(app.resources.configuration).apply {
                val nightBits = if (night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
                uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or nightBits
            }
            val base = app.createConfigurationContext(configuration)
            val canvas = AppAppearance.palette(AppAppearance.Style.DEFAULT, night).canvas
            val activityTheme = if (night) R.style.AppTheme_Dark else R.style.AppTheme_Light
            val page = ContextThemeWrapper(base, activityTheme)
            val welcome = ContextThemeWrapper(base, R.style.AppTheme_Welcome)
            assertEquals(canvas, page.themeColor(android.R.attr.windowBackground))
            assertEquals(canvas, welcome.themeColor(android.R.attr.windowBackground))
            assertEquals(canvas, welcome.themeColor(android.R.attr.windowSplashScreenBackground))

            val sheet = ContextThemeWrapper(base, R.style.AppTheme_ReaderSearch)
            assertEquals(Color.TRANSPARENT, sheet.themeColor(android.R.attr.windowBackground))
        }
    }

    private fun ContextThemeWrapper.themeColor(attr: Int): Int {
        val values = obtainStyledAttributes(intArrayOf(attr))
        return try {
            values.getColor(0, Color.MAGENTA)
        } finally {
            values.recycle()
        }
    }
}
