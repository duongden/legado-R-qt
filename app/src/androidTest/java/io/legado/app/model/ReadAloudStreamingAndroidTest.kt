package io.legado.app.model

import android.content.Intent
import android.os.SystemClock
import androidx.core.content.FileProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import fi.iki.elonen.NanoHTTPD
import io.legado.app.R
import io.legado.app.constant.AppConst
import io.legado.app.constant.EventBus
import io.legado.app.constant.PreferKey
import io.legado.app.data.appDb
import io.legado.app.data.entities.HttpTTS
import io.legado.app.help.config.AppConfig
import io.legado.app.help.readaloud.ReadAloudPlaybackState
import io.legado.app.help.readaloud.ReadAloudProgressState
import io.legado.app.model.localBook.LocalBook
import io.legado.app.ui.book.read.ReadBookActivity
import io.legado.app.utils.getPrefBoolean
import io.legado.app.utils.observeEvent
import io.legado.app.utils.putPrefBoolean
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@RunWith(AndroidJUnit4::class)
class ReadAloudStreamingAndroidTest {
    @Test fun streamingRetriesAndReadsTheNextChapterAfterATitleOnlyChapter() {
        readTitleOnlyChapter(streaming = true)
    }

    @Test fun systemSpeechReadsTheTitleAndAdvancesToTheNextChapter() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("checkSystemTts") == "true")
        readTitleOnlyChapter(streaming = false)
    }

    private fun readTitleOnlyChapter(streaming: Boolean) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val file = File(context.cacheDir, "title-only-${SystemClock.uptimeMillis()}.epub")
        ZipInputStream(instrumentation.context.assets.open("rqt-epub-ui-local.epub")).use { input ->
            ZipOutputStream(file.outputStream()).use { output ->
                while (true) {
                    val entry = input.nextEntry ?: break
                    val bytes = input.readBytes()
                    output.putNextEntry(ZipEntry(entry.name))
                    if (entry.name == "OPS/Text/a.xhtml") {
                        output.write("""<html xmlns="http://www.w3.org/1999/xhtml"><head><title>Chương Một</title></head>
                            <body><h2 id="start">Chương Một</h2><p>◇ ◇ ◇</p></body></html>""".toByteArray())
                    } else if (streaming && entry.name == "OPS/Text/b.xhtml") {
                        val paragraphs = (1..60).joinToString("") { i ->
                            "<p>Đoạn $i. ${"Đây là nội dung dùng để kiểm tra tô sáng khi sang trang. ".repeat(4)}</p>"
                        }
                        output.write("""<html xmlns="http://www.w3.org/1999/xhtml"><head><title>Chương Hai</title></head>
                            <body><h2 id="start">Chương Hai</h2>$paragraphs</body></html>""".toByteArray())
                    } else output.write(bytes)
                    output.closeEntry()
                }
            }
        }
        val titleAttempts = AtomicInteger()
        val spokenSymbol = AtomicBoolean()
        val requests = ConcurrentLinkedQueue<String>()
        val phases = ConcurrentLinkedQueue<String>()
        val audio = context.resources.openRawResource(R.raw.silent_sound).use { it.readBytes() }
        val server = object : NanoHTTPD("127.0.0.1", 0) {
            override fun serve(session: IHTTPSession): Response {
                val text = session.parameters["text"]?.firstOrNull().orEmpty()
                if (requests.size < 10) requests.add(text.take(90))
                if ('◇' in text) spokenSymbol.set(true)
                if (text.contains("Chương Một") && titleAttempts.incrementAndGet() == 1) {
                    return newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "text/plain", "fixture retry")
                }
                return newChunkedResponse(Response.Status.OK, "audio/mpeg", audio.inputStream())
            }
        }
        val previousEngine = AppConfig.epubReadEngine
        val previousStreaming = context.getPrefBoolean(PreferKey.streamReadAloudAudio)
        val previousByPage = context.getPrefBoolean(PreferKey.readAloudByPage)
        val book = LocalBook.importFile(FileProvider.getUriForFile(context, AppConst.authority, file))
        val tts = HttpTTS(name = "Fixture HTTP stream")
        try {
            if (streaming) {
                server.start()
                tts.url = "http://127.0.0.1:${server.listeningPort}/speech?text={{speakText}}"
                tts.contentType = "audio/mpeg"
                appDb.httpTTSDao.insert(tts)
            }
            book.setTtsEngine(if (streaming) tts.id.toString() else "")
            AppConfig.epubReadEngine = "text"
            val chapters = LocalBook.getChapterList(book)
            val titleIndex = chapters.single { it.url.substringBefore('#').endsWith("/a.xhtml") }.index
            val nextIndex = chapters.single { it.url.substringBefore('#').endsWith("/b.xhtml") }.index
            book.name = file.nameWithoutExtension
            book.durChapterIndex = titleIndex
            appDb.bookDao.update(book)
            context.putPrefBoolean(PreferKey.streamReadAloudAudio, streaming)
            context.putPrefBoolean(PreferKey.readAloudByPage, false)
            val readTitle = CountDownLatch(1)
            val readNext = CountDownLatch(1)
            val highlightNextPage = CountDownLatch(1)
            val highlightedFirstPage = AtomicBoolean()
            val incorrectPage = AtomicBoolean()
            ActivityScenario.launch<ReadBookActivity>(Intent(context, ReadBookActivity::class.java)
                .putExtra("bookUrl", book.bookUrl)).use { scenario ->
                scenario.onActivity { activity ->
                    activity.observeEvent<ReadAloudPlaybackState>(EventBus.READ_ALOUD_PLAYBACK_STATE) {
                        if (phases.size < 12) phases.add("${it.chapterIndex}:${it.phase}:${it.playing}:${it.cueText.take(90)}")
                        if (it.bookUrl == book.bookUrl && it.playing == true) {
                            if (it.chapterIndex == titleIndex && it.cueText.contains("Chương Một")) readTitle.countDown()
                            if (it.chapterIndex == nextIndex && it.cueText.isNotBlank()) readNext.countDown()
                        }
                    }
                    if (streaming) {
                        activity.observeEvent<ReadAloudProgressState>(EventBus.READ_ALOUD_PROGRESS) { progress ->
                            if (progress.bookUrl != book.bookUrl || progress.chapterIndex != nextIndex) return@observeEvent
                            val chapter = ReadBook.curTextChapter ?: return@observeEvent
                            if (chapter.chapter.index != nextIndex) return@observeEvent
                            val page = ReadBook.durPageIndex
                            if (chapter.getPage(page)?.hasReadAloudSpan != true) return@observeEvent
                            if (page != chapter.getPageIndexByCharIndex(progress.chapterPosition)) {
                                incorrectPage.set(true)
                            }
                            if (page == 0) highlightedFirstPage.set(true)
                            if (page > 0 && highlightedFirstPage.get() &&
                                chapter.getPage(0)?.hasReadAloudSpan == false
                            ) highlightNextPage.countDown()
                        }
                    }
                }
                var started = false
                var requestedChapter = false
                var initialChapter = -1
                var initialParagraphs = ""
                val until = SystemClock.uptimeMillis() + 15_000
                while (!started && SystemClock.uptimeMillis() < until) {
                    scenario.onActivity {
                        if (ReadBook.book?.bookUrl == book.bookUrl && ReadBook.curTextChapter?.isCompleted == true) {
                            initialChapter = ReadBook.durChapterIndex
                            initialParagraphs = ReadBook.curTextChapter?.getParagraphs(false)?.joinToString { p -> p.text }.orEmpty().take(180)
                            if (initialChapter == titleIndex && ReadBook.curTextChapter?.chapter?.index == titleIndex) {
                                ReadAloud.refreshReadAloudClass()
                                ReadBook.readAloud()
                                started = true
                            } else if (!requestedChapter) {
                                requestedChapter = true
                                ReadBook.openChapter(titleIndex, 0)
                            }
                        }
                    }
                    if (!started) Thread.sleep(100)
                }
                assertTrue("Expected chapter $titleIndex, opened $initialChapter. Body $initialParagraphs", started && initialChapter == titleIndex)
                val titlePlayed = readTitle.await(15, TimeUnit.SECONDS)
                assertTrue("Playback did not play the title. Body $initialParagraphs. Requests $requests. Events $phases", titlePlayed)
                assertTrue("Playback did not reach the next chapter", readNext.await(15, TimeUnit.SECONDS))
                if (streaming) {
                    assertTrue("The title HTTP request did not retry", titleAttempts.get() >= 2)
                    assertTrue("Ornamental symbols reached HTTP synthesis", !spokenSymbol.get())
                    assertTrue("The highlight must follow playback to the next page and clear the old page",
                        highlightNextPage.await(25, TimeUnit.SECONDS))
                    assertTrue("The visible page must match the speech position", !incorrectPage.get())
                }
            }
        } finally {
            ReadAloud.stop(context)
            if (streaming) server.stop()
            AppConfig.epubReadEngine = previousEngine
            context.putPrefBoolean(PreferKey.streamReadAloudAudio, previousStreaming)
            context.putPrefBoolean(PreferKey.readAloudByPage, previousByPage)
            if (streaming) appDb.httpTTSDao.delete(tts)
            LocalBook.deleteBook(book, false)
            appDb.bookChapterDao.delByBook(book.bookUrl)
            appDb.readRecordDao.deleteByName(book.name)
            file.delete()
        }
    }
}
