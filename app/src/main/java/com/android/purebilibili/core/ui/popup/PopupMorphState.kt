package com.android.purebilibili.core.ui.popup

import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import com.android.purebilibili.core.store.home.GlassMotionStyle
import com.android.purebilibili.core.ui.liquidglass.popup.AnchorMorphStateMachine
import kotlin.math.abs

/**
 * 一次弹窗形变的实时状态：阶段、时钟、几何输入（窗口坐标系，像素）与共享生命周期状态机。
 * 嵌入 [AnchorMorphStateMachine] 保证任意中断、重入或宿主清理下源控件可见性都能正确恢复。
 */
@Stable
internal class PopupMorphState {
    val lifecycle = AnchorMorphStateMachine()
    val predictiveBack = AppGlassPopupBackState()
    var opening by mutableStateOf(true)
        private set
    var seconds by mutableFloatStateOf(0f)
        private set
    var hasSourceControl by mutableStateOf(false)
        private set
    var elastic = PopupElasticMotion()
        private set
    var closeStartFrame: AppGlassPopupFrame? = null
        private set
    var openStartFrame: AppGlassPopupFrame? = null
        private set
    var previousFrame: AppGlassPopupFrame? = null
        private set
    var sampleSeconds = 1f / 120f
        private set
    var interruptedClose = false
        private set
    var motionStyle = GlassMotionStyle.STANDARD
        private set
    val openDuration: Float get() = if (motionStyle == GlassMotionStyle.ELASTIC) {
        if (openStartFrame == null) ElasticPopupMotion.OpenSeconds else ElasticPopupMotion.RetargetSeconds
    } else if (openStartFrame == null) AppGlassPopupMotion.OpenSeconds else 0.25f
    val closeDuration: Float get() = if (motionStyle == GlassMotionStyle.ELASTIC && hasSourceControl) {
        ElasticPopupMotion.CloseSeconds
    } else AppGlassPopupMotion.closeDuration(hasSourceControl)
    val interactionReadySeconds: Float get() = if (motionStyle == GlassMotionStyle.ELASTIC) 0.35f else openDuration
    var closeStartSeconds = AppGlassPopupMotion.OpenSeconds
        private set
    var session by mutableIntStateOf(0)
        private set

    // 完整展示的身份独立于反向动画；关闭中重开保留测量与内容节点。
    var presentation by mutableIntStateOf(0)
        private set

    private var placedAnchor by mutableStateOf(Rect.Zero)
    private var liveControlBounds: State<Rect?>? = null

    // 在帧计算和绘制时读取滚动位置，避免每次滚动都重新定位弹窗。
    var anchor: Rect
        get() {
            if (!hasSourceControl) return placedAnchor
            return liveControlBounds?.value?.takeUnless { it.isEmpty } ?: placedAnchor
        }
        set(value) { placedAnchor = value }
    var card by mutableStateOf(Rect.Zero)
    var safeBounds by mutableStateOf(Rect.Zero)
    var settledFromRect: Rect? = null
        private set
    var settledTargetRect: Rect? = null
        private set
    var settledProgress by mutableFloatStateOf(1f)
        private set
    var settledGeneration by mutableIntStateOf(0)
        private set

    fun updateCardBounds(next: Rect, animateSettled: Boolean) {
        if (next.isEmpty) return
        val previous = card
        if (previous.isEmpty || !opening || seconds < openDuration || !animateSettled) {
            card = next
            if (!opening || seconds < openDuration || !animateSettled) {
                completeSettledMorph()
            }
            return
        }
        if (popupRectApproximatelyEquals(previous, next)) return
        val currentVisual = settledRenderedRect() ?: previous
        settledFromRect = currentVisual
        settledTargetRect = next
        settledProgress = 0f
        card = next
        settledGeneration++
    }

    fun updateSettledProgress(progress: Float, expectedGeneration: Int): Boolean {
        if (expectedGeneration != settledGeneration || !opening) return false
        settledProgress = progress.coerceIn(0f, 1f)
        if (settledProgress >= 1f) {
            settledFromRect = null
            settledTargetRect = null
        }
        return true
    }

    fun completeSettledMorph() {
        settledProgress = 1f
        settledFromRect = null
        settledTargetRect = null
    }

    fun settledRenderedRect(): Rect? {
        val from = settledFromRect ?: return null
        val target = settledTargetRect ?: return null
        if (settledProgress >= 1f) return target
        return lerpPopupRect(from, target, settledProgress)
    }

    fun envelopeCard(): Rect {
        val from = settledFromRect
        val target = settledTargetRect
        if (settledProgress >= 1f || from == null || target == null || card.isEmpty) return card
        return popupUnionBounds(card, popupUnionBounds(from, target))
    }

    private class FrameCache(
        val session: Int,
        val radius: Float,
        val density: Float,
        val result: State<AppGlassPopupFrame>,
    )

    private var frameCache: FrameCache? = null

    /** 各绘制层共享当前结果；依赖仍在读取阶段观察，不从 draw 回写组合状态。 */
    fun frame(radius: Float, density: Float): AppGlassPopupFrame {
        val cached = frameCache
        val current = if (cached != null && cached.session == session &&
            cached.radius == radius && cached.density == density
        ) cached else FrameCache(session, radius, density, derivedStateOf {
            frameAt(seconds, radius, density)
        }).also { frameCache = it }
        return current.result.value
    }

    fun advanceTo(elapsedSeconds: Float, expectedSession: Int = session): Boolean {
        // 等待下一帧期间可能已经关闭或反向；旧时钟不得推进新动画。
        if (expectedSession != session) return false
        val safeElapsed = elapsedSeconds.coerceAtLeast(0f)
        seconds = safeElapsed
        val duration = if (opening) openDuration else closeDuration
        val normalized = if (duration > 0.0001f) {
            (safeElapsed / duration).coerceIn(0f, 1f)
        } else 1f
        lifecycle.onProgress(if (opening) normalized else 1f - normalized)
        return true
    }

