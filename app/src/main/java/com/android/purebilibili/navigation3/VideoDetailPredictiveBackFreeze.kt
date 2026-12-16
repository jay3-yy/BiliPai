package com.android.purebilibili.navigation3

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.platform.LocalGraphicsContext
import kotlinx.coroutines.awaitCancellation
import top.yukonga.miuix.kmp.nav.transition.NavTransitionScope

internal val LocalVideoDetailPredictiveBackFrozen = compositionLocalOf { false }

internal fun shouldFreezeVideoDetailPredictiveBack(key: BiliPaiNavKey): Boolean =
    key is BiliPaiNavKey.VideoDetail || key is BiliPaiNavKey.BangumiPlayer

internal fun shouldLatchVideoDetailPredictiveBackFreeze(
    gestureActive: Boolean,
    transitionRunning: Boolean,
    wasLatched: Boolean,
): Boolean = gestureActive || (transitionRunning && wasLatched)

private class VideoDetailPredictiveBackFreezeSession {
    var latched: Boolean = false
}

private class VideoDetailPredictiveBackFreezeDrawState {
    var recorded: Boolean = false
}

@Composable
internal fun FreezeScrollableDuringPredictiveBack(state: ScrollableState) {
    val frozen = LocalVideoDetailPredictiveBackFrozen.current
    LaunchedEffect(frozen, state) {
        if (frozen) {
            state.scroll(MutatePriority.PreventUserInput) { awaitCancellation() }
        }
    }
}

@Composable
internal fun VideoDetailPredictiveBackFreezeHost(
    enabled: Boolean,
    scope: NavTransitionScope,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (!enabled) {
        Box(modifier = modifier) { content() }
        return
    }
    val session = remember(scope) { VideoDetailPredictiveBackFreezeSession() }
    val gestureActive by remember(scope) {
        derivedStateOf(structuralEqualityPolicy()) { scope.gesture != null }
    }
    val freeze = shouldLatchVideoDetailPredictiveBackFreeze(
        gestureActive = gestureActive,
        transitionRunning = scope.isRunning,
        wasLatched = session.latched,
    )
    session.latched = freeze
    val graphicsContext = LocalGraphicsContext.current
    val contentLayer = remember(freeze, graphicsContext) {
        if (freeze) graphicsContext.createGraphicsLayer() else null
    }
    DisposableEffect(contentLayer, graphicsContext) {
        onDispose {
            contentLayer?.let { layer ->
                if (!layer.isReleased) {
                    graphicsContext.releaseGraphicsLayer(layer)
                }
            }
        }
    }
    val drawState = remember(contentLayer) { VideoDetailPredictiveBackFreezeDrawState() }
    CompositionLocalProvider(LocalVideoDetailPredictiveBackFrozen provides freeze) {
        Box(
            modifier = modifier.drawWithContent {
                if (freeze && contentLayer != null) {
                    if (!drawState.recorded) {
                        contentLayer.record {
                            this@drawWithContent.drawContent()
                        }
                        drawState.recorded = true
                        // 手势首帧直接绘制当前内容，避免同帧再做一次离屏合成；
                        // 内容已由滚动锁和提交门控冻结，下一帧起改为绘制冻结层。
                        drawContent()
                    } else {
                        drawLayer(contentLayer)
                    }
                } else {
                    drawState.recorded = false
                    drawContent()
                }
            }
        ) {
            content()
        }
    }
}
