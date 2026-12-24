package io.legado.app.lib.webdav

import android.app.Application
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, manifest = Config.NONE)
class WebDavBackupDirectoryTest {
    @Before fun setup() {
        RuntimeEnvironment.getApplication().injectAsAppCtx()
    }

    @Test fun onlySuccessfulCollectionPropertiesCanConfirmDirectory() {
        assertTrue(isWebDavCollection(collection))
        assertTrue(isWebDavCollection(collection.replace("d:", "").replace("xmlns:d", "xmlns")))
        assertFalse(isWebDavCollection(collection.replace("200 OK", "404 Not Found")))
        assertFalse(isWebDavCollection("<html><body>Sign in</body></html>"))
    }

    @Test fun failedAuthAndHtmlResponseNeverCreateDirectory() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setResponseCode(403))
            server.enqueue(MockResponse().setBody("<html>Sign in</html>"))
            val dav = WebDav(server.url("/backup/").toString(), Authorization("fixture", "sample"))
            repeat(2) {
                assertTrue(runCatching { dav.verifyBackupDirectory(createIfMissing = true) }.isFailure)
                assertEquals("PROPFIND", server.takeRequest().method)
            }
            assertEquals(2, server.requestCount)
        }
    }

    @Test fun missingDirectoryRequiresSuccessfulProbeAfterCreation() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setResponseCode(404))
            server.enqueue(MockResponse().setResponseCode(201))
            server.enqueue(MockResponse().setResponseCode(207).setBody(collection))
            val dav = WebDav(server.url("/backup/").toString(), Authorization("fixture", "sample"))
            dav.verifyBackupDirectory(createIfMissing = true)
            assertEquals(listOf("PROPFIND", "MKCOL", "PROPFIND"),
                List(3) { server.takeRequest().method })
        }
    }

    private val collection = """
        <d:multistatus xmlns:d="DAV:"><d:response><d:href>/backup/</d:href>
          <d:propstat><d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop>
            <d:status>HTTP/1.1 200 OK</d:status></d:propstat>
        </d:response></d:multistatus>
    """.trimIndent()
}
