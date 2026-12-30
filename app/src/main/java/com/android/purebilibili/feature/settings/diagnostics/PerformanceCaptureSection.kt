package com.android.purebilibili.feature.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.R
import com.android.purebilibili.core.performance.PERFORMANCE_CAPTURE_SETTING_ID
import com.android.purebilibili.core.performance.PERFORMANCE_CAPTURE_TITLE
import com.android.purebilibili.core.performance.PERFORMANCE_HISTORY_LIMIT
import com.android.purebilibili.core.performance.PERFORMANCE_HISTORY_SETTING_ID
import com.android.purebilibili.core.performance.PERFORMANCE_HISTORY_TITLE
import com.android.purebilibili.core.performance.PERFORMANCE_PREVIEW_SETTING_ID
import com.android.purebilibili.core.performance.PERFORMANCE_PREVIEW_TITLE
import com.android.purebilibili.core.performance.PerformanceCapture
import com.android.purebilibili.core.performance.PerformanceCaptureFinishDialog
import com.android.purebilibili.core.performance.PerformanceReportPreview
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.components.AppPreference
import com.android.purebilibili.core.ui.components.AppPreferenceDivider
import com.android.purebilibili.core.ui.components.AppSwitchPreference
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.util.localizedString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 复用偏好组件和自适应弹窗，玻璃、MD3、Miuix 使用相同功能与各自的容器样式。 */
@Composable
internal fun PerformanceCaptureSection(onOpenMemory: () -> Unit, onOpenHistory: () -> Unit) {
    val context = LocalContext.current
    val windowOwner = LocalView.current.rootView
    val status by PerformanceCapture.status.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var showConsent by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var hasReport by remember { mutableStateOf<Boolean?>(null) }
    var latestHeadline by remember { mutableStateOf<String?>(null) }
    var preview by remember { mutableStateOf<PerformanceReportPreview?>(null) }
    var finishSharePreview by remember { mutableStateOf<PerformanceReportPreview?>(null) }

    LaunchedEffect(status.recording, busy) {
        val exists = withContext(Dispatchers.IO) { PerformanceCapture.reportFile(context).exists() }
        hasReport = exists
        latestHeadline = if (exists && !status.recording) {
            runCatching { PerformanceCapture.readPreview(context).quickHeadline }.getOrNull()
        } else {
            null
        }
    }

    val changeCapture: (Boolean) -> Unit = { enabled ->
        if (!busy) {
            busy = true
            error = null
            scope.launch {
                try {
                    if (enabled) {
                        PerformanceCapture.start(context)
                    } else {
                        finishSharePreview = PerformanceCapture.stopAndSave(context)
                    }
                    showConsent = false
                } catch (failure: java.io.IOException) {
                    val message = localizedString(R.string.w16b_perf_save_err_fmt, "保存报告失败：${failure.localizedMessage}", failure.localizedMessage.orEmpty())
                    error = message
                    showConsent = false
                    PerformanceCapture.fail(message)
                } catch (failure: org.json.JSONException) {
                    error = localizedString(R.string.w16b_perf_parse_err_fmt, "报告内容无法解析：${failure.localizedMessage}", failure.localizedMessage.orEmpty())
                    showConsent = false
                } catch (failure: IllegalStateException) {
                    error = failure.message
                    showConsent = false
                } finally {
                    busy = false
                }
            }
        }
    }

    SettingsCardGroup {
        SettingsNavigationContainerOrigin(
            target = com.android.purebilibili.navigation3.BiliPaiNavKey.ProcessMemory,
            first = true,
            last = false,
            onClick = onOpenMemory,
        ) { contentModifier, open ->
            AppPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.PROCESS_MEMORY),
                title = stringResource(R.string.process_memory_title),
                subtitle = stringResource(R.string.process_memory_summary),
                contentModifier = contentModifier,
                onClick = open,
            )
        }
        AppPreferenceDivider()
        SettingsItemAnchor(PERFORMANCE_CAPTURE_SETTING_ID) {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.PERFORMANCE_CAPTURE),
                title = PERFORMANCE_CAPTURE_TITLE,
                subtitle = if (busy) stringResource(R.string.w16b_perf_processing) else status.message,
                checked = status.recording,
                enabled = !busy,
                onCheckedChange = { enabled ->
                    if (enabled) { error = null; showConsent = true }
                    else changeCapture(false)
                },
            )
        }
        if (status.recording) {
            AppPreferenceDivider()
            AppPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.PERFORMANCE_MARK),
                title = stringResource(R.string.w8s_perf_mark_issue),
                subtitle = stringResource(R.string.w16b_perf_mark_sub),
                onClick = if (busy) null else { { PerformanceCapture.mark(windowOwner) } },
            )
        }
        AppPreferenceDivider()
        SettingsItemAnchor(PERFORMANCE_PREVIEW_SETTING_ID) {
            AppPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.PERFORMANCE_PREVIEW),
                title = PERFORMANCE_PREVIEW_TITLE,
                subtitle = when {
                    status.recording -> localizedString(R.string.w16b_perf_stop_to_view, "先关闭采集开关，再查看已保存报告")
                    hasReport == null -> localizedString(R.string.w16b_perf_loading_status, "正在读取报告状态…")
                    hasReport == true -> latestHeadline
                        ?: localizedString(R.string.w16b_perf_preview_ready, "查看开发者速览、HWUI 阶段瓶颈、主线程阻塞热点与标记回看，可复制或分享")
                    else -> stringResource(R.string.w16b_perf_preview_empty)
                },
                onClick = if (busy || status.recording || hasReport != true) null else {
                    {
                        busy = true
                        error = null
                        scope.launch {
                            try {
                                preview = PerformanceCapture.readPreview(context)
                            } catch (failure: java.io.IOException) {
                                error = localizedString(R.string.w16b_perf_read_err_fmt, "读取报告失败：${failure.localizedMessage}", failure.localizedMessage.orEmpty())
                            } catch (failure: org.json.JSONException) {
                                error = localizedString(R.string.w16b_perf_parse_err_fmt, "报告内容无法解析：${failure.localizedMessage}", failure.localizedMessage.orEmpty())
                            } catch (failure: IllegalStateException) {
                                error = failure.message
                            } finally {
                                busy = false
                            }
                        }
                    }
                },
            )
        }
        AppPreferenceDivider()
        SettingsItemAnchor(PERFORMANCE_HISTORY_SETTING_ID) {
            SettingsNavigationContainerOrigin(
                target = if (busy || status.recording) null else com.android.purebilibili.navigation3.BiliPaiNavKey.PerformanceHistory,
                first = false,
                last = false,
                onClick = onOpenHistory,
            ) { contentModifier, open ->
                AppPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.PERFORMANCE_HISTORY),
                    title = PERFORMANCE_HISTORY_TITLE,
                    subtitle = if (status.recording) stringResource(R.string.w16b_perf_hist_stop_first) else stringResource(R.string.w16b_perf_hist_sub_fmt, PERFORMANCE_HISTORY_LIMIT),
                    contentModifier = contentModifier,
                    onClick = if (busy || status.recording) null else open,
                )
            }
        }
        AppPreferenceDivider()
        AppPreference(
            icon = rememberSettingsSemanticIcon(SettingsIconRole.PERFORMANCE_REPORT),
            title = stringResource(R.string.w16b_perf_share_title),
            subtitle = if (status.recording) stringResource(R.string.w16b_perf_share_stop_first)
                else if (hasReport == null) stringResource(R.string.w16b_perf_loading_status)
                else if (hasReport == true) stringResource(R.string.w16b_perf_share_ready) else stringResource(R.string.w16b_perf_share_empty),
            onClick = if (busy || status.recording || hasReport != true) null else {
                {
                    busy = true
                    error = null
                    scope.launch {
                        try {
                            finishSharePreview = PerformanceCapture.readPreview(context)
                        } catch (failure: java.io.IOException) {
                            error = localizedString(R.string.w16b_perf_read_err_fmt, "读取报告失败：${failure.localizedMessage}", failure.localizedMessage.orEmpty())
                        } catch (failure: org.json.JSONException) {
                            error = localizedString(R.string.w16b_perf_parse_err_fmt, "报告内容无法解析：${failure.localizedMessage}", failure.localizedMessage.orEmpty())
                        } catch (failure: IllegalStateException) {
                            error = failure.message
                        } finally {
                            busy = false
                        }
                    }
                }
            },
        )
    }

    preview?.let { snapshot ->
        PerformanceReportPreviewDialog(
            preview = snapshot,
            onDismiss = { preview = null },
            onShareClick = {
                preview = null
                finishSharePreview = snapshot
            },
        )
    }
    finishSharePreview?.let { snapshot ->
        PerformanceCaptureFinishDialog(
            preview = snapshot,
            onDismiss = { finishSharePreview = null },
            onPreviewUpdated = { updated ->
                finishSharePreview = updated
                latestHeadline = updated.quickHeadline
            },
        )
    }
    if (showConsent) {
        AppAlertDialog(
            onDismissRequest = { if (!busy) showConsent = false },
            title = { AppText(stringResource(R.string.w16b_perf_consent_title)) },
            text = {
                PerformanceCaptureConsentContent(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp),
                )
            },
            confirmButton = {
                AppDialogAction(onClick = { changeCapture(true) }) {
                    AppText(
                        if (busy) localizedString(R.string.w16b_preparing_dots, "正在准备…")
                        else localizedString(R.string.w16b_perf_start_btn, "开启采集")
                    )
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { if (!busy) showConsent = false }) {
                    AppText(localizedString(R.string.w11_cancel, "取消"))
                }
            },
        )
    }
    if (error != null) {
        AppAlertDialog(
            onDismissRequest = { error = null },
            title = { AppText(stringResource(R.string.w16b_perf_report_chooser)) },
            text = { AppText(error.orEmpty()) },
            confirmButton = {
                AppDialogAction(onClick = { error = null }) {
                    AppText(localizedString(R.string.w11_got_it, "知道了"))
                }
            },
        )
    }
}
