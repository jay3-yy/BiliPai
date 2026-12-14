package com.android.purebilibili.core.ui.transition

import android.graphics.Rect as AndroidRect
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.android.purebilibili.core.ui.AppShapes
import java.lang.ref.WeakReference
import kotlin.math.abs
import kotlin.math.roundToInt

internal val LocalVideoCardSourceTrackingEnabled = compositionLocalOf { false }

/** 只跟随实际卡片组合存活；返回时重新测量同一实例，不按视频编号认领新卡片。 */
internal class VideoCardSourceInstance(
    val bvid: String,
    val view: View,
    val shape: Shape,
    val density: Density,
    val layoutDirection: LayoutDirection,
    val sharedSource: com.android.purebilibili.navigation3.NavigationSharedContainerSource? = null,
    val returnHandledByOwner: Boolean = false,
    val sourceLayout: VideoCardSourceLayout? = null,
) {
    var coordinates: LayoutCoordinates? = null
    val returnLanding = if (returnHandledByOwner) null else sharedSource?.origin?.returnLanding ?: NavigationReturnLanding()

    fun boundsInRoot(): Rect? = coordinates?.takeIf { it.isAttached }?.videoCardSourceBoundsInRoot()

    fun bounds(windowCoordinates: Boolean, allowPartial: Boolean = false): AndroidRect? {
        val coordinates = coordinates?.takeIf { it.isAttached } ?: return null
        if (!view.isAttachedToWindow) return null
        val origin = coordinates.localToWindow(Offset.Zero)
        val topRight = coordinates.localToWindow(Offset(coordinates.size.width.toFloat(), 0f))
        val bottomLeft = coordinates.localToWindow(Offset(0f, coordinates.size.height.toFloat()))
        val bottom = coordinates.localToWindow(Offset(coordinates.size.width.toFloat(), coordinates.size.height.toFloat()))
        // 窗口协议只接收轴对齐的原尺寸截图，不能用对角线包围盒代替旋转或缩放后的卡片。
        if (!sameVideoCardBounds(
                Rect(origin, bottom),
                Rect(origin, origin + Offset(coordinates.size.width.toFloat(), coordinates.size.height.toFloat())),
            ) || abs(topRight.y - origin.y) > 1f || abs(bottomLeft.x - origin.x) > 1f ||
            abs(topRight.x - bottom.x) > 1f || abs(bottomLeft.y - bottom.y) > 1f) return null
        val full = Rect(origin, bottom)
        val visible = coordinates.boundsInWindow()
        // 有完整录制像素时可从部分可见的整卡展开；窗口截图仍要求完整可见。
        if (full.width <= 1f || full.height <= 1f || visible.width <= 1f || visible.height <= 1f) return null
        if (!allowPartial && !sameVideoCardBounds(full, visible)) return null
        val offset = IntArray(2)
        if (!windowCoordinates) {
            val screen = IntArray(2)
            view.getLocationOnScreen(screen)
            view.getLocationInWindow(offset)
            offset[0] = screen[0] - offset[0]
            offset[1] = screen[1] - offset[1]
        }
        return AndroidRect(
            (full.left + offset[0]).roundToInt(), (full.top + offset[1]).roundToInt(),
            (full.right + offset[0]).roundToInt(), (full.bottom + offset[1]).roundToInt(),
        )
    }

    fun radiusPx(): Float = AppShapes.transitionCornerRadiusPx(
        shape, Size(coordinates?.size?.width?.toFloat() ?: 0f, coordinates?.size?.height?.toFloat() ?: 0f), layoutDirection, density,
    )
}

internal fun sameVideoCardBounds(first: Rect, second: Rect): Boolean =
    abs(first.left - second.left) <= 1f && abs(first.top - second.top) <= 1f &&
        abs(first.right - second.right) <= 1f && abs(first.bottom - second.bottom) <= 1f

