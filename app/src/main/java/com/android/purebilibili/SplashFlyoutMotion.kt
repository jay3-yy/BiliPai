package com.android.purebilibili

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 冷启动开屏动画：「音浪跳字 · 幕布上移」(Wave Wordmark Splash)。
 *
 * 纯黑全屏（浅色模式为纯白），不含任何 App 图标，用字标与音浪完成一次完整开屏：
 * 1. 系统开屏窗口只做一次极短的整窗淡出（仅 View.alpha），与 Compose 全屏开屏同底色交叉溶解；
 * 2. Compose 全屏开屏层接管：小写粗圆体 "bilipai"（bili 白、pai 品牌粉）逐字波浪跳起，
 *    下方五根粉白音浪条随之淡入并持续律动；
 * 3. 停留 200ms 让字标落稳，幕布底边亮起一条品牌粉圆角把手；
 * 4. 幕布（整层）以缓入缓出曲线上移露出首页，同时首页在幕布下方从 1.04 倍、下移 12dp 轻轻落稳；
 * 5. 入场后等待首页首屏数据落稳（最长 1.6 秒兜底）再退场，全程约 1.7 秒起，首页完全落稳后整层从组合中移除，稳态零开销。
 *
 * 性能约束：字母与音浪只改 graphicsLayer 的 alpha / translationY / scaleY，
 * 整层只改 translationY（RenderNode 属性），无渐变重绘、无 RenderEffect 实时模糊、无 3D 或额外图层，
 * 帧回调内不分配对象。
 */

/** 系统开屏窗口淡出时长（与 Compose 全屏开屏交叉溶解）。 */
internal fun splashSystemFadeDurationMs(): Long = 180L

/** 全屏开屏入场（字母波浪跳起 + 音浪律动）时长。 */
internal fun splashBrandIntroDurationMs(): Long = 800L

/** 入场完成后到开始退场的停留，让字标落稳。 */
internal fun splashBrandDwellDurationMs(): Long = 320L

/** 全屏开屏退场（幕布上移）时长：缓入缓出。 */
internal fun splashBrandExitDurationMs(): Long = 560L

internal fun splashExitDurationMs(): Long = splashSystemFadeDurationMs()

/** 首页入场（1.04 → 1.00 落稳 + 上移 12dp → 0）时长；与幕布上移同时开始、重叠进行。 */
internal fun splashContentRevealDurationMs(): Long = 600L

/** 等待系统开屏开始退场的兜底超时。 */
internal fun splashExitWaitTimeoutMs(): Long = splashExitDurationMs() + 500L

/** 首页内容入场等待总超时（含全屏开屏完整播放时长）。 */
internal fun splashContentRevealWaitTimeoutMs(): Long =
    splashExitWaitTimeoutMs() + splashHomeReadyTimeoutMs() +
        splashBrandIntroDurationMs() + splashBrandDwellDurationMs() + splashBrandExitDurationMs()

/** 首页入场缩放起始值：1.04 → 1.00（幕布下方同步落稳）。 */
internal const val SPLASH_CONTENT_REVEAL_START_SCALE = 1.04f

/** 首页入场起始下移（dp）：12 → 0。 */
internal const val SPLASH_CONTENT_REVEAL_RISE_DP = 12f

/** 自定义开屏壁纸淡出时轻微推近的最大比例：1.00 → 1.06。 */
internal const val SPLASH_OVERLAY_FADE_ZOOM = 0.06f

/** 音浪跳字：7 个小写字母 "bilipai"，后 3 个（pai）用品牌粉。 */
internal const val SPLASH_WAVE_LETTER_COUNT = 7
internal const val SPLASH_WAVE_TEXT = "bilipai"
internal const val SPLASH_WAVE_PINK_START_INDEX = 4

/** 字母波浪节奏：每 52ms 依次起跳，单个字母动画 430ms。 */
internal const val SPLASH_WAVE_LETTER_STAGGER_MS = 52f
internal const val SPLASH_WAVE_LETTER_DURATION_MS = 430f

