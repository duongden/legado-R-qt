package io.legado.app.ui.book.read.paragraph

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import android.graphics.drawable.LayerDrawable
import android.os.Bundle
import android.os.Parcelable
import android.text.Spannable
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.UnderlineSpan
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.graphics.Typeface
import android.graphics.Canvas
import android.graphics.Paint
import android.text.style.ReplacementSpan
import io.legado.app.help.book.ChapterHeading
import android.text.TextUtils
import io.legado.app.lib.theme.appearance.ReaderChapterHeader
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.drawable.toDrawable
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.core.view.doOnNextLayout
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.RecyclerViewAccessibilityDelegate
import io.legado.app.R
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.model.ImageProvider
import io.legado.app.model.ReadBook
import io.legado.app.ui.book.read.page.entities.TextChapter
import io.legado.app.ui.book.read.page.provider.ChapterProvider
import io.legado.app.utils.dpToPx
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.parcelize.Parcelize

/** A native list: accessibility services control focus and ordinary list scrolling. */
class ParagraphReadView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {
    /** The same screen can be restored even after the user scrolls while speech is paused. */
    @Parcelize
    data class Viewport(
        val bookUrl: String,
        val chapterUrl: String,
        val topItemId: String,
        val offsetPx: Int
    ) : Parcelable

    var onMenu: (() -> Unit)? = null
    var onImage: ((ParagraphItem) -> Unit)? = null
    var onTopItemChanged: ((ParagraphItem) -> Unit)? = null
    var onUserScroll: (() -> Unit)? = null

    private val layoutManager = LinearLayoutManager(context)
    private val list = RecyclerView(context)
    private val message = TextView(context)
    private val progress = TextView(context)
    private val itemAdapter = ItemAdapter()
    private var items: List<ParagraphItem> = emptyList()
    private var chapter: TextChapter? = null
    private var aloudHighlight: ParagraphAloudHighlight? = null
    private val scrollState = ParagraphScrollState()
    private var pendingViewport: Viewport? = null
    private var scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var lastItemHeight = 0

