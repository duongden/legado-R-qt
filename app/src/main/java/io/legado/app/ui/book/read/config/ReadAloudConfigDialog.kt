package io.legado.app.ui.book.read.config

import android.graphics.Color
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import io.legado.app.R
import io.legado.app.base.BasePrefDialogFragment
import io.legado.app.constant.EventBus
import io.legado.app.constant.PreferKey
import io.legado.app.data.appDb
import io.legado.app.help.IntentHelp
import io.legado.app.help.config.AppConfig
import io.legado.app.help.readaloud.ReadAloudConfigChangeNotifier
import io.legado.app.help.readaloud.ReadAloudSpeakerLoudnessManager
import io.legado.app.help.readaloud.role.ReadAloudPreprocessRuleConfig
import io.legado.app.help.readaloud.role.ReadAloudQuotePair
import io.legado.app.help.readaloud.role.ReadAloudRolePreprocessor
import io.legado.app.help.readaloud.role.ReadAloudSoundEffectPreprocessor
import io.legado.app.help.readaloud.speech.SpeechRoute
import io.legado.app.lib.theme.UiCorner
import io.legado.app.lib.theme.appearance.AppAppearance
import io.legado.app.lib.permission.Permissions
import io.legado.app.lib.permission.PermissionsCompat
import io.legado.app.lib.theme.dialogSurfaceBackground
import io.legado.app.lib.theme.uiTypeface
import io.legado.app.model.ReadAloud
import io.legado.app.service.BaseReadAloudService
import io.legado.app.ui.config.compose.ComposeSettingFragment
import io.legado.app.ui.config.compose.SettingActionSpec
import io.legado.app.ui.config.compose.SettingChoiceOption
import io.legado.app.ui.config.compose.SettingChoiceSpec
import io.legado.app.ui.config.compose.SettingItemSpec
import io.legado.app.ui.config.compose.SettingPageSpec
import io.legado.app.ui.config.compose.SettingSectionSpec
import io.legado.app.ui.config.compose.SettingSliderSpec
import io.legado.app.ui.config.compose.SettingSwitchSpec
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.compose.showComposeNumberPickerDialog
import io.legado.app.ui.widget.compose.showComposeTextInputDialog
import io.legado.app.utils.dpToPx
import io.legado.app.utils.postEvent
import io.legado.app.utils.setLayout
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.startActivity
import io.legado.app.utils.toastOnUi

private const val KEY_AI_READ_ALOUD_BGM_MANAGE = "aiReadAloudBgmManage"
private const val KEY_AI_READ_ALOUD_USAGE_RECORDS = "aiReadAloudUsageRecords"
private const val KEY_AI_READ_ALOUD_MODEL_ROUTING = "aiReadAloudModelRouting"
private const val KEY_READ_ALOUD_SPEAKER_MANAGE = "readAloudSpeakerManage"
private const val KEY_READ_ALOUD_LOUDNESS_RESET = "readAloudSpeakerLoudnessReset"
private const val KEY_MEDIA_BUTTON_PER_NEXT = "mediaButtonPerNext"
private const val KEY_SYS_TTS_CONFIG = "sysTtsConfig"

enum class ReadAloudConfigGroup(
    @androidx.annotation.StringRes val titleRes: Int,
    val preferenceKeys: Set<String>
) {
    Base(
        R.string.listen_tab_general,
        setOf(
            PreferKey.ignoreAudioFocus,
            PreferKey.pauseReadAloudWhilePhoneCalls,
            PreferKey.readAloudWakeLock,
            PreferKey.showReadAloudFloatingBall,
            KEY_MEDIA_BUTTON_PER_NEXT
        )
    ),
    Reading(
        R.string.listen_tab_reading,
        setOf(
            PreferKey.readAloudByPage,
            PreferKey.streamReadAloudAudio,
            PreferKey.ttsFollowSys,
            PreferKey.ttsSpeechRate
        )
    ),
    AiRole(
        R.string.listen_tab_roles,
        setOf(
            PreferKey.aiReadAloudRoleEnabled,
            KEY_AI_READ_ALOUD_MODEL_ROUTING,
            PreferKey.aiReadAloudRoleBackupModelId,
            PreferKey.aiReadAloudRoleFirstResponseTimeoutSeconds,
            PreferKey.aiReadAloudAudioModelId,
            PreferKey.aiReadAloudAudioBackupModelId,
            PreferKey.aiReadAloudAutoCreateCharacters,
            PreferKey.aiReadAloudAutoCreateCharacterPrompt,
            PreferKey.aiReadAloudAutoCreateAvatar,
            KEY_READ_ALOUD_SPEAKER_MANAGE,
            PreferKey.aiReadAloudRoleMode,
            PreferKey.aiReadAloudRolePreprocess,
            PreferKey.aiReadAloudRoleThreadCount,
            PreferKey.aiReadAloudRoleContextParagraphs,
            PreferKey.aiReadAloudRoleMergeGapParagraphs,
            PreferKey.aiReadAloudRolePrompt,
            KEY_AI_READ_ALOUD_USAGE_RECORDS,
            PreferKey.aiReadAloudBgmEnabled,
            KEY_AI_READ_ALOUD_BGM_MANAGE,
            PreferKey.aiReadAloudBgmPrompt,
            PreferKey.aiReadAloudSoundEffectPrompt,
            PreferKey.aiReadAloudBgmVolume,
            PreferKey.aiReadAloudSfxVolume,
            PreferKey.readAloudSpeakerLoudnessEnabled,
            KEY_READ_ALOUD_LOUDNESS_RESET
        )
    ),
    Engine(
        R.string.listen_tab_engine,
        setOf(
            PreferKey.ttsEngine,
            KEY_READ_ALOUD_SPEAKER_MANAGE,
            KEY_SYS_TTS_CONFIG
        )
    );

    companion object {
        private val hiddenPreferenceKeys = setOf(
            PreferKey.aiReadAloudRoleModelId,
            PreferKey.readAloudTargetVoiceVolume,
            PreferKey.readAloudMaxSpeakerGain,
            PreferKey.readAloudNarratorBaseGain
        )
        val allPreferenceKeys: Set<String> =
            values().flatMap { it.preferenceKeys }.toSet() + hiddenPreferenceKeys
    }
}

class ReadAloudConfigDialog : BasePrefDialogFragment() {
    private val readAloudPreferTag = "readAloudPreferTag"
    private val groupTabs = arrayListOf<Pair<ReadAloudConfigGroup, TextView>>()
    private var selectedGroup = ReadAloudConfigGroup.Base

