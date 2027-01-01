@file:OptIn(ExperimentalSharedTransitionApi::class, ExperimentalTransitionApi::class)

package com.android.purebilibili.navigation3

import com.android.purebilibili.core.ui.liquidglass.primitives.scaledGlassOutline
import android.util.Log
import android.view.animation.AnimationUtils
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.SharedTransitionScope.ResizeMode.Companion.RemeasureToBounds
import androidx.compose.animation.SharedTransitionScope.ResizeMode.Companion.scaleToBounds
import androidx.compose.animation.core.ExperimentalTransitionApi
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.createChildTransition
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.AbsoluteRoundedCornerShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp as lerpRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.android.purebilibili.BuildConfig
import com.android.purebilibili.core.ui.adaptive.MotionTier
import com.android.purebilibili.core.ui.transition.CardMotionTiming
import com.android.purebilibili.core.ui.transition.NavigationLandingAxis
import com.android.purebilibili.core.ui.transition.NavigationReturnLandingImpulse
import com.android.purebilibili.core.ui.transition.resolveNavigationLandingDominantAxis
import com.android.purebilibili.core.ui.transition.VideoCardMorphPhysics
import com.android.purebilibili.core.ui.transition.VideoCardMorphSpringSet
import com.android.purebilibili.core.ui.transition.VideoCardMorphSprings
import com.android.purebilibili.core.ui.transition.VideoCardSharedIdentity
import com.android.purebilibili.core.ui.transition.VideoCardSourceLayout
import com.android.purebilibili.core.ui.transition.VideoHeroMotionSpec
import com.android.purebilibili.core.ui.transition.cardMotionInnerScale
import com.android.purebilibili.core.ui.transition.navigationBlurBlend
import com.android.purebilibili.core.ui.transition.resolveQuantizedNavigationBlurBlendFrame
import com.android.purebilibili.core.ui.transition.resolveNavigationLandingDominantAxis
import com.android.purebilibili.navigation3.predictiveback.resolveVideoHeroNavMotion
import com.android.purebilibili.feature.settings.LocalSettingsContainerSharedScope
import com.android.purebilibili.feature.settings.SettingsSharedContainerOrigin
import com.android.purebilibili.feature.settings.SharedContainerChromeOcclusionBounds
import com.android.purebilibili.feature.settings.resolveSourceBiasedDepthPivot
import kotlinx.coroutines.flow.collect
import top.yukonga.miuix.kmp.nav.runtime.NavChange
import top.yukonga.miuix.kmp.nav.transition.NavGesture
import top.yukonga.miuix.kmp.nav.transition.NavMotion
import top.yukonga.miuix.kmp.nav.transition.NavRole
import top.yukonga.miuix.kmp.nav.transition.NavSettlePhase
import top.yukonga.miuix.kmp.nav.transition.NavSettleSpec
import top.yukonga.miuix.kmp.nav.transition.NavSwipeEdge
import top.yukonga.miuix.kmp.nav.transition.NavTransition
import top.yukonga.miuix.kmp.nav.transition.NavTransitionScope
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh

private const val SETTINGS_SHARED_DRAW_TAG = "SettingsSharedDraw"
private const val SHARED_CONTAINER_BACKGROUND_ZOOM = 0.10f

/** 按窗口宽度档位收敛父页景深放大倍率：手机维持 1.10x，平板/宽屏柔和收窄防止视野眩晕。 */
internal fun resolveSharedContainerBackgroundZoom(
    layoutWidthPx: Int,
    density: Float,
): Float {
    if (layoutWidthPx <= 0 || !density.isFinite() || density <= 0f) return SHARED_CONTAINER_BACKGROUND_ZOOM
    val widthDp = layoutWidthPx / density
    return when {
        widthDp >= 840f -> 0.045f
        widthDp >= 600f -> 0.065f
        else -> SHARED_CONTAINER_BACKGROUND_ZOOM
    }
}

internal fun resolveSharedContainerBackgroundContentScale(
    covered: Float,
    zoom: Float,
    freeDragPreview: Boolean,
    reducedMotion: Boolean,
): Float {
    if (reducedMotion) return 1f
    val safeCovered = if (covered.isFinite()) covered.coerceIn(0f, 1f) else 0f
    val safeZoom = if (zoom.isFinite()) zoom.coerceAtLeast(0f) else 0f
    val progress = if (freeDragPreview) {
        freeDragBlurProgress(safeCovered)
    } else {
        safeCovered
    }
    return 1f + safeZoom * progress
}

private const val SHARED_CONTAINER_VISIBLE_START = 0.001f
private const val SHARED_CONTAINER_FULLY_OPEN = 0.999f
private const val RETURN_OVERLAY_START = 0.48f
private const val VIDEO_COVER_RETURN_START = 0.52f
private const val VIDEO_COVER_RETURN_END = 0.24f
// 详情横排推荐在封面开始收向左侧后交接实况，文字进场前封面已完全不透明。
private const val RELATED_LIVE_COVER_START = 0.38f
private const val RELATED_LIVE_COVER_END = 0.18f
// 实况 TextureView 已出首帧时延后静帧封面与详情让位，保留 74% 以上返回行程的实时播放画面。
private const val VIDEO_LIVE_TEXTURE_COVER_RETURN_START = 0.26f
private const val VIDEO_LIVE_TEXTURE_COVER_RETURN_END = 0.08f
private const val VIDEO_LIVE_TEXTURE_CONTENT_YIELD_START = 0.24f
private const val VIDEO_LIVE_TEXTURE_CONTENT_YIELD_END = 0.06f
// 提交返回在 open <= 0.025（距槽位约 1-2 帧）原子同步执行：飞行壳退场 + 真卡显形 + 落位果冻弹簧启动，
// 避免旧 0.08 阈值在飞行壳遮挡下空转弹簧导致落位停顿后突然弹跳。
internal const val SHARED_CONTAINER_LANDING_TRIGGER_OPEN = 0.025f

/**
 * 仅在提交返回逼近槽位（open <= 0.08）且来源仍可见时一次性发布落位冲量；
 * 展开阶段、跟手拖动中和取消手势严禁触发落位与邻项波纹。
 */
internal fun shouldDispatchSharedContainerLandingImpulse(
    openFraction: Float,
    hasOpened: Boolean,
    isRemoving: Boolean,
    settlePhase: NavSettlePhase?,
    gestureActive: Boolean,
    sourceAvailable: Boolean,
    alreadyDispatched: Boolean,
): Boolean {
    if (alreadyDispatched || !sourceAvailable) return false
    if (settlePhase == NavSettlePhase.Cancel) return false
    val committedReturn = settlePhase == NavSettlePhase.Commit || (isRemoving && !gestureActive)
    if (!committedReturn) return false
    if (!hasOpened && !isRemoving) return false
    return openFraction <= SHARED_CONTAINER_LANDING_TRIGGER_OPEN
}

/** 自动导航单段平滑落位；手势松手由临界阻尼单弹簧承接初速度平滑入槽，不越界过冲也不补二次回弹。 */
internal fun sharedCardMotion(timing: CardMotionTiming, returning: Boolean): NavMotion = NavMotion(
    programmatic = if (returning) NavSettleSpec.Tween(timing.returnMs, timing.exit)
        else NavSettleSpec.Tween(timing.enterMs, timing.enter),
    commit = NavSettleSpec.Spring(
        dampingRatio = timing.commitDamping,
        stiffness = timing.commitStiffness,
        clampOvershoot = true,
        visibilityThreshold = 0.002f,
    ),
    cancel = NavSettleSpec.Spring(dampingRatio = 1f, stiffness = 520f, visibilityThreshold = 0.002f),
)

/** 导航层保留手势和背景模糊，条目与页面的边界由 Compose 共享转场绘制。 */
internal class SettingsSharedContainerTransition(
    val origin: SettingsSharedContainerOrigin,
    // 目的地在返回栈中的深度；多级同时返回时用它给共享叠层排序，
    // 离场 entry 保留创建时的转场实例，深度也随之冻结。
    val destinationZIndex: Float = 0f,
    private val pageColor: () -> Color,
    private val realtimeBlurEnabled: Boolean,
    private val blurMotionTier: () -> MotionTier,
    val navigationControlFallback: Boolean = false,
    val scaleDestinationToWidth: Boolean = true,
    val cardTiming: CardMotionTiming? = null,
    val videoHeroMotionSpec: VideoHeroMotionSpec? = null,
    private val freeDragPreview: Boolean = false,
    private val returning: () -> Boolean = { false },
) : NavTransition {
    override val preparesEnterFrame = true
    override val handlesOwnClipping = true

    internal val morphSprings: VideoCardMorphSpringSet? =
        if (videoHeroMotionSpec != null && !videoHeroMotionSpec.reducedMotion) {
            VideoCardMorphSprings.forHeroMotionSpec(videoHeroMotionSpec)
        } else null

    private val timing = cardTiming?.takeIf { navigationControlFallback || it.hasCustomTiming }
    private val enterMotion = if (videoHeroMotionSpec != null) {
        resolveVideoHeroNavMotion(videoHeroMotionSpec, returning = false)
    } else timing?.let { sharedCardMotion(it, false) } ?: run {
        val settle = NavSettleSpec.Spring(stiffness = 500f, visibilityThreshold = 0.0005f)
        NavMotion(
            programmatic = settle,
            commit = settle,
            cancel = NavSettleSpec.Spring(stiffness = 700f, visibilityThreshold = 0.0005f),
        )
    }
    private val returnMotion = if (videoHeroMotionSpec != null) {
        resolveVideoHeroNavMotion(videoHeroMotionSpec, returning = true)
    } else timing?.let { sharedCardMotion(it, true) }
    // 手指只驱动部分背景深度，保留封面交接与落槽的完整区间。
    private fun NavMotion.withPreview() = if (freeDragPreview) {
        NavMotion(
            commit = if (cardTiming?.hasCustomTiming == true) commit else NavSettleSpec.Tween(
                durationMillis = FREE_DRAG_RETURN_MS,
                easing = androidx.compose.animation.core.CubicBezierEasing(0.28f, 0.33f, 0.48f, 1f),
            ),
            cancel = cancel,
            programmatic = programmatic,
            previewFraction = FREE_DRAG_PREVIEW_FRACTION,
        )
    } else this

    private val standardEntry = enterMotion
    private val standardExit = returnMotion
    private val freeDragEntry = enterMotion.withPreview()
    private val freeDragExit = returnMotion?.withPreview()
    internal var freeDragMotionActive by mutableStateOf(false)
    override val motion: NavMotion
        get() {
            val useFreeDragMotion = freeDragPreview && freeDragMotionActive
            val activeEntry = if (useFreeDragMotion) freeDragEntry else standardEntry
            val activeExit = if (useFreeDragMotion) freeDragExit else standardExit
            return if (activeExit != null && returning()) activeExit else activeEntry
        }

    override fun scrimFraction(scope: NavTransitionScope): Float = 0f

    override fun Modifier.transformEntry(scope: NavTransitionScope): Modifier =
        navigationBlurBlend(
            freezeOpaqueSource = true,
            freezeSourceDuringSession = true,
            frameProvider = {
                val covered = if (scope.relativeDepth.isFinite()) scope.relativeDepth.coerceIn(0f, 1f) else 0f
                val tier = blurMotionTier()
                val lightBackground = pageColor().luminance() > 0.5f
                val density = scope.density.density
                val rhythm = cardTiming?.config?.blurRhythm
                val preview = freeDragPreview && (
                    scope.gesture?.freeDrag == true ||
                        origin.sharedBounds?.freeDragHidesSourceCard(scope) == true
                    )
                val blurProgress = if (realtimeBlurEnabled && tier != MotionTier.Reduced) {
                    val depth = containerEffectProgress(covered, rhythm?.effectsResponseScale ?: 1f)
                    if (preview) {
                        containerEffectProgress(freeDragBlurProgress(covered), rhythm?.effectsResponseScale ?: 1f)
                    } else resolveSettingsContainerBlurProgress(depth)
                } else 0f
                val zoom = resolveSharedContainerBackgroundZoom(scope.layoutSize.width, density)
                val contentScale = resolveSharedContainerBackgroundContentScale(
                    covered = covered,
                    zoom = zoom,
                    freeDragPreview = preview,
                    reducedMotion = tier == MotionTier.Reduced,
                )
                val pivotFraction = if (tier != MotionTier.Reduced) {
                    resolveSourceBiasedDepthPivot(origin.capturedRectInHost, scope.layoutSize)
                } else {
                    Offset(0.5f, 0.5f)
                }
                val maxScrimAlpha = when {
                    tier == MotionTier.Reduced -> if (lightBackground) 0.08f else 0.14f
                    navigationControlFallback -> if (lightBackground) 0.22f else 0.42f
                    else -> if (lightBackground) 0.18f else 0.34f
                }
                resolveQuantizedNavigationBlurBlendFrame(
                    progress = blurProgress,
                    density = density,
                    motionTier = tier,
                    isLightBackground = lightBackground,
                    radiusScale = rhythm?.blurRadiusScale ?: 1f,
                    fineRadiusSteps = preview,
                    contentScale = contentScale,
                    scrimAlpha = maxScrimAlpha * containerEffectProgress(
                        if (preview) smoothstep(0f, 1f - FREE_DRAG_PREVIEW_FRACTION, covered) else covered,
                        rhythm?.maskResponseScale ?: 1f,
                    ),
                    pivotFraction = pivotFraction,
                )
            },
            isSettledCoveredProvider = {
                // 仅在无手势且完全被前景遮挡静置时释放离屏模糊层，拖动过程绝不中途销毁重建。
                !scope.isRunning && scope.relativeDepth.isFinite() && scope.relativeDepth >= 1f
            },
            keepSessionAliveProvider = {
                scope.isGestureActive || scope.isRunning
            },
        )
}

@Composable
internal fun SettingsSharedTransitionLayout(
    @Suppress("UNUSED_PARAMETER") enabled: Boolean,
    content: @Composable () -> Unit,
) {
    // 全部共享容器（视频卡、控件入口、设置行）已统一至确定性图层几何，不再需要包裹整棵应用树的
    // 根级 SharedTransitionLayout / LookaheadScope，避免首页滚动与详情布局重复跑 Lookahead 通道。
    content()
}

internal data class DeterministicSharedContainerGeometry(
    val outerScaleX: Float,
    val outerScaleY: Float,
    val translationX: Float,
    val translationY: Float,
    val innerScaleX: Float,
    val innerScaleY: Float,
    val innerTransformOrigin: TransformOrigin,
)

