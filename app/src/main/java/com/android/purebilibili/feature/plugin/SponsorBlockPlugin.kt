// 文件路径: feature/plugin/SponsorBlockPlugin.kt
package com.android.purebilibili.feature.plugin

import com.android.purebilibili.core.plugin.BuiltinPluginIds

import com.android.purebilibili.core.ui.AppContentColors

import coil3.request.crossfade
import com.android.purebilibili.core.ui.components.AppHorizontalDivider

import com.android.purebilibili.core.ui.components.AppSegmentOption
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import com.android.purebilibili.core.ui.components.appCombinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
//  Material Icons
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.components.AppButton
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.content.FileProvider
import coil3.request.ImageRequest
import com.android.purebilibili.core.plugin.BuiltinPlugin
import com.android.purebilibili.core.plugin.SponsorBlockSessionApi
import com.android.purebilibili.plugin.sdk.PlayerPluginApi
import com.android.purebilibili.plugin.sdk.PluginCapability
import com.android.purebilibili.plugin.sdk.PluginCapabilityManifest
import com.android.purebilibili.core.plugin.PluginStore
import com.android.purebilibili.core.ui.components.*
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.util.rememberNotificationPermissionState
import com.android.purebilibili.data.model.response.SponsorBlockMarkerMode
import com.android.purebilibili.data.model.response.SponsorCategory
import com.android.purebilibili.data.model.response.SponsorSegment
import com.android.purebilibili.data.model.response.SponsorActionType
import com.android.purebilibili.data.model.response.SponsorProgressMarker
import com.android.purebilibili.data.repository.SponsorBlockRepository
import com.android.purebilibili.feature.settings.SettingsSingleChoicePreference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.io.File
import java.io.FileOutputStream
import com.android.purebilibili.core.ui.isMiuixNonGlassEnabled
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.util.localizedString
import com.android.purebilibili.core.ui.AppStatusPillBus

private const val TAG = "SponsorBlockPlugin"
private const val SPONSOR_BLOCK_RECENT_COVER_ASPECT_RATIO = 16f / 10f
private val PLUGIN_EVENT_TIME_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

internal fun normalizeSponsorSegments(
    segments: List<SponsorSegment>
): List<SponsorSegment> {
    return segments.asSequence()
        .filter { segment ->
            segment.startTimeMs >= 0L && (
                segment.endTimeMs > segment.startTimeMs ||
                    (segment.actionType == SponsorActionType.POI && segment.endTimeMs == segment.startTimeMs) ||
                    (segment.actionType == SponsorActionType.FULL &&
                        segment.startTimeMs == 0L && segment.endTimeMs == 0L)
                )
        }
        .sortedWith(compareByDescending<SponsorSegment> { it.locked }.thenByDescending { it.votes })
        .distinctBy { (it.category to it.actionType) to (it.startTimeMs to it.endTimeMs) }
        .distinctBy { it.UUID }
        .sortedWith(compareBy<SponsorSegment> { it.startTimeMs }.thenBy { it.endTimeMs })
        .toList()
}

internal fun resolveSponsorProgressMarkers(
    segments: List<SponsorSegment>,
    markerMode: SponsorBlockMarkerMode,
    categoryColors: Map<String, String> = emptyMap(),
    includeWholeVideo: Boolean = false,
): List<SponsorProgressMarker> {
    if (markerMode == SponsorBlockMarkerMode.OFF) return emptyList()
    return segments.asSequence()
        .filter { segment ->
            when (markerMode) {
                SponsorBlockMarkerMode.OFF -> false
                SponsorBlockMarkerMode.SPONSOR_ONLY -> segment.category == com.android.purebilibili.data.model.response.SponsorCategory.SPONSOR
                SponsorBlockMarkerMode.ALL_SKIPPABLE -> true
            }
        }
        .filter { includeWholeVideo || it.actionType != SponsorActionType.FULL }
        .map { segment ->
            SponsorProgressMarker(
                segmentId = segment.UUID,
                category = segment.category,
                startTimeMs = segment.startTimeMs,
                endTimeMs = segment.endTimeMs,
                colorHex = categoryColors[segment.category],
                source = segment.source,
                note = segment.note,
                actionType = segment.actionType,
                remoteServerBaseUrl = segment.remoteServerBaseUrl,
            )
        }
        .toList()
}

/** 保留不同的社区片段，本地片段补充社区没有覆盖的区间。 */
internal fun resolvePlaybackSponsorSegments(
    remoteSegments: List<SponsorSegment>,
    localSegments: List<SponsorSegment>,
    config: SponsorBlockConfig,
): List<SponsorSegment> {
    fun isEligible(segment: SponsorSegment): Boolean =
        config.behaviorFor(segment.category) != SponsorBlockSegmentBehavior.DISABLED

    val normalizedRemote = normalizeSponsorSegments(remoteSegments.filter(::isEligible))
    val validLocal = localSegments.filter(::isEligible).filter { segment ->
        segment.endTimeMs > segment.startTimeMs ||
            (segment.actionType == com.android.purebilibili.data.model.response.SponsorActionType.FULL &&
                segment.startTimeMs == 0L && segment.endTimeMs == 0L) ||
            segment.actionType == com.android.purebilibili.data.model.response.SponsorActionType.POI
    }
    if (normalizedRemote.isEmpty() && validLocal.isEmpty()) return emptyList()

    val priority: (SponsorSegment) -> Int = { seg ->
        when (seg.source) {
            com.android.purebilibili.data.model.response.SponsorSegmentSource.LOCAL_MANUAL,
            com.android.purebilibili.data.model.response.SponsorSegmentSource.LOCAL_CONFIRMED -> 100
            com.android.purebilibili.data.model.response.SponsorSegmentSource.LOCAL_UP_RULE -> 90
            com.android.purebilibili.data.model.response.SponsorSegmentSource.REMOTE,
            com.android.purebilibili.data.model.response.SponsorSegmentSource.LOCAL_COMMUNITY_BACKUP -> 80
            com.android.purebilibili.data.model.response.SponsorSegmentSource.LOCAL_CHAPTER -> 70
            com.android.purebilibili.data.model.response.SponsorSegmentSource.LOCAL_AI_SUMMARY -> 60
            com.android.purebilibili.data.model.response.SponsorSegmentSource.LOCAL_COMMENT -> 55
            com.android.purebilibili.data.model.response.SponsorSegmentSource.LOCAL_DANMAKU -> 50
            com.android.purebilibili.data.model.response.SponsorSegmentSource.LOCAL_SUBTITLE -> 45
            else -> 40
        }
    }

    val candidates = validLocal.sortedWith(
        compareByDescending<SponsorSegment> {
            it.isMarkerOnlyType || it.duration >= config.minimumSegmentDurationSeconds
        }
            .thenByDescending { priority(it) }
            .thenByDescending { it.locked }
            .thenByDescending { it.confidence }
            .thenByDescending { it.votes }
            .thenBy { it.startTimeMs }
    )

    val accepted = normalizedRemote.toMutableList()
    for (candidate in candidates) {
        if (candidate.actionType == com.android.purebilibili.data.model.response.SponsorActionType.POI) {
            val duplicatePoi = accepted.any { existing ->
                existing.actionType == com.android.purebilibili.data.model.response.SponsorActionType.POI &&
                    kotlin.math.abs(existing.startTimeMs - candidate.startTimeMs) <= 4_000L
            }
            if (!duplicatePoi) accepted += candidate
            continue
        }
        if (candidate.actionType == com.android.purebilibili.data.model.response.SponsorActionType.FULL &&
            candidate.startTimeMs == 0L && candidate.endTimeMs == 0L
        ) {
            if (accepted.none {
                    it.actionType == com.android.purebilibili.data.model.response.SponsorActionType.FULL &&
                        it.category == candidate.category
                }
            ) {
                accepted += candidate
            }
            continue
        }
        val overlapsAccepted = accepted.any { existing ->
            if (existing.actionType == com.android.purebilibili.data.model.response.SponsorActionType.POI ||
                (existing.actionType == com.android.purebilibili.data.model.response.SponsorActionType.FULL &&
                    existing.startTimeMs == 0L && existing.endTimeMs == 0L)
            ) {
                return@any false
            }
            val overlapStart = maxOf(existing.startTimeMs, candidate.startTimeMs)
            val overlapEnd = minOf(existing.endTimeMs, candidate.endTimeMs)
            val overlapMs = overlapEnd - overlapStart
            if (overlapMs <= 0L) return@any false
            val minLen = minOf(existing.endTimeMs - existing.startTimeMs, candidate.endTimeMs - candidate.startTimeMs)
            overlapMs >= 3_000L || (minLen > 0L && overlapMs.toFloat() / minLen.toFloat() >= 0.4f)
        }
        if (!overlapsAccepted) {
            accepted += candidate
        }
    }
    return accepted.sortedWith(compareBy<SponsorSegment> { it.startTimeMs }.thenBy { it.endTimeMs })
}

internal fun resetSkippedSegmentsForSeek(
    segments: List<SponsorSegment>,
    skippedIds: Set<String>,
    seekPositionMs: Long
): Set<String> {
    return skippedIds.filterTo(mutableSetOf()) { skippedId ->
        val segment = segments.firstOrNull { it.UUID == skippedId } ?: return@filterTo true
        seekPositionMs > segment.endTimeMs
    }
}

internal data class SponsorBlockAboutItemModel(
    val title: String,
    val subtitle: String?,
    val value: String?
)

internal fun resolveSponsorBlockAboutItemModel(): SponsorBlockAboutItemModel {
    return SponsorBlockAboutItemModel(
        title = localizedString(R.string.w15_sb_about, "关于空降助手"),
        subtitle = "BiliFlashDrop",
        value = null
    )
}

