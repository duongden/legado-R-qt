package io.legado.app.help.config

import android.app.Application
import android.graphics.Color
import io.legado.app.constant.PreferKey
import io.legado.app.lib.theme.ThemeStore
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.appearance.AppAppearance
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.titleTextColor
import io.legado.app.utils.defaultSharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, manifest = Config.NONE)
class InkPaletteEInkTest {
    private val app = RuntimeEnvironment.getApplication().apply { injectAsAppCtx() }

    @Test
    fun inkAppliesToColorModesWhileEInkReadsOnlyExplicitTextOverrides() {
        AppConfig.themeMode = "1"
        ThemeConfig.applyDefaultAppColors(app)
        val ink = AppAppearance.palette(AppAppearance.Style.DEFAULT, false).ink
        assertEquals(ink, app.primaryTextColor)
        assertEquals(ink, app.titleTextColor)

        AppConfig.themeMode = "3"
        AppConfig.isEInkMode = true
        ThemeConfig.applyTheme(app)
        assertEquals(Color.BLACK, app.primaryTextColor)
        assertEquals(Color.BLACK, app.titleTextColor)
        assertEquals(Color.BLACK, ThemeStore.textColorPrimary(app))
        assertEquals(Color.BLACK, app.accentColor)

        AppConfig.uiFontColor = "#334455"
        AppConfig.titleFontColor = "#223311"
        ThemeConfig.applyTheme(app)
        assertEquals(0xFF334455.toInt(), app.primaryTextColor)
        assertEquals(0xFF223311.toInt(), app.titleTextColor)
        assertEquals(app.primaryTextColor, ThemeStore.textColorPrimary(app))
    }

    @Test
    fun anExistingInkOptInDropsOnlyItsGeneratedTextColors() {
        val prefs = app.defaultSharedPreferences
        prefs.edit()
            .putBoolean("builtinInkColorsMigrated", true)
            .putBoolean(PreferKey.useInkPalette, true)
            .putString(PreferKey.uiFontColor, "#ff142f38")
            .putString(PreferKey.titleFontColor, "#334455")
            .putString(PreferKey.uiFontColorN, "#ffe2ebea")
            .commit()
        ThemePackageManager.migrateBuiltinColors(app)
        assertFalse(prefs.contains(PreferKey.uiFontColor))
        assertEquals("#334455", prefs.getString(PreferKey.titleFontColor, null))
        assertEquals("#ffe2ebea", prefs.getString(PreferKey.uiFontColorN, null))

        prefs.edit().putString(PreferKey.uiFontColor, "#ff142f38").commit()
        ThemePackageManager.migrateBuiltinColors(app)
        assertEquals("#ff142f38", prefs.getString(PreferKey.uiFontColor, null))
    }
}
