package io.legado.app.help.config

import io.legado.app.ui.book.info.BookInfoComposeActivity
import io.legado.app.ui.book.info.BookInfoNavigator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BookInfoAppearanceTest {
    @Test
    fun bookDetailUsesOneActivity() {
        assertEquals(BookInfoComposeActivity::class.java, BookInfoNavigator.targetClass())
    }

    @Test
    fun legacyUtilitiesGainPrimaryActionsAndKeepOptionalChoices() {
        val legacy = listOf(
            BookInfoQuickActionItem(BookInfoQuickActionType.SOURCE, alias = "Nguồn khác"),
            BookInfoQuickActionItem(BookInfoQuickActionType.TOC),
            BookInfoQuickActionItem(BookInfoQuickActionType.GROUP, enabled = false),
            BookInfoQuickActionItem(BookInfoQuickActionType.GALLERY, enabled = false)
        )
        val unified = BookInfoQuickActionConfig.forUnifiedDetail(legacy)
        assertEquals(
            listOf(BookInfoQuickActionType.TOC, BookInfoQuickActionType.GROUP,
                BookInfoQuickActionType.REFRESH, BookInfoQuickActionType.SOURCE),
            unified.filter { it.enabled }.map { it.type }
        )
        assertEquals("Nguồn khác", unified.first { it.type == BookInfoQuickActionType.SOURCE }.alias)
        assertFalse(unified.first { it.type == BookInfoQuickActionType.GALLERY }.enabled)
        assertEquals(unified, BookInfoQuickActionConfig.forUnifiedDetail(unified))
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