/**
 *  空降助手插件
 *
 * 基于 SponsorBlock 数据库自动跳过视频中的广告、赞助、片头片尾等片段。
 * 播放状态由 createSession 为每次播放独立创建；此定义只持有设置界面的配置。
 */
class SponsorBlockPlugin : BuiltinPlugin, PlayerPluginApi {

    override val id = BuiltinPluginIds.SPONSOR_BLOCK
    override val name: String get() = localizedString(R.string.w15_sb_plugin_name, "空降助手")
    override val description: String get() = localizedString(R.string.w15_sb_plugin_desc, "自动跳过视频中的广告、赞助、片头片尾等片段")
    override val version = "1.1.1"
    override val author: String get() = localizedString(R.string.w15_author_bilipai, "BiliPai项目组")
    override val icon: ImageVector = SponsorBlockEntryIcon
    override val capabilityManifest: PluginCapabilityManifest = PluginCapabilityManifest(
        pluginId = id,
        displayName = name,
        version = version,
        apiVersion = 1,
        entryClassName = "com.android.purebilibili.feature.plugin.SponsorBlockPlugin",
        capabilities = setOf(
            PluginCapability.PLAYER_STATE,
            PluginCapability.PLAYER_CONTROL,
            PluginCapability.NETWORK
        )
    )

    // 配置
    private var config: SponsorBlockConfig = SponsorBlockConfig.default().normalized()

    override suspend fun onEnable() {
        Logger.d(TAG, " 空降助手已启用")
    }

    override suspend fun onDisable() {
        Logger.d(TAG, "🔴 空降助手已禁用")
    }

    override fun createSession(): SponsorBlockSessionApi = SponsorBlockPlaybackSession()

    private suspend fun loadConfigSuspend(context: Context) {
        try {
            config = loadSponsorBlockConfig(context, config)
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Logger.e(TAG, "Failed to load config", error)
            config = config.normalized()
        }
    }

    @Composable
    override fun SettingsContent() {
        SponsorBlockSettingsContent(modifier = Modifier.padding(16.dp))
    }

