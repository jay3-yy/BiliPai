package com.android.purebilibili.feature.following

import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.app.StatusBarScrollableContent
import com.android.purebilibili.navigation3.BiliPaiNavKey
import com.android.purebilibili.navigation3.rememberSystemWindowNavigationControl

import com.android.purebilibili.core.ui.AppContentColors

import coil3.request.crossfade
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.asyncListItemMotion
import com.android.purebilibili.core.ui.components.rememberAsyncListMotionPhase

import com.android.purebilibili.core.ui.AppSpacingTokens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import com.android.purebilibili.core.ui.components.appHorizontalScroll as horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.foundation.shape.CircleShape
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import androidx.compose.foundation.shape.RoundedCornerShape
//  Cupertino Icons - iOS SF Symbols 风格图标
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.automirrored.outlined.Sort
import com.android.purebilibili.core.ui.components.AppWindowAction
import com.android.purebilibili.core.ui.components.AppWindowActionMenu
import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.core.store.TokenManager
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.request.ImageRequest
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.store.FollowingCacheSnapshot
import com.android.purebilibili.core.store.FollowingCacheStore
import com.android.purebilibili.core.ui.ImmersiveAppScaffold as AppScaffold
import com.android.purebilibili.core.ui.AppTopBar
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AdaptivePullToRefreshBox
import com.android.purebilibili.core.ui.OfficialVerifyAvatarBadge
import com.android.purebilibili.core.ui.UserAvatarCornerMarkBadge
import com.android.purebilibili.core.ui.resolveUserAvatarCornerMark
import com.android.purebilibili.core.ui.globalWallpaperAwareBackground
import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.android.purebilibili.core.ui.rememberAppErrorIcon
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppCheckbox
import com.android.purebilibili.core.ui.components.AppCircularProgressIndicator
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppLiquidAwareSearchField
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppSnackbarHost
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.LocalAppTopBarIconBackdrop
import com.android.purebilibili.core.ui.skeleton.ContentSkeletonBlock
import com.android.purebilibili.core.ui.skeleton.rememberStaticSkeletonBlockColor
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.util.responsiveContentWidth
import com.android.purebilibili.data.model.response.FollowingUser
import com.android.purebilibili.data.model.response.RelationTagItem
import com.android.purebilibili.data.repository.ActionRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.android.purebilibili.core.util.PinyinUtils
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.collections.immutable.toPersistentSet
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.util.localizedString
import com.android.purebilibili.core.ui.AppDialogAction

// UI 状态
@Immutable
sealed class FollowingListUiState {
    @Immutable
    object Loading : FollowingListUiState()

    @Immutable
    data class Success(
        val users: ImmutableList<FollowingUser>,
        val total: Int,
        val isLoadingMore: Boolean = false,
        val hasMore: Boolean = true,
        val isRefreshing: Boolean = false,
        val loadError: String? = null,
        val refreshError: String? = null,
    ) : FollowingListUiState() {
        constructor(
            users: List<FollowingUser>,
            total: Int,
            isLoadingMore: Boolean = false,
            hasMore: Boolean = true
        ) : this(
            users = (users as? ImmutableList<FollowingUser>) ?: users.toImmutableList(),
            total = total,
            isLoadingMore = isLoadingMore,
            hasMore = hasMore
        )
    }

    @Immutable
    data class Error(val message: String) : FollowingListUiState()
}

data class BatchUnfollowResult(
    val successCount: Int,
    val failedCount: Int,
    val succeededMids: Set<Long> = emptySet()
)

internal fun toggleFollowingSelection(current: Set<Long>, mid: Long): Set<Long> {
    return if (current.contains(mid)) current - mid else current + mid
}

internal fun resolveFollowingSelectAll(
    visibleMids: List<Long>,
    currentSelected: Set<Long>
): Set<Long> {
    val visibleSet = visibleMids.toSet()
    if (visibleSet.isEmpty()) return currentSelected
    val allSelected = visibleSet.all { currentSelected.contains(it) }
    return if (allSelected) currentSelected - visibleSet else currentSelected + visibleSet
}

internal fun buildBatchUnfollowResultMessage(successCount: Int, failedCount: Int): String {
    return when {
        failedCount == 0 -> localizedString(R.string.w14_unfollow_batch_ok_fmt, "已取消关注 $successCount 位 UP 主", successCount)
        successCount == 0 -> localizedString(R.string.w14_unfollow_batch_fail, "批量取关失败，请稍后重试")
        else -> localizedString(R.string.w14_unfollow_batch_partial_fmt, "已取消关注 $successCount 位，$failedCount 位失败", successCount, failedCount)
    }
}

@Immutable
data class BatchFollowGroupDialogData(
    val tags: ImmutableList<RelationTagItem>,
    val initialSelection: ImmutableSet<Long>,
    val hasMixedSelection: Boolean
)

private const val SPECIAL_FOLLOW_TAG_ID = -10L
private const val DEFAULT_FOLLOW_TAG_ID = 0L
private const val FOLLOW_GROUP_META_FETCH_INTERVAL_MS = 80L
private const val FOLLOWING_PAGE_SIZE = 50
private const val FOLLOWING_CACHE_CONTROL = "no-cache, no-store"
private const val BATCH_UNFOLLOW_INTERVAL_MS = 320L
private const val BATCH_UNFOLLOW_MAX_ATTEMPTS = 3
private const val BATCH_UNFOLLOW_RETRY_BASE_DELAY_MS = 900L

internal fun shouldSkipFollowingReload(
    cachedMid: Long,
    targetMid: Long,
    uiState: FollowingListUiState,
    forceRefresh: Boolean
): Boolean {
    if (forceRefresh) return false
    if (cachedMid != targetMid) return false
    return uiState is FollowingListUiState.Success || uiState is FollowingListUiState.Loading
}

internal fun resolveFollowingRefreshFailureState(
    currentState: FollowingListUiState,
    message: String
): FollowingListUiState {
    return if (currentState is FollowingListUiState.Success && currentState.users.isNotEmpty()) {
        currentState.copy(isLoadingMore = false)
    } else {
        FollowingListUiState.Error(message)
    }
}

internal fun isRetryableBatchOperationError(message: String?): Boolean {
    val text = message.orEmpty()
    if (text.isBlank()) return false
    return text.contains("频繁") ||
        text.contains("过快") ||
        text.contains("风控") ||
        text.contains("稍后") ||
        text.contains("-412") ||
        text.contains("-352") ||
        text.contains("too many", ignoreCase = true) ||
        text.contains("rate", ignoreCase = true)
}

internal fun resolveFollowGroupInitialSelection(groupSets: List<Set<Long>>): Set<Long> {
    if (groupSets.isEmpty()) return emptySet()
    val normalized = groupSets.map { it.filterNot { id -> id == 0L }.toSet() }
    val first = normalized.first()
    val allSame = normalized.all { it == first }
    return if (allSame) first else emptySet()
}

internal fun hasMixedFollowGroupSelection(groupSets: List<Set<Long>>): Boolean {
    if (groupSets.isEmpty()) return false
    val normalized = groupSets.map { it.filterNot { id -> id == 0L }.toSet() }
    return normalized.distinct().size > 1
}

class FollowingListViewModel : ViewModel() {
    private val _uiState = MutableStateFlow<FollowingListUiState>(FollowingListUiState.Loading)
    val uiState = _uiState.asStateFlow()
    private val _ownerName = MutableStateFlow("")
    val ownerName = _ownerName.asStateFlow()

