package com.android.purebilibili.feature.video.screen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.unit.Dp
import com.android.purebilibili.core.ui.motion.AppMotionEasing
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.motion.continuityTween
import com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion
import kotlinx.coroutines.flow.first

// Local effects budget, independent of navigation speed and material geometry.
// 150ms follows Material's short effects tier; this is not an Apple HIG constant.
internal const val VIDEO_DETAIL_ENTRY_REVEAL_DURATION_MS = 150
private const val VIDEO_DETAIL_REDUCED_REVEAL_DURATION_MS = 100

/** Retarget the visible viewport from its last height when video metadata changes the layout. */
@Composable
internal fun rememberVideoDetailInlineExpandedHeight(
    bvid: String,
    targetHeight: Dp,
    defaultPreviewHeight: Dp?,
    animationEnabled: Boolean = true,
    windowWidth: Dp = Dp.Unspecified,
    windowHeight: Dp = Dp.Unspecified,
): State<Dp> {
    val reducedMotion = rememberSystemReduceMotion()
    val animate = animationEnabled && LocalComponentMotionEnabled.current && !reducedMotion
    val immediateHeight = rememberUpdatedState(targetHeight)
    val firstPlacement = remember(bvid) { booleanArrayOf(true) }
    androidx.compose.runtime.SideEffect { firstPlacement[0] = false }
    val height = remember(bvid, windowWidth, windowHeight) {
        val usePreview = animate && firstPlacement[0]
        Animatable(
            initialValue = if (usePreview) defaultPreviewHeight ?: targetHeight else targetHeight,
            typeConverter = Dp.VectorConverter,
        )
    }
    LaunchedEffect(height, targetHeight, animate) {
        if (height.value == targetHeight) return@LaunchedEffect
        if (animate) height.animateTo(targetHeight, continuityTween(VIDEO_DETAIL_ENTRY_REVEAL_DURATION_MS))
        else height.snapTo(targetHeight)
    }
    return if (animate) height.asState() else immediateHeight
}

/** Return State so animation ticks are consumed only by the media draw/layer providers. */
@Composable
internal fun rememberVideoDetailFirstFrameReveal(
    bvid: String,
    cid: Long,
    hasRenderedFirstFrame: Boolean,
    entryCover: com.android.purebilibili.feature.video.VideoDetailEntryCover?,
    playerMediaReady: () -> Boolean,
    enabled: Boolean,
): State<Float> {
    val reduceMotion = rememberSystemReduceMotion()
    val reveal = remember(bvid, cid) {
        // Reused/live players already showing a frame must never acquire a new cover.
        Animatable(if (hasRenderedFirstFrame) 1f else 0f)
    }
    val animate = enabled && LocalComponentMotionEnabled.current
    val latestFirstFrame = rememberUpdatedState(hasRenderedFirstFrame)
    // 一旦开始交接，后续的缓冲或换源不能把旧封面停在半透明状态。
    LaunchedEffect(reveal, playerMediaReady, animate, reduceMotion) {
        if (reveal.value < 1f) {
            if (animate) {
                revealVideoDetailFirstFrame(reveal, { latestFirstFrame.value && playerMediaReady() }, reduceMotion)
            } else {
                snapshotFlow { latestFirstFrame.value }.first { it }
                reveal.snapTo(1f)
            }
        }
        entryCover?.reportReveal()
    }
    return reveal.asState()
}

/** 解码回调可能早于播放器封面或输出面的实际绘制，等下层可见再开始淡出。 */
internal suspend fun revealVideoDetailFirstFrame(
    reveal: Animatable<Float, AnimationVector1D>,
    playerMediaReady: () -> Boolean,
    reduceMotion: Boolean,
) {
    snapshotFlow { playerMediaReady() }.first { it }
    reveal.animateTo(
        1f,
        tween(
            durationMillis = if (reduceMotion) VIDEO_DETAIL_REDUCED_REVEAL_DURATION_MS
            else VIDEO_DETAIL_ENTRY_REVEAL_DURATION_MS,
            easing = AppMotionEasing.Md3StandardDecelerate,
        ),
    )
}