    @Composable
    override fun SettingsContent(modifier: Modifier) {
        SponsorBlockSettingsContent(modifier = modifier)
    }

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun SponsorBlockSettingsContent(modifier: Modifier) {
        val context = LocalContext.current
        val uriHandler = LocalUriHandler.current
        val scope = rememberCoroutineScope()
        val neutralMiuix = isMiuixNonGlassEnabled()
        val preferenceIconColor = MaterialTheme.colorScheme.surfaceContainerHighest
        var markerMode by remember { mutableStateOf(config.markerMode) }
        var dataSourceMode by remember { mutableStateOf(config.dataSourceMode) }
        var localAutoDetectEnabled by remember { mutableStateOf(config.localAutoDetectEnabled) }
        var localDetectChaptersEnabled by remember { mutableStateOf(config.localDetectChaptersEnabled) }
        var localDetectAiSummaryEnabled by remember { mutableStateOf(config.localDetectAiSummaryEnabled) }
        var localDetectCommentsEnabled by remember { mutableStateOf(config.localDetectCommentsEnabled) }
        var localDetectSubtitlesEnabled by remember { mutableStateOf(config.localDetectSubtitlesEnabled) }
        var localDetectDanmakuEnabled by remember { mutableStateOf(config.localDetectDanmakuEnabled) }
        var localLowConfidenceManualOnly by remember { mutableStateOf(config.localLowConfidenceManualOnly) }
        var localLibrary by remember { mutableStateOf(LocalSponsorLibrary()) }
        var showLocalLibraryDialog by remember { mutableStateOf(false) }
        var showImportLocalDialog by remember { mutableStateOf(false) }
        var importJsonDraft by remember { mutableStateOf("") }
        var communityBackupCount by remember { mutableLongStateOf(0L) }
        var importingCommunityBackup by remember { mutableStateOf(false) }
        var confirmRemoveCommunityBackup by remember { mutableStateOf(false) }
        var showAddUpRuleDialog by remember { mutableStateOf(false) }
        var upMidDraft by remember { mutableStateOf("") }
        var upNameDraft by remember { mutableStateOf("") }
        var upIntroDraft by remember { mutableStateOf("0") }
        var upOutroDraft by remember { mutableStateOf("0") }
        var dailySummaryNotificationEnabled by remember { mutableStateOf(config.dailySummaryNotificationEnabled) }
        var dailySummaryNotificationPrefix by remember { mutableStateOf(config.dailySummaryNotificationPrefix) }
        var categorySettings by remember { mutableStateOf(resolveSponsorBlockCategorySettings(config)) }
        var communityTrackingEnabled by remember { mutableStateOf(config.communityTrackingEnabled) }
        var communityContributionEnabled by remember { mutableStateOf(config.communityContributionEnabled) }
        var skipToastEnabled by remember { mutableStateOf(config.skipToastEnabled) }
        var feedBadgeEnabled by remember { mutableStateOf(config.feedBadgeEnabled) }
        var serverStatus by remember { mutableStateOf<SponsorBlockRepository.ServerStatus?>(null) }
        var serverChecking by remember { mutableStateOf(false) }
        var serverCheckRequest by remember { mutableIntStateOf(0) }
        var lastNotifiedServerCheckRequest by remember { mutableIntStateOf(0) }
        var settingsLoaded by remember { mutableStateOf(false) }
        var showCategoryColorList by remember { mutableStateOf(false) }
        var communityUserInfo by remember { mutableStateOf<SponsorBlockRepository.CommunityUserInfo?>(null) }
        var showServerDialog by remember { mutableStateOf(false) }
        var serverDraft by remember { mutableStateOf(config.serverBaseUrl) }
        var showDurationDialog by remember { mutableStateOf(false) }
        var durationDraft by remember { mutableStateOf(config.minimumSegmentDurationSeconds.toString()) }
        var showCommunityUserDialog by remember { mutableStateOf(false) }
        var showRegenerateUserIdDialog by remember { mutableStateOf(false) }
        var userIdDraft by remember { mutableStateOf(config.userId) }
        var colorDialogCategory by remember { mutableStateOf<SponsorBlockCategorySetting?>(null) }
        var colorDraft by remember { mutableStateOf("") }
        var insightRecords by remember { mutableStateOf<List<SponsorBlockSkipRecord>>(emptyList()) }
        val aboutItem = remember { resolveSponsorBlockAboutItemModel() }
        val dataSourceOptions = remember {
            SponsorBlockDataSourceMode.entries.map { mode ->
                AppSegmentOption(
                    value = mode,
                    label = mode.label
                )
            }
        }
        val markerOptions = remember {
            SponsorBlockMarkerMode.entries.map { mode ->
                AppSegmentOption(
                    value = mode,
                    label = mode.label
                )
            }
        }
        val insightSummary = remember(insightRecords) {
            resolveSponsorBlockInsightSummary(
                records = insightRecords,
                dayStartMs = currentLocalDayStartMs()
            )
        }
        fun persistConfig(nextConfig: SponsorBlockConfig) {
            config = nextConfig.normalized()
            scope.launch {
                PluginStore.setConfigJson(context, id, Json.encodeToString(config))
                scheduleSponsorBlockDailySummary(context, config.dailySummaryNotificationEnabled)
            }
        }
        fun showNotificationToast(message: String) {
            AppStatusPillBus.showOrToast(context, message)
        }
        val communityBackupPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                importingCommunityBackup = true
                try {
                    communityBackupCount = LocalSponsorCommunityBackup.importFromUri(context, uri)
                    showNotificationToast(context.getString(R.string.w15_sb_imported_backup_fmt, communityBackupCount))
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    showNotificationToast(error.message ?: context.getString(R.string.w15_sb_import_backup_fail))
                } finally {
                    importingCommunityBackup = false
                }
            }
        }
        fun sendTestNotification() {
            val posted = postSponsorBlockTestNotification(context, config)
            showNotificationToast(context.getString(if (posted) R.string.w15_sb_test_sent else R.string.w15_sb_notif_off))
        }
        val notificationPermission = rememberNotificationPermissionState { granted ->
            if (granted) {
                sendTestNotification()
            } else {
                showNotificationToast(context.getString(R.string.w15_sb_notif_perm_off))
            }
        }

        // 加载配置
        LaunchedEffect(Unit) {
            loadConfigSuspend(context)
            markerMode = config.markerMode
            dataSourceMode = config.dataSourceMode
            localAutoDetectEnabled = config.localAutoDetectEnabled
            localDetectChaptersEnabled = config.localDetectChaptersEnabled
            localDetectAiSummaryEnabled = config.localDetectAiSummaryEnabled
            localDetectCommentsEnabled = config.localDetectCommentsEnabled
            localDetectSubtitlesEnabled = config.localDetectSubtitlesEnabled
            localDetectDanmakuEnabled = config.localDetectDanmakuEnabled
            localLowConfidenceManualOnly = config.localLowConfidenceManualOnly
            dailySummaryNotificationEnabled = config.dailySummaryNotificationEnabled
            dailySummaryNotificationPrefix = config.dailySummaryNotificationPrefix
            categorySettings = resolveSponsorBlockCategorySettings(config)
            communityTrackingEnabled = config.communityTrackingEnabled
            communityContributionEnabled = config.communityContributionEnabled
            skipToastEnabled = config.skipToastEnabled
            feedBadgeEnabled = config.feedBadgeEnabled
            userIdDraft = config.userId
            serverDraft = config.serverBaseUrl
            durationDraft = config.minimumSegmentDurationSeconds.toString()
            settingsLoaded = true
            insightRecords = SponsorBlockInsightStore.readRecords(context)
            localLibrary = LocalSponsorStore.getLibrary(context)
            scheduleSponsorBlockDailySummary(context, config.dailySummaryNotificationEnabled)
        }

        LaunchedEffect(settingsLoaded, dataSourceMode, config.serverBaseUrl, serverCheckRequest) {
            val requestId = serverCheckRequest
            serverStatus = null
            if (settingsLoaded && dataSourceMode != SponsorBlockDataSourceMode.LOCAL_ONLY) {
                serverChecking = true
                try {
                    val status = SponsorBlockRepository.checkServerStatus(config.serverBaseUrl)
                    serverStatus = status
                    if (requestId > 0 && requestId != lastNotifiedServerCheckRequest) {
                        lastNotifiedServerCheckRequest = requestId
                        showNotificationToast(
                            if (status.reachable) context.getString(R.string.w15_sb_server_saved_ok_fmt, status.message) else context.getString(R.string.w15_sb_server_saved_fail_fmt, status.message)
                        )
                    }
                } finally {
                    serverChecking = false
                }
            } else {
                serverChecking = false
            }
        }

        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SponsorBlockSettingsSection(
                title = stringResource(R.string.w15_sb_sec_source_engine),
                subtitle = dataSourceMode.description,
            ) {
                SettingsSingleChoicePreference(
                    icon = com.android.purebilibili.feature.settings.rememberSettingsSemanticIcon(
                        com.android.purebilibili.feature.settings.SettingsIconRole.SPONSOR_DATA_SOURCE
                    ),
                    title = stringResource(R.string.w15_sb_ds_mode_title_fmt, dataSourceMode.label),
                    subtitle = stringResource(R.string.w15_sb_ds_mode_sub),
                    options = dataSourceOptions,
                    selectedValue = dataSourceMode,
                    onSelectionChange = { newMode ->
                        dataSourceMode = newMode
                        LocalSponsorDetector.clearCache()
                        persistConfig(config.copy(dataSourceModeRaw = newMode.name))
                    },
                )
                if (dataSourceMode != SponsorBlockDataSourceMode.LOCAL_ONLY) {
                    AppPreference(
                        icon = Icons.Outlined.Dns,
                        title = stringResource(R.string.w15_sb_community_server),
                        subtitle = config.serverBaseUrl,
                        value = serverStatus?.message ?: stringResource(R.string.w15_sb_checking_short),
                        onClick = {
                            serverDraft = config.serverBaseUrl
                            showServerDialog = true
                        },
                        iconTint = if (neutralMiuix) preferenceIconColor else MaterialTheme.colorScheme.secondary,
                    )
                }
                if (dataSourceMode != SponsorBlockDataSourceMode.REMOTE_ONLY) {
                    AppSwitchPreference(
                        icon = Icons.Outlined.Tune,
                        title = stringResource(R.string.w15_sb_local_detect_title),
                        subtitle = stringResource(R.string.w15_sb_local_detect_sub),
                        checked = localAutoDetectEnabled,
                        onCheckedChange = { enabled ->
                            localAutoDetectEnabled = enabled
                            LocalSponsorDetector.clearCache()
                            persistConfig(config.copy(localAutoDetectEnabled = enabled))
                        },
                        iconTint = if (neutralMiuix) preferenceIconColor else AppContentColors.accent(),
                    )
                    if (localAutoDetectEnabled) {
                        AppSwitchPreference(
                            icon = Icons.Outlined.Info,
                            title = stringResource(R.string.w15_sb_low_conf_manual),
                            subtitle = stringResource(R.string.w15_sb_low_conf_manual_sub),
                            checked = localLowConfidenceManualOnly,
                            onCheckedChange = { enabled ->
                                localLowConfidenceManualOnly = enabled
                                persistConfig(config.copy(localLowConfidenceManualOnly = enabled))
                            },
                            iconTint = if (neutralMiuix) preferenceIconColor else MaterialTheme.colorScheme.secondary,
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AppText(
                                text = stringResource(R.string.w15_sb_local_sources),
                                style = MaterialTheme.typography.labelMedium,
                                color = AppContentColors.secondaryText(),
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                AppFilterChip(
                                    selected = localDetectChaptersEnabled,
                                    onClick = {
                                        val next = !localDetectChaptersEnabled
                                        localDetectChaptersEnabled = next
                                        LocalSponsorDetector.clearCache()
                                        persistConfig(config.copy(localDetectChaptersEnabled = next))
                                    },
                                    label = { AppText(stringResource(R.string.w15_sb_sig_chapters)) },
                                )
                                AppFilterChip(
                                    selected = localDetectAiSummaryEnabled,
                                    onClick = {
                                        val next = !localDetectAiSummaryEnabled
                                        localDetectAiSummaryEnabled = next
                                        LocalSponsorDetector.clearCache()
                                        persistConfig(config.copy(localDetectAiSummaryEnabled = next))
                                    },
                                    label = { AppText(stringResource(R.string.w15_sb_sig_ai)) },
                                )
                                AppFilterChip(
                                    selected = localDetectCommentsEnabled,
                                    onClick = {
                                        val next = !localDetectCommentsEnabled
                                        localDetectCommentsEnabled = next
                                        LocalSponsorDetector.clearCache()
                                        persistConfig(config.copy(localDetectCommentsEnabled = next))
                                    },
                                    label = { AppText(stringResource(R.string.w15_sb_sig_comments)) },
                                )
                                AppFilterChip(
                                    selected = localDetectSubtitlesEnabled,
                                    onClick = {
                                        val next = !localDetectSubtitlesEnabled
                                        localDetectSubtitlesEnabled = next
                                        LocalSponsorDetector.clearCache()
                                        persistConfig(config.copy(localDetectSubtitlesEnabled = next))
                                    },
                                    label = { AppText(stringResource(R.string.w15_sb_sig_subtitles)) },
                                )
                                AppFilterChip(
                                    selected = localDetectDanmakuEnabled,
                                    onClick = {
                                        val next = !localDetectDanmakuEnabled
                                        localDetectDanmakuEnabled = next
                                        LocalSponsorDetector.clearCache()
                                        persistConfig(config.copy(localDetectDanmakuEnabled = next))
                                    },
                                    label = { AppText(stringResource(R.string.w15_sb_sig_danmaku)) },
                                )
                            }
                        }
                    }
                    AppPreference(
                        icon = Icons.Outlined.ViewList,
                        title = stringResource(R.string.w15_sb_local_lib_title),
                        subtitle = stringResource(R.string.w15_sb_local_lib_sub_fmt, localLibrary.segments.size, localLibrary.upRules.size),
                        onClick = {
                            scope.launch {
                                localLibrary = LocalSponsorStore.getLibrary(context)
                                communityBackupCount = LocalSponsorCommunityBackup.count(context)
                                showLocalLibraryDialog = true
                            }
                        },
                        iconTint = if (neutralMiuix) preferenceIconColor else AppContentColors.accent(),
                    )
                }
            }

            SponsorBlockSettingsSection(title = stringResource(R.string.w15_sb_sec_seg_rules), subtitle = stringResource(R.string.w15_sb_sec_seg_rules_sub)) {
                SponsorBlockCategorySettingsSection(
                    settings = categorySettings,
                    categoryColorHex = config.categoryColorHex,
                    onBehaviorChange = { category, behavior ->
                        persistConfig(config.copy(categoryBehaviorRaw = config.categoryBehaviorRaw + (category to behavior.name)))
                        categorySettings = resolveSponsorBlockCategorySettings(config)
                    },
                    onColorClick = { setting ->
                        colorDialogCategory = setting
                        colorDraft = config.categoryColorHex[setting.category] ?: setting.defaultColorHex
                    },
                )
                AppTextButton(onClick = { showCategoryColorList = true }) {
                    AppText(stringResource(R.string.w15_sb_seg_colors))
                }
                AppPreference(
                    icon = Icons.Outlined.Timer,
                    title = stringResource(R.string.w15_sb_min_dur),
                    subtitle = stringResource(R.string.w15_sb_min_dur_sub),
                    value = "${config.minimumSegmentDurationSeconds}s",
                    onClick = { showDurationDialog = true },
                    iconTint = if (neutralMiuix) preferenceIconColor else MaterialTheme.colorScheme.tertiary,
                )
            }

            SponsorBlockSettingsSection(title = stringResource(R.string.w15_sb_progress_bar)) {
                SettingsSingleChoicePreference(
                    icon = com.android.purebilibili.feature.settings.rememberSettingsSemanticIcon(com.android.purebilibili.feature.settings.SettingsIconRole.SPONSOR_MARKER),
                    title = stringResource(R.string.w15_sb_marker_mode_fmt, markerMode.label),
                    subtitle = stringResource(R.string.w15_sb_marker_mode_sub),
                    options = markerOptions,
                    selectedValue = markerMode,
                    onSelectionChange = { newValue ->
                        markerMode = newValue
                        persistConfig(config.copy(markerModeRaw = newValue.name))
                    },
                )
            }

            SponsorBlockInsightPanel(
                summary = insightSummary,
                onShareClick = { shareSponsorBlockInsightImage(context, insightSummary) }
            )

            SponsorBlockSettingsSection(title = stringResource(R.string.w15_sb_notifications)) {
                AppSwitchPreference(
                    icon = Icons.Outlined.Info,
                    title = stringResource(R.string.w15_sb_skip_toast),
                    subtitle = stringResource(R.string.w15_sb_skip_toast_sub),
                    checked = skipToastEnabled,
                    onCheckedChange = { enabled ->
                        skipToastEnabled = enabled
                        persistConfig(config.copy(skipToastEnabled = enabled))
                    },
                    iconTint = if (neutralMiuix) preferenceIconColor else AppContentColors.accent(),
                )
                AppSwitchPreference(
                    icon = Icons.Outlined.Notifications,
                    title = stringResource(R.string.w15_sb_daily_notif),
                    subtitle = stringResource(R.string.w15_sb_daily_notif_sub),
                    checked = dailySummaryNotificationEnabled,
                    onCheckedChange = { newValue ->
                        dailySummaryNotificationEnabled = newValue
                        persistConfig(config.copy(dailySummaryNotificationEnabled = newValue))
                    },
                    iconTint = if (neutralMiuix) preferenceIconColor else AppContentColors.accent(),
                )
                if (dailySummaryNotificationEnabled) {
                    AppOutlinedTextField(
                        value = dailySummaryNotificationPrefix,
                        onValueChange = { nextValue ->
                            dailySummaryNotificationPrefix = nextValue
                            persistConfig(config.copy(dailySummaryNotificationPrefix = nextValue))
                        },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        singleLine = true,
                        label = { AppText(stringResource(R.string.w15_sb_notif_prefix)) },
                        textStyle = MaterialTheme.typography.bodyMedium,
                    )
                }
                AppPreference(
                    icon = Icons.Outlined.Notifications,
                    title = stringResource(R.string.w15_sb_send_test),
                    subtitle = stringResource(R.string.w15_sb_send_test_sub),
                    onClick = { notificationPermission.launchWithPermission { sendTestNotification() } },
                    iconTint = if (neutralMiuix) preferenceIconColor else AppContentColors.accent(),
                )
            }

            SponsorBlockSettingsSection(title = stringResource(R.string.w15_sb_list_badges)) {
                AppSwitchPreference(
                    icon = Icons.Outlined.Sell,
                    title = stringResource(R.string.w15_sb_feed_badge),
                    subtitle = stringResource(R.string.w15_sb_feed_badge_sub),
                    checked = feedBadgeEnabled,
                    onCheckedChange = { enabled ->
                        feedBadgeEnabled = enabled
                        persistConfig(config.copy(feedBadgeEnabled = enabled))
                    },
                    iconTint = if (neutralMiuix) preferenceIconColor else AppContentColors.accent(),
                )
            }

            if (dataSourceMode != SponsorBlockDataSourceMode.LOCAL_ONLY) {
                SponsorBlockSettingsSection(title = stringResource(R.string.w15_sb_sec_privacy), subtitle = stringResource(R.string.w15_sb_sec_privacy_sub)) {
                    AppSwitchPreference(
                        icon = Icons.Outlined.BarChart,
                        title = stringResource(R.string.w15_sb_upload_skip),
                        subtitle = stringResource(R.string.w15_sb_upload_skip_sub),
                        checked = communityTrackingEnabled,
                        onCheckedChange = { enabled ->
                            communityTrackingEnabled = enabled
                            persistConfig(config.copy(communityTrackingEnabled = enabled))
                        },
                        iconTint = if (neutralMiuix) preferenceIconColor else MaterialTheme.colorScheme.tertiary,
                    )
                    AppSwitchPreference(
                        icon = Icons.Outlined.Send,
                        title = stringResource(R.string.w15_sb_sync_submit),
                        subtitle = stringResource(R.string.w15_sb_sync_submit_sub),
                        checked = communityContributionEnabled,
                        onCheckedChange = { enabled ->
                            communityContributionEnabled = enabled
                            persistConfig(config.copy(communityContributionEnabled = enabled))
                        },
                        iconTint = if (neutralMiuix) preferenceIconColor else MaterialTheme.colorScheme.tertiary,
                    )
                    AppPreference(
                        icon = Icons.Outlined.Person,
                        title = stringResource(R.string.w15_sb_user_id),
                        subtitle = stringResource(R.string.w15_sb_user_id_sub_fmt, config.userId.take(8)),
                        onClick = {
                            showCommunityUserDialog = true
                            scope.launch {
                                communityUserInfo = SponsorBlockRepository.getCommunityUserInfo(config.serverBaseUrl, config.userId)
                                    .getOrElse { error ->
                                        showNotificationToast(error.message ?: context.getString(R.string.w15_sb_user_read_err))
                                        null
                                    }
                            }
                        },
                        iconTint = if (neutralMiuix) preferenceIconColor else MaterialTheme.colorScheme.tertiary,
                    )
                }
            }

            SponsorBlockSettingsSection(title = stringResource(R.string.w15_sb_about_sec)) {
                AppPreference(
                    icon = Icons.Outlined.Info,
                    title = aboutItem.title,
                    subtitle = aboutItem.subtitle,
                    value = aboutItem.value,
                    onClick = { uriHandler.openUri("https://github.com/BilibiliSponsorBlock/plugin") },
                    iconTint = if (neutralMiuix) preferenceIconColor else MaterialTheme.colorScheme.secondary,
                )
            }
        }

        if (showLocalLibraryDialog) {
            AppAlertDialog(
                onDismissRequest = { showLocalLibraryDialog = false },
                title = { AppText(stringResource(R.string.w15_sb_local_lib_dialog)) },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AppText(
                            text = stringResource(R.string.w15_sb_local_lib_counts_fmt, localLibrary.segments.size, localLibrary.upRules.size, localLibrary.suppressed.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText(),
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AppTextButton(onClick = {
                                upMidDraft = ""
                                upNameDraft = ""
                                upIntroDraft = "0"
                                upOutroDraft = "0"
                                showAddUpRuleDialog = true
                            }) { AppText(stringResource(R.string.w15_sb_add_up_rule)) }
                            AppTextButton(onClick = {
                                scope.launch {
                                    val exported = LocalSponsorStore.exportJson(context)
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                    clipboard?.setPrimaryClip(android.content.ClipData.newPlainText(context.getString(R.string.w15_sb_clip_label), exported))
                                    showNotificationToast(context.getString(R.string.w15_sb_copied_json))
                                }
                            }) { AppText(stringResource(R.string.w15_sb_export_json)) }
                            AppTextButton(onClick = {
                                importJsonDraft = ""
                                showImportLocalDialog = true
                            }) { AppText(stringResource(R.string.w15_sb_import_json)) }
                        }
                        AppPreference(
                            icon = Icons.Outlined.FolderOpen,
                            title = stringResource(if (importingCommunityBackup) R.string.w15_sb_importing_db else R.string.w15_sb_import_db),
                            subtitle = if (communityBackupCount > 0L) {
                                stringResource(R.string.w15_sb_db_has_fmt, communityBackupCount)
                            } else {
                                stringResource(R.string.w15_sb_db_formats)
                            },
                            onClick = {
                                if (!importingCommunityBackup) communityBackupPicker.launch(arrayOf("*/*"))
                            },
                        )
                        if (communityBackupCount > 0L) {
                            AppTextButton(
                                enabled = !importingCommunityBackup,
                                onClick = { confirmRemoveCommunityBackup = true },
                            ) { AppText(stringResource(R.string.w15_sb_remove_backup)) }
                        }
                        if (localLibrary.upRules.isNotEmpty()) {
                            AppText(stringResource(R.string.w15_sb_up_rules), style = MaterialTheme.typography.labelMedium, color = AppContentColors.primaryText())
                            localLibrary.upRules.take(20).forEach { rule ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        AppText(
                                            text = rule.upName.ifBlank { "MID ${rule.upMid}" },
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        AppText(
                                            text = stringResource(R.string.w15_sb_up_rule_times_fmt, rule.skipIntroSeconds.toInt(), rule.skipOutroSeconds.toInt()),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AppContentColors.secondaryText(),
                                        )
                                    }
                                    AppTextButton(onClick = {
                                        scope.launch {
                                            LocalSponsorStore.deleteUpRule(context, rule.upMid)
                                            LocalSponsorDetector.clearCache()
                                            localLibrary = LocalSponsorStore.getLibrary(context)
                                        }
                                    }) { AppText(stringResource(R.string.w15_delete)) }
                                }
                            }
                        }
                        if (localLibrary.segments.isNotEmpty()) {
                            AppText(stringResource(R.string.w15_sb_recent_local), style = MaterialTheme.typography.labelMedium, color = AppContentColors.primaryText())
                            localLibrary.segments.take(20).forEach { seg ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        AppText(
                                            text = seg.videoTitle.ifBlank { seg.bvid },
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        AppText(
                                            text = "${com.android.purebilibili.data.model.response.SponsorCategory.getCategoryName(seg.category)} · ${formatSponsorBlockPosition(seg.startMs)} -> ${formatSponsorBlockPosition(seg.endMs)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AppContentColors.secondaryText(),
                                        )
                                    }
                                    AppTextButton(onClick = {
                                        scope.launch {
                                            LocalSponsorStore.deleteSegmentById(context, seg.id)
                                            LocalSponsorDetector.clearCache()
                                            localLibrary = LocalSponsorStore.getLibrary(context)
                                        }
                                    }) { AppText(stringResource(R.string.w15_delete)) }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    AppTextButton(onClick = { showLocalLibraryDialog = false }) { AppText(stringResource(R.string.w15_close)) }
                },
                dismissButton = {
                    if (localLibrary.segments.isNotEmpty() || localLibrary.upRules.isNotEmpty() || localLibrary.suppressed.isNotEmpty()) {
                        AppTextButton(onClick = {
                            scope.launch {
                                LocalSponsorStore.clearAll(context)
                                LocalSponsorDetector.clearCache()
                                localLibrary = LocalSponsorStore.getLibrary(context)
                                showNotificationToast(context.getString(R.string.w15_sb_local_cleared))
                            }
                        }) { AppText(stringResource(R.string.w15_sb_clear_local)) }
                    }
                },
            )
        }

        if (confirmRemoveCommunityBackup) {
            AppAlertDialog(
                onDismissRequest = { confirmRemoveCommunityBackup = false },
                title = { AppText(stringResource(R.string.w15_sb_remove_backup_q)) },
                text = { AppText(stringResource(R.string.w15_sb_remove_backup_desc)) },
                confirmButton = {
                    AppTextButton(onClick = {
                        confirmRemoveCommunityBackup = false
                        scope.launch {
                            try {
                                LocalSponsorCommunityBackup.remove(context)
                                communityBackupCount = 0L
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (error: Exception) {
                                showNotificationToast(error.message ?: context.getString(R.string.w15_sb_remove_backup_fail))
                            }
                        }
                    }) { AppText(stringResource(R.string.w15_remove)) }
                },
                dismissButton = {
                    AppTextButton(onClick = { confirmRemoveCommunityBackup = false }) { AppText(stringResource(R.string.w15_cancel)) }
                },
            )
        }

        if (showAddUpRuleDialog) {
            AppAlertDialog(
                onDismissRequest = { showAddUpRuleDialog = false },
                title = { AppText(stringResource(R.string.w15_sb_add_up_rule_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppTextField(
                            value = upMidDraft,
                            onValueChange = { upMidDraft = it },
                            label = stringResource(R.string.w15_sb_up_uid_label),
                            singleLine = true,
                        )
                        AppTextField(
                            value = upNameDraft,
                            onValueChange = { upNameDraft = it },
                            label = stringResource(R.string.w15_sb_up_opt_name),
                            singleLine = true,
                        )
                        AppTextField(
                            value = upIntroDraft,
                            onValueChange = { upIntroDraft = it },
                            label = stringResource(R.string.w15_sb_intro_sec_label),
                            singleLine = true,
                        )
                        AppTextField(
                            value = upOutroDraft,
                            onValueChange = { upOutroDraft = it },
                            label = stringResource(R.string.w15_sb_outro_sec_label),
                            singleLine = true,
                        )
                    }
                },
                confirmButton = {
                    AppTextButton(onClick = {
                        val mid = upMidDraft.trim().toLongOrNull()
                        val intro = upIntroDraft.trim().toFloatOrNull() ?: 0f
                        val outro = upOutroDraft.trim().toFloatOrNull() ?: 0f
                        if (mid == null || mid <= 0L) {
                            showNotificationToast(context.getString(R.string.w15_sb_enter_valid_uid))
                        } else if (intro <= 0f && outro <= 0f) {
                            showNotificationToast(context.getString(R.string.w15_sb_enter_gt_zero))
                        } else {
                            scope.launch {
                                LocalSponsorStore.upsertUpRule(
                                    context = context,
                                    upMid = mid,
                                    upName = upNameDraft.trim(),
                                    skipIntroSeconds = intro,
                                    skipOutroSeconds = outro,
                                )
                                LocalSponsorDetector.clearCache()
                                localLibrary = LocalSponsorStore.getLibrary(context)
                                showAddUpRuleDialog = false
                                showNotificationToast(context.getString(R.string.w15_sb_up_rule_saved))
                            }
                        }
                    }) { AppText(stringResource(R.string.w15_save)) }
                },
                dismissButton = {
                    AppTextButton(onClick = { showAddUpRuleDialog = false }) { AppText(stringResource(R.string.w15_cancel)) }
                },
            )
        }

        if (showImportLocalDialog) {
            AppAlertDialog(
                onDismissRequest = { showImportLocalDialog = false },
                title = { AppText(stringResource(R.string.w15_sb_import_local_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppText(stringResource(R.string.w15_sb_import_local_desc), style = MaterialTheme.typography.bodySmall)
                        AppTextField(
                            value = importJsonDraft,
                            onValueChange = { importJsonDraft = it },
                            label = stringResource(R.string.w15_sb_json_content),
                            singleLine = false,
                        )
                    }
                },
                confirmButton = {
                    AppTextButton(onClick = {
                        scope.launch {
                            LocalSponsorStore.importJson(context, importJsonDraft)
                                .onSuccess { added ->
                                    LocalSponsorDetector.clearCache()
                                    localLibrary = LocalSponsorStore.getLibrary(context)
                                    showImportLocalDialog = false
                                    showNotificationToast(context.getString(R.string.w15_sb_import_ok_fmt, added))
                                }
                                .onFailure { err ->
                                    showNotificationToast(context.getString(R.string.w15_sb_import_failed_fmt, err.message ?: context.getString(R.string.w15_sb_bad_json)))
                                }
                        }
                    }) { AppText(stringResource(R.string.w15_import)) }
                },
                dismissButton = {
                    AppTextButton(onClick = { showImportLocalDialog = false }) { AppText(stringResource(R.string.w15_cancel)) }
                },
            )
        }

        if (showDurationDialog) {
            AppAlertDialog(
                onDismissRequest = { showDurationDialog = false },
                title = { AppText(stringResource(R.string.w15_sb_min_dur)) },
                text = {
                    AppTextField(
                        value = durationDraft,
                        onValueChange = { durationDraft = it },
                        label = stringResource(R.string.w15_sb_seconds_label),
                        singleLine = true
                    )
                },
                confirmButton = {
                    AppTextButton(onClick = {
                        val value = durationDraft.toFloatOrNull()
                        if (value == null || value < 0f) {
                            showNotificationToast(context.getString(R.string.w15_sb_enter_ge_zero))
                        } else {
                            persistConfig(config.copy(minimumSegmentDurationSeconds = value))
                            showDurationDialog = false
                        }
                    }) { AppText(stringResource(R.string.w15_save)) }
                },
                dismissButton = { AppTextButton(onClick = { showDurationDialog = false }) { AppText(stringResource(R.string.w15_cancel)) } }
            )
        }

        if (showCategoryColorList) {
            AppAlertDialog(
                onDismissRequest = { showCategoryColorList = false },
                title = { AppText(stringResource(R.string.w15_sb_seg_colors)) },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        categorySettings.forEach { setting ->
                            val colorHex = config.categoryColorHex[setting.category] ?: setting.defaultColorHex
                            val dotColor = remember(colorHex, setting.defaultColorHex) {
                                runCatching { Color(AndroidColor.parseColor(colorHex)) }
                                    .getOrElse { Color(AndroidColor.parseColor(setting.defaultColorHex)) }
                            }
                            AppPreference(
                                title = setting.title,
                                value = colorHex,
                                leadingContent = {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(dotColor),
                                    )
                                },
                                onClick = {
                                    showCategoryColorList = false
                                    colorDialogCategory = setting
                                    colorDraft = colorHex
                                },
                            )
                        }
                    }
                },
                confirmButton = {
                    AppDialogAction(onClick = { showCategoryColorList = false }) { AppText(stringResource(R.string.w15_close)) }
                },
                dismissButton = if (config.categoryColorHex.isNotEmpty()) {
                    {
                        AppTextButton(onClick = {
                            persistConfig(config.copy(categoryColorHex = emptyMap()))
                            showNotificationToast(context.getString(R.string.w15_sb_reset_all_colors_ok))
                        }) { AppText(stringResource(R.string.w15_sb_reset_colors_btn)) }
                    }
                } else null,
            )
        }

        if (showServerDialog) {
            AppAlertDialog(
                onDismissRequest = { showServerDialog = false },
                title = { AppText(stringResource(R.string.w15_sb_community_server)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppText(stringResource(R.string.w15_sb_server_desc))
                        AppTextField(
                            value = serverDraft,
                            onValueChange = { serverDraft = it },
                            label = stringResource(R.string.w15_sb_api_addr),
                            placeholder = "https://example.com/api",
                            singleLine = true
                        )
                        if (serverChecking) {
                            AppText(
                                text = stringResource(R.string.w15_sb_checking_conn),
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText(),
                            )
                        } else {
                            serverStatus?.let { status ->
                                AppText(
                                    text = status.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (status.reachable) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.error
                                    },
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    AppTextButton(
                        enabled = !serverChecking,
                        onClick = {
                            val normalized = normalizeSponsorBlockServerUrl(serverDraft)
                            if (normalized == null) {
                                showNotificationToast(context.getString(R.string.w15_sb_enter_http_url))
                            } else {
                                val server = resolveSponsorBlockServerUrl(normalized)
                                persistConfig(config.copy(serverBaseUrl = server))
                                serverDraft = server
                                serverCheckRequest++
                            }
                        },
                    ) { AppText(stringResource(if (serverChecking) R.string.w15_sb_checking_short else R.string.w15_sb_save_and_check)) }
                },
                dismissButton = {
                    AppTextButton(onClick = {
                        persistConfig(config.copy(serverBaseUrl = SponsorBlockRepository.DEFAULT_BASE_URL))
                        serverDraft = SponsorBlockRepository.DEFAULT_BASE_URL
                        showServerDialog = false
                    }) { AppText(stringResource(R.string.w15_restore_default)) }
                }
            )
        }

        if (showCommunityUserDialog) {
            AppAlertDialog(
                onDismissRequest = { showCommunityUserDialog = false },
                title = { AppText(stringResource(R.string.w15_sb_user_id)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppText(config.userId, style = MaterialTheme.typography.bodySmall)
                        AppTextField(
                            value = userIdDraft,
                            onValueChange = { userIdDraft = it },
                            label = stringResource(R.string.w15_sb_uid_label),
                            singleLine = true,
                        )
                        communityUserInfo?.let { info ->
                            AppText(stringResource(R.string.w15_sb_uid_stats_fmt, info.userName.ifBlank { stringResource(R.string.w15_sb_anon_user) }, info.segmentCount, info.minutesSaved.toInt()))
                        }
                        AppText(stringResource(R.string.w15_sb_uid_note), style = MaterialTheme.typography.bodySmall, color = AppContentColors.secondaryText())
                        AppTextButton(onClick = { showRegenerateUserIdDialog = true }) { AppText(stringResource(R.string.w15_sb_regen_uid)) }
                    }
                },
                confirmButton = {
                    AppTextButton(onClick = {
                        validateSponsorBlockUserId(userIdDraft)?.let(::showNotificationToast) ?: run {
                            persistConfig(config.copy(userId = userIdDraft.trim()))
                            showNotificationToast(context.getString(R.string.w15_sb_uid_saved))
                        }
                    }) { AppText(stringResource(R.string.w15_save)) }
                },
                dismissButton = {
                    AppTextButton(onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                        clipboard?.setPrimaryClip(android.content.ClipData.newPlainText(context.getString(R.string.w15_sb_user_id), config.userId))
                        showNotificationToast(context.getString(R.string.w15_sb_uid_copied))
                    }) { AppText(stringResource(R.string.w15_copy)) }
                },
            )
        }

        if (showRegenerateUserIdDialog) {
            AppAlertDialog(
                onDismissRequest = { showRegenerateUserIdDialog = false },
                title = { AppText(stringResource(R.string.w15_sb_regen_uid_q)) },
                text = { AppText(stringResource(R.string.w15_sb_regen_uid_desc)) },
                confirmButton = {
                    AppTextButton(onClick = {
                        persistConfig(config.copy(userId = generateSponsorBlockUserId()))
                        showRegenerateUserIdDialog = false
                        showCommunityUserDialog = false
                    }) { AppText(stringResource(R.string.w15_sb_regen_confirm)) }
                },
                dismissButton = { AppTextButton(onClick = { showRegenerateUserIdDialog = false }) { AppText(stringResource(R.string.w15_cancel)) } },
            )
        }

        colorDialogCategory?.let { setting ->
            val normalizedDraft = colorDraft.trim().uppercase()
            val validDraft = normalizedDraft.isBlank() || Regex("^#[0-9A-F]{6}$").matches(normalizedDraft)
            val initialColor = remember(setting.category) {
                Color(AndroidColor.parseColor(config.categoryColorHex[setting.category] ?: setting.defaultColorHex))
            }
            var previewColor by remember(setting.category) { mutableStateOf(initialColor) }
            val previewRgb = previewColor.toArgb()
            val redChannel = (previewRgb shr 16) and 0xFF
            val greenChannel = (previewRgb shr 8) and 0xFF
            val blueChannel = previewRgb and 0xFF
            fun applyPreviewColor(next: Color) {
                previewColor = next
                colorDraft = "#%06X".format(next.toArgb() and 0xFFFFFF)
            }
            AppAlertDialog(
                onDismissRequest = { colorDialogCategory = null },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(previewColor),
                        )
                        AppText(setting.title)
                    }
                },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .clip(AppShapes.container(ContainerLevel.Card))
                                .background(previewColor),
                        )
                        AppColorPicker(
                            color = previewColor,
                            onColorChanged = ::applyPreviewColor,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        AppTextField(
                            value = colorDraft,
                            onValueChange = {
                                colorDraft = it
                                val hex = it.trim()
                                if (Regex("^#[0-9a-fA-F]{6}$").matches(hex)) {
                                    previewColor = Color(AndroidColor.parseColor(hex))
                                } else if (hex.isBlank()) {
                                    previewColor = Color(AndroidColor.parseColor(setting.defaultColorHex))
                                }
                            },
                            label = stringResource(R.string.w15_sb_color_hex_label),
                            singleLine = true,
                        )
                        if (!validDraft) AppText(stringResource(R.string.w15_sb_color_hex_err), color = MaterialTheme.colorScheme.error)
                        RgbChannelSliderRow("R", redChannel) { r ->
                            applyPreviewColor(Color(r, greenChannel, blueChannel))
                        }
                        RgbChannelSliderRow("G", greenChannel) { g ->
                            applyPreviewColor(Color(redChannel, g, blueChannel))
                        }
                        RgbChannelSliderRow("B", blueChannel) { b ->
                            applyPreviewColor(Color(redChannel, greenChannel, b))
                        }
                        AppTextButton(onClick = {
                            persistConfig(config.copy(categoryColorHex = config.categoryColorHex - setting.category))
                            colorDraft = setting.defaultColorHex
                            previewColor = Color(AndroidColor.parseColor(setting.defaultColorHex))
                            showNotificationToast(context.getString(R.string.w15_sb_color_reset_ok))
                        }) { AppText(stringResource(R.string.w15_sb_reset_colors_btn)) }
                    }
                },
                confirmButton = {
                    AppTextButton(onClick = {
                        val normalized = colorDraft.trim().uppercase()
                        if (normalized.isNotBlank() && !Regex("^#[0-9A-F]{6}$").matches(normalized)) {
                            showNotificationToast(context.getString(R.string.w15_sb_color_hex_err))
                        } else {
                            val colors = if (normalized.isBlank() || normalized == setting.defaultColorHex.uppercase()) {
                                config.categoryColorHex - setting.category
                            } else {
                                config.categoryColorHex + (setting.category to normalized)
                            }
                            persistConfig(config.copy(categoryColorHex = colors))
                            colorDialogCategory = null
                        }
                    }, enabled = validDraft) { AppText(stringResource(R.string.w15_confirm)) }
                },
                dismissButton = { AppTextButton(onClick = { colorDialogCategory = null }) { AppText(stringResource(R.string.w15_cancel)) } },
            )
        }
    }
}

