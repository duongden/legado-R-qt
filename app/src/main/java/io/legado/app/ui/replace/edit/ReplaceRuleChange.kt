package io.legado.app.ui.replace.edit

import android.content.Intent
import android.view.View
import androidx.lifecycle.LifecycleCoroutineScope
import com.google.android.material.snackbar.Snackbar
import io.legado.app.R
import io.legado.app.constant.AppLog
import io.legado.app.data.appDb
import io.legado.app.data.entities.ReplaceRule
import io.legado.app.help.IntentData
import io.legado.app.utils.GSON
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class ReplaceRuleChange(val previous: ReplaceRule?, val saved: ReplaceRule) {
    fun result(): Intent = Intent().putExtra(KEY, IntentData.put(this))

    private fun restore(): Boolean {
        var restored = false
        appDb.runInTransaction {
            val dao = appDb.replaceRuleDao
            val current = dao.findById(saved.id) ?: return@runInTransaction
            // Equality of ReplaceRule checks only its ID. Preserve edits made since this save.
            if (GSON.toJson(current) != GSON.toJson(saved)) return@runInTransaction
            if (previous == null) dao.delete(current) else dao.update(previous)
            restored = true
        }
        return restored
    }

    companion object {
        private const val KEY = "replaceRuleChange"

        fun offerUndo(view: View, scope: LifecycleCoroutineScope, result: Intent?, onRestored: () -> Unit) {
            val change = IntentData.get<ReplaceRuleChange>(result?.getStringExtra(KEY)) ?: return
            Snackbar.make(view, R.string.reader_rule_saved, Snackbar.LENGTH_LONG)
                .setAction(R.string.reader_rule_undo_save) {
                    scope.launch {
                        try {
                            val restored = withContext(IO) { change.restore() }
                            if (restored) onRestored()
                            else view.context.toastOnUi(R.string.reader_rule_undo_stale)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            AppLog.put("Replace rule undo failed", e)
                            view.context.toastOnUi(R.string.error)
                        }
                    }
                }.show()
        }
    }
}
