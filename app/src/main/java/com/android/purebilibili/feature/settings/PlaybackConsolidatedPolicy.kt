package com.android.purebilibili.feature.settings

import android.content.Context
import androidx.annotation.StringRes
import com.android.purebilibili.R
import com.android.purebilibili.core.store.ResolvedPlaybackExitPreferences
import com.android.purebilibili.core.store.SettingsManager

/**
 * 场景一：离开播放页（返回首页或应用内其他页面）时的播放行为。
 */
internal enum class InAppExitBehavior(
    val label: String,
    val description: String,
    @StringRes val labelRes: Int,
    @StringRes val descriptionRes: Int,
) {
    STOP(
        label = "停止播放",
        description = "返回首页或应用内其他页面时立即停止播放",
        labelRes = R.string.pb_in_app_exit_stop_label,
        descriptionRes = R.string.pb_in_app_exit_stop_desc,
    ),
    BACKGROUND_AUDIO(
        label = "后台音频播放",
        description = "返回首页或应用内其他页面时继续播放声音",
        labelRes = R.string.pb_in_app_exit_bg_audio_label,
        descriptionRes = R.string.pb_in_app_exit_bg_audio_desc,
    ),
    IN_APP_MINI(
        label = "应用内小窗",
        description = "返回应用内其他页面时收起为悬浮小窗继续播放",
        labelRes = R.string.pb_in_app_exit_mini_label,
        descriptionRes = R.string.pb_in_app_exit_mini_desc,
    ),
}

/**
 * 场景二：应用切到后台（回到桌面、切换其他应用或锁屏）时的播放行为。
 */
internal enum class AppBackgroundBehavior(
    val label: String,
    val description: String,
    @StringRes val labelRes: Int,
    @StringRes val descriptionRes: Int,
) {
    STOP(
        label = "停止播放",
        description = "切到桌面、其他应用或锁屏时立即停止播放",
        labelRes = R.string.pb_app_bg_stop_label,
        descriptionRes = R.string.pb_app_bg_stop_desc,
    ),
    BACKGROUND_AUDIO(
        label = "后台音频播放",
        description = "切到桌面、其他应用或锁屏时继续后台播放声音",
        labelRes = R.string.pb_app_bg_audio_label,
        descriptionRes = R.string.pb_app_bg_audio_desc,
    ),
    SYSTEM_PIP(
        label = "系统画中画",
        description = "切到桌面或其他应用时自动进入系统画中画，锁屏时继续播音",
        labelRes = R.string.pb_app_bg_pip_label,
        descriptionRes = R.string.pb_app_bg_pip_desc,
    );

    val supportsSystemPip: Boolean get() = this == SYSTEM_PIP
}

internal fun resolveInAppExitBehavior(
    stopPlaybackOnExit: Boolean,
    miniPlayerMode: SettingsManager.MiniPlayerMode,
): InAppExitBehavior {
    if (stopPlaybackOnExit) return InAppExitBehavior.STOP
    return if (miniPlayerMode.supportsInAppMiniPlayer) {
        InAppExitBehavior.IN_APP_MINI
    } else {
        InAppExitBehavior.BACKGROUND_AUDIO
    }
}

internal fun resolveAppBackgroundBehavior(
    backgroundPlaybackEnabled: Boolean,
    miniPlayerMode: SettingsManager.MiniPlayerMode,
): AppBackgroundBehavior {
    if (!backgroundPlaybackEnabled) return AppBackgroundBehavior.STOP
    return if (miniPlayerMode.supportsSystemPip) {
        AppBackgroundBehavior.SYSTEM_PIP
    } else {
        AppBackgroundBehavior.BACKGROUND_AUDIO
    }
}

internal fun resolveStoredPlaybackExitTriple(
    inAppExit: InAppExitBehavior,
    appBackground: AppBackgroundBehavior,
): ResolvedPlaybackExitPreferences {
    val stopPlaybackOnExit = inAppExit == InAppExitBehavior.STOP
    val backgroundPlaybackEnabled = appBackground != AppBackgroundBehavior.STOP
    val miniPlayerMode = when {
        inAppExit == InAppExitBehavior.IN_APP_MINI && appBackground == AppBackgroundBehavior.SYSTEM_PIP ->
            SettingsManager.MiniPlayerMode.IN_APP_AND_SYSTEM_PIP
        inAppExit == InAppExitBehavior.IN_APP_MINI ->
            SettingsManager.MiniPlayerMode.IN_APP_ONLY
        appBackground == AppBackgroundBehavior.SYSTEM_PIP ->
            SettingsManager.MiniPlayerMode.SYSTEM_PIP
        else ->
            SettingsManager.MiniPlayerMode.OFF
    }
    return ResolvedPlaybackExitPreferences(
        miniPlayerMode = miniPlayerMode,
        stopPlaybackOnExit = stopPlaybackOnExit,
        backgroundPlaybackEnabled = backgroundPlaybackEnabled,
    )
}

