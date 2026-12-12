package io.legado.app.model

import android.content.Intent
import android.graphics.Rect
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.content.edit
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.legado.app.R
import io.legado.app.constant.PreferKey
import io.legado.app.data.appDb
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.LocalConfig
import io.legado.app.help.config.TextReadEnginePolicy
import io.legado.app.model.localBook.LocalBook
import io.legado.app.ui.book.read.ReadBookActivity
import io.legado.app.ui.book.read.ReadMenu
import io.legado.app.ui.book.read.ReadMenuButtonConfig as Buttons
import io.legado.app.utils.getPrefString
import io.legado.app.utils.putPrefString
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReaderPrimaryMenuAndroidTest {
    @Test fun menuKeepsPrimaryButtonsAndMoreTogether() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val ui = instrumentation.uiAutomation
        val file = File(context.cacheDir, "reader-action-fixture-${SystemClock.uptimeMillis()}.txt")
        file.writeText("Fixture reader\n" + "Fixture text for the reader.\n".repeat(480))
        val book = LocalBook.importFile(Uri.fromFile(file))
        val savedLayout = context.getPrefString(PreferKey.readMenuButtonLayout)
        val helpKeys = listOf("readHelpVersion", "readMenuHelpVersion")
        val savedHelp = helpKeys.associateWith { name -> LocalConfig.all[name] as? Int }
        val savedEngine = AppConfig.textReadEngine
        val expectInline = InstrumentationRegistry.getArguments().getString("expectInline")?.toBooleanStrictOrNull() ?: true
        val catalog = "Fixture contents"
        val appearance = "Fixture appearance"
        val extra = "Fixture search"
        fun node(label: String): AccessibilityNodeInfo? {
            fun find(candidate: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
                candidate ?: return null
                if (candidate.isVisibleToUser && candidate.text?.toString() == label) return candidate
                for (index in 0 until candidate.childCount) {
                    find(candidate.getChild(index))?.let { return it }
                }
                return null
            }
            return find(ui.rootInActiveWindow)
        }
        fun awaitNode(label: String): AccessibilityNodeInfo {
            val deadline = SystemClock.uptimeMillis() + 8000
            do {
                node(label)?.let { return it }
                SystemClock.sleep(80)
            } while (SystemClock.uptimeMillis() < deadline)
            val root = ui.rootInActiveWindow
            val labels = mutableListOf<String>()
            fun collect(candidate: AccessibilityNodeInfo?) {
                if (candidate == null || labels.size >= 20) return
                candidate.text?.toString()?.takeIf { it.length in 1..55 }?.let(labels::add)
                for (i in 0 until candidate.childCount) collect(candidate.getChild(i))
            }
            if (root?.packageName == context.packageName) collect(root)
            error("Missing menu label: $label; active package=${root?.packageName}; labels=$labels")
        }
        fun bounds(label: String) = Rect().also { awaitNode(label).getBoundsInScreen(it) }
        fun click(label: String) {
            var current: AccessibilityNodeInfo? = awaitNode(label)
            while (current != null && !current.isClickable) current = current.parent
            assertTrue("Tap $label", current?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true)
        }

        try {
            Buttons.save(context, Buttons.ButtonLayout(
                firstRow = listOf(Buttons.builtin(Buttons.Builtin.CATALOG).copy(titleOverride = catalog),
                    Buttons.builtin(Buttons.Builtin.READ_STYLE).copy(titleOverride = appearance)),
                secondRow = listOf(Buttons.builtin(Buttons.Builtin.READ_ALOUD).copy(titleOverride = extra))
            ))
            LocalConfig.edit { helpKeys.forEach { putInt(it, 1) } }
            AppConfig.textReadEngine = TextReadEnginePolicy.NATIVE
            ActivityScenario.launch<ReadBookActivity>(Intent(context, ReadBookActivity::class.java)
                .putExtra("bookUrl", book.bookUrl).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)).use { scenario ->
                var more = ""
                var less = ""
                scenario.onActivity {
                    it.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    more = it.getString(R.string.more_menu)
                    less = it.getString(R.string.reader_less_actions)
                }
                val deadline = SystemClock.uptimeMillis() + 20_000
                while ((ReadBook.book?.bookUrl != book.bookUrl || ReadBook.curTextChapter?.isCompleted != true) &&
                    SystemClock.uptimeMillis() < deadline
                ) {
                    SystemClock.sleep(80)
                }
                assertEquals(book.bookUrl, ReadBook.book?.bookUrl)
                assertTrue("Local text rendered", ReadBook.curTextChapter?.isCompleted == true)
                scenario.onActivity {
                    it.findViewById<ReadMenu>(R.id.read_menu).apply {
                        reset()
                        runMenuIn(anim = false)
                    }
                }
                val a = bounds(catalog)
                val b = bounds(appearance)
                val c = bounds(more)
                val inline = maxOf(a.centerY(), b.centerY(), c.centerY()) - minOf(a.centerY(), b.centerY(), c.centerY()) <= 2
                instrumentation.sendStatus(0, Bundle().apply {
                    putString("readerMenuRow", "inline=$inline centersY=${a.centerY()},${b.centerY()},${c.centerY()}")
                })
                assertEquals(expectInline, inline)
                assertNull(node(extra))
                click(more)
                val extraY = bounds(extra).centerY()
                val expandedY = bounds(less).centerY()
                assertTrue("Extra action belongs below the primary row", extraY > expandedY)
                if (expectInline) assertTrue(kotlin.math.abs(bounds(catalog).centerY() - expandedY) <= 2)
                click(less)
                awaitNode(more)
                assertNull(node(extra))
                instrumentation.sendStatus(0, Bundle().apply { putString("readerMenuToggle", "expand=true collapse=true") })
            }
        } finally {
            context.putPrefString(PreferKey.readMenuButtonLayout, savedLayout)
            LocalConfig.edit { savedHelp.forEach { (key, old) -> if (old == null) remove(key) else putInt(key, old) } }
            AppConfig.textReadEngine = savedEngine
            LocalBook.deleteBook(book, false)
            appDb.bookChapterDao.delByBook(book.bookUrl)
            appDb.bookDao.delete(book)
            file.delete()
        }
    }
}
