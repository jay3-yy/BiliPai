package com.android.purebilibili.navigation3.predictiveback

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.structuralEqualityPolicy
import com.android.purebilibili.core.ui.transition.VideoCardSourceLayout
import com.android.purebilibili.core.ui.transition.VideoCardMorphScale
import com.android.purebilibili.core.ui.transition.VideoCardMorphSpringSet
import com.android.purebilibili.core.ui.transition.VideoCardMorphSprings
import com.android.purebilibili.core.ui.transition.resolveVideoCardMorphScale
import com.android.purebilibili.core.ui.transition.resolveVideoCardMorphCornerRadii
import com.android.purebilibili.core.ui.transition.resolveVideoCardSourceClipRadiusPx
import com.android.purebilibili.navigation3.WindowCornerRadii
import com.android.purebilibili.core.ui.transition.VideoHeroMotionSpec
import com.android.purebilibili.core.ui.transition.VideoHeroMotionTokens
import com.android.purebilibili.core.ui.transition.VideoCardTransitionSettleState
import com.android.purebilibili.core.ui.transition.resolveVideoCardNativeBodyPresence
import com.android.purebilibili.core.ui.transition.resolveVideoHeroMotionSpec
import com.android.purebilibili.core.ui.transition.resolveVideoHeroLandingScale
import kotlin.math.PI
import kotlin.math.sin
import top.yukonga.miuix.kmp.nav.transition.NavMotion
import top.yukonga.miuix.kmp.nav.transition.NavRole
import top.yukonga.miuix.kmp.nav.transition.NavSettle
import top.yukonga.miuix.kmp.nav.transition.NavSettleSpec
import top.yukonga.miuix.kmp.nav.transition.NavTransition
import com.android.purebilibili.navigation3.landingVelocity
import top.yukonga.miuix.kmp.nav.transition.NavTransitionScope
import top.yukonga.miuix.kmp.nav.transition.NavSettlePhase

internal enum class MiuixVideoCardContentScale {
    /** Home dual-column / stacked cards: media fills card width, pinned to top. */
    FillWidthTop,
    /** Fullscreen, side-by-side, or square-ish morphs: cover scale about center. */
    CropCenter,
}

/**
 * Pick entry content compensation from the frozen source layout.
 * Side-by-side related/home single-column rows avoid FillWidthTop's vertical stretch
 * (which reads as "whole page crushed into a thin strip").
 */
internal fun resolveMiuixVideoCardContentScaleForSourceLayout(
    sourceLayout: VideoCardSourceLayout,
    fullscreen: Boolean = false,
): MiuixVideoCardContentScale {
    if (fullscreen) return MiuixVideoCardContentScale.CropCenter
    // FillWidthTop for both STACKED and SIDE_BY_SIDE so inverse-scale landing
    // (1/sourceScale) + outer non-uniform scale maps to the frozen card bounds.
    // CropCenter shifts top-left landing anchors and turns horizontal cards into black strips.
    return when (sourceLayout) {
        VideoCardSourceLayout.SIDE_BY_SIDE,
        VideoCardSourceLayout.STACKED,
        VideoCardSourceLayout.COVER_ONLY,
        -> MiuixVideoCardContentScale.FillWidthTop
    }
}

internal data class MiuixVideoCardContentCompensation(
    val scaleX: Float,
    val scaleY: Float,
    val transformOrigin: TransformOrigin,
)

internal data class MiuixVideoCardClipRadii(
    val radiusX: Float,
    val radiusY: Float,
)

/** Covered-entry treatment, owned by the Miuix navigation boundary, never by page children.
 * 视频开合已对齐联盟引擎（被覆盖页不缩放）；设置容器转场沿用此层次感。 */
internal fun resolveMiuixVideoCardCoveredScale(depth: Float, reducedMotion: Boolean): Float =
    if (reducedMotion) 1f else 1f - 0.03f * depth.coerceIn(0f, 1f)

/** 屏幕上的圆角随来源页后退同步建立，恢复时归零，不在首个缩放帧跳到整角。 */
internal fun resolveMiuixVideoCardCoveredCornerPx(
    depth: Float,
    reducedMotion: Boolean,
    density: Float,
): Float {
    if (reducedMotion) return 0f
    val scale = resolveMiuixVideoCardCoveredScale(depth, reducedMotion)
    return 24f * density * depth.coerceIn(0f, 1f) / scale
}

