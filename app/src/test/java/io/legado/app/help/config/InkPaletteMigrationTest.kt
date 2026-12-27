package io.legado.app.help.config

import android.app.Application
import android.content.SharedPreferences
import io.legado.app.help.storage.BackupConfig
import io.legado.app.constant.PreferKey
import io.legado.app.lib.theme.ThemeRuntimeKeys
import io.legado.app.lib.theme.appearance.AppAppearance
import io.legado.app.lib.theme.onAppAccentColor
import io.legado.app.utils.defaultSharedPreferences
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, manifest = Config.NONE)
class InkPaletteMigrationTest {
    private val app = RuntimeEnvironment.getApplication().apply { injectAsAppCtx() }
    private val prefs = app.defaultSharedPreferences

    @Test
    fun restoringOlderExplicitColorsClearsOnlyTheImportedModesInkChoice() {
        prefs.edit().putBoolean(PreferKey.useInkPalette, true)
            .putBoolean(PreferKey.useInkPaletteNight, true).commit()
        val legacy = mapOf(PreferKey.cNAccent to 0xFFFF9900.toInt())
        val edit = prefs.edit()
        BackupConfig.prepareRestoredPaletteChoices(edit, legacy)
        edit.commit()
        assertTrue(prefs.getBoolean(PreferKey.useInkPalette, false))
        assertFalse(prefs.contains(PreferKey.useInkPaletteNight))
    }

    @Test
    fun automaticKitProjectionDoesNotPublishItsAccentOverTheChosenPalette() {
        ThemeConfig.applyDefaultAppColors(app)
        val expected = AppAppearance.palette(AppAppearance.Style.DEFAULT, false).accent
        val custom = ThemeConfig.getThemeConfig(app, false).copy(accentColor = "#A64C40")
        val observed = mutableListOf<Int>()
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { preferences, key ->
            if (key == PreferKey.cAccent) observed.add(preferences.getInt(key, 0))
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        try {
            ThemeConfig.applyConfig(app, custom, switchNightMode = false, notify = false, preserveColorChoice = true)
            assertEquals(expected, prefs.getInt(PreferKey.cAccent, 0))
            assertTrue(observed.all { it == expected })
        } finally {
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }

    @Test
    fun onlyUnchangedColorsOfThePreviousBuiltinPackMigrate() {
        prefs.edit()
            .putString(PreferKey.dThemeName, "Built-in day")
            .putString(PreferKey.dThemeDirName, "builtin_day")
            .putInt(PreferKey.cPrimary, 0xFFEFF1F5.toInt())
            .putInt(PreferKey.cAccent, 0xFF553311.toInt())
            .putString(PreferKey.uiFontColor, "#ff4c4f69")
            .putString(PreferKey.dNThemeName, "Personal")
            .putInt(PreferKey.cNAccent, 0xFFC6A0F6.toInt()).commit()
        ThemePackageManager.migrateBuiltinColors(app)
        assertFalse(prefs.contains(PreferKey.cPrimary))
        assertFalse(prefs.contains(PreferKey.uiFontColor))
        assertEquals(0xFF553311.toInt(), prefs.getInt(PreferKey.cAccent, 0))
        assertEquals(0xFFC6A0F6.toInt(), prefs.getInt(PreferKey.cNAccent, 0))
        prefs.edit().putInt(PreferKey.cPrimary, 0xFFEFF1F5.toInt()).commit()
        ThemePackageManager.migrateBuiltinColors(app)
        assertTrue(prefs.contains(PreferKey.cPrimary))
    }

    @Test
    fun usingInkColorsKeepsTheFontAndModeAndAllowsANewExplicitTheme() {
        AppConfig.themeMode = "2"
        prefs.edit().putString(PreferKey.themeMode, "2")
            .putString(PreferKey.appAppearanceStyle, AppAppearance.Style.DEFAULT.key)
            .putString(PreferKey.uiFontPathN, "personal-font")
            .putString(PreferKey.dNThemeName, "Personal")
            .putString(PreferKey.themeShelfColorN, "#606060").commit()
        ThemeConfig.applyDefaultAppColors(app)
        assertEquals("2", AppConfig.themeMode)
        assertEquals("personal-font", prefs.getString(PreferKey.uiFontPathN, null))
        assertEquals("Personal", prefs.getString(PreferKey.dNThemeName, null))
        assertFalse(prefs.contains(PreferKey.themeShelfColorN))
        for (night in listOf(false, true)) {
            val palette = AppAppearance.palette(AppAppearance.Style.DEFAULT, night)
            val base = ThemeConfig.getThemeConfig(app, night)
            val custom = base.copy(accentColor = "#A64C40")
            ThemeConfig.applyConfig(app, custom, switchNightMode = false, notify = false, preserveColorChoice = true)
            val accentKey = if (night) PreferKey.cNAccent else PreferKey.cAccent
            assertEquals(palette.accent, prefs.getInt(accentKey, 0))
            assertFalse(prefs.contains(ThemeRuntimeKeys.uiFontColor(night)))
            assertFalse(prefs.contains(ThemeRuntimeKeys.titleFontColor(night)))
            ThemeConfig.applyConfig(app, custom, switchNightMode = false, notify = false)
            assertEquals(0xFFA64C40.toInt(), prefs.getInt(accentKey, 0))
        }
        assertFalse(AppConfig.isEInkMode)
        assertTrue(AppConfig.isNightTheme)
        assertEquals(AppAppearance.Style.DEFAULT, AppAppearance.current(app))
        assertEquals(0xFF102A2D.toInt(), app.onAppAccentColor(0xFF92C8C6.toInt()))
        assertEquals(android.graphics.Color.BLACK, app.onAppAccentColor(0xFFFF8A65.toInt()))
    }
}
