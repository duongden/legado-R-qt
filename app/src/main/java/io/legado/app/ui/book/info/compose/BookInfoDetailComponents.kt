package io.legado.app.ui.book.info.compose

import io.legado.app.ui.widget.compose.translatedUiText

import io.legado.app.ui.widget.compose.translatedText
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.ImageView
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import io.legado.app.ui.widget.compose.translatedUiString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.legado.app.ui.widget.compose.AppManagementPalette
import io.legado.app.ui.widget.compose.BookCoverImage
import io.legado.app.ui.widget.compose.releaseComposeImage
import io.legado.app.R
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.BookInfoQuickActionConfig
import io.legado.app.help.config.BookInfoAccentPreset
import io.legado.app.help.config.BookInfoQuickActionItem
import io.legado.app.help.config.BookInfoQuickActionType
import io.legado.app.help.book.BookCloudEntryMode
import io.legado.app.help.webView.WebJsExtensions.Companion.getInjectionString
import io.legado.app.lib.theme.appearance.AppAppearance
import io.legado.app.lib.theme.themeTabBackgroundColorOrDefault
import io.legado.app.lib.theme.usesDefaultAppColors
import io.legado.app.ui.association.OnLineImportActivity
import io.legado.app.ui.book.info.BookInfoUseWebHost
import io.legado.app.ui.book.info.BookInfoTocPhase
import io.legado.app.ui.book.info.BookInfoWebIntroDocument
import io.legado.app.ui.book.info.BookInfoWebIntroHeightScheduler
import io.legado.app.ui.book.info.BookInfoWebIntroLifecycle
import io.legado.app.ui.book.info.createBookInfoMarkwon
import io.legado.app.ui.widget.image.CoverImageView
import io.legado.app.help.GlideImageGetter
import io.legado.app.help.TextViewTagHandler
import io.legado.app.utils.ColorUtils
import io.legado.app.utils.dpToPx
import io.legado.app.utils.openUrl
import io.legado.app.utils.setHtml
import io.legado.app.utils.setMarkdown
import kotlinx.coroutines.delay
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt

@Immutable
data class BookInfoChapterUi(
    val index: Int,
    val title: String,
    val isVolume: Boolean = false
)

@Immutable
data class BookInfoUiState(
    val bookUrl: String = "",
    val sourceUrl: String = "",
    val name: String = "",
    val author: String = "",
    val originName: String = "",
    val latestChapterTitle: String = "",
    val readTimeText: String = "",
    val coverPath: String? = null,
    val intro: String = "",
    val kinds: List<String> = emptyList(),
    val customTags: List<String> = emptyList(),
    val groupText: String = "",
    val tocText: String = "",
    val tocLoadPhase: BookInfoTocPhase = BookInfoTocPhase.NOT_LOADED,
    val chapterCount: Int = 0,
    val chapterPreview: List<BookInfoChapterUi> = emptyList(),
    val currentChapterIndex: Int = -1,
    val currentChapterTitle: String = "",
    val currentChapterPreview: List<BookInfoChapterUi> = emptyList(),
    val aiImageCount: Int = 0,
    val aiImagePaths: List<String> = emptyList(),
    val inBookshelf: Boolean = false,
    val hasCustomButton: Boolean = false,
    val hasSourceLogin: Boolean = false,
    val hasBookSource: Boolean = false,
    val canChangeSource: Boolean = false,
    val canUpdate: Boolean = true,
    val isLocal: Boolean = false,
    val isLocalTxt: Boolean = false,
    val splitLongChapters: Boolean = false,
    val confirmRemoval: Boolean = true,
    val cloudEntryMode: BookCloudEntryMode = BookCloudEntryMode.CACHE_PACKAGE,
    val loading: Boolean = false
) {
    val canScheduleUpdate: Boolean get() = inBookshelf && hasBookSource
}

@Immutable
data class BookInfoActions(
    val onBack: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onRefreshToc: () -> Unit = {},
    val onShare: () -> Unit = {},
    val onPin: () -> Unit = {},
    val onUploadLocal: () -> Unit = {},
    val onShowLog: () -> Unit = {},
    val onSplitLongChapters: (Boolean) -> Unit = {},
    val onConfirmRemovalChanged: (Boolean) -> Unit = {},
    val onRead: () -> Unit = {},
    val onShelf: () -> Unit = {},
    val onChangeCover: () -> Unit = {},
    val onPreviewCover: () -> Unit = {},
    val onAuthorClick: () -> Unit = {},
    val onAuthorLongClick: () -> Unit = {},
    val onNameClick: () -> Unit = {},
    val onNameLongClick: () -> Unit = {},
    val onEditBookInfo: () -> Unit = {},
    val onBookNames: () -> Unit = {},
    val onChangeSource: () -> Unit = {},
    val onEditSource: () -> Unit = {},
    val onChangeGroup: () -> Unit = {},
    val onOpenToc: () -> Unit = {},
    val onOpenChapter: (BookInfoChapterUi) -> Unit = {},
    val onOpenAiGallery: () -> Unit = {},
    val onCustomButton: () -> Unit = {},
    val onLogin: () -> Unit = {},
    val onCloudBackup: () -> Unit = {},
    val onOpenLibraryContainer: () -> Unit = {},
    val onBookAutoTask: () -> Unit = {},
    val onAllowUpdateChanged: (Boolean) -> Unit = {},
    val onSetSourceVariable: () -> Unit = {},
    val onSetBookVariable: () -> Unit = {},
    val onCopyBookUrl: () -> Unit = {},
    val onCopyTocUrl: () -> Unit = {},
    val onClearCache: () -> Unit = {},
    val onSetupWebIntro: (WebView) -> Unit = {},
    val onRefreshEnabledChanged: (Boolean) -> Unit = {},
    val onIntroButtonClick: (String, String) -> Unit = { _, _ -> },
    val onIntroImageClick: (String) -> Unit = {},
    val onIntroImageLongClick: (String) -> Unit = {}
)

@Immutable
data class BookInfoComposeColors(
    val contentBackground: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val accent: Color,
    val accentContainer: Color,
    val actionText: Color
)

@Immutable
data class BookInfoComposeMetrics(
    val panelRadius: Dp,
    val actionRadius: Dp
)

@Immutable
data class BookInfoComposeStyle(
    val colors: BookInfoComposeColors,
    val metrics: BookInfoComposeMetrics
)

internal enum class BookInfoMetricPreviewType {
    Source,
    Toc,
    Gallery
}

internal data class BookInfoMetricPreview(
    val type: BookInfoMetricPreviewType,
    val anchorBounds: Rect
)

