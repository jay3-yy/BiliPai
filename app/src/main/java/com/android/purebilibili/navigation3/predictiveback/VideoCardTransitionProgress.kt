package com.android.purebilibili.navigation3.predictiveback

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import com.android.purebilibili.core.ui.transition.VideoCardMorphFrame
import com.android.purebilibili.core.ui.transition.VideoCardMorphPhysics
import com.android.purebilibili.core.ui.transition.VideoCardMorphScale
import com.android.purebilibili.core.ui.transition.VideoCardMorphSpringSet
import com.android.purebilibili.core.ui.transition.VideoCardMorphSprings
import com.android.purebilibili.core.ui.transition.VideoCardTransitionSettleState
import com.android.purebilibili.core.ui.transition.VideoHeroMotionSpec
import com.android.purebilibili.core.ui.transition.resolveVideoCardMorphScale
import com.android.purebilibili.core.ui.transition.resolveVideoHeroLandingScale
import com.android.purebilibili.navigation3.landingVelocity
import top.yukonga.miuix.kmp.nav.transition.NavMotion
import top.yukonga.miuix.kmp.nav.transition.NavRole
import top.yukonga.miuix.kmp.nav.transition.NavSettle
import top.yukonga.miuix.kmp.nav.transition.NavSettlePhase
import top.yukonga.miuix.kmp.nav.transition.NavSettleSpec
import top.yukonga.miuix.kmp.nav.transition.NavTransition
import top.yukonga.miuix.kmp.nav.transition.NavTransitionScope

internal enum class MiuixVideoCardContentScale {
    /** Home dual-column / stacked cards: media fills card width, pinned to top. */
    FillWidthTop,
    /** Fullscreen, side-by-side, or square-ish morphs: cover scale about center. */
    CropCenter,
}

internal data class MiuixVideoCardContentCompensation(
    val scaleX: Float,
    val scaleY: Float,
    val transformOrigin: TransformOrigin,
)

internal data class MiuixVideoCardInverseScale(
    val scaleX: Float,
    val scaleY: Float,
)

/** Video-to-video transitions extend the black player/window canvas into the scale gap. */
internal fun resolveMiuixVideoCardBackingColor(sourceRoute: String?, surface: Color): Color =
    if (sourceRoute?.substringBefore('?')?.startsWith("video/") == true) Color.Black else surface

/** Top entry depth is 0 at rest and moves toward -1 while returning. */
internal fun resolveMiuixVideoCardDepthProgress(relativeDepth: Float): Float =
    topProgress(relativeDepth)

internal fun resolveMiuixVideoCardOuterScale(sourceScale: Float, depth: Float, landingScale: Float): Float {
    val source = sourceScale.coerceIn(0.05f, 1f)
    return source + (1f - source) * depth.coerceIn(0f, 1f) - source * (1f - landingScale)
}

/** 形变与内容补偿必须读取同一组宽高，避免高度改变后仍按旧宽度重建来源像素。 */
internal fun resolveMiuixVideoCardOuterScales(
    sourceScaleX: Float,
    sourceScaleY: Float,
    depth: Float,
    landingScale: Float,
    contentScale: MiuixVideoCardContentScale = MiuixVideoCardContentScale.FillWidthTop,
): VideoCardMorphScale {
    if (contentScale == MiuixVideoCardContentScale.CropCenter) return VideoCardMorphScale(
        resolveMiuixVideoCardOuterScale(sourceScaleX, depth, landingScale),
        resolveMiuixVideoCardOuterScale(sourceScaleY, depth, landingScale),
    )
    val scale = resolveVideoCardMorphScale(sourceScaleX, sourceScaleY, depth)
    return VideoCardMorphScale(
        scale.x - sourceScaleX * (1f - landingScale),
        scale.y - sourceScaleY * (1f - landingScale),
    )
}

