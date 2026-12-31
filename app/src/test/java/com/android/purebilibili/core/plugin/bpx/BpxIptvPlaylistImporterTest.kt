package com.android.purebilibili.core.plugin.bpx

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BpxIptvPlaylistImporterTest {

    @Test
    fun parseIptvPlaylist_parsesM3uMergesDuplicateChannelsAndDropsUnsafeUrls() {
        val m3u = """
            #EXTM3U
            #EXTINF:-1 tvg-id="cctv1" tvg-name="CCTV1" tvg-logo="https://img.example.com/cctv1.png" group-title="央视频道",CCTV-1 综合
            https://stream.example.com/cctv1/main.m3u8
            #EXTINF:-1 tvg-logo="http://192.168.1.1/bad-logo.png" group-title="央视频道",CCTV-1 综合
            https://stream.example.com/cctv1/backup.m3u8${'$'}高清
            #EXTINF:-1 group-title="测试",本地内网流
            http://127.0.0.1:8080/live.m3u8
            #EXTINF:-1 group-title="测试",组播协议
            rtp://239.0.0.1:5140
            #EXTINF:-1 group-title="卫视频道",湖南卫视
            http://cdn.example.net/hunan/live.flv
        """.trimIndent()

        val parsed = BpxIptvPlaylistImporter.parseIptvPlaylist(m3u)
        assertEquals(2, parsed.channels.size)
        assertEquals(2, parsed.skippedInvalidCount)

        val cctv1 = parsed.channels[0]
        assertEquals("CCTV-1 综合", cctv1.name)
        assertEquals("央视频道", cctv1.group)
        assertEquals("https://img.example.com/cctv1.png", cctv1.logo)
        assertEquals(2, cctv1.streams.size)
        assertEquals("https://stream.example.com/cctv1/main.m3u8", cctv1.streams[0].url)
        assertEquals("https://stream.example.com/cctv1/backup.m3u8", cctv1.streams[1].url)
        assertEquals("高清", cctv1.streams[1].tag)

        val hunan = parsed.channels[1]
        assertEquals("湖南卫视", hunan.name)
        assertEquals("卫视频道", hunan.group)
    }

    @Test
    fun parseIptvPlaylist_parsesVbskycnStyleTxtWithGenreAndMultiLineHash() {
        val txt = """
            央视频道,#genre#
            CCTV1,https://v4.example.com/cctv1.m3u8${'$'}IPv4#https://v6.example.com/cctv1.m3u8${'$'}IPv6
            CCTV2,http://10.0.0.2/internal.ts#https://v4.example.com/cctv2/stream
            卫视频道,#genre#
            江苏卫视,https://v4.example.com/js.flv
        """.trimIndent()

        val parsed = BpxIptvPlaylistImporter.parseIptvPlaylist(txt)
        assertEquals(3, parsed.channels.size)
        assertEquals(1, parsed.skippedInvalidCount)

        val cctv1 = parsed.channels[0]
        assertEquals("央视频道", cctv1.group)
        assertEquals("CCTV1", cctv1.name)
        assertEquals(2, cctv1.streams.size)
        assertEquals("IPv4", cctv1.streams[0].tag)
        assertEquals("IPv6", cctv1.streams[1].tag)

        val cctv2 = parsed.channels[1]
        assertEquals(1, cctv2.streams.size)
        assertEquals("https://v4.example.com/cctv2/stream", cctv2.streams[0].url)

        val js = parsed.channels[2]
        assertEquals("卫视频道", js.group)
        assertEquals("江苏卫视", js.name)
    }

    @Test
    fun buildSubscriptionPreview_validatesHttpsAndProducesValidBpxV2Package() {
        val res = BpxIptvPlaylistImporter.buildSubscriptionPreview(
            primaryUrl = "https://live.zbds.top/tv/iptv4.m3u",
            backupUrl = "https://live.zbds.top/tv/iptv6.m3u",
            customName = "我的直播源",
        )
        assertTrue(res.isSuccess, "Expected valid BPX preview: ${res.exceptionOrNull()}")
        val pkg = res.getOrThrow()
        assertEquals(2, pkg.manifest.bpxVersion)
        assertEquals("js", pkg.format)
        assertEquals("我的直播源", pkg.manifest.name)
        assertTrue(pkg.manifest.permissions.externalPlayback)
        assertTrue(pkg.manifest.permissions.userDomains)
        assertTrue(pkg.manifest.permissions.storage)
        assertEquals(
            setOf("live.zbds.top"),
            BpxSettingsPolicy.extractAuthorizedUserDomains(pkg.manifest.settings, emptyMap()),
        )

        val rejectedHttp = BpxIptvPlaylistImporter.buildSubscriptionPreview(
            primaryUrl = "http://live.zbds.top/tv/iptv4.m3u",
        )
        assertTrue(rejectedHttp.isFailure)
    }

    @Test
    fun buildLocalOfflinePreview_createsZeroNetworkPermissionPackageAndRespectsSizeBudget() {
        val sb = StringBuilder("测试分组,#genre#\n")
        for (i in 1..60) {
            sb.append("频道").append(i).append(",https://cdn.example.com/live/ch_").append(i).append(".m3u8\n")
        }

        val res = BpxIptvPlaylistImporter.buildLocalOfflinePreview(
            rawText = sb.toString(),
            displayName = "离线测试源",
        )
        assertTrue(res.isSuccess, "Expected valid local BPX preview: ${res.exceptionOrNull()}")
        val pkg = res.getOrThrow()
        assertEquals(2, pkg.manifest.bpxVersion)
        assertEquals("离线测试源", pkg.manifest.name)
        assertTrue(pkg.manifest.permissions.externalPlayback)
        assertFalse(pkg.manifest.permissions.userDomains)
        assertTrue(pkg.manifest.permissions.networkDomains.isEmpty())
        assertTrue(pkg.rawSource.toByteArray(Charsets.UTF_8).size <= MAX_BPX_SOURCE_BYTES)
    }
}
