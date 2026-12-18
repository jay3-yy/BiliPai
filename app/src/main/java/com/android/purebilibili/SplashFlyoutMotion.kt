package com.android.purebilibili

import kotlin.math.roundToInt

/**
 * 冷启动开屏动画：「极夜聚光 · 全屏开屏」(Dark Spotlight Splash)。
 *
 * 采用市面上主流暗黑模式 App（Telegram / X / Spotify / 抖音等）最常见的开屏语言：
 * 1. 系统开屏窗口只做一次极短的整窗淡出（仅 View.alpha），与 Compose 全屏开屏同底色交叉溶解；
 * 2. Compose 全屏开屏层接管：纯黑全屏底（浅色模式为纯白），图标背后只有一团低饱和品牌粉柔光；
 * 3. 应用图标从 0.88 柔和放大落稳到 1.00 并淡入，随后缓慢呼吸一次，一道高光斜扫过图标表面；
 * 4. 品牌字标 "BiliPai" 自下而上轻移 14dp 淡入；
 * 5. 首页就绪后，全屏开屏停留片刻，再以 1.00 → 1.04 轻微推近、缓入缓出淡出，
 *    首页内容 0.97 → 1.00 缓慢淡入承接，整体节奏从容不突兀。
 *
 * 性能约束：整段动画只修改 alpha / scale / translationX / translationY 这些 RenderNode 属性，
 * 渐变使用 drawWithCache 静态缓存，不使用 RenderEffect 实时模糊、3D 旋转或额外图层，
 * 也不在帧回调里分配对象；动画结束后整层从组合中移除，稳态零开销。
 */

/** 系统开屏窗口淡出时长（与 Compose 全屏开屏交叉溶解）。 */
internal fun splashSystemFadeDurationMs(): Long = 240L

/** 全屏开屏入场（柔光 + 图标落位 + 扫光 + 字标）时长：慢入，让动画被完整看见。 */
internal fun splashBrandIntroDurationMs(): Long = 820L

/** 入场完成后到开始退场的停留，让图标轻呼吸一次、字标落稳。 */
internal fun splashBrandDwellDurationMs(): Long = 220L

/** 全屏开屏退场（推近 + 淡出）时长：缓入缓出，不突兀。 */
internal fun splashBrandExitDurationMs(): Long = 480L

internal fun splashExitDurationMs(): Long = splashSystemFadeDurationMs()

/** 首页内容入场（淡入 + 轻微放大）时长；与全屏开屏退场重叠进行，收尾更柔和。 */
internal fun splashContentRevealDurationMs(): Long = 600L

/** 等待系统开屏开始退场的兜底超时。 */
internal fun splashExitWaitTimeoutMs(): Long = splashExitDurationMs() + 500L

/** 首页内容入场等待总超时（含全屏开屏完整播放时长）。 */
internal fun splashContentRevealWaitTimeoutMs(): Long =
    splashExitWaitTimeoutMs() + splashHomeReadyTimeoutMs() +
        splashBrandIntroDurationMs() + splashBrandDwellDurationMs() + splashBrandExitDurationMs()

/** 首页入场缩放起始值：0.97 → 1.00。 */
internal const val SPLASH_CONTENT_REVEAL_START_SCALE = 0.97f

/** 自定义开屏壁纸淡出时轻微推近的最大比例：1.00 → 1.06。 */
internal const val SPLASH_OVERLAY_FADE_ZOOM = 0.06f

/** 全屏开屏图标入场起始缩放：0.88 → 1.00（柔和 ease-out，无回弹）。 */
internal const val SPLASH_BRAND_LOGO_START_SCALE = 0.88f

/** 全屏开屏图标显示尺寸与圆角。 */
internal const val SPLASH_BRAND_LOGO_SIZE_DP = 104
internal const val SPLASH_BRAND_LOGO_CORNER_DP = 24

/** 图标背后柔光入场缩放：0.72 → 1.06。 */
internal const val SPLASH_BRAND_SPOTLIGHT_START_SCALE = 0.72f
internal const val SPLASH_BRAND_SPOTLIGHT_END_SCALE = 1.06f

/** 品牌字标入场时自下而上位移（dp）。 */
internal const val SPLASH_BRAND_WORDMARK_RISE_DP = 14f

