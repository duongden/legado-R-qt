package io.legado.app.lib.theme.view

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import com.google.android.material.bottomnavigation.BottomNavigationView
import io.legado.app.databinding.ViewNavigationBadgeBinding
import io.legado.app.lib.theme.UiCorner
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.lib.theme.transparentNavBar
import io.legado.app.ui.widget.text.BadgeView
import io.legado.app.lib.theme.elevation

class ThemeBottomNavigationVIew(context: Context, attrs: AttributeSet) :
    BottomNavigationView(context, attrs) {

    init {
        setBackgroundColor(Color.TRANSPARENT)
        if (!context.transparentNavBar) elevation = context.elevation
        applyTheme(hasCustomIcons = false)
        isItemHorizontalTranslationEnabled = false
        setItemActiveIndicatorEnabled(false)
        setItemActiveIndicatorColor(ColorStateList.valueOf(Color.TRANSPARENT))
        setItemActiveIndicatorWidth(0)
        setItemActiveIndicatorHeight(0)
        setItemActiveIndicatorMarginHorizontal(0)

        ViewCompat.setOnApplyWindowInsetsListener(this, null)
    }

    fun createThemeColorStateList(): ColorStateList {
        return ColorStateList(
            arrayOf(
                intArrayOf(-android.R.attr.state_enabled),
                intArrayOf(android.R.attr.state_checked),
                intArrayOf(android.R.attr.state_selected),
                intArrayOf()
            ),
            intArrayOf(
                ColorUtils.setAlphaComponent(context.secondaryTextColor, 110),
                context.accentColor,
                context.accentColor,
                context.secondaryTextColor
            )
        )
    }

    fun applyTheme(hasCustomIcons: Boolean) {
        val colors = createThemeColorStateList()
        itemIconTintList = if (hasCustomIcons) null else colors
        itemTextColor = colors
        itemBackground = UiCorner.actionRipple(context)
    }

    fun addBadgeView(index: Int): BadgeView {
        //获取底部菜单view
        val menuView = getChildAt(0) as ViewGroup
        //获取第index个itemView
        val itemView = menuView.getChildAt(index) as ViewGroup
        if (itemView.layoutParams is FrameLayout.LayoutParams) {
            (itemView.layoutParams as FrameLayout.LayoutParams).apply {
                marginStart = 2
                marginEnd = 2
            }
        }
        val badgeBinding = ViewNavigationBadgeBinding.inflate(LayoutInflater.from(context))
        itemView.addView(badgeBinding.root)
        return badgeBinding.viewBadge
    }

}
