package io.legado.app.ui.main.bookshelf

import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.data.appDb
import io.legado.app.data.dao.BookShelfDisplay
import io.legado.app.ui.widget.compose.AppDialogSize
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.utils.startActivityForBook
import kotlinx.coroutines.flow.map

class BookshelfGroupSearchDialog : ComposeDialogFragment() {
    override val dialogSize: AppDialogSize = AppDialogSize.Form
    override val dialogGravity: Int = Gravity.CENTER
    override val dialogWindowAnimations: Int = R.style.AnimDialogCenter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View {
        val groupId = requireArguments().getLong(ARG_GROUP)
        val books = appDb.bookDao.flowShelfByGroup(groupId).map<List<BookShelfDisplay>, List<BookShelfDisplay>?> { result ->
            result.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
        }
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val style = rememberAppDialogStyle()
                val loadedBooks by books.collectAsState(initial = null)
                var query by rememberSaveable { mutableStateOf("") }
                val matches = remember(loadedBooks, query) {
                    val terms = query.trim().split(Regex("\\s+")).filter(String::isNotEmpty)
                    loadedBooks.orEmpty().filter { book ->
                        terms.all { term ->
                            book.name.contains(term, ignoreCase = true) ||
                                book.author.contains(term, ignoreCase = true)
                        }
                    }
                }
                val actionColors = ButtonDefaults.textButtonColors(contentColor = style.accent)
                Surface(
                    color = style.surface,
                    contentColor = style.primaryText,
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            stringResource(R.string.bookshelf_search_current_group),
                            style = MaterialTheme.typography.titleLarge
                        )
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            label = { Text(stringResource(R.string.search_book_key)) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = style.primaryText,
                                unfocusedTextColor = style.primaryText,
                                focusedLabelColor = style.accent,
                                unfocusedLabelColor = style.secondaryText,
                                focusedBorderColor = style.accent,
                                unfocusedBorderColor = style.stroke,
                                cursorColor = style.accent
                            ),
                            trailingIcon = {
                                if (query.isNotEmpty()) {
                                    TextButton(onClick = { query = "" }, colors = actionColors) {
                                        Text(stringResource(R.string.clear))
                                    }
                                }
                            }
                        )
                        if (loadedBooks != null && matches.isEmpty()) {
                            Text(stringResource(R.string.bookshelf_group_search_empty), Modifier.padding(top = 16.dp))
                        }
                        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                            items(matches, key = { it.bookUrl }) { book ->
                                Column(
                                    Modifier.fillMaxWidth().clickable {
                                        startActivityForBook(book.toMinimalBook())
                                        dismiss()
                                    }.padding(vertical = 10.dp)
                                ) {
                                    Text(book.name, style = MaterialTheme.typography.titleMedium, maxLines = 2,
                                        overflow = TextOverflow.Ellipsis)
                                    if (book.author.isNotBlank()) {
                                        Text(book.author, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                        TextButton(onClick = { dismiss() }, colors = actionColors) {
                            Text(stringResource(android.R.string.cancel))
                        }
                    }
                }
            }
        }
    }

    companion object {
        private const val ARG_GROUP = "groupId"

        fun create(groupId: Long) = BookshelfGroupSearchDialog().apply {
            arguments = Bundle().apply { putLong(ARG_GROUP, groupId) }
        }
    }
}
