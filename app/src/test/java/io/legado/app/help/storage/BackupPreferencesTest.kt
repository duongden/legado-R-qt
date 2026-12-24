package io.legado.app.help.storage

import android.app.Application
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [28], manifest = Config.NONE)
class BackupPreferencesTest {
    @get:Rule val temp = TemporaryFolder()

    @Test
    fun writesAndReadsAndroidPreferenceTypes() {
        val file = temp.newFile()
        val config = mapOf(
            "theme" to "Nội dung <&>\nXám",
            "textSize" to 18,
            "lastUpdate" to 2_000_000_000_000L,
            "lineHeight" to 1.25f,
            "auto" to false,
            "choices" to setOf("", "Sách & truyện"),
            "empty" to emptySet<String>()
        )

        BackupPreferences.write(file, config)

        assertEquals(config, BackupPreferences.read(file))
    }

    @Test
    fun readsLegacyVideoPreferencesWithAospXmlAttributes() {
        val file = temp.newFile().apply {
            writeText("""
                <?xml version='1.0' encoding='utf-8' standalone='yes' ?>
                <map>
                    <string name="decoder">hardware</string>
                    <int name="cacheSize" value="30" />
                    <boolean name="pip" value="true" />
                </map>
            """.trimIndent())
        }
        assertEquals(
            mapOf("decoder" to "hardware", "cacheSize" to 30, "pip" to true),
            BackupPreferences.read(file)
        )
    }
}
