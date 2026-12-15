package com.android.purebilibili.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.store.ContentDisplayPreferences
import com.android.purebilibili.core.store.DataSaverState
import com.android.purebilibili.core.store.ScrollFeedbackPreset
import com.android.purebilibili.core.ui.components.AppPreferenceDivider
import com.android.purebilibili.core.ui.components.AppPreferenceGroup
import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.core.ui.components.AppSwitchPreference
import com.android.purebilibili.core.ui.components.LocalContentImageSettings
import com.android.purebilibili.core.ui.components.LocalScrollFeedbackPreset
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import android.content.Context
import android.widget.Toast
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString
import com.android.purebilibili.core.ui.AppStatusPillBus

internal object ContentDisplaySetting {
    const val LIST_QUALITY = "appearance.content_list_image_quality"
    const val PREVIEW_QUALITY = "appearance.content_preview_image_quality"
    const val DARK_DIM = "appearance.content_dark_image_dim"
    const val PREVIEW_ROTATE_BUTTON = "appearance.content_preview_rotate_button"
    const val PROFILE_SPACE_PULL_EXPAND_FULL_IMAGE = "appearance.profile_space_pull_expand_full_image"
    const val SCROLL_FEEDBACK = "animation.scroll_feedback_preset"
    const val REMEMBER_PLAYER_ADJUSTMENTS = "playback.remember_player_adjustments"
    const val ROTATION_SENSITIVITY = "playback.rotation_sensitivity"
    const val PLAYER_CONTROLS_TIMEOUT = "playback.controls_timeout"
    const val DANMAKU_REFRESH = "playback.danmaku_refresh_mode"
    const val DYNAMIC_VISIBILITY_CHECK = "home.dynamic_visibility_check"
    const val KEEP_RECOMMEND = "home.recommend_keep_old_content"
    const val HOME_BACKGROUND_AUTO_REFRESH = "home.background_auto_refresh_minutes"

    fun title(id: String): String = when (id) {
        LIST_QUALITY -> localizedString(R.string.w16a_cd_list_img_q, "列表图片质量")
        PREVIEW_QUALITY -> localizedString(R.string.w16a_cd_preview_img_q, "大图预览质量")
        DARK_DIM -> localizedString(R.string.w16a_cd_dark_dim, "深色模式图片减亮")
        PREVIEW_ROTATE_BUTTON -> localizedString(R.string.w16a_cd_preview_rotate_button, "大图预览旋转按钮")
        PROFILE_SPACE_PULL_EXPAND_FULL_IMAGE -> "主页下拉展开全图"
        SCROLL_FEEDBACK -> localizedString(R.string.w16a_cd_spring_feedback, "滑动回弹手感")
        KEEP_RECOMMEND -> localizedString(R.string.w16a_cd_keep_rec, "刷新保留旧推荐")
        HOME_BACKGROUND_AUTO_REFRESH -> localizedString(R.string.w16a_cd_bg_refresh, "后台返回自动刷新")
        REMEMBER_PLAYER_ADJUSTMENTS -> localizedString(R.string.w16a_cd_remember_adj, "播放器内调整保存方式")
        ROTATION_SENSITIVITY -> localizedString(R.string.w16a_cd_rot_sens, "旋转灵敏度")
        PLAYER_CONTROLS_TIMEOUT -> localizedString(R.string.w16a_cd_ctrl_timeout, "播放控件显示时长")
        DANMAKU_REFRESH -> localizedString(R.string.w16a_cd_danmaku_refresh, "播放时刷新率")
        DYNAMIC_VISIBILITY_CHECK -> localizedString(R.string.w16a_cd_dyn_vis, "发布后检查动态可见性")
        else -> error(localizedString(R.string.w16a_cd_unknown_setting_fmt, "未知显示设置：$id", id))
    }

