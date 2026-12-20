package io.legado.app.help.book

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit

/** One writer per destination, with a global bound across reader and background downloads. */
internal class ImageDownloadCoordinator(parallelism: Int) {
    private class Entry(val mutex: Mutex = Mutex(), var users: Int = 0)
    private val entries = mutableMapOf<String, Entry>()
    private val permits = Semaphore(parallelism)

    internal val activeKeys: Int get() = synchronized(entries) { entries.size }

    suspend fun <T> withDownload(key: String, block: suspend () -> T): T {
        val entry = synchronized(entries) {
            entries.getOrPut(key) { Entry() }.also { it.users++ }
        }
        try {
            // Waiters do not occupy a global permit. Keep the entry until every waiter has left,
            // including cancellation while waiting for the mutex or permit.
            return entry.mutex.withLock { permits.withPermit { block() } }
        } finally {
            synchronized(entries) {
                entry.users--
                if (entry.users == 0) entries.remove(key)
            }
        }
    }
}
