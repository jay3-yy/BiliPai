package com.android.purebilibili.feature.video.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.components.AppIconButton
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

/** PiliPlus' dedicated dm_on / dm_off glyphs retain distinct on/off states. */
@Composable
fun NativeDanmakuToggleButton(
    enabled: Boolean,
    onToggle: () -> Unit,
    activeTint: Color,
    inactiveTint: Color,
    modifier: Modifier = Modifier,
    iconSize: Dp = 22.dp,
) {
    val danmakuStateDesc = stringResource(if (enabled) R.string.w10v_danmaku_is_on else R.string.w10v_danmaku_is_off)
    AppIconButton(
        onClick = onToggle,
        modifier = modifier.semantics {
            stateDescription = danmakuStateDesc
        },
    ) {
        PiliPlusDanmakuGlyph(
            glyph = if (enabled) "\uE803" else "\uE802",
            description = stringResource(if (enabled) R.string.w10v_turn_off_danmaku else R.string.w10v_turn_on_danmaku),
            tint = if (enabled) activeTint else inactiveTint,
            size = iconSize,
        )
    }
}
