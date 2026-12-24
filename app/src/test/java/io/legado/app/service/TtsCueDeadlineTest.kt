package io.legado.app.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TtsCueDeadlineTest {
    @Test
    fun acceptedCueWithoutCallbacksExpires() {
        val deadline = TtsCueDeadline(1_000)
        assertFalse(deadline.expired(45_999))
        assertTrue(deadline.expired(46_000))
    }

    @Test
    fun aLongCueCanKeepSpeakingButDuplicateOffsetsCannotKeepItAlive() {
        val deadline = TtsCueDeadline(0)
        deadline.progress(4_000, 0, 250)
        assertFalse(deadline.expired(50_000))
        deadline.progress(80_000, 245, 250)
        deadline.progress(120_000, 245, 250)
        assertFalse(deadline.expired(124_999))
        assertTrue(deadline.expired(125_000))
    }

    @Test
    fun laterCueProgressCanRecoverMissingCompletionAndLateCallbacksAreIgnored() {
        val queue = TtsQueueWindow(capacity = 3)
        val old = TtsQueueToken(1, 1)
        queue.reset(old, 0)
        repeat(3) { queue.reserve(old, 5) { true } }

        assertEquals(2, queue.discardBefore(old, 2))
        assertEquals(2, queue.firstQueuedCueIndex)
        assertFalse(queue.complete(old, 0))
        val retry = TtsQueueToken(1, 2)
        queue.reset(retry, 2)
        assertEquals(2, queue.reserve(retry, 5) { true }?.cueIndex)
        assertFalse(queue.complete(old, 2))
    }
}
