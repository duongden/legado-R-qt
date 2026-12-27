package io.legado.app.ui.main.explore

import android.content.Context
import androidx.annotation.StringRes
import io.legado.app.R
import io.legado.app.help.config.AppConfig
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog

internal enum class DiscoveryBookLayout(val value: Int, @get:StringRes val label: Int) {
    List(1, R.string.discovery_page_layout_list),
    Waterfall(2, R.string.discovery_page_layout_waterfall),
    Grid(3, R.string.discovery_page_layout_grid),
    NoCover(4, R.string.book_list_no_cover);

    companion object {
        fun current() = entries.firstOrNull { it.value == AppConfig.discoveryPageLayout } ?: List

        fun showPicker(context: Context, onChanged: () -> Unit) {
            context.showComposeChoiceListDialog(
                title = context.getString(R.string.discovery_page_layout),
                labels = entries.map { context.getString(it.label) },
                selectedIndex = current().ordinal,
                negativeText = context.getString(R.string.cancel),
                bottomSheet = true,
                onSelected = { index ->
                    val layout = entries.getOrNull(index) ?: return@showComposeChoiceListDialog
                    if (layout != current()) {
                        AppConfig.discoveryPageLayout = layout.value
                        onChanged()
                    }
                }
            )
        }
    }
}
