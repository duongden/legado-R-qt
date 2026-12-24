package io.legado.app.help.webView

import android.view.View
import android.webkit.WebView
import android.widget.TextView
import androidx.activity.BackEventCompat
import androidx.activity.ComponentDialog
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.material.bottomsheet.BottomSheetBehavior
import io.legado.app.R
import io.legado.app.constant.BookType
import io.legado.app.constant.PreferKey
import io.legado.app.data.appDb
import io.legado.app.data.entities.BookSource
import io.legado.app.help.webView.WebViewLifecycleTestSupport.Heartbeat
import io.legado.app.help.webView.WebViewLifecycleTestSupport.advancing
import io.legado.app.help.webView.WebViewLifecycleTestSupport.awaitMain
import io.legado.app.help.webView.WebViewLifecycleTestSupport.findWebView
import io.legado.app.help.webView.WebViewLifecycleTestSupport.main
import io.legado.app.ui.login.SourceLoginJsExtensions
import io.legado.app.ui.widget.dialog.BottomWebViewDialog
import io.legado.app.ui.widget.dialog.CommentWebViewSession
import io.legado.app.utils.TranslateUtils
import io.legado.app.utils.defaultSharedPreferences
import kotlinx.coroutines.runBlocking
import org.json.JSONTokener
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.Closeable
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread

@RunWith(AndroidJUnit4::class)
class BottomWebViewDialogLifecycleTest {
    private lateinit var host: WebViewDialogLifecycleTestActivity
    private lateinit var reader: WebView
    private var readerProbe = Heartbeat()
    private val source = BookSource(
        bookSourceUrl = "https://webview-lifecycle.invalid/source/${System.nanoTime()}",
        bookSourceName = "WebView lifecycle test fixture"
    )

    @Before
    fun setUp() {
        appDb.bookSourceDao.insert(source)
        host = WebViewLifecycleTestSupport.startHost()
        main {
            reader = WebViewLifecycleTestSupport.reader(host, readerProbe)
            reader.resumeTimers()
        }
        advancing(readerProbe, "initial reader")
    }

    @After
    fun tearDown() {
        main {
            if (::reader.isInitialized) reader.resumeTimers()
            if (::host.isInitialized) {
                host.supportFragmentManager.fragments.filterIsInstance<BottomWebViewDialog>().forEach {
                    it.dismissAllowingStateLoss()
                }
                host.supportFragmentManager.executePendingTransactions()
            }
            if (::reader.isInitialized) WebViewLifecycleTestSupport.destroy(reader)
            if (::host.isInitialized) host.finish()
        }
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        appDb.bookSourceDao.delete(source)
    }

    @Test
    fun sourceBrowserCloseDoesNotFreezeReaderOrTheNextActivity() {
        repeat(3) { cycle ->
            val dialogProbe = Heartbeat()
            val (dialog, webView) = openDialog(probe = dialogProbe)
            advancing(dialogProbe, "source dialog $cycle")
            dismissAndReset(dialog, webView)
            advancing(readerProbe, "reader after dialog $cycle")

            main {
                WebViewLifecycleTestSupport.destroy(reader)
                host.finish()
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            host = WebViewLifecycleTestSupport.startHost()
            readerProbe = Heartbeat()
            main { reader = WebViewLifecycleTestSupport.reader(host, readerProbe) }
            // Do not resume global timers here: this is the failing reentry sequence.
            advancing(readerProbe, "new Activity after source dialog $cycle")
        }
    }

    @Test
    fun predictiveBackPreviewsDismissalAndRestoresAContractedSheetOnCancel() {
        val probe = Heartbeat()
        val (dialog, webView) = openDialog(probe = probe)
        advancing(probe, "predictive back fixture")
        val windowDialog = dialog.requireDialog() as ComponentDialog
        val sheet = windowDialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)!!
        val behavior = BottomSheetBehavior.from(sheet)
        val dispatcher = windowDialog.onBackPressedDispatcher
        val start = BackEventCompat(0f, 0f, 0f, BackEventCompat.EDGE_LEFT)
        val progress = BackEventCompat(100f, 0f, .65f, BackEventCompat.EDGE_LEFT)
        awaitMain("sheet was not laid out") { sheet.width > 0 && sheet.height > 0 }
        main {
            webView.clearHistory()
            behavior.isHideable = true
            dispatcher.dispatchOnBackStarted(start)
            dispatcher.dispatchOnBackProgressed(progress)
            assertTrue("The sheet should shrink during the back preview", sheet.scaleX < 1f)
            dispatcher.dispatchOnBackCancelled()
        }
        awaitMain("Cancelling the gesture did not restore the sheet") {
            sheet.scaleX == 1f && windowDialog.isShowing
        }
        main {
            behavior.isHideable = false
            dispatcher.dispatchOnBackStarted(start)
            dispatcher.dispatchOnBackProgressed(progress)
            assertEquals(1f, sheet.scaleX, .0001f)
            dispatcher.onBackPressed()
        }
        awaitMain("Back did not close the non-hideable sheet") { !windowDialog.isShowing }
    }