    override fun onStart() {
        super.onStart()
        dialog?.window?.run {
            setBackgroundDrawableResource(R.color.transparent)
            val maxHeight = minOf(
                (resources.displayMetrics.heightPixels * 0.72f).toInt(),
                620.dpToPx()
            ).coerceAtLeast(360.dpToPx())
            setLayout(0.9f, maxHeight)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        groupTabs.clear()
        val context = requireContext()
        val appearance = ReaderSheetStyle.appearancePalette(context)
        val palette = ReaderSheetStyle.resolveReadAloud(context)
        val shadowInset = if (AppAppearance.isNeumorphism(context)) {
            (5f * AppAppearance.reliefStyle.gutter).dpToPx().toInt()
        } else 0
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = context.dialogSurfaceBackground
            clipToOutline = true
            setPadding(8.dpToPx(), 16.dpToPx(), 8.dpToPx(), 8.dpToPx())
        }
        val tabBar = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(4.dpToPx(), 2.dpToPx(), 4.dpToPx(), 2.dpToPx())
            if (appearance == null) setBackgroundResource(R.drawable.bg_bookshelf_tag_track)
        }
        val configuration = context.resources.configuration
        val tabsPerRow = if (configuration.screenWidthDp / configuration.fontScale < 355f) 2 else 4
        ReadAloudConfigGroup.values().asList().chunked(tabsPerRow).forEach { groups ->
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            groups.forEach { group ->
                val tab = TextView(context).apply {
                    text = getString(group.titleRes)
                    gravity = Gravity.CENTER
                    textSize = 14f
                    typeface = context.uiTypeface()
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                    minHeight = 56.dpToPx()
                    background = UiCorner.actionSelector(
                        appearance?.paper ?: Color.TRANSPARENT,
                        appearance?.field ?: palette.panelStrong,
                        UiCorner.actionRadius(context).coerceAtMost(9f.dpToPx()),
                        keepRaisedGutter = true
                    )
                    val horizontalPadding = 5.dpToPx() + shadowInset
                    val verticalPadding = 7.dpToPx() + shadowInset
                    setPadding(horizontalPadding, verticalPadding, horizontalPadding, verticalPadding)
                    setOnClickListener { selectGroup(group) }
                }
                groupTabs.add(group to tab)
                row.addView(tab, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
            }
            tabBar.addView(
                row,
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            )
        }
        root.addView(
            tabBar,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = 8.dpToPx()
            }
        )
        root.addView(
            FrameLayout(requireContext()).apply { id = R.id.tag1 },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )
        container?.addView(root)
        return root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        var preferenceFragment = childFragmentManager.findFragmentByTag(readAloudPreferTag)
        if (preferenceFragment == null) preferenceFragment = ReadAloudPreferenceFragment()
        childFragmentManager.beginTransaction()
            .replace(R.id.tag1, preferenceFragment, readAloudPreferTag)
            .commit()
        selectGroup(selectedGroup)
    }

    private fun selectGroup(group: ReadAloudConfigGroup) {
        selectedGroup = group
        val palette = ReaderSheetStyle.resolveReadAloud(requireContext())
        groupTabs.forEach { (tabGroup, tab) ->
            val selected = tabGroup == group
            tab.isSelected = selected
            tab.setTextColor(if (selected) palette.accentColor else palette.textColor)
        }
        (childFragmentManager.findFragmentByTag(readAloudPreferTag) as? ReadAloudPreferenceFragment)
            ?.selectGroup(group)
    }

    class ReadAloudPreferenceFragment : ComposeSettingFragment(),
        SpeakEngineDialog.CallBack {

        private var selectedGroup = ReadAloudConfigGroup.Base

        override val titleRes: Int = R.string.aloud_config

        override val applyActivityTitle: Boolean = false

        override val autoOpenTargetItem: Boolean = false

        override val drawPanelImage: Boolean = false

        private val speakEngineSummary: String
            get() {
                val route = SpeechRoute.fromTtsEngineValue(ReadAloud.ttsEngine)
                val engineName = when (route.engineType) {
                    SpeechRoute.ENGINE_HTTP -> route.engineValue.toLongOrNull()
                        ?.let { appDb.httpTTSDao.getName(it) }
                        ?: "HTTP TTS"
                    SpeechRoute.ENGINE_SYSTEM -> route.speakerName.ifBlank { getString(R.string.system_tts) }
                    else -> getString(R.string.system_tts)
                }
                return buildList {
                    add(engineName)
                    route.speakerName
                        .takeIf { it.isNotBlank() && it != engineName }
                        ?.let(::add)
                    route.emotionName.takeIf { it.isNotBlank() }?.let(::add)
                }.joinToString(" · ")
            }

        override fun buildPageSpec(): SettingPageSpec {
            return SettingPageSpec(
                titleRes = titleRes,
                sections = listOf(
                    SettingSectionSpec(
                        title = null,
                        items = when (selectedGroup) {
                            ReadAloudConfigGroup.Base -> baseItems()
                            ReadAloudConfigGroup.Reading -> readingItems()
                            ReadAloudConfigGroup.AiRole -> aiRoleItems()
                            ReadAloudConfigGroup.Engine -> engineItems()
                        }
                    )
                )
            )
        }

        override fun onSettingPreferenceChanged(key: String) {
            when (key) {
                PreferKey.readAloudByPage, PreferKey.streamReadAloudAudio -> {
                    if (BaseReadAloudService.isRun) {
                        postEvent(EventBus.MEDIA_BUTTON, false)
                    }
                }

                PreferKey.ttsFollowSys,
                PreferKey.ttsSpeechRate -> {
                    applySpeechRate()
                }

                PreferKey.showReadAloudFloatingBall -> Unit

                PreferKey.aiReadAloudRoleEnabled,
                PreferKey.aiReadAloudRoleModelId,
                PreferKey.aiReadAloudRoleBackupModelId,
                PreferKey.aiReadAloudRoleFirstResponseTimeoutSeconds,
                PreferKey.aiReadAloudAudioModelId,
                PreferKey.aiReadAloudAudioBackupModelId,
                PreferKey.aiReadAloudAutoCreateCharacters,
                PreferKey.aiReadAloudAutoCreateCharacterPrompt,
                PreferKey.aiReadAloudAutoCreateAvatar,
                PreferKey.aiReadAloudRoleMode,
                PreferKey.aiReadAloudRolePreprocess,
                PreferKey.aiReadAloudRoleThreadCount,
                PreferKey.aiReadAloudRoleContextParagraphs,
                PreferKey.aiReadAloudRoleMergeGapParagraphs,
                PreferKey.aiReadAloudRolePrompt -> {
                    postReadAloudConfigChanged(
                        if (key == PreferKey.aiReadAloudRoleEnabled) {
                            EventBus.READ_ALOUD_CONFIG_SCOPE_ENGINE
                        } else {
                            EventBus.READ_ALOUD_CONFIG_SCOPE_SPEECH
                        }
                    )
                }
                PreferKey.aiReadAloudBgmEnabled,
                PreferKey.aiReadAloudBgmPrompt,
                PreferKey.aiReadAloudSoundEffectPrompt,
                PreferKey.aiReadAloudBgmVolume,
                PreferKey.aiReadAloudSfxVolume,
                PreferKey.readAloudSpeakerLoudnessEnabled,
                PreferKey.readAloudTargetVoiceVolume,
                PreferKey.readAloudMaxSpeakerGain,
                PreferKey.readAloudNarratorBaseGain -> {
                    postReadAloudConfigChanged(EventBus.READ_ALOUD_CONFIG_SCOPE_AUDIO)
                }
            }
        }

        private fun postReadAloudConfigChanged(scope: String) {
            ReadAloudConfigChangeNotifier.notify(scope)
        }

        override fun upSpeakEngineSummary() {
            refreshSettings()
        }

        fun selectGroup(group: ReadAloudConfigGroup) {
            selectedGroup = group
            refreshSettings()
        }

        private fun applySpeechRate() {
            ReadAloud.upTtsSpeechRate(requireContext())
            if (!BaseReadAloudService.pause) {
                ReadAloud.pause(requireContext())
                ReadAloud.resume(requireContext())
            }
        }

        private fun updateAiRolePreferences() {
            refreshSettings()
        }

        private fun baseItems(): List<SettingItemSpec> {
            return listOf(
                switch(
                    key = PreferKey.ignoreAudioFocus,
                    title = getString(R.string.ignore_audio_focus_title),
                    summary = getString(R.string.ignore_audio_focus_summary),
                    defaultValue = false
                ),
                switch(
                    key = PreferKey.pauseReadAloudWhilePhoneCalls,
                    title = getString(R.string.pause_read_aloud_while_phone_calls_title),
                    summary = getString(R.string.pause_read_aloud_while_phone_calls_summary),
                    defaultValue = false,
                    enabled = AppConfig.ignoreAudioFocus
                ),
                switch(
                    key = PreferKey.readAloudWakeLock,
                    title = getString(R.string.read_aloud_wake_lock),
                    summary = getString(R.string.read_aloud_wake_lock_summary),
                    defaultValue = false
                ),
                switch(
                    key = PreferKey.showReadAloudFloatingBall,
                    title = getString(R.string.read_aloud_floating_ball),
                    summary = getString(R.string.read_aloud_floating_ball_summary),
                    checked = booleanSetting(PreferKey.showReadAloudFloatingBall, true),
                    onCheckedChange = ::setReadAloudFloatingBallEnabled
                ),
                switch(
                    key = KEY_MEDIA_BUTTON_PER_NEXT,
                    title = getString(R.string.pref_media_button_per_next),
                    summary = getString(R.string.pref_media_button_per_next_summary),
                    defaultValue = false
                )
            )
        }

        private fun setReadAloudFloatingBallEnabled(enabled: Boolean) {
            if (!enabled) {
                updateBooleanSetting(PreferKey.showReadAloudFloatingBall, false)
                return
            }
            PermissionsCompat.Builder()
                .addPermissions(Permissions.SYSTEM_ALERT_WINDOW)
                .rationale(R.string.read_aloud_floating_ball_permission_rationale)
                .onGranted {
                    updateBooleanSetting(PreferKey.showReadAloudFloatingBall, true)
                }
                .onDenied {
                    updateBooleanSetting(PreferKey.showReadAloudFloatingBall, false)
                }
                .onError {
                    updateBooleanSetting(PreferKey.showReadAloudFloatingBall, false)
                }
                .request()
        }

        private fun readingItems(): List<SettingItemSpec> {
            return listOf(
                switch(
                    key = PreferKey.readAloudByPage,
                    title = getString(R.string.read_aloud_by_page),
                    summary = getString(R.string.read_aloud_by_page_summary),
                    defaultValue = false
                ),
                switch(
                    key = PreferKey.streamReadAloudAudio,
                    title = getString(R.string.stream_read_aloud_audio),
                    summary = getString(R.string.stream_read_aloud_audio_summary),
                    defaultValue = false
                ),
                switch(
                    key = PreferKey.ttsFollowSys,
                    title = getString(R.string.flow_sys),
                    summary = getString(R.string.listen_system_speed_summary),
                    defaultValue = true
                ),
                slider(
                    key = PreferKey.ttsSpeechRate,
                    title = getString(R.string.read_aloud_speed),
                    summary = formatSpeechRate(AppConfig.ttsSpeechRate),
                    value = AppConfig.ttsSpeechRate.coerceIn(0, 45),
                    range = 0..45,
                    enabled = !AppConfig.ttsFlowSys
                )
            )
        }

        private fun aiRoleItems(): List<SettingItemSpec> {
            val enabled = AppConfig.aiReadAloudRoleEnabled
            val hasModel = AppConfig.aiReadAloudRoleModelConfig != null
            val fullMode = AppConfig.aiReadAloudRoleMode == AppConfig.AI_READ_ALOUD_ROLE_MODE_FULL
            val audioEnabled = enabled && AppConfig.aiReadAloudBgmEnabled
            val bgmCount = appDb.readAloudBgmDao
                .enabledTracksByType(io.legado.app.data.entities.ReadAloudBgmTrack.TYPE_BGM)
                .size
            val sfxCount = appDb.readAloudBgmDao
                .enabledTracksByType(io.legado.app.data.entities.ReadAloudBgmTrack.TYPE_SFX)
                .size
            val loudnessCount = ReadAloudSpeakerLoudnessManager.learnedSpeakerCount()
            return listOf(
                switch(
                    key = PreferKey.aiReadAloudRoleEnabled,
                    title = getString(R.string.listen_ai_roles),
                    summary = if (hasModel) getString(R.string.listen_ai_roles_summary) else getString(R.string.listen_ai_roles_model_required),
                    checked = enabled,
                    enabled = hasModel,
                    onCheckedChange = { AppConfig.aiReadAloudRoleEnabled = it }
                ),
                action(
                    key = KEY_AI_READ_ALOUD_MODEL_ROUTING,
                    title = getString(R.string.listen_model_routing),
                    summary = aiReadAloudModelRoutingSummary(),
                    enabled = hasModel,
                    onClick = ::showAiReadAloudModelRoutingDialog
                ),
                switch(
                    key = PreferKey.aiReadAloudAutoCreateCharacters,
                    title = getString(R.string.listen_auto_cast),
                    summary = if (AppConfig.aiReadAloudAutoCreateCharacters) {
                        getString(R.string.listen_auto_cast_enabled)
                    } else {
                        getString(R.string.listen_auto_cast_disabled)
                    },
                    checked = AppConfig.aiReadAloudAutoCreateCharacters,
                    enabled = enabled,
                    onCheckedChange = { AppConfig.aiReadAloudAutoCreateCharacters = it }
                ),
                action(
                    key = PreferKey.aiReadAloudAutoCreateCharacterPrompt,
                    title = getString(R.string.listen_character_prompt),
                    summary = firstLineSummary(
                        value = AppConfig.aiReadAloudAutoCreateCharacterPrompt,
                        useDefault = AppConfig.aiReadAloudUsingDefaultAutoCreateCharacterPrompt
                    ),
                    enabled = enabled && AppConfig.aiReadAloudAutoCreateCharacters,
                    onClick = ::showAutoCreateCharacterPromptDialog
                ),
                switch(
                    key = PreferKey.aiReadAloudAutoCreateAvatar,
                    title = getString(R.string.listen_auto_avatar),
                    summary = when {
                        !AppConfig.aiReadAloudAutoCreateAvatar -> getString(R.string.listen_auto_avatar_disabled)
                        AppConfig.aiEnabledImageProviders.isEmpty() -> getString(R.string.listen_image_provider_missing)
                        else -> getString(R.string.listen_auto_avatar_enabled)
                    },
                    checked = AppConfig.aiReadAloudAutoCreateAvatar,
                    enabled = enabled && AppConfig.aiReadAloudAutoCreateCharacters,
                    onCheckedChange = { AppConfig.aiReadAloudAutoCreateAvatar = it }
                ),
                action(
                    key = KEY_READ_ALOUD_SPEAKER_MANAGE,
                    title = getString(R.string.listen_speaker_manage_title),
                    summary = getString(R.string.listen_speaker_manage),
                    onClick = { startActivity<SpeakerGroupManageActivity>() }
                ),
                choice(
                    key = PreferKey.aiReadAloudRoleMode,
                    title = getString(R.string.listen_processing_mode),
                    entriesRes = R.array.ai_read_aloud_role_mode_title,
                    valuesRes = R.array.ai_read_aloud_role_mode_value,
                    selectedValue = AppConfig.aiReadAloudRoleMode,
                    enabled = enabled
                ),
                action(
                    key = PreferKey.aiReadAloudRolePreprocess,
                    title = getString(R.string.listen_preprocess),
                    summary = getString(R.string.listen_preprocess_summary),
                    enabled = enabled,
                    onClick = ::showMultiRolePreprocessRulesDialog
                ),
                action(
                    key = PreferKey.aiReadAloudRoleThreadCount,
                    title = getString(R.string.listen_parallel_requests),
                    summary = getString(R.string.listen_parallel_summary, AppConfig.aiReadAloudRoleThreadCount),
                    visible = !fullMode,
                    enabled = enabled
                ) {
                    showAiRoleNumberDialog(getString(R.string.listen_parallel_requests), AppConfig.aiReadAloudRoleThreadCount, 1, 10) {
                        AppConfig.aiReadAloudRoleThreadCount = it
                        updateAiRolePreferences()
                    }
                },
                action(
                    key = PreferKey.aiReadAloudRoleContextParagraphs,
                    title = getString(R.string.listen_context_paragraphs),
                    summary = getString(R.string.listen_context_summary, AppConfig.aiReadAloudRoleContextParagraphs),
                    visible = !fullMode,
                    enabled = enabled
                ) {
                    showAiRoleNumberDialog(getString(R.string.listen_context_paragraphs), AppConfig.aiReadAloudRoleContextParagraphs, 0, 20) {
                        AppConfig.aiReadAloudRoleContextParagraphs = it
                        updateAiRolePreferences()
                    }
                },
                action(
                    key = PreferKey.aiReadAloudRoleMergeGapParagraphs,
                    title = getString(R.string.listen_merge_gap),
                    summary = getString(R.string.listen_merge_gap_summary, AppConfig.aiReadAloudRoleMergeGapParagraphs),
                    visible = !fullMode,
                    enabled = enabled
                ) {
                    showAiRoleNumberDialog(getString(R.string.listen_merge_gap), AppConfig.aiReadAloudRoleMergeGapParagraphs, 0, 10) {
                        AppConfig.aiReadAloudRoleMergeGapParagraphs = it
                        updateAiRolePreferences()
                    }
                },
                action(
                    key = PreferKey.aiReadAloudRolePrompt,
                    title = getString(R.string.listen_role_prompt),
                    summary = firstLineSummary(
                        value = AppConfig.aiReadAloudRolePrompt,
                        useDefault = AppConfig.aiReadAloudRoleUsingDefaultPrompt
                    ),
                    enabled = enabled,
                    onClick = ::showMultiRolePromptDialog
                ),
                action(
                    key = KEY_AI_READ_ALOUD_USAGE_RECORDS,
                    title = getString(R.string.listen_usage_records),
                    summary = appDb.aiReadAloudUsageRecordDao.list(limit = 1000).size
                        .let { if (it > 0) getString(R.string.listen_usage_count, it) else getString(R.string.listen_usage_empty) },
                    onClick = {
                        startActivity(
                            android.content.Intent(requireContext(), AiReadAloudUsageRecordActivity::class.java)
                        )
                    }
                ),
                switch(
                    key = PreferKey.aiReadAloudBgmEnabled,
                    title = getString(R.string.listen_ai_music),
                    summary = if (AppConfig.aiReadAloudBgmEnabled) {
                        getString(R.string.listen_ai_music_enabled)
                    } else {
                        getString(R.string.listen_ai_music_disabled)
                    },
                    checked = AppConfig.aiReadAloudBgmEnabled,
                    enabled = enabled,
                    onCheckedChange = { AppConfig.aiReadAloudBgmEnabled = it }
                ),
                action(
                    key = KEY_AI_READ_ALOUD_BGM_MANAGE,
                    title = getString(R.string.listen_ai_audio_settings),
                    summary = getString(R.string.listen_audio_count, bgmCount, sfxCount),
                    enabled = enabled,
                    onClick = {
                        startActivity(
                            android.content.Intent(requireContext(), ReadAloudBgmManageActivity::class.java)
                        )
                    }
                ),
                action(
                    key = PreferKey.aiReadAloudBgmPrompt,
                    title = getString(R.string.listen_music_prompt),
                    summary = firstLineSummary(
                        value = AppConfig.aiReadAloudBgmPrompt,
                        useDefault = AppConfig.aiReadAloudUsingDefaultBgmPrompt
                    ),
                    enabled = audioEnabled,
                    onClick = ::showBgmPromptDialog
                ),
                action(
                    key = PreferKey.aiReadAloudSoundEffectPrompt,
                    title = getString(R.string.listen_effect_prompt),
                    summary = firstLineSummary(
                        value = AppConfig.aiReadAloudSoundEffectPrompt,
                        useDefault = AppConfig.aiReadAloudUsingDefaultSoundEffectPrompt
                    ),
                    enabled = audioEnabled,
                    onClick = ::showSoundEffectPromptDialog
                ),
                slider(
                    key = PreferKey.aiReadAloudBgmVolume,
                    title = getString(R.string.listen_music_volume),
                    summary = getString(R.string.listen_volume_value, AppConfig.aiReadAloudBgmVolume),
                    value = AppConfig.aiReadAloudBgmVolume,
                    range = 0..100,
                    enabled = audioEnabled
                ),
                slider(
                    key = PreferKey.aiReadAloudSfxVolume,
                    title = getString(R.string.listen_effect_volume),
                    summary = getString(R.string.listen_volume_value, AppConfig.aiReadAloudSfxVolume),
                    value = AppConfig.aiReadAloudSfxVolume,
                    range = 0..100,
                    enabled = audioEnabled
                ),
                switch(
                    key = PreferKey.readAloudSpeakerLoudnessEnabled,
                    title = getString(R.string.listen_normalize_loudness),
                    summary = if (AppConfig.readAloudSpeakerLoudnessEnabled) {
                        getString(R.string.listen_normalize_loudness_enabled)
                    } else {
                        getString(R.string.listen_normalize_loudness_disabled)
                    },
                    checked = AppConfig.readAloudSpeakerLoudnessEnabled,
                    onCheckedChange = { AppConfig.readAloudSpeakerLoudnessEnabled = it }
                ),
                action(
                    key = KEY_READ_ALOUD_LOUDNESS_RESET,
                    title = getString(R.string.listen_reset_loudness),
                    summary = if (loudnessCount > 0) getString(R.string.listen_loudness_count, loudnessCount) else getString(R.string.listen_loudness_empty),
                    enabled = loudnessCount > 0
                ) {
                    ReadAloudSpeakerLoudnessManager.reset()
                    updateAiRolePreferences()
                    postReadAloudConfigChanged(EventBus.READ_ALOUD_CONFIG_SCOPE_AUDIO)
                    toastOnUi(getString(R.string.listen_loudness_reset_done))
                }
            )
        }

        private fun engineItems(): List<SettingItemSpec> {
            return listOf(
                action(
                    key = PreferKey.ttsEngine,
                    title = getString(R.string.speak_engine),
                    summary = speakEngineSummary,
                    onClick = { showDialogFragment(SpeakEngineDialog()) }
                ),
                action(
                    key = KEY_READ_ALOUD_SPEAKER_MANAGE,
                    title = getString(R.string.listen_speaker_manage_title),
                    summary = getString(R.string.listen_speaker_manage),
                    onClick = { startActivity<SpeakerGroupManageActivity>() }
                ),
                action(
                    key = KEY_SYS_TTS_CONFIG,
                    title = getString(R.string.sys_tts_config),
                    summary = getString(R.string.sys_tts_config_summary),
                    onClick = { IntentHelp.openTTSSetting() }
                )
            )
        }

        private fun switch(
            key: String,
            title: CharSequence,
            summary: CharSequence? = null,
            defaultValue: Boolean,
            enabled: Boolean = true
        ): SettingSwitchSpec {
            return switch(
                key = key,
                title = title,
                summary = summary,
                checked = booleanSetting(key, defaultValue),
                enabled = enabled,
                onCheckedChange = { updateBooleanSetting(key, it) }
            )
        }

        private fun switch(
            key: String,
            title: CharSequence,
            summary: CharSequence? = null,
            checked: Boolean,
            enabled: Boolean = true,
            onCheckedChange: (Boolean) -> Unit
        ): SettingSwitchSpec {
            return SettingSwitchSpec(
                key = key,
                title = title,
                summary = summary,
                checked = checked,
                enabled = enabled,
                onCheckedChange = onCheckedChange
            )
        }

        private fun slider(
            key: String,
            title: CharSequence,
            summary: CharSequence,
            value: Int,
            range: IntRange,
            enabled: Boolean = true
        ): SettingSliderSpec {
            return SettingSliderSpec(
                key = key,
                title = title,
                summary = summary,
                value = value.coerceIn(range.first, range.last),
                valueRange = range,
                enabled = enabled,
                onValueChange = { updateIntSetting(key, it) }
            )
        }

        private fun action(
            key: String,
            title: CharSequence,
            summary: CharSequence? = null,
            visible: Boolean = true,
            enabled: Boolean = true,
            onClick: () -> Unit
        ): SettingActionSpec {
            return SettingActionSpec(
                key = key,
                title = title,
                summary = summary,
                visible = visible,
                enabled = enabled,
                onClick = onClick
            )
        }

        private fun choice(
            key: String,
            title: CharSequence,
            entriesRes: Int,
            valuesRes: Int,
            selectedValue: String,
            enabled: Boolean = true
        ): SettingChoiceSpec {
            val options = choiceOptions(entriesRes, valuesRes)
            return SettingChoiceSpec(
                key = key,
                title = title,
                summary = choiceLabel(options, selectedValue),
                options = options,
                selectedValue = selectedValue,
                enabled = enabled,
                onSelected = { updateStringSetting(key, it) }
            )
        }

        private fun choiceOptions(
            entriesRes: Int,
            valuesRes: Int
        ): List<SettingChoiceOption> {
            val entries = resources.getStringArray(entriesRes)
            val values = resources.getStringArray(valuesRes)
            return values.mapIndexed { index, value ->
                SettingChoiceOption(
                    value = value,
                    label = entries.getOrElse(index) { value }
                )
            }
        }

        private fun choiceLabel(
            options: List<SettingChoiceOption>,
            selectedValue: String
        ): String {
            return options.firstOrNull { it.value == selectedValue }
                ?.label
                ?.toString()
                ?: selectedValue
        }

        private fun firstLineSummary(
            value: String,
            useDefault: Boolean
        ): String {
            if (useDefault) return getString(R.string.listen_built_in)
            return value.lineSequence()
                .firstOrNull()
                ?.take(40)
                ?.ifBlank { null }
                .orEmpty()
        }

        private fun showAiReadAloudModelRoutingDialog() {
            val options = listOf(
                getString(R.string.listen_role_model_line, modelLabel(AppConfig.aiReadAloudRoleModelConfig)),
                getString(R.string.listen_backup_role_model_line, optionalModelLabel(AppConfig.aiReadAloudRoleBackupModelId, getString(R.string.listen_no_backup))),
                getString(R.string.listen_timeout_line, AppConfig.aiReadAloudRoleFirstResponseTimeoutSeconds),
                getString(R.string.listen_audio_model_line, optionalModelLabel(AppConfig.aiReadAloudAudioModelId, getString(R.string.listen_follow_role_model))),
                getString(R.string.listen_backup_audio_model_line, optionalModelLabel(AppConfig.aiReadAloudAudioBackupModelId, getString(R.string.listen_follow_backup_role_model)))
            )
            showComposeChoiceListDialog(getString(R.string.listen_model_routing), options) { index ->
                when (index) {
                    0 -> showAiModelPicker(
                        title = getString(R.string.listen_role_model),
                        currentModelId = AppConfig.aiReadAloudRoleModelId,
                        noneLabel = null
                    ) {
                        AppConfig.aiReadAloudRoleModelId = it
                        updateAiRolePreferences()
                    }
                    1 -> showAiModelPicker(
                        title = getString(R.string.listen_backup_role_model),
                        currentModelId = AppConfig.aiReadAloudRoleBackupModelId,
                        noneLabel = getString(R.string.listen_no_backup_model)
                    ) {
                        AppConfig.aiReadAloudRoleBackupModelId = it
                        updateAiRolePreferences()
                    }
                    2 -> showAiRoleNumberDialog(
                        title = getString(R.string.listen_response_timeout),
                        value = AppConfig.aiReadAloudRoleFirstResponseTimeoutSeconds,
                        min = 5,
                        max = 90
                    ) {
                        AppConfig.aiReadAloudRoleFirstResponseTimeoutSeconds = it
                        updateAiRolePreferences()
                    }
                    3 -> showAiModelPicker(
                        title = getString(R.string.listen_audio_model),
                        currentModelId = AppConfig.aiReadAloudAudioModelId,
                        noneLabel = getString(R.string.listen_follow_role_model)
                    ) {
                        AppConfig.aiReadAloudAudioModelId = it
                        updateAiRolePreferences()
                    }
                    4 -> showAiModelPicker(
                        title = getString(R.string.listen_backup_audio_model),
                        currentModelId = AppConfig.aiReadAloudAudioBackupModelId,
                        noneLabel = getString(R.string.listen_follow_backup_role_model)
                    ) {
                        AppConfig.aiReadAloudAudioBackupModelId = it
                        updateAiRolePreferences()
                    }
                }
            }
        }

        private fun showAiModelPicker(
            title: String,
            currentModelId: String?,
            noneLabel: String?,
            onSelected: (String?) -> Unit
        ) {
            val models = AppConfig.aiModelConfigList
            if (models.isEmpty()) {
                toastOnUi(R.string.ai_no_models)
                return
            }
            val providerNameMap = AppConfig.aiProviderList.associateBy({ it.id }, { it.name })
            val offset = if (noneLabel == null) 0 else 1
            val labels = buildList {
                noneLabel?.let {
                    add(if (currentModelId.isNullOrBlank()) "$it ✓" else it)
                }
                models.forEach { model ->
                    val label = providerNameMap[model.providerId]?.takeIf { it.isNotBlank() }
                        ?.let { "${model.modelId} - $it" }
                        ?: model.modelId
                    add(if (model.id == currentModelId) "$label ✓" else label)
                }
            }
            val selectedIndex = if (currentModelId.isNullOrBlank() && noneLabel != null) {
                0
            } else {
                models.indexOfFirst { it.id == currentModelId }
                    .takeIf { it >= 0 }
                    ?.plus(offset)
                    ?: -1
            }
            showComposeChoiceListDialog(title, labels, selectedIndex = selectedIndex) { index ->
                if (index < offset) {
                    onSelected(null)
                } else {
                    onSelected(models[index - offset].id)
                }
                selectGroup(selectedGroup)
            }
        }

        private fun aiReadAloudModelRoutingSummary(): String {
            val role = modelLabel(AppConfig.aiReadAloudRoleModelConfig)
            val backup = optionalModelLabel(AppConfig.aiReadAloudRoleBackupModelId, getString(R.string.listen_no_backup))
            val audio = optionalModelLabel(AppConfig.aiReadAloudAudioModelId, getString(R.string.listen_audio_follows_role))
            return getString(R.string.listen_model_routing_summary, role, backup, AppConfig.aiReadAloudRoleFirstResponseTimeoutSeconds, audio)
        }

        private fun optionalModelLabel(modelId: String?, fallback: String): String {
            if (modelId.isNullOrBlank()) return fallback
            return modelLabel(AppConfig.aiModelConfigList.firstOrNull { it.id == modelId })
        }


        private fun modelLabel(model: io.legado.app.ui.main.ai.AiModelConfig?): String {
            model ?: return getString(R.string.listen_unconfigured)
            val providerName = AppConfig.aiProviderList.firstOrNull { it.id == model.providerId }
                ?.name
                ?.takeIf { it.isNotBlank() }
            return providerName?.let { "${model.modelId} - $it" } ?: model.modelId
        }

        private fun formatSpeechRate(value: Int): String {
            return ((value.coerceIn(0, 45) + 5) / 10f).toString()
        }

        private fun showAiRoleNumberDialog(
            title: String,
            value: Int,
            min: Int,
            max: Int,
            onValue: (Int) -> Unit
        ) {
            val displayTitle = when (max) {
                10 -> getString(R.string.listen_threads)
                40 -> getString(R.string.listen_batch_paragraphs)
                else -> title
            }
            showComposeNumberPickerDialog(
                title = displayTitle,
                value = value,
                minValue = min,
                maxValue = max,
                onValue = onValue
            )
        }

        private fun showLongTextInputDialog(
            title: String,
            hint: String,
            initialValue: String,
            maxLength: Int? = null,
            maxLengthMessage: String = "",
            minLines: Int,
            onValue: (String) -> Unit,
            neutralText: String? = null,
            onNeutral: (() -> Unit)? = null,
            validateContent: ((String) -> Boolean)? = null
        ) {
            showComposeTextInputDialog(
                title = title,
                hint = hint,
                initialValue = initialValue,
                neutralText = neutralText,
                minLines = minLines,
                maxLines = maxOf(minLines, 10),
                validateInput = { value ->
                    when {
                        maxLength != null && value.length > maxLength -> {
                            toastOnUi(maxLengthMessage)
                            false
                        }
                        validateContent?.invoke(value) == false -> false
                        else -> true
                    }
                },
                onPositive = onValue,
                onNeutral = onNeutral
            )
        }

        private fun showMultiRolePromptDialog() {
            showLongTextInputDialog(
                title = getString(R.string.listen_role_prompt),
                hint = getString(R.string.listen_role_prompt_hint),
                initialValue = AppConfig.aiReadAloudRolePrompt,
                maxLength = 4000,
                maxLengthMessage = getString(R.string.listen_prompt_length_limit),
                minLines = 6,
                onValue = {
                    AppConfig.aiReadAloudRolePrompt = it
                    updateAiRolePreferences()
                },
                neutralText = getString(R.string.listen_restore_default),
                onNeutral = {
                    AppConfig.aiReadAloudRolePrompt = ""
                    updateAiRolePreferences()
                }
            )
        }

        private fun showAutoCreateCharacterPromptDialog() {
            showLongTextInputDialog(
                title = getString(R.string.listen_character_prompt),
                hint = getString(R.string.listen_character_prompt_hint),
                initialValue = AppConfig.aiReadAloudAutoCreateCharacterPrompt,
                maxLength = 4000,
                maxLengthMessage = getString(R.string.listen_prompt_length_limit),
                minLines = 6,
                onValue = {
                    AppConfig.aiReadAloudAutoCreateCharacterPrompt = it
                    updateAiRolePreferences()
                },
                neutralText = getString(R.string.listen_restore_default),
                onNeutral = {
                    AppConfig.aiReadAloudAutoCreateCharacterPrompt = ""
                    updateAiRolePreferences()
                }
            )
        }

        private fun showBgmPromptDialog() {
            showLongTextInputDialog(
                title = getString(R.string.listen_music_prompt),
                hint = getString(R.string.listen_music_prompt_hint),
                initialValue = AppConfig.aiReadAloudBgmPrompt,
                maxLength = 4000,
                maxLengthMessage = getString(R.string.listen_prompt_length_limit),
                minLines = 6,
                onValue = {
                    AppConfig.aiReadAloudBgmPrompt = it
                    updateAiRolePreferences()
                },
                neutralText = getString(R.string.listen_restore_default),
                onNeutral = {
                    AppConfig.aiReadAloudBgmPrompt = ""
                    updateAiRolePreferences()
                }
            )
        }

        private fun showSoundEffectPromptDialog() {
            showLongTextInputDialog(
                title = getString(R.string.listen_effect_prompt),
                hint = getString(R.string.listen_effect_prompt_hint),
                initialValue = AppConfig.aiReadAloudSoundEffectPrompt,
                maxLength = 4000,
                maxLengthMessage = getString(R.string.listen_prompt_length_limit),
                minLines = 6,
                onValue = {
                    AppConfig.aiReadAloudSoundEffectPrompt = it
                    updateAiRolePreferences()
                },
                neutralText = getString(R.string.listen_restore_default),
                onNeutral = {
                    AppConfig.aiReadAloudSoundEffectPrompt = ""
                    updateAiRolePreferences()
                }
            )
        }

        private fun showMultiRolePreprocessRulesDialog() {
            val config = ReadAloudPreprocessRuleConfig.current()
            val items = listOf(
                getString(R.string.listen_quote_count, config.quotePairs.size),
                getString(R.string.listen_thought_count, config.thoughtCuePatterns.size),
                getString(R.string.listen_threshold_summary, config.dialogueMinLength, config.emphasisMaxLength),
                getString(R.string.listen_effect_cue_count, config.soundEffectCuePatterns.size),
                getString(R.string.listen_preprocess_trial),
                getString(R.string.listen_restore_default)
            )
            showComposeChoiceListDialog(getString(R.string.listen_preprocess), items) { index ->
                when (index) {
                    0 -> showPreprocessQuoteDialog(config)
                    1 -> showRuleListEditor(
                        title = getString(R.string.listen_thought_cues),
                        values = config.thoughtCuePatterns,
                        hint = getString(R.string.listen_thought_cues_hint),
                        onSave = { savePreprocessConfig(config.copy(thoughtCuePatterns = it)) }
                    )
                    2 -> showPreprocessThresholdDialog(config)
                    3 -> showSoundEffectRuleDialog(config)
                    4 -> showPreprocessTrialDialog()
                    5 -> {
                        AppConfig.aiReadAloudRolePreprocessRules = ""
                        updateAiRolePreferences()
                        toastOnUi(getString(R.string.listen_preprocess_reset))
                    }
                }
            }
        }

        private fun showPreprocessQuoteDialog(config: ReadAloudPreprocessRuleConfig) {
            showLongTextInputDialog(
                title = getString(R.string.listen_quote_rules),
                hint = getString(R.string.listen_quote_rules_hint),
                initialValue = config.quotePairs.joinToString("\n") { "${it.open} ${it.close}" },
                minLines = 6,
                onValue = { value ->
                    savePreprocessConfig(config.copy(quotePairs = parseQuotePairs(value)))
                },
                neutralText = getString(R.string.listen_sentence_punctuation),
                onNeutral = { showSentencePunctuationDialog(config) },
                validateContent = { value ->
                    if (parseQuotePairs(value).isEmpty()) {
                        toastOnUi(getString(R.string.listen_quote_pair_required))
                        false
                    } else {
                        true
                    }
                }
            )
        }

        private fun showSentencePunctuationDialog(config: ReadAloudPreprocessRuleConfig) {
            showComposeTextInputDialog(
                title = getString(R.string.listen_sentence_punctuation),
                hint = getString(R.string.listen_sentence_punctuation_hint),
                initialValue = config.sentencePunctuation,
                minLines = 1,
                maxLines = 1,
                validateInput = { value ->
                    if (value.trim().isBlank()) {
                        toastOnUi(getString(R.string.listen_sentence_punctuation_required))
                        false
                    } else {
                        true
                    }
                },
                onPositive = { value ->
                    savePreprocessConfig(config.copy(sentencePunctuation = value.trim()))
                }
            )
        }

        private fun showPreprocessThresholdDialog(config: ReadAloudPreprocessRuleConfig) {
            val items = listOf(
                getString(R.string.listen_min_dialogue_value, config.dialogueMinLength),
                getString(R.string.listen_max_emphasis_value, config.emphasisMaxLength),
                getString(R.string.listen_max_colon_cue_value, config.colonCueMaxLength),
                getString(R.string.listen_merge_quotes, getString(if (config.mergeCrossParagraphQuote) R.string.listen_enabled else R.string.listen_disabled)),
                getString(R.string.listen_effect_context_value, config.soundEffectContextChars)
            )
            showComposeChoiceListDialog(getString(R.string.listen_thresholds), items) { index ->
                when (index) {
                    0 -> showPreprocessNumberDialog(getString(R.string.listen_min_dialogue), config.dialogueMinLength, 1, 80) {
                        savePreprocessConfig(config.copy(dialogueMinLength = it))
                    }
                    1 -> showPreprocessNumberDialog(getString(R.string.listen_max_emphasis), config.emphasisMaxLength, 1, 80) {
                        savePreprocessConfig(config.copy(emphasisMaxLength = it))
                    }
                    2 -> showPreprocessNumberDialog(getString(R.string.listen_max_colon_cue), config.colonCueMaxLength, 1, 80) {
                        savePreprocessConfig(config.copy(colonCueMaxLength = it))
                    }
                    3 -> savePreprocessConfig(config.copy(mergeCrossParagraphQuote = !config.mergeCrossParagraphQuote))
                    4 -> showPreprocessNumberDialog(getString(R.string.listen_effect_context), config.soundEffectContextChars, 8, 120) {
                        savePreprocessConfig(config.copy(soundEffectContextChars = it))
                    }
                }
            }
        }

        private fun showSoundEffectRuleDialog(config: ReadAloudPreprocessRuleConfig) {
            val items = listOf(
                getString(R.string.listen_effect_cue_count, config.soundEffectCuePatterns.size),
                getString(R.string.listen_effect_exclusion_count, config.soundEffectExcludePatterns.size),
                getString(R.string.listen_effect_context_value, config.soundEffectContextChars)
            )
            showComposeChoiceListDialog(getString(R.string.listen_effect_filter), items) { index ->
                when (index) {
                    0 -> showRuleListEditor(
                        title = getString(R.string.listen_effect_cues),
                        values = config.soundEffectCuePatterns,
                        hint = getString(R.string.listen_effect_cues_hint),
                        onSave = { savePreprocessConfig(config.copy(soundEffectCuePatterns = it)) }
                    )
                    1 -> showRuleListEditor(
                        title = getString(R.string.listen_effect_exclusions),
                        values = config.soundEffectExcludePatterns,
                        hint = getString(R.string.listen_effect_exclusions_hint),
                        onSave = { savePreprocessConfig(config.copy(soundEffectExcludePatterns = it)) }
                    )
                    2 -> showPreprocessNumberDialog(getString(R.string.listen_effect_context), config.soundEffectContextChars, 8, 120) {
                        savePreprocessConfig(config.copy(soundEffectContextChars = it))
                    }
                }
            }
        }

        private fun showRuleListEditor(
            title: String,
            values: List<String>,
            hint: String,
            onSave: (List<String>) -> Unit
        ) {
            showLongTextInputDialog(
                title = title,
                hint = hint,
                initialValue = values.joinToString("\n"),
                minLines = 8,
                onValue = { value -> onSave(parseRuleItems(value)) },
                validateContent = { value ->
                    if (parseRuleItems(value).isEmpty()) {
                        toastOnUi(getString(R.string.listen_rule_required))
                        false
                    } else {
                        true
                    }
                }
            )
        }

        private fun showPreprocessNumberDialog(
            title: String,
            value: Int,
            min: Int,
            max: Int,
            onValue: (Int) -> Unit
        ) {
            showComposeNumberPickerDialog(
                title = title,
                value = value,
                minValue = min,
                maxValue = max,
                onValue = onValue
            )
        }

        private fun showPreprocessTrialDialog() {
            val sample = """
                江艳凑在杨间身边小心翼翼地问道：
                “那栋房子真的有鬼啊？”
                门轴忽然吱呀一声响了起来。
                他心道：“事情不太对。”
            """.trimIndent()
            showComposeTextInputDialog(
                title = getString(R.string.listen_trial_title),
                hint = getString(R.string.listen_trial_hint),
                initialValue = sample,
                minLines = 10,
                maxLines = 14,
                validateInput = { value ->
                    if (value.isBlank()) {
                        toastOnUi(getString(R.string.listen_trial_required))
                        false
                    } else {
                        true
                    }
                },
                onPositive = { showPreprocessTrialResult(it) }
            )
        }

        private fun showPreprocessTrialResult(text: String) {
            val paragraphs = text.lines().map { it.trim() }.filter { it.isNotBlank() }
            val roleResult = ReadAloudRolePreprocessor.process(paragraphs)
            val sfxResult = ReadAloudSoundEffectPreprocessor.process(paragraphs)
            val message = buildString {
                appendLine(getString(R.string.listen_trial_role_count, roleResult.units.size))
                roleResult.units.take(40).forEachIndexed { index, unit ->
                    append(index + 1)
                    append(". ")
                    append(unit.kind)
                    append(" · ")
                    append(if (unit.needsAi) getString(R.string.listen_trial_requires_ai) else unit.characterName.ifBlank { unit.roleType })
                    append(" · P")
                    append(unit.firstParagraphIndex + 1)
                    append(" · ")
                    appendLine(unit.text.replace('\n', ' ').take(80))
                }
                if (roleResult.units.size > 40) appendLine("……")
                appendLine()
                appendLine(getString(R.string.listen_trial_effect_count, sfxResult.candidates.size))
                sfxResult.candidates.take(30).forEachIndexed { index, item ->
                    append(index + 1)
                    append(". ")
                    append(item.cue)
                    append(" · P")
                    append(item.paragraphIndex + 1)
                    append(" · ")
                    appendLine(item.context.take(80))
                }
            }.take(6000)
            showComposeConfirmDialog(
                title = getString(R.string.listen_trial_result),
                message = message,
                showNegative = false,
                messageInContent = true,
                onPositive = {}
            )
        }

        private fun savePreprocessConfig(config: ReadAloudPreprocessRuleConfig) {
            val json = config.toJsonString()
            if (json.length > 8000) {
                toastOnUi(getString(R.string.listen_rules_length_limit))
                return
            }
            AppConfig.aiReadAloudRolePreprocessRules = json
            updateAiRolePreferences()
            toastOnUi(getString(R.string.listen_rules_saved))
        }

        private fun parseQuotePairs(value: String): List<ReadAloudQuotePair> {
            return value.lineSequence()
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .mapNotNull { line ->
                    val parts = line.split(Regex("\\s+")).filter { it.isNotBlank() }
                    when {
                        parts.size >= 2 -> ReadAloudQuotePair(parts[0].take(1), parts[1].take(1))
                        line.length >= 2 -> ReadAloudQuotePair(line.take(1), line.takeLast(1))
                        else -> null
                    }
                }
                .distinct()
                .toList()
        }

        private fun parseRuleItems(value: String): List<String> {
            return value.lineSequence()
                .flatMap { it.split(',', '，', '、').asSequence() }
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
                .toList()
        }


    }
}
