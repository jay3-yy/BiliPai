package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.ui.liquidglass.primitives.GlassCapsuleShape
import android.os.Build
import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.isFinite
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.request.ImageRequest
import com.android.purebilibili.R
import com.android.purebilibili.core.store.AboutAppearanceStore
import com.android.purebilibili.core.store.CardTransitionMethod
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppHapticScene
import com.android.purebilibili.core.ui.AppPopupWindowHost
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalPredictiveBackGestureEnabled
import com.android.purebilibili.core.ui.ModalWindowBackHandler
import com.android.purebilibili.core.ui.ModalWindowBlurBehindEffect
import com.android.purebilibili.core.ui.blur.BlurSurfaceType
import com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed
import com.android.purebilibili.core.ui.blur.hazeSourceCompat
import com.android.purebilibili.core.ui.blur.recoverableBlurEnabled
import com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource
import com.android.purebilibili.core.ui.blur.resolveHomeChromeLiquidGlassEnabled
import com.android.purebilibili.core.ui.blur.rememberRecoverableHazeState
import com.android.purebilibili.core.ui.blur.shouldAllowRenderEffectBackedHazeEffect
import com.android.purebilibili.core.ui.blur.unifiedBlur
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.isAppInDarkTheme
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion
import com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced
import com.android.purebilibili.core.ui.rememberAppHapticFeedback
import com.android.purebilibili.core.ui.rememberVisualWorkActive
import com.android.purebilibili.core.ui.popup.appGlassDrawerSurface
import com.android.purebilibili.feature.home.components.LocalLiquidGlassRenderConfig
import dev.chrisbanes.haze.HazeState
import top.yukonga.miuix.kmp.blur.Backdrop
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import com.android.purebilibili.core.util.localizedString

internal enum class AboutDevelopersDisplayMode(private val defaultLabel: String, val labelRes: Int) {
    HONEYCOMB("蜂窝", R.string.w16b_dev_mode_honeycomb),
    LIST("列表", R.string.pm_aud_list_label);

    val label: String get() = localizedString(labelRes, defaultLabel)
}

internal data class HexAxialCoord(
    val q: Int,
    val r: Int,
)

internal data class HoneycombNode(
    val developer: AboutDeveloper,
    val axial: HexAxialCoord,
    val ring: Int,
    val baseUnitOffset: Offset,
)

internal data class HoneycombTransformFrame(
    val offsetX: Float,
    val offsetY: Float,
    val scale: Float,
    val alpha: Float,
    val distanceToCenterPx: Float,
)

internal const val HONEYCOMB_CARD_MIN_ZOOM = 0.72f
internal const val HONEYCOMB_CARD_MAX_ZOOM = 1.65f
internal const val HONEYCOMB_FULLSCREEN_MIN_ZOOM = 0.78f
internal const val HONEYCOMB_FULLSCREEN_MAX_ZOOM = 1.80f

private const val HEX_ROW_Y_RATIO = 0.8660254f // sqrt(3) / 2
private const val HONEYCOMB_CENTER_BOOST_SCALE = 1.22f
private const val HONEYCOMB_EDGE_FLOOR_SCALE = 0.55f
private const val HONEYCOMB_PULL_IN_STRENGTH = 0.26f
internal const val HONEYCOMB_PITCH_RATIO = 1.30f
private val HONEYCOMB_AVATAR_SIZE_HINT = 76.dp
private const val HONEYCOMB_CURVE_FALLOFF = 0.64f
private const val HONEYCOMB_EDGE_FADE_START = 2.75f
private const val HONEYCOMB_EDGE_FADE_END = 4.25f
private const val HONEYCOMB_CLICK_GUARD_MS = 80L
private const val HONEYCOMB_FLING_FRICTION = 1.65f

private val HEX_SPIRAL_DIRECTIONS = arrayOf(
    HexAxialCoord(1, 0),
    HexAxialCoord(0, 1),
    HexAxialCoord(-1, 1),
    HexAxialCoord(-1, 0),
    HexAxialCoord(0, -1),
    HexAxialCoord(1, -1),
)

internal fun axialToUnitOffset(coord: HexAxialCoord): Offset =
    Offset(
        x = coord.q + coord.r * 0.5f,
        y = coord.r * HEX_ROW_Y_RATIO,
    )

internal fun buildHexRingAxials(ring: Int): List<HexAxialCoord> {
    if (ring <= 0) return listOf(HexAxialCoord(0, 0))
    val result = ArrayList<HexAxialCoord>(ring * 6)
    var q = 0
    var r = -ring
    for (direction in HEX_SPIRAL_DIRECTIONS) {
        repeat(ring) {
            result += HexAxialCoord(q, r)
            q += direction.q
            r += direction.r
        }
    }
    return result
}

internal fun buildHoneycombNodes(developers: List<AboutDeveloper>): List<HoneycombNode> {
    if (developers.isEmpty()) return emptyList()
    val nodes = ArrayList<HoneycombNode>(developers.size)
    val centerCoord = HexAxialCoord(0, 0)
    nodes += HoneycombNode(
        developer = developers.first(),
        axial = centerCoord,
        ring = 0,
        baseUnitOffset = Offset.Zero,
    )
    var index = 1
    var ring = 1
    while (index < developers.size) {
        val ringSlots = buildHexRingAxials(ring)
        val remaining = developers.size - index
        val slots = if (remaining >= ringSlots.size) ringSlots else pickPartialHoneycombRing(ringSlots, remaining)
        for (coord in slots) {
            nodes += HoneycombNode(
                developer = developers[index++],
                axial = coord,
                ring = ring,
                baseUnitOffset = axialToUnitOffset(coord),
            )
        }
        ring++
    }
    return nodes
}

private fun pickPartialHoneycombRing(slots: List<HexAxialCoord>, count: Int): List<HexAxialCoord> {
    // 同时填入横纵镜像位置，同距离优先补上下两端，让蜂窝保持居中并向两端收窄。
    val mirrorGroups = slots
        .groupBy { (q, r) -> abs(2 * q + r) to abs(r) }
        .entries
        .sortedWith(compareBy(
            { entry ->
                val (x, y) = entry.key
                x * x + 3 * y * y
            },
            { it.key.first },
        ))
    val picked = ArrayList<HexAxialCoord>(count)
    for ((_, group) in mirrorGroups) {
        val remaining = count - picked.size
        if (remaining == 0) break
        if (remaining >= group.size) {
            picked += group
        } else {
            val ordered = group.sortedBy {
                val offset = axialToUnitOffset(it)
                atan2(offset.y, offset.x)
            }
            repeat(remaining) { index -> picked += ordered[index * ordered.size / remaining] }
        }
    }
    return picked
}

internal fun honeycombClusterRadiusUnit(nodes: List<HoneycombNode>): Float =
    nodes.maxOfOrNull { hypot(it.baseUnitOffset.x, it.baseUnitOffset.y) } ?: 0f

private data class HoneycombGeometry(
    val diameterPx: Float,
    val diameterDp: Dp,
    val centerY: Float,
    val clusterHalfHeightPx: Float,
) {
    val pitchPx: Float get() = diameterPx * HONEYCOMB_PITCH_RATIO
}

private fun resolveHoneycombRestingHalfExtents(nodes: List<HoneycombNode>): Offset {
    var halfWidth = 0f
    var halfHeight = 0f
    for (node in nodes) {
        val frame = resolveHoneycombNodeFrame(
            baseUnitOffset = node.baseUnitOffset,
            panPx = Offset.Zero,
            zoom = 1f,
            pitchPx = HONEYCOMB_PITCH_RATIO,
        )
        val radius = frame.scale * 0.5f
        halfWidth = maxOf(halfWidth, abs(frame.offsetX) + radius)
        halfHeight = maxOf(halfHeight, abs(frame.offsetY) + radius)
    }
    return Offset(halfWidth, halfHeight)
}