internal fun isCompatibleVideoCardReturnGeometry(
    currentWidth: Int,
    currentHeight: Int,
    expectedWidth: Int,
    expectedHeight: Int,
    currentRadiusPx: Float?,
    expectedRadiusPx: Float,
): Boolean = currentWidth > 1 && currentHeight > 1 &&
    currentRadiusPx == expectedRadiusPx &&
    abs(currentWidth - expectedWidth) <= 1 &&
    abs(currentHeight - expectedHeight) <= 1

/** 返回时校验最新可见矩形：允许在同窗口内平移，但尺寸差超 1px 或圆角变化时拒绝回卡。 */
internal fun resolveCompatibleVideoCardReturnBounds(
    currentBounds: AndroidRect?,
    expectedBounds: AndroidRect,
    currentRadiusPx: Float?,
    expectedRadiusPx: Float,
): AndroidRect? {
    val current = currentBounds ?: return null
    return current.takeIf {
        isCompatibleVideoCardReturnGeometry(
            currentWidth = it.width(),
            currentHeight = it.height(),
            expectedWidth = expectedBounds.width(),
            expectedHeight = expectedBounds.height(),
            currentRadiusPx = currentRadiusPx,
            expectedRadiusPx = expectedRadiusPx,
        )
    }
}

private fun resolveClosestVideoCardSourceCandidate(
    candidates: List<VideoCardSourceInstance>,
    clickedBounds: Rect,
): VideoCardSourceInstance? {
    if (candidates.isEmpty()) return null
    val maxDx = maxOf(clickedBounds.width * 0.5f, 24f)
    val maxDy = maxOf(clickedBounds.height * 0.5f, 24f)
    var best: VideoCardSourceInstance? = null
    var bestDistSq = Float.POSITIVE_INFINITY
    for (candidate in candidates) {
        val actual = candidate.boundsInRoot() ?: continue
        val dx = actual.center.x - clickedBounds.center.x
        val dy = actual.center.y - clickedBounds.center.y
        if (abs(dx) > maxDx || abs(dy) > maxDy) continue
        val distSq = dx * dx + dy * dy
        if (distSq < bestDistSq) {
            bestDistSq = distSq
            best = candidate
        }
    }
    return best
}

/** 返回只测量打开时的实例；同视频的新组合不能接替落点。 */
internal class VideoCardSourceAnchor(source: VideoCardSourceInstance) {
    private val reference = WeakReference(source)

    fun requestReturnLanding(triggerImmediately: Boolean = false) {
        val source = reference.get() ?: return
        // 系统结束回调可能晚于窗口切换，不能留到来源窗口下次恢复时播放。
        if (!VideoCardSourceInstances.isAttached(source) || !source.view.hasWindowFocus() ||
            !source.coordinates.isVisibleReturnLanding()
        ) return
        source.returnLanding?.request(
            NavigationReturnLandingImpulse(triggerImmediately = triggerImmediately),
        )
    }

    fun prepareSharedFallback(target: com.android.purebilibili.navigation3.BiliPaiNavKey): Boolean {
        val source = reference.get()?.takeIf { VideoCardSourceInstances.isAttached(it) } ?: return false
        val shared = source.sharedSource ?: return false
        if (!shared.activate(target)) return false
        val matchesClickedVideo = matchesClickedVideoCardSource(
            lastClickedSourceKey = com.android.purebilibili.core.util.CardPositionManager.lastClickedVideoSourceKey,
            lastClickedInstanceId = com.android.purebilibili.core.util.CardPositionManager.lastClickedVideoSourceInstanceId,
            bvid = source.bvid,
            sourceIdentity = shared.origin.sourceIdentity,
        )
        val resolvedLayout = if (matchesClickedVideo) {
            com.android.purebilibili.core.util.CardPositionManager.lastClickedVideoSourceLayout
        } else {
            source.sourceLayout
        }
        shared.origin.videoCardSourceLayout = resolvedLayout
        shared.origin.coverFractionInSource = if (matchesClickedVideo) {
            com.android.purebilibili.feature.settings.resolveNormalizedCoverFractionInCard(
                cardBounds = com.android.purebilibili.core.util.CardPositionManager.lastClickedCardBounds,
                coverBounds = com.android.purebilibili.core.util.CardPositionManager.lastClickedCoverBounds,
                sourceLayout = resolvedLayout,
            )
        } else null
        com.android.purebilibili.navigation3.SystemWindowControlNeighbors.linkShared(this, shared.origin)
        return true
    }

