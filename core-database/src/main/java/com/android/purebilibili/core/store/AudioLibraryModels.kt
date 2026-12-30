package com.android.purebilibili.core.store

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

/**
 * 本地歌单：外部歌单导入、用户自建或本地音频与 B 站视频混排的持久化歌曲集合。
 * B 站曲目以 bvid 为锚点，本地曲目以 local_audio_* 为锚点并保留 localAudioUri。
 */
@Immutable
@Serializable
data class LocalPlaylistItem(
    val bvid: String,
    val title: String = "",
    val cover: String = "",
    val owner: String = "",
    val durationSec: Long = 0L,
    val localAudioUri: String = "",
    val localAlbum: String = "",
) {
    val isLocalAudio: Boolean
        get() = localAudioUri.isNotBlank() || bvid.isLocalAudioId()
}

@Immutable
@Serializable
data class LocalPlaylist(
    val id: String,
    val name: String,
    val coverUrl: String = "",
    val source: String = "local",
    val createdAtMs: Long = 0L,
    val items: List<LocalPlaylistItem> = emptyList()
)

/** 听视频/音乐播放记录：最近播放列表（含播放次数）+ 冷启动续播会话。 */
@Serializable
data class PlayHistoryEntry(
    val bvid: String,
    val cid: Long = 0L,
    val title: String = "",
    val cover: String = "",
    val owner: String = "",
    val durationSec: Long = 0L,
    val playCount: Int = 1,
    val lastPlayedAtMs: Long = 0L
)
