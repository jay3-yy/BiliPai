package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.core.ui.components.appActionClickable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import com.android.purebilibili.core.store.FullscreenActionCountSettings
import com.android.purebilibili.core.ui.components.AppSwitch
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.runtime.*
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppListItem
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.isMiuixNonGlassEnabled
import com.android.purebilibili.core.ui.rememberAppQualityIcon
import com.android.purebilibili.core.ui.rememberAppSpeedIcon
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R


/** 只在同窗玻璃设置容器实际接管后移除内容的原生实色底板。 */
internal val LocalPlayerGlassSettingsSurface = compositionLocalOf { false }
internal const val PLAYER_TOP_SHORTCUT_TITLE = "顶部快捷位"

internal fun playerNativeMenuConfig(
    config: com.android.purebilibili.core.ui.AppThemeConfig,
    useNativeControls: Boolean = false,
) = config.copy(
    nativeMiuixPopupsEnabled = false,
    liquidGlassEnabled = config.popupGlassEnabled && !useNativeControls,
)
/** 保留播放器自有弹窗宿主。设置面板可显式传入用户选择的组件风格。 */
@Composable
internal fun PlayerNativeMenuTheme(
    uiStyle: AppUiStyle = AppUiStyle.MATERIAL3,
    useNativeControls: Boolean = false,
    content: @Composable () -> Unit,
) {
    val config = playerNativeMenuConfig(LocalAppThemeConfig.current, useNativeControls)
    CompositionLocalProvider(
        LocalAppThemeConfig provides config,
        LocalAppUiStyle provides (if (config.liquidGlassEnabled) AppUiStyle.MATERIAL3 else uiStyle),
        content = content,
    )
}

@Composable
internal fun PlayerNativeSettingsHost(
    onDismiss: () -> Unit,
    bottomPaddingDp: Int = 0,
    isFullscreen: Boolean = false,
    playerBounds: androidx.compose.ui.unit.IntRect? = null,
    title: String = stringResource(R.string.w9v_more_actions),
    allowUserDismiss: () -> Boolean = { true },
    content: @Composable () -> Unit,
) {
    val uiStyle = LocalAppUiStyle.current
    val windowSize = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize
    val config = LocalConfiguration.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val sidePanel = isFullscreen && windowSize.width > windowSize.height &&
        LocalPlayerPanelViewport.current != null
    val policy = resolveDanmakuSettingsPanelLayoutPolicy(
        isFullscreen = false,
        screenWidthDp = config.screenWidthDp,
        screenHeightDp = config.screenHeightDp,
    )
    val safeWindow = playerPanelSafeWindowBounds()
    val menuWidth = with(density) {
        if (sidePanel) {
            resolvePlayerPanelBounds(
                safeWindow, playerBounds, isFullscreen, landscape = true,
                maxSideWidth = 500.dp.roundToPx(),
            ).width.toDp()
        } else {
            // 原生外层有左右各 12dp 留白；两种材质共用可见面板宽度。
            (policy.maxWidthDp.dp - 24.dp).coerceAtMost(
                (safeWindow.width.toDp() - 32.dp).coerceAtLeast(1.dp),
            ).coerceAtLeast(1.dp)
        }
    }
    val glassMaxHeight = (config.screenHeightDp - 32).coerceAtLeast(1).dp
    // 玻璃只接管外壳与触发按钮开合，不再单独收窄主菜单及子页。
    if (com.android.purebilibili.core.ui.components.AppGlassMenu(
            expanded = true,
            onDismissRequest = onDismiss,
            title = title,
            placement = if (com.android.purebilibili.core.ui.components.LocalAppGlassMenuSource.current?.isAvailable == true) {
                com.android.purebilibili.core.ui.components.AppGlassMenuPlacement.ANCHOR_END
            } else if (isFullscreen) com.android.purebilibili.core.ui.components.AppGlassMenuPlacement.END
            else com.android.purebilibili.core.ui.components.AppGlassMenuPlacement.CENTER,
            minWidth = menuWidth,
            maxWidth = menuWidth,
            maxHeight = glassMaxHeight,
            interactiveContent = true,
            showScrollbar = false,
            useAvailableHeight = true,
            allowUserDismiss = allowUserDismiss,
        ) {
            PlayerNativeMenuTheme(uiStyle) {
                CompositionLocalProvider(LocalPlayerGlassSettingsSurface provides true) {
                    Box(Modifier.width(menuWidth).heightIn(max = glassMaxHeight)) { content() }
                }
            }
        }) return
    // 播放器提供避让宿主时，横屏更多操作与选集共用侧面板；其他入口保留原有弹窗。
    if (sidePanel) {
        PlayerNativeMenuTheme(uiStyle) {
            PlayerDetailPanel(
                title, isFullscreen, playerBounds, onDismiss,
                allowUserDismiss = allowUserDismiss,
            ) { requestDismiss ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.weight(1f))
                    PanelAction(Icons.Outlined.Close, stringResource(R.string.w9v_close), requestDismiss)
                }
                content()
            }
        }
        return
    }
    PlayerNativeMenuTheme(uiStyle) {
        DanmakuSettingsPanelHost(false, policy, onDismiss, uiStyle = uiStyle, allowUserDismiss = allowUserDismiss) {
            AppSurface(
                modifier = Modifier
                    .padding(12.dp)
                    .padding(bottom = bottomPaddingDp.dp)
                    .width(menuWidth)
                    .heightIn(max = policy.maxHeightDp.dp),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
            ) { content() }
        }
    }
}

