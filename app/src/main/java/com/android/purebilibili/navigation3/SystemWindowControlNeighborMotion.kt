package com.android.purebilibili.navigation3

import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.rememberVisualWorkActive
import com.android.purebilibili.core.ui.transition.NavigationReturnLanding
import com.android.purebilibili.core.ui.transition.VideoCardSourceAnchor
import com.android.purebilibili.feature.settings.SettingsSharedContainerOrigin
import java.lang.ref.WeakReference
import java.util.WeakHashMap
import kotlin.math.max
import kotlin.math.min

/** 同行同组的入口可以跨过宽控件联动，其他入口仍按实际间距判定。 */
internal fun resolveSystemWindowNeighborDirection(
    source: Rect,
    neighbor: Rect,
    gap: Float,
    sameMotionGroup: Boolean = false,
): Offset? {
    val overlapY = min(source.bottom, neighbor.bottom) - max(source.top, neighbor.top)
    val overlapX = min(source.right, neighbor.right) - max(source.left, neighbor.left)
    if (overlapY >= min(source.height, neighbor.height) * 0.5f) {
        if (neighbor.left >= source.right - 1f && (sameMotionGroup || neighbor.left - source.right <= gap)) {
            return Offset(1f, 0f)
        }
        if (source.left >= neighbor.right - 1f && (sameMotionGroup || source.left - neighbor.right <= gap)) {
            return Offset(-1f, 0f)
        }
    }
    if (overlapX >= min(source.width, neighbor.width) * 0.5f) {
        if (neighbor.top >= source.bottom - 1f && (sameMotionGroup || neighbor.top - source.bottom <= gap)) return Offset(0f, 1f)
        if (source.top >= neighbor.bottom - 1f && (sameMotionGroup || source.top - neighbor.bottom <= gap)) return Offset(0f, -1f)
    }
    return null
}

internal class SystemWindowControlNeighbor(
    val view: View,
    val route: String?,
    val density: Float,
) {
    class Motion(val phase: SystemWindowMotionPhase, val direction: Offset)
    class SharedMotion(
        val origin: SettingsSharedContainerOrigin,
        val direction: Offset,
        val maxTravelDp: Float = 6f,
    )

    var coordinates: LayoutCoordinates? = null
    var motion by mutableStateOf<Motion?>(null)
    var sharedMotion by mutableStateOf<SharedMotion?>(null)
    var motionGroup: Any? = null
    var returnHandledByOwner = false
    var eligible = false
    val pressure = Animatable(0f)
    val groupLanding = NavigationReturnLanding()

    fun visibleBounds(): Rect? = coordinates?.takeIf { it.isAttached }
        ?.boundsInWindow()?.takeIf { it.width > 1f && it.height > 1f }

    // 仅变换绘制层，不改变槽位、原生组件尺寸和系统窗口的来源落点。
    val modifier: Modifier = Modifier.graphicsLayer {
        val shared = sharedMotion
        val event = motion
        val bounds = shared?.origin?.sharedBounds
        if (shared != null && bounds != null && shared.origin.available &&
            bounds.captureGeneration == shared.origin.captureGeneration
        ) {
            // 展开、预测返回和取消都跟随共享边界；两端归零，不在落位回弹时牵动相邻组件。
            applyControlNeighborPressure(
                pressure = navigationSharedNeighborPressure(bounds.open.value),
                direction = shared.direction,
                maxTravelDp = shared.maxTravelDp,
            )
        } else if (shared != null) {
            applyControlNeighborPressure(0f, shared.direction, shared.maxTravelDp)
        } else if (event != null) {
            applyControlNeighborPressure(pressure.value, event.direction)
        }
    }
}

private class SharedNeighborLink(
    val neighbor: WeakReference<SystemWindowControlNeighbor>,
    val direction: Offset,
)

