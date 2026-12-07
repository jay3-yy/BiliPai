package com.android.purebilibili.feature.video.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.plugin.sdk.CdnLineDiagnostic
import com.android.purebilibili.feature.plugin.CdnTransferControls
import com.android.purebilibili.feature.plugin.CdnTransferPanel
import com.android.purebilibili.feature.plugin.CdnTransferRuntime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import com.android.purebilibili.feature.video.viewmodel.PlaybackRecoveryUpdate
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import androidx.compose.ui.platform.LocalContext

internal val LocalPlaybackRecoveryUpdate = compositionLocalOf<PlaybackRecoveryUpdate?> { null }
internal val LocalCopyPlaybackRecoveryReport = compositionLocalOf<(() -> Unit)?> { null }

/** Wiring for the native player settings sheet; the shared diagnostics panel renders plain state. */
@Composable
internal fun PlaybackCdnDiagnostics(
    diagnostics: List<CdnLineDiagnostic>,
    checking: Boolean,
    canCheck: Boolean,
    onCheck: () -> Unit,
    onSwitchTo: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by CdnTransferRuntime.state.collectAsStateWithLifecycle()
    val playbackRecovery = LocalPlaybackRecoveryUpdate.current
    val copyRecoveryReport = LocalCopyPlaybackRecoveryReport.current
    val plugin = PluginManager.getEnabledPlugin(CdnTransferControls::class)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var message by remember { mutableStateOf<String?>(null) }
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        playbackRecovery?.let { AppText(it.message) }
        if (copyRecoveryReport != null) {
            AppTextButton(onClick = copyRecoveryReport) {
                AppText(stringResource(if (playbackRecovery != null) R.string.w9v_copy_recovery_timeline else R.string.w9v_copy_playback_diag))
            }
        }
        AppButton(
            modifier = Modifier.fillMaxWidth(),
            enabled = canCheck,
            onClick = {
                CdnTransferRuntime.restoreRoutes()
                val best = diagnostics.maxByOrNull { diagnostic ->
                    state.nodes.firstOrNull { it.host == diagnostic.host }?.speedBps
                        ?: ((diagnostic.speedKbps ?: 0) * 125L)
                }
                best?.let { onSwitchTo(it.index) }
                message = context.getString(R.string.w9v_cdn_auto_restored)
            }
        ) {
            AppText(stringResource(if (state.preferredHost == null) R.string.w9v_cdn_auto_select else R.string.w9v_cdn_restore_auto))
        }
        if (plugin == null) AppText(stringResource(R.string.w9v_cdn_plugin_tip))
        message?.let { AppText(it) }
        CdnTransferPanel(
            state = state,
            diagnostics = diagnostics,
            checking = checking,
            canCheck = canCheck,
            parallelEnabled = state.parallelEnabled,
            experimentalRewriteEnabled = plugin?.canUseParallelDownload() != true,
            onParallelChange = { enabled ->
                scope.launch {
                    try {
                        plugin?.setParallelDownloadEnabled(enabled)
                        val cellular = plugin?.currentParallelConfig()?.allowCellular == true
                        message = if (enabled) {
                            context.getString(if (cellular) R.string.w9v_cdn_parallel_wifi_mobile_on else R.string.w9v_cdn_parallel_wifi_only_on)
                        } else {
                            context.getString(R.string.w9v_cdn_parallel_off)
                        }
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        message = context.getString(R.string.w9v_save_failed_retry)
                    }
                }
            },
            onMirrorModeChange = if (plugin != null) { mode ->
                scope.launch {
                    try {
                        plugin.setParallelMirrorMode(mode)
                        message = context.getString(R.string.w9v_cdn_multinode_switched_fmt, mode.label)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        message = context.getString(R.string.w9v_save_failed_retry)
                    }
                }
            } else null,
            onConcurrencyPresetChange = if (plugin != null) { preset ->
                scope.launch {
                    try {
                        plugin.setParallelConcurrencyPreset(preset)
                        message = if (preset.isAuto) {
                            context.getString(R.string.w9v_cdn_threads_auto_fmt, preset.maxConnections)
                        } else {
                            context.getString(R.string.w9v_cdn_threads_fixed_fmt, preset.maxConnections)
                        }
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        message = context.getString(R.string.w9v_save_failed_retry)
                    }
                }
            } else null,
            onAllowCellularChange = if (plugin != null) { allow ->
                scope.launch {
                    try {
                        plugin.setParallelAllowCellular(allow)
                        message = context.getString(if (allow) R.string.w9v_cdn_parallel_mobile_allowed else R.string.w9v_cdn_parallel_wifi_only_restored)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        message = context.getString(R.string.w9v_save_failed_retry)
                    }
                }
            } else null,
            onCheck = onCheck,
            onAvoid = CdnTransferRuntime::avoid,
            onRestore = CdnTransferRuntime::restoreRoutes,
            parallelUnavailableReason = if (plugin == null) stringResource(R.string.w9v_cdn_parallel_requires_plugin) else null,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
