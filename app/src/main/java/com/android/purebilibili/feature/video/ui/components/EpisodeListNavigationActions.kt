package com.android.purebilibili.feature.video.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.VerticalAlignBottom
import androidx.compose.material.icons.outlined.VerticalAlignTop
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion
import com.android.purebilibili.core.util.animateScrollToTop

/**
 * Shared boundary spring rebound state for programmatic scroll-to-top / scroll-to-bottom actions
 * in collection and episode lists.
 */
@Stable
internal class EpisodeListReboundState(
    private val impulseVelocityPx: Float,
    private val reduceMotionProvider: () -> Boolean,
) {
    private val offsetY = Animatable(0f)

    val modifier: Modifier = Modifier.graphicsLayer {
        translationY = offsetY.value
    }

    suspend fun scrollToTopWithRebound(listState: LazyListState) {
        offsetY.snapTo(0f)
        if (listState.canScrollBackward) {
            listState.animateScrollToTop(fast = true)
        }
        triggerBoundaryRebound(direction = 1f)
    }

    suspend fun scrollToBottomWithRebound(listState: LazyListState, lastIndex: Int) {
        if (lastIndex < 0) return
        offsetY.snapTo(0f)
        if (listState.canScrollForward) {
            val visibleCount = listState.layoutInfo.visibleItemsInfo.size.coerceAtLeast(1)
            val preJumpIndex = (lastIndex - visibleCount - 2).takeIf {
                it > listState.firstVisibleItemIndex + 4
            }
            if (preJumpIndex != null) {
                listState.scrollToItem(preJumpIndex)
            }
            listState.animateScrollToItem(lastIndex)
        }
        triggerBoundaryRebound(direction = -1f)
    }

    private suspend fun triggerBoundaryRebound(direction: Float) {
        if (reduceMotionProvider()) return
        offsetY.snapTo(0f)
        offsetY.animateTo(
            targetValue = 0f,
            initialVelocity = direction * impulseVelocityPx,
            animationSpec = spring(
                dampingRatio = 0.6f,
                stiffness = 420f,
            ),
        )
    }
}

@Composable
internal fun rememberEpisodeListReboundState(): EpisodeListReboundState {
    val density = LocalDensity.current
    val reduceMotion by rememberUpdatedState(rememberSystemReduceMotion())
    val impulseVelocityPx = with(density) { 260.dp.toPx() }
    return remember(impulseVelocityPx) {
        EpisodeListReboundState(
            impulseVelocityPx = impulseVelocityPx,
            reduceMotionProvider = { reduceMotion },
        )
    }
}

/** Shared collection / multipart list navigation controls. */
@Composable
internal fun RowScope.EpisodeListNavigationActions(
    onTopClick: () -> Unit,
    onBottomClick: () -> Unit,
    onCurrentClick: () -> Unit,
    hasItems: Boolean = true,
    hasCurrent: Boolean = true,
) {
    AppIconButton(onClick = onTopClick, enabled = hasItems) {
        AppIcon(Icons.Outlined.VerticalAlignTop, stringResource(R.string.w10v_scroll_top), tint = AppContentColors.secondaryText(), modifier = Modifier.size(20.dp))
    }
    AppIconButton(onClick = onBottomClick, enabled = hasItems) {
        AppIcon(Icons.Outlined.VerticalAlignBottom, stringResource(R.string.w10v_scroll_bottom), tint = AppContentColors.secondaryText(), modifier = Modifier.size(20.dp))
    }
    AppIconButton(onClick = onCurrentClick, enabled = hasCurrent) {
        AppIcon(Icons.Outlined.MyLocation, stringResource(R.string.w10v_locate_current), tint = AppContentColors.secondaryText(), modifier = Modifier.size(20.dp))
    }
}
