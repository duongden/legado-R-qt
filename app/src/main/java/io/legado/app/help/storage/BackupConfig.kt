package io.legado.app.help.storage

import android.content.SharedPreferences
import io.legado.app.R
import io.legado.app.constant.PreferKey
import io.legado.app.lib.theme.ThemeRuntimeKeys
import io.legado.app.utils.FileUtils
import io.legado.app.utils.GSON
import io.legado.app.utils.fromJsonObject
import splitties.init.appCtx

/**
 * 备份配置
 */
@Suppress("ConstPropertyName")
object BackupConfig {

    private val ignoreConfigPath = FileUtils.getPath(appCtx.filesDir, "restoreIgnore.json")
    val ignoreConfig: HashMap<String, Boolean> by lazy {
        val file = FileUtils.createFileIfNotExist(ignoreConfigPath)
        val json = file.readText()
        GSON.fromJsonObject<HashMap<String, Boolean>>(json).getOrNull() ?: hashMapOf()
    }

    private const val readConfigKey = "readConfig"
    private const val themeConfigKey = "themeConfig"
    private const val coverConfigKey = "coverConfig"
    private const val localBookKey = "localBook"
    private const val sourceRuntimeKey = "sourceRuntime"

    val ignoreOptions = listOf(
        readConfigKey to R.string.read_config,
        PreferKey.themeMode to R.string.theme_mode,
        PreferKey.appAppearanceStyle to R.string.app_appearance_style,
        themeConfigKey to R.string.theme_config,
        coverConfigKey to R.string.cover_config,
        PreferKey.bookshelfLayout to R.string.bookshelf_layout,
        PreferKey.showRss to R.string.show_rss,
        PreferKey.threadCount to R.string.thread_count,
        localBookKey to R.string.local_book,
        sourceRuntimeKey to R.string.source_runtime_backup
    )

    //自动忽略keys
    private val ignorePrefKeys = arrayOf(
        PreferKey.defaultCover,
        PreferKey.defaultCoverDark,
        PreferKey.backupPath,
        PreferKey.defaultBookTreeUri,
        PreferKey.webDavDeviceName,
        PreferKey.launcherIcon,
        PreferKey.bitmapCacheSize,
        PreferKey.webServiceWakeLock,
        PreferKey.readAloudWakeLock,
        PreferKey.audioPlayWakeLock,
        PreferKey.readerDataRepairVersion,
        PreferKey.advancedTitleLottieJson,
        PreferKey.advancedTitleLottiePath
    )

    //阅读配置
    private val readPrefKeys = arrayOf(
        PreferKey.readStyleSelect,
        PreferKey.comicStyleSelect,
        PreferKey.shareLayout,
        PreferKey.hideStatusBar,
        PreferKey.hideNavigationBar,
        PreferKey.autoReadSpeed,
        PreferKey.clickActionTL,
        PreferKey.clickActionTC,
        PreferKey.clickActionTR,
        PreferKey.clickActionML,
        PreferKey.clickActionMC,
        PreferKey.clickActionMR,
        PreferKey.clickActionBL,
        PreferKey.clickActionBC,
        PreferKey.clickActionBR
    )

    private val themePrefKeys = arrayOf(
        PreferKey.useInkPalette,
        PreferKey.useInkPaletteNight,
        PreferKey.cPrimary,
        PreferKey.cAccent,
        PreferKey.cBackground,
        PreferKey.cBBackground,
        PreferKey.bgImage,
        PreferKey.bgImageBlurring,
        PreferKey.bookInfoBgImage,
        PreferKey.uiCornerScale,
        PreferKey.uiCornerScaleN,
        PreferKey.uiLayoutAlpha,
        PreferKey.uiLayoutAlphaN,
        PreferKey.uiCornerSearchFollow,
        PreferKey.uiCornerSearchFollowN,
        PreferKey.uiCornerReplyFollow,
        PreferKey.uiCornerReplyFollowN,
        PreferKey.dialogAlpha,
        PreferKey.dialogAlphaN,
        PreferKey.themeCardColor,
        PreferKey.themeCardColorN,
        PreferKey.themeMutedColor,
        PreferKey.themeMutedColorN,
        PreferKey.themeSearchFieldBackgroundColor,
        PreferKey.themeSearchFieldBackgroundColorN,
        PreferKey.themeTabBackgroundColor,
        PreferKey.themeTabBackgroundColorN,
        PreferKey.themeShelfColor,
        PreferKey.themeShelfColorN,
        PreferKey.themeCardShadow,
        PreferKey.themeCardShadowN,
        PreferKey.themeCardBackgroundBlur,
        PreferKey.themeCardBackgroundBlurN,
        PreferKey.fontScale,
        PreferKey.fontScaleN,
        PreferKey.uiFontPath,
        PreferKey.uiFontPathN,
        PreferKey.titleFontPath,
        PreferKey.titleFontPathN,
        PreferKey.uiFontColor,
        PreferKey.uiFontColorN,
        PreferKey.titleFontColor,
        PreferKey.titleFontColorN,
        PreferKey.tNavBar,
        PreferKey.cNPrimary,
        PreferKey.cNAccent,
        PreferKey.cNBackground,
        PreferKey.cNBBackground,
        PreferKey.bgImageN,
        PreferKey.bgImageNBlurring,
        PreferKey.bookInfoBgImageN,
        PreferKey.panelBgImage,
        PreferKey.panelBgImageN,
        PreferKey.panelBgScaleType,
        PreferKey.panelBgScaleTypeN,
        PreferKey.panelBorderColor,
        PreferKey.panelBorderColorN,
        PreferKey.panelBorderAlpha,
        PreferKey.panelBorderAlphaN,
        PreferKey.tNavBarN
    )