internal data class DeterministicSharedContainerAlpha(
    val containerAlpha: Float,
    val contentAlpha: Float,
    val sourceOverlayAlpha: Float,
    val sourceCardHidden: Boolean,
    val useSourceSnapshot: Boolean = true,
)

private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
    val u = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return u * u * (3f - 2f * u)
}

private val DETACHED_FLOATING_CORNER_FLOOR_DP = 18.dp

/**
 * 组内中间条目或平铺行静止时圆角为 0（贴合邻项），离组浮起后迅速圆化到悬浮卡片圆角，
 * 避免展开/返回中段出现生硬的 90° 直角矩形浮在模糊背景上。
 */
internal fun resolveDetachedContainerCornerRadiusPx(
    sourcePx: Float,
    destinationPx: Float,
    open: Float,
    floatingFloorPx: Float,
): Float {
    val t = if (open.isFinite()) open.coerceIn(0f, 1f) else 0f
    val safeSource = sourcePx.coerceAtLeast(0f)
    val safeDest = destinationPx.coerceAtLeast(0f)
    if (safeSource > 0.5f) {
        return safeSource + (safeDest - safeSource) * t
    }
    val targetFloor = minOf(floatingFloorPx.coerceAtLeast(0f), safeDest)
    val liftRound = targetFloor * smoothstep(0f, 0.14f, t)
    val linear = safeDest * t
    return maxOf(liftRound, linear)
}

/**
 * 确定性容器的四角半径插值：
 * - 有物理圆角的窗口（含分屏贴边单侧 0px）严格沿用 [resolveDetachedContainerCornerRadiusPx]；
 * - 整窗四角均为直角（如直角屏或 API < 31 未上报圆角）时，中段保持柔和悬浮圆角包络，两端准确回落至来源圆角与 0px。
 */
internal fun resolveSharedContainerCornerRadiusPx(
    sourcePx: Float,
    destinationPx: Float,
    open: Float,
    floatingFloorPx: Float,
    windowHasNoCorners: Boolean,
    freeDragActive: Boolean = false,
    freeDragCommitting: Boolean = false,
): Float {
    val t = if (open.isFinite()) open.coerceIn(0f, 1f) else 0f
    if (freeDragActive) {
        // 自由跟手拖拽悬浮态：悬浮中保持柔和圆角下限；
        // 直角屏/分屏起手极初段（t > 0.92）从 0 平滑圆化，Commit 落槽末段（t < 0.28）平滑收敛回真实来源圆角。
        val safeSource = sourcePx.coerceAtLeast(0f)
        val safeDest = destinationPx.coerceAtLeast(0f)
        val floor = floatingFloorPx.coerceAtLeast(0f)
        val floatingSource = maxOf(safeSource, floor)
        val effectiveSource = if (freeDragCommitting) {
            safeSource + (floatingSource - safeSource) * smoothstep(0f, 0.28f, t)
        } else {
            floatingSource
        }
        val effectiveDest = if (windowHasNoCorners) {
            if (freeDragCommitting) floor else floor * (1f - smoothstep(0.92f, 1f, t))
        } else {
            maxOf(safeDest, floor)
        }
        return effectiveSource + (effectiveDest - effectiveSource) * t
    }
    if (!windowHasNoCorners) {
        return resolveDetachedContainerCornerRadiusPx(sourcePx, destinationPx, t, floatingFloorPx)
    }
    val safeSource = sourcePx.coerceAtLeast(0f)
    if (t <= 0f) return safeSource
    if (t >= 1f) return 0f
    val linear = safeSource * (1f - t)
    val midArcTarget = maxOf(safeSource, floatingFloorPx.coerceAtLeast(0f) * 0.78f)
    val midArc = midArcTarget * smoothstep(0f, 0.14f, t) * (1f - smoothstep(0.76f, 1f, t))
    return maxOf(linear, midArc)
}

private const val SHARED_CONTAINER_LANDING_HANDOFF_OPEN = 0.008f

/**
 * 确定性共享容器返回落槽交接判定：
 * 紧贴源卡解除隐藏阈值（0.001f）派发，避免在源卡仍隐藏期间提前空跑前半段下压动画。
 */
internal fun shouldDispatchSharedContainerReturnLanding(
    returning: Boolean,
    committedReturn: Boolean,
    hasValidSource: Boolean,
    landingDispatched: Boolean,
    openFraction: Float,
    reducedMotion: Boolean,
    durationScale: Float,
): Boolean = returning &&
    committedReturn &&
    hasValidSource &&
    !landingDispatched &&
    !reducedMotion &&
    durationScale > 0f &&
    openFraction.isFinite() &&
    openFraction <= SHARED_CONTAINER_LANDING_HANDOFF_OPEN

/** 延迟派发返回落槽冲量前校验来源归属，防止快返重开后旧回调污染新一轮会话。 */
internal fun shouldApplySharedContainerReturnLandingPost(
    currentSharedBounds: Any?,
    expectedBounds: Any,
    currentCaptureGeneration: Int,
    expectedCaptureGeneration: Int,
): Boolean {
    if (currentSharedBounds != null && currentSharedBounds !== expectedBounds) return false
    if (currentCaptureGeneration != 0 && currentCaptureGeneration != expectedCaptureGeneration) return false
    return true
}

/** 合并导航 1D 释放速度与自由拖拽 2D 速度，避免朝源卡槽方向猛甩时径向速度为 0 导致冲量偏弱。 */
internal fun resolveSharedContainerReturnLandingVelocity(
    settleReleaseVelocity: Float,
    gestureVelocityX: Float,
    gestureVelocityY: Float,
    hostWidthPx: Float,
    hostHeightPx: Float,
): Float {
    val settleSpeed = if (settleReleaseVelocity.isFinite()) abs(settleReleaseVelocity) else 0f
    val vx = if (gestureVelocityX.isFinite()) gestureVelocityX else 0f
    val vy = if (gestureVelocityY.isFinite()) gestureVelocityY else 0f
    val extent = resolveFreeDragReferenceExtentPx(hostWidthPx, hostHeightPx)
    val dragSpeed = if (extent > 1f) kotlin.math.hypot(vx, vy) / extent else 0f
    return maxOf(settleSpeed, dragSpeed)
}

/**
 * 飞行中段的轻量硬件投影（两端归零），提升原生 MD3 / Miuix 浅色模式下“白卡飞过白底”的层级分离感。
 */
internal fun resolveSharedContainerShadowElevationPx(
    open: Float,
    density: Float,
    isVideoMediaCard: Boolean,
    reducedMotion: Boolean = false,
    freeDragActive: Boolean = false,
    freeDragFloatProgress: Float = 0f,
    freeDragCommitReady: Boolean = false,
): Float {
    if (reducedMotion || !open.isFinite() || !density.isFinite() || density <= 0f) return 0f
    val t = open.coerceIn(0f, 1f)
    val maxDp = if (isVideoMediaCard) 12f else 10f
    if (freeDragActive) {
        val safeFloat = if (freeDragFloatProgress.isFinite()) freeDragFloatProgress.coerceIn(0f, 1f) else 0f
        if (t <= 0.005f || safeFloat <= 0.002f) return 0f
        val liftCurve = smoothstep(0f, 0.35f, safeFloat)
        val landingFade = smoothstep(0.005f, 0.12f, t)
        val readyBoost = if (freeDragCommitReady) 1.25f else 1f
        return maxDp * density * liftCurve * landingFade * readyBoost
    }
    if (t <= 0.005f || t >= 0.995f) return 0f
    return maxDp * density * sin(PI.toFloat() * t)
}

/**
 * 将容器左上角几何坐标换算为 `TransformOrigin.Center` 对应的平移量，
 * 使预测返回微倾角 `rotationZ` 严格围绕悬浮卡片几何中心旋转，避免绕左上角甩动底部边界。
 */
internal fun resolveSharedContainerCenterPivotTranslation(
    geometry: DeterministicSharedContainerGeometry,
    containerWidth: Float,
    containerHeight: Float,
    dragOffset: SharedContainerGestureDragOffset = SharedContainerGestureDragOffset(),
): Offset {
    val tx = geometry.translationX + containerWidth * (geometry.outerScaleX - 1f) * 0.5f + dragOffset.translationX
    val ty = geometry.translationY + containerHeight * (geometry.outerScaleY - 1f) * 0.5f + dragOffset.translationY
    return Offset(tx, ty)
}

/**
 * 壁纸目标页（`pageColor.alpha == 0`）由容器内回放的壁纸承接背景：
 * 来源条目底色在起飞/落位初段平滑退隐，避免半展开态拉出一大块空白乳白矩形盖在壁纸上。
 */
internal fun resolveSettingsContainerBackingColor(
    originColor: Color,
    pageColor: Color,
    open: Float,
    returning: Boolean,
): Color {
    val t = if (open.isFinite()) open.coerceIn(0f, 1f) else 0f
    if (pageColor.alpha <= 0.001f) {
        val fadeEnd = if (returning) 0.28f else 0.22f
        val fadeProgress = smoothstep(0f, fadeEnd, t)
        return originColor.copy(alpha = originColor.alpha * (1f - fadeProgress))
    }
    val colorProgress = if (returning) {
        t
    } else {
        resolveSettingsContainerContentAlpha(t, returning = false)
    }
    return lerp(originColor, pageColor, colorProgress)
}

internal data class SharedContainerGestureDragOffset(
    val translationX: Float = 0f,
    val translationY: Float = 0f,
    val rotationZ: Float = 0f,
)

private const val SHARED_GESTURE_MAX_SHIFT_Y_DP = 22f
private const val SHARED_GESTURE_MAX_SHIFT_X_DP = 10f
private const val SHARED_GESTURE_MAX_ROTATION_DEG = 1.2f

/**
 * 预测返回手势期间赋予共享容器物理阻尼跟手量（纵移、轻横移与微倾角）：
 * - 手指拖动期保持 C¹ 连续跟手；
 * - 松手提交（Commit）随 openFraction 归零收敛至 0px/0°，保证精准落槽；
 * - 松手取消（Cancel）随 openFraction 回到 1f 平滑回正。
 */
internal fun resolveSharedContainerGestureOffset(
    gesture: NavGesture?,
    settlePhase: NavSettlePhase?,
    openFraction: Float,
    hostWidthPx: Float,
    hostHeightPx: Float,
    density: Float,
    reducedMotion: Boolean = false,
    releaseOpen: Float? = null,
): SharedContainerGestureDragOffset {
    if (reducedMotion || gesture == null || !openFraction.isFinite() ||
        hostWidthPx <= 1f || hostHeightPx <= 1f || !density.isFinite() || density <= 0f
    ) return SharedContainerGestureDragOffset()
    val open = openFraction.coerceIn(0f, 1f)
    val progress = gesture.progress.coerceIn(0f, 1f)
    val start = releaseOpen ?: (1f - progress)
    val settleWeight = sharedDragSettleWeight(settlePhase, open, start)
    val envelope = settleWeight * smoothstep(0f, 0.10f, open)
    if (envelope <= 0.001f) return SharedContainerGestureDragOffset()
    val rawDeltaY = gesture.touchY - gesture.initialTouchY
    val halfHeight = (hostHeightPx * 0.45f).coerceAtLeast(1f)
    val yRatio = (abs(rawDeltaY) / halfHeight).coerceIn(0f, 1f)
    val dampedY = 1f - (1f - yRatio) * (1f - yRatio)
    val ySign = if (rawDeltaY < 0f) -1f else 1f
    val ty = SHARED_GESTURE_MAX_SHIFT_Y_DP * density * dampedY * ySign * envelope
    val edgeSign = when (gesture.swipeEdge) {
        NavSwipeEdge.Left -> 1f
        NavSwipeEdge.Right -> -1f
        else -> 0f
    }
    val dampedX = 1f - (1f - progress) * (1f - progress)
    val tx = edgeSign * SHARED_GESTURE_MAX_SHIFT_X_DP * density * dampedX * envelope
    val rotation = edgeSign * ySign * dampedY * (0.35f + 0.65f * progress) *
        SHARED_GESTURE_MAX_ROTATION_DEG * envelope
    return SharedContainerGestureDragOffset(
        translationX = tx,
        translationY = ty,
        rotationZ = rotation,
    )
}

private fun sharedDragSettleWeight(phase: NavSettlePhase?, open: Float, start: Float): Float =
    when (phase) {
        NavSettlePhase.Commit -> if (start <= 0f) 0f else smoothstep(0f, start, open)
        NavSettlePhase.Cancel -> if (start >= 1f) 0f else smoothstep(0f, 1f - start, 1f - open)
        else -> 1f
    }

/** 每个容器独立记录最近一次跟手姿态。重新按下时保留尚未消退的偏移，随新手势让位。 */
internal class SharedContainerDragState {
    private val rest = SharedContainerGestureDragOffset()
    private var last = rest
    private var carry = rest
    private var settling = false
    private var lastDragOpen: Float? = null

    fun reset() {
        last = rest
        carry = rest
        settling = false
        lastDragOpen = null
    }

    fun sample(
        gesture: NavGesture?,
        settlePhase: NavSettlePhase?,
        openFraction: Float,
        hostWidthPx: Float,
        hostHeightPx: Float,
        density: Float,
        reducedMotion: Boolean,
    ): SharedContainerGestureDragOffset {
        if (gesture == null || reducedMotion || !openFraction.isFinite()) {
            reset()
            return rest
        }
        val open = openFraction.coerceIn(0f, 1f)
        if (settlePhase == null) {
            if (settling) carry = last
            lastDragOpen = open
        }
        settling = settlePhase != null
        val offset = resolveSharedContainerGestureOffset(
            gesture, settlePhase, open, hostWidthPx, hostHeightPx, density, releaseOpen = lastDragOpen,
        )
        if (carry == rest) {
            last = offset
        } else {
            val start = lastDragOpen ?: open
            val mix = smoothstep(0f, 0.10f, gesture.progress)
            val remaining = (1f - mix) * sharedDragSettleWeight(settlePhase, open, start)
            last = SharedContainerGestureDragOffset(
                offset.translationX * mix + carry.translationX * remaining,
                offset.translationY * mix + carry.translationY * remaining,
                offset.rotationZ * mix + carry.rotationZ * remaining,
            )
        }
        return last
    }
}

internal data class SharedContainerAxisProgress(
    val x: Float,
    val y: Float,
)

