package com.android.purebilibili.navigation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private const val COMPANION_ENTRY_SLIDE_DP = 28f
private const val COMPANION_ENTRY_INITIAL_SCALE = 0.985f
private const val COMPANION_ENTRY_ALPHA_WINDOW = 0.65f
private const val COMPANION_EXPAND_SLIDE_DP = 24f
private const val COMPANION_RESTORE_VIDEO_SLIDE_DP = -20f
private const val COMPANION_RESTORE_FEED_SLIDE_DP = -18f
private const val COMPANION_RESTORE_FEED_INITIAL_ALPHA = 0.78f
private const val COMPANION_CLOSE_FEED_SLIDE_DP = -14f
private const val COMPANION_CLOSE_FEED_INITIAL_ALPHA = 0.90f
private const val COMPANION_VIDEO_SWAP_INITIAL_ALPHA = 0.88f

internal data class CompanionPaneEntryFrame(
    val translationXDp: Float,
    val scale: Float,
    val alpha: Float,
)

internal data class CompanionPaneModeShiftFrame(
    val videoTranslationXDp: Float,
    val feedTranslationXDp: Float,
    val feedAlpha: Float,
)

internal data class CompanionPaneCloseFeedFrame(
    val feedTranslationXDp: Float,
    val feedAlpha: Float,
)

/** 关闭伴随视频栏回到满宽列表时的轻量收口帧，避免列表宽跳变发硬。 */
internal fun resolveCompanionPaneCloseFeedFrame(
    progress: Float,
    reducedMotion: Boolean,
): CompanionPaneCloseFeedFrame {
    val p = progress.coerceIn(0f, 1f)
    if (reducedMotion || p >= 0.999f) {
        return CompanionPaneCloseFeedFrame(feedTranslationXDp = 0f, feedAlpha = 1f)
    }
    return CompanionPaneCloseFeedFrame(
        feedTranslationXDp = COMPANION_CLOSE_FEED_SLIDE_DP * (1f - p),
        feedAlpha = (COMPANION_CLOSE_FEED_INITIAL_ALPHA +
            (1f - COMPANION_CLOSE_FEED_INITIAL_ALPHA) * p).coerceIn(0f, 1f),
    )
}

/** 伴随右栏内切换相关视频时的微淡入透明度，保持播放器与正文自然衔接。 */
internal fun resolveCompanionPaneVideoSwapAlpha(
    progress: Float,
    reducedMotion: Boolean,
): Float {
    val p = progress.coerceIn(0f, 1f)
    if (reducedMotion || p >= 0.999f) return 1f
    return (COMPANION_VIDEO_SWAP_INITIAL_ALPHA +
        (1f - COMPANION_VIDEO_SWAP_INITIAL_ALPHA) * p).coerceIn(0f, 1f)
}

/** 大屏伴随视频栏入场视觉帧：短程横移 + 轻微等比缩放，透明窗口内不拉伸视频画面。 */
internal fun resolveCompanionPaneEntryFrame(
    progress: Float,
    reducedMotion: Boolean,
): CompanionPaneEntryFrame {
    val p = progress.coerceIn(0f, 1f)
    if (reducedMotion || p >= 0.999f) {
        return CompanionPaneEntryFrame(translationXDp = 0f, scale = 1f, alpha = 1f)
    }
    return CompanionPaneEntryFrame(
        translationXDp = COMPANION_ENTRY_SLIDE_DP * (1f - p),
        scale = COMPANION_ENTRY_INITIAL_SCALE + (1f - COMPANION_ENTRY_INITIAL_SCALE) * p,
        alpha = (p / COMPANION_ENTRY_ALPHA_WINDOW).coerceIn(0f, 1f),
    )
}

/** 分栏 ↔ 全宽沉浸切换的纯图层位移与列表恢复透明度，避免逐帧重测网格与播放器。 */
internal fun resolveCompanionPaneModeShiftFrame(
    progress: Float,
    videoFillsWindow: Boolean,
    reducedMotion: Boolean,
): CompanionPaneModeShiftFrame {
    val p = progress.coerceIn(0f, 1f)
    if (reducedMotion || p >= 0.999f) {
        return CompanionPaneModeShiftFrame(
            videoTranslationXDp = 0f,
            feedTranslationXDp = 0f,
            feedAlpha = 1f,
        )
    }
    val remaining = 1f - p
    return if (videoFillsWindow) {
        CompanionPaneModeShiftFrame(
            videoTranslationXDp = COMPANION_EXPAND_SLIDE_DP * remaining,
            feedTranslationXDp = 0f,
            feedAlpha = 1f,
        )
    } else {
        CompanionPaneModeShiftFrame(
            videoTranslationXDp = COMPANION_RESTORE_VIDEO_SLIDE_DP * remaining,
            feedTranslationXDp = COMPANION_RESTORE_FEED_SLIDE_DP * remaining,
            feedAlpha = (COMPANION_RESTORE_FEED_INITIAL_ALPHA +
                (1f - COMPANION_RESTORE_FEED_INITIAL_ALPHA) * p).coerceIn(0f, 1f),
        )
    }
}

@Stable
internal class CompanionPaneMotionState(
    val entryProgress: Animatable<Float, *>,
    val modeShiftProgress: Animatable<Float, *>,
    val closeFeedProgress: Animatable<Float, *>,
    val videoSwapProgress: Animatable<Float, *>,
    initialVideoFillsWindow: Boolean,
    initialReducedMotion: Boolean,
) {
    var videoFillsWindow by mutableStateOf(initialVideoFillsWindow)
    var reducedMotion by mutableStateOf(initialReducedMotion)
    var isFeedCloseSettling by mutableStateOf(false)
}

