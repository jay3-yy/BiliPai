package com.android.purebilibili.feature.home

import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import androidx.compose.animation.*
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.animation.MaybeDissolvableVideoCard
import com.android.purebilibili.core.ui.blur.LocalAppGlassContainer
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.appActionClickable
import com.android.purebilibili.feature.home.components.LiquidGlassTuning
import com.android.purebilibili.feature.home.components.biliPaiFloatingDockShell
import com.android.purebilibili.feature.home.components.resolveFloatingDockGeometryScale
import top.yukonga.miuix.kmp.blur.Backdrop

/** 首页仅传递提示状态句柄，显示和消失只更新提示本身。 */
@Composable
internal fun HomeRefreshDeltaTip(
    text: State<String?>,
    visibilityState: MutableTransitionState<Boolean>,
    listTopPadding: Dp,
    isLiquidGlassEnabled: Boolean,
    isHeaderBlurEnabled: Boolean,
    isBottomBarBlurEnabled: Boolean,
    backdrop: Backdrop?,
    liquidGlassTuning: LiquidGlassTuning,
    extraTopPaddingPx: State<Int>? = null,
) {
    val refreshDeltaTipText = text.value
    var lastTipText by remember { mutableStateOf<String?>(null) }
    SideEffect { if (refreshDeltaTipText != null) lastTipText = refreshDeltaTipText }
    val overlayMotionSpec = remember { resolveHomeOverlayMotionSpec() }
    val overlayChromeColors = rememberHomeGlassChromeColors(
        glassEnabled = isLiquidGlassEnabled,
        blurEnabled = isHeaderBlurEnabled || isBottomBarBlurEnabled
    )
    val refreshTipAppearance = remember(isLiquidGlassEnabled, isHeaderBlurEnabled, isBottomBarBlurEnabled) {
        resolveHomeRefreshTipAppearance(
            liquidGlassEnabled = isLiquidGlassEnabled,
            blurEnabled = isHeaderBlurEnabled || isBottomBarBlurEnabled
        )
    }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val extraTopPadding = extraTopPaddingPx?.value?.takeIf { it > 0 }?.let { px ->
        with(density) { px.toDp() } + AppSpacingTokens.Small
    } ?: 0.dp
    AnimatedVisibility(
        visibleState = visibilityState,
        enter = fadeIn(animationSpec = tween(overlayMotionSpec.refreshTipEnterFadeDurationMillis)) + slideInVertically(
            animationSpec = tween(overlayMotionSpec.refreshTipSlideDurationMillis),
            initialOffsetY = { -it / 2 }
        ),
        exit = fadeOut(animationSpec = tween(overlayMotionSpec.refreshTipExitFadeDurationMillis)) + slideOutVertically(
            animationSpec = tween(overlayMotionSpec.refreshTipSlideDurationMillis),
            targetOffsetY = { -it / 2 }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = listTopPadding + AppSpacingTokens.Small + extraTopPadding)
            .zIndex(90f)
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            val shape = AppShapes.container(ContainerLevel.Pill)
            val label: @Composable () -> Unit = {
                AppText(
                    text = (refreshDeltaTipText ?: lastTipText).orEmpty(),
                    style = com.android.purebilibili.core.ui.appCompactChipBaseTextStyle(),
                    color = AppContentColors.primaryText(),
                    modifier = Modifier.padding(horizontal = AppSpacingTokens.Medium + AppSpacingTokens.Micro, vertical = AppSpacingTokens.Small)
                )
            }
            if (backdrop != null) {
                // 确保玻璃外壳使用 feed 录制源，避免继承包含提示的外层容器。
                CompositionLocalProvider(LocalAppGlassContainer provides null) {
                    Box(
                        modifier = Modifier.biliPaiFloatingDockShell(
                            backdrop = backdrop,
                            shape = shape,
                            containerColor = AppSurfaceTokens.cardContainer(),
                            pressProgress = 0f,
                            lensIntensity = resolveFloatingDockGeometryScale(40f),
                            liquidGlassTuning = liquidGlassTuning,
                        ),
                    ) { label() }
                }
            } else {
                AppSurface(
                    shape = shape,
                    color = if (refreshTipAppearance.surfaceStyle == HomeRefreshTipSurfaceStyle.PLAIN) {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    } else {
                        overlayChromeColors.containerColor
                    },
                    border = if (refreshTipAppearance.borderWidthDp > 0f) {
                        BorderStroke(
                            refreshTipAppearance.borderWidthDp.dp,
                            overlayChromeColors.borderColor
                        )
                    } else {
                        null
                    },
                    tonalElevation = refreshTipAppearance.tonalElevationDp.dp,
                    shadowElevation = refreshTipAppearance.shadowElevationDp.dp,
                    content = label,
                )
            }
        }
    }
}

