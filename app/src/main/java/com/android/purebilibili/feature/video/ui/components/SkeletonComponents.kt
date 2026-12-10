package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.core.ui.videoCardTitleMaxLines
import com.android.purebilibili.feature.home.HomeFeedCardLayout
import com.android.purebilibili.core.ui.AppContentColors

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.purebilibili.feature.home.components.cards.HorizontalVideoCardFrame
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.feature.video.screen.phoneVideoDetailTabBarMinHeight
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

/**
 *  骨架屏组件 - iOS 风格加载占位
 */

internal val LocalVideoDetailLoadingTitle = staticCompositionLocalOf { "" }

// 骨架方块
@Composable
fun SkeletonBox(
    modifier: Modifier = Modifier,
    height: Dp = 16.dp,
    cornerRadius: Dp = 8.dp
) {
    SkeletonBlock(
        modifier = modifier.height(height),
        shape = RoundedCornerShape(cornerRadius)
    )
}

// 圆形骨架 (头像)
@Composable
fun SkeletonCircle(size: Dp = 48.dp) {
    SkeletonBlock(modifier = Modifier.size(size), shape = CircleShape)
}

/**
 *  视频详情页内容骨架屏（不包含播放器区域）
 */
@Composable
fun VideoDetailSkeleton(
    showRelatedSkeleton: Boolean = true,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        VideoDetailTabBarSkeleton(height = phoneVideoDetailTabBarMinHeight)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
        ) {
            VideoDetailUpInfoSkeleton()
            VideoDetailTitleInfoSkeleton()
            VideoDetailActionButtonsSkeleton()
        }
        if (showRelatedSkeleton) {
            repeat(RELATED_VIDEO_SKELETON_ROW_COUNT) {
                RelatedVideoGridRowSkeleton()
            }
        }
    }
}

/** Loading content follows the pane bounds when a foldable changes posture. */
@Composable
internal fun VideoDetailInfoPaneSkeleton(modifier: Modifier = Modifier) {
    LazyColumn(modifier = modifier.fillMaxSize()) {
        item {
            VideoDetailUpInfoSkeleton()
            VideoDetailTitleInfoSkeleton()
            VideoDetailActionButtonsSkeleton()
        }
    }
}

@Composable
internal fun VideoDetailSecondaryPaneSkeleton(
    showComments: Boolean,
    modifier: Modifier = Modifier,
    showIntro: Boolean = false,
) {
    LazyColumn(modifier = modifier.fillMaxSize()) {
        item { VideoDetailTabBarSkeleton() }
        if (showIntro) {
            item {
                VideoDetailUpInfoSkeleton()
                VideoDetailTitleInfoSkeleton()
                VideoDetailActionButtonsSkeleton()
            }
        } else items(
            count = if (showComments) 6 else RELATED_VIDEO_SKELETON_ROW_COUNT,
            key = { index -> if (showComments) "comment_skeleton_$index" else "related_skeleton_$index" },
            contentType = { if (showComments) "comment_skeleton" else "related_skeleton" },
        ) {
            if (showComments) {
                com.android.purebilibili.core.ui.skeleton.CommentListItemSkeleton()
            } else {
                RelatedVideoGridRowSkeleton()
            }
        }
    }
}

@Composable
private fun VideoDetailTabBarSkeleton(height: Dp = 46.dp) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SkeletonBox(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
            height = 36.dp,
            cornerRadius = 18.dp
        )
        SkeletonBox(
            modifier = Modifier.width(54.dp),
            height = 28.dp,
            cornerRadius = 14.dp
        )
        Spacer(modifier = Modifier.width(8.dp))
        SkeletonBox(
            modifier = Modifier.width(64.dp),
            height = 28.dp,
            cornerRadius = 14.dp
        )
        Spacer(modifier = Modifier.width(8.dp))
        SkeletonBox(
            modifier = Modifier.size(28.dp),
            height = 28.dp,
            cornerRadius = 14.dp
        )
    }
}

@Composable
private fun VideoDetailUpInfoSkeleton() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SkeletonCircle(size = 44.dp)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            SkeletonBox(modifier = Modifier.width(116.dp), height = 16.dp, cornerRadius = 8.dp)
            Spacer(modifier = Modifier.height(4.dp))
            SkeletonBox(modifier = Modifier.width(88.dp), height = 12.dp, cornerRadius = 6.dp)
        }
        SkeletonBox(modifier = Modifier.width(76.dp), height = 36.dp, cornerRadius = 18.dp)
    }
}

@Composable
private fun VideoDetailTitleInfoSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            val loadingTitle = LocalVideoDetailLoadingTitle.current
            if (loadingTitle.isNotBlank()) {
                com.android.purebilibili.core.ui.components.AppText(
                    text = loadingTitle,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    color = AppContentColors.primaryText(),
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            } else {
                SkeletonBox(
                    modifier = Modifier.weight(1f),
                    height = 18.dp,
                    cornerRadius = 9.dp
                )
            }
            Spacer(Modifier.width(8.dp))
            SkeletonBox(
                modifier = Modifier.size(20.dp),
                height = 20.dp,
                cornerRadius = 10.dp
            )
        }
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            SkeletonBox(modifier = Modifier.width(56.dp), height = 11.dp, cornerRadius = 6.dp)
            Spacer(Modifier.width(10.dp))
            SkeletonBox(modifier = Modifier.width(54.dp), height = 11.dp, cornerRadius = 6.dp)
            Spacer(Modifier.width(10.dp))
            SkeletonBox(modifier = Modifier.width(72.dp), height = 11.dp, cornerRadius = 6.dp)
            Spacer(Modifier.width(10.dp))
            SkeletonBox(modifier = Modifier.width(84.dp), height = 11.dp, cornerRadius = 6.dp)
        }
        Spacer(Modifier.height(6.dp))
        SkeletonBox(modifier = Modifier.width(104.dp), height = 24.dp, cornerRadius = 10.dp)
    }
}

