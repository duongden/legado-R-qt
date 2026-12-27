package io.legado.app.help.book

/** Parses a leading chapter marker for presentation. The original text and source IDs stay intact. */
internal object ChapterHeading {
    data class Parts(val number: String?, val title: String, val titleStart: Int, val startsWithMarker: Boolean)

    private val namedPrefix = Regex(
        """^\s*(?:chương|chapter|chap\.?|capítulo)\s+(\p{Nd}+(?:[.．]\p{Nd}+)?|[IVXLCDM]+)(?=\s|[:：.\-–—]|$)[\s:：.\-–—]*""",
        RegexOption.IGNORE_CASE
    )
    private val wordNumberPrefix = Regex(
        """^\s*(?:chương|chapter)\s+(một|hai|ba|bốn|năm|sáu|bảy|tám|chín|mười(?:\s+(?:một|hai|ba|bốn|lăm|sáu|bảy|tám|chín))?|one|two|three|four|five|six|seven|eight|nine|ten)(?=\s*(?:[:：.\-–—]|$))[\s:：.\-–—]*""",
        RegexOption.IGNORE_CASE
    )
    private val marker = Regex("""^\s*(?:chương|chapter|chap\.?|capítulo)(?:\s|$)""", RegexOption.IGNORE_CASE)
    private val cjkPrefix = Regex("""^\s*第\s*([\p{Nd}一二三四五六七八九十百千零〇两兩]+)\s*[章节節回話话][\s:：.\-–—]*""")
    private val cjkVolumePrefix = Regex("""^\s*[\p{sc=Han}\p{Nd}]{1,24}[卷篇部册冊][\s:：·•.\-–—]+""")
    private val syntheticTxt = Regex("""第\d+章\(\d+\)""")

    fun split(raw: String): Parts {
        val prefix = namedPrefix.find(raw) ?: wordNumberPrefix.find(raw) ?: cjkPrefix.find(raw)
        return if (prefix == null) Parts(null, raw, 0, marker.containsMatchIn(raw))
        else Parts(prefix.groupValues[1], raw.substring(prefix.range.last + 1), prefix.range.last + 1, true)
    }

    fun splitForReader(raw: String, bookName: String): Parts =
        splitWithBookName(raw, bookName, ::split)

    fun splitForMenu(raw: String, bookName: String): Parts {
        val parts = splitWithBookName(raw, bookName, ::splitAfterVolume)
        if (parts.number == null) return parts
        val repeated = split(parts.title)
        return if (repeated.number.equals(parts.number, ignoreCase = true)) {
            parts.copy(title = repeated.title, titleStart = parts.titleStart + repeated.titleStart)
        } else parts
    }

    private fun splitAfterVolume(raw: String): Parts {
        val volume = cjkVolumePrefix.find(raw) ?: return split(raw)
        val offset = volume.range.last + 1
        val parts = split(raw.substring(offset))
        return if (parts.number != null) parts.copy(titleStart = offset + parts.titleStart)
        else split(raw)
    }

    private fun splitWithBookName(
        raw: String,
        bookName: String,
        splitChapter: (String) -> Parts
    ): Parts {
        val name = bookName.trim()
        if (name.isEmpty()) return splitChapter(raw)
        val leadingSpace = raw.length - raw.trimStart().length
        val text = raw.substring(leadingSpace)
        if (!text.startsWith(name, ignoreCase = true)) return splitChapter(raw)
        val afterName = text.drop(name.length)
        val chapter = afterName.trimStart { it.isWhitespace() || it in ":：-–—|｜" }
        val offset = raw.length - chapter.length
        if (chapter.isEmpty()) return Parts(null, "", raw.length, false)
        if (afterName == chapter && !chapter.startsWith('第')) return splitChapter(raw)
        val parts = splitChapter(chapter)
        return if (parts.number != null) parts.copy(titleStart = offset + parts.titleStart) else splitChapter(raw)
    }

    // A reconstructed paragraph can join the hidden number to a title promoted from the body.
    fun splitRenderedTitle(text: String, chapterTitle: String, bookName: String = ""): Parts {
        val original = splitForReader(chapterTitle, bookName)
        if (original.titleStart > 0 && text.startsWith(chapterTitle.take(original.titleStart))) {
            return original.copy(title = text.substring(original.titleStart))
        }
        return splitForReader(text, bookName)
    }

    fun autoTxtTitle(raw: String, index: Int, noToc: Boolean): String {
        if (!noToc || index < 0 || !syntheticTxt.matches(raw)) return raw
        return "第${index.toLong() + 1}章"
    }
}
