package io.legado.app.help.storage

import com.google.gson.JsonParser
import io.legado.app.utils.GSON

/** Uses the existing backup password, rather than the sending device's Android ID. */
internal object SourceRuntimeCodec {
    fun encode(backup: SourceRuntimeBackup, aes: BackupAES): String =
        aes.encryptBase64(GSON.toJson(backup))

    fun decode(text: String, aes: BackupAES): SourceRuntimeBackup {
        // v1 backups were plain JSON. Keep them readable without rewriting the archive.
        val json = if (text.trimStart().startsWith("{")) text else aes.decryptStr(text)
        val root = JsonParser.parseString(json)
        require(root.isJsonObject) { "Invalid source runtime backup" }
        val value = root.asJsonObject
        val version = value.get("version")?.let {
            require(it.isJsonPrimitive && it.asJsonPrimitive.isNumber)
            it.asBigDecimal.intValueExact()
        } ?: 1
        require(version in 1..2) { "Unsupported source runtime backup version" }
        // Gson otherwise assigns explicit null to Kotlin non-null fields. Validate before applying anything.
        listOf("items", "cookies").forEach { key ->
            value.get(key)?.let { array ->
                require(array.isJsonArray && array.asJsonArray.all { it.isJsonObject })
            }
        }
        fun stringMap(element: com.google.gson.JsonElement) {
            require(element.isJsonObject && element.asJsonObject.entrySet().all {
                it.value.isJsonPrimitive && it.value.asJsonPrimitive.isString
            })
        }
        listOf("sessionCookies", "webCookies").forEach { key -> value.get(key)?.let(::stringMap) }
        value.getAsJsonArray("items")?.forEach { element ->
            val item = element.asJsonObject
            listOf("sourceType", "sourceKey").forEach { key ->
                val field = item.get(key)
                require(field != null && field.isJsonPrimitive && field.asJsonPrimitive.isString)
            }
            item.get("sourceValues")?.let(::stringMap)
            item.get("loginInfo")?.takeUnless { it.isJsonNull }?.let(::stringMap)
            listOf("loginHeader", "sourceVariable").forEach { key ->
                item.get(key)?.takeUnless { it.isJsonNull }?.let {
                    require(it.isJsonPrimitive && it.asJsonPrimitive.isString)
                }
            }
        }
        value.getAsJsonArray("cookies")?.forEach { element ->
            listOf("url", "cookie").forEach { key ->
                val field = element.asJsonObject.get(key)
                require(field != null && field.isJsonPrimitive && field.asJsonPrimitive.isString)
            }
        }
        return GSON.fromJson(value, SourceRuntimeBackup::class.java)
    }
}