@Composable
internal fun rememberCompanionPaneMotionState(
    paneVisible: Boolean,
    videoFillsWindow: Boolean,
    reducedMotion: Boolean,
    activeVideoIdentity: String? = null,
): CompanionPaneMotionState {
    val entryProgress = remember { Animatable(if (paneVisible && reducedMotion) 1f else 0f) }
    val modeShiftProgress = remember { Animatable(1f) }
    val closeFeedProgress = remember { Animatable(1f) }
    val videoSwapProgress = remember { Animatable(1f) }
    var previousPaneVisible by remember { mutableStateOf(paneVisible) }
    var previousVideoFillsWindow by remember { mutableStateOf<Boolean?>(null) }
    var previousVideoIdentity by remember { mutableStateOf<String?>(null) }
    val state = remember(entryProgress, modeShiftProgress, closeFeedProgress, videoSwapProgress) {
        CompanionPaneMotionState(
            entryProgress = entryProgress,
            modeShiftProgress = modeShiftProgress,
            closeFeedProgress = closeFeedProgress,
            videoSwapProgress = videoSwapProgress,
            initialVideoFillsWindow = videoFillsWindow,
            initialReducedMotion = reducedMotion,
        )
    }
    state.videoFillsWindow = videoFillsWindow
    state.reducedMotion = reducedMotion

    LaunchedEffect(paneVisible, reducedMotion) {
        val wasVisible = previousPaneVisible
        previousPaneVisible = paneVisible
        if (!paneVisible) {
            entryProgress.snapTo(0f)
            modeShiftProgress.snapTo(1f)
            videoSwapProgress.snapTo(1f)
            previousVideoFillsWindow = null
            previousVideoIdentity = null
            if (wasVisible && !reducedMotion) {
                state.isFeedCloseSettling = true
                closeFeedProgress.snapTo(0f)
                try {
                    closeFeedProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = 0.96f,
                            stiffness = 460f,
                            visibilityThreshold = 0.001f,
                        ),
                    )
                } finally {
                    state.isFeedCloseSettling = false
                }
            } else {
                state.isFeedCloseSettling = false
                closeFeedProgress.snapTo(1f)
            }
        } else {
            state.isFeedCloseSettling = false
            closeFeedProgress.snapTo(1f)
            if (reducedMotion) {
                entryProgress.snapTo(1f)
            } else if (entryProgress.value < 0.999f) {
                entryProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = 0.94f,
                        stiffness = 380f,
                        visibilityThreshold = 0.001f,
                    ),
                )
            }
        }
    }

    LaunchedEffect(paneVisible, activeVideoIdentity, reducedMotion) {
        val previous = previousVideoIdentity
        previousVideoIdentity = if (paneVisible) activeVideoIdentity else null
        if (!paneVisible || previous == null || activeVideoIdentity == null || previous == activeVideoIdentity) {
            return@LaunchedEffect
        }
        if (reducedMotion) {
            videoSwapProgress.snapTo(1f)
        } else {
            videoSwapProgress.snapTo(0f)
            videoSwapProgress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 1f,
                    stiffness = 520f,
                    visibilityThreshold = 0.001f,
                ),
            )
        }
    }

    LaunchedEffect(paneVisible, videoFillsWindow, reducedMotion) {
        val previous = previousVideoFillsWindow
        previousVideoFillsWindow = if (paneVisible) videoFillsWindow else null
        if (!paneVisible || previous == null || previous == videoFillsWindow) return@LaunchedEffect
        if (reducedMotion) {
            modeShiftProgress.snapTo(1f)
        } else {
            modeShiftProgress.snapTo(0f)
            modeShiftProgress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.96f,
                    stiffness = 420f,
                    visibilityThreshold = 0.001f,
                ),
            )
        }
    }

    return state
}

internal fun Modifier.companionVideoPaneMotion(
    motionState: CompanionPaneMotionState,
    layoutDirection: LayoutDirection,
): Modifier = graphicsLayer {
    val direction = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f
    val entry = resolveCompanionPaneEntryFrame(
        progress = motionState.entryProgress.value,
        reducedMotion = motionState.reducedMotion,
    )
    val shift = resolveCompanionPaneModeShiftFrame(
        progress = motionState.modeShiftProgress.value,
        videoFillsWindow = motionState.videoFillsWindow,
        reducedMotion = motionState.reducedMotion,
    )
    val swapAlpha = resolveCompanionPaneVideoSwapAlpha(
        progress = motionState.videoSwapProgress.value,
        reducedMotion = motionState.reducedMotion,
    )
    translationX = (entry.translationXDp + shift.videoTranslationXDp).dp.toPx() * direction
    scaleX = entry.scale
    scaleY = entry.scale
    transformOrigin = TransformOrigin(if (direction > 0f) 1f else 0f, 0.5f)
    alpha = (entry.alpha * swapAlpha).coerceIn(0f, 1f)
}

internal fun Modifier.companionFeedPaneMotion(
    motionState: CompanionPaneMotionState,
    layoutDirection: LayoutDirection,
    active: Boolean,
): Modifier = if (!active) this else graphicsLayer {
    val direction = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f
    val shift = resolveCompanionPaneModeShiftFrame(
        progress = motionState.modeShiftProgress.value,
        videoFillsWindow = motionState.videoFillsWindow,
        reducedMotion = motionState.reducedMotion,
    )
    val close = resolveCompanionPaneCloseFeedFrame(
        progress = motionState.closeFeedProgress.value,
        reducedMotion = motionState.reducedMotion,
    )
    translationX = (shift.feedTranslationXDp + close.feedTranslationXDp).dp.toPx() * direction
    alpha = (shift.feedAlpha * close.feedAlpha).coerceIn(0f, 1f)
}
