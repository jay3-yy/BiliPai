package com.android.purebilibili.feature.list

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed
import com.android.purebilibili.core.ui.rememberVisualWorkActive
import com.android.purebilibili.data.model.response.HistoryBusiness
import com.android.purebilibili.data.model.response.HistoryItem
import com.android.purebilibili.data.model.response.Stat
import com.android.purebilibili.data.repository.SharedContentRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

private val historyStatsRequests = Semaphore(2)

@Composable
internal fun rememberHistoryPlaybackStats(item: HistoryItem, visible: Boolean): Stat? {
    item.playbackStats?.let { return it }
    if (item.business != HistoryBusiness.ARCHIVE) return null
    val bvid = item.videoItem.bvid
    val aid = item.videoItem.id
    if (bvid.isBlank() && aid <= 0L) return null

    val account = TokenManager.accountIdentity.collectAsStateWithLifecycle().value
    val cached = remember(bvid, aid, account) {
        SharedContentRepository.cachedDetailInfo(bvid, aid)?.stat
    }
    var result by remember(bvid, aid, account) { mutableStateOf<Result<Stat>?>(null) }
    val active = rememberVisualWorkActive()
    val shouldFetch = visible && active && LocalPageImageLoadingAllowed.current
    LaunchedEffect(bvid, aid, account, shouldFetch) {
        if (!shouldFetch || cached != null || result != null) return@LaunchedEffect
        delay(150)
        val fetched = historyStatsRequests.withPermit {
            SharedContentRepository.detail(bvid, aid).map { it.stat }
        }
        if (account == TokenManager.accountIdentity.value) result = fetched
    }
    return cached ?: result?.getOrNull()
}
