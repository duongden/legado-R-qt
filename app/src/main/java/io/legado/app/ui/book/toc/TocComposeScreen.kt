package io.legado.app.ui.book.toc

import io.legado.app.ui.widget.compose.translatedText
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import io.legado.app.R
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.Bookmark
import io.legado.app.help.book.BookHelp
import io.legado.app.help.book.ContentProcessor
import io.legado.app.help.book.isAudio
import io.legado.app.help.book.isEpub
import io.legado.app.help.book.isLocal
import io.legado.app.help.book.isLocalTxt
import io.legado.app.help.book.simulatedTotalChapterNum
import io.legado.app.help.config.AppConfig
import io.legado.app.help.exoplayer.ExoPlayerHelper
import io.legado.app.model.localBook.epubcore.facade.EpubChapterMetadata
import io.legado.app.model.localBook.epubcore.facade.EpubCoreProvider
import io.legado.app.constant.AppLog
import kotlinx.coroutines.CancellationException
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.AppManagementMoreActionButton
import io.legado.app.ui.widget.compose.AppManagementPalette
import io.legado.app.ui.widget.compose.ComposeLazyListFastScroller
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import io.legado.app.ui.book.bookmark.BookmarkListRow
import io.legado.app.ui.book.read.config.ReaderSheetDefaults
import io.legado.app.ui.book.read.epub.EpubTocNavigationPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first

private enum class TocPage {
    Chapters,
    Bookmarks
}

private const val TOC_ROOT_VOLUME = "rootVolume"

