package io.legado.app.ui.widget

import io.legado.app.ui.widget.compose.translatedUiText

import android.content.Context
import android.view.KeyEvent
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.PopupMenu
import androidx.activity.OnBackPressedCallback
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.annotation.MenuRes
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect as ComposeRect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.help.config.AppConfig
import io.legado.app.ui.widget.compose.AppControlDefaults
import io.legado.app.ui.widget.compose.AppFloatingSurface
import io.legado.app.ui.widget.compose.LegadoMiuixChoiceRow
import io.legado.app.ui.widget.compose.installViewTreeOwnersFrom
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.activity
import io.legado.app.utils.dpToPx
import kotlin.math.roundToInt

object ModernActionPopup {

    private const val MIN_WIDTH_DP = 124
    private const val MAX_WIDTH_DP = 288

    data class Action(
        val title: String,
        val description: String? = null,
        val iconName: String? = null,
        val checked: Boolean = false,
        val enabled: Boolean = true,
        val persistent: Boolean = false,  // true = 点击不关闭弹窗，就地更新状态
        val invoke: () -> Unit
    )

    class Handle internal constructor(
        private val visibleState: MutableState<Boolean>,
        private val overlay: ComposeView,
        private val host: ViewGroup,
        private val previousFocus: View?,
        private val backCallback: OnBackPressedCallback?,
        private val anchor: View,
        private val anchorDetachListener: View.OnAttachStateChangeListener,
        private val hostDetachListener: View.OnAttachStateChangeListener
    ) {
        private var dismissed = false
        val isShowing: Boolean
            get() = !dismissed && overlay.parent != null

        fun dismiss() {
            if (dismissed) return
            dismissed = true
            visibleState.value = false
            backCallback?.remove()
            if (overlay.hasFocus()) previousFocus?.requestFocus()
            anchor.removeOnAttachStateChangeListener(anchorDetachListener)
            host.removeOnAttachStateChangeListener(hostDetachListener)
            val delay = if (AppConfig.isEInkMode) 0L else 170L
            overlay.postDelayed({
                if (overlay.parent === host) {
                    host.removeView(overlay)
                }
            }, delay)
        }
    }

    private data class AnchorSnapshot(
        val anchor: IntRect,
        val safeBounds: IntRect,
        val anchorGap: Int,
        val maxHeightPx: Int,
        val fallbackWidthPx: Int,
        val fallbackHeightPx: Int
    )

