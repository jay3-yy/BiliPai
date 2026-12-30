package com.android.purebilibili.feature.video.ui.components

internal const val DANMAKU_SEND_VIP_GRADUAL_COLOR = -1
internal const val DANMAKU_VIP_GRADUAL_START_COLOR: Long = 0xFFF2509EL
internal const val DANMAKU_VIP_GRADUAL_END_COLOR: Long = 0xFF308BCDL

internal fun resolveEffectiveDanmakuSendColor(
    requestedColor: Int,
    vipColorAvailable: Boolean,
): Int = if (requestedColor == DANMAKU_SEND_VIP_GRADUAL_COLOR && !vipColorAvailable) {
    0xFFFFFF
} else {
    requestedColor
}

internal data class DanmakuSendOption<T>(
    val value: T,
    val label: String
)

internal fun shouldUseInlineDanmakuComposer(isFullscreenMode: Boolean): Boolean = isFullscreenMode

/**
 * Stretching control-bar send field. Short-wide cover screens (Pura X Max outer
 * 1848×1264 ≈ 616dp landscape) already enable 分集 at 600dp, so a 480dp gate left
 * only a sliver for `weight(1f)` — a vertical capsule. Require enough width that
 * the pill stays clearly horizontal.
 */
internal const val DANMAKU_CONTROL_BAR_INLINE_INPUT_MIN_WIDTH_DP = 720

/** Measured slot must be at least this wide or the capsule reads as a vertical bar. */
internal const val DANMAKU_CONTROL_BAR_INPUT_CAPSULE_MIN_WIDTH_DP = 96

internal const val DANMAKU_CONTROL_BAR_COMPACT_SEND_MAX_WIDTH_DP = 480

internal fun shouldShowDanmakuInputInControlBar(
    isFullscreen: Boolean,
    widthDp: Int
): Boolean = isFullscreen && widthDp >= DANMAKU_CONTROL_BAR_INLINE_INPUT_MIN_WIDTH_DP

internal fun shouldDrawDanmakuInputCapsule(availableWidthDp: Int): Boolean =
    availableWidthDp >= DANMAKU_CONTROL_BAR_INPUT_CAPSULE_MIN_WIDTH_DP

internal fun shouldShowCompactDanmakuSendAction(
    isFullscreen: Boolean,
    widthDp: Int
): Boolean {
    // Narrow fullscreen keeps a compact send chip; tablet inline cinema
    // only exposes it when there is plenty of room (≥720dp).
    // Tablet split-screen (typically 500-650dp) already has a "发弹幕" button
    // in the UP info section below the player, so keep the player control bar clean.
    return (isFullscreen && widthDp < DANMAKU_CONTROL_BAR_COMPACT_SEND_MAX_WIDTH_DP) ||
        (!isFullscreen && widthDp >= 720)
}

internal fun shouldShowDanmakuSendInMoreActions(
    isFullscreen: Boolean,
    showInlineDanmakuInput: Boolean
): Boolean = isFullscreen && !showInlineDanmakuInput

internal fun resolveDanmakuInputPlaceholder(
    isLoggedIn: Boolean,
    context: android.content.Context? = null,
): String {
    return if (isLoggedIn) {
        context?.getString(com.android.purebilibili.R.string.w9v_danmaku_placeholder) ?: "发个友善的弹幕见证当下"
    } else {
        context?.getString(com.android.purebilibili.R.string.w9v_danmaku_login_placeholder) ?: "登录后发送弹幕"
    }
}

internal fun resolveDanmakuComposerLoginBlockedMessage(
    context: android.content.Context? = null,
): String = context?.getString(com.android.purebilibili.R.string.w9v_danmaku_login_blocked) ?: "请先登录后再发送弹幕"

internal fun danmakuSendColorOptions(
    context: android.content.Context? = null,
): List<DanmakuSendOption<Int>> = listOf(
    DanmakuSendOption(0xFFFFFF, context?.getString(com.android.purebilibili.R.string.w9v_color_white) ?: "白色"),
    DanmakuSendOption(0xFE0302, context?.getString(com.android.purebilibili.R.string.w9v_color_red) ?: "红色"),
    DanmakuSendOption(0xFF7204, context?.getString(com.android.purebilibili.R.string.w9v_color_orange) ?: "橙色"),
    DanmakuSendOption(0xFFAA02, context?.getString(com.android.purebilibili.R.string.w9v_color_gold) ?: "金色"),
    DanmakuSendOption(0xFFD302, context?.getString(com.android.purebilibili.R.string.w9v_color_yellow) ?: "黄色"),
    DanmakuSendOption(0xFFFF00, context?.getString(com.android.purebilibili.R.string.w9v_color_bright_yellow) ?: "亮黄"),
    DanmakuSendOption(0xA0EE00, context?.getString(com.android.purebilibili.R.string.w9v_color_yellow_green) ?: "黄绿"),
    DanmakuSendOption(0x00CD00, context?.getString(com.android.purebilibili.R.string.w9v_color_green) ?: "绿色"),
    DanmakuSendOption(0x019899, context?.getString(com.android.purebilibili.R.string.w9v_color_cyan) ?: "青色"),
    DanmakuSendOption(0x4266BE, context?.getString(com.android.purebilibili.R.string.w9v_color_blue) ?: "蓝色"),
    DanmakuSendOption(0x89D5FF, context?.getString(com.android.purebilibili.R.string.w9v_color_sky_blue) ?: "天蓝"),
    DanmakuSendOption(0xCC0273, context?.getString(com.android.purebilibili.R.string.w9v_color_purple) ?: "紫色"),
    DanmakuSendOption(0x222222, context?.getString(com.android.purebilibili.R.string.w9v_color_black) ?: "黑色"),
    DanmakuSendOption(0x9B9B9B, context?.getString(com.android.purebilibili.R.string.w9v_color_gray) ?: "灰色")
)

internal fun danmakuSendModeOptions(
    context: android.content.Context? = null,
): List<DanmakuSendOption<Int>> = listOf(
    DanmakuSendOption(1, context?.getString(com.android.purebilibili.R.string.w9v_danmaku_mode_scroll) ?: "滚动"),
    DanmakuSendOption(5, context?.getString(com.android.purebilibili.R.string.w9v_danmaku_mode_top) ?: "顶部"),
    DanmakuSendOption(4, context?.getString(com.android.purebilibili.R.string.w9v_danmaku_mode_bottom) ?: "底部")
)

internal fun danmakuSendFontSizeOptions(
    context: android.content.Context? = null,
): List<DanmakuSendOption<Int>> = listOf(
    DanmakuSendOption(18, context?.getString(com.android.purebilibili.R.string.w9v_danmaku_size_small) ?: "小"),
    DanmakuSendOption(25, context?.getString(com.android.purebilibili.R.string.w9v_danmaku_size_standard) ?: "标准")
)