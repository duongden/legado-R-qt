package io.legado.app.ui.main.my

import io.legado.app.ui.main.mainBottomBarContentPadding
import io.legado.app.ui.widget.compose.translatedUiText

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import io.legado.app.R
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.ui.widget.compose.AppSettingPalette
import io.legado.app.ui.widget.compose.AppSettingSectionTitle
import io.legado.app.ui.widget.compose.LegadoMiuixPalette
import io.legado.app.ui.widget.compose.LegadoMiuixSwitch
import io.legado.app.ui.widget.compose.appSettingRowDecoration
import io.legado.app.ui.widget.compose.rememberAppSettingPalette

internal enum class MySettingsRowKind {
    Action,
    ThemeMode,
    WebService,
    AutoTaskService
}

internal data class MySettingsThemeOption(
    val value: String,
    val label: String,
    val summary: String = ""
)

internal data class MySettingsSubSearchItem(
    val ownerKey: String,
    val title: String,
    val summary: String,
    val key: String,
    val ownerConfigTag: String
) {
    val searchText: String = settingsSearchText(title, summary, key)
}

internal data class MySettingsRowModel(
    val key: String,
    val title: String,
    val summary: String? = null,
    val kind: MySettingsRowKind = MySettingsRowKind.Action,
    val danger: Boolean = false
)

internal data class MySettingsSectionModel(
    val title: String,
    val rows: List<MySettingsRowModel>
)

internal data class MyWebServiceUiState(
    val checked: Boolean,
    val summary: String
)

private data class VisibleSection(
    val title: String,
    val rows: List<VisibleRow>
)

private data class VisibleRow(
    val row: MySettingsRowModel,
    val summary: String,
    val searchTarget: MySettingsSubSearchItem?
)

private val SettingsHorizontalPadding = 12.dp

