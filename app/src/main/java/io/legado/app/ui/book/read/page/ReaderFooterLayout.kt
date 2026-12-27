package io.legado.app.ui.book.read.page

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ReplacementSpan
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import io.legado.app.R
import io.legado.app.help.config.ReadTipConfig

/** Places the three physical reader-tip slots on one line without overlapping. */
class ReaderFooterLayout(context: Context, attrs: AttributeSet?) : ViewGroup(context, attrs) {
    private val labelGap = resources.getDimensionPixelSize(R.dimen.reader_footer_label_gap)
    private var measuredGap = 0

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val labels = (0 until childCount).map(::getChildAt).filter { it.visibility == View.VISIBLE }
        val gapCount = (labels.size - 1).coerceAtLeast(0)
        measuredGap = if (gapCount == 0) 0 else minOf(labelGap, width / gapCount)
        val heightSpec = getChildMeasureSpec(heightMeasureSpec, 0, LayoutParams.WRAP_CONTENT)
        val maxLabelWidth = MeasureSpec.makeMeasureSpec(width, MeasureSpec.AT_MOST)
        labels.forEach { it.measure(maxLabelWidth, heightSpec) }

        // A long title uses the space left over after the page and progress labels.
        val (titles, compact) = labels.partition {
            it.tag == ReadTipConfig.chapterTitle || it.tag == ReadTipConfig.bookName
        }
        var remaining = width - gapCount * measuredGap
        for (group in listOf(compact, titles)) {
            val ordered = group.sortedBy { it.measuredWidth }
            ordered.forEachIndexed { index, label ->
                val limit = remaining / (ordered.size - index)
                if (label.measuredWidth > limit) {
                    label.measure(MeasureSpec.makeMeasureSpec(limit, MeasureSpec.EXACTLY), heightSpec)
                }
                remaining -= label.measuredWidth
            }
        }
        setMeasuredDimension(width, resolveSize(labels.maxOfOrNull { it.measuredHeight } ?: 0, heightMeasureSpec))
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val startLabel = getChildAt(0)?.takeIf { it.visibility == View.VISIBLE }
        val centerLabel = getChildAt(1)?.takeIf { it.visibility == View.VISIBLE }
        val endLabel = getChildAt(2)?.takeIf { it.visibility == View.VISIBLE }
        val startLimit = startLabel?.let { it.measuredWidth + measuredGap } ?: 0
        val endLimit = width - (endLabel?.let { it.measuredWidth + measuredGap } ?: 0)
        startLabel?.placeAt(0)
        endLabel?.placeAt(width - endLabel.measuredWidth)
        centerLabel?.let {
            val latest = (endLimit - it.measuredWidth).coerceAtLeast(startLimit)
            it.placeAt(((width - it.measuredWidth) / 2).coerceIn(startLimit, latest))
        }
    }

    private fun View.placeAt(x: Int) {
        val y = (this@ReaderFooterLayout.height - measuredHeight) / 2
        layout(x, y, x + measuredWidth, y + measuredHeight)
    }
}

/** Keeps the combined legacy slot readable while retaining its plain-text label for accessibility. */
internal fun formatReaderPageProgress(page: String, progress: String, gapPx: Int): CharSequence {
    if (progress.isEmpty()) return page
    return SpannableString("$page $progress").apply {
        setSpan(
            ReaderLabelGapSpan(gapPx), page.length, page.length + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        )
    }
}

private class ReaderLabelGapSpan(private val widthPx: Int) : ReplacementSpan() {
    override fun getSize(
        paint: Paint, text: CharSequence, start: Int, end: Int, fm: Paint.FontMetricsInt?
    ): Int = widthPx

    override fun draw(
        canvas: Canvas, text: CharSequence, start: Int, end: Int, x: Float,
        top: Int, y: Int, bottom: Int, paint: Paint
    ) = Unit
}
