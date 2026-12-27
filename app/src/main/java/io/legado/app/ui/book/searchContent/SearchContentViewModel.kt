package io.legado.app.ui.book.searchContent


import android.app.Application
import io.legado.app.base.BaseViewModel
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.help.book.BookHelp
import io.legado.app.help.book.ContentProcessor
import io.legado.app.help.config.AppConfig
import io.legado.app.utils.ChineseUtils
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONArray
import java.util.concurrent.ConcurrentHashMap

class SearchContentViewModel(application: Application) : BaseViewModel(application) {
    companion object {
        var replaceEnabled: Boolean = false
        var regexReplace: Boolean = false
    }
    var bookUrl: String = ""
    var book: Book? = null
    private var contentProcessor: ContentProcessor? = null
    var lastQuery: String = ""
    var searchResultCounts = 0
    val cacheChapterNames: MutableSet<String> = ConcurrentHashMap.newKeySet()
    val searchResultList: MutableList<SearchResult> = mutableListOf()

    fun initBook(bookUrl: String, directBook: Book?, success: () -> Unit) {
        this.bookUrl = bookUrl
        execute {
            book = directBook ?: appDb.bookDao.getBook(bookUrl)
            book?.let {
                contentProcessor = ContentProcessor.get(it.name, it.origin)
            }
        }.onSuccess {
            success.invoke()
        }
    }

    suspend fun searchChapter(
        query: String,
        chapter: BookChapter,
        useReplace: Boolean = replaceEnabled,
        useRegex: Boolean = regexReplace
    ): List<SearchResult> {
        val searchResultsWithinChapter: MutableList<SearchResult> = mutableListOf()
        val book = book ?: return searchResultsWithinChapter
        val chapterContent = BookHelp.getContent(book, chapter) ?: return searchResultsWithinChapter
        currentCoroutineContext().ensureActive()
        chapter.title = when (AppConfig.chineseConverterType) {
            1 -> ChineseUtils.t2s(chapter.title)
            2 -> ChineseUtils.s2t(chapter.title)
            else -> chapter.title
        }
        currentCoroutineContext().ensureActive()
        val mContent = contentProcessor!!.getContent(
            book, chapter, chapterContent, useReplace = useReplace
        ).toString()
        return findMatches(query, chapter, mContent, useRegex, direct = false)
    }

    internal suspend fun findMatches(
        query: String,
        chapter: BookChapter,
        content: String,
        useRegex: Boolean,
        direct: Boolean
    ): List<SearchResult> {
        if (query.isEmpty()) return emptyList()
        val results = mutableListOf<SearchResult>()
        for (range in searchRanges(content, query, useRegex)) {
            currentCoroutineContext().ensureActive()
            val start = (range.first - 20).coerceAtLeast(0)
            val end = (range.last + 21).coerceAtMost(content.length)
            val snippet = content.substring(start, end)
            val matchStart = range.first - start
            val matchLength = range.last - range.first + 1
            val fragment = if (direct) {
                val anchor = JSONArray()
                    .put(snippet)
                    .put(matchStart)
                    .put(content.substring(range.first, range.last + 1))
                    .put(range.first.toDouble() / content.length.coerceAtLeast(1))
                SearchResult.DIRECT_FRAGMENT_PREFIX + anchor
            } else null
            results += SearchResult(
                resultCountWithinChapter = results.size,
                resultText = snippet,
                chapterTitle = chapter.title,
                query = query,
                chapterIndex = chapter.index,
                queryIndexInResult = matchStart,
                queryIndexInChapter = range.first,
                isRegex = useRegex,
                matchLength = matchLength,
                directFragment = fragment
            )
        }
        return results
    }

    private fun searchRanges(content: String, pattern: String, useRegex: Boolean): Sequence<IntRange> {
        if (useRegex) {
            val expression = try {
                Regex(pattern)
            } catch (_: IllegalArgumentException) {
                return emptySequence()
            }
            return expression.findAll(content).map { it.range }.filterNot { it.isEmpty() }
        }
        return generateSequence(content.indexOf(pattern).takeIf { it >= 0 }) { index ->
            content.indexOf(pattern, index + pattern.length).takeIf { it >= 0 }
        }.map { start ->
            start until (start + pattern.length)
        }
    }

}
