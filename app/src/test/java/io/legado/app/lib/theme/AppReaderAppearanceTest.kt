package io.legado.app.lib.theme

import android.app.Application
import android.graphics.drawable.ColorDrawable
import io.legado.app.constant.BookType
import io.legado.app.constant.PreferKey
import io.legado.app.data.entities.Book
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.help.config.ReadStyleConfigParser
import io.legado.app.help.config.ReaderPaletteOverrides
import io.legado.app.help.config.ThemeConfig
import io.legado.app.lib.theme.appearance.AppAppearance
import io.legado.app.model.localBook.epubcore.template.EpubBookTemplateSelection
import io.legado.app.model.localBook.epubcore.template.EpubReaderTemplateStore
import io.legado.app.utils.GSON
import io.legado.app.utils.putPrefInt
import io.legado.app.utils.putPrefString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, manifest = Config.NONE)
class AppReaderAppearanceTest {

    private lateinit var app: Application

    @Before
    fun resetReaderProfiles() {
        app = RuntimeEnvironment.getApplication().apply { injectAsAppCtx() }
        AppConfig.themeMode = "1"
        AppConfig.isEInkMode = false
        ReadBookConfig.isComic = false
        ReadBookConfig.selectLayout(false)
        ReadBookConfig.initConfigs()
        ReadBookConfig.initShareConfig()
        ReadBookConfig.styleSelect = 0
    }

    @Test
    fun defaultTrackingReachesTheReaderAndPageScriptsInBothLayouts() {
        for (epub in listOf(false, true)) {
            ReadBookConfig.selectLayout(epub)
            ReadBookConfig.shareLayout = false
            ReadBookConfig.durConfig = ReadBookConfig.Config(letterSpacing = 0.1f)
            for (language in listOf("vi", "en")) {
                app.putPrefString(PreferKey.language, language)
                assertEquals(0f, ReadBookConfig.letterSpacing, 0f)
                assertEquals(0f, ReadBookConfig.scriptConfig().letterSpacing, 0f)
            }
            app.putPrefString(PreferKey.language, "zh")
            assertEquals(0.1f, ReadBookConfig.letterSpacing, 0f)
            assertEquals(0.1f, ReadBookConfig.durConfig.letterSpacing, 0f)
        }
    }

    @Test
    fun chosenTrackingSurvivesExportOfTheSharedLayout() {
        app.putPrefString(PreferKey.language, "vi")
        ReadBookConfig.selectLayout(true)
        ReadBookConfig.durConfig = ReadBookConfig.Config(letterSpacing = 0f)
        ReadBookConfig.shareLayout = true
        ReadBookConfig.shareConfig = ReadBookConfig.Config(letterSpacing = 0.1f)
        assertEquals(0f, ReadBookConfig.letterSpacing, 0f)

        ReadBookConfig.letterSpacing = 0.1f
        assertEquals(0.1f, ReadBookConfig.letterSpacing, 0f)
        assertEquals(0.1f, ReadBookConfig.scriptConfig().letterSpacing, 0f)
        val exported = ReadStyleConfigParser.decode(GSON.toJson(ReadBookConfig.getExportConfig()))
        assertTrue(exported.letterSpacingCustomized)
        assertEquals(0.1f, exported.letterSpacingForLanguage("vi"), 0f)
    }

