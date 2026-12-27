package io.legado.app.lib.theme

import android.content.Context
import android.graphics.Typeface
import android.graphics.fonts.Font as AndroidFont
import android.graphics.fonts.FontFamily as AndroidFontFamily
import android.graphics.fonts.FontStyle as AndroidFontStyle
import android.os.Build
import android.util.LruCache
import androidx.annotation.RequiresApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import splitties.init.appCtx

/** Noto Sans provides the Latin glyphs. The platform supplies glyphs outside the family. */
internal object ReadingSans {
    const val FAMILY = "legado-noto-sans"
    const val REGULAR_ASSET = "typography/noto-sans.ttf"
    const val ITALIC_ASSET = "typography/noto-sans-italic.ttf"
    const val REGULAR_WEB_PATH = "/__legado_typography__/noto-sans.ttf"
    const val ITALIC_WEB_PATH = "/__legado_typography__/noto-sans-italic.ttf"

    val available: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O

    private val weights = listOf(400, 500, 600, 700)
    private val readerWeights = LruCache<Int, Typeface>(16)

    val composeFamily: FontFamily by lazy {
        FontFamily(weights.flatMap { value ->
            val weight = FontWeight(value)
            val axes = FontVariation.Settings(FontVariation.weight(value))
            listOf(
                Font(REGULAR_ASSET, appCtx.assets, weight, FontStyle.Normal, axes),
                Font(ITALIC_ASSET, appCtx.assets, weight, FontStyle.Italic, axes)
            )
        })
    }

    val uiTypeface: Typeface by lazy {
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ->
                runCatching { uiTypefaceWithFallback(appCtx) }.getOrElse { readerTypeface(400) }
            available -> readerTypeface(400)
            else -> Typeface.SANS_SERIF
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun uiTypefaceWithFallback(context: Context): Typeface {
        val fonts = weights.flatMap { weight ->
            listOf(
                AndroidFont.Builder(context.assets, REGULAR_ASSET)
                    .setFontVariationSettings("'wght' $weight")
                    .setWeight(weight)
                    .setSlant(AndroidFontStyle.FONT_SLANT_UPRIGHT)
                    .build(),
                AndroidFont.Builder(context.assets, ITALIC_ASSET)
                    .setFontVariationSettings("'wght' $weight")
                    .setWeight(weight)
                    .setSlant(AndroidFontStyle.FONT_SLANT_ITALIC)
                    .build()
            )
        }
        val family = AndroidFontFamily.Builder(fonts.first())
        fonts.drop(1).forEach(family::addFont)
        return Typeface.CustomFallbackBuilder(family.build())
            .setSystemFallback("sans-serif")
            .setStyle(AndroidFontStyle(400, AndroidFontStyle.FONT_SLANT_UPRIGHT))
            .build()
    }

    fun readerTypeface(weight: Int): Typeface {
        if (!available) return Typeface.SANS_SERIF
        return readerWeights.get(weight) ?: runCatching {
            Typeface.Builder(appCtx.assets, REGULAR_ASSET)
                .setFontVariationSettings("'wght' $weight")
                .setWeight(weight)
                .setFallback("sans-serif")
                .build()
        }.getOrNull()?.also { readerWeights.put(weight, it) } ?: Typeface.SANS_SERIF
    }
}
