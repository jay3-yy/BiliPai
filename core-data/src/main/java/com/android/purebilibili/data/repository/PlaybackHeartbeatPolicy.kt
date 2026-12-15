package com.android.purebilibili.data.repository

import java.util.Locale

fun resolvePlaybackHeartbeatPlayType(
    playedTimeSec: Long,
    realPlayedTimeSec: Long
): Int {
    return if (playedTimeSec <= 0L && realPlayedTimeSec <= 0L) 1 else 0
}

/** 官方 /x/report/heartbeat/mobile 心跳表单。 */
fun buildPlaybackHeartbeatFields(
    aid: Long,
    cid: Long,
    mid: Long?,
    positionSec: Long,
    actualPlayedSec: Long,
    startTsSec: Long,
    epid: Long = 0L,
    sid: Long = 0L,
    videoType: Int = 3,
    subType: Int? = null,
    videoDurationSec: Long = 0L,
    maxProgressSec: Long = 0L,
    session: String = "",
    csrf: String = "",
    trackId: String = "",
    isAudioPlay: Boolean = false,
): Map<String, String> {
    val safePositionSec = positionSec.coerceAtLeast(0L)
    val safeActualPlayedSec = actualPlayedSec.coerceAtLeast(0L)
    val safeMaxProgressSec = maxOf(maxProgressSec, safePositionSec)
    return buildMap {
        put("start_ts", startTsSec.coerceAtLeast(0L).toString())
        session.takeIf { it.isNotBlank() }?.let { put("session", it) }
        mid?.takeIf { it > 0L }?.let { put("mid", it.toString()) }
        aid.takeIf { it > 0L }?.let { put("aid", it.toString()) }
        cid.takeIf { it > 0L }?.let { put("cid", it.toString()) }
        put("sid", sid.coerceAtLeast(0L).toString())
        put("epid", epid.coerceAtLeast(0L).toString())
        put("type", videoType.toString())
        put("sub_type", (subType ?: 0).coerceAtLeast(0).toString())
        put("video_duration", videoDurationSec.coerceAtLeast(0L).toString())
        put("total_time", safeActualPlayedSec.toString())
        put("paused_time", "0")
        put("played_time", safeActualPlayedSec.toString())
        put("actual_played_time", safeActualPlayedSec.toString())
        put("last_play_progress_time", safePositionSec.toString())
        put("max_play_progress_time", safeMaxProgressSec.toString())
        put(
            "play_type",
            resolvePlaybackHeartbeatPlayType(
                playedTimeSec = safePositionSec,
                realPlayedTimeSec = safeActualPlayedSec
            ).toString()
        )
        put("from", "6")
        put("spmid", "main.videodetail.0.0")
        put("cur_language", Locale.getDefault().toLanguageTag())
        put("is_audio_play", if (isAudioPlay) "1" else "2")
        trackId.takeIf { it.isNotBlank() }?.let { put("track_id", it) }
        csrf.takeIf { it.isNotBlank() }?.let { put("csrf", it) }
    }
}
