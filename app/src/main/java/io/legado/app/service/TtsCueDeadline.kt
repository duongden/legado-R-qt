package io.legado.app.service

internal class TtsCueDeadline(startedAt: Long) {
    private var deadline = startedAt + START_TIMEOUT_MS
    private var lastOffset = -1

    fun progress(now: Long, offset: Int, textLength: Int) {
        if (offset <= lastOffset) return
        lastOffset = offset
        val remaining = (textLength - offset).coerceAtLeast(0)
        deadline = now + (remaining * 1_800L).coerceIn(START_TIMEOUT_MS, MAX_SPEECH_TIMEOUT_MS)
    }

    fun expired(now: Long): Boolean = now >= deadline

    companion object {
        private const val START_TIMEOUT_MS = 45_000L
        private const val MAX_SPEECH_TIMEOUT_MS = 20 * 60_000L
    }
}
