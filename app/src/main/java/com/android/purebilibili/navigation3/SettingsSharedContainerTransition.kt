@file:OptIn(ExperimentalSharedTransitionApi::class, ExperimentalTransitionApi::class)

package com.android.purebilibili.navigation3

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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.android.purebilibili.BuildConfig
import com.android.purebilibili.core.ui.adaptive.MotionTier
import com.android.purebilibili.core.ui.transition.CardMotionTiming
import com.android.purebilibili.core.ui.transition.NavigationLandingAxis
import com.android.purebilibili.core.ui.transition.NavigationReturnLandingImpulse
import com.android.purebilibili.core.ui.transition.VideoCardSharedIdentity
import com.android.purebilibili.core.ui.transition.VideoCardSourceLayout
import com.android.purebilibili.core.ui.transition.cardMotionInnerScale
import com.android.purebilibili.core.ui.transition.navigationBlurBlend
import com.android.purebilibili.core.ui.transition.resolveQuantizedNavigationBlurBlendFrame
import com.android.purebilibili.core.ui.transition.resolveNavigationLandingDominantAxis
import com.android.purebilibili.feature.settings.LocalSettingsContainerSharedScope
import com.android.purebilibili.feature.settings.SettingsSharedContainerOrigin
import com.android.purebilibili.feature.settings.resolveSourceBiasedDepthPivot
import kotlinx.coroutines.flow.collect
import top.yukonga.miuix.kmp.nav.runtime.NavChange
import top.yukonga.miuix.kmp.nav.transition.NavGesture
import top.yukonga.miuix.kmp.nav.transition.NavMotion
import top.yukonga.miuix.kmp.nav.transition.NavSettlePhase
import top.yukonga.miuix.kmp.nav.transition.NavSettleSpec
import top.yukonga.miuix.kmp.nav.transition.NavSwipeEdge
import top.yukonga.miuix.kmp.nav.transition.NavTransition
import top.yukonga.miuix.kmp.nav.transition.NavTransitionScope
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin

private const val SETTINGS_SHARED_DRAW_TAG = "SettingsSharedDraw"
private const val SHARED_CONTAINER_BACKGROUND_ZOOM = 0.10f
private const val SHARED_CONTAINER_VISIBLE_START = 0.001f
private const val SHARED_CONTAINER_FULLY_OPEN = 0.999f
private const val RETURN_OVERLAY_START = 0.48f
private const val VIDEO_COVER_RETURN_START = 0.52f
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
    val scaleDestinationToWidth: Boolean = navigationControlFallback,
    val cardTiming: CardMotionTiming? = null,
    private val returning: () -> Boolean = { false },
) : NavTransition {
    override val preparesEnterFrame = true
    override val handlesOwnClipping = true

    private val timing = cardTiming?.takeIf { navigationControlFallback || it.hasCustomTiming }
    private val enterMotion = timing?.let { sharedCardMotion(it, false) } ?: run {
        val settle = NavSettleSpec.Spring(stiffness = 500f, visibilityThreshold = 0.0005f)
        NavMotion(
            programmatic = settle,
            commit = settle,
            cancel = NavSettleSpec.Spring(stiffness = 700f, visibilityThreshold = 0.0005f),
        )
    }
    private val returnMotion = timing?.let { sharedCardMotion(it, true) }
    override val motion: NavMotion
        get() = if (returnMotion != null && returning()) returnMotion else enterMotion

    override fun scrimFraction(scope: NavTransitionScope): Float = 0f

    override fun Modifier.transformEntry(scope: NavTransitionScope): Modifier =
        navigationBlurBlend {
            val covered = if (scope.relativeDepth.isFinite()) scope.relativeDepth.coerceIn(0f, 1f) else 0f
            val tier = blurMotionTier()
            val lightBackground = pageColor().luminance() > 0.5f
            val density = scope.density.density
            val rhythm = cardTiming?.config?.blurRhythm
            val blurProgress = if (realtimeBlurEnabled && tier != MotionTier.Reduced) {
                resolveSettingsContainerBlurProgress(
                    containerEffectProgress(covered, rhythm?.effectsResponseScale ?: 1f),
                )
            } else 0f
            val contentScale = if (tier != MotionTier.Reduced) {
                1f + SHARED_CONTAINER_BACKGROUND_ZOOM * covered
            } else 1f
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
                contentScale = contentScale,
                scrimAlpha = maxScrimAlpha * containerEffectProgress(covered, rhythm?.maskResponseScale ?: 1f),
                pivotFraction = pivotFraction,
            )
        }
}

