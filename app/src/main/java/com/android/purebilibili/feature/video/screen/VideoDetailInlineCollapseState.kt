package com.android.purebilibili.feature.video.screen

import android.content.Context
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.android.purebilibili.core.store.PortraitPlayerCollapseMode
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.PresetPrimitiveRenderer
import com.android.purebilibili.core.ui.performance.TrackJankStateFlag
import com.android.purebilibili.core.ui.rememberPresetPrimitiveRenderer
import com.android.purebilibili.feature.video.player.PlayerBackgroundPlaybackSessions
import com.android.purebilibili.feature.video.policy.VideoDetailScrollUpdate
import com.android.purebilibili.feature.video.policy.reduceVideoDetailPostScroll
import com.android.purebilibili.feature.video.policy.reduceVideoDetailPreScroll
import com.android.purebilibili.feature.video.policy.shouldSkipGesturePlayerCollapseForLayout
import com.android.purebilibili.feature.video.policy.shouldTrackVideoDetailCollapseMotion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest

@Stable
internal class InlinePortraitPlayerCollapseState(
    initialOffsetPx: Float = 0f,
    initialRestoreRequested: Boolean = false
) {
    var offsetPx by mutableFloatStateOf(initialOffsetPx)
        private set

    var restoreRequested by mutableStateOf(initialRestoreRequested)
        private set

    /**
     * 切页可能让手势范围变小（暂停时评论页可把播放器隐藏到 0）。共享位移因此被收回
     * 到新范围内；这属于布局校正而不是跟手拖动，高度需要用动画过渡而不是瞬间跳。
     */
    var layoutReconciled by mutableStateOf(false)
        private set

    fun updateOffset(value: Float) {
        offsetPx = value
    }

    fun reset() {
        offsetPx = 0f
        restoreRequested = false
        layoutReconciled = false
    }

    /**
     * 简介与评论共享同一段折叠位移。切页只在折叠被关闭时请求动画展开；
     * 新范围更小时仅收回超界位移，避免因为另一个页签的折叠终点不同而整段弹回。
     */
    fun reconcileLayout(collapseEnabled: Boolean, collapseRangePx: Float) {
        if (offsetPx >= 0f) return
        if (!collapseEnabled) {
            restore()
            return
        }
        val minOffsetPx = -collapseRangePx.coerceAtLeast(0f)
        if (offsetPx < minOffsetPx) {
            offsetPx = minOffsetPx
            layoutReconciled = true
        }
    }

    fun consumeScroll(update: VideoDetailScrollUpdate?): Float {
        if (update == null || update.consumedDeltaPx == 0f) return 0f
        restoreRequested = false
        layoutReconciled = false
        offsetPx = update.nextOffsetPx
        return update.consumedDeltaPx
    }

    fun restore() {
        offsetPx = 0f
        restoreRequested = true
        layoutReconciled = false
    }

    companion object {
        val Saver = listSaver<InlinePortraitPlayerCollapseState, Any>(
            save = { listOf(it.offsetPx, it.restoreRequested) },
            restore = {
                InlinePortraitPlayerCollapseState(
                    initialOffsetPx = it[0] as Float,
                    initialRestoreRequested = it[1] as Boolean
                )
            }
        )
    }
}

@Composable
internal fun rememberInlinePortraitPlayerCollapseState(videoBvid: String) =
    rememberSaveable(videoBvid, saver = InlinePortraitPlayerCollapseState.Saver) {
        InlinePortraitPlayerCollapseState()
    }

private const val VIDEO_DETAIL_COLLAPSE_SIGNAL_IDLE_TIMEOUT_MS = 120L

internal class VideoDetailPhonePlayerCollapse(
    val hidePausedPlayerForComments: Boolean,
    val keepCommentRefreshHostDuringScroll: Boolean,
    val inlinePortraitScrollEnabled: Boolean,
    val inlinePlayerCollapseState: InlinePortraitPlayerCollapseState,
    val expandedPortraitInlineSpec: PortraitInlinePlayerLayoutSpec,
    val compactInlinePlayerForCommentTab: Boolean,
    val collapsedPortraitInlineSpec: PortraitInlinePlayerLayoutSpec,
    val expandedViewportHeight: Dp,
    val collapsedViewportHeight: Dp,
    val collapseRangePx: Float,
    val skipGesturePlayerCollapse: Boolean,
    val isPlayerCollapsed: State<Boolean>,
)

