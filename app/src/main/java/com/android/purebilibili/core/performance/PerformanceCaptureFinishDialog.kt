package com.android.purebilibili.core.performance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.common.rememberClipboardCopyHandler
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import com.android.purebilibili.core.ui.resolveAppExpandedContentDialogLayoutPolicy
import com.android.purebilibili.core.util.localizedString
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * 采集完成 / 导出前反馈弹窗：展示即时采集结果，支持一键勾选问题标签与补充操作说明，
 * 写入本地报告后可直接复制开发摘要或带开发者速览正文分享 JSON 附件。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PerformanceCaptureFinishDialog(
    preview: PerformanceReportPreview,
    onDismiss: () -> Unit,
    onPreviewUpdated: (PerformanceReportPreview) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val copy = rememberClipboardCopyHandler()
    var selectedTags by remember(preview.historyId, preview.startedWallMs) {
        mutableStateOf(preview.userFeedback.tags.toSet())
    }
    var note by remember(preview.historyId, preview.startedWallMs) {
        mutableStateOf(preview.userFeedback.note)
    }
    var busy by remember { mutableStateOf(false) }
    var actionError by remember { mutableStateOf<String?>(null) }

    fun currentFeedback() = PerformanceUserFeedback(
        tags = PerformanceSymptomTag.entries.map { it.key }.filter { it in selectedTags } +
            selectedTags.filter { key -> PerformanceSymptomTag.entries.none { it.key == key } },
        note = note,
    ).normalized()

    suspend fun persistIfChanged(): PerformanceReportPreview {
        val next = currentFeedback()
        if (next == preview.userFeedback.normalized()) return preview
        return PerformanceCapture.updateUserFeedback(context, next, preview.historyId).also(onPreviewUpdated)
    }

    val secondary = AppContentColors.secondaryText()
    val frames = preview.totalFrames ?: 0L
    val janky = preview.jankyFrames ?: 0L
    val jankPct = if (frames > 0L) String.format(Locale.ROOT, "%.1f%%", janky * 100.0 / frames) else "—"
    val fgSec = (preview.foregroundMs ?: preview.elapsedMs) / 1000L
    val longFramesLabel = preview.longFrames100Ms?.toString()
        ?: stringResource(R.string.w16b_not_collected)

    AppAlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { AppText(stringResource(R.string.perf_finish_title)) },
        contentLayout = resolveAppExpandedContentDialogLayoutPolicy(),
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AppSurface(
                    shape = RoundedCornerShape(12.dp),
                    color = AppSurfaceTokens.cardContainer(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        AppText(
                            text = stringResource(
                                R.string.perf_finish_stats_fmt,
                                fgSec,
                                frames,
                                jankPct,
                                longFramesLabel,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Start,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (preview.stallCount > 0 || preview.markerCount > 0) {
                            AppText(
                                text = stringResource(
                                    R.string.perf_finish_extra_fmt,
                                    preview.stallCount,
                                    preview.markerCount,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = secondary,
                                textAlign = TextAlign.Start,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        preview.quickHeadline?.takeIf(String::isNotBlank)?.let { headline ->
                            AppText(
                                text = headline,
                                style = MaterialTheme.typography.bodySmall,
                                color = secondary,
                                textAlign = TextAlign.Start,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (frames == 0L) {
                            AppText(
                                text = stringResource(R.string.perf_finish_no_frames_warn),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Start,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppText(
                        text = stringResource(R.string.perf_finish_tags_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = secondary,
                        textAlign = TextAlign.Start,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PerformanceSymptomTag.entries.forEach { tag ->
                            val selected = tag.key in selectedTags
                            AppFilterChip(
                                selected = selected,
                                enabled = !busy,
                                onClick = {
                                    selectedTags = if (selected) selectedTags - tag.key else selectedTags + tag.key
                                },
                                label = { AppText(tag.label, tapToCopyEnabled = false) },
                            )
                        }
                    }
                }

                AppOutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 400) note = it },
                    enabled = !busy,
                    placeholderText = stringResource(R.string.perf_finish_note_placeholder),
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    AppTextButton(
                        enabled = !busy,
                        onClick = {
                            busy = true
                            actionError = null
                            scope.launch {
                                try {
                                    val updated = persistIfChanged()
                                    val copyText = formatPreviewClipboardText(updated)
                                    copy(copyText, localizedString(R.string.w16b_perf_summary, "性能摘要"))
                                } catch (error: java.io.IOException) {
                                    actionError = localizedString(R.string.w16b_perf_save_err_fmt, "保存报告失败：${error.localizedMessage}", error.localizedMessage.orEmpty())
                                } catch (error: org.json.JSONException) {
                                    actionError = localizedString(R.string.w16b_perf_parse_err_fmt, "报告内容无法解析：${error.localizedMessage}", error.localizedMessage.orEmpty())
                                } catch (error: IllegalStateException) {
                                    actionError = error.message
                                } finally {
                                    busy = false
                                }
                            }
                        },
                    ) {
                        AppText(stringResource(R.string.perf_finish_copy_summary))
                    }
                }

                actionError?.let { message ->
                    AppText(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Start,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        dismissButton = {
            AppDialogAction(
                enabled = !busy,
                onClick = {
                    busy = true
                    scope.launch {
                        try {
                            persistIfChanged()
                        } catch (_: java.io.IOException) {
                            // 报告本体已保存，补充说明写入失败不阻断关闭。
                        } catch (_: org.json.JSONException) {
                            // 报告本体已保存，解析异常不阻断关闭。
                        } catch (_: IllegalStateException) {
                            // 报告不存在时不阻断关闭。
                        } finally {
                            busy = false
                            onDismiss()
                        }
                    }
                },
            ) {
                AppText(stringResource(R.string.perf_finish_done))
            }
        },
        confirmButton = {
            AppDialogAction(
                enabled = !busy,
                onClick = {
                    busy = true
                    actionError = null
                    scope.launch {
                        try {
                            persistIfChanged()
                            val bundle = PerformanceCapture.exportBundle(context, preview.historyId)
                            sharePerformanceReportBundle(context, bundle)
                            onDismiss()
                        } catch (error: java.io.IOException) {
                            actionError = localizedString(R.string.w16b_perf_read_err_fmt, "读取报告失败：${error.localizedMessage}", error.localizedMessage.orEmpty())
                        } catch (error: org.json.JSONException) {
                            actionError = localizedString(R.string.w16b_perf_parse_err_fmt, "报告内容无法解析：${error.localizedMessage}", error.localizedMessage.orEmpty())
                        } catch (error: IllegalStateException) {
                            actionError = error.message
                        } catch (_: android.content.ActivityNotFoundException) {
                            actionError = localizedString(R.string.w16b_perf_no_share_app, "没有可接收报告的应用")
                        } finally {
                            busy = false
                        }
                    }
                },
            ) {
                AppText(
                    if (busy) stringResource(R.string.perf_overlay_saving)
                    else stringResource(R.string.perf_finish_share_dev)
                )
            }
        },
    )
}

internal fun formatPreviewClipboardText(preview: PerformanceReportPreview): String = buildString {
    val startStr = java.text.DateFormat.getDateTimeInstance(
        java.text.DateFormat.SHORT,
        java.text.DateFormat.MEDIUM,
    ).format(java.util.Date(preview.startedWallMs))
    appendLine(localizedString(R.string.w16b_perf_dlg_ver_fmt, "版本：${preview.version}（${preview.buildType}）", preview.version, preview.buildType))
    appendLine(localizedString(R.string.w16b_perf_dlg_dev_fmt, "设备：${preview.device}", preview.device))
    appendLine(localizedString(R.string.w16b_perf_dlg_start_fmt, "开始时间：$startStr", startStr))
    appendLine(localizedString(R.string.w16b_perf_dlg_dur_fmt, "采集时长：${preview.elapsedMs / 60_000} 分 ${preview.elapsedMs / 1_000 % 60} 秒（包含后台时间）", preview.elapsedMs / 60_000, preview.elapsedMs / 1_000 % 60))
    val state = when (preview.stopReason) {
        "user" -> localizedString(R.string.w16b_perf_stop_user, "用户结束并保存")
        "time_limit" -> localizedString(R.string.w16b_perf_stop_limit, "达到采集时限")
        "checkpoint_unfinished" -> localizedString(R.string.w16b_perf_stop_ckpt, "检查点，采集尚未正常结束")
        "storage_error" -> localizedString(R.string.w16b_perf_stop_err, "保存报告时遇到错误")
        else -> localizedString(R.string.w16b_perf_stop_unknown, "未知结束状态")
    }
    appendLine(localizedString(R.string.w16b_perf_dlg_status_fmt, "状态：$state", state))
    appendLine()
    append(preview.summary ?: localizedString(R.string.w16b_perf_no_summary, "这份报告未包含摘要。"))
}
