package io.legado.app.ui.book.searchContent

import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.UnderlineSpan

data class SearchResult(
    val resultCount: Int = 0,
    val resultCountWithinChapter: Int = 0,
    val resultText: String = "",
    val chapterTitle: String = "",
    val query: String = "",
    val pageSize: Int = 0,
    val chapterIndex: Int = 0,
    val pageIndex: Int = 0,
    val queryIndexInResult: Int = 0,
    val queryIndexInChapter: Int = 0,
    val isRegex: Boolean = false,
    val matchLength: Int = 0,
    val directFragment: String? = null
) {
    companion object {
        const val DIRECT_FRAGMENT_PREFIX = "__legado_search:"
    }

    fun highlightedSnippet(accentColor: Int, underline: Boolean): CharSequence {
        if (matchLength <= 0 || queryIndexInResult !in resultText.indices ||
            matchLength > resultText.length - queryIndexInResult
        ) return resultText

        return SpannableString(resultText).apply {
            setSpan(
                if (underline) UnderlineSpan() else ForegroundColorSpan(accentColor),
                queryIndexInResult,
                queryIndexInResult + matchLength,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
    }
}