@Composable
private fun SponsorBlockSettingsSection(
    title: String,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AppText(text = title, style = MaterialTheme.typography.titleMedium, color = AppContentColors.primaryText())
        if (subtitle != null) {
            AppText(text = subtitle, style = MaterialTheme.typography.bodySmall, color = AppContentColors.secondaryText())
        }
        AppSurface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
            shape = AppShapes.container(ContainerLevel.Card),
        ) {
            Column(content = content)
        }
    }
}

@Composable
private fun RgbChannelSliderRow(
    label: String,
    channel: Int,
    onChannelChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AppText(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.width(16.dp),
        )
        com.android.purebilibili.core.ui.components.AppSlider(
            value = channel.toFloat(),
            onValueChange = { onChannelChange(it.toInt().coerceIn(0, 255)) },
            valueRange = 0f..255f,
            modifier = Modifier.weight(1f),
        )
        AppText(
            text = channel.toString(),
            style = MaterialTheme.typography.bodySmall,
            color = AppContentColors.secondaryText(),
            modifier = Modifier.width(30.dp),
        )
    }
}

@Composable
private fun SponsorBlockCategorySettingsSection(
    settings: List<SponsorBlockCategorySetting>,
    categoryColorHex: Map<String, String>,
    onBehaviorChange: (String, SponsorBlockSegmentBehavior) -> Unit,
    onColorClick: (SponsorBlockCategorySetting) -> Unit,
) {
    val behaviorOptions = remember {
        SponsorBlockSegmentBehavior.entries.map { AppSegmentOption(it, it.label) }
    }
    val aigcBehaviorOptions = remember {
        listOf(SponsorBlockSegmentBehavior.MARKER_ONLY, SponsorBlockSegmentBehavior.DISABLED)
            .map { AppSegmentOption(it, it.label) }
    }
    settings.forEach { setting ->
        val hex = categoryColorHex[setting.category] ?: setting.defaultColorHex
        val dotColor = remember(hex, setting.defaultColorHex) {
            runCatching { Color(AndroidColor.parseColor(hex)) }
                .getOrElse { Color(AndroidColor.parseColor(setting.defaultColorHex)) }
        }
        SettingsSingleChoicePreference(
            title = setting.title,
            subtitle = setting.description,
            selectedValue = setting.behavior,
            options = if (setting.category in SponsorCategory.AIGC_CATEGORIES) aigcBehaviorOptions else behaviorOptions,
            leadingContent = {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .clickable { onColorClick(setting) },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                }
            },
            onSelectionChange = { onBehaviorChange(setting.category, it) },
        )
    }
}