/** 听视频横条的变化只更新撤销胶囊的底部避让。 */
@Composable
internal fun HomeRefreshUndoHost(
    undoVisible: Boolean,
    undoDismissed: Boolean,
    refreshNewItemsKey: Long,
    homeListBottomPadding: Dp,
    oldContentLocatorVisible: Boolean,
    backdrop: Backdrop?,
    onUndo: () -> Unit,
    onUndoDismiss: () -> Unit,
) {
    val nowPlayingBarOverlayVisible by com.android.purebilibili.feature.audio.player
        .AudioNowPlayingSession.barOverlayVisible
        .collectAsStateWithLifecycle()
    HomeRefreshUndoOverlay(
        undoVisible = undoVisible,
        undoDismissed = undoDismissed,
        nowPlayingBarOverlayVisible = nowPlayingBarOverlayVisible,
        refreshNewItemsKey = refreshNewItemsKey,
        homeListBottomPadding = homeListBottomPadding,
        oldContentLocatorVisible = oldContentLocatorVisible,
        backdrop = backdrop,
        onUndo = onUndo,
        onUndoDismiss = onUndoDismiss,
    )
}

@Composable
private fun HomeRefreshUndoOverlay(
    undoVisible: Boolean,
    undoDismissed: Boolean,
    nowPlayingBarOverlayVisible: Boolean,
    refreshNewItemsKey: Long,
    homeListBottomPadding: Dp,
    oldContentLocatorVisible: Boolean,
    backdrop: Backdrop?,
    onUndo: () -> Unit,
    onUndoDismiss: () -> Unit,
) {
    val overlayMotionSpec = remember { resolveHomeOverlayMotionSpec() }
    //  与「定位上次刷新」胶囊共用同一底部锚点：跟随听视频横条上浮，且在定位胶囊
    //  可见时再抬一个胶囊位（胶囊高约 36dp + 8dp 间距），避免两者互相遮挡。
    var undoDissolving by remember(refreshNewItemsKey) { mutableStateOf(false) }
    val undoPillBottomPadding = homeListBottomPadding + AppSpacingTokens.Medium +
        120.dp +
        (if (nowPlayingBarOverlayVisible) 76.dp else 0.dp) +
        (if (oldContentLocatorVisible) 52.dp else 0.dp)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(95f),
        contentAlignment = Alignment.BottomEnd
    ) {
        AnimatedVisibility(
            visible = (undoVisible || undoDissolving) && !undoDismissed,
            enter = fadeIn(animationSpec = tween(overlayMotionSpec.undoFabFadeDurationMillis)) + slideInVertically(
                animationSpec = tween(overlayMotionSpec.undoFabSlideDurationMillis),
                initialOffsetY = { it }
            ),
            exit = if (undoDismissed) androidx.compose.animation.ExitTransition.None else
                fadeOut(animationSpec = tween(overlayMotionSpec.undoFabFadeDurationMillis)) + slideOutVertically(
                    animationSpec = tween(overlayMotionSpec.undoFabSlideDurationMillis),
                    targetOffsetY = { it }
                ),
            modifier = Modifier.padding(
                end = AppSpacingTokens.Large,
                bottom = undoPillBottomPadding,
            )
        ) {
            MaybeDissolvableVideoCard(
                isDissolving = undoDissolving,
                onDissolveComplete = {
                    undoDissolving = false
                    onUndoDismiss()
                },
                cardId = "undo-refresh-$refreshNewItemsKey",
                preset = com.android.purebilibili.core.ui.animation.DissolveAnimationPreset.TELEGRAM_FAST,
                collapseAfterDissolve = false,
                publishGlobalDissolveState = false,
                keepInvisibleAfterDissolve = true,
            ) {
                com.android.purebilibili.feature.home.components.HomeOverlayPillButton(
                    backdrop = backdrop,
                    onClick = { if (!undoDissolving) onUndo() },
                    modifier = Modifier.pointerInput(Unit) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                        }
                    },
                ) {
                    AppText(
                        text = "⟲",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(AppSpacingTokens.ExtraSmall))
                    AppText(
                        text = stringResource(R.string.w8h_undo_refresh),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(AppSpacingTokens.ExtraSmall))
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .appActionClickable(enabled = !undoDissolving) { undoDissolving = true },
                        contentAlignment = androidx.compose.ui.Alignment.Center
                    ) {
                        AppIcon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.w8h_close),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}