    fun hasCoordinates(coordinates: LayoutCoordinates?): Boolean = coordinates != null &&
        reference.get()?.let { VideoCardSourceInstances.isAttached(it) && it.coordinates === coordinates } == true

    fun belongsToWindow(decor: View): Boolean = reference.get()?.let {
        VideoCardSourceInstances.isAttached(it) && it.view.rootView === decor.rootView
    } == true
    fun bounds(windowCoordinates: Boolean, allowPartial: Boolean = false): AndroidRect? = reference.get()
        ?.takeIf { VideoCardSourceInstances.isAttached(it) }?.bounds(windowCoordinates, allowPartial)

    fun radiusPx(): Float? = reference.get()
        ?.takeIf { VideoCardSourceInstances.isAttached(it) }?.radiusPx()

    fun matchesWindowGeometry(
        decor: View,
        expectedBounds: AndroidRect,
        expectedRadiusPx: Float,
        windowCoordinates: Boolean,
        allowPartial: Boolean,
    ): Boolean = belongsToWindow(decor) &&
        bounds(windowCoordinates, allowPartial) == expectedBounds &&
        radiusPx() == expectedRadiusPx

    /** 返回时允许来源卡片在同窗口内平移，只要可见且宽高与圆角未改变就返回最新落点。 */
    fun resolveReturnBounds(
        decor: View,
        expectedBounds: AndroidRect,
        expectedRadiusPx: Float,
        windowCoordinates: Boolean,
        allowPartial: Boolean,
    ): AndroidRect? {
        if (!belongsToWindow(decor)) return null
        return resolveCompatibleVideoCardReturnBounds(
            currentBounds = bounds(windowCoordinates, allowPartial),
            expectedBounds = expectedBounds,
            currentRadiusPx = radiusPx(),
            expectedRadiusPx = expectedRadiusPx,
        )
    }

    fun cornerRadiusDp(): Int? = reference.get()?.takeIf { VideoCardSourceInstances.isAttached(it) }
        ?.let { (it.radiusPx() / it.density.density).roundToInt() }

    fun boundsInRoot(allowPartial: Boolean = false): Rect? = reference.get()?.takeIf {
        VideoCardSourceInstances.isAttached(it) && it.bounds(windowCoordinates = true, allowPartial = allowPartial) != null
    }?.boundsInRoot()
}

/** 主线程访问；返回锚点只弱引用来源，Lazy 项回收后不保活页面。 */
internal object VideoCardSourceInstances {
    private val sources = mutableSetOf<VideoCardSourceInstance>()
    private var clickedSource: WeakReference<VideoCardSourceInstance>? = null

    fun attach(source: VideoCardSourceInstance) { sources.add(source) }
    fun detach(source: VideoCardSourceInstance) {
        sources.remove(source)
        source.coordinates = null
    }

    fun recordClick(bvid: String, bounds: Rect) {
        val candidates = sources.filter {
            it.bvid == bvid && it.view.hasWindowFocus() && it.coordinates?.isAttached == true
        }
        val matched = candidates.singleOrNull {
            it.boundsInRoot()?.let { actual -> sameVideoCardBounds(actual, bounds) } == true
        } ?: candidates.singleOrNull()
            ?: resolveClosestVideoCardSourceCandidate(candidates, bounds)
        clickedSource = matched?.let {
            it.returnLanding?.clear()
            WeakReference(it)
        }
    }

    fun takeAnchor(bvid: String): VideoCardSourceAnchor? {
        val source = clickedSource?.get()
        clickedSource = null
        return source?.takeIf { it.bvid == bvid && it in sources }?.let(::VideoCardSourceAnchor)
    }

    fun hasClickedAnchor(bvid: String): Boolean =
        clickedSource?.get()?.let { it.bvid == bvid && it in sources } == true

