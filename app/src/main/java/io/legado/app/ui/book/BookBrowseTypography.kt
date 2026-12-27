package io.legado.app.ui.book

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.ui.main.bookshelf.compose.BookshelfListPalette
import io.legado.app.utils.UiLanguagePolicy
import io.legado.app.utils.UiTranslation

internal enum class BookBrowseTitleSize(val sizeSp: Float, val lineHeightSp: Float) {
    ShelfList(16f, 22f),
    List(15f, 20f),
    Ranked(14f, 19f),
    Grid(14f, 19f),
}

internal object BookBrowseTypography {
    const val secondarySizeSp = 12f
    const val metadataLineHeightSp = 16f
    const val descriptionLineHeightSp = 17f

    fun coverTitleGap(palette: BookshelfListPalette) = if (palette.neumorphism) 10.dp else 8.dp

    val rankedRowPadding = 6.dp
    val rankedMetadataGap = 3.dp

    fun rankedRowHeight(density: Density) = with(density) {
        val textHeight = BookBrowseTitleSize.Ranked.lineHeightSp.sp.toDp() * 2 +
            metadataLineHeightSp.sp.toDp() + rankedMetadataGap
        maxOf(76.dp, textHeight + rankedRowPadding * 2)
    }
}

@Composable
internal fun bookBrowseLetterSpacing(): TextUnit {
    val language by UiTranslation.languageUpdates.collectAsState()
    return if (UiLanguagePolicy.usesZeroLetterSpacing(language)) 0.sp else TextUnit.Unspecified
}

@Composable
internal fun BookBrowseTitle(
    text: String,
    palette: BookshelfListPalette,
    size: BookBrowseTitleSize,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight = FontWeight.SemiBold,
) {
    Text(
        text = text,
        modifier = modifier,
        color = palette.primaryText,
        fontSize = size.sizeSp.sp,
        lineHeight = size.lineHeightSp.sp,
        letterSpacing = bookBrowseLetterSpacing(),
        fontWeight = fontWeight,
        fontFamily = palette.titleFontFamily,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}
