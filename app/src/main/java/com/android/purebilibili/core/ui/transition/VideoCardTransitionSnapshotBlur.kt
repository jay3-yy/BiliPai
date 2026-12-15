package com.android.purebilibili.core.ui.transition

import android.os.Build
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.layer.drawLayer
import com.android.purebilibili.core.ui.adaptive.MotionTier

/**
 * 来源仍挂载的容器转场复用卡片景深的来源缓存、可变半径模糊纹理与半径补偿。
 * 调用方负责缩放、圆角及遮罩；此处仅处理模糊，前景实时画面不进入缓存。
 */
internal fun Modifier.videoCardTransitionSnapshotBlur(
    frameProvider: () -> VideoCardTransitionBackgroundFrame?,
    refreshSourceProvider: () -> Boolean,
    maxBlurRadiusPxProvider: (density: Float) -> Float = { density ->
        resolveVideoCardTransitionMaxBlurRadiusPx(MotionTier.Normal, density)
    },
): Modifier = drawWithCache {
    val snapshot = VideoCardTransitionSnapshotHandle(
        contentLayer = obtainGraphicsLayer(),
        sourceLayer = obtainGraphicsLayer(),
        sharpLayer = obtainGraphicsLayer(),
        state = VideoCardTransitionSnapshotLayerState(),
        softBlurLayer = obtainGraphicsLayer(),
    )
    var recorded = false
    var refreshing = false
    onDrawWithContent {
        val frame = frameProvider()
        val maxBlurRadiusPx = if (frame != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            maxBlurRadiusPxProvider(density)
        } else {
            0f
        }
        val defaultMaxBlurRadiusPx = resolveVideoCardTransitionMaxBlurRadiusPx(MotionTier.Normal, density)
        val radiusScale = if (defaultMaxBlurRadiusPx > 0.01f) {
            (maxBlurRadiusPx / defaultMaxBlurRadiusPx).coerceIn(0f, 1.25f)
        } else {
            0f
        }
        val effectiveBlurRadiusPx = if (frame != null) {
            (frame.blurRadiusPx * radiusScale).coerceAtMost(maxBlurRadiusPx)
        } else {
            0f
        }
        if (frame == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            effectiveBlurRadiusPx <= 0.01f
        ) {
            if (recorded) snapshot.releaseSession()
            recorded = false
            refreshing = false
            drawContent()
        } else {
            val refresh = refreshSourceProvider()
            // 进入只捕获一次，返回/取消后再次返回时按当前来源刷新一次。
            if (!recorded || (refresh && !refreshing)) {
                snapshot.recordSource(this) { this@onDrawWithContent.drawContent() }
                recorded = true
            }
            refreshing = refresh
            val cleanFrame = frame.copy(
                blurRadiusPx = effectiveBlurRadiusPx,
                contentScale = 1f,
                cornerRadiusPx = 0f,
                shadowElevationPx = 0f,
            )
            val rasterScale = snapshot.prepareEffectLayer(this, effectiveBlurRadiusPx)
            applyVideoCardTransitionSnapshotFrame(
                contentLayer = snapshot.contentLayer,
                snapshotState = snapshot.state,
                frame = cleanFrame,
                canvasSize = size,
                rasterScale = rasterScale,
                layerAlpha = 1f,
            )
            drawLayer(snapshot.contentLayer)
        }
    }
}
