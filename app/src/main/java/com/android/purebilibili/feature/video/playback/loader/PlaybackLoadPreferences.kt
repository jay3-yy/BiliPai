package com.android.purebilibili.feature.video.playback.loader

import android.content.Context
import android.net.NetworkCapabilities
import com.android.purebilibili.core.player.audio.AudioOutputRouteMonitor
import com.android.purebilibili.core.player.audio.resolveRouteAwareAudioQualityPreference
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.player.PiliPlayerMenuStore
import com.android.purebilibili.core.store.player.PlayerSettingsStore
import com.android.purebilibili.core.util.NetworkUtils
import com.android.purebilibili.feature.video.playback.audio.resolveRequestedAudioQuality
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** 仅在当前加载请求内复用；后续请求重新读取网络与偏好。 */
internal data class PlaybackLoadPreferences(
    val storedQuality: Int,
    val autoHighestQuality: Boolean,
    val preferredAudioQuality: Int,
    val routeAudioQuality: Int,
    val videoCodec: String,
    val secondVideoCodec: String,
    val clickToPlay: Boolean,
    val isOnMobileNetwork: Boolean,
    val dataSaverMode: SettingsManager.DataSaverMode,
    val preferredPlaybackSpeed: Float,
)

internal suspend fun readPlaybackLoadPreferences(
    context: Context,
    audioSessionId: Int,
): PlaybackLoadPreferences =
    withContext(Dispatchers.IO) {
        val dataSaverMode = SettingsManager.getDataSaverMode(context).first()
        val network = NetworkUtils.getActiveNetworkCapabilities(context)
        val preferredAudioQuality = resolveRequestedAudioQuality(
            defaultAudioQuality = PlayerSettingsStore.getCachedDefaultAudioQuality(context),
            rememberedAudioQuality = PlayerSettingsStore.getCachedLastSelectedAudioQuality(context),
        )
        PlaybackLoadPreferences(
            storedQuality = NetworkUtils.getDefaultQualityId(
                context,
                isOnWifi = network?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true,
            ),
            autoHighestQuality = SettingsManager.getAutoHighestQualitySync(context),
            preferredAudioQuality = preferredAudioQuality,
            routeAudioQuality = resolveAudioQualityForPlaybackLoad(context, preferredAudioQuality, audioSessionId),
            videoCodec = SettingsManager.getVideoCodecSync(context),
            secondVideoCodec = SettingsManager.getVideoSecondCodecSync(context),
            clickToPlay = SettingsManager.getClickToPlaySync(context),
            isOnMobileNetwork = network?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true,
            dataSaverMode = dataSaverMode,
            preferredPlaybackSpeed = SettingsManager.getPreferredPlaybackSpeedSync(context),
        )
    }

internal suspend fun resolveAudioQualityForPlaybackLoad(
    context: Context,
    preferredAudioQuality: Int,
    audioSessionId: Int,
): Int {
    if (!PiliPlayerMenuStore.bluetoothHeadphoneHiResPolicyEnabled(context).first()) return preferredAudioQuality
    return resolveRouteAwareAudioQualityPreference(
        requestedAudioQuality = preferredAudioQuality,
        outputDevice = AudioOutputRouteMonitor.snapshot(context, audioSessionId),
        headphoneHiResPolicyEnabled = true,
    )
}
