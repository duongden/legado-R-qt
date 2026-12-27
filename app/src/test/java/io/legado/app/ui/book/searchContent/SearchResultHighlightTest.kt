package io.legado.app.ui.book.searchContent

import android.app.Application
import android.graphics.Color
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.UnderlineSpan
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, manifest = Config.NONE)
class SearchResultHighlightTest {

    private val result = SearchResult(
        resultText = "<b>Việt</b> & Việt",
        queryIndexInResult = 3,
        matchLength = 4
    )

    @Test
    fun `only the supplied match is colored and markup remains literal`() {
        val snippet = result.highlightedSnippet(Color.BLUE, underline = false) as Spanned
        val match = snippet.getSpans(0, snippet.length, ForegroundColorSpan::class.java).single()

        assertEquals(result.resultText, snippet.toString())
        assertEquals(3, snippet.getSpanStart(match))
        assertEquals(7, snippet.getSpanEnd(match))
        assertEquals(Color.BLUE, match.foregroundColor)
    }

    @Test
    fun `e ink underlines the exact match and invalid offsets preserve plain text`() {
        val snippet = result.highlightedSnippet(Color.BLUE, underline = true) as Spanned
        val match = snippet.getSpans(0, snippet.length, UnderlineSpan::class.java).single()

        assertEquals(3, snippet.getSpanStart(match))
        assertEquals(7, snippet.getSpanEnd(match))
        assertEquals(
            result.resultText,
            result.copy(queryIndexInResult = 16, matchLength = Int.MAX_VALUE)
                .highlightedSnippet(Color.BLUE, underline = true)
        )
    }
}
