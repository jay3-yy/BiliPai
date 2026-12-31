package com.android.purebilibili.core.plugin.bpx

import com.android.purebilibili.core.plugin.js.BiliPaiJsMediaStream
import com.android.purebilibili.core.plugin.js.ExternalMediaBpxResolver
import com.android.purebilibili.core.plugin.js.ExternalMediaLaunchStore
import com.android.purebilibili.core.plugin.js.ExternalMediaPlaylistItem
import com.android.purebilibili.core.plugin.js.ExternalMediaStream
import com.android.purebilibili.feature.plugin.js.findActiveInlineSubtitleText
import com.android.purebilibili.feature.plugin.js.isStreamExpired
import com.android.purebilibili.feature.plugin.js.resolveExternalMediaMimeType
import com.android.purebilibili.feature.plugin.js.resolveExternalSubtitleMimeType
import com.android.purebilibili.feature.plugin.js.resolveNextPlaylistIndex
import com.android.purebilibili.feature.plugin.js.shouldAttemptAutoReResolve
import java.net.InetAddress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BpxUniversalExternalMediaPolicyTest {

    @Test
    fun wildcardNetworkDomains_allowPublicSubdomainsAndRejectAbuse() {
        assertTrue(BpxNetworkGuard.isValidNetworkDomainPattern("*.googlevideo.com"))
        assertTrue(BpxNetworkGuard.isValidNetworkDomainPattern("*.ytimg.com"))
        assertTrue(BpxNetworkGuard.isValidNetworkDomainPattern("youtubei.googleapis.com"))

        // Reject overly broad wildcards, public suffixes, IP literals, and private hosts
        assertFalse(BpxNetworkGuard.isValidNetworkDomainPattern("*"))
        assertFalse(BpxNetworkGuard.isValidNetworkDomainPattern("*.com"))
        assertFalse(BpxNetworkGuard.isValidNetworkDomainPattern("*.com.cn"))
        assertFalse(BpxNetworkGuard.isValidNetworkDomainPattern("*.*.example.com"))
        assertFalse(BpxNetworkGuard.isValidNetworkDomainPattern("*.local"))
        assertFalse(BpxNetworkGuard.isValidNetworkDomainPattern("*.127.0.0.1"))

        val publicAddr = arrayOf(InetAddress.getByName("142.250.190.46"))
        val allowed = setOf("*.googlevideo.com", "youtubei.googleapis.com")
        val matched = BpxNetworkGuard.validateUrl(
            rawUrl = "https://rr3---sn-a5mekn6z.googlevideo.com/videoplayback",
            allowedDomains = allowed,
            resolveAddresses = { publicAddr },
        )
        assertEquals("rr3---sn-a5mekn6z.googlevideo.com", matched.host)

        // Exact domain does not match arbitrary subdomain
        assertFailsWith<SecurityException> {
            BpxNetworkGuard.validateUrl(
                rawUrl = "https://evil.youtubei.googleapis.com/v1",
                allowedDomains = allowed,
                resolveAddresses = { publicAddr },
            )
        }
        // Suffix spoofing must not match *.googlevideo.com
        assertFailsWith<SecurityException> {
            BpxNetworkGuard.validateUrl(
                rawUrl = "https://fakegooglevideo.com/videoplayback",
                allowedDomains = allowed,
                resolveAddresses = { publicAddr },
            )
        }
    }

    @Test
    fun validateMediaUrl_allowsPublicHttpAndHttpsAndBlocksLocalOrPrivateTargets() {
        assertEquals(
            "stream.example.org",
            BpxNetworkGuard.validateMediaUrl("https://stream.example.org/live/cctv1.m3u8").host,
        )
        assertEquals(
            "live.example.org",
            BpxNetworkGuard.validateMediaUrl("http://live.example.org/channel/1.flv").host,
        )

        assertFailsWith<IllegalArgumentException> { BpxNetworkGuard.validateMediaUrl("file:///etc/hosts") }
        assertFailsWith<IllegalArgumentException> { BpxNetworkGuard.validateMediaUrl("https://user:pass@stream.example.org/a.m3u8") }
        assertFailsWith<SecurityException> { BpxNetworkGuard.validateMediaUrl("http://127.0.0.1:8080/live.m3u8") }
        assertFailsWith<SecurityException> { BpxNetworkGuard.validateMediaUrl("http://192.168.1.5/iptv.m3u8") }
        assertFailsWith<SecurityException> { BpxNetworkGuard.validateMediaUrl("https://router.local/stream.m3u8") }
    }

    @Test
    fun offlineCodec_requiresExternalPlaybackPermissionForMediaDetailAndResolveSlots() {
        val missingPermissionSrc = """
            globalThis.BPX = {
              manifest: {
                bpxVersion: 2,
                id: "community.test.media_no_perm",
                name: "Missing Perm",
                version: "1.0.0",
                author: { name: "Tester" },
                mounts: [
                  { slot: "media.resolve", id: "main", title: "解析" }
                ]
              },
              handlers: { resolveMedia() { return { streams: [] }; } }
            };
        """.trimIndent()
        assertTrue(BpxOfflineCodec.parseBpxSource(missingPermissionSrc).isFailure)

        val validSrc = """
            globalThis.BPX = {
              manifest: {
                bpxVersion: 2,
                id: "community.test.media_universal",
                name: "Universal Media",
                version: "1.0.0",
                author: { name: "Tester" },
                mounts: [
                  { slot: "channel.feed", id: "feed", title: "频道" },
                  { slot: "media.detail", id: "detail", title: "详情" },
                  { slot: "media.resolve", id: "resolve", title: "解析" }
                ],
                permissions: {
                  externalPlayback: true,
                  networkDomains: ["*.googlevideo.com", "youtubei.googleapis.com"]
                }
              },
              handlers: {
                loadChannelFeed() { return { items: [] }; },
                loadMediaDetail() { return { title: "Demo" }; },
                resolveMedia() { return { streams: [{ url: "https://cdn.example.com/a.m3u8" }] }; }
              }
            };
        """.trimIndent()
        val parsed = BpxOfflineCodec.parseBpxSource(validSrc).getOrThrow()
        assertTrue(parsed.manifest.permissions.externalPlayback)
        assertEquals(3, parsed.manifest.mounts.size)
    }

    @Test
    fun mediaContractValidators_enforceExternalPlaybackAndDualAudioStreamSafety() {
        val denied = BpxPermissions(externalPlayback = false, networkDomains = listOf("cdn.example.com"))
        assertFailsWith<IllegalArgumentException> {
            denied.checkFeedItems(
                listOf(BpxFeedItem(title = "CCTV-1", mediaId = "cctv1", playable = true))
            )
        }

        val granted = BpxPermissions(externalPlayback = true)
        granted.checkMediaResolve(
            BpxMediaResolveResult(
                title = "4K DASH Demo",
                streams = listOf(
                    BpxMediaStream(
                        id = "4k",
                        title = "4K60",
                        url = "https://rr1.googlevideo.com/videoplayback?mime=video",
                        audioUrl = "https://rr1.googlevideo.com/videoplayback?mime=audio",
                        mimeType = "video/mp4",
                    )
                ),
                subtitles = listOf(
                    BpxMediaSubtitleTrack(
                        id = "zh",
                        label = "简体中文",
                        url = "https://subs.example.org/demo.vtt",
                    )
                ),
            )
        )

        // Private audioUrl in dual-stream must be blocked
        assertFailsWith<SecurityException> {
            granted.checkMediaResolve(
                BpxMediaResolveResult(
                    streams = listOf(
                        BpxMediaStream(
                            url = "https://cdn.example.org/video.mp4",
                            audioUrl = "http://10.0.0.2/audio.m4a",
                        )
                    )
                )
            )
        }
    }

    @Test
    fun playbackPolicyAndLaunchStore_handleDashHlsSubtitlesPlaylistAndLegacyCompat() {
        assertEquals("application/x-mpegURL", resolveExternalMediaMimeType("https://a.test/live/index.m3u8?token=1"))
        assertEquals("application/dash+xml", resolveExternalMediaMimeType("https://a.test/manifest.mpd"))
        assertEquals("video/x-flv", resolveExternalMediaMimeType("https://a.test/stream", "flv"))
        assertEquals("application/x-subrip", resolveExternalSubtitleMimeType("https://a.test/sub.srt"))
        assertEquals("text/vtt", resolveExternalSubtitleMimeType("https://a.test/sub.vtt"))

        val cues = listOf(
            BpxExternalSubtitleCue(fromSec = 1.0, toSec = 4.0, content = "第一句"),
            BpxExternalSubtitleCue(fromSec = 5.0, toSec = 8.0, content = "第二句"),
        )
        assertEquals("第一句", findActiveInlineSubtitleText(cues, 2_500L))
        assertNull(findActiveInlineSubtitleText(cues, 4_500L))

        val playlist = listOf(
            ExternalMediaPlaylistItem(id = "1", title = "Ep 1"),
            ExternalMediaPlaylistItem(id = "2", title = "Ep 2"),
        )
        assertEquals(1, resolveNextPlaylistIndex(playlist, currentIndex = 0, isLive = false))
        assertNull(resolveNextPlaylistIndex(playlist, currentIndex = 1, isLive = false))
        assertNull(resolveNextPlaylistIndex(playlist, currentIndex = 0, isLive = true))

        assertTrue(shouldAttemptAutoReResolve(hasBpxResolver = true, retryCount = 0))
        assertFalse(shouldAttemptAutoReResolve(hasBpxResolver = true, retryCount = 2))
        assertFalse(shouldAttemptAutoReResolve(hasBpxResolver = false, retryCount = 0))

        assertTrue(isStreamExpired(ExternalMediaStream(url = "https://a.test/1.m3u8", expiresAtMs = 1_000L), nowMs = 2_000L))
        assertFalse(isStreamExpired(ExternalMediaStream(url = "https://a.test/1.m3u8", expiresAtMs = 5_000L), nowMs = 2_000L))

        // Verify legacy put() and universal putUniversal() both store cleanly
        val legacyId = ExternalMediaLaunchStore.put(
            title = "Legacy",
            coverUrl = null,
            streams = listOf(BiliPaiJsMediaStream(url = "https://a.test/legacy.m3u8")),
        )
        assertEquals("https://a.test/legacy.m3u8", ExternalMediaLaunchStore.get(legacyId)?.streams?.single()?.url)

        val universalId = ExternalMediaLaunchStore.putUniversal(
            title = "CCTV-1",
            isLive = true,
            playlist = playlist,
            bpxResolver = ExternalMediaBpxResolver("official.template.iptv_live", "live_resolve"),
            mediaId = "cctv1",
        )
        val stored = ExternalMediaLaunchStore.get(universalId)
        assertNotNull(stored)
        assertTrue(stored.isLive)
        assertEquals("official.template.iptv_live", stored.bpxResolver?.extensionId)
    }

    @Test
    fun externalMediaStorePolicy_persistsResumeClearsNearEndAndTogglesFavorites() {
        var state = BpxExternalMediaState()

        // Too short (< 5s) does not pollute resume history
        state = BpxExternalMediaStorePolicy.recordProgress(
            state,
            BpxMediaProgressRecord(
                extensionId = "ext.anime",
                mediaId = "ep1",
                title = "第 1 话",
                positionMs = 3_000L,
                durationMs = 1_400_000L,
                updatedAtMs = 100L,
            ),
        )
        assertNull(BpxExternalMediaStorePolicy.resolveResumePositionMs(state, "ext.anime", "ep1"))

        // Mid-episode progress persists
        state = BpxExternalMediaStorePolicy.recordProgress(
            state,
            BpxMediaProgressRecord(
                extensionId = "ext.anime",
                mediaId = "ep1",
                episodeId = "s1e1",
                title = "第 1 话",
                positionMs = 320_000L,
                durationMs = 1_400_000L,
                updatedAtMs = 200L,
            ),
        )
        assertEquals(320_000L, BpxExternalMediaStorePolicy.resolveResumePositionMs(state, "ext.anime", "ep1", "s1e1"))

        // >= 95% watched clears resume entry
        state = BpxExternalMediaStorePolicy.recordProgress(
            state,
            BpxMediaProgressRecord(
                extensionId = "ext.anime",
                mediaId = "ep1",
                episodeId = "s1e1",
                title = "第 1 话",
                positionMs = 1_350_000L,
                durationMs = 1_400_000L,
                updatedAtMs = 300L,
            ),
        )
        assertNull(BpxExternalMediaStorePolicy.resolveResumePositionMs(state, "ext.anime", "ep1", "s1e1"))

        // Favorites toggle & extension uninstall cleanup
        val fav = BpxFavoriteMediaItem(
            extensionId = "ext.live",
            itemId = "cctv1",
            mediaId = "cctv1",
            title = "CCTV-1 综合",
            isLive = true,
            savedAtMs = 400L,
        )
        val (afterAdd, added) = BpxExternalMediaStorePolicy.toggleFavorite(state, fav)
        assertTrue(added)
        assertTrue(BpxExternalMediaStorePolicy.isFavorite(afterAdd, "ext.live", "cctv1"))

        val cleaned = BpxExternalMediaStorePolicy.clearExtension(afterAdd, "ext.live")
        assertFalse(BpxExternalMediaStorePolicy.isFavorite(cleaned, "ext.live", "cctv1"))
    }
}
