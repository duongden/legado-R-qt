package io.legado.app.ui.book.read.config

import android.content.DialogInterface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import io.legado.app.ui.widget.compose.releaseComposeImage
import com.github.liuyueyi.quick.transfer.constants.TransType
import io.legado.app.R
import io.legado.app.constant.EventBus
import io.legado.app.constant.PageAnim
import io.legado.app.constant.PageAnimationSpeed
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.help.book.usesDirectReader
import io.legado.app.help.book.isEpub
import io.legado.app.help.book.usesParagraphReader
import io.legado.app.help.config.ReaderFontWeight
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.uiTypeface
import io.legado.app.model.ReadBook
import io.legado.app.ui.book.read.ReadBookActivity
import io.legado.app.ui.font.FontSelectDialog
import io.legado.app.ui.widget.compose.AppDialogStyle
import io.legado.app.ui.widget.compose.AppNumberStepper
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.image.CircleImageView
import io.legado.app.utils.ChineseUtils
import io.legado.app.utils.dpToPx
import io.legado.app.utils.observeEvent
import io.legado.app.utils.postEvent
import io.legado.app.utils.showDialogFragment
import kotlin.math.roundToInt

class ReadStyleDialog : ReaderBottomSheetComposeDialogFragment(),
    FontSelectDialog.CallBack {

    override val maxSheetHeightFraction: Float = 0.50f

    private var fontSelectionChanged by mutableIntStateOf(0)
    private var tipColorRefresh by mutableIntStateOf(0)
    private var advancedOpen by mutableStateOf(false)

    private enum class LayoutSection(val label: Int) {
        TEXT(R.string.reader_layout_text),
        MARGINS(R.string.reader_layout_margins),
        CHROME(R.string.reader_layout_chrome)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        advancedOpen = savedInstanceState?.getBoolean("advancedLayout") == true
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("advancedLayout", advancedOpen)
    }

    override fun onDialogBack(): Boolean {
        if (!advancedOpen) return false
        advancedOpen = false
        return true
    }

    private val callBack get() = activity as? ReadBookActivity

    override fun onDismiss(dialog: DialogInterface) {
        ReadBookConfig.save()
        super.onDismiss(dialog)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        observeEvent<String>(EventBus.TIP_COLOR) { tipColorRefresh++ }
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                ReadStyleContent()
            }
        }
    }

    @Composable
    private fun ReadStyleContent() {
        var selectedProfile by rememberSaveable { mutableIntStateOf(ReadBookConfig.styleSelect) }
        var shareLayout by rememberSaveable { mutableStateOf(ReadBookConfig.shareLayout) }
        var selectedAnim by rememberSaveable(selectedProfile, shareLayout) {
            mutableIntStateOf(ReadBook.pageAnim())
        }
        var layoutSection by rememberSaveable { mutableStateOf(LayoutSection.TEXT) }
        val templateOnly = ReadBook.usesPageTemplate()
        val hasTemplates = ReadBook.book?.let { it.usesDirectReader && (it.isEpub || !ReadBookConfig.usesAppAppearance) } == true
        ReaderBottomSheetFrame(
            maxHeightFraction = maxSheetHeightFraction,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            minimumMaxHeight = 0.dp
        ) { style ->
            val title = when {
                templateOnly -> R.string.reader_template_title
                advancedOpen -> R.string.reader_layout_settings
                else -> R.string.theme_setting
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (advancedOpen && !templateOnly) {
                    SettingsHeaderButton(R.drawable.ic_arrow_back, R.string.back, style) { advancedOpen = false }
                }
                Text(
                    text = stringResource(title),
                    color = style.primaryText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                SettingsHeaderButton(R.drawable.ic_close_x, R.string.close, style) {
                    dismissAllowingStateLoss()
                }
            }
            if (advancedOpen && !templateOnly) LayoutTabs(layoutSection, style) { layoutSection = it }
            key(advancedOpen, layoutSection, selectedProfile, shareLayout) {
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (templateOnly) {
                        ReaderTextAction(
                            text = stringResource(R.string.reader_template_title),
                            style = style
                        ) { showDialogFragment<ReaderTemplateDialog>() }
                    } else if (advancedOpen) {
                        when (layoutSection) {
                            LayoutSection.TEXT -> {
                                TextMetricSection(style)
                                FontWeightControl(style)
                                TextToolsSection(
                                    style = style,
                                    shareLayout = shareLayout,
                                    onShareLayoutChange = { shareLayout = it }
                                )
                                AnimationSpeedControl(style)
                            }
                            LayoutSection.MARGINS -> ReaderPageMargins(style)
                            LayoutSection.CHROME -> ReaderPageChrome(style, tipColorRefresh) { tipColorRefresh++ }
                        }
                    } else {
                        QuickTextSize(style)
                        fontSelectionChanged
                        val path = ReadBookConfig.textFont
                        QuickSettingRow(
                            title = stringResource(R.string.text_font),
                            value = if (path.isBlank()) stringResource(R.string.default_font)
                                else path.substringAfterLast('/').substringBeforeLast('.'),
                            style = style
                        ) { showDialogFragment<FontSelectDialog> { putBoolean(FontSelectDialog.ARG_READER_SHEET, true) } }
                        QuickSettingRow(
                            title = stringResource(R.string.other_setting), style = style
                        ) { advancedOpen = true }
                        if (hasTemplates) QuickSettingRow(
                            title = stringResource(R.string.reader_template_title), style = style
                        ) { showDialogFragment<ReaderTemplateDialog>() }
                        QuickGroupTitle(stringResource(R.string.background), style)
                        StyleLibrarySection(style, selectedProfile) { selectedProfile = it }
                        QuickGroupTitle(stringResource(R.string.reader_page_mode_global), style, Modifier.padding(top = 18.dp))
                        PageMotionSection(style, selectedAnim) { selectedAnim = it }
                    }
                }
            }
        }
    }

    @Composable
    private fun SettingsHeaderButton(icon: Int, label: Int, style: AppDialogStyle, onClick: () -> Unit) {
        Box(
            modifier = Modifier
                .size(ReaderSheetDefaults.ActionHeight)
                .clickable(role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = stringResource(label),
                tint = style.secondaryText,
                modifier = Modifier.size(18.dp)
            )
        }
    }

    @Composable
    private fun LayoutTabs(selected: LayoutSection, style: AppDialogStyle, onSelect: (LayoutSection) -> Unit) {
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            LayoutSection.entries.forEach { section ->
                val current = selected == section
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = ReaderSheetDefaults.ActionHeight)
                        .selectable(current, role = Role.Tab) { onSelect(section) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(section.label),
                        color = if (current) style.accent else style.secondaryText,
                        fontSize = 13.sp,
                        fontWeight = if (current) FontWeight.SemiBold else FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                    )
                    if (current) {
                        Box(Modifier.align(Alignment.BottomCenter).size(24.dp, 2.dp).background(style.accent))
                    }
                }
            }
        }
    }

    @Composable
    private fun QuickTextSize(style: AppDialogStyle) {
        val range = 5..50
        var value by rememberSaveable { mutableIntStateOf(ReadBookConfig.textSize) }
        fun adjust(delta: Int) {
            value = (value + delta).coerceIn(range)
            ReadBookConfig.textSize = value
            postEvent(EventBus.UP_CONFIG, arrayListOf(8, 5))
        }
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = ReaderSheetDefaults.ActionHeight),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.text_size),
                style = androidx.compose.material3.LocalTextStyle.current.copy(fontSize = 14.sp),
                color = style.primaryText,
                modifier = Modifier.weight(1f)
            )
            AppNumberStepper(
                valueText = value.toString(),
                palette = style.toMiuixPalette(),
                canDecrease = value > range.first,
                canIncrease = value < range.last,
                onDecrease = { adjust(-1) },
                onIncrease = { adjust(1) }
            )
        }
    }

    @Composable
    private fun QuickSettingRow(
        title: String,
        style: AppDialogStyle,
        value: String? = null,
        onClick: () -> Unit
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = ReaderSheetDefaults.ActionHeight)
                .clickable(role = Role.Button, onClick = onClick).padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, color = style.primaryText, fontSize = 14.sp, modifier = Modifier.weight(1f))
            if (value != null) Text(
                value, color = style.secondaryText, fontSize = 13.sp, textAlign = TextAlign.End,
                maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
            )
            Icon(
                painter = painterResource(R.drawable.ic_arrow_right),
                contentDescription = null,
                tint = style.secondaryText,
                modifier = Modifier.size(16.dp)
            )
        }
    }

    @Composable
    private fun QuickGroupTitle(title: String, style: AppDialogStyle, modifier: Modifier = Modifier) {
        Text(
            text = title,
            color = style.primaryText,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = modifier.padding(bottom = 4.dp)
        )
    }

    @Composable
    private fun PageMotionSection(
        style: AppDialogStyle,
        selectedAnim: Int,
        onSelectedAnimChange: (Int) -> Unit
    ) {
        if (ReadBook.book?.usesParagraphReader == true) {
            Text(
                text = stringResource(R.string.reader_page_mode_paragraph_locked),
                color = style.secondaryText,
                fontSize = 13.sp
            )
            return
        }
        val direct = ReadBook.book?.usesDirectReader == true
        val options = ReaderPageModeOptions.options(direct, followLabel = null)
        val currentIndex = options.indexOfFirst { it.animation == selectedAnim }
        LazyRow(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            state = rememberLazyListState(initialFirstVisibleItemIndex = (currentIndex - 1).coerceAtLeast(0)),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(options, key = { it.label }) { option ->
                val anim = option.animation
                val selected = anim == selectedAnim
                val tint = if (selected) style.accent else style.secondaryText
                Column(
                    modifier = Modifier
                        .widthIn(min = 66.dp, max = 105.dp)
                        .heightIn(min = ReaderSheetDefaults.ActionHeight)
                        .selectable(selected, role = Role.Tab) {
                            if (anim != null && (selectedAnim != anim || ReadBook.pageAnim() != anim)) {
                                callBack?.changeReaderPageMode(anim) {
                                    ReadBook.setBookPageAnimation(-1)
                                    ReadBookConfig.pageAnim = anim
                                    ReadBookConfig.save()
                                    onSelectedAnimChange(anim)
                                }
                            }
                        }
                        .padding(horizontal = 5.dp, vertical = 5.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val icon = when (anim) {
                        PageAnim.scrollPageAnim -> R.drawable.ic_arrow_down
                        PageAnim.slidePageAnim -> R.drawable.ic_swap_horiz
                        PageAnim.coverPageAnim -> R.drawable.ic_book_last
                        PageAnim.linkedCoverPageAnim -> R.drawable.ic_view_quilt
                        PageAnim.simulationPageAnim -> R.drawable.ic_bottom_books_e
                        PageAnim.fadePageAnim -> R.drawable.ic_brightness
                        PageAnim.parallaxPageAnim -> R.drawable.ic_sort
                        else -> R.drawable.ic_close_x
                    }
                    Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
                    Text(
                        text = stringResource(option.label),
                        color = tint,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    @Composable
    private fun AnimationSpeedControl(style: AppDialogStyle) {
        var selected by rememberSaveable { mutableIntStateOf(ReadBookConfig.pageAnimationSpeed.preferenceValue) }
        val options = pageAnimationSpeedOptions()
        val index = options.indexOfFirst { it.value == selected.toString() }
        val title = stringResource(R.string.page_animation_speed)
        QuickSettingRow(title = title, value = options.getOrNull(index)?.label, style = style) {
            showComposeChoiceListDialog(
                title = title,
                labels = options.map { it.label },
                selectedIndex = index,
                bottomSheet = true
            ) {
                val speed = PageAnimationSpeed.fromPreference(options[it].value.toInt())
                ReadBookConfig.pageAnimationSpeed = speed
                selected = speed.preferenceValue
            }
        }
    }

    @Composable
    private fun TextToolsSection(
        style: AppDialogStyle,
        shareLayout: Boolean,
        onShareLayoutChange: (Boolean) -> Unit
    ) {
        var chineseMode by rememberSaveable { mutableIntStateOf(AppConfig.chineseConverterType) }
        val chineseLabels = stringArrayResource(R.array.chinese_mode)
        QuickSettingRow(title = stringResource(R.string.text_indent), style = style) { showTextIndentDialog() }
        if (!ReadBookConfig.usingEpubLayout) {
            val title = stringResource(R.string.reader_layout_chinese)
            QuickSettingRow(
                title = title,
                value = chineseLabels.getOrNull(chineseMode),
                style = style
            ) {
                showComposeChoiceListDialog(
                    title = title,
                    labels = chineseLabels.toList(),
                    selectedIndex = chineseMode,
                    bottomSheet = true
                ) { selected ->
                    if (selected != chineseMode) {
                        chineseMode = selected
                        AppConfig.chineseConverterType = selected
                        ChineseUtils.unLoad(*TransType.entries.toTypedArray())
                        postEvent(EventBus.UP_CONFIG, arrayListOf(5))
                    }
                }
            }
        }
        ReaderSwitchRow(
            title = stringResource(R.string.share_layout),
            checked = shareLayout,
            style = style,
            startPadding = 0.dp
        ) { checked ->
            ReadBookConfig.shareLayout = checked
            onShareLayoutChange(checked)
            postEvent(EventBus.UP_CONFIG, arrayListOf(1, 2, 5))
        }
    }

    @Composable
    private fun FontWeightControl(style: AppDialogStyle) {
        var weight by rememberSaveable { mutableIntStateOf(ReadBookConfig.textWeight) }
        ReaderDisplayStepper(
            label = stringResource(R.string.text_font_weight),
            value = weight,
            valueText = weight.toString(),
            range = ReaderFontWeight.MIN..ReaderFontWeight.MAX,
            style = style,
            onValueChangeFinished = { postEvent(EventBus.UP_CONFIG, arrayListOf(8, 9, 6)) },
            onValueChange = { value ->
                weight = value
                ReadBookConfig.textWeight = value
            }
        )
    }

    @Composable
    private fun TextMetricSection(style: AppDialogStyle) {
        val effectiveLetterSpacing = ReadBookConfig.letterSpacing
        var letterSpacing by remember(effectiveLetterSpacing) {
            mutableIntStateOf((effectiveLetterSpacing * 100).roundToInt() + 50)
        }
        var lineSpacing by rememberSaveable { mutableIntStateOf(ReadBookConfig.lineSpacingExtra) }
        var paragraphSpacing by rememberSaveable { mutableIntStateOf(ReadBookConfig.paragraphSpacing) }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val compact = maxWidth < 328.dp || LocalDensity.current.fontScale > 1.3f
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ReaderTextMetricPair(
                    stacked = compact,
                    first = { modifier ->
                        val letterSpacingValue = letterSpacing - 50
                        ReaderDisplayStepper(
                            label = stringResource(R.string.text_letter_spacing),
                            value = letterSpacing,
                            valueText = if (letterSpacingValue == 0) "0" else (letterSpacingValue / 100f).toString(),
                            range = 0..100,
                            style = style,
                            modifier = modifier,
                            onValueChange = {
                                letterSpacing = it
                                ReadBookConfig.letterSpacing = (it - 50) / 100f
                                postEvent(EventBus.UP_CONFIG, arrayListOf(8, 5))
                            }
                        )
                    },
                    second = { modifier ->
                        ReaderDisplayStepper(
                            label = stringResource(R.string.line_size),
                            value = lineSpacing,
                            valueText = ((lineSpacing - 10) / 10f).toString(),
                            range = 0..20,
                            style = style,
                            modifier = modifier,
                            onValueChange = {
                                lineSpacing = it
                                ReadBookConfig.lineSpacingExtra = it
                                postEvent(EventBus.UP_CONFIG, arrayListOf(8, 5))
                            }
                        )
                    }
                )
                ReaderDisplayStepper(
                    label = stringResource(R.string.paragraph_size),
                    value = paragraphSpacing,
                    valueText = (paragraphSpacing / 10f).toString(),
                    range = 0..20,
                    style = style,
                    onValueChange = {
                        paragraphSpacing = it
                        ReadBookConfig.paragraphSpacing = it
                        postEvent(EventBus.UP_CONFIG, arrayListOf(8, 5))
                    }
                )
            }
        }
    }

    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    private fun StyleLibrarySection(
        style: AppDialogStyle,
        selectedIndex: Int,
        onThemeApplied: (Int) -> Unit
    ) {
        val configs = ReadBookConfig.configList.toList()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            configs.forEachIndexed { index, config ->
                StylePreviewItem(
                    config = config,
                    index = index,
                    selected = selectedIndex == index,
                    style = style,
                    onClick = {
                        changeBgTextConfig(index)
                        onThemeApplied(ReadBookConfig.styleSelect)
                    },
                    onLongClick = {
                        showBgTextConfig(index)
                    }
                )
            }
            AddStyleItem(style = style) {
                ReadBookConfig.configList.add(
                    ReadBookConfig.Config(paletteOverrides = 0, paletteOverridesNight = 0)
                )
                showBgTextConfig(ReadBookConfig.configList.lastIndex)
            }
        }
    }

    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    private fun StylePreviewItem(
        config: ReadBookConfig.Config,
        index: Int,
        selected: Boolean,
        style: AppDialogStyle,
        onClick: () -> Unit,
        onLongClick: () -> Unit
    ) {
        val context = LocalContext.current
        val label = when (config.name) {
            "微信读书" -> stringResource(R.string.reader_profile_weread)
            "预设1", "预设2", "预设3", "预设4", "预设5" ->
                stringResource(R.string.reader_profile_preset, config.name.last().digitToInt())
            else -> config.name.ifBlank { stringResource(R.string.text) }
        }
        Column(
            modifier = Modifier.width(62.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .semantics { contentDescription = label }
                    .combinedClickable(
                        onClick = onClick,
                        onLongClick = onLongClick
                    )
            ) {
                AndroidView(
                    factory = { viewContext ->
                        CircleImageView(viewContext).apply {
                            scaleType = ImageView.ScaleType.CENTER_CROP
                            val padding = 6.dpToPx()
                            setPadding(padding, padding, padding, padding)
                        }
                    },
                update = { imageView ->
                    val textColor = ReadBookConfig.profileTextColor(config, index)
                    imageView.setText("Aa")
                    imageView.contentDescription = null
                    imageView.setTypeface(context.uiTypeface())
                    imageView.setTextColor(textColor)
                    imageView.setImageDrawable(ReadBookConfig.profileBackground(config, index, 100, 150))
                    imageView.borderColor = if (selected) context.accentColor else style.stroke.toArgb()
                },
                onRelease = { it.releaseComposeImage() },
                modifier = Modifier.size(48.dp)
            )
            }
            Text(
                text = label,
                color = if (selected) style.accent else style.secondaryText,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 5.dp)
            )
        }
    }

    @Composable
    private fun AddStyleItem(
        style: AppDialogStyle,
        onClick: () -> Unit
    ) {
        Column(
            modifier = Modifier
                .width(62.dp)
                .heightIn(min = 68.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                modifier = Modifier
                    .size(48.dp)
                    .clickable(onClick = onClick),
                shape = CircleShape,
                color = style.fieldSurface,
                contentColor = style.primaryText,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = stringResource(R.string.add),
                        tint = style.primaryText,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Text(
                text = stringResource(R.string.add),
                color = style.secondaryText,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 5.dp)
            )
        }
    }

    private fun showTextIndentDialog() {
        showComposeChoiceListDialog(
            title = getString(R.string.text_indent),
            labels = resources.getStringArray(R.array.indent).toList(),
            selectedIndex = ReadBookConfig.paragraphIndent.length,
            bottomSheet = true
        ) { index ->
            ReadBookConfig.paragraphIndent = "　".repeat(index)
            postEvent(EventBus.UP_CONFIG, arrayListOf(8, 5))
        }
    }

    private fun changeBgTextConfig(index: Int) {
        val oldIndex = ReadBookConfig.styleSelect
        if (index != oldIndex) {
            ReadBook.book?.setPageAnim(-1)
            ReadBookConfig.styleSelect = index
            // Page animation belongs to the selected reading theme. Rebind the
            // delegate now instead of waiting for the activity to be recreated.
            callBack?.upPageAnim()
            postEvent(EventBus.UP_CONFIG, arrayListOf(1, 2, 5))
            if (AppConfig.readBarStyleFollowPage) {
                postEvent(EventBus.UPDATE_READ_ACTION_BAR, true)
            }
        }
    }

    private fun showBgTextConfig(index: Int): Boolean {
        changeBgTextConfig(index)
        view?.post {
            dismissAllowingStateLoss()
            callBack?.showBgTextConfig()
        }
        return true
    }

    @Composable
    private fun pageAnimationSpeedOptions(): List<ReaderOption> {
        return listOf(
            ReaderOption(
                PageAnimationSpeed.EXTREME.preferenceValue.toString(),
                stringResource(R.string.page_animation_speed_extreme)
            ),
            ReaderOption(
                PageAnimationSpeed.STANDARD.preferenceValue.toString(),
                stringResource(R.string.page_animation_speed_standard)
            ),
            ReaderOption(
                PageAnimationSpeed.RELAXED.preferenceValue.toString(),
                stringResource(R.string.page_animation_speed_relaxed)
            ),
            ReaderOption(
                PageAnimationSpeed.ELEGANT.preferenceValue.toString(),
                stringResource(R.string.page_animation_speed_elegant)
            )
        )
    }

    override val curFontPath: String
        get() = ReadBookConfig.textFont

    override fun selectFont(path: String) {
        if (ReadBook.usesPageTemplate()) return
        if (path != ReadBookConfig.textFont || path.isEmpty()) {
            ReadBookConfig.textFont = path
            fontSelectionChanged++
            postEvent(EventBus.UP_CONFIG, arrayListOf(8, 5))
        }
    }
}
