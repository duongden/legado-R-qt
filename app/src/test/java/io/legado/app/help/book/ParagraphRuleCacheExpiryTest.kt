package io.legado.app.help.book

import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class ParagraphRuleCacheExpiryTest {
    @Before fun setup() { ParagraphRuleProcessor.clearProcessCache() }
    @After fun cleanup() { ParagraphRuleProcessor.clearProcessCache() }

    @Test fun cacheExpiresEvenWhenFrequentlyReadSoRemoteCommentCountsCanRefresh() {
        val content = BookContent(false, listOf("fixture comment count: 2"), null)
        val ttl = ParagraphRuleProcessor.PROCESS_CACHE_TTL_MILLIS
        ParagraphRuleProcessor.putProcessCache("chapter", content, 100)
        assertSame(content, ParagraphRuleProcessor.cachedProcessContent("chapter", 100 + ttl - 1))
        assertNull(ParagraphRuleProcessor.cachedProcessContent("chapter", 100 + ttl))
        assertNull(ParagraphRuleProcessor.cachedProcessContent("chapter", 100 + ttl + 1))
        val refreshed = BookContent(false, listOf("fixture comment count: 3"), null)
        ParagraphRuleProcessor.putProcessCache("chapter", refreshed, 200 + ttl)
        assertSame(refreshed, ParagraphRuleProcessor.cachedProcessContent("chapter", 201 + ttl))
    }

    @Test fun cacheStillHonorsEntryBoundAndBookScopedInvalidation() {
        val content = BookContent(false, listOf("fixture"), null)
        for (n in 0..16) ParagraphRuleProcessor.putProcessCache("book|$n|fixture", content, 100)
        assertNull(ParagraphRuleProcessor.cachedProcessContent("book|0|fixture", 101))
        assertSame(content, ParagraphRuleProcessor.cachedProcessContent("book|16|fixture", 101))
        ParagraphRuleProcessor.clearProcessCache("book", 16)
        assertNull(ParagraphRuleProcessor.cachedProcessContent("book|16|fixture", 101))
        assertSame(content, ParagraphRuleProcessor.cachedProcessContent("book|15|fixture", 101))
    }
}
