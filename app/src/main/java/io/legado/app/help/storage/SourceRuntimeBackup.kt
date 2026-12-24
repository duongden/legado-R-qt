package io.legado.app.help.storage

import io.legado.app.data.entities.Cookie

data class SourceRuntimeBackup(
    val version: Int = 2,
    val items: List<SourceRuntimeBackupItem> = emptyList(),
    val cookies: List<Cookie> = emptyList(),
    val sessionCookies: Map<String, String> = emptyMap(),
    val webCookies: Map<String, String> = emptyMap(),
    val ruleData: Map<String, String> = emptyMap(),
    val webCookieAttributes: Map<String, List<String>> = emptyMap(),
    val webLocalStorage: Map<String, Map<String, String>> = emptyMap(),
    val webIndexedDb: Map<String, String> = emptyMap()
)

data class SourceRuntimeBackupItem(
    val sourceType: String = "",
    val sourceKey: String = "",
    val loginInfo: Map<String, String>? = null,
    val sourceVariable: String? = null,
    val sourceValues: Map<String, String> = emptyMap(),
    val loginHeader: String? = null
)
