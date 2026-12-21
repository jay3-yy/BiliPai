package com.android.purebilibili.feature.dynamic.components

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.store.SettingsManager.DynamicDetailImageLayout
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.blur.LocalAppLowBlurBudgetForced
import com.android.purebilibili.core.ui.motion.continuityTween
import com.android.purebilibili.core.ui.motion.emphasizedEnterTween
import com.android.purebilibili.core.ui.motion.emphasizedExitTween
import com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion
import kotlin.math.roundToInt

private const val DETAIL_LAYOUT_ICON_ENTER_MS = 220
private const val DETAIL_LAYOUT_ICON_EXIT_MS = 140
private const val DETAIL_LAYOUT_CONTENT_ENTER_MS = 260
private const val DETAIL_LAYOUT_CONTENT_EXIT_MS = 150
private const val DETAIL_LAYOUT_SIZE_TRANSITION_MS = 300
private const val DETAIL_LAYOUT_BLUR_OUT_MS = 110
private const val DETAIL_LAYOUT_BLUR_IN_MS = 230
private val DETAIL_LAYOUT_PEAK_BLUR_DP = 10.dp

/** 动态详情右上角图片排版切换图标的平滑缩放淡入淡出过渡。 */
@Composable
internal fun DynamicDetailImageLayoutIconTransition(
    layout: DynamicDetailImageLayout,
    content: @Composable (DynamicDetailImageLayout) -> Unit,
) {
    val motionEnabled = LocalComponentMotionEnabled.current && !rememberSystemReduceMotion()
    if (!motionEnabled) {
        content(layout)
        return
    }
    AnimatedContent(
        targetState = layout,
        transitionSpec = {
            (fadeIn(animationSpec = emphasizedEnterTween(DETAIL_LAYOUT_ICON_ENTER_MS)) +
                scaleIn(
                    initialScale = 0.82f,
                    animationSpec = emphasizedEnterTween(DETAIL_LAYOUT_ICON_ENTER_MS),
                )) togetherWith
                (fadeOut(animationSpec = emphasizedExitTween(DETAIL_LAYOUT_ICON_EXIT_MS)) +
                    scaleOut(
                        targetScale = 0.82f,
                        animationSpec = emphasizedExitTween(DETAIL_LAYOUT_ICON_EXIT_MS),
                    ))
        },
        label = "dynamicDetailImageLayoutIcon",
    ) { targetLayout ->
        content(targetLayout)
    }
}

private class DynamicLayoutBlurEffectCache {
    private var lastRadiusPx: Float = 0f
    private var cachedEffect: RenderEffect? = null

    fun resolve(radiusPx: Float): RenderEffect? {
        if (radiusPx < 1f) {
            lastRadiusPx = 0f
            cachedEffect = null
            return null
        }
        val quantized = radiusPx.roundToInt().toFloat()
        if (quantized != lastRadiusPx || cachedEffect == null) {
            lastRadiusPx = quantized
            cachedEffect = BlurEffect(
                radiusX = quantized,
                radiusY = quantized,
                edgeTreatment = TileMode.Clamp,
            )
        }
        return cachedEffect
    }
}

/**
 * 动态详情图片排版（宫格 ↔ 大图列表）的平滑过渡容器：
 * - 高度与内容使用 [AnimatedContent] + [SizeTransform] 平滑伸缩与微缩放淡入淡出；
 * - Android 12+ 且非低模糊预算时，在切换瞬间叠加短促的散焦→聚焦模糊脉冲，静止时清零 [RenderEffect]；
 * - 列表态、减少动效或关闭组件动效时零开销直接渲染。
 */
@Composable
internal fun DynamicDetailImageLayoutContentTransition(
    layout: DynamicDetailImageLayout,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.(DynamicDetailImageLayout) -> Unit,
) {
    val motionEnabled = enabled && LocalComponentMotionEnabled.current && !rememberSystemReduceMotion()
    if (!motionEnabled) {
        Column(modifier = modifier.fillMaxWidth()) {
            content(layout)
        }
        return
    }
    val lowBlurBudgetForced = LocalAppLowBlurBudgetForced.current.value
    val allowBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !lowBlurBudgetForced
    val maxBlurPx = with(LocalDensity.current) { DETAIL_LAYOUT_PEAK_BLUR_DP.toPx() }
    val blurProgress = remember { Animatable(0f) }
    val blurCache = remember { DynamicLayoutBlurEffectCache() }
    var initialized by remember { mutableStateOf(false) }

    LaunchedEffect(layout, allowBlur) {
        if (!initialized) {
            initialized = true
            return@LaunchedEffect
        }
        if (!allowBlur) {
            if (blurProgress.value != 0f) blurProgress.snapTo(0f)
            return@LaunchedEffect
        }
        blurProgress.animateTo(
            targetValue = 1f,
            animationSpec = emphasizedExitTween(DETAIL_LAYOUT_BLUR_OUT_MS),
        )
        blurProgress.animateTo(
            targetValue = 0f,
            animationSpec = emphasizedEnterTween(DETAIL_LAYOUT_BLUR_IN_MS),
        )
    }

    AnimatedContent(
        targetState = layout,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                renderEffect = if (allowBlur) {
                    blurCache.resolve(blurProgress.value * maxBlurPx)
                } else {
                    null
                }
            },
        transitionSpec = {
            (fadeIn(animationSpec = continuityTween(DETAIL_LAYOUT_CONTENT_ENTER_MS)) +
                scaleIn(
                    initialScale = 0.97f,
                    animationSpec = continuityTween(DETAIL_LAYOUT_CONTENT_ENTER_MS),
                )) togetherWith
                (fadeOut(animationSpec = emphasizedExitTween(DETAIL_LAYOUT_CONTENT_EXIT_MS)) +
                    scaleOut(
                        targetScale = 0.97f,
                        animationSpec = emphasizedExitTween(DETAIL_LAYOUT_CONTENT_EXIT_MS),
                    )) using SizeTransform(
                clip = true,
                sizeAnimationSpec = { _, _ -> continuityTween(DETAIL_LAYOUT_SIZE_TRANSITION_MS) },
            )
        },
        label = "dynamicDetailImageLayoutContent",
    ) { targetLayout ->
        Column(modifier = Modifier.fillMaxWidth()) {
            content(targetLayout)
        }
    }
}
