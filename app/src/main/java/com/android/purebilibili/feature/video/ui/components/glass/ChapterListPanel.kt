package com.android.purebilibili.feature.video.ui.components.glass

import com.android.purebilibili.core.util.rememberHapticFeedback
import com.android.purebilibili.core.util.HapticType

import com.android.purebilibili.feature.video.ui.components.*

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.data.model.response.ViewPoint
import com.android.purebilibili.feature.video.ui.components.PlayerNativeDropdownItem
import top.yukonga.miuix.kmp.basic.DropdownItem
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

@Composable
fun ChapterListPanel(
    viewPoints: List<ViewPoint>, currentPositionMs: Long,
    onSeek: (Long) -> Unit, onDismiss: () -> Unit,
    @Suppress("UNUSED_PARAMETER") modifier: Modifier = Modifier,
) {
    val selectionHaptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.PLAYER_SEEK)
    val currentIndex = remember(currentPositionMs, viewPoints) {
        viewPoints.indexOfLast { currentPositionMs >= it.fromMs }.coerceAtLeast(0)
    }
    PlayerMiuixListPopup(
        title = stringResource(R.string.w9v_video_chapters_title), onDismissRequest = onDismiss,
        placement = PlayerListPopupPlacement.START, maxHeight = 240.dp, minWidth = 280.dp,
    ) {
        viewPoints.forEachIndexed { index, point ->
            val selected = index == currentIndex
            val range = "${FormatUtils.formatDuration(point.from)} - ${FormatUtils.formatDuration(point.to)}"
            PlayerNativeDropdownItem(
                item = DropdownItem(
                    text = point.content,
                    summary = if (selected) stringResource(R.string.w9v_range_playing_now, range) else range,
                ),
                optionSize = viewPoints.size, isSelected = selected, index = index,
                onSelectedIndexChange = {
                    if (index != currentIndex) selectionHaptic(HapticType.LIGHT)
                    onSeek(point.fromMs)
                    onDismiss()
                },
            )
        }
    }
}
