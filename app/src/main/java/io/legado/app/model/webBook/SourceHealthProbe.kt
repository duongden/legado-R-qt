package io.legado.app.model.webBook

import androidx.annotation.Keep
import io.legado.app.constant.BookSourceType
import io.legado.app.constant.BookType
import io.legado.app.data.entities.BookSource
import io.legado.app.help.book.isOnLineTxt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import org.jsoup.Jsoup

/** Runs the preview engine on an in-memory book without saving a source or using the shelf. */
internal class SourceHealthProbe(
    private val engine: DiscoveryService.Engine = DiscoveryService.NativeEngine,
    private val now: () -> Long = System::currentTimeMillis,
    private val tick: () -> Long = android.os.SystemClock::elapsedRealtime,
    private val timeoutMs: Long = 12_000
) {
    @Keep
    data class Step(
        val id: String,
        val status: String,
        val elapsedMs: Long = 0,
        val reason: String? = null,
        val count: Int? = null,
        val sample: String? = null,
        val missing: List<String>? = null
    )
    @Keep
    data class Report(val checkedAt: Long, val elapsedMs: Long, val status: String, val steps: List<Step>)

    private class ProbeFailure(val reason: String) : Exception()

    suspend fun run(source: BookSource, keyword: String): Report {
        val started = tick()
        val steps = mutableListOf<Step>()
        suspend fun <T : Any> step(id: String, read: suspend () -> T, summarize: (T) -> Step): T? {
            val from = tick()
            return try {
                val result = withTimeoutOrNull(timeoutMs) { read() } ?: throw ProbeFailure("timeout")
                steps += summarize(result).copy(elapsedMs = tick() - from)
                result
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                steps += Step(id, "failed", tick() - from, (e as? ProbeFailure)?.reason ?: "sourceError")
                null
            }
        }

        val books = step("search", {
            if (!source.enabled) throw ProbeFailure("disabled")
            if (source.bookSourceType != BookSourceType.default) throw ProbeFailure("unsupported")
            if (source.searchUrl.isNullOrBlank()) throw ProbeFailure("noSearch")
            engine.search(source, keyword, 1).distinctBy { it.bookUrl }.filter { it.bookUrl.isNotBlank() }
                .ifEmpty { throw ProbeFailure("noBooks") }
        }, { Step("search", "ok", count = it.size, sample = sample(it.first().name)) })
        val book = books?.first()?.let { first ->
            step("detail", {
                engine.info(source, first.apply {
                    origin = source.bookSourceUrl
                    originName = source.bookSourceName
                }).also {
                    if (!it.isOnLineTxt || it.type and (BookType.audio or BookType.video or BookType.image or BookType.webFile) != 0)
                        throw ProbeFailure("unsupported")
                }
            }, {
                val missing = listOf("title" to it.name, "author" to it.author, "intro" to it.intro, "cover" to it.coverUrl)
                    .filter { (_, text) -> text.isNullOrBlank() }.map { it.first }
                Step("detail", "ok", sample = sample(it.name), missing = missing)
            })
        }
        val chapters = book?.let {
            step("catalog", { engine.chapters(source, it).ifEmpty { throw ProbeFailure("noChapters") } },
                { Step("catalog", "ok", count = it.size, sample = sample(it.firstOrNull { entry -> !entry.isVolume }?.title.orEmpty())) })
        }
        if (book != null && chapters != null) {
            step("content", {
                val index = chapters.indexOfFirst { !it.isVolume && (!it.isVip || it.isPay) }
                if (index < 0) throw ProbeFailure("noReadableChapter")
                if (source.getContentRule().content.isNullOrBlank()) throw ProbeFailure("noContentRule")
                val chapter = chapters[index].copy()
                val text = sample(engine.content(source, book, chapter, chapters.getOrNull(index + 1)?.url))
                    ?: throw ProbeFailure("noContent")
                text
            }, { Step("content", "ok", sample = it) })
        }
        val failed = steps.firstOrNull { it.status == "failed" }
        val elapsed = tick() - started
        val result = when {
            failed != null -> "failed"
            elapsed >= SLOW_MS -> "slow"
            else -> "ok"
        }
        val missingSteps = listOf("search", "detail", "catalog", "content").filter { id -> steps.none { it.id == id } }
        return Report(now(), elapsed, result, steps + missingSteps.map { Step(it, "skipped") })
    }

    private fun sample(value: String): String? {
        val doc = Jsoup.parse(value.take(8192))
        doc.select("script,style,noscript,iframe,template").remove()
        return doc.text()
            .replace(secretLike, "[…]")
            .replace(linkLike, "[…]")
            .replace(Regex("[\\p{Cc}\\p{Cf}]"), "")
            .trim().take(160).takeIf { it.isNotEmpty() }
    }

    companion object {
        const val SLOW_MS = 8_000L
        private val linkLike = Regex("(?i)(?:https?://|www\\.)\\S+")
        private val secretLike = Regex("(?i)(?:cookie|authorization|bearer|password|passwd|token|api[-_ ]?key)(?:\\s*[:=]\\s*|\\s+)[^\\r\\n]{1,240}")
    }
}
