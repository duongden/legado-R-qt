package io.legado.app.help.storage

import android.webkit.CookieManager
import io.legado.app.data.appDb
import io.legado.app.data.dao.CookieDao
import io.legado.app.data.entities.BaseSource
import io.legado.app.help.CacheManager
import io.legado.app.help.http.CookieStore
import kotlinx.coroutines.Dispatchers.Main
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import kotlin.coroutines.resume

internal object SourceCookieBackup {
    internal suspend fun setWebCookie(
        url: String,
        cookie: String,
        setter: (String, String, (Boolean) -> Unit) -> Unit
    ) {
        val accepted = suspendCancellableCoroutine<Boolean> { continuation ->
            setter(url, cookie) {
                if (continuation.isActive) continuation.resume(it)
            }
        }
        check(accepted) { "WebView rejected a restored cookie" }
    }

    internal fun cookieAssignments(rawUrl: String, header: String): List<String> {
        val url = rawUrl.toHttpUrlOrNull() ?: return emptyList()
        val path = url.encodedPath.substringBeforeLast('/', "") + "/"
        val secure = if (url.isHttps) "; Secure" else ""
        // getCookie() does not reveal HttpOnly. Restore conservatively so an HttpOnly session
        // is never silently made readable to page JavaScript on the destination device.
        return CookieStore.cookieToMap(header).map { (name, value) ->
            "$name=$value; Path=$path; HttpOnly$secure"
        }
    }

    fun webUrls(sources: List<BaseSource>, domains: List<String>): Set<String> = buildSet {
        sources.forEach { source ->
            listOfNotNull(source.getKey(), source.loginUrl).forEach { url ->
                url.toHttpUrlOrNull()?.let { add(it.toString()) }
            }
        }
        domains.forEach { domain ->
            // These are domain keys from CookieStore, not arbitrary cookie-jar serialized entries.
            if ('/' !in domain && '|' !in domain && domain.isNotBlank()) {
                "https://$domain/".toHttpUrlOrNull()?.let { add(it.toString()) }
            }
        }
    }

    suspend fun captureWebCookies(urls: Set<String>): Map<String, String> = withContext(Main) {
        if (urls.isEmpty()) return@withContext emptyMap()
        val manager = CookieManager.getInstance()
        urls.mapNotNull { url -> manager.getCookie(url)?.takeIf { it.isNotBlank() }?.let { url to it } }.toMap()
    }

    internal fun restoreStoredCookies(backup: SourceRuntimeBackup, cookieDao: CookieDao) {
        // Preserve unrelated cookies. Invalidate the read-through cache for each replaced DB row.
        backup.cookies.forEach { cookie ->
            cookieDao.insert(cookie)
            CacheManager.deleteMemory("${cookie.url}_cookie")
        }
        backup.sessionCookies.forEach { (domain, cookie) ->
            CacheManager.putMemory("${domain}_session_cookie", cookie)
        }
    }

    suspend fun restore(backup: SourceRuntimeBackup) {
        restoreStoredCookies(backup, appDb.cookieDao)
        if (backup.webCookies.isEmpty()) return
        withContext(Main) {
            val completed = withTimeoutOrNull(30_000) {
                val manager = CookieManager.getInstance()
                backup.webCookies.forEach { (rawUrl, header) ->
                    val url = rawUrl.toHttpUrlOrNull() ?: return@forEach
                    // Android exposes a Cookie request header, not the original Set-Cookie attributes.
                    // Keep host scope, original URL path and session lifetime; never widen to Domain=.
                    cookieAssignments(rawUrl, header).forEach { cookie ->
                        setWebCookie(url.toString(), cookie) { target, value, callback ->
                            manager.setCookie(target, value) { callback(it) }
                        }
                    }
                }
                manager.flush()
                true
            }
            check(completed == true) { "WebView cookie restore timed out" }
        }
    }
}
