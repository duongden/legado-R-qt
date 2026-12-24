package io.legado.app.ui.main.bookshelf

import io.legado.app.ui.widget.compose.translatedUiText
import io.legado.app.utils.uiString
import android.content.DialogInterface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import io.legado.app.ui.widget.compose.translatedUiString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import io.legado.app.R
import io.legado.app.lib.theme.appearance.AppAppearance
import io.legado.app.ui.widget.compose.AppDialogStyle
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.AppDialogSize
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.LegadoMiuixCard
import io.legado.app.ui.widget.compose.LegadoMiuixSlider
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.toMiuixPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val BOOKSHELF_PANEL_ANIMATION_MS = 160
private const val BOOKSHELF_PANEL_DISMISS_MS = BOOKSHELF_PANEL_ANIMATION_MS + 20L

data class BookshelfConfigValues(
    val groupStyle: Int,
    val showUnread: Boolean,
    val showLastUpdateTime: Boolean,
    val showWaitUpCount: Boolean,
    val showFastScroller: Boolean,
    val returnToTopAfterRead: Boolean,
    val layout: Int,
    val sort: Int,
    val showBookname: Int,
    val listItemStyle: Int,
    val listIntroLines: Int,
    val margin: Int
)

private data class BookshelfConfigOption(
    val label: String,
    val value: Int
)

private data class BookshelfConfigOptions(
    val groupStyles: List<BookshelfConfigOption>,
    val layouts: List<BookshelfConfigOption>,
    val sorts: List<BookshelfConfigOption>,
    val bookNameModes: List<BookshelfConfigOption>,
    val listItemStyles: List<BookshelfConfigOption>,
    val listIntroLines: List<BookshelfConfigOption>
)

private data class BookshelfConfigTexts(
    val title: String,
    val viewTitle: String,
    val groupStyleLabel: String,
    val layoutLabel: String,
    val showTitle: String,
    val sortLabel: String,
    val bookNameLabel: String,
    val listItemStyleLabel: String,
    val listIntroLinesLabel: String,
    val marginTitle: String,
    val marginLabel: String,
    val cancelLabel: String,
    val applyLabel: String
)

private data class BookshelfPremiumSpec(
    val panelHorizontalPadding: Dp = 16.dp,
    val panelVerticalPadding: Dp = 14.dp,
    val contentMaxHeight: Dp = 460.dp,
    val sectionPadding: Dp = 10.dp,
    val sectionGap: Dp = 8.dp,
    val tileHeight: Dp = 64.dp,
    val switchTileHeight: Dp = 48.dp,
    val choiceHeight: Dp = 48.dp,
    val popupWidth: Dp = 304.dp,
    val gridGap: Dp = 8.dp,
    val compactGap: Dp = 6.dp,
    val headingGap: Dp = 10.dp,
    val labelGap: Dp = 2.dp,
    val itemSidePadding: Dp = 11.dp,
    val popupGap: Dp = 6.dp,
    val popupPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
)

private data class BookshelfSelectItem(
    val key: String,
    val label: String,
    val options: List<BookshelfConfigOption>,
    val selectedValue: Int,
    val onSelected: (Int) -> Unit
)

private data class BookshelfSwitchItem(
    val key: String,
    val label: String,
    val summaryLabel: String,
    val checked: Boolean,
    val onCheckedChange: (Boolean) -> Unit
)

class BookshelfConfigDialog : ComposeDialogFragment() {

    override val dialogSize: AppDialogSize = AppDialogSize.Form
    override val dialogGravity: Int = Gravity.CENTER
    override val dialogWindowAnimations: Int = R.style.AnimDialogCenter

