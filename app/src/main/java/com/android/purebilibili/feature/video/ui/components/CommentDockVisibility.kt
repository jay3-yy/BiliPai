package com.android.purebilibili.feature.video.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.zIndex
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed
import com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource
import com.android.purebilibili.core.ui.rememberVisualWorkActive
import com.android.purebilibili.feature.home.components.glassDockHorizontalMorphSpring
import com.android.purebilibili.feature.home.components.glassDockVerticalMorphSpring
import com.android.purebilibili.feature.home.components.rememberGlassDockMotionStyle
import com.android.purebilibili.feature.home.components.resolveAndroidNativeBottomBarGlassEnabled
import com.android.purebilibili.feature.home.components.resolveLinkedDockGlassHandoffProgress

private const val COMMENT_DOCK_EXIT_START = 0.60f

// 两轴弹簧可随时反向。底栏一旦开始垂直退场，两枚胶囊须已完成轮廓交接。
internal fun resolveCommentDockMergeProgress(horizontal: Float, vertical: Float): Float =
    maxOf(horizontal, vertical / COMMENT_DOCK_EXIT_START).coerceIn(0f, 1f)

internal fun resolveCommentDockExitProgress(vertical: Float): Float =
    ((vertical - COMMENT_DOCK_EXIT_START) / (1f - COMMENT_DOCK_EXIT_START)).coerceIn(0f, 1f)

@Composable
internal fun rememberCommentDockVisibilityState(visible: Boolean): MutableTransitionState<Boolean> =
    remember { MutableTransitionState(visible) }.apply { targetState = visible }

@Composable
internal fun rememberCommentDockBackdrop(
    visibilityState: MutableTransitionState<Boolean>,
    contentReady: Boolean = true,
    otherConsumerVisible: Boolean = false,
    recordingAllowed: Boolean = LocalChromeBackdropRecordingAllowed.current,
    backdropBackground: Color = Color.Unspecified,
    progressiveTopBlur: Boolean = false,
) = rememberChromeBackdropSource(
    // 图片 Dialog 会夺走焦点，仍露出的顶栏继续使用原有采样层；底栏动效仍遵守焦点门控。
    progressiveTopBlur = progressiveTopBlur,
    recordingEnabled = recordingAllowed && (progressiveTopBlur || rememberVisualWorkActive()) &&
        resolveAndroidNativeBottomBarGlassEnabled(liquidGlassEnabled = true, blurEnabled = true) &&
        (otherConsumerVisible || (contentReady && (visibilityState.targetState || !visibilityState.isIdle))),
    backdropBackground = backdropBackground,
    drawScreenContentDirectly = true,
)

