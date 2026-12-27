package io.legado.app.ui.book.read.config

import android.content.DialogInterface
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import io.legado.app.R
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.lib.theme.bottomBackground
import io.legado.app.lib.theme.onAppAccentColor
import io.legado.app.lib.theme.appearance.AppAppearance
import io.legado.app.model.ReadBook
import io.legado.app.ui.book.read.ReadBookActivity
import io.legado.app.ui.widget.compose.AppDialogStyle
import io.legado.app.ui.widget.compose.AppControlDefaults
import io.legado.app.ui.widget.compose.AppThemedStepperSlider
import io.legado.app.ui.widget.compose.LegadoMiuixSwitch
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.usesGestureNavigation

object ReaderSheetDefaults {
    val MaxHeightFraction = 0.72f
    val ContentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
    val SectionPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp)
    val SectionGap = 8.dp
    val ActionHeight = AppControlDefaults.TouchSize
}

@Composable
fun rememberReaderMenuDialogStyle(): AppDialogStyle {
    val context = LocalContext.current
    val base = rememberAppDialogStyle()
    val page = if (AppConfig.readBarStyleFollowPage && !ReadBook.usesPageTemplate()) {
        ReadBookConfig.solidPageBackgroundColor()
    } else null
    if (ReadBookConfig.canFollowAppPalette && AppAppearance.current(context) == AppAppearance.Style.DEFAULT) {
        if (page == null) return base
        val inherited = ReadBookConfig.inheritedPagePalette
        val ink = ReadBookConfig.textColor
        val accent = ReadBookConfig.textAccentColor
        return base.copy(
            surface = Color(page),
            fieldSurface = Color(inherited?.field ?: ColorUtils.blendARGB(page, ink, .08f)),
            primaryText = Color(ink),
            secondaryText = Color(inherited?.mutedInk ?: ColorUtils.blendARGB(ink, page, .18f)),
            accent = Color(accent),
            onAccent = Color(context.onAppAccentColor(accent))
        )
    }
    val palette = ReaderSheetStyle.resolve(context, page ?: context.bottomBackground)
    return base.copy(
        surface = Color(palette.surface),
        fieldSurface = Color(palette.panel),
        primaryText = Color(palette.textColor),
        secondaryText = Color(palette.secondaryTextColor),
        accent = Color(palette.accentColor),
        onAccent = Color(context.onAppAccentColor(palette.accentColor)),
        stroke = Color(palette.stroke)
    )
}

abstract class ReaderBottomSheetComposeDialogFragment : ComposeDialogFragment() {

    override val dialogTheme: Int = R.style.Theme_Legado_ComposeDialog_Bottom
    override val dialogGravity: Int = Gravity.BOTTOM
    override val dialogWindowAnimations: Int = R.style.AnimDialogBottom
    override val dialogWidth: Int = ViewGroup.LayoutParams.MATCH_PARENT
    override val dialogHeight: Int = ViewGroup.LayoutParams.WRAP_CONTENT
    protected open val maxSheetHeightFraction: Float = ReaderSheetDefaults.MaxHeightFraction

    private var bottomDialogRegistered = false

    override fun onStart() {
        super.onStart()
        registerBottomDialog()
        dialog?.window?.run {
            clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setBackgroundDrawableResource(android.R.color.transparent)
            decorView.setPadding(0, 0, 0, 0)
            val attr = attributes
            attr.dimAmount = 0f
            attr.gravity = Gravity.BOTTOM
            attr.windowAnimations = if (AppConfig.isEInkMode) 0 else R.style.AnimDialogBottom
            attributes = attr
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }

    override fun onDismiss(dialog: DialogInterface) {
        unregisterBottomDialog()
        super.onDismiss(dialog)
    }

    private fun registerBottomDialog() {
        if (bottomDialogRegistered) return
        (activity as? ReadBookActivity)?.let {
            it.bottomDialog++
            bottomDialogRegistered = true
        }
    }

    private fun unregisterBottomDialog() {
        if (!bottomDialogRegistered) return
        (activity as? ReadBookActivity)?.let {
            it.bottomDialog--
        }
        bottomDialogRegistered = false
    }
}

@Composable
fun ReaderBottomSheetFrame(
    modifier: Modifier = Modifier,
    maxHeightFraction: Float = ReaderSheetDefaults.MaxHeightFraction,
    contentPadding: PaddingValues = ReaderSheetDefaults.ContentPadding,
    minimumMaxHeight: Dp = 280.dp,
    content: @Composable (AppDialogStyle) -> Unit
) {
    val style = rememberReaderMenuDialogStyle()
    val maxHeight = (LocalConfiguration.current.screenHeightDp * maxHeightFraction)
        .dp.coerceAtLeast(minimumMaxHeight)
    val shape = RoundedCornerShape(topStart = style.panelRadius, topEnd = style.panelRadius)
    val gestureNavigation = ViewCompat.getRootWindowInsets(LocalView.current)?.usesGestureNavigation == true
    val gestures = WindowInsets.mandatorySystemGestures
        .only(if (gestureNavigation) WindowInsetsSides.Horizontal else WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
    val safeInsets = WindowInsets.safeDrawing
        .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
        .union(gestures)
    CompositionLocalProvider(
        LocalTextStyle provides LocalTextStyle.current.copy(fontFamily = style.bodyFontFamily)
    ) {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .heightIn(max = maxHeight),
            shape = shape,
            color = style.surface,
            contentColor = style.primaryText,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(safeInsets)
                    .padding(contentPadding),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                content(style)
            }
        }
    }
}

