package com.android.purebilibili.feature.space

import android.app.Application
import android.net.Uri
import androidx.paging.LoadState
import androidx.paging.PagingConfig
import com.android.purebilibili.core.paging.ForwardPagingSession
import kotlinx.coroutines.flow.update
import com.android.purebilibili.core.refresh.FavoriteFolderUpdateBus
import com.android.purebilibili.core.store.FavoriteFolderCoverCache
import com.android.purebilibili.data.model.response.FavoriteInfo
import com.android.purebilibili.data.repository.CommentRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.data.model.response.FavFolder
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.data.repository.FavoriteRepository
import com.android.purebilibili.feature.list.BaseListViewModel
import com.android.purebilibili.feature.list.resolveFavoriteErrorMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.CancellationException
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.store.CollectionArchiveOrder
import com.android.purebilibili.core.store.collectionSeasonSortReverse
import com.android.purebilibili.core.store.collectionSeriesSortQuery
import com.android.purebilibili.core.store.defaultCollectionArchiveOrder
import com.android.purebilibili.core.store.usesIndependentCollectionGrid

class SeasonSeriesDetailViewModel(application: Application) : BaseListViewModel(application, "") {

    private val spaceApi = NetworkModule.spaceApi
    
    // Parameters
    private var type: String = "" // "season" or "series"
    private var id: Long = 0
    private var mid: Long = 0
    private var ownerName: String = ""
    private var pageTitle: String = ""

    val isFavoriteDetail: Boolean
        get() = type == SpaceCollectionDetailType.FAVORITE.raw ||
            type == SpaceCollectionDetailType.FAVORITE_SEASON.raw ||
            type == SpaceCollectionDetailType.FAVORITE_RANDOM_ALL.raw

    internal val isRandomAllFavorite: Boolean
        get() = type == SpaceCollectionDetailType.FAVORITE_RANDOM_ALL.raw

    internal val isSeasonCollectionDetail: Boolean
        get() = type == SpaceCollectionDetailType.SEASON.raw ||
            type == SpaceCollectionDetailType.FAVORITE_SEASON.raw

    val collectionGroupKey: String
        get() = "collection:${type.ifBlank { "list" }}:$id"

    val collectionGroupTitle: String
        get() = pageTitle.trim()

    val canBatchDownloadCollection: Boolean
        get() = id > 0L && SpaceCollectionDetailType.fromRaw(type) != null

    val canCopyFavoriteResources: Boolean
        get() = id > 0L && mid > 0L && canCopySpaceFavoriteResources(type, TokenManager.midCache)

    val canManageFavoriteResources: Boolean
        get() = id > 0L && canManageSpaceFavoriteResources(type, favoriteFolderOwnerMid, TokenManager.midCache)

    internal val favoriteOrderFolderId: Long get() = id
    internal val favoriteOrderOwnerMid: Long get() = favoriteFolderOwnerMid

    internal fun onFavoriteResourceOrderSaved() {
        if (!canManageFavoriteResources) return
        _favoriteDetailSortOrder.value = FavoriteDetailSortOrder.NEWEST_FIRST
        loadData()
    }

    private val _favoriteFolderInfo = MutableStateFlow<FavoriteInfo?>(null)
    val favoriteFolderInfo = _favoriteFolderInfo.asStateFlow()
    private val _favoriteDetailSortOrder = MutableStateFlow(FavoriteDetailSortOrder.NEWEST_FIRST)
    internal val favoriteDetailSortOrder = _favoriteDetailSortOrder.asStateFlow()
    val canSortFavoriteFolder: Boolean get() = type == "favorite"
    private var favoriteFolderOwnerMid = 0L
    val canEditFavoriteFolder: Boolean
        get() = canManageSpaceFavoriteResources(type, favoriteFolderOwnerMid, TokenManager.midCache)
    val canShareFavoriteFolder: Boolean
        get() = type == "favorite" && id > 0L && (TokenManager.midCache ?: 0L) > 0L &&
            _favoriteFolderInfo.value?.let { (it.attr and 1) == 0 } == true

