package io.legado.app.help.storage

import android.webkit.CookieManager
import android.os.SystemClock
import androidx.core.content.FileProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.webkit.CookieManagerCompat
import androidx.webkit.WebViewFeature
import fi.iki.elonen.NanoHTTPD
import io.legado.app.constant.AppConst
import io.legado.app.constant.PreferKey
import io.legado.app.data.appDb
import io.legado.app.data.entities.BookSource
import io.legado.app.help.AppCloudStorage
import io.legado.app.help.CacheManager
import io.legado.app.help.config.LocalConfig
import io.legado.app.lib.webdav.Authorization
import io.legado.app.lib.webdav.WebDav
import io.legado.app.utils.getPrefString
import io.legado.app.utils.putPrefString
import kotlinx.coroutines.Dispatchers.Main
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.atomic.AtomicReference
import java.util.zip.ZipFile

@RunWith(AndroidJUnit4::class)
class SourceBackupAndroidTest {
    private fun databaseFixture(firstValue: String, extra: Boolean = false): String =
        """[{"name":"source-signin","version":3,"stores":[
          {"name":"account","keyPath":"id","autoIncrement":false,"indexes":[
            {"name":"byUser","keyPath":"user","unique":true,"multiEntry":false}],"rows":[
            [1,["object",[["id",1],["user","$firstValue"],["expires",["date","1760000000000"]]]]]
            ${if (extra) """,[2,["object",[["id",2],["user","destination"]]]]""" else ""}
          ]},
          {"name":"settings","keyPath":null,"autoIncrement":false,"indexes":[],"rows":[
            ["buffer",["buffer","AQID"]],
            ["typed",["view",["buffer","AQIDBA=="],"Uint8Array",1,2]],
            ["preferences",["map",[["flags",["set",["fixture",["bigint","9007199254740993"]]]]]]]
          ]}
        ]}]"""

    @Test fun indexedDbMergeChecksOriginSchemaAndRollsBackOnConstraintViolation() = runBlocking {
        val origin = "https://source-db-${SystemClock.elapsedRealtime()}.invalid:8443"
        val unrelated = origin.removeSuffix(":8443")
        val approved = setOf(origin)
        val originSnapshot = mapOf(origin to databaseFixture("previous", extra = true))
        SourceWebStorageBackup.restoreIndexedDb(
            approved, originSnapshot + (unrelated to databaseFixture("unrelated"))
        )
        val captured = SourceWebStorageBackup.captureIndexedDb(approved + unrelated)
        assertEquals(approved, captured.keys)
        assertTrue(captured.getValue(origin).contains("1760000000000"))
        assertTrue(captured.getValue(origin).contains("AQID"))
        assertTrue(captured.getValue(origin).contains("\"Uint8Array\",1,2"))
        assertTrue(captured.getValue(origin).contains("9007199254740993"))

        SourceWebStorageBackup.restoreIndexedDb(approved, mapOf(origin to databaseFixture("new-token")))
        val merged = SourceWebStorageBackup.captureIndexedDb(approved).getValue(origin)
        assertTrue(merged.contains("new-token"))
        assertTrue(merged.contains("destination"))
        assertFalse(merged.contains("previous"))
        assertEquals(3, JSONArray(merged).getJSONObject(0).getInt("version"))

        // The unique index rejects replacing row 1 with row 2's user. Neither store may change.
        val invalid = databaseFixture("destination").replace("AQID", "BAUG")
        SourceWebStorageBackup.restoreIndexedDb(approved, mapOf(origin to invalid))
        assertEquals(merged, SourceWebStorageBackup.captureIndexedDb(approved).getValue(origin))

        val differentSchema = databaseFixture("newer").replace("\"version\":3", "\"version\":4")
        SourceWebStorageBackup.restoreIndexedDb(approved, mapOf(origin to differentSchema))
        assertEquals(merged, SourceWebStorageBackup.captureIndexedDb(approved).getValue(origin))
    }

    @Test fun portableSourceWebViewStoragePreservesOriginAndOtherDestinationKeys() = runBlocking {
        val id = SystemClock.elapsedRealtime()
        val origin = "https://source-$id.invalid:8443"
        val loginOrigin = "https://login-$id.invalid"
        val unrelated = "https://source-$id.invalid"
        val source = BookSource(
            bookSourceUrl = "$origin/books",
            bookSourceName = "Storage fixture",
            loginUrl = "$loginOrigin/account"
        )
        val approved = SourceWebStorageBackup.sourceOrigins(listOf(source))
        assertEquals(setOf(origin, loginOrigin), approved)
        val settings = mapOf("fixture" to "Tiếng Việt \"\\", "__proto__" to "ordinary key")
        val snapshot = mapOf(origin to settings, loginOrigin to mapOf("nested" to "fixture"))
        SourceWebStorageBackup.restore(approved, snapshot + (unrelated to mapOf("leaked" to "no")))
        assertEquals(snapshot, SourceWebStorageBackup.capture(approved + unrelated))
        SourceWebStorageBackup.restore(approved, mapOf(origin to mapOf("keep" to "destination")))
        SourceWebStorageBackup.restore(approved, snapshot)
        assertEquals(settings + ("keep" to "destination"), SourceWebStorageBackup.capture(approved)[origin])
    }

