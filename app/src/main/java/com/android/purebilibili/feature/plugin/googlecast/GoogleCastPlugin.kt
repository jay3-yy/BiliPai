package com.android.purebilibili.feature.plugin.googlecast

import com.android.purebilibili.core.plugin.BuiltinPluginIds

import android.content.Context
import android.os.Build
import androidx.compose.ui.graphics.vector.ImageVector
import com.android.purebilibili.plugin.sdk.CastPluginApi
import com.android.purebilibili.core.plugin.BuiltinPlugin
import com.android.purebilibili.plugin.sdk.CastDiscoveryRequirement
import com.android.purebilibili.feature.cast.hasRawLocalNetworkAccess
import com.android.purebilibili.plugin.sdk.CastPluginMediaRequest
import com.android.purebilibili.plugin.sdk.CastPluginPlaybackState
import com.android.purebilibili.plugin.sdk.CastPluginRoute
import com.android.purebilibili.plugin.sdk.PluginCapability
import com.android.purebilibili.plugin.sdk.PluginCapabilityManifest
import com.android.purebilibili.core.util.Logger
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import kotlinx.coroutines.flow.StateFlow
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

private const val TAG = "GoogleCastPlugin"

internal fun resolveGoogleCastDiscoveryRequirement(sdkInt: Int): CastDiscoveryRequirement =
    if (sdkInt >= 37) CastDiscoveryRequirement.RAW_LOCAL_NETWORK else CastDiscoveryRequirement.NONE

class GoogleCastPlugin : BuiltinPlugin, CastPluginApi {

    override val id = BuiltinPluginIds.GOOGLE_CAST
    override val name = "Google Cast"
    override val description: String get() = localizedString(R.string.w15_cast_desc, "将视频投屏到 Chromecast / Google Cast 设备")
    override val version = "0.1.1"
    override val author = "Leko (lekoOwO)"
    // This plugin uses an app-owned route list, not the system Output Switcher.
    override val discoveryRequirement: CastDiscoveryRequirement
        get() = resolveGoogleCastDiscoveryRequirement(Build.VERSION.SDK_INT)
    override val icon: ImageVector = Icons.Rounded.Cast
    override val capabilityManifest: PluginCapabilityManifest = PluginCapabilityManifest(
        pluginId = id,
        displayName = name,
        version = version,
        apiVersion = 1,
        entryClassName = "com.android.purebilibili.feature.plugin.googlecast.GoogleCastPlugin",
        capabilities = setOf(
            PluginCapability.PLAYER_STATE,
            PluginCapability.PLAYER_CONTROL,
            PluginCapability.NETWORK,
            PluginCapability.PLUGIN_STORAGE
        )
    )

    override val routes: StateFlow<List<CastPluginRoute>> = GoogleCastRouteManager.routes
    override val playbackState: StateFlow<CastPluginPlaybackState> = Media3CastPlaybackController.playbackState
    override val isDiscovering: StateFlow<Boolean> = GoogleCastRouteManager.isDiscovering

    override fun startRouteDiscovery(context: Context) {
        GoogleCastRouteManager.startDiscovery(context)
    }

    override fun stopRouteDiscovery() {
        GoogleCastRouteManager.stopDiscovery()
    }

    override suspend fun cast(
        context: Context,
        route: CastPluginRoute,
        media: CastPluginMediaRequest
    ): Result<Unit> {
        if (Build.VERSION.SDK_INT >= 37 && !hasRawLocalNetworkAccess(context)) {
            onDiscoveryAccessRevoked()
            return Result.failure(SecurityException(localizedString(R.string.w15_cast_perm_err, "请先允许本地网络权限，再连接 Google Cast 设备")))
        }
        return Media3CastPlaybackController.cast(
            context = context,
            routeId = route.routeId,
            deviceLabel = route.name,
            media = media,
        )
    }

    override suspend fun play(): Result<Unit> = Media3CastPlaybackController.play()

    override suspend fun pause(): Result<Unit> = Media3CastPlaybackController.pause()

    override suspend fun seek(positionMs: Long): Result<Unit> = Media3CastPlaybackController.seek(positionMs)

    override suspend fun controlSession(
        sessionId: String,
        action: com.android.purebilibili.plugin.sdk.CastSessionAction,
    ): Result<Unit> = Media3CastPlaybackController.controlSession(sessionId, action)

    override suspend fun onEnable() {
        Logger.d(TAG, "Google Cast plugin enabled (Media3 Cast 1.11.1)")
    }

    override suspend fun onDisable() {
        Media3CastPlaybackController.release()
        GoogleCastPlaybackController.detach()
        GoogleCastRouteManager.stopDiscovery()
        Logger.d(TAG, "Google Cast plugin disabled")
    }
}