@Composable
fun TocComposeScreen(
    bookUrl: String,
    contentRefreshTick: Int,
    cacheRefreshTick: Int,
    viewModel: TocViewModel,
    onBack: () -> Unit,
    onBookLoaded: (Book) -> Unit,
    onOpenChapter: (Book, List<BookChapter>, BookChapter) -> Unit,
    onEditBookmark: (Bookmark, Int) -> Unit,
    onShowTocRule: (Book?) -> Unit,
    onUpdateToc: (Book) -> Unit,
    onExportBookmark: () -> Unit,
    onExportBookmarkMd: () -> Unit,
    onShowLog: () -> Unit
) {
    LegadoComposeTheme {
        val context = LocalContext.current
        var selectedPage by rememberSaveable(bookUrl) { mutableStateOf(TocPage.Chapters) }
        var chapterQuery by rememberSaveable(bookUrl) { mutableStateOf("") }
        var bookmarkQuery by rememberSaveable(bookUrl) { mutableStateOf("") }
        var searchOpen by rememberSaveable(bookUrl) { mutableStateOf(false) }
        val searchQuery = if (selectedPage == TocPage.Chapters) chapterQuery else bookmarkQuery
        val keyboard = LocalSoftwareKeyboardController.current
        fun closeSearch() {
            keyboard?.hide()
            searchOpen = false
            chapterQuery = ""
            bookmarkQuery = ""
        }
        val closeSearchAction by rememberUpdatedState(::closeSearch)
        val activity = context as? AppCompatActivity
        DisposableEffect(activity, searchOpen) {
            val callback = object : OnBackPressedCallback(searchOpen) {
                override fun handleOnBackPressed() = closeSearchAction()
            }
            activity?.onBackPressedDispatcher?.addCallback(activity, callback)
            onDispose(callback::remove)
        }
        var refreshTick by remember { mutableIntStateOf(0) }
        // 字数仅是显示开关(值已在解析时入库到 chapter.wordCount)，用 Compose 状态即时切换，
        // 避免像替换/翻转那样触发整页 DB 重查 + 全量标题重建。
        var countWords by remember { mutableStateOf(AppConfig.tocCountWords) }
        var bookLoaded by remember { mutableStateOf(false) }
        var chaptersLoaded by remember { mutableStateOf(false) }
        var bookmarksLoaded by remember { mutableStateOf(false) }
        var chapterList by remember { mutableStateOf<List<BookChapter>>(emptyList()) }
        var visibleChapters by remember { mutableStateOf<List<BookChapter>>(emptyList()) }
        var bookmarks by remember { mutableStateOf<List<Bookmark>>(emptyList()) }
        var titleContext by remember { mutableStateOf<TocTitleContext?>(null) }
        var chapterTitleMap by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
        var cacheFileNames by remember { mutableStateOf<Set<String>?>(null) }
        var chapterCacheMap by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
        var collapsedVolumeIndexes by remember { mutableStateOf<Set<Int>>(emptySet()) }
        val chapterListState = rememberLazyListState()
        val bookmarkListState = rememberLazyListState()
        var positionedBookmarkQuery by rememberSaveable(bookUrl) { mutableStateOf<String?>(null) }
        val scope = rememberCoroutineScope()
        val hasVolumes by remember { derivedStateOf { chapterList.any { it.isVolume } } }
        val exportText = stringResource(R.string.export)
        val exportMdText = stringResource(R.string.export_md)
        val logText = stringResource(R.string.log)
        val chapterActionLabels = TocChapterActionLabels(
            txtTocRule = stringResource(R.string.txt_toc_rule),
            splitLongChapter = stringResource(R.string.split_long_chapter),
            reverseToc = stringResource(R.string.reverse_toc),
            useReplace = stringResource(R.string.use_replace),
            loadWordCount = stringResource(R.string.load_word_count),
            log = logText
        )

        val book by produceState<Book?>(initialValue = null, bookUrl, refreshTick, contentRefreshTick) {
            bookLoaded = false
            value = withContext(Dispatchers.IO) {
                bookUrl.takeIf { it.isNotBlank() }?.let { appDb.bookDao.getBook(it) }
            }
            bookLoaded = true
        }
        val tree = remember(chapterList) { TocChapterTree(chapterList) }
        val currentChapterIndex = book?.let { tree.logicalIndex(it.durChapterIndex) } ?: -1

        LaunchedEffect(book) {
            book?.let(onBookLoaded)
        }

        // Refresh display metadata for older persisted TOCs without replacing their reading indexes.
        val epubHierarchy by produceState<List<BookChapter>>(emptyList(), book, contentRefreshTick) {
            value = emptyList()
            val current = book
            if (current?.isEpub == true) {
                value = withContext(Dispatchers.IO) {
                    try {
                        EpubCoreProvider.getChapterList(current)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        AppLog.put("EPUB TOC hierarchy unavailable", error)
                        emptyList()
                    }
                }
            }
        }

        LaunchedEffect(book, refreshTick, contentRefreshTick) {
            val currentBook = book
            titleContext = if (currentBook == null) {
                null
            } else {
                withContext(Dispatchers.IO) {
                    TocTitleContext(
                        replaceRules = ContentProcessor.get(
                            currentBook.name,
                            currentBook.origin
                        ).getTitleReplaceRules(),
                        useReplace = AppConfig.tocUiUseReplace && currentBook.getUseReplaceRule(),
                        replaceBook = currentBook.toReplaceBook()
                    )
                }
            }
        }

        LaunchedEffect(book, chapterQuery, refreshTick, contentRefreshTick, epubHierarchy) {
            val currentBook = book ?: return@LaunchedEffect
            if (chapterQuery.isNotBlank()) {
                delay(180)
            }
            chaptersLoaded = false
            val end = currentBook.simulatedTotalChapterNum() - 1
            val chapters = withContext(Dispatchers.IO) {
                if (chapterQuery.isBlank() || currentBook.isEpub) {
                    appDb.bookChapterDao.getChapterList(currentBook.bookUrl, 0, end)
                } else {
                    appDb.bookChapterDao.search(currentBook.bookUrl, chapterQuery, 0, end)
                }
            }
            val displayChapters = withContext(Dispatchers.Default) {
                if (currentBook.isEpub) TocChapterTree.withHierarchy(chapters, epubHierarchy) else chapters
            }
            val (collapsedIndexes, nextVisibleChapters) = withContext(Dispatchers.Default) {
                val nextCollapsedIndexes = if (chapterQuery.isBlank()) {
                    collapsedVolumeIndexesFor(
                        chapters = displayChapters,
                        durChapterIndex = currentBook.durChapterIndex
                    )
                } else {
                    collapsedVolumeIndexes
                }
                nextCollapsedIndexes to visibleChapters(displayChapters, chapterQuery, nextCollapsedIndexes)
            }
            if (chapterQuery.isBlank()) {
                chapterList = displayChapters
                collapsedVolumeIndexes = collapsedIndexes
            } else if (currentBook.isEpub) {
                chapterList = displayChapters
            }
            visibleChapters = nextVisibleChapters
            chaptersLoaded = true
            if (
                selectedPage == TocPage.Chapters &&
                nextVisibleChapters.isNotEmpty() &&
                !chapterListState.isScrollInProgress
            ) {
                if (chapterQuery.isBlank()) {
                    chapterListState.revealChapter(
                        nextVisibleChapters,
                        TocChapterTree(displayChapters).logicalIndex(currentBook.durChapterIndex)
                    )
                } else {
                    chapterListState.scrollToItem(0)
                }
            }
        }

        LaunchedEffect(book, cacheRefreshTick) {
            val currentBook = book ?: return@LaunchedEffect
            cacheFileNames = null
            cacheFileNames = withContext(Dispatchers.IO) { BookHelp.getChapterFiles(currentBook) }
        }

        LaunchedEffect(book, visibleChapters, cacheFileNames, cacheRefreshTick) {
            val currentBook = book ?: return@LaunchedEffect
            val visibleSnapshot = visibleChapters
            val cacheSnapshot = cacheFileNames ?: return@LaunchedEffect
            if (visibleSnapshot.isEmpty()) {
                chapterCacheMap = emptyMap()
                return@LaunchedEffect
            }
            chapterCacheMap = withContext(Dispatchers.IO) {
                visibleSnapshot.associate { chapter ->
                    chapter.primaryStr() to isChapterCached(currentBook, chapter, cacheSnapshot)
                }
            }
        }

        LaunchedEffect(visibleChapters, titleContext) {
            val visibleSnapshot = visibleChapters
            val titleSnapshot = titleContext
            if (visibleSnapshot.isEmpty() || titleSnapshot == null) {
                chapterTitleMap = emptyMap()
                return@LaunchedEffect
            }
            chapterTitleMap = withContext(Dispatchers.Default) {
                visibleSnapshot.associate { chapter ->
                    chapter.primaryStr() to chapter.getDisplayTitle(
                        replaceRules = titleSnapshot.replaceRules,
                        useReplace = titleSnapshot.useReplace,
                        replaceBook = titleSnapshot.replaceBook
                    )
                }
            }
        }

        LaunchedEffect(book?.name, book?.author, bookmarkQuery, selectedPage) {
            if (selectedPage != TocPage.Bookmarks) return@LaunchedEffect
            val currentBook = book ?: return@LaunchedEffect
            if (bookmarkQuery.isNotBlank()) delay(180)
            bookmarksLoaded = false
            val dao = appDb.bookmarkDao
            val results = if (bookmarkQuery.isBlank()) {
                dao.flowByBook(currentBook.name, currentBook.author)
            } else {
                dao.flowSearch(currentBook.name, currentBook.author, bookmarkQuery)
            }
            results.collect { items ->
                bookmarks = items
                bookmarksLoaded = true
                if (positionedBookmarkQuery != bookmarkQuery && items.isNotEmpty()) {
                    val position = if (bookmarkQuery.isBlank()) {
                        items.indexOfLast { it.chapterIndex < currentBook.durChapterIndex }
                            .coerceAtLeast(0)
                    } else 0
                    bookmarkListState.scrollToItem(position)
                }
                positionedBookmarkQuery = bookmarkQuery
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            TocTopBar(
                selectedPage = selectedPage,
                searchOpen = searchOpen,
                searchQuery = searchQuery,
                onSearchQueryChange = {
                    if (selectedPage == TocPage.Chapters) chapterQuery = it else bookmarkQuery = it
                },
                onBack = onBack,
                onToggleSearch = { if (searchOpen) closeSearch() else searchOpen = true },
                onSelectPage = { selectedPage = it },
                chapterActions = {
                    buildChapterActions(
                        book = book,
                        labels = chapterActionLabels,
                        onShowTocRule = { onShowTocRule(book) },
                        onReverseToc = {
                            viewModel.reverseToc {
                                refreshTick++
                                (context as? android.app.Activity)?.setResult(
                                    android.app.Activity.RESULT_OK,
                                    android.content.Intent()
                                        .putExtra("index", it.durChapterIndex)
                                        .putExtra("chapterPos", 0)
                                )
                            }
                        },
                        onToggleUseReplace = { refreshTick++ },
                        onToggleWordCount = { countWords = AppConfig.tocCountWords },
                        onToggleSplitLongChapter = { targetBook ->
                            targetBook.setSplitLongChapter(!targetBook.getSplitLongChapter())
                            onUpdateToc(targetBook)
                            refreshTick++
                        },
                        onShowLog = onShowLog
                    )
                },
                bookmarkActions = {
                    listOf(
                        AppManagementMenuAction(text = exportText, onClick = onExportBookmark),
                        AppManagementMenuAction(text = exportMdText, onClick = onExportBookmarkMd),
                        AppManagementMenuAction(text = logText, onClick = onShowLog)
                    )
                }
            )

            Box(modifier = Modifier.weight(1f)) {
                when (selectedPage) {
                    TocPage.Chapters -> {
                        when {
                            visibleChapters.isNotEmpty() -> {
                                TocChapterList(
                                    book = book,
                                    currentChapterIndex = currentChapterIndex,
                                    chapters = visibleChapters,
                                    chapterTitleMap = chapterTitleMap,
                                    collapsedVolumeIndexes = collapsedVolumeIndexes,
                                    chapterCacheMap = chapterCacheMap,
                                    countWords = countWords,
                                    hasVolumes = hasVolumes,
                                    canToggle = chapterQuery.isBlank(),
                                    listState = chapterListState,
                                    onToggleVolume = { chapter ->
                                        if (!chapter.isVolume || chapterQuery.isNotBlank()) return@TocChapterList
                                        val nextCollapsedVolumeIndexes = if (chapter.index in collapsedVolumeIndexes) {
                                            collapsedVolumeIndexes - chapter.index
                                        } else {
                                            collapsedVolumeIndexes + chapter.index
                                        }
                                        collapsedVolumeIndexes = nextCollapsedVolumeIndexes
                                        scope.launch {
                                            visibleChapters = withContext(Dispatchers.Default) {
                                                visibleChapters(
                                                    chapterList,
                                                    chapterQuery,
                                                    nextCollapsedVolumeIndexes
                                                )
                                            }
                                        }
                                    },
                                    onOpenChapter = { chapter ->
                                        book?.let { onOpenChapter(it, chapterList, chapter) }
                                    }
                                )
                            }
                            bookLoaded && book == null -> TocEmptyState(text = stringResource(R.string.empty))
                            chaptersLoaded -> TocEmptyState(
                                text = stringResource(
                                    if (chapterQuery.isBlank()) R.string.chapter_list_empty
                                    else R.string.reader_list_no_matches
                                )
                            )
                            else -> TocLoadingState()
                        }
                    }

                    TocPage.Bookmarks -> {
                        when {
                            bookmarks.isNotEmpty() -> {
                                TocBookmarkList(
                                    bookmarks = bookmarks,
                                    listState = bookmarkListState,
                                    onClick = { bookmark ->
                                        (context as? android.app.Activity)?.run {
                                            setResult(
                                                android.app.Activity.RESULT_OK,
                                                android.content.Intent()
                                                    .putExtra("index", bookmark.chapterIndex)
                                                    .putExtra("chapterPos", bookmark.chapterPos)
                                                    .putExtra(TocActivityResult.EXTRA_FROM_BOOKMARK, true)
                                            )
                                            finish()
                                        }
                                    },
                                    onLongClick = onEditBookmark
                                )
                            }
                            bookLoaded && book == null -> TocEmptyState(text = stringResource(R.string.empty))
                            bookmarksLoaded -> TocEmptyState(
                                text = stringResource(
                                    if (bookmarkQuery.isBlank()) R.string.reader_no_bookmarks
                                    else R.string.reader_list_no_matches
                                )
                            )
                            else -> TocLoadingState()
                        }
                    }
                }
            }

            if (selectedPage == TocPage.Chapters && chapterList.isNotEmpty() && chapterQuery.isBlank()) {
                TocBottomBar(
                    book = book,
                    onCurrentClick = {
                        book?.let {
                            scope.launch {
                                val revealed = tree.reveal(it.durChapterIndex, collapsedVolumeIndexes)
                                collapsedVolumeIndexes = revealed
                                val rows = tree.visible("", revealed)
                                visibleChapters = rows
                                snapshotFlow { chapterListState.layoutInfo.totalItemsCount }
                                    .first { count -> count == rows.size }
                                chapterListState.revealChapter(rows, tree.logicalIndex(it.durChapterIndex))
                            }
                        }
                    },
                    onTopClick = {
                        scope.launch { chapterListState.scrollToItem(0) }
                    },
                    onBottomClick = {
                        scope.launch {
                            if (visibleChapters.isNotEmpty()) {
                                chapterListState.scrollToItem(visibleChapters.lastIndex)
                            }
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun TocEmptyState(text: String) {
    val palette = rememberAppManagementPalette()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = palette.settings.secondaryText,
            fontSize = 14.sp,
            fontFamily = palette.settings.bodyFontFamily
        )
    }
}

@Composable
private fun TocLoadingState() {
    val palette = rememberAppManagementPalette()
    val label = stringResource(R.string.loading)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            modifier = Modifier.size(24.dp).semantics { contentDescription = label },
            color = palette.settings.accent,
            strokeWidth = 2.dp
        )
    }
}

@Composable
private fun TocTopBar(
    selectedPage: TocPage,
    searchOpen: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onBack: () -> Unit,
    onToggleSearch: () -> Unit,
    onSelectPage: (TocPage) -> Unit,
    chapterActions: @Composable () -> List<AppManagementMenuAction>,
    bookmarkActions: @Composable () -> List<AppManagementMenuAction>
) {
    val palette = rememberAppManagementPalette()
    val moreActions = if (selectedPage == TocPage.Bookmarks) {
        bookmarkActions()
    } else {
        chapterActions()
    }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
        val stackTabs = maxWidth < 304.dp || LocalDensity.current.fontScale >= 1.25f
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TocIconButton(R.drawable.ic_arrow_back, stringResource(R.string.back), onBack)
                if (stackTabs) {
                    Spacer(Modifier.weight(1f))
                } else {
                    TocTabs(selectedPage, onSelectPage, Modifier.weight(1f))
                }
                TocIconButton(
                    iconRes = if (searchOpen) R.drawable.ic_close_x else R.drawable.ic_search,
                    contentDescription = stringResource(
                        if (searchOpen) R.string.reader_close_list_search else R.string.search
                    ),
                    onClick = onToggleSearch
                )
                AppManagementMoreActionButton(
                    actionsProvider = { moreActions },
                    modifier = Modifier.size(ReaderSheetDefaults.ActionHeight),
                    palette = palette,
                    contentDescription = stringResource(R.string.more_menu)
                )
            }
            if (stackTabs) TocTabs(selectedPage, onSelectPage, Modifier.fillMaxWidth())
            if (searchOpen) {
                Spacer(Modifier.height(4.dp))
                TocSearchField(searchQuery, onSearchQueryChange)
            }
        }
    }
}

@Composable
private fun TocSearchField(
    query: String,
    onQueryChange: (String) -> Unit
) {
    val palette = rememberAppManagementPalette()
    val label = stringResource(R.string.search)
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(focusRequester) {
        focusRequester.requestFocus()
        keyboard?.show()
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ReaderSheetDefaults.ActionHeight)
            .clip(RoundedCornerShape(palette.miuix.actionRadius ?: 12.dp))
            .background(Color(palette.settings.row))
            .padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_search),
            contentDescription = null,
            tint = palette.settings.secondaryText,
            modifier = Modifier.size(20.dp)
        )
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = TextStyle(
                color = palette.settings.primaryText,
                fontSize = 14.sp,
                fontFamily = palette.settings.bodyFontFamily
            ),
            cursorBrush = SolidColor(palette.settings.accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { keyboard?.hide() }),
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester)
                .semantics { contentDescription = label },
            decorationBox = { inner ->
                Box(Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
                    if (query.isEmpty()) {
                        Text(
                            text = label,
                            color = palette.settings.secondaryText,
                            fontSize = 14.sp,
                            fontFamily = palette.settings.bodyFontFamily
                        )
                    }
                    inner()
                }
            }
        )
        if (query.isNotEmpty()) {
            TocIconButton(
                iconRes = R.drawable.ic_close_x,
                contentDescription = stringResource(R.string.clear),
                onClick = { onQueryChange("") }
            )
        }
    }
}