/**
 * 扁宽胶囊、顶栏搜索条、听视频横条等非视频封面控件启用双轴错拍；
 * 视频封面卡片（含单列横排视频卡）与近方形图标严格保持同步等比形变，避免媒体画面拉伸。
 */
internal fun shouldStaggerSharedContainerAxes(
    source: Rect,
    isVideoMediaCard: Boolean = false,
): Boolean {
    if (isVideoMediaCard) return false
    if (!source.width.isFinite() || !source.height.isFinite()) return false
    if (source.width <= 1f || source.height <= 1f) return false
    return source.width / source.height >= 2.35f
}

internal fun resolveSharedContainerAxisProgress(
    open: Float,
    returning: Boolean,
    staggerAxes: Boolean,
): SharedContainerAxisProgress {
    val t = if (open.isFinite()) open.coerceIn(0f, 1f) else 0f
    if (!staggerAxes || t <= 0f || t >= 1f) {
        return SharedContainerAxisProgress(x = t, y = t)
    }
    return if (!returning) {
        SharedContainerAxisProgress(
            x = (1f - (1f - t).pow(1.38f)).coerceIn(0f, 1f),
            y = t.pow(1.18f).coerceIn(0f, 1f),
        )
    } else {
        SharedContainerAxisProgress(
            x = (1f - (1f - t).pow(1.22f)).coerceIn(0f, 1f),
            y = t.pow(1.32f).coerceIn(0f, 1f),
        )
    }
}

internal fun sharedGlassHighlightEnvelope(open: Float): Float =
    smoothstep(0.04f, 0.16f, open) * (1f - smoothstep(0.84f, 0.96f, open))

/**
 * 液态玻璃专属飞行壳顶光描边透明度：
 * 仅在液态玻璃开启、未进入低模糊预算且动效未降级时生效；原生 MD3 / Miuix 返回 0f；
 * 端点经双侧平滑包络渐起渐收，避免交接首末帧出现描边闪现。
 */
internal fun resolveSharedContainerGlassRimAlpha(
    open: Float,
    liquidGlassEnabled: Boolean,
    lowBlurBudget: Boolean,
    motionTier: MotionTier,
    freeDragActive: Boolean = false,
    freeDragFloatProgress: Float = 0f,
    freeDragCommitReady: Boolean = false,
): Float {
    if (!liquidGlassEnabled || lowBlurBudget || motionTier == MotionTier.Reduced) return 0f
    val t = if (open.isFinite()) open.coerceIn(0f, 1f) else return 0f
    if (freeDragActive) {
        val safeFloat = if (freeDragFloatProgress.isFinite()) freeDragFloatProgress.coerceIn(0f, 1f) else 0f
        if (t <= 0.02f || safeFloat <= 0.005f) return 0f
        val lift = smoothstep(0f, 0.25f, safeFloat) * smoothstep(0.02f, 0.14f, t)
        val peak = if (freeDragCommitReady) 0.34f else 0.24f
        return (peak * lift).coerceIn(0f, 0.34f)
    }
    if (t <= 0.04f || t >= 0.96f) return 0f
    val edgeRamp = sharedGlassHighlightEnvelope(t)
    return (0.26f * sin(PI * t).toFloat() * edgeRamp).coerceIn(0f, 0.26f)
}

/**
 * 原生 MD3 / Miuix 与低模糊预算路径在自由拖拽悬浮时的自适应细轮廓线透明度：
 * 深色页配柔和亮边、浅色页配极淡暗边，防止深色浮卡融进深色底页。
 */
internal fun resolveSharedContainerNativeOutlineAlpha(
    open: Float,
    freeDragActive: Boolean,
    freeDragFloatProgress: Float,
    freeDragCommitReady: Boolean,
    isLightPage: Boolean,
    motionTier: MotionTier,
): Float {
    if (!freeDragActive || motionTier == MotionTier.Reduced) return 0f
    val t = if (open.isFinite()) open.coerceIn(0f, 1f) else return 0f
    val safeFloat = if (freeDragFloatProgress.isFinite()) freeDragFloatProgress.coerceIn(0f, 1f) else 0f
    if (t <= 0.02f || safeFloat <= 0.005f) return 0f
    val lift = smoothstep(0f, 0.28f, safeFloat) * smoothstep(0.02f, 0.14f, t)
    val base = if (isLightPage) 0.08f else 0.12f
    val ready = if (isLightPage) 0.13f else 0.19f
    return ((if (freeDragCommitReady) ready else base) * lift).coerceIn(0f, 0.22f)
}

// 临近来源时只减薄底板，交接前恢复原色，避免文字、封面跟着变淡。
internal fun sharedContainerBackingOpacity(
    open: Float,
    glass: Boolean,
    lowBudget: Boolean,
    tier: MotionTier,
): Float {
    if (!glass || lowBudget || tier == MotionTier.Reduced) return 1f
    val nearSource = smoothstep(SHARED_CONTAINER_LANDING_TRIGGER_OPEN, 0.14f, open) *
        (1f - smoothstep(0.14f, 0.42f, open))
    return 1f - 0.30f * nearSource
}

private val SHARED_RIM_UNIT_STOPS = arrayOf(
    0f to Color.White,
    0.38f to Color.White.copy(alpha = 0.42f),
    1f to Color.White.copy(alpha = 0.14f),
)

private class SharedContainerGlassRimCache {
    private var lastHeight = -1f
    private var cachedBrush: Brush? = null
    private var lastStrokeWidth = -1f
    private var cachedStroke: Stroke? = null
    private var lastW = -1f
    private var lastH = -1f
    private var lastTl = -1f
    private var lastTr = -1f
    private var lastBr = -1f
    private var lastBl = -1f
    private var cachedOutline: Outline? = null

    fun draw(
        scope: DrawScope,
        screenWidth: Float,
        screenHeight: Float,
        tl: Float,
        tr: Float,
        br: Float,
        bl: Float,
        rimAlpha: Float,
        strokeWidthPx: Float,
    ) {
        if (rimAlpha <= 0.005f) return
        val outline = cachedOutline?.takeIf {
            abs(lastW - screenWidth) <= 0.1f && abs(lastH - screenHeight) <= 0.1f &&
                abs(lastTl - tl) <= 0.05f && abs(lastTr - tr) <= 0.05f &&
                abs(lastBr - br) <= 0.05f && abs(lastBl - bl) <= 0.05f
        } ?: scaledGlassOutline(screenWidth, screenHeight, tl, tr, br, bl).also {
            lastW = screenWidth
            lastH = screenHeight
            lastTl = tl
            lastTr = tr
            lastBr = br
            lastBl = bl
            cachedOutline = it
        }
        val brush = cachedBrush?.takeIf { abs(lastHeight - screenHeight) <= 0.5f }
            ?: Brush.verticalGradient(colorStops = SHARED_RIM_UNIT_STOPS, endY = screenHeight).also {
                lastHeight = screenHeight
                cachedBrush = it
            }
        val stroke = cachedStroke?.takeIf { lastStrokeWidth == strokeWidthPx }
            ?: Stroke(width = strokeWidthPx).also {
                lastStrokeWidth = strokeWidthPx
                cachedStroke = it
            }
        scope.drawOutline(
            outline = outline,
            brush = brush,
            alpha = rimAlpha,
            style = stroke,
        )
    }

    fun drawSolid(
        scope: DrawScope,
        screenWidth: Float,
        screenHeight: Float,
        tl: Float,
        tr: Float,
        br: Float,
        bl: Float,
        color: Color,
        alpha: Float,
        strokeWidthPx: Float,
    ) {
        if (alpha <= 0.005f) return
        val outline = cachedOutline?.takeIf {
            abs(lastW - screenWidth) <= 0.1f && abs(lastH - screenHeight) <= 0.1f &&
                abs(lastTl - tl) <= 0.05f && abs(lastTr - tr) <= 0.05f &&
                abs(lastBr - br) <= 0.05f && abs(lastBl - bl) <= 0.05f
        } ?: scaledGlassOutline(screenWidth, screenHeight, tl, tr, br, bl).also {
            lastW = screenWidth
            lastH = screenHeight
            lastTl = tl
            lastTr = tr
            lastBr = br
            lastBl = bl
            cachedOutline = it
        }
        val stroke = cachedStroke?.takeIf { lastStrokeWidth == strokeWidthPx }
            ?: Stroke(width = strokeWidthPx).also {
                lastStrokeWidth = strokeWidthPx
                cachedStroke = it
            }
        scope.drawOutline(
            outline = outline,
            color = color,
            alpha = alpha,
            style = stroke,
        )
    }
}

private class SharedSourceDualAlphaProxyHolder(
    private val graphicsContext: GraphicsContext,
) {
    private var infoProxy: GraphicsLayer? = null
    private var coverProxy: GraphicsLayer? = null
    private var boundSource: GraphicsLayer? = null
    private var boundWidth = 0
    private var boundHeight = 0

    fun ensureProxies(
        scope: DrawScope,
        sourceLayer: GraphicsLayer,
        layerWidth: Float,
        layerHeight: Float,
    ): Pair<GraphicsLayer, GraphicsLayer> {
        val w = layerWidth.roundToInt().coerceAtLeast(1)
        val h = layerHeight.roundToInt().coerceAtLeast(1)
        // 单趟路径可能改过 sourceLayer.alpha；双代理层引用 sourceLayer，每次进入必须确保原层 alpha 恒为 1。
        sourceLayer.alpha = 1f
        val info = infoProxy ?: graphicsContext.createGraphicsLayer().also { infoProxy = it }
        val cover = coverProxy ?: graphicsContext.createGraphicsLayer().also { coverProxy = it }
        if (boundSource !== sourceLayer || boundWidth != w || boundHeight != h) {
            val size = IntSize(w, h)
            info.record(scope, scope.layoutDirection, size) { drawLayer(sourceLayer) }
            cover.record(scope, scope.layoutDirection, size) { drawLayer(sourceLayer) }
            boundSource = sourceLayer
            boundWidth = w
            boundHeight = h
        }
        return info to cover
    }

    fun release() {
        infoProxy?.let { if (!it.isReleased) graphicsContext.releaseGraphicsLayer(it) }
        coverProxy?.let { if (!it.isReleased) graphicsContext.releaseGraphicsLayer(it) }
        infoProxy = null
        coverProxy = null
        boundSource = null
        boundWidth = 0
        boundHeight = 0
    }
}

internal data class VideoCardLayeredOverlayFrame(
    val coverAlpha: Float,
    val infoAlpha: Float,
    val coverHeroExpandProgress: Float,
)

/**
 * 上下布局的封面与信息区分段交接。
 * - 展开：标题/UP 信息区在 `0.04..0.22` 先行退隐，消除放大成倍的双重标题重影；
 *   封面保持清晰锁定至 `0.28` 后平滑交接给详情播放器（`0.28..0.54`）；
 * - 返回：详情播放器先沿 `0.52..0.24` 锁定回源封面，信息区在容器高宽已逼近原卡比例后的
 *   `0.28..0.08` 才柔和浮现落位；
 * - 横向分栏卡先退去右侧文字再展开封面，返回时等封面归位再显字，避免移动边缘切过文字。
 */
internal fun resolveVideoCardLayeredOverlayFrame(
    open: Float,
    returning: Boolean,
    hasCoverSplit: Boolean,
    isSideBySide: Boolean,
    liveVideoTextureActive: Boolean = false,
    relatedHorizontal: Boolean = false,
    freeDrag: Boolean = false,
): VideoCardLayeredOverlayFrame {
    val t = if (open.isFinite()) open.coerceIn(0f, 1f) else 0f
    if (freeDrag && returning) {
        // 确认返回后整张来源卡片在浮页顶部显现，保留原始图文比例。
        val alpha = freeDragSnapshotAlpha(t, liveVideoTextureActive)
        return VideoCardLayeredOverlayFrame(alpha, alpha, 0f)
    }
    if (!hasCoverSplit) {
        val base = resolveDeterministicSharedContainerAlpha(
            open = t,
            returning = returning,
            hasSourceOverlay = true,
            liveVideoTextureActive = liveVideoTextureActive,
        ).sourceOverlayAlpha
        return VideoCardLayeredOverlayFrame(
            coverAlpha = base,
            infoAlpha = base,
            coverHeroExpandProgress = 0f,
        )
    }
    return if (!returning) {
        VideoCardLayeredOverlayFrame(
            coverAlpha = 1f - smoothstep(0.28f, 0.54f, t),
            infoAlpha = 1f - smoothstep(0.04f, if (isSideBySide) 0.14f else 0.22f, t),
            coverHeroExpandProgress = if (isSideBySide) smoothstep(0.14f, 0.48f, t) else 0f,
        )
    } else if (liveVideoTextureActive && isSideBySide && relatedHorizontal) {
        VideoCardLayeredOverlayFrame(
            coverAlpha = 1f - smoothstep(RELATED_LIVE_COVER_END, RELATED_LIVE_COVER_START, t),
            infoAlpha = 1f - smoothstep(0.04f, RELATED_LIVE_COVER_END, t),
            coverHeroExpandProgress = smoothstep(RELATED_LIVE_COVER_END, 0.44f, t),
        )
    } else if (liveVideoTextureActive && !isSideBySide) {
        // 实况 TextureView 返回（上下卡）：保留实时画面至最后 26% 行程，末段同步平滑交接封面与信息区。
        val handoff = 1f - smoothstep(VIDEO_LIVE_TEXTURE_COVER_RETURN_END, VIDEO_LIVE_TEXTURE_COVER_RETURN_START, t)
        VideoCardLayeredOverlayFrame(
            coverAlpha = handoff,
            infoAlpha = handoff,
            coverHeroExpandProgress = 0f,
        )
    } else {
        VideoCardLayeredOverlayFrame(
            coverAlpha = 1f - smoothstep(VIDEO_COVER_RETURN_END, VIDEO_COVER_RETURN_START, t),
            infoAlpha = if (isSideBySide) 1f - smoothstep(0.04f, 0.18f, t)
                else 1f - smoothstep(0.08f, 0.28f, t),
            coverHeroExpandProgress = if (isSideBySide) smoothstep(0.18f, 0.44f, t) else 0f,
        )
    }
}

/**
 * 计算视频封面在飞行容器局部坐标系内的等比目标矩形：
 * `heroExpandProgress = 0` 精确对齐静止卡片内原封面位置；
 * `heroExpandProgress = 1` 精确等比铺满目标顶部播放器宽幅（保持屏幕空间原始宽高比不变）。
 */
