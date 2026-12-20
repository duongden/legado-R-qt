package io.legado.app.help.storage

import android.app.Application
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, manifest = Config.NONE)
class RestoreReadStyleTest {
    @get:Rule val temporary = TemporaryFolder()
    @Before fun setup() { RuntimeEnvironment.getApplication().injectAsAppCtx() }

    @Test fun invalidStyleBackupsNeverOverwriteCurrentFile() {
        val source = temporary.newFile("source.json")
        val target = temporary.newFile("current.json").apply { writeText("current styles") }
        for (json in listOf("[]", "null", "[null]", "{broken")) {
            source.writeText(json)
            assertFalse(Restore.restoreReadStyleFile(source, target, shared = false))
            assertEquals("current styles", target.readText())
        }
    }

    @Test fun validLegacyAndSharedFilesAreRestoredWithoutChangingTheArchive() {
        val source = temporary.newFile("source.json")
        val target = temporary.newFile("current.json")
        for ((json, shared) in listOf("[{\"textSize\":28}]" to false, "{\"name\":\"Legacy\",\"textFont\":null}" to true)) {
            source.writeText(json)
            assertTrue(Restore.restoreReadStyleFile(source, target, shared))
            assertEquals(json, target.readText())
            assertEquals(json, source.readText())
        }
    }
}
