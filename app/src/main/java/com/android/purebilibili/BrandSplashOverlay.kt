package com.android.purebilibili

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.appcompat.content.res.AppCompatResources
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 冷启动全屏开屏「暗夜流光」：
 * 与系统开屏同底色，叠加两团低饱和品牌色氛围光、图标背后的柔光光环、应用图标与品牌字标。
 * 所有动画只读取 [Animatable] 进度到 graphicsLayer 中，不触发重组、不逐帧重绘渐变；
 * 退场结束后由调用方从组合中移除整层，稳态不保留任何图层。
 */
@Composable
internal fun BrandSplashOverlay(
    iconResId: Int,
    introProgress: Animatable<Float, AnimationVector1D>,
    exitProgress: Animatable<Float, AnimationVector1D>,
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    val baseColor = colorResource(R.color.splash_background)
    val pink = colorResource(R.color.bili_pink)
    val blue = colorResource(R.color.bili_brand_blue)
    val wordmarkColor = MaterialTheme.colorScheme.onSurface
    val density = LocalDensity.current
    val wordmarkRisePx = with(density) { SPLASH_BRAND_WORDMARK_RISE_DP.dp.toPx() }
    val logoSizePx = with(density) { SPLASH_BRAND_LOGO_SIZE_DP.dp.roundToPx() }
    val context = LocalContext.current
    // 开屏图标可能是 layer-list / adaptive-icon XML，Compose painterResource 不支持这类 XML，
    // 统一用 Drawable 渲染成位图后再显示，避免冷启动直接抛异常闪退。
    val logoBitmap = remember(iconResId, logoSizePx) {
        loadSplashBrandLogoBitmap(context = context, iconResId = iconResId, sizePx = logoSizePx)
    }
    val glowAlpha = if (isDark) 0.24f else 0.12f
    val haloAlpha = if (isDark) 0.38f else 0.20f

    Box(
        modifier = modifier
            .background(baseColor)
            .graphicsLayer {
                val exit = exitProgress.value
                alpha = splashBrandExitAlpha(exit)
                val zoom = splashBrandExitScale(exit)
                scaleX = zoom
                scaleY = zoom
            },
    ) {
        // 暗夜流光：左上品牌粉、右下品牌蓝两团柔和氛围光。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val progress = introProgress.value
                    alpha = splashBrandGlowAlpha(progress)
                    val scale = splashBrandGlowScale(progress)
                    scaleX = scale
                    scaleY = scale
                }
                .drawWithCache {
                    val longestSide = size.width.coerceAtLeast(size.height)
                    val pinkBrush = Brush.radialGradient(
                        colors = listOf(pink.copy(alpha = glowAlpha), Color.Transparent),
                        center = Offset(size.width * 0.16f, size.height * 0.18f),
                        radius = longestSide * 0.82f,
                    )
                    val blueBrush = Brush.radialGradient(
                        colors = listOf(blue.copy(alpha = glowAlpha * 0.9f), Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.84f),
                        radius = longestSide * 0.92f,
                    )
                    onDrawBehind {
                        drawRect(brush = pinkBrush)
                        drawRect(brush = blueBrush)
                    }
                }
        )
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(contentAlignment = Alignment.Center) {
                // 图标背后的品牌色光环。
                Box(
                    modifier = Modifier
                        .size(232.dp)
                        .graphicsLayer {
                            val progress = introProgress.value
                            alpha = splashBrandGlowAlpha(progress) * haloAlpha
                            val scale = splashBrandHaloScale(progress)
                            scaleX = scale
                            scaleY = scale
                        }
                        .drawWithCache {
                            val radius = size.minDimension * 0.5f
                            val brush = Brush.radialGradient(
                                colors = listOf(
                                    pink.copy(alpha = 0.55f),
                                    blue.copy(alpha = 0.28f),
                                    Color.Transparent,
                                ),
                                center = Offset(size.width * 0.5f, size.height * 0.5f),
                                radius = radius,
                            )
                            onDrawBehind { drawCircle(brush = brush, radius = radius) }
                        }
                )
                if (logoBitmap != null) {
                    Image(
                        bitmap = logoBitmap,
                        contentDescription = null,
                        modifier = Modifier
                            .size(SPLASH_BRAND_LOGO_SIZE_DP.dp)
                            .clip(RoundedCornerShape(SPLASH_BRAND_LOGO_CORNER_DP.dp))
                            .graphicsLayer {
                                val progress = introProgress.value
                                alpha = splashBrandLogoAlpha(progress)
                                val scale = splashBrandLogoScale(progress)
                                scaleX = scale
                                scaleY = scale
                            }
                    )
                }
            }
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = "BiliPai",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp,
                color = wordmarkColor,
                modifier = Modifier.graphicsLayer {
                    val progress = introProgress.value
                    alpha = splashBrandWordmarkAlpha(progress)
                    translationY = wordmarkRisePx * splashBrandWordmarkRise(progress)
                }
            )
        }
    }
}

/** 把任意类型的 Drawable（layer-list / adaptive-icon / 位图 / 矢量）渲染成方形位图，失败时返回 null。 */
internal fun loadSplashBrandLogoBitmap(
    context: Context,
    iconResId: Int,
    sizePx: Int,
): ImageBitmap? {
    if (iconResId == 0 || sizePx <= 0) return null
    return runCatching {
        val drawable = AppCompatResources.getDrawable(context, iconResId)
            ?: context.getDrawable(iconResId)
            ?: return@runCatching null
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(canvas)
        bitmap.asImageBitmap()
    }.getOrNull()
}
