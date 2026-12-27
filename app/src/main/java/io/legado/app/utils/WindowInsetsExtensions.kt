package io.legado.app.utils

import android.os.Build
import androidx.core.view.WindowInsetsCompat
import io.legado.app.R

val WindowInsetsCompat.navigationBarHeight
    get() = (getInsets(WindowInsetsCompat.Type.systemBars()).bottom - imeHeight).coerceAtLeast(0)

val WindowInsetsCompat.imeHeight
    get() = getInsets(WindowInsetsCompat.Type.ime()).bottom

internal val WindowInsetsCompat.mainNavigationSafeInsets
    get() = getInsets(
        WindowInsetsCompat.Type.systemBars() or
            WindowInsetsCompat.Type.displayCutout() or
            WindowInsetsCompat.Type.mandatorySystemGestures()
    )

internal val WindowInsetsCompat.mainBottomBarInset: Int
    get() = mainBottomBarInset(
        systemBottom = getInsets(WindowInsetsCompat.Type.systemBars()).bottom,
        cutoutBottom = getInsets(WindowInsetsCompat.Type.displayCutout()).bottom,
        mandatoryBottom = getInsets(WindowInsetsCompat.Type.mandatorySystemGestures()).bottom,
        gestureNavigation = usesGestureNavigation
    )

internal fun mainBottomBarInset(
    systemBottom: Int,
    cutoutBottom: Int,
    mandatoryBottom: Int,
    gestureNavigation: Boolean
): Int {
    // The mandatory swipe area also accepts taps above the system navigation bar.
    val tapSafeBottom = maxOf(systemBottom, cutoutBottom)
    return if (gestureNavigation) tapSafeBottom else maxOf(tapSafeBottom, mandatoryBottom)
}

internal val WindowInsetsCompat.usesGestureNavigation: Boolean
    get() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val navigation = getInsetsIgnoringVisibility(WindowInsetsCompat.Type.navigationBars())
        val tappable = getInsetsIgnoringVisibility(WindowInsetsCompat.Type.tappableElement())
        val mandatory = getInsets(WindowInsetsCompat.Type.mandatorySystemGestures())
        return isGestureNavigation(navigation.bottom, mandatory.bottom, tappable.left, tappable.right, tappable.bottom)
    }

internal fun isGestureNavigation(
    navigationBottom: Int,
    mandatoryBottom: Int,
    tappableLeft: Int,
    tappableRight: Int,
    tappableBottom: Int
): Boolean = (navigationBottom > 0 || mandatoryBottom > 0) &&
    tappableLeft == 0 && tappableRight == 0 && tappableBottom == 0

internal fun mainBottomBarContentPaddingRes(gestureNavigation: Boolean): Int =
    if (gestureNavigation) R.dimen.main_content_gesture_bar_padding else R.dimen.main_content_bottom_bar_padding
