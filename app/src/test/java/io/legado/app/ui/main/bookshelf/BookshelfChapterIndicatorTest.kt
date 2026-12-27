package io.legado.app.ui.main.bookshelf

import io.legado.app.ui.main.bookshelf.compose.BookshelfChapterIndicator
import org.junit.Assert.assertEquals
import org.junit.Test

class BookshelfChapterIndicatorTest {

    @Test
    fun updateProgressReplacesTheBadgeEvenWhenUnreadIndicatorsAreDisabled() {
        assertEquals(
            BookshelfChapterIndicator.Updating,
            indicator(showUnread = false, isUpdating = true, unreadCount = 18, hasNewChapter = true)
        )
    }

    @Test
    fun disablingUnreadIndicatorsHidesBothTheCountAndTheUpdateDot() {
        assertEquals(BookshelfChapterIndicator.None, indicator(showUnread = false, unreadCount = 18))
        assertEquals(BookshelfChapterIndicator.None, indicator(showUnread = false, hasNewChapter = true))
    }

    @Test
    fun unreadCountTakesPrecedenceOverTheUpdateDot() {
        assertEquals(BookshelfChapterIndicator.Unread, indicator(unreadCount = 18, hasNewChapter = true))
    }

    @Test
    fun updateDotAppearsForAnOnlineBookWithNoAvailableUnreadChapters() {
        assertEquals(BookshelfChapterIndicator.NewChapter, indicator(hasNewChapter = true))
    }

    @Test
    fun localBooksKeepUnreadCountsButDoNotShowOnlineUpdates() {
        assertEquals(BookshelfChapterIndicator.Unread, indicator(unreadCount = 18, isLocal = true))
        assertEquals(BookshelfChapterIndicator.None, indicator(hasNewChapter = true, isLocal = true))
    }

    @Test
    fun caughtUpBookHasNoStatusIndicator() {
        assertEquals(BookshelfChapterIndicator.None, indicator())
    }

    private fun indicator(
        showUnread: Boolean = true,
        isUpdating: Boolean = false,
        unreadCount: Int = 0,
        hasNewChapter: Boolean = false,
        isLocal: Boolean = false,
    ) = BookshelfChapterIndicator.resolve(showUnread, isUpdating, unreadCount, hasNewChapter, isLocal)
}
