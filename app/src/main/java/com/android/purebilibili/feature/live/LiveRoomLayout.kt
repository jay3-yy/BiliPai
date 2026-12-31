package com.android.purebilibili.feature.live

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.blur.LocalAppLowBlurBudgetForced
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion
import com.android.purebilibili.R
import com.android.purebilibili.feature.video.ui.overlay.PlayerHingePaneLayout
import com.android.purebilibili.core.util.AppFoldPosture
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo

/** 只包含直播间背景，顶栏玻璃不得采样包含自身的页面录制。 */
internal val LocalLiveRoomHeaderBackdrop = compositionLocalOf<top.yukonga.miuix.kmp.blur.Backdrop?> { null }

/** 直播间的窗口布局。播放器、聊天与发送入口由调用方接入同一份房间状态。 */
@Composable
internal fun LiveRoomLayout(
    mode: LiveRoomLayoutMode,
    isFullscreen: Boolean,
    backgroundUrl: String,
    hasObstructingHinge: Boolean,
    modifier: Modifier = Modifier,
    coverUrl: String = "",
    verticalControlsVisible: Boolean = false,
    header: @Composable () -> Unit,
    player: @Composable () -> Unit,
    interaction: @Composable (overVideo: Boolean, includeFooter: Boolean) -> Unit,
    inputFooter: @Composable () -> Unit,
    superChat: (@Composable () -> Unit)? = null,
) {
    val headerBackdrop = if (!isFullscreen && com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled) {
        com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource(recordingBackground = Color.Black)
    } else null
    val liveBackdrop = headerBackdrop?.takeIf { it.isReady }?.backdrop
    val roomHeader: @Composable () -> Unit = {
        CompositionLocalProvider(LocalLiveRoomHeaderBackdrop provides liveBackdrop) {
            header()
        }
    }
    val adaptiveInfo = LocalAppWindowAdaptiveInfo.current
    val tabletopFullscreen = isFullscreen && adaptiveInfo.posture == AppFoldPosture.Tabletop
    val latestPlayer = androidx.compose.runtime.rememberUpdatedState(player)
    val movablePlayer = androidx.compose.runtime.remember {
        androidx.compose.runtime.movableContentOf {
            latestPlayer.value()
        }
    }
    val lowBlurBudget = LocalAppLowBlurBudgetForced.current.value
    val useAmbientGlow = !isFullscreen && backgroundUrl.isBlank() && coverUrl.isNotBlank() && !lowBlurBudget
    val ambientSeed = rememberLiveRoomAmbientSeed(coverUrl = coverUrl, enabled = useAmbientGlow)
    Box(modifier.background(Color.Black)) {
        if (!isFullscreen) {
            if (useAmbientGlow) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .liveRoomAmbientGlow(ambientSeed)
                        .then(headerBackdrop?.modifier ?: Modifier),
                )
            } else {
                LiveRoomBackground(
                    backgroundUrl,
                    Modifier.fillMaxSize().then(headerBackdrop?.modifier ?: Modifier),
                )
            }
        }
        CompositionLocalProvider(
            com.android.purebilibili.core.ui.blur.LocalFloatingChromeBackdrop provides
                (liveBackdrop ?: com.android.purebilibili.core.ui.blur.LocalFloatingChromeBackdrop.current)
        ) {
        // 全屏悬停态（Tabletop）由播放器内部将画面收进上半屏、控制条留于下半屏，避免整屏下黑。
        if (hasObstructingHinge && !tabletopFullscreen) {
            PlayerHingePaneLayout(
                modifier = Modifier.fillMaxSize(),
                primaryContent = {
                    Column(Modifier.fillMaxSize().focusGroup()) {
                        if (!isFullscreen) roomHeader()
                        Box(Modifier.weight(1f).fillMaxWidth()) { movablePlayer() }
                    }
                },
                secondaryContent = if (!isFullscreen) ({
                    if (superChat == null) {
                        Box(Modifier.fillMaxSize().focusGroup()) { interaction(false, true) }
                    } else {
                        Column(Modifier.fillMaxSize().focusGroup()) {
                            superChat()
                            Box(Modifier.weight(1f).fillMaxWidth()) { interaction(false, true) }
                        }
                    }
                }) else null,
            )
        } else {
            // 播放器固定在同一组合位置；横竖屏和全屏只改变测量及放置，不释放视频输出。
            // 顶栏与互动聊天面板在全屏期间保活并跳过测量/放置/视觉工作，消除横屏返回竖屏时重建整棵聊天列表的卡顿。
            val split = mode == LiveRoomLayoutMode.LandscapeSplit
            val vertical = mode == LiveRoomLayoutMode.PortraitVerticalOverlay
            val showInteraction = !isFullscreen && mode != LiveRoomLayoutMode.LandscapeOverlay
            var retainedVerticalInteraction by remember { mutableStateOf(vertical) }
            if (showInteraction) {
                retainedVerticalInteraction = vertical
            }
            val density = LocalDensity.current
            val safeInsets = WindowInsets.safeDrawing
            val statusTop = WindowInsets.statusBars.getTop(density)
            val splitLeft = if (split) safeInsets.getLeft(density, androidx.compose.ui.unit.LayoutDirection.Ltr) else 0
            val splitRight = if (split) safeInsets.getRight(density, androidx.compose.ui.unit.LayoutDirection.Ltr) else 0
            val navigationBottom = WindowInsets.navigationBars.getBottom(density)
            val reduceMotion = rememberSystemReduceMotion()
            val verticalChatGapState = animateDpAsState(
                targetValue = resolveLiveVerticalChatBottomGapDp(verticalControlsVisible).dp,
                animationSpec = tween(durationMillis = if (reduceMotion) 0 else 180),
                label = "liveVerticalChatGap",
            )
            Layout(
                modifier = Modifier.fillMaxSize(),
                content = {
                    Box(if (isFullscreen) Modifier.clearAndSetSemantics { } else Modifier) {
                        CompositionLocalProvider(
                            com.android.purebilibili.core.ui.LocalVisualWorkAllowed provides
                                (com.android.purebilibili.core.ui.LocalVisualWorkAllowed.current && !isFullscreen),
                            com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed provides
                                (com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed.current && !isFullscreen),
                            com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed provides
                                (com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed.current && !isFullscreen),
                        ) {
                            roomHeader()
                        }
                    }
                    Box(Modifier.clipToBounds().focusGroup()) { movablePlayer() }
                    Box(
                        Modifier
                            .focusGroup()
                            .then(if (!showInteraction) Modifier.clearAndSetSemantics { } else Modifier),
                    ) {
                        CompositionLocalProvider(
                            com.android.purebilibili.core.ui.LocalVisualWorkAllowed provides
                                (com.android.purebilibili.core.ui.LocalVisualWorkAllowed.current && showInteraction),
                            com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed provides
                                (com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed.current && showInteraction),
                            com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed provides
                                (com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed.current && showInteraction),
                        ) {
                            interaction(retainedVerticalInteraction, !retainedVerticalInteraction)
                        }
                    }
                    Box { if (vertical && !isFullscreen) inputFooter() }
                    Box { superChat?.invoke() }
                    Box {
                        if (vertical && !isFullscreen) {
                            LiveVerticalOverlayScrims(
                                topScrimHeight = with(density) { statusTop.toDp() } + 132.dp,
                                bottomScrimHeight = with(density) { navigationBottom.toDp() } + 280.dp,
                            )
                        }
                    }
                },
            ) { measurables, constraints ->
                val width = constraints.maxWidth
                val height = constraints.maxHeight
                val availableWidth = (width - splitLeft - splitRight).coerceAtLeast(0)
                val splitPlayerHeight = (height - statusTop - navigationBottom).coerceAtLeast(0)
                val chatWidth = if (split) {
                    resolveLiveSplitChatPanelWidthDp(
                        screenWidthDp = (availableWidth / density.density).toInt(),
                        screenHeightDp = (splitPlayerHeight / density.density).toInt(),
                    ).dp.roundToPx().coerceIn(0, availableWidth)
                } else width
                val headerMaxWidth = if (split) chatWidth else width
                val headerPlaceable = if (!isFullscreen) {
                    measurables[0].measure(
                        Constraints(maxWidth = headerMaxWidth, maxHeight = height),
                    )
                } else null
                val top = headerPlaceable?.height ?: 0
                val availableHeight = (height - top).coerceAtLeast(0)
                val showVerticalFooter = vertical && !isFullscreen
                val footerHeight = if (showVerticalFooter) {
                    (LIVE_INPUT_HEIGHT_DP.dp.roundToPx() + navigationBottom).coerceAtMost(height)
                } else 0
                val playerWidth = if (split) availableWidth - chatWidth else width
                val playerHeight = when (mode) {
                    LiveRoomLayoutMode.PortraitPanel -> (width * 9 / 16).coerceAtMost(availableHeight)
                    LiveRoomLayoutMode.PortraitVerticalOverlay -> height
                    LiveRoomLayoutMode.LandscapeSplit -> splitPlayerHeight
                    LiveRoomLayoutMode.LandscapeOverlay -> height
                }
                val playerPlaceable = measurables[1].measure(Constraints.fixed(playerWidth, playerHeight))
                val scrimPlaceable = if (showVerticalFooter) {
                    measurables[5].measure(Constraints.fixed(width, height))
                } else null
                val chatBottomGapPx = if (showVerticalFooter) verticalChatGapState.value.roundToPx() else 0
                val verticalChatMaxHeight = (height - top - footerHeight - chatBottomGapPx).coerceAtLeast(0)
                val chatHeight = when {
                    !showInteraction -> 0
                    split -> availableHeight
                    vertical -> (availableHeight * 0.34f).toInt().coerceAtMost(verticalChatMaxHeight)
                    else -> availableHeight - playerHeight
                }
                val chatY = when {
                    split -> top
                    vertical -> (height - footerHeight - chatBottomGapPx - chatHeight).coerceAtLeast(top)
                    else -> top + playerHeight
                }
                val superChatPlaceable = if (superChat != null && !isFullscreen) {
                    measurables[4].measure(
                        Constraints(
                            maxWidth = chatWidth,
                            maxHeight = if (vertical) (chatY - top).coerceAtLeast(0) else chatHeight,
                        ),
                    )
                } else null
                val chatInset = if (vertical) 0 else (superChatPlaceable?.height ?: 0)
                val chatPlaceable = if (showInteraction) {
                    measurables[2].measure(
                        Constraints.fixed(chatWidth, (chatHeight - chatInset).coerceAtLeast(0)),
                    )
                } else null
                val footerPlaceable = if (showVerticalFooter) {
                    measurables[3].measure(Constraints.fixed(width, footerHeight))
                } else null
                layout(width, height) {
                    val playerY = when (mode) {
                        LiveRoomLayoutMode.PortraitPanel -> top
                        LiveRoomLayoutMode.LandscapeSplit -> statusTop
                        LiveRoomLayoutMode.PortraitVerticalOverlay,
                        LiveRoomLayoutMode.LandscapeOverlay -> 0
                    }
                    playerPlaceable.place(splitLeft, playerY)
                    scrimPlaceable?.place(0, 0)
                    val chatX = if (split) splitLeft + playerWidth else 0
                    headerPlaceable?.place(if (split) chatX else 0, 0)
                    if (superChatPlaceable != null) {
                        val superChatY = if (vertical) (chatY - superChatPlaceable.height).coerceAtLeast(top) else chatY
                        superChatPlaceable.place(chatX, superChatY)
                    }
                    chatPlaceable?.place(chatX, chatY + chatInset)
                    footerPlaceable?.place(0, height - footerHeight)
                }
            }
        }
        }
    }
}

@Composable
private fun LiveRoomBackground(imageUrl: String, modifier: Modifier = Modifier) {
    val fallback = painterResource(R.drawable.live_room_background)
    PageAwareAsyncImage(
        model = if (imageUrl.isBlank()) R.drawable.live_room_background else imageUrl,
        placeholder = fallback,
        error = fallback,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.graphicsLayer(alpha = 0.6f),
    )
}
