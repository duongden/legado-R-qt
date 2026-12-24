package io.legado.app.ui.association

import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.fragment.app.Fragment
import io.legado.app.R
import io.legado.app.ui.widget.compose.showComposeTextFormDialogWithChecks

internal class ImportSourceGroupOptions(
    private val preferences: SharedPreferences,
    private val groupKey: String,
    private val appendKey: String
) {
    var name: String? = preferences.getString(groupKey, null)?.takeIf { it.isNotBlank() }
        private set
    var append: Boolean = name != null && preferences.getBoolean(appendKey, false)
        private set
    var remember: Boolean = name != null
        private set

    fun update(group: String?, append: Boolean, remember: Boolean) {
        name = group?.trim()?.takeIf { it.isNotEmpty() }
        this.append = append
        this.remember = remember && name != null
        preferences.edit {
            if (this@ImportSourceGroupOptions.remember) {
                putString(groupKey, name)
                putBoolean(appendKey, append)
            } else {
                remove(groupKey)
                remove(appendKey)
            }
        }
    }
}

internal fun Fragment.showImportSourceGroupDialog(options: ImportSourceGroupOptions) {
    showComposeTextFormDialogWithChecks(
        title = getString(R.string.diy_edit_source_group),
        labels = listOf(getString(R.string.group_name)),
        initialValues = listOf(options.name.orEmpty()),
        checkboxLabels = listOf(
            getString(R.string.custom_group_summary),
            getString(R.string.remember_source_import_group)
        ),
        checkedIndices = buildSet {
            if (options.append) add(0)
            if (options.remember) add(1)
        },
        onPositive = { values, checked ->
            options.update(values.firstOrNull(), checked[0], checked[1])
        }
    )
}
