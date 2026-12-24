package io.legado.app.help.book

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportFileNamesTest {
    @Test
    fun preservesExistingVietnameseNamesAndExtension() {
        assertEquals("Đường về [2].epub", ExportFileNames.fileName("Đường về [2]", "epub"))
    }

    @Test
    fun distinctInvalidNamesDoNotReplaceTheSameExport() {
        val first = ExportFileNames.fileName("Tập 1/2\n", "txt")
        val second = ExportFileNames.fileName("Tập 1:2\n", "txt")
        assertTrue(first.startsWith("Tập 1_2_"))
        assertTrue(first.endsWith(".txt"))
        assertFalse(first.any { it == '/' || it == '\n' })
        assertNotEquals(first, second)
        assertNotEquals(first, ExportFileNames.fileName("Tập 1_2_", "txt"))
        assertEquals(first, ExportFileNames.fileName("Tập 1/2\n", "txt"))
    }

    @Test
    fun longUnicodeNamesKeepACompleteExtensionAndValidCodePoints() {
        val result = ExportFileNames.fileName("📖".repeat(80), "epub")
        assertTrue(result.endsWith(".epub"))
        assertTrue(result.toByteArray().size <= 240)
        assertTrue(result.substringBefore('-').chunked(2).all { it == "📖" })
    }
}
