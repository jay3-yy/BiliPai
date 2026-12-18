package com.android.purebilibili.feature.video.ui.overlay

data class VideoPlayerOverlayVisualPolicy(
    val topScrimHeightDp: Int,
    val bottomScrimHeightDp: Int,
    val lockButtonEndPaddingDp: Int,
    val lockButtonSizeDp: Int,
    val lockButtonCornerRadiusDp: Int,
    val lockIconSizeDp: Int,
    val statsTopPaddingDp: Int,
    val statsEndPaddingDp: Int,
    val statsHorizontalPaddingDp: Int,
    val statsVerticalPaddingDp: Int,
    val statsCornerRadiusDp: Int,
    val statsFontSp: Int,
    val qualitySwitchCornerRadiusDp: Int,
    val qualitySwitchOuterPaddingDp: Int,
    val qualitySwitchContentHorizontalPaddingDp: Int,
    val qualitySwitchContentVerticalPaddingDp: Int,
    val qualitySwitchContentSpacingDp: Int,
    val qualitySwitchMessageFontSp: Int,
    val interactionIconSizeDp: Int,
    val interactionLabelFontSp: Int,
    val interactionLabelTopSpacingDp: Int,
    val tripleActionSpacingDp: Int,
    val tripleRingExtraSizeDp: Int
)

fun resolveVideoPlayerOverlayVisualPolicy(
    widthDp: Int,
    compact: Boolean = false
): VideoPlayerOverlayVisualPolicy {
    if (widthDp >= 1600) {
        return VideoPlayerOverlayVisualPolicy(
            topScrimHeightDp = if (compact) 150 else 200,
            bottomScrimHeightDp = if (compact) 210 else 280,
            lockButtonEndPaddingDp = 40,
            lockButtonSizeDp = 64,
            lockButtonCornerRadiusDp = 16,
            lockIconSizeDp = 30,
            statsTopPaddingDp = 104,
            statsEndPaddingDp = 36,
            statsHorizontalPaddingDp = 12,
            statsVerticalPaddingDp = 6,
            statsCornerRadiusDp = 6,
            statsFontSp = 14,
            qualitySwitchCornerRadiusDp = 16,
            qualitySwitchOuterPaddingDp = 32,
            qualitySwitchContentHorizontalPaddingDp = 32,
            qualitySwitchContentVerticalPaddingDp = 20,
            qualitySwitchContentSpacingDp = 16,
            qualitySwitchMessageFontSp = 16,
            interactionIconSizeDp = 28,
            interactionLabelFontSp = 12,
            interactionLabelTopSpacingDp = 6,
            tripleActionSpacingDp = 20,
            tripleRingExtraSizeDp = 16
        )
    }

    if (widthDp >= 840) {
        return VideoPlayerOverlayVisualPolicy(
            topScrimHeightDp = if (compact) 126 else 168,
            bottomScrimHeightDp = if (compact) 180 else 240,
            lockButtonEndPaddingDp = 30,
            lockButtonSizeDp = 56,
            lockButtonCornerRadiusDp = 14,
            lockIconSizeDp = 26,
            statsTopPaddingDp = 92,
            statsEndPaddingDp = 28,
            statsHorizontalPaddingDp = 10,
            statsVerticalPaddingDp = 5,
            statsCornerRadiusDp = 5,
            statsFontSp = 13,
            qualitySwitchCornerRadiusDp = 14,
            qualitySwitchOuterPaddingDp = 28,
            qualitySwitchContentHorizontalPaddingDp = 28,
            qualitySwitchContentVerticalPaddingDp = 18,
            qualitySwitchContentSpacingDp = 14,
            qualitySwitchMessageFontSp = 15,
            interactionIconSizeDp = 26,
            interactionLabelFontSp = 11,
            interactionLabelTopSpacingDp = 5,
            tripleActionSpacingDp = 18,
            tripleRingExtraSizeDp = 14
        )
    }

    if (widthDp >= 600) {
        return VideoPlayerOverlayVisualPolicy(
            topScrimHeightDp = if (compact) 114 else 152,
            bottomScrimHeightDp = if (compact) 165 else 220,
            lockButtonEndPaddingDp = 26,
            lockButtonSizeDp = 52,
            lockButtonCornerRadiusDp = 13,
            lockIconSizeDp = 25,
            statsTopPaddingDp = 86,
            statsEndPaddingDp = 26,
            statsHorizontalPaddingDp = 9,
            statsVerticalPaddingDp = 4,
            statsCornerRadiusDp = 4,
            statsFontSp = 12,
            qualitySwitchCornerRadiusDp = 13,
            qualitySwitchOuterPaddingDp = 26,
            qualitySwitchContentHorizontalPaddingDp = 26,
            qualitySwitchContentVerticalPaddingDp = 17,
            qualitySwitchContentSpacingDp = 13,
            qualitySwitchMessageFontSp = 14,
            interactionIconSizeDp = 25,
            interactionLabelFontSp = 10,
            interactionLabelTopSpacingDp = 4,
            tripleActionSpacingDp = 17,
            tripleRingExtraSizeDp = 13
        )
    }

    return VideoPlayerOverlayVisualPolicy(
        topScrimHeightDp = if (compact) 105 else 140,
        bottomScrimHeightDp = if (compact) 150 else 200,
        lockButtonEndPaddingDp = 24,
        lockButtonSizeDp = 48,
        lockButtonCornerRadiusDp = 12,
        lockIconSizeDp = 24,
        statsTopPaddingDp = 80,
        statsEndPaddingDp = 24,
        statsHorizontalPaddingDp = 8,
        statsVerticalPaddingDp = 4,
        statsCornerRadiusDp = 4,
        statsFontSp = 12,
        qualitySwitchCornerRadiusDp = 12,
        qualitySwitchOuterPaddingDp = 24,
        qualitySwitchContentHorizontalPaddingDp = 24,
        qualitySwitchContentVerticalPaddingDp = 16,
        qualitySwitchContentSpacingDp = 12,
        qualitySwitchMessageFontSp = 14,
        interactionIconSizeDp = 24,
        interactionLabelFontSp = 10,
        interactionLabelTopSpacingDp = 4,
        tripleActionSpacingDp = 16,
        tripleRingExtraSizeDp = 12
    )
}

