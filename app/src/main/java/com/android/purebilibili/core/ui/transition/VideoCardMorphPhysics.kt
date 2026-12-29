package com.android.purebilibili.core.ui.transition

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import com.android.purebilibili.core.store.CardTransitionBlurRhythm
import com.android.purebilibili.core.store.CardTransitionCurve
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sqrt

internal const val VIDEO_CARD_CLOSE_POSITION_OVERSHOOT_MAX_DP = 2.5f
private const val VIDEO_CARD_CLOSE_POSITION_MIN_PROGRESS = -0.15f

internal data class VideoCardMorphSpringSet(
    val openPosition: SpringSpec<Float>,
    val openSize: SpringSpec<Float>,
    val openCorner: SpringSpec<Float>,
    val openEffects: SpringSpec<Float>,
    val openMask: SpringSpec<Float>,
    val closePosition: SpringSpec<Float>,
    val closeSize: SpringSpec<Float>,
    val closeCorner: SpringSpec<Float>,
    val closeEffects: SpringSpec<Float>,
    val closeMask: SpringSpec<Float>,
    val enterLifetime: SpringSpec<Float>,
    val returnLifetime: SpringSpec<Float>,
    val openCurveTween: TweenSpec<Float>? = null,
    val closeCurveTween: TweenSpec<Float>? = null,
    val openEffectsTween: TweenSpec<Float>? = null,
    val openMaskTween: TweenSpec<Float>? = null,
    val closeEffectsTween: TweenSpec<Float>? = null,
    val closeMaskTween: TweenSpec<Float>? = null,
    val maxClosePositionOvershootDp: Float = 0f,
)

/** 参数集中在视频开合范围内，不改变其他页面及原生控件的运动。 */
internal object VideoCardMorphSprings {
    // 略微收紧过阻尼尾段，保持单调无过冲的同时让展开更干脆，且位置继续领先尺寸。
    val openPosition = spec(1.02f, .215f)
    val openSize = spec(1.04f, .250f)
    val openCorner = spec(1f, .175f)
    val openEffects = spec(1f, .24f)
    // 遮罩与模糊分通道：临界阻尼避免 1.0 硬截断，同时明显快于模糊（压暗先于模糊）。
    val openMask = spec(1f, .12f)
    // 关闭全部采用临界阻尼：避免甩手返回时属性弹簧提前过冲被 coerceIn(0,1) 硬钉在 0，
    // 造成“卡片先撞墙定格、导航生命周期后卸层”的断档。尺寸略快于位置，形成轻盈的收束入槽节奏。
    val closePosition = spec(1f, .275f)
    val closeSize = spec(1f, .248f)
    val closeCorner = spec(1f, .19f)
    val closeEffects = spec(1f, .15f)
    val closeMask = spec(1f, .17f)

    // 导航 entry 的生命周期与最慢空间通道对齐，单调不早卸也不拖尾。
    val enterLifetime = openSize
    val returnLifetime = closePosition

    val default: VideoCardMorphSpringSet = VideoCardMorphSpringSet(
        openPosition = openPosition,
        openSize = openSize,
        openCorner = openCorner,
        openEffects = openEffects,
        openMask = openMask,
        closePosition = closePosition,
        closeSize = closeSize,
        closeCorner = closeCorner,
        closeEffects = closeEffects,
        closeMask = closeMask,
        enterLifetime = enterLifetime,
        returnLifetime = returnLifetime,
    )

    /** 响应缩放同时覆盖大屏适配与用户过渡速度档位；手机标准档 1.0 直接复用单例。 */
    fun forResponseScale(responseScale: Float): VideoCardMorphSpringSet {
        val scale = if (responseScale.isFinite()) responseScale.coerceIn(0.65f, 2.50f) else 1f
        if (abs(scale - 1f) < 0.001f) return default
        return buildSpringSet(
            openScale = scale,
            closeScale = scale,
            curve = CardTransitionCurve.STANDARD,
        )
    }

