package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.store.BottomProgressBehavior
import com.android.purebilibili.core.store.ChapterBarPosition
import com.android.purebilibili.core.store.ChapterDisplayMode
import com.android.purebilibili.core.store.FullscreenAspectRatio
import com.android.purebilibili.navigation3.predictiveback.BiliPaiPredictiveBackAnimationStyle
import com.android.purebilibili.navigation3.predictiveback.BiliPaiPredictiveBackExitDirection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PlayerProgressLayoutPreviewTest {

    @Test
    fun hiddenChapterModeHidesChapterSlotsRegardlessOfPosition() {
        for (position in ChapterBarPosition.entries) {
            val state = resolvePlayerProgressLayoutPreviewState(
                chapterDisplayMode = ChapterDisplayMode.HIDDEN,
                chapterBarPosition = position,
                bottomProgressBehavior = BottomProgressBehavior.ALWAYS_HIDE,
            )
            assertEquals(PreviewChapterSlot.NONE, state.chapterSlotWhenControlsVisible)
            assertEquals(PreviewChapterSlot.NONE, state.chapterSlotWhenControlsHidden)
        }
    }

    @Test
    fun withControlsChapterModeShowsOnlyWhenControlsVisible() {
        val bottomState = resolvePlayerProgressLayoutPreviewState(
            chapterDisplayMode = ChapterDisplayMode.WITH_CONTROLS,
            chapterBarPosition = ChapterBarPosition.BOTTOM,
            bottomProgressBehavior = BottomProgressBehavior.ALWAYS_HIDE,
            showPeakDanmakuCurve = true,
        )
        assertEquals(PreviewChapterSlot.BOTTOM, bottomState.chapterSlotWhenControlsVisible)
        assertEquals(PreviewChapterSlot.NONE, bottomState.chapterSlotWhenControlsHidden)
        assertTrue(bottomState.showPeakDanmakuCurve)

        val topState = resolvePlayerProgressLayoutPreviewState(
            chapterDisplayMode = ChapterDisplayMode.WITH_CONTROLS,
            chapterBarPosition = ChapterBarPosition.TOP,
            bottomProgressBehavior = BottomProgressBehavior.ALWAYS_HIDE,
        )
        assertEquals(PreviewChapterSlot.TOP, topState.chapterSlotWhenControlsVisible)
        assertEquals(PreviewChapterSlot.NONE, topState.chapterSlotWhenControlsHidden)
        assertFalse(topState.showPeakDanmakuCurve)
    }

    @Test
    fun persistentChapterModeKeepsConfiguredPositionWhenControlsHidden() {
        val bottomState = resolvePlayerProgressLayoutPreviewState(
            chapterDisplayMode = ChapterDisplayMode.PERSISTENT,
            chapterBarPosition = ChapterBarPosition.BOTTOM,
            bottomProgressBehavior = BottomProgressBehavior.ALWAYS_HIDE,
        )
        assertEquals(PreviewChapterSlot.BOTTOM, bottomState.chapterSlotWhenControlsVisible)
        assertEquals(PreviewChapterSlot.BOTTOM, bottomState.chapterSlotWhenControlsHidden)

        val topState = resolvePlayerProgressLayoutPreviewState(
            chapterDisplayMode = ChapterDisplayMode.PERSISTENT,
            chapterBarPosition = ChapterBarPosition.TOP,
            bottomProgressBehavior = BottomProgressBehavior.ALWAYS_HIDE,
        )
        assertEquals(PreviewChapterSlot.TOP, topState.chapterSlotWhenControlsVisible)
        assertEquals(PreviewChapterSlot.TOP, topState.chapterSlotWhenControlsHidden)
    }

    @Test
    fun bottomProgressBehaviorMatchesFullscreenAndInlineVisibility() {
        val alwaysShow = resolvePlayerProgressLayoutPreviewState(
            ChapterDisplayMode.WITH_CONTROLS,
            ChapterBarPosition.BOTTOM,
            BottomProgressBehavior.ALWAYS_SHOW,
        )
        assertTrue(alwaysShow.showBottomProgressInFullscreenHidden)
        assertTrue(alwaysShow.showBottomProgressInInlineHidden)

        val alwaysHide = resolvePlayerProgressLayoutPreviewState(
            ChapterDisplayMode.WITH_CONTROLS,
            ChapterBarPosition.BOTTOM,
            BottomProgressBehavior.ALWAYS_HIDE,
        )
        assertFalse(alwaysHide.showBottomProgressInFullscreenHidden)
        assertFalse(alwaysHide.showBottomProgressInInlineHidden)

        val fullscreenOnly = resolvePlayerProgressLayoutPreviewState(
            ChapterDisplayMode.WITH_CONTROLS,
            ChapterBarPosition.BOTTOM,
            BottomProgressBehavior.ONLY_SHOW_FULLSCREEN,
        )
        assertTrue(fullscreenOnly.showBottomProgressInFullscreenHidden)
        assertFalse(fullscreenOnly.showBottomProgressInInlineHidden)

        val inlineOnly = resolvePlayerProgressLayoutPreviewState(
            ChapterDisplayMode.WITH_CONTROLS,
            ChapterBarPosition.BOTTOM,
            BottomProgressBehavior.ONLY_HIDE_FULLSCREEN,
        )
        assertFalse(inlineOnly.showBottomProgressInFullscreenHidden)
        assertTrue(inlineOnly.showBottomProgressInInlineHidden)
    }

    @Test
    fun fullscreenAspectRatioPreviewDistinguishesFitCropAndStretch() {
        val fit = resolveFullscreenAspectRatioPreviewGeometry(FullscreenAspectRatio.FIT)
        assertFalse(fit.cropsEdges)
        assertFalse(fit.stretchesContent)
        assertTrue(fit.widthFraction < 1f)

        val fill = resolveFullscreenAspectRatioPreviewGeometry(FullscreenAspectRatio.FILL)
        assertTrue(fill.cropsEdges)
        assertFalse(fill.stretchesContent)
        assertTrue(fill.heightFraction > 1f)

        val stretch = resolveFullscreenAspectRatioPreviewGeometry(FullscreenAspectRatio.STRETCH)
        assertFalse(stretch.cropsEdges)
        assertTrue(stretch.stretchesContent)
        assertEquals(1f, stretch.widthFraction)
        assertEquals(1f, stretch.heightFraction)

        val ratio43 = resolveFullscreenAspectRatioPreviewGeometry(FullscreenAspectRatio.RATIO_4_3)
        assertTrue(ratio43.widthFraction < fit.widthFraction)
    }

    @Test
    fun headerCollapsePreviewFrameFollowsScrollPhaseAndRestorePolicy() {
        val reverseDown = resolveHeaderCollapsePreviewFrame(
            phase = HeaderCollapsePreviewPhase.SCROLLING_DOWN,
            collapseSearch = true,
            collapseTabs = false,
            restoreOnReverseScroll = true,
        )
        assertEquals(0f, reverseDown.searchVisibleFraction)
        assertEquals(1f, reverseDown.tabsVisibleFraction)

        val reverseUp = resolveHeaderCollapsePreviewFrame(
            phase = HeaderCollapsePreviewPhase.REVERSE_SCROLL_UP,
            collapseSearch = true,
            collapseTabs = true,
            restoreOnReverseScroll = true,
        )
        assertEquals(1f, reverseUp.searchVisibleFraction)
        assertEquals(1f, reverseUp.tabsVisibleFraction)

        val topOnlyUp = resolveHeaderCollapsePreviewFrame(
            phase = HeaderCollapsePreviewPhase.REVERSE_SCROLL_UP,
            collapseSearch = true,
            collapseTabs = true,
            restoreOnReverseScroll = false,
        )
        assertEquals(0f, topOnlyUp.searchVisibleFraction)
        assertEquals(0f, topOnlyUp.tabsVisibleFraction)

        val topOnlyAtTop = resolveHeaderCollapsePreviewFrame(
            phase = HeaderCollapsePreviewPhase.AT_TOP,
            collapseSearch = true,
            collapseTabs = true,
            restoreOnReverseScroll = false,
        )
        assertEquals(1f, topOnlyAtTop.searchVisibleFraction)
        assertEquals(1f, topOnlyAtTop.tabsVisibleFraction)
    }

    @Test
    fun transitionGroupsOfferEachStoredStyleExactlyOnce() {
        val options = PageTransitionGroup.entries.flatMap { it.styles }
        assertEquals(BiliPaiPredictiveBackAnimationStyle.entries.toSet(), options.toSet())
        assertEquals(options.size, options.distinct().size)
        options.forEach { style ->
            assertEquals(style, BiliPaiPredictiveBackAnimationStyle.fromStorageValue(style.storageValue))
        }
    }

    @Test
    fun pageTransitionPreviewTransformReflectsStyleAndExitDirection() {
        val scaleLeft = resolvePageTransitionPreviewTransform(
            style = BiliPaiPredictiveBackAnimationStyle.SCALE,
            exitDirection = BiliPaiPredictiveBackExitDirection.ALWAYS_LEFT,
            progress = 0.5f,
        )
        val scaleRight = resolvePageTransitionPreviewTransform(
            style = BiliPaiPredictiveBackAnimationStyle.SCALE,
            exitDirection = BiliPaiPredictiveBackExitDirection.ALWAYS_RIGHT,
            progress = 0.5f,
        )
        assertTrue(scaleLeft.topTranslationXFraction < 0f)
        assertTrue(scaleRight.topTranslationXFraction > 0f)
        assertTrue(scaleLeft.topScale < 1f)

        val circular = resolvePageTransitionPreviewTransform(
            style = BiliPaiPredictiveBackAnimationStyle.CIRCULAR_REVEAL,
            exitDirection = BiliPaiPredictiveBackExitDirection.FOLLOW_GESTURE,
            progress = 0.6f,
        )
        assertNotNull(circular.circularRevealFraction)
        assertEquals(0.4f, circular.circularRevealFraction, 0.001f)

        val vertical = resolvePageTransitionPreviewTransform(
            style = BiliPaiPredictiveBackAnimationStyle.UP_TO_DOWN,
            exitDirection = BiliPaiPredictiveBackExitDirection.FOLLOW_GESTURE,
            progress = 0.5f,
        )
        assertEquals(-0.5f, vertical.topTranslationYFraction, 0.001f)
        val reverse = resolvePageTransitionPreviewTransform(
            style = BiliPaiPredictiveBackAnimationStyle.DOWN_TO_UP,
            exitDirection = BiliPaiPredictiveBackExitDirection.FOLLOW_GESTURE,
            progress = 0.5f,
        )
        assertEquals(0.5f, reverse.topTranslationYFraction, 0.001f)

        val gesturePreviewOff = resolvePageTransitionPreviewTransform(
            style = BiliPaiPredictiveBackAnimationStyle.NONE,
            exitDirection = BiliPaiPredictiveBackExitDirection.FOLLOW_GESTURE,
            progress = 0.8f,
        )
        assertTrue(gesturePreviewOff.topTranslationXFraction > 0f)
        val instant = resolvePageTransitionPreviewTransform(
            style = BiliPaiPredictiveBackAnimationStyle.NO_TRANSITION,
            exitDirection = BiliPaiPredictiveBackExitDirection.FOLLOW_GESTURE,
            progress = 0.8f,
        )
        assertEquals(0f, instant.topAlpha)
    }
}
