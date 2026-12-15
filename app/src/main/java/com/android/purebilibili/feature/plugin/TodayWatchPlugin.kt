package com.android.purebilibili.feature.plugin

import com.android.purebilibili.core.plugin.BuiltinPluginIds

import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppHorizontalDivider

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.Alignment
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.components.AppFilterChip
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.plugin.sdk.PluginCapability
import com.android.purebilibili.plugin.sdk.PluginCapabilityManifest
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.plugin.PluginStore
import com.android.purebilibili.core.plugin.BuiltinPlugin
import com.android.purebilibili.plugin.sdk.RecommendationAction
import com.android.purebilibili.plugin.sdk.RecommendationCreatorSignal
import com.android.purebilibili.plugin.sdk.RecommendationGroup
import com.android.purebilibili.plugin.sdk.RecommendationGroupItem
import com.android.purebilibili.plugin.sdk.RecommendationMode
import com.android.purebilibili.plugin.sdk.RecommendationPluginApi
import com.android.purebilibili.plugin.sdk.RecommendationRequest
import com.android.purebilibili.plugin.sdk.RecommendationResult
import com.android.purebilibili.plugin.sdk.RecommendationStrategy
import com.android.purebilibili.plugin.sdk.RecommendedVideo
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.data.repository.watchHistoryAccountScope
import com.android.purebilibili.core.store.TodayWatchFeedbackSnapshot
import com.android.purebilibili.core.store.TodayWatchFeedbackStore
import com.android.purebilibili.core.store.TodayWatchProfileStore
import com.android.purebilibili.core.store.resolveDislikedCreatorName
import com.android.purebilibili.core.store.withoutDislikedCreator
import com.android.purebilibili.core.store.withoutDislikedKeyword
import com.android.purebilibili.core.store.withoutDislikedVideo
import com.android.purebilibili.core.ui.AppChromeSizeTokens
import com.android.purebilibili.core.ui.components.AppSwitchPreference
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.feature.home.TodayWatchCreatorSignal
import com.android.purebilibili.feature.home.TodayWatchMode
import com.android.purebilibili.feature.home.TodayWatchPenaltySignals
import com.android.purebilibili.feature.home.buildTodayWatchPlan
import com.android.purebilibili.feature.home.components.BottomBarLiquidSegmentedControl
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.ViewList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import top.yukonga.miuix.kmp.blur.Backdrop as MiuixBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.util.localizedString
import com.android.purebilibili.core.ui.AppDialogAction

private const val TAG = "TodayWatchPlugin"

@Serializable
enum class TodayWatchPluginMode {
    RELAX,
    LEARN
}

@Serializable
enum class TodayWatchCandidatePoolMode {
    LOCAL,
    EXPANDED
}

@Serializable
data class TodayWatchPluginConfig(
    val currentMode: TodayWatchPluginMode = TodayWatchPluginMode.RELAX,
    val recommendationStrategy: RecommendationStrategy = RecommendationStrategy.BALANCED,
    val candidatePoolMode: TodayWatchCandidatePoolMode = TodayWatchCandidatePoolMode.LOCAL,
    val upRankLimit: Int = 5,
    val queueBuildLimit: Int = 20,
    val queuePreviewLimit: Int = 6,
    val historySampleLimit: Int = 80,
    val linkEyeCareSignal: Boolean = true,
    val showUpRank: Boolean = true,
    val showReasonHint: Boolean = true,
    val enableWaterfallAnimation: Boolean = true,
    val waterfallExponent: Float = 1.38f,
    val collapsed: Boolean = false,
    val refreshTriggerToken: Long = 0L
)

class TodayWatchPlugin : BuiltinPlugin, RecommendationPluginApi<VideoItem>, TodayWatchControls {