@Composable
fun ReaderSheetHeader(
    title: String,
    style: AppDialogStyle,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = style.primaryText,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            subtitle?.takeIf { it.isNotBlank() }?.let {
                Text(
                    text = it,
                    color = style.secondaryText,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
        }
        trailing?.let {
            Spacer(modifier = Modifier.width(10.dp))
            it()
        }
    }
}

@Composable
fun ReaderSectionCard(
    style: AppDialogStyle,
    modifier: Modifier = Modifier,
    title: String? = null,
    contentPadding: PaddingValues = ReaderSheetDefaults.SectionPadding,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(style.actionRadius),
        color = style.fieldSurface,
        contentColor = style.primaryText,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(ReaderSheetDefaults.SectionGap)
        ) {
            title?.takeIf { it.isNotBlank() }?.let {
                Text(
                    text = it,
                    color = style.accent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            content()
        }
    }
}

@Composable
fun ReaderTextAction(
    text: String,
    style: AppDialogStyle,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val bgColor = if (selected) style.accent.copy(alpha = 0.18f) else style.fieldSurface
    val textColor = if (enabled) style.primaryText else style.secondaryText.copy(alpha = 0.55f)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = ReaderSheetDefaults.ActionHeight)
            .clip(RoundedCornerShape(style.actionRadius))
            .background(bgColor)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * FlowRow asks weighted children for intrinsic widths, which slider subcomposition cannot supply.
 * Assign equal widths in a Row, or give each control the available width in a Column.
 */
@Composable
internal fun ReaderTextMetricPair(
    stacked: Boolean,
    first: @Composable (Modifier) -> Unit,
    second: @Composable (Modifier) -> Unit,
) {
    val spacing = Arrangement.spacedBy(12.dp)
    if (stacked) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = spacing) {
            first(Modifier.fillMaxWidth())
            second(Modifier.fillMaxWidth())
        }
    } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = spacing) {
            first(Modifier.weight(1f))
            second(Modifier.weight(1f))
        }
    }
}

@Composable
internal fun ReaderDisplayStepper(
    label: String,
    value: Int,
    valueText: String,
    range: IntRange,
    style: AppDialogStyle,
    modifier: Modifier = Modifier,
    onValueChangeFinished: (() -> Unit)? = null,
    onValueChange: (Int) -> Unit
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(label, color = style.primaryText, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        AppThemedStepperSlider(
            value = value,
            range = range,
            valueText = valueText,
            onValueChange = onValueChange,
            palette = style.toMiuixPalette(),
            onValueChangeFinished = onValueChangeFinished
        )
    }
}

@Composable
fun ReaderSwitchRow(
    title: String,
    checked: Boolean,
    style: AppDialogStyle,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    startPadding: Dp = 8.dp,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = ReaderSheetDefaults.ActionHeight)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(start = startPadding, top = 8.dp, end = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (enabled) style.primaryText else style.secondaryText.copy(alpha = 0.55f),
                fontSize = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            summary?.takeIf { it.isNotBlank() }?.let {
                Text(
                    text = it,
                    color = style.secondaryText,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        LegadoMiuixSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            palette = style.toMiuixPalette(),
            enabled = enabled
        )
    }
}

@Composable
fun ReaderSegmentedOptions(
    options: List<ReaderOption>,
    selectedValue: String,
    style: AppDialogStyle,
    modifier: Modifier = Modifier,
    scrollable: Boolean = false,
    pillStyle: Boolean = false,
    onSelected: (String) -> Unit
) {
    val horizontalPadding = if (pillStyle || scrollable) 12.dp else 8.dp
    val verticalPadding = if (pillStyle) 6.dp else 8.dp
    Row(
        modifier = modifier.fillMaxWidth().selectableGroup()
            .then(if (scrollable) Modifier.horizontalScroll(rememberScrollState()) else Modifier),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        options.forEach { option ->
            val selected = option.value == selectedValue
            val itemWidth = if (scrollable) Modifier else Modifier.weight(1f)
            Row(
                modifier = itemWidth
                    .heightIn(min = 30.dp)
                    .clip(RoundedCornerShape(style.actionRadius))
                    .background(if (selected) style.accent else style.fieldSurface)
                    .selectable(selected = selected, role = Role.RadioButton) { onSelected(option.value) }
                    .padding(horizontal = horizontalPadding, vertical = verticalPadding),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = option.label,
                    color = if (selected) style.onAccent else style.primaryText,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

data class ReaderOption(
    val value: String,
    val label: String
)
