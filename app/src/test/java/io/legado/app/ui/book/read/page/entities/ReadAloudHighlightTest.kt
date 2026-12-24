package io.legado.app.ui.book.read.page.entities

import android.app.Application
import io.legado.app.data.entities.BookChapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, manifest = Config.NONE)
class ReadAloudHighlightTest {
    @Before fun setUp() {
        RuntimeEnvironment.getApplication().injectAsAppCtx()
    }

    @Test
    fun paragraphSpansBothPagesAndClearsAtNextParagraphAndPause() {
        val chapter = chapterWithSplitParagraph()
        val (first, second) = chapter.pages

        assertTrue(chapter.updateReadAloudHighlight(5))
        assertFalse(first.lines[0].isReadAloud)
        assertTrue(first.lines[1].isReadAloud)
        assertTrue(second.lines[0].isReadAloud)
        assertFalse(second.lines[1].isReadAloud)
        assertFalse(chapter.updateReadAloudHighlight(7))

        assertTrue(chapter.updateReadAloudHighlight(10))
        assertFalse(first.hasReadAloudSpan)
        assertFalse(second.lines[0].isReadAloud)
        assertTrue(second.lines[1].isReadAloud)

        assertTrue(chapter.updateReadAloudHighlight(null))
        assertFalse(second.hasReadAloudSpan)
    }

    @Test
    fun readingByPageDoesNotHighlightAcrossPageBoundary() {
        val chapter = chapterWithSplitParagraph()
        assertTrue(chapter.updateReadAloudHighlight(7, pageSplit = true))
        assertFalse(chapter.pages[0].hasReadAloudSpan)
        assertTrue(chapter.pages[1].lines[0].isReadAloud)
    }

    @Test
    fun titleOnlyChapterIsSpeakableAndDecorativeParagraphsDoNotMakeCues() {
        val chapter = TextChapter(BookChapter(), 0, "Chương Một", 1, false, false, false, null)
        val page = TextPage(index = 0, title = "Chương Một", text = "Chương Một\n— ✦ —").apply {
            addLine(TextLine(text = "Chương Một\n", chapterPosition = 0, paragraphNum = 1,
                isTitle = true, isParagraphEnd = true))
            addLine(TextLine(text = "— ✦ —", chapterPosition = 11, paragraphNum = 2, isParagraphEnd = true))
        }
        @Suppress("UNCHECKED_CAST")
        (chapter.pages as MutableList<TextPage>).add(page)
        chapter.isCompleted = true
        for (pageSplit in listOf(false, true)) {
            val cue = chapter.buildReadAloudCues(pageSplit).single()
            assertEquals("Chương Một", cue.text)
            assertEquals(0, cue.chapterPosition)
        }
    }

    private fun chapterWithSplitParagraph(): TextChapter {
        val chapter = TextChapter(BookChapter(), 0, "", 1, false, false, false, null)
        val first = TextPage(index = 0, title = "", text = "Tiêu\nD").apply {
            addLine(TextLine(text = "Tiêu\n", chapterPosition = 0, paragraphNum = 1,
                isParagraphEnd = true, isHtml = true))
            addLine(TextLine(text = "D", chapterPosition = 5, paragraphNum = 2))
        }
        val second = TextPage(index = 1, title = "", text = "òng\nSau").apply {
            addLine(TextLine(text = "òng", chapterPosition = 6, paragraphNum = 2, isParagraphEnd = true))
            addLine(TextLine(text = "Sau", chapterPosition = 10, paragraphNum = 3, isParagraphEnd = true))
        }
        @Suppress("UNCHECKED_CAST")
        (chapter.pages as MutableList<TextPage>).addAll(listOf(first, second))
        chapter.isCompleted = true
        return chapter
    }
}
