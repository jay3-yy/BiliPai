package com.android.purebilibili.core.player

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.metadata.MetadataOutput
import androidx.media3.exoplayer.text.TextOutput
import androidx.media3.exoplayer.video.VideoRendererEventListener
import com.android.purebilibili.core.player.audio.AudioOutputDeviceInfo
import com.android.purebilibili.core.player.audio.RoutedAudioOutputProvider
import com.android.purebilibili.core.player.audio.adjustVideoPresentationPositionUs
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 为部分系统 FLAC 解码器预留更大的输入缓冲区，并叠加路由同步与音频后处理链路。
 */
@OptIn(UnstableApi::class)
internal open class HiResCompatibleRenderersFactory(
    context: Context
) : DefaultRenderersFactory(context) {
    private var routedAudioOwner: Any? = null
    @Volatile private var routedAudioProfileKey: String? = null

    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioOutputPlaybackParams: Boolean,
    ): AudioSink = routedAudioSinkBuilder(context, enableFloatOutput, enableAudioOutputPlaybackParams).build()

    protected fun routedAudioSinkBuilder(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioOutputPlaybackParams: Boolean,
    ): DefaultAudioSink.Builder = DefaultAudioSink.Builder(context)
        .setEnableFloatOutput(enableFloatOutput)
        .setEnableAudioOutputPlaybackParameters(enableAudioOutputPlaybackParams)
        .setAudioOutputProvider(RoutedAudioOutputProvider(context, ::onAudioRouteChanged))

    private fun onAudioRouteChanged(owner: Any, route: AudioOutputDeviceInfo?) {
        if (route != null) {
            routedAudioOwner = owner
            routedAudioProfileKey = route.profileStorageKey()
        } else if (routedAudioOwner === owner) {
            // 暂停/Seek 期间保留上一次有效路由键，避免重启首帧偏移短暂跳回 0ms；
            // 若新路由切换到扬声器或其他设备，下次非空 route 会立即覆盖。
            routedAudioOwner = null
        }
    }

    override fun buildVideoRenderers(
        context: Context,
        extensionRendererMode: Int,
        mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean,
        eventHandler: Handler,
        eventListener: VideoRendererEventListener,
        allowedVideoJoiningTimeMs: Long,
        out: ArrayList<Renderer>,
    ) {
        val firstVideoRenderer = out.size
        super.buildVideoRenderers(
            context, extensionRendererMode, mediaCodecSelector, enableDecoderFallback,
            eventHandler, eventListener, allowedVideoJoiningTimeMs, out,
        )
        for (index in firstVideoRenderer until out.size) {
            out[index] = RouteSyncedVideoRenderer(out[index])
        }
    }

    override fun createSecondaryRenderer(
        renderer: Renderer,
        eventHandler: Handler,
        videoRendererEventListener: VideoRendererEventListener,
        audioRendererEventListener: AudioRendererEventListener,
        textRendererOutput: TextOutput,
        metadataRendererOutput: MetadataOutput,
    ): Renderer? {
        val videoRenderer = renderer as? RouteSyncedVideoRenderer
        val secondary = super.createSecondaryRenderer(
            videoRenderer?.delegate ?: renderer,
            eventHandler,
            videoRendererEventListener,
            audioRendererEventListener,
            textRendererOutput,
            metadataRendererOutput,
        )
        return if (videoRenderer != null && secondary != null) RouteSyncedVideoRenderer(secondary) else secondary
    }

    private inner class RouteSyncedVideoRenderer(val delegate: Renderer) : Renderer by delegate {
        private fun adjustedPositionUs(positionUs: Long): Long {
            val offset = routedAudioProfileKey?.let { cachedAudioSyncOffsets[it] } ?: 0
            return adjustVideoPresentationPositionUs(positionUs, offset)
        }

        // Keep lifecycle and seek positions untouched. Both scheduling calls see the same video offset.
        override fun render(positionUs: Long, elapsedRealtimeUs: Long) =
            delegate.render(adjustedPositionUs(positionUs), elapsedRealtimeUs)

        override fun getDurationToProgressUs(positionUs: Long, elapsedRealtimeUs: Long): Long =
            delegate.getDurationToProgressUs(adjustedPositionUs(positionUs), elapsedRealtimeUs)
    }

    override fun buildAudioRenderers(
        context: Context,
        extensionRendererMode: Int,
        mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean,
        audioSink: AudioSink,
        eventHandler: Handler,
        eventListener: AudioRendererEventListener,
        out: ArrayList<Renderer>
    ) {
        // 普通视频、竖屏连播、番剧和迷你条复用同一入口；关闭律动只做原样转发，
        // 不修改各播放器原有处理器和格式支持，PCM 会话内切换开关无需重建播放器。
        // 音频缓冲热路径禁止每次拿 SharedPreferences 锁，改为进程内 @Volatile 镜像 + 变更监听同步。
        ensureAudioSpectrumCacheBound(context.applicationContext)
        val waveformAudioSink = com.android.purebilibili.core.player.waveform.WaveformAudioSink(
            delegate = audioSink,
            enabled = {
                cachedAudioSpectrumEnabled &&
                    com.android.purebilibili.core.player.waveform.AudioWaveformSource.isAnalysisRequested()
            },
        )
        val monoAudioSink = com.android.purebilibili.core.player.audio.MonoDownmixAudioSink(
            delegate = waveformAudioSink,
            enabled = { cachedMonoAudioEnabled },
        )
        val firstAudioRendererIndex = out.size
        super.buildAudioRenderers(
            context,
            extensionRendererMode,
            mediaCodecSelector,
            enableDecoderFallback,
            monoAudioSink,
            eventHandler,
            eventListener,
            out
        )
        replaceWithHiResAudioRenderer(
            context = context,
            codecAdapterFactory = codecAdapterFactory,
            mediaCodecSelector = mediaCodecSelector,
            enableDecoderFallback = enableDecoderFallback,
            audioSink = monoAudioSink,
            eventHandler = eventHandler,
            eventListener = eventListener,
            firstAudioRendererIndex = firstAudioRendererIndex,
            out = out,
        )
    }

    internal companion object {
        private const val MINI_PLAYER_PREFS = "mini_player"
        private const val KEY_AUDIO_SPECTRUM_ENABLED = "audio_spectrum_enabled"

        @Volatile
        private var cachedAudioSpectrumEnabled: Boolean = false
        @Volatile
        private var cachedMonoAudioEnabled: Boolean = false
        @Volatile
        private var cachedAudioSyncOffsets: Map<String, Int> = emptyMap()
        private val spectrumListenerRegistered = AtomicBoolean(false)

        fun updateMonoAudioEnabled(enabled: Boolean) {
            cachedMonoAudioEnabled = enabled
        }

        fun updateAudioSyncOffsets(offsets: Map<String, Int>) {
            cachedAudioSyncOffsets = offsets
        }

        // Strong reference required because Android SharedPreferences stores listeners weakly.
        private val spectrumPreferenceListener =
            SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
                if (key == null || key == KEY_AUDIO_SPECTRUM_ENABLED) {
                    cachedAudioSpectrumEnabled = prefs.getBoolean(KEY_AUDIO_SPECTRUM_ENABLED, false)
                }
            }

        private fun ensureAudioSpectrumCacheBound(appContext: Context) {
            if (!spectrumListenerRegistered.compareAndSet(false, true)) return
            val prefs = appContext.getSharedPreferences(MINI_PLAYER_PREFS, Context.MODE_PRIVATE)
            cachedAudioSpectrumEnabled = prefs.getBoolean(KEY_AUDIO_SPECTRUM_ENABLED, false)
            prefs.registerOnSharedPreferenceChangeListener(spectrumPreferenceListener)
        }
    }
}
