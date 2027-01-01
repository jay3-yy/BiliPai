package com.android.purebilibili.feature.settings

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.transition.NavigationReturnLanding
import com.android.purebilibili.core.ui.transition.VideoCardSourceLayout
import com.android.purebilibili.core.ui.transition.sameVideoCardBounds
import com.android.purebilibili.navigation3.BiliPaiNavKey
import com.android.purebilibili.navigation3.SettingsSharedContainerBounds
import com.android.purebilibili.navigation3.SystemWindowControlNeighbors
import kotlin.math.abs

/**
 * 页面上报给共享容器的顶/底导航栏通栏遮挡边界（宿主像素坐标系）。
 * 卡片进入或返回落槽时，若源卡片被导航栏部分遮挡，飞行容器据此在宿主坐标系平滑裁切被遮挡一侧，
 * 避免卡片在返回途中压在导航栏上方、落位最后一帧才突然被导航栏重新遮挡。
 */
internal data class SharedContainerChromeOcclusionBounds(
    val topOcclusionPx: Float = 0f,
    val bottomOcclusionPx: Float = Float.POSITIVE_INFINITY,
)

internal class SettingsSharedContainerOrigin(
    val owner: BiliPaiNavKey,
    color: Color,
    val sourceIdentity: Any? = null,
) {
    var coordinates: LayoutCoordinates? = null
    var available by mutableStateOf(false)
    var color by mutableStateOf(color)
    var topRadius by mutableStateOf(0.dp)
    var bottomRadius by mutableStateOf(0.dp)
    var sharedBounds by mutableStateOf<SettingsSharedContainerBounds?>(null)
    val returnLanding = NavigationReturnLanding()
    var radiusUpdater: ((LayoutCoordinates) -> Unit)? = null
    var capturedRectInHost: Rect? = null
    var pressedRectInHost: Rect? = null
    var capturedHostSize: IntSize = IntSize.Zero
    var depthZoomPivot: Offset = Offset(0.5f, 0.5f)
    var resolveSourceRectInHost: (() -> Rect?)? = null
    var capturedOcclusionBounds: SharedContainerChromeOcclusionBounds? = null
    var resolveOcclusionBoundsInHost: (() -> SharedContainerChromeOcclusionBounds?)? = null
    var captureGeneration by mutableIntStateOf(0)
    var releaseCapturedLayer: (() -> Unit)? = null
    var capturedSourceLayer by mutableStateOf<GraphicsLayer?>(null)
    var capturedSourceBitmap by mutableStateOf<ImageBitmap?>(null)
    var capturedSourceLayerWidth: Float = 0f
    var capturedSourceLayerHeight: Float = 0f
    var coverFractionInSource: Rect? = null
    var videoCardSourceLayout: VideoCardSourceLayout? = null

    /** 只允许当前目的地结束这次捕获。来源仍在列表中时，普通重绘不应再次录制。 */
    fun finishNavigationCapture(bounds: SettingsSharedContainerBounds) {
        if (sharedBounds !== bounds) return
        sharedBounds = null
        if (bounds.captureGeneration == captureGeneration) discardPendingCapture()
    }

    fun discardPendingCapture() {
        if (sharedBounds != null) return
        SystemWindowControlNeighbors.clearSharedOrigin(this)
        pressedRectInHost = null
        capturedOcclusionBounds = null
        resolveOcclusionBoundsInHost = null
        captureGeneration = 0
        releaseCapturedLayer?.invoke()
        releaseCapturedLayer = null
        capturedSourceBitmap = null
        capturedSourceLayerWidth = 0f
        capturedSourceLayerHeight = 0f
        coverFractionInSource = null
        videoCardSourceLayout = null
    }

    /** 退后台或内存裁剪时归还来源快照图层与位图，保留几何归属供回前台后重录或平滑降级。 */
    fun releaseBackgroundSnapshots() {
        releaseCapturedLayer?.invoke()
        releaseCapturedLayer = null
        capturedSourceLayer = null
        capturedSourceBitmap = null
        capturedSourceLayerWidth = 0f
        capturedSourceLayerHeight = 0f
    }
}