    override val id: String = BuiltinPluginIds.TODAY_WATCH
    override val name: String get() = localizedString(R.string.w15_tw_name, "今日推荐单")
    override val description: String get() = localizedString(R.string.w15_tw_desc, "本地分析观看历史，生成可定制推荐队列")
    override val version: String = "1.1.0"
    override val author: String get() = localizedString(R.string.w15_author_bilipai, "BiliPai项目组")
    override val icon: ImageVector = Icons.Outlined.ViewList
    override val capabilityManifest: PluginCapabilityManifest = PluginCapabilityManifest(
        pluginId = id,
        displayName = name,
        version = version,
        apiVersion = 1,
        entryClassName = "com.android.purebilibili.feature.plugin.TodayWatchPlugin",
        capabilities = setOf(
            PluginCapability.RECOMMENDATION_CANDIDATES,
            PluginCapability.LOCAL_HISTORY_READ,
            PluginCapability.LOCAL_FEEDBACK_READ
        )
    )

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var config: TodayWatchPluginConfig = TodayWatchPluginConfig()
    private val _configState = MutableStateFlow(config)
    override val configState: StateFlow<TodayWatchPluginConfig> = _configState.asStateFlow()

    override suspend fun onEnable() {
        loadConfigSuspend()
        TodayWatchProfileStore.setCollectionEnabled(true)
        Logger.d(TAG, "今日推荐单插件已启用")
    }

    override suspend fun onDisable() {
        TodayWatchProfileStore.setCollectionEnabled(false)
        Logger.d(TAG, "今日推荐单插件已禁用")
    }

    private fun updateConfig(transform: (TodayWatchPluginConfig) -> TodayWatchPluginConfig) {
        val updated = normalizeConfig(transform(config))
        if (updated == config) return
        config = updated
        _configState.value = updated
        saveConfig()
    }

    override fun setCurrentMode(mode: TodayWatchPluginMode) {
        updateConfig { it.copy(currentMode = mode) }
    }

    override fun setCollapsed(collapsed: Boolean) {
        updateConfig { it.copy(collapsed = collapsed) }
    }

    override fun setRecommendationStrategy(strategy: RecommendationStrategy) {
        updateConfig { it.copy(recommendationStrategy = strategy) }
    }

    override fun buildRecommendations(request: RecommendationRequest<VideoItem>): RecommendationResult<VideoItem> {
        val plan = buildTodayWatchPlan(
            historyVideos = request.historyVideos,
            candidateVideos = request.candidateVideos,
            mode = request.mode.toTodayWatchMode(),
            eyeCareNightActive = request.sceneSignals.eyeCareNightActive,
            nowEpochSec = request.sceneSignals.nowEpochSec,
            upRankLimit = request.groupLimit,
            queueLimit = request.queueLimit,
            strategy = request.strategy,
            creatorSignals = request.creatorSignals.map { it.toTodayWatchCreatorSignal() },
            penaltySignals = TodayWatchPenaltySignals(
                consumedBvids = request.feedbackSignals.consumedBvids,
                dislikedBvids = request.feedbackSignals.dislikedBvids,
                dislikedCreatorMids = request.feedbackSignals.dislikedCreatorMids,
                dislikedKeywords = request.feedbackSignals.dislikedKeywords
            )
        )
        return RecommendationResult(
            sourcePluginId = id,
            mode = request.mode,
            items = plan.videoQueue.map { video ->
                RecommendedVideo(
                    video = video,
                    score = plan.scoreByBvid[video.bvid] ?: 0.0,
                    confidence = plan.confidenceByBvid[video.bvid] ?: 0f,
                    explanation = plan.explanationByBvid[video.bvid].orEmpty(),
                    actions = listOf(
                        RecommendationAction(
                            id = "open",
                            label = localizedString(R.string.w15_play, "播放"),
                            targetBvid = video.bvid
                        )
                    )
                )
            },
            groups = listOf(
                RecommendationGroup(
                    id = "preferred_creators",
                    title = localizedString(R.string.w15_tw_pref_up, "偏好 UP"),
                    items = plan.upRanks.map { rank ->
                        RecommendationGroupItem(
                            id = rank.mid.toString(),
                            title = rank.name,
                            subtitle = localizedString(R.string.w15_tw_watches_fmt, "${rank.watchCount} 次观看", rank.watchCount),
                            score = rank.score,
                            watchCount = rank.watchCount
                        )
                    }
                )
            ),
            historySampleCount = plan.historySampleCount,
            sceneSignals = request.sceneSignals,
            generatedAt = plan.generatedAt
        )
    }

