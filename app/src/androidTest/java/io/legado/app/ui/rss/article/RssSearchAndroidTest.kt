package io.legado.app.ui.rss.article

import android.content.Intent
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.appcompat.widget.SearchView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import fi.iki.elonen.NanoHTTPD
import io.legado.app.R
import io.legado.app.data.appDb
import io.legado.app.data.dao.RSS_SEARCH_CACHE_SORT
import io.legado.app.data.entities.RssArticle
import io.legado.app.data.entities.RssSource
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RssSearchAndroidTest {
    @Test fun newQueryReplacesResultsAndOpeningAnArticleUsesSeparateCache() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val server = object : NanoHTTPD("127.0.0.1", 0) {
            override fun serve(session: IHTTPSession): Response {
                val key = session.parameters["q"]?.firstOrNull()
                if (key != "first" && key != "second") {
                    return newFixedLengthResponse(Response.Status.OK, "text/html", "<p>RSS article fixture</p>")
                }
                return newFixedLengthResponse(Response.Status.OK, "application/rss+xml; charset=utf-8", """
                    <rss version="2.0"><channel><title>Test feed</title><item>
                    <title>RSS result $key</title><link>http://127.0.0.1:$listeningPort/item/$key</link>
                    </item></channel></rss>
                """.trimIndent())
            }
        }
        server.start()
        val root = "http://127.0.0.1:${server.listeningPort}"
        val source = RssSource(sourceUrl = "$root/feed", sourceName = "RSS QA", searchUrl = "$root/search?q={{key}}")
        val catalog = RssArticle(link = "$root/item/second", sort = "Catalog", origin = source.sourceUrl, title = "Saved catalog")
        appDb.rssSourceDao.insert(source)
        appDb.rssArticleDao.insert(catalog)
        try {
            val intent = Intent(context, RssSearchActivity::class.java)
                .putExtra("sourceUrl", source.sourceUrl).putExtra("key", "first")
            ActivityScenario.launch<RssSearchActivity>(intent).use { scenario ->
                await("the first search result did not appear") { node("RSS result first") != null }
                scenario.onActivity { it.findViewById<SearchView>(R.id.search_view).setQuery("second", true) }
                await("the second RSS search did not replace the list") {
                    node("RSS result second") != null && node("RSS result first") == null
                }
                assertNull(appDb.rssArticleDao.get(source.sourceUrl, catalog.link, RSS_SEARCH_CACHE_SORT))
                var result: AccessibilityNodeInfo? = node("RSS result second")
                while (result != null && !result.isClickable) result = result.parent
                assertTrue(requireNotNull(result).performAction(AccessibilityNodeInfo.ACTION_CLICK))
                await("opening the search result did not create its isolated cache entry") {
                    appDb.rssArticleDao.get(source.sourceUrl, catalog.link, RSS_SEARCH_CACHE_SORT) != null
                }
                assertEquals("Saved catalog", appDb.rssArticleDao.get(source.sourceUrl, catalog.link, "Catalog")?.title)
                assertNull(appDb.rssArticleDao.get(source.sourceUrl, "$root/item/first", RSS_SEARCH_CACHE_SORT))
            }
        } finally {
            appDb.rssArticleDao.delete(source.sourceUrl)
            appDb.rssReadRecordDao.deleteRecordsByOrigin(source.sourceUrl)
            appDb.rssSourceDao.delete(source.sourceUrl)
            server.stop()
        }
    }

    private fun node(label: String): AccessibilityNodeInfo? {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val root = automation.rootInActiveWindow ?: return null
        val pending = ArrayDeque<AccessibilityNodeInfo>().apply { add(root) }
        while (pending.isNotEmpty()) {
            val element = pending.removeFirst()
            if (element.isVisibleToUser && element.text?.toString() == label) return element
            for (i in 0 until element.childCount) element.getChild(i)?.let(pending::add)
        }
        return null
    }

    private fun await(message: String, ready: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + 25_000
        while (SystemClock.uptimeMillis() < deadline) {
            if (ready()) return
            SystemClock.sleep(150)
        }
        fail(message)
    }
}
