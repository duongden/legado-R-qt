package io.legado.app.help.config

/**
 * Old profiles lack per-color intent. Keep the full stored palette when their
 * colors differ from the bundled preset, so their background and ink stay paired.
 */
internal object ReaderPaletteOverrides {
    const val LEGACY = -1
    const val BACKGROUND = 1
    const val TEXT = 2
    const val ACCENT = 4
    const val STATUS_ICON = 8
    const val ALL = BACKGROUND or TEXT or ACCENT or STATUS_ICON

    fun resolve(saved: Int, matchesInheritedPreset: Boolean): Int = when {
        saved in 0..ALL -> saved
        matchesInheritedPreset -> 0
        else -> ALL
    }
}