internal fun resolveVideoCardCoverRectInContainer(
    coverSrc: Rect,
    containerWidth: Float,
    outerScaleX: Float,
    outerScaleY: Float,
    uniformScaleX: Float,
    uniformScaleY: Float,
    heroExpandProgress: Float,
): Rect {
    val startRect = Rect(
        left = coverSrc.left * uniformScaleX,
        top = coverSrc.top * uniformScaleY,
        right = coverSrc.right * uniformScaleX,
        bottom = coverSrc.bottom * uniformScaleY,
    )
    val p = heroExpandProgress.coerceIn(0f, 1f)
    if (p <= 0f || coverSrc.width <= 1f || coverSrc.height <= 1f) {
        return startRect
    }
    val safeOuterY = outerScaleY.coerceAtLeast(0.01f)
    val aspectHeightRatio = coverSrc.height / coverSrc.width
    val targetHeight = containerWidth * aspectHeightRatio * (outerScaleX / safeOuterY)
    val endRect = Rect(0f, 0f, containerWidth, targetHeight)
    return lerpRect(startRect, endRect, p)
}

private fun DrawScope.drawSourceLayerWithAlpha(
    sourceBitmap: ImageBitmap?,
    sourceLayer: GraphicsLayer?,
    alpha: Float,
) {
    if (alpha <= 0.001f) return
    if (sourceBitmap != null) {
        drawImage(sourceBitmap, alpha = alpha)
    } else if (sourceLayer != null && !sourceLayer.isReleased) {
        sourceLayer.alpha = alpha
        drawLayer(sourceLayer)
    }
}

/** 仅在竖屏顶部播放器铺满全宽的窗口形态下启用横向卡左封面满宽展开，横屏/平板分栏保持原地错峰交接避免封面过度放大。 */
internal fun isSideBySideHeroCoverExpandEligible(
    containerWidth: Float,
    containerHeight: Float,
): Boolean = containerWidth > 1f && containerHeight > containerWidth * 1.1f

private fun DrawScope.drawLayeredVideoCardSourceOverlay(
    coverFraction: Rect,
    isSideBySide: Boolean,
    relatedHorizontal: Boolean,
    openFraction: Float,
    useReturnCurve: Boolean,
    freeDrag: Boolean,
    liveVideoTextureActive: Boolean,
    layerWidth: Float,
    layerHeight: Float,
    geometry: DeterministicSharedContainerGeometry,
    originColor: Color,
    pageColor: Color,
    sourceBitmap: ImageBitmap?,
    sourceLayer: GraphicsLayer?,
    proxyHolder: SharedSourceDualAlphaProxyHolder,
    backingOpacity: Float,
) {
    val layered = resolveVideoCardLayeredOverlayFrame(
        open = openFraction,
        returning = useReturnCurve,
        freeDrag = freeDrag,
        hasCoverSplit = true,
        isSideBySide = isSideBySide,
        relatedHorizontal = relatedHorizontal,
        liveVideoTextureActive = liveVideoTextureActive,
    )
    if (layered.coverAlpha <= 0.001f && layered.infoAlpha <= 0.001f) return
    val uniformScaleX = size.width / layerWidth
    val uniformScaleY = (geometry.outerScaleX / geometry.outerScaleY) * uniformScaleX
    val coverSrc = Rect(
        left = coverFraction.left * layerWidth,
        top = coverFraction.top * layerHeight,
        right = coverFraction.right * layerWidth,
        bottom = coverFraction.bottom * layerHeight,
    )
    val coverInContainer = resolveVideoCardCoverRectInContainer(
        coverSrc = coverSrc,
        containerWidth = size.width,
        outerScaleX = geometry.outerScaleX,
        outerScaleY = geometry.outerScaleY,
        uniformScaleX = uniformScaleX,
        uniformScaleY = uniformScaleY,
        heroExpandProgress = layered.coverHeroExpandProgress,
    )
    val restingBottomY = (layerHeight * uniformScaleY).coerceIn(0f, size.height)
    val effectiveSourceBottomY = (
        coverInContainer.bottom + (restingBottomY - coverInContainer.bottom) * layered.infoAlpha
        ).coerceIn(0f, size.height)
    val remainingHeight = size.height - effectiveSourceBottomY
    val bridgeEnvelope = if (freeDrag) 0f else maxOf(layered.coverAlpha, layered.infoAlpha)
    if (remainingHeight > 1f) {
        val bridgeAlpha = smoothstep(SHARED_CONTAINER_LANDING_TRIGGER_OPEN, 0.18f, openFraction) * bridgeEnvelope
        if (bridgeAlpha > 0.001f) {
            val featherPx = minOf(effectiveSourceBottomY * 0.18f, remainingHeight * 0.65f, 48.dp.toPx())
            val bridgeTop = (effectiveSourceBottomY - featherPx).coerceAtLeast(0f)
            val bridgeColor = lerp(originColor, pageColor, openFraction)
            val solidColor = bridgeColor.copy(alpha = bridgeColor.alpha * bridgeAlpha * backingOpacity)
            val stop = ((effectiveSourceBottomY - bridgeTop) / (size.height - bridgeTop).coerceAtLeast(1f))
                .coerceIn(0f, 1f)
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.Transparent,
                    stop to solidColor,
                    1f to solidColor,
                    startY = bridgeTop,
                    endY = size.height,
                ),
                topLeft = Offset(0f, bridgeTop),
                size = Size(size.width, size.height - bridgeTop),
            )
        }
    }
    // 落槽末段（open <= 0.08）与展开初段（open <= 0.04）封面与信息区 alpha 相同且未错位：
    // 单次直画完整源层，避免 ClipOp.Difference 拆分产生接缝或硬件裁剪闪烁。
    if (abs(layered.coverAlpha - layered.infoAlpha) <= 0.005f && layered.coverHeroExpandProgress <= 0.001f) {
        scale(scaleX = uniformScaleX, scaleY = uniformScaleY, pivot = Offset.Zero) {
            drawSourceLayerWithAlpha(
                sourceBitmap = sourceBitmap,
                sourceLayer = sourceLayer,
                alpha = layered.coverAlpha,
            )
        }
        return
    }
    val dualAlphaActive = layered.infoAlpha > 0.001f &&
        layered.coverAlpha > 0.001f &&
        abs(layered.infoAlpha - layered.coverAlpha) > 0.005f
    // 双透明度窗口用轻量代理层分别持有封面与信息区 alpha，避免每帧触发两次 canvas.saveLayer 离屏切换。
    val (infoLayer, coverLayer) = if (dualAlphaActive && sourceBitmap == null && sourceLayer != null && !sourceLayer.isReleased) {
        proxyHolder.ensureProxies(this, sourceLayer, layerWidth, layerHeight)
    } else {
        sourceLayer to sourceLayer
    }
    val positiveInfoRect = resolveSimpleVideoCardInfoRect(
        coverFraction = coverFraction,
        layerWidth = layerWidth,
        layerHeight = layerHeight,
    )
    // Pass 1：标题/UP 信息区（排除封面区域），按错峰节奏先行退隐/末段归位。
    if (layered.infoAlpha > 0.001f) {
        scale(scaleX = uniformScaleX, scaleY = uniformScaleY, pivot = Offset.Zero) {
            if (positiveInfoRect != null) {
                clipRect(
                    left = positiveInfoRect.left,
                    top = positiveInfoRect.top,
                    right = positiveInfoRect.right,
                    bottom = positiveInfoRect.bottom,
                ) {
                    drawSourceLayerWithAlpha(
                        sourceBitmap = sourceBitmap,
                        sourceLayer = infoLayer,
                        alpha = layered.infoAlpha,
                    )
                }
            } else {
                clipRect(
                    left = coverSrc.left,
                    top = coverSrc.top,
                    right = coverSrc.right,
                    bottom = coverSrc.bottom,
                    clipOp = ClipOp.Difference,
                ) {
                    drawSourceLayerWithAlpha(
                        sourceBitmap = sourceBitmap,
                        sourceLayer = infoLayer,
                        alpha = layered.infoAlpha,
                    )
                }
            }
        }
    }
    // Pass 2：视频封面区，保持等比锁定并（对横向分栏卡）顺滑扩展至顶部播放器宽幅。
    if (layered.coverAlpha > 0.001f && coverSrc.width > 1f && coverSrc.height > 1f) {
        val coverDrawScaleX = coverInContainer.width / coverSrc.width
        val coverDrawScaleY = coverInContainer.height / coverSrc.height
        clipRect(
            left = coverInContainer.left,
            top = coverInContainer.top,
            right = coverInContainer.right,
            bottom = coverInContainer.bottom,
        ) {
            translate(
                left = coverInContainer.left - coverSrc.left * coverDrawScaleX,
                top = coverInContainer.top - coverSrc.top * coverDrawScaleY,
            ) {
                scale(scaleX = coverDrawScaleX, scaleY = coverDrawScaleY, pivot = Offset.Zero) {
                    drawSourceLayerWithAlpha(
                        sourceBitmap = sourceBitmap,
                        sourceLayer = coverLayer,
                        alpha = layered.coverAlpha,
                    )
                }
            }
        }
    }
}

/**
 * 常见上下结构（封面铺满顶部）或左右结构（封面贴齐左侧）的信息区可用单一正向矩形裁切，
 * 避免在硬件缩放图层里使用 ClipOp.Difference + saveLayer 触发驱动异常或边缘闪烁。
 */
internal fun resolveSimpleVideoCardInfoRect(
    coverFraction: Rect,
    layerWidth: Float,
    layerHeight: Float,
): Rect? {
    if (layerWidth <= 1f || layerHeight <= 1f) return null
    // 正向裁切仅容忍半个像素的取整误差，保留真实内边距。
    val left = coverFraction.left * layerWidth
    val top = coverFraction.top * layerHeight
    val rightGap = (1f - coverFraction.right) * layerWidth
    val bottomGap = (1f - coverFraction.bottom) * layerHeight
    val fullWidthTopCover = left <= 0.5f && top <= 0.5f && rightGap <= 0.5f && bottomGap > 0.5f
    if (fullWidthTopCover) {
        return Rect(0f, coverFraction.bottom * layerHeight, layerWidth, layerHeight)
    }
    val fullHeightLeftCover = left <= 0.5f && top <= 0.5f && bottomGap <= 0.5f && rightGap > 0.5f
    if (fullHeightLeftCover) {
        return Rect(coverFraction.right * layerWidth, 0f, layerWidth, layerHeight)
    }
    return null
}

/**
 * 纯几何容器插值：完全由导航深度 open ∈ [0, 1] 与实测来源矩形决定，
 * 不依赖 Lookahead/MFR 状态机，避免详情页折叠或切 Tab 后返回路线漂移。
 * 返回落位尾段（仅位置通道允许轻微欠阻尼过冲时）按屏幕密度以 tanh 平滑钳位至
 * `maxLandingOvershootDp` 以内，且尺寸收敛后锁定 1:1 并整像素平移以避免文字与封面发糊。
 */
internal fun resolveDeterministicSharedContainerGeometry(
    source: Rect,
    destinationWidth: Float,
    destinationHeight: Float,
    open: Float,
    scaleDestinationToWidth: Boolean,
    returning: Boolean = false,
    staggerAxes: Boolean = false,
    positionProgress: Float = open,
    sizeProgress: Float = open,
    density: Float = 1f,
    maxLandingOvershootDp: Float = 0f,
): DeterministicSharedContainerGeometry {
    val w = destinationWidth.coerceAtLeast(1f)
    val h = destinationHeight.coerceAtLeast(1f)
    val rawPosP = if (positionProgress.isFinite()) positionProgress else open
    val sizeP = if (sizeProgress.isFinite()) sizeProgress.coerceIn(0f, 1f) else open.coerceIn(0f, 1f)
    val safeMaxOvershootDp = if (maxLandingOvershootDp.isFinite()) maxLandingOvershootDp.coerceAtLeast(0f) else 0f
    val dx = w * 0.5f - source.center.x
    val dy = h * 0.5f - source.center.y
    val posP = if (returning && safeMaxOvershootDp > 0f && rawPosP < 0f) {
        val travelPx = hypot(dx, dy)
        val maxOvershootPx = safeMaxOvershootDp * (if (density.isFinite()) density.coerceAtLeast(0.5f) else 1f)
        if (travelPx > 1e-3f && maxOvershootPx > 0f) {
            val rawOvershootPx = travelPx * (-rawPosP)
            val clampedOvershootPx = maxOvershootPx * tanh((rawOvershootPx / maxOvershootPx).toDouble()).toFloat()
            -(clampedOvershootPx / travelPx)
        } else {
            0f
        }
    } else {
        rawPosP.coerceIn(0f, 1f)
    }
    val landingBounceTailLocked = returning && safeMaxOvershootDp > 0f && posP < 0f && sizeP <= 0.002f
    val current = if (landingBounceTailLocked) {
        val centerX = source.center.x + dx * posP
        val centerY = source.center.y + dy * posP
        val left = (centerX - source.width * 0.5f).roundToInt().toFloat()
        val top = (centerY - source.height * 0.5f).roundToInt().toFloat()
        Rect(
            left = left,
            top = top,
            right = left + source.width,
            bottom = top + source.height,
        )
    } else if (!staggerAxes) {
        if (abs(posP - sizeP) <= 1e-5f) {
            lerpRect(source, Rect(0f, 0f, w, h), sizeP)
        } else {
            val currentWidth = source.width + (w - source.width) * sizeP
            val currentHeight = source.height + (h - source.height) * sizeP
            val centerX = source.center.x + dx * posP
            val centerY = source.center.y + dy * posP
            Rect(
                left = centerX - currentWidth * 0.5f,
                top = centerY - currentHeight * 0.5f,
                right = centerX + currentWidth * 0.5f,
                bottom = centerY + currentHeight * 0.5f,
            )
        }
    } else {
        val axis = resolveSharedContainerAxisProgress(sizeP, returning = returning, staggerAxes = true)
        val currentWidth = source.width + (w - source.width) * axis.x
        val currentHeight = source.height + (h - source.height) * axis.y
        val centerX = source.center.x + dx * posP
        val centerY = source.center.y + dy * posP
        Rect(
            left = centerX - currentWidth * 0.5f,
            top = centerY - currentHeight * 0.5f,
            right = centerX + currentWidth * 0.5f,
            bottom = centerY + currentHeight * 0.5f,
        )
    }
    val outerScaleX = (current.width / w).coerceAtLeast(0.01f)
    val outerScaleY = (current.height / h).coerceAtLeast(0.01f)
    return if (scaleDestinationToWidth) {
        DeterministicSharedContainerGeometry(
            outerScaleX = outerScaleX,
            outerScaleY = outerScaleY,
            translationX = current.left,
            translationY = current.top,
            innerScaleX = 1f,
            innerScaleY = outerScaleX / outerScaleY,
            innerTransformOrigin = TransformOrigin(0.5f, 0f),
        )
    } else {
        DeterministicSharedContainerGeometry(
            outerScaleX = outerScaleX,
            outerScaleY = outerScaleY,
            translationX = current.left,
            translationY = current.top,
            innerScaleX = 1f / outerScaleX,
            innerScaleY = 1f / outerScaleY,
            innerTransformOrigin = TransformOrigin(0f, 0f),
        )
    }
}