@Composable
private fun SponsorBlockInsightPanel(
    summary: SponsorBlockInsightSummary,
    onShareClick: () -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.container(ContainerLevel.Card))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f))
            .padding(14.dp)
    ) {
        val useWideLayout = maxWidth >= 460.dp
        if (useWideLayout) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SponsorBlockSummaryRail(
                    summary = summary,
                    onShareClick = onShareClick,
                    modifier = Modifier.widthIn(min = 156.dp, max = 190.dp)
                )
                SponsorBlockRecentSection(
                    summary = summary,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SponsorBlockSummaryHeader(summary = summary)
                SponsorBlockCompactStats(summary = summary)
                SponsorBlockPeriodStats(summary = summary)
                SponsorBlockFavoriteSection(summary = summary)
                AppButton(
                    onClick = onShareClick,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AppText(stringResource(R.string.w15_sb_share_stats_img))
                }
                SponsorBlockRecentSection(summary = summary)
            }
        }
    }
}

@Composable
private fun SponsorBlockSummaryRail(
    summary: SponsorBlockInsightSummary,
    onShareClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SponsorBlockSummaryHeader(summary = summary)
        SponsorBlockStatTile(
            title = stringResource(R.string.w15_sb_today_saved),
            value = summary.todaySavedText,
            modifier = Modifier.fillMaxWidth()
        )
        SponsorBlockStatTile(
            title = stringResource(R.string.w15_sb_total_saved),
            value = summary.totalSavedText,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SponsorBlockStatTile(
                title = stringResource(R.string.w15_sb_skip_count_title),
                value = "${summary.totalSkipCount}",
                modifier = Modifier.weight(1f)
            )
            SponsorBlockStatTile(
                title = "UP",
                value = "${summary.uniqueUpCount}",
                modifier = Modifier.weight(1f)
            )
        }
        SponsorBlockPeriodStats(summary = summary)
        SponsorBlockFavoriteSection(summary = summary)
        AppButton(
            onClick = onShareClick,
            modifier = Modifier.fillMaxWidth()
        ) {
            AppText(stringResource(R.string.w15_sb_share_stats_img))
        }
    }
}

