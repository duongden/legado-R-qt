package io.legado.app.ui.book.info.compose

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.ui.viewinterop.AndroidView
import android.widget.ImageView
import io.legado.app.R
import io.legado.app.constant.PreferKey
import io.legado.app.model.BookCover
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.BookInfoAccentPreset
import io.legado.app.lib.theme.appearance.AppAppearance
import io.legado.app.ui.widget.compose.BOOK_COVER_ASPECT_RATIO
import io.legado.app.ui.widget.compose.BookCoverImage
import io.legado.app.ui.widget.compose.controlFeedback
import io.legado.app.ui.widget.compose.LegadoMiuixSwitch
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import io.legado.app.ui.widget.compose.softReliefBackground
import io.legado.app.ui.widget.compose.translatedText
import io.legado.app.ui.widget.compose.translatedUiString
import io.legado.app.ui.widget.image.CoverImageView
import io.legado.app.utils.TranslateUtils
import io.legado.app.utils.getPrefString

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun BookInfoDetailRoute(
    state: BookInfoUiState,
    actions: BookInfoActions,
    accentPreset: BookInfoAccentPreset
) {
    val palette = rememberAppManagementPalette()
    val colors = palette.settings
    val context = LocalContext.current
    val editorial = AppAppearance.isEditorial(context)
    val style = bookInfoPageStyle(palette, accentPreset)
    val backgroundKey = if (AppConfig.isNightTheme) PreferKey.bookInfoBgImageN else PreferKey.bookInfoBgImage
    val backgroundPath = context.getPrefString(backgroundKey).takeUnless { AppConfig.isEInkMode }
    val accent = style.colors.accent
    val scroll = rememberScrollState()
    val atTop by remember { derivedStateOf { scroll.value == 0 } }
    LaunchedEffect(atTop) { actions.onRefreshEnabledChanged(atTop) }
    var webPages by remember(state.bookUrl, state.intro) { mutableStateOf(2) }
    val expandWeb by remember(state.intro) { derivedStateOf {
        state.intro.startsWith("<useweb>", true) && scroll.maxValue > 0 &&
            scroll.value >= scroll.maxValue - 96
    } }
    LaunchedEffect(expandWeb) { if (expandWeb && webPages < 36) webPages += 2 }
    var more by remember { mutableStateOf(false) }
    var cloud by remember { mutableStateOf(false) }
    var editingActions by remember { mutableStateOf(false) }
    var configVersion by remember { mutableStateOf(0) }
    var preview by remember { mutableStateOf<BookInfoMetricPreview?>(null) }
    var previewVisible by remember { mutableStateOf(false) }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }

    Box(Modifier.fillMaxSize().background(colors.page).onSizeChanged { rootSize = it }) {
        if (!backgroundPath.isNullOrBlank()) {
            BookInfoCustomBackground(backgroundPath, colors.page, Modifier.matchParentSize())
        }
        Column(
            Modifier.fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
        ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                BookInfoTopIcon(R.drawable.ic_back, translatedUiString(R.string.back), colors.primaryText, actions.onBack)
                Spacer(Modifier.weight(1f))
                if (state.loading) CircularProgressIndicator(Modifier.size(20.dp), color = accent, strokeWidth = 2.dp)
                BookInfoTopIcon(R.drawable.ic_more_vert, translatedUiString(R.string.more), colors.primaryText) { more = true }
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll)
                    .padding(start = 18.dp, top = 8.dp, end = 18.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    BookCoverImage(
                        path = state.coverPath, name = state.name, author = state.author, sourceOrigin = state.sourceUrl,
                        style = CoverImageView.CoverStyle.DETAIL, fillBounds = true,
                        modifier = Modifier.width(78.dp).aspectRatio(BOOK_COVER_ASPECT_RATIO).clip(RoundedCornerShape(8.dp))
                            .combinedClickable(onClick = actions.onChangeCover, onLongClick = actions.onPreviewCover)
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            translatedText(state.name).ifBlank { translatedUiString(R.string.book_name) },
                            color = if (editorial) colors.secondaryText else colors.primaryText,
                            fontSize = if (editorial) 18.sp else 20.sp,
                            lineHeight = if (editorial) 23.sp else 25.sp,
                            fontFamily = colors.bodyFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.combinedClickable(onClick = actions.onNameClick, onLongClick = actions.onNameLongClick)
                        )
                        Text(
                            translatedText(state.author).ifBlank { translatedUiString(R.string.author) },
                            color = colors.primaryText, fontSize = 14.sp, lineHeight = 19.sp,
                            fontFamily = colors.bodyFontFamily,
                            modifier = Modifier.combinedClickable(onClick = actions.onAuthorClick, onLongClick = actions.onAuthorLongClick)
                        )
                        if (state.originName.isNotBlank()) {
                            Text(translatedText(state.originName), color = colors.secondaryText, fontSize = 12.sp,
                                lineHeight = 17.sp, fontFamily = colors.bodyFontFamily)
                        }
                        if (state.readTimeText.isNotBlank()) {
                            Text(state.readTimeText, color = colors.secondaryText, fontSize = 12.sp,
                                fontFamily = colors.bodyFontFamily)
                        }
                        val tags = (state.kinds + state.customTags).filter { it.isNotBlank() }.distinct()
                        if (tags.isNotEmpty()) {
                            val labels = tags.map { tag -> if (tag in state.kinds) translatedText(tag) else tag }
                            Text(
                                labels.joinToString(" · "),
                                color = colors.secondaryText, fontSize = 12.sp, lineHeight = 17.sp,
                                fontFamily = colors.bodyFontFamily
                            )
                        }
                    }
                }
                BookInfoStatusStrip(
                    state = state,
                    actions = actions,
                    style = style,
                    configVersion = configVersion,
                    onSelectCloudEntry = { cloud = true },
                    onPreviewStart = {
                        preview = it
                        previewVisible = true
                    },
                    onPreviewEnd = { previewVisible = false }
                )
                BookInfoDescription(
                    state = state,
                    actions = actions,
                    style = style,
                    webIntroExpandPages = webPages
                )
                Column {
                    if (state.latestChapterTitle.isNotBlank() &&
                        state.latestChapterTitle.trim() != state.currentChapterTitle.trim()
                    ) {
                        BookInfoDetailRow(R.drawable.ic_toc,
                            translatedText(state.latestChapterTitle, TranslateUtils.Kind.TITLE), "", style, actions.onOpenToc)
                    }
                    if (state.currentChapterTitle.isNotBlank()) {
                        BookInfoDetailRow(R.drawable.ic_book_last,
                            translatedText(state.currentChapterTitle, TranslateUtils.Kind.TITLE), "", style, actions.onOpenToc)
                    }
                    BookInfoDetailRow(R.drawable.ic_image, translatedUiString(R.string.book_info_component_ai_images),
                        state.aiImageCount.toString(), style, actions.onOpenAiGallery)
                    if (state.hasBookSource) {
                        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(translatedUiString(R.string.allow_update), color = colors.primaryText, fontSize = 14.sp,
                                modifier = Modifier.weight(1f))
                            LegadoMiuixSwitch(checked = state.canUpdate, onCheckedChange = actions.onAllowUpdateChanged, palette = palette.miuix)
                        }
                    }
                    if (state.canScheduleUpdate) {
                        BookInfoDetailRow(R.drawable.ic_refresh_black_24dp,
                            translatedUiString(R.string.auto_task_book_update), "", style, actions.onBookAutoTask)
                    }
                }
            }
            BookInfoPinnedActions(state, actions, style)
        }
        preview?.let {
            BookInfoMetricPreviewOverlay(it, state, style, rootSize, previewVisible, Modifier.fillMaxSize().zIndex(1f))
        }
    }
    if (more) BookInfoMoreActionSheet(state, style, actions,
        onEditQuickActions = {
            more = false
            editingActions = true
        },
        onDismiss = { more = false })
    if (editingActions) BookInfoQuickActionEditDialog(
        state, style,
        onDismiss = { editingActions = false },
        onSaved = { configVersion++ }
    )
    if (cloud) BookInfoCloudEntrySelectorDialog(state, style, actions, onDismiss = { cloud = false })
}

