package com.android.purebilibili.navigation3

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.android.purebilibili.core.ui.AppHapticScene
import com.android.purebilibili.core.ui.rememberAppHapticFeedback
import top.yukonga.miuix.kmp.nav.gesture.NavFreeDragDriver
import kotlin.math.abs
import kotlin.math.hypot

/**
 * 视频详情页与静止导航宿主之间共享的自由跟手区域状态。
 *
 * 指针识别器运行在静止外层（位于 `graphicsLayer` 缩放/平移之上），避免坐标逆变换抖动；
 * 详情页内部通过此对象实时上报播放器底边、允许的触发方向与子列表未消费的越界滚动量。
 */
@Stable
internal class VideoFreeDragRegionState {
    var enabled: Boolean = false
    var playerBottomPx: Int = 0
    var allowHorizontalSwipe: Boolean = false
    var horizontalSwipeMode: FreeDragHorizontalSwipeMode = FreeDragHorizontalSwipeMode.BIDIRECTIONAL
    var allowPullDown: Boolean = false
    var allowBottomSwipeUp: Boolean = false
    var pointerBelowPlayer: Boolean = false
    var postScrollUnconsumedX: Float = 0f
    var postScrollUnconsumedY: Float = 0f
    private var suppressCount: Int = 0

    val isSuppressed: Boolean
        get() = suppressCount > 0

    val isEffectivelyEnabled: Boolean
        get() = enabled && !isSuppressed

    fun acquireSuppression() {
        suppressCount += 1
    }

    fun releaseSuppression() {
        if (suppressCount > 0) suppressCount -= 1
    }

    fun applyPolicy(policy: PageFreeDragPolicy) {
        enabled = policy.enabled
        playerBottomPx = 0
        allowHorizontalSwipe = policy.allowHorizontalSwipe
        horizontalSwipeMode = policy.horizontalSwipeMode
        allowPullDown = policy.allowPullDown
        allowBottomSwipeUp = policy.allowBottomSwipeUp
    }

    fun resetPostScroll() {
        postScrollUnconsumedX = 0f
        postScrollUnconsumedY = 0f
    }

    fun clear() {
        enabled = false
        playerBottomPx = 0
        allowHorizontalSwipe = false
        horizontalSwipeMode = FreeDragHorizontalSwipeMode.BIDIRECTIONAL
        allowPullDown = false
        allowBottomSwipeUp = false
        pointerBelowPlayer = false
        resetPostScroll()
    }
}

internal val LocalVideoFreeDragRegionState = staticCompositionLocalOf<VideoFreeDragRegionState?> { null }

/** 在页内局部模式（搜索、图片预览、输入态、弹层等）激活期间临时抑制自由跟手返回。 */
@Composable
internal fun SuppressPageFreeDragReturn(suppressed: Boolean) {
    val region = LocalVideoFreeDragRegionState.current ?: return
    DisposableEffect(region, suppressed) {
        if (suppressed) {
            region.acquireSuppression()
            onDispose { region.releaseSuppression() }
        } else {
            onDispose { }
        }
    }
}

/** 为带 HorizontalPager / LazyRow / LazyColumn 的非媒体页挂接边界越界滚动观察器。 */
@Composable
internal fun Modifier.pageFreeDragNestedScroll(): Modifier {
    val region = LocalVideoFreeDragRegionState.current ?: return this
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val observer = remember(region, isRtl) { createVideoFreeDragNestedScrollObserver(region, isRtl) }
    return this.nestedScroll(observer)
}

internal enum class VideoFreeDragArbitrationResult {
    Continue,
    Claim,
    Yield,
}

/**
 * 纯函数仲裁：决定视频详情页内的非播放器区触摸是否应接管为 360° 自由跟手返回。
 *
 * - 播放器区域内（`downY <= playerBottomPx`）直接让出，确保横滑进度、纵滑亮度/音量零冲突；
 * - 向上滑动（浏览简介/评论）直接让出；
 * - 子容器未消费（如标签栏、操作栏）时达到阈值立即接管；
 * - 子容器已消费（`HorizontalPager` / `LazyColumn` / `LazyRow`）时仅在 `NestedScrollConnection.onPostScroll`
 *   上报到达滚动边界后的未消费余量时接管，避免误抢页签切换或剧集横滑。
 */
internal const val FREE_DRAG_BOTTOM_SWIPE_UP_EDGE_DP = 64f
internal const val FREE_DRAG_CANCEL_HYSTERESIS_RATIO = 0.19f

