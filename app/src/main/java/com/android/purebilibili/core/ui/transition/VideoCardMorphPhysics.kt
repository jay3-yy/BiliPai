package com.android.purebilibili.core.ui.transition

import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sqrt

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
        val scale = if (responseScale.isFinite()) responseScale.coerceIn(0.65f, 2.20f) else 1f
        if (abs(scale - 1f) < 0.001f) return default
        val scaledOpenSize = spec(1.04f, .250f * scale)
        val scaledClosePosition = spec(1f, .275f * scale)
        return VideoCardMorphSpringSet(
            openPosition = spec(1.02f, .215f * scale),
            openSize = scaledOpenSize,
            openCorner = spec(1f, .175f * scale),
            openEffects = spec(1f, .24f * scale),
            openMask = spec(1f, .12f * scale),
            closePosition = scaledClosePosition,
            closeSize = spec(1f, .248f * scale),
            closeCorner = spec(1f, .19f * scale),
            closeEffects = spec(1f, .15f * scale),
            closeMask = spec(1f, .17f * scale),
            enterLifetime = scaledOpenSize,
            returnLifetime = scaledClosePosition,
        )
    }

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

        fun retarget(target: Float, spec: SpringSpec<Float>, initialVelocityOverride: Float = Float.NaN) {
            val rawVelocity = if (initialVelocityOverride.isFinite()) initialVelocityOverride else velocity
            // 关闭提交时对临界阻尼施加与导航驱动一致的防过冲速度下限，防止属性提前越过 0 被硬裁断。
            val seededVelocity = if (target <= 0f && spec.dampingRatio >= 1f && rawVelocity < 0f) {
                val floor = -sqrt(spec.stiffness) * value.coerceAtLeast(0f)
                rawVelocity.coerceAtLeast(floor)
            } else {
                rawVelocity
            }
            animation = TargetBasedAnimation(spec, Float.VectorConverter, value, target, AnimationVector1D(seededVelocity))
            hasGestureVelocity = false
        }
        fun sample(nanos: Long) {
            val active = animation ?: return
            value = active.getValueFromNanos(nanos).coerceIn(0f, 1f)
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
                val handoffVelocity = if (
                    wasGestureActive &&
                    releaseVelocity.isFinite() &&
                    abs(releaseVelocity) > 0.001f
                ) {
                    -releaseVelocity
                } else {
                    Float.NaN
                }
                wasGestureActive = false
                position.retarget(targetDepth, if (opening) springs.openPosition else springs.closePosition, handoffVelocity)
                size.retarget(targetDepth, if (opening) springs.openSize else springs.closeSize, handoffVelocity)
                corner.retarget(targetDepth, if (opening) springs.openCorner else springs.closeCorner, handoffVelocity)
                effects.retarget(targetDepth, if (opening) springs.openEffects else springs.closeEffects, handoffVelocity)
                mask.retarget(targetDepth, if (opening) springs.openMask else springs.closeMask, handoffVelocity)
            }
            position.sample(elapsedNanos)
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
