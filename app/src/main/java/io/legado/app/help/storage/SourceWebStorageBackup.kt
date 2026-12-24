package io.legado.app.help.storage

import android.annotation.SuppressLint
import android.webkit.WebView
import android.webkit.WebViewClient
import io.legado.app.constant.AppLog
import io.legado.app.data.entities.BaseSource
import io.legado.app.utils.GSON
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Dispatchers.Main
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONArray
import org.json.JSONObject
import splitties.init.appCtx
import java.io.IOException
import kotlin.coroutines.resume

internal object SourceWebStorageBackup {
    const val maxSnapshotChars = 4 * 1024 * 1024
    const val maxIndexedDbChars = 2 * 1024 * 1024
    private const val document = "<!doctype html><meta charset=utf-8>"

    fun sourceOrigins(sources: List<BaseSource>): Set<String> =
        SourceCookieBackup.webUrls(sources, emptyList()).mapNotNullTo(linkedSetOf(), ::originOf)

    fun originOf(value: String): String? {
        val url = value.toHttpUrlOrNull() ?: return null
        if (url.username.isNotEmpty() || url.password.isNotEmpty()) return null
        return url.newBuilder().encodedPath("/").query(null).fragment(null).build()
            .toString().removeSuffix("/")
    }

    suspend fun capture(origins: Set<String>): Map<String, Map<String, String>> {
        val result = linkedMapOf<String, Map<String, String>>()
        var remaining = maxSnapshotChars
        visit(origins) { webView, origin ->
            val raw = webView.evaluate(
                """
                (function() {
                    if (location.origin !== ${JSONObject.quote(origin)}) return null;
                    var storage = localStorage, values = Object.create(null), budget = $remaining;
                    for (var i = 0; i < storage.length; i++) {
                        var key = storage.key(i), value = storage.getItem(key);
                        if (value === null) continue;
                        budget -= key.length + value.length + 8;
                        if (budget < 0) return null;
                        values[key] = value;
                    }
                    return JSON.stringify(values);
                })();
                """.trimIndent()
            )
            if (raw == null || raw == "null") return@visit false
            val json = JSONArray("[$raw]").getString(0)
            if (json.length + origin.length > remaining) return@visit false
            val values = JSONObject(json)
            if (values.length() != 0) {
                val entries = values.keys().asSequence().associateWith(values::getString)
                result[origin] = entries
                remaining -= json.length + origin.length
            }
            true
        }
        return result
    }

    suspend fun restore(origins: Set<String>, values: Map<String, Map<String, String>>) {
        visit(origins.intersect(values.keys)) { webView, origin ->
            // Quote the entire object as a string and parse in JS. Keys such as "__proto__"
            // are ordinary Storage keys and values must never become executable code.
            val payload = JSONObject.quote(GSON.toJson(values.getValue(origin)))
            webView.evaluate(
                """
                (function() {
                    if (location.origin !== ${JSONObject.quote(origin)}) return false;
                    var storage = localStorage, values = JSON.parse($payload), changed = [];
                    try {
                        Object.keys(values).forEach(function(key) {
                            var previous = storage.getItem(key);
                            storage.setItem(key, values[key]);
                            changed.push([key, previous]);
                        });
                        return true;
                    } catch (e) {
                        for (var i = changed.length - 1; i >= 0; i--) {
                            var entry = changed[i];
                            if (entry[1] === null) storage.removeItem(entry[0]);
                            else storage.setItem(entry[0], entry[1]);
                        }
                        return false;
                    }
                })();
                """.trimIndent()
            ) == "true"
        }
    }

