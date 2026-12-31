package com.android.purebilibili.feature.audio.screen

import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.util.AppFoldPosture
import com.android.purebilibili.core.util.AppHingeOrientation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MusicPlayerLayoutPolicyTest {

    @Test
    fun `unhinged tabletop reserves room for enlarged shelf`() {
        assertEquals(MusicTabletopPaneSizes(384, 0, 416), resolveMusicTabletopPaneSizes(800))
        val small = resolveMusicTabletopPaneSizes(560)
        assertEquals(560, small.upperHeightDp + small.lowerHeightDp)
        assertTrue(small.lowerHeightDp > small.upperHeightDp)
    }


    @Test
    fun `short landscape windows use compact two pane controls`() {
        listOf(640 to 360, 800 to 360, 920 to 412).forEach { (width, height) ->
            assertEquals(
                MusicPlayerLayout.COMPACT_LANDSCAPE,
                resolveMusicPlayerLayout(widthDp = width, heightDp = height, isInPipMode = false),
            )
        }
        assertEquals(
            MusicPlayerLayout.COMPACT_LANDSCAPE,
            resolveMusicPlayerLayout(widthDp = 800, heightDp = 360, fontScale = 1.5f, isInPipMode = false),
        )
    }

    @Test
    fun `landscape policy preserves portrait tablet and pip layouts`() {
        assertEquals(MusicPlayerLayout.COMPACT_PAGER,
            resolveMusicPlayerLayout(widthDp = 360, heightDp = 800, isInPipMode = false))
        assertEquals(MusicPlayerLayout.EXPANDED_SPLIT,
            resolveMusicPlayerLayout(widthDp = 800, heightDp = 480, isInPipMode = false))
        assertEquals(MusicPlayerLayout.PIP_ARTWORK,
            resolveMusicPlayerLayout(widthDp = 800, heightDp = 360, isInPipMode = true))
    }


    @Test
    fun `compact portrait uses horizontal pager`() {
        assertEquals(
            MusicPlayerLayout.COMPACT_PAGER,
            resolveMusicPlayerLayout(widthDp = 393, isInPipMode = false)
        )
    }

    @Test
    fun `wide screen keeps artwork and lyrics visible together`() {
        assertEquals(
            MusicPlayerLayout.EXPANDED_SPLIT,
            resolveMusicPlayerLayout(widthDp = 900, isInPipMode = false)
        )
    }

    @Test
    fun `pip always renders artwork only`() {
        assertEquals(
            MusicPlayerLayout.PIP_ARTWORK,
            resolveMusicPlayerLayout(widthDp = 900, isInPipMode = true)
        )
    }

    @Test
    fun `compact pager tabs stay on cover and lyrics`() {
        assertEquals(listOf("封面", "歌词"), resolveMusicPlayerPageTabs())
        assertEquals(70, MUSIC_PLAYER_COMPACT_DOCK_BOTTOM_PADDING_DP)
    }

    @Test
    fun `chrome keeps artwork backdrop when liquid refraction is disabled`() {
        val md3 = resolveMusicPlayerChromeSpec(AppUiStyle.MATERIAL3, glassEnabled = false)
        assertEquals(
            com.android.purebilibili.core.theme.resolveAndroidNativeChromeTokens(AppUiStyle.MATERIAL3).denseHorizontalSpacingDp,
            md3.horizontalPaddingDp,
        )
        assertEquals(76, md3.playButtonSizeDp)
        assertTrue(md3.usePaletteImmersiveBackdrop)
        assertTrue(md3.coverShapeIsCircle)

        val miuix = resolveMusicPlayerChromeSpec(AppUiStyle.MIUIX, glassEnabled = false)
        assertEquals(
            com.android.purebilibili.core.theme.resolveAndroidNativeChromeTokens(AppUiStyle.MIUIX).denseHorizontalSpacingDp,
            miuix.horizontalPaddingDp,
        )
        assertEquals(68, miuix.playButtonSizeDp)
        assertTrue(miuix.usePaletteImmersiveBackdrop)

        val glass = resolveMusicPlayerChromeSpec(AppUiStyle.MATERIAL3, glassEnabled = true)
        assertTrue(glass.usePaletteImmersiveBackdrop)
        assertTrue(glass.coverShapeIsCircle)
    }

    @Test
    fun `split layout requires two readable panes`() {
        assertEquals(
            MusicPlayerLayout.COMPACT_PAGER,
            resolveMusicPlayerLayout(widthDp = 600, isInPipMode = false)
        )
        assertEquals(
            MusicPlayerLayout.EXPANDED_SPLIT,
            resolveMusicPlayerLayout(widthDp = 720, isInPipMode = false)
        )
        assertEquals(
            MusicPlayerLayout.EXPANDED_SPLIT,
            resolveMusicPlayerLayout(widthDp = 840, heightDp = 700, isInPipMode = false)
        )
    }

    @Test
    fun `large font on a short landscape window uses compact landscape instead of portrait pager`() {
        assertEquals(
            MusicPlayerLayout.COMPACT_LANDSCAPE,
            resolveMusicPlayerLayout(
                widthDp = 900,
                heightDp = 520,
                fontScale = 1.4f,
                isInPipMode = false,
            )
        )
        assertEquals(
            MusicPlayerLayout.COMPACT_PAGER,
            resolveMusicPlayerLayout(
                widthDp = 520,
                heightDp = 520,
                fontScale = 1.4f,
                isInPipMode = false,
            )
        )
    }

    @Test
    fun `real horizontal hinge overrides manual split and preserves clearance`() {
        assertEquals(
            MusicPlayerLayout.TABLETOP,
            resolveMusicPlayerLayout(
                widthDp = 900,
                heightDp = 760,
                isInPipMode = false,
                preference = MusicPlayerLayoutPreference.SPLIT,
                posture = AppFoldPosture.Tabletop,
                hingeOrientation = AppHingeOrientation.Horizontal,
                hingeStartDp = 350,
                hingeEndDp = 370,
                hasObstructingHinge = true,
            )
        )
        assertEquals(
            MusicTabletopPaneSizes(334, 52, 374),
            resolveMusicTabletopPaneSizes(760, hingeStartDp = 350, hingeEndDp = 370)
        )
    }

    @Test
    fun `vertical separating hinge uses book split only when both panes fit`() {
        assertEquals(
            MusicPlayerLayout.EXPANDED_SPLIT,
            resolveMusicPlayerLayout(
                widthDp = 840,
                heightDp = 700,
                isInPipMode = false,
                posture = AppFoldPosture.Book,
                hingeOrientation = AppHingeOrientation.Vertical,
                hingeStartDp = 410,
                hingeEndDp = 430,
                hasObstructingHinge = true,
            )
        )
        assertEquals(
            MusicPlayerLayout.COMPACT_PAGER,
            resolveMusicPlayerLayout(
                widthDp = 600,
                heightDp = 700,
                isInPipMode = false,
                hingeOrientation = AppHingeOrientation.Vertical,
                hingeStartDp = 250,
                hingeEndDp = 270,
                hasObstructingHinge = true,
            )
        )
    }

    @Test
    fun `compact artwork respects available height`() {
        assertEquals(
            288,
            resolveMusicArtworkSizeDp(
                availableWidthDp = 393,
                availableHeightDp = 720,
                layout = MusicPlayerLayout.COMPACT_PAGER
            )
        )
        assertEquals(
            240,
            resolveMusicArtworkSizeDp(
                availableWidthDp = 393,
                availableHeightDp = 320,
                layout = MusicPlayerLayout.COMPACT_PAGER
            )
        )
    }

    @Test
    fun `compact landscape artwork fills left pane for card and stays within height for square and lyrics mode`() {
        assertEquals(
            340,
            resolveCompactLandscapeArtworkWidthDp(
                paneWidthDp = 360,
                paneHeightDp = 310,
                coverStyle = MusicCoverStyle.APPLE_MUSIC_CARD,
                showLyricsControls = false,
            )
        )
        assertEquals(
            268,
            resolveCompactLandscapeArtworkWidthDp(
                paneWidthDp = 360,
                paneHeightDp = 310,
                coverStyle = MusicCoverStyle.APPLE_MUSIC_SQUARE,
                showLyricsControls = false,
            )
        )
        assertEquals(
            186,
            resolveCompactLandscapeArtworkWidthDp(
                paneWidthDp = 360,
                paneHeightDp = 310,
                coverStyle = MusicCoverStyle.TURNTABLE,
                showLyricsControls = true,
            )
        )
    }

    @Test
    fun `cover style cycles through card square and turntable`() {
        assertEquals(
            MusicCoverStyle.APPLE_MUSIC_SQUARE,
            resolveNextCoverStyle(MusicCoverStyle.APPLE_MUSIC_CARD)
        )
        assertEquals(
            MusicCoverStyle.TURNTABLE,
            resolveNextCoverStyle(MusicCoverStyle.APPLE_MUSIC_SQUARE)
        )
        assertEquals(
            MusicCoverStyle.APPLE_MUSIC_CARD,
            resolveNextCoverStyle(MusicCoverStyle.TURNTABLE)
        )
        assertEquals("宽屏", resolveCoverStyleShortLabel(MusicCoverStyle.APPLE_MUSIC_CARD))
        assertEquals("方图", resolveCoverStyleShortLabel(MusicCoverStyle.APPLE_MUSIC_SQUARE))
        assertEquals("转盘", resolveCoverStyleShortLabel(MusicCoverStyle.TURNTABLE))
    }

    @Test
    fun `large screen adaptive layout scales padding and gutters`() {
        assertEquals(48, resolveLargeScreenGutterDp(widthDp = 900))
        assertEquals(28, resolveLargeScreenGutterDp(widthDp = 700))
        assertEquals(48, resolveLargeScreenHorizontalPaddingDp(widthDp = 900))
        assertEquals(24, resolveLargeScreenHorizontalPaddingDp(widthDp = 700))
        assertEquals(1200, LARGE_SCREEN_MAX_CONTENT_WIDTH_DP)
    }

    @Test
    fun `book posture aligns expanded split panes around non-obstructing vertical hinge`() {
        val metrics = resolveMusicExpandedSplitMetrics(
            availableWidthDp = 840,
            posture = AppFoldPosture.Book,
            hingeOrientation = AppHingeOrientation.Vertical,
            hingeStartDp = 420,
            hingeEndDp = 420,
            hasObstructingHinge = false,
        )
        assertEquals(true, metrics.alignsToVerticalHinge)
        assertEquals(404f, metrics.primaryPaneWeight)
        assertEquals(404f, metrics.secondaryPaneWeight)
        assertEquals(0, metrics.horizontalPaddingDp)
        assertEquals(32, metrics.gutterDp)
        assertEquals(840, metrics.maxContentWidthDp)
    }

    @Test
    fun `flat unfolded layout uses balanced split weights instead of hinge alignment`() {
        val metrics = resolveMusicExpandedSplitMetrics(
            availableWidthDp = 840,
            posture = AppFoldPosture.Flat,
            hingeOrientation = AppHingeOrientation.Vertical,
            hingeStartDp = 420,
            hingeEndDp = 420,
            hasObstructingHinge = false,
        )
        assertEquals(false, metrics.alignsToVerticalHinge)
        assertEquals(1f, metrics.primaryPaneWeight)
        assertEquals(1.15f, metrics.secondaryPaneWeight)
        assertEquals(48, metrics.horizontalPaddingDp)
        assertEquals(48, metrics.gutterDp)
        assertEquals(1200, metrics.maxContentWidthDp)
    }

    @Test
    fun `layout transition animation runs for fold posture changes but skips pip and reduce motion`() {
        assertEquals(
            true,
            shouldAnimateMusicPlayerLayoutTransition(
                from = MusicPlayerLayout.COMPACT_PAGER,
                to = MusicPlayerLayout.EXPANDED_SPLIT,
                reduceMotion = false,
            )
        )
        assertEquals(
            true,
            shouldAnimateMusicPlayerLayoutTransition(
                from = MusicPlayerLayout.EXPANDED_SPLIT,
                to = MusicPlayerLayout.TABLETOP,
                reduceMotion = false,
            )
        )
        assertEquals(
            false,
            shouldAnimateMusicPlayerLayoutTransition(
                from = MusicPlayerLayout.COMPACT_PAGER,
                to = MusicPlayerLayout.EXPANDED_SPLIT,
                reduceMotion = true,
            )
        )
        assertEquals(
            false,
            shouldAnimateMusicPlayerLayoutTransition(
                from = MusicPlayerLayout.EXPANDED_SPLIT,
                to = MusicPlayerLayout.PIP_ARTWORK,
                reduceMotion = false,
            )
        )
    }

    @Test
    fun `queue list initial scroll lands near current playing item with leading context`() {
        assertEquals(0, resolveMusicQueueInitialScrollIndex(queueSize = 0, currentIndex = 0))
        assertEquals(0, resolveMusicQueueInitialScrollIndex(queueSize = 10, currentIndex = 0))
        assertEquals(0, resolveMusicQueueInitialScrollIndex(queueSize = 10, currentIndex = 1))
        assertEquals(24, resolveMusicQueueInitialScrollIndex(queueSize = 50, currentIndex = 25))
        assertEquals(48, resolveMusicQueueInitialScrollIndex(queueSize = 50, currentIndex = 99))
        assertEquals(0, resolveMusicQueueInitialScrollIndex(queueSize = 50, currentIndex = -5))
    }
}