    fun clearClickedAnchor(bvid: String) {
        if (clickedSource?.get()?.bvid == bvid) clickedSource = null
    }

    fun isAttached(source: VideoCardSourceInstance): Boolean = source in sources
}

internal data class VideoCardSharedIdentity(val bvid: String, val instanceId: Long)

/**
 * `CardPositionManager.lastClickedVideoSourceKey` 存为 `"$route:$bvid"`，而卡片锚点持有纯 `bvid`；
 * 匹配时取冒号后的视频标识，并在同页多实例场景下同步核对 `instanceId`。
 */
internal fun matchesClickedVideoCardSource(
    lastClickedSourceKey: String?,
    lastClickedInstanceId: Long?,
    bvid: String,
    sourceIdentity: Any?,
): Boolean {
    val normalizedBvid = bvid.trim()
    if (normalizedBvid.isEmpty()) return false
    val key = lastClickedSourceKey?.trim().orEmpty()
    if (key.isEmpty()) return false
    val clickedBvid = if (':' in key) key.substringAfterLast(':') else key
    if (clickedBvid != normalizedBvid) return false
    if (sourceIdentity is VideoCardSharedIdentity && lastClickedInstanceId != null) {
        return sourceIdentity.instanceId == lastClickedInstanceId
    }
    return true
}

/** 只登记卡片实例和实测位置；像素复用既有卡片录制层，不重复捕获。 */
@Composable
internal fun Modifier.videoCardSourceAnchor(
    bvid: String,
    shape: Shape,
    // 导航内容外的横条显式启用；页面卡片仍沿用原有导航作用域开关。
    enabled: Boolean = LocalVideoCardSourceTrackingEnabled.current,
    sharedSource: com.android.purebilibili.navigation3.NavigationSharedContainerSource? = null,
    drawSharedContent: Boolean = true,
    recordSharedSourceLayer: Boolean = true,
    returnHandledByOwner: Boolean = false,
    landingStyle: NavigationReturnLandingStyle = NavigationReturnLandingStyle.CONTROL,
    // 卡片自身布局：系统接口落位按它取与引擎一致的压缩行程。
    sourceLayout: VideoCardSourceLayout? = null,
    sourceInstanceId: Long? = null,
    sourceFeedback: Modifier = Modifier,
    onPositioned: ((LayoutCoordinates) -> Unit)? = null,
): Modifier {
    if (!enabled || bvid.isBlank()) {
        return (if (onPositioned == null) this else onPlaced(onPositioned)).then(sourceFeedback)
    }
    val view = LocalView.current
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val fallback = sharedSource ?: com.android.purebilibili.navigation3.rememberNavigationSharedContainerSource(
        if (sourceInstanceId == null) bvid else remember(bvid, sourceInstanceId) {
            VideoCardSharedIdentity(bvid, sourceInstanceId)
        },
    )
    val source = remember(bvid, view, shape, density, direction, fallback, returnHandledByOwner, sourceLayout) {
        VideoCardSourceInstance(bvid, view, shape, density, direction, fallback, returnHandledByOwner, sourceLayout)
    }
    DisposableEffect(source) {
        VideoCardSourceInstances.attach(source)
        onDispose {
            source.returnLanding?.clear()
            VideoCardSourceInstances.detach(source)
        }
    }
    return onPlaced {
        source.coordinates = it
        onPositioned?.invoke(it)
    }.navigationReturnLanding(
        source.returnLanding,
        sharedBoundsReleased = fallback?.origin?.sharedBounds == null,
        style = landingStyle,
        sourceLayout = sourceLayout,
        isSourceVisible = { source.coordinates.isVisibleReturnLanding() },
    // 系统窗口锚点保留布局原尺寸，共享录制只取内容，按压比例由容器接续一次。
    ).then(sourceFeedback).then(
        if (drawSharedContent) com.android.purebilibili.navigation3.navigationSharedContainerSourceModifier(
            source = fallback,
            shape = shape,
            recordSourceLayer = recordSharedSourceLayer,
        )
        else Modifier,
    )
}