private fun freeDragSnapshotAlpha(remaining: Float, live: Boolean): Float =
    if (live) 1f - smoothstep(0.10f, 0.36f, remaining) else 1f - smoothstep(0.80f, 1f, remaining)

internal fun resolveDeterministicSharedContainerAlpha(
    open: Float,
    returning: Boolean,
    hasSourceOverlay: Boolean = true,
    committedReturn: Boolean = false,
    liveVideoTextureActive: Boolean = false,
    relatedHorizontal: Boolean = false,
    contentOpen: Float = open,
    freeDrag: Boolean = false,
): DeterministicSharedContainerAlpha {
    val t = open.coerceIn(0f, 1f)
    if (!hasSourceOverlay) {
        // 源快照层在首帧绘制期尚未就绪（如冷启首次点击或相关推荐点击）时，
        // preparesEnterFrame 首帧（t <= 0.001）必须让目标壳完全透明，避免未加载的黑色播放器与骨架直接盖在来源卡片上。
        return if (returning) {
            DeterministicSharedContainerAlpha(
                containerAlpha = smoothstep(0f, 0.08f, t),
                contentAlpha = 1f,
                useSourceSnapshot = false,
                sourceOverlayAlpha = 0f,
                sourceCardHidden = t > 0.08f,
            )
        } else {
            DeterministicSharedContainerAlpha(
                containerAlpha = smoothstep(SHARED_CONTAINER_VISIBLE_START, 0.14f, t),
                contentAlpha = 1f,
                useSourceSnapshot = false,
                sourceOverlayAlpha = 0f,
                sourceCardHidden = t > 0.14f,
            )
        }
    }
    if (freeDrag && returning) {
        // 已出画的纹理一直保留到封面完全覆盖，静态路径仍在返回首段交接。
        val shellVisible = t > SHARED_CONTAINER_VISIBLE_START
        return DeterministicSharedContainerAlpha(
            containerAlpha = if (shellVisible) 1f else 0f,
            contentAlpha = if (liveVideoTextureActive) {
                smoothstep(0f, 0.10f, contentOpen)
            } else {
                0.14f * smoothstep(0.04f, 0.80f, contentOpen) + 0.86f * smoothstep(0.78f, 1f, contentOpen)
            },
            sourceOverlayAlpha = freeDragSnapshotAlpha(contentOpen, liveVideoTextureActive),
            sourceCardHidden = shellVisible,
        )
    }
    // 展开 0..0.22 完整展示来源卡片并遮住加载骨架，0.22..0.50 平滑切到详情页；
    // 返回：实况 TextureView 保留实时画面至 0.24..0.06 末段交接，其余路径沿 0.48..0.18 平滑交接回来源卡片，
    // 全程单调收敛落回槽位（无越界过冲与往返闪烁），到达槽位后一次性交还真实卡片。
    val contentAlpha = if (returning) {
        if (liveVideoTextureActive && relatedHorizontal) {
            smoothstep(RELATED_LIVE_COVER_END, RELATED_LIVE_COVER_START, contentOpen)
        } else if (liveVideoTextureActive) {
            smoothstep(VIDEO_LIVE_TEXTURE_CONTENT_YIELD_END, VIDEO_LIVE_TEXTURE_CONTENT_YIELD_START, contentOpen)
        } else {
            smoothstep(0.18f, RETURN_OVERLAY_START, contentOpen)
        }
    } else {
        resolveSettingsContainerContentAlpha(t, returning = false)
    }
    val shellVisible = t > SHARED_CONTAINER_VISIBLE_START
    return DeterministicSharedContainerAlpha(
        containerAlpha = if (shellVisible) 1f else 0f,
        contentAlpha = contentAlpha,
        sourceOverlayAlpha = 1f - contentAlpha,
        sourceCardHidden = shellVisible,
    )
}

internal fun isDeterministicSharedSourceCardHidden(
    bounds: SettingsSharedContainerBounds,
): Boolean {
    val scope = bounds.navigationScope.value
    val morphing = scope.isSharedContainerMorphing()
    if (!morphing) return false
    val openFraction = (1f + scope.relativeDepth.coerceAtMost(0f)).coerceIn(0f, 1f)
    if (scope.isRemoving && openFraction <= SHARED_CONTAINER_VISIBLE_START) return false
    if (bounds.freeDragHidesSourceCard(scope)) return true
    return bounds.resolveAlphas(scope, openFraction).sourceCardHidden
}

private class DeterministicSharedContainerClipShape : Shape {
    var glassScaleX = 0f
    var glassScaleY = 0f
    var tlX = 0f
    var tlY = 0f
    var trX = 0f
    var trY = 0f
    var brX = 0f
    var brY = 0f
    var blX = 0f
    var blY = 0f
    private var lastWidth = -1f
    private var lastHeight = -1f
    private var cachedOutline: Outline? = null

    fun matches(
        tlX: Float, tlY: Float,
        trX: Float, trY: Float,
        brX: Float, brY: Float,
        blX: Float, blY: Float,
    ): Boolean = abs(this.tlX - tlX) <= 0.05f && abs(this.tlY - tlY) <= 0.05f &&
        abs(this.trX - trX) <= 0.05f && abs(this.trY - trY) <= 0.05f &&
        abs(this.brX - brX) <= 0.05f && abs(this.brY - brY) <= 0.05f &&
        abs(this.blX - blX) <= 0.05f && abs(this.blY - blY) <= 0.05f

    fun update(
        tlX: Float, tlY: Float,
        trX: Float, trY: Float,
        brX: Float, brY: Float,
        blX: Float, blY: Float,
    ) {
        this.tlX = tlX
        this.tlY = tlY
        this.trX = trX
        this.trY = trY
        this.brX = brX
        this.brY = brY
        this.blX = blX
        this.blY = blY
        cachedOutline = null
    }

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val current = cachedOutline
        if (current != null && lastWidth == size.width && lastHeight == size.height) return current
        lastWidth = size.width
        lastHeight = size.height
        val maxX = size.width * 0.5f
        val maxY = size.height * 0.5f
        val outline = if (glassScaleX > 0f && glassScaleY > 0f) {
            scaledGlassOutline(
                size.width * glassScaleX, size.height * glassScaleY,
                tlX * glassScaleX, trX * glassScaleX, brX * glassScaleX, blX * glassScaleX,
                glassScaleX, glassScaleY,
            )
        } else Outline.Rounded(
            RoundRect(
                rect = Rect(0f, 0f, size.width, size.height),
                topLeft = CornerRadius(tlX.coerceIn(0f, maxX), tlY.coerceIn(0f, maxY)),
                topRight = CornerRadius(trX.coerceIn(0f, maxX), trY.coerceIn(0f, maxY)),
                bottomRight = CornerRadius(brX.coerceIn(0f, maxX), brY.coerceIn(0f, maxY)),
                bottomLeft = CornerRadius(blX.coerceIn(0f, maxX), blY.coerceIn(0f, maxY)),
            ),
        )
        cachedOutline = outline
        return outline
    }
}

private class DeterministicSharedContainerShapeCache {
    private val shapes = arrayOf(DeterministicSharedContainerClipShape(), DeterministicSharedContainerClipShape())
    private var index = 0

    fun resolve(
        tlPx: Float, trPx: Float, brPx: Float, blPx: Float,
        outerScaleX: Float, outerScaleY: Float,
        glass: Boolean,
    ): Shape {
        val sx = outerScaleX.coerceAtLeast(0.01f)
        val sy = outerScaleY.coerceAtLeast(0.01f)
        val tlX = tlPx / sx
        val tlY = tlPx / sy
        val trX = trPx / sx
        val trY = trPx / sy
        val brX = brPx / sx
        val brY = brPx / sy
        val blX = blPx / sx
        val blY = blPx / sy
        if (tlX <= 0.05f && trX <= 0.05f && brX <= 0.05f && blX <= 0.05f) return RectangleShape
        val current = shapes[index]
        val glassX = if (glass) sx else 0f
        val glassY = if (glass) sy else 0f
        if (current.glassScaleX == glassX && current.glassScaleY == glassY &&
            current.matches(tlX, tlY, trX, trY, brX, brY, blX, blY)
        ) return current
        index = 1 - index
        return shapes[index].also {
            it.glassScaleX = glassX
            it.glassScaleY = glassY
            it.update(tlX, tlY, trX, trY, brX, brY, blX, blY)
        }
    }
}

// 导航时钟由整栈共享。子页回到卡片后深度可能越过 0，仍在栈中的父页
// 不应把子页的提交弹簧当作自己退场。Pop 分类会保留到下一次变栈，不能阻止新的手势。
internal fun NavTransitionScope.isSharedReturnReceiver(): Boolean {
    if (isRemoving) return false
    return when (settle?.phase) {
        NavSettlePhase.Commit -> true
        NavSettlePhase.Cancel -> false
        NavSettlePhase.Programmatic -> change == NavChange.Pop || change is NavChange.MultiPop
        // settle 结束与离场节点卸载分两步完成，手势可能还保留在栈上。
        null -> relativeDepth == 0f && (gesture?.progress ?: 0f) > 0f &&
            (change == NavChange.Pop || change is NavChange.MultiPop)
    }
}

internal fun NavTransitionScope.isSharedContainerMorphing(): Boolean =
    !isSharedReturnReceiver() && isDeterministicSharedContainerMorphing(
        relativeDepth = relativeDepth,
        isRunning = isRunning,
        isRemoving = isRemoving,
        gestureActive = gesture != null,
    )

internal fun isDeterministicSharedContainerMorphing(
    relativeDepth: Float,
    isRunning: Boolean,
    isRemoving: Boolean,
    gestureActive: Boolean,
): Boolean {
    // 连续返回时父页也可能已标记离场。子页仍在上方时只画被覆盖的背景，
    // 避免同一个手势同时带动父子两层的平移与旋转。
    if (relativeDepth > 0f) return false
    val openFraction = (1f + relativeDepth.coerceAtMost(0f)).coerceIn(0f, 1f)
    return isRunning || isRemoving || gestureActive || openFraction < SHARED_CONTAINER_FULLY_OPEN
}

internal data class DeterministicSharedContainerFrame(
    val openFraction: Float,
    val cornerProgress: Float,
    val morphing: Boolean,
    val useReturnCurve: Boolean,
    val liveVideoTextureActive: Boolean,
    val sourceRect: Rect?,
    val geometry: DeterministicSharedContainerGeometry?,
    val alphas: DeterministicSharedContainerAlpha,
    val freeDragActive: Boolean = false,
    val freeDragRotationZ: Float = 0f,
    val freeDragFloatProgress: Float = 0f,
    val freeDragCommitReady: Boolean = false,
    val contentOpen: Float = openFraction,
)

