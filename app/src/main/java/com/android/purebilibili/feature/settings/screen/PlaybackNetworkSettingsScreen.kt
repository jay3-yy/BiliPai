// 文件路径: feature/settings/screen/PlaybackNetworkSettingsScreen.kt
package com.android.purebilibili.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.R
import com.android.purebilibili.core.network.policy.AppDohProvider
import com.android.purebilibili.core.network.policy.AppDohSettings
import com.android.purebilibili.core.network.policy.validateDohEndpoint
import com.android.purebilibili.core.plugin.BuiltinPluginIds
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.store.AppDohStore
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppLazyColumn
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppPreference
import com.android.purebilibili.core.ui.components.AppPreferenceDivider
import com.android.purebilibili.core.ui.components.AppPreferenceGroup
import com.android.purebilibili.core.ui.components.AppPreferenceSectionTitle
import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppSwitchPreference
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.feature.live.normalizeLiveCdnHost
import com.android.purebilibili.feature.plugin.CdnAccelerationMode
import com.android.purebilibili.feature.plugin.CdnConcurrencyPreset
import com.android.purebilibili.feature.plugin.CdnParallelMirrorMode
import com.android.purebilibili.feature.plugin.CdnRegionPlugin
import com.android.purebilibili.feature.plugin.CdnTransferControls
import com.android.purebilibili.feature.plugin.CdnTransferRuntime
import com.android.purebilibili.feature.plugin.PlaybackCdnPreference
import com.android.purebilibili.feature.settings.ui.LocalSettingsTopContentPadding
import com.android.purebilibili.feature.settings.ui.SettingsPageScaffold
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import com.android.purebilibili.core.ui.AppDialogAction

