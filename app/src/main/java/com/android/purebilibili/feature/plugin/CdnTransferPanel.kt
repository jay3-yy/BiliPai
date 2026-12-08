package com.android.purebilibili.feature.plugin

import com.android.purebilibili.plugin.sdk.CdnLineDiagnostic

import com.android.purebilibili.core.ui.AppContentColors

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppCard
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import com.android.purebilibili.core.ui.components.AppLinearProgressIndicator
import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.core.ui.components.AppSwitch
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.feature.settings.AppSegmentedControl
import java.util.Locale
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.util.localizedString

/** Plain native UI: no network, player or storage access inside this section. */
@Composable
internal fun CdnTransferPanel(
    state: CdnTransferSnapshot,
    diagnostics: List<CdnLineDiagnostic>,
    checking: Boolean,
    canCheck: Boolean,
    parallelEnabled: Boolean,
    experimentalRewriteEnabled: Boolean,
    onParallelChange: (Boolean) -> Unit,
    onCheck: () -> Unit,
    onAvoid: (String) -> Unit,
    onRestore: () -> Unit,
    parallelUnavailableReason: String? = null,
    accelerationMode: CdnAccelerationMode = state.accelerationMode,
    onAccelerationModeChange: ((CdnAccelerationMode) -> Unit)? = null,
    mirrorMode: CdnParallelMirrorMode = state.mirrorMode,
    concurrencyPreset: CdnConcurrencyPreset = state.concurrencyPreset,
    allowCellular: Boolean = state.allowCellular,
    onMirrorModeChange: ((CdnParallelMirrorMode) -> Unit)? = null,
    onConcurrencyPresetChange: ((CdnConcurrencyPreset) -> Unit)? = null,
    onAllowCellularChange: ((Boolean) -> Unit)? = null,
    compactMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    var expandedHost by remember { mutableStateOf<String?>(null) }
    var sort by rememberSaveable { mutableStateOf(CdnResultSort.FASTEST) }
    val active = state.nodes.sumOf { it.active }
    val nodeByHost = state.nodes.associateBy { it.host }
    val diagnosticByHost = diagnostics.distinctBy { it.host }.associateBy { it.host }
    val hosts = (diagnosticByHost.keys + nodeByHost.keys).sortedWith(
        cdnResultComparator(
            sort = sort,
            completedRequests = { nodeByHost[it]?.completed ?: 0 },
            bytesPerSecond = {
                nodeByHost[it]?.speedBps?.takeIf { speed -> speed > 0 }
                    ?: diagnosticByHost[it]?.speedKbps?.times(125L)
            },
        ),
    )
    val highestSpeed = state.nodes.maxOfOrNull { it.speedBps }?.coerceAtLeast(1) ?: 1L
    val hasTemporarilyDisabledNodes = state.nodes.any { it.cooldownUntilMs > state.updatedAtMs || it.banned }
    AppCard(modifier = modifier) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppText(stringResource(R.string.w15_cdn_panel_title), style = MaterialTheme.typography.titleSmall)
            if (checking) {
                AppText(stringResource(R.string.w15_cdn_panel_probing), style = MaterialTheme.typography.bodySmall)
            } else {
                state.latestTransferEvent?.let { AppText(it, style = MaterialTheme.typography.bodySmall) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                CdnMetric(stringResource(R.string.w15_cdn_m_active), "$active", Modifier.weight(1f))
                CdnMetric(stringResource(R.string.w15_cdn_m_buffer), stringResource(R.string.w15_sec_fmt, state.bufferMs / 1_000), Modifier.weight(1f))
                CdnMetric(stringResource(R.string.w15_cdn_m_delivered), cdnBytes(state.deliveredBytes), Modifier.weight(1f))
            }
            AppLinearProgressIndicator(
                progress = { (state.bufferMs / 30_000f).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().semantics { stateDescription = localizedString(R.string.w15_cdn_buf_state_fmt, "前方缓冲 ${state.bufferMs / 1_000} 秒", state.bufferMs / 1_000) }
            )
            AppText(
                if (active > 0) stringResource(R.string.w15_cdn_streaming_fmt, cdnSpeed(state.speedHistory.lastOrNull() ?: 0)) else stringResource(R.string.w15_cdn_waiting_req),
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText()
            )
            val accelerationEnabled = accelerationMode != CdnAccelerationMode.OFF || parallelEnabled
            if (onAccelerationModeChange != null && !experimentalRewriteEnabled) {
                AppText(stringResource(R.string.w15_cdn_accel_mode_title), style = MaterialTheme.typography.bodyMedium)
                AppSegmentedControl(
                    options = remember {
                        CdnAccelerationMode.entries.map { AppSegmentOption(it, it.label) }
                    },
                    selectedValue = accelerationMode,
                    modifier = Modifier.fillMaxWidth(),
                    onSelectionChange = onAccelerationModeChange,
                )
                AppText(
                    accelerationMode.description,
                    style = MaterialTheme.typography.labelSmall,
                    color = AppContentColors.secondaryText(),
                )
            } else {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        AppText(stringResource(R.string.w15_cdn_parallel_dl), style = MaterialTheme.typography.bodyMedium)
                        AppText(
                            if (experimentalRewriteEnabled) {
                                parallelUnavailableReason ?: stringResource(R.string.w15_cdn_disable_rewrite_first)
                            } else {
                                val networkScope = stringResource(if (allowCellular) R.string.w15_cdn_net_wifi_cell else R.string.w15_cdn_net_wifi_only)
                                val threadDesc = if (concurrencyPreset.isAuto) {
                                    stringResource(R.string.w15_cdn_auto_ladder_fmt, concurrencyPreset.maxConnections)
                                } else {
                                    stringResource(R.string.w15_cdn_max_chunks_fmt, concurrencyPreset.maxConnections)
                                }
                                stringResource(R.string.w15_cdn_parallel_summary_fmt, networkScope, mirrorMode.label, threadDesc)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = AppContentColors.secondaryText()
                        )
                    }
                    AppSwitch(
                        checked = parallelEnabled,
                        enabled = !experimentalRewriteEnabled,
                        onCheckedChange = onParallelChange,
                        modifier = Modifier.semantics { stateDescription = localizedString(if (parallelEnabled) R.string.w15_cdn_parallel_on else R.string.w15_cdn_parallel_off, if (parallelEnabled) "并发下载已开启" else "并发下载已关闭") }
                    )
                }
            }
            if (!compactMode && accelerationEnabled && !experimentalRewriteEnabled) {
                if (onMirrorModeChange != null) {
                    com.android.purebilibili.feature.settings.SettingsSingleChoicePreference(
                        title = stringResource(R.string.w15_cdn_multinode_mode),
                        subtitle = mirrorMode.description,
                        options = remember {
                            CdnParallelMirrorMode.entries.map {
                                AppSegmentOption(it, it.label, description = it.description)
                            }
                        },
                        selectedValue = mirrorMode,
                        onSelectionChange = onMirrorModeChange,
                    )
                }
                if (onConcurrencyPresetChange != null) {
                    AppText(stringResource(R.string.w15_cdn_thread_cap), style = MaterialTheme.typography.bodyMedium)
                    AppSegmentedControl(
                        options = remember {
                            CdnConcurrencyPreset.entries.map { AppSegmentOption(it, it.label) }
                        },
                        selectedValue = concurrencyPreset,
                        modifier = Modifier.fillMaxWidth(),
                        onSelectionChange = onConcurrencyPresetChange,
                    )
                    val reasonSuffix = state.autoConcurrencyReason.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
                    AppText(
                        stringResource(R.string.w15_cdn_cur_cap_fmt, state.connections, reasonSuffix),
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
                if (onAllowCellularChange != null) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            AppText(stringResource(R.string.w15_cdn_allow_cellular), style = MaterialTheme.typography.bodyMedium)
                            AppText(
                                stringResource(R.string.w15_cdn_allow_cellular_desc),
                                style = MaterialTheme.typography.labelSmall,
                                color = AppContentColors.secondaryText(),
                            )
                        }
                        AppSwitch(
                            checked = allowCellular,
                            onCheckedChange = onAllowCellularChange,
                            modifier = Modifier.semantics {
                                stateDescription = localizedString(if (allowCellular) R.string.w15_cdn_cell_on else R.string.w15_cdn_cell_off, if (allowCellular) "移动网络并发已开启" else "移动网络并发已关闭")
                            }
                        )
                    }
                }
            }
            val ttfbSuffix = state.medianFirstByteMs.takeIf { it > 0L }?.let { " · TTFB ${it}ms" }.orEmpty()
            AppText(
                stringResource(R.string.w15_cdn_stats_line_fmt, cdnBytes(state.networkBytes), state.rescueCount, state.resumedCount, state.fallbackCount) +
                    (if (state.bannedHostCount > 0) stringResource(R.string.w15_cdn_banned_nodes_fmt, state.bannedHostCount) else "") +
                    ttfbSuffix,
                style = MaterialTheme.typography.labelSmall,
                color = AppContentColors.secondaryText()
            )
            if (state.speedHistory.isNotEmpty()) {
                var showHistory by remember { mutableStateOf(false) }
                AppButton(onClick = { showHistory = !showHistory }) {
                    AppText(stringResource(if (showHistory) R.string.w15_cdn_hide_trend else R.string.w15_cdn_show_trend))
                }
                if (showHistory) {
                    val maximum = state.speedHistory.maxOrNull()?.coerceAtLeast(1) ?: 1L
                    AppText(stringResource(R.string.w15_cdn_trend_caption), style = MaterialTheme.typography.labelSmall)
                    state.speedHistory.forEachIndexed { index, speed ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            AppLinearProgressIndicator(
                                progress = { speed.toFloat() / maximum },
                                modifier = Modifier.weight(1f).semantics { stateDescription = localizedString(R.string.w15_cdn_sample_cd_fmt, "第 ${index + 1} 个采样 ${cdnSpeed(speed)}", index + 1, cdnSpeed(speed)) }
                            )
                            AppText(cdnSpeed(speed), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            AppHorizontalDivider()
            AppText(stringResource(R.string.w15_cdn_accel_nodes), style = MaterialTheme.typography.titleSmall)
            if (hosts.isEmpty()) {
                AppText(stringResource(R.string.w15_cdn_nodes_hint), style = MaterialTheme.typography.bodySmall)
            } else {
                CdnResultSortSelector(sort) { sort = it }
            }
            hosts.forEach { host ->
                key(host) {
                    val node = nodeByHost[host]
                    val diagnostic = diagnosticByHost[host]
                    val cooling = (node?.cooldownUntilMs ?: 0) > state.updatedAtMs
                    val banned = node?.banned == true
                    AppCard(
                        onClick = { expandedHost = if (expandedHost == host) null else host },
                        modifier = Modifier.fillMaxWidth().semantics {
                            stateDescription = localizedString(if (expandedHost == host) R.string.w15_cdn_node_expanded else R.string.w15_cdn_node_collapsed, if (expandedHost == host) "节点详情已展开" else "点按查看节点详情")
                        }
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            AppText(host, style = MaterialTheme.typography.bodySmall)
                            val diagSpeed = diagnostic?.speedKbps
                            AppText(
                                when {
                                    banned -> stringResource(R.string.w15_cdn_node_banned)
                                    node != null && node.active > 0 -> stringResource(R.string.w15_cdn_node_active_fmt, node.active, cdnSpeed(node.speedBps))
                                    cooling -> stringResource(R.string.w15_cdn_node_cooling)
                                    node != null && node.speedBps > 0 -> stringResource(R.string.w15_cdn_node_ok_speed_fmt, cdnSpeed(node.speedBps))
                                    diagSpeed != null -> stringResource(R.string.w15_cdn_node_diag_kbps_fmt, diagSpeed)
                                    node != null && node.completed > 0 -> stringResource(R.string.w15_cdn_node_ok_untested)
                                    else -> stringResource(R.string.w15_cdn_node_waiting)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (cooling || banned) AppContentColors.error() else AppContentColors.secondaryText()
                            )
                            if (sort == CdnResultSort.MOST_USED) CdnCompletedRequestsLabel(node?.completed)
                            AppLinearProgressIndicator(
                                progress = { ((node?.speedBps ?: 0).toFloat() / highestSpeed).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (expandedHost == host) {
                                AppText(
                                    stringResource(R.string.w15_cdn_node_detail1_fmt, node?.firstByteMs?.let { "$it ms" } ?: stringResource(R.string.w15_cdn_unmeasured), node?.completed ?: 0, node?.failures ?: 0),
                                    style = MaterialTheme.typography.bodySmall
                                )
                                AppText(
                                    stringResource(R.string.w15_cdn_node_detail2_fmt, cdnBytes(node?.bytes ?: 0), node?.lastStatus?.let { stringResource(R.string.w15_cdn_node_http_fmt, it) }.orEmpty()),
                                    style = MaterialTheme.typography.labelSmall
                                )
                                AppButton(onClick = { onAvoid(host) }, enabled = !cooling && !banned) { AppText(stringResource(R.string.w15_cdn_deprioritize_1m)) }
                            }
                        }
                    }
                }
            }
            // Stack actions so large fonts and narrow plugin sheets keep usable touch targets.
            AppButton(onClick = onCheck, enabled = canCheck && !checking, modifier = Modifier.fillMaxWidth()) {
                AppText(stringResource(when { checking -> R.string.w15_cdn_checking; canCheck -> R.string.w15_cdn_check_routes; else -> R.string.w15_cdn_no_routes_to_check }))
            }
            if (checking) AppLinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            if (!canCheck) {
                AppText(
                    stringResource(R.string.w15_cdn_probe_tip),
                    style = MaterialTheme.typography.labelSmall,
                    color = AppContentColors.secondaryText()
                )
            }
            AppButton(onClick = onRestore, enabled = hasTemporarilyDisabledNodes, modifier = Modifier.fillMaxWidth()) {
                AppText(stringResource(if (hasTemporarilyDisabledNodes) R.string.w15_cdn_restore_auto else R.string.w15_cdn_auto_ok))
            }
            AppText(
                stringResource(R.string.w15_cdn_footer_note),
                style = MaterialTheme.typography.labelSmall,
                color = AppContentColors.secondaryText()
            )
        }
    }
}

@Composable
internal fun CdnResultSortSelector(sort: CdnResultSort, onSortChange: (CdnResultSort) -> Unit) {
    AppSegmentedControl(
        options = remember { CdnResultSort.entries.map { AppSegmentOption(it, it.label) } },
        selectedValue = sort,
        modifier = Modifier.fillMaxWidth(),
        onSelectionChange = onSortChange,
    )
}

@Composable
internal fun CdnCompletedRequestsLabel(completed: Int?) {
    AppText(
        completed?.let { localizedString(R.string.w15_cdn_completed_reqs_fmt, "本次运行已完成 $it 次播放传输请求", it) } ?: localizedString(R.string.w15_cdn_no_transfer_records, "暂无播放传输记录"),
        style = MaterialTheme.typography.labelSmall,
        color = AppContentColors.secondaryText(),
    )
}

@Composable
private fun CdnMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        AppText(value, style = MaterialTheme.typography.titleSmall)
        AppText(label, style = MaterialTheme.typography.labelSmall, color = AppContentColors.secondaryText())
    }
}

private fun cdnSpeed(bytesPerSecond: Long): String = String.format(Locale.ROOT, "%.1f Mbps", bytesPerSecond * 8.0 / 1_000_000)
private fun cdnBytes(bytes: Long): String = String.format(Locale.ROOT, "%.1f MiB", bytes / 1_048_576.0)
