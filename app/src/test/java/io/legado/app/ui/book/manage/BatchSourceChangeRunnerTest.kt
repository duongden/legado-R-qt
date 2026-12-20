package io.legado.app.ui.book.manage

import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class BatchSourceChangeRunnerTest {
    @Test fun failedAttemptsAreAlsoThrottledAndSkippedItemsDoNotRun() = runBlocking {
        val attempts = mutableListOf<Pair<Int, Long>>()
        val progress = mutableListOf<Int>()
        var errors = 0
        BatchSourceChangeRunner.run(listOf(1, 2, 3), 50,
            shouldChange = { it != 2 }, progress = { index, _ -> progress.add(index) },
            onError = { errors++ }
        ) { n ->
            attempts.add(n to System.nanoTime())
            if (n == 1) error("temporary failure")
        }
        assertEquals(listOf(1, 3), attempts.map { it.first })
        assertTrue(attempts[1].second - attempts[0].second >= 40_000_000)
        assertEquals(listOf(1, 2, 3), progress)
        assertEquals(1, errors)
    }

    @Test fun cancellationIsNeverConvertedToAnOrdinaryFailure() = runBlocking {
        val attempts = mutableListOf<Int>()
        var errors = 0
        try {
            BatchSourceChangeRunner.run(listOf(1, 2), 0,
                shouldChange = { true }, progress = { _, _ -> }, onError = { errors++ }
            ) { attempts.add(it); throw CancellationException("cancel batch") }
            fail("Must propagate cancellation")
        } catch (_: CancellationException) { }
        assertEquals(listOf(1), attempts)
        assertEquals(0, errors)
    }

    @Test fun cancelledDelayDoesNotStartAnotherSearch() = runBlocking {
        val attempts = mutableListOf<Int>()
        val first = CompletableDeferred<Unit>()
        val job = launch {
            BatchSourceChangeRunner.run(listOf(1, 2), 60_000,
                shouldChange = { true }, progress = { _, _ -> }, onError = { throw it }
            ) { attempts.add(it); first.complete(Unit) }
        }
        first.await()
        job.cancelAndJoin()
        assertEquals(listOf(1), attempts)
    }
}
