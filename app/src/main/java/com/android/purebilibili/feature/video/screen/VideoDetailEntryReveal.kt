package com.android.purebilibili.feature.video.screen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import com.android.purebilibili.core.ui.motion.AppMotionEasing
import com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion

// Local effects budget, independent of navigation speed and material geometry.
// 150ms follows Material's short effects tier; this is not an Apple HIG constant.
internal const val VIDEO_DETAIL_ENTRY_REVEAL_DURATION_MS = 150
private const val VIDEO_DETAIL_REDUCED_REVEAL_DURATION_MS = 100

/** Return State so animation ticks are consumed only by the media draw/layer providers. */
@Composable
internal fun rememberVideoDetailFirstFrameReveal(
    bvid: String,
    cid: Long,
    hasRenderedFirstFrame: Boolean,
    enabled: Boolean,
): State<Float> {
    val reduceMotion = rememberSystemReduceMotion()
    val reveal = remember(bvid, cid) {
        // Reused/live players already showing a frame must never acquire a new cover.
        Animatable(if (!enabled || hasRenderedFirstFrame) 1f else 0f)
    }
    LaunchedEffect(reveal, enabled, hasRenderedFirstFrame, reduceMotion) {
        when {
            !enabled -> reveal.snapTo(1f)
            !hasRenderedFirstFrame -> reveal.snapTo(0f)
            else -> reveal.animateTo(
                1f,
                tween(
                    durationMillis = if (reduceMotion) VIDEO_DETAIL_REDUCED_REVEAL_DURATION_MS
                    else VIDEO_DETAIL_ENTRY_REVEAL_DURATION_MS,
                    easing = AppMotionEasing.Md3StandardDecelerate,
                ),
            )
        }
    }
    return reveal.asState()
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
    val reveal = remember { Animatable(if (!animateOnMount && contentVisible) 1f else 0f) }
    LaunchedEffect(reveal, reduceMotion, contentVisible) {
        if (contentVisible && reveal.value < 1f) {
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
 * 骨架扫光门控：入场延迟期间保持静态，且一旦正文开始覆盖淡入就停止扫光，
 * 避免数据已到时骨架在淡出的最后 150ms 才突然闪一下高光。
 */
internal fun shouldAnimateVideoDetailSkeleton(
    deferEntryContent: Boolean,
    entryTransitionFinished: Boolean,
    contentRevealStarted: Boolean,
): Boolean {
    if (contentRevealStarted) return false
    return !deferEntryContent || entryTransitionFinished
}

/**
 * 关闭一镜到底时的自动播放首帧封面衔接：
 * 自动播放场景下常驻封面持续覆盖到首帧渲染后再经 `entryFirstFrameReveal` 平滑淡出，
 * 避免播放器刚挂载未出首帧时硬切封面导致黑闪；手动候播仍交给播放器自身封面与起播按钮。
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
