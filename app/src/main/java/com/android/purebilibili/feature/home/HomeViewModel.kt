// 文件路径: feature/home/HomeViewModel.kt
package com.android.purebilibili.feature.home

import com.android.purebilibili.core.plugin.BuiltinPluginIds

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.android.purebilibili.core.cooldown.CooldownStatus
import com.android.purebilibili.core.cooldown.PlaybackCooldownManager
import com.android.purebilibili.core.coroutines.AccountScopedRequests
import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.plugin.sdk.FeedKind
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.plugin.json.JsonPluginManager
import com.android.purebilibili.feature.plugin.AdFilterPlugin
import com.android.purebilibili.plugin.sdk.RecommendationCreatorSignal
import com.android.purebilibili.plugin.sdk.RecommendationFeedbackSignals
import com.android.purebilibili.plugin.sdk.RecommendationMode
import com.android.purebilibili.plugin.sdk.RecommendationRequest
import com.android.purebilibili.plugin.sdk.RecommendationSceneSignals
import com.android.purebilibili.plugin.sdk.RecommendationStrategy
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.TodayWatchDislikedVideoSnapshot
import com.android.purebilibili.core.store.TodayWatchFeedbackStore
import com.android.purebilibili.core.store.TodayWatchProfileStore
import com.android.purebilibili.core.store.withDislikedVideoFeedback
import com.android.purebilibili.core.store.withoutDislikedCreator
import com.android.purebilibili.core.store.withoutDislikedKeyword
import com.android.purebilibili.core.store.withoutDislikedVideo
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.core.util.NetworkUtils
import com.android.purebilibili.data.model.response.LiveRoom
import com.android.purebilibili.data.model.response.RecommendationFeedbackLocalAction
import com.android.purebilibili.data.model.response.RecommendationFeedbackReason
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.data.repository.ActionRepository
import com.android.purebilibili.data.repository.ContentRequestException
import com.android.purebilibili.data.repository.HomeFeedSourceCursors
import com.android.purebilibili.data.repository.HomeStartupFeedKey
import com.android.purebilibili.data.repository.MessageImRepository
import com.android.purebilibili.data.repository.MessageRepository
import com.android.purebilibili.data.repository.VideoRepository
import com.android.purebilibili.data.repository.usesWideMobileRecommendationCovers
import com.android.purebilibili.data.repository.videoPlaybackAccountScope
import com.android.purebilibili.plugin.sdk.EyeProtectionPluginApi
import com.android.purebilibili.feature.plugin.TodayWatchControls
import com.android.purebilibili.feature.plugin.TodayWatchPluginConfig
import com.android.purebilibili.feature.plugin.TodayWatchCandidatePoolMode
import com.android.purebilibili.feature.plugin.TodayWatchPluginMode
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.channels.Channel
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.collections.immutable.toImmutableSet
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppStatusPillAction
import com.android.purebilibili.core.ui.AppStatusPillBus

// 状态类已移至 HomeUiState.kt

internal fun w11HomeStr(@androidx.annotation.StringRes id: Int, fallback: String, vararg args: Any): String {
    val ctx = com.android.purebilibili.core.network.NetworkModule.appContext ?: return fallback
    return if (args.isEmpty()) ctx.getString(id) else ctx.getString(id, *args)
}

private const val HOME_REFRESH_UNDO_TIMEOUT_MS = 5_000L
private const val HOME_STARTUP_VIDEO_PREWARM_TIMEOUT_MS = 5_000L

internal fun isHomeStartupVideoCandidate(video: VideoItem): Boolean =
    video.episodeId <= 0L && video.bvid.startsWith("BV", ignoreCase = true)

/** 本地列表上限，到顶后停止加载。与官方 pegasus.max_card_count 默认值一致。 */
internal const val HOME_FEED_MAX_CARDS = 500

private fun TodayWatchPluginMode.toUiMode(): TodayWatchMode {
    return when (this) {
        TodayWatchPluginMode.RELAX -> TodayWatchMode.RELAX
        TodayWatchPluginMode.LEARN -> TodayWatchMode.LEARN
    }
}

private fun TodayWatchMode.toPluginMode(): TodayWatchPluginMode {
    return when (this) {
        TodayWatchMode.RELAX -> TodayWatchPluginMode.RELAX
        TodayWatchMode.LEARN -> TodayWatchPluginMode.LEARN
    }
}

private fun TodayWatchMode.toRecommendationMode(): RecommendationMode {
    return when (this) {
        TodayWatchMode.RELAX -> RecommendationMode.RELAX
        TodayWatchMode.LEARN -> RecommendationMode.LEARN
    }
}

