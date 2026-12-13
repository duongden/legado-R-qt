package io.legado.app.model

import android.util.AtomicFile
import android.util.LruCache
import io.legado.app.data.entities.Book
import splitties.init.appCtx
import java.io.File
import java.security.MessageDigest

internal object BookNamesStore {
    data class Snapshot(val names: Map<String, String>, val trie: BookNamesDictionary?, val revision: String)
    private val empty = Snapshot(emptyMap(), null, "-")
    private val cache = LruCache<String, Snapshot>(4)
    fun id(book: Book): String = digest(book.origin + '\u0000' + book.bookUrl)
    private fun digest(data: String) = MessageDigest.getInstance("SHA-256")
        .digest(data.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    private fun file(id: String): AtomicFile {
        require(id.length == 64 && id.all { it in '0'..'9' || it in 'a'..'f' })
        return AtomicFile(File(appCtx.filesDir, "book-names/$id.txt"))
    }

    @Synchronized
    fun snapshot(id: String): Snapshot {
        cache.get(id)?.let { return it }
        val file = file(id)
        val result = if (!file.baseFile.isFile) empty else file.openRead().use {
            snapshotFrom(BookNamesImport.read(it).entries)
        }
        cache.put(id, result)
        return result
    }

    @Synchronized
    fun revision(id: String): String {
        val file = file(id).baseFile
        return cache.get(id)?.revision ?: "${file.lastModified()}:${file.length()}"
    }

    @Synchronized
    fun save(id: String, entries: Map<String, String>) {
        val file = file(id)
        val text = BookNamesImport.asText(entries)
        require(text.toByteArray(Charsets.UTF_8).size <= BookNamesImport.MAX_BYTES)
        val updated = snapshotFrom(entries)
        if (entries.isEmpty()) {
            file.delete()
            check(!file.baseFile.exists())
        } else {
            val parent = requireNotNull(file.baseFile.parentFile)
            check(parent.isDirectory || parent.mkdirs())
            val stream = file.startWrite()
            try {
                stream.write(text.toByteArray(Charsets.UTF_8))
                file.finishWrite(stream)
            } catch (e: Exception) {
                file.failWrite(stream)
                throw e
            }
        }
        cache.put(id, updated)
    }

    @Synchronized
    fun apply(id: String, imported: BookNamesImport.Parsed, action: BookNamesImport.Action) =
        save(id, BookNamesImport.apply(snapshot(id).names, imported, action))

    @Synchronized
    fun copyTo(old: Book, new: Book) {
        val from = id(old)
        val to = id(new)
        if (from == to || !file(from).baseFile.exists() || file(to).baseFile.exists()) return
        save(to, snapshot(from).names)
    }

    private fun snapshotFrom(entries: Map<String, String>): Snapshot {
        if (entries.isEmpty()) return empty
        val trie = BookNamesDictionary(entries)
        return Snapshot(entries.toMap(), trie, digest(BookNamesImport.asText(entries)))
    }
}
