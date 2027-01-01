package com.android.purebilibili.core.ui.animation

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.PointF
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.Window
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.android.purebilibili.core.store.CardRemovalDissolveMode
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.animation.gl.THANOS_QUICK_TIME_SCALE
import com.android.purebilibili.core.ui.animation.gl.THANOS_TIME_SCALE
import com.android.purebilibili.core.ui.animation.gl.ThanosEffectView
import com.android.purebilibili.core.ui.animation.gl.isThanosEffectSupported
import com.android.purebilibili.core.ui.motion.AppMotionEasing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

// ==================== iOS 风格抖动效果系统 ====================

object DissolveAnimationManager {
    private val _activeCardIds = mutableStateOf<Set<String>>(emptySet())
    val activeCardIds: State<Set<String>> = _activeCardIds

    private val _isAnyCardDissolving = mutableStateOf(false)
    val isAnyCardDissolving: State<Boolean> = _isAnyCardDissolving

    private val _dissolvingCardId = mutableStateOf<String?>(null)
    val dissolvingCardId: State<String?> = _dissolvingCardId

    fun startDissolving(cardId: String) {
        if (cardId.isEmpty()) return
        val next = _activeCardIds.value + cardId
        _activeCardIds.value = next
        _dissolvingCardId.value = cardId
        _isAnyCardDissolving.value = next.isNotEmpty()
    }

    fun stopDissolving(cardId: String) {
        if (cardId.isEmpty()) return
        val next = _activeCardIds.value - cardId
        _activeCardIds.value = next
        _dissolvingCardId.value = next.lastOrNull()
        _isAnyCardDissolving.value = next.isNotEmpty()
    }

    fun stopDissolving() {
        _activeCardIds.value = emptySet()
        _dissolvingCardId.value = null
        _isAnyCardDissolving.value = false
    }
}

enum class DissolveAnimationPreset {
    CLASSIC,
    TELEGRAM_FAST,
    QUICK_PARTICLES,
}

internal val CardRemovalDissolveMode.animationPreset: DissolveAnimationPreset
    get() = if (this == CardRemovalDissolveMode.QUICK) {
        DissolveAnimationPreset.QUICK_PARTICLES
    } else {
        DissolveAnimationPreset.TELEGRAM_FAST
    }

internal fun shouldWrapWithDissolveAnimation(isDissolving: Boolean): Boolean {
    return isDissolving
}

internal fun shouldJiggleOnDissolve(
    enabled: Boolean,
    isAnyCardDissolving: Boolean,
    dissolvingCardId: String?,
    cardId: String,
    isCurrentCardDissolving: Boolean
): Boolean {
    if (!enabled || isCurrentCardDissolving) return false
    return isAnyCardDissolving && dissolvingCardId != cardId
}

internal fun shouldJiggleOnDissolve(
    enabled: Boolean,
    activeDissolvingCardIds: Set<String>,
    cardId: String,
    isCurrentCardDissolving: Boolean,
): Boolean {
    if (!enabled || isCurrentCardDissolving) return false
    return activeDissolvingCardIds.any { it != cardId }
}

internal fun shouldPublishGlobalDissolveState(
    publishGlobalState: Boolean
): Boolean {
    return publishGlobalState
}

internal fun shouldCreateDissolveBitmap(
    width: Int,
    height: Int
): Boolean {
    return width > 0 && height > 0
}

internal fun shouldDispatchDissolveCompletion(
    hasCompletedCurrentDissolve: Boolean
): Boolean {
    return !hasCompletedCurrentDissolve
}

