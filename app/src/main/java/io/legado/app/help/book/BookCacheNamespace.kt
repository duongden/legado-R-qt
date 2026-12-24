package io.legado.app.help.book

import android.util.AtomicFile
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.utils.MD5Utils
import splitties.init.appCtx
import java.io.File
import java.io.FileNotFoundException

internal object BookCacheNamespace {
    @Synchronized
    fun resolve(book: Book, legacyFolder: String): String {
        val cacheDir = File(BookHelp.cachePath, legacyFolder)
        val sourceId = MD5Utils.md5Encode(book.origin)
        val marker = AtomicFile(File(appCtx.filesDir, "book-cache-owners/$legacyFolder"))
        val owner = try {
            marker.readFully().toString(Charsets.US_ASCII)
        } catch (_: FileNotFoundException) {
            val legacyOrigin = if (cacheDir.isDirectory) {
                CacheManifestHelper.read(File(cacheDir, CacheManifestHelper.MANIFEST_FILE_NAME))
                    ?.takeIf { it.bookUrl == book.bookUrl && it.origin.isNotBlank() }?.origin
                    ?: appDb.bookDao.getBook(book.bookUrl)?.origin
            } else null
            val firstOwner = legacyOrigin?.let(MD5Utils::md5Encode) ?: sourceId
            val stream = runCatching { marker.startWrite() }.getOrNull()
                ?: return "$legacyFolder-$sourceId"
            try {
                stream.write(firstOwner.toByteArray(Charsets.US_ASCII))
                marker.finishWrite(stream)
            } catch (_: java.io.IOException) {
                marker.failWrite(stream)
                return "$legacyFolder-$sourceId"
            }
            firstOwner
        } catch (_: java.io.IOException) {
            return "$legacyFolder-$sourceId"
        }
        return if (owner == sourceId) legacyFolder else "$legacyFolder-$sourceId"
    }
}
