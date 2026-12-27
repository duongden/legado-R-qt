package io.legado.app.ui.main

import io.legado.app.ui.main.my.SettingsSearch
import io.legado.app.ui.main.my.settingsSearchText
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSearchTest {
    @Test
    fun vietnameseQueriesMatchWithOrWithoutDiacritics() {
        val text = settingsSearchText("Trang mở mặc định", "Ứng dụng và trang chủ", "defaultHomePage")

        assertTrue(SettingsSearch("mac dinh").matches(text))
        assertTrue(SettingsSearch("MẶC ĐỊNH").matches(text))
        assertTrue(SettingsSearch("trang   chu").matches(text))
        assertTrue(SettingsSearch("defaultHomePage").matches(text))
        assertFalse(SettingsSearch("mặc định EPUB").matches(text))
    }

    @Test
    fun matchingPreservesJapaneseVoicingAndOtherScripts() {
        assertFalse(SettingsSearch("は").matches(settingsSearchText("ば")))
        assertTrue(SettingsSearch("ば").matches(settingsSearchText("ば")))
        assertTrue(SettingsSearch("阅读").matches(settingsSearchText("阅读与听书")))
        assertTrue(SettingsSearch("설정").matches(settingsSearchText("일반 설정")))
    }

    @Test
    fun blankQueriesAreRecognized() {
        assertTrue(SettingsSearch(" \t ").isEmpty)
        assertFalse(SettingsSearch("epub").isEmpty)
    }
}