    fun beginOpen(
        sourceControl: Boolean,
        style: GlassMotionStyle = GlassMotionStyle.STANDARD,
        liveControlBounds: State<Rect?>? = null,
    ) {
        this.liveControlBounds = liveControlBounds
        lifecycle.requestOpen()
        predictiveBack.reset()
        motionStyle = style
        presentation++
        hasSourceControl = sourceControl
        elastic = PopupElasticMotion()
        closeStartFrame = null
        openStartFrame = null
        previousFrame = null
        interruptedClose = false
        card = Rect.Zero
        anchor = Rect.Zero
        completeSettledMorph()
        settledGeneration = 0
        opening = true
        seconds = 0f
        session++
    }

    fun detachSource() {
        hasSourceControl = false
    }

    fun closeWithParent(frame: AppGlassPopupFrame, previous: AppGlassPopupFrame) {
        lifecycle.requestClose()
        predictiveBack.reset()
        completeSettledMorph()
        hasSourceControl = false
        closeStartFrame = frame
        previousFrame = previous
        sampleSeconds = seconds.coerceIn(0.0001f, 1f / 120f)
        closeStartSeconds = seconds
        interruptedClose = true
        opening = false
        seconds = 0f
        session++
    }

    fun reopen(frame: AppGlassPopupFrame, previous: AppGlassPopupFrame) {
        lifecycle.requestOpen()
        predictiveBack.reset()
        completeSettledMorph()
        openStartFrame = frame
        previousFrame = previous
        sampleSeconds = seconds.coerceIn(0.0001f, 1f / 120f)
        elastic = PopupElasticMotion()
        opening = true
        seconds = 0f
        session++
    }

    fun beginClose(frame: AppGlassPopupFrame, previous: AppGlassPopupFrame) {
        if (opening) {
            lifecycle.requestClose()
            predictiveBack.reset()
            completeSettledMorph()
            closeStartFrame = frame
            previousFrame = previous
            sampleSeconds = seconds.coerceIn(0.0001f, 1f / 120f)
            // 手势模糊不改变回收类型；落定后的关闭仍沿用锚点、连接颈和透镜时序。
            interruptedClose = seconds < openDuration || openStartFrame != null
            closeStartSeconds = seconds
            opening = false
            seconds = 0f
            session++
        }
    }

    fun forceResetLifecycle() {
        liveControlBounds = null
        lifecycle.forceReset()
    }
}

internal fun PopupMorphState.frameAt(time: Float, radius: Float, density: Float): AppGlassPopupFrame {
    val start = openStartFrame?.takeUnless { it.rect.isEmpty }
    val close = closeStartFrame?.takeUnless { it.rect.isEmpty }
    val settledRect = if (opening && time >= openDuration && settledProgress < 1f) settledRenderedRect() else null
    val base = when {
        settledRect != null -> AppGlassPopupFrame(
            rect = settledRect,
            radius = radius.coerceIn(0f, maxOf(0f, settledRect.minDimension / 2f)),
            contentScale = 1f,
            contentAlpha = 1f,
            contentBlur = 0f,
            isSettledMorph = true,
        )
        motionStyle == GlassMotionStyle.ELASTIC && !card.isEmpty ->
            ElasticPopupMotion.frame(this, time, radius, density)
        opening && start != null -> AppGlassPopupMotion.retarget(
            time,
            openDuration,
            start,
            previousFrame ?: start,
            sampleSeconds,
            AppGlassPopupFrame(card, radius, 1f, 1f, 0f),
        )
        opening -> AppGlassPopupMotion.opening(time, card, anchor, radius, hasSourceControl, density)
        interruptedClose && close != null -> {
            val duration = AppGlassPopupMotion.closeDuration(hasSourceControl)
            val target = AppGlassPopupMotion.closing(
                duration,
                closeStartSeconds,
                card,
                anchor,
                radius,
                hasSourceControl,
                density,
                close,
                returnToControl = hasSourceControl,
            )
            AppGlassPopupMotion.retarget(time, duration, close, previousFrame ?: close, sampleSeconds, target)
        }
        else -> AppGlassPopupMotion.closing(
            time,
            closeStartSeconds,
            card,
            anchor,
            radius,
            hasSourceControl,
            density,
            close,
            returnToControl = hasSourceControl,
        )
    }
    val valid = base.copy(radius = base.radius.coerceIn(0f, maxOf(0f, base.rect.minDimension / 2f)))
    val frame = if (opening) fitPopupElasticFrame(
        elastic.frame(valid, density, popupDragBlend(time, openDuration)),
        safeBounds,
    ) else valid
    return popupPredictiveBackFrame(frame, predictiveBack.progress, density, anchor, hasSourceControl)
}

internal fun popupRectApproximatelyEquals(a: Rect, b: Rect, tolerancePx: Float = 1f): Boolean =
    abs(a.left - b.left) <= tolerancePx &&
        abs(a.top - b.top) <= tolerancePx &&
        abs(a.right - b.right) <= tolerancePx &&
        abs(a.bottom - b.bottom) <= tolerancePx

internal fun lerpPopupRect(from: Rect, to: Rect, fraction: Float): Rect = Rect(
    left = from.left + (to.left - from.left) * fraction,
    top = from.top + (to.top - from.top) * fraction,
    right = from.right + (to.right - from.right) * fraction,
    bottom = from.bottom + (to.bottom - from.bottom) * fraction,
)