/** 字母波浪位移（dp）：起跳前在下方 20dp，弹到上方 -15dp，回落到 +3dp 过冲，最后落稳到 0。 */
internal const val SPLASH_WAVE_LETTER_DROP_DP = 20f
internal const val SPLASH_WAVE_LETTER_RISE_DP = -15f
internal const val SPLASH_WAVE_LETTER_OVERSHOOT_DP = 3f

/** 音浪条：5 根，粉白交替（索引 1、3 为白）。 */
internal const val SPLASH_EQUALIZER_BAR_COUNT = 5

/** 字标顶部纵向位置（相对屏幕高度），与预览一致：44%。 */
internal const val SPLASH_WORDMARK_TOP_RATIO = 0.44f

/** 幕布上移距离：整屏高度 + 2%，保证完全移出画面。 */
internal const val SPLASH_CURTAIN_LIFT_FRACTION = 1.02f

/** 底部品牌粉圆角把手宽度（dp）。 */
internal const val SPLASH_CURTAIN_HANDLE_WIDTH_DP = 88
internal const val SPLASH_CURTAIN_HANDLE_HEIGHT_DP = 5

private val SPLASH_EQUALIZER_PERIODS_MS = floatArrayOf(720f, 580f, 820f, 640f, 760f)
private val SPLASH_EQUALIZER_PHASES = floatArrayOf(0f, 1.7f, 3.1f, 0.9f, 4.4f)

private const val WAVE_RISE_END = 0.42f
private const val WAVE_FALL_END = 0.72f
private const val LETTER_FADE_IN_END = 0.16f

/** 某个字母当前的局部进度（0..1）：随入场进度依次延迟 52ms 起跳，单字母持续 430ms。 */
internal fun splashWaveLetterProgress(progress: Float, index: Int): Float {
    val elapsedMs = progress.coerceIn(0f, 1f) * splashBrandIntroDurationMs().toFloat()
    return ((elapsedMs - index * SPLASH_WAVE_LETTER_STAGGER_MS) / SPLASH_WAVE_LETTER_DURATION_MS)
        .coerceIn(0f, 1f)
}

/** 字母透明度：局部进度前 16% 淡入。 */
internal fun splashWaveLetterOpacity(letterProgress: Float): Float =
    (letterProgress.coerceIn(0f, 1f) / LETTER_FADE_IN_END).coerceIn(0f, 1f)

/**
 * 字母纵向位移（dp）：20 → -15（弹起）→ +3（回落过冲）→ 0（落稳）。
 * 只做纯算术，不分配对象。
 */
internal fun splashWaveLetterOffsetDp(letterProgress: Float): Float {
    val p = letterProgress.coerceIn(0f, 1f)
    return when {
        p < WAVE_RISE_END ->
            SPLASH_WAVE_LETTER_DROP_DP +
                (SPLASH_WAVE_LETTER_RISE_DP - SPLASH_WAVE_LETTER_DROP_DP) *
                easeOutCubic(p / WAVE_RISE_END)
        p < WAVE_FALL_END ->
            SPLASH_WAVE_LETTER_RISE_DP +
                (SPLASH_WAVE_LETTER_OVERSHOOT_DP - SPLASH_WAVE_LETTER_RISE_DP) *
                easeInOutCubic((p - WAVE_RISE_END) / (WAVE_FALL_END - WAVE_RISE_END))
        else ->
            SPLASH_WAVE_LETTER_OVERSHOOT_DP +
                (0f - SPLASH_WAVE_LETTER_OVERSHOOT_DP) *
                easeInOutCubic((p - WAVE_FALL_END) / (1f - WAVE_FALL_END))
    }
}

/** 入场已进行的毫秒数（用于音浪与把手的时间轴）。 */
internal fun splashWaveElapsedMs(progress: Float): Float =
    progress.coerceIn(0f, 1f) * splashBrandIntroDurationMs().toFloat()

/** 音浪条整体透明度：120ms 后开始淡入，320ms 完全显现。 */
internal fun splashEqualizerAlpha(progress: Float): Float {
    val elapsedMs = splashWaveElapsedMs(progress)
    return easeOutCubic(((elapsedMs - 120f) / 200f).coerceIn(0f, 1f))
}

