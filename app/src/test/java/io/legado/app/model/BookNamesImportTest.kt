package io.legado.app.model

import org.junit.Assert.*
import org.junit.Test

class BookNamesImportTest {
    @get:org.junit.Rule val folder = org.junit.rules.TemporaryFolder()

    @Test fun previewAndMergeAreExplicit() {
        val saved = mapOf("林凡" to "Lâm Phàm", "古月" to "Cổ Nguyệt")
        val parsed = BookNamesImport.read("\uFEFF林凡=Lin Fan\n葉子=Diệp Tử\n葉子=Diệp Tử\ninvalid".byteInputStream())
        assertEquals(BookNamesImport.Preview(1, 1, 1, 1), BookNamesImport.preview(saved, parsed))
        assertEquals("Lâm Phàm", BookNamesImport.apply(saved, parsed, BookNamesImport.Action.KEEP_EXISTING)["林凡"])
        assertEquals("Lin Fan", BookNamesImport.apply(saved, parsed, BookNamesImport.Action.UPDATE)["林凡"])
        assertFalse("古月" in BookNamesImport.apply(saved, parsed, BookNamesImport.Action.REPLACE))
        assertTrue(runCatching { BookNamesImport.read(byteArrayOf(0xff.toByte()).inputStream()) }.isFailure)
    }

    @Test fun appliesImportedNamesOnlyToSelectedBook() {
        val global = DoubleArrayTrie().apply {
            val file = folder.newFile()
            file.outputStream().use { save(it, listOf("林凡" to "Lin Fan")) }
            loadMapped(file)
        }
        val blank = DoubleArrayTrie()
        val fallback = TranslationData(global, blank, emptyMap(), TranslationRules.EMPTY)
        val constructor = TranslationData::class.java.constructors.firstOrNull {
            it.parameterCount == 5 && it.parameterTypes.last() == io.legado.app.model.dictionary.ITrieDictionary::class.java
        }
        fun forBook(name: String): String {
            val local = BookNamesDictionary(BookNamesImport.parse("林凡=$name").entries)
            val data = constructor?.newInstance(global, blank, emptyMap<String, String>(), TranslationRules.EMPTY, local)
                as? TranslationData ?: fallback
            return TranslationEngine.translate("林凡", data)
        }
        val a = forBook("Lâm Phàm")
        val b = forBook("Lâm Phi")
        val other = TranslationEngine.translate("林凡", fallback)
        println("BOOK_NAMES a=$a; b=$b; unconfigured=$other")
        assertEquals("Lâm Phàm", a)
        assertEquals("Lâm Phi", b)
        assertEquals("Lin Fan", other)
    }
}
