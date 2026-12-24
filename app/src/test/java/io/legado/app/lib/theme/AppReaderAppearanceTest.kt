package io.legado.app.lib.theme

import io.legado.app.lib.theme.appearance.AppAppearance
import android.app.Application
import android.graphics.drawable.ColorDrawable
import io.legado.app.constant.PreferKey
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.utils.putPrefString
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
class AppReaderAppearanceTest {

    @Test
    fun appearanceLayersOverBothReaderProfilesWithoutWritingTheirSettings() {
        val app = RuntimeEnvironment.getApplication().apply { injectAsAppCtx() }
        val profiles = ReadBookConfig.backupLayoutFiles()

        for (style in listOf(AppAppearance.Style.EDITORIAL, AppAppearance.Style.NEUMORPHISM)) {
            app.putPrefString(PreferKey.appAppearanceStyle, style.key)
            for (epub in listOf(false, true)) {
                ReadBookConfig.selectLayout(epub)
                for (nightMode in listOf(false, true)) {
                    AppConfig.themeMode = if (nightMode) "2" else "1"
                    val palette = AppAppearance.palette(style, nightMode)
                    assertEquals(style, ReadBookConfig.readerAppearance)
                    assertEquals(palette.paper, ReadBookConfig.solidPageBackgroundColor())
                    assertEquals(palette.ink, ReadBookConfig.textColor)
                    assertEquals(palette.accent, ReadBookConfig.textAccentColor)
                    assertEquals(!nightMode, ReadBookConfig.pageStatusIconDark)
                    assertFalse(ReadBookConfig.pageHasImageBackground)
                    ReadBookConfig.upBg(400, 800)
                    assertEquals(palette.paper, (ReadBookConfig.bg as ColorDrawable).color)
                }
            }
        }

        AppConfig.isEInkMode = true
        assertFalse(ReadBookConfig.usesAppAppearance)
        AppConfig.isEInkMode = false
        app.putPrefString(PreferKey.appAppearanceStyle, AppAppearance.Style.DEFAULT.key)
        assertFalse(ReadBookConfig.usesAppAppearance)
        assertEquals(ReadBookConfig.durConfig.curTextColor(), ReadBookConfig.textColor)
        assertEquals(profiles, ReadBookConfig.backupLayoutFiles())
    }
}
