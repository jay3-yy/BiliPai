// File: feature/audio/screen/PlayHistorySheet.kt
package com.android.purebilibili.feature.audio.screen

import com.android.purebilibili.core.ui.AppContentColors

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.store.PlayHistoryEntry
import com.android.purebilibili.core.store.PlayHistoryStore
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.util.FormatUtils
import androidx.compose.ui.platform.LocalContext

/** 最近播放：按播放时间倒序展示，含播放次数。点击立即切歌。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayHistorySheet(
    onPlay: (PlayHistoryEntry) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val entries by remember(context) {
        PlayHistoryStore.recent(context, limit = 50)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = AppContentColors.primaryText()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, top = 4.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    AppText(
                        text = "最近播放",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    if (entries.isNotEmpty()) {
                        AppText(
                            text = "共 ${entries.size} 首",
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText(),
                        )
                    }
                }
                AppIconButton(onClick = onDismiss) {
                    AppIcon(
                        imageVector = MusicPlayerIcons.Close,
                        contentDescription = "关闭",
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            if (entries.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .background(AppContentColors.primaryText().copy(alpha = 0.08f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        AppIcon(
                            imageVector = MusicPlayerIcons.History,
                            contentDescription = null,
                            tint = AppContentColors.secondaryText(),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    AppText(
                        text = "暂无播放记录",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    AppText(
                        text = "去听几首歌吧，听过的曲目会出现在这里。",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
            } else {
                LazyColumn {
                    items(
                        items = entries,
                        key = { "${it.bvid}:${it.cid}" },
                        contentType = { "play_history_entry" },
                    ) { entry ->
                        val sizedCoverUrl = remember(entry.cover) {
                            FormatUtils.buildSizedImageUrl(entry.cover, width = 160, height = 160)
                        }
                        val subtitle = remember(entry.owner, entry.playCount) {
                            "${entry.owner.ifBlank { "未知 UP" }} · 播放 ${entry.playCount} 次"
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPlay(entry) }
                                .padding(horizontal = 20.dp, vertical = 8.dp)
                        ) {
                            PageAwareAsyncImage(
                                model = sizedCoverUrl,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                AppText(
                                    text = entry.title.ifBlank { entry.bvid },
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                AppText(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppContentColors.secondaryText(),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            AppIcon(
                                imageVector = MusicPlayerIcons.Play,
                                contentDescription = null,
                                tint = AppContentColors.secondaryText().copy(alpha = 0.72f),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}
