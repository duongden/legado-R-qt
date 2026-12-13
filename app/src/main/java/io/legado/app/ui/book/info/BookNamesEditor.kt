package io.legado.app.ui.book.info

import android.text.InputType
import android.widget.EditText
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.data.entities.Book
import io.legado.app.help.book.isLocalTxt
import io.legado.app.help.book.isOnLineTxt
import io.legado.app.model.BookNamesImport
import io.legado.app.model.BookNamesStore
import io.legado.app.model.ReadBook
import io.legado.app.utils.TranslateUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class BookNamesEditor(private val activity: ComponentActivity) {
    private var pendingBook: String? = null
    private val picker = activity.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val id = pendingBook
        pendingBook = null
        if (uri != null && id != null) activity.lifecycleScope.launch {
            guarded {
                val (parsed, preview) = withContext(Dispatchers.IO) {
                    val parsed = checkNotNull(activity.contentResolver.openInputStream(uri)).use(BookNamesImport::read)
                    parsed to BookNamesImport.preview(BookNamesStore.snapshot(id).names, parsed)
                }
                if (parsed.entries.isEmpty()) { toast(R.string.book_names_error); return@guarded }
                AlertDialog.Builder(activity)
                    .setTitle(R.string.book_names_import)
                    .setMessage(activity.getString(R.string.book_names_summary, preview.added, preview.existing,
                        preview.invalid, preview.repeated))
                    .setPositiveButton(R.string.book_names_merge) { _, _ -> saveImport(id, parsed, BookNamesImport.Action.KEEP_EXISTING) }
                    .setNeutralButton(R.string.book_names_options) { _, _ -> importOptions(id, parsed) }
                    .setNegativeButton(android.R.string.cancel, null)
                    .show()
            }
        }
    }

    fun show(book: Book) {
        if (!(book.isLocalTxt || book.isOnLineTxt)) return
        val id = BookNamesStore.id(book)
        activity.lifecycleScope.launch {
            guarded {
                val snapshot = withContext(Dispatchers.IO) { BookNamesStore.snapshot(id) }
                val field = EditText(activity).apply {
                    inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                    setSingleLine(false)
                    maxLines = 14
                    hint = "林凡=Lâm Phàm"
                    setText(BookNamesImport.asText(snapshot.names))
                }
                val dialog = AlertDialog.Builder(activity)
                    .setTitle(R.string.book_names_title)
                    .setView(field)
                    .setPositiveButton(android.R.string.ok, null)
                    .setNeutralButton(R.string.book_names_import) { _, _ ->
                        pendingBook = id
                        picker.launch(arrayOf("text/plain", "text/*", "application/octet-stream"))
                    }
                    .setNegativeButton(android.R.string.cancel, null)
                    .create()
                dialog.setOnShowListener {
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        activity.lifecycleScope.launch {
                            guarded {
                                val input = field.text.toString()
                                val parsed = withContext(Dispatchers.Default) { BookNamesImport.parse(input) }
                                if (parsed.invalid != 0) { field.setError(activity.getString(R.string.book_names_error)); return@guarded }
                                if (snapshot.names.isNotEmpty() && parsed.entries.isEmpty()) {
                                    AlertDialog.Builder(activity).setMessage(R.string.book_names_confirm)
                                        .setPositiveButton(android.R.string.ok) { _, _ ->
                                            write(id) { BookNamesStore.save(id, emptyMap()) }
                                            dialog.dismiss()
                                        }.setNegativeButton(android.R.string.cancel, null).show()
                                } else {
                                    write(id) { BookNamesStore.save(id, parsed.entries) }
                                    dialog.dismiss()
                                }
                            }
                        }
                    }
                }
                dialog.show()
            }
        }
    }

    private fun importOptions(id: String, parsed: BookNamesImport.Parsed) {
        val options = arrayOf(activity.getString(R.string.book_names_update), activity.getString(R.string.book_names_replace))
        AlertDialog.Builder(activity).setTitle(R.string.book_names_options).setItems(options) { _, action ->
            if (action == 0) saveImport(id, parsed, BookNamesImport.Action.UPDATE)
            else AlertDialog.Builder(activity).setMessage(R.string.book_names_confirm)
                .setPositiveButton(android.R.string.ok) { _, _ -> saveImport(id, parsed, BookNamesImport.Action.REPLACE) }
                .setNegativeButton(android.R.string.cancel, null).show()
        }.show()
    }

    private fun saveImport(id: String, parsed: BookNamesImport.Parsed, action: BookNamesImport.Action) =
        write(id) { BookNamesStore.apply(id, parsed, action) }

    private fun write(id: String, store: () -> Unit) = activity.lifecycleScope.launch {
        guarded {
            withContext(Dispatchers.IO) { store() }
            val current = ReadBook.book
            if (current != null && BookNamesStore.id(current) == id && TranslateUtils.isTranslateEnabled()) {
                ReadBook.clearTextChapter()
                ReadBook.reloadCurrentContent("Book names", keepPosition = true)
            }
            toast(R.string.book_names_saved)
        }
    }

    private suspend fun guarded(block: suspend () -> Unit) {
        try { block() }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { toast(R.string.book_names_error) }
    }

    private fun toast(message: Int) = Toast.makeText(activity, message, Toast.LENGTH_SHORT).show()
}
