package io.legado.app.ui.widget

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.Insets
import org.junit.Assert.assertEquals
import org.junit.Test

class ActionPopupPlacementTest {
    private val safe = ActionPopupPlacement.safeBounds(
        IntSize(800, 460), Insets.of(42, 24, 28, 30), margin = 8, bottomGap = 8
    )

    @Test
    fun landscapeCutoutAndGestureAreaLeaveAVisibleMargin() {
        assertEquals(IntRect(50, 32, 764, 414), safe)
        assertEquals(
            IntOffset(50, 64),
            ActionPopupPlacement.position(IntRect(12, 20, 52, 56), safe, IntSize(244, 192), 8, rtl = false)
        )
    }

    @Test
    fun opensAboveAnAnchorNearTheGestureBar() {
        assertEquals(
            IntOffset(520, 176),
            ActionPopupPlacement.position(IntRect(733, 368, 783, 414), safe, IntSize(244, 184), 8, rtl = false)
        )
    }

    @Test
    fun alignsToTheLogicalEndInRightToLeftLayout() {
        val anchor = IntRect(300, 100, 348, 148)
        assertEquals(
            IntOffset(300, 156),
            ActionPopupPlacement.position(anchor, safe, IntSize(180, 144), 8, rtl = true)
        )
        assertEquals(
            IntOffset(168, 156),
            ActionPopupPlacement.position(anchor, safe, IntSize(180, 144), 8, rtl = false)
        )
    }
}