@Composable
internal fun CommentDockVisibility(
    visibilityState: MutableTransitionState<Boolean>,
    glassEnabled: Boolean,
    mergeOnExit: Boolean,
    modifier: Modifier = Modifier,
    compact: Boolean? = null,
    content: @Composable (Modifier, (() -> Float)?, Boolean, Boolean) -> Unit,
) {
    val visualWorkActive = !glassEnabled || rememberVisualWorkActive()
    val motionAllowed = visualWorkActive &&
        LocalComponentMotionEnabled.current && !LocalSystemReduceMotion.current
    val glassBottomDockSupported = glassEnabled &&
        resolveAndroidNativeBottomBarGlassEnabled(liquidGlassEnabled = true, blurEnabled = true)
    val canMorph = motionAllowed && glassBottomDockSupported &&
        LocalChromeBackdropRecordingAllowed.current
    val morphOnExit = canMorph && mergeOnExit
    // 持久紧凑态（compact）属于布局状态而非循环动效：图片预览等弹窗短暂抢占窗口焦点时，
    // 不可因 visualWorkActive 变 false 而销毁 compactTransition，避免底栏在弹窗开关瞬间解体再合体。
    val morphWhileVisible = glassBottomDockSupported && compact != null
    val dockMotionStyle = rememberGlassDockMotionStyle(enabled = morphOnExit || (motionAllowed && morphWhileVisible))
    AnimatedVisibility(
        visibleState = visibilityState,
        modifier = modifier,
        enter = if (motionAllowed && !morphOnExit) {
            slideInVertically(initialOffsetY = { it }) + fadeIn()
        } else EnterTransition.None,
        exit = if (motionAllowed && !morphOnExit) {
            slideOutVertically(targetOffsetY = { it }) + fadeOut()
        } else ExitTransition.None,
    ) {
        val compactTransition = if (morphWhileVisible) {
            updateTransition(targetState = compact == true, label = "commentDockCompact")
        } else null
        val mergeProgress: (() -> Float)?
        val barModifier: Modifier
        if (morphOnExit) {
            // Register both axes on AnimatedVisibility so the bar stays mounted until
            // the springs settle, including when a scroll reverses an in-flight exit.
            val horizontal = transition.animateFloat(
                transitionSpec = {
                    glassDockHorizontalMorphSpring(
                        glassEnabled = true,
                        style = dockMotionStyle,
                        expanding = targetState == EnterExitState.Visible,
                    )
                },
                label = "commentDockMerge",
            ) { if (it == EnterExitState.Visible) 0f else 1f }
            val vertical = transition.animateFloat(
                transitionSpec = {
                    glassDockVerticalMorphSpring(
                        glassEnabled = true,
                        style = dockMotionStyle,
                        expanding = targetState == EnterExitState.Visible,
                    )
                },
                label = "commentDockExit",
            ) { if (it == EnterExitState.Visible) 0f else 1f }
            mergeProgress = remember(horizontal, vertical) {
                { resolveCommentDockMergeProgress(horizontal.value, vertical.value) }
            }
            barModifier = Modifier.graphicsLayer {
                val exitProgress = resolveCommentDockExitProgress(vertical.value)
                translationY = size.height * exitProgress
                alpha = 1f - exitProgress
            }
        } else {
            mergeProgress = if (compactTransition != null) {
                val progress = compactTransition.animateFloat(
                    transitionSpec = {
                        if (motionAllowed) {
                            glassDockHorizontalMorphSpring(
                                glassEnabled = true,
                                style = dockMotionStyle,
                                expanding = !targetState,
                            )
                        } else {
                            snap()
                        }
                    },
                    label = "commentDockCompactProgress",
                ) { if (it) 1f else 0f }
                remember(progress) { { progress.value.coerceIn(0f, 1f) } }
            } else null
            barModifier = Modifier
        }
        val primaryEnabled = if (morphOnExit || morphWhileVisible) {
            visibilityState.targetState && transition.currentState == EnterExitState.Visible && !transition.isRunning
        } else true
        val actionsEnabled = primaryEnabled && (compactTransition == null ||
            (!compactTransition.currentState && !compactTransition.targetState && !compactTransition.isRunning))
        content(barModifier, mergeProgress, primaryEnabled, actionsEnabled)
    }
}

/** The persistent compact state aligns to the start. Both capsules converge centrally during exit. */
@Composable
internal fun rememberCommentDockCapsuleModifiers(
    mergeProgress: (() -> Float)?,
    gap: Dp,
    mergeTowardStart: Boolean,
): Pair<Modifier, Modifier> {
    if (mergeProgress == null) return Modifier to Modifier

    val endDirection = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1f else -1f
    return remember(mergeProgress, gap, endDirection, mergeTowardStart) {
        val replyWidth = mutableIntStateOf(0)
        val actionWidth = mutableIntStateOf(0)
        val reply = Modifier
            .onSizeChanged { replyWidth.intValue = it.width }
            .zIndex(1f)
            .graphicsLayer {
                val targetOffset = if (mergeTowardStart) -gap.toPx() else (actionWidth.intValue + gap.toPx()) / 2f
                translationX = endDirection * targetOffset * mergeProgress()
            }
        val actions = Modifier
            .onSizeChanged { actionWidth.intValue = it.width }
            .graphicsLayer {
                val progress = mergeProgress()
                val targetOffset = if (mergeTowardStart) {
                    (replyWidth.intValue + actionWidth.intValue) / 2f + 2f * gap.toPx()
                } else {
                    (replyWidth.intValue + gap.toPx()) / 2f
                }
                translationX = -endDirection * targetOffset * progress
                scaleX = 1f - 0.25f * progress
            }
        reply to actions
    }
}

internal fun Modifier.commentDockActionShellFade(
    mergeProgress: (() -> Float)?,
    mergeTowardStart: Boolean,
): Modifier = if (mergeProgress == null) this else graphicsLayer {
    // The shell and the icons have separate fades so their alpha does not multiply.
    val progress = mergeProgress()
    val handoffProgress = if (mergeTowardStart) progress - 0.45f else progress
    alpha = 1f - resolveLinkedDockGlassHandoffProgress(handoffProgress)
}

internal fun Modifier.commentDockActionFade(
    mergeProgress: (() -> Float)?,
    index: Int,
): Modifier = if (mergeProgress == null) this else graphicsLayer {
    // The outermost action hands off first as its capsule approaches the reply.
    alpha = 1f - resolveLinkedDockGlassHandoffProgress(mergeProgress() * (1.15f + index * 0.2f))
}

internal fun Modifier.commentDockActionSemantics(visible: Boolean): Modifier =
    if (visible) this else clearAndSetSemantics {}
