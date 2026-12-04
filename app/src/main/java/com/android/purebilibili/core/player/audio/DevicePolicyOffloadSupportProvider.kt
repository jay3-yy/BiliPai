package com.android.purebilibili.core.player.audio

import android.content.Context
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioOffloadSupport
import androidx.media3.exoplayer.audio.DefaultAudioSink.AudioOffloadSupportProvider
import androidx.media3.exoplayer.audio.DefaultAudioOffloadSupportProvider

/** vivo 机型的音频卸载在内部缓冲写满前只播放开头约 64 KB，在线播放会断流，这里整体禁用。 */
@OptIn(UnstableApi::class)
internal class DevicePolicyOffloadSupportProvider(context: Context) : AudioOffloadSupportProvider {
    private val delegate = DefaultAudioOffloadSupportProvider(context)

    override fun getAudioOffloadSupport(format: Format, audioAttributes: AudioAttributes): AudioOffloadSupport {
        val support = delegate.getAudioOffloadSupport(format, audioAttributes)
        return if (support.isFormatSupported && isVivoDevice()) {
            AudioOffloadSupport.DEFAULT_UNSUPPORTED
        } else {
            support
        }
    }

    private fun isVivoDevice(): Boolean =
        Build.MANUFACTURER.isVivo() || Build.BRAND.isVivo()

    private fun String?.isVivo(): Boolean =
        equals("vivo", ignoreCase = true) || equals("iQOO", ignoreCase = true)
}
