package io.legado.app.model

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.UiAutomation
import android.content.Intent
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.view.WindowManager
import android.view.accessibility.AccessibilityManager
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
    @Test fun readerActionsStayVisibleAndOverflowCanBeDismissedThroughAccessibility() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val withTalkBack = Build.VERSION.SDK_INT >= 24 &&
            InstrumentationRegistry.getArguments().getString("checkTalkBack") == "true"
        val ui = if (withTalkBack) {
            instrumentation.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
        } else {
            instrumentation.uiAutomation
        }
        val file = File(context.cacheDir, "reader-action-fixture-${SystemClock.uptimeMillis()}.txt")
        file.writeText("Fixture reader\n" + "Fixture text for the reader.\n".repeat(480))
        val book = LocalBook.importFile(Uri.fromFile(file))
        val savedLayout = context.getPrefString(PreferKey.readMenuButtonLayout)
        val helpKeys = listOf("readHelpVersion", "readMenuHelpVersion")
        val savedHelp = helpKeys.associateWith { name -> LocalConfig.all[name] as? Int }
        val savedEngine = AppConfig.textReadEngine
        val catalog = "Fixture contents"
        val appearance = "Fixture appearance"
        val extra = "Fixture search"
        fun nodeMatching(matches: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo? {
            fun find(candidate: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
                candidate ?: return null
                if (candidate.isVisibleToUser && matches(candidate)) return candidate
                for (index in 0 until candidate.childCount) {
                    find(candidate.getChild(index))?.let { return it }
                }
                return null
            }
            return find(ui.rootInActiveWindow)
        }
        fun node(label: String) = nodeMatching {
            it.text?.toString() == label || it.contentDescription?.toString() == label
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
                var back = ""
                var profile = ""
                var textSize = ""
                var letterSpacing = ""
                var background = ""
                var advanced = ""
                var minTouchHeight = 0f
                scenario.onActivity {
                    it.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    more = it.getString(R.string.more_menu)
                    back = it.getString(R.string.back)
                    profile = it.getString(R.string.theme_setting)
                    textSize = it.getString(R.string.text_size)
                    letterSpacing = it.getString(R.string.text_letter_spacing)
                    background = it.getString(R.string.background)
                    advanced = it.getString(R.string.other_setting)
                    minTouchHeight = it.resources.displayMetrics.density * 48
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
                assertTrue(kotlin.math.abs(a.centerY() - b.centerY()) <= 2)
                assertTrue("Display action has a 48 dp touch target", b.height() >= minTouchHeight - 1)
                assertTrue("The second configured row is visible", bounds(extra).top >= a.bottom)
                awaitNode(back)
                if (withTalkBack) {
                    val accessibility = context.getSystemService(AccessibilityManager::class.java)
                    assertTrue("TalkBack is active during the test", accessibility
                        .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                        .any { it.resolveInfo.serviceInfo.packageName == "com.google.android.marvin.talkback" })
                    for (label in listOf(catalog, appearance, extra)) {
                        val button = awaitNode(label)
                        assertTrue("Accessibility focus can move to $label", button.isAccessibilityFocused ||
                            button.performAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS))
                        val focusDeadline = SystemClock.uptimeMillis() + 2_000
                        while (node(label)?.isAccessibilityFocused != true &&
                            SystemClock.uptimeMillis() < focusDeadline
                        ) SystemClock.sleep(80)
                        assertTrue("$label is focused", node(label)?.isAccessibilityFocused == true)
                    }
                    assertFalse("Focus left the first action", awaitNode(catalog).isAccessibilityFocused)
                }
                click(more)
                val dismiss = AccessibilityNodeInfo.AccessibilityAction.ACTION_DISMISS
                fun popup() = nodeMatching { dismiss in it.actionList }
                val popupDeadline = SystemClock.uptimeMillis() + 5_000
                while (popup() == null && SystemClock.uptimeMillis() < popupDeadline) SystemClock.sleep(80)
                val refresh = bounds(context.getString(R.string.refresh))
                val updateChapters = bounds(context.getString(R.string.update_toc))
                val editContent = bounds(context.getString(R.string.edit_content))
                assertTrue("Refresh is above Update chapters", refresh.bottom <= updateChapters.top)
                assertTrue("Update chapters is above the other actions", updateChapters.bottom <= editContent.top)
                assertNull("Local books do not offer source refresh options",
                    node(context.getString(R.string.reader_toolbar_refresh_options)))
                assertTrue("Overflow can be dismissed through accessibility", popup()?.performAction(dismiss.id) == true)
                val dismissDeadline = SystemClock.uptimeMillis() + 5_000
                while (popup() != null && SystemClock.uptimeMillis() < dismissDeadline) SystemClock.sleep(80)
                assertNull(popup())
                awaitNode(more)
                awaitNode(extra)
                click(appearance)
                val header = bounds(profile)
                val sizeLabel = bounds(textSize)
                assertTrue("Display settings follow the profile heading", header.bottom <= sizeLabel.top)
                awaitNode(background)
                assertNull("Spacing is available in advanced settings", node(letterSpacing))
                val minus = bounds(context.getString(R.string.reduce))
                val plus = bounds(context.getString(R.string.plus))
                assertTrue("Font size steps are ordered minus then plus", minus.right < plus.left)
                click(advanced)
                awaitNode(letterSpacing)
                click(context.getString(R.string.reader_layout_margins))
                awaitNode(context.getString(R.string.main_body))
                click(context.getString(R.string.reader_layout_chrome))
                awaitNode(context.getString(R.string.header))
                click(back)
                awaitNode(textSize)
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
