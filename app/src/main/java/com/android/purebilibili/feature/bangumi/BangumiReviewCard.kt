@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.android.purebilibili.feature.bangumi

import com.android.purebilibili.core.ui.components.appCombinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import com.android.purebilibili.core.ui.common.AppNativeSelectionContainer as SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.*
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.data.model.response.BangumiReviewItem
import com.android.purebilibili.data.model.response.BangumiReviewType
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource

@Composable
internal fun BangumiReviewCard(
    item: BangumiReviewItem,
    reviewType: BangumiReviewType,
    busy: Boolean,
    onAuthorClick: () -> Unit,
    onArticleClick: () -> Unit,
    onLike: () -> Unit,
    onDislike: () -> Unit,
    onShowMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    val longReview = reviewType == BangumiReviewType.LONG
    val secondary = AppContentColors.secondaryText()
    Column(
        modifier = modifier.fillMaxWidth()
            .appCombinedClickable(
                enabled = !busy,
                onClick = { if (longReview) onArticleClick() },
                onLongClick = if (longReview) null else onShowMore,
                onLongClickLabel = if (longReview) null else stringResource(R.string.w12_pgm_short_review_actions),
            )
            .padding(12.dp),
    ) {
        item.author?.let { author ->
            Row(
                modifier = Modifier.clickable(onClick = onAuthorClick),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AsyncImage(
                    model = FormatUtils.fixImageUrl(author.avatar),
                    contentDescription = stringResource(R.string.w12_pgm_user_avatar_fmt, author.uname),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(34.dp).clip(CircleShape),
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppText(
                            author.uname,
                            style = MaterialTheme.typography.labelMedium,
                            color = if ((author.vip?.status ?: 0) > 0 && author.vip?.type == 2) userVipPink() else secondary,
                        )
                        UserLevelBadge(level = author.level, height = 11.dp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (item.push_time_str.isNotBlank()) {
                            AppText(item.push_time_str, style = MaterialTheme.typography.bodySmall, color = secondary)
                            Spacer(Modifier.width(10.dp))
                        }
                        repeat(5) { index ->
                            val filled = index < item.score / 2
                            AppIcon(
                                if (filled) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = if (index == 0) stringResource(R.string.w12_pgm_stars_fmt, item.score / 2) else null,
                                tint = if (filled) Color(0xFFFFAD35) else secondary,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(5.dp))
        if (item.title.isNotBlank()) {
            AppText(
                item.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
        }
        if (longReview) {
            AppText(item.content, style = MaterialTheme.typography.bodyMedium)
        } else {
            SelectionContainer { AppText(item.content, style = MaterialTheme.typography.bodyMedium) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            if (!longReview) {
                AppIconButton(onClick = onDislike, enabled = !busy) {
                    AppIcon(
                        if (item.stat?.disliked == 1) Icons.Filled.ThumbDown else Icons.Outlined.ThumbDown,
                        contentDescription = stringResource(if (item.stat?.disliked == 1) R.string.w12_undislike else R.string.w12_dislike),
                        tint = if (item.stat?.disliked == 1) AppContentColors.accent() else secondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            // 长评点赞量只展示，点击整条内容打开文章；短评支持点赞与点踩。
            val likeContent: @Composable () -> Unit = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    AppIcon(
                        if (item.stat?.liked == 1) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                        contentDescription = stringResource(if (longReview) R.string.w12_like_count_cd else if (item.stat?.liked == 1) R.string.w12_unlike else R.string.w12_like),
                        tint = if (item.stat?.liked == 1) AppContentColors.accent() else secondary,
                        modifier = Modifier.size(16.dp),
                    )
                    AppText(
                        com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, (item.stat?.likes ?: 0).toLong()),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (item.stat?.liked == 1) AppContentColors.accent() else secondary,
                    )
                }
            }
            if (longReview) {
                Box(Modifier.heightIn(min = 32.dp), contentAlignment = Alignment.Center) { likeContent() }
            } else {
                AppTextButton(onClick = onLike, enabled = !busy) { likeContent() }
            }
        }
    }
}
