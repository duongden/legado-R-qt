@file:Suppress("unused")

package io.legado.app.lib.theme

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.StateListDrawable
import android.view.View
import androidx.annotation.ColorInt
import androidx.core.content.ContextCompat
import androidx.core.graphics.toColorInt
import androidx.fragment.app.Fragment
import io.legado.app.R
import io.legado.app.constant.PreferKey
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ThemeConfig
import io.legado.app.utils.ColorUtils
import io.legado.app.utils.dpToPx
import io.legado.app.lib.theme.appearance.AppAppearance

/**
 * @author Karim Abou Zeid (kabouzeid)
 */
@ColorInt
fun Context.getPrimaryTextColor(dark: Boolean): Int {
    return if (dark) {
        ContextCompat.getColor(this, R.color.md_light_primary_text)
    } else {
        ContextCompat.getColor(this, R.color.md_dark_primary_text)
    }
}

@ColorInt
fun Context.getSecondaryTextColor(dark: Boolean): Int {
    return if (dark) {
        ContextCompat.getColor(this, R.color.md_light_secondary)
    } else {
        ContextCompat.getColor(this, R.color.md_dark_primary_text)
    }
}

@ColorInt
fun Context.getPrimaryDisabledTextColor(dark: Boolean): Int {
    return if (dark) {
        ContextCompat.getColor(this, R.color.md_light_disabled)
    } else {
        ContextCompat.getColor(this, R.color.md_dark_disabled)
    }
}

@ColorInt
fun Context.getSecondaryDisabledTextColor(dark: Boolean): Int {
    return if (dark) {
        ContextCompat.getColor(
            this,
            androidx.appcompat.R.color.secondary_text_disabled_material_light
        )
    } else {
        ContextCompat.getColor(
            this,
            androidx.appcompat.R.color.secondary_text_disabled_material_dark
        )
    }
}

val Context.primaryColor: Int
    get() = ThemeStore.primaryColor(this)

val Context.primaryColorDark: Int
    get() = ThemeStore.primaryColorDark(this)

val Context.accentColor: Int
    get() = ThemeStore.accentColor(this)

@ColorInt
internal fun Context.onAppAccentColor(@ColorInt accent: Int = accentColor): Int {
    if (!AppConfig.isEInkMode && !AppAppearance.isEnabled(this)) {
        val palette = AppAppearance.palette(this)
        if (accent == palette.accent) return palette.onAccent
        val opaque = ColorUtils.stripAlpha(accent)
        val white = androidx.core.graphics.ColorUtils.calculateContrast(Color.WHITE, opaque)
        val black = androidx.core.graphics.ColorUtils.calculateContrast(Color.BLACK, opaque)
        return if (white >= black) Color.WHITE else Color.BLACK
    }
    return if (ColorUtils.isColorLight(accent)) Color.BLACK else Color.WHITE
}

val Context.backgroundColor: Int
    get() = if (!AppConfig.isEInkMode && ThemeConfig.hasUsableBgImage(this)) {
        Color.TRANSPARENT
    } else {
        ThemeStore.backgroundColor(this)
    }

val Context.bottomBackground: Int
    get() = ThemeStore.bottomBackground(this)

val Context.primaryTextColor: Int
    get() = when {
        AppConfig.isEInkMode -> AppConfig.uiFontColor.toThemeTextColorOrNull()
            ?: defaultThemeTextColor(AppConfig.isNightTheme)
        AppAppearance.isEnabled(this) -> AppAppearance.palette(this).ink
        else -> AppConfig.uiFontColor.toThemeTextColorOrNull() ?: AppAppearance.palette(this).ink
    }

val Context.titleTextColor: Int
    get() = when {
        AppConfig.isEInkMode -> AppConfig.titleFontColor.toThemeTextColorOrNull()
            ?: defaultThemeTextColor(AppConfig.isNightTheme)
        AppAppearance.isEnabled(this) -> AppAppearance.palette(this).ink
        else -> AppConfig.titleFontColor.toThemeTextColorOrNull() ?: AppAppearance.palette(this).ink
    }

val Context.transparentNavBar: Boolean
    get() = ThemeStore.transparentNavBar(this)

val Context.secondaryTextColor: Int
    get() {
        val palette = AppAppearance.palette(this)
        val custom = AppConfig.uiFontColor.toThemeTextColorOrNull()
        return when {
            AppConfig.isEInkMode -> ColorUtils.withAlpha(primaryTextColor, 0.72f)
            AppAppearance.isEnabled(this) || custom == null || custom == palette.ink -> palette.mutedInk
            else -> ColorUtils.withAlpha(custom, 0.72f)
        }
    }

