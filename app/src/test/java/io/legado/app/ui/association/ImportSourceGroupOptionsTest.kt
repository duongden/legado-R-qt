package io.legado.app.ui.association

import android.app.Application
import android.content.Context
import io.legado.app.constant.PreferKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [28], manifest = Config.NONE)
class ImportSourceGroupOptionsTest {
    private val preferences = RuntimeEnvironment.getApplication()
        .getSharedPreferences("import-groups-test", Context.MODE_PRIVATE)

    private fun bookOptions() = ImportSourceGroupOptions(
        preferences, PreferKey.bookSourceImportGroup, PreferKey.bookSourceImportAppendGroup
    )

    private fun rssOptions() = ImportSourceGroupOptions(
        preferences, PreferKey.rssSourceImportGroup, PreferKey.rssSourceImportAppendGroup
    )

    @Test fun remembersBookAndRssGroupsIndependently() {
        assertFalse(bookOptions().remember)
        bookOptions().update("  Truyện mới  ", append = true, remember = true)
        rssOptions().update("Tin tức", append = false, remember = true)

        assertEquals("Truyện mới", bookOptions().name)
        assertTrue(bookOptions().append)
        assertEquals("Tin tức", rssOptions().name)
        assertFalse(rssOptions().append)
    }

    @Test fun clearingOrDecliningRememberNeverAffectsTheOtherImportType() {
        bookOptions().update("Truyện", append = true, remember = true)
        rssOptions().update("RSS", append = true, remember = true)
        bookOptions().update(" ", append = true, remember = true)
        assertNull(bookOptions().name)
        assertFalse(bookOptions().append)
        assertEquals("RSS", rssOptions().name)

        val currentRssImport = rssOptions()
        currentRssImport.update("Tạm thời", append = false, remember = false)
        assertEquals("Tạm thời", currentRssImport.name)
        assertNull(rssOptions().name)
    }
}
