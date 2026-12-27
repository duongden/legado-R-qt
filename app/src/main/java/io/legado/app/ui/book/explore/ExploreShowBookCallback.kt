package io.legado.app.ui.book.explore

import io.legado.app.data.entities.SearchBook

interface ExploreShowBookCallback {
    fun isInBookshelf(book: SearchBook): Boolean

    fun showBookInfo(book: SearchBook)
}
