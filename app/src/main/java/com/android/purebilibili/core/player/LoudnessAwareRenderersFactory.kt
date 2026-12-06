// File: core/player/LoudnessAwareRenderersFactory.kt
package com.android.purebilibili.core.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioSink

/**
 * 在 Hi-Res 兼容渲染工厂之上注入响度均衡音频处理器。
 * 仅在「响度均衡」设置开启时由播放器构建路径选用。
 */
@OptIn(UnstableApi::class)
internal class LoudnessAwareRenderersFactory(
    context: Context,
    enabled: () -> Boolean = { true },
) : HiResCompatibleRenderersFactory(context) {

    private val loudnessProcessor = LoudnessNormalizationAudioProcessor(enabled = enabled)

    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioOutputPlaybackParams: Boolean
    ): AudioSink {
        // 注入音频处理器后 offload 会被旁路，PCM 处理链路保持生效
        return routedAudioSinkBuilder(context, enableFloatOutput, enableAudioOutputPlaybackParams)
            .setAudioProcessors(arrayOf(loudnessProcessor as AudioProcessor))
            .build()
    }
}

@OptIn(UnstableApi::class)
internal fun createAppAudioRenderersFactory(context: Context): HiResCompatibleRenderersFactory =
    if (com.android.purebilibili.core.store.SettingsManager.getLoudnessNormalizationEnabledSync(context)) {
        LoudnessAwareRenderersFactory(context)
    } else {
        HiResCompatibleRenderersFactory(context)
    }
