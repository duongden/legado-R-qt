package io.legado.app.ui.main.bookshelf.compose

import io.legado.app.ui.widget.compose.BOOK_COVER_ASPECT_RATIO
import io.legado.app.ui.widget.compose.translatedUiText
import io.legado.app.ui.widget.compose.translatedText
import android.graphics.drawable.Drawable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import io.legado.app.R
import io.legado.app.lib.theme.appearance.AppAppearance
import io.legado.app.lib.theme.UiCorner
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.composeActionRadius
import io.legado.app.lib.theme.composePanelRadius
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.lib.theme.rememberThemeUiPalette
import io.legado.app.lib.theme.titleFontFamily
import io.legado.app.lib.theme.titleTextColor
import io.legado.app.lib.theme.uiFontFamily
import io.legado.app.ui.book.BookBrowseTitle
import io.legado.app.ui.book.BookBrowseTitleSize
import io.legado.app.ui.widget.image.CoverImageView
import io.legado.app.utils.BookIntroUtils

object BookshelfListItemStyle {
    const val Classic = 0
    const val RoundedCard = 1
    const val NoCover = 2
}

@Immutable
data class BookshelfListPalette(
    val primaryText: Color,
    val secondaryText: Color,
    val accent: Color,
    val rowColor: Int,
    val rowPressedColor: Int,
    val borderColor: Int?,
    val panelRadiusPx: Float,
    val panelRadius: Dp,
    val actionRadius: Dp,
    val titleFontFamily: FontFamily,
    val bodyFontFamily: FontFamily,
    val themeSignature: String,
    val editorial: Boolean = false,
    val neumorphism: Boolean = false
)

@Immutable
data class BookshelfListRenderConfig(
    val palette: BookshelfListPalette,
    val panelImage: Drawable?,
    val classicMinHeight: Dp = 96.dp,
    val classicCompactMinHeight: Dp = 76.dp,
    val roundedMinHeight: Dp = 120.dp,
    val roundedCompactMinHeight: Dp = 94.dp,
    val classicCoverWidth: Dp = 60.dp,
    val classicCompactCoverWidth: Dp = 50.dp,
    val cardCoverWidth: Dp = 70.dp,
    val cardCompactCoverWidth: Dp = 52.dp
) {
    fun rowSpacing(itemMargin: Dp = 0.dp): Dp =
        maxOf(itemMargin * 2, if (palette.neumorphism) 16.dp else 12.dp)
}

@Composable
fun rememberBookshelfListPalette(): BookshelfListPalette {
    val context = LocalContext.current
    val themeUiPalette = rememberThemeUiPalette()
    val rowBaseColor = themeUiPalette.cardColor
    val rowColor = UiCorner.surfaceColor(rowBaseColor)
    val rowPressedColor = UiCorner.surfaceColor(rowBaseColor, pressed = true)
    val primaryText = Color(context.titleTextColor)
    val secondaryText = Color(context.secondaryTextColor)
    val accent = Color(context.accentColor)
    val border = UiCorner.panelBorderColor(context)
    val panelRadiusPx = UiCorner.panelRadius(context)
    val panelRadius = context.composePanelRadius()
    val actionRadius = context.composeActionRadius()
    val titleFontFamily = context.titleFontFamily()
    val bodyFontFamily = context.uiFontFamily()
    return remember(
        rowColor,
        rowPressedColor,
        primaryText,
        secondaryText,
        accent,
        border,
        panelRadiusPx,
        panelRadius,
        actionRadius,
        titleFontFamily,
        bodyFontFamily,
        themeUiPalette.signature
    ) {
        BookshelfListPalette(
            primaryText = primaryText,
            secondaryText = secondaryText,
            accent = accent,
            rowColor = rowColor,
            rowPressedColor = rowPressedColor,
            borderColor = border,
            panelRadiusPx = panelRadiusPx,
            panelRadius = panelRadius,
            actionRadius = actionRadius,
            titleFontFamily = titleFontFamily,
            bodyFontFamily = bodyFontFamily,
            themeSignature = themeUiPalette.signature,
            editorial = AppAppearance.isEditorial(context),
            neumorphism = AppAppearance.isNeumorphism(context)
        )
    }
}

@Composable
fun rememberBookshelfListRenderConfig(): BookshelfListRenderConfig {
    val context = LocalContext.current
    val palette = rememberBookshelfListPalette()
    val panelImage = remember(context, palette.panelRadiusPx, palette.themeSignature) {
        UiCorner.panelImageDrawable(context, palette.panelRadiusPx)
    }
    return remember(palette, panelImage) {
        BookshelfListRenderConfig(
            palette = palette,
            panelImage = panelImage
        )
    }
}