/** 停留阶段图标轻呼吸幅度：1.00 → 1.012 → 1.00。 */
internal const val SPLASH_BRAND_BREATH_SCALE = 0.012f

/** 全屏开屏退场时推近的最大比例：1.00 → 1.04。 */
internal const val SPLASH_BRAND_EXIT_ZOOM = 0.04f

// 归一化入场进度（0..1）上的关键节点：图标先落位，字标与扫光随后，节奏错落。
private const val LOGO_SETTLE_END = 0.62f
private const val LOGO_FADE_END = 0.24f
private const val SPOTLIGHT_FADE_END = 0.55f
private const val SPOTLIGHT_SCALE_END = 0.90f
private const val SHINE_START = 0.42f
private const val SHINE_END = 0.95f
private const val WORDMARK_START = 0.32f
private const val WORDMARK_END = 0.92f

/** 全屏开屏图标缩放：0.88 → 1.00，柔和 ease-out 落稳，无回弹。 */
internal fun splashBrandLogoScale(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    val t = easeOutCubic((p / LOGO_SETTLE_END).coerceIn(0f, 1f))
    return SPLASH_BRAND_LOGO_START_SCALE +
        (1f - SPLASH_BRAND_LOGO_START_SCALE) * t
}

/** 全屏开屏图标透明度：前 24% 淡入。 */
internal fun splashBrandLogoAlpha(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    return easeOutCubic((p / LOGO_FADE_END).coerceIn(0f, 1f))
}

/** 图标背后柔光透明度：前 55% 柔和亮起。 */
internal fun splashBrandSpotlightAlpha(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    return easeOutCubic((p / SPOTLIGHT_FADE_END).coerceIn(0f, 1f))
}

/** 图标背后柔光缩放：0.72 → 1.06。 */
internal fun splashBrandSpotlightScale(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    val t = easeOutCubic((p / SPOTLIGHT_SCALE_END).coerceIn(0f, 1f))
    return SPLASH_BRAND_SPOTLIGHT_START_SCALE +
        (SPLASH_BRAND_SPOTLIGHT_END_SCALE - SPLASH_BRAND_SPOTLIGHT_START_SCALE) * t
}

/** 停留阶段的呼吸波形：0 → 1 → 0（单次正弦，无分配）。 */
internal fun splashBrandBreathWave(dwellProgress: Float): Float {
    val d = dwellProgress.coerceIn(0f, 1f)
    return kotlin.math.sin(Math.PI.toFloat() * d).coerceIn(0f, 1f)
}

/** 停留阶段图标缩放：1.00 → 1.012 → 1.00。 */
internal fun splashBrandBreathScale(dwellProgress: Float): Float =
    1f + SPLASH_BRAND_BREATH_SCALE * splashBrandBreathWave(dwellProgress)

/** 图标表面扫光进度：42% 起扫，95% 结束（0..1，两端夹紧）。 */
internal fun splashBrandShineProgress(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    if (p <= SHINE_START) return 0f
    if (p >= SHINE_END) return 1f
    return easeInOutCubic((p - SHINE_START) / (SHINE_END - SHINE_START))
}

/** 扫光层水平位移比例：-1 → +1（乘图标尺寸即位移像素）。 */
internal fun splashBrandShineTranslation(progress: Float): Float =
    splashBrandShineProgress(progress) * 2f - 1f

/** 扫光透明度：只在扫动区间内可见，两端平滑淡出（三角包络，无分配）。 */
internal fun splashBrandShineAlpha(progress: Float): Float {
    val t = splashBrandShineProgress(progress)
    if (t <= 0f || t >= 1f) return 0f
    return (1f - kotlin.math.abs(t * 2f - 1f)).coerceIn(0f, 1f)
}

/** 品牌字标透明度：26% 起淡入，84% 处完全显现。 */
internal fun splashBrandWordmarkAlpha(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    if (p <= WORDMARK_START) return 0f
    val t = ((p - WORDMARK_START) / (WORDMARK_END - WORDMARK_START)).coerceIn(0f, 1f)
    return easeOutCubic(t)
}