@Composable
private fun TocTabs(
    selectedPage: TocPage,
    onSelectPage: (TocPage) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TocTabButton(
            text = stringResource(R.string.reader_toc_chapters),
            selected = selectedPage == TocPage.Chapters,
            onClick = { onSelectPage(TocPage.Chapters) },
            modifier = Modifier.weight(1f)
        )
        TocTabButton(
            text = stringResource(R.string.bookmark),
            selected = selectedPage == TocPage.Bookmarks,
            onClick = { onSelectPage(TocPage.Bookmarks) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun TocTabButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = rememberAppManagementPalette()
    Box(
        modifier = modifier
            .heightIn(min = ReaderSheetDefaults.ActionHeight)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
            color = if (selected) palette.settings.accent else palette.settings.secondaryText,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            fontFamily = palette.settings.bodyFontFamily,
            textAlign = TextAlign.Center
        )
        if (selected) {
            Box(
                Modifier.align(Alignment.BottomCenter)
                    .size(width = 24.dp, height = 2.dp)
                    .background(palette.settings.accent)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TocChapterList(
    book: Book?,
    currentChapterIndex: Int,
    chapters: List<BookChapter>,
    chapterTitleMap: Map<String, String>,
    collapsedVolumeIndexes: Set<Int>,
    chapterCacheMap: Map<String, Boolean>,
    countWords: Boolean,
    hasVolumes: Boolean,
    canToggle: Boolean,
    listState: LazyListState,
    onToggleVolume: (BookChapter) -> Unit,
    onOpenChapter: (BookChapter) -> Unit
) {
    val palette = rememberAppManagementPalette()
    val tree = remember(chapters) { TocChapterTree(chapters) }
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            // 卷仍作为 lazy item 发射，保持索引与 visibleChapters 一一对应，滚动定位逻辑无需改动。
            chapters.forEach { chapter ->
                val key = "${chapter.bookUrl}|${chapter.index}|${chapter.url}"
                val depth = if (tree.hierarchical) tree.depth(chapter) else if (hasVolumes && !chapter.isVolume) 1 else 0
                if (chapter.isVolume) {
                    val header: @Composable () -> Unit = {
                        val canOpenChapter = EpubTocNavigationPolicy.canOpenParent(
                            isEpub = book?.isEpub == true,
                            isVolume = chapter.isVolume,
                            chapterUrl = chapter.url
                        )
                        TocVolumeHeaderRow(
                            palette = palette,
                            title = chapterTitleMap[chapter.primaryStr()] ?: chapter.title,
                            isCurrent = chapter.index == currentChapterIndex,
                            collapsed = canToggle && collapsedVolumeIndexes.contains(chapter.index),
                            depth = depth,
                            canToggle = canToggle,
                            canOpen = canOpenChapter,
                            onClick = if (canOpenChapter) {
                                { onOpenChapter(chapter) }
                            } else {
                                { onToggleVolume(chapter) }
                            },
                            onToggle = if (canOpenChapter || book?.isEpub == true) {
                                { onToggleVolume(chapter) }
                            } else {
                                null
                            }
                        )
                    }
                    // Only root headings stick; nested headings remain in their actual tree position.
                    if (depth == 0) {
                        stickyHeader(key = key, contentType = TOC_ROOT_VOLUME) { header() }
                    } else {
                        item(key = key, contentType = "volume") { header() }
                    }
                } else {
                    item(key = key, contentType = "chapter") {
                        TocChapterRow(
                            palette = palette,
                            book = book,
                            chapter = chapter,
                            isCurrent = currentChapterIndex == chapter.index,
                            title = chapterTitleMap[chapter.primaryStr()] ?: chapter.title,
                            cached = chapterCacheMap[chapter.primaryStr()],
                            countWords = countWords,
                            depth = depth,
                            onClick = { onOpenChapter(chapter) }
                        )
                    }
                }
            }
        }
        ComposeLazyListFastScroller(
            state = listState,
            modifier = Modifier.align(Alignment.CenterEnd)
        )
    }
}

@Composable
private fun TocVolumeHeaderRow(
    palette: AppManagementPalette,
    title: String,
    isCurrent: Boolean,
    collapsed: Boolean,
    depth: Int,
    canToggle: Boolean,
    canOpen: Boolean,
    onClick: () -> Unit,
    onToggle: (() -> Unit)?
) {
    val occludingBackground = remember(palette.settings.page, palette.settings.row) {
        if (palette.settings.page.alpha < 0.98f) {
            Color(palette.settings.row)
        } else {
            palette.settings.page.copy(alpha = 1f)
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // 吸顶标题必须不透明，否则下方章节会从标题后透出；先铺不透明 page 底再叠强调色薄染。
            .zIndex(1f)
            .background(occludingBackground)
            .background(palette.settings.accent.copy(alpha = 0.08f))
            .clickable(enabled = canOpen || canToggle, onClick = onClick)
            .heightIn(min = ReaderSheetDefaults.ActionHeight)
            .padding(start = (16 + depth.coerceAtMost(4) * 12).dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .padding(end = 10.dp)
                .size(width = 3.dp, height = 16.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(palette.settings.accent)
        )
        Text(
            text = translatedText(title, io.legado.app.utils.TranslateUtils.Kind.TITLE),
            color = if (isCurrent) palette.settings.accent else palette.settings.primaryText,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = palette.settings.titleFontFamily,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(vertical = 10.dp)
        )
        if (isCurrent) {
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = stringResource(R.string.reader_current_chapter),
                tint = palette.settings.accent,
                modifier = Modifier.size(20.dp)
            )
        }
        if (onToggle == null) {
            Icon(
                painter = painterResource(
                    id = if (collapsed) R.drawable.ic_expand_more else R.drawable.ic_expand_less
                ),
                contentDescription = null,
                tint = palette.settings.secondaryText,
                modifier = Modifier.size(20.dp)
            )
        } else {
            IconButton(
                onClick = onToggle,
                enabled = canToggle,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    painter = painterResource(
                        id = if (collapsed) R.drawable.ic_expand_more else R.drawable.ic_expand_less
                    ),
                    contentDescription = stringResource(if (collapsed) R.string.expand else R.string.collapse),
                    tint = palette.settings.secondaryText,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun TocChapterRow(
    palette: AppManagementPalette,
    book: Book?,
    chapter: BookChapter,
    isCurrent: Boolean,
    title: String,
    cached: Boolean?,
    countWords: Boolean,
    depth: Int,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val rowBackground = when {
        isCurrent -> palette.settings.accent.copy(alpha = 0.14f)
        pressed -> Color(palette.settings.rowPressed)
        else -> Color.Transparent
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                role = Role.Button
            )
            .background(rowBackground)
            .heightIn(min = ReaderSheetDefaults.ActionHeight)
            .padding(start = (16 + depth.coerceAtMost(4) * 12).dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (chapter.isVip && !chapter.isPay) {
            Icon(
                painter = painterResource(id = R.drawable.ic_lock_outline),
                contentDescription = null,
                tint = palette.settings.secondaryText,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = translatedText(title, io.legado.app.utils.TranslateUtils.Kind.TITLE),
                color = if (isCurrent) palette.settings.accent else palette.settings.primaryText,
                fontSize = 14.sp,
                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                fontFamily = palette.settings.bodyFontFamily,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val meta = listOfNotNull(
                chapter.tag?.takeIf { it.isNotBlank() },
                chapter.wordCount?.takeIf { countWords && it.isNotBlank() }
            ).joinToString("  ")
            if (meta.isNotBlank()) {
                Text(
                    text = translatedText(meta, io.legado.app.utils.TranslateUtils.Kind.META),
                    color = palette.settings.secondaryText,
                    fontSize = 12.sp,
                    fontFamily = palette.settings.bodyFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
        }
        val cacheIcon = when {
            book?.isLocal != false -> null
            cached == true -> R.drawable.ic_download_line
            cached == false -> R.drawable.ic_outline_cloud_24
            else -> null
        }
        if (isCurrent) {
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = stringResource(R.string.reader_current_chapter),
                tint = palette.settings.accent,
                modifier = Modifier.size(20.dp)
            )
        }
        cacheIcon?.let {
            Icon(
                painter = painterResource(id = it),
                contentDescription = stringResource(
                    if (cached == true) R.string.theme_downloaded else R.string.reader_chapter_online
                ),
                tint = palette.settings.secondaryText,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun TocBookmarkList(
    bookmarks: List<Bookmark>,
    listState: LazyListState,
    onClick: (Bookmark) -> Unit,
    onLongClick: (Bookmark, Int) -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            itemsIndexed(
                items = bookmarks,
                key = { _, bookmark -> bookmark.time }
            ) { index, bookmark ->
                BookmarkListRow(
                    bookmark = bookmark,
                    onClick = { onClick(bookmark) },
                    onLongClick = { onLongClick(bookmark, index) }
                )
            }
        }
        ComposeLazyListFastScroller(
            state = listState,
            modifier = Modifier.align(Alignment.CenterEnd)
        )
    }
}

@Composable
private fun TocBottomBar(
    book: Book?,
    onCurrentClick: () -> Unit,
    onTopClick: () -> Unit,
    onBottomClick: () -> Unit
) {
    val palette = rememberAppManagementPalette()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (book != null) {
            Column(
                Modifier.weight(1f)
                    .heightIn(min = ReaderSheetDefaults.ActionHeight)
                    .clickable(role = Role.Button, onClick = onCurrentClick)
                    .padding(vertical = 6.dp),
                verticalArrangement = Arrangement.Center
            ) {
                val title = book.durChapterTitle.orEmpty()
                if (title.isNotBlank()) {
                    Text(
                        text = translatedText(title, io.legado.app.utils.TranslateUtils.Kind.TITLE),
                        color = palette.settings.primaryText,
                        fontSize = 13.sp,
                        fontFamily = palette.settings.bodyFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${book.durChapterIndex + 1} / ${book.simulatedTotalChapterNum()}",
                    color = palette.settings.secondaryText,
                    fontSize = 12.sp,
                    fontFamily = palette.settings.bodyFontFamily
                )
            }
        } else {
            Spacer(Modifier.weight(1f))
        }
        TocIconButton(R.drawable.ic_arrow_drop_up, stringResource(R.string.go_to_top), onTopClick)
        TocIconButton(R.drawable.ic_arrow_drop_down, stringResource(R.string.go_to_bottom), onBottomClick)
    }
}

@Composable
private fun TocIconButton(iconRes: Int, contentDescription: String, onClick: () -> Unit) {
    val palette = rememberAppManagementPalette()
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(ReaderSheetDefaults.ActionHeight)
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = palette.settings.primaryText,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun buildChapterActions(
    book: Book?,
    labels: TocChapterActionLabels,
    onShowTocRule: () -> Unit,
    onReverseToc: () -> Unit,
    onToggleUseReplace: () -> Unit,
    onToggleWordCount: () -> Unit,
    onToggleSplitLongChapter: (Book) -> Unit,
    onShowLog: () -> Unit
): List<AppManagementMenuAction> {
    val actions = arrayListOf<AppManagementMenuAction>()
    if (book?.isLocalTxt == true) {
        actions.add(AppManagementMenuAction(text = labels.txtTocRule, onClick = onShowTocRule))
        actions.add(
            AppManagementMenuAction(
                text = labels.splitLongChapter,
                checked = book.getSplitLongChapter(),
                onClick = { onToggleSplitLongChapter(book) }
            )
        )
    }
    actions.add(AppManagementMenuAction(text = labels.reverseToc, onClick = onReverseToc))
    actions.add(
        AppManagementMenuAction(
            text = labels.useReplace,
            checked = AppConfig.tocUiUseReplace,
            onClick = {
                AppConfig.tocUiUseReplace = !AppConfig.tocUiUseReplace
                onToggleUseReplace()
            }
        )
    )
    actions.add(
        AppManagementMenuAction(
            text = labels.loadWordCount,
            checked = AppConfig.tocCountWords,
            onClick = {
                AppConfig.tocCountWords = !AppConfig.tocCountWords
                onToggleWordCount()
            }
        )
    )
    actions.add(AppManagementMenuAction(text = labels.log, onClick = onShowLog))
    return actions
}

private data class TocChapterActionLabels(
    val txtTocRule: String,
    val splitLongChapter: String,
    val reverseToc: String,
    val useReplace: String,
    val loadWordCount: String,
    val log: String
)

private data class TocTitleContext(
    val replaceRules: List<io.legado.app.data.entities.ReplaceRule>,
    val useReplace: Boolean,
    val replaceBook: io.legado.app.data.entities.ReplaceBook?
)

private fun collapsedVolumeIndexesFor(
    chapters: List<BookChapter>,
    durChapterIndex: Int
): Set<Int> {
    return TocChapterTree(chapters).initiallyCollapsed(durChapterIndex)
}

private fun visibleChapters(
    chapters: List<BookChapter>,
    searchKey: String,
    collapsedVolumeIndexes: Set<Int>
): List<BookChapter> {
    return TocChapterTree(chapters).visible(searchKey, collapsedVolumeIndexes)
}

private suspend fun LazyListState.revealChapter(chapters: List<BookChapter>, chapterIndex: Int) {
    if (chapters.isEmpty()) return
    val index = visiblePositionOf(chapters, chapterIndex)
    scrollToItem(index)
    val layout = layoutInfo
    val target = layout.visibleItemsInfo.firstOrNull { it.index == index } ?: return
    val pinnedVolume = layout.visibleItemsInfo.firstOrNull {
        it.contentType == TOC_ROOT_VOLUME && it.index < index && it.offset <= layout.viewportStartOffset
    } ?: return
    val overlap = pinnedVolume.offset + pinnedVolume.size - target.offset
    if (overlap > 0) scrollBy(-overlap.toFloat())
}

private fun visiblePositionOf(chapters: List<BookChapter>, chapterIndex: Int): Int {
    val exact = chapters.indexOfFirst { it.index == chapterIndex }
    if (exact >= 0) return exact
    return chapters.indexOfLast { it.index < chapterIndex }.coerceAtLeast(0)
}

private fun isChapterCached(
    book: Book?,
    chapter: BookChapter,
    cacheFileNames: Set<String>
): Boolean {
    if (book == null) return false
    return book.isLocal ||
            chapter.isVolume ||
            if (book.isAudio) {
                ExoPlayerHelper.isMediaCached(chapter.resourceUrl)
            } else {
                BookHelp.getChapterCacheFileNames(book, chapter).any(cacheFileNames::contains)
            }
}
