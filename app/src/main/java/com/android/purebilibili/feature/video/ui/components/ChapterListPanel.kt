package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.app.StatusBarScrollableContent

import com.android.purebilibili.core.util.rememberHapticFeedback
import com.android.purebilibili.core.util.HapticType

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import com.android.purebilibili.core.store.ChapterBarPosition
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppSwitch as Switch
import com.android.purebilibili.core.ui.components.AppText as Text
import com.android.purebilibili.core.ui.components.appScrollBoundaryHaptics
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.data.model.response.ViewPoint
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

@Composable
fun ChapterListPanel(
    viewPoints: List<ViewPoint>, currentPositionMs: Long,
    onSeek: (Long) -> Unit, onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    placement: PlayerListPopupPlacement = PlayerListPopupPlacement.START,
    anchorBounds: IntRect? = null,
    isFullscreen: Boolean = false, playerBounds: IntRect? = null,
    showViewPoints: Boolean = true, onShowViewPointsChange: ((Boolean) -> Unit)? = null,
    chapterBarPosition: ChapterBarPosition = ChapterBarPosition.BOTTOM,
    onChapterBarPositionChange: ((ChapterBarPosition) -> Unit)? = null,
    useGlassSurface: Boolean = false,
) {
    val selectionHaptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.PLAYER_SEEK)
    val currentIndex = viewPoints.indexOfLast { currentPositionMs >= it.fromMs && currentPositionMs < it.to.toLong() * 1000L }
    val state = rememberLazyListState(initialFirstVisibleItemIndex = currentIndex.coerceAtLeast(0))
    PlayerDetailPanel(
        stringResource(R.string.w9v_chapters_title), isFullscreen, playerBounds, onDismiss,
        draggable = true, useGlassSurface = useGlassSurface,
    ) { requestDismiss ->
        Row(
            modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.w9v_chapters_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            if (onChapterBarPositionChange != null && showViewPoints) {
                val nextPosition = if (chapterBarPosition == ChapterBarPosition.TOP) {
                    ChapterBarPosition.BOTTOM
                } else {
                    ChapterBarPosition.TOP
                }
                com.android.purebilibili.core.ui.components.AppTextButton(
                    onClick = {
                        selectionHaptic(HapticType.LIGHT)
                        onChapterBarPositionChange(nextPosition)
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                ) {
                    Text(
                        text = stringResource(
                            if (chapterBarPosition == ChapterBarPosition.TOP) {
                                R.string.pb_enum_chapter_pos_top_label
                            } else {
                                R.string.pb_enum_chapter_pos_bottom_label
                            }
                        ),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
            if (onShowViewPointsChange != null) Switch(checked = showViewPoints, onCheckedChange = onShowViewPointsChange)
            PanelAction(Icons.Default.Close, stringResource(R.string.w9v_close), requestDismiss)
        }
        StatusBarScrollableContent(state, overlay = true)
        LazyColumn(
            state = state,
            modifier = Modifier.weight(1f).fillMaxWidth().appScrollBoundaryHaptics(state),
            contentPadding = PaddingValues(top = 7.dp, bottom = 100.dp),
        ) {
            val chapterKeys = com.android.purebilibili.feature.list.resolveCommonListRenderKeys(
                viewPoints.map { "${it.from}:${it.to}:${it.type}" },
            )
            itemsIndexed(
                viewPoints,
                key = { index, _ -> chapterKeys[index] },
                contentType = { _, _ -> "chapter" },
            ) { index, point ->
                val range = remember(point.from, point.to) {
                    "${FormatUtils.formatDuration(point.from)} - ${FormatUtils.formatDuration(point.to)}"
                }
                PlayerPanelMediaRow(
                    point.content, point.imgUrl, 0, index == currentIndex, range,
                    expandTitle = true,
                ) {
                    if (index != currentIndex) selectionHaptic(HapticType.LIGHT)
                    onSeek(point.fromMs)
                    requestDismiss()
                }
            }
        }
    }
}