private fun resolveHoneycombGeometry(
    restingHalfExtents: Offset,
    widthPx: Float,
    heightPx: Float,
    topInsetPx: Float,
    bottomInsetPx: Float,
    edgePaddingPx: Float,
    maxDiameter: Dp,
    density: Density,
    centerLiftPx: Float = 0f,
): HoneycombGeometry = with(density) {
    val contentHeight = (heightPx - topInsetPx - bottomInsetPx).coerceAtLeast(0f)
    val diameter = minOf(
        maxDiameter.toPx(),
        (widthPx * 0.5f - edgePaddingPx) / restingHalfExtents.x,
        (contentHeight * 0.5f - edgePaddingPx) / restingHalfExtents.y,
    ).coerceAtLeast(1f)
    val halfHeight = restingHalfExtents.y * diameter
    val centerLift = minOf(centerLiftPx, (contentHeight * 0.5f - halfHeight - edgePaddingPx).coerceAtLeast(0f))
    HoneycombGeometry(
        diameterPx = diameter,
        diameterDp = diameter.toDp(),
        centerY = topInsetPx + contentHeight * 0.5f - heightPx * 0.5f - centerLift,
        clusterHalfHeightPx = halfHeight,
    )
}

internal fun mapHoneycombPan(
    pan: Offset,
    sourcePitch: Float,
    sourceZoom: Float,
    targetPitch: Float,
    targetZoom: Float,
): Offset = pan * ((targetPitch * targetZoom) / (sourcePitch * sourceZoom))

private data class HoneycombCamera(val pan: Offset, val zoom: Float) {
    fun reproject(sourcePitch: Float, targetPitch: Float, zoomRange: ClosedFloatingPointRange<Float>): HoneycombCamera {
        val targetZoom = zoom.coerceIn(zoomRange)
        return HoneycombCamera(mapHoneycombPan(pan, sourcePitch, zoom, targetPitch, targetZoom), targetZoom)
    }
}

private data class HoneycombCardPlacement(
    val bounds: Rect,
    val visibleBounds: Rect,
    val geometry: HoneycombGeometry,
)

private fun LayoutCoordinates.honeycombPlacement(geometry: HoneycombGeometry): HoneycombCardPlacement? {
    if (!isAttached) return null
    // 卡片和全屏分属两个窗口，使用屏幕坐标保留来源位置和裁切边界。
    val origin = localToScreen(Offset.Zero)
    if (!origin.isFinite) return null
    val visible = boundsInWindow().translate(origin - localToWindow(Offset.Zero))
    if (visible.width <= 0f || visible.height <= 0f) return null
    return HoneycombCardPlacement(
        bounds = Rect(origin.x, origin.y, origin.x + size.width, origin.y + size.height),
        visibleBounds = visible,
        geometry = geometry,
    )
}

private fun honeycombOverviewBlend(zoom: Float, minZoom: Float): Float =
    ((1f - zoom) / (1f - minZoom).coerceAtLeast(0.1f)).coerceIn(0f, 1f)

private fun honeycombFocusWeight(distanceInPitch: Float): Float =
    1f / (1f + distanceInPitch * distanceInPitch * HONEYCOMB_CURVE_FALLOFF)

private fun honeycombPullFactor(focusWeight: Float, strength: Float): Float =
    1f - strength * (1f - focusWeight)

private fun unprojectHoneycombOffset(
    projectedOffset: Offset,
    zoom: Float,
    pitchPx: Float,
    minZoom: Float,
): Offset {
    val distance = projectedOffset.getDistance()
    val strength = HONEYCOMB_PULL_IN_STRENGTH * (1f - honeycombOverviewBlend(zoom, minZoom))
    if (distance == 0f || strength == 0f) return projectedOffset

    // 将屏幕上的捏合中心映回蜂窝坐标，缩放时保住指间的头像位置。
    val effectivePitch = pitchPx.coerceAtLeast(1f) * zoom
    var low = distance
    var high = distance / (1f - strength)
    repeat(10) {
        val middle = (low + high) * 0.5f
        val projected = middle * honeycombPullFactor(honeycombFocusWeight(middle / effectivePitch), strength)
        if (projected < distance) low = middle else high = middle
    }
    return projectedOffset * ((low + high) * 0.5f / distance)
}

internal fun resolveHoneycombNodeFrame(
    baseUnitOffset: Offset,
    panPx: Offset,
    zoom: Float,
    pitchPx: Float,
    minZoom: Float = HONEYCOMB_CARD_MIN_ZOOM,
): HoneycombTransformFrame {
    val safePitch = pitchPx.coerceAtLeast(1f)
    val safeZoom = zoom.coerceAtLeast(0.1f)
    val effectivePitch = safePitch * safeZoom
    val rawX = baseUnitOffset.x * effectivePitch + panPx.x
    val rawY = baseUnitOffset.y * effectivePitch + panPx.y
    val dist = hypot(rawX, rawY)
    val norm = dist / effectivePitch

    val overviewBlend = honeycombOverviewBlend(safeZoom, minZoom)
    val focusCurve = honeycombFocusWeight(norm)
    val focusedScale =
        HONEYCOMB_EDGE_FLOOR_SCALE + (HONEYCOMB_CENTER_BOOST_SCALE - HONEYCOMB_EDGE_FLOOR_SCALE) * focusCurve
    val scale = lerp(focusedScale, 0.92f, overviewBlend * 0.65f) * safeZoom

    val pullFactor = honeycombPullFactor(focusCurve, HONEYCOMB_PULL_IN_STRENGTH * (1f - overviewBlend))
    val offsetX = rawX * pullFactor
    val offsetY = rawY * pullFactor

    val focusedAlpha = if (norm <= HONEYCOMB_EDGE_FADE_START) {
        1f
    } else {
        val fadeProgress = ((norm - HONEYCOMB_EDGE_FADE_START) /
            (HONEYCOMB_EDGE_FADE_END - HONEYCOMB_EDGE_FADE_START)).coerceIn(0f, 1f)
        lerp(1f, 0.80f, fadeProgress)
    }
    val alpha = lerp(focusedAlpha, 1f, overviewBlend * 0.85f)

    return HoneycombTransformFrame(
        offsetX = offsetX,
        offsetY = offsetY,
        scale = scale,
        alpha = alpha,
        distanceToCenterPx = dist,
    )
}

internal fun resolveHoneycombPanForNodeCenter(
    node: HoneycombNode,
    zoom: Float,
    pitchPx: Float,
): Offset {
    val effectivePitch = pitchPx * zoom
    return Offset(
        x = -node.baseUnitOffset.x * effectivePitch,
        y = -node.baseUnitOffset.y * effectivePitch,
    )
}

internal fun resolveNearestHoneycombNodeIndex(
    nodes: List<HoneycombNode>,
    panPx: Offset,
    zoom: Float,
    pitchPx: Float,
): Int {
    if (nodes.isEmpty()) return -1
    val effectivePitch = pitchPx * zoom
    var bestIndex = 0
    var bestDistSq = Float.MAX_VALUE
    for (i in nodes.indices) {
        val node = nodes[i]
        val dx = node.baseUnitOffset.x * effectivePitch + panPx.x
        val dy = node.baseUnitOffset.y * effectivePitch + panPx.y
        val distSq = dx * dx + dy * dy
        if (distSq < bestDistSq) {
            bestDistSq = distSq
            bestIndex = i
        }
    }
    return bestIndex
}