@Composable
internal fun PlayerSettingsRow(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)?,
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val icon = when (title) {
        "弹幕设置", ctx.getString(com.android.purebilibili.R.string.w9v_danmaku_settings_title) -> null
        "稍后再看（添加 / 移出）", ctx.getString(com.android.purebilibili.R.string.w9v_entry_watch_later) -> Icons.Outlined.WatchLater
        "查看笔记", ctx.getString(com.android.purebilibili.R.string.w9v_entry_notes) -> Icons.Outlined.EditNote
        "离线缓存", ctx.getString(com.android.purebilibili.R.string.w9v_entry_download) -> Icons.Outlined.FolderZip
        "保存字幕", ctx.getString(com.android.purebilibili.R.string.w9v_entry_save_subtitles) -> Icons.Outlined.Download
        "保存封面", ctx.getString(com.android.purebilibili.R.string.w9v_entry_save_cover) -> Icons.Outlined.Image
        "定时关闭", ctx.getString(com.android.purebilibili.R.string.w9v_entry_sleep_timer) -> Icons.Outlined.HourglassTop
        "播放地址", ctx.getString(com.android.purebilibili.R.string.w9v_entry_play_url) -> Icons.Outlined.Link
        "重载视频", ctx.getString(com.android.purebilibili.R.string.w9v_entry_reload) -> Icons.Outlined.Refresh
        "画质增强", ctx.getString(com.android.purebilibili.R.string.w9v_entry_enhancement) -> Icons.Outlined.StayCurrentLandscape
        "播放器音量", ctx.getString(com.android.purebilibili.R.string.w9v_entry_volume) -> Icons.Outlined.VolumeUp
        "画面变换", ctx.getString(com.android.purebilibili.R.string.w9v_entry_transform) -> Icons.Outlined.Flip
        "恢复默认", ctx.getString(com.android.purebilibili.R.string.w9v_reset_default) -> Icons.Outlined.Restore
        "CDN 设置", ctx.getString(com.android.purebilibili.R.string.w9v_entry_cdn) -> Icons.Outlined.Cloud
        "选择画质", ctx.getString(com.android.purebilibili.R.string.w9v_entry_quality) -> Icons.Outlined.PlayCircle
        "选择音质", ctx.getString(com.android.purebilibili.R.string.w9v_entry_audio_quality) -> Icons.Outlined.Album
        "首选编码格式", ctx.getString(com.android.purebilibili.R.string.w9v_entry_codec) -> Icons.Outlined.AvTimer
        "播完后行为", ctx.getString(com.android.purebilibili.R.string.w9v_entry_playback_order) -> Icons.Outlined.Repeat
        "弹幕列表", ctx.getString(com.android.purebilibili.R.string.w9v_danmaku_list_title) -> Icons.Outlined.Comment
        "字幕设置", ctx.getString(com.android.purebilibili.R.string.w9v_entry_subtitle_settings) -> Icons.Outlined.Subtitles
        "加载字幕", ctx.getString(com.android.purebilibili.R.string.w9v_entry_load_subtitles) -> Icons.Outlined.FileOpen
        "播放信息", ctx.getString(com.android.purebilibili.R.string.w9v_entry_playback_info) -> Icons.Outlined.Info
        "手势说明与开关", ctx.getString(com.android.purebilibili.R.string.w9v_gesture_guide_title) -> Icons.Outlined.TouchApp
        "左右滑动", ctx.getString(com.android.purebilibili.R.string.w9v_gesture_swipe_lr) -> Icons.Outlined.SwapHoriz
        "左侧上下滑动", ctx.getString(com.android.purebilibili.R.string.w9v_gesture_swipe_left_ud) -> Icons.Outlined.LightMode
        "右侧上下滑动", ctx.getString(com.android.purebilibili.R.string.w9v_gesture_swipe_right_ud) -> Icons.Outlined.VolumeUp
        "长按画面", ctx.getString(com.android.purebilibili.R.string.w9v_gesture_long_press) -> Icons.Outlined.Speed
        "双指缩放 / 调速", ctx.getString(com.android.purebilibili.R.string.w9v_gesture_pinch) -> Icons.Outlined.Fullscreen
        "底边上滑", ctx.getString(com.android.purebilibili.R.string.w9v_gesture_swipe_bottom_up) -> Icons.Outlined.ExpandLess
        "举报", ctx.getString(com.android.purebilibili.R.string.w9v_entry_report) -> Icons.Outlined.ErrorOutline
        FullscreenActionCountSettings.TITLE, ctx.getString(com.android.purebilibili.R.string.w9v_entry_action_counts) ->
            ImageVector.vectorResource(com.android.purebilibili.R.drawable.ic_settings_action_counts_24)
        com.android.purebilibili.core.store.FullscreenTopBarSettings.TITLE, ctx.getString(com.android.purebilibili.R.string.w9v_entry_top_bar_items) ->
            ImageVector.vectorResource(com.android.purebilibili.R.drawable.ms_widgets_24)
        PLAYER_MENU_EDITOR_TITLE, ctx.getString(com.android.purebilibili.R.string.w9v_menu_editor_title) ->
            ImageVector.vectorResource(com.android.purebilibili.R.drawable.ms_reorder_24)
        PLAYER_PLAYBACK_SETTINGS_TITLE, ctx.getString(com.android.purebilibili.R.string.w9v_entry_playback_settings) -> Icons.Outlined.Tune
        PLAYER_TOP_SHORTCUT_TITLE, ctx.getString(com.android.purebilibili.R.string.w9v_top_shortcut_title) -> Icons.Outlined.VerticalAlignTop
        PLAYER_QUALITY_PLACEMENT_TITLE, ctx.getString(com.android.purebilibili.R.string.w9v_entry_quality_placement) -> rememberAppQualityIcon()
        PLAYER_SPEED_PLACEMENT_TITLE, ctx.getString(com.android.purebilibili.R.string.w9v_entry_speed_placement),
        "播放倍速", ctx.getString(com.android.purebilibili.R.string.w9v_entry_speed) -> rememberAppSpeedIcon()
        "返回", ctx.getString(com.android.purebilibili.R.string.w9v_back) -> Icons.Outlined.ArrowBack
        else -> when {
            title.startsWith("长按倍速滑动调节") ||
                title.startsWith(ctx.getString(com.android.purebilibili.R.string.w9v_long_press_slide_prefix)) -> Icons.Outlined.Tune
            else -> Icons.Outlined.Settings
        }
    }
    val nativeMiuix = isMiuixNonGlassEnabled()
    val iconTint = if (nativeMiuix) AppContentColors.secondaryText() else MaterialTheme.colorScheme.onSurfaceVariant
    val leading: @Composable () -> Unit = {
        if (icon == null) {
            PiliPlusDanmakuSettingsIcon(size = 20.dp, tint = iconTint)
        } else {
            AppIcon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = iconTint)
        }
    }
    val rowModifier = Modifier.fillMaxWidth()
        .then(if (onClick != null) Modifier.appActionClickable(onClick = onClick) else Modifier)
    if (nativeMiuix) {
        AppListItem(
            modifier = rowModifier,
            headlineContent = { AppText(title) },
            supportingContent = subtitle?.takeIf { it.isNotBlank() }?.let { summary -> { AppText(summary) } },
            leadingContent = leading,
            trailingContent = trailing,
        )
        return
    }

    Row(
        modifier = rowModifier
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            if (!subtitle.isNullOrBlank()) Text(
                subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        trailing?.invoke()
    }
}