    private var pagingSession: ForwardPagingSession<CollectionDetailPageKey, CollectionDetailPageChunk>? = null
    private var pagingJob: Job? = null
    private var requestGeneration = 0L

    override fun loadData(showLoading: Boolean) {
        val generation = ++requestGeneration
        pagingJob?.cancel()
        pagingSession = null
        _isLoadingMoreState.value = false
        _hasMoreState.value = false
        if (id <= 0L) {
            _uiState.update { it.copy(isLoading = false, items = emptyList()) }
            return
        }
        val identity = accountRequests.identity
        val requestType = type
        val requestId = id
        val requestMid = mid
        val requestOwner = ownerName
        val ordinaryFavorite = requestType == SpaceCollectionDetailType.FAVORITE.raw
        val randomAllFavorite = requestType == SpaceCollectionDetailType.FAVORITE_RANDOM_ALL.raw
        val favoriteDetail = isFavoriteDetail
        val favoriteSort = _favoriteDetailSortOrder.value
        val archiveOrder = _archiveOrder.value
        val oldestFirst = ordinaryFavorite && favoriteSort == FavoriteDetailSortOrder.OLDEST_FIRST
        val randomBrowse = ordinaryFavorite && favoriteSort == FavoriteDetailSortOrder.RANDOM
        _uiState.update { it.copy(isLoading = showLoading || it.items.isEmpty(), error = null, loadMoreError = null) }
        var appliedPages = 0
        lateinit var session: ForwardPagingSession<CollectionDetailPageKey, CollectionDetailPageChunk>
        session = ForwardPagingSession(
            config = PagingConfig(pageSize = 1, initialLoadSize = 1, prefetchDistance = 1, enablePlaceholders = false),
            sourceFactory = {
                if (randomAllFavorite) {
                    favoriteRandomAllPagingSource(
                        loadFolders = {
                            val targetMid = TokenManager.midCache ?: 0L
                            check(targetMid > 0L) { localizedString(R.string.w14_please_login, "请先登录") }
                            val folders = FavoriteRepository.getFavFolders(targetMid).getOrThrow()
                            currentCoroutineContext().ensureActive()
                            folders.map { folder ->
                                com.android.purebilibili.feature.list.resolveFavoriteFolderMediaId(folder) to folder.media_count
                            }
                        },
                        loadSlot = { slot ->
                            val data = FavoriteRepository.getFavoriteList(
                                mediaId = slot.mediaId,
                                pn = slot.pageNumber,
                                order = FavoriteDetailSortOrder.NEWEST_FIRST.serverOrder,
                            ).getOrThrow()
                            currentCoroutineContext().ensureActive()
                            val slotOwnerMid = data.info?.upper?.mid?.takeIf { it > 0L }
                                ?: data.info?.mid?.takeIf { it > 0L } ?: requestMid
                            val items = data.medias.orEmpty().map {
                                it.toVideoItem(ownerFallbackMid = slotOwnerMid, ownerFallbackName = requestOwner)
                            }
                            CollectionDetailServerPage(
                                items = items,
                                hasMore = data.has_more,
                                invalidCount = data.medias.orEmpty().count { it.attr != 0 },
                            )
                        },
                    )
                } else {
                var resolvedOwnerMid = requestMid
                collectionDetailPagingSource(ordinaryFavorite, oldestFirst, randomBrowse = randomBrowse) { number ->
                    when (requestType) {
                        "season" -> seasonArchivePage(requestMid, requestId, number, requestOwner, archiveOrder)
                        "series" -> seriesArchivePage(requestMid, requestId, number, requestOwner, archiveOrder)
                        SpaceCollectionDetailType.FAVORITE_SEASON.raw -> {
                            if (archiveOrder == CollectionArchiveOrder.DESCENDING && requestMid > 0L) {
                                seasonArchivePage(requestMid, requestId, number, requestOwner, archiveOrder)
                            } else {
                                val response = FavoriteRepository.getFavoriteSeasonList(seasonId = requestId, pn = number)
                                val data = response.getOrThrow()
                                currentCoroutineContext().ensureActive()
                                data.info?.let { info ->
                                    resolvedOwnerMid = info.upper?.mid?.takeIf { it > 0L }
                                        ?: info.mid.takeIf { it > 0L } ?: resolvedOwnerMid
                                }
                                val items = data.medias.orEmpty().map {
                                    it.toVideoItem(ownerFallbackMid = resolvedOwnerMid, ownerFallbackName = requestOwner)
                                }
                                CollectionDetailServerPage(
                                    items = items,
                                    hasMore = resolveSpaceCollectionHasMore(requestType, items.size, data.has_more),
                                    info = data.info,
                                    invalidCount = data.medias.orEmpty().count { it.attr != 0 },
                                )
                            }
                        }
                        else -> {
                            val response = if (ordinaryFavorite) {
                                FavoriteRepository.getFavoriteList(mediaId = requestId, pn = number, order = favoriteSort.serverOrder)
                            } else FavoriteRepository.getFavoriteSeasonList(seasonId = requestId, pn = number)
                            val data = response.getOrThrow()
                            currentCoroutineContext().ensureActive()
                            data.info?.let { info ->
                                resolvedOwnerMid = info.upper?.mid?.takeIf { it > 0L }
                                    ?: info.mid.takeIf { it > 0L } ?: resolvedOwnerMid
                            }
                            if (ordinaryFavorite && !(randomBrowse && number > 1)) check(data.medias?.isNotEmpty() == true || data.info?.media_count == 0) {
                                localizedString(R.string.w14_spc_fav_page_empty, "收藏夹分页数据为空，请重试")
                            }
                            val items = data.medias.orEmpty().map {
                                it.toVideoItem(ownerFallbackMid = resolvedOwnerMid, ownerFallbackName = requestOwner)
                            }
                            CollectionDetailServerPage(
                                items = items,
                                hasMore = resolveSpaceCollectionHasMore(requestType, items.size, data.has_more),
                                info = data.info,
                                invalidCount = data.medias.orEmpty().count { it.attr != 0 },
                            )
                        }
                    }
                }
                }
            },
            onChanged = { pages, states ->
                if (pagingSession === session && generation == requestGeneration && accountRequests.isCurrent(identity) && states != null) {
                    val refreshError = (states.refresh as? LoadState.Error)?.error
                    val appendError = (states.append as? LoadState.Error)?.error
                    val ready = states.refresh is LoadState.NotLoading && pages.isNotEmpty()
                    if (ready && pages.size > appliedPages && ordinaryFavorite) {
                        pages.lastOrNull()?.page?.info?.let(::updateFavoriteResourceInfo)
                    }
                    val readyItems = if (ready) pages.flatMap { it.page.items } else null
                    _uiState.update { current ->
                        current.copy(
                            items = readyItems ?: current.items,
                            isLoading = states.refresh is LoadState.Loading && (showLoading || current.items.isEmpty()),
                            error = refreshError?.let { error ->
                                if (favoriteDetail) resolveFavoriteErrorMessage(error)
                                else error.message ?: localizedString(R.string.w14_load_failed, "加载失败")
                            },
                            loadMoreError = appendError?.let { error ->
                                if (favoriteDetail) resolveFavoriteErrorMessage(error)
                                else error.message ?: localizedString(R.string.w14_load_more_failed, "加载更多失败，请稍后重试")
                            },
                        )
                    }
                    _isLoadingMoreState.value = states.append is LoadState.Loading
                    val hasMore = !states.append.endOfPaginationReached
                    _hasMoreState.value = hasMore
                    if (ready && favoriteDetail && readyItems != null) {
                        val last = pages.last()
                        val serverExpectedCount = pages.lastOrNull { it.page.info != null }?.page?.info?.media_count
                        val invalidTotal = pages.sumOf { it.page.invalidCount }
                        _favoriteDetailProgressState.update { prev ->
                            FavoriteDetailProgressState(
                                loadedCount = readyItems.size,
                                expectedCount = serverExpectedCount ?: prev.expectedCount,
                                currentPage = last.number,
                                lastAddedCount = last.page.items.size,
                                invalidCount = invalidTotal,
                                hasMore = hasMore,
                            )
                        }
                    }
                    if (ready) appliedPages = pages.size
                }
            }
        )
        pagingSession = session
        pagingJob = accountRequests.launch { session.run() }
    }

