package com.android.purebilibili.feature.settings

import com.android.purebilibili.app.StatusBarScrollableContent

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.feature.settings.ui.SettingsPageScaffold
import com.android.purebilibili.feature.settings.ui.SettingsBottomBarScrollEffect
import com.android.purebilibili.feature.settings.ui.settingsScrollContentPadding
import com.android.purebilibili.core.ui.resolveBottomSafeAreaPadding
import com.android.purebilibili.core.ui.common.rememberClipboardCopyHandler
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.performance.*
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.LocalBottomBarContentPadding
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.components.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.android.purebilibili.core.util.localizedString

private sealed interface PerformanceHistoryLoadState {
    data object Loading : PerformanceHistoryLoadState
    data class Failed(val message: String) : PerformanceHistoryLoadState
    data class Ready(val entries: List<PerformanceHistoryEntry>) : PerformanceHistoryLoadState
}

/** 文件读取留在入口；图表与排行只接收已解析的数据和交互回调。 */
@Composable
internal fun PerformanceHistoryScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var state by remember { mutableStateOf<PerformanceHistoryLoadState>(PerformanceHistoryLoadState.Loading) }
    var reload by remember { mutableIntStateOf(0) }
    LaunchedEffect(context, reload) {
        state = PerformanceHistoryLoadState.Loading
        state = try {
            PerformanceHistoryLoadState.Ready(PerformanceCapture.readHistory(context))
        } catch (error: java.io.IOException) {
            PerformanceHistoryLoadState.Failed(localizedString(R.string.w16b_perf_hist_read_err_fmt, "读取历史失败：${error.localizedMessage}", error.localizedMessage.orEmpty()))
        } catch (error: org.json.JSONException) {
            PerformanceHistoryLoadState.Failed(localizedString(R.string.w16b_perf_hist_parse_err_fmt, "历史报告无法解析：${error.localizedMessage}", error.localizedMessage.orEmpty()))
        }
    }
    val listState = rememberLazyListState()
    StatusBarScrollableContent(listState)
    SettingsBottomBarScrollEffect(listState)
    val bottomPadding = resolveBottomSafeAreaPadding(
        navigationBarsBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
        extraBottomPadding = 32.dp,
    )
    SettingsPageScaffold(
        title = PERFORMANCE_HISTORY_TITLE,
        onBack = onBack,
        backContentDescription = stringResource(R.string.common_back),
        bottomContentPadding = bottomPadding,
        listState = listState,
        scrollHost = SettingsPageScrollHost.External,
        externalContentHandlesTopPadding = true,
    ) {
        val contentPadding = settingsScrollContentPadding(
            extraTop = 16.dp, extraBottom = maxOf(bottomPadding, LocalBottomBarContentPadding.current), extraHorizontal = 16.dp,
        )
        when (val loaded = state) {
            PerformanceHistoryLoadState.Loading -> Box(Modifier.padding(contentPadding)) {
                AppText(stringResource(R.string.w16b_perf_hist_loading))
            }
            is PerformanceHistoryLoadState.Failed -> Column(Modifier.padding(contentPadding)) {
                AppText(loaded.message)
                AppTextButton(onClick = { reload++ }) { AppText(localizedString(R.string.w14_reload_short, "重新读取")) }
            }
            is PerformanceHistoryLoadState.Ready -> PerformanceHistoryContent(
                entries = loaded.entries,
                listState = listState,
                contentPadding = contentPadding,
                onReloadHistory = { reload++ },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

internal class PerformanceHistorySelection(private val entries: List<PerformanceHistoryEntry>) {
    var currentId by mutableStateOf(entries.first().id)
        private set
    var baselineId by mutableStateOf<String?>(null)
    var scope by mutableStateOf(preferredScope(entries.first()))
        private set
    var metric by mutableStateOf(PerformanceHistoryMetric.P95)
    val current: PerformanceHistoryEntry get() = entries.first { it.id == currentId }
    init { chooseBaseline() }

    fun selectCurrent(id: String) {
        currentId = id
        if (scope !in current.scopes) scope = preferredScope(current)
        chooseBaseline()
    }

    fun selectScope(value: String) {
        scope = value
        chooseBaseline()
    }

    private fun chooseBaseline() {
        baselineId = entries.firstOrNull {
            it.id != currentId && it.completed && it.conditions == current.conditions && scope in it.scopes
        }?.id
    }

    private fun preferredScope(entry: PerformanceHistoryEntry): String =
        entry.scopes.keys.firstOrNull { it.startsWith("navigation:video/home/") } ?: PERFORMANCE_SCOPE_ALL
}

@Composable
internal fun PerformanceHistoryContent(
    entries: List<PerformanceHistoryEntry>,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onReloadHistory: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (entries.isEmpty()) {
        Column(modifier.padding(contentPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppText(stringResource(R.string.w16b_perf_hist_none_t), style = MaterialTheme.typography.titleMedium)
            AppText(stringResource(R.string.w16b_perf_hist_none_d))
        }
        return
    }
    val selection = rememberSaveable(entries, saver = listSaver<PerformanceHistorySelection, String>(
        save = { listOf(it.currentId, it.baselineId.orEmpty(), it.scope, it.metric.name) },
        restore = { saved ->
            PerformanceHistorySelection(entries).apply {
                selectCurrent(saved[0])
                selectScope(saved[2])
                metric = PerformanceHistoryMetric.valueOf(saved[3])
                baselineId = saved[1].takeIf(String::isNotEmpty)
            }
        },
    )) { PerformanceHistorySelection(entries) }
    val current = selection.current
    val baseline = entries.firstOrNull { it.id == selection.baselineId }
    val scope = selection.scope
    val metric = selection.metric
    val ranking = remember(entries, current, scope, metric) { rankPerformanceHistory(entries, current, scope, metric) }
    val trend = remember(entries, current, metric, scope) {
        comparablePerformanceHistory(entries, current).sortedBy { it.startedWallMs }.map { entry ->
            val measurement = entry.scopes[scope]
            PerformanceChartPoint(entry.startedWallMs, historyDate(entry, short = true), historyCaption(entry), measurement?.value(metric), measurement?.formatted(metric) ?: localizedString(R.string.w16b_not_covered, "未覆盖"))
        }
    }
    val issues = baseline?.let {
        performanceComparisonIssues(current, it) + if (scope !in it.scopes) listOf(stringResource(R.string.w16b_perf_base_uncovered)) else emptyList()
    }.orEmpty()
    val secondary = AppContentColors.secondaryText()
    var summaryExpanded by rememberSaveable(current.id) { mutableStateOf(false) }
    var sharingPreview by remember { mutableStateOf<PerformanceReportPreview?>(null) }
    val copy = rememberClipboardCopyHandler()
    LazyColumn(
        modifier,
        state = listState,
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "selection", contentType = "controls") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppIcon(ImageVector.vectorResource(R.drawable.ic_settings_performance_history_24), null, Modifier.size(24.dp))
                    AppText(stringResource(R.string.w16b_perf_recent_n_fmt, entries.size), style = MaterialTheme.typography.titleMedium)
                }
                AppText(stringResource(R.string.w16b_perf_hist_ret_fmt, PERFORMANCE_HISTORY_LIMIT), color = secondary, style = MaterialTheme.typography.bodySmall)
                PerformanceHistoryPicker(localizedString(R.string.w16b_perf_cur_rec, "当前记录"), current.id, entries.map { it.id to historyCaption(it) }, selection::selectCurrent, Modifier.fillMaxWidth())
                PerformanceHistoryPicker(localizedString(R.string.w16b_scene, "场景"), scope, current.scopeLabels.map { it.key to it.value }, selection::selectScope, Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PerformanceHistoryPicker(localizedString(R.string.w16b_metric, "指标"), metric.name, PerformanceHistoryMetric.entries.map { it.name to it.label },
                        { selection.metric = PerformanceHistoryMetric.valueOf(it) }, Modifier.weight(1f))
                    AppTextButton(onClick = { summaryExpanded = !summaryExpanded }, modifier = Modifier.weight(1f)) { AppText(if (summaryExpanded) localizedString(R.string.w16b_perf_hide_sum, "收起本次摘要") else localizedString(R.string.w16b_perf_show_sum, "展开本次摘要")) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    AppTextButton(onClick = { sharingPreview = current.preview }) {
                        AppText(stringResource(R.string.perf_share_this_record))
                    }
                }
                AppText(historyConditions(current), color = secondary, style = MaterialTheme.typography.bodySmall)
                if (!current.completed) AppText(stringResource(R.string.w16b_perf_ckpt_note), color = secondary)
                if (!current.conditions.recorded) {
                    AppText(stringResource(R.string.w16b_perf_cond_incomplete), color = secondary)
                }
                val measurement = current.scopes[scope]
                measurement?.let {
                    AppText("${metric.label}：${it.formatted(metric)}", style = MaterialTheme.typography.titleLarge)
                    AppText(stringResource(R.string.w16b_perf_ui_stat_fmt, it.frames, it.longFrames100Ms?.toString() ?: stringResource(R.string.w16b_not_collected), it.deadlineFrames), style = MaterialTheme.typography.bodySmall)
                }
                AppText(
                    if (scope == PERFORMANCE_SCOPE_ALL) stringResource(R.string.w16b_perf_p95_all)
                    else localizedString(R.string.w16b_perf_p95_grp, "分组 P95 取各次转场/各窗口中最慢的桶上界，不将百分位平均；导航只覆盖每窗最近 40 次完整转场。"),
                    color = secondary, style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (summaryExpanded) {
            item(key = "summary", contentType = "summary") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val summary = current.preview.summary ?: localizedString(R.string.w16b_perf_no_summary, "这份报告未包含摘要。")
                    AppText(summary, modifier = Modifier.fillMaxWidth())
                    AppTextButton(onClick = { copy(summary, localizedString(R.string.w16b_perf_summary, "性能摘要")) }) { AppText(localizedString(R.string.w16b_copy_summary, "复制摘要")) }
                }
            }
        }
        item(key = "trend", contentType = "chart") {
            PerformanceHistoryChart(stringResource(R.string.w16b_perf_trend_fmt, metric.label), metric.unit, trend, Modifier.fillMaxWidth())
            AppText(stringResource(R.string.w16b_perf_chart_hint), color = secondary, style = MaterialTheme.typography.bodySmall)
        }
        item(key = "comparison", contentType = "comparison") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppIcon(ImageVector.vectorResource(settingsIconResource(R.drawable.ph_arrows_horizontal_24, R.drawable.ms_compare_arrows_24)), null, Modifier.size(24.dp))
                    AppText(stringResource(R.string.w16b_perf_compare), style = MaterialTheme.typography.titleMedium)
                }
                PerformanceHistoryPicker(localizedString(R.string.w16b_perf_baseline_rec, "基准记录"), selection.baselineId.orEmpty(),
                    listOf("" to localizedString(R.string.w16b_perf_no_compare, "不对比")) + entries.filter { it.id != current.id }.map { it.id to historyCaption(it) },
                    { selection.baselineId = it.takeIf(String::isNotEmpty) }, Modifier.fillMaxWidth())
                if (baseline == null) {
                    AppText(stringResource(R.string.w16b_perf_pick_base_hint), color = secondary)
                } else {
                    if (issues.isNotEmpty()) AppText(stringResource(R.string.w16b_perf_side_by_side_fmt, issues.joinToString("；")), color = secondary)
                    PerformanceComparisonContent(current, baseline, scope, metric, issues.isEmpty(), Modifier.fillMaxWidth())
                    AppText(stringResource(R.string.w16b_perf_diff_note), color = secondary, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item(key = "ranking_title", contentType = "heading") {
            AppText(stringResource(R.string.w16b_perf_rank_title), style = MaterialTheme.typography.titleMedium)
            AppText(stringResource(R.string.w16b_perf_rank_sub), color = secondary, style = MaterialTheme.typography.bodySmall)
            if (ranking.isEmpty()) AppText(stringResource(R.string.w16b_perf_rank_empty))
        }
        itemsIndexed(ranking, key = { _, entry -> entry.id }, contentType = { _, _ -> "history_record" }) { index, entry ->
            val measurement = entry.scopes.getValue(scope)
            Row(
                Modifier.fillMaxWidth().background(AppSurfaceTokens.surface(), RoundedCornerShape(12.dp))
                    .clickable { selection.selectCurrent(entry.id) }.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                AppText("${index + 1}", style = MaterialTheme.typography.titleLarge, tapToCopyEnabled = false)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AppText(historyCaption(entry), style = MaterialTheme.typography.bodyMedium, tapToCopyEnabled = false)
                    AppText(stringResource(R.string.w16b_perf_row_meta_fmt, measurement.frames, entry.foregroundMs / 1000, if (entry.id == current.id) stringResource(R.string.w16b_dot_current) else ""), color = secondary, style = MaterialTheme.typography.bodySmall, tapToCopyEnabled = false)
                }
                AppText(measurement.formatted(metric), style = com.android.purebilibili.core.ui.appCompactChipBaseTextStyle(), tapToCopyEnabled = false)
            }
        }
    }
    sharingPreview?.let { preview ->
        PerformanceCaptureFinishDialog(
            preview = preview,
            onDismiss = { sharingPreview = null },
            onPreviewUpdated = { updated ->
                sharingPreview = updated
                onReloadHistory()
            },
        )
    }
}

@Composable
private fun PerformanceHistoryPicker(
    label: String, selected: String, options: List<Pair<String, String>>, onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        AppGlassMenuAnchor(onOpen = { expanded = true }) {
            AppTextButton(onClick = { expanded = true }) { AppText("$label：${options.firstOrNull { it.first == selected }?.second.orEmpty()} ▾") }
            AppDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { (key, text) ->
                    AppDropdownMenuItem(text = { AppText(text) }, selected = key == selected, onClick = { expanded = false; onSelect(key) })
                }
            }
        }
    }
}