internal enum class FreeDragThresholdHaptic {
    NONE,
    ENTER_COMMIT_ZONE,
    EXIT_COMMIT_ZONE,
}

/**
 * 自由拖拽跨提交阈值触觉状态机（带滞回区）：
 * 仅在位移首次越过提交线（24% 短边）或回退到滞回线（19% 短边）以内时发一次触觉，
 * 避免用户在阈值附近微调时连续抖震。
 */
internal fun resolveFreeDragThresholdCrossing(
    wasInCommitZone: Boolean,
    dx: Float,
    dy: Float,
    hostWidthPx: Float,
    hostHeightPx: Float,
): Pair<Boolean, FreeDragThresholdHaptic> {
    if (!dx.isFinite() || !dy.isFinite() || hostWidthPx <= 1f || hostHeightPx <= 1f) {
        return wasInCommitZone to FreeDragThresholdHaptic.NONE
    }
    val shortSide = minOf(hostWidthPx, hostHeightPx)
    val dist = hypot(dx, dy)
    return if (!wasInCommitZone && dist >= shortSide * FREE_DRAG_COMMIT_DISTANCE_RATIO) {
        true to FreeDragThresholdHaptic.ENTER_COMMIT_ZONE
    } else if (wasInCommitZone && dist <= shortSide * FREE_DRAG_CANCEL_HYSTERESIS_RATIO) {
        false to FreeDragThresholdHaptic.EXIT_COMMIT_ZONE
    } else {
        wasInCommitZone to FreeDragThresholdHaptic.NONE
    }
}

internal fun resolveVideoFreeDragClaim(
    enabled: Boolean,
    downY: Float,
    playerBottomPx: Int,
    totalDx: Float,
    totalDy: Float,
    touchSlop: Float,
    childConsumed: Boolean,
    allowHorizontalSwipe: Boolean,
    allowPullDown: Boolean,
    postScrollUnconsumedX: Float,
    postScrollUnconsumedY: Float,
    density: Float,
    allowBottomSwipeUp: Boolean = false,
    hostHeightPx: Float = 0f,
    downLocalY: Float = downY,
    horizontalSwipeMode: FreeDragHorizontalSwipeMode = FreeDragHorizontalSwipeMode.BIDIRECTIONAL,
    isRtl: Boolean = false,
    downLocalX: Float = Float.NaN,
    hostWidthPx: Float = 0f,
    leftSystemGestureInsetPx: Float = 0f,
    rightSystemGestureInsetPx: Float = 0f,
): VideoFreeDragArbitrationResult {
    if (!enabled) return VideoFreeDragArbitrationResult.Yield
    if (downLocalX.isFinite()) {
        if (leftSystemGestureInsetPx > 0f && downLocalX < leftSystemGestureInsetPx) {
            return VideoFreeDragArbitrationResult.Yield
        }
        if (rightSystemGestureInsetPx > 0f && hostWidthPx > 0f &&
            downLocalX > hostWidthPx - rightSystemGestureInsetPx
        ) {
            return VideoFreeDragArbitrationResult.Yield
        }
    }
    if (playerBottomPx > 0 && downY <= playerBottomPx.toFloat()) {
        return VideoFreeDragArbitrationResult.Yield
    }
    if (!totalDx.isFinite() || !totalDy.isFinite()) return VideoFreeDragArbitrationResult.Yield
    val safeSlop = touchSlop.coerceAtLeast(1f)
    val absX = abs(totalDx)
    val absY = abs(totalDy)
    val dist = hypot(totalDx, totalDy)
    if (dist < safeSlop) return VideoFreeDragArbitrationResult.Continue

    val isHorizontal = absX >= absY * 1.1f
    val isDownward = totalDy > 0f && absY >= absX * 1.1f
    val isUpward = totalDy < 0f && absY >= absX * 1.1f
    if (isUpward) {
        val safeDensity = density.coerceAtLeast(1f)
        val inBottomSwipeZone = allowBottomSwipeUp &&
            hostHeightPx > 0f &&
            downLocalY >= hostHeightPx - FREE_DRAG_BOTTOM_SWIPE_UP_EDGE_DP * safeDensity
        return if (inBottomSwipeZone) {
            VideoFreeDragArbitrationResult.Claim
        } else {
            VideoFreeDragArbitrationResult.Yield
        }
    }

    val horizontalDirectionAllowed = allowHorizontalSwipe && when (horizontalSwipeMode) {
        FreeDragHorizontalSwipeMode.NONE -> false
        FreeDragHorizontalSwipeMode.BIDIRECTIONAL -> true
        FreeDragHorizontalSwipeMode.START_TO_END -> if (isRtl) totalDx < 0f else totalDx > 0f
    }
    // 当页面同时允许下拉与当前方向的横滑时，合并 45° 附近的斜向下拉扇区，避免单手弧形下拉掉进死区。
    val isAllowedDiagonalPullDown = !isHorizontal && !isDownward && !isUpward &&
        totalDy > 0f && allowPullDown && horizontalDirectionAllowed

    if (!childConsumed) {
        if (isHorizontal && horizontalDirectionAllowed) return VideoFreeDragArbitrationResult.Claim
        if (isDownward && allowPullDown) return VideoFreeDragArbitrationResult.Claim
        if (isAllowedDiagonalPullDown) return VideoFreeDragArbitrationResult.Claim
        return if (dist > safeSlop * 2f) {
            VideoFreeDragArbitrationResult.Yield
        } else {
            VideoFreeDragArbitrationResult.Continue
        }
    }

    val boundarySlop = 6f * density.coerceAtLeast(1f)
    if (isHorizontal && horizontalDirectionAllowed &&
        abs(postScrollUnconsumedX) >= boundarySlop &&
        postScrollUnconsumedX * totalDx > 0f
    ) {
        return VideoFreeDragArbitrationResult.Claim
    }
    if (isDownward && allowPullDown && postScrollUnconsumedY >= boundarySlop) {
        return VideoFreeDragArbitrationResult.Claim
    }
    if (isAllowedDiagonalPullDown && (
            postScrollUnconsumedY >= boundarySlop ||
                (abs(postScrollUnconsumedX) >= boundarySlop && postScrollUnconsumedX * totalDx > 0f)
            )
    ) {
        return VideoFreeDragArbitrationResult.Claim
    }
    if (abs(postScrollUnconsumedX) < 0.5f && abs(postScrollUnconsumedY) < 0.5f && dist > safeSlop * 1.6f) {
        return VideoFreeDragArbitrationResult.Yield
    }
    return VideoFreeDragArbitrationResult.Continue
}

