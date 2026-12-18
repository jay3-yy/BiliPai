package com.android.purebilibili

import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 冷启动开屏动画：「星尘汇聚 · 全屏开屏」(Stardust Convergence Splash)。
 *
 * 不再展示任何 App 图标，纯黑全屏（浅色模式为纯白）上用光与字标完成一次完整开屏：
 * 1. 系统开屏窗口只做一次极短的整窗淡出（仅 View.alpha），与 Compose 全屏开屏同底色交叉溶解；
 * 2. Compose 全屏开屏层接管：细碎星尘（品牌粉 + 中性白）从四周螺旋汇聚到屏幕中心，
 *    途中带轻微闪烁，汇聚成中心一团品牌粉微光；
 * 3. 微光短暂停留后轻轻散开，星尘随之淡出；
 * 4. 品牌字标 "BiliPai" 与副标题在汇聚完成后自下而上淡入（0.96 → 1.00 轻推、字距固定不重排）；
 * 5. 首页就绪后，全屏开屏以 1.00 → 1.05 轻微推近、缓入缓出淡出，
 *    首页内容 0.97 → 1.00 缓慢淡入承接，整体节奏从容不突兀。
 *
 * 性能约束：粒子每帧只做三角函数与 drawCircle（预计算参数，帧内零分配），
 * 微光渐变使用 drawWithCache 静态缓存，图层动画只修改 alpha / scale / translationY，
 * 不使用 RenderEffect 实时模糊、3D 旋转或额外图层；动画结束后整层从组合中移除，稳态零开销。
 */

/** 系统开屏窗口淡出时长（与 Compose 全屏开屏交叉溶解）。 */
internal fun splashSystemFadeDurationMs(): Long = 180L

/** 全屏开屏入场（星尘螺旋汇聚 + 中心微光 + 字标浮现）时长：慢入，让动画被完整看见。 */
internal fun splashBrandIntroDurationMs(): Long = 900L

/** 入场完成后到开始退场的停留，让中心微光轻呼吸一次、字标落稳。 */
internal fun splashBrandDwellDurationMs(): Long = 350L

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

/** 星尘粒子数量（预计算，帧内零分配）。 */
internal const val SPLASH_DUST_COUNT = 72

/** 星尘汇聚中心与字标的纵向位置（相对屏幕高度），与示例一致：粒子 44%，字标 57%。 */
internal const val SPLASH_DUST_CENTER_Y_RATIO = 0.44f
internal const val SPLASH_BRAND_WORDMARK_CENTER_Y_RATIO = 0.57f

/** 星尘初始分布半径占屏幕最大边的比例。 */
internal const val SPLASH_DUST_SPREAD_RATIO = 0.58f

/** 中心微光半径占屏幕短边的比例。 */
internal const val SPLASH_DUST_CORE_RADIUS_RATIO = 0.42f

/** 中心微光入场缩放：0.60 → 1.10。 */
internal const val SPLASH_BRAND_CORE_START_SCALE = 0.60f
internal const val SPLASH_BRAND_CORE_END_SCALE = 1.10f

/** 品牌字标入场时自下而上位移（dp）与轻微放大。 */
internal const val SPLASH_BRAND_WORDMARK_RISE_DP = 12f
internal const val SPLASH_BRAND_WORDMARK_START_SCALE = 0.96f

/** 全屏开屏退场时推近的最大比例：1.00 → 1.05。 */
internal const val SPLASH_BRAND_EXIT_ZOOM = 0.05f

// 归一化入场进度（0..1）上的关键节点。
private const val DUST_FADE_IN_END = 0.14f
private const val DUST_GATHER_END = 0.52f
private const val DUST_SCATTER_START = 0.55f
private const val DUST_FADE_OUT_START = 0.80f
private const val CORE_RISE_END = 0.42f
private const val CORE_FADE_START = 0.62f
private const val CORE_FADE_END = 0.94f
private const val CORE_SCALE_END = 0.80f
private const val WORDMARK_START = 0.30f
private const val WORDMARK_END = 0.78f

