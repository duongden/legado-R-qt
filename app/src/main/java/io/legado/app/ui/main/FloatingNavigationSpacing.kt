package io.legado.app.ui.main

internal data class FloatingNavigationSpacing(
    val searchWidth: Int,
    val gap: Int,
    val sidePadding: Int,
    val tabPadding: Int
) {
    companion object {
        fun resolve(
            safeWidth: Int,
            tabCount: Int,
            minimumTarget: Int,
            preferredSearchWidth: Int,
            preferredGap: Int,
            preferredSidePadding: Int,
            preferredTabPadding: Int
        ): FloatingNavigationSpacing {
            // Budget space for one target per tab before distributing optional spacing.
            val extra = (safeWidth - tabCount * minimumTarget).coerceAtLeast(0)
            val searchWidth = if (preferredSearchWidth == 0) 0 else {
                extra.coerceIn(minimumTarget, preferredSearchWidth)
            }
            val remaining = (extra - searchWidth).coerceAtLeast(0)
            val gap = minOf(preferredGap, remaining)
            val tabPadding = minOf(preferredTabPadding, (remaining - gap) / 2)
            val sidePadding = minOf(preferredSidePadding, (remaining - gap) / 2 - tabPadding)
            return FloatingNavigationSpacing(searchWidth, gap, sidePadding, tabPadding)
        }
    }
}
