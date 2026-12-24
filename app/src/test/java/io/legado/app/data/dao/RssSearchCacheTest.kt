package io.legado.app.data.dao

import android.app.Application
import androidx.room.Room
import io.legado.app.data.AppDatabase
import io.legado.app.data.entities.RssArticle
import io.legado.app.data.entities.RssReadRecord
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, manifest = Config.NONE)
class RssSearchCacheTest {
    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication().apply { injectAsAppCtx() }, AppDatabase::class.java
        ).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun openingAndClearingSearchDoesNotOverwriteTheCategory() {
        val category = RssArticle(
            origin = "fixture", link = "https://example.invalid/article",
            sort = "搜索", title = "Category", description = "Category body"
        )
        val dao = db.rssArticleDao
        dao.insert(category)
        val result = category.copy(title = "Search result", description = null)

        val opened = dao.cacheOpenedSearchArticle(result)
        assertEquals(RSS_SEARCH_CACHE_SORT, opened.sort)
        dao.insert(opened.copy(description = "Fetched body", variable = """{"chapter":"4"}"""))

        val reopened = dao.cacheOpenedSearchArticle(result)
        assertEquals("Fetched body", reopened.description)
        assertEquals("4", reopened.variableMap["chapter"])
        assertEquals("Category body", dao.getByLink(category.origin, category.link)?.description)

        dao.deleteSearchCache(category.origin)
        assertNull(dao.get(category.origin, category.link, RSS_SEARCH_CACHE_SORT))
        assertEquals("Category", dao.get(category.origin, category.link, category.sort)?.title)
    }

    @Test
    fun searchUsesSameReadHistoryByLinkAsOrdinaryCategories() {
        val dao = db.rssReadRecordDao
        dao.insertRecord(RssReadRecord("read", origin = "other-source"), RssReadRecord("unread", read = false))
        assertEquals(listOf("read"), dao.getReadLinks(listOf("read", "unread", "missing")))
    }
}