    private val _isBatchUnfollowing = MutableStateFlow(false)
    val isBatchUnfollowing = _isBatchUnfollowing.asStateFlow()

    private val _followGroupTags = MutableStateFlow<ImmutableList<RelationTagItem>>(persistentListOf())
    val followGroupTags = _followGroupTags.asStateFlow()
    private var preferredGroupOrder: Pair<AccountSessionIdentity, List<Long>>? = null
    private var groupOrderRevision = 0L

    private fun orderForCurrentAccount(tags: List<RelationTagItem>): List<RelationTagItem> {
        val preferred = preferredGroupOrder
        return if (preferred != null && preferred.first == TokenManager.accountIdentity.value && currentMid == preferred.first.mid) {
            applyFollowGroupOrder(tags, preferred.second)
        } else tags
    }

    internal fun acceptSavedGroupOrder(identity: AccountSessionIdentity, ordered: List<RelationTagItem>) {
        if (identity != TokenManager.accountIdentity.value || currentMid != identity.mid) return
        val validIds = ordered.map { it.tagid }.toSet()
        val deletedIds = _followGroupTags.value.filter { isSortableFollowGroup(it.tagid) && it.tagid !in validIds }.map { it.tagid }.toSet()
        groupOrderRevision++
        preferredGroupOrder = identity to ordered.map { it.tagid }
        _followGroupTags.update { current ->
            orderForCurrentAccount(replaceSavedFollowGroups(current, ordered)).toImmutableList()
        }
        _groupState.value?.first?.let { tagId ->
            if (tagId in deletedIds) clearSelectedGroup()
        }
    }

    private val _groupState = MutableStateFlow<Pair<Long, FollowingListUiState>?>(null)
    val groupState = _groupState.asStateFlow()

    private var currentMid: Long = 0
    private var currentIdentity: AccountSessionIdentity? = null
    private val removedUserMids = mutableSetOf<Long>()
    private var groupTagsJob: Job? = null
    private var groupMembersJob: Job? = null
    private var nextGroupPage = 1
    private var initialLoadJob: Job? = null
    private var followingGeneration = 0L
    private var followingRequestActive = false
    private var nextFollowingPage = 1
    private var loadRemainingPagesJob: Job? = null

    private fun isCurrent(generation: Long): Boolean =
        generation == followingGeneration && currentIdentity == TokenManager.accountIdentity.value

