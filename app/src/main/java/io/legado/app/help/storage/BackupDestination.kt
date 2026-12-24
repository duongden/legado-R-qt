package io.legado.app.help.storage

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.CRC32
import java.util.zip.CheckedInputStream

internal fun publishBackupFile(
    archive: File,
    directory: File,
    name: String,
    checkActive: () -> Unit
) {
    check(directory.isDirectory || directory.mkdirs()) { "Cannot create backup directory" }
    val pending = File.createTempFile(".backup-", ".pending", directory)
    try {
        copyAndVerifyBackup(
            archive::inputStream,
            { write -> pending.outputStream().use { write(it); it.fd.sync() } },
            pending::inputStream,
            checkActive
        )
        // On Android both paths are in the same directory, so rename replaces atomically.
        check(pending.renameTo(File(directory, name))) { "Cannot replace backup file" }
    } finally {
        pending.delete()
    }
}

/** Publish through SAF while keeping the previous archive recoverable throughout. */
internal fun <T : Any> publishBackupDocument(
    name: String,
    previous: T?,
    create: (String) -> T,
    write: (target: T, source: T?, checkActive: () -> Unit) -> Unit,
    rename: (T, String) -> Boolean,
    delete: (T) -> Unit,
    checkActive: () -> Unit
) {
    fun createVerified(fileName: String, source: T? = null): T {
        val document = create(fileName)
        try {
            write(document, source, checkActive)
            checkActive()
            return document
        } catch (error: Exception) {
            delete(document)
            throw error
        }
    }

    val token = UUID.randomUUID()
    val pending = createVerified("pending-$token.zip")
    val recoveryName = "backup-recovery-$token.zip"
    var published = false
    try {
        if (previous == null) {
            published = rename(pending, name)
            if (!published) createVerified(name, pending)
            return
        }
        val renamed = rename(previous, recoveryName)
        val recovery = if (renamed) previous else createVerified(recoveryName, previous)
        try {
            if (renamed) {
                checkActive()
                check(rename(pending, name)) { "Cannot publish staged backup" }
                published = true
            } else {
                write(previous, pending, checkActive)
            }
        } catch (error: Exception) {
            try {
                if (renamed) {
                    check(rename(recovery, name)) { "Cannot rename recovery backup" }
                } else {
                    // Cancellation must not interrupt recovery of an overwritten document.
                    write(previous, recovery) {}
                    delete(recovery)
                }
            } catch (rollbackError: Exception) {
                error.addSuppressed(rollbackError)
                if (error is java.util.concurrent.CancellationException) throw error
                throw IOException("Cannot replace backup. Previous archive: $recoveryName", error)
            }
            throw error
        }
        delete(recovery)
    } finally {
        if (!published) delete(pending)
    }
}

internal fun copyAndVerifyBackup(
    source: () -> InputStream,
    output: ((OutputStream) -> Unit) -> Unit,
    stored: () -> InputStream,
    checkActive: () -> Unit
) {
    fun read(input: InputStream, target: OutputStream? = null): Pair<Long, Long> {
        val crc = CRC32()
        return CheckedInputStream(input, crc).use { stream ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var total = 0L
            while (true) {
                checkActive()
                val count = stream.read(buffer)
                if (count < 0) break
                target?.write(buffer, 0, count)
                total += count
            }
            total to crc.value
        }
    }

    lateinit var expected: Pair<Long, Long>
    output { expected = read(source(), it) }
    check(expected.first > 0 && read(stored()) == expected) { "Backup copy is incomplete" }
    checkActive()
}
