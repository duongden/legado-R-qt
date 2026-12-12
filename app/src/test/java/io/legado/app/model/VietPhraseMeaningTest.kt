package io.legado.app.model

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class VietPhraseMeaningTest {
    private fun cached(vararg entries: Pair<String, String>): DoubleArrayTrie {
        val file = File.createTempFile("vietphrase-meaning", ".dat")
        return try {
            file.outputStream().use { DoubleArrayTrie().save(it, entries.toList()) }
            DoubleArrayTrie().apply { loadMapped(file) }
        } finally {
            file.delete()
        }
    }

    private fun fixture(value: String) =
        TranslationData(DoubleArrayTrie(), cached("一飞" to value), emptyMap())

    @Test fun textAndTitleUseFirstVietPhraseMeaningFromExistingDat() {
        for (separator in listOf("/", "|", "¦", "／", "｜", "∕", "⁄", "|khác/", "/khác|")) {
            val data = fixture("vừa bay ${separator} Nhất Phi")
            assertEquals(separator, "Vừa bay", TranslationEngine.translate("一飞", data))
            assertEquals(separator, "Chương 1: Vừa bay",
                TranslationEngine.chapterTitle("第一章 一飞", data))
        }
    }

    @Test fun selectionUsesSameMeaningAsRenderedText() {
        assertEquals(listOf(TranslationEngine.SourceSpan(0, 2)),
            TranslationEngine.sourceSpansForSelection("Vừa bay", "一飞", 0, 3, fixture("vừa bay|Nhất Phi")))
    }

    @Test fun otherPunctuationAndRuleOutputRemainLiteral() {
        assertEquals("Vừa bay, chợt dừng; nhìn lại",
            TranslationEngine.translate("一飞", fixture("vừa bay, chợt dừng; nhìn lại")))
        val rules = TranslationRules.parse("<n:1-2>分之<n:1-2>={1}/{0}").requireValid()
        assertEquals("3/4", TranslationEngine.translate("四分之三", fixture("vừa bay|Nhất Phi").copy(rules = rules)))
    }

    @Test fun namesStillTakePriorityAndKeepTheirExistingPolicy() {
        val data = fixture("vừa bay|Nhất Phi").copy(names = cached("一飞" to "Nhất Phi|tên riêng"))
        assertEquals("Nhất Phi|tên riêng", TranslationEngine.translate("一飞", data))
    }
}