@Composable
private fun SponsorBlockSummaryHeader(summary: SponsorBlockInsightSummary) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            AppText(
                text = stringResource(R.string.w15_sb_skip_stats),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = AppContentColors.primaryText()
            )
            AppText(
                text = stringResource(R.string.w15_sb_local_records_only),
                style = MaterialTheme.typography.labelMedium,
                color = AppContentColors.secondaryText(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .clip(AppShapes.container(ContainerLevel.Pill))
                .background(sponsorBlockBadgeContainerColor(alpha = 0.12f))
                .padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            AppText(
                text = stringResource(R.string.w15_times_fmt, summary.totalSkipCount),
                style = MaterialTheme.typography.labelMedium,
                color = sponsorBlockBadgeContentColor(),
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun SponsorBlockCompactStats(summary: SponsorBlockInsightSummary) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.container(ContainerLevel.Card))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
            .padding(horizontal = 10.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        SponsorBlockCompactStatItem(
            title = stringResource(R.string.w15_today),
            value = summary.todaySavedText,
            modifier = Modifier.weight(1f)
        )
        SponsorBlockCompactStatItem(
            title = stringResource(R.string.w15_sb_total_skips_sec_header),
            value = summary.totalSavedText,
            modifier = Modifier.weight(1f)
        )
        SponsorBlockCompactStatItem(
            title = stringResource(R.string.w15_sb_skip_count_title),
            value = "${summary.totalSkipCount}",
            modifier = Modifier.weight(1f)
        )
        SponsorBlockCompactStatItem(
            title = "UP",
            value = "${summary.uniqueUpCount}",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SponsorBlockCompactStatItem(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        AppText(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = AppContentColors.secondaryText(),
            maxLines = 1
        )
        AppText(
            text = value,
            style = com.android.purebilibili.core.ui.appCompactChipBaseTextStyle(),
            color = AppContentColors.primaryText(),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SponsorBlockPeriodStats(summary: SponsorBlockInsightSummary) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.container(ContainerLevel.Card))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        AppText(
            text = stringResource(R.string.w15_sb_freq_compare),
            style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
            color = AppContentColors.secondaryText(),
            fontWeight = FontWeight.Medium
        )
        summary.periodStats.forEach { stat ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppText(
                    text = stat.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = AppContentColors.primaryText()
                )
                AppText(
                    text = stringResource(R.string.w15_sb_cat_stat_fmt, stat.skipCount, stat.uniqueVideoCount),
                    style = MaterialTheme.typography.labelMedium,
                    color = AppContentColors.secondaryText()
                )
            }
        }
    }
}

@Composable
private fun SponsorBlockFavoriteSection(summary: SponsorBlockInsightSummary) {
    val topVideoText = summary.topVideo?.let {
        stringResource(R.string.w15_sb_top_fmt, it.title.ifBlank { it.bvid }, it.skipCount)
    } ?: stringResource(R.string.w15_none)
    val topUpText = summary.topUp?.let {
        stringResource(R.string.w15_sb_top_fmt, it.name.ifBlank { stringResource(R.string.w15_unknown_up_compact) }, it.skipCount)
    } ?: stringResource(R.string.w15_none)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.container(ContainerLevel.Card))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        SponsorBlockFavoriteRow(title = stringResource(R.string.w15_sb_top_vid_row), value = topVideoText)
        SponsorBlockFavoriteRow(title = stringResource(R.string.w15_sb_top_up_row), value = topUpText)
    }
}

