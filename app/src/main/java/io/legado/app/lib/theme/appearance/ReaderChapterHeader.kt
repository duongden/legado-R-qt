package io.legado.app.lib.theme.appearance

import android.content.Context
import io.legado.app.R
import io.legado.app.help.book.ChapterHeading
import io.legado.app.utils.uiString

data class ReaderChapterHeader(
    val bookName: String,
    val chapterLabel: String,
    val muted: Int,
    val accent: Int,
    val rule: Int,
    val editorial: Boolean = true
) {
    internal val chapterGapDp get() = if (editorial) 4f else 6f
    internal val titleGapDp get() = if (editorial) 6f else 9f
    internal val contentGapDp get() = if (editorial) 16f else 20f

    internal fun label(heading: ChapterHeading.Parts?): String =
        heading?.number?.let { "$chapterLabel $it" }.orEmpty()

    internal companion object {
        const val bookSizeSp = 10f
        const val chapterSizeSp = 10f
        const val titleMaxSp = 15
        const val titleLineHeight = 1.18f
        const val ruleWidthDp = 32f
        const val ruleGapDp = 5f

        fun create(context: Context, bookName: String): ReaderChapterHeader {
            val palette = AppAppearance.palette(context)
            return ReaderChapterHeader(
                bookName.trim(),
                context.uiString(R.string.chapter),
                palette.mutedInk,
                palette.accent,
                palette.rule,
                editorial = AppAppearance.isEditorial(context)
            )
        }
    }
}