/** 主线程登记存活的共享容器来源，供退后台与内存裁剪统一释放快照图层与位图。 */
internal object SettingsSharedContainerSnapshotRegistry {
    private val origins = java.util.Collections.newSetFromMap(
        java.util.WeakHashMap<SettingsSharedContainerOrigin, Boolean>(),
    )

    fun register(origin: SettingsSharedContainerOrigin) {
        origins.add(origin)
    }

    fun unregister(origin: SettingsSharedContainerOrigin) {
        origins.remove(origin)
    }

    fun releaseAll() {
        origins.toList().forEach { it.releaseBackgroundSnapshots() }
    }
}

/**
 * 将视频卡片实测封面矩形归一化到整卡录制图层 `[0, 1]` 坐标系内，
 * 供飞行期将封面与标题/UP 信息区拆成两拍独立交接；纯封面卡片或无效矩形返回 null。
 */
internal fun resolveNormalizedCoverFractionInCard(
    cardBounds: Rect?,
    coverBounds: Rect?,
    sourceLayout: VideoCardSourceLayout?,
): Rect? {
    if (sourceLayout == VideoCardSourceLayout.COVER_ONLY) return null
    val card = cardBounds?.takeIf {
        it.left.isFinite() && it.top.isFinite() && it.right.isFinite() && it.bottom.isFinite() &&
            it.width > 1f && it.height > 1f
    } ?: return null
    val cover = coverBounds?.takeIf {
        it.left.isFinite() && it.top.isFinite() && it.right.isFinite() && it.bottom.isFinite() &&
            it.width > 1f && it.height > 1f
    } ?: return null
    val left = ((cover.left - card.left) / card.width).coerceIn(0f, 1f)
    val top = ((cover.top - card.top) / card.height).coerceIn(0f, 1f)
    val right = ((cover.right - card.left) / card.width).coerceIn(0f, 1f)
    val bottom = ((cover.bottom - card.top) / card.height).coerceIn(0f, 1f)
    val width = right - left
    val height = bottom - top
    if (width < 0.15f || height < 0.15f) return null
    // 封面几乎铺满整卡（无独立信息区）时无需分层交接。
    if (width > 0.96f && height > 0.94f) return null
    return Rect(left, top, right, bottom)
}

/**
 * 将被覆盖父页的景深缩放锚点从屏幕正中向点击来源卡片中心偏置 35%，
 * 让背景以来源位置为视觉焦点轻推后退并收敛在 [0.25, 0.75] 防止边缘过度拉伸。
 */
internal fun resolveSourceBiasedDepthPivot(
    sourceRect: Rect?,
    hostSize: IntSize,
): Offset {
    if (sourceRect == null || hostSize.width <= 1 || hostSize.height <= 1) {
        return Offset(0.5f, 0.5f)
    }
    if (!sourceRect.left.isFinite() || !sourceRect.top.isFinite() ||
        !sourceRect.right.isFinite() || !sourceRect.bottom.isFinite()
    ) return Offset(0.5f, 0.5f)
    val centerX = (sourceRect.center.x / hostSize.width.toFloat()).coerceIn(0f, 1f)
    val centerY = (sourceRect.center.y / hostSize.height.toFloat()).coerceIn(0f, 1f)
    return Offset(
        x = (0.5f + (centerX - 0.5f) * 0.35f).coerceIn(0.25f, 0.75f),
        y = (0.5f + (centerY - 0.5f) * 0.35f).coerceIn(0.25f, 0.75f),
    )
}

/**
 * 恢复来源节点在宿主坐标系下的静止未裁切矩形。
 * 被覆盖父页在过渡期间会围绕景深锚点缩放（> 1f），这里按实测缩放比与真实偏置锚点反算静止落点，
 * 同时避免卡片按压缩放（< 1f）偏移左上角。
 */
internal fun resolveUnscaledSharedSourceRectInHost(
    coordinates: LayoutCoordinates,
    hostOrigin: Offset,
    hostSize: IntSize,
    pivotFraction: Offset = Offset(0.5f, 0.5f),
): Rect? {
    if (!coordinates.isAttached) return null
    val width = coordinates.size.width.toFloat()
    val height = coordinates.size.height.toFloat()
    if (width <= 1f || height <= 1f) return null
    val p0 = coordinates.localToRoot(Offset.Zero)
    val p1 = coordinates.localToRoot(Offset(width, height))
    return restingSharedSourceRect(p0, p1, width, height, hostOrigin, hostSize, pivotFraction)
}