internal fun resolveMiuixVideoCardContentCompensation(
    outerScaleX: Float,
    outerScaleY: Float,
    contentScale: MiuixVideoCardContentScale,
): MiuixVideoCardContentCompensation {
    val safeOuterScaleX = outerScaleX.coerceAtLeast(0.01f)
    val safeOuterScaleY = outerScaleY.coerceAtLeast(0.01f)
    val uniformScale = when (contentScale) {
        MiuixVideoCardContentScale.FillWidthTop -> safeOuterScaleX
        MiuixVideoCardContentScale.CropCenter -> maxOf(safeOuterScaleX, safeOuterScaleY)
    }
    return MiuixVideoCardContentCompensation(
        scaleX = uniformScale / safeOuterScaleX,
        scaleY = uniformScale / safeOuterScaleY,
        transformOrigin = when (contentScale) {
            MiuixVideoCardContentScale.FillWidthTop -> TransformOrigin(0.5f, 0f)
            MiuixVideoCardContentScale.CropCenter -> TransformOrigin.Center
        },
    )
}

internal fun resolveMiuixVideoCardInverseScale(
    sourceScaleX: Float,
    outerScaleX: Float,
    outerScaleY: Float,
): MiuixVideoCardInverseScale {
    val compensation = resolveMiuixVideoCardContentCompensation(
        outerScaleX = outerScaleX,
        outerScaleY = outerScaleY,
        contentScale = MiuixVideoCardContentScale.FillWidthTop,
    )
    val sourcePixelScale = outerScaleX / sourceScaleX.coerceAtLeast(0.01f)
    return MiuixVideoCardInverseScale(
        scaleX = sourcePixelScale / (outerScaleX * compensation.scaleX).coerceAtLeast(0.01f),
        scaleY = sourcePixelScale / (outerScaleY * compensation.scaleY).coerceAtLeast(0.01f),
    )
}

internal fun resolveMiuixVideoCardInverseScaleForDepth(
    sourceScaleX: Float,
    sourceScaleY: Float,
    depth: Float,
    autoReturning: Boolean = false,
): MiuixVideoCardInverseScale {
    val morph = depth.coerceIn(0f, 1f)
    val landingScale = resolveVideoHeroLandingScale(morph, autoReturning)
    val scale = resolveMiuixVideoCardOuterScales(sourceScaleX, sourceScaleY, morph, landingScale)
    return resolveMiuixVideoCardInverseScale(
        sourceScaleX = sourceScaleX,
        outerScaleX = scale.x,
        outerScaleY = scale.y,
    )
}