    internal fun changeFavoriteDetailSortOrder(order: FavoriteDetailSortOrder): Boolean {
        if (!canSortFavoriteFolder ||
            (order == _favoriteDetailSortOrder.value && order != FavoriteDetailSortOrder.RANDOM) ||
            _uiState.value.isLoading || isLoadingMore || _isManagingState.value) return false
        _favoriteDetailSortOrder.value = order
        loadData()
        return true
    }

    private val _archiveOrder = MutableStateFlow(CollectionArchiveOrder.ASCENDING)
    internal val archiveOrder = _archiveOrder.asStateFlow()

    internal val canSortCollectionArchives: Boolean
        get() = usesIndependentCollectionGrid(type) && id > 0L &&
            (type != SpaceCollectionDetailType.FAVORITE_SEASON.raw || mid > 0L)

    internal fun changeCollectionArchiveOrder(order: CollectionArchiveOrder): Boolean {
        if (!canSortCollectionArchives || order == _archiveOrder.value ||
            _uiState.value.isLoading || isLoadingMore || _isManagingState.value) return false
        _archiveOrder.value = order
        loadData()
        return true
    }

    private val isLoadingMore: Boolean get() = _isLoadingMoreState.value
    
    private val _isLoadingMoreState = MutableStateFlow(false)
    val isLoadingMoreState = _isLoadingMoreState.asStateFlow()
    