/** 只接续以中心等比缩小的来源。父页景深放大和非等比变换不属于按压。 */
internal fun pressedSharedSourceRect(rest: Rect, visual: Offset): Rect? {
    if (visual.x <= 1f || visual.y <= 1f || visual.x >= rest.width || visual.y >= rest.height) return null
    val scaledHeight = rest.height * (visual.x / rest.width)
    if (abs(scaledHeight - visual.y) > 1f) return null
    val half = Offset(visual.x, scaledHeight) * 0.5f
    return Rect(rest.center - half, rest.center + half)
}

internal fun restingSharedSourceRect(
    p0: Offset,
    p1: Offset,
    width: Float,
    height: Float,
    hostOrigin: Offset,
    hostSize: IntSize,
    pivotFraction: Offset = Offset(0.5f, 0.5f),
): Rect {
    val centerInRoot = Offset((p0.x + p1.x) * 0.5f, (p0.y + p1.y) * 0.5f)
    val scaleX = abs(p1.x - p0.x) / width
    val restingCenter = if (scaleX > 1.001f && hostSize.width > 1 && hostSize.height > 1) {
        val px = pivotFraction.x.coerceIn(0f, 1f)
        val py = pivotFraction.y.coerceIn(0f, 1f)
        val pivotInRootX = hostOrigin.x + hostSize.width * px
        val pivotInRootY = hostOrigin.y + hostSize.height * py
        Offset(
            (centerInRoot.x - pivotInRootX) / scaleX + hostSize.width * px,
            (centerInRoot.y - pivotInRootY) / scaleX + hostSize.height * py,
        )
    } else {
        centerInRoot - hostOrigin
    }
    return Rect(
        left = restingCenter.x - width * 0.5f,
        top = restingCenter.y - height * 0.5f,
        right = restingCenter.x + width * 0.5f,
        bottom = restingCenter.y + height * 0.5f,
    )
}

/**
 * 校验共享容器来源矩形在当前宿主窗口尺寸下是否仍有效：
 * - 有实时测量值时，要求矩形仍与当前宿主视口相交，避免已滚出屏幕的卡片把容器拉出视口；
 * - 实时节点已卸载时，仅允许在宿主尺寸未变化（未发生旋转、分屏拖拽或折叠形态切换）且仍在视口内时沿用捕获矩形，
 *   跨方向直退时返回 null，交由容器退化为干净原地淡出。
 */
internal fun resolveValidatedSharedSourceRectInHost(
    liveRect: Rect?,
    capturedRect: Rect?,
    capturedHostSize: IntSize,
    currentHostSize: IntSize,
): Rect? {
    if (currentHostSize.width <= 1 || currentHostSize.height <= 1) return null
    fun Rect.isVisibleInHost(): Boolean {
        if (width <= 1f || height <= 1f) return false
        val visibleWidth = minOf(right, currentHostSize.width.toFloat()) - maxOf(left, 0f)
        val visibleHeight = minOf(bottom, currentHostSize.height.toFloat()) - maxOf(top, 0f)
        return visibleWidth > 1f && visibleHeight > 1f
    }
    if (liveRect != null) {
        return liveRect.takeIf { it.isVisibleInHost() }
    }
    if (capturedRect == null || capturedHostSize != currentHostSize) return null
    return capturedRect.takeIf { it.isVisibleInHost() }
}

/**
 * 设置容器在父页 1.10x 景深放大期间，靠近顶/底边缘的设置行会被短暂推出根视口几像素。
 * 放大态下改为基于反算后的静止宿主矩形判定可见性，避免返回中途误判 available=false 导致 sharedBounds 闪跳；
 * 静止态保持完整可见边界校验不变。
 */
