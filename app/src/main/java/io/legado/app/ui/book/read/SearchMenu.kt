package io.legado.app.ui.book.read

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.PorterDuff
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.animation.Animation
import android.widget.FrameLayout
import androidx.core.view.doOnLayout
import androidx.core.view.isVisible
import androidx.core.widget.TextViewCompat
import io.legado.app.R
import io.legado.app.databinding.ViewSearchMenuBinding
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.Selector
import io.legado.app.lib.theme.UiCorner
import io.legado.app.lib.theme.applyUiBodyTypefaceDeep
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.bottomBackground
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.themeCardColorOrDefault
import io.legado.app.lib.theme.themeMutedColorOrDefault
import io.legado.app.lib.theme.uiTypeface
import io.legado.app.model.ReadBook
import io.legado.app.ui.book.searchContent.SearchResult
import io.legado.app.utils.ColorUtils
import io.legado.app.utils.activity
import io.legado.app.utils.invisible
import io.legado.app.utils.loadAnimation
import io.legado.app.utils.setOnApplyWindowInsetsListenerCompat
import io.legado.app.utils.visible

/**
 * 搜索界面菜单
 */
class SearchMenu @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    private val callBack: CallBack get() = activity as CallBack
    private val binding = ViewSearchMenuBinding.inflate(LayoutInflater.from(context), this, true)

    private val menuBottomIn: Animation = loadAnimation(context, R.anim.anim_readbook_bottom_in)
    private val menuBottomOut: Animation = loadAnimation(context, R.anim.anim_readbook_bottom_out)
    private val accentColor: Int = context.accentColor
    private val bgColor: Int = context.bottomBackground
    private val textColor: Int = context.primaryTextColor
    private var onMenuOutEnd: (() -> Unit)? = null
    private var isMenuOutAnimating = false

    private val searchResultList: MutableList<SearchResult> = mutableListOf()
    private var currentSearchResultIndex: Int = -1
    private var lastSearchResultIndex: Int = -1
    private val hasSearchResult: Boolean
        get() = searchResultList.isNotEmpty()
    val selectedSearchResult: SearchResult?
        get() = searchResultList.getOrNull(currentSearchResultIndex)
    val previousSearchResult: SearchResult?
        get() = searchResultList.getOrNull(lastSearchResultIndex)
    val bottomMenuVisible get() = isVisible && binding.llBottomMenu.isVisible

    init {
        binding.root.applyUiBodyTypefaceDeep(context.uiTypeface())
        initAnimation()
        initView()
        bindEvent()
        updateSearchInfo()
    }

    fun upSearchResultList(resultList: List<SearchResult>) {
        searchResultList.clear()
        searchResultList.addAll(resultList)
        updateSearchInfo()
    }

    private fun initView() = binding.run {
        val card = context.themeCardColorOrDefault()
        val panelBaseColor = ColorUtils.blendColors(bgColor, context.themeMutedColorOrDefault(), 0.88f)
        val buttonBackground = Selector.colorBuild()
            .setDefaultColor(card)
            .setPressedColor(ColorUtils.darkenColor(card))
            .create()
        val menuOpacity = (AppConfig.readMenuAlpha / 100f).coerceIn(0.35f, 1f)
        llBottomMenu.background = GradientDrawable().apply {
            cornerRadius = UiCorner.scaledDp(18f)
            setColor(ColorUtils.withAlpha(panelBaseColor, menuOpacity))
        }
        tvCurrentSearchInfo.setTextColor(textColor)
        for (button in listOf(fabLeft, fabRight)) {
            button.backgroundTintList = buttonBackground
            button.setColorFilter(accentColor, PorterDuff.Mode.SRC_IN)
        }
        for (action in listOf(llMainMenu, llSearchResults, llSearchExit)) {
            action.setTextColor(textColor)
            TextViewCompat.setCompoundDrawableTintList(action, ColorStateList.valueOf(textColor))
        }
        ivSearchContentUp.setColorFilter(accentColor, PorterDuff.Mode.SRC_IN)
        ivSearchContentDown.setColorFilter(accentColor, PorterDuff.Mode.SRC_IN)
        fun applySafePadding() {
            val safe = this@SearchMenu.readerViewportInsets()
            this@SearchMenu.setPadding(safe.left, safe.top, safe.right, safe.bottom)
        }
        setOnApplyWindowInsetsListenerCompat { _, insets ->
            applySafePadding()
            insets
        }
        doOnLayout { applySafePadding() }
    }


    fun runMenuIn() {
        callBack.onMenuShow()
        this.visible()
        binding.llBottomMenu.visible()
        binding.vwMenuBg.visible()
        binding.llBottomMenu.startAnimation(menuBottomIn)
    }

    fun runMenuOut(onMenuOutEnd: (() -> Unit)? = null) {
        if (isMenuOutAnimating || !isVisible) {
            return
        }
        this.onMenuOutEnd = onMenuOutEnd
        callBack.onMenuHide()
        binding.llBottomMenu.startAnimation(menuBottomOut)
    }

    fun updateSearchInfo() {
        val count = searchResultList.size
        val title = selectedSearchResult?.chapterTitle ?: ReadBook.curTextChapter?.title.orEmpty()
        binding.tvCurrentSearchInfo.text = if (title.isBlank()) {
            resources.getQuantityString(R.plurals.reader_search_matches, count, count)
        } else {
            context.getString(R.string.search_content_result_and_chapter, count, title)
        }
        binding.ivSearchContentUp.isEnabled = count > 0
        binding.ivSearchContentDown.isEnabled = count > 0
    }

    fun updateSearchResultIndex(updateIndex: Int) {
        lastSearchResultIndex = currentSearchResultIndex
        currentSearchResultIndex = if (searchResultList.isEmpty()) -1
        else updateIndex.coerceIn(searchResultList.indices)
        updateSearchInfo()
    }

    private fun moveToResult(delta: Int) {
        if (!hasSearchResult) return
        updateSearchResultIndex(currentSearchResultIndex + delta)
        selectedSearchResult?.let { callBack.navigateToSearch(it, currentSearchResultIndex) }
    }

    private fun bindEvent() = binding.run {
        //搜索结果
        llSearchResults.setOnClickListener {
            runMenuOut {
                callBack.openSearchActivity(selectedSearchResult?.query)
            }
        }

        //主菜单
        llMainMenu.setOnClickListener {
            runMenuOut {
                callBack.cancelSelect()
                callBack.showMenuBar()
                this@SearchMenu.invisible()
            }
        }

        //退出
        llSearchExit.setOnClickListener {
            runMenuOut {
                callBack.exitSearchMenu()
            }
        }

        fabLeft.setOnClickListener { moveToResult(-1) }
        ivSearchContentUp.setOnClickListener { moveToResult(-1) }
        ivSearchContentDown.setOnClickListener { moveToResult(1) }
        fabRight.setOnClickListener { moveToResult(1) }
    }

    private fun initAnimation() {
        //显示菜单
        menuBottomIn.setAnimationListener(object : Animation.AnimationListener {
            override fun onAnimationStart(animation: Animation) {
                callBack.upSystemUiVisibility()
                binding.fabLeft.visible(hasSearchResult)
                binding.fabRight.visible(hasSearchResult)
            }

            @SuppressLint("RtlHardcoded")
            override fun onAnimationEnd(animation: Animation) {
                binding.vwMenuBg.setOnClickListener { runMenuOut() }
                callBack.upSystemUiVisibility()
            }

            override fun onAnimationRepeat(animation: Animation) = Unit
        })

        //隐藏菜单
        menuBottomOut.setAnimationListener(object : Animation.AnimationListener {
            override fun onAnimationStart(animation: Animation) {
                isMenuOutAnimating = true
                binding.vwMenuBg.setOnClickListener(null)
            }

            override fun onAnimationEnd(animation: Animation) {
                isMenuOutAnimating = false
                binding.llBottomMenu.invisible()
                binding.vwMenuBg.invisible()
                this@SearchMenu.invisible()
                binding.vwMenuBg.setOnClickListener { runMenuOut() }

                callBack.onMenuHidden()
                onMenuOutEnd?.invoke()
                callBack.upSystemUiVisibility()
            }

            override fun onAnimationRepeat(animation: Animation) = Unit
        })
    }

    interface CallBack {
        var isShowingSearchResult: Boolean
        fun openSearchActivity(searchWord: String?)
        fun showSearchSetting()
        fun upSystemUiVisibility()
        fun exitSearchMenu()
        fun showMenuBar()
        fun navigateToSearch(searchResult: SearchResult, index: Int)
        fun onMenuShow()
        fun onMenuHide()
        /** Called after the exit animation has made the complete menu invisible. */
        fun onMenuHidden() = Unit
        fun cancelSelect()
    }

}
