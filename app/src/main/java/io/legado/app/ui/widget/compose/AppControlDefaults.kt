package io.legado.app.ui.widget.compose

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.UiCorner
import io.legado.app.lib.theme.appearance.AppAppearance

internal object AppControlDefaults {
    const val PressOverlay = 0.10f
    const val HoverOverlay = 0.06f
    val TouchSize = 48.dp
    val SliderTrackHeight = 4.dp
    val SliderThumbSize = 16.dp
    val Gap = 8.dp
    val PanelPadding = 16.dp
    val ReliefDepth = 6.dp
    val ButtonReliefDepth = 4.dp
}

@Composable
internal fun AppFloatingSurface(
    color: Color,
    contentColor: Color,
    radius: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val style = AppAppearance.current(context)
    val shape = RoundedCornerShape(radius)
    if (style == AppAppearance.Style.NEUMORPHISM) {
        val gutter = AppControlDefaults.ReliefDepth * AppAppearance.reliefStyle.gutter
        val radiusPx = with(LocalDensity.current) { radius.toPx() }
        Box(modifier.softReliefBackground(color.toArgb(), radiusPx).padding(gutter)) {
            Surface(shape = shape, color = Color.Transparent, contentColor = contentColor, content = content)
        }
        return
    }

    val stroke = if (AppConfig.isEInkMode) contentColor else {
        UiCorner.panelBorderColor(context)?.takeIf { style == AppAppearance.Style.DEFAULT }?.let(::Color)
    }
    Surface(
        modifier = modifier,
        shape = shape,
        color = color,
        contentColor = contentColor,
        border = stroke?.let { BorderStroke(1.dp, it) },
        shadowElevation = when {
            AppConfig.isEInkMode -> 0.dp
            style == AppAppearance.Style.EDITORIAL -> 2.dp
            else -> 4.dp
        },
        content = content
    )
}