@Composable
private fun BookInfoCustomBackground(path: String, canvasColor: Color, modifier: Modifier) {
    val context = LocalContext.current
    Box(modifier) {
        AndroidView(
            modifier = Modifier.matchParentSize().graphicsLayer { alpha = 0.22f },
            factory = { ImageView(it).apply { scaleType = ImageView.ScaleType.CENTER_CROP } },
            update = { BookCover.loadBlur(context, path, false, null).into(it) }
        )
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(
            0f to canvasColor,
            0.35f to canvasColor.copy(alpha = 0.36f),
            0.72f to canvasColor.copy(alpha = 0.55f),
            1f to canvasColor
        )))
    }
}

@Composable
private fun BookInfoTopIcon(icon: Int, label: String, tint: Color, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), label, tint = tint, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun BookInfoDetailRow(icon: Int, title: String, value: String, style: BookInfoComposeStyle, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 52.dp).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(painterResource(icon), null, tint = style.colors.accent, modifier = Modifier.size(20.dp))
        Text(title, color = style.colors.primaryText, fontSize = 13.sp, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (value.isNotBlank()) Text(value, color = style.colors.secondaryText, fontSize = 12.sp)
        Icon(painterResource(R.drawable.ic_arrow_right), null, tint = style.colors.secondaryText, modifier = Modifier.size(16.dp))
    }
}