/** 按打开时的实例保存邻项；回收后的项目或另一个窗口不能接替返回联动。 */
internal object SystemWindowControlNeighbors {
    private val controls = mutableSetOf<SystemWindowControlNeighbor>()
    private val sharedLinks = WeakHashMap<SettingsSharedContainerOrigin, List<SharedNeighborLink>>()

    fun attach(control: SystemWindowControlNeighbor) { controls.add(control) }
    fun detach(control: SystemWindowControlNeighbor) {
        controls.remove(control)
        control.coordinates = null
        control.sharedMotion = null
        control.groupLanding.clear()
    }

    private fun direction(
        source: SystemWindowControlNeighbor,
        sourceBounds: Rect,
        neighbor: SystemWindowControlNeighbor,
    ): Offset? {
        if (!neighbor.eligible || neighbor === source || neighbor.view !== source.view ||
            neighbor.route != source.route
        ) return null
        if ((source.motionGroup != null || neighbor.motionGroup != null) &&
            source.motionGroup !== neighbor.motionGroup
        ) return null
        val neighborBounds = neighbor.visibleBounds() ?: return null
        return resolveSystemWindowNeighborDirection(
            source = sourceBounds,
            neighbor = neighborBounds,
            gap = 24f * source.density,
            sameMotionGroup = source.motionGroup != null && neighbor.motionGroup === source.motionGroup,
        )
    }

    fun beginGroupNavigation(source: SystemWindowControlNeighbor) {
        val group = source.motionGroup as? NavigationControlMotionGroupState
        if (group != null) {
            group.sharedReturn = null
            group.systemReturn = null
            controls.filter { it.motionGroup === group }.forEach {
                it.groupLanding.clear()
                it.motion = null
                it.sharedMotion = null
            }
        } else {
            source.groupLanding.clear()
            source.motion = null
            source.sharedMotion = null
        }
    }

    fun isGroupRestored(group: NavigationControlMotionGroupState): Boolean =
        controls.filter { it.motionGroup === group }.all {
            !it.pressure.isRunning && it.motion?.phase?.running != true
        }

    private fun selectCandidates(
        source: SystemWindowControlNeighbor,
        sourceBounds: Rect,
        landAdjacentOnly: Boolean,
    ): List<Triple<SystemWindowControlNeighbor, Offset, Float>> {
        val all = controls.mapNotNull { candidate ->
            val dir = direction(source, sourceBounds, candidate) ?: return@mapNotNull null
            val neighborCenter = candidate.visibleBounds()?.center ?: return@mapNotNull null
            val distancePx = (neighborCenter - sourceBounds.center).getDistance()
            Triple(candidate, dir, distancePx)
        }
        if (!landAdjacentOnly) return all
        return all.groupBy { it.second }.values.map { sameDirection ->
            sameDirection.minBy { it.third }
        }
    }

    private fun linkSourceToOrigin(
        source: SystemWindowControlNeighbor,
        origin: SettingsSharedContainerOrigin,
        landAdjacentOnly: Boolean,
        maxTravelDp: Float,
    ) {
        if (!source.eligible) return
        val bounds = source.visibleBounds() ?: return
        val selected = selectCandidates(source, bounds, landAdjacentOnly)
        if (selected.isEmpty()) return
        val links = selected.map { (neighbor, dir, _) ->
            neighbor.motion = null
            neighbor.sharedMotion = SystemWindowControlNeighbor.SharedMotion(
                origin = origin,
                direction = dir,
                maxTravelDp = maxTravelDp,
            )
            SharedNeighborLink(
                neighbor = WeakReference(neighbor),
                direction = dir,
            )
        }
        sharedLinks[origin] = links
    }

    fun linkShared(
        anchor: VideoCardSourceAnchor,
        origin: SettingsSharedContainerOrigin,
    ) {
        clearSharedOrigin(origin)
        val source = controls.firstOrNull { anchor.hasCoordinates(it.coordinates) } ?: return
        val group = source.motionGroup as? NavigationControlMotionGroupState
        linkSourceToOrigin(
            source = source,
            origin = origin,
            landAdjacentOnly = group?.landAdjacentOnly == true,
            maxTravelDp = 6f,
        )
    }

