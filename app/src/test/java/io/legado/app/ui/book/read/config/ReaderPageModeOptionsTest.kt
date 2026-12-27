package io.legado.app.ui.book.read.config

import io.legado.app.R
import io.legado.app.constant.PageAnim
import org.junit.Assert.assertEquals
import org.junit.Test

class ReaderPageModeOptionsTest {

    @Test
    fun nativeReaderOffersVerticalScrollBeforeItsHorizontalEffects() {
        val options = ReaderPageModeOptions.options(direct = false, followLabel = null)

        assertEquals(listOf(3, 1, 0, 5, 2, 4), options.map { it.animation })
        assertEquals(R.string.reader_page_mode_vertical, options.first().label)
    }

    @Test
    fun directReaderAddsItsOwnEffectsAfterTheSharedOptions() {
        val native = ReaderPageModeOptions.options(direct = false, followLabel = null)
        val direct = ReaderPageModeOptions.options(direct = true, followLabel = null)

        assertEquals(native, direct.take(native.size))
        assertEquals(listOf(6, 7), direct.drop(native.size).map { it.animation })
    }

    @Test
    fun inheritedSelectionKeepsItsScopeAndNeverMapsToNoEffect() {
        val book = ReaderPageModeOptions.options(false, R.string.reader_page_mode_follow_global)
        val template = ReaderPageModeOptions.options(true, R.string.reader_page_mode_follow_reader)

        assertEquals(ReaderPageModeOptions.Option(null, R.string.reader_page_mode_follow_global), book.first())
        assertEquals(ReaderPageModeOptions.Option(null, R.string.reader_page_mode_follow_reader), template.first())
        assertEquals(
            ReaderPageModeOptions.Option(PageAnim.noAnim, R.string.reader_page_mode_no_effect),
            template.single { it.animation == PageAnim.noAnim }
        )
    }
}
