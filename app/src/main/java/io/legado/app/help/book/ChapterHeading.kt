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
    private val syntheticTxt = Regex("""第\d+章\(\d+\)""")

    fun split(raw: String): Parts {
        val prefix = namedPrefix.find(raw) ?: wordNumberPrefix.find(raw) ?: cjkPrefix.find(raw)
        return if (prefix == null) Parts(null, raw, 0, marker.containsMatchIn(raw))
        else Parts(prefix.groupValues[1], raw.substring(prefix.range.last + 1), prefix.range.last + 1, true)
    }

    // A reconstructed paragraph can join the hidden number to a title promoted from the body.
    fun splitRenderedTitle(text: String, chapterTitle: String): Parts {
        val original = split(chapterTitle)
        if (original.titleStart > 0 && text.startsWith(chapterTitle.take(original.titleStart))) {
            return original.copy(title = text.substring(original.titleStart))
        }
        return split(text)
    }

    fun autoTxtTitle(raw: String, index: Int, noToc: Boolean): String {
        if (!noToc || index < 0 || !syntheticTxt.matches(raw)) return raw
        return "第${index.toLong() + 1}章"
    }
}