internal class SettingsSharedContainerBounds(
    val origin: SettingsSharedContainerOrigin,
    val destinationZIndex: Float,
    val sourceVisibility: AnimatedVisibilityScope?,
    val pageVisibility: AnimatedVisibilityScope?,
    val open: State<Float>,
    val navigationScope: State<NavTransitionScope>,
    val transition: Transition<Boolean>?,
    val scaleDestinationToWidth: Boolean = false,
    val deterministicGeometry: Boolean = false,
) {
    private val morphPhysics = VideoCardMorphPhysics()
    private val freeDragController = SharedContainerFreeDragController()

    fun freeDragHidesSourceCard(scope: NavTransitionScope): Boolean =
        freeDragController.hidesSourceCard(scope.gesture, scope.settle)
    private var returnLiveTextureLock: Boolean? = null

    // 同一帧内 outer graphicsLayer / drawWithContent / inner graphicsLayer 共享单次采样，
    // 避免每帧重复遍历 LayoutCoordinates 树和重算几何/透明度。
    private var cachedFrameScope: NavTransitionScope? = null
    private var cachedFrameDepth = Float.NaN
    private var cachedFrameRunning = false
    private var cachedFrameRemoving = false
    private var cachedFrameGesture: NavGesture? = null
    private var cachedFrameSettle: top.yukonga.miuix.kmp.nav.transition.NavSettle? = null
    private var cachedFrameSettleElapsedNanos = Long.MIN_VALUE
    private var cachedFrameWidth = -1f
    private var cachedFrameHeight = -1f
    private var cachedFrameAvailable = false
    private var cachedFrameCaptureGen = -1
    private var cachedFrameHasOverlay = false
    private var cachedFrameLiveTexture = false
    private var cachedFrameFreeDragEnabled = false
    private var cachedReducedMotion = false
    private var cachedDurationScale = Float.NaN
    private var cachedFrame: DeterministicSharedContainerFrame? = null

    fun resolveDeterministicFrame(
        scope: NavTransitionScope,
        destinationWidth: Float,
        destinationHeight: Float,
        isVideoMediaCard: Boolean,
        morphSprings: VideoCardMorphSpringSet? = null,
        durationScale: Float = 1f,
        reducedMotion: Boolean = false,
        liveVideoTextureActive: Boolean = false,
        freeDragEnabled: Boolean = false,
        frameNanos: Long = System.nanoTime(),
    ): DeterministicSharedContainerFrame {
        val depth = scope.relativeDepth
        val running = scope.isRunning
        val removing = scope.isRemoving
        val gesture = scope.gesture
        val settle = scope.settle
        val settlePhase = settle?.phase
        val settleElapsedNanos = settle?.elapsedNanos ?: 0L
        val available = origin.available
        val captureGen = origin.captureGeneration
        val hasOverlay = origin.hasActiveSourceOverlay(this)
        val existing = cachedFrame
        if (existing != null &&
            cachedFrameScope === scope &&
            cachedFrameDepth == depth &&
            cachedFrameRunning == running &&
            cachedFrameRemoving == removing &&
            cachedFrameGesture === gesture &&
            cachedFrameSettle === settle &&
            cachedFrameSettleElapsedNanos == settleElapsedNanos &&
            cachedFrameWidth == destinationWidth &&
            cachedFrameHeight == destinationHeight &&
            cachedFrameAvailable == available &&
            cachedFrameCaptureGen == captureGen &&
            cachedFrameHasOverlay == hasOverlay &&
            cachedFrameLiveTexture == liveVideoTextureActive &&
            cachedFrameFreeDragEnabled == freeDragEnabled &&
            cachedReducedMotion == reducedMotion && cachedDurationScale == durationScale
        ) {
            return existing
        }
        val morphing = scope.isSharedContainerMorphing()
        // 父页保持满屏，同时把位置、尺寸、圆角弹簧重置到展开端点，供下一次返回接手。
        val openFraction = if (morphing) (1f + depth.coerceAtMost(0f)).coerceIn(0f, 1f) else 1f
        val useReturnCurve = usesReturnCurve(scope, openFraction)
        // 仅详情页横排推荐在可展开封面的视口启用横排实况交接，首页横卡和宽屏保留原曲线。
        val relatedHorizontal = origin.owner is BiliPaiNavKey.VideoDetail &&
            origin.videoCardSourceLayout == VideoCardSourceLayout.SIDE_BY_SIDE &&
            isSideBySideHeroCoverExpandEligible(destinationWidth, destinationHeight)
        val liveTextureEligible = isVideoMediaCard &&
            origin.coverFractionInSource != null &&
            (relatedHorizontal || origin.videoCardSourceLayout != VideoCardSourceLayout.SIDE_BY_SIDE) &&
            origin.videoCardSourceLayout != VideoCardSourceLayout.COVER_ONLY
        val landed = removing && openFraction <= SHARED_CONTAINER_VISIBLE_START
        val measuredSource = if (morphing) sourceRect(openFraction)?.takeIf { it.width > 1f && it.height > 1f } else null
        // 列表暂时解绑来源卡片时，只沿用本次手势、同一窗口的几何。失效快照不能参与交接。
        val sourceRect = measuredSource ?: if (
            morphing && freeDragEnabled && freeDragController.isActive && cachedFrameScope === scope &&
            cachedFrameWidth == destinationWidth && cachedFrameHeight == destinationHeight &&
            cachedFrameCaptureGen == captureGen
        ) existing?.sourceRect else null
        val hasValidSource = sourceRect != null
        if (!morphing || !hasValidSource || landed) {
            freeDragController.reset()
        }
        val freeDragSample = if (morphing && hasValidSource && !landed) {
            freeDragController.sample(
                gesture = gesture,
                settle = settle,
                openFraction = openFraction,
                sourceRect = sourceRect,
                hostWidthPx = destinationWidth,
                hostHeightPx = destinationHeight,
                scaleDestinationToWidth = scaleDestinationToWidth,
                freeDragEnabled = freeDragEnabled,
                isVideoMediaCard = isVideoMediaCard,
                hasOpened = useReturnCurve,
                reducedMotion = reducedMotion,
                durationScale = durationScale,
                frameNanos = frameNanos,
            )
        } else null
        // 自由拖动已给出位置、尺寸与圆角，不再并行采样普通卡片的三组弹簧。
        val useMultiChannelPhysics = freeDragSample == null && morphSprings != null && !reducedMotion && durationScale > 0f
        val positionProgress: Float
        val sizeProgress: Float
        val cornerProgress: Float
        if (useMultiChannelPhysics) {
            val targetDepth = when {
                settlePhase == NavSettlePhase.Cancel -> 1f
                removing || settlePhase == NavSettlePhase.Commit || scope.role == NavRole.Outgoing -> 0f
                else -> 1f
            }
            val scaledElapsedNanos = if (settle != null) {
                (settleElapsedNanos.toDouble() / durationScale.toDouble()).toLong()
            } else 0L
            val sampled = morphPhysics.sample(
                driverDepth = openFraction,
                settlement = if (morphing) settle else null,
                targetDepth = targetDepth,
                elapsedNanos = scaledElapsedNanos,
                gestureActive = morphing && gesture != null && settle == null,
                frameNanos = frameNanos,
                durationScale = durationScale,
                springs = morphSprings,
                releaseVelocity = settle?.releaseVelocity ?: Float.NaN,
            )
            positionProgress = sampled.position
            sizeProgress = sampled.size
            cornerProgress = sampled.corner
        } else {
            positionProgress = openFraction
            sizeProgress = openFraction
            cornerProgress = openFraction
        }
        val geometry = freeDragSample?.geometry ?: if (morphing && hasValidSource) {
            val staggerAxes = shouldStaggerSharedContainerAxes(sourceRect, isVideoMediaCard = isVideoMediaCard)
            val maxLandingOvershootDp = if (useMultiChannelPhysics && useReturnCurve) {
                morphSprings.maxClosePositionOvershootDp
            } else 0f
            resolveDeterministicSharedContainerGeometry(
                source = sourceRect,
                destinationWidth = destinationWidth,
                destinationHeight = destinationHeight,
                open = openFraction,
                scaleDestinationToWidth = scaleDestinationToWidth,
                returning = useReturnCurve,
                staggerAxes = staggerAxes,
                positionProgress = positionProgress,
                sizeProgress = sizeProgress,
                density = scope.density.density,
                maxLandingOvershootDp = maxLandingOvershootDp,
            )
        } else null
        val effectiveCornerProgress = freeDragSample?.cornerProgress ?: cornerProgress
        val contentOpen = freeDragSample?.contentOpen ?: openFraction
        // 自由拖动由整个详情页承担变换，横卡和纯封面卡也可保留已出画的纹理。
        val effectiveLiveTexture = if (!useReturnCurve || (!liveTextureEligible && freeDragSample == null)) {
            returnLiveTextureLock = null
            false
        } else if (contentOpen >= SHARED_CONTAINER_FULLY_OPEN) {
            returnLiveTextureLock = null
            liveVideoTextureActive
        } else {
            val existingLock = returnLiveTextureLock
            if (existingLock != null) {
                existingLock
            } else if (freeDragSample != null || contentOpen < VIDEO_COVER_RETURN_START) {
                liveVideoTextureActive.also { returnLiveTextureLock = it }
            } else {
                liveVideoTextureActive
            }
        }
        val alphas = if (morphing) {
            // 真实卡槽按导航深度显隐，浮卡内容按实际尺寸交接。
            resolveAlphas(
                scope = scope,
                openFraction = openFraction,
                sourceOverlayAvailable = measuredSource != null && hasOverlay,
                liveVideoTextureActive = effectiveLiveTexture,
                contentOpen = contentOpen,
                freeDrag = freeDragSample != null,
            )
        } else {
            DeterministicSharedContainerAlpha(
                containerAlpha = 1f,
                contentAlpha = 1f,
                sourceOverlayAlpha = 0f,
                sourceCardHidden = false,
                useSourceSnapshot = false,
            )
        }
        val computed = DeterministicSharedContainerFrame(
            openFraction = openFraction,
            cornerProgress = effectiveCornerProgress,
            morphing = morphing,
            useReturnCurve = useReturnCurve,
            liveVideoTextureActive = effectiveLiveTexture,
            sourceRect = sourceRect,
            geometry = geometry,
            alphas = alphas,
            freeDragActive = freeDragSample != null,
            freeDragRotationZ = freeDragSample?.rotationZ ?: 0f,
            freeDragFloatProgress = freeDragSample?.floatProgress ?: 0f,
            freeDragCommitReady = freeDragSample?.commitReady ?: false,
            contentOpen = contentOpen,
        )
        cachedFrameScope = scope
        cachedFrameDepth = depth
        cachedFrameRunning = running
        cachedFrameRemoving = removing
        cachedFrameGesture = gesture
        cachedFrameSettle = settle
        cachedFrameSettleElapsedNanos = settleElapsedNanos
        cachedFrameWidth = destinationWidth
        cachedFrameHeight = destinationHeight
        cachedFrameAvailable = available
        cachedFrameCaptureGen = captureGen
        cachedFrameHasOverlay = hasOverlay
        cachedFrameLiveTexture = liveVideoTextureActive
        cachedFrameFreeDragEnabled = freeDragEnabled
        cachedReducedMotion = reducedMotion
        cachedDurationScale = durationScale
        cachedFrame = computed
        return computed
    }
    val captureGeneration = origin.captureGeneration
    private val pressedCompression = origin.pressedRectInHost?.let { pressed ->
        origin.capturedRectInHost?.let { (it.width - pressed.width) / it.width }
    }
    private val initialSize = origin.capturedHostSize
    private var furthestOpen = 0f

    fun sourceRect(openFraction: Float): Rect? {
        if (!origin.available) return null
        val rest = origin.resolveSourceRectInHost?.invoke() ?: return null
        val initialCompression = pressedCompression ?: return rest
        if (hasOpened || initialSize != origin.capturedHostSize || captureGeneration != origin.captureGeneration) {
            return rest
        }
        // 复用首次按下时的轮廓，首段展开后完全交给布局坐标。返回只取当前真实落点。
        // 未完全展开即反向时，剩余按压量随落位归零，绝不把卡片缩回按住时的尺寸。
        furthestOpen = maxOf(furthestOpen, openFraction)
        if (furthestOpen >= 0.22f) return rest
        val retained = if (furthestOpen > 0f) smoothstep(0f, furthestOpen, openFraction) else 1f
        val compression = initialCompression * retained * (1f - smoothstep(0f, 0.22f, furthestOpen))
        val inset = Offset(rest.width, rest.height) * (compression * 0.5f)
        return Rect(rest.topLeft + inset, rest.bottomRight - inset)
    }

    var sourcePlaced by mutableStateOf(false)
    var destinationPlaced by mutableStateOf(false)
    var destinationCorners by mutableStateOf(WindowCornerRadii())
    var hasOpened: Boolean = false
    var landingDispatched: Boolean = false
    var returnFallbackReported: Boolean = false
    private var entryUsesFallback = false
    private var returnUsesFallback = false
    val clipShape = settingsSharedContainerShape(origin, open) { destinationCorners }

    val isMorphing: Boolean
        get() = if (deterministicGeometry) {
            val scope = navigationScope.value
            scope.isSharedContainerMorphing()
        } else {
            transition != null && transition.currentState != transition.targetState
        }

    fun usesReturnCurve(scope: NavTransitionScope, openFraction: Float): Boolean {
        // 展开途中返回或取消手势时沿原叠化曲线往返，避免同一深度下内容、快照和底色突然换挡。
        // 只有展开至全屏、两条曲线都已交给页面绘制时，才启用完整返回的叠化节奏。
        if (openFraction >= SHARED_CONTAINER_FULLY_OPEN && !scope.isRemoving) {
            hasOpened = true
            landingDispatched = false
            returnUsesFallback = false
        }
        return hasOpened
    }

    fun resolveAlphas(
        scope: NavTransitionScope,
        openFraction: Float,
        sourceOverlayAvailable: Boolean = origin.hasActiveSourceOverlay(this),
        liveVideoTextureActive: Boolean = false,
        contentOpen: Float = openFraction,
        freeDrag: Boolean = false,
    ): DeterministicSharedContainerAlpha {
        val returning = usesReturnCurve(scope, openFraction)
        // 详情已经开始显现时，迟到的来源快照不能把封面和正文切回入场遮罩。
        if (!returning && openFraction > SHARED_CONTAINER_VISIBLE_START && !sourceOverlayAvailable) {
            entryUsesFallback = true
        }
        // 已进入返回交接区才缺失快照时，本次手势沿无快照曲线收尾。
        // 取消回到完整页面后解锁，下一次返回仍可使用重建好的来源。
        val handoffStart = when {
            freeDrag -> 1f
            origin.coverFractionInSource != null -> VIDEO_COVER_RETURN_START
            else -> RETURN_OVERLAY_START
        }
        if (returning && contentOpen < handoffStart && !sourceOverlayAvailable) {
            returnUsesFallback = true
        }
        val useFallback = if (returning) returnUsesFallback else entryUsesFallback
        val committedReturn = returning && (
            scope.settle?.phase == NavSettlePhase.Commit ||
                (scope.isRemoving && scope.gesture == null && scope.settle?.phase != NavSettlePhase.Cancel)
            )
        return resolveDeterministicSharedContainerAlpha(
            open = openFraction,
            contentOpen = contentOpen,
            freeDrag = freeDrag,
            returning = returning,
            hasSourceOverlay = sourceOverlayAvailable && !useFallback,
            committedReturn = committedReturn,
            liveVideoTextureActive = liveVideoTextureActive,
            relatedHorizontal = origin.videoCardSourceLayout == VideoCardSourceLayout.SIDE_BY_SIDE,
        )
    }

    val traceDraw = BuildConfig.DEBUG && Log.isLoggable(SETTINGS_SHARED_DRAW_TAG, Log.DEBUG)

    fun trace(stage: String, detail: () -> String) {
        // 诊断读取不能使原本可复用的绘制指令跟随转场状态重新录制。
        Snapshot.withoutReadObservation {
            Log.d(
                SETTINGS_SHARED_DRAW_TAG,
                "frame_ms=${AnimationUtils.currentAnimationTimeMillis()} monotonic_ns=${System.nanoTime()} " +
                    "session=${System.identityHashCode(this)} stage=$stage open=${open.value} " +
                    "depth=${navigationScope.value.relativeDepth} " +
                    "state=${transition?.currentState}->${transition?.targetState} " +
                    "available=${origin.available} placed=$sourcePlaced/$destinationPlaced ${detail()}",
            )
        }
    }
}

internal data class SharedContainerViewportClipBounds(
    val topPx: Float,
    val bottomPx: Float,
)

private const val RETURN_VIEWPORT_CLIP_START_OPEN = 0.58f
private const val RETURN_VIEWPORT_CLIP_FULL_OPEN = 0.10f
private const val ENTER_VIEWPORT_CLIP_CLEAR_OPEN = 0.36f

/**
 * 计算共享容器在宿主全屏坐标系下的视口裁切边界：
 * - 仅当来源卡片本身被顶部/底部通栏导航栏部分遮挡时生效，普通未遮挡卡片返回 null（零开销）；
 * - 返回时随容器向卡槽收束（open: 0.58 → 0.10）平滑把裁切线收紧到导航栏边缘，在落位交接前即
 *   完全藏入导航栏下方，消除“卡片压在导航栏上方 → 落地瞬间突然被导航栏重新遮住”的 Z-order 闪跳；
 * - 进入时对称在初段（open: 0.00 → 0.36）平滑释放裁切，让卡片从导航栏下方自然钻出；
 * - 自由拖动悬空（手指按住拖离原槽位）时不裁切，松手进入提交回槽后自动恢复平滑裁切。
 */