    private var initialValues = BookshelfConfigValues(
        groupStyle = 0,
        showUnread = false,
        showLastUpdateTime = false,
        showWaitUpCount = false,
        showFastScroller = false,
        returnToTopAfterRead = true,
        layout = 0,
        sort = 0,
        showBookname = 0,
        listItemStyle = 0,
        listIntroLines = 2,
        margin = 12
    )
    private var onApply: ((BookshelfConfigValues) -> Unit)? = null
    private var onPreviewMarginChange: ((Int) -> Unit)? = null
    private var previewMarginChanged = false
    private var applied = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val style = rememberAppDialogStyle()
                val roomy = AppAppearance.isNeumorphism(LocalContext.current)
                val spec = remember(roomy) {
                    if (roomy) BookshelfPremiumSpec(
                        panelHorizontalPadding = 20.dp,
                        panelVerticalPadding = 18.dp,
                        sectionPadding = 14.dp,
                        sectionGap = 16.dp,
                        tileHeight = 72.dp,
                        switchTileHeight = 54.dp,
                        choiceHeight = 52.dp,
                        popupWidth = 320.dp,
                        gridGap = 12.dp,
                        compactGap = 8.dp,
                        headingGap = 14.dp,
                        labelGap = 4.dp,
                        itemSidePadding = 14.dp,
                        popupGap = 12.dp,
                        popupPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp)
                    ) else BookshelfPremiumSpec()
                }
                val options = remember { buildBookshelfConfigOptions() }
                val texts = remember { buildBookshelfConfigTexts() }
                var values by remember { mutableStateOf(initialValues) }
                BookshelfConfigPanel(
                    texts = texts,
                    style = style,
                    spec = spec,
                    content = {
                        BookshelfConfigContent(
                            values = values,
                            options = options,
                            texts = texts,
                            style = style,
                            spec = spec,
                            onValuesChange = { nextValues ->
                                val previousValues = values
                                values = nextValues
                                if (nextValues.margin != previousValues.margin) {
                                    previewMarginChanged = true
                                    onPreviewMarginChange?.invoke(nextValues.margin.coerceIn(0, 60))
                                }
                            }
                        )
                    },
                    actions = {
                        BookshelfFooterActions(
                            style = style,
                            actionGap = spec.headingGap,
                            cancelLabel = texts.cancelLabel,
                            applyLabel = texts.applyLabel,
                            onCancel = { dismissAllowingStateLoss() },
                            onApply = {
                                applied = true
                                dismissAllowingStateLoss()
                                onApply?.invoke(values)
                            }
                        )
                    }
                )
            }
        }
    }

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        if (!applied && previewMarginChanged) {
            onPreviewMarginChange?.invoke(initialValues.margin.coerceIn(0, 60))
        }
    }

    private fun buildBookshelfConfigOptions(): BookshelfConfigOptions {
        return BookshelfConfigOptions(
            groupStyles = resources.getStringArray(R.array.group_style)
                .mapIndexed { index, label -> BookshelfConfigOption(label, index) },
            layouts = listOf(
                uiString(R.string.layout_list),
                uiString(R.string.layout_list_compact),
                uiString(R.string.layout_grid2),
                uiString(R.string.layout_grid3),
                uiString(R.string.layout_grid4),
                uiString(R.string.layout_grid5),
                uiString(R.string.layout_grid6)
            ).mapIndexed { index, label -> BookshelfConfigOption(label, index) },
            sorts = listOf(
                uiString(R.string.bookshelf_px_0),
                uiString(R.string.bookshelf_px_1),
                uiString(R.string.bookshelf_px_2),
                uiString(R.string.bookshelf_px_3),
                uiString(R.string.bookshelf_px_4),
                uiString(R.string.bookshelf_px_5)
            ).mapIndexed { index, label -> BookshelfConfigOption(label, index) },
            bookNameModes = listOf(
                uiString(R.string.show),
                uiString(R.string.hide),
                uiString(R.string.overlay)
            ).mapIndexed { index, label -> BookshelfConfigOption(label, index) },
            listItemStyles = listOf(
                uiString(R.string.bookshelf_list_style_classic),
                uiString(R.string.bookshelf_list_style_rounded_card),
                uiString(R.string.book_list_no_cover)
            ).mapIndexed { index, label -> BookshelfConfigOption(label, index) },
            listIntroLines = listOf(
                BookshelfConfigOption(uiString(R.string.bookshelf_list_intro_lines_0), 0),
                BookshelfConfigOption(uiString(R.string.bookshelf_list_intro_lines_1), 1),
                BookshelfConfigOption(uiString(R.string.bookshelf_list_intro_lines_2), 2),
                BookshelfConfigOption(uiString(R.string.bookshelf_list_intro_lines_3), 3)
            )
        )
    }

    private fun buildBookshelfConfigTexts(): BookshelfConfigTexts {
        return BookshelfConfigTexts(
            title = uiString(R.string.bookshelf_layout),
            viewTitle = uiString(R.string.view),
            groupStyleLabel = uiString(R.string.group_style),
            layoutLabel = uiString(R.string.view),
            showTitle = uiString(R.string.show),
            sortLabel = uiString(R.string.sort),
            bookNameLabel = uiString(R.string.book_name),
            listItemStyleLabel = uiString(R.string.bookshelf_list_style),
            listIntroLinesLabel = uiString(R.string.bookshelf_list_intro_lines),
            marginTitle = uiString(R.string.margin),
            marginLabel = uiString(R.string.margin),
            cancelLabel = uiString(android.R.string.cancel),
            applyLabel = uiString(android.R.string.ok)
        )
    }

    companion object {
        fun create(
            initialValues: BookshelfConfigValues,
            onPreviewMarginChange: ((Int) -> Unit)? = null,
            onApply: (BookshelfConfigValues) -> Unit
        ): BookshelfConfigDialog {
            return BookshelfConfigDialog().apply {
                this.initialValues = initialValues
                this.onPreviewMarginChange = onPreviewMarginChange
                this.onApply = onApply
            }
        }
    }
}

