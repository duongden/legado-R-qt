package io.legado.app.help.config

import io.legado.app.utils.GSON
import org.junit.Assert.*
import org.junit.Test

class ReadStyleConfigParserTest {
    @Test fun nullsAndWrongTypesRetainConstructorDefaults() {
        val result = ReadStyleConfigParser.decode("""{"textFont":null,"bgStr":[],"name":{},"textSize":"large","paperEffect":1}""")
        val defaults = ReadBookConfig.Config()
        assertEquals(defaults.textFont, result.textFont)
        assertEquals(defaults.bgStr, result.bgStr)
        assertEquals(defaults.name, result.name)
        assertEquals(defaults.textSize, result.textSize)
        assertEquals(defaults.paperEffect, result.paperEffect)
    }
    @Test fun legacyMissingFieldsAndPrivateTemplateReferencesSurvive() {
        val result = ReadStyleConfigParser.decode("""{"name":"Old style","textSize":28,"readerTemplateId":"user.custom","letterSpacing":-0.25,"obsolete":true}""")
        assertEquals("Old style", result.name)
        assertEquals(28, result.textSize)
        assertEquals("user.custom", result.readerTemplateId)
        assertEquals(-0.25f, result.letterSpacing, 0f)
        assertEquals(12, result.lineSpacingExtra)
    }
    @Test fun fractionalOverflowAndNonFiniteNumbersCannotBecomeIntegersOrFloats() {
        val result = ReadStyleConfigParser.decode("""{"textSize":4294967316,"paddingLeft":1.5,"letterSpacing":1e100}""")
        val defaults = ReadBookConfig.Config()
        assertEquals(defaults.textSize, result.textSize)
        assertEquals(defaults.paddingLeft, result.paddingLeft)
        assertEquals(defaults.letterSpacing, result.letterSpacing, 0f)
    }
    @Test fun invalidBackupListsAreRejectedInsteadOfReplacingExistingStyles() {
        for (json in listOf("[]", "null", "{}", "[null]", "[{},false]", "not json")) {
            assertThrows(Exception::class.java) { ReadStyleConfigParser.decodeList(json) }
        }
        assertEquals(2, ReadStyleConfigParser.decodeList("[{},{}]").size)
    }
    @Test fun validStyleRoundTripsAllSerializedFields() {
        val original = ReadBookConfig.Config(textSize = 31, readerTemplateId = "custom", bgStr = "#123456")
        val json = GSON.toJson(original)
        assertEquals(GSON.toJsonTree(original), GSON.toJsonTree(ReadStyleConfigParser.decode(json)))
    }

    @Test fun legacyDefaultSpacingFollowsTheAppLanguage() {
        for (json in listOf("{}", """{"letterSpacing":0.1}""")) {
            val profile = ReadStyleConfigParser.decode(json)
            assertEquals(0f, profile.letterSpacingForLanguage("vi"), 0f)
            assertEquals(0f, profile.letterSpacingForLanguage("en"), 0f)
            assertEquals(0.1f, profile.letterSpacingForLanguage("zh"), 0f)
            assertEquals(0.1f, profile.letterSpacing, 0f)
        }
    }

    @Test fun legacySpacingDifferentFromTheDefaultIsPreserved() {
        for (value in listOf(0.0f, -0.15f, 0.24f)) {
            val profile = ReadStyleConfigParser.decode("""{"letterSpacing":$value}""")
            assertEquals(value, profile.letterSpacingForLanguage("vi"), 0f)
            assertEquals(value, profile.letterSpacingForLanguage("en"), 0f)
        }
    }

    @Test fun explicitlyCustomizedLegacyDefaultSurvivesSerialization() {
        val profile = ReadBookConfig.Config(letterSpacing = 0.1f, letterSpacingCustomized = true)
        val restored = ReadStyleConfigParser.decode(GSON.toJson(profile))
        assertTrue(restored.letterSpacingCustomized)
        assertEquals(0.1f, restored.letterSpacingForLanguage("vi"), 0f)
        assertEquals(0.1f, restored.letterSpacingForLanguage("en"), 0f)
    }
}
