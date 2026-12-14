package com.android.purebilibili.feature.video.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.player.audio.BLUETOOTH_AV_SYNC_MAX_OFFSET_MS
import com.android.purebilibili.core.player.audio.BLUETOOTH_AV_SYNC_MIN_OFFSET_MS
import com.android.purebilibili.core.player.audio.BLUETOOTH_AV_SYNC_STEP_MS
import com.android.purebilibili.core.player.audio.BluetoothMediaButtonBehavior
import com.android.purebilibili.core.player.audio.PlayerAudioEffectPreset
import com.android.purebilibili.core.player.audio.clampBluetoothAvSyncOffsetMs
import com.android.purebilibili.core.player.audio.formatBluetoothAvSyncOffsetLabel
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import com.android.purebilibili.core.ui.components.AppRadioButton
import com.android.purebilibili.core.ui.components.AppSlider
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppSwitch
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppDialogAction

/**
 * 播放器与「听视频」独立音乐页共用的音量、硬件音效与蓝牙耳机体验弹窗。
 */
@Composable
internal fun PlayerAudioBluetoothDialog(
    playerVolume: Float,
    onPlayerVolumeChange: ((Float) -> Unit)?,
    audioEffectPreset: PlayerAudioEffectPreset,
    onAudioEffectPresetChange: ((PlayerAudioEffectPreset) -> Unit)?,
    spatialAudioBadge: String?,
    audioOutputBadge: String?,
    monoAudioEnabled: Boolean,
    onMonoAudioEnabledChange: ((Boolean) -> Unit)?,
    bluetoothSafeGainEnabled: Boolean,
    onBluetoothSafeGainEnabledChange: ((Boolean) -> Unit)?,
    bluetoothDisconnectRewindEnabled: Boolean,
    onBluetoothDisconnectRewindEnabledChange: ((Boolean) -> Unit)?,
    bluetoothHeadphoneHiResPolicyEnabled: Boolean,
    onBluetoothHeadphoneHiResPolicyEnabledChange: ((Boolean) -> Unit)?,
    bluetoothMediaButtonBehavior: BluetoothMediaButtonBehavior,
    onBluetoothMediaButtonBehaviorChange: ((BluetoothMediaButtonBehavior) -> Unit)?,
    audioSyncOffsetMs: Int,
    onAudioSyncOffsetMsChange: ((Int) -> Unit)?,
    onDismiss: () -> Unit,
    audioEffectUnavailableReason: String? = null,
) {
    val initialVolume = remember { playerVolume.coerceIn(1f, 3f) }
    val initialPreset = remember { audioEffectPreset }
    val initialMonoAudio = remember { monoAudioEnabled }
    val initialSafeGain = remember { bluetoothSafeGainEnabled }
    val initialDisconnectRewind = remember { bluetoothDisconnectRewindEnabled }
    val initialHeadphoneHiResPolicy = remember { bluetoothHeadphoneHiResPolicyEnabled }
    val initialMediaButtonBehavior = remember { bluetoothMediaButtonBehavior }
    val initialSyncOffsetMs = remember { clampBluetoothAvSyncOffsetMs(audioSyncOffsetMs) }
    var draftVolume by remember { mutableFloatStateOf(initialVolume) }
    var draftPreset by remember { mutableStateOf(initialPreset) }
    var draftMonoAudio by remember { mutableStateOf(initialMonoAudio) }
    var draftSafeGain by remember { mutableStateOf(initialSafeGain) }
    var draftDisconnectRewind by remember { mutableStateOf(initialDisconnectRewind) }
    var draftHeadphoneHiResPolicy by remember { mutableStateOf(initialHeadphoneHiResPolicy) }
    var draftMediaButtonBehavior by remember { mutableStateOf(initialMediaButtonBehavior) }
    var draftSyncOffsetMs by remember { mutableIntStateOf(initialSyncOffsetMs) }
    var showAvSyncCalibrator by remember { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(playerVolume) {
        if (playerVolume < draftVolume && playerVolume < initialVolume) draftVolume = playerVolume
    }
    if (showAvSyncCalibrator) {
        BluetoothAvSyncCalibratorDialog(
            deviceBadge = audioOutputBadge,
            initialOffsetMs = draftSyncOffsetMs,
            onApplyOffsetMs = { calibratedMs -> draftSyncOffsetMs = calibratedMs },
            onDismiss = { showAvSyncCalibrator = false },
        )
    }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(stringResource(R.string.w10v_audio_vol_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!audioOutputBadge.isNullOrBlank() || !spatialAudioBadge.isNullOrBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (!audioOutputBadge.isNullOrBlank()) {
                            AppSurface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ) {
                                AppText(
                                    text = stringResource(R.string.w10v_current_output_fmt, audioOutputBadge),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                        if (!spatialAudioBadge.isNullOrBlank()) {
                            AppSurface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                            ) {
                                AppText(
                                    text = spatialAudioBadge,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                }
                if (audioEffectUnavailableReason != null) {
                    AppText(audioEffectUnavailableReason, style = MaterialTheme.typography.bodySmall)
                }
                if (onPlayerVolumeChange != null) {
                    AppText(stringResource(R.string.w10v_volume_gain_fmt, (draftVolume * 100).toInt()))
                    AppSlider(draftVolume, { draftVolume = it }, valueRange = 1f..3f, steps = 39)
                }
                if (onAudioEffectPresetChange != null) {
                    AppText(
                        text = stringResource(R.string.w10v_hw_eq_desc),
                        style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
                    )
                    PlayerAudioEffectPreset.entries.forEach { preset ->
                        val selected = draftPreset == preset
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else Color.Transparent
                                )
                                .clickable { draftPreset = preset }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                AppText(
                                    text = preset.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                )
                                AppText(
                                    text = preset.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            AppRadioButton(
                                selected = selected,
                                onClick = { draftPreset = preset },
                            )
                        }
                    }
                }
                if (onMonoAudioEnabledChange != null ||
                    onBluetoothSafeGainEnabledChange != null ||
                    onBluetoothDisconnectRewindEnabledChange != null ||
                    onBluetoothHeadphoneHiResPolicyEnabledChange != null ||
                    onBluetoothMediaButtonBehaviorChange != null ||
                    onAudioSyncOffsetMsChange != null
                ) {
                    AppHorizontalDivider()
                    AppText(
                        text = stringResource(R.string.w10v_bt_headphone_exp),
                        style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
                    )
                    if (onAudioSyncOffsetMsChange != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                AppText(stringResource(R.string.w10v_av_sync_per_device), style = MaterialTheme.typography.bodyMedium)
                                AppText(
                                    text = formatBluetoothAvSyncOffsetLabel(draftSyncOffsetMs),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AppTextButton(onClick = { showAvSyncCalibrator = true }) {
                                    AppText(stringResource(R.string.w10v_beat_calibrate))
                                }
                                if (draftSyncOffsetMs != 0) {
                                    AppTextButton(onClick = { draftSyncOffsetMs = 0 }) {
                                        AppText(stringResource(R.string.w10v_reset))
                                    }
                                }
                            }
                        }
                        AppSlider(
                            value = draftSyncOffsetMs.toFloat(),
                            onValueChange = { raw ->
                                val snapped = kotlin.math.round(raw / BLUETOOTH_AV_SYNC_STEP_MS).toInt() *
                                    BLUETOOTH_AV_SYNC_STEP_MS
                                draftSyncOffsetMs = clampBluetoothAvSyncOffsetMs(snapped)
                            },
                            valueRange = BLUETOOTH_AV_SYNC_MIN_OFFSET_MS.toFloat()..
                                BLUETOOTH_AV_SYNC_MAX_OFFSET_MS.toFloat(),
                            steps = 23,
                        )
                    }
                    if (onMonoAudioEnabledChange != null) {
                        AudioDialogToggleRow(
                            title = stringResource(R.string.w10v_mono_audio_title),
                            subtitle = stringResource(R.string.w10v_mono_audio_sub),
                            checked = draftMonoAudio,
                            onCheckedChange = { draftMonoAudio = it },
                        )
                    }
                    if (onBluetoothSafeGainEnabledChange != null) {
                        AudioDialogToggleRow(
                            title = stringResource(R.string.w10v_safe_gain_title),
                            subtitle = stringResource(R.string.w10v_safe_gain_sub),
                            checked = draftSafeGain,
                            onCheckedChange = { draftSafeGain = it },
                        )
                    }
                    if (onBluetoothDisconnectRewindEnabledChange != null) {
                        AudioDialogToggleRow(
                            title = stringResource(R.string.w10v_bt_rewind_title),
                            subtitle = stringResource(R.string.w10v_bt_rewind_sub),
                            checked = draftDisconnectRewind,
                            onCheckedChange = { draftDisconnectRewind = it },
                        )
                    }
                    if (onBluetoothHeadphoneHiResPolicyEnabledChange != null) {
                        AudioDialogToggleRow(
                            title = stringResource(R.string.w10v_hires_headphone_title),
                            subtitle = stringResource(R.string.w10v_hires_headphone_sub),
                            checked = draftHeadphoneHiResPolicy,
                            onCheckedChange = { draftHeadphoneHiResPolicy = it },
                        )
                    }
                    if (onBluetoothMediaButtonBehaviorChange != null) {
                        AppText(
                            text = stringResource(R.string.w10v_headset_media_buttons),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        BluetoothMediaButtonBehavior.entries.forEach { behavior ->
                            val selected = draftMediaButtonBehavior == behavior
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primaryContainer
                                        else Color.Transparent
                                    )
                                    .clickable { draftMediaButtonBehavior = behavior }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    AppText(
                                        text = behavior.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                    AppText(
                                        text = behavior.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                AppRadioButton(
                                    selected = selected,
                                    onClick = { draftMediaButtonBehavior = behavior },
                                )
                            }
                        }
                    }
                }
            }
        },
        dismissButton = { AppDialogAction(onClick = onDismiss) { AppText(stringResource(R.string.w10v_cancel)) } },
        confirmButton = {
            AppDialogAction(
                onClick = {
                    if (draftVolume != initialVolume && playerVolume >= initialVolume) {
                        onPlayerVolumeChange?.invoke(draftVolume)
                    }
                    if (draftPreset != initialPreset) onAudioEffectPresetChange?.invoke(draftPreset)
                    if (draftMonoAudio != initialMonoAudio) onMonoAudioEnabledChange?.invoke(draftMonoAudio)
                    if (draftSafeGain != initialSafeGain) onBluetoothSafeGainEnabledChange?.invoke(draftSafeGain)
                    if (draftDisconnectRewind != initialDisconnectRewind) {
                        onBluetoothDisconnectRewindEnabledChange?.invoke(draftDisconnectRewind)
                    }
                    if (draftHeadphoneHiResPolicy != initialHeadphoneHiResPolicy) {
                        onBluetoothHeadphoneHiResPolicyEnabledChange?.invoke(draftHeadphoneHiResPolicy)
                    }
                    if (draftMediaButtonBehavior != initialMediaButtonBehavior) {
                        onBluetoothMediaButtonBehaviorChange?.invoke(draftMediaButtonBehavior)
                    }
                    if (draftSyncOffsetMs != initialSyncOffsetMs) onAudioSyncOffsetMsChange?.invoke(draftSyncOffsetMs)
                    onDismiss()
                }
            ) { AppText(stringResource(R.string.w10v_confirm_btn)) }
        },
    )
}

@Composable
private fun AudioDialogToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            AppText(title, style = MaterialTheme.typography.bodyMedium)
            AppText(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AppSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}
