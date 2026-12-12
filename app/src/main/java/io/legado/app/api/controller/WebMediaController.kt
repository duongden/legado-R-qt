package io.legado.app.api.controller

import fi.iki.elonen.NanoHTTPD
import io.legado.app.api.ReturnData
import io.legado.app.constant.BookType
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.BookSource
import io.legado.app.help.book.BookHelp
import io.legado.app.help.book.isNotShelf
import io.legado.app.help.http.mediaHttpClient
import io.legado.app.model.ImageProvider
import io.legado.app.model.WebLibraryTransfer
import io.legado.app.model.analyzeRule.AnalyzeUrl
import io.legado.app.model.analyzeRule.AnalyzeUrl.Companion.getMediaRequest
import io.legado.app.model.webBook.DiscoveryService
import io.legado.app.model.webBook.WebBook
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.io.FilterInputStream
import java.util.UUID

/** Opaque resources resolved by the installed source, never a browser-supplied upstream URL. */
object WebMediaController {
    data class Chapter(val type: Int, val title: String, val resources: List<String>, val hls: Boolean)
    private data class Resource(val bookUrl: String, val url: String, val headers: Map<String, String>, val image: Boolean,
        val discoveryBook: Book? = null, var touched: Long = android.os.SystemClock.elapsedRealtime())
    private val resources = LinkedHashMap<String, Resource>(16, .75f, true)
    private const val TTL = 60 * 60 * 1000L
    private fun book(url: String): Book = requireNotNull(appDb.bookDao.getBook(url)).also {
        check(!it.isNotShelf)
        check(appDb.bookSourceDao.getBookSource(it.origin)?.enabled == true)
    }
    @Synchronized private fun register(resource: Resource): String {
        val now = android.os.SystemClock.elapsedRealtime()
        resources.entries.removeAll { now - it.value.touched > TTL }
        resources.entries.firstOrNull { it.value.bookUrl == resource.bookUrl && it.value.url == resource.url && it.value.headers == resource.headers &&
            it.value.image == resource.image && it.value.discoveryBook?.origin == resource.discoveryBook?.origin }?.let {
            it.value.touched = now
            return it.key
        }
        val id = UUID.randomUUID().toString()
        resources[id] = resource
        while (resources.size > 4096) resources.remove(resources.keys.first())
        return id
    }
    @Synchronized private fun resource(id: String): Resource {
        val resource = requireNotNull(resources[id]) { "Resource expired" }
        check(android.os.SystemClock.elapsedRealtime() - resource.touched <= TTL)
        resource.touched = android.os.SystemClock.elapsedRealtime()
        resourceBook(resource)
        return resource
    }
    private fun resourceBook(resource: Resource): Book {
        val item = resource.discoveryBook ?: return book(resource.bookUrl)
        val source = appDb.bookSourceDao.getBookSource(item.origin)
        check(source != null && source.enabled && source.enabledExplore && !source.exploreUrl.isNullOrBlank())
        return item
    }

    internal suspend fun bridgeChapter(source: BookSource, book: Book, chapter: BookChapter,
                                       content: String): DiscoveryService.ChapterText {
        check(content.isNotBlank()) { "Nguồn không trả về nội dung đa phương tiện." }
        val type = book.type and BookType.allBookType
        val format = when (type) {
            BookType.image -> "comic"
            BookType.audio -> "audio"
            BookType.video -> "video"
            else -> error("Bridge không hỗ trợ loại nội dung này.")
        }
        val item = book.copy()
        val media = if (type == BookType.image) {
            BookHelp.flowImages(chapter, content).take(2000).toList().map {
                Resource(book.bookUrl, it.toHttpUrl().toString(), emptyMap(), true, item)
            }
        } else {
            val request = AnalyzeUrl(content.trim(), baseUrl = chapter.getAbsoluteURL(), source = source,
                ruleData = book, chapter = chapter).getMediaRequest()
            listOf(Resource(book.bookUrl, request.url.toHttpUrl().toString(), request.headers, false, item))
        }
        check(media.isNotEmpty()) { "Không tìm thấy ảnh hoặc luồng phát." }
        return bridgeChapterPayload(chapter.title, format, media.map(::register),
            type != BookType.image && media.first().url.toHttpUrl().encodedPath.endsWith(".m3u8", true))
    }

