package io.legado.app.ui.book.info.compose

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.R
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.BookInfoComponentConfig
import io.legado.app.lib.theme.appearance.AppAppearance
import io.legado.app.ui.widget.compose.BookCoverImage
import io.legado.app.ui.widget.compose.LegadoMiuixSwitch
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import io.legado.app.ui.widget.compose.softReliefBackground
import io.legado.app.ui.widget.compose.translatedText
import io.legado.app.ui.widget.compose.translatedUiString
import io.legado.app.ui.widget.image.CoverImageView
import io.legado.app.utils.TranslateUtils

/** A compact detail page sharing the existing activity actions and rich-intro renderer. */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun BookInfoFlatRoute(state: BookInfoUiState, actions: BookInfoActions) {
    val palette = rememberAppManagementPalette()
    val colors = palette.settings
    val context = LocalContext.current
    val editorial = AppAppearance.isEditorial(context)
    val minimal = AppAppearance.isEnabled(context)
    val baseStyle = bookInfoComposeStyle(LocalContext.current)
    val accentOverride = if (minimal) null else BookInfoComponentConfig.loadAccent().color(AppConfig.isNightTheme)
    val accent = accentOverride?.let { Color(it) } ?: colors.accent
    val onAccent = if (accentOverride == null) colors.onAccent else baseStyle.colors.actionText
    val divider = colors.primaryText.copy(alpha = 0.16f)
    val style = baseStyle.copy(colors = baseStyle.colors.copy(
        background = colors.page, contentBackground = colors.page, contentTop = colors.page,
        surface = Color(colors.row), surfaceVariant = palette.miuix.surfaceVariant,
        primaryText = colors.primaryText, secondaryText = colors.secondaryText,
        accent = accent, accentContainer = accent.copy(alpha = 0.12f),
        actionText = onAccent
    ))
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

    Column(Modifier.fillMaxSize().background(colors.page).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            FlatIcon(R.drawable.ic_back, translatedUiString(R.string.back), colors.primaryText, actions.onBack)
            Spacer(Modifier.weight(1f))
            if (state.loading) CircularProgressIndicator(Modifier.size(20.dp), color = accent, strokeWidth = 2.dp)
            FlatIcon(R.drawable.ic_more_vert, translatedUiString(R.string.more), colors.primaryText) { more = true }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                BookCoverImage(
                    path = state.coverPath, name = state.name, author = state.author, sourceOrigin = state.sourceUrl,
                    style = CoverImageView.CoverStyle.DETAIL, fillBounds = true,
                    modifier = Modifier.width(78.dp).aspectRatio(0.68f).clip(RoundedCornerShape(8.dp))
                        .combinedClickable(onClick = actions.onChangeCover, onLongClick = actions.onPreviewCover)
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(translatedText(state.name).ifBlank { translatedUiString(R.string.book_name) },
                        color = if (editorial) colors.secondaryText else colors.primaryText, fontSize = if (editorial) 18.sp else 21.sp,
                        fontFamily = if (editorial) colors.bodyFontFamily else null,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.combinedClickable(onClick = actions.onNameClick, onLongClick = actions.onNameLongClick))
                    Text(translatedText(state.author).ifBlank { translatedUiString(R.string.author) },
                        color = colors.secondaryText, fontSize = 13.sp,
                        modifier = Modifier.combinedClickable(onClick = actions.onAuthorClick, onLongClick = actions.onAuthorLongClick))
                    if (state.originName.isNotBlank()) Text(translatedText(state.originName), color = colors.secondaryText, fontSize = 12.sp)
                    if (state.readTimeText.isNotBlank()) Text(state.readTimeText, color = colors.secondaryText, fontSize = 12.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        (state.kinds + state.customTags).filter { it.isNotBlank() }.distinct().forEach { tag ->
                            Text(if (tag in state.kinds) translatedText(tag) else tag, fontSize = 11.sp,
                                color = colors.secondaryText, modifier = if (minimal) Modifier else Modifier.background(accent.copy(alpha = 0.08f), RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 3.dp))
                        }
                    }
                }
            }
            if (!minimal) {
                HorizontalDivider(color = divider)
                Text(translatedUiString(R.string.book_info_flat_quick_actions), color = colors.secondaryText, fontSize = 12.sp)
            }
            val buttons = buildList {
                add(FlatAction(R.drawable.ic_toc, R.string.view_toc, actions.onOpenToc))
                add(FlatAction(R.drawable.ic_groups, R.string.group_select, actions.onChangeGroup))
                add(FlatAction(R.drawable.ic_outline_cloud_24, R.string.book_cloud_entry_mode) { cloud = true })
                add(FlatAction(R.drawable.ic_edit, R.string.edit, actions.onEditBookInfo))
                if (io.legado.app.utils.TranslateUtils.isAvailable()) {
                    add(FlatAction(R.drawable.ic_edit, R.string.book_names_title, actions.onBookNames))
                }
                if (state.hasBookSource) add(FlatAction(R.drawable.ic_cfg_source, R.string.change_origin, actions.onChangeSource))
                add(FlatAction(R.drawable.ic_refresh_black_24dp, R.string.refresh, actions.onRefresh))
                if (state.hasCustomButton) add(FlatAction(R.drawable.ic_menu, R.string.custom_button, actions.onCustomButton))
                add(FlatAction(R.drawable.ic_outline_delete, R.string.clear_cache, actions.onClearCache))
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                buttons.chunked(4).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        row.forEach { button ->
                            Column(Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).clickable(onClick = button.onClick)
                                .heightIn(min = 72.dp).padding(horizontal = 2.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(painterResource(button.icon), null, tint = colors.primaryText, modifier = Modifier.size(22.dp))
                                Text(translatedUiString(button.label), color = colors.primaryText, fontSize = 11.sp,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            }
                        }
                        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            FlatDetailRow(R.drawable.ic_image, translatedUiString(R.string.book_info_component_ai_images),
                state.aiImageCount.toString(), style, actions.onOpenAiGallery)
            if (state.hasBookSource) {
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(translatedUiString(R.string.allow_update), color = colors.primaryText, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    LegadoMiuixSwitch(checked = state.canUpdate, onCheckedChange = actions.onAllowUpdateChanged, palette = palette.miuix)
                }
            }
            if (state.canScheduleUpdate) FlatDetailRow(R.drawable.ic_refresh_black_24dp,
                translatedUiString(R.string.auto_task_book_update), "", style, actions.onBookAutoTask)
            if (state.latestChapterTitle.isNotBlank() &&
                (!minimal || state.latestChapterTitle.trim() != state.currentChapterTitle.trim())
            ) FlatDetailRow(R.drawable.ic_toc,
                translatedText(state.latestChapterTitle, TranslateUtils.Kind.TITLE), "", style, actions.onOpenToc)
            FlatDetailRow(R.drawable.ic_book_last,
                translatedText(state.currentChapterTitle, TranslateUtils.Kind.TITLE).ifBlank { translatedUiString(R.string.view_toc) },
                state.chapterCount.takeIf { !minimal && it > 0 }?.toString().orEmpty(), style, actions.onOpenToc)
            if (!minimal) HorizontalDivider(color = divider)
            if (!minimal || state.intro.isNotBlank()) {
                Box(Modifier.fillMaxWidth().padding(top = if (minimal) 10.dp else 0.dp)) {
                    BookInfoIntroContent(
                        rawIntro = translatedText(state.intro).ifBlank { translatedUiString(R.string.intro_show_null) },
                        state = state, actions = actions, style = style, webIntroExpandPages = webPages
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        if (!minimal) HorizontalDivider(color = divider)
        Row(
            Modifier.fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.union(WindowInsets.mandatorySystemGestures).only(WindowInsetsSides.Bottom))
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FlatFooterButton(
                text = translatedUiString(if (state.inBookshelf) R.string.continue_read else R.string.start_read),
                primary = true,
                style = style,
                modifier = Modifier.weight(1.25f),
                onClick = actions.onRead
            )
            FlatFooterButton(
                text = translatedUiString(if (state.inBookshelf) R.string.remove_from_bookshelf else R.string.add_to_bookshelf),
                primary = false,
                style = style,
                modifier = Modifier.weight(1f),
                onClick = actions.onShelf
            )
        }
    }
    if (more) BookInfoMoreActionSheet(state, style, actions,
        onEditQuickActions = {}, onDismiss = { more = false }, allowEditQuickActions = false)
    if (cloud) BookInfoCloudEntrySelectorDialog(state, style, actions, onDismiss = { cloud = false })
}

private data class FlatAction(val icon: Int, val label: Int, val onClick: () -> Unit)

@Composable
private fun FlatIcon(icon: Int, label: String, tint: Color, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), label, tint = tint, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun FlatDetailRow(icon: Int, title: String, value: String, style: BookInfoComposeStyle, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 52.dp).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(painterResource(icon), null, tint = style.colors.accent, modifier = Modifier.size(20.dp))
        Text(title, color = style.colors.primaryText, fontSize = 13.sp, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (value.isNotBlank()) Text(value, color = style.colors.secondaryText, fontSize = 12.sp)
        Icon(painterResource(R.drawable.ic_arrow_right), null, tint = style.colors.secondaryText, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun FlatFooterButton(
    text: String,
    primary: Boolean,
    style: BookInfoComposeStyle,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val neumorphism = AppAppearance.isNeumorphism(LocalContext.current)
    val radius = style.metrics.actionRadius
    val shape = RoundedCornerShape(radius)
    val colors = style.colors
    val background = when {
        primary -> colors.accent
        neumorphism -> colors.surface
        else -> colors.accentContainer
    }
    val surface = when {
        neumorphism -> Modifier.softReliefBackground(background.toArgb(), with(LocalDensity.current) { radius.toPx() })
        primary -> Modifier.background(background, shape)
        else -> Modifier.background(background, shape).border(1.dp, colors.accent.copy(alpha = 0.48f), shape)
    }
    Box(
        modifier.heightIn(min = if (neumorphism) 60.dp else 56.dp)
            .then(surface).clip(shape).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text, color = if (primary) colors.actionText else colors.accent, fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold, textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}
