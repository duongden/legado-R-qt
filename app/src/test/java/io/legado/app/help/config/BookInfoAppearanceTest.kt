package io.legado.app.help.config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BookInfoAppearanceTest {
    @Test
    fun existingStyleKeysAndFallbackStayCompatible() {
        for (style in BookInfoPageStyle.entries) {
            assertEquals(style, BookInfoPageStyle.fromKey(style.key))
        }
        assertEquals(BookInfoPageStyle.CLASSIC, BookInfoPageStyle.fromKey(null))
    }

    @Test
    fun optionalAccentsHaveIndependentDayAndNightColors() {
        assertEquals(BookInfoAccentPreset.THEME, BookInfoAccentPreset.fromKey("obsolete"))
        assertNull(BookInfoAccentPreset.THEME.color(false))
        assertNull(BookInfoAccentPreset.THEME.color(true))
        for (preset in BookInfoAccentPreset.entries.filter { it != BookInfoAccentPreset.THEME }) {
            assertEquals(preset, BookInfoAccentPreset.fromKey(preset.key))
            assertNotEquals(preset.color(false), preset.color(true))
        }
    }
}