@Composable
internal fun rememberVideoDetailPhonePlayerCollapse(
    currentBvid: String,
    context: Context,
    player: ExoPlayer,
    isPlaybackPaused: Boolean,
    selectedVideoContentTabIndex: Int,
    isPortraitFullscreenState: State<Boolean>,
    subReplyVisible: Boolean,
    isVerticalVideo: Boolean,
    effectiveLayoutWidthDp: Float,
    effectiveLayoutHeightDp: Float,
    isFoldableCoverWindow: Boolean,
    useOfficialInlinePortraitDetailExperience: Boolean,
    suppressPhoneDetailBodyForDirectPortrait: Boolean,
    screenHeightDp: Dp,
    videoHeight: Dp,
    restoreCollapseEvents: Flow<Unit>,
): VideoDetailPhonePlayerCollapse {
    val isPortraitFullscreen by isPortraitFullscreenState
    //  读取竖屏播放器滚动缩小模式
    val portraitPlayerCollapseMode by remember(context) {
        SettingsManager.getPortraitPlayerCollapseMode(context)
    }.collectAsStateWithLifecycle(initialValue = PortraitPlayerCollapseMode.OFF)
    var autoPausedByPlayerCollapse by remember(currentBvid) { mutableStateOf(false) }
    var timerVersionAtCollapse by remember(currentBvid) { mutableLongStateOf(0L) }
    DisposableEffect(player, currentBvid) {
        val listener = object : Player.Listener {
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                // A later manual pause must regain the normal paused layout.
                if (playWhenReady) autoPausedByPlayerCollapse = false
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    // 自动暂停只改变播放状态，不切换手势范围、评论隐藏终点或紧凑布局。
    val isPlaybackPausedForInlineLayout = resolveIsPlaybackPausedForInlineLayout(
        isPlaybackPaused = isPlaybackPaused,
        wasAutoPausedByCollapse = autoPausedByPlayerCollapse,
    )
    val hidePausedPlayerForComments = !isPortraitFullscreen &&
        shouldHidePausedInlinePlayerForComments(
            collapseMode = portraitPlayerCollapseMode,
            selectedTabIndex = selectedVideoContentTabIndex,
            isPlaybackPaused = isPlaybackPausedForInlineLayout,
            isCommentThreadVisible = subReplyVisible,
            isVerticalVideo = isVerticalVideo,
        )
    // Miuix 在刷新开关切换时会移动列表节点：任何会让刷新宿主卸载的折叠
    // 都必须等滚动结束再切，否则拖动中的指针输入会被取消。
    val keepCommentRefreshHostDuringScroll =
        rememberPresetPrimitiveRenderer() ==
            PresetPrimitiveRenderer.MIUIX_BRIDGED
    val inlinePortraitScrollEnabled = shouldEnableInlinePortraitScrollTransform(
        collapseMode = portraitPlayerCollapseMode,
        selectedTabIndex = selectedVideoContentTabIndex,
        isVerticalVideo = isVerticalVideo,
        isPlaybackPaused = isPlaybackPausedForInlineLayout,
        isCommentThreadVisible = subReplyVisible,
    )
    val inlinePlayerCollapseState = rememberInlinePortraitPlayerCollapseState(currentBvid)
    // 评论区「一键回顶」时恢复被压缩的播放器(共享事件)。
    LaunchedEffect(inlinePlayerCollapseState) {
        restoreCollapseEvents.collect {
            inlinePlayerCollapseState.restore()
        }
    }
    val expandedPortraitInlineSpec = remember(
        effectiveLayoutWidthDp,
        effectiveLayoutHeightDp,
        isFoldableCoverWindow,
    ) {
        resolvePortraitInlinePlayerLayoutSpec(
            screenWidthDp = effectiveLayoutWidthDp,
            screenHeightDp = effectiveLayoutHeightDp,
            isCollapsed = false,
            isFoldableCoverWindow = isFoldableCoverWindow,
        )
    }
    val compactInlinePlayerForCommentTab =
        shouldUseCompactInlinePortraitPlayerForCommentTab(
            useOfficialInlinePortraitDetailExperience = useOfficialInlinePortraitDetailExperience,
            selectedTabIndex = selectedVideoContentTabIndex,
            isPortraitFullscreen = isPortraitFullscreen,
            isCommentThreadVisible = subReplyVisible,
            collapseMode = portraitPlayerCollapseMode,
            isVerticalVideo = isVerticalVideo,
            isPlaybackPaused = isPlaybackPausedForInlineLayout,
        )
    // 📏 [Collapsing Player] 上滑隐藏播放器逻辑
    val collapsedPortraitInlineSpec = remember(
        effectiveLayoutWidthDp,
        effectiveLayoutHeightDp,
        isFoldableCoverWindow,
    ) {
        resolvePortraitInlinePlayerLayoutSpec(
            screenWidthDp = effectiveLayoutWidthDp,
            screenHeightDp = effectiveLayoutHeightDp,
            isCollapsed = true,
            isFoldableCoverWindow = isFoldableCoverWindow,
        )
    }
    val expandedViewportHeight = when {
        suppressPhoneDetailBodyForDirectPortrait -> screenHeightDp
        useOfficialInlinePortraitDetailExperience -> expandedPortraitInlineSpec.heightDp.dp
        else -> videoHeight
    }
    val standardCollapsedViewportHeight = when {
        hidePausedPlayerForComments -> 56.dp
        useOfficialInlinePortraitDetailExperience -> collapsedPortraitInlineSpec.heightDp.dp
        portraitPlayerCollapseMode != PortraitPlayerCollapseMode.OFF -> 56.dp
        else -> 0.dp
    }
    val collapsedViewportHeight = resolveInlinePlayerCollapsedViewportHeightDp(
        standardCollapsedHeightDp = standardCollapsedViewportHeight.value,
        hidePausedPlayerForComments = hidePausedPlayerForComments,
        retainPlayToolbar = true,
    ).dp
    // 两种竖屏内联体验共用同一套位移语义：手势范围始终等于
    // “展开高度 - 当前折叠终点”，高度才能只由共享位移推导且保持连续。
    val collapseRangePx = with(LocalDensity.current) {
        (expandedViewportHeight - collapsedViewportHeight)
            .toPx()
            .coerceAtLeast(0f)
    }
    // Hiding increases the gesture range, not the auto-pause threshold;
    // otherwise an automatic pause would look like an expansion and resume itself.
    val autoPauseCollapseRangePx = with(LocalDensity.current) {
        (expandedViewportHeight - standardCollapsedViewportHeight)
            .toPx()
            .coerceAtLeast(0f)
    }
    // 简介与评论共享手势高度；横向切页和列表历史位置不得改写折叠位移。
    // 关闭折叠时动画展开；仅因页签的折叠终点变小而超界的位移只做收回，
    // 由高度动画过渡，不再整段还原成展开态。
    LaunchedEffect(inlinePlayerCollapseState, inlinePortraitScrollEnabled, collapseRangePx) {
        inlinePlayerCollapseState.reconcileLayout(
            collapseEnabled = inlinePortraitScrollEnabled,
            collapseRangePx = collapseRangePx,
        )
    }
    var collapseMotionSignalActive by remember(currentBvid) {
        mutableStateOf(false)
    }
    LaunchedEffect(currentBvid, inlinePortraitScrollEnabled, inlinePlayerCollapseState) {
        var previousOffsetPx = inlinePlayerCollapseState.offsetPx
        snapshotFlow { inlinePlayerCollapseState.offsetPx }.collectLatest { currentOffsetPx ->
            val moved = shouldTrackVideoDetailCollapseMotion(
                inlinePortraitScrollEnabled = inlinePortraitScrollEnabled,
                previousOffsetPx = previousOffsetPx,
                currentOffsetPx = currentOffsetPx,
            )
            previousOffsetPx = currentOffsetPx
            collapseMotionSignalActive = moved
            if (moved) {
                kotlinx.coroutines.delay(VIDEO_DETAIL_COLLAPSE_SIGNAL_IDLE_TIMEOUT_MS)
                collapseMotionSignalActive = false
            }
        }
    }
    TrackJankStateFlag(
        stateName = "video_detail:player_swipe_collapse",
        isActive = collapseMotionSignalActive,
    )
    // 顶部材质只在手势实际收起画面后切换，暂停本身不等于已经折叠。
    val isPlayerCollapsed = remember(
        inlinePlayerCollapseState,
        inlinePortraitScrollEnabled,
        collapseRangePx,
        hidePausedPlayerForComments,
    ) {
        derivedStateOf {
            resolveIsPlayerCollapsed(
                swipeHidePlayerEnabled = inlinePortraitScrollEnabled,
                playerHeightOffsetPx = inlinePlayerCollapseState.offsetPx,
                videoHeightPx = collapseRangePx
            )
        }
    }

    // 折叠完全由 nestedScroll 接管，切页不再按简介列表阈值强制同步高度。
    val skipGesturePlayerCollapse = shouldSkipGesturePlayerCollapseForLayout(
        compactForIntroScroll = false,
        compactForCommentTab = compactInlinePlayerForCommentTab,
        hidePausedPlayerForComments = hidePausedPlayerForComments,
        restoreRequested = inlinePlayerCollapseState.restoreRequested,
    )

    // 缩小浏览相关/评论时自动暂停（设置默认开启）；仅恢复本功能触发的暂停。
    val pauseOnPlayerCollapseEnabled by remember(context) {
        SettingsManager.getPauseOnPlayerCollapseEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    val playerCollapsedForAutoPause by remember(
        inlinePlayerCollapseState,
        inlinePortraitScrollEnabled,
        autoPauseCollapseRangePx,
        compactInlinePlayerForCommentTab,
    ) {
        derivedStateOf {
            // 暂停会改变手势消费规则，但不会解除评论紧凑布局；两者不能共用判定。
            resolvePlayerCollapsedForAutoPause(
                swipeHidePlayerEnabled = inlinePortraitScrollEnabled,
                playerHeightOffsetPx = inlinePlayerCollapseState.offsetPx,
                videoHeightPx = autoPauseCollapseRangePx,
                compactForCommentTab = compactInlinePlayerForCommentTab,
                restoreRequested = inlinePlayerCollapseState.restoreRequested,
            )
        }
    }
    LaunchedEffect(
        playerCollapsedForAutoPause,
        pauseOnPlayerCollapseEnabled,
        isPortraitFullscreen,
        currentBvid,
    ) {
        if (shouldAutoPauseOnPlayerCollapse(
                autoPauseEnabled = pauseOnPlayerCollapseEnabled,
                isPlayerCollapsed = playerCollapsedForAutoPause,
                isPlaying = player.isPlaying,
                isPortraitFullscreen = isPortraitFullscreen,
            )
        ) {
            timerVersionAtCollapse = PlayerBackgroundPlaybackSessions.timerPauseVersion(player)
            autoPausedByPlayerCollapse = true
            player.pause()
            player.playWhenReady = false
            com.android.purebilibili.core.util.Logger.d(
                "VideoDetailScreen",
                "⏸️ 折叠播放器自动暂停 bvid=$currentBvid"
            )
        } else if (
            shouldAutoResumeOnPlayerExpand(
                autoPauseEnabled = pauseOnPlayerCollapseEnabled,
                isPlayerCollapsed = playerCollapsedForAutoPause,
                wasAutoPausedByCollapse = autoPausedByPlayerCollapse &&
                    timerVersionAtCollapse == PlayerBackgroundPlaybackSessions.timerPauseVersion(player),
                isPortraitFullscreen = isPortraitFullscreen,
            )
        ) {
            autoPausedByPlayerCollapse = false
            player.play()
            com.android.purebilibili.core.util.Logger.d(
                "VideoDetailScreen",
                "▶️ 折叠播放器展开后自动继续播放 bvid=$currentBvid"
            )
        } else if (!playerCollapsedForAutoPause) {
            autoPausedByPlayerCollapse = false
        }
    }
    return VideoDetailPhonePlayerCollapse(
        hidePausedPlayerForComments = hidePausedPlayerForComments,
        keepCommentRefreshHostDuringScroll = keepCommentRefreshHostDuringScroll,
        inlinePortraitScrollEnabled = inlinePortraitScrollEnabled,
        inlinePlayerCollapseState = inlinePlayerCollapseState,
        expandedPortraitInlineSpec = expandedPortraitInlineSpec,
        compactInlinePlayerForCommentTab = compactInlinePlayerForCommentTab,
        collapsedPortraitInlineSpec = collapsedPortraitInlineSpec,
        expandedViewportHeight = expandedViewportHeight,
        collapsedViewportHeight = collapsedViewportHeight,
        collapseRangePx = collapseRangePx,
        skipGesturePlayerCollapse = skipGesturePlayerCollapse,
        isPlayerCollapsed = isPlayerCollapsed,
    )
}

@Composable
internal fun rememberVideoDetailPhoneNestedScrollConnection(
    collapse: VideoDetailPhonePlayerCollapse,
    isPortraitFullscreenState: State<Boolean>,
    commentListState: LazyListState,
    topOverscrollZoomAllowed: Boolean,
    topOverscrollZoomState: VideoDetailTopOverscrollZoomState,
): NestedScrollConnection {
    val isPortraitFullscreen by isPortraitFullscreenState
    val inlinePortraitScrollEnabled = collapse.inlinePortraitScrollEnabled
    val inlinePlayerCollapseState = collapse.inlinePlayerCollapseState
    val skipGesturePlayerCollapse = collapse.skipGesturePlayerCollapse
    val keepCommentRefreshHostDuringScroll = collapse.keepCommentRefreshHostDuringScroll
    val collapseRangePx = collapse.collapseRangePx
    return remember(
        inlinePortraitScrollEnabled,
        isPortraitFullscreen,
        inlinePlayerCollapseState,
        skipGesturePlayerCollapse,
        keepCommentRefreshHostDuringScroll,
        commentListState,
        collapseRangePx,
        topOverscrollZoomAllowed,
        topOverscrollZoomState,
    ) {
        object : NestedScrollConnection {
            private fun expandPlayer(deltaY: Float): Float {
                val offsetPx = inlinePlayerCollapseState.offsetPx
                val update = reduceVideoDetailPostScroll(
                    currentOffsetPx = offsetPx,
                    deltaPx = deltaY,
                    minOffsetPx = minOf(-collapseRangePx, offsetPx),
                    inlinePortraitScrollEnabled = inlinePortraitScrollEnabled,
                    isPortraitFullscreen = isPortraitFullscreen,
                    layoutAlreadyCollapsed = skipGesturePlayerCollapse,
                )
                return inlinePlayerCollapseState.consumeScroll(update)
            }

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val reverseZoomConsumed = if (topOverscrollZoomAllowed) {
                    topOverscrollZoomState.consumeReverseDrag(available.y, source)
                } else 0f
                val remainingY = available.y - reverseZoomConsumed
                if (keepCommentRefreshHostDuringScroll && source == NestedScrollSource.UserInput &&
                    remainingY > 0f &&
                    !commentListState.canScrollBackward && inlinePlayerCollapseState.offsetPx < 0f
                ) {
                    // 同一次拖动反向回顶时，先展开播放器，再交给仍挂载的刷新容器。
                    return Offset(0f, expandPlayer(remainingY))
                }
                val scrollUpdate = reduceVideoDetailPreScroll(
                    currentOffsetPx = inlinePlayerCollapseState.offsetPx,
                    deltaPx = remainingY,
                    // 切页后位移可能暂时超出新范围；先允许它从当前位置
                    // 平滑回到合法范围，避免手势第一帧被硬夹到新终点。
                    minOffsetPx = minOf(
                        -collapseRangePx,
                        inlinePlayerCollapseState.offsetPx,
                    ),
                    inlinePortraitScrollEnabled = inlinePortraitScrollEnabled,
                    isPortraitFullscreen = isPortraitFullscreen,
                    layoutAlreadyCollapsed = skipGesturePlayerCollapse,
                )
                val collapseConsumed = inlinePlayerCollapseState.consumeScroll(scrollUpdate)
                return Offset(0f, reverseZoomConsumed + collapseConsumed)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                val collapseConsumed = expandPlayer(available.y)
                val leftoverY = available.y - collapseConsumed
                val zoomConsumed = if (topOverscrollZoomAllowed &&
                    !skipGesturePlayerCollapse &&
                    inlinePlayerCollapseState.offsetPx >= -0.5f &&
                    leftoverY > 0f
                ) {
                    topOverscrollZoomState.accumulateTopOverscroll(leftoverY, source)
                } else 0f
                return Offset(0f, collapseConsumed + zoomConsumed)
            }

            override suspend fun onPreFling(
                available: androidx.compose.ui.unit.Velocity,
            ): androidx.compose.ui.unit.Velocity {
                if (topOverscrollZoomAllowed) {
                    topOverscrollZoomState.releaseDragIfActive(available.y)
                }
                return androidx.compose.ui.unit.Velocity.Zero
            }

            override suspend fun onPostFling(
                consumed: androidx.compose.ui.unit.Velocity,
                available: androidx.compose.ui.unit.Velocity,
            ): androidx.compose.ui.unit.Velocity {
                if (topOverscrollZoomAllowed) {
                    val playerExpanded = !skipGesturePlayerCollapse &&
                        inlinePlayerCollapseState.offsetPx >= -0.5f
                    topOverscrollZoomState.onFlingAtTop(
                        remainingVelocityY = available.y,
                        allowFlingImpulse = playerExpanded,
                    )
                }
                return androidx.compose.ui.unit.Velocity.Zero
            }
        }
    }
}
