package io.legado.app.ui.book.read.config

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.constant.PageAnim
import io.legado.app.ui.widget.compose.AppDialogStyle
import io.legado.app.ui.widget.compose.LegadoMiuixChoiceRow
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.compose.toMiuixPalette

internal object ReaderPageModeOptions {
    data class Option(val animation: Int?, @StringRes val label: Int)

    private val verticalScroll = Option(PageAnim.scrollPageAnim, R.string.reader_page_mode_vertical)
    private val horizontal = listOf(
        Option(PageAnim.slidePageAnim, R.string.page_anim_slide),
        Option(PageAnim.coverPageAnim, R.string.page_anim_cover),
        Option(PageAnim.linkedCoverPageAnim, R.string.page_anim_linked_cover),
        Option(PageAnim.simulationPageAnim, R.string.page_anim_simulation),
        Option(PageAnim.noAnim, R.string.reader_page_mode_no_effect)
    )
    private val directEffects = listOf(
        Option(PageAnim.fadePageAnim, R.string.page_anim_fade),
        Option(PageAnim.parallaxPageAnim, R.string.page_anim_parallax)
    )

    fun options(direct: Boolean, @StringRes followLabel: Int?): List<Option> = buildList {
        followLabel?.let { add(Option(null, it)) }
        add(verticalScroll)
        addAll(horizontal)
        if (direct) addAll(directEffects)
    }
}

internal fun Context.showReaderPageModePicker(
    @StringRes title: Int,
    selected: Int?,
    direct: Boolean,
    @StringRes followLabel: Int? = null,
    onSelected: (Int?) -> Unit
) {
    val options = ReaderPageModeOptions.options(direct, followLabel)
    val horizontalStart = options.indexOfFirst { it.animation == PageAnim.slidePageAnim }
    showComposeChoiceListDialog(
        title = getString(title),
        labels = options.map { getString(it.label) },
        selectedIndex = options.indexOfFirst { it.animation == selected },
        sectionTitles = mapOf(horizontalStart to getString(R.string.reader_page_mode_horizontal)),
        bottomSheet = true
    ) { index ->
        onSelected(options[index].animation)
    }
}

@Composable
internal fun ReaderPageModeAction(
    @StringRes title: Int,
    selected: Int?,
    direct: Boolean,
    style: AppDialogStyle,
    @StringRes followLabel: Int? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val option = ReaderPageModeOptions.options(direct, followLabel)
        .firstOrNull { it.animation == selected }
    LegadoMiuixChoiceRow(
        text = stringResource(title),
        description = option?.let { stringResource(it.label) },
        selected = false,
        showSelectedMark = false,
        palette = style.toMiuixPalette(),
        minHeight = 48.dp,
        enabled = enabled,
        textAlign = TextAlign.Start,
        onClick = onClick
    )
}
