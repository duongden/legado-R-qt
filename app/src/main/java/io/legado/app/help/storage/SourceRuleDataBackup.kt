package io.legado.app.help.storage

import android.util.AtomicFile
import io.legado.app.utils.MD5Utils
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.security.DigestInputStream
import java.security.DigestOutputStream
import java.security.MessageDigest

internal object SourceRuleDataBackup {
    const val directoryName = "sourceRuleData"
    private const val hash = "[0-9a-f]{32}"
    private val bookPath = Regex("book/$hash/(bookUrl\\.txt|$hash\\.txt|$hash/$hash\\.txt)")
    private val rssPath = Regex("rss/$hash/(origin\\.txt|$hash/(origin\\.txt|$hash\\.txt))")
    private val digestPattern = Regex("[0-9a-f]{64}")

    fun scope(bookUrls: List<String>, rssSources: List<String>): Set<String> =
        bookUrls.mapTo(hashSetOf()) { "book/${MD5Utils.md5Encode(it)}" }.apply {
            rssSources.mapTo(this) { "rss/${MD5Utils.md5Encode(it)}" }
        }

    private fun supported(path: String): Boolean = bookPath.matches(path) || rssPath.matches(path)

    suspend fun export(
        storage: File,
        target: File,
        scope: Set<String>,
        aes: BackupAES
    ): Map<String, String> {
        val index = linkedMapOf<String, String>()
        for (directory in scope) {
            val owner = File(storage, directory)
            for (source in owner.walkTopDown().maxDepth(2)) {
                currentCoroutineContext().ensureActive()
                if (!source.isFile) continue
                val path = source.relativeTo(storage).invariantSeparatorsPath
                if (!supported(path)) continue
                check(source.canonicalPath.startsWith(storage.canonicalPath + File.separator + directory + File.separator))
                val destination = File(target, MD5Utils.md5Encode(path))
                check(target.mkdirs() || target.isDirectory)
                val digest = MessageDigest.getInstance("SHA-256")
                DigestInputStream(source.inputStream(), digest).use { input ->
                    destination.outputStream().use { output -> aes.encrypt(input, output, false) }
                }
                index[path] = digest.hex()
            }
        }
        return index
    }

    suspend fun restore(
        index: Map<String, String>,
        source: File,
        storage: File,
        scope: Set<String>,
        aes: BackupAES
    ) {
        require(index.all { (path, checksum) -> supported(path) && digestPattern.matches(checksum) })
        for ((path, checksum) in index) {
            currentCoroutineContext().ensureActive()
            val owner = path.split('/', limit = 3).take(2).joinToString("/")
            if (owner !in scope) continue
            val encrypted = File(source, MD5Utils.md5Encode(path))
            require(encrypted.isFile)
            val destination = File(storage, path)
            require(destination.canonicalPath.startsWith(storage.canonicalPath + File.separator))
            val atomic = AtomicFile(destination)
            val digest = MessageDigest.getInstance("SHA-256")
            val output = atomic.startWrite()
            try {
                encrypted.inputStream().use { input ->
                    aes.decrypt(input, DigestOutputStream(output, digest), false)
                }
                require(digest.hex() == checksum) { "Invalid rule data backup" }
                atomic.finishWrite(output)
            } catch (error: Throwable) {
                atomic.failWrite(output)
                throw error
            }
        }
    }

    private fun MessageDigest.hex(): String = digest().joinToString("") { "%02x".format(it) }
}
