package io.legado.app.model.webBook

import android.util.AtomicFile
import androidx.annotation.Keep
import io.legado.app.data.entities.Book
import io.legado.app.utils.GSON
import java.io.File

/** Saves discovery locators, not library items. Only server-generated IDs can resolve them. */
class BridgeBookStore(private val directory: File) {
    @Keep
    private data class Locator(
        val url: String,
        val toc: String,
        val source: String,
        val sourceName: String,
        val title: String,
        val author: String,
        val type: Int,
        val cover: String?,
        val variable: String?,
        val selectedType: Int?
    ) {
        fun toBook() = Book(bookUrl = url, tocUrl = toc, origin = source, originName = sourceName,
            name = title, author = author, type = type, coverUrl = cover, variable = variable)
    }

    internal data class Resolved(val book: Book, val selectedType: Int?)

    @Synchronized
    fun remember(id: String, book: Book, selectedType: Int? = null) {
        val file = file(id)
        if (file.baseFile.isFile) return
        check(directory.isDirectory || directory.mkdirs()) { "Không lưu được mã truyện Bridge." }
        val locator = Locator(book.bookUrl, book.tocUrl, book.origin, book.originName, book.name,
            book.author, book.type, book.coverUrl, book.variable, selectedType)
        val out = file.startWrite()
        try {
            out.write(GSON.toJson(locator).toByteArray(Charsets.UTF_8))
            file.finishWrite(out)
        } catch (e: Exception) {
            file.failWrite(out)
            throw e
        }
    }

    @Synchronized
    internal fun resolve(id: String): Resolved? {
        val file = file(id)
        if (!file.baseFile.isFile) return null
        return GSON.fromJson(file.readFully().toString(Charsets.UTF_8), Locator::class.java)?.let { Resolved(it.toBook(), it.selectedType) }
    }

    private fun file(id: String): AtomicFile {
        require(ID.matches(id)) { "Mã truyện Bridge không hợp lệ." }
        return AtomicFile(File(directory, id))
    }

    private companion object {
        val ID = Regex("[0-9a-f]{64}")
    }
}
