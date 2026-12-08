package com.android.purebilibili.feature.space

import androidx.paging.LoadState
import androidx.paging.PagingConfig
import com.android.purebilibili.core.paging.ForwardPagingSession
import com.android.purebilibili.core.store.TokenManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.android.purebilibili.core.network.AccountCookieSession
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.network.WbiUtils
import com.android.purebilibili.core.network.getSpaceAggregate
import com.android.purebilibili.core.network.purposeAccount
import com.android.purebilibili.core.store.AccountPurpose
import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.data.model.response.*
import com.android.purebilibili.data.repository.BangumiRepository
import com.android.purebilibili.data.repository.ActionRepository
import com.android.purebilibili.data.repository.DynamicCommentPreviewRepository
import com.android.purebilibili.data.repository.FavoriteRepository
import com.android.purebilibili.data.repository.HistoryRepository
import com.android.purebilibili.data.repository.shouldContinueDynamicFetchAfterFilter
import com.android.purebilibili.feature.bangumi.MY_FOLLOW_TYPE_BANGUMI
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

enum class SpaceSubTab {
    VIDEO,
    AUDIO,
    ARTICLE,
    OPUS,
    SEASON_VIDEO,
    SERIES,
    UGC_SEASON,
    CHARGING_VIDEO,
    COMIC
}

// UI 状态
sealed class SpaceUiState {
    object Loading : SpaceUiState()
    @androidx.compose.runtime.Immutable
    data class Success(
        val userInfo: SpaceUserInfo,
        val relationStat: RelationStatData? = null,
        val upStat: UpStatData? = null,
        // 头部充电/大航海摘要（App 端 /x/v2/space，失败时为 null，行不显示）
        val chargeGroup: SpaceSupporterGroup? = null,
        val guardGroup: SpaceSupporterGroup? = null,
        val videos: List<SpaceVideoItem> = emptyList(),
        val homeVideos: List<SpaceVideoItem> = emptyList(),
        val homeVideoCount: Int = 0,
        val totalVideos: Int = 0,
        val isLoadingMore: Boolean = false,
        val hasMoreVideos: Boolean = true,
        val videoPageLoadCompletionVersion: Long = 0L,
        val lastVideoPageLoadFailed: Boolean = false,
        //  视频分类
        val categories: List<SpaceVideoCategory> = emptyList(),
        val selectedTid: Int = 0,  // 0 表示全部
        //  视频排序
        val sortOrder: VideoSortOrder = VideoSortOrder.PUBDATE,
        //  合集和系列
        val seasons: List<SeasonItem> = emptyList(),
        val series: List<SeriesItem> = emptyList(),
        val seasonArchives: Map<Long, List<SeasonArchiveItem>> = emptyMap(),  // season_id -> videos
        val seriesArchives: Map<Long, List<SeriesArchiveItem>> = emptyMap(),   // series_id -> videos
        val createdFavoriteFolders: List<FavFolder> = emptyList(),
        val collectedFavoriteFolders: List<FavFolder> = emptyList(),
        //  主页 Tab
        val topVideo: SpaceTopArcData? = null,
        val notice: String = "",
        val homeFavoriteFolders: List<FavFolder> = emptyList(),
        val homeFavoriteFolderCount: Int = 0,
        val homeCoinVideos: List<SpaceAggregateArchiveItem> = emptyList(),
        val homeCoinVideoCount: Int = 0,
        val homeLikeVideos: List<SpaceAggregateArchiveItem> = emptyList(),
        val homeLikeVideoCount: Int = 0,
        val homeBangumiItems: List<SpaceAggregateArchiveItem> = emptyList(),
        val homeBangumiCount: Int = 0,
        val homeComicItems: List<SpaceAggregateArchiveItem> = emptyList(),
        val homeComicCount: Int = 0,
        val reservations: List<SpaceReservationItem> = emptyList(),
        val reservationBusyIds: Set<Long> = emptySet(),
        val hasMedalWall: Boolean = false,
        val medalWall: SpaceMedalWall? = null,
        val showFollowedUsers: Boolean = false,
        val followedUsers: List<FollowingUser> = emptyList(),
        val followedUsersPage: Int = 1,
        val hasMoreFollowedUsers: Boolean = true,
        val isLoadingFollowedUsers: Boolean = false,
        val hasLoadedFollowedUsers: Boolean = false,
        val isProfileActionRunning: Boolean = false,
        val profileNotice: SpaceProfileNotice? = null,
        val comics: List<SpaceAggregateArchiveItem> = emptyList(),
        val isLoadingComics: Boolean = false,
        val hasLoadedComics: Boolean = false,
        val comicError: String? = null,
        val bangumiItems: List<FollowBangumiItem> = emptyList(),
        val bangumiTotal: Int? = null,
        val bangumiPage: Int = 1,
        val isLoadingBangumi: Boolean = false,
        val hasMoreBangumi: Boolean = true,
        val hasLoadedBangumiOnce: Boolean = false,
        val lastBangumiLoadFailed: Boolean = false,
        //  动态 Tab
        val dynamics: List<SpaceDynamicItem> = emptyList(),
        val dynamicOffset: String = "",
        val hasMoreDynamics: Boolean = true,
        val isLoadingDynamics: Boolean = false,
        val hasLoadedDynamicsOnce: Boolean = false,
        val lastDynamicLoadFailed: Boolean = false,
        //  课堂 Tab
        val cheeseItems: List<SpaceCheeseItem> = emptyList(),
        val cheesePage: Int = 1,
        val isLoadingCheese: Boolean = false,
        val hasMoreCheese: Boolean = true,
        val hasLoadedCheeseOnce: Boolean = false,
        val lastCheeseLoadFailed: Boolean = false,
        val hasCheeseTab: Boolean = false,
        
        //  Uploads Sub-Tab
        val selectedSubTab: SpaceSubTab = SpaceSubTab.VIDEO,
        val selectedContributionTabId: String = createSpaceContributionTabId(param = "video"),
        val contributionTabs: List<SpaceContributionTab> = buildDefaultSpaceContributionTabs(),
        val audios: List<SpaceAudioItem> = emptyList(),
        val articles: List<SpaceArticleItem> = emptyList(),
        val opusItems: List<SpaceArticleItem> = emptyList(),
        val opusFilter: String = "all",
        val opusCollections: List<com.android.purebilibili.core.network.grpc.SpaceOpusCollection> = emptyList(),
        val opusOffset: String = "",
        val hasMoreOpus: Boolean = true,
        val hasLoadedOpus: Boolean = false,
        val isLoadingOpus: Boolean = false,
        val opusError: String? = null,
        val totalAudios: Int = 0,
        val totalArticles: Int = 0,
        val audioPage: Int = 1,
        val articlePage: Int = 1,
        val articleOffset: String = "",
        val isLoadingAudios: Boolean = false,
        val isLoadingArticles: Boolean = false,
        val hasMoreAudios: Boolean = true,
        val hasMoreArticles: Boolean = true,
        val watchHistoryOwner: AccountSessionIdentity? = null,
        val watchProgressByBvid: Map<String, SpaceWatchProgress> = emptyMap(),
        val lastWatchedVideo: SpaceWatchProgress? = null,
        val pendingLocateBvid: String? = null,
        val isSearchMode: Boolean = false,
        val searchQuery: String = "",
        val headerState: SpaceHeaderState = SpaceHeaderState(null, null, null, null, "", emptyList(), emptyList()),
        val tabShellState: SpaceTabShellState = buildInitialTabShellState(),
        val mainTabs: List<SpaceMainTabItem> = buildDefaultSpaceMainTabs()
    ) : SpaceUiState()
    data class Error(val message: String) : SpaceUiState()
}

