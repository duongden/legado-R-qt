package io.legado.app.model.localBook.epubcore.facade

import org.jsoup.Jsoup

internal object EpubDirectSearchText {
    private val whitespace = Regex("[\\s\\p{Z}]+")
    private val zeroWidth = Regex("[\\u200b\\ufeff]")

    fun extract(html: String): String {
        val body = Jsoup.parse(html).body()
        body.select("script, style, noscript, template, [hidden], [aria-hidden=true], rp")
            .remove()
        return body.text().replace(zeroWidth, "").replace(whitespace, " ").trim()
    }
}
