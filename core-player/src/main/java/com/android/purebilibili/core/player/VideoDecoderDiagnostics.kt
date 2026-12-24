@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.core.player

import android.content.Context
import com.android.purebilibili.player.core.R
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.mediacodec.MediaCodecRenderer.DecoderInitializationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.WeakHashMap
import java.util.concurrent.ConcurrentHashMap

enum class VideoDecoderKind(val label: String) {
    HARDWARE("硬件解码"),
    SOFTWARE("软件解码"),
    UNKNOWN("未知");

    fun localizedLabel(context: Context): String = context.getString(
        when (this) {
            HARDWARE -> R.string.core_player_decoder_hardware
            SOFTWARE -> R.string.core_player_decoder_software
            UNKNOWN -> R.string.core_player_decoder_unknown
        }
    )
}

internal object VideoDecoderCapabilities {
    private val kinds = ConcurrentHashMap<String, VideoDecoderKind>()
    fun record(name: String, hardware: Boolean, software: Boolean) {
        kinds[name] = when {
            software -> VideoDecoderKind.SOFTWARE
            hardware -> VideoDecoderKind.HARDWARE
            else -> VideoDecoderKind.UNKNOWN
        }
    }
    fun kind(name: String): VideoDecoderKind = kinds[name] ?: VideoDecoderKind.UNKNOWN
}

data class VideoDecoderDiagnosticState(
    val decoderName: String = "",
    val kind: VideoDecoderKind = VideoDecoderKind.UNKNOWN,
    val preference: String = "未知",
    val fallbackReason: String = "正在准备视频解码",
    val droppedFrames: Int = 0,
    val dropRateWarning: String = "",
    /** 当前解码器初始化时的硬解偏好；尚无解码器时为 null。 */
    val decoderPreferHardware: Boolean? = null,
) {
    /** Media3 换媒体时会复用兼容的解码器，偏好已变时需先释放，才会按新偏好重新选择。 */
    fun decoderPreferenceDiffersFrom(preferHardware: Boolean): Boolean =
        decoderPreferHardware != null && decoderPreferHardware != preferHardware
}

private const val DROPPED_FRAMES_WARNING_COUNT = 30
private const val DROPPED_FRAMES_WINDOW_MS = 4_000L
private const val DROPPED_FRAMES_MIN_FPS = 5.0

internal fun resolveDroppedFramesWarning(
    kind: VideoDecoderKind,
    droppedFrames: Int,
    elapsedMs: Long,
    context: Context? = null,
): String {
    if (droppedFrames < DROPPED_FRAMES_WARNING_COUNT) return ""
    if (elapsedMs > 0L && droppedFrames * 1000.0 / elapsedMs < DROPPED_FRAMES_MIN_FPS) return ""
    if (context != null) {
        return if (kind == VideoDecoderKind.SOFTWARE) {
            context.getString(R.string.core_player_drop_warn_software, droppedFrames)
        } else {
            context.getString(R.string.core_player_drop_warn_other, droppedFrames)
        }
    }
    return if (kind == VideoDecoderKind.SOFTWARE) {
        "软件解码负载较高（近期掉帧 ${droppedFrames} 帧），建议开启硬件解码或降低画质/帧率。"
    } else {
        "视频渲染出现持续掉帧（近期掉帧 ${droppedFrames} 帧），可尝试降低画质、帧率或倍速。"
    }
}

internal fun decoderSelectionReason(
    preferHardware: Boolean,
    kind: VideoDecoderKind,
    failures: List<String>,
    context: Context? = null,
): String {
    if (context != null) {
        if (failures.isNotEmpty()) {
            return context.getString(R.string.core_player_decoder_fallback_failed, failures.joinToString("；"))
        }
        if (kind == VideoDecoderKind.UNKNOWN) {
            return context.getString(R.string.core_player_decoder_reason_unknown)
        }
        val current = kind.localizedLabel(context)
        val preferred = context.getString(
            if (preferHardware) R.string.core_player_decoder_hardware else R.string.core_player_decoder_software
        )
        return if ((preferHardware && kind == VideoDecoderKind.HARDWARE) || (!preferHardware && kind == VideoDecoderKind.SOFTWARE)) {
            context.getString(R.string.core_player_decoder_reason_matched, current)
        } else {
            context.getString(R.string.core_player_decoder_reason_mismatched, current, preferred)
        }
    }
    if (failures.isNotEmpty()) return "原解码器启动失败，已换用其他解码器。\n错误详情：${failures.joinToString("；")}"
    if (kind == VideoDecoderKind.UNKNOWN) return "暂时无法确认正在使用硬件解码还是软件解码。"
    val current = kind.label
    val preferred = if (preferHardware) "硬件解码" else "软件解码"
    return if ((preferHardware && kind == VideoDecoderKind.HARDWARE) || (!preferHardware && kind == VideoDecoderKind.SOFTWARE)) {
        "当前使用${current}，符合播放设置。"
    } else {
        "当前使用${current}；未能确认为什么没有使用${preferred}。"
    }
}

/** 按播放器保存事件快照，不轮询、不注册逐帧任务；释放播放器后弱键可回收。 */
object VideoDecoderDiagnostics {
    private class PlayerDiagnosticEntry {
        val state = MutableStateFlow(VideoDecoderDiagnosticState())
        val view: StateFlow<VideoDecoderDiagnosticState> = state.asStateFlow()
        var attached = false
    }

    private val entries = WeakHashMap<ExoPlayer, PlayerDiagnosticEntry>()

    @Synchronized
    fun observe(player: ExoPlayer): StateFlow<VideoDecoderDiagnosticState> =
        entries.getOrPut(player) { PlayerDiagnosticEntry() }.view