/** 品牌字标上移进度：1 表示仍在起始位移，0 表示已落位。 */
internal fun splashBrandWordmarkRise(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    if (p <= WORDMARK_START) return 1f
    val t = ((p - WORDMARK_START) / (WORDMARK_END - WORDMARK_START)).coerceIn(0f, 1f)
    return 1f - easeOutCubic(t)
}

/** 全屏开屏退场透明度：1 → 0（缓入缓出，起收都柔和）。 */
internal fun splashBrandExitAlpha(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    return (1f - easeInOutCubic(p)).coerceIn(0f, 1f)
}

/** 全屏开屏退场缩放：1.00 → 1.04，缓入缓出轻推，不抢节奏。 */
internal fun splashBrandExitScale(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    return 1f + SPLASH_BRAND_EXIT_ZOOM * easeInOutCubic(p)
}

/** 首页入场淡入：柔和 ease-out，避免首页“突然冒出来”。 */
internal fun splashContentRevealAlpha(progress: Float): Float {
    val t = easeInOutCubic(progress.coerceIn(0f, 1f))
    return (0.15f * easeOutCubic(t) + 0.85f * t).coerceIn(0f, 1f)
}

/** 首页入场缩放：0.97 → 1.00，平缓落稳（ease-out cubic）。 */
internal fun splashContentRevealScale(progress: Float): Float {
    val t = easeOutCubic(progress.coerceIn(0f, 1f))
    return SPLASH_CONTENT_REVEAL_START_SCALE +
        (1f - SPLASH_CONTENT_REVEAL_START_SCALE) * t
}

/** 自定义开屏壁纸淡出时的推近比例：overlayAlpha = 1 时为 1.0，淡出到 0 时放大到 1.06。 */
internal fun splashOverlayFadeScale(overlayAlpha: Float): Float {
    val alpha = overlayAlpha.coerceIn(0f, 1f)
    return 1f + SPLASH_OVERLAY_FADE_ZOOM * (1f - alpha)
}

internal fun splashFlyoutCornerRadiusPx(sizePx: Int): Float {
    return sizePx.coerceAtLeast(0) * 0.24f
}

internal fun resolveSplashFlyoutTargetSizePx(
    systemIconWidthPx: Int,
    systemIconHeightPx: Int,
    density: Float,
): Int {
    val safeDensity = density.coerceAtLeast(0.1f)
    return if (hasSplashFlyoutIconSize(systemIconWidthPx, systemIconHeightPx, safeDensity)) {
        minOf(systemIconWidthPx, systemIconHeightPx)
    } else {
        (112f * safeDensity).roundToInt().coerceAtLeast(1)
    }
}

internal fun hasSplashFlyoutIconSize(widthPx: Int, heightPx: Int, density: Float): Boolean {
    val shortSidePx = minOf(widthPx, heightPx)
    return maxOf(widthPx, heightPx) <= shortSidePx * 1.2f && shortSidePx / density in 72f..160f
}

internal fun splashProgressAfter(progress: Float, start: Float): Float =
    ((progress - start) / (1f - start)).coerceIn(0f, 1f)

internal enum class SplashFlyoutTargetType {
    SYSTEM_ICON,
    FALLBACK_ICON,
    SPLASH_ROOT
}

internal fun resolveSplashFlyoutTargetType(
    hasSystemIcon: Boolean,
    hasFallbackIcon: Boolean
): SplashFlyoutTargetType {
    return when {
        hasSystemIcon -> SplashFlyoutTargetType.SYSTEM_ICON
        hasFallbackIcon -> SplashFlyoutTargetType.FALLBACK_ICON
        else -> SplashFlyoutTargetType.SPLASH_ROOT
    }
}

private fun easeOutCubic(value: Float): Float {
    val t = value.coerceIn(0f, 1f)
    val inv = 1f - t
    return 1f - inv * inv * inv
}

private fun easeInCubic(value: Float): Float {
    val t = value.coerceIn(0f, 1f)
    return t * t * t
}

private fun easeInOutCubic(value: Float): Float {
    val t = value.coerceIn(0f, 1f)
    if (t < 0.5f) return 4f * t * t * t
    val inv = -2f * t + 2f
    return 1f - (inv * inv * inv) / 2f
}