@Composable
fun Modifier.jiggleOnDissolve(
    cardId: String,
    enabled: Boolean = true,
    isCurrentCardDissolving: Boolean = false
): Modifier {
    // 🚀 [性能优化] 提前检查是否需要抖动，避免不必要的状态读取和动画创建
    if (!enabled) return this
    val animationGate = com.android.purebilibili.core.ui.rememberDecorativeAnimationGate()
    val observedModifier = this.then(animationGate.modifier)

    val activeDissolvingIds by DissolveAnimationManager.activeCardIds
    val shouldJiggle = shouldJiggleOnDissolve(
        enabled = enabled,
        activeDissolvingCardIds = activeDissolvingIds,
        cardId = cardId,
        isCurrentCardDissolving = isCurrentCardDissolving,
    )

    // 🚀 [关键优化] 不抖动时直接返回，不创建任何动画对象
    if (!shouldJiggle || !animationGate.active) return observedModifier

    val infiniteTransition = rememberInfiniteTransition(label = "jiggle")

    val rotation = infiniteTransition.animateFloat(
        initialValue = -1.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(80, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "jiggleRotation"
    )

    val offsetX = infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(60, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "jiggleOffset"
    )

    return observedModifier.graphicsLayer {
        rotationZ = rotation.value
        translationX = offsetX.value
    }
}

// ==================== Particle dissolve effect ====================

internal fun shouldRunCardDissolveEffect(
    isDissolving: Boolean,
    entryVisible: Boolean,
    visualWorkActive: Boolean,
    reduceMotion: Boolean = false,
): Boolean = isDissolving && entryVisible && visualWorkActive && !reduceMotion

/**
 * 弹窗/底部表单（如首页「不感兴趣」原因面板、删除确认框）在点击确认并关闭的当帧，
 * 宿主 Activity 窗口尚未立刻拿回 windowFocus，此时视觉工作门控会短暂为 false。
 * 只要宿主页面仍可见、处于 RESUMED 且未开启系统减弱动效，就应等待弹窗收起后再挂粒子层，
 * 而不是当帧直接跳过动画完成移除。
 */
internal fun shouldAwaitCardDissolveVisualWork(
    isDissolving: Boolean,
    entryVisible: Boolean,
    resumed: Boolean,
    visualWorkActive: Boolean,
    reduceMotion: Boolean = false,
): Boolean = isDissolving && entryVisible && resumed && !reduceMotion && !visualWorkActive

@Composable
fun DissolvableVideoCard(
    isDissolving: Boolean,
    onDissolveComplete: () -> Unit,
    modifier: Modifier = Modifier,
    cardId: String = "",
    preset: DissolveAnimationPreset = DissolveAnimationPreset.CLASSIC,
    collapseAfterDissolve: Boolean = true,
    publishGlobalDissolveState: Boolean = true,
    keepInvisibleAfterDissolve: Boolean = false,
    reflowDuringFinalTail: Boolean = false,
    onReflowStarted: () -> Unit = {},
    /** true 时粒子自右向左消失，用于关闭按钮位于右侧的悬浮胶囊。 */
    reverseSweep: Boolean = false,
    originInWindow: () -> PointF? = { null },
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val hostView = LocalView.current
    val completionHandler = remember { Handler(Looper.getMainLooper()) }
    val contentLayer = rememberGraphicsLayer()
    var cardSize by remember(cardId) { mutableStateOf(IntSize.Zero) }
    var cardWindowBounds by remember(cardId) { mutableStateOf<RectF?>(null) }
    var hasRecordedContent by remember(cardId) { mutableStateOf(false) }
    var shouldCollapse by remember(cardId) { mutableStateOf(false) }
    var keepContentHidden by remember(cardId) { mutableStateOf(false) }
    var hasCompletedCurrentDissolve by remember(cardId) { mutableStateOf(false) }
    var effectView by remember(cardId) { mutableStateOf<ThanosEffectView?>(null) }
    val latestOnComplete by rememberUpdatedState(onDissolveComplete)
    val latestOnReflowStarted by rememberUpdatedState(onReflowStarted)
    val latestIsDissolving by rememberUpdatedState(isDissolving)
    val publishGlobalState = shouldPublishGlobalDissolveState(publishGlobalDissolveState)
    val navEntryVisible = top.yukonga.miuix.kmp.nav.core.LocalNavEntryContentVisible.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val hostResumed = lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
    val visualWorkActive = com.android.purebilibili.core.ui.rememberVisualWorkActive()
    val latestVisualWorkActive by rememberUpdatedState(visualWorkActive)
    val reduceMotion = LocalSystemReduceMotion.current
    val canRunDissolveEffect = shouldRunCardDissolveEffect(
        isDissolving = isDissolving,
        entryVisible = navEntryVisible,
        visualWorkActive = visualWorkActive,
        reduceMotion = reduceMotion,
    )
    val canHostDissolveEffect = canRunDissolveEffect || shouldAwaitCardDissolveVisualWork(
        isDissolving = isDissolving,
        entryVisible = navEntryVisible,
        resumed = hostResumed,
        visualWorkActive = visualWorkActive,
        reduceMotion = reduceMotion,
    )

    fun dispatchCompletionOnce() {
        if (!shouldDispatchDissolveCompletion(hasCompletedCurrentDissolve)) return
        hasCompletedCurrentDissolve = true
        if (publishGlobalState && cardId.isNotEmpty()) {
            DissolveAnimationManager.stopDissolving(cardId)
        }
        latestOnComplete()
    }

    fun beginCollapse() {
        if (hasCompletedCurrentDissolve || shouldCollapse) return
        keepContentHidden = true
        shouldCollapse = true
        latestOnReflowStarted()
    }

    fun finishEffect() {
        effectView?.dispose()
        effectView = null
        if (hasCompletedCurrentDissolve || shouldCollapse) return
        if (collapseAfterDissolve) {
            beginCollapse()
        } else {
            keepContentHidden = keepInvisibleAfterDissolve
            dispatchCompletionOnce()
        }
    }

    val collapseSpec: AnimationSpec<Float> = remember(preset, reflowDuringFinalTail) {
        when (preset) {
            DissolveAnimationPreset.CLASSIC -> spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessHigh
            )
            DissolveAnimationPreset.TELEGRAM_FAST,
            DissolveAnimationPreset.QUICK_PARTICLES -> if (reflowDuringFinalTail) {
                tween(240, easing = AppMotionEasing.M1Decelerate)
            } else {
                tween(135, easing = AppMotionEasing.M1Standard)
            }
        }
    }
    val heightMultiplier = animateFloatAsState(
        targetValue = if (shouldCollapse) 0f else 1f,
        animationSpec = collapseSpec,
        label = "heightCollapse",
        finishedListener = {
            if (shouldCollapse && collapseAfterDissolve) dispatchCompletionOnce()
        }
    )

    LaunchedEffect(isDissolving, cardId) {
        if (!isDissolving) {
            effectView?.dispose()
            effectView = null
            if (publishGlobalState && cardId.isNotEmpty()) {
                DissolveAnimationManager.stopDissolving(cardId)
            }
            shouldCollapse = false
            keepContentHidden = false
            hasCompletedCurrentDissolve = false
        }
    }

    LaunchedEffect(isDissolving, cardId, canHostDissolveEffect) {
        if (!isDissolving || hasCompletedCurrentDissolve) {
            return@LaunchedEffect
        }
        if (!canHostDissolveEffect) {
            // 页面已被上层路由覆盖、退后台或开启系统减弱动效时，
            // 禁止挂载粒子层，直接完成收口，避免错位重播或违反无障碍设置。
            effectView?.dispose()
            effectView = null
            keepContentHidden = keepInvisibleAfterDissolve
            dispatchCompletionOnce()
            return@LaunchedEffect
        }
        val visualReady = if (latestVisualWorkActive) {
            true
        } else {
            withTimeoutOrNull(1_000L) {
                snapshotFlow { latestVisualWorkActive }.first { it }
            } == true
        }
        if (!visualReady) {
            effectView?.dispose()
            effectView = null
            keepContentHidden = keepInvisibleAfterDissolve
            dispatchCompletionOnce()
            return@LaunchedEffect
        }
        val window = findHostWindow(hostView, context)
        if (window == null || !isThanosEffectSupported(context)) {
            finishEffect()
            return@LaunchedEffect
        }
        val ready = withTimeoutOrNull(500L) {
            snapshotFlow { hasRecordedContent && cardWindowBounds != null }
                .first { it }
        }
        if (ready != true) {
            finishEffect()
            return@LaunchedEffect
        }
        // Capture the actual card subtree, including its transparent corners, without
        // the window background or action sheet. This replaces upstream View.draw(Canvas).
        val bitmap: Bitmap? = try {
            val rawBitmap = withTimeoutOrNull(500L) {
                contentLayer.toImageBitmap().asAndroidBitmap()
            }
            if (rawBitmap != null) {
                try {
                    rawBitmap.copy(Bitmap.Config.ARGB_8888, false)
                } finally {
                    if (!rawBitmap.isRecycled) rawBitmap.recycle()
                }
            } else {
                null
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: RuntimeException) {
            android.util.Log.w("ThanosEffect", "Cannot capture video card", error)
            null
        }
        val bounds = cardWindowBounds
        if (bitmap == null || bounds == null) {
            bitmap?.recycle()
            finishEffect()
            return@LaunchedEffect
        }
        effectView = ThanosEffectView.attach(
            window = window,
            bitmap = bitmap,
            windowBounds = bounds,
            onFirstFrame = {
                keepContentHidden = true
                if (publishGlobalState && cardId.isNotEmpty()) {
                    DissolveAnimationManager.startDissolving(cardId)
                }
            },
            onComplete = { finishEffect() },
            onFinalTail = {
                if (reflowDuringFinalTail && collapseAfterDissolve) beginCollapse()
            },
            sweepReversed = reverseSweep,
            originInWindow = originInWindow(),
            // 快速档压缩整条时间线，保持扫描、淡出与结束回调的相对顺序。
            timeScale = if (preset == DissolveAnimationPreset.QUICK_PARTICLES) {
                THANOS_QUICK_TIME_SCALE
            } else {
                THANOS_TIME_SCALE
            },
        )
        if (effectView == null) {
            if (!bitmap.isRecycled) bitmap.recycle()
            finishEffect()
            return@LaunchedEffect
        }
        // Covers missing SurfaceTexture callbacks/device failures without a stuck removal.
        // Normal upstream lifetime is (1.5 + 0.9) / 1.15, about 2.09 seconds.
        delay(5000L)
        if (!hasCompletedCurrentDissolve && !shouldCollapse) finishEffect()
    }

    DisposableEffect(cardId) {
        onDispose {
            effectView?.dispose()
            effectView = null
            if (publishGlobalState && cardId.isNotEmpty()) {
                DissolveAnimationManager.stopDissolving(cardId)
            }
            // Lazy layouts dispose offscreen items during measurement. Mutating their
            // item provider here invalidates the grid's in-flight index/Lookahead data.
            // A queued callback also survives cancellation of this item's effect scope.
            if (latestIsDissolving) {
                completionHandler.post { dispatchCompletionOnce() }
            }
        }
    }

    Box(
        modifier = modifier
            .onSizeChanged { if (!shouldCollapse) cardSize = it }
            .onGloballyPositioned { coordinates ->
                val position = coordinates.positionInWindow()
                cardWindowBounds = RectF(
                    position.x, position.y,
                    position.x + coordinates.size.width,
                    position.y + coordinates.size.height,
                )
            }
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                val height = if (shouldCollapse) {
                    (cardSize.height * heightMultiplier.value).roundToInt().coerceAtLeast(0)
                } else {
                    placeable.height
                }
                layout(placeable.width, height) { placeable.placeRelative(0, 0) }
            }
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer { alpha = if (keepContentHidden) 0f else 1f }
                .drawWithContent {
                    contentLayer.record { this@drawWithContent.drawContent() }
                    drawLayer(contentLayer)
                    if (!hasRecordedContent && shouldCreateDissolveBitmap(size.width.toInt(), size.height.toInt())) {
                        hasRecordedContent = true
                    }
                }
        ) { content() }
    }
}

