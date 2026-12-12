package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.store.AppOrientationPolicy
import com.android.purebilibili.core.store.FullscreenAspectRatio
import com.android.purebilibili.core.store.FullscreenMode
import com.android.purebilibili.core.store.player.DEFAULT_AUDIO_QUALITY_FOLLOW_LAST
import com.android.purebilibili.core.store.HomeFeedCardWidthPreset
import com.android.purebilibili.core.store.PortraitPlayerCollapseMode
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.TabletCommentPanelWidthPreset
import com.android.purebilibili.core.store.TabletSecondaryDefaultTab
import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.core.ui.components.AppTagChipSize
import com.android.purebilibili.core.util.AppDisplayContext
import com.android.purebilibili.core.util.AppFoldPosture
import com.android.purebilibili.core.util.resolveEffectiveAutoRotateSensorEnabled
import com.android.purebilibili.core.util.resolveEffectiveHorizontalAdaptationEnabled
import com.android.purebilibili.core.util.shouldUsePhonePlayerOrientation
import com.android.purebilibili.feature.screenshot.AppScreenshotCaptureMode
import com.android.purebilibili.feature.screenshot.AppScreenshotGestureMode
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

internal fun <T> resolveSelectionIndex(
    options: List<AppSegmentOption<T>>,
    selectedValue: T
): Int {
    if (options.isEmpty()) return 0
    val index = options.indexOfFirst { it.value == selectedValue }
    return if (index >= 0) index else 0
}

internal fun <T> resolveSelectionLabel(
    options: List<AppSegmentOption<T>>,
    selectedValue: T,
    fallbackLabel: String
): String {
    return options.find { it.value == selectedValue }?.label ?: fallbackLabel
}

internal fun resolveEffectiveMobileQuality(
    rawMobileQuality: Int,
    isDataSaverActive: Boolean,
    maxQualityWhenSaverActive: Int = 32
): Int {
    if (!isDataSaverActive) return rawMobileQuality
    return rawMobileQuality.coerceAtMost(maxQualityWhenSaverActive)
}

internal fun resolveSegmentedSwipeTargetIndex(
    currentIndex: Int,
    totalDragPx: Float,
    optionCount: Int,
    thresholdPx: Float = 30f
): Int {
    if (optionCount <= 0) return 0
    val boundedCurrent = currentIndex.coerceIn(0, optionCount - 1)
    return when {
        totalDragPx >= thresholdPx -> (boundedCurrent + 1).coerceAtMost(optionCount - 1)
        totalDragPx <= -thresholdPx -> (boundedCurrent - 1).coerceAtLeast(0)
        else -> boundedCurrent
    }
}

internal fun resolveDefaultPlaybackQualityOptions(): List<AppSegmentOption<Int>> {
    return listOf(
        AppSegmentOption(126, localizedString(R.string.w15_q_dv, "杜比视界")),
        AppSegmentOption(125, "HDR"),
        AppSegmentOption(120, "4K"),
        AppSegmentOption(116, "1080P60"),
        AppSegmentOption(112, "1080P+"),
        AppSegmentOption(80, "1080P"),
        AppSegmentOption(64, "720P"),
        AppSegmentOption(32, "480P"),
        AppSegmentOption(16, "360P")
    )
}

internal fun resolveDefaultAudioQualityOptions(
    storedPreference: Int = DEFAULT_AUDIO_QUALITY_FOLLOW_LAST
): List<AppSegmentOption<Int>> {
    val options = listOf(
        AppSegmentOption(DEFAULT_AUDIO_QUALITY_FOLLOW_LAST, localizedString(R.string.pb_follow_last, "跟随上次")),
        AppSegmentOption(30251, localizedString(R.string.w10b_audio_hires, "Hi-Res 无损")),
        AppSegmentOption(30250, localizedString(R.string.w10b_audio_atmos, "杜比全景声")),
        AppSegmentOption(-1, "AAC")
    )
    if (storedPreference <= 0 || options.any { it.value == storedPreference }) return options
    val label = when (storedPreference) {
        30216 -> "64K"
        30232 -> "132K"
        30280 -> "192K"
        30255 -> localizedString(R.string.w16a_pb_dolby_atmos, "杜比全景声 · 30255")
        else -> storedPreference.toString()
    }
    return options + AppSegmentOption(storedPreference, label)
}

