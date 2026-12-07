@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.android.purebilibili.feature.plugin

import com.android.purebilibili.core.plugin.BuiltinPluginIds

import com.android.purebilibili.core.ui.AppContentColors

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.plugin.formatClockHour
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppDropdownMenu
import com.android.purebilibili.core.ui.components.AppDropdownMenuItem
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppSlider
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppSwitchPreference
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EyeProtectionSettings(
    plugin: EyeProtectionPlugin,
    modifier: Modifier = Modifier
) {
    var uiConfig by remember { mutableStateOf(plugin.snapshotConfig()) }
    val isActive by plugin.isNightModeActive.collectAsStateWithLifecycle()
    val usageMinutes by plugin.usageMinutesFlow.collectAsStateWithLifecycle()
    val pluginEnabled = PluginManager.isEnabled(BuiltinPluginIds.EYE_PROTECTION)

    LaunchedEffect(Unit) {
        plugin.loadConfigSuspend()
        uiConfig = plugin.snapshotConfig()
    }
    DisposableEffect(Unit) {
        plugin.setSettingsPreviewEnabled(true)
        onDispose { plugin.setSettingsPreviewEnabled(false) }
    }

    fun updateConfig(newConfig: EyeProtectionConfig, refreshVisual: Boolean = true) {
        uiConfig = newConfig
        plugin.commitConfig(newConfig, refreshVisual)
    }

    val nextReminder = remember(
        usageMinutes,
        uiConfig.usageDurationMinutes,
        uiConfig.usageReminderEnabled,
        plugin.snoozeUntilMinute(),
        plugin.lastReminderMinute()
    ) {
        resolveMinutesUntilReminder(
            usageMinutes = usageMinutes,
            intervalMinutes = uiConfig.usageDurationMinutes,
            snoozeUntilMinute = plugin.snoozeUntilMinute(),
            reminderEnabled = uiConfig.usageReminderEnabled,
            lastReminderMinute = plugin.lastReminderMinute(),
        )
    }
    val status = remember(
        pluginEnabled,
        isActive,
        uiConfig,
        usageMinutes,
        nextReminder
    ) {
        resolveEyeProtectionStatusCopy(
            pluginEnabled = pluginEnabled,
            isActive = isActive,
            forceEnabled = uiConfig.forceEnabled,
            nightModeEnabled = uiConfig.nightModeEnabled,
            startHour = uiConfig.nightModeStartHour,
            endHour = uiConfig.nightModeEndHour,
            brightnessPercent = (uiConfig.brightnessLevel * 100).toInt(),
            warmPercent = (uiConfig.warmFilterStrength * 100).toInt(),
            usageMinutes = usageMinutes,
            reminderEnabled = uiConfig.usageReminderEnabled,
            nextReminderInMinutes = nextReminder
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        EyeProtectionStatusCard(status = status)

        Spacer(modifier = Modifier.height(8.dp))
        AppSwitchPreference(
            icon = Icons.Outlined.Lightbulb,
            title = stringResource(R.string.w15_eye_enable_now),
            subtitle = stringResource(R.string.w15_eye_enable_now_sub),
            checked = uiConfig.forceEnabled,
            onCheckedChange = { enabled ->
                updateConfig(uiConfig.copy(forceEnabled = enabled))
            },
            iconTint = MaterialTheme.colorScheme.tertiary
        )
        AppHorizontalDivider(
            modifier = Modifier.padding(start = 56.dp),
            color = AppSurfaceTokens.divider()
        )
        AppSwitchPreference(
            icon = Icons.Outlined.DarkMode,
            title = stringResource(R.string.w15_eye_sched_title),
            subtitle = stringResource(R.string.w15_eye_sched_sub_fmt, formatClockHour(uiConfig.nightModeStartHour), formatClockHour(uiConfig.nightModeEndHour)),
            checked = uiConfig.nightModeEnabled,
            onCheckedChange = { enabled ->
                updateConfig(uiConfig.copy(nightModeEnabled = enabled))
            }
        )
        if (uiConfig.nightModeEnabled) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 56.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TimePickerDropdown(
                    modifier = Modifier.weight(1f),
                    selectedHour = uiConfig.nightModeStartHour,
                    onHourSelected = { hour ->
                        updateConfig(uiConfig.copy(nightModeStartHour = hour))
                    },
                    label = stringResource(R.string.w15_eye_start)
                )
                TimePickerDropdown(
                    modifier = Modifier.weight(1f),
                    selectedHour = uiConfig.nightModeEndHour,
                    onHourSelected = { hour ->
                        updateConfig(uiConfig.copy(nightModeEndHour = hour))
                    },
                    label = stringResource(R.string.w15_eye_end)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            AppText(
                text = stringResource(R.string.w15_eye_fade_title),
                style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
                modifier = Modifier.padding(start = 56.dp)
            )
            AppText(
                text = stringResource(R.string.w15_eye_fade_sub),
                style = MaterialTheme.typography.bodySmall,
                color = AppSurfaceTokens.onSurfaceVariantSummary(),
                modifier = Modifier.padding(start = 56.dp, top = 4.dp, bottom = 8.dp)
            )
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 56.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(0 to stringResource(R.string.w15_off), 15 to stringResource(R.string.w15_min_15), 20 to stringResource(R.string.w15_min_20), 30 to stringResource(R.string.w15_min_30)).forEach { (minutes, label) ->
                    AppFilterChip(
                        selected = uiConfig.scheduleRampMinutes == minutes,
                        onClick = { updateConfig(uiConfig.copy(scheduleRampMinutes = minutes)) },
                        modifier = Modifier.defaultMinSize(minWidth = 84.dp),
                        label = {
                            AppText(
                                text = label,
                                maxLines = 1,
                                overflow = TextOverflow.Clip
                            )
                        }
                    )
                }
            }
        }

        AppHorizontalDivider(
            modifier = Modifier.padding(start = 56.dp, top = 12.dp),
            color = AppSurfaceTokens.divider()
        )
        AppSwitchPreference(
            icon = Icons.Outlined.Movie,
            title = stringResource(R.string.w15_eye_weaken_player),
            subtitle = stringResource(R.string.w15_eye_weaken_player_sub),
            checked = uiConfig.weakenDuringPlayback,
            onCheckedChange = { enabled ->
                updateConfig(uiConfig.copy(weakenDuringPlayback = enabled))
            }
        )
        AppSwitchPreference(
            icon = Icons.Outlined.Visibility,
            title = stringResource(R.string.w15_eye_toast_toggle),
            subtitle = stringResource(R.string.w15_eye_toast_toggle_sub),
            checked = uiConfig.showEffectHint,
            onCheckedChange = { enabled ->
                updateConfig(uiConfig.copy(showEffectHint = enabled), refreshVisual = false)
            }
        )

        AppHorizontalDivider(
            modifier = Modifier.padding(start = 56.dp),
            color = AppSurfaceTokens.divider()
        )
        AppSwitchPreference(
            icon = Icons.Outlined.Schedule,
            title = stringResource(R.string.w15_eye_care_reminders),
            subtitle = stringResource(R.string.w15_eye_care_reminders_sub),
            checked = uiConfig.usageReminderEnabled,
            onCheckedChange = { enabled ->
                updateConfig(uiConfig.copy(usageReminderEnabled = enabled), refreshVisual = false)
            },
            iconTint = MaterialTheme.colorScheme.secondary
        )
        if (uiConfig.usageReminderEnabled) {
            AppSwitchPreference(
                icon = Icons.Outlined.NotificationsNone,
                title = stringResource(R.string.w15_eye_night_only),
                subtitle = stringResource(R.string.w15_eye_night_only_sub),
                checked = uiConfig.remindOnlyDuringNight,
                onCheckedChange = { enabled ->
                    updateConfig(uiConfig.copy(remindOnlyDuringNight = enabled), refreshVisual = false)
                }
            )
            Spacer(modifier = Modifier.height(8.dp))
            ChipChoiceRow(
                title = stringResource(R.string.w15_eye_rem_freq),
                options = listOf(20, 30, 45, 60),
                selected = uiConfig.usageDurationMinutes,
                onSelect = { minutes ->
                    updateConfig(
                        plugin.persistSliderToPreset(uiConfig.copy(usageDurationMinutes = minutes)),
                        refreshVisual = false
                    )
                }
            )
            Spacer(modifier = Modifier.height(8.dp))
            ChipChoiceRow(
                title = stringResource(R.string.w15_eye_snooze_title),
                options = listOf(5, 10, 15, 20),
                selected = uiConfig.reminderSnoozeMinutes,
                onSelect = { minutes ->
                    updateConfig(
                        plugin.persistSliderToPreset(uiConfig.copy(reminderSnoozeMinutes = minutes)),
                        refreshVisual = false
                    )
                }
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        AppText(
            text = stringResource(R.string.w15_eye_care_intensity),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = AppContentColors.accent()
        )
        AppText(
            text = presetDescription(uiConfig.carePreset),
            style = MaterialTheme.typography.bodySmall,
            color = AppSurfaceTokens.onSurfaceVariantSummary(),
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
        )
        AppText(
            text = stringResource(R.string.w15_eye_preset_note),
            style = MaterialTheme.typography.bodySmall,
            color = AppSurfaceTokens.onSurfaceVariantSummary(),
            modifier = Modifier.padding(bottom = 8.dp)
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                EyeCarePreset.GENTLE to stringResource(R.string.w15_eye_preset_gentle),
                EyeCarePreset.BALANCED to stringResource(R.string.w15_eye_preset_balanced),
                EyeCarePreset.FOCUS to stringResource(R.string.w15_eye_preset_focus)
            ).forEach { (preset, label) ->
                AppFilterChip(
                    selected = uiConfig.carePreset == preset,
                    onClick = { updateConfig(plugin.applyPreset(uiConfig, preset)) },
                    label = {
                        AppText(text = label, maxLines = 1, overflow = TextOverflow.Clip)
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        AppText(
            text = stringResource(R.string.w15_eye_display_adj),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = AppContentColors.accent(),
            modifier = Modifier.padding(bottom = 4.dp)
        )
        AppText(
            text = stringResource(R.string.w15_eye_preview_note),
            style = MaterialTheme.typography.bodySmall,
            color = AppSurfaceTokens.onSurfaceVariantSummary(),
            modifier = Modifier.padding(bottom = 12.dp)
        )

        SliderRow(
            icon = Icons.Filled.LightMode,
            title = stringResource(R.string.w15_eye_brightness),
            valueLabel = "${(uiConfig.brightnessLevel * 100).toInt()}%",
            value = uiConfig.brightnessLevel,
            valueRange = 0.3f..1.0f,
            onValueChange = { value ->
                val next = plugin.persistSliderToPreset(uiConfig.copy(brightnessLevel = value))
                uiConfig = next
                plugin.commitConfig(next, refreshVisual = false)
                plugin.previewBrightness(value)
            },
            onValueChangeFinished = { plugin.commitConfig(uiConfig) }
        )
        SliderRow(
            icon = Icons.Outlined.LightMode,
            title = stringResource(R.string.w15_eye_warmth),
            valueLabel = "${(uiConfig.warmFilterStrength * 100).toInt()}%",
            value = uiConfig.warmFilterStrength,
            valueRange = 0f..0.5f,
            onValueChange = { value ->
                val next = plugin.persistSliderToPreset(uiConfig.copy(warmFilterStrength = value))
                uiConfig = next
                plugin.commitConfig(next, refreshVisual = false)
                plugin.previewWarmFilter(value)
            },
            onValueChangeFinished = { plugin.commitConfig(uiConfig) }
        )

        AppText(
            text = stringResource(R.string.w15_eye_overlay_note),
            style = MaterialTheme.typography.bodySmall,
            color = AppSurfaceTokens.onSurfaceVariantSummary(),
            modifier = Modifier.padding(top = 8.dp)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppIcon(
                imageVector = Icons.Outlined.FavoriteBorder,
                contentDescription = null,
                tint = AppContentColors.error(),
                modifier = Modifier.size(16.dp)
            )
            AppText(
                text = stringResource(R.string.w15_eye_motto),
                style = MaterialTheme.typography.bodySmall,
                color = AppSurfaceTokens.onSurfaceVariantSummary()
            )
        }
    }
}

@Composable
private fun EyeProtectionStatusCard(status: EyeProtectionStatusCopy) {
    val container = if (status.isActive) {
        MaterialTheme.colorScheme.surfaceContainerHighest
    } else {
        AppSurfaceTokens.cardContainer()
    }
    val content = AppContentColors.primaryText()
    AppSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = AppShapes.container(ContainerLevel.Card),
        color = container
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AppIcon(
                imageVector = if (status.isActive) Icons.Outlined.DarkMode else Icons.Outlined.AutoAwesome,
                contentDescription = null,
                tint = if (status.isActive) content else AppContentColors.accent(),
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                AppText(
                    text = status.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = content
                )
                AppText(
                    text = status.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = content.copy(alpha = 0.82f)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipChoiceRow(
    title: String,
    options: List<Int>,
    selected: Int,
    onSelect: (Int) -> Unit
) {
    AppText(
        text = title,
        style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
        modifier = Modifier.padding(start = 56.dp)
    )
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 56.dp, top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { minutes ->
            AppFilterChip(
                selected = selected == minutes,
                onClick = { onSelect(minutes) },
                modifier = Modifier.defaultMinSize(minWidth = 84.dp),
                label = {
                    AppText(
                        text = stringResource(R.string.w15_minutes_compact_fmt, minutes),
                        softWrap = false,
                        maxLines = 1,
                        overflow = TextOverflow.Clip
                    )
                }
            )
        }
    }
}

@Composable
private fun SliderRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(
                imageVector = icon,
                contentDescription = null,
                tint = AppContentColors.accent(),
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.padding(horizontal = 6.dp))
            AppText(title, style = MaterialTheme.typography.bodyLarge)
        }
        AppText(
            text = valueLabel,
            style = MaterialTheme.typography.bodyMedium,
            color = AppSurfaceTokens.onSurfaceVariantSummary()
        )
    }
    AppSlider(
        value = value,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        valueRange = valueRange,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun TimePickerDropdown(
    modifier: Modifier = Modifier,
    selectedHour: Int,
    onHourSelected: (Int) -> Unit,
    label: String
) {
    var expanded by remember { mutableStateOf(false) }
    if (com.android.purebilibili.core.theme.LocalAppUiStyle.current == com.android.purebilibili.core.theme.AppUiStyle.MATERIAL3) {
        AppOutlinedButton(onClick = { expanded = true }, modifier = modifier.fillMaxWidth()) {
            AppText("$label：${formatClockHour(selectedHour)}")
        }
        if (expanded) {
            val timeState = androidx.compose.material3.rememberTimePickerState(
                initialHour = selectedHour,
                initialMinute = 0,
                is24Hour = true,
            )
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { expanded = false },
                title = { AppText(label) },
                text = {
                    Column {
                        androidx.compose.material3.TimeInput(state = timeState)
                        AppText(stringResource(R.string.w15_eye_hourly_note))
                    }
                },
                confirmButton = {
                    com.android.purebilibili.core.ui.components.AppTextButton(
                        enabled = timeState.minute == 0,
                        onClick = { onHourSelected(timeState.hour); expanded = false },
                    ) { AppText(stringResource(R.string.w15_confirm)) }
                },
                dismissButton = {
                    com.android.purebilibili.core.ui.components.AppTextButton(onClick = { expanded = false }) { AppText(stringResource(R.string.w15_cancel)) }
                },
            )
        }
        return
    }
    com.android.purebilibili.core.ui.components.AppGlassMenuAnchor(modifier = modifier.fillMaxWidth(), onOpen = { expanded = true }) {
        AppOutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    AppText(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = AppSurfaceTokens.onSurfaceVariantSummary()
                    )
                    AppText(
                        text = formatClockHour(selectedHour),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                AppIcon(
                    imageVector = Icons.Outlined.Schedule,
                    contentDescription = null
                )
            }
        }
        AppDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.fillMaxWidth()
        ) {
            (0..23).forEach { hour ->
                AppDropdownMenuItem(
                    text = { AppText(formatClockHour(hour)) },
                    selected = hour == selectedHour,
                    trailingIcon = {
                        if (hour == selectedHour) {
                            AppText(
                                text = stringResource(R.string.w15_current),
                                style = MaterialTheme.typography.labelSmall,
                                color = AppContentColors.accent()
                            )
                        }
                    },
                    onClick = {
                        onHourSelected(hour)
                        expanded = false
                    }
                )
            }
        }
    }
}
