@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.feature.video.player

import androidx.media3.common.Format
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink.AudioTrackConfig
import com.android.purebilibili.core.player.audio.AudioOutputRouteMonitor
import com.android.purebilibili.core.util.Logger

internal class AudioModePlaybackDiagnostics(
    private val player: ExoPlayer,
) : AnalyticsListener {
    private var offload: Boolean? = null

    fun recordEntry() {
        record("enter") { player.audioFormat?.audioSummary().orEmpty() }
    }

    override fun onAudioInputFormatChanged(
        eventTime: AnalyticsListener.EventTime,
        format: Format,
        decoderReuseEvaluation: DecoderReuseEvaluation?,
    ) {
        record("audioFormat") { format.audioSummary() }
    }

    override fun onAudioTrackInitialized(
        eventTime: AnalyticsListener.EventTime,
        audioTrackConfig: AudioTrackConfig,
    ) {
        offload = audioTrackConfig.offload
        record("audioTrackInitialized") {
            "encoding=${audioTrackConfig.encoding} outputSampleRate=${audioTrackConfig.sampleRate} " +
                "outputBufferBytes=${audioTrackConfig.bufferSize}"
        }
    }

    override fun onAudioTrackReleased(
        eventTime: AnalyticsListener.EventTime,
        audioTrackConfig: AudioTrackConfig,
    ) {
        record("audioTrackReleased") { "releasedOffload=${audioTrackConfig.offload}" }
        offload = null
    }

    override fun onAudioUnderrun(
        eventTime: AnalyticsListener.EventTime,
        bufferSize: Int,
        bufferSizeMs: Long,
        elapsedSinceLastFeedMs: Long,
    ) {
        record("audioUnderrun") {
            "bufferBytes=$bufferSize bufferMs=$bufferSizeMs sinceLastFeedMs=$elapsedSinceLastFeedMs"
        }
    }

    override fun onAudioSinkError(eventTime: AnalyticsListener.EventTime, audioSinkError: Exception) {
        record("audioSinkError") { "error=${audioSinkError.javaClass.simpleName}" }
    }

    override fun onAudioCodecError(eventTime: AnalyticsListener.EventTime, audioCodecError: Exception) {
        record("audioCodecError") { "error=${audioCodecError.javaClass.simpleName}" }
    }

    override fun onPlaybackStateChanged(eventTime: AnalyticsListener.EventTime, state: Int) {
        record("playbackStateChanged") { "newState=$state" }
    }

    private inline fun record(event: String, crossinline details: () -> String) {
        Logger.i("AudioModePlayback") {
            val output = AudioOutputRouteMonitor.currentForSession(player.audioSessionId).kind
            "$event positionMs=${player.currentPosition} bufferedMs=${player.totalBufferedDuration} " +
                "state=${player.playbackState} playing=${player.isPlaying} volume=${player.volume} " +
                "speed=${player.playbackParameters.speed} output=$output offload=${offload ?: "unknown"} " +
                details()
        }
    }

    private fun Format.audioSummary(): String =
        "mime=$sampleMimeType codec=$codecs sampleRate=$sampleRate channels=$channelCount"
}
