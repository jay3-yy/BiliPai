package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.core.ui.components.AppTextButton as TextButton
import com.android.purebilibili.core.ui.components.AppSwitch as Switch
import com.android.purebilibili.core.ui.components.AppFilterChip as FilterChip
import com.android.purebilibili.core.ui.components.AppText as Text
import com.android.purebilibili.core.ui.components.AppIcon as Icon
import com.android.purebilibili.core.ui.components.AppListItem
import com.android.purebilibili.core.ui.components.AppNumberPicker
import com.android.purebilibili.core.ui.AppAlertDialog as AlertDialog

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Done
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.feature.audio.player.isCurrentlyLateNightForSleepSuggestion
import kotlinx.coroutines.launch
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

@Composable
internal fun PlayerSleepTimerSettings(
    minutes: Int?,
    onMinutesChange: (Int?) -> Unit,
    waitForCurrentVideoEnd: Boolean,
    onWaitForCurrentVideoEndChange: ((Boolean) -> Unit)?,
    exitApp: Boolean,
    onExitAppChange: ((Boolean) -> Unit)?,
    onPresetSelected: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fadeOutEnabled by remember(context) { SettingsManager.getSleepTimerFadeOutEnabled(context) }
        .collectAsStateWithLifecycle(
            initialValue = remember(context) { SettingsManager.getSleepTimerFadeOutEnabledSync(context) }
        )
    val fadeDurationSec by remember(context) { SettingsManager.getSleepTimerFadeDurationSec(context) }
        .collectAsStateWithLifecycle(
            initialValue = remember(context) { SettingsManager.getSleepTimerFadeDurationSecSync(context) }
        )
    val isLateNight = remember { isCurrentlyLateNightForSleepSuggestion() }
    var custom by remember { mutableStateOf(false) }
    val presets = remember(minutes) { resolvePlayerSleepTimerPresets(minutes) }
    Text(stringResource(R.string.w10v_sleep_timer), Modifier.fillMaxWidth().padding(16.dp), style = MaterialTheme.typography.titleSmall)
    if (isLateNight && onWaitForCurrentVideoEndChange != null && !waitForCurrentVideoEnd) {
        LateNightSleepSuggestionCard(
            onEnableAfterCurrent = {
                onWaitForCurrentVideoEndChange(true)
                onPresetSelected()
            },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
    }
    presets.forEach { value ->
        AppListItem(
            headlineContent = { Text(if (value == 0) stringResource(R.string.w10v_disable) else stringResource(R.string.w10v_minutes_spaced_fmt, value), style = MaterialTheme.typography.bodyMedium) },
            trailingContent = { if ((minutes ?: 0) == value) Icon(Icons.Outlined.Done, null, tint = MaterialTheme.colorScheme.primary) },
            modifier = Modifier.fillMaxWidth().clickable {
                onMinutesChange(value.takeIf { it > 0 }); onPresetSelected()
            },
        )
    }
    PlayerSettingsRow(stringResource(R.string.w10v_custom)) { custom = true }
    onWaitForCurrentVideoEndChange?.let { change ->
        AppListItem(
            headlineContent = { Text(stringResource(R.string.w10v_play_until_video_end), style = MaterialTheme.typography.bodyMedium) },
            supportingContent = { Text(stringResource(R.string.w10v_play_until_video_end_sub), style = MaterialTheme.typography.bodySmall) },
            trailingContent = { Switch(waitForCurrentVideoEnd, change) },
        )
    }
    SleepTimerFadePreferenceRow(
        fadeEnabled = fadeOutEnabled,
        onFadeEnabledChange = { enabled ->
            scope.launch { SettingsManager.setSleepTimerFadeOutEnabled(context, enabled) }
        },
        fadeDurationSec = fadeDurationSec,
        onFadeDurationSecChange = { seconds ->
            scope.launch { SettingsManager.setSleepTimerFadeDurationSec(context, seconds) }
        },
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
    onExitAppChange?.let { change ->
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FilterChip(!exitApp, { change(false) }, label = { Text(stringResource(R.string.w10v_pause_video)) })
            FilterChip(exitApp, { change(true) }, label = { Text(stringResource(R.string.w10v_exit_app)) })
        }
    }
    if (custom) {
        var hours by remember { mutableIntStateOf(((minutes ?: 0) / 60).coerceIn(0, 24)) }
        var remainder by remember { mutableIntStateOf(((minutes ?: 0) % 60).coerceIn(0, 59)) }
        AlertDialog(
            onDismissRequest = { custom = false },
            title = { Text(stringResource(R.string.w10v_custom_timer)) },
            text = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AppNumberPicker(
                        value = hours,
                        onValueChange = { hours = it },
                        modifier = Modifier.weight(1f),
                        range = 0..24,
                        label = stringResource(R.string.w10v_hour_label),
                    )
                    AppNumberPicker(
                        value = remainder,
                        onValueChange = { remainder = it },
                        modifier = Modifier.weight(1f),
                        range = 0..59,
                        label = stringResource(R.string.w10v_minute_label),
                    )
                }
            },
            dismissButton = { com.android.purebilibili.core.ui.AppDialogAction(onClick = { custom = false }) { Text(stringResource(R.string.w10v_cancel)) } },
            confirmButton = {
                com.android.purebilibili.core.ui.AppDialogAction(onClick = {
                    custom = false
                    onMinutesChange((hours * 60 + remainder).takeIf { it > 0 })
                }) { Text(stringResource(R.string.w10v_confirm_btn)) }
            },
        )
    }
}

