package io.legado.app.ui.main.my

import io.legado.app.utils.uiString
import android.content.SharedPreferences
import androidx.activity.OnBackPressedCallback
import androidx.core.view.isVisible
import android.content.res.XmlResourceParser
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.appcompat.widget.SearchView
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import io.legado.app.utils.TranslateUtils
import io.legado.app.utils.UiTranslation
import io.legado.app.R
import io.legado.app.base.BaseFragment
import io.legado.app.constant.EventBus
import io.legado.app.constant.PreferKey
import io.legado.app.databinding.FragmentMyConfigBinding
import io.legado.app.lib.theme.TopBarSearchStyle
import io.legado.app.lib.theme.applyUiBodyTypefaceDeep
import io.legado.app.lib.theme.uiTypeface
import io.legado.app.model.AutoTask
import io.legado.app.service.WebService
import io.legado.app.ui.about.AboutActivity
import io.legado.app.ui.about.ReadRecordActivity
import io.legado.app.ui.book.bookmark.AllBookmarkActivity
import io.legado.app.ui.book.cache.CacheManageActivity
import io.legado.app.ui.book.source.manage.BookSourceActivity
import io.legado.app.ui.book.toc.rule.TxtTocRuleActivity
import io.legado.app.ui.config.ConfigActivity
import io.legado.app.ui.config.ConfigTag
import io.legado.app.ui.config.AppearanceKitActivity
import io.legado.app.ui.config.RelaySettingsActivity
import io.legado.app.ui.dict.rule.DictRuleActivity
import io.legado.app.ui.file.FileManageActivity
import io.legado.app.ui.main.MainFragmentInterface
import io.legado.app.ui.autoTask.AutoTaskActivity
import io.legado.app.ui.replace.ReplaceRuleActivity
import io.legado.app.ui.rss.source.manage.RssSourceActivity
import io.legado.app.ui.widget.compose.ComposeActionListDialog
import io.legado.app.utils.defaultSharedPreferences
import io.legado.app.utils.hideSoftInput
import io.legado.app.utils.showSoftInput
import io.legado.app.utils.getPrefBoolean
import io.legado.app.utils.getPrefString
import io.legado.app.utils.observeEventSticky
import io.legado.app.utils.openUrl
import io.legado.app.utils.putPrefBoolean
import io.legado.app.utils.putPrefString
import io.legado.app.utils.sendToClip
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.showHelp
import io.legado.app.utils.startActivity
import io.legado.app.utils.viewbindingdelegate.viewBinding
import io.legado.app.utils.LogUtils
import org.xmlpull.v1.XmlPullParser

