package io.legado.app.help.book

import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class ImageDownloadCoordinatorTest {
    @Test fun newcomerCannotReplaceTheLockWhileAnOlderWaiterIsWriting() = runBlocking {
        val coordinator = ImageDownloadCoordinator(4)
        val releaseFirst = CompletableDeferred<Unit>()
        val releaseSecond = CompletableDeferred<Unit>()
        val enteredSecond = CompletableDeferred<Unit>()
        var enteredThird = false
        val first = launch(start = CoroutineStart.UNDISPATCHED) {
            coordinator.withDownload("file") { releaseFirst.await() }
        }
        val second = launch(start = CoroutineStart.UNDISPATCHED) {
            coordinator.withDownload("file") { enteredSecond.complete(Unit); releaseSecond.await() }
        }
        releaseFirst.complete(Unit)
        first.join()
        enteredSecond.await()
        val third = launch(start = CoroutineStart.UNDISPATCHED) {
            coordinator.withDownload("file") { enteredThird = true }
        }
        assertFalse(enteredThird)
        assertEquals(1, coordinator.activeKeys)
        releaseSecond.complete(Unit)
        second.join()
        third.join()
        assertTrue(enteredThird)
        assertEquals(0, coordinator.activeKeys)
    }

    @Test fun sameDestinationNeverOverlapsWhenNewWaitersArrive() = runBlocking {
        val coordinator = ImageDownloadCoordinator(4)
        val running = AtomicInteger()
        val peak = AtomicInteger()
        val jobs = (1..40).map {
            launch(Dispatchers.Default) {
                coordinator.withDownload("same-file") {
                    peak.accumulateAndGet(running.incrementAndGet(), ::maxOf)
                    delay(2)
                    running.decrementAndGet()
                }
            }
        }
        jobs.joinAll()
        assertEquals(1, peak.get())
        assertEquals(0, coordinator.activeKeys)
    }

    @Test fun distinctDestinationsRespectGlobalBound() = runBlocking {
        val coordinator = ImageDownloadCoordinator(2)
        val started = ChannelGate(2)
        val release = CompletableDeferred<Unit>()
        val running = AtomicInteger()
        val peak = AtomicInteger()
        val jobs = (1..20).map { n -> launch(Dispatchers.Default) {
            coordinator.withDownload("file-$n") {
                peak.accumulateAndGet(running.incrementAndGet(), ::maxOf)
                started.arrive()
                release.await()
                running.decrementAndGet()
            }
        } }
        withTimeout(5000) { started.ready.await() }
        assertEquals(2, running.get())
        release.complete(Unit)
        jobs.joinAll()
        assertEquals(2, peak.get())
        assertEquals(0, coordinator.activeKeys)
    }

    @Test fun cancellationAndFailureReleaseKeysAndPermits() = runBlocking {
        val coordinator = ImageDownloadCoordinator(1)
        val entered = CompletableDeferred<Unit>()
        val holder = launch { coordinator.withDownload("a") { entered.complete(Unit); awaitCancellation() } }
        entered.await()
        val waitingSame = launch(start = CoroutineStart.UNDISPATCHED) { coordinator.withDownload("a") {} }
        val waitingOther = launch(start = CoroutineStart.UNDISPATCHED) { coordinator.withDownload("b") {} }
        waitingSame.cancelAndJoin()
        waitingOther.cancelAndJoin()
        holder.cancelAndJoin()
        assertEquals(0, coordinator.activeKeys)
        try { coordinator.withDownload("a") { error("fixture") } } catch (_: IllegalStateException) { }
        withTimeout(1000) { coordinator.withDownload("a") { } }
        assertEquals(0, coordinator.activeKeys)
    }

    private class ChannelGate(private val count: Int) {
        private val arrived = AtomicInteger()
        val ready = CompletableDeferred<Unit>()
        fun arrive() { if (arrived.incrementAndGet() == count) ready.complete(Unit) }
    }
}
