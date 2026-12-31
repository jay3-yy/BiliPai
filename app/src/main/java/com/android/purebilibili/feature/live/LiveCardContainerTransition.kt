package com.android.purebilibili.feature.live

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.unit.Dp
import com.android.purebilibili.core.ui.transition.LocalVideoCardSourceTrackingEnabled
import com.android.purebilibili.core.ui.transition.videoCardSourceAnchor
import com.android.purebilibili.navigation3.BiliPaiNavKey
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

internal val LocalLiveCardContainerActive = staticCompositionLocalOf { false }

internal data class LiveCardContainerTransition(
    val modifier: Modifier,
    val onClick: () -> Unit,
    val enabled: Boolean = false,
    val companionModifier: Modifier = Modifier,
    val badgeModifier: Modifier = Modifier,
)

private fun clearLiveTransitionLayer(layer: GraphicsLayer) {
    if (layer.isReleased) return
    if (layer.size.width <= 1 && layer.size.height <= 1) return
    layer.record(
        density = androidx.compose.ui.unit.Density(1f),
        layoutDirection = androidx.compose.ui.unit.LayoutDirection.Ltr,
        size = androidx.compose.ui.unit.IntSize(1, 1),
    ) {}
}

/**
 * 路线 A：直播/番剧/动态/专栏等非视频卡片统一登记 `videoCardSourceAnchor` 与系统窗口来源，
 * 由 `SettingsSharedContainerTransition` 或系统窗口转场接管，不再维护旧版 `SettingsContainerTransition` 分支。
 */
@Composable
internal fun rememberLiveCardContainerTransition(
    roomId: Long,
    title: String,
    hostName: String,
    @Suppress("UNUSED_PARAMETER") color: Color,
    cornerRadius: Dp,
    onClick: () -> Unit,
    @Suppress("UNUSED_PARAMETER") enabled: Boolean = true,
    @Suppress("UNUSED_PARAMETER") includeAvatarCompanions: Boolean = false,
    containerTarget: BiliPaiNavKey? = null,
    @Suppress("UNUSED_PARAMETER") avatarSource: Boolean = includeAvatarCompanions,
): LiveCardContainerTransition {
    if (!LocalVideoCardSourceTrackingEnabled.current || (roomId <= 0 && containerTarget == null)) {
        return LiveCardContainerTransition(Modifier, onClick)
    }
    val target = containerTarget
        ?: BiliPaiNavKey.Live(roomId = roomId.toString(), title = title, uname = hostName)
    val systemSource = com.android.purebilibili.navigation3.rememberSystemWindowCardSource(target)
        ?: return LiveCardContainerTransition(Modifier, onClick)
    val radiusPx = with(LocalDensity.current) { cornerRadius.toPx() }
    val captureNativeLayer =
        com.android.purebilibili.core.ui.transition.LocalSystemVideoCardCaptureEnabled.current
    val graphicsContext = LocalGraphicsContext.current
    val layerState = remember(systemSource, graphicsContext) {
        mutableStateOf<GraphicsLayer?>(null)
    }
    var pendingCapture by remember(systemSource) {
        mutableStateOf<CompletableDeferred<Unit>?>(null)
    }
    val captureScope = rememberCoroutineScope()
    fun releaseLayerIfIdle() {
        val current = layerState.value ?: return
        if (com.android.purebilibili.core.util.CardPositionManager.isNativeVideoCardLayerCurrentOwner(current)) {
            return
        }
        clearLiveTransitionLayer(current)
        if (!current.isReleased) graphicsContext.releaseGraphicsLayer(current)
        layerState.value = null
        pendingCapture = null
    }
    DisposableEffect(systemSource, graphicsContext) {
        onDispose { releaseLayerIfIdle() }
    }
    val anchorShape = remember(cornerRadius) {
        androidx.compose.foundation.shape.RoundedCornerShape(cornerRadius)
    }
    return LiveCardContainerTransition(
        modifier = Modifier
            .onGloballyPositioned { systemSource.coordinates = it }
            .videoCardSourceAnchor(
                systemSource.identity,
                anchorShape,
            )
            .then(
                if (captureNativeLayer) {
                    Modifier.drawWithContent {
                        val layer = layerState.value?.takeUnless { it.isReleased }
                        val pending = pendingCapture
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
                systemSource.record(radiusPx, null)
                onClick()
            } else if (pendingCapture == null) {
                val pending = CompletableDeferred<Unit>()
                layerState.value = graphicsContext.createGraphicsLayer()
                pendingCapture = pending
                captureScope.launch {
                    try {
                        val ready = withTimeoutOrNull(180L) { pending.await() } != null
                        kotlinx.coroutines.yield()
                        systemSource.record(radiusPx, layerState.value?.takeIf { ready })
                        onClick()
                    } finally {
                        pendingCapture = null
                        releaseLayerIfIdle()
                    }
                }
            }
        },
    )
}
