package io.legado.app.ui.book.read

import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import io.legado.app.ui.book.read.epub.EpubTemplateSafeAreaPolicy
import io.legado.app.utils.usesGestureNavigation

/** Returns the part of the system safe area that still overlaps the reader viewport. */
internal fun View.readerViewportInsets(
    insets: WindowInsetsCompat? = ViewCompat.getRootWindowInsets(this),
    compactGestureBottom: Boolean = false
): EpubTemplateSafeAreaPolicy.Insets {
    if (insets == null) return EpubTemplateSafeAreaPolicy.Insets()
    val safe = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
    // Reader controls and footer text can enter the swipe area while clearing the visible gesture handle.
    val bottomArea = if (compactGestureBottom && insets.usesGestureNavigation) {
        WindowInsetsCompat.Type.navigationBars()
    } else {
        WindowInsetsCompat.Type.mandatorySystemGestures()
    }
    val bottom = maxOf(safe.bottom, insets.getInsetsIgnoringVisibility(bottomArea).bottom)
    val origin = IntArray(2)
    getLocationInWindow(origin)
    return EpubTemplateSafeAreaPolicy.resolve(
        rootView.width.coerceAtLeast(origin[0] + width),
        rootView.height.coerceAtLeast(origin[1] + height),
        origin[0], origin[1], width, height,
        EpubTemplateSafeAreaPolicy.Insets(safe.left, safe.top, safe.right, bottom)
    )
}
