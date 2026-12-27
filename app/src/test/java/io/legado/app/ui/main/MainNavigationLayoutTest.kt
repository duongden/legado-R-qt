package io.legado.app.ui.main

import android.app.Application
import android.content.res.Configuration
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.graphics.drawable.StateListDrawable
import android.view.ContextThemeWrapper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat
import io.legado.app.R
import io.legado.app.constant.PreferKey
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.TopBarConfig
import io.legado.app.lib.theme.ThemeRuntimeKeys
import io.legado.app.lib.theme.ThemeStore
import io.legado.app.lib.theme.TopBarSearchStyle
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.lib.theme.view.ThemeBottomNavigationVIew
import io.legado.app.lib.theme.appearance.AppAppearance
import io.legado.app.ui.widget.MainTopBarView
import io.legado.app.utils.isGestureNavigation
import io.legado.app.utils.mainBottomBarInset
import io.legado.app.utils.mainNavigationSafeInsets
import io.legado.app.utils.putPrefString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w320dp-h600dp-mdpi", application = Application::class, manifest = Config.NONE)
class MainNavigationLayoutTest {
    @Test
    fun defaultSearchAndHeaderUseThePaletteAndRespectAnExplicitFieldColor() {
        val app = RuntimeEnvironment.getApplication()
        app.injectAsAppCtx()
        val palette = AppAppearance.palette(app)
        ThemeStore.editTheme(app)
            .primaryColor(palette.canvas)
            .accentColor(palette.accent)
            .backgroundColor(palette.canvas)
            .bottomBackground(palette.panel)
            .apply()

        assertEquals(palette.canvas, TopBarConfig.defaultConfig(app, AppConfig.isNightTheme).backgroundColor)
        assertEquals(palette.field, TopBarSearchStyle.surfaceColor(app))
        assertTrue(TopBarSearchStyle.pressedSurfaceColor(app) != palette.field)
        app.putPrefString(ThemeRuntimeKeys.activeColorKey(PreferKey.themeSearchFieldBackgroundColor), "#884477")
        assertEquals(0x884477, TopBarSearchStyle.surfaceColor(app) and 0x00ffffff)
    }

    @Test
    fun checkedTabsKeepTheirAccentOnFocusAndCustomIconsKeepTheirOwnColors() {
        val app = RuntimeEnvironment.getApplication()
        app.injectAsAppCtx()
        val context = ContextThemeWrapper(app, R.style.AppTheme_Light)
        ThemeStore.editTheme(context).transparentNavBar(true).apply()
        val bar = ThemeBottomNavigationVIew(context, Robolectric.buildAttributeSet().build())
        val enabled = android.R.attr.state_enabled
        val colors = requireNotNull(bar.itemTextColor)
        assertEquals(context.secondaryTextColor, colors.getColorForState(intArrayOf(enabled), 0))
        for (selection in listOf(android.R.attr.state_selected, android.R.attr.state_checked)) {
            for (input in listOf(android.R.attr.state_pressed, android.R.attr.state_hovered, android.R.attr.state_focused)) {
                assertEquals(context.accentColor, colors.getColorForState(intArrayOf(enabled, selection, input), 0))
            }
        }
        bar.applyTheme(hasCustomIcons = true)
        assertNull(bar.itemIconTintList)
        val feedback = requireNotNull(bar.itemBackground) as RippleDrawable
        val layers = feedback.getDrawable(0) as StateListDrawable
        feedback.state = intArrayOf(enabled, android.R.attr.state_hovered)
        val hover = layers.current as GradientDrawable
        feedback.state = intArrayOf(enabled, android.R.attr.state_focused)
        assertTrue(layers.current is GradientDrawable && layers.current !== hover)
    }

