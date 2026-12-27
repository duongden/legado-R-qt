package io.legado.app.ui.main

import android.os.Build
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.tappableElementIgnoringVisibility
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.unit.Dp
import io.legado.app.utils.isGestureNavigation
import io.legado.app.utils.mainBottomBarContentPaddingRes
import io.legado.app.utils.mainBottomBarInset

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun mainBottomBarContentPadding(): Dp {
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val tappable = WindowInsets.tappableElementIgnoringVisibility
    val gestures = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && isGestureNavigation(
        WindowInsets.navigationBarsIgnoringVisibility.getBottom(density),
        WindowInsets.mandatorySystemGestures.getBottom(density),
        tappable.getLeft(density, direction),
        tappable.getRight(density, direction),
        tappable.getBottom(density)
    )
    val safeBottom = mainBottomBarInset(
        systemBottom = WindowInsets.systemBars.getBottom(density),
        cutoutBottom = WindowInsets.displayCutout.getBottom(density),
        mandatoryBottom = WindowInsets.mandatorySystemGestures.getBottom(density),
        gestureNavigation = gestures
    )
    return dimensionResource(mainBottomBarContentPaddingRes(gestures)) + with(density) { safeBottom.toDp() }
}
