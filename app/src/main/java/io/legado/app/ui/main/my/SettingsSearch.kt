package io.legado.app.ui.main.my

import java.text.Normalizer

private val latinCombiningMarks = Regex("[\\u0300-\\u036f]")
private val searchWhitespace = Regex("\\s+")

internal fun settingsSearchText(vararg terms: String): String =
    Normalizer.normalize(terms.joinToString(" ").lowercase(), Normalizer.Form.NFKD)
        .replace(latinCombiningMarks, "")
        .replace('đ', 'd')
        .let { Normalizer.normalize(it, Normalizer.Form.NFC) }

internal class SettingsSearch(query: String) {
    private val words = settingsSearchText(query).trim().split(searchWhitespace).filter(String::isNotEmpty)

    val isEmpty: Boolean get() = words.isEmpty()

    fun matches(text: String): Boolean = words.all { it in text }
}
