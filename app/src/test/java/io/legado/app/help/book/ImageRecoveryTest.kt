package io.legado.app.help.book

import android.app.Application
import android.graphics.Bitmap
import com.bumptech.glide.Priority
import com.bumptech.glide.load.Options
import com.bumptech.glide.load.data.DataFetcher
import com.bumptech.glide.load.model.GlideUrl
import io.legado.app.constant.BookType
import io.legado.app.data.entities.Book
import io.legado.app.help.glide.OkHttpStreamFetcher
import io.legado.app.model.ImageProvider
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.withTimeout
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.rules.TemporaryFolder
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import splitties.init.injectAsAppCtx
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [28], application = Application::class, manifest = Config.NONE)
class ImageRecoveryTest {
    @get:Rule val temp = TemporaryFolder()
    @Before fun setup() { RuntimeEnvironment.getApplication().injectAsAppCtx() }

    @Test fun readerCachesDifferentRequestedRasterSizesSeparately() {
        val image = temp.newFile("raster.png")
        val source = Bitmap.createBitmap(256, 128, Bitmap.Config.ARGB_8888)
        try {
            image.outputStream().use { source.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val book = Book(bookUrl = "fixture-raster-variants")
            val small = ImageProvider.getImage(book, image.absolutePath, 64, null)
            val large = ImageProvider.getImage(book, image.absolutePath, 256, null)
            assertEquals(64, small.width)
            assertEquals(32, small.height)
            assertEquals(256, large.width)
            assertEquals(128, large.height)
        } finally {
            source.recycle()
            ImageProvider.clear()
        }
    }

    private fun png(): ByteArray = ByteArrayOutputStream().use { out ->
        val bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
        try { bitmap.compress(Bitmap.CompressFormat.PNG, 100, out); out.toByteArray() }
        finally { bitmap.recycle() }
    }
    @Test fun oldInvalidMangaCacheIsRemovedButValidImagesAndTextPolicyRemain() {
        val book = Book(bookUrl = "fixture-image-recovery", name = "fixture-image-recovery", type = BookType.image)
        val url = "https://example.invalid/recovery.png"
        val file = BookHelp.getImage(book, url)
        try {
            BookHelp.writeImage(book, url, "<Error>unavailable</Error>".toByteArray())
            assertFalse(BookHelp.isImageExist(book, url))
            assertFalse(file.exists())
            BookHelp.writeImage(book, url, png())
            assertTrue(BookHelp.isImageExist(book, url))
            BookHelp.writeImage(book, url, "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"2\" height=\"2\"></svg>".toByteArray())
            assertTrue(BookHelp.isImageExist(book, url))
            book.type = BookType.text
            BookHelp.writeImage(book, url, "legacy-placeholder".toByteArray())
            assertTrue(BookHelp.isImageExist(book, url))
        } finally { file.delete() }
    }
    @Test fun invalidDownloadDoesNotPoisonMangaCacheAndSameUrlCanRecover() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody("<Error>temporary failure</Error>"))
            server.enqueue(MockResponse().setBody(okio.Buffer().write(png())))
            val book = Book(bookUrl = "fixture-download-recovery", name = "fixture-download-recovery", type = BookType.image)
            val url = server.url("/image.png").toString()
            val file = BookHelp.getImage(book, url)
            try {
                BookHelp.saveImage(null, book, url)
                assertFalse(file.exists())
                BookHelp.saveImage(null, book, url)
                assertTrue(BookHelp.isImageExist(book, url))
                assertEquals(2, server.requestCount)
            } finally { file.delete() }
        }
    }
    @Test fun concurrentRequestsForTheSameMangaImageOnlyDownloadOnce() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody(okio.Buffer().write(png())).setBodyDelay(100, TimeUnit.MILLISECONDS))
            val book = Book(bookUrl = "fixture-shared-download", name = "fixture-shared-download", type = BookType.image)
            val url = server.url("/shared.png").toString()
            val file = BookHelp.getImage(book, url)
            try {
                withTimeout(10_000) {
                    (1..12).map { launch(Dispatchers.Default) { BookHelp.saveImage(null, book, url) } }.joinAll()
                }
                assertTrue(BookHelp.isImageExist(book, url))
                assertEquals(1, server.requestCount)
            } finally { file.delete() }
        }
    }
    @Test fun coverCanRetryTheSameUrlAfterHttp503() {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setResponseCode(503))
            server.enqueue(MockResponse().setBody("recovered"))
            val url = server.url("/cover.png").toString()
            fun fetch(): Pair<String?, Exception?> {
                val ready = CountDownLatch(1)
                var body: String? = null
                var error: Exception? = null
                val fetcher = OkHttpStreamFetcher(GlideUrl(url), Options())
                try {
                    fetcher.loadData(Priority.NORMAL, object : DataFetcher.DataCallback<InputStream> {
                        override fun onDataReady(data: InputStream?) {
                            body = data?.bufferedReader()?.readText(); ready.countDown()
                        }
                        override fun onLoadFailed(e: Exception) { error = e; ready.countDown() }
                    })
                    assertTrue("HTTP callback timed out", ready.await(10, TimeUnit.SECONDS))
                    return body to error
                } finally { fetcher.cleanup() }
            }
            assertNotNull(fetch().second)
            val recovered = fetch()
            assertNull(recovered.second)
            assertEquals("recovered", recovered.first)
            assertEquals(2, server.requestCount)
        }
    }
}
