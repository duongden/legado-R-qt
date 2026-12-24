package io.legado.app.help.book

import org.junit.Assert.assertEquals
import org.junit.Test

class ChapterHeadingTest {
    @Test
    fun separatesAnAuthoredNumberWithoutChangingChapterContent() {
        val raw = "Chương 12: Khoảng lặng"
        val parts = ChapterHeading.split(raw)
        assertEquals("12", parts.number)
        assertEquals("Khoảng lặng", parts.title)
        assertEquals(raw, raw.take(parts.titleStart) + parts.title)
        assertEquals("", ChapterHeading.split("Chapter IV").title)
        assertEquals("Một", ChapterHeading.split("Chương Một").number)
        assertEquals("Trở về", ChapterHeading.split("Chương Mười Hai: Trở về").title)
        assertEquals("Chương dùng làm chủ đề", ChapterHeading.split("Chương dùng làm chủ đề").title)
        assertEquals("Chương 12: Khoảng lặng", ChapterHeading.split("Chương 12 Chương 12: Khoảng lặng").title)
    }

    @Test
    fun separatesNumberFromTitlePromotedFromTheFirstParagraph() {
        val heading = ChapterHeading.splitRenderedTitle("Chương 1Buổi sớm", "Chương 1")
        assertEquals("1", heading.number)
        assertEquals("Buổi sớm", heading.title)
        assertEquals("Chương 1".length, heading.titleStart)
        assertEquals("12", ChapterHeading.splitRenderedTitle("Chương 12: Trở về", "Chương 2").number)
    }

    @Test
    fun normalizesOnlyGeneratedTxtTitles() {
        assertEquals("第13章", ChapterHeading.autoTxtTitle("第1章(13)", 12, noToc = true))
        assertEquals("第1章(13)", ChapterHeading.autoTxtTitle("第1章(13)", 12, noToc = false))
        assertEquals("第1章 序言(13)", ChapterHeading.autoTxtTitle("第1章 序言(13)", 12, noToc = true))
    }
}
