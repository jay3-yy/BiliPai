package com.android.purebilibili.feature.video.player

import android.app.Notification
import android.content.Context
import android.os.Build
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import com.android.purebilibili.feature.video.share.buildVideoSharePayload
import com.google.common.collect.ImmutableList
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

internal const val EXTRA_MIUI_FOCUS_PARAM_MEDIA = "miui.focus.param.media"

private const val MAX_ISLAND_TITLE_LENGTH = 80
private const val MAX_ISLAND_CONTENT_LENGTH = 120

internal data class PlaybackSuperIslandShareData(
    val title: String,
    val content: String,
    val shareContent: String,
)

internal fun isXiaomiHyperIslandDevice(
    manufacturer: String? = Build.MANUFACTURER,
    brand: String? = Build.BRAND,
): Boolean {
    return listOf(manufacturer, brand).any { raw ->
        val normalized = raw?.trim()?.lowercase().orEmpty()
        normalized == "xiaomi" || normalized == "redmi" || normalized == "poco"
    }
}

internal fun resolvePlaybackSuperIslandShareData(
    isLiveMode: Boolean,
    bvid: String?,
    roomId: Long,
    title: String,
    owner: String,
): PlaybackSuperIslandShareData? {
    val cleanOwner = owner.trim()
    val cleanTitle = title.trim()

    if (isLiveMode) {
        if (roomId <= 0L) return null
        val displayTitle = cleanTitle.ifBlank { com.android.purebilibili.core.network.NetworkModule.appContext?.getString(com.android.purebilibili.R.string.w10b_live_room_id_fmt, roomId) ?: "直播间 $roomId" }.take(MAX_ISLAND_TITLE_LENGTH)
        val displayContent = cleanOwner
            .ifBlank { com.android.purebilibili.core.network.NetworkModule.appContext?.getString(com.android.purebilibili.R.string.w10b_bili_live_fallback) ?: "哔哩哔哩直播" }
            .take(MAX_ISLAND_CONTENT_LENGTH)
        return PlaybackSuperIslandShareData(
            title = displayTitle,
            content = displayContent,
            shareContent = "https://live.bilibili.com/$roomId",
        )
    }

    val cleanBvid = bvid?.trim().orEmpty()
    if (cleanBvid.isBlank()) return null

    val payload = buildVideoSharePayload(
        title = cleanTitle,
        bvid = cleanBvid,
        upName = cleanOwner,
    )
    val displayTitle = payload.title.take(MAX_ISLAND_TITLE_LENGTH)
    val displayContent = if (cleanOwner.isNotBlank()) {
        com.android.purebilibili.core.network.NetworkModule.appContext?.getString(com.android.purebilibili.R.string.w10b_up_prefix_fmt, cleanOwner) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(com.android.purebilibili.R.string.w10b_up_prefix_fmt, cleanOwner) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(com.android.purebilibili.R.string.w10b_up_prefix_fmt, cleanOwner) ?: "UP主：$cleanOwner"
    } else {
        com.android.purebilibili.core.network.NetworkModule.appContext?.getString(com.android.purebilibili.R.string.w10b_bili_video_fallback) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(com.android.purebilibili.R.string.w10b_bili_video_fallback) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(com.android.purebilibili.R.string.w10b_bili_video_fallback) ?: "哔哩哔哩视频"
    }.take(MAX_ISLAND_CONTENT_LENGTH)

    return PlaybackSuperIslandShareData(
        title = displayTitle,
        content = displayContent,
        shareContent = payload.url,
    )
}

internal fun resolveMediaMetadataSuperIslandShareData(
    bvidFromExtras: String?,
    mediaId: String?,
    metadataTitle: String?,
    metadataArtist: String?,
    fallbackBvid: String? = null,
    fallbackTitle: String = "",
    fallbackOwner: String = "",
): PlaybackSuperIslandShareData? {
    val bvidFromMediaId = mediaId
        ?.substringBefore(':')
        ?.trim()
        ?.takeIf { it.startsWith("BV", ignoreCase = true) }
    val bvid = bvidFromExtras
        ?.takeIf { it.isNotBlank() }
        ?: bvidFromMediaId
        ?: fallbackBvid
    val title = metadataTitle
        ?.takeIf { it.isNotBlank() }
        ?: fallbackTitle
    val owner = metadataArtist
        ?.takeIf { it.isNotBlank() }
        ?: fallbackOwner
    return resolvePlaybackSuperIslandShareData(
        isLiveMode = false,
        bvid = bvid,
        roomId = 0L,
        title = title,
        owner = owner,
    )
}