    fun clearSharedOrigin(origin: SettingsSharedContainerOrigin) {
        val links = sharedLinks.remove(origin) ?: return
        links.forEach { link ->
            val neighbor = link.neighbor.get() ?: return@forEach
            if (neighbor.sharedMotion?.origin === origin) neighbor.sharedMotion = null
        }
    }

    fun capture(anchor: VideoCardSourceAnchor): ((SystemWindowMotionPhase) -> Unit)? {
        val source = controls.firstOrNull { anchor.hasCoordinates(it.coordinates) } ?: return null
        if (!source.eligible) return null
        val bounds = source.visibleBounds() ?: return null
        val group = source.motionGroup as? NavigationControlMotionGroupState
        val selected = selectCandidates(source, bounds, landAdjacentOnly = group?.landAdjacentOnly == true)
        if (selected.isEmpty()) return null
        val neighbors = selected.map { (candidate, dir, _) ->
            SharedNeighborLink(
                neighbor = WeakReference(candidate),
                direction = dir,
            )
        }
        val sourceReference = WeakReference(source)
        return { phase ->
            val currentSource = sourceReference.get()
            // 打开与返回必须仍属于同一个来源实例。
            if (currentSource != null && currentSource in controls && anchor.hasCoordinates(currentSource.coordinates)) {
                if (currentSource.visibleBounds() != null) neighbors.forEach { link ->
                    val neighbor = link.neighbor.get()?.takeIf { it in controls } ?: return@forEach
                    if (neighbor.visibleBounds() == null) return@forEach
                    if (phase.returning && neighbor.returnHandledByOwner) return@forEach
                    neighbor.sharedMotion = null
                    neighbor.motion = SystemWindowControlNeighbor.Motion(phase, link.direction)
                }
            }
        }
    }
}

@Composable
internal fun ObserveSystemWindowControlNeighbor(
    control: SystemWindowControlNeighbor,
    pageActive: Boolean,
    returnHandledByOwner: Boolean,
    motionGroup: Any? = null,
) {
    // 滚动期间不再每帧算 boundsInWindow() 维护 inViewport 快照状态；
    // capture / linkShared 触发与下方 event != null 动画时惰性校验 visibleBounds()。
    val active = rememberVisualWorkActive() && pageActive
    val enabled = LocalComponentMotionEnabled.current && !LocalSystemReduceMotion.current
    SideEffect {
        control.eligible = active && enabled
        control.returnHandledByOwner = returnHandledByOwner
        control.motionGroup = motionGroup
    }
    DisposableEffect(control) {
        SystemWindowControlNeighbors.attach(control)
        onDispose { SystemWindowControlNeighbors.detach(control) }
    }
    val event = control.motion
    val shared = control.sharedMotion
    LaunchedEffect(control, event, shared, active, enabled, pageActive) {
        if (shared != null || !enabled || !pageActive) {
            control.pressure.snapTo(0f)
            return@LaunchedEffect
        }
        if (!active) {
            if (event?.phase?.running != true) control.pressure.snapTo(0f)
            return@LaunchedEffect
        }
        if (event == null || control.visibleBounds() == null) {
            control.pressure.snapTo(0f)
            return@LaunchedEffect
        }
        // 只对真实阶段切换响应：开始时牵引，结束/取消时临界阻尼平滑归位，不产生邻项回弹。
        control.pressure.animateTo(
            if (event.phase.running) 1f else 0f,
            controlNeighborPressureSpring(loading = event.phase.running),
        )
    }
}

/**
 * 两端不仅回到零，速度也回到零；取消手势按同一路径退回，落位后不补弹相邻组件。
 */
internal fun navigationSharedNeighborPressure(open: Float): Float {
    if (!open.isFinite()) return 0f
    val fraction = open.coerceIn(0f, 1f)
    val envelope = 4f * fraction * (1f - fraction)
    return envelope * envelope
}
