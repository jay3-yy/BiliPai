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
            "SESSDATA=; Domain=.bilibili.com; Path=/; Secure; SameSite=None; Max-Age=0",
            buildExpiredBilibiliWebCookie("SESSDATA"),
        )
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
}
