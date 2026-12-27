package io.legado.app.ui.book.bookmark

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.R
import io.legado.app.data.entities.Bookmark
import io.legado.app.ui.book.read.config.ReaderSheetDefaults
import io.legado.app.ui.widget.compose.rememberAppSettingPalette
import io.legado.app.ui.widget.compose.translatedText
import io.legado.app.utils.TranslateUtils

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AllBookmarkScreen(
    bookmarks: List<Bookmark>?,
    onItemClick: (Bookmark, Int) -> Unit,
    onItemLongClick: (Bookmark, Int) -> Unit
) {
    val palette = rememberAppSettingPalette()
    val listInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
    if (bookmarks.isNullOrEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize().windowInsetsPadding(listInsets).padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            if (bookmarks == null) {
                CircularProgressIndicator(color = palette.accent)
            } else {
                Text(
                    stringResource(R.string.reader_no_bookmarks),
                    color = palette.secondaryText,
                    fontFamily = palette.bodyFontFamily,
                    fontSize = 14.sp
                )
            }
        }
        return
    }

    val grouped = remember(bookmarks) {
        bookmarks.groupBy { "${it.bookName}\u0000${it.bookAuthor}" }
    }
    val indexMap = remember(bookmarks) {
        bookmarks.withIndex().associate { (index, item) -> item.time to index }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.page)
            .windowInsetsPadding(listInsets),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        grouped.forEach { (groupKey, items) ->
            val sample = items.first()
            val headerText = listOf(sample.bookName, sample.bookAuthor)
                .filter(String::isNotBlank)
                .joinToString(" · ")

            stickyHeader(key = "header_$groupKey") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.page.copy(alpha = 1f))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = headerText,
                        color = palette.secondaryText,
                        fontFamily = palette.titleFontFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            itemsIndexed(items, key = { _, item ->
                "${item.time}_${item.bookName}_${item.chapterIndex}_${item.chapterPos}"
            }) { _, bookmark ->
                val globalIndex = indexMap[bookmark.time] ?: 0
                BookmarkListRow(
                    bookmark = bookmark,
                    onClick = { onItemClick(bookmark, globalIndex) },
                    onLongClick = { onItemLongClick(bookmark, globalIndex) }
                )
            }
        }
    }
}

@Composable
internal fun BookmarkListRow(
    bookmark: Bookmark,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val palette = rememberAppSettingPalette()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(role = Role.Button, onClick = onClick, onLongClick = onLongClick)
            .heightIn(min = ReaderSheetDefaults.ActionHeight)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = translatedText(bookmark.chapterName, TranslateUtils.Kind.TITLE)
                .ifBlank { stringResource(R.string.bookmark) },
            color = palette.primaryText,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = palette.bodyFontFamily,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (bookmark.bookText.isNotBlank()) {
            Text(
                text = translatedText(bookmark.bookText, TranslateUtils.Kind.CONTENT),
                color = palette.primaryText,
                fontSize = 14.sp,
                fontFamily = palette.bodyFontFamily,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (bookmark.content.isNotBlank() && bookmark.content.trim() != bookmark.bookText.trim()) {
            Text(
                text = translatedText(bookmark.content, TranslateUtils.Kind.CONTENT),
                color = palette.secondaryText,
                fontSize = 13.sp,
                fontFamily = palette.bodyFontFamily,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