    /** 按用户一镜到底预设、曲线、时长、返回比例与散焦节奏生成属性动画集。 */
    fun forHeroMotionSpec(hero: VideoHeroMotionSpec): VideoCardMorphSpringSet {
        val openScale = if (hero.springResponseScale.isFinite()) hero.springResponseScale.coerceIn(0.65f, 2.50f) else 1f
        val closeScale = if (hero.returnSpringResponseScale.isFinite()) hero.returnSpringResponseScale.coerceIn(0.60f, 2.60f) else openScale
        val curve = hero.motionConfig.curve
        val blurRhythm = hero.motionConfig.blurRhythm
        val closeBounce = hero.allowClosePositionBounce &&
            !hero.reducedMotion &&
            !hero.usesExplicitReturnCurveTween &&
            curve != CardTransitionCurve.ELEGANT
        if (
            !closeBounce &&
            !hero.usesExplicitCurveTween && curve == CardTransitionCurve.STANDARD &&
            blurRhythm == CardTransitionBlurRhythm.FOLLOW_PRESET &&
            abs(openScale - 1f) < 0.001f &&
            abs(closeScale - 1f) < 0.001f
        ) {
            return default
        }
        val base = buildSpringSet(
            openScale = openScale,
            closeScale = closeScale,
            curve = curve,
            blurRhythm = blurRhythm,
            allowClosePositionBounce = closeBounce,
        )
        if (!hero.usesExplicitCurveTween) return base
        val enterMs = hero.enterDurationMillis.coerceAtLeast(1)
        val returnMs = hero.returnDurationMillis.coerceAtLeast(1)
        val effectsFactor = blurRhythm.effectsResponseScale
        val maskFactor = blurRhythm.maskResponseScale
        return base.copy(
            openCurveTween = if (hero.usesExplicitEnterCurveTween) tween(
                durationMillis = enterMs,
                easing = hero.enterSpatialSpec,
            ) else null,
            closeCurveTween = if (hero.usesExplicitReturnCurveTween) tween(
                durationMillis = returnMs,
                easing = hero.returnSpatialSpec,
            ) else null,
            // 显式曲线模式下仍保持“压暗先于模糊、返回先清模糊再落位”的光学层次，与卡片主时长及散焦节奏同源缩放。
            openEffectsTween = if (hero.usesExplicitEnterCurveTween) tween(
                durationMillis = (enterMs * 0.92f * effectsFactor).toInt().coerceAtLeast(1),
                easing = hero.enterSpatialSpec,
            ) else null,
            openMaskTween = if (hero.usesExplicitEnterCurveTween) tween(
                durationMillis = (enterMs * 0.55f * maskFactor).toInt().coerceAtLeast(1),
                easing = hero.enterSpatialSpec,
            ) else null,
            closeEffectsTween = if (hero.usesExplicitReturnCurveTween) tween(
                durationMillis = (returnMs * 0.62f * effectsFactor).toInt().coerceAtLeast(1),
                easing = hero.returnSpatialSpec,
            ) else null,
            closeMaskTween = if (hero.usesExplicitReturnCurveTween) tween(
                durationMillis = (returnMs * 0.72f * maskFactor).toInt().coerceAtLeast(1),
                easing = hero.returnSpatialSpec,
            ) else null,
        )
    }