@Composable
internal fun bookInfoPageStyle(
    palette: AppManagementPalette,
    preset: BookInfoAccentPreset
): BookInfoComposeStyle {
    val context = LocalContext.current
    val colors = palette.settings
    val override = if (AppAppearance.isEnabled(context) || AppConfig.isEInkMode) null else {
        preset.color(AppConfig.isNightTheme)
    }
    val accent = override?.let { Color(it) } ?: colors.accent
    val onAccent = when {
        override == null -> colors.onAccent
        ColorUtils.isColorLight(override) -> Color(0xff202124)
        else -> Color.White
    }
    return BookInfoComposeStyle(
        colors = BookInfoComposeColors(
            contentBackground = colors.page,
            surface = colors.page,
            surfaceVariant = palette.miuix.surfaceVariant,
            primaryText = colors.primaryText,
            secondaryText = colors.secondaryText,
            accent = accent,
            accentContainer = if (override == null && context.usesDefaultAppColors()) {
                Color(context.themeTabBackgroundColorOrDefault())
            } else accent.copy(alpha = 0.10f),
            actionText = onAccent
        ),
        metrics = BookInfoComposeMetrics(
            panelRadius = palette.miuix.panelRadius ?: 18.dp,
            actionRadius = palette.miuix.actionRadius ?: 12.dp
        )
    )
}

@Composable
internal fun BookInfoStatusStrip(
    state: BookInfoUiState,
    actions: BookInfoActions,
    style: BookInfoComposeStyle,
    configVersion: Int,
    onSelectCloudEntry: () -> Unit,
    onPreviewStart: (BookInfoMetricPreview) -> Unit,
    onPreviewEnd: () -> Unit
) {
    val configuredItems = remember(configVersion) { BookInfoQuickActionConfig.load() }
    val configuredActions = configuredItems.mapNotNull { item ->
        item.toQuickActionUi(state, actions, onSelectCloudEntry)
    }
    val quickActions = configuredActions.ifEmpty {
        BookInfoQuickActionConfig.defaults().mapNotNull { item ->
            item.toQuickActionUi(state, actions, onSelectCloudEntry)
        }
    }
    BookInfoUtilityGrid(quickActions.size) { index, modifier ->
        val action = quickActions[index]
        BookInfoUtilityButton(
            action = action,
            modifier = modifier,
            style = style,
            onLongPressStart = { bounds ->
                action.previewType?.let { onPreviewStart(BookInfoMetricPreview(it, bounds)) }
            },
            onPressEnd = onPreviewEnd
        )
    }
}

private data class BookInfoQuickActionUi(
    val icon: Int,
    val label: String,
    val previewType: BookInfoMetricPreviewType? = null,
    val onClick: () -> Unit
)

@Composable
private fun BookInfoQuickActionItem.toQuickActionUi(
    state: BookInfoUiState,
    actions: BookInfoActions,
    onSelectCloudEntry: () -> Unit
): BookInfoQuickActionUi? {
    if (!enabled) return null
    val label = alias.ifBlank { type.editorTitle() }
    return when (type) {
        BookInfoQuickActionType.SOURCE -> if (state.canChangeSource) {
            BookInfoQuickActionUi(R.drawable.ic_cfg_source, label, BookInfoMetricPreviewType.Source, actions.onChangeSource)
        } else null
        BookInfoQuickActionType.TOC ->
            BookInfoQuickActionUi(R.drawable.ic_toc, label, BookInfoMetricPreviewType.Toc, actions.onOpenToc)
        BookInfoQuickActionType.GALLERY ->
            BookInfoQuickActionUi(R.drawable.ic_image, label, BookInfoMetricPreviewType.Gallery, actions.onOpenAiGallery)
        BookInfoQuickActionType.GROUP ->
            BookInfoQuickActionUi(R.drawable.ic_groups, label, onClick = actions.onChangeGroup)
        BookInfoQuickActionType.CLOUD ->
            BookInfoQuickActionUi(R.drawable.ic_outline_cloud_24, label, onClick = onSelectCloudEntry)
        BookInfoQuickActionType.CUSTOM_BUTTON -> if (state.hasCustomButton) {
            val customLabel = BookInfoQuickActionConfig.customButtonAlias(state.sourceUrl).ifBlank { label }
            BookInfoQuickActionUi(R.drawable.ic_menu, customLabel, onClick = actions.onCustomButton)
        } else null
        BookInfoQuickActionType.EDIT_INFO ->
            BookInfoQuickActionUi(R.drawable.ic_edit, label, onClick = actions.onEditBookInfo)
        BookInfoQuickActionType.SHELF ->
            BookInfoQuickActionUi(R.drawable.ic_book_last, label, onClick = actions.onShelf)
        BookInfoQuickActionType.READ ->
            BookInfoQuickActionUi(R.drawable.ic_book_last, label, onClick = actions.onRead)
        BookInfoQuickActionType.REFRESH ->
            BookInfoQuickActionUi(R.drawable.ic_refresh_black_24dp, label, onClick = actions.onRefresh)
    }
}