internal fun isSettingsSharedContainerAvailableInHost(
    boundsInRoot: Rect,
    rowSize: IntSize,
    hostOrigin: Offset,
    hostSize: IntSize,
    allowPartial: Boolean,
    unscaledRestingRectInHost: Rect?,
    isParentZoomed: Boolean,
): Boolean {
    if (rowSize.width <= 1 || rowSize.height <= 1 || hostSize.width <= 1 || hostSize.height <= 1) return false
    if (allowPartial) {
        // 父层放大可将仅露出一部分的卡片完全推出窗口。仅在放大时用静止落点，
        // 普通滚动仍服从列表和祖先的真实裁切。
        val visible = if (isParentZoomed && unscaledRestingRectInHost != null) {
            unscaledRestingRectInHost
        } else boundsInRoot.translate(-hostOrigin)
        return minOf(visible.right, hostSize.width.toFloat()) - maxOf(visible.left, 0f) > 1f &&
            minOf(visible.bottom, hostSize.height.toFloat()) - maxOf(visible.top, 0f) > 1f
    }
    if (isParentZoomed && unscaledRestingRectInHost != null) {
        return unscaledRestingRectInHost.left >= -1f &&
            unscaledRestingRectInHost.top >= -1f &&
            unscaledRestingRectInHost.right <= hostSize.width + 1f &&
            unscaledRestingRectInHost.bottom <= hostSize.height + 1f
    }
    return resolveSettingsContainerCaptureBounds(
        boundsInRoot = boundsInRoot,
        rowSize = rowSize,
        hostOrigin = hostOrigin,
        hostSize = hostSize,
        allowPartial = false,
        visibleBoundsInRoot = boundsInRoot,
    ) != null
}

/** 内容卡片有完整录制像素时允许部分可见；设置行保留完整可见要求。 */
internal fun resolveSettingsContainerCaptureBounds(
    boundsInRoot: Rect?,
    rowSize: IntSize,
    hostOrigin: Offset,
    hostSize: IntSize,
    allowPartial: Boolean = false,
    visibleBoundsInRoot: Rect? = boundsInRoot,
): Rect? {
    if (boundsInRoot == null || rowSize.width <= 1 || rowSize.height <= 1 ||
        hostSize.width <= 1 || hostSize.height <= 1) return null
    val bounds = boundsInRoot.translate(-hostOrigin)
    if (bounds.width < rowSize.width - 1f || bounds.height < rowSize.height - 1f) return null
    if (allowPartial) {
        val visible = visibleBoundsInRoot?.translate(-hostOrigin) ?: return null
        if (minOf(visible.right, hostSize.width.toFloat()) - maxOf(visible.left, 0f) <= 1f ||
            minOf(visible.bottom, hostSize.height.toFloat()) - maxOf(visible.top, 0f) <= 1f) return null
    } else if (visibleBoundsInRoot == null || !sameVideoCardBounds(boundsInRoot, visibleBoundsInRoot) ||
        bounds.left < 0f || bounds.top < 0f ||
        bounds.right > hostSize.width || bounds.bottom > hostSize.height) return null
    return bounds
}