    @Test
    fun recreatedDialogViewAcquiresAUsableLeaseWithoutAnotherFragmentAttach() {
        val originalProbe = Heartbeat()
        val (dialog, oldWebView) = openDialog(probe = originalProbe)
        val oldLease = pooledLease(dialog)
        advancing(originalProbe, "original dialog view")
        main {
            host.supportFragmentManager.beginTransaction()
                .setMaxLifecycle(dialog, Lifecycle.State.CREATED).commitNow()
        }
        awaitMain("old dialog view was not destroyed and reset") {
            dialog.view == null && (oldLease.isDestroyed || (!oldLease.isInUse && oldWebView.parent == null))
        }
        val newProbe = Heartbeat()
        main {
            host.supportFragmentManager.beginTransaction()
                .setMaxLifecycle(dialog, Lifecycle.State.RESUMED).commitNow()
            val newWebView = findWebView(dialog.view) ?: error("dialog view did not recreate its WebView")
            newWebView.addJavascriptInterface(newProbe, WebViewLifecycleTestSupport.BRIDGE)
        }
        advancing(newProbe, "recreated dialog view")
    }

    @Test
    fun lateInitialResponseCannotOverwriteAnotherDialogUsingTheReturnedWebView() {
        SlowDocumentServer().use { server ->
            val (oldDialog, oldWebView) = openDialog(url = server.url, html = null, probe = Heartbeat())
            assertTrue("dialog did not start the delayed document request", server.started.await(10, TimeUnit.SECONDS))
            dismissAndReset(oldDialog, oldWebView)
            val currentProbe = Heartbeat()
            val (_, newWebView) = openDialog(probe = currentProbe)
            assertSame("fixture must reuse the returned WebView", oldWebView, newWebView)
            advancing(currentProbe, "replacement dialog before old response")
            server.respond()
            advancing(currentProbe, "replacement dialog after old response")
            advancing(currentProbe, "replacement dialog remains current")
        }
    }

    @Test
    fun commentTranslationFollowsTheToggleAndTranslatesNewContentInBothBrowsers() {
        val prefs = host.defaultSharedPreferences
        val oldLanguage = prefs.getString(PreferKey.language, null)
        val hadTranslation = prefs.contains(TranslateUtils.ENABLE_KEY)
        val oldTranslation = prefs.getBoolean(TranslateUtils.ENABLE_KEY, true)
        val commentSession = CommentWebViewSession()
        fun setTranslation(enabled: Boolean) {
            main { prefs.edit().putBoolean(TranslateUtils.ENABLE_KEY, enabled).commit() }
            runBlocking { TranslateUtils.notifyChanged() }
        }
        try {
            main { prefs.edit().putString(PreferKey.language, "vi").commit() }
            for (session in listOf(null, commentSession)) {
                setTranslation(false)
                lateinit var dialog: BottomWebViewDialog
                lateinit var webView: WebView
                val probe = Heartbeat()
                val html = WebViewLifecycleTestSupport.html.replace(
                    "<p>Visible WebView lifecycle fixture</p>",
                    """
                        <p id="comment">登录出错</p>
                        <input id="draft" value="保留草稿">
                        <a id="link" href="/comment?id=98">98</a>
                    """.trimIndent()
                )
                main {
                    if (session == null) {
                        SourceLoginJsExtensions(host, source, BookType.text, translateBrowserContent = true)
                            .showBrowser(WebViewLifecycleTestSupport.URL, html, config = """{"commentHot":2}""")
                    } else {
                        BottomWebViewDialog(
                            source.bookSourceUrl, BookType.text, WebViewLifecycleTestSupport.URL, html,
                            config = """{"commentTotal":0}""",
                            webViewSession = session, translateContent = true
                        ).show(host.supportFragmentManager, null)
                    }
                    host.supportFragmentManager.executePendingTransactions()
                    dialog = host.supportFragmentManager.fragments.filterIsInstance<BottomWebViewDialog>().single()
                    webView = checkNotNull(findWebView(dialog.view))
                    webView.addJavascriptInterface(probe, WebViewLifecycleTestSupport.BRIDGE)
                }
                advancing(probe, if (session == null) "source comment browser" else "pooled comment browser")
                awaitMain("only the source-supplied count should appear") {
                    val header = dialog.requireView().findViewById<TextView>(R.id.comment_counts)
                    val expected = if (session == null) dialog.getString(R.string.reader_comment_hot, "2")
                    else dialog.getString(R.string.reader_comment_total, "0")
                    header.visibility == View.VISIBLE && header.text.toString() == expected
                }
                val comment = "document.getElementById('comment')?.textContent"
                assertEquals("登录出错", evaluate(webView, comment))
                setTranslation(true)
                WebViewLifecycleTestSupport.await("Visible comment was not translated", 25_000) {
                    evaluate(webView, comment) == "Lỗi đăng nhập"
                }
                evaluate(webView, """
                    (function() {
                        var reply = document.createElement('p');
                        reply.id = 'reply';
                        reply.textContent = '未找到书源';
                        document.body.appendChild(reply);
                    })();
                """.trimIndent())
                WebViewLifecycleTestSupport.await("Newly loaded reply was not translated") {
                    evaluate(webView, "document.getElementById('reply')?.textContent") == "Không tìm thấy nguồn sách"
                }
                assertEquals("保留草稿", evaluate(webView, "document.getElementById('draft').value"))
                assertEquals("/comment?id=98", evaluate(webView, "document.getElementById('link').getAttribute('href')"))
                setTranslation(false)
                WebViewLifecycleTestSupport.await("Disabling translation did not restore the original") {
                    evaluate(webView, comment) == "登录出错" &&
                        evaluate(webView, "document.getElementById('reply')?.textContent") == "未找到书源"
                }
                dismissAndReset(dialog, webView)
            }
        } finally {
            main {
                host.supportFragmentManager.fragments.filterIsInstance<BottomWebViewDialog>().forEach {
                    it.dismissAllowingStateLoss()
                }
                host.supportFragmentManager.executePendingTransactions()
                commentSession.destroy()
                prefs.edit().putString(PreferKey.language, oldLanguage).apply {
                    if (hadTranslation) putBoolean(TranslateUtils.ENABLE_KEY, oldTranslation)
                    else remove(TranslateUtils.ENABLE_KEY)
                }.commit()
            }
        }
    }

