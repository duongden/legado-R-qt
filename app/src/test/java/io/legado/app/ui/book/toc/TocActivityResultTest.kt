package io.legado.app.ui.book.toc

import android.app.Activity
import android.app.Application
import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, manifest = Config.NONE)
class TocActivityResultTest {

    private val contract = TocActivityResult()

    @Test
    fun `page zero remains a bookmark location`() {
        val intent = Intent()
            .putExtra("index", 7)
            .putExtra("chapterPos", 0)
            .putExtra(TocActivityResult.EXTRA_FROM_BOOKMARK, true)

        val result = requireNotNull(contract.parseResult(Activity.RESULT_OK, intent))

        assertEquals(7, result[0])
        assertEquals(0, result[1])
        assertEquals(true, result[7])
    }

    @Test
    fun `chapter anchors keep their position in the result contract`() {
        val intent = Intent()
            .putExtra("chapterUrl", "chapter.xhtml#section1")
            .putExtra("chapterStartFragmentId", "section1")

        val result = requireNotNull(contract.parseResult(Activity.RESULT_OK, intent))

        assertEquals("chapter.xhtml#section1", result[5])
        assertEquals("section1", result[6])
        assertEquals(false, result[7])
    }
}