    fun qualityLabel(value: Int, preview: Boolean): String = when (value) {
        0 -> if (preview) localizedString(R.string.appearance_wallpaper_effect_original, "原图") else localizedString(R.string.w16a_cd_q_auto, "跟随省流量模式")
        40 -> localizedString(R.string.w16a_cd_q_saver, "省流 · 40%")
        70 -> localizedString(R.string.w16a_cd_q_bal, "均衡 · 70%")
        90 -> localizedString(R.string.w16a_cd_q_high, "清晰 · 90%")
        else -> localizedString(R.string.w16a_cd_q_orig, "最高 · 100%")
    }
    fun dimLabel(value: Int) = if (value == 0) localizedString(R.string.w15_off, "关闭") else localizedString(R.string.w16a_cd_dim_fmt, "减亮 $value%", value)
    fun danmakuRefreshLabel(mode: Int): String = when (ContentDisplayPreferences.normalizeDanmakuRefreshMode(mode)) {
        ContentDisplayPreferences.DANMAKU_REFRESH_POWER_SAVING -> localizedString(R.string.w16a_cd_danmaku_refresh_power, "省电 · 60 FPS")
        ContentDisplayPreferences.DANMAKU_REFRESH_SMOOTH -> localizedString(R.string.w16a_cd_danmaku_refresh_smooth, "流畅 · 最高刷新率")
        else -> localizedString(R.string.w16a_cd_danmaku_refresh_auto, "自动")
    }
    fun backgroundAutoRefreshLabel(minutes: Int): String = when (
        ContentDisplayPreferences.normalizeHomeBackgroundAutoRefreshMinutes(minutes)
    ) {
        0 -> localizedString(R.string.w15_off, "关闭")
        60 -> localizedString(R.string.w16a_hour_1, "1 小时")
        else -> localizedString(R.string.w16a_minutes_fmt, "$minutes 分钟", minutes)
    }
}

