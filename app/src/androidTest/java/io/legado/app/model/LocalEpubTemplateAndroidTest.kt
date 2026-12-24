package io.legado.app.model

import android.content.Intent
import android.graphics.Bitmap
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import android.webkit.WebView
import androidx.core.content.FileProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.legado.app.constant.AppConst
import io.legado.app.R
import io.legado.app.constant.PageAnim
import io.legado.app.constant.EventBus
import io.legado.app.data.appDb
import io.legado.app.help.book.isEpub
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.model.localBook.LocalBook
import io.legado.app.model.localBook.epubcore.facade.EpubCoreProvider
import io.legado.app.model.localBook.epubcore.template.EpubBookTemplateSelection
import io.legado.app.model.localBook.epubcore.template.EpubReaderTemplate
import io.legado.app.model.localBook.epubcore.template.EpubReaderTemplateStore
import io.legado.app.ui.book.read.ReadBookActivity
import io.legado.app.ui.book.read.epub.EpubDirectWebLayer
import io.legado.app.ui.book.read.epub.EpubReadView
import io.legado.app.ui.book.read.page.entities.column.ImageColumn
import io.legado.app.ui.book.toc.TocActivity
import io.legado.app.ui.book.toc.TocChapterTree
import io.legado.app.utils.postEvent
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@RunWith(AndroidJUnit4::class)
class LocalEpubTemplateAndroidTest {
    @Test fun fixedLayoutSelectionFromTheReaderMenuCommitsTheDestinationPage() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val file = File(context.cacheDir, "rqt-fixed-${SystemClock.uptimeMillis()}.epub")
        ZipInputStream(instrumentation.context.assets.open("rqt-epub-ui-local.epub")).use { input ->
            ZipOutputStream(file.outputStream()).use { output ->
                while (true) {
                    val entry = input.nextEntry ?: break
                    val bytes = input.readBytes()
                    output.putNextEntry(ZipEntry(entry.name))
                    val changed = when (entry.name) {
                        "OPS/package.opf" -> bytes.decodeToString().replace(
                            "</metadata>", """<meta property="rendition:layout">pre-paginated</meta></metadata>"""
                        )
                        "OPS/Text/a.xhtml", "OPS/Text/b.xhtml" -> {
                            val text = if (entry.name.endsWith("a.xhtml")) "Start passage one"
                            else "Destination passage two"
                            """
                                <html xmlns="http://www.w3.org/1999/xhtml">
                                <head><meta name="viewport" content="width=320,height=480"/></head>
                                <body><p id="start">$text</p></body>
                                </html>
                            """.trimIndent()
                        }
                        else -> null
                    }
                    output.write(changed?.encodeToByteArray() ?: bytes)
                    output.closeEntry()
                }
            }
        }
        val previousEngine = AppConfig.epubReadEngine
        val book = LocalBook.importFile(FileProvider.getUriForFile(context, AppConst.authority, file))
        try {
            val chapters = LocalBook.getChapterList(book)
            val first = chapters.single { it.url.substringBefore('#').endsWith("/a.xhtml") }.index
            val second = chapters.single { it.url.substringBefore('#').endsWith("/b.xhtml") }.index
            book.durChapterIndex = first
            appDb.bookDao.update(book)
            AppConfig.epubReadEngine = "core"
            ActivityScenario.launch<ReadBookActivity>(Intent(context, ReadBookActivity::class.java)
                .putExtra("bookUrl", book.bookUrl)).use { scenario ->
                await("fixed-layout fixture did not open on the first document") {
                    var ready = false
                    scenario.onActivity {
                        ready = find<EpubReadView>(it.window.decorView)?.currentPage()?.chapterIndex == first
                    }
                    ready
                }
                scenario.onActivity {
                    val layer = find<EpubDirectWebLayer>(it.window.decorView)!!
                    val web = EpubDirectWebLayer::class.java.getDeclaredField("currentWebView")
                        .apply { isAccessible = true }.get(layer) as WebView
                    web.evaluateJavascript("""
                        (function(){
                            var range=document.createRange();
                            range.selectNodeContents(document.getElementById('start'));
                            window.getSelection().removeAllRanges();
                            window.getSelection().addRange(range);
                        })();
                    """.trimIndent(), null)
                }
                await("first fixed-page selection did not reach the text menu") {
                    var selected = false
                    scenario.onActivity { selected = it.selectedText == "Start passage one" }
                    selected
                }
                scenario.onActivity {
                    assertTrue(it.canExtendSelection(1))
                    assertTrue(it.onMenuItemSelected(R.id.reader_extend_selection_next))
                }
                await("reader did not save the selected destination page as its position") {
                    var moved = false
                    scenario.onActivity {
                        moved = find<EpubReadView>(it.window.decorView)?.currentPage()?.chapterIndex == second &&
                            it.selectedText == "Start passage one\nDestination passage two" &&
                            ReadBook.durChapterIndex == second
                    }
                    moved
                }
            }
        } finally {
            AppConfig.epubReadEngine = previousEngine
            EpubCoreProvider.clear(book.bookUrl)
            LocalBook.deleteBook(book, false)
            appDb.bookChapterDao.delByBook(book.bookUrl)
            appDb.readRecordDao.deleteByName(book.name)
            file.delete()
        }
    }

    @Test fun continuousTemplateExtendsTheSameBodySelectionAcrossScreens() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val file = File(context.getExternalFilesDir(null), "rqt-scroll-selection-${SystemClock.uptimeMillis()}.epub")
        instrumentation.context.assets.open("rqt-epub-ui-local.epub").use { input ->
            file.outputStream().use { input.copyTo(it) }
        }
        val id = "qa.scroll-selection-${SystemClock.uptimeMillis()}"
        val template = EpubReaderTemplate(
            schemaVersion = 2, id = id, name = "Scroll selection QA", type = EpubReaderTemplate.TYPE_SCROLL,
            scrollHtml = "<main><header>Template chrome QA</header>" +
                "<article data-reader-scroll-viewport><section data-reader-flow='body'></section></article></main>",
            css = "body{margin:0;font:18px/1.8 serif}main{height:100%;display:flex;flex-direction:column}" +
                "header{padding:16px}article{flex:1;min-height:0;overflow:auto;padding:0 24px}p{margin:0 0 16px}",
            javascript = """
                readerTemplate.on('fieldsChange', function(event, reader) {
                    if (event.fields.qaSelect !== true) return;
                    const page = reader.currentPage;
                    const scroller = page.querySelector('[data-reader-scroll-viewport]');
                    const bounds = scroller.getBoundingClientRect();
                    const passage = Array.from(scroller.querySelectorAll('p')).find(function(p) {
                        const rect = p.getBoundingClientRect();
                        return rect.top >= bounds.top + 20 && rect.bottom < bounds.bottom;
                    });
                    if (!passage) return;
                    const range = document.createRange();
                    range.selectNodeContents(passage);
                    window.getSelection().removeAllRanges();
                    window.getSelection().addRange(range);
                }, {fields: ['qaSelect']});
            """.trimIndent()
        )
        val engine = AppConfig.epubReadEngine
        val book = LocalBook.importFile(FileProvider.getUriForFile(context, AppConst.authority, file))
        try {
            EpubReaderTemplateStore.save(template)
            book.durChapterIndex = 2
            appDb.bookDao.update(book)
            EpubBookTemplateSelection.save(book, id)
            AppConfig.epubReadEngine = "core"
            ActivityScenario.launch<ReadBookActivity>(Intent(context, ReadBookActivity::class.java)
                .putExtra("bookUrl", book.bookUrl)).use { scenario ->
                await("scroll template did not commit a document with several screens") {
                    var ready = false
                    scenario.onActivity {
                        val view = find<EpubReadView>(it.window.decorView)
                        ready = view?.layoutConfig?.readerTemplate?.id == id && view.currentChapterPageCount() > 3
                    }
                    ready && hasTemplateFrame(scenario) == true
                }
                scenario.onActivity { find<EpubReadView>(it.window.decorView)!!.nextPage() }
                await("scroll template did not move to its second screen") {
                    var page = -1
                    scenario.onActivity { page = find<EpubReadView>(it.window.decorView)!!.currentChapterPageIndex() }
                    page == 1
                }
                scenario.onActivity {
                    val layer = find<EpubDirectWebLayer>(it.window.decorView)!!
                    val web = EpubDirectWebLayer::class.java.getDeclaredField("currentWebView")
                        .apply { isAccessible = true }.get(layer) as WebView
                    web.evaluateJavascript("window.__legadoEpub.setReaderChromeData({qaSelect:true});", null)
                }
                var initial = ""
                await("scroll selection did not reach the reader") {
                    scenario.onActivity { initial = it.selectedText }
                    initial.isNotBlank()
                }
                for ((page, direction) in listOf(2 to 1, 1 to -1, 0 to -1)) {
                    scenario.onActivity {
                        assertTrue(it.canExtendSelection(direction))
                        assertTrue(it.onMenuItemSelected(if (direction > 0) R.id.reader_extend_selection_next
                            else R.id.reader_extend_selection_previous))
                    }
                    await("scroll selection did not reach screen $page") {
                        var moved = false
                        scenario.onActivity {
                            moved = find<EpubReadView>(it.window.decorView)!!.currentChapterPageIndex() == page &&
                                it.selectedText.contains(initial) && it.selectedText.length > initial.length
                        }
                        moved
                    }
                    scenario.onActivity { assertFalse(it.selectedText.contains("Template chrome QA")) }
                }
            }
        } finally {
            AppConfig.epubReadEngine = engine
            EpubReaderTemplateStore.delete(id)
            EpubCoreProvider.clear(book.bookUrl)
            LocalBook.deleteBook(book, false)
            appDb.bookChapterDao.delByBook(book.bookUrl)
            appDb.readRecordDao.deleteByName(book.name)
            file.delete()
        }
    }

    @Test fun nativeEpubReservesTheSvgAspectOnFirstLayout() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val file = File(context.getExternalFilesDir(null), "rqt-native-svg-${SystemClock.uptimeMillis()}.epub")
        ZipInputStream(instrumentation.context.assets.open("rqt-epub-ui-local.epub")).use { input ->
            ZipOutputStream(file.outputStream()).use { output ->
                while (true) {
                    val entry = input.nextEntry ?: break
                    val bytes = input.readBytes()
                    val updated = when (entry.name) {
                        "OPS/Images/p.svg" -> """<svg xmlns="http://www.w3.org/2000/svg" width="96" viewBox="0 0 96 24"><rect width="96" height="24" fill="#1769aa"/></svg>""".toByteArray()
                        "OPS/Text/a.xhtml" -> bytes.toString(Charsets.UTF_8).replace(
                            """src="../Images/p.svg" width="64" height="64"""", """src="../Images/p.svg""""
                        ).toByteArray()
                        else -> bytes
                    }
                    output.putNextEntry(ZipEntry(entry.name))
                    output.write(updated)
                    output.closeEntry()
                }
            }
        }
        val engine = AppConfig.epubReadEngine
        val book = LocalBook.importFile(FileProvider.getUriForFile(context, AppConst.authority, file))
        try {
            AppConfig.epubReadEngine = "text"
            book.durChapterIndex = 2
            appDb.bookDao.update(book)
            ActivityScenario.launch<ReadBookActivity>(Intent(context, ReadBookActivity::class.java)
                .putExtra("bookUrl", book.bookUrl)).use { scenario ->
                var aspect = 0f
                await("native EPUB did not lay out the SVG on the first page") {
                    scenario.onActivity {
                        val firstPage = ReadBook.curTextChapter?.getPage(0)
                        val imageLine = firstPage?.lines?.firstOrNull { line ->
                            line.isImage && line.columns.any { it is ImageColumn && it.src.endsWith("p.svg") }
                        }
                        val image = imageLine?.columns?.filterIsInstance<ImageColumn>()?.firstOrNull()
                        if (image != null && imageLine.height > 0f) aspect = (image.end - image.start) / imageLine.height
                    }
                    aspect > 0f
                }
                assertEquals("the first layout should reserve a 4:1 image rather than a square", 4f, aspect, 0.18f)
            }
        } finally {
            AppConfig.epubReadEngine = engine
            EpubCoreProvider.clear(book.bookUrl)
            LocalBook.deleteBook(book, false)
            appDb.bookChapterDao.delByBook(book.bookUrl)
            appDb.bookDao.delete(book)
            appDb.readRecordDao.deleteByName(book.name)
            file.delete()
        }
    }

    @Test fun directSearchJumpsToTheMatchingPageInAnotherChapter() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val file = File(context.getExternalFilesDir(null), "rqt-direct-search-${SystemClock.uptimeMillis()}.epub")
        instrumentation.context.assets.open("rqt-epub-ui-local.epub").use { input ->
            file.outputStream().use { input.copyTo(it) }
        }
        val engine = AppConfig.epubReadEngine
        val book = LocalBook.importFile(FileProvider.getUriForFile(context, AppConst.authority, file))
        try {
            AppConfig.epubReadEngine = "core"
            ActivityScenario.launch<ReadBookActivity>(Intent(context, ReadBookActivity::class.java)
                .putExtra("bookUrl", book.bookUrl).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)).use { scenario ->
                await("the initial chapter did not render") {
                    var ready = false
                    scenario.onActivity { ready = find<EpubDirectWebLayer>(it.window.decorView)?.hasVisibleDocument == true }
                    ready
                }
                scenario.onActivity { it.openSearchActivity("Đoạn 60.") }
                await("both chapters did not produce a matching passage") {
                    hasText("Chương Một") && hasText("Chương Hai") && nodesWithText("Đoạn 60.").size >= 2
                }
                assertTrue("second chapter result cannot be clicked", clickText("Chương Hai"))
                await("search opened the wrong chapter or first page") {
                    var correct = false
                    scenario.onActivity {
                        val view = find<EpubReadView>(it.window.decorView)
                        correct = view?.currentPage()?.chapterIndex == 3 &&
                            view.currentChapterPageIndex() > 0
                    }
                    correct
                }
                scenario.onActivity { it.exitSearchMenu() }
                await("search menu stayed open") {
                    var visible = true
                    scenario.onActivity {
                        visible = find<io.legado.app.ui.book.read.SearchMenu>(it.window.decorView)?.visibility == View.VISIBLE
                    }
                    !visible
                }
                val selected = CountDownLatch(1)
                var visibleMatch: String? = null
                scenario.onActivity { activity ->
                    val layer = find<EpubDirectWebLayer>(activity.window.decorView)!!
                    val web = EpubDirectWebLayer::class.java.getDeclaredField("currentWebView")
                        .apply { isAccessible = true }.get(layer) as WebView
                    web.evaluateJavascript(
                        """(function(){try{
                           var p=document.getElementById('p60');if(!p)return 'missing';
                           var r=document.createRange();r.selectNodeContents(p);
                           var box=r.getBoundingClientRect(),s=window.getSelection();
                           var visible=Array.from(r.getClientRects()).some(function(rect){
                             return rect.right>0&&rect.left<innerWidth&&rect.bottom>0&&rect.top<innerHeight;
                           });
                           if(!visible)
                             return JSON.stringify({offPage:true,x:box.left,y:box.top});
                           s.removeAllRanges();s.addRange(r);return String(s);
                        }catch(e){return String(e);}})();"""
                    ) { value -> visibleMatch = value; selected.countDown() }
                }
                assertTrue(selected.await(3, TimeUnit.SECONDS))
                assertTrue("Expected the exact match in the visible viewport, got $visibleMatch",
                    visibleMatch?.contains("Đoạn 60") == true)
                await("the match could not be selected on the target page") {
                    var ready = false
                    scenario.onActivity { ready = it.selectedText.contains("Đoạn 60") }
                    ready
                }
                var previousPage = -1
                var initialLength = 0
                scenario.onActivity {
                    previousPage = find<EpubReadView>(it.window.decorView)!!.currentChapterPageIndex() - 1
                    initialLength = it.selectedText.length
                    assertTrue(it.canExtendSelection(-1))
                    assertTrue(it.onMenuItemSelected(R.id.reader_extend_selection_previous))
                }
                await("selection did not extend into the previous page") {
                    var extended = false
                    scenario.onActivity {
                        extended = find<EpubReadView>(it.window.decorView)?.currentChapterPageIndex() == previousPage &&
                            it.selectedText.contains("Đoạn 60") && it.selectedText.length > initialLength
                    }
                    extended
                }
            }
        } finally {
            AppConfig.epubReadEngine = engine
            EpubCoreProvider.clear(book.bookUrl)
            LocalBook.deleteBook(book, false)
            appDb.bookChapterDao.delByBook(book.bookUrl)
            appDb.bookDao.delete(book)
            appDb.readRecordDao.deleteByName(book.name)
            file.delete()
        }
    }

    @Test fun importedContentUriUsesPerBookTemplateAndBothNewPageAnimations() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val evidence = File(context.getExternalFilesDir(null), "rqt-epub-ui-qa").apply { mkdirs() }
        val file = File(evidence, "rqt-local-${SystemClock.uptimeMillis()}.epub")
        instrumentation.context.assets.open("rqt-epub-ui-local.epub").use { input -> file.outputStream().use { input.copyTo(it) } }
        val originalBytes = file.readBytes()
        val id = "qa.local-epub-${SystemClock.uptimeMillis()}"
        val pageHtml = "<main><span class='qa-chrome'>Template chrome QA</span>" +
            "<section data-reader-flow='body'></section></main>"
        val example = EpubReaderTemplate(id = id, name = "EPUB local QA",
            firstPageHtml = pageHtml,
            otherPageHtml = pageHtml,
            css = "html,body{margin:0;height:100%;background:#eaf3ff;color:#172b4d;font:18px/1.7 serif}" +
                "main{height:100%;box-sizing:border-box;padding:28px}section{height:100%;overflow:hidden}p{margin:0 0 14px}" +
                ".qa-chrome{position:absolute;top:0;right:0}",
            javascript = """
                readerTemplate.on('fieldsChange', function(event, reader) {
                    if (event.fields.qaSelect !== true) return;
                    const body = reader.currentPage.querySelector('[data-reader-flow]');
                    const paragraphs = Array.from(body.querySelectorAll('p'));
                    const passage = paragraphs[Math.floor(paragraphs.length / 2)];
                    if (!passage) return;
                    const range = document.createRange();
                    range.selectNodeContents(passage);
                    window.getSelection().removeAllRanges();
                    window.getSelection().addRange(range);
                }, {fields: ['qaSelect']});
            """.trimIndent())
        val requestedTemplate = InstrumentationRegistry.getArguments().getString("readerTemplateId")
        val seed = requestedTemplate?.let { requireNotNull(EpubReaderTemplateStore.resolve(it)) } ?: example
        require(!seed.isScrolling) { "This test requires a paged template" }
        // Copy built-ins so cleanup cannot hide or delete a user's original template.
        EpubReaderTemplateStore.save(seed.copy(id = id, name = "EPUB local QA"))
        val engine = AppConfig.epubReadEngine
        val book = LocalBook.importFile(FileProvider.getUriForFile(context, AppConst.authority, file))
        try {
            book.name = "EPUB local QA $id"
            appDb.bookDao.update(book)
            assertTrue(book.isEpub)
            assertEquals("", EpubBookTemplateSelection.selectedId(book))
            val chapters = LocalBook.getChapterList(book)
            assertEquals(listOf("Phần Một", "Tập Một", "Chương Một", "Chương Hai"), chapters.map { it.title })
            assertEquals(2, TocChapterTree(chapters).depth(chapters[2]))
            EpubBookTemplateSelection.save(book, id)
            assertEquals(id, appDb.bookDao.getBook(book.bookUrl)!!.readConfig!!.epubReaderTemplateId)
            AppConfig.epubReadEngine = "core"
            ActivityScenario.launch<ReadBookActivity>(Intent(context, ReadBookActivity::class.java)
                .putExtra("bookUrl", book.bookUrl).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)).use { scenario ->
                scenario.onActivity { it.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
                await("local EPUB template did not commit a visible document") {
                    var ready = false
                    scenario.onActivity { ready = find<EpubDirectWebLayer>(it.window.decorView)?.hasVisibleDocument == true }
                    ready
                }
                assertEquals(book.bookUrl, ReadBook.book?.bookUrl)
                assertTrue(ReadBook.usesPageTemplate())
                // A visible WebView may still be committing its replacement document.
                // Wait for the template DOM itself instead of sampling the old page once.
                await("publication did not commit the template iframe") {
                    val latch = CountDownLatch(1)
                    var templateFrame = false
                    scenario.onActivity { activity ->
                        val layer = find<EpubDirectWebLayer>(activity.window.decorView)!!
                        val web = find<WebView>(layer)!!
                        web.evaluateJavascript("!!document.querySelector('iframe')") { value ->
                            templateFrame = value == "true"; latch.countDown()
                        }
                    }
                    latch.await(1, TimeUnit.SECONDS) && templateFrame
                }
                screenshot(evidence, "local-template.png")
                val previous = ReadBookConfig.pageAnim
                try {
                    for ((animation, name) in listOf(PageAnim.fadePageAnim to "fade", PageAnim.parallaxPageAnim to "parallax")) {
                        var expected = 0
                        scenario.onActivity { activity ->
                            val reader = find<EpubReadView>(activity.window.decorView)!!
                            expected = reader.currentChapterPageIndex() + 1
                            assertTrue(reader.currentChapterPageCount() > expected)
                            val before = ReadBook.pageAnim()
                            ReadBookConfig.pageAnim = animation
                            activity.applyPageAnimationChange(before)
                            reader.nextPage()
                        }
                        await("page turn failed for $name") {
                            var ready = false
                            scenario.onActivity { ready = find<EpubReadView>(it.window.decorView)?.currentChapterPageIndex() == expected }
                            ready
                        }
                        SystemClock.sleep(900)
                        screenshot(evidence, "local-$name.png")
                    }
                } finally { scenario.onActivity { ReadBookConfig.pageAnim = previous } }
                val templateQuery = "Đoạn 30."
                scenario.onActivity { it.openSearchActivity(templateQuery) }
                await("EPUB template search did not find the second chapter") {
                    hasText("Chương Hai") && nodesWithText(templateQuery).size >= 2
                }
                assertTrue(clickText("Chương Hai"))
                await("template search did not open the correct chapter and page") {
                    var correct = false
                    scenario.onActivity {
                        val view = find<EpubReadView>(it.window.decorView)
                        correct = view?.currentPage()?.chapterIndex == 3 &&
                            view.currentChapterPageIndex() in 1 until view.currentChapterPageCount() - 1 &&
                            view.layoutConfig?.readerTemplate?.id == id
                    }
                    correct
                }
                scenario.onActivity { it.exitSearchMenu() }
                if (requestedTemplate == null) {
                    scenario.onActivity { activity ->
                        val layer = find<EpubDirectWebLayer>(activity.window.decorView)!!
                        val web = EpubDirectWebLayer::class.java.getDeclaredField("currentWebView")
                            .apply { isAccessible = true }.get(layer) as WebView
                        web.evaluateJavascript("window.__legadoEpub.setReaderChromeData({qaSelect:true});", null)
                    }
                    await("template selection did not reach the reader") {
                        var selected = false
                        scenario.onActivity { selected = it.selectedText.isNotBlank() }
                        selected
                    }
                    var initialPage = -1
                    var initialText = ""
                    scenario.onActivity {
                        initialPage = find<EpubReadView>(it.window.decorView)!!.currentChapterPageIndex()
                        initialText = it.selectedText
                    }
                    for ((delta, action) in listOf(
                        -1 to R.id.reader_extend_selection_previous,
                        0 to R.id.reader_extend_selection_next,
                        1 to R.id.reader_extend_selection_next
                    )) {
                        scenario.onActivity {
                            val reader = find<EpubReadView>(it.window.decorView)!!
                            assertTrue(
                                "Cannot extend toward offset $delta at page ${reader.currentChapterPageIndex()} of " +
                                    "${reader.currentChapterPageCount()} (scroll mode ${reader.layoutConfig?.scrollMode})",
                                it.canExtendSelection(if (delta < 0) -1 else 1)
                            )
                            assertTrue(it.onMenuItemSelected(action))
                        }
                        await("paged template selection did not reach page offset $delta") {
                            var moved = false
                            scenario.onActivity {
                                moved = find<EpubReadView>(it.window.decorView)!!.currentChapterPageIndex() == initialPage + delta &&
                                    it.selectedText.contains(initialText) && it.selectedText.length > initialText.length
                            }
                            moved
                        }
                        scenario.onActivity { assertFalse(it.selectedText.contains("Template chrome QA")) }
                    }
                    scenario.onActivity { find<EpubReadView>(it.window.decorView)!!.clearSelection() }
                }
                var originalLabel = ""
                scenario.onActivity {
                    originalLabel = it.getString(R.string.epub_template_original)
                    it.showReadStyle()
                }
                await("original layout is missing from the active template picker") { hasText(originalLabel) }
                assertTrue("original layout cannot be selected", clickText(originalLabel))
                await("switching away from the template did not commit the publisher document") {
                    var ready = false
                    scenario.onActivity { ready = find<EpubDirectWebLayer>(it.window.decorView)?.hasVisibleDocument == true }
                    ready && !ReadBook.usesPageTemplate() && hasTemplateFrame(scenario) == false
                }
                EpubBookTemplateSelection.save(requireNotNull(ReadBook.book), "builtin.vertical")
                scenario.onActivity { postEvent(EventBus.UP_CONFIG, arrayListOf(8, 5)) }
                await("switching to another template did not commit in the same reader") {
                    var ready = false
                    scenario.onActivity {
                        ready = find<EpubDirectWebLayer>(it.window.decorView)?.hasVisibleDocument == true &&
                            find<EpubReadView>(it.window.decorView)?.layoutConfig?.readerTemplate?.id == "builtin.vertical"
                    }
                    ready && ReadBook.usesPageTemplate() && hasTemplateFrame(scenario) == true
                }
                screenshot(evidence, "local-template-switch.png")
            }
            ActivityScenario.launch<TocActivity>(Intent(context, TocActivity::class.java)
                .putExtra("bookUrl", book.bookUrl).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)).use { scenario ->
                scenario.onActivity { it.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
                SystemClock.sleep(2000)
                screenshot(evidence, "local-toc.png")
            }
            EpubBookTemplateSelection.save(ReadBook.book?.takeIf { it.bookUrl == book.bookUrl } ?: book, "")
            assertNull(appDb.bookDao.getBook(book.bookUrl)!!.readConfig!!.epubReaderTemplateId)
            ActivityScenario.launch<ReadBookActivity>(Intent(context, ReadBookActivity::class.java)
                .putExtra("bookUrl", book.bookUrl).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)).use { scenario ->
                scenario.onActivity { it.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
                await("original EPUB layout did not reopen") {
                    var ready = false
                    scenario.onActivity { ready = find<EpubDirectWebLayer>(it.window.decorView)?.hasVisibleDocument == true }
                    ready
                }
                assertFalse(ReadBook.usesPageTemplate())
                screenshot(evidence, "local-original.png")
                var templateLabel = ""
                var originalLabel = ""
                scenario.onActivity {
                    // The activity is locale-wrapped; instrumentation.targetContext may use the system language.
                    templateLabel = it.getString(R.string.reader_template_title)
                    originalLabel = it.getString(R.string.epub_template_original)
                    it.showReadStyle()
                }
                await("local EPUB style sheet does not expose templates: $templateLabel") { hasText(templateLabel) }
                assertTrue("template entry cannot be clicked", clickText(templateLabel))
                await("local EPUB template picker does not expose original layout") {
                    hasText(originalLabel)
                }
                screenshot(evidence, "local-template-picker.png")
            }
            assertArrayEquals(originalBytes, file.readBytes())
        } finally {
            AppConfig.epubReadEngine = engine
            EpubCoreProvider.clear(book.bookUrl)
            LocalBook.deleteBook(book, false)
            appDb.bookChapterDao.delByBook(book.bookUrl)
            appDb.bookDao.delete(book)
            appDb.readRecordDao.deleteByName(book.name)
            EpubReaderTemplateStore.delete(id)
            file.delete()
        }
    }

    private fun hasTemplateFrame(scenario: ActivityScenario<ReadBookActivity>): Boolean? {
        val latch = CountDownLatch(1)
        var result: Boolean? = null
        scenario.onActivity { activity ->
            val layer = find<EpubDirectWebLayer>(activity.window.decorView)
            val web = layer?.let { find<WebView>(it) }
            if (web == null) latch.countDown()
            else web.evaluateJavascript("!!document.querySelector('iframe')") { value ->
                result = when (value) { "true" -> true; "false" -> false; else -> null }
                latch.countDown()
            }
        }
        return if (latch.await(1, TimeUnit.SECONDS)) result else null
    }

    private fun await(message: String, ready: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + 45000
        while (SystemClock.uptimeMillis() < deadline) {
            if (ready()) return
            SystemClock.sleep(150)
        }
        screenshot(File(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null), "rqt-epub-ui-qa"), "failure.png")
        fail(message)
    }

    private fun screenshot(directory: File, name: String) {
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        try {
            directory.mkdirs()
            File(directory, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        finally { bitmap.recycle() }
    }

    // Compose exposes virtual descendants. Provider-side findAccessibilityNodeInfosByText
    // does not reliably search them; traverse the actual accessibility tree instead.
    private fun nodesWithText(text: String): List<AccessibilityNodeInfo> {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val pending = ArrayDeque<AccessibilityNodeInfo>()
        automation.rootInActiveWindow?.let(pending::add)
        val matches = ArrayList<AccessibilityNodeInfo>()
        var visited = 0
        while (pending.isNotEmpty() && visited++ < 5000) {
            val node = pending.removeFirst()
            if (node.isVisibleToUser && (node.text?.contains(text) == true ||
                    node.contentDescription?.contains(text) == true)) matches.add(node)
            for (index in 0 until node.childCount) node.getChild(index)?.let(pending::add)
        }
        return matches
    }

    private fun hasText(text: String): Boolean = nodesWithText(text).isNotEmpty()

    private fun clickText(text: String): Boolean {
        val nodes = nodesWithText(text)
        for (node in nodes) {
            var current: android.view.accessibility.AccessibilityNodeInfo? = node
            repeat(5) {
                val candidate = current ?: return@repeat
                if (candidate.isClickable && candidate.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)) return true
                current = candidate.parent
            }
        }
        return false
    }

    private inline fun <reified T : View> find(view: View): T? {
        val pending = ArrayDeque<View>()
        pending.add(view)
        while (pending.isNotEmpty()) {
            val next = pending.removeFirst()
            if (next is T && next.visibility == View.VISIBLE) return next
            if (next is ViewGroup) for (index in 0 until next.childCount) pending.add(next.getChildAt(index))
        }
        return null
    }
}
