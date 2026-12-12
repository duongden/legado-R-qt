package io.legado.app.web

import android.graphics.Bitmap
import fi.iki.elonen.NanoHTTPD
import io.legado.app.api.ReturnData
import io.legado.app.api.controller.WebMediaController
import io.legado.app.api.controller.WebLibraryController
import io.legado.app.api.controller.BookController
import io.legado.app.api.controller.ExploreController
import io.legado.app.api.controller.SourceHealthController
import io.legado.app.api.controller.ReadProgressController
import io.legado.app.api.controller.BookSourceController
import io.legado.app.api.controller.BookSourceWebController
import io.legado.app.api.controller.ReplaceRuleController
import io.legado.app.api.controller.RssSourceController
import io.legado.app.help.coroutine.Coroutine
import io.legado.app.service.WebService
import io.legado.app.utils.GSON
import io.legado.app.utils.LogUtils
import io.legado.app.utils.stackTraceStr
import io.legado.app.web.utils.AssetsWeb
import kotlinx.coroutines.runBlocking
import okio.Pipe
import okio.buffer
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class HttpServer(port: Int) : NanoHTTPD(port) {
    private val assetsWeb = AssetsWeb("web")

    override fun serve(session: IHTTPSession): Response {
        WebService.serve()
        var returnData: ReturnData? = null
        val ct = ContentType(session.headers["content-type"]).tryUTF8()
        session.headers["content-type"] = ct.contentTypeHeader
        var uri = session.uri

        val startAt = System.currentTimeMillis()
        LogUtils.d(TAG) {
            "${session.method.name} - $uri - ${session.queryParameterString} - Start($startAt)"
        }

        try {
            when (session.method) {
                Method.OPTIONS -> {
                    val response = newFixedLengthResponse("")
                    response.addHeader("Access-Control-Allow-Methods", "POST")
                    response.addHeader("Access-Control-Allow-Headers", "content-type, range")
                    response.addHeader("Access-Control-Allow-Origin", session.headers["origin"])
                    //response.addHeader("Access-Control-Max-Age", "3600");
                    return response
                }

                Method.POST -> {
                    val files = HashMap<String, String>()
                    session.parseBody(files)
                    val postData = files["postData"]

                    returnData = runBlocking {
                        when (uri) {
                            "/saveBookSource" -> BookSourceController.saveSource(postData)
                            "/saveBookSources" -> BookSourceController.saveSources(postData)
                            "/importBookSource" -> BookSourceWebController.importBookSource(postData)
                            "/importBookSources" -> BookSourceWebController.importBookSources(postData)
                            "/loginBookSource" -> BookSourceWebController.saveLoginData(postData)
                            "/saveBookSourceLogin" -> BookSourceWebController.saveLoginData(postData)
                            "/deleteBookSources" -> BookSourceController.deleteSources(postData)
                            "/saveBook" -> BookController.saveBook(postData)
                            "/deleteBook" -> BookController.deleteBook(postData)
                            "/saveBookProgress" -> BookController.saveBookProgress(postData)
                            "/saveReadProgress" -> ReadProgressController.save(postData)
                            "/checkSourceHealth" -> SourceHealthController.check(postData)
                            "/addExploreBook" -> ExploreController.add(postData)
                            "/addLocalBook" -> BookController.addLocalBook(session.parameters, files)
                            "/saveWebDownloadSettings" -> WebLibraryController.saveSettings(postData)
                            "/startWebBookTransfer" -> WebLibraryController.start(postData)
                            "/preloadWebChapters" -> WebLibraryController.preload(postData)
                            "/cancelWebBookTransfer" -> WebLibraryController.cancel(postData)
                            "/saveReadConfig" -> BookController.saveWebReadConfig(postData)
                            "/saveRssSource" -> RssSourceController.saveSource(postData)
                            "/saveRssSources" -> RssSourceController.saveSources(postData)
                            "/deleteRssSources" -> RssSourceController.deleteSources(postData)
                            "/saveReplaceRule" -> ReplaceRuleController.saveRule(postData)
                            "/deleteReplaceRule" -> ReplaceRuleController.delete(postData)
                            "/testReplaceRule" -> ReplaceRuleController.testRule(postData)
                            else -> null
                        }
                    }
                }

                Method.GET -> {
                    val parameters = session.parameters

                    if (uri == "/webMediaResource") return WebMediaController.stream(parameters, session.headers)
                    if (uri == "/downloadWebBookFile") return WebLibraryController.download(parameters)
                    returnData = when (uri) {
                        "/getWebMediaChapter" -> WebMediaController.chapter(parameters)
                        "/webMediaImage" -> WebMediaController.image(parameters)
                        "/getWebBookCache" -> WebLibraryController.summary(parameters)
                        "/getWebDownloadSettings" -> WebLibraryController.settings()
                        "/getWebBookTransfer" -> WebLibraryController.status(parameters)
                        "/getWebBookTransfers" -> WebLibraryController.list(parameters)
                        "/getSourceHealthSources" -> SourceHealthController.sources()
                        "/getExploreSources" -> runBlocking { ExploreController.sources(parameters) }
                        "/getExploreCategories" -> runBlocking { ExploreController.categories(parameters) }
                        "/getExploreBooks" -> runBlocking { ExploreController.books(parameters) }
                        "/getExploreBookInfo" -> runBlocking { ExploreController.info(parameters) }
                        "/getExploreChapterList" -> runBlocking { ExploreController.chapters(parameters) }
                        "/getExploreBookContent" -> runBlocking { ExploreController.content(parameters) }
                        "/getExploreCover" -> runBlocking { ExploreController.cover(parameters) }
                        "/getExploreBridgeSources" -> runBlocking { ExploreController.sources(parameters, bridge = true) }
                        "/getExploreBridgeCategories" -> runBlocking { ExploreController.categories(parameters, bridge = true) }
                        "/getExploreBridgeBooks" -> runBlocking { ExploreController.books(parameters, bridge = true) }
                        "/getExploreBridgeInfo" -> runBlocking { ExploreController.info(parameters, bridge = true) }
                        "/getExploreBridgeToc" -> runBlocking { ExploreController.chapters(parameters, bridge = true) }
                        "/getExploreBridgeContent" -> runBlocking { ExploreController.content(parameters, bridge = true) }
                        "/getExploreBridgeCover" -> runBlocking { ExploreController.cover(parameters, bridge = true) }
                        "/getExploreBridgeSearch" -> runBlocking { ExploreController.bridgeSearch(parameters) }
                        "/getBookSource" -> BookSourceController.getSource(parameters)
                        "/getBookSources" -> BookSourceController.sources
                        "/getBookSourceLoginInfo" -> BookSourceWebController.getLoginData(parameters)
                        "/getBookSourceLogin" -> BookSourceWebController.getLoginData(parameters)
                        "/getBookSourceDiscoverSources" -> BookSourceWebController.getDiscoverSources()
                        "/getBookSourceDiscover" -> BookSourceWebController.getDiscoverSources()
                        "/getBookSourceExploreKinds" -> BookSourceWebController.getDiscoverKinds(parameters)
                        "/getBookSourceExploreBooks" -> BookSourceWebController.getDiscoverBooks(parameters)
                        "/getBookSourceDiscoverBooks" -> BookSourceWebController.getDiscoverBooks(parameters)
                        "/getBookshelf" -> BookController.getBookshelf(parameters)
                        "/getReadProgress" -> ReadProgressController.get(parameters)
                        "/getChapterList" -> BookController.getChapterList(parameters)
                        "/refreshToc" -> BookController.refreshToc(parameters)
                        "/getBookContent" -> BookController.getBookContent(parameters)
                        "/getBookCover" -> BookController.getRelayBookCover(parameters)
                        "/cover" -> BookController.getCover(parameters)
                        "/image" -> BookController.getImg(parameters)
                        "/getReadConfig" -> BookController.getWebReadConfig()
                        "/getRssSource" -> RssSourceController.getSource(parameters)
                        "/getRssSources" -> RssSourceController.sources
                        "/getReplaceRules" -> ReplaceRuleController.allRules
                        else -> null
                    }
                }

                else -> Unit
            }

            if (returnData == null) {
                if (uri.endsWith("/"))
                    uri += "index.html"
                return assetsWeb.getResponse(uri)
            }

            val response = if (returnData.data is Bitmap) {
                val outputStream = ByteArrayOutputStream()
                (returnData.data as Bitmap).compress(Bitmap.CompressFormat.PNG, 100, outputStream)
                val byteArray = outputStream.toByteArray()
                outputStream.close()
                val inputStream = ByteArrayInputStream(byteArray)
                newFixedLengthResponse(
                    Response.Status.OK,
                    "image/png",
                    inputStream,
                    byteArray.size.toLong()
                )
            } else {
                val data = returnData.data
                if (data is List<*> && data.size > 3000) {
                    val pipe = Pipe(16 * 1024)
                    Coroutine.async {
                        pipe.sink.buffer().outputStream().bufferedWriter(Charsets.UTF_8).use {
                            GSON.toJson(returnData, it)
                        }
                    }
                    newChunkedResponse(
                        Response.Status.OK,
                        "application/json",
                        pipe.source.buffer().inputStream()
                    )
                } else {
                    newFixedLengthResponse(GSON.toJson(returnData))
                }
            }
            response.addHeader("Access-Control-Allow-Methods", "GET, POST")
            if (uri == "/getReadProgress" || uri == "/saveReadProgress" || uri == "/getBookshelf" ||
                uri == "/getWebBookCache" || uri.contains("WebBookTransfer") || uri.contains("WebDownloadSettings") || uri == "/preloadWebChapters" || uri.startsWith("/getExplore") || uri.endsWith("SourceHealth") || uri == "/getSourceHealthSources" || uri == "/addExploreBook") {
                response.addHeader("Cache-Control", "no-store")
            }
            response.addHeader("Access-Control-Allow-Origin", session.headers["origin"])
            LogUtils.d(TAG) {
                "${session.method.name} - $uri - ${session.queryParameterString} - End($startAt)"
            }
            return response
        } catch (e: Exception) {
            LogUtils.d(TAG) {
                "${session.method.name} - $uri - ${session.queryParameterString} - Error End($startAt)\n$e\n${e.stackTraceStr}"
            }
            return newFixedLengthResponse(e.message)
        }

    }

    companion object {
        private const val TAG = "HttpServer"
    }

}
