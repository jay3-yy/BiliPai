package com.android.purebilibili.feature.plugin

import com.android.purebilibili.core.plugin.BuiltinPluginIds

import com.android.purebilibili.core.ui.AppContentColors

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.plugin.BuiltinPlugin
import com.android.purebilibili.plugin.sdk.PluginCapabilityManifest
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.plugin.PluginStore
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppSliderPreference
import com.android.purebilibili.core.ui.components.AppSwitchPreference
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.plugin.sdk.Anime4KConfig
import com.android.purebilibili.plugin.sdk.Anime4KPreset
import com.android.purebilibili.feature.anime4k.FSR_SHARPNESS_SLIDER_STEPS
import com.android.purebilibili.plugin.sdk.VideoEnhancementAlgorithm
import com.android.purebilibili.feature.anime4k.VideoEnhancementConfigLoadGuard
import com.android.purebilibili.feature.anime4k.decodeVideoEnhancementConfig
import com.android.purebilibili.feature.anime4k.encodeVideoEnhancementConfig
import com.android.purebilibili.feature.anime4k.normalizeFsrSharpness
import com.android.purebilibili.feature.anime4k.resolveConfigAfterRememberAcrossVideosChange
import com.android.purebilibili.feature.anime4k.resolveConfigAfterVideoEnhancementToggle
import com.android.purebilibili.feature.anime4k.resolveAnime4KPresetLabel
import com.android.purebilibili.feature.anime4k.shouldConfirmRememberAcrossVideosChange
import com.android.purebilibili.plugin.sdk.VideoEnhancementPluginApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.util.localizedString
import com.android.purebilibili.core.ui.AppDialogAction

private const val TAG = "Anime4KPlugin"

/**
 * Anime4K 是内置插件：插件层负责配置和可见性，播放器输出仍由 VideoOutputRouter 管理。
 */
class Anime4KPlugin : BuiltinPlugin, VideoEnhancementPluginApi {

    override val id: String = BuiltinPluginIds.VIDEO_ENHANCEMENT
    override val name: String get() = localizedString(R.string.w15_a4k_plugin_name, "画质增强")
    override val description: String get() = localizedString(R.string.w15_a4k_plugin_desc, "提供 Anime4K 与 AMD FSR 1.0 实时画质增强")
    override val version: String = "0.4.0"
    override val author: String get() = localizedString(R.string.w15_author_bilipai, "BiliPai项目组")
    override val icon: ImageVector = Icons.Outlined.HighQuality
    override val capabilityManifest: PluginCapabilityManifest = PluginCapabilityManifest(
        pluginId = id,
        displayName = name,
        version = version,
        apiVersion = 1,
        entryClassName = Anime4KPlugin::class.java.name,
        capabilities = emptySet()
    )

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val configSaveMutex = Mutex()
    private var config = Anime4KConfig()
    private val configLoadGuard = VideoEnhancementConfigLoadGuard()
    private val _configState = MutableStateFlow(config)
    override val configState: StateFlow<Anime4KConfig> = _configState.asStateFlow()

    override suspend fun onEnable() {
        loadConfig()
        Logger.d(TAG, "画质增强插件已启用")
    }

    override fun setPreset(preset: Anime4KPreset) {
        updateConfig(config.copy(preset = preset))
    }

    override fun setAlgorithm(algorithm: VideoEnhancementAlgorithm) {
        updateConfig(config.copy(algorithm = algorithm))
    }

    override fun setFsrSharpness(strength: Float) {
        updateConfig(config.copy(fsrSharpness = normalizeFsrSharpness(strength)))
    }

    override fun setRememberAcrossVideos(enabled: Boolean, currentVideoEnabled: Boolean) {
        updateConfig(
            resolveConfigAfterRememberAcrossVideosChange(
                config = config,
                rememberAcrossVideos = enabled,
                currentVideoEnabled = currentVideoEnabled
            )
        )
    }

    override fun rememberCurrentVideoEnabled(enabled: Boolean) {
        updateConfig(resolveConfigAfterVideoEnhancementToggle(config, enabled))
    }

    private fun updateConfig(value: Anime4KConfig) {
        if (config == value) return
        configLoadGuard.markLocalChange()
        config = value
        _configState.value = value
        ioScope.launch {
            runCatching {
                configSaveMutex.withLock {
                    // Persist the latest snapshot in write order, not a stale queued setter value.
                    PluginStore.setConfigJson(
                        context = PluginManager.getContext(),
                        pluginId = id,
                        configJson = encodeVideoEnhancementConfig(_configState.value)
                    )
                }
            }.onFailure { error ->
                Logger.e(TAG, "保存画质增强配置失败", error)
            }
        }
    }

