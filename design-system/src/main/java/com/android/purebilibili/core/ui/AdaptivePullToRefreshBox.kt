package com.android.purebilibili.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.movableContentOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collect
import top.yukonga.miuix.kmp.basic.PullToRefresh as MiuixPullToRefresh
import top.yukonga.miuix.kmp.basic.RefreshState
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState as rememberMiuixPullToRefreshState

/**
 * @param indicatorTopInset Distance from this box's top to where the indicator
 * should sit — height of **overlaid** chrome only. Scaffold-padded bodies use 0.
 * Custom [indicator] slots must apply the same inset themselves (e.g. home).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdaptivePullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    /**
     * Overlay chrome height above the visual content start. Applied to MIUIX
     * [contentPadding] and the default Material indicator.
     */
    indicatorTopInset: Dp = 0.dp,
    state: PullToRefreshState = rememberPullToRefreshState(),
    contentAlignment: Alignment = Alignment.TopStart,
    /** Disable refresh gestures without discarding the list's composition state. */
    enabled: Boolean = true,
    indicator: @Composable BoxScope.() -> Unit = {
        AdaptivePullToRefreshDefaultIndicator(
            isRefreshing = isRefreshing,
            state = state,
            indicatorTopInset = indicatorTopInset,
        )
    },
    /** Miuix 加载期间让列表继续滚动；完成后直接恢复下拉，不播放原生阻塞式完成动画。 */
    allowContentScrollWhileRefreshing: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    // 保留在 Pager/导航栈中的列表不能让不可见的刷新指示器继续提交帧。
    // 门控绑定稳定外壳，切换容器时不卸载列表；原生可见状态的参数保持不变。
    val refreshGate = rememberDecorativeAnimationGate(
        respectComponentMotion = false,
        respectSystemReduceMotion = false,
    )
    val reduceMotion = LocalSystemReduceMotion.current
    val contentHaptic = LocalHapticFeedback.current
    val refreshHaptic = rememberAppHapticFeedback(AppHapticScene.REFRESH)
    val layoutDirection = LocalLayoutDirection.current
    val mergedContentPadding = remember(contentPadding, indicatorTopInset, layoutDirection) {
        PaddingValues(
            start = contentPadding.calculateStartPadding(layoutDirection),
            top = contentPadding.calculateTopPadding() + indicatorTopInset,
            end = contentPadding.calculateEndPadding(layoutDirection),
            bottom = contentPadding.calculateBottomPadding(),
        )
    }

    when (rememberPresetPrimitiveRenderer()) {
        PresetPrimitiveRenderer.MIUIX_BRIDGED -> {
            // MIUIX has no gesture-enabled flag. Move, rather than remount, the list
            // when bypassing its refresh container so comment row state is retained.
            val stableContent = remember {
                movableContentOf<Alignment, @Composable BoxScope.() -> Unit> { alignment, body ->
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = alignment,
                        content = body,
                    )
                }
            }
            val mountMiuixRefresh = shouldMountMiuixPullToRefresh(
                enabled = enabled,
                isRefreshing = isRefreshing,
                allowContentScrollWhileRefreshing = allowContentScrollWhileRefreshing,
                reduceMotion = reduceMotion,
                inViewport = refreshGate.inViewport,
                resumed = refreshGate.resumed,
            )
            Box(modifier = modifier.then(refreshGate.modifier), contentAlignment = contentAlignment) {
                if (mountMiuixRefresh) {
                    // The native container owns its drag/refresh animation scope. Discard that
                    // state with the container when player expansion temporarily disables refresh;
                    // otherwise a cancelled Pulling/RefreshComplete session can consume later
                    // comment drags. movableContent below still preserves the list and its offset.
                    val miuixState = rememberMiuixPullToRefreshState()
                    val reboundGuard = remember(miuixState) {
                        MiuixPullReboundGuard(
                            currentRefreshState = { miuixState.refreshState },
                            currentDragOffset = { miuixState.dragOffset },
                        )
                    }
                    val reboundGuardConnection = remember(reboundGuard) {
                        miuixReboundGuardConnection(reboundGuard)
                    }
                    val reboundPointerTracker = remember(reboundGuard) {
                        Modifier.pointerInput(reboundGuard) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    reboundGuard.onPointerEvent(
                                        event.changes.any { it.pressed },
                                    )
                                }
                            }
                        }
                    }
                    // 松手回弹被再次上滑取消时，原生松手锁可能让指示器停在拉长位置。
                    // 只在确认回弹弹簧已启动的短窗口内消费上滑，让卡片随弹簧一起回位。
                    LaunchedEffect(reboundGuard.armed, miuixState, isRefreshing) {
                        if (!reboundGuard.armed) return@LaunchedEffect
                        snapshotFlow {
                            miuixState.dragOffset to miuixState.refreshState
                        }.collect { (offset, refreshState) ->
                            reboundGuard.onOffsetChanged(
                                offset = offset,
                                refreshState = refreshState,
                                isRefreshing = isRefreshing,
                            )
                        }
                    }
                    LaunchedEffect(reboundGuard.armGeneration) {
                        if (reboundGuard.armGeneration == 0) return@LaunchedEffect
                        repeat(MiuixPullReboundGuard.SPRING_START_CONFIRM_FRAMES) {
                            withFrameNanos { }
                        }
                        reboundGuard.confirmSpringStarted()
                    }
                    val miuixWheelReleaseModifier = rememberPullToRefreshMouseWheelReleaseModifier(
                        enabled = enabled,
                        isRefreshing = isRefreshing,
                        isPulled = {
                            miuixState.dragOffset > 0.5f &&
                                (miuixState.refreshState == RefreshState.Pulling ||
                                    miuixState.refreshState == RefreshState.ThresholdReached)
                        },
                    )
                    CompositionLocalProvider(LocalHapticFeedback provides refreshHaptic) {
                        MiuixPullToRefresh(
                            isRefreshing = isRefreshing,
                            onRefresh = onRefresh,
                            modifier = Modifier
                                .fillMaxSize()
                                .nestedScroll(reboundGuardConnection)
                                .then(reboundPointerTracker),
                            pullToRefreshState = miuixState,
                            contentPadding = mergedContentPadding,
                            color = AppSurfaceTokens.primary(),
                            refreshTexts = localizedMiuixPullToRefreshTexts(),
                            content = {
                                CompositionLocalProvider(LocalHapticFeedback provides contentHaptic) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .then(miuixWheelReleaseModifier),
                                        contentAlignment = contentAlignment,
                                    ) {
                                        stableContent(contentAlignment, content)
                                    }
                                }
                            },
                        )
                    }
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = contentAlignment) {
                        stableContent(contentAlignment, content)
                        // 非阻塞刷新或减少动态效果时，静态提示与列表分开，避免保留旋转任务。
                        if (shouldShowMiuixNonBlockingRefreshHint(
                                allowContentScrollWhileRefreshing = allowContentScrollWhileRefreshing,
                                reduceMotion = reduceMotion,
                                isRefreshing = isRefreshing,
                                inViewport = refreshGate.inViewport,
                                resumed = refreshGate.resumed,
                            )
                        ) {
                            com.android.purebilibili.core.ui.components.AppText(
                                text = androidx.compose.ui.res.stringResource(com.android.purebilibili.designsystem.R.string.ds_refreshing),
                                color = AppSurfaceTokens.primary(),
                                style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
                                tapToCopyEnabled = false,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = indicatorTopInset + 8.dp),
                            )
                        }
                    }
                }
            }
        }
        PresetPrimitiveRenderer.MATERIAL3 -> {
            CompositionLocalProvider(LocalHapticFeedback provides refreshHaptic) {
                ComfortablePullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = onRefresh,
                    modifier = modifier.then(refreshGate.modifier),
                    state = state,
                    contentAlignment = contentAlignment,
                    enabled = enabled,
                    indicator = {
                        val isPulled by remember(state) {
                            derivedStateOf { state.distanceFraction > 0f }
                        }
                        if (shouldRenderMaterialPullToRefreshIndicator(
                                gateActive = refreshGate.active,
                                distanceFraction = if (isPulled) 1f else 0f,
                                isRefreshing = isRefreshing,
                                inViewport = refreshGate.inViewport,
                                resumed = refreshGate.resumed,
                            )
                        ) {
                            if (reduceMotion && isRefreshing) {
                                com.android.purebilibili.core.ui.components.AppText(
                                    text = androidx.compose.ui.res.stringResource(com.android.purebilibili.designsystem.R.string.ds_refreshing),
                                    color = AppSurfaceTokens.primary(),
                                    style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
                                    tapToCopyEnabled = false,
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .padding(top = indicatorTopInset + 8.dp),
                                )
                            } else indicator()
                        }
                    },
                    content = {
                        CompositionLocalProvider(LocalHapticFeedback provides contentHaptic) { content() }
                    },
                )
            }
        }
    }
}

/**
 * Default pull-to-refresh chrome for [AdaptivePullToRefreshBox].
 *
 * - Material 3: official [PullToRefreshDefaults.Indicator] with circular progress.
 * - Miuix: unused — the Miuix branch mounts native [MiuixPullToRefresh] instead.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoxScope.AdaptivePullToRefreshDefaultIndicator(
    isRefreshing: Boolean,
    state: PullToRefreshState,
    indicatorTopInset: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    val indicatorModifier = modifier
        .align(Alignment.TopCenter)
        .padding(top = indicatorTopInset)
    when (rememberPresetPrimitiveRenderer()) {
        PresetPrimitiveRenderer.MATERIAL3 -> {
            PullToRefreshDefaults.Indicator(
                modifier = indicatorModifier,
                isRefreshing = isRefreshing,
                state = state,
                color = AppContentColors.accent(),
            )
        }
        PresetPrimitiveRenderer.MIUIX_BRIDGED -> {
            PullToRefreshDefaults.Indicator(
                modifier = indicatorModifier,
                isRefreshing = isRefreshing,
                state = state,
            )
        }
    }
}