    init {
        orientation = VERTICAL
        list.layoutManager = layoutManager
        list.adapter = itemAdapter
        list.itemAnimator = null
        list.clipToPadding = false
        list.overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
        list.setAccessibilityDelegateCompat(object : RecyclerViewAccessibilityDelegate(list) {
            override fun performAccessibilityAction(host: View, action: Int, args: Bundle?): Boolean {
                if (action == AccessibilityNodeInfoCompat.ACTION_SCROLL_FORWARD
                    || action == AccessibilityNodeInfoCompat.ACTION_SCROLL_BACKWARD
                    || action == AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_SCROLL_UP.id
                    || action == AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_SCROLL_DOWN.id
                ) {
                    beginUserScroll()
                }
                return super.performAccessibilityAction(host, action, args)
            }
        })
        // A non-accessible trailing space lets even a short final paragraph reach the top.
        list.addItemDecoration(object : RecyclerView.ItemDecoration() {
            override fun getItemOffsets(outRect: Rect, view: View, parent: RecyclerView, state: RecyclerView.State) {
                if (parent.getChildAdapterPosition(view) == items.lastIndex) {
                    outRect.bottom = (parent.height - parent.paddingTop - parent.paddingBottom - lastItemHeight)
                        .coerceAtLeast(0)
                }
            }
        })
        list.addOnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
            if (bottom - top != oldBottom - oldTop) list.post { list.invalidateItemDecorations() }
        }
        addView(list, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
        message.gravity = Gravity.CENTER
        message.isVisible = false
        message.setOnClickListener { onMenu?.invoke() }
        addView(message, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
        progress.gravity = Gravity.END
        // Progress remains discoverable without interrupting speech on every update.
        progress.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_NONE
        addView(progress, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        list.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                // An idle layout callback (including image loading) is not manual navigation.
                if (dy != 0 && scrollState.onScrolled()) onUserScroll?.invoke()
                updateProgress()
            }

            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                if (newState == RecyclerView.SCROLL_STATE_DRAGGING) {
                    beginUserScroll()
                }
                if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                    reportTopItem()
                    scrollState.onIdle()
                }
            }
        })
        ViewCompat.setOnApplyWindowInsetsListener(this) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
            val gestures = insets.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.mandatorySystemGestures())
            val top = maxOf(cutout.top, if (ReadBookConfig.hideStatusBar) 0 else bars.top)
            val bottom = maxOf(cutout.bottom, gestures.bottom, if (ReadBookConfig.hideNavigationBar) 0 else bars.bottom)
            setPadding(maxOf(cutout.left, bars.left), top, maxOf(cutout.right, bars.right), bottom)
            insets
        }
        upStyle()
    }

    val topItem: ParagraphItem?
        get() = items.getOrNull(layoutManager.findFirstVisibleItemPosition())

    fun isShowing(textChapter: TextChapter): Boolean = chapter === textChapter && list.isVisible

    fun showMessage(text: CharSequence) {
        updateReadAloudHighlight(null)
        invalidatePendingScroll()
        chapter = null
        items = emptyList()
        itemAdapter.notifyDataSetChanged()
        list.isVisible = false
        message.isVisible = true
        message.text = text
        progress.text = ""
    }

    fun setChapter(textChapter: TextChapter, itemId: String?, position: Int) {
        updateReadAloudHighlight(null)
        invalidatePendingScroll()
        chapter = textChapter
        items = textChapter.completeParagraphItems()
        lastItemHeight = 0
        list.isVisible = items.isNotEmpty()
        message.isVisible = items.isEmpty()
        message.text = textChapter.title
        itemAdapter.notifyDataSetChanged()
        list.post { list.invalidateItemDecorations() }
        val exact = items.indexOfFirst { it.id == itemId }
        val index = if (exact >= 0) exact else findPosition(position)
        scrollToItem(index)
    }

    private fun findPosition(position: Int): Int {
        return ParagraphPosition.findItemIndex(items, position)
    }

    fun scrollToPosition(position: Int) = scrollToItem(findPosition(position))

    /** Paint speech progress without rebinding rows or changing the browsing position. */
    internal fun updateReadAloudHighlight(highlight: ParagraphAloudHighlight?) {
        val shownChapter = chapter?.chapter
        val current = highlight?.takeIf {
            it.matchesChapter(shownChapter?.bookUrl, shownChapter?.url)
        }
        val previous = aloudHighlight
        if (previous == current) return
        aloudHighlight = current
        for (index in 0 until list.childCount) {
            val holder = list.getChildViewHolder(list.getChildAt(index)) as? ItemHolder ?: continue
            if (holder.boundId != previous?.itemId && holder.boundId != current?.itemId) continue
            val item = items.getOrNull(holder.bindingAdapterPosition) ?: continue
            if (holder.boundId == item.id && !item.isImage) applyReadAloudHighlight(holder.text, item)
        }
    }

    private fun applyReadAloudHighlight(view: TextView, item: ParagraphItem) {
        val text = view.text as? Spannable ?: return
        clearReadAloudSpans(text)
        val start = aloudHighlight?.textStart(item) ?: return
        text.setSpan(AloudColorSpan(ReadBookConfig.textAccentColor), start, text.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        if (AppConfig.isEInkMode) {
            text.setSpan(AloudUnderlineSpan(), start, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    private fun clearReadAloudSpans(text: CharSequence) {
        if (text !is Spannable) return
        text.getSpans(0, text.length, AloudColorSpan::class.java).forEach(text::removeSpan)
        text.getSpans(0, text.length, AloudUnderlineSpan::class.java).forEach(text::removeSpan)
    }

    private class AloudColorSpan(color: Int) : ForegroundColorSpan(color)
    private class AloudUnderlineSpan : UnderlineSpan()

    fun followSpeech(itemId: String) {
        val shownChapter = chapter ?: return
        val index = items.indexOfFirst { it.id == itemId }
        if (index < 0 || !isShown || !list.isVisible) return
        val request = scrollState.requestSpeechFollow()
        if (!scrollState.isProgrammatic && !list.isLayoutRequested
            && !list.hasPendingAdapterUpdates() && list.childCount > 0
        ) {
            followSpeechInLaidOutList(index)
        } else {
            // Posting also handles the window after a layout but before its scroll-completion
            // callback; waiting only for another layout could lose the speech request forever.
            list.post { followSpeechAfterLayout(shownChapter, itemId, request) }
        }
    }

    private fun followSpeechAfterLayout(
        shownChapter: TextChapter,
        itemId: String,
        request: Long
    ) {
        if (chapter !== shownChapter || !isShown || !list.isVisible
            || !scrollState.isSpeechRequestCurrent(request)
        ) return
        if (list.isLayoutRequested || list.hasPendingAdapterUpdates() || list.childCount == 0) {
            list.doOnNextLayout {
                list.post { followSpeechAfterLayout(shownChapter, itemId, request) }
            }
            if (list.childCount == 0 && !list.isLayoutRequested) list.requestLayout()
            return
        }
        val index = items.indexOfFirst { it.id == itemId }
        if (index >= 0) followSpeechInLaidOutList(index)
    }

    private fun followSpeechInLaidOutList(index: Int) {
        val first = layoutManager.findFirstVisibleItemPosition()
        val last = layoutManager.findLastVisibleItemPosition()
        val target = layoutManager.findViewByPosition(index)
        val content = (target as? ViewGroup)?.let { holder ->
            (0 until holder.childCount).map(holder::getChildAt).firstOrNull { it.isVisible }
        }
        val contentTop = target?.let { it.top + (content?.top ?: 0) }
        val contentBottom = target?.let { it.top + (content?.bottom ?: it.height) }
        val visible = first >= 0 && last >= first && index in first..last
            && target != null
            && contentBottom != null && contentBottom > 0
            && contentTop != null && contentTop < list.height
        if (!visible) scrollToItem(index)
    }

    fun captureViewport(): Viewport? {
        val shownChapter = chapter ?: return null
        if (!list.isVisible || items.isEmpty()
            || ReadBook.book?.bookUrl != shownChapter.chapter.bookUrl
        ) return null
        if (scrollState.isProgrammatic) return pendingViewport
        val first = layoutManager.findFirstVisibleItemPosition()
        val item = items.getOrNull(first) ?: return null
        val itemView = layoutManager.findViewByPosition(first) ?: return null
        return Viewport(shownChapter.chapter.bookUrl, shownChapter.chapter.url,
            item.id, itemView.top - list.paddingTop)
    }

    fun restoreViewport(viewport: Viewport): Boolean {
        val shownChapter = chapter ?: return false
        if (!list.isVisible || ReadBook.book?.bookUrl != viewport.bookUrl
            || shownChapter.chapter.bookUrl != viewport.bookUrl
            || shownChapter.chapter.url != viewport.chapterUrl
        ) return false
        val index = items.indexOfFirst { it.id == viewport.topItemId }
        if (index < 0) return false
        scrollToItem(index, viewport.offsetPx)
        return true
    }

    private fun invalidatePendingScroll() {
        scrollState.invalidate()
        pendingViewport = null
    }

    private fun beginUserScroll() {
        scrollState.beginUserScroll()
        pendingViewport = null
        onUserScroll?.invoke()
    }

    private fun scrollToItem(index: Int, offsetPx: Int = 0) {
        if (items.isEmpty()) return
        val shownChapter = chapter ?: return
        val boundedIndex = index.coerceIn(items.indices)
        val generation = scrollState.beginProgrammaticScroll()
        pendingViewport = Viewport(shownChapter.chapter.bookUrl, shownChapter.chapter.url,
            items[boundedIndex].id, offsetPx)
        list.doOnNextLayout {
            list.post {
                if (chapter !== shownChapter || !scrollState.completeProgrammaticScroll(generation)) return@post
                pendingViewport = null
                reportTopItem()
            }
        }
        list.stopScroll()
        layoutManager.scrollToPositionWithOffset(boundedIndex, offsetPx)
    }

    fun scrollScreen(forward: Boolean) {
        beginUserScroll()
        list.smoothScrollBy(0, (list.height - list.paddingTop).coerceAtLeast(1) * if (forward) 1 else -1)
    }

    fun scrollByPixels(distance: Int) {
        if (distance == 0) return
        beginUserScroll()
        list.scrollBy(0, distance)
        reportTopItem()
        scrollState.onIdle()
    }

    fun reportTopItem() {
        // Pending positioning still exposes the previous layout's visible indices.
        if (scrollState.isProgrammatic) return
        topItem?.let { onTopItemChanged?.invoke(it) }
        updateProgress()
    }

    private fun updateProgress() {
        val item = topItem ?: return
        progress.text = chapter?.let { ParagraphPosition.readProgress(it, item) }.orEmpty()
    }

    internal fun upBackground() {
        val drawable = ReadBookConfig.bg?.constantState?.newDrawable(resources)?.mutate()?.apply {
            alpha = (ReadBookConfig.bgAlpha / 100f * 255).toInt()
        }
        val padding = Rect(paddingLeft, paddingTop, paddingRight, paddingBottom)
        // Match the paged reader's base beneath translucent colors and images.
        background = LayerDrawable(
            listOfNotNull(ReadBookConfig.bgMeanColor.toDrawable(), drawable).toTypedArray()
        )
        // A nine-patch's drawable padding must not replace the window insets.
        setPadding(padding.left, padding.top, padding.right, padding.bottom)
    }

    fun upStyle() {
        upBackground()
        message.setTextColor(ReadBookConfig.textColor)
        progress.setTextColor(ReadBookConfig.textColor)
        progress.setPadding(
            ReadBookConfig.paddingLeft.dpToPx(), 6.dpToPx(),
            ReadBookConfig.paddingRight.dpToPx(), 6.dpToPx()
        )
        list.setPadding(
            ReadBookConfig.paddingLeft.dpToPx(),
            ReadBookConfig.paddingTop.dpToPx(),
            ReadBookConfig.paddingRight.dpToPx(),
            ReadBookConfig.paddingBottom.dpToPx()
        )
        itemAdapter.notifyDataSetChanged()
        progress.isVisible = AppConfig.paragraphReadProgress
        updateProgress()
        ViewCompat.requestApplyInsets(this)
    }

    override fun onDetachedFromWindow() {
        scope.cancel()
        super.onDetachedFromWindow()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (scope.coroutineContext[Job]?.isActive != true) {
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        }
    }

    private inner class ItemHolder(val container: LinearLayout) : RecyclerView.ViewHolder(container) {
        private fun headerLabel(size: Float) = TextView(context).apply {
            gravity = Gravity.CENTER
            typeface = Typeface.SANS_SERIF
            textSize = size
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            includeFontPadding = false
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val bookName = headerLabel(ReaderChapterHeader.bookSizeSp)
        val chapterLabel = headerLabel(ReaderChapterHeader.chapterSizeSp)
        val rule = View(context).apply { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
        val text = TextView(context)
        val image = ImageView(context)
        var imageJob: Job? = null
        var bitmap: Bitmap? = null
        var boundId: String? = null

        init {
            container.orientation = VERTICAL
            container.addView(bookName, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
            container.addView(chapterLabel, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
            container.addView(text, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
            container.addView(rule, LayoutParams(ReaderChapterHeader.ruleWidthDp.toInt().dpToPx(), 1.dpToPx()).apply {
                topMargin = ReaderChapterHeader.ruleGapDp.toInt().dpToPx()
            })
            image.adjustViewBounds = true
            image.scaleType = ImageView.ScaleType.FIT_CENTER
            container.addView(image, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
            // Each item exposes exactly one accessible text or image node.
            container.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
            text.setOnClickListener { onMenu?.invoke() }
            ViewCompat.replaceAccessibilityAction(text,
                AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_CLICK,
                context.getString(R.string.paragraph_read_menu)) { _, _ ->
                onMenu?.invoke()
                true
            }
            ViewCompat.addAccessibilityAction(image, context.getString(R.string.paragraph_read_menu)) { _, _ ->
                onMenu?.invoke()
                true
            }
            container.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                if (bindingAdapterPosition == items.lastIndex && container.height != lastItemHeight) {
                    lastItemHeight = container.height
                    list.post { list.invalidateItemDecorations() }
                }
            }
        }

        fun releaseImage() {
            imageJob?.cancel()
            imageJob = null
            image.setImageDrawable(null)
            bitmap?.recycle()
            bitmap = null
        }
    }

    private object HiddenChapterPrefix : ReplacementSpan() {
        override fun getSize(paint: Paint, text: CharSequence, start: Int, end: Int, fm: Paint.FontMetricsInt?): Int = 0

        override fun draw(
            canvas: Canvas, text: CharSequence, start: Int, end: Int, x: Float,
            top: Int, y: Int, bottom: Int, paint: Paint
        ) = Unit
    }

    private inner class ItemAdapter : RecyclerView.Adapter<ItemHolder>() {
        init { setHasStableIds(true) }

        override fun getItemId(position: Int): Long {
            var hash = -3750763034362895579L
            for (char in "${chapter?.chapter?.url}:${items[position].id}") {
                hash = (hash xor char.code.toLong()) * 1099511628211L
            }
            return hash
        }
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ItemHolder {
            val container = LinearLayout(context)
            container.layoutParams = RecyclerView.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
            return ItemHolder(container)
        }

        override fun getItemCount() = items.size

        override fun onBindViewHolder(holder: ItemHolder, position: Int) {
            val item = items[position]
            holder.boundId = item.id
            holder.releaseImage()
            val chapterHeader = ReadBook.book?.takeIf { position == 0 && item.isTitle && ReadBookConfig.usesAppAppearance }?.let {
                ReaderChapterHeader.create(context, it.name)
            }
            val heading = chapterHeader?.let {
                ChapterHeading.splitRenderedTitle(item.text.toString(), chapter?.title.orEmpty())
            }
            val bookName = chapterHeader?.bookName.orEmpty()
            val chapterLabel = chapterHeader?.label(heading).orEmpty()
            holder.bookName.isVisible = bookName.isNotBlank()
            holder.chapterLabel.isVisible = chapterLabel.isNotBlank()
            holder.chapterLabel.updateLayoutParams<LayoutParams> {
                topMargin = if (chapterHeader != null && bookName.isNotBlank() && chapterLabel.isNotBlank()) {
                    chapterHeader.chapterGapDp.toInt().dpToPx()
                } else 0
            }
            holder.rule.isVisible = chapterHeader != null
            chapterHeader?.let { header ->
                val gravity = if (header.editorial) Gravity.CENTER_HORIZONTAL else Gravity.START
                holder.rule.updateLayoutParams<LayoutParams> {
                    this.gravity = gravity
                    bottomMargin = header.contentGapDp.toInt().dpToPx()
                }
                holder.rule.setBackgroundColor(header.rule)
                holder.bookName.gravity = gravity
                holder.chapterLabel.gravity = gravity
                holder.bookName.text = bookName
                holder.bookName.setTextColor(header.muted)
                holder.chapterLabel.text = chapterLabel
                holder.chapterLabel.setTextColor(header.accent)
            }
            holder.text.isVisible = !item.isImage
            holder.image.isVisible = item.isImage
            holder.text.updateLayoutParams<LayoutParams> {
                topMargin = if (chapterHeader != null && (bookName.isNotBlank() || chapterLabel.isNotBlank())) {
                    chapterHeader.titleGapDp.toInt().dpToPx()
                } else 0
            }
            val paragraphSpacing = if (chapterHeader != null) 0 else {
                (ChapterProvider.contentPaintTextHeight * ReadBookConfig.pageParagraphSpacing / 10f).toInt()
            }
            holder.container.setPadding(0, 0, 0,
                paragraphSpacing)
            if (!item.isImage) {
                val displayText = SpannableString(item.text)
                if (heading != null && heading.titleStart > 0) {
                    displayText.setSpan(HiddenChapterPrefix, 0, heading.titleStart, 0)
                    if (heading.title.isBlank()) holder.text.isVisible = false
                }
                holder.text.setText(displayText, TextView.BufferType.SPANNABLE)
                holder.text.setTextColor(ReadBookConfig.textColor)
                holder.text.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                    if (item.isTitle) ChapterProvider.titlePaint.textSize else ChapterProvider.contentPaint.textSize)
                holder.text.typeface = if (item.isTitle) ChapterProvider.titlePaint.typeface else ChapterProvider.contentPaint.typeface
                val lineSpacing = if (item.isTitle && ReadBookConfig.usesAppAppearance) {
                    ReaderChapterHeader.titleLineHeight
                } else (ReadBookConfig.lineSpacingExtra / 10f).coerceAtLeast(1f)
                holder.text.setLineSpacing(0f, lineSpacing)
                holder.text.letterSpacing = ReadBookConfig.letterSpacing
                holder.text.gravity = if (item.isTitle && ReadBookConfig.isMiddleTitle) Gravity.CENTER else Gravity.START
                ViewCompat.setAccessibilityHeading(holder.text, item.isTitle)
                applyReadAloudHighlight(holder.text, item)
            } else {
                clearReadAloudSpans(holder.text.text)
                val imageNumber = items.take(position + 1).count { it.isImage }
                holder.image.contentDescription = context.getString(R.string.paragraph_image, imageNumber)
                holder.image.minimumHeight = 64.dpToPx()
                holder.image.setOnClickListener { onImage?.invoke(item) }
                val book = ReadBook.book ?: return
                val src = item.imageSrc ?: return
                holder.imageJob = scope.launch {
                    var decoded: Bitmap? = null
                    try {
                        withContext(Dispatchers.IO) {
                            decoded = runCatching {
                                ImageProvider.cacheImage(book, src, ReadBook.bookSource)
                                ImageProvider.getImage(book, src, list.width.coerceAtLeast(1))
                                    .copy(Bitmap.Config.ARGB_8888, false)
                            }.getOrNull()
                        }
                        if (holder.boundId == item.id) {
                            holder.bitmap = decoded
                            holder.image.setImageBitmap(decoded)
                            decoded = null
                        }
                    } finally {
                        decoded?.recycle()
                    }
                }
            }
        }

        override fun onViewRecycled(holder: ItemHolder) {
            holder.boundId = null
            clearReadAloudSpans(holder.text.text)
            holder.releaseImage()
        }

        override fun onViewAttachedToWindow(holder: ItemHolder) {
            super.onViewAttachedToWindow(holder)
            // A cached row can return without another bind or recycle callback.
            val item = items.getOrNull(holder.bindingAdapterPosition)
            if (item != null && holder.boundId == item.id && !item.isImage) {
                applyReadAloudHighlight(holder.text, item)
            } else {
                clearReadAloudSpans(holder.text.text)
            }
        }
    }
}
