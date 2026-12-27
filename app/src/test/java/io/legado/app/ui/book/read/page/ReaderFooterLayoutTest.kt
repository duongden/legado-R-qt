package io.legado.app.ui.book.read.page

import android.app.Application
import android.text.Spanned
import android.text.TextPaint
import android.text.style.ReplacementSpan
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import io.legado.app.R
import io.legado.app.help.config.ReadTipConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReaderFooterLayoutTest {
    private val context get() = RuntimeEnvironment.getApplication()

    @Test
    fun centeredPageAndTrailingProgressStayInTheirSlots() {
        val footer = footer(null, "22/41", "38.5%")
        footer.layoutAtWidth(340)
        val center = footer.getChildAt(1)
        val right = footer.getChildAt(2)
        assertEquals((340 - center.width) / 2, center.left)
        assertEquals(340, right.right)
        assertTrue(right.left - center.right >= gap())
    }

    @Test
    fun longLabelsAtLargeFontSizeCannotOverlapOrCrowdOutProgress() {
        val footer = footer("Một chương rất dài để kiểm tra kích thước", "112/369", "100.0%")
        footer.getChildAt(0).tag = ReadTipConfig.chapterTitle
        footer.layoutAtWidth(240)
        val (left, center, right) = (0..2).map(footer::getChildAt)
        assertTrue(center.left - left.right >= gap())
        assertTrue(right.left - center.right >= gap())
        assertEquals(240, right.right)
        val progressWidth = (right as TextView).paint.measureText("100.0%")
        assertTrue("Progress gets ${right.width}px and needs ${progressWidth}px", right.width >= progressWidth)
    }

    @Test
    fun hiddenLabelsLeaveSpaceForTheOnlyRemainingSlot() {
        val label = "Đang đọc tới cuối chương này"
        val footer = footer(null, null, label)
        footer.layoutAtWidth(400)
        val right = footer.getChildAt(2) as TextView
        assertEquals(View.GONE, footer.getChildAt(0).visibility)
        assertEquals(View.GONE, footer.getChildAt(1).visibility)
        assertEquals(400, right.right)
        assertTrue(right.width >= right.paint.measureText(label))
    }

    @Test
    fun combinedSlotUsesAMeasuredGapAndRetainsReadablePlainText() {
        val text = formatReaderPageProgress("3/10", "42.5%", gap()) as Spanned
        val space = text.getSpans(4, 5, ReplacementSpan::class.java).single()
        assertEquals("3/10 42.5%", text.toString())
        assertEquals(gap(), space.getSize(TextPaint(), text, 4, 5, null))
        assertEquals("3/10", formatReaderPageProgress("3/10", "", gap()))
    }

    private fun gap() = context.resources.getDimensionPixelSize(R.dimen.reader_footer_label_gap)

    private fun footer(vararg labels: String?): ReaderFooterLayout =
        ReaderFooterLayout(context, null).also { footer ->
            labels.forEach { label ->
                footer.addView(
                    TextView(context).apply {
                        text = label
                        textSize = 24f
                        setSingleLine()
                        visibility = if (label == null) View.GONE else View.VISIBLE
                    },
                    ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                )
            }
        }

    private fun ReaderFooterLayout.layoutAtWidth(width: Int) {
        measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        layout(0, 0, measuredWidth, measuredHeight)
    }
}
