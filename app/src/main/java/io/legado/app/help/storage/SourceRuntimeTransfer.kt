package io.legado.app.help.storage

import io.legado.app.data.entities.BaseSource
import io.legado.app.data.entities.Cache
import io.legado.app.utils.GSON
import io.legado.app.utils.fromJsonObject

internal object SourceRuntimeTransfer {
    fun capture(type: String, source: BaseSource, caches: List<Cache>): SourceRuntimeBackupItem? {
        val prefix = "v_${source.getKey()}_"
        val values = caches.asSequence()
            .filter { it.key.startsWith(prefix) && (it.deadline == 0L || it.deadline > System.currentTimeMillis()) }
            .mapNotNull { cache -> cache.value?.let { cache.key.removePrefix(prefix) to it } }
            .toMap(linkedMapOf())
        val info = source.getLoginInfo()?.let {
            GSON.fromJsonObject<Map<String, String>>(it).getOrNull()
        }
        val variable = source.getVariable().takeIf { it.isNotBlank() }
        val header = source.getLoginHeader()?.takeIf { it.isNotBlank() }
        if (info == null && variable == null && values.isEmpty() && header == null) return null
        return SourceRuntimeBackupItem(type, source.getKey(), info, variable, values, header)
    }

    fun restore(source: BaseSource, item: SourceRuntimeBackupItem) {
        require(source.getKey() == item.sourceKey)
        item.loginInfo?.takeIf { it.isNotEmpty() }?.let {
            check(source.putLoginInfo(GSON.toJson(it))) { "Could not store source account" }
        }
        // Older backups can omit fields: do not clear a working session on the destination.
        item.sourceVariable?.let { source.putVariable(it) }
        item.sourceValues.forEach { (key, value) -> source.put(key, value) }
        item.loginHeader?.let { source.putLoginHeader(it) }
    }
}