internal fun resolveSharedContainerViewportClipBounds(
    sourceRect: Rect?,
    occlusionBounds: SharedContainerChromeOcclusionBounds?,
    hostHeight: Float,
    openFraction: Float,
    returning: Boolean,
    freeDragFloating: Boolean,
): SharedContainerViewportClipBounds? {
    if (sourceRect == null || occlusionBounds == null || freeDragFloating) return null
    if (!hostHeight.isFinite() || hostHeight <= 1f || !openFraction.isFinite()) return null
    val topOcclusion = occlusionBounds.topOcclusionPx
        .takeIf { it.isFinite() }
        ?.coerceIn(0f, hostHeight)
        ?: 0f
    val bottomOcclusion = occlusionBounds.bottomOcclusionPx
        .takeIf { it.isFinite() }
        ?.coerceIn(0f, hostHeight)
        ?: hostHeight
    val topOccluded = topOcclusion > 1f &&
        sourceRect.top < topOcclusion - 1f &&
        sourceRect.bottom > topOcclusion + 1f
    val bottomOccluded = bottomOcclusion < hostHeight - 1f &&
        sourceRect.bottom > bottomOcclusion + 1f &&
        sourceRect.top < bottomOcclusion - 1f
    if (!topOccluded && !bottomOccluded) return null
    val open = openFraction.coerceIn(0f, 1f)
    val clipWeight = if (returning) {
        smoothstep(RETURN_VIEWPORT_CLIP_START_OPEN, RETURN_VIEWPORT_CLIP_FULL_OPEN, open)
    } else {
        1f - smoothstep(0f, ENTER_VIEWPORT_CLIP_CLEAR_OPEN, open)
    }
    if (clipWeight <= 0.001f) return null
    val clipTop = if (topOccluded) {
        (topOcclusion * clipWeight).coerceIn(0f, hostHeight)
    } else {
        0f
    }
    val clipBottom = if (bottomOccluded) {
        (hostHeight - (hostHeight - bottomOcclusion) * clipWeight).coerceIn(clipTop, hostHeight)
    } else {
        hostHeight
    }
    if (clipTop <= 0.5f && clipBottom >= hostHeight - 0.5f) return null
    return SharedContainerViewportClipBounds(topPx = clipTop, bottomPx = clipBottom)
}

