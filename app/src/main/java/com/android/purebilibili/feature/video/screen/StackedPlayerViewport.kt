package com.android.purebilibili.feature.video.screen

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.media3.exoplayer.ExoPlayer
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.rememberAppPlayerChromeProfile
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.components.AppGlassMenuSource

internal class TabletDetailScroll(
    val bvid: String,
    val cid: Long,
    val collapse: InlinePortraitPlayerCollapseState,
    val comments: LazyListState,
    val paused: Boolean,
    val fullscreenOrPip: Boolean,
    val moreSource: AppGlassMenuSource,
    val onMore: () -> Unit,
)

internal class StackedPlayer(
    val connection: NestedScrollConnection,
    val motion: InlinePlayerCollapseMotion,
    val toolbarStage: State<CollapsedToolbarStage>,
)

@Composable
internal fun rememberStackedPlayer(
    scroll: TabletDetailScroll,
    metrics: LargeScreenVideoMetrics,
    widthDp: Float,
    heightDp: Float,
    player: ExoPlayer,
    tall: Boolean,
): StackedPlayer {
    val blocked = rememberUpdatedState(scroll.fullscreenOrPip)
    val collapse = rememberVideoDetailPhonePlayerCollapse(
        currentBvid = scroll.bvid,
        inlinePlayerCollapseState = scroll.collapse,
        context = LocalContext.current,
        player = player,
        isPlaybackPaused = scroll.paused,
        selectedVideoContentTabIndex = 0,
        isPortraitFullscreenState = blocked,
        subReplyVisible = false,
        usesTallRule = tall,
        effectiveLayoutWidthDp = widthDp,
        effectiveLayoutHeightDp = heightDp,
        isFoldableCoverWindow = false,
        useOfficialInlinePortraitDetailExperience = false,
        suppressPhoneDetailBodyForDirectPortrait = false,
        screenHeightDp = heightDp.dp,
        videoHeight = metrics.playerHeightDp.dp,
        stackedCompactHeight = resolveStackedCompactHeightDp(metrics.playerHeightDp, heightDp).dp,
    )
    val connection = rememberVideoDetailPhoneNestedScrollConnection(
        collapse, blocked, scroll.comments, topOverscrollZoomAllowed = false, topOverscrollZoomState = null,
    )
    val tabMotion = resolveVideoContentTabSwitchAnimationSpec(
        rememberAppPlayerChromeProfile().tabPresentation, LocalAppThemeConfig.current.liquidGlassEnabled,
    )
    val motion = rememberInlinePlayerCollapseMotion(
        collapseState = scroll.collapse,
        expandedHeight = collapse.expandedViewportHeight,
        collapseRangePx = collapse.collapseRangePx,
        compactForCommentTab = false,
        hidePausedPlayerForComments = collapse.hidePausedPlayerForComments,
        isPortraitFullscreen = scroll.fullscreenOrPip,
        expandForSharedReturn = false,
        durationMillis = if (LocalSystemReduceMotion.current || !LocalComponentMotionEnabled.current) 0 else tabMotion.durationMs,
    )
    return StackedPlayer(connection, motion, rememberCollapsedToolbarStage(
        motion.progress, collapse.collapsedViewportHeight.value, scroll.fullscreenOrPip,
    ))
}

@Composable
internal fun StackedPlayerViewport(
    stacked: StackedPlayer,
    scroll: TabletDetailScroll,
    player: ExoPlayer,
    onBack: () -> Unit,
    onHome: () -> Unit,
    backdrop: Modifier,
    content: @Composable (Modifier) -> Unit,
) {
    val motion = stacked.motion
    Box(
        Modifier.fillMaxWidth().zIndex(1f).clipToBounds().layout { measurable, constraints ->
            val height = motion.viewportHeight.value.roundToPx().coerceIn(constraints.minHeight, constraints.maxHeight)
            val child = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
            layout(child.width, child.height) { child.placeRelative(0, 0) }
        }
    ) {
        val stage by stacked.toolbarStage
        val covered = stage == CollapsedToolbarStage.Covered
        CompositionLocalProvider(LocalInlinePlayerCovered provides covered) {
            content(Modifier.matchParentSize().then(backdrop)
                .then(if (covered) Modifier.clearAndSetSemantics { } else Modifier))
        }
        if (stage != CollapsedToolbarStage.Hidden) {
            CollapsedPlayerNavigationBar(
                collapseProgress = motion.progress,
                player = player,
                collapse = scroll.collapse,
                topInset = 0.dp,
                onBack = onBack,
                onHomeClick = onHome,
                onMoreClick = scroll.onMore,
                moreMenuSource = scroll.moreSource,
                modifier = Modifier.matchParentSize().zIndex(2f),
            )
        }
    }
}