internal class SettingsSharedContainerSources(
    private val allowPartial: Boolean = false,
) {
    val sources = mutableStateMapOf<BiliPaiNavKey, SettingsSharedContainerOrigin>()
    var hostOrigin = Offset.Zero
    var hostSize = IntSize.Zero
    private val ownerOcclusionProviders =
        HashMap<BiliPaiNavKey, () -> SharedContainerChromeOcclusionBounds>()

    fun registerOwnerOcclusionProvider(
        owner: BiliPaiNavKey,
        provider: () -> SharedContainerChromeOcclusionBounds,
    ) {
        ownerOcclusionProviders[owner] = provider
    }

    fun unregisterOwnerOcclusionProvider(
        owner: BiliPaiNavKey,
        provider: () -> SharedContainerChromeOcclusionBounds,
    ) {
        if (ownerOcclusionProviders[owner] === provider) {
            ownerOcclusionProviders.remove(owner)
        }
    }

    fun resolveOwnerOcclusionBounds(owner: BiliPaiNavKey): SharedContainerChromeOcclusionBounds? {
        return ownerOcclusionProviders[owner]?.invoke()
    }

    fun detachedOrigin(owner: BiliPaiNavKey, identity: Any): SettingsSharedContainerOrigin? =
        sources.values.singleOrNull {
            it.owner == owner && it.sourceIdentity == identity && it.coordinates?.isAttached != true
        }

    fun isAvailable(
        coordinates: LayoutCoordinates,
        pivotFraction: Offset = Offset(0.5f, 0.5f),
    ): Boolean {
        if (!coordinates.isAttached || coordinates.size.width <= 1 || coordinates.size.height <= 1 ||
            hostSize.width <= 1 || hostSize.height <= 1
        ) return false
        val visibleBounds = coordinates.boundsInRoot()
        val width = coordinates.size.width.toFloat()
        val p0 = coordinates.localToRoot(Offset.Zero)
        val p1 = coordinates.localToRoot(Offset(width, coordinates.size.height.toFloat()))
        val isParentZoomed = abs(p1.x - p0.x) / width > 1.001f
        // 部分可见的列表卡片只补偿宿主边缘的缩放，不绕过嵌套列表在宿主内部的裁切。
        val atHostEdge = p0.x <= hostOrigin.x || p0.y <= hostOrigin.y ||
            p1.x >= hostOrigin.x + hostSize.width || p1.y >= hostOrigin.y + hostSize.height
        val restingRect = if (isParentZoomed && (!allowPartial || atHostEdge)) {
            restingSharedSourceRect(
                p0,
                p1,
                width,
                coordinates.size.height.toFloat(),
                hostOrigin,
                hostSize,
                pivotFraction,
            )
        } else null
        return isSettingsSharedContainerAvailableInHost(
            boundsInRoot = visibleBounds,
            rowSize = coordinates.size,
            hostOrigin = hostOrigin,
            hostSize = hostSize,
            allowPartial = allowPartial,
            unscaledRestingRectInHost = restingRect,
            isParentZoomed = isParentZoomed,
        )
    }

    fun capture(target: BiliPaiNavKey, origin: SettingsSharedContainerOrigin) {
        SettingsSharedContainerSnapshotRegistry.register(origin)
        origin.returnLanding.clear()
        val coordinates = origin.coordinates
        origin.pressedRectInHost = null
        if (coordinates != null && coordinates.isAttached) {
            origin.radiusUpdater?.invoke(coordinates)
            val rect = resolveUnscaledSharedSourceRectInHost(coordinates, hostOrigin, hostSize)
            origin.capturedRectInHost = rect
            if (rect != null && origin.sourceIdentity != null) {
                val size = coordinates.size
                val visual = coordinates.localToRoot(Offset(size.width.toFloat(), size.height.toFloat())) -
                    coordinates.localToRoot(Offset.Zero)
                origin.pressedRectInHost = pressedSharedSourceRect(rect, visual)
            }
            origin.capturedHostSize = hostSize
            origin.depthZoomPivot = resolveSourceBiasedDepthPivot(rect, hostSize)
        } else {
            origin.capturedRectInHost = null
            origin.capturedHostSize = IntSize.Zero
            origin.depthZoomPivot = Offset(0.5f, 0.5f)
        }
        val ownerKey = origin.owner
        origin.capturedOcclusionBounds = resolveOwnerOcclusionBounds(ownerKey)
        origin.resolveOcclusionBoundsInHost = {
            resolveOwnerOcclusionBounds(ownerKey) ?: origin.capturedOcclusionBounds
        }
        origin.resolveSourceRectInHost = {
            val live = origin.coordinates?.let {
                resolveUnscaledSharedSourceRectInHost(it, hostOrigin, hostSize, origin.depthZoomPivot)
            }
            val validated = resolveValidatedSharedSourceRectInHost(
                liveRect = live,
                capturedRect = origin.capturedRectInHost,
                capturedHostSize = origin.capturedHostSize,
                currentHostSize = hostSize,
            )
            if (live != null && validated != null) {
                origin.capturedRectInHost = live
                origin.capturedHostSize = hostSize
            }
            validated
        }
        origin.available = coordinates != null && isAvailable(coordinates, origin.depthZoomPivot)
        if (origin.available) {
            origin.captureGeneration += 1
            sources[target] = origin
        } else {
            sources.remove(target)
        }
    }
}

internal val LocalSettingsContainerSources = staticCompositionLocalOf<SettingsSharedContainerSources?> { null }
internal val LocalSettingsContainerOwner = staticCompositionLocalOf<BiliPaiNavKey?> { null }

@OptIn(ExperimentalSharedTransitionApi::class)
internal val LocalSettingsContainerSharedScope = staticCompositionLocalOf<SharedTransitionScope?> { null }
