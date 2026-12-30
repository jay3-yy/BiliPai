package com.android.purebilibili.core.notification.liveupdate

import android.content.Context
import android.os.SystemClock
import androidx.core.app.NotificationManagerCompat
import com.android.purebilibili.core.coroutines.AppScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * 15 秒实时活动体验预览控制器：
 * 让用户在设置页一键验证系统状态栏胶囊、多段 ProgressStyle 与锁屏按钮交互。
 */
internal object LiveUpdatePreviewController {

    private const val DEFAULT_PREVIEW_DURATION_SEC = 15
    private const val EXTEND_DELTA_SEC = 5

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    @Volatile
    private var previewJob: Job? = null

    @Volatile
    private var totalDurationMs: Long = DEFAULT_PREVIEW_DURATION_SEC * 1_000L

    @Volatile
    private var deadlineElapsedMs: Long = 0L

    fun start(context: Context): Boolean {
        val appContext = context.applicationContext
        if (!NotificationManagerCompat.from(appContext).areNotificationsEnabled()) {
            return false
        }
        stop(appContext)
        totalDurationMs = DEFAULT_PREVIEW_DURATION_SEC * 1_000L
        deadlineElapsedMs = SystemClock.elapsedRealtime() + totalDurationMs
        _isRunning.value = true
        previewJob = AppScope.ioScope.launch {
            try {
                while (isActive) {
                    val now = SystemClock.elapsedRealtime()
                    val remainingMs = (deadlineElapsedMs - now).coerceAtLeast(0L)
                    val total = totalDurationMs.coerceAtLeast(1_000L)
                    val elapsed = (total - remainingMs).coerceIn(0L, total)
                    val progressPercent = ((elapsed * 100L) / total).toInt().coerceIn(0, 100)
                    val remainingSeconds = ((remainingMs + 999L) / 1_000L).toInt()
                    LiveUpdateNotificationFactory.postPreviewNotification(
                        context = appContext,
                        state = LiveUpdatePreviewState(
                            progressPercent = progressPercent,
                            remainingSeconds = remainingSeconds,
                            totalSeconds = (total / 1_000L).toInt(),
                        ),
                    )
                    if (remainingMs <= 0L) {
                        delay(1_200L)
                        break
                    }
                    delay(1_000L)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } finally {
                _isRunning.value = false
                LiveUpdateNotificationFactory.cancelPreviewNotification(appContext)
            }
        }
        return true
    }

    fun extend(context: Context, extraSeconds: Int = EXTEND_DELTA_SEC) {
        if (!_isRunning.value) return
        val deltaMs = extraSeconds.coerceAtLeast(1) * 1_000L
        totalDurationMs += deltaMs
        deadlineElapsedMs = maxOf(deadlineElapsedMs, SystemClock.elapsedRealtime()) + deltaMs
        val appContext = context.applicationContext
        val now = SystemClock.elapsedRealtime()
        val remainingMs = (deadlineElapsedMs - now).coerceAtLeast(0L)
        val total = totalDurationMs.coerceAtLeast(1_000L)
        val elapsed = (total - remainingMs).coerceIn(0L, total)
        LiveUpdateNotificationFactory.postPreviewNotification(
            context = appContext,
            state = LiveUpdatePreviewState(
                progressPercent = ((elapsed * 100L) / total).toInt().coerceIn(0, 100),
                remainingSeconds = ((remainingMs + 999L) / 1_000L).toInt(),
                totalSeconds = (total / 1_000L).toInt(),
            ),
        )
    }

    fun stop(context: Context) {
        previewJob?.cancel()
        previewJob = null
        _isRunning.value = false
        LiveUpdateNotificationFactory.cancelPreviewNotification(context.applicationContext)
    }
}
