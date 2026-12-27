package io.legado.app.ui.widget.compose

import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.R

class ComposeChoiceListDialog : ComposeDialogFragment() {

    private var onSelected: ((Int) -> Unit)? = null
    private val bottomSheet get() = arguments?.getBoolean(ARG_BOTTOM_SHEET) == true

    override val dialogGravity get() = if (bottomSheet) Gravity.BOTTOM else Gravity.CENTER
    override val dialogTheme get() = if (bottomSheet) R.style.Theme_Legado_ComposeDialog_Bottom else super.dialogTheme
    override val dialogWindowAnimations get() = if (bottomSheet) R.style.AnimDialogBottom else super.dialogWindowAnimations

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val args = arguments ?: Bundle()
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                LaunchedEffect(onSelected == null) {
                    if (onSelected == null) {
                        dismissAllowingStateLoss()
                    }
                }
                val style = rememberAppDialogStyle()
                val labels = remember {
                    args.getStringArrayList(ARG_LABELS)?.toList().orEmpty()
                }
                val descriptions = remember {
                    args.getStringArrayList(ARG_DESCRIPTIONS)?.toList().orEmpty()
                }
                val iconNames = remember {
                    args.getStringArrayList(ARG_ICON_NAMES)?.toList().orEmpty()
                }
                val sectionTitles = remember {
                    args.getStringArrayList(ARG_SECTION_TITLES).orEmpty()
                }
                val selectedIndex = args.getInt(ARG_SELECTED_INDEX)
                val negativeText = args.getString(ARG_NEGATIVE_TEXT)
                    .orEmpty()
                    .ifBlank { stringResource(R.string.cancel) }
                val title = args.getString(ARG_TITLE).orEmpty()
                val body: @Composable () -> Unit = {
                    val palette = style.toMiuixPalette()
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        itemsIndexed(labels) { index, label ->
                            sectionTitles.getOrNull(index)?.takeIf { it.isNotBlank() }?.let {
                                Text(
                                    text = it,
                                    color = style.secondaryText,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .padding(start = 12.dp, top = 12.dp, bottom = 8.dp)
                                        .semantics { heading() }
                                )
                            }
                            LegadoMiuixChoiceRow(
                                text = label,
                                selected = selectedIndex == index,
                                showSelectedMark = selectedIndex >= 0,
                                palette = palette,
                                onClick = {
                                    dismissAllowingStateLoss()
                                    onSelected?.invoke(index)
                                },
                                description = descriptions.getOrNull(index),
                                minHeight = if (sectionTitles.isEmpty()) 42.dp else 48.dp,
                                textAlign = if (bottomSheet || sectionTitles.isNotEmpty()) TextAlign.Start else TextAlign.Center,
                                flat = bottomSheet,
                                leadingIconName = iconNames.getOrNull(index)?.takeIf { it.isNotBlank() }
                            )
                        }
                    }
                }
                val actions: @Composable () -> Unit = {
                    LegadoMiuixActionButton(
                        text = negativeText,
                        palette = style.toMiuixPalette(),
                        onClick = { dismissAllowingStateLoss() },
                        cornerRadius = style.actionRadius
                    )
                }
                if (bottomSheet) {
                    val insets = WindowInsets.safeDrawing.union(WindowInsets.mandatorySystemGestures)
                        .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
                    Surface(
                        modifier = Modifier.fillMaxWidth()
                            .heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.55f).dp),
                        shape = RoundedCornerShape(topStart = style.panelRadius, topEnd = style.panelRadius),
                        color = style.surface
                    ) {
                        Column(
                            Modifier.fillMaxWidth().windowInsetsPadding(insets).padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = translatedUiText(title),
                                color = style.primaryText,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.fillMaxWidth().semantics { heading() }
                            )
                            args.getString(ARG_MESSAGE)?.takeIf { it.isNotBlank() }?.let {
                                Text(translatedUiText(it), color = style.secondaryText, fontSize = 13.sp)
                            }
                            Column(Modifier.weight(1f, fill = false)) { body() }
                            actions()
                        }
                    }
                } else {
                    AppDialogFrame(
                        title = title,
                        message = args.getString(ARG_MESSAGE),
                        scrollContent = false,
                        content = body,
                        actions = actions
                    )
                }
            }
        }
    }

    companion object {
        fun create(
            title: String,
            labels: List<String>,
            selectedIndex: Int = -1,
            message: String? = null,
            descriptions: List<String> = emptyList(),
            iconNames: List<String> = emptyList(),
            negativeText: String,
            sectionTitles: Map<Int, String> = emptyMap(),
            bottomSheet: Boolean = false,
            onSelected: (Int) -> Unit
        ): ComposeChoiceListDialog {
            val safeLabels = labels.toList()
            val safeDescriptions = List(safeLabels.size) { index ->
                descriptions.getOrNull(index).orEmpty()
            }
            val safeIconNames = List(safeLabels.size) { index ->
                iconNames.getOrNull(index).orEmpty()
            }
            return ComposeChoiceListDialog().apply {
                arguments = Bundle().apply {
                    putString(ARG_TITLE, title)
                    putStringArrayList(ARG_LABELS, ArrayList(safeLabels))
                    putInt(ARG_SELECTED_INDEX, selectedIndex)
                    putString(ARG_MESSAGE, message)
                    putStringArrayList(ARG_DESCRIPTIONS, ArrayList(safeDescriptions))
                    putStringArrayList(ARG_ICON_NAMES, ArrayList(safeIconNames))
                    if (sectionTitles.isNotEmpty()) {
                        putStringArrayList(
                            ARG_SECTION_TITLES,
                            ArrayList(safeLabels.indices.map { sectionTitles[it].orEmpty() })
                        )
                    }
                    putString(ARG_NEGATIVE_TEXT, negativeText)
                    putBoolean(ARG_BOTTOM_SHEET, bottomSheet)
                }
                this.onSelected = onSelected
            }
        }

        private const val ARG_BOTTOM_SHEET = "bottomSheet"
        private const val ARG_TITLE = "title"
        private const val ARG_LABELS = "labels"
        private const val ARG_SELECTED_INDEX = "selectedIndex"
        private const val ARG_MESSAGE = "message"
        private const val ARG_DESCRIPTIONS = "descriptions"
        private const val ARG_ICON_NAMES = "iconNames"
        private const val ARG_SECTION_TITLES = "sectionTitles"
        private const val ARG_NEGATIVE_TEXT = "negativeText"
    }
}