@Composable
fun BookshelfListItem(
    item: BookshelfItemUi,
    listLayout: Int,
    cardStyle: Int,
    introMaxLines: Int,
    renderConfig: BookshelfListRenderConfig,
    modifier: Modifier = Modifier,
    fragment: Fragment? = null,
    lifecycle: Lifecycle? = null,
    onClick: (BookshelfItemUi) -> Unit,
    onLongClick: (BookshelfItemUi) -> Unit
) {
    val compact = listLayout == 1
    val normalizedIntroMaxLines = introMaxLines.coerceIn(0, 3)
    when (cardStyle) {
        BookshelfListItemStyle.RoundedCard -> BookshelfRoundedCardListItem(
            item = item,
            compact = compact,
            introMaxLines = normalizedIntroMaxLines,
            renderConfig = renderConfig,
            modifier = modifier,
            fragment = fragment,
            lifecycle = lifecycle,
            onClick = onClick,
            onLongClick = onLongClick
        )

        else -> BookshelfClassicListItem(
            showCover = cardStyle != BookshelfListItemStyle.NoCover,
            item = item,
            compact = compact,
            introMaxLines = normalizedIntroMaxLines,
            renderConfig = renderConfig,
            modifier = modifier,
            fragment = fragment,
            lifecycle = lifecycle,
            onClick = onClick,
            onLongClick = onLongClick
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookshelfClassicListItem(
    showCover: Boolean,
    item: BookshelfItemUi,
    compact: Boolean,
    introMaxLines: Int,
    renderConfig: BookshelfListRenderConfig,
    modifier: Modifier,
    fragment: Fragment?,
    lifecycle: Lifecycle?,
    onClick: (BookshelfItemUi) -> Unit,
    onLongClick: (BookshelfItemUi) -> Unit
) {
    val palette = renderConfig.palette
    BookListCardSurface(
        rounded = false,
        showCover = showCover,
        compact = compact,
        verticalAlignment = if (showCover) Alignment.Top else Alignment.CenterVertically,
        renderConfig = renderConfig,
        modifier = modifier
            .fillMaxWidth(),
        onClick = { onClick(item) },
        onLongClick = { onLongClick(item) }
    ) { metrics ->
        if (showCover) {
            BookshelfCoverBlock(
                item = item,
                width = metrics.coverWidth,
                style = CoverImageView.CoverStyle.COMPACT,
                fragment = fragment,
                lifecycle = lifecycle
            )
            Spacer(modifier = Modifier.width(if (palette.neumorphism) 18.dp else 12.dp))
        }
        BookshelfListTextContent(
            item = item,
            compact = compact,
            palette = palette,
            modifier = Modifier.weight(1f),
            showIntro = true,
            showTags = false,
            introMaxLines = introMaxLines
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookshelfRoundedCardListItem(
    item: BookshelfItemUi,
    compact: Boolean,
    introMaxLines: Int,
    renderConfig: BookshelfListRenderConfig,
    modifier: Modifier,
    fragment: Fragment?,
    lifecycle: Lifecycle?,
    onClick: (BookshelfItemUi) -> Unit,
    onLongClick: (BookshelfItemUi) -> Unit
) {
    val palette = renderConfig.palette
    BookListCardSurface(
        rounded = true,
        compact = compact,
        verticalAlignment = Alignment.Top,
        renderConfig = renderConfig,
        modifier = modifier
            .fillMaxWidth(),
        onClick = { onClick(item) },
        onLongClick = { onLongClick(item) }
    ) { metrics ->
        BookshelfCoverBlock(
            item = item,
            width = metrics.coverWidth,
            style = CoverImageView.CoverStyle.LIST,
            fragment = fragment,
            lifecycle = lifecycle
        )
        Spacer(modifier = Modifier.width(if (palette.neumorphism) 18.dp else 12.dp))
        BookshelfListTextContent(
            item = item,
            compact = compact,
            palette = palette,
            modifier = Modifier.weight(1f),
            showIntro = true,
            showTags = true,
            introMaxLines = introMaxLines
        )
    }
}

@Composable
private fun BookshelfCoverBlock(
    item: BookshelfItemUi,
    width: Dp,
    style: CoverImageView.CoverStyle,
    fragment: Fragment?,
    lifecycle: Lifecycle?,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.width(width)) {
        BookshelfListCover(
            item = item,
            width = width,
            style = style,
            fragment = fragment,
            lifecycle = lifecycle
        )
    }
}

@Composable
private fun BookshelfListCover(
    item: BookshelfItemUi,
    width: Dp,
    style: CoverImageView.CoverStyle,
    fragment: Fragment?,
    lifecycle: Lifecycle?,
    modifier: Modifier = Modifier,
    fillWidth: Boolean = false
) {
    BookshelfComposeCover(
        item = item,
        modifier = modifier
            .then(if (fillWidth) Modifier else Modifier.width(width).aspectRatio(BOOK_COVER_ASPECT_RATIO)),
        fragment = fragment,
        lifecycle = lifecycle,
        fillBounds = true,
        style = style
    )
}

@Composable
private fun BookshelfListTextContent(
    item: BookshelfItemUi,
    compact: Boolean,
    palette: BookshelfListPalette,
    modifier: Modifier = Modifier,
    showIntro: Boolean,
    showTags: Boolean,
    introMaxLines: Int
) {
    Column(modifier = modifier) {
        if (item is BookshelfBookItemUi) {
            BookBrowseTitle(
                text = translatedText(item.displayName),
                palette = palette,
                size = if (compact) BookBrowseTitleSize.List else BookBrowseTitleSize.ShelfList,
                modifier = Modifier.fillMaxWidth(),
                fontWeight = FontWeight.Bold
            )
        } else {
            Text(
                text = item.displayName,
                color = palette.primaryText,
                fontSize = 16.sp,
                lineHeight = 21.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = palette.titleFontFamily,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(when {
            palette.neumorphism -> 10.dp
            compact -> 6.dp
            else -> 8.dp
        }))
        when (item) {
            is BookshelfBookItemUi -> BookshelfBookMeta(
                item = item,
                compact = compact,
                palette = palette,
                showIntro = showIntro,
                showTags = showTags,
                introMaxLines = introMaxLines
            )

            is BookshelfFolderItemUi -> Text(
                text = stringResource(R.string.bookshelf),
                color = palette.secondaryText,
                fontSize = 13.sp,
                fontFamily = palette.bodyFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BookshelfBookMeta(
    item: BookshelfBookItemUi,
    compact: Boolean,
    palette: BookshelfListPalette,
    showIntro: Boolean,
    showTags: Boolean,
    introMaxLines: Int
) {
    val book = item.display
    if (compact) {
        val metadata = listOf(
            translatedText(book.author.orEmpty()),
            translatedText(book.durChapterTitle.orEmpty(), io.legado.app.utils.TranslateUtils.Kind.TITLE)
        ).filter { it.isNotBlank() }.joinToString(" • ")
        if (metadata.isNotEmpty()) {
            Text(
                text = metadata,
                color = palette.secondaryText,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontFamily = palette.bodyFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    } else {
        BookshelfMetaLine(
            iconRes = R.drawable.ic_author,
            text = translatedText(book.author.orEmpty()),
            palette = palette
        )
        BookshelfMetaLine(
            iconRes = R.drawable.ic_history,
            text = translatedText(book.durChapterTitle.orEmpty(), io.legado.app.utils.TranslateUtils.Kind.TITLE),
            palette = palette
        )
    }
    val indicator = item.chapterIndicator()
    val chapterBadge: (@Composable () -> Unit)? = if (indicator == BookshelfChapterIndicator.None) null else {
        {
            BookshelfChapterBadge(
                item = item,
                indicator = indicator,
                palette = palette,
                modifier = Modifier.widthIn(max = 64.dp),
            )
        }
    }
    BookshelfMetaLine(
        iconRes = R.drawable.ic_book_last,
        text = translatedText(book.latestChapterTitle.orEmpty(), io.legado.app.utils.TranslateUtils.Kind.TITLE),
        palette = palette,
        trailingContent = chapterBadge,
    )
    item.lastUpdateText?.takeIf { it.isNotBlank() }?.let {
        Text(
            text = translatedUiText(it),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = if (palette.neumorphism) 6.dp else 3.dp),
            color = palette.secondaryText,
            fontSize = 11.sp,
            fontFamily = palette.bodyFontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
    if (showIntro && introMaxLines > 0) {
        BookIntroUtils.listIntro(book.getDisplayIntro())?.let { intro ->
            Text(
                text = translatedText(intro),
                color = palette.secondaryText,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                fontFamily = palette.bodyFontFamily,
                maxLines = introMaxLines,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = when {
                    palette.neumorphism -> 10.dp
                    compact -> 6.dp
                    else -> 8.dp
                })
            )
        }
    }
    if (showTags && item.tags.isNotEmpty()) {
        BookshelfTagChips(
            tags = item.tags,
            palette = palette,
            modifier = Modifier.padding(top = if (palette.neumorphism) 10.dp else 6.dp)
        )
    }
}

@Composable
private fun BookshelfMetaLine(
    iconRes: Int,
    text: String?,
    palette: BookshelfListPalette,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    if (text.isNullOrBlank() && trailingContent == null) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (palette.neumorphism) 6.dp else 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!text.isNullOrBlank()) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = palette.secondaryText,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(if (palette.neumorphism) 6.dp else 4.dp))
            Text(
                text = text,
                modifier = Modifier.weight(1f),
                color = palette.secondaryText,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontFamily = palette.bodyFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (trailingContent != null) {
                Spacer(Modifier.width(if (palette.neumorphism) 10.dp else 8.dp))
            }
        } else {
            Spacer(Modifier.weight(1f))
        }
        trailingContent?.invoke()
    }
}

@Composable
private fun BookshelfTagChips(
    tags: List<String>,
    palette: BookshelfListPalette,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        tags.take(3).forEach { tag ->
            Text(
                text = translatedText(tag),
                color = palette.accent,
                fontSize = 11.sp,
                fontFamily = palette.bodyFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clip(RoundedCornerShape(palette.actionRadius))
                    .background(palette.accent.copy(alpha = 0.12f))
                    .widthIn(max = 84.dp)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}

private val BookshelfItemUi.displayName: String
    get() = when (this) {
        is BookshelfBookItemUi -> display.name
        is BookshelfFolderItemUi -> group.groupName
    }
