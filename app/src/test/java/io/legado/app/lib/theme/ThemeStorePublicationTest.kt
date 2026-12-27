package io.legado.app.lib.theme

import android.app.Application
import android.content.SharedPreferences
import android.os.Looper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, manifest = Config.NONE)
class ThemeStorePublicationTest {
    @Test
    fun refreshSeesNewAccentAndRevisionEvenIfTheClockMovesBackwards() {
        val app = RuntimeEnvironment.getApplication().apply { injectAsAppCtx() }
        val prefs = ThemeStore.prefs(app)
        val previous = System.currentTimeMillis() + 60_000L
        prefs.edit().putLong(ThemeStorePrefKeys.VALUES_CHANGED, previous).commit()
        val accent = 0xFF16686D.toInt()
        var observed: Int? = null
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == ThemeStorePrefKeys.VALUES_CHANGED) observed = ThemeStore.accentColor
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        try {
            ThemeStore.editTheme(app).accentColor(accent).apply()
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(accent, observed)
            assertTrue(ThemeStore.valuesChanged(app) > previous)
        } finally {
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }
}
