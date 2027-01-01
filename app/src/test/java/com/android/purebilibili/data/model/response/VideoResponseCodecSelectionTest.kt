package com.android.purebilibili.data.model.response

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class VideoResponseCodecSelectionTest {

    @Test
    fun `getBestVideo falls back to second preferred codec when primary unavailable`() {
        val dash = Dash(
            video = listOf(
                DashVideo(id = 80, baseUrl = "https://example.com/avc.m4s", codecs = "avc1"),
                DashVideo(id = 80, baseUrl = "https://example.com/av1.m4s", codecs = "av01")
            )
        )

        val selected = dash.getBestVideo(
            targetQn = 80,
            preferCodec = "hev1",
            secondPreferCodec = "av01",
            isHevcSupported = true,
            isAv1Supported = true
        )

        assertNotNull(selected)
        assertEquals("av01", selected.codecs)
    }

    @Test
    fun `AV1 decoder fallback does not select failed HEVC again when AV1 is unavailable`() {
        val dash = Dash(
            video = listOf(
                DashVideo(id = 80, baseUrl = "https://example.com/hevc.m4s", codecs = "hev1"),
                DashVideo(id = 80, baseUrl = "https://example.com/avc.m4s", codecs = "avc1")
            )
        )

        val selected = dash.getBestVideo(
            targetQn = 80,
            preferCodec = "av01",
            secondPreferCodec = "avc1",
            isHevcSupported = true,
            isAv1Supported = true
        )

        assertNotNull(selected)
        assertEquals("avc1", selected.codecs)
    }

    @Test
    fun `getBestVideo prefers lower bitrate when quality and codec are equivalent`() {
        val dash = Dash(
            video = listOf(
                DashVideo(
                    id = 80,
                    baseUrl = "https://example.com/1080-hevc-high.m4s",
                    codecs = "hev1",
                    bandwidth = 7_000_000
                ),
                DashVideo(
                    id = 80,
                    baseUrl = "https://example.com/1080-hevc-efficient.m4s",
                    codecs = "hev1",
                    bandwidth = 900_000
                )
            )
        )

        val selected = dash.getBestVideo(
            targetQn = 80,
            preferCodec = "hev1",
            secondPreferCodec = "avc1",
            isHevcSupported = true,
            isAv1Supported = false
        )

        assertNotNull(selected)
        assertEquals("https://example.com/1080-hevc-efficient.m4s", selected.baseUrl)
        assertEquals(900_000, selected.bandwidth)
    }

    @Test
    fun `getValidUrl skips a bcache url on a nonstandard port when a regular backup exists`() {
        val video = DashVideo(
            id = 80,
            baseUrl = "https://upos-sz-mirrorali.bilivideo.com:8082/v1/resource/abc?os=bcache&sign=a",
            backupUrl = listOf(
                "https://cn-example-cm-01-01.bilivideo.com/upgcxcode/abc/video.m4s?os=bcache&sign=b"
            ),
            codecs = "avc1"
        )

        assertEquals(
            "https://cn-example-cm-01-01.bilivideo.com/upgcxcode/abc/video.m4s?os=bcache&sign=b",
            video.getValidUrl()
        )
    }

    @Test
    fun `dash and progressive streams use the same tf fallback and preserve signed query bytes`() {
        val relay = "https://edge.mcdn.bilivideo.cn:8082/v1/resource/video?sign=a%2Fb%2Bc"
        val proxy = "https://proxy-tf-all-ws.bilivideo.com?url=https%3A%2F%2Fedge.mcdn.bilivideo.cn%3A8082%2Fv1%2Fresource%2Fvideo%3Fsign%3Da%252Fb%252Bc"
        val mirror = "https://upos-sz-mirrorali.bilivideo.com/upgcxcode/video.m4s?sign=d"

        assertEquals(proxy, DashVideo(baseUrl = relay).getValidUrl())
        assertEquals(proxy, DashAudio(baseUrl = relay).getValidUrl())
        assertEquals(proxy, Durl(url = relay).getValidUrl())
        assertEquals(proxy, DashVideo(baseUrl = proxy, backupUrl = listOf(relay)).getValidUrl())
        assertEquals(mirror, DashVideo(baseUrl = relay, backupUrl = listOf(mirror)).getValidUrl())
    }

    @Test
    fun `getBestVideo keeps codec preference ahead of bitrate when codecs differ`() {
        val dash = Dash(
            video = listOf(
                DashVideo(
                    id = 80,
                    baseUrl = "https://example.com/1080-avc-low.m4s",
                    codecs = "avc1",
                    bandwidth = 800_000
                ),
                DashVideo(
                    id = 80,
                    baseUrl = "https://example.com/1080-hevc.m4s",
                    codecs = "hev1",
                    bandwidth = 1_200_000
                )
            )
        )

        val selected = dash.getBestVideo(
            targetQn = 80,
            preferCodec = "hev1",
            secondPreferCodec = "avc1",
            isHevcSupported = true,
            isAv1Supported = false
        )

        assertNotNull(selected)
        assertEquals("hev1", selected.codecs)
    }

    @Test
    fun `getBestVideo selects dolby vision dvh1 and dvhe when device supports dolby vision`() {
        val dvh1 = DashVideo(
            id = 126,
            baseUrl = "https://example.com/dv-dvh1.m4s",
            codecs = "dvh1.05.06",
            bandwidth = 12_000_000,
        )
        val dvhe = DashVideo(
            id = 126,
            baseUrl = "https://example.com/dv-dvhe.m4s",
            codecs = "dvhe.05.06",
            bandwidth = 10_000_000,
        )
        val hevcFallback = DashVideo(
            id = 126,
            baseUrl = "https://example.com/dv-hevc.m4s",
            codecs = "hev1.1.6.L150",
            bandwidth = 14_000_000,
        )

        val supportedSelection = Dash(video = listOf(hevcFallback, dvhe)).getBestVideo(
            targetQn = 126,
            preferCodec = "hev1",
            secondPreferCodec = "avc1",
            isHevcSupported = false,
            isAv1Supported = false,
            isDolbyVisionSupported = true,
        )
        assertEquals(dvhe, supportedSelection)

        val preferredDvSelection = Dash(video = listOf(hevcFallback, dvh1)).getBestVideo(
            targetQn = 126,
            preferCodec = "hev1",
            secondPreferCodec = "avc1",
            isHevcSupported = true,
            isAv1Supported = false,
            isDolbyVisionSupported = false,
        )
        assertEquals(hevcFallback, preferredDvSelection)
    }

    @Test
    fun `getBestVideo filters unsupported dolby vision profile per track`() {
        val profile5 = DashVideo(
            id = 126,
            baseUrl = "https://example.com/dv_p5.m4s",
            codecs = "dvh1.05.06",
            bandwidth = 12_000_000,
        )
        val profile8 = DashVideo(
            id = 126,
            baseUrl = "https://example.com/dv_p8.m4s",
            codecs = "dvhe.08.06",
            bandwidth = 14_000_000,
        )
        val hevcFallback = DashVideo(
            id = 126,
            baseUrl = "https://example.com/hevc.m4s",
            codecs = "hev1.2.4.L153.B0",
            bandwidth = 10_000_000,
        )

        // 设备仅支持 Profile 8 时，跳过码率更低的 Profile 5 并选中 Profile 8
        val selectedProfile8 = Dash(video = listOf(profile5, profile8, hevcFallback)).getBestVideo(
            targetQn = 126,
            preferCodec = "dvh1",
            secondPreferCodec = "hev1",
            isHevcSupported = true,
            isAv1Supported = false,
            isDolbyVisionSupported = true,
            isDolbyVisionCodecSupported = { codecs -> codecs.startsWith("dvhe.08") },
        )
        assertEquals(profile8, selectedProfile8)

        // 仅含 Profile 5 且设备不支持 Profile 5 时，回退至 HEVC
        val fallbackToHevc = Dash(video = listOf(profile5, hevcFallback)).getBestVideo(
            targetQn = 126,
            preferCodec = "dvh1",
            secondPreferCodec = "hev1",
            isHevcSupported = true,
            isAv1Supported = false,
            isDolbyVisionSupported = true,
            isDolbyVisionCodecSupported = { codecs -> codecs.startsWith("dvhe.08") },
        )
        assertEquals(hevcFallback, fallbackToHevc)
    }
}