@Composable
internal fun ContentImagePreferences(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings = LocalContentImageSettings.current
    val dataSaverActive by remember(context) { DataSaverState.get(context).active }
    val previewRotateButtonVisible by remember(context) { ContentDisplayPreferences.previewRotateButtonVisible(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    val profileSpacePullExpandFullImage by remember(context) {
        ContentDisplayPreferences.profileSpacePullExpandFullImage(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    AppPreferenceGroup(modifier = modifier) {
        SettingsItemAnchor(ContentDisplaySetting.LIST_QUALITY) {
            SettingsSingleChoicePreference(
                title = ContentDisplaySetting.title(ContentDisplaySetting.LIST_QUALITY),
                icon = rememberSettingsSemanticIcon(SettingsIconRole.LIST_IMAGE_QUALITY),
                subtitle = if (dataSaverActive) {
                    localizedString(R.string.w16a_cd_img_saver_active, "当前由省流量模式降低封面与缩略图质量，退出省流后恢复所选档位")
                } else {
                    localizedString(R.string.w16a_cd_img_list_desc, "封面与内容缩略图；省流量模式生效时优先降低图片质量")
                },
                selectedValue = settings.listQuality,
                options = listOf(0, 40, 70, 90, 100).map { AppSegmentOption(it, ContentDisplaySetting.qualityLabel(it, false)) },
                onSelectionChange = { scope.savePreference(context) { ContentDisplayPreferences.setImage(context, ContentDisplayPreferences.listQualityKey, it) } },
            )
        }
        AppPreferenceDivider()
        SettingsItemAnchor(ContentDisplaySetting.PREVIEW_QUALITY) {
            SettingsSingleChoicePreference(
                title = ContentDisplaySetting.title(ContentDisplaySetting.PREVIEW_QUALITY),
                icon = rememberSettingsSemanticIcon(SettingsIconRole.PREVIEW_IMAGE_QUALITY),
                subtitle = localizedString(R.string.w16a_cd_img_preview_desc, "仅调整打开大图时的质量；查看原图和保存图片不受影响"),
                selectedValue = settings.previewQuality,
                options = listOf(0, 40, 70, 90, 100).map { AppSegmentOption(it, ContentDisplaySetting.qualityLabel(it, true)) },
                onSelectionChange = { scope.savePreference(context) { ContentDisplayPreferences.setImage(context, ContentDisplayPreferences.previewQualityKey, it) } },
            )
        }
        AppPreferenceDivider()
        SettingsItemAnchor(ContentDisplaySetting.DARK_DIM) {
            SettingsSingleChoicePreference(
                title = ContentDisplaySetting.title(ContentDisplaySetting.DARK_DIM),
                icon = rememberSettingsSemanticIcon(SettingsIconRole.DARK_IMAGE_DIM),
                subtitle = localizedString(R.string.w16a_cd_dark_dim_desc, "深色主题下减暗封面、缩略图和详情正文图片，大图预览与视频保持原亮度"),
                selectedValue = settings.darkDimPercent,
                options = listOf(0, 10, 20, 30).map { AppSegmentOption(it, ContentDisplaySetting.dimLabel(it)) },
                onSelectionChange = { scope.savePreference(context) { ContentDisplayPreferences.setImage(context, ContentDisplayPreferences.darkDimKey, it) } },
            )
        }
        AppPreferenceDivider()
        SettingsItemAnchor(ContentDisplaySetting.PREVIEW_ROTATE_BUTTON) {
            AppSwitchPreference(
                title = ContentDisplaySetting.title(ContentDisplaySetting.PREVIEW_ROTATE_BUTTON),
                subtitle = "全局图片预览中显示 360° 旋转按钮，关闭后隐藏",
                icon = rememberSettingsSemanticIcon(SettingsIconRole.PREVIEW_IMAGE_ROTATE),
                checked = previewRotateButtonVisible,
                onCheckedChange = { scope.savePreference(context) { ContentDisplayPreferences.setPreviewRotateButtonVisible(context, it) } },
            )
        }
        AppPreferenceDivider()
        SettingsItemAnchor(ContentDisplaySetting.PROFILE_SPACE_PULL_EXPAND_FULL_IMAGE) {
            AppSwitchPreference(
                title = ContentDisplaySetting.title(ContentDisplaySetting.PROFILE_SPACE_PULL_EXPAND_FULL_IMAGE),
                subtitle = "个人主页与 UP 主主页顶部继续下拉时直接展开全图预览；关闭后仍可点击头像或头图查看大图",
                icon = rememberSettingsSemanticIcon(SettingsIconRole.PROFILE_SPACE_PULL_EXPAND_FULL_IMAGE),
                checked = profileSpacePullExpandFullImage,
                onCheckedChange = {
                    scope.savePreference(context) {
                        ContentDisplayPreferences.setProfileSpacePullExpandFullImage(context, it)
                    }
                },
            )
        }
    }
}

@Composable
internal fun RecommendRetentionPreference(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keep by remember(context) { ContentDisplayPreferences.keepRecommend(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    SettingsItemAnchor(ContentDisplaySetting.KEEP_RECOMMEND, modifier) {
        AppSwitchPreference(
            title = ContentDisplaySetting.title(ContentDisplaySetting.KEEP_RECOMMEND),
            subtitle = localizedString(R.string.w16a_cd_keep_rec_desc, "刷新推荐后把新内容放在前面，保留之前的内容；与位置提示分别控制"),
            icon = rememberSettingsSemanticIcon(SettingsIconRole.RECOMMEND_RETENTION),
            checked = keep,
            onCheckedChange = { scope.savePreference(context) { ContentDisplayPreferences.setKeepRecommend(context, it) } },
        )
    }
}

@Composable
internal fun HomeBackgroundAutoRefreshPreference(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val minutes by remember(context) { ContentDisplayPreferences.homeBackgroundAutoRefreshMinutes(context) }
        .collectAsStateWithLifecycle(initialValue = ContentDisplayPreferences.DEFAULT_HOME_BACKGROUND_AUTO_REFRESH_MINUTES)
    SettingsItemAnchor(ContentDisplaySetting.HOME_BACKGROUND_AUTO_REFRESH, modifier) {
        SettingsSingleChoicePreference(
            title = ContentDisplaySetting.title(ContentDisplaySetting.HOME_BACKGROUND_AUTO_REFRESH),
            icon = rememberSettingsSemanticIcon(SettingsIconRole.HOME_BACKGROUND_AUTO_REFRESH),
            subtitle = localizedString(R.string.w16a_cd_bg_refresh_desc, "应用在后台超过设定时长后，回到首页推荐等支持刷新的内容流时自动刷新。从视频详情页返回时保留浏览位置。"),
            selectedValue = minutes,
            options = listOf(0, 15, 30, 60).map {
                AppSegmentOption(it, ContentDisplaySetting.backgroundAutoRefreshLabel(it))
            },
            onSelectionChange = { selected ->
                scope.savePreference(context) {
                    ContentDisplayPreferences.setHomeBackgroundAutoRefreshMinutes(context, selected)
                }
            },
        )
    }
}

@Composable
internal fun ScrollFeedbackPreference(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preset = LocalScrollFeedbackPreset.current
    SettingsItemAnchor(ContentDisplaySetting.SCROLL_FEEDBACK, modifier) {
        SettingsSingleChoicePreference(
            title = ContentDisplaySetting.title(ContentDisplaySetting.SCROLL_FEEDBACK),
            icon = rememberSettingsSemanticIcon(SettingsIconRole.SCROLL_FEEDBACK),
            subtitle = localizedString(R.string.w16a_cd_spring_desc, "调整首页下拉释放与底栏收合的回弹；标准保留原有手感，减少动态效果时优先停用"),
            selectedValue = preset,
            options = ScrollFeedbackPreset.entries.map { AppSegmentOption(it, it.label) },
            onSelectionChange = { scope.savePreference(context) { ContentDisplayPreferences.setSpring(context, it) } },
        )
    }
}

@Composable
internal fun PlayerControlsTimeoutPreference(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val selected = com.android.purebilibili.feature.video.ui.overlay.LocalPlayerControlsTimeoutSeconds.current
    SettingsItemAnchor(ContentDisplaySetting.PLAYER_CONTROLS_TIMEOUT, modifier) {
        SettingsSingleChoicePreference(
            title = ContentDisplaySetting.title(ContentDisplaySetting.PLAYER_CONTROLS_TIMEOUT),
            icon = rememberSettingsSemanticIcon(SettingsIconRole.PLAYER_CONTROLS_TIMEOUT),
            subtitle = localizedString(R.string.w16a_cd_ctrl_timeout_desc, "适用于视频、番剧、直播和小窗；读屏或键盘焦点停留时保持可见"),
            selectedValue = selected,
            options = listOf(0 to localizedString(R.string.appearance_font_weight_follow, "跟随默认"), 8 to localizedString(R.string.w16a_sec_8, "8 秒"), 15 to localizedString(R.string.w16a_sec_15, "15 秒"), 30 to localizedString(R.string.w15_sec_30, "30 秒"), -1 to localizedString(R.string.w16a_never_auto_hide, "不自动隐藏")).map { AppSegmentOption(it.first, it.second) },
            onSelectionChange = { scope.savePreference(context) { ContentDisplayPreferences.setPlayerControlsTimeout(context, it) } },
        )
    }
}

@Composable
internal fun PlayerDanmakuRefreshPreference(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val selected by remember(context) { ContentDisplayPreferences.danmakuRefreshMode(context) }
        .collectAsStateWithLifecycle(initialValue = ContentDisplayPreferences.DANMAKU_REFRESH_AUTO)
    SettingsItemAnchor(ContentDisplaySetting.DANMAKU_REFRESH, modifier) {
        SettingsSingleChoicePreference(
            title = ContentDisplaySetting.title(ContentDisplaySetting.DANMAKU_REFRESH),
            icon = rememberSettingsSemanticIcon(SettingsIconRole.SCREEN_REFRESH_RATE),
            subtitle = localizedString(
                R.string.w16a_cd_danmaku_refresh_desc,
                "自动根据弹幕密度和设备负载调整，省电将弹幕限制在每秒 60 帧以内，流畅优先使用最高刷新率。实际表现受屏幕设置和温控影响。",
            ),
            selectedValue = selected,
            options = listOf(
                ContentDisplayPreferences.DANMAKU_REFRESH_AUTO,
                ContentDisplayPreferences.DANMAKU_REFRESH_POWER_SAVING,
                ContentDisplayPreferences.DANMAKU_REFRESH_SMOOTH,
            ).map { AppSegmentOption(it, ContentDisplaySetting.danmakuRefreshLabel(it)) },
            onSelectionChange = { scope.savePreference(context) { ContentDisplayPreferences.setDanmakuRefreshMode(context, it) } },
        )
    }
}

@Composable
internal fun DynamicVisibilityCheckPreference(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val enabled by remember(context) { ContentDisplayPreferences.dynamicVisibilityCheck(context) }
        .collectAsStateWithLifecycle(initialValue = false)
    SettingsItemAnchor(ContentDisplaySetting.DYNAMIC_VISIBILITY_CHECK, modifier) {
        AppSwitchPreference(
            title = ContentDisplaySetting.title(ContentDisplaySetting.DYNAMIC_VISIBILITY_CHECK),
            icon = rememberSettingsSemanticIcon(SettingsIconRole.DYNAMIC_VISIBILITY_CHECK),
            subtitle = localizedString(R.string.w16a_cd_dyn_vis_desc, "发布或转发成功 5 秒后检查游客可见性，私密和定时发布不立即检查"),
            checked = enabled,
            onCheckedChange = { scope.savePreference(context) { ContentDisplayPreferences.setDynamicVisibilityCheck(context, it) } },
        )
    }
}

@Composable
internal fun PlayerAdjustmentPersistencePreference(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val rememberAdjustments by remember(context) { ContentDisplayPreferences.rememberPlayerAdjustments(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    SettingsItemAnchor(ContentDisplaySetting.REMEMBER_PLAYER_ADJUSTMENTS, modifier) {
        SettingsSingleChoicePreference(
            title = ContentDisplaySetting.title(ContentDisplaySetting.REMEMBER_PLAYER_ADJUSTMENTS),
            icon = rememberSettingsSemanticIcon(SettingsIconRole.PLAYER_ADJUSTMENT_PERSISTENCE),
            subtitle = localizedString(R.string.w16a_cd_remember_adj_desc, "倍速、比例、后台播放和循环/随机顺序可临时调整；默认值、弹幕与字幕独立保存"),
            selectedValue = rememberAdjustments,
            options = listOf(AppSegmentOption(true, localizedString(R.string.w16a_cd_save_persisted, "按原设置保存")), AppSegmentOption(false, localizedString(R.string.w16a_cd_this_session_only, "仅本次播放"))),
            onSelectionChange = { scope.savePreference(context) { ContentDisplayPreferences.setRememberPlayerAdjustments(context, it) } },
        )
    }
}

@Composable
internal fun PlayerRotationSensitivityPreference(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    disabledSubtitle: String? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sensitivity by remember(context) { ContentDisplayPreferences.rotationSensitivity(context) }
        .collectAsStateWithLifecycle(initialValue = com.android.purebilibili.core.util.PlayerRotationSensitivity.STANDARD)
    SettingsItemAnchor(ContentDisplaySetting.ROTATION_SENSITIVITY, modifier) {
        SettingsSingleChoicePreference(
            title = ContentDisplaySetting.title(ContentDisplaySetting.ROTATION_SENSITIVITY),
            icon = rememberSettingsSemanticIcon(SettingsIconRole.PLAYER_ROTATION_SENSITIVITY),
            subtitle = if (enabled) {
                localizedString(R.string.w16a_cd_rot_sens_desc, "稳重需转得更正，灵敏更早响应，标准沿用默认判断")
            } else {
                disabledSubtitle ?: localizedString(R.string.w16a_cd_rot_sens_disabled, "开启“自动横竖屏切换”后生效")
            },
            selectedValue = sensitivity,
            enabled = enabled,
            options = com.android.purebilibili.core.util.PlayerRotationSensitivity.entries.map { AppSegmentOption(it, it.label) },
            onSelectionChange = { scope.savePreference(context) { ContentDisplayPreferences.setRotationSensitivity(context, it) } },
        )
    }
}

private fun CoroutineScope.savePreference(context: Context, save: suspend () -> Unit) = launch {
    try {
        save()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        AppStatusPillBus.showOrToast(context, localizedString(R.string.w11_save_failed_retry, "保存失败，请重试"))
    }
}
