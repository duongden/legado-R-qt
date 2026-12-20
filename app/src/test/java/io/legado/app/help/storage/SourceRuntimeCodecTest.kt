package io.legado.app.help.storage

import android.app.Application
import io.legado.app.data.entities.Cookie
import io.legado.app.help.CacheManager
import io.legado.app.help.config.LocalConfig
import io.legado.app.utils.GSON
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, manifest = Config.NONE)
class SourceRuntimeCodecTest {
    @Before fun setup() { RuntimeEnvironment.getApplication().injectAsAppCtx() }

    @Test fun encryptedRoundTripIncludesCookiesAndRejectsWrongPassword() {
        val oldPassword = LocalConfig.password
        try {
            LocalConfig.password = "fixture-password-a"
            val backup = SourceRuntimeBackup(
                items = listOf(SourceRuntimeBackupItem("bookSource", "https://fixture.invalid", loginHeader = "fixture-token")),
                cookies = listOf(Cookie("fixture.invalid", "session=fixture-cookie")),
                sessionCookies = mapOf("fixture.invalid" to "live=fixture-session"),
                webCookies = mapOf("https://fixture.invalid/login" to "web=fixture-web")
            )
            val encoded = SourceRuntimeCodec.encode(backup, BackupAES())
            assertFalse(encoded.contains("fixture-token"))
            assertFalse(encoded.contains("fixture-cookie"))
            assertEquals(backup, SourceRuntimeCodec.decode(encoded, BackupAES()))
            LocalConfig.password = "fixture-password-b"
            assertThrows(Exception::class.java) { SourceRuntimeCodec.decode(encoded, BackupAES()) }
        } finally { LocalConfig.password = oldPassword }
    }

    @Test fun readsPlainV1BackupWithEmptyNewFields() {
        val result = SourceRuntimeCodec.decode("""{"version":1,"items":[{"sourceType":"bookSource","sourceKey":"fixture"}]}""", BackupAES())
        assertEquals(1, result.version)
        assertTrue(result.cookies.isEmpty())
        assertTrue(result.sessionCookies.isEmpty())
        assertNull(result.items.single().loginHeader)
    }

    @Test fun rejectsMalformedPayloadsBeforeRestore() {
        for (json in listOf(
            "null", "[]", "{broken", """{"version":3}""", """{"items":null}""",
            """{"items":[null]}""", """{"cookies":[{}]}""", """{"sessionCookies":{"url":null}}""",
            """{"items":[{"sourceType":"bookSource","sourceKey":"fixture","sourceValues":null}]}"""
        )) assertThrows("Must reject $json", Exception::class.java) { SourceRuntimeCodec.decode(json, BackupAES()) }
    }

    @Test fun sessionSnapshotDoesNotExportUnrelatedCacheNamespaces() {
        val domain = "fixture-runtime.invalid"
        try {
            CacheManager.putMemory("${domain}_session_cookie", "session=fixture")
            CacheManager.putMemory("fixture-private-cache", "private")
            CacheManager.putMemory("fixture_empty_session_cookie", "")
            val snapshot = CacheManager.sessionCookiesForBackup()
            assertEquals("session=fixture", snapshot[domain])
            assertFalse(GSON.toJson(snapshot).contains("private"))
            assertFalse(snapshot.containsKey("fixture_empty"))
        } finally {
            CacheManager.deleteMemory("${domain}_session_cookie")
            CacheManager.deleteMemory("fixture-private-cache")
            CacheManager.deleteMemory("fixture_empty_session_cookie")
        }
    }
}