/** 两份轮廓交替复用，保证 layer 能识别圆角更新，无需逐帧分配 Shape。 */
internal class MiuixVideoCardCoveredShapeCache {
    private val shapes = arrayOf(MiuixVideoCardClipShape(), MiuixVideoCardClipShape())
    private var index = 0

    fun resolve(radiusPx: Float): Shape {
        if (radiusPx <= 0f) return androidx.compose.ui.graphics.RectangleShape
        val current = shapes[index]
        if (current.radiusX == radiusPx) return current
        index = 1 - index
        return shapes[index].also {
            it.radiusX = radiusPx
            it.radiusY = radiusPx
        }
    }
}

/** Video-to-video transitions extend the black player/window canvas into the scale gap. */
internal fun resolveMiuixVideoCardBackingColor(sourceRoute: String?, surface: Color): Color =
    if (sourceRoute?.substringBefore('?')?.startsWith("video/") == true) Color.Black else surface

internal const val MIUIX_VIDEO_CARD_FLOATING_CORNER_DP = 28f

/**
 * 飞行中段的轻量硬件投影（两端归零），改善浅色模式下“白卡飞过白底”的层级分离感。
 */
internal fun resolveMiuixVideoCardShadowElevationPx(
    morphProgress: Float,
    density: Float,
    sourceLayout: VideoCardSourceLayout = VideoCardSourceLayout.COVER_ONLY,
    sourceCornerDp: Int = 16,
    reducedMotion: Boolean = false,
): Float {
    if (reducedMotion || !morphProgress.isFinite() || !density.isFinite() || density <= 0f) return 0f
    val morph = morphProgress.coerceIn(0f, 1f)
    if (morph <= 0.005f || morph >= 0.995f) return 0f
    val envelope = sin(PI.toFloat() * morph)
    val maxDp = if (sourceLayout == VideoCardSourceLayout.SIDE_BY_SIDE && sourceCornerDp == 0) 8f else 14f
    return maxDp * density * envelope
}

internal fun resolveMiuixVideoCardGestureCornerPx(
    sourceCornerPx: Float,
    morphProgress: Float,
    floatingCornerPx: Float,
    fullscreenCornerPx: Float = 0f,
    sourceLayout: VideoCardSourceLayout = VideoCardSourceLayout.COVER_ONLY,
    currentShortSidePx: Float = Float.POSITIVE_INFINITY,
): Float {
    val morph = morphProgress.coerceIn(0f, 1f)
    val source = sourceCornerPx.coerceAtLeast(0f)
    val target = fullscreenCornerPx.coerceAtLeast(0f)
    // 透明横卡没有整卡圆角，封面在独立媒体层裁剪。外壳若鼓起设备圆角，
    // 会只切掉贴着整行左边缘的封面两角，右侧封面圆角却不变。
    if (sourceLayout == VideoCardSourceLayout.SIDE_BY_SIDE && source == 0f && target == 0f) {
        return 0f
    }
    // 带圆角底板的卡片仍使用设备悬浮圆角。
    // 端点和中段斜率均归零，返回同一深度取得同一半径，不跳变或额外套一层设备裁切。
    val floating = floatingCornerPx.coerceAtLeast(0f)
    val u = (if (morph <= .5f) morph * 2f else (morph - .5f) * 2f).coerceIn(0f, 1f)
    val fraction = u * u * (3f - 2f * u)
    val radius = if (morph <= .5f) source + (floating - source) * fraction
        else floating + (target - floating) * fraction
    return radius
        .coerceAtMost(currentShortSidePx.coerceAtLeast(0f) / 2f)
}

/** Top entry depth is 0 at rest and moves toward -1 while returning. */
internal fun resolveMiuixVideoCardDepthProgress(relativeDepth: Float): Float =
    topProgress(relativeDepth)

internal fun shouldUseScaleFreePredictiveBackPreview(
    gestureActive: Boolean,
    settlePhase: NavSettlePhase?,
): Boolean = settlePhase == NavSettlePhase.Cancel ||
    (gestureActive && settlePhase == null)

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

internal data class MiuixVideoCardInverseScale(
    val scaleX: Float,
    val scaleY: Float,
)

