package io.legado.app.ui.book.read

import android.widget.ImageView
import androidx.appcompat.widget.AppCompatImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import io.legado.app.ui.widget.compose.releaseComposeImage
import android.graphics.PorterDuff
import io.legado.app.R
import io.legado.app.data.entities.ReadMenuCustomButton
import io.legado.app.help.book.ChapterHeading
import io.legado.app.help.book.library.LibraryCloudState
import io.legado.app.ui.book.read.ReadMenuButtonConfig
import io.legado.app.ui.widget.ModernActionPopup
import io.legado.app.ui.book.read.config.ReaderSheetDefaults
import io.legado.app.lib.theme.appearance.AppAppearance
import io.legado.app.ui.widget.compose.AppDialogStyle
import io.legado.app.ui.widget.compose.softReliefBackground
import io.legado.app.ui.widget.compose.AppThemedStepperSlider
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.ui.widget.compose.translatedText
import io.legado.app.ui.widget.compose.translatedUiText
import io.legado.app.utils.TranslateUtils
import io.legado.app.utils.dpToPx

private const val MENU_BUTTONS_PER_PAGE = 4
private val READ_MENU_TITLE_ICON_SIZE = 22.dp
private val READ_MENU_TOUCH_SIZE = ReaderSheetDefaults.ActionHeight

data class ReadMenuTitleBarState(
    val bookName: String?,
    val showSearch: Boolean,
    val isLocalBook: Boolean,
    val isEpub: Boolean,
    val supportsReplaceRules: Boolean
)

data class ReadMenuTitleBarActions(
    val onBackClick: () -> Unit,
    val onSearchClick: () -> Unit,
    val onBookClick: () -> Unit,
    val onChangeSourceClick: () -> Unit,
    val onChangeSourceLongClick: () -> Unit,
    val onRefreshClick: () -> Unit,
    val onRefreshLongClick: () -> Unit,
    val onCacheClick: () -> Unit,
    val onAddBookmarkClick: () -> Unit,
    val onEditContentClick: () -> Unit,
    val onPageAnimClick: () -> Unit,
    val onMenuEditClick: () -> Unit,
    val onGetProgressClick: () -> Unit,
    val onCoverProgressClick: () -> Unit,
    val onReverseContentClick: () -> Unit,
    val onSimulatedReadingClick: () -> Unit,
    val onChangeReplaceRuleClick: () -> Unit,
    val onSameTitleRemovedClick: () -> Unit,
    val onReSegmentClick: () -> Unit,
    val onImageStyleClick: () -> Unit,
    val onUpdateTocClick: () -> Unit,
    val onParagraphRuleClick: () -> Unit,
    val onHighlightRuleClick: () -> Unit,
    val onEffectiveReplacesClick: () -> Unit,
    val onLogClick: () -> Unit,
    val onHelpClick: () -> Unit
)

data class ReadMenuActionBarState(
    val chapterName: String?,
    val canOpenChapter: Boolean,
    val sourceName: String?,
    val showCustomButton: Boolean,
    val showCloudIcon: Boolean,
    val cloudState: LibraryCloudState,
    val hasLogin: Boolean,
    val hasVipChapter: Boolean
)

data class ReadMenuActionBarActions(
    val onChapterClick: () -> Unit,
    val onChapterLongClick: () -> Unit,
    val onLoginClick: () -> Unit,
    val onPayClick: () -> Unit,
    val onEditSourceClick: () -> Unit,
    val onDisableSourceClick: () -> Unit,
    val onCustomButtonClick: () -> Unit,
    val onCustomButtonLongClick: () -> Unit,
    val onCloudClick: () -> Unit,
    val onCloudLongClick: () -> Unit
)

