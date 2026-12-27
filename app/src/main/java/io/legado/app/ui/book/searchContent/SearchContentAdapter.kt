package io.legado.app.ui.book.searchContent

import android.content.Context
import android.view.ViewGroup
import io.legado.app.base.adapter.ItemViewHolder
import io.legado.app.base.adapter.RecyclerAdapter
import io.legado.app.databinding.ItemSearchListBinding
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.titleTypeface
import io.legado.app.utils.TranslateUtils
import io.legado.app.utils.setTranslatedBookText
import androidx.core.view.isVisible


class SearchContentAdapter(context: Context, val callback: Callback) :
    RecyclerAdapter<SearchResult, ItemSearchListBinding>(context) {

    override fun getViewBinding(parent: ViewGroup): ItemSearchListBinding {
        return ItemSearchListBinding.inflate(inflater, parent, false)
    }

    override fun convert(
        holder: ItemViewHolder,
        binding: ItemSearchListBinding,
        item: SearchResult,
        payloads: MutableList<Any>
    ) {
        binding.run {
            val rowContext = root.context
            val isCurrent = callback.durChapterIndex() == item.chapterIndex
            tvSearchChapter.isVisible = item.chapterTitle.isNotBlank()
            tvSearchChapter.setTranslatedBookText(item.chapterTitle, TranslateUtils.Kind.TITLE)
            tvSearchChapter.typeface = rowContext.titleTypeface()
            tvSearchChapter.setTextColor(if (isCurrent) rowContext.accentColor else rowContext.secondaryTextColor)
            tvSearchResult.setTextColor(rowContext.primaryTextColor)
            tvSearchResult.text = item.highlightedSnippet(rowContext.accentColor, AppConfig.isEInkMode)
            root.isSelected = isCurrent
        }
    }

    override fun registerListener(holder: ItemViewHolder, binding: ItemSearchListBinding) {
        holder.itemView.setOnClickListener {
            val index = holder.bindingAdapterPosition
            if (index >= 0) getItem(index)?.let { callback.openSearchResult(it, index) }
        }
    }

    interface Callback {
        fun openSearchResult(searchResult: SearchResult, index: Int)
        fun durChapterIndex(): Int
    }
}
