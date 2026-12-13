package io.legado.app.model.webBook

import android.app.Application
import androidx.room.Room
import io.legado.app.api.controller.WebMediaController
import io.legado.app.constant.BookSourceType
import io.legado.app.constant.BookType
import io.legado.app.data.AppDatabase
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.rule.ExploreKind
import io.legado.app.data.entities.rule.ContentRule
import io.legado.app.help.book.isNotShelf
import io.legado.app.model.BookshelfAdder
import io.legado.app.utils.GSON
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.rules.TemporaryFolder
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, manifest = Config.NONE)
class DiscoveryServiceTest {
    @get:Rule val bridgeFolder = TemporaryFolder()
    private lateinit var db: AppDatabase
    private lateinit var service: DiscoveryService
    private val sourceUrl = "https://fixture.invalid"
    private val bookUrl = "$sourceUrl/book"
    private var now = 0L
    private var adds = 0
    private val engine = FixtureEngine()

    private class FixtureEngine : DiscoveryService.Engine {
        var lastPage = 0
        var lastQuery = ""
        var emptyToc = false
        var videoLineToc = false
        var intro = "<b>Giới thiệu</b>"
        var mediaType = BookType.text
        var listType = BookType.text
        var followSourceType = false
        private fun fixtureType(source: BookSource, default: Int) =
            if (followSourceType && source.bookSourceType == BookSourceType.audio) BookType.audio else default
        var nextChapterUrl: String? = null
        var contentCalls = 0
        var extraSearchResults = false
        override suspend fun kinds(source: BookSource) = listOf(
            ExploreKind("Danh mục"), ExploreKind("Mới", "/new?page={{page}}"),
            ExploreKind("Bộ lọc", type = "button", action = "private-script")
        )
        override suspend fun books(source: BookSource, url: String, page: Int): List<Book> {
            lastPage = page
            if (page > 2) return emptyList()
            return listOf(Book(bookUrl = "https://fixture.invalid/book", name = "Truyện",
                author = "Tác giả", type = fixtureType(source, listType), intro = intro, variable = "private-variable"))
        }
        override suspend fun search(source: BookSource, query: String, page: Int): List<Book> {
            lastQuery = query
            val results = books(source, "search", page)
            if (!extraSearchResults || results.isEmpty()) return results
            val first = results.first()
            return listOf(first, first.copy(), first.copy(bookUrl = "${first.bookUrl}-2", name = "Truyện hai"),
                first.copy(bookUrl = "${first.bookUrl}-3", name = "Truyện ba"))
        }
        override suspend fun info(source: BookSource, book: Book) = book.apply {
            type = fixtureType(source, mediaType)
            tocUrl = bookUrl + "/toc"
            totalChapterNum = 7
        }
        override suspend fun chapters(source: BookSource, book: Book) =
            if (emptyToc) emptyList() else if (videoLineToc) listOf(
                BookChapter(bookUrl = book.bookUrl, url = "${book.bookUrl}/movie.m3u8", index = 0,
                    title = "Tuyến phim", isVolume = true),
                BookChapter(bookUrl = book.bookUrl, url = "Tiêu đề trống0", index = 1,
                    title = "Tiêu đề trống", isVolume = true),
                BookChapter(bookUrl = book.bookUrl, url = "${book.bookUrl}/season", index = 2,
                    title = "Mùa 1", isVolume = true),
                BookChapter(bookUrl = book.bookUrl, url = "${book.bookUrl}/episode.mp4", index = 3,
                    title = "Tập 1")
            ) else (0..6).map {
                BookChapter(bookUrl = book.bookUrl, url = "${book.bookUrl}/$it", index = it,
                    title = "Chương ${it + 1}", isVip = it >= 3, isPay = false)
            }
        override suspend fun content(source: BookSource, book: Book, chapter: BookChapter, nextUrl: String?): String {
            nextChapterUrl = nextUrl
            contentCalls++
            return "<p>Nội dung ${chapter.index + 1}</p><script>private-script</script>"
        }
    }
    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        db.bookSourceDao.insert(BookSource(bookSourceUrl = sourceUrl, bookSourceName = "Nguồn",
            exploreUrl = "Mới::/new", searchUrl = "/search?q={{key}}", header = "private-header", jsLib = "private-script",
            ruleContent = ContentRule(content = "$.content")))
        service = DiscoveryService(db, engine, { now }) { book, chapters, _ ->
            adds++
            BookshelfAdder.persist(db, book, chapters)
        }
    }
    @After fun tearDown() { db.close() }
    private suspend fun firstBook(): DiscoveryService.Item {
        val source = service.sources().single()
        val category = service.categories(source.id).first { it.available }
        return service.list(source.id, category.id, null, 1).books.single()
    }

    @Test fun exposesEnabledDiscoverySourcesIncludingMedia() {
        val base = db.bookSourceDao.getBookSource(sourceUrl)!!
        db.bookSourceDao.insert(base.copy(bookSourceUrl = "disabled", enabled = false),
            base.copy(bookSourceUrl = "hidden", enabledExplore = false),
            base.copy(bookSourceUrl = "audio", bookSourceType = BookSourceType.audio))
        assertEquals(2, service.sources().size)
        val json = GSON.toJson(service.sources())
        assertFalse(json.contains(sourceUrl))
        assertFalse(json.contains("private"))
    }
    @Test fun categoriesUseOpaqueIdsAndDoNotExposeActions() = runBlocking {
        val categories = service.categories(service.sources().single().id)
        assertFalse(categories.first().available)
        assertTrue(categories[1].available)
        assertFalse(categories.last().available)
        assertFalse(GSON.toJson(categories).contains("private-script"))
        assertFalse(GSON.toJson(categories).contains("/new"))
    }
    @Test fun browsingAndDetailsDoNotAddOrChangeShelf() = runBlocking {
        val item = firstBook()
        val detail = service.info(item.id)
        assertEquals("Giới thiệu", detail.intro)
        assertNull(db.bookDao.getBook(bookUrl))
        assertEquals(0, adds)
        assertFalse(GSON.toJson(detail).contains("private-variable"))
        assertFalse(GSON.toJson(detail).contains("tocUrl"))
    }
    @Test fun searchResultLimitAppliesAfterDeduplicationWithoutChangingDefault() = runBlocking {
        engine.extraSearchResults = true
        val source = service.sources().single()
        val limited = service.list(source.id, null, "Truyện", 1, limit = 2)
        assertEquals(listOf("Truyện", "Truyện hai"), limited.books.map { it.name })
        assertEquals("Truyện hai", service.info(limited.books.last().id).name)
        assertEquals(3, service.list(source.id, null, "Truyện", 1).books.size)
        assertTrue(runCatching { service.list(source.id, null, "Truyện", 1, limit = 0) }.exceptionOrNull() is IllegalArgumentException)
        assertEquals(0, adds)
    }
    @Test fun introKeepsPlainTextNewlinesAndBlankParagraphs() = runBlocking {
        engine.intro = "Đoạn một\nDòng hai\n\nĐoạn ba"
        assertEquals(engine.intro, service.info(firstBook().id).intro)
    }
    @Test fun introConvertsHtmlBreaksAndBlocksWithoutScripts() = runBlocking {
        engine.intro = "<div>Một<br>Hai</div><p>Ba &amp; bốn</p><script>alert('bad')</script>"
        val intro = service.info(firstBook().id).intro!!
        assertTrue(intro.contains("Một\nHai"))
        assertTrue(intro.contains("\nBa & bốn"))
        assertFalse(intro.contains("alert"))
        assertFalse(intro.contains("<"))
    }
    @Test fun addPersistsChaptersAndPaidFlagsAndIsIdempotent() = runBlocking {
        val item = firstBook()
        assertTrue(service.add(item.id).added)
        val saved = db.bookDao.getBook(bookUrl)!!
        assertFalse(saved.isNotShelf)
        assertEquals(7, db.bookChapterDao.getChapterList(bookUrl).size)
        assertTrue(db.bookChapterDao.getChapter(bookUrl, 4)!!.isVip)
        assertFalse(service.add(item.id).added)
        assertEquals(1, adds)
    }
    @Test fun alreadyShelvedIdentityKeepsSourceAndProgress() = runBlocking {
        db.bookDao.insert(Book(bookUrl = "other-source-book", name = "Truyện", author = "Tác giả",
            origin = "other-source", durChapterIndex = 4, durChapterPos = 80, durChapterTime = 500,
            group = 8, customCoverUrl = "custom-cover"))
        val item = firstBook()
        assertEquals(4, item.reader!!.durChapterIndex)
        val result = service.add(item.id)
        assertFalse(result.added)
        assertEquals("other-source-book", result.reader.bookUrl)
        assertEquals(80, result.reader.durChapterPos)
        assertEquals(0, adds)
        assertNull(db.bookDao.getBook(bookUrl))
        assertEquals("custom-cover", db.bookDao.getBook(result.reader.bookUrl)!!.customCoverUrl)
    }
    @Test fun emptyTocFailsWithoutLeavingPartialShelfRow() = runBlocking {
        val item = firstBook(); engine.emptyToc = true
        assertTrue(runCatching { service.add(item.id) }.isFailure)
        assertNull(db.bookDao.getBook(bookUrl))
    }
    @Test fun disabledSourceCannotBeUsedThroughCachedBookId() = runBlocking {
        val item = firstBook()
        db.bookSourceDao.insert(db.bookSourceDao.getBookSource(sourceUrl)!!.copy(enabledExplore = false))
        assertTrue(runCatching { service.info(item.id) }.isFailure)
        assertTrue(runCatching { service.add(item.id) }.isFailure)
        assertEquals(0, adds)
    }
    @Test fun expiredBookRequiresReloadInsteadOfTrustingClientData() = runBlocking {
        val item = firstBook(); now = 31 * 60 * 1000L
        assertTrue(runCatching { service.info(item.id) }.isFailure)
        assertTrue(runCatching { service.add(item.id) }.isFailure)
        assertEquals(0, adds)
    }
    @Test fun searchAndPaginationUseSelectedSourceEngine() = runBlocking {
        val source = service.sources().single()
        service.list(source.id, null, "  Truyện  ", 2)
        assertEquals("Truyện", engine.lastQuery)
        assertEquals(2, engine.lastPage)
        assertFalse(service.list(source.id, null, "Truyện", 3).hasMore)
        assertTrue(runCatching { service.list(source.id, null, "Truyện", 0) }.isFailure)
    }
    @Test fun categoryCannotBeReusedForAnotherSource() = runBlocking {
        val originalId = service.sources().single().id
        val category = service.categories(originalId).first { it.available }
        db.bookSourceDao.insert(db.bookSourceDao.getBookSource(sourceUrl)!!.copy(bookSourceUrl = "https://other.invalid"))
        val other = service.sources().first { it.id != originalId }
        assertTrue(runCatching { service.list(other.id, category.id, null, 1) }.isFailure)
    }
    @Test fun mediaDetailsAndAddPreserveReaderType() = runBlocking {
        val item = firstBook(); engine.mediaType = BookType.audio
        assertEquals(BookType.audio, service.info(item.id).type)
        assertEquals(BookType.audio, service.add(item.id).reader.type)
    }
    @Test fun previewReadsTwoChaptersWithoutSavingBookTocOrProgress() = runBlocking {
        db.bookDao.insert(Book(bookUrl = "existing", name = "Unrelated", durChapterIndex = 3,
            durChapterPos = 12, durChapterTime = 42))
        fun shelfSnapshot() = db.bookDao.all.associate { book ->
            book.bookUrl to Triple(book.durChapterIndex, book.durChapterPos, book.durChapterTime)
        }
        val before = shelfSnapshot()
        val item = firstBook()
        val toc = service.previewChapters(item.id)
        assertEquals(toc, service.previewChapters(item.id))
        assertEquals((1..7).map { "Chương $it" }, toc.map { it.title })
        assertFalse(GSON.toJson(toc).contains(bookUrl))
        val first = service.previewContent(item.id, toc[0].id)
        val second = service.previewContent(item.id, toc[1].id)
        assertEquals("text", first.format)
        assertEquals("Nội dung 1", first.content)
        assertEquals("Nội dung 2", second.content)
        assertEquals("$bookUrl/2", engine.nextChapterUrl)
        assertEquals(0, adds)
        assertTrue(db.bookChapterDao.getChapterList(bookUrl).isEmpty())
        assertEquals(before, shelfSnapshot())
    }
    @Test fun previewRejectsForeignChapterExpiredBookAndMedia() = runBlocking {
        val first = firstBook()
        val second = firstBook()
        val foreign = service.previewChapters(first.id).first().id
        service.previewChapters(second.id)
        assertTrue(runCatching { service.previewContent(second.id, foreign) }.isFailure)
        assertEquals(0, engine.contentCalls)
        now = 31 * 60 * 1000L
        assertTrue(runCatching { service.previewContent(first.id, foreign) }.isFailure)
        engine.mediaType = BookType.audio
        assertTrue(runCatching { service.previewChapters(firstBook().id) }.isFailure)
    }
    @Test fun bridgeReopensSavedIdsAfterRestartWithoutAddingToShelf() = runBlocking {
        val path = bridgeFolder.newFolder()
        fun fresh() = DiscoveryService(db, engine, { now }, BridgeBookStore(path)) { _, _, _ ->
            error("Bridge called the bookshelf writer")
        }
        val existing = Book(bookUrl = "existing", name = "Đang đọc", durChapterIndex = 4,
            durChapterPos = 77, durChapterTime = 1234)
        db.bookDao.insert(existing)
        val first = fresh()
        val source = first.bridgeSources().single()
        val category = first.categories(source.id, bridge = true).first { it.available }
        val item = first.list(source.id, category.id, null, 1, bridge = true).books.single()
        assertNull(item.reader)
        assertFalse(GSON.toJson(item).contains(sourceUrl))
        assertFalse(GSON.toJson(item).contains("private-variable"))
        assertEquals("Truyện", first.info(item.id, bridge = true).name)
        val chapters = first.previewChapters(item.id, bridge = true)
        assertEquals("Nội dung 1", first.previewContent(item.id, chapters[0].id, bridge = true).content)
        assertEquals(true, chapters[3].locked)
        assertFalse(runCatching { first.add(item.id) }.isSuccess)
        now = 31 * 60 * 1000L
        val restarted = fresh()
        // The saved chapter URL alone must be sufficient; do not call detail or TOC first.
        val second = restarted.previewContent(item.id, chapters[1].id, bridge = true)
        assertEquals("Nội dung 2", second.content)
        assertEquals(chapters, restarted.previewChapters(item.id, bridge = true))
        assertEquals(item.id, restarted.list(source.id, category.id, null, 1, bridge = true).books.single().id)
        assertEquals(item.id, restarted.bridgeSearch("Truyện", 1).books.single().id)
        assertEquals(1, path.list().orEmpty().size)
        val shelf = db.bookDao.all.single()
        assertEquals(existing.bookUrl, shelf.bookUrl)
        assertEquals(existing.durChapterIndex, shelf.durChapterIndex)
        assertEquals(existing.durChapterPos, shelf.durChapterPos)
        assertEquals(existing.durChapterTime, shelf.durChapterTime)
        assertTrue(db.bookChapterDao.getChapterList(bookUrl).isEmpty())
        println("BRIDGE_RESTART chapter1=Nội dung 1; chapter2=${second.content}; shelf=${shelf.durChapterIndex}:${shelf.durChapterPos}; savedLocator=1")
    }
    @Test fun bridgeKeepsSourceIdentityAndRejectsForeignChapterOrUnknownBook() = runBlocking {
        val bridge = DiscoveryService(db, engine, { now }, BridgeBookStore(bridgeFolder.newFolder()))
        val base = db.bookSourceDao.getBookSource(sourceUrl)!!
        db.bookSourceDao.insert(base.copy(bookSourceUrl = "https://second.invalid", bookSourceName = "Nguồn 2"),
            base.copy(bookSourceUrl = "https://media.invalid", bookSourceType = BookSourceType.audio))
        assertEquals(3, bridge.bridgeSources().size)
        val books = bridge.bridgeSearch("Truyện", 1).books
        assertEquals(2, books.map { it.id }.distinct().size)
        val second = books.single { it.sourceName == "Nguồn 2" }
        val first = books.first { it.id != second.id }
        val chapter = bridge.previewChapters(first.id, bridge = true).first()
        assertTrue(runCatching { bridge.previewContent(second.id, chapter.id, bridge = true) }.isFailure)
        assertTrue(runCatching { bridge.info("f".repeat(64), bridge = true) }.isFailure)
        assertTrue(runCatching { bridge.info("https://not-a-bridge-id.invalid", bridge = true) }.isFailure)
        db.bookSourceDao.insert(base.copy(enabledExplore = false))
        assertTrue(runCatching { bridge.info(first.id, bridge = true) }.isFailure)
        assertEquals(0, engine.contentCalls)
        assertEquals(0, db.bookDao.all.size)
    }
    @Test fun bridgeResolvesComicVideoAndAudioOffShelf() = runBlocking {
        val base = db.bookSourceDao.getBookSource(sourceUrl)!!
        val cases = listOf(
            Triple(BookSourceType.image, BookType.image, "comic"),
            Triple(BookSourceType.video, BookType.video, "video"),
            Triple(BookSourceType.audio, BookType.audio, "audio")
        )
        db.bookSourceDao.insert(base.copy(bookSourceUrl = "file", bookSourceType = BookSourceType.file))
        for ((sourceType, bookType, format) in cases) {
            db.bookSourceDao.insert(base.copy(bookSourceType = sourceType,
                ruleContent = if (sourceType == BookSourceType.audio) ContentRule() else base.ruleContent))
            engine.listType = bookType
            engine.mediaType = bookType
            val bridge = DiscoveryService(db, engine, { now }, BridgeBookStore(bridgeFolder.newFolder())) { _, _, _ ->
                error("Media Bridge must not write to the bookshelf")
            }
            val source = bridge.bridgeSources().single()
            assertEquals(sourceType, source.type)
            val found = bridge.bridgeSearch("Truyện", 1).books.single()
            assertEquals(bookType, found.type)
            assertEquals(bookType, bridge.info(found.id, bridge = true).type)
            val chapter = bridge.previewChapters(found.id, bridge = true).first()
            val ids = listOf("12345678-0000-0000-0000-000000000001", "12345678-0000-0000-0000-000000000002")
            val media = bridge.previewContent(found.id, chapter.id, bridge = true) { selected, book, entry, content ->
                assertEquals(sourceUrl, selected.bookSourceUrl)
                assertEquals(bookType, book.type)
                assertEquals(0, entry.index)
                if (sourceType == BookSourceType.audio) assertEquals(entry.getAbsoluteURL(), content)
                else assertTrue(content.startsWith("<p>Nội dung 1</p>"))
                WebMediaController.bridgeChapterPayload(entry.title, format, ids, hls = format == "video")
            }
            assertEquals(format, media.format)
            assertEquals(ids, media.resources)
            if (format == "comic") {
                assertEquals(ids.map { "/webMediaImage?id=$it" }, media.images)
                assertNull(media.streams)
            } else {
                assertEquals(ids.map { "/webMediaResource?id=$it" }, media.streams)
                assertNull(media.images)
            }
            assertEquals(format == "video", media.hls)
            assertEquals("", media.content)
            assertTrue(db.bookDao.all.isEmpty())
            assertTrue(db.bookChapterDao.getChapterList(bookUrl).isEmpty())
            println("BRIDGE_MEDIA format=$format; shelf=0; chapterRows=0")
        }
    }

    @Test fun bridgeUsesExplicitAudioChoiceForOneSourceOpening() = runBlocking {
        val source = db.bookSourceDao.getBookSource(sourceUrl)!!
        engine.followSourceType = true
        val path = bridgeFolder.newFolder()
        fun open() = DiscoveryService(db, engine, { now }, BridgeBookStore(path))
        val bridge = open()
        val normal = bridge.bridgeSources().single().id
        val text = bridge.list(normal, null, "Truyện", 1, bridge = true).books.single()
        val audioMode = java.security.MessageDigest.getInstance("SHA-256")
            .digest("bridge-mode:$normal:1".toByteArray()).joinToString("") { "%02x".format(it) }.take(24)
        val attempt = runCatching { bridge.list(audioMode, null, "Truyện", 1, bridge = true).books.single() }
        val chosen = attempt.getOrNull()
        println("BRIDGE_AUDIO_MODE baselineOrSelected=${chosen?.type}; default=${text.type}; failure=${attempt.exceptionOrNull()?.message}")
        assertNotNull(chosen)
        val item = chosen!!
        assertNotEquals(text.id, item.id)
        val reopened = open()
        assertEquals(BookType.text, reopened.info(text.id, bridge = true).type)
        assertEquals(BookType.audio, reopened.info(item.id, bridge = true).type)
        val chapter = reopened.previewChapters(item.id, bridge = true).first()
        val payload = reopened.previewContent(item.id, chapter.id, bridge = true) { effective, book, entry, _ ->
            assertEquals(BookSourceType.audio, effective.bookSourceType)
            assertEquals(BookType.audio, book.type)
            WebMediaController.bridgeChapterPayload(entry.title, "audio",
                listOf("12345678-0000-0000-0000-000000000001"), hls = false)
        }
        val cat = bridge.categories(audioMode, bridge = true).first { it.available }.id!!
        assertEquals(item.id, bridge.list(audioMode, cat, null, 1, bridge = true).books.single().id)
        assertTrue(runCatching { bridge.list(normal, cat, null, 1, bridge = true) }.isFailure)
        assertTrue(runCatching { bridge.list("000000000000000000000000", null, "Truyện", 1, bridge = true) }.isFailure)
        assertEquals("audio", payload.format)
        assertEquals(1, payload.streams?.size)
        assertEquals(source.bookSourceType, db.bookSourceDao.getBookSource(sourceUrl)!!.bookSourceType)
        assertTrue(db.bookDao.all.isEmpty())
        println("BRIDGE_AUDIO_MODE detail=audio; streams=${payload.streams?.size}; default=text; source=unchanged; shelf=0")
    }

    @Test fun bridgeVideoPlaysStandaloneLineButKeepsSeasonHeadings() = runBlocking {
        val base = db.bookSourceDao.getBookSource(sourceUrl)!!
        db.bookSourceDao.insert(base.copy(bookSourceType = BookSourceType.video, ruleContent = ContentRule()))
        engine.videoLineToc = true
        engine.listType = BookType.video
        engine.mediaType = BookType.video
        val bridge = DiscoveryService(db, engine, { now }, BridgeBookStore(bridgeFolder.newFolder()))
        val item = bridge.bridgeSearch("Truyện", 1).books.single()
        val toc = bridge.previewChapters(item.id, bridge = true)
        val id = "12345678-0000-0000-0000-000000000001"
        suspend fun probe(index: Int) = runCatching {
            bridge.previewContent(item.id, toc[index].id, bridge = true) { _, _, chapter, url ->
                assertEquals(chapter.url, url)
                WebMediaController.bridgeChapterPayload(chapter.title, "video", listOf(id), url.endsWith(".m3u8"))
            }
        }
        val line = probe(0)
        val heading = probe(1)
        val season = probe(2)
        val episode = probe(3)
        println("BRIDGE_VIDEO lineIsSection=${toc[0].volume}; lineStream=${line.getOrNull()?.streams?.size ?: 0}; lineError=${line.exceptionOrNull()?.message}; headingRejected=${heading.isFailure}; seasonRejected=${season.isFailure}; episodeStreams=${episode.getOrNull()?.streams?.size ?: 0}; shelf=${db.bookDao.all.size}")
        assertEquals(listOf(false, true, true, false), toc.map { it.volume })
        assertEquals(listOf("/webMediaResource?id=$id"), line.getOrThrow().streams)
        assertEquals(true, line.getOrThrow().hls)
        assertEquals(listOf("/webMediaResource?id=$id"), episode.getOrThrow().streams)
        assertTrue(heading.isFailure)
        assertTrue(season.isFailure)
        assertTrue(db.bookDao.all.isEmpty())
        assertTrue(db.bookChapterDao.getChapterList(bookUrl).isEmpty())
    }

    @Test fun bridgeFollowsEditedSourceTypeForAnAlreadyOpenedBook() = runBlocking {
        val base = db.bookSourceDao.getBookSource(sourceUrl)!!
        val bridge = DiscoveryService(db, engine, { now }, BridgeBookStore(bridgeFolder.newFolder()))
        val book = bridge.bridgeSearch("Truyện", 1).books.single()
        val chapter = bridge.previewChapters(book.id, bridge = true).first()
        val text = bridge.previewContent(book.id, chapter.id, bridge = true)
        assertEquals("text", text.format)
        assertEquals("Nội dung 1", text.content)
        assertNull(text.images)
        assertNull(text.streams)

        db.bookSourceDao.insert(base.copy(bookSourceType = BookSourceType.image))
        engine.mediaType = BookType.image
        assertEquals(BookType.image, bridge.info(book.id, bridge = true).type)
        assertEquals(chapter, bridge.previewChapters(book.id, bridge = true).first())
        val comic = bridge.previewContent(book.id, chapter.id, bridge = true) { _, updated, _, _ ->
            assertEquals(BookType.image, updated.type)
            DiscoveryService.ChapterText(chapter.title, "", "comic", listOf("fixture-image"))
        }
        assertEquals(listOf("fixture-image"), comic.resources)

        db.bookSourceDao.insert(base)
        engine.mediaType = BookType.text
        assertEquals(BookType.text, bridge.info(book.id, bridge = true).type)
        assertEquals("text", bridge.previewContent(book.id, chapter.id, bridge = true).format)
        assertTrue(db.bookDao.all.isEmpty())
        assertTrue(db.bookChapterDao.getChapterList(bookUrl).isEmpty())
        println("BRIDGE_RECLASSIFY text -> comic -> text, old book/chapter IDs unchanged")
    }

    @Test fun nativeAndWebAddPreserveTemporaryReadingPosition() {
        db.bookDao.insert(Book(bookUrl = bookUrl, name = "Truyện", author = "Tác giả",
            type = BookType.text or BookType.notShelf, durChapterIndex = 3, durChapterPos = 40, durChapterTime = 123))
        val result = BookshelfAdder.persist(db, Book(bookUrl = bookUrl, name = "Truyện", author = "Tác giả"), null)
        assertTrue(result.added)
        assertFalse(result.book.isNotShelf)
        assertEquals(3, result.book.durChapterIndex)
        assertEquals(123L, result.book.durChapterTime)
    }
}
