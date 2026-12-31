package com.android.purebilibili.feature.video.screen

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.TabletCommentPanelWidthPreset
import com.android.purebilibili.core.store.TabletSecondaryDefaultTab
import com.android.purebilibili.data.model.response.Dimension
import com.android.purebilibili.data.model.response.Page
import com.android.purebilibili.data.model.response.ViewInfo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LargeScreenVideoLayoutPolicyTest {
    @Test
    fun unfoldedWindowCanFreeReadingSpaceWithoutGrowingAShortPlayer() {
        val stacked = resolveLargeScreenVideoMetrics(800f, 900f, isVerticalVideo = false)
        assertEquals(LargeScreenVideoLayoutMode.AlmostSquare, stacked.mode)
        assertEquals(225f, resolveStackedCompactHeightDp(stacked.playerHeightDp, 900f))
        assertEquals(150f, resolveStackedCompactHeightDp(150f, 900f))
        val split = resolveLargeScreenVideoMetrics(800f, 900f, isVerticalVideo = true, enableVerticalExpand = true)
        assertEquals(LargeScreenVideoLayoutMode.Split, split.mode)
    }


    @Test
    fun defaultScrollKeepsTallVideoVisibleUntilManualPause() {
        val mode = SettingsManager.resolvePortraitPlayerCollapseModePreference(null, null)
        val compact = resolvePortraitInlinePlayerLayoutSpec(360f, 800f, isCollapsed = true)
        for (dimension in listOf(Dimension(1080, 1920), Dimension(1080, 1440), Dimension(1080, 1080), Dimension(1440, 1080))) {
            val info = ViewInfo(bvid = "a", cid = 1, dimension = dimension)
            val aspect = resolvePhoneInlineVideoAspectRatio(info, "a", 1)
            val tall = usesTallPlayerCollapseRule(dimension.isVertical, aspect)
            assertTrue(mode.allowsCollapse(tall, isPlaybackPaused = false))
            val expanded = if (dimension.isVertical) {
                resolvePortraitInlinePlayerLayoutSpec(360f, 800f, isCollapsed = false).heightDp
            } else resolvePhoneInlineVideoViewportHeightDp(360f, 800f, false, aspect)
            val playing = resolvePlayingCollapseHeightDp(tall, expanded, compact.heightDp)
            assertEquals(202.5f, playing, 0.01f)
            assertTrue(playing < expanded)
            val paused = shouldHidePausedInlinePlayerForComments(mode, 0, true, isVerticalVideo = tall)
            assertEquals(56f, resolveInlinePlayerCollapsedViewportHeightDp(playing, paused, true))
        }
    }

    @Test
    fun widePlaybackStaysPinnedWhilePlayingAndCollapsesWhenPausedByDefault() {
        val mode = SettingsManager.resolvePortraitPlayerCollapseModePreference(null, null)
        for (aspect in listOf(16f / 9f, 21f / 9f)) {
            val tall = usesTallPlayerCollapseRule(false, aspect)
            assertFalse(tall)
            assertFalse(mode.allowsCollapse(tall, isPlaybackPaused = false))
            assertTrue(mode.allowsCollapse(tall, isPlaybackPaused = true))
        }
        assertEquals(160f, resolvePlayingCollapseHeightDp(true, 160f, 202.5f))
    }

    @Test
    fun phoneInlineHeightFitsCurrentPageWithoutCroppingFourByThreeVideo() {
        val info = ViewInfo(
            bvid = "video-a", cid = 1,
            dimension = Dimension(1440, 1080),
            pages = listOf(Page(cid = 1), Page(cid = 2, dimension = Dimension(1920, 1080))),
        )
        assertEquals(270f, resolvePhoneInlineVideoViewportHeightDp(
            360f, 800f, false, resolvePhoneInlineVideoAspectRatio(info, "video-a", 1),
        ), 0.01f)
        assertEquals(202.5f, resolvePhoneInlineVideoViewportHeightDp(
            360f, 800f, false, resolvePhoneInlineVideoAspectRatio(info, "video-a", 2),
        ), 0.01f)
    }

    @Test
    fun missingPageDimensionsAndDifferentVideoDoNotReusePreviousAspectRatio() {
        val info = ViewInfo(
            bvid = "video-a", cid = 1,
            dimension = Dimension(1440, 1080),
            pages = listOf(Page(cid = 1), Page(cid = 2)),
        )
        assertEquals(PHONE_DETAIL_VIDEO_ASPECT_RATIO, resolvePhoneInlineVideoAspectRatio(info, "video-b", 1))
        assertEquals(PHONE_DETAIL_VIDEO_ASPECT_RATIO, resolvePhoneInlineVideoAspectRatio(info, "video-a", 2))
        assertEquals(PHONE_DETAIL_VIDEO_ASPECT_RATIO, resolvePhoneInlineVideoAspectRatio(null, "video-a", 1))
    }

    @Test
    fun rotatedLandscapeMetadataAndCoverHeightLimitAreRespected() {
        val info = ViewInfo(bvid = "video-a", cid = 1, dimension = Dimension(1080, 1440, rotate = 90))
        val ratio = resolvePhoneInlineVideoAspectRatio(info, "video-a", 1)
        assertEquals(4f / 3f, ratio, 0.001f)
        assertEquals(230f, resolvePhoneInlineVideoViewportHeightDp(672f, 460f, true, ratio), 0.01f)
        assertEquals(PHONE_DETAIL_VIDEO_ASPECT_RATIO, resolvePhoneInlineVideoAspectRatio(
            info.copy(dimension = Dimension(1080, 1920)), "video-a", 1,
        ))
    }

    @Test
    fun landscapeLayoutHidesIntroRelatedAndHonorsConfiguredDefaultTab() {
        assertFalse(resolveShowRelatedInIntro(LargeScreenVideoLayoutMode.Landscape))
        assertTrue(resolveShowRelatedInIntro(LargeScreenVideoLayoutMode.AlmostSquare))
        assertTrue(resolveIncludeRelatedTabInSecondary(LargeScreenVideoLayoutMode.Landscape))
        assertFalse(resolveIncludeRelatedTabInSecondary(LargeScreenVideoLayoutMode.AlmostSquare))
        assertTrue(
            resolveRelatedTabFirstInSecondary(
                LargeScreenVideoLayoutMode.Landscape,
                TabletSecondaryDefaultTab.RELATED,
            ),
        )
        assertFalse(
            resolveRelatedTabFirstInSecondary(
                LargeScreenVideoLayoutMode.Landscape,
                TabletSecondaryDefaultTab.COMMENTS,
            ),
        )
        assertFalse(
            resolveRelatedTabFirstInSecondary(
                LargeScreenVideoLayoutMode.AlmostSquare,
                TabletSecondaryDefaultTab.RELATED,
            ),
        )
        val source = java.io.File(
            "app/src/main/java/com/android/purebilibili/feature/video/screen/LargeScreenVideoLayout.kt"
        ).takeIf { it.exists() } ?: java.io.File(
            "src/main/java/com/android/purebilibili/feature/video/screen/LargeScreenVideoLayout.kt"
        )
        val text = source.readText()
        assertTrue(text.contains("includeRelatedTab = resolveIncludeRelatedTabInSecondary(metrics.mode)"))
        assertTrue(text.contains("defaultTab = secondaryDefaultTab"))
        assertTrue(text.contains("includeOwnerUploadsTab = true"))
        assertTrue(text.contains("showRelatedVideos = showRelatedInIntro"))
        assertTrue(text.contains("LargeScreenVideoLayoutMode.AlmostSquare"))
        assertFalse(text.contains("fixedTab = TabletSecondaryTab.COLLECTION"))
    }

    @Test
    fun collectionGetsOwnColumnOnlyWhenEachPaneIsAtLeast280dp() {
        assertFalse(
            shouldUseDedicatedCollectionColumn(
                availableWidthDp = 800f,
                hasCollection = true,
            )
        )
        assertTrue(
            shouldUseDedicatedCollectionColumn(
                availableWidthDp = 960f,
                hasCollection = true,
            )
        )
        assertFalse(
            shouldUseDedicatedCollectionColumn(
                availableWidthDp = 1280f,
                hasCollection = false,
            )
        )
    }

    @Test
    fun landscapeTabletUsesLeftPlayerAndClampedSidePane() {
        val metrics = resolveLargeScreenVideoMetrics(
            windowWidthDp = 1280f,
            windowHeightDp = 800f,
            isVerticalVideo = false,
        )
        assertEquals(LargeScreenVideoLayoutMode.Landscape, metrics.mode)
        assertTrue(metrics.introBelowPlayer)
        assertTrue(metrics.sidePaneWidthDp in 280f..425f)
        assertEquals(1280f - metrics.sidePaneWidthDp, metrics.playerWidthDp, 0.5f)
        assertEquals(metrics.playerWidthDp / (16f / 9f), metrics.playerHeightDp, 1f)
    }

    @Test
    fun commentWidthPresetsResizeLandscapeSidePaneAndPlayer() {
        val metrics = TabletCommentPanelWidthPreset.entries.map { preset ->
            resolveLargeScreenVideoMetrics(
                windowWidthDp = 1280f,
                windowHeightDp = 800f,
                isVerticalVideo = false,
                commentWidthPreset = preset,
            )
        }
        assertTrue(metrics.zipWithNext().all { (narrower, wider) ->
            narrower.sidePaneWidthDp < wider.sidePaneWidthDp
        })
        metrics.forEach {
            assertEquals(LargeScreenVideoLayoutMode.Landscape, it.mode)
            assertEquals(1280f, it.sidePaneWidthDp + it.playerWidthDp, 0.01f)
            assertEquals(it.playerWidthDp / LARGE_SCREEN_VIDEO_ASPECT_16_9, it.playerHeightDp, 0.01f)
        }
    }

    @Test
    fun widerCommentPaneKeepsFullHeightVerticalPlayerBetweenSidePanes() {
        val standard = resolveLargeScreenVideoMetrics(1280f, 800f, true, enableVerticalExpand = true)
        val wide = resolveLargeScreenVideoMetrics(
            1280f, 800f, true,
            enableVerticalExpand = true,
            commentWidthPreset = TabletCommentPanelWidthPreset.ULTRA_WIDE,
        )
        assertEquals(LargeScreenVideoLayoutMode.VerticalThreePane, wide.mode)
        assertEquals(standard.playerWidthDp, wide.playerWidthDp)
        assertEquals(standard.playerHeightDp, wide.playerHeightDp)
        assertTrue(wide.sidePaneWidthDp > standard.sidePaneWidthDp)
        assertTrue(1280f - wide.playerWidthDp - wide.sidePaneWidthDp >= LARGE_SCREEN_VIDEO_MIN_SIDE_PANE_DP)
    }

    @Test
    fun verticalVideoInLandscapeUsesThreePanes() {
        val metrics = resolveLargeScreenVideoMetrics(
            windowWidthDp = 1280f,
            windowHeightDp = 800f,
            isVerticalVideo = true,
            enableVerticalExpand = true,
        )
        assertEquals(LargeScreenVideoLayoutMode.VerticalThreePane, metrics.mode)
        assertFalse(metrics.introBelowPlayer)
        assertEquals(800f / (16f / 9f), metrics.playerWidthDp, 1f)
        assertEquals((1280f - metrics.playerWidthDp) / 2f, metrics.sidePaneWidthDp, 1f)
    }

    @Test
    fun nearSquareVerticalVideoUsesFullHeightStageWithSingleSidePane() {
        val metrics = resolveLargeScreenVideoMetrics(
            windowWidthDp = 880f,
            windowHeightDp = 900f,
            isVerticalVideo = true,
            enableVerticalExpand = true,
        )
        assertEquals(LargeScreenVideoLayoutMode.Split, metrics.mode)
        assertFalse(metrics.introBelowPlayer)
        assertEquals(900f / (16f / 9f), metrics.playerWidthDp, 1f)
        assertEquals(900f, metrics.playerHeightDp, 1f)
        assertEquals(880f - metrics.playerWidthDp, metrics.sidePaneWidthDp, 1f)
    }

    @Test
    fun tallNearSquareVerticalVideoCentersStageBetweenTwoSidePanes() {
        val metrics = resolveLargeScreenVideoMetrics(
            windowWidthDp = 1150f,
            windowHeightDp = 1000f,
            isVerticalVideo = true,
            enableVerticalExpand = true,
        )
        assertEquals(LargeScreenVideoLayoutMode.VerticalThreePane, metrics.mode)
        assertFalse(metrics.introBelowPlayer)
        assertEquals(1000f / (16f / 9f), metrics.playerWidthDp, 1f)
        assertEquals((1150f - metrics.playerWidthDp) / 2f, metrics.sidePaneWidthDp, 1f)
    }

    @Test
    fun narrowPortraitVerticalVideoKeepsAlmostSquareFallback() {
        val metrics = resolveLargeScreenVideoMetrics(
            windowWidthDp = 665f,
            windowHeightDp = 940f,
            isVerticalVideo = true,
            enableVerticalExpand = true,
        )
        assertEquals(LargeScreenVideoLayoutMode.AlmostSquare, metrics.mode)
        assertTrue(metrics.introBelowPlayer)
    }

    @Test
    fun compactPortraitStaysOnPhoneLayout() {
        assertFalse(
            shouldUseLargeScreenVideoLayout(
                windowWidthDp = 393f,
                windowHeightDp = 851f,
                horizontalAdaptationEnabled = true,
            )
        )
        // Narrow portrait floating/split windows (< 600dp) stay on phone single-column layout so
        // AppSplitLayout SinglePane never drops comments/related tabs.
        assertFalse(
            shouldUseLargeScreenVideoLayout(
                windowWidthDp = 412f,
                windowHeightDp = 560f,
                horizontalAdaptationEnabled = true,
            )
        )
        val metrics = resolveLargeScreenVideoMetrics(
            windowWidthDp = 393f,
            windowHeightDp = 851f,
            isVerticalVideo = false,
        )
        assertEquals(LargeScreenVideoLayoutMode.Phone, metrics.mode)
    }

    @Test
    fun disabledHorizontalAdaptationNeverEntersLargeScreenLayout() {
        assertFalse(
            shouldUseLargeScreenVideoLayout(
                windowWidthDp = 1280f,
                windowHeightDp = 800f,
                horizontalAdaptationEnabled = false,
            )
        )
    }

    @Test
    fun verticalVideoDefaultsToLandscapeWithoutExpand() {
        val metrics = resolveLargeScreenVideoMetrics(
            windowWidthDp = 1280f,
            windowHeightDp = 800f,
            isVerticalVideo = true,
        )
        assertEquals(LargeScreenVideoLayoutMode.Landscape, metrics.mode)
    }

    @Test
    fun landscapeSidePaneStaysBetween280And425() {
        val width = resolveLargeScreenLandscapePlayerWidthDp(1280f, 800f)
        val side = 1280f - width
        assertTrue(side in 280f..425f)
    }

    @Test
    fun foldableCoverLandscape_staysOnPhoneLayout() {
        assertFalse(
            shouldUseLargeScreenVideoLayout(
                windowWidthDp = 672f,
                windowHeightDp = 460f,
                horizontalAdaptationEnabled = true,
                isFoldableCoverWindow = true,
            )
        )
    }

    @Test
    fun puraXMaxCoverPortrait_reservesScrollableDetailViewport() {
        // Pura X Max cover display: 1848 x 1264 px. Its landscape-natural cover window is about
        // 672 x 460dp even when the device is held in its normal portrait posture.
        assertEquals(
            230f,
            resolvePhoneInlineVideoViewportHeightDp(
                windowWidthDp = 672f,
                windowHeightDp = 460f,
                isFoldableCoverWindow = true,
            ),
            0.1f,
        )
    }

    @Test
    fun regularPhone_keepsFullWidthSixteenByNinePlayer() {
        assertEquals(
            393f * 9f / 16f,
            resolvePhoneInlineVideoViewportHeightDp(
                windowWidthDp = 393f,
                windowHeightDp = 851f,
                isFoldableCoverWindow = false,
            ),
            0.1f,
        )
    }

    @Test
    fun puraXMaxInnerPortrait_entersAlmostSquareLayout() {
        // Pura X Max inner display: 1828 x 2584 px, aspect ratio ~ 0.7074
        // With density ~ 2.75, width ~ 665dp, height ~ 940dp
        assertTrue(
            shouldUseLargeScreenVideoLayout(
                windowWidthDp = 665f,
                windowHeightDp = 940f,
                horizontalAdaptationEnabled = true,
                isFoldableCoverWindow = false,
            )
        )
        val metrics = resolveLargeScreenVideoMetrics(
            windowWidthDp = 665f,
            windowHeightDp = 940f,
            isVerticalVideo = false,
        )
        assertEquals(LargeScreenVideoLayoutMode.AlmostSquare, metrics.mode)
        assertEquals(940f * 0.4f, metrics.playerHeightDp, 1f)
    }

    @Test
    fun wideningCompanionSplitPaneInAlmostSquareScalesPlayerHeightWithSixteenByNineWidth() {
        val narrowSplit = resolveLargeScreenVideoMetrics(
            windowWidthDp = 640f,
            windowHeightDp = 800f,
            isVerticalVideo = false,
        )
        val mediumSplit = resolveLargeScreenVideoMetrics(
            windowWidthDp = 768f,
            windowHeightDp = 800f,
            isVerticalVideo = false,
        )
        val wideSplit = resolveLargeScreenVideoMetrics(
            windowWidthDp = 935f,
            windowHeightDp = 800f,
            isVerticalVideo = false,
        )

        assertEquals(LargeScreenVideoLayoutMode.AlmostSquare, narrowSplit.mode)
        assertEquals(LargeScreenVideoLayoutMode.AlmostSquare, mediumSplit.mode)
        assertEquals(LargeScreenVideoLayoutMode.AlmostSquare, wideSplit.mode)
        assertEquals(640f / LARGE_SCREEN_VIDEO_ASPECT_16_9, narrowSplit.playerHeightDp, 0.5f)
        assertEquals(768f / LARGE_SCREEN_VIDEO_ASPECT_16_9, mediumSplit.playerHeightDp, 0.5f)
        assertEquals(800f * LARGE_SCREEN_VIDEO_SQUARE_MAX_PLAYER_HEIGHT_FRACTION, wideSplit.playerHeightDp, 0.5f)
        assertTrue(mediumSplit.playerHeightDp > narrowSplit.playerHeightDp)
        assertTrue(wideSplit.playerHeightDp > mediumSplit.playerHeightDp)
    }

    @Test
    fun landscapeTheaterIsAvailableOnlyForStageLayouts() {
        assertTrue(
            resolveLargeScreenTheaterAvailable(
                windowWidthDp = 1200f,
                windowHeightDp = 800f,
                mode = LargeScreenVideoLayoutMode.Landscape,
            )
        )
        assertTrue(
            resolveLargeScreenTheaterAvailable(
                windowWidthDp = 1200f,
                windowHeightDp = 800f,
                mode = LargeScreenVideoLayoutMode.Split,
            )
        )
        assertFalse(
            resolveLargeScreenTheaterAvailable(
                windowWidthDp = 1200f,
                windowHeightDp = 800f,
                mode = LargeScreenVideoLayoutMode.AlmostSquare,
            )
        )
        assertFalse(
            resolveLargeScreenTheaterAvailable(
                windowWidthDp = 800f,
                windowHeightDp = 1200f,
                mode = LargeScreenVideoLayoutMode.Split,
            )
        )
    }

    @Test
    fun supportingInfoIsSurfacedInLandscapeAndThreePaneLeftColumns() {
        assertTrue(resolveShowSupportingInfoInIntro(LargeScreenVideoLayoutMode.Landscape))
        assertTrue(resolveShowSupportingInfoInIntro(LargeScreenVideoLayoutMode.VerticalThreePane))
        assertFalse(resolveShowSupportingInfoInIntro(LargeScreenVideoLayoutMode.AlmostSquare))
        assertFalse(resolveShowSupportingInfoInIntro(LargeScreenVideoLayoutMode.Split))
        assertFalse(resolveShowSupportingInfoInIntro(LargeScreenVideoLayoutMode.Phone))
    }

    @Test
    fun introSecondaryStreamComplementsRightPaneWithoutDuplication() {
        // 右栏默认展示相关推荐时，左栏补充热门评论精选
        assertEquals(
            LargeScreenIntroSecondaryStream.HotComments,
            resolveLargeScreenIntroSecondaryStream(
                showSupportingInfo = true,
                showRelatedInIntro = false,
                useThreePaneLayout = false,
                relatedTabFirstInSecondary = true,
                detailRelatedVisible = true,
            ),
        )
        // 右栏默认展示评论时，左栏补充推荐视频预览
        assertEquals(
            LargeScreenIntroSecondaryStream.RelatedPreview,
            resolveLargeScreenIntroSecondaryStream(
                showSupportingInfo = true,
                showRelatedInIntro = false,
                useThreePaneLayout = false,
                relatedTabFirstInSecondary = false,
                detailRelatedVisible = true,
            ),
        )
        // 隐藏相关推荐时不再左栏补推荐
        assertEquals(
            LargeScreenIntroSecondaryStream.None,
            resolveLargeScreenIntroSecondaryStream(
                showSupportingInfo = true,
                showRelatedInIntro = false,
                useThreePaneLayout = false,
                relatedTabFirstInSecondary = false,
                detailRelatedVisible = false,
            ),
        )
        // 三栏布局 / 近似方形（已自带推荐）不重复展示
        assertEquals(
            LargeScreenIntroSecondaryStream.None,
            resolveLargeScreenIntroSecondaryStream(
                showSupportingInfo = true,
                showRelatedInIntro = false,
                useThreePaneLayout = true,
                relatedTabFirstInSecondary = true,
                detailRelatedVisible = true,
            ),
        )
        assertEquals(
            LargeScreenIntroSecondaryStream.None,
            resolveLargeScreenIntroSecondaryStream(
                showSupportingInfo = true,
                showRelatedInIntro = true,
                useThreePaneLayout = false,
                relatedTabFirstInSecondary = false,
                detailRelatedVisible = true,
            ),
        )
    }

    @Test
    fun inWindowFullscreenMorphSkipsSurfaceViewAndAnimatesTextureView() {
        val inlineBounds = Rect(0f, 0f, 1760f, 990f)
        val rootSize = Size(2880f, 1800f)
        assertFalse(
            shouldAnimateLargeScreenInWindowFullscreen(
                enabled = true,
                previousFullscreen = false,
                isFullscreenMode = true,
                reducedMotion = false,
                surfaceTransformSupported = false,
                inlineBounds = inlineBounds,
                rootSize = rootSize,
            ),
        )
        assertTrue(
            shouldAnimateLargeScreenInWindowFullscreen(
                enabled = true,
                previousFullscreen = false,
                isFullscreenMode = true,
                reducedMotion = false,
                surfaceTransformSupported = true,
                inlineBounds = inlineBounds,
                rootSize = rootSize,
            ),
        )
        assertFalse(
            shouldAnimateLargeScreenInWindowFullscreen(
                enabled = true,
                previousFullscreen = false,
                isFullscreenMode = true,
                reducedMotion = true,
                surfaceTransformSupported = true,
                inlineBounds = inlineBounds,
                rootSize = rootSize,
            ),
        )
    }

    @Test
    fun inWindowFullscreenHostEnablesOnTabletAndSkipsOrientationDrivenOrTabletop() {
        assertTrue(
            shouldEnableLargeScreenInWindowFullscreenHost(
                useLargeScreenLayout = true,
                isOrientationDrivenFullscreen = false,
                isTabletopPosture = false,
                isInPipMode = false,
            ),
        )
        assertFalse(
            shouldEnableLargeScreenInWindowFullscreenHost(
                useLargeScreenLayout = true,
                isOrientationDrivenFullscreen = true,
                isTabletopPosture = false,
                isInPipMode = false,
            ),
        )
        assertFalse(
            shouldEnableLargeScreenInWindowFullscreenHost(
                useLargeScreenLayout = true,
                isOrientationDrivenFullscreen = false,
                isTabletopPosture = true,
                isInPipMode = false,
            ),
        )
        assertFalse(
            shouldEnableLargeScreenInWindowFullscreenHost(
                useLargeScreenLayout = true,
                isOrientationDrivenFullscreen = false,
                isTabletopPosture = false,
                isInPipMode = false,
                isHingeSplitPane = true,
            ),
        )
        // 单列不旋屏折叠屏/平板开启 allowSingleColumnInWindow 时同样启用同窗等比缩放
        assertTrue(
            shouldEnableLargeScreenInWindowFullscreenHost(
                useLargeScreenLayout = false,
                isOrientationDrivenFullscreen = false,
                isTabletopPosture = false,
                isInPipMode = false,
                allowSingleColumnInWindow = true,
            ),
        )
        assertFalse(
            shouldEnableLargeScreenInWindowFullscreenHost(
                useLargeScreenLayout = false,
                isOrientationDrivenFullscreen = true,
                isTabletopPosture = false,
                isInPipMode = false,
                allowSingleColumnInWindow = true,
            ),
        )
    }

    @Test
    fun inWindowFullscreenEnterAndExitUseUniformScaleWithoutAspectDistortion() {
        val inlineBounds = Rect(0f, 120f, 1600f, 1020f)
        val windowSize = Size(2560f, 1600f)

        val enterStart = resolveLargeScreenFullscreenEnterFrame(
            inlineBounds = inlineBounds,
            windowSize = windowSize,
            progress = 0f,
            reducedMotion = false,
            videoAspect = 16f / 9f,
        )
        assertEquals(enterStart.scaleX, enterStart.scaleY, 0.0001f)
        assertTrue(enterStart.scaleX in 0.2f..1f)
        assertTrue(enterStart.clip)
        assertTrue(enterStart.clipRect != null)

        val enterEnd = resolveLargeScreenFullscreenEnterFrame(
            inlineBounds = inlineBounds,
            windowSize = windowSize,
            progress = 1f,
            reducedMotion = false,
            videoAspect = 16f / 9f,
        )
        assertEquals(LargeScreenFullscreenLayerFrame.Identity, enterEnd)

        val exitStart = resolveLargeScreenFullscreenExitFrame(
            inlineBounds = inlineBounds,
            windowSize = windowSize,
            progress = 0f,
            reducedMotion = false,
            videoAspect = 16f / 9f,
        )
        assertEquals(exitStart.scaleX, exitStart.scaleY, 0.0001f)
        assertTrue(exitStart.scaleX > 1f)
    }

    @Test
    fun singleColumnTabletWithHorizontalAdaptationOffKeepsDetailUsableForFourByThreeAndPortraitVideos() {
        val previewHeight16By9 = resolvePhoneInlineVideoViewportHeightDp(
            windowWidthDp = 1280f,
            windowHeightDp = 800f,
            isFoldableCoverWindow = false,
        )
        val loadedHeight4By3 = resolvePhoneInlineVideoViewportHeightDp(
            windowWidthDp = 1280f,
            windowHeightDp = 800f,
            isFoldableCoverWindow = false,
            videoAspectRatio = 4f / 3f,
        )
        assertEquals(800f * PHONE_INLINE_MAX_PLAYER_HEIGHT_FRACTION, previewHeight16By9, 0.5f)
        assertEquals(previewHeight16By9, loadedHeight4By3, 0.5f)
        assertTrue(800f - loadedHeight4By3 >= PHONE_INLINE_MIN_DETAIL_HEIGHT_DP)

        val verticalExpanded = resolvePortraitInlinePlayerLayoutSpec(
            screenWidthDp = 1280f,
            screenHeightDp = 800f,
            isCollapsed = false,
        )
        val verticalCollapsed = resolvePortraitInlinePlayerLayoutSpec(
            screenWidthDp = 1280f,
            screenHeightDp = 800f,
            isCollapsed = true,
        )
        assertTrue(verticalExpanded.heightDp <= previewHeight16By9 + 0.5f)
        assertTrue(verticalCollapsed.heightDp < verticalExpanded.heightDp)
        assertTrue(800f - verticalExpanded.heightDp >= PHONE_INLINE_MIN_DETAIL_HEIGHT_DP)
    }

    @Test
    fun narrowLandscapeSplitAndFreeformFallbackToSingleColumnWhileMediumWindowsClampPresets() {
        assertFalse(
            shouldUseLargeScreenVideoLayout(
                windowWidthDp = 480f,
                windowHeightDp = 360f,
                horizontalAdaptationEnabled = true,
            )
        )
        val narrowMetrics = resolveLargeScreenVideoMetrics(
            windowWidthDp = 480f,
            windowHeightDp = 360f,
            isVerticalVideo = false,
        )
        assertEquals(LargeScreenVideoLayoutMode.Phone, narrowMetrics.mode)
        assertEquals(0f, narrowMetrics.sidePaneWidthDp)
        assertTrue(360f - narrowMetrics.playerHeightDp >= 180f)

        // 600×360dp 与 640×360dp 下不同宽度预设既保证右栏不被挤压，也不挤压左栏播放器。
        for (preset in TabletCommentPanelWidthPreset.entries) {
            val metrics600 = resolveLargeScreenVideoMetrics(
                windowWidthDp = 600f,
                windowHeightDp = 360f,
                isVerticalVideo = false,
                commentWidthPreset = preset,
            )
            assertEquals(LargeScreenVideoLayoutMode.Landscape, metrics600.mode)
            assertTrue(metrics600.sidePaneWidthDp >= 238f - 0.1f)
            assertTrue(metrics600.playerWidthDp >= LARGE_SCREEN_VIDEO_MIN_PLAYER_WIDTH_DP - 0.1f)
            assertEquals(600f, metrics600.sidePaneWidthDp + metrics600.playerWidthDp, 0.1f)
        }

        // 横屏 640×360dp 竖屏视频两侧不足 280dp，不应硬切三栏，应退为双栏 Split。
        val compactLandscapeVertical = resolveLargeScreenVideoMetrics(
            windowWidthDp = 640f,
            windowHeightDp = 360f,
            isVerticalVideo = true,
            enableVerticalExpand = true,
        )
        assertEquals(LargeScreenVideoLayoutMode.Split, compactLandscapeVertical.mode)
        assertTrue(compactLandscapeVertical.sidePaneWidthDp >= LARGE_SCREEN_VIDEO_MIN_SIDE_PANE_DP)
        val widths = listOf(
            TabletCommentPanelWidthPreset.COMPACT, TabletCommentPanelWidthPreset.STANDARD,
            TabletCommentPanelWidthPreset.WIDE, TabletCommentPanelWidthPreset.ULTRA_WIDE,
        ).map { preset ->
            resolveLargeScreenVideoMetrics(640f, 360f, true, true, preset).sidePaneWidthDp
        }
        assertTrue(widths.zipWithNext().all { (left, right) -> left <= right })

        // 极矮自由窗口 640×240dp 下方不足简介高度时切为 Split，仍保底 280dp 侧栏。
        val shortFreeform = resolveLargeScreenVideoMetrics(
            windowWidthDp = 640f,
            windowHeightDp = 240f,
            isVerticalVideo = false,
        )
        assertEquals(LargeScreenVideoLayoutMode.Split, shortFreeform.mode)
        assertFalse(shortFreeform.introBelowPlayer)
        assertTrue(shortFreeform.sidePaneWidthDp >= LARGE_SCREEN_VIDEO_MIN_SIDE_PANE_DP)
    }
}
