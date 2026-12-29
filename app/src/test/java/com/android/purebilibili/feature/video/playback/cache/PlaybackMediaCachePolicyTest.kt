package com.android.purebilibili.feature.video.playback.cache

import com.android.purebilibili.core.player.DEFAULT_PLAYBACK_MEDIA_CACHE_LIMIT_MB
import com.android.purebilibili.core.player.PlaybackMediaCacheStats
import com.android.purebilibili.core.player.buildPlaybackCacheKey
import com.android.purebilibili.core.player.resolvePlaybackMediaCacheMaxBytes
import com.android.purebilibili.core.player.shouldUsePlaybackMediaCache
import com.android.purebilibili.feature.video.state.resolvePlayerBufferPolicy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlaybackMediaCachePolicyTest {

    @Test
    fun cacheKeyPrefersExplicitKey() {
        val uri = "https://upos-sz-mirrorcos.bilivideo.com/video.m4s?deadline=1&sig=abc"

        assertEquals(
            "explicit-video-key",
            buildPlaybackCacheKey(rawUri = uri, explicitKey = "explicit-video-key")
        )
    }

    @Test
    fun cacheKeyDropsSignedQueryForHttpMediaUrl() {
        val first = "https://upos-sz-mirrorcos.bilivideo.com/path/video.m4s?deadline=1&sig=abc"
        val second = "https://upos-sz-mirrorcos.bilivideo.com/path/video.m4s?deadline=2&sig=def"

        assertEquals(
            buildPlaybackCacheKey(rawUri = first, explicitKey = null),
            buildPlaybackCacheKey(rawUri = second, explicitKey = null)
        )
        assertEquals(
            "https://upos-sz-mirrorcos.bilivideo.com/path/video.m4s",
            buildPlaybackCacheKey(rawUri = first, explicitKey = null)
        )
    }

    @Test
    fun cacheKeySharesSameUpgcxcodeTrackAcrossBilibiliCdnMirrors() {
        val cosMirror = "https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/12/34/987654321/987654321-1-30080.m4s?deadline=1&sig=aaa"
        val ossMirror = "https://upos-sz-estgoss.bilivideo.com/upgcxcode/12/34/987654321/987654321-1-30080.m4s?deadline=2&sig=bbb"
        val akamaiMirror = "https://upos-hz-mirrorakam.akamaized.net/upgcxcode/12/34/987654321/987654321-1-30080.m4s?deadline=3&sig=ccc"
        val differentTrack = "https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/12/34/987654321/987654321-1-30280.m4s?deadline=1&sig=aaa"

        val cosKey = buildPlaybackCacheKey(rawUri = cosMirror, explicitKey = null)
        assertEquals(cosKey, buildPlaybackCacheKey(rawUri = ossMirror, explicitKey = null))
        assertEquals(cosKey, buildPlaybackCacheKey(rawUri = akamaiMirror, explicitKey = null))
        assertTrue(cosKey != buildPlaybackCacheKey(rawUri = differentTrack, explicitKey = null))
    }

    @Test
    fun cacheKeyKeepsDifferentPathsSeparate() {
        val video = "https://upos-sz-mirrorcos.bilivideo.com/video/track.m4s?sig=abc"
        val audio = "https://upos-sz-mirrorcos.bilivideo.com/audio/track.m4s?sig=abc"

        assertTrue(
            buildPlaybackCacheKey(rawUri = video, explicitKey = null) !=
                buildPlaybackCacheKey(rawUri = audio, explicitKey = null)
        )
    }

    @Test
    fun cacheKeyFallsBackToStringForHostlessUri() {
        val uri = "content://media/external/video/media/42"

        assertEquals(
            "content://media/external/video/media/42",
            buildPlaybackCacheKey(rawUri = uri, explicitKey = null)
        )
    }

    @Test
    fun playbackMediaCacheOnlyAppliesToHttpStreams() {
        assertTrue(shouldUsePlaybackMediaCache("https://example.com/video.m4s"))
        assertTrue(shouldUsePlaybackMediaCache("http://example.com/video.m4s"))
        assertFalse(shouldUsePlaybackMediaCache("file:///tmp/local.mpd"))
        assertFalse(shouldUsePlaybackMediaCache("content://media/external/video/media/42"))
    }

    @Test
    fun playbackMediaCacheMaxBytes_usesConfigurableLimitAndComputesHitRate() {
        assertEquals(
            DEFAULT_PLAYBACK_MEDIA_CACHE_LIMIT_MB.toLong() * 1024L * 1024L,
            resolvePlaybackMediaCacheMaxBytes()
        )
        assertEquals(128L * 1024L * 1024L, resolvePlaybackMediaCacheMaxBytes(64))
        assertEquals(512L * 1024L * 1024L, resolvePlaybackMediaCacheMaxBytes(512))
        assertEquals(1024L * 1024L * 1024L, resolvePlaybackMediaCacheMaxBytes(4096))

        assertNull(PlaybackMediaCacheStats(upstreamBytes = 0L, cachedBytes = 0L, ignoredCount = 0).hitRatePercent)
        assertEquals(
            75,
            PlaybackMediaCacheStats(upstreamBytes = 250L, cachedBytes = 750L, ignoredCount = 0).hitRatePercent
        )

        val normalPolicy = resolvePlayerBufferPolicy(isOnWifi = true, isLowRamDevice = false)
        val lowRamPolicy = resolvePlayerBufferPolicy(isOnWifi = true, isLowRamDevice = true)
        assertEquals(15_000, normalPolicy.backBufferMs)
        assertEquals(5_000, lowRamPolicy.backBufferMs)
    }

}