class MyFragment() : BaseFragment(R.layout.fragment_my_config),
    MainFragmentInterface,
    SharedPreferences.OnSharedPreferenceChangeListener {

    constructor(position: Int) : this() {
        arguments = Bundle().apply {
            putInt("position", position)
        }
    }

    override val position: Int? get() = arguments?.getInt("position")

    private val binding by viewBinding(FragmentMyConfigBinding::bind)
    private val settingsSearchView: SearchView
        get() = binding.root.findViewById(R.id.search_view)
    private val closeSearchOnBack = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = setSearchVisible(false)
    }
    private val searchQueryState = mutableStateOf("")
    private val themeModeState = mutableStateOf("0")
    private val webServiceState = mutableStateOf(
        MyWebServiceUiState(checked = false, summary = "")
    )
    private val autoTaskServiceState = mutableStateOf(
        MyWebServiceUiState(checked = false, summary = "")
    )
    private val sections by lazy(LazyThreadSafetyMode.NONE) { buildSections() }
    private val themeOptions by lazy(LazyThreadSafetyMode.NONE) { buildThemeOptions() }
    private val subSearchItems by lazy(LazyThreadSafetyMode.NONE) { buildSubSearchItems() }

    override fun onFragmentCreated(view: View, savedInstanceState: Bundle?) {
        setSupportToolbar(binding.titleBar.toolbar)
        viewLifecycleOwner.lifecycleScope.launch {
            TranslateUtils.updates.collect {
                binding.titleBar.title = if (UiTranslation.isEnabled())
                    UiTranslation.vietnameseString(R.string.my) else uiString(R.string.my)
            }
        }
        requireContext().putPrefBoolean(PreferKey.webService, WebService.isRun)
        initSearchView()
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, closeSearchOnBack)
        settingsSearchView.isVisible = savedInstanceState?.getBoolean("settingsSearchVisible") ?: false
        if (settingsSearchView.isVisible) {
            settingsSearchView.setQuery(savedInstanceState?.getString("settingsSearchQuery").orEmpty(), false)
        } else {
            applySearchQuery("")
        }
        applySearchBarStyle()
        installComposeContent()
        updateSettingsState()
    }

    override fun observeLiveBus() {
        observeEventSticky<String>(EventBus.WEB_SERVICE) {
            updateWebServiceState()
        }
        observeEventSticky<String>(EventBus.AUTO_TASK_SERVICE) {
            updateAutoTaskServiceState()
        }
    }

    override fun onResume() {
        super.onResume()
        closeSearchOnBack.isEnabled = settingsSearchView.isVisible
        requireContext().defaultSharedPreferences.registerOnSharedPreferenceChangeListener(this)
        updateSettingsState()
    }

    override fun onPause() {
        closeSearchOnBack.isEnabled = false
        requireContext().defaultSharedPreferences.unregisterOnSharedPreferenceChangeListener(this)
        super.onPause()
    }

    override fun onCompatCreateOptionsMenu(menu: Menu) {
        menuInflater.inflate(R.menu.main_my, menu)
    }

    override fun onCompatOptionsItemSelected(item: MenuItem) {
        if (item.itemId == R.id.menu_search) setSearchVisible(!settingsSearchView.isVisible)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        view?.findViewById<SearchView>(R.id.search_view)?.let { search ->
            outState.putBoolean("settingsSearchVisible", search.isVisible)
            outState.putString("settingsSearchQuery", search.query.toString())
        }
    }

    private fun setSearchVisible(visible: Boolean) {
        val search = settingsSearchView
        search.isVisible = visible
        closeSearchOnBack.isEnabled = visible
        if (visible) {
            search.findViewById<EditText>(androidx.appcompat.R.id.search_src_text)?.showSoftInput()
        } else {
            search.hideSoftInput()
            search.setQuery("", false)
            search.clearFocus()
        }
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
        when (key) {
            PreferKey.webService -> {
                if (requireContext().getPrefBoolean(PreferKey.webService)) {
                    WebService.start(requireContext())
                } else {
                    WebService.stop(requireContext())
                }
                updateWebServiceState()
            }

            PreferKey.themeMode -> {
                themeModeState.value = requireContext().getPrefString(PreferKey.themeMode, "0") ?: "0"
            }

            PreferKey.autoTaskService -> updateAutoTaskServiceState()

            "recordLog" -> LogUtils.upLevel()
        }
    }

    private fun installComposeContent() {
        binding.preFragment.removeAllViews()
        val composeView = ComposeView(requireContext()).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                MySettingsScreen(
                    sections = sections,
                    subSearchItems = subSearchItems,
                    searchQuery = searchQueryState.value,
                    themeModeLabel = currentThemeModeLabel(),
                    webServiceState = webServiceState.value,
                    autoTaskServiceState = autoTaskServiceState.value,
                    onThemeModeClick = ::showThemeModeActions,
                    onWebServiceCheckedChange = ::setWebServiceEnabled,
                    onWebServiceClick = ::handleWebServiceClick,
                    onAutoTaskServiceCheckedChange = ::setAutoTaskServiceEnabled,
                    onAutoTaskServiceClick = ::handleAutoTaskServiceClick,
                    onRowClick = ::handleRowClick
                )
            }
        }
        binding.preFragment.addView(composeView)
    }

    private fun initSearchView() {
        settingsSearchView.queryHint = uiString(R.string.settings_search)
        settingsSearchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                applySearchQuery(query)
                return true
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                applySearchQuery(newText)
                return true
            }
        })
        settingsSearchView.setOnCloseListener {
            applySearchQuery("")
            false
        }
    }

    private fun applySearchQuery(query: String?) {
        searchQueryState.value = query?.trim().orEmpty()
    }

    private fun applySearchBarStyle() {
        settingsSearchView.applyUiBodyTypefaceDeep(requireContext().uiTypeface())
        TopBarSearchStyle.apply(settingsSearchView)
    }

    private fun updateSettingsState() {
        themeModeState.value = requireContext().getPrefString(PreferKey.themeMode, "0") ?: "0"
        updateWebServiceState()
        updateAutoTaskServiceState()
    }

    private fun updateWebServiceState() {
        webServiceState.value = MyWebServiceUiState(
            checked = WebService.isRun,
            summary = if (WebService.isRun) {
                WebService.hostAddress
            } else {
                uiString(R.string.web_service_desc)
            }
        )
    }

    private fun updateAutoTaskServiceState() {
        val enabled = requireContext().getPrefBoolean(PreferKey.autoTaskService)
        autoTaskServiceState.value = MyWebServiceUiState(
            checked = enabled,
            summary = uiString(R.string.auto_task_service_desc)
        )
    }

    private fun setThemeMode(value: String) {
        requireContext().putPrefString(PreferKey.themeMode, value)
        themeModeState.value = value
    }

    private fun currentThemeModeLabel(): String {
        return themeOptions.firstOrNull { it.value == themeModeState.value }?.label
            ?: themeOptions.firstOrNull()?.label
            ?: uiString(R.string.theme_mode)
    }

    private fun showThemeModeActions() {
        showDialogFragment(
            ComposeActionListDialog.create(
                title = uiString(R.string.theme_mode),
                labels = themeOptions.map { option ->
                    if (option.value == themeModeState.value) {
                        "${option.label}  ✓"
                    } else {
                        option.label
                    }
                },
                negativeText = uiString(R.string.cancel),
                onSelected = { index ->
                    themeOptions.getOrNull(index)?.value?.let(::setThemeMode)
                }
            )
        )
    }

    private fun setWebServiceEnabled(enabled: Boolean) {
        requireContext().putPrefBoolean(PreferKey.webService, enabled)
        if (enabled) {
            WebService.start(requireContext())
        } else {
            WebService.stop(requireContext())
        }
        updateWebServiceState()
    }

    private fun handleWebServiceClick() {
        if (WebService.isRun) {
            showWebServiceActions()
        } else {
            setWebServiceEnabled(true)
        }
    }

    private fun setAutoTaskServiceEnabled(enabled: Boolean) {
        requireContext().putPrefBoolean(PreferKey.autoTaskService, enabled)
        if (enabled) {
            AutoTask.start(requireContext())
        } else {
            AutoTask.stop(requireContext())
        }
        updateAutoTaskServiceState()
    }

    private fun handleAutoTaskServiceClick() {
        setAutoTaskServiceEnabled(!requireContext().getPrefBoolean(PreferKey.autoTaskService))
    }

    private fun showWebServiceActions() {
        val url = WebService.hostAddress.takeIf { WebService.isRun } ?: return
        showDialogFragment(
            ComposeActionListDialog.create(
                title = uiString(R.string.web_service),
                labels = listOf(
                    uiString(R.string.copy_text),
                    uiString(R.string.open_in_browser)
                ),
                descriptions = listOf(url, url),
                negativeText = uiString(R.string.cancel),
                onSelected = { index ->
                    when (index) {
                        0 -> requireContext().sendToClip(url)
                        1 -> requireContext().openUrl(url)
                    }
                }
            )
        )
    }

    private fun handleRowClick(key: String, searchTarget: MySettingsSubSearchItem?) {
        if (searchTarget != null) {
            startActivity<ConfigActivity> {
                putExtra("configTag", searchTarget.ownerConfigTag)
                putExtra("targetKey", searchTarget.key)
            }
            return
        }
        when (key) {
            "bookSourceManage" -> startActivity<BookSourceActivity>()
            "rssSourceManage" -> startActivity<RssSourceActivity>()
            "replaceManage" -> startActivity<ReplaceRuleActivity>()
            "dictRuleManage" -> startActivity<DictRuleActivity>()
            "txtTocRuleManage" -> startActivity<TxtTocRuleActivity>()
            "autoTaskManage" -> startActivity<AutoTaskActivity>()
            "bookmark" -> startActivity<AllBookmarkActivity>()
            "setting" -> startActivity<ConfigActivity> {
                putExtra("configTag", ConfigTag.OTHER_CONFIG)
            }

            "web_dav_setting" -> startActivity<ConfigActivity> {
                putExtra("configTag", ConfigTag.BACKUP_CONFIG)
            }

            "publicWebRelay" -> startActivity<RelaySettingsActivity>()

            "cacheManage" -> startActivity<CacheManageActivity>()
            "theme_setting" -> startActivity<ConfigActivity> {
                putExtra("configTag", ConfigTag.THEME_CONFIG)
            }

            "appearanceKit" -> startActivity<AppearanceKitActivity>()

            "ai_setting" -> startActivity<ConfigActivity> {
                putExtra("configTag", ConfigTag.AI_CONFIG)
            }

            "fileManage" -> startActivity<FileManageActivity>()
            "readRecord" -> startActivity<ReadRecordActivity>()
            "about" -> startActivity<AboutActivity>()
            "help" -> showHelp("appHelp")
            "exit" -> activity?.finish()
        }
    }

    private fun buildSections(): List<MySettingsSectionModel> = listOf(
        MySettingsSectionModel(
            title = "",
            rows = listOf(
                actionRow("theme_setting", R.string.settings_appearance, null),
                actionRow("setting", R.string.general_settings, null),
                MySettingsRowModel(
                    key = PreferKey.themeMode,
                    title = uiString(R.string.theme_mode),
                    summary = uiString(R.string.theme_mode_desc),
                    kind = MySettingsRowKind.ThemeMode
                ),
                actionRow("appearanceKit", R.string.appearance_kit_manage, null)
            )
        ),
        MySettingsSectionModel(
            title = uiString(R.string.settings_sources_rules),
            rows = listOf(
                actionRow("bookSourceManage", R.string.book_source_manage, R.string.book_source_manage_desc),
                actionRow("rssSourceManage", R.string.rss_source_manage, R.string.rss_source_manage_summary),
                actionRow("txtTocRuleManage", R.string.txt_toc_rule, R.string.config_txt_toc_rule),
                actionRow("replaceManage", R.string.replace_purify, R.string.replace_purify_desc),
                actionRow("dictRuleManage", R.string.dict_rule, R.string.config_dict_rule)
            )
        ),
        MySettingsSectionModel(
            title = uiString(R.string.settings_data_storage),
            rows = listOf(
                actionRow("web_dav_setting", R.string.backup_restore, R.string.web_dav_set_import_old),
                actionRow("cacheManage", R.string.cache_manage_title, R.string.cache_manage_summary),
                actionRow("fileManage", R.string.file_manage, R.string.file_manage_summary),
                actionRow("bookmark", R.string.bookmark, R.string.all_bookmark),
                actionRow("readRecord", R.string.read_record, R.string.read_record_summary)
            )
        ),
        MySettingsSectionModel(
            title = uiString(R.string.settings_tools_connections),
            rows = listOf(
                actionRow("publicWebRelay", R.string.public_web_relay, R.string.public_web_relay_summary),
                MySettingsRowModel(
                    key = PreferKey.webService,
                    title = uiString(R.string.web_service),
                    summary = uiString(R.string.web_service_desc),
                    kind = MySettingsRowKind.WebService
                ),
                MySettingsRowModel(
                    key = PreferKey.autoTaskService,
                    title = uiString(R.string.auto_task_service),
                    summary = uiString(R.string.auto_task_service_desc),
                    kind = MySettingsRowKind.AutoTaskService
                ),
                actionRow("autoTaskManage", R.string.auto_task_manage, R.string.auto_task_manage_desc),
                actionRow("ai_setting", R.string.ai_setting, R.string.ai_setting_summary)
            )
        ),
        MySettingsSectionModel(
            title = uiString(R.string.settings_info_help),
            rows = listOf(
                actionRow("about", R.string.about, null),
                actionRow("help", R.string.help, null),
                actionRow("exit", R.string.exit, null)
            )
        )
    )

    private fun actionRow(
        key: String,
        titleRes: Int,
        summaryRes: Int?,
        danger: Boolean = false
    ): MySettingsRowModel {
        return MySettingsRowModel(
            key = key,
            title = uiString(titleRes),
            summary = summaryRes?.let(::uiString),
            danger = danger
        )
    }

    private fun buildThemeOptions(): List<MySettingsThemeOption> {
        val labels = resources.getStringArray(R.array.theme_mode)
        val values = resources.getStringArray(R.array.theme_mode_v)
        return labels.mapIndexed { index, label ->
            MySettingsThemeOption(
                value = values.getOrElse(index) { index.toString() },
                label = label
            )
        }.ifEmpty {
            listOf(MySettingsThemeOption("0", uiString(R.string.theme_mode)))
        }
    }

    private fun buildSubSearchItems(): List<MySettingsSubSearchItem> {
        return listOf(
            Triple("theme_setting", R.xml.pref_config_theme, ConfigTag.THEME_CONFIG),
            Triple("theme_setting", R.xml.pref_config_cover, ConfigTag.COVER_CONFIG),
            Triple("theme_setting", R.xml.pref_config_welcome, ConfigTag.WELCOME_CONFIG),
            Triple("web_dav_setting", R.xml.pref_config_backup, ConfigTag.BACKUP_CONFIG),
            Triple("ai_setting", R.xml.pref_config_ai, ConfigTag.AI_CONFIG),
            Triple("setting", R.xml.pref_config_other, ConfigTag.OTHER_CONFIG),
            Triple("setting", R.xml.pref_config_network_dns, ConfigTag.NETWORK_DNS_CONFIG),
            Triple(
                "theme_setting",
                R.xml.pref_config_discovery_subscription,
                ConfigTag.DISCOVERY_SUBSCRIPTION_CONFIG
            )
        ).flatMap { (ownerKey, xmlRes, ownerConfigTag) ->
            buildPreferenceXmlSearchItems(ownerKey, xmlRes, ownerConfigTag)
        } + listOf(
            MySettingsSubSearchItem(
                ownerKey = "theme_setting",
                title = uiString(R.string.welcome_style),
                summary = uiString(R.string.welcome_style_summary),
                key = PreferKey.welcomeShowTime,
                ownerConfigTag = ConfigTag.WELCOME_CONFIG
            )
        )
    }

    private fun buildPreferenceXmlSearchItems(
        ownerKey: String,
        xmlRes: Int,
        ownerConfigTag: String
    ): List<MySettingsSubSearchItem> {
        val items = ArrayList<MySettingsSubSearchItem>()
        val parser: XmlResourceParser = resources.getXml(xmlRes)
        try {
            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                if (eventType == XmlPullParser.START_TAG) {
                    val title = collectPreferenceAttr(parser, "title").orEmpty()
                    val key = collectPreferenceAttr(parser, "key").orEmpty()
                    if (title.isNotBlank() && key.isNotBlank()) {
                        items.add(
                            MySettingsSubSearchItem(
                                ownerKey = ownerKey,
                                title = title,
                                summary = collectPreferenceAttr(parser, "summary").orEmpty(),
                                key = key.removePrefix("search_jump_"),
                                ownerConfigTag = ownerConfigTag
                            )
                        )
                    }
                }
                eventType = parser.next()
            }
        } finally {
            parser.close()
        }
        return items
    }

    private fun collectPreferenceAttr(parser: XmlResourceParser, attrName: String): String? {
        val namespace = "http://schemas.android.com/apk/res/android"
        val attrValue = parser.getAttributeValue(namespace, attrName)?.trim().orEmpty()
        if (attrValue.isBlank()) return null
        val attrRes = parser.getAttributeResourceValue(namespace, attrName, 0)
        return if (attrRes != 0) {
            runCatching {
                uiString(attrRes)
            }.getOrNull()?.trim().orEmpty().takeIf { it.isNotBlank() }
        } else {
            attrValue.removePrefix("@").takeIf { it.isNotBlank() }
        }
    }
}