internal suspend fun applyPlaybackExitScenarios(
    context: Context,
    inAppExit: InAppExitBehavior,
    appBackground: AppBackgroundBehavior,
) {
    val resolved = resolveStoredPlaybackExitTriple(inAppExit, appBackground)
    SettingsManager.setPlaybackExitScenarios(
        context = context,
        stopPlaybackOnExit = resolved.stopPlaybackOnExit,
        backgroundPlaybackEnabled = resolved.backgroundPlaybackEnabled,
        miniPlayerMode = resolved.miniPlayerMode,
    )
}

/**
 * 兼容历史测试与调用方的五态摘要映射。
 */
internal enum class PlaybackExitBehavior(
    val label: String,
    val description: String,
    @StringRes val labelRes: Int,
    @StringRes val descriptionRes: Int,
    val stopPlaybackOnExit: Boolean,
    val backgroundPlaybackEnabled: Boolean,
    val miniPlayerMode: SettingsManager.MiniPlayerMode,
) {
    STOP(
        label = "停止播放",
        description = "离开播放页或切到后台时立即停止播放",
        labelRes = R.string.pb_exit_behavior_stop_label,
        descriptionRes = R.string.pb_exit_behavior_stop_desc,
        stopPlaybackOnExit = true,
        backgroundPlaybackEnabled = false,
        miniPlayerMode = SettingsManager.MiniPlayerMode.OFF,
    ),
    BACKGROUND_AUDIO(
        label = "后台音频播放",
        description = "离开播放页或锁屏后继续在后台播放声音",
        labelRes = R.string.pb_exit_behavior_bg_audio_label,
        descriptionRes = R.string.pb_exit_behavior_bg_audio_desc,
        stopPlaybackOnExit = false,
        backgroundPlaybackEnabled = true,
        miniPlayerMode = SettingsManager.MiniPlayerMode.OFF,
    ),
    IN_APP_MINI(
        label = "应用内小窗",
        description = "返回应用内其他页面时收起为悬浮小窗继续播放",
        labelRes = R.string.pb_exit_behavior_in_app_mini_label,
        descriptionRes = R.string.pb_exit_behavior_in_app_mini_desc,
        stopPlaybackOnExit = false,
        backgroundPlaybackEnabled = true,
        miniPlayerMode = SettingsManager.MiniPlayerMode.IN_APP_ONLY,
    ),
    SYSTEM_PIP(
        label = "系统画中画",
        description = "切到桌面或其他应用时自动进入系统画中画",
        labelRes = R.string.pb_exit_behavior_system_pip_label,
        descriptionRes = R.string.pb_exit_behavior_system_pip_desc,
        stopPlaybackOnExit = false,
        backgroundPlaybackEnabled = true,
        miniPlayerMode = SettingsManager.MiniPlayerMode.SYSTEM_PIP,
    ),
    IN_APP_AND_PIP(
        label = "小窗和画中画",
        description = "应用内使用悬浮小窗，切到桌面时进入系统画中画",
        labelRes = R.string.pb_exit_behavior_both_label,
        descriptionRes = R.string.pb_exit_behavior_both_desc,
        stopPlaybackOnExit = false,
        backgroundPlaybackEnabled = true,
        miniPlayerMode = SettingsManager.MiniPlayerMode.IN_APP_AND_SYSTEM_PIP,
    );

    val supportsSystemPip: Boolean get() = miniPlayerMode.supportsSystemPip
}

internal fun resolvePlaybackExitBehavior(
    stopPlaybackOnExit: Boolean,
    backgroundPlaybackEnabled: Boolean,
    miniPlayerMode: SettingsManager.MiniPlayerMode,
): PlaybackExitBehavior {
    if (stopPlaybackOnExit || !backgroundPlaybackEnabled) {
        return PlaybackExitBehavior.STOP
    }
    return when (miniPlayerMode) {
        SettingsManager.MiniPlayerMode.OFF -> PlaybackExitBehavior.BACKGROUND_AUDIO
        SettingsManager.MiniPlayerMode.IN_APP_ONLY -> PlaybackExitBehavior.IN_APP_MINI
        SettingsManager.MiniPlayerMode.SYSTEM_PIP -> PlaybackExitBehavior.SYSTEM_PIP
        SettingsManager.MiniPlayerMode.IN_APP_AND_SYSTEM_PIP -> PlaybackExitBehavior.IN_APP_AND_PIP
    }
}