    private fun evaluate(webView: WebView, js: String): String? {
        val result = AtomicReference<String>()
        val done = CountDownLatch(1)
        main {
            webView.evaluateJavascript(js) {
                result.set(it)
                done.countDown()
            }
        }
        assertTrue("WebView did not return a result", done.await(10, TimeUnit.SECONDS))
        return JSONTokener(result.get() ?: "null").nextValue() as? String
    }

    private fun openDialog(
        url: String = WebViewLifecycleTestSupport.URL,
        html: String? = WebViewLifecycleTestSupport.html,
        probe: Heartbeat
    ): Pair<BottomWebViewDialog, WebView> {
        lateinit var dialog: BottomWebViewDialog
        lateinit var webView: WebView
        main {
            // Same default constructor route as an original image click; no pclick
            // callback and no CommentWebViewSession are supplied.
            SourceLoginJsExtensions(host, source, BookType.text).showBrowser(url, html)
            host.supportFragmentManager.executePendingTransactions()
            dialog = host.supportFragmentManager.fragments.filterIsInstance<BottomWebViewDialog>().single()
            webView = findWebView(dialog.view) ?: error("source dialog has no WebView")
            webView.addJavascriptInterface(probe, WebViewLifecycleTestSupport.BRIDGE)
        }
        return dialog to webView
    }

    private fun dismissAndReset(dialog: BottomWebViewDialog, webView: WebView) {
        val lease = pooledLease(dialog)
        main {
            webView.removeJavascriptInterface(WebViewLifecycleTestSupport.BRIDGE)
            dialog.dismiss()
            host.supportFragmentManager.executePendingTransactions()
        }
        awaitMain("dialog WebView was not returned and reset") {
            dialog.view == null && (lease.isDestroyed || (!lease.isInUse && webView.parent == null))
        }
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
    }

    private fun pooledLease(dialog: BottomWebViewDialog): PooledWebView {
        // Observe the real pool reset completion; a blank URL alone can predate
        // onPageFinished and would make the reuse regression timing-dependent.
        val field = BottomWebViewDialog::class.java.getDeclaredField("pooledWebView")
        field.isAccessible = true
        return field.get(dialog) as PooledWebView
    }

    private class SlowDocumentServer : Closeable {
        private val server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        private val responseReady = CountDownLatch(1)
        val started = CountDownLatch(1)
        val url = "http://127.0.0.1:${server.localPort}/delayed"
        private val worker = thread(name = "delayed-comment-fixture", isDaemon = true) {
            try {
                server.accept().use { socket ->
                    socket.soTimeout = 10_000
                    val reader = socket.getInputStream().bufferedReader(Charsets.US_ASCII)
                    while (reader.readLine()?.isNotEmpty() == true) { /* Request headers. */ }
                    started.countDown()
                    responseReady.await(15, TimeUnit.SECONDS)
                    val bytes = "<html><body>Obsolete delayed dialog</body></html>".toByteArray()
                    val headers = "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\n" +
                        "Content-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
                    socket.getOutputStream().apply {
                        write(headers.toByteArray(Charsets.US_ASCII))
                        write(bytes)
                        flush()
                    }
                }
            } catch (_: IOException) {
                // Cancelling a destroyed view is expected to close its socket.
            }
        }

        fun respond() = responseReady.countDown()

        override fun close() {
            responseReady.countDown()
            server.close()
            worker.join(1_000)
        }
    }
}
