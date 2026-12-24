package io.legado.app.model

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.content.FileProvider
import androidx.core.content.edit
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.legado.app.R
import io.legado.app.constant.AppConst
import io.legado.app.constant.PreferKey
import io.legado.app.data.appDb
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.LocalConfig
import io.legado.app.lib.theme.appearance.AppAppearance
import io.legado.app.model.localBook.LocalBook
import io.legado.app.ui.book.read.ReadBookActivity
import io.legado.app.utils.TranslateUtils
import io.legado.app.utils.defaultSharedPreferences
import io.legado.app.utils.getPrefString
import io.legado.app.utils.putPrefString
import io.legado.app.utils.UiTranslation
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.roundToInt

@RunWith(AndroidJUnit4::class)
class ReadAloudAppearanceAndroidTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val automation get() = instrumentation.uiAutomation

    @Test fun editorialDay() = exercise(AppAppearance.Style.EDITORIAL, night = false)
    @Test fun editorialNight() = exercise(AppAppearance.Style.EDITORIAL, night = true)
    @Test fun neumorphismDay() = exercise(AppAppearance.Style.NEUMORPHISM, night = false)
    @Test fun neumorphismNight() = exercise(AppAppearance.Style.NEUMORPHISM, night = true)
    @Test fun vietnameseNamesInPlayer() =
        exercise(AppAppearance.Style.NEUMORPHISM, night = false, translateNames = true)

    private fun exercise(style: AppAppearance.Style, night: Boolean, translateNames: Boolean = false) {
        val styleBefore = context.getPrefString(PreferKey.appAppearanceStyle)
        val languageBefore = context.getPrefString(PreferKey.language)
        val themeBefore = context.getPrefString(PreferKey.themeMode)
        val floatingBefore = AppConfig.showReadAloudFloatingBall
        val epubEngineBefore = AppConfig.epubReadEngine
        val helpVersions = listOf("readHelpVersion", "readMenuHelpVersion")
            .associateWith { key -> LocalConfig.getInt(key, 0).takeIf { LocalConfig.contains(key) } }
        val prefs = context.defaultSharedPreferences
        val translationBefore = prefs.getBoolean(TranslateUtils.ENABLE_KEY, true)
            .takeIf { prefs.contains(TranslateUtils.ENABLE_KEY) }
        val evidence = if (translateNames) "vietnamese-names" else "${style.key}-${if (night) "night" else "day"}"
        val file = File(context.cacheDir, "listen-$evidence.epub")
        prepareFixture(file, translateNames)
        val book = LocalBook.importFile(FileProvider.getUriForFile(context, AppConst.authority, file))
        try {
            context.putPrefString(PreferKey.language, "vi")
            if (translateNames) prefs.edit { putBoolean(TranslateUtils.ENABLE_KEY, true) }
            context.putPrefString(PreferKey.appAppearanceStyle, style.key)
            context.putPrefString(PreferKey.themeMode, if (night) "2" else "1")
            AppConfig.showReadAloudFloatingBall = false
            AppConfig.epubReadEngine = "text"
            LocalConfig.edit { helpVersions.keys.forEach { putInt(it, 1) } }
            book.setTtsEngine("")
            appDb.bookDao.update(book)
            ActivityScenario.launch<ReadBookActivity>(
                Intent(context, ReadBookActivity::class.java).putExtra("bookUrl", book.bookUrl)
            ).use { scenario ->
                await("Reader did not load the fixture") { ReadBook.curTextChapter?.isCompleted == true }
                scenario.onActivity { it.showActionMenu() }
                await("Missing localized reader menu") { node("Tìm kiếm") != null }
                val density = context.resources.displayMetrics.density
                val menuButton = clickableParent(requireNotNull(node("Tìm kiếm")))
                val menuBounds = Rect().also { menuButton.getBoundsInScreen(it) }
                assertTrue(
                    "Menu button is only ${menuBounds.height() / density}dp",
                    menuBounds.height() >= (58 * density).roundToInt() - 1
                )
                capture("$evidence-menu")

                assertTrue("Could not open read-aloud player", click("Đọc to"))
                val batteryRationale = UiTranslation.vietnameseString(R.string.ignore_battery_permission_rationale)
                await("Read-aloud player did not open in Vietnamese") {
                    if (node(batteryRationale) != null) {
                        capture("$evidence-permission")
                        assertTrue("Could not close the localized battery prompt", click("Hủy"))
                        return@await false
                    }
                    node("Tập trung") != null && node("Văn bản") != null && node("Bộ đọc") != null
                }
                for (label in listOf("Tập trung", "Văn bản", "Mục lục", "Hẹn giờ", "Bộ đọc", "Nhân vật")) {
                    assertTargetHeight(label, 48)
                }
                capture("$evidence-player", AppAppearance.palette(style, night).canvas)

                if (translateNames) {
                    verifyVietnameseNames()
                    assertEquals("游戏世界", appDb.bookDao.getBook(book.bookUrl)?.name)
                    assertTrue(appDb.bookChapterDao.getChapterList(book.bookUrl).any { it.title == "第二章 欢迎" })
                }

                assertTrue("Could not open speech settings", click("Cài đặt"))
                await("Speech settings tabs did not load") {
                    node("Chung") != null && node("Đọc") != null && node("Đa vai") != null
                }
                val general = requireNotNull(node("Chung"))
                assertTargetHeight("Chung", 56)
                val tabBounds = Rect().also { general.getBoundsInScreen(it) }
                assertTrue("General tab should be selected when the dialog opens", general.isSelected)
                val configuration = context.resources.configuration
                if (configuration.fontScale >= 1.3f && configuration.screenWidthDp <= 340) {
                    val rolesBounds = Rect().also { requireNotNull(node("Đa vai")).getBoundsInScreen(it) }
                    assertTrue("The settings tabs need a second row at large text sizes", rolesBounds.top >= tabBounds.bottom)
                }
                capture("$evidence-general", label = tabBounds to AppAppearance.palette(style, night).accent)
                assertTrue("Could not open Reading tab", click("Đọc"))
                await("Reading settings did not appear") {
                    node("Đọc theo trang") != null || node("Tốc độ đọc") != null
                }
                if (node("Tốc độ đọc") == null) {
                    settingsList()?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
                }
                await("Localized speech rate was missing") { node("Tốc độ đọc") != null }
                capture("$evidence-settings")
                assertTrue("Could not open multi-role tab", click("Đa vai"))
                await("The multi-role tab was not selected") { node("Đa vai")?.isSelected == true }
                if (node("Đọc đa vai") == null) {
                    settingsList()?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)
                }
                await("Localized AI role settings were missing") { node("Đọc đa vai") != null }
                capture("$evidence-roles")
            }
        } finally {
            ReadAloud.stop(context)
            context.putPrefString(PreferKey.appAppearanceStyle, styleBefore)
            context.putPrefString(PreferKey.language, languageBefore)
            context.putPrefString(PreferKey.themeMode, themeBefore)
            if (translateNames) prefs.edit {
                if (translationBefore == null) remove(TranslateUtils.ENABLE_KEY)
                else putBoolean(TranslateUtils.ENABLE_KEY, translationBefore)
            }
            AppConfig.showReadAloudFloatingBall = floatingBefore
            AppConfig.epubReadEngine = epubEngineBefore
            LocalConfig.edit {
                helpVersions.forEach { (key, version) ->
                    if (version == null) remove(key) else putInt(key, version)
                }
            }
            LocalBook.deleteBook(book, false)
            appDb.bookChapterDao.delByBook(book.bookUrl)
            appDb.readRecordDao.deleteByName(book.name)
            file.delete()
        }
    }

    private fun prepareFixture(file: File, translateNames: Boolean) {
        instrumentation.context.assets.open("rqt-epub-ui-local.epub").use { input ->
            if (!translateNames) {
                file.outputStream().use { input.copyTo(it) }
                return
            }
            ZipInputStream(input).use { source ->
                ZipOutputStream(file.outputStream()).use { target ->
                    generateSequence { source.nextEntry }.forEach { entry ->
                        target.putNextEntry(ZipEntry(entry.name))
                        if (entry.name.endsWith(".opf") || entry.name.endsWith(".xhtml")) {
                            val text = source.readBytes().decodeToString()
                                .replace("RQT EPUB local QA", "游戏世界")
                                .replace("Chương Một", "第一章 开始")
                                .replace("Chương Hai", "第二章 欢迎")
                            target.write(text.encodeToByteArray())
                        } else {
                            source.copyTo(target)
                        }
                        target.closeEntry()
                    }
                }
            }
        }
    }

    private fun verifyVietnameseNames() {
        val title = runBlocking { TranslateUtils.translate("游戏世界") }
        val currentChapter = runBlocking { TranslateUtils.translate("第一章 开始", TranslateUtils.Kind.TITLE) }
        val nextChapter = runBlocking { TranslateUtils.translate("第二章 欢迎", TranslateUtils.Kind.TITLE) }
        assertTrue("The fixture must have a Vietnamese book title", title.none { it in '\u3400'..'\u9fff' })
        assertTrue("The fixture must have a Vietnamese chapter title", nextChapter.none { it in '\u3400'..'\u9fff' })
        await("The translated book and chapter titles were missing from the player") {
            node(title) != null && node(currentChapter) != null
        }
        assertNull("The focus mode repeats the original chapter title", node("第一章 开始"))
        capture("vietnamese-names-player")
        assertTrue(click("Mục lục"))
        await("The chapter preview did not open") { node("Tập Một") != null }
        revealInList("Tập Một", nextChapter)
        await("The chapter preview still used the source title") { node(nextChapter) != null }
        assertTargetHeight(nextChapter, 48)
        capture("vietnamese-names-toc")
        assertTrue(click("Bộ đọc"))
        await("Baidu was not localized in the engine list") { node("1. Baidu") != null }
        assertTargetHeight("1. Baidu", 48)
        revealInList("1. Baidu", "2. Giọng đọc Alibaba Cloud")
        await("Alibaba Cloud was not localized in the engine list") { node("2. Giọng đọc Alibaba Cloud") != null }
        capture("vietnamese-names-engines")
        assertTrue(click("Hẹn giờ"))
        val timerOption = UiTranslation.vietnameseString(R.string.timer_m, 30)
        await("The timer buttons did not appear") { node(timerOption) != null }
        assertTargetHeight(timerOption, 48)
        capture("vietnamese-names-timer")
    }

    private fun revealInList(anchor: String, target: String) {
        instrumentation.waitForIdleSync()
        SystemClock.sleep(350)
        val targetNode = node(target)
        if (targetNode != null && targetHeight(targetNode) >= 47.5f) return
        var list = node(anchor)?.parent
        while (list != null && !list.isScrollable) list = list.parent
        list?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
        await("The list did not scroll $target fully into view") {
            node(target)?.let { targetHeight(it) >= 47.5f } == true
        }
    }

    private fun assertTargetHeight(label: String, minimumDp: Int) {
        val density = context.resources.displayMetrics.density
        val minimumPx = (minimumDp * density).roundToInt() - 1
        await("$label did not reach a ${minimumDp}dp touch target") {
            node(label)?.let { targetHeight(it) * density >= minimumPx } == true
        }
    }

    private fun targetHeight(node: AccessibilityNodeInfo): Float {
        val bounds = Rect().also { clickableParent(node).getBoundsInScreen(it) }
        return bounds.height() / context.resources.displayMetrics.density
    }

    private fun node(label: String): AccessibilityNodeInfo? = findNode {
        it.text?.toString().equals(label, ignoreCase = true) ||
            it.contentDescription?.toString().equals(label, ignoreCase = true)
    }

    private fun settingsList(): AccessibilityNodeInfo? = findNode { it.isScrollable }

    private fun findNode(matches: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo? {
        val pending = ArrayDeque<AccessibilityNodeInfo>()
        automation.rootInActiveWindow?.let(pending::add)
        while (pending.isNotEmpty()) {
            val node = pending.removeFirst()
            if (node.isVisibleToUser && matches(node)) return node
            for (index in 0 until node.childCount) node.getChild(index)?.let(pending::add)
        }
        return null
    }

    private fun clickableParent(node: AccessibilityNodeInfo): AccessibilityNodeInfo {
        var nodeOrParent = node
        while (!nodeOrParent.isClickable) nodeOrParent = checkNotNull(nodeOrParent.parent)
        return nodeOrParent
    }

    private fun click(label: String): Boolean {
        val target = node(label) ?: return false
        return clickableParent(target).performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    private fun await(message: String, ready: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + 20_000
        while (SystemClock.uptimeMillis() < deadline) {
            if (ready()) return
            SystemClock.sleep(150)
        }
        fail(message)
    }

    private fun capture(name: String, canvas: Int? = null, label: Pair<Rect, Int>? = null) {
        instrumentation.waitForIdleSync()
        SystemClock.sleep(550)
        val bitmap = checkNotNull(automation.takeScreenshot())
        try {
            if (InstrumentationRegistry.getArguments().getString("captureListenUi") == "true") {
                val dir = File(context.getExternalFilesDir(null), "listen-ui").apply { mkdirs() }
                File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
            canvas?.let {
                assertEquals("Wrong player canvas for $name", it, bitmap.getPixel(bitmap.width / 12, bitmap.height / 3))
            }
            label?.let { (bounds, ink) ->
                val cut = Rect(bounds)
                assertTrue(cut.intersect(0, 0, bitmap.width, bitmap.height))
                val pixels = IntArray(cut.width() * cut.height())
                bitmap.getPixels(pixels, 0, cut.width(), cut.left, cut.top, cut.width(), cut.height())
                assertTrue("The selected tab label should be visible in its accent color", pixels.count { it == ink } > 5)
            }
        } finally {
            bitmap.recycle()
        }
    }
}
