package io.legado.app.ui.config

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.R
import io.legado.app.help.config.BookInfoAccentPreset
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import io.legado.app.ui.widget.compose.translatedUiString

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BookInfoManageScreen(
    accent: BookInfoAccentPreset,
    onAccentChanged: (BookInfoAccentPreset) -> Unit
) {
    val colors = rememberAppManagementPalette().settings
    Column(
        Modifier.fillMaxSize().background(colors.page).verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(translatedUiString(R.string.book_info_accent_title), color = colors.primaryText,
            fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BookInfoAccentPreset.entries.forEach { preset ->
                FilterChip(
                    selected = accent == preset,
                    onClick = { onAccentChanged(preset) },
                    label = { Text(translatedUiString(preset.label)) }
                )
            }
        }
        Text(translatedUiString(R.string.book_info_accent_hint), color = colors.secondaryText, fontSize = 12.sp)
    }
}