@Composable
private fun BookInfoUtilityButton(
    action: BookInfoQuickActionUi,
    modifier: Modifier,
    style: BookInfoComposeStyle,
    onLongPressStart: (Rect) -> Unit,
    onPressEnd: () -> Unit
) {
    var bounds by remember { mutableStateOf<Rect?>(null) }
    val button = modifier.heightIn(min = 56.dp).clip(RoundedCornerShape(style.metrics.actionRadius))
    val interaction = if (action.previewType == null) {
        Modifier.clickable(role = Role.Button, onClick = action.onClick)
    } else {
        val activate by rememberUpdatedState(action.onClick)
        val onStart by rememberUpdatedState(onLongPressStart)
        val onEnd by rememberUpdatedState(onPressEnd)
        Modifier
            .onGloballyPositioned { bounds = it.boundsInRoot() }
            .pointerInput(action.previewType) {
                detectTapGestures(
                    onTap = { activate() },
                    onLongPress = { bounds?.let(onStart) },
                    onPress = {
                        try {
                            awaitRelease()
                        } finally {
                            onEnd()
                        }
                    }
                )
            }
            .semantics(mergeDescendants = true) {
                role = Role.Button
                onClick { activate(); true }
            }
    }
    Column(
        modifier = button.then(interaction).padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(painterResource(action.icon), null, tint = style.colors.accent, modifier = Modifier.size(20.dp))
        Text(action.label, color = style.colors.primaryText, fontSize = 12.sp,
            lineHeight = 16.sp, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun BookInfoMetricPreviewOverlay(
    preview: BookInfoMetricPreview,
    state: BookInfoUiState,
    style: BookInfoComposeStyle,
    rootSize: IntSize,
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    if (rootSize.width <= 0 || rootSize.height <= 0) return
    val density = LocalDensity.current
    val visibleState = remember(preview) {
        MutableTransitionState(false).apply { targetState = true }
    }
    LaunchedEffect(visible) {
        visibleState.targetState = visible
    }
    val transition = updateTransition(visibleState, label = "bookInfoMetricPreview")
    val preferredHeight = when (preview.type) {
        BookInfoMetricPreviewType.Source -> 188.dp
        BookInfoMetricPreviewType.Toc -> 318.dp
        BookInfoMetricPreviewType.Gallery -> 238.dp
    }
    val paddingPx = with(density) { 16.dp.toPx() }
    val gapPx = with(density) { 10.dp.toPx() }
    val rootWidthPx = rootSize.width.toFloat()
    val rootHeightPx = rootSize.height.toFloat()
    val availableWidthPx = (rootWidthPx - paddingPx * 2)
        .coerceAtLeast(with(density) { 180.dp.toPx() })
    val availableHeightPx = (rootHeightPx - paddingPx * 2)
        .coerceAtLeast(with(density) { 120.dp.toPx() })
    val preferredHeightPx = with(density) { preferredHeight.toPx() }
        .coerceAtMost(availableHeightPx)
    val popupWidthPx = availableWidthPx
        .coerceAtMost(with(density) { 340.dp.toPx() })
    val anchor = preview.anchorBounds
    val maxY = (rootHeightPx - preferredHeightPx - paddingPx).coerceAtLeast(paddingPx)
    val aboveY = anchor.top - preferredHeightPx - gapPx
    val belowY = anchor.bottom + gapPx
    val shouldPlaceAbove = aboveY >= paddingPx || rootHeightPx - belowY < preferredHeightPx
    val rawY = if (shouldPlaceAbove && aboveY >= paddingPx) aboveY else belowY
    val y = rawY.coerceIn(paddingPx, maxY)
    val maxX = (rootWidthPx - popupWidthPx - paddingPx).coerceAtLeast(paddingPx)
    val x = (anchor.center.x - popupWidthPx / 2f).coerceIn(paddingPx, maxX)
    val animatedX by transition.animateFloat(
        transitionSpec = { tween(durationMillis = 170, easing = FastOutSlowInEasing) },
        label = "metricPreviewX"
    ) { shown -> if (shown) x else anchor.left }
    val animatedY by transition.animateFloat(
        transitionSpec = { tween(durationMillis = 170, easing = FastOutSlowInEasing) },
        label = "metricPreviewY"
    ) { shown -> if (shown) y else anchor.top }
    val animatedWidth by transition.animateFloat(
        transitionSpec = { tween(durationMillis = 170, easing = FastOutSlowInEasing) },
        label = "metricPreviewWidth"
    ) { shown -> if (shown) popupWidthPx else anchor.width }
    val animatedHeight by transition.animateFloat(
        transitionSpec = { tween(durationMillis = 170, easing = FastOutSlowInEasing) },
        label = "metricPreviewHeight"
    ) { shown -> if (shown) preferredHeightPx else anchor.height }
    val contentAlpha by transition.animateFloat(
        transitionSpec = { tween(durationMillis = 120, easing = FastOutSlowInEasing) },
        label = "metricPreviewAlpha"
    ) { shown -> if (shown) 1f else 0f }
    val previewProgress by transition.animateFloat(
        transitionSpec = { tween(durationMillis = 170, easing = FastOutSlowInEasing) },
        label = "metricPreviewProgress"
    ) { shown -> if (shown) 1f else 0f }
    Box(modifier = modifier) {
        BookInfoMetricPreviewCard(
            preview = preview,
            state = state,
            style = style,
            contentAlpha = contentAlpha,
            contentReady = visible && previewProgress > 0.96f,
            modifier = Modifier
                .offset { IntOffset(animatedX.roundToInt(), animatedY.roundToInt()) }
                .width(with(density) { animatedWidth.toDp() })
                .height(with(density) { animatedHeight.toDp() })
        )
    }
}

@Composable
private fun BookInfoMetricPreviewCard(
    preview: BookInfoMetricPreview,
    state: BookInfoUiState,
    style: BookInfoComposeStyle,
    contentAlpha: Float,
    contentReady: Boolean,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(style.metrics.panelRadius)
    Box(
        modifier = modifier
            .shadow(14.dp, shape, clip = false)
            .clip(shape)
            .background(style.colors.surface.copy(alpha = 0.97f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .graphicsLayer { alpha = contentAlpha }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (preview.type) {
                BookInfoMetricPreviewType.Source -> BookInfoSourcePreview(state, style)
                BookInfoMetricPreviewType.Toc -> BookInfoTocMetricPreview(state, style)
                BookInfoMetricPreviewType.Gallery -> {
                    BookInfoGalleryMetricPreview(state, style, contentReady)
                }
            }
        }
    }
}

@Composable
private fun BookInfoSourcePreview(
    state: BookInfoUiState,
    style: BookInfoComposeStyle
) {
    BookInfoPreviewTitle("书源详情", style)
    BookInfoPreviewLine(translatedUiString(R.string.book_source), translatedText(state.originName.cleanBookInfoValue()), style)
    BookInfoPreviewLine("书名", translatedText(state.name), style)
    BookInfoPreviewLine("作者", translatedText(state.author), style)
}

@Composable
private fun BookInfoTocMetricPreview(
    state: BookInfoUiState,
    style: BookInfoComposeStyle
) {
    BookInfoPreviewTitle("目录预览", style)
    val currentTitle = state.currentChapterTitle.ifBlank { state.tocText.cleanBookInfoValue() }
    if (currentTitle.isNotBlank()) {
        BookInfoPreviewLine("当前", translatedText(currentTitle, io.legado.app.utils.TranslateUtils.Kind.TITLE), style)
    }
    val chapters = state.currentChapterPreview.ifEmpty { state.chapterPreview.take(8) }
    if (chapters.isEmpty()) {
        Text(
            text = translatedUiString(state.tocLoadPhase.emptyMessageRes),
            color = style.colors.secondaryText,
            fontSize = 13.sp
        )
    } else {
        chapters.forEach { chapter ->
            val selected = chapter.index == state.currentChapterIndex
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "#${chapter.index + 1}",
                    color = if (selected) style.colors.accent else style.colors.secondaryText,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                )
                Text(
                    text = translatedText(chapter.title, io.legado.app.utils.TranslateUtils.Kind.TITLE),
                    color = if (selected) style.colors.primaryText else style.colors.secondaryText,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun BookInfoGalleryMetricPreview(
    state: BookInfoUiState,
    style: BookInfoComposeStyle,
    contentReady: Boolean
) {
    BookInfoPreviewTitle("图库预览", style)
    if (state.aiImagePaths.isEmpty()) {
        Text(
            text = translatedUiString(R.string.ai_image_gallery_empty),
            color = style.colors.secondaryText,
            fontSize = 13.sp
        )
    } else {
        Text(
            text = "共 ${state.aiImageCount} 张",
            color = style.colors.secondaryText,
            fontSize = 12.5.sp
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            state.aiImagePaths.take(3).forEach { path ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(0.78f)
                        .clip(RoundedCornerShape(style.metrics.actionRadius))
                        .background(style.colors.surfaceVariant.copy(alpha = 0.72f))
                ) {
                    if (contentReady) {
                        BookInfoPreviewImage(
                            path = path,
                            style = style,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BookInfoPreviewTitle(
    text: String,
    style: BookInfoComposeStyle
) {
    Text(
        text = translatedUiText(text),
        color = style.colors.primaryText,
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun BookInfoPreviewLine(
    label: String,
    value: String,
    style: BookInfoComposeStyle
) {
    if (value.isBlank()) return
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = translatedUiText(label),
            color = style.colors.accent,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = value,
            color = style.colors.primaryText,
            fontSize = 13.5.sp,
            lineHeight = 18.sp
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BookInfoMoreActionSheet(
    state: BookInfoUiState,
    style: BookInfoComposeStyle,
    actions: BookInfoActions,
    onEditQuickActions: () -> Unit,
    onDismiss: () -> Unit,
    allowEditQuickActions: Boolean = true
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showCloudOptions by remember { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = style.metrics.panelRadius, topEnd = style.metrics.panelRadius),
        containerColor = style.colors.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = translatedUiString(if (showCloudOptions) R.string.book_cloud_entry_mode else R.string.more),
                color = style.colors.primaryText,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(bottom = 6.dp)
            )
            if (showCloudOptions) {
                BookInfoToggleActionItem(
                    text = translatedUiString(R.string.book_cloud_cache_package_mode),
                    checked = state.cloudEntryMode == BookCloudEntryMode.CACHE_PACKAGE,
                    style = style
                ) {
                    onDismiss()
                    actions.onCloudBackup()
                }
                BookInfoToggleActionItem(
                    text = translatedUiString(R.string.book_cloud_library_chapter_mode),
                    checked = state.cloudEntryMode == BookCloudEntryMode.LIBRARY_CHAPTER,
                    style = style
                ) {
                    onDismiss()
                    actions.onOpenLibraryContainer()
                }
                BookInfoMoreActionItem(translatedUiString(R.string.back), style) {
                    showCloudOptions = false
                }
            } else {
                BookInfoMoreActionItem(translatedUiString(R.string.book_info_manage), style) {
                    onDismiss()
                    context.startActivity(Intent(context, io.legado.app.ui.config.BookInfoManageActivity::class.java))
                }
                BookInfoMoreActionItem(translatedUiString(R.string.share), style) {
                    onDismiss()
                    actions.onShare()
                }
                if (state.inBookshelf) {
                    BookInfoMoreActionItem(translatedUiString(R.string.to_top), style) {
                        onDismiss()
                        actions.onPin()
                    }
                }
                if (state.isLocal) {
                    BookInfoMoreActionItem(translatedUiString(R.string.upload_to_remote), style) {
                        onDismiss()
                        actions.onUploadLocal()
                    }
                }
                if (state.isLocalTxt) {
                    BookInfoToggleActionItem(translatedUiString(R.string.split_long_chapter), state.splitLongChapters, style) {
                        onDismiss()
                        actions.onSplitLongChapters(!state.splitLongChapters)
                    }
                }
                if (state.inBookshelf) {
                    BookInfoToggleActionItem(translatedUiString(R.string.delete_alert), state.confirmRemoval, style) {
                        actions.onConfirmRemovalChanged(!state.confirmRemoval)
                    }
                }
                BookInfoMoreActionItem(translatedUiString(R.string.log), style) {
                    onDismiss()
                    actions.onShowLog()
                }
                if (state.hasSourceLogin) {
                    BookInfoMoreActionItem(translatedUiString(R.string.login), style) {
                        onDismiss()
                        actions.onLogin()
                    }
                }
                BookInfoMoreActionItem(translatedUiString(R.string.book_cloud_entry_mode), style) {
                    showCloudOptions = true
                }
                if (state.canScheduleUpdate) {
                    BookInfoMoreActionItem(translatedUiString(R.string.auto_task_book_update), style) {
                        onDismiss()
                        actions.onBookAutoTask()
                    }
                }
                if (allowEditQuickActions) {
                    BookInfoMoreActionItem(translatedUiString(R.string.book_info_quick_action_edit), style) {
                        onEditQuickActions()
                    }
                }
                if (state.hasBookSource) {
                    BookInfoMoreActionItem(translatedUiString(R.string.edit_source), style) {
                        onDismiss()
                        actions.onEditSource()
                    }
                    BookInfoToggleActionItem(
                        text = translatedUiString(R.string.allow_update),
                        checked = state.canUpdate,
                        style = style
                    ) {
                        actions.onAllowUpdateChanged(!state.canUpdate)
                    }
                }
                BookInfoMoreActionItem(translatedUiString(R.string.group_select), style) {
                    onDismiss()
                    actions.onChangeGroup()
                }
                BookInfoMoreActionItem(translatedUiString(R.string.book_info_edit), style) {
                    onDismiss()
                    actions.onEditBookInfo()
                }
                if (io.legado.app.utils.TranslateUtils.isAvailable()) {
                    BookInfoMoreActionItem(translatedUiString(R.string.book_names_title), style) {
                        onDismiss()
                        actions.onBookNames()
                    }
                }
                BookInfoMoreActionItem(translatedUiString(R.string.copy_book_url), style) {
                    onDismiss()
                    actions.onCopyBookUrl()
                }
                BookInfoMoreActionItem(translatedUiString(R.string.copy_toc_url), style) {
                    onDismiss()
                    actions.onCopyTocUrl()
                }
                BookInfoMoreActionItem(translatedUiString(R.string.set_source_variable), style) {
                    onDismiss()
                    actions.onSetSourceVariable()
                }
                BookInfoMoreActionItem(translatedUiString(R.string.set_book_variable), style) {
                    onDismiss()
                    actions.onSetBookVariable()
                }
                BookInfoMoreActionItem(
                    text = translatedUiString(R.string.clear_cache),
                    style = style,
                    danger = true
                ) {
                    onDismiss()
                    actions.onClearCache()
                }
                if (state.hasCustomButton) {
                    BookInfoMoreActionItem(translatedUiString(R.string.custom_button), style) {
                        onDismiss()
                        actions.onCustomButton()
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun BookInfoMoreActionItem(
    text: String,
    style: BookInfoComposeStyle,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    Text(
        text = translatedUiText(text),
        color = if (danger) Color(0xffd64545) else style.colors.primaryText,
        fontSize = 16.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(style.metrics.actionRadius))
            .background(style.colors.surfaceVariant.copy(alpha = 0.72f))
            .clickable(onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 16.dp, vertical = 13.dp)
    )
}

@Composable
private fun BookInfoToggleActionItem(
    text: String,
    checked: Boolean,
    style: BookInfoComposeStyle,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(style.metrics.actionRadius))
            .background(style.colors.surfaceVariant.copy(alpha = 0.72f))
            .clickable(onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = translatedUiText(text),
            color = style.colors.primaryText,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .then(
                    if (checked) {
                        Modifier.background(style.colors.accent)
                    } else {
                        Modifier.background(style.colors.secondaryText.copy(alpha = 0.22f))
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(style.colors.actionText)
                )
            }
        }
    }
}

@Composable
internal fun BookInfoCloudEntrySelectorDialog(
    state: BookInfoUiState,
    style: BookInfoComposeStyle,
    actions: BookInfoActions,
    onDismiss: () -> Unit
) {
    BookInfoCenterDialog(onDismiss = onDismiss, style = style) {
        Text(
            text = translatedUiString(R.string.book_cloud_entry_mode),
            color = style.colors.primaryText,
            fontSize = 19.sp,
            fontWeight = FontWeight.SemiBold
        )
        BookInfoCloudEntryModeRow(
            title = translatedUiString(R.string.book_cloud_cache_package_mode),
            summary = "从云端备份包上传、下载、用缓存入架",
            checked = state.cloudEntryMode == BookCloudEntryMode.CACHE_PACKAGE,
            style = style
        ) {
            onDismiss()
            actions.onCloudBackup()
        }
        BookInfoCloudEntryModeRow(
            title = translatedUiString(R.string.book_cloud_library_chapter_mode),
            summary = "阅读页显示云按钮，按当前章节切换书库正文",
            checked = state.cloudEntryMode == BookCloudEntryMode.LIBRARY_CHAPTER,
            style = style
        ) {
            onDismiss()
            actions.onOpenLibraryContainer()
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(onClick = onDismiss) {
                Text(text = translatedUiString(R.string.cancel), color = style.colors.secondaryText)
            }
        }
    }
}

@Composable
private fun BookInfoCloudEntryModeRow(
    title: String,
    summary: String,
    checked: Boolean,
    style: BookInfoComposeStyle,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(style.metrics.actionRadius))
            .background(style.colors.surfaceVariant.copy(alpha = 0.72f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = translatedUiText(title),
                color = if (checked) style.colors.accent else style.colors.primaryText,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = translatedUiText(summary),
                color = style.colors.secondaryText,
                fontSize = 12.5.sp,
                lineHeight = 17.sp
            )
        }
        if (checked) {
            Text(
                text = "✓",
                color = style.colors.accent,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun BookInfoCenterDialog(
    onDismiss: () -> Unit,
    style: BookInfoComposeStyle,
    content: @Composable ColumnScope.() -> Unit
) {
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.82f).dp
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 520.dp)
                .heightIn(max = maxHeight)
                .shadow(10.dp, RoundedCornerShape(style.metrics.panelRadius), clip = false)
                .clip(RoundedCornerShape(style.metrics.panelRadius))
                .background(style.colors.surface)
                .padding(horizontal = 18.dp, vertical = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}

@Composable
internal fun BookInfoQuickActionEditDialog(
    state: BookInfoUiState,
    style: BookInfoComposeStyle,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    var draft by remember { mutableStateOf(BookInfoQuickActionConfig.load()) }
    var customAlias by remember(state.sourceUrl) {
        mutableStateOf(BookInfoQuickActionConfig.customButtonAlias(state.sourceUrl))
    }
    BookInfoCenterDialog(onDismiss = onDismiss, style = style) {
        Text(
            text = translatedUiString(R.string.book_info_quick_action_edit),
            color = style.colors.primaryText,
            fontSize = 19.sp,
            fontWeight = FontWeight.SemiBold
        )
        draft.forEachIndexed { index, item ->
            BookInfoQuickActionEditRow(
                item = item,
                index = index,
                total = draft.size,
                state = state,
                customAlias = customAlias,
                style = style,
                onToggle = {
                    draft = draft.toMutableList().also { list ->
                        list[index] = item.copy(enabled = !item.enabled)
                    }
                },
                onAliasChange = { alias ->
                    if (item.type == BookInfoQuickActionType.CUSTOM_BUTTON) {
                        customAlias = alias
                    } else {
                        draft = draft.toMutableList().also { list ->
                            list[index] = item.copy(alias = alias)
                        }
                    }
                },
                onMoveUp = {
                    if (index > 0) {
                        draft = draft.toMutableList().also { list ->
                            val moved = list.removeAt(index)
                            list.add(index - 1, moved)
                        }
                    }
                },
                onMoveDown = {
                    if (index < draft.lastIndex) {
                        draft = draft.toMutableList().also { list ->
                            val moved = list.removeAt(index)
                            list.add(index + 1, moved)
                        }
                    }
                }
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = {
                    draft = BookInfoQuickActionConfig.defaults()
                    customAlias = ""
                }
            ) {
                Text(text = translatedUiString(R.string.reset), color = style.colors.secondaryText)
            }
            Spacer(modifier = Modifier.weight(1f))
            TextButton(onClick = onDismiss) {
                Text(text = translatedUiString(R.string.cancel), color = style.colors.secondaryText)
            }
            TextButton(
                onClick = {
                    BookInfoQuickActionConfig.save(draft)
                    BookInfoQuickActionConfig.saveCustomButtonAlias(state.sourceUrl, customAlias)
                    onSaved()
                    onDismiss()
                }
            ) {
                Text(text = translatedUiString(R.string.action_save), color = style.colors.accent)
            }
        }
    }
}

@Composable
private fun BookInfoQuickActionEditRow(
    item: BookInfoQuickActionItem,
    index: Int,
    total: Int,
    state: BookInfoUiState,
    customAlias: String,
    style: BookInfoComposeStyle,
    onToggle: () -> Unit,
    onAliasChange: (String) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit
) {
    val aliasValue = if (item.type == BookInfoQuickActionType.CUSTOM_BUTTON) customAlias else item.alias
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(style.metrics.actionRadius))
            .background(style.colors.surfaceVariant.copy(alpha = 0.72f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Checkbox(
                checked = item.enabled,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(
                    checkedColor = style.colors.accent,
                    uncheckedColor = style.colors.secondaryText
                )
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.type.editorTitle(),
                    color = style.colors.primaryText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                if (item.type == BookInfoQuickActionType.CUSTOM_BUTTON && state.sourceUrl.isNotBlank()) {
                    Text(
                        text = translatedUiString(R.string.book_info_quick_action_source_alias_hint),
                        color = style.colors.secondaryText,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            TextButton(onClick = onMoveUp, enabled = index > 0) {
                Text(text = translatedUiString(R.string.move_up))
            }
            TextButton(onClick = onMoveDown, enabled = index < total - 1) {
                Text(text = translatedUiString(R.string.move_down))
            }
        }
        OutlinedTextField(
            value = aliasValue,
            onValueChange = onAliasChange,
            singleLine = true,
            label = { Text(translatedUiString(R.string.book_info_quick_action_alias)) },
            placeholder = { Text(item.type.editorTitle()) },
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = style.colors.accent,
                focusedLabelColor = style.colors.accent,
                cursorColor = style.colors.accent,
                focusedTextColor = style.colors.primaryText,
                unfocusedTextColor = style.colors.primaryText,
                unfocusedBorderColor = style.colors.secondaryText.copy(alpha = 0.42f),
                unfocusedLabelColor = style.colors.secondaryText
            )
        )
    }
}

@Composable
private fun BookInfoQuickActionType.editorTitle(): String {
    return when (this) {
        BookInfoQuickActionType.SOURCE -> translatedUiString(R.string.change_origin)
        BookInfoQuickActionType.TOC -> translatedUiString(R.string.book_info_toc_label)
        BookInfoQuickActionType.GALLERY -> translatedUiString(R.string.book_info_gallery_label)
        BookInfoQuickActionType.GROUP -> translatedUiString(R.string.group_select)
        BookInfoQuickActionType.CLOUD -> translatedUiString(R.string.book_cloud_entry_mode)
        BookInfoQuickActionType.CUSTOM_BUTTON -> translatedUiString(R.string.custom_button)
        BookInfoQuickActionType.EDIT_INFO -> translatedUiString(R.string.book_info_edit)
        BookInfoQuickActionType.SHELF -> translatedUiString(R.string.bookshelf)
        BookInfoQuickActionType.READ -> translatedUiString(R.string.reading)
        BookInfoQuickActionType.REFRESH -> translatedUiString(R.string.refresh)
    }
}

@Composable
private fun BookInfoPreviewImage(
    path: String?,
    style: BookInfoComposeStyle,
    modifier: Modifier = Modifier
) {
    BookCoverImage(
        path = path,
        name = null,
        author = null,
        sourceOrigin = null,
        modifier = modifier,
        style = CoverImageView.CoverStyle.PREVIEW,
        fillBounds = true
    )
}

@Composable
private fun BookInfoRichIntro(
    rawIntro: String,
    sourceUrl: String,
    actions: BookInfoActions,
    style: BookInfoComposeStyle
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val currentActions by rememberUpdatedState(actions)
    var contentWidth by remember { mutableStateOf(0) }
    val fallbackImageWidth = remember(context) {
        (context.resources.displayMetrics.widthPixels - 44.dpToPx()).coerceAtLeast(1)
    }
    val imageMaxWidth = contentWidth.takeIf { it > 0 } ?: fallbackImageWidth
    val markwon = if (rawIntro.startsWith("<md>", ignoreCase = true)) {
        remember(context, sourceUrl, imageMaxWidth) {
            createBookInfoMarkwon(context, sourceUrl, imageMaxWidth)
        }
    } else null
    AndroidView(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { size ->
                if (contentWidth != size.width) contentWidth = size.width
            },
        factory = {
            TextView(it).apply {
                includeFontPadding = true
                textSize = 13.5f
                setLineSpacing(4f, 1f)
                setTextIsSelectable(true)
            }
        },
        update = { textView ->
            textView.setTextColor(style.colors.primaryText.toArgb())
            val availableWidth = (contentWidth.takeIf { it > 0 } ?: textView.width)
                .minus(textView.paddingLeft + textView.paddingRight)
                .coerceAtLeast(1)
            val oldTag = textView.getTag(R.id.book_info_rich_intro_image_getter)
                as? BookInfoRichIntroTag
            val imageGetter = if (
                oldTag?.sourceUrl == sourceUrl && oldTag.width == availableWidth
            ) {
                oldTag.imageGetter
            } else {
                oldTag?.imageGetter?.clear()
                GlideImageGetter(
                    context = textView.context,
                    textView = textView,
                    lifecycle = lifecycle,
                    availableWidth = availableWidth,
                    sourceOrigin = sourceUrl
                )
            }
            if (oldTag == null ||
                oldTag.rawIntro != rawIntro ||
                oldTag.sourceUrl != sourceUrl ||
                oldTag.width != availableWidth
            ) {
                when {
                    rawIntro.startsWith("<md>", ignoreCase = true) -> {
                        val renderer = checkNotNull(markwon)
                        val markdown = renderer.toMarkdown(rawIntro.extractWrappedIntro(4))
                        textView.setMarkdown(
                            renderer,
                            markdown,
                            imgOnLongClickListener = { source ->
                                currentActions.onIntroImageLongClick(source)
                            },
                            imgOnClickListener = { click ->
                                currentActions.onIntroImageClick(click)
                            }
                        )
                    }

                    rawIntro.startsWith("<usehtml>", ignoreCase = true) -> {
                        val tagHandler = TextViewTagHandler(
                            object : TextViewTagHandler.OnButtonClickListener {
                                override fun onButtonClick(name: String, click: String) {
                                    currentActions.onIntroButtonClick(name, click)
                                }
                            }
                        )
                        textView.setHtml(
                            rawIntro.extractWrappedIntro(9),
                            imageGetter,
                            tagHandler,
                            imgOnLongClickListener = { source ->
                                currentActions.onIntroImageLongClick(source)
                            },
                            imgOnClickListener = { click ->
                                currentActions.onIntroImageClick(click)
                            }
                        )
                    }

                    else -> {
                        textView.movementMethod = null
                        textView.setTextIsSelectable(true)
                        textView.text = rawIntro
                    }
                }
            }
            textView.setTag(
                R.id.book_info_rich_intro_image_getter,
                BookInfoRichIntroTag(rawIntro, sourceUrl, availableWidth, imageGetter)
            )
        },
        onRelease = { textView ->
            (textView.getTag(R.id.book_info_rich_intro_image_getter) as? BookInfoRichIntroTag)
                ?.imageGetter
                ?.clear()
            textView.setTag(R.id.book_info_rich_intro_image_getter, null)
        }
    )
}

private data class BookInfoRichIntroTag(
    val rawIntro: String,
    val sourceUrl: String,
    val width: Int,
    val imageGetter: GlideImageGetter
)

@Composable
internal fun BookInfoIntroContent(
    rawIntro: String,
    state: BookInfoUiState,
    actions: BookInfoActions,
    style: BookInfoComposeStyle,
    webIntroExpandPages: Int
) {
    if (rawIntro.startsWith("<useweb>", ignoreCase = true)) {
        BookInfoWebIntro(
            rawIntro = rawIntro,
            bookUrl = state.bookUrl,
            sourceUrl = state.sourceUrl,
            actions = actions,
            style = style,
            expandPages = webIntroExpandPages
        )
    } else {
        BookInfoRichIntro(rawIntro, state.sourceUrl, actions, style)
    }
}

@Composable
@SuppressLint("SetJavaScriptEnabled")
private fun BookInfoWebIntro(
    rawIntro: String,
    bookUrl: String,
    sourceUrl: String,
    actions: BookInfoActions,
    style: BookInfoComposeStyle,
    expandPages: Int
) {
    val context = LocalContext.current
    val currentActions by rememberUpdatedState(actions)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val pageHeight = configuration.screenHeightDp.dp.coerceAtLeast(520.dp)
    val html = remember(rawIntro) { rawIntro.extractWrappedIntro(8) }
    val baseUrl = remember(bookUrl) {
        bookUrl
            .takeIf { it.startsWith("http", ignoreCase = true) }
            ?.substringBefore(",")
    }
    val textColor = style.colors.primaryText.toCssHex()
    val themeCss = remember(style) {
        bookInfoUseWebThemeCss(style)
    }
    val content = remember(bookUrl, sourceUrl, baseUrl, html) {
        BookInfoWebIntroDocument.Content(bookUrl, sourceUrl, baseUrl, html)
    }
    val theme = remember(textColor, themeCss) { BookInfoWebIntroDocument.Theme(textColor, themeCss) }
    var contentHeightPx by remember(content) { mutableStateOf(0) }
    val webHeight = remember(contentHeightPx, expandPages, density, pageHeight) {
        if (contentHeightPx > 0) {
            val contentHeight = with(density) { contentHeightPx.toDp() }
            val requestedHeight = pageHeight * expandPages.coerceAtLeast(1).toFloat()
            if (contentHeight < requestedHeight) {
                contentHeight.coerceAtLeast(1.dp)
            } else {
                requestedHeight
            }
        } else {
            pageHeight
        }
    }
    val loadToken = remember(context) { AtomicLong(0L) }
    val webContainer = remember(context) {
        FrameLayout(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
    }
    val webView = remember(context) {
        WebView(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            settings.apply {
                javaScriptEnabled = true
                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                domStorageEnabled = true
                loadsImagesAutomatically = true
                blockNetworkImage = false
                javaScriptCanOpenWindowsAutomatically = true
                setSupportMultipleWindows(true)
                mediaPlaybackRequiresUserGesture = false
                allowContentAccess = true
                builtInZoomControls = false
                displayZoomControls = false
                textZoom = 100
            }
            BookInfoUseWebHost.configure(this)
            overScrollMode = View.OVER_SCROLL_NEVER
            isVerticalScrollBarEnabled = false
            isLongClickable = true
            isFocusable = true
            isFocusableInTouchMode = true
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
        }
    }
    val isTokenActive = remember(loadToken) {
        { token: Long -> token > 0L && loadToken.get() == token }
    }
    val onContentHeight by rememberUpdatedState<(Long, Int) -> Unit> { token, heightPx ->
        if (isTokenActive(token) && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
            kotlin.math.abs(heightPx - contentHeightPx) > 8
        ) {
            contentHeightPx = heightPx
        }
    }
    val heightScheduler = remember(webView, loadToken) {
        BookInfoWebIntroHeightScheduler(
            postDelayed = { task, delay -> webView.postDelayed(task, delay) },
            removeCallbacks = { task -> webView.removeCallbacks(task) },
            isTokenActive = isTokenActive,
            measure = { token ->
                if (webView.handler != null && webView.isAttachedToWindow) {
                    measureBookInfoWebIntroHeight(webView, token, isTokenActive) { activeToken, height ->
                        onContentHeight(activeToken, height)
                    }
                }
            }
        )
    }
    val document = remember(webView, heightScheduler) {
        BookInfoWebIntroDocument(
            webView = webView,
            onNewDocument = {
                heightScheduler.cancel()
                loadToken.incrementAndGet().also {
                    heightScheduler.request(it, longArrayOf(300L, 900L))
                }
            },
            isTokenActive = isTokenActive,
            onThemeApplied = { heightScheduler.request(it, longArrayOf(0L, 360L)) }
        )
    }
    val webLifecycle = remember(webView, webContainer, heightScheduler) {
        BookInfoWebIntroLifecycle(webView, webContainer, heightScheduler) { loadToken.get() }
    }
    DisposableEffect(lifecycle, webLifecycle) {
        webLifecycle.setResumed(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        lifecycle.addObserver(webLifecycle)
        onDispose {
            lifecycle.removeObserver(webLifecycle)
            webLifecycle.setResumed(false)
        }
    }
    val webClient = remember(context, heightScheduler, document) {
        BookInfoIntroWebViewClient(context, { loadToken.get() }, isTokenActive) { token ->
            document.onPageFinished(token)
            heightScheduler.request(token, longArrayOf(0L, 360L, 1200L))
        }
    }
    DisposableEffect(webContainer, webView, heightScheduler, webLifecycle) {
        onDispose {
            webLifecycle.setResumed(false)
            heightScheduler.cancel()
            loadToken.set(Long.MIN_VALUE)
            BookInfoUseWebHost.clearPopups(webContainer)
            webView.webChromeClient = null
            webView.webViewClient = WebViewClient()
            (webView.parent as? ViewGroup)?.removeView(webView)
            webContainer.removeAllViews()
            webView.stopLoading()
            webView.destroy()
        }
    }
    AndroidView(
        modifier = Modifier
            .fillMaxWidth()
            .height(webHeight),
        factory = {
            webContainer.apply {
                (parent as? ViewGroup)?.removeView(this)
                if (webView.parent !== this) {
                    (webView.parent as? ViewGroup)?.removeView(webView)
                    addView(
                        webView,
                        FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    )
                }
                webView.webViewClient = webClient
                webView.setOnTouchListener { _, event ->
                    if (event.action == MotionEvent.ACTION_UP || event.action == MotionEvent.ACTION_CANCEL) {
                        heightScheduler.request(loadToken.get(), longArrayOf(120L, 360L, 720L))
                    }
                    false
                }
                currentActions.onSetupWebIntro(webView)
                BookInfoUseWebHost.attachPopupSupport(
                    container = this,
                    webView = webView,
                    configurePopupWebView = { currentActions.onSetupWebIntro(it) },
                    initiallyResumed = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
                )
            }
        },
        update = { container ->
            if (webView.parent !== container) {
                (webView.parent as? ViewGroup)?.removeView(webView)
                container.addView(
                    webView,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                )
            }
            currentActions.onSetupWebIntro(webView)
            document.update(content, theme)
        }
    )
}

private class BookInfoIntroWebViewClient(
    private val context: Context,
    private val currentToken: () -> Long,
    private val isTokenActive: (Long) -> Boolean,
    private val onPageReady: (Long) -> Unit
) : WebViewClient() {
    private val jsStr = getInjectionString

    override fun shouldOverrideUrlLoading(
        view: WebView?,
        request: WebResourceRequest?
    ): Boolean {
        val uri = request?.url ?: return true
        return when (uri.scheme) {
            "http", "https" -> false
            "legado", "yuedu" -> {
                context.startActivity(Intent(context, OnLineImportActivity::class.java).apply {
                    data = uri
                })
                true
            }

            else -> {
                context.openUrl(uri)
                true
            }
        }
    }

    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        val token = currentToken()
        if (isTokenActive(token)) {
            runCatching { view?.evaluateJavascript(jsStr, null) }
        }
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        view ?: return
        val token = currentToken()
        if (!isTokenActive(token)) return
        runCatching { view.evaluateJavascript(jsStr, null) }
        onPageReady(token)
    }
}

private fun measureBookInfoWebIntroHeight(
    webView: WebView,
    token: Long,
    isTokenActive: (Long) -> Boolean,
    onContentHeight: (Long, Int) -> Unit
) {
    if (!isTokenActive(token)) return
    runCatching {
        webView.evaluateJavascript(
            """
                (function() {
                  var body = document.body;
                  var doc = document.documentElement;
                  var contentBottom = 0;
                  if (body) {
                    Array.prototype.forEach.call(body.children || [], function(el) {
                      var style = window.getComputedStyle ? window.getComputedStyle(el) : null;
                      if (style && (style.display === 'none' || style.visibility === 'hidden')) return;
                      var rect = el.getBoundingClientRect ? el.getBoundingClientRect() : null;
                      if (!rect) return;
                      contentBottom = Math.max(contentBottom, rect.bottom + window.pageYOffset);
                    });
                  }
                  var documentHeight = Math.max(
                    body ? body.scrollHeight || 0 : 0,
                    body ? body.offsetHeight || 0 : 0,
                    doc ? doc.clientHeight || 0 : 0,
                    doc ? doc.scrollHeight || 0 : 0,
                    doc ? doc.offsetHeight || 0 : 0
                  );
                  return contentBottom > 1 ? contentBottom : documentHeight;
                })();
            """.trimIndent()
        ) { result ->
            if (!isTokenActive(token)) return@evaluateJavascript
            val cssHeight = result
                ?.trim()
                ?.trim('"')
                ?.toFloatOrNull()
                ?: 0f
            val density = webView.resources.displayMetrics.density
            val jsHeightPx = (cssHeight * density).roundToInt()
            val fallbackHeightPx = (webView.contentHeight * density).roundToInt()
            val heightPx = when {
                jsHeightPx > 1 -> jsHeightPx
                fallbackHeightPx > 1 -> fallbackHeightPx
                else -> return@evaluateJavascript
            }
            onContentHeight(token, heightPx)
        }
    }
}

private fun Color.toCssHex(): String {
    return "#%06X".format(0xFFFFFF and toArgb())
}

private fun Color.toCssRgba(alpha: Float = this.alpha): String {
    val color = copy(alpha = alpha.coerceIn(0f, 1f)).toArgb()
    val red = android.graphics.Color.red(color)
    val green = android.graphics.Color.green(color)
    val blue = android.graphics.Color.blue(color)
    val finalAlpha = android.graphics.Color.alpha(color) / 255f
    return "rgba($red,$green,$blue,${String.format(Locale.US, "%.3f", finalAlpha)})"
}

private fun bookInfoUseWebThemeCss(style: BookInfoComposeStyle): String {
    val night = AppConfig.isNightTheme
    val pageBackground = "transparent"
    val cardBackground = style.colors.surface.copy(alpha = if (night) 0.92f else 0.86f).toCssRgba()
    val subtleBackground = style.colors.surfaceVariant.copy(alpha = if (night) 0.82f else 0.72f).toCssRgba()
    val primaryText = style.colors.primaryText.toCssHex()
    val secondaryText = style.colors.secondaryText.toCssHex()
    val mutedText = style.colors.secondaryText.copy(alpha = if (night) 0.78f else 0.86f).toCssRgba()
    val border = style.colors.accentContainer.copy(alpha = if (night) 0.42f else 0.48f).toCssRgba()
    val divider = style.colors.accentContainer.copy(alpha = if (night) 0.28f else 0.34f).toCssRgba()
    val accent = style.colors.accent.toCssHex()
    val accentSoft = style.colors.accent.copy(alpha = if (night) 0.18f else 0.14f).toCssRgba()
    val cardShadow = if (night) {
        "0 14px 30px rgba(0,0,0,0.22)"
    } else {
        "0 10px 24px rgba(40,48,64,0.10)"
    }
    val hoverShadow = if (night) {
        "0 18px 36px rgba(0,0,0,0.28)"
    } else {
        "0 14px 30px rgba(40,48,64,0.14)"
    }
    val scheme = if (night) "dark" else "light"
    return """
        :root, body {
          color-scheme: $scheme !important;
          --bg-body: $pageBackground !important;
          --bg-soft: $subtleBackground !important;
          --card-bg: $cardBackground !important;
          --text-primary: $primaryText !important;
          --text-secondary: $secondaryText !important;
          --text-muted: $mutedText !important;
          --border-light: $border !important;
          --border-divider: $divider !important;
          --accent: $accent !important;
          --accent-soft: $accentSoft !important;
          --shadow-sm: $cardShadow !important;
          --shadow-md: $hoverShadow !important;
        }
        html, body {
          background: transparent !important;
        }
    """.trimIndent()
}

private fun String.cleanBookInfoValue(): String {
    return substringAfter("：")
        .substringAfter(":")
        .trim()
        .ifBlank { this }
}

private fun String.extractWrappedIntro(prefixLength: Int): String {
    val endIndex = lastIndexOf("<").takeIf { it > prefixLength } ?: length
    return substring(prefixLength.coerceAtMost(length), endIndex.coerceAtLeast(prefixLength).coerceAtMost(length))
}
