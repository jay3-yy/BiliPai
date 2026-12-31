package com.android.purebilibili.feature.video.ui.components

import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import com.android.purebilibili.core.ui.components.isListSortBlurMotionEnabled
import com.android.purebilibili.core.ui.components.rememberListSortBlurTransitionModifier
import com.android.purebilibili.core.ui.components.resolveListSortDirection
import com.android.purebilibili.core.ui.motion.AppMotionTokens

@Composable
internal fun isEpisodeSortMotionEnabled(): Boolean = isListSortBlurMotionEnabled()

internal fun resolveEpisodeSortTransitionDirection(descending: Boolean): Int =
    resolveListSortDirection(descending = descending)

internal fun resolveCollectionSortTransitionDirection(sortMode: CollectionSortMode): Int =
    when (sortMode) {
        CollectionSortMode.DESCENDING -> -1
        CollectionSortMode.ASCENDING,
        CollectionSortMode.RECENT -> 1
    }

/**
 * 分P/合集排序切换时的统一柔焦模糊、轻缩放、方向微位移与淡入承接。
 * 复用全站共享的 [rememberListSortBlurTransitionModifier]，仅在用户切换排序后触发。
 */
@Composable
internal fun rememberEpisodeSortListTransitionModifier(
    sortKey: Any,
    scopeKey: Any,
    direction: Int,
    enabled: Boolean,
): Modifier = rememberListSortBlurTransitionModifier(
    sortKey = sortKey,
    scopeKey = scopeKey,
    direction = direction,
    loading = false,
    enabled = enabled,
)

@Composable
internal fun LazyItemScope.episodeSortItemModifier(enabled: Boolean): Modifier {
    if (!enabled) return Modifier
    val fadeSpec = AppMotionTokens.standardSpec<Float>()
    val placementSpec = remember { AppMotionTokens.resolveSpatialSpec<IntOffset>() }
    return Modifier.animateItem(
        fadeInSpec = fadeSpec,
        placementSpec = placementSpec,
        fadeOutSpec = fadeSpec,
    )
}
