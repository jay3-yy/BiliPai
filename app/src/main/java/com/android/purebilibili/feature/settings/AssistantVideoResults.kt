package com.android.purebilibili.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppContentCard
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.feature.video.player.PlaylistItem
import com.android.purebilibili.feature.video.player.PlaylistManager

internal typealias AssistantVideoNavigation = (String, Long, String, (() -> Unit)?) -> Unit

internal fun openAssistantVideos(
    videos: List<AssistantVideo>,
    replaceQueue: Boolean,
    generation: Long,
    navigate: AssistantVideoNavigation,
) {
    val first = videos.firstOrNull() ?: return
    if (TokenManager.accountIdentity.value.generation != generation) return
    val commit: (() -> Unit)? = if (!replaceQueue) null else {
        {
            if (TokenManager.accountIdentity.value.generation == generation) {
                PlaylistManager.setExternalPlaylist(
                    items = videos.map {
                        PlaylistItem(
                            bvid = it.bvid, cid = it.cid, title = it.title,
                            cover = it.cover, owner = it.author, duration = it.duration.toLong(),
                        )
                    },
                    sequentialForSession = true,
                )
            }
        }
    }
    navigate(first.bvid, first.cid, first.cover, commit)
}

@Composable
internal fun AssistantVideoResults(
    card: AssistantVideoCard,
    onPlay: (List<AssistantVideo>, Boolean) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val videos = card.videos
    val context = LocalContext.current
    AppContentCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = AppSurfaceTokens.surfaceContainer(),
        contentPadding = PaddingValues(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppText(card.heading, style = MaterialTheme.typography.titleSmall)
            if (videos.isEmpty()) {
                AppText(
                    "没有匹配的视频，可以缩短关键词或放宽筛选条件。",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
            }
            val visible = if (expanded || card.playlist) videos else videos.take(3)
            visible.forEachIndexed { index, video ->
                val coverUrl = remember(video.cover) { FormatUtils.fixImageUrl(video.cover) }
                val coverRequest = remember(context, coverUrl) {
                    if (coverUrl.isBlank()) null
                    else ImageRequest.Builder(context)
                        .data(coverUrl)
                        .size(288, 162)
                        .crossfade(false)
                        .build()
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(role = Role.Button, onClickLabel = "播放视频") { onPlay(listOf(video), false) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (coverRequest != null) {
                        PageAwareAsyncImage(
                            model = coverRequest,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(92.dp)
                                .height(52.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(AppSurfaceTokens.surfaceContainerHigh()),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        AppText(
                            "${index + 1}. ${video.title}",
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val duration = if (video.duration > 0) formatDurationBrief(video.duration) else "时长未知"
                        AppText(
                            listOf(video.author, duration, video.dateLabel).filter { it.isNotBlank() }.joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (!card.playlist && videos.size > 3) {
                AppTextButton(onClick = { expanded = !expanded }, modifier = Modifier.heightIn(min = 48.dp)) {
                    AppText(if (expanded) "收起" else "展开全部 ${videos.size} 条")
                }
            }
            if (card.queueError != null) {
                AppText(
                    card.queueError,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.error(),
                )
            }
            if (videos.size > 1 || (card.playlist && videos.isNotEmpty())) {
                val duration = if (videos.all { it.duration > 0 }) {
                    " · " + formatDurationBrief(videos.sumOf { it.duration })
                } else " · 部分时长未知"
                AppButton(
                    onClick = { onPlay(videos, true) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    AppText("替换队列并顺序播放 ${videos.size} 条$duration")
                }
            }
        }
    }
}
