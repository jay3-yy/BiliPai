package com.android.purebilibili.feature.video.screen

import com.android.purebilibili.core.store.TabletCommentPanelWidthPreset
import com.android.purebilibili.core.util.AppFoldPosture
import androidx.compose.runtime.compositionLocalOf

internal data class TabletTheaterModeController(
    val isActive: Boolean,
    val toggle: () -> Unit,
    val showToggleButton: Boolean = true,
)

internal val LocalTabletTheaterModeController = compositionLocalOf<TabletTheaterModeController?> { null }

internal fun resolveTabletTheaterModeActive(
    requested: Boolean,
    companionPane: Boolean,
    useTabletopLayout: Boolean,
): Boolean = requested && !companionPane && !useTabletopLayout

internal fun resolveTabletTheaterPlayerSizeDp(
    availableWidthDp: Float,
    screenHeightDp: Int,
    isTheaterMode: Boolean,
    useTabletopLayout: Boolean,
    policyMaxWidthDp: Int,
): Pair<Float, Float> {
    val safeWidth = availableWidthDp.coerceAtLeast(1f)
    if (!isTheaterMode) {
        if (!useTabletopLayout && screenHeightDp in 1..479) {
            val maxCompactHeight = (screenHeightDp * 0.68f).coerceAtLeast(180f)
            val width = minOf(safeWidth, policyMaxWidthDp.toFloat(), maxCompactHeight * 16f / 9f)
            return width to (width * 9f / 16f)
        }
        val width = minOf(safeWidth, policyMaxWidthDp.toFloat())
        return width to (width * 9f / 16f)
    }
    // 影院大舞台：窗口内横向最大化，同时将高度上限控制在屏高 68%，保证下方简介/互动区一屏可见。
    val maxStageHeight = (screenHeightDp * 0.68f).coerceAtLeast(240f)
    val width = minOf(safeWidth, maxStageHeight * 16f / 9f)
    return width to (width * 9f / 16f)
}

internal fun resolvePhoneTheaterModeActive(
    requested: Boolean,
    useTabletLayout: Boolean,
    isFullscreenMode: Boolean,
    isInPipMode: Boolean,
    isPortraitFullscreen: Boolean,
): Boolean = requested &&
    !useTabletLayout &&
    !isFullscreenMode &&
    !isInPipMode &&
    !isPortraitFullscreen

/** 手机竖屏影院模式下的暗场舞台目标高度：在不挤压评论区的前提下放大舞台至屏高 44% 上限。 */
internal fun resolvePhoneTheaterStageHeightDp(
    baseInlineHeightDp: Float,
    screenHeightDp: Int,
    isTheaterMode: Boolean,
): Float {
    val safeBase = baseInlineHeightDp.coerceAtLeast(1f)
    if (!isTheaterMode) return safeBase
    val targetCap = (screenHeightDp * 0.44f).coerceAtLeast(safeBase)
    return minOf(targetCap, safeBase * 1.42f)
}

internal const val PHONE_THEATER_BODY_DIM_ALPHA = 0.42f

data class TabletVideoLayoutPolicy(
    val primaryRatio: Float,
    val playerMaxWidthDp: Int,
    val infoMaxWidthDp: Int,
    val useTabletopLayout: Boolean = false
)

internal enum class TabletSecondaryPaneMode {
    EXPANDED,
    COMPACT,
    COLLAPSED
}

internal fun shouldHideTabletSecondaryPane(
    paneMode: TabletSecondaryPaneMode,
    useThreePaneLayout: Boolean,
    useTabletopLayout: Boolean,
): Boolean = paneMode == TabletSecondaryPaneMode.COLLAPSED &&
    !useThreePaneLayout &&
    !useTabletopLayout

internal fun nextTabletSecondaryPaneMode(
    current: TabletSecondaryPaneMode
): TabletSecondaryPaneMode {
    return when (current) {
        TabletSecondaryPaneMode.EXPANDED -> TabletSecondaryPaneMode.COMPACT
        TabletSecondaryPaneMode.COMPACT -> TabletSecondaryPaneMode.COLLAPSED
        TabletSecondaryPaneMode.COLLAPSED -> TabletSecondaryPaneMode.EXPANDED
    }
}

internal fun resolveTabletPrimaryRatio(
    basePrimaryRatio: Float,
    secondaryPaneMode: TabletSecondaryPaneMode
): Float {
    return when (secondaryPaneMode) {
        TabletSecondaryPaneMode.EXPANDED -> basePrimaryRatio
        TabletSecondaryPaneMode.COMPACT -> (basePrimaryRatio + 0.08f).coerceAtMost(0.80f)
        TabletSecondaryPaneMode.COLLAPSED -> (basePrimaryRatio + 0.14f).coerceAtMost(0.86f)
    }
}