    private val coverPrefKeys = arrayOf(
        PreferKey.useDefaultCover,
        PreferKey.loadCoverOnlyWifi,
        PreferKey.loadCoverHighQuality,
        PreferKey.bookCoverShadow,
        PreferKey.coverShowName,
        PreferKey.coverShowAuthor,
        PreferKey.coverShowNameN,
        PreferKey.coverShowAuthorN
    )

    // A backup from before the ink palette existed can still carry an explicit
    // pack color. Its mode must not inherit the destination's opt-in.
    internal fun prepareRestoredPaletteChoices(editor: SharedPreferences.Editor, settings: Map<String, *>) {
        if (ignoreThemeConfig) return
        for (night in listOf(false, true)) {
            val flag = if (night) PreferKey.useInkPaletteNight else PreferKey.useInkPalette
            if (flag in settings) continue
            val colorKeys = listOf(
                if (night) PreferKey.cNPrimary else PreferKey.cPrimary,
                if (night) PreferKey.cNAccent else PreferKey.cAccent,
                if (night) PreferKey.cNBackground else PreferKey.cBackground,
                if (night) PreferKey.cNBBackground else PreferKey.cBBackground,
                if (night) PreferKey.panelBorderColorN else PreferKey.panelBorderColor,
                ThemeRuntimeKeys.uiFontColor(night),
                ThemeRuntimeKeys.titleFontColor(night),
                ThemeRuntimeKeys.themeCardColor(night),
                ThemeRuntimeKeys.themeMutedColor(night),
                ThemeRuntimeKeys.themeSearchFieldBackgroundColor(night),
                ThemeRuntimeKeys.themeTabBackgroundColor(night),
                ThemeRuntimeKeys.themeShelfColor(night)
            )
            if (colorKeys.any { it in settings }) editor.remove(flag)
        }
    }

    fun keyIsNotIgnore(key: String): Boolean {
        return when {
            ignorePrefKeys.contains(key) -> false
            ignoreReadConfig && readPrefKeys.contains(key) -> false
            ignoreThemeConfig && themePrefKeys.contains(key) -> false
            ignoreCoverConfig && coverPrefKeys.contains(key) -> false
            PreferKey.themeMode == key && ignoreThemeMode -> false
            PreferKey.appAppearanceStyle == key && ignoreConfig[key] == true -> false
            PreferKey.bookshelfLayout == key && ignoreBookshelfLayout -> false
            PreferKey.showRss == key && ignoreShowRss -> false
            PreferKey.threadCount == key && ignoreThreadCount -> false
            else -> true
        }
    }

    val ignoreReadConfig: Boolean
        get() = ignoreConfig[readConfigKey] == true
    private val ignoreThemeMode: Boolean
        get() = ignoreConfig[PreferKey.themeMode] == true
    private val ignoreThemeConfig: Boolean
        get() = ignoreConfig[themeConfigKey] == true
    private val ignoreCoverConfig: Boolean
        get() = ignoreConfig[coverConfigKey] == true
    private val ignoreBookshelfLayout: Boolean
        get() = ignoreConfig[PreferKey.bookshelfLayout] == true
    private val ignoreShowRss: Boolean
        get() = ignoreConfig[PreferKey.showRss] == true
    private val ignoreThreadCount: Boolean
        get() = ignoreConfig[PreferKey.threadCount] == true
    val ignoreLocalBook: Boolean
        get() = ignoreConfig[localBookKey] == true
    val ignoreSourceRuntime: Boolean
        get() = ignoreConfig[sourceRuntimeKey] == true

    fun saveIgnoreConfig() {
        val json = GSON.toJson(ignoreConfig)
        FileUtils.createFileIfNotExist(ignoreConfigPath).writeText(json)
    }

}