    private suspend fun loadConfig() {
        val loadedConfig = runCatching {
            val raw = PluginStore.getConfigJson(PluginManager.getContext(), id)
            if (raw.isNullOrBlank()) {
                Anime4KConfig()
            } else {
                decodeVideoEnhancementConfig(raw)
            }
        }.onFailure { error ->
            Logger.e(TAG, "读取画质增强配置失败", error)
        }.getOrDefault(Anime4KConfig())
        if (!configLoadGuard.shouldApplyLoadedConfig()) {
            Logger.d(TAG, "保留本次进程中刚修改的画质增强配置")
            return
        }
        config = loadedConfig
        _configState.value = config
    }

    @Composable
    override fun SettingsContent() {
        val configSnapshot by configState.collectAsStateWithLifecycle()
        var showRememberWarning by remember { mutableStateOf(false) }
        val anime4kOptions = remember {
            listOf(
                Anime4KPreset.FAST,
                Anime4KPreset.QUALITY
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppText(stringResource(R.string.w15_a4k_algo), style = MaterialTheme.typography.titleSmall)
            VideoEnhancementAlgorithm.entries.forEach { algorithm ->
                AppFilterChip(
                    selected = configSnapshot.algorithm == algorithm,
                    onClick = { setAlgorithm(algorithm) },
                    label = {
                        AppText(
                            when (algorithm) {
                                VideoEnhancementAlgorithm.ANIME4K -> stringResource(R.string.w15_a4k_algo_anime4k)
                                VideoEnhancementAlgorithm.FSR_1_0 -> stringResource(R.string.w15_a4k_algo_fsr)
                            }
                        )
                    }
                )
            }
            AppText(
                text = stringResource(R.string.w15_a4k_bypass_note),
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText()
            )
            if (configSnapshot.algorithm == VideoEnhancementAlgorithm.ANIME4K) {
                AppText(stringResource(R.string.w15_a4k_cnn_model), style = MaterialTheme.typography.titleSmall)
                anime4kOptions.forEach { preset ->
                    AppFilterChip(
                        selected = configSnapshot.preset == preset,
                        onClick = { setPreset(preset) },
                        label = { AppText(resolveAnime4KPresetLabel(preset)) }
                    )
                }
            } else {
                AppSliderPreference(
                    icon = com.android.purebilibili.feature.settings.rememberSettingsSemanticIcon(com.android.purebilibili.feature.settings.SettingsIconRole.FSR_SHARPNESS),
                    title = stringResource(R.string.w15_a4k_fsr_sharpness),
                    subtitle = stringResource(R.string.w15_a4k_fsr_sharpness_sub),
                    value = configSnapshot.fsrSharpness,
                    onValueChange = ::setFsrSharpness,
                    valueRange = 0f..1f,
                    steps = FSR_SHARPNESS_SLIDER_STEPS,
                    valueLabel = "${(configSnapshot.fsrSharpness * 100).toInt()}%"
                )
            }

            AppSwitchPreference(
                icon = com.android.purebilibili.feature.settings.rememberSettingsSemanticIcon(com.android.purebilibili.feature.settings.SettingsIconRole.REMEMBER_FILTER_STATE),
                title = stringResource(R.string.w15_a4k_remember_toggle),
                subtitle = if (configSnapshot.rememberAcrossVideos) {
                    stringResource(R.string.w15_a4k_remember_on_sub)
                } else {
                    stringResource(R.string.w15_a4k_remember_off_sub)
                },
                checked = configSnapshot.rememberAcrossVideos,
                onCheckedChange = { requestedValue ->
                    if (
                        shouldConfirmRememberAcrossVideosChange(
                            currentValue = configSnapshot.rememberAcrossVideos,
                            requestedValue = requestedValue
                        )
                    ) {
                        showRememberWarning = true
                    } else {
                        setRememberAcrossVideos(
                            enabled = requestedValue,
                            currentVideoEnabled = false
                        )
                    }
                }
            )
        }

        if (showRememberWarning) {
            AppAlertDialog(
                onDismissRequest = { showRememberWarning = false },
                title = { AppText(stringResource(R.string.w15_a4k_remember_dialog_title)) },
                text = {
                    AppText(
                        stringResource(R.string.w15_a4k_remember_dialog_body)
                    )
                },
                confirmButton = {
                    AppDialogAction(
                        onClick = {
                            setRememberAcrossVideos(
                                enabled = true,
                                currentVideoEnabled = false
                            )
                            showRememberWarning = false
                        }
                    ) {
                        AppText(stringResource(R.string.w15_a4k_enable_memory))
                    }
                },
                dismissButton = {
                    AppDialogAction(onClick = { showRememberWarning = false }) {
                        AppText(stringResource(R.string.w15_cancel))
                    }
                }
            )
        }
    }
}
