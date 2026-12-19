@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.android.purebilibili.feature.plugin.bpx

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.plugin.bpx.BpxDryRunReport
import com.android.purebilibili.core.plugin.bpx.BpxExecutionTrace
import com.android.purebilibili.core.plugin.bpx.BpxLogEntry
import com.android.purebilibili.core.plugin.bpx.BpxLogLevel
import com.android.purebilibili.core.plugin.bpx.BpxRuntimeLogStore
import com.android.purebilibili.core.plugin.bpx.BpxSandboxRuntime
import com.android.purebilibili.core.plugin.bpx.InstalledBpxRecord
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppPrimaryButton
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * 扩展开发者调试与诊断面板：
 * - 展示健康状态、熔断原因、离线试运行结果；
 * - 支持「日志」（按 DEBUG/INFO/WARN/ERROR 筛选）与「执行记录」（输入摘要、返回数据 JSON、耗时与报错，支持展开与复制）。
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
    val tracesMap by BpxRuntimeLogStore.tracesByExtension.collectAsStateWithLifecycle()
    val allEntries = remember(logsMap, record.manifest.id) {
        logsMap[record.manifest.id].orEmpty().asReversed()
    }
    val traces = remember(tracesMap, record.manifest.id) {
        tracesMap[record.manifest.id].orEmpty().asReversed()
    }
    var selectedTab by remember(record.manifest.id) { mutableIntStateOf(0) } // 0 = 执行记录, 1 = 日志
    var levelFilter by remember(record.manifest.id) { mutableStateOf<BpxLogLevel?>(null) }
    val filteredEntries = remember(allEntries, levelFilter) {
        if (levelFilter == null) allEntries else allEntries.filter { it.level == levelFilter }
    }
    var dryRunning by remember(record.manifest.id) { mutableStateOf(false) }
    var dryRunReport by remember(record.manifest.id) { mutableStateOf<BpxDryRunReport?>(null) }
    var dryRunError by remember(record.manifest.id) { mutableStateOf<String?>(null) }
    val maxSheetHeight = LocalConfiguration.current.screenHeightDp.dp * 0.86f
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault()) }

    AppModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxSheetHeight)
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    AppText(
                        text = "${record.manifest.name} · 调试面板",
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
                            record.isTripped -> "已自动停用（连续异常 ${record.trippedCount} 次，可先查看日志再重新启用）"
                            record.enabled -> "运行正常 · 隔离沙盒（QuickJS，内存上限 24 MiB）"
                            else -> "已停用（不会触发任何功能）"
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

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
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
                AppTextButton(onClick = onInspectSource) { AppText("审查源码") }
                if (allEntries.isNotEmpty() || traces.isNotEmpty()) {
                    AppTextButton(onClick = onClearLogs) { AppText("清空记录") }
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppText(
                                text = "试运行通过 · ${report.slot} :: ${report.entryFunction}() · ${report.durationMs}ms",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = AppContentColors.primaryText(),
                                modifier = Modifier.weight(1f),
                            )
                            AppTextButton(onClick = { copyDebugText(context, "BPX 试运行输出", report.rawOutputJson) }) {
                                AppText("复制")
                            }
                        }
                        AppText(
                            text = report.rawOutputJson.take(420),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = AppContentColors.secondaryText(),
                        )
                    }
                }
            }

            // 视图切换：执行记录 / 日志
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppFilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    label = { AppText("执行记录 (${traces.size})") },
                )
                AppFilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    label = { AppText("日志 (${allEntries.size})") },
                )
            }

            if (selectedTab == 1) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AppFilterChip(
                        selected = levelFilter == null,
                        onClick = { levelFilter = null },
                        label = { AppText("全部") },
                    )
                    listOf(BpxLogLevel.INFO, BpxLogLevel.WARN, BpxLogLevel.ERROR, BpxLogLevel.DEBUG).forEach { lvl ->
                        AppFilterChip(
                            selected = levelFilter == lvl,
                            onClick = { levelFilter = if (levelFilter == lvl) null else lvl },
                            label = { AppText(lvl.name) },
                        )
                    }
                }
            }

            if (selectedTab == 0) {
                if (traces.isEmpty()) {
                    BpxEmptyDebugCard("本次会话暂无执行记录。触发对应功能或点击「离线试运行」后，可查看耗时、输入摘要与返回 JSON。")
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(min = 140.dp, max = maxSheetHeight * 0.48f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(
                            items = traces,
                            key = { "trace-${it.id}" },
                            contentType = { "bpx_execution_trace" },
                        ) { trace ->
                            BpxExecutionTraceRow(trace = trace, timeFormatter = timeFormatter)
                        }
                    }
                }
            } else {
                if (filteredEntries.isEmpty()) {
                    BpxEmptyDebugCard(
                        if (allEntries.isEmpty()) "本次会话暂无日志输出。使用对应功能后，耗时、BiliPai.log 与报错信息会显示在这里。"
                        else "当前级别筛选下没有匹配的日志。"
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(min = 140.dp, max = maxSheetHeight * 0.46f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(
                            items = filteredEntries,
                            key = { it.id },
                            contentType = { "bpx_log_entry" },
                        ) { entry ->
                            BpxLogEntryRow(entry = entry, timeFormatter = timeFormatter)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                AppTextButton(onClick = onDismiss) { AppText("关闭") }
            }
        }
    }
}

@Composable
private fun BpxEmptyDebugCard(text: String) {
    AppSurface(
        shape = AppShapes.container(ContainerLevel.Card),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        AppText(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = AppContentColors.secondaryText(),
            modifier = Modifier.padding(14.dp),
        )
    }
}

@Composable
private fun BpxExecutionTraceRow(
    trace: BpxExecutionTrace,
    timeFormatter: SimpleDateFormat,
) {
    val context = LocalContext.current
    var expanded by remember(trace.id) { mutableStateOf(false) }
    val (badgeBg, badgeFg, badgeText) = if (trace.ok) {
        Triple(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, "OK")
    } else {
        Triple(MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer, "ERR")
    }
    AppSurface(
        shape = AppShapes.container(ContainerLevel.Card),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AppSurface(shape = RoundedCornerShape(6.dp), color = badgeBg) {
                    AppText(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                }
                AppText(
                    text = "${trace.slot} :: ${trace.entryFunction}()",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = AppContentColors.accent(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                AppText(
                    text = "${trace.durationMs}ms",
                    style = MaterialTheme.typography.labelSmall,
                    color = AppContentColors.secondaryText(),
                )
                AppText(
                    text = timeFormatter.format(Date(trace.timestampMs)),
                    style = MaterialTheme.typography.labelSmall,
                    color = AppContentColors.secondaryText(),
                )
            }
            trace.errorMessage?.takeIf { it.isNotBlank() }?.let { err ->
                AppText(
                    text = err,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.error,
                    maxLines = if (expanded) Int.MAX_VALUE else 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (expanded) {
                if (trace.inputSummary.isNotBlank()) {
                    AppText(
                        text = "输入：${trace.inputSummary}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = AppContentColors.secondaryText(),
                    )
                }
                if (trace.outputPreview.isNotBlank()) {
                    AppText(
                        text = "返回：${trace.outputPreview}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = AppContentColors.primaryText(),
                    )
                }
                if (!trace.redacted) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        AppTextButton(
                            onClick = {
                                val text = buildString {
                                    appendLine("slot: ${trace.slot} :: ${trace.entryFunction}() (${trace.durationMs}ms)")
                                    if (trace.inputSummary.isNotBlank()) appendLine("input: ${trace.inputSummary}")
                                    if (trace.outputPreview.isNotBlank()) appendLine("output: ${trace.outputPreview}")
                                    trace.errorMessage?.let { appendLine("error: $it") }
                                }
                                copyDebugText(context, "BPX 执行记录", text)
                            }
                        ) {
                            AppText("复制详情")
                        }
                    }
                }
            } else if (trace.errorMessage.isNullOrBlank() && trace.outputPreview.isNotBlank()) {
                AppText(
                    text = trace.outputPreview,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = AppContentColors.secondaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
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

private fun copyDebugText(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    AppStatusPillBus.showOrToast(context, "已复制$label")
}