    @Test
    fun appearanceLayersOverBothReaderProfilesWithoutWritingTheirSettings() {
        val profiles = ReadBookConfig.backupLayoutFiles()

        for (style in AppAppearance.Style.entries) {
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
        assertEquals(ReadBookConfig.durConfig.curTextColor(), ReadBookConfig.textColor)
        AppConfig.isEInkMode = false
        app.putPrefString(PreferKey.appAppearanceStyle, AppAppearance.Style.DEFAULT.key)
        assertFalse(ReadBookConfig.usesAppAppearance)
        assertEquals(AppAppearance.palette(app).ink, ReadBookConfig.textColor)
        assertEquals(profiles, ReadBookConfig.backupLayoutFiles())
    }

    @Test
    fun savedReaderColorsAndImagesTakePrecedenceAndResetOnlyTheActiveMode() {
        val legacy = ReadBookConfig.durConfig.copy(bgType = 2, bgStr = "custom-paper.png")
        ReadBookConfig.durConfig = legacy
        val originalText = legacy.curTextColor()
        assertTrue(ReadBookConfig.pageHasImageBackground)
        assertEquals(originalText, ReadBookConfig.textColor)

        val day = AppAppearance.palette(AppAppearance.Style.DEFAULT, false)
        val night = AppAppearance.palette(AppAppearance.Style.DEFAULT, true)
        AppConfig.themeMode = "2"
        assertEquals(night.paper, ReadBookConfig.solidPageBackgroundColor())
        assertEquals(night.ink, ReadBookConfig.textColor)

        AppConfig.themeMode = "1"
        ReadBookConfig.useAppPagePalette()
        val customInk = 0xFF283F43.toInt()
        ReadBookConfig.setPageTextColor(customInk)
        assertFalse(ReadBookConfig.pageHasImageBackground)
        assertEquals(day.paper, ReadBookConfig.solidPageBackgroundColor())
        assertEquals(customInk, ReadBookConfig.textColor)
        assertEquals(day.accent, ReadBookConfig.textAccentColor)

        val decoded = ReadStyleConfigParser.decode(GSON.toJson(ReadBookConfig.getExportConfig()))
        assertEquals(ReaderPaletteOverrides.TEXT, decoded.paletteOverrides(night = false))
        assertEquals(0, decoded.paletteOverrides(night = true))
        assertEquals("custom-paper.png", decoded.bgStr)
        assertEquals(customInk, decoded.curTextColor())
    }

    @Test
    fun nativeAndDirectPagesUseTheSameDefaultInkPaperAndSelectionDayAndNight() {
        for (epub in listOf(false, true)) {
            ReadBookConfig.selectLayout(epub)
            for (night in listOf(false, true)) {
                AppConfig.themeMode = if (night) "2" else "1"
                val palette = AppAppearance.palette(AppAppearance.Style.DEFAULT, night)
                assertEquals(palette.canvas, ReadBookConfig.solidPageBackgroundColor())
                assertEquals(palette.ink, ReadBookConfig.textColor)
                val selection = ReadBookConfig.pageSelectionColor(app)
                assertEquals(palette.accent and 0xFFFFFF, selection and 0xFFFFFF)
                assertTrue((selection ushr 24) in 1..254)
            }
        }
    }

    @Test
    fun epubTemplateInheritanceDoesNotWriteIntoLocalBooksOrTextProfiles() {
        val txt = Book(originName = "text.txt", type = BookType.text or BookType.local)
        val epub = txt.copy(originName = "publication.epub")
        ReadBookConfig.selectLayout(true)
        ReadBookConfig.config.readerTemplateId = ""
        assertNull(EpubBookTemplateSelection.activeId(txt))
        assertNull(EpubBookTemplateSelection.activeId(epub))
        ReadBookConfig.config.readerTemplateId = EpubReaderTemplateStore.defaultId
        assertEquals(EpubReaderTemplateStore.defaultId, EpubBookTemplateSelection.activeId(txt))
        assertNull(EpubBookTemplateSelection.activeId(epub))
        epub.readConfig = Book.ReadConfig(epubReaderTemplateId = "user.custom")
        assertEquals("user.custom", EpubBookTemplateSelection.activeId(epub))

        for (style in listOf(AppAppearance.Style.EDITORIAL, AppAppearance.Style.NEUMORPHISM)) {
            app.putPrefString(PreferKey.appAppearanceStyle, style.key)
            assertNull(EpubBookTemplateSelection.activeId(txt))
            assertNull(EpubBookTemplateSelection.activeId(epub))
        }
        app.putPrefString(PreferKey.appAppearanceStyle, AppAppearance.Style.DEFAULT.key)
        assertEquals("user.custom", EpubBookTemplateSelection.activeId(epub))
        ReadBookConfig.config.readerTemplateId = ""
        AppConfig.isEInkMode = true
        assertEquals(EpubReaderTemplateStore.defaultId, EpubBookTemplateSelection.activeId(txt))
        assertEquals("", ReadBookConfig.config.readerTemplateId)
        AppConfig.isEInkMode = false
        assertNull(EpubBookTemplateSelection.activeId(txt))
    }

    @Test
    fun applicationDefaultsAndReaderPaperShareTheCanvasAndRespectExplicitApplicationColors() {
        for (night in listOf(false, true)) {
            AppConfig.themeMode = if (night) "2" else "1"
            val palette = AppAppearance.palette(AppAppearance.Style.DEFAULT, night)
            ThemeConfig.applyTheme(app)
            assertEquals(palette.ink, app.primaryTextColor)
            assertEquals(palette.mutedInk, app.secondaryTextColor)
            assertEquals(palette.paper, app.backgroundColor)
            assertEquals(palette.panel, app.bottomBackground)
            assertEquals(palette.accent, app.accentColor)
            assertEquals(palette.paper, ReadBookConfig.solidPageBackgroundColor())
        }

        AppConfig.themeMode = "1"
        val customBackground = 0xFFFAF0DE.toInt()
        val customAccent = 0xFF723329.toInt()
        app.putPrefInt(PreferKey.cBackground, customBackground)
        app.putPrefInt(PreferKey.cAccent, customAccent)
        AppConfig.uiFontColor = "#372815"
        ThemeConfig.applyTheme(app)
        assertEquals(customBackground, ThemeConfig.getFallbackBackgroundColor(app))
        assertEquals(customBackground, app.backgroundColor)
        assertEquals(customAccent, app.accentColor)
        assertEquals(0xFF372815.toInt(), app.primaryTextColor)
    }
}