@Composable
private fun PerformanceComparisonContent(
    current: PerformanceHistoryEntry, baseline: PerformanceHistoryEntry, scope: String,
    metric: PerformanceHistoryMetric, comparable: Boolean, modifier: Modifier = Modifier,
) {
    val a = current.scopes[scope]
    val b = baseline.scopes[scope]
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (comparable) PerformanceHistoryChart(stringResource(R.string.w16b_perf_base_vs_cur_fmt, metric.label), metric.unit,
            listOf(
                PerformanceChartPoint(0, localizedString(R.string.w16b_baseline, "基准"), historyCaption(baseline), b?.value(metric), b?.formatted(metric) ?: localizedString(R.string.w16b_not_covered, "未覆盖")),
                PerformanceChartPoint(1, localizedString(R.string.w15_current, "当前"), historyCaption(current), a?.value(metric), a?.formatted(metric) ?: localizedString(R.string.w16b_not_covered, "未覆盖")),
            ), Modifier.fillMaxWidth(), bars = true)
        AppText(stringResource(R.string.w16b_perf_table_hdr), style = MaterialTheme.typography.labelMedium)
        PerformanceHistoryMetric.entries.forEach { item ->
            val previous = b?.value(item)
            val now = a?.value(item)
            val delta = if (comparable && previous != null && now != null) {
                val difference = now - previous
                val unit = if (item in listOf(PerformanceHistoryMetric.JANK_RATE, PerformanceHistoryMetric.DEADLINE_RATE)) stringResource(R.string.w16b_percentage_pts) else item.unit
                val decimals = if (item == PerformanceHistoryMetric.P95 || item == PerformanceHistoryMetric.MAX) 1 else 3
                "${if (difference > 0) "+" else ""}${performanceNumber(difference, decimals)} $unit"
            } else localizedString(R.string.w16b_not_computed, "不计算")
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                AppText(item.label, style = MaterialTheme.typography.labelMedium)
                AppText("${b?.formatted(item) ?: "未覆盖"} → ${a?.formatted(item) ?: "未覆盖"}（$delta）", style = MaterialTheme.typography.bodySmall)
            }
        }
        AppText(stringResource(R.string.w16b_perf_samples_fmt, b?.frames?.toString() ?: stringResource(R.string.w16b_not_covered), a?.frames?.toString() ?: stringResource(R.string.w16b_not_covered)), style = MaterialTheme.typography.bodySmall)
    }
}

