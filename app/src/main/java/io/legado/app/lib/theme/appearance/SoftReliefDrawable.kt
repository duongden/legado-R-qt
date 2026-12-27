package io.legado.app.lib.theme.appearance

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.util.LruCache
import io.legado.app.help.config.AppConfig
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Renders two blurred shadows once into a stretchable tile for Views and Compose. */
internal class SoftReliefDrawable(
    private val color: Int,
    radius: Float,
    depth: Float,
    private val recessed: Boolean = false,
    private val insetFace: Boolean = !recessed
) : Drawable() {
    private val style = AppAppearance.reliefStyle
    private val radius = radius.roundToInt().coerceAtLeast(1)
    private val depth = depth.roundToInt().coerceAtLeast(1)
    private val night = AppConfig.isNightTheme
    private val blur = this.depth * if (recessed) style.insetBlur else style.raisedBlur
    private val shift = this.depth * if (recessed) style.insetOffset else style.raisedOffset
    private val gutter = if (insetFace) this.depth * style.gutter else 0f
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val source = Rect()
    private val target = Rect()
    private val sourceX = IntArray(4)
    private val sourceY = IntArray(4)
    private val targetX = IntArray(4)
    private val targetY = IntArray(4)
    private var tile: Bitmap? = null
    private var tileSpec: TileSpec? = null

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        if (bounds.isEmpty || Color.alpha(color) == 0) return
        val width = bounds.width()
        val height = bounds.height()
        val pad = gutter.coerceAtMost(minOf(width, height) / 4f)
        val edge = ceil(radius + pad + shift + blur * 1.8f).toInt()
        val side = edge * 2 + 2
        val spec = TileSpec(color, radius, depth, recessed, insetFace, night, minOf(width, side), minOf(height, side))
        if (tileSpec != spec) {
            tile = cache.get(spec) ?: createTile(spec, pad).also { cache.put(spec, it) }
            tileSpec = spec
        }
        // Stretch straight sections only. Short tabs and toolbars use their real
        // height so their shadow corners have the same blur as larger surfaces.
        val edgeX = if (width > spec.width) edge else 0
        val edgeY = if (height > spec.height) edge else 0
        sliceEdges(sourceX, 0, spec.width, edgeX)
        sliceEdges(sourceY, 0, spec.height, edgeY)
        sliceEdges(targetX, bounds.left, bounds.right, edgeX)
        sliceEdges(targetY, bounds.top, bounds.bottom, edgeY)
    }

    override fun draw(canvas: Canvas) {
        if (bounds.isEmpty) return
        val bitmap = tile ?: return
        for (row in 0..2) {
            for (col in 0..2) {
                target.set(targetX[col], targetY[row], targetX[col + 1], targetY[row + 1])
                if (target.isEmpty) continue
                source.set(sourceX[col], sourceY[row], sourceX[col + 1], sourceY[row + 1])
                canvas.drawBitmap(bitmap, source, target, paint)
            }
        }
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Android")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    private data class TileSpec(
        val color: Int,
        val radius: Int,
        val depth: Int,
        val recessed: Boolean,
        val insetFace: Boolean,
        val night: Boolean,
        val width: Int,
        val height: Int
    )

    private companion object {
        val cache = object : LruCache<TileSpec, Bitmap>(6 * 1024 * 1024) {
            override fun sizeOf(key: TileSpec, value: Bitmap) = value.byteCount
        }

        fun sliceEdges(edges: IntArray, start: Int, end: Int, edge: Int) {
            edges[0] = start
            edges[1] = start + edge
            edges[2] = end - edge
            edges[3] = end
        }

        fun fadeRaisedShadow(bitmap: Bitmap, face: RectF, radius: Float, pad: Float) {
            val fadeWidth = pad - .5f
            if (fadeWidth <= 0f) return
            val width = bitmap.width
            val height = bitmap.height
            val pixels = IntArray(width * height)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
            val horizontalDistances = FloatArray(width) { x ->
                val center = x + .5f
                maxOf(face.left + radius - center, center - (face.right - radius), 0f)
            }
            // Round the falloff around the face itself so the halo follows the
            // corners and reaches zero before a parent can clip it.
            for (y in 0 until height) {
                val center = y + .5f
                val dy = maxOf(face.top + radius - center, center - (face.bottom - radius), 0f)
                for (x in 0 until width) {
                    val dx = horizontalDistances[x]
                    val distanceSquared = dx * dx + dy * dy
                    if (distanceSquared <= radius * radius) continue
                    val distance = sqrt(distanceSquared) - radius
                    val progress = (1f - distance / fadeWidth).coerceAtLeast(0f)
                    val opacity = progress * progress * (3f - 2f * progress)
                    val index = y * width + x
                    val alpha = (Color.alpha(pixels[index]) * opacity).roundToInt()
                    pixels[index] = (pixels[index] and 0x00FFFFFF) or (alpha shl 24)
                }
            }
            bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
        }
    }

    private fun createTile(spec: TileSpec, pad: Float): Bitmap {
        val width = spec.width.toFloat()
        val height = spec.height.toFloat()
        val bitmap = Bitmap.createBitmap(spec.width, spec.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val face = RectF(pad, pad, width - pad, height - pad)
        val radius = spec.radius.toFloat().coerceAtMost(minOf(face.width(), face.height()) / 2f)
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL) }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = spec.color }
        val light = if (spec.night) style.nightLight else style.dayLight
        val dark = if (spec.night) style.nightDark else style.dayDark

        if (spec.recessed) {
            canvas.drawRoundRect(face, radius, radius, fill)
            val clip = Path().apply { addRoundRect(face, radius, radius, Path.Direction.CW) }
            val outer = RectF(face).apply { inset(-blur * 3f, -blur * 3f) }
            canvas.save()
            canvas.clipPath(clip)
            fun innerShadow(tint: Int, offset: Float) {
                val hole = RectF(face).apply { offset(offset, offset) }
                val inverse = Path().apply {
                    fillType = Path.FillType.EVEN_ODD
                    addRect(outer, Path.Direction.CW)
                    addRoundRect(hole, radius, radius, Path.Direction.CW)
                }
                shadow.color = tint
                canvas.drawPath(inverse, shadow)
            }
            innerShadow(dark, shift)
            innerShadow(light, -shift)
            canvas.restore()
        } else {
            fun castShadow(tint: Int, offset: Float) {
                shadow.color = tint
                val footprint = RectF(face).apply { offset(offset, offset) }
                canvas.drawRoundRect(footprint, radius, radius, shadow)
            }
            castShadow(light, -shift)
            castShadow(dark, shift)
            fadeRaisedShadow(bitmap, face, radius, pad)
            canvas.drawRoundRect(face, radius, radius, fill)
        }
        return bitmap
    }
}