@Composable
internal fun BookInfoUtilityGrid(
    size: Int,
    item: @Composable (index: Int, modifier: Modifier) -> Unit
) {
    val labelWidth = 84.dp * LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = (maxWidth / labelWidth).toInt().coerceIn(2, 4).coerceAtMost(size.coerceAtLeast(1))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (start in 0 until size step columns) {
                val end = (start + columns).coerceAtMost(size)
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (index in start until end) {
                        item(index, Modifier.weight(1f).fillMaxHeight())
                    }
                    repeat(columns - end + start) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
internal fun BookInfoDescription(
    state: BookInfoUiState,
    actions: BookInfoActions,
    style: BookInfoComposeStyle,
    webIntroExpandPages: Int
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            translatedUiString(R.string.book_intro),
            color = style.colors.primaryText,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
        BookInfoIntroContent(
            rawIntro = translatedText(state.intro).ifBlank { translatedUiString(R.string.intro_show_null) },
            state = state,
            actions = actions,
            style = style,
            webIntroExpandPages = webIntroExpandPages
        )
    }
}

@Composable
internal fun BookInfoPinnedActions(
    state: BookInfoUiState,
    actions: BookInfoActions,
    style: BookInfoComposeStyle
) {
    val neumorphism = AppAppearance.isNeumorphism(LocalContext.current)
    val fontScale = LocalDensity.current.fontScale
    val shelfLabel = translatedUiString(if (state.inBookshelf) R.string.remove_from_bookshelf else R.string.add_to_bookshelf)
    val readLabel = translatedUiString(if (state.inBookshelf) R.string.continue_read else R.string.start_read)

    BoxWithConstraints(
        Modifier.fillMaxWidth().background(style.colors.contentBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
            .padding(horizontal = 18.dp, vertical = if (neumorphism) 12.dp else 6.dp)
    ) {
        if (maxWidth < 260.dp * fontScale && maxHeight >= 280.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BookInfoFooterButton(readLabel, true, style, Modifier.fillMaxWidth(), actions.onRead)
                BookInfoFooterButton(shelfLabel, false, style, Modifier.fillMaxWidth(), actions.onShelf)
            }
        } else {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(if (neumorphism) 14.dp else 10.dp)) {
                BookInfoFooterButton(shelfLabel, false, style, Modifier.weight(1f).fillMaxHeight(), actions.onShelf)
                BookInfoFooterButton(readLabel, true, style, Modifier.weight(1.25f).fillMaxHeight(), actions.onRead)
            }
        }
    }
}

@Composable
private fun BookInfoFooterButton(
    text: String,
    primary: Boolean,
    style: BookInfoComposeStyle,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val neumorphism = AppAppearance.isNeumorphism(LocalContext.current)
    val colors = style.colors
    val radius = style.metrics.actionRadius
    val shape = RoundedCornerShape(radius)
    val ink = if (primary) colors.actionText else colors.primaryText
    val interaction = remember { MutableInteractionSource() }
    val background = when {
        primary -> colors.accent
        neumorphism -> colors.contentBackground
        else -> colors.accentContainer
    }
    val surface = if (neumorphism && !primary) {
        Modifier.softReliefBackground(background.toArgb(), with(LocalDensity.current) { radius.toPx() })
    } else {
        Modifier.background(background, shape)
    }
    Box(
        modifier.heightIn(min = if (neumorphism) 56.dp else 52.dp)
            .then(surface)
            .clip(shape)
            .controlFeedback(interaction, ink, shape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = ink,
            fontSize = 14.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
    }
}