    private suspend fun clearPersonalizationData(account: AccountSessionIdentity, historyMid: Long): Boolean {
        val context = PluginManager.getContext()
        return try {
            val cleared = withContext(Dispatchers.IO) {
                if (!TodayWatchProfileStore.clear(context, account, historyMid)) return@withContext false
                if (account != TokenManager.accountIdentity.value) return@withContext false
                TodayWatchFeedbackStore.clear(context)
            }
            if (cleared) updateConfig { it.copy(refreshTriggerToken = System.currentTimeMillis()) }
            cleared
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.e(TAG, "清空画像失败", e)
            false
        }
    }

    fun undoDislikedCreator(creatorMid: Long) {
        if (creatorMid <= 0L) return
        mutateFeedback { it.withoutDislikedCreator(creatorMid) }
    }

    fun undoDislikedVideo(bvid: String) {
        if (bvid.isBlank()) return
        mutateFeedback { it.withoutDislikedVideo(bvid) }
    }

    fun undoDislikedKeyword(keyword: String) {
        if (keyword.isBlank()) return
        mutateFeedback { it.withoutDislikedKeyword(keyword) }
    }

    private fun mutateFeedback(transform: (TodayWatchFeedbackSnapshot) -> TodayWatchFeedbackSnapshot) {
        ioScope.launch {
            try {
                val context = PluginManager.getContext()
                val updated = transform(TodayWatchFeedbackStore.getSnapshot(context))
                TodayWatchFeedbackStore.saveSnapshot(context, updated)
                updateConfig { current ->
                    current.copy(refreshTriggerToken = System.currentTimeMillis())
                }
            } catch (e: Exception) {
                Logger.e(TAG, "更新负反馈失败", e)
            }
        }
    }

    private suspend fun loadConfigSuspend() {
        try {
            val context = PluginManager.getContext()
            val json = PluginStore.getConfigJson(context, id)
            config = if (json.isNullOrBlank()) {
                TodayWatchPluginConfig()
            } else {
                normalizeConfig(Json.decodeFromString(json))
            }
            _configState.value = config
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.e(TAG, "加载配置失败", e)
            config = TodayWatchPluginConfig()
            _configState.value = config
        }
    }

    private fun saveConfig() {
        ioScope.launch {
            try {
                val context = PluginManager.getContext()
                PluginStore.setConfigJson(context, id, Json.encodeToString(config))
            } catch (e: Exception) {
                Logger.e(TAG, "保存配置失败", e)
            }
        }
    }

