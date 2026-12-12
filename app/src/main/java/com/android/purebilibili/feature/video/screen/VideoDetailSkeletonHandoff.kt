package com.android.purebilibili.feature.video.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.feature.video.ui.components.VideoDetailSkeletonLayer

/** 分栏独立交接，保留骨架直到正文完全覆盖；材质与分栏尺寸由调用方决定。 */
@Composable
internal fun VideoDetailSkeletonHandoff(
    identity: String,
    ready: Boolean,
    loading: Boolean,
    entryContentReady: Boolean = true,
    modifier: Modifier = Modifier,
    skeleton: @Composable () -> Unit,
    content: @Composable () -> Unit,
) = key(identity) {
    val mountContent = ready && entryContentReady
    // 首次组合已有详情时沿用导航入场。迟到的详情等分栏可以绘制后才开始淡入。
    val seeded = remember { ready }
    val reveal = rememberVideoDetailLateContentReveal(
        animateOnMount = false,
        contentVisible = mountContent || (seeded && ready),
    )
    val retainSkeleton by remember(ready, loading, entryContentReady) {
        // 详情先到、挂载许可未到时继续保留骨架，避免分栏短暂露出空白。
        derivedStateOf { loading || (ready && (!entryContentReady || reveal.value < 1f)) }
    }
    Box(modifier) {
        if (retainSkeleton) {
            // 正文带有自己的分栏底色，淡入时自然盖住骨架。
            VideoDetailSkeletonLayer(loading = loading && !ready, content = skeleton)
        }
        if (mountContent) {
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer { alpha = reveal.value }
                    .background(AppSurfaceTokens.surface()),
            ) { content() }
        }
    }
}
