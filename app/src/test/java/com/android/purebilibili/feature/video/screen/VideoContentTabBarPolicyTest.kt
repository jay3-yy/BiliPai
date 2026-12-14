package com.android.purebilibili.feature.video.screen

import com.android.purebilibili.core.ui.AppTopTabPresentation
import com.android.purebilibili.feature.video.policy.reduceVideoDetailPreScroll
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VideoContentTabBarPolicyTest {

    @Test
    fun `native header follows the first comment in both directions without jumping at the top`() {
        val offsets = listOf(0, 1, 21, 57, 68, 80, 68, 42, 4, 0)
        assertEquals(
            listOf(68, 67, 47, 11, 0, 0, 0, 26, 64, 68),
            offsets.map { visibleCommentHeaderHeightPx(68, 0, it) },
        )
        assertEquals(0, visibleCommentHeaderHeightPx(68, 2, 0))
        assertEquals(0, visibleCommentHeaderHeightPx(0, 0, 0))
    }

    @Test
    fun `remaining drag moves the native header and comments together when the player reaches its limit`() {
        val update = requireNotNull(reduceVideoDetailPreScroll(
            currentOffsetPx = -190f,
            deltaPx = -30f,
            minOffsetPx = -200f,
            inlinePortraitScrollEnabled = true,
            isPortraitFullscreen = false,
        ))
        assertEquals(-10f, update.consumedDeltaPx)
        val listOffset = (30f + update.consumedDeltaPx).toInt()
        assertEquals(36, visibleCommentHeaderHeightPx(56, 0, listOffset))
        assertEquals(76, visibleCommentHeaderHeightPx(96, 0, listOffset))
    }

    @Test
    fun `shared top material follows visible comment fraction continuously through pager settle`() {
        val pagePositions = listOf(0f, 0.25f, 0.5f, 0.75f, 1f, 0.75f, 0.5f, 0.25f, 0f)
        for (position in pagePositions) {
            assertEquals(position, resolveVideoContentCommentChromeHeightFraction(position), 0.0001f)
        }
        // At the intro endpoint, beginning or ending a scroll cannot extend the material.
        assertEquals(0f, resolveVideoContentCommentChromeHeightFraction(0f), 0.0001f)
        assertEquals(1f, resolveVideoContentCommentChromeHeightFraction(1.01f), 0.0001f)
        assertEquals(0f, resolveVideoContentCommentChromeHeightFraction(-0.01f), 0.0001f)
        assertEquals(0f, resolveVideoContentCommentChromeHeightFraction(Float.NaN), 0.0001f)
    }

    @Test
    fun `pager motion does not reveal collapsed comment tabs or reset their height`() {
        for (pagerScrolling in listOf(false, true, false)) {
            val keepCollapsed = shouldKeepVideoContentTabBarCollapse(
                settingEnabled = true,
                selectedTabIndex = 1,
            )
            assertTrue(keepCollapsed)
            // Cover both mid-collapse at the list top and fully hidden while browsing.
            for (listAtTop in listOf(true, false)) {
                assertEquals(
                    if (listAtTop) 0.5f else 1f,
                    resolveVideoContentTabBarCollapseProgress(
                        collapsePx = 40f,
                        maxCollapsePx = 80f,
                        selectedTabIndex = 1,
                        listAtTop = listAtTop,
                        enabled = keepCollapsed,
                    ),
                )
                assertEquals(
                    if (listAtTop) 40f else 80f,
                    resolveVideoContentTabBarCollapsePxWhenListLeavesTop(
                        collapsePx = 40f,
                        maxCollapsePx = 80f,
                        listAtTop = listAtTop,
                        enabled = keepCollapsed,
                    ),
                )
            }
        }
        assertFalse(shouldKeepVideoContentTabBarCollapse(true, 0))
        assertFalse(shouldKeepVideoContentTabBarCollapse(false, 1))
    }

    @Test
    fun `comment list at top only when first item and zero offset`() {
        assertTrue(isVideoContentCommentListAtTop(0, 0))
        assertFalse(isVideoContentCommentListAtTop(0, 1))
        assertFalse(isVideoContentCommentListAtTop(1, 0))
    }

    @Test
    fun `collapse progress follows nested collapse px and snaps full when list leaves top`() {
        assertEquals(
            0f,
            resolveVideoContentTabBarCollapseProgress(
                collapsePx = 80f,
                maxCollapsePx = 80f,
                selectedTabIndex = 1,
                listAtTop = false,
                enabled = false,
            ),
        )
        assertEquals(
            0f,
            resolveVideoContentTabBarCollapseProgress(
                collapsePx = 20f,
                maxCollapsePx = 80f,
                selectedTabIndex = 0,
                listAtTop = true,
            ),
        )
        assertEquals(
            0.25f,
            resolveVideoContentTabBarCollapseProgress(
                collapsePx = 20f,
                maxCollapsePx = 80f,
                selectedTabIndex = 1,
                listAtTop = true,
            ),
        )
        assertEquals(
            1f,
            resolveVideoContentTabBarCollapseProgress(
                collapsePx = 10f,
                maxCollapsePx = 80f,
                selectedTabIndex = 1,
                listAtTop = false,
            ),
        )
    }

    @Test
    fun `preScroll collapses with downward content scroll and can reverse expand at top`() {
        val collapse = reduceVideoContentTabBarCollapseOnPreScroll(
            collapsePx = 10f,
            maxCollapsePx = 80f,
            availableY = -30f,
            listAtTop = true,
            enabled = true,
        )
        assertEquals(40f, collapse!!.nextCollapsePx)
        assertEquals(-30f, collapse.consumedY)

        val expand = reduceVideoContentTabBarCollapseOnPreScroll(
            collapsePx = 40f,
            maxCollapsePx = 80f,
            availableY = 25f,
            listAtTop = true,
            enabled = true,
        )
        assertEquals(15f, expand!!.nextCollapsePx)
        assertEquals(25f, expand.consumedY)
    }

    @Test
    fun `preScroll expand is ignored when list not at top so browsing can keep chrome hidden`() {
        assertNull(
            reduceVideoContentTabBarCollapseOnPreScroll(
                collapsePx = 80f,
                maxCollapsePx = 80f,
                availableY = 40f,
                listAtTop = false,
                enabled = true,
            ),
        )
    }

    @Test
    fun `preScroll is interruptible mid collapse`() {
        val mid = reduceVideoContentTabBarCollapseOnPreScroll(
            collapsePx = 0f,
            maxCollapsePx = 100f,
            availableY = -40f,
            listAtTop = true,
            enabled = true,
        )!!
        assertEquals(40f, mid.nextCollapsePx)

        val reverse = reduceVideoContentTabBarCollapseOnPreScroll(
            collapsePx = mid.nextCollapsePx,
            maxCollapsePx = 100f,
            availableY = 15f,
            listAtTop = true,
            enabled = true,
        )!!
        assertEquals(25f, reverse.nextCollapsePx)
        assertEquals(15f, reverse.consumedY)
    }

    @Test
    fun `postScroll expands remainder after list hits top during fling`() {
        val update = reduceVideoContentTabBarCollapseOnPostScroll(
            collapsePx = 50f,
            maxCollapsePx = 80f,
            availableY = 30f,
            listAtTop = true,
            enabled = true,
        )
        assertEquals(20f, update!!.nextCollapsePx)
        assertEquals(30f, update.consumedY)
    }

    @Test
    fun `leaving list top forces full collapse while intro tab resets`() {
        assertEquals(
            80f,
            resolveVideoContentTabBarCollapsePxWhenListLeavesTop(
                collapsePx = 12f,
                maxCollapsePx = 80f,
                listAtTop = false,
                enabled = true,
            ),
        )
        assertEquals(
            0f,
            resolveVideoContentTabBarCollapsePxWhenListLeavesTop(
                collapsePx = 40f,
                maxCollapsePx = 80f,
                listAtTop = true,
                enabled = false,
            ),
        )
        assertEquals(
            40f,
            resolveVideoContentTabBarCollapsePxWhenListLeavesTop(
                collapsePx = 40f,
                maxCollapsePx = 80f,
                listAtTop = true,
                enabled = true,
            ),
        )
    }

    @Test
    fun `returning to list top restores tabs without another overscroll gesture`() {
        assertEquals(
            0f,
            resolveVideoContentTabBarCollapsePxWhenListLeavesTop(
                collapsePx = 80f,
                maxCollapsePx = 80f,
                listAtTop = true,
                enabled = true,
                returningToTop = true,
            ),
        )
        // A gesture that starts at the top must retain its partial collapse.
        assertEquals(
            40f,
            resolveVideoContentTabBarCollapsePxWhenListLeavesTop(
                collapsePx = 40f,
                maxCollapsePx = 80f,
                listAtTop = true,
                enabled = true,
                returningToTop = false,
            ),
        )
    }

    @Test
    fun `tab bar layout stays compact beside danmaku actions`() {
        val spec = resolveVideoContentTabBarLayoutSpec(widthDp = 412)

        assertEquals(1f, spec.tabsRowWeight)
        assertTrue(spec.tabsRowScrollable)
        assertEquals(12, spec.containerHorizontalPaddingDp)
        assertEquals(12, spec.tabHorizontalPaddingDp)
        assertEquals(40, spec.segmentedControlHeightDp)
        assertEquals(30, spec.segmentedControlIndicatorHeightDp)
        assertTrue(
            hasVideoContentTabBarIndicatorScaleClearance(
                containerHeightDp = spec.segmentedControlHeightDp,
                indicatorHeightDp = spec.segmentedControlIndicatorHeightDp
            )
        )
    }

    @Test
    fun `danmaku input stays visible when player is expanded`() {
        assertTrue(
            shouldShowDanmakuSendInput(
                isPlayerCollapsed = false
            )
        )
    }

    @Test
    fun `danmaku send and toggle stay on intro and comments tabs`() {
        assertTrue(shouldShowVideoContentTabBarDanmakuActions(selectedTabIndex = 0))
        assertTrue(shouldShowVideoContentTabBarDanmakuActions(selectedTabIndex = 1))
    }

    @Test
    fun `danmaku input hidden when player is collapsed`() {
        assertFalse(
            shouldShowDanmakuSendInput(
                isPlayerCollapsed = true
            )
        )
    }

    @Test
    fun `danmaku action layout keeps send controls comfortably tappable`() {
        val policy = resolveVideoContentTabBarDanmakuActionLayoutPolicy(widthDp = 412)

        assertEquals("发弹幕", policy.sendLabel)
        assertEquals(12, policy.sendTextSizeSp)
        assertEquals(48, policy.sendMinHeightDp)
        assertEquals(22, policy.toggleIconSizeDp)
        assertEquals(48, policy.toggleButtonSizeDp)
    }

    @Test
    fun `compact phone layout tightens tabs and danmaku actions`() {
        val spec = resolveVideoContentTabBarLayoutSpec(widthDp = 393)
        val policy = resolveVideoContentTabBarDanmakuActionLayoutPolicy(widthDp = 393)

        assertEquals(8, spec.containerHorizontalPaddingDp)
        assertEquals(8, spec.tabHorizontalPaddingDp)
        assertEquals(10, spec.tabSpacingDp)
        assertEquals(16, spec.selectedTabFontSizeSp)
        assertEquals(40, spec.segmentedControlHeightDp)
        assertTrue(
            hasVideoContentTabBarIndicatorScaleClearance(
                containerHeightDp = spec.segmentedControlHeightDp,
                indicatorHeightDp = spec.segmentedControlIndicatorHeightDp
            )
        )
        assertEquals("发弹幕", policy.sendLabel)
        assertEquals(12, policy.sendTextSizeSp)
        assertEquals(48, policy.sendMinHeightDp)
        assertEquals(22, policy.toggleIconSizeDp)
        assertEquals(48, policy.toggleButtonSizeDp)
        assertEquals(4, policy.toggleTrailingPaddingDp)
    }

    @Test
    fun `danmaku action controls share native PiliPlus sizes`() {
        val compact = resolveVideoContentTabBarDanmakuActionLayoutPolicy(widthDp = 393)
        val regular = resolveVideoContentTabBarDanmakuActionLayoutPolicy(widthDp = 412)

        listOf(compact, regular).forEach { policy ->
            assertEquals(22, policy.toggleIconSizeDp)
            assertEquals(48, policy.toggleButtonSizeDp)
            assertEquals(48, policy.sendMinHeightDp)
            assertEquals(12, policy.sendTextSizeSp)
            assertEquals("发弹幕", policy.sendLabel)
        }
        assertEquals(4, compact.toggleTrailingPaddingDp)
        assertEquals(6, regular.toggleTrailingPaddingDp)
    }

    @Test
    fun `moving capsule uses calmer intro comment tab switch motion`() {
        val iosSpec = resolveVideoContentTabSwitchAnimationSpec(AppTopTabPresentation.MOVING_CAPSULE)
        val md3Spec = resolveVideoContentTabSwitchAnimationSpec(AppTopTabPresentation.MATERIAL_UNDERLINE)

        assertEquals(360, iosSpec.durationMs)
        assertEquals(300, md3Spec.durationMs)
        assertTrue(iosSpec.durationMs > md3Spec.durationMs)
        assertEquals(iosSpec.durationMs, resolveInlinePortraitPlayerCommentCollapseDurationMillis(iosSpec))
        assertEquals(md3Spec.durationMs, resolveInlinePortraitPlayerCommentCollapseDurationMillis(md3Spec))
    }

    @Test
    fun `glass timing follows the visible moving capsule for every native presentation`() {
        for (presentation in AppTopTabPresentation.entries) {
            val glassSpec = resolveVideoContentTabSwitchAnimationSpec(presentation, liquidGlassEnabled = true)
            assertEquals(360, glassSpec.durationMs)
            assertEquals(glassSpec.durationMs, resolveInlinePortraitPlayerCommentCollapseDurationMillis(glassSpec))
        }
        assertEquals(300, resolveVideoContentTabSwitchAnimationSpec(
            AppTopTabPresentation.MATERIAL_UNDERLINE, liquidGlassEnabled = false,
        ).durationMs)
        assertEquals(300, resolveVideoContentTabSwitchAnimationSpec(
            AppTopTabPresentation.TONAL_CAPSULE, liquidGlassEnabled = false,
        ).durationMs)
    }

    @Test
    fun `effective selected tab follows target while pager is switching`() {
        assertEquals(
            1,
            resolveVideoContentEffectiveSelectedTabIndex(
                currentPage = 0,
                targetPage = 1,
                isScrollInProgress = true,
                pageCount = 2
            )
        )
    }

    @Test
    fun `effective selected tab uses current page when pager is idle`() {
        assertEquals(
            0,
            resolveVideoContentEffectiveSelectedTabIndex(
                currentPage = 0,
                targetPage = 1,
                isScrollInProgress = false,
                pageCount = 2
            )
        )
    }

    @Test
    fun `effective selected tab falls back to current page for invalid target`() {
        assertEquals(
            0,
            resolveVideoContentEffectiveSelectedTabIndex(
                currentPage = 0,
                targetPage = 3,
                isScrollInProgress = true,
                pageCount = 2
            )
        )
    }

    @Test
    fun `horizontal page drags stay enabled on both intro and comment tabs`() {
        assertTrue(
            shouldEnableVideoContentHorizontalPagerSwipe(
                currentPage = 1,
                commentPageIndex = 1,
                isPagerScrollInProgress = false,
            )
        )
        assertTrue(
            shouldEnableVideoContentHorizontalPagerSwipe(
                currentPage = 1,
                commentPageIndex = 1,
                isPagerScrollInProgress = true,
            )
        )
        assertTrue(
            shouldEnableVideoContentHorizontalPagerSwipe(
                currentPage = 0,
                commentPageIndex = 1,
                isPagerScrollInProgress = false,
            )
        )
    }

    @Test
    fun `video content tab bar reuses dock at scene size when global glass and backdrop are on`() {
        val layoutSpec = resolveVideoContentTabBarLayoutSpec(widthDp = 393)
        val spec = resolveVideoContentTabBarLiquidChromeSpec(
            androidNativeLiquidGlassEnabled = true,
            hasBackdrop = true,
            layoutSpec = layoutSpec,
        )

        assertTrue(spec.reusesLiquidGlassDock)
        assertTrue(spec.liquidGlassEffectsEnabled)
        assertEquals(layoutSpec.segmentedControlHeightDp, spec.segmentedControlHeightDp)
        assertEquals(layoutSpec.segmentedControlIndicatorHeightDp, spec.segmentedControlIndicatorHeightDp)
        assertEquals(resolveVideoContentTabBarDockItemWidthDp(spec.labelFontSizeSp), spec.itemWidthDp)
        assertEquals(70, resolveVideoContentTabBarDockItemWidthDp(labelFontSizeSp = 15))
        assertEquals(72, resolveVideoContentTabBarDockItemWidthDp(labelFontSizeSp = 16))
        assertEquals(66, resolveVideoContentTabBarDockItemWidthDp(labelFontSizeSp = 13))
        assertEquals(
            16,
            resolveVideoContentTabBarStartPaddingDp(
                reusesLiquidGlassDock = true,
                containerHorizontalPaddingDp = layoutSpec.containerHorizontalPaddingDp,
            )
        )
        assertEquals(
            layoutSpec.containerHorizontalPaddingDp,
            resolveVideoContentTabBarStartPaddingDp(
                reusesLiquidGlassDock = false,
                containerHorizontalPaddingDp = layoutSpec.containerHorizontalPaddingDp,
            )
        )
        assertFalse(
            shouldReuseVideoContentTabBarLiquidGlassDock(
                androidNativeLiquidGlassEnabled = true,
                hasBackdrop = false,
            )
        )
        val nativeSpec = resolveVideoContentTabBarLiquidChromeSpec(
            androidNativeLiquidGlassEnabled = false,
            hasBackdrop = true,
            layoutSpec = layoutSpec,
        )
        assertFalse(nativeSpec.reusesLiquidGlassDock)
        assertFalse(nativeSpec.liquidGlassEffectsEnabled)
        assertNull(nativeSpec.itemWidthDp)
    }
}