    @Test fun sourceSessionMovesBetweenInstallationsUsingAnExternalWebDavServer() = runBlocking {
        val arguments = InstrumentationRegistry.getArguments()
        val phase = arguments.getString("webDavFixturePhase")
        assumeTrue(phase == "upload" || phase == "restore")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val url = "http://127.0.0.1:8766/legado-fixture/"
        val folder = File(context.cacheDir, "cross-device-backup")
        val oldPassword = LocalConfig.password
        val oldLastBackup = LocalConfig.lastBackup
        val oldIgnore = BackupConfig.ignoreConfig.remove("sourceRuntime")
        val settings = mapOf(
            PreferKey.webDavUrl to url,
            PreferKey.cloudStorageType to "webdav",
            PreferKey.webDavDir to "",
            PreferKey.webDavAccount to "fixture",
            PreferKey.webDavPassword to "fixture"
        )
        val previous = settings.keys.associateWith { context.getPrefString(it) }
        val source = BookSource(bookSourceUrl = "https://cross-device-fixture.invalid", bookSourceName = "Cross Device QA", enabled = false)
        try {
            settings.forEach { (key, value) -> context.putPrefString(key, value) }
            LocalConfig.password = "fixture-cross-device"
            if (phase == "upload") {
                appDb.bookSourceDao.insert(source)
                assertTrue(source.putLoginInfo("""{"user":"fixture-cross-device"}"""))
                source.putVariable("fixture-setting")
                source.putLoginHeader("""{"Authorization":"fixture-header"}""")
                SourceWebStorageBackup.restore(
                    setOf(source.bookSourceUrl),
                    mapOf(source.bookSourceUrl to mapOf("preferences" to "fixture-local-setting"))
                )
                SourceWebStorageBackup.restoreIndexedDb(
                    setOf(source.bookSourceUrl), mapOf(source.bookSourceUrl to databaseFixture("fixture-indexed"))
                )
                Backup.backupLocked(context, folder.path, uploadCloud = true)
                assertEquals(1, AppCloudStorage.getBackupNames().size)
            } else {
                assertNull("The receiving installation must start without the fixture source", appDb.bookSourceDao.getBookSource(source.bookSourceUrl))
                val archive = AppCloudStorage.getBackupNames().single()
                AppCloudStorage.restore(archive)
                val restored = requireNotNull(appDb.bookSourceDao.getBookSource(source.bookSourceUrl))
                assertEquals("fixture-cross-device", restored.getLoginInfoMap()["user"])
                assertEquals("fixture-setting", restored.getVariable())
                assertEquals("""{"Authorization":"fixture-header"}""", restored.getLoginHeader())
                assertEquals(
                    mapOf("preferences" to "fixture-local-setting"),
                    SourceWebStorageBackup.capture(setOf(source.bookSourceUrl))[source.bookSourceUrl]
                )
                assertTrue(
                    SourceWebStorageBackup.captureIndexedDb(setOf(source.bookSourceUrl))
                        .getValue(source.bookSourceUrl).contains("fixture-indexed")
                )
            }
        } finally {
            source.removeLoginInfo()
            source.removeLoginHeader()
            source.putVariable(null)
            appDb.bookSourceDao.delete(source.bookSourceUrl)
            previous.forEach { (key, value) -> context.putPrefString(key, value) }
            LocalConfig.password = oldPassword
            LocalConfig.lastBackup = oldLastBackup
            if (oldIgnore != null) BackupConfig.ignoreConfig["sourceRuntime"] = oldIgnore
            folder.deleteRecursively()
        }
    }

