package io.legado.app.ui.main.bookshelf.compose

import io.legado.app.ui.widget.compose.translatedUiText
import io.legado.app.ui.widget.compose.translatedText
import android.graphics.drawable.Drawable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import io.legado.app.R
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.appearance.AppAppearance
import io.legado.app.lib.theme.UiCorner
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.composeActionRadius
import io.legado.app.lib.theme.composePanelRadius
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.lib.theme.rememberThemeUiPalette
import io.legado.app.lib.theme.titleTypeface
import io.legado.app.lib.theme.titleTextColor
import io.legado.app.lib.theme.uiTypeface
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
    val classicMinHeight: Dp = 112.dp,
    val classicCompactMinHeight: Dp = 82.dp,
    val roundedMinHeight: Dp = 154.dp,
    val roundedCompactMinHeight: Dp = 112.dp,
    val classicCoverWidth: Dp = 78.dp,
    val classicCompactCoverWidth: Dp = 58.dp,
    val cardCoverWidth: Dp = 94.dp,
    val cardCompactCoverWidth: Dp = 68.dp
)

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
    val titleFontFamily = FontFamily(context.titleTypeface())
    val bodyFontFamily = FontFamily(context.uiTypeface())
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
internal fun BookshelfUnreadBadge(
    item: BookshelfBookItemUi,
    palette: BookshelfListPalette,
    modifier: Modifier = Modifier
) {
    if (!AppConfig.showUnread) return
    if (item.unreadCount <= 0) {
        if (item.hasNewChapter && !item.display.isLocal) {
            val label = stringResource(R.string.auto_task_book_update_title, item.display.name)
            Box(
                modifier
                    .size(8.dp)
                    .background(palette.accent, CircleShape)
                    .semantics { contentDescription = label }
            )
        }
        return
    }
    val ink = if (item.hasNewChapter) palette.accent else palette.secondaryText
    Text(
        text = item.unreadCount.coerceAtMost(99999).toString(),
        modifier = modifier
            .clip(CircleShape)
            .background(ink.copy(alpha = 0.14f))
            .widthIn(min = 22.dp)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        color = ink,
        fontFamily = palette.bodyFontFamily,
        textAlign = TextAlign.Center,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1
    )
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
            .then(if (fillWidth) Modifier else Modifier.width(width).aspectRatio(0.75f)),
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
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (palette.neumorphism) 14.dp else 10.dp)) {
            Text(
                text = if (item is BookshelfBookItemUi) translatedText(item.displayName) else item.displayName,
                modifier = Modifier.weight(1f),
                color = palette.primaryText,
                fontSize = 16.sp,
                lineHeight = 21.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = palette.titleFontFamily,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (item is BookshelfBookItemUi) BookshelfListStatus(item, palette)
        }
        Spacer(modifier = Modifier.height(when {
            palette.neumorphism -> 10.dp
            compact -> 4.dp
            else -> 6.dp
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
        Text(
            text = listOf(translatedText(book.author.orEmpty()), translatedText(book.durChapterTitle.orEmpty(), io.legado.app.utils.TranslateUtils.Kind.TITLE))
                .filter { !it.isNullOrBlank() }
                .joinToString(" • "),
            color = palette.secondaryText,
            fontSize = 13.sp,
            fontFamily = palette.bodyFontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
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
    BookshelfMetaLine(
        iconRes = R.drawable.ic_book_last,
        text = translatedText(book.latestChapterTitle.orEmpty(), io.legado.app.utils.TranslateUtils.Kind.TITLE),
        palette = palette
    )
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
                    compact -> 3.dp
                    else -> 4.dp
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
    modifier: Modifier = Modifier
) {
    if (text.isNullOrBlank()) return
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = if (palette.neumorphism) 6.dp else 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = palette.secondaryText,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(if (palette.neumorphism) 6.dp else 4.dp))
        Text(
            text = text,
            color = palette.secondaryText,
            fontSize = 13.sp,
            fontFamily = palette.bodyFontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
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

@Composable
private fun BookshelfListStatus(
    item: BookshelfBookItemUi,
    palette: BookshelfListPalette
) {
    val lastUpdate = item.lastUpdateText?.takeIf { it.isNotBlank() }
    val showStatus = item.isUpdating || (AppConfig.showUnread &&
        (item.unreadCount > 0 || item.hasNewChapter && !item.display.isLocal))
    if (!showStatus && lastUpdate == null) return
    Column(
        modifier = Modifier.widthIn(max = 76.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (item.isUpdating) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.52f))
                    .padding(3.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = Color.White
                )
            }
        } else {
            BookshelfUnreadBadge(item = item, palette = palette)
        }
        lastUpdate?.let {
            Text(
                text = translatedUiText(it),
                color = palette.secondaryText,
                fontSize = 11.sp,
                fontFamily = palette.bodyFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private val BookshelfItemUi.displayName: String
    get() = when (this) {
        is BookshelfBookItemUi -> display.name
        is BookshelfFolderItemUi -> group.groupName
    }