private data class TodayWatchRuntimeConfig(
    val enabled: Boolean,
    val mode: TodayWatchMode,
    val recommendationStrategy: RecommendationStrategy,
    val candidatePoolMode: TodayWatchCandidatePoolMode,
    val upRankLimit: Int,
    val queueBuildLimit: Int,
    val queuePreviewLimit: Int,
    val historySampleLimit: Int,
    val linkEyeCareSignal: Boolean,
    val showUpRank: Boolean,
    val showReasonHint: Boolean,
    val enableWaterfallAnimation: Boolean,
    val waterfallExponent: Float,
    val collapsed: Boolean
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {
    private val accountRequests = AccountScopedRequests(viewModelScope)
    private var homeFeedActivated = false
    private val _uiState = MutableStateFlow(
        HomeUiState(
            isLoading = true,
            // 初始化所有分类的状态
            categoryStates = HomeCategory.entries.associateWith { CategoryContent() }.toImmutableMap(),
            popularCategoryStates = PopularSubCategory.entries.associateWith { CategoryContent() }.toImmutableMap()
        )
    )
    val uiState = _uiState.filteredHomeContent(scope = viewModelScope)
    private val _pendingMemoryRecovery = MutableStateFlow<HomeFeedMemorySnapshot?>(null)
    internal val pendingMemoryRecovery = _pendingMemoryRecovery.asStateFlow()
    private val _foregroundAutoRefreshDeadlineElapsedMs = MutableStateFlow<Long?>(null)
    internal val foregroundAutoRefreshDeadlineElapsedMs = _foregroundAutoRefreshDeadlineElapsedMs.asStateFlow()
    val currentCategory = homeStateFlow { it.currentCategory }
    val displayedTabIndex = homeStateFlow { it.displayedTabIndex }
    val displayedTabEntry = homeStateFlow { it.displayedTabEntry }
    val popularSubCategory = homeStateFlow { it.popularSubCategory }
    val user = homeStateFlow { it.user }
    val messageUnreadCount = homeStateFlow { it.messageUnreadCount }
    val refreshKey = homeStateFlow { it.refreshKey }
    val refreshMessage = homeStateFlow { it.refreshMessage }
    val refreshMessageHandledKey = homeStateFlow { it.refreshMessageHandledKey }
    val refreshNewItemsCount = homeStateFlow { it.refreshNewItemsCount }
    val refreshNewItemsKey = homeStateFlow { it.refreshNewItemsKey }
    val refreshNewItemsHandledKey = homeStateFlow { it.refreshNewItemsHandledKey }
    val recommendOldContentAnchorBvid = homeStateFlow { it.recommendOldContentAnchorBvid }
    val recommendOldContentStartIndex = homeStateFlow { it.recommendOldContentStartIndex }
    val recommendOldContentRevealKey = homeStateFlow { it.recommendOldContentRevealKey }
    val dissolvingVideos = homeStateFlow { it.dissolvingVideos }
    val followingMids = homeStateFlow { it.followingMids }
    val todayWatchMode = homeStateFlow { it.todayWatchMode }
    val todayWatchPlan = homeStateFlow { it.todayWatchPlan }
    val todayWatchLoading = homeStateFlow { it.todayWatchLoading }
    val todayWatchError = homeStateFlow { it.todayWatchError }
    val todayWatchPluginEnabled = homeStateFlow { it.todayWatchPluginEnabled }
    val todayWatchCollapsed = homeStateFlow { it.todayWatchCollapsed }
    val todayWatchCardConfig = homeStateFlow { it.todayWatchCardConfig }
    val undoAvailable = homeStateFlow { it.undoAvailable }

    private val categoryStateFlows = HomeCategory.entries.associateWith { category ->
        homeStateFlow { it.homeCategoryContent(category) }
    }
    private val popularCategoryStateFlows = PopularSubCategory.entries.associateWith { subCategory ->
        homeStateFlow { it.homeCategoryContent(HomeCategory.POPULAR, subCategory) }
    }

    fun getCategoryState(category: HomeCategory): StateFlow<CategoryContent> = categoryStateFlows.getValue(category)

    fun getPopularCategoryState(subCategory: PopularSubCategory): StateFlow<CategoryContent> =
        popularCategoryStateFlows.getValue(subCategory)

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing = _isRefreshing.asStateFlow()

    private fun <T> homeStateFlow(selector: (HomeUiState) -> T): StateFlow<T> {
        return HomeStateProjection(uiState, selector)
    }

    private var refreshIdx = 0
    private var committedRecommendRefreshIdx = 0
    private var recommendSourceCursors = HomeFeedSourceCursors()
    private var committedRecommendSourceCursors = HomeFeedSourceCursors()
    private var committedRecommendFeedKey: HomeStartupFeedKey? = null
    private var committedFollowPagination: com.android.purebilibili.data.repository.DynamicPaginationState? = null
    private val feedRequests = HomeFeedRequestCoordinator()
    private var startupVideoPrewarmUsed = false
    private var startupVideoPrewarmTarget: Pair<String, Long>? = null
    private var startupVideoPrewarmJob: Job? = null
    private var startupVideoPrewarmHandedOff = false
    private val followFeedSource = HomeFollowFeedSource()
    /** 当前网格列数，由 UI 同步过来，用于请求 column。 */
    private var feedGridColumns: Int = com.android.purebilibili.data.repository.DEFAULT_HOME_FEED_COLUMNS
    private var homeRefreshCount: Int = SettingsManager.getHomeRefreshCountSync(application)
    private var incrementalTimelineRefreshEnabled = false
    @Volatile
    private var showHomeUpAvatarsEnabled = false
    private val avatarBackfillJobs = HashMap<Pair<HomeCategory, PopularSubCategory?>, Job>()
    private val attemptedAvatarMids = java.util.Collections.synchronizedSet(HashSet<Long>())

    // 推荐保留与位置提示独立；动态流仍使用自己的增量刷新配置。
    private var keepRecommendOldContent = true
    private var recommendDedupeConfig =
        com.android.purebilibili.core.store.home.HomeRecommendDedupeConfig()
    private var backgroundAutoRefreshMinutes: Int =
        com.android.purebilibili.core.store.ContentDisplayPreferences.DEFAULT_HOME_BACKGROUND_AUTO_REFRESH_MINUTES
    
    //  [新增] 刷新撤销快照
    private var _undoSnapshot: HomeRefreshUndoSnapshot? = null
    private var undoDismissJob: Job? = null
    private var userInfoRefreshJob: Job? = null
    private var messageUnreadRefreshJob: Job? = null

    // [Feature] Blocked UPs
    private val blockedUpRepository = com.android.purebilibili.data.repository.BlockedUpRepository(application)
    private var blockedMids: Set<Long> = emptySet()
    private val todayWatchHistory = TodayWatchHistorySource()
    private var todayWatchHistorySession: com.android.purebilibili.core.store.TodayWatchSession? = null
    private var expandedCandidateCache: TodayWatchExpandedCandidateCache? = null
    private var todayWatchRebuildJob: Job? = null
    private var todayWatchBuildGeneration: Long = 0L
    private val todayConsumedBvids = mutableSetOf<String>()
    private val todayDislikedBvids = mutableSetOf<String>()
    private val todayDislikedCreatorMids = mutableSetOf<Long>()
    private val todayDislikedKeywords = linkedSetOf<String>()
    private val pendingNotInterestedRefilterBvids = mutableSetOf<String>()
    private var lastHomeFeedNotice: Pair<AccountSessionIdentity, String?>? = null
    private val _feedbackEvents = Channel<HomeFeedbackEvent>(capacity = Channel.BUFFERED)
    val feedbackEvents = _feedbackEvents.receiveAsFlow()
    private var nextNotInterestedUndoTokenId = 0L
    private var latestNotInterestedUndo: HomeNotInterestedUndoRecord? = null
    private var todayWatchPluginObserverJob: Job? = null
    private var observedTodayWatchPlugin: TodayWatchControls? = null
    private var lastObservedTodayWatchConfig: TodayWatchPluginConfig? = null
    private var backgroundCategoryTrimJob: Job? = null
    private var enteredBackgroundAtElapsedMs: Long? = null
    internal var isHomeForegroundRefreshRoute: (() -> Boolean)? = null
    private val backgroundCategoryTrimListener =
        object : com.android.purebilibili.core.lifecycle.BackgroundManager.BackgroundStateListener {
            override fun onEnterBackground() {
                enteredBackgroundAtElapsedMs = android.os.SystemClock.elapsedRealtime()
                _foregroundAutoRefreshDeadlineElapsedMs.value = null
                backgroundCategoryTrimJob?.cancel()
                backgroundCategoryTrimJob = viewModelScope.launch {
                    delay(com.android.purebilibili.core.lifecycle.DEEP_BACKGROUND_TRIM_DELAY_MS)
                    if (!com.android.purebilibili.core.lifecycle.BackgroundManager.isInBackground) return@launch
                    _undoSnapshot = null
                    expandedCandidateCache = null
                    _uiState.update(::trimInactiveHomeCategoryStatesForBackground)
                }
            }

            override fun onEnterForeground() {
                backgroundCategoryTrimJob?.cancel()
                backgroundCategoryTrimJob = null
                val nowElapsedMs = android.os.SystemClock.elapsedRealtime()
                val shouldSchedule = shouldMarkPendingForegroundAutoRefresh(
                    homeFeedActivated = homeFeedActivated,
                    homeRouteActive = isHomeForegroundRefreshRoute?.invoke() == true,
                    enteredBackgroundAtElapsedMs = enteredBackgroundAtElapsedMs,
                    nowElapsedMs = nowElapsedMs,
                    timeoutMs = com.android.purebilibili.core.store.resolveHomeBackgroundAutoRefreshTimeoutMs(
                        backgroundAutoRefreshMinutes
                    ),
                )
                enteredBackgroundAtElapsedMs = null
                if (shouldSchedule) {
                    _foregroundAutoRefreshDeadlineElapsedMs.value =
                        nowElapsedMs + HOME_FOREGROUND_AUTO_REFRESH_WINDOW_MS
                }
            }
        }

    internal suspend fun prewarmFirstVisibleVideo(video: VideoItem) {
        if (startupVideoPrewarmUsed || !accountRequests.isCurrent()) return
        startupVideoPrewarmUsed = true
        startupVideoPrewarmTarget = video.bvid to video.cid
        val job = accountRequests.launch(Dispatchers.IO) {
            try {
                withTimeoutOrNull(HOME_STARTUP_VIDEO_PREWARM_TIMEOUT_MS) {
                    if (PlaybackCooldownManager.getCooldownStatus(video.bvid) !is CooldownStatus.Ready) {
                        return@withTimeoutOrNull
                    }
                    val playbackAccount = videoPlaybackAccountScope()
                    val info = VideoRepository.getVideoInfoOnly(
                        bvid = video.bvid,
                        requestedCid = video.cid,
                    ).getOrNull() ?: return@withTimeoutOrNull
                    val quality = NetworkUtils.getPlayableDefaultQualityId(
                        context = getApplication<Application>(),
                        isLoggedIn = VideoRepository.isPlaybackLoggedIn(),
                        isVip = VideoRepository.isPlaybackVip(),
                    )
                    if (playbackAccount == videoPlaybackAccountScope()) {
                        VideoRepository.getInitialPlayUrlData(info.bvid, info.cid, quality)
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Logger.d("HomeVM", "首页视频预热结束：${error.javaClass.simpleName}")
            }
        }
        startupVideoPrewarmJob = job
        try {
            job.join()
        } finally {
            // 同一个视频交给正式播放请求复用，其余离开首页的情况释放推测请求。
            if (!startupVideoPrewarmHandedOff) job.cancel()
        }
    }

    internal fun onHomeStartupVideoSelected(bvid: String, cid: Long, episodeId: Long) {
        startupVideoPrewarmUsed = true
        startupVideoPrewarmHandedOff = episodeId <= 0L && startupVideoPrewarmTarget == (bvid to cid)
        if (!startupVideoPrewarmHandedOff) startupVideoPrewarmJob?.cancel()
    }

    private suspend fun ensureAccountCurrent(identity: AccountSessionIdentity) {
        currentCoroutineContext().ensureActive()
        if (!accountRequests.isCurrent(identity)) throw CancellationException("Home account changed")
    }

    private fun resetForAccountChange() {
        feedRequests.cancelInitial()
        userInfoRefreshJob = null
        messageUnreadRefreshJob = null
        undoDismissJob = null
        todayWatchRebuildJob = null
        _isRefreshing.value = false
        _undoSnapshot = null
        enteredBackgroundAtElapsedMs = null
        _foregroundAutoRefreshDeadlineElapsedMs.value = null
        refreshIdx = 0
        committedRecommendRefreshIdx = 0
        recommendSourceCursors = HomeFeedSourceCursors()
        committedRecommendSourceCursors = HomeFeedSourceCursors()
        committedRecommendFeedKey = null
        committedFollowPagination = null
        _pendingMemoryRecovery.value = null
        todayWatchHistory.clear()
        expandedCandidateCache = null
        todayWatchBuildGeneration += 1L
        todayConsumedBvids.clear()
        pendingNotInterestedRefilterBvids.clear()
        val loggedOutLiveFallback = TokenManager.sessDataCache.isNullOrEmpty()
        val emptyCategoryStates = HomeCategory.entries.associateWith { CategoryContent() }.toImmutableMap()
        val emptyPopularStates = PopularSubCategory.entries.associateWith { CategoryContent() }.toImmutableMap()
        // Keep navigation and global plugin settings, never the previous account's content.
        _uiState.update { previous ->
            HomeUiState(
                isLoading = true,
                currentCategory = previous.currentCategory,
                displayedTabIndex = previous.displayedTabIndex,
                displayedTabEntry = previous.displayedTabEntry,
                popularSubCategory = previous.popularSubCategory,
                liveSubCategory = if (loggedOutLiveFallback) {
                    LiveSubCategory.POPULAR
                } else previous.liveSubCategory,
                categoryStates = emptyCategoryStates,
                popularCategoryStates = emptyPopularStates,
                todayWatchMode = previous.todayWatchMode,
                todayWatchPluginEnabled = previous.todayWatchPluginEnabled,
                todayWatchCollapsed = previous.todayWatchCollapsed,
                todayWatchCardConfig = previous.todayWatchCardConfig
            )
        }
        refreshUserInfoInBackground()
        loadData()
    }

    init {
        com.android.purebilibili.core.lifecycle.BackgroundManager.addListener(backgroundCategoryTrimListener)
        viewModelScope.launch {
            SettingsManager.getIncrementalTimelineRefresh(getApplication()).collect { enabled ->
                incrementalTimelineRefreshEnabled = enabled
            }
        }
        viewModelScope.launch {
            SettingsManager.getHomeRefreshCount(getApplication()).collect { count ->
                homeRefreshCount = count
            }
        }
        viewModelScope.launch {
            SettingsManager.getHomeUpAvatarsVisible(getApplication()).collect { enabled ->
                val becameEnabled = enabled && !showHomeUpAvatarsEnabled
                showHomeUpAvatarsEnabled = enabled
                if (becameEnabled) {
                    val state = _uiState.value
                    if (state.currentCategory == HomeCategory.POPULAR) {
                        PopularSubCategory.entries.forEach { sub ->
                            if (state.homeCategoryContent(HomeCategory.POPULAR, sub).videos.isNotEmpty()) {
                                scheduleMissingAvatarsBackfill(HomeCategory.POPULAR, sub)
                            }
                        }
                    } else {
                        scheduleMissingAvatarsBackfill(state.currentCategory, state.popularSubCategory)
                    }
                } else if (!enabled) {
                    avatarBackfillJobs.values.forEach { it.cancel() }
                    avatarBackfillJobs.clear()
                }
            }
        }
        viewModelScope.launch {
            SettingsManager.getHomeFeedCardStyle(application)
                .map(::usesWideMobileRecommendationCovers)
                .distinctUntilChanged()
                .drop(1)
                .collect {
                    if (SettingsManager.FeedSource.MOBILE in SettingsManager.getFeedSources(application).first()) {
                        reloadRecommendationCoverSource()
                    }
                }
        }
        viewModelScope.launch {
            com.android.purebilibili.core.store.ContentDisplayPreferences.keepRecommend(getApplication()).collect { keep ->
                keepRecommendOldContent = keep
            }
        }
        viewModelScope.launch {
            com.android.purebilibili.core.store.home.HomeSettingsStore
                .observeRecommendDedupeConfig(getApplication())
                .collect { config ->
                    val badgeChanged = recommendDedupeConfig.showCountBadge != config.showCountBadge ||
                        recommendDedupeConfig.cooldownDays != config.cooldownDays
                    recommendDedupeConfig = config
                    if (badgeChanged) {
                        val currentRecommend = _uiState.value.categoryStates[HomeCategory.RECOMMEND]?.videos
                        if (!currentRecommend.isNullOrEmpty()) {
                            val accountKey = currentRecommendDedupeAccountKey()
                            val decorated = withContext(Dispatchers.Default) {
                                HomeRecommendDedupeStore.decorateExistingVideos(
                                    context = getApplication(),
                                    accountKey = accountKey,
                                    videos = currentRecommend,
                                    config = config,
                                )
                            }
                            updateCategoryState(HomeCategory.RECOMMEND) { oldState ->
                                if (oldState.videos === currentRecommend) {
                                    oldState.copy(videos = decorated.toImmutableList())
                                } else {
                                    oldState
                                }
                            }
                        }
                    }
                }
        }
        viewModelScope.launch {
            com.android.purebilibili.core.store.ContentDisplayPreferences
                .homeBackgroundAutoRefreshMinutes(getApplication())
                .collect { minutes ->
                    backgroundAutoRefreshMinutes = minutes
                    if (minutes <= 0) _foregroundAutoRefreshDeadlineElapsedMs.value = null
                }
        }
        // Monitor blocked list
        viewModelScope.launch {
            blockedUpRepository.getAllBlockedUps().collect { list ->
                blockedMids = list.map { it.mid }.toSet()
            }
        }
        viewModelScope.launch {
            syncTodayWatchFeedbackFromStore()
        }
        viewModelScope.launch {
            PluginManager.awaitPluginReady(BuiltinPluginIds.AD_FILTER)
            //  推荐流过滤插件的「启用态 + 配置」是在注册协程里异步回填的(DataStore)。
            //  若不等待就重过滤, 冷启动的首个请求会在“无规则”状态下被过滤, 表现为
            //  首次展示漏过滤、必须手动刷新一次才生效。
            PluginManager.awaitPluginReady(BuiltinPluginIds.FEED_FILTER)
            reFilterAllContent()
        }
        viewModelScope.launch {
            com.android.purebilibili.feature.plugin.videoTagLookupUpdates.collectLatest {
                // 等待同一波补拉批次落定后一次性重过滤，避免列表多次闪烁重排。
                delay(120L)
                reFilterResolvedTagContent()
            }
        }
        viewModelScope.launch {
            // 其它插件的注册或开关不应取消并重建今日推荐；配置变化由下方专属监听处理。
            PluginManager.pluginsFlow.map {
                PluginManager.getPlugin(TodayWatchControls::class) to
                    PluginManager.isEnabled(BuiltinPluginIds.TODAY_WATCH)
            }.distinctUntilChanged().collect { (plugin, _) ->
                if (plugin !== observedTodayWatchPlugin) {
                    todayWatchPluginObserverJob?.cancel()
                    observedTodayWatchPlugin = plugin
                    lastObservedTodayWatchConfig = plugin?.configState?.value
                    if (plugin != null) {
                        todayWatchPluginObserverJob = viewModelScope.launch {
                            plugin.configState.collect { config ->
                                if (config == lastObservedTodayWatchConfig) return@collect
                                lastObservedTodayWatchConfig = config
                                val runtime = syncTodayWatchPluginState(clearWhenDisabled = true)
                                if (shouldAutoRebuildTodayWatchPlan(
                                        currentCategory = _uiState.value.currentCategory,
                                        isTodayWatchEnabled = runtime.enabled,
                                        isTodayWatchCollapsed = runtime.collapsed
                                    )
                                ) {
                                    rebuildTodayWatchPlan()
                                } else if (runtime.collapsed) {
                                    cancelTodayWatchPlanRebuild()
                                }
                            }
                        }
                    } else {
                        todayWatchPluginObserverJob = null
                    }
                }
                val runtime = syncTodayWatchPluginState(clearWhenDisabled = true)
                if (shouldAutoRebuildTodayWatchPlan(
                        currentCategory = _uiState.value.currentCategory,
                        isTodayWatchEnabled = runtime.enabled,
                        isTodayWatchCollapsed = runtime.collapsed
                    )
                ) {
                    rebuildTodayWatchPlan()
                } else if (runtime.collapsed) {
                    cancelTodayWatchPlanRebuild()
                }
            }
        }
        accountRequests.observe { resetForAccountChange() }
        viewModelScope.launch {
            com.android.purebilibili.feature.message.ForegroundMessageSync.snapshot.collect { snapshot ->
                if (snapshot != null && snapshot.identity == accountRequests.awaitCurrentIdentity()) {
                    applyForegroundMessageUnread(snapshot)
                }
            }
        }
        viewModelScope.launch {
            com.android.purebilibili.core.store.MessageBadgeCleanState.cleanEvents.collect {
                val mid = accountRequests.awaitCurrentIdentity().mid ?: 0L
                if (com.android.purebilibili.core.store.MessageBadgeCleanState.isCleaned(mid)) {
                    _uiState.update { it.copy(messageUnreadCount = 0) }
                }
            }
        }
        viewModelScope.launch {
            MessageRepository.readEvents.collect {
                messageUnreadRefreshJob?.cancel()
                refreshMessageUnreadInBackground(afterCurrentFetch = true)
            }
        }
        refreshUserInfoInBackground()
    }

    // [Feature] Re-filter all content when block list changes
    private fun reFilterAllContent() {
        _uiState.update { oldState ->
            oldState.mapHomeCategoryContent { category, subCategory, content ->
                content.copy(
                    videos = PluginManager.filterFeedItemsBeforeContentProjection(
                        filterHomeFeedbackVideos(content.videos),
                        feedKind = category.toFeedKind(subCategory),
                    ).toImmutableList(),
                    liveRooms = content.liveRooms.toImmutableList(),
                    followedLiveRooms = content.followedLiveRooms.toImmutableList(),
                )
            }
        }
        accountRequests.launch {
            val runtime = syncTodayWatchPluginState(clearWhenDisabled = true)
            if (shouldAutoRebuildTodayWatchPlan(
                    currentCategory = _uiState.value.currentCategory,
                    isTodayWatchEnabled = runtime.enabled,
                    isTodayWatchCollapsed = runtime.collapsed
                )
            ) {
                rebuildTodayWatchPlan()
            }
        }
    }

    private suspend fun reFilterResolvedTagContent() {
        if (!com.android.purebilibili.feature.plugin.hasAnyEnabledVideoTagRules()) return
        val identity = accountRequests.awaitCurrentIdentity()
        val snapshot = _uiState.value
        val videos: List<VideoItem> = buildList {
            snapshot.categoryStates.values.forEach { addAll(it.videos) }
            snapshot.popularCategoryStates.values.forEach { addAll(it.videos) }
        }.distinctBy { it.bvid }
        if (videos.isEmpty()) return
        val visible = withContext(Dispatchers.Default) {
            com.android.purebilibili.feature.plugin.filterVideoTagMatchesFromCache(
                items = videos,
                bvid = { it.bvid },
                asVideoItem = { it },
            )
        }
        if (!accountRequests.isCurrent(identity)) return
        if (visible.size == videos.size) return
        val allowed = visible.mapTo(hashSetOf()) { it.bvid }
        val blocked: Set<String> = videos.asSequence()
            .filter { it.bvid !in allowed }
            .mapTo(hashSetOf()) { it.bvid }
        if (blocked.isEmpty()) return
        _uiState.update { state ->
            if (!accountRequests.isCurrent(identity)) return@update state
            state.mapHomeCategoryContent { _, _, content ->
                val filtered = content.videos.filterNot { it.bvid in blocked }
                if (filtered.size == content.videos.size) {
                    content
                } else {
                    content.copy(videos = filtered.toImmutableList())
                }
            }
        }
        reFilterAllContent()
    }

    private fun resolveTodayWatchRuntimeConfig(
        pluginEnabled: Boolean,
        config: TodayWatchPluginConfig
    ): TodayWatchRuntimeConfig {
        return TodayWatchRuntimeConfig(
            enabled = pluginEnabled,
            mode = config.currentMode.toUiMode(),
            recommendationStrategy = config.recommendationStrategy,
            candidatePoolMode = config.candidatePoolMode,
            upRankLimit = config.upRankLimit,
            queueBuildLimit = config.queueBuildLimit,
            queuePreviewLimit = config.queuePreviewLimit,
            historySampleLimit = config.historySampleLimit,
            linkEyeCareSignal = config.linkEyeCareSignal,
            showUpRank = config.showUpRank,
            showReasonHint = config.showReasonHint,
            enableWaterfallAnimation = config.enableWaterfallAnimation,
            waterfallExponent = config.waterfallExponent,
            collapsed = config.collapsed
        )
    }

    private fun syncTodayWatchPluginState(clearWhenDisabled: Boolean): TodayWatchRuntimeConfig {
        val pluginEnabled = PluginManager.isEnabled(BuiltinPluginIds.TODAY_WATCH)
        val plugin = PluginManager.getPlugin(TodayWatchControls::class)
        val config = plugin?.configState?.value ?: TodayWatchPluginConfig()
        val runtime = resolveTodayWatchRuntimeConfig(pluginEnabled = pluginEnabled, config = config)
        val cardConfig = TodayWatchCardUiConfig(
            showUpRank = runtime.showUpRank,
            showReasonHint = runtime.showReasonHint,
            queuePreviewLimit = runtime.queuePreviewLimit,
            enableWaterfallAnimation = runtime.enableWaterfallAnimation,
            waterfallExponent = runtime.waterfallExponent,
            strategy = runtime.recommendationStrategy,
        )
        if (!runtime.enabled && clearWhenDisabled) {
            cancelTodayWatchPlanRebuild(clearExpandedCache = true)
            todayWatchHistory.clear()
        }
        _uiState.update { currentState ->
            val nextState = currentState.copy(
                todayWatchPluginEnabled = runtime.enabled,
                todayWatchMode = runtime.mode,
                todayWatchCollapsed = runtime.collapsed,
                todayWatchCardConfig = cardConfig,
            )
            if (!runtime.enabled && clearWhenDisabled) {
                nextState.copy(
                    todayWatchPlan = null,
                    todayWatchLoading = false,
                    todayWatchError = null
                )
            } else {
                nextState
            }
        }
        return runtime
    }

    fun switchTodayWatchMode(mode: TodayWatchMode) {
        if (!PluginManager.isEnabled(BuiltinPluginIds.TODAY_WATCH)) return

        val plugin = PluginManager.getPlugin(TodayWatchControls::class)
        plugin?.setCurrentMode(mode.toPluginMode())
        // 同步记录本次主动写入的配置快照，避免 configState 监听回声二次触发并取消正在进行的重建。
        lastObservedTodayWatchConfig = plugin?.configState?.value
        _uiState.update { it.copy(todayWatchMode = mode) }
        rebuildTodayWatchPlan()
    }

    fun switchTodayWatchStrategy(strategy: RecommendationStrategy) {
        if (!PluginManager.isEnabled(BuiltinPluginIds.TODAY_WATCH)) return

        val plugin = PluginManager.getPlugin(TodayWatchControls::class)
        plugin?.setRecommendationStrategy(strategy)
        lastObservedTodayWatchConfig = plugin?.configState?.value
        _uiState.update { current ->
            current.copy(todayWatchCardConfig = current.todayWatchCardConfig.copy(strategy = strategy))
        }
        rebuildTodayWatchPlan()
    }

    fun setTodayWatchCollapsed(collapsed: Boolean) {
        val plugin = PluginManager.getPlugin(TodayWatchControls::class)
        plugin?.setCollapsed(collapsed)
        lastObservedTodayWatchConfig = plugin?.configState?.value

        var changed = false
        _uiState.update { current ->
            changed = current.todayWatchCollapsed != collapsed
            if (!changed) current else current.copy(todayWatchCollapsed = collapsed)
        }
        if (!changed) return

        if (collapsed) {
            cancelTodayWatchPlanRebuild()
        } else {
            accountRequests.launch {
                val runtime = syncTodayWatchPluginState(clearWhenDisabled = true)
                if (shouldAutoRebuildTodayWatchPlan(
                        currentCategory = _uiState.value.currentCategory,
                        isTodayWatchEnabled = runtime.enabled,
                        isTodayWatchCollapsed = runtime.collapsed
                    )
                ) {
                    rebuildTodayWatchPlan()
                }
            }
        }
    }

    fun refreshTodayWatchOnly() {
        val runtime = syncTodayWatchPluginState(clearWhenDisabled = true)
        if (!runtime.enabled) return

        todayConsumedBvids += collectTodayWatchConsumedForManualRefresh(
            plan = _uiState.value.todayWatchPlan,
            previewLimit = _uiState.value.todayWatchCardConfig.queuePreviewLimit
        )
        rebuildTodayWatchPlan(forceReloadHistory = false)
    }

    private fun rebuildTodayWatchPlan(forceReloadHistory: Boolean = false) {
        if (!homeFeedActivated) return
        if (forceReloadHistory) {
            expandedCandidateCache = null
        }
        val generation = ++todayWatchBuildGeneration
        todayWatchRebuildJob?.cancel()
        todayWatchRebuildJob = accountRequests.launch {
            performTodayWatchPlanRebuild(
                forceReloadHistory = forceReloadHistory,
                generation = generation
            )
        }
    }

    private fun cancelTodayWatchPlanRebuild(clearExpandedCache: Boolean = false) {
        todayWatchBuildGeneration += 1L
        todayWatchRebuildJob?.cancel()
        todayWatchRebuildJob = null
        if (clearExpandedCache) expandedCandidateCache = null
    }

    private suspend fun performTodayWatchPlanRebuild(
        forceReloadHistory: Boolean,
        generation: Long
    ) {
        val identity = accountRequests.identity
        ensureAccountCurrent(identity)
        val runtime = syncTodayWatchPluginState(clearWhenDisabled = true)
        if (!runtime.enabled) {
            return
        }
        val session = TodayWatchProfileStore.currentSession() ?: return
        if (todayWatchHistorySession != session) {
            todayWatchHistory.clear()
            todayWatchHistorySession = session
        }
        fun isCurrentBuild() = shouldApplyTodayWatchBuildResult(generation, todayWatchBuildGeneration) &&
            session == TodayWatchProfileStore.currentSession()
        syncTodayWatchFeedbackFromStore()
        ensureAccountCurrent(identity)
        if (!isCurrentBuild()) return

        val recommendVideos = getRecommendCandidates()
        if (recommendVideos.isEmpty()) {
            _uiState.update {
                it.copy(
                    todayWatchPlan = null,
                    todayWatchLoading = false,
                    todayWatchError = null
                )
            }
            return
        }

        _uiState.update { it.copy(todayWatchLoading = true, todayWatchError = null) }

        val history = todayWatchHistory.load(
            forceReload = forceReloadHistory,
            sampleLimit = runtime.historySampleLimit,
            ensureCurrent = {
                ensureAccountCurrent(identity)
                if (!isCurrentBuild()) throw CancellationException("Today Watch session ended")
            },
        )
        val historySample = history.videos
        ensureAccountCurrent(identity)
        if (!isCurrentBuild()) return
        val creatorSignals = withContext(Dispatchers.IO) {
            TodayWatchProfileStore.getCreatorSignals(
                context = getApplication(),
                limit = runtime.historySampleLimit / 4,
            )
        }.map {
            RecommendationCreatorSignal(
                mid = it.mid,
                name = it.name,
                score = it.score,
                watchCount = it.watchCount
            )
        }
        ensureAccountCurrent(identity)
        if (!isCurrentBuild()) return
        val eyeCareNightActive = runtime.linkEyeCareSignal &&
            PluginManager.getPlugin(EyeProtectionPluginApi::class)?.isNightModeActive?.value == true

        val recommendationPlugin = PluginManager.getEnabledRecommendationPlugins().firstOrNull()
        if (recommendationPlugin == null) {
            _uiState.update {
                it.copy(
                    todayWatchPlan = null,
                    todayWatchLoading = false,
                    todayWatchError = w11HomeStr(R.string.w11_today_watch_plugin_unavail, "今日推荐插件不可用")
                )
            }
            return
        }

        val recommendationRequest = RecommendationRequest(
            historyVideos = historySample,
            candidateVideos = recommendVideos,
            mode = runtime.mode.toRecommendationMode(),
            strategy = runtime.recommendationStrategy,
            sceneSignals = RecommendationSceneSignals(
                eyeCareNightActive = eyeCareNightActive,
                nowEpochSec = System.currentTimeMillis() / 1000L
            ),
            groupLimit = runtime.upRankLimit,
            queueLimit = runtime.queueBuildLimit,
            creatorSignals = creatorSignals,
            feedbackSignals = RecommendationFeedbackSignals(
                consumedBvids = todayConsumedBvids.toSet(),
                dislikedBvids = todayDislikedBvids.toSet(),
                dislikedCreatorMids = todayDislikedCreatorMids.toSet(),
                dislikedKeywords = todayDislikedKeywords.toSet()
            )
        )

        suspend fun buildResult(candidates: List<VideoItem>): TodayWatchPlan =
            buildTodayWatchRecommendation(
                plugin = recommendationPlugin,
                request = recommendationRequest.copy(candidateVideos = candidates),
            )

        val localResult = buildResult(recommendVideos)
        ensureAccountCurrent(identity)
        if (!isCurrentBuild()) return

        _uiState.update {
            it.copy(
                todayWatchPlan = localResult,
                todayWatchMode = runtime.mode,
                todayWatchLoading = false,
                todayWatchError = null
            )
        }

        if (runtime.candidatePoolMode != TodayWatchCandidatePoolMode.EXPANDED) return

        val baseSignature = buildTodayWatchCandidateSignature(recommendVideos)
        val nowMillis = System.currentTimeMillis()
        val cached = expandedCandidateCache
        if (canReuseTodayWatchExpandedCache(cached, baseSignature, nowMillis)) {
            val currentCandidates = filterTodayWatchExpandedCandidates(cached?.candidates.orEmpty())
            ensureAccountCurrent(identity)
            val mergedCandidates = mergeTodayWatchCandidates(recommendVideos, currentCandidates)
            if (mergedCandidates.size > recommendVideos.size &&
                isCurrentBuild()
            ) {
                val expandedPlan = buildResult(mergedCandidates)
                ensureAccountCurrent(identity)
                if (!isCurrentBuild()) return
                _uiState.update {
                    it.copy(
                        todayWatchPlan = expandedPlan,
                        todayWatchError = null
                    )
                }
            }
            return
        }

        val expandedResult = VideoRepository.getHomeVideos(refreshIdx + 1)
        ensureAccountCurrent(identity)
        if (!isCurrentBuild()) return

        expandedResult.onSuccess { rawCandidates ->
            val expandedCandidates = filterTodayWatchExpandedCandidates(rawCandidates)
            ensureAccountCurrent(identity)
            if (!isCurrentBuild()) return
            expandedCandidateCache = TodayWatchExpandedCandidateCache(
                baseSignature = baseSignature,
                candidates = rawCandidates,
                loadedAtMillis = System.currentTimeMillis()
            )
            val mergedCandidates = mergeTodayWatchCandidates(recommendVideos, expandedCandidates)
            if (mergedCandidates.size > recommendVideos.size &&
                isCurrentBuild()
            ) {
                val expandedPlan = buildResult(mergedCandidates)
                ensureAccountCurrent(identity)
                if (!isCurrentBuild()) return
                _uiState.update {
                    it.copy(
                        todayWatchPlan = expandedPlan,
                        todayWatchError = null
                    )
                }
            }
        }.onFailure { error ->
            if (error is CancellationException) throw error
            if (isCurrentBuild()) {
                _uiState.update {
                    it.copy(todayWatchError = w11HomeStr(R.string.w11_today_watch_expand_fallback, "扩充候选失败，已使用本地候选"))
                }
            }
        }
    }

    private suspend fun filterTodayWatchExpandedCandidates(videos: List<VideoItem>): List<VideoItem> {
        val validVideos = videos.filter {
            it.bvid.isNotBlank() && it.title.isNotBlank() && it.contentType !in setOf("bangumi", "picture")
        }
        val blockedFiltered = validVideos
        val feedbackFiltered = filterHomeFeedbackVideos(blockedFiltered)
        val builtinFiltered = PluginManager.filterFeedItemsBeforeContentProjection(
            feedbackFiltered,
            feedKind = FeedKind.HOME_RECOMMEND
        )
        return com.android.purebilibili.feature.plugin.filterVideoTagMatchesCachedAndPrefetch(
            com.android.purebilibili.core.plugin.json.JsonPluginManager.filterVideos(builtinFiltered)
                .distinctBy { it.bvid },
            bvid = { it.bvid },
            asVideoItem = { it },
        )
    }

    private fun getRecommendCandidates(): List<VideoItem> {
        val state = _uiState.value
        val recommendVideos = state.categoryStates[HomeCategory.RECOMMEND]?.videos.orEmpty()
        return (if (recommendVideos.isNotEmpty()) {
            recommendVideos
        } else if (state.currentCategory == HomeCategory.RECOMMEND) {
            state.videos
        } else {
            emptyList()
        }).filter { it.contentType !in setOf("bangumi", "picture") }
    }

    // 分类选择同步发布，加载任务只消费入口捕获的分类身份。
    fun switchCategory(category: HomeCategory) {
        val targetEntry = HomeTopTabEntry.Category(category)
        val loggedOutLivePopular = category == HomeCategory.LIVE && TokenManager.sessDataCache.isNullOrEmpty()
        var didSwitchCategory = false
        var popularSubToLoad = PopularSubCategory.COMPREHENSIVE
        _uiState.update { current ->
            popularSubToLoad = current.popularSubCategory
            if (current.currentCategory == category) {
                didSwitchCategory = false
                if (current.displayedTabEntry != targetEntry) {
                    current.copy(displayedTabEntry = targetEntry)
                } else {
                    current
                }
            } else {
                didSwitchCategory = true
                val liveSubCategory = if (loggedOutLivePopular) LiveSubCategory.POPULAR else current.liveSubCategory
                current.selectHomeCategory(category).copy(liveSubCategory = liveSubCategory)
            }
        }
        if (!didSwitchCategory) return
        com.android.purebilibili.core.util.CardPositionManager.isSwitchingCategory = true
        startCategoryLoad(category, popularSubToLoad)
        if (category == HomeCategory.POPULAR) {
            PopularSubCategory.entries.forEach { sub ->
                scheduleMissingAvatarsBackfill(HomeCategory.POPULAR, sub)
            }
        } else {
            scheduleMissingAvatarsBackfill(category, popularSubToLoad)
        }
    }

    /** 只在内存终止通知采样；分页标记始终对应已发布的列表。 */
    internal fun captureMemorySnapshot(
        category: HomeCategory,
        subCategory: PopularSubCategory,
        anchor: HomeFeedScrollAnchor?,
        headerOffsetDp: Float,
        tabsCollapsed: Boolean,
    ): HomeFeedMemorySnapshot? {
        if (!supportsHomeFeedMemoryRecovery(category) || !accountRequests.isCurrent()) return null
        val content = _uiState.value.homeCategoryContent(category, subCategory)
        if (content.videos.isEmpty()) return null
        val follow = committedFollowPagination.takeIf { category == HomeCategory.FOLLOW }
        if (category == HomeCategory.FOLLOW && follow == null) return null
        return HomeFeedMemorySnapshot(
            id = java.util.UUID.randomUUID().toString(),
            category = category.name,
            popularSubCategory = subCategory.name,
            videos = content.videos,
            pageIndex = content.pageIndex,
            hasMore = content.hasMore,
            recommendRequestIndex = committedRecommendRefreshIdx,
            followOffset = follow?.offset,
            followBaseline = follow?.updateBaseline,
            anchor = anchor,
            headerOffsetDp = headerOffsetDp,
            tabsCollapsed = tabsCollapsed,
            recommendationFeedKey = committedRecommendFeedKey.takeIf { category == HomeCategory.RECOMMEND },
            recommendSourceCursors = committedRecommendSourceCursors.toStorageMap().takeIf { category == HomeCategory.RECOMMEND }.orEmpty(),
        )
    }

    internal suspend fun restoreActivityFeed(saved: HomeActivityFeedSnapshot) {
        // 配置变化保留下来的 ViewModel 已经有原列表和刷新状态。
        if (homeFeedActivated) return
        restoreMemorySnapshot(saved.feed, expectedIdentity = saved.identity)
    }

    internal suspend fun restoreMemorySnapshot(
        snapshot: HomeFeedMemorySnapshot,
        expectedIdentity: AccountSessionIdentity? = null,
    ) {
        val category = HomeCategory.entries.firstOrNull { it.name == snapshot.category } ?: return
        val subCategory = PopularSubCategory.entries.firstOrNull { it.name == snapshot.popularSubCategory } ?: return
        if (!supportsHomeFeedMemoryRecovery(category) || snapshot.videos.isEmpty()) return
        if (category == HomeCategory.FOLLOW && snapshot.followOffset == null) return
        val recoveryAccountMid = TokenManager.midCache ?: 0L
        val identity = accountRequests.awaitCurrentIdentity()
        if (expectedIdentity != null) {
            if (identity != expectedIdentity) return
        } else if ((identity.mid ?: 0L) != recoveryAccountMid) return
        if (category == HomeCategory.RECOMMEND && snapshot.recommendationFeedKey !=
            withContext(Dispatchers.IO) { VideoRepository.currentHomeStartupFeedKey() }
        ) return
        feedRequests.cancelAndJoinForMemoryRecovery()
        if (!accountRequests.isCurrent(identity)) return
        var blocked: Set<Long>
        var videos: kotlinx.collections.immutable.ImmutableList<VideoItem>
        do {
            blocked = blockedMids
            videos = withContext(Dispatchers.Default) {
                PluginManager.filterFeedItemsBeforeContentProjection(
                    filterHomeFeedbackVideos(snapshot.videos),
                    feedKind = category.toFeedKind(subCategory),
                ).toImmutableList()
            }
            if (!accountRequests.isCurrent(identity)) return
        } while (blockedMids !== blocked)
        if (category == HomeCategory.RECOMMEND && snapshot.recommendationFeedKey !=
            withContext(Dispatchers.IO) { VideoRepository.currentHomeStartupFeedKey() }
        ) return
        if (!accountRequests.isCurrent(identity)) return
        if (category == HomeCategory.FOLLOW) {
            com.android.purebilibili.data.repository.DynamicRepository.syncPaginationAfterRefresh(
                scope = com.android.purebilibili.data.repository.DynamicFeedScope.HOME_FOLLOW,
                type = "video",
                offset = requireNotNull(snapshot.followOffset),
                updateBaseline = snapshot.followBaseline.orEmpty(),
                hasMore = snapshot.hasMore,
            )
            committedFollowPagination = com.android.purebilibili.data.repository.DynamicRepository.snapshotPagination(
                com.android.purebilibili.data.repository.DynamicFeedScope.HOME_FOLLOW, "video",
            )
        }
        refreshIdx = snapshot.recommendRequestIndex
        committedRecommendRefreshIdx = snapshot.recommendRequestIndex
        if (category == HomeCategory.RECOMMEND) {
            val restoredCursors = HomeFeedSourceCursors.fromStorageMap(snapshot.recommendSourceCursors)
            recommendSourceCursors = restoredCursors
            committedRecommendSourceCursors = restoredCursors
            committedRecommendFeedKey = snapshot.recommendationFeedKey
        }
        val content = CategoryContent(videos = videos, pageIndex = snapshot.pageIndex, hasMore = snapshot.hasMore)
        _uiState.update { current ->
            val updated = if (category == HomeCategory.POPULAR) {
                current.updateHomePopularContent(subCategory) { content }
            } else current.updateHomeCategoryContent(category) { content }
            updated.copy(popularSubCategory = subCategory).selectHomeCategory(category).copy(
                refreshNewItemsCount = null,
                recommendOldContentAnchorBvid = null,
                recommendOldContentStartIndex = null,
            )
        }
        _pendingMemoryRecovery.value = snapshot.copy(videos = emptyList())
        if (videos.isEmpty()) startCategoryLoad(category, subCategory, force = true)
    }

    internal fun consumeMemoryRecovery(id: String) {
        _pendingMemoryRecovery.update { if (it?.id == id) null else it }
    }

    //  [新增] 更新显示的标签页索引（用于特殊分类，不改变内容只更新标签高亮）
    fun updateDisplayedTabIndex(index: Int) {
        val normalized = index.coerceAtLeast(0)
        _uiState.update { it.copy(displayedTabIndex = normalized) }
    }

    fun updateDisplayedTab(index: Int, entry: HomeTopTabEntry) {
        val normalized = index.coerceAtLeast(0)
        _uiState.update {
            it.copy(
                displayedTabIndex = normalized,
                displayedTabEntry = entry,
            )
        }
    }
    
    //  [新增] 开始消散动画（触发 UI 播放粒子动画）
    fun startVideoDissolve(bvid: String) {
        _uiState.update {
            it.copy(dissolvingVideos = (it.dissolvingVideos + bvid).toImmutableSet())
        }
    }
    
    //  [新增] 完成消散动画（从列表移除并记录到已过滤集合）
    fun completeVideoDissolve(bvid: String) {
        val currentCategory = _uiState.value.currentCategory
        val shouldRefilterAfterRemove = pendingNotInterestedRefilterBvids.remove(bvid)
        
        // Update category state & global dissolving set atomically
        _uiState.update { current ->
            current.updateHomeCategoryContent(currentCategory) { oldState ->
                oldState.copy(
                    videos = oldState.videos.filterNot { it.bvid == bvid }.toImmutableList()
                )
            }.copy(
                dissolvingVideos = (current.dissolvingVideos - bvid).toImmutableSet()
            )
        }
        if (shouldRefilterAfterRemove) {
            reFilterAllContent()
        }
        if (currentCategory == HomeCategory.RECOMMEND) {
            accountRequests.launch {
                val runtime = syncTodayWatchPluginState(clearWhenDisabled = true)
                if (shouldAutoRebuildTodayWatchPlan(
                        currentCategory = currentCategory,
                        isTodayWatchEnabled = runtime.enabled,
                        isTodayWatchCollapsed = runtime.collapsed
                    )
                ) {
                    rebuildTodayWatchPlan()
                }
            }
        }
    }

    fun markTodayWatchVideoOpened(video: VideoItem) {
        val bvid = video.bvid.takeIf { it.isNotBlank() } ?: return
        todayConsumedBvids += bvid

        var shouldRebuild = false
        _uiState.update { currentState ->
            val currentPlan = currentState.todayWatchPlan
            if (currentPlan == null) {
                shouldRebuild = false
                currentState
            } else {
                val consumeUpdate = consumeVideoFromTodayWatchPlan(
                    plan = currentPlan,
                    consumedBvid = bvid,
                    queuePreviewLimit = currentState.todayWatchCardConfig.queuePreviewLimit
                )
                shouldRebuild = consumeUpdate.consumedApplied &&
                    consumeUpdate.shouldRefill &&
                    currentState.currentCategory == HomeCategory.RECOMMEND
                if (consumeUpdate.consumedApplied) {
                    currentState.copy(todayWatchPlan = consumeUpdate.updatedPlan)
                } else {
                    currentState
                }
            }
        }
        if (shouldRebuild) {
            rebuildTodayWatchPlan()
        }
    }

    fun dismissTodayWatchVideo(video: VideoItem, blockCreator: Boolean = false) {
        val bvid = video.bvid.takeIf { it.isNotBlank() } ?: return
        val creatorMid = video.owner.mid
        todayConsumedBvids += bvid
        todayDislikedBvids += bvid
        if (blockCreator && creatorMid > 0L) {
            todayDislikedCreatorMids += creatorMid
        }

        var shouldRebuild = false
        _uiState.update { currentState ->
            val currentPlan = currentState.todayWatchPlan
            if (currentPlan == null) {
                shouldRebuild = false
                currentState
            } else if (blockCreator && creatorMid > 0L) {
                val filteredQueue = currentPlan.videoQueue.filterNot {
                    it.bvid == bvid || it.owner.mid == creatorMid
                }
                val filteredRanks = currentPlan.upRanks.filterNot { it.mid == creatorMid }
                val remainingBvids = filteredQueue.mapTo(hashSetOf()) { it.bvid }
                val updatedPlan = currentPlan.copy(
                    upRanks = filteredRanks.toImmutableList(),
                    videoQueue = filteredQueue.toImmutableList(),
                    explanationByBvid = currentPlan.explanationByBvid.filterKeys { it in remainingBvids }.toImmutableMap(),
                    scoreByBvid = currentPlan.scoreByBvid.filterKeys { it in remainingBvids }.toImmutableMap(),
                    confidenceByBvid = currentPlan.confidenceByBvid.filterKeys { it in remainingBvids }.toImmutableMap(),
                )
                shouldRebuild = filteredQueue.size < currentState.todayWatchCardConfig.queuePreviewLimit &&
                    currentState.currentCategory == HomeCategory.RECOMMEND
                currentState.copy(todayWatchPlan = updatedPlan)
            } else {
                val consumeUpdate = consumeVideoFromTodayWatchPlan(
                    plan = currentPlan,
                    consumedBvid = bvid,
                    queuePreviewLimit = currentState.todayWatchCardConfig.queuePreviewLimit,
                )
                shouldRebuild = consumeUpdate.consumedApplied &&
                    consumeUpdate.shouldRefill &&
                    currentState.currentCategory == HomeCategory.RECOMMEND
                if (consumeUpdate.consumedApplied) {
                    currentState.copy(todayWatchPlan = consumeUpdate.updatedPlan)
                } else {
                    currentState
                }
            }
        }

        val dislikedAtMillis = System.currentTimeMillis()
        val appContext = getApplication<Application>()
        if (blockCreator && creatorMid > 0L) {
            val creatorLabel = video.owner.name.ifBlank { w11HomeStr(R.string.w11_that_creator, "该 UP 主") }
            AppStatusPillBus.showOrToast(
                context = appContext,
                message = w11HomeStr(R.string.w11_today_watch_reduced_creator_fmt, "已减少「$creatorLabel」的今日推荐", creatorLabel),
                action = AppStatusPillAction("撤销") {
                    undoTodayWatchDislikedCreator(creatorMid)
                },
                replaceKey = "today_watch_dislike_creator_$creatorMid",
            )
        }
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val updated = TodayWatchFeedbackStore.getSnapshot(appContext).withDislikedVideoFeedback(
                    video = TodayWatchDislikedVideoSnapshot(
                        bvid = video.bvid,
                        title = video.title,
                        creatorName = video.owner.name,
                        creatorMid = video.owner.mid,
                        dislikedAtMillis = dislikedAtMillis,
                    ),
                    keywords = emptySet(),
                    includeCreatorSignal = blockCreator && creatorMid > 0L,
                )
                TodayWatchFeedbackStore.saveSnapshot(appContext, updated)
            }
        }
        if (shouldRebuild) {
            rebuildTodayWatchPlan()
        }
    }

    fun undoTodayWatchDislikedCreator(creatorMid: Long) {
        if (creatorMid <= 0L) return
        todayDislikedCreatorMids.remove(creatorMid)
        val appContext = getApplication<Application>()
        AppStatusPillBus.showOrToast(
            context = appContext,
            message = "已恢复推荐",
            replaceKey = "today_watch_dislike_creator_$creatorMid",
        )
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val updated = TodayWatchFeedbackStore.getSnapshot(appContext)
                    .withoutDislikedCreator(creatorMid)
                TodayWatchFeedbackStore.saveSnapshot(appContext, updated)
            }
            rebuildTodayWatchPlan(forceReloadHistory = false)
        }
    }

    fun undoTodayWatchDislikedVideo(bvid: String) {
        val normalized = bvid.trim()
        if (normalized.isBlank()) return
        todayDislikedBvids.remove(normalized)
        todayConsumedBvids.remove(normalized)
        val appContext = getApplication<Application>()
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val updated = TodayWatchFeedbackStore.getSnapshot(appContext)
                    .withoutDislikedVideo(normalized)
                TodayWatchFeedbackStore.saveSnapshot(appContext, updated)
            }
            rebuildTodayWatchPlan(forceReloadHistory = false)
        }
    }

    fun undoTodayWatchDislikedKeyword(keyword: String) {
        val normalized = keyword.trim().lowercase()
        if (normalized.isBlank()) return
        todayDislikedKeywords.remove(normalized)
        val appContext = getApplication<Application>()
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val updated = TodayWatchFeedbackStore.getSnapshot(appContext)
                    .withoutDislikedKeyword(normalized)
                TodayWatchFeedbackStore.saveSnapshot(appContext, updated)
            }
            rebuildTodayWatchPlan(forceReloadHistory = false)
        }
    }

    fun clearTodayWatchNegativeFeedback() {
        todayDislikedBvids.clear()
        todayDislikedCreatorMids.clear()
        todayDislikedKeywords.clear()
        val appContext = getApplication<Application>()
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                TodayWatchFeedbackStore.clear(appContext)
            }
            rebuildTodayWatchPlan(forceReloadHistory = false)
        }
    }
    
    
    fun switchPopularSubCategory(subCategory: PopularSubCategory) {
        var shouldLoad = false
        var changed = false
        _uiState.update { current ->
            changed = current.popularSubCategory != subCategory
            shouldLoad = changed && current.currentCategory == HomeCategory.POPULAR
            if (!changed) current else current.selectHomePopularSubCategory(subCategory)
        }
        if (shouldLoad) {
            startCategoryLoad(HomeCategory.POPULAR, subCategory)
        }
        scheduleMissingAvatarsBackfill(HomeCategory.POPULAR, subCategory)
    }
    
    //  [新增] 添加到稍后再看
    private val _watchLaterAddedEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val watchLaterAddedEvents = _watchLaterAddedEvents.asSharedFlow()

    fun addToWatchLater(bvid: String, aid: Long) {
        accountRequests.launch {
            val identity = accountRequests.identity
            val result = com.android.purebilibili.data.repository.ActionRepository.toggleWatchLater(aid, true)
            ensureAccountCurrent(identity)
            result.onSuccess {
                _watchLaterAddedEvents.tryEmit(Unit)
            }.onFailure { e ->
                AppStatusPillBus.showOrToast(getApplication(), e.message ?: w11HomeStr(R.string.w11_add_failed, "添加失败"))
            }
        }
    }

    fun markNotInterested(
        video: VideoItem,
        reason: RecommendationFeedbackReason,
        dissolveAnimationEnabled: Boolean = true
    ) {
        accountRequests.launch {
            val identity = accountRequests.identity
            val currentCategory = _uiState.value.currentCategory
            val currentVideos = _uiState.value.categoryStates[currentCategory]?.videos.orEmpty()
            val originalIndex = currentVideos.indexOfFirst { it.bvid == video.bvid }
                .takeIf { it >= 0 } ?: 0
            val action = resolveHomeNotInterestedAction(video, reason)
            val normalizedBvid = video.bvid.trim()
            val addedBvid = normalizedBvid.isNotBlank() && normalizedBvid !in todayDislikedBvids
            val addedCreatorMid = action.shouldBlockCreator && action.creatorMid !in blockedMids
            val addedKeywords = action.keywords
                .map { it.trim().lowercase() }
                .filter { it.isNotBlank() && it !in todayDislikedKeywords }
                .toSet()
            val undoTokenId = ++nextNotInterestedUndoTokenId
            latestNotInterestedUndo = HomeNotInterestedUndoRecord(
                tokenId = undoTokenId,
                accountKey = identity.toString(),
                category = currentCategory,
                video = video,
                originalIndex = originalIndex,
                action = action,
                addedBvid = addedBvid,
                addedCreatorMid = addedCreatorMid,
                addedKeywords = addedKeywords,
            )

            recordTodayWatchNegativeFeedback(video, action)
            if (action.shouldBlockCreator) {
                blockedUpRepository.blockUp(
                    mid = action.creatorMid,
                    name = action.creatorName,
                    face = action.creatorFace
                )
                ensureAccountCurrent(identity)
                blockedMids = blockedMids + action.creatorMid
            }
            if (action.shouldBlockCreator || action.keywords.isNotEmpty()) {
                pendingNotInterestedRefilterBvids += video.bvid
            }

            val transition = resolveHomeNotInterestedVisualTransition(
                isFeedbackRecorded = true,
                isDissolveAnimationAvailable = dissolveAnimationEnabled
            )
            if (transition.shouldStartDissolve) {
                startVideoDissolve(video.bvid)
            } else if (transition.shouldRemoveImmediately) {
                completeVideoDissolve(video.bvid)
            }

            if (action.shouldSyncCreatorToBilibiliBlockedList) {
                accountRequests.launch {
                    val identity = accountRequests.identity
                    val writeResult = blockedUpRepository.blockUpWithBilibiliSync(
                        mid = action.creatorMid,
                        name = action.creatorName,
                        face = action.creatorFace
                    )
                    ensureAccountCurrent(identity)
                    Logger.d("HomeVM", writeResult.message)
                }
            }

            val metadata = video.recommendationFeedback
            val supportsServerSync = metadata?.supportsServerSync == true && (reason.id ?: 0L) > 0L
            if (supportsServerSync) {
                accountRequests.launch {
                    val identity = accountRequests.identity
                    val result = ActionRepository.submitRecommendationFeedback(metadata, reason)
                    ensureAccountCurrent(identity)
                    result.onSuccess {
                        _feedbackEvents.send(
                            HomeFeedbackEvent(
                                message = reason.toast.ifBlank { w11HomeStr(R.string.w11_feedback_submitted, "已提交推荐反馈") },
                                undoTokenId = undoTokenId,
                            )
                        )
                    }.onFailure { error ->
                        val failureDetail = (error as? ContentRequestException)?.message
                        val message = w11HomeStr(R.string.w11_feedback_local_server_fail, "已在本地生效，服务器同步失败")
                        _feedbackEvents.send(
                            HomeFeedbackEvent(
                                message = if (failureDetail.isNullOrBlank()) message else "$message：$failureDetail",
                                undoTokenId = undoTokenId,
                            )
                        )
                    }
                }
            } else {
                _feedbackEvents.send(
                    HomeFeedbackEvent(
                        message = w11HomeStr(R.string.w11_feedback_local_blocked_unsynced, "已在本地屏蔽所选内容，未同步推荐偏好"),
                        undoTokenId = undoTokenId,
                    )
                )
            }
            Logger.d("HomeVM", "已记录不感兴趣: ${video.bvid}, reason=${reason.name}")
        }
    }

    fun undoNotInterested(tokenId: Long) {
        val currentIdentityKey = accountRequests.identity.toString()
        val record = latestNotInterestedUndo
            ?.takeIf { it.tokenId == tokenId && it.accountKey == currentIdentityKey }
            ?: return
        latestNotInterestedUndo = null
        val bvid = record.video.bvid.trim()
        pendingNotInterestedRefilterBvids.remove(record.video.bvid)
        if (record.addedBvid && bvid.isNotBlank()) {
            todayDislikedBvids.remove(bvid)
        }
        if (record.addedCreatorMid && record.action.creatorMid > 0L) {
            todayDislikedCreatorMids.remove(record.action.creatorMid)
            blockedMids = blockedMids - record.action.creatorMid
        }
        if (record.addedKeywords.isNotEmpty()) {
            todayDislikedKeywords.removeAll(record.addedKeywords)
        }

        _uiState.update { current ->
            current.updateHomeCategoryContent(record.category) { oldState ->
                oldState.copy(
                    videos = restoreVideoAfterNotInterestedUndo(
                        videos = oldState.videos,
                        video = record.video,
                        originalIndex = record.originalIndex,
                    ).toImmutableList()
                )
            }.copy(
                dissolvingVideos = (current.dissolvingVideos - record.video.bvid).toImmutableSet()
            )
        }

        accountRequests.launch {
            val identity = accountRequests.identity
            val appContext = getApplication<Application>()
            withContext(Dispatchers.IO) {
                var snapshot = TodayWatchFeedbackStore.getSnapshot(appContext)
                if (record.addedBvid && bvid.isNotBlank()) {
                    snapshot = snapshot.withoutDislikedVideo(bvid)
                }
                if (record.addedCreatorMid && record.action.creatorMid > 0L) {
                    snapshot = snapshot.withoutDislikedCreator(record.action.creatorMid)
                }
                record.addedKeywords.forEach { keyword ->
                    snapshot = snapshot.withoutDislikedKeyword(keyword)
                }
                TodayWatchFeedbackStore.saveSnapshot(appContext, snapshot)
            }
            if (record.addedCreatorMid && record.action.creatorMid > 0L) {
                if (record.action.shouldSyncCreatorToBilibiliBlockedList) {
                    blockedUpRepository.unblockUpWithBilibiliSync(record.action.creatorMid)
                } else {
                    blockedUpRepository.unblockUp(record.action.creatorMid)
                }
                ensureAccountCurrent(identity)
            }
            val message = if (record.addedCreatorMid) {
                "已撤销，已取消屏蔽该 UP 主"
            } else {
                "已撤销不感兴趣"
            }
            _feedbackEvents.send(HomeFeedbackEvent(message = message))
        }
    }

    fun blockCreatorLocally(video: VideoItem) {
        val action = resolveHomeNotInterestedAction(
            video = video,
            reason = RecommendationFeedbackReason(
                name = w11HomeStr(R.string.w11_block_up_title, "屏蔽 UP 主"),
                localAction = RecommendationFeedbackLocalAction.CREATOR
            )
        )
        if (!action.shouldBlockCreator) {
            AppStatusPillBus.showOrToast(getApplication(), w11HomeStr(R.string.w11_cannot_get_up_info, "无法获取 UP 主信息"))
            return
        }
        accountRequests.launch {
            val identity = accountRequests.identity
            blockedUpRepository.blockUp(
                mid = action.creatorMid,
                name = action.creatorName,
                face = action.creatorFace
            )
            ensureAccountCurrent(identity)
            blockedMids = blockedMids + action.creatorMid
            reFilterAllContent()
            AppStatusPillBus.showOrToast(getApplication(), w11HomeStr(R.string.rec_block_local_only_done, "已仅本地屏蔽该 UP 主"))
        }
    }

    fun blockCreator(video: VideoItem) {
        val action = resolveHomeNotInterestedAction(
            video = video,
            reason = RecommendationFeedbackReason(
                name = w11HomeStr(R.string.w11_block_up_title, "屏蔽 UP 主"),
                localAction = RecommendationFeedbackLocalAction.CREATOR
            )
        )
        if (!action.shouldBlockCreator) {
            AppStatusPillBus.showOrToast(getApplication(), w11HomeStr(R.string.w11_cannot_get_up_info, "无法获取 UP 主信息"))
            return
        }
        accountRequests.launch {
            val identity = accountRequests.identity
            val writeResult = blockedUpRepository.blockUpWithBilibiliSync(
                mid = action.creatorMid,
                name = action.creatorName,
                face = action.creatorFace
            )
            ensureAccountCurrent(identity)
            blockedMids = blockedMids + action.creatorMid
            reFilterAllContent()
            AppStatusPillBus.showOrToast(getApplication(), writeResult.message)
        }
    }

    private fun recordTodayWatchNegativeFeedback(
        video: VideoItem,
        action: HomeNotInterestedAction
    ) {
        if (video.bvid.isNotBlank()) todayDislikedBvids.add(video.bvid)
        if (action.shouldBlockCreator && video.owner.mid > 0L) todayDislikedCreatorMids.add(video.owner.mid)
        todayDislikedKeywords.addAll(action.keywords.map { it.trim() }.filter { it.isNotEmpty() })
        val dislikedAtMillis = System.currentTimeMillis()
        val appContext = getApplication<Application>()
        viewModelScope.launch {
            val snapshot = withContext(Dispatchers.IO) {
                val updated = TodayWatchFeedbackStore.getSnapshot(appContext).withDislikedVideoFeedback(
                    video = TodayWatchDislikedVideoSnapshot(
                        bvid = video.bvid,
                        title = video.title,
                        creatorName = video.owner.name,
                        creatorMid = video.owner.mid,
                        dislikedAtMillis = dislikedAtMillis
                    ),
                    keywords = action.keywords,
                    includeCreatorSignal = action.shouldBlockCreator
                )
                TodayWatchFeedbackStore.saveSnapshot(appContext, updated)
                updated
            }
            todayDislikedBvids.clear()
            todayDislikedBvids.addAll(snapshot.dislikedBvids)
            todayDislikedCreatorMids.clear()
            todayDislikedCreatorMids.addAll(snapshot.dislikedCreatorMids)
            todayDislikedKeywords.clear()
            todayDislikedKeywords.addAll(snapshot.dislikedKeywords)
        }
    }

    private suspend fun syncTodayWatchFeedbackFromStore() {
        val appContext = getApplication<Application>()
        val snapshot = withContext(Dispatchers.IO) {
            TodayWatchFeedbackStore.getSnapshot(appContext)
        }
        todayDislikedBvids.clear()
        todayDislikedBvids.addAll(snapshot.dislikedBvids)
        todayDislikedCreatorMids.clear()
        todayDislikedCreatorMids.addAll(snapshot.dislikedCreatorMids)
        todayDislikedKeywords.clear()
        todayDislikedKeywords.addAll(snapshot.dislikedKeywords)
    }

    private fun filterHomeFeedbackVideos(videos: List<VideoItem>): List<VideoItem> {
        return filterHomeVideosByNotInterestedFeedback(
            videos = videos,
            dislikedBvids = todayDislikedBvids,
            dislikedCreatorMids = todayDislikedCreatorMids,
            dislikedKeywords = todayDislikedKeywords
        )
    }

    private fun persistTodayWatchFeedback() {
        val bvids = todayDislikedBvids.toSet()
        val creatorMids = todayDislikedCreatorMids.toSet()
        val keywords = todayDislikedKeywords.toSet()
        val appContext = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val currentSnapshot = TodayWatchFeedbackStore.getSnapshot(appContext)
            TodayWatchFeedbackStore.saveSnapshot(
                context = appContext,
                snapshot = com.android.purebilibili.core.store.TodayWatchFeedbackSnapshot(
                    dislikedBvids = bvids,
                    dislikedCreatorMids = creatorMids,
                    dislikedKeywords = keywords,
                    recentDislikedVideos = currentSnapshot.recentDislikedVideos
                )
            )
        }
    }

    internal fun activateHomeFeed(category: HomeCategory) {
        if (homeFeedActivated) return
        if (_uiState.value.currentCategory != category) switchCategory(category)
        homeFeedActivated = true
        startCategoryLoad(category, _uiState.value.popularSubCategory)
    }

    private fun loadData() {
        val current = _uiState.value
        startCategoryLoad(current.currentCategory, current.popularSubCategory, force = true)
    }

    private suspend fun reloadRecommendationCoverSource() {
        val category = HomeCategory.RECOMMEND
        val subCategory = _uiState.value.popularSubCategory
        feedRequests.cancelAndJoin(homeFeedRequestTarget(category, subCategory))
        _pendingMemoryRecovery.update { snapshot -> snapshot?.takeUnless { it.category == category.name } }
        _undoSnapshot = null
        cancelUndoDismiss()
        refreshIdx = 0
        committedRecommendRefreshIdx = 0
        recommendSourceCursors = HomeFeedSourceCursors()
        committedRecommendSourceCursors = HomeFeedSourceCursors()
        committedRecommendFeedKey = null
        _uiState.update { state ->
            state.updateHomeCategoryContent(category) { CategoryContent() }.copy(
                undoAvailable = false,
                refreshNewItemsCount = null,
                recommendOldContentAnchorBvid = null,
                recommendOldContentStartIndex = null,
                recommendOldContentRevealKey = 0L,
            )
        }
        if (_uiState.value.currentCategory == category) startCategoryLoad(category, subCategory)
    }

    private fun startCategoryLoad(
        category: HomeCategory,
        popularSubCategory: PopularSubCategory,
        force: Boolean = false,
        preserveLoadedPages: Boolean = false,
    ) {
        if (!homeFeedActivated) return
        // 直播列表由独立页面持有；首页只同步导航，不重复请求、缓存直播数据。
        if (shouldEmbedLivePageInHomeTopTab(category)) {
            feedRequests.cancelInitial()
            return
        }
        launchFeedRequest(category, popularSubCategory, HomeFeedRequestKind.INITIAL) {
            // 前一请求的取消清理已结束，此时再判断缓存，避免把旧 isLoading 当成新请求。
            val current = _uiState.value
            val target = if (category == HomeCategory.POPULAR) {
                current.popularCategoryStates[popularSubCategory] ?: CategoryContent()
            } else {
                current.categoryStates[category] ?: CategoryContent()
            }
            val needsLoad = force || (target.videos.isEmpty() && target.liveRooms.isEmpty() &&
                !target.isLoading && target.error == null)
            if (needsLoad) {
                fetchData(
                    isLoadMore = false,
                    category = category,
                    popularSubCategory = popularSubCategory,
                    preserveLoadedPages = preserveLoadedPages,
                )
            } else if (category == HomeCategory.RECOMMEND) {
                val runtime = syncTodayWatchPluginState(clearWhenDisabled = true)
                if (shouldAutoRebuildTodayWatchPlan(
                        currentCategory = category,
                        isTodayWatchEnabled = runtime.enabled,
                        isTodayWatchCollapsed = runtime.collapsed,
                    )
                ) {
                    rebuildTodayWatchPlan()
                }
            }
        }
    }

    private fun launchFeedRequest(
        category: HomeCategory,
        popularSubCategory: PopularSubCategory,
        kind: HomeFeedRequestKind,
        load: suspend () -> Unit,
    ): Boolean = feedRequests.start(
        target = homeFeedRequestTarget(category, popularSubCategory),
        kind = kind,
        launchRequest = { block -> accountRequests.launch { block() } },
    ) {
        try {
            load()
        } catch (error: CancellationException) {
            // 此时仍持有该分类的执行权；下一请求在清理完成后才能开始写入加载态。
            val clearLoading: (CategoryContent) -> CategoryContent = { it.copy(isLoading = false) }
            if (category == HomeCategory.POPULAR) updatePopularCategoryState(popularSubCategory, clearLoading)
            else updateCategoryState(category, clearLoading)
            throw error
        }
    }

    internal fun clearPendingForegroundAutoRefresh() {
        _foregroundAutoRefreshDeadlineElapsedMs.value = null
    }

    internal fun consumePendingForegroundAutoRefresh(
        nowElapsedMs: Long,
        isTopLevelActive: Boolean,
        pageOnScreen: Boolean,
        homeFeedWorkAllowed: Boolean,
        isReturningFromVideoDetail: Boolean,
        videoCardReturnGestureInProgress: Boolean,
        category: HomeCategory,
        popularSubCategory: PopularSubCategory,
    ) {
        val deadline = _foregroundAutoRefreshDeadlineElapsedMs.value ?: return
        if (nowElapsedMs > deadline || isReturningFromVideoDetail || videoCardReturnGestureInProgress) {
            _foregroundAutoRefreshDeadlineElapsedMs.value = null
            return
        }
        val categoryState = _uiState.value.homeCategoryContent(category, popularSubCategory)
        if (!shouldConsumePendingForegroundAutoRefresh(
                pendingDeadlineElapsedMs = deadline,
                nowElapsedMs = nowElapsedMs,
                homeFeedActivated = homeFeedActivated,
                isTopLevelActive = isTopLevelActive,
                pageOnScreen = pageOnScreen,
                homeFeedWorkAllowed = homeFeedWorkAllowed,
                isReturningFromVideoDetail = isReturningFromVideoDetail,
                videoCardReturnGestureInProgress = videoCardReturnGestureInProgress,
                category = category,
                isLoading = categoryState.isLoading,
                isRefreshing = _isRefreshing.value,
            )
        ) {
            if (categoryState.isLoading || _isRefreshing.value) {
                _foregroundAutoRefreshDeadlineElapsedMs.value = null
            }
            return
        }
        _foregroundAutoRefreshDeadlineElapsedMs.value = null
        if (category == HomeCategory.RECOMMEND || category == HomeCategory.FOLLOW) {
            refresh(
                category = category,
                popularSubCategory = popularSubCategory,
                isAutomatic = true,
            )
        } else {
            startCategoryLoad(
                category = category,
                popularSubCategory = popularSubCategory,
                force = true,
                preserveLoadedPages = shouldAdvancePagedFeedOnManualRefresh(category, popularSubCategory),
            )
        }
    }

    fun refresh(
        category: HomeCategory = _uiState.value.currentCategory,
        popularSubCategory: PopularSubCategory = _uiState.value.popularSubCategory,
        isAutomatic: Boolean = false,
        onNewCards: ((Set<String>) -> Unit)? = null,
    ) {
        if (!homeFeedActivated || shouldEmbedLivePageInHomeTopTab(category)) return
        if (_isRefreshing.value) return
        launchFeedRequest(category, popularSubCategory, HomeFeedRequestKind.REFRESH) {
            com.android.purebilibili.core.performance.PerformanceCapture.recordDataEvent("home", "feed_refresh_started")
            com.android.purebilibili.core.util.Logger.d(
                "HomeFeed",
                "refresh 触发 category=$category",
            )
            _isRefreshing.value = true
            try {
                val refreshingCategory = category
                val previousVideos = onNewCards?.let {
                    _uiState.value.homeCategoryContent(category, popularSubCategory).videos
                }
                _undoSnapshot = buildHomeRefreshUndoSnapshot(
                    refreshingCategory = refreshingCategory,
                    recommendCategoryState = _uiState.value.categoryStates[HomeCategory.RECOMMEND],
                    fallbackVideos = _uiState.value.videos
                )
                //  [新增] 刷新前保存推荐视频快照（用于撤销）
                val previousRecommendTopBvid = if (refreshingCategory == HomeCategory.RECOMMEND) {
                    (_uiState.value.categoryStates[HomeCategory.RECOMMEND]?.videos
                        ?: _uiState.value.videos).firstOrNull()?.bvid?.takeIf { it.isNotBlank() }
                } else null
                val newItemsCount = fetchData(
                    isLoadMore = false,
                    isManualRefresh = true,
                    category = refreshingCategory,
                    popularSubCategory = popularSubCategory,
                )
                val refreshedState = if (refreshingCategory == HomeCategory.POPULAR) {
                    _uiState.value.popularCategoryStates[popularSubCategory]
                } else {
                    _uiState.value.categoryStates[refreshingCategory]
                }
                if (refreshedState?.error != null || refreshedState?.refreshError != null) {
                    _undoSnapshot = null
                    cancelUndoDismiss()
                    _uiState.update {
                        it.copy(
                            refreshMessage = null,
                            refreshNewItemsCount = null,
                            undoAvailable = false,
                        )
                    }
                    return@launchFeedRequest
                }
            
                //  数据加载完成后再更新 refreshKey，避免闪烁
                //  自动刷新不弹彩蛋提示；手动刷新成功后显示趣味提示
                val refreshMessage = if (isAutomatic) {
                    null
                } else {
                    com.android.purebilibili.core.util.EasterEggs.getRefreshMessage()
                }
                val undoAvailable = shouldExposeHomeRefreshUndo(
                    refreshingCategory = refreshingCategory,
                    snapshot = _undoSnapshot
                )
                val stateRefreshKey = System.currentTimeMillis()
                _uiState.update { current ->
                    val newBoundary = if (refreshingCategory == HomeCategory.RECOMMEND) {
                        if ((newItemsCount ?: 0) > 0) newItemsCount else null
                    } else {
                        current.recommendOldContentStartIndex
                    }
                    val newAnchor = if (refreshingCategory == HomeCategory.RECOMMEND) {
                        if ((newItemsCount ?: 0) > 0) previousRecommendTopBvid else null
                    } else {
                        current.recommendOldContentAnchorBvid
                    }
                    current.copy(
                        refreshKey = stateRefreshKey,
                        refreshMessage = refreshMessage,
                        refreshNewItemsCount = newItemsCount,
                        refreshNewItemsKey = if (newItemsCount != null) stateRefreshKey else current.refreshNewItemsKey,
                        recommendOldContentAnchorBvid = newAnchor,
                        recommendOldContentStartIndex = newBoundary,
                        // 对齐 PiliPlus：刷新完成横幅即在列表中就位（它本身位于新旧内容分界，
                        // 只有滑到那里才可见），不再依赖下滑触发的 reveal 检测。
                        recommendOldContentRevealKey = if (
                            refreshingCategory == HomeCategory.RECOMMEND && newAnchor != null && (newItemsCount ?: 0) > 0
                        ) {
                            stateRefreshKey
                        } else if (refreshingCategory == HomeCategory.RECOMMEND) {
                            0L
                        } else {
                            current.recommendOldContentRevealKey
                        },
                        //  刷新成功且是推荐分类时标记可撤销
                        undoAvailable = undoAvailable
                    )
                }
                if (onNewCards != null && previousVideos != null && refreshedState != null) {
                    val previousKeys = previousVideos.mapTo(HashSet(), HomeFeedMergePolicy::keyOf)
                    val newKeys = refreshedState.videos.asSequence()
                        .map(HomeFeedMergePolicy::keyOf)
                        .filterNot(previousKeys::contains)
                        .toSet()
                    if (newKeys.isNotEmpty()) onNewCards(newKeys)
                }
                if (undoAvailable) {
                    scheduleUndoDismiss()
                } else {
                    cancelUndoDismiss()
                }
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun markRefreshMessageHandled(key: Long) {
        if (key <= 0L) return
        _uiState.update { current ->
            if (key != current.refreshKey || key <= current.refreshMessageHandledKey) {
                current
            } else {
                current.copy(refreshMessageHandledKey = key)
            }
        }
    }

    fun markRefreshNewItemsHandled(key: Long) {
        if (key <= 0L) return
        _uiState.update { current ->
            if (key != current.refreshNewItemsKey || key <= current.refreshNewItemsHandledKey) {
                current
            } else {
                current.copy(refreshNewItemsHandledKey = key)
            }
        }
    }

    fun markRecommendOldContentDividerRevealed(key: Long) {
        if (key <= 0L) return
        _uiState.update { current ->
            if (
                current.currentCategory != HomeCategory.RECOMMEND ||
                key != current.refreshNewItemsKey ||
                current.recommendOldContentRevealKey == key ||
                (current.recommendOldContentAnchorBvid == null && current.recommendOldContentStartIndex == null)
            ) {
                current
            } else {
                current.copy(recommendOldContentRevealKey = key)
            }
        }
    }

    //  [新增] 撤销刷新：恢复刷新前的推荐视频列表
    fun undoRefresh() {
        if (!accountRequests.isCurrent()) return
        val snapshot = _undoSnapshot ?: return
        cancelUndoDismiss()
        _undoSnapshot = null
        _uiState.update { current ->
            current.updateHomeCategoryContent(HomeCategory.RECOMMEND) { oldState ->
                applyHomeRefreshUndoSnapshot(oldState = oldState, snapshot = snapshot)
            }.copy(
                undoAvailable = false,
                recommendOldContentAnchorBvid = null,
                recommendOldContentStartIndex = null,
                recommendOldContentRevealKey = 0L
            )
        }
        Logger.d("HomeVM", "↩️ Undo refresh: restored ${snapshot.videos.size} videos")
    }

    //  [新增] 取消撤销（超时或用户主动忽略）
    fun dismissUndo() {
        cancelUndoDismiss()
        _undoSnapshot = null
        _uiState.update { current ->
            if (current.undoAvailable) current.copy(undoAvailable = false) else current
        }
    }

    private fun scheduleUndoDismiss() {
        cancelUndoDismiss()
        undoDismissJob = accountRequests.launch {
            delay(HOME_REFRESH_UNDO_TIMEOUT_MS)
            dismissUndo()
        }
    }

    private fun cancelUndoDismiss() {
        undoDismissJob?.cancel()
        undoDismissJob = null
    }

    fun loadMore(
        category: HomeCategory = _uiState.value.currentCategory,
        popularSubCategory: PopularSubCategory = _uiState.value.popularSubCategory,
        retry: Boolean = false,
    ) {
        if (shouldEmbedLivePageInHomeTopTab(category)) return
        val currentCategory = category
        val categoryState = if (currentCategory == HomeCategory.POPULAR) {
            _uiState.value.popularCategoryStates[popularSubCategory] ?: return
        } else {
            _uiState.value.categoryStates[currentCategory] ?: return
        }

        if (categoryState.isLoading || _isRefreshing.value || !categoryState.hasMore) {
            com.android.purebilibili.core.util.Logger.d(
                "HomeFeed",
                "skip loadMore: isLoading=${categoryState.isLoading} refreshing=${_isRefreshing.value} " +
                    "hasMore=${categoryState.hasMore} category=$currentCategory",
            )
            return
        }
        if (!retry && categoryState.loadMoreError != null) return
        if (currentCategory == HomeCategory.POPULAR &&
            !supportsPopularLoadMore(popularSubCategory)
        ) {
            return
        }

        // 列表到上限后停止加载，避免无限翻页把内存吃满。
        if (categoryState.videos.size >= HOME_FEED_MAX_CARDS) {
            com.android.purebilibili.core.util.Logger.d(
                "HomeFeed",
                "stop loadMore: 已到上限 size=${categoryState.videos.size} max=$HOME_FEED_MAX_CARDS",
            )
            if (currentCategory == HomeCategory.POPULAR) {
                updatePopularCategoryState(popularSubCategory) { it.copy(hasMore = false) }
            } else {
                updateCategoryState(currentCategory) { it.copy(hasMore = false) }
            }
            return
        }

        launchFeedRequest(category, popularSubCategory, HomeFeedRequestKind.APPEND) {
            com.android.purebilibili.core.util.Logger.d(
                "HomeFeed",
                "loadMore 触发 category=$currentCategory current=${categoryState.videos.size}",
            )
            fetchData(isLoadMore = true, category = category, popularSubCategory = popularSubCategory)
        }
    }

    fun updateFeedGridColumns(columns: Int) {
        val next = columns.coerceAtLeast(1)
        if (next != feedGridColumns) {
            com.android.purebilibili.core.util.Logger.d("HomeFeed", "网格列数变化 $feedGridColumns → $next，请求 column=$next")
        }
        feedGridColumns = next
    }

    private fun refreshUserInfoInBackground() {
        if (userInfoRefreshJob?.isActive == true) return
        userInfoRefreshJob = accountRequests.launch {
            fetchUserInfo()
        }
    }

    private fun applyForegroundMessageUnread(snapshot: com.android.purebilibili.feature.message.ForegroundMessageSnapshot) {
        if (!accountRequests.isCurrent(snapshot.identity)) return
        val displayed = com.android.purebilibili.core.store.MessageBadgeCleanState.resolve(
            snapshot.identity.mid ?: 0L, snapshot.unread.total,
        )
        _uiState.update { it.copy(messageUnreadCount = displayed) }
    }

    private fun refreshMessageUnreadInBackground(afterCurrentFetch: Boolean = false) {
        if (com.android.purebilibili.feature.message.ForegroundMessageSync.refreshRequests.request(
                accountRequests.identity, afterCurrentFetch,
            )
        ) {
            // 原始未读相同不会再次发布 StateFlow；本地清理状态仍须立即应用。
            val snapshot = com.android.purebilibili.feature.message.ForegroundMessageSync.snapshot.value
                ?.takeIf { it.identity == accountRequests.identity }
            if (snapshot != null) {
                applyForegroundMessageUnread(snapshot)
            } else if (com.android.purebilibili.core.store.MessageBadgeCleanState.isCleaned(
                    accountRequests.identity.mid ?: 0L
                )
            ) {
                _uiState.update { it.copy(messageUnreadCount = 0) }
            }
            return
        }
        if (messageUnreadRefreshJob?.isActive == true) return
        messageUnreadRefreshJob = accountRequests.launch {
            refreshMessageUnreadCount()
        }
    }

    /** 回首页时刷新角标；前台同步运行时复用当前查询。 */
    fun refreshMessageUnread() {
        com.android.purebilibili.core.performance.PerformanceCapture.recordDataEvent("home", "unread_refresh_requested")
        refreshMessageUnreadInBackground()
    }

    private suspend fun refreshMessageUnreadCount() {
        val identity = accountRequests.identity
        ensureAccountCurrent(identity)
        if (com.android.purebilibili.core.store.TokenManager.sessDataCache.isNullOrEmpty()) {
            _uiState.update { it.copy(messageUnreadCount = 0) }
            return
        }

        // 优先官方 gateway 的总未读 + 四项；失败回退私信 + REST 加总。
        val mid = com.android.purebilibili.core.store.TokenManager.midCache ?: 0L
        val center = MessageRepository.getMessageCenterUnread()
        ensureAccountCurrent(identity)
        val total = center.getOrNull()?.total ?: run {
            val imUnread = MessageImRepository.totalUnread()
            ensureAccountCurrent(identity)
            val privateTotal = imUnread.getOrNull()?.number?.coerceIn(0L, Int.MAX_VALUE.toLong())?.toInt()
                ?: return
            val feedUnread = MessageRepository.getFeedUnread().getOrNull()
            ensureAccountCurrent(identity)
            privateTotal + (feedUnread?.let { it.reply + it.at + it.like + it.sysMsg } ?: 0)
        }
        // 清理状态只决定显示 0 还是完整总数；总数上涨视为新消息。
        val displayed = com.android.purebilibili.core.store.MessageBadgeCleanState.resolve(mid, total)
        _uiState.update { it.copy(messageUnreadCount = displayed) }
    }

    private suspend fun restoreStartupRecommendFeedFallback(
        identity: AccountSessionIdentity,
        failureMessage: String,
    ): Boolean {
        TokenManager.sessionRestored.first { it }
        ensureAccountCurrent(identity)
        val context = getApplication<Application>()
        PluginManager.awaitPluginReady(BuiltinPluginIds.HOME_FEED_ANONYMIZER, awaitContentRules = false)
        val key = withContext(Dispatchers.IO) { VideoRepository.currentHomeStartupFeedKey() }
        val cached = HomeStartupFeedStore.read(context, key)
        if (cached.isEmpty()) return false

        JsonPluginManager.initialize(context)
        val feedback = withContext(Dispatchers.IO) { TodayWatchFeedbackStore.getSnapshot(context) }
        val consumedSnapshot = todayConsumedBvids.toSet()
        val visible = withContext(Dispatchers.Default) {
            prepareHomeFeedVideos(
                videos = cached,
                blockedMids = emptySet(),
                feedKind = FeedKind.HOME_RECOMMEND,
                feedbackFilter = { videos ->
                    filterHomeVideosByNotInterestedFeedback(
                        videos, feedback.dislikedBvids, feedback.dislikedCreatorMids, feedback.dislikedKeywords,
                    )
                },
                appContext = context,
                consumedBvids = consumedSnapshot,
            ).filteredVideos.let { fillHomeRecommendationAvatars(it) }.toImmutableList()
        }
        if (visible.isEmpty() ||
            withContext(Dispatchers.IO) { VideoRepository.currentHomeStartupFeedKey() } != key
        ) return false
        ensureAccountCurrent(identity)
        val content = _uiState.value.homeCategoryContent(HomeCategory.RECOMMEND)
        if (content.videos.isNotEmpty() || !content.isLoading) return false
        committedRecommendFeedKey = key
        updateCategoryState(HomeCategory.RECOMMEND) { oldState ->
            applyHomeFeedLoadFailure(
                current = oldState.copy(videos = visible, hasMore = false),
                isLoadMore = false,
                message = failureMessage,
            )
        }
        scheduleMissingAvatarsBackfill(HomeCategory.RECOMMEND)
        return true
    }

    private suspend fun fetchData(
        isLoadMore: Boolean,
        isManualRefresh: Boolean = false,
        category: HomeCategory = _uiState.value.currentCategory,
        popularSubCategory: PopularSubCategory = _uiState.value.popularSubCategory,
        preserveLoadedPages: Boolean = false,
    ): Int? {
        val identity = accountRequests.identity
        ensureAccountCurrent(identity)
        val currentCategory = category
        var refreshNewItemsCount: Int? = null
        
        // 更新当前分类为加载状态
        if (currentCategory == HomeCategory.POPULAR) {
            updatePopularCategoryState(popularSubCategory) {
                it.copy(isLoading = true, error = null, loadMoreError = null, refreshError = null)
            }
        } else {
            updateCategoryState(currentCategory) {
                it.copy(isLoading = true, error = null, loadMoreError = null, refreshError = null)
            }
        }
        
        //  关注动态分类单独处理 (TODO: Adapt fetchFollowFeed to use categoryStates)
        if (currentCategory == HomeCategory.FOLLOW) {
            val result = fetchFollowFeed(
                isLoadMore = isLoadMore,
                isManualRefresh = isManualRefresh
            )
            currentCoroutineContext().ensureActive()
            return result
        }
        
        val currentCategoryState = if (currentCategory == HomeCategory.POPULAR) {
            _uiState.value.popularCategoryStates[popularSubCategory] ?: CategoryContent()
        } else {
            _uiState.value.categoryStates[currentCategory] ?: CategoryContent()
        }
        val mergeWithLoadedPages = preserveLoadedPages && currentCategoryState.videos.isNotEmpty()
        val advanceOnManualRefresh = shouldAdvancePagedFeedOnManualRefresh(
            category = currentCategory,
            popularSubCategory = popularSubCategory
        )
        // 分区/热门综合：手动刷新翻下一页换一批；其它分类仍回第 1 页
        val pageToFetch = resolvePagedFeedPageToFetch(
            isLoadMore = isLoadMore,
            isManualRefresh = isManualRefresh,
            currentPageIndex = currentCategoryState.pageIndex,
            advanceOnManualRefresh = advanceOnManualRefresh
        )
        val recommendRequestIndex = resolveRecommendFeedRequestIndex(
            isLoadMore = isLoadMore,
            isManualRefresh = isManualRefresh,
            currentRefreshIndex = refreshIdx
        )
        val requestSourceCursors = if (!isLoadMore && !isManualRefresh) {
            HomeFeedSourceCursors()
        } else {
            recommendSourceCursors
        }

        val response = loadHomeFeedVideos(
            category = currentCategory,
            popularSubCategory = popularSubCategory,
            pageToFetch = pageToFetch,
            recommendRequestIndex = recommendRequestIndex,
            recommendSourceCursors = requestSourceCursors,
            columns = feedGridColumns,
            refreshCount = homeRefreshCount,
            isLoadMore = isLoadMore,
            isManualRefresh = isManualRefresh,
        )
        val homeFeedNotice = response.getOrNull()?.notice
        val videoResult = response.map { it.videos }
        ensureAccountCurrent(identity)
        if (currentCategory == HomeCategory.RECOMMEND && videoResult.isSuccess) {
            val notice = identity to homeFeedNotice
            if (lastHomeFeedNotice != notice) {
                homeFeedNotice?.let { _feedbackEvents.send(HomeFeedbackEvent(message = it)) }
                lastHomeFeedNotice = notice
            }
        }
        videoResult.exceptionOrNull()?.let { error ->
            if (error is CancellationException) throw error
        }
        
        if (shouldRefreshHomeUserInfoAfterFeedLoad(isLoadMore)) {
            refreshUserInfoInBackground()
        }

        // Keep local rules off the UI dispatcher; tag metadata is resolved after the feed is visible.
        val consumedSnapshot = todayConsumedBvids.toSet()
        val preparedHomeFeed = videoResult.getOrNull()?.let { videos ->
            withContext(Dispatchers.Default) {
                prepareHomeFeedVideos(
                    videos = videos,
                    blockedMids = emptySet(),
                    feedKind = currentCategory.toFeedKind(popularSubCategory),
                    feedbackFilter = ::filterHomeFeedbackVideos,
                    appContext = getApplication(),
                    consumedBvids = consumedSnapshot,
                )
            }
        }
        ensureAccountCurrent(identity)

        videoResult.onSuccess { videos ->
            val prepared = preparedHomeFeed ?: return@onSuccess
            com.android.purebilibili.core.util.Logger.d(
                "HomeFeed",
                "响应 category=$currentCategory isLoadMore=$isLoadMore " +
                    "原始=${videos.size} 过滤后=${prepared.validVideoCount}",
            )
            if (shouldAdvanceRecommendFeedRequestIndex(
                    category = currentCategory,
                    isLoadMore = isLoadMore,
                    isManualRefresh = isManualRefresh,
                    validVideoCount = prepared.validVideoCount
                )
            ) {
                refreshIdx = maxOf(refreshIdx, recommendRequestIndex)
            }
            if (currentCategory == HomeCategory.RECOMMEND) {
                val succeededSources = response.getOrNull()?.succeededSources.orEmpty()
                if (succeededSources.isNotEmpty()) {
                    recommendSourceCursors = requestSourceCursors.advance(
                        succeededSources,
                        response.getOrNull()?.nextSourceCursors.orEmpty(),
                    )
                }
            }
            
            // Filtering and de-duplication already ran on Dispatchers.Default above.
            val dedupeConfig = if (currentCategory == HomeCategory.RECOMMEND) {
                recommendDedupeConfig
            } else {
                com.android.purebilibili.core.store.home.HomeRecommendDedupeConfig()
            }
            val dedupeAccountKey = currentRecommendDedupeAccountKey()
            var filteredVideos = prepared.filteredVideos
            if (currentCategory == HomeCategory.RECOMMEND && dedupeConfig.dedupeEnabled) {
                val minTargetCount = minOf(4, homeRefreshCount.coerceAtLeast(1))
                val initialDedupe = withContext(Dispatchers.Default) {
                    HomeRecommendDedupeStore.filterCandidates(
                        context = getApplication(),
                        accountKey = dedupeAccountKey,
                        videos = filteredVideos,
                        config = dedupeConfig,
                    )
                }
                val combinedKept = ArrayList<VideoItem>(initialDedupe.kept.size + minTargetCount)
                val seenKeys = HashSet<String>(initialDedupe.kept.size * 2 + 8)
                initialDedupe.kept.forEach { video ->
                    if (seenKeys.add(HomeFeedMergePolicy.keyOf(video))) combinedKept += video
                }
                val combinedHidden = ArrayList<VideoItem>(initialDedupe.hidden)
                var refillIndex = maxOf(refreshIdx, recommendRequestIndex)
                var refillCursors = recommendSourceCursors
                var refillAttempt = 0
                while (combinedKept.size < minTargetCount && refillAttempt < 2) {
                    refillAttempt++
                    refillIndex++
                    val extraResponse = loadHomeFeedVideos(
                        category = currentCategory,
                        popularSubCategory = popularSubCategory,
                        pageToFetch = pageToFetch,
                        recommendRequestIndex = refillIndex,
                        recommendSourceCursors = refillCursors,
                        columns = feedGridColumns,
                        refreshCount = homeRefreshCount,
                        isLoadMore = isLoadMore,
                        isManualRefresh = isManualRefresh,
                    )
                    ensureAccountCurrent(identity)
                    val extraPage = extraResponse.getOrNull() ?: break
                    if (extraPage.videos.isEmpty()) break
                    if (extraPage.succeededSources.isNotEmpty()) {
                        refillCursors = refillCursors.advance(
                            extraPage.succeededSources,
                            extraPage.nextSourceCursors,
                        )
                        recommendSourceCursors = refillCursors
                    }
                    refreshIdx = maxOf(refreshIdx, refillIndex)
                    val extraPrepared = withContext(Dispatchers.Default) {
                        prepareHomeFeedVideos(
                            videos = extraPage.videos,
                            blockedMids = emptySet(),
                            feedKind = currentCategory.toFeedKind(popularSubCategory),
                            feedbackFilter = ::filterHomeFeedbackVideos,
                            appContext = getApplication(),
                            consumedBvids = consumedSnapshot,
                        )
                    }
                    ensureAccountCurrent(identity)
                    val extraDedupe = withContext(Dispatchers.Default) {
                        HomeRecommendDedupeStore.filterCandidates(
                            context = getApplication(),
                            accountKey = dedupeAccountKey,
                            videos = extraPrepared.filteredVideos,
                            config = dedupeConfig,
                        )
                    }
                    extraDedupe.kept.forEach { video ->
                        if (seenKeys.add(HomeFeedMergePolicy.keyOf(video))) combinedKept += video
                    }
                    combinedHidden += extraDedupe.hidden
                }
                filteredVideos = if (combinedKept.isEmpty() && combinedHidden.isNotEmpty() && !isLoadMore) {
                    withContext(Dispatchers.Default) {
                        HomeRecommendDedupeStore.pickFallbackVideos(
                            context = getApplication(),
                            accountKey = dedupeAccountKey,
                            hidden = combinedHidden,
                            neededCount = minTargetCount,
                            cooldownDays = dedupeConfig.cooldownDays,
                        )
                    }
                } else {
                    combinedKept
                }
            }
            
            val useIncrementalRecommendRefresh = !isLoadMore &&
                currentCategory == HomeCategory.RECOMMEND &&
                keepRecommendOldContent && currentCategoryState.videos.isNotEmpty()
            val startupKey = response.getOrNull()?.startupFeedKey
            val reuseRecommendationAvatars = currentCategory == HomeCategory.RECOMMEND &&
                (currentCategoryState.videos.isEmpty() || committedRecommendFeedKey == startupKey)

            // The list may change while CPU work is suspended (dismiss/feedback/account).
            // Rebase on the latest immutable list before committing; never restore a removed card.
            fun latestVideos() = if (currentCategory == HomeCategory.POPULAR) {
                _uiState.value.popularCategoryStates[popularSubCategory]?.videos
            } else {
                _uiState.value.categoryStates[currentCategory]?.videos
            } ?: kotlinx.collections.immutable.persistentListOf<VideoItem>()

            var mergeBase: kotlinx.collections.immutable.ImmutableList<VideoItem>
            var merge: PreparedHomeFeedMerge
            do {
                mergeBase = latestVideos()
                merge = withContext(Dispatchers.Default) {
                    prepareHomeFeedMerge(
                        currentVideos = mergeBase,
                        responseVideos = filteredVideos,
                        isLoadMore = isLoadMore,
                        isIncrementalRefresh = useIncrementalRecommendRefresh,
                        preserveLoadedPages = mergeWithLoadedPages,
                        reuseRecommendationAvatars = reuseRecommendationAvatars,
                        keySelector = HomeFeedMergePolicy::keyOf,
                        requestVideos = currentCategoryState.videos,
                        filterRetainedVideos = { retained ->
                            com.android.purebilibili.feature.plugin.filterVideoTagMatchesFromCache(
                                retained,
                                bvid = { it.bvid },
                                asVideoItem = { it },
                            )
                        },
                    )
                }
                ensureAccountCurrent(identity)
            } while (latestVideos() !== mergeBase)
            // No suspension from this identity check through the synchronous state update.
            val incomingVideos = merge.incomingVideos
            val addedCount = merge.addedCount
            val finalVideos = if (currentCategory == HomeCategory.RECOMMEND &&
                dedupeConfig.trackingEnabled &&
                incomingVideos.isNotEmpty()
            ) {
                val alreadyOnScreenAids = mergeBase.mapNotNullTo(HashSet()) { item ->
                    HomeRecommendDedupeEngine.resolveVideoDedupeAid(item).takeIf { it > 0L }
                }
                val decoratedIncoming = HomeRecommendDedupeStore.recordImpressionsAndDecorate(
                    context = getApplication(),
                    accountKey = dedupeAccountKey,
                    videos = incomingVideos,
                    config = dedupeConfig,
                    allowCountAlreadyDisplayedInLastBatch = isManualRefresh || isLoadMore,
                    alreadyOnScreenAids = alreadyOnScreenAids,
                )
                val decoratedByKey = decoratedIncoming.associateBy(HomeFeedMergePolicy::keyOf)
                merge.videos.map { item ->
                    decoratedByKey[HomeFeedMergePolicy.keyOf(item)] ?: item
                }.toImmutableList()
            } else {
                merge.videos
            }
            if (incomingVideos.isNotEmpty() || useIncrementalRecommendRefresh || mergeWithLoadedPages) {
                val updateContent: (CategoryContent) -> CategoryContent = { oldState ->
                    oldState.copy(
                        videos = finalVideos,
                        liveRooms = emptyList<LiveRoom>().toImmutableList(),
                        isLoading = false,
                        error = null,
                        pageIndex = resolvePagedFeedPageIndexAfterFetch(
                            isLoadMore = isLoadMore,
                            isManualRefresh = isManualRefresh,
                            advanceOnManualRefresh = advanceOnManualRefresh,
                            pageToFetch = pageToFetch,
                            incomingCount = incomingVideos.size,
                            previousPageIndex = oldState.pageIndex,
                            preserveLoadedPages = mergeWithLoadedPages,
                        ),
                        hasMore = when {
                            mergeWithLoadedPages -> oldState.hasMore && finalVideos.size < HOME_FEED_MAX_CARDS
                            currentCategory == HomeCategory.POPULAR -> supportsPopularLoadMore(popularSubCategory)
                            else -> finalVideos.size < HOME_FEED_MAX_CARDS
                        },
                    )
                }
                if (currentCategory == HomeCategory.POPULAR) {
                    updatePopularCategoryState(popularSubCategory, updateContent)
                } else {
                    updateCategoryState(currentCategory, updateContent)
                }

                if (useIncrementalRecommendRefresh && isManualRefresh) {
                    refreshNewItemsCount = addedCount
                }
                if (currentCategory == HomeCategory.RECOMMEND) {
                    committedRecommendRefreshIdx = refreshIdx
                    committedRecommendSourceCursors = recommendSourceCursors
                    committedRecommendFeedKey = startupKey
                }
                if (!isLoadMore && startupKey != null && incomingVideos.isNotEmpty()) {
                    // 同一分类由请求所有者串行提交，旧批次不会覆盖刚刷新的快照。
                    HomeStartupFeedStore.save(getApplication(), startupKey, finalVideos) {
                        VideoRepository.currentHomeStartupFeedKey() == startupKey &&
                            accountRequests.isCurrent(identity)
                    }
                }
                scheduleMissingAvatarsBackfill(currentCategory, popularSubCategory)
            } else {
                 //  全被过滤掉了 OR 空列表
                 val updateContent: (CategoryContent) -> CategoryContent = { oldState ->
                    oldState.copy(
                        videos = if (reuseRecommendationAvatars) merge.videos else oldState.videos,
                        isLoading = false,
                        error = if (!isLoadMore && oldState.videos.isEmpty()) w11HomeStr(R.string.w11_no_more_content, "没有更多内容了") else null,
                        hasMore = false,
                        pageIndex = resolvePagedFeedPageIndexAfterFetch(
                            isLoadMore = isLoadMore,
                            isManualRefresh = isManualRefresh,
                            advanceOnManualRefresh = advanceOnManualRefresh,
                            pageToFetch = pageToFetch,
                            incomingCount = 0,
                            previousPageIndex = oldState.pageIndex
                        )
                    )
                 }
                 if (currentCategory == HomeCategory.POPULAR) {
                     updatePopularCategoryState(popularSubCategory, updateContent)
                 } else {
                     updateCategoryState(currentCategory, updateContent)
                 }
            }
        }.onFailure { error ->
            val errorMessage = error.message ?: w11HomeStr(R.string.w11_network_error, "网络错误")
            val restoredFallback = currentCategory == HomeCategory.RECOMMEND &&
                !isLoadMore &&
                !isManualRefresh &&
                _uiState.value.homeCategoryContent(HomeCategory.RECOMMEND).videos.isEmpty() &&
                restoreStartupRecommendFeedFallback(identity, errorMessage)
            if (!restoredFallback) {
                val updateContent: (CategoryContent) -> CategoryContent = { oldState ->
                    applyHomeFeedLoadFailure(oldState, isLoadMore, errorMessage)
                }
                if (currentCategory == HomeCategory.POPULAR) {
                    updatePopularCategoryState(popularSubCategory, updateContent)
                } else {
                    updateCategoryState(currentCategory, updateContent)
                }
            }
            if (currentCategory == HomeCategory.RECOMMEND) {
                val runtime = syncTodayWatchPluginState(clearWhenDisabled = true)
                if (runtime.enabled) {
                    val errMsg = error.message ?: w11HomeStr(R.string.w11_today_watch_gen_failed, "今日推荐单生成失败")
                    _uiState.update {
                        it.copy(
                            todayWatchLoading = false,
                            todayWatchError = errMsg
                        )
                    }
                }
            }
        }
        if (videoResult.isSuccess && currentCategory == HomeCategory.RECOMMEND) {
            accountRequests.launch {
                val runtime = syncTodayWatchPluginState(clearWhenDisabled = true)
                if (shouldAutoRebuildTodayWatchPlan(
                        currentCategory = currentCategory,
                        isTodayWatchEnabled = runtime.enabled,
                        isTodayWatchCollapsed = runtime.collapsed
                    )
                ) {
                    rebuildTodayWatchPlan(forceReloadHistory = !isLoadMore && isManualRefresh)
                }
            }
        }
        return refreshNewItemsCount
    }

    private fun updatePopularCategoryState(
        subCategory: PopularSubCategory,
        update: (CategoryContent) -> CategoryContent,
    ) {
        _uiState.update { it.updateHomePopularContent(subCategory, update) }
    }

    private fun updateCategoryState(category: HomeCategory, update: (CategoryContent) -> CategoryContent) {
        _uiState.update { it.updateHomeCategoryContent(category, update) }
    }

    private fun scheduleMissingAvatarsBackfill(
        category: HomeCategory = _uiState.value.currentCategory,
        subCategory: PopularSubCategory = _uiState.value.popularSubCategory,
    ) {
        if (!showHomeUpAvatarsEnabled) return
        val targetSubCategory = subCategory.takeIf { category == HomeCategory.POPULAR }
        val currentVideos = _uiState.value.homeCategoryContent(category, subCategory).videos
        if (currentVideos.isEmpty()) return

        fun applyFacesToState(faces: Map<Long, String>) {
            if (faces.isEmpty()) return
            val updateBlock: (CategoryContent) -> CategoryContent = { oldState ->
                val updated = applyResolvedHomeAvatars(oldState.videos, faces)
                if (updated === oldState.videos) oldState else oldState.copy(videos = updated.toImmutableList())
            }
            if (category == HomeCategory.POPULAR) {
                updatePopularCategoryState(subCategory, updateBlock)
            } else {
                updateCategoryState(category, updateBlock)
            }
        }

        val cachedFaces = HashMap<Long, String>()
        for (video in currentVideos) {
            val mid = video.owner.mid
            if (mid > 0L && video.owner.face.isBlank() && mid !in cachedFaces) {
                val cachedFace = VideoRepository.getCachedCreatorCardStats(mid)?.face.orEmpty()
                if (cachedFace.isNotBlank()) {
                    cachedFaces[mid] = cachedFace
                }
            }
        }
        applyFacesToState(cachedFaces)

        val afterMemoryVideos = _uiState.value.homeCategoryContent(category, subCategory).videos
        val allMissingMids = collectMissingHomeAvatarMids(afterMemoryVideos, maxCount = Int.MAX_VALUE)
        val hasKnownFacesToPersist = afterMemoryVideos.any { it.owner.mid > 0L && it.owner.face.isNotBlank() }
        if (allMissingMids.isEmpty() && !hasKnownFacesToPersist) return

        val jobKey = category to targetSubCategory
        val identity = accountRequests.identity
        val context = getApplication<Application>()
        avatarBackfillJobs[jobKey]?.cancel()
        avatarBackfillJobs[jobKey] = accountRequests.launch {
            if (hasKnownFacesToPersist) {
                HomeUpAvatarCacheStore.rememberFacesFromVideos(context, afterMemoryVideos)
            }
            if (allMissingMids.isEmpty()) return@launch

            val persistedFaces = HomeUpAvatarCacheStore.readFaces(context, allMissingMids)
            if (persistedFaces.isNotEmpty()) {
                ensureAccountCurrent(identity)
                applyFacesToState(persistedFaces)
            }

            val latestVideos = _uiState.value.homeCategoryContent(category, subCategory).videos
            val snapshotAttempted = synchronized(attemptedAvatarMids) { attemptedAvatarMids.toHashSet() }
            val networkMissingMids = collectMissingHomeAvatarMids(latestVideos, snapshotAttempted)
            if (networkMissingMids.isEmpty()) return@launch

            val semaphore = Semaphore(4)
            val resolvedPairs = coroutineScope {
                networkMissingMids.map { mid ->
                    async(Dispatchers.IO) {
                        semaphore.withPermit {
                            val face = VideoRepository.getCreatorCardStats(mid)
                                .getOrNull()
                                ?.face
                                .orEmpty()
                            mid to face
                        }
                    }
                }.awaitAll()
            }
            synchronized(attemptedAvatarMids) {
                if (attemptedAvatarMids.size > 512) {
                    attemptedAvatarMids.clear()
                }
                attemptedAvatarMids.addAll(networkMissingMids)
            }
            val resolvedFaces = resolvedPairs
                .filter { (_, face) -> face.isNotBlank() }
                .toMap()
            if (resolvedFaces.isEmpty()) return@launch
            HomeUpAvatarCacheStore.putFaces(context, resolvedFaces)
            ensureAccountCurrent(identity)
            applyFacesToState(resolvedFaces)
        }
    }

    private suspend fun fetchFollowFeed(
        isLoadMore: Boolean,
        isManualRefresh: Boolean,
    ): Int? {
        val identity = accountRequests.identity
        ensureAccountCurrent(identity)
        if (TokenManager.sessDataCache.isNullOrEmpty()) {
            updateCategoryState(HomeCategory.FOLLOW) {
                it.copy(
                    isLoading = false,
                    error = w11HomeStr(R.string.w11_follow_feed_login_required, "未登录，请先登录以查看关注内容"),
                    videos = emptyList<VideoItem>().toImmutableList(),
                )
            }
            return null
        }
        if (!isLoadMore) refreshUserInfoInBackground()
        val requestVideos = _uiState.value.categoryStates.getValue(HomeCategory.FOLLOW).videos
        val incrementalRefresh = incrementalTimelineRefreshEnabled
        val result = followFeedSource.load(
            isLoadMore = isLoadMore,
            isManualRefresh = isManualRefresh,
            incrementalRefreshEnabled = incrementalRefresh,
            ensureCurrent = { ensureAccountCurrent(identity) },
        )
        val response = result.getOrElse { error ->
            updateCategoryState(HomeCategory.FOLLOW) {
                applyHomeFeedLoadFailure(it, isLoadMore, error.message ?: w11HomeStr(R.string.w11_follow_feed_load_failed, "加载关注内容失败"))
            }
            return null
        }
        val feed = response.feed
        fun currentVideos() = _uiState.value.categoryStates.getValue(HomeCategory.FOLLOW).videos
        var base: kotlinx.collections.immutable.ImmutableList<VideoItem>
        var blocked: Set<Long>
        var merge: HomeFollowFeedMerge
        do {
            base = currentVideos()
            blocked = blockedMids
            merge = withContext(Dispatchers.Default) {
                mergeHomeFollowFeed(
                    currentVideos = base,
                    incomingVideos = mapHomeFollowDynamicItemsToVideos(feed.items, emptySet()),
                    isLoadMore = isLoadMore,
                    incrementalRefreshEnabled = incrementalRefresh,
                    usedUpdateBaseline = feed.usedUpdateBaseline,
                    forceReplace = response.forceReplace,
                    requestVideos = requestVideos,
                )
            }
            ensureAccountCurrent(identity)
        } while (currentVideos() !== base || blockedMids !== blocked)
        // 从身份检查到分页与列表提交之间不挂起，避免覆盖后台计算期间的列表或屏蔽变更。
        if (!isLoadMore && !merge.canPrepend && !response.forceReplace && feed.nextOffset.isNotBlank()) {
            followFeedSource.syncPagination(feed)
        }
        val hasMore = if (!isLoadMore && !merge.canPrepend && !response.forceReplace) {
            feed.hasMore
        } else followFeedSource.hasMore()
        updateCategoryState(HomeCategory.FOLLOW) {
            it.copy(
                videos = merge.videos,
                liveRooms = emptyList<LiveRoom>().toImmutableList(),
                isLoading = false,
                error = if (!isLoadMore && merge.videos.isEmpty()) w11HomeStr(R.string.w11_follow_feed_empty, "暂无关注动态，请先关注一些UP主") else null,
                hasMore = hasMore,
            )
        }
        committedFollowPagination = com.android.purebilibili.data.repository.DynamicRepository.snapshotPagination(
            com.android.purebilibili.data.repository.DynamicFeedScope.HOME_FOLLOW, "video",
        )
        return if (response.forceReplace || (isManualRefresh && !isLoadMore)) {
            resolveHomeFollowRefreshNewItemsCount(
                usedUpdateBaseline = response.forceReplace || feed.usedUpdateBaseline,
                apiUpdateNum = response.refreshUpdateNum,
                insertedVideoCount = if (response.forceReplace) response.refreshUpdateNum else merge.insertedCount,
            )
        } else null
    }

    //  提取用户信息获取逻辑
    private suspend fun fetchUserInfo() {
        val identity = accountRequests.identity
        ensureAccountCurrent(identity)
        val navResult = VideoRepository.getNavInfo()
        ensureAccountCurrent(identity)
        navResult.onSuccess { navData ->
            val resolvedMid = navData.mid.takeIf { navData.isLogin && it > 0L }
            if (identity.mid != resolvedMid) {
                // MID discovery changes identity; publish outside the scope it will cancel.
                // The observer reloads once with that identity; equal MIDs never emit again.
                viewModelScope.launch {
                    if (accountRequests.isCurrent(identity)) {
                        TokenManager.saveMid(getApplication(), resolvedMid ?: 0L, identity)
                    }
                }
                return@onSuccess
            }
            if (navData.isLogin) {
                val isVip = navData.vip.status == 1
                com.android.purebilibili.core.store.TokenManager.isVipCache = isVip
                com.android.purebilibili.core.util.AnalyticsHelper.syncUserContext(
                    mid = navData.mid,
                    isVip = isVip,
                    privacyModeEnabled = com.android.purebilibili.core.store.SettingsManager
                        .isPrivacyModeEnabledSync(getApplication())
                )
                val resolvedUserState = UserState(
                    isLogin = true,
                    face = navData.face,
                    name = navData.uname,
                    mid = navData.mid,
                    level = navData.level_info.current_level,
                    isSeniorMember = navData.is_senior_member == 1,
                    currentLevelMinExp = navData.level_info.current_min ?: 0,
                    currentLevelExp = navData.level_info.current_exp ?: 0,
                    nextLevelExp = navData.level_info.next_exp ?: 0,
                    coin = navData.money,
                    bcoin = navData.wallet.bcoin_balance,
                    isVip = isVip,
                    vipLabel = navData.vip.label.text.orEmpty(),
                    vipType = navData.vip.type,
                    officialVerifyType = navData.officialVerify.type,
                )
                _uiState.update { it.copy(user = resolvedUserState) }
                refreshMessageUnreadInBackground()
                
                //  获取关注列表（异步，不阻塞主流程）
                fetchFollowingList(navData.mid)
            } else {
                messageUnreadRefreshJob?.cancel()
                messageUnreadRefreshJob = null
                com.android.purebilibili.core.store.TokenManager.isVipCache = false
                com.android.purebilibili.core.util.AnalyticsHelper.syncUserContext(
                    mid = null,
                    isVip = false,
                    privacyModeEnabled = com.android.purebilibili.core.store.SettingsManager
                        .isPrivacyModeEnabledSync(getApplication())
                )
                val loggedOutUser = UserState(isLogin = false)
                val emptyFollowing = emptySet<Long>().toImmutableSet()
                _uiState.update {
                    it.copy(
                        user = loggedOutUser,
                        followingMids = emptyFollowing,
                        messageUnreadCount = 0
                    )
                }
            }
        }
    }
    
    //  获取关注列表（并行分页获取，支持更多关注，带本地缓存）
    private suspend fun fetchFollowingList(mid: Long) {
        val identity = accountRequests.identity
        ensureAccountCurrent(identity)
        if (identity.mid != mid) return
        val context = getApplication<android.app.Application>()
        val cacheKey = "following_mids_$mid"
        // 旧版时间戳可能对应缺页数据，仅复用旧名单作失败时的显示回退。
        val cacheTimeKey = "following_complete_time_$mid"
        val immutableMids = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val prefs = context.getSharedPreferences("following_cache", android.content.Context.MODE_PRIVATE)
            val cached = prefs.getStringSet(cacheKey, null)?.mapNotNull { it.toLongOrNull() }?.toSet()
            val age = System.currentTimeMillis() - prefs.getLong(cacheTimeKey, 0L)
            if (cached != null && age in 0L until 3_600_000L) return@withContext cached.toImmutableSet()

            val result = com.android.purebilibili.data.repository.fetchFollowingMidsPaged(
                ensureSessionValid = { ensureAccountCurrent(identity) },
                fetchPage = { page ->
                    try {
                        val response = com.android.purebilibili.core.network.NetworkModule.api.getFollowings(mid, page, 50)
                        response.data?.takeIf { response.code == 0 }?.let { data ->
                            com.android.purebilibili.data.repository.FollowingPageResult(
                                mids = data.list.orEmpty().map { it.mid },
                                total = data.total,
                            )
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        Logger.e("HomeVM", "Failed to load following page $page", error)
                        null
                    }
                },
            )
            if (result.complete) {
                val stored = result.mids.map { it.toString() }.toSet()
                ensureAccountCurrent(identity)
                prefs.edit()
                    .putStringSet(cacheKey, stored)
                    .putLong(cacheTimeKey, System.currentTimeMillis())
                    .apply()
                result.mids.toImmutableSet()
            } else {
                (cached.orEmpty() + result.mids).takeIf { it.isNotEmpty() }?.toImmutableSet()
            }
        } ?: return
        ensureAccountCurrent(identity)
        _uiState.update { it.copy(followingMids = immutableMids) }
    }

    // [Feature] Preview Video URL logic
    suspend fun getPreviewVideoUrl(bvid: String, cid: Long): String? {
        return try {
            com.android.purebilibili.data.repository.VideoRepository.getPreviewVideoUrl(bvid, cid)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun currentRecommendDedupeAccountKey(): String =
        TokenManager.midCache?.takeIf { it > 0L }?.toString() ?: "guest"

    override fun onCleared() {
        backgroundCategoryTrimJob?.cancel()
        com.android.purebilibili.core.lifecycle.BackgroundManager.removeListener(backgroundCategoryTrimListener)
        super.onCleared()
    }
}

internal fun trimInactiveHomeCategoryStatesForBackground(state: HomeUiState): HomeUiState {
    var changed = false
    val trimmedCategories = state.categoryStates.mapValues { (category, content) ->
        if (category == state.currentCategory || content.isEffectivelyEmptyForBackgroundTrim()) {
            content
        } else {
            changed = true
            CategoryContent()
        }
    }
    val trimmedPopular = state.popularCategoryStates.mapValues { (subCategory, content) ->
        val keepActivePopular = state.currentCategory == HomeCategory.POPULAR &&
            subCategory == state.popularSubCategory
        if (keepActivePopular || content.isEffectivelyEmptyForBackgroundTrim()) {
            content
        } else {
            changed = true
            CategoryContent()
        }
    }
    return if (changed) {
        state.copy(
            categoryStates = trimmedCategories.toImmutableMap(),
            popularCategoryStates = trimmedPopular.toImmutableMap(),
        )
    } else {
        state
    }
}

private fun CategoryContent.isEffectivelyEmptyForBackgroundTrim(): Boolean =
    videos.isEmpty() && liveRooms.isEmpty() && followedLiveRooms.isEmpty() && !isLoading && error == null