@Composable
private fun BookshelfConfigContent(
    values: BookshelfConfigValues,
    options: BookshelfConfigOptions,
    texts: BookshelfConfigTexts,
    style: AppDialogStyle,
    spec: BookshelfPremiumSpec,
    onValuesChange: (BookshelfConfigValues) -> Unit
) {
    val selectItems = buildList {
        add(
            BookshelfSelectItem(
                key = "group",
                label = texts.groupStyleLabel,
                options = options.groupStyles,
                selectedValue = values.groupStyle,
                onSelected = { onValuesChange(values.copy(groupStyle = it)) }
            )
        )
        add(
            BookshelfSelectItem(
                key = "layout",
                label = texts.layoutLabel,
                options = options.layouts,
                selectedValue = values.layout,
                onSelected = { onValuesChange(values.copy(layout = it)) }
            )
        )
        add(
            BookshelfSelectItem(
                key = "sort",
                label = texts.sortLabel,
                options = options.sorts,
                selectedValue = values.sort,
                onSelected = { onValuesChange(values.copy(sort = it)) }
            )
        )
        if (values.layout >= 2) {
            add(
                BookshelfSelectItem(
                    key = "bookName",
                    label = texts.bookNameLabel,
                    options = options.bookNameModes,
                    selectedValue = values.showBookname,
                    onSelected = { onValuesChange(values.copy(showBookname = it)) }
                )
            )
        } else {
            add(
                BookshelfSelectItem(
                    key = "listItemStyle",
                    label = texts.listItemStyleLabel,
                    options = options.listItemStyles,
                    selectedValue = values.listItemStyle,
                    onSelected = { onValuesChange(values.copy(listItemStyle = it)) }
                )
            )
            add(
                BookshelfSelectItem(
                    key = "listIntroLines",
                    label = texts.listIntroLinesLabel,
                    options = options.listIntroLines,
                    selectedValue = values.listIntroLines,
                    onSelected = { onValuesChange(values.copy(listIntroLines = it)) }
                )
            )
        }
    }
    val switchItems = listOf(
        BookshelfSwitchItem(
            key = "unread",
            label = translatedUiString(R.string.show_unread),
            summaryLabel = "未读",
            checked = values.showUnread,
            onCheckedChange = { onValuesChange(values.copy(showUnread = it)) }
        ),
        BookshelfSwitchItem(
            key = "updateTime",
            label = translatedUiString(R.string.show_last_update_time),
            summaryLabel = "更新",
            checked = values.showLastUpdateTime,
            onCheckedChange = { onValuesChange(values.copy(showLastUpdateTime = it)) }
        ),
        BookshelfSwitchItem(
            key = "waitUp",
            label = translatedUiString(R.string.show_wait_up_count),
            summaryLabel = "追更",
            checked = values.showWaitUpCount,
            onCheckedChange = { onValuesChange(values.copy(showWaitUpCount = it)) }
        ),
        BookshelfSwitchItem(
            key = "fastScroller",
            label = translatedUiString(R.string.show_bookshelf_fast_scroller),
            summaryLabel = "快滑",
            checked = values.showFastScroller,
            onCheckedChange = { onValuesChange(values.copy(showFastScroller = it)) }
        ),
        BookshelfSwitchItem(
            key = "returnToTopAfterRead",
            label = translatedUiString(R.string.bookshelf_return_to_top_after_read),
            summaryLabel = translatedUiString(R.string.bookshelf_return_to_top_after_read_short),
            checked = values.returnToTopAfterRead,
            onCheckedChange = { onValuesChange(values.copy(returnToTopAfterRead = it)) }
        )
    )
    ConfigSection(
        title = texts.viewTitle,
        style = style,
        spec = spec
    ) {
        BookshelfOptionGrid(
            items = selectItems,
            style = style,
            spec = spec
        )
    }
    ConfigSection(
        title = texts.showTitle,
        style = style,
        spec = spec
    ) {
        BookshelfDisplaySummaryCard(
            title = texts.showTitle,
            items = switchItems,
            style = style,
            spec = spec
        )
    }
    ConfigSection(
        title = texts.marginTitle,
        style = style,
        spec = spec
    ) {
        BookshelfSliderRow(
            title = texts.marginLabel,
            value = values.margin,
            range = 0..60,
            style = style,
            spec = spec,
            onValueChange = { onValuesChange(values.copy(margin = it)) }
        )
    }
}