    /** Paths are relative to the same Legado Web Service; never return upstream URLs or headers. */
    internal fun bridgeChapterPayload(title: String, format: String, ids: List<String>,
                                      hls: Boolean): DiscoveryService.ChapterText =
        when (format) {
            "comic" -> DiscoveryService.ChapterText(title, "", format, resources = ids, hls = hls,
                images = ids.map { "/webMediaImage?id=$it" })
            "video", "audio" -> DiscoveryService.ChapterText(title, "", format, resources = ids, hls = hls,
                streams = ids.map { "/webMediaResource?id=$it" })
            else -> error("Bridge không hỗ trợ loại nội dung này.")
        }

    fun chapter(parameters: Map<String, List<String>>): ReturnData = try {
        val book = book(requireNotNull(parameters["url"]?.firstOrNull()))
        val type = book.type and BookType.allBookType
        require(type in listOf(BookType.image, BookType.audio, BookType.video))
        val index = requireNotNull(parameters["index"]?.firstOrNull()?.toIntOrNull())
        val chapter = requireNotNull(appDb.bookChapterDao.getChapter(book.bookUrl, index))
        require(!chapter.isVolume)
        val source = requireNotNull(appDb.bookSourceDao.getBookSource(book.origin))
        val content = runBlocking { withTimeout(60000) { if (type == BookType.image) WebLibraryTransfer.fetchContent(book, chapter) else WebBook.getContentAwait(source, book, chapter) } }.trim()
        check(content.isNotEmpty())
        val urls = if (type == BookType.image) runBlocking { BookHelp.flowImages(chapter, content).toList() }.take(2000)
            else listOf(content)
        check(urls.isNotEmpty())
        val ids = urls.map { url ->
            if (type == BookType.image) register(Resource(book.bookUrl, url, emptyMap(), true))
            else {
                val request = AnalyzeUrl(url, baseUrl = chapter.url, source = source, ruleData = book, chapter = chapter).getMediaRequest()
                require(request.url.toHttpUrl().scheme in listOf("http", "https"))
                register(Resource(book.bookUrl, request.url, request.headers, false))
            }
        }
        ReturnData().setData(Chapter(type, chapter.title, ids, type != BookType.image && resource(ids.first()).url.substringBefore('?').endsWith(".m3u8", true)))
    } catch (_: Exception) { ReturnData().setErrorMsg("Không tải được nội dung đa phương tiện. Kiểm tra nguồn trên điện thoại.") }

    fun image(parameters: Map<String, List<String>>): ReturnData = try {
        val resource = resource(requireNotNull(parameters["id"]?.firstOrNull()))
        require(resource.image)
        val book = resourceBook(resource)
        val source = appDb.bookSourceDao.getBookSource(book.origin)
        val bitmap = runBlocking {
            ImageProvider.cacheImage(book, resource.url, source)
            ImageProvider.getImage(book, resource.url, 1600)
        }
        ReturnData().setData(bitmap)
    } catch (_: Exception) { ReturnData().setErrorMsg("Không tải được ảnh") }

    private val bridgeMediaClient by lazy {
        mediaHttpClient.newBuilder().followRedirects(false).followSslRedirects(false).build()
    }

    private fun sameOrigin(first: okhttp3.HttpUrl, second: okhttp3.HttpUrl) =
        first.scheme == second.scheme && first.host == second.host && first.port == second.port

