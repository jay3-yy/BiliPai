package com.android.purebilibili.core.player

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.MediaCodecAudioRenderer
import androidx.media3.exoplayer.mediacodec.MediaCodecAdapter
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.metadata.MetadataOutput
import androidx.media3.exoplayer.text.TextOutput
import androidx.media3.exoplayer.video.VideoRendererEventListener
import com.android.purebilibili.core.player.audio.AudioOutputDeviceInfo
import com.android.purebilibili.core.player.audio.RoutedAudioOutputProvider
import com.android.purebilibili.core.player.audio.adjustVideoPresentationPositionUs
import java.util.concurrent.atomic.AtomicBoolean

internal const val HI_RES_FLAC_MIN_CODEC_INPUT_SIZE_BYTES = 1024 * 1024

internal fun resolveHiResCodecMaxInputSize(
    defaultMaxInputSize: Int,
    sampleMimeTypes: List<String?>
): Int {
    val containsFlac = sampleMimeTypes.any { mimeType ->
        mimeType.equals(MimeTypes.AUDIO_FLAC, ignoreCase = true)
    }
    return if (containsFlac) {
        maxOf(defaultMaxInputSize, HI_RES_FLAC_MIN_CODEC_INPUT_SIZE_BYTES)
    } else {
        defaultMaxInputSize
    }
}

/**
 * 为部分系统 FLAC 解码器预留更大的输入缓冲区。
 *
 * 某些设备会给 `c2.android.flac.decoder` 分配 32 KiB 输入缓冲，但 B 站 Hi-Res
 * 音轨的单帧可能超过该大小，最终触发 Media3 `InsufficientCapacityException`。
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
        if (route != null || routedAudioOwner === owner) {
            routedAudioOwner = owner.takeIf { route != null }
            routedAudioProfileKey = route?.profileStorageKey()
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
        val mediaCodecRendererIndex = (firstAudioRendererIndex until out.size)
            .firstOrNull { index -> out[index].javaClass == MediaCodecAudioRenderer::class.java }
            ?: return
        out[mediaCodecRendererIndex] = HiResCompatibleMediaCodecAudioRenderer(
            context = context,
            codecAdapterFactory = codecAdapterFactory,
            mediaCodecSelector = mediaCodecSelector,
            enableDecoderFallback = enableDecoderFallback,
            eventHandler = eventHandler,
            eventListener = eventListener,
            audioSink = monoAudioSink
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

@OptIn(UnstableApi::class)
private class HiResCompatibleMediaCodecAudioRenderer(
    context: Context,
    codecAdapterFactory: MediaCodecAdapter.Factory,
    mediaCodecSelector: MediaCodecSelector,
    enableDecoderFallback: Boolean,
    eventHandler: Handler,
    eventListener: AudioRendererEventListener,
    audioSink: AudioSink
) : MediaCodecAudioRenderer(
    context,
    codecAdapterFactory,
    mediaCodecSelector,
    enableDecoderFallback,
    eventHandler,
    eventListener,
    audioSink
) {

    override fun getCodecMaxInputSize(
        codecInfo: MediaCodecInfo,
        format: Format,
        streamFormats: Array<Format>
    ): Int {
        return resolveHiResCodecMaxInputSize(
            defaultMaxInputSize = super.getCodecMaxInputSize(
                codecInfo,
                format,
                streamFormats
            ),
            sampleMimeTypes = listOf(format.sampleMimeType) +
                streamFormats.map { streamFormat -> streamFormat.sampleMimeType }
        )
    }
}