internal suspend fun applyPlaybackExitBehavior(
    context: Context,
    behavior: PlaybackExitBehavior,
) {
    SettingsManager.setPlaybackExitScenarios(
        context = context,
        stopPlaybackOnExit = behavior.stopPlaybackOnExit,
        backgroundPlaybackEnabled = behavior.backgroundPlaybackEnabled,
        miniPlayerMode = behavior.miniPlayerMode,
    )
}

/**
 * 将互斥的「双指上下调速」与「双指左右调速」合并为单一方向选择。
 */
internal enum class TwoFingerSpeedGestureMode(
    val label: String,
    val description: String,
    val verticalEnabled: Boolean,
    val horizontalEnabled: Boolean,
) {
    OFF(
        label = "关闭",
        description = "不使用双指滑动调整播放倍速",
        verticalEnabled = false,
        horizontalEnabled = false,
    ),
    VERTICAL(
        label = "双指上下滑动",
        description = "双指在画面上下滑动时快速调整播放倍速",
        verticalEnabled = true,
        horizontalEnabled = false,
    ),
    HORIZONTAL(
        label = "双指左右滑动",
        description = "双指在画面左右滑动时快速调整播放倍速",
        verticalEnabled = false,
        horizontalEnabled = true,
    ),
}

internal fun resolveTwoFingerSpeedGestureMode(
    verticalEnabled: Boolean,
    horizontalEnabled: Boolean,
): TwoFingerSpeedGestureMode = when {
    verticalEnabled -> TwoFingerSpeedGestureMode.VERTICAL
    horizontalEnabled -> TwoFingerSpeedGestureMode.HORIZONTAL
    else -> TwoFingerSpeedGestureMode.OFF
}

internal suspend fun applyTwoFingerSpeedGestureMode(
    context: Context,
    mode: TwoFingerSpeedGestureMode,
) {
    SettingsManager.setTwoFingerVerticalSpeedEnabled(context, mode.verticalEnabled)
    SettingsManager.setTwoFingerHorizontalSpeedEnabled(context, mode.horizontalEnabled)
}

/**
 * 将「显示视频笔记」与「默认折叠视频笔记」合并为单一三态选择。
 */
internal enum class VideoNoteDisplayMode(
    val label: String,
    val description: String,
    val noteEnabled: Boolean,
    val defaultCollapsed: Boolean,
) {
    OFF(
        label = "关闭",
        description = "在视频详情页隐藏视频笔记",
        noteEnabled = false,
        defaultCollapsed = true,
    ),
    COLLAPSED(
        label = "默认折叠",
        description = "显示视频笔记入口，需要时手动展开查看",
        noteEnabled = true,
        defaultCollapsed = true,
    ),
    EXPANDED(
        label = "默认展开",
        description = "进入视频详情页时直接展开视频笔记内容",
        noteEnabled = true,
        defaultCollapsed = false,
    ),
}

internal fun resolveVideoNoteDisplayMode(
    noteEnabled: Boolean,
    defaultCollapsed: Boolean,
): VideoNoteDisplayMode = when {
    !noteEnabled -> VideoNoteDisplayMode.OFF
    defaultCollapsed -> VideoNoteDisplayMode.COLLAPSED
    else -> VideoNoteDisplayMode.EXPANDED
}

internal suspend fun applyVideoNoteDisplayMode(
    context: Context,
    mode: VideoNoteDisplayMode,
) {
    SettingsManager.setVideoNoteEnabled(context, mode.noteEnabled)
    if (mode.noteEnabled) {
        SettingsManager.setVideoNoteDefaultCollapsed(context, mode.defaultCollapsed)
    }
}

/**
 * 将「界面缩放 4 档」与「显示比例微调 (DPI 百分比)」合并为单一显示大小档位，
 * 避免两套缩放互相覆盖。
 */
internal enum class UnifiedDisplayScaleOption(
    val label: String,
    val densityMultiplier: Float,
    val dpiOverridePercent: Int,
    val uiScalePreset: com.android.purebilibili.core.theme.AppUiScalePreset,
) {
    PERCENT_90("90%（紧凑）", 0.90f, 90, com.android.purebilibili.core.theme.AppUiScalePreset.COMPACT),
    PERCENT_95("95%（偏紧凑）", 0.95f, 95, com.android.purebilibili.core.theme.AppUiScalePreset.COMPACT),
    STANDARD("100%（标准）", 1.00f, 0, com.android.purebilibili.core.theme.AppUiScalePreset.STANDARD),
    PERCENT_105("105%（舒适）", 1.05f, 105, com.android.purebilibili.core.theme.AppUiScalePreset.COMFORTABLE),
    PERCENT_110("110%（偏大）", 1.10f, 110, com.android.purebilibili.core.theme.AppUiScalePreset.LARGE),
    PERCENT_115("115%（大）", 1.15f, 115, com.android.purebilibili.core.theme.AppUiScalePreset.LARGE),
}

