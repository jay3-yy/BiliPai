package com.android.purebilibili.feature.plugin.bpx

import android.content.Context
import android.os.SystemClock
import com.android.purebilibili.core.plugin.bpx.BpxInstaller
import com.android.purebilibili.core.plugin.bpx.BpxPlayerControlPolicy
import com.android.purebilibili.core.plugin.bpx.BpxPlayerControlResult
import com.android.purebilibili.core.plugin.bpx.BpxRuntimeLogStore
import com.android.purebilibili.core.plugin.bpx.BpxLogLevel
import com.android.purebilibili.core.plugin.bpx.BpxSandboxRuntime
import com.android.purebilibili.core.plugin.web.PluginSafety
import com.android.purebilibili.core.ui.AppStatusPillBus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 播放器事件分发与受控操作宿主：
 * - 无启用中的 `player.control` 扩展时零开销直接返回；
 * - 校验权限、防循环冷却与视频身份一致性；
 * - 所有播放器控制动作均切回主线程执行，并向用户提示原因。
 */
internal class BpxPlayerControlHost {
    private val lastActionAtMsByExt = HashMap<String, Long>()
    private val lastSeekByExt = HashMap<String, Pair<Double, Long>>()
    private var lastPositionDispatchAtMs = 0L

    fun hasEnabledControllers(): Boolean {
        if (PluginSafety.paused.value) return false
        return BpxInstaller.extensionsFlow.value.any { rec ->
            rec.enabled && rec.format == "js" && rec.manifest.bpxVersion == 2 &&
                rec.manifest.mounts.any { it.slot == "player.control" }
        }
    }

    suspend fun dispatch(
        context: Context,
        eventName: String,
        bvid: String,
        aid: Long,
        cid: Long,
        durationSec: Long,
        positionMs: Long,
        rate: Float = 1f,
        isPlaying: Boolean = true,
        isStillCurrent: () -> Boolean,
        onSeekMs: (Long) -> Unit,
        onSetRate: (Float) -> Unit,
        onPause: () -> Unit,
    ) {
        if (!hasEnabledControllers() || bvid.isBlank()) return
        val nowMs = SystemClock.elapsedRealtime()
        if (eventName == "player.position" &&
            lastPositionDispatchAtMs > 0L &&
            nowMs - lastPositionDispatchAtMs < BpxPlayerControlPolicy.POSITION_EVENT_INTERVAL_MS
        ) {
            return
        }
        if (eventName == "player.position") {
            lastPositionDispatchAtMs = nowMs
        }
        val results = try {
            BpxSandboxRuntime.runPlayerControl(
                context = context,
                eventName = eventName,
                bvid = bvid,
                aid = aid,
                cid = cid,
                durationSec = durationSec,
                positionMs = positionMs,
                rate = rate,
                isPlaying = isPlaying,
            )
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            return
        }
        if (results.isEmpty()) return
        withContext(Dispatchers.Main.immediate) {
            if (!isStillCurrent() || PluginSafety.paused.value) return@withContext
            val applyNowMs = SystemClock.elapsedRealtime()
            for ((record, action) in results) {
                if (!BpxInstaller.isCurrent(record)) continue
                val extId = record.manifest.id
                val prevSeek = lastSeekByExt[extId]
                val allowed = BpxPlayerControlPolicy.shouldAllowAction(
                    lastActionAtMs = lastActionAtMsByExt[extId] ?: 0L,
                    nowMs = applyNowMs,
                    lastSeekSec = prevSeek?.first,
                    lastSeekAtMs = prevSeek?.second ?: 0L,
                    result = action,
                )
                if (!allowed) continue
                applyControlledAction(
                    context = context,
                    extName = record.manifest.name,
                    extId = extId,
                    action = action,
                    nowMs = applyNowMs,
                    onSeekMs = onSeekMs,
                    onSetRate = onSetRate,
                    onPause = onPause,
                )
            }
        }
    }

    private fun applyControlledAction(
        context: Context,
        extName: String,
        extId: String,
        action: BpxPlayerControlResult,
        nowMs: Long,
        onSeekMs: (Long) -> Unit,
        onSetRate: (Float) -> Unit,
        onPause: () -> Unit,
    ) {
        when (action.action) {
            "seek" -> {
                val targetSec = action.seekSec ?: return
                lastActionAtMsByExt[extId] = nowMs
                lastSeekByExt[extId] = targetSec to nowMs
                onSeekMs((targetSec * 1000.0).toLong().coerceAtLeast(0L))
                val msg = action.toast?.takeIf { it.isNotBlank() }
                    ?: action.reason?.takeIf { it.isNotBlank() }
                    ?: "$extName 已跳过片段"
                AppStatusPillBus.showOrToast(context, msg)
                BpxRuntimeLogStore.append(extId, "player.control", BpxLogLevel.INFO, "seek -> ${targetSec}s")
            }
            "setRate" -> {
                val targetRate = action.playbackRate ?: return
                lastActionAtMsByExt[extId] = nowMs
                onSetRate(targetRate)
                val msg = action.toast?.takeIf { it.isNotBlank() }
                    ?: action.reason?.takeIf { it.isNotBlank() }
                    ?: "$extName 已调整倍速为 ${targetRate}x"
                AppStatusPillBus.showOrToast(context, msg)
                BpxRuntimeLogStore.append(extId, "player.control", BpxLogLevel.INFO, "setRate -> ${targetRate}x")
            }
            "pause" -> {
                lastActionAtMsByExt[extId] = nowMs
                onPause()
                val msg = action.toast?.takeIf { it.isNotBlank() }
                    ?: action.reason?.takeIf { it.isNotBlank() }
                    ?: "$extName 已暂停播放"
                AppStatusPillBus.showOrToast(context, msg)
                BpxRuntimeLogStore.append(extId, "player.control", BpxLogLevel.INFO, "pause")
            }
            "toast" -> {
                action.toast?.takeIf { it.isNotBlank() }?.let {
                    AppStatusPillBus.showOrToast(context, it)
                }
            }
        }
    }
}
