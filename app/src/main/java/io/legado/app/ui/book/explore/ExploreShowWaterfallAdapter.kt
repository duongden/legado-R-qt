package io.legado.app.ui.book.explore

import android.content.Context
import android.os.Bundle
import android.util.TypedValue
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.core.widget.TextViewCompat
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.StaggeredGridLayoutManager
import io.legado.app.R
import io.legado.app.base.adapter.ItemViewHolder
import io.legado.app.base.adapter.RecyclerAdapter
import io.legado.app.data.entities.SearchBook
import io.legado.app.databinding.ItemSearchWaterfallBinding
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.UiCorner
import io.legado.app.lib.theme.applyUiBodyTypefaceDeep
import io.legado.app.lib.theme.applyUiTitleTypeface
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.lib.theme.titleTextColor
import io.legado.app.lib.theme.themeCardColorOrDefault
import io.legado.app.lib.theme.uiTypeface
import io.legado.app.ui.book.BookBrowseTitleSize
import io.legado.app.ui.book.BookBrowseTypography
import io.legado.app.ui.widget.image.CoverImageView
import io.legado.app.utils.BookIntroUtils
import io.legado.app.utils.TranslateUtils
import io.legado.app.utils.UiLanguagePolicy
import io.legado.app.utils.UiTranslation
import io.legado.app.utils.gone
import io.legado.app.utils.visible
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class ExploreShowWaterfallAdapter(
    context: Context,
    private val callBack: ExploreShowBookCallback
) : RecyclerAdapter<SearchBook, ItemSearchWaterfallBinding>(context) {

    private val translationJobs = mutableMapOf<ItemViewHolder, Job>()

    override fun getViewBinding(parent: ViewGroup): ItemSearchWaterfallBinding {
        return ItemSearchWaterfallBinding.inflate(inflater, parent, false).apply {
            root.applyUiBodyTypefaceDeep(context.uiTypeface())
            tvName.applyUiTitleTypeface(context)
            tvName.setTextColor(context.titleTextColor)
            tvName.applyTextMetrics(
                BookBrowseTitleSize.Grid.sizeSp,
                BookBrowseTitleSize.Grid.lineHeightSp,
            )
            listOf(tvAuthor, tvLasted, tvIntroduce).forEach { it.setTextColor(context.secondaryTextColor) }
            tvAuthor.applyTextMetrics(
                BookBrowseTypography.secondarySizeSp,
                BookBrowseTypography.metadataLineHeightSp,
            )
            tvLasted.applyTextMetrics(
                BookBrowseTypography.secondarySizeSp,
                BookBrowseTypography.metadataLineHeightSp,
            )
            tvIntroduce.applyTextMetrics(
                BookBrowseTypography.secondarySizeSp,
                BookBrowseTypography.descriptionLineHeightSp,
            )
            root.background = UiCorner.panelRounded(
                root.context,
                root.context.themeCardColorOrDefault(),
                UiCorner.panelRadius(root.context)
            )
        }
    }

    override fun convert(
        holder: ItemViewHolder,
        binding: ItemSearchWaterfallBinding,
        item: SearchBook,
        payloads: MutableList<Any>
    ) {
        translationJobs.remove(holder)?.cancel()
        if (payloads.isNotEmpty()) {
            payloads.forEach { payload ->
                val bundle = payload as? Bundle ?: return@forEach
                if (bundle.containsKey("isInBookshelf")) {
                    bindKindLabels(binding, item)
                }
            }
            startTranslation(holder, binding, item)
            return
        }
        binding.run {
            tvName.text = item.name
            bindDetails(
                author = item.author.takeIf { it.isNotBlank() }?.let { context.getString(R.string.author_show, it) },
                latest = item.latestChapterTitle?.takeIf { it.isNotBlank() }?.let { context.getString(R.string.lasted_show, it) },
                intro = BookIntroUtils.listIntro(item.intro),
            )
            bindKindLabels(this, item)
            ivCover.setCoverStyle(CoverImageView.CoverStyle.GRID)
            ivCover.load(item, AppConfig.loadCoverOnlyWifi)
        }
        startTranslation(holder, binding, item)
    }

    private fun startTranslation(holder: ItemViewHolder, binding: ItemSearchWaterfallBinding, item: SearchBook) {
        translationJobs.remove(holder)?.cancel()
        if (!binding.root.isAttachedToWindow) return
        val owner = binding.root.findViewTreeLifecycleOwner() ?: return
        translationJobs[holder] = owner.lifecycleScope.launch {
            TranslateUtils.updates.collectLatest {
                val enabled = TranslateUtils.isTranslateEnabled()
                suspend fun display(raw: String, kind: TranslateUtils.Kind = TranslateUtils.Kind.META) =
                    if (enabled) TranslateUtils.translate(raw, kind) else raw
                fun label(id: Int, value: String) =
                    if (UiTranslation.isEnabled()) UiTranslation.vietnameseString(id, value)
                    else context.getString(id, value)

                val name = display(item.name)
                val author = item.author.takeIf { it.isNotBlank() }?.let {
                    label(R.string.author_show, display(it))
                }
                val latest = item.latestChapterTitle?.takeIf { it.isNotBlank() }?.let {
                    label(R.string.lasted_show, display(it, TranslateUtils.Kind.TITLE))
                }
                val intro = BookIntroUtils.listIntro(item.intro)?.let { display(it) }
                val labels = kindLabels(item)
                val displayLabels = labels.map { raw ->
                    if (raw == IN_BOOKSHELF_LABEL && UiTranslation.isEnabled()) UiTranslation.translate(raw) else display(raw)
                }
                // A recycled card must never receive the previous book's translation.
                coroutineContext.ensureActive()
                if (enabled != TranslateUtils.isTranslateEnabled()) return@collectLatest
                binding.tvName.text = name
                binding.bindDetails(author, latest, intro)
                binding.llKind.setLabels(labels, displayLabels = displayLabels)
            }
        }
    }

    private fun ItemSearchWaterfallBinding.bindDetails(author: String?, latest: String?, intro: String?) {
        tvAuthor.bindOptionalText(author)
        tvLasted.bindOptionalText(latest)
        tvIntroduce.bindOptionalText(intro)
    }

    private fun TextView.bindOptionalText(value: String?) {
        text = value
        isVisible = !value.isNullOrBlank()
    }

    private fun TextView.applyTextMetrics(sizeSp: Float, lineHeightSp: Float) {
        textSize = sizeSp
        if (UiLanguagePolicy.usesZeroLetterSpacing(UiTranslation.languageKey())) {
            letterSpacing = 0f
        }
        val lineHeightPx = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP,
            lineHeightSp,
            resources.displayMetrics,
        ).roundToInt()
        TextViewCompat.setLineHeight(this, lineHeightPx)
    }

    private fun kindLabels(item: SearchBook): List<String> = buildList {
        if (callBack.isInBookshelf(item)) add(IN_BOOKSHELF_LABEL)
        addAll(item.getKindList())
    }.take(4)

    private fun bindKindLabels(binding: ItemSearchWaterfallBinding, item: SearchBook) {
        val labels = kindLabels(item)
        if (labels.isEmpty()) {
            binding.llKind.gone()
        } else {
            binding.llKind.visible()
            binding.llKind.setLabels(labels)
        }
    }

    override fun registerListener(holder: ItemViewHolder, binding: ItemSearchWaterfallBinding) {
        holder.itemView.setOnClickListener {
            getItem(holder.bindingAdapterPosition - getHeaderCount())?.let {
                callBack.showBookInfo(it)
            }
        }
    }

    override fun onViewAttachedToWindow(holder: ItemViewHolder) {
        super.onViewAttachedToWindow(holder)
        val binding = holder.binding as? ItemSearchWaterfallBinding
        if (binding != null) {
            getItem(holder.bindingAdapterPosition - getHeaderCount())?.let {
                startTranslation(holder, binding, it)
            }
        }
        if (holder.itemViewType < 0 || holder.itemViewType >= TYPE_FOOTER_VIEW) {
            (holder.itemView.layoutParams as? StaggeredGridLayoutManager.LayoutParams)?.isFullSpan = true
        }
    }

    override fun onViewDetachedFromWindow(holder: ItemViewHolder) {
        translationJobs.remove(holder)?.cancel()
        super.onViewDetachedFromWindow(holder)
    }

    override fun onViewRecycled(holder: ItemViewHolder) {
        translationJobs.remove(holder)?.cancel()
        super.onViewRecycled(holder)
    }
}

private const val IN_BOOKSHELF_LABEL = "已在书架"
