package io.legado.app.ui.main.bookshelf.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.R
import io.legado.app.help.config.AppConfig
import io.legado.app.ui.widget.compose.translatedUiString

internal enum class BookshelfChapterIndicator {
    None, Updating, Unread, NewChapter;

    companion object {
        fun resolve(
            showUnread: Boolean,
            isUpdating: Boolean,
            unreadCount: Int,
            hasNewChapter: Boolean,
            isLocal: Boolean,
        ): BookshelfChapterIndicator = when {
            isUpdating -> Updating
            !showUnread -> None
            unreadCount > 0 -> Unread
            hasNewChapter && !isLocal -> NewChapter
            else -> None
        }
    }
}

internal fun BookshelfBookItemUi.chapterIndicator(): BookshelfChapterIndicator =
    BookshelfChapterIndicator.resolve(
        showUnread = AppConfig.showUnread,
        isUpdating = isUpdating,
        unreadCount = unreadCount,
        hasNewChapter = hasNewChapter,
        isLocal = display.isLocal,
    )

@Composable
internal fun BookshelfChapterBadge(
    item: BookshelfBookItemUi,
    indicator: BookshelfChapterIndicator,
    palette: BookshelfListPalette,
    modifier: Modifier = Modifier,
    onCover: Boolean = false,
) {
    if (indicator == BookshelfChapterIndicator.None) return
    val shape = RoundedCornerShape(palette.actionRadius)
    // An opaque surface protects the indicator from busy artwork.
    val coverColor = Color(palette.rowColor).copy(alpha = 1f)
    val coverPlate = if (onCover) Modifier.background(coverColor, shape).padding(4.dp) else Modifier

    when (indicator) {
        BookshelfChapterIndicator.Updating -> CircularProgressIndicator(
            modifier = modifier.then(coverPlate).size(16.dp),
            strokeWidth = 2.dp,
            color = palette.accent,
        )
        BookshelfChapterIndicator.Unread -> {
            val ink = if (item.hasNewChapter) palette.accent else palette.secondaryText
            val tint = ink.copy(alpha = 0.14f)
            Text(
                text = item.unreadCount.coerceAtMost(99999).toString(),
                modifier = modifier
                    .widthIn(min = 22.dp)
                    .background(if (onCover) tint.compositeOver(coverColor) else tint, shape)
                    .padding(horizontal = 5.dp, vertical = 3.dp),
                color = ink,
                fontFamily = palette.bodyFontFamily,
                textAlign = TextAlign.Center,
                fontSize = 10.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        BookshelfChapterIndicator.NewChapter -> {
            val label = translatedUiString(R.string.auto_task_book_update_title, item.display.name)
            Box(modifier.then(coverPlate).semantics { contentDescription = label }) {
                Box(Modifier.size(8.dp).background(palette.accent, CircleShape))
            }
        }
        BookshelfChapterIndicator.None -> Unit
    }
}
