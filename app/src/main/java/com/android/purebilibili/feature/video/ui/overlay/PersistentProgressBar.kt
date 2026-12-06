package com.android.purebilibili.feature.video.ui.overlay

import com.android.purebilibili.core.ui.AppContentColors

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

internal fun resolvePersistentProgressFraction(current: Long, duration: Long): Float {
    return resolveProgressFraction(
        positionMs = current,
        durationMs = duration
    )
}

/** 绘制阶段延迟读取进度，避免常驻底条每次采样都触发组合与重新布局。 */
@Composable
internal fun PersistentBottomProgressBar(
    progressProvider: () -> PlayerProgress,
    modifier: Modifier = Modifier,
) {
    val activeColor = AppContentColors.selectionAccent(
        com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled,
    )
    val trackColor = Color.White.copy(alpha = 0.3f)
    Spacer(
        modifier = modifier
            .fillMaxWidth()
            .height(2.dp)
            .drawBehind {
                val progress = progressProvider()
                if (progress.duration <= 0L) return@drawBehind
                val fraction = resolvePersistentProgressFraction(
                    current = progress.current,
                    duration = progress.duration,
                )
                drawRect(color = trackColor)
                if (fraction > 0f) {
                    drawRect(
                        color = activeColor,
                        size = Size(width = size.width * fraction, height = size.height),
                    )
                }
            }
    )
}

@Composable
internal fun PersistentBottomProgressBar(
    current: Long,
    duration: Long,
    modifier: Modifier = Modifier
) {
    if (duration <= 0L) return
    val activeColor = AppContentColors.selectionAccent(
        com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled,
    )
    val trackColor = Color.White.copy(alpha = 0.3f)
    val fraction = resolvePersistentProgressFraction(current = current, duration = duration)
    Spacer(
        modifier = modifier
            .fillMaxWidth()
            .height(2.dp)
            .drawBehind {
                drawRect(color = trackColor)
                if (fraction > 0f) {
                    drawRect(
                        color = activeColor,
                        size = Size(width = size.width * fraction, height = size.height),
                    )
                }
            }
    )
}
