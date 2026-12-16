package com.android.purebilibili.feature.space

import com.android.purebilibili.core.network.AppSignUtils
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.data.model.response.SpaceTagItem
import com.android.purebilibili.data.repository.buildUpRealNameRequestParams
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SpaceRealNamePolicyTest {
    @Test
    fun resolvesRealNameMidFromBilibiliUriBeforeUsingFallback() {
        val tag = SpaceTagItem(
            title = "实名信息",
            uri = "bilibili://space/realname/12345?from=space",
            type = "real_name",
        )
        assertEquals(12345L, resolveSpaceRealNameMid(tag, fallbackMid = 99L))
        assertEquals(
            99L,
            resolveSpaceRealNameMid(
                SpaceTagItem(title = "实名信息", type = "real_name"),
                fallbackMid = 99L,
            ),
        )
        assertEquals(
            99L,
            resolveSpaceRealNameMid(
                SpaceTagItem(
                    title = "实名信息",
                    uri = "bilibili://space/realname/not-a-mid",
                    type = "real_name",
                ),
                fallbackMid = 99L,
            ),
        )
        assertNull(
            resolveSpaceRealNameMid(
                SpaceTagItem(title = "IP属地：上海", type = "location"),
                fallbackMid = 99L,
            )
        )
    }

    @Test
    fun signsRealNameLookupWithTheAccessTokenPlatform() {
        val hd = buildUpRealNameRequestParams(
            mid = 42L,
            accessToken = "token",
            accessTokenPlatform = TokenManager.ACCESS_TOKEN_PLATFORM_ANDROID_HD,
            timestampSec = 123L,
        )
        assertEquals("token", hd["access_key"])
        assertEquals("42", hd["up_mid"])
        assertEquals("123", hd["ts"])
        assertEquals(AppSignUtils.ANDROID_HD_APP_KEY, hd["appkey"])
        assertTrue(!hd["sign"].isNullOrBlank())

        val android = buildUpRealNameRequestParams(
            mid = 42L,
            accessToken = "token",
            accessTokenPlatform = TokenManager.ACCESS_TOKEN_PLATFORM_ANDROID,
            timestampSec = 123L,
        )
        assertEquals(AppSignUtils.ANDROID_APP_KEY, android["appkey"])
    }
}
