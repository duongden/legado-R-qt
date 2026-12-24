package io.legado.app.help.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.util.concurrent.CancellationException

class BackupDestinationTest {
    @get:Rule val temp = TemporaryFolder()

    @Test
    fun cancelledFileCopyPreservesExistingBackup() {
        val archive = temp.newFile().apply { writeText("next backup") }
        val directory = temp.newFolder()
        val previous = File(directory, "backup.zip").apply { writeText("previous backup") }

        assertThrows(CancellationException::class.java) {
            publishBackupFile(archive, directory, previous.name) { throw CancellationException() }
        }
        assertEquals("previous backup", previous.readText())
        assertEquals(listOf(previous.name), directory.list()!!.toList())

        publishBackupFile(archive, directory, previous.name) {}
        assertEquals("next backup", previous.readText())
        assertEquals(listOf(previous.name), directory.list()!!.toList())
    }

    @Test
    fun failedPromotionRestoresNameWhenProviderSupportsRename() {
        val provider = Provider(canRename = true, failPromotion = true)
        assertThrows(IllegalStateException::class.java) { provider.publish() }
        assertEquals(mapOf("backup.zip" to "old"), provider.files())
    }

    @Test
    fun failedOverwriteRollsBackOnProviderWithoutRename() {
        val provider = Provider(canRename = false, failedWritesToTarget = 1)
        assertThrows(IOException::class.java) { provider.publish() }
        assertEquals(mapOf("backup.zip" to "old"), provider.files())
    }

    @Test
    fun failedRollbackLeavesRecoverableArchiveWithUniqueName() {
        val provider = Provider(canRename = false, failedWritesToTarget = 2)
        assertThrows(IOException::class.java) { provider.publish() }
        val originals = provider.files().filterKeys { it.startsWith("backup-recovery-") }
        assertEquals(listOf("old"), originals.values.toList())
    }

    @Test
    fun bothProviderTypesCanPublishAndDiscardRollback() {
        listOf(false, true).forEach { canRename ->
            val provider = Provider(canRename)
            provider.publish()
            assertEquals(mapOf("backup.zip" to "new"), provider.files())
        }
    }

    private class Provider(
        private val canRename: Boolean,
        private val failPromotion: Boolean = false,
        private var failedWritesToTarget: Int = 0
    ) {
        private data class Document(var name: String, var bytes: String = "")

        private val previous = Document("backup.zip", "old")
        private val documents = mutableListOf(previous)

        fun files() = documents.associate { it.name to it.bytes }

        fun publish() = publishBackupDocument(
            name = "backup.zip",
            previous = previous,
            create = { name -> Document(name).also { documents.add(it) } },
            write = { target, source, checkActive ->
                if (target === previous && failedWritesToTarget > 0) {
                    failedWritesToTarget--
                    target.bytes = "partial"
                    throw IOException("simulated interrupted write")
                }
                target.bytes = source?.bytes ?: "new"
                checkActive()
            },
            rename = { document, name ->
                val refused = failPromotion && document !== previous && name == "backup.zip"
                (canRename && !refused).also { if (it) document.name = name }
            },
            delete = { documents.remove(it) },
            checkActive = {}
        )
    }
}