    private val _hasMoreState = MutableStateFlow(true)
    val hasMoreState = _hasMoreState.asStateFlow()
    override fun onAccountChanged() {
        ++requestGeneration
        pagingJob?.cancel()
        favoriteFolderOwnerMid = 0L
        _favoriteFolderInfo.value = null
        pagingSession = null
        _isLoadingMoreState.value = false
        _hasMoreState.value = true
        _favoriteDetailProgressState.value = FavoriteDetailProgressState()
        _transferFolders.value = emptyList()
        _isManagingState.value = false
        val currentTitle = pageTitle
        val canRemove = canManageFavoriteResources
        _uiState.update {
            it.copy(
                title = currentTitle,
                canRemoveItems = canRemove,
            )
        }
        if (id > 0L) loadData()
    }


    data class FavoriteDetailProgressState(
        val loadedCount: Int = 0,
        val expectedCount: Int = 0,
        val currentPage: Int = 1,
        val lastAddedCount: Int = 0,
        val invalidCount: Int = 0,
        val hasMore: Boolean = false
    )

    private val _favoriteDetailProgressState = MutableStateFlow(FavoriteDetailProgressState())
    val favoriteDetailProgressState = _favoriteDetailProgressState.asStateFlow()

    internal fun init(
        type: String,
        id: Long,
        mid: Long,
        title: String,
        ownerName: String = "",
        initialSortOrder: FavoriteDetailSortOrder = FavoriteDetailSortOrder.NEWEST_FIRST,
        initialArchiveOrder: CollectionArchiveOrder? = null,
    ) {
        if (this.type != type || this.id != id || this.mid != mid) {
            _favoriteDetailSortOrder.value = if (type == SpaceCollectionDetailType.FAVORITE.raw) {
                initialSortOrder
            } else {
                FavoriteDetailSortOrder.NEWEST_FIRST
            }
            _archiveOrder.value = initialArchiveOrder ?: defaultCollectionArchiveOrder(type)
        }
        ++requestGeneration
        pagingJob?.cancel()
        _favoriteFolderInfo.value = null
        favoriteFolderOwnerMid = 0L
        pagingSession = null
        _isLoadingMoreState.value = false
        val request = resolveSpaceCollectionDetailRequest(type, id, mid, title)
        if (request == null) {
            this.type = ""
            this.id = 0L
            this.mid = 0L
            this.ownerName = ownerName
            this.pageTitle = title
            _hasMoreState.value = false
            _uiState.update {
                it.copy(
                    title = title,
                    items = emptyList(),
                    isLoading = false,
                    canRemoveItems = false,
                    error = null,
                    loadMoreError = null,
                )
            }
            return
        }
        this.type = request.type.raw
        this.id = request.id
        this.mid = request.mid
        this.ownerName = ownerName
        this.pageTitle = request.title
        _favoriteDetailProgressState.value = FavoriteDetailProgressState()
        val canRemove = canManageFavoriteResources
        _uiState.update {
            it.copy(
                title = request.title,
                canRemoveItems = canRemove,
            )
        }
        loadData()
    }