/**
 * Inverse of the current outer morph after FillWidthTop compensation.
 *
 * The outer clip and FillWidthTop compensation already produce a uniform width-based
 * scale. Reconstruct source pixels at that SAME scale on both axes. Fitting source height
 * independently to the clip stretches glyphs and inserts space below the cover.
 */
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

/**
 * Keeps the corner circular in screen space while the outer card layer scales non-uniformly.
 * A regular RoundedCornerShape is scaled together with the layer and becomes too small on the
 * compressed axis, which exposes the retained source card near the end of a card return.
 */
internal fun resolveMiuixVideoCardClipRadii(
    sourceCornerPx: Float,
    outerScaleX: Float,
    outerScaleY: Float,
    morphProgress: Float = 0f,
    floatingCornerPx: Float = sourceCornerPx,
    fullscreenCornerPx: Float = 0f,
    sourceLayout: VideoCardSourceLayout = VideoCardSourceLayout.COVER_ONLY,
    currentShortSidePx: Float = Float.POSITIVE_INFINITY,
): MiuixVideoCardClipRadii {
    val physicalRadius = resolveMiuixVideoCardGestureCornerPx(
        sourceCornerPx = sourceCornerPx,
        morphProgress = morphProgress,
        floatingCornerPx = floatingCornerPx,
        fullscreenCornerPx = fullscreenCornerPx,
        sourceLayout = sourceLayout,
        currentShortSidePx = currentShortSidePx,
    )
    return MiuixVideoCardClipRadii(
        radiusX = physicalRadius / outerScaleX.coerceAtLeast(0.01f),
        radiusY = physicalRadius / outerScaleY.coerceAtLeast(0.01f),
    )
}

