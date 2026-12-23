package com.android.purebilibili.navigation3

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PageFreeDragPolicyTest {

    @Test
    fun edgeOnlyPagesDisableContentFreeDragAndFullScreenSwipeBack() {
        val edgeOnlyKeys = listOf<BiliPaiNavKey>(
            BiliPaiNavKey.Web(url = "https://www.bilibili.com"),
            BiliPaiNavKey.JsonPluginEditor(pluginId = "test"),
            BiliPaiNavKey.ProfileAccountEdit,
            BiliPaiNavKey.SpacePrivacySettings,
            BiliPaiNavKey.Login,
            BiliPaiNavKey.WebDavBackup,
            BiliPaiNavKey.PersonalRecap,
            BiliPaiNavKey.PerformanceHistory,
            BiliPaiNavKey.SettingsShare,
            BiliPaiNavKey.Story(seedBvid = "BV1test"),
            BiliPaiNavKey.OfflineVideoPlayer(taskId = "task-1"),
        )
        for (key in edgeOnlyKeys) {
            val policy = resolvePageFreeDragPolicy(key)
            assertEquals("Expected EDGE_ONLY for $key", PageFreeDragCategory.EDGE_ONLY, policy.category)
            assertFalse("Content free-drag must be disabled for $key", policy.enabled)
            assertFalse("Full-screen swipe back must be disabled for $key", shouldAllowFullScreenSwipeBackForKey(key))
        }
    }

    @Test
    fun mediaPlayerPagesRemainPageManagedWithFullGestureBudget() {
        val mediaKeys = listOf<BiliPaiNavKey>(
            BiliPaiNavKey.VideoDetail(bvid = "BV1test"),
            BiliPaiNavKey.Live(roomId = "100"),
            BiliPaiNavKey.BangumiPlayer(seasonId = 1L, epId = 2L),
        )
        for (key in mediaKeys) {
            val policy = resolvePageFreeDragPolicy(key)
            assertEquals(PageFreeDragCategory.MEDIA_PLAYER_MANAGED, policy.category)
            assertTrue(policy.enabled)
            assertTrue(policy.managedByPage)
            assertEquals(FreeDragHorizontalSwipeMode.BIDIRECTIONAL, policy.horizontalSwipeMode)
            assertTrue(policy.allowPullDown)
            assertTrue(policy.allowBottomSwipeUp)
            assertFalse(policy.allowFullScreenSwipeBack)
        }
    }

    @Test
    fun audioPagesAllowPullDownOnlyAndProtectHorizontalSliders() {
        val audioKeys = listOf<BiliPaiNavKey>(
            BiliPaiNavKey.AudioMode(sourceBvid = "BV1test"),
            BiliPaiNavKey.NativeMusic(title = "Song", bvid = "BV1test", cid = 1L),
            BiliPaiNavKey.MusicDetail(sid = 42L),
        )
        for (key in audioKeys) {
            val policy = resolvePageFreeDragPolicy(key)
            assertEquals(PageFreeDragCategory.AUDIO_PULL_DOWN, policy.category)
            assertTrue(policy.enabled)
            assertFalse(policy.allowHorizontalSwipe)
            assertTrue(policy.allowPullDown)
            assertFalse(policy.allowBottomSwipeUp)
            assertFalse(policy.allowFullScreenSwipeBack)
        }
    }

    @Test
    fun chatMultiTabAndSettingsPagesUseStartToEndSwipeWithoutBottomSwipeUpOrPullDown() {
        val startToEndKeys = listOf<BiliPaiNavKey>(
            BiliPaiNavKey.Chat(talkerId = 1L, sessionType = 1, userName = "UP"),
            BiliPaiNavKey.DynamicDetail(dynamicId = "123"),
            BiliPaiNavKey.CommentDetail(oid = 1L, rootId = 2L),
            BiliPaiNavKey.ArticleDetail(articleId = 3L),
            BiliPaiNavKey.Space(mid = 42L),
            BiliPaiNavKey.Search(keyword = "test"),
            BiliPaiNavKey.Favorite,
            BiliPaiNavKey.History,
            BiliPaiNavKey.Settings,
            BiliPaiNavKey.AnimationSettings,
        )
        for (key in startToEndKeys) {
            val policy = resolvePageFreeDragPolicy(key)
            assertTrue("Expected enabled for $key", policy.enabled)
            assertFalse("Non-media page must not be managedByPage: $key", policy.managedByPage)
            assertEquals(FreeDragHorizontalSwipeMode.START_TO_END, policy.horizontalSwipeMode)
            assertFalse("Pull-down must be off for $key", policy.allowPullDown)
            assertFalse("Bottom swipe-up must be off for $key", policy.allowBottomSwipeUp)
            assertTrue("Full-screen swipe back allowed for $key", shouldAllowFullScreenSwipeBackForKey(key))
        }
    }

    @Test
    fun startToEndModeClaimsRightSwipeAndYieldsLeftSwipeInLtr() {
        // LTR right swipe on unconsumed area -> Claim.
        assertEquals(
            VideoFreeDragArbitrationResult.Claim,
            resolveVideoFreeDragClaim(
                enabled = true,
                downY = 500f,
                playerBottomPx = 0,
                totalDx = 48f,
                totalDy = 4f,
                touchSlop = 24f,
                childConsumed = false,
                allowHorizontalSwipe = true,
                allowPullDown = false,
                postScrollUnconsumedX = 0f,
                postScrollUnconsumedY = 0f,
                density = 3f,
                horizontalSwipeMode = FreeDragHorizontalSwipeMode.START_TO_END,
                isRtl = false,
            ),
        )
        // LTR left swipe -> must not claim; yields once past 2*slop.
        assertEquals(
            VideoFreeDragArbitrationResult.Yield,
            resolveVideoFreeDragClaim(
                enabled = true,
                downY = 500f,
                playerBottomPx = 0,
                totalDx = -60f,
                totalDy = 4f,
                touchSlop = 24f,
                childConsumed = false,
                allowHorizontalSwipe = true,
                allowPullDown = false,
                postScrollUnconsumedX = 0f,
                postScrollUnconsumedY = 0f,
                density = 3f,
                horizontalSwipeMode = FreeDragHorizontalSwipeMode.START_TO_END,
                isRtl = false,
            ),
        )
        // RTL left swipe -> Claim.
        assertEquals(
            VideoFreeDragArbitrationResult.Claim,
            resolveVideoFreeDragClaim(
                enabled = true,
                downY = 500f,
                playerBottomPx = 0,
                totalDx = -48f,
                totalDy = 4f,
                touchSlop = 24f,
                childConsumed = false,
                allowHorizontalSwipe = true,
                allowPullDown = false,
                postScrollUnconsumedX = 0f,
                postScrollUnconsumedY = 0f,
                density = 3f,
                horizontalSwipeMode = FreeDragHorizontalSwipeMode.START_TO_END,
                isRtl = true,
            ),
        )
    }

    @Test
    fun nestedScrollObserverOnlyInterceptsStartEdgeOverflowInStartToEndModeAndRespectsSuppression() {
        val region = VideoFreeDragRegionState().apply {
            applyPolicy(resolvePageFreeDragPolicy(BiliPaiNavKey.Space(mid = 1L)))
            pointerBelowPlayer = true
        }
        val observer = createVideoFreeDragNestedScrollObserver(region, isRtl = false)

        // Swiping left past the last tab (available.x < 0) should NOT be intercepted.
        val endOverflow = observer.onPostScroll(Offset.Zero, Offset(-24f, 0f), NestedScrollSource.UserInput)
        assertEquals(0f, endOverflow.x, 0.01f)
        assertEquals(0f, region.postScrollUnconsumedX, 0.01f)

        // Swiping right past the first tab (available.x > 0) IS intercepted and triggers Claim.
        val startOverflow = observer.onPostScroll(Offset.Zero, Offset(24f, 0f), NestedScrollSource.UserInput)
        assertEquals(24f, startOverflow.x, 0.01f)
        assertEquals(
            VideoFreeDragArbitrationResult.Claim,
            resolveVideoFreeDragClaim(
                enabled = region.isEffectivelyEnabled,
                downY = 600f,
                playerBottomPx = 0,
                totalDx = 48f,
                totalDy = 3f,
                touchSlop = 24f,
                childConsumed = true,
                allowHorizontalSwipe = region.allowHorizontalSwipe,
                allowPullDown = region.allowPullDown,
                postScrollUnconsumedX = region.postScrollUnconsumedX,
                postScrollUnconsumedY = region.postScrollUnconsumedY,
                density = 3f,
                horizontalSwipeMode = region.horizontalSwipeMode,
                isRtl = false,
            ),
        )

        // Reference-counted suppression (e.g. search mode + overlay) disables both observer and arbitration.
        region.resetPostScroll()
        region.acquireSuppression()
        region.acquireSuppression()
        assertFalse(region.isEffectivelyEnabled)
        assertEquals(Offset.Zero, observer.onPostScroll(Offset.Zero, Offset(24f, 0f), NestedScrollSource.UserInput))
        region.releaseSuppression()
        assertFalse(region.isEffectivelyEnabled)
        region.releaseSuppression()
        assertTrue(region.isEffectivelyEnabled)
    }
}