@Composable
internal fun MySettingsScreen(
    sections: List<MySettingsSectionModel>,
    subSearchItems: List<MySettingsSubSearchItem>,
    searchQuery: String,
    themeModeLabel: String,
    webServiceState: MyWebServiceUiState,
    autoTaskServiceState: MyWebServiceUiState,
    onThemeModeClick: () -> Unit,
    onWebServiceCheckedChange: (Boolean) -> Unit,
    onWebServiceClick: () -> Unit,
    onAutoTaskServiceCheckedChange: (Boolean) -> Unit,
    onAutoTaskServiceClick: () -> Unit,
    onRowClick: (String, MySettingsSubSearchItem?) -> Unit
) {
    val colors = rememberAppSettingPalette()
    val panelRadiusPx = colors.panelRadiusPx
    val listState = rememberLazyListState()
    LaunchedEffect(searchQuery) {
        if (searchQuery.isNotBlank()) listState.scrollToItem(0)
    }
    val visibleSections = buildVisibleSections(
        sections = sections,
        subSearchItems = subSearchItems,
        searchQuery = searchQuery,
        webServiceState = webServiceState,
        autoTaskServiceState = autoTaskServiceState,
        themeModeLabel = themeModeLabel,
    )

    CompositionLocalProvider(
        LocalTextStyle provides LocalTextStyle.current.copy(fontFamily = colors.bodyFontFamily)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.page)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = 8.dp,
                    bottom = mainBottomBarContentPadding() + 12.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(visibleSections, key = { it.title }) { section ->
                    SettingsSection(
                        section = section,
                        colors = colors,
                        panelRadiusPx = panelRadiusPx,
                        themeModeLabel = themeModeLabel,
                        webServiceState = webServiceState,
                        autoTaskServiceState = autoTaskServiceState,
                        onThemeModeClick = onThemeModeClick,
                        onWebServiceCheckedChange = onWebServiceCheckedChange,
                        onWebServiceClick = onWebServiceClick,
                        onAutoTaskServiceCheckedChange = onAutoTaskServiceCheckedChange,
                        onAutoTaskServiceClick = onAutoTaskServiceClick,
                        onRowClick = onRowClick
                    )
                }
                if (visibleSections.isEmpty()) {
                    item("empty") {
                        Text(
                            text = stringResource(R.string.settings_no_results),
                            color = colors.secondaryText,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(horizontal = 28.dp, vertical = 16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSection(
    section: VisibleSection,
    colors: AppSettingPalette,
    panelRadiusPx: Float,
    themeModeLabel: String,
    webServiceState: MyWebServiceUiState,
    autoTaskServiceState: MyWebServiceUiState,
    onThemeModeClick: () -> Unit,
    onWebServiceCheckedChange: (Boolean) -> Unit,
    onWebServiceClick: () -> Unit,
    onAutoTaskServiceCheckedChange: (Boolean) -> Unit,
    onAutoTaskServiceClick: () -> Unit,
    onRowClick: (String, MySettingsSubSearchItem?) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SettingsHorizontalPadding)
    ) {
        AppSettingSectionTitle(title = section.title, palette = colors)
        section.rows.forEachIndexed { index, item ->
            val isLastRowInSection = index == section.rows.lastIndex
            val showDivider = !isLastRowInSection
            when (item.row.kind) {
                MySettingsRowKind.ThemeMode -> SettingsActionRow(
                    item = item,
                    valueLabel = themeModeLabel,
                    colors = colors,
                    panelRadiusPx = panelRadiusPx,
                    showDivider = showDivider,
                    onClick = onThemeModeClick
                )

                MySettingsRowKind.WebService -> ServiceSwitchRow(
                    item = item,
                    state = webServiceState,
                    colors = colors,
                    panelRadiusPx = panelRadiusPx,
                    showDivider = showDivider,
                    onCheckedChange = onWebServiceCheckedChange,
                    onClick = onWebServiceClick
                )

                MySettingsRowKind.AutoTaskService -> ServiceSwitchRow(
                    item = item,
                    state = autoTaskServiceState,
                    colors = colors,
                    panelRadiusPx = panelRadiusPx,
                    showDivider = showDivider,
                    onCheckedChange = onAutoTaskServiceCheckedChange,
                    onClick = onAutoTaskServiceClick
                )

                MySettingsRowKind.Action -> SettingsActionRow(
                    item = item,
                    colors = colors,
                    panelRadiusPx = panelRadiusPx,
                    showDivider = showDivider,
                    onClick = { onRowClick(item.row.key, item.searchTarget) }
                )
            }
        }
    }
}

@Composable
private fun SettingsActionRow(
    item: VisibleRow,
    colors: AppSettingPalette,
    panelRadiusPx: Float,
    showDivider: Boolean,
    valueLabel: String? = null,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val textColor = if (item.row.danger) colors.danger else colors.primaryText
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .appSettingRowDecoration(
                pressed = pressed,
                pressedColor = colors.rowPressed,
                dividerColor = colors.divider,
                showDivider = showDivider,
                radiusPx = panelRadiusPx,
                isFirst = true,
                isLast = true,
                danger = item.row.danger,
                dangerColor = colors.danger
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = translatedUiText(item.row.title),
                color = textColor,
                fontSize = 16.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            if (item.summary.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = translatedUiText(item.summary),
                    color = colors.secondaryText,
                    fontSize = 14.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        valueLabel?.let {
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = translatedUiText(it),
                color = colors.secondaryText,
                fontSize = 13.sp,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(0.7f)
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            painter = painterResource(R.drawable.ic_arrow_right),
            contentDescription = null,
            tint = colors.secondaryText,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun ServiceSwitchRow(
    item: VisibleRow,
    state: MyWebServiceUiState,
    colors: AppSettingPalette,
    panelRadiusPx: Float,
    showDivider: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .appSettingRowDecoration(
                pressed = pressed,
                pressedColor = colors.rowPressed,
                dividerColor = colors.divider,
                showDivider = showDivider,
                radiusPx = panelRadiusPx,
                isFirst = true,
                isLast = true
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = translatedUiText(item.row.title),
                color = colors.primaryText,
                fontSize = 16.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = translatedUiText(state.summary),
                color = colors.secondaryText,
                fontSize = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        LegadoMiuixSwitch(
            checked = state.checked,
            onCheckedChange = onCheckedChange,
            palette = colors.toMiuixPalette()
        )
    }
}

private fun buildVisibleSections(
    sections: List<MySettingsSectionModel>,
    subSearchItems: List<MySettingsSubSearchItem>,
    searchQuery: String,
    webServiceState: MyWebServiceUiState,
    autoTaskServiceState: MyWebServiceUiState,
    themeModeLabel: String
): List<VisibleSection> {
    val search = SettingsSearch(searchQuery)
    val subItemsByOwner = if (search.isEmpty) emptyMap() else subSearchItems.groupBy { it.ownerKey }
    return sections.mapNotNull { section ->
        val rows = section.rows.flatMap { row ->
            if (search.isEmpty) return@flatMap listOf(VisibleRow(row, "", null))

            val summary = row.effectiveSummary(webServiceState, autoTaskServiceState, themeModeLabel)
            buildList {
                if (search.matches(settingsSearchText(row.title, summary, row.key))) {
                    add(VisibleRow(row, "", null))
                }
                subItemsByOwner[row.key].orEmpty()
                    .filter { search.matches(it.searchText) }
                    .forEach { item ->
                        add(VisibleRow(row.copy(title = item.title), row.title, item))
                    }
            }
        }
        rows.takeIf { it.isNotEmpty() }?.let { VisibleSection(section.title, it) }
    }
}

private fun MySettingsRowModel.effectiveSummary(
    webServiceState: MyWebServiceUiState,
    autoTaskServiceState: MyWebServiceUiState,
    themeModeLabel: String
): String {
    return when (kind) {
        MySettingsRowKind.ThemeMode -> themeModeLabel
        MySettingsRowKind.WebService -> webServiceState.summary
        MySettingsRowKind.AutoTaskService -> autoTaskServiceState.summary
        MySettingsRowKind.Action -> summary.orEmpty()
    }
}

private fun AppSettingPalette.toMiuixPalette(): LegadoMiuixPalette {
    return LegadoMiuixPalette(
        accent = accent,
        surface = Color(row),
        surfaceVariant = Color(row),
        primaryText = primaryText,
        secondaryText = secondaryText,
        danger = danger,
        onAccent = onAccent
    )
}
