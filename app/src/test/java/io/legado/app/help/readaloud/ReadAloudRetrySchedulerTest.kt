package io.legado.app.help.readaloud

import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class ReadAloudRetrySchedulerTest {
    @Test fun onlyNewestRetryCanResumePlayback() = runBlocking {
        val scheduler = ReadAloudRetryScheduler(this)
        val called = mutableListOf<String>()
        val ready = CompletableDeferred<Unit>()
        scheduler.schedule(10) { called.add("stale") }
        scheduler.schedule(1) { called.add("current"); ready.complete(Unit) }
        withTimeout(1000) { ready.await() }
        delay(30)
        assertEquals(listOf("current"), called)
    }

    @Test fun cancelBeforeDelayPreventsPlaybackAndAllowsLaterRetry() = runBlocking {
        val scheduler = ReadAloudRetryScheduler(this)
        val called = mutableListOf<String>()
        scheduler.schedule(10) { called.add("must not play") }
        assertTrue(scheduler.cancel())
        assertFalse(scheduler.cancel())
        delay(30)
        assertTrue(called.isEmpty())
        val ready = CompletableDeferred<Unit>()
        scheduler.schedule(0) { called.add("resume"); ready.complete(Unit) }
        withTimeout(1000) { ready.await() }
        assertEquals(listOf("resume"), called)
    }

    @Test fun serviceScopeCancellationStopsRetry() = runBlocking {
        val owner = Job()
        val scheduler = ReadAloudRetryScheduler(CoroutineScope(coroutineContext + owner))
        var played = false
        scheduler.schedule(10) { played = true }
        owner.cancelAndJoin()
        delay(30)
        assertFalse(played)
    }
}