internal fun clampHoneycombPan(
    panPx: Offset,
    maxPanRadiusPx: Float,
): Offset {
    val safeMax = maxPanRadiusPx.coerceAtLeast(0f)
    val dist = panPx.getDistance()
    if (dist <= safeMax || dist <= 0.001f) return panPx
    val factor = safeMax / dist
    return Offset(panPx.x * factor, panPx.y * factor)
}

/**
 * Incremental overscroll damping: pulling further past [maxPanRadiusPx] meets smooth
 * asymptotic resistance, while pulling back inward responds 1:1 with zero stickiness.
 */
internal fun stepHoneycombRubberBandPan(
    currentPanPx: Offset,
    deltaPanPx: Offset,
    maxPanRadiusPx: Float,
    resistancePx: Float = 140f,
): Offset {
    val safeMax = maxPanRadiusPx.coerceAtLeast(0f)
    val candidate = currentPanPx + deltaPanPx
    val currentDist = currentPanPx.getDistance()
    val candidateDist = candidate.getDistance()
    if (candidateDist <= safeMax || candidateDist <= currentDist || currentDist <= 0.001f) {
        return candidate
    }
    val excess = (currentDist - safeMax).coerceAtLeast(0f)
    val damping = resistancePx / (resistancePx + excess * 1.35f)
    return currentPanPx + deltaPanPx * damping
}

/**
 * Synchronous viewport state updated directly on touch events without launching per-frame
 * coroutines, while running smooth 2D fling/spring settling in a single coordinated job.
 */