@Composable
private fun BookshelfConfigPanel(
    texts: BookshelfConfigTexts,
    style: AppDialogStyle,
    spec: BookshelfPremiumSpec,
    content: @Composable () -> Unit,
    actions: @Composable () -> Unit
) {
    CompositionLocalProvider(
        LocalTextStyle provides LocalTextStyle.current.copy(fontFamily = style.bodyFontFamily)
    ) {
        LegadoMiuixCard(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 18.dp),
            color = style.surface,
            contentColor = style.primaryText,
            cornerRadius = style.panelRadius,
            insidePadding = PaddingValues(
                horizontal = spec.panelHorizontalPadding,
                vertical = spec.panelVerticalPadding
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
            ) {
                Text(
                    text = translatedUiText(texts.title),
                    color = style.primaryText,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = style.titleFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(spec.headingGap))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = spec.contentMaxHeight)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(spec.sectionGap)
                ) {
                    content()
                }
                Spacer(modifier = Modifier.height(spec.headingGap))
                actions()
            }
        }
    }
}

@Composable
private fun ConfigSection(
    title: String,
    style: AppDialogStyle,
    spec: BookshelfPremiumSpec,
    visible: Boolean = true,
    content: @Composable () -> Unit
) {
    if (!visible) return
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(style.actionRadius),
        color = style.fieldSurface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(modifier = Modifier.padding(spec.sectionPadding)) {
            Text(
                text = translatedUiText(title),
                color = style.accent,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(bottom = spec.compactGap),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            content()
        }
    }
}

@Composable
private fun BookshelfOptionGrid(
    items: List<BookshelfSelectItem>,
    style: AppDialogStyle,
    spec: BookshelfPremiumSpec
) {
    var expandedKey by remember { mutableStateOf<String?>(null) }
    var panelVisible by remember { mutableStateOf(false) }
    var transitionVersion by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    val expandedItem = items.firstOrNull { it.key == expandedKey }
    fun dismissPanel() {
        val version = ++transitionVersion
        panelVisible = false
        scope.launch {
            delay(BOOKSHELF_PANEL_DISMISS_MS)
            if (transitionVersion == version) {
                expandedKey = null
            }
        }
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spec.gridGap)
    ) {
        items.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spec.gridGap)
            ) {
                rowItems.forEach { item ->
                    BookshelfSelectTile(
                        item = item,
                        expanded = item.key == expandedKey,
                        style = style,
                        spec = spec,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (expandedKey == item.key) {
                                dismissPanel()
                            } else {
                                transitionVersion++
                                panelVisible = false
                                expandedKey = item.key
                            }
                        }
                    )
                }
                if (rowItems.size < 2) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
    expandedItem?.let { item ->
        Popup(
            alignment = Alignment.Center,
            onDismissRequest = { dismissPanel() },
            properties = PopupProperties(focusable = true)
        ) {
            LaunchedEffect(item.key) {
                panelVisible = true
            }
            BookshelfChoicePopupPanel(
                visible = panelVisible,
                item = item,
                style = style,
                spec = spec,
                onSelected = {
                    item.onSelected(it)
                    dismissPanel()
                }
            )
        }
    }
}

