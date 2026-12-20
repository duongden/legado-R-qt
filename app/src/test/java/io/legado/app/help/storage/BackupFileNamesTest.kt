package io.legado.app.help.storage

import org.junit.Assert.*
import org.junit.Test

class BackupFileNamesTest {
    @Test fun acceptsLegacyAndDeviceArchivesOnly() {
        for (name in listOf("backup.zip", "backup2026-12-20.zip", "backup2026-12-20-Phone.ZIP")) {
            assertTrue(name, BackupFileNames.isArchive(name, false))
        }
        for (name in listOf("backup2026-12-20.zip.manifest.json", "backup", "backup.zip.tmp", "book.zip")) {
            assertFalse(name, BackupFileNames.isArchive(name, false))
        }
        assertFalse(BackupFileNames.isArchive("backup.zip", true))
    }
}
