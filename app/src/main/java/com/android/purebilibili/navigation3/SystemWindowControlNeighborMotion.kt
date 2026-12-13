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
import com.android.purebilibili.core.ui.rememberNavigationLandingAllowed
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
        val attenuation: Float = 1f,
        val maxTravelDp: Float = 7f,
    )
    class LandingWave(
        val direction: Offset,
        val releaseVelocity: Float,
        initialFlightPressure: Float,
        val maxTravelDp: Float,
    ) {
        val pressure = Animatable(initialFlightPressure)
    }

    var coordinates: LayoutCoordinates? = null
    var motion by mutableStateOf<Motion?>(null)
    var sharedMotion by mutableStateOf<SharedMotion?>(null)
    var landingWave by mutableStateOf<LandingWave?>(null)
    var motionGroup: Any? = null
    var returnHandledByOwner = false
    var eligible = false
    var acceptsLanding = false
    var inViewport by mutableStateOf(false)
    val pressure = Animatable(0f)
    val groupLanding = NavigationReturnLanding()

    fun visibleBounds(): Rect? = coordinates?.takeIf { it.isAttached }
        ?.boundsInWindow()?.takeIf { it.width > 1f && it.height > 1f }

    // 仅变换绘制层，不改变槽位、原生组件尺寸和系统窗口的来源落点。
    val modifier: Modifier = Modifier.graphicsLayer {
        val wave = landingWave
        val shared = sharedMotion
        val event = motion
        val bounds = shared?.origin?.sharedBounds
        if (wave != null) {
            applyControlNeighborPressure(
                pressure = wave.pressure.value,
                direction = wave.direction,
                maxTravelDp = wave.maxTravelDp,
            )
        } else if (shared != null && bounds != null && shared.origin.available) {
            // 展开、预测返回和取消都跟随共享边界；近槽位达峰，两端归零。
            applyControlNeighborPressure(
                pressure = navigationSharedNeighborPressure(bounds.open.value) * shared.attenuation,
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
    val attenuation: Float,
    val maxTravelDp: Float,
)

/** 按打开时的实例保存邻项；回收后的项目或另一个窗口不能接替返回联动。 */
internal object SystemWindowControlNeighbors {
    private val controls = mutableSetOf<SystemWindowControlNeighbor>()
    private val sharedLinks = WeakHashMap<SettingsSharedContainerOrigin, List<SharedNeighborLink>>()

    fun attach(control: SystemWindowControlNeighbor) { controls.add(control) }
    fun detach(control: SystemWindowControlNeighbor) {
        controls.remove(control)
        control.coordinates = null
        control.landingWave = null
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
                it.landingWave = null
            }
        } else {
            source.groupLanding.clear()
            source.motion = null
            source.sharedMotion = null
            source.landingWave = null
        }
    }

    fun isGroupRestored(group: NavigationControlMotionGroupState): Boolean =
        controls.filter { it.motionGroup === group }.all {
            !it.pressure.isRunning && it.motion?.phase?.running != true && it.landingWave == null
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
        // 同一方向仅联动最近邻项（例如设置分组上下紧邻行），避免整列一起抖动。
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
        if (selected.isEmpty()) {
            sharedLinks.remove(origin)
            return
        }
        val links = selected.map { (neighbor, dir, distancePx) ->
            val attenuation = resolveNeighborWaveAttenuation(distancePx, source.density)
            neighbor.landingWave = null
            neighbor.motion = null
            neighbor.sharedMotion = SystemWindowControlNeighbor.SharedMotion(
                origin = origin,
                direction = dir,
                attenuation = attenuation,
                maxTravelDp = maxTravelDp,
            )
            SharedNeighborLink(
                neighbor = WeakReference(neighbor),
                direction = dir,
                attenuation = attenuation,
                maxTravelDp = maxTravelDp,
            )
        }
        sharedLinks[origin] = links
    }

    fun linkShared(
        anchor: VideoCardSourceAnchor,
        origin: SettingsSharedContainerOrigin,
    ) {
        val source = controls.firstOrNull { anchor.hasCoordinates(it.coordinates) } ?: return
        val group = source.motionGroup as? NavigationControlMotionGroupState
        linkSourceToOrigin(
            source = source,
            origin = origin,
            landAdjacentOnly = group?.landAdjacentOnly == true,
            maxTravelDp = 7f,
        )
    }

    /** 设置行等直接持有 LayoutCoordinates 的来源，按上下紧邻 1 跳建立轻柔果冻联动。 */
    fun linkSharedCoordinates(
        coordinates: LayoutCoordinates?,
        origin: SettingsSharedContainerOrigin,
        landAdjacentOnly: Boolean = true,
        maxTravelDp: Float = 4.2f,
    ) {
        if (coordinates == null) return
        val source = controls.firstOrNull { it.coordinates === coordinates } ?: return
        beginGroupNavigation(source)
        linkSourceToOrigin(
            source = source,
            origin = origin,
            landAdjacentOnly = landAdjacentOnly,
            maxTravelDp = maxTravelDp,
        )
    }

    /** 在共享容器返回贴近槽位瞬间向紧邻控件/设置行发布定向果冻波纹。 */
    fun deliverSharedLanding(
        origin: SettingsSharedContainerOrigin,
        releaseVelocity: Float = 0f,
    ) {
        val links = sharedLinks.remove(origin) ?: return
        val currentOpen = origin.sharedBounds?.open?.value ?: 0f
        val flightEnvelope = navigationSharedNeighborPressure(currentOpen)
        links.forEach { link ->
            val neighbor = link.neighbor.get()?.takeIf { it in controls } ?: return@forEach
            if (neighbor.sharedMotion?.origin !== origin) return@forEach
            neighbor.sharedMotion = null
            val initialPressure = flightEnvelope * link.attenuation
            if (initialPressure <= 0f || !neighbor.acceptsLanding || neighbor.visibleBounds() == null) return@forEach
            neighbor.landingWave = SystemWindowControlNeighbor.LandingWave(
                direction = link.direction,
                releaseVelocity = releaseVelocity,
                initialFlightPressure = initialPressure,
                maxTravelDp = link.maxTravelDp,
            )
        }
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
        val neighbors = selected.map { (candidate, dir, distancePx) ->
            SharedNeighborLink(
                neighbor = WeakReference(candidate),
                direction = dir,
                attenuation = resolveNeighborWaveAttenuation(distancePx, source.density),
                maxTravelDp = 7f,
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
                    // 结束和取消都释放当前牵引，系统窗口落稳后不再从静止发射第二次波纹。
                    neighbor.landingWave = null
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
    val inViewport = control.inViewport
    val active = rememberVisualWorkActive() && pageActive && inViewport
    val acceptsLanding = rememberNavigationLandingAllowed() && pageActive && inViewport
    val enabled = LocalComponentMotionEnabled.current && !LocalSystemReduceMotion.current
    SideEffect {
        control.eligible = active && enabled
        control.acceptsLanding = acceptsLanding
        control.returnHandledByOwner = returnHandledByOwner
        control.motionGroup = motionGroup
    }
    DisposableEffect(control) {
        SystemWindowControlNeighbors.attach(control)
        onDispose { SystemWindowControlNeighbors.detach(control) }
    }
    val wave = control.landingWave
    LaunchedEffect(control, wave, acceptsLanding) {
        if (wave == null) return@LaunchedEffect
        if (!acceptsLanding) {
            control.pressure.snapTo(0f)
            if (control.landingWave === wave) control.landingWave = null
            return@LaunchedEffect
        }
        try {
            // 从上一帧位移直接释放，不在来源落稳后追加错峰。
            wave.pressure.animateTo(
                targetValue = 0f,
                animationSpec = controlNeighborJellyLandingSpring(),
                initialVelocity = resolveControlNeighborLandingInitialVelocity(
                    releaseVelocity = wave.releaseVelocity,
                    existingPressure = wave.pressure.value,
                ),
            )
        } finally {
            if (control.landingWave === wave) control.landingWave = null
        }
    }
    val event = control.motion
    val shared = control.sharedMotion
    LaunchedEffect(control, event, shared, wave, active, enabled, pageActive, inViewport) {
        if (wave != null) return@LaunchedEffect
        if (shared != null || !enabled || !pageActive || !inViewport) {
            control.pressure.snapTo(0f)
            return@LaunchedEffect
        }
        if (!active) {
            if (event?.phase?.running != true) control.pressure.snapTo(0f)
            return@LaunchedEffect
        }
        if (event == null) {
            control.pressure.snapTo(0f)
            return@LaunchedEffect
        }
        // 只对真实阶段切换响应：开始时牵引，结束/取消时从当前位置释放。
        control.pressure.animateTo(
            if (event.phase.running) 1f else 0f,
            controlNeighborPressureSpring(loading = event.phase.running),
        )
    }
}

/**
 * 近槽位非对称液态包络：在 open ≈ 0.21 处达峰（贴近槽位起飞与回归迎合），
 * open >= 0.85 后自然归零；两端（0 与 1）严格为 0，取消手势沿原曲线无跳变退回。
 */
internal fun navigationSharedNeighborPressure(open: Float): Float {
    if (!open.isFinite()) return 0f
    val fraction = open.coerceIn(0f, 1f)
    val clamped = (fraction / 0.85f).coerceIn(0f, 1f)
    val inv = 1f - clamped
    return (clamped * inv * inv * inv) * (256f / 27f)
}
