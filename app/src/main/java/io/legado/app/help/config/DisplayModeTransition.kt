package io.legado.app.help.config

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

/** Requests and publication run on the main thread. Kit I/O may suspend between them. */
internal class DisplayModeTransition(
    private val scope: CoroutineScope,
    private val prepare: suspend (Boolean) -> Unit,
    private val onPrepareFailure: (Exception) -> Unit,
    private val publish: (String, Boolean) -> Unit
) {
    private var requested: Pair<String, Boolean>? = null
    private var job: Job? = null

    fun request(mode: String, night: Boolean) {
        val target = mode to night
        if (target == requested) return
        requested = target
        job?.cancel()
        job = scope.launch {
            try {
                prepare(night)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // A damaged optional kit must not prevent switching to the saved mode.
                onPrepareFailure(e)
            }
            ensureActive()
            if (requested == target) publish(mode, night)
        }
    }
}
