package io.legado.app.ui.config

import io.legado.app.utils.uiString

import android.os.Build
import android.os.Bundle
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import androidx.core.view.MenuProvider
import io.legado.app.R
import io.legado.app.constant.EventBus
import io.legado.app.constant.PreferKey
import io.legado.app.help.LauncherIconHelp
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.EpubLoadingTemplateStore
import io.legado.app.help.config.ThemeConfig
import io.legado.app.lib.theme.appearance.AppAppearance
import io.legado.app.ui.config.compose.ComposeSettingFragment
import io.legado.app.ui.config.compose.SettingActionSpec
import io.legado.app.ui.config.compose.SettingChoiceOption
import io.legado.app.ui.config.compose.SettingChoiceSpec
import io.legado.app.ui.config.compose.SettingPageSpec
import io.legado.app.ui.config.compose.SettingSectionSpec
import io.legado.app.ui.config.compose.SettingSwitchSpec
import io.legado.app.utils.applyTint
import io.legado.app.utils.postEvent
import io.legado.app.utils.startActivity

class ThemeConfigFragment : ComposeSettingFragment(), MenuProvider {

    override val titleRes: Int = R.string.theme_setting

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        activity?.addMenuProvider(this, viewLifecycleOwner)
    }

    override fun buildPageSpec(): SettingPageSpec {
        val style = AppAppearance.Style.fromKey(stringSetting(PreferKey.appAppearanceStyle, ""))
        val styleSummary = when (style) {
            AppAppearance.Style.EDITORIAL -> R.string.app_appearance_editorial_summary
            AppAppearance.Style.NEUMORPHISM -> R.string.app_appearance_neumorphism_summary
            AppAppearance.Style.DEFAULT -> null
        }
        return SettingPageSpec(
            titleRes = titleRes,
            sections = listOf(
                SettingSectionSpec(
                    items = listOf(
                        SettingChoiceSpec(
                            key = PreferKey.appAppearanceStyle,
                            title = uiString(R.string.app_appearance_style),
                            summary = styleSummary?.let { uiString(it) },
                            selectedValue = style.key,
                            options = listOf(
                                SettingChoiceOption(
                                    AppAppearance.Style.DEFAULT.key,
                                    uiString(R.string.app_appearance_default)
                                ),
                                SettingChoiceOption(
                                    AppAppearance.Style.EDITORIAL.key,
                                    uiString(R.string.app_appearance_editorial),
                                    uiString(R.string.app_appearance_editorial_summary)
                                ),
                                SettingChoiceOption(
                                    AppAppearance.Style.NEUMORPHISM.key,
                                    uiString(R.string.app_appearance_neumorphism),
                                    uiString(R.string.app_appearance_neumorphism_summary)
                                )
                            ),
                            onSelected = { updateStringSetting(PreferKey.appAppearanceStyle, it) }
                        ),
                        SettingActionSpec(
                            key = "appearancePreview",
                            title = uiString(R.string.app_appearance_preview),
                            onClick = {
                                AppearancePreviewDialog().show(parentFragmentManager, "appearancePreview")
                            }
                        ),
                        SettingChoiceSpec(
                            key = PreferKey.launcherIcon,
                            title = uiString(R.string.change_icon),
                            summary = uiString(R.string.change_icon_summary),
                            options = iconOptions(),
                            selectedValue = stringSetting(PreferKey.launcherIcon, DEFAULT_LAUNCHER_ICON),
                            visible = Build.VERSION.SDK_INT >= 26,
                            onSelected = { updateStringSetting(PreferKey.launcherIcon, it) }
                        ),
                        SettingSwitchSpec(
                            key = PreferKey.mainTransparentStatusBar,
                            title = uiString(R.string.main_immersion_status_bar),
                            summary = uiString(R.string.main_status_bar_immersion),
                            checked = booleanSetting(PreferKey.mainTransparentStatusBar, false),
                            onCheckedChange = {
                                updateBooleanSetting(PreferKey.mainTransparentStatusBar, it)
                            }
                        ),
                        SettingSwitchSpec(
                            key = PreferKey.immersiveManageBar,
                            title = uiString(R.string.manage_bar_immersion),
                            summary = uiString(R.string.manage_bar_immersion_summary),
                            checked = booleanSetting(PreferKey.immersiveManageBar, true),
                            onCheckedChange = {
                                updateBooleanSetting(PreferKey.immersiveManageBar, it)
                            }
                        ),
                        SettingActionSpec(
                            key = KEY_THEME_MANAGE,
                            title = uiString(R.string.theme_list),
                            summary = uiString(R.string.theme_list_summary),
                            onClick = { startActivity<ThemeManageActivity>() }
                        ),
                        SettingActionSpec(
                            key = KEY_NAVIGATION_BAR_MANAGE,
                            title = uiString(R.string.navigation_bar_manage),
                            summary = uiString(R.string.navigation_bar_manage_summary),
                            onClick = { startActivity<NavigationBarManageActivity>() }
                        ),
                        SettingActionSpec(
                            key = KEY_DISCOVERY_SUBSCRIPTION_SETTINGS,
                            title = uiString(R.string.discovery_subscription_settings_title),
                            summary = uiString(R.string.discovery_subscription_settings_summary),
                            onClick = {
                                startActivity<ConfigActivity> {
                                    putExtra("configTag", ConfigTag.DISCOVERY_SUBSCRIPTION_CONFIG)
                                }
                            }
                        ),
                        SettingActionSpec(
                            key = KEY_TOP_BAR_MANAGE,
                            title = uiString(R.string.top_bar_manage),
                            summary = uiString(R.string.top_bar_manage_summary),
                            onClick = { startActivity<TopBarManageActivity>() }
                        ),
                        SettingActionSpec(
                            key = KEY_BOOK_INFO_MANAGE,
                            title = uiString(R.string.book_info_manage),
                            summary = uiString(R.string.book_info_manage_summary),
                            onClick = { startActivity<BookInfoManageActivity>() }
                        ),
                        SettingActionSpec(
                            key = KEY_BUBBLE_MANAGE,
                            title = uiString(R.string.bubble_manage),
                            summary = uiString(R.string.bubble_manage_summary),
                            onClick = { startActivity<BubbleManageActivity>() }
                        ),
                        SettingActionSpec(
                            key = KEY_EPUB_LOADING_TEMPLATES,
                            title = uiString(R.string.epub_loading_templates),
                            summary = uiString(R.string.epub_loading_selected,
                                io.legado.app.utils.UiTranslation.builtinLabel(EpubLoadingTemplateStore.selected(requireContext()).name)),
                            searchKeys = listOf("EPUB", "正文加载", "加载模板", "加载画面"),
                            onClick = { startActivity<EpubLoadingTemplateManageActivity>() }
                        ),
                        SettingActionSpec(
                            key = KEY_SHARE_NOTE_TEMPLATE_MANAGE,
                            title = "摘录分享模板",
                            summary = "管理正文长按分享图片使用的 HTML 模板",
                            searchKeys = listOf("分享模板", "摘录模板", "笔记模板", "正文分享"),
                            onClick = { startActivity<ShareNoteTemplateManageActivity>() }
                        ),
                        SettingActionSpec(
                            key = ConfigTag.COVER_CONFIG,
                            title = uiString(R.string.cover_config),
                            summary = uiString(R.string.cover_config_summary),
                            onClick = {
                                startActivity<ConfigActivity> {
                                    putExtra("configTag", ConfigTag.COVER_CONFIG)
                                }
                            }
                        )
                    )
                )
            )
        )
    }

    override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) {
        menuInflater.inflate(R.menu.theme_config, menu)
        updateThemeModeMenu(menu)
        menu.applyTint(requireContext())
    }

    override fun onMenuItemSelected(menuItem: MenuItem): Boolean {
        when (menuItem.itemId) {
            R.id.menu_theme_mode -> {
                AppConfig.isNightTheme = !AppConfig.isNightTheme
                menuItem.setIcon(themeModeIconRes())
                ThemeConfig.applyDayNight(requireContext())
                return true
            }
        }
        return false
    }

    override fun onSettingPreferenceChanged(key: String) {
        when (key) {
            PreferKey.appAppearanceStyle -> ThemeConfig.applyAppAppearance(requireContext())
            PreferKey.launcherIcon -> LauncherIconHelp.changeIcon(
                stringSetting(PreferKey.launcherIcon, DEFAULT_LAUNCHER_ICON)
            )

            PreferKey.mainTransparentStatusBar,
            PreferKey.transparentStatusBar,
            PreferKey.immersiveManageBar,
            PreferKey.immNavigationBar -> recreateActivities()
        }
    }

    private fun updateThemeModeMenu(menu: Menu) {
        menu.findItem(R.id.menu_theme_mode)?.setIcon(themeModeIconRes())
    }

    private fun themeModeIconRes(): Int {
        return if (AppConfig.isNightTheme) {
            R.drawable.ic_daytime
        } else {
            R.drawable.ic_brightness
        }
    }

    private fun iconOptions(): List<SettingChoiceOption> {
        val entries = resources.getStringArray(R.array.icon_names)
        val values = resources.getStringArray(R.array.icons)
        return values.mapIndexed { index, value ->
            SettingChoiceOption(
                value = value,
                label = entries.getOrElse(index) { value },
                iconName = value
            )
        }
    }

    private fun recreateActivities() {
        postEvent(EventBus.RECREATE, "")
    }

    companion object {
        private const val DEFAULT_LAUNCHER_ICON = "ic_launcher"
        private const val KEY_THEME_MANAGE = "theme_manage"
        private const val KEY_NAVIGATION_BAR_MANAGE = "navigation_bar_manage"
        private const val KEY_DISCOVERY_SUBSCRIPTION_SETTINGS = "discoverySubscriptionSettings"
        private const val KEY_TOP_BAR_MANAGE = "top_bar_manage"
        private const val KEY_BOOK_INFO_MANAGE = "book_info_manage"
        private const val KEY_BUBBLE_MANAGE = "bubble_manage"
        private const val KEY_SHARE_NOTE_TEMPLATE_MANAGE = "share_note_template_manage"
        private const val KEY_EPUB_LOADING_TEMPLATES = "epub_loading_templates"
    }
}