@Composable
fun ReadMenuTitleBar(
    state: ReadMenuTitleBarState,
    actions: ReadMenuTitleBarActions,
    chapterState: ReadMenuActionBarState?,
    chapterActions: ReadMenuActionBarActions,
    style: AppDialogStyle,
    stockOverflow: List<ReadMenuButtonConfig.ButtonRef>,
    isNightTheme: Boolean,
    onStockOverflowClick: (ReadMenuButtonConfig.ButtonRef) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var popupHandle by remember { mutableStateOf<ModernActionPopup.Handle?>(null) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = style.surface,
        contentColor = style.primaryText,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 返回按钮
            ReadMenuTitleIconButton(
                painterRes = R.drawable.ic_arrow_back,
                contentDescription = context.getString(R.string.back),
                tint = style.primaryText,
                style = style,
                onClick = actions.onBackClick
            )
            ReadMenuHeading(
                bookName = state.bookName.orEmpty(),
                chapterName = chapterState?.chapterName,
                style = style,
                onBookClick = actions.onBookClick,
                modifier = Modifier.weight(1f)
            )
            if (state.showSearch) {
                ReadMenuTitleIconButton(
                    painterRes = R.drawable.ic_search,
                    contentDescription = stringResource(R.string.search_content),
                    tint = style.primaryText,
                    style = style,
                    onClick = actions.onSearchClick
                )
            }
            ReadMenuTitleIconButton(
                painterRes = R.drawable.ic_bookmark,
                contentDescription = stringResource(R.string.reader_toolbar_add_bookmark),
                tint = style.primaryText,
                style = style,
                onClick = actions.onAddBookmarkClick
            )
            var anchorBounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
            val overflowActions = buildOverflowActions(
                state = state,
                actions = actions,
                chapterState = chapterState,
                chapterActions = chapterActions,
                stockOverflow = stockOverflow,
                isNightTheme = isNightTheme,
                onStockOverflowClick = onStockOverflowClick
            )
            Box(
                modifier = Modifier
                    .size(READ_MENU_TOUCH_SIZE)
                    .clip(RoundedCornerShape(style.actionRadius))
                    .onGloballyPositioned { coordinates ->
                        val pos = coordinates.localToWindow(androidx.compose.ui.geometry.Offset.Zero)
                        val size = coordinates.size
                        anchorBounds = androidx.compose.ui.geometry.Rect(
                            pos.x, pos.y,
                            pos.x + size.width, pos.y + size.height
                        )
                    }
                    .clickable {
                        popupHandle = ModernActionPopup.show(
                            context,
                            anchorBounds.left.toInt(),
                            anchorBounds.top.toInt(),
                            anchorBounds.right.toInt(),
                            anchorBounds.bottom.toInt(),
                            overflowActions,
                            popupHandle
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_more_vert),
                    contentDescription = context.getString(R.string.more_menu),
                    tint = style.primaryText,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ReadMenuTitleIconButton(
    painterRes: Int,
    contentDescription: String?,
    tint: Color,
    style: AppDialogStyle,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val clickModifier = if (onLongClick != null) {
        Modifier.combinedClickable(
            enabled = enabled,
            role = Role.Button,
            onClick = onClick,
            onLongClick = onLongClick
        )
    } else {
        Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    }

    Box(
        modifier = modifier
            .size(READ_MENU_TOUCH_SIZE)
            .clip(RoundedCornerShape(style.actionRadius))
            .then(clickModifier),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(painterRes),
            contentDescription = contentDescription?.let { translatedUiText(it) },
            tint = tint,
            modifier = Modifier.size(READ_MENU_TITLE_ICON_SIZE)
        )
    }
}

@Composable
private fun ReadMenuHeading(
    bookName: String,
    chapterName: String?,
    style: AppDialogStyle,
    onBookClick: () -> Unit,
    modifier: Modifier
) {
    val displayedBook = translatedText(bookName)
    val raw = ChapterHeading.splitForMenu(chapterName.orEmpty(), bookName)
    val displayedChapter = translatedText(raw.title, TranslateUtils.Kind.TITLE)
    val chapter = ChapterHeading.splitForMenu(displayedChapter, displayedBook)
    val number = raw.number ?: chapter.number
    Column(
        modifier = modifier
            .heightIn(min = READ_MENU_TOUCH_SIZE)
            .clickable(role = Role.Button, onClick = onBookClick)
            .padding(horizontal = 4.dp, vertical = 3.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically)
    ) {
        if (displayedBook.isNotBlank()) {
            Text(displayedBook, color = style.secondaryText, fontSize = 11.sp, lineHeight = 14.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (number != null) {
            Text("${stringResource(R.string.chapter)} $number", color = style.accent, fontSize = 10.sp,
                lineHeight = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (chapter.title.isNotBlank()) {
            Text(chapter.title, color = style.primaryText, fontFamily = FontFamily.Serif, fontSize = 13.sp,
                lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun sourceMenuActions(
    state: ReadMenuActionBarState,
    actions: ReadMenuActionBarActions,
    isLocalBook: Boolean
): List<ModernActionPopup.Action> {
    val source = state.sourceName?.let { translatedText(it) }
    return buildList {
        if (state.canOpenChapter) {
            add(ModernActionPopup.Action(title = stringResource(R.string.reader_toolbar_open_chapter), description = source, invoke = actions.onChapterClick))
            add(ModernActionPopup.Action(title = stringResource(R.string.reader_toolbar_open_external), invoke = actions.onChapterLongClick))
        }
        if (state.showCloudIcon) {
            val cloudNotice = if (state.cloudState == LibraryCloudState.ERROR) {
                stringResource(R.string.reader_toolbar_cloud_error)
            } else null
            add(ModernActionPopup.Action(
                title = stringResource(R.string.book_cloud_entry_mode),
                description = cloudNotice,
                invoke = actions.onCloudClick
            ))
            val extraCloudAction = if (io.legado.app.BuildConfig.DEBUG) {
                R.string.reader_toolbar_cloud_debug
            } else R.string.reader_toolbar_refresh_cloud
            add(ModernActionPopup.Action(
                title = stringResource(extraCloudAction),
                invoke = actions.onCloudLongClick
            ))
        }
        if (state.showCustomButton) {
            add(ModernActionPopup.Action(title = stringResource(R.string.read_menu_custom_button), invoke = actions.onCustomButtonClick))
            add(ModernActionPopup.Action(
                title = stringResource(R.string.reader_toolbar_custom_secondary),
                invoke = actions.onCustomButtonLongClick
            ))
        }
        if (!isLocalBook) {
            if (state.hasLogin) add(ModernActionPopup.Action(title = stringResource(R.string.login), description = source, invoke = actions.onLoginClick))
            if (state.hasVipChapter) add(ModernActionPopup.Action(title = stringResource(R.string.chapter_pay), invoke = actions.onPayClick))
            add(ModernActionPopup.Action(title = stringResource(R.string.edit_source), description = source, invoke = actions.onEditSourceClick))
            add(ModernActionPopup.Action(title = stringResource(R.string.disable_source), invoke = actions.onDisableSourceClick))
        }
    }
}

@Composable
fun ReadMenuSeekBarRow(
    seekProgress: Int,
    seekMax: Int,
    canGoPrev: Boolean,
    canGoNext: Boolean,
    style: AppDialogStyle,
    onPrevClick: () -> Unit,
    onNextClick: () -> Unit,
    onSeekStop: (Int) -> Unit,
    brightnessExpanded: Boolean,
    onToggleBrightness: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 上一章图标
        ReadMenuTitleIconButton(
            painterRes = R.drawable.ic_skip_previous,
            contentDescription = stringResource(R.string.previous_chapter),
            tint = if (canGoPrev) style.primaryText else style.secondaryText.copy(alpha = 0.5f),
            style = style,
            enabled = canGoPrev,
            onClick = onPrevClick
        )

        // 进度滑块
        var localProgress by remember { mutableIntStateOf(seekProgress) }
        LaunchedEffect(seekProgress, seekMax) { localProgress = seekProgress }
        AppThemedStepperSlider(
            value = localProgress,
            valueText = (localProgress + 1).toString(),
            range = 0..seekMax.coerceAtLeast(0),
            enabled = seekMax > 0,
            onValueChange = { localProgress = it },
            onValueChangeFinished = { onSeekStop(localProgress) },
            palette = style.toMiuixPalette(),
            modifier = Modifier.weight(1f),
        )

        // 下一章图标
        ReadMenuTitleIconButton(
            painterRes = R.drawable.ic_skip_next,
            contentDescription = stringResource(R.string.next_chapter),
            tint = if (canGoNext) style.primaryText else style.secondaryText.copy(alpha = 0.5f),
            style = style,
            enabled = canGoNext,
            onClick = onNextClick
        )
        if (onToggleBrightness != null) {
            ReadMenuTitleIconButton(
                painterRes = R.drawable.ic_brightness,
                contentDescription = stringResource(R.string.brightness),
                tint = if (brightnessExpanded) style.accent else style.secondaryText,
                style = style,
                onClick = onToggleBrightness
            )
        }
    }
}

@Composable
fun ReadMenuBrightnessRow(
    brightness: Int,
    isAuto: Boolean,
    showBrightnessView: Boolean,
    style: AppDialogStyle,
    onAutoClick: () -> Unit,
    onBrightnessChange: (Int) -> Unit,
    onBrightnessStop: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (!showBrightnessView) return
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 自动按钮（左侧图标）
        ReadMenuTitleIconButton(
            painterRes = R.drawable.ic_brightness_auto,
            contentDescription = stringResource(R.string.brightness_auto, "")
                .trim(),
            tint = if (isAuto) style.accent else style.secondaryText,
            style = style,
            onClick = onAutoClick
        )

        // 亮度滑块
        var localBrightness by remember { mutableIntStateOf(brightness) }
        LaunchedEffect(brightness) { localBrightness = brightness }
        AppThemedStepperSlider(
            value = localBrightness,
            range = 0..255,
            onValueChange = {
                localBrightness = it
                onBrightnessChange(it)
            },
            onValueChangeFinished = { onBrightnessStop(localBrightness) },
            palette = style.toMiuixPalette(),
            enabled = !isAuto,
            modifier = Modifier.weight(1f),
        )

        // 右侧占位（和进度条的下一章图标等宽）
        Spacer(modifier = Modifier.width(READ_MENU_TOUCH_SIZE))
    }
}

@Composable
fun ReadMenuButtonGrid(
    firstRow: List<ReadMenuButtonConfig.ButtonRef>,
    secondRow: List<ReadMenuButtonConfig.ButtonRef>,
    customButtonMetadata: Map<Long, ReadMenuCustomButton>,
    autoPageActive: Boolean,
    isNightTheme: Boolean,
    style: AppDialogStyle,
    wrapActions: Boolean,
    onClick: (ReadMenuButtonConfig.ButtonRef) -> Unit,
    onLongClick: (ReadMenuButtonConfig.ButtonRef) -> Boolean,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val cellWidth = 70.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
        val wrapCapacity = (maxWidth / cellWidth).toInt().coerceIn(1, 5)
        val rows = if (wrapActions) firstRow.chunked(wrapCapacity) else listOf(firstRow, secondRow)
        val pageCapacity = (maxWidth / READ_MENU_TOUCH_SIZE).toInt()
            .coerceIn(1, MENU_BUTTONS_PER_PAGE)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            rows.filter { it.isNotEmpty() }.forEach { buttons ->
                ReadMenuButtonRow(
                    buttons = buttons,
                    buttonsPerPage = if (wrapActions) wrapCapacity else pageCapacity,
                    customButtonMetadata = customButtonMetadata,
                    autoPageActive = autoPageActive,
                    isNightTheme = isNightTheme,
                    style = style,
                    onClick = onClick,
                    onLongClick = onLongClick
                )
            }
        }
    }
}

@Composable
private fun ReadMenuButtonRow(
    buttons: List<ReadMenuButtonConfig.ButtonRef>,
    buttonsPerPage: Int,
    customButtonMetadata: Map<Long, ReadMenuCustomButton>,
    autoPageActive: Boolean,
    isNightTheme: Boolean,
    style: AppDialogStyle,
    onClick: (ReadMenuButtonConfig.ButtonRef) -> Unit,
    onLongClick: (ReadMenuButtonConfig.ButtonRef) -> Boolean,
    modifier: Modifier = Modifier
) {
    if (buttons.size <= buttonsPerPage) {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            buttons.forEach { ref ->
                ReadMenuButton(
                    ref = ref,
                    customButtonMetadata = customButtonMetadata,
                    autoPageActive = autoPageActive,
                    isNightTheme = isNightTheme,
                    style = style,
                    onClick = { onClick(ref) },
                    onLongClick = { onLongClick(ref) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    } else {
        val pages = buttons.chunked(buttonsPerPage)
        val pagerState = rememberPagerState(pageCount = { pages.size })
        HorizontalPager(
            state = pagerState,
            modifier = modifier.fillMaxWidth()
        ) { page ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                pages[page].forEach { ref ->
                    ReadMenuButton(
                        ref = ref,
                        customButtonMetadata = customButtonMetadata,
                        autoPageActive = autoPageActive,
                        isNightTheme = isNightTheme,
                        style = style,
                        onClick = { onClick(ref) },
                        onLongClick = { onLongClick(ref) },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(buttonsPerPage - pages[page].size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ReadMenuButton(
    ref: ReadMenuButtonConfig.ButtonRef,
    customButtonMetadata: Map<Long, ReadMenuCustomButton>,
    autoPageActive: Boolean,
    isNightTheme: Boolean,
    style: AppDialogStyle,
    onClick: () -> Unit,
    onLongClick: () -> Boolean,
    modifier: Modifier = Modifier
) {
    val title = readMenuButtonTitle(ref, customButtonMetadata, isNightTheme)
    val iconRes = readMenuButtonIconRes(ref, autoPageActive, isNightTheme)
    val customIconPath = if (ref.type == ReadMenuButtonConfig.TYPE_CUSTOM) {
        ref.id.toLongOrNull()?.let { customButtonMetadata[it]?.iconPath }
    } else null

    val soft = AppAppearance.isNeumorphism(LocalContext.current)
    val interaction = remember(soft) { if (soft) MutableInteractionSource() else null }
    val pressed = interaction?.collectIsPressedAsState()?.value == true
    ReadMenuActionTile(
        title = translatedUiText(title),
        style = style,
        recessed = pressed,
        modifier = modifier.combinedClickable(
            interactionSource = interaction,
            indication = if (soft) null else LocalIndication.current,
            onClick = onClick,
            onLongClick = { onLongClick() }
        ),
    ) {
        AndroidView(
            factory = { context ->
                AppCompatImageView(context).apply {
                    layoutParams = android.view.ViewGroup.LayoutParams(22.dpToPx(), 22.dpToPx())
                    scaleType = ImageView.ScaleType.CENTER_INSIDE
                    setImageDrawable(
                        ReadMenuButtonIconHelper.drawable(context, ref, iconRes, customIconPath)
                    )
                    setColorFilter(style.primaryText.toArgb(), PorterDuff.Mode.SRC_IN)
                }
            },
            update = { imageView ->
                imageView.setImageDrawable(
                    ReadMenuButtonIconHelper.drawable(imageView.context, ref, iconRes, customIconPath)
                )
                imageView.setColorFilter(style.primaryText.toArgb(), PorterDuff.Mode.SRC_IN)
            },
            onRelease = { it.releaseComposeImage() },
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun ReadMenuActionTile(
    title: String,
    style: AppDialogStyle,
    modifier: Modifier,
    recessed: Boolean = false,
    icon: @Composable () -> Unit
) {
    val soft = AppAppearance.isNeumorphism(LocalContext.current)
    val radiusPx = with(LocalDensity.current) { style.actionRadius.coerceAtMost(9.dp).toPx() }
    val shadowInset = if (soft) 6.dp * AppAppearance.reliefStyle.gutter else 0.dp
    Column(
        modifier = modifier
            .then(
                if (soft) Modifier
                    .softReliefBackground(style.surface.toArgb(), radiusPx, recessed, keepRaisedGutter = true)
                else Modifier
            )
            .padding(horizontal = shadowInset, vertical = minOf(shadowInset, 3.dp))
            .heightIn(min = READ_MENU_TOUCH_SIZE)
            .padding(horizontal = 6.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        icon()
        Text(
            text = title,
            color = style.primaryText,
            fontSize = 12.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(top = 3.dp)
                .fillMaxWidth()
        )
    }
}

@Composable
fun ReadMenuDivider(
    style: AppDialogStyle,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(0.5.dp)
            .background(style.stroke.copy(alpha = 0.3f))
    )
}

@Composable
private fun readMenuButtonTitle(
    ref: ReadMenuButtonConfig.ButtonRef,
    customButtonMetadata: Map<Long, ReadMenuCustomButton>,
    isNightTheme: Boolean
): String {
    ref.titleOverride.trim().takeIf { it.isNotBlank() }?.let { return it }
    return when (ref.type) {
        ReadMenuButtonConfig.TYPE_CUSTOM -> {
            ref.id.toLongOrNull()
                ?.let { customButtonMetadata[it]?.displayName() }
                ?: ref.id
        }
        else -> when (ref.id) {
            ReadMenuButtonConfig.Builtin.SEARCH -> "搜索"
            ReadMenuButtonConfig.Builtin.AUTO_PAGE -> "自动"
            ReadMenuButtonConfig.Builtin.REPLACE_RULE -> "替换"
            ReadMenuButtonConfig.Builtin.NIGHT_THEME ->
                io.legado.app.ui.widget.compose.translatedUiString(
                    if (isNightTheme) R.string.theme_day_short else R.string.theme_night_short
                )
            ReadMenuButtonConfig.Builtin.CATALOG -> "目录"
            ReadMenuButtonConfig.Builtin.READ_ALOUD -> "朗读"
            ReadMenuButtonConfig.Builtin.READ_STYLE -> "界面"
            ReadMenuButtonConfig.Builtin.SETTING -> "设置"
            ReadMenuButtonConfig.Builtin.READ_ASSISTANT -> "助手"
            ReadMenuButtonConfig.Builtin.AI_SUMMARY -> "AI"
            ReadMenuButtonConfig.Builtin.PARAGRAPH_RULES -> "段落"
            ReadMenuButtonConfig.Builtin.BUBBLE -> "气泡"
            ReadMenuButtonConfig.Builtin.CHARACTERS -> "角色"
            else -> ref.id
        }
    }
}

private fun readMenuButtonIconRes(
    ref: ReadMenuButtonConfig.ButtonRef,
    autoPageActive: Boolean,
    isNightTheme: Boolean
): Int {
    if (ref.type == ReadMenuButtonConfig.TYPE_CUSTOM) return R.drawable.ic_custom
    return when (ref.id) {
        ReadMenuButtonConfig.Builtin.SEARCH -> R.drawable.ic_search
        ReadMenuButtonConfig.Builtin.AUTO_PAGE -> {
            if (autoPageActive) R.drawable.ic_auto_page_stop else R.drawable.ic_auto_page
        }
        ReadMenuButtonConfig.Builtin.REPLACE_RULE -> R.drawable.ic_find_replace
        ReadMenuButtonConfig.Builtin.NIGHT_THEME -> {
            if (isNightTheme) R.drawable.ic_daytime else R.drawable.ic_brightness
        }
        ReadMenuButtonConfig.Builtin.CATALOG -> R.drawable.ic_toc
        ReadMenuButtonConfig.Builtin.READ_ALOUD -> R.drawable.ic_read_aloud
        ReadMenuButtonConfig.Builtin.READ_STYLE -> R.drawable.ic_interface_setting
        ReadMenuButtonConfig.Builtin.SETTING -> R.drawable.ic_settings
        ReadMenuButtonConfig.Builtin.READ_ASSISTANT -> R.drawable.ic_bottom_ai_assistant
        ReadMenuButtonConfig.Builtin.AI_SUMMARY -> R.drawable.ic_bottom_ai
        ReadMenuButtonConfig.Builtin.PARAGRAPH_RULES -> R.drawable.ic_code
        ReadMenuButtonConfig.Builtin.BUBBLE -> R.drawable.ic_bubble_chart
        ReadMenuButtonConfig.Builtin.CHARACTERS -> R.drawable.ic_bottom_person
        else -> R.drawable.ic_custom
    }
}

@Composable
private fun buildOverflowActions(
    state: ReadMenuTitleBarState,
    actions: ReadMenuTitleBarActions,
    chapterState: ReadMenuActionBarState?,
    chapterActions: ReadMenuActionBarActions,
    stockOverflow: List<ReadMenuButtonConfig.ButtonRef>,
    isNightTheme: Boolean,
    onStockOverflowClick: (ReadMenuButtonConfig.ButtonRef) -> Unit
): List<ModernActionPopup.Action> = buildList {
    add(ModernActionPopup.Action(title = stringResource(R.string.refresh), invoke = actions.onRefreshClick))
    add(ModernActionPopup.Action(title = stringResource(R.string.update_toc), invoke = actions.onUpdateTocClick))

    if (!state.isLocalBook) {
        add(ModernActionPopup.Action(
            title = stringResource(R.string.reader_toolbar_switch_source),
            invoke = actions.onChangeSourceClick
        ))
        add(ModernActionPopup.Action(
            title = stringResource(R.string.reader_toolbar_switch_chapter_source),
            invoke = actions.onChangeSourceLongClick
        ))
        add(ModernActionPopup.Action(
            title = stringResource(R.string.reader_toolbar_refresh_options),
            invoke = actions.onRefreshLongClick
        ))
        add(ModernActionPopup.Action(
            title = stringResource(R.string.offline_cache),
            invoke = actions.onCacheClick
        ))
    }
    if (chapterState != null) {
        addAll(sourceMenuActions(chapterState, chapterActions, state.isLocalBook))
    }

    if (!state.isEpub) {
        add(ModernActionPopup.Action(title = stringResource(R.string.edit_content), invoke = actions.onEditContentClick))
    }
    add(ModernActionPopup.Action(title = stringResource(R.string.reader_page_mode_book), invoke = actions.onPageAnimClick))
    add(ModernActionPopup.Action(title = stringResource(R.string.read_menu_edit), invoke = actions.onMenuEditClick))
    for (ref in stockOverflow) {
        val title = when (ref.id) {
            ReadMenuButtonConfig.Builtin.AUTO_PAGE -> stringResource(R.string.reader_toolbar_auto_page)
            ReadMenuButtonConfig.Builtin.REPLACE_RULE -> stringResource(R.string.menu_replace_rule)
            ReadMenuButtonConfig.Builtin.CHARACTERS -> stringResource(R.string.listen_characters)
            ReadMenuButtonConfig.Builtin.PARAGRAPH_RULES -> stringResource(R.string.paragraph_rule)
            ReadMenuButtonConfig.Builtin.BUBBLE -> stringResource(R.string.package_sync_task_type_bubble)
            ReadMenuButtonConfig.Builtin.READ_ASSISTANT -> stringResource(R.string.reader_toolbar_assistant)
            ReadMenuButtonConfig.Builtin.AI_SUMMARY -> stringResource(R.string.reader_toolbar_ai_summary)
            else -> readMenuButtonTitle(ref, emptyMap(), isNightTheme)
        }
        add(ModernActionPopup.Action(title = title, invoke = { onStockOverflowClick(ref) }))
    }
    if (!state.isLocalBook) {
        add(ModernActionPopup.Action(
            title = stringResource(R.string.get_book_progress),
            invoke = actions.onGetProgressClick
        ))
        add(ModernActionPopup.Action(
            title = stringResource(R.string.cover_book_progress),
            invoke = actions.onCoverProgressClick
        ))
    }
    if (!state.isEpub) {
        add(ModernActionPopup.Action(title = stringResource(R.string.reverse_content), invoke = actions.onReverseContentClick))
    }
    add(ModernActionPopup.Action(title = stringResource(R.string.simulated_reading), invoke = actions.onSimulatedReadingClick))
    if (state.supportsReplaceRules) {
        val isReplaceEnabled = io.legado.app.model.ReadBook.book?.getUseReplaceRule() == true
        add(ModernActionPopup.Action(
            title = stringResource(R.string.replace_rule_title),
            checked = isReplaceEnabled,
            persistent = true,
            invoke = actions.onChangeReplaceRuleClick
        ))
    }
    if (!state.isEpub) {
        val isSameTitleRemoved = io.legado.app.model.ReadBook.curTextChapter?.sameTitleRemoved == true
        add(ModernActionPopup.Action(
            title = stringResource(R.string.same_title_removed),
            checked = isSameTitleRemoved,
            persistent = true,
            invoke = actions.onSameTitleRemovedClick
        ))
        val isReSegment = io.legado.app.model.ReadBook.book?.getReSegment() == true
        add(ModernActionPopup.Action(
            title = stringResource(R.string.re_segment),
            checked = isReSegment,
            persistent = true,
            invoke = actions.onReSegmentClick
        ))
        add(ModernActionPopup.Action(title = stringResource(R.string.image_style), invoke = actions.onImageStyleClick))
        add(ModernActionPopup.Action(
            title = stringResource(R.string.paragraph_rule_manage),
            invoke = actions.onParagraphRuleClick
        ))
    }
    add(ModernActionPopup.Action(
        title = stringResource(R.string.highlight_rule_manage),
        invoke = actions.onHighlightRuleClick
    ))
    if (!state.isEpub) {
        add(ModernActionPopup.Action(
            title = stringResource(R.string.effective_replaces),
            invoke = actions.onEffectiveReplacesClick
        ))
    }
    add(ModernActionPopup.Action(title = stringResource(R.string.log), invoke = actions.onLogClick))
    add(ModernActionPopup.Action(title = stringResource(R.string.help), invoke = actions.onHelpClick))
}
