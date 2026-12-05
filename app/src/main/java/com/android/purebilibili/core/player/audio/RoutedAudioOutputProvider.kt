package com.android.purebilibili.core.player.audio

import android.content.Context
import android.media.AudioRouting
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioOutput
import androidx.media3.exoplayer.audio.AudioOutputProvider
import androidx.media3.exoplayer.audio.AudioTrackAudioOutput
import androidx.media3.exoplayer.audio.AudioTrackAudioOutputProvider
import androidx.media3.exoplayer.audio.ForwardingAudioOutput
import androidx.media3.exoplayer.audio.ForwardingAudioOutputProvider

@OptIn(UnstableApi::class)
internal class RoutedAudioOutputProvider(
    private val outputProvider: AudioTrackAudioOutputProvider,
    private val onRouteChanged: (Any, AudioOutputDeviceInfo?) -> Unit,
) : ForwardingAudioOutputProvider(outputProvider) {
    constructor(context: Context, onRouteChanged: (Any, AudioOutputDeviceInfo?) -> Unit) : this(
        AudioTrackAudioOutputProvider.Builder(context)
            .setAudioOffloadSupportProvider(DevicePolicyOffloadSupportProvider(context))
            .build(),
        onRouteChanged,
    )

    private val main = Handler(Looper.getMainLooper())

    override fun getAudioOutput(config: AudioOutputProvider.OutputConfig): AudioOutput {
        val output: AudioTrackAudioOutput = outputProvider.getAudioOutput(config)
        val track = output.audioTrack
        val audioSessionId = track.audioSessionId
        return object : ForwardingAudioOutput(output) {
            private var active = false
            private val listener = AudioRouting.OnRoutingChangedListener { routing ->
                if (active) publish(routing.routedDevice?.let(AudioOutputRouteMonitor::describe))
            }

            init { track.addOnRoutingChangedListener(listener, main) }

            override fun play() {
                super.play()
                main.post {
                    active = true
                    publish(track.routedDevice?.let(AudioOutputRouteMonitor::describe))
                }
            }

            override fun pause() {
                super.pause()
                deactivate()
            }

            override fun stop() {
                super.stop()
                deactivate()
            }

            override fun release() {
                track.removeOnRoutingChangedListener(listener)
                deactivate()
                super.release()
            }

            private fun deactivate() {
                main.post {
                    active = false
                    publish(null)
                }
            }

            private fun publish(device: AudioOutputDeviceInfo?) {
                onRouteChanged(this, device)
                AudioOutputRouteMonitor.reportRoute(this, audioSessionId, device)
            }
        }
    }
}