    override suspend fun fetchItems(): List<VideoItem> = _uiState.value.items

    private suspend fun seasonArchivePage(
        mid: Long,
        seasonId: Long,
        page: Int,
        ownerName: String,
        order: CollectionArchiveOrder,
    ): CollectionDetailServerPage {
        val response = spaceApi.getSeasonArchives(
            mid,
            seasonId,
            page,
            sortReverse = collectionSeasonSortReverse(order),
        )
        check(response.code == 0) {
            localizedString(R.string.w14_spc_load_col_err_fmt, "加载合集失败：${response.code}", response.code)
        }
        val data = checkNotNull(response.data) { localizedString(R.string.w14_spc_col_incomplete, "合集内容响应不完整，请重试") }
        return CollectionDetailServerPage(
            data.archives.map { mapSeasonArchiveToVideoItem(it, mid, ownerName) },
            resolveSpaceCollectionHasMore(SpaceCollectionDetailType.SEASON.raw, data.archives.size),
        )
    }

    private suspend fun seriesArchivePage(
        mid: Long,
        seriesId: Long,
        page: Int,
        ownerName: String,
        order: CollectionArchiveOrder,
    ): CollectionDetailServerPage {
        val response = spaceApi.getSeriesArchives(
            mid,
            seriesId,
            page,
            sort = collectionSeriesSortQuery(order),
        )
        check(response.code == 0) {
            localizedString(R.string.w14_spc_load_series_err_fmt, "加载系列失败：${response.code}", response.code)
        }
        val data = checkNotNull(response.data) { localizedString(R.string.w14_spc_series_incomplete, "系列内容响应不完整，请重试") }
        return CollectionDetailServerPage(
            data.archives.map { mapSeriesArchiveToVideoItem(it, mid, ownerName) },
            resolveSpaceCollectionHasMore(SpaceCollectionDetailType.SERIES.raw, data.archives.size),
        )
    }

    private fun updateFavoriteResourceInfo(info: FavoriteInfo) {
        _favoriteFolderInfo.value = info
        favoriteFolderOwnerMid = info.upper?.mid?.takeIf { it > 0L } ?: info.mid
        mid = favoriteFolderOwnerMid.takeIf { it > 0L } ?: mid
        if (info.title.isNotBlank()) pageTitle = info.title
        val currentTitle = pageTitle
        val canRemove = canManageFavoriteResources
        _uiState.update {
            it.copy(
                title = currentTitle,
                canRemoveItems = canRemove,
            )
        }
    }


    // ---- 收藏夹详情批量管理 ----

    private val _transferFolders = MutableStateFlow<List<FavFolder>>(emptyList())
    val transferFolders = _transferFolders.asStateFlow()

