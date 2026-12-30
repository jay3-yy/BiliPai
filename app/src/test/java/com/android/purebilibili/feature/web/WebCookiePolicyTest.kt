package com.android.purebilibili.feature.web

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WebCookiePolicyTest {
    @Test
    fun writesBilibiliCookiesForHttpsAndThirdPartyIframes() {
        assertEquals(
            "SESSDATA=token; Domain=.bilibili.com; Path=/; Secure; SameSite=None",
            buildBilibiliWebCookie("SESSDATA", "token"),
        )
        assertEquals(
            "SESSDATA=token; Domain=.biligame.com; Path=/; Secure; SameSite=None",
            buildBilibiliWebCookie("SESSDATA", "token", "biligame.com"),
        )
        assertEquals(
            "SESSDATA=; Domain=.bilibili.com; Path=/; Secure; SameSite=None; Max-Age=0",
            buildExpiredBilibiliWebCookie("SESSDATA"),
        )
    }

    @Test
    fun pairsEachCookieDomainWithMatchingHttpsTarget() {
        val entries = buildBilibiliWebCookieEntries(
            cookies = mapOf("SESSDATA" to "token"),
            loginCookieNames = setOf("SESSDATA", "bili_jct"),
        )
        assertEquals(
            listOf(
                BilibiliWebCookieEntry(
                    targetUrl = "https://www.bilibili.com",
                    header = "SESSDATA=token; Domain=.bilibili.com; Path=/; Secure; SameSite=None",
                ),
                BilibiliWebCookieEntry(
                    targetUrl = "https://www.bilibili.com",
                    header = "bili_jct=; Domain=.bilibili.com; Path=/; Secure; SameSite=None; Max-Age=0",
                ),
                BilibiliWebCookieEntry(
                    targetUrl = "https://www.biligame.com",
                    header = "SESSDATA=token; Domain=.biligame.com; Path=/; Secure; SameSite=None",
                ),
                BilibiliWebCookieEntry(
                    targetUrl = "https://www.biligame.com",
                    header = "bili_jct=; Domain=.biligame.com; Path=/; Secure; SameSite=None; Max-Age=0",
                ),
            ),
            entries,
        )
        assertNull(resolveBilibiliWebCookieTarget("bilibili.com/evil"))
        assertNull(buildBilibiliWebCookie("SESSDATA", "token", "bad domain"))
    }

    @Test
    fun rejectsCookieHeaderInjection() {
        assertNull(buildBilibiliWebCookie("SESSDATA", "token; Domain=evil.example"))
        assertNull(buildBilibiliWebCookie("SESSDATA", "token\r\nX-Test: 1"))
        assertNull(buildBilibiliWebCookie("bad name", "token"))
        assertNull(buildExpiredBilibiliWebCookie("bad;name"))
    }

    @Test
    fun enablesThirdPartyCookiesOnlyForBilibiliHttpPages() {
        assertTrue(shouldEnableThirdPartyCookiesForBilibiliPage("https://game.bilibili.com/toy/"))
        assertTrue(shouldEnableThirdPartyCookiesForBilibiliPage("https://www.bilibili.com/h5/"))
        assertTrue(shouldEnableThirdPartyCookiesForBilibiliPage("https://b23.tv/abc"))
        assertFalse(shouldEnableThirdPartyCookiesForBilibiliPage("https://bilibili.com.evil.example/"))
        assertFalse(shouldEnableThirdPartyCookiesForBilibiliPage("bilibili://space/realname/1"))
        assertFalse(shouldEnableThirdPartyCookiesForBilibiliPage(""))
    }

    @Test
    fun onlyToyPagesClaimToBeOpenedInBilibiliApp() {
        val base = "MobileBrowser/1.0"
        val toy = "https://www.bilibili.com/toy/abc/index.html?open_mode=1"
        val toyPerf = "https://www.bilibili.com/toy/abc/index.html?open_mode=1&display_mode=2"
        val square = "https://www.bilibili.com/h5/btoy/square/"
        val normal = "https://www.bilibili.com/video/BV1xx411c7mD"
        val external = "https://example.com/toy/abc/"
        assertTrue(isBilibiliToyPageUrl(toy))
        assertTrue(isBilibiliToyPageUrl("https://www.bilibili.com/toy"))
        assertTrue(isBilibiliToyPageUrl("https://www.bilibili.com/btoy"))
        assertTrue(isBilibiliToyPageUrl("https://www.bilibili.com/btoy/square"))
        assertTrue(isBilibiliToyPageUrl("https://www.bilibili.com/h5/toy"))
        assertTrue(isBilibiliToyPageUrl("https://www.bilibili.com/h5/btoy"))
        assertTrue(isBilibiliToyPageUrl(square))
        assertFalse(isBilibiliToyPageUrl(normal))
        assertFalse(isBilibiliToyPageUrl(external))
        assertFalse(isBilibiliToyPageUrl("https://www.bilibili.com/video/123"))
        assertEquals("$base $BILIBILI_APP_UA_MARKER", resolveBilibiliWebUserAgent(toyPerf, base))
        assertEquals("$base $BILIBILI_APP_UA_MARKER", resolveBilibiliWebUserAgent(square, base))
        assertEquals(base, resolveBilibiliWebUserAgent(toy.replace("/toy/", "/video/"), base))
        assertEquals(base, resolveBilibiliWebUserAgent(normal, base))
        assertEquals(base, resolveBilibiliWebUserAgent(external, base))
    }
}
