package com.android.purebilibili.feature.video.ui.overlay.glass

import com.android.purebilibili.feature.video.ui.overlay.*

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Pause
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.motion.continuityTween
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

/** The central play/pause target follows the visibility of the rest of the player controls. */
@Composable
internal fun CenterPlaybackControl(
    visible: Boolean,
    isPlaying: Boolean,
    onPlayPause: () -> Unit,
    diameter: Dp,
    modifier: Modifier = Modifier,
) {
    val glass = LocalAppThemeConfig.current.liquidGlassEnabled
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(continuityTween(200)),
        exit = fadeOut(continuityTween(200)),
    ) {
        // The control stays mounted when play/pause toggles with chrome visible.
        // Read the current state so its glyph and accessibility label stay in sync.
        PlayerControlGlassDock(
            enabled = true,
            shape = CircleShape,
            modifier = Modifier.size(diameter),
        ) {
            AppSurface(
                shape = CircleShape,
                color = if (glass) Color.Transparent else Color.Black.copy(alpha = 0.38f),
                border = if (glass) null else BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                modifier = Modifier.fillMaxSize(),
            ) {
                AppIconButton(
                    onClick = onPlayPause,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    AppIcon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = stringResource(if (isPlaying) R.string.w9v_play_pause else R.string.w9v_play_start),
                        tint = Color.White,
                        modifier = Modifier.size(diameter * 0.48f),
                    )
                }
            }
        }
    }
}
