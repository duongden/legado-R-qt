package io.legado.app.ui.widget

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.Insets

internal object ActionPopupPlacement {
    fun safeBounds(host: IntSize, insets: Insets, margin: Int, bottomGap: Int): IntRect {
        val width = host.width.coerceAtLeast(1)
        val height = host.height.coerceAtLeast(1)
        val left = (insets.left + margin).coerceIn(0, width - 1)
        val top = (insets.top + margin).coerceIn(0, height - 1)
        return IntRect(
            left = left,
            top = top,
            right = (width - insets.right - margin).coerceIn(left + 1, width),
            bottom = (height - insets.bottom - margin - bottomGap).coerceIn(top + 1, height)
        )
    }

    fun position(anchor: IntRect, safe: IntRect, popup: IntSize, gap: Int, rtl: Boolean): IntOffset {
        val desiredX = if (rtl) anchor.left else anchor.right - popup.width
        val below = anchor.bottom + gap
        val above = anchor.top - gap - popup.height
        val fitsBelow = below >= safe.top && below + popup.height <= safe.bottom
        val fitsAbove = above >= safe.top && above + popup.height <= safe.bottom
        val desiredY = when {
            fitsBelow -> below
            fitsAbove -> above
            safe.bottom - below >= anchor.top - gap - safe.top -> below
            else -> above
        }
        return IntOffset(
            x = desiredX.coerceIn(safe.left, (safe.right - popup.width).coerceAtLeast(safe.left)),
            y = desiredY.coerceIn(safe.top, (safe.bottom - popup.height).coerceAtLeast(safe.top))
        )
    }
}