/**
 * 播放设置下的唯一「网络与线路」二级设置页：
 * 统一收纳播放线路与测速、多节点并发与缓冲、应用代理与直播 CDN、以及可折叠的高级诊断/属地规则。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlaybackNetworkSettingsPage(
    headerBlurEnabled: Boolean,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val bottomContentPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val playbackCdnPreferenceValue by remember(context) { SettingsManager.getPlaybackCdnPreference(context) }
        .collectAsStateWithLifecycle(initialValue = PlaybackCdnPreference.DEFAULT.storageValue)
    val playbackCdnPreference = remember(playbackCdnPreferenceValue) {
        PlaybackCdnPreference.fromStorageValue(playbackCdnPreferenceValue)
    }
    val resilientVideoBuffer by remember(context) { SettingsManager.getResilientVideoBuffer(context) }
        .collectAsStateWithLifecycle(
            initialValue = remember(context) { SettingsManager.getResilientVideoBufferSync(context) }
        )
    val weakNetworkDegradePromptEnabled by remember(context) {
        SettingsManager.getWeakNetworkDegradePromptEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    val weakNetworkAdaptiveState by remember(context) {
        SettingsManager.getWeakNetworkAdaptiveLearningState(context)
    }.collectAsStateWithLifecycle(
        initialValue = com.android.purebilibili.feature.video.ui.overlay.WeakNetworkAdaptiveState()
    )
    val liveCdnHost by remember(context) { SettingsManager.getLiveCdnHost(context) }
        .collectAsStateWithLifecycle(initialValue = null)
    val dohSettings by AppDohStore.settings.collectAsStateWithLifecycle()
    val transferState by CdnTransferRuntime.state.collectAsStateWithLifecycle()
    var pluginRefreshTick by remember { mutableStateOf(0) }
    val cdnControls = remember(pluginRefreshTick) { PluginManager.getEnabledPlugin(CdnTransferControls::class) }
    val cdnRegionPlugin = remember(pluginRefreshTick) { PluginManager.getEnabledPlugin(CdnRegionPlugin::class) }

    var showAdvancedSection by rememberSaveable { mutableStateOf(false) }
    var editingLiveCdnHost by rememberSaveable { mutableStateOf(false) }
    var liveHostDraft by remember { mutableStateOf("") }
    var liveHostError by remember { mutableStateOf<String?>(null) }
    var editingCustomDoh by rememberSaveable { mutableStateOf(false) }
    var customDohDraft by remember { mutableStateOf("") }
    var customDohError by remember { mutableStateOf<String?>(null) }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val focusRequest by SettingsSearchFocusController.request.collectAsStateWithLifecycle()
    LaunchedEffect(focusRequest?.token) {
        val request = focusRequest ?: return@LaunchedEffect
        val targetIndex = when (request.settingId) {
            "playback.playback_cdn_preference" -> 1
            "playback.resilient_video_buffer",
            "playback.weak_network_degrade_prompt_enabled" -> 3
            else -> null
        } ?: return@LaunchedEffect
        androidx.compose.runtime.withFrameNanos { }
        listState.scrollToItem(targetIndex)
        clearUnclaimedSettingsFocusRequest(request.token)
    }

    SettingsPageScaffold(
        title = stringResource(R.string.playback_network_hub_title),
        onBack = onBack,
        backContentDescription = stringResource(R.string.common_back),
        bottomContentPadding = bottomContentPadding,
        scrollHost = SettingsPageScrollHost.External,
        externalContentHandlesTopPadding = true,
        topBarBlurEnabled = headerBlurEnabled,
    ) {
        AppLazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = LocalSettingsTopContentPadding.current,
                bottom = bottomContentPadding + 24.dp,
            ),
        ) {
            // 1. 播放线路与测速
            item(key = "net_section_routing_title") {
                AppPreferenceSectionTitle(stringResource(R.string.playback_network_section_routing))
            }
            item(key = "net_section_routing") {
                AppPreferenceGroup {
                    SettingsItemAnchor("playback.playback_cdn_preference") {
                        PlaybackCdnPreferenceMenu(
                            icon = rememberSettingsVector(R.drawable.ms_router_24),
                            title = settingItemTitle("playback.playback_cdn_preference", context),
                            preference = playbackCdnPreference,
                            onPreferenceChange = { preference ->
                                scope.launch {
                                    SettingsManager.setPlaybackCdnPreference(context, preference.storageValue)
                                }
                            },
                        )
                    }
                }
            }

            // 2. 加速与缓冲
            item(key = "net_section_accel_title") {
                AppPreferenceSectionTitle(stringResource(R.string.playback_network_section_accel))
            }
            item(key = "net_section_accel") {
                val canConfigureParallel = cdnControls?.canUseParallelDownload() == true
                val accelerationMode = transferState.accelerationMode
                val mirrorMode = transferState.mirrorMode
                val concurrencyPreset = transferState.concurrencyPreset
                val allowCellular = transferState.allowCellular

                AppPreferenceGroup {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppText(
                            text = stringResource(R.string.w15_cdn_accel_mode_title),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        AppSegmentedControl(
                            options = remember {
                                CdnAccelerationMode.entries.map { AppSegmentOption(it, it.label) }
                            },
                            selectedValue = accelerationMode,
                            modifier = Modifier.fillMaxWidth(),
                            onSelectionChange = { mode ->
                                if (canConfigureParallel) {
                                    scope.launch {
                                        try {
                                            cdnControls?.setAccelerationMode(mode)
                                        } catch (error: CancellationException) {
                                            throw error
                                        } catch (_: Exception) {
                                            AppStatusPillBus.showOrToast(
                                                context,
                                                context.getString(R.string.w9v_save_failed_retry),
                                            )
                                        }
                                    }
                                }
                            },
                        )
                        AppText(
                            text = when {
                                cdnControls == null -> stringResource(R.string.w9v_cdn_parallel_requires_plugin)
                                !canConfigureParallel -> stringResource(R.string.w15_cdn_disable_rewrite_first)
                                else -> accelerationMode.description
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = AppContentColors.secondaryText(),
                        )
                        if (cdnControls == null) {
                            AppButton(
                                onClick = {
                                    scope.launch {
                                        PluginManager.setEnabled(BuiltinPluginIds.PLAYBACK_CDN, true)
                                        pluginRefreshTick++
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                AppText(stringResource(R.string.w15_enable))
                            }
                        }

                        if (canConfigureParallel && accelerationMode != CdnAccelerationMode.OFF) {
                            Spacer(modifier = Modifier.height(4.dp))
                            AppText(
                                text = stringResource(R.string.w15_cdn_thread_cap),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            AppSegmentedControl(
                                options = remember {
                                    CdnConcurrencyPreset.entries.map { AppSegmentOption(it, it.label) }
                                },
                                selectedValue = concurrencyPreset,
                                modifier = Modifier.fillMaxWidth(),
                                onSelectionChange = { preset ->
                                    scope.launch {
                                        try {
                                            cdnControls?.setParallelConcurrencyPreset(preset)
                                        } catch (error: CancellationException) {
                                            throw error
                                        } catch (_: Exception) {
                                            AppStatusPillBus.showOrToast(
                                                context,
                                                context.getString(R.string.w9v_save_failed_retry),
                                            )
                                        }
                                    }
                                },
                            )
                        }
                    }

                    if (canConfigureParallel && accelerationMode != CdnAccelerationMode.OFF) {
                        AppPreferenceDivider()
                        // 6 项节点池策略改用单选弹窗/菜单，避免窄屏与大字体下分段条裁剪。
                        SettingsSingleChoicePreference(
                            title = stringResource(R.string.w15_cdn_multinode_mode),
                            subtitle = mirrorMode.description,
                            options = remember {
                                CdnParallelMirrorMode.entries.map {
                                    AppSegmentOption(it, it.label, description = it.description)
                                }
                            },
                            selectedValue = mirrorMode,
                            onSelectionChange = { mode ->
                                scope.launch {
                                    try {
                                        cdnControls?.setParallelMirrorMode(mode)
                                    } catch (error: CancellationException) {
                                        throw error
                                    } catch (_: Exception) {
                                        AppStatusPillBus.showOrToast(
                                            context,
                                            context.getString(R.string.w9v_save_failed_retry),
                                        )
                                    }
                                }
                            },
                        )
                        AppPreferenceDivider()
                        AppSwitchPreference(
                            title = stringResource(R.string.w15_cdn_allow_cellular),
                            subtitle = stringResource(R.string.w15_cdn_allow_cellular_desc),
                            checked = allowCellular,
                            onCheckedChange = { allow ->
                                scope.launch {
                                    try {
                                        cdnControls?.setParallelAllowCellular(allow)
                                    } catch (error: CancellationException) {
                                        throw error
                                    } catch (_: Exception) {
                                        AppStatusPillBus.showOrToast(
                                            context,
                                            context.getString(R.string.w9v_save_failed_retry),
                                        )
                                    }
                                }
                            },
                        )
                    }

                    AppPreferenceDivider()
                    SettingsItemAnchor("playback.resilient_video_buffer") {
                        AppSwitchPreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.RESILIENT_VIDEO_BUFFER),
                            title = playbackSettingTitle("playback.resilient_video_buffer", context),
                            subtitle = stringResource(R.string.pb_resilient_buffer_subtitle),
                            checked = resilientVideoBuffer,
                            onCheckedChange = { enabled ->
                                scope.launch { SettingsManager.setResilientVideoBuffer(context, enabled) }
                            },
                            iconTint = AppContentColors.secondaryText(),
                        )
                    }

                    AppPreferenceDivider()
                    SettingsItemAnchor("playback.weak_network_degrade_prompt_enabled") {
                        AppSwitchPreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.WEAK_NETWORK_DEGRADE_PROMPT),
                            title = playbackSettingTitle("playback.weak_network_degrade_prompt_enabled", context),
                            subtitle = com.android.purebilibili.feature.video.ui.overlay.resolveWeakNetworkDegradeSettingSubtitle(
                                enabled = weakNetworkDegradePromptEnabled,
                                state = weakNetworkAdaptiveState,
                                context = context,
                            ),
                            checked = weakNetworkDegradePromptEnabled,
                            onCheckedChange = { enabled ->
                                scope.launch {
                                    SettingsManager.setWeakNetworkDegradePromptEnabled(context, enabled)
                                }
                            },
                            iconTint = AppContentColors.secondaryText(),
                            titleTrailingContent = if (weakNetworkDegradePromptEnabled && weakNetworkAdaptiveState.hasLearnedFeedback) {
                                {
                                    AppSurface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                        onClick = {
                                            scope.launch {
                                                SettingsManager.resetWeakNetworkPromptLearning(context)
                                            }
                                            AppStatusPillBus.showOrToast(
                                                context,
                                                context.getString(R.string.pb_weak_net_reset_toast),
                                            )
                                        },
                                    ) {
                                        AppText(
                                            text = stringResource(R.string.pb_reset_habit),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                            } else {
                                null
                            },
                        )
                    }
                }
            }

            // 3. 代理与直播线路
            item(key = "net_section_proxy_title") {
                AppPreferenceSectionTitle(stringResource(R.string.playback_network_section_proxy))
            }
            item(key = "net_section_proxy") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    NetworkProxySection()
                    AppPreferenceGroup {
                        AppPreference(
                            icon = rememberSettingsVector(R.drawable.ms_router_24),
                            title = stringResource(R.string.w12_live_cdn_host_title),
                            subtitle = stringResource(R.string.w12_live_cdn_host_default_hint),
                            value = liveCdnHost ?: stringResource(R.string.w12_default),
                            onClick = {
                                liveHostDraft = liveCdnHost.orEmpty()
                                liveHostError = null
                                editingLiveCdnHost = true
                            },
                        )
                    }
                }
            }

            // 4. 高级与诊断（默认折叠）
            item(key = "net_section_advanced_title") {
                AppPreferenceSectionTitle(stringResource(R.string.playback_network_section_advanced))
            }
            item(key = "net_section_advanced") {
                AppPreferenceGroup {
                    AppSwitchPreference(
                        title = stringResource(R.string.playback_network_advanced_toggle),
                        checked = showAdvancedSection,
                        onCheckedChange = { showAdvancedSection = it },
                    )
                    if (showAdvancedSection) {
                        AppPreferenceDivider()
                        val dohSubtitle = when {
                            dohSettings.provider == AppDohProvider.SYSTEM ->
                                stringResource(R.string.playback_network_doh_system_subtitle)
                            dohSettings.provider == AppDohProvider.CUSTOM && !dohSettings.isActive ->
                                stringResource(R.string.playback_network_doh_custom_empty_subtitle)
                            else ->
                                stringResource(
                                    R.string.playback_network_doh_active_subtitle_fmt,
                                    dohSettings.activeEndpointHost.orEmpty(),
                                )
                        }
                        SettingsSingleChoicePreference(
                            title = stringResource(R.string.playback_network_doh_title),
                            subtitle = dohSubtitle,
                            options = remember {
                                AppDohProvider.entries.map {
                                    AppSegmentOption(it, it.displayName, description = it.description)
                                }
                            },
                            selectedValue = dohSettings.provider,
                            onSelectionChange = { provider ->
                                if (provider == AppDohProvider.CUSTOM) {
                                    customDohDraft = dohSettings.customEndpoint
                                    customDohError = null
                                    editingCustomDoh = true
                                } else {
                                    AppDohStore.save(context, dohSettings.copy(provider = provider))
                                }
                            },
                        )
                        if (dohSettings.provider == AppDohProvider.CUSTOM) {
                            AppPreferenceDivider()
                            AppPreference(
                                title = stringResource(R.string.playback_network_doh_custom_url_title),
                                subtitle = dohSettings.customEndpoint.ifBlank {
                                    stringResource(R.string.playback_network_doh_custom_url_hint)
                                },
                                onClick = {
                                    customDohDraft = dohSettings.customEndpoint
                                    customDohError = null
                                    editingCustomDoh = true
                                },
                            )
                        }
                        if (cdnRegionPlugin != null) {
                            AppPreferenceDivider()
                            cdnRegionPlugin.SettingsContent()
                        }
                    }
                }
            }
        }
    }

    if (editingLiveCdnHost) {
        AppAlertDialog(
            onDismissRequest = { editingLiveCdnHost = false },
            title = { AppText(stringResource(R.string.w12_live_cdn_host_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppOutlinedTextField(
                        value = liveHostDraft,
                        onValueChange = { liveHostDraft = it; liveHostError = null },
                        singleLine = true,
                        label = { AppText(stringResource(R.string.w12_live_cdn_host_label)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    AppText(
                        text = liveHostError ?: stringResource(R.string.w12_live_cdn_host_default_hint),
                        color = if (liveHostError != null) AppContentColors.error() else AppContentColors.secondaryText(),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        normalizeLiveCdnHost(liveHostDraft).onSuccess { host ->
                            scope.launch {
                                SettingsManager.setLiveCdnHost(context, host)
                                editingLiveCdnHost = false
                            }
                        }.onFailure { liveHostError = it.message }
                    }
                ) { AppText(stringResource(R.string.w12_save)) }
            },
            dismissButton = {
                AppDialogAction(onClick = { editingLiveCdnHost = false }) {
                    AppText(stringResource(R.string.w12_cancel))
                }
            },
        )
    }

    if (editingCustomDoh) {
        AppAlertDialog(
            onDismissRequest = { editingCustomDoh = false },
            title = { AppText(stringResource(R.string.playback_network_doh_custom_url_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppOutlinedTextField(
                        value = customDohDraft,
                        onValueChange = { customDohDraft = it; customDohError = null },
                        singleLine = true,
                        label = { AppText("https://dns.example.com/dns-query") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    AppText(
                        text = customDohError ?: stringResource(R.string.playback_network_doh_custom_url_hint),
                        color = if (customDohError != null) AppContentColors.error() else AppContentColors.secondaryText(),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        validateDohEndpoint(customDohDraft).onSuccess { endpoint ->
                            AppDohStore.save(
                                context,
                                AppDohSettings(
                                    provider = AppDohProvider.CUSTOM,
                                    customEndpoint = endpoint,
                                ),
                            )
                            editingCustomDoh = false
                        }.onFailure { customDohError = it.message }
                    }
                ) { AppText(stringResource(R.string.w12_save)) }
            },
            dismissButton = {
                AppDialogAction(onClick = { editingCustomDoh = false }) {
                    AppText(stringResource(R.string.w12_cancel))
                }
            },
        )
    }
}