    private fun normalizeConfig(source: TodayWatchPluginConfig): TodayWatchPluginConfig {
        val upRankLimit = source.upRankLimit.coerceIn(1, 12)
        val queueBuildLimit = source.queueBuildLimit.coerceIn(6, 40)
        val queuePreviewLimit = source.queuePreviewLimit.coerceIn(3, 12).coerceAtMost(queueBuildLimit)
        return source.copy(
            upRankLimit = upRankLimit,
            queueBuildLimit = queueBuildLimit,
            queuePreviewLimit = queuePreviewLimit,
            historySampleLimit = source.historySampleLimit.coerceIn(20, 120),
            waterfallExponent = source.waterfallExponent.coerceIn(1.0f, 2.2f)
        )
    }

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    override fun SettingsContent() {
        val context = LocalContext.current
        val configSnapshot by configState.collectAsStateWithLifecycle()
        var uiConfig by remember { mutableStateOf(configSnapshot) }
        val plugins by PluginManager.pluginsFlow.collectAsStateWithLifecycle()
        val enabled = plugins.any { it.plugin.id == id && it.enabled }
        val account by TokenManager.accountIdentity.collectAsStateWithLifecycle()
        val scope = rememberCoroutineScope()
        var feedbackSnapshot by remember(enabled, account) { mutableStateOf(TodayWatchFeedbackSnapshot()) }
        var resetHistoryMid by remember(account) { mutableStateOf<Long?>(null) }
        var clearing by remember(account) { mutableStateOf(false) }
        var resetMessage by remember(account) { mutableStateOf<String?>(null) }
        var creatorSignals by remember(enabled, account) {
            mutableStateOf<List<com.android.purebilibili.core.store.CreatorSignalSnapshot>>(emptyList())
        }

        LaunchedEffect(Unit) { loadConfigSuspend() }
        LaunchedEffect(configSnapshot) { uiConfig = configSnapshot }
        LaunchedEffect(enabled, account, configSnapshot.refreshTriggerToken, clearing) {
            if (!enabled || clearing) return@LaunchedEffect
            val (loadedFeedback, loadedSignals) = withContext(Dispatchers.IO) {
                TodayWatchFeedbackStore.getSnapshot(context) to
                    TodayWatchProfileStore.getCreatorSignals(context, limit = 5)
            }
            feedbackSnapshot = loadedFeedback
            creatorSignals = loadedSignals
        }

        fun commit(next: TodayWatchPluginConfig) {
            updateConfig { next }
        }

        val settingsBackdropSource = com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource()
        val settingsBackdrop = settingsBackdropSource.backdrop
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .then(settingsBackdropSource.modifier)
                    .background(MaterialTheme.colorScheme.background),
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
            AppText(
                text = stringResource(R.string.w15_tw_default_mode),
                style = MaterialTheme.typography.titleSmall,
                color = AppContentColors.accent()
            )
            TodayWatchPluginModeSegmentedControl(
                selectedMode = uiConfig.currentMode,
                onModeChange = { mode -> commit(uiConfig.copy(currentMode = mode)) },
                modifier = Modifier.fillMaxWidth(),
                miuixBackdrop = settingsBackdrop,
            )

            AppText(stringResource(R.string.w15_tw_strategy), style = com.android.purebilibili.core.ui.appSectionLabelTextStyle())
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    RecommendationStrategy.BALANCED to stringResource(R.string.w15_tw_strat_bal),
                    RecommendationStrategy.AFFINITY to stringResource(R.string.w15_tw_strat_aff),
                    RecommendationStrategy.EXPLORE to stringResource(R.string.w15_tw_strat_exp)
                ).forEach { (strategy, label) ->
                    AppFilterChip(
                        selected = uiConfig.recommendationStrategy == strategy,
                        onClick = { commit(uiConfig.copy(recommendationStrategy = strategy)) },
                        label = { AppText(label) }
                    )
                }
            }
            AppText(
                text = stringResource(
                    when (uiConfig.recommendationStrategy) {
                        RecommendationStrategy.BALANCED -> R.string.w15_tw_strat_bal_sub
                        RecommendationStrategy.AFFINITY -> R.string.w15_tw_strat_aff_sub
                        RecommendationStrategy.EXPLORE -> R.string.w15_tw_strat_exp_sub
                    }
                ),
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText()
            )

            AppText(stringResource(R.string.w15_tw_pool_scope), style = com.android.purebilibili.core.ui.appSectionLabelTextStyle())
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    TodayWatchCandidatePoolMode.LOCAL to stringResource(R.string.w15_tw_pool_local),
                    TodayWatchCandidatePoolMode.EXPANDED to stringResource(R.string.w15_tw_pool_exp)
                ).forEach { (poolMode, label) ->
                    AppFilterChip(
                        selected = uiConfig.candidatePoolMode == poolMode,
                        onClick = { commit(uiConfig.copy(candidatePoolMode = poolMode)) },
                        label = { AppText(label) }
                    )
                }
            }
            AppText(
                text = if (uiConfig.candidatePoolMode == TodayWatchCandidatePoolMode.EXPANDED) {
                    stringResource(R.string.w15_tw_pool_exp_sub)
                } else {
                    stringResource(R.string.w15_tw_pool_local_sub)
                },
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText()
            )

            AppHorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            AppText(
                text = stringResource(R.string.w15_tw_scale),
                style = MaterialTheme.typography.titleSmall,
                color = AppContentColors.accent()
            )
            AppText(stringResource(R.string.w15_tw_up_rank_count), style = com.android.purebilibili.core.ui.appSectionLabelTextStyle())
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(3, 5, 8, 10).forEach { value ->
                    AppFilterChip(
                        selected = uiConfig.upRankLimit == value,
                        onClick = { commit(uiConfig.copy(upRankLimit = value)) },
                        label = { AppText(stringResource(R.string.w15_ad_count_items_fmt, value)) }
                    )
                }
            }

            AppText(stringResource(R.string.w15_tw_queue_len), style = com.android.purebilibili.core.ui.appSectionLabelTextStyle())
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(12, 20, 30, 40).forEach { value ->
                    AppFilterChip(
                        selected = uiConfig.queueBuildLimit == value,
                        onClick = {
                            val preview = uiConfig.queuePreviewLimit.coerceAtMost(value)
                            commit(uiConfig.copy(queueBuildLimit = value, queuePreviewLimit = preview))
                        },
                        label = { AppText(stringResource(R.string.w15_count_records_fmt, value)) }
                    )
                }
            }

            AppText(stringResource(R.string.w15_tw_card_items), style = com.android.purebilibili.core.ui.appSectionLabelTextStyle())
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(4, 6, 8, 10).forEach { value ->
                    val clamped = value.coerceAtMost(uiConfig.queueBuildLimit)
                    AppFilterChip(
                        selected = uiConfig.queuePreviewLimit == clamped,
                        onClick = { commit(uiConfig.copy(queuePreviewLimit = clamped)) },
                        label = { AppText(stringResource(R.string.w15_count_records_fmt, clamped)) }
                    )
                }
            }

            AppText(stringResource(R.string.w15_tw_hist_samples), style = com.android.purebilibili.core.ui.appSectionLabelTextStyle())
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(40, 80, 120).forEach { value ->
                    AppFilterChip(
                        selected = uiConfig.historySampleLimit == value,
                        onClick = { commit(uiConfig.copy(historySampleLimit = value)) },
                        label = { AppText(stringResource(R.string.w15_count_records_fmt, value)) }
                    )
                }
            }

            AppHorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            AppSwitchPreference(
                icon = Icons.Outlined.AutoAwesome,
                title = stringResource(R.string.w15_tw_link_eyecare),
                subtitle = stringResource(R.string.w15_tw_link_eyecare_sub),
                checked = uiConfig.linkEyeCareSignal,
                onCheckedChange = { enabled -> commit(uiConfig.copy(linkEyeCareSignal = enabled)) }
            )

            AppSwitchPreference(
                icon = Icons.Outlined.Lightbulb,
                title = stringResource(R.string.w15_tw_show_mode_note),
                subtitle = stringResource(R.string.w15_tw_show_mode_note_sub),
                checked = uiConfig.showReasonHint,
                onCheckedChange = { enabled -> commit(uiConfig.copy(showReasonHint = enabled)) }
            )

            AppSwitchPreference(
                icon = Icons.Outlined.ViewList,
                title = stringResource(R.string.w15_tw_show_up_rank),
                subtitle = stringResource(R.string.w15_tw_show_up_rank_sub),
                checked = uiConfig.showUpRank,
                onCheckedChange = { enabled -> commit(uiConfig.copy(showUpRank = enabled)) }
            )

            AppSwitchPreference(
                icon = Icons.Outlined.AutoAwesome,
                title = stringResource(R.string.w15_tw_waterfall_anim),
                subtitle = stringResource(R.string.w15_tw_waterfall_anim_sub),
                checked = uiConfig.enableWaterfallAnimation,
                onCheckedChange = { enabled -> commit(uiConfig.copy(enableWaterfallAnimation = enabled)) }
            )

            if (uiConfig.enableWaterfallAnimation) {
                Spacer(modifier = Modifier.height(4.dp))
                AppText(stringResource(R.string.w15_tw_anim_curve), style = com.android.purebilibili.core.ui.appSectionLabelTextStyle())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        1.2f to stringResource(R.string.w15_tw_curve_gentle),
                        1.38f to stringResource(R.string.w15_tw_curve_std),
                        1.6f to stringResource(R.string.w15_tw_curve_clear),
                        1.9f to stringResource(R.string.w15_tw_curve_strong)
                    ).forEach { (value, label) ->
                        AppFilterChip(
                            selected = kotlin.math.abs(uiConfig.waterfallExponent - value) < 0.01f,
                            onClick = { commit(uiConfig.copy(waterfallExponent = value)) },
                            label = { AppText(label) }
                        )
                    }
                }
            }

            AppHorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            if (enabled) {
                val insightState = remember(uiConfig.currentMode, feedbackSnapshot, creatorSignals) {
                    buildTodayWatchTasteInsightState(uiConfig.currentMode, feedbackSnapshot, creatorSignals)
                }
                TodayWatchTasteInsightSection(
                    state = insightState,
                    feedbackSnapshot = feedbackSnapshot,
                    onUndoCreator = { mid ->
                        feedbackSnapshot = feedbackSnapshot.withoutDislikedCreator(mid)
                        undoDislikedCreator(mid)
                    },
                    onUndoVideo = { bvid ->
                        feedbackSnapshot = feedbackSnapshot.withoutDislikedVideo(bvid)
                        undoDislikedVideo(bvid)
                    },
                    onUndoKeyword = { keyword ->
                        feedbackSnapshot = feedbackSnapshot.withoutDislikedKeyword(keyword)
                        undoDislikedKeyword(keyword)
                    },
                )
            } else {
                AppText(
                    text = stringResource(R.string.w15_tw_learning_disabled),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
            }

            AppHorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            AppText(
                text = stringResource(R.string.w15_tw_maint),
                style = MaterialTheme.typography.titleSmall,
                color = AppContentColors.accent()
            )
            AppText(
                text = stringResource(R.string.w15_tw_maint_desc),
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText()
            )
            AppTextButton(
                enabled = !clearing,
                onClick = {
                    scope.launch {
                        resetHistoryMid = withContext(Dispatchers.IO) {
                            watchHistoryAccountScope().purposeMid ?: account.mid ?: 0L
                        }
                    }
                }
            ) {
                AppText(stringResource(R.string.w15_tw_clear_profile_btn))
            }

            if (!resetMessage.isNullOrBlank()) {
                AppText(
                    text = resetMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.accent()
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            AppText(
                text = stringResource(R.string.w15_tw_privacy_note),
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText()
            )
            }
        }

        val historyMid = resetHistoryMid
        if (historyMid != null) {
            AppAlertDialog(
                onDismissRequest = { resetHistoryMid = null },
                title = { AppText(stringResource(R.string.w15_tw_clear_dialog_title)) },
                text = { AppText(stringResource(R.string.w15_tw_clear_dialog_desc)) },
                confirmButton = {
                    AppDialogAction(
                        onClick = {
                            resetHistoryMid = null
                            clearing = true
                            resetMessage = null
                            scope.launch {
                                try {
                                    val cleared = clearPersonalizationData(account, historyMid)
                                    if (cleared) {
                                        feedbackSnapshot = TodayWatchFeedbackSnapshot()
                                        creatorSignals = emptyList()
                                    }
                                    resetMessage = context.getString(
                                        if (cleared) R.string.w15_tw_cleared_msg else R.string.settings_cache_clear_failed
                                    )
                                } finally {
                                    clearing = false
                                }
                            }
                        }
                    ) {
                        AppText(stringResource(R.string.w15_confirm))
                    }
                },
                dismissButton = {
                    AppDialogAction(onClick = { resetHistoryMid = null }) {
                        AppText(stringResource(R.string.w15_cancel))
                    }
                }
            )
        }
    }

}

