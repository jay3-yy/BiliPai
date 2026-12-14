package com.android.purebilibili.feature.video.ui.components

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.player.audio.BLUETOOTH_AV_SYNC_MAX_OFFSET_MS
import com.android.purebilibili.core.player.audio.BLUETOOTH_AV_SYNC_MIN_OFFSET_MS
import com.android.purebilibili.core.player.audio.BLUETOOTH_AV_SYNC_STEP_MS
import com.android.purebilibili.core.player.audio.BLUETOOTH_CALIBRATOR_BEAT_PERIOD_MS
import com.android.purebilibili.core.player.audio.clampBluetoothAvSyncOffsetMs
import com.android.purebilibili.core.player.audio.formatBluetoothAvSyncOffsetLabel
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.components.AppSlider
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppDialogAction

@Composable
internal fun BluetoothAvSyncCalibratorDialog(
    deviceBadge: String?,
    initialOffsetMs: Int,
    onApplyOffsetMs: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var offsetMs by remember { mutableIntStateOf(clampBluetoothAvSyncOffsetMs(initialOffsetMs)) }
    val currentOffsetMs by rememberUpdatedState(offsetMs)
    var flash by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    var previewing by remember { mutableStateOf(false) }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(stringResource(R.string.w10v_av_calibrator_title)) },
        text = {
            val visualWorkActive = com.android.purebilibili.core.ui.rememberVisualWorkActive()

            LaunchedEffect(previewing, visualWorkActive) {
                if (!previewing || !visualWorkActive) return@LaunchedEffect
                var track: AudioTrack? = null
                try {
                    val click = buildCalibratorClickPcm()
                    val audioTrack = withContext(Dispatchers.IO) {
                        AudioTrack.Builder()
                            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(CALIBRATOR_SAMPLE_RATE_HZ).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                            .setTransferMode(AudioTrack.MODE_STREAM)
                            .setBufferSizeInBytes(maxOf(click.size * 2, AudioTrack.getMinBufferSize(
                                CALIBRATOR_SAMPLE_RATE_HZ, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT,
                            )))
                            .build()
                            .also { track = it }
                            .apply { play() }
                    }
                    while (isActive) {
                        val offset = currentOffsetMs.toLong()
                        coroutineScope {
                            launch {
                                if (offset < 0) delay(-offset)
                                flash = true
                                delay(70L)
                                flash = false
                            }
                            launch {
                                if (offset > 0) delay(offset)
                                withContext(Dispatchers.IO) {
                                    check(audioTrack.write(click, 0, click.size) == click.size)
                                }
                            }
                            delay(BLUETOOTH_CALIBRATOR_BEAT_PERIOD_MS)
                        }
                    }
                } catch (_: IllegalStateException) {
                    previewing = false
                    error = true
                } catch (_: IllegalArgumentException) {
                    previewing = false
                    error = true
                } finally {
                    flash = false
                    withContext(NonCancellable + Dispatchers.IO) { track?.release() }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                deviceBadge?.let { AppText(it, style = MaterialTheme.typography.labelMedium) }
                Box(Modifier.size(48.dp).background(
                    if (flash) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                    CircleShape,
                ))
                AppText(
                    if (error) stringResource(R.string.w10v_av_calibrator_error)
                    else stringResource(R.string.w10v_av_calibrator_guide),
                    style = MaterialTheme.typography.bodySmall,
                )
                AppTextButton(onClick = {
                    previewing = error || !previewing
                    error = false
                }) { AppText(stringResource(if (previewing && !error) R.string.w10v_av_stop_beat else R.string.w10v_av_play_beat)) }
                AppText(formatBluetoothAvSyncOffsetLabel(offsetMs))
                AppSlider(
                    value = offsetMs.toFloat(),
                    onValueChange = {
                        offsetMs = (it / BLUETOOTH_AV_SYNC_STEP_MS).roundToInt() * BLUETOOTH_AV_SYNC_STEP_MS
                    },
                    valueRange = BLUETOOTH_AV_SYNC_MIN_OFFSET_MS.toFloat()..BLUETOOTH_AV_SYNC_MAX_OFFSET_MS.toFloat(),
                    steps = 23,
                )
            }
        },
        dismissButton = { AppDialogAction(onClick = onDismiss) { AppText(stringResource(R.string.w10v_cancel)) } },
        confirmButton = {
            AppDialogAction(onClick = { onApplyOffsetMs(offsetMs); onDismiss() }) { AppText(stringResource(R.string.w10v_av_apply_offset)) }
        },
    )
}

private const val CALIBRATOR_SAMPLE_RATE_HZ = 44_100

private fun buildCalibratorClickPcm(): ShortArray {
    val samples = CALIBRATOR_SAMPLE_RATE_HZ * 28 / 1000
    return ShortArray(samples) { index ->
        val window = 0.5 * (1.0 - kotlin.math.cos(2.0 * PI * index / (samples - 1)))
        val tone = sin(2.0 * PI * 1000 * index / CALIBRATOR_SAMPLE_RATE_HZ)
        (tone * window * Short.MAX_VALUE * 0.45).toInt().toShort()
    }
}