@Stable
private class HoneycombViewportState(
    private var pitchPx: Float,
    initialPan: Offset = Offset.Zero,
    initialZoom: Float = 1f,
) {
    val panX = mutableFloatStateOf(initialPan.x)
    val panY = mutableFloatStateOf(initialPan.y)
    val zoom = mutableFloatStateOf(initialZoom)

    var isDragging = false
    var lastDragEndedAtMs = 0L
    private var activeJob: Job? = null

    val currentPan: Offset
        get() = Offset(panX.floatValue, panY.floatValue)
    val camera: HoneycombCamera
        get() = HoneycombCamera(currentPan, zoom.floatValue)

    fun snapImmediately(pan: Offset, nextZoom: Float) {
        panX.floatValue = pan.x
        panY.floatValue = pan.y
        zoom.floatValue = nextZoom
    }

    fun updatePitch(targetPitch: Float) {
        if (pitchPx == targetPitch) return
        cancelAnimation()
        isDragging = false
        snapImmediately(currentPan * (targetPitch / pitchPx), zoom.floatValue)
        pitchPx = targetPitch
    }

    fun cancelAnimation() {
        activeJob?.cancel()
        activeJob = null
    }

    fun consumeShouldIgnoreClick(): Boolean {
        if (isDragging) return true
        return SystemClock.uptimeMillis() - lastDragEndedAtMs < HONEYCOMB_CLICK_GUARD_MS
    }

    fun animateTo(
        scope: CoroutineScope,
        targetPan: Offset,
        targetZoom: Float,
        motionEnabled: Boolean,
    ) {
        cancelAnimation()
        if (!motionEnabled) {
            snapImmediately(targetPan, targetZoom)
            return
        }
        val panAnim = Animatable(currentPan, Offset.VectorConverter)
        val zoomAnim = Animatable(zoom.floatValue)
        val settleSpec = spring<Offset>(dampingRatio = 0.86f, stiffness = 420f)
        val zoomSpec = spring<Float>(dampingRatio = 0.86f, stiffness = 420f)
        activeJob = scope.launch {
            coroutineScope {
                launch {
                    panAnim.animateTo(targetPan, animationSpec = settleSpec) {
                        panX.floatValue = value.x
                        panY.floatValue = value.y
                    }
                }
                if (abs(zoom.floatValue - targetZoom) > 0.004f) {
                    launch {
                        zoomAnim.animateTo(targetZoom, animationSpec = zoomSpec) {
                            zoom.floatValue = value
                        }
                    }
                }
            }
        }
    }

    fun flingAndSettle(
        scope: CoroutineScope,
        velocity: Offset,
        minZoom: Float,
        maxZoom: Float,
        maxPanRadiusPx: Float,
        motionEnabled: Boolean,
    ) {
        cancelAnimation()
        val targetZoom = zoom.floatValue.coerceIn(minZoom, maxZoom)
        if (!motionEnabled) {
            snapImmediately(clampHoneycombPan(currentPan, maxPanRadiusPx), targetZoom)
            return
        }
        val zoomAnim = Animatable(zoom.floatValue)
        val panAnim = Animatable(currentPan, Offset.VectorConverter)
        val decaySpec = exponentialDecay<Offset>(frictionMultiplier = HONEYCOMB_FLING_FRICTION)
        val cushionSpec = spring<Offset>(dampingRatio = 0.86f, stiffness = 360f)
        val zoomReturnSpec = spring<Float>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        )

        activeJob = scope.launch {
            coroutineScope {
                if (abs(zoom.floatValue - targetZoom) > 0.002f) {
                    launch {
                        zoomAnim.animateTo(targetZoom, animationSpec = zoomReturnSpec) {
                            zoom.floatValue = value
                        }
                    }
                }
                launch {
                    var handoffVelocity = Offset.Zero
                    var crossedBoundary = false
                    if (velocity.getDistance() > 140f && currentPan.getDistance() <= maxPanRadiusPx) {
                        var decayJob: Job? = null
                        decayJob = launch {
                            panAnim.animateDecay(velocity, decaySpec) {
                                panX.floatValue = value.x
                                panY.floatValue = value.y
                                if (value.getDistance() > maxPanRadiusPx * 1.02f) {
                                    handoffVelocity = this.velocity * 0.45f
                                    crossedBoundary = true
                                    decayJob?.cancel()
                                }
                            }
                        }
                        decayJob.join()
                    }
                    val landed = currentPan
                    val clamped = clampHoneycombPan(landed, maxPanRadiusPx)
                    if (crossedBoundary || landed != clamped) {
                        val bounceAnim = Animatable(landed, Offset.VectorConverter)
                        bounceAnim.animateTo(
                            targetValue = clamped,
                            animationSpec = cushionSpec,
                            initialVelocity = handoffVelocity,
                        ) {
                            panX.floatValue = value.x
                            panY.floatValue = value.y
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AboutDeveloperAvatar(
    developer: AboutDeveloper,
    sizeHintDp: Dp = 64.dp,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val sizePx = remember(density, sizeHintDp) {
        with(density) { (sizeHintDp * 1.4f).roundToPx().coerceAtLeast(64) }
    }
    developer.avatarUrl?.let { avatarUrl ->
        val request = remember(context, avatarUrl, sizePx) {
            ImageRequest.Builder(context)
                .data(avatarUrl)
                .size(sizePx)
                .build()
        }
        val loadingAllowed =
            com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed.current &&
                LocalChromeBackdropRecordingAllowed.current
        PageAwareAsyncImage(
            model = request,
            contentDescription = stringResource(R.string.w16b_dev_avatar_a11y_fmt, developer.name),
            contentScale = ContentScale.Crop,
            loadingAllowed = loadingAllowed,
            modifier = modifier,
        )
    } ?: developer.avatarResId?.let { avatarResId ->
        Image(
            painter = painterResource(id = avatarResId),
            contentDescription = stringResource(R.string.w16b_dev_avatar_a11y_fmt, developer.name),
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    }
}

private enum class HoneycombAvatarOwner {
    CARD, DIALOG, HANDOFF,
}

@Composable
internal fun AboutDevelopersHoneycombCard(
    developers: List<AboutDeveloper>,
    modifier: Modifier = Modifier,
) {
    if (developers.isEmpty()) return
    val context = LocalContext.current
    val detailsVisible by remember(context) { AboutAppearanceStore.observeHoneycombDetails(context) }
        .collectAsStateWithLifecycle(initialValue = false)
    val preferencesScope = rememberCoroutineScope()
    var fullscreenOpen by rememberSaveable { mutableStateOf(false) }
    var morphPlacement by remember { mutableStateOf<HoneycombCardPlacement?>(null) }
    var avatarOwner by remember { mutableStateOf(HoneycombAvatarOwner.CARD) }
    val settings = rememberSettingsHomeConfiguration()
    val reduceMotion = rememberSystemReduceMotion()
    val motionEnabled = LocalComponentMotionEnabled.current && !reduceMotion
    val morphEnabled = settings.cardTransitionEnabled &&
        settings.cardTransitionMethod != CardTransitionMethod.STANDARD && !reduceMotion
    val lowBlurBudget = isLowBlurBudgetForced()
    val cardExposed = !fullscreenOpen || avatarOwner == HoneycombAvatarOwner.HANDOFF
    val blurAllowed = cardExposed && !lowBlurBudget && LocalChromeBackdropRecordingAllowed.current &&
        shouldAllowRenderEffectBackedHazeEffect(Build.VERSION.SDK_INT)
    val hazeState = if (blurAllowed) {
        rememberRecoverableHazeState(userEnabled = true, initialBlurEnabled = true)
    } else null
    val hazeReady = hazeState != null && recoverableBlurEnabled(hazeState)
    val cardContainerColor = AppSurfaceTokens.cardContainer()
    val primaryColor = MaterialTheme.colorScheme.primary
    val dark = isAppInDarkTheme()

    SettingsCardGroup {
        BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
            val cardHeight = when {
                maxWidth < 320.dp -> 296.dp
                maxWidth >= 600.dp -> 368.dp
                else -> 332.dp
            }
            val nodes = remember(developers) { buildHoneycombNodes(developers) }
            val restingHalfExtents = remember(nodes) { resolveHoneycombRestingHalfExtents(nodes) }
            val density = LocalDensity.current
            val geometry = with(density) {
                resolveHoneycombGeometry(
                    restingHalfExtents = restingHalfExtents,
                    widthPx = maxWidth.toPx(),
                    heightPx = cardHeight.toPx(),
                    topInsetPx = 48.dp.toPx(),
                    bottomInsetPx = if (detailsVisible) {
                        56.dp.toPx() + (24.sp.toPx() - 24.dp.toPx()).coerceAtLeast(0f)
                    } else {
                        12.dp.toPx()
                    },
                    edgePaddingPx = 8.dp.toPx(),
                    maxDiameter = 54.dp,
                    density = density,
                )
            }
            val pitchPx = geometry.pitchPx

            val viewportState = remember { HoneycombViewportState(pitchPx) }
            SideEffect { viewportState.updatePitch(pitchPx) }
            var cardCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
            val scope = rememberCoroutineScope()
            val adjustmentHaptic = rememberAppHapticFeedback(AppHapticScene.ADJUSTMENT)
            val controlsHaptic = rememberAppHapticFeedback(AppHapticScene.CONTROLS)

            val nearestIndexState = remember(nodes, pitchPx, viewportState) {
                derivedStateOf {
                    resolveNearestHoneycombNodeIndex(
                        nodes = nodes,
                        panPx = viewportState.currentPan,
                        zoom = viewportState.zoom.floatValue,
                        pitchPx = pitchPx,
                    )
                }
            }
            val isOffCenterState = remember(viewportState) {
                derivedStateOf {
                    hypot(viewportState.panX.floatValue, viewportState.panY.floatValue) > 14f ||
                        abs(viewportState.zoom.floatValue - 1f) > 0.06f
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(cardHeight)
                    .clipToBounds()
                    .onGloballyPositioned { cardCoordinates = it },
            ) {
                // Canvas layer recorded as Haze source for the floating HUD pills.
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .then(if (hazeState != null) Modifier.hazeSourceCompat(hazeState) else Modifier)
                        .drawWithCache {
                            val glowRadius = size.minDimension * 0.56f
                            val glowBrush = Brush.radialGradient(
                                colors = listOf(
                                    primaryColor.copy(alpha = if (dark) 0.14f else 0.08f),
                                    Color.Transparent,
                                ),
                                center = Offset(size.width * 0.5f, size.height * 0.46f),
                                radius = glowRadius,
                            )
                            onDrawBehind {
                                drawRect(glowBrush)
                            }
                        }
                ) {
                    AboutDevelopersHoneycombCanvas(
                        nodes = nodes,
                        geometry = geometry,
                        minZoom = HONEYCOMB_CARD_MIN_ZOOM,
                        maxZoom = HONEYCOMB_CARD_MAX_ZOOM,
                        viewportState = viewportState,
                        nearestIndexProvider = { nearestIndexState.value },
                        motionEnabled = motionEnabled,
                        onCenterNodeChanged = {
                            adjustmentHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        },
                        modifier = Modifier.matchParentSize().drawWithContent {
                            if (avatarOwner != HoneycombAvatarOwner.DIALOG || reduceMotion) drawContent()
                        },
                    )

                    // Subtle four-edge depth vignette without extra RenderEffect passes.
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .drawWithCache {
                                val vEdge = 24.dp.toPx()
                                val hEdge = 20.dp.toPx()
                                val topBrush = Brush.verticalGradient(
                                    colors = listOf(cardContainerColor.copy(alpha = 0.72f), Color.Transparent),
                                    startY = 0f,
                                    endY = vEdge,
                                )
                                val bottomBrush = Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, cardContainerColor.copy(alpha = 0.86f)),
                                    startY = (size.height - vEdge * 1.5f).coerceAtLeast(0f),
                                    endY = size.height,
                                )
                                val startBrush = Brush.horizontalGradient(
                                    colors = listOf(cardContainerColor.copy(alpha = 0.62f), Color.Transparent),
                                    startX = 0f,
                                    endX = hEdge,
                                )
                                val endBrush = Brush.horizontalGradient(
                                    colors = listOf(Color.Transparent, cardContainerColor.copy(alpha = 0.62f)),
                                    startX = (size.width - hEdge).coerceAtLeast(0f),
                                    endX = size.width,
                                )
                                onDrawBehind {
                                    drawRect(topBrush)
                                    drawRect(bottomBrush)
                                    drawRect(startBrush)
                                    drawRect(endBrush)
                                }
                            }
                    )
                }

                // Top-right HUD controls: reset center + fullscreen overlay.
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AboutHoneycombResetButton(
                        visibleProvider = { isOffCenterState.value },
                        hazeState = hazeState,
                        hazeReady = hazeReady,
                        motionEnabled = motionEnabled,
                        onClick = {
                            controlsHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewportState.animateTo(
                                scope = scope,
                                targetPan = Offset.Zero,
                                targetZoom = 1f,
                                motionEnabled = motionEnabled,
                            )
                        },
                    )
                    AboutHoneycombHudIconButton(
                        icon = Icons.Outlined.OpenInFull,
                        contentDescription = stringResource(R.string.w16b_dev_open_fs),
                        hazeState = hazeState,
                        hazeReady = hazeReady,
                        onClick = {
                            controlsHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewportState.cancelAnimation()
                            morphPlacement = if (morphEnabled) {
                                cardCoordinates?.honeycombPlacement(geometry)
                            } else null
                            fullscreenOpen = true
                        },
                    )
                }

                // Bottom-center floating frosted focus pill.
                if (detailsVisible) {
                    AboutHoneycombFocusPill(
                        nodes = nodes,
                        nearestIndexProvider = { nearestIndexState.value },
                        hazeState = hazeState,
                        hazeReady = hazeReady,
                        motionEnabled = motionEnabled,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
            }

            if (fullscreenOpen) {
                AboutHoneycombFullscreenDialog(
                    nodes = nodes,
                    restingHalfExtents = restingHalfExtents,
                    cardViewport = viewportState,
                    cardGeometry = geometry,
                    morphPlacement = morphPlacement?.takeUnless { reduceMotion }?.copy(geometry = geometry),
                    detailsVisible = detailsVisible,
                    onDetailsVisibilityChange = { visible ->
                        preferencesScope.launch { AboutAppearanceStore.setHoneycombDetails(context, visible) }
                    },
                    motionEnabled = motionEnabled,
                    onMorphPlaced = {
                        if (avatarOwner != HoneycombAvatarOwner.HANDOFF) {
                            avatarOwner = HoneycombAvatarOwner.DIALOG
                        }
                    },
                    onRestoreCard = { camera ->
                        viewportState.snapImmediately(camera.pan, camera.zoom)
                        avatarOwner = HoneycombAvatarOwner.HANDOFF
                    },
                    onDismiss = {
                        morphPlacement = null
                        fullscreenOpen = false
                        avatarOwner = HoneycombAvatarOwner.CARD
                    },
                )
            }
        }
    }
}

@Composable
private fun AboutHoneycombResetButton(
    visibleProvider: () -> Boolean,
    hazeState: HazeState?,
    hazeReady: Boolean,
    motionEnabled: Boolean,
    onClick: () -> Unit,
    backdrop: Backdrop? = null,
) {
    AnimatedVisibility(
        visible = visibleProvider(),
        enter = if (motionEnabled) {
            fadeIn(AppMotionTokens.standardSpec()) + scaleIn(
                animationSpec = AppMotionTokens.standardSpec(),
                initialScale = 0.88f,
            )
        } else EnterTransition.None,
        exit = if (motionEnabled) {
            fadeOut(AppMotionTokens.expressiveSpec()) + scaleOut(
                animationSpec = AppMotionTokens.expressiveSpec(),
                targetScale = 0.88f,
            )
        } else ExitTransition.None,
    ) {
        AboutHoneycombHudIconButton(
            icon = Icons.Outlined.MyLocation,
            contentDescription = stringResource(R.string.w16b_dev_recenter),
            hazeState = hazeState,
            hazeReady = hazeReady,
            onClick = onClick,
            backdrop = backdrop,
        )
    }
}

@Composable
private fun AboutDevelopersHoneycombCanvas(
    nodes: List<HoneycombNode>,
    geometry: HoneycombGeometry,
    minZoom: Float,
    maxZoom: Float,
    viewportState: HoneycombViewportState,
    nearestIndexProvider: () -> Int,
    motionEnabled: Boolean,
    onCenterNodeChanged: () -> Unit,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    transformFrame: ((HoneycombNode, HoneycombTransformFrame) -> HoneycombTransformFrame)? = null,
) {
    val pitchPx = geometry.pitchPx
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val dark = isAppInDarkTheme()
    val glassActive = LocalAppThemeConfig.current.liquidGlassEnabled && !isLowBlurBudgetForced()
    val primaryColor = MaterialTheme.colorScheme.primary
    val avatarFallbackBg = MaterialTheme.colorScheme.surfaceVariant
    val activeBorderColor = if (glassActive) {
        Color.White.copy(alpha = if (dark) 0.62f else 0.88f)
    } else {
        primaryColor.copy(alpha = 0.85f)
    }
    val idleBorderColor = if (glassActive) {
        (if (dark) Color.White else Color.Black).copy(alpha = if (dark) 0.16f else 0.10f)
    } else {
        AppSurfaceTokens.divider().copy(alpha = 0.55f)
    }
    val clusterMaxUnit = remember(nodes) { honeycombClusterRadiusUnit(nodes).coerceAtLeast(1f) }
    val latestOnCenterChanged by rememberUpdatedState(onCenterNodeChanged)
    val latestMotionEnabled by rememberUpdatedState(motionEnabled)

    // Notify discrete haptic tick only when the centered node index changes during interaction.
    LaunchedEffect(nodes, viewportState) {
        var initialized = false
        snapshotFlow { nearestIndexProvider() }
            .distinctUntilChanged()
            .collect {
                if (initialized && viewportState.isDragging) {
                    latestOnCenterChanged()
                }
                initialized = true
            }
    }

    Box(
        modifier = modifier
            .pointerInput(nodes, geometry, minZoom, maxZoom, viewportState, interactive) {
                if (!interactive) return@pointerInput
                val canvasCenter = Offset(size.width * 0.5f, size.height * 0.5f + geometry.centerY)
                val rubberMinZoom = (minZoom - 0.12f).coerceAtLeast(0.4f)
                val rubberMaxZoom = maxZoom + 0.20f

                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    viewportState.cancelAnimation()
                    val velocityTracker = VelocityTracker()
                    var pastTouchSlop = false
                    var totalPan = Offset.Zero
                    var totalZoom = 1f
                    var usedMultiTouch = false
                    val touchSlop = viewConfiguration.touchSlop

                    while (true) {
                        val pass = if (pastTouchSlop) PointerEventPass.Initial else PointerEventPass.Main
                        val event = awaitPointerEvent(pass)
                        val pressedChanges = event.changes.filter { it.pressed }
                        if (pressedChanges.isEmpty()) break

                        if (pressedChanges.size > 1) {
                            usedMultiTouch = true
                            velocityTracker.resetTracking()
                        } else if (!usedMultiTouch) {
                            val single = pressedChanges.first()
                            velocityTracker.addPosition(single.uptimeMillis, single.position)
                        }

                        val panChange = event.calculatePan()
                        val zoomChange = event.calculateZoom()
                        val centroid = event.calculateCentroid(useCurrent = true)
                        totalPan += panChange
                        totalZoom *= zoomChange

                        if (!pastTouchSlop) {
                            val zoomMotion = abs(1f - totalZoom) * event.calculateCentroidSize(useCurrent = true)
                            if (totalPan.getDistance() > touchSlop ||
                                zoomMotion > touchSlop ||
                                pressedChanges.size > 1
                            ) {
                                pastTouchSlop = true
                                viewportState.isDragging = true
                            }
                        }

                        if (pastTouchSlop) {
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                            val oldZoom = viewportState.zoom.floatValue
                            val dampedZoomDelta = if (oldZoom < minZoom || oldZoom > maxZoom) {
                                1f + (zoomChange - 1f) * 0.35f
                            } else {
                                zoomChange
                            }
                            val nextZoom = (oldZoom * dampedZoomDelta).coerceIn(rubberMinZoom, rubberMaxZoom)
                            val currentPan = viewportState.currentPan
                            val zoomAnchoredPan = if (oldZoom != nextZoom && centroid.isFinite) {
                                val zoomRatio = nextZoom / oldZoom
                                val anchor = centroid - panChange - canvasCenter
                                val oldAnchor = unprojectHoneycombOffset(anchor, oldZoom, pitchPx, minZoom)
                                val newAnchor = unprojectHoneycombOffset(anchor, nextZoom, pitchPx, minZoom)
                                (currentPan - oldAnchor) * zoomRatio + newAnchor
                            } else {
                                currentPan
                            }
                            val maxPanRadius = clusterMaxUnit * pitchPx * nextZoom * 1.05f
                            val nextPan = stepHoneycombRubberBandPan(
                                currentPanPx = zoomAnchoredPan,
                                deltaPanPx = panChange,
                                maxPanRadiusPx = maxPanRadius,
                            )
                            viewportState.snapImmediately(nextPan, nextZoom)
                        }
                    }

                    if (pastTouchSlop) {
                        viewportState.isDragging = false
                        viewportState.lastDragEndedAtMs = SystemClock.uptimeMillis()
                        val targetZoom = viewportState.zoom.floatValue.coerceIn(minZoom, maxZoom)
                        val maxPanRadius = clusterMaxUnit * pitchPx * targetZoom * 1.05f
                        val velocity = if (!usedMultiTouch && latestMotionEnabled) {
                            val raw = velocityTracker.calculateVelocity()
                            Offset(raw.x.coerceIn(-4200f, 4200f), raw.y.coerceIn(-4200f, 4200f))
                        } else {
                            Offset.Zero
                        }
                        viewportState.flingAndSettle(
                            scope = scope,
                            velocity = velocity,
                            minZoom = minZoom,
                            maxZoom = maxZoom,
                            maxPanRadiusPx = maxPanRadius,
                            motionEnabled = latestMotionEnabled,
                        )
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        for (index in nodes.indices) {
            val node = nodes[index]
            Box(
                modifier = Modifier
                    .size(geometry.diameterDp)
                    .graphicsLayer {
                        val target = resolveHoneycombNodeFrame(
                            baseUnitOffset = node.baseUnitOffset,
                            panPx = viewportState.currentPan,
                            zoom = viewportState.zoom.floatValue,
                            pitchPx = pitchPx,
                            minZoom = minZoom,
                        )
                        val frame = transformFrame?.invoke(node, target) ?: target
                        translationX = frame.offsetX
                        translationY = frame.offsetY + geometry.centerY
                        scaleX = frame.scale
                        scaleY = frame.scale
                        alpha = frame.alpha
                    }
                    .clip(CircleShape)
                    .background(avatarFallbackBg)
                    .drawWithContent {
                        drawContent()
                        val isCentered = index == nearestIndexProvider()
                        val strokePx = (if (isCentered) 2.dp else 0.8.dp).toPx()
                        drawCircle(
                            color = if (isCentered) activeBorderColor else idleBorderColor,
                            radius = (size.minDimension - strokePx) * 0.5f,
                            style = Stroke(width = strokePx),
                        )
                    }
                    .semantics {
                        contentDescription = localizedString(R.string.w16b_dev_node_a11y_fmt, "${node.developer.name}，点击聚焦或查看 GitHub 主页", node.developer.name)
                    }
                    .clickable(enabled = interactive, role = Role.Button) {
                        if (viewportState.consumeShouldIgnoreClick()) return@clickable
                        val currentPan = viewportState.currentPan
                        val currentZoom = viewportState.zoom.floatValue
                        val currentFrame = resolveHoneycombNodeFrame(
                            baseUnitOffset = node.baseUnitOffset,
                            panPx = currentPan,
                            zoom = currentZoom,
                            pitchPx = pitchPx,
                            minZoom = minZoom,
                        )
                        val alreadyCentered =
                            index == nearestIndexProvider() && currentFrame.distanceToCenterPx <= pitchPx * 0.34f
                        if (alreadyCentered) {
                            uriHandler.openUri(node.developer.profileUrl)
                        } else {
                            val targetZoom = if (currentZoom < 0.96f) 1.04f else currentZoom
                            val targetPan = resolveHoneycombPanForNodeCenter(
                                node = node,
                                zoom = targetZoom,
                                pitchPx = pitchPx,
                            )
                            latestOnCenterChanged()
                            viewportState.animateTo(
                                scope = scope,
                                targetPan = targetPan,
                                targetZoom = targetZoom,
                                motionEnabled = motionEnabled,
                            )
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                AboutDeveloperAvatar(
                    developer = node.developer,
                    sizeHintDp = HONEYCOMB_AVATAR_SIZE_HINT,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun Modifier.honeycombHudPillSurface(
    hazeState: HazeState?,
    hazeReady: Boolean,
    backdrop: Backdrop? = null,
): Modifier {
    val dark = isAppInDarkTheme()
    val glassActive = LocalAppThemeConfig.current.liquidGlassEnabled && !isLowBlurBudgetForced()
    val contour = if (backdrop != null || glassActive) GlassCapsuleShape else CircleShape
    if (backdrop != null) {
        return appGlassDrawerSurface(
            backdrop = backdrop,
            shape = contour,
            darkTheme = dark,
            tuning = LocalLiquidGlassRenderConfig.current.tuning,
            forceLowBlurBudget = false,
        ).clip(contour)
    }
    val fallbackSurface = AppSurfaceTokens.surfaceContainerHigh().copy(
        alpha = if (hazeReady) {
            if (dark) 0.56f else 0.72f
        } else {
            0.92f
        }
    )
    val borderColor = if (glassActive) {
        (if (dark) Color.White else Color.Black).copy(alpha = if (dark) 0.18f else 0.10f)
    } else {
        AppSurfaceTokens.divider().copy(alpha = 0.50f)
    }
    val blurModifier = if (hazeState != null && hazeReady) {
        Modifier.unifiedBlur(
            hazeState = hazeState,
            enabled = true,
            shape = contour,
            surfaceType = BlurSurfaceType.GENERIC,
        )
    } else {
        Modifier
    }
    return this
        .clip(contour)
        .then(blurModifier)
        .background(fallbackSurface)
        .border(width = 0.8.dp, color = borderColor, shape = contour)
}

@Composable
private fun AboutHoneycombHudIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    hazeState: HazeState?,
    hazeReady: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = null,
) {
    Box(
        modifier = modifier
            .size(36.dp)
            .honeycombHudPillSurface(hazeState = hazeState, hazeReady = hazeReady, backdrop = backdrop)
            .clickable(role = Role.Button, onClickLabel = contentDescription, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = AppContentColors.primaryText(),
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun AboutHoneycombFocusPill(
    nodes: List<HoneycombNode>,
    nearestIndexProvider: () -> Int,
    hazeState: HazeState?,
    hazeReady: Boolean,
    motionEnabled: Boolean,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
) {
    val developer = nodes.getOrNull(nearestIndexProvider())?.developer ?: return
    val uriHandler = LocalUriHandler.current
    val enterSpec = AppMotionTokens.standardSpec<Float>()
    val exitSpec = AppMotionTokens.expressiveSpec<Float>()
    Row(
        modifier = modifier
            .widthIn(max = 280.dp)
            .honeycombHudPillSurface(hazeState = hazeState, hazeReady = hazeReady)
            .clickable(enabled = interactive, role = Role.Button, onClickLabel = localizedString(R.string.w16b_dev_open_gh_fmt, "打开 ${developer.name} 的 GitHub", developer.name)) {
                uriHandler.openUri(developer.profileUrl)
            }
            .padding(start = 8.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AnimatedContent(
            targetState = developer,
            contentKey = { it.githubLogin },
            transitionSpec = {
                if (motionEnabled) {
                    fadeIn(enterSpec) togetherWith fadeOut(exitSpec)
                } else {
                    EnterTransition.None togetherWith ExitTransition.None
                }
            },
            label = "honeycomb_focus_developer",
        ) { target ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AboutDeveloperAvatar(
                    developer = target,
                    sizeHintDp = 28.dp,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                )
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    AppText(
                        text = target.name,
                        style = com.android.purebilibili.core.ui.appCompactChipBaseTextStyle(),
                        fontWeight = FontWeight.SemiBold,
                        color = AppContentColors.primaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        tapToCopyEnabled = false,
                    )
                    AppText(
                        text = "@${target.githubLogin}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hazeReady) {
                            AppContentColors.primaryText().copy(alpha = 0.72f)
                        } else {
                            AppContentColors.secondaryText()
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        tapToCopyEnabled = false,
                    )
                }
                AppIcon(
                    imageVector = Icons.Outlined.OpenInNew,
                    contentDescription = null,
                    tint = if (hazeReady) {
                        AppContentColors.primaryText().copy(alpha = 0.72f)
                    } else {
                        AppContentColors.secondaryText()
                    },
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

private enum class HoneycombDialogPhase {
    OPENING, OPEN, SEEKING_BACK, CLOSING,
}

@Composable
private fun AboutHoneycombFullscreenDialog(
    nodes: List<HoneycombNode>,
    restingHalfExtents: Offset,
    cardViewport: HoneycombViewportState,
    cardGeometry: HoneycombGeometry,
    morphPlacement: HoneycombCardPlacement?,
    detailsVisible: Boolean,
    onDetailsVisibilityChange: (Boolean) -> Unit,
    motionEnabled: Boolean,
    onMorphPlaced: () -> Unit,
    onRestoreCard: (HoneycombCamera) -> Unit,
    onDismiss: () -> Unit,
) {
    val animateDialog = morphPlacement != null || motionEnabled
    var phase by remember { mutableStateOf(HoneycombDialogPhase.OPENING) }
    var progress by remember { mutableFloatStateOf(if (animateDialog) 0f else 1f) }
    var backStartProgress by remember { mutableFloatStateOf(1f) }
    val dark = isAppInDarkTheme()
    val blurAllowed = !isLowBlurBudgetForced() && LocalChromeBackdropRecordingAllowed.current &&
        shouldAllowRenderEffectBackedHazeEffect(Build.VERSION.SDK_INT)
    val adjustmentHaptic = rememberAppHapticFeedback(AppHapticScene.ADJUSTMENT)
    val controlsHaptic = rememberAppHapticFeedback(AppHapticScene.CONTROLS)
    val exitSpec = AppMotionTokens.expressiveSpec<Float>()
    val scope = rememberCoroutineScope()

    Dialog(
        onDismissRequest = { phase = HoneycombDialogPhase.CLOSING },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val dialogView = LocalView.current
        DisposableEffect(dialogView) {
            val window = (dialogView.parent as? DialogWindowProvider)?.window
            val originalDim = window?.attributes?.dimAmount
            val originalAnimations = window?.attributes?.windowAnimations
            if (window != null) {
                window.setDimAmount(0f)
                window.setWindowAnimations(0)
            }
            onDispose {
                if (window != null) {
                    if (originalDim != null) window.setDimAmount(originalDim)
                    if (originalAnimations != null) window.setWindowAnimations(originalAnimations)
                }
            }
        }

        ModalWindowBlurBehindEffect(
            enabled = blurAllowed,
            progress = { progress },
        )

        AppPopupWindowHost {
            val scrimAlpha = if (blurAllowed) {
                if (dark) 0.62f else 0.72f
            } else {
                0.94f
            }
            val scrimColor = AppSurfaceTokens.background()
            val visualWorkActive = rememberVisualWorkActive()
            val settled = phase == HoneycombDialogPhase.OPEN
            val recordHudBackdrop = settled && visualWorkActive && blurAllowed &&
                resolveHomeChromeLiquidGlassEnabled(LocalAppThemeConfig.current.liquidGlassEnabled, Build.VERSION.SDK_INT)
            val hudSource = if (recordHudBackdrop) {
                rememberChromeBackdropSource(backdropBackground = scrimColor)
            } else null
            val hudBackdrop = hudSource?.takeIf { it.isReady }?.backdrop
            val hazeState = if (settled && visualWorkActive && blurAllowed && (!recordHudBackdrop || detailsVisible)) {
                rememberRecoverableHazeState(userEnabled = true, initialBlurEnabled = true)
            } else null
            val hazeReady = hazeState != null && recoverableBlurEnabled(hazeState)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind { drawRect(scrimColor.copy(alpha = scrimAlpha * progress)) }
                    .safeDrawingPadding(),
            ) {
                val density = LocalDensity.current
                val widthPx = with(density) { maxWidth.toPx() }
                val heightPx = with(density) { maxHeight.toPx() }
                val geometry = with(density) {
                    resolveHoneycombGeometry(
                        restingHalfExtents = restingHalfExtents,
                        widthPx = widthPx,
                        heightPx = heightPx,
                        topInsetPx = 60.dp.toPx(),
                        bottomInsetPx = if (detailsVisible) {
                            72.dp.toPx() + (24.sp.toPx() - 24.dp.toPx()).coerceAtLeast(0f)
                        } else {
                            16.dp.toPx()
                        },
                        edgePaddingPx = if (maxWidth < 340.dp) 8.dp.toPx() else 16.dp.toPx(),
                        maxDiameter = if (maxWidth >= 600.dp) HONEYCOMB_AVATAR_SIZE_HINT else 68.dp,
                        density = density,
                        centerLiftPx = if (detailsVisible) 20.dp.toPx() else 0f,
                    )
                }
                val focusPillTop = with(density) {
                    (heightPx * 0.5f + geometry.centerY + geometry.clusterHalfHeightPx).toDp() + 16.dp
                }
                val pitchPx = geometry.pitchPx
                val initialCardCamera = remember { cardViewport.camera }
                val initialCardPitch = remember { cardGeometry.pitchPx }
                val initialFullscreenPitch = remember { pitchPx }
                val initialFullscreenCamera = remember {
                    initialCardCamera.reproject(
                        sourcePitch = initialCardPitch,
                        targetPitch = pitchPx,
                        zoomRange = HONEYCOMB_FULLSCREEN_MIN_ZOOM..HONEYCOMB_FULLSCREEN_MAX_ZOOM,
                    )
                }
                val viewportState = remember {
                    HoneycombViewportState(
                        pitchPx = pitchPx,
                        initialPan = initialFullscreenCamera.pan,
                        initialZoom = initialFullscreenCamera.zoom,
                    )
                }
                SideEffect { viewportState.updatePitch(pitchPx) }
                val cardCamera = remember(pitchPx, cardGeometry.pitchPx, viewportState) {
                    derivedStateOf {
                        val fullscreenCamera = viewportState.camera
                        val cardZoomRange = HONEYCOMB_CARD_MIN_ZOOM..HONEYCOMB_CARD_MAX_ZOOM
                        val initialPan = initialFullscreenCamera.pan * (pitchPx / initialFullscreenPitch)
                        if (fullscreenCamera.pan == initialPan && fullscreenCamera.zoom == initialFullscreenCamera.zoom) {
                            initialCardCamera.reproject(initialCardPitch, cardGeometry.pitchPx, cardZoomRange)
                        } else {
                            fullscreenCamera.reproject(pitchPx, cardGeometry.pitchPx, cardZoomRange)
                        }
                    }
                }
                val nearestIndexState = remember(nodes, pitchPx, viewportState) {
                    derivedStateOf {
                        resolveNearestHoneycombNodeIndex(
                            nodes = nodes,
                            panPx = viewportState.currentPan,
                            zoom = viewportState.zoom.floatValue,
                            pitchPx = pitchPx,
                        )
                    }
                }
                val isOffCenterState = remember(viewportState) {
                    derivedStateOf {
                        viewportState.currentPan.getDistance() > 14f ||
                            abs(viewportState.zoom.floatValue - 1f) > 0.06f
                    }
                }

                var stageOrigin by remember { mutableStateOf<Offset?>(null) }
                val ready = morphPlacement == null || stageOrigin != null
                val currentRestoreCard by rememberUpdatedState(onRestoreCard)
                val currentDismiss by rememberUpdatedState(onDismiss)
                val currentCardCamera by rememberUpdatedState(cardCamera)
                LaunchedEffect(phase, ready, animateDialog) {
                    val currentPhase = phase
                    if (!ready || currentPhase == HoneycombDialogPhase.OPEN ||
                        currentPhase == HoneycombDialogPhase.SEEKING_BACK
                    ) return@LaunchedEffect

                    val closing = currentPhase == HoneycombDialogPhase.CLOSING
                    val target = if (closing) 0f else 1f
                    if (closing) viewportState.cancelAnimation()
                    if (animateDialog) {
                        Animatable(progress).animateTo(
                            target,
                            animationSpec = if (closing) exitSpec else AppMotionTokens.resolveSpatialSpec(),
                        ) {
                            if (phase == currentPhase) progress = value.coerceIn(0f, 1f)
                        }
                    } else {
                        progress = target
                    }
                    if (phase != currentPhase) return@LaunchedEffect
                    if (closing) {
                        // 先让 Dialog 绘制落位末帧，再恢复原卡片的头像和材质采样。
                        val handoff = morphPlacement != null
                        if (handoff) withFrameNanos { }
                        currentRestoreCard(currentCardCamera.value)
                        // 原卡片和 Dialog 分属两个窗口，保留末帧覆盖原卡片的重绘。
                        if (handoff) withFrameNanos { }
                        currentDismiss()
                    } else {
                        phase = HoneycombDialogPhase.OPEN
                    }
                }

                ModalWindowBackHandler(
                    enabled = phase != HoneycombDialogPhase.CLOSING,
                    predictive = animateDialog && LocalPredictiveBackGestureEnabled.current,
                    onStarted = {
                        viewportState.cancelAnimation()
                        viewportState.isDragging = false
                        backStartProgress = progress
                        phase = HoneycombDialogPhase.SEEKING_BACK
                    },
                    onProgress = { backProgress ->
                        if (phase == HoneycombDialogPhase.SEEKING_BACK) {
                            progress = backStartProgress * (1f - backProgress)
                        }
                    },
                    onCancelled = {
                        if (phase == HoneycombDialogPhase.SEEKING_BACK) phase = HoneycombDialogPhase.OPENING
                    },
                    onCompleted = { phase = HoneycombDialogPhase.CLOSING },
                )

                val primaryColor = MaterialTheme.colorScheme.primary
                val interactive = settled
                val canvasTransition = if (morphPlacement != null) {
                    Modifier
                        .onGloballyPositioned {
                            val origin = it.localToScreen(Offset.Zero)
                            if (origin.isFinite) {
                                stageOrigin = origin
                                onMorphPlaced()
                            }
                        }
                        .drawWithContent {
                            val origin = stageOrigin ?: return@drawWithContent
                            val source = morphPlacement.visibleBounds.translate(-origin)
                            val fraction = progress
                            clipRect(
                                left = lerp(source.left, 0f, fraction),
                                top = lerp(source.top, 0f, fraction),
                                right = lerp(source.right, size.width, fraction),
                                bottom = lerp(source.bottom, size.height, fraction),
                            ) {
                                this@drawWithContent.drawContent()
                            }
                        }
                } else {
                    Modifier.graphicsLayer {
                        alpha = progress
                        val scale = lerp(0.96f, 1f, progress)
                        scaleX = scale
                        scaleY = scale
                    }
                }

                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .then(if (hazeState != null) Modifier.hazeSourceCompat(hazeState) else Modifier)
                        // Record the stage as a sibling of the HUD so its controls never sample themselves.
                        .then(hudSource?.modifier ?: Modifier)
                        .drawWithCache {
                            val glowAlpha = if (dark) 0.16f else 0.10f
                            val glowBrush = Brush.radialGradient(
                                colors = listOf(primaryColor, primaryColor.copy(alpha = 0f)),
                                center = Offset(size.width * 0.5f, size.height * 0.5f + geometry.centerY),
                                radius = (size.minDimension * 0.62f).coerceAtLeast(1f),
                            )
                            onDrawBehind {
                                drawRect(glowBrush, alpha = progress * glowAlpha)
                            }
                        },
                ) {
                    AboutDevelopersHoneycombCanvas(
                        nodes = nodes,
                        geometry = geometry,
                        minZoom = HONEYCOMB_FULLSCREEN_MIN_ZOOM,
                        maxZoom = HONEYCOMB_FULLSCREEN_MAX_ZOOM,
                        viewportState = viewportState,
                        nearestIndexProvider = { nearestIndexState.value },
                        motionEnabled = motionEnabled,
                        interactive = interactive,
                        onCenterNodeChanged = {
                            adjustmentHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        },
                        modifier = Modifier.matchParentSize().then(canvasTransition),
                        transformFrame = morphPlacement?.let { placement ->
                            transform@{ node, target ->
                                val origin = stageOrigin ?: return@transform target
                                val fraction = progress
                                if (fraction >= 1f) return@transform target

                                val camera = cardCamera.value
                                val source = resolveHoneycombNodeFrame(
                                    baseUnitOffset = node.baseUnitOffset,
                                    panPx = camera.pan,
                                    zoom = camera.zoom,
                                    pitchPx = placement.geometry.pitchPx,
                                )
                                val sourceCenter = placement.bounds.center - origin +
                                    Offset(0f, placement.geometry.centerY)
                                val targetCenter = Offset(widthPx * 0.5f, heightPx * 0.5f + geometry.centerY)
                                val sourceOffset = sourceCenter - targetCenter
                                target.copy(
                                    offsetX = lerp(sourceOffset.x + source.offsetX, target.offsetX, fraction),
                                    offsetY = lerp(sourceOffset.y + source.offsetY, target.offsetY, fraction),
                                    scale = lerp(
                                        source.scale * placement.geometry.diameterPx / geometry.diameterPx,
                                        target.scale,
                                        fraction,
                                    ),
                                    alpha = lerp(source.alpha, target.alpha, fraction),
                                )
                            }
                        },
                    )
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .graphicsLayer { alpha = progress },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .honeycombHudPillSurface(hazeState = hazeState, hazeReady = hazeReady, backdrop = hudBackdrop)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        AppText(
                            text = stringResource(R.string.w16b_dev_pan_zoom_hint),
                            style = MaterialTheme.typography.labelMedium,
                            color = AppContentColors.primaryText(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            tapToCopyEnabled = false,
                        )
                    }
                    Row(
                        modifier = Modifier.padding(start = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AboutHoneycombResetButton(
                            visibleProvider = { interactive && isOffCenterState.value },
                            hazeState = hazeState,
                            hazeReady = hazeReady,
                            backdrop = hudBackdrop,
                            motionEnabled = motionEnabled,
                            onClick = {
                                controlsHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewportState.animateTo(
                                    scope = scope,
                                    targetPan = Offset.Zero,
                                    targetZoom = 1f,
                                    motionEnabled = motionEnabled,
                                )
                            },
                        )
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .honeycombHudPillSurface(
                                    hazeState = hazeState,
                                    hazeReady = hazeReady,
                                    backdrop = hudBackdrop,
                                )
                                .toggleable(
                                    value = detailsVisible,
                                    enabled = interactive,
                                    role = Role.Switch,
                                    onValueChange = onDetailsVisibilityChange,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            AppIcon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = stringResource(R.string.about_honeycomb_show_developer_details),
                                tint = if (detailsVisible) primaryColor else AppContentColors.primaryText(),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        AboutHoneycombHudIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.w16b_dev_close_fs),
                            hazeState = hazeState,
                            hazeReady = hazeReady,
                            backdrop = hudBackdrop,
                            onClick = {
                                controlsHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                phase = HoneycombDialogPhase.CLOSING
                            },
                        )
                    }
                }

                if (detailsVisible) {
                    AboutHoneycombFocusPill(
                        nodes = nodes,
                        nearestIndexProvider = { nearestIndexState.value },
                        hazeState = hazeState,
                        hazeReady = hazeReady,
                        motionEnabled = motionEnabled,
                        interactive = interactive,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset(y = focusPillTop)
                            .padding(horizontal = 20.dp)
                            .graphicsLayer { alpha = progress },
                    )
                }
            }
        }
    }
}