    @Synchronized
    fun attach(player: ExoPlayer, preferHardware: () -> Boolean, context: Context? = null): ExoPlayer {
        val appCtx = context?.applicationContext
        val entry = entries.getOrPut(player) { PlayerDiagnosticEntry() }
        fun preferenceLabel(hardware: Boolean) = appCtx?.getString(
            if (hardware) R.string.core_player_pref_hardware else R.string.core_player_pref_software
        ) ?: if (hardware) "硬件优先" else "软件优先"
        entry.state.update {
            it.copy(
                preference = preferenceLabel(preferHardware()),
                fallbackReason = if (it.decoderName.isBlank() && appCtx != null) {
                    appCtx.getString(R.string.core_player_preparing)
                } else {
                    it.fallbackReason
                },
            )
        }
        if (entry.attached) return player
        entry.attached = true
        val state = entry.state
        val failures = ArrayDeque<String>()
        var windowDroppedFrames = 0
        var windowElapsedMs = 0L
        player.addAnalyticsListener(object : AnalyticsListener {
            override fun onVideoCodecError(eventTime: AnalyticsListener.EventTime, videoCodecError: Exception) {
                if (videoCodecError is DecoderInitializationException) {
                    val failure = listOfNotNull(videoCodecError.codecInfo?.name, videoCodecError.diagnosticInfo,
                        videoCodecError.cause?.javaClass?.simpleName).joinToString(" · ").take(240)
                    if (failures.size == 4) failures.removeFirst()
                    val initFailedText = appCtx?.getString(R.string.core_player_init_failed) ?: "初始化失败"
                    failures.addLast(failure.ifBlank { initFailedText })
                    val details = failures.joinToString("；")
                    val reasonText = appCtx?.getString(R.string.core_player_codec_init_trying, details)
                        ?: "解码器启动失败，正在尝试其他解码器。\n错误详情：$details"
                    state.update { it.copy(fallbackReason = reasonText) }
                } else {
                    val errName = videoCodecError.javaClass.simpleName
                    val reasonText = appCtx?.getString(R.string.core_player_codec_runtime_error, errName)
                        ?: "解码时发生错误，暂未确认是否已换用其他解码器。\n错误详情：$errName"
                    state.update { it.copy(fallbackReason = reasonText) }
                }
            }
            override fun onVideoDecoderInitialized(eventTime: AnalyticsListener.EventTime, decoderName: String,
                initializedTimestampMs: Long, initializationDurationMs: Long) {
                val kind = VideoDecoderCapabilities.kind(decoderName)
                val hardware = preferHardware()
                val reason = decoderSelectionReason(hardware, kind, failures.toList(), appCtx)
                windowDroppedFrames = 0
                windowElapsedMs = 0L
                state.update { current ->
                    VideoDecoderDiagnosticState(
                        decoderName = decoderName,
                        kind = kind,
                        preference = preferenceLabel(hardware),
                        fallbackReason = reason,
                        droppedFrames = 0,
                        dropRateWarning = "",
                        decoderPreferHardware = hardware,
                    )
                }
                failures.clear()
            }
            override fun onDroppedVideoFrames(
                eventTime: AnalyticsListener.EventTime,
                droppedFrames: Int,
                elapsedMs: Long,
            ) {
                if (droppedFrames <= 0) return
                val safeElapsedMs = elapsedMs.coerceAtLeast(0L)
                if (windowElapsedMs + safeElapsedMs > DROPPED_FRAMES_WINDOW_MS) {
                    windowDroppedFrames = droppedFrames
                    windowElapsedMs = safeElapsedMs
                } else {
                    windowDroppedFrames += droppedFrames
                    windowElapsedMs += safeElapsedMs
                }
                val currentWindowDropped = windowDroppedFrames
                val currentWindowElapsed = windowElapsedMs
                state.update { current ->
                    val warning = resolveDroppedFramesWarning(
                        kind = current.kind,
                        droppedFrames = currentWindowDropped,
                        elapsedMs = currentWindowElapsed,
                        context = appCtx,
                    )
                    current.copy(
                        droppedFrames = current.droppedFrames + droppedFrames,
                        dropRateWarning = warning.ifBlank { current.dropRateWarning },
                    )
                }
            }
            override fun onVideoDecoderReleased(eventTime: AnalyticsListener.EventTime, decoderName: String) {
                windowDroppedFrames = 0
                windowElapsedMs = 0L
                val releasedText = appCtx?.getString(R.string.core_player_decoder_released)
                    ?: "当前未使用解码器，等待重新启动。"
                state.update {
                    it.copy(
                        decoderName = "",
                        kind = VideoDecoderKind.UNKNOWN,
                        fallbackReason = releasedText,
                        droppedFrames = 0,
                        dropRateWarning = "",
                        decoderPreferHardware = null,
                    )
                }
            }
            override fun onMediaItemTransition(eventTime: AnalyticsListener.EventTime, mediaItem: MediaItem?, reason: Int) {
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) return
                failures.clear()
                windowDroppedFrames = 0
                windowElapsedMs = 0L
                val preparingText = appCtx?.getString(R.string.core_player_preparing) ?: "正在准备视频解码"
                val continuedText = appCtx?.getString(R.string.core_player_decoder_continued)
                    ?: "继续使用当前解码器，未记录到本视频的解码器切换。"
                state.update {
                    it.copy(
                        fallbackReason = if (it.decoderName.isBlank()) preparingText else continuedText,
                        droppedFrames = 0,
                        dropRateWarning = "",
                    )
                }
            }
        })
        return player
    }
}