@Composable
internal fun PlayerSettingsPopupRow(
    title: String,
    current: String,
    options: List<String>,
    enabledOptions: List<Boolean> = List(options.size) { true },
    enabled: Boolean = true,
    onSelected: (Int) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    // 玻璃设置面板内展开选项，不再为内部行创建第二层玻璃弹窗。
    if (LocalPlayerGlassSettingsSurface.current) {
        val chevronRotation by animateFloatAsState(
            targetValue = if (expanded) 180f else 0f,
            label = "PlayerSettingsInlineChevron",
        )
        Column(Modifier.fillMaxWidth()) {
            PlayerSettingsRow(
                title = title,
                subtitle = current,
                trailing = {
                    AppIcon(
                        imageVector = Icons.Outlined.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(20.dp)
                            .graphicsLayer { rotationZ = chevronRotation },
                    )
                },
                onClick = if (enabled) ({ expanded = !expanded }) else null,
            )
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(Modifier.fillMaxWidth()) {
                    options.forEachIndexed { index, label ->
                        PlayerSettingsSelectionRow(
                            title = label,
                            selected = label == current,
                            enabled = enabled && enabledOptions.getOrElse(index) { true },
                            allowSelectedClick = true,
                            onClick = { expanded = false; if (label != current) onSelected(index) },
                        )
                    }
                }
            }
        }
        return
    }
    com.android.purebilibili.core.ui.components.AppGlassMenuAnchor(onOpen = { if (enabled) expanded = true }) {
        PlayerSettingsRow(title, current, onClick = if (enabled) ({ expanded = true }) else null)
        com.android.purebilibili.core.ui.components.AppDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            options.forEachIndexed { index, label ->
                com.android.purebilibili.core.ui.components.AppDropdownMenuItem(
                    text = { Text(label, style = MaterialTheme.typography.bodyMedium) },
                    enabled = enabled && enabledOptions.getOrElse(index) { true },
                    onClick = {
                        expanded = false
                        if (label != current) onSelected(index)
                    },
                    trailingIcon = if (label == current) ({ AppIcon(Icons.Outlined.Done, null) }) else null,
                )
            }
        }
    }
}