    private fun buildSpringSet(
        openScale: Float,
        closeScale: Float,
        curve: CardTransitionCurve,
        blurRhythm: CardTransitionBlurRhythm = CardTransitionBlurRhythm.FOLLOW_PRESET,
        allowClosePositionBounce: Boolean = false,
    ): VideoCardMorphSpringSet {
        val (openPosDamp, openPosResp, openSizeDamp, openSizeResp) = when (curve) {
            CardTransitionCurve.ELEGANT -> Quad(1.12f, .235f, 1.14f, .265f)
            CardTransitionCurve.SNAPPY -> Quad(1.00f, .195f, 1.00f, .220f)
            CardTransitionCurve.FLUID -> Quad(1.00f, .200f, 1.02f, .260f)
            CardTransitionCurve.STANDARD,
            CardTransitionCurve.LINEAR,
            CardTransitionCurve.CUSTOM_BEZIER -> Quad(1.02f, .215f, 1.04f, .250f)
        }
        // 开启落位微回弹（仅 Miuix 非优雅档）时：尺寸/圆角仍为临界阻尼且先于中心收敛，
        // 仅位置通道采用轻欠阻尼越过槽位后回弹，returnLifetime 保持临界阻尼单调收尾。
        val bounceEnabled = allowClosePositionBounce && curve != CardTransitionCurve.ELEGANT
        val (closePosDamp, closePosResp, closeSizeDamp, closeSizeResp) = if (bounceEnabled) {
            when (curve) {
                CardTransitionCurve.SNAPPY -> Quad(0.76f, .240f, 1.00f, .192f)
                CardTransitionCurve.FLUID -> Quad(0.75f, .280f, 1.00f, .218f)
                CardTransitionCurve.STANDARD,
                CardTransitionCurve.LINEAR,
                CardTransitionCurve.CUSTOM_BEZIER,
                CardTransitionCurve.ELEGANT -> Quad(0.78f, .275f, 1.00f, .215f)
            }
        } else {
            when (curve) {
                CardTransitionCurve.ELEGANT -> Quad(1.08f, .285f, 1.08f, .260f)
                CardTransitionCurve.SNAPPY -> Quad(1.00f, .240f, 1.00f, .218f)
                CardTransitionCurve.FLUID -> Quad(1.00f, .280f, 1.00f, .238f)
                CardTransitionCurve.STANDARD,
                CardTransitionCurve.LINEAR,
                CardTransitionCurve.CUSTOM_BEZIER -> Quad(1.00f, .275f, 1.00f, .248f)
            }
        }
        val returnLifetimeResp = if (bounceEnabled) {
            when (curve) {
                CardTransitionCurve.SNAPPY -> .255f
                CardTransitionCurve.FLUID -> .295f
                else -> .290f
            }
        } else {
            closePosResp
        }
        val effectsDamp = when {
            blurRhythm == CardTransitionBlurRhythm.GENTLE -> 1.08f
            curve == CardTransitionCurve.ELEGANT -> 1.06f
            else -> 1f
        }
        val effectsFactor = blurRhythm.effectsResponseScale
        val maskFactor = blurRhythm.maskResponseScale
        val scaledOpenSize = spec(openSizeDamp, openSizeResp * openScale)
        val scaledClosePosition = spec(closePosDamp, closePosResp * closeScale)
        val scaledReturnLifetime = if (bounceEnabled) {
            spec(1f, returnLifetimeResp * closeScale)
        } else {
            scaledClosePosition
        }
        return VideoCardMorphSpringSet(
            openPosition = spec(openPosDamp, openPosResp * openScale),
            openSize = scaledOpenSize,
            openCorner = spec(1f, .175f * openScale),
            openEffects = spec(effectsDamp, .24f * openScale * effectsFactor),
            openMask = spec(1f, .12f * openScale * maskFactor),
            closePosition = scaledClosePosition,
            closeSize = spec(closeSizeDamp, closeSizeResp * closeScale),
            closeCorner = spec(1f, .19f * closeScale),
            closeEffects = spec(effectsDamp, .15f * closeScale * effectsFactor),
            closeMask = spec(1f, .17f * closeScale * maskFactor),
            enterLifetime = scaledOpenSize,
            returnLifetime = scaledReturnLifetime,
            maxClosePositionOvershootDp = if (bounceEnabled) VIDEO_CARD_CLOSE_POSITION_OVERSHOOT_MAX_DP else 0f,
        )
    }

    private data class Quad(val a: Float, val b: Float, val c: Float, val d: Float)

    private fun spec(damping: Float, response: Float): SpringSpec<Float> =
        AppMotionTokens.folmeSpringSpec<Float>(damping, response).let {
            SpringSpec(it.dampingRatio, it.stiffness, visibilityThreshold = .001f)
        }
}

