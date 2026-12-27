package io.legado.app.help.config

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DisplayModeTransitionTest {
    @Test
    fun delayedKitPublishesOnceAndOnlyAfterPreparation() = runBlocking {
        val ready = CompletableDeferred<Unit>()
        val events = mutableListOf<String>()
        val transition = DisplayModeTransition(this, {
            events += "load"
            ready.await()
        }, { throw it }) { mode, _ -> events += mode }

        transition.request("2", true)
        yield()
        transition.request("2", true)
        assertEquals(listOf("load"), events)
        ready.complete(Unit)
        yield()
        transition.request("2", true)
        yield()
        assertEquals(listOf("load", "2"), events)
    }

    @Test
    fun latestRequestWinsAndLightCanSwitchToEInk() = runBlocking {
        val slowNight = CompletableDeferred<Unit>()
        val published = mutableListOf<Pair<String, Boolean>>()
        val transition = DisplayModeTransition(this, { if (it) slowNight.await() }, { throw it }) { mode, night ->
            published += mode to night
        }
        transition.request("0", true)
        yield()
        transition.request("1", false)
        yield()
        transition.request("3", false)
        yield()
        slowNight.complete(Unit)
        yield()
        assertEquals(listOf("1" to false, "3" to false), published)
    }

    @Test
    fun unavailableKitKeepsTheModeSwitchUsable() = runBlocking {
        var reported = false
        var applied = false
        val transition = DisplayModeTransition(this, { throw IllegalStateException("bad kit") }, {
            reported = true
        }) { _, _ -> applied = true }
        transition.request("2", true)
        yield()
        assertTrue(reported && applied)
    }
}