internal const val PORTRAIT_FULLSCREEN_CHROME_MIN_HEIGHT_DP = 600

internal data class VideoPlayerOverlayChromeMode(
    val simplifiedPortraitChrome: Boolean,
    val portraitFullscreenChrome: Boolean,
)

/**
 * 决定播放器控制层是否采用精简竖屏布局与竖屏全屏专属信息/互动层。
 *
 * 在系统自由小窗、分屏或较矮视口中进入全屏时，系统可能维持竖向窗口尺寸（宽 < 高）。
 * 此时保留 [simplifiedPortraitChrome] 以避免顶/底栏按钮拥挤，但不启用
 * [portraitFullscreenChrome]（右侧竖屏互动栏、底部简介区与竖屏专用底栏），
 * 防止遮挡居中视频画面、裁切画质按钮或隐藏退出全屏按钮。
 */
internal fun resolveVideoPlayerOverlayChromeMode(
    isFullscreen: Boolean,
    viewportIsLandscape: Boolean,
    configurationIsPortrait: Boolean,
    isInMultiWindowOrFloatingMode: Boolean,
    viewportHeightDp: Int,
    singleVideoFullscreen: Boolean = false,
): VideoPlayerOverlayChromeMode {
    val simplifiedPortraitChrome = if (isFullscreen) {
        !viewportIsLandscape && !singleVideoFullscreen
    } else {
        configurationIsPortrait
    }
    val portraitFullscreenChrome = isFullscreen &&
        simplifiedPortraitChrome &&
        !isInMultiWindowOrFloatingMode &&
        viewportHeightDp >= PORTRAIT_FULLSCREEN_CHROME_MIN_HEIGHT_DP
    return VideoPlayerOverlayChromeMode(
        simplifiedPortraitChrome = simplifiedPortraitChrome,
        portraitFullscreenChrome = portraitFullscreenChrome,
    )
}

internal fun shouldShowBottomFullscreenToggle(
    isFullscreen: Boolean,
    viewportIsLandscape: Boolean,
    portraitFullscreenChrome: Boolean,
): Boolean = !isFullscreen || viewportIsLandscape || !portraitFullscreenChrome
