package com.android.purebilibili.core.store

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

const val LOCAL_AUDIO_ID_PREFIX = "local_audio_"
const val LOCAL_AUDIO_COVER_SCHEME = "local-audio-cover"

fun isLocalAudioId(value: String?): Boolean =
    !value.isNullOrBlank() && value.startsWith(LOCAL_AUDIO_ID_PREFIX)

@JvmName("isLocalAudioIdExt")
fun String?.isLocalAudioId(): Boolean = isLocalAudioId(this)

fun isLocalAudioUri(value: String?): Boolean =
    !value.isNullOrBlank() && (
        value.startsWith("content://", ignoreCase = true) ||
            value.startsWith("file://", ignoreCase = true)
        )

@JvmName("isLocalAudioUriExt")
fun String?.isLocalAudioUri(): Boolean = isLocalAudioUri(this)

fun buildLocalAudioCoverUri(trackId: String): String =
    "$LOCAL_AUDIO_COVER_SCHEME://$trackId"

fun parseLocalAudioCoverTrackId(uri: String?): String? {
    if (uri.isNullOrBlank()) return null
    val prefix = "$LOCAL_AUDIO_COVER_SCHEME://"
    if (!uri.startsWith(prefix)) return null
    return uri.substring(prefix.length).substringBefore('?').takeIf { it.isNotBlank() }
}

@Serializable
enum class LocalAudioSourceType {
    MEDIA_STORE,
    SAF_FOLDER,
}

@Immutable
@Serializable
data class LocalAudioTrack(
    val id: String,
    val contentUri: String,
    val title: String,
    val artist: String = "",
    val album: String = "",
    val durationMs: Long = 0L,
    val coverUri: String = "",
    val lyricsUri: String = "",
    val folderCoverUri: String = "",
    val folderPath: String = "",
    val folderName: String = "",
    val fileName: String = "",
    val mimeType: String = "",
    val formatLabel: String = "",
    val sizeBytes: Long = 0L,
    val dateModifiedSec: Long = 0L,
    val sourceType: LocalAudioSourceType = LocalAudioSourceType.MEDIA_STORE,
    val sourceTreeUri: String = "",
    val filePath: String = "",
) {
    /** Coil 渲染用的封面请求 URI：优先走按需磁盘缓存的本地封面协议，避免滚动时重复解包音频。 */
    val displayCoverModel: String
        get() = buildLocalAudioCoverUri(id)
}

@Immutable
@Serializable
data class LocalAudioFolder(
    val treeUri: String,
    val displayName: String,
    val trackCount: Int = 0,
    val lastScannedAtMs: Long = 0L,
    val sourceType: LocalAudioSourceType = LocalAudioSourceType.SAF_FOLDER,
)