    @Test
    fun styleSwitchDropsPreviousWallpaperAndRestoresTheDefaultProfileForThatMode() {
        val app = RuntimeEnvironment.getApplication()
        app.injectAsAppCtx()
        AppConfig.isEInkMode = false
        for (night in listOf(false, true)) {
            AppConfig.themeMode = if (night) "2" else "1"
            val storedPath = java.io.File(app.filesDir, "wallpaper-$night.png").path
            app.putPrefString(if (night) PreferKey.bgImageN else PreferKey.bgImage, storedPath)
            for (style in listOf(AppAppearance.Style.EDITORIAL, AppAppearance.Style.NEUMORPHISM)) {
                app.putPrefString(PreferKey.appAppearanceStyle, style.key)
                val next = MainThemeBackgroundState.signature(app)
                assertEquals(AppAppearance.palette(style, night).canvas, next.fallbackColor)
                assertNull(next.rawPath)
                assertNull(next.resolvedPath)
            }
            app.putPrefString(PreferKey.appAppearanceStyle, AppAppearance.Style.DEFAULT.key)
            assertEquals(storedPath, MainThemeBackgroundState.signature(app).rawPath)
        }
    }

    @Test
    fun safeAreaTakesTheLargestInsetAtEachEdgeAndExcludesTheKeyboard() {
        val insets = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, 24, 0, 0))
            .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 32, 24))
            .setInsets(WindowInsetsCompat.Type.displayCutout(), Insets.of(44, 30, 0, 0))
            .setInsets(WindowInsetsCompat.Type.mandatorySystemGestures(), Insets.of(0, 0, 0, 28))
            .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, 300))
            .setVisible(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or
                    WindowInsetsCompat.Type.mandatorySystemGestures() or WindowInsetsCompat.Type.ime(),
                true
            )
            .build()

        assertEquals(Insets.of(44, 30, 32, 28), insets.mainNavigationSafeInsets)
    }

    @Test
    fun distinguishesGestureNavigationFromButtonBarsOnTheBottomOrSide() {
        assertTrue(isGestureNavigation(24, 24, 0, 0, 0))
        assertTrue(isGestureNavigation(0, 24, 0, 0, 0))
        assertFalse(isGestureNavigation(48, 12, 0, 0, 48))
        assertFalse(isGestureNavigation(0, 12, 0, 48, 0))
        assertFalse(isGestureNavigation(0, 0, 0, 0, 0))
    }

    @Test
    fun gestureDockReservesTheVisibleSystemBarAndAnyCutout() {
        assertEquals(16, mainBottomBarInset(16, 0, 48, gestureNavigation = true))
        assertEquals(32, mainBottomBarInset(16, 32, 48, gestureNavigation = true))
        assertEquals(48, mainBottomBarInset(48, 0, 12, gestureNavigation = false))
    }

    @Test
    fun longVietnameseTitleLeavesSearchAndFiltersReachableAtLargeFontScale() {
        val app = RuntimeEnvironment.getApplication()
        app.injectAsAppCtx()
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        try {
            val configuration = Configuration(app.resources.configuration).apply { fontScale = 1.8f }
            val context = ContextThemeWrapper(
                controller.get().createConfigurationContext(configuration),
                R.style.AppTheme_Light
            )
            val bar = MainTopBarView(context).apply {
                setMode(MainTopBarView.Mode.DISCOVERY)
                setTitle("Danh sách truyện mới cập nhật từ nguồn đang sử dụng")
            }
            controller.get().setContentView(bar)
            val availableWidth = 280
            bar.measure(
                View.MeasureSpec.makeMeasureSpec(availableWidth, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(640, View.MeasureSpec.AT_MOST)
            )
            bar.layout(0, 0, bar.measuredWidth, bar.measuredHeight)

            val title = boundsInBar(bar, bar.titleSelect)
            val search = boundsInBar(bar, bar.searchButton)
            val filter = boundsInBar(bar, bar.filterButton)
            val layout = boundsInBar(bar, bar.layoutButton)
            assertEquals(48, search.width())
            assertEquals(48, search.height())
            assertEquals(search.width(), filter.width())
            assertEquals(search.height(), filter.height())
            assertTrue(title.right <= search.left)
            assertEquals(48, layout.width())
            assertEquals(48, layout.height())
            assertEquals(View.VISIBLE, bar.titleSelect.visibility)
            assertEquals(View.GONE, bar.searchEntry.visibility)
            assertTrue(search.right <= filter.left && filter.right <= layout.left)
            assertTrue(layout.right <= availableWidth)
        } finally {
            controller.pause().stop().destroy()
        }
    }

    private fun boundsInBar(bar: MainTopBarView, child: View): Rect {
        return Rect(0, 0, child.width, child.height).also {
            bar.offsetDescendantRectToMyCoords(child, it)
        }
    }
}
