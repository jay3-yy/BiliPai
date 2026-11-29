package com.android.purebilibili.feature.audio.lyrics.halcyon

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.translate

/**
 * Ported Halcyon flow background accents (soft drifting palette blobs).
 * Used as an optional layer under immersive lyrics chrome.
 */
@Composable
internal fun PlayerFlowBackground(
    palette: PlayerPalette,
    animate: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val animationGate = com.android.purebilibili.core.ui.rememberDecorativeAnimationGate()
    val driftState = if (animate && LocalPlayerSurfaceActive.current && animationGate.active) {
        rememberInfiniteTransition(label = "player_flow_background").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 14_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "player_flow_background_drift",
        )
    } else {
        null
    }
    Spacer(
        modifier = modifier
            .fillMaxSize()
            .background(palette.middle)
            .then(animationGate.modifier)
            .drawWithCache {
                val w = size.width
                val h = size.height
                val radius = (minOf(w, h) * 0.55f).coerceAtLeast(1f)
                val baseGradient = Brush.verticalGradient(
                    listOf(palette.top, palette.middle, palette.bottom),
                )
                val accentBlob = Brush.radialGradient(
                    listOf(palette.accent.copy(alpha = 0.18f), Color.Transparent),
                    center = Offset.Zero,
                    radius = radius,
                )
                val topBlob = Brush.radialGradient(
                    listOf(palette.top.copy(alpha = 0.16f), Color.Transparent),
                    center = Offset.Zero,
                    radius = radius,
                )
                onDrawBehind {
                    val drift = driftState?.value ?: 0.3f
                    val t = drift * Math.PI.toFloat() * 2f
                    drawRect(brush = baseGradient)
                    translate(
                        left = (0.25f + 0.12f * kotlin.math.sin(t)) * w,
                        top = (0.30f + 0.10f * kotlin.math.cos(t)) * h,
                    ) {
                        drawCircle(brush = accentBlob, radius = radius, center = Offset.Zero)
                    }
                    translate(
                        left = (0.78f + 0.10f * kotlin.math.cos(t * 1.3f)) * w,
                        top = (0.55f + 0.12f * kotlin.math.sin(t * 0.8f)) * h,
                    ) {
                        drawCircle(brush = topBlob, radius = radius, center = Offset.Zero)
                    }
                }
            }
    )
}
