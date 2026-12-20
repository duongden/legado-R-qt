package io.legado.app.help.storage

import io.legado.app.data.entities.BaseSource
import io.legado.app.data.entities.Cache
import io.legado.app.utils.GSON
import org.junit.Assert.*
import org.junit.Test

class SourceRuntimeTransferTest {
    private class Source(private val key: String = "https://source.invalid") : BaseSource {
        override var concurrentRate: String? = null
        override var loginUrl: String? = null
        override var loginUi: String? = null
        override var header: String? = null
        override var enabledCookieJar: Boolean? = null
        override var jsLib: String? = null
        override fun getTag() = "fixture"
        override fun getKey() = key
        var info: String? = null
        var storedVariable = ""
        var savedHeader: String? = null
        val values = mutableMapOf<String, String>()
        override fun getLoginInfo() = info
        override fun putLoginInfo(info: String): Boolean { this.info = info; return true }
        override fun getVariable() = storedVariable
        override fun putVariable(variable: String?) { this.storedVariable = variable.orEmpty() }
        override fun getLoginHeader() = savedHeader
        override fun putLoginHeader(header: String) { savedHeader = header }
        override fun put(key: String, value: String): String { values[key] = value; return value }
    }

    @Test fun capturesAndRestoresHeadersAccountVariablesAndUnexpiredSourceValues() {
        val source = Source().apply {
            info = "{\"account\":\"fixture-account\"}"
            storedVariable = "fixture-variable"
            savedHeader = "{\"Authorization\":\"fixture-token\"}"
        }
        val item = SourceRuntimeTransfer.capture("bookSource", source, listOf(
            Cache("v_${source.getKey()}_token", "fixture-value"),
            Cache("v_${source.getKey()}_expired", "old", 1),
            Cache("v_https://other.invalid_token", "unrelated")
        ))!!
        val destination = Source()
        SourceRuntimeTransfer.restore(destination, item)
        assertEquals(com.google.gson.JsonParser.parseString(source.info), com.google.gson.JsonParser.parseString(destination.info))
        assertEquals(source.storedVariable, destination.storedVariable)
        assertEquals(source.savedHeader, destination.savedHeader)
        assertEquals(mapOf("token" to "fixture-value"), destination.values)
    }

    @Test fun legacyBackupDoesNotClearNewerDestinationFields() {
        val source = Source().apply { storedVariable = "keep"; savedHeader = "keep-header" }
        val legacy = GSON.fromJson("""{"sourceType":"bookSource","sourceKey":"${source.getKey()}","sourceValues":{"saved":"old"}}""", SourceRuntimeBackupItem::class.java)
        SourceRuntimeTransfer.restore(source, legacy)
        assertEquals("keep", source.storedVariable)
        assertEquals("keep-header", source.savedHeader)
        assertEquals("old", source.values["saved"])
    }

    @Test fun headerOnlySourcesAreIncludedAndEmptySourcesAreSkipped() {
        assertNull(SourceRuntimeTransfer.capture("bookSource", Source(), emptyList()))
        val source = Source().apply { savedHeader = "{}" }
        assertNotNull(SourceRuntimeTransfer.capture("bookSource", source, emptyList()))
    }

    @Test fun refusesApplyingAnItemToADifferentSource() {
        val source = Source("https://other.invalid")
        assertThrows(IllegalArgumentException::class.java) {
            SourceRuntimeTransfer.restore(source, SourceRuntimeBackupItem(sourceKey = "https://source.invalid"))
        }
        assertTrue(source.values.isEmpty())
    }
}