@Composable
fun MaybeDissolvableVideoCard(
    isDissolving: Boolean,
    onDissolveComplete: () -> Unit,
    modifier: Modifier = Modifier,
    cardId: String = "",
    preset: DissolveAnimationPreset = DissolveAnimationPreset.CLASSIC,
    collapseAfterDissolve: Boolean = true,
    publishGlobalDissolveState: Boolean = true,
    keepInvisibleAfterDissolve: Boolean = false,
    reflowDuringFinalTail: Boolean = false,
    onReflowStarted: () -> Unit = {},
    reverseSweep: Boolean = false,
    originInWindow: () -> PointF? = { null },
    preserveContentLayerWhenIdle: Boolean = false,
    propagateMinConstraints: Boolean = false,
    content: @Composable () -> Unit
) {
    // Preserve child composition state (loaded images, remember states) when toggling
    // between the zero-overhead idle shell and the active dissolve wrapper.
    val latestContent = rememberUpdatedState(content)
    val movableContent = remember {
        movableContentOf { latestContent.value() }
    }
    if (shouldWrapWithDissolveAnimation(isDissolving)) {
        DissolvableVideoCard(
            isDissolving = true,
            onDissolveComplete = onDissolveComplete,
            modifier = modifier,
            cardId = cardId,
            preset = preset,
            collapseAfterDissolve = collapseAfterDissolve,
            publishGlobalDissolveState = publishGlobalDissolveState,
            keepInvisibleAfterDissolve = keepInvisibleAfterDissolve,
            reflowDuringFinalTail = reflowDuringFinalTail,
            onReflowStarted = onReflowStarted,
            reverseSweep = reverseSweep,
            originInWindow = originInWindow,
        ) {
            movableContent()
        }
    } else {
        Box(modifier = modifier, propagateMinConstraints = propagateMinConstraints) {
            if (preserveContentLayerWhenIdle) {
                // SharedBounds records its source relative to the card's existing graphics layer.
                // Keep the same idle hierarchy as DissolvableVideoCard for transition-enabled
                // cards, without restoring its per-frame size/window coordinate tracking.
                Box(modifier = Modifier.alpha(1f), propagateMinConstraints = propagateMinConstraints) {
                    movableContent()
                }
            } else {
                movableContent()
            }
        }
    }
}

private fun findHostWindow(view: View, context: Context): Window? {
    var current: Any? = view
    while (current != null) {
        if (current is DialogWindowProvider) return current.window
        current = (current as? View)?.parent
    }
    return findWindow(context)
}

private fun findWindow(context: Context): Window? {
    var ctx = context
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx.window
        ctx = ctx.baseContext
    }
    return null
}