@Composable
private fun SponsorBlockFavoriteRow(title: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        AppText(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = AppContentColors.secondaryText()
        )
        AppText(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = AppContentColors.primaryText(),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun SponsorBlockRecentSection(
    summary: SponsorBlockInsightSummary,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (summary.recentRecords.isEmpty()) {
            SponsorBlockEmptyInsight()
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppText(
                    text = stringResource(R.string.w15_sb_recent_skips_fmt, summary.recentRecords.size),
                    style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
                    color = AppContentColors.secondaryText(),
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                )
                AppTextButton(onClick = { expanded = !expanded }) {
                    AppText(stringResource(if (expanded) R.string.w15_sb_collapse_all else R.string.w15_sb_expand_all))
                }
            }
            if (expanded) {
                summary.recentRecords.forEach { record ->
                    SponsorBlockRecordRow(record = record)
                }
            }
        }
    }
}

@Composable
private fun SponsorBlockStatTile(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(AppShapes.container(ContainerLevel.Card))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AppText(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = AppContentColors.secondaryText()
        )
        AppText(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = AppContentColors.primaryText()
        )
    }
}

@Composable
private fun SponsorBlockEmptyInsight() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.container(ContainerLevel.Card))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.62f))
            .padding(horizontal = 14.dp, vertical = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        AppText(
            text = stringResource(R.string.w15_sb_no_skips_yet),
            style = MaterialTheme.typography.bodyMedium,
            color = AppContentColors.secondaryText()
        )
    }
}

@Composable
private fun SponsorBlockRecordRow(record: SponsorBlockSkipRecord) {
    val context = LocalContext.current
    var showDetailDialog by remember(record.timestampMs, record.segmentId) { mutableStateOf(false) }
    if (showDetailDialog) {
        SponsorBlockRecordDetailDialog(
            record = record,
            onDismiss = { showDetailDialog = false }
        )
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.container(ContainerLevel.Card))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f))
            .appCombinedClickable(
                onClick = {},
                onLongClick = { showDetailDialog = true }
            )
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PageAwareAsyncImage(
            model = ImageRequest.Builder(context)
                .data(FormatUtils.fixImageUrl(record.videoCoverUrl))
                .crossfade(true)
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(SPONSOR_BLOCK_RECENT_COVER_ASPECT_RATIO)
                .clip(AppShapes.container(ContainerLevel.Chip))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        )
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            AppText(
                text = record.videoTitle.ifBlank { stringResource(R.string.w15_unknown_video) },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = AppContentColors.primaryText(),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PageAwareAsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(FormatUtils.fixImageUrl(record.upFaceUrl))
                        .crossfade(true)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
                AppText(
                    text = record.upName.ifBlank { stringResource(R.string.w15_unknown_up) },
                    style = MaterialTheme.typography.labelMedium,
                    color = AppContentColors.secondaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SponsorBlockChip(text = record.segmentCategoryName)
                SponsorBlockChip(text = record.triggerLabel)
            }
            AppText(
                text = stringResource(R.string.w15_sb_saved_time_fmt, record.progressText, record.savedText),
                style = MaterialTheme.typography.labelSmall,
                color = AppContentColors.secondaryText()
            )
        }
    }
}

@Composable
private fun SponsorBlockRecordDetailDialog(
    record: SponsorBlockSkipRecord,
    onDismiss: () -> Unit
) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(stringResource(R.string.w15_sb_skip_detail)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SponsorBlockDetailLine(stringResource(R.string.w15_video), record.videoTitle.ifBlank { stringResource(R.string.w15_unknown_video) })
                SponsorBlockDetailLine(stringResource(R.string.w15_up_spaced), record.upName.ifBlank { stringResource(R.string.w15_unknown_up) })
                SponsorBlockDetailLine(stringResource(R.string.w15_sb_seg_type), record.segmentCategoryName)
                SponsorBlockDetailLine(stringResource(R.string.w15_sb_source), record.triggerLabel)
                SponsorBlockDetailLine(stringResource(R.string.w15_sb_jump_range), record.progressText)
                SponsorBlockDetailLine(stringResource(R.string.w15_sb_saved_time), record.savedText)
                SponsorBlockDetailLine(stringResource(R.string.w15_sb_skip_time), formatPluginEventTime(record.timestampMs))
                if (record.bvid.isNotBlank()) {
                    SponsorBlockDetailLine("BVID", record.bvid)
                }
            }
        },
        confirmButton = {
            AppTextButton(onClick = onDismiss) {
                AppText(stringResource(R.string.w15_got_it))
            }
        }
    )
}

@Composable
private fun SponsorBlockDetailLine(
    label: String,
    value: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        AppText(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = AppContentColors.secondaryText()
        )
        AppText(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = AppContentColors.primaryText()
        )
    }
}

@Composable
private fun sponsorBlockBadgeContainerColor(alpha: Float): Color =
    if (isMiuixNonGlassEnabled()) MaterialTheme.colorScheme.surfaceContainerHighest
    else AppContentColors.accent().copy(alpha = alpha)

@Composable
private fun sponsorBlockBadgeContentColor(): Color =
    if (isMiuixNonGlassEnabled()) AppContentColors.primaryText()
    else AppContentColors.accent()

@Composable
private fun SponsorBlockChip(text: String) {
    Box(
        modifier = Modifier
            .clip(AppShapes.container(ContainerLevel.Pill))
            .background(sponsorBlockBadgeContainerColor(alpha = 0.1f))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        AppText(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = sponsorBlockBadgeContentColor(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun shareSponsorBlockInsightImage(
    context: Context,
    summary: SponsorBlockInsightSummary
) {
    runCatching {
        val bitmap = buildSponsorBlockInsightBitmap(summary)
        val shareDir = File(context.cacheDir, "shared_images").apply { mkdirs() }
        val shareFile = File(shareDir, "sponsor_block_insight.png")
        FileOutputStream(shareFile).use { output ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            shareFile
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, buildSponsorBlockInsightShareText(summary))
            putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.w15_sb_stats_title))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, context.getString(R.string.w15_sb_share_chooser)))
    }.onFailure { error ->
        Logger.e(TAG, "分享空降助手统计图片失败: ${error.message}")
        AppStatusPillBus.showOrToast(context, context.getString(R.string.w15_share_img_failed))
    }
}

