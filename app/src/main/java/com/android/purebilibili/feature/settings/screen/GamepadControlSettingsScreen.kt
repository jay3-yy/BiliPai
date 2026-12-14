@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.android.purebilibili.feature.settings

import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.input.gamepad.localizedControllerProfileBadgeLabel
import com.android.purebilibili.core.input.gamepad.localizedControllerProfileDisplayName
import com.android.purebilibili.core.input.gamepad.localizedCursorColorDisplayName
import com.android.purebilibili.core.input.gamepad.localizedCursorSizeDisplayName
import com.android.purebilibili.core.input.gamepad.localizedDescription
import com.android.purebilibili.core.input.gamepad.localizedGamepadKeyDisplayName
import com.android.purebilibili.core.input.gamepad.localizedTitle
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.input.gamepad.GamepadActionScope
import com.android.purebilibili.core.input.gamepad.GamepadActionSlot
import com.android.purebilibili.core.input.gamepad.GamepadConfig
import com.android.purebilibili.core.input.gamepad.GamepadControlEngine
import com.android.purebilibili.core.input.gamepad.GamepadControlMode
import com.android.purebilibili.core.input.gamepad.GamepadControllerProfile
import com.android.purebilibili.core.input.gamepad.GamepadCursorColorStyle
import com.android.purebilibili.core.input.gamepad.GamepadCursorSize
import com.android.purebilibili.core.input.gamepad.GamepadKeyCodes
import com.android.purebilibili.core.input.gamepad.applyCustomBinding
import com.android.purebilibili.core.input.gamepad.clearCustomBinding
import com.android.purebilibili.core.input.gamepad.controllerProfileBadgeLabel
import com.android.purebilibili.core.input.gamepad.controllerProfileDisplayName
import com.android.purebilibili.core.input.gamepad.cursorColorDisplayName
import com.android.purebilibili.core.input.gamepad.cursorSizeDisplayName
import com.android.purebilibili.core.input.gamepad.findConflictingSlot
import com.android.purebilibili.core.input.gamepad.formatGamepadKeyBadge
import com.android.purebilibili.core.input.gamepad.formatGamepadKeyDisplayName
import com.android.purebilibili.core.input.gamepad.formatTriggerPairLabels
import com.android.purebilibili.core.input.gamepad.isSlotCustomized
import com.android.purebilibili.core.input.gamepad.resetCustomBinding
import com.android.purebilibili.core.input.gamepad.resolveBoundKeyCode
import com.android.purebilibili.core.plugin.BuiltinPluginIds
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.animation.EntranceGroup
import com.android.purebilibili.core.ui.animation.entrance
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppPreferenceSectionTitle
import com.android.purebilibili.core.ui.components.AppSlider
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppSwitchPreference
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.resolveBottomSafeAreaPadding
import com.android.purebilibili.feature.plugin.GamepadControlPlugin
import com.android.purebilibili.feature.settings.ui.SettingsPageScaffold
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 设置独立模块：手柄控制。
 * 支持 Xbox / PlayStation (PS4/PS5) / Nintendo Switch / 通用手柄、隐藏下方提示栏、光标外观与自定义键位。
 */
@Composable
fun GamepadControlSettingsScreen(
    onBack: () -> Unit,
) {
    val contentBottomPadding = resolveBottomSafeAreaPadding(
        navigationBarsBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
        extraBottomPadding = 32.dp,
    )

    EntranceGroup {
        SettingsPageScaffold(
            title = settingsDestinationCopy(SettingsSearchTarget.GAMEPAD_CONTROL).title,
            onBack = onBack,
            backContentDescription = stringResource(R.string.w8s_action_back),
            bottomContentPadding = contentBottomPadding,
            lazyListContent = {
                item {
                    Box(
                        modifier = Modifier
                            .entrance()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        GamepadControlSettingsBody(
                            showMasterSwitch = true,
                        )
                    }
                }
            },
        )
    }
}