@Composable
internal fun PlayerSettingsSelectionRow(
    title: String,
    selected: Boolean,
    enabled: Boolean = true,
    subtitle: String? = null,
    allowSelectedClick: Boolean = false,
    onClick: () -> Unit,
) {
    val rowModifier = Modifier
        .fillMaxWidth()
        .appActionClickable(enabled = enabled) { if (!selected || allowSelectedClick) onClick() }
    if (LocalAppUiStyle.current == AppUiStyle.MIUIX) {
        AppListItem(
            modifier = rowModifier,
            headlineContent = {
                AppText(title, color = if (enabled) AppContentColors.primaryText() else AppContentColors.disabled())
            },
            supportingContent = subtitle?.let { summary -> { AppText(summary) } },
            trailingContent = if (selected) ({
                AppIcon(Icons.Outlined.Done, null, tint = AppContentColors.accent())
            }) else null,
        )
        return
    }
    ListItem(
        headlineContent = { Text(title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.38f)) },
        supportingContent = if (subtitle != null) ({ Text(subtitle, style = MaterialTheme.typography.bodySmall) }) else null,
        trailingContent = { if (selected) AppIcon(Icons.Outlined.Done, null, tint = MaterialTheme.colorScheme.primary) },
        modifier = rowModifier,
        // 玻璃容器接管时透出父容器；其他场景保留原生列表底色。
        colors = ListItemDefaults.colors(
            containerColor = if (LocalPlayerGlassSettingsSurface.current) Color.Transparent
            else MaterialTheme.colorScheme.surface,
        ),
    )
}

/** 播放器子菜单沿用普通菜单行的字号与留白，不使用全局设置的彩色图标底座。 */
@Composable
internal fun PlayerSettingsToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        AppSwitch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}
