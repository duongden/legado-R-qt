package io.legado.app.help.storage

import android.app.Application
import io.legado.app.data.entities.Cookie
import io.legado.app.help.CacheManager
import io.legado.app.help.config.LocalConfig
import io.legado.app.utils.GSON
import io.legado.app.utils.MD5Utils
import kotlinx.coroutines.runBlocking
import java.io.File
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, manifest = Config.NONE)
class SourceRuntimeCodecTest {
    @get:Rule val files = TemporaryFolder()

    @Before fun setup() { RuntimeEnvironment.getApplication().injectAsAppCtx() }

    @Test fun encryptedRoundTripIncludesCookiesAndRejectsWrongPassword() {
        val oldPassword = LocalConfig.password
        try {
            LocalConfig.password = "fixture-password-a"
            val backup = SourceRuntimeBackup(
                items = listOf(SourceRuntimeBackupItem("bookSource", "https://fixture.invalid", loginHeader = "fixture-token")),
                cookies = listOf(Cookie("fixture.invalid", "session=fixture-cookie")),
                sessionCookies = mapOf("fixture.invalid" to "live=fixture-session"),
                webCookies = mapOf("https://fixture.invalid/login" to "web=fixture-web"),
                webCookieAttributes = mapOf("https://fixture.invalid/account/signin" to
                    listOf("login=fixture-web; Path=/account; Secure; SameSite=Strict")),
                webLocalStorage = mapOf("https://fixture.invalid:8443" to mapOf(
                    "local" to "fixture-storage"
                )),
                webIndexedDb = mapOf("https://fixture.invalid:8443" to
                    """[{"name":"fixture-indexed","version":3,"stores":[]}]""")
            )
            val encoded = SourceRuntimeCodec.encode(backup, BackupAES())
            assertFalse(encoded.contains("fixture-token"))
            assertFalse(encoded.contains("fixture-cookie"))
            assertFalse(encoded.contains("fixture-storage"))
            assertFalse(encoded.contains("fixture-indexed"))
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
        assertTrue(result.webLocalStorage.isEmpty())
        assertTrue(result.webIndexedDb.isEmpty())
        assertNull(result.items.single().loginHeader)
    }

    @Test fun rejectsMalformedPayloadsBeforeRestore() {
        for (json in listOf(
            "null", "[]", "{broken", """{"version":3}""", """{"items":null}""",
            """{"version":2,"webCookieAttributes":{"https://fixture.invalid":["login=fixture"]}}""",
            """{"version":2,"webLocalStorage":{"https://fixture.invalid":{"key":"value"}}}""",
            """{"version":2,"webIndexedDb":{"https://fixture.invalid":"[]"}}""",
            """{"items":[null]}""", """{"cookies":[{}]}""", """{"sessionCookies":{"url":null}}""",
            """{"items":[{"sourceType":"bookSource","sourceKey":"fixture","sourceValues":null}]}"""
        )) assertThrows("Must reject $json", Exception::class.java) { SourceRuntimeCodec.decode(json, BackupAES()) }
    }

    @Test fun encryptedIndexedDbIndexValidatesOriginAndShape() {
        val aes = BackupAES()
        for ((origin, snapshot) in listOf(
            "https://fixture.invalid/path" to "[]",
            "https://fixture.invalid" to "{\"name\":\"fixture\"}",
            "https://fixture.invalid" to "[{\"stores\":null}]"
        )) {
            val payload = SourceRuntimeCodec.encode(SourceRuntimeBackup(webIndexedDb = mapOf(origin to snapshot)), aes)
            assertThrows(Exception::class.java) { SourceRuntimeCodec.decode(payload, aes) }
        }
    }

    @Test fun managedRuleFilesTravelWithTheEncryptedSourceBackup() = runBlocking {
        val source = files.newFolder()
        val archive = files.newFolder()
        val target = files.newFolder()
        val fixtureBook = "https://fixture.invalid/book"
        val scope = SourceRuleDataBackup.scope(listOf(fixtureBook), emptyList())
        val owner = scope.single()
        val key = MD5Utils.md5Encode("page token")
        val path = "$owner/$key.txt"
        File(source, path).apply { parentFile!!.mkdirs(); writeText("fixture-secret text") }
        File(source, "$owner/unrelated.txt").writeText("ignore")
        val aes = BackupAES()
        val index = SourceRuleDataBackup.export(source, archive, scope, aes)
        assertEquals(setOf(path), index.keys)
        val encrypted = archive.listFiles()!!.single()
        assertFalse(String(encrypted.readBytes()).contains("fixture-secret text"))
        val saved = SourceRuntimeCodec.encode(SourceRuntimeBackup(ruleData = index), aes)
        SourceRuleDataBackup.restore(SourceRuntimeCodec.decode(saved, aes).ruleData, archive, target, scope, aes)
        assertEquals("fixture-secret text", File(target, path).readText())
        File(target, path).writeText("current value")
        encrypted.writeText("corrupt")
        try {
            SourceRuleDataBackup.restore(index, archive, target, scope, aes)
            fail("A corrupted rule payload must be rejected")
        } catch (_: Exception) {
            assertEquals("current value", File(target, path).readText())
        }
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
