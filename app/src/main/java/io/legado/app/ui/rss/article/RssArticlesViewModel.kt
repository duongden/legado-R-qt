package io.legado.app.ui.rss.article

import android.app.Application
import android.os.Bundle
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.asFlow
import androidx.lifecycle.viewModelScope
import io.legado.app.base.BaseViewModel
import io.legado.app.help.coroutine.Coroutine
import io.legado.app.constant.AppLog
import io.legado.app.data.appDb
import io.legado.app.data.entities.RssArticle
import io.legado.app.data.entities.RssSource
import io.legado.app.help.webView.WebViewPool
import io.legado.app.model.rss.Rss
import io.legado.app.utils.stackTraceStr
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine


class RssArticlesViewModel(application: Application) : BaseViewModel(application) {
    val loadFinallyLiveData = MutableLiveData<Boolean>()
    val loadErrorLiveData = MutableLiveData<String>()
    var isLoading = true
    var order = System.currentTimeMillis()
    private var nextPageUrl: String? = null
    private var loadJob: Coroutine<Pair<MutableList<RssArticle>, String?>>? = null
    private val searchArticles = MutableLiveData<List<RssArticle>>(emptyList())
    private var searchRequest = 0L
    var needsSearchRefresh = true
        private set
    var sortName: String = ""
    var sortUrl: String = ""
    var searchKey: String? = null
    var page = 1

    fun init(bundle: Bundle?) {
        bundle?.let {
            sortName = it.getString("sortName") ?: ""
            sortUrl = it.getString("sortUrl") ?: ""
            searchKey = it.getString("searchKey")
            if (searchKey != null && loadJob == null) isLoading = false
        }
    }

    fun loadArticles(rssSource: RssSource) {
        if (searchKey != null) {
            loadSearchPage(rssSource, refresh = true)
            return
        }
        isLoading = true
        page = 1
        order = System.currentTimeMillis()
        loadJob?.cancel()
        loadJob = Rss.getArticles(
            viewModelScope,
            sortName,
            sortUrl,
            rssSource,
            page,
            searchKey,
            webViewPoolScope = WebViewPool.Scope.RSS
        ).onSuccess(IO) {
            nextPageUrl = it.second
            val articles = it.first
            articles.forEach { rssArticle ->
                rssArticle.order = order--
            }
            appDb.rssArticleDao.insert(*articles.toTypedArray())
            if (!rssSource.ruleNextPage.isNullOrEmpty()) {
                appDb.rssArticleDao.clearOld(rssSource.sourceUrl, sortName, order)
            }
            val hasMore = articles.isNotEmpty() && !rssSource.ruleNextPage.isNullOrEmpty()
            loadFinallyLiveData.postValue(hasMore)
            isLoading = false
        }.onError {
            loadFinallyLiveData.postValue(false)
            AppLog.put("rss获取内容失败", it)
            loadErrorLiveData.postValue(it.stackTraceStr)
        }
    }

    fun loadMore(rssSource: RssSource) {
        if (searchKey != null) {
            loadSearchPage(rssSource, refresh = needsSearchRefresh)
            return
        }
        isLoading = true
        page++
        val pageUrl = nextPageUrl
        if (pageUrl.isNullOrEmpty()) {
            loadFinallyLiveData.postValue(false)
            return
        }
        loadJob?.cancel()
        loadJob = Rss.getArticles(
            viewModelScope,
            sortName,
            pageUrl,
            rssSource,
            page,
            searchKey,
            webViewPoolScope = WebViewPool.Scope.RSS
        ).onSuccess(IO) {
            nextPageUrl = it.second
            loadMoreSuccess(it.first)
            isLoading = false
        }.onError {
            loadFinallyLiveData.postValue(false)
            AppLog.put("rss获取内容失败", it)
            loadErrorLiveData.postValue(it.stackTraceStr)
        }
    }

    private fun loadMoreSuccess(articles: MutableList<RssArticle>) {
        if (articles.isEmpty()) {
            loadFinallyLiveData.postValue(false)
            return
        }
        val firstArticle = articles.first()
        val dbFirstArticle = appDb.rssArticleDao.get(firstArticle.origin, firstArticle.link, firstArticle.sort)
        val lastArticle = articles.last()
        val dbLastArticle = appDb.rssArticleDao.get(lastArticle.origin, lastArticle.link, firstArticle.sort)
        if (dbFirstArticle != null && dbLastArticle != null) {
            loadFinallyLiveData.postValue(false)
        } else {
            articles.forEach {
                it.order = order--
            }
            appDb.rssArticleDao.append(*articles.toTypedArray())
        }
    }

    fun cancelLoading() {
        searchRequest++
        loadJob?.cancel()
        loadJob = null
        isLoading = false
    }

    fun articles(origin: String): Flow<List<RssArticle>> {
        if (searchKey == null) return appDb.rssArticleDao.flowByOriginSort(origin, sortName)
        return searchArticles.asFlow()
            .combine(appDb.invalidationTracker.createFlow("rssReadRecords")) { items, _ ->
                val readLinks = items.map { it.link }.chunked(900)
                    .flatMap(appDb.rssReadRecordDao::getReadLinks).toHashSet()
                items.map { it.copy(read = it.link in readLinks) }
            }
    }

    private fun loadSearchPage(source: RssSource, refresh: Boolean) {
        val keyword = searchKey ?: return
        val url = if (refresh) sortUrl else nextPageUrl?.takeIf { it.isNotBlank() }
        if (url.isNullOrBlank()) {
            loadFinallyLiveData.value = false
            return
        }
        val request = ++searchRequest
        val requestedPage = if (refresh) 1 else page + 1
        loadJob?.cancel()
        if (refresh) needsSearchRefresh = true
        isLoading = true
        loadJob = Rss.getArticles(
            viewModelScope, sortName, url, source, requestedPage, keyword,
            webViewPoolScope = WebViewPool.Scope.RSS
        ).onSuccess { (results, nextUrl) ->
            if (request != searchRequest) return@onSuccess
            val previous = if (refresh) emptyList() else searchArticles.value.orEmpty()
            val merged = (previous + results).distinct()
            needsSearchRefresh = false
            nextPageUrl = nextUrl?.takeIf { merged.size > previous.size && it.isNotBlank() }
            page = requestedPage
            isLoading = false
            searchArticles.value = merged
            loadFinallyLiveData.value = nextPageUrl != null
        }.onError {
            if (request != searchRequest) return@onError
            isLoading = false
            loadFinallyLiveData.value = false
            loadErrorLiveData.value = it.stackTraceStr
        }
    }

    fun clearSearchResults() {
        if (searchKey == null) return
        cancelLoading()
        page = 1
        needsSearchRefresh = false
        nextPageUrl = null
        searchArticles.value = emptyList()
        loadFinallyLiveData.value = false
    }

    override fun onCleared() {
        cancelLoading()
        WebViewPool.destroyScope(WebViewPool.Scope.RSS)
        super.onCleared()
    }

}
