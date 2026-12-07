package com.android.purebilibili.feature.audio.screen

import com.android.purebilibili.feature.video.player.PlayMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PodcastListenLayoutPolicyTest {

    @Test
    fun seekTargetClampsAtZeroAndDuration() {
        assertEquals(
            0L,
            resolvePodcastSeekTargetMs(
                currentPositionMs = 8_000L,
                deltaMs = -PODCAST_SEEK_STEP_MS,
                durationMs = 120_000L,
            ),
        )
        assertEquals(
            120_000L,
            resolvePodcastSeekTargetMs(
                currentPositionMs = 112_000L,
                deltaMs = PODCAST_SEEK_STEP_MS,
                durationMs = 120_000L,
            ),
        )
        assertEquals(
            45_000L,
            resolvePodcastSeekTargetMs(
                currentPositionMs = 30_000L,
                deltaMs = PODCAST_SEEK_STEP_MS,
                durationMs = 0L,
            ),
        )
    }

    @Test
    fun actionCountUsesFallbackWhenZeroAndFormatsLargeNumbers() {
        assertEquals("点赞", formatPodcastActionCount(0, "点赞"))
        assertEquals("733", formatPodcastActionCount(733, "点赞"))
        assertEquals("1.2万", formatPodcastActionCount(12_345, "点赞"))
    }

    @Test
    fun speedLabelKeepsDecimalForWholeNumbersAndTrimsTrailingZeros() {
        assertEquals("1.0x", formatPodcastSpeedLabel(1.0f))
        assertEquals("1.25x", formatPodcastSpeedLabel(1.25f))
        assertEquals("1.5x", formatPodcastSpeedLabel(1.5f))
        assertEquals("2.0x", formatPodcastSpeedLabel(2.0f))
        assertEquals("1.0x", formatPodcastSpeedLabel(0f))
    }

    @Test
    fun playModeCyclesAcrossAllFourStates() {
        val first = resolveNextPodcastPlayMode(PlayMode.SEQUENTIAL, shuffleEnabled = false)
        assertEquals(PlayMode.SHUFFLE to true, first)
        assertEquals("随机", resolvePodcastPlayModeShortLabel(first.first, first.second))

        val second = resolveNextPodcastPlayMode(first.first, first.second)
        assertEquals(PlayMode.REPEAT_ONE to false, second)
        assertEquals("单曲", resolvePodcastPlayModeShortLabel(second.first, second.second))

        val third = resolveNextPodcastPlayMode(second.first, second.second)
        assertEquals(PlayMode.REPEAT_ALL to false, third)
        assertEquals("循环", resolvePodcastPlayModeShortLabel(third.first, third.second))

        val fourth = resolveNextPodcastPlayMode(third.first, third.second)
        assertEquals(PlayMode.SEQUENTIAL to false, fourth)
        assertEquals("顺序", resolvePodcastPlayModeShortLabel(fourth.first, fourth.second))
    }

    @Test
    fun sleepTimerAndAuthorDisplayHandleEdgeValues() {
        assertEquals("定时", resolvePodcastSleepTimerShortLabel(null))
        assertEquals("定时", resolvePodcastSleepTimerShortLabel("关闭"))
        assertEquals("15分", resolvePodcastSleepTimerShortLabel("15分钟"))
        assertEquals("播完停", resolvePodcastSleepTimerShortLabel("播完当前首后停止"))

        assertEquals("@未知UP主", resolvePodcastAuthorDisplay("   "))
        assertEquals("@吸奇侠", resolvePodcastAuthorDisplay("吸奇侠"))
        assertEquals("@吸奇侠", resolvePodcastAuthorDisplay("@吸奇侠"))
    }

    @Test
    fun titleExpandToggleAppearsForOverflowOrDescription() {
        assertFalse(shouldShowPodcastTitleExpandToggle(titleOverflow = false, description = ""))
        assertTrue(shouldShowPodcastTitleExpandToggle(titleOverflow = true, description = ""))
        assertTrue(shouldShowPodcastTitleExpandToggle(titleOverflow = false, description = "简介"))
    }

    @Test
    fun artworkWidthAdaptsToShortAndWideViewports() {
        val compactPhoneWidth = resolvePodcastArtworkWidthDp(
            availableWidthDp = 393,
            availableHeightDp = 760,
            isExpandedLayout = false,
        )
        assertTrue(compactPhoneWidth in 300..390)

        val shortScreenWidth = resolvePodcastArtworkWidthDp(
            availableWidthDp = 393,
            availableHeightDp = 500,
            isExpandedLayout = false,
        )
        assertTrue(shortScreenWidth in 160..compactPhoneWidth)
    }

    @Test
    fun verticalSyncAnimatesAdjacentAndSlidesDirectionallyOnWrapOrJump() {
        assertEquals(
            PodcastVerticalSyncDecision(PodcastVerticalSyncAction.NONE, 0),
            resolvePodcastVerticalSyncDecision(currentPage = 1, targetIndex = 1, itemCount = 5),
        )
        assertEquals(
            PodcastVerticalSyncDecision(PodcastVerticalSyncAction.ANIMATE_ADJACENT, 1),
            resolvePodcastVerticalSyncDecision(currentPage = 1, targetIndex = 2, itemCount = 5),
        )
        assertEquals(
            PodcastVerticalSyncDecision(PodcastVerticalSyncAction.ANIMATE_ADJACENT, -1),
            resolvePodcastVerticalSyncDecision(currentPage = 2, targetIndex = 1, itemCount = 5),
        )
        assertEquals(
            PodcastVerticalSyncDecision(PodcastVerticalSyncAction.SNAP_WITH_DIRECTIONAL_SLIDE, 1),
            resolvePodcastVerticalSyncDecision(currentPage = 4, targetIndex = 0, itemCount = 5),
        )
        assertEquals(
            PodcastVerticalSyncDecision(PodcastVerticalSyncAction.SNAP_WITH_DIRECTIONAL_SLIDE, -1),
            resolvePodcastVerticalSyncDecision(currentPage = 0, targetIndex = 4, itemCount = 5),
        )
    }

    @Test
    fun verticalPageVisualStateInterpolatesAndClampsBounds() {
        val center = resolvePodcastVerticalPageVisualState(0f)
        assertEquals(1f, center.scale)
        assertEquals(1f, center.alpha)

        val neighbor = resolvePodcastVerticalPageVisualState(1f)
        assertEquals(0.94f, neighbor.scale)
        assertEquals(0.72f, neighbor.alpha)

        val far = resolvePodcastVerticalPageVisualState(-2.5f)
        assertEquals(neighbor, far)
    }

    @Test
    fun tabletopArtworkWidthAdaptsToFoldableUpperPane() {
        val foldableWidth = resolvePodcastTabletopArtworkWidthDp(
            availableWidthDp = 720,
            upperHeightDp = 280,
        )
        assertTrue(foldableWidth in 240..360)

        val compactUpperWidth = resolvePodcastTabletopArtworkWidthDp(
            availableWidthDp = 640,
            upperHeightDp = 170,
        )
        assertTrue(compactUpperWidth in 120..foldableWidth)
    }

    @Test
    fun mediaCardAdaptsToPortraitAndLandscapeVideoAspectRatios() {
        assertEquals(16f / 10f, resolvePodcastMediaCardAspectRatio(0, 0), 0.001f)
        assertEquals(16f / 9f, resolvePodcastMediaCardAspectRatio(1920, 1080), 0.001f)
        assertEquals(9f / 16f, resolvePodcastMediaCardAspectRatio(1080, 1920), 0.001f)
        assertEquals(9f / 16f, resolvePodcastMediaCardAspectRatio(720, 1680), 0.001f)

        val portrait = resolvePodcastMediaCardSizeDp(
            availableWidthDp = 360,
            availableHeightDp = 320,
            videoWidth = 1080,
            videoHeight = 1920,
            isExpandedLayout = false,
        )
        assertTrue(portrait.heightDp > portrait.widthDp)
        assertTrue(portrait.heightDp <= 320)

        val landscape = resolvePodcastMediaCardSizeDp(
            availableWidthDp = 360,
            availableHeightDp = 320,
            videoWidth = 1920,
            videoHeight = 1080,
            isExpandedLayout = false,
        )
        assertTrue(landscape.widthDp > landscape.heightDp)
        assertTrue(landscape.widthDp <= 360)
    }

    @Test
    fun cardSubtitleOverlayHidesWhenAdjacentLyricsPaneIsShownOrUserDisablesIt() {
        assertTrue(
            resolvePodcastCardSubtitleOverlayVisible(
                overlayEnabledByUser = true,
                hasAdjacentLyricsPane = false,
            )
        )
        assertFalse(
            resolvePodcastCardSubtitleOverlayVisible(
                overlayEnabledByUser = true,
                hasAdjacentLyricsPane = true,
            )
        )
        assertFalse(
            resolvePodcastCardSubtitleOverlayVisible(
                overlayEnabledByUser = false,
                hasAdjacentLyricsPane = false,
            )
        )
        assertFalse(
            resolvePodcastCardSubtitleOverlayVisible(
                overlayEnabledByUser = false,
                hasAdjacentLyricsPane = true,
            )
        )
    }
}
