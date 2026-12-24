package io.legado.app.help.storage

import android.app.Application
import android.webkit.CookieManager
import io.legado.app.data.entities.BookSource
import kotlinx.coroutines.*
import okhttp3.HttpUrl.Companion.toHttpUrl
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
class SourceCookieBackupTest {
    @Before fun setup() { RuntimeEnvironment.getApplication().injectAsAppCtx() }

    @Test fun discoversOnlyHttpOriginsAndKeepsLoginPath() {
        val urls = SourceCookieBackup.webUrls(listOf(
            BookSource(bookSourceUrl = "https://source.invalid", loginUrl = "https://login.invalid/account/signin"),
            BookSource(bookSourceUrl = "http://relative.invalid/books/main", loginUrl = "../account/signin"),
            BookSource(bookSourceUrl = "https://script.invalid", loginUrl = "@js: login()"),
            BookSource(bookSourceUrl = "fixture-name", loginUrl = "@js: login()")
        ), listOf("cookie.invalid", "serialized|cookie", "file:///private"))
        assertEquals(setOf("https://source.invalid/", "https://login.invalid/account/signin", "https://cookie.invalid/",
            "http://relative.invalid/books/main", "http://relative.invalid/account/signin", "https://script.invalid/"), urls)
    }

    @Test fun webCookieRestoreNeverWidensDomainOrMakesHttpOnlyTokensVisibleToJs() {
        val cookies = SourceCookieBackup.cookieAssignments("https://source.invalid/account/login", "token=fixture==; pref=dark")
        assertEquals(listOf("token=fixture==; Path=/account/; HttpOnly; Secure", "pref=dark; Path=/account/; HttpOnly; Secure"), cookies)
        assertTrue(cookies.none { it.contains("Domain=") || it.contains("Expires=") })
        assertEquals(emptyList<String>(), SourceCookieBackup.cookieAssignments("file:///private", "token=value"))
    }

    @Test fun restorePreservesCanonicalHostOnlyAndDomainCookieScopes() {
        val url = "https://source.invalid/account/signin".toHttpUrl()
        assertEquals("login=fixture; Path=/account; Secure", SourceCookieBackup.preserveWebCookieHostScope(
            url, "login=fixture; domain=source.invalid; Path=/account; Secure"
        ))
        val domainCookie = "theme=fixture; domain=.source.invalid; Path=/account; Secure"
        assertEquals(domainCookie, SourceCookieBackup.preserveWebCookieHostScope(url, domainCookie))
    }

    @Test fun generatedAssignmentsCanBeReadBackByWebViewCookieManager() {
        val manager = CookieManager.getInstance()
        val url = "https://cookie-fixture.invalid/account/login"
        try {
            SourceCookieBackup.cookieAssignments(url, "token=fixture").forEach { manager.setCookie(url, it) }
            assertTrue(manager.getCookie(url).contains("token=fixture"))
        } finally { manager.removeAllCookies(null) }
    }

    @Test fun rejectedCookieIsReportedAsFailureInsteadOfSilentSuccess() = runBlocking {
        var accepted = false
        SourceCookieBackup.setWebCookie("https://fixture.invalid/", "a=b") { _, _, callback ->
            accepted = true
            callback(true)
        }
        assertTrue(accepted)
        try {
            SourceCookieBackup.setWebCookie("https://fixture.invalid/", "a=b") { _, _, callback -> callback(false) }
            fail("A rejected cookie must fail the restore")
        } catch (_: IllegalStateException) { }
    }

    @Test fun cancellingAPendingCookieWriteDoesNotResumeTheRestoreOnALateCallback() = runBlocking {
        var callback: ((Boolean) -> Unit)? = null
        var continued = false
        val job = launch(start = CoroutineStart.UNDISPATCHED) {
            SourceCookieBackup.setWebCookie("https://fixture.invalid/", "a=b") { _, _, result -> callback = result }
            continued = true
        }
        job.cancelAndJoin()
        callback!!(true)
        assertFalse(continued)
    }
}
