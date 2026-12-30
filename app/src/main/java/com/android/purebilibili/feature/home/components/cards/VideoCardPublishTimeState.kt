package com.android.purebilibili.feature.home.components.cards

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.ui.rememberVisualWorkActive
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.data.repository.SharedContentRepository
import com.android.purebilibili.feature.video.ui.section.resolveCompactPublishTimeRowText
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

private val publishTimeRequests = Semaphore(2)

internal fun VideoItem.canFetchVideoCardPublishTime(): Boolean =
    contentType.isBlank() || contentType == "av"

/** 缺失时间只为当前可见视频按需补取，复用账号隔离的详情缓存。 */
@Composable
internal fun rememberVideoCardPublishTimeText(
    video: VideoItem,
    enabled: Boolean,
    imageWorkAllowed: State<Boolean>,
): String {
    if (!enabled) return ""
    val lfmtCtx = androidx.compose.ui.platform.LocalContext.current
    if (video.pubdate > 0L) return resolveCompactPublishTimeRowText(video.pubdate) { ts, now -> com.android.purebilibili.core.util.LocalizedFormatUtils.formatPublishTime(lfmtCtx, ts, now) }
    return rememberMissingVideoCardPublishTimeText(video, imageWorkAllowed)
}

@Composable
private fun rememberMissingVideoCardPublishTimeText(
    video: VideoItem,
    imageWorkAllowed: State<Boolean>,
): String {
    val accountIdentity by TokenManager.accountIdentity.collectAsStateWithLifecycle()
    var fetchedPubdate by remember(video.bvid, video.aid, accountIdentity) { mutableLongStateOf(0L) }
    var attempted by remember(video.bvid, video.aid, accountIdentity) { mutableStateOf(false) }
    val cachedPubdate = SharedContentRepository.cachedDetailInfo(video.bvid, video.aid)?.pubdate ?: 0L
    val pubdate = cachedPubdate.takeIf { it > 0L } ?: fetchedPubdate
    val visualWorkActive = rememberVisualWorkActive()
    val latestBaseAllowed = rememberUpdatedState(
        video.canFetchVideoCardPublishTime() && visualWorkActive
    )

    LaunchedEffect(video.bvid, video.aid, accountIdentity, pubdate, imageWorkAllowed) {
        if (pubdate > 0L || attempted) return@LaunchedEffect
        snapshotFlow { latestBaseAllowed.value && imageWorkAllowed.value }
            .distinctUntilChanged()
            .collectLatest { allowed ->
                if (!allowed || pubdate > 0L || attempted) return@collectLatest
                val cached = SharedContentRepository.cachedDetailInfo(video.bvid, video.aid)?.pubdate ?: 0L
                if (cached > 0L) {
                    fetchedPubdate = cached
                    attempted = true
                    return@collectLatest
                }
                // 快速滑过的卡片不发起请求；离开视口时取消等待。
                delay(150)
                val result = publishTimeRequests.withPermit {
                    SharedContentRepository.detail(video.bvid, video.aid)
                }
                fetchedPubdate = result.getOrNull()?.pubdate?.takeIf { it > 0L } ?: 0L
                attempted = true
            }
    }
    val lfmtCtx = androidx.compose.ui.platform.LocalContext.current
    return resolveCompactPublishTimeRowText(pubdate) { ts, now -> com.android.purebilibili.core.util.LocalizedFormatUtils.formatPublishTime(lfmtCtx, ts, now) }
}