val Context.primaryDisabledTextColor: Int
    get() = getPrimaryDisabledTextColor(!AppConfig.isNightTheme)

val Context.secondaryDisabledTextColor: Int
    get() = getSecondaryDisabledTextColor(!AppConfig.isNightTheme)

val Fragment.primaryColor: Int
    get() = ThemeStore.primaryColor(requireContext())

val Fragment.primaryColorDark: Int
    get() = ThemeStore.primaryColorDark(requireContext())

val Fragment.accentColor: Int
    get() = ThemeStore.accentColor(requireContext())

val Fragment.backgroundColor: Int
    get() = requireContext().backgroundColor

val Fragment.bottomBackground: Int
    get() = ThemeStore.bottomBackground(requireContext())

val Fragment.primaryTextColor: Int
    get() = requireContext().primaryTextColor

val Fragment.secondaryTextColor: Int
    get() = requireContext().secondaryTextColor

val Fragment.primaryDisabledTextColor: Int
    get() = requireContext().getPrimaryDisabledTextColor(!AppConfig.isNightTheme)

val Fragment.secondaryDisabledTextColor: Int
    get() = requireContext().getSecondaryDisabledTextColor(!AppConfig.isNightTheme)

@ColorInt
fun String?.toThemeTextColorOrNull(): Int? {
    val raw = this?.trim()?.takeIf { it.isNotBlank() } ?: return null
    val withoutPrefix = raw
        .removePrefix("#")
        .removePrefix("0x")
        .removePrefix("0X")
    val candidate = if (
        withoutPrefix.length in setOf(6, 8) &&
        withoutPrefix.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
    ) {
        "#$withoutPrefix"
    } else {
        raw
    }
    return kotlin.runCatching { candidate.toColorInt() }.getOrNull()
}

@ColorInt
fun defaultThemeTextColor(isNightTheme: Boolean): Int {
    return if (isNightTheme) Color.WHITE else Color.BLACK
}

fun defaultThemeTextColorHex(isNightTheme: Boolean): String {
    return if (isNightTheme) "#FFFFFF" else "#000000"
}

val Context.buttonDisabledColor: Int
    get() = if (AppConfig.isNightTheme) {
        ContextCompat.getColor(this, R.color.md_dark_disabled)
    } else {
        ContextCompat.getColor(this, R.color.md_light_disabled)
    }

val Context.isDarkTheme: Boolean
    get() = AppConfig.isNightTheme

val Fragment.isDarkTheme: Boolean
    get() = requireContext().isDarkTheme

val Context.elevation: Float
    @SuppressLint("PrivateResource")
    get() {
        return if (AppConfig.elevation < 0) {
            ThemeUtils.resolveFloat(
                this,
                android.R.attr.elevation,
                resources.getDimension(com.google.android.material.R.dimen.design_appbar_elevation)
            )
        } else {
            AppConfig.elevation.toFloat().dpToPx()
        }
    }

val Context.filletBackground: Drawable
    get() {
        return UiCorner.panelRounded(this, backgroundColor, UiCorner.panelRadius(this))
    }

val Context.dialogSurfaceBackground: GradientDrawable
    get() {
        val surfaceColor = themeColorOrNull(PreferKey.themeCardColor)
            ?: ContextCompat.getColor(this, R.color.dialog_surface)
        return UiCorner.opaqueRounded(surfaceColor, UiCorner.panelRadius(this))
    }

fun Context.filletTopBackground(@ColorInt color: Int): GradientDrawable {
    val radius = UiCorner.panelRadius(this)
    return GradientDrawable().apply {
        cornerRadii = floatArrayOf(radius, radius, radius, radius, 0f, 0f, 0f, 0f)
        setColor(color)
    }
}

/** A fresh drawable per view: selector state must never be shared between controls. */
fun Context.filletControlBackground(): Drawable {
    val baseAlpha = if (isDarkTheme) 0x33 else 0x1A
    val activeAlpha = if (isDarkTheme) 0x55 else 0x33
    fun shape(alpha: Int) = GradientDrawable().apply {
        cornerRadius = UiCorner.actionRadius(this@filletControlBackground)
        setColor(androidx.core.graphics.ColorUtils.setAlphaComponent(primaryColor, alpha))
    }
    return StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_pressed), shape(activeAlpha))
        addState(intArrayOf(android.R.attr.state_selected), shape(activeAlpha))
        addState(intArrayOf(android.R.attr.state_checked), shape(activeAlpha))
        addState(intArrayOf(), shape(baseAlpha))
    }
}

fun View.applyThemedFilletControlBackground() {
    val left = paddingLeft
    val top = paddingTop
    val right = paddingRight
    val bottom = paddingBottom
    background = context.filletControlBackground()
    setPadding(left, top, right, bottom)
}
