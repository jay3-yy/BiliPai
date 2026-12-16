package com.android.purebilibili.feature.video.screen

import com.android.purebilibili.feature.video.ui.overlay.shouldDockTabletopDetailControls

import java.io.File
import com.android.purebilibili.core.util.AppFoldPosture
import com.android.purebilibili.core.store.TabletSecondaryDefaultTab
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TabletVideoLayoutPolicyTest {

    @Test
    fun tabletopControlsLeaveRoomForTheDetailTabsAndComments() {
        assertTrue(shouldDockTabletopDetailControls(AppFoldPosture.Tabletop, 360, false))
        assertFalse(shouldDockTabletopDetailControls(AppFoldPosture.Tabletop, 200, false))
        assertFalse(shouldDockTabletopDetailControls(AppFoldPosture.Tabletop, 360, true))
        assertFalse(shouldDockTabletopDetailControls(AppFoldPosture.Book, 600, false))
        assertFalse(shouldDockTabletopDetailControls(AppFoldPosture.Flat, 600, false))
    }

    @Test
    fun secondaryPaneDefaultFindsTheRequestedTabInEitherOrder() {
        assertEquals(
            0,
            resolveTabletSecondaryDefaultTabIndex(
                tabs = listOf(TabletSecondaryTab.RELATED, TabletSecondaryTab.COMMENTS),
                preferRelated = true,
            ),
        )
        assertEquals(
            1,
            resolveTabletSecondaryDefaultTabIndex(
                tabs = listOf(TabletSecondaryTab.COMMENTS, TabletSecondaryTab.RELATED),
                preferRelated = true,
            ),
        )
        assertEquals(
            1,
            resolveTabletSecondaryDefaultTabIndex(
                tabs = listOf(TabletSecondaryTab.RELATED, TabletSecondaryTab.COMMENTS),
                preferRelated = false,
            ),
        )
        assertEquals(
            1,
            resolveTabletCommentTabIndex(
                listOf(TabletSecondaryTab.RELATED, TabletSecondaryTab.COMMENTS),
            ),
        )
        assertEquals(TabletSecondaryDefaultTab.RELATED, TabletSecondaryDefaultTab.fromValue(99))
        assertTrue(shouldShowTabletSecondaryDanmakuActions())
        assertTrue(shouldShowTabletSecondaryDanmakuActions(enabled = true))
        assertFalse(shouldShowTabletSecondaryDanmakuActions(enabled = false))
    }

    @Test
    fun tabletSecondaryTabsOptIntoMiuixNonGlassEqualLabelWidths() {
        val source = File(
            "src/main/java/com/android/purebilibili/feature/video/screen/TabletVideoLayout.kt"
        ).readText()
        val tabRow = source
            .substringAfter("internal fun TabletSecondaryLiquidTabRow(")
            .substringBefore("/**\n * 🖥️ 平板端视频详情页布局")

        assertTrue(tabRow.contains("AppThemeAdaptiveTabRow("))
        assertTrue(tabRow.contains("scrollable = true"))
        assertFalse(tabRow.contains("108.dp"))
    }

    @Test
    fun secondaryPaneHostsDanmakuSendAndToggle() {
        val source = File(
            "src/main/java/com/android/purebilibili/feature/video/screen/TabletVideoLayout.kt"
        ).readText()

        assertTrue(source.contains("TabletSecondaryDanmakuActions("))
        assertTrue(source.contains("onDanmakuInputClick = playbackActions.showDanmakuSendDialog"))
        assertTrue(source.contains("fun TabletSecondaryDanmakuActions("))
        assertTrue(source.contains("showPaneModeControls: Boolean = true"))
        assertTrue(source.contains("applyStatusBarPadding: Boolean = true"))
        assertTrue(source.contains("includeRelatedTab: Boolean = true"))
        assertTrue(source.contains("relatedTabFirst: Boolean = false"))
        assertTrue(source.contains("showRelatedVideos: Boolean = true"))
        assertTrue(source.contains("fixedTab == null && tabs.size > 1"))
        assertTrue(source.contains("text = if (isExpanded) \"收起\" else \"展开\""))
        assertTrue(source.contains("padding(horizontal = 16.dp, vertical = 12.dp)"))
        assertTrue(source.contains("NativeDanmakuToggleButton("))
        assertTrue(source.contains("shouldShowTabletSecondaryDanmakuActions(showDanmakuActions)"))
        assertTrue(source.contains("trailingContent = ownerTrailingContent"))
    }

    @Test
    fun expandedTablet_prioritizesPrimaryPaneWidth() {
        val policy = resolveTabletVideoLayoutPolicy(widthDp = 1280)

        assertEquals(0.72f, policy.primaryRatio)
        assertEquals(1080, policy.playerMaxWidthDp)
        assertEquals(1000, policy.infoMaxWidthDp)
    }

    @Test
    fun ultraWideTablet_balancesPaneRatioAndPlayerCap() {
        val policy = resolveTabletVideoLayoutPolicy(widthDp = 1920)

        assertEquals(0.66f, policy.primaryRatio)
        assertTrue(policy.playerMaxWidthDp >= 1240)
        assertTrue(policy.infoMaxWidthDp >= 1160)
    }

    @Test
    fun ultraWidePolicy_keepsLargePrimaryPane() {
        val policy = resolveTabletVideoLayoutPolicy(widthDp = 1920)

        assertEquals(0.66f, policy.primaryRatio)
        assertEquals(1240, policy.playerMaxWidthDp)
        assertEquals(1160, policy.infoMaxWidthDp)
    }

    @Test
    fun compactLandscapePhone_balancesSplitRatioAndCapsPlayerHeight() {
        val policy = resolveTabletVideoLayoutPolicy(widthDp = 844, heightDp = 390)
        assertEquals(0.56f, policy.primaryRatio)
        assertFalse(policy.useTabletopLayout)

        val (_, playerHeightDp) = resolveTabletTheaterPlayerSizeDp(
            availableWidthDp = 844f * policy.primaryRatio,
            screenHeightDp = 390,
            isTheaterMode = false,
            useTabletopLayout = false,
            policyMaxWidthDp = policy.playerMaxWidthDp,
        )
        assertTrue(playerHeightDp <= 390f * 0.68f + 0.5f)
    }

    @Test
    fun secondaryCommentTabHonorsCommentCountSettingAndSeparatesMeasurementWidth() {
        val tabs = listOf(TabletSecondaryTab.RELATED, TabletSecondaryTab.COMMENTS, TabletSecondaryTab.QUEUE)
        val shown = resolveTabletSecondaryTabLabels(
            tabs = tabs,
            externalQueueTitle = "播放列表",
            showCommentCount = true,
            formattedCommentCount = "128",
            commentCountPattern = "评论 8888",
            resolveBaseLabel = { it.label },
            formatCommentLabelWithCount = { "评论 $it" },
        )
        assertEquals(listOf("相关推荐", "评论 128", "播放列表"), shown.displayLabels)
        assertEquals(listOf("相关推荐", "评论 8888", "播放列表"), shown.measurementLabels)

        val unknownCount = resolveTabletSecondaryTabLabels(
            tabs = tabs,
            externalQueueTitle = "播放列表",
            showCommentCount = true,
            formattedCommentCount = null,
            commentCountPattern = "评论 8888",
            resolveBaseLabel = { it.label },
            formatCommentLabelWithCount = { "评论 $it" },
        )
        assertEquals(listOf("相关推荐", "评论", "播放列表"), unknownCount.displayLabels)
        assertEquals(listOf("相关推荐", "评论 8888", "播放列表"), unknownCount.measurementLabels)

        val zeroCount = resolveTabletSecondaryTabLabels(
            tabs = tabs,
            externalQueueTitle = "播放列表",
            showCommentCount = true,
            formattedCommentCount = "0",
            commentCountPattern = "评论 8888",
            resolveBaseLabel = { it.label },
            formatCommentLabelWithCount = { "评论 $it" },
        )
        assertEquals(listOf("相关推荐", "评论 0", "播放列表"), zeroCount.displayLabels)
        assertEquals(listOf("相关推荐", "评论 8888", "播放列表"), zeroCount.measurementLabels)

        val hidden = resolveTabletSecondaryTabLabels(
            tabs = tabs,
            externalQueueTitle = "播放列表",
            showCommentCount = false,
            formattedCommentCount = "128",
            commentCountPattern = "评论 8888",
            resolveBaseLabel = { it.label },
            formatCommentLabelWithCount = { "评论 $it" },
        )
        assertEquals(listOf("相关推荐", "评论", "播放列表"), hidden.displayLabels)
        assertEquals(listOf("相关推荐", "评论", "播放列表"), hidden.measurementLabels)
    }
}