/** Deferred bridge to the top video entry's live Miuix navigation driver. */
internal class MiuixVideoCardTransitionProgress(
    private val durationScaleProvider: () -> Float = { 1f },
    private val springSetProvider: () -> VideoCardMorphSpringSet = { VideoCardMorphSprings.default },
) {
    private var topScope: NavTransitionScope? by mutableStateOf(null)
    private val gestureInProgress by derivedStateOf(structuralEqualityPolicy()) {
        topScope?.let {
            !isCoveredOrRevealedParent(it) && it.gesture != null && it.settle == null
        } == true
    }
    private val settleState by derivedStateOf(structuralEqualityPolicy()) { resolveSettleState() }
    private val returnProgress = VideoCardReturnProgress()
    private var physics = VideoCardMorphPhysics()

    private var spatialFrameSequence = Long.MIN_VALUE
    private var spatialScope: NavTransitionScope? = null
    private var spatialSettle: NavSettle? = null
    private var spatialElapsedNanos = Long.MIN_VALUE
    private var spatialDriver = Float.NaN
    private var spatialResult = VideoCardMorphFrame.at(0f)

    fun spatialFrame(scope: NavTransitionScope): VideoCardMorphFrame {
        val driver = visualDepthMemoized(scope)
        if (isCoveredOrRevealedParent(scope)) {
            return VideoCardMorphFrame.at(1f)
        }
        val settle = scope.settle
        val elapsedNanos = settle?.elapsedNanos ?: 0L
        if (spatialFrameSequence == localFrameSequence && spatialScope === scope &&
            spatialSettle === settle && spatialElapsedNanos == elapsedNanos && spatialDriver == driver
        ) return spatialResult
        spatialFrameSequence = localFrameSequence
        spatialScope = scope
        spatialSettle = settle
        spatialElapsedNanos = elapsedNanos
        spatialDriver = driver
        val durationScale = durationScaleProvider()
        if (durationScale <= 0f) {
            spatialResult = VideoCardMorphFrame.at(driver)
            return spatialResult
        }
        spatialResult = physics.sample(
            driverDepth = driver,
            settlement = settle,
            targetDepth = if (settle?.phase == NavSettlePhase.Cancel) 1f
            else if (scope.role == NavRole.Outgoing || settle?.phase == NavSettlePhase.Commit) 0f else 1f,
            elapsedNanos = (elapsedNanos.toDouble() / durationScale.toDouble()).toLong(),
            gestureActive = scope.gesture != null && settle == null,
            frameNanos = System.nanoTime(),
            durationScale = durationScale,
            springs = springSetProvider(),
            releaseVelocity = settle?.releaseVelocity ?: Float.NaN,
        )
        return spatialResult
    }

    fun effectsDepthOrNull(): Float? = topScope?.let { spatialFrame(it).effects }

    fun maskDepthOrNull(): Float? = topScope?.let { spatialFrame(it).mask }

    private var lastDepthScope: NavTransitionScope? = null
    private var lastDepthSettle: NavSettle? = null
    private var lastDepthGestureProgress: Float? = null
    private var lastDepthRelativeDepth: Float = Float.NaN
    private var lastDepthRole: NavRole? = null
    private var lastDepthFrame: Long = Long.MIN_VALUE
    private var lastDepthValue: Float = 0f

    private fun isCoveredOrRevealedParent(scope: NavTransitionScope): Boolean =
        scope.relativeDepth >= 0f && scope.role != NavRole.Outgoing

    private var localFrameSequence: Long = 0L

    internal fun advanceTransitionFrame() {
        localFrameSequence += 1L
    }

    fun visualDepthMemoized(scope: NavTransitionScope): Float {
        if (
            lastDepthFrame == localFrameSequence &&
            lastDepthScope === scope &&
            lastDepthSettle === scope.settle &&
            lastDepthGestureProgress == scope.gesture?.progress &&
            lastDepthRelativeDepth == scope.relativeDepth &&
            lastDepthRole == scope.role
        ) {
            return lastDepthValue
        }
        val value = visualDepth(scope)
        lastDepthScope = scope
        lastDepthSettle = scope.settle
        lastDepthGestureProgress = scope.gesture?.progress
        lastDepthRelativeDepth = scope.relativeDepth
        lastDepthRole = scope.role
        lastDepthFrame = localFrameSequence
        lastDepthValue = value
        return value
    }

    fun visualDepth(scope: NavTransitionScope): Float {
        if (isCoveredOrRevealedParent(scope)) {
            returnProgress.reset()
            return 1f
        }
        val rawReturn = 1f - resolveMiuixVideoCardDepthProgress(scope.relativeDepth)
        val settle = scope.settle
        val gesture = scope.gesture
        val visualReturn = when {
            gesture != null && settle == null && scope.role != NavRole.Outgoing ->
                returnProgress.seek(rawReturn, gesture.progress)
            gesture != null && settle != null &&
                (settle.phase == NavSettlePhase.Commit || settle.phase == NavSettlePhase.Cancel) ->
                returnProgress.settle(
                    rawReturn = rawReturn,
                    gestureProgress = gesture.progress,
                    settlement = settle,
                    committing = settle.phase == NavSettlePhase.Commit,
                )
            else -> returnProgress.follow(rawReturn, gestureActive = gesture != null)
        }
        return (1f - visualReturn).coerceIn(0f, 1f)
    }

    fun bind(scope: NavTransitionScope) {
        when (scope.role) {
            NavRole.Incoming,
            NavRole.Outgoing,
            -> topScope = scope
            NavRole.Top -> if (topScope == null ||
                topScope?.role == NavRole.Top || topScope?.role == NavRole.Covered
            ) {
                topScope = scope
            }
            NavRole.Covered -> Unit
        }
    }

    fun observe(transition: NavTransition): NavTransition = object : NavTransition by transition {
        override fun Modifier.transformEntry(scope: NavTransitionScope): Modifier {
            bind(scope)
            return with(transition) { this@transformEntry.transformEntry(scope) }
        }
    }

    fun clear() {
        lastDepthScope = null
        lastDepthSettle = null
        lastDepthGestureProgress = null
        lastDepthRelativeDepth = Float.NaN
        lastDepthRole = null
        lastDepthFrame = Long.MIN_VALUE
        lastDepthValue = 0f
        topScope = null
        physics = VideoCardMorphPhysics()
        spatialScope = null
        spatialFrameSequence = Long.MIN_VALUE
        returnProgress.reset()
    }

    fun depthOr(fallback: Float): Float = topScope
        ?.let { spatialFrame(it).size }
        ?: fallback.coerceIn(0f, 1f)

    fun isGestureInProgress(): Boolean = gestureInProgress

    fun depthOrNull(): Float? = topScope?.let { spatialFrame(it).size }

    fun landingVelocity(): Float = topScope?.landingVelocity() ?: 0f

    fun releaseVelocity(): Float = topScope?.settle?.releaseVelocity ?: 0f

    fun settleStateOrNull(): VideoCardTransitionSettleState? = settleState

    private fun resolveSettleState(): VideoCardTransitionSettleState? = topScope?.let { scope ->
        when {
            isCoveredOrRevealedParent(scope) -> VideoCardTransitionSettleState.Held
            scope.settle?.phase == NavSettlePhase.Cancel -> VideoCardTransitionSettleState.CancelRestore
            isGestureInProgress() -> VideoCardTransitionSettleState.InteractiveSeek
            scope.role == NavRole.Outgoing && scope.relativeDepth <= -1f -> VideoCardTransitionSettleState.Idle
            scope.settle?.phase == NavSettlePhase.Commit || scope.role == NavRole.Outgoing ->
                VideoCardTransitionSettleState.AutoReturn
            scope.role == NavRole.Incoming -> VideoCardTransitionSettleState.AutoEnter
            else -> VideoCardTransitionSettleState.Held
        }
    }

    fun layoutWidthOr(fallback: Float): Float {
        val w = topScope?.layoutSize?.width?.toFloat() ?: return fallback.coerceAtLeast(1f)
        return w.coerceAtLeast(1f)
    }

    fun layoutHeightOr(fallback: Float): Float {
        val h = topScope?.layoutSize?.height?.toFloat() ?: return fallback.coerceAtLeast(1f)
        return h.coerceAtLeast(1f)
    }

    fun gestureBackProgress(): Float? = topScope?.let { scope ->
        if (!isCoveredOrRevealedParent(scope) && (scope.gesture != null || scope.settle != null)) {
            val morph = visualDepthMemoized(scope)
            (1f - morph).coerceIn(0f, 1f)
        } else {
            null
        }
    }
}

