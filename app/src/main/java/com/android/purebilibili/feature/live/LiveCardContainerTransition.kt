package com.android.purebilibili.feature.live

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.unit.Dp
import com.android.purebilibili.core.ui.LocalVideoDetailNavigationTransitionScope
import com.android.purebilibili.core.ui.transition.videoCardSourceAnchor
import com.android.purebilibili.core.ui.transition.LocalVideoCardSourceTrackingEnabled
import com.android.purebilibili.feature.settings.SettingsContainerAnchor
import com.android.purebilibili.feature.settings.SettingsContainerCompanion
import com.android.purebilibili.feature.settings.SettingsContainerSources
import com.android.purebilibili.navigation3.BiliPaiNavKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

// 复用导航容器的坐标、快照及失效校验；目录独立于设置动效开关。
internal val LocalLiveCardContainerSources = staticCompositionLocalOf<SettingsContainerSources?> { null }
internal val LocalLiveCardContainerOwner = staticCompositionLocalOf<BiliPaiNavKey?> { null }
internal val LocalLiveCardContainerActive = staticCompositionLocalOf { false }

internal data class LiveCardContainerTransition(
    val modifier: Modifier,
    val onClick: () -> Unit,
    val enabled: Boolean = false,
    val companionModifier: Modifier = Modifier,
    val badgeModifier: Modifier = Modifier,
)

private class LiveAvatarCompanionCapture(private val graphicsContext: GraphicsContext) {
    val anchor = SettingsContainerAnchor()
    var layer: GraphicsLayer? = null
        private set

    fun ensureLayer(): GraphicsLayer {
        val existing = layer?.takeUnless { it.isReleased }
        if (existing != null) return existing
        val created = graphicsContext.createGraphicsLayer()
        layer = created
        anchor.recorded = false
        return created
    }

    fun releaseIfIdle(retained: Boolean) {
        if (retained) return
        val current = layer ?: return
        clearLiveTransitionLayer(current)
        if (!current.isReleased) graphicsContext.releaseGraphicsLayer(current)
        layer = null
        anchor.recorded = false
    }

    fun snapshot(origin: Offset): SettingsContainerCompanion? {
        val current = layer?.takeUnless { it.isReleased } ?: return null
        return anchor.boundsInRoot?.takeIf { anchor.coordinates?.isAttached == true && anchor.recorded }
            ?.let { SettingsContainerCompanion(current, it.translate(-origin)) }
    }
}

private fun clearLiveTransitionLayer(layer: GraphicsLayer) {
    if (layer.isReleased) return
    if (layer.size.width <= 1 && layer.size.height <= 1) return
    layer.record(
        density = androidx.compose.ui.unit.Density(1f),
        layoutDirection = androidx.compose.ui.unit.LayoutDirection.Ltr,
        size = androidx.compose.ui.unit.IntSize(1, 1),
    ) {}
}

@Composable
private fun rememberLiveAvatarCompanionCapture(): LiveAvatarCompanionCapture {
    val graphicsContext = LocalGraphicsContext.current
    val capture = remember(graphicsContext) { LiveAvatarCompanionCapture(graphicsContext) }
    DisposableEffect(capture) {
        onDispose {
            capture.anchor.detach()
            capture.releaseIfIdle(retained = false)
        }
    }
    return capture
}

private fun LiveAvatarCompanionCapture.sourceModifier(
    active: () -> Boolean,
    hidden: () -> Boolean,
): Modifier = Modifier
    .onGloballyPositioned(anchor::update)
    .drawWithContent {
        val hide = hidden()
        if (!active()) {
            if (!hide) drawContent()
            return@drawWithContent
        }
        val targetLayer = ensureLayer()
        // 点击后录制头像的附属内容，飞行中复用。
        if (!hide && !anchor.recorded) {
            targetLayer.record { this@drawWithContent.drawContent() }
            anchor.recorded = true
        }
        if (!hide) {
            if (anchor.recorded) drawLayer(targetLayer) else drawContent()
        }
    }

