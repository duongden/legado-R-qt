package io.legado.app.model

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.text.Normalizer

/** Book names are literal pairs, not regexes and not global dictionary entries. */
internal object BookNamesImport {
    const val MAX_BYTES = 1024 * 1024
    const val MAX_ENTRIES = 10_000

    enum class Action { KEEP_EXISTING, UPDATE, REPLACE }
    data class Parsed(val entries: Map<String, String>, val invalid: Int, val repeated: Int)
    data class Preview(val added: Int, val existing: Int, val invalid: Int, val repeated: Int)

    fun read(input: InputStream): Parsed {
        val bytes = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            require(bytes.size() + count <= MAX_BYTES)
            bytes.write(buffer, 0, count)
        }
        return parse(Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes.toByteArray())).toString())
    }

    fun parse(text: String): Parsed {
        val entries = linkedMapOf<String, String>()
        var invalid = 0
        var repeated = 0
        text.removePrefix("\uFEFF").lineSequence().forEach { raw ->
            val line = raw.trim()
            if (line.isBlank() || line.startsWith('#')) return@forEach
            val i = line.indexOf('=')
            val key = if (i > 0) Normalizer.normalize(line.substring(0, i).trim(), Normalizer.Form.NFC) else ""
            val value = if (i > 0) line.substring(i + 1).trim() else ""
            if (key.isEmpty() || value.isEmpty() || key.length > 128 || value.length > 512 ||
                line.any { it.isISOControl() && it != '\t' }) {
                invalid++
                return@forEach
            }
            if (entries.put(key, value) != null) repeated++
            require(entries.size <= MAX_ENTRIES)
        }
        return Parsed(entries, invalid, repeated)
    }

    fun preview(saved: Map<String, String>, imported: Parsed): Preview {
        val duplicates = imported.entries.keys.count { it in saved }
        return Preview(imported.entries.size - duplicates, duplicates, imported.invalid, imported.repeated)
    }

    fun apply(saved: Map<String, String>, imported: Parsed, action: Action): Map<String, String> {
        require(imported.entries.isNotEmpty())
        return when (action) {
            Action.KEEP_EXISTING -> imported.entries + saved
            Action.UPDATE -> saved + imported.entries
            Action.REPLACE -> imported.entries
        }.also { require(it.size <= MAX_ENTRIES) }
    }

    fun asText(names: Map<String, String>): String =
        names.entries.joinToString("\n") { (name, meaning) -> "$name=$meaning" }
}

/** A small in-memory trie for dictionaries that only belong to one book. */
internal class BookNamesDictionary(entries: Map<String, String>) :
    io.legado.app.model.dictionary.ITrieDictionary {
    private class Node {
        val children = hashMapOf<Char, Node>()
        var meaning: String? = null
    }
    private val root = Node()
    init {
        entries.forEach { (name, meaning) ->
            var node = root
            name.forEach { char -> node = node.children.getOrPut(char) { Node() } }
            node.meaning = meaning
        }
    }

    override fun findLongestMatch(text: String, startIndex: Int): Pair<Int, String>? {
        if (startIndex !in text.indices) return null
        var node = root
        var found: Pair<Int, String>? = null
        for (i in startIndex until text.length) {
            node = node.children[text[i]] ?: break
            node.meaning?.let { found = i - startIndex + 1 to it }
        }
        return found
    }

    override fun get(key: String): String? =
        findLongestMatch(key, 0)?.takeIf { it.first == key.length }?.second
}
