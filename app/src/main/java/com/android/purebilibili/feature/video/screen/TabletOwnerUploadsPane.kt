package com.android.purebilibili.feature.video.screen

import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.components.rememberContentImageDimFilter
import com.android.purebilibili.core.ui.AppContentColors

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.key
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.R

@Composable
internal fun TabletOwnerUploadsPane(
    mid: Long,
    onVideoClick: (String, android.os.Bundle?) -> Unit,
    uploads: TabletOwnerUploadsViewModel = viewModel(key = "tablet_owner_uploads_$mid")
) {
    val account by TokenManager.accountIdentity.collectAsStateWithLifecycle()
    val state by uploads.state.collectAsStateWithLifecycle()
    LaunchedEffect(mid, account) { uploads.load(mid, account) }
    key(mid, account) {
        val current = state.takeIf { it.account == account && it.mid == mid } ?: TabletOwnerUploadsState()
        val lfmtContext = androidx.compose.ui.platform.LocalContext.current
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(
                current.videos,
                key = { it.bvid.ifBlank { it.aid.toString() } },
                contentType = { "upload" },
            ) { video ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(AppShapes.container(ContainerLevel.Card))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .clickable {
                            onVideoClick(
                                video.bvid,
                                buildVideoNavigationOptions(
                                    coverUrl = FormatUtils.fixImageUrl(video.pic),
                                ),
                            )
                        }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val coverAspectRatio = com.android.purebilibili.core.ui.nonGridVideoCardCoverAspectRatio()
                    PageAwareAsyncImage(
                        colorFilter = rememberContentImageDimFilter(),
                        model = FormatUtils.fixImageUrl(video.pic),
                        contentDescription = video.title,
                        contentScale = com.android.purebilibili.feature.home.resolveHomeFeedCoverContentScale(coverAspectRatio),
                        modifier = Modifier
                            .width(112.dp)
                            .aspectRatio(coverAspectRatio)
                            .clip(AppShapes.container(ContainerLevel.Chip))
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        AppText(
                            text = video.title,
                            maxLines = 2,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        AppText(
                            text = buildString {
                                append(lfmtContext.getString(R.string.w10v_views_stat_fmt, com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, video.play.toLong())))
                                video.danmaku?.let { count ->
                                    append(lfmtContext.getString(R.string.w10v_danmaku_stat_dot_fmt, com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, count.toLong())))
                                }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = AppContentColors.secondaryText()
                        )
                    }
                }
            }
            if (current.loading || current.failed || current.hasMore || current.videos.isEmpty()) {
                item(key = "uploads_footer", contentType = "status") {
                    Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                        when {
                            current.failed -> AppTextButton(onClick = uploads::loadMoreOrRetry) {
                                AppText(stringResource(R.string.w14_spc_video_load_retry))
                            }
                            current.loading -> AdaptiveLoadingIndicator()
                            current.hasMore -> {
                                LaunchedEffect(current.videos.size) { uploads.loadMoreOrRetry() }
                                AdaptiveLoadingIndicator()
                            }
                            else -> AppText(stringResource(R.string.w10v_no_uploads_yet))
                        }
                    }
                }
            }
        }
    }
}