internal fun resolveVideoHeroNavMotion(
    spec: VideoHeroMotionSpec,
    returning: Boolean,
): NavMotion {
    if (spec.reducedMotion) return NavMotion(
        commit = NavSettleSpec.Tween(spec.returnDurationMillis, spec.returnSpatialSpec),
        cancel = NavSettleSpec.Tween(spec.cancelDurationMillis, spec.cancelSpatialSpec),
        programmatic = NavSettleSpec.Tween(spec.enterDurationMillis, spec.enterSpatialSpec),
    )
    val springs = VideoCardMorphSprings.forHeroMotionSpec(spec)
    fun androidx.compose.animation.core.SpringSpec<Float>.nav() = NavSettleSpec.Spring(
        dampingRatio = dampingRatio, stiffness = stiffness, visibilityThreshold = .001f,
    )
    val programmaticSpec = if (
        if (returning) spec.usesExplicitReturnCurveTween else spec.usesExplicitEnterCurveTween
    ) {
        NavSettleSpec.Tween(
            durationMillis = if (returning) spec.returnDurationMillis else spec.enterDurationMillis,
            easing = if (returning) spec.returnSpatialSpec else spec.enterSpatialSpec,
        )
    } else {
        (if (returning) springs.returnLifetime else springs.enterLifetime).nav()
    }
    return NavMotion(
        commit = springs.returnLifetime.nav(),
        cancel = springs.enterLifetime.nav(),
        programmatic = programmaticSpec,
    )
}
