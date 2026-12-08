package com.android.purebilibili.core.network.cdn

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CdnUrlClassifierTest {

    @Test
    fun `inferGeoFromUrls identifies overseas and mainland playurl batches`() {
        assertEquals(
            InferredNetworkGeo.OVERSEAS,
            CdnUrlClassifier.inferGeoFromUrls(
                listOf("https://upos-hz-mirrorakam.akamaized.net/upgcxcode/1/video.m4s?hdnts=a")
            ),
        )
        assertEquals(
            InferredNetworkGeo.OVERSEAS,
            CdnUrlClassifier.inferGeoFromUrls(
                listOf("https://upos-sz-mirrorcf1ov.bilivideo.com/upgcxcode/1/video.m4s?sig=a")
            ),
        )
        assertEquals(
            InferredNetworkGeo.MAINLAND,
            CdnUrlClassifier.inferGeoFromUrls(
                listOf("https://upos-sz-mirrorali.bilivideo.com/upgcxcode/1/video.m4s?sig=a")
            ),
        )
    }

    @Test
    fun `all-PCDN fallback uses region-aware fallback host and preserves szbdyd upstream`() {
        val mcdn = "https://123.45.67.89:8082/upgcxcode/01/02/video.m4s?os=mcdn&sig=ok"
        assertEquals(
            "https://upos-sz-mirroraliov.bilivideo.com/upgcxcode/01/02/video.m4s?os=mcdn&sig=ok",
            CdnUrlClassifier.selectPreferredMediaUrl(mcdn, emptyList(), geoHint = InferredNetworkGeo.OVERSEAS),
        )
        assertEquals(
            "https://upos-sz-mirrorali.bilivideo.com/upgcxcode/01/02/video.m4s?os=mcdn&sig=ok",
            CdnUrlClassifier.selectPreferredMediaUrl(mcdn, emptyList(), geoHint = InferredNetworkGeo.MAINLAND),
        )

        val szbdyd = "http://xy1x2.mcdn.szbdyd.com:8080/upgcxcode/01/02/video.m4s?xy_usource=upos-sz-mirrorhw.bilivideo.com%3A443&sig=ok"
        assertEquals(
            "https://upos-sz-mirrorhw.bilivideo.com/upgcxcode/01/02/video.m4s?xy_usource=upos-sz-mirrorhw.bilivideo.com%3A443&sig=ok",
            CdnUrlClassifier.selectPreferredMediaUrl(szbdyd, emptyList()),
        )
    }

    @Test
    fun `collectOrderedDashBaseUrls keeps distinct non-risky mirrors and caps list`() {
        val urls = CdnUrlClassifier.collectOrderedDashBaseUrls(
            primaryUrl = "https://upos-sz-mirroraliov.bilivideo.com/upgcxcode/1/v.m4s?a=1",
            baseUrl = "https://1.2.3.4:8082/upgcxcode/1/v.m4s?os=mcdn",
            backupUrls = listOf(
                "https://upos-sz-mirrorcf1ov.bilivideo.com/upgcxcode/1/v.m4s?a=2",
                "https://upos-sz-mirrorcf1ov.bilivideo.com/upgcxcode/1/v.m4s?a=dup-host",
                "https://upos-sz-mirrorhwov.bilivideo.com/upgcxcode/1/v.m4s?a=3",
                "https://upos-sz-mirrorcosov.bilivideo.com/upgcxcode/1/v.m4s?a=4",
            ),
        )
        assertEquals(
            listOf(
                "https://upos-sz-mirroraliov.bilivideo.com/upgcxcode/1/v.m4s?a=1",
                "https://upos-sz-mirrorcf1ov.bilivideo.com/upgcxcode/1/v.m4s?a=2",
                "https://upos-sz-mirrorhwov.bilivideo.com/upgcxcode/1/v.m4s?a=3",
            ),
            urls,
        )
    }

    @Test
    fun `catalog includes cf1ov and akamai http3 hints`() {
        assertTrue(CdnNodeCatalog.overseasPoolHosts.contains("upos-sz-mirrorcf1ov.bilivideo.com"))
        assertTrue(CdnNodeCatalog.overseasPoolHosts.contains("upos-sz-mirrorhwov.bilivideo.com"))
        assertTrue(CdnNodeCatalog.http3HintHosts.contains(CdnNodeCatalog.AKAMAI_HOST))
        assertFalse(CdnNodeCatalog.findById("akamai")!!.supportsHostRewrite)
    }
}
