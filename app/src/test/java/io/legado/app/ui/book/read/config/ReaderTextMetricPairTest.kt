package io.legado.app.ui.book.read.config

import android.app.Application
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ComposeView
import io.legado.app.R
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w390dp-h800dp-mdpi", application = Application::class, manifest = Config.NONE)
class ReaderTextMetricPairTest {

    @Test
    fun pairedSteppersShareTheAvailableWidth() {
        assertStepperWidths(stacked = false, width = 390, expected = 189)
    }

    @Test
    fun stackedSteppersUseTheFullWidth() {
        assertStepperWidths(stacked = true, width = 300, expected = 300)
    }

    private fun assertStepperWidths(stacked: Boolean, width: Int, expected: Int) {
        RuntimeEnvironment.getApplication().injectAsAppCtx()
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).create()
        val activity = controller.get()
        activity.setTheme(R.style.AppTheme_Light)
        controller.start().resume().visible()
        try {
            var firstWidth = 0
            var secondWidth = 0
            val view = ComposeView(activity).apply {
                setContent {
                    val style = rememberAppDialogStyle()
                    ReaderTextMetricPair(
                        stacked = stacked,
                        first = { modifier ->
                            ReaderDisplayStepper(
                                label = "Cỡ chữ",
                                value = 20,
                                valueText = "25",
                                range = 0..45,
                                style = style,
                                modifier = modifier.onSizeChanged { firstWidth = it.width },
                                onValueChange = {},
                            )
                        },
                        second = { modifier ->
                            ReaderDisplayStepper(
                                label = "Khoảng cách chữ",
                                value = 50,
                                valueText = "0",
                                range = 0..100,
                                style = style,
                                modifier = modifier.onSizeChanged { secondWidth = it.width },
                                onValueChange = {},
                            )
                        },
                    )
                }
            }
            activity.setContentView(view)
            view.measure(
                View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(640, View.MeasureSpec.AT_MOST),
            )
            view.layout(0, 0, width, view.measuredHeight)

            assertEquals(expected, firstWidth)
            assertEquals(expected, secondWidth)
            assertTrue(view.measuredHeight >= if (stacked) 96 else 48)
        } finally {
            controller.pause().stop().destroy()
        }
    }
}
