@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.android.purebilibili.feature.plugin.bpx

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.plugin.bpx.BpxDryRunReport
import com.android.purebilibili.core.plugin.bpx.BpxLogEntry
import com.android.purebilibili.core.plugin.bpx.BpxLogLevel
import com.android.purebilibili.core.plugin.bpx.BpxRuntimeLogStore
import com.android.purebilibili.core.plugin.bpx.BpxSandboxRuntime
import com.android.purebilibili.core.plugin.bpx.InstalledBpxRecord
import kotlinx.coroutines.launch
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppPrimaryButton
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 单扩展运行态诊断与实时日志面板：
 * 展示健康状态、熔断原因与最近一次错误堆栈、以及 QuickJS 执行耗时与 `BiliPai.log` 输出。
 */
@Composable
fun BpxDiagnosticsSheet(
    record: InstalledBpxRecord,
    onDismiss: () -> Unit,
    onInspectSource: () -> Unit,
    onResetAndEnable: () -> Unit,
    onClearLogs: () -> Unit,
    onPreviewPrevious: (com.android.purebilibili.core.plugin.bpx.BpxPreviewPackage) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val previous by androidx.compose.runtime.produceState<com.android.purebilibili.core.plugin.bpx.BpxPreviewPackage?>(
        initialValue = null, key1 = record.installedAtMs, key2 = record.manifest.id,
    ) {
        value = com.android.purebilibili.core.plugin.bpx.BpxInstaller.previousVersion(context, record)
    }
    val logsMap by BpxRuntimeLogStore.logsByExtension.collectAsStateWithLifecycle()
    val entries = remember(logsMap, record.manifest.id) {
        logsMap[record.manifest.id].orEmpty().asReversed()
    }
    var dryRunning by remember(record.manifest.id) { mutableStateOf(false) }
    var dryRunReport by remember(record.manifest.id) { mutableStateOf<BpxDryRunReport?>(null) }
    var dryRunError by remember(record.manifest.id) { mutableStateOf<String?>(null) }
    val maxSheetHeight = LocalConfiguration.current.screenHeightDp.dp * 0.84f
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault()) }

    AppModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxSheetHeight)
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    AppText(
                        text = "${record.manifest.name} · 诊断日志",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = AppContentColors.primaryText(),
                    )
                    AppText(
                        text = "${record.manifest.id} · v${record.manifest.version}",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
                BpxTrustBadge(trustStatus = record.trustStatus)
            }

            // 健康状态 / 熔断提示卡
            val isErrorState = record.isTripped || !record.lastError.isNullOrBlank()
            AppSurface(
                shape = AppShapes.container(ContainerLevel.Card),
                color = if (isErrorState) {
                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.52f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AppText(
                        text = when {
                            record.isTripped -> "已触发安全熔断（连续异常 ${record.trippedCount} 次，已自动禁用）"
                            record.enabled -> "运行正常 · QuickJS 沙盒隔离（24 MiB 内存上限）"
                            else -> "已停用"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isErrorState) MaterialTheme.colorScheme.onErrorContainer else AppContentColors.primaryText(),
                    )
                    record.lastError?.takeIf { it.isNotBlank() }?.let { err ->
                        AppText(
                            text = "最近异常：$err",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }

            androidx.compose.foundation.layout.FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (record.isTripped || !record.enabled) {
                    AppPrimaryButton(
                        text = if (record.isTripped) "清除熔断并启用" else "重新启用",
                        onClick = onResetAndEnable,
                    )
                }
                if (record.format == "js") {
                    AppTextButton(
                        enabled = !dryRunning,
                        onClick = {
                            dryRunning = true
                            dryRunError = null
                            scope.launch {
                                val res = BpxSandboxRuntime.runDryRun(context, record)
                                dryRunning = false
                                res.onSuccess { report ->
                                    dryRunReport = report
                                }.onFailure { err ->
                                    dryRunReport = null
                                    dryRunError = err.message ?: "试运行失败"
                                }
                            }
                        }
                    ) {
                        AppText(if (dryRunning) "试运行中…" else "离线试运行")
                    }
                }
                AppTextButton(onClick = onInspectSource) {
                    AppText("审查源码")
                }
                if (entries.isNotEmpty()) {
                    AppTextButton(onClick = onClearLogs) {
                        AppText("清空日志")
                    }
                }
            }

            previous?.let { preview ->
                AppTextButton(onClick = { onPreviewPrevious(preview) }) {
                    AppText("审查并回退到 ${preview.manifest.version}")
                }
            }
            dryRunError?.let { err ->
                AppSurface(
                    shape = AppShapes.container(ContainerLevel.Card),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    AppText(
                        text = "试运行异常：$err",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            dryRunReport?.let { report ->
                AppSurface(
                    shape = AppShapes.container(ContainerLevel.Card),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        AppText(
                            text = "试运行通过 · ${report.slot} :: ${report.entryFunction}() · ${report.durationMs}ms",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = AppContentColors.primaryText(),
                        )
                        AppText(
                            text = report.rawOutputJson.take(420),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = AppContentColors.secondaryText(),
                        )
                    }
                }
            }

            if (entries.isEmpty()) {
                AppSurface(
                    shape = AppShapes.container(ContainerLevel.Card),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    AppText(
                        text = "本次会话暂无执行记录。触发对应插槽后，执行耗时、BiliPai.log 与报错信息会实时显示在此处。",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                        modifier = Modifier.padding(14.dp),
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(min = 160.dp, max = maxSheetHeight * 0.52f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(
                        items = entries,
                        key = { it.id },
                        contentType = { "bpx_log_entry" },
                    ) { entry ->
                        BpxLogEntryRow(entry = entry, timeFormatter = timeFormatter)
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                AppTextButton(onClick = onDismiss) {
                    AppText("关闭")
                }
            }
        }
    }
}

@Composable
private fun BpxLogEntryRow(
    entry: BpxLogEntry,
    timeFormatter: SimpleDateFormat,
) {
    val (badgeBg, badgeFg) = when (entry.level) {
        BpxLogLevel.ERROR -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        BpxLogLevel.WARN -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        BpxLogLevel.INFO -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        BpxLogLevel.DEBUG -> MaterialTheme.colorScheme.surfaceContainerHighest to AppContentColors.secondaryText()
    }
    AppSurface(
        shape = AppShapes.container(ContainerLevel.Card),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AppSurface(shape = RoundedCornerShape(6.dp), color = badgeBg) {
                    AppText(
                        text = entry.level.name,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                }
                AppText(
                    text = entry.slot,
                    style = MaterialTheme.typography.labelSmall,
                    color = AppContentColors.accent(),
                )
                entry.durationMs?.let { ms ->
                    AppText(
                        text = "${ms}ms",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
                AppText(
                    text = timeFormatter.format(Date(entry.timestampMs)),
                    style = MaterialTheme.typography.labelSmall,
                    color = AppContentColors.secondaryText(),
                )
            }
            AppText(
                text = entry.message,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = AppContentColors.primaryText(),
            )
        }
    }
}