internal fun resolveMediaItemSuperIslandShareData(
    mediaItem: MediaItem?,
    fallbackBvid: String? = null,
    fallbackTitle: String = "",
    fallbackOwner: String = "",
): PlaybackSuperIslandShareData? {
    val metadata = mediaItem?.mediaMetadata
    return resolveMediaMetadataSuperIslandShareData(
        bvidFromExtras = metadata?.extras?.getString("bvid"),
        mediaId = mediaItem?.mediaId,
        metadataTitle = metadata?.title?.toString(),
        metadataArtist = metadata?.artist?.toString(),
        fallbackBvid = fallbackBvid,
        fallbackTitle = fallbackTitle,
        fallbackOwner = fallbackOwner,
    )
}

/**
 * 构建小米 HyperOS 媒体通知超级岛拖拽分享参数（miui.focus.param.media）。
 * 媒体通知封面由系统自动读取 MediaStyle/LargeIcon，不额外重复传递 pic URL。
 */
internal fun buildMiuiFocusMediaIslandParamJson(shareData: PlaybackSuperIslandShareData): String {
    val root = buildJsonObject {
        putJsonObject("param_v2") {
            putJsonObject("param_island") {
                putJsonObject("shareData") {
                    put("title", shareData.title)
                    put("content", shareData.content)
                    put("shareContent", shareData.shareContent)
                }
            }
        }
    }
    return root.toString()
}

internal fun resolvePlaybackSuperIslandMediaParamJson(
    isLiveMode: Boolean,
    bvid: String?,
    roomId: Long,
    title: String,
    owner: String,
    manufacturer: String? = Build.MANUFACTURER,
    brand: String? = Build.BRAND,
): String? {
    if (!isXiaomiHyperIslandDevice(manufacturer = manufacturer, brand = brand)) {
        return null
    }
    val shareData = resolvePlaybackSuperIslandShareData(
        isLiveMode = isLiveMode,
        bvid = bvid,
        roomId = roomId,
        title = title,
        owner = owner,
    ) ?: return null
    return buildMiuiFocusMediaIslandParamJson(shareData)
}

internal fun attachSuperIslandMediaShareExtra(
    context: Context,
    notification: Notification,
    shareData: PlaybackSuperIslandShareData?,
    manufacturer: String? = Build.MANUFACTURER,
    brand: String? = Build.BRAND,
): Notification {
    if (!isXiaomiHyperIslandDevice(manufacturer = manufacturer, brand = brand) || shareData == null) {
        return notification
    }
    val json = buildMiuiFocusMediaIslandParamJson(shareData)
    val extras = Bundle().apply {
        putString(EXTRA_MIUI_FOCUS_PARAM_MEDIA, json)
    }
    return Notification.Builder.recoverBuilder(context, notification)
        .addExtras(extras)
        .build()
}

/**
 * 复用任意 MediaNotification.Provider，为生成的媒体通知补充小米超级岛拖拽分享元数据。
 */
@UnstableApi
internal class SuperIslandDecoratingMediaNotificationProvider(
    private val context: Context,
    private val delegate: MediaNotification.Provider,
    private val shareDataProvider: (MediaSession) -> PlaybackSuperIslandShareData?,
    private val smallIconResProvider: (() -> Int)? = null,
) : MediaNotification.Provider {

    override fun createNotification(
        mediaSession: MediaSession,
        mediaButtonPreferences: ImmutableList<CommandButton>,
        actionFactory: MediaNotification.ActionFactory,
        onNotificationChangedCallback: MediaNotification.Provider.Callback,
    ): MediaNotification {
        val initial = delegate.createNotification(
            mediaSession,
            mediaButtonPreferences,
            actionFactory,
        ) { updated ->
            onNotificationChangedCallback.onNotificationChanged(decorate(mediaSession, updated))
        }
        return decorate(mediaSession, initial)
    }

    private fun decorate(
        mediaSession: MediaSession,
        mediaNotification: MediaNotification,
    ): MediaNotification {
        val smallIconRes = smallIconResProvider?.invoke()
        var current = if (smallIconRes != null) {
            Notification.Builder.recoverBuilder(context, mediaNotification.notification)
                .setSmallIcon(smallIconRes)
                .build()
        } else {
            mediaNotification.notification
        }
        current = attachSuperIslandMediaShareExtra(
            context = context,
            notification = current,
            shareData = shareDataProvider(mediaSession),
        )
        return if (current === mediaNotification.notification) {
            mediaNotification
        } else {
            MediaNotification(mediaNotification.notificationId, current)
        }
    }

    override fun handleCustomCommand(session: MediaSession, action: String, extras: Bundle): Boolean =
        delegate.handleCustomCommand(session, action, extras)

    override fun getNotificationChannelInfo(): MediaNotification.Provider.NotificationChannelInfo =
        delegate.notificationChannelInfo
}