    suspend fun captureIndexedDb(origins: Set<String>): Map<String, String> {
        val databases = linkedMapOf<String, String>()
        var remaining = maxIndexedDbChars
        indexedDbVisit(origins) { view, origin ->
            val result = view.transferIndexedDb(origin, remaining, null) ?: return@indexedDbVisit false
            val snapshot = result.getJSONArray("databases")
            if (snapshot.length() > 0) {
                val text = snapshot.toString()
                if (text.length + origin.length > remaining) return@indexedDbVisit false
                databases[origin] = text
                remaining -= text.length + origin.length
            }
            !result.getBoolean("partial")
        }
        return databases
    }

    suspend fun restoreIndexedDb(origins: Set<String>, databases: Map<String, String>) {
        indexedDbVisit(origins.intersect(databases.keys)) { view, origin ->
            view.transferIndexedDb(origin, maxIndexedDbChars, databases.getValue(origin))
                ?.getBoolean("partial") == false
        }
    }

    private suspend fun indexedDbVisit(
        origins: Set<String>,
        action: suspend (WebView, String) -> Boolean
    ) {
        if (origins.isEmpty()) return
        val script = try {
            withContext(IO) {
                appCtx.assets.open("source-indexeddb-backup.js").bufferedReader().use { it.readText() }
            }
        } catch (_: IOException) {
            AppLog.put("Source IndexedDB transfer script unavailable")
            return
        }
        visit(origins, originTimeout = 6_000) { view, origin ->
            view.evaluate("$script\n typeof window.legadoIndexedDbTransfer === 'function';") == "true" &&
                action(view, origin)
        }
    }

    private suspend fun WebView.transferIndexedDb(
        origin: String,
        limit: Int,
        snapshot: String?
    ): JSONObject? {
        val payload = snapshot?.let { "JSON.parse(${JSONObject.quote(it)})" } ?: "null"
        evaluate(
            """
            window.legadoBackupResult = null;
            window.legadoIndexedDbTransfer(${JSONObject.quote(origin)}, $limit, $payload).then(
                result => { window.legadoBackupResult = JSON.stringify(result); },
                () => { window.legadoBackupResult = false; }
            );
            void 0;
            """.trimIndent()
        )
        while (true) {
            when (val raw = evaluate("window.legadoBackupResult")) {
                null, "false" -> return null
                "null" -> delay(40)
                else -> return JSONObject(JSONArray("[$raw]").getString(0))
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun visit(
        origins: Set<String>,
        originTimeout: Long = 2_000,
        action: suspend (WebView, String) -> Boolean
    ) {
        if (origins.isEmpty()) return
        var failed = 0
        val completed = try {
            withTimeoutOrNull(60_000) {
                withContext(Main) {
                    val webView = WebView(appCtx)
                    try {
                        webView.settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            blockNetworkLoads = true
                            allowFileAccess = false
                            allowContentAccess = false
                        }
                        for ((index, origin) in origins.withIndex()) {
                            val success = try {
                                // The first navigation can also have to create the WebView renderer.
                                val timeout = if (index == 0) 16_000L else originTimeout
                                withTimeoutOrNull(timeout) {
                                    webView.openOrigin(origin)
                                    action(webView, origin)
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                false
                            }
                            if (success != true) failed++
                        }
                    } finally {
                        webView.stopLoading()
                        webView.destroy()
                    }
                }
                true
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
        if (completed != true || failed > 0) {
            AppLog.put("Some source WebView settings could not be transferred")
        }
    }

    private suspend fun WebView.openOrigin(origin: String) = suspendCancellableCoroutine { continuation ->
        // No remote page is loaded. The blank document uses the origin already used by
        // this app's WebView profile, with file and network access disabled.
        val url = "$origin/"
        webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, finishedUrl: String) {
                if (originOf(finishedUrl) == origin && continuation.isActive) continuation.resume(Unit)
            }
        }
        loadDataWithBaseURL(url, document, "text/html", "UTF-8", url)
    }

    private suspend fun WebView.evaluate(script: String): String? =
        suspendCancellableCoroutine { continuation ->
            evaluateJavascript(script) { if (continuation.isActive) continuation.resume(it) }
        }
}
