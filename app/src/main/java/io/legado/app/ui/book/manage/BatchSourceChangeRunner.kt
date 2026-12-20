package io.legado.app.ui.book.manage

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive

internal object BatchSourceChangeRunner {
    suspend fun <T> run(
        items: List<T>,
        delayMillis: Long,
        shouldChange: (T) -> Boolean,
        progress: (Int, Int) -> Unit,
        onError: (Exception) -> Unit,
        change: suspend (T) -> Unit
    ) {
        var attempted = false
        for ((index, item) in items.withIndex()) {
            currentCoroutineContext().ensureActive()
            progress(index + 1, items.size)
            if (!shouldChange(item)) continue
            // Rate-limit failed searches too; skips do not cause network requests.
            if (attempted) delay(delayMillis.coerceAtLeast(0L))
            currentCoroutineContext().ensureActive()
            attempted = true
            try {
                change(item)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                onError(e)
            }
        }
    }
}