/**
 * 挂在页面内容容器上的轻量嵌套滚动观察器：
 * 仅在触摸起点位于播放器下方且功能开启时，记录 `HorizontalPager` / `LazyColumn` / `LazyRow`
 * 到达边界后未消费的滚动余量，供外层静止识别器在同帧 `Final` 阶段无冲突接管。
 */
internal fun createVideoFreeDragNestedScrollObserver(
    regionState: VideoFreeDragRegionState,
    isRtl: Boolean = false,
): NestedScrollConnection = object : NestedScrollConnection {
    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        if (source != NestedScrollSource.UserInput || !regionState.isEffectivelyEnabled || !regionState.pointerBelowPlayer) {
            return Offset.Zero
        }
        val horizontalOverflowAllowed = regionState.allowHorizontalSwipe && when (regionState.horizontalSwipeMode) {
            FreeDragHorizontalSwipeMode.NONE -> false
            FreeDragHorizontalSwipeMode.BIDIRECTIONAL -> abs(available.x) > 0f
            FreeDragHorizontalSwipeMode.START_TO_END -> if (isRtl) available.x < 0f else available.x > 0f
        }
        val interceptX = if (horizontalOverflowAllowed) {
            regionState.postScrollUnconsumedX += available.x
            available.x
        } else 0f
        val interceptY = if (regionState.allowPullDown && available.y > 0f) {
            regionState.postScrollUnconsumedY += available.y
            available.y
        } else 0f
        return Offset(interceptX, interceptY)
    }
}

/**
 * 挂在静止导航条目宿主（`graphicsLayer` 容器之外）的 360° 自由跟手返回手势识别器。
 */