    fun loadFollowingList(mid: Long, forceRefresh: Boolean = false) {
        if (mid <= 0) return
        val identity = TokenManager.accountIdentity.value
        val sameList = currentMid == mid && currentIdentity == identity
        if (sameList && (initialLoadJob?.isActive == true ||
                shouldSkipFollowingReload(currentMid, mid, _uiState.value, forceRefresh))
        ) return

        val generation = ++followingGeneration
        val previous = if (sameList) _uiState.value as? FollowingListUiState.Success else null
        followingRequestActive = true
        currentMid = mid
        currentIdentity = identity
        initialLoadJob?.cancel()
        loadRemainingPagesJob?.cancel()
        loadRemainingPagesJob = null
        if (!sameList) {
            _ownerName.value = ""
            if (mid != identity.mid) {
                viewModelScope.launch {
                    val response = runCatching {
                        NetworkModule.api.getUserCard(mid = mid, photo = false)
                    }.getOrNull()
                    if (currentMid == mid && response?.code == 0) {
                        _ownerName.value = response.data?.card?.name.orEmpty()
                    }
                }
            }
            removedUserMids.clear()
            nextFollowingPage = 1
            clearSelectedGroup()
            _followGroupTags.value = persistentListOf()
        }
        _uiState.value = previous?.copy(isRefreshing = true, isLoadingMore = false, refreshError = null)
            ?: FollowingListUiState.Loading
        refreshFollowGroupTags()

        initialLoadJob = viewModelScope.launch {
            try {
                val snapshot = if (previous == null && !forceRefresh && mid == identity.mid) {
                    readFollowingSnapshot(mid)
                } else null
                if (!isCurrent(generation)) return@launch
                val cached = previous ?: snapshot?.let {
                    nextFollowingPage = it.nextPage ?: ((it.users.size + FOLLOWING_PAGE_SIZE - 1) / FOLLOWING_PAGE_SIZE + 1)
                    FollowingListUiState.Success(
                        users = it.users,
                        total = it.total,
                        hasMore = it.hasMore ?: isFollowingListIncomplete(it.users.size, it.total),
                    ).also { restored -> _uiState.value = restored.copy(isRefreshing = true) }
                }

                val response = NetworkModule.api.getFollowings(
                    mid, pn = 1, ps = FOLLOWING_PAGE_SIZE, cacheControl = FOLLOWING_CACHE_CONTROL,
                )
                if (!isCurrent(generation)) return@launch
                val data = response.data
                check(response.code == 0 && data != null) {
                    response.message.ifEmpty { localizedString(R.string.w14_load_follow_code_fmt, "加载关注失败（${response.code}）", response.code) }
                }
                val firstPage = mergeFollowingUsersDistinct(emptyList(), data.list.orEmpty(), removedUserMids)
                val keepVerifiedPages = cached != null &&
                    canReuseFollowingPages(cached.users, cached.total, firstPage, data.total)
                if (!keepVerifiedPages) nextFollowingPage = 2
                val users = if (keepVerifiedPages) {
                    firstPage + cached.users.drop(firstPage.size)
                } else {
                    firstPage
                }
                val hasMore = if (keepVerifiedPages) {
                    cached.hasMore || forceRefresh && isFollowingListIncomplete(users.size, data.total)
                } else {
                    firstPage.isNotEmpty() && isFollowingListIncomplete(firstPage.size, data.total)
                }
                publishFollowingUsers(mid, data.total, users, hasMore)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isCurrent(generation)) return@launch
                val message = e.message ?: localizedString(R.string.w14_load_follow_err, "加载关注失败")
                _uiState.update { current ->
                    when (val failure = resolveFollowingRefreshFailureState(current, message)) {
                        is FollowingListUiState.Success -> failure.copy(isRefreshing = false, refreshError = message)
                        else -> failure
                    }
                }
            } finally {
                if (isCurrent(generation)) followingRequestActive = false
            }
        }
    }

    private suspend fun readFollowingSnapshot(mid: Long): FollowingCacheSnapshot? {
        val context = NetworkModule.appContext ?: return null
        FollowingCacheStore.awaitPendingSave(mid)
        return withContext(Dispatchers.IO) { FollowingCacheStore.getSnapshot(context, mid) }
    }

    // 全量加载只允许由用户显式触发；普通滚动每次仅请求一页。
    fun loadAllForSearch() {
        if (followingRequestActive || loadRemainingPagesJob?.isActive == true) return
        val generation = followingGeneration
        loadRemainingPagesJob = viewModelScope.launch {
            try {
                while (isCurrent(generation)) {
                    val current = _uiState.value as? FollowingListUiState.Success ?: break
                    if (!current.hasMore || !loadNextFollowingPage(generation)) break
                }
            } finally {
                if (isCurrent(generation)) loadRemainingPagesJob = null
            }
        }
    }

    private suspend fun loadNextFollowingPage(generation: Long): Boolean {
        val current = _uiState.value as? FollowingListUiState.Success ?: return false
        if (!isCurrent(generation) || followingRequestActive || !current.hasMore) return false
        followingRequestActive = true
        _uiState.update { state ->
            (state as? FollowingListUiState.Success)?.copy(isLoadingMore = true, loadError = null) ?: state
        }
        val mid = currentMid
        val page = nextFollowingPage
        try {
            val response = NetworkModule.api.getFollowings(
                mid, pn = page, ps = FOLLOWING_PAGE_SIZE, cacheControl = FOLLOWING_CACHE_CONTROL,
            )
            if (!isCurrent(generation)) return false
            val data = response.data
            check(response.code == 0 && data != null) {
                response.message.ifEmpty { localizedString(R.string.w14_load_more_code_fmt, "加载更多失败（${response.code}）", response.code) }
            }
            val incoming = data.list.orEmpty()
            val latest = _uiState.value as? FollowingListUiState.Success ?: return false
            val previousCount = latest.users.size
            val merged = mergeFollowingUsersOffMain(latest.users, incoming)
            if (!isCurrent(generation)) return false
            // 只有「本页有内容」且「合并后确有新增」才继续，避免服务器重复返回同一页时无限翻页。
            val hasProgress = shouldContinueFollowingPagination(
                previousCount = previousCount,
                mergedCount = merged.size,
                incomingCount = incoming.size,
                total = data.total
            )
            if (merged.size > previousCount) nextFollowingPage = page + 1
            publishFollowingUsers(mid, data.total, merged, hasProgress)
            return true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isCurrent(generation)) {
                _uiState.update { state ->
                    (state as? FollowingListUiState.Success)?.copy(loadError = e.message ?: localizedString(R.string.w14_load_more_failed, "加载更多失败")) ?: state
                }
            }
            return false
        } finally {
            if (isCurrent(generation)) {
                followingRequestActive = false
                _uiState.update { state ->
                    (state as? FollowingListUiState.Success)?.copy(isLoadingMore = false) ?: state
                }
            }
        }
    }

    fun loadMore() {
        if (followingRequestActive || loadRemainingPagesJob?.isActive == true || currentMid <= 0L) return
        val generation = followingGeneration
        loadRemainingPagesJob = viewModelScope.launch {
            try {
                loadNextFollowingPage(generation)
            } finally {
                if (isCurrent(generation)) loadRemainingPagesJob = null
            }
        }
    }

    private suspend fun mergeFollowingUsersOffMain(
        currentUsers: List<FollowingUser>,
        incomingUsers: List<FollowingUser>
    ): MutableList<FollowingUser> {
        val removedMids = removedUserMids.toSet()
        return withContext(Dispatchers.Default) {
            mergeFollowingUsersDistinct(
                currentUsers = currentUsers,
                incomingUsers = incomingUsers,
                removedUserMids = removedMids
            ).toMutableList()
        }
    }

    private fun publishFollowingUsers(
        mid: Long,
        total: Int,
        users: List<FollowingUser>,
        hasMore: Boolean
    ) {
        val safeTotal = total.coerceAtLeast(users.size)
        _uiState.value = FollowingListUiState.Success(
            users = users.toImmutableList(),
            total = safeTotal,
            hasMore = hasMore,
        )
        persistFollowingCache(mid, safeTotal, users, hasMore)
    }

    suspend fun batchUnfollow(targetUsers: List<Long>): BatchUnfollowResult {
        if (targetUsers.isEmpty()) {
            return BatchUnfollowResult(successCount = 0, failedCount = 0)
        }
        if (_isBatchUnfollowing.value) {
            return BatchUnfollowResult(successCount = 0, failedCount = targetUsers.size)
        }

        val identity = currentIdentity
        val targetMid = currentMid
        if (identity != TokenManager.accountIdentity.value) return BatchUnfollowResult(0, targetUsers.size)
        _isBatchUnfollowing.value = true
        val successMids = mutableSetOf<Long>()
        var failedCount = 0
        try {
            targetUsers.forEachIndexed { index, userMid ->
                if (identity != TokenManager.accountIdentity.value || targetMid != currentMid) {
                    return BatchUnfollowResult(successMids.size, targetUsers.size - successMids.size, successMids)
                }
                val success = unfollowWithRetry(userMid, identity)
                if (success) {
                    successMids.add(userMid)
                } else {
                    failedCount += 1
                }
                if (index < targetUsers.lastIndex) {
                    delay(BATCH_UNFOLLOW_INTERVAL_MS)
                }
            }
            if (successMids.isNotEmpty() && identity == TokenManager.accountIdentity.value && targetMid == currentMid) {
                removedUserMids.addAll(successMids)
                applyRemovedUsers(successMids)
                com.android.purebilibili.core.events.BrandSuccessEvents.followChanged(
                    following = false,
                    detail = if (failedCount == 0) localizedString(R.string.w14_unfollowed_short_fmt, "已取关 ${successMids.size} 位 UP 主", successMids.size)
                        else localizedString(R.string.w14_unfollowed_partial_fmt, "已取关 ${successMids.size} 位，${failedCount} 位失败", successMids.size, failedCount)
                )
            }
            return BatchUnfollowResult(
                successCount = successMids.size,
                failedCount = failedCount,
                succeededMids = successMids
            )
        } finally {
            _isBatchUnfollowing.value = false
        }
    }

    private suspend fun unfollowWithRetry(mid: Long, identity: AccountSessionIdentity?): Boolean {
        repeat(BATCH_UNFOLLOW_MAX_ATTEMPTS) { attempt ->
            if (identity != TokenManager.accountIdentity.value) return false
            val result = ActionRepository.followUser(mid, follow = false, emitBrandFeedback = false)
            if (result.isSuccess) return true

            val message = result.exceptionOrNull()?.message
            val retryable = isRetryableBatchOperationError(message)
            if (!retryable || attempt >= BATCH_UNFOLLOW_MAX_ATTEMPTS - 1) {
                return false
            }

            val backoffMs = BATCH_UNFOLLOW_RETRY_BASE_DELAY_MS * (attempt + 1)
            delay(backoffMs)
        }
        return false
    }

    private fun applyRemovedUsers(removedMids: Set<Long>) {
        _groupState.update { entry ->
            if (entry == null) return@update null
            val group = entry.second as? FollowingListUiState.Success ?: return@update entry
            val users = group.users.filterNot { it.mid in removedMids }.toImmutableList()
            entry.first to group.copy(users = users, total = users.size)
        }
        _uiState.update { state ->
            val current = state as? FollowingListUiState.Success ?: return@update state
            val remaining = current.users.filterNot { it.mid in removedMids }.toImmutableList()
            val total = (current.total - removedMids.size).coerceAtLeast(remaining.size)
            current.copy(users = remaining, total = total, hasMore = current.hasMore && remaining.size < total)
        }
        (_uiState.value as? FollowingListUiState.Success)?.let { updated ->
            persistFollowingCache(currentMid, updated.total, updated.users, updated.hasMore)
        }
        refreshFollowGroupTags()
    }

    private fun persistFollowingCache(mid: Long, total: Int, users: List<FollowingUser>, hasMore: Boolean) {
        val identity = currentIdentity ?: return
        if (mid != identity.mid || identity != TokenManager.accountIdentity.value) return
        val context = NetworkModule.appContext ?: return
        FollowingCacheStore.saveSnapshot(context, identity, total, users, nextFollowingPage, hasMore)
    }

    private fun refreshFollowGroupTags() {
        val identity = currentIdentity ?: return
        if (identity.mid != currentMid) return
        groupTagsJob?.cancel()
        val revision = groupOrderRevision
        groupTagsJob = viewModelScope.launch {
            ActionRepository.getFollowGroupTags().onSuccess { tags ->
                if (identity != TokenManager.accountIdentity.value || identity != currentIdentity ||
                    identity.mid != currentMid || revision != groupOrderRevision
                ) return@onSuccess
                _followGroupTags.value = orderForCurrentAccount(tags).toImmutableList()
            }
        }
    }

    fun clearSelectedGroup() {
        groupMembersJob?.cancel()
        _groupState.value = null
    }

    fun loadFollowGroup(tagId: Long, forceRefresh: Boolean = false) {
        val identity = currentIdentity ?: return
        if (identity != TokenManager.accountIdentity.value || identity.mid != currentMid) return
        val current = _groupState.value?.takeIf { it.first == tagId }
        val previous = current?.second as? FollowingListUiState.Success
        if (current != null && groupMembersJob?.isActive == true &&
            (!forceRefresh || previous?.isLoadingMore != true)
        ) return
        if (!forceRefresh && previous != null) return
        groupMembersJob?.cancel()
        _groupState.value = tagId to (previous?.copy(isRefreshing = true, isLoadingMore = false, refreshError = null)
            ?: FollowingListUiState.Loading)
        groupMembersJob = viewModelScope.launch {
            loadFollowGroupPage(tagId, identity, page = 1, previous = previous)
        }
    }

    fun loadMoreGroup(tagId: Long) {
        val identity = currentIdentity ?: return
        if (identity != TokenManager.accountIdentity.value || identity.mid != currentMid ||
            groupMembersJob?.isActive == true
        ) return
        val current = _groupState.value?.takeIf { it.first == tagId }?.second as? FollowingListUiState.Success ?: return
        if (!current.hasMore) return
        groupMembersJob = viewModelScope.launch {
            _groupState.value = tagId to current.copy(isLoadingMore = true, loadError = null)
            loadFollowGroupPage(tagId, identity, nextGroupPage, current)
        }
    }

    private suspend fun loadFollowGroupPage(
        tagId: Long,
        identity: AccountSessionIdentity,
        page: Int,
        previous: FollowingListUiState.Success?,
    ) {
        val result = ActionRepository.getFollowGroupUsersPage(tagId, page)
        if (identity != TokenManager.accountIdentity.value || identity != currentIdentity ||
            identity.mid != currentMid || _groupState.value?.first != tagId
        ) return
        val incoming = result.getOrElse { error ->
            val message = error.message ?: localizedString(R.string.w14_load_group_members_err, "加载分组成员失败")
            val failure = when {
                previous == null -> FollowingListUiState.Error(message)
                page == 1 -> previous.copy(isRefreshing = false, isLoadingMore = false, refreshError = message)
                else -> previous.copy(isLoadingMore = false, loadError = message)
            }
            _groupState.value = tagId to failure
            return
        }
        val currentUsers = if (page == 1) emptyList() else previous?.users.orEmpty()
        val users = mergeFollowingUsersDistinct(currentUsers, incoming, removedUserMids)
        val state = FollowingListUiState.Success(
            users = users,
            total = users.size,
            hasMore = incoming.size >= ActionRepository.FOLLOW_GROUP_USERS_PAGE_SIZE && users.size > currentUsers.size,
        )
        nextGroupPage = page + 1
        _groupState.value = tagId to state
    }

    suspend fun prepareBatchGroupDialogData(targetMids: List<Long>): Result<BatchFollowGroupDialogData> {
        val identity = currentIdentity
        val targetMid = currentMid
        return try {
            val mids = targetMids.distinct()
            val tags = ActionRepository.getFollowGroupTags().getOrThrow()
                .filter { it.tagid != DEFAULT_FOLLOW_TAG_ID }
            val groupSets = mids.mapIndexed { index, mid ->
                if (index > 0) delay(FOLLOW_GROUP_META_FETCH_INTERVAL_MS)
                check(identity == TokenManager.accountIdentity.value && targetMid == currentMid) { localizedString(R.string.w14_interaction_acc_changed, "交互账号已变更") }
                ActionRepository.getUserFollowGroupIds(mid).getOrThrow()
            }
            check(identity == TokenManager.accountIdentity.value && targetMid == currentMid) { localizedString(R.string.w14_interaction_acc_changed, "交互账号已变更") }
            Result.success(
                BatchFollowGroupDialogData(
                    tags = tags.toImmutableList(),
                    initialSelection = resolveFollowGroupInitialSelection(groupSets).toImmutableSet(),
                    hasMixedSelection = hasMixedFollowGroupSelection(groupSets)
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveBatchGroupSelection(targetMids: List<Long>, selectedTagIds: Set<Long>): Result<Boolean> {
        val identity = currentIdentity
        val targetMid = currentMid
        if (identity != TokenManager.accountIdentity.value) {
            return Result.failure(IllegalStateException(localizedString(R.string.w14_interaction_acc_changed, "交互账号已变更")))
        }
        val result = ActionRepository.overwriteFollowGroupIds(targetMids.toSet(), selectedTagIds)
        if (result.getOrDefault(false) && identity == TokenManager.accountIdentity.value && targetMid == currentMid) {
            refreshFollowGroupTags()
            _groupState.value?.first?.let { tagId ->
                groupMembersJob?.cancel()
                groupMembersJob = null
                loadFollowGroup(tagId, forceRefresh = true)
            }
        }
        return result
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FollowingListScreen(
    mid: Long,
    onBack: () -> Unit,
    onUserClick: (Long) -> Unit,  // 点击跳转到 UP 主空间
    onFansClick: (Long) -> Unit,
    onOpenAiAnalysis: (() -> Unit)? = null,
    viewModel: FollowingListViewModel = viewModel()
) {
    val allState by viewModel.uiState.collectAsStateWithLifecycle()
    val ownerName by viewModel.ownerName.collectAsStateWithLifecycle()
    val groupState by viewModel.groupState.collectAsStateWithLifecycle()
    val accountIdentity by TokenManager.accountIdentity.collectAsStateWithLifecycle()
    val plugins by com.android.purebilibili.core.plugin.PluginManager.pluginsFlow.collectAsStateWithLifecycle()
    val aiAssistantEnabled = remember(plugins) {
        plugins.firstOrNull { it.plugin.id == com.android.purebilibili.core.plugin.BuiltinPluginIds.SETTINGS_ASSISTANT }?.enabled == true
    }
    var showGroupOrder by remember(mid, accountIdentity) { mutableStateOf(false) }

    val isBatchUnfollowing by viewModel.isBatchUnfollowing.collectAsStateWithLifecycle()
    val followGroupTags by viewModel.followGroupTags.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val bulletinController = com.android.purebilibili.core.ui.components.LocalAppBulletinController.current
    val scope = rememberCoroutineScope()
    fun showFollowingFeedback(
        message: String,
        tone: com.android.purebilibili.core.ui.components.AppBulletinTone =
            com.android.purebilibili.core.ui.components.AppBulletinTone.Neutral,
    ) {
        if (bulletinController != null) {
            bulletinController.show(message = message, tone = tone)
        } else {
            scope.launch { snackbarHostState.showSnackbar(message) }
        }
    }
    val pullRefreshState = rememberPullToRefreshState()
    val ownList = mid > 0L && mid == accountIdentity.mid
    val screenTitle = when {
        ownList -> stringResource(R.string.w14_my_following)
        ownerName.isNotBlank() -> stringResource(R.string.w14_user_following_fmt, ownerName)
        else -> stringResource(R.string.w14_msg_tab_follow)
    }
    var selectedGroupFilter by remember(mid, accountIdentity) { mutableStateOf<Long?>(null) }
    val selectedTag = selectedGroupFilter.takeIf { ownList }
    val uiState = if (selectedTag == null) allState else {
        groupState?.takeIf { it.first == selectedTag }?.second ?: FollowingListUiState.Loading
    }
    val isPullRefreshing = (uiState as? FollowingListUiState.Success)?.isRefreshing == true
    val listState = rememberLazyListState()

    LaunchedEffect(mid, accountIdentity) {
        viewModel.loadFollowingList(mid)
    }

    fun refreshVisibleList() {
        if (selectedTag == null) viewModel.loadFollowingList(mid, forceRefresh = true)
        else viewModel.loadFollowGroup(selectedTag, forceRefresh = true)
    }

    fun loadMoreVisible() {
        if (selectedTag == null) viewModel.loadMore() else viewModel.loadMoreGroup(selectedTag)
    }

    val context = androidx.compose.ui.platform.LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var isEditMode by remember(mid, accountIdentity) { mutableStateOf(false) }
    var selectedMids by remember(mid, accountIdentity) { mutableStateOf(setOf<Long>()) }
    var showBatchUnfollowConfirm by remember(mid, accountIdentity) { mutableStateOf(false) }
    var showBatchGroupDialog by remember(mid, accountIdentity) { mutableStateOf(false) }
    StatusBarScrollableContent(
        listState,
        enabled = !isEditMode && !showGroupOrder && !showBatchUnfollowConfirm && !showBatchGroupDialog,
    )
    var groupDialogLoading by remember { mutableStateOf(false) }
    var groupDialogSaving by remember { mutableStateOf(false) }
    var groupDialogTags by remember { mutableStateOf<ImmutableList<RelationTagItem>>(persistentListOf()) }
    var groupDialogSelection by remember { mutableStateOf<ImmutableSet<Long>>(persistentSetOf()) }
    var groupDialogMixed by remember { mutableStateOf(false) }

    val allSuccess = allState as? FollowingListUiState.Success
    val successState = uiState as? FollowingListUiState.Success
    val followedUsers = successState?.users ?: persistentListOf()
    val filteredUsers = remember(followedUsers, searchQuery) {
        if (searchQuery.isBlank()) followedUsers
        else followedUsers.filter {
            PinyinUtils.matches(it.uname, searchQuery) ||
                PinyinUtils.matches(it.sign, searchQuery)
        }
    }
    val lastFollowingMid = followedUsers.lastOrNull()?.mid
    val canAutoLoad = selectedTag == null && searchQuery.isBlank() &&
        successState?.hasMore == true && successState.loadError == null && !isEditMode
    val latestCanAutoLoad by rememberUpdatedState(canAutoLoad)
    val latestLastFollowingMid by rememberUpdatedState(lastFollowingMid)
    LaunchedEffect(listState, mid, accountIdentity, viewModel) {
        snapshotFlow {
            val lastMid = latestLastFollowingMid
            latestCanAutoLoad && lastMid != null && listState.isScrollInProgress &&
                listState.layoutInfo.visibleItemsInfo.any { it.key == lastMid }
        }.collect { nearEnd ->
            if (nearEnd) viewModel.loadMore()
        }
    }
    val visibleMids = remember(filteredUsers) { filteredUsers.map { it.mid } }
    val selectedCount = selectedMids.size
    val hasSelection = selectedCount > 0

    AppScaffold(
        blurContentReady = uiState !is FollowingListUiState.Loading,
        snackbarHost = {
            if (bulletinController == null) {
                AppSnackbarHost(hostState = snackbarHostState)
            }
        },
        topBar = {
            Column {
            AppTopBar(
                title = screenTitle,
                navigationIcon = {
                    AppIconButton(onClick = onBack) {
                        AppIcon(rememberAppBackIcon(), contentDescription = stringResource(R.string.w14_back))
                    }
                },
                actions = {
                    if (!isEditMode) {
                        if (ownList) {
                            AppWindowActionMenu(groups = listOf(buildList {
                                if (aiAssistantEnabled && onOpenAiAnalysis != null) {
                                    add(
                                        AppWindowAction(
                                            label = "AI 解读我的关注",
                                            icon = com.android.purebilibili.core.ui.rememberAppSparklesIcon(),
                                            enabled = !isBatchUnfollowing,
                                            onClick = onOpenAiAnalysis,
                                        )
                                    )
                                }
                                add(AppWindowAction(label = stringResource(R.string.w14_fans_list), icon = Icons.Outlined.People, onClick = { onFansClick(mid) }))
                                add(
                                    AppWindowAction(
                                        label = stringResource(R.string.w14_follow_group_order_title), icon = Icons.AutoMirrored.Outlined.Sort,
                                        enabled = !isBatchUnfollowing,
                                        onClick = { showGroupOrder = true },
                                    )
                                )
                            })) { AppIcon(Icons.Outlined.MoreVert, stringResource(R.string.w14_follow_manage_cd)) }
                        } else {
                            AppTextButton(onClick = { onFansClick(mid) }) { AppText(stringResource(R.string.w14_fans_title)) }
                        }
                    }
                    if (allSuccess?.hasMore == true) {
                        AppTextButton(
                            onClick = viewModel::loadAllForSearch,
                            enabled = !allSuccess.isLoadingMore && !allSuccess.isRefreshing,
                        ) {
                            AppText(stringResource(if (allSuccess.isLoadingMore) R.string.w14_loading else R.string.w14_load_all))
                        }
                    }
                    if (successState != null) {
                        AppTextButton(
                            onClick = {
                                isEditMode = !isEditMode
                                if (!isEditMode) {
                                    selectedMids = emptySet()
                                }
                            },
                            enabled = !isBatchUnfollowing
                        ) {
                            AppText(stringResource(if (isEditMode) R.string.w14_done else R.string.w14_manage))
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = AppSurfaceTokens.chromeBackground()
                )
            )
            // 🔍 搜索栏
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppSpacingTokens.Medium, vertical = AppSpacingTokens.ExtraSmall)
            ) {
                AppLiquidAwareSearchField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = stringResource(R.string.w14_search_loaded_ups),
                    modifier = Modifier.fillMaxWidth(),
                    backdrop = LocalAppTopBarIconBackdrop.current,
                    isScrollInProgressProvider = { listState.isScrollInProgress },
                )
            }

            }
        },
        bottomBar = {
            if (isEditMode && successState != null) {
                // Page placement is shared by native and glass UI; keep component geometry
                // at its own defaults and let Scaffold reserve the measured bottom-bar height.
                AppSurface(
                    tonalElevation = AppSpacingTokens.ExtraSmall - AppSpacingTokens.Micro / 2,
                    shadowElevation = AppSpacingTokens.ExtraSmall - AppSpacingTokens.Micro / 2
                ) {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                            .padding(horizontal = AppSpacingTokens.Large, vertical = AppSpacingTokens.Small + AppSpacingTokens.Micro),
                        horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Medium),
                        verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small),
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        AppOutlinedButton(
                            onClick = {
                                selectedMids = resolveFollowingSelectAll(
                                    visibleMids = visibleMids,
                                    currentSelected = selectedMids
                                )
                            },
                            enabled = !isBatchUnfollowing
                        ) {
                            val allVisibleSelected = visibleMids.isNotEmpty() &&
                                visibleMids.all { selectedMids.contains(it) }
                            AppText(stringResource(if (allVisibleSelected) R.string.w14_deselect_all else R.string.w14_select_current))
                        }

                        AppOutlinedButton(
                            onClick = {
                                showBatchGroupDialog = true
                                groupDialogLoading = true
                                scope.launch {
                                    val result = viewModel.prepareBatchGroupDialogData(selectedMids.toList())
                                    result.onSuccess { dialogData ->
                                        groupDialogTags = dialogData.tags
                                        groupDialogSelection = dialogData.initialSelection
                                        groupDialogMixed = dialogData.hasMixedSelection
                                    }.onFailure {
                                        showBatchGroupDialog = false
                                        showFollowingFeedback(
                                            context.getString(R.string.w14_load_groups_err_fmt, it.message.orEmpty()),
                                            com.android.purebilibili.core.ui.components.AppBulletinTone.Warning,
                                        )
                                    }
                                    groupDialogLoading = false
                                }
                            },
                            enabled = hasSelection && !isBatchUnfollowing
                        ) {
                            AppText(stringResource(R.string.w14_set_group))
                        }

                        AppButton(
                            onClick = { showBatchUnfollowConfirm = true },
                            enabled = hasSelection && !isBatchUnfollowing
                        ) {
                            if (isBatchUnfollowing) {
                                AppCircularProgressIndicator(
                                    modifier = Modifier.size(AppSpacingTokens.Large),
                                    strokeWidth = AppSpacingTokens.Micro,
                                    color = AppContentColors.onAccent()
                                )
                            } else {
                                AppText(stringResource(R.string.w14_unfollow_count_fmt, selectedCount))
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .globalWallpaperAwareBackground()
        ) {
            Box(
                modifier = Modifier.weight(1f)
            ) {
                // 加载中 / 出错 / 成功共用同一个 LazyColumn：骨架行与真实用户行使用同一种
                // contentType，数据到达时是 item 原地替换，列表不会被整棵重建，首屏不跳。
                val errorState = uiState as? FollowingListUiState.Error
                val showInitialSkeleton = uiState is FollowingListUiState.Loading
                val listMotionPhase = rememberAsyncListMotionPhase(
                    scopeKey = Triple(mid, selectedTag, searchQuery),
                    showSkeleton = showInitialSkeleton,
                    contentAvailable = filteredUsers.isNotEmpty(),
                )

                        // Scaffold + search sit above this box; indicator at list region top.
                        AdaptivePullToRefreshBox(
                            isRefreshing = isPullRefreshing,
                            onRefresh = { if (!isPullRefreshing) refreshVisibleList() },
                            state = pullRefreshState,
                            indicatorTopInset = padding.calculateTopPadding(),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            LazyColumn(
                                state = listState,
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                    top = padding.calculateTopPadding(),
                                    bottom = padding.calculateBottomPadding(),
                                ),
                                modifier = Modifier
                                    .responsiveContentWidth(resolveFollowingListMaxWidth())
                                    .fillMaxSize(),
                            ) {
                                if (ownList && followGroupTags.isNotEmpty()) {
                                    item(key = "following_group_filters", contentType = "following_group_filters") {
                                        Row(
                                            modifier = Modifier.fillMaxWidth()
                                                .horizontalScroll(rememberScrollState())
                                                .padding(horizontal = AppSpacingTokens.Medium, vertical = AppSpacingTokens.ExtraSmall),
                                            horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small),
                                        ) {
                                            AppFilterChip(
                                                selected = selectedTag == null,
                                                onClick = {
                                                    if (selectedTag != null) listState.requestScrollToItem(0)
                                                    selectedGroupFilter = null
                                                    viewModel.clearSelectedGroup()
                                                },
                                                label = { AppText(stringResource(R.string.w14_all)) },
                                            )
                                            followGroupTags.forEach { chip ->
                                                AppFilterChip(
                                                    selected = selectedTag == chip.tagid,
                                                    onClick = {
                                                        if (selectedTag != chip.tagid) listState.requestScrollToItem(0)
                                                        selectedGroupFilter = chip.tagid
                                                        viewModel.loadFollowGroup(chip.tagid)
                                                    },
                                                    label = {
                                                        val label = if (chip.tagid == SPECIAL_FOLLOW_TAG_ID && chip.count == 0) {
                                                            chip.name
                                                        } else "${chip.name} ${chip.count}"
                                                        AppText(label)
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }

                                when {
                                    showInitialSkeleton -> {
                                        items(
                                            count = FOLLOWING_LIST_SKELETON_ROW_COUNT,
                                            key = { index -> "following_skeleton_$index" },
                                            contentType = { FOLLOWING_USER_ROW_CONTENT_TYPE }
                                        ) { index ->
                                            FollowingUserRowSkeleton(
                                                modifier = asyncListItemMotion(listMotionPhase),
                                                slotIndex = index,
                                            )
                                        }
                                    }

                                    errorState != null -> {
                                        item(key = "following_error") {
                                            Box(
                                                Modifier
                                                    .fillMaxWidth()
                                                    .fillParentMaxHeight(0.6f),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                    AppSurface(
                                                        shape = CircleShape,
                                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                                        modifier = Modifier.size(64.dp),
                                                    ) {
                                                        Box(
                                                            modifier = Modifier.fillMaxSize(),
                                                            contentAlignment = Alignment.Center,
                                                        ) {
                                                            AppIcon(
                                                                imageVector = rememberAppErrorIcon(),
                                                                contentDescription = null,
                                                                tint = AppContentColors.secondaryText(),
                                                                modifier = Modifier.size(30.dp),
                                                            )
                                                        }
                                                    }
                                                    Spacer(Modifier.height(AppSpacingTokens.Large))
                                                    AppText(errorState.message, color = AppContentColors.secondaryText())
                                                    Spacer(Modifier.height(AppSpacingTokens.Large))
                                                    AppButton(onClick = ::refreshVisibleList) {
                                                        AppText(stringResource(R.string.w14_retry))
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    successState != null -> {
                                        successState.refreshError?.let { message ->
                                            item(key = "following_refresh_error") {
                                                AppTextButton(onClick = ::refreshVisibleList) { AppText(stringResource(R.string.w14_msg_retry_fmt, message)) }
                                            }
                                        }
                                        if (filteredUsers.isEmpty() && searchQuery.isNotBlank()) {
                                            item(key = "following_no_result") {
                                                Box(
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .fillParentMaxHeight(0.6f),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    AppText(stringResource(R.string.w14_no_matching_ups), color = AppContentColors.secondaryText())
                                                }
                                            }
                                        }

                                        // 统计信息
                                        item {
                                            AnimatedFollowingCountText(
                                                targetText = when {
                                                    isEditMode -> stringResource(R.string.w14_selected_people_fmt, selectedCount)
                                                    searchQuery.isBlank() && selectedTag == null ->
                                                        stringResource(R.string.w14_total_following_fmt, successState.total)
                                                    searchQuery.isBlank() && successState.hasMore ->
                                                        stringResource(R.string.w14_group_loaded_fmt, filteredUsers.size)
                                                    searchQuery.isBlank() -> stringResource(R.string.w14_group_count_fmt, filteredUsers.size)
                                                    else -> stringResource(R.string.w14_found_results_fmt, filteredUsers.size)
                                                },
                                                modifier = Modifier.padding(horizontal = AppSpacingTokens.Large, vertical = AppSpacingTokens.Medium)
                                            ) { text, animatedModifier ->
                                                AppText(
                                                    text = text,
                                                    fontSize = MaterialTheme.typography.labelMedium.fontSize,
                                                    color = AppContentColors.secondaryText(),
                                                    modifier = animatedModifier
                                                )
                                            }
                                        }

                                        if (selectedTag != null && followedUsers.isEmpty()) {
                                            item(key = "following_empty_group") {
                                                AppText(
                                                    stringResource(R.string.w14_group_empty_ups),
                                                    color = AppContentColors.secondaryText(),
                                                    modifier = Modifier.padding(AppSpacingTokens.Large),
                                                )
                                            }
                                        }

                                        items(
                                            items = filteredUsers,
                                            key = { it.mid },
                                            contentType = { FOLLOWING_USER_ROW_CONTENT_TYPE }
                                        ) { user ->
                                            FollowingUserItem(
                                                user = user,
                                                isEditMode = isEditMode,
                                                isSelected = selectedMids.contains(user.mid),
                                                onFansClick = { onFansClick(user.mid) },
                                                modifier = asyncListItemMotion(listMotionPhase),
                                                onClick = {
                                                    if (isEditMode) {
                                                        selectedMids = toggleFollowingSelection(selectedMids, user.mid)
                                                    } else {
                                                        onUserClick(user.mid)
                                                    }
                                                }
                                            )
                                        }

                                        if (searchQuery.isBlank() && successState.hasMore) {
                                            item(key = "following_load_more", contentType = "following_load_more") {
                                                Box(
                                                    modifier = Modifier.fillMaxWidth().padding(AppSpacingTokens.Large),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    if (successState.isLoadingMore) {
                                                        AdaptiveLoadingIndicator()
                                                    } else {
                                                        AppTextButton(
                                                            onClick = ::loadMoreVisible,
                                                            enabled = !isPullRefreshing,
                                                        ) {
                                                            AppText(successState.loadError?.let { stringResource(R.string.w14_msg_retry_fmt, it) } ?: stringResource(R.string.w14_load_more))
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (showBatchUnfollowConfirm) {
                            AppAlertDialog(
                                onDismissRequest = {
                                    if (!isBatchUnfollowing) showBatchUnfollowConfirm = false
                                },
                                title = { AppText(stringResource(R.string.w14_batch_unfollow_title)) },
                                text = { AppText(stringResource(R.string.w14_batch_unfollow_confirm_fmt, selectedCount)) },
                                confirmButton = {
                                    AppDialogAction(
                                        onClick = {
                                            val targets = selectedMids.toList()
                                            scope.launch {
                                                val result = viewModel.batchUnfollow(targets)
                                                showFollowingFeedback(
                                                    buildBatchUnfollowResultMessage(
                                                        successCount = result.successCount,
                                                        failedCount = result.failedCount
                                                    )
                                                )
                                                selectedMids = selectedMids - result.succeededMids
                                                if (selectedMids.isEmpty()) {
                                                    isEditMode = false
                                                }
                                                showBatchUnfollowConfirm = false
                                            }
                                        },
                                        enabled = !isBatchUnfollowing
                                    ) {
                                        AppText(stringResource(R.string.w14_confirm))
                                    }
                                },
                                dismissButton = {
                                    AppDialogAction(
                                        onClick = { showBatchUnfollowConfirm = false },
                                        enabled = !isBatchUnfollowing
                                    ) {
                                        AppText(stringResource(R.string.w14_cancel))
                                    }
                                }
                            )
                        }

                        if (showBatchGroupDialog) {
                            AppAlertDialog(
                                onDismissRequest = {
                                    if (!groupDialogSaving) showBatchGroupDialog = false
                                },
                                title = { AppText(stringResource(R.string.w14_batch_set_group_title)) },
                                text = {
                                    if (groupDialogLoading) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = AppSpacingTokens.Medium),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            AdaptiveLoadingIndicator()
                                        }
                                    } else {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(max = resolveFollowingBatchGroupDialogMaxHeight())
                                                .verticalScroll(rememberScrollState())
                                        ) {
                                            if (groupDialogMixed) {
                                                AppText(
                                                    text = stringResource(R.string.w14_group_mismatch_note),
                                                    color = AppContentColors.secondaryText(),
                                                    fontSize = MaterialTheme.typography.labelSmall.fontSize,
                                                    modifier = Modifier.padding(bottom = AppSpacingTokens.Small)
                                                )
                                            }
                                            if (groupDialogTags.isEmpty()) {
                                                AppText(
                                                    text = stringResource(R.string.w14_no_groups_default_note),
                                                    color = AppContentColors.secondaryText(),
                                                    fontSize = MaterialTheme.typography.labelMedium.fontSize
                                                )
                                            } else {
                                                groupDialogTags.forEach { tag ->
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clickable {
                                                                groupDialogSelection = if (groupDialogSelection.contains(tag.tagid)) {
                                                                    groupDialogSelection.toPersistentSet().remove(tag.tagid)
                                                                } else {
                                                                    groupDialogSelection.toPersistentSet().add(tag.tagid)
                                                                }
                                                            }
                                                            .padding(vertical = AppSpacingTokens.ExtraSmall + AppSpacingTokens.Micro),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        AppCheckbox(
                                                            checked = groupDialogSelection.contains(tag.tagid),
                                                            onCheckedChange = { checked ->
                                                                groupDialogSelection = if (checked == true) {
                                                                    groupDialogSelection.toPersistentSet().add(tag.tagid)
                                                                } else {
                                                                    groupDialogSelection.toPersistentSet().remove(tag.tagid)
                                                                }
                                                            }
                                                        )
                                                        AppText(
                                                            text = "${tag.name} (${tag.count})",
                                                            fontSize = MaterialTheme.typography.labelMedium.fontSize,
                                                            color = AppContentColors.primaryText()
                                                        )
                                                    }
                                                }
                                            }
                                            AppText(
                                                text = stringResource(R.string.w14_overwrite_group_warn),
                                                color = AppContentColors.secondaryText(),
                                                fontSize = MaterialTheme.typography.labelSmall.fontSize,
                                                modifier = Modifier.padding(top = AppSpacingTokens.Small)
                                            )
                                        }
                                    }
                                },
                                confirmButton = {
                                    AppDialogAction(
                                        onClick = {
                                            groupDialogSaving = true
                                            scope.launch {
                                                val result = viewModel.saveBatchGroupSelection(
                                                    targetMids = selectedMids.toList(),
                                                    selectedTagIds = groupDialogSelection
                                                )
                                                result.onSuccess {
                                                    showBatchGroupDialog = false
                                                    showFollowingFeedback(
                                                        context.getString(R.string.w14_groups_saved),
                                                        com.android.purebilibili.core.ui.components.AppBulletinTone.Success,
                                                    )
                                                }.onFailure {
                                                    showFollowingFeedback(
                                                        context.getString(R.string.w14_groups_save_err_fmt, it.message.orEmpty()),
                                                        com.android.purebilibili.core.ui.components.AppBulletinTone.Warning,
                                                    )
                                                }
                                                groupDialogSaving = false
                                            }
                                        },
                                        enabled = !groupDialogLoading && !groupDialogSaving
                                    ) {
                                        if (groupDialogSaving) {
                                            AppCircularProgressIndicator(
                                                modifier = Modifier.size(AppSpacingTokens.Large),
                                                strokeWidth = AppSpacingTokens.Micro,
                                                color = AppContentColors.onAccent()
                                            )
                                        } else {
                                            AppText(stringResource(R.string.w14_ok))
                                        }
                                    }
                                },
                                dismissButton = {
                                    AppDialogAction(
                                        onClick = { showBatchGroupDialog = false },
                                        enabled = !groupDialogSaving
                                    ) {
                                        AppText(stringResource(R.string.w14_cancel))
                                    }
                                }
                            )
                        }
            }
        }
    }
    if (showGroupOrder && accountIdentity.mid == mid) {
        FollowGroupOrderDialog(
            ownerMid = mid,
            onDismiss = { showGroupOrder = false },
            onSaved = { identity, ordered ->
                viewModel.acceptSavedGroupOrder(identity, ordered)
                selectedGroupFilter?.takeIf { isSortableFollowGroup(it) }?.let { selected ->
                    if (ordered.none { it.tagid == selected }) selectedGroupFilter = null
                }
                showFollowingFeedback(
                    context.getString(R.string.w14_group_order_saved),
                    com.android.purebilibili.core.ui.components.AppBulletinTone.Success,
                )
            },
        )
    }
}

@Composable
private fun AnimatedFollowingCountText(
    targetText: String,
    modifier: Modifier = Modifier,
    content: @Composable (String, Modifier) -> Unit
) {
    if (!com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current ||
        com.android.purebilibili.core.ui.LocalSystemReduceMotion.current
    ) {
        content(targetText, modifier)
        return
    }
    val standardMotionSpec = AppMotionTokens.standardSpec<Float>()

    AnimatedContent(
        targetState = targetText,
        transitionSpec = {
            (fadeIn(animationSpec = standardMotionSpec) togetherWith
                fadeOut(animationSpec = standardMotionSpec)) using
                SizeTransform(clip = false)
        },
        label = "following-count-fade"
    ) { text ->
        content(
            text,
            modifier
        )
    }
}

/**
 * 关注用户行的 lazy item 身份。骨架行与真实用户行共用同一个 contentType，加载完成时
 * LazyList 才能在原地替换 item，而不是「整批删除 + 整批新增」重建可视区。
 */
private const val FOLLOWING_USER_ROW_CONTENT_TYPE = "following_user_row"

/** 首屏骨架行数，与原来的 itemCount 同量级，避免加载完成后列表长度突变。 */
private const val FOLLOWING_LIST_SKELETON_ROW_COUNT = 10

/**
 * 关注用户行骨架：对齐 [FollowingUserItem] 的布局（水平 16dp / 垂直 12dp 内边距、
 * 48dp 头像、昵称 + 签名两行）。行高基本一致，列表不会被突然撑长或缩短。
 *
 * 色块用固定色：骨架与真实行在同一个 LazyColumn 内原地替换，切换时只应看到「内容淡入」。
 */
@Composable
private fun FollowingUserRowSkeleton(
    modifier: Modifier = Modifier,
    slotIndex: Int = 0,
) {
    val blockColor = rememberStaticSkeletonBlockColor()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpacingTokens.Large, vertical = AppSpacingTokens.Medium),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ContentSkeletonBlock(
            color = blockColor,
            shape = CircleShape,
            modifier = Modifier.size(AppSpacingTokens.TripleExtraLarge),
        )
        Spacer(Modifier.width(AppSpacingTokens.Medium))
        Column(modifier = Modifier.weight(1f)) {
            ContentSkeletonBlock(
                color = blockColor,
                modifier = Modifier
                    .fillMaxWidth(if (slotIndex % 2 == 0) 0.32f else 0.26f)
                    .height(AppSpacingTokens.Medium + AppSpacingTokens.ExtraSmall),
            )
            Spacer(Modifier.height(AppSpacingTokens.ExtraSmall))
            ContentSkeletonBlock(
                color = blockColor,
                modifier = Modifier
                    .fillMaxWidth(if (slotIndex % 3 == 0) 0.58f else 0.44f)
                    .height(AppSpacingTokens.Small),
            )
        }
    }
}

@Composable
private fun FollowingUserItem(
    user: FollowingUser,
    isEditMode: Boolean,
    isSelected: Boolean,
    onFansClick: () -> Unit,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val officialBadge = remember(user.officialVerify) {
        resolveFollowingOfficialVerifyBadge(user.officialVerify)
    }
    val followingSinceLabel = remember(user.mtime) {
        formatFollowingSinceLabel(user.mtime)
    }
    val userControl = if (isEditMode) null else rememberSystemWindowNavigationControl(
        BiliPaiNavKey.Space(user.mid),
        AppShapes.container(ContainerLevel.Card),
        onClick,
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = userControl?.onClick ?: onClick)
            .padding(horizontal = AppSpacingTokens.Large, vertical = AppSpacingTokens.Medium),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f).then(userControl?.modifier ?: Modifier),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 头像
            Box(modifier = Modifier.size(AppSpacingTokens.TripleExtraLarge)) {
                val avatarContext = LocalContext.current
                val avatarRequest = remember(avatarContext, user.face) {
                    ImageRequest.Builder(avatarContext)
                        .data(FormatUtils.fixImageUrl(user.face))
                        .size(192, 192)
                        .crossfade(false)
                        .build()
                }
                PageAwareAsyncImage(
                    model = avatarRequest,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .matchParentSize()
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
                if (officialBadge != null) {
                    OfficialVerifyAvatarBadge(
                        badge = officialBadge,
                        modifier = Modifier.align(Alignment.BottomEnd)
                    )
                } else {
                    UserAvatarCornerMarkBadge(
                        mark = resolveUserAvatarCornerMark(
                            officialType = null,
                            vipStatus = user.vip?.vipStatus,
                        ),
                        modifier = Modifier.align(Alignment.BottomEnd),
                        badgeSize = 14.dp,
                    )
                }
            }

            Spacer(Modifier.width(AppSpacingTokens.Medium))

            // 用户信息
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AppText(
                        text = user.uname,
                        fontSize = MaterialTheme.typography.bodyMedium.fontSize,
                        fontWeight = FontWeight.Medium,
                        color = AppContentColors.primaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                if (followingSinceLabel.isNotEmpty()) {
                    Spacer(Modifier.height(AppSpacingTokens.ExtraSmall))
                    AppText(
                        text = followingSinceLabel,
                        fontSize = MaterialTheme.typography.labelSmall.fontSize,
                        color = AppContentColors.accent(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (user.sign.isNotEmpty()) {
                    Spacer(Modifier.height(AppSpacingTokens.ExtraSmall))
                    AppText(
                        text = user.sign,
                        fontSize = MaterialTheme.typography.labelSmall.fontSize,
                        color = AppContentColors.secondaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (isEditMode) {
            AppCheckbox(
                checked = isSelected,
                onCheckedChange = { onClick() }
            )
        } else {
            val fans = rememberSystemWindowNavigationControl(
                BiliPaiNavKey.Following(user.mid, fans = true),
                CircleShape,
                onFansClick,
            )
            AppTextButton(onClick = fans.onClick, modifier = fans.modifier) { AppText(stringResource(R.string.w14_fans_title)) }
        }
    }
}
