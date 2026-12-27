package io.legado.app.ui.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FloatingNavigationSpacingTest {
    @Test
    fun regularWidthKeepsTheSameFootprintAndGapForAllStyles() {
        assertEquals(FloatingNavigationSpacing(68, 10, 20, 6), spacing(safeWidth = 390))
    }

    @Test
    fun narrowSafeAreaSpendsWidthOnTargetsBeforePadding() {
        val layout = spacing(safeWidth = 312)
        assertEquals(FloatingNavigationSpacing(68, 4, 0, 0), layout)
        assertFiveTabTargets(312, layout)
    }

    @Test
    fun tightlyFittingTargetsReduceSearchWidthWithoutShrinkingBelow48() {
        val layout = spacing(safeWidth = 292)
        assertEquals(FloatingNavigationSpacing(52, 0, 0, 0), layout)
        assertFiveTabTargets(292, layout)
        assertEquals(FloatingNavigationSpacing(48, 0, 0, 0), spacing(safeWidth = 288))
    }

    @Test
    fun hidingSearchFreesItsWidthAndGapForTheTabs() {
        val layout = spacing(safeWidth = 292, showSearch = false)
        assertEquals(FloatingNavigationSpacing(0, 0, 20, 6), layout)
        assertFiveTabTargets(292, layout)
    }

    private fun spacing(safeWidth: Int, showSearch: Boolean = true) =
        FloatingNavigationSpacing.resolve(
            safeWidth = safeWidth,
            tabCount = 5,
            minimumTarget = 48,
            preferredSearchWidth = if (showSearch) 68 else 0,
            preferredGap = if (showSearch) 10 else 0,
            preferredSidePadding = 20,
            preferredTabPadding = 6
        )

    private fun assertFiveTabTargets(safeWidth: Int, layout: FloatingNavigationSpacing) {
        val tabWidth = safeWidth - layout.searchWidth - layout.gap -
            2 * (layout.sidePadding + layout.tabPadding)
        assertTrue(tabWidth >= 5 * 48)
    }
}