internal fun normalizeDefaultAudioQualityOption(value: Int): Int {
    return if (value == DEFAULT_AUDIO_QUALITY_FOLLOW_LAST || value == -1 || value > 0) {
        value
    } else {
        -1
    }
}

internal fun resolveDefaultQualitySubtitle(
    rawQuality: Int,
    fallbackSubtitle: String,
    isLoggedIn: Boolean,
    isVip: Boolean
): String {
    return when {
        !isVip && isLoggedIn && rawQuality > 80 -> localizedString(R.string.w16a_pb_non_vip_1080p, "非大会员将自动以 1080P 起播")
        !isLoggedIn && rawQuality > 64 -> localizedString(R.string.w16a_pb_guest_720p, "未登录时将自动以 720P 起播")
        else -> fallbackSubtitle
    }
}

internal fun resolveFeedApiSegmentOptions(
    entries: List<SettingsManager.FeedApiType> = SettingsManager.FeedApiType.entries
): List<AppSegmentOption<SettingsManager.FeedApiType>> {
    return entries.map { type ->
        AppSegmentOption(
            value = type,
            label = type.label
        )
    }
}

internal fun resolveFullscreenModeSegmentOptions(): List<AppSegmentOption<FullscreenMode>> {
    return listOf(
        AppSegmentOption(FullscreenMode.AUTO, localizedString(R.string.w12_auto, "自动")),
        AppSegmentOption(FullscreenMode.NONE, localizedString(R.string.pb_opt_fs_none, "不改")),
        AppSegmentOption(FullscreenMode.VERTICAL, localizedString(R.string.w10v_portrait, "竖屏")),
        AppSegmentOption(FullscreenMode.HORIZONTAL, localizedString(R.string.w10v_landscape, "横屏"))
    )
}

internal fun resolveFullscreenAspectRatioSegmentOptions(): List<AppSegmentOption<FullscreenAspectRatio>> {
    return listOf(
        AppSegmentOption(FullscreenAspectRatio.FIT, localizedString(R.string.w9v_aspect_fit, "适应")),
        AppSegmentOption(FullscreenAspectRatio.FILL, localizedString(R.string.w9v_aspect_fill, "填充")),
        AppSegmentOption(FullscreenAspectRatio.RATIO_16_9, "16:9"),
        AppSegmentOption(FullscreenAspectRatio.RATIO_4_3, "4:3"),
        AppSegmentOption(FullscreenAspectRatio.STRETCH, localizedString(R.string.w10v_aspect_stretch, "拉伸"))
    )
}

internal fun resolvePortraitPlayerCollapseModeSegmentOptions(): List<AppSegmentOption<PortraitPlayerCollapseMode>> {
    return listOf(
        AppSegmentOption(PortraitPlayerCollapseMode.OFF, localizedString(R.string.w15_off, "关闭")),
        AppSegmentOption(PortraitPlayerCollapseMode.INTRO_ONLY, localizedString(R.string.w10v_portrait, "竖屏")),
        AppSegmentOption(PortraitPlayerCollapseMode.COMMENT_ONLY, localizedString(R.string.w10v_landscape, "横屏")),
        AppSegmentOption(PortraitPlayerCollapseMode.BOTH, localizedString(R.string.w12_all, "全部")),
        AppSegmentOption(PortraitPlayerCollapseMode.PAUSED_ONLY, localizedString(R.string.pb_opt_collapse_paused, "暂停时"))
    )
}

internal fun resolveHomeFeedCardWidthPresetSegmentOptions(): List<AppSegmentOption<HomeFeedCardWidthPreset>> {
    return listOf(
        AppSegmentOption(HomeFeedCardWidthPreset.AUTO, localizedString(R.string.w12_auto, "自动")),
        AppSegmentOption(HomeFeedCardWidthPreset.COMPACT, localizedString(R.string.pb_opt_tag_compact, "紧凑")),
        AppSegmentOption(HomeFeedCardWidthPreset.BALANCED, localizedString(R.string.home_settings_card_width_balanced, "均衡")),
        AppSegmentOption(HomeFeedCardWidthPreset.WIDE, localizedString(R.string.pb_opt_width_wide, "宽")),
        AppSegmentOption(HomeFeedCardWidthPreset.ULTRA_WIDE, localizedString(R.string.pb_opt_width_ultra_wide, "超宽"))
    )
}