internal class MiuixVideoCardClipShape(
    var radiusX: Float = 0f,
    var radiusY: Float = 0f,
) : Shape {
    var topLeftRadiusX: Float = Float.NaN
    var topLeftRadiusY: Float = Float.NaN
    var topRightRadiusX: Float = Float.NaN
    var topRightRadiusY: Float = Float.NaN
    var bottomRightRadiusX: Float = Float.NaN
    var bottomRightRadiusY: Float = Float.NaN
    var bottomLeftRadiusX: Float = Float.NaN
    var bottomLeftRadiusY: Float = Float.NaN

    fun setPerCornerRadii(
        topLeftX: Float,
        topLeftY: Float,
        topRightX: Float,
        topRightY: Float,
        bottomRightX: Float,
        bottomRightY: Float,
        bottomLeftX: Float,
        bottomLeftY: Float,
    ) {
        topLeftRadiusX = topLeftX
        topLeftRadiusY = topLeftY
        topRightRadiusX = topRightX
        topRightRadiusY = topRightY
        bottomRightRadiusX = bottomRightX
        bottomRightRadiusY = bottomRightY
        bottomLeftRadiusX = bottomLeftX
        bottomLeftRadiusY = bottomLeftY
        radiusX = topLeftX
        radiusY = topLeftY
    }

    fun matchesPerCornerRadii(
        topLeftX: Float,
        topLeftY: Float,
        topRightX: Float,
        topRightY: Float,
        bottomRightX: Float,
        bottomRightY: Float,
        bottomLeftX: Float,
        bottomLeftY: Float,
        epsilon: Float = 0.05f,
    ): Boolean = !topLeftRadiusX.isNaN() &&
        kotlin.math.abs(topLeftRadiusX - topLeftX) <= epsilon &&
        kotlin.math.abs(topLeftRadiusY - topLeftY) <= epsilon &&
        kotlin.math.abs(topRightRadiusX - topRightX) <= epsilon &&
        kotlin.math.abs(topRightRadiusY - topRightY) <= epsilon &&
        kotlin.math.abs(bottomRightRadiusX - bottomRightX) <= epsilon &&
        kotlin.math.abs(bottomRightRadiusY - bottomRightY) <= epsilon &&
        kotlin.math.abs(bottomLeftRadiusX - bottomLeftX) <= epsilon &&
        kotlin.math.abs(bottomLeftRadiusY - bottomLeftY) <= epsilon

    private var lastWidth = -1f
    private var lastHeight = -1f
    private var lastTopLeftX = -1f
    private var lastTopLeftY = -1f
    private var lastTopRightX = -1f
    private var lastTopRightY = -1f
    private var lastBottomRightX = -1f
    private var lastBottomRightY = -1f
    private var lastBottomLeftX = -1f
    private var lastBottomLeftY = -1f
    private var cachedOutline: Outline? = null

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val halfW = size.width / 2f
        val halfH = size.height / 2f
        val perCorner = !topLeftRadiusX.isNaN()
        val tlX = (if (perCorner) topLeftRadiusX else radiusX).coerceIn(0f, halfW)
        val tlY = (if (perCorner) topLeftRadiusY else radiusY).coerceIn(0f, halfH)
        val trX = (if (perCorner) topRightRadiusX else radiusX).coerceIn(0f, halfW)
        val trY = (if (perCorner) topRightRadiusY else radiusY).coerceIn(0f, halfH)
        val brX = (if (perCorner) bottomRightRadiusX else radiusX).coerceIn(0f, halfW)
        val brY = (if (perCorner) bottomRightRadiusY else radiusY).coerceIn(0f, halfH)
        val blX = (if (perCorner) bottomLeftRadiusX else radiusX).coerceIn(0f, halfW)
        val blY = (if (perCorner) bottomLeftRadiusY else radiusY).coerceIn(0f, halfH)
        val current = cachedOutline
        if (current != null && lastWidth == size.width && lastHeight == size.height &&
            lastTopLeftX == tlX && lastTopLeftY == tlY &&
            lastTopRightX == trX && lastTopRightY == trY &&
            lastBottomRightX == brX && lastBottomRightY == brY &&
            lastBottomLeftX == blX && lastBottomLeftY == blY
        ) {
            return current
        }
        lastWidth = size.width
        lastHeight = size.height
        lastTopLeftX = tlX
        lastTopLeftY = tlY
        lastTopRightX = trX
        lastTopRightY = trY
        lastBottomRightX = brX
        lastBottomRightY = brY
        lastBottomLeftX = blX
        lastBottomLeftY = blY
        val outline = Outline.Rounded(
            RoundRect(
                left = 0f,
                top = 0f,
                right = size.width,
                bottom = size.height,
                topLeftCornerRadius = CornerRadius(tlX, tlY),
                topRightCornerRadius = CornerRadius(trX, trY),
                bottomRightCornerRadius = CornerRadius(brX, brY),
                bottomLeftCornerRadius = CornerRadius(blX, blY),
            ),
        )
        cachedOutline = outline
        return outline
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MiuixVideoCardClipShape) return false
        return radiusX == other.radiusX &&
            radiusY == other.radiusY &&
            topLeftRadiusX.toBits() == other.topLeftRadiusX.toBits() &&
            topLeftRadiusY.toBits() == other.topLeftRadiusY.toBits() &&
            topRightRadiusX.toBits() == other.topRightRadiusX.toBits() &&
            topRightRadiusY.toBits() == other.topRightRadiusY.toBits() &&
            bottomRightRadiusX.toBits() == other.bottomRightRadiusX.toBits() &&
            bottomRightRadiusY.toBits() == other.bottomRightRadiusY.toBits() &&
            bottomLeftRadiusX.toBits() == other.bottomLeftRadiusX.toBits() &&
            bottomLeftRadiusY.toBits() == other.bottomLeftRadiusY.toBits()
    }

    override fun hashCode(): Int {
        var result = radiusX.hashCode()
        result = 31 * result + radiusY.hashCode()
        result = 31 * result + topLeftRadiusX.toBits()
        result = 31 * result + topLeftRadiusY.toBits()
        result = 31 * result + topRightRadiusX.toBits()
        result = 31 * result + topRightRadiusY.toBits()
        result = 31 * result + bottomRightRadiusX.toBits()
        result = 31 * result + bottomRightRadiusY.toBits()
        result = 31 * result + bottomLeftRadiusX.toBits()
        result = 31 * result + bottomLeftRadiusY.toBits()
        return result
    }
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

