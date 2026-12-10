package com.android.purebilibili.feature.bangumi.ui.player

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.skeleton.ContentSkeletonBlock
import com.android.purebilibili.core.ui.skeleton.rememberStaticSkeletonBlockColor

/** 加载期间使用静态占位，避免与播放器入场和画面准备同时逐帧绘制。 */
@Composable
internal fun BangumiPlayerSkeleton(
    contentMode: BangumiPlayerContentMode,
    modifier: Modifier = Modifier,
    isCourse: Boolean = false,
    isLargeScreenLayout: Boolean = false,
) {
    val color = rememberStaticSkeletonBlockColor()
    val comments = contentMode == BangumiPlayerContentMode.Comments ||
        contentMode == BangumiPlayerContentMode.CommentOverlay
    LazyColumn(
        modifier = modifier.clearAndSetSemantics { },
        userScrollEnabled = false,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        if (contentMode == BangumiPlayerContentMode.Tabs || contentMode == BangumiPlayerContentMode.Comments) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    repeat(if (contentMode == BangumiPlayerContentMode.Tabs) 2 else 1) {
                        ContentSkeletonBlock(color, Modifier.width(72.dp).height(28.dp))
                    }
                }
            }
        }
        if (comments) {
            items(5, key = { "episode_skeleton_$it" }, contentType = { "episode_skeleton" }) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ContentSkeletonBlock(color, Modifier.size(36.dp), CircleShape)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ContentSkeletonBlock(color, Modifier.fillMaxWidth(0.35f).height(16.dp))
                        ContentSkeletonBlock(color, Modifier.fillMaxWidth().height(16.dp))
                        ContentSkeletonBlock(color, Modifier.fillMaxWidth(0.75f).height(16.dp))
                        Spacer(Modifier.height(12.dp))
                    }
                }
            }
        } else {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!isCourse) {
                        val posterWidth = if (isLargeScreenLayout) BangumiCompactPosterWidth else BangumiPortraitPosterWidth
                        ContentSkeletonBlock(color, Modifier.width(posterWidth).aspectRatio(BANGUMI_PLAYER_POSTER_RATIO))
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ContentSkeletonBlock(color, Modifier.fillMaxWidth(0.9f).height(28.dp))
                        repeat(if (isLargeScreenLayout) 2 else 4) {
                            ContentSkeletonBlock(color, Modifier.fillMaxWidth().height(16.dp))
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    repeat(5) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ContentSkeletonBlock(color, Modifier.size(28.dp), CircleShape)
                            ContentSkeletonBlock(color, Modifier.width(28.dp).height(12.dp))
                        }
                    }
                }
            }
            item { ContentSkeletonBlock(color, Modifier.fillMaxWidth(0.8f).height(24.dp)) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(4) { ContentSkeletonBlock(color, Modifier.weight(1f).height(28.dp)) }
                }
            }
            items(2, key = { "related_skeleton_$it" }, contentType = { "related_skeleton" }) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    repeat(2) { ContentSkeletonBlock(color, Modifier.weight(1f).height(64.dp)) }
                }
            }
        }
    }
}
