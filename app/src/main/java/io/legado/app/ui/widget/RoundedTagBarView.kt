package io.legado.app.ui.widget

import io.legado.app.utils.setTranslatedUiLabel
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.util.TypedValue
import android.view.LayoutInflater
import android.widget.FrameLayout
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import io.legado.app.R
import io.legado.app.constant.PreferKey
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.TopBarConfig
import io.legado.app.lib.theme.UiCorner
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.appearance.AppAppearance
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.themeCardColorOrDefault
import io.legado.app.lib.theme.themeColorOrNull
import io.legado.app.lib.theme.themeMutedColorOrDefault
import io.legado.app.lib.theme.uiTypeface
import io.legado.app.utils.ColorUtils
import kotlin.math.ceil

class RoundedTagBarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    enum class DisplayMode { CHIP, LIGHT, TEXT }

    data class Item(
        val text: CharSequence,
        val alpha: Float = 1f
    )

    private val layoutManager = LinearLayoutManager(context, RecyclerView.HORIZONTAL, false)
    private val adapter = TagAdapter()
    private val recyclerView = RecyclerView(context).apply {
        layoutManager = this@RoundedTagBarView.layoutManager
        adapter = this@RoundedTagBarView.adapter
        overScrollMode = OVER_SCROLL_NEVER
        itemAnimator = null
        clipToPadding = false
        isHorizontalScrollBarEnabled = false
        isHorizontalFadingEdgeEnabled = false
        isVerticalFadingEdgeEnabled = false
        setFadingEdgeLength(0)
    }
    private var items = emptyList<Item>()
    private var selectedIndex = RecyclerView.NO_POSITION
    private var onTagClick: ((Int) -> Unit)? = null
    private var onTagLongClick: ((Int) -> Boolean)? = null
    private var styleSignature: String? = null
    private var selectedBackgroundVisible = true
    private var labelTextSizeSp = 13f
    private var displayMode = DisplayMode.CHIP
    private var backgroundOverrideColor: Int? = null
    private var neumorphism = false
    private val labelPaint = Paint()
    private val hasTabSurface get() = displayMode != DisplayMode.TEXT
    private val neumorphismBarInset get() = if (hasTabSurface) 4.dp else 0
    private val neumorphismLabelInset get() = if (hasTabSurface) 8.dp else 0

    init {
        clipToOutline = true
        applyTopBarStyle(force = true)
        addView(
            recyclerView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        )
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        applyTopBarStyle()
    }

    fun applyTopBarStyle(force: Boolean = false) {
        val isNeumorphism = AppAppearance.isNeumorphism(context)
        val signature = "${TopBarConfig.currentSignature(AppConfig.isNightTheme)}|$displayMode|$backgroundOverrideColor|$isNeumorphism"
        if (!force && styleSignature == signature) return
        styleSignature = signature
        neumorphism = isNeumorphism
        val config = TopBarConfig.currentConfig(context, AppConfig.isNightTheme)
        val tagBarColor = config.tagBarColor
            ?: if (config.style == TopBarConfig.STYLE_REGULAR) {
                Color.WHITE
            } else {
                context.themeColorOrNull(PreferKey.themeTabBackgroundColor)
                    ?: context.themeMutedColorOrDefault()
            }
        val selectedColor = config.tagSelectedColor
            ?: context.themeCardColorOrDefault()
        background = when (displayMode) {
            DisplayMode.TEXT -> null
            else -> UiCorner.opaqueRounded(
                backgroundOverrideColor ?: TopBarConfig.withOpacity(tagBarColor, config.tagBarAlpha),
                UiCorner.panelRadius(context)
            )
        }
        val horizontalPadding = when {
            !hasTabSurface -> 0
            neumorphism -> 8.dp
            else -> resources.getDimensionPixelSize(R.dimen.bookshelf_tag_bar_padding_horizontal)
        }
        val verticalPadding = when {
            !hasTabSurface -> 0
            neumorphism -> neumorphismBarInset
            else -> resources.getDimensionPixelSize(R.dimen.bookshelf_tag_bar_padding_vertical)
        }
        val recyclerPadding = if (neumorphism) 0 else
            resources.getDimensionPixelSize(R.dimen.bookshelf_tag_recycler_padding_vertical)
        setPadding(horizontalPadding, verticalPadding, horizontalPadding, verticalPadding)
        recyclerView.setPadding(0, recyclerPadding, 0, recyclerPadding)
        adapter.selectedBackgroundColor = TopBarConfig.withOpacity(selectedColor, config.tagSelectedAlpha)
        adapter.selectedTextColor = readableTagTextColor(context.accentColor, adapter.selectedBackgroundColor)
        adapter.normalTextColor = context.primaryTextColor
        adapter.notifyDataSetChanged()
    }

    internal fun neumorphismHeight(): Int {
        labelPaint.textSize = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP, labelTextSizeSp, resources.displayMetrics
        )
        labelPaint.typeface = context.uiTypeface()
        val labelHeight = ceil(labelPaint.fontSpacing).toInt() + neumorphismLabelInset * 2
        return maxOf(48.dp, labelHeight) + neumorphismBarInset * 2
    }

    private fun readableTagTextColor(preferredColor: Int, backgroundColor: Int): Int {
        if (Color.alpha(backgroundColor) < 40) return preferredColor
        val preferredIsLight = ColorUtils.isColorLight(preferredColor)
        val backgroundIsLight = ColorUtils.isColorLight(backgroundColor)
        return if (preferredIsLight != backgroundIsLight) {
            preferredColor
        } else if (backgroundIsLight) {
            Color.BLACK
        } else {
            Color.WHITE
        }
    }

    fun setLabelTextSizeSp(size: Float) {
        if (labelTextSizeSp == size) return
        labelTextSizeSp = size
        adapter.notifyDataSetChanged()
    }

    fun setDisplayMode(mode: DisplayMode) {
        if (displayMode == mode) return
        displayMode = mode
        styleSignature = null
        applyTopBarStyle(force = true)
    }

    fun setBackgroundOverrideColor(color: Int?) {
        if (backgroundOverrideColor == color) return
        backgroundOverrideColor = color
        styleSignature = null
        applyTopBarStyle(force = true)
    }

    fun setSelectedBackgroundVisible(visible: Boolean) {
        if (selectedBackgroundVisible == visible) return
        selectedBackgroundVisible = visible
        adapter.notifyDataSetChanged()
    }

    fun submitItems(items: List<Item>, selectedIndex: Int = this.selectedIndex) {
        val sameItems = this.items == items
        if (sameItems) {
            setSelectedIndex(selectedIndex, smooth = false)
            return
        }
        this.items = items.toList()
        this.selectedIndex = normalizeIndex(selectedIndex)
        adapter.notifyDataSetChanged()
        if (this.selectedIndex != RecyclerView.NO_POSITION) {
            scrollToIndex(this.selectedIndex, smooth = false)
        }
    }

    fun setSelectedIndex(index: Int, smooth: Boolean = true) {
        val newIndex = normalizeIndex(index)
        if (selectedIndex == newIndex) {
            if (newIndex != RecyclerView.NO_POSITION) {
                scrollToIndex(newIndex, smooth)
            }
            return
        }
        val oldIndex = selectedIndex
        selectedIndex = newIndex
        if (oldIndex in items.indices) {
            adapter.notifyItemChanged(oldIndex)
        }
        if (newIndex != RecyclerView.NO_POSITION) {
            adapter.notifyItemChanged(newIndex)
            scrollToIndex(newIndex, smooth)
        }
    }

    fun getSelectedIndex(): Int = selectedIndex

    fun setOnTagClickListener(listener: ((Int) -> Unit)?) {
        onTagClick = listener
    }

    fun setOnTagLongClickListener(listener: ((Int) -> Boolean)?) {
        onTagLongClick = listener
    }

    private fun normalizeIndex(index: Int): Int {
        return if (index in items.indices) index else RecyclerView.NO_POSITION
    }

    private fun scrollToIndex(index: Int, smooth: Boolean) {
        recyclerView.post {
            if (index !in items.indices) return@post
            val child = layoutManager.findViewByPosition(index)
            if (child == null) {
                if (smooth) {
                    recyclerView.smoothScrollToPosition(index)
                } else {
                    recyclerView.scrollToPosition(index)
                }
                recyclerView.post { centerVisibleChild(index, false) }
                return@post
            }
            centerChild(child.left, child.width, smooth)
        }
    }

    private fun centerVisibleChild(index: Int, smooth: Boolean) {
        val child = layoutManager.findViewByPosition(index) ?: return
        centerChild(child.left, child.width, smooth)
    }

    private fun centerChild(childLeft: Int, childWidth: Int, smooth: Boolean) {
        val dx = childLeft - (recyclerView.width - childWidth) / 2
        if (dx == 0) return
        if (smooth) {
            recyclerView.smoothScrollBy(dx, 0)
        } else {
            recyclerView.scrollBy(dx, 0)
        }
    }

    private inner class TagAdapter : RecyclerView.Adapter<TagViewHolder>() {

        var selectedBackgroundColor: Int = context.themeCardColorOrDefault()
        var selectedTextColor: Int = context.accentColor
        var normalTextColor: Int = context.primaryTextColor

        override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): TagViewHolder {
            val textView = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_bookshelf_group_tag, parent, false) as TextView
            textView.background = UiCorner.actionSelector(
                android.graphics.Color.TRANSPARENT,
                selectedBackgroundColor,
                UiCorner.actionRadius(parent.context)
            )
            textView.setTextColor(
                ColorStateList(
                    arrayOf(intArrayOf(android.R.attr.state_selected), intArrayOf()),
                    intArrayOf(selectedTextColor, normalTextColor)
                )
            )
            return TagViewHolder(textView)
        }

        override fun onBindViewHolder(holder: TagViewHolder, position: Int) {
            val item = items[position]
            holder.textView.background = UiCorner.actionSelector(
                android.graphics.Color.TRANSPARENT,
                when {
                    !selectedBackgroundVisible -> android.graphics.Color.TRANSPARENT
                    displayMode == DisplayMode.TEXT -> android.graphics.Color.TRANSPARENT
                    else -> selectedBackgroundColor
                },
                UiCorner.actionRadius(holder.textView.context)
            )
            val verticalPadding = when {
                !hasTabSurface -> 0
                neumorphism -> neumorphismLabelInset
                else -> resources.getDimensionPixelSize(R.dimen.bookshelf_tag_recycler_padding_vertical)
            }
            val horizontalPadding = when {
                !hasTabSurface -> 8.dp
                neumorphism -> 16.dp
                else -> resources.getDimensionPixelSize(R.dimen.bookshelf_tag_item_padding_horizontal)
            }
            holder.textView.setPadding(horizontalPadding, verticalPadding, horizontalPadding, verticalPadding)
            holder.textView.textSize = labelTextSizeSp
            holder.textView.typeface = holder.textView.context.uiTypeface()
            val minHeight = if (neumorphism) 48.dp else
                resources.getDimensionPixelSize(R.dimen.bookshelf_tag_item_height)
            val margin = if (neumorphism && hasTabSurface) 4.dp else
                resources.getDimensionPixelSize(R.dimen.bookshelf_tag_item_margin_horizontal)
            holder.textView.layoutParams = (holder.textView.layoutParams as RecyclerView.LayoutParams).apply {
                height = maxOf(minHeight, ceil(holder.textView.paint.fontSpacing).toInt() + verticalPadding * 2)
                marginStart = margin
                marginEnd = margin
            }
            holder.textView.setTextColor(
                ColorStateList(
                    arrayOf(intArrayOf(android.R.attr.state_selected), intArrayOf()),
                    intArrayOf(selectedTextColor, normalTextColor)
                )
            )
            holder.textView.setTranslatedUiLabel(item.text)
            holder.textView.alpha = item.alpha
            holder.textView.isSelected = position == selectedIndex
            holder.textView.setOnClickListener {
                val bindingPosition = holder.bindingAdapterPosition
                if (bindingPosition != RecyclerView.NO_POSITION) {
                    onTagClick?.invoke(bindingPosition)
                }
            }
            holder.textView.setOnLongClickListener {
                val bindingPosition = holder.bindingAdapterPosition
                if (bindingPosition == RecyclerView.NO_POSITION) {
                    false
                } else {
                    onTagLongClick?.invoke(bindingPosition) ?: false
                }
            }
        }

        override fun getItemCount(): Int = items.size
    }

    private class TagViewHolder(val textView: TextView) : RecyclerView.ViewHolder(textView)

    private val Int.dp: Int get() = (this * resources.displayMetrics.density).toInt()
}
