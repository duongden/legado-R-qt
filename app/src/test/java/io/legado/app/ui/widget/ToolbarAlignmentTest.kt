package io.legado.app.ui.widget

import android.app.Application
import android.content.res.Configuration
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.MenuItem
import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import androidx.appcompat.widget.ActionMenuView
import androidx.appcompat.widget.Toolbar
import androidx.core.view.children
import io.legado.app.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h640dp-mdpi", application = Application::class, manifest = Config.NONE)
class ToolbarAlignmentTest {

    @Test
    fun titleAndActionsShareTheVerticalCenterInBothThemes() {
        val app = RuntimeEnvironment.getApplication()
        for ((theme, layout) in listOf(
            R.style.AppTheme_Light to R.layout.view_title_bar,
            R.style.AppTheme_Dark to R.layout.view_title_bar_dark,
        )) {
            for (scale in listOf(1f, 1.8f)) {
                val configuration = Configuration(app.resources.configuration).apply {
                    fontScale = scale
                }
                val context = ContextThemeWrapper(app.createConfigurationContext(configuration), theme)
                val toolbar = LayoutInflater.from(context).inflate(layout, null) as Toolbar
                toolbar.title = "Ngôn tình hiện đại"
                toolbar.setNavigationIcon(R.drawable.ic_arrow_back)
                toolbar.menu.add("Trang 1").setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)
                toolbar.measure(
                    View.MeasureSpec.makeMeasureSpec(360, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
                )
                toolbar.layout(0, 0, toolbar.measuredWidth, toolbar.measuredHeight)

                val navigation = toolbar.children.filterIsInstance<ImageButton>().single()
                val title = toolbar.children.filterIsInstance<TextView>().single()
                val menu = toolbar.children.filterIsInstance<ActionMenuView>().single()
                assertTrue(navigation.width >= 48)
                assertTrue(navigation.height >= 48)
                for (item in listOf(navigation, title, menu)) {
                    assertEquals(toolbar.height / 2f, (item.top + item.bottom) / 2f, 1f)
                }
            }
        }
    }
}
