package io.legado.app.help.config

import com.google.gson.JsonElement
import com.google.gson.JsonParser
import io.legado.app.utils.GSON

/** Merge known, correctly typed fields into constructor defaults before Gson sees them. */
internal object ReadStyleConfigParser {
    fun decode(json: String): ReadBookConfig.Config = decodeElement(JsonParser.parseString(json))

    fun decodeList(json: String): List<ReadBookConfig.Config> {
        val tree = JsonParser.parseString(json)
        require(tree.isJsonArray && tree.asJsonArray.size() > 0) { "Empty or invalid reading styles" }
        return tree.asJsonArray.map(::decodeElement)
    }

    private fun decodeElement(tree: JsonElement): ReadBookConfig.Config {
        require(tree.isJsonObject) { "Reading style must be an object" }
        val merged = GSON.toJsonTree(ReadBookConfig.Config()).asJsonObject
        for ((key, value) in tree.asJsonObject.entrySet()) {
            val fallback = merged.get(key) ?: continue
            if (!value.isJsonPrimitive || !fallback.isJsonPrimitive) continue
            val input = value.asJsonPrimitive
            val expected = fallback.asJsonPrimitive
            val valid = when {
                expected.isString -> input.isString
                expected.isBoolean -> input.isBoolean
                expected.isNumber && input.isNumber -> runCatching {
                    when (expected.asNumber) {
                        is Int -> input.asBigDecimal.intValueExact().let { true }
                        is Long -> input.asBigDecimal.longValueExact().let { true }
                        else -> input.asFloat.isFinite()
                    }
                }.getOrDefault(false)
                else -> false
            }
            if (valid) merged.add(key, value)
        }
        return GSON.fromJson(merged, ReadBookConfig.Config::class.java)
    }
}