/** 单根音浪条缩放（0.30..1.00）：按各自周期与相位做正弦律动，帧内零分配。 */
internal fun splashEqualizerBarScale(progress: Float, barIndex: Int): Float =
    splashEqualizerBarScaleAt(splashWaveElapsedMs(progress), barIndex)

/** 单根音浪条在指定时间轴毫秒处的缩放（0.30..1.00）：入场、停留、退场期间都可持续律动。 */
internal fun splashEqualizerBarScaleAt(elapsedMs: Float, barIndex: Int): Float {
    val safeIndex = barIndex.coerceIn(0, SPLASH_EQUALIZER_BAR_COUNT - 1)
    val period = SPLASH_EQUALIZER_PERIODS_MS[safeIndex]
    val phase = SPLASH_EQUALIZER_PHASES[safeIndex]
    val angle = (2.0 * Math.PI * (elapsedMs / period) + phase).toFloat()
    val wave = 0.5f + 0.5f * sin(angle)
    return 0.30f + 0.70f * wave
}

/** 幕布底部品牌粉把手的透明度：260ms 后淡入到 0.9，幕布上移时随整层一起离开。 */
internal fun splashCurtainHandleAlpha(progress: Float): Float {
    val elapsedMs = splashWaveElapsedMs(progress)
    return ((elapsedMs - 260f) / 200f).coerceIn(0f, 1f) * 0.9f
}

/** 幕布上移进度（0..1）：cubic-bezier(0.65, 0, 0.35, 1)，慢起慢收。 */
internal fun splashCurtainLiftFraction(progress: Float): Float =
    cubicBezierEase(0.65f, 0f, 0.35f, 1f, progress.coerceIn(0f, 1f))

/** 首页入场透明度：首页在幕布下方始终不透明，由幕布上移负责露出。 */
internal fun splashContentRevealAlpha(@Suppress("UNUSED_PARAMETER") progress: Float): Float = 1f

/** 首页入场缩放：1.04 → 1.00（ease-out cubic）。 */
internal fun splashContentRevealScale(progress: Float): Float {
    val t = easeOutCubic(progress.coerceIn(0f, 1f))
    return SPLASH_CONTENT_REVEAL_START_SCALE +
        (1f - SPLASH_CONTENT_REVEAL_START_SCALE) * t
}

/** 首页入场下移：12dp → 0（ease-out cubic），与幕布上移重叠落稳。 */
internal fun splashContentRevealTranslationDp(progress: Float): Float =
    (1f - easeOutCubic(progress.coerceIn(0f, 1f))) * SPLASH_CONTENT_REVEAL_RISE_DP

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

private fun cubicBezierEase(x1: Float, y1: Float, x2: Float, y2: Float, x: Float): Float {
    val cx = 3f * x1
    val bx = 3f * (x2 - x1) - cx
    val ax = 1f - cx - bx
    val cy = 3f * y1
    val by = 3f * (y2 - y1) - cy
    val ay = 1f - cy - by
    fun sampleX(t: Float): Float = ((ax * t + bx) * t + cx) * t
    fun sampleY(t: Float): Float = ((ay * t + by) * t + cy) * t
    fun sampleDX(t: Float): Float = (3f * ax * t + 2f * bx) * t + cx
    var t = x
    repeat(6) {
        val dx = sampleDX(t)
        if (abs(dx) < 1e-5f) return@repeat
        t -= (sampleX(t) - x) / dx
        t = t.coerceIn(0f, 1f)
    }
    return sampleY(t)
}

private fun easeOutCubic(value: Float): Float {
    val t = value.coerceIn(0f, 1f)
    val inv = 1f - t
    return 1f - inv * inv * inv
}

private fun easeInOutCubic(value: Float): Float {
    val t = value.coerceIn(0f, 1f)
    if (t < 0.5f) return 4f * t * t * t
    val inv = -2f * t + 2f
    return 1f - (inv * inv * inv) / 2f
}