@Composable
private fun BookshelfSelectTile(
    item: BookshelfSelectItem,
    expanded: Boolean,
    style: AppDialogStyle,
    spec: BookshelfPremiumSpec,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val selected = item.options.firstOrNull { it.value == item.selectedValue }
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "bookshelfSelectTileArrow"
    )
    Surface(
        modifier = modifier
            .heightIn(min = spec.tileHeight)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(style.actionRadius),
        color = if (expanded) style.accent.copy(alpha = 0.10f) else style.surface,
        contentColor = style.primaryText,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = spec.itemSidePadding, vertical = spec.compactGap),
            horizontalArrangement = Arrangement.spacedBy(spec.labelGap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = translatedUiText(item.label),
                    color = style.secondaryText,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(spec.labelGap))
                Text(
                    text = translatedUiText(selected?.label.orEmpty()),
                    color = if (expanded) style.accent else style.primaryText,
                    fontSize = 13.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                painter = painterResource(id = R.drawable.ic_expand_more),
                contentDescription = null,
                tint = if (expanded) style.accent else style.secondaryText,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { rotationZ = rotation }
            )
        }
    }
}

@Composable
private fun BookshelfChoicePopupPanel(
    visible: Boolean,
    item: BookshelfSelectItem,
    style: AppDialogStyle,
    spec: BookshelfPremiumSpec,
    onSelected: (Int) -> Unit
) {
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = BOOKSHELF_PANEL_ANIMATION_MS),
        label = "bookshelfChoicePopup"
    )
    val columns = 2
    val maxPopupHeight = (LocalConfiguration.current.screenHeightDp - 32).dp.coerceIn(48.dp, spec.contentMaxHeight)
    Surface(
        modifier = Modifier
            .width(spec.popupWidth)
            .graphicsLayer {
                alpha = progress
                scaleX = 0.96f + 0.04f * progress
                scaleY = 0.96f + 0.04f * progress
                translationY = (1f - progress) * 12f
            },
        shape = RoundedCornerShape(style.panelRadius),
        color = style.surface,
        contentColor = style.primaryText,
        tonalElevation = 0.dp,
        shadowElevation = 12.dp
    ) {
        Column(
            modifier = Modifier.heightIn(max = maxPopupHeight)
                .verticalScroll(rememberScrollState()).padding(spec.popupPadding),
            verticalArrangement = Arrangement.spacedBy(spec.popupGap)
        ) {
            Text(
                text = translatedUiText(item.label),
                color = style.primaryText,
                fontSize = 16.sp,
                fontFamily = style.titleFontFamily,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            item.options.chunked(columns).forEach { rowOptions ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spec.popupGap)
                ) {
                    rowOptions.forEach { option ->
                        BookshelfChoiceChip(
                            option = option,
                            selected = option.value == item.selectedValue,
                            style = style,
                            spec = spec,
                            modifier = Modifier.weight(1f),
                            onClick = { onSelected(option.value) }
                        )
                    }
                    repeat(columns - rowOptions.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun BookshelfChoiceChip(
    option: BookshelfConfigOption,
    selected: Boolean,
    style: AppDialogStyle,
    spec: BookshelfPremiumSpec,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .heightIn(min = spec.choiceHeight)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(style.actionRadius),
        color = if (selected) style.accent.copy(alpha = 0.14f) else style.fieldSurface,
        contentColor = if (selected) style.accent else style.primaryText,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = spec.itemSidePadding, vertical = spec.compactGap),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = translatedUiText(option.label),
                color = if (selected) style.accent else style.primaryText,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BookshelfDisplaySummaryCard(
    title: String,
    items: List<BookshelfSwitchItem>,
    style: AppDialogStyle,
    spec: BookshelfPremiumSpec
) {
    var expanded by remember { mutableStateOf(false) }
    var panelVisible by remember { mutableStateOf(false) }
    var transitionVersion by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    val activeItems = items.filter { it.checked }
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = BOOKSHELF_PANEL_ANIMATION_MS),
        label = "bookshelfDisplayArrow"
    )
    fun dismissPanel() {
        val version = ++transitionVersion
        panelVisible = false
        scope.launch {
            delay(BOOKSHELF_PANEL_DISMISS_MS)
            if (transitionVersion == version) {
                expanded = false
            }
        }
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                if (expanded) {
                    dismissPanel()
                } else {
                    transitionVersion++
                    expanded = true
                }
            },
        shape = RoundedCornerShape(style.actionRadius),
        color = style.surface,
        contentColor = style.primaryText,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = spec.itemSidePadding, vertical = spec.headingGap),
            horizontalArrangement = Arrangement.spacedBy(spec.compactGap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = translatedUiText(title),
                    color = style.secondaryText,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(spec.compactGap))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spec.compactGap),
                    verticalArrangement = Arrangement.spacedBy(spec.compactGap)
                ) {
                    if (activeItems.isEmpty()) {
                        BookshelfSummaryChip(
                            text = translatedUiText("未启用"),
                            active = false,
                            style = style
                        )
                    } else {
                        activeItems.forEach { item ->
                            BookshelfSummaryChip(
                                text = translatedUiText(item.summaryLabel),
                                active = true,
                                style = style
                            )
                        }
                    }
                }
            }
            Icon(
                painter = painterResource(id = R.drawable.ic_expand_more),
                contentDescription = null,
                tint = if (expanded) style.accent else style.secondaryText,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { rotationZ = rotation }
            )
        }
    }
    if (expanded) {
        Popup(
            alignment = Alignment.Center,
            onDismissRequest = { dismissPanel() },
            properties = PopupProperties(focusable = true)
        ) {
            LaunchedEffect(Unit) {
                panelVisible = true
            }
            BookshelfDisplayPopupPanel(
                visible = panelVisible,
                title = title,
                items = items,
                style = style,
                spec = spec,
                onDismiss = { dismissPanel() }
            )
        }
    }
}

