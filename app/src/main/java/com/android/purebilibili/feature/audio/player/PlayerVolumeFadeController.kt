package com.android.purebilibili.feature.audio.player

import android.os.SystemClock
import androidx.media3.common.Player
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * 管理单个播放器在定时关闭结束前的平滑音量淡出。
 * 所有 Player 音量读写均在 Main 线程执行；无论自然完成还是中途取消，都会恢复原始音量，
 * 避免下次播放停留在静音状态。
 */
internal class PlayerVolumeFadeController {
    private var activePlayer: Player? = null
    private var savedOriginalVolume: Float? = null
    private var fadeGeneration = 0L

    fun originalVolumeFor(player: Player): Float? =
        savedOriginalVolume.takeIf { activePlayer === player }

    fun cancelAndRestore(player: Player? = null) {
        val target = activePlayer ?: return
        if (player != null && target !== player) return
        val original = savedOriginalVolume
        fadeGeneration++
        activePlayer = null
        savedOriginalVolume = null
        if (original != null) {
            target.volume = original
        }
    }

    suspend fun fadeOutAndFinish(
        player: Player,
        fadeWindowMs: Long,
        onFinish: () -> Unit,
    ) = withContext(Dispatchers.Main.immediate) {
        if (fadeWindowMs <= 0L) {
            cancelAndRestore(player)
            onFinish()
            return@withContext
        }

        val originalVolume = savedOriginalVolume
            ?.takeIf { activePlayer === player }
            ?: player.volume.coerceIn(0f, 1f)
        val generation = ++fadeGeneration
        activePlayer = player
        savedOriginalVolume = originalVolume

        val startMs = SystemClock.elapsedRealtime()
        try {
            while (fadeGeneration == generation) {
                val elapsed = SystemClock.elapsedRealtime() - startMs
                if (elapsed >= fadeWindowMs) break
                val factor = computeSleepTimerFadeVolumeFactor(elapsed, fadeWindowMs)
                player.volume = (originalVolume * factor).coerceIn(0f, 1f)
                val nextDelay = minOf(SLEEP_TIMER_FADE_STEP_MS, (fadeWindowMs - elapsed).coerceAtLeast(16L))
                delay(nextDelay)
            }
            if (fadeGeneration != generation) return@withContext
            player.volume = 0f
            activePlayer = null
            savedOriginalVolume = null
            onFinish()
            // 暂停指令发出后等待音频缓冲静默排空再恢复音量，避免偶发短促尾音。
            withContext(NonCancellable) {
                delay(SLEEP_TIMER_VOLUME_RESTORE_DELAY_MS)
                if (activePlayer !== player) {
                    player.volume = originalVolume
                }
            }
        } catch (cancelled: CancellationException) {
            if (fadeGeneration == generation) {
                activePlayer = null
                savedOriginalVolume = null
                player.volume = originalVolume
            }
            throw cancelled
        }
    }

    /**
     * 从静音平滑淡入到目标音量（如蓝牙耳机断连/通话恢复续播），避免突然出声炸耳。
     * 无论正常结束还是中途取消，都会确保最终音量停在 targetVolume。
     */
    suspend fun fadeIn(
        player: Player,
        targetVolume: Float,
        durationMs: Long,
    ) = withContext(Dispatchers.Main.immediate) {
        val safeTarget = targetVolume.coerceIn(0f, 1f)
        if (durationMs <= 0L || safeTarget <= 0.001f) {
            cancelAndRestore(player)
            player.volume = safeTarget
            return@withContext
        }
        val generation = ++fadeGeneration
        activePlayer = player
        savedOriginalVolume = safeTarget
        player.volume = 0f
        val startMs = SystemClock.elapsedRealtime()
        try {
            while (fadeGeneration == generation) {
                val elapsed = SystemClock.elapsedRealtime() - startMs
                if (elapsed >= durationMs) break
                val progress = (elapsed.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                // 二次缓出，起声更柔和不突兀
                val curved = 1f - (1f - progress) * (1f - progress)
                player.volume = (safeTarget * curved).coerceIn(0f, 1f)
                val nextDelay = minOf(16L, durationMs - elapsed)
                delay(nextDelay)
            }
            if (fadeGeneration == generation) {
                activePlayer = null
                savedOriginalVolume = null
                player.volume = safeTarget
            }
        } catch (cancelled: CancellationException) {
            if (fadeGeneration == generation) {
                activePlayer = null
                savedOriginalVolume = null
                player.volume = safeTarget
            }
            throw cancelled
        }
    }
}