internal data class VideoCardMorphFrame(
    val position: Float,
    val size: Float,
    val corner: Float,
    val effects: Float,
    val mask: Float,
) {
    companion object {
        fun at(depth: Float) = VideoCardMorphFrame(depth, depth, depth, depth, depth)
    }
}

/**
 * 只在导航已有的帧中采样，不创建协程或帧循环。新目标继承各属性的当前位置及速度；
 * 手势直接移动当前属性，释放后优先衔接导航速度追踪器的平滑初速度继续弹簧落位或恢复。
 */
internal class VideoCardMorphPhysics {
    private class Channel {
        var value = 0f
        var velocity = 0f
        private var hasGestureVelocity = false
        private var animation: TargetBasedAnimation<Float, AnimationVector1D>? = null

        fun retarget(target: Float, spec: AnimationSpec<Float>, initialVelocityOverride: Float = Float.NaN) {
            val rawVelocity = if (initialVelocityOverride.isFinite()) initialVelocityOverride else velocity
            // 关闭提交时对临界阻尼施加与导航驱动一致的防过冲速度下限；欠阻尼位置通道则柔限极端甩手速度，
            // 避免过冲幅度长时间顶在 dp 上限上形成平顶停顿。
            val seededVelocity = if (spec is SpringSpec<Float> && target <= 0f && rawVelocity < 0f) {
                val baseFloor = -sqrt(spec.stiffness) * value.coerceAtLeast(0f)
                val floor = if (spec.dampingRatio >= 1f) baseFloor else baseFloor * 1.35f
                rawVelocity.coerceAtLeast(floor)
            } else {
                rawVelocity
            }
            animation = TargetBasedAnimation(spec, Float.VectorConverter, value, target, AnimationVector1D(seededVelocity))
            hasGestureVelocity = false
        }
        fun sample(nanos: Long, minValue: Float = 0f) {
            val active = animation ?: return
            value = active.getValueFromNanos(nanos).coerceIn(minValue, 1f)
            velocity = active.getVelocityVectorFromNanos(nanos).value
        }
        fun isFinished(nanos: Long): Boolean = animation?.isFinishedFromNanos(nanos) ?: true
        fun seek(delta: Float, seconds: Float) {
            value = (value + delta).coerceIn(0f, 1f)
            if (seconds > 0.0005f) {
                if (abs(delta) > 1e-6f) {
                    val instant = delta / seconds
                    velocity = if (hasGestureVelocity) {
                        velocity * 0.45f + instant * 0.55f
                    } else {
                        instant
                    }
                    hasGestureVelocity = true
                } else if (hasGestureVelocity) {
                    // 高刷屏上触控采样偶发单帧无位移时不直接清零，按短时间常数平滑衰减。
                    velocity *= exp(-seconds / 0.045f)
                    if (abs(velocity) < 0.01f) {
                        velocity = 0f
                        hasGestureVelocity = false
                    }
                }
            } else if (!hasGestureVelocity) {
                velocity = 0f
            }
            animation = null
        }
        fun snap(depth: Float) {
            value = depth
            velocity = 0f
            hasGestureVelocity = false
            animation = null
        }
    }

    private val position = Channel()
    private val size = Channel()
    private val corner = Channel()
    private val effects = Channel()
    private val mask = Channel()
    private var activeSettlement: Any? = null
    private var lastDriver = 0f
    private var lastFrameNanos = 0L
    private var wasGestureActive = false

    /** 属性弹簧继承手势速度，不能用无初速度的导航时钟提前截断它们。 */
    fun isFinished(elapsedNanos: Long): Boolean =
        position.isFinished(elapsedNanos) && size.isFinished(elapsedNanos) &&
            corner.isFinished(elapsedNanos) && effects.isFinished(elapsedNanos) &&
            mask.isFinished(elapsedNanos)