    fun show(
        anchor: View,
        actions: List<Action>,
        previousPopup: Handle? = null,
        maxHeightRatio: Float = 0.62f,
        bottomGapDp: Int = 8
    ): Handle? {
        if (actions.isEmpty()) return previousPopup
        val host = anchor.rootView as? ViewGroup
            ?: anchor.activity?.window?.decorView as? ViewGroup
            ?: return previousPopup
        val snapshot = calculateAnchorSnapshot(anchor, host, actions, maxHeightRatio, bottomGapDp)
        previousPopup?.dismiss()
        val visibleState = mutableStateOf(false)
        val previousFocus = host.findFocus()
        var handle: Handle? = null
        val overlay = ComposeView(host.context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            installViewTreeOwnersFrom(anchor, host.context)
            isolateRetainedValues()
            isFocusable = true
            isFocusableInTouchMode = true
            setOnKeyListener { _, keyCode, event ->
                if ((keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_ESCAPE) &&
                    event.action == KeyEvent.ACTION_UP
                ) {
                    handle?.dismiss()
                    true
                } else {
                    false
                }
            }
        }
        val anchorDetachListener = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = Unit
            override fun onViewDetachedFromWindow(v: View) {
                handle?.dismiss()
            }
        }
        val hostDetachListener = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = Unit
            override fun onViewDetachedFromWindow(v: View) {
                handle?.dismiss()
            }
        }
        anchor.addOnAttachStateChangeListener(anchorDetachListener)
        host.addOnAttachStateChangeListener(hostDetachListener)
        val backCallback = anchor.activity?.let { activity ->
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    handle?.dismiss()
                }
            }.also { activity.onBackPressedDispatcher.addCallback(it) }
        }
        handle = Handle(
            visibleState = visibleState,
            overlay = overlay,
            host = host,
            previousFocus = previousFocus,
            backCallback = backCallback,
            anchor = anchor,
            anchorDetachListener = anchorDetachListener,
            hostDetachListener = hostDetachListener
        )
        overlay.setContent {
            ModernActionPopupOverlay(
                snapshot = snapshot,
                actions = actions,
                visible = visibleState.value,
                onDismiss = handle::dismiss
            )
        }
        host.addView(
            overlay,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        overlay.requestFocus()
        overlay.post {
            visibleState.value = true
        }
        return handle
    }

    fun showFromMenu(
        anchor: View,
        @MenuRes menuRes: Int,
        previousPopup: Handle? = null,
        maxHeightRatio: Float = 0.62f,
        bottomGapDp: Int = 8,
        prepare: (Menu.() -> Unit)? = null,
        onClick: (MenuItem) -> Boolean
    ): Handle? {
        val popupMenu = PopupMenu(anchor.context, anchor)
        popupMenu.inflate(menuRes)
        prepare?.invoke(popupMenu.menu)
        val actions = mutableListOf<Action>()
        for (index in 0 until popupMenu.menu.size()) {
            val item = popupMenu.menu.getItem(index)
            if (item.isVisible) {
                actions.add(
                    Action(
                        title = item.title.toString(),
                        checked = item.isChecked,
                        enabled = item.isEnabled
                    ) {
                        onClick(item)
                    }
                )
            }
        }
        return show(anchor, actions, previousPopup, maxHeightRatio, bottomGapDp)
    }

    /**
     * 多态重载：通过 Compose 坐标显示弹出菜单，不需要 View 锚点
     * @param context 上下文
     * @param anchorLeft 锚点左边界（相对于 host 的像素坐标）
     * @param anchorTop 锚点上边界
     * @param anchorRight 锚点右边界
     * @param anchorBottom 锚点下边界
     * @param actions 菜单项列表
     */
    fun show(
        context: Context,
        anchorLeft: Int,
        anchorTop: Int,
        anchorRight: Int,
        anchorBottom: Int,
        actions: List<Action>,
        previousPopup: Handle? = null,
        maxHeightRatio: Float = 0.62f,
        bottomGapDp: Int = 8
    ): Handle? {
        if (actions.isEmpty()) return previousPopup
        val host = (context as? android.app.Activity)
            ?.window?.decorView as? ViewGroup
            ?: return previousPopup
        val snapshot = calculateAnchorSnapshotFromCoords(
            anchorLeft, anchorTop, anchorRight, anchorBottom,
            host, actions, maxHeightRatio, bottomGapDp
        )
        previousPopup?.dismiss()
        val visibleState = mutableStateOf(false)
        val previousFocus = host.findFocus()
        var handle: Handle? = null
        val overlay = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            installViewTreeOwnersFrom(host, context)
            isolateRetainedValues()
            isFocusable = true
            isFocusableInTouchMode = true
            setOnKeyListener { _, keyCode, event ->
                if ((keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_ESCAPE) &&
                    event.action == KeyEvent.ACTION_UP
                ) {
                    handle?.dismiss()
                    true
                } else {
                    false
                }
            }
        }
        val hostDetachListener = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = Unit
            override fun onViewDetachedFromWindow(v: View) {
                handle?.dismiss()
            }
        }
        host.addOnAttachStateChangeListener(hostDetachListener)
        val backCallback = (context as? androidx.activity.ComponentActivity)?.let { activity ->
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    handle?.dismiss()
                }
            }.also { activity.onBackPressedDispatcher.addCallback(it) }
        }
        // 创建一个不可见的锚点 View 用于生命周期管理
        val dummyAnchor = View(context)
        handle = Handle(
            visibleState = visibleState,
            overlay = overlay,
            host = host,
            previousFocus = previousFocus,
            backCallback = backCallback,
            anchor = dummyAnchor,
            anchorDetachListener = object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) = Unit
                override fun onViewDetachedFromWindow(v: View) = Unit
            },
            hostDetachListener = hostDetachListener
        )
        overlay.setContent {
            ModernActionPopupOverlay(
                snapshot = snapshot,
                actions = actions,
                visible = visibleState.value,
                onDismiss = handle::dismiss
            )
        }
        host.addView(
            overlay,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        overlay.requestFocus()
        overlay.post {
            visibleState.value = true
        }
        return handle
    }

    /**
     * 多态重载：通过 Compose 坐标显示菜单（从菜单资源）
     */
    fun showFromMenu(
        context: Context,
        anchorLeft: Int,
        anchorTop: Int,
        anchorRight: Int,
        anchorBottom: Int,
        @MenuRes menuRes: Int,
        previousPopup: Handle? = null,
        maxHeightRatio: Float = 0.62f,
        bottomGapDp: Int = 8,
        prepare: (Menu.() -> Unit)? = null,
        onClick: (MenuItem) -> Boolean
    ): Handle? {
        val popupMenu = PopupMenu(context, null)
        popupMenu.inflate(menuRes)
        prepare?.invoke(popupMenu.menu)
        val actions = mutableListOf<Action>()
        for (index in 0 until popupMenu.menu.size()) {
            val item = popupMenu.menu.getItem(index)
            if (item.isVisible) {
                actions.add(
                    Action(
                        title = item.title.toString(),
                        checked = item.isChecked,
                        enabled = item.isEnabled
                    ) {
                        onClick(item)
                    }
                )
            }
        }
        return show(context, anchorLeft, anchorTop, anchorRight, anchorBottom, actions, previousPopup, maxHeightRatio, bottomGapDp)
    }

    private fun calculateAnchorSnapshotFromCoords(
        anchorLeft: Int,
        anchorTop: Int,
        anchorRight: Int,
        anchorBottom: Int,
        host: ViewGroup,
        actions: List<Action>,
        maxHeightRatio: Float,
        bottomGapDp: Int
    ): AnchorSnapshot {
        val hostSize = IntSize(
            host.width.takeIf { it > 0 } ?: host.rootView.width,
            host.height.takeIf { it > 0 } ?: host.rootView.height
        )
        val windowInsets = ViewCompat.getRootWindowInsets(host)
        val safeInsets = windowInsets?.getInsets(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
        ) ?: Insets.NONE
        val gestureBottom = windowInsets?.getInsetsIgnoringVisibility(
            WindowInsetsCompat.Type.mandatorySystemGestures()
        )?.bottom ?: 0
        val anchorGap = AppControlDefaults.Gap.value.dpToPx().roundToInt()
        val safe = ActionPopupPlacement.safeBounds(
            hostSize,
            Insets.of(safeInsets.left, safeInsets.top, safeInsets.right, maxOf(safeInsets.bottom, gestureBottom)),
            margin = anchorGap,
            bottomGap = bottomGapDp.coerceAtLeast(0).dpToPx()
        )
        val anchor = IntRect(anchorLeft, anchorTop, anchorRight, anchorBottom)
        val belowSpace = safe.bottom - anchor.bottom - anchorGap
        val aboveSpace = anchor.top - safe.top - anchorGap
        val minimumHeight = minOf(72.dpToPx(), safe.height)
        val availableHeight = maxOf(belowSpace, aboveSpace, minimumHeight).coerceAtMost(safe.height)
        val ratioHeight = (safe.height * maxHeightRatio.coerceIn(0.35f, 0.9f)).toInt()
            .coerceAtLeast(minimumHeight)
        val maxHeight = minOf(availableHeight, ratioHeight)
        val rowHeight = AppControlDefaults.TouchSize.value.dpToPx().roundToInt()
        return AnchorSnapshot(
            anchor = anchor,
            safeBounds = safe,
            anchorGap = anchorGap,
            maxHeightPx = maxHeight,
            fallbackWidthPx = estimatePanelWidthPx(actions, safe.width, host.resources.configuration.fontScale),
            fallbackHeightPx = (actions.size * rowHeight + 16.dpToPx()).coerceIn(minimumHeight, maxHeight)
        )
    }

    @Composable
    private fun ModernActionPopupOverlay(
        snapshot: AnchorSnapshot,
        actions: List<Action>,
        visible: Boolean,
        onDismiss: () -> Unit
    ) {
        val style = rememberAppDialogStyle()
        val palette = style.toMiuixPalette()
        val context = LocalContext.current
        val menuTitle = context.getString(R.string.more_menu)
        // 跟踪 persistent 项的 checked 状态
        var checkedStates by remember { mutableStateOf(actions.map { it.checked }) }
        val density = LocalDensity.current
        val maxHeightDp = with(density) { snapshot.maxHeightPx.toDp() }
        var panelSize by remember { mutableStateOf(IntSize.Zero) }
        var panelBounds by remember { mutableStateOf<ComposeRect?>(null) }
        val panelWidth = panelSize.width.takeIf { it > 0 } ?: snapshot.fallbackWidthPx
        val panelHeight = panelSize.height.takeIf { it > 0 } ?: snapshot.fallbackHeightPx
        val panelOffset = ActionPopupPlacement.position(
            snapshot.anchor,
            snapshot.safeBounds,
            IntSize(panelWidth, panelHeight),
            snapshot.anchorGap,
            rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        )
        val panelTransformOrigin = calculateTransformOrigin(snapshot, panelOffset, panelWidth, panelHeight)
        val progress by animateFloatAsState(
            targetValue = if (visible) 1f else 0f,
            animationSpec = tween(
                durationMillis = if (AppConfig.isEInkMode) 0 else 150,
                easing = FastOutSlowInEasing
            ),
            label = "modernActionPopup"
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(panelBounds) {
                    detectTapGestures { tap ->
                        val bounds = panelBounds
                        if (bounds == null || !bounds.contains(tap)) {
                            onDismiss()
                        }
                    }
                }
        ) {
            CompositionLocalProvider(
                LocalTextStyle provides LocalTextStyle.current.copy(fontFamily = style.bodyFontFamily)
            ) {
                AppFloatingSurface(
                    modifier = Modifier
                        .absoluteOffset { panelOffset }
                        .width(with(density) { snapshot.fallbackWidthPx.toDp() })
                        .heightIn(max = maxHeightDp)
                        .semantics {
                            if (visible) {
                                paneTitle = menuTitle
                                dismiss {
                                    onDismiss()
                                    true
                                }
                            } else {
                                hideFromAccessibility()
                            }
                        }
                        .onSizeChanged { panelSize = it }
                        .onGloballyPositioned { panelBounds = it.boundsInRoot() }
                        .graphicsLayer {
                            alpha = progress
                            transformOrigin = panelTransformOrigin
                            scaleX = 0.96f + 0.04f * progress
                            scaleY = 0.96f + 0.04f * progress
                            translationY = (if (panelOffset.y >= snapshot.anchor.bottom) -6f else 6f) *
                                (1f - progress)
                        },
                    radius = style.panelRadius,
                    color = style.surface,
                    contentColor = style.primaryText
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .padding(AppControlDefaults.Gap),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        itemsIndexed(
                            items = actions,
                            key = { index, action -> "${action.title}#$index" }
                        ) { index, action ->
                            val isChecked = if (action.persistent) {
                                checkedStates.getOrElse(index) { action.checked }
                            } else {
                                action.checked
                            }
                            LegadoMiuixChoiceRow(
                                text = translatedUiText(action.title),
                                selected = isChecked,
                                palette = palette,
                                onClick = {
                                    if (action.persistent) {
                                        // 不关闭弹窗，就地更新状态
                                        checkedStates = checkedStates.toMutableList().apply {
                                            set(index, !isChecked)
                                        }
                                        anchorPostAction(action.invoke)
                                    } else {
                                        onDismiss()
                                        anchorPostAction(action.invoke)
                                    }
                                },
                                minHeight = AppControlDefaults.TouchSize,
                                compact = true,
                                showSelectedMark = action.checked || action.persistent,
                                enabled = action.enabled,
                                description = action.description,
                                leadingIconName = action.iconName,
                                textAlign = TextAlign.Start,
                                flat = true
                            )
                        }
                    }
                }
            }
        }
    }

    private fun ComposeView.isolateRetainedValues() {
        // A transient popup must not reuse a screen's lifecycle-retained Compose state.
        val store = ViewModelStore()
        setViewTreeViewModelStoreOwner(object : ViewModelStoreOwner {
            override val viewModelStore = store
        })
        addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) = Unit

            override fun onViewDetachedFromWindow(view: View) {
                store.clear()
                view.removeOnAttachStateChangeListener(this)
            }
        })
    }

    private fun anchorPostAction(action: () -> Unit) {
        android.os.Handler(android.os.Looper.getMainLooper()).post(action)
    }

    private fun calculateAnchorSnapshot(
        anchor: View,
        host: ViewGroup,
        actions: List<Action>,
        maxHeightRatio: Float,
        bottomGapDp: Int
    ): AnchorSnapshot {
        val hostLocation = IntArray(2)
        val anchorLocation = IntArray(2)
        host.getLocationOnScreen(hostLocation)
        anchor.getLocationOnScreen(anchorLocation)
        val left = anchorLocation[0] - hostLocation[0]
        val top = anchorLocation[1] - hostLocation[1]
        return calculateAnchorSnapshotFromCoords(
            left, top, left + anchor.width, top + anchor.height,
            host, actions, maxHeightRatio, bottomGapDp
        )
    }

    private fun calculateTransformOrigin(
        snapshot: AnchorSnapshot,
        panelOffset: IntOffset,
        panelWidth: Int,
        panelHeight: Int
    ): TransformOrigin {
        val anchorCenterX = (snapshot.anchor.left + snapshot.anchor.right) / 2f
        val anchorCenterY = (snapshot.anchor.top + snapshot.anchor.bottom) / 2f
        val pivotX = ((anchorCenterX - panelOffset.x) / panelWidth.coerceAtLeast(1))
            .coerceIn(0f, 1f)
        val pivotY = ((anchorCenterY - panelOffset.y) / panelHeight.coerceAtLeast(1))
            .coerceIn(0f, 1f)
        return TransformOrigin(pivotX, pivotY)
    }

    private fun estimatePanelWidthPx(actions: List<Action>, maxWidthPx: Int, fontScale: Float): Int {
        val longest = actions.maxOfOrNull { it.title.length } ?: 0
        val textWidth = (longest.coerceAtMost(20) * 9 * fontScale.coerceAtLeast(1f)).toInt()
        val estimatedDp = (64 + textWidth).coerceIn(MIN_WIDTH_DP, MAX_WIDTH_DP)
        return minOf(estimatedDp.dpToPx(), maxWidthPx)
    }
}