private fun historyDate(entry: PerformanceHistoryEntry, short: Boolean = false): String =
    SimpleDateFormat(if (short) "MM/dd HH:mm" else "MM-dd HH:mm:ss", Locale.getDefault()).format(Date(entry.startedWallMs))
private fun historyCaption(entry: PerformanceHistoryEntry): String =
    "${historyDate(entry)} · ${entry.version}${if (!entry.completed) localizedString(R.string.w16b_dot_checkpoint, " · 检查点") else ""}"
private fun historyConditions(entry: PerformanceHistoryEntry): String = entry.conditions.let {
    val style = when (it.uiStyle) { "MATERIAL3" -> "MD3"; "MIUIX" -> "Miuix"; else -> it.uiStyle }
    val display = if (it.panelRates.isEmpty()) localizedString(R.string.w16b_perf_panel_uncol, "面板刷新率未采集") else localizedString(R.string.w16b_perf_panel_hz_fmt, "面板 ${it.panelRates.joinToString("/")} Hz", it.panelRates.joinToString("/"))
    localizedString(R.string.w16b_perf_cond_fmt, "${it.device} · Android API ${it.sdk} · ${it.buildType}\n$style · 玻璃${if (it.liquidGlass) "开启" else "关闭"} · $display", it.device, it.sdk, it.buildType, style, localizedString(if (it.liquidGlass) R.string.pb_sub_opt_on else R.string.pb_sub_opt_off, if (it.liquidGlass) "开启" else "关闭"), display)
}
