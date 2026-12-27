package io.legado.app.lib.theme.appearance

import android.content.Context
import android.graphics.Color
import androidx.core.graphics.ColorUtils
import io.legado.app.R
import io.legado.app.help.book.ChapterHeading
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.utils.uiString

data class ReaderChapterHeader(
    val chapterLabel: String,
    val numberColor: Int,
    val ruleColor: Int,
    val centered: Boolean,
    val numberSizeSp: Float = 11f,
    val bookTitle: String = "",
    val bookColor: Int = numberColor
) {
    internal fun label(heading: ChapterHeading.Parts?): String =
        heading?.number?.let { "$chapterLabel $it" }.orEmpty()

    internal companion object {
        const val titleMaxSp = 14
        const val titleSizeRatio = .8f
        const val titleLineHeight = 1.18f
        const val titleGapDp = 4f
        const val bookGapDp = 5f
        const val ruleWidthDp = 24f
        const val ruleGapDp = 4f
        const val contentGapDp = 12f

        fun create(context: Context, bookTitle: String = ""): ReaderChapterHeader {
            val text = ReadBookConfig.textColor
            val background = ReadBookConfig.solidPageBackgroundColor()
                ?.takeIf { Color.alpha(it) == 255 }
            val palette = ReadBookConfig.inheritedPagePalette
            val muted = palette?.mutedInk ?: background?.let { color ->
                ColorUtils.blendARGB(text, color, .18f)
                    .takeIf { ColorUtils.calculateContrast(it, color) >= 4.5 }
            }
            return ReaderChapterHeader(
                context.uiString(R.string.chapter),
                ReadBookConfig.textAccentColor,
                palette?.rule ?: ColorUtils.setAlphaComponent(text, 64),
                centered = ReadBookConfig.isMiddleTitle,
                numberSizeSp = minOf(11f, ReadBookConfig.textSize * .65f),
                bookTitle = bookTitle.trim().replace(Regex("""\s+"""), " "),
                bookColor = muted ?: text
            )
        }
    }
}
