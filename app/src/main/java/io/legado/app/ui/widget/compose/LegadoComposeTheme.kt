package io.legado.app.ui.widget.compose

import androidx.compose.foundation.shape.RoundedCornerShape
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
import io.legado.app.lib.theme.appearance.AppAppearance
import io.legado.app.lib.theme.rememberThemeUiPalette
import io.legado.app.lib.theme.titleTypeface
import io.legado.app.lib.theme.uiTypeface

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
    val themeSignature = rememberThemeUiPalette().signature
    val bodyFamily = remember(context, themeSignature) { FontFamily(context.uiTypeface()) }
    val titleFamily = remember(context, themeSignature) { FontFamily(context.titleTypeface()) }
    val appearance = AppAppearance.current(context)
    val baseColors = MaterialTheme.colorScheme
    val colors = if (appearance != AppAppearance.Style.DEFAULT) {
        val palette = AppAppearance.palette(context)
        baseColors.copy(
            primary = Color(palette.accent),
            onPrimary = Color(palette.onAccent),
            primaryContainer = Color(palette.field),
            onPrimaryContainer = Color(palette.ink),
            background = Color(palette.canvas),
            onBackground = Color(palette.ink),
            surface = Color(palette.paper),
            onSurface = Color(palette.ink),
            surfaceVariant = Color(palette.panel),
            onSurfaceVariant = Color(palette.mutedInk),
            outline = Color(palette.mutedInk),
            outlineVariant = Color(palette.rule),
            surfaceTint = Color(palette.accent),
            surfaceContainerLow = Color(palette.paper),
            surfaceContainer = Color(palette.panel),
            surfaceContainerHigh = Color(palette.field)
        )
    } else {
        baseColors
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
