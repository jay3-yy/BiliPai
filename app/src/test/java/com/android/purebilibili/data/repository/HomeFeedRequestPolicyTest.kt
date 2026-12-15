package com.android.purebilibili.data.repository

import com.android.purebilibili.core.network.AppSignUtils
import com.android.purebilibili.core.store.HomeFeedCardStyle
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.data.model.response.VideoItem
import kotlinx.coroutines.CancellationException
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HomeFeedRequestPolicyTest {
    @Test
    fun legacyLoginRetainsPhoneIdentityAndRequestsWideCovers() {
        val initial = buildSignedHomePhoneFeedParams(idx = 0, accessToken = "test-token", platform = TokenManager.ACCESS_TOKEN_PLATFORM_TV, timestampSec = 123L)
        val next = buildSignedHomePhoneFeedParams(idx = 3, accessToken = "test-token", platform = TokenManager.ACCESS_TOKEN_PLATFORM_TV, flush = HOME_FEED_FLUSH_PULL_UP, timestampSec = 124L)
        assertEquals(AppSignUtils.TV_APP_KEY, initial["appkey"])
        assertEquals("android", initial["mobi_app"])
        assertEquals("android", initial["device"])
        assertEquals("8130300", initial["build"])
        assertEquals("test-token", initial["access_key"])
        assertEquals("true", initial["pull"])
        assertEquals("false", next["pull"])
        assertEquals("3", next["idx"])
        assertEquals("20", initial["ps"])
        assertEquals("20", next["ps"])
        assertEquals("1", initial["column"])
        assertEquals("1", next["column"])
        assertEquals("5", initial["flush"])
        assertEquals("8", next["flush"])
        assertEquals("124", next["ts"])
    }

    @Test
    fun mobileFeedPageSizeFollowsHomeRefreshCountOnBothRoutes() {
        val phone = buildSignedHomePhoneFeedParams(
            idx = 0, accessToken = "test-token", platform = TokenManager.ACCESS_TOKEN_PLATFORM_TV,
            timestampSec = 123L, pageSize = 30,
        )
        val hd = buildSignedHomeHdCredentialFeedParams(0, null, timestampSec = 123L, pageSize = 30)
        assertEquals("30", phone["ps"])
        assertEquals("30", hd["ps"])
        assertEquals("30", buildSignedHomeHdCredentialFeedParams(0, null, timestampSec = 123L, pageSize = 50)["ps"])
        assertEquals("10", buildSignedHomeHdCredentialFeedParams(0, null, timestampSec = 123L, pageSize = 1)["ps"])
    }

    @Test
    fun manualRefreshRemainsPullEvenAfterPaginationAdvanced() {
        val refresh = buildSignedHomePhoneFeedParams(
            idx = 7, accessToken = "test-token", platform = TokenManager.ACCESS_TOKEN_PLATFORM_ANDROID,
            flush = HOME_FEED_FLUSH_PULL_DOWN, timestampSec = 123L,
        )
        assertEquals("true", refresh["pull"])
        assertEquals("6", refresh["flush"])
        assertEquals("7", refresh["idx"])
    }

    @Test
    fun androidCredentialUsesItsOwnAppKeyAndSignature() {
        val android = buildSignedHomePhoneFeedParams(idx = 0, accessToken = "test-token", platform = TokenManager.ACCESS_TOKEN_PLATFORM_ANDROID, timestampSec = 123L)
        val tv = buildSignedHomePhoneFeedParams(idx = 0, accessToken = "test-token", platform = TokenManager.ACCESS_TOKEN_PLATFORM_TV, timestampSec = 123L)
        assertEquals(AppSignUtils.ANDROID_APP_KEY, android["appkey"])
        assertNotEquals(tv["sign"], android["sign"])
        assertEquals(AppSignUtils.signForAndroidApi(android - "sign")["sign"], android["sign"])
    }

    @Test
    fun blankUnknownAndHdCredentialsCannotUsePhoneSigning() {
        assertFailsWith<IllegalArgumentException> {
            buildSignedHomePhoneFeedParams(0, " ", TokenManager.ACCESS_TOKEN_PLATFORM_TV)
        }
        for (platform in listOf(TokenManager.ACCESS_TOKEN_PLATFORM_ANDROID_HD, "unknown")) {
            assertFailsWith<IllegalArgumentException> {
                buildSignedHomePhoneFeedParams(0, "test-token", platform)
            }
        }
    }

    @Test
    fun hdSigningUsesPhoneParametersAndOptionalAccessToken() {
        val initial = buildSignedHomeHdCredentialFeedParams(0, null, timestampSec = 123L)
        val next = buildSignedHomeHdCredentialFeedParams(1, "test-token", timestampSec = 124L)

        assertEquals("android_i", initial["mobi_app"])
        assertEquals("phone", initial["device"])
        assertEquals("8430300", initial["build"])
        assertEquals("1", initial["column"])
        assertEquals("8", initial["flush"])
        assertEquals("0", initial["idx"])
        assertEquals("true", initial["pull"])
        assertNull(initial["access_key"])
        assertEquals(AppSignUtils.ANDROID_HD_APP_KEY, initial["appkey"])
        assertNotNull(initial["sign"])
        assertEquals("1", next["idx"])
        assertEquals("false", next["pull"])
        assertEquals("test-token", next["access_key"])
        assertNotEquals(initial["sign"], next["sign"])
    }

    @Test
    fun fourByThreeRequestsDoubleColumnCoversOnBothMobileRoutes() {
        val wideMobileCovers = usesWideMobileRecommendationCovers(HomeFeedCardStyle.OFFICIAL)
        val phone = buildSignedHomePhoneFeedParams(
            idx = 3,
            accessToken = "test-token",
            platform = TokenManager.ACCESS_TOKEN_PLATFORM_ANDROID,
            flush = HOME_FEED_FLUSH_PULL_UP,
            timestampSec = 123L,
            wideMobileCovers = wideMobileCovers,
        )
        val hd = buildSignedHomeHdCredentialFeedParams(
            pageIndex = 0,
            accessToken = null,
            timestampSec = 123L,
            wideMobileCovers = wideMobileCovers,
        )
        assertEquals("2", phone["column"])
        assertEquals("2", hd["column"])
        assertTrue(usesWideMobileRecommendationCovers(HomeFeedCardStyle.CURRENT))
        assertTrue(usesWideMobileRecommendationCovers(HomeFeedCardStyle.BILIPAI))
    }

    @Test
    fun unavailableMobileCredentialProducesWebOnlyResultAndNotice() {
        val web = listOf(VideoItem(bvid = "web"))
        val page = mergeHomeFeedResults(Result.success(web), Result.failure(IllegalStateException("missing credential"))).getOrThrow()
        assertEquals(web, page.videos)
        assertEquals(setOf(HomeFeedSource.WEB), page.sources)
        assertNotNull(page.notice)
    }

    @Test
    fun mergedFeedsDeduplicateAndKeepTheirActualSources() {
        val web = listOf(VideoItem(bvid = "shared"), VideoItem(bvid = "web"))
        val mobile = listOf(VideoItem(bvid = "phone"), VideoItem(bvid = "shared"))
        val page = mergeHomeFeedResults(Result.success(web), Result.success(mobile)).getOrThrow()
        assertEquals(listOf("phone", "shared", "web"), page.videos.map { it.bvid })
        assertEquals(setOf(HomeFeedSource.WEB, HomeFeedSource.MOBILE), page.sources)
        assertNull(page.notice)
    }

    @Test
    fun webFailureShowsMobileOnlyNotice() {
        val mobile = Result.success(listOf(VideoItem(bvid = "mobile")))
        val fallback = mergeHomeFeedResults(Result.failure(IllegalStateException("web failed")), mobile).getOrThrow()
        assertEquals(setOf(HomeFeedSource.MOBILE), fallback.sources)
        assertTrue(fallback.notice.orEmpty().contains("网页端推荐不可用"))
        val merged = mergeHomeFeedResults(Result.success(listOf(VideoItem(bvid = "web"))), mobile).getOrThrow()
        assertNull(merged.notice)
    }

    @Test
    fun emptyBranchesFailAndCancellationCannotBecomeFallback() {
        val empty = Result.success(emptyList<VideoItem>())
        assertTrue(mergeHomeFeedResults(empty, empty).isFailure)
        val cancelled = Result.failure<List<VideoItem>>(CancellationException("cancelled"))
        val videos = Result.success(listOf(VideoItem(bvid = "web")))
        assertFailsWith<CancellationException> { mergeHomeFeedResults(videos, cancelled) }
        assertFailsWith<CancellationException> { mergeHomeFeedResults(cancelled, videos) }
    }

    @Test
    fun desktopFeedParamsMatchOfficialWindowsFeedContract() {
        val initial = buildHomeDesktopFeedParams(idx = 0)
        val next = buildHomeDesktopFeedParams(idx = 2)

        assertEquals("1", initial["plat"])
        assertEquals("V1", initial["feed_version"])
        assertEquals("30", initial["ps"])
        assertEquals("0", initial["fresh_idx"])
        assertEquals("0", initial["fresh_type"])
        assertEquals("3", initial["x_num"])
        assertEquals("4", initial["y_num"])
        assertEquals("2", next["fresh_idx"])
        assertEquals("4", next["fresh_type"])
    }

    @Test
    fun sourceCursorsAdvanceOnlySucceededSources() {
        val initial = HomeFeedSourceCursors()
        assertEquals(0, initial.indexFor(HomeFeedSource.WEB))
        assertEquals(0, initial.indexFor(HomeFeedSource.DESKTOP))

        val afterPartial = initial.advance(setOf(HomeFeedSource.WEB, HomeFeedSource.DESKTOP))
        assertEquals(1, afterPartial.indexFor(HomeFeedSource.WEB))
        assertEquals(1, afterPartial.indexFor(HomeFeedSource.DESKTOP))
        assertEquals(0, afterPartial.indexFor(HomeFeedSource.MOBILE))

        val restored = HomeFeedSourceCursors.fromStorageMap(afterPartial.toStorageMap())
        assertEquals(afterPartial, restored)
    }

    @Test
    fun orderedMergeHonorsUserOrderAndProducesMultiSourceFallbackNotice() {
        val merged = mergeOrderedHomeFeedResults(
            listOf(
                HomeFeedSource.DESKTOP to Result.success(listOf(VideoItem(bvid = "D1"))),
                HomeFeedSource.MOBILE to Result.failure(IllegalStateException("mobile down")),
                HomeFeedSource.WEB to Result.success(listOf(VideoItem(bvid = "W1"))),
            )
        ).getOrThrow()

        assertEquals(listOf("D1", "W1"), merged.videos.map { it.bvid })
        assertEquals(setOf(HomeFeedSource.DESKTOP, HomeFeedSource.WEB), merged.sources)
        assertEquals(setOf(HomeFeedSource.DESKTOP, HomeFeedSource.WEB), merged.succeededSources)
        assertTrue(merged.notice.orEmpty().contains("手机端推荐不可用"))
    }
}