    private val _isLoadingTransferFolders = MutableStateFlow(false)
    val isLoadingTransferFolders = _isLoadingTransferFolders.asStateFlow()

    private val _isManagingState = MutableStateFlow(false)
    val isManagingState = _isManagingState.asStateFlow()

    /** 加载复制/移动的目标收藏夹列表（排除当前收藏夹）。 */
    fun loadTransferFolders() {
        if (!canCopyFavoriteResources || _isLoadingTransferFolders.value) return
        _isLoadingTransferFolders.value = true
        accountRequests.launch {
            try {
                val accountMid = TokenManager.midCache?.takeIf { it > 0L } ?: return@launch
                val folders = FavoriteRepository.getFavFolders(accountMid).getOrNull().orEmpty()
                _transferFolders.value = folders.filter { it.id != id }
            } finally {
                _isLoadingTransferFolders.value = false
            }
        }
    }

    /** 批量取消收藏（移除所选内容），成功后刷新列表。 */
    fun removeFavoriteResources(resourceIds: Set<Long>) {
        if (!canManageFavoriteResources || resourceIds.isEmpty() || _isManagingState.value) return
        _isManagingState.value = true
        accountRequests.launch {
            try {
                if (!canManageFavoriteResources) return@launch
                FavoriteRepository.removeResources(id, resourceIds).getOrThrow()
                loadData()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                AppStatusPillBus.showOrToast(getApplication(), e.message ?: localizedString(R.string.w14_remove_failed_retry, "移除失败，请稍后重试"))
            } finally {
                _isManagingState.value = false
            }
        }
    }

    /** 批量复制/移动所选内容到目标收藏夹，移动成功后刷新列表。 */
    fun copyOrMoveFavoriteResources(resourceIds: Set<Long>, targetMediaId: Long, copy: Boolean) {
        if (
            !canCopyFavoriteResources || (!copy && !canManageFavoriteResources) ||
            resourceIds.isEmpty() || targetMediaId <= 0L || _isManagingState.value
        ) return
        _isManagingState.value = true
        accountRequests.launch {
            try {
                if (!canCopyFavoriteResources || (!copy && !canManageFavoriteResources)) return@launch
                FavoriteRepository.copyOrMoveResources(
                    sourceMediaId = id,
                    targetMediaId = targetMediaId,
                    mid = mid,
                    resourceIds = resourceIds,
                    copy = copy,
                ).getOrThrow()
                if (!copy) loadData()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                AppStatusPillBus.showOrToast(getApplication(), e.message ?: localizedString(R.string.w14_op_failed_retry, "操作失败，请稍后重试"))
            } finally {
                _isManagingState.value = false
            }
        }
    }

    fun retryLoadMore() {
        if (_isManagingState.value || !accountRequests.isCurrent()) return
        pagingSession?.retry()
    }

