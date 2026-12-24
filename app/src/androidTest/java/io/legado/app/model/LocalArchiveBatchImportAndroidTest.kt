package io.legado.app.model

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.legado.app.data.appDb
import io.legado.app.help.config.AppConfig
import io.legado.app.model.localBook.LocalBook
import io.legado.app.utils.FileDoc
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(AndroidJUnit4::class)
class LocalArchiveBatchImportAndroidTest {
    @Test fun retryReusesCompletedEntriesAndNeverOverwritesAnotherBooksFile() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val root = File(context.cacheDir, "batch-archive-${UUID.randomUUID()}").apply { mkdir() }
        val shelf = File(root, "shelf").apply { mkdir() }
        val previous = AppConfig.defaultBookTreeUri
        AppConfig.defaultBookTreeUri = Uri.fromFile(shelf).toString()
        val imported = mutableSetOf<String>()
        try {
            val alpha = "Chương 1\nNội dung của tệp thứ nhất."
            val beta = "Chương 1\nNội dung của tệp thứ hai."
            val archive = File(root, "reader-fixture.zip")
            writeArchive(archive, "local-a.txt" to alpha, "local-b.txt" to beta)
            val b = File(shelf, "local-b.txt")
            b.writeText("existing unrelated")

            assertThrows(IOException::class.java) {
                LocalBook.importFiles(Uri.fromFile(archive), protectExisting = true)
            }
            val firstUri = FileDoc.fromFile(File(shelf, "local-a.txt")).toString()
            imported += firstUri
            assertEquals("existing unrelated", b.readText())
            assertEquals(alpha, File(shelf, "local-a.txt").readText())

            b.delete()
            val result = LocalBook.importFiles(Uri.fromFile(archive), protectExisting = true)
            imported += result.map { it.bookUrl }
            assertEquals(setOf(firstUri, FileDoc.fromFile(b).toString()), result.map { it.bookUrl }.toSet())
            assertEquals(beta, b.readText())

            val duplicate = File(root, "duplicate-entry.zip")
            writeArchive(duplicate, "first/same.txt" to alpha, "second/same.txt" to beta)
            assertThrows(IOException::class.java) {
                LocalBook.importFiles(Uri.fromFile(duplicate), protectExisting = true)
            }
            assertEquals(setOf("local-a.txt", "local-b.txt"), shelf.list()!!.toSet())
        } finally {
            imported.forEach { uri ->
                appDb.bookChapterDao.delByBook(uri)
                appDb.bookDao.getBook(uri)?.let { appDb.bookDao.delete(it) }
            }
            AppConfig.defaultBookTreeUri = previous
            root.deleteRecursively()
        }
    }

    private fun writeArchive(file: File, vararg items: Pair<String, String>) {
        ZipOutputStream(file.outputStream()).use { output ->
            for ((name, content) in items) {
                output.putNextEntry(ZipEntry(name))
                output.write(content.toByteArray())
                output.closeEntry()
            }
        }
    }
}
