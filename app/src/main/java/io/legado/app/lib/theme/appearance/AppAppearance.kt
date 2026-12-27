package io.legado.app.lib.theme.appearance

import android.content.Context
import io.legado.app.constant.PreferKey
import io.legado.app.help.config.AppConfig
import io.legado.app.utils.getPrefString

internal object AppAppearance {

    enum class Style(val key: String) {
        DEFAULT("default"),
        EDITORIAL("editorial"),
        NEUMORPHISM("neumorphism");

        companion object {
            fun fromKey(key: String?): Style = entries.firstOrNull { it.key == key } ?: DEFAULT
        }
    }

    fun current(context: Context): Style =
        if (AppConfig.isEInkMode) Style.DEFAULT
        else Style.fromKey(context.getPrefString(PreferKey.appAppearanceStyle))

    fun isEnabled(context: Context): Boolean = current(context) != Style.DEFAULT

    fun isEditorial(context: Context): Boolean = current(context) == Style.EDITORIAL

    fun isNeumorphism(context: Context): Boolean = current(context) == Style.NEUMORPHISM

    data class Palette(
        val canvas: Int,
        val paper: Int,
        val panel: Int,
        val field: Int,
        val ink: Int,
        val mutedInk: Int,
        val accent: Int,
        val onAccent: Int,
        val rule: Int
    )

    data class ReliefStyle(
        val raisedOffset: Float, val raisedBlur: Float,
        val insetOffset: Float, val insetBlur: Float, val gutter: Float,
        val dayLight: Int, val dayDark: Int,
        val nightLight: Int, val nightDark: Int
    )

    // At a depth of 6 dp, the raised shadow uses about ±3.5 dp offset and 22 dp blur.
    val reliefStyle = ReliefStyle(
        raisedOffset = .58f, raisedBlur = 3.65f, insetOffset = .63f, insetBlur = 2.1f, gutter = 1.55f,
        dayLight = 0xE6FFFFFF.toInt(), dayDark = 0x80A1AEC8.toInt(),
        nightLight = 0x80506382.toInt(), nightDark = 0xBB0C131E.toInt()
    )

    fun cornerScale(style: Style): Float? = when (style) {
        Style.DEFAULT -> null
        Style.EDITORIAL -> .6f
        Style.NEUMORPHISM -> 1.4f
    }

    private val defaultDay = Palette(
        canvas = 0xFFF6F8F7.toInt(),
        paper = 0xFFF6F8F7.toInt(),
        panel = 0xFFE3ECEB.toInt(),
        field = 0xFFE3ECEB.toInt(),
        ink = 0xFF142F38.toInt(),
        mutedInk = 0xFF4E636B.toInt(),
        accent = 0xFF16686D.toInt(),
        onAccent = 0xFFFFFFFF.toInt(),
        rule = 0xFFCCD8D8.toInt()
    )

    private val defaultNight = Palette(
        canvas = 0xFF151D21.toInt(),
        paper = 0xFF151D21.toInt(),
        panel = 0xFF243437.toInt(),
        field = 0xFF243437.toInt(),
        ink = 0xFFE2EBEA.toInt(),
        mutedInk = 0xFFA6B9BA.toInt(),
        accent = 0xFF92C8C6.toInt(),
        onAccent = 0xFF102A2D.toInt(),
        rule = 0xFF36484B.toInt()
    )

    private val editorialDay = Palette(
        canvas = 0xFFF7F4ED.toInt(),
        paper = 0xFFFFFBF3.toInt(),
        panel = 0xFFF0EBE1.toInt(),
        field = 0xFFEAE4D8.toInt(),
        ink = 0xFF292622.toInt(),
        mutedInk = 0xFF625A50.toInt(),
        accent = 0xFF874733.toInt(),
        onAccent = 0xFFFFFBF3.toInt(),
        rule = 0xFFD9D0C3.toInt()
    )

    private val editorialNight = Palette(
        canvas = 0xFF1C1C19.toInt(),
        paper = 0xFF20201C.toInt(),
        panel = 0xFF24241F.toInt(),
        field = 0xFF30302A.toInt(),
        ink = 0xFFECE5D7.toInt(),
        mutedInk = 0xFFBDB3A3.toInt(),
        accent = 0xFFE6A788.toInt(),
        onAccent = 0xFF352016.toInt(),
        rule = 0xFF3F3D35.toInt()
    )

    private val softDay = Palette(
        canvas = 0xFFEBF0FA.toInt(),
        paper = 0xFFEBF0FA.toInt(),
        panel = 0xFFE7EDF7.toInt(),
        field = 0xFFDFE6F3.toInt(),
        ink = 0xFF253247.toInt(),
        mutedInk = 0xFF4B5B73.toInt(),
        accent = 0xFF395F92.toInt(),
        onAccent = 0xFFF5F8FF.toInt(),
        rule = 0xFFBFCADD.toInt()
    )

    private val softNight = Palette(
        canvas = 0xFF202938.toInt(),
        paper = 0xFF222C3B.toInt(),
        panel = 0xFF242F40.toInt(),
        field = 0xFF1B2432.toInt(),
        ink = 0xFFECF2FE.toInt(),
        mutedInk = 0xFFB2C0D8.toInt(),
        accent = 0xFFADC9F6.toInt(),
        onAccent = 0xFF192840.toInt(),
        rule = 0xFF465771.toInt()
    )

    fun palette(style: Style, nightMode: Boolean): Palette = when (style) {
        Style.NEUMORPHISM -> if (nightMode) softNight else softDay
        Style.DEFAULT -> if (nightMode) defaultNight else defaultDay
        Style.EDITORIAL -> if (nightMode) editorialNight else editorialDay
    }

    fun surfaceColor(palette: Palette, key: String): Int? = when (key) {
        PreferKey.themeCardColor -> palette.paper
        PreferKey.themeMutedColor, PreferKey.themeTabBackgroundColor -> palette.panel
        PreferKey.themeSearchFieldBackgroundColor -> palette.field
        PreferKey.themeShelfColor -> palette.canvas
        else -> null
    }

    fun palette(context: Context, nightMode: Boolean = AppConfig.isNightTheme): Palette =
        palette(current(context), nightMode)
}