    fun sample(
        driverDepth: Float,
        settlement: Any?,
        targetDepth: Float,
        elapsedNanos: Long,
        gestureActive: Boolean,
        frameNanos: Long,
        durationScale: Float = 1f,
        springs: VideoCardMorphSpringSet = VideoCardMorphSprings.default,
        /** 导航 settle 上报的平滑释放速度（进度/秒，正向指向 pop）；仅在手势→settle 切换时接入。 */
        releaseVelocity: Float = Float.NaN,
    ): VideoCardMorphFrame {
        if (gestureActive) {
            // 先以 Long 求帧间隔，再换算逻辑秒数；不能把绝对纳秒时间转成 Float。
            val seconds = if (lastFrameNanos == 0L) 0f else
                ((frameNanos - lastFrameNanos).toDouble() / 1_000_000_000.0 / durationScale).toFloat()
            val delta = driverDepth - lastDriver
            position.seek(delta, seconds)
            size.seek(delta, seconds)
            corner.seek(delta, seconds)
            effects.seek(delta, seconds)
            mask.seek(delta, seconds)
            activeSettlement = null
            wasGestureActive = true
        } else if (settlement != null) {
            if (activeSettlement !== settlement) {
                activeSettlement = settlement
                val opening = targetDepth > 0f
                // 手势松手切入 settle 且导航驱动给出了非零平滑速度时，转换为 depth 轴速度（正 pop → 负 depth）。
                val fromGesture = wasGestureActive
                val handoffVelocity = if (
                    fromGesture &&
                    releaseVelocity.isFinite() &&
                    abs(releaseVelocity) > 0.001f
                ) {
                    -releaseVelocity
                } else {
                    Float.NaN
                }
                wasGestureActive = false
                val explicitTween = if (!fromGesture) {
                    if (opening) springs.openCurveTween else springs.closeCurveTween
                } else {
                    null
                }
                if (explicitTween != null) {
                    val effectsTween = (if (opening) springs.openEffectsTween else springs.closeEffectsTween) ?: explicitTween
                    val maskTween = (if (opening) springs.openMaskTween else springs.closeMaskTween) ?: explicitTween
                    position.retarget(targetDepth, explicitTween, Float.NaN)
                    size.retarget(targetDepth, explicitTween, Float.NaN)
                    corner.retarget(targetDepth, explicitTween, Float.NaN)
                    effects.retarget(targetDepth, effectsTween, Float.NaN)
                    mask.retarget(targetDepth, maskTween, Float.NaN)
                } else {
                    position.retarget(targetDepth, if (opening) springs.openPosition else springs.closePosition, handoffVelocity)
                    size.retarget(targetDepth, if (opening) springs.openSize else springs.closeSize, handoffVelocity)
                    corner.retarget(targetDepth, if (opening) springs.openCorner else springs.closeCorner, handoffVelocity)
                    effects.retarget(targetDepth, if (opening) springs.openEffects else springs.closeEffects, handoffVelocity)
                    mask.retarget(targetDepth, if (opening) springs.openMask else springs.closeMask, handoffVelocity)
                }
            }
            val allowPositionNegativeOvershoot = targetDepth <= 0f &&
                springs.maxClosePositionOvershootDp > 0f &&
                springs.closePosition.dampingRatio < 1f &&
                springs.closeCurveTween == null
            position.sample(
                elapsedNanos,
                minValue = if (allowPositionNegativeOvershoot) VIDEO_CARD_CLOSE_POSITION_MIN_PROGRESS else 0f,
            )
            size.sample(elapsedNanos)
            corner.sample(elapsedNanos)
            effects.sample(elapsedNanos)
            mask.sample(elapsedNanos)
        } else {
            // 空闲端点也负责清除上次手势速度，避免下一次点击继承旧会话。
            position.snap(driverDepth)
            size.snap(driverDepth)
            corner.snap(driverDepth)
            effects.snap(driverDepth)
            mask.snap(driverDepth)
            activeSettlement = null
            wasGestureActive = false
        }
        lastDriver = driverDepth
        lastFrameNanos = frameNanos
        return VideoCardMorphFrame(position.value, size.value, corner.value, effects.value, mask.value)
    }
}