@Composable
private fun BookshelfSummaryChip(
    text: String,
    active: Boolean,
    style: AppDialogStyle
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (active) style.accent.copy(alpha = 0.13f) else style.fieldSurface,
        contentColor = if (active) style.accent else style.secondaryText,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Text(
            text = translatedUiText(text),
            color = if (active) style.accent else style.secondaryText,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun BookshelfDisplayPopupPanel(
    visible: Boolean,
    title: String,
    items: List<BookshelfSwitchItem>,
    style: AppDialogStyle,
    spec: BookshelfPremiumSpec,
    onDismiss: () -> Unit
) {
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = BOOKSHELF_PANEL_ANIMATION_MS),
        label = "bookshelfDisplayPopup"
    )
    val maxPopupHeight = (LocalConfiguration.current.screenHeightDp - 32).dp.coerceIn(48.dp, spec.contentMaxHeight)
    Surface(
        modifier = Modifier
            .width(spec.popupWidth)
            .graphicsLayer {
                alpha = progress
                scaleX = 0.96f + 0.04f * progress
                scaleY = 0.96f + 0.04f * progress
                translationY = (1f - progress) * 12f
            },
        shape = RoundedCornerShape(style.panelRadius),
        color = style.surface,
        contentColor = style.primaryText,
        tonalElevation = 0.dp,
        shadowElevation = 12.dp
    ) {
        Column(
            modifier = Modifier.heightIn(max = maxPopupHeight)
                .verticalScroll(rememberScrollState()).padding(spec.popupPadding),
            verticalArrangement = Arrangement.spacedBy(spec.popupGap)
        ) {
            Text(
                text = translatedUiText(title),
                color = style.primaryText,
                fontSize = 16.sp,
                fontFamily = style.titleFontFamily,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            items.forEach { item ->
                BookshelfDisplaySwitchRow(
                    item = item,
                    style = style,
                    spec = spec
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                LegadoMiuixActionButton(
                    text = translatedUiString(android.R.string.ok),
                    palette = style.toMiuixPalette(),
                    onClick = onDismiss,
                    primary = true,
                    minWidth = 76.dp,
                    minHeight = 48.dp,
                    insidePadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    cornerRadius = style.actionRadius
                )
            }
        }
    }
}

@Composable
private fun BookshelfDisplaySwitchRow(
    item: BookshelfSwitchItem,
    style: AppDialogStyle,
    spec: BookshelfPremiumSpec
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = spec.switchTileHeight)
            .clip(RoundedCornerShape(style.actionRadius))
            .clickable { item.onCheckedChange(!item.checked) }
            .padding(horizontal = spec.itemSidePadding, vertical = spec.compactGap),
        horizontalArrangement = Arrangement.spacedBy(spec.compactGap),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = translatedUiText(item.label),
            modifier = Modifier.weight(1f),
            color = if (item.checked) style.primaryText else style.secondaryText,
            fontSize = 14.sp,
            fontWeight = if (item.checked) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        BookshelfMiniSwitch(
            checked = item.checked,
            style = style
        )
    }
}

