package io.legado.app.ui.book.read.epub

import io.legado.app.ui.book.read.ReadMenuButtonConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DirectReaderMenuPolicyTest {
    @Test fun `ordinary text retains replacement in both engines and EPUB retains native behavior`() {
        assertTrue(ReadMenuButtonConfig.supportsReplaceRules(isEpub = false, directReader = false))
        assertTrue(ReadMenuButtonConfig.supportsReplaceRules(isEpub = false, directReader = true))
        assertTrue(ReadMenuButtonConfig.supportsReplaceRules(isEpub = true, directReader = false))
        assertFalse(ReadMenuButtonConfig.supportsReplaceRules(isEpub = true, directReader = true))
    }

    @Test fun `direct hides unsupported buttons while retaining saved native layout`() {
        val original = ReadMenuButtonConfig.defaultLayout()
        val filtered = ReadMenuButtonConfig.forDirectReader(original)
        val ids = (filtered.firstRow + filtered.secondRow).map { it.id }
        assertFalse(ids.contains(ReadMenuButtonConfig.Builtin.PARAGRAPH_RULES))
        assertFalse(ids.contains(ReadMenuButtonConfig.Builtin.REPLACE_RULE))
        assertFalse(ids.contains(ReadMenuButtonConfig.Builtin.BUBBLE))
        assertTrue(ids.contains(ReadMenuButtonConfig.Builtin.CATALOG))
        assertTrue(ids.contains(ReadMenuButtonConfig.Builtin.READ_STYLE))
        assertTrue(ids.contains(ReadMenuButtonConfig.Builtin.READ_ALOUD))
        assertEquals(ReadMenuButtonConfig.defaultLayout(), original)
    }

    @Test fun `ordinary direct permits replacement without restoring other unsupported buttons`() {
        val original = ReadMenuButtonConfig.defaultLayout()
        val filtered = ReadMenuButtonConfig.forDirectReader(original, allowReplaceRules = true)
        val ids = (filtered.firstRow + filtered.secondRow).map { it.id }
        assertTrue(ids.contains(ReadMenuButtonConfig.Builtin.REPLACE_RULE))
        assertFalse(ids.contains(ReadMenuButtonConfig.Builtin.SEARCH))
        assertFalse(ids.contains(ReadMenuButtonConfig.Builtin.PARAGRAPH_RULES))
        assertFalse(ids.contains(ReadMenuButtonConfig.Builtin.BUBBLE))
        assertTrue(ids.contains(ReadMenuButtonConfig.Builtin.CATALOG))
        assertEquals(ReadMenuButtonConfig.defaultLayout(), original)
    }

    @Test fun `template mode hides native theme actions in both rows without changing saved menu`() {
        val night = ReadMenuButtonConfig.builtin(ReadMenuButtonConfig.Builtin.NIGHT_THEME)
        val style = ReadMenuButtonConfig.builtin(ReadMenuButtonConfig.Builtin.READ_STYLE)
        val custom = ReadMenuButtonConfig.ButtonRef(ReadMenuButtonConfig.TYPE_CUSTOM, "42")
        val original = ReadMenuButtonConfig.ButtonLayout(
            firstRow = listOf(night, custom), secondRow = listOf(style, night)
        )
        val filtered = ReadMenuButtonConfig.forDirectReader(original, templateOnly = true)
        assertEquals(listOf(custom), filtered.firstRow)
        assertEquals(listOf(style), filtered.secondRow)
        assertFalse(ReadMenuButtonConfig.supportsDirectReader(night, templateOnly = true))
        assertTrue(ReadMenuButtonConfig.supportsDirectReader(style, templateOnly = true))
        assertEquals(original, ReadMenuButtonConfig.forDirectReader(original))
    }

    @Test fun `stock reader puts common actions in one row and retains the remaining actions`() {
        val stock = ReadMenuButtonConfig.defaultLayout()
        val compact = ReadMenuButtonConfig.visibleLayout(stock, isStock = true)
        val overflow = ReadMenuButtonConfig.stockOverflow(stock, compact, isStock = true)

        assertEquals(listOf("catalog", "readAloud", "readStyle", "setting"), compact.firstRow.map { it.id })
        assertTrue(compact.secondRow.isEmpty())
        assertTrue(ReadMenuButtonConfig.stockSearchAvailable(stock, isStock = true))
        val search = ReadMenuButtonConfig.builtin(ReadMenuButtonConfig.Builtin.SEARCH)
        assertEquals((stock.firstRow + stock.secondRow).toSet(), (compact.firstRow + overflow + search).toSet())
        assertTrue(compact.firstRow.intersect(overflow.toSet()).isEmpty())

        val direct = ReadMenuButtonConfig.forDirectReader(stock, templateOnly = true)
        assertFalse(ReadMenuButtonConfig.stockSearchAvailable(direct, isStock = true))
        val directVisible = ReadMenuButtonConfig.visibleLayout(direct, isStock = true)
        val directOverflow = ReadMenuButtonConfig.stockOverflow(direct, directVisible, isStock = true)
        assertEquals(listOf("catalog", "readAloud", "readStyle", "setting"), directVisible.firstRow.map { it.id })
        assertEquals((direct.firstRow + direct.secondRow).toSet(), (directVisible.firstRow + directOverflow).toSet())
    }

    @Test fun `compact presentation leaves customized rows and metadata intact`() {
        val stock = ReadMenuButtonConfig.defaultLayout()
        val custom = stock.copy(firstRow = listOf(stock.firstRow.first().copy(titleOverride = "My search")))
        assertEquals(custom, ReadMenuButtonConfig.visibleLayout(custom, isStock = false))
        assertTrue(ReadMenuButtonConfig.stockOverflow(custom, custom, isStock = false).isEmpty())
    }

    @Test fun `replacement availability does not change saved custom buttons or button order`() {
        val replacement = ReadMenuButtonConfig.builtin(ReadMenuButtonConfig.Builtin.REPLACE_RULE)
        val catalog = ReadMenuButtonConfig.builtin(ReadMenuButtonConfig.Builtin.CATALOG)
        val custom = ReadMenuButtonConfig.ButtonRef(ReadMenuButtonConfig.TYPE_CUSTOM, "42")
        val original = ReadMenuButtonConfig.ButtonLayout(
            firstRow = listOf(custom, replacement, catalog),
            secondRow = listOf(replacement, custom)
        )
        val ordinary = ReadMenuButtonConfig.forDirectReader(original, allowReplaceRules = true)
        val epub = ReadMenuButtonConfig.forDirectReader(original)
        assertEquals(original, ordinary)
        assertEquals(listOf(custom, catalog), epub.firstRow)
        assertEquals(listOf(custom), epub.secondRow)
        assertTrue(ReadMenuButtonConfig.supportsDirectReader(replacement, allowReplaceRules = true))
        assertFalse(ReadMenuButtonConfig.supportsDirectReader(replacement))
        assertTrue(ReadMenuButtonConfig.supportsDirectReader(custom))
        assertTrue(ReadMenuButtonConfig.supportsDirectReader(custom, allowReplaceRules = true))
    }
}
