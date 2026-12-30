package com.android.purebilibili.feature.story

import com.android.purebilibili.core.network.AppSignUtils
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.data.repository.buildSignedStoryFeedParams
import com.android.purebilibili.data.repository.shouldFallbackStoryToPersonalizedHome
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StoryFeedRequestPolicyTest {

    @Test
    fun signedStoryParamsAttachAccessKeyAndPlatformAppKey() {
        val androidParams = buildSignedStoryFeedParams(
            displayId = 1,
            pageSize = 20,
            accessToken = "tok_android",
            accessTokenPlatform = TokenManager.ACCESS_TOKEN_PLATFORM_ANDROID,
            timestampSec = 1_700_000_000L,
        )
        assertEquals("tok_android", androidParams["access_key"])
        assertEquals(AppSignUtils.ANDROID_APP_KEY, androidParams["appkey"])
        assertEquals("android", androidParams["mobi_app"])
        assertEquals("true", androidParams["pull"])
        assertTrue(!androidParams["sign"].isNullOrBlank())

        val hdParams = buildSignedStoryFeedParams(
            displayId = 2,
            pageSize = 15,
            accessToken = "tok_hd",
            accessTokenPlatform = TokenManager.ACCESS_TOKEN_PLATFORM_ANDROID_HD,
            timestampSec = 1_700_000_000L,
        )
        assertEquals("tok_hd", hdParams["access_key"])
        assertEquals(AppSignUtils.ANDROID_HD_APP_KEY, hdParams["appkey"])
        assertEquals("android_hd", hdParams["mobi_app"])
        assertEquals("false", hdParams["pull"])
        assertTrue(!hdParams["sign"].isNullOrBlank())

        val tvParams = buildSignedStoryFeedParams(
            displayId = 3,
            pageSize = 20,
            aid = 12345L,
            bvid = "BV1xx411c7mD",
            accessToken = "tok_tv",
            accessTokenPlatform = TokenManager.ACCESS_TOKEN_PLATFORM_TV,
            timestampSec = 1_700_000_000L,
        )
        assertEquals("tok_tv", tvParams["access_key"])
        assertEquals(AppSignUtils.TV_APP_KEY, tvParams["appkey"])
        assertEquals("12345", tvParams["aid"])
        assertEquals("BV1xx411c7mD", tvParams["bvid"])
        assertTrue(!tvParams["sign"].isNullOrBlank())
    }

    @Test
    fun guestStoryParamsOmitAccessKeyAndStillSign() {
        val guestParams = buildSignedStoryFeedParams(
            displayId = 1,
            pageSize = 20,
            accessToken = null,
            timestampSec = 1_700_000_000L,
        )
        assertNull(guestParams["access_key"])
        assertEquals(AppSignUtils.ANDROID_APP_KEY, guestParams["appkey"])
        assertTrue(!guestParams["sign"].isNullOrBlank())
    }

    @Test
    fun webOnlyLoggedInRecommendationFallsBackToPersonalizedHomeFeed() {
        assertTrue(
            shouldFallbackStoryToPersonalizedHome(
                accessToken = null,
                hasWebLogin = true,
                aid = 0L,
                bvid = "",
            )
        )
        assertFalse(
            shouldFallbackStoryToPersonalizedHome(
                accessToken = "tok_valid",
                hasWebLogin = true,
                aid = 0L,
                bvid = "",
            )
        )
        assertFalse(
            shouldFallbackStoryToPersonalizedHome(
                accessToken = null,
                hasWebLogin = false,
                aid = 0L,
                bvid = "",
            )
        )
        assertFalse(
            shouldFallbackStoryToPersonalizedHome(
                accessToken = null,
                hasWebLogin = true,
                aid = 0L,
                bvid = "BV1xx411c7mD",
            )
        )
    }
}