    @Test fun sourceSessionSurvivesWebDavTransferAndContentUriRestore() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val folder = File(context.getExternalFilesDir(null), "fixture-backup-transfer").apply { mkdirs() }
        val published = AtomicReference<ByteArray>()
        val server = object : NanoHTTPD("127.0.0.1", 0) {
            override fun serve(session: IHTTPSession): Response {
                when (session.method) {
                    Method.PUT -> {
                        val length = session.headers.getValue("content-length").toInt()
                        val data = ByteArray(length)
                        var offset = 0
                        while (offset < data.size) {
                            val read = session.inputStream.read(data, offset, data.size - offset)
                            if (read <= 0) return newFixedLengthResponse(Response.Status.BAD_REQUEST, "text/plain", "")
                            offset += read
                        }
                        published.set(data)
                        return newFixedLengthResponse(Response.Status.CREATED, "text/plain", "")
                    }
                    Method.GET -> {
                        val data = published.get()
                            ?: return newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain", "")
                        return newFixedLengthResponse(Response.Status.OK, "application/zip", data.inputStream(), data.size.toLong())
                    }
                    else -> return newFixedLengthResponse(Response.Status.METHOD_NOT_ALLOWED, "text/plain", "")
                }
            }
        }
        val oldPassword = LocalConfig.password
        val oldIgnore = BackupConfig.ignoreConfig.remove("sourceRuntime")
        val oldLastBackup = LocalConfig.lastBackup
        val host = "rqt-backup-${SystemClock.uptimeMillis()}.invalid"
        val source = BookSource(bookSourceUrl = "https://$host", bookSourceName = "Backup QA",
            loginUrl = "/account/signin", enabled = false)
        val loginUrl = "${source.bookSourceUrl}${source.loginUrl}"
        val preservesCookieAttributes = WebViewFeature.isFeatureSupported(WebViewFeature.GET_COOKIE_INFO)
        suspend fun setFixtureCookie(attributes: String) = withContext(Main) {
            SourceCookieBackup.setWebCookie(loginUrl, "fixture_web=$attributes") { url, value, done ->
                CookieManager.getInstance().setCookie(url, value, done)
            }
        }
        fun clearSession() {
            source.removeLoginInfo()
            source.removeLoginHeader()
            source.putVariable(null)
            CacheManager.delete("v_${source.getKey()}_qa")
        }
        try {
            server.start()
            LocalConfig.password = "synthetic-backup-test"
            appDb.bookSourceDao.insert(source)
            assertTrue(source.putLoginInfo("""{"user":"fixture"}"""))
            source.putLoginHeader("""{"Authorization":"fixture-session"}""")
            source.putVariable("fixture-setting")
            source.put("qa", "fixture-value")
            setFixtureCookie("fixture-cookie; Path=/account; Secure; SameSite=Strict; Max-Age=3600")
            Backup.backupLocked(context, folder.path, uploadCloud = false)
            val archive = folder.listFiles()!!.single { it.extension == "zip" }
            ZipFile(archive).use { zip ->
                val wire = zip.getInputStream(requireNotNull(zip.getEntry("sourceRuntime.json"))).bufferedReader().use { it.readText() }
                assertFalse(wire.contains("fixture-session"))
                assertFalse(wire.contains("fixture-setting"))
                val backup = SourceRuntimeCodec.decode(wire, BackupAES())
                if (preservesCookieAttributes) {
                    val cookie = backup.webCookieAttributes.getValue(loginUrl).single { it.startsWith("fixture_web=") }
                    assertTrue(cookie.contains("samesite=strict", ignoreCase = true))
                    assertFalse(cookie.contains("httponly", ignoreCase = true))
                } else {
                    assertTrue(backup.webCookies.getValue(loginUrl).contains("fixture_web=fixture-cookie"))
                }
            }
            val remote = WebDav("http://127.0.0.1:${server.listeningPort}/backup.zip", Authorization("fixture", "fixture"))
            remote.upload(archive)
            val received = File(folder, "received.zip")
            remote.downloadTo(received.path, replaceExisting = false)
            assertArrayEquals(archive.readBytes(), received.readBytes())
            clearSession()
            setFixtureCookie("; Path=/account; Secure; Max-Age=0")
            appDb.bookSourceDao.delete(source.bookSourceUrl)
            assertNull(appDb.bookSourceDao.getBookSource(source.bookSourceUrl))
            Restore.restore(context, FileProvider.getUriForFile(context, AppConst.authority, received))
            val restored = requireNotNull(appDb.bookSourceDao.getBookSource(source.bookSourceUrl))
            assertEquals("fixture", restored.getLoginInfoMap()["user"])
            assertEquals("""{"Authorization":"fixture-session"}""", restored.getLoginHeader())
            assertEquals("fixture-setting", restored.getVariable())
            assertEquals("fixture-value", restored.get("qa"))
            withContext(Main) {
                val manager = CookieManager.getInstance()
                assertTrue(manager.getCookie(loginUrl).orEmpty().contains("fixture_web=fixture-cookie"))
                assertFalse(manager.getCookie(source.bookSourceUrl).orEmpty().contains("fixture_web="))
                assertFalse(manager.getCookie("https://sub.$host/account/signin").orEmpty().contains("fixture_web="))
                if (preservesCookieAttributes) {
                    val cookie = CookieManagerCompat.getCookieInfo(manager, loginUrl).single { it.startsWith("fixture_web=") }
                    assertTrue(cookie.contains("samesite=strict", ignoreCase = true))
                    assertTrue(cookie.contains("expires=", ignoreCase = true))
                    assertFalse(cookie.contains("httponly", ignoreCase = true))
                }
            }
        } finally {
            setFixtureCookie("; Path=/account; Secure; Max-Age=0")
            clearSession()
            appDb.bookSourceDao.delete(source.bookSourceUrl)
            LocalConfig.password = oldPassword
            LocalConfig.lastBackup = oldLastBackup
            if (oldIgnore != null) BackupConfig.ignoreConfig["sourceRuntime"] = oldIgnore
            server.stop()
            folder.deleteRecursively()
        }
    }
}