/**
 * 供「设置 → 手柄控制」与「插件中心 → 手柄控制」共用的配置主体，确保两端设置实时一致。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GamepadControlSettingsBody(
    showMasterSwitch: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uiConfig by GamepadControlEngine.configFlow.collectAsStateWithLifecycle()
    val uiState by GamepadControlEngine.uiState.collectAsStateWithLifecycle()
    val plugins by PluginManager.pluginsFlow.collectAsStateWithLifecycle()
    val pluginEnabled = remember(plugins, uiState.pluginEnabled) {
        plugins.firstOrNull { it.plugin.id == BuiltinPluginIds.GAMEPAD_CONTROL }?.enabled
            ?: uiState.pluginEnabled
    }

    var cursorSensitivityDraft by remember(uiConfig.cursorSensitivity) {
        mutableStateOf(uiConfig.cursorSensitivity)
    }
    var scrollSensitivityDraft by remember(uiConfig.scrollSensitivity) {
        mutableStateOf(uiConfig.scrollSensitivity)
    }
    var stickDeadzoneDraft by remember(uiConfig.stickDeadzone) {
        mutableStateOf(uiConfig.stickDeadzone)
    }
    var editingSlot by remember { mutableStateOf<GamepadActionSlot?>(null) }

    LaunchedEffect(Unit) {
        com.android.purebilibili.core.util.AnalyticsHelper.logScreenView("GamepadControlSettingsScreen")
        GamepadControlPlugin.loadPersistedConfig(context)
    }

    fun update(next: GamepadConfig) {
        GamepadControlPlugin.commitConfig(context, next)
    }

    val effectiveProfile = uiState.effectiveProfile
    val (ltLabel, rtLabel) = remember(effectiveProfile) { formatTriggerPairLabels(effectiveProfile) }

    val gamepadIcon = rememberSettingsSemanticIcon(SettingsIconRole.GAMEPAD_CONTROL)
    val swapIcon = rememberSettingsSemanticIcon(SettingsIconRole.NAV_ICON_CROSS_SCALE)
    val hideHudIcon = rememberSettingsSemanticIcon(SettingsIconRole.SPACE_PRIVACY_HIDDEN)
    val speedIcon = rememberSettingsSemanticIcon(SettingsIconRole.PLAYBACK_SPEED)
    val touchIcon = rememberSettingsSemanticIcon(SettingsIconRole.FULLSCREEN_GESTURE)
    val scrollSpeedIcon = rememberSettingsSemanticIcon(SettingsIconRole.DISPLAY_SCALE)
    val deadzoneIcon = rememberSettingsSemanticIcon(SettingsIconRole.THEME_LIGHT_CONTROL)
    val invertScrollIcon = rememberSettingsSemanticIcon(SettingsIconRole.FULLSCREEN_GESTURE_REVERSE)
    val playerIcon = rememberSettingsSemanticIcon(SettingsIconRole.PLAYBACK)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        // 1. 实时手柄连接状态、型号识别与摇杆/扳机测试仪（独立订阅高频遥测，不触发整页重组）
        GamepadStatusAndTesterCard(
            connected = uiState.connected,
            pluginEnabled = pluginEnabled,
            controllerName = uiState.controllerName,
            vendorId = uiState.controllerVendorId,
            productId = uiState.controllerProductId,
            detectedProfile = uiState.detectedProfile,
            effectiveProfile = effectiveProfile,
            activeMode = uiState.mode,
            gamepadIcon = gamepadIcon,
        )

        // 2. 总开关（在设置模块内直接联动内置插件启停）
        if (showMasterSwitch) {
            Spacer(modifier = Modifier.height(14.dp))
            GamepadSettingsCard {
                SettingsItemAnchor("gamepad.enabled") {
                    AppSwitchPreference(
                        icon = gamepadIcon,
                        title = stringResource(R.string.w8s_gp_enable_title),
                        subtitle = stringResource(
                            if (pluginEnabled) R.string.w8s_gp_enable_on_sub else R.string.w8s_gp_enable_off_sub
                        ),
                        checked = pluginEnabled,
                        onCheckedChange = { enabled ->
                            com.android.purebilibili.core.util.AnalyticsHelper.logSettingChange(
                                "gamepad_control",
                                enabled.toString(),
                            )
                            scope.launch {
                                PluginManager.setEnabled(BuiltinPluginIds.GAMEPAD_CONTROL, enabled)
                            }
                        },
                    )
                }
            }
        }

        // 3. 手柄型号与按键方案
        Spacer(modifier = Modifier.height(14.dp))
        AppPreferenceSectionTitle(stringResource(R.string.w8s_gp_sec_model))
        GamepadSettingsCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppText(
                    text = stringResource(R.string.w8s_gp_layout_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                AppText(
                    text = if (uiConfig.controllerProfileOverride == GamepadControllerProfile.AUTO) {
                        val detectedText = if (uiState.connected) {
                            stringResource(R.string.w8s_gp_detected_format, localizedControllerProfileBadgeLabel(uiState.detectedProfile))
                        } else {
                            stringResource(R.string.w8s_gp_detected_hint)
                        }
                        detectedText
                    } else {
                        stringResource(R.string.w8s_gp_fixed_profile_format, localizedControllerProfileDisplayName(uiConfig.controllerProfileOverride))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = AppSurfaceTokens.onSurfaceVariantSummary(),
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GamepadControllerProfile.entries.forEach { profile ->
                        AppFilterChip(
                            selected = uiConfig.controllerProfileOverride == profile,
                            onClick = { update(uiConfig.copy(controllerProfileOverride = profile)) },
                            label = {
                                AppText(
                                    text = localizedControllerProfileDisplayName(profile),
                                    maxLines = 1,
                                    overflow = TextOverflow.Clip,
                                )
                            },
                        )
                    }
                }
            }
            AppHorizontalDivider(color = AppSurfaceTokens.divider())
            SettingsItemAnchor("gamepad.swap_confirm_back") {
                AppSwitchPreference(
                    icon = swapIcon,
                    title = stringResource(R.string.w8s_gp_swap_ab_title),
                    subtitle = stringResource(when (effectiveProfile) {
                        GamepadControllerProfile.PLAYSTATION -> R.string.w8s_gp_swap_ab_ps
                        GamepadControllerProfile.SWITCH -> R.string.w8s_gp_swap_ab_switch
                        else -> R.string.w8s_gp_swap_ab_default
                    }),
                    checked = uiConfig.swapConfirmBack,
                    enabled = pluginEnabled,
                    onCheckedChange = { update(uiConfig.copy(swapConfirmBack = it)) },
                )
            }
            AppHorizontalDivider(color = AppSurfaceTokens.divider())
            SettingsItemAnchor("gamepad.auto_swap_switch") {
                AppSwitchPreference(
                    icon = gamepadIcon,
                    title = stringResource(R.string.w8s_gp_switch_auto_title),
                    subtitle = stringResource(R.string.w8s_gp_switch_auto_sub),
                    checked = uiConfig.autoSwapSwitchConfirmBack,
                    enabled = pluginEnabled,
                    onCheckedChange = { update(uiConfig.copy(autoSwapSwitchConfirmBack = it)) },
                )
            }
        }

        // 4. 提示栏与光标外观
        Spacer(modifier = Modifier.height(14.dp))
        AppPreferenceSectionTitle(stringResource(R.string.w8s_gp_sec_hud_cursor))
        GamepadSettingsCard {
            SettingsItemAnchor("gamepad.hide_bottom_key_hints") {
                AppSwitchPreference(
                    icon = hideHudIcon,
                    title = stringResource(R.string.w8s_gp_hide_hud_title),
                    subtitle = stringResource(
                        if (!uiConfig.showLegendHud) R.string.w8s_gp_hide_hud_on_sub else R.string.w8s_gp_hide_hud_off_sub
                    ),
                    checked = !uiConfig.showLegendHud,
                    enabled = pluginEnabled,
                    onCheckedChange = { hide -> update(uiConfig.copy(showLegendHud = !hide)) },
                )
            }
            AppHorizontalDivider(color = AppSurfaceTokens.divider())
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppText(
                    text = stringResource(R.string.w8s_gp_cursor_size_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GamepadCursorSize.entries.forEach { size ->
                        AppFilterChip(
                            selected = uiConfig.cursorSize == size,
                            onClick = { update(uiConfig.copy(cursorSize = size)) },
                            label = {
                                AppText(
                                    text = localizedCursorSizeDisplayName(size),
                                    maxLines = 1,
                                    overflow = TextOverflow.Clip,
                                )
                            },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                AppText(
                    text = stringResource(R.string.w8s_gp_cursor_color_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GamepadCursorColorStyle.entries.forEach { colorStyle ->
                        AppFilterChip(
                            selected = uiConfig.cursorColorStyle == colorStyle,
                            onClick = { update(uiConfig.copy(cursorColorStyle = colorStyle)) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(cursorPreviewSwatchColor(colorStyle))
                                        .border(0.6.dp, Color.Gray.copy(alpha = 0.5f), CircleShape),
                                )
                            },
                            label = {
                                AppText(
                                    text = localizedCursorColorDisplayName(colorStyle),
                                    maxLines = 1,
                                    overflow = TextOverflow.Clip,
                                )
                            },
                        )
                    }
                }
            }
            AppHorizontalDivider(color = AppSurfaceTokens.divider())
            SettingsItemAnchor("gamepad.hover_highlight") {
                AppSwitchPreference(
                    icon = speedIcon,
                    title = stringResource(R.string.w8s_gp_cursor_hover_title),
                    subtitle = stringResource(R.string.w8s_gp_cursor_hover_sub),
                    checked = uiConfig.hoverHighlightEnabled,
                    enabled = pluginEnabled,
                    onCheckedChange = { update(uiConfig.copy(hoverHighlightEnabled = it)) },
                )
            }
            AppHorizontalDivider(color = AppSurfaceTokens.divider())
            SettingsItemAnchor("gamepad.auto_hide_cursor") {
                AppSwitchPreference(
                    icon = touchIcon,
                    title = stringResource(R.string.w8s_gp_cursor_autohide_title),
                    subtitle = stringResource(R.string.w8s_gp_cursor_autohide_sub),
                    checked = uiConfig.autoHideCursor,
                    enabled = pluginEnabled,
                    onCheckedChange = {
                        update(uiConfig.copy(autoHideCursor = it, hideCursorOnTouch = it))
                    },
                )
            }
        }

        // 5. 操控模式与摇杆手感
        Spacer(modifier = Modifier.height(14.dp))
        AppPreferenceSectionTitle(stringResource(R.string.w8s_gp_sec_mode_stick))
        GamepadSettingsCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppText(
                    text = stringResource(R.string.w8s_gp_default_mode_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                AppText(
                    text = "随时可按 ${
                        formatGamepadKeyBadge(
                            resolveBoundKeyCode(uiConfig, GamepadActionSlot.TOGGLE_MODE, effectiveProfile),
                            effectiveProfile,
                        )
                    } 键在两种模式之间一键切换。",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppSurfaceTokens.onSurfaceVariantSummary(),
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        GamepadControlMode.CURSOR to stringResource(R.string.w8s_gp_mode_cursor_opt),
                        GamepadControlMode.FOCUS to stringResource(R.string.w8s_gp_mode_focus_opt),
                    ).forEach { (mode, label) ->
                        AppFilterChip(
                            selected = uiConfig.defaultMode == mode,
                            onClick = { update(uiConfig.copy(defaultMode = mode)) },
                            label = { AppText(text = label, maxLines = 1, overflow = TextOverflow.Clip) },
                        )
                    }
                }
            }
            AppHorizontalDivider(color = AppSurfaceTokens.divider())
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                GamepadSliderRow(
                    icon = gamepadIcon,
                    title = stringResource(R.string.w8s_gp_left_stick_sens),
                    valueLabel = "${(cursorSensitivityDraft * 100).roundToInt()}%",
                    value = cursorSensitivityDraft,
                    valueRange = 0.5f..2.2f,
                    onValueChange = { cursorSensitivityDraft = it },
                    onValueChangeFinished = { update(uiConfig.copy(cursorSensitivity = cursorSensitivityDraft)) },
                )
                GamepadSliderRow(
                    icon = scrollSpeedIcon,
                    title = stringResource(R.string.w8s_gp_right_stick_scroll),
                    valueLabel = "${(scrollSensitivityDraft * 100).roundToInt()}%",
                    value = scrollSensitivityDraft,
                    valueRange = 0.5f..2.2f,
                    onValueChange = { scrollSensitivityDraft = it },
                    onValueChangeFinished = { update(uiConfig.copy(scrollSensitivity = scrollSensitivityDraft)) },
                )
                GamepadSliderRow(
                    icon = deadzoneIcon,
                    title = stringResource(R.string.w8s_gp_stick_deadzone),
                    valueLabel = "${(stickDeadzoneDraft * 100).roundToInt()}%",
                    value = stickDeadzoneDraft,
                    valueRange = 0.08f..0.32f,
                    onValueChange = { stickDeadzoneDraft = it },
                    onValueChangeFinished = { update(uiConfig.copy(stickDeadzone = stickDeadzoneDraft)) },
                )
            }
            AppHorizontalDivider(color = AppSurfaceTokens.divider())
            SettingsItemAnchor("gamepad.invert_scroll") {
                AppSwitchPreference(
                    icon = invertScrollIcon,
                    title = stringResource(R.string.w8s_gp_invert_right_y_title),
                    subtitle = stringResource(R.string.w8s_gp_invert_right_y_sub),
                    checked = uiConfig.invertRightStickScroll,
                    onCheckedChange = { update(uiConfig.copy(invertRightStickScroll = it)) },
                )
            }
        }

        // 6. 视频播放操控
        Spacer(modifier = Modifier.height(14.dp))
        AppPreferenceSectionTitle(stringResource(R.string.w8s_gp_sec_player))
        GamepadSettingsCard {
            SettingsItemAnchor("gamepad.player_shortcuts") {
                AppSwitchPreference(
                    icon = playerIcon,
                    title = stringResource(R.string.w8s_gp_player_shortcuts_title),
                    subtitle = stringResource(R.string.w8s_gp_player_shortcuts_sub),
                    checked = uiConfig.playerShortcutsEnabled,
                    onCheckedChange = { update(uiConfig.copy(playerShortcutsEnabled = it)) },
                )
            }
            AppHorizontalDivider(color = AppSurfaceTokens.divider())
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppText(
                    text = stringResource(R.string.w8s_gp_rt_boost_title, rtLabel),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(1.5f, 2.0f, 2.5f, 3.0f).forEach { speed ->
                        AppFilterChip(
                            selected = abs(uiConfig.rtBoostSpeed - speed) < 0.05f,
                            onClick = { update(uiConfig.copy(rtBoostSpeed = speed)) },
                            label = { AppText(text = "${speed}x", maxLines = 1, overflow = TextOverflow.Clip) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                AppText(
                    text = stringResource(R.string.w8s_gp_seek_step_title, ltLabel),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(5, 10, 15, 30).forEach { seconds ->
                        AppFilterChip(
                            selected = uiConfig.seekStepSeconds == seconds,
                            onClick = { update(uiConfig.copy(seekStepSeconds = seconds)) },
                            label = { AppText(text = stringResource(R.string.w8s_gp_seconds_format, seconds), maxLines = 1, overflow = TextOverflow.Clip) },
                        )
                    }
                }
            }
        }

        // 7. 自定义键位（按作用域分组）
        Spacer(modifier = Modifier.height(14.dp))
        AppPreferenceSectionTitle(stringResource(R.string.w8s_gp_sec_mapping))
        AppText(
            text = stringResource(R.string.w8s_gp_mapping_hint),
            style = MaterialTheme.typography.bodySmall,
            color = AppSurfaceTokens.onSurfaceVariantSummary(),
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
        )

        GamepadKeyBindingScopeSection(
            groupTitle = stringResource(R.string.w8s_gp_group_global),
            slots = GamepadActionSlot.entries.filter { it.scope == GamepadActionScope.GLOBAL },
            config = uiConfig,
            effectiveProfile = effectiveProfile,
            onSlotClick = { editingSlot = it },
        )
        Spacer(modifier = Modifier.height(10.dp))
        GamepadKeyBindingScopeSection(
            groupTitle = stringResource(R.string.w8s_gp_group_browsing),
            slots = GamepadActionSlot.entries.filter { it.scope == GamepadActionScope.BROWSING },
            config = uiConfig,
            effectiveProfile = effectiveProfile,
            onSlotClick = { editingSlot = it },
        )
        Spacer(modifier = Modifier.height(10.dp))
        GamepadKeyBindingScopeSection(
            groupTitle = stringResource(R.string.w8s_gp_group_player),
            slots = GamepadActionSlot.entries.filter { it.scope == GamepadActionScope.PLAYER },
            config = uiConfig,
            effectiveProfile = effectiveProfile,
            onSlotClick = { editingSlot = it },
        )

        Spacer(modifier = Modifier.height(14.dp))
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (uiConfig.customBindings.isNotEmpty()) {
                AppOutlinedButton(
                    onClick = { update(uiConfig.copy(customBindings = emptyMap())) },
                ) {
                    AppText(stringResource(R.string.w8s_gp_restore_defaults))
                }
            }
            AppOutlinedButton(
                onClick = { update(GamepadConfig()) },
            ) {
                AppText(stringResource(R.string.w8s_gp_reset_all))
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }

    editingSlot?.let { slot ->
        GamepadKeyCaptureDialog(
            slot = slot,
            config = uiConfig,
            effectiveProfile = effectiveProfile,
            onDismiss = { editingSlot = null },
            onSave = { keyCode ->
                editingSlot = null
                update(applyCustomBinding(uiConfig, slot, keyCode, effectiveProfile))
            },
            onResetSlot = {
                editingSlot = null
                update(resetCustomBinding(uiConfig, slot))
            },
            onUnbindSlot = {
                editingSlot = null
                update(clearCustomBinding(uiConfig, slot, effectiveProfile))
            },
        )
    }
}

@Composable
private fun GamepadSettingsCard(
    content: @Composable () -> Unit,
) {
    AppSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = AppShapes.container(ContainerLevel.Card),
        color = AppSurfaceTokens.cardContainer(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

@Composable
private fun GamepadKeyBindingScopeSection(
    groupTitle: String,
    slots: List<GamepadActionSlot>,
    config: GamepadConfig,
    effectiveProfile: GamepadControllerProfile,
    onSlotClick: (GamepadActionSlot) -> Unit,
) {
    GamepadSettingsCard {
        AppText(
            text = groupTitle,
            style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
            fontWeight = FontWeight.SemiBold,
            color = AppContentColors.accent(),
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
        )
        slots.forEachIndexed { index, slot ->
            val boundCode = resolveBoundKeyCode(config, slot, effectiveProfile)
            val customized = isSlotCustomized(config, slot, effectiveProfile)
            val badge = formatGamepadKeyBadge(boundCode, effectiveProfile)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSlotClick(slot) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    AppText(
                        text = slot.localizedTitle(),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = AppContentColors.primaryText(),
                    )
                    AppText(
                        text = slot.localizedDescription(),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppSurfaceTokens.onSurfaceVariantSummary(),
                    )
                }
                Spacer(modifier = Modifier.width(AppSpacingTokens.Medium))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (customized) {
                                AppContentColors.accent().copy(alpha = 0.14f)
                            } else {
                                AppSurfaceTokens.surfaceContainer()
                            },
                        )
                        .border(
                            width = 0.8.dp,
                            color = if (customized) {
                                AppContentColors.accent().copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                            },
                            shape = RoundedCornerShape(8.dp),
                        )
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    AppText(
                        text = if (customized) stringResource(R.string.w8s_gp_badge_customized, badge) else badge,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (customized) {
                            AppContentColors.accent()
                        } else if (boundCode == GamepadKeyCodes.UNBOUND) {
                            AppContentColors.secondaryText()
                        } else {
                            AppContentColors.primaryText()
                        },
                    )
                }
            }
            if (index != slots.lastIndex) {
                AppHorizontalDivider(
                    modifier = Modifier.padding(start = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                    thickness = 0.5.dp,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GamepadKeyCaptureDialog(
    slot: GamepadActionSlot,
    config: GamepadConfig,
    effectiveProfile: GamepadControllerProfile,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit,
    onResetSlot: () -> Unit,
    onUnbindSlot: () -> Unit,
) {
    var capturedKeyCode by remember(slot) { mutableStateOf<Int?>(null) }
    val currentKeyCode = resolveBoundKeyCode(config, slot, effectiveProfile)
    val isCustomized = isSlotCustomized(config, slot, effectiveProfile)
    val conflictSlot = capturedKeyCode?.let { findConflictingSlot(config, slot, it, effectiveProfile) }

    DisposableEffect(slot) {
        GamepadControlEngine.startKeyCapture(slot) { keyCode ->
            capturedKeyCode = keyCode
        }
        onDispose {
            GamepadControlEngine.stopKeyCapture()
        }
    }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(stringResource(R.string.w8s_gp_dialog_title_format, slot.localizedTitle())) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AppText(
                    text = stringResource(R.string.w8s_gp_dialog_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .clip(AppShapes.container(ContainerLevel.Field))
                        .background(AppSurfaceTokens.surfaceContainer())
                        .border(
                            width = 1.5.dp,
                            color = AppContentColors.accent(),
                            shape = AppShapes.container(ContainerLevel.Field),
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val text = capturedKeyCode?.let {
                        stringResource(R.string.w8s_gp_dialog_captured, localizedGamepadKeyDisplayName(it, effectiveProfile))
                    } ?: stringResource(R.string.w8s_gp_dialog_current, localizedGamepadKeyDisplayName(currentKeyCode, effectiveProfile))
                    AppText(
                        text = text,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = AppContentColors.primaryText(),
                        textAlign = TextAlign.Center,
                    )
                }

                if (conflictSlot != null) {
                    AppText(
                        text = stringResource(R.string.w8s_gp_dialog_conflict, conflictSlot.localizedTitle()),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.accent(),
                    )
                }

                AppText(
                    text = stringResource(R.string.w8s_gp_dialog_manual_pick, localizedControllerProfileBadgeLabel(effectiveProfile)),
                    style = MaterialTheme.typography.labelMedium,
                    color = AppContentColors.secondaryText(),
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    GamepadKeyCodes.COMMON_BINDABLE_KEYS.forEach { keyCode ->
                        val selected = (capturedKeyCode ?: currentKeyCode) == keyCode
                        AppFilterChip(
                            selected = selected,
                            onClick = { capturedKeyCode = keyCode },
                            label = {
                                AppText(
                                    text = formatGamepadKeyBadge(keyCode, effectiveProfile),
                                    maxLines = 1,
                                    overflow = TextOverflow.Clip,
                                )
                            },
                        )
                    }
                }
            }
        },
        confirmButton = {
            com.android.purebilibili.core.ui.AppDialogAction(
                enabled = capturedKeyCode != null,
                onClick = { capturedKeyCode?.let(onSave) },
            ) {
                AppText(stringResource(R.string.w8s_action_save))
            }
        },
        dismissButton = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (slot.allowUnbind && currentKeyCode != GamepadKeyCodes.UNBOUND) {
                    com.android.purebilibili.core.ui.AppDialogAction(
                        onClick = onUnbindSlot,
                        modifier = Modifier.weight(1f),
                    ) {
                        AppText(stringResource(R.string.w8s_gp_unbind))
                    }
                }
                if (isCustomized) {
                    com.android.purebilibili.core.ui.AppDialogAction(
                        onClick = onResetSlot,
                        modifier = Modifier.weight(1f),
                    ) {
                        AppText(stringResource(R.string.w8s_gp_default_btn))
                    }
                }
                com.android.purebilibili.core.ui.AppDialogAction(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                ) {
                    AppText(stringResource(R.string.w8s_action_cancel))
                }
            }
        },
    )
}

@Composable
private fun GamepadStatusAndTesterCard(
    connected: Boolean,
    pluginEnabled: Boolean,
    controllerName: String?,
    vendorId: Int,
    productId: Int,
    detectedProfile: GamepadControllerProfile,
    effectiveProfile: GamepadControllerProfile,
    activeMode: GamepadControlMode,
    gamepadIcon: ImageVector,
) {
    val telemetry by GamepadControlEngine.telemetry.collectAsStateWithLifecycle()
    val accent = AppContentColors.accent()
    val container = if (connected && pluginEnabled) {
        MaterialTheme.colorScheme.surfaceContainerHighest
    } else {
        AppSurfaceTokens.cardContainer()
    }
    val (ltLabel, rtLabel) = remember(effectiveProfile) { formatTriggerPairLabels(effectiveProfile) }

    AppSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = AppShapes.container(ContainerLevel.Card),
        color = container,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AppIcon(
                    imageVector = gamepadIcon,
                    contentDescription = null,
                    tint = if (connected && pluginEnabled) accent else AppSurfaceTokens.onSurfaceVariantSummary(),
                    modifier = Modifier.size(26.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppText(
                            text = if (connected) {
                                controllerName ?: stringResource(R.string.w8s_gp_connected_fallback)
                            } else {
                                stringResource(R.string.w8s_gp_disconnected_title)
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (connected) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(accent.copy(alpha = 0.16f))
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                AppText(
                                    text = localizedControllerProfileBadgeLabel(detectedProfile),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = accent,
                                )
                            }
                        }
                    }
                    val subtitle = if (connected) {
                        val modeLabel = stringResource(if (activeMode == GamepadControlMode.CURSOR) R.string.w8s_gp_mode_cursor else R.string.w8s_gp_mode_focus)
                        val idInfo = if (vendorId != 0 || productId != 0) {
                            " · ID ${vendorId.toString(16).uppercase().padStart(4, '0')}:${
                                productId.toString(16).uppercase().padStart(4, '0')
                            }"
                        } else {
                            ""
                        }
                        val statusPrefix = if (pluginEnabled) modeLabel else stringResource(R.string.w8s_gp_paused_hint)
                        val lastLabel = telemetry.lastButtonLabel.ifBlank { stringResource(R.string.w8s_gp_waiting_input) }
                        stringResource(R.string.w8s_gp_telemetry_format, statusPrefix, lastLabel, idInfo)
                    } else {
                        stringResource(R.string.w8s_gp_support_summary)
                    }
                    AppText(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppSurfaceTokens.onSurfaceVariantSummary(),
                    )
                }
            }

            if (connected) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StickPreviewDial(label = stringResource(R.string.w8s_gp_stick_left), x = telemetry.leftX, y = telemetry.leftY, accent = accent)
                    TriggerPreviewBars(
                        ltLabel = ltLabel,
                        rtLabel = rtLabel,
                        ltValue = telemetry.leftTrigger,
                        rtValue = telemetry.rightTrigger,
                        accent = accent,
                    )
                    StickPreviewDial(label = stringResource(R.string.w8s_gp_stick_right), x = telemetry.rightX, y = telemetry.rightY, accent = accent)
                }
            }
        }
    }
}

@Composable
private fun TriggerPreviewBars(
    ltLabel: String,
    rtLabel: String,
    ltValue: Float,
    rtValue: Float,
    accent: Color,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.width(86.dp),
    ) {
        SingleTriggerBar(label = ltLabel, value = ltValue, accent = accent)
        SingleTriggerBar(label = rtLabel, value = rtValue, accent = accent)
    }
}

@Composable
private fun SingleTriggerBar(
    label: String,
    value: Float,
    accent: Color,
) {
    val clamped = value.coerceIn(0f, 1f)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            AppText(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = AppSurfaceTokens.onSurfaceVariantSummary(),
            )
            AppText(
                text = "${(clamped * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = AppSurfaceTokens.onSurfaceVariantSummary(),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(accent.copy(alpha = 0.16f)),
        ) {
            if (clamped > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(clamped)
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(accent),
                )
            }
        }
    }
}

@Composable
private fun StickPreviewDial(
    label: String,
    x: Float,
    y: Float,
    accent: Color,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Canvas(modifier = Modifier.size(56.dp)) {
            val radius = size.minDimension / 2f - 4.dp.toPx()
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                color = accent.copy(alpha = 0.25f),
                radius = radius,
                center = center,
                style = Stroke(width = 1.5.dp.toPx()),
            )
            val dotCenter = Offset(
                x = center.x + x * (radius - 6.dp.toPx()),
                y = center.y + y * (radius - 6.dp.toPx()),
            )
            drawCircle(
                color = accent,
                radius = 5.5.dp.toPx(),
                center = dotCenter,
            )
        }
        AppText(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = AppSurfaceTokens.onSurfaceVariantSummary(),
        )
    }
}

@Composable
private fun GamepadSliderRow(
    icon: ImageVector,
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AppIcon(
                imageVector = icon,
                contentDescription = null,
                tint = AppContentColors.accent(),
                modifier = Modifier.size(20.dp),
            )
            AppText(title, style = MaterialTheme.typography.bodyLarge)
        }
        AppText(
            text = valueLabel,
            style = MaterialTheme.typography.bodyMedium,
            color = AppSurfaceTokens.onSurfaceVariantSummary(),
        )
    }
    AppSlider(
        value = value,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        valueRange = valueRange,
        modifier = Modifier.fillMaxWidth(),
    )
}

private fun cursorPreviewSwatchColor(style: GamepadCursorColorStyle): Color = when (style) {
    GamepadCursorColorStyle.CLASSIC_WHITE -> Color.White
    GamepadCursorColorStyle.BILI_PINK -> Color(0xFFFB7299)
    GamepadCursorColorStyle.CYAN -> Color(0xFF38BDF8)
    GamepadCursorColorStyle.GOLD -> Color(0xFFFACC15)
}