/** 每个实际入口持有自己的快照；同一房间的头像与卡片不会共用落点。 */
@Composable
internal fun rememberLiveCardContainerTransition(
    roomId: Long,
    title: String,
    hostName: String,
    color: Color,
    cornerRadius: Dp,
    onClick: () -> Unit,
    enabled: Boolean = true,
    includeAvatarCompanions: Boolean = false,
    containerTarget: BiliPaiNavKey? = null,
    // 来源图层已包含头像和徽标时，可直接使用头像的交接时机。
    avatarSource: Boolean = includeAvatarCompanions,
): LiveCardContainerTransition {
    val sources = LocalLiveCardContainerSources.current
    val owner = LocalLiveCardContainerOwner.current
    if (!enabled || sources == null || owner == null || (roomId <= 0 && containerTarget == null)) {
        if (!LocalVideoCardSourceTrackingEnabled.current) return LiveCardContainerTransition(Modifier, onClick)
        val disabledTarget = containerTarget
            ?: BiliPaiNavKey.Live(roomId = roomId.toString(), title = title, uname = hostName)
        val disabledSystemSource = com.android.purebilibili.navigation3.rememberSystemWindowCardSource(disabledTarget)
            ?: return LiveCardContainerTransition(Modifier, onClick)
        val disabledRadiusPx = with(LocalDensity.current) { cornerRadius.toPx() }
        val captureNativeLayer =
            com.android.purebilibili.core.ui.transition.LocalSystemVideoCardCaptureEnabled.current
        val disabledGraphicsContext = LocalGraphicsContext.current
        val disabledLayerState = remember(disabledSystemSource, disabledGraphicsContext) {
            mutableStateOf<GraphicsLayer?>(null)
        }
        var disabledCapture by remember(disabledSystemSource) {
            mutableStateOf<kotlinx.coroutines.CompletableDeferred<Unit>?>(null)
        }
        val disabledCaptureScope = rememberCoroutineScope()
        fun releaseDisabledLayerIfIdle() {
            val current = disabledLayerState.value ?: return
            if (com.android.purebilibili.core.util.CardPositionManager.isNativeVideoCardLayerCurrentOwner(current)) {
                return
            }
            clearLiveTransitionLayer(current)
            if (!current.isReleased) disabledGraphicsContext.releaseGraphicsLayer(current)
            disabledLayerState.value = null
            disabledCapture = null
        }
        DisposableEffect(disabledSystemSource, disabledGraphicsContext) {
            onDispose { releaseDisabledLayerIfIdle() }
        }
        // 容器形变关闭时仍登记来源；仅在按压预热或系统窗口捕获期间按需分配并录制图层。
        return LiveCardContainerTransition(
            modifier = Modifier
                .onGloballyPositioned { disabledSystemSource.coordinates = it }
                .videoCardSourceAnchor(
                    disabledSystemSource.identity,
                    androidx.compose.foundation.shape.RoundedCornerShape(cornerRadius),
                )
                .then(
                    if (captureNativeLayer) {
                        Modifier
                            .drawWithContent {
                                val layer = disabledLayerState.value?.takeUnless { it.isReleased }
                                val pending = disabledCapture
                                if (layer != null && pending != null && !pending.isCompleted) {
                                    layer.record { this@drawWithContent.drawContent() }
                                    drawLayer(layer)
                                    pending.complete(Unit)
                                } else {
                                    drawContent()
                                }
                            }
                    } else {
                        Modifier
                    }
                ),
            onClick = {
                if (!captureNativeLayer) {
                    disabledSystemSource.record(disabledRadiusPx, null)
                    onClick()
                } else if (disabledCapture == null) {
                    val pending = kotlinx.coroutines.CompletableDeferred<Unit>()
                    disabledLayerState.value = disabledGraphicsContext.createGraphicsLayer()
                    disabledCapture = pending
                    disabledCaptureScope.launch {
                        try {
                            val ready = withTimeoutOrNull(180L) { pending.await() } != null
                            kotlinx.coroutines.yield()
                            disabledSystemSource.record(disabledRadiusPx, disabledLayerState.value?.takeIf { ready })
                            onClick()
                        } finally {
                            disabledCapture = null
                            releaseDisabledLayerIfIdle()
                        }
                    }
                }
            },
        )
    }
    val target = containerTarget ?: BiliPaiNavKey.Live(roomId = roomId.toString(), title = title, uname = hostName)
    val systemWindowSource = com.android.purebilibili.navigation3.rememberSystemWindowCardSource(target)
    // 内容卡片可从视口内的可见部分点击，飞行和返回始终使用完整布局边界。
    val anchor = remember(target, sources, owner) { SettingsContainerAnchor(allowPartial = true) }
    var selected by remember(anchor) { mutableStateOf(false) }
    val navigationScope by rememberUpdatedState(LocalVideoDetailNavigationTransitionScope.current)
    val nameCapture = if (includeAvatarCompanions) rememberLiveAvatarCompanionCapture() else null
    val badgeCapture = if (includeAvatarCompanions) rememberLiveAvatarCompanionCapture() else null
    val graphicsContext = LocalGraphicsContext.current
    val layerState = remember(anchor, graphicsContext) { mutableStateOf<GraphicsLayer?>(null) }
    var captureRequest by remember(anchor) { mutableStateOf<kotlinx.coroutines.CompletableDeferred<Unit>?>(null) }
    val recording: () -> Boolean = { captureRequest != null }
    val captureScope = rememberCoroutineScope()
    val radiusPx = with(LocalDensity.current) { cornerRadius.toPx() }
    fun releaseLiveLayerIfIdle() {
        val current = layerState.value
        val retainedByContainer = current != null &&
            sources.sources[target]?.let { it.anchor === anchor && it.layer === current } == true
        val retainedByCardManager = current != null &&
            com.android.purebilibili.core.util.CardPositionManager.isNativeVideoCardLayerCurrentOwner(current)
        val retained = selected || retainedByContainer || retainedByCardManager
        nameCapture?.releaseIfIdle(retained)
        badgeCapture?.releaseIfIdle(retained)
        if (current == null || retained) return
        clearLiveTransitionLayer(current)
        if (!current.isReleased) graphicsContext.releaseGraphicsLayer(current)
        layerState.value = null
        anchor.recorded = false
        captureRequest = null
    }
    LaunchedEffect(selected, anchor) {
        if (!selected) return@LaunchedEffect
        // 先等真实离场，避免点击后的首帧仍处于深度 0 时提前解除选中；
        // 若点击走系统窗口或被防抖/鉴权拦截而未推入栈内路由，超时后自动复位避免卡死隐藏。
        val departed = withTimeoutOrNull(600L) {
            snapshotFlow { navigationScope?.relativeDepth ?: 0f }.first { it > 0f }
        }
        if (departed != null) {
            snapshotFlow { navigationScope?.let { it.relativeDepth <= 0f && !it.isRunning } ?: true }.first { it }
        }
        selected = false
        captureRequest = null
        releaseLiveLayerIfIdle()
    }
    SideEffect {
        val current = layerState.value?.takeUnless { it.isReleased }
        sources.sources[target]?.takeIf { it.anchor === anchor }?.let { source ->
            if (current != null) source.layer = current
            source.color = color
        }
    }
    DisposableEffect(anchor, graphicsContext) {
        onDispose {
            anchor.detach()
            val current = layerState.value
            if (current != null) {
                val retainedByContainer = sources.sources[target]?.let { it.anchor === anchor && it.layer === current } == true
                val retainedByCardManager =
                    com.android.purebilibili.core.util.CardPositionManager.isNativeVideoCardLayerCurrentOwner(current)
                if (!retainedByContainer && !retainedByCardManager) {
                    clearLiveTransitionLayer(current)
                    if (!current.isReleased) graphicsContext.releaseGraphicsLayer(current)
                }
                layerState.value = null
            }
            captureRequest = null
        }
    }
    return LiveCardContainerTransition(
        modifier = Modifier
            .onGloballyPositioned {
                anchor.update(it)
                systemWindowSource?.coordinates = it
            }
            .then(
                if (systemWindowSource != null) {
                    Modifier.videoCardSourceAnchor(
                        systemWindowSource.identity,
                        androidx.compose.foundation.shape.RoundedCornerShape(cornerRadius),
                        recordSharedSourceLayer = false,
                    )
                } else Modifier
            )
            .drawWithContent {
                val currentLayer = layerState.value?.takeUnless { it.isReleased }
                val activeSource = sources.sources[target]?.takeIf { it.anchor === anchor }
                val inFlightReturn = activeSource?.returnInFlight?.invoke() == true
                // 头像飞行期间复用点击时的图层，并隐藏原位头像，避免两份头像同时出现。
                // 封面卡片继续使用原来的绘制策略；静止列表中不分配也不录制离屏图层。
                val hideAvatar = includeAvatarCompanions && selected &&
                    navigationScope?.let { it.relativeDepth > 0f || it.isRunning } == true
                val shouldRecord = currentLayer != null && (recording() || selected || activeSource != null)
                if (!shouldRecord) {
                    if (!hideAvatar && !inFlightReturn) {
                        drawContent()
                    }
                    return@drawWithContent
                }
                // 点击后仅录制一次，转场飞行中复用快照。
                if (!anchor.recorded) {
                    currentLayer.record { this@drawWithContent.drawContent() }
                    anchor.recorded = true
                    captureRequest?.complete(Unit)
                }
                if (!hideAvatar && !inFlightReturn) {
                    drawLayer(currentLayer)
                }
            },
        onClick = {
            if (captureRequest == null && !selected) {
                val pending = kotlinx.coroutines.CompletableDeferred<Unit>()
                anchor.recorded = false
                layerState.value = graphicsContext.createGraphicsLayer()
                captureRequest = pending
                captureScope.launch {
                    try {
                        withTimeoutOrNull(180L) { pending.await() }
                        kotlinx.coroutines.yield()
                        val currentLayer = layerState.value?.takeIf { anchor.recorded && !it.isReleased }
                        // 系统一镜到底来源先于容器捕获登记；未登记成功时保持纯容器路径。
                        systemWindowSource?.record(radiusPx, currentLayer)
                        // 捕获失败时清除旧落点；未录制或已卸载的来源保持普通导航。
                        sources.sources.remove(target)
                        if (currentLayer != null && anchor.recorded) {
                            sources.capture(
                                target, owner, anchor, currentLayer, color, radiusPx, radiusPx,
                                avatarSource = avatarSource,
                            )
                        }
                        selected = sources.sources[target]?.anchor === anchor
                        sources.sources[target]?.takeIf { selected }?.companions = listOfNotNull(
                            nameCapture?.snapshot(sources.hostOrigin),
                            badgeCapture?.snapshot(sources.hostOrigin),
                        )
                        onClick()
                    } finally {
                        captureRequest = null
                        releaseLiveLayerIfIdle()
                    }
                }
            }
        },
        enabled = true,
        // 昵称与标记由导航飞行层重放，原位内容只在来源重新呈现时接回；静止列表不分配离屏层。
        companionModifier = nameCapture?.sourceModifier(
            active = { recording() || selected || sources.sources[target]?.anchor === anchor },
            hidden = { selected && navigationScope?.let { it.relativeDepth > 0f || it.isRunning } == true },
        ) ?: Modifier,
        badgeModifier = badgeCapture?.sourceModifier(
            active = { recording() || selected || sources.sources[target]?.anchor === anchor },
            hidden = { selected && navigationScope?.let { it.relativeDepth > 0f || it.isRunning } == true },
        ) ?: Modifier,
    )
}
