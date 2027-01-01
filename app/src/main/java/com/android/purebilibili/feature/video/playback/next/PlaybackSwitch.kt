package com.android.purebilibili.feature.video.playback.next

/** 一次换片的目标和操作意图。前后方向在展示时按窗口映射，手势已有跟手预览。 */
internal enum class PlaybackSwitchKind { Forward, Backward, FromTop, FromBottom, Gesture }

internal data class PlaybackSwitch(
    val bvid: String,
    val cid: Long,
    val kind: PlaybackSwitchKind?,
    val cover: String = "",
) {
    fun matches(targetBvid: String, targetCid: Long): Boolean =
        bvid == targetBvid && (cid <= 0L || cid == targetCid)
}

internal fun playbackStep(forward: Boolean): PlaybackSwitchKind =
    if (forward) PlaybackSwitchKind.Forward else PlaybackSwitchKind.Backward