/**
 * Call inside the success-content identity. Decide once on mounting: early/cached content
 * continues to use the root morph; only content arriving after landing gets this fade.
 * [contentVisible] gates the animation start: content mounted while the entry transition
 * is still running (Loading skeleton already swapped out) holds at 0 and only fades in
 * once the gate opens, so the skeleton underlay bridges the whole wait without a black gap.
 * Refreshes and return-preview cancellation must not restart the reveal.
 */
@Composable
internal fun rememberVideoDetailLateContentReveal(
    animateOnMount: Boolean,
    contentVisible: Boolean = true,
): State<Float> {
    val reduceMotion = rememberSystemReduceMotion()
    val componentMotionEnabled = LocalComponentMotionEnabled.current
    val reveal = remember {
        Animatable(if ((!animateOnMount || !componentMotionEnabled) && contentVisible) 1f else 0f)
    }
    LaunchedEffect(reveal, reduceMotion, componentMotionEnabled, contentVisible) {
        if (contentVisible && reveal.value < 1f) {
            if (!componentMotionEnabled) {
                reveal.snapTo(1f)
            } else {
                reveal.animateTo(
                    1f,
                    tween(
                        durationMillis = if (reduceMotion) VIDEO_DETAIL_REDUCED_REVEAL_DURATION_MS
                        else VIDEO_DETAIL_ENTRY_REVEAL_DURATION_MS,
                        easing = AppMotionEasing.Md3StandardDecelerate,
                    ),
                )
            }
        }
    }
    return reveal.asState()
}

/**
 * 手机竖屏正文是否已具备从骨架平滑揭开的完整条件：
 * 当推荐数据在进场期间已就绪且用户开启了相关推荐时，等待短暂的 `entryRelatedReady`
 * 错峰放行（通常仅数帧）后再一次性淡入完整正文，避免全局骨架刚淡出又闪出一套推荐骨架再硬切真卡。
 * 若推荐仍在网络加载或用户已关闭推荐，则不阻塞正文立即揭开。
 */
internal fun shouldRevealPhoneDetailContentFromSkeleton(
    hasDetailContent: Boolean,
    detailContentVisible: Boolean,
    entryRelatedReady: Boolean,
    relatedAlreadyLoaded: Boolean,
    showRelatedSection: Boolean,
): Boolean {
    if (!hasDetailContent || !detailContentVisible) return false
    if (!showRelatedSection || !relatedAlreadyLoaded) return true
    return entryRelatedReady
}

/**
 * 关闭一镜到底时的自动播放首帧封面衔接：
 * 自动播放场景下常驻封面持续覆盖到首帧渲染后再经 `entryFirstFrameReveal` 平滑淡出，
 * 手动候播则等播放器封面实际绘制，再交给播放器的起播按钮。
 */
internal fun shouldUseResidentCoverFirstFrameFadeForPlainEntry(
    transitionEnabled: Boolean,
    deferInlinePlayerHost: Boolean,
    autoPlayOnOpenEnabled: Boolean,
    isFullscreenMode: Boolean,
    isPipMode: Boolean,
): Boolean = !transitionEnabled &&
    deferInlinePlayerHost &&
    autoPlayOnOpenEnabled &&
    !isFullscreenMode &&
    !isPipMode

/** Keep the resident cover until the player has drawn its cover or shown a frame. */
internal fun resolveVideoDetailEntryCoverAlpha(
    autoPlay: Boolean,
    playerMediaReady: Boolean,
    playbackFailed: Boolean,
    firstFrameReveal: Float,
): Float = when {
    playbackFailed -> 0f
    !playerMediaReady -> 1f
    !autoPlay -> 0f
    else -> 1f - firstFrameReveal
}
