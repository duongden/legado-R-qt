package io.legado.app.ui.widget.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import io.legado.app.R
import io.legado.app.data.entities.SearchBook
import io.legado.app.help.config.AppConfig
import io.legado.app.ui.main.bookshelf.compose.BookListCardSurface
import io.legado.app.ui.main.bookshelf.compose.BookshelfListPalette
import io.legado.app.ui.main.bookshelf.compose.BookshelfListRenderConfig
import io.legado.app.ui.book.BookBrowseTitleSize
import io.legado.app.ui.book.BookBrowseTypography
import io.legado.app.ui.book.bookBrowseLetterSpacing
import io.legado.app.ui.widget.image.CoverImageView
import io.legado.app.utils.BookIntroUtils

private val NormalSearchBookListItemHeight = 136.dp

@Composable
fun SearchBookListItem(
    book: SearchBook,
    inBookshelf: Boolean,
    rounded: Boolean,
    renderConfig: BookshelfListRenderConfig,
    lifecycle: Lifecycle,
    onClick: () -> Unit,
    onPreview: (Rect?) -> Unit,
    modifier: Modifier = Modifier,
    fragment: Fragment? = null,
    showOriginCount: Boolean = false,
    showCover: Boolean = true,
    discovery: Boolean = false,
) {
    val palette = renderConfig.palette
    val coverBounds = remember(book.bookUrl, book.origin, book.coverUrl) {
        mutableStateOf<Rect?>(null)
    }
    BookListCardSurface(
        rounded = rounded,
        compact = false,
        renderConfig = renderConfig,
        modifier = if (discovery || rounded || !showCover) {
            modifier
        } else {
            modifier.heightIn(min = NormalSearchBookListItemHeight)
        },
        verticalAlignment = if (discovery && showCover) Alignment.Top else Alignment.CenterVertically,
        showCover = showCover,
        onClick = onClick,
        onLongClick = { onPreview(if (showCover) coverBounds.value else null) }
    ) { metrics ->
        if (showCover) {
            Box(modifier = Modifier.width(metrics.coverWidth)) {
                BookCoverImage(
                    book = book,
                    modifier = Modifier
                        .width(metrics.coverWidth),
                    style = if (rounded) CoverImageView.CoverStyle.LIST else CoverImageView.CoverStyle.COMPACT,
                    loadOnlyWifi = AppConfig.loadCoverOnlyWifi,
                    fragment = fragment,
                    lifecycle = lifecycle,
                    preferThumb = true,
                    onBoundsChanged = { coverBounds.value = it }
                )
            }
            Spacer(modifier = Modifier.width(if (discovery && palette.neumorphism) 18.dp else 12.dp))
        }
        SearchBookListText(
            book = book,
            inBookshelf = inBookshelf,
            rounded = rounded,
            palette = palette,
            showOriginCount = showOriginCount,
            discovery = discovery,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SearchBookListText(
    book: SearchBook,
    inBookshelf: Boolean,
    rounded: Boolean,
    palette: BookshelfListPalette,
    showOriginCount: Boolean,
    discovery: Boolean,
    modifier: Modifier = Modifier
) {
    val metaSize = when {
        discovery -> BookBrowseTypography.secondarySizeSp.sp
        rounded -> 13.sp
        else -> 12.sp
    }
    val metaLineHeight = if (discovery) BookBrowseTypography.metadataLineHeightSp.sp else TextUnit.Unspecified
    val metadataGap = if (discovery || rounded) 4.dp else 1.dp
    val titleGap = if (palette.neumorphism) 10.dp else 8.dp
    val hasAuthor = !discovery || book.author.isNotBlank()
    val kinds = remember(book.kind) { book.getKindList() }
    val hasKinds = inBookshelf || kinds.isNotEmpty()
    val latestChapter = book.latestChapterTitle
    val intro = remember(book.intro) { BookIntroUtils.listIntro(book.intro) }
    val letterSpacing = if (discovery) bookBrowseLetterSpacing() else TextUnit.Unspecified
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val titleSize = BookBrowseTitleSize.ShelfList
            Text(
                text = translatedText(book.name),
                color = palette.primaryText,
                fontSize = if (discovery) titleSize.sizeSp.sp else 16.sp,
                lineHeight = if (discovery) titleSize.lineHeightSp.sp else 21.sp,
                letterSpacing = letterSpacing,
                fontWeight = if (discovery) FontWeight.Bold else FontWeight.SemiBold,
                fontFamily = palette.titleFontFamily,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            val originCount = book.origins.size
            if (showOriginCount && originCount > 1) {
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.accent.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = originCount.toString(),
                        color = palette.accent,
                        fontSize = 11.sp,
                        fontFamily = palette.bodyFontFamily,
                        maxLines = 1
                    )
                }
            }
        }
        if (hasAuthor) {
            Spacer(modifier = Modifier.size(if (discovery) titleGap else metadataGap))
            Text(
                text = translatedUiString(R.string.author_show, translatedText(book.author)),
                color = palette.secondaryText,
                fontSize = metaSize,
                lineHeight = metaLineHeight,
                letterSpacing = letterSpacing,
                fontFamily = palette.bodyFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (hasKinds) {
            Spacer(modifier = Modifier.size(if (discovery && !hasAuthor) titleGap else metadataGap))
            Row(
                horizontalArrangement = Arrangement.spacedBy(if (rounded) 6.dp else 4.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                if (inBookshelf) {
                    SearchBookKindChip(
                        text = translatedUiString(R.string.book_list_in_shelf),
                        rounded = rounded,
                        palette = palette,
                        letterSpacing = letterSpacing,
                    )
                }
                kinds.forEach { kind ->
                    SearchBookKindChip(
                        text = translatedText(kind),
                        rounded = rounded,
                        palette = palette,
                        letterSpacing = letterSpacing,
                    )
                }
            }
        }
        if (!latestChapter.isNullOrBlank()) {
            val gap = when {
                discovery && !hasAuthor && !hasKinds -> titleGap
                discovery || rounded -> 5.dp
                else -> 2.dp
            }
            Spacer(modifier = Modifier.size(gap))
            Text(
                text = translatedUiString(R.string.lasted_show, translatedText(latestChapter, io.legado.app.utils.TranslateUtils.Kind.TITLE)),
                color = palette.secondaryText,
                fontSize = metaSize,
                lineHeight = metaLineHeight,
                letterSpacing = letterSpacing,
                fontFamily = palette.bodyFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (!intro.isNullOrBlank()) {
            val gap = when {
                discovery -> titleGap
                rounded -> 7.dp
                else -> 2.dp
            }
            Spacer(modifier = Modifier.size(gap))
            Text(
                text = translatedText(intro),
                modifier = Modifier.fillMaxWidth(),
                color = if (discovery || rounded) palette.secondaryText else palette.primaryText,
                fontSize = metaSize,
                lineHeight = when {
                    discovery -> BookBrowseTypography.descriptionLineHeightSp.sp
                    rounded -> 18.sp
                    else -> 16.sp
                },
                fontFamily = palette.bodyFontFamily,
                maxLines = if (rounded) 3 else 2,
                letterSpacing = letterSpacing,
                softWrap = true,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SearchBookKindChip(
    text: String,
    rounded: Boolean,
    palette: BookshelfListPalette,
    letterSpacing: TextUnit,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        color = palette.accent,
        fontSize = 11.sp,
        letterSpacing = letterSpacing,
        fontFamily = palette.bodyFontFamily,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .clip(RoundedCornerShape(if (rounded) palette.actionRadius else 6.dp))
            .background(palette.accent.copy(alpha = 0.12f))
            .padding(
                horizontal = if (rounded) 8.dp else 6.dp,
                vertical = if (rounded) 3.dp else 1.dp
            )
    )
}