@Composable
internal fun SettingsSharedTransitionLayout(enabled: Boolean, content: @Composable () -> Unit) {
    // 保持固定槽位结构：横竖屏切换（如视频上滑全屏导致 settingsPersistentPanes 变化）或
    // 动效开关变化时会动态翻转 enabled，若拆成不同分支会销毁并重建包裹 NavDisplay 的子树，
    // 在交接帧触发 SaveableStateHolder 重复 key 崩溃（Key ... was used multiple times）。
    SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalSettingsContainerSharedScope provides if (enabled) this else null) {
            content()
        }
    }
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
): Float {
    if (!liquidGlassEnabled || lowBlurBudget || motionTier == MotionTier.Reduced) return 0f
    val t = if (open.isFinite()) open.coerceIn(0f, 1f) else return 0f
    if (t <= 0.04f || t >= 0.96f) return 0f
    val edgeRamp = sharedGlassHighlightEnvelope(t)
    return (0.26f * sin(PI * t).toFloat() * edgeRamp).coerceIn(0f, 0.26f)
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

private fun DrawScope.drawSharedContainerGlassRim(
    outline: Outline.Rounded,
    rimAlpha: Float,
    strokeWidthPx: Float,
) {
    if (rimAlpha <= 0.005f) return
    val brush = Brush.verticalGradient(
        0f to Color.White.copy(alpha = rimAlpha),
        0.38f to Color.White.copy(alpha = rimAlpha * 0.42f),
        1f to Color.White.copy(alpha = rimAlpha * 0.14f),
        endY = outline.roundRect.height,
    )
    drawOutline(
        outline = outline,
        brush = brush,
        style = Stroke(width = strokeWidthPx),
    )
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
): VideoCardLayeredOverlayFrame {
    val t = if (open.isFinite()) open.coerceIn(0f, 1f) else 0f
    if (!hasCoverSplit) {
        val base = resolveDeterministicSharedContainerAlpha(
            open = t,
            returning = returning,
            hasSourceOverlay = true,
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
    } else {
        VideoCardLayeredOverlayFrame(
            coverAlpha = 1f - smoothstep(0.24f, VIDEO_COVER_RETURN_START, t),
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
    layerBounds: Rect,
    saveLayerPaint: Paint,
    useSaveLayerForGraphicsLayer: Boolean,
) {
    if (alpha <= 0.001f) return
    if (sourceBitmap != null) {
        drawImage(sourceBitmap, alpha = alpha)
    } else if (sourceLayer != null && !sourceLayer.isReleased) {
        if (useSaveLayerForGraphicsLayer && alpha < 0.999f) {
            sourceLayer.alpha = 1f
            saveLayerPaint.alpha = alpha
            drawContext.canvas.saveLayer(layerBounds, saveLayerPaint)
            try {
                drawLayer(sourceLayer)
            } finally {
                drawContext.canvas.restore()
            }
        } else {
            sourceLayer.alpha = alpha
            drawLayer(sourceLayer)
        }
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
    openFraction: Float,
    useReturnCurve: Boolean,
    layerWidth: Float,
    layerHeight: Float,
    geometry: DeterministicSharedContainerGeometry,
    originColor: Color,
    pageColor: Color,
    sourceBitmap: ImageBitmap?,
    sourceLayer: GraphicsLayer?,
    saveLayerPaint: Paint,
    backingOpacity: Float,
) {
    val layered = resolveVideoCardLayeredOverlayFrame(
        open = openFraction,
        returning = useReturnCurve,
        hasCoverSplit = true,
        isSideBySide = isSideBySide,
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
    val bridgeEnvelope = maxOf(layered.coverAlpha, layered.infoAlpha)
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
    val layerRect = Rect(0f, 0f, layerWidth, layerHeight)
    // 落槽末段（open <= 0.08）与展开初段（open <= 0.04）封面与信息区 alpha 相同且未错位：
    // 单次直画完整源层，避免 ClipOp.Difference 拆分产生接缝或硬件裁剪闪烁。
    if (abs(layered.coverAlpha - layered.infoAlpha) <= 0.005f && layered.coverHeroExpandProgress <= 0.001f) {
        scale(scaleX = uniformScaleX, scaleY = uniformScaleY, pivot = Offset.Zero) {
            drawSourceLayerWithAlpha(
                sourceBitmap = sourceBitmap,
                sourceLayer = sourceLayer,
                alpha = layered.coverAlpha,
                layerBounds = layerRect,
                saveLayerPaint = saveLayerPaint,
                useSaveLayerForGraphicsLayer = false,
            )
        }
        return
    }
    val dualAlphaActive = layered.infoAlpha > 0.001f &&
        layered.coverAlpha > 0.001f &&
        abs(layered.infoAlpha - layered.coverAlpha) > 0.005f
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
                        sourceLayer = sourceLayer,
                        alpha = layered.infoAlpha,
                        layerBounds = positiveInfoRect,
                        saveLayerPaint = saveLayerPaint,
                        useSaveLayerForGraphicsLayer = dualAlphaActive,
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
                        sourceLayer = sourceLayer,
                        alpha = layered.infoAlpha,
                        layerBounds = layerRect,
                        saveLayerPaint = saveLayerPaint,
                        useSaveLayerForGraphicsLayer = dualAlphaActive,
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
                        sourceLayer = sourceLayer,
                        alpha = layered.coverAlpha,
                        layerBounds = coverSrc,
                        saveLayerPaint = saveLayerPaint,
                        useSaveLayerForGraphicsLayer = dualAlphaActive,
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
 */
internal fun resolveDeterministicSharedContainerGeometry(
    source: Rect,
    destinationWidth: Float,
    destinationHeight: Float,
    open: Float,
    scaleDestinationToWidth: Boolean,
    returning: Boolean = false,
    staggerAxes: Boolean = false,
): DeterministicSharedContainerGeometry {
    val w = destinationWidth.coerceAtLeast(1f)
    val h = destinationHeight.coerceAtLeast(1f)
    val axis = resolveSharedContainerAxisProgress(open, returning = returning, staggerAxes = staggerAxes)
    val current = if (!staggerAxes) {
        lerpRect(source, Rect(0f, 0f, w, h), axis.x)
    } else {
        Rect(
            left = source.left * (1f - axis.x),
            top = source.top * (1f - axis.y),
            right = source.right + (w - source.right) * axis.x,
            bottom = source.bottom + (h - source.bottom) * axis.y,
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

internal fun resolveDeterministicSharedContainerAlpha(
    open: Float,
    returning: Boolean,
    hasSourceOverlay: Boolean = true,
    committedReturn: Boolean = false,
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
    // 展开 0..0.22 完整展示来源卡片并遮住加载骨架，0.22..0.50 平滑切到详情页；
    // 返回 1.0..0.48 保持详情实时画面清晰收缩，0.48..0.18 平滑交接回来源卡片，
    // 全程单调收敛落回槽位（无越界过冲与往返闪烁），到达槽位后一次性交还真实卡片。
    val contentAlpha = if (returning) {
        smoothstep(0.18f, RETURN_OVERLAY_START, t)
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
    val morphing = isDeterministicSharedContainerMorphing(
        relativeDepth = scope.relativeDepth,
        isRunning = scope.isRunning,
        isRemoving = scope.isRemoving,
        gestureActive = scope.gesture != null,
    )
    if (!morphing) return false
    val openFraction = (1f + scope.relativeDepth.coerceAtMost(0f)).coerceIn(0f, 1f)
    return bounds.resolveAlphas(scope, openFraction).sourceCardHidden
}

private class DeterministicSharedContainerClipShape : Shape {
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
        val outline = Outline.Rounded(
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
        if (current.matches(tlX, tlY, trX, trY, brX, brY, blX, blY)) return current
        index = 1 - index
        return shapes[index].also { it.update(tlX, tlY, trX, trY, brX, brY, blX, blY) }
    }
}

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
            isDeterministicSharedContainerMorphing(
                relativeDepth = scope.relativeDepth,
                isRunning = scope.isRunning,
                isRemoving = scope.isRemoving,
                gestureActive = scope.gesture != null,
            )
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
    ): DeterministicSharedContainerAlpha {
        val returning = usesReturnCurve(scope, openFraction)
        // 详情已经开始显现时，迟到的来源快照不能把封面和正文切回入场遮罩。
        if (!returning && openFraction > SHARED_CONTAINER_VISIBLE_START && !sourceOverlayAvailable) {
            entryUsesFallback = true
        }
        // 已进入返回交接区才缺失快照时，本次手势沿无快照曲线收尾。
        // 取消回到完整页面后解锁，下一次返回仍可使用重建好的来源。
        val handoffStart = if (origin.coverFractionInSource != null) VIDEO_COVER_RETURN_START else RETURN_OVERLAY_START
        if (returning && openFraction < handoffStart && !sourceOverlayAvailable) {
            returnUsesFallback = true
        }
        val useFallback = if (returning) returnUsesFallback else entryUsesFallback
        val committedReturn = returning && (
            scope.settle?.phase == NavSettlePhase.Commit ||
                (scope.isRemoving && scope.gesture == null && scope.settle?.phase != NavSettlePhase.Cancel)
            )
        return resolveDeterministicSharedContainerAlpha(
            open = openFraction,
            returning = returning,
            hasSourceOverlay = sourceOverlayAvailable && !useFallback,
            committedReturn = committedReturn,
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

private data class SharedContainerSeekSnapshot(
    val fraction: Float,
    val running: Boolean,
    val removing: Boolean,
    val destinationPlaced: Boolean,
)

@Composable
internal fun settingsSharedContainerDestination(
    origin: SettingsSharedContainerOrigin,
    navScope: NavTransitionScope,
    color: Color,
    destinationZIndex: Float = 0f,
    scaleDestinationToWidth: Boolean = false,
    deterministicGeometry: Boolean = false,
    cardTiming: CardMotionTiming? = null,
    wallpaperBacking: Modifier = Modifier,
    liquidGlassEnabled: () -> Boolean = { false },
    lowBlurBudgetForced: () -> Boolean = { false },
    motionTier: () -> MotionTier = { MotionTier.Normal },
    reducedMotion: Boolean = false,
): Modifier {
    val latestScope = rememberUpdatedState(navScope)
    val view = LocalView.current
    val activity = LocalActivity.current
    val isVideoMediaCard = origin.sourceIdentity is VideoCardSharedIdentity ||
        origin.videoCardSourceLayout != null ||
        origin.coverFractionInSource != null
    if (deterministicGeometry) {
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
                val isFreshPush = navScope.change == NavChange.Push && !navScope.isRemoving && navScope.relativeDepth <= 0f
                hasOpened = !isFreshPush && navScope.relativeDepth >= 0f
            }
        }
        DisposableEffect(bounds) {
            origin.sharedBounds = bounds
            onDispose {
                origin.finishNavigationCapture(bounds)
            }
        }
        val dragState = remember(bounds) { SharedContainerDragState() }
        val shapeCache = remember(bounds) { DeterministicSharedContainerShapeCache() }
        val layeredOverlayPaint = remember(bounds) { Paint() }
        return Modifier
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
                val openFraction = (1f + scope.relativeDepth.coerceAtMost(0f)).coerceIn(0f, 1f)
                val morphing = isDeterministicSharedContainerMorphing(
                    relativeDepth = scope.relativeDepth,
                    isRunning = scope.isRunning,
                    isRemoving = scope.isRemoving,
                    gestureActive = scope.gesture != null,
                )
                val useReturnCurve = bounds.usesReturnCurve(scope, openFraction)
                if (!morphing) {
                    dragState.reset()
                    scaleX = 1f
                    scaleY = 1f
                    translationX = 0f
                    translationY = 0f
                    rotationZ = 0f
                    alpha = 1f
                    clip = false
                    shape = RectangleShape
                    return@graphicsLayer
                }
                val sourceRect = bounds.sourceRect(openFraction)
                if (sourceRect == null || sourceRect.width <= 1f || sourceRect.height <= 1f) {
                    dragState.reset()
                    bounds.resolveAlphas(scope, openFraction, sourceOverlayAvailable = false)
                    val returning = useReturnCurve || scope.isRemoving || scope.gesture != null ||
                        scope.change == NavChange.Pop || scope.change is NavChange.MultiPop ||
                        scope.settle?.phase == NavSettlePhase.Commit || scope.settle?.phase == NavSettlePhase.Cancel
                    if (returning && !bounds.returnFallbackReported) {
                        bounds.returnFallbackReported = true
                        val fallbackReason = when {
                            !origin.available -> "source_unavailable"
                            origin.coordinates?.isAttached != true &&
                                origin.capturedHostSize != androidx.compose.ui.unit.IntSize(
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
                    return@graphicsLayer
                }
                val staggerAxes = shouldStaggerSharedContainerAxes(sourceRect, isVideoMediaCard = isVideoMediaCard)
                val geometry = resolveDeterministicSharedContainerGeometry(
                    source = sourceRect,
                    destinationWidth = size.width,
                    destinationHeight = size.height,
                    open = openFraction,
                    scaleDestinationToWidth = scaleDestinationToWidth,
                    returning = useReturnCurve,
                    staggerAxes = staggerAxes,
                )
                val dragOffset = dragState.sample(
                    gesture = scope.gesture,
                    settlePhase = scope.settle?.phase,
                    openFraction = openFraction,
                    hostWidthPx = size.width,
                    hostHeightPx = size.height,
                    density = this.density,
                    reducedMotion = reducedMotion || motionTier() == MotionTier.Reduced,
                )
                val alphas = bounds.resolveAlphas(scope, openFraction)
                transformOrigin = TransformOrigin(0f, 0f)
                scaleX = geometry.outerScaleX
                scaleY = geometry.outerScaleY
                translationX = geometry.translationX + dragOffset.translationX
                translationY = geometry.translationY + dragOffset.translationY
                rotationZ = dragOffset.rotationZ
                alpha = alphas.containerAlpha
                val needsClip = openFraction < SHARED_CONTAINER_FULLY_OPEN
                clip = needsClip
                if (!needsClip) {
                    shape = RectangleShape
                } else {
                    val corners = bounds.destinationCorners
                    val startTopPx = origin.topRadius.toPx()
                    val startBottomPx = origin.bottomRadius.toPx()
                    val floatingFloorPx = DETACHED_FLOATING_CORNER_FLOOR_DP.toPx()
                    shape = shapeCache.resolve(
                        tlPx = resolveDetachedContainerCornerRadiusPx(startTopPx, corners.topLeft, openFraction, floatingFloorPx),
                        trPx = resolveDetachedContainerCornerRadiusPx(startTopPx, corners.topRight, openFraction, floatingFloorPx),
                        brPx = resolveDetachedContainerCornerRadiusPx(startBottomPx, corners.bottomRight, openFraction, floatingFloorPx),
                        blPx = resolveDetachedContainerCornerRadiusPx(startBottomPx, corners.bottomLeft, openFraction, floatingFloorPx),
                        outerScaleX = geometry.outerScaleX,
                        outerScaleY = geometry.outerScaleY,
                    )
                }
            }
            .then(wallpaperBacking)
            .drawWithContent {
                val scope = latestScope.value
                val openFraction = (1f + scope.relativeDepth.coerceAtMost(0f)).coerceIn(0f, 1f)
                val morphing = isDeterministicSharedContainerMorphing(
                    relativeDepth = scope.relativeDepth,
                    isRunning = scope.isRunning,
                    isRemoving = scope.isRemoving,
                    gestureActive = scope.gesture != null,
                )
                if (!morphing) {
                    bounds.usesReturnCurve(scope, openFraction)
                    drawContent()
                    return@drawWithContent
                }
                val sourceRect = bounds.sourceRect(openFraction)
                val hasValidSource = sourceRect != null && sourceRect.width > 1f && sourceRect.height > 1f
                val useReturnCurve = bounds.usesReturnCurve(scope, openFraction)
                val sourceLayer = origin.capturedSourceLayer
                val sourceBitmap = origin.capturedSourceBitmap
                val layerWidth = origin.capturedSourceLayerWidth
                val layerHeight = origin.capturedSourceLayerHeight
                val alphas = bounds.resolveAlphas(
                    scope, openFraction, hasValidSource && origin.hasActiveSourceOverlay(bounds),
                )
                val hasActiveSourceOverlay = alphas.sourceOverlayAlpha > 0f
                // 贴近落槽交接帧（containerAlpha == 0f）跳过飞行壳底色与源层绘制，避免与刚显形的真卡双层叠加；
                // 极近落位区（0.025..0.18）提前平滑退去垫底色，消除动态透明信息区与液态玻璃卡片落槽前的底色跳变。
                val skipGroundedOverlay = alphas.containerAlpha <= 0.001f
                val backingOpacity = sharedContainerBackingOpacity(
                    openFraction, liquidGlassEnabled(), lowBlurBudgetForced(), motionTier(),
                )
                if (openFraction < SHARED_CONTAINER_FULLY_OPEN && hasValidSource && !skipGroundedOverlay) {
                    val backingAlpha = if (hasActiveSourceOverlay) {
                        smoothstep(SHARED_CONTAINER_LANDING_TRIGGER_OPEN, 0.18f, openFraction)
                    } else 1f
                    if (backingAlpha > 0.001f) {
                        val backingColor = resolveSettingsContainerBackingColor(
                            originColor = origin.color,
                            pageColor = color,
                            open = openFraction,
                            returning = useReturnCurve,
                        )
                        val effectiveAlpha = backingColor.alpha * backingAlpha * backingOpacity
                        if (effectiveAlpha > 0.001f) {
                            drawRect(backingColor.copy(alpha = effectiveAlpha))
                        }
                    }
                }
                drawContent()
                if (hasValidSource && !skipGroundedOverlay) {
                    val staggerAxes = shouldStaggerSharedContainerAxes(sourceRect, isVideoMediaCard = isVideoMediaCard)
                    val geometry = resolveDeterministicSharedContainerGeometry(
                        source = sourceRect,
                        destinationWidth = size.width,
                        destinationHeight = size.height,
                        open = openFraction,
                        scaleDestinationToWidth = scaleDestinationToWidth,
                        returning = useReturnCurve,
                        staggerAxes = staggerAxes,
                    )
                    val coverFraction = if (isVideoMediaCard) origin.coverFractionInSource else null
                    if (coverFraction != null && alphas.useSourceSnapshot && layerWidth > 1f && layerHeight > 1f) {
                        drawLayeredVideoCardSourceOverlay(
                            coverFraction = coverFraction,
                            isSideBySide = origin.videoCardSourceLayout == VideoCardSourceLayout.SIDE_BY_SIDE &&
                                isSideBySideHeroCoverExpandEligible(size.width, size.height),
                            openFraction = openFraction,
                            useReturnCurve = useReturnCurve,
                            layerWidth = layerWidth,
                            layerHeight = layerHeight,
                            geometry = geometry,
                            originColor = origin.color,
                            pageColor = color,
                            sourceBitmap = sourceBitmap,
                            sourceLayer = sourceLayer,
                            saveLayerPaint = layeredOverlayPaint,
                            backingOpacity = backingOpacity,
                        )
                    } else if (alphas.sourceOverlayAlpha > 0.001f) {
                        val uniformScaleX = size.width / layerWidth
                        val uniformScaleY = (geometry.outerScaleX / geometry.outerScaleY) * uniformScaleX
                        // 交接中段容器仍高于等宽缩放后的源卡：在源卡底边向下铺柔和底色渐变，
                        // 承接源卡底角并遮住下方残余的详情列表，消除硬横线断层；贴近落槽时自动收零。
                        val sourceBottomY = (layerHeight * uniformScaleY).coerceIn(0f, size.height)
                        val remainingHeight = size.height - sourceBottomY
                        if (remainingHeight > 1f) {
                            val bridgeAlpha = smoothstep(0.001f, 0.12f, openFraction) * alphas.sourceOverlayAlpha
                            if (bridgeAlpha > 0.001f) {
                                val featherPx = minOf(sourceBottomY * 0.18f, remainingHeight * 0.65f, 48.dp.toPx())
                                val bridgeTop = (sourceBottomY - featherPx).coerceAtLeast(0f)
                                val bridgeColor = lerp(origin.color, color, openFraction)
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
                    val rimAlpha = resolveSharedContainerGlassRimAlpha(
                        open = openFraction,
                        liquidGlassEnabled = liquidGlassEnabled(),
                        lowBlurBudget = lowBlurBudgetForced(),
                        motionTier = motionTier(),
                    )
                    if (rimAlpha > 0.005f && openFraction < SHARED_CONTAINER_FULLY_OPEN) {
                        val corners = bounds.destinationCorners
                        val startTopPx = origin.topRadius.toPx()
                        val startBottomPx = origin.bottomRadius.toPx()
                        val floatingFloorPx = DETACHED_FLOATING_CORNER_FLOOR_DP.toPx()
                        val screenWidth = (size.width * geometry.outerScaleX).coerceAtLeast(1f)
                        val screenHeight = (size.height * geometry.outerScaleY).coerceAtLeast(1f)
                        val maxCorner = minOf(screenWidth, screenHeight) * 0.5f
                        val tl = resolveDetachedContainerCornerRadiusPx(startTopPx, corners.topLeft, openFraction, floatingFloorPx).coerceIn(0f, maxCorner)
                        val tr = resolveDetachedContainerCornerRadiusPx(startTopPx, corners.topRight, openFraction, floatingFloorPx).coerceIn(0f, maxCorner)
                        val br = resolveDetachedContainerCornerRadiusPx(startBottomPx, corners.bottomRight, openFraction, floatingFloorPx).coerceIn(0f, maxCorner)
                        val bl = resolveDetachedContainerCornerRadiusPx(startBottomPx, corners.bottomLeft, openFraction, floatingFloorPx).coerceIn(0f, maxCorner)
                        val screenOutline = Outline.Rounded(
                            RoundRect(
                                rect = Rect(0f, 0f, screenWidth, screenHeight),
                                topLeft = CornerRadius(tl, tl),
                                topRight = CornerRadius(tr, tr),
                                bottomRight = CornerRadius(br, br),
                                bottomLeft = CornerRadius(bl, bl),
                            ),
                        )
                        // 逆缩放还原至 1:1 屏幕像素坐标系绘制描边，保证扁宽胶囊四边恒为均匀 0.75dp，
                        // 杜绝非等比缩放导致左右竖边变粗闪烁。
                        scale(
                            scaleX = 1f / geometry.outerScaleX,
                            scaleY = 1f / geometry.outerScaleY,
                            pivot = Offset.Zero,
                        ) {
                            drawSharedContainerGlassRim(
                                outline = screenOutline,
                                rimAlpha = rimAlpha,
                                strokeWidthPx = 0.75.dp.toPx(),
                            )
                        }
                    }
                }
            }
            .graphicsLayer {
                val scope = latestScope.value
                val openFraction = (1f + scope.relativeDepth.coerceAtMost(0f)).coerceIn(0f, 1f)
                val morphing = isDeterministicSharedContainerMorphing(
                    relativeDepth = scope.relativeDepth,
                    isRunning = scope.isRunning,
                    isRemoving = scope.isRemoving,
                    gestureActive = scope.gesture != null,
                )
                if (!morphing) {
                    scaleX = 1f
                    scaleY = 1f
                    alpha = 1f
                    return@graphicsLayer
                }
                val sourceRect = bounds.sourceRect(openFraction)
                if (sourceRect == null || sourceRect.width <= 1f || sourceRect.height <= 1f) {
                    scaleX = 1f
                    scaleY = 1f
                    alpha = 1f
                    return@graphicsLayer
                }
                val useReturnCurve = bounds.usesReturnCurve(scope, openFraction)
                val staggerAxes = shouldStaggerSharedContainerAxes(sourceRect, isVideoMediaCard = isVideoMediaCard)
                val geometry = resolveDeterministicSharedContainerGeometry(
                    source = sourceRect,
                    destinationWidth = size.width,
                    destinationHeight = size.height,
                    open = openFraction,
                    scaleDestinationToWidth = scaleDestinationToWidth,
                    returning = useReturnCurve,
                    staggerAxes = staggerAxes,
                )
                val alphas = bounds.resolveAlphas(scope, openFraction)
                transformOrigin = geometry.innerTransformOrigin
                val lift = cardTiming?.let { cardMotionInnerScale(it.config, openFraction) } ?: 1f
                scaleX = geometry.innerScaleX * lift
                scaleY = geometry.innerScaleY * lift
                alpha = alphas.contentAlpha
            }
    }
    val state = remember(origin) {
        val isFreshPush = navScope.change == NavChange.Push && !navScope.isRemoving && navScope.relativeDepth <= 0f
        SeekableTransitionState(!isFreshPush && navScope.relativeDepth >= 0f)
    }
    val transition = rememberTransition(state, label = "Settings container")
    val originVisibility = transition.settingsVisibilityScope("Settings row", visibleWhenOpen = false)
    val pageVisibility = transition.settingsVisibilityScope("Settings page", visibleWhenOpen = true)
    val open = transition.animateFloat(
        transitionSpec = { tween(SETTINGS_CONTAINER_DURATION_MILLIS, easing = LinearEasing) },
        label = "Settings container openness",
    ) { if (it) 1f else 0f }
    val bounds = remember(origin, originVisibility, pageVisibility, open, transition, scaleDestinationToWidth) {
        SettingsSharedContainerBounds(
            origin,
            destinationZIndex,
            originVisibility,
            pageVisibility,
            open,
            latestScope,
            transition,
            scaleDestinationToWidth = scaleDestinationToWidth,
            deterministicGeometry = false,
        )
    }
    DisposableEffect(bounds) {
        origin.sharedBounds = bounds
        if (bounds.traceDraw) bounds.trace("attach") { "owner=${origin.owner}" }
        onDispose {
            origin.finishNavigationCapture(bounds)
        }
    }
    LaunchedEffect(state, bounds) {
        snapshotFlow {
            val scope = latestScope.value
            val fraction = (1f + scope.relativeDepth).coerceIn(0f, 1f)
            SharedContainerSeekSnapshot(
                fraction = fraction,
                running = scope.isRunning,
                removing = scope.isRemoving,
                destinationPlaced = bounds.destinationPlaced,
            )
        }.collect { (fraction, running, removing, destinationPlaced) ->
            if (fraction >= SHARED_CONTAINER_FULLY_OPEN && !removing) {
                bounds.hasOpened = true
                bounds.landingDispatched = false
            }
            when {
                !running && fraction == 1f && !removing -> state.snapTo(true)
                !running && fraction == 0f && removing -> state.snapTo(false)
                // 两端就位后先让共享转场在来源位置接管绘制，再跟随导航进度展开。
                destinationPlaced && (fraction < 1f || state.currentState != state.targetState) ->
                    state.seekTo(if (state.currentState) 1f - fraction else fraction, !state.currentState)
            }
        }
    }
    return Modifier
        .onGloballyPositioned {
            // 取目标页面的布局边界；共享叠层中每帧变化的矩形只负责裁剪插值。
            bounds.destinationCorners = resolveWindowCornerRadii(
                view,
                Rect(it.positionInWindow(), it.size.toSize()),
                isInMultiWindow = activity?.isInMultiWindowMode == true,
            )
        }
        .then(
            settingsSharedContainerBounds(
                bounds = bounds,
                pageColor = color,
                wallpaperBacking = wallpaperBacking,
                liquidGlassEnabled = liquidGlassEnabled,
                lowBlurBudgetForced = lowBlurBudgetForced,
                motionTier = motionTier,
            ),
        )
}

@Composable
private fun Transition<Boolean>.settingsVisibilityScope(
    label: String,
    visibleWhenOpen: Boolean,
): AnimatedVisibilityScope {
    val visibility = createChildTransition(label) { open ->
        if (open == visibleWhenOpen) EnterExitState.Visible else EnterExitState.PreEnter
    }
    return remember(visibility) {
        object : AnimatedVisibilityScope {
            override val transition = visibility
        }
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

@Composable
internal fun settingsSharedContainerBounds(
    bounds: SettingsSharedContainerBounds?,
    pageColor: Color? = null,
    wallpaperBacking: Modifier = Modifier,
    liquidGlassEnabled: () -> Boolean = { false },
    lowBlurBudgetForced: () -> Boolean = { false },
    motionTier: () -> MotionTier = { MotionTier.Normal },
): Modifier {
    if (bounds == null) return Modifier
    val origin = bounds.origin
    val source = pageColor == null
    if (bounds.deterministicGeometry) {
        return Modifier
    }
    val sharedScope = LocalSettingsContainerSharedScope.current ?: return Modifier
    val transition = bounds.transition ?: return Modifier
    val visibilityScope = (if (source) bounds.sourceVisibility else bounds.pageVisibility) ?: return Modifier
    return with(sharedScope) {
        val config = remember(origin) {
            object : SharedTransitionScope.SharedContentConfig {
                override val SharedTransitionScope.SharedContentState.isEnabled: Boolean
                    get() = origin.available

                override val shouldKeepEnabledForOngoingAnimation: Boolean
                    get() = false
            }
        }
        val sharedContent = rememberSharedContentState(key = bounds, config = config)
        val isMorphing = transition.currentState != transition.targetState
        val side = if (source) "row" else "page"
        // 底色、页面和来源内容在共享叠层里使用同一组物理圆角。
        val clip = remember(bounds, sharedScope) { OverlayClip(bounds.clipShape) }
        val overlayClip = if (bounds.traceDraw) {
            val container = bounds
            object : SharedTransitionScope.OverlayClip {
                override fun getClipPath(
                    sharedContentState: SharedTransitionScope.SharedContentState,
                    bounds: Rect,
                    layoutDirection: LayoutDirection,
                    density: Density,
                ): Path? {
                    container.trace("overlay_clip") { "side=$side rect=$bounds" }
                    return clip.getClipPath(sharedContentState, bounds, layoutDirection, density)
                }
            }
        } else clip
        // 先让关闭态的来源节点完成布局，Compose 才能从点击行采样上一帧边界。
        val sharedModifier = if (source || bounds.sourcePlaced) {
            Modifier.onGloballyPositioned {
                if (source) bounds.sourcePlaced = true else bounds.destinationPlaced = true
            }.sharedBounds(
                sharedContentState = sharedContent,
                animatedVisibilityScope = visibilityScope,
                enter = EnterTransition.None,
                exit = ExitTransition.None,
                // 导航进度已经包含缓动和松手的弹簧，边界只按这个进度取样。
                boundsTransform = { _, _ -> tween(SETTINGS_CONTAINER_DURATION_MILLIS, easing = LinearEasing) },
                resizeMode = if (source) RemeasureToBounds else if (bounds.scaleDestinationToWidth) {
                    scaleToBounds(ContentScale.FillWidth, Alignment.TopCenter)
                } else {
                    scaleToBounds(ContentScale.None, Alignment.TopStart)
                },
                clipInOverlayDuringTransition = overlayClip,
                // 已落位的父容器留在页面层，避免二级设置转场把父页一同抬入叠层。
                renderInOverlayDuringTransition = isMorphing,
                // 页面叠层承载底色，来源文字在同一轮廓内从它上方退场。
                // 相同 zIndex 的叠放次序是隐式的，多级同时返回时按栈深度显式排序：
                // 深层容器盖住浅层容器，每层来源文字再压在自己的容器之上。
                zIndexInOverlay = if (source) bounds.destinationZIndex + 0.5f else bounds.destinationZIndex,
            )
        } else Modifier
        val beforeShared = if (bounds.traceDraw) {
            Modifier.drawWithContent {
                bounds.trace("before_shared") {
                    "side=$side size=$size match=${sharedContent.isMatchFound} active=$isTransitionActive"
                }
                drawContent()
            }
        } else Modifier
        val afterShared = if (bounds.traceDraw) {
            Modifier.drawWithContent {
                bounds.trace("content_record") { "side=$side size=$size" }
                drawContent()
            }
        } else Modifier
        // 来源按原行尺寸测量。缩放在绘制中完成，匹配成立时无需为静止的行切换放置图层。
        val sourceSizing = if (source) {
            Modifier
                .drawWithContent {
                    val sourceWidth = origin.coordinates?.size?.width
                    if (sharedContent.isMatchFound && sourceWidth != null && size.width != sourceWidth.toFloat()) {
                        scale(size.width / sourceWidth, pivot = Offset.Zero) {
                            this@drawWithContent.drawContent()
                        }
                    } else {
                        drawContent()
                    }
                }
                .skipToLookaheadSize { sharedContent.isMatchFound }
        } else Modifier
        beforeShared.then(sharedModifier)
            // 壁纸和渐变底色一同裁在共享容器圆角内，文字淡入时底图仍遮住后方页面。
            .then(wallpaperBacking)
            .then(if (pageColor == null) Modifier else Modifier.drawBehind {
                val open = bounds.open.value
                // 静止在起点时由父页绘制条目底色，避免在原位置再叠一层底色。
                if (open > 0f && isMorphing && isTransitionActive &&
                    sharedContent.isMatchFound && origin.available
                ) {
                    val backing = resolveSettingsContainerBackingColor(
                        originColor = origin.color,
                        pageColor = pageColor,
                        open = open,
                        returning = transition.currentState,
                    )
                    val opacity = sharedContainerBackingOpacity(
                        open, liquidGlassEnabled(), lowBlurBudgetForced(), motionTier(),
                    )
                    val effectiveAlpha = backing.alpha * opacity
                    if (effectiveAlpha > 0.001f) {
                        drawRect(backing.copy(alpha = effectiveAlpha))
                    }
                }
            })
            .then(sourceSizing)
            .graphicsLayer {
                alpha = when {
                    source -> if (sharedContent.isMatchFound && origin.available) {
                        1f - resolveSettingsContainerContentAlpha(bounds.open.value, transition.currentState)
                    } else 1f
                    origin.available -> resolveSettingsContainerContentAlpha(
                        open = bounds.open.value,
                        returning = transition.currentState,
                    )
                    // 来源条目已移出列表时保留返回手势，用淡出交接页面。
                    else -> (1f + bounds.navigationScope.value.relativeDepth).coerceIn(0f, 1f)
                }
                if (bounds.traceDraw) {
                    bounds.trace("content_alpha") { "side=$side alpha=$alpha" }
                }
            }
            .then(afterShared)
    }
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