@Composable
internal fun settingsSharedContainerDestination(
    origin: SettingsSharedContainerOrigin,
    navScope: NavTransitionScope,
    color: Color,
    destinationZIndex: Float = 0f,
    scaleDestinationToWidth: Boolean = false,
    opaqueSourceBacking: Boolean = !scaleDestinationToWidth,
    cardTiming: CardMotionTiming? = null,
    morphSprings: VideoCardMorphSpringSet? = null,
    liveVideoTextureActive: () -> Boolean = { false },
    freeDragReturnEnabled: () -> Boolean = { false },
    wallpaperBacking: Modifier = Modifier,
    liquidGlassEnabled: () -> Boolean = { false },
    lowBlurBudgetForced: () -> Boolean = { false },
    motionTier: () -> MotionTier = { MotionTier.Normal },
    reducedMotion: Boolean = false,
): Modifier {
    val latestScope = rememberUpdatedState(navScope)
    val view = LocalView.current
    val activity = LocalActivity.current
    val motionDurationScale = rememberCoroutineScope().coroutineContext[MotionDurationScale]
    val isVideoMediaCard = origin.sourceIdentity is VideoCardSharedIdentity ||
        origin.videoCardSourceLayout != null ||
        origin.coverFractionInSource != null
    val openState = remember {
        object : State<Float> {
            override val value: Float
                get() = (1f + latestScope.value.relativeDepth.coerceAtMost(0f)).coerceIn(0f, 1f)
        }
    }
    val bounds = remember(origin, openState, scaleDestinationToWidth) {
        SettingsSharedContainerBounds(
            origin = origin,
            destinationZIndex = destinationZIndex,
            sourceVisibility = null,
            pageVisibility = null,
            open = openState,
            navigationScope = latestScope,
            transition = null,
            scaleDestinationToWidth = scaleDestinationToWidth,
            deterministicGeometry = true,
        ).apply {
            androidx.compose.runtime.snapshots.Snapshot.withoutReadObservation {
                val isFreshPush = navScope.change == NavChange.Push && !navScope.isRemoving && navScope.relativeDepth <= 0f
                hasOpened = !isFreshPush && navScope.relativeDepth >= 0f
            }
        }
    }
    val graphicsContext = LocalGraphicsContext.current
    val dualAlphaProxyHolder = remember(bounds, graphicsContext) {
        SharedSourceDualAlphaProxyHolder(graphicsContext)
    }
    DisposableEffect(bounds, dualAlphaProxyHolder) {
        origin.sharedBounds = bounds
        onDispose {
            dualAlphaProxyHolder.release()
            origin.finishNavigationCapture(bounds)
        }
    }
    val dragState = remember(bounds) { SharedContainerDragState() }
    val shapeCache = remember(bounds) { DeterministicSharedContainerShapeCache() }
    val glassRimCache = remember(bounds) { SharedContainerGlassRimCache() }
    return Modifier
            .drawWithContent {
                val scope = latestScope.value
                val isReduced = reducedMotion || motionTier() == MotionTier.Reduced
                val frame = bounds.resolveDeterministicFrame(
                    scope = scope,
                    destinationWidth = size.width,
                    destinationHeight = size.height,
                    isVideoMediaCard = isVideoMediaCard,
                    morphSprings = morphSprings,
                    durationScale = motionDurationScale?.scaleFactor ?: 1f,
                    reducedMotion = isReduced,
                    liveVideoTextureActive = liveVideoTextureActive(),
                    freeDragEnabled = freeDragReturnEnabled(),
                )
                val viewportClip = if (frame.morphing && frame.geometry != null) {
                    val freeDragFloating = frame.freeDragActive &&
                        scope.settle?.phase != NavSettlePhase.Commit
                    resolveSharedContainerViewportClipBounds(
                        sourceRect = frame.sourceRect,
                        occlusionBounds = origin.resolveOcclusionBoundsInHost?.invoke()
                            ?: origin.capturedOcclusionBounds,
                        hostHeight = size.height,
                        openFraction = frame.openFraction,
                        returning = frame.useReturnCurve,
                        freeDragFloating = freeDragFloating,
                    )
                } else null
                if (viewportClip != null) {
                    clipRect(
                        left = 0f,
                        top = viewportClip.topPx,
                        right = size.width,
                        bottom = viewportClip.bottomPx,
                    ) {
                        this@drawWithContent.drawContent()
                    }
                } else {
                    drawContent()
                }
            }
            .onGloballyPositioned {
                bounds.destinationPlaced = true
                bounds.destinationCorners = resolveWindowCornerRadii(
                    view,
                    Rect(it.positionInWindow(), it.size.toSize()),
                    isInMultiWindow = activity?.isInMultiWindowMode == true,
                )
            }
            .graphicsLayer {
                val scope = latestScope.value
                val isReduced = reducedMotion || motionTier() == MotionTier.Reduced
                val frame = bounds.resolveDeterministicFrame(
                    scope = scope,
                    destinationWidth = size.width,
                    destinationHeight = size.height,
                    isVideoMediaCard = isVideoMediaCard,
                    morphSprings = morphSprings,
                    durationScale = motionDurationScale?.scaleFactor ?: 1f,
                    reducedMotion = isReduced,
                    liveVideoTextureActive = liveVideoTextureActive(),
                    freeDragEnabled = freeDragReturnEnabled(),
                )
                val openFraction = frame.openFraction
                val committedReturn = frame.useReturnCurve && (
                    scope.settle?.phase == NavSettlePhase.Commit ||
                        (scope.isRemoving && scope.gesture == null && scope.settle?.phase != NavSettlePhase.Cancel)
                    )
                val effectiveDurationScale = motionDurationScale?.scaleFactor ?: 1f
                val sourceRectForLanding = frame.sourceRect ?: origin.capturedRectInHost
                if (sourceRectForLanding != null && shouldDispatchSharedContainerReturnLanding(
                        returning = frame.useReturnCurve,
                        committedReturn = committedReturn,
                        hasValidSource = true,
                        landingDispatched = bounds.landingDispatched,
                        openFraction = openFraction,
                        reducedMotion = isReduced,
                        durationScale = effectiveDurationScale,
                    )
                ) {
                    bounds.landingDispatched = true
                    val dominantAxis = resolveNavigationLandingDominantAxis(
                        sourceWidth = sourceRectForLanding.width,
                        sourceHeight = sourceRectForLanding.height,
                        hostWidth = size.width,
                        hostHeight = size.height,
                    )
                    val releaseVelocity = resolveSharedContainerReturnLandingVelocity(
                        settleReleaseVelocity = scope.settle?.releaseVelocity ?: 0f,
                        gestureVelocityX = scope.gesture?.velocityX ?: 0f,
                        gestureVelocityY = scope.gesture?.velocityY ?: 0f,
                        hostWidthPx = size.width,
                        hostHeightPx = size.height,
                    )
                    val capturedGeneration = bounds.captureGeneration
                    view.post {
                        if (shouldApplySharedContainerReturnLandingPost(
                                currentSharedBounds = origin.sharedBounds,
                                expectedBounds = bounds,
                                currentCaptureGeneration = origin.captureGeneration,
                                expectedCaptureGeneration = capturedGeneration,
                            )
                        ) {
                            origin.returnLanding.request(
                                NavigationReturnLandingImpulse(
                                    dominantAxis = dominantAxis,
                                    releaseVelocity = releaseVelocity,
                                    triggerImmediately = true,
                                    primeCompression = false,
                                ),
                            )
                        }
                    }
                }
                if (!frame.morphing) {
                    dragState.reset()
                    scaleX = 1f
                    scaleY = 1f
                    translationX = 0f
                    translationY = 0f
                    rotationZ = 0f
                    alpha = 1f
                    clip = false
                    shape = RectangleShape
                    shadowElevation = 0f
                    return@graphicsLayer
                }
                val geometry = frame.geometry
                if (geometry == null) {
                    dragState.reset()
                    val returning = frame.useReturnCurve || scope.isRemoving || scope.gesture != null ||
                        scope.change == NavChange.Pop || scope.change is NavChange.MultiPop ||
                        scope.settle?.phase == NavSettlePhase.Commit || scope.settle?.phase == NavSettlePhase.Cancel
                    if (returning && !bounds.returnFallbackReported) {
                        bounds.returnFallbackReported = true
                        val fallbackReason = when {
                            !origin.available -> "source_unavailable"
                            origin.coordinates?.isAttached != true &&
                                origin.capturedHostSize != IntSize(
                                    size.width.toInt(),
                                    size.height.toInt(),
                                ) -> "cross_orientation_or_resized"
                            else -> "offscreen_or_detached"
                        }
                        com.android.purebilibili.core.ui.transition.VideoCardTransitionDiagnostics.onReturnFallback(
                            engine = "android_shared",
                            reason = fallbackReason,
                            detail = { "owner=${origin.owner} identity=${origin.sourceIdentity}" },
                        )
                    }
                    scaleX = 1f
                    scaleY = 1f
                    translationX = 0f
                    translationY = 0f
                    rotationZ = 0f
                    alpha = openFraction
                    clip = false
                    shape = RectangleShape
                    shadowElevation = 0f
                    return@graphicsLayer
                }
                val dragOffset = if (frame.freeDragActive) {
                    dragState.reset()
                    SharedContainerGestureDragOffset(rotationZ = frame.freeDragRotationZ)
                } else {
                    dragState.sample(
                        gesture = scope.gesture,
                        settlePhase = scope.settle?.phase,
                        openFraction = openFraction,
                        hostWidthPx = size.width,
                        hostHeightPx = size.height,
                        density = this.density,
                        reducedMotion = isReduced,
                    )
                }
                val centerTranslation = resolveSharedContainerCenterPivotTranslation(
                    geometry = geometry,
                    containerWidth = size.width,
                    containerHeight = size.height,
                    dragOffset = dragOffset,
                )
                transformOrigin = TransformOrigin.Center
                scaleX = geometry.outerScaleX
                scaleY = geometry.outerScaleY
                translationX = centerTranslation.x
                translationY = centerTranslation.y
                rotationZ = dragOffset.rotationZ
                alpha = frame.alphas.containerAlpha
                val needsClip = openFraction < SHARED_CONTAINER_FULLY_OPEN || frame.freeDragActive
                clip = needsClip
                if (!needsClip) {
                    shape = RectangleShape
                    shadowElevation = 0f
                } else {
                    val corners = bounds.destinationCorners
                    val windowHasNoCorners = corners.topLeft <= 0.5f && corners.topRight <= 0.5f &&
                        corners.bottomRight <= 0.5f && corners.bottomLeft <= 0.5f
                    val startTopPx = origin.topRadius.toPx()
                    val startBottomPx = origin.bottomRadius.toPx()
                    val floatingFloorPx = DETACHED_FLOATING_CORNER_FLOOR_DP.toPx()
                    val cornerP = frame.cornerProgress
                    val freeDragCommitting = frame.freeDragActive && scope.settle?.phase == NavSettlePhase.Commit
                    shape = shapeCache.resolve(
                        glass = liquidGlassEnabled(),
                        tlPx = resolveSharedContainerCornerRadiusPx(startTopPx, corners.topLeft, cornerP, floatingFloorPx, windowHasNoCorners, frame.freeDragActive, freeDragCommitting),
                        trPx = resolveSharedContainerCornerRadiusPx(startTopPx, corners.topRight, cornerP, floatingFloorPx, windowHasNoCorners, frame.freeDragActive, freeDragCommitting),
                        brPx = resolveSharedContainerCornerRadiusPx(startBottomPx, corners.bottomRight, cornerP, floatingFloorPx, windowHasNoCorners, frame.freeDragActive, freeDragCommitting),
                        blPx = resolveSharedContainerCornerRadiusPx(startBottomPx, corners.bottomLeft, cornerP, floatingFloorPx, windowHasNoCorners, frame.freeDragActive, freeDragCommitting),
                        outerScaleX = geometry.outerScaleX,
                        outerScaleY = geometry.outerScaleY,
                    )
                    shadowElevation = resolveSharedContainerShadowElevationPx(
                        open = openFraction,
                        density = this.density,
                        isVideoMediaCard = isVideoMediaCard,
                        reducedMotion = isReduced,
                        freeDragActive = frame.freeDragActive,
                        freeDragFloatProgress = frame.freeDragFloatProgress,
                        freeDragCommitReady = frame.freeDragCommitReady,
                    )
                    ambientShadowColor = Color.Black.copy(alpha = 0.20f)
                    spotShadowColor = Color.Black.copy(alpha = 0.26f)
                }
            }
            .then(wallpaperBacking)
            .drawWithContent {
                val scope = latestScope.value
                val isReduced = reducedMotion || motionTier() == MotionTier.Reduced
                val frame = bounds.resolveDeterministicFrame(
                    scope = scope,
                    destinationWidth = size.width,
                    destinationHeight = size.height,
                    isVideoMediaCard = isVideoMediaCard,
                    morphSprings = morphSprings,
                    durationScale = motionDurationScale?.scaleFactor ?: 1f,
                    reducedMotion = isReduced,
                    liveVideoTextureActive = liveVideoTextureActive(),
                    freeDragEnabled = freeDragReturnEnabled(),
                )
                if (!frame.morphing) {
                    drawContent()
                    return@drawWithContent
                }
                val openFraction = frame.openFraction
                val geometry = frame.geometry
                val hasValidSource = geometry != null
                val useReturnCurve = frame.useReturnCurve
                val sourceLayer = origin.capturedSourceLayer
                val sourceBitmap = origin.capturedSourceBitmap
                val layerWidth = origin.capturedSourceLayerWidth
                val layerHeight = origin.capturedSourceLayerHeight
                val alphas = frame.alphas
                val hasActiveSourceOverlay = alphas.sourceOverlayAlpha > 0f
                // 贴近落槽交接帧（containerAlpha == 0f）跳过飞行壳底色与源层绘制，避免与刚显形的真卡双层叠加；
                // 极近落位区（0.025..0.18）提前平滑退去垫底色，消除动态透明信息区与液态玻璃卡片落槽前的底色跳变。
                val skipGroundedOverlay = alphas.containerAlpha <= 0.001f
                val backingOpen = if (alphas.useSourceSnapshot) frame.contentOpen else openFraction
                val backingOpacity = sharedContainerBackingOpacity(
                    backingOpen, liquidGlassEnabled(), lowBlurBudgetForced(), motionTier(),
                )
                if (openFraction < SHARED_CONTAINER_FULLY_OPEN && hasValidSource && !skipGroundedOverlay) {
                    val backingAlpha = if (hasActiveSourceOverlay && !opaqueSourceBacking) {
                        smoothstep(SHARED_CONTAINER_LANDING_TRIGGER_OPEN, 0.18f, backingOpen)
                    } else 1f
                    if (backingAlpha > 0.001f) {
                        val backingColor = resolveSettingsContainerBackingColor(
                            originColor = origin.color,
                            pageColor = color,
                            open = backingOpen,
                            returning = useReturnCurve,
                        )
                        val effectiveAlpha = backingColor.alpha * backingAlpha * backingOpacity
                        if (effectiveAlpha > 0.001f) {
                            drawRect(backingColor.copy(alpha = effectiveAlpha))
                        }
                    }
                }
                // 返回末段详情内容已完全让位给源快照时跳过子内容录制/绘制；展开前段保持绘制以完成首帧预热。
                val skipInvisibleReturnContent = useReturnCurve &&
                    hasValidSource &&
                    alphas.useSourceSnapshot &&
                    !skipGroundedOverlay &&
                    alphas.contentAlpha <= 0.001f
                if (!skipInvisibleReturnContent) {
                    drawContent()
                }
                if (geometry != null && !skipGroundedOverlay) {
                    val coverFraction = if (isVideoMediaCard) origin.coverFractionInSource else null
                    if (coverFraction != null && alphas.useSourceSnapshot && layerWidth > 1f && layerHeight > 1f &&
                        (!frame.freeDragActive || hasActiveSourceOverlay)
                    ) {
                        drawLayeredVideoCardSourceOverlay(
                            coverFraction = coverFraction,
                            relatedHorizontal = origin.owner is BiliPaiNavKey.VideoDetail,
                            isSideBySide = origin.videoCardSourceLayout == VideoCardSourceLayout.SIDE_BY_SIDE &&
                                isSideBySideHeroCoverExpandEligible(size.width, size.height),
                            openFraction = frame.contentOpen,
                            freeDrag = frame.freeDragActive,
                            useReturnCurve = useReturnCurve,
                            liveVideoTextureActive = frame.liveVideoTextureActive,
                            layerWidth = layerWidth,
                            layerHeight = layerHeight,
                            geometry = geometry,
                            originColor = origin.color,
                            pageColor = color,
                            sourceBitmap = sourceBitmap,
                            sourceLayer = sourceLayer,
                            proxyHolder = dualAlphaProxyHolder,
                            backingOpacity = backingOpacity,
                        )
                    } else if (alphas.sourceOverlayAlpha > 0.001f) {
                        val uniformScaleX = size.width / layerWidth
                        val uniformScaleY = (geometry.outerScaleX / geometry.outerScaleY) * uniformScaleX
                        // 交接中段容器仍高于等宽缩放后的源卡：在源卡底边向下铺柔和底色渐变，
                        // 承接源卡底角并遮住下方残余的详情列表，消除硬横线断层；贴近落槽时自动收零。
                        val sourceBottomY = (layerHeight * uniformScaleY).coerceIn(0f, size.height)
                        val remainingHeight = size.height - sourceBottomY
                        if (!frame.freeDragActive && remainingHeight > 1f) {
                            val bridgeAlpha = smoothstep(0.001f, 0.12f, backingOpen) * alphas.sourceOverlayAlpha
                            if (bridgeAlpha > 0.001f) {
                                val featherPx = minOf(sourceBottomY * 0.18f, remainingHeight * 0.65f, 48.dp.toPx())
                                val bridgeTop = (sourceBottomY - featherPx).coerceAtLeast(0f)
                                val bridgeColor = lerp(origin.color, color, backingOpen)
                                val solidColor = bridgeColor.copy(alpha = bridgeColor.alpha * bridgeAlpha * backingOpacity)
                                val stop = ((sourceBottomY - bridgeTop) / (size.height - bridgeTop).coerceAtLeast(1f))
                                    .coerceIn(0f, 1f)
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        0f to Color.Transparent,
                                        stop to solidColor,
                                        1f to solidColor,
                                        startY = bridgeTop,
                                        endY = size.height,
                                    ),
                                    topLeft = Offset(0f, bridgeTop),
                                    size = Size(size.width, size.height - bridgeTop),
                                )
                            }
                        }
                        if (sourceBitmap != null) {
                            scale(scaleX = uniformScaleX, scaleY = uniformScaleY, pivot = Offset.Zero) {
                                drawImage(sourceBitmap, alpha = alphas.sourceOverlayAlpha)
                            }
                        } else if (sourceLayer != null && !sourceLayer.isReleased) {
                            // 硬件画布记录图层引用，回放前复位 alpha 会让中间帧重新变成不透明。
                            // 此层只供飞行快照使用，来源重新录制时再恢复为 1。
                            sourceLayer.alpha = alphas.sourceOverlayAlpha
                            scale(scaleX = uniformScaleX, scaleY = uniformScaleY, pivot = Offset.Zero) {
                                drawLayer(sourceLayer)
                            }
                        }
                    }
                    val activeMotionTier = motionTier()
                    val rimAlpha = resolveSharedContainerGlassRimAlpha(
                        open = openFraction,
                        liquidGlassEnabled = liquidGlassEnabled(),
                        lowBlurBudget = lowBlurBudgetForced(),
                        motionTier = activeMotionTier,
                        freeDragActive = frame.freeDragActive,
                        freeDragFloatProgress = frame.freeDragFloatProgress,
                        freeDragCommitReady = frame.freeDragCommitReady,
                    )
                    val isLightPage = (if (color.alpha > 0.01f) color else origin.color).luminance() > 0.5f
                    val nativeOutlineAlpha = if (rimAlpha <= 0.005f) {
                        resolveSharedContainerNativeOutlineAlpha(
                            open = openFraction,
                            freeDragActive = frame.freeDragActive,
                            freeDragFloatProgress = frame.freeDragFloatProgress,
                            freeDragCommitReady = frame.freeDragCommitReady,
                            isLightPage = isLightPage,
                            motionTier = activeMotionTier,
                        )
                    } else 0f
                    if ((rimAlpha > 0.005f || nativeOutlineAlpha > 0.005f) &&
                        (openFraction < SHARED_CONTAINER_FULLY_OPEN || frame.freeDragActive)
                    ) {
                        val corners = bounds.destinationCorners
                        val windowHasNoCorners = corners.topLeft <= 0.5f && corners.topRight <= 0.5f &&
                            corners.bottomRight <= 0.5f && corners.bottomLeft <= 0.5f
                        val startTopPx = origin.topRadius.toPx()
                        val startBottomPx = origin.bottomRadius.toPx()
                        val floatingFloorPx = DETACHED_FLOATING_CORNER_FLOOR_DP.toPx()
                        val screenWidth = (size.width * geometry.outerScaleX).coerceAtLeast(1f)
                        val screenHeight = (size.height * geometry.outerScaleY).coerceAtLeast(1f)
                        val maxCorner = minOf(screenWidth, screenHeight) * 0.5f
                        val cornerP = frame.cornerProgress
                        val freeDragCommitting = frame.freeDragActive && scope.settle?.phase == NavSettlePhase.Commit
                        val tl = resolveSharedContainerCornerRadiusPx(startTopPx, corners.topLeft, cornerP, floatingFloorPx, windowHasNoCorners, frame.freeDragActive, freeDragCommitting).coerceIn(0f, maxCorner)
                        val tr = resolveSharedContainerCornerRadiusPx(startTopPx, corners.topRight, cornerP, floatingFloorPx, windowHasNoCorners, frame.freeDragActive, freeDragCommitting).coerceIn(0f, maxCorner)
                        val br = resolveSharedContainerCornerRadiusPx(startBottomPx, corners.bottomRight, cornerP, floatingFloorPx, windowHasNoCorners, frame.freeDragActive, freeDragCommitting).coerceIn(0f, maxCorner)
                        val bl = resolveSharedContainerCornerRadiusPx(startBottomPx, corners.bottomLeft, cornerP, floatingFloorPx, windowHasNoCorners, frame.freeDragActive, freeDragCommitting).coerceIn(0f, maxCorner)
                        // 逆缩放还原至 1:1 屏幕像素坐标系绘制描边，保证扁宽胶囊四边恒为均匀 0.75dp，
                        // 杜绝非等比缩放导致左右竖边变粗闪烁。
                        scale(
                            scaleX = 1f / geometry.outerScaleX,
                            scaleY = 1f / geometry.outerScaleY,
                            pivot = Offset.Zero,
                        ) {
                            if (rimAlpha > 0.005f) {
                                glassRimCache.draw(
                                    scope = this,
                                    screenWidth = screenWidth,
                                    screenHeight = screenHeight,
                                    tl = tl,
                                    tr = tr,
                                    br = br,
                                    bl = bl,
                                    rimAlpha = rimAlpha,
                                    strokeWidthPx = 0.75.dp.toPx(),
                                )
                            } else {
                                glassRimCache.drawSolid(
                                    scope = this,
                                    screenWidth = screenWidth,
                                    screenHeight = screenHeight,
                                    tl = tl,
                                    tr = tr,
                                    br = br,
                                    bl = bl,
                                    color = if (isLightPage) Color.Black else Color.White,
                                    alpha = nativeOutlineAlpha,
                                    strokeWidthPx = 0.75.dp.toPx(),
                                )
                            }
                        }
                    }
                }
            }
            .graphicsLayer {
                val scope = latestScope.value
                val isReduced = reducedMotion || motionTier() == MotionTier.Reduced
                val frame = bounds.resolveDeterministicFrame(
                    scope = scope,
                    destinationWidth = size.width,
                    destinationHeight = size.height,
                    isVideoMediaCard = isVideoMediaCard,
                    morphSprings = morphSprings,
                    durationScale = motionDurationScale?.scaleFactor ?: 1f,
                    reducedMotion = isReduced,
                    liveVideoTextureActive = liveVideoTextureActive(),
                    freeDragEnabled = freeDragReturnEnabled(),
                )
                val geometry = frame.geometry
                if (!frame.morphing || geometry == null) {
                    scaleX = 1f
                    scaleY = 1f
                    alpha = 1f
                    return@graphicsLayer
                }
                transformOrigin = geometry.innerTransformOrigin
                val lift = if (frame.freeDragActive) {
                    1f
                } else {
                    cardTiming?.let { cardMotionInnerScale(it.config, frame.openFraction) } ?: 1f
                }
                scaleX = geometry.innerScaleX * lift
                scaleY = geometry.innerScaleY * lift
                alpha = frame.alphas.contentAlpha
            }
}

private fun SettingsSharedContainerOrigin.hasActiveSourceOverlay(
    bounds: SettingsSharedContainerBounds,
): Boolean {
    if (sharedBounds !== bounds) return false
    val layer = capturedSourceLayer
    val hasSnapshot = (layer != null && !layer.isReleased) || capturedSourceBitmap != null
    return hasSnapshot && capturedSourceLayerWidth > 1f && capturedSourceLayerHeight > 1f
}

internal fun settingsSharedContainerShape(
    origin: SettingsSharedContainerOrigin,
    open: State<Float>,
    destinationCorners: () -> WindowCornerRadii,
): AbsoluteRoundedCornerShape {
    fun corner(source: () -> Dp, destination: (WindowCornerRadii) -> Float) =
        object : CornerSize {
            override fun toPx(shapeSize: Size, density: Density): Float {
                val start = with(density) { source().toPx() }
                val end = destination(destinationCorners())
                val floatingFloor = with(density) { DETACHED_FLOATING_CORNER_FLOOR_DP.toPx() }
                return resolveDetachedContainerCornerRadiusPx(
                    sourcePx = start,
                    destinationPx = end,
                    open = open.value,
                    floatingFloorPx = floatingFloor,
                )
            }
        }
    return AbsoluteRoundedCornerShape(
        topLeft = corner({ origin.topRadius }) { it.topLeft },
        topRight = corner({ origin.topRadius }) { it.topRight },
        bottomRight = corner({ origin.bottomRadius }) { it.bottomRight },
        bottomLeft = corner({ origin.bottomRadius }) { it.bottomLeft },
    )
}
