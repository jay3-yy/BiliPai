package com.android.purebilibili.core.player.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.RequiresApi
import androidx.media3.common.C
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/** Actual routes come from playing AudioTracks. Before playback only the media routing policy is known. */
internal object AudioOutputRouteMonitor {
    private data class PlayingRoute(val audioSessionId: Int, val device: AudioOutputDeviceInfo)
    private val playingRoutes = MutableStateFlow<Map<Any, PlayingRoute>>(emptyMap())

    fun reportRoute(owner: Any, audioSessionId: Int, device: AudioOutputDeviceInfo?) {
        playingRoutes.update { routes ->
            if (device == null) routes - owner else routes + (owner to PlayingRoute(audioSessionId, device))
        }
    }

    fun current(): AudioOutputDeviceInfo =
        playingRoutes.value.values.lastOrNull()?.device ?: AudioOutputDeviceInfo.UNKNOWN

    fun observeActiveRoute(): Flow<AudioOutputDeviceInfo> =
        playingRoutes.map { it.values.lastOrNull()?.device ?: AudioOutputDeviceInfo.UNKNOWN }.distinctUntilChanged()

    fun currentForSession(audioSessionId: Int): AudioOutputDeviceInfo =
        playingRoutes.value.routeForSession(audioSessionId)

    fun observeRouteForSession(audioSessionId: Flow<Int>): Flow<AudioOutputDeviceInfo> =
        combine(playingRoutes, audioSessionId) { routes, sessionId ->
            routes.routeForSession(sessionId)
        }.distinctUntilChanged()

    private fun Map<Any, PlayingRoute>.routeForSession(audioSessionId: Int): AudioOutputDeviceInfo =
        values.lastOrNull { audioSessionId != C.AUDIO_SESSION_ID_UNSET && it.audioSessionId == audioSessionId }
            ?.device ?: AudioOutputDeviceInfo.UNKNOWN

    suspend fun snapshot(context: Context, audioSessionId: Int? = null): AudioOutputDeviceInfo {
        val currentRoute = if (audioSessionId == null) current() else currentForSession(audioSessionId)
        if (currentRoute != AudioOutputDeviceInfo.UNKNOWN) return currentRoute
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return AudioOutputDeviceInfo.UNKNOWN
        val audioManager = context.applicationContext.getSystemService(AudioManager::class.java)
            ?: return AudioOutputDeviceInfo.UNKNOWN
        return withContext(Dispatchers.IO) { mediaRoute(audioManager) }
    }

    fun observe(context: Context): Flow<AudioOutputDeviceInfo> {
        val audioManager = context.applicationContext.getSystemService(AudioManager::class.java)
        val fallback = if (audioManager != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            observeDeviceChanges(audioManager)
        } else {
            flowOf(Unit)
        }
        return combine(playingRoutes, fallback) { routes, _ ->
            routes.values.lastOrNull()?.device ?: snapshot(context)
        }.distinctUntilChanged()
    }

    private fun observeDeviceChanges(audioManager: AudioManager): Flow<Unit> =
        callbackFlow {
            val callback = object : AudioDeviceCallback() {
                override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) { trySend(Unit) }
                override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) { trySend(Unit) }
            }
            audioManager.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
            trySend(Unit)
            awaitClose { audioManager.unregisterAudioDeviceCallback(callback) }
        }.flowOn(Dispatchers.IO)

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun mediaRoute(audioManager: AudioManager): AudioOutputDeviceInfo {
        val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build()
        val devices = audioManager.getAudioDevicesForAttributes(attributes).map(::describe)
        return selectPreferredMediaRouteDevice(devices)
    }

    fun describe(device: AudioDeviceInfo): AudioOutputDeviceInfo {
        val kind = mapDeviceTypeToRouteKind(device.type) ?: AudioOutputRouteKind.OTHER
        return AudioOutputDeviceInfo(
            kind = kind,
            productName = device.productName?.toString()?.trim().orEmpty(),
            deviceId = device.id,
            address = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) device.address else "",
        )
    }

    private fun mapDeviceTypeToRouteKind(type: Int): AudioOutputRouteKind? = when {
        type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> AudioOutputRouteKind.BLUETOOTH_SCO
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            type == AudioDeviceInfo.TYPE_BLE_BROADCAST -> AudioOutputRouteKind.BLUETOOTH_LE_AUDIO
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            type == AudioDeviceInfo.TYPE_BLE_HEADSET -> AudioOutputRouteKind.BLUETOOTH_LE_AUDIO
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            type == AudioDeviceInfo.TYPE_HEARING_AID -> AudioOutputRouteKind.BLUETOOTH_LE_AUDIO
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            type == AudioDeviceInfo.TYPE_BLE_SPEAKER -> AudioOutputRouteKind.BLUETOOTH_SPEAKER
        type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> AudioOutputRouteKind.BLUETOOTH_A2DP
        type == AudioDeviceInfo.TYPE_USB_HEADSET ||
            type == AudioDeviceInfo.TYPE_USB_DEVICE ||
            type == AudioDeviceInfo.TYPE_USB_ACCESSORY -> AudioOutputRouteKind.USB_AUDIO
        type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
            type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> AudioOutputRouteKind.WIRED_HEADSET
        type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> AudioOutputRouteKind.SPEAKER
        else -> null
    }
}
