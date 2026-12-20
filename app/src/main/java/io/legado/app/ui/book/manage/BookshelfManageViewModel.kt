package io.legado.app.ui.book.manage

import android.app.Application
import androidx.lifecycle.MutableLiveData
import io.legado.app.R
import io.legado.app.base.BaseViewModel
import io.legado.app.constant.AppLog
import io.legado.app.constant.BookType
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookSource
import io.legado.app.help.book.BookHelp
import io.legado.app.help.book.isLocal
import io.legado.app.help.book.removeType
import io.legado.app.help.config.AppConfig
import io.legado.app.help.coroutine.Coroutine
import io.legado.app.model.localBook.LocalBook
import io.legado.app.model.webBook.WebBook
import io.legado.app.model.SourceCallBack
import io.legado.app.model.AutoTask
import io.legado.app.model.AutoTaskBookConfig
import io.legado.app.model.AutoTaskBookSettings
import io.legado.app.utils.FileUtils
import io.legado.app.utils.GSON
import io.legado.app.utils.stackTraceStr
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.writeToOutputStream
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File


class BookshelfManageViewModel(application: Application) : BaseViewModel(application) {
    var groupId: Long = -1L
    var groupName: String? = null
    val batchChangeSourceState = MutableLiveData<Boolean>()
    val batchChangeSourceProcessLiveData = MutableLiveData<String>()
    var batchChangeSourceCoroutine: Coroutine<Unit>? = null

    fun upCanUpdate(books: List<Book>, canUpdate: Boolean) {
        execute {
            val array = Array(books.size) {
                books[it].copy(canUpdate = canUpdate).apply {
                    if (!canUpdate) {
                        removeType(BookType.updateError)
                    }
                }
            }
            appDb.bookDao.update(*array)
        }
    }

    fun updateBook(vararg book: Book) {
        execute {
            appDb.bookDao.update(*book)
        }
    }

    fun deleteBook(books: List<Book>, deleteOriginal: Boolean = false) {
        execute {
            appDb.bookDao.delete(*books.toTypedArray())
            books.forEach {
                if (it.isLocal) {
                    LocalBook.deleteBook(it, deleteOriginal)
                } else {
                    val source = appDb.bookSourceDao.getBookSource(it.origin)
                    SourceCallBack.callBackBook(SourceCallBack.DEL_BOOK_SHELF, source, it)
                }
            }
            AutoTask.delete(*books.map { AutoTask.bookTaskId(it.bookUrl) }.toTypedArray())
        }
    }

    /** Resolves selected books off the main thread before opening the batch editor. */
    fun findAutoTaskBooks(books: List<Book>, onResult: (List<Book>) -> Unit) {
        val selected = books.toList()
        execute {
            eligibleAutoTaskBooks(selected)
        }.onSuccess { onResult(it) }.onError {
            context.toastOnUi(
                context.getString(
                    R.string.auto_task_failed,
                    it.localizedMessage ?: context.getString(R.string.error)
                )
            )
        }
    }

    /** Persists all selected book rules in one transaction and one scheduler refresh. */
    fun saveAutoTaskBooks(
        books: List<Book>,
        settings: AutoTaskBookSettings,
        onSaved: (Int) -> Unit
    ) {
        execute {
            val eligible = eligibleAutoTaskBooks(books)
            val rules = eligible.map { book ->
                AutoTaskBookConfig.buildRule(
                    book = book,
                    settings = settings,
                    name = context.getString(
                        R.string.auto_task_book_update_name,
                        book.name.ifBlank { book.bookUrl }
                    )
                )
            }
            AutoTask.upsert(rules)
            eligible.size
        }.onSuccess { onSaved(it) }.onError {
            context.toastOnUi(
                context.getString(
                    R.string.auto_task_failed,
                    it.localizedMessage ?: context.getString(R.string.error)
                )
            )
        }
    }

    fun saveAllUseBookSourceToFile(success: (file: File) -> Unit) {
        execute {
            val path = "${context.filesDir}/shareBookSource.json"
            FileUtils.delete(path)
            val file = FileUtils.createFileWithReplace(path)
            val sources = appDb.bookDao.getAllUseBookSource()
            file.outputStream().buffered().use {
                GSON.writeToOutputStream(it, sources)
            }
            file
        }.onSuccess {
            success.invoke(it)
        }.onError {
            context.toastOnUi(it.stackTraceStr)
        }
    }

    fun changeSource(books: List<Book>, source: BookSource) {
        batchChangeSourceCoroutine?.cancel()
        batchChangeSourceCoroutine = execute {
            BatchSourceChangeRunner.run(
                items = books.toList(),
                delayMillis = AppConfig.batchChangeSourceDelay * 1000L,
                shouldChange = { !it.isLocal && it.origin != source.bookSourceUrl },
                progress = { index, total -> batchChangeSourceProcessLiveData.postValue("$index / $total") },
                onError = { AppLog.put("换源失败", it, true) }
            ) { book ->
                val newBook = WebBook.preciseSearchAwait(source, book.name, book.author).getOrThrow()
                if (newBook.tocUrl.isEmpty()) WebBook.getBookInfoAwait(source, newBook)
                val toc = WebBook.getChapterListAwait(source, newBook).getOrThrow()
                check(toc.isNotEmpty()) { "Empty chapter list" }
                currentCoroutineContext().ensureActive()
                book.migrateTo(newBook, toc)
                newBook.removeType(BookType.updateError)
                appDb.runInTransaction {
                    appDb.bookDao.insert(newBook)
                    appDb.bookChapterDao.insert(*toc.toTypedArray())
                }
            }
        }.onStart {
            batchChangeSourceState.postValue(true)
        }.onFinally {
            batchChangeSourceState.postValue(false)
        }
    }

    fun clearCache(books: List<Book>) {
        execute {
            books.forEach {
                BookHelp.clearCache(it)
            }
        }.onSuccess {
            context.toastOnUi(R.string.clear_cache_success)
        }
    }

    private fun eligibleAutoTaskBooks(books: List<Book>): List<Book> {
        val sourceUrls = appDb.bookSourceDao.all
            .asSequence()
            .map { it.bookSourceUrl }
            .filter(String::isNotBlank)
            .toHashSet()
        return books.filter { book ->
            !book.isLocal &&
                book.bookUrl.isNotBlank() &&
                book.origin.isNotBlank() &&
                sourceUrls.contains(book.origin)
        }
    }

}
