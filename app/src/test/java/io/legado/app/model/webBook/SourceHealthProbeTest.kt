package io.legado.app.model.webBook

import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.rule.ContentRule
import io.legado.app.data.entities.rule.ExploreKind
import io.legado.app.utils.GSON
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class SourceHealthProbeTest {
    private val source = BookSource(bookSourceUrl = "https://fixture.invalid", bookSourceName = "Fixture",
        bookSourceGroup = "Keep", searchUrl = "/search", ruleContent = ContentRule(content = "body"))

    private class Fixture : DiscoveryService.Engine {
        val calls = mutableListOf<String>()
        var searchResult = true
        var searchDelay = 0L
        var detailError: Exception? = null
        var readable = true
        override suspend fun kinds(source: BookSource) = emptyList<ExploreKind>()
        override suspend fun books(source: BookSource, url: String, page: Int) = emptyList<Book>()
        override suspend fun search(source: BookSource, query: String, page: Int): List<Book> {
            calls += "search:$query:$page"
            delay(searchDelay)
            return if (searchResult) listOf(
                Book(bookUrl = "https://fixture.invalid/book", name = "<b>Truyện A</b>"),
                Book(bookUrl = "https://fixture.invalid/book", name = "Duplicate")
            ) else emptyList()
        }
        override suspend fun info(source: BookSource, book: Book): Book {
            calls += "detail"
            detailError?.let { throw it }
            return book.apply { name = "Truyện A"; author = "Tác giả" }
        }
        override suspend fun chapters(source: BookSource, book: Book) = listOf(
            BookChapter(title = "Tập", isVolume = true),
            BookChapter(title = "Chương khóa", isVip = true, url = "locked"),
            BookChapter(title = "Chương thử", isVip = !readable, url = "sample"),
            BookChapter(title = "Chương kế", isVip = !readable, url = "next")
        ).also { calls += "catalog" }
        override suspend fun content(source: BookSource, book: Book, chapter: BookChapter, nextUrl: String?): String {
            calls += "content:${chapter.url}:$nextUrl"
            return "<script>private-script</script><p>Nội dung thử</p><p>https://fixture.invalid/private</p><p>Cookie: private-token</p>"
        }
    }

    @Test fun summarizesFourStepsWithoutRulesOrPrivateData() = runBlocking {
        val engine = Fixture()
        var time = 0L
        val result = SourceHealthProbe(engine, { 1234L }, { (++time) * 2_000L }).run(source, "Mẫu")
        assertEquals(1234L, result.checkedAt)
        assertEquals("slow", result.status)
        assertEquals(listOf("search:Mẫu:1", "detail", "catalog", "content:sample:next"), engine.calls)
        assertEquals(listOf("ok", "ok", "ok", "ok"), result.steps.map { it.status })
        assertEquals(1, result.steps[0].count)
        assertEquals("Truyện A", result.steps[0].sample)
        assertEquals(listOf("intro", "cover"), result.steps[1].missing)
        assertEquals(4, result.steps[2].count)
        assertTrue(result.steps[3].sample!!.contains("Nội dung thử"))
        val json = GSON.toJson(result)
        listOf("fixture.invalid", "private-script", "private-token").forEach { assertFalse(json.contains(it)) }
        assertEquals("Keep", source.bookSourceGroup)
        assertTrue(source.enabled)
    }

    @Test fun separatesEmptyTimedOutAndFailedStagesWithoutRunningDownstream() = runBlocking {
        val engine = Fixture()
        val probe = SourceHealthProbe(engine, { 0L }, { 0L }, timeoutMs = 50)
        engine.searchResult = false
        val empty = probe.run(source, "Mẫu")
        assertEquals("noBooks", empty.steps.first().reason)
        assertEquals(listOf("failed", "skipped", "skipped", "skipped"), empty.steps.map { it.status })
        engine.searchDelay = 400
        assertEquals("timeout", probe.run(source, "Mẫu").steps.first().reason)
        engine.searchDelay = 0
        engine.searchResult = true
        engine.detailError = IllegalArgumentException("private details")
        assertEquals("sourceError", probe.run(source, "Mẫu").steps[1].reason)
        assertTrue(engine.calls.none { it == "catalog" })
        engine.detailError = null
        engine.readable = false
        assertEquals("noReadableChapter", probe.run(source, "Mẫu").steps.last().reason)
        assertTrue(engine.calls.none { it.startsWith("content:") })
    }

    @Test fun propagatesCancellationWithoutReportingASourceFailure() = runBlocking {
        val engine = Fixture().apply { detailError = CancellationException("stop") }
        val error = runCatching { SourceHealthProbe(engine, { 0L }, { 0L }).run(source, "Mẫu") }.exceptionOrNull()
        assertTrue(error is CancellationException)
    }
}