internal fun resolveTabletCommentPanelWidthSegmentOptions(): List<AppSegmentOption<TabletCommentPanelWidthPreset>> {
    return listOf(
        AppSegmentOption(TabletCommentPanelWidthPreset.COMPACT, localizedString(R.string.pb_opt_width_compact, "窄")),
        AppSegmentOption(TabletCommentPanelWidthPreset.STANDARD, localizedString(R.string.w15_tw_curve_std, "标准")),
        AppSegmentOption(TabletCommentPanelWidthPreset.WIDE, localizedString(R.string.pb_opt_width_wide, "宽")),
        AppSegmentOption(TabletCommentPanelWidthPreset.ULTRA_WIDE, localizedString(R.string.pb_opt_width_ultra_wide, "超宽"))
    )
}

internal fun resolveVideoTagSizeSegmentOptions(): List<AppSegmentOption<AppTagChipSize>> {
    return listOf(
        AppSegmentOption(AppTagChipSize.STANDARD, localizedString(R.string.w15_tw_curve_std, "标准")),
        AppSegmentOption(AppTagChipSize.COMPACT, localizedString(R.string.pb_opt_tag_compact, "紧凑")),
        AppSegmentOption(AppTagChipSize.SMALL, localizedString(R.string.pb_opt_tag_small, "更小"))
    )
}

internal fun resolveTabletSecondaryDefaultTabOptions(): List<AppSegmentOption<TabletSecondaryDefaultTab>> =
    listOf(
        AppSegmentOption(TabletSecondaryDefaultTab.RELATED, localizedString(R.string.bottom_nav_home, "推荐")),
        AppSegmentOption(TabletSecondaryDefaultTab.COMMENTS, localizedString(R.string.w9v_comment, "评论")),
    )

internal fun resolveAppScreenshotGestureModeSegmentOptions(): List<AppSegmentOption<AppScreenshotGestureMode>> {
    return listOf(
        AppSegmentOption(AppScreenshotGestureMode.TOP_RIGHT_TWO_FINGER_LONG_PRESS, localizedString(R.string.pb_opt_shot_top_right, "右上角")),
        AppSegmentOption(AppScreenshotGestureMode.THREE_FINGER_SWIPE_DOWN, localizedString(R.string.w15_scr_trigger_swipe, "三指下滑")),
        AppSegmentOption(AppScreenshotGestureMode.DISABLED, localizedString(R.string.w15_off, "关闭"))
    )
}

internal fun resolveAppScreenshotCaptureModeSegmentOptions(): List<AppSegmentOption<AppScreenshotCaptureMode>> {
    return listOf(
        AppSegmentOption(AppScreenshotCaptureMode.FULL_WINDOW, localizedString(R.string.w9v_fs_enter, "全屏")),
        AppSegmentOption(AppScreenshotCaptureMode.SELECT_REGION, localizedString(R.string.pb_opt_cap_region, "手选"))
    )
}

internal enum class PlaybackOrientationDisableReason {
    NONE,
    GLOBAL_LOCK_LANDSCAPE,
    GLOBAL_FOLLOW_SYSTEM,
    AUTO_ROTATE_DISABLED,
    NON_ORIENTATION_DRIVEN_DEVICE_OR_LAYOUT,
}

internal data class PlaybackOrientationSettingsState(
    val effectiveHorizontalAdaptation: Boolean,
    val horizontalAdaptationForcedByGlobalLock: Boolean,
    val effectiveAutoRotateEnabled: Boolean,
    val autoRotateDisableReason: PlaybackOrientationDisableReason,
    val orientationDrivenFullscreenCapable: Boolean,
    val landscapeHoldEffective: Boolean,
    val landscapeHoldDisableReason: PlaybackOrientationDisableReason,
    val rotationSensitivityEffective: Boolean,
    val rotationSensitivityDisableReason: PlaybackOrientationDisableReason,
    val tabletRightPaneSettingsEnabled: Boolean,
)

