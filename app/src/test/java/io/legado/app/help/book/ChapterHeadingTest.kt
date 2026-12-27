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
    fun separatesTheKnownBookNameAndKeepsTheOriginalTextOffsets() {
        val raw = "Khung trời cũ — Chương 12: Khoảng lặng"
        val parts = ChapterHeading.splitForReader(raw, "Khung trời cũ")
        assertEquals("12", parts.number)
        assertEquals("Khoảng lặng", parts.title)
        assertEquals(raw, raw.take(parts.titleStart) + parts.title)
        assertEquals(parts, ChapterHeading.splitRenderedTitle(raw, raw, "Khung trời cũ"))
        assertEquals("", ChapterHeading.splitForReader("Khung trời cũ", "Khung trời cũ").title)
        assertEquals("Khung trời cũ trở lại", ChapterHeading.splitForReader(
            "Khung trời cũ trở lại", "Khung trời cũ"
        ).title)
    }

    @Test
    fun separatesAChapterAfterTheVolumeInTheReadingMenu() {
        val raw = "彼岸篇 第1章 谶语"
        val parts = ChapterHeading.splitForMenu(raw, "书名")
        assertEquals("1", parts.number)
        assertEquals("谶语", parts.title)
        assertEquals(parts.title, raw.substring(parts.titleStart))
        assertEquals(raw, ChapterHeading.splitForReader(raw, "书名").title)

        val withBookName = "书名 — 第三卷 第22章 黎明"
        val named = ChapterHeading.splitForMenu(withBookName, "书名")
        assertEquals("22", named.number)
        assertEquals("黎明", named.title)
        assertEquals(named.title, withBookName.substring(named.titleStart))
        assertEquals(null, ChapterHeading.splitForMenu("今天读 第1章", "书名").number)
    }

    @Test
    fun removesOnlyARepeatedMatchingNumberFromTheMenuTitle() {
        val repeated = ChapterHeading.splitForMenu("Chương 12 Chương 12: Khoảng lặng", "")
        assertEquals("12", repeated.number)
        assertEquals("Khoảng lặng", repeated.title)
        val different = ChapterHeading.splitForMenu("Chương 12: Chương 13 còn xa", "")
        assertEquals("Chương 13 còn xa", different.title)
    }

    @Test
    fun normalizesOnlyGeneratedTxtTitles() {
        assertEquals("第13章", ChapterHeading.autoTxtTitle("第1章(13)", 12, noToc = true))
        assertEquals("第1章(13)", ChapterHeading.autoTxtTitle("第1章(13)", 12, noToc = false))
        assertEquals("第1章 序言(13)", ChapterHeading.autoTxtTitle("第1章 序言(13)", 12, noToc = true))
    }
}
