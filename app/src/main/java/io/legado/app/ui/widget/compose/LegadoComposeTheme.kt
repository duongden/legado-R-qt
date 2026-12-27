package io.legado.app.ui.widget.compose

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Shapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ThemeConfig
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.onAppAccentColor
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.lib.theme.appearance.AppAppearance
import io.legado.app.lib.theme.rememberThemeUiPalette
import io.legado.app.lib.theme.titleFontFamily
import io.legado.app.lib.theme.uiFontFamily

/**
 * 统一的 Compose 主题字体下发。
 *
 * 项目早先只在 AppDialogFrame 等个别作用域里 `LocalTextStyle.copy(fontFamily=...)`，导致大量
 * Compose Text 回退到系统字体、标题字体几乎不生效。用本包裹在 ComposeView 的 setContent 根或
 * 各共享脚手架（AppManagementScaffold / ComposePreferenceScreen / AppDialogFrame）外层，即可让
 * 其内所有未显式指定 fontFamily 的文本都继承主题「界面字体」，标题样式继承「标题字体」。
 */
@Composable
fun LegadoComposeTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val ui = rememberThemeUiPalette()
    val themeSignature = ui.signature
    val bodyFamily = remember(context, themeSignature) { context.uiFontFamily() }
    val titleFamily = remember(context, themeSignature) { context.titleFontFamily() }
    val appearance = AppAppearance.current(context)
    val baseColors = MaterialTheme.colorScheme
    val night = AppConfig.isNightTheme
    val colors = remember(context, baseColors, themeSignature, appearance, night) {
        val palette = if (appearance == AppAppearance.Style.DEFAULT) {
            AppAppearance.Palette(
                canvas = ThemeConfig.getFallbackBackgroundColor(context),
                paper = ui.cardColor,
                panel = ui.mutedColor,
                field = ui.searchFieldBackgroundColor,
                ink = context.primaryTextColor,
                mutedInk = context.secondaryTextColor,
                accent = context.accentColor,
                onAccent = context.onAppAccentColor(),
                rule = ui.dividerColor
            )
        } else AppAppearance.palette(appearance, night)
        baseColors.withAppearanceColors(palette)
    }
    MaterialTheme(
        colorScheme = colors,
        shapes = when (appearance) {
            AppAppearance.Style.EDITORIAL -> Shapes(
                extraSmall = RoundedCornerShape(4.dp),
                small = RoundedCornerShape(6.dp),
                medium = RoundedCornerShape(8.dp),
                large = RoundedCornerShape(12.dp),
                extraLarge = RoundedCornerShape(16.dp)
            )
            AppAppearance.Style.NEUMORPHISM -> Shapes(
                extraSmall = RoundedCornerShape(8.dp),
                small = RoundedCornerShape(12.dp),
                medium = RoundedCornerShape(18.dp),
                large = RoundedCornerShape(24.dp),
                extraLarge = RoundedCornerShape(28.dp)
            )
            AppAppearance.Style.DEFAULT -> MaterialTheme.shapes
        },
        typography = MaterialTheme.typography.withUiFontFamilies(bodyFamily, titleFamily)
    ) {
        CompositionLocalProvider(
            LocalTextStyle provides LocalTextStyle.current.copy(fontFamily = bodyFamily)
        ) {
            content()
        }
    }
}

internal fun ColorScheme.withAppearanceColors(palette: AppAppearance.Palette): ColorScheme {
    val opaqueCanvas = palette.canvas or 0xff000000.toInt()
    val tint = ColorUtils.compositeColors(palette.field, opaqueCanvas)
    val onTint = listOf(palette.accent, palette.ink, android.graphics.Color.BLACK)
        .firstOrNull { ColorUtils.calculateContrast(it, tint) >= 4.5 } ?: android.graphics.Color.WHITE
    return copy(
        primary = Color(palette.accent), onPrimary = Color(palette.onAccent),
        primaryContainer = Color(palette.field), onPrimaryContainer = Color(onTint),
        secondary = Color(palette.accent), onSecondary = Color(palette.onAccent),
        secondaryContainer = Color(palette.field), onSecondaryContainer = Color(onTint),
        tertiary = Color(palette.accent), onTertiary = Color(palette.onAccent),
        tertiaryContainer = Color(palette.field), onTertiaryContainer = Color(onTint),
        background = Color(palette.canvas), onBackground = Color(palette.ink),
        surface = Color(palette.paper), onSurface = Color(palette.ink),
        surfaceVariant = Color(palette.panel), onSurfaceVariant = Color(palette.mutedInk),
        outline = Color(palette.mutedInk), outlineVariant = Color(palette.rule),
        surfaceTint = Color(palette.accent), surfaceDim = Color(palette.panel),
        surfaceBright = Color(palette.paper), surfaceContainerLowest = Color(palette.paper),
        surfaceContainerLow = Color(palette.paper), surfaceContainer = Color(palette.panel),
        surfaceContainerHigh = Color(palette.field), surfaceContainerHighest = Color(palette.field)
    )
}

/** 把界面字体设为正文/标签默认，标题字体设为 display/headline/titleLarge。 */
private fun Typography.withUiFontFamilies(body: FontFamily, title: FontFamily): Typography = copy(
    displayLarge = displayLarge.copy(fontFamily = title),
    displayMedium = displayMedium.copy(fontFamily = title),
    displaySmall = displaySmall.copy(fontFamily = title),
    headlineLarge = headlineLarge.copy(fontFamily = title),
    headlineMedium = headlineMedium.copy(fontFamily = title),
    headlineSmall = headlineSmall.copy(fontFamily = title),
    titleLarge = titleLarge.copy(fontFamily = title),
    titleMedium = titleMedium.copy(fontFamily = body),
    titleSmall = titleSmall.copy(fontFamily = body),
    bodyLarge = bodyLarge.copy(fontFamily = body),
    bodyMedium = bodyMedium.copy(fontFamily = body),
    bodySmall = bodySmall.copy(fontFamily = body),
    labelLarge = labelLarge.copy(fontFamily = body),
    labelMedium = labelMedium.copy(fontFamily = body),
    labelSmall = labelSmall.copy(fontFamily = body)
)