/**
 * 与 `PlayerPresentationPolicy` 对齐的播放页方向与分栏生效条件：
 * - 全局锁横屏会强制启用分栏，右栏设置保持可用；
 * - 自动旋转、横屏保持与旋转灵敏度均受全局方向与设备/姿态策略约束，但始终保留用户已保存的原偏好。
 */
internal fun resolvePlaybackOrientationSettingsState(
    displayContext: AppDisplayContext,
    appOrientationPolicy: AppOrientationPolicy,
    horizontalAdaptationEnabled: Boolean,
    autoRotateEnabled: Boolean,
    fullscreenMode: FullscreenMode = FullscreenMode.AUTO,
): PlaybackOrientationSettingsState {
    val effectiveHorizontalAdaptation = resolveEffectiveHorizontalAdaptationEnabled(
        horizontalAdaptationEnabled = horizontalAdaptationEnabled,
        appOrientationPolicy = appOrientationPolicy,
    )
    val horizontalAdaptationForcedByGlobalLock =
        appOrientationPolicy == AppOrientationPolicy.LOCK_LANDSCAPE && !horizontalAdaptationEnabled
    val effectiveAutoRotate = resolveEffectiveAutoRotateSensorEnabled(
        autoRotateEnabled = autoRotateEnabled,
        appOrientationPolicy = appOrientationPolicy,
    )
    val autoRotateDisableReason = when (appOrientationPolicy) {
        AppOrientationPolicy.LOCK_LANDSCAPE -> PlaybackOrientationDisableReason.GLOBAL_LOCK_LANDSCAPE
        AppOrientationPolicy.FOLLOW_SYSTEM -> PlaybackOrientationDisableReason.GLOBAL_FOLLOW_SYSTEM
        AppOrientationPolicy.AUTO -> PlaybackOrientationDisableReason.NONE
    }
    val orientationDrivenCapable = !effectiveHorizontalAdaptation &&
        !displayContext.isInMultiWindowMode &&
        fullscreenMode != FullscreenMode.NONE && fullscreenMode != FullscreenMode.VERTICAL &&
        !displayContext.usesInWindowFullscreen &&
        displayContext.foldPosture != AppFoldPosture.Tabletop &&
        shouldUsePhonePlayerOrientation(displayContext)
    val sensorFollowupDisableReason = when {
        appOrientationPolicy == AppOrientationPolicy.LOCK_LANDSCAPE ->
            PlaybackOrientationDisableReason.GLOBAL_LOCK_LANDSCAPE
        appOrientationPolicy == AppOrientationPolicy.FOLLOW_SYSTEM ->
            PlaybackOrientationDisableReason.GLOBAL_FOLLOW_SYSTEM
        !autoRotateEnabled ->
            PlaybackOrientationDisableReason.AUTO_ROTATE_DISABLED
        !orientationDrivenCapable ->
            PlaybackOrientationDisableReason.NON_ORIENTATION_DRIVEN_DEVICE_OR_LAYOUT
        else -> PlaybackOrientationDisableReason.NONE
    }
    val sensorFollowupEffective = sensorFollowupDisableReason == PlaybackOrientationDisableReason.NONE
    return PlaybackOrientationSettingsState(
        effectiveHorizontalAdaptation = effectiveHorizontalAdaptation,
        horizontalAdaptationForcedByGlobalLock = horizontalAdaptationForcedByGlobalLock,
        effectiveAutoRotateEnabled = effectiveAutoRotate,
        autoRotateDisableReason = autoRotateDisableReason,
        orientationDrivenFullscreenCapable = orientationDrivenCapable,
        landscapeHoldEffective = sensorFollowupEffective,
        landscapeHoldDisableReason = sensorFollowupDisableReason,
        rotationSensitivityEffective = sensorFollowupEffective,
        rotationSensitivityDisableReason = sensorFollowupDisableReason,
        tabletRightPaneSettingsEnabled = effectiveHorizontalAdaptation,
    )
}
