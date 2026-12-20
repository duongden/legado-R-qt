package io.legado.app.help.readaloud

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Owned by the service; user navigation/pause must invalidate a delayed retry. */
internal class ReadAloudRetryScheduler(private val scope: CoroutineScope) {
    private var pending: Job? = null

    fun cancel(): Boolean {
        val wasPending = pending?.isActive == true
        pending?.cancel()
        pending = null
        return wasPending
    }

    fun schedule(delayMillis: Long, action: suspend () -> Unit) {
        cancel()
        pending = scope.launch {
            delay(delayMillis.coerceAtLeast(0L))
            action()
        }
    }
}