@Composable
private fun BookshelfMiniSwitch(
    checked: Boolean,
    style: AppDialogStyle
) {
    val trackWidth = 38.dp
    val trackHeight = 22.dp
    val thumbSize = 16.dp
    val edge = 3.dp
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) trackWidth - thumbSize - edge else edge,
        label = "bookshelfMiniSwitchThumb"
    )
    Box(
        modifier = Modifier
            .size(trackWidth, trackHeight)
            .clip(RoundedCornerShape(50))
            .background(if (checked) style.accent else style.fieldSurface)
            .border(
                width = 1.dp,
                color = if (checked) Color.Transparent else style.stroke,
                shape = RoundedCornerShape(50)
            )
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = thumbOffset)
                .size(thumbSize)
                .clip(CircleShape)
                .background(if (checked) Color.White else style.secondaryText.copy(alpha = 0.62f))
        )
    }
}

@Composable
private fun BookshelfSliderRow(
    title: String,
    value: Int,
    range: IntRange,
    style: AppDialogStyle,
    spec: BookshelfPremiumSpec,
    onValueChange: (Int) -> Unit
) {
    val palette = style.toMiuixPalette()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(style.actionRadius),
        color = style.surface,
        contentColor = style.primaryText,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = spec.itemSidePadding, vertical = spec.compactGap),
            verticalArrangement = Arrangement.spacedBy(spec.gridGap)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = translatedUiText(title),
                    modifier = Modifier.weight(1f),
                    color = style.primaryText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = style.accent.copy(alpha = 0.12f),
                    contentColor = style.accent,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Text(
                        text = value.toString(),
                        color = style.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }
            LegadoMiuixSlider(
                value = value.toFloat(),
                onValueChange = {
                    onValueChange(it.roundToInt().coerceIn(range.first, range.last))
                },
                palette = palette,
                modifier = Modifier.height(28.dp),
                valueRange = range.first.toFloat()..range.last.toFloat(),
                steps = (range.last - range.first - 1).coerceAtLeast(0)
            )
        }
    }
}

@Composable
private fun BookshelfFooterActions(
    style: AppDialogStyle,
    actionGap: Dp,
    cancelLabel: String,
    applyLabel: String,
    onCancel: () -> Unit,
    onApply: () -> Unit
) {
    val palette = style.toMiuixPalette()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        LegadoMiuixActionButton(
            text = translatedUiText(cancelLabel),
            palette = palette,
            onClick = onCancel,
            modifier = Modifier.width(92.dp),
            cornerRadius = style.actionRadius,
            minHeight = 48.dp
        )
        Spacer(modifier = Modifier.width(actionGap))
        LegadoMiuixActionButton(
            text = translatedUiText(applyLabel),
            palette = palette,
            onClick = onApply,
            modifier = Modifier.width(108.dp),
            primary = true,
            cornerRadius = style.actionRadius,
            minHeight = 48.dp
        )
    }
}
