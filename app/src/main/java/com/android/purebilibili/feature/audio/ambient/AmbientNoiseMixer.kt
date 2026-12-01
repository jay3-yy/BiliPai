package com.android.purebilibili.feature.audio.ambient

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRouting
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import com.android.purebilibili.core.player.audio.AudioOutputDeviceInfo
import com.android.purebilibili.core.player.audio.AudioOutputRouteMonitor
import com.android.purebilibili.core.player.audio.shouldPauseAmbientNoiseOnRouteTransition
import com.android.purebilibili.core.util.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** 独立使用 AudioTrack 混入听视频的环境白噪音。 */
object AmbientNoiseMixer {
    private const val TAG = "AmbientNoiseMixer"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(AmbientNoiseUiState())
    val state = _state.asStateFlow()

    private var streamJob: Job? = null
    private var generation = 0L

    @Synchronized
    fun selectPreset(preset: AmbientNoisePreset) {
        if (preset == AmbientNoisePreset.NONE) {
            stop()
            return
        }
        if (_state.value.preset == preset && streamJob?.isActive == true) return

        streamJob?.cancel()
        val owner = ++generation
        _state.update { it.copy(preset = preset, isPlaying = true) }
        streamJob = scope.launch { runAmbientStream(preset, owner) }
    }

    fun setVolume(volume: Float) {
        _state.update { it.copy(volume = normalizeAmbientNoiseVolume(volume)) }
    }

    @Synchronized
    fun stop() {
        stopInternal(keepPreset = false)
    }

    @Synchronized
    private fun stopOnOutputDisconnect(owner: Long) {
        if (generation == owner) stopInternal(keepPreset = true)
    }

    private fun stopInternal(keepPreset: Boolean) {
        generation++
        streamJob?.cancel()
        streamJob = null
        _state.update {
            it.copy(preset = if (keepPreset) it.preset else AmbientNoisePreset.NONE, isPlaying = false)
        }
    }

    @Synchronized
    private fun finishStream(owner: Long) {
        if (generation == owner) {
            streamJob = null
            _state.update { it.copy(preset = AmbientNoisePreset.NONE, isPlaying = false) }
        }
    }

    private suspend fun runAmbientStream(preset: AmbientNoisePreset, owner: Long) {
        var track: AudioTrack? = null
        var routeListener: AudioRouting.OnRoutingChangedListener? = null
        try {
            val minBufferSize = AudioTrack.getMinBufferSize(
                AMBIENT_NOISE_SAMPLE_RATE_HZ, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(4096)
            val bufferSize = minBufferSize * 2
            val pcm = ShortArray((bufferSize / 2).coerceIn(1024, 4096))
            val synth = AmbientNoiseSynthesizer()
            val output = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(AMBIENT_NOISE_SAMPLE_RATE_HZ).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(bufferSize)
                .build()
                .also { track = it }
            var previousRoute = AudioOutputRouteMonitor.current()
            val listener = AudioRouting.OnRoutingChangedListener { routing ->
                val route = routing.routedDevice?.let(AudioOutputRouteMonitor::describe) ?: return@OnRoutingChangedListener
                if (shouldPauseAmbientNoiseOnRouteTransition(previousRoute, route)) {
                    stopOnOutputDisconnect(owner)
                }
                previousRoute = route
            }
            routeListener = listener
            output.addOnRoutingChangedListener(listener, Handler(Looper.getMainLooper()))
            val coroutine = currentCoroutineContext()
            coroutine.ensureActive()
            var appliedVolume = _state.value.volume
            output.setVolume(appliedVolume)
            output.play()
            while (coroutine.isActive) {
                val volume = _state.value.volume
                if (volume != appliedVolume) {
                    output.setVolume(volume)
                    appliedVolume = volume
                }
                synth.fillBuffer(preset, pcm)
                if (output.write(pcm, 0, pcm.size, AudioTrack.WRITE_BLOCKING) < 0) break
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: IllegalStateException) {
            Logger.w(TAG, "Ambient audio stream stopped", error)
        } catch (error: IllegalArgumentException) {
            Logger.w(TAG, "Unable to initialize ambient audio", error)
        } finally {
            track?.let { output ->
                routeListener?.let(output::removeOnRoutingChangedListener)
                output.release()
            }
            finishStream(owner)
        }
    }
}
