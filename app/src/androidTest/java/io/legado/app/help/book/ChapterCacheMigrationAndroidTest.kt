package io.legado.app.help.book

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import java.io.File
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChapterCacheMigrationAndroidTest {
    @Test fun legacyReadAndChangedTocMigrateActualPayloads() {
        val book = Book(bookUrl = "https://fixture.invalid/" + UUID.randomUUID(), name = "Cache regression", origin = "fixture")
        val old = BookChapter(bookUrl = book.bookUrl, url = "https://fixture.invalid/chapter/1", title = "One", index = 0)
        val dir = BookHelp.getCacheDir(book)
        try {
            dir.mkdirs()
            val legacy = File(dir, old.getFileName())
            legacy.writeText("Original payload")
            assertEquals("Original payload", BookHelp.getContent(book, old))
            assertTrue(File(dir, old.contentCacheFileName()).isFile)
            assertFalse(legacy.exists())
            val fresh = old.copy(url = "https://fixture.invalid/chapter/new", index = 3)
            BookHelp.remapContentCache(book, listOf(old), listOf(fresh))
            assertEquals("Original payload", BookHelp.getContent(book, fresh))
            assertTrue(File(dir, fresh.contentCacheFileName()).isFile)
        } finally { dir.deleteRecursively() }
    }

    @Test fun postVariantsRemainSeparateOnDisk() {
        val book = Book(bookUrl = "https://fixture.invalid/" + UUID.randomUUID(), name = "Cache POST", origin = "fixture")
        val one = BookChapter(bookUrl = book.bookUrl, url = "https://fixture.invalid/api,{\"method\":\"POST\",\"body\":\"id=1\"}", title = "One")
        val two = one.copy(url = "https://fixture.invalid/api,{\"method\":\"POST\",\"body\":\"id=2\"}", title = "Two", index = 1)
        val dir = BookHelp.getCacheDir(book)
        try {
            BookHelp.saveText(book, one, "first")
            BookHelp.saveText(book, two, "second")
            assertEquals("first", BookHelp.getContent(book, one))
            assertEquals("second", BookHelp.getContent(book, two))
        } finally { dir.deleteRecursively() }
    }

    @Test fun sourceSwitchWithSameBookUrlKeepsBothPayloadsIsolated() {
        val original = Book(bookUrl = "https://fixture.invalid/" + UUID.randomUUID(), name = "Same URL", origin = "first")
        val second = original.copy(origin = "second")
        val chapter = BookChapter(bookUrl = original.bookUrl, url = "https://fixture.invalid/chapter/1", title = "One")
        val originalDir = BookHelp.getCacheDir(original)
        val replacementDir = BookHelp.getCacheDir(second)
        try {
            assertNotEquals(originalDir, replacementDir)
            originalDir.mkdirs()
            File(originalDir, chapter.getFileName()).writeText("legacy from first")
            original.migrateTo(second, emptyList())
            assertNull(BookHelp.getContent(second, chapter))
            BookHelp.saveText(second, chapter, "downloaded from second")
            assertEquals("legacy from first", BookHelp.getContent(original.copy(), chapter))
            assertEquals("downloaded from second", BookHelp.getContent(second.copy(), chapter))
        } finally {
            originalDir.deleteRecursively()
            replacementDir.deleteRecursively()
        }
    }

    @Test fun dynamicUrlDoesNotReuseTextAfterBookOrChapterVariablesChange() {
        val book = Book(bookUrl = "https://fixture.invalid/" + UUID.randomUUID(), name = "Dynamic URL", origin = "fixture")
        val chapter = BookChapter(bookUrl = book.bookUrl, url = "https://fixture.invalid/{{chapter.get('id')}}", title = "One")
        val dir = BookHelp.getCacheDir(book)
        try {
            chapter.putVariable("id", "before")
            BookHelp.saveText(book, chapter, "before")
            assertEquals("before", BookHelp.getContent(book, chapter))
            assertNull(BookHelp.getContent(book.copy(variable = """{"variant":"another"}"""), chapter))
            chapter.putVariable("id", "after")
            assertNull(BookHelp.getContent(book, chapter))
            BookHelp.saveText(book, chapter, "after")
            assertEquals("after", BookHelp.getContent(book, chapter.copy()))
        } finally { dir.deleteRecursively() }
    }
}
