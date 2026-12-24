package io.legado.app.ui.association

import android.util.Log
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.content.FileProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.legado.app.R
import io.legado.app.constant.AppConst
import io.legado.app.data.appDb
import io.legado.app.help.webView.WebViewDialogLifecycleTestActivity
import java.io.File
import java.io.Reader
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LargeBookSourceImportAndroidTest {
    @Test fun fileUriPreviewAndConfirmedImportSaveTenThousandSources() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val prefix = "https://import-${SystemClock.uptimeMillis()}.invalid"
        val count = 10_000
        val firstName = "Large import fixture 00000"
        val lastUrl = "$prefix/${count - 1}"
        val path = File(context.getExternalFilesDir(null), "qa-large-book-sources.json")
        val script = "x".repeat(1024)
        path.bufferedWriter().use { writer ->
            writer.write("[")
            repeat(count) { index ->
                if (index > 0) writer.write(",")
                writer.write("""{"bookSourceUrl":"$prefix/$index","bookSourceName":"Large import fixture ${index.toString().padStart(5, '0')}","enabled":false,"jsLib":"$script"}""")
            }
            writer.write("]")
        }
        val start = SystemClock.uptimeMillis()
        try {
            val uri = FileProvider.getUriForFile(context, AppConst.authority, path)
            ActivityScenario.launch(WebViewDialogLifecycleTestActivity::class.java).use { scenario ->
                scenario.onActivity {
                    ImportBookSourceDialog(uri.toString()).show(it.supportFragmentManager, "large-file-import")
                }
                await("large source preview did not display the first entry") {
                    findNode(firstName)?.let { true } ?: false
                }
                assertNull("preview imported sources before confirmation", appDb.bookSourceDao.getBookSource("$prefix/0"))
                val previewMs = SystemClock.uptimeMillis() - start
                val button = requireNotNull(findNode(context.getString(R.string.ok), clickable = true))
                assertTrue(button.performAction(AccessibilityNodeInfo.ACTION_CLICK))
                await("confirmed import did not persist the final source") {
                    appDb.bookSourceDao.has(lastUrl)
                }
                val persisted = appDb.bookSourceDao.allPart.count { it.bookSourceUrl.startsWith("$prefix/") }
                assertEquals(count, persisted)
                assertEquals(script, appDb.bookSourceDao.getBookSource(lastUrl)?.jsLib)
                Log.i("RqtImportProbe", "uiSources=$persisted bytes=${path.length()} previewMs=$previewMs totalMs=${SystemClock.uptimeMillis()-start}")
            }
        } finally {
            appDb.bookSourceDao.delete(appDb.bookSourceDao.allPart.filter { it.bookSourceUrl.startsWith("$prefix/") })
            path.delete()
        }
    }

    private fun findNode(text: String, clickable: Boolean = false): AccessibilityNodeInfo? {
        val root = InstrumentationRegistry.getInstrumentation().uiAutomation.rootInActiveWindow ?: return null
        val nodes = ArrayDeque<AccessibilityNodeInfo>().apply { add(root) }
        while (nodes.isNotEmpty()) {
            val node = nodes.removeFirst()
            if (node.isVisibleToUser && (node.text?.toString() == text || node.contentDescription?.toString() == text)) {
                if (!clickable || node.isClickable) return node
                if (node.parent?.isClickable == true) return node.parent
            }
            for (index in 0 until node.childCount) node.getChild(index)?.let(nodes::add)
        }
        return null
    }

    private fun await(message: String, condition: () -> Boolean) {
        val end = SystemClock.uptimeMillis() + 60_000
        while (SystemClock.uptimeMillis() < end) {
            if (condition()) return
            SystemClock.sleep(150)
        }
        fail(message)
    }

    @Test fun largeGeneratedDocumentParsesOnAndroidWithoutAnInputStringCopy() {
        val count = 10000
        val script = "x".repeat(1024)
        // Feed over 10 MiB without holding a second copy of the entire input document.
        val chunks = sequence {
            yield("[")
            repeat(count) { index ->
                if (index > 0) yield(",")
                yield("{\"bookSourceUrl\":\"https://fixture.invalid/$index\",\"bookSourceName\":\"Source $index\",\"jsLib\":\"$script\"}")
            }
            yield("]")
        }.iterator()
        val reader = object : Reader() {
            var chunk = ""
            var position = 0
            override fun read(buffer: CharArray, offset: Int, length: Int): Int {
                if (length == 0) return 0
                while (position == chunk.length) {
                    if (!chunks.hasNext()) return -1
                    chunk = chunks.next(); position = 0
                }
                val n = minOf(length, chunk.length - position)
                chunk.toCharArray(buffer, offset, position, position + n)
                position += n
                return n
            }
            override fun close() = Unit
        }
        val runtime = Runtime.getRuntime()
        val before = runtime.totalMemory() - runtime.freeMemory()
        val start = System.nanoTime()
        val parsed = readBookSourceImport(reader)
        val after = runtime.totalMemory() - runtime.freeMemory()
        assertEquals(count, parsed.sources.size)
        assertEquals("https://fixture.invalid/9999", parsed.sources.last().bookSourceUrl)
        Log.i("RqtImportProbe", "sources=$count elapsedMs=${(System.nanoTime()-start)/1000000} heapBefore=$before heapAfter=$after maxHeap=${runtime.maxMemory()}")
    }
}
