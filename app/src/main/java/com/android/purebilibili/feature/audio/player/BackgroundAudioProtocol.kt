package com.android.purebilibili.feature.audio.player

import android.os.Bundle
import com.android.purebilibili.feature.video.player.PlayMode
import com.android.purebilibili.feature.video.player.PlaylistItem
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

internal const val AUDIO_PREPARE = "bilipai.audio.PREPARE"
internal const val AUDIO_COMMIT = "bilipai.audio.COMMIT"
internal const val AUDIO_RETURN = "bilipai.audio.RETURN"
internal const val AUDIO_SNAPSHOT = "bilipai.audio.SNAPSHOT"
internal const val AUDIO_TRANSPORT = "bilipai.audio.TRANSPORT"
internal const val AUDIO_SLEEP_TIMER = "bilipai.audio.SLEEP_TIMER"
internal const val AUDIO_CLOSE = "bilipai.audio.CLOSE"
internal const val AUDIO_PAYLOAD = "payload"
internal val backgroundAudioJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

@Serializable
internal sealed interface PlaybackSleepTimer {
    @Serializable
    data class Countdown(val minutes: Int, val deadlineMs: Long) : PlaybackSleepTimer

    @Serializable
    data class AfterCurrent(val bvid: String, val cid: Long) : PlaybackSleepTimer
}

@Serializable
internal data class BackgroundAudioSnapshot(
    val queue: List<PlaylistItem>,
    val index: Int,
    val positionMs: Long,
    val playing: Boolean,
    val speed: Float,
    val accountMid: Long?,
    val playMode: PlayMode,
    val shuffle: Boolean = false,
    val quality: Int = 64,
    val audioQuality: Int = -1,
    val audioUrl: String = "",
    val audioLanguage: String? = null,
    val volume: Float = 1f,
    val handleAudioFocus: Boolean = true,
    val reportHistory: Boolean = false,
    val savedPlayMode: PlayMode? = null,
    val savedShuffle: Boolean? = null,
    val backgroundPlaybackOverride: Boolean? = null,
    val backgroundOverrideBvid: String? = null,
    val sleepTimer: PlaybackSleepTimer? = null,
    val sleepTimerFadeEnabled: Boolean = true,
    val sleepTimerFadeDurationSec: Int = SLEEP_TIMER_FADE_DURATION_DEFAULT_SEC,
    val preferredAudioQuality: Int? = null,
    val preparedAudioQualityPreference: Int? = null,
    val manualAudioQualityOutputDeviceId: Int? = null,
) {
    val current: PlaylistItem? get() = queue.getOrNull(index)
    val baseAudioQuality: Int get() = preferredAudioQuality ?: audioQuality
}

/** 恢复记录使用已保存的顺序，临时后台播放只随正在运行的接力传递。 */
internal fun BackgroundAudioSnapshot.forPersistence(): BackgroundAudioSnapshot = copy(
    playMode = savedPlayMode ?: playMode,
    shuffle = savedShuffle ?: shuffle,
    backgroundPlaybackOverride = null,
    backgroundOverrideBvid = null,
    sleepTimer = null,
    preparedAudioQualityPreference = null,
    manualAudioQualityOutputDeviceId = null,
)

internal fun BackgroundAudioSnapshot.toAudioBundle(): Bundle = Bundle().apply {
    val json = backgroundAudioJson.encodeToString(BackgroundAudioSnapshot.serializer(), this@toAudioBundle)
    require(json.toByteArray(Charsets.UTF_8).size <= 256 * 1024) { "Audio queue exceeds transfer budget" }
    putString(AUDIO_PAYLOAD, json)
}

internal fun Bundle.audioSnapshot(): BackgroundAudioSnapshot? = getString(AUDIO_PAYLOAD)?.let {
    runCatching { backgroundAudioJson.decodeFromString(BackgroundAudioSnapshot.serializer(), it) }.getOrNull()
}

internal fun canTransferBackgroundAudio(
    listening: Boolean,
    hasPageOwner: Boolean,
    liveOrPip: Boolean,
    hasSeparatePlaybackAccount: Boolean,
    snapshot: BackgroundAudioSnapshot
): Boolean {
    val current = snapshot.current ?: return false
    val validAudioUrl = if (current.isLocalAudio) {
        com.android.purebilibili.core.store.isLocalAudioUri(snapshot.audioUrl) ||
            com.android.purebilibili.core.store.isLocalAudioUri(current.localAudioUri)
    } else {
        snapshot.audioUrl.startsWith("https://")
    }
    return listening && !hasPageOwner && !liveOrPip && !hasSeparatePlaybackAccount &&
        snapshot.queue.isNotEmpty() && snapshot.queue.size <= 128 &&
        snapshot.queue.none { it.isBangumi || it.bvid.isBlank() } &&
        snapshot.queue.distinctBy { it.bvid to it.cid }.size == snapshot.queue.size &&
        validAudioUrl &&
        snapshot.speed.isFinite() && snapshot.speed in 0.25f..4f
}

internal fun expandCurrentVideoPagesForBackgroundTransfer(
    queue: List<PlaylistItem>,
    index: Int,
    info: com.android.purebilibili.data.model.response.ViewInfo?,
    currentBvid: String?,
    currentCid: Long,
): Pair<List<PlaylistItem>, Int> {
    if (index !in queue.indices) return queue to index
    val updated = queue.toMutableList()
    updated[index] = updated[index].copy(cid = currentCid)
    if (info == null || currentBvid.isNullOrBlank() || info.bvid != currentBvid || info.pages.size <= 1) {
        return updated to index
    }
    // 外部队列（如收藏夹/稍后再看）通常只存单条 bvid；交接后台时把当前视频分 P 展开，避免播完当前 P 直接跳过其余分 P。
    if (updated.count { it.bvid == currentBvid } != 1) return updated to index
    if (updated.size + info.pages.size - 1 > 128) return updated to index
    val baseItem = updated[index]
    val pageItems = info.pages.mapIndexed { pageIdx, page ->
        PlaylistItem(
            bvid = currentBvid,
            cid = page.cid,
            title = page.part.ifBlank { if (pageIdx == 0) info.title else "P${pageIdx + 1}" },
            cover = baseItem.cover.ifBlank { info.pic },
            owner = baseItem.owner.ifBlank { info.owner.name },
            ownerFace = baseItem.ownerFace.ifBlank { info.owner.face },
            duration = page.duration,
        )
    }
    updated.removeAt(index)
    updated.addAll(index, pageItems)
    val pageOffset = info.pages.indexOfFirst { it.cid == currentCid }.coerceAtLeast(0)
    return updated to (index + pageOffset)
}

internal fun nextBackgroundAudioIndex(size: Int, index: Int, mode: PlayMode, shuffle: Boolean): Int? {
    if (index !in 0 until size) return null
    if (mode == PlayMode.REPEAT_ONE || size == 1 && mode == PlayMode.REPEAT_ALL) return index
    if (shuffle || mode == PlayMode.SHUFFLE) {
        if (size <= 1) return index
        val offset = kotlin.random.Random.nextInt(1, size)
        return (index + offset) % size
    }
    return if (index + 1 < size) index + 1 else if (mode == PlayMode.REPEAT_ALL) 0 else null
}