/** 星尘汇聚进度：0（散落四周）→ 1（汇聚到中心），ease-out cubic。 */
internal fun splashDustGather(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    return easeOutCubic((p / DUST_GATHER_END).coerceIn(0f, 1f))
}

/** 星尘散开进度：汇聚完成后（55% 起）轻轻向外散开，ease-in cubic。 */
internal fun splashDustScatter(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    if (p <= DUST_SCATTER_START) return 0f
    return easeInCubic(((p - DUST_SCATTER_START) / (1f - DUST_SCATTER_START)).coerceIn(0f, 1f))
}

/** 星尘整体透明度：前 14% 淡入，80% 之后淡出。 */
internal fun splashDustAlpha(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    val fadeIn = easeOutCubic((p / DUST_FADE_IN_END).coerceIn(0f, 1f))
    val fadeOut = 1f - easeInOutCubic(
        ((p - DUST_FADE_OUT_START) / (1f - DUST_FADE_OUT_START)).coerceIn(0f, 1f)
    )
    return (fadeIn * fadeOut).coerceIn(0f, 1f)
}

/**
 * 星尘半径系数：汇聚时从 1.00 收缩到 0.08，散开阶段再向外扩散最多 0.16 × weight。
 * 只做纯算术，不分配对象。
 */
internal fun splashDustRadiusScale(gather: Float, scatter: Float, weight: Float): Float {
    val g = gather.coerceIn(0f, 1f)
    val s = scatter.coerceIn(0f, 1f)
    val w = weight.coerceIn(0f, 1f)
    return ((1f - g * 0.92f) + s * 0.16f * w).coerceAtLeast(0f)
}

/** 星尘闪烁系数：0.10..1.00 之间正弦起伏（随入场进度与每颗粒子的权重/相位变化）。 */
internal fun splashDustTwinkle(progress: Float, weight: Float, phase: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    val w = weight.coerceIn(0f, 1f)
    return (0.55f + 0.45f * sin(p * 40f * w + phase)).coerceIn(0.1f, 1f)
}

/** 中心微光透明度：42% 前柔和亮起，62% 后到 94% 缓慢淡出。 */
internal fun splashBrandCoreAlpha(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    val rise = easeOutCubic((p / CORE_RISE_END).coerceIn(0f, 1f))
    val fall = 1f - easeInOutCubic(
        ((p - CORE_FADE_START) / (CORE_FADE_END - CORE_FADE_START)).coerceIn(0f, 1f)
    )
    return (rise * fall).coerceIn(0f, 1f)
}

/** 中心微光缩放：0.60 → 1.10（ease-out cubic）。 */
internal fun splashBrandCoreScale(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    val t = easeOutCubic((p / CORE_SCALE_END).coerceIn(0f, 1f))
    return SPLASH_BRAND_CORE_START_SCALE +
        (SPLASH_BRAND_CORE_END_SCALE - SPLASH_BRAND_CORE_START_SCALE) * t
}

/** 停留阶段微光的呼吸波形：0 → 1 → 0（单次正弦，无分配）。 */
internal fun splashBrandBreathWave(dwellProgress: Float): Float {
    val d = dwellProgress.coerceIn(0f, 1f)
    return sin(Math.PI.toFloat() * d).coerceIn(0f, 1f)
}

/** 品牌字标透明度：30% 起淡入，78% 处完全显现。 */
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

/** 品牌字标缩放：0.96 → 1.00（ease-out cubic）。 */
internal fun splashBrandWordmarkScale(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    val t = easeOutCubic(((p - WORDMARK_START) / (WORDMARK_END - WORDMARK_START)).coerceIn(0f, 1f))
    return SPLASH_BRAND_WORDMARK_START_SCALE + (1f - SPLASH_BRAND_WORDMARK_START_SCALE) * t
}

/** 全屏开屏退场透明度：1 → 0（缓入缓出，起收都柔和）。 */
internal fun splashBrandExitAlpha(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    return (1f - easeInOutCubic(p)).coerceIn(0f, 1f)
}

/** 全屏开屏退场缩放：1.00 → 1.05，缓入缓出轻推，不抢节奏。 */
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