internal fun Modifier.videoDetailFreeDragReturnHost(
    enabled: Boolean,
    driver: NavFreeDragDriver?,
    regionState: VideoFreeDragRegionState,
    hostOriginYProvider: () -> Float = { 0f },
    onFreeDragSessionStart: () -> Unit = {},
): Modifier = composed {
    if (!enabled || driver == null) return@composed this
    val stableRegion = remember(regionState) { regionState }
    val navigationHaptic = rememberAppHapticFeedback(AppHapticScene.NAVIGATION)
    val latestNavigationHaptic = rememberUpdatedState(navigationHaptic)
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val composeDensity = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val systemGestures = WindowInsets.systemGestures
    val leftEdgeInsetPx = rememberUpdatedState(
        systemGestures.getLeft(composeDensity, layoutDirection).toFloat(),
    )
    val rightEdgeInsetPx = rememberUpdatedState(
        systemGestures.getRight(composeDensity, layoutDirection).toFloat(),
    )
    this.pointerInput(enabled, driver, stableRegion, isRtl) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            stableRegion.resetPostScroll()
            val leftInset = leftEdgeInsetPx.value
            val rightInset = rightEdgeInsetPx.value
            if ((leftInset > 0f && down.position.x < leftInset) ||
                (rightInset > 0f && down.position.x > size.width.toFloat() - rightInset)
            ) {
                stableRegion.pointerBelowPlayer = false
                return@awaitEachGesture
            }
            val downRootY = down.position.y + hostOriginYProvider()
            val belowPlayer = stableRegion.isEffectivelyEnabled &&
                (stableRegion.playerBottomPx <= 0 || downRootY > stableRegion.playerBottomPx.toFloat())
            stableRegion.pointerBelowPlayer = belowPlayer
            if (!belowPlayer) return@awaitEachGesture

            val slop = viewConfiguration.touchSlop
            val velocityTracker = VelocityTracker()
            velocityTracker.addPosition(down.uptimeMillis, down.position)
            var totalDx = 0f
            var totalDy = 0f
            var claimPosition = down.position
            var claimed = false

            // 1. 仲裁阶段（PointerEventPass.Final）：先让子组件处理点击、翻页、滚动与播放器手势。
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Final)
                val change = event.changes.firstOrNull { it.id == down.id } ?: run {
                    stableRegion.pointerBelowPlayer = false
                    return@awaitEachGesture
                }
                if (event.changes.count { it.pressed } > 1 || !change.pressed) {
                    stableRegion.pointerBelowPlayer = false
                    return@awaitEachGesture
                }
                velocityTracker.addPosition(change.uptimeMillis, change.position)
                val delta = change.positionChangeIgnoreConsumed()
                if (delta.x == 0f && delta.y == 0f) continue
                totalDx += delta.x
                totalDy += delta.y
                when (
                    resolveVideoFreeDragClaim(
                        enabled = stableRegion.isEffectivelyEnabled,
                        downY = downRootY,
                        playerBottomPx = stableRegion.playerBottomPx,
                        totalDx = totalDx,
                        totalDy = totalDy,
                        touchSlop = slop,
                        childConsumed = change.isConsumed,
                        allowHorizontalSwipe = stableRegion.allowHorizontalSwipe,
                        allowPullDown = stableRegion.allowPullDown,
                        postScrollUnconsumedX = stableRegion.postScrollUnconsumedX,
                        postScrollUnconsumedY = stableRegion.postScrollUnconsumedY,
                        density = density,
                        allowBottomSwipeUp = stableRegion.allowBottomSwipeUp,
                        hostHeightPx = size.height.toFloat(),
                        downLocalY = down.position.y,
                        horizontalSwipeMode = stableRegion.horizontalSwipeMode,
                        isRtl = isRtl,
                    )
                ) {
                    VideoFreeDragArbitrationResult.Continue -> Unit
                    VideoFreeDragArbitrationResult.Yield -> {
                        stableRegion.pointerBelowPlayer = false
                        return@awaitEachGesture
                    }
                    VideoFreeDragArbitrationResult.Claim -> {
                        claimPosition = change.position
                        change.consume()
                        claimed = true
                        break
                    }
                }
            }

            if (!claimed) {
                stableRegion.pointerBelowPlayer = false
                return@awaitEachGesture
            }

            val anchorX = claimPosition.x
            val anchorY = claimPosition.y
            val sessionId = driver.begin(anchorX, anchorY) ?: run {
                stableRegion.pointerBelowPlayer = false
                return@awaitEachGesture
            }
            onFreeDragSessionStart()
            val hostW = size.width.toFloat().coerceAtLeast(1f)
            val hostH = size.height.toFloat().coerceAtLeast(1f)
            var lastX = anchorX
            var lastY = anchorY
            var inCommitZone = false
            var forceCancel = false
            var loopFinished = false

            // 2. 独占跟手阶段（PointerEventPass.Initial）：接管双轴，允许跨播放器与状态栏 360° 无死角拖拽。
            try {
                driver.update(
                    sessionId = sessionId,
                    progress = 0.002f,
                    touchX = anchorX,
                    touchY = anchorY,
                    initialTouchX = anchorX,
                    initialTouchY = anchorY,
                    velocityX = 0f,
                    velocityY = 0f,
                )
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id }
                    if (forceCancel || event.changes.any { it.id != down.id && it.pressed } || change == null) {
                        forceCancel = true
                        event.changes.forEach { it.consume() }
                        if (event.changes.none { it.pressed }) break
                        continue
                    }
                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                    if (!change.pressed) {
                        forceCancel = change.isConsumed
                        event.changes.forEach { it.consume() }
                        break
                    }
                    change.consume()
                    lastX = change.position.x
                    lastY = change.position.y
                    val dx = lastX - anchorX
                    val dy = lastY - anchorY
                    val (nextCommitZone, thresholdHaptic) = resolveFreeDragThresholdCrossing(
                        wasInCommitZone = inCommitZone,
                        dx = dx,
                        dy = dy,
                        hostWidthPx = hostW,
                        hostHeightPx = hostH,
                    )
                    inCommitZone = nextCommitZone
                    when (thresholdHaptic) {
                        FreeDragThresholdHaptic.ENTER_COMMIT_ZONE -> {
                            latestNavigationHaptic.value.performHapticFeedback(
                                HapticFeedbackType.GestureThresholdActivate,
                            )
                        }
                        FreeDragThresholdHaptic.EXIT_COMMIT_ZONE -> {
                            latestNavigationHaptic.value.performHapticFeedback(
                                HapticFeedbackType.SegmentTick,
                            )
                        }
                        FreeDragThresholdHaptic.NONE -> Unit
                    }
                    val progress = resolveFreeDragProgress(dx, dy, hostW, hostH).coerceAtLeast(0.002f)
                    driver.update(
                        sessionId = sessionId,
                        progress = progress,
                        touchX = lastX,
                        touchY = lastY,
                        initialTouchX = anchorX,
                        initialTouchY = anchorY,
                        velocityX = 0f,
                        velocityY = 0f,
                    )
                }
                loopFinished = true
            } finally {
                stableRegion.pointerBelowPlayer = false
                stableRegion.resetPostScroll()
                if (!loopFinished) {
                    // 协程中途被取消（例如路由切换或配置变更）时必须释放驱动租约，避免锁死返回手势。
                    driver.cancel(
                        sessionId = sessionId,
                        touchX = lastX,
                        touchY = lastY,
                        initialTouchX = anchorX,
                        initialTouchY = anchorY,
                        velocityX = 0f,
                        velocityY = 0f,
                    )
                }
            }

            // 3. 松手结算：携带实时 2D 速度 (vx, vy) 交由导航弹簧提交落槽或取消回弹。
            val vel = velocityTracker.calculateVelocity()
            val vx = if (forceCancel) 0f else vel.x
            val vy = if (forceCancel) 0f else vel.y
            val dx = lastX - anchorX
            val dy = lastY - anchorY
            val progress = resolveFreeDragProgress(dx, dy, hostW, hostH)
            val shouldCommit = !forceCancel && shouldCommitFreeDragReturn(
                dx = dx,
                dy = dy,
                velocityX = vx,
                velocityY = vy,
                hostWidthPx = hostW,
                hostHeightPx = hostH,
                density = density,
            )
            if (shouldCommit) {
                val extent = resolveFreeDragReferenceExtentPx(hostW, hostH)
                val progressVelocity = freeDragDepthVelocity(dx, dy, vx, vy, extent)
                driver.commit(
                    sessionId = sessionId,
                    progress = progress.coerceAtLeast(0.002f),
                    touchX = lastX,
                    touchY = lastY,
                    initialTouchX = anchorX,
                    initialTouchY = anchorY,
                    progressVelocity = progressVelocity,
                    velocityX = vx,
                    velocityY = vy,
                )
            } else {
                driver.cancel(
                    sessionId = sessionId,
                    touchX = lastX,
                    touchY = lastY,
                    initialTouchX = anchorX,
                    initialTouchY = anchorY,
                    velocityX = vx,
                    velocityY = vy,
                )
            }
        }
    }
}
