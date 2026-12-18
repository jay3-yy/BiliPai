package com.android.purebilibili

import kotlin.math.roundToInt

/**
 * 冷启动开屏动画：「暗夜流光 · 全屏开屏」(Dark Aurora Full-screen Splash)。
 *
 * 设计参考 iOS / Telegram / Spotify 一类主流应用在暗黑模式下的启动体验：
 * 1. 系统开屏窗口只做一次极短的整窗淡出（仅 View.alpha），与 Compose 全屏开屏同底色交叉溶解；
 * 2. Compose 全屏开屏层接管：深色底 + 两团低饱和品牌色氛围光（粉 / 蓝）缓慢铺开；
 * 3. 应用图标从 0.86 弹性落稳到 1.0 并淡入，背后的品牌色光环同步扩散；
 * 4. 品牌字标 "BiliPai" 自下而上轻移 12dp 并淡入；
 * 5. 首页就绪后，全屏开屏以 1.00 → 1.08 轻微推近并淡出，同时首页内容 0.96 → 1.00 淡入承接。
 *
 * 性能约束：整段动画只修改 alpha / scale / translationY 这些 RenderNode 属性，
 * 渐变使用 drawWithCache 静态缓存，不使用 RenderEffect 实时模糊、3D 旋转或额外图层，
 * 也不在帧回调里分配对象；动画结束后整层从组合中移除，稳态零开销。
 */

/** 系统开屏窗口淡出时长（与 Compose 全屏开屏交叉溶解）。 */
internal fun splashSystemFadeDurationMs(): Long = 200L

/** 全屏开屏入场（氛围光 + 图标 + 字标）时长。 */
internal fun splashBrandIntroDurationMs(): Long = 460L

/** 入场完成后到开始退场的短暂停留，让字标落稳。 */
internal fun splashBrandDwellDurationMs(): Long = 80L

/** 全屏开屏退场（推近 + 淡出）时长。 */
internal fun splashBrandExitDurationMs(): Long = 340L

internal fun splashExitDurationMs(): Long = splashSystemFadeDurationMs()

/** 首页内容入场（淡入 + 轻微放大）时长；与全屏开屏退场重叠进行。 */
internal fun splashContentRevealDurationMs(): Long = 380L

/** 等待系统开屏开始退场的兜底超时。 */
internal fun splashExitWaitTimeoutMs(): Long = splashExitDurationMs() + 500L

/** 首页内容入场等待总超时（含全屏开屏完整播放时长）。 */
internal fun splashContentRevealWaitTimeoutMs(): Long =
    splashExitWaitTimeoutMs() + splashHomeReadyTimeoutMs() +
        splashBrandIntroDurationMs() + splashBrandDwellDurationMs() + splashBrandExitDurationMs()

/** 首页入场缩放起始值：0.96 → 1.00。 */
internal const val SPLASH_CONTENT_REVEAL_START_SCALE = 0.96f

/** 自定义开屏壁纸淡出时轻微推近的最大比例：1.00 → 1.06。 */
internal const val SPLASH_OVERLAY_FADE_ZOOM = 0.06f

/** 全屏开屏图标入场起始缩放：0.86 → 1.00。 */
internal const val SPLASH_BRAND_LOGO_START_SCALE = 0.86f

/** 全屏开屏图标显示尺寸与圆角（与系统开屏图标视觉比例一致）。 */
internal const val SPLASH_BRAND_LOGO_SIZE_DP = 112
internal const val SPLASH_BRAND_LOGO_CORNER_DP = 26

/** 全屏开屏氛围光入场缩放：0.72 → 1.08。 */
internal const val SPLASH_BRAND_GLOW_START_SCALE = 0.72f
internal const val SPLASH_BRAND_GLOW_END_SCALE = 1.08f

/** 全屏开屏图标背后光环缩放：0.80 → 1.12。 */
internal const val SPLASH_BRAND_HALO_START_SCALE = 0.80f
internal const val SPLASH_BRAND_HALO_END_SCALE = 1.12f

/** 品牌字标入场时自下而上位移（dp）。 */
internal const val SPLASH_BRAND_WORDMARK_RISE_DP = 12f

/** 全屏开屏退场时推近的最大比例：1.00 → 1.08。 */
internal const val SPLASH_BRAND_EXIT_ZOOM = 0.08f

// 归一化入场进度（0..1）上的关键节点。
private const val LOGO_SETTLE_END = 0.62f
private const val LOGO_FADE_END = 0.30f
private const val GLOW_FADE_END = 0.65f
private const val GLOW_SCALE_END = 0.85f
private const val WORDMARK_START = 0.28f
private const val WORDMARK_END = 0.90f

/** 全屏开屏图标缩放：0.86 → 1.00，ease-out-quint 弹性落稳。 */
internal fun splashBrandLogoScale(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    val t = easeOutQuint((p / LOGO_SETTLE_END).coerceIn(0f, 1f))
    return SPLASH_BRAND_LOGO_START_SCALE + (1f - SPLASH_BRAND_LOGO_START_SCALE) * t
}

/** 全屏开屏图标透明度：前 30% 淡入。 */
internal fun splashBrandLogoAlpha(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    return easeOutCubic((p / LOGO_FADE_END).coerceIn(0f, 1f))
}

/** 氛围光透明度：前 65% 柔和铺开。 */
internal fun splashBrandGlowAlpha(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    return easeOutCubic((p / GLOW_FADE_END).coerceIn(0f, 1f))
}

/** 氛围光缩放：0.72 → 1.08。 */
internal fun splashBrandGlowScale(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    val t = easeOutCubic((p / GLOW_SCALE_END).coerceIn(0f, 1f))
    return SPLASH_BRAND_GLOW_START_SCALE + (SPLASH_BRAND_GLOW_END_SCALE - SPLASH_BRAND_GLOW_START_SCALE) * t
}

/** 图标背后光环缩放：0.80 → 1.12。 */
internal fun splashBrandHaloScale(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    val t = easeOutCubic(p)
    return SPLASH_BRAND_HALO_START_SCALE + (SPLASH_BRAND_HALO_END_SCALE - SPLASH_BRAND_HALO_START_SCALE) * t
}

/** 品牌字标透明度：28% 起淡入，90% 处完全显现。 */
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

/** 全屏开屏退场缩放：1.00 → 1.08，加速推近（ease-in），像镜头穿过图标。 */
internal fun splashBrandExitScale(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    return 1f + SPLASH_BRAND_EXIT_ZOOM * easeInCubic(p)
}

/** 首页入场淡入：起势快、收尾稳。 */
internal fun splashContentRevealAlpha(progress: Float): Float =
    easeOutCubic(progress.coerceIn(0f, 1f))

/** 首页入场缩放：0.96 → 1.00，快速落稳（ease-out）。 */
internal fun splashContentRevealScale(progress: Float): Float {
    val t = easeOutQuint(progress.coerceIn(0f, 1f))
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

private fun easeOutQuint(value: Float): Float {
    val inv = 1f - value.coerceIn(0f, 1f)
    return 1f - inv * inv * inv * inv * inv
}
