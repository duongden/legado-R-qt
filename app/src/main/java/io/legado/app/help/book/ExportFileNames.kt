package io.legado.app.help.book

import java.security.MessageDigest

internal object ExportFileNames {
    private val invalidCharacters = Regex("""[\\/:*?"<>|\p{Cc}]""")
    private val extensionPattern = Regex("[A-Za-z0-9]{1,16}(\\.[A-Za-z0-9]{1,16}){0,2}")
    private val reservedNames = Regex("(?i)(CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9])")
    private const val MAX_COMPONENT_BYTES = 240

    fun fileName(stem: String, suffix: String): String {
        val extension = suffix.takeIf(extensionPattern::matches)?.let { ".$it" }.orEmpty()
        return component(stem, extension)
    }

    fun directoryName(name: String): String = component(name, "")

    private fun component(original: String, extension: String): String {
        val cleaned = original.replace(invalidCharacters, "_").trim().trim('.').trim()
            .ifEmpty { "export" }
        val name = if (reservedNames.matches(cleaned.substringBefore('.'))) "_$cleaned" else cleaned
        val budget = MAX_COMPONENT_BYTES - extension.length
        if (name == original && name.toByteArray().size <= budget) return name + extension
        val identifier = MessageDigest.getInstance("SHA-256").digest(original.toByteArray())
            .take(6).joinToString("") { "%02x".format(it.toInt() and 0xff) }
        val marker = "-$identifier"
        var end = 0
        var bytes = 0
        while (end < name.length) {
            val size = Character.charCount(name.codePointAt(end))
            val encodedSize = name.substring(end, end + size).toByteArray().size
            if (bytes + encodedSize > budget - marker.length) break
            bytes += encodedSize
            end += size
        }
        return name.substring(0, end).trimEnd(' ', '.') + marker + extension
    }
}