class SpaceViewModel(
    private val savedStateHandle: SavedStateHandle = SavedStateHandle()
) : ViewModel() {

    private data class SpaceVideoLoadResult(
        val data: SpaceVideoData,
        val resolvedPage: Int
    )

    private val spaceApi = NetworkModule.spaceApi
    
    private val _uiState = MutableStateFlow<SpaceUiState>(SpaceUiState.Loading)
    val uiState = _uiState.asStateFlow()

    // Prevent duplicate relation requests while the previous click is still settling.
    private var followToggleInFlight = false

    private val _selectedMainTab = MutableStateFlow(
        savedStateHandle.get<Int>(KEY_SELECTED_MAIN_TAB) ?: 0
    )
    val selectedMainTab = _selectedMainTab.asStateFlow()
    private val hasSavedMainTabPreference = savedStateHandle.contains(KEY_SELECTED_MAIN_TAB)
    
    private var currentSpaceAccount = TokenManager.accountIdentity.value
    private var currentMid: Long = 0
    private var currentPage = 1
    private val pageSize = 30

    private val _followGroupDialogVisible = MutableStateFlow(false)
    val followGroupDialogVisible = _followGroupDialogVisible.asStateFlow()

    private val _followGroupTags = MutableStateFlow<List<RelationTagItem>>(emptyList())
    val followGroupTags = _followGroupTags.asStateFlow()

    private val _followGroupSelectedTagIds = MutableStateFlow<Set<Long>>(emptySet())
    val followGroupSelectedTagIds = _followGroupSelectedTagIds.asStateFlow()

    private val _isFollowGroupsLoading = MutableStateFlow(false)
    val isFollowGroupsLoading = _isFollowGroupsLoading.asStateFlow()

    private val _isSavingFollowGroups = MutableStateFlow(false)
    val isSavingFollowGroups = _isSavingFollowGroups.asStateFlow()

    private var followGroupTargetMid: Long = 0L
    
    //  缓存 WBI keys 避免重复请求
    private var cachedImgKey: String = ""
    private var cachedSubKey: String = ""
    private var activeSpaceLoadGeneration: Long = 0
    private var activeSpaceLoadJob: Job? = null
    private var activeSpaceSupplementalJob: Job? = null
    private var activeSpaceArticleJob: Job? = null
    private var activeSpaceOpusJob: Job? = null
    private var activeSpaceAudioJob: Job? = null
    private var audioPagingSession: ForwardPagingSession<Int, SpaceContributionPage<SpaceAudioItem>>? = null
    private var articlePagingSession: ForwardPagingSession<Int, SpaceContributionPage<SpaceArticleItem>>? = null
    private var contributionAccount = TokenManager.accountIdentity.value
    private var activeSpaceCheeseJob: Job? = null
    private var activeSpaceDynamicJob: Job? = null
    private var activeSpaceSearchJob: Job? = null
    private var activeVideoListJob: Job? = null
    private var videoPagingJob: Job? = null
    private var videoPagingSession: ForwardPagingSession<SpaceVideoPageKey, SpaceVideoPageChunk>? = null
    private var activeSpaceWatchHistoryJob: Job? = null
    private var spaceWatchHistorySessionKey: String? = null
    private var activeVideoListGeneration: Long = 0

    private var activeSpaceHomeJob: Job? = null
    private var activeSpaceSupportersJob: Job? = null
    private var activeSpaceArticleProbeJob: Job? = null
    private var activeSpaceCheeseProbeJob: Job? = null
    private var activeSpaceMetricsJob: Job? = null
    private var activeSpaceFollowJob: Job? = null
    private var activeSpaceProfileJob: Job? = null
    private var wbiKeysDeferred: Deferred<Pair<String, String>?>? = null
    private var supplementalRequested = false
    private var supportersRequested = false
    private var watchHistoryRequested = false
    private var discoveryRequested = false
    private val collectionArchiveJobs = mutableMapOf<SpaceCollectionPreviewKey, Job>()
    private var currentKeyword: String = ""
    
    init {
        viewModelScope.launch {
            com.android.purebilibili.data.repository.FanManagementRepository.removed.collect { event ->
                if (event.identity != TokenManager.accountIdentity.value) return@collect
                _uiState.update { state ->
                    if (state !is SpaceUiState.Success) return@update state
                    val target = state.userInfo.mid
                    if (target != event.mid && target != event.identity.mid) return@update state
                    val user = if (target == event.mid && state.userInfo.relationStatus == 6) {
                        state.userInfo.copy(relationStatus = 2)
                    } else state.userInfo
                    val stats = state.relationStat?.let { stats ->
                        if (target == event.identity.mid) stats.copy(follower = (stats.follower - 1).coerceAtLeast(0))
                        else stats.copy(following = (stats.following - 1).coerceAtLeast(0))
                    }
                    state.copy(userInfo = user, relationStat = stats, headerState = state.headerState.copy(userInfo = user, relationStat = stats))
                }
            }
        }
        viewModelScope.launch {
            TokenManager.accountIdentity.collect { ensureContributionAccount() }
        }
        viewModelScope.launch {
            ActionRepository.followStateChanges.collect { change ->
                _uiState.update { state ->
                    val currentState = state as? SpaceUiState.Success ?: return@update state
                    if (currentState.userInfo.mid == change.mid && currentState.userInfo.isFollowed != change.isFollowing) {
                        val nextStatus = if (change.isFollowing) 2 else 0
                        val newUserInfo = currentState.userInfo.copy(
                            isFollowed = change.isFollowing,
                            relationStatus = nextStatus
                        )
                        currentState.copy(
                            userInfo = newUserInfo,
                            headerState = currentState.headerState.copy(userInfo = newUserInfo)
                        )
                    } else {
                        currentState
                    }
                }
            }
        }
    }

    fun loadSpaceInfo(mid: Long) {
        if (mid <= 0) return

        // Fix: Prevent reloading if data is already loaded for this mid
        if (currentMid == mid && _uiState.value is SpaceUiState.Success &&
            currentSpaceAccount == TokenManager.accountIdentity.value) {
            return
        }

        com.android.purebilibili.core.performance.PerformanceCapture.recordDataEvent("space", "detail_load_started")
        currentMid = mid
        currentSpaceAccount = TokenManager.accountIdentity.value
        currentPage = 1
        currentTid = 0
        currentOrder = VideoSortOrder.PUBDATE
        currentKeyword = ""
        currentVideoSpecialType = null
        activeSpaceSearchJob?.cancel()
        activeVideoListJob?.cancel()
        videoPagingJob?.cancel()
        videoPagingSession = null
        activeSpaceLoadGeneration += 1
        activeVideoListGeneration += 1
        val requestGeneration = activeSpaceLoadGeneration
        activeSpaceLoadJob?.cancel()
        activeSpaceSupplementalJob?.cancel()
        supplementalRequested = false
        supportersRequested = false
        watchHistoryRequested = false
        spaceWatchHistorySessionKey = null
        discoveryRequested = false
        activeSpaceHomeJob?.cancel()
        activeSpaceSupportersJob?.cancel()
        activeSpaceArticleProbeJob?.cancel()
        activeSpaceCheeseProbeJob?.cancel()
        activeSpaceMetricsJob?.cancel()
        activeSpaceFollowJob?.cancel()
        activeSpaceProfileJob?.cancel()
        wbiKeysDeferred = null
        collectionArchiveJobs.values.toList().forEach { it.cancel() }
        collectionArchiveJobs.clear()
        activeSpaceArticleJob?.cancel()
        activeSpaceOpusJob?.cancel()
        activeSpaceAudioJob?.cancel()
        articlePagingSession = null
        audioPagingSession = null
        activeSpaceCheeseJob?.cancel()
        activeSpaceDynamicJob?.cancel()
        activeSpaceWatchHistoryJob?.cancel()

        activeSpaceLoadJob = viewModelScope.launch {
            _uiState.value = SpaceUiState.Loading

            try {
                val cardTopPhotoDeferred = async { fetchUserCardSpaceTopPhoto(mid) }
                val aggregateDeferred = async { fetchSpaceAggregate(mid) }
                val keysDeferred = async { fetchWbiKeys() }
                wbiKeysDeferred = keysDeferred
                // 聚合资料已足够展示首屏，背景图和 IP 属地只在到达后补全。
                val aggregateSeed = aggregateDeferred.await()?.let { aggregate ->
                    resolveSpaceInitialSeedFromAggregate(data = aggregate)
                }
                if (!shouldApplySpaceLoadResult(mid, currentMid, requestGeneration, activeSpaceLoadGeneration)) {
                    return@launch
                }

                if (aggregateSeed != null) {
                    val resolvedSavedTab = if (hasSavedMainTabPreference) {
                        tabIndexToMainTab(_selectedMainTab.value)
                    } else {
                        aggregateSeed.defaultMainTab
                    }
                    val initialMainTab = aggregateSeed.mainTabs
                        .firstOrNull { it.tab == resolvedSavedTab }
                        ?.tab
                        ?: aggregateSeed.defaultMainTab
                    _selectedMainTab.value = mainTabToTabIndex(initialMainTab)
                    currentPage = 1
                    currentVideoSpecialType = if (aggregateSeed.defaultSubTab == SpaceSubTab.CHARGING_VIDEO) "charging" else null
                    _uiState.value = buildInitialSpaceSuccessState(
                        seed = aggregateSeed,
                        selectedMainTab = initialMainTab,
                        selectedSubTab = aggregateSeed.defaultSubTab
                    ).markTabLoading(SpaceMainTab.COLLECTIONS)
                    launch { applySpaceUserCardVisuals(mid, requestGeneration, cardTopPhotoDeferred) }
                    loadSpaceHeaderMetrics(mid = mid, requestGeneration = requestGeneration)
                    loadSpaceFollowStatus(mid = mid, requestGeneration = requestGeneration)
                    val keys = keysDeferred.await()
                    if (shouldApplySpaceLoadResult(mid, currentMid, requestGeneration, activeSpaceLoadGeneration) && keys != null) {
                        cachedImgKey = keys.first
                        cachedSubKey = keys.second
                        loadSpaceLegacyProfileVisuals(
                            mid = mid,
                            requestGeneration = requestGeneration
                        )
                    }
                    return@launch
                }

                val keys = keysDeferred.await()
                if (keys == null) {
                    if (shouldApplySpaceLoadResult(mid, currentMid, requestGeneration, activeSpaceLoadGeneration)) {
                        _uiState.value = SpaceUiState.Error(localizedString(R.string.w14_spc_get_space_err, "获取空间信息失败"))
                    }
                    return@launch
                }
                if (!shouldApplySpaceLoadResult(mid, currentMid, requestGeneration, activeSpaceLoadGeneration)) {
                    return@launch
                }
                cachedImgKey = keys.first
                cachedSubKey = keys.second

                if (!loadSpaceInfoLegacy(mid, requestGeneration, cardTopPhotoDeferred)) {
                    if (shouldApplySpaceLoadResult(mid, currentMid, requestGeneration, activeSpaceLoadGeneration)) {
                        _uiState.value = SpaceUiState.Error(localizedString(R.string.w14_spc_get_user_err, "获取用户信息失败"))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("SpaceVM", "Error loading space: ${e.message}", e)
                if (shouldApplySpaceLoadResult(mid, currentMid, requestGeneration, activeSpaceLoadGeneration)) {
                    _uiState.value = SpaceUiState.Error(e.message ?: localizedString(R.string.w14_load_failed, "加载失败"))
                }
            }
        }
    }

    private suspend fun applySpaceUserCardVisuals(
        mid: Long,
        requestGeneration: Long,
        visuals: Deferred<SpaceUserCardVisuals>,
    ) {
        val result = visuals.await()
        if (!shouldApplySpaceLoadResult(mid, currentMid, requestGeneration, activeSpaceLoadGeneration)) return
        _uiState.update { state ->
            if (state !is SpaceUiState.Success) return@update state
            val userInfo = mergeSpaceUserCardVisuals(state.userInfo, result)
            state.copy(userInfo = userInfo, headerState = state.headerState.copy(userInfo = userInfo))
        }
    }

    private suspend fun loadSpaceInfoLegacy(
        mid: Long,
        requestGeneration: Long,
        userCardVisuals: Deferred<SpaceUserCardVisuals>,
    ): Boolean = coroutineScope {
        val requestVideoGeneration = activeVideoListGeneration
        val infoDeferred = async { fetchSpaceInfo(mid, cachedImgKey, cachedSubKey) }
        val videosDeferred = async {
            fetchInitialSpaceVideos(
                mid = mid,
                imgKey = cachedImgKey,
                subKey = cachedSubKey,
                tid = 0,
                order = VideoSortOrder.PUBDATE,
                keyword = ""
            )
        }

        val userInfoRaw = infoDeferred.await()
        if (userInfoRaw == null) {
            videosDeferred.cancel()
            return@coroutineScope false
        }
        if (!shouldApplySpaceLoadResult(mid, currentMid, requestGeneration, activeSpaceLoadGeneration)) {
            return@coroutineScope true
        }

        val userInfo = mergeSpaceUserCardVisuals(userInfoRaw, SpaceUserCardVisuals())
        // 先展示资料；投稿仍处于加载状态，不把尚未返回的列表当作“暂无投稿”。
        _uiState.value = SpaceUiState.Success(
            userInfo = userInfo,
            isLoadingMore = true,
            headerState = buildHeaderState(
                userInfo = userInfo,
                relationStat = null,
                upStat = null,
                topVideo = null,
                notice = "",
                createdFavorites = emptyList(),
                collectedFavorites = emptyList()
            ),
            tabShellState = buildInitialTabShellState(
                selectedTab = tabIndexToMainTab(_selectedMainTab.value)
            )
        ).markTabLoading(SpaceMainTab.CONTRIBUTION).markTabLoading(SpaceMainTab.COLLECTIONS)
        launch { applySpaceUserCardVisuals(mid, requestGeneration, userCardVisuals) }
        loadSpaceHeaderMetrics(mid, requestGeneration)
        loadSpaceFollowStatus(mid, requestGeneration)

        val videosResult = videosDeferred.await()
        if (!shouldApplySpaceLoadResult(mid, currentMid, requestGeneration, activeSpaceLoadGeneration)) {
            return@coroutineScope true
        }
        val videoData = videosResult?.data
        val videos = videoData?.list?.vlist.orEmpty()
        com.android.purebilibili.data.repository.VideoRepository
            .prefetchVerticalFlags(videos.map { it.bvid })
        val appliesToVideoList = shouldApplySpaceVideoResult(
            mid, currentMid, requestVideoGeneration, activeVideoListGeneration,
            0, currentTid, VideoSortOrder.PUBDATE, currentOrder, "", currentKeyword
        )
        if (appliesToVideoList) currentPage = videosResult?.resolvedPage ?: 1
        _uiState.update { state ->
            if (state !is SpaceUiState.Success) return@update state
            // 首页预览独立于投稿筛选；晚到的首屏结果不能覆盖新排序或搜索结果。
            val updated = state.copy(
                homeVideos = videos,
                homeVideoCount = videoData?.page?.count ?: 0,
            ).markTabResult(SpaceMainTab.CONTRIBUTION)
            if (!appliesToVideoList) return@update updated
            updated.copy(
                videos = videos,
                totalVideos = videoData?.page?.count ?: 0,
                categories = extractCategories(videos),
                isLoadingMore = false,
                lastVideoPageLoadFailed = videosResult == null,
                hasMoreVideos = resolveNextSpaceVideoPage(
                    order = VideoSortOrder.PUBDATE,
                    currentPage = currentPage,
                    totalCount = videoData?.page?.count ?: 0,
                    pageSize = pageSize
                ) != null,
            )
        }
        ensureSelectedContributionContentLoaded()
        true
    }

    private fun loadSpaceHeaderMetrics(mid: Long, requestGeneration: Long) {
        activeSpaceMetricsJob?.cancel()
        activeSpaceMetricsJob = viewModelScope.launch {
            try {
                val relationDeferred = async { fetchRelationStat(mid) }
                val upStatDeferred = async { fetchUpStat(mid) }
                val relationStat = relationDeferred.await()
                val upStat = upStatDeferred.await()
                if (!shouldApplySpaceLoadResult(mid, currentMid, requestGeneration, activeSpaceLoadGeneration)) {
                    return@launch
                }

                _uiState.update { state ->
                    val currentState = state as? SpaceUiState.Success ?: return@update state
                    if (currentState.userInfo.mid != mid) return@update currentState
                    val mergedRelation = relationStat ?: currentState.relationStat
                    val mergedUpStat = upStat ?: currentState.upStat
                    currentState.copy(
                        relationStat = mergedRelation,
                        upStat = mergedUpStat,
                        headerState = currentState.headerState.copy(
                            relationStat = mergedRelation,
                            upStat = mergedUpStat
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("SpaceVM", "loadSpaceHeaderMetrics error: ${e.message}", e)
            }
        }
    }

    private fun loadSpaceFollowStatus(mid: Long, requestGeneration: Long) {
        activeSpaceFollowJob?.cancel()
        activeSpaceFollowJob = viewModelScope.launch {
            val relationData = ActionRepository.getRelationDetail(mid)
            if (!shouldApplySpaceLoadResult(mid, currentMid, requestGeneration, activeSpaceLoadGeneration)) {
                return@launch
            }
            val (isFollowed, relationStatus) = if (relationData != null) {
                val following = relationData.isFollowing
                val status = if (!following) {
                    if (relationData.attribute == 128) 128 else 0
                } else if (relationData.special == 1) {
                    -10
                } else {
                    relationData.attribute.takeIf { it != 0 } ?: 2
                }
                Pair(following, status)
            } else {
                val following = ActionRepository.checkFollowStatus(mid)
                Pair(following, if (following) 2 else 0)
            }
            if (!shouldApplySpaceLoadResult(mid, currentMid, requestGeneration, activeSpaceLoadGeneration)) return@launch
            _uiState.update { state ->
                val currentState = state as? SpaceUiState.Success ?: return@update state
                if (currentState.userInfo.mid != mid) return@update currentState
                val userInfo = currentState.userInfo.copy(
                    isFollowed = isFollowed,
                    relationStatus = relationStatus
                )
                currentState.copy(
                    userInfo = userInfo,
                    headerState = currentState.headerState.copy(userInfo = userInfo),
                )
            }
        }
    }

    private fun loadSpaceWatchHistory(mid: Long, requestGeneration: Long) {
        activeSpaceWatchHistoryJob?.cancel()
        val identity = currentSpaceAccount
        activeSpaceWatchHistoryJob = viewModelScope.launch {
            fun isCurrentSpace(): Boolean = identity == TokenManager.accountIdentity.value &&
                shouldApplySpaceLoadResult(mid, currentMid, requestGeneration, activeSpaceLoadGeneration)

            val session = withContext(Dispatchers.IO) {
                try {
                    purposeAccount(AccountPurpose.WATCH_HISTORY)?.let(AccountCookieSession::from)
                        ?: AccountCookieSession.main()
                } catch (_: java.io.IOException) {
                    null
                }
            }
            if (!isCurrentSpace()) return@launch

            fun applyRecords(records: List<HistoryData>) {
                if (!isCurrentSpace()) return
                val progressByBvid = resolveSpaceWatchProgressByBvid(records, upMid = mid)
                val lastWatched = resolveSpaceLastWatchedVideo(progressByBvid)
                _uiState.update { state ->
                    val current = state as? SpaceUiState.Success ?: return@update state
                    current.copy(
                        watchHistoryOwner = identity,
                        watchProgressByBvid = progressByBvid,
                        lastWatchedVideo = lastWatched,
                    )
                }
            }

            if (spaceWatchHistorySessionKey != session?.storageKey) {
                spaceWatchHistorySessionKey = session?.storageKey
                applyRecords(emptyList())
            }
            if (session == null || session.sessData.isBlank()) return@launch

            val accumulated = mutableListOf<HistoryData>()
            var max = 0L
            var viewAt = 0L
            var business: String? = null
            for (pageIndex in 0 until 4) {
                if (!isCurrentSpace()) return@launch
                val page = HistoryRepository.getHistoryList(
                    ps = 50,
                    max = max,
                    viewAt = viewAt,
                    business = business,
                    type = "archive",
                    session = session,
                ).getOrNull() ?: break
                accumulated += page.list
                if (pageIndex == 0 &&
                    (_uiState.value as? SpaceUiState.Success)?.watchProgressByBvid.isNullOrEmpty()
                ) {
                    applyRecords(accumulated)
                }
                val cursor = page.cursor
                if (cursor == null || cursor.max <= 0L || page.list.isEmpty()) break
                max = cursor.max
                viewAt = cursor.view_at
                business = cursor.business
            }
            if (accumulated.isNotEmpty()) {
                applyRecords(accumulated)
            }
        }
    }

    fun refreshSpaceWatchHistoryOnReturn() {
        val current = _uiState.value as? SpaceUiState.Success ?: return
        if (watchHistoryRequested && activeSpaceWatchHistoryJob?.isActive != true &&
            current.tabShellState.selectedTab in setOf(SpaceMainTab.HOME, SpaceMainTab.CONTRIBUTION)
        ) {
            loadSpaceWatchHistory(currentMid, activeSpaceLoadGeneration)
        }
    }

    fun refreshProfileHeader() {
        val mid = currentMid
        val generation = activeSpaceLoadGeneration
        viewModelScope.launch {
            if (ensureWbiKeysLoaded()) loadSpaceLegacyProfileVisuals(mid, generation)
        }
    }

    private fun loadSpaceLegacyProfileVisuals(
        mid: Long,
        requestGeneration: Long
    ) {
        activeSpaceProfileJob?.cancel()
        activeSpaceProfileJob = viewModelScope.launch {
            try {
                val info = fetchSpaceInfo(mid, cachedImgKey, cachedSubKey) ?: return@launch
                if (!shouldApplySpaceLoadResult(mid, currentMid, requestGeneration, activeSpaceLoadGeneration)) {
                    return@launch
                }

                _uiState.update { state ->
                    val currentState = state as? SpaceUiState.Success ?: return@update state
                    if (currentState.userInfo.mid != mid) return@update currentState
                    val resolvedTopPhoto = currentState.userInfo.topPhoto.ifBlank {
                        resolveSpaceTopPhoto(
                            topPhoto = info.topPhoto,
                            cardLargePhoto = "",
                            cardSmallPhoto = ""
                        )
                    }
                    val resolvedIpLocation = info.ipLocation?.takeIf { it.isNotBlank() }
                        ?: currentState.userInfo.ipLocation
                    val updatedTags = if (currentState.userInfo.spaceTags.none { it.type == "location" || it.title.contains("IP") } && !resolvedIpLocation.isNullOrBlank()) {
                        val locationTitle = if (resolvedIpLocation.startsWith("IP属地")) resolvedIpLocation else localizedString(R.string.w14_ip_location_fmt, "IP属地：$resolvedIpLocation", resolvedIpLocation.removePrefix("IP属地：").removePrefix("IP 属地：").trim())
                        currentState.userInfo.spaceTags + SpaceTagItem(type = "location", title = locationTitle)
                    } else {
                        currentState.userInfo.spaceTags
                    }
                    val mergedUserInfo = currentState.userInfo.copy(
                        name = info.name.ifBlank { currentState.userInfo.name },
                        sex = info.sex.ifBlank { currentState.userInfo.sex },
                        face = info.face.ifBlank { currentState.userInfo.face },
                        sign = info.sign,
                        level = info.level.takeIf { it > 0 } ?: currentState.userInfo.level,
                        official = info.official.takeIf {
                            it.title.isNotBlank() || it.desc.isNotBlank() || it.type >= 0
                        } ?: currentState.userInfo.official,
                        vip = info.vip.takeIf {
                            it.status > 0 || it.type > 0 || it.label.text.isNotBlank()
                        } ?: currentState.userInfo.vip,
                        topPhoto = resolvedTopPhoto,
                        liveRoom = info.liveRoom ?: currentState.userInfo.liveRoom,
                        livePlace = info.livePlace ?: currentState.userInfo.livePlace,
                        ipLocation = resolvedIpLocation,
                        spaceTags = updatedTags
                    )

                    currentState.copy(
                        userInfo = mergedUserInfo,
                        headerState = currentState.headerState.copy(userInfo = mergedUserInfo)
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("SpaceVM", "loadSpaceLegacyProfileVisuals error: ${e.message}", e)
            }
        }
    }

    private fun hydrateInitialContributionVideos(mid: Long, requestGeneration: Long) {
        val current = _uiState.value as? SpaceUiState.Success ?: return
        if (!shouldHydrateSpaceContributionVideos(
                totalVideos = current.totalVideos,
                seededVideoCount = current.videos.size,
                pageSize = pageSize,
                selectedSubTab = current.selectedSubTab,
                selectedTid = current.selectedTid,
                currentOrder = current.sortOrder,
                currentKeyword = currentKeyword
            )
        ) {
            return
        }
        val requestVideoGeneration = beginVideoListRequest()
        val requestTid = currentTid
        val requestOrder = currentOrder
        val requestKeyword = currentKeyword
        val requestSpecialType = currentVideoSpecialType

        _uiState.update { state ->
            (state as? SpaceUiState.Success)?.copy(isLoadingMore = true, lastVideoPageLoadFailed = false) ?: state
        }

        activeVideoListJob = viewModelScope.launch {
            try {
                if (!ensureWbiKeysLoaded()) {
                    if (shouldApplySpaceLoadResult(mid, currentMid, requestGeneration, activeSpaceLoadGeneration)) {
                        _uiState.update { state ->
                            (state as? SpaceUiState.Success)?.copy(
                                isLoadingMore = false,
                                lastVideoPageLoadFailed = true,
                            ) ?: state
                        }
                    }
                    return@launch
                }
                val result = fetchInitialSpaceVideos(
                    mid = mid,
                    imgKey = cachedImgKey,
                    subKey = cachedSubKey,
                    tid = requestTid,
                    order = requestOrder,
                    keyword = requestKeyword,
                    specialType = requestSpecialType
                )
                if (!shouldApplySpaceLoadResult(mid, currentMid, requestGeneration, activeSpaceLoadGeneration)) {
                    return@launch
                }
                if (!shouldApplySpaceVideoResult(mid, currentMid, requestVideoGeneration, activeVideoListGeneration, requestTid, currentTid, requestOrder, currentOrder, requestKeyword, currentKeyword)) {
                    return@launch
                }
                if (result == null) {
                    _uiState.update { state ->
                        (state as? SpaceUiState.Success)?.copy(
                            isLoadingMore = false,
                            lastVideoPageLoadFailed = true,
                        ) ?: state
                    }
                    return@launch
                }
                currentPage = result.resolvedPage
                val extractedCategories = extractCategories(result.data.list.vlist)
                val hasMore = resolveNextSpaceVideoPage(
                    order = requestOrder,
                    currentPage = currentPage,
                    totalCount = result.data.page.count,
                    pageSize = pageSize
                ) != null
                _uiState.update { state ->
                    val latest = state as? SpaceUiState.Success ?: return@update state
                    latest.copy(
                        videos = result.data.list.vlist,
                        totalVideos = result.data.page.count,
                        hasMoreVideos = hasMore,
                        categories = extractedCategories,
                        isLoadingMore = false
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("SpaceVM", "hydrateInitialContributionVideos error: ${e.message}", e)
                if (!shouldApplySpaceVideoResult(mid, currentMid, requestVideoGeneration, activeVideoListGeneration, requestTid, currentTid, requestOrder, currentOrder, requestKeyword, currentKeyword)) {
                    return@launch
                }
                _uiState.update { state ->
                    (state as? SpaceUiState.Success)?.copy(
                        isLoadingMore = false,
                        lastVideoPageLoadFailed = true,
                    ) ?: state
                }
            }
        }
    }

    fun loadVisibleSpaceContent() {
        val current = _uiState.value as? SpaceUiState.Success ?: return
        when (current.tabShellState.selectedTab) {
            SpaceMainTab.HOME -> loadSpaceHome()
            SpaceMainTab.CONTRIBUTION -> ensureSelectedContributionContentLoaded()
            else -> Unit
        }
    }

    fun loadVisibleSpaceSupplemental() {
        val current = _uiState.value as? SpaceUiState.Success ?: return
        val tab = current.tabShellState.selectedTab
        val mid = currentMid
        val generation = activeSpaceLoadGeneration
        if (!supportersRequested) {
            supportersRequested = true
            activeSpaceSupportersJob = viewModelScope.launch {
                applySpaceSupporters(mid, generation, fetchSpaceSupporters(mid))
            }
        }
        if (!watchHistoryRequested && (tab == SpaceMainTab.HOME || tab == SpaceMainTab.CONTRIBUTION)) {
            watchHistoryRequested = true
            loadSpaceWatchHistory(mid, generation)
        }
        val needsCollections = tab == SpaceMainTab.HOME || tab == SpaceMainTab.COLLECTIONS ||
            tab == SpaceMainTab.FAVORITE || tab == SpaceMainTab.CONTRIBUTION && current.selectedSubTab == SpaceSubTab.UGC_SEASON
        if (!supplementalRequested && needsCollections) {
            supplementalRequested = true
            loadSpaceSupplemental(mid, generation)
        }
        // 当前标签已完成首批内容后再发现缺失标签，不让探测占用首屏请求。
        if (!discoveryRequested && isSpacePrimaryContentReady(current)) {
            discoveryRequested = true
            probeSpaceArticles(mid, generation)
            probeSpaceCheese(mid, generation)
        }
    }

    private fun loadSpaceSupplemental(mid: Long, requestGeneration: Long) {
        activeSpaceSupplementalJob?.cancel()
        activeSpaceSupplementalJob = viewModelScope.launch {
            try {
                val seasonsSeriesDeferred = async { fetchSeasonsSeriesList(mid) }
                val createdFavoriteFoldersDeferred = async { fetchCreatedFavoriteFolders(mid) }
                val collectedFavoriteFoldersDeferred = async { fetchCollectedFavoriteFolders(mid) }

                val seasonsSeriesResult = seasonsSeriesDeferred.await()
                val seasons = seasonsSeriesResult?.items_lists?.seasons_list ?: emptyList()
                val series = seasonsSeriesResult?.items_lists?.series_list ?: emptyList()
                val createdFavoriteFolders = createdFavoriteFoldersDeferred.await()
                val collectedFavoriteFolders = collectedFavoriteFoldersDeferred.await()
                val embeddedSeasonArchives = resolveEmbeddedSeasonArchives(seasons)
                val embeddedSeriesArchives = resolveEmbeddedSeriesArchives(series)

                com.android.purebilibili.core.util.Logger.d("SpaceVM", " Seasons: ${seasons.size}, Series: ${series.size}")

                if (!shouldApplySpaceLoadResult(mid, currentMid, requestGeneration, activeSpaceLoadGeneration)) {
                    return@launch
                }

                // 目录只合并到当前状态；头部摘要与动态属地由各自的加载入口更新。
                _uiState.update { state ->
                    val currentState = state as? SpaceUiState.Success ?: return@update state
                    if (currentState.userInfo.mid != mid) return@update currentState
                    applySpaceSupplementalData(
                        state = currentState,
                        seasons = seasons,
                        series = series,
                        createdFavoriteFolders = createdFavoriteFolders,
                        collectedFavoriteFolders = collectedFavoriteFolders,
                        seasonArchives = embeddedSeasonArchives,
                        seriesArchives = embeddedSeriesArchives
                    )
                }
                ensureSelectedContributionContentLoaded()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("SpaceVM", "loadSpaceSupplemental error: ${e.message}", e)
                if (shouldApplySpaceLoadResult(mid, currentMid, requestGeneration, activeSpaceLoadGeneration)) {
                    _uiState.update { state ->
                        if (state is SpaceUiState.Success) state.markTabResult(
                            SpaceMainTab.COLLECTIONS, error = e.message ?: localizedString(R.string.w14_spc_load_col_err, "加载合集失败"),
                        ) else state
                    }
                }
            }
        }
    }

    private suspend fun fetchSpaceSupporters(mid: Long): Pair<SpaceSupporterGroup?, SpaceSupporterGroup?> {
        return runCatching {
            val params = mapOf(
                "vmid" to mid.toString(),
                "build" to "8430300",
                "mobi_app" to "android",
                "platform" to "android",
                "channel" to "master",
                "s_locale" to "zh_CN",
                "c_locale" to "zh_CN",
                "appkey" to com.android.purebilibili.core.network.AppSignUtils.ANDROID_APP_KEY,
                "ts" to com.android.purebilibili.core.network.AppSignUtils.getTimestamp().toString(),
            )
            val response = spaceApi.getAppSpaceSupporters(
                com.android.purebilibili.core.network.AppSignUtils.signForAndroidApi(params)
            )
            if (response.code != 0) return@runCatching null to null
            resolveSpaceSupporterGroups(response.data)
        }.onFailure {
            if (it is CancellationException) throw it
            android.util.Log.d("SpaceVM", "fetchSpaceSupporters failed: ${it.message}")
        }.getOrDefault(null to null)
    }

    private fun applySpaceSupporters(
        mid: Long,
        requestGeneration: Long,
        groups: Pair<SpaceSupporterGroup?, SpaceSupporterGroup?>,
    ) {
        if (groups.first == null && groups.second == null) return
        if (!shouldApplySpaceLoadResult(mid, currentMid, requestGeneration, activeSpaceLoadGeneration)) return
        _uiState.update { state ->
            val current = state as? SpaceUiState.Success ?: return@update state
            if (current.userInfo.mid != mid) return@update current
            current.copy(chargeGroup = groups.first, guardGroup = groups.second)
        }
    }

    fun selectMainTab(tab: Int) {
        selectMainTab(com.android.purebilibili.feature.space.tabIndexToMainTab(tab))
    }

    fun selectMainTab(tab: SpaceMainTab) {
        val newTab = tab
        val newTabIndex = mainTabToTabIndex(tab)
        _selectedMainTab.value = newTabIndex
        savedStateHandle[KEY_SELECTED_MAIN_TAB] = newTabIndex
        var previousScope = SpaceSearchScope.NONE
        var nextScope = SpaceSearchScope.NONE
        var cheeseNeedsLoad = false
        var wasSuccess = false
        _uiState.update { state ->
            val current = state as? SpaceUiState.Success ?: return@update state
            wasSuccess = true
            previousScope = resolveSpaceSearchScope(
                selectedMainTab = current.tabShellState.selectedTab,
                selectedSubTab = current.selectedSubTab
            )
            nextScope = resolveSpaceSearchScope(
                selectedMainTab = newTab,
                selectedSubTab = current.selectedSubTab
            )
            val cheeseTabState = current.tabShellState.tabStates[SpaceMainTab.CHEESE]
            cheeseNeedsLoad = cheeseTabState?.hasLoaded != true && !current.isLoadingCheese
            current.copy(
                isSearchMode = if (previousScope == nextScope) current.isSearchMode else false,
                searchQuery = if (previousScope == nextScope) current.searchQuery else "",
                pendingLocateBvid = current.pendingLocateBvid.takeIf { newTab == SpaceMainTab.CONTRIBUTION },
                tabShellState = current.tabShellState.withSelectedTab(newTab)
            )
        }
        if (!wasSuccess) return
        if (previousScope == SpaceSearchScope.VIDEO && previousScope != nextScope && currentKeyword.isNotBlank()) {
            clearVideoSearchResults()
        }
        if (newTab == SpaceMainTab.CONTRIBUTION) {
            ensureSelectedContributionContentLoaded()
        } else if (newTab == SpaceMainTab.CHEESE && cheeseNeedsLoad) {
            loadSpaceCheese()
        }
    }
    
    private fun beginVideoListRequest(): Long {
        activeVideoListJob?.cancel()
        videoPagingJob?.cancel()
        videoPagingSession = null
        activeVideoListGeneration += 1
        return activeVideoListGeneration
    }

    fun loadMoreVideos() {
        val current = _uiState.value as? SpaceUiState.Success ?: return
        if (current.isLoadingMore || !current.hasMoreVideos) return
        videoPagingSession?.let { it.appendOrRetry(); return }
        val generation = activeVideoListGeneration
        val requestMid = currentMid
        val requestTid = currentTid
        val requestOrder = currentOrder
        val requestKeyword = currentKeyword
        val requestSpecialType = currentVideoSpecialType
        val identity = TokenManager.accountIdentity.value
        val seed = SpaceVideoPageChunk(currentPage, current.videos, current.totalVideos)
        var appliedPages = 0
        var lastFailed = false
        lateinit var session: ForwardPagingSession<SpaceVideoPageKey, SpaceVideoPageChunk>
        session = ForwardPagingSession(
            config = PagingConfig(pageSize = 1, initialLoadSize = 1, prefetchDistance = 1, enablePlaceholders = false),
            sourceFactory = {
                spaceVideoPagingSource(seed, requestOrder, pageSize) { number ->
                    check(ensureWbiKeysLoaded()) { localizedString(R.string.w14_spc_no_wbi, "无法获取视频请求签名") }
                    val result = checkNotNull(fetchSpaceVideos(
                        requestMid, number, cachedImgKey, cachedSubKey, requestTid, requestOrder, requestKeyword, requestSpecialType
                    )) { localizedString(R.string.w14_spc_video_load_retry, "视频加载失败，请重试") }
                    SpaceVideoPageChunk(number, normalizeSpaceVideoPage(requestOrder, result.list.vlist), result.page.count)
                }
            },
            onChanged = { pages, states ->
                if (videoPagingSession === session && identity == TokenManager.accountIdentity.value &&
                    shouldApplySpaceVideoResult(requestMid, currentMid, generation, activeVideoListGeneration,
                        requestTid, currentTid, requestOrder, currentOrder, requestKeyword, currentKeyword) && states != null
                ) {
                    val failed = states.refresh is LoadState.Error || states.append is LoadState.Error
                    val ready = states.refresh is LoadState.NotLoading && pages.size > appliedPages
                    val newItems = if (ready) pages.drop(appliedPages).flatMap { it.items } else emptyList()
                    val completed = (ready && pages.size > 1) || (failed && !lastFailed)
                    if (ready && newItems.isNotEmpty()) {
                        // 新一页到手就预热横竖屏判定（首屏已在 Success 构建时预热过）。
                        com.android.purebilibili.data.repository.VideoRepository
                            .prefetchVerticalFlags(newItems.map { it.bvid })
                    }
                    _uiState.update { state ->
                        val latest = state as? SpaceUiState.Success
                        if (latest == null) state else {
                            val mergedVideos = if (ready) mergeSpaceVideoPages(latest.videos, newItems) else latest.videos
                            latest.copy(
                                videos = mergedVideos,
                                isLoadingMore = states.refresh is LoadState.Loading || states.append is LoadState.Loading,
                                hasMoreVideos = !states.append.endOfPaginationReached && mergedVideos.size < SPACE_VIDEO_MAX_ITEMS,
                                videoPageLoadCompletionVersion = latest.videoPageLoadCompletionVersion + if (completed) 1 else 0,
                                lastVideoPageLoadFailed = failed,
                            )
                        }
                    }
                    if (ready) {
                        appliedPages = pages.size
                        currentPage = pages.last().number
                    }
                    lastFailed = failed
                }
            }
        )
        videoPagingSession = session
        videoPagingJob = viewModelScope.launch {
            session.run()
        }
        viewModelScope.launch {
            session.awaitInitialLoad()
            if (videoPagingSession === session) session.append()
        }
    }

    //  获取 WBI 签名 keys
    private suspend fun fetchWbiKeys(): Pair<String, String>? {
        return try {
            val navResp = NetworkModule.api.getNavInfo()
            val wbiImg = navResp.data?.wbi_img ?: return null
            val imgKey = wbiImg.img_url.substringAfterLast("/").substringBefore(".")
            val subKey = wbiImg.sub_url.substringAfterLast("/").substringBefore(".")
            Pair(imgKey, subKey)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.e("SpaceVM", "fetchWbiKeys error: ${e.message}")
            null
        }
    }

    private suspend fun ensureWbiKeysLoaded(): Boolean {
        if (cachedImgKey.isNotBlank() && cachedSubKey.isNotBlank()) return true
        val pendingKeys = wbiKeysDeferred
        val keys = (if (pendingKeys != null) pendingKeys.await() else fetchWbiKeys()) ?: return false
        cachedImgKey = keys.first
        cachedSubKey = keys.second
        return true
    }

    private suspend fun fetchSpaceAggregate(mid: Long): SpaceAggregateData? {
        return try {
            val response = spaceApi.getSpaceAggregate(mid = mid)
            if (response.code == 0) response.data else null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.e("SpaceVM", "fetchSpaceAggregate error: ${e.message}", e)
            null
        }
    }
    
    private suspend fun fetchSpaceInfo(mid: Long, imgKey: String, subKey: String): SpaceUserInfo? {
        return try {
            val params = WbiUtils.sign(mapOf("mid" to mid.toString()), imgKey, subKey)
            com.android.purebilibili.core.util.Logger.d("SpaceVM", "🔍 fetchSpaceInfo params: $params")
            val response = spaceApi.getSpaceInfo(params)
            com.android.purebilibili.core.util.Logger.d("SpaceVM", " fetchSpaceInfo response: code=${response.code}, message=${response.message}")
            if (response.code == 0) response.data else {
                android.util.Log.e("SpaceVM", " fetchSpaceInfo failed: code=${response.code}, message=${response.message}")
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.e("SpaceVM", "fetchSpaceInfo error: ${e.message}", e)
            null
        }
    }

    private suspend fun fetchUserCardSpaceTopPhoto(mid: Long): SpaceUserCardVisuals {
        return try {
            val response = NetworkModule.api.getUserCard(mid = mid, photo = true)
            if (response.code == 0) {
                val space = response.data?.space
                val rawIpLocation = response.data?.card?.ipLocation?.takeIf { it.isNotBlank() }
                    ?: response.data?.ipLocation?.takeIf { it.isNotBlank() }
                SpaceUserCardVisuals(
                    largePhoto = space?.l_img.orEmpty(),
                    smallPhoto = space?.s_img.orEmpty(),
                    ipLocation = rawIpLocation
                )
            } else {
                SpaceUserCardVisuals()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            SpaceUserCardVisuals()
        }
    }
    
    private suspend fun fetchRelationStat(mid: Long): RelationStatData? {
        return try {
            val response = spaceApi.getRelationStat(mid)
            if (response.code == 0) response.data else null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }
    
    private suspend fun fetchUpStat(mid: Long): UpStatData? {
        return try {
            val response = spaceApi.getUpStat(mid)
            if (response.code == 0) response.data else null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }


    
    //  支持 tid 和 order 参数的视频获取
    private suspend fun fetchSpaceVideos(mid: Long, page: Int, imgKey: String, subKey: String,
        tid: Int = 0, order: VideoSortOrder = VideoSortOrder.PUBDATE, keyword: String = "", specialType: String? = currentVideoSpecialType): SpaceVideoData? =
        com.android.purebilibili.data.repository.UserContentRepository.videos(mid, page, pageSize, order.apiValue,
            tid, keyword, imgKey, subKey, specialType).getOrNull()

    private suspend fun fetchSpaceVideosWithRetry(
        mid: Long,
        page: Int,
        imgKey: String,
        subKey: String,
        tid: Int = 0,
        order: VideoSortOrder = VideoSortOrder.PUBDATE,
        keyword: String = "",
        specialType: String? = currentVideoSpecialType
    ): SpaceVideoData? {
        fetchSpaceVideos(
            mid = mid,
            page = page,
            imgKey = imgKey,
            subKey = subKey,
            tid = tid,
            order = order,
            keyword = keyword,
            specialType = specialType
        )?.let { return it }

        delay(250)

        return fetchSpaceVideos(
            mid = mid,
            page = page,
            imgKey = imgKey,
            subKey = subKey,
            tid = tid,
            order = order,
            keyword = keyword,
            specialType = specialType
        )
    }

    private suspend fun fetchInitialSpaceVideos(
        mid: Long,
        imgKey: String,
        subKey: String,
        tid: Int = 0,
        order: VideoSortOrder = VideoSortOrder.PUBDATE,
        keyword: String = "",
        specialType: String? = currentVideoSpecialType
    ): SpaceVideoLoadResult? {
        val firstPageResult = fetchSpaceVideosWithRetry(
            mid = mid,
            page = 1,
            imgKey = imgKey,
            subKey = subKey,
            tid = tid,
            order = order,
            keyword = keyword,
            specialType = specialType
        ) ?: return null

        val resolvedPage = resolveInitialSpaceVideoPage(
            order = order,
            totalCount = firstPageResult.page.count,
            pageSize = pageSize
        )
        if (resolvedPage == 1) {
            return SpaceVideoLoadResult(
                data = firstPageResult.copy(
                    list = firstPageResult.list.copy(
                        vlist = normalizeSpaceVideoPage(order, firstPageResult.list.vlist)
                    )
                ),
                resolvedPage = 1
            )
        }

        val resolvedPageResult = fetchSpaceVideosWithRetry(
            mid = mid,
            page = resolvedPage,
            imgKey = imgKey,
            subKey = subKey,
            tid = tid,
            order = order,
            keyword = keyword,
            specialType = specialType
        ) ?: return null

        return SpaceVideoLoadResult(
            data = resolvedPageResult.copy(
                page = resolvedPageResult.page.copy(count = firstPageResult.page.count),
                list = resolvedPageResult.list.copy(
                    vlist = normalizeSpaceVideoPage(order, resolvedPageResult.list.vlist)
                )
            ),
            resolvedPage = resolvedPage
        )
    }
    
    //  分类选择
    private var currentVideoSpecialType: String? = null
    private var currentTid = 0
    private var currentOrder = VideoSortOrder.PUBDATE
    
    //  排序选择
    fun selectSortOrder(order: VideoSortOrder) {
        val current = _uiState.value as? SpaceUiState.Success ?: return
        if (current.sortOrder == order) return
        
        android.util.Log.d("SpaceVM", " selectSortOrder: order=${order.apiValue}, currentTid=$currentTid")
        
        currentOrder = order
        val requestGeneration = beginVideoListRequest()
        val requestTid = currentTid
        val requestKeyword = currentKeyword
        val requestSpecialType = currentVideoSpecialType
        
        activeVideoListJob = viewModelScope.launch {
            _uiState.update { state ->
                (state as? SpaceUiState.Success)?.copy(
                    sortOrder = order,
                    videos = emptyList(),
                    pendingLocateBvid = null,
                    isLoadingMore = true
                ) ?: state
            }
            
            try {
                if (!ensureWbiKeysLoaded()) {
                    if (!shouldApplySpaceVideoResult(currentMid, currentMid, requestGeneration, activeVideoListGeneration, requestTid, currentTid, order, currentOrder, requestKeyword, currentKeyword)) {
                        return@launch
                    }
                    _uiState.update { state ->
                        (state as? SpaceUiState.Success)?.copy(isLoadingMore = false) ?: state
                    }
                    return@launch
                }
                val result = fetchInitialSpaceVideos(
                    mid = currentMid,
                    imgKey = cachedImgKey,
                    subKey = cachedSubKey,
                    tid = requestTid,
                    order = order,
                    keyword = requestKeyword,
                    specialType = requestSpecialType
                )
                if (!shouldApplySpaceVideoResult(currentMid, currentMid, requestGeneration, activeVideoListGeneration, requestTid, currentTid, order, currentOrder, requestKeyword, currentKeyword)) {
                    return@launch
                }
                
                if (result != null) {
                    currentPage = result.resolvedPage
                    val hasMore = resolveNextSpaceVideoPage(
                        order = order,
                        currentPage = currentPage,
                        totalCount = result.data.page.count,
                        pageSize = pageSize
                    ) != null
                    _uiState.update { state ->
                        (state as? SpaceUiState.Success)?.copy(
                            videos = result.data.list.vlist,
                            totalVideos = result.data.page.count,
                            hasMoreVideos = hasMore,
                            isLoadingMore = false
                        ) ?: state
                    }
                } else {
                    _uiState.update { state ->
                        (state as? SpaceUiState.Success)?.copy(isLoadingMore = false) ?: state
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!shouldApplySpaceVideoResult(currentMid, currentMid, requestGeneration, activeVideoListGeneration, requestTid, currentTid, order, currentOrder, requestKeyword, currentKeyword)) {
                    return@launch
                }
                _uiState.update { state ->
                    (state as? SpaceUiState.Success)?.copy(isLoadingMore = false) ?: state
                }
            }
        }
    }
    
    fun selectCategory(tid: Int) {
        val current = _uiState.value as? SpaceUiState.Success ?: return
        if (current.selectedTid == tid) return  // 避免重复选择
        
        android.util.Log.d("SpaceVM", " selectCategory: tid=$tid, currentOrder=$currentOrder")
        
        currentTid = tid
        val requestGeneration = beginVideoListRequest()
        val requestOrder = currentOrder
        val requestKeyword = currentKeyword
        val requestSpecialType = currentVideoSpecialType
        
        activeVideoListJob = viewModelScope.launch {
            _uiState.update { state ->
                (state as? SpaceUiState.Success)?.copy(
                    selectedTid = tid,
                    videos = emptyList(),
                    pendingLocateBvid = null,
                    isLoadingMore = true
                ) ?: state
            }
            
            try {
                if (!ensureWbiKeysLoaded()) {
                    if (!shouldApplySpaceVideoResult(currentMid, currentMid, requestGeneration, activeVideoListGeneration, tid, currentTid, requestOrder, currentOrder, requestKeyword, currentKeyword)) {
                        return@launch
                    }
                    _uiState.update { state ->
                        (state as? SpaceUiState.Success)?.copy(isLoadingMore = false) ?: state
                    }
                    return@launch
                }
                val result = fetchInitialSpaceVideos(
                    mid = currentMid,
                    imgKey = cachedImgKey,
                    subKey = cachedSubKey,
                    tid = tid,
                    order = requestOrder,
                    keyword = requestKeyword,
                    specialType = requestSpecialType
                )
                if (!shouldApplySpaceVideoResult(currentMid, currentMid, requestGeneration, activeVideoListGeneration, tid, currentTid, requestOrder, currentOrder, requestKeyword, currentKeyword)) {
                    return@launch
                }
                
                if (result != null) {
                    currentPage = result.resolvedPage
                    android.util.Log.d("SpaceVM", " selectCategory success: ${result.data.list.vlist.size} videos")
                    val hasMore = resolveNextSpaceVideoPage(
                        order = currentOrder,
                        currentPage = currentPage,
                        totalCount = result.data.page.count,
                        pageSize = pageSize
                    ) != null
                    _uiState.update { state ->
                        (state as? SpaceUiState.Success)?.copy(
                            videos = result.data.list.vlist,
                            totalVideos = result.data.page.count,
                            hasMoreVideos = hasMore,
                            isLoadingMore = false
                        ) ?: state
                    }
                } else {
                    android.util.Log.e("SpaceVM", " selectCategory failed: result is null")
                    _uiState.update { state ->
                        (state as? SpaceUiState.Success)?.copy(isLoadingMore = false) ?: state
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("SpaceVM", " selectCategory error: ${e.message}", e)
                if (!shouldApplySpaceVideoResult(currentMid, currentMid, requestGeneration, activeVideoListGeneration, tid, currentTid, requestOrder, currentOrder, requestKeyword, currentKeyword)) {
                    return@launch
                }
                _uiState.update { state ->
                    (state as? SpaceUiState.Success)?.copy(isLoadingMore = false) ?: state
                }
            }
        }
    }
    
    //  解析分类信息 - 从视频列表中统计分类
    private fun extractCategories(videos: List<SpaceVideoItem>): List<SpaceVideoCategory> {
        // 即使 typename 为空，也使用 typeid 创建分类
        return videos
            .filter { it.typeid > 0 }
            .groupBy { it.typeid }
            .map { (tid, list) ->
                // 优先使用 typename，若为空则使用 typeid 作为名称
                val name = list.firstOrNull { it.typename.isNotEmpty() }?.typename 
                    ?: localizedString(R.string.w14_spc_zone_id_fmt, "分区$tid", tid)
                SpaceVideoCategory(
                    tid = tid,
                    name = name,
                    count = list.size
                )
            }
            .sortedByDescending { it.count }
    }
    
    //  获取合集和系列列表
    private suspend fun fetchSeasonsSeriesList(mid: Long): SeasonsSeriesData? {
        return try {
            val response = spaceApi.getSeasonsSeriesList(mid)
            if (response.code == 0) {
                response.data
            } else {
                android.util.Log.e("SpaceVM", "fetchSeasonsSeriesList failed: ${response.message}")
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.e("SpaceVM", "fetchSeasonsSeriesList error: ${e.message}", e)
            null
        }
    }
    
    //  获取合集内的视频列表
    private suspend fun fetchSeasonArchives(mid: Long, seasonId: Long): List<SeasonArchiveItem>? {
        return try {
            val response = spaceApi.getSeasonArchives(mid, seasonId)
            if (response.code == 0) {
                response.data?.archives
            } else {
                android.util.Log.e("SpaceVM", "fetchSeasonArchives failed: ${response.message}")
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.e("SpaceVM", "fetchSeasonArchives error: ${e.message}", e)
            null
        }
    }
    
    //  获取系列内的视频列表
    private suspend fun fetchSeriesArchives(mid: Long, seriesId: Long): List<SeriesArchiveItem>? {
        return try {
            val response = spaceApi.getSeriesArchives(mid, seriesId)
            if (response.code == 0) {
                response.data?.archives
            } else {
                android.util.Log.e("SpaceVM", "fetchSeriesArchives failed: ${response.message}")
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.e("SpaceVM", "fetchSeriesArchives error: ${e.message}", e)
            null
        }
    }

    private suspend fun fetchCreatedFavoriteFolders(mid: Long): List<FavFolder> {
        return FavoriteRepository
            .getFavFolders(mid)
            .getOrNull()
            .orEmpty()
            .let(::resolveSpaceFavoriteFoldersForDisplay)
    }

    private suspend fun fetchCollectedFavoriteFolders(mid: Long): List<FavFolder> {
        return FavoriteRepository
            .getCollectedFavFolders(mid = mid, pn = 1, ps = 20, platform = "web")
            .getOrNull()
            ?.folders
            .orEmpty()
            .let(::resolveSpaceFavoriteFoldersForDisplay)
    }
    
    // ==========  主页 Tab 数据加载 ==========
    
    /** 主页标签按需加载；返回已加载的空间时保留内容，不重复请求。 */
    fun loadSpaceHome() {
        val current = _uiState.value as? SpaceUiState.Success ?: return
        if (activeSpaceHomeJob?.isActive == true || current.tabShellState.tabStates[SpaceMainTab.HOME]?.hasLoaded == true) return
        val mid = currentMid
        val generation = activeSpaceLoadGeneration
        _uiState.update { state ->
            (state as? SpaceUiState.Success)?.markTabLoading(SpaceMainTab.HOME) ?: state
        }
        activeSpaceHomeJob = viewModelScope.launch {
            try {
                val topVideo = async { fetchTopArc(mid) }
                val notice = async { fetchNotice(mid) }
                val resolvedTopVideo = topVideo.await()
                val resolvedNotice = notice.await().orEmpty()
                if (!shouldApplySpaceLoadResult(mid, currentMid, generation, activeSpaceLoadGeneration)) return@launch
                _uiState.update { state ->
                    if (state !is SpaceUiState.Success) return@update state
                    state.copy(
                        topVideo = resolvedTopVideo,
                        notice = resolvedNotice,
                        headerState = state.headerState.copy(topVideo = resolvedTopVideo, notice = resolvedNotice)
                    ).markTabResult(SpaceMainTab.HOME)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!shouldApplySpaceLoadResult(mid, currentMid, generation, activeSpaceLoadGeneration)) return@launch
                _uiState.update { state ->
                    if (state is SpaceUiState.Success) state.markTabResult(SpaceMainTab.HOME, error = e.message ?: localizedString(R.string.w14_load_failed, "加载失败")) else state
                }
            }
        }
    }

    private suspend fun fetchTopArc(mid: Long): SpaceTopArcData? {
        return try {
            val response = spaceApi.getTopArc(mid)
            if (response.code == 0) {
                response.data
            } else {
                // code != 0 可能是没有置顶视频，不算错误
                android.util.Log.d("SpaceVM", "fetchTopArc: code=${response.code}, msg=${response.message}")
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.e("SpaceVM", "fetchTopArc error: ${e.message}", e)
            null
        }
    }
    
    private suspend fun fetchNotice(mid: Long): String? {
        return try {
            val response = spaceApi.getNotice(mid)
            if (response.code == 0) {
                response.data.takeIf { it.isNotEmpty() }
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.e("SpaceVM", "fetchNotice error: ${e.message}", e)
            null
        }
    }
    
    // ==========  动态 Tab 数据加载 ==========
    
    /**
     * 加载 Web 动态并补齐官方评论摘要；分页游标、正文和展示顺序仍以 Web 为准。
     */
    fun loadSpaceDynamic(refresh: Boolean = false) {
        val current = _uiState.value as? SpaceUiState.Success ?: return
        if (current.isLoadingDynamics) return
        if (!refresh && !current.hasMoreDynamics) return
        val requestMid = currentMid
        val generation = activeSpaceLoadGeneration
        val identity = TokenManager.accountIdentity.value
        if (current.userInfo.mid != requestMid) return

        val initialOffset = if (refresh) "" else current.dynamicOffset
        activeSpaceDynamicJob = viewModelScope.launch {
            _uiState.update { state ->
                val latest = state as? SpaceUiState.Success ?: return@update state
                if (latest.userInfo.mid != requestMid) return@update latest
                latest.markTabLoading(SpaceMainTab.DYNAMIC).copy(
                    isLoadingDynamics = true,
                    lastDynamicLoadFailed = false
                )
            }
            
            try {
                var offset = initialOffset
                val accumulated = mutableListOf<SpaceDynamicItem>()
                var hasMore = true
                var pagesFetched = 0
                var failed = false

                while (true) {
                    val response = spaceApi.getSpaceDynamic(requestMid, offset)
                    if (identity != TokenManager.accountIdentity.value ||
                        !shouldApplySpaceLoadResult(requestMid, currentMid, generation, activeSpaceLoadGeneration)
                    ) return@launch
                    val responseData = response.data
                    if (response.code != 0 || responseData == null) {
                        android.util.Log.e("SpaceVM", " loadSpaceDynamic failed: code=${response.code}, msg=${response.message}")
                        failed = true
                        hasMore = false
                        break
                    }

                    accumulated += com.android.purebilibili.data.repository.filterGoodsSpaceDynamics(responseData.items)
                    pagesFetched += 1
                    val previousOffset = offset
                    offset = responseData.offset
                    hasMore = responseData.has_more
                    if (!shouldContinueDynamicFetchAfterFilter(
                            accumulatedVisibleCount = accumulated.size,
                            hasMore = hasMore,
                            previousOffset = previousOffset,
                            nextOffset = offset,
                            pagesFetched = pagesFetched
                        )
                    ) {
                        break
                    }
                }

                val enriched = DynamicCommentPreviewRepository.enrichSpace(accumulated, requestMid)
                if (identity != TokenManager.accountIdentity.value ||
                    !shouldApplySpaceLoadResult(requestMid, currentMid, generation, activeSpaceLoadGeneration)
                ) return@launch
                var totalDynamicCount = 0
                _uiState.update { state ->
                    val currentState = state as? SpaceUiState.Success ?: return@update state
                    if (currentState.userInfo.mid != requestMid) return@update currentState
                    val dynamics = if (refresh) enriched else currentState.dynamics + enriched
                    totalDynamicCount = dynamics.size

                    val fallbackLocation = if (currentState.headerState.userInfo?.ipLocation.isNullOrBlank()) {
                        dynamics.firstNotNullOfOrNull { item ->
                            item.modules.module_author?.pub_location_text?.takeIf { it.isNotBlank() }
                        }
                    } else {
                        null
                    }
                    val currentUserInfo = currentState.headerState.userInfo ?: currentState.userInfo
                    val (nextUserInfo, nextHeaderState) = if (!fallbackLocation.isNullOrBlank()) {
                        val locationTitle = if (fallbackLocation.startsWith("IP属地")) fallbackLocation else localizedString(R.string.w14_ip_location_fmt, "IP属地：$fallbackLocation", fallbackLocation.removePrefix("IP属地：").removePrefix("IP 属地：").trim())
                        val updatedTags = if (currentUserInfo.spaceTags.none { it.type == "location" || it.title.contains("IP") }) {
                            currentUserInfo.spaceTags + SpaceTagItem(type = "location", title = locationTitle)
                        } else {
                            currentUserInfo.spaceTags
                        }
                        val updatedUserInfo = currentUserInfo.copy(
                            ipLocation = fallbackLocation,
                            spaceTags = updatedTags
                        )
                        Pair(updatedUserInfo, currentState.headerState.copy(userInfo = updatedUserInfo))
                    } else {
                        Pair(currentState.userInfo, currentState.headerState)
                    }

                    currentState.copy(
                        userInfo = nextUserInfo,
                        headerState = nextHeaderState,
                        dynamics = dynamics,
                        dynamicOffset = offset,
                        hasMoreDynamics = hasMore,
                        isLoadingDynamics = false,
                        hasLoadedDynamicsOnce = true,
                        lastDynamicLoadFailed = failed
                    ).markTabResult(
                        SpaceMainTab.DYNAMIC,
                        error = if (failed) localizedString(R.string.w14_load_failed, "加载失败") else null
                    )
                }
                android.util.Log.d(
                    "SpaceVM",
                    " loadSpaceDynamic: total=$totalDynamicCount, hasMore=$hasMore, pagesFetched=$pagesFetched, failed=$failed"
                )
            } catch (e: CancellationException) {
                if (identity == TokenManager.accountIdentity.value &&
                    shouldApplySpaceLoadResult(requestMid, currentMid, generation, activeSpaceLoadGeneration)
                ) {
                    _uiState.update { state ->
                        (state as? SpaceUiState.Success)?.copy(isLoadingDynamics = false) ?: state
                    }
                }
                throw e
            } catch (e: Exception) {
                if (identity != TokenManager.accountIdentity.value ||
                    !shouldApplySpaceLoadResult(requestMid, currentMid, generation, activeSpaceLoadGeneration)
                ) return@launch
                android.util.Log.e("SpaceVM", "loadSpaceDynamic error: ${e.message}", e)
                val errorMessage = e.message ?: localizedString(R.string.w14_load_failed, "加载失败")
                _uiState.update { state ->
                    val currentState = state as? SpaceUiState.Success ?: return@update state
                    if (currentState.userInfo.mid != requestMid) return@update currentState
                    currentState.copy(
                        isLoadingDynamics = false,
                        hasLoadedDynamicsOnce = true,
                        lastDynamicLoadFailed = true,
                        hasMoreDynamics = false
                    ).markTabResult(
                        SpaceMainTab.DYNAMIC,
                        error = errorMessage
                    )
                }
            }
        }
    }

    fun removeSpaceDynamic(dynamicId: String) {
        _uiState.update { state ->
            val current = state as? SpaceUiState.Success ?: return@update state
            current.copy(
                dynamics = current.dynamics.filterNot { it.id_str == dynamicId }
            )
        }
    }

    fun loadSpaceBangumi(refresh: Boolean = false) {
        val current = _uiState.value as? SpaceUiState.Success ?: return
        if (current.isLoadingBangumi) return
        if (!refresh && !current.hasMoreBangumi) return

        val requestMid = currentMid
        val generation = activeSpaceLoadGeneration
        val page = if (refresh || !current.hasLoadedBangumiOnce) 1 else current.bangumiPage + 1
        _uiState.update { state ->
            (state as? SpaceUiState.Success)?.copy(isLoadingBangumi = true)?.markTabLoading(SpaceMainTab.BANGUMI) ?: state
        }
        viewModelScope.launch {
            BangumiRepository.getMyFollowBangumi(
                type = MY_FOLLOW_TYPE_BANGUMI,
                page = page,
                pageSize = 20,
                vmid = requestMid
            ).fold(
                onSuccess = { data ->
                    if (!shouldApplySpaceLoadResult(requestMid, currentMid, generation, activeSpaceLoadGeneration)) return@fold
                    val incomingItems = data.list.orEmpty()
                    _uiState.update { state ->
                        val latest = state as? SpaceUiState.Success ?: return@update state
                        if (latest.userInfo.mid != requestMid) return@update latest
                        val previousItems = if (refresh) emptyList() else latest.bangumiItems
                        val mergedItems = if (refresh) {
                            incomingItems
                        } else {
                            mergeSpaceBangumiItems(previousItems, incomingItems)
                        }
                        latest.copy(
                            bangumiItems = mergedItems,
                            bangumiTotal = data.total,
                            bangumiPage = data.pn.coerceAtLeast(page),
                            isLoadingBangumi = false,
                            hasMoreBangumi = shouldContinueSpaceBangumiPagination(
                                previousItemCount = previousItems.size,
                                mergedItemCount = mergedItems.size,
                                incomingItemCount = incomingItems.size,
                                responsePage = data.pn,
                                pageSize = data.ps,
                                total = data.total,
                            ),
                            hasLoadedBangumiOnce = true,
                            lastBangumiLoadFailed = false,
                        ).markTabResult(SpaceMainTab.BANGUMI)
                    }
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    if (!shouldApplySpaceLoadResult(requestMid, currentMid, generation, activeSpaceLoadGeneration)) return@fold
                    val errorMsg = error.message ?: localizedString(R.string.w14_spc_bangumi_err, "追番加载失败")
                    _uiState.update { state ->
                        val latest = state as? SpaceUiState.Success ?: return@update state
                        if (latest.userInfo.mid != requestMid) return@update latest
                        latest.copy(
                            isLoadingBangumi = false,
                            lastBangumiLoadFailed = true,
                            hasLoadedBangumiOnce = true
                        ).markTabResult(
                            SpaceMainTab.BANGUMI,
                            error = errorMsg,
                            // An automatic initial request must settle even on privacy/network errors;
                            // otherwise the keyed screen effect immediately retries forever.
                            hasLoaded = true,
                        )
                    }
                }
            )
        }
    }

    // ==========  课堂 Tab 数据加载 ==========

    fun loadSpaceCheese(refresh: Boolean = false) {
        val current = _uiState.value as? SpaceUiState.Success ?: return
        if (current.isLoadingCheese) return
        if (!refresh && !current.hasMoreCheese) return

        val mid = currentMid
        val generation = activeSpaceLoadGeneration
        val page = if (refresh || !current.hasLoadedCheeseOnce) 1 else current.cheesePage + 1
        activeSpaceCheeseProbeJob?.cancel()
        _uiState.update { state ->
            (state as? SpaceUiState.Success)?.copy(
                isLoadingCheese = true,
                lastCheeseLoadFailed = false
            )?.markTabLoading(SpaceMainTab.CHEESE) ?: state
        }
        activeSpaceCheeseJob = viewModelScope.launch {
            try {
                val response = spaceApi.getSpaceCheese(
                    mid = mid,
                    page = page,
                    pageSize = 30
                )
                if (!shouldApplySpaceLoadResult(mid, currentMid, generation, activeSpaceLoadGeneration)) return@launch
                if (response.code == 0 && response.data != null) {
                    val checkedResponseData = requireNotNull(response.data)
                    val incomingItems = checkedResponseData.items
                    val hasNext = checkedResponseData.page?.next == true
                    _uiState.update { state ->
                        val latest = state as? SpaceUiState.Success ?: return@update state
                        if (latest.userInfo.mid != mid) return@update latest
                        val previousItems = if (refresh) emptyList() else latest.cheeseItems
                        val mergedItems = if (refresh) {
                            incomingItems
                        } else {
                            mergeSpaceCheeseItems(previousItems, incomingItems)
                        }
                        latest.copy(
                            cheeseItems = mergedItems,
                            cheesePage = page,
                            isLoadingCheese = false,
                            hasMoreCheese = hasNext && incomingItems.isNotEmpty(),
                            hasLoadedCheeseOnce = true,
                            lastCheeseLoadFailed = false
                        ).markTabResult(SpaceMainTab.CHEESE)
                    }
                } else {
                    val errorMsg = response.message.ifBlank { localizedString(R.string.w14_spc_cheese_err, "课堂加载失败") }
                    _uiState.update { state ->
                        val latest = state as? SpaceUiState.Success ?: return@update state
                        if (latest.userInfo.mid != mid) return@update latest
                        latest.copy(
                            isLoadingCheese = false,
                            lastCheeseLoadFailed = true,
                            hasLoadedCheeseOnce = true
                        ).markTabResult(
                            SpaceMainTab.CHEESE,
                            error = errorMsg,
                            hasLoaded = true
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!shouldApplySpaceLoadResult(mid, currentMid, generation, activeSpaceLoadGeneration)) return@launch
                val errorMsg = e.message ?: localizedString(R.string.w14_spc_cheese_err, "课堂加载失败")
                _uiState.update { state ->
                    val latest = state as? SpaceUiState.Success ?: return@update state
                    if (latest.userInfo.mid != mid) return@update latest
                    latest.copy(
                        isLoadingCheese = false,
                        lastCheeseLoadFailed = true,
                        hasLoadedCheeseOnce = true
                    ).markTabResult(
                        SpaceMainTab.CHEESE,
                        error = errorMsg,
                        hasLoaded = true
                    )
                }
            }
        }
    }

    // ==========  Uploads Tab Sub-navigation ==========
    
    fun selectSubTab(tab: SpaceSubTab) {
        val current = _uiState.value as? SpaceUiState.Success ?: return
        val matched = current.contributionTabs.firstOrNull { it.subTab == tab }
        if (matched != null) {
            selectContributionTab(matched.id)
            return
        }
        updateContributionSelection(
            current = current,
            nextSubTab = tab,
            nextContributionTabId = createSpaceContributionTabId(param = tab.name.lowercase())
        )
    }

    fun selectContributionTab(tabId: String) {
        val current = _uiState.value as? SpaceUiState.Success ?: return
        val target = current.contributionTabs.firstOrNull { it.id == tabId } ?: return
        if (current.selectedContributionTabId == target.id && current.selectedSubTab == target.subTab) return
        updateContributionSelection(
            current = current,
            nextSubTab = target.subTab,
            nextContributionTabId = target.id
        )
    }

    private fun updateContributionSelection(
        current: SpaceUiState.Success,
        nextSubTab: SpaceSubTab,
        nextContributionTabId: String
    ) {
        var previousScope = SpaceSearchScope.NONE
        var nextScope = SpaceSearchScope.NONE
        var wasSuccess = false
        _uiState.update { state ->
            val latest = state as? SpaceUiState.Success ?: return@update state
            wasSuccess = true
            previousScope = resolveSpaceSearchScope(
                selectedMainTab = latest.tabShellState.selectedTab,
                selectedSubTab = latest.selectedSubTab
            )
            nextScope = resolveSpaceSearchScope(
                selectedMainTab = latest.tabShellState.selectedTab,
                selectedSubTab = nextSubTab
            )
            latest.copy(
                selectedSubTab = nextSubTab,
                selectedContributionTabId = nextContributionTabId,
                pendingLocateBvid = null,
                isSearchMode = if (previousScope == nextScope) latest.isSearchMode else false,
                searchQuery = if (previousScope == nextScope) latest.searchQuery else ""
            )
        }
        if (!wasSuccess) return
        if (previousScope == SpaceSearchScope.VIDEO && previousScope != nextScope && currentKeyword.isNotBlank()) {
            clearVideoSearchResults()
        }

        if (nextSubTab == SpaceSubTab.VIDEO || nextSubTab == SpaceSubTab.CHARGING_VIDEO) {
            val specialType = if (nextSubTab == SpaceSubTab.CHARGING_VIDEO) "charging" else null
            if (currentVideoSpecialType != specialType) {
                currentVideoSpecialType = specialType
                refreshVideoSearchResults()
                return
            }
        }
        ensureSelectedContributionContentLoaded()
    }

    fun dismissProfileNotice(id: Long) {
        _uiState.update {
            if (it is SpaceUiState.Success && it.profileNotice?.id == id) it.copy(profileNotice = null) else it
        }
    }

    fun dismissMedalWall() {
        _uiState.update { if (it is SpaceUiState.Success) it.copy(medalWall = null) else it }
    }

    fun dismissFollowedUsers() {
        _uiState.update { if (it is SpaceUiState.Success) it.copy(showFollowedUsers = false) else it }
    }

    fun openFollowedUsers() {
        val current = _uiState.value as? SpaceUiState.Success ?: return
        _uiState.update { if (it is SpaceUiState.Success) it.copy(showFollowedUsers = true) else it }
        if (!current.hasLoadedFollowedUsers) loadMoreFollowedUsers()
    }

    fun loadMoreFollowedUsers() {
        val current = _uiState.value as? SpaceUiState.Success ?: return
        if (current.isLoadingFollowedUsers || !current.hasMoreFollowedUsers) return
        val mid = currentMid
        val identity = TokenManager.accountIdentity.value
        val page = current.followedUsersPage
        _uiState.update { if (it is SpaceUiState.Success) it.copy(isLoadingFollowedUsers = true) else it }
        viewModelScope.launch {
            val result = com.android.purebilibili.data.repository.SpaceProfileRepository.followedUsers(mid, page)
            if (mid != currentMid || identity != TokenManager.accountIdentity.value) return@launch
            _uiState.update { state ->
                if (state !is SpaceUiState.Success) state else result.fold(
                    onSuccess = { data ->
                        val users = (state.followedUsers + data.list.orEmpty()).distinctBy { it.mid }
                        state.copy(followedUsers = users, followedUsersPage = page + 1,
                            hasMoreFollowedUsers = !data.list.isNullOrEmpty() && users.size < data.total,
                            isLoadingFollowedUsers = false, hasLoadedFollowedUsers = true)
                    },
                    onFailure = { state.copy(isLoadingFollowedUsers = false,
                        profileNotice = SpaceProfileNotice(localizedString(R.string.w14_spc_mutual_short, "也关注了 TA"), it.message ?: "加载失败")) },
                )
            }
        }
    }

    fun showFollowTime() = runProfileAction(localizedString(R.string.w14_spc_follow_time, "关注时间")) {
        com.android.purebilibili.data.repository.SpaceProfileRepository.followTime(currentMid).map { seconds ->
            java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date(seconds * 1000L))
        }
    }

    fun claimVipExperience() = runProfileAction(localizedString(R.string.w14_spc_vip_exp, "大会员经验")) {
        com.android.purebilibili.data.repository.SpaceProfileRepository.claimVipExperience().map { localizedString(R.string.w14_spc_vip_exp_claimed, "大会员经验已领取") }
    }

    fun toggleSpecialFollow() {
        val current = _uiState.value as? SpaceUiState.Success ?: return
        val add = current.userInfo.relationStatus != -10
        runProfileAction(localizedString(R.string.w14_special_follow, "特别关注")) {
            com.android.purebilibili.data.repository.SpaceProfileRepository.specialFollow(current.userInfo.mid, add)
                .onSuccess { refreshRelation() }
                .map { if (add) localizedString(R.string.w14_spc_special_added, "已加入特别关注") else localizedString(R.string.w14_spc_special_removed, "已移除特别关注") }
        }
    }

    private fun runProfileAction(title: String, action: suspend () -> Result<String>) {
        val current = _uiState.value as? SpaceUiState.Success ?: return
        if (current.isProfileActionRunning) return
        val mid = currentMid
        val identity = TokenManager.accountIdentity.value
        _uiState.update { if (it is SpaceUiState.Success) it.copy(isProfileActionRunning = true) else it }
        viewModelScope.launch {
            val result = action()
            if (mid != currentMid || identity != TokenManager.accountIdentity.value) return@launch
            _uiState.update { if (it is SpaceUiState.Success) it.copy(isProfileActionRunning = false,
                profileNotice = SpaceProfileNotice(title, result.getOrElse { error -> error.message ?: localizedString(R.string.w14_operation_failed, "操作失败") })) else it }
        }
    }

    fun loadMedalWall() {
        val current = _uiState.value as? SpaceUiState.Success ?: return
        if (current.isProfileActionRunning) return
        val mid = currentMid
        val identity = TokenManager.accountIdentity.value
        _uiState.update { if (it is SpaceUiState.Success) it.copy(isProfileActionRunning = true) else it }
        viewModelScope.launch {
            val result = com.android.purebilibili.data.repository.SpaceProfileRepository.medalWall(mid)
            if (mid != currentMid || identity != TokenManager.accountIdentity.value) return@launch
            _uiState.update { if (it is SpaceUiState.Success) it.copy(isProfileActionRunning = false,
                medalWall = result.getOrNull(),
                profileNotice = result.exceptionOrNull()?.let { error -> SpaceProfileNotice(localizedString(R.string.w14_spc_medal_wall_short, "勋章墙"), error.message ?: "加载失败") }) else it }
        }
    }

    fun toggleReservation(sid: Long) {
        val current = _uiState.value as? SpaceUiState.Success ?: return
        val item = current.reservations.firstOrNull { it.sid == sid } ?: return
        if (sid in current.reservationBusyIds) return
        val mid = currentMid
        val identity = TokenManager.accountIdentity.value
        _uiState.update { if (it is SpaceUiState.Success) it.copy(reservationBusyIds = it.reservationBusyIds + sid) else it }
        viewModelScope.launch {
            val result = com.android.purebilibili.data.repository.SpaceProfileRepository.reserve(sid, cancel = item.isFollow == 1)
            if (mid != currentMid || identity != TokenManager.accountIdentity.value) return@launch
            _uiState.update { if (it is SpaceUiState.Success) it.copy(
                reservationBusyIds = it.reservationBusyIds - sid,
                reservations = if (result.isFailure) it.reservations else it.reservations.map { reservation ->
                    if (reservation.sid != sid) reservation else reservation.copy(isFollow = if (item.isFollow == 1) 0 else 1,
                        total = (reservation.total + if (item.isFollow == 1) -1 else 1).coerceAtLeast(0))
                },
                profileNotice = result.exceptionOrNull()?.let { error -> SpaceProfileNotice(localizedString(R.string.w14_spc_reserve_btn, "预约"), error.message ?: localizedString(R.string.w14_operation_failed, "操作失败")) },
            ) else it }
        }
    }

    fun selectOpusFilter(meta: String) {
        val current = _uiState.value as? SpaceUiState.Success ?: return
        if (current.opusFilter == meta) return
        _uiState.update { if (it is SpaceUiState.Success) it.copy(opusFilter = meta, opusItems = emptyList(), opusCollections = emptyList(), opusOffset = "", hasMoreOpus = true) else it }
        loadSpaceOpus(refresh = true)
    }

    fun loadSpaceOpus(refresh: Boolean = false) {
        ensureContributionAccount()
        val current = _uiState.value as? SpaceUiState.Success ?: return
        if ((current.isLoadingOpus || !current.hasMoreOpus) && !refresh) return
        activeSpaceOpusJob?.cancel()
        val mid = currentMid
        val generation = activeSpaceLoadGeneration
        val identity = TokenManager.accountIdentity.value
        val offset = if (refresh) "" else current.opusOffset
        val filter = current.opusFilter
        _uiState.update { state ->
            (state as? SpaceUiState.Success)?.copy(isLoadingOpus = true, opusError = null) ?: state
        }
        activeSpaceOpusJob = viewModelScope.launch {
            val result = com.android.purebilibili.data.repository.SpaceProfileRepository.opus(mid, offset, filter)
            if (identity != TokenManager.accountIdentity.value ||
                !shouldApplySpaceLoadResult(mid, currentMid, generation, activeSpaceLoadGeneration)) return@launch
            _uiState.update { state ->
                if (state !is SpaceUiState.Success || state.opusFilter != filter) state else result.fold(
                    onSuccess = { data -> state.copy(
                        opusItems = ((if (refresh) emptyList() else state.opusItems) + data.items).distinctBy { it.id },
                        opusCollections = if (refresh || offset.isBlank()) data.collections else state.opusCollections,
                        opusOffset = data.next, hasMoreOpus = data.next.isNotBlank(),
                        hasLoadedOpus = true, isLoadingOpus = false, opusError = null,
                    ) },
                    onFailure = { state.copy(isLoadingOpus = false, opusError = it.message ?: localizedString(R.string.w14_spc_opus_err, "图文加载失败")) },
                )
            }
        }
    }

    fun loadSpaceComics() {
        ensureContributionAccount()
        val current = _uiState.value as? SpaceUiState.Success ?: return
        if (current.isLoadingComics) return
        val mid = currentMid
        val generation = activeSpaceLoadGeneration
        _uiState.update { state ->
            (state as? SpaceUiState.Success)?.copy(isLoadingComics = true, comicError = null) ?: state
        }
        viewModelScope.launch {
            val result = com.android.purebilibili.data.repository.SpaceProfileRepository.comics(mid)
            if (!shouldApplySpaceLoadResult(mid, currentMid, generation, activeSpaceLoadGeneration)) return@launch
            _uiState.update { state ->
                if (state !is SpaceUiState.Success) state else state.copy(
                    comics = result.getOrNull()?.item ?: state.comics,
                    isLoadingComics = false,
                    hasLoadedComics = result.isSuccess,
                    comicError = result.exceptionOrNull()?.message,
                )
            }
        }
    }

    private fun ensureSelectedContributionContentLoaded() {
        val current = _uiState.value as? SpaceUiState.Success ?: return
        if (current.tabShellState.selectedTab != SpaceMainTab.CONTRIBUTION) return

        val selectedContributionTab = resolveSelectedContributionTab(
            tabs = current.contributionTabs,
            selectedTabId = current.selectedContributionTabId,
            selectedSubTab = current.selectedSubTab
        )

        when (selectedContributionTab.subTab) {
            SpaceSubTab.VIDEO,
            SpaceSubTab.CHARGING_VIDEO -> {
                if (shouldHydrateSpaceContributionVideos(
                        current.totalVideos, current.videos.size, pageSize, current.selectedSubTab,
                        currentTid, currentOrder, currentKeyword
                    ) && (!current.isLoadingMore || activeVideoListJob?.isActive != true && videoPagingJob?.isActive != true)
                ) {
                    hydrateInitialContributionVideos(currentMid, activeSpaceLoadGeneration)
                } else if (current.videos.isEmpty() && !current.isLoadingMore) {
                    refreshVideoSearchResults()
                }
            }
            SpaceSubTab.AUDIO -> {
                // 聚合接口只给 3 条音频预览但 totalAudios 是全量数（如 15）：
                // 预览不足以填满时必须用 song/upper 补拉全量，否则列表与计数不符。
                if ((current.audios.isEmpty() || current.audios.size < current.totalAudios) &&
                    !current.isLoadingAudios
                ) {
                    loadSpaceAudios(refresh = true)
                }
            }
            SpaceSubTab.OPUS -> {
                if (!current.hasLoadedOpus && !current.isLoadingOpus) loadSpaceOpus()
            }
            SpaceSubTab.ARTICLE -> {
                if (current.articles.isEmpty() && !current.isLoadingArticles) {
                    loadSpaceArticles(refresh = true)
                }
            }
            SpaceSubTab.SEASON_VIDEO -> {
                val seasonId = selectedContributionTab.seasonId
                val season = current.seasons.firstOrNull { it.meta.season_id == seasonId }
                val currentArchives = current.seasonArchives[seasonId].orEmpty()
                val expectedCount = (season?.meta?.total ?: 1).coerceAtLeast(1)
                if (seasonId > 0L && currentArchives.size < expectedCount) {
                    loadSelectedSeasonArchives(seasonId)
                }
            }
            SpaceSubTab.SERIES -> {
                val seriesId = selectedContributionTab.seriesId
                val series = current.series.firstOrNull { it.meta.series_id == seriesId }
                val currentArchives = current.seriesArchives[seriesId].orEmpty()
                val expectedCount = (series?.meta?.total ?: 1).coerceAtLeast(1)
                if (seriesId > 0L && currentArchives.size < expectedCount) {
                    loadSelectedSeriesArchives(seriesId)
                }
            }
            SpaceSubTab.COMIC -> if (!current.hasLoadedComics && !current.isLoadingComics) loadSpaceComics()
            else -> Unit
        }
    }

    private fun loadSelectedSeasonArchives(seasonId: Long) {
        loadCollectionArchives(SpaceCollectionPreviewKey(SpaceCollectionKind.SEASON, seasonId))
    }

    private fun loadSelectedSeriesArchives(seriesId: Long) {
        loadCollectionArchives(SpaceCollectionPreviewKey(SpaceCollectionKind.SERIES, seriesId))
    }

    internal fun loadCollectionPreview(key: SpaceCollectionPreviewKey) {
        val state = _uiState.value as? SpaceUiState.Success ?: return
        val loaded = when (key.kind) {
            SpaceCollectionKind.SEASON -> state.seasonArchives.containsKey(key.id)
            SpaceCollectionKind.SERIES -> state.seriesArchives.containsKey(key.id)
        }
        if (!loaded) loadCollectionArchives(key)
    }

    private fun loadCollectionArchives(key: SpaceCollectionPreviewKey) {
        if (collectionArchiveJobs[key]?.isActive == true) return
        val requestMid = currentMid
        val generation = activeSpaceLoadGeneration
        // 先登记再启动，缓存即时返回时也能可靠地移除本次请求。
        val job = viewModelScope.launch(start = CoroutineStart.LAZY) {
            try {
                when (key.kind) {
                    SpaceCollectionKind.SEASON -> {
                        val archives = fetchSeasonArchives(requestMid, key.id) ?: return@launch
                        if (!shouldApplySpaceLoadResult(requestMid, currentMid, generation, activeSpaceLoadGeneration)) return@launch
                        _uiState.update { state ->
                            if (state is SpaceUiState.Success) applySpaceSeasonArchives(state, key.id, archives) else state
                        }
                    }
                    SpaceCollectionKind.SERIES -> {
                        val archives = fetchSeriesArchives(requestMid, key.id) ?: return@launch
                        if (!shouldApplySpaceLoadResult(requestMid, currentMid, generation, activeSpaceLoadGeneration)) return@launch
                        _uiState.update { state ->
                            if (state is SpaceUiState.Success) applySpaceSeriesArchives(state, key.id, archives) else state
                        }
                    }
                }
            } finally {
                collectionArchiveJobs.remove(key, coroutineContext.job)
            }
        }
        collectionArchiveJobs[key] = job
        job.start()
    }

    fun setSearchMode(enabled: Boolean) {
        val current = _uiState.value as? SpaceUiState.Success ?: return
        val scope = resolveSpaceSearchScope(
            selectedMainTab = current.tabShellState.selectedTab,
            selectedSubTab = current.selectedSubTab
        )
        if (scope == SpaceSearchScope.NONE) return

        if (enabled) {
            _uiState.update { state ->
                (state as? SpaceUiState.Success)?.copy(isSearchMode = true, pendingLocateBvid = null) ?: state
            }
            return
        }

        activeSpaceSearchJob?.cancel()
        _uiState.update { state ->
            (state as? SpaceUiState.Success)?.copy(
                isSearchMode = false,
                searchQuery = ""
            ) ?: state
        }
        if (scope == SpaceSearchScope.VIDEO && currentKeyword.isNotBlank()) {
            clearVideoSearchResults()
        } else {
            currentKeyword = ""
        }
    }

    fun updateSearchQuery(query: String) {
        val current = _uiState.value as? SpaceUiState.Success ?: return
        val scope = resolveSpaceSearchScope(
            selectedMainTab = current.tabShellState.selectedTab,
            selectedSubTab = current.selectedSubTab
        )
        if (scope == SpaceSearchScope.NONE) return

        _uiState.update { state ->
            (state as? SpaceUiState.Success)?.copy(
                isSearchMode = true,
                searchQuery = query
            ) ?: state
        }

        activeSpaceSearchJob?.cancel()
        when (scope) {
            SpaceSearchScope.VIDEO -> {
                activeSpaceSearchJob = viewModelScope.launch {
                    delay(SPACE_DYNAMIC_SEARCH_DEBOUNCE_MS)
                    currentKeyword = query.trim()
                    refreshVideoSearchResults()
                }
            }
            SpaceSearchScope.DYNAMIC -> {
                activeSpaceSearchJob = viewModelScope.launch {
                    delay(SPACE_DYNAMIC_SEARCH_DEBOUNCE_MS)
                    prefetchSpaceDynamicsForSearch(query)
                }
            }
            SpaceSearchScope.NONE -> Unit
        }
    }

    fun locatePlayedVideoContribution(targetBvid: String) {
        val normalizedBvid = targetBvid.trim()
        if (normalizedBvid.isBlank()) return
        // 播放页与观看记录都提供 BVID，同标题投稿也只定位请求的那条。
        openVideoContributionPosition(normalizedBvid)
    }

    private val _locateEvents = kotlinx.coroutines.channels.Channel<String>(kotlinx.coroutines.channels.Channel.BUFFERED)
    val locateEvents: kotlinx.coroutines.flow.Flow<String> = _locateEvents.receiveAsFlow()

    private fun openVideoContributionPosition(targetBvid: String) {
        val current = _uiState.value as? SpaceUiState.Success ?: return
        if (current.pendingLocateBvid == targetBvid) return
        val videoTab = current.contributionTabs.firstOrNull { it.subTab == SpaceSubTab.VIDEO }
        if (videoTab == null) {
            _locateEvents.trySend(localizedString(R.string.w14_spc_locate_none, "该空间没有可定位的视频投稿"))
            return
        }

        val needsHydration = shouldHydrateSpaceContributionVideos(
            current.totalVideos, current.videos.size, pageSize, SpaceSubTab.VIDEO,
            currentTid, currentOrder, currentKeyword,
        )
        val hasLoadedTarget = !needsHydration && current.videos.any { it.bvid == targetBvid }
        val canContinueUnfilteredList = currentTid == 0 && currentOrder == VideoSortOrder.PUBDATE &&
            !current.lastVideoPageLoadFailed &&
            (current.isLoadingMore || !needsHydration && current.videos.isNotEmpty())
        val reuseLoadedVideos = currentVideoSpecialType == null && currentKeyword.isBlank() &&
            (hasLoadedTarget || canContinueUnfilteredList)
        if (!reuseLoadedVideos) {
            currentTid = 0
            currentOrder = VideoSortOrder.PUBDATE
            currentKeyword = ""
            currentVideoSpecialType = null
        }
        _selectedMainTab.value = mainTabToTabIndex(SpaceMainTab.CONTRIBUTION)
        savedStateHandle[KEY_SELECTED_MAIN_TAB] = _selectedMainTab.value
        _uiState.update { state ->
            val latest = state as? SpaceUiState.Success ?: return@update state
            latest.copy(
                selectedTid = currentTid,
                sortOrder = currentOrder,
                selectedSubTab = SpaceSubTab.VIDEO,
                selectedContributionTabId = videoTab.id,
                isSearchMode = false,
                searchQuery = "",
                pendingLocateBvid = targetBvid,
                lastVideoPageLoadFailed = reuseLoadedVideos && latest.lastVideoPageLoadFailed,
                videos = if (reuseLoadedVideos) latest.videos else emptyList(),
                isLoadingMore = !reuseLoadedVideos || latest.isLoadingMore,
                tabShellState = latest.tabShellState.withSelectedTab(SpaceMainTab.CONTRIBUTION)
            )
        }
        if (!reuseLoadedVideos) refreshVideoSearchResults()
    }

    fun consumePendingLocateBvid(bvid: String) {
        clearPendingLocate(bvid)
    }

    fun reportPendingLocateBvidMissing(bvid: String) {
        if (clearPendingLocate(bvid)) _locateEvents.trySend(localizedString(R.string.w14_spc_locate_missing, "未在该 UP 的投稿中找到该视频"))
    }

    fun reportPendingLocateBvidLoadFailed(bvid: String) {
        if (clearPendingLocate(bvid)) _locateEvents.trySend(localizedString(R.string.w14_spc_locate_failed, "加载投稿失败，请稍后重试定位"))
    }

    private fun clearPendingLocate(bvid: String): Boolean {
        val previous = _uiState.getAndUpdate { state ->
            if (state is SpaceUiState.Success && state.pendingLocateBvid == bvid) {
                state.copy(pendingLocateBvid = null)
            } else state
        }
        return (previous as? SpaceUiState.Success)?.pendingLocateBvid == bvid
    }

    /**
     * When local filter has no hits, auto-pull more dynamic pages and re-filter.
     * Stops on first match, feed end, or [SPACE_DYNAMIC_SEARCH_PREFETCH_PAGE_LIMIT].
     */
    private suspend fun prefetchSpaceDynamicsForSearch(query: String) {
        val normalizedQuery = query.trim()
        if (normalizedQuery.isEmpty()) return
        val requestMid = currentMid
        val generation = activeSpaceLoadGeneration
        val identity = TokenManager.accountIdentity.value

        var pagesFetchedForSearch = 0
        while (true) {
            if (identity != TokenManager.accountIdentity.value ||
                !shouldApplySpaceLoadResult(requestMid, currentMid, generation, activeSpaceLoadGeneration)
            ) return
            val state = _uiState.value as? SpaceUiState.Success ?: return
            if (state.searchQuery.trim() != normalizedQuery) return
            if (state.tabShellState.selectedTab != SpaceMainTab.DYNAMIC) return

            val matchCount = filterSpaceDynamicItemsByQuery(state.dynamics, normalizedQuery).size
            if (!shouldPrefetchMoreSpaceDynamicsForSearch(
                    query = normalizedQuery,
                    matchCount = matchCount,
                    hasMore = state.hasMoreDynamics,
                    pagesFetchedForSearch = pagesFetchedForSearch
                )
            ) {
                return
            }

            if (state.isLoadingDynamics) {
                // Wait for an in-flight list load (scroll / initial) instead of racing.
                delay(80L)
                continue
            }

            val fetched = fetchNextSpaceDynamicPage()
            if (!fetched) return
            pagesFetchedForSearch += 1
        }
    }

    /**
     * Loads one additional space-dynamic page into Success state.
     * @return true if a network page was applied; false on failure / no more / cancelled.
     */
    private suspend fun fetchNextSpaceDynamicPage(): Boolean {
        val requestMid = currentMid
        val generation = activeSpaceLoadGeneration
        val identity = TokenManager.accountIdentity.value
        var offsetToFetch = ""
        var started = false
        _uiState.update { state ->
            val current = state as? SpaceUiState.Success ?: return@update state
            if (current.isLoadingDynamics || !current.hasMoreDynamics || current.userInfo.mid != requestMid) {
                return@update current
            }
            started = true
            offsetToFetch = current.dynamicOffset
            current.markTabLoading(SpaceMainTab.DYNAMIC).copy(
                isLoadingDynamics = true,
                lastDynamicLoadFailed = false
            )
        }
        if (!started) return false

        return try {
            val response = spaceApi.getSpaceDynamic(requestMid, offsetToFetch)
            if (identity != TokenManager.accountIdentity.value ||
                !shouldApplySpaceLoadResult(requestMid, currentMid, generation, activeSpaceLoadGeneration)
            ) return false
            val responseData = response.data
            if (response.code != 0 || responseData == null) {
                _uiState.update { state ->
                    val failed = state as? SpaceUiState.Success ?: return@update state
                    if (failed.userInfo.mid != requestMid) return@update failed
                    failed.copy(
                        isLoadingDynamics = false,
                        lastDynamicLoadFailed = true
                    ).markTabResult(SpaceMainTab.DYNAMIC, error = localizedString(R.string.w14_load_failed, "加载失败"))
                }
                return false
            }

            val incoming = DynamicCommentPreviewRepository.enrichSpace(
                com.android.purebilibili.data.repository.filterGoodsSpaceDynamics(responseData.items),
                requestMid
            )
            if (identity != TokenManager.accountIdentity.value ||
                !shouldApplySpaceLoadResult(requestMid, currentMid, generation, activeSpaceLoadGeneration)
            ) return false

            var applied = false
            _uiState.update { state ->
                val latest = state as? SpaceUiState.Success ?: return@update state
                if (latest.userInfo.mid != requestMid) return@update latest
                applied = true
                val merged = mergeSpaceDynamicPages(existing = latest.dynamics, incoming = incoming)
                latest.copy(
                    dynamics = merged,
                    dynamicOffset = responseData.offset,
                    hasMoreDynamics = responseData.has_more,
                    isLoadingDynamics = false,
                    hasLoadedDynamicsOnce = true,
                    lastDynamicLoadFailed = false
                ).markTabResult(SpaceMainTab.DYNAMIC, error = null)
            }
            applied
        } catch (e: CancellationException) {
            if (identity == TokenManager.accountIdentity.value &&
                shouldApplySpaceLoadResult(requestMid, currentMid, generation, activeSpaceLoadGeneration)
            ) {
                _uiState.update { state ->
                    (state as? SpaceUiState.Success)?.copy(isLoadingDynamics = false) ?: state
                }
            }
            throw e
        } catch (e: Exception) {
            if (identity != TokenManager.accountIdentity.value ||
                !shouldApplySpaceLoadResult(requestMid, currentMid, generation, activeSpaceLoadGeneration)
            ) return false
            android.util.Log.e("SpaceVM", "fetchNextSpaceDynamicPage error: ${e.message}", e)
            val errorMsg = e.message ?: localizedString(R.string.w14_load_failed, "加载失败")
            _uiState.update { state ->
                val failed = state as? SpaceUiState.Success ?: return@update state
                if (failed.userInfo.mid != requestMid) return@update failed
                failed.copy(
                    isLoadingDynamics = false,
                    lastDynamicLoadFailed = true
                ).markTabResult(SpaceMainTab.DYNAMIC, error = errorMsg)
            }
            false
        }
    }
    
    private fun ensureContributionAccount() {
        val identity = TokenManager.accountIdentity.value
        if (identity == contributionAccount) return
        contributionAccount = identity
        activeSpaceAudioJob?.cancel()
        activeSpaceArticleJob?.cancel()
        activeSpaceOpusJob?.cancel()
        activeSpaceDynamicJob?.cancel()
        audioPagingSession = null
        articlePagingSession = null
        videoPagingJob?.cancel()
        videoPagingSession = null
        _uiState.update { state ->
            (state as? SpaceUiState.Success)?.copy(isLoadingAudios = false, isLoadingArticles = false, isLoadingMore = false,
                isLoadingDynamics = false,
                opusItems = emptyList(), opusCollections = emptyList(), opusOffset = "", opusFilter = "all", hasLoadedOpus = false, hasMoreOpus = true, isLoadingOpus = false,
                comics = emptyList(), hasLoadedComics = false, isLoadingComics = false, comicError = null,
                showFollowedUsers = false, followedUsers = emptyList(), followedUsersPage = 1, hasMoreFollowedUsers = true,
                hasLoadedFollowedUsers = false, isLoadingFollowedUsers = false,
                reservationBusyIds = emptySet(), profileNotice = null, isProfileActionRunning = false, medalWall = null) ?: state
        }
    }

    fun loadSpaceAudios(refresh: Boolean = false) {
        ensureContributionAccount()
        if (_uiState.value !is SpaceUiState.Success) return
        if (!refresh && audioPagingSession != null) {
            audioPagingSession?.appendOrRetry()
            return
        }
        activeSpaceAudioJob?.cancel()
        val requestMid = currentMid
        val generation = activeSpaceLoadGeneration
        val identity = contributionAccount
        lateinit var session: ForwardPagingSession<Int, SpaceContributionPage<SpaceAudioItem>>
        session = ForwardPagingSession(
            config = PagingConfig(pageSize = 1, initialLoadSize = 1, prefetchDistance = 1, enablePlaceholders = false),
            sourceFactory = {
                spaceContributionPagingSource<SpaceAudioItem>(itemKey = { it.id }) { number ->
                    val response = checkNotNull(fetchSpaceAudioList(requestMid, number)) { localizedString(R.string.w14_spc_audio_err, "音频加载失败") }
                    check(response.code == 0) { localizedString(R.string.w14_spc_audio_err_code_fmt, "音频加载失败：${response.code}", response.code) }
                    val data = checkNotNull(response.data) { localizedString(R.string.w14_spc_audio_incomplete, "音频内容响应不完整") }
                    val items = data.data.orEmpty()
                    val more = if (data.pageCount > 0) number < data.pageCount else
                        (number.toLong() * SPACE_AUDIO_PAGE_SIZE_CONST < data.totalSize || items.size >= SPACE_AUDIO_PAGE_SIZE_CONST)
                    SpaceContributionPage(number, items, data.totalSize, more)
                }
            },
            onChanged = { pages, states ->
                if (audioPagingSession === session && identity == TokenManager.accountIdentity.value &&
                    shouldApplySpaceLoadResult(requestMid, currentMid, generation, activeSpaceLoadGeneration) && states != null
                ) {
                    val failure = (states.refresh as? LoadState.Error)?.error ?: (states.append as? LoadState.Error)?.error
                    val ready = states.refresh is LoadState.NotLoading && pages.isNotEmpty()
                    val loading = states.refresh is LoadState.Loading || states.append is LoadState.Loading
                    _uiState.update { state ->
                        val latest = state as? SpaceUiState.Success
                        if (latest == null) state else {
                            val items = if (ready) pages.flatMap { it.items } else latest.audios
                            val next = latest.copy(
                                audios = items,
                                totalAudios = if (ready) maxOf(pages.last().total, items.size) else latest.totalAudios,
                                audioPage = pages.lastOrNull()?.number ?: latest.audioPage,
                                hasMoreAudios = !states.append.endOfPaginationReached,
                                isLoadingAudios = loading,
                            )
                            if (loading) next.markTabLoading(SpaceMainTab.CONTRIBUTION) else
                                next.markTabResult(SpaceMainTab.CONTRIBUTION, error = failure?.let { it.message ?: localizedString(R.string.w14_spc_audio_err, "音频加载失败") })
                        }
                    }
                }
            }
        )
        audioPagingSession = session
        activeSpaceAudioJob = viewModelScope.launch { session.run() }
    }

    fun loadSpaceArticles(refresh: Boolean = false) {
        ensureContributionAccount()
        if (_uiState.value !is SpaceUiState.Success) return
        activeSpaceArticleProbeJob?.cancel()
        if (!refresh && articlePagingSession != null) {
            articlePagingSession?.appendOrRetry()
            return
        }
        activeSpaceArticleJob?.cancel()
        val requestMid = currentMid
        val generation = activeSpaceLoadGeneration
        val identity = contributionAccount
        lateinit var session: ForwardPagingSession<Int, SpaceContributionPage<SpaceArticleItem>>
        session = ForwardPagingSession(
            config = PagingConfig(pageSize = 1, initialLoadSize = 1, prefetchDistance = 1, enablePlaceholders = false),
            sourceFactory = {
                spaceContributionPagingSource<SpaceArticleItem>(itemKey = { it.id }) { number ->
                    val response = checkNotNull(fetchSpaceArticleList(requestMid, number)) { localizedString(R.string.w14_spc_article_err, "专栏加载失败") }
                    check(response.code == 0) { localizedString(R.string.w14_spc_article_err_code_fmt, "专栏加载失败：${response.code}", response.code) }
                    val data = checkNotNull(response.data) { localizedString(R.string.w14_spc_article_incomplete, "专栏内容响应不完整") }
                    SpaceContributionPage(number, data.lists, data.total, data.has_more, data.offset)
                }
            },
            onChanged = { pages, states ->
                if (articlePagingSession === session && identity == TokenManager.accountIdentity.value &&
                    shouldApplySpaceLoadResult(requestMid, currentMid, generation, activeSpaceLoadGeneration) && states != null
                ) {
                    val failure = (states.refresh as? LoadState.Error)?.error ?: (states.append as? LoadState.Error)?.error
                    val ready = states.refresh is LoadState.NotLoading && pages.isNotEmpty()
                    val loading = states.refresh is LoadState.Loading || states.append is LoadState.Loading
                    _uiState.update { state ->
                        val latest = state as? SpaceUiState.Success
                        if (latest == null) state else {
                            val items = if (ready) pages.flatMap { it.items } else latest.articles
                            val next = latest.copy(
                                articles = items,
                                totalArticles = if (ready) maxOf(pages.last().total, items.size) else latest.totalArticles,
                                articlePage = pages.lastOrNull()?.number ?: latest.articlePage,
                                hasMoreArticles = !states.append.endOfPaginationReached,
                                isLoadingArticles = loading,
                                articleOffset = pages.lastOrNull()?.offset ?: latest.articleOffset,
                                contributionTabs = ensureSpaceContributionTabsForAvailableContent(latest.contributionTabs, hasArticles = items.isNotEmpty()),
                            )
                            if (loading) next.markTabLoading(SpaceMainTab.CONTRIBUTION) else
                                next.markTabResult(SpaceMainTab.CONTRIBUTION, error = failure?.let { it.message ?: localizedString(R.string.w14_spc_article_err, "专栏加载失败") })
                        }
                    }
                }
            }
        )
        articlePagingSession = session
        activeSpaceArticleJob = viewModelScope.launch { session.run() }
    }

    private fun probeSpaceArticles(mid: Long, requestGeneration: Long) {
        val current = _uiState.value as? SpaceUiState.Success ?: return
        if (articlePagingSession != null || current.contributionTabs.any { it.subTab == SpaceSubTab.ARTICLE }) return
        activeSpaceArticleProbeJob = viewModelScope.launch {
            val response = fetchSpaceArticleList(mid, page = 1, pageSize = 1) ?: return@launch
            if (!shouldApplySpaceLoadResult(mid, currentMid, requestGeneration, activeSpaceLoadGeneration)) return@launch
            val data = response.data
            if (response.code != 0 || data == null || data.lists.isEmpty()) return@launch
            _uiState.update { state ->
                if (state !is SpaceUiState.Success) return@update state
                state.copy(contributionTabs = ensureSpaceContributionTabsForAvailableContent(state.contributionTabs, hasArticles = true))
            }
        }
    }

    private fun probeSpaceCheese(mid: Long, requestGeneration: Long) {
        val current = _uiState.value as? SpaceUiState.Success ?: return
        if (current.hasCheeseTab || current.hasLoadedCheeseOnce || current.isLoadingCheese) return
        activeSpaceCheeseProbeJob = viewModelScope.launch {
            try {
                val response = spaceApi.getSpaceCheese(mid = mid, page = 1, pageSize = 1)
                if (!shouldApplySpaceLoadResult(mid, currentMid, requestGeneration, activeSpaceLoadGeneration)) return@launch
                if (response.code != 0 || response.data?.items.isNullOrEmpty()) return@launch
                _uiState.update { state ->
                    if (state !is SpaceUiState.Success) return@update state
                    state.copy(
                        hasCheeseTab = true,
                        mainTabs = if (state.mainTabs.any { it.tab == SpaceMainTab.CHEESE }) state.mainTabs
                            else state.mainTabs + SpaceMainTabItem(SpaceMainTab.CHEESE, localizedString(R.string.w14_tab_classroom, "课堂")),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("SpaceVM", "probeCheese error: ${e.message}")
            }
        }
    }

    private suspend fun fetchSpaceAudioList(uid: Long, page: Int): SpaceAudioResponse? {
        return try {
            spaceApi.getSpaceAudioList(uid = uid, pn = page)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.e("SpaceVM", "fetchAudio error: ${e.message}")
            null
        }
    }

    private suspend fun fetchSpaceArticleList(mid: Long, page: Int, pageSize: Int = 30): SpaceArticleResponse? {
        return try {
            if (!ensureWbiKeysLoaded()) return null
            val params = WbiUtils.sign(
                mapOf(
                    "mid" to mid.toString(),
                    "pn" to page.toString(),
                    "ps" to pageSize.toString(),
                    "sort" to "publish_time"
                ),
                cachedImgKey,
                cachedSubKey
            )
            spaceApi.getSpaceArticleList(params)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.e("SpaceVM", "fetchArticle error: ${e.message}")
            null
        }
    }
    // ==========  关注 / 取关逻辑 ==========
    
    fun refreshRelation() {
        loadSpaceFollowStatus(currentMid, activeSpaceLoadGeneration)
    }

    fun toggleFollow() {
        val current = _uiState.value as? SpaceUiState.Success ?: return
        if (followToggleInFlight) return
        val previousFollowed = current.userInfo.isFollowed
        val previousRelationStatus = current.userInfo.relationStatus
        val mid = current.userInfo.mid

        followToggleInFlight = true
        viewModelScope.launch {
            // 1. 乐观更新 UI（基于最新状态原子写入，避免后续请求返回后被旧快照覆盖）
            val nextFollowed = !previousFollowed
            val nextRelationStatus = if (nextFollowed) 2 else 0
            fun applyRelationToLatest(followed: Boolean, relationStatus: Int) {
                _uiState.update { state ->
                    val latest = state as? SpaceUiState.Success ?: return@update state
                    if (latest.userInfo.mid != mid) return@update state
                    val updatedUserInfo = latest.userInfo.copy(
                        isFollowed = followed,
                        relationStatus = relationStatus,
                    )
                    latest.copy(
                        userInfo = updatedUserInfo,
                        headerState = latest.headerState.copy(userInfo = updatedUserInfo),
                    )
                }
            }
            applyRelationToLatest(nextFollowed, nextRelationStatus)
            
            try {
                // 2. 调用统一仓库逻辑
                val result = ActionRepository.followUser(mid = mid, follow = nextFollowed)
                if (result.isFailure) {
                    applyRelationToLatest(previousFollowed, previousRelationStatus)
                    com.android.purebilibili.core.util.Logger.e(
                        "SpaceVM",
                        "toggleFollow failed: ${result.exceptionOrNull()?.message}"
                    )
                } else {
                    applyRelationToLatest(nextFollowed, nextRelationStatus)

                    if (nextFollowed) {
                        showFollowGroupDialogForUser(mid)
                    }

                    val relationStat = fetchRelationStat(mid)
                    if (relationStat != null) {
                        _uiState.update { state ->
                            val currentState = state as? SpaceUiState.Success ?: return@update state
                            if (currentState.userInfo.mid != mid) return@update state
                            currentState.copy(
                                relationStat = relationStat,
                                headerState = currentState.headerState.copy(relationStat = relationStat)
                            )
                        }
                    }
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                // 失败回滚
                com.android.purebilibili.core.util.Logger.e("SpaceVM", "modifyRelation error: ${e.message}", e)
                applyRelationToLatest(previousFollowed, previousRelationStatus)
            } finally {
                followToggleInFlight = false
            }
        }
    }

    fun showFollowGroupDialogForUser(mid: Long) {
        if (mid <= 0L) return
        followGroupTargetMid = mid
        _followGroupDialogVisible.value = true
        loadFollowGroupsForTarget()
    }

    fun dismissFollowGroupDialog() {
        _followGroupDialogVisible.value = false
    }

    fun toggleFollowGroupSelection(tagId: Long) {
        if (tagId == 0L) return
        _followGroupSelectedTagIds.update { selected ->
            if (selected.contains(tagId)) selected - tagId else selected + tagId
        }
    }

    fun saveFollowGroupSelection() {
        if (_isSavingFollowGroups.value || followGroupTargetMid <= 0L) return
        val selected = _followGroupSelectedTagIds.value
        viewModelScope.launch {
            _isSavingFollowGroups.value = true
            ActionRepository
                .overwriteFollowGroupIds(
                    targetMids = setOf(followGroupTargetMid),
                    selectedTagIds = selected
                )
                .onSuccess {
                    dismissFollowGroupDialog()
                }
                .onFailure { e ->
                    com.android.purebilibili.core.util.Logger.e(
                        "SpaceVM",
                        "saveFollowGroupSelection failed: ${e.message}"
                    )
                }
            _isSavingFollowGroups.value = false
        }
    }

    private fun loadFollowGroupsForTarget() {
        val targetMid = followGroupTargetMid
        if (targetMid <= 0L) return
        viewModelScope.launch {
            _isFollowGroupsLoading.value = true
            val tagsResult = ActionRepository.getFollowGroupTags()
            val userGroupResult = ActionRepository.getUserFollowGroupIds(targetMid)

            tagsResult.onSuccess { tags ->
                _followGroupTags.value = tags.filter { it.tagid != 0L }
            }.onFailure {
                _followGroupTags.value = emptyList()
            }

            userGroupResult.onSuccess { groupIds ->
                _followGroupSelectedTagIds.value = groupIds.filterNot { it == 0L }.toSet()
            }.onFailure {
                _followGroupSelectedTagIds.value = emptySet()
            }

            _isFollowGroupsLoading.value = false
        }
    }

    private fun tabIndexToMainTab(index: Int): SpaceMainTab {
        return com.android.purebilibili.feature.space.tabIndexToMainTab(index)
    }

    private fun SpaceUiState.Success.markTabLoading(tab: SpaceMainTab): SpaceUiState.Success {
        return copy(
            tabShellState = tabShellState.withUpdatedTab(tab) {
                it.copy(isLoading = true, error = null)
            }
        )
    }

    private fun SpaceUiState.Success.markTabResult(
        tab: SpaceMainTab,
        error: String? = null,
        hasLoaded: Boolean = true
    ): SpaceUiState.Success {
        return copy(
            tabShellState = tabShellState.withUpdatedTab(tab) {
                it.copy(isLoading = false, error = error, hasLoaded = hasLoaded)
            }
        )
    }

    private fun clearVideoSearchResults() {
        currentKeyword = ""
        refreshVideoSearchResults()
    }

    private fun mergeSpaceBangumiItems(
        existing: List<FollowBangumiItem>,
        incoming: List<FollowBangumiItem>
    ): List<FollowBangumiItem> {
        val seen = LinkedHashSet<Long>()
        val merged = ArrayList<FollowBangumiItem>(existing.size + incoming.size)
        fun addAll(items: List<FollowBangumiItem>) {
            items.forEach { item ->
                val key = item.seasonId.takeIf { it > 0L } ?: item.mediaId
                if (key > 0L && seen.add(key)) {
                    merged += item
                }
            }
        }
        addAll(existing)
        addAll(incoming)
        return merged
    }

    private fun mergeSpaceCheeseItems(
        existing: List<SpaceCheeseItem>,
        incoming: List<SpaceCheeseItem>
    ): List<SpaceCheeseItem> {
        val seen = LinkedHashSet<Long>()
        val merged = ArrayList<SpaceCheeseItem>(existing.size + incoming.size)
        fun addAll(items: List<SpaceCheeseItem>) {
            items.forEach { item ->
                if (item.seasonId > 0L && seen.add(item.seasonId)) {
                    merged += item
                } else if (item.seasonId <= 0L) {
                    merged += item
                }
            }
        }
        addAll(existing)
        addAll(incoming)
        return merged
    }

    private fun refreshVideoSearchResults() {
        if (_uiState.value !is SpaceUiState.Success) return
        val requestGeneration = beginVideoListRequest()
        val requestMid = currentMid
        val identity = currentSpaceAccount
        val requestTid = currentTid
        val requestOrder = currentOrder
        val requestKeyword = currentKeyword
        val requestSpecialType = currentVideoSpecialType
        fun isCurrentRequest(): Boolean = identity == TokenManager.accountIdentity.value &&
            shouldApplySpaceVideoResult(
                requestMid, currentMid, requestGeneration, activeVideoListGeneration,
                requestTid, currentTid, requestOrder, currentOrder, requestKeyword, currentKeyword,
            )

        activeVideoListJob = viewModelScope.launch {
            _uiState.update { state ->
                (state as? SpaceUiState.Success)?.copy(
                    videos = emptyList(),
                    isLoadingMore = true,
                    hasMoreVideos = true,
                    lastVideoPageLoadFailed = false,
                ) ?: state
            }

            try {
                if (!ensureWbiKeysLoaded()) {
                    if (!isCurrentRequest()) return@launch
                    _uiState.update { state ->
                        (state as? SpaceUiState.Success)?.copy(
                            isLoadingMore = false,
                            hasMoreVideos = false,
                            lastVideoPageLoadFailed = true,
                        ) ?: state
                    }
                    return@launch
                }
                val result = fetchInitialSpaceVideos(
                    mid = requestMid,
                    imgKey = cachedImgKey,
                    subKey = cachedSubKey,
                    tid = requestTid,
                    order = requestOrder,
                    keyword = requestKeyword,
                    specialType = requestSpecialType
                )
                if (!isCurrentRequest()) return@launch
                if (result != null) {
                    currentPage = result.resolvedPage
                    val hasMore = resolveNextSpaceVideoPage(
                        order = requestOrder,
                        currentPage = currentPage,
                        totalCount = result.data.page.count,
                        pageSize = pageSize
                    ) != null
                    _uiState.update { state ->
                        (state as? SpaceUiState.Success)?.copy(
                            videos = result.data.list.vlist,
                            totalVideos = result.data.page.count,
                            hasMoreVideos = hasMore,
                            isLoadingMore = false
                        ) ?: state
                    }
                } else {
                    _uiState.update { state ->
                        (state as? SpaceUiState.Success)?.copy(
                            isLoadingMore = false,
                            hasMoreVideos = false,
                            lastVideoPageLoadFailed = true,
                        ) ?: state
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isCurrentRequest()) return@launch
                _uiState.update { state ->
                    (state as? SpaceUiState.Success)?.copy(
                        isLoadingMore = false,
                        hasMoreVideos = false,
                        lastVideoPageLoadFailed = true,
                    ) ?: state
                }
            }
        }
    }


    private companion object {
        const val KEY_SELECTED_MAIN_TAB = "space_selected_main_tab"
    }

}

/** song/upper 接口请求页大小（ApiClient.getSpaceAudioList ps=30）。 */
private const val SPACE_AUDIO_PAGE_SIZE_CONST = 30