@Composable
private fun TodayWatchPluginModeSegmentedControl(
    selectedMode: TodayWatchPluginMode,
    onModeChange: (TodayWatchPluginMode) -> Unit,
    modifier: Modifier = Modifier,
    miuixBackdrop: MiuixBackdrop? = null,
) {
    val modes = TodayWatchPluginMode.entries
    val selectedIndex = modes.indexOf(selectedMode).coerceAtLeast(0)
    val labels = modes.map { mode ->
        stringResource(if (mode == TodayWatchPluginMode.RELAX) R.string.w15_tw_mode_relax else R.string.w15_tw_mode_learn)
    }
    BottomBarLiquidSegmentedControl(
        // Glass indicator fills the measured slot; native geometry keeps its defaults.
        liquidGlassAdaptIndicatorToLabel = !com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled,
        centerGlassContent = true,
        centerNativeContent = true,
        items = labels,
        selectedIndex = selectedIndex,
        onSelected = { index ->
            modes.getOrNull(index)?.takeIf { it != selectedMode }?.let(onModeChange)
        },
        modifier = modifier.wrapContentWidth(Alignment.CenterHorizontally),
        itemWidth = if (com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled) null else 120.dp,
        height = AppChromeSizeTokens.BottomBarMatchedSegmentedControlHeightDp.dp,
        indicatorHeight = AppChromeSizeTokens.BottomBarMatchedSegmentedIndicatorHeightDp.dp,
        labelFontSize = com.android.purebilibili.core.ui.appTabLabelFontSize(),
        containerHorizontalPadding = 4.dp,
        containerVerticalPadding = 4.dp,
        miuixBackdrop = miuixBackdrop,
        liquidGlassEffectsEnabled = true,
        tapPressRefractionEnabled = true,
        dragSelectionEnabled = true,
        preferInlineContentStyle = false
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TodayWatchTasteInsightSection(
    state: TodayWatchTasteInsightState,
    feedbackSnapshot: TodayWatchFeedbackSnapshot,
    onUndoCreator: (Long) -> Unit,
    onUndoVideo: (String) -> Unit,
    onUndoKeyword: (String) -> Unit,
) {
    AppText(
        text = stringResource(R.string.w15_tw_basis),
        style = MaterialTheme.typography.titleSmall,
        color = AppContentColors.accent()
    )
    AppText(
        text = "${state.modeTitle}：${state.modeSummary}",
        style = MaterialTheme.typography.bodySmall,
        color = AppContentColors.secondaryText()
    )

    if (state.preferredCreators.isNotEmpty()) {
        AppText(stringResource(R.string.w15_tw_recent_pref_ups), style = com.android.purebilibili.core.ui.appSectionLabelTextStyle())
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            state.preferredCreators.forEach { signal ->
                AppFilterChip(
                    selected = false,
                    onClick = {},
                    label = { AppText("${signal.label} · ${signal.value}") }
                )
            }
        }
    }

    AppText(stringResource(R.string.w15_tw_recent_dislikes), style = com.android.purebilibili.core.ui.appSectionLabelTextStyle())
    val recentVideos = remember(feedbackSnapshot.recentDislikedVideos) {
        feedbackSnapshot.recentDislikedVideos
            .sortedByDescending { it.dislikedAtMillis }
            .take(8)
    }
    if (recentVideos.isEmpty()) {
        AppText(
            text = stringResource(R.string.w15_tw_no_dislikes),
            style = MaterialTheme.typography.bodySmall,
            color = AppContentColors.secondaryText()
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            recentVideos.forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        AppText(
                            text = item.title.ifBlank { item.bvid },
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.primaryText(),
                        )
                        AppText(
                            text = item.creatorName.ifBlank {
                                if (item.creatorMid > 0L) stringResource(R.string.w15_up_mid_fmt, item.creatorMid) else stringResource(R.string.w15_unknown_up)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = AppContentColors.secondaryText(),
                        )
                    }
                    AppTextButton(onClick = { onUndoVideo(item.bvid) }) {
                        AppText(stringResource(R.string.w15_undo))
                    }
                }
            }
        }
    }

    if (feedbackSnapshot.dislikedCreatorMids.isNotEmpty()) {
        AppText(stringResource(R.string.w15_tw_muted_ups), style = com.android.purebilibili.core.ui.appSectionLabelTextStyle())
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            feedbackSnapshot.dislikedCreatorMids.forEach { mid ->
                val name = feedbackSnapshot.resolveDislikedCreatorName(mid)
                AppFilterChip(
                    selected = false,
                    onClick = { onUndoCreator(mid) },
                    label = { AppText(stringResource(R.string.w15_tw_restore_chip_fmt, name)) },
                )
            }
        }
    }

    if (feedbackSnapshot.dislikedKeywords.isNotEmpty()) {
        AppText(stringResource(R.string.w15_tw_downweighted_kws), style = com.android.purebilibili.core.ui.appSectionLabelTextStyle())
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            feedbackSnapshot.dislikedKeywords.forEach { keyword ->
                AppFilterChip(
                    selected = false,
                    onClick = { onUndoKeyword(keyword) },
                    label = { AppText(stringResource(R.string.w15_tw_remove_chip_fmt, keyword)) },
                )
            }
        }
    }
}

private fun RecommendationMode.toTodayWatchMode(): TodayWatchMode {
    return when (this) {
        RecommendationMode.RELAX -> TodayWatchMode.RELAX
        RecommendationMode.LEARN -> TodayWatchMode.LEARN
    }
}

private fun RecommendationCreatorSignal.toTodayWatchCreatorSignal(): TodayWatchCreatorSignal {
    return TodayWatchCreatorSignal(
        mid = mid,
        name = name,
        score = score,
        watchCount = watchCount
    )
}
