package io.legado.app.ui.book.read.config

import android.content.Context
import android.graphics.drawable.GradientDrawable
import io.legado.app.R
import io.legado.app.lib.theme.appearance.AppAppearance
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.bottomBackground
import io.legado.app.lib.theme.primaryColor
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.lib.theme.themeCardColorOrDefault
import io.legado.app.lib.theme.usesDefaultAppColors
import io.legado.app.lib.theme.UiCorner
import io.legado.app.utils.ColorUtils
import io.legado.app.utils.dpToPx

object ReaderSheetStyle {

    internal fun appearancePalette(context: Context): AppAppearance.Palette? {
        val useAppPalette = AppAppearance.isEnabled(context) || context.usesDefaultAppColors()
        return if (useAppPalette) AppAppearance.palette(context) else null
    }

    internal fun errorInkRes(night: Boolean): Int =
        if (night) R.color.md_red_200 else R.color.md_red_900

    data class Palette(
        val surface: Int,
        val panel: Int,
        val panelStrong: Int,
        val stroke: Int,
        val textColor: Int,
        val secondaryTextColor: Int,
        val primaryColor: Int,
        val accentColor: Int,
        val fromAppAppearance: Boolean = false
    )

    fun resolveReadAloud(context: Context): Palette {
        val colors = appearancePalette(context) ?: return resolve(context)
        return Palette(
            surface = colors.canvas,
            panel = colors.paper,
            panelStrong = colors.panel,
            stroke = colors.rule,
            textColor = colors.ink,
            secondaryTextColor = colors.mutedInk,
            primaryColor = colors.accent,
            accentColor = colors.accent,
            fromAppAppearance = true
        )
    }

    fun resolve(context: Context, baseColor: Int = context.bottomBackground): Palette {
        val base = baseColor
        val isLight = ColorUtils.isColorLight(base)
        val textColor = context.primaryTextColor
        val accentColor = context.accentColor
        val primaryColor = context.primaryColor
        val cardColor = context.themeCardColorOrDefault()
        val surfaceBase = ColorUtils.blendColors(base, cardColor, if (isLight) 0.86f else 0.64f)
        val surface = ColorUtils.blendColors(
            surfaceBase,
            primaryColor,
            if (isLight) 0.08f else 0.16f
        )
        val panel = ColorUtils.blendColors(
            surface,
            accentColor,
            if (isLight) 0.06f else 0.12f
        )
        val panelStrong = ColorUtils.blendColors(
            surface,
            primaryColor,
            if (isLight) 0.14f else 0.22f
        )
        val strokeBase = ColorUtils.blendColors(primaryColor, textColor, 0.3f)
        val stroke = ColorUtils.adjustAlpha(strokeBase, if (isLight) 0.2f else 0.28f)
        return Palette(
            surface = surface,
            panel = panel,
            panelStrong = panelStrong,
            stroke = stroke,
            textColor = textColor,
            secondaryTextColor = context.secondaryTextColor,
            primaryColor = primaryColor,
            accentColor = accentColor
        )
    }

    fun topSheetDrawable(palette: Palette, radiusDp: Float = 10f): GradientDrawable {
        val radius = UiCorner.scaledDp(radiusDp)
        return GradientDrawable().apply {
            cornerRadii = floatArrayOf(
                radius, radius,
                radius, radius,
                0f, 0f,
                0f, 0f
            )
            setColor(palette.surface)
            setStroke(1.dpToPx(), palette.stroke)
        }
    }

    fun blockDrawable(fillColor: Int, strokeColor: Int, radiusDp: Float = 10f): GradientDrawable {
        return GradientDrawable().apply {
            cornerRadius = UiCorner.scaledDp(radiusDp)
            setColor(fillColor)
            setStroke(1.dpToPx(), strokeColor)
        }
    }
}
