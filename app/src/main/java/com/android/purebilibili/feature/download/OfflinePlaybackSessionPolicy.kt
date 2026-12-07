package com.android.purebilibili.feature.download
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

internal data class OfflinePlaybackSessionMetadata(
    val title: String,
    val artist: String,
    val coverUrl: String
)

internal data class OfflineMiniPlayerPayload(
    val bvid: String,
    val cid: Long,
    val title: String,
    val owner: String,
    val coverUrl: String
)

internal fun shouldRegisterOfflinePlaybackSession(
    fileExists: Boolean,
    filePath: String?
): Boolean {
    return fileExists && !filePath.isNullOrBlank()
}

internal fun resolveOfflinePlaybackSessionMetadata(
    task: DownloadTask
): OfflinePlaybackSessionMetadata {
    return OfflinePlaybackSessionMetadata(
        title = task.title.ifBlank { localizedString(R.string.w13_offline_video, "离线视频") },
        artist = task.ownerName.ifBlank { if (task.isAudioOnly) localizedString(R.string.w13_offline_audio, "离线音频") else localizedString(R.string.w13_offline_video, "离线视频") },
        coverUrl = task.cover
    )
}

internal fun resolveOfflineMiniPlayerPayload(
    task: DownloadTask
): OfflineMiniPlayerPayload {
    val metadata = resolveOfflinePlaybackSessionMetadata(task)
    return OfflineMiniPlayerPayload(
        bvid = task.bvid,
        cid = task.cid,
        title = metadata.title,
        owner = metadata.artist,
        coverUrl = metadata.coverUrl
    )
}
