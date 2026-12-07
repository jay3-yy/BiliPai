// 文件路径: feature/video/ui/components/SpeedSelectionPanel.kt
package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppText

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.formatPlaybackSpeed
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

/**
 * 播放速度格式化工具
 */
object PlaybackSpeed {

    fun formatSpeed(speed: Float, context: Context? = null): String =
        if (speed == 1f) (context?.getString(R.string.w9v_speed_short) ?: "倍速") else formatPlaybackSpeed(speed)

    fun formatSpeedFull(speed: Float, context: Context? = null): String =
        if (speed == 1f) (context?.getString(R.string.w9v_speed_normal) ?: "正常") else formatPlaybackSpeed(speed)

    @Composable
    fun formatSpeedLocalized(speed: Float): String =
        if (speed == 1f) stringResource(R.string.w9v_speed_short) else formatPlaybackSpeed(speed)

    @Composable
    fun formatSpeedFullLocalized(speed: Float): String =
        if (speed == 1f) stringResource(R.string.w9v_speed_normal) else formatPlaybackSpeed(speed)
}

/**
 * 倍速按钮（用于底部控制栏）
 */
@Composable
fun SpeedButton(
    currentSpeed: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AppSurface(
        onClick = onClick,
        modifier = modifier,
        shape = AppShapes.container(ContainerLevel.Chip),
        color = Color.Black.copy(alpha = 0.5f)
    ) {
        AppText(
            text = PlaybackSpeed.formatSpeedLocalized(currentSpeed),
            color = if (currentSpeed != 1.0f) AppContentColors.accent() else Color.White,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (currentSpeed != 1.0f) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}