private fun buildSponsorBlockInsightBitmap(summary: SponsorBlockInsightSummary): Bitmap {
    val width = 1080
    val horizontalPadding = 72f
    val bitmap = Bitmap.createBitmap(width, 1480, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(AndroidColor.rgb(18, 24, 34))

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        textSize = 54f
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }
    val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.rgb(190, 202, 218)
        textSize = 30f
    }
    val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.rgb(255, 214, 102)
        textSize = 42f
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }
    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.rgb(230, 236, 244)
        textSize = 32f
    }
    val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.rgb(34, 44, 59)
    }

    var y = 96f
    canvas.drawText(localizedString(R.string.w15_sb_stats_title, "BiliPai 空降助手统计"), horizontalPadding, y, titlePaint)
    y += 54f
    canvas.drawText(localizedString(R.string.w15_sb_canvas_sub, "记录只保存在本地，可一键分享"), horizontalPadding, y, subtitlePaint)

    y += 58f
    drawSponsorShareCard(canvas, cardPaint, horizontalPadding, y, width - horizontalPadding, y + 190f)
    canvas.drawText(localizedString(R.string.w15_sb_total_skips_sec_header, "累计跳过"), horizontalPadding + 34f, y + 62f, subtitlePaint)
    canvas.drawText(localizedString(R.string.w15_times_fmt, "${summary.totalSkipCount} 次", summary.totalSkipCount), horizontalPadding + 34f, y + 128f, valuePaint)
    canvas.drawText(localizedString(R.string.w15_sb_canvas_saved_fmt, "累计节省 ${summary.totalSavedText}", summary.totalSavedText), horizontalPadding + 430f, y + 128f, valuePaint)

    y += 245f
    summary.periodStats.forEach { stat ->
        drawSponsorShareCard(canvas, cardPaint, horizontalPadding, y, width - horizontalPadding, y + 118f)
        canvas.drawText(stat.label, horizontalPadding + 30f, y + 48f, bodyPaint)
        canvas.drawText(localizedString(R.string.w15_sb_canvas_row_fmt, "${stat.skipCount} 次 / ${stat.uniqueVideoCount} 个视频", stat.skipCount, stat.uniqueVideoCount), horizontalPadding + 260f, y + 48f, bodyPaint)
        canvas.drawText(localizedString(R.string.w15_sb_canvas_save_fmt, "节省 ${stat.savedText}", stat.savedText), horizontalPadding + 260f, y + 90f, subtitlePaint)
        y += 136f
    }

    y += 18f
    val topVideo = summary.topVideo?.let {
        localizedString(R.string.w15_sb_top_vid_line_fmt, "最常跳过视频：${it.title.ifBlank { it.bvid }}（${it.skipCount} 次）", it.title.ifBlank { it.bvid }, it.skipCount)
    } ?: localizedString(R.string.w15_sb_top_vid_none, "最常跳过视频：暂无")
    val topUp = summary.topUp?.let {
        localizedString(R.string.w15_sb_top_up_line_fmt, "最常命中 UP：${it.name.ifBlank { "未知UP" }}（${it.skipCount} 次，${it.uniqueVideoCount} 个视频）", it.name.ifBlank { localizedString(R.string.w15_unknown_up_compact, "未知UP") }, it.skipCount, it.uniqueVideoCount)
    } ?: localizedString(R.string.w15_sb_top_up_none, "最常命中 UP：暂无")
    listOf(topVideo, topUp).forEach { line ->
        wrapShareText(line, bodyPaint, width - horizontalPadding * 2 - 40f).forEach { wrapped ->
            canvas.drawText(wrapped, horizontalPadding, y, bodyPaint)
            y += 44f
        }
        y += 16f
    }

    canvas.drawText(localizedString(R.string.w15_generated_by_bilipai, "由 BiliPai 生成"), horizontalPadding, 1408f, subtitlePaint)
    return bitmap
}

private fun drawSponsorShareCard(
    canvas: Canvas,
    paint: Paint,
    left: Float,
    top: Float,
    right: Float,
    bottom: Float
) {
    canvas.drawRoundRect(left, top, right, bottom, 28f, 28f, paint)
}

private fun wrapShareText(
    text: String,
    paint: Paint,
    maxWidth: Float
): List<String> {
    if (paint.measureText(text) <= maxWidth) return listOf(text)
    val result = mutableListOf<String>()
    var current = ""
    text.forEach { char ->
        val next = current + char
        if (paint.measureText(next) > maxWidth && current.isNotEmpty()) {
            result += current
            current = char.toString()
        } else {
            current = next
        }
    }
    if (current.isNotEmpty()) result += current
    return result
}

/**
 * 空降助手配置
 */
@Serializable
data class SponsorBlockConfig(
    val autoSkip: Boolean = true,
    val markerModeRaw: String = SponsorBlockMarkerMode.SPONSOR_ONLY.name,
    val skipSponsor: Boolean = true,
    val skipIntro: Boolean = true,
    val skipOutro: Boolean = true,
    val skipInteraction: Boolean = true,
    val categoryBehaviorRaw: Map<String, String> = emptyMap(),
    val categoryColorHex: Map<String, String> = emptyMap(),
    val minimumSegmentDurationSeconds: Float = 0f,
    val skipToastEnabled: Boolean = true,
    val feedBadgeEnabled: Boolean = true,
    val dataSourceModeRaw: String = "",
    val localAutoDetectEnabled: Boolean = true,
    val localDetectChaptersEnabled: Boolean = true,
    val localDetectAiSummaryEnabled: Boolean = true,
    val localDetectCommentsEnabled: Boolean = true,
    val localDetectSubtitlesEnabled: Boolean = true,
    val localDetectDanmakuEnabled: Boolean = true,
    val localLowConfidenceManualOnly: Boolean = true,
    val serverBaseUrl: String = SponsorBlockRepository.DEFAULT_BASE_URL,
    val userId: String = "",
    val communityTrackingEnabled: Boolean = false,
    val communityContributionEnabled: Boolean = false,
    val dailySummaryNotificationEnabled: Boolean = false,
    val dailySummaryNotificationPrefix: String = DEFAULT_DAILY_SUMMARY_PREFIX
) {
    val markerMode: SponsorBlockMarkerMode
        get() = com.android.purebilibili.data.model.response.resolveSponsorBlockMarkerMode(markerModeRaw)

    val dataSourceMode: SponsorBlockDataSourceMode
        get() = resolveSponsorBlockDataSourceMode(dataSourceModeRaw)

    val requestedCategories: List<String>
        get() = com.android.purebilibili.data.model.response.SponsorCategory.ALL_CATEGORIES
            .filter { behaviorFor(it) != SponsorBlockSegmentBehavior.DISABLED }

    fun behaviorFor(category: String): SponsorBlockSegmentBehavior {
        if (category in SponsorCategory.AIGC_CATEGORIES) {
            return if (categoryBehaviorRaw[category] == SponsorBlockSegmentBehavior.DISABLED.name) {
                SponsorBlockSegmentBehavior.DISABLED
            } else {
                SponsorBlockSegmentBehavior.MARKER_ONLY
            }
        }
        val legacyFallback = if (autoSkip) SponsorBlockSegmentBehavior.AUTOMATIC else SponsorBlockSegmentBehavior.MANUAL
        return resolveSponsorBlockSegmentBehavior(category, categoryBehaviorRaw, legacyFallback)
    }

    fun normalized(generateUserId: Boolean = true): SponsorBlockConfig {
        val migratedBehaviors = if (categoryBehaviorRaw.isEmpty()) {
            defaultSponsorBlockCategoryBehaviors(
                autoSkip = autoSkip,
                skipSponsor = skipSponsor,
                skipIntro = skipIntro,
                skipOutro = skipOutro,
                skipInteraction = skipInteraction
            ).mapValues { it.value.name }
        } else {
            categoryBehaviorRaw.mapValues { (_, value) ->
                SponsorBlockSegmentBehavior.entries.firstOrNull { it.name == value }?.name
                    ?: SponsorBlockSegmentBehavior.MANUAL.name
            }
        }
        return copy(
            markerModeRaw = markerMode.name,
            dataSourceModeRaw = dataSourceMode.name,
            categoryBehaviorRaw = migratedBehaviors,
            categoryColorHex = categoryColorHex.mapNotNull { (category, color) ->
                color.takeIf { category in com.android.purebilibili.data.model.response.SponsorCategory.ALL_CATEGORIES &&
                    Regex("^#[0-9a-fA-F]{6}$").matches(it) }?.let { category to it.uppercase() }
            }.toMap(),
            minimumSegmentDurationSeconds = minimumSegmentDurationSeconds.coerceAtLeast(0f),
            serverBaseUrl = resolveSponsorBlockServerUrl(serverBaseUrl),
            userId = if (generateUserId) userId.ifBlank(::generateSponsorBlockUserId) else userId,
        )
    }

    companion object {
        const val DEFAULT_DAILY_SUMMARY_PREFIX = "今日空降助手已帮你节省"

        fun default(): SponsorBlockConfig = SponsorBlockConfig(
            markerModeRaw = SponsorBlockMarkerMode.ALL_SKIPPABLE.name,
            categoryBehaviorRaw = SponsorCategory.ALL_CATEGORIES.associateWith { category ->
                if (category in SponsorCategory.AIGC_CATEGORIES) {
                    SponsorBlockSegmentBehavior.MARKER_ONLY.name
                } else {
                    SponsorBlockSegmentBehavior.SKIP_ONCE.name
                }
            },
        )
    }
}

private val SponsorBlockMarkerMode.label: String
    get() = when (this) {
        SponsorBlockMarkerMode.OFF -> localizedString(R.string.w15_off, "关闭")
        SponsorBlockMarkerMode.SPONSOR_ONLY -> localizedString(R.string.w15_sb_marker_sponsor_only, "仅恰饭")
        SponsorBlockMarkerMode.ALL_SKIPPABLE -> localizedString(R.string.w15_sb_marker_all, "全部可跳过")
    }

private fun formatPluginEventTime(timestampMs: Long): String {
    return Instant.ofEpochMilli(timestampMs)
        .atZone(ZoneId.systemDefault())
        .format(PLUGIN_EVENT_TIME_FORMATTER)
}