internal fun resolveTabletPrimaryRatio(
    basePrimaryRatio: Float,
    secondaryCollapsed: Boolean
): Float {
    return resolveTabletPrimaryRatio(
        basePrimaryRatio = basePrimaryRatio,
        secondaryPaneMode = if (secondaryCollapsed) {
            TabletSecondaryPaneMode.COLLAPSED
        } else {
            TabletSecondaryPaneMode.EXPANDED
        }
    )
}

fun resolveTabletVideoLayoutPolicy(
    widthDp: Int,
    foldPosture: AppFoldPosture = AppFoldPosture.None,
    heightDp: Int = Int.MAX_VALUE,
): TabletVideoLayoutPolicy {
    val useTabletopLayout = foldPosture == AppFoldPosture.Tabletop
    val isCompactLandscapePhone = !useTabletopLayout && heightDp in 1..479
    return when {
        widthDp >= 1600 -> TabletVideoLayoutPolicy(
            primaryRatio = 0.66f,
            playerMaxWidthDp = 1240,
            infoMaxWidthDp = 1160,
            useTabletopLayout = useTabletopLayout
        )
        isCompactLandscapePhone -> TabletVideoLayoutPolicy(
            primaryRatio = 0.56f,
            playerMaxWidthDp = 1080,
            infoMaxWidthDp = 1000,
            useTabletopLayout = false
        )
        else -> TabletVideoLayoutPolicy(
            primaryRatio = if (useTabletopLayout) 0.55f else 0.72f,
            playerMaxWidthDp = 1080,
            infoMaxWidthDp = 1000,
            useTabletopLayout = useTabletopLayout
        )
    }
}

internal fun resolveTabletSecondaryDefaultTabIndex(
    tabs: List<TabletSecondaryTab>,
    preferRelated: Boolean,
): Int {
    val preferredTab = if (preferRelated) TabletSecondaryTab.RELATED else TabletSecondaryTab.COMMENTS
    return tabs.indexOf(preferredTab).takeIf { it >= 0 } ?: 0
}

internal fun resolveTabletCommentTabIndex(tabs: List<TabletSecondaryTab>): Int =
    tabs.indexOf(TabletSecondaryTab.COMMENTS)

/** 发弹幕 / 弹幕开关跟随设置项；默认开启以对齐手机详情页。 */
internal fun shouldShowTabletSecondaryDanmakuActions(
    enabled: Boolean = true,
): Boolean = enabled

internal data class TabletSecondaryTabLabelSet(
    val displayLabels: List<String>,
    val measurementLabels: List<String>,
)

/**
 * 大屏右栏标签文案与槽位测量基准分离：
 * 开启「视频详情显示评论数」时，评论槽位使用固定宽度模板预留空间，避免异步评论数到达或变化时标签跳动。
 */
internal fun resolveTabletSecondaryTabLabels(
    tabs: List<TabletSecondaryTab>,
    externalQueueTitle: String,
    showCommentCount: Boolean,
    formattedCommentCount: String?,
    commentCountPattern: String,
    resolveBaseLabel: (TabletSecondaryTab) -> String,
    formatCommentLabelWithCount: (String) -> String,
): TabletSecondaryTabLabelSet {
    val displayLabels = ArrayList<String>(tabs.size)
    val measurementLabels = ArrayList<String>(tabs.size)
    for (tab in tabs) {
        val baseLabel = if (tab == TabletSecondaryTab.QUEUE) {
            externalQueueTitle
        } else {
            resolveBaseLabel(tab)
        }
        if (tab == TabletSecondaryTab.COMMENTS && showCommentCount) {
            displayLabels.add(
                if (formattedCommentCount != null) {
                    formatCommentLabelWithCount(formattedCommentCount)
                } else {
                    baseLabel
                }
            )
            measurementLabels.add(commentCountPattern)
        } else {
            displayLabels.add(baseLabel)
            measurementLabels.add(baseLabel)
        }
    }
    return TabletSecondaryTabLabelSet(
        displayLabels = displayLabels,
        measurementLabels = measurementLabels,
    )
}

internal fun TabletCommentPanelWidthPreset.scaleWidth(widthDp: Float): Float = when (this) {
    TabletCommentPanelWidthPreset.COMPACT -> widthDp * 0.85f
    TabletCommentPanelWidthPreset.STANDARD -> widthDp
    TabletCommentPanelWidthPreset.WIDE -> widthDp * 1.15f
    TabletCommentPanelWidthPreset.ULTRA_WIDE -> widthDp * 1.30f
}
