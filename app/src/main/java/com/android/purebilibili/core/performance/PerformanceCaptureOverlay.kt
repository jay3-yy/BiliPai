// 文件路径: core/performance/PerformanceCaptureOverlay.kt
package com.android.purebilibili.core.performance

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.appTabularNumberTextStyle
import com.android.purebilibili.core.util.localizedString
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

/**
 * 性能采集全局悬浮条：支持拖动避让顶部栏/播放器控件、每秒更新耗时、
 * 一键就地标记问题（不弹窗打断滚动）、一键停止保存并立即弹出反馈与分享窗口。
 * 采集未开启且无结算弹窗时不组合悬浮条内容。
 */
@Composable
fun PerformanceCaptureOverlayHost(modifier: Modifier = Modifier) {
    val status by PerformanceCapture.status.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var completedPreview by remember { mutableStateOf<PerformanceReportPreview?>(null) }
    var stopError by remember { mutableStateOf<String?>(null) }
    var stopping by remember { mutableStateOf(false) }

    AnimatedVisibility(
        visible = status.recording,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        val windowOwner = LocalView.current.rootView
        var elapsedSec by remember(status.startedElapsedMs) { mutableLongStateOf(0L) }
        var showMarkedBanner by remember { mutableStateOf(false) }
        var dragX by remember { mutableFloatStateOf(0f) }
        var dragY by remember { mutableFloatStateOf(0f) }

        LaunchedEffect(status.recording, status.startedElapsedMs) {
            val started = status.startedElapsedMs ?: SystemClock.elapsedRealtime()
            while (status.recording) {
                elapsedSec = ((SystemClock.elapsedRealtime() - started) / 1_000L).coerceAtLeast(0L)
                delay(1_000L)
            }
        }

        LaunchedEffect(status.lastMarkedAtMs, status.markerCount) {
            if (status.markerCount > 0 && status.lastMarkedAtMs > 0L) {
                showMarkedBanner = true
                delay(2_000L)
                showMarkedBanner = false
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            val density = LocalDensity.current
            val maxHorizontalPx = with(density) { (maxWidth / 2 - 48.dp).coerceAtLeast(0.dp).toPx() }
            val maxDownPx = with(density) { (maxHeight - 72.dp).coerceAtLeast(0.dp).toPx() }

            AppSurface(
                shape = CircleShape,
                color = AppSurfaceTokens.cardContainer().copy(alpha = 0.96f),
                contentColor = AppContentColors.primaryText(),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            dragX.coerceIn(-maxHorizontalPx, maxHorizontalPx).roundToInt(),
                            dragY.coerceIn(0f, maxDownPx).roundToInt(),
                        )
                    }
                    .pointerInput(maxHorizontalPx, maxDownPx) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            dragX = (dragX + dragAmount.x).coerceIn(-maxHorizontalPx, maxHorizontalPx)
                            dragY = (dragY + dragAmount.y).coerceIn(0f, maxDownPx)
                        }
                    },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFE5484D)),
                    )
                    AppText(
                        text = if (showMarkedBanner) {
                            stringResource(R.string.perf_overlay_marked_fmt, status.markerCount)
                        } else {
                            formatElapsedTimer(elapsedSec)
                        },
                        style = appTabularNumberTextStyle(),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AppContentColors.primaryText(),
                        tapToCopyEnabled = false,
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .heightIn(min = 14.dp)
                            .background(AppContentColors.secondaryText().copy(alpha = 0.25f)),
                    )
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .heightIn(min = 32.dp)
                            .clickable(
                                enabled = !stopping,
                                role = Role.Button,
                                onClick = { PerformanceCapture.mark(windowOwner) },
                            )
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val markText = if (status.markerCount > 0) {
                            "${stringResource(R.string.perf_overlay_mark_short)} ${status.markerCount}"
                        } else {
                            stringResource(R.string.perf_overlay_mark_short)
                        }
                        AppText(
                            text = markText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary,
                            tapToCopyEnabled = false,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xFFE5484D).copy(alpha = 0.14f))
                            .heightIn(min = 32.dp)
                            .clickable(
                                enabled = !stopping,
                                role = Role.Button,
                                onClick = {
                                    if (!stopping) {
                                        stopping = true
                                        scope.launch {
                                            try {
                                                completedPreview = PerformanceCapture.stopAndSave(context)
                                            } catch (error: java.io.IOException) {
                                                val message = localizedString(
                                                    R.string.w16b_perf_save_err_fmt,
                                                    "保存报告失败：${error.localizedMessage}",
                                                    error.localizedMessage.orEmpty(),
                                                )
                                                PerformanceCapture.fail(message)
                                                stopError = message
                                            } catch (error: org.json.JSONException) {
                                                stopError = localizedString(
                                                    R.string.w16b_perf_parse_err_fmt,
                                                    "报告内容无法解析：${error.localizedMessage}",
                                                    error.localizedMessage.orEmpty(),
                                                )
                                            } catch (error: IllegalStateException) {
                                                stopError = error.message
                                            } finally {
                                                stopping = false
                                            }
                                        }
                                    }
                                },
                            )
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppText(
                            text = if (stopping) stringResource(R.string.perf_overlay_saving)
                            else stringResource(R.string.perf_overlay_stop_short),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFE5484D),
                            tapToCopyEnabled = false,
                        )
                    }
                }
            }
        }
    }

    completedPreview?.let { preview ->
        PerformanceCaptureFinishDialog(
            preview = preview,
            onDismiss = { completedPreview = null },
            onPreviewUpdated = { updated -> completedPreview = updated },
        )
    }

    stopError?.let { message ->
        AppAlertDialog(
            onDismissRequest = { stopError = null },
            title = { AppText(stringResource(R.string.w16b_perf_report_chooser)) },
            text = { AppText(message) },
            confirmButton = {
                AppDialogAction(onClick = { stopError = null }) {
                    AppText(localizedString(R.string.w11_got_it, "知道了"))
                }
            },
        )
    }
}

internal fun formatElapsedTimer(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    return String.format(Locale.ROOT, "%02d:%02d", safe / 60L, safe % 60L)
}