    private fun openStream(resource: Resource, range: String?): okhttp3.Response {
        var url = resource.url.toHttpUrl()
        var upstreamHeaders = resource.headers
        val client = if (resource.discoveryBook == null) mediaHttpClient else bridgeMediaClient
        repeat(6) {
            val request = Request.Builder().url(url)
            upstreamHeaders.forEach { (key, value) -> if (!key.equals("range", true)) request.header(key, value) }
            range?.let { request.header("Range", it) }
            val response = client.newCall(request.build()).execute()
            if (resource.discoveryBook == null || response.code !in setOf(301, 302, 303, 307, 308)) return response
            val redirected = response.use { it.header("Location")?.let(url::resolve) }
                ?: error("Media redirect unavailable")
            if (!sameOrigin(url, redirected)) upstreamHeaders = emptyMap()
            url = redirected
        }
        error("Too many media redirects")
    }

    fun stream(parameters: Map<String, List<String>>, headers: Map<String, String>): NanoHTTPD.Response = try {
        val resource = resource(requireNotNull(parameters["id"]?.firstOrNull()))
        require(!resource.image)
        val upstream = openStream(resource, headers["range"])
        val body = requireNotNull(upstream.body)
        val originalMime = upstream.header("Content-Type").orEmpty().ifBlank { "application/octet-stream" }
        val mime = if (resource.discoveryBook == null ||
            originalMime.startsWith("audio/", true) || originalMime.startsWith("video/", true) ||
            originalMime.contains("mpegurl", true)) originalMime else "application/octet-stream"
        if (upstream.isSuccessful && (mime.contains("mpegurl", true) || upstream.request.url.encodedPath.endsWith(".m3u8", true))) {
            upstream.use {
                require(body.contentLength() <= 2 * 1024 * 1024)
                val text = body.charStream().use { reader ->
                    val buffer = CharArray(2 * 1024 * 1024 + 1)
                    var size = 0
                    while (size < buffer.size) { val count = reader.read(buffer, size, buffer.size - size); if (count < 0) break; size += count }
                    String(buffer, 0, size)
                }
                require(text.length <= 2 * 1024 * 1024 && text.trimStart().startsWith("#EXTM3U"))
                fun link(raw: String): String {
                    if (raw.startsWith("data:")) return raw
                    val url = requireNotNull(upstream.request.url.resolve(raw)).toString()
                    val child = url.toHttpUrl()
                    val parent = upstream.request.url
                    val forwarded = if (resource.discoveryBook == null ||
                        (sameOrigin(child, parent) && sameOrigin(resource.url.toHttpUrl(), parent))) resource.headers
                    else emptyMap()
                    val id = register(resource.copy(url = child.toString(), headers = forwarded))
                    return "webMediaResource?id=$id"
                }
                val playlist = text.lineSequence().joinToString("\n") { line ->
                    if (line.isBlank()) line else if (line.startsWith('#')) Regex("URI=\"([^\"]+)\"").replace(line) { match -> "URI=\"${link(match.groupValues[1])}\"" }
                    else link(line.trim())
                }
                NanoHTTPD.newFixedLengthResponse(NanoHTTPD.Response.Status.OK, "application/vnd.apple.mpegurl", playlist)
            }
        } else {
            val status = NanoHTTPD.Response.Status.lookup(upstream.code) ?: NanoHTTPD.Response.Status.INTERNAL_ERROR
            val input = object : FilterInputStream(body.byteStream()) { override fun close() { upstream.close() } }
            val length = body.contentLength()
            val response = if (length >= 0) NanoHTTPD.newFixedLengthResponse(status, mime, input, length)
                else NanoHTTPD.newChunkedResponse(status, mime, input)
            listOf("Content-Range", "Accept-Ranges").forEach { key -> upstream.header(key)?.let { response.addHeader(key, it) } }
            response
        }.apply {
            addHeader("Cache-Control", "no-store")
            addHeader("Access-Control-Allow-Origin", headers["origin"] ?: "*")
            addHeader("Access-Control-Expose-Headers", "Content-Range, Accept-Ranges")
            addHeader("X-Content-Type-Options", "nosniff")
        }
    } catch (_: Exception) { NanoHTTPD.newFixedLengthResponse(NanoHTTPD.Response.Status.INTERNAL_ERROR, "text/plain", "Media unavailable or expired") }
}