internal fun resolveUnifiedDisplayScaleOption(
    uiScalePreset: com.android.purebilibili.core.theme.AppUiScalePreset,
    dpiOverridePercent: Int,
): UnifiedDisplayScaleOption {
    if (dpiOverridePercent > 0) {
        return UnifiedDisplayScaleOption.entries.minByOrNull { option ->
            val target = if (option.dpiOverridePercent == 0) 100 else option.dpiOverridePercent
            kotlin.math.abs(target - dpiOverridePercent)
        } ?: UnifiedDisplayScaleOption.STANDARD
    }
    return when (uiScalePreset) {
        com.android.purebilibili.core.theme.AppUiScalePreset.COMPACT -> UnifiedDisplayScaleOption.PERCENT_90
        com.android.purebilibili.core.theme.AppUiScalePreset.STANDARD -> UnifiedDisplayScaleOption.STANDARD
        com.android.purebilibili.core.theme.AppUiScalePreset.COMFORTABLE -> UnifiedDisplayScaleOption.PERCENT_105
        com.android.purebilibili.core.theme.AppUiScalePreset.LARGE -> UnifiedDisplayScaleOption.PERCENT_115
    }
}

/**
 * 将「底栏显示模式」「滚动时收成当前入口」「滚动时合并底栏控件」三个强耦合项合并为单一行为选择。
 */
internal enum class BottomBarScrollDisplayMode(
    val label: String,
    val description: String,
    val visibilityMode: SettingsManager.BottomBarVisibilityMode,
    val scrollCompactEnabled: Boolean,
    val linkedDockMergeEnabled: Boolean,
) {
    ALWAYS_EXPANDED(
        label = "始终展开",
        description = "底栏始终完整显示，滚动时不收缩也不隐藏",
        visibilityMode = SettingsManager.BottomBarVisibilityMode.ALWAYS_VISIBLE,
        scrollCompactEnabled = false,
        linkedDockMergeEnabled = false,
    ),
    SCROLL_COMPACT(
        label = "滚动时收缩合并",
        description = "向下浏览时收起底栏并合并附属控件，上滑或点击展开",
        visibilityMode = SettingsManager.BottomBarVisibilityMode.ALWAYS_VISIBLE,
        scrollCompactEnabled = true,
        linkedDockMergeEnabled = true,
    ),
    SCROLL_HIDE(
        label = "滚动时隐藏",
        description = "向下浏览时自动隐藏底栏，向上滑动时恢复显示",
        visibilityMode = SettingsManager.BottomBarVisibilityMode.SCROLL_HIDE,
        scrollCompactEnabled = false,
        linkedDockMergeEnabled = false,
    ),
    ALWAYS_HIDE(
        label = "始终隐藏",
        description = "隐藏底栏以获得更大浏览视野",
        visibilityMode = SettingsManager.BottomBarVisibilityMode.ALWAYS_HIDDEN,
        scrollCompactEnabled = false,
        linkedDockMergeEnabled = false,
    ),
}

internal fun resolveBottomBarScrollDisplayMode(
    visibilityMode: SettingsManager.BottomBarVisibilityMode,
    scrollCompactEnabled: Boolean,
    linkedDockMergeEnabled: Boolean,
): BottomBarScrollDisplayMode = when (visibilityMode) {
    SettingsManager.BottomBarVisibilityMode.SCROLL_HIDE -> BottomBarScrollDisplayMode.SCROLL_HIDE
    SettingsManager.BottomBarVisibilityMode.ALWAYS_HIDDEN -> BottomBarScrollDisplayMode.ALWAYS_HIDE
    SettingsManager.BottomBarVisibilityMode.ALWAYS_VISIBLE ->
        if (scrollCompactEnabled || linkedDockMergeEnabled) {
            BottomBarScrollDisplayMode.SCROLL_COMPACT
        } else {
            BottomBarScrollDisplayMode.ALWAYS_EXPANDED
        }
}

internal suspend fun applyBottomBarScrollDisplayMode(
    context: Context,
    mode: BottomBarScrollDisplayMode,
) {
    SettingsManager.setBottomBarVisibilityMode(context, mode.visibilityMode)
    SettingsManager.setBottomBarScrollCompactEnabled(context, mode.scrollCompactEnabled)
    SettingsManager.setLinkedDockMergeOnScrollEnabled(context, mode.linkedDockMergeEnabled)
}
