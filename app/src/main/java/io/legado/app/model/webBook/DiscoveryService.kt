package io.legado.app.model.webBook

import io.legado.app.constant.BookSourceType
import io.legado.app.constant.BookType
import io.legado.app.data.AppDatabase
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.rule.ExploreKind
import io.legado.app.help.book.isNotShelf
import io.legado.app.help.book.isOnLineTxt
import io.legado.app.help.source.exploreKinds
import io.legado.app.model.BookshelfAdder
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.CancellationException
import org.jsoup.Jsoup
import java.security.MessageDigest
import java.util.UUID

/** All source rules, login state, category URLs and temporary books remain on Android. */
class DiscoveryService(
    private val db: AppDatabase,
    private val engine: Engine = NativeEngine,
    private val clock: () -> Long = { android.os.SystemClock.elapsedRealtime() },
    private val bridgeStore: BridgeBookStore? = null,
    private val addToShelf: (Book, List<BookChapter>, BookSource) -> BookshelfAdder.Result =
        { book, chapters, source -> BookshelfAdder.add(book, chapters, source) }
) {
    interface Engine {
        suspend fun kinds(source: BookSource): List<ExploreKind>
        suspend fun books(source: BookSource, url: String, page: Int): List<Book>
        suspend fun search(source: BookSource, query: String, page: Int): List<Book>
        suspend fun info(source: BookSource, book: Book): Book
        suspend fun chapters(source: BookSource, book: Book): List<BookChapter>
        suspend fun content(source: BookSource, book: Book, chapter: BookChapter, nextUrl: String?): String
    }
    object NativeEngine : Engine {
        override suspend fun kinds(source: BookSource) = source.exploreKinds()
        override suspend fun books(source: BookSource, url: String, page: Int) =
            WebBook.exploreBookAwait(source, url, page, shouldBreak = { it >= 200 }).map { it.toBook() }
        override suspend fun search(source: BookSource, query: String, page: Int) =
            WebBook.searchBookAwait(source, query, page, shouldBreak = { it >= 200 }).map { it.toBook() }
        override suspend fun info(source: BookSource, book: Book) = WebBook.getBookInfoAwait(source, book)
        override suspend fun chapters(source: BookSource, book: Book) =
            WebBook.getChapterListAwait(source, book, runPerJs = true, isFromBookInfo = true).getOrThrow()
        override suspend fun content(source: BookSource, book: Book, chapter: BookChapter, nextUrl: String?) =
            WebBook.getContentAwait(source, book, chapter, nextUrl, discoveryPreview = true)
    }

    data class Source(val id: String, val name: String, val group: String?, val canSearch: Boolean, val type: Int = BookSourceType.default)
    data class Category(val id: String?, val title: String, val available: Boolean, val interactive: Boolean)
    data class Reader(val bookUrl: String, val name: String, val author: String,
        val durChapterIndex: Int, val durChapterPos: Int, val type: Int = BookType.text)
    data class Item(val id: String, val name: String, val author: String, val intro: String?,
        val kind: String?, val wordCount: String?, val latestChapterTitle: String?,
        val sourceName: String, val hasCover: Boolean, val reader: Reader?, val type: Int = BookType.text)
    data class Page(val books: List<Item>, val page: Int, val hasMore: Boolean)
    data class Added(val reader: Reader, val added: Boolean)
    data class Chapter(val id: String, val title: String, val volume: Boolean? = null, val locked: Boolean? = null)
    data class ChapterText(val title: String, val content: String, val format: String = "text",
        val resources: List<String>? = null, val hls: Boolean? = null,
        val images: List<String>? = null, val streams: List<String>? = null)
    private data class CachedChapter(val id: String, val chapter: BookChapter)
    private data class CachedCategory(val sourceUrl: String, val url: String)
    private class CachedBook(val sourceUrl: String, var book: Book) {
        val mutex = Mutex()
        var detailed = false
        var previewToc: List<CachedChapter>? = null
    }
    private data class Entry<T>(val value: T, var touched: Long)
    private val categories = LinkedHashMap<String, Entry<CachedCategory>>(16, .75f, true)
    private val books = LinkedHashMap<String, Entry<CachedBook>>(16, .75f, true)
    private val cacheLock = Any()

    private suspend fun <T> request(block: suspend () -> T): T = try { block() }
    catch (e: CancellationException) { throw e }
    catch (e: Exception) {
        throw IllegalStateException("Không tải được dữ liệu từ nguồn. Kiểm tra đăng nhập hoặc thử nguồn trên điện thoại.")
    }

    private fun digest(value: String) = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray()).toHexString()

    private fun sourceId(url: String) = digest(url).take(24)

    fun bridgeSources() = sources().filter { bridgeType(it.type) != null }

    private fun bridgeSource(id: String) = source(id).also {
        check(bridgeType(it.bookSourceType) != null) { "Bridge không hỗ trợ loại nguồn này." }
    }

    private fun bridgeType(sourceType: Int) = when (sourceType) {
        BookSourceType.default -> BookType.text
        BookSourceType.image -> BookType.image
        BookSourceType.audio -> BookType.audio
        BookSourceType.video -> BookType.video
        else -> null
    }

    private fun supportsBridge(book: Book, source: BookSource) =
        (book.type and BookType.allBookType) == bridgeType(source.bookSourceType)

    private fun store() = checkNotNull(bridgeStore) { "Bridge chưa khả dụng." }
    private fun categoryId(source: BookSource, url: String) = digest(source.bookSourceUrl + '\u0000' + url)
    private fun bridgeId(book: Book) = digest(book.origin + '\u0000' + book.bookUrl)


    fun sources(): List<Source> = db.bookSourceDao.allEnabledPart
        .filter { it.enabledExplore && it.hasExploreUrl && it.bookSourceType != BookSourceType.file }
        .mapNotNull { part -> db.bookSourceDao.getBookSource(part.bookSourceUrl)?.let {
            Source(sourceId(it.bookSourceUrl), it.bookSourceName, it.bookSourceGroup, !it.searchUrl.isNullOrBlank(), it.bookSourceType)
        } }

    private fun source(id: String): BookSource {
        val part = db.bookSourceDao.allEnabledPart.firstOrNull {
            it.enabledExplore && it.hasExploreUrl && sourceId(it.bookSourceUrl) == id
        } ?: error("Nguồn không còn bật Khám phá. Hãy tải lại danh sách nguồn.")
        return sourceByUrl(part.bookSourceUrl)
    }

    private fun sourceByUrl(url: String): BookSource {
        val source = db.bookSourceDao.getBookSource(url)
            ?: error("Nguồn đã bị xóa. Hãy tải lại Khám phá.")
        check(source.enabled && source.enabledExplore && !source.exploreUrl.isNullOrBlank() &&
            source.bookSourceType in listOf(BookSourceType.default, BookSourceType.image, BookSourceType.audio, BookSourceType.video)) { "Nguồn không còn bật Khám phá" }
        return source
    }

    private fun <T> put(cache: LinkedHashMap<String, Entry<T>>, id: String, value: T, limit: Int) = synchronized(cacheLock) {
        cache.entries.removeAll { clock() - it.value.touched > TTL }
        cache[id] = Entry(value, clock())
        while (cache.size > limit) cache.remove(cache.keys.first())
    }

    private fun <T> get(cache: LinkedHashMap<String, Entry<T>>, id: String): T = synchronized(cacheLock) {
        val entry = cache[id]
        check(entry != null && clock() - entry.touched <= TTL) {
            "Phiên Khám phá đã hết hạn. Hãy tải lại danh sách truyện."
        }
        entry.touched = clock()
        entry.value
    }

    suspend fun categories(sourceId: String, bridge: Boolean = false): List<Category> {
        val source = if (bridge) bridgeSource(sourceId) else source(sourceId)
        return request { engine.kinds(source) }.take(500).map { kind ->
            check(!kind.title.startsWith("ERROR:")) { "Không tải được danh mục. Kiểm tra nguồn trên điện thoại." }
            val url = kind.url
            val id = if (kind.type == ExploreKind.Type.url && !url.isNullOrBlank()) {
                (if (bridge) categoryId(source, url) else UUID.randomUUID().toString()).also {
                    put(categories, it, CachedCategory(source.bookSourceUrl, url), 2048)
                }
            } else null
            Category(id, kind.title.take(256), id != null,
                kind.type != ExploreKind.Type.url && kind.type != ExploreKind.Type.text)
        }
    }

    suspend fun list(sourceId: String, categoryId: String?, query: String?, page: Int, limit: Int = 200, bridge: Boolean = false): Page {
        require(page in 1..1000) { "Số trang không hợp lệ" }
        require(limit in 1..200) { "Giới hạn kết quả không hợp lệ" }
        val source = if (bridge) bridgeSource(sourceId) else source(sourceId)
        val keyword = query?.trim().orEmpty()
        require(keyword.length <= 200) { "Từ khóa quá dài" }
        val result = if (keyword.isNotEmpty()) {
            check(!source.searchUrl.isNullOrBlank()) { "Nguồn này chưa hỗ trợ tìm kiếm" }
            request { engine.search(source, keyword, page) }
        } else {
            val id = requireNotNull(categoryId) { "Hãy chọn danh mục" }
            if (bridge && runCatching { get(categories, id) }.getOrNull() == null) categories(sourceId, true)
            val category = get(categories, id)
            require(category.sourceUrl == source.bookSourceUrl) { "Danh mục không thuộc nguồn đã chọn" }
            request { engine.books(source, category.url, page) }
        }
        val items = result.asSequence().filter {
            !bridge || (it.bookUrl.isNotBlank() && it.name.isNotBlank() && supportsBridge(it, source))
        }.distinctBy { it.bookUrl }.take(limit).map { book ->
            book.origin = source.bookSourceUrl
            book.originName = source.bookSourceName
            val id = if (bridge) bridgeId(book).also {
                store().remember(it, book)
            } else UUID.randomUUID().toString()
            if (!bridge) put(books, id, CachedBook(source.bookSourceUrl, book), 512)
            item(id, book, bridge)
        }.toList()
        return Page(items, page, items.isNotEmpty())
    }

    suspend fun bridgeSearch(query: String, page: Int): Page = coroutineScope {
        require(query.isNotBlank() && query.length <= 200) { "Từ khóa tìm kiếm không hợp lệ." }
        require(page in 1..1000) { "Số trang không hợp lệ." }
        val byType = bridgeSources().filter { it.canSearch }.groupBy { it.type }.values
        val sources = (0 until 8).asSequence().flatMap { index ->
            byType.asSequence().mapNotNull { it.getOrNull(index) }
        }.take(8).toList()
        val slots = Semaphore(4)
        val results = sources.map { source ->
            async {
                slots.withPermit {
                    withTimeoutOrNull(9000) {
                        try {
                            list(source.id, null, query, page, limit = 200, bridge = true)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            null
                        }
                    }
                }
            }
        }.awaitAll().filterNotNull()
        check(sources.isEmpty() || results.isNotEmpty()) { "Không tìm được kết quả do các nguồn không phản hồi." }
        Page(results.flatMap { it.books }, page, results.any { it.hasMore })
    }

    private fun cachedBook(id: String, bridge: Boolean): CachedBook {
        if (!bridge) return get(books, id)
        require(id.length == 64) { "Mã truyện Bridge không hợp lệ." }
        return synchronized(cacheLock) {
            runCatching { get(books, id) }.getOrNull() ?: run {
                val book = store().resolve(id) ?: error("Không tìm thấy mã truyện Bridge trên thiết bị này.")
                CachedBook(book.origin, book).also { put(books, id, it, 512) }
            }
        }
    }

    private fun shelf(book: Book): Book? = (db.bookDao.getBook(book.bookUrl)
        ?: db.bookDao.getBook(book.name, book.author))?.takeUnless { it.isNotShelf }
    private fun reader(book: Book) = Reader(book.bookUrl, book.name, book.author, book.durChapterIndex, book.durChapterPos, book.type)
    private fun item(id: String, book: Book, bridge: Boolean = false) = Item(id, book.name.take(512), book.author.take(512),
        book.intro?.let { introText(it) }, book.kind?.take(512),
        book.wordCount?.take(128), book.latestChapterTitle?.take(512), book.originName,
        !book.coverUrl.isNullOrBlank(), if (bridge) null else shelf(book)?.let(::reader), book.type)

    private fun introText(value: String) = plainText(value.take(32768)).take(8192)

    private fun plainText(value: String): String {
        val document = Jsoup.parse(value)
        document.select("script,style,noscript").remove()
        document.select("br").forEach { it.replaceWith(org.jsoup.nodes.TextNode("\n")) }
        document.select("p,div,li,h1,h2,h3,h4,blockquote,section,article,hr").forEach {
            it.before(org.jsoup.nodes.TextNode("\n"))
            it.appendChild(org.jsoup.nodes.TextNode("\n"))
        }
        return document.body().wholeText().replace("\r\n", "\n").replace('\r', '\n')
            .lines().joinToString("\n") { it.trimEnd() }.replace(Regex("\n{3,}"), "\n\n").trim()
    }

    private suspend fun details(cached: CachedBook, source: BookSource, bridge: Boolean = false): Book {
        // The current source type must win over a detail/TOC cached before the source was edited.
        if (bridge && cached.detailed && !supportsBridge(cached.book, source)) {
            cached.detailed = false
            cached.previewToc = null
        }
        if (!cached.detailed) {
            cached.book = request { engine.info(source, cached.book) }
            cached.detailed = true
            cached.book.infoHtml = null
        }
        return cached.book
    }

    suspend fun info(id: String, bridge: Boolean = false): Item {
        val cached = cachedBook(id, bridge)
        return cached.mutex.withLock {
            val source = sourceByUrl(cached.sourceUrl)
            val book = details(cached, source, bridge)
            if (bridge) requirePreviewBook(book, source, true)
            item(id, book, bridge)
        }
    }

    suspend fun cover(id: String, bridge: Boolean = false): String? {
        val cached = cachedBook(id, bridge)
        return cached.mutex.withLock {
            val source = sourceByUrl(cached.sourceUrl)
            if (bridge && cached.book.coverUrl.isNullOrBlank()) details(cached, source, bridge = true).coverUrl else cached.book.coverUrl
        }
    }

    private fun requirePreviewBook(book: Book, source: BookSource, bridge: Boolean) {
        if (bridge) {
            check(supportsBridge(book, source)) { "Bridge không hỗ trợ loại nội dung này." }
        } else {
            check(book.isOnLineTxt && book.type and NON_TEXT == 0 &&
                !source.getContentRule().content.isNullOrBlank()) { "Chỉ có thể đọc ngoài Tủ sách với truyện chữ." }
            return
        }
        val type = bridgeType(source.bookSourceType)
        // The native audio/video reader also supports TOC entries that are direct media links.
        check(type == BookType.audio || type == BookType.video || !source.getContentRule().content.isNullOrBlank()) {
            "Nguồn chưa có quy tắc tải nội dung."
        }
    }

    private suspend fun toc(cached: CachedBook, source: BookSource, bridgeBookId: String?): List<CachedChapter> {
        val book = details(cached, source, bridge = bridgeBookId != null)
        requirePreviewBook(book, source, bridgeBookId != null)
        return cached.previewToc ?: request { engine.chapters(source, book) }.also {
            check(it.isNotEmpty()) { "Nguồn không trả về mục lục." }
        }.let { chapters ->
            val occurrences = mutableMapOf<String, Int>()
            chapters.map {
                val id = if (bridgeBookId != null) {
                    val index = occurrences.getOrDefault(it.url, 0)
                    occurrences[it.url] = index + 1
                    digest(bridgeBookId + '\u0000' + it.url + '\u0000' + index)
                } else UUID.randomUUID().toString()
                CachedChapter(id, it)
            }
        }.also { cached.previewToc = it }
    }

    suspend fun previewChapters(id: String, bridge: Boolean = false): List<Chapter> {
        val cached = cachedBook(id, bridge)
        return cached.mutex.withLock {
            toc(cached, sourceByUrl(cached.sourceUrl), id.takeIf { bridge }).map {
                Chapter(it.id, plainText(it.chapter.title), it.chapter.isVolume.takeIf { bridge },
                    (it.chapter.isVip && !it.chapter.isPay).takeIf { bridge })
            }
        }
    }

    suspend fun previewContent(
        id: String, chapterId: String, bridge: Boolean = false,
        media: (suspend (BookSource, Book, BookChapter, String) -> ChapterText)? = null
    ): ChapterText {
        val cached = cachedBook(id, bridge)
        return cached.mutex.withLock {
            val source = sourceByUrl(cached.sourceUrl)
            val toc = if (bridge) toc(cached, source, id) else cached.previewToc
                ?: error("Hãy mở lại mục lục trước khi đọc chương.")
            val index = toc.indexOfFirst { it.id == chapterId }
            check(index >= 0) { "Chương không thuộc mục lục này. Hãy mở lại mục lục." }
            val book = cached.book
            requirePreviewBook(book, source, bridge)
            val chapter = toc[index].chapter.copy()
            val nextUrl = toc.getOrNull(index + 1)?.chapter?.url
            if (bridge && bridgeType(source.bookSourceType) != BookType.text) {
                check(!chapter.isVolume) { "Mục này không phải chương hoặc tập." }
                val resolver = requireNotNull(media) { "Chưa bật Bridge đa phương tiện." }
                withTimeoutOrNull(60_000) {
                    val content = if (source.getContentRule().content.isNullOrBlank()) chapter.getAbsoluteURL()
                        else request { engine.content(source, book, chapter, nextUrl) }
                    resolver(source, book, chapter, content).copy(title = plainText(chapter.title))
                } ?: error("Quá thời gian tải nội dung đa phương tiện.")
            } else {
                val content = request { engine.content(source, book, chapter, nextUrl) }
                ChapterText(plainText(chapter.title), plainText(content))
            }
        }
    }

    suspend fun add(id: String): Added {
        val cached = get(books, id)
        return cached.mutex.withLock {
            val source = sourceByUrl(cached.sourceUrl)
            // An already-shelved identity always keeps its source, settings and progress.
            shelf(cached.book)?.let { return@withLock Added(reader(it), false) }
            val book = details(cached, source)
            shelf(book)?.let { return@withLock Added(reader(it), false) }
            val chapters = request { engine.chapters(source, book) }
            check(chapters.isNotEmpty()) { "Chưa có mục lục. Hãy thử lại trước khi thêm vào kệ." }
            sourceByUrl(cached.sourceUrl)
            val result = addToShelf(book, chapters, source)
            Added(reader(result.book), result.added)
        }
    }

    companion object {
        private const val TTL = 30 * 60 * 1000L
        private val NON_TEXT = BookType.video or BookType.audio or BookType.image or BookType.webFile
    }
}