@Composable
private fun VideoDetailActionButtonsSkeleton() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(6) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                SkeletonBlock(modifier = Modifier.size(24.dp), shape = CircleShape)
                Spacer(modifier = Modifier.height(4.dp))
                SkeletonBox(modifier = Modifier.width(42.dp), height = 11.dp, cornerRadius = 6.dp)
            }
        }
    }
}

@Composable
private fun RelatedVideoGridRowSkeleton() {
    val cardLayout = rememberRelatedVideoCardLayout()
    RelatedVideoGridRowSkeleton(cardLayout = cardLayout)
}

/** Same viewport, cover ratio and horizontal/stacked frame as a real recommendation row. */
@Composable
internal fun RelatedVideoGridRowSkeleton(
    cardLayout: HomeFeedCardLayout,
    modifier: Modifier = Modifier,
    cardPresentation: RelatedVideoCardLayout? = null,
) {
    val rowModifier = modifier
        .fillMaxWidth()
        .clearAndSetSemantics { }
        .padding(horizontal = cardLayout.outerPaddingDp.dp)
    val row: @Composable (RelatedVideoCardLayout) -> Unit = { presentation ->
        val stacked = presentation == RelatedVideoCardLayout.STACKED
        RelatedVideoItemSkeleton(
            modifier = Modifier.fillMaxWidth().padding(vertical = if (stacked) 7.dp else 6.dp),
            coverAspectRatio = cardLayout.coverAspectRatio.takeIf { stacked },
            stacked = stacked,
        )
    }
    // 列表已经按栏宽解析卡片样式时，直接测量行内容。
    if (cardPresentation != null) {
        Box(modifier = rowModifier) { row(cardPresentation) }
    } else {
        BoxWithConstraints(modifier = rowModifier) {
            row(resolveRelatedVideoCardLayout(maxWidth.value.toInt()))
        }
    }
}

@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
private fun RelatedVideoItemSkeleton(
    modifier: Modifier = Modifier,
    coverAspectRatio: Float?,
    stacked: Boolean = false,
) {
    val typography = com.android.purebilibili.feature.home.components.cards.horizontalVideoCardTypography()
    HorizontalVideoCardFrame(
        plainHorizontal = true,
        fillInfoHeight = true,
        coverAspectRatio = coverAspectRatio,
        stacked = stacked,
        trailingContent = { Spacer(Modifier.size(29.dp)) },
        modifier = modifier,
        coverContent = {
            SkeletonBlock(
                modifier = Modifier.fillMaxSize(),
                shape = androidx.compose.ui.graphics.RectangleShape,
            )
        },
        infoContent = {
            val title = stringResource(R.string.w10v_skeleton_title)
            val titleLines = if (stacked) 1 else minOf(2, videoCardTitleMaxLines())
            RelatedSkeletonText(
                text = if (titleLines == 1) title else "$title\n$title",
                style = typography.title,
                maxLines = titleLines,
                minLines = titleLines,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(com.android.purebilibili.core.ui.AppSpacingTokens.ExtraSmall)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(com.android.purebilibili.core.ui.AppSpacingTokens.Small),
                ) {
                    RelatedSkeletonText("00-00", MaterialTheme.typography.labelMedium)
                    if (com.android.purebilibili.core.ui.LocalUpBadgeVisibility.current.showAvatars) {
                        SkeletonBlock(modifier = Modifier.size(16.dp), shape = CircleShape)
                    }
                    RelatedSkeletonText(stringResource(R.string.w10v_skeleton_up), MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    RelatedSkeletonText(stringResource(R.string.w10v_skeleton_stats), typography.statistic)
                    RelatedSkeletonText("▤ 0000", typography.statistic)
                }
            }
        },
    )
}

/** Measure text with the same typography/font scale as the loaded card. */
@Composable
private fun RelatedSkeletonText(
    text: String,
    style: androidx.compose.ui.text.TextStyle,
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
    minLines: Int = 1,
) {
    val color = videoSkeletonBlockColor()
    com.android.purebilibili.core.ui.skeleton.ContentSkeletonText(
        text = text,
        style = style,
        colorProvider = remember(color) { { color } },
        modifier = modifier,
        maxLines = maxLines,
        minLines = minLines,
    )
}

@Composable
private fun SkeletonBlock(
    modifier: Modifier,
    shape: Shape = AppShapes.container(ContainerLevel.Chip)
) {
    Box(modifier.background(videoSkeletonBlockColor(), shape))
}

@Composable
private fun videoSkeletonBlockColor(): Color {
    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return AppContentColors.primaryText().copy(alpha = if (isDarkTheme) 0.10f else 0.11f)
}