    internal fun shareFavoriteFolderToDynamic() {
        if (!canShareFavoriteFolder || _isManagingState.value ||
            _uiState.value.isLoading || isLoadingMore) return
        val mediaId = id
        val generation = requestGeneration
        _isManagingState.value = true
        accountRequests.launch {
            try {
                val info = FavoriteRepository.getFolderInfo(mediaId).getOrThrow()
                currentCoroutineContext().ensureActive()
                if (generation != requestGeneration || id != mediaId) return@launch
                updateFavoriteResourceInfo(info)
                check(canShareFavoriteFolder) { localizedString(R.string.w14_spc_private_no_share, "私密收藏夹不能分享至动态") }
                FavoriteRepository.shareFolderToDynamic(
                    mediaId = mediaId,
                    content = localizedString(R.string.w14_spc_share_folder_fmt, "分享收藏夹：${info.title}", info.title),
                ).getOrThrow()
                AppStatusPillBus.showOrToast(getApplication(), localizedString(R.string.w14_shared_to_dynamic, "已分享至动态"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppStatusPillBus.showOrToast(getApplication(), e.message ?: localizedString(R.string.w14_share_failed_retry, "分享失败，请稍后重试"))
            } finally {
                _isManagingState.value = false
            }
        }
    }

    internal fun loadFavoriteFolderForEditing(onSuccess: () -> Unit) {
        if (!canEditFavoriteFolder || _isManagingState.value || _uiState.value.isLoading) return
        val mediaId = id
        val generation = requestGeneration
        _favoriteFolderInfo.value = null
        _isManagingState.value = true
        accountRequests.launch {
            try {
                val info = FavoriteRepository.getFolderInfo(mediaId).getOrThrow()
                currentCoroutineContext().ensureActive()
                if (generation != requestGeneration || id != mediaId) return@launch
                updateFavoriteResourceInfo(info)
                check(canEditFavoriteFolder) { localizedString(R.string.w14_spc_cannot_edit_folder, "无法编辑此收藏夹") }
                onSuccess()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (generation == requestGeneration) {
                    AppStatusPillBus.showOrToast(getApplication(), e.message ?: localizedString(R.string.w14_spc_get_folder_err, "获取收藏夹信息失败，请重试"))
                }
            } finally {
                _isManagingState.value = false
            }
        }
    }

    internal fun saveFavoriteFolder(
        title: String,
        intro: String,
        isPrivate: Boolean,
        coverUri: Uri?,
        onSuccess: () -> Unit,
    ) {
        if (!canEditFavoriteFolder || _isManagingState.value || title.isBlank()) return
        val original = _favoriteFolderInfo.value ?: return
        val mediaId = id
        val accountMid = TokenManager.midCache ?: return
        val generation = requestGeneration
        _isManagingState.value = true
        accountRequests.launch {
            try {
                val app = getApplication<Application>()
                val cover = if (coverUri == null) original.cover else {
                    CommentRepository.uploadCommentImage(
                        fileName = coverUri.lastPathSegment?.substringAfterLast('/') ?: "favorite_cover.jpg",
                        mimeType = app.contentResolver.getType(coverUri) ?: "image/jpeg",
                        resolver = app.contentResolver,
                        uri = coverUri,
                    ).getOrThrow().imgSrc
                }
                currentCoroutineContext().ensureActive()
                check(canEditFavoriteFolder && id == mediaId && requestGeneration == generation &&
                    TokenManager.midCache == accountMid) { localizedString(R.string.w14_spc_cannot_edit_folder, "无法编辑此收藏夹") }
                FavoriteRepository.editFolder(
                    mediaId = mediaId,
                    title = title.trim(),
                    intro = intro.trim(),
                    isPrivate = isPrivate,
                    cover = cover,
                ).getOrThrow()
                currentCoroutineContext().ensureActive()
                if (generation != requestGeneration || id != mediaId || TokenManager.midCache != accountMid) return@launch
                val updated = original.copy(
                    title = title.trim(),
                    intro = intro.trim(),
                    cover = cover,
                    attr = if (isPrivate) original.attr or 1 else original.attr and 1.inv(),
                )
                updateFavoriteResourceInfo(updated)
                try {
                    FavoriteFolderCoverCache.store(
                        app,
                        listOf(FavoriteFolderCoverCache.Resolved(mediaId, updated.media_count, cover)),
                    )
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    // Preview persistence must not turn a successful remote edit into a failure.
                    e.printStackTrace()
                }
                FavoriteFolderUpdateBus.notifyChanged(mediaId, accountMid, updated)
                AppStatusPillBus.showOrToast(app, localizedString(R.string.w14_spc_folder_updated, "已更新收藏夹"))
                onSuccess()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                AppStatusPillBus.showOrToast(getApplication(), e.message ?: localizedString(R.string.w14_spc_edit_folder_failed, "编辑收藏夹失败"))
            } finally {
                _isManagingState.value = false
            }
        }
    }

    fun loadMore() {
        if (_isManagingState.value || !accountRequests.isCurrent()) return
        pagingSession?.append()
    }

    init {
        loadData()
    }
}
