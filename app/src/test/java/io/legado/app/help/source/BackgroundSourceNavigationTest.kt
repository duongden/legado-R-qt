package io.legado.app.help.source

import android.app.Application
import com.script.rhino.runScriptWithContext
import io.legado.app.R
import io.legado.app.constant.PreferKey
import io.legado.app.data.entities.BaseSource
import io.legado.app.exception.NoStackTraceException
import io.legado.app.help.JsExtensions
import io.legado.app.utils.putPrefBoolean
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx
import kotlin.coroutines.EmptyCoroutineContext

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [28])
class BackgroundSourceNavigationTest {
    private val app = RuntimeEnvironment.getApplication()
    private val api = object : JsExtensions {
        override fun getSource(): BaseSource? = null
        override fun getTag(): String? = null
    }
    private val url = "https://fixture.invalid/"

    @Test fun markedRulesSkipPopupsAndFailInteractiveCallsWithoutWaiting() {
        app.injectAsAppCtx()
        app.putPrefBoolean(PreferKey.blockBackgroundSourceNavigation, true)
        runScriptWithContext(BackgroundSourceNavigation) {
            // Without the guard these calls would reject the missing source.
            api.startBrowser(url, "Fixture")
            api.openUrl(url)
            val error = assertThrows(NoStackTraceException::class.java) {
                api.startBrowserAwait(url, "Fixture")
            }
            assertEquals(app.getString(R.string.background_source_navigation_blocked), error.message)
            val verificationError = assertThrows(NoStackTraceException::class.java) {
                api.getVerificationCode(url)
            }
            assertEquals(error.message, verificationError.message)
        }
    }

    @Test fun unmarkedRulesAndOptedOutRulesContinueToTheirOriginalBrowserPath() {
        app.injectAsAppCtx()
        app.putPrefBoolean(PreferKey.blockBackgroundSourceNavigation, true)
        runScriptWithContext(EmptyCoroutineContext) {
            val error = assertThrows(NoStackTraceException::class.java) { api.startBrowser(url, "Fixture") }
            assertEquals("startBrowser parameter source cannot be null", error.message)
        }
        app.putPrefBoolean(PreferKey.blockBackgroundSourceNavigation, false)
        runScriptWithContext(BackgroundSourceNavigation) {
            val error = assertThrows(NoStackTraceException::class.java) { api.startBrowser(url, "Fixture") }
            assertEquals("startBrowser parameter source cannot be null", error.message)
        }
    }
}
