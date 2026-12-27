package io.legado.app.ui.config

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.R
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ThemeConfig
import io.legado.app.lib.theme.appearance.AppAppearance
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppDialogOptionGroup
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.toMiuixPalette

class AppearancePreviewDialog : ComposeDialogFragment() {
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = ComposeView(requireContext()).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        val currentStyle = AppAppearance.current(context)
        setContent {
            var styleKey by rememberSaveable { mutableStateOf(currentStyle.key) }
            val style = AppAppearance.Style.fromKey(styleKey)
            val styles = AppAppearance.Style.entries
            AppDialogFrame(
                title = stringResource(R.string.app_appearance_preview),
                content = {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        AppDialogOptionGroup(
                            title = stringResource(R.string.app_appearance_style),
                            options = styles.map {
                                stringResource(when (it) {
                                    AppAppearance.Style.DEFAULT -> R.string.app_appearance_default
                                    AppAppearance.Style.EDITORIAL -> R.string.app_appearance_editorial
                                    AppAppearance.Style.NEUMORPHISM -> R.string.app_appearance_neumorphism
                                })
                            },
                            selectedIndex = styles.indexOf(style),
                            onSelected = { styleKey = styles[it].key }
                        )
                        AppearanceSample(style, night = false)
                        AppearanceSample(style, night = true)
                    }
                },
                actions = {
                    val dialogStyle = rememberAppDialogStyle()
                    LegadoMiuixActionButton(
                        text = stringResource(R.string.close),
                        palette = dialogStyle.toMiuixPalette(),
                        cornerRadius = dialogStyle.actionRadius,
                        onClick = ::dismissAllowingStateLoss
                    )
                    if (currentStyle == AppAppearance.Style.DEFAULT && style == AppAppearance.Style.DEFAULT && !AppConfig.isEInkMode) {
                        LegadoMiuixActionButton(
                            text = stringResource(R.string.app_appearance_apply_ink_colors),
                            palette = dialogStyle.toMiuixPalette(),
                            cornerRadius = dialogStyle.actionRadius,
                            primary = true,
                            onClick = {
                                dismissAllowingStateLoss()
                                ThemeConfig.applyDefaultAppColors(context)
                            }
                        )
                    }
                }
            )
        }
    }
}

@Composable
private fun AppearanceSample(style: AppAppearance.Style, night: Boolean) {
    val palette = AppAppearance.palette(style, night)
    val editorial = style == AppAppearance.Style.EDITORIAL
    Column(
        modifier = Modifier.fillMaxWidth()
            .background(Color(palette.paper), RoundedCornerShape(if (editorial) 8.dp else 20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = stringResource(if (night) R.string.theme_night_short else R.string.theme_day_short),
            color = Color(palette.accent), fontSize = 12.sp
        )
        Text(
            text = stringResource(R.string.app_appearance_preview_title),
            color = Color(palette.ink), fontSize = 18.sp,
            fontFamily = if (editorial) FontFamily.Serif else FontFamily.SansSerif
        )
        HorizontalDivider(color = Color(palette.rule))
        Text(
            text = stringResource(R.string.app_appearance_preview_text),
            color = Color(palette.ink),
            fontFamily = if (style == AppAppearance.Style.DEFAULT) FontFamily.SansSerif else FontFamily.Serif,
            fontSize = 15.sp, lineHeight = 22.sp
        )
    }
}
