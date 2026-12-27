package io.legado.app.help.config

import androidx.annotation.StringRes
import io.legado.app.R
import io.legado.app.utils.getPrefString
import io.legado.app.utils.putPrefString
import splitties.init.appCtx

enum class BookInfoAccentPreset(
    val key: String,
    @StringRes val label: Int,
    private val day: Long? = null,
    private val night: Long? = null
) {
    THEME("theme", R.string.book_info_accent_theme),
    MOSS("moss", R.string.book_info_accent_moss, 0xff174c40, 0xffa2e3c8),
    INK("ink", R.string.book_info_accent_ink, 0xff244577, 0xffafcbff),
    AMBER("amber", R.string.book_info_accent_amber, 0xff734112, 0xffffd48f);

    fun color(isNight: Boolean): Int? = (if (isNight) night else day)?.toInt()

    companion object {
        fun fromKey(key: String?): BookInfoAccentPreset = entries.firstOrNull { it.key == key } ?: THEME
    }
}

object BookInfoComponentConfig {
    private const val ACCENT_KEY = "bookInfoAccentPreset"

    fun loadAccent(): BookInfoAccentPreset =
        BookInfoAccentPreset.fromKey(appCtx.getPrefString(ACCENT_KEY))

    fun saveAccent(preset: BookInfoAccentPreset) {
        appCtx.putPrefString(ACCENT_KEY, preset.key)
    }
}