/** Deferred bridge to the top video entry's live Miuix driver. */
internal class MiuixVideoCardTransitionProgress(
    private val durationScaleProvider: () -> Float = { 1f },
    private val springSetProvider: () -> VideoCardMorphSpringSet = { VideoCardMorphSprings.default },
) {
    private var topScope: NavTransitionScope? by mutableStateOf(null)
    // These predicates are also called from composition and card draw modifiers. Only
    // boundary changes may invalidate those callers; geometry still reads the live depth.
    private val gestureInProgress by derivedStateOf(structuralEqualityPolicy()) {
        topScope?.let {
            !isCoveredOrRevealedParent(it) && it.gesture != null && it.settle == null
        } == true
    }
    private val settleState by derivedStateOf(structuralEqualityPolicy()) { resolveSettleState() }
    private val returnProgress = VideoCardReturnProgress()
    private var physics = com.android.purebilibili.core.ui.transition.VideoCardMorphPhysics()

    private var spatialFrameSequence = Long.MIN_VALUE
    private var spatialScope: NavTransitionScope? = null
    private var spatialSettle: NavSettle? = null
    private var spatialElapsedNanos = Long.MIN_VALUE
    private var spatialDriver = Float.NaN
    private var spatialResult = com.android.purebilibili.core.ui.transition.VideoCardMorphFrame.at(0f)

    fun spatialFrame(scope: NavTransitionScope): com.android.purebilibili.core.ui.transition.VideoCardMorphFrame {
        val driver = visualDepthMemoized(scope)
        if (isCoveredOrRevealedParent(scope)) {
            return com.android.purebilibili.core.ui.transition.VideoCardMorphFrame.at(1f)
        }
        val settle = scope.settle
        val elapsedNanos = settle?.elapsedNanos ?: 0L
        if (spatialFrameSequence == localFrameSequence && spatialScope === scope &&
            spatialSettle === settle && spatialElapsedNanos == elapsedNanos && spatialDriver == driver) return spatialResult
        spatialFrameSequence = localFrameSequence
        spatialScope = scope
        spatialSettle = settle
        spatialElapsedNanos = elapsedNanos
        spatialDriver = driver
        val durationScale = durationScaleProvider()
        if (durationScale <= 0f) {
            spatialResult = com.android.purebilibili.core.ui.transition.VideoCardMorphFrame.at(driver)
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

    /**
     * 帧内记忆：详情 entry 的 `transformEntry` 会在同一帧里挂多层 graphicsLayer，
     * 每层都会读一次 `visualDepth`。而 `visualDepth` 不是纯读函数——它会推进
     * [VideoCardReturnProgress] 的跟手和松手
     * 这套状态机。同帧重复调用等于把状态机推进多次，手势与落位判定互相污染，
     * 并在每帧重复读取状态。
     *
     * 这里以「scope/settle 身份 + 手势进度 + 深度/角色 + 帧序号」为键做帧内记忆：
     * - `NavTransitionScope` 与 `NavSettle` 都是每帧稳定（跨帧同引用或状态迁移时换新）
     *   的对象，用身份比较即可区分「同一帧的同一次采样」与「状态真的变了」。
     * - [localFrameSequence] 由调用方每帧递增，保证跨帧一定失效，不会把上一帧结果留用。
     */
    private var lastDepthScope: NavTransitionScope? = null
    private var lastDepthSettle: NavSettle? = null
    private var lastDepthGestureProgress: Float? = null
    private var lastDepthRelativeDepth: Float = Float.NaN
    private var lastDepthRole: NavRole? = null
    private var lastDepthFrame: Long = Long.MIN_VALUE
    private var lastDepthValue: Float = 0f

    private fun isCoveredOrRevealedParent(scope: NavTransitionScope): Boolean =
        scope.relativeDepth >= 0f && scope.role != NavRole.Outgoing

    /**
     * 当前帧序号。由宿主每帧递增（见 `advanceTransitionFrame`）。
     * 未接入宿主时保持 0，帧内记忆仍生效、跨帧自然失效（键会随深度、角色或手势变化）。
     */
    private var localFrameSequence: Long = 0L

    internal fun advanceTransitionFrame() {
        localFrameSequence += 1L
    }

    /** 带帧内记忆的 [visualDepth]：同一帧同一 scope 只推进一次状态机。 */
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

    /** One mapping for the flying shell, its contents, and the retained source page. */
    fun visualDepth(scope: NavTransitionScope): Float {
        // Gesture/settle belongs to the whole NavDisplay, including covered entries. Returning
        // from BGM (or another child) reveals this video at positive depth; it does not close
        // the video into its original feed card. Keep it fullscreen through the landing frame.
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
            // At rest, pop supplies a new scope whose isRemoving flag is true while depth
            // is still zero. Keeping the old Top scope would classify the subsequent negative
            // depth as Incoming for the whole return. Do retain a moving scope when the lower
            // page becomes Top at landing, until its outgoing driver has reported Idle.
            NavRole.Top -> if (topScope == null ||
                topScope?.role == NavRole.Top || topScope?.role == NavRole.Covered
            ) {
                topScope = scope
            }
            NavRole.Covered -> Unit
        }
    }

    /** Observe the ordinary slide too, so related source metadata survives its entire pop. */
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
        physics = com.android.purebilibili.core.ui.transition.VideoCardMorphPhysics()
        spatialScope = null
        spatialFrameSequence = Long.MIN_VALUE
        returnProgress.reset()
    }

    fun depthOr(fallback: Float): Float = topScope
        ?.let { spatialFrame(it).size }
        ?: fallback.coerceIn(0f, 1f)

    // Miuix retains gesture metadata while settling. It is NOT still direct manipulation.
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

    /**
     * Host layout width used by outer morph (`bounds.width / layoutSize.width`).
     * Landing inverse scale must use the same width or land size drifts from the list card.
     */
    fun layoutWidthOr(fallback: Float): Float {
        val w = topScope?.layoutSize?.width?.toFloat() ?: return fallback.coerceAtLeast(1f)
        return w.coerceAtLeast(1f)
    }

    /**
     * Host layout height used by outer morph (`bounds.height / layoutSize.height`).
     * Inverse Y must use this or stacked cover/info drift off the frozen card.
     */
    fun layoutHeightOr(fallback: Float): Float {
        val h = topScope?.layoutSize?.height?.toFloat() ?: return fallback.coerceAtLeast(1f)
        return h.coerceAtLeast(1f)
    }

    /**
     * 预测返回手势进度（0=开始 → 1=完全提交），无手势时为 null。
     * 供预测返回背景模糊（predictiveBackBackgroundEffect）随手势与落地动画平滑消退，避免松手瞬间断档闪烁。
     */
    fun gestureBackProgress(): Float? = topScope?.let { scope ->
        if (!isCoveredOrRevealedParent(scope) && (scope.gesture != null || scope.settle != null)) {
            // 采样同帧已算过的 depth；这是显示路径，不得再推进状态机。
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

/**
 * Video-card morph authored directly against Miuix's shared navigation driver.
 *
 * The video entry is transformed from the click-time card rectangle to the navigation host. The
 * same [NavTransitionScope.relativeDepth] drives push, programmatic pop, predictive back, commit,
 * and cancellation, so there is no AndroidX Navigation3 or AnimatedVisibility compatibility path.
 */
internal fun miuixVideoCardNavTransition(
    sourceBounds: Rect?,
    sourceCornerDp: Int?,
    durationMillis: Int,
    fallback: NavTransition,
    progress: MiuixVideoCardTransitionProgress,
    contentScale: MiuixVideoCardContentScale = MiuixVideoCardContentScale.FillWidthTop,
    heroMotionSpec: VideoHeroMotionSpec = resolveVideoHeroMotionSpec(durationMillis),
    returningProvider: () -> Boolean = { false },
    deviceCornerDp: Dp = 32.dp,
    sourceLayout: VideoCardSourceLayout = VideoCardSourceLayout.COVER_ONLY,
    sourceCoverCornerDp: Float? = null,
    windowCornerRadiiProvider: (() -> WindowCornerRadii?)? = null,
): NavTransition {
    val bounds = sourceBounds?.takeIf { it.width > 1f && it.height > 1f }
        ?: return fallback
    val enterMotion = resolveVideoHeroNavMotion(
        heroMotionSpec, returning = false,
    )
    val returnMotion = resolveVideoHeroNavMotion(
        heroMotionSpec, returning = true,
    )
    val corner = sourceCornerDp?.coerceAtLeast(0) ?: 16
    val clipShapeA = MiuixVideoCardClipShape()
    val clipShapeB = MiuixVideoCardClipShape()
    var useShapeA = true

    return object : NavTransition {
        override val opaqueDepth: Float = fallback.opaqueDepth
        // 飞卡已按屏幕坐标计算圆角，宿主不得再套一层普通页面的裁剪。
        override val handlesOwnClipping: Boolean = true
        override val motion: NavMotion get() = if (returningProvider()) returnMotion else enterMotion

        // Source-page scrim and blur are rendered by the existing depth layer from this same
        // transition's deferred progress. Do not add Miuix's generic dim on top of it.
        override fun scrimFraction(scope: NavTransitionScope): Float = 0f

        override fun Modifier.transformEntry(scope: NavTransitionScope): Modifier {
            progress.bind(scope)
            return Modifier
                .graphicsLayer {
                    val width = scope.layoutSize.width.toFloat().coerceAtLeast(1f)
                    val height = scope.layoutSize.height.toFloat().coerceAtLeast(1f)
                    val depth = scope.relativeDepth
                    if (depth <= 0f) {
                        val previewOnly = shouldUseScaleFreePredictiveBackPreview(
                            gestureActive = scope.gesture != null,
                            settlePhase = scope.settle?.phase,
                        )
                        // 帧内记忆：同一帧多层 graphicsLayer 只推进一次状态机。
                        val frame = progress.spatialFrame(scope)
                        val morph = frame.size
                        val sourceScaleX = bounds.width / width
                        val sourceScaleY = bounds.height / height
                        val landingScale = resolveVideoHeroLandingScale(
                            depth = morph,
                            autoReturning = !heroMotionSpec.reducedMotion &&
                                scope.settle != null && scope.settle?.phase != NavSettlePhase.Cancel &&
                                scope.role == NavRole.Outgoing,
                        )
                        val outer = resolveMiuixVideoCardOuterScales(
                            sourceScaleX, sourceScaleY, morph, landingScale, contentScale,
                        )
                        val outerScaleX = if (previewOnly) 1f else outer.x
                        val outerScaleY = if (previewOnly) 1f else outer.y
                        scaleX = outerScaleX
                        scaleY = outerScaleY
                        transformOrigin = TransformOrigin(0f, 0f)
                        val position = if (previewOnly) frame.position * 0.12f else frame.position
                        val centerX = width / 2f + (bounds.center.x - width / 2f) * position
                        val centerY = height / 2f + (bounds.center.y - height / 2f) * position
                        translationX = centerX - width * outerScaleX / 2f
                        translationY = centerY - height * outerScaleY / 2f
                        // Keep the complete flying entry opaque. The source card and the detail entry
                        // already share the same geometry driver; an entry-level alpha handoff would
                        // expose the player's black Surface frame at landing.
                        alpha = 1f
                        val needsClip = !previewOnly && morph < 0.999f
                        clip = needsClip
                        // 圆角终点是窗口实际贴合的四角半径（分屏/侧栏贴边角归零，屏幕贴边角保留物理圆角）。
                        val sourceRadiusPx = resolveVideoCardSourceClipRadiusPx(
                            corner.dp.toPx(), sourceCoverCornerDp, density,
                        )
                        val fallbackWindowRadiusPx = deviceCornerDp.toPx()
                        val resolvedWindowCorners = windowCornerRadiiProvider?.invoke()
                        val physicalCorners = resolveVideoCardMorphCornerRadii(
                            sourceRadius = sourceRadiusPx,
                            targetTopLeft = resolvedWindowCorners?.topLeft ?: fallbackWindowRadiusPx,
                            targetTopRight = resolvedWindowCorners?.topRight ?: fallbackWindowRadiusPx,
                            targetBottomRight = resolvedWindowCorners?.bottomRight ?: fallbackWindowRadiusPx,
                            targetBottomLeft = resolvedWindowCorners?.bottomLeft ?: fallbackWindowRadiusPx,
                            progress = frame.corner,
                            visibleWidth = width * outerScaleX,
                            visibleHeight = height * outerScaleY,
                        )
                        val invScaleX = 1f / outerScaleX.coerceAtLeast(0.01f)
                        val invScaleY = 1f / outerScaleY.coerceAtLeast(0.01f)
                        val tlX = physicalCorners.topLeft * invScaleX
                        val tlY = physicalCorners.topLeft * invScaleY
                        val trX = physicalCorners.topRight * invScaleX
                        val trY = physicalCorners.topRight * invScaleY
                        val brX = physicalCorners.bottomRight * invScaleX
                        val brY = physicalCorners.bottomRight * invScaleY
                        val blX = physicalCorners.bottomLeft * invScaleX
                        val blY = physicalCorners.bottomLeft * invScaleY
                        val activeShape = if (useShapeA) clipShapeA else clipShapeB
                        if (!needsClip) {
                            // 展开完成后同时清除圆角轮廓与飞行投影，避免旧系统保留进场遮罩直到尺寸改变。
                            shape = androidx.compose.ui.graphics.RectangleShape
                            shadowElevation = 0f
                        } else {
                            if (!activeShape.matchesPerCornerRadii(tlX, tlY, trX, trY, brX, brY, blX, blY)) {
                                useShapeA = !useShapeA
                                val nextShape = if (useShapeA) clipShapeA else clipShapeB
                                nextShape.setPerCornerRadii(tlX, tlY, trX, trY, brX, brY, blX, blY)
                                shape = nextShape
                            } else {
                                shape = activeShape
                            }
                            shadowElevation = resolveMiuixVideoCardShadowElevationPx(
                                morphProgress = morph,
                                density = density,
                                sourceLayout = sourceLayout,
                                sourceCornerDp = corner,
                                reducedMotion = heroMotionSpec.reducedMotion,
                            )
                            ambientShadowColor = Color.Black.copy(alpha = 0.22f)
                            spotShadowColor = Color.Black.copy(alpha = 0.28f)
                        }
                    } else {
                        // 详情页在未展开完时被新子页压入栈底（depth > 0f），必须复位变换避免卡在缩放态。
                        scaleX = 1f
                        scaleY = 1f
                        translationX = 0f
                        translationY = 0f
                        alpha = 1f
                        clip = false
                        shadowElevation = 0f
                        shape = androidx.compose.ui.graphics.RectangleShape
                    }
                    // 联盟引擎不动被覆盖页：背景只有遮罩暗化与模糊，无缩放、无覆盖圆角。
                }.graphicsLayer {
                    val depth = scope.relativeDepth
                    if (depth <= 0f) {
                        val previewOnly = shouldUseScaleFreePredictiveBackPreview(
                            gestureActive = scope.gesture != null,
                            settlePhase = scope.settle?.phase,
                        )
                        val width = scope.layoutSize.width.toFloat().coerceAtLeast(1f)
                        val height = scope.layoutSize.height.toFloat().coerceAtLeast(1f)
                        // 帧内记忆：同一帧多层 graphicsLayer 只推进一次状态机。
                        val frame = progress.spatialFrame(scope)
                        val morph = frame.size
                        val landingScale = resolveVideoHeroLandingScale(
                            depth = morph,
                            autoReturning = !heroMotionSpec.reducedMotion &&
                                scope.settle != null && scope.settle?.phase != NavSettlePhase.Cancel &&
                                scope.role == NavRole.Outgoing,
                        )
                        val outer = resolveMiuixVideoCardOuterScales(
                            bounds.width / width, bounds.height / height, morph, landingScale, contentScale,
                        )
                        val outerScaleX = if (previewOnly) 1f else outer.x
                        val outerScaleY = if (previewOnly) 1f else outer.y
                        val safeOuterScaleX = outerScaleX.coerceAtLeast(0.01f)
                        val safeOuterScaleY = outerScaleY.coerceAtLeast(0.01f)
                        val uniformScale = when (contentScale) {
                            MiuixVideoCardContentScale.FillWidthTop -> safeOuterScaleX
                            MiuixVideoCardContentScale.CropCenter -> maxOf(safeOuterScaleX, safeOuterScaleY)
                        }
                        scaleX = uniformScale / safeOuterScaleX
                        scaleY = uniformScale / safeOuterScaleY
                        transformOrigin = when (contentScale) {
                            MiuixVideoCardContentScale.FillWidthTop -> TransformOrigin(0.5f, 0f)
                            MiuixVideoCardContentScale.CropCenter -> TransformOrigin.Center
                        }
                    } else {
                        scaleX = 1f
                        scaleY = 1f
                        transformOrigin = TransformOrigin.Center
                    }
                }.zIndex(1f)
        }
    }
}
