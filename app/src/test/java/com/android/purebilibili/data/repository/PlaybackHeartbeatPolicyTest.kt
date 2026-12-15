package com.android.purebilibili.data.repository

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class PlaybackHeartbeatPolicyTest {

    @Test
    fun `heartbeat fields use official mobile form shape`() {
        val fields = buildPlaybackHeartbeatFields(
            aid = 123L,
            cid = 456L,
            mid = 789L,
            positionSec = 30L,
            actualPlayedSec = 25L,
            startTsSec = 1_700_000_000L,
            videoDurationSec = 300L,
            maxProgressSec = 35L,
            session = "session-1",
            csrf = "csrf-token",
            trackId = "all_0.router-pegasus-1-2.3.4",
        )

        assertEquals("123", fields["aid"])
        assertEquals("456", fields["cid"])
        assertEquals("789", fields["mid"])
        assertEquals("30", fields["last_play_progress_time"])
        assertEquals("35", fields["max_play_progress_time"])
        assertEquals("25", fields["played_time"])
        assertEquals("25", fields["actual_played_time"])
        assertEquals("25", fields["total_time"])
        assertEquals("0", fields["paused_time"])
        assertEquals("300", fields["video_duration"])
        assertEquals("1700000000", fields["start_ts"])
        assertEquals("session-1", fields["session"])
        assertEquals("3", fields["type"])
        assertEquals("0", fields["sub_type"])
        assertEquals("0", fields["sid"])
        assertEquals("0", fields["epid"])
        assertEquals("6", fields["from"])
        assertEquals("main.videodetail.0.0", fields["spmid"])
        assertEquals("2", fields["is_audio_play"])
        assertEquals("all_0.router-pegasus-1-2.3.4", fields["track_id"])
        assertEquals("csrf-token", fields["csrf"])
        assertFalse(fields.containsKey("real_played_time"))
        assertFalse(fields.containsKey("realtime"))
        assertFalse(fields.containsKey("bvid"))
    }

    @Test
    fun `initial heartbeat resolves initial play type and omits unknown ids`() {
        val fields = buildPlaybackHeartbeatFields(
            aid = 0L,
            cid = 456L,
            mid = null,
            positionSec = -1L,
            actualPlayedSec = -1L,
            startTsSec = -1L,
            csrf = "",
        )

        assertFalse(fields.containsKey("aid"))
        assertFalse(fields.containsKey("mid"))
        assertFalse(fields.containsKey("csrf"))
        assertFalse(fields.containsKey("track_id"))
        assertEquals("0", fields["played_time"])
        assertEquals("0", fields["actual_played_time"])
        assertEquals("1", fields["play_type"])
        assertEquals("0", fields["start_ts"])
    }

    @Test
    fun `bangumi heartbeat fields use pgc identifiers and video type`() {
        val fields = buildPlaybackHeartbeatFields(
            aid = 123L,
            cid = 456L,
            mid = 654L,
            positionSec = 60L,
            actualPlayedSec = 60L,
            startTsSec = 1_700_000_000L,
            epid = 789L,
            sid = 987L,
            videoType = 4,
            subType = 1,
            isAudioPlay = true,
        )

        assertEquals("789", fields["epid"])
        assertEquals("987", fields["sid"])
        assertEquals("4", fields["type"])
        assertEquals("1", fields["sub_type"])
        assertEquals("1", fields["is_audio_play"])
    }
}
