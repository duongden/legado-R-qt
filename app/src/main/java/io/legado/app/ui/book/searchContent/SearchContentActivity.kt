package io.legado.app.ui.book.searchContent

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.Menu
import android.view.MenuItem
import android.view.ViewGroup
import androidx.activity.viewModels
import androidx.appcompat.widget.SearchView
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.constant.AppLog
import io.legado.app.constant.EventBus
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.databinding.ActivitySearchContentBinding
import io.legado.app.help.IntentData
import io.legado.app.help.book.BookHelp
import io.legado.app.help.book.isLocal
import io.legado.app.help.config.ThemeConfig
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.model.ReadBook
import io.legado.app.model.localBook.epubcore.facade.EpubCoreProvider
import io.legado.app.utils.getPrefString
import io.legado.app.utils.putPrefString
import io.legado.app.ui.widget.recycler.UpLinearLayoutManager
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.utils.applyNavigationBarMargin
import io.legado.app.utils.applyTint
import io.legado.app.utils.dpToPx
import io.legado.app.utils.observeEvent
import io.legado.app.utils.postEvent
import io.legado.app.utils.viewbindingdelegate.viewBinding
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Dispatchers.Main
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


class SearchContentActivity :
    VMBaseActivity<ActivitySearchContentBinding, SearchContentViewModel>(fullScreen = false, imageBg = false),
    SearchContentAdapter.Callback {

    override val binding by viewBinding(ActivitySearchContentBinding::inflate)
    override val viewModel by viewModels<SearchContentViewModel>()
    private val adapter by lazy { SearchContentAdapter(this, this) }
    private val mLayoutManager by lazy { UpLinearLayoutManager(this) }
    private val searchView: SearchView by lazy {
        binding.titleBar.findViewById(R.id.search_view)
    }
    private var searchOptions = ContentSearchOptions()
    private var durChapterIndex = 0
    private var searchJob: Job? = null
    private var searchGeneration = 0L
    private var initJob: Job? = null
    private var queuedQuery: String? = null
    private val directEpub by lazy { intent.getBooleanExtra("directEpub", false) }

    override fun initTheme() {
        // Retain the floating window attributes from the manifest theme.
    }

    override fun upBackgroundImage() {
        binding.root.setBackgroundColor(ThemeConfig.getFallbackBackgroundColor(this))
        binding.tvCurrentSearchInfo.setTextColor(secondaryTextColor)
        binding.searchMessage.setTextColor(secondaryTextColor)
        binding.ivSearchContentTop.setColorFilter(primaryTextColor)
        binding.ivSearchContentBottom.setColorFilter(primaryTextColor)
        binding.fbStop.setColorFilter(accentColor)
        binding.refreshProgressBar.secondColor = accentColor
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        window.setGravity(Gravity.BOTTOM)
        val metrics = resources.displayMetrics
        val availableHeight = resources.configuration.screenHeightDp * metrics.density
        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, (availableHeight * 0.78f).toInt())
        setFinishOnTouchOutside(true)
        searchOptions = ContentSearchOptions(
            ContentSearchScope.entries.firstOrNull { it.name == getPrefString("contentSearchScope") }
                ?: ContentSearchScope.ALL,
            ContentSearchDirection.entries.firstOrNull { it.name == getPrefString("contentSearchDirection") }
                ?: ContentSearchDirection.FORWARD
        )
        binding.llSearchBaseInfo.applyNavigationBarMargin(withInitialMargin = true)
        val searchResultList = IntentData.get<List<SearchResult>>(intent.getStringExtra("previousResults"))
        val position = intent.getIntExtra("searchResultIndex", 0)
        val noSearchResult = searchResultList == null
        initSearchView(noSearchResult)
        initRecyclerView()
        initView()
        showSearchCount()
        val bookUrl = intent.getStringExtra("bookUrl") ?: return
        val directBook = ReadBook.book?.takeIf { directEpub && it.bookUrl == bookUrl }?.copy()
        viewModel.initBook(bookUrl, directBook) {
            initSearchResultList(searchResultList, position)
            initBook(noSearchResult)
        }
    }

    override fun onCompatCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.content_search, menu)
        menu.findItem(R.id.menu_enable_replace)?.isVisible = !directEpub
        menu.add(0, MENU_SCOPE, 2, R.string.search_scope_title)
        menu.add(0, MENU_DIRECTION, 3, R.string.search_direction_title)
        return super.onCompatCreateOptionsMenu(menu)
    }

    override fun onMenuOpened(featureId: Int, menu: Menu): Boolean {
        menu.findItem(R.id.menu_enable_replace)?.isChecked = SearchContentViewModel.replaceEnabled
        menu.findItem(R.id.menu_enable_regex)?.isChecked = SearchContentViewModel.regexReplace
        return super.onMenuOpened(featureId, menu)
    }

    override fun onCompatOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            MENU_SCOPE -> chooseSearchOption(
                R.string.search_scope_title,
                listOf(R.string.search_scope_all, R.string.search_scope_current,
                    R.string.search_scope_forward, R.string.search_scope_backward),
                searchOptions.scope.ordinal
            ) { index ->
                searchOptions = searchOptions.copy(scope = ContentSearchScope.entries[index])
                putPrefString("contentSearchScope", searchOptions.scope.name)
            }
            MENU_DIRECTION -> chooseSearchOption(
                R.string.search_direction_title,
                listOf(R.string.search_direction_forward, R.string.search_direction_backward),
                searchOptions.direction.ordinal
            ) { index ->
                searchOptions = searchOptions.copy(direction = ContentSearchDirection.entries[index])
                putPrefString("contentSearchDirection", searchOptions.direction.name)
            }
            R.id.menu_enable_replace -> {
                SearchContentViewModel.replaceEnabled = !SearchContentViewModel.replaceEnabled
                item.isChecked = SearchContentViewModel.replaceEnabled
            }
            R.id.menu_enable_regex -> {
                SearchContentViewModel.regexReplace = !SearchContentViewModel.regexReplace
                item.isChecked = SearchContentViewModel.regexReplace
            }
            else -> return super.onCompatOptionsItemSelected(item)
        }
        return true
    }

    private fun chooseSearchOption(title: Int, labels: List<Int>, selected: Int, apply: (Int) -> Unit) {
        showComposeChoiceListDialog(
            title = getString(title),
            labels = labels.map(::getString),
            selectedIndex = selected,
            bottomSheet = true
        ) { index ->
            if (index != selected) {
                apply(index)
                val lastQuery = viewModel.lastQuery
                if (lastQuery.isNotEmpty() && searchView.query.toString().trim() == lastQuery) {
                    startContentSearch(lastQuery)
                }
            }
        }
    }

    private fun initSearchResultList(list: List<SearchResult>?, position: Int) {
        list ?: return
        viewModel.searchResultList.clear()
        viewModel.searchResultList.addAll(list)
        viewModel.searchResultCounts = list.size
        viewModel.lastQuery = list.firstOrNull()?.query.orEmpty()
        adapter.setItems(list)
        if (list.isNotEmpty()) binding.recyclerView.scrollToPosition(position.coerceIn(list.indices))
    }

    private fun initSearchView(requestFocus: Boolean) {
        searchView.applyTint(primaryTextColor)
        searchView.updateLayoutParams { height = 48.dpToPx() }
        searchView.isSubmitButtonEnabled = true
        searchView.queryHint = getString(R.string.search_content)
        if (requestFocus) searchView.isIconified = false
        searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String): Boolean {
                startContentSearch(query.trim())
                searchView.clearFocus()
                return true
            }

            override fun onQueryTextChange(newText: String): Boolean {
                return false
            }
        })
    }

    private fun initRecyclerView() {
        binding.recyclerView.layoutManager = mLayoutManager
        binding.recyclerView.adapter = adapter
    }

    private fun initView() {
        binding.ivSearchContentTop.setOnClickListener {
            mLayoutManager.scrollToPositionWithOffset(0, 0)
        }
        binding.ivSearchContentBottom.setOnClickListener {
            if (adapter.itemCount > 0) {
                mLayoutManager.scrollToPositionWithOffset(adapter.itemCount - 1, 0)
            }
        }
        binding.fbStop.setOnClickListener {
            searchJob?.cancel()
        }
    }

    private fun initBook(submit: Boolean) {
        showSearchCount()
        val book = viewModel.book ?: run {
            showSearchMessage(R.string.reader_search_failed)
            return
        }
        if (!book.isLocal) {
            initJob = lifecycleScope.launch {
                val names = withContext(IO) { BookHelp.getChapterFiles(book) }
                viewModel.cacheChapterNames.addAll(names)
            }
        }
        durChapterIndex = intent.getIntExtra("chapterIndex", book.durChapterIndex)
        val query = queuedQuery ?: intent.getStringExtra("searchWord")
        val shouldSubmit = submit || queuedQuery != null
        queuedQuery = null
        query?.let { searchView.setQuery(it, shouldSubmit) }
    }

    private fun showSearchCount() {
        val count = viewModel.searchResultCounts
        binding.tvCurrentSearchInfo.text = resources.getQuantityString(R.plurals.reader_search_matches, count, count)
        binding.ivSearchContentTop.isEnabled = count > 0
        binding.ivSearchContentBottom.isEnabled = count > 0
        binding.ivSearchContentTop.alpha = if (count > 0) 1f else 0.4f
        binding.ivSearchContentBottom.alpha = binding.ivSearchContentTop.alpha
    }

    private fun showSearchMessage(message: Int?) {
        binding.searchMessage.isVisible = message != null
        binding.searchMessage.text = message?.let(::getString)
    }

    override fun observeLiveBus() {
        observeEvent<Pair<Book, BookChapter>>(EventBus.SAVE_CONTENT) { (book, chapter) ->
            viewModel.book?.bookUrl?.let { bookUrl ->
                if (book.bookUrl == bookUrl) {
                    viewModel.cacheChapterNames.addAll(BookHelp.getChapterCacheFileNames(book, chapter))
                }
            }
        }
    }

    private fun startContentSearch(query: String) {
        if (query.isBlank()) return
        if (viewModel.book == null) {
            queuedQuery = query
            return
        }
        searchJob?.cancel()
        adapter.clearItems()
        viewModel.searchResultList.clear()
        viewModel.searchResultCounts = 0
        viewModel.lastQuery = query
        showSearchCount()
        val generation = ++searchGeneration
        val useRegex = SearchContentViewModel.regexReplace
        if (useRegex && runCatching { Regex(query) }.isFailure) {
            binding.fbStop.isVisible = false
            binding.refreshProgressBar.isAutoLoading = false
            showSearchMessage(R.string.reader_search_invalid_regex)
            return
        }
        showSearchMessage(null)
        binding.refreshProgressBar.isAutoLoading = true
        binding.fbStop.isVisible = true
        val options = searchOptions
        val currentChapter = durChapterIndex
        val useReplace = SearchContentViewModel.replaceEnabled
        searchJob = lifecycleScope.launch(IO) {
            try {
                initJob?.join()
                val book = viewModel.book ?: return@launch
                suspend fun searchChapters(chapters: List<BookChapter>, text: ((BookChapter) -> String)? = null) {
                    options.chapters(chapters, currentChapter).forEach { chapter ->
                        ensureActive()
                        if (!book.isLocal && BookHelp.getChapterCacheFileNames(book, chapter)
                                .none(viewModel.cacheChapterNames::contains)) return@forEach
                        val matches = if (text == null) {
                            viewModel.searchChapter(query, chapter, useReplace, useRegex)
                        } else {
                            viewModel.findMatches(query, chapter, text(chapter), useRegex, direct = true)
                        }
                        val found = matches.let {
                            if (options.direction == ContentSearchDirection.BACKWARD) it.reversed() else it
                        }
                        withContext(Main) {
                            ensureActive()
                            if (generation != searchGeneration || found.isEmpty()) return@withContext
                            viewModel.searchResultList.addAll(found)
                            viewModel.searchResultCounts += found.size
                            showSearchCount()
                            adapter.addItems(found)
                        }
                    }
                }
                if (directEpub) {
                    val chapters = EpubCoreProvider.getChapterList(book)
                    EpubCoreProvider.withDirectSearchText(book) { text -> searchChapters(chapters, text) }
                } else {
                    searchChapters(appDb.bookChapterDao.getChapterList(viewModel.bookUrl))
                }
                withContext(Main) {
                    if (generation == searchGeneration && viewModel.searchResultCounts == 0) {
                        showSearchMessage(
                            if (book.isLocal) R.string.reader_list_no_matches
                            else R.string.search_content_empty_cached
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLog.put("Content search failed\n${e.localizedMessage}", e)
                withContext(Main) {
                    if (generation == searchGeneration && viewModel.searchResultCounts == 0) {
                        showSearchMessage(R.string.reader_search_failed)
                    }
                }
            } finally {
                withContext(NonCancellable + Main) {
                    if (generation == searchGeneration) {
                        binding.fbStop.isVisible = false
                        binding.refreshProgressBar.isAutoLoading = false
                    }
                }
            }
        }
    }

    override fun openSearchResult(searchResult: SearchResult, index: Int) {
        searchJob?.cancel()
        postEvent(EventBus.SEARCH_RESULT, viewModel.searchResultList as List<SearchResult>)
        val searchData = Intent()
        val key = System.currentTimeMillis()
        IntentData.put("searchResult$key", searchResult)
        IntentData.put("searchResultList$key", viewModel.searchResultList)
        searchData.putExtra("key", key)
        searchData.putExtra("index", index)
        setResult(RESULT_OK, searchData)
        finish()
    }

    override fun durChapterIndex(): Int {
        return durChapterIndex
    }

}

private const val MENU_SCOPE = 0x5410
private const val MENU_DIRECTION = 0x5411
