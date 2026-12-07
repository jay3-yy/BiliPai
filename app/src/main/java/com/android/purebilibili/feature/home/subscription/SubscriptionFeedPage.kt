package com.android.purebilibili.feature.home.subscription

import com.android.purebilibili.app.rememberStatusBarLazyListState

import com.android.purebilibili.app.StatusBarScrollToTopHandler
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.feature.home.collectAsHomeFeedState
import com.android.purebilibili.core.ui.motion.AppMotionEasing
import com.android.purebilibili.core.ui.AppContentColors

import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.SharedTransitionScope.OverlayClip
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import android.os.Build
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import com.android.purebilibili.core.ui.components.appHorizontalScroll as horizontalScroll
import com.android.purebilibili.core.ui.common.AppSelectionContainer as SelectionContainer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items as lazyListItems
import androidx.compose.foundation.lazy.itemsIndexed as lazyListItemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import com.android.purebilibili.core.ui.components.AppLazyVerticalStaggeredGrid as LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.items
import com.android.purebilibili.core.ui.rememberCompatibleStaggeredGridState
import com.android.purebilibili.core.util.animateScrollToTop
import com.android.purebilibili.core.util.Logger
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.WatchLater
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.outlined.WatchLater
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.Text
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.plugin.feed.FeedBlock
import com.android.purebilibili.core.plugin.feed.ArticleBookmarkStore
import com.android.purebilibili.core.plugin.feed.ArticleNoteStore
import com.android.purebilibili.core.plugin.feed.SavedArticleBookmark
import com.android.purebilibili.core.plugin.feed.SavedArticleNote
import com.android.purebilibili.core.plugin.feed.FeedInline
import com.android.purebilibili.core.plugin.feed.FeedSourceError
import com.android.purebilibili.core.plugin.feed.ParsedFeedItem
import com.android.purebilibili.core.plugin.feed.FeedSource
import com.android.purebilibili.core.plugin.feed.FeedReadingStore
import com.android.purebilibili.core.plugin.feed.FeedConditionalStore
import com.android.purebilibili.core.plugin.feed.SubscriptionFeedStore
import com.android.purebilibili.core.plugin.feed.feedItemKey
import com.android.purebilibili.core.plugin.feed.mergeCachedFeedItems
import com.android.purebilibili.core.plugin.feed.cleanFeedSummary
import com.android.purebilibili.core.plugin.feed.feedBodyNeedsRemoteFetch
import com.android.purebilibili.core.plugin.feed.isHttpFeedUrl
import com.android.purebilibili.core.plugin.feed.fetchArticleHtml
import com.android.purebilibili.core.plugin.feed.loadEnabledFeedSources
import com.android.purebilibili.core.plugin.feed.loadFeedSources
import com.android.purebilibili.core.plugin.feed.parseFeedHtml
import com.android.purebilibili.core.plugin.feed.resolveSubscriptionCandidate
import com.android.purebilibili.core.plugin.feed.stabilizeFeedOrder
import com.android.purebilibili.core.plugin.feed.feedPlainText
import com.android.purebilibili.feature.video.note.VideoNoteContentCodec
import com.android.purebilibili.feature.video.note.VideoNoteEditorDocument
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.HomeWallpaperEffectMode
import com.android.purebilibili.core.ui.LocalBottomBarContentPadding
import com.android.purebilibili.core.ui.LocalBottomBarVisible
import com.android.purebilibili.core.ui.LocalSetBottomBarVisible
import com.android.purebilibili.core.ui.LocalGlobalWallpaperBackdropVisible
import com.android.purebilibili.feature.home.HomeCardWallpaperSurfaceMode
import com.android.purebilibili.feature.home.HomeWallpaperBackdrop
import com.android.purebilibili.feature.home.LocalHomeWallpaperBackdrop
import com.android.purebilibili.feature.home.LocalHomeWallpaperBackdropReady
import com.android.purebilibili.feature.home.LocalHomeWallpaperIsStatic
import com.android.purebilibili.feature.home.resolveHomeCardWallpaperSurfaceMode
import com.android.purebilibili.feature.home.resolveHomeWallpaperBackdropAppearance
import com.android.purebilibili.feature.home.resolveHomeWallpaperUri
import com.android.purebilibili.core.ui.AppShapes
import top.yukonga.miuix.kmp.blur.Backdrop as MiuixBackdrop
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.drawBackdrop
import com.android.purebilibili.core.ui.AdaptivePullToRefreshBox
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.AppTopBar
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.ImmersiveAppScaffold
import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.android.purebilibili.core.ui.components.AppAssistChip
import com.android.purebilibili.core.ui.components.AppDropdownMenu
import com.android.purebilibili.core.ui.components.AppDropdownMenuItem
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppGlassMenuAnchor
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced
import com.android.purebilibili.core.ui.skeleton.ContentSkeletonBlock
import com.android.purebilibili.core.ui.skeleton.rememberContentSkeletonBlockColor
import com.android.purebilibili.core.ui.skeleton.rememberContentSkeletonPulseState
import com.android.purebilibili.feature.dynamic.components.ImagePreviewDialog
import com.android.purebilibili.feature.dynamic.components.isImagePreviewSourceHidden
import com.android.purebilibili.feature.dynamic.components.imagePreviewSourceBounds
import com.android.purebilibili.feature.dynamic.components.rememberImagePreviewSourceRect
import com.android.purebilibili.feature.dynamic.components.prepareImagePreviewSourceTransition
import com.android.purebilibili.feature.home.homeFeedPinchZoom
import java.time.Instant
import java.time.ZoneId
import com.android.purebilibili.core.ui.AppStatusPillAction
import com.android.purebilibili.core.ui.AppStatusPillBus

/** revision 触发的非手动刷新最小联网间隔；间隔内只重读本地缓存。 */
private const val MIN_NETWORK_REFRESH_INTERVAL_MS = 8_000L

@Immutable
data class SubscriptionFeedToolbarState(
    val loading: Boolean = false,
    val refreshProgress: Pair<Int, Int>? = null,
    val visibleUnreadCount: Int = 0,
    val savedNotesCount: Int = 0,
)

@Composable
@OptIn(ExperimentalSharedTransitionApi::class)
fun SubscriptionFeedPage(
    contentPadding: PaddingValues,
    articleContentPadding: PaddingValues = contentPadding,
    scrollToTopRequestId: Int,
    listState: LazyStaggeredGridState = rememberCompatibleStaggeredGridState(),
    gridColumns: Int = 1,
    pinchEnabled: Boolean = false,
    pinchBounds: IntRange = 1..1,
    onColumnsChange: (Int) -> Unit = {},
    onPinchEnd: (Int) -> Unit = {},
    onArticleOpenChanged: (Boolean) -> Unit = {},
    onArticleScrollInProgressChanged: (Boolean) -> Unit = {},
    onOpenPluginSettings: () -> Unit = {},
    /** 下拉中、请求中、回弹中任一阶段为 true，供首页顶栏在刷新会话期间保持展开。 */
    onRefreshInteractionActiveChanged: (Boolean) -> Unit = {},
    pageActive: Boolean = true,
    externalToolbarEnabled: Boolean = false,
    externalSearchExpanded: Boolean = false,
    onExternalSearchExpandedChange: (Boolean) -> Unit = {},
    externalRefreshRequestId: Int = 0,
    externalQuickAddRequestId: Int = 0,
    externalNotesRequestId: Int = 0,
    externalMarkAllReadRequestId: Int = 0,
    onToolbarStateChanged: (SubscriptionFeedToolbarState) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val subscriptionRevision by SubscriptionFeedStore.revision
        .collectAsHomeFeedState(pageActive)
    val noteRevision by ArticleNoteStore.revision.collectAsStateWithLifecycle()
    val bookmarkRevision by ArticleBookmarkStore.revision.collectAsStateWithLifecycle()
    var sources by remember { mutableStateOf<List<FeedSource>>(emptyList()) }
    var items by remember { mutableStateOf<List<ParsedFeedItem>>(emptyList()) }
    var readKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var cachedBodies by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var savedNotes by remember { mutableStateOf<List<SavedArticleNote>>(emptyList()) }
    var bookmarks by remember { mutableStateOf<List<SavedArticleBookmark>>(emptyList()) }
    var collectionFilter by remember { mutableStateOf(SubscriptionFeedCollectionFilter.ALL) }
    var internalSearchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val searchExpanded = if (externalToolbarEnabled) externalSearchExpanded else internalSearchExpanded
    val setSearchExpanded: (Boolean) -> Unit = { expanded ->
        if (externalToolbarEnabled) {
            onExternalSearchExpandedChange(expanded)
        } else {
            internalSearchExpanded = expanded
        }
        if (!expanded) searchQuery = ""
    }
    LaunchedEffect(externalToolbarEnabled, externalSearchExpanded) {
        if (externalToolbarEnabled && !externalSearchExpanded) {
            searchQuery = ""
        }
    }
    var selectedSourceId by remember { mutableStateOf<String?>(null) }
    var selectedGroup by remember { mutableStateOf<String?>(null) }
    var opened by remember { mutableStateOf<ParsedFeedItem?>(null) }
    var previewImages by remember { mutableStateOf<List<String>>(emptyList()) }
    var previewIndex by remember { mutableIntStateOf(0) }
    var previewSourceRect by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var previewSourceRects by remember { mutableStateOf<Map<Int, androidx.compose.ui.geometry.Rect>>(emptyMap()) }
    var webUrl by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var quickAddVisible by remember { mutableStateOf(false) }
    var notesSheetVisible by remember { mutableStateOf(false) }

    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    // 提升到文章分支之外：文章打开导致刷新容器离场时也能把会话结束上报给顶栏。
    // 通过 snapshotFlow 订阅而非在组合阶段直读 distanceFraction，避免下拉每帧触发整页重组。
    val pullRefreshState = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
    val latestOnRefreshInteractionActiveChanged by rememberUpdatedState(onRefreshInteractionActiveChanged)
    val latestLoading by rememberUpdatedState(loading)
    LaunchedEffect(pullRefreshState) {
        snapshotFlow {
            latestLoading || pullRefreshState.distanceFraction > 0f || pullRefreshState.isAnimating
        }
            .distinctUntilChanged()
            .collect { active -> latestOnRefreshInteractionActiveChanged(active) }
    }
    DisposableEffect(Unit) {
        onDispose { latestOnRefreshInteractionActiveChanged(false) }
    }
    val transitionState = remember { SeekableTransitionState<ParsedFeedItem?>(null) }
    val transitionSessionToken = remember { LongArray(1) }
    val isArticleOpen = opened != null || transitionState.currentState != null || transitionState.targetState != null

    BackHandler(enabled = pageActive && searchExpanded && !isArticleOpen) {
        setSearchExpanded(false)
    }

    LaunchedEffect(noteRevision) {
        savedNotes = ArticleNoteStore.listAsync(context)
    }
    LaunchedEffect(bookmarkRevision) {
        bookmarks = ArticleBookmarkStore.listAsync(context)
    }
    LaunchedEffect(isArticleOpen) {
        onArticleOpenChanged(isArticleOpen)
    }
    DisposableEffect(Unit) {
        onDispose { onArticleOpenChanged(false) }
    }
    val predictiveBackEnabled = com.android.purebilibili.core.ui.LocalPredictiveBackGestureEnabled.current
    PredictiveBackHandler(enabled = pageActive && isArticleOpen) { progress ->
        val gestureToken = ++transitionSessionToken[0]
        var lastFraction = 0f
        try {
            progress.collect { event ->
                if (!predictiveBackEnabled || transitionSessionToken[0] != gestureToken) return@collect
                lastFraction = event.progress.coerceIn(0f, 1f)
                transitionState.seekTo(
                    fraction = lastFraction,
                    targetState = null
                )
            }
            if (transitionSessionToken[0] == gestureToken) {
                val remainingMs = ((1f - lastFraction) * 360).toInt().coerceIn(100, 360)
                transitionState.animateTo(
                    targetState = null,
                    animationSpec = tween(remainingMs, easing = LinearEasing)
                )
                if (transitionSessionToken[0] == gestureToken) opened = null
            }
        } catch (cancelled: CancellationException) {
            val currentOpened = opened
            if (currentOpened != null && transitionSessionToken[0] == gestureToken) {
                withContext(NonCancellable) {
                    if (lastFraction > 0.001f) {
                        val startFraction = lastFraction
                        val durationMs = (startFraction * 200).toInt().coerceIn(50, 180)
                        // Rewind the same transition so cancellation cannot start a second
                        // page movement. Conflate frames while the suspending seek catches up.
                        channelFlow {
                            animate(
                                initialValue = startFraction,
                                targetValue = 0f,
                                animationSpec = tween(durationMs, easing = AppMotionEasing.M1Standard),
                            ) { fraction, _ -> trySend(fraction) }
                        }.conflate().collect { fraction ->
                            if (transitionSessionToken[0] == gestureToken && opened == currentOpened) {
                                transitionState.seekTo(fraction = fraction, targetState = null)
                            }
                        }
                    }
                    if (transitionSessionToken[0] == gestureToken && opened == currentOpened) {
                        transitionState.seekTo(fraction = 0f, targetState = null)
                        transitionState.snapTo(currentOpened)
                    }
                }
            }
            throw cancelled
        }
    }
    var reloadToken by remember { mutableIntStateOf(0) }
    var refreshErrors by remember { mutableStateOf<List<String>>(emptyList()) }
    var failedSourceErrors by remember { mutableStateOf<List<FeedSourceError>>(emptyList()) }
    var refreshProgress by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var lastNetworkFetchAt by remember { mutableLongStateOf(0L) }
    var lastFetchReloadToken by remember { mutableIntStateOf(-1) }

    LaunchedEffect(scrollToTopRequestId) {
        if (pageActive && scrollToTopRequestId > 0 && !isArticleOpen) listState.animateScrollToTop()
    }
    var filterScrollInitialized by remember { mutableStateOf(false) }
    LaunchedEffect(collectionFilter, selectedGroup, selectedSourceId) {
        if (!filterScrollInitialized) {
            filterScrollInitialized = true
            return@LaunchedEffect
        }
        if (!isArticleOpen && (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0)) {
            listState.scrollToItem(0)
        }
    }
    suspend fun mergeAndPublishFeedItems(
        cached: List<ParsedFeedItem>,
        fresh: List<ParsedFeedItem>,
        enabledIds: Set<String>,
    ): List<ParsedFeedItem> {
        val previous = items
        val (sorted, stabilized) = withContext(Dispatchers.Default) {
            val merged = mergeCachedFeedItems(cached, fresh, enabledIds)
            merged to stabilizeFeedOrder(previous, merged, preserveVisibleOrder = true)
        }
        // The reader can cross the top while the background merge is running.
        val preserveOrder = listState.isScrollInProgress ||
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0
        items = if (preserveOrder) stabilized else sorted
        return sorted
    }

    LaunchedEffect(reloadToken, subscriptionRevision, pageActive) {
        if (!pageActive) return@LaunchedEffect
        loading = true
        var incrementalMergeJob: kotlinx.coroutines.Job? = null
        try {
            val loadedSources = withContext(Dispatchers.IO) { loadEnabledFeedSources(context) }
            sources = loadedSources
            val groupNames = loadedSources.map { it.group }.filter { it.isNotBlank() }.distinct()
            val activeGroup = selectedGroup
            if (activeGroup != null && activeGroup.isNotEmpty() && activeGroup !in groupNames) {
                selectedGroup = null
            }
            if (selectedSourceId != null && loadedSources.none { it.id == selectedSourceId }) {
                selectedSourceId = null
            }
            val cache = FeedReadingStore.load(context)
            readKeys = cache.readKeys.toSet()
            cachedBodies = cache.fullBodies
            val enabledIds = loadedSources.map { it.id }.toSet()
            mergeAndPublishFeedItems(cache.items, emptyList(), enabledIds)
            // 手动下拉始终联网；revision 触发（如设置里切换开关）在最小间隔内只重读本地缓存，
            // 避免每次开关订阅都全量请求所有源。
            val manualRefresh = reloadToken != lastFetchReloadToken
            val shouldFetchNetwork = loadedSources.isNotEmpty() && (
                manualRefresh ||
                    items.isEmpty() ||
                    System.currentTimeMillis() - lastNetworkFetchAt >= MIN_NETWORK_REFRESH_INTERVAL_MS
                )
            if (!shouldFetchNetwork) return@LaunchedEffect
            refreshProgress = 0 to loadedSources.size
            val snapshot = loadFeedSources(loadedSources, FeedConditionalStore.load(context)) { update ->
                refreshProgress = update.completedSources to update.totalSources
                if (!update.itemsChanged) return@loadFeedSources
                incrementalMergeJob?.cancel()
                incrementalMergeJob = launch {
                    mergeAndPublishFeedItems(cache.items, update.items, enabledIds)
                }
            }
            incrementalMergeJob?.cancel()
            refreshProgress = snapshot.completedSources to snapshot.totalSources
            val merged = mergeAndPublishFeedItems(cache.items, snapshot.items, enabledIds)
            refreshErrors = snapshot.errors
            failedSourceErrors = snapshot.sourceErrors
            snapshot.errors.forEach { Logger.w("SubscriptionFeed", it) }
            runCatching { FeedReadingStore.saveItems(context, merged) }
                .onFailure { Logger.w("SubscriptionFeed", "本地缓存保存失败: ${it.message}") }
            if (snapshot.validators.isNotEmpty()) {
                runCatching { FeedConditionalStore.update(context, snapshot.validators) }
                    .onFailure { Logger.w("SubscriptionFeed", "刷新状态保存失败: ${it.message}") }
            }
            // 离页取消的请求不算完成，重新可见时仍可继续本轮刷新。
            lastFetchReloadToken = reloadToken
            lastNetworkFetchAt = System.currentTimeMillis()
        } catch (failure: CancellationException) {
            incrementalMergeJob?.cancel()
            throw failure
        } catch (failure: Exception) {
            Logger.w("SubscriptionFeed", "刷新失败，保留已显示内容: ${failure.message}")
        } finally {
            incrementalMergeJob?.cancel()
            loading = false
        }
    }

    val openArticle: (ParsedFeedItem, Boolean) -> Unit = { item, animateTransition ->
        ++transitionSessionToken[0]
        opened = item
        val key = feedItemKey(item)
        readKeys = readKeys + key
        scope.launch {
            runCatching { FeedReadingStore.recordRead(context, key) }
                .onFailure { Logger.w("SubscriptionFeed", "阅读状态保存失败: ${it.message}") }
        }
        scope.launch {
            if (animateTransition) {
                transitionState.animateTo(
                    targetState = item,
                    animationSpec = tween(360, easing = LinearEasing)
                )
            } else {
                transitionState.snapTo(item)
            }
        }
    }

    val setItemRead: (ParsedFeedItem, Boolean) -> Unit = { item, read ->
        val key = feedItemKey(item)
        readKeys = if (read) readKeys + key else readKeys - key
        scope.launch {
            runCatching {
                if (read) FeedReadingStore.recordRead(context, key)
                else FeedReadingStore.setRead(context, key, false)
            }.onFailure { Logger.w("SubscriptionFeed", "阅读状态保存失败: ${it.message}") }
        }
    }

    val retryFailedSources: () -> Unit = {
        val failedIds = failedSourceErrors.mapTo(HashSet()) { it.sourceId }
        val targets = sources.filter { it.id in failedIds }
        if (targets.isNotEmpty() && !loading) {
            scope.launch {
                loading = true
                try {
                    refreshProgress = 0 to targets.size
                    val enabledIds = sources.map { it.id }.toSet()
                    val snapshot = loadFeedSources(targets, FeedConditionalStore.load(context)) { update ->
                        refreshProgress = update.completedSources to update.totalSources
                    }
                    val merged = mergeAndPublishFeedItems(items, snapshot.items, enabledIds)
                    refreshErrors = snapshot.errors
                    failedSourceErrors = snapshot.sourceErrors
                    runCatching { FeedReadingStore.saveItems(context, merged) }
                    if (snapshot.validators.isNotEmpty()) {
                        runCatching { FeedConditionalStore.update(context, snapshot.validators) }
                    }
                } catch (failure: CancellationException) {
                    throw failure
                } catch (failure: Exception) {
                    Logger.w("SubscriptionFeed", "单源重试失败: ${failure.message}")
                } finally {
                    loading = false
                }
            }
        }
    }

    val openedKey = opened?.let(::feedItemKey)
    val favoriteKeys = remember(bookmarks) {
        bookmarks.filter { it.isFavorite }.mapTo(HashSet()) { it.key }
    }
    val readLaterKeys = remember(bookmarks) {
        bookmarks.filter { it.isReadLater }.mapTo(HashSet()) { it.key }
    }
    val bookmarkedBodies = remember(bookmarks) {
        bookmarks.mapNotNull { entry -> entry.fullBodyHtml?.let { entry.key to it } }.toMap()
    }
    val filterCounts = remember(sources, items, readKeys, bookmarks) {
        computeSubscriptionUnreadCounts(sources, items, readKeys, bookmarks)
    }
    val notedLinks = remember(savedNotes) { savedNotes.mapTo(HashSet()) { it.link } }
    val baseItems = remember(items, bookmarks, collectionFilter) {
        resolveSubscriptionCollectionItems(items, bookmarks, collectionFilter)
    }
    val visibleItems = remember(
        baseItems,
        sources,
        selectedGroup,
        selectedSourceId,
        collectionFilter,
        searchQuery,
        readKeys,
        openedKey,
    ) {
        filterSubscriptionFeedItems(
            items = baseItems,
            sources = sources,
            selectedGroup = selectedGroup,
            selectedSourceId = selectedSourceId,
            unreadOnly = collectionFilter == SubscriptionFeedCollectionFilter.UNREAD,
            searchQuery = searchQuery,
            readKeys = readKeys,
            openedKey = openedKey,
        )
    }
    fun toggleFavoriteAction(target: ParsedFeedItem) {
        val key = feedItemKey(target)
        val wasFavorite = key in favoriteKeys
        scope.launch {
            runCatching {
                ArticleBookmarkStore.toggleFavorite(
                    context = context,
                    item = target,
                    fullBodyHtml = cachedBodies[key] ?: bookmarkedBodies[key],
                )
            }.onSuccess {
                AppStatusPillBus.showOrToast(
                    context = context,
                    message = if (wasFavorite) "已取消收藏" else "已收藏文章",
                    action = if (wasFavorite) {
                        AppStatusPillAction("撤销") { toggleFavoriteAction(target) }
                    } else null,
                    replaceKey = "sub_favorite_$key",
                )
            }.onFailure {
                Logger.w("SubscriptionFeed", "收藏操作失败: ${it.message}")
            }
        }
    }
    val toggleFavorite: (ParsedFeedItem) -> Unit = ::toggleFavoriteAction
    fun toggleReadLaterAction(target: ParsedFeedItem) {
        val key = feedItemKey(target)
        val wasReadLater = key in readLaterKeys
        scope.launch {
            runCatching {
                ArticleBookmarkStore.toggleReadLater(
                    context = context,
                    item = target,
                    fullBodyHtml = cachedBodies[key] ?: bookmarkedBodies[key],
                )
            }.onSuccess {
                AppStatusPillBus.showOrToast(
                    context = context,
                    message = if (wasReadLater) "已移出稍后读" else "已加入稍后读",
                    action = if (wasReadLater) {
                        AppStatusPillAction("撤销") { toggleReadLaterAction(target) }
                    } else null,
                    replaceKey = "sub_read_later_$key",
                )
            }.onFailure {
                Logger.w("SubscriptionFeed", "稍后读操作失败: ${it.message}")
            }
        }
    }
    val toggleReadLater: (ParsedFeedItem) -> Unit = ::toggleReadLaterAction
    val markVisibleRead: () -> Unit = {
        val unreadTargets = visibleItems.filter { feedItemKey(it) !in readKeys }
        if (unreadTargets.isNotEmpty()) {
            readKeys = readKeys + unreadTargets.map(::feedItemKey)
            scope.launch {
                runCatching { FeedReadingStore.markAllRead(context, unreadTargets) }
                    .onFailure { Logger.w("SubscriptionFeed", "批量标已读失败: ${it.message}") }
            }
            AppStatusPillBus.showOrToast(
                context,
                "已将 ${unreadTargets.size} 篇文章标为已读",
            )
        }
    }
    val visibleUnreadCount = remember(visibleItems, readKeys) {
        visibleItems.count { feedItemKey(it) !in readKeys }
    }
    val latestOnToolbarStateChanged by rememberUpdatedState(onToolbarStateChanged)
    LaunchedEffect(loading, refreshProgress, visibleUnreadCount, savedNotes.size) {
        latestOnToolbarStateChanged(
            SubscriptionFeedToolbarState(
                loading = loading,
                refreshProgress = refreshProgress,
                visibleUnreadCount = visibleUnreadCount,
                savedNotesCount = savedNotes.size,
            )
        )
    }
    var lastExternalRefreshId by remember { mutableIntStateOf(externalRefreshRequestId) }
    LaunchedEffect(externalRefreshRequestId) {
        if (externalRefreshRequestId != lastExternalRefreshId) {
            lastExternalRefreshId = externalRefreshRequestId
            reloadToken += 1
        }
    }
    var lastExternalQuickAddId by remember { mutableIntStateOf(externalQuickAddRequestId) }
    LaunchedEffect(externalQuickAddRequestId) {
        if (externalQuickAddRequestId != lastExternalQuickAddId) {
            lastExternalQuickAddId = externalQuickAddRequestId
            quickAddVisible = true
        }
    }
    var lastExternalNotesId by remember { mutableIntStateOf(externalNotesRequestId) }
    LaunchedEffect(externalNotesRequestId) {
        if (externalNotesRequestId != lastExternalNotesId) {
            lastExternalNotesId = externalNotesRequestId
            notesSheetVisible = true
        }
    }
    var lastExternalMarkAllReadId by remember { mutableIntStateOf(externalMarkAllReadRequestId) }
    LaunchedEffect(externalMarkAllReadRequestId) {
        if (externalMarkAllReadRequestId != lastExternalMarkAllReadId) {
            lastExternalMarkAllReadId = externalMarkAllReadRequestId
            markVisibleRead()
        }
    }
    SharedTransitionLayout(modifier = modifier.fillMaxSize()) {
        val transition = rememberTransition(transitionState, label = "subscription-article")
        transition.AnimatedContent(
            transitionSpec = {
                fadeIn(tween(360, easing = AppMotionEasing.M1Standard)) togetherWith
                    fadeOut(tween(360, easing = AppMotionEasing.M1Standard))
            },
            contentKey = { it?.let { "${it.sourceId}:${it.id}" } ?: "grid" },
            modifier = Modifier.fillMaxSize(),
        ) { article ->
            if (article != null) {
                val articleKey = feedItemKey(article)
                val articleIndex = remember(visibleItems, article) {
                    visibleItems.indexOfFirst { feedItemKey(it) == articleKey }
                }
                val previousArticle = if (articleIndex > 0) visibleItems[articleIndex - 1] else null
                val nextArticle = if (articleIndex in 0 until visibleItems.lastIndex) visibleItems[articleIndex + 1] else null
                SubscriptionArticleScreen(
                    item = article,
                    statusBarScrollEnabled = pageActive && opened?.let(::feedItemKey) == articleKey &&
                        webUrl == null && previewImages.isEmpty(),
                    onScrollInProgressChanged = onArticleScrollInProgressChanged,
                    scrollToTopRequestId = scrollToTopRequestId,
                    contentPadding = articleContentPadding,
                    cachedBody = cachedBodies[articleKey] ?: bookmarkedBodies[articleKey],
                    isRead = articleKey in readKeys,
                    isFavorite = articleKey in favoriteKeys,
                    isReadLater = articleKey in readLaterKeys,
                    previousItem = previousArticle,
                    nextItem = nextArticle,
                    onNavigateArticle = { target -> openArticle(target, false) },
                    onToggleFavorite = { toggleFavorite(article) },
                    onToggleReadLater = { toggleReadLater(article) },
                    onOpenUrl = { url -> webUrl = url },
                    onReadChange = { read -> setItemRead(article, read) },
                    onFullBody = { body ->
                        cachedBodies = cachedBodies + (articleKey to body)
                        scope.launch {
                            runCatching { FeedReadingStore.saveFullBody(context, articleKey, body) }
                                .onFailure { Logger.w("SubscriptionFeed", "正文缓存保存失败: ${it.message}") }
                            runCatching { ArticleBookmarkStore.updateFullBodyIfSaved(context, articleKey, body) }
                        }
                    },
                    onBack = {
                        val opToken = ++transitionSessionToken[0]
                        scope.launch {
                            transitionState.animateTo(
                                targetState = null,
                                animationSpec = tween(360, easing = LinearEasing)
                            )
                            if (transitionSessionToken[0] == opToken) opened = null
                        }
                    },
                    onOpenImages = { images, index, rect, rects ->
                        previewImages = images
                        previewIndex = index
                        previewSourceRect = rect
                        previewSourceRects = rects
                    },
                    sharedTransitionScope = this@SharedTransitionLayout,
                    animatedVisibilityScope = this,
                )
            } else {
                AdaptivePullToRefreshBox(
                    isRefreshing = loading,
                    onRefresh = { reloadToken += 1 },
                    state = pullRefreshState,
                    indicatorTopInset = contentPadding.calculateTopPadding(),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    SubscriptionFeedGrid(
                        sources = sources,
                        visibleItems = visibleItems,
                        visibleUnreadCount = visibleUnreadCount,
                        filterCounts = filterCounts,
                        notedLinks = notedLinks,
                        favoriteKeys = favoriteKeys,
                        readLaterKeys = readLaterKeys,
                        savedNotesCount = savedNotes.size,
                        loading = loading,
                        showInlineUtilityBar = !externalToolbarEnabled,
                        collectionFilter = collectionFilter,
                        onCollectionFilterChange = { collectionFilter = it },
                        searchExpanded = searchExpanded,
                        searchQuery = searchQuery,
                        onSearchExpandedChange = setSearchExpanded,
                        onSearchQueryChange = { searchQuery = it },
                        refreshErrors = refreshErrors,
                        canRetryFailedSources = failedSourceErrors.isNotEmpty(),
                        onRetryFailedSources = retryFailedSources,
                        onDismissRefreshErrors = {
                            refreshErrors = emptyList()
                            failedSourceErrors = emptyList()
                        },
                        refreshProgress = refreshProgress,
                        selectedGroup = selectedGroup,
                        onSelectGroup = { nextGroup ->
                            selectedGroup = nextGroup
                            if (nextGroup != null && selectedSourceId != null) {
                                val stillInGroup = sources.any { it.id == selectedSourceId && it.group == nextGroup }
                                if (!stillInGroup) selectedSourceId = null
                            }
                        },
                        readKeys = readKeys,
                        selectedSourceId = selectedSourceId,
                        onSelectSource = { selectedSourceId = it },
                        onRefresh = { reloadToken += 1 },
                        onMarkAllRead = markVisibleRead,
                        onOpenQuickAdd = { quickAddVisible = true },
                        onOpenNotesSheet = { notesSheetVisible = true },
                        onOpenPluginSettings = onOpenPluginSettings,
                        onOpen = { item -> openArticle(item, true) },
                        onSetItemRead = setItemRead,
                        onToggleFavorite = toggleFavorite,
                        onToggleReadLater = toggleReadLater,
                        onFilterBySource = { sourceId ->
                            selectedGroup = null
                            selectedSourceId = sourceId
                        },
                        onOpenUrl = { url -> webUrl = url },
                        contentPadding = contentPadding,
                        listState = listState,
                        gridColumns = gridColumns,
                        pinchEnabled = pinchEnabled,
                        pinchBounds = pinchBounds,
                        onColumnsChange = onColumnsChange,
                        onPinchEnd = onPinchEnd,
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = this@AnimatedContent,
                    )
                }
            }
        }
    }
    if (quickAddVisible) {
        QuickAddSubscriptionDialog(
            onDismiss = { quickAddVisible = false },
            onAdded = {
                quickAddVisible = false
                reloadToken += 1
            },
        )
    }
    if (notesSheetVisible) {
        SavedArticleNotesSheet(
            notes = savedNotes,
            onDismiss = { notesSheetVisible = false },
            onOpenNoteLink = { note ->
                notesSheetVisible = false
                val matched = items.firstOrNull { it.link == note.link }
                if (matched != null) {
                    openArticle(matched, true)
                } else if (isHttpFeedUrl(note.link)) {
                    webUrl = note.link
                }
            },
            onDeleteNote = { note ->
                scope.launch {
                    ArticleNoteStore.removeAsync(context, note.link)
                }
            },
        )
    }
    if (webUrl != null) {
        com.android.purebilibili.feature.web.WebViewScreen(
            url = webUrl.orEmpty(),
            statusBarOverlay = true,
            title = "原文",
            onBack = { webUrl = null },
        )
    }
    if (previewImages.isNotEmpty()) {
        ImagePreviewDialog(
            images = previewImages,
            publicContent = true,
            initialIndex = previewIndex.coerceIn(0, previewImages.lastIndex),
            sourceRect = previewSourceRect,
            sourceRects = previewSourceRects,
            // FeedArticleImage 用 MaterialTheme.shapes.medium 裁角，回位圆角保持一致
            sourceCornerRadiusDp = with(density) {
                (MaterialTheme.shapes.medium as? CornerBasedShape)?.topStart
                    ?.toPx(Size.Unspecified, this)?.toDp()?.value
            } ?: 12f,
            onDismiss = {
                previewImages = emptyList()
                previewSourceRects = emptyMap()
            },
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun SubscriptionFeedGrid(
    sources: List<FeedSource>,
    visibleItems: List<ParsedFeedItem>,
    visibleUnreadCount: Int,
    filterCounts: SubscriptionFeedFilterCounts,
    notedLinks: Set<String>,
    favoriteKeys: Set<String>,
    readLaterKeys: Set<String>,
    savedNotesCount: Int,
    loading: Boolean,
    showInlineUtilityBar: Boolean,
    collectionFilter: SubscriptionFeedCollectionFilter,
    onCollectionFilterChange: (SubscriptionFeedCollectionFilter) -> Unit,
    searchExpanded: Boolean,
    searchQuery: String,
    onSearchExpandedChange: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    refreshErrors: List<String>,
    canRetryFailedSources: Boolean,
    onRetryFailedSources: () -> Unit,
    onDismissRefreshErrors: () -> Unit,
    refreshProgress: Pair<Int, Int>?,
    selectedGroup: String?,
    onSelectGroup: (String?) -> Unit,
    readKeys: Set<String>,
    selectedSourceId: String?,
    onSelectSource: (String?) -> Unit,
    onRefresh: () -> Unit,
    onMarkAllRead: () -> Unit,
    onOpenQuickAdd: () -> Unit,
    onOpenNotesSheet: () -> Unit,
    onOpenPluginSettings: () -> Unit,
    onOpen: (ParsedFeedItem) -> Unit,
    onSetItemRead: (ParsedFeedItem, Boolean) -> Unit,
    onToggleFavorite: (ParsedFeedItem) -> Unit,
    onToggleReadLater: (ParsedFeedItem) -> Unit,
    onFilterBySource: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    contentPadding: PaddingValues,
    listState: LazyStaggeredGridState,
    gridColumns: Int,
    pinchEnabled: Boolean,
    pinchBounds: IntRange,
    onColumnsChange: (Int) -> Unit,
    onPinchEnd: (Int) -> Unit,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
) {
    val groupNames = remember(sources) {
        sources.map { it.group }.filter { it.isNotBlank() }.distinct()
    }
    val hasUngrouped = remember(sources) { sources.any { it.group.isBlank() } }
    val hasGroups = groupNames.isNotEmpty()
    val displayedSources = remember(sources, selectedGroup) {
        if (selectedGroup == null) sources else sources.filter { it.group == selectedGroup }
    }
    val selectedSourceTitle = remember(displayedSources, selectedSourceId) {
        displayedSources.firstOrNull { it.id == selectedSourceId }?.title
    }
    val cardFrost = rememberSubscriptionCardFrost()
    val showSkeleton = loading && visibleItems.isEmpty()
    val skeletonBlockColor = if (showSkeleton) {
        rememberContentSkeletonBlockColor(rememberContentSkeletonPulseState())
    } else null
    val haptics = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val searchFocusRequester = remember { FocusRequester() }
    LaunchedEffect(searchExpanded) {
        if (searchExpanded) {
            runCatching { searchFocusRequester.requestFocus() }
        } else {
            focusManager.clearFocus()
        }
    }
    var moreMenuExpanded by remember { mutableStateOf(false) }
    var groupMenuExpanded by remember { mutableStateOf(false) }
    var sourceMenuExpanded by remember { mutableStateOf(false) }

    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(gridColumns.coerceAtLeast(1)),
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .homeFeedPinchZoom(
                enabled = pinchEnabled,
                currentColumns = gridColumns.coerceAtLeast(1),
                bounds = pinchBounds,
                onColumnsChange = onColumnsChange,
                onGestureEnd = onPinchEnd,
            ),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalItemSpacing = 8.dp,
    ) {
        item(span = StaggeredGridItemSpan.FullLine, key = "subscription_filter_header", contentType = "subscription_filter_header") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (showInlineUtilityBar) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val progress = refreshProgress
                        AppText(
                            text = if (loading && progress != null && progress.second > 0) {
                                "刷新中 ${progress.first.coerceAtMost(progress.second)}/${progress.second}"
                            } else if (visibleItems.isNotEmpty()) {
                                "共 ${visibleItems.size} 篇"
                            } else {
                                "RSS 订阅"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = AppContentColors.secondaryText(),
                            modifier = Modifier.weight(1f),
                        )
                        AppIconButton(onClick = { onSearchExpandedChange(!searchExpanded) }) {
                            AppIcon(
                                if (searchExpanded) Icons.Outlined.Close else Icons.Outlined.Search,
                                contentDescription = if (searchExpanded) "关闭搜索" else "搜索订阅文章",
                            )
                        }
                        AppIconButton(onClick = onOpenQuickAdd) {
                            AppIcon(Icons.Outlined.Add, contentDescription = "添加订阅")
                        }
                        AppGlassMenuAnchor(onOpen = { moreMenuExpanded = true }) {
                            AppIconButton(onClick = { moreMenuExpanded = true }) {
                                AppIcon(Icons.Default.MoreVert, contentDescription = "订阅菜单")
                            }
                            AppDropdownMenu(
                                expanded = moreMenuExpanded,
                                onDismissRequest = { moreMenuExpanded = false },
                            ) {
                                AppDropdownMenuItem(
                                    text = { AppText(if (loading) "正在刷新…" else "刷新订阅") },
                                    leadingIcon = { AppIcon(Icons.Outlined.Refresh, contentDescription = null) },
                                    enabled = !loading,
                                    onClick = {
                                        moreMenuExpanded = false
                                        onRefresh()
                                    },
                                )
                                AppDropdownMenuItem(
                                    text = { AppText("全部标为已读（$visibleUnreadCount）") },
                                    leadingIcon = { AppIcon(Icons.Outlined.DoneAll, contentDescription = null) },
                                    enabled = visibleUnreadCount > 0,
                                    onClick = {
                                        moreMenuExpanded = false
                                        onMarkAllRead()
                                    },
                                )
                                AppDropdownMenuItem(
                                    text = {
                                        AppText(
                                            if (savedNotesCount > 0) "文章笔记（$savedNotesCount）" else "文章笔记"
                                        )
                                    },
                                    leadingIcon = { AppIcon(Icons.Outlined.EditNote, contentDescription = null) },
                                    onClick = {
                                        moreMenuExpanded = false
                                        onOpenNotesSheet()
                                    },
                                )
                                AppDropdownMenuItem(
                                    text = { AppText("快速添加订阅") },
                                    leadingIcon = { AppIcon(Icons.Outlined.Add, contentDescription = null) },
                                    onClick = {
                                        moreMenuExpanded = false
                                        onOpenQuickAdd()
                                    },
                                )
                                AppDropdownMenuItem(
                                    text = { AppText("管理全部订阅源") },
                                    leadingIcon = { AppIcon(Icons.Outlined.Extension, contentDescription = null) },
                                    onClick = {
                                        moreMenuExpanded = false
                                        onOpenPluginSettings()
                                    },
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppFilterChip(
                        selected = collectionFilter == SubscriptionFeedCollectionFilter.ALL,
                        onClick = {
                            if (collectionFilter != SubscriptionFeedCollectionFilter.ALL) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onCollectionFilterChange(SubscriptionFeedCollectionFilter.ALL)
                        },
                        label = { AppText("全部") },
                    )
                    val unreadSelected = collectionFilter == SubscriptionFeedCollectionFilter.UNREAD
                    AppFilterChip(
                        selected = unreadSelected,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCollectionFilterChange(
                                if (unreadSelected) SubscriptionFeedCollectionFilter.ALL
                                else SubscriptionFeedCollectionFilter.UNREAD
                            )
                        },
                        label = {
                            AppText(
                                if (filterCounts.totalUnread > 0) "未读 ${filterCounts.totalUnread}"
                                else "未读",
                            )
                        },
                    )
                    val readLaterSelected = collectionFilter == SubscriptionFeedCollectionFilter.READ_LATER
                    AppFilterChip(
                        selected = readLaterSelected,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCollectionFilterChange(
                                if (readLaterSelected) SubscriptionFeedCollectionFilter.ALL
                                else SubscriptionFeedCollectionFilter.READ_LATER
                            )
                        },
                        label = {
                            AppText(
                                if (filterCounts.readLaterCount > 0) "稍后读 ${filterCounts.readLaterCount}"
                                else "稍后读",
                            )
                        },
                    )
                    val favoritesSelected = collectionFilter == SubscriptionFeedCollectionFilter.FAVORITES
                    AppFilterChip(
                        selected = favoritesSelected,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCollectionFilterChange(
                                if (favoritesSelected) SubscriptionFeedCollectionFilter.ALL
                                else SubscriptionFeedCollectionFilter.FAVORITES
                            )
                        },
                        label = {
                            AppText(
                                if (filterCounts.favoritesCount > 0) "收藏 ${filterCounts.favoritesCount}"
                                else "收藏",
                            )
                        },
                    )
                }
                if (hasGroups || displayedSources.isNotEmpty() || (!showInlineUtilityBar && loading)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (hasGroups) {
                                AppGlassMenuAnchor(onOpen = { groupMenuExpanded = true }) {
                                    AppFilterChip(
                                        selected = selectedGroup != null,
                                        onClick = { groupMenuExpanded = true },
                                        label = {
                                            AppText(
                                                text = selectedGroup?.ifEmpty { "未分组" } ?: "全部分组",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.widthIn(max = 136.dp),
                                            )
                                        },
                                        trailingIcon = {
                                            AppIcon(
                                                Icons.Outlined.KeyboardArrowDown,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        },
                                    )
                                    AppDropdownMenu(
                                        expanded = groupMenuExpanded,
                                        onDismissRequest = { groupMenuExpanded = false },
                                    ) {
                                        AppDropdownMenuItem(
                                            text = { AppText("全部分组") },
                                            selected = selectedGroup == null,
                                            onClick = {
                                                groupMenuExpanded = false
                                                onSelectGroup(null)
                                            },
                                        )
                                        groupNames.forEach { group ->
                                            val groupUnread = filterCounts.unreadByGroup[group] ?: 0
                                            AppDropdownMenuItem(
                                                text = {
                                                    AppText(if (groupUnread > 0) "$group（$groupUnread）" else group)
                                                },
                                                selected = selectedGroup == group,
                                                onClick = {
                                                    groupMenuExpanded = false
                                                    onSelectGroup(if (selectedGroup == group) null else group)
                                                },
                                            )
                                        }
                                        if (hasUngrouped) {
                                            val ungroupedUnread = filterCounts.unreadByGroup[""] ?: 0
                                            AppDropdownMenuItem(
                                                text = {
                                                    AppText(if (ungroupedUnread > 0) "未分组（$ungroupedUnread）" else "未分组")
                                                },
                                                selected = selectedGroup == "",
                                                onClick = {
                                                    groupMenuExpanded = false
                                                    onSelectGroup(if (selectedGroup == "") null else "")
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                            if (displayedSources.isNotEmpty()) {
                                AppGlassMenuAnchor(onOpen = { sourceMenuExpanded = true }) {
                                    AppFilterChip(
                                        selected = selectedSourceId != null,
                                        onClick = { sourceMenuExpanded = true },
                                        label = {
                                            AppText(
                                                text = selectedSourceTitle ?: "全部订阅",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.widthIn(max = 160.dp),
                                            )
                                        },
                                        trailingIcon = {
                                            AppIcon(
                                                Icons.Outlined.KeyboardArrowDown,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        },
                                    )
                                    AppDropdownMenu(
                                        expanded = sourceMenuExpanded,
                                        onDismissRequest = { sourceMenuExpanded = false },
                                    ) {
                                        AppDropdownMenuItem(
                                            text = { AppText("全部订阅") },
                                            selected = selectedSourceId == null,
                                            onClick = {
                                                sourceMenuExpanded = false
                                                onSelectSource(null)
                                            },
                                        )
                                        displayedSources.forEach { source ->
                                            val sourceUnread = filterCounts.unreadBySource[source.id] ?: 0
                                            AppDropdownMenuItem(
                                                text = {
                                                    AppText(
                                                        text = if (sourceUnread > 0) "${source.title}（$sourceUnread）" else source.title,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                },
                                                selected = selectedSourceId == source.id,
                                                onClick = {
                                                    sourceMenuExpanded = false
                                                    onSelectSource(if (selectedSourceId == source.id) null else source.id)
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (!showInlineUtilityBar) {
                            val progress = refreshProgress
                            if (loading && progress != null && progress.second > 0) {
                                AppText(
                                    text = "${progress.first.coerceAtMost(progress.second)}/${progress.second}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AppContentColors.secondaryText(),
                                )
                            }
                        }
                    }
                }
                AnimatedVisibility(
                    visible = searchExpanded,
                    enter = expandVertically(tween(200, easing = AppMotionEasing.M1Standard)) + fadeIn(tween(160)),
                    exit = shrinkVertically(tween(180, easing = AppMotionEasing.M1Standard)) + fadeOut(tween(120)),
                ) {
                    AppOutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        modifier = Modifier.fillMaxWidth(),
                        placeholderText = "搜索标题、摘要、作者或订阅源",
                        singleLine = true,
                        focusRequester = searchFocusRequester,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                        leadingIcon = {
                            AppIcon(Icons.Outlined.Search, contentDescription = null)
                        },
                        trailingIcon = if (searchQuery.isNotEmpty()) {
                            {
                                AppIconButton(onClick = { onSearchQueryChange("") }) {
                                    AppIcon(Icons.Outlined.Close, contentDescription = "清空搜索")
                                }
                            }
                        } else null,
                    )
                }
            }
        }
        if (refreshErrors.isNotEmpty()) {
            item(span = StaggeredGridItemSpan.FullLine, key = "subscription_refresh_errors") {
                AppSurface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        AppText(
                            text = if (refreshErrors.size == 1) {
                                refreshErrors.first()
                            } else {
                                "${refreshErrors.size} 个订阅源刷新失败：${refreshErrors.first()}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f),
                        )
                        if (canRetryFailedSources) {
                            AppTextButton(onClick = onRetryFailedSources, enabled = !loading) {
                                AppText("重试")
                            }
                        }
                        AppTextButton(onClick = onDismissRefreshErrors) {
                            AppText("知道了")
                        }
                    }
                }
            }
        }
        if (sources.isEmpty() && visibleItems.isEmpty() && !loading) {
            item(span = StaggeredGridItemSpan.FullLine, key = "subscription_no_sources", contentType = "subscription_no_sources") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppText("还没有可用的订阅源。可直接粘贴网站首页或 RSS/Atom 地址快速添加，或到插件中心批量导入 OPML。")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppButton(
                            onClick = onOpenQuickAdd,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            AppText("快速添加订阅")
                        }
                        AppTextButton(
                            onClick = onOpenPluginSettings,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            AppText("导入 / 管理")
                        }
                    }
                }
            }
        }
        if ((sources.isNotEmpty() || collectionFilter != SubscriptionFeedCollectionFilter.ALL) && visibleItems.isEmpty() && !loading) {
            item(
                key = "subscription_feed_empty",
                contentType = "subscription_feed_empty",
                span = StaggeredGridItemSpan.FullLine,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppText(
                        when {
                            searchQuery.isNotBlank() -> "没有匹配“${searchQuery.trim()}”的文章"
                            collectionFilter == SubscriptionFeedCollectionFilter.READ_LATER -> "稍后读列表为空，长按文章或阅读时可加入稍后读"
                            collectionFilter == SubscriptionFeedCollectionFilter.FAVORITES -> "还没有收藏的文章，点击右上角书签即可收藏"
                            collectionFilter == SubscriptionFeedCollectionFilter.UNREAD -> "没有未读文章"
                            else -> "暂无文章，下拉后可刷新订阅。"
                        }
                    )
                    if (collectionFilter != SubscriptionFeedCollectionFilter.ALL || selectedSourceId != null || selectedGroup != null || searchQuery.isNotBlank()) {
                        AppTextButton(onClick = {
                            onCollectionFilterChange(SubscriptionFeedCollectionFilter.ALL)
                            onSelectGroup(null)
                            onSelectSource(null)
                            onSearchQueryChange("")
                        }) {
                            AppText("显示全部文章")
                        }
                    }
                }
            }
        }
        if (showSkeleton && skeletonBlockColor != null) {
            val skeletonCount = if (gridColumns <= 1) 5 else gridColumns * 3
            items(
                count = skeletonCount,
                key = { index -> "subscription_skeleton_$index" },
                contentType = { "subscription_feed_skeleton" },
            ) { index ->
                SubscriptionFeedSkeletonCard(
                    blockColor = skeletonBlockColor,
                    compactHorizontal = gridColumns <= 1,
                    showCover = index % 2 == 0,
                )
            }
        }
        items(
            items = visibleItems,
            key = { "${it.sourceId}:${it.id}" },
            contentType = { item ->
                val hasCover = !item.imageUrl.isNullOrBlank() &&
                    !com.android.purebilibili.core.plugin.feed.isLikelyFeedAvatarOrBadgeUrl(item.imageUrl)
                if (hasCover) "subscription_feed_card_media" else "subscription_feed_card_text"
            },
        ) { item ->
            val itemKey = feedItemKey(item)
            SubscriptionFeedCard(
                item = item,
                frost = cardFrost,
                compactHorizontal = gridColumns <= 1,
                isRead = itemKey in readKeys,
                isFavorite = itemKey in favoriteKeys,
                isReadLater = itemKey in readLaterKeys,
                hasNote = item.link in notedLinks,
                onClick = { onOpen(item) },
                onToggleRead = { onSetItemRead(item, itemKey !in readKeys) },
                onToggleFavorite = { onToggleFavorite(item) },
                onToggleReadLater = { onToggleReadLater(item) },
                onFilterSource = { onFilterBySource(item.sourceId) },
                onOpenUrl = onOpenUrl,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope,
            )
        }
        item(
            key = "subscription_feed_bottom_spacer",
            contentType = "subscription_feed_bottom_spacer",
            span = StaggeredGridItemSpan.FullLine,
        ) { Spacer(Modifier.height(28.dp)) }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalFoundationApi::class)
@Composable
private fun SubscriptionFeedCard(
    item: ParsedFeedItem,
    frost: SubscriptionCardFrost,
    compactHorizontal: Boolean,
    isRead: Boolean,
    isFavorite: Boolean,
    isReadLater: Boolean,
    hasNote: Boolean,
    onClick: () -> Unit,
    onToggleRead: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleReadLater: () -> Unit,
    onFilterSource: () -> Unit,
    onOpenUrl: (String) -> Unit,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
) {
    //  [壁纸毛玻璃] 与首页视频卡片同一套壁纸模糊样式（由父级 Grid 统一计算后下传）。
    val palette = com.android.purebilibili.feature.home.components.cards.LocalWallpaperPalette.current
    val dynamicTintEnabled = com.android.purebilibili.feature.home.components.cards.LocalHomeCardDynamicTintEnabled.current
    val frostedGlassEnabled = com.android.purebilibili.feature.home.components.cards.LocalHomeCardFrostedGlassEnabled.current
    val baseColor = AppSurfaceTokens.cardContainer()
    val scrollTick = com.android.purebilibili.feature.home.components.cards.LocalHomeScrollTickProvider.current
    val screenHeightDp = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp
    val viewportHeightPx = with(LocalDensity.current) { screenHeightDp.dp.toPx() }
    val cardCoordinates = remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    var menuExpanded by remember { mutableStateOf(false) }
    val summaryPreview = remember(item.sourceId, item.id, item.summary, item.title) {
        val cleaned = cleanFeedSummary(item.summary)
        cleaned.takeIf { it.isNotBlank() && it != item.title.trim() }
    }
    val displayCoverUrl = remember(item.imageUrl) {
        item.imageUrl?.takeIf {
            it.isNotBlank() && !com.android.purebilibili.core.plugin.feed.isLikelyFeedAvatarOrBadgeUrl(it)
        }
    }
    Box {
        AppSurface(
            modifier = with(sharedTransitionScope) {
                Modifier
                    .fillMaxWidth()
                    .sharedBounds(
                        sharedContentState = rememberSharedContentState(subscriptionSharedKey(item)),
                        animatedVisibilityScope = animatedVisibilityScope,
                        boundsTransform = { _, _ -> tween(360, easing = AppMotionEasing.Continuity) },
                        clipInOverlayDuringTransition = OverlayClip(AppShapes.container(ContainerLevel.Card)),
                    )
                    .clip(AppShapes.container(ContainerLevel.Card))
                    .then(frost.backdropModifier())
                    .onPlaced { cardCoordinates.value = it }
                    .drawBehind {
                        val color = if (dynamicTintEnabled && !frost.useRealtimeFrosted) {
                            scrollTick?.invoke()
                            val coordinates = cardCoordinates.value
                            val yFraction = if (coordinates != null && coordinates.isAttached && viewportHeightPx > 0f) {
                                (coordinates.positionInRoot().y / viewportHeightPx).coerceIn(0f, 1f)
                            } else 0.5f
                            com.android.purebilibili.feature.home.components.cards.resolveVideoCardAmbientDrawSpec(
                                wallpaperPalette = palette,
                                yFraction = yFraction,
                                coverTint = null,
                                wallpaperTintEnabled = palette != null,
                                isDarkTheme = frost.isDarkCardTheme,
                                defaultContainerColor = baseColor,
                                defaultBorderColor = Color.White,
                                frostedGlassEnabled = frostedGlassEnabled,
                                dynamicTintEnabled = dynamicTintEnabled,
                            ).containerColor
                        } else frost.containerColor
                        drawRect(color)
                    }
                    .then(frost.borderModifier())
                    .combinedClickable(
                        onClick = onClick,
                        onLongClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            menuExpanded = true
                        },
                    )
            },
            // 材质已由 drawBackdrop + drawBehind 绘制，Surface 不再覆盖一层实心底色。
            color = Color.Transparent,
            tonalElevation = 0.dp,
        ) {
            if (compactHorizontal) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        SubscriptionFeedCardTitleRow(
                            title = item.title.ifBlank { item.link },
                            isRead = isRead,
                        )
                        if (!summaryPreview.isNullOrBlank()) {
                            AppText(
                                text = summaryPreview,
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText(),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        SubscriptionFeedCardMetadata(
                            item = item,
                            isFavorite = isFavorite,
                            isReadLater = isReadLater,
                            hasNote = hasNote,
                        )
                    }
                    if (!displayCoverUrl.isNullOrBlank()) {
                        FeedThumbnailImage(url = displayCoverUrl)
                    }
                }
            } else {
                Column {
                    if (!displayCoverUrl.isNullOrBlank()) {
                        FeedCoverImage(
                            url = displayCoverUrl,
                            aspectRatio = item.coverAspectRatio,
                        )
                    }
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        SubscriptionFeedCardTitleRow(
                            title = item.title.ifBlank { item.link },
                            isRead = isRead,
                        )
                        if (!summaryPreview.isNullOrBlank() && displayCoverUrl.isNullOrBlank()) {
                            AppText(
                                text = summaryPreview,
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText(),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        SubscriptionFeedCardMetadata(
                            item = item,
                            isFavorite = isFavorite,
                            isReadLater = isReadLater,
                            hasNote = hasNote,
                        )
                    }
                }
            }
        }
        AppDropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
        ) {
            AppDropdownMenuItem(
                text = { AppText(if (isReadLater) "移出稍后读" else "加入稍后读") },
                leadingIcon = {
                    AppIcon(
                        if (isReadLater) Icons.Filled.WatchLater else Icons.Outlined.WatchLater,
                        contentDescription = null,
                    )
                },
                onClick = {
                    menuExpanded = false
                    onToggleReadLater()
                },
            )
            AppDropdownMenuItem(
                text = { AppText(if (isFavorite) "取消收藏" else "收藏文章") },
                leadingIcon = {
                    AppIcon(
                        if (isFavorite) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = null,
                    )
                },
                onClick = {
                    menuExpanded = false
                    onToggleFavorite()
                },
            )
            AppDropdownMenuItem(
                text = { AppText(if (isRead) "标为未读" else "标为已读") },
                onClick = {
                    menuExpanded = false
                    onToggleRead()
                },
            )
            AppDropdownMenuItem(
                text = { AppText("只看「${item.sourceTitle}」") },
                onClick = {
                    menuExpanded = false
                    onFilterSource()
                },
            )
            if (isHttpFeedUrl(item.link)) {
                AppDropdownMenuItem(
                    text = { AppText("打开原文") },
                    leadingIcon = { AppIcon(Icons.Outlined.OpenInBrowser, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onOpenUrl(item.link)
                    },
                )
            }
            AppDropdownMenuItem(
                text = { AppText("分享文章") },
                leadingIcon = { AppIcon(Icons.Default.Share, contentDescription = null) },
                onClick = {
                    menuExpanded = false
                    shareFeedArticle(context, item)
                },
            )
        }
    }
}

/** 订阅卡片与回顾卡共用的壁纸毛玻璃外观（与首页 VideoCard 实时毛玻璃同参数）。 */
@Immutable
private class SubscriptionCardFrost(
    val useRealtimeFrosted: Boolean,
    val isDarkCardTheme: Boolean,
    private val backdrop: MiuixBackdrop?,
    private val shape: androidx.compose.ui.graphics.Shape,
    private val blurRadiusPx: Float,
    val containerColor: Color,
) {
    fun backdropModifier(): Modifier = if (!useRealtimeFrosted || backdrop == null) {
        Modifier
    } else {
        Modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = { blur(blurRadiusPx, blurRadiusPx) },
        )
    }

    fun borderModifier(): Modifier = if (!useRealtimeFrosted) {
        Modifier
    } else {
        Modifier.border(
            width = 0.5.dp,
            color = Color.White.copy(alpha = if (isDarkCardTheme) 0.14f else 0.22f),
            shape = shape,
        )
    }
}

@Composable
private fun rememberSubscriptionCardFrost(): SubscriptionCardFrost {
    val context = LocalContext.current
    val backdrop = LocalHomeWallpaperBackdrop.current
    val frostedGlassEnabled = com.android.purebilibili.feature.home.components.cards.LocalHomeCardFrostedGlassEnabled.current
    val wallpaperReady = LocalHomeWallpaperBackdropReady.current
    val wallpaperIsStatic = LocalHomeWallpaperIsStatic.current
    val dataSaverActive = remember(context) { SettingsManager.isDataSaverActive(context) }
    val lowBlurBudgetForced = isLowBlurBudgetForced()
    val isDarkCardTheme = AppSurfaceTokens.chromeBackground().luminance() < 0.5f
    val cardContainer = AppSurfaceTokens.cardContainer()
    val cardShape = AppShapes.container(ContainerLevel.Card)
    val blurRadiusPx = with(LocalDensity.current) { 24.dp.toPx() }
    return remember(
        backdrop,
        frostedGlassEnabled,
        wallpaperReady,
        wallpaperIsStatic,
        dataSaverActive,
        lowBlurBudgetForced,
        isDarkCardTheme,
        cardContainer,
        cardShape,
        blurRadiusPx,
    ) {
        val surfaceMode = resolveHomeCardWallpaperSurfaceMode(
            dynamicTintEnabled = false,
            frostedGlassEnabled = frostedGlassEnabled,
            wallpaperVisible = wallpaperReady,
            wallpaperIsStatic = wallpaperIsStatic,
            backdropReady = wallpaperReady,
            blurEnabled = true,
            isDataSaverActive = dataSaverActive,
            lowBlurBudgetForced = lowBlurBudgetForced,
            sdkInt = Build.VERSION.SDK_INT,
        )
        SubscriptionCardFrost(
            useRealtimeFrosted = surfaceMode == HomeCardWallpaperSurfaceMode.REALTIME_FROSTED && backdrop != null,
            isDarkCardTheme = isDarkCardTheme,
            backdrop = backdrop,
            shape = cardShape,
            blurRadiusPx = blurRadiusPx,
            containerColor = if (surfaceMode == HomeCardWallpaperSurfaceMode.REALTIME_FROSTED) {
                //  与 VideoCard 实时毛玻璃一致的不透明度，保证标题文字可读。
                cardContainer.copy(alpha = if (isDarkCardTheme) 0.44f else 0.36f)
            } else if (frostedGlassEnabled) {
                cardContainer.copy(alpha = if (isDarkCardTheme) 0.38f else 0.34f)
            } else {
                cardContainer
            },
        )
    }
}

@Composable
private fun SubscriptionFeedSkeletonCard(
    blockColor: () -> Color,
    compactHorizontal: Boolean,
    showCover: Boolean,
) {
    val cardShape = AppShapes.container(ContainerLevel.Card)
    AppSurface(
        modifier = Modifier.fillMaxWidth(),
        color = AppSurfaceTokens.cardContainer(),
        shape = cardShape,
        tonalElevation = 0.dp,
    ) {
        if (compactHorizontal) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ContentSkeletonBlock(
                        color = blockColor,
                        modifier = Modifier.fillMaxWidth(0.92f).height(16.dp),
                        shape = MaterialTheme.shapes.small,
                    )
                    ContentSkeletonBlock(
                        color = blockColor,
                        modifier = Modifier.fillMaxWidth(0.7f).height(14.dp),
                        shape = MaterialTheme.shapes.small,
                    )
                    ContentSkeletonBlock(
                        color = blockColor,
                        modifier = Modifier.fillMaxWidth(0.45f).height(12.dp),
                        shape = MaterialTheme.shapes.small,
                    )
                }
                if (showCover) {
                    ContentSkeletonBlock(
                        color = blockColor,
                        modifier = Modifier.size(width = 88.dp, height = 72.dp),
                        shape = MaterialTheme.shapes.small,
                    )
                }
            }
        } else {
            Column {
                if (showCover) {
                    ContentSkeletonBlock(
                        color = blockColor,
                        modifier = Modifier.fillMaxWidth().height(112.dp),
                        shape = cardShape,
                    )
                }
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ContentSkeletonBlock(
                        color = blockColor,
                        modifier = Modifier.fillMaxWidth(0.9f).height(15.dp),
                        shape = MaterialTheme.shapes.small,
                    )
                    ContentSkeletonBlock(
                        color = blockColor,
                        modifier = Modifier.fillMaxWidth(0.62f).height(13.dp),
                        shape = MaterialTheme.shapes.small,
                    )
                    ContentSkeletonBlock(
                        color = blockColor,
                        modifier = Modifier.fillMaxWidth(0.48f).height(11.dp),
                        shape = MaterialTheme.shapes.small,
                    )
                }
            }
        }
    }
}

@Composable
private fun SubscriptionFeedCardTitleRow(
    title: String,
    isRead: Boolean,
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (!isRead) {
            Box(
                modifier = Modifier
                    .padding(top = 7.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(AppContentColors.accent()),
            )
        }
        AppText(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (isRead) FontWeight.Normal else FontWeight.SemiBold,
            color = if (isRead) AppContentColors.secondaryText() else AppContentColors.primaryText(),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SubscriptionFeedCardMetadata(
    item: ParsedFeedItem,
    isFavorite: Boolean,
    isReadLater: Boolean,
    hasNote: Boolean,
) {
    val metadataText = remember(
        item.sourceTitle,
        item.author,
        item.publishedEpochSec,
        isFavorite,
        isReadLater,
        hasNote,
    ) {
        listOfNotNull(
            item.sourceTitle.takeIf { it.isNotBlank() },
            item.author.takeIf { it.isNotBlank() },
            formatFeedAge(item.publishedEpochSec).takeIf { it.isNotBlank() },
            if (isFavorite) "收藏" else null,
            if (isReadLater) "稍后读" else null,
            if (hasNote) "笔记" else null,
        ).joinToString(" · ")
    }
    AppText(
        text = metadataText,
        style = MaterialTheme.typography.labelSmall,
        color = AppContentColors.secondaryText(),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun FeedThumbnailImage(
    url: String,
) {
    var failed by remember(url) { mutableStateOf(false) }
    if (failed) return
    PageAwareAsyncImage(
        dimInDarkTheme = true,
        imageLoader = com.android.purebilibili.core.plugin.feed.PublicContentImageLoader.get(LocalContext.current),
        model = url,
        contentDescription = null,
        modifier = Modifier
            .size(width = 88.dp, height = 72.dp)
            .clip(MaterialTheme.shapes.small),
        contentScale = ContentScale.Crop,
        onError = { failed = true },
    )
}

@Composable
private fun FeedCoverImage(
    url: String,
    aspectRatio: Float,
) {
    var failed by remember(url) { mutableStateOf(false) }
    if (failed) return
    PageAwareAsyncImage(
        dimInDarkTheme = true,
        imageLoader = com.android.purebilibili.core.plugin.feed.PublicContentImageLoader.get(LocalContext.current),
        model = url,
        contentDescription = null,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio.coerceIn(1.25f, 1.65f))
            .heightIn(max = 168.dp),
        contentScale = ContentScale.Crop,
        onError = { failed = true },
    )
}

@OptIn(ExperimentalSharedTransitionApi::class, kotlinx.coroutines.FlowPreview::class)
@Composable
private fun SubscriptionArticleScreen(
    item: ParsedFeedItem,
    statusBarScrollEnabled: Boolean,
    onScrollInProgressChanged: (Boolean) -> Unit,
    scrollToTopRequestId: Int,
    contentPadding: PaddingValues,
    cachedBody: String?,
    isRead: Boolean,
    isFavorite: Boolean = false,
    isReadLater: Boolean = false,
    previousItem: ParsedFeedItem? = null,
    nextItem: ParsedFeedItem? = null,
    onNavigateArticle: (ParsedFeedItem) -> Unit = {},
    onToggleFavorite: () -> Unit = {},
    onToggleReadLater: () -> Unit = {},
    onReadChange: (Boolean) -> Unit,
    onFullBody: (String) -> Unit,
    onBack: () -> Unit,
    onOpenUrl: (String) -> Unit = {},
    onOpenImages: (
        List<String>,
        Int,
        androidx.compose.ui.geometry.Rect?,
        Map<Int, androidx.compose.ui.geometry.Rect>
    ) -> Unit,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val articleScope = rememberCoroutineScope()
    val articleListState = rememberLazyListState()
    StatusBarScrollToTopHandler(enabled = statusBarScrollEnabled, overlay = true) {
        if (articleListState.canScrollBackward) articleScope.launch { articleListState.scrollToItem(0) }
    }
    val latestOnScrollInProgressChanged by rememberUpdatedState(onScrollInProgressChanged)
    LaunchedEffect(articleListState) {
        snapshotFlow { articleListState.isScrollInProgress }.collect {
            latestOnScrollInProgressChanged(it)
        }
    }
    DisposableEffect(articleListState) {
        onDispose { latestOnScrollInProgressChanged(false) }
    }
    // Glass-only toolbar density; native MD3/Miuix keep their original actions and metrics.
    val glassReaderChrome = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled
    // Consume only new presses: opening another article must not replay an old request.
    var lastScrollToTopRequestId by remember(item.sourceId, item.id, item.link) {
        mutableIntStateOf(scrollToTopRequestId)
    }
    LaunchedEffect(scrollToTopRequestId) {
        if (scrollToTopRequestId != lastScrollToTopRequestId) {
            lastScrollToTopRequestId = scrollToTopRequestId
            // Match the recommendation tab's atomic return-to-top, regardless of distance.
            articleListState.scrollToItem(0)
        }
    }
    var articleHtml by remember(item.sourceId, item.id, item.link) {
        mutableStateOf(cachedBody ?: item.htmlContent.ifBlank { item.summary })
    }
    var loadingBody by remember(item.sourceId, item.id, item.link) { mutableStateOf(false) }
    var bodyLoadFailed by remember(item.sourceId, item.id, item.link) { mutableStateOf(false) }
    var retryToken by remember(item.sourceId, item.id, item.link) { mutableIntStateOf(0) }
    var pureReading by rememberSaveable(item.sourceId, item.id, item.link) { mutableStateOf(false) }
    var readerControlsVisible by rememberSaveable(item.sourceId, item.id, item.link) { mutableStateOf(true) }
    val readingChromeVisible = !pureReading || readerControlsVisible
    val bottomBarVisible = LocalBottomBarVisible.current
    val setBottomBarVisible by rememberUpdatedState(LocalSetBottomBarVisible.current)
    DisposableEffect(pureReading) {
        val wasVisible = bottomBarVisible
        onDispose { if (pureReading) setBottomBarVisible(wasVisible) }
    }
    LaunchedEffect(pureReading, bottomBarVisible) {
        if (pureReading && bottomBarVisible) setBottomBarVisible(false)
    }
    BackHandler(enabled = pureReading) {
        pureReading = false
        readerControlsVisible = true
    }
    val wallpaperEnabled by remember(context) { SettingsManager.getSubscriptionArticleWallpaperEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = false)
    val configuredWallpaperUri by remember(context) { SettingsManager.getHomeWallpaperUri(context) }
        .collectAsStateWithLifecycle(initialValue = "")
    val splashWallpaperUri by remember(context) { SettingsManager.getSplashWallpaperUri(context) }
        .collectAsStateWithLifecycle(initialValue = "")
    val customArticleWallpaperUri by remember(context) {
        SettingsManager.getSubscriptionArticleWallpaperUri(context)
    }.collectAsStateWithLifecycle(initialValue = "")
    val wallpaperMode by remember(context) { SettingsManager.getHomeWallpaperEffectMode(context) }
        .collectAsStateWithLifecycle(initialValue = HomeWallpaperEffectMode.SOFT_BLUR)
    //  [独立壁纸] RSS 阅读页可设置专属壁纸；为空时回退首页壁纸链。
    val wallpaperUri = customArticleWallpaperUri.ifBlank {
        resolveHomeWallpaperUri(configuredWallpaperUri, splashWallpaperUri)
    }
    val articleBackground = MaterialTheme.colorScheme.surface
    val dataSaverActive = remember(context) { SettingsManager.isDataSaverActive(context) }
    val wallpaperAppearance = remember(wallpaperEnabled, wallpaperUri, wallpaperMode, articleBackground, dataSaverActive) {
        resolveHomeWallpaperBackdropAppearance(
            hasWallpaper = wallpaperEnabled && wallpaperUri.isNotBlank(),
            effectMode = if (wallpaperMode == HomeWallpaperEffectMode.OFF) HomeWallpaperEffectMode.SOFT_BLUR else wallpaperMode,
            isDarkTheme = articleBackground.luminance() < 0.5f,
            isDataSaverActive = dataSaverActive,
            globalWallpaper = true,
        )
    }
    var actionsExpanded by remember { mutableStateOf(false) }
    var fontScale by remember { mutableIntStateOf(1) }
    var articleWallpaperPickerVisible by remember { mutableStateOf(false) }
    val openArticleWallpaperPicker = { articleWallpaperPickerVisible = true }
    // 文章笔记（本地）：按文章链接为键，写笔记/摘录/摘要草稿共用一个编辑器。
    val noteRevision by ArticleNoteStore.revision.collectAsStateWithLifecycle()
    var savedArticleNote by remember(item.link) { mutableStateOf<SavedArticleNote?>(null) }
    LaunchedEffect(noteRevision, item.link) {
        savedArticleNote = ArticleNoteStore.getAsync(context, item.link)
    }
    var noteEditorVisible by remember { mutableStateOf(false) }
    var notePrefillDocument by remember { mutableStateOf<VideoNoteEditorDocument?>(null) }
    var savingNote by remember { mutableStateOf(false) }
    var excerptMode by remember { mutableStateOf(false) }
    val pendingExcerpts = remember { mutableStateListOf<String>() }
    val haptics = LocalHapticFeedback.current
    BackHandler(enabled = excerptMode) {
        excerptMode = false
        pendingExcerpts.clear()
    }
    val initialSummary = remember(item.sourceId, item.id, item.summary, item.title) {
        cleanFeedSummary(item.summary).ifBlank { item.title }
    }
    val parsedArticle by produceState(
        initialValue = ParsedArticleContent(
            blocks = emptyList(),
            plainText = initialSummary,
            estimatedMinutes = estimateReadingMinutes(initialSummary.length),
            parsed = false,
        ),
        key1 = articleHtml,
        key2 = item.link,
    ) {
        value = withContext(Dispatchers.Default) {
            val plain = feedPlainText(articleHtml)
            val parsedBlocks = parseFeedHtml(articleHtml, item.link).ifEmpty {
                listOf(FeedBlock.Paragraph(listOf(FeedInline.Text(initialSummary))))
            }
            ParsedArticleContent(
                blocks = parsedBlocks,
                plainText = plain,
                estimatedMinutes = estimateReadingMinutes(plain.length),
                parsed = true,
            )
        }
    }
    val estimatedMinutes = parsedArticle.estimatedMinutes
    val summaryDraft = remember(noteEditorVisible, item.title, parsedArticle.plainText) {
        if (noteEditorVisible) {
            buildArticleSummaryDraft(articleTitle = item.title, articlePlainText = parsedArticle.plainText)
        } else {
            VideoNoteEditorDocument(title = item.title)
        }
    }
    LaunchedEffect(Unit) {
        fontScale = com.android.purebilibili.core.store.SettingsManager
            .getSubscriptionArticleFontScale(context).first()
    }
    val textScale = remember(fontScale) { floatArrayOf(0.88f, 1f, 1.18f)[fontScale.coerceIn(0, 2)] }
    LaunchedEffect(item.sourceId, item.id, item.link, retryToken) {
        if (retryToken == 0 && (cachedBody != null || !feedBodyNeedsRemoteFetch(item))) return@LaunchedEffect
        loadingBody = true
        bodyLoadFailed = false
        try {
            fetchArticleHtml(item.link)
                .onSuccess { fetched ->
                    val currentHtml = articleHtml
                    val isLonger = withContext(Dispatchers.Default) {
                        feedPlainText(fetched).length > feedPlainText(currentHtml).length
                    }
                    if (isLonger) {
                        articleHtml = fetched
                        onFullBody(fetched)
                    }
                }
                .onFailure {
                    bodyLoadFailed = true
                    Logger.w("SubscriptionFeed", "正文补全失败: ${it.message}")
                }
        } finally {
            loadingBody = false
        }
    }
    val blocks = parsedArticle.blocks
    val readingBlocks = blocks
    val onReadingLinkClick: (String) -> Unit = onOpenUrl
    //  [阅读进展] 等全文补全与异步解析完成后再恢复位置，避免文章长度变化导致滚动偏移错位。
    val articleKey = feedItemKey(item)
    var progressRestored by remember(articleKey) { mutableStateOf(false) }
    LaunchedEffect(articleKey, loadingBody, parsedArticle.parsed, readingBlocks.size) {
        if (loadingBody || !parsedArticle.parsed || progressRestored || readingBlocks.isEmpty()) return@LaunchedEffect
        progressRestored = true
        val savedPercent = runCatching { FeedReadingStore.readProgress(context, articleKey) }.getOrDefault(0)
        if (savedPercent in 10..95 && articleListState.firstVisibleItemIndex == 0) {
            kotlinx.coroutines.delay(250)
            if (articleListState.firstVisibleItemIndex == 0) {
                articleListState.scrollToItem(
                    index = (readingBlocks.size * savedPercent / 100 + 1).coerceIn(1, readingBlocks.size),
                )
                AppStatusPillBus.showOrToast(
                    context,
                    "已恢复到上次阅读位置 · ${savedPercent}%",
                )
            }
        }
    }
    LaunchedEffect(articleKey, readingBlocks.size) {
        if (readingBlocks.isEmpty()) return@LaunchedEffect
        snapshotFlow {
            val first = articleListState.firstVisibleItemIndex
            if (first <= 0) 0
            else (first * 100 / readingBlocks.size).coerceIn(0, 100)
        }
            .distinctUntilChanged()
            .sample(1200L)
            .collect { percent ->
                runCatching { FeedReadingStore.recordProgress(context, articleKey, percent) }
            }
    }
    val imageUrls = remember(blocks) {
        blocks.filterIsInstance<FeedBlock.Image>().map { it.url }.distinct()
    }
    val imageIndexMap = remember(imageUrls) {
        imageUrls.withIndex().associate { it.value to it.index }
    }
    val imageSourceRects = remember(item.sourceId, item.id, item.link) {
        mutableMapOf<Int, androidx.compose.ui.geometry.Rect>()
    }
    val layoutDirection = LocalLayoutDirection.current
    val articleTopBar: @Composable () -> Unit = {
        AppTopBar(
            title = "文章",
            navigationIcon = {
                AppIconButton(onClick = onBack) {
                    AppIcon(rememberAppBackIcon(), contentDescription = "返回")
                }
            },
            actions = {
                if (!glassReaderChrome) {
                    AppIconButton(onClick = openArticleWallpaperPicker) {
                        AppIcon(
                            Icons.Outlined.Wallpaper,
                            contentDescription = "选择正文壁纸",
                        )
                    }
                }
                val readerActions: @Composable () -> Unit = {
                    AppIconButton(onClick = {
                        notePrefillDocument = null
                        noteEditorVisible = true
                    }) {
                        AppIcon(
                            Icons.Outlined.EditNote,
                            contentDescription = if (savedArticleNote != null) "编辑笔记" else "写笔记"
                        )
                    }
                    val cycleFontScale = {
                        fontScale = (fontScale + 1) % 3
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val label = when (fontScale) {
                            0 -> "小"
                            2 -> "大"
                            else -> "标准"
                        }
                        AppStatusPillBus.showOrToast(
                            context,
                            "正文大小：$label",
                        )
                        articleScope.launch {
                            SettingsManager.setSubscriptionArticleFontScale(context, fontScale)
                        }
                        Unit
                    }
                    if (glassReaderChrome) {
                        AppIconButton(onClick = cycleFontScale) {
                            AppText("Aa", style = MaterialTheme.typography.titleMedium)
                        }
                    } else {
                        AppTextButton(onClick = cycleFontScale, modifier = Modifier.heightIn(min = 48.dp)) {
                            AppText("Aa")
                        }
                    }
                    AppIconButton(onClick = {
                        shareFeedArticle(context, item)
                    }) {
                        AppIcon(Icons.Default.Share, contentDescription = "分享文章")
                    }
                    com.android.purebilibili.core.ui.components.AppGlassMenuAnchor(onOpen = { actionsExpanded = true }) {
                        AppIconButton(onClick = { actionsExpanded = true }) {
                            AppIcon(Icons.Default.MoreVert, contentDescription = "阅读选项")
                        }
                        AppDropdownMenu(
                            expanded = actionsExpanded,
                            onDismissRequest = { actionsExpanded = false },
                        ) {
                            AppDropdownMenuItem(
                                text = { AppText(if (pureReading) "退出纯净模式" else "纯净模式（隐藏界面组件）") },
                                onClick = {
                                    pureReading = !pureReading
                                    readerControlsVisible = !pureReading
                                    if (pureReading) {
                                        AppStatusPillBus.showOrToast(
                                            context,
                                            "已进入纯净模式，轻点正文空白处显示工具栏",
                                        )
                                    }
                                    actionsExpanded = false
                                },
                            )
                            AppDropdownMenuItem(
                                text = {
                                    AppText(
                                        if (wallpaperUri.isBlank()) "正文壁纸（请先设置首页壁纸）"
                                        else if (wallpaperEnabled) "正文壁纸：开" else "正文壁纸：关"
                                    )
                                },
                                enabled = wallpaperUri.isNotBlank(),
                                onClick = {
                                    articleScope.launch {
                                        SettingsManager.setSubscriptionArticleWallpaperEnabled(context, !wallpaperEnabled)
                                    }
                                    actionsExpanded = false
                                },
                            )
                            AppDropdownMenuItem(
                                text = {
                                    AppText(
                                        if (customArticleWallpaperUri.isBlank()) "选择阅读壁纸（当前跟随首页）"
                                        else "更换阅读壁纸"
                                    )
                                },
                                onClick = {
                                    actionsExpanded = false
                                    openArticleWallpaperPicker()
                                },
                            )
                            if (customArticleWallpaperUri.isNotBlank()) {
                                AppDropdownMenuItem(
                                    text = { AppText("恢复跟随首页壁纸") },
                                    onClick = {
                                        articleScope.launch {
                                            SettingsManager.setSubscriptionArticleWallpaperUri(context, "")
                                        }
                                        actionsExpanded = false
                                    },
                                )
                            }
                            AppDropdownMenuItem(
                                text = { AppText(if (excerptMode) "退出摘录模式" else "摘录模式（点选段落进笔记）") },
                                onClick = {
                                    excerptMode = !excerptMode
                                    if (!excerptMode) pendingExcerpts.clear()
                                    actionsExpanded = false
                                },
                            )
                            AppDropdownMenuItem(
                                text = { AppText(if (isReadLater) "移出稍后读" else "加入稍后读") },
                                onClick = {
                                    onToggleReadLater()
                                    actionsExpanded = false
                                },
                            )
                            AppDropdownMenuItem(
                                text = { AppText(if (isFavorite) "取消收藏" else "收藏文章") },
                                onClick = {
                                    onToggleFavorite()
                                    actionsExpanded = false
                                },
                            )
                            AppDropdownMenuItem(
                                text = { AppText(if (isRead) "标未读" else "标已读") },
                                onClick = {
                                    onReadChange(!isRead)
                                    actionsExpanded = false
                                },
                            )
                            AppDropdownMenuItem(
                                text = { AppText("复制正文") },
                                onClick = {
                                    copyFeedText(context, feedBlocksPlainText(readingBlocks).ifBlank { item.title })
                                    actionsExpanded = false
                                },
                            )
                            if (isHttpFeedUrl(item.link)) {
                                AppDropdownMenuItem(
                                    text = { AppText("重新读取正文") },
                                    enabled = !loadingBody,
                                    onClick = {
                                        retryToken += 1
                                        actionsExpanded = false
                                    },
                                )
                                AppDropdownMenuItem(
                                    text = { AppText("打开原文") },
                                    onClick = {
                                        onOpenUrl(item.link)
                                        actionsExpanded = false
                                    },
                                )
                            }
                        }
                    }
                }
                if (glassReaderChrome) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) { readerActions() }
                } else {
                    readerActions()
                }
            },
        )
    }
    if (articleWallpaperPickerVisible) {
        com.android.purebilibili.feature.profile.SplashWallpaperPickerSheet(
            target = com.android.purebilibili.feature.profile.WallpaperPickerTarget.SUBSCRIPTION_ARTICLE,
            onDismiss = { articleWallpaperPickerVisible = false },
        )
    }
    AppSurface(
        modifier = with(sharedTransitionScope) {
            modifier
                .fillMaxSize()
                .sharedBounds(
                    sharedContentState = rememberSharedContentState(subscriptionSharedKey(item)),
                    animatedVisibilityScope = animatedVisibilityScope,
                    boundsTransform = { _, _ -> tween(360, easing = AppMotionEasing.Continuity) },
                    clipInOverlayDuringTransition = OverlayClip(AppShapes.container(ContainerLevel.Card)),
                )
        },
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
    ) {
        Box(Modifier.fillMaxSize()) {
            CompositionLocalProvider(LocalGlobalWallpaperBackdropVisible provides false) {
                ImmersiveAppScaffold(
                    containerColor = Color.Transparent,
                    topBarSurfaceColor = articleBackground,
                    topBar = {
                        if (readingChromeVisible) {
                            articleTopBar()
                        } else {
                            // Pure reading hides controls, while preserving status-bar chrome
                            // and its existing progressive/Haze source and render-mode policy.
                            Spacer(
                                Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars)
                            )
                        }
                    },
                ) { scaffoldPadding ->
                    // The scaffold records its content for both progressive blur and Haze.
                    // Capture the opaque wallpaper base with the article, not transparent
                    // text alone; chrome stays outside this source so it cannot sample itself.
                    Box(Modifier.fillMaxSize()) {
                        HomeWallpaperBackdrop(
                            wallpaperUri = wallpaperUri,
                            appearance = wallpaperAppearance,
                            // The reader owns its background independently of home/global framing.
                            transformProvider = { com.android.purebilibili.core.ui.wallpaper.WallpaperTransform() },
                            baseColor = articleBackground,
                            isDataSaverActive = dataSaverActive,
                        )
                        LazyColumn(
                            state = articleListState,
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (pureReading) Modifier.pointerInput(Unit) {
                                        detectTapGestures(onTap = { readerControlsVisible = !readerControlsVisible })
                                    } else Modifier
                                ),
                            contentPadding = PaddingValues(
                                start = contentPadding.calculateStartPadding(layoutDirection),
                                top = scaffoldPadding.calculateTopPadding() + if (glassReaderChrome) 16.dp else 8.dp,
                                end = contentPadding.calculateEndPadding(layoutDirection),
                                bottom = if (pureReading) scaffoldPadding.calculateBottomPadding() + 16.dp
                                    else contentPadding.calculateBottomPadding(),
                            ),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            item(key = "article_header", contentType = "article_header") {
                                Column(
                                    modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    AppText(
                                        item.title,
                                        style = if (glassReaderChrome) MaterialTheme.typography.headlineSmall.copy(
                                            lineHeight = MaterialTheme.typography.headlineSmall.lineHeight * 1.15f,
                                        ) else MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    if (!pureReading) {
                                        val articleMeta = remember(item.sourceTitle, item.author, item.publishedEpochSec, estimatedMinutes) {
                                            listOfNotNull(
                                                item.sourceTitle.takeIf { it.isNotBlank() },
                                                item.author.takeIf { it.isNotBlank() },
                                                formatFeedAge(item.publishedEpochSec).takeIf { it.isNotBlank() },
                                                "约 $estimatedMinutes 分钟",
                                            ).joinToString(" · ")
                                        }
                                        AppText(
                                            text = articleMeta,
                                            color = AppContentColors.secondaryText(),
                                        )
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            AppFilterChip(
                                                selected = isFavorite,
                                                onClick = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onToggleFavorite()
                                                },
                                                leadingIcon = {
                                                    AppIcon(
                                                        if (isFavorite) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                },
                                                label = { AppText(if (isFavorite) "已收藏" else "收藏") },
                                            )
                                            AppFilterChip(
                                                selected = isReadLater,
                                                onClick = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onToggleReadLater()
                                                },
                                                leadingIcon = {
                                                    AppIcon(
                                                        if (isReadLater) Icons.Filled.WatchLater else Icons.Outlined.WatchLater,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                },
                                                label = { AppText(if (isReadLater) "已加稍后读" else "稍后读") },
                                            )
                                            if (savedArticleNote != null) {
                                                AppAssistChip(
                                                    onClick = {
                                                        notePrefillDocument = null
                                                        noteEditorVisible = true
                                                    },
                                                    leadingIcon = {
                                                        AppIcon(
                                                            Icons.Outlined.EditNote,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp),
                                                        )
                                                    },
                                                    label = { AppText("已有笔记") },
                                                )
                                            }
                                        }
                                        if (loadingBody || !parsedArticle.parsed) {
                                            FeedBodySkeleton()
                                        }
                                        if (bodyLoadFailed) {
                                            AppText(
                                                "暂时无法补全正文，已保留现有内容。可在右上角菜单重新读取或打开原文。",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = AppContentColors.secondaryText(),
                                            )
                                        }
                                    }
                                }
                            }
                            lazyListItemsIndexed(
                                items = readingBlocks,
                                key = { index, block -> "${block::class.simpleName}_$index" },
                                contentType = { _, block -> block::class.simpleName },
                            ) { _, block ->
                                val excerptText = if (excerptMode) feedBlockExcerptText(block) else null
                                val excerptSelected = excerptText != null && excerptText in pendingExcerpts
                                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    Box(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().then(
                                        if (excerptText != null) {
                                            Modifier
                                                .clip(MaterialTheme.shapes.medium)
                                                .background(
                                                    if (excerptSelected) MaterialTheme.colorScheme.primaryContainer
                                                    else Color.Transparent
                                                )
                                                .clickable {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    if (excerptSelected) {
                                                        pendingExcerpts.remove(excerptText)
                                                    } else {
                                                        pendingExcerpts.add(excerptText)
                                                    }
                                                }
                                        } else {
                                            Modifier
                                        }
                                    )) {
                                        FeedReadingBlock(
                                            block = block,
                                            textScale = textScale,
                                            imageUrls = imageUrls,
                                            imageIndexMap = imageIndexMap,
                                            imageSourceRects = imageSourceRects,
                                            onOpenUrl = onReadingLinkClick,
                                            onOpenImages = onOpenImages,
                                        )
                                    }
                                }
                            }
                            if (previousItem != null || nextItem != null) {
                                item(key = "article_adjacent_nav", contentType = "article_adjacent_nav") {
                                    Column(
                                        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        AppHorizontalDivider()
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            if (previousItem != null) {
                                                AppSurface(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clip(MaterialTheme.shapes.medium)
                                                        .clickable { onNavigateArticle(previousItem) },
                                                    color = AppSurfaceTokens.surfaceContainerHigh(),
                                                    shape = MaterialTheme.shapes.medium,
                                                ) {
                                                    Column(
                                                        modifier = Modifier.padding(12.dp),
                                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                                    ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                        ) {
                                                            AppIcon(
                                                                Icons.AutoMirrored.Filled.ArrowBack,
                                                                contentDescription = null,
                                                                modifier = Modifier.size(14.dp),
                                                            )
                                                            AppText(
                                                                "上一篇",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = AppContentColors.secondaryText(),
                                                            )
                                                        }
                                                        AppText(
                                                            text = previousItem.title.ifBlank { previousItem.link },
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                }
                                            }
                                            if (nextItem != null) {
                                                AppSurface(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clip(MaterialTheme.shapes.medium)
                                                        .clickable { onNavigateArticle(nextItem) },
                                                    color = AppSurfaceTokens.surfaceContainerHigh(),
                                                    shape = MaterialTheme.shapes.medium,
                                                ) {
                                                    Column(
                                                        modifier = Modifier.padding(12.dp),
                                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                                        horizontalAlignment = Alignment.End,
                                                    ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                        ) {
                                                            AppText(
                                                                "下一篇",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = AppContentColors.secondaryText(),
                                                            )
                                                            AppIcon(
                                                                Icons.AutoMirrored.Filled.ArrowForward,
                                                                contentDescription = null,
                                                                modifier = Modifier.size(14.dp),
                                                            )
                                                        }
                                                        AppText(
                                                            text = nextItem.title.ifBlank { nextItem.link },
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            item(key = "article_bottom_spacer", contentType = "article_bottom_spacer") {
                                Spacer(Modifier.height(28.dp))
                            }
                        }
                    }
                }
            }
            if (excerptMode) {
                // 摘录提示按钮悬浮于文章层之上：需要让出底栏（含导航栏）与音频播放条的
                // 高度，否则会被两者盖住。64dp ≈ 音频横条自身高度。
                val excerptBottomClearance = maxOf(
                    32.dp,
                    LocalBottomBarContentPadding.current + 64.dp,
                )
                AppSurface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp)
                        .padding(bottom = excerptBottomClearance),
                    color = AppSurfaceTokens.surfaceContainerHigh(),
                    shape = AppShapes.container(ContainerLevel.Floating),
                    shadowElevation = 4.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppButton(
                            onClick = {
                                notePrefillDocument = buildArticleExcerptDocument(
                                    articleTitle = item.title,
                                    excerpts = pendingExcerpts.toList()
                                )
                                noteEditorVisible = true
                                excerptMode = false
                                pendingExcerpts.clear()
                            },
                            enabled = pendingExcerpts.isNotEmpty(),
                        ) {
                            AppText(
                                if (pendingExcerpts.isEmpty()) "摘录模式：点选段落加入笔记"
                                else "已选 ${pendingExcerpts.size} 段 · 加入笔记"
                            )
                        }
                        AppAssistChip(
                            onClick = {
                                if (pendingExcerpts.isNotEmpty()) {
                                    pendingExcerpts.clear()
                                } else {
                                    excerptMode = false
                                }
                            },
                            label = { AppText(if (pendingExcerpts.isNotEmpty()) "清空" else "退出") },
                        )
                    }
                }
            }
            ArticleNoteEditorSheet(
                visible = noteEditorVisible,
                articleTitle = item.title,
                sourceTitle = item.sourceTitle,
                savedNoteTitle = savedArticleNote?.noteTitle,
                savedNoteContent = savedArticleNote?.content,
                prefillDocument = notePrefillDocument,
                summaryDraft = summaryDraft,
                saving = savingNote,
                onDismiss = {
                    noteEditorVisible = false
                    notePrefillDocument = null
                },
                onSave = { document ->
                    savingNote = true
                    articleScope.launch {
                        val encoded = VideoNoteContentCodec.encode(document)
                        ArticleNoteStore.saveAsync(
                            context,
                            SavedArticleNote(
                                link = item.link,
                                articleTitle = item.title,
                                sourceTitle = item.sourceTitle,
                                noteTitle = document.title,
                                content = encoded.content,
                                updatedAtEpochMs = System.currentTimeMillis()
                            )
                        )
                        savingNote = false
                        noteEditorVisible = false
                        notePrefillDocument = null
                        AppStatusPillBus.showOrToast(context, "笔记已保存")
                    }
                },
                onDelete = {
                    articleScope.launch {
                        ArticleNoteStore.removeAsync(context, item.link)
                        noteEditorVisible = false
                        AppStatusPillBus.showOrToast(context, "笔记已删除")
                    }
                }
            )
        }
    }
}

@Immutable
private data class ParsedArticleContent(
    val blocks: List<FeedBlock>,
    val plainText: String,
    val estimatedMinutes: Int,
    val parsed: Boolean,
)

/** Shared article rendering; all material branches retain the RSS reader's original styles. */
@Composable
internal fun FeedReadingBlock(
    block: FeedBlock,
    textScale: Float,
    imageUrls: List<String>,
    imageSourceRects: MutableMap<Int, androidx.compose.ui.geometry.Rect>,
    modifier: Modifier = Modifier,
    imageIndexMap: Map<String, Int> = emptyMap(),
    onOpenUrl: (String) -> Unit,
    onOpenImages: (List<String>, Int, androidx.compose.ui.geometry.Rect?, Map<Int, androidx.compose.ui.geometry.Rect>) -> Unit,
) {
    val context = LocalContext.current
    when (block) {
        is FeedBlock.Heading -> SelectionContainer(modifier = modifier) {
            FeedInlineText(
                block.inlines,
                fontScale = textScale,
                onLinkClick = onOpenUrl,
                style = when (block.level) {
                    1 -> MaterialTheme.typography.headlineSmall
                    2 -> MaterialTheme.typography.titleLarge
                    else -> MaterialTheme.typography.titleMedium
                },
            )
        }
        is FeedBlock.Paragraph -> SelectionContainer(modifier = modifier) {
            FeedInlineText(block.inlines, fontScale = textScale, onLinkClick = onOpenUrl)
        }
        is FeedBlock.Quote -> SelectionContainer(modifier = modifier) {
            FeedInlineText(
                block.inlines,
                modifier = Modifier.padding(start = 12.dp),
                italic = true,
                fontScale = textScale,
                onLinkClick = onOpenUrl,
            )
        }
        is FeedBlock.Code -> Box(
            modifier = modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.medium),
        ) {
            SelectionContainer {
                AppText(
                    block.text,
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 44.dp),
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                )
            }
            AppIconButton(
                onClick = {
                    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    clipboard.setPrimaryClip(android.content.ClipData.newPlainText("代码", block.text))
                    AppStatusPillBus.showOrToast(context, "已复制代码")
                },
                modifier = Modifier.align(Alignment.TopEnd),
            ) {
                AppIcon(
                    Icons.Outlined.ContentCopy,
                    contentDescription = "复制代码",
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        is FeedBlock.Image -> Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val imageIndex = imageIndexMap[block.url] ?: imageUrls.indexOf(block.url).coerceAtLeast(0)
            FeedArticleImage(
                url = block.url,
                alt = block.alt,
                pageIndex = imageIndex,
                galleryRects = imageSourceRects,
                onClick = { rect ->
                    onOpenImages(imageUrls, imageIndex, rect, imageSourceRects.toMap())
                },
            )
            val caption = block.caption.ifBlank { "" }
            if (caption.isNotBlank()) {
                AppText(
                    text = caption,
                    style = MaterialTheme.typography.labelSmall,
                    color = AppContentColors.secondaryText(),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                )
            }
        }
        is FeedBlock.BulletList -> Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            block.items.forEach { line ->
                Row {
                    AppText("• ")
                    FeedInlineText(line, modifier = Modifier.weight(1f), fontScale = textScale, onLinkClick = onOpenUrl)
                }
            }
        }
        is FeedBlock.NumberedList -> Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            block.items.forEachIndexed { index, line ->
                Row {
                    AppText("${index + 1}. ")
                    FeedInlineText(line, modifier = Modifier.weight(1f), fontScale = textScale, onLinkClick = onOpenUrl)
                }
            }
        }
        is FeedBlock.EmbeddedLink -> AppTextButton(
            onClick = { onOpenUrl(block.url) },
            modifier = modifier.heightIn(min = 48.dp),
        ) { AppText(block.title) }
        FeedBlock.Divider -> AppHorizontalDivider(modifier = modifier.padding(vertical = 4.dp))
        is FeedBlock.Table -> AppSurface(
            modifier = modifier.fillMaxWidth(),
            color = AppSurfaceTokens.surfaceContainerHigh(),
            shape = MaterialTheme.shapes.medium,
        ) {
            Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                if (block.headers.isNotEmpty()) {
                    Row(
                        modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant),
                    ) {
                        block.headers.forEach { cell ->
                            Box(modifier = Modifier.widthIn(min = 96.dp, max = 220.dp).padding(10.dp)) {
                                FeedInlineText(
                                    inlines = cell,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    fontScale = textScale,
                                    onLinkClick = onOpenUrl,
                                )
                            }
                        }
                    }
                }
                block.rows.forEachIndexed { index, row ->
                    if (index > 0 || block.headers.isNotEmpty()) {
                        AppHorizontalDivider()
                    }
                    Row {
                        row.forEach { cell ->
                            Box(modifier = Modifier.widthIn(min = 96.dp, max = 220.dp).padding(10.dp)) {
                                FeedInlineText(
                                    inlines = cell,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontScale = textScale,
                                    onLinkClick = onOpenUrl,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedInlineText(
    inlines: List<FeedInline>,
    modifier: Modifier = Modifier,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyLarge,
    italic: Boolean = false,
    fontScale: Float = 1f,
    onLinkClick: ((String) -> Unit)? = null,
) {
    val linkColor = AppContentColors.accent()
    val inlineCodeBackground = MaterialTheme.colorScheme.surfaceVariant
    val linkInteractionListener = remember(onLinkClick) {
        onLinkClick?.let { handler ->
            androidx.compose.ui.text.LinkInteractionListener { link ->
                (link as? LinkAnnotation.Url)?.url?.let(handler)
            }
        }
    }
    val annotated = remember(inlines, italic, linkColor, inlineCodeBackground, linkInteractionListener) {
        buildAnnotatedString {
            inlines.forEach { inline ->
                when (inline) {
                    is FeedInline.Text -> withStyle(
                        SpanStyle(
                            fontWeight = if (inline.bold) FontWeight.Bold else FontWeight.Normal,
                            fontStyle = if (inline.italic || italic) FontStyle.Italic else FontStyle.Normal,
                            fontFamily = if (inline.code) FontFamily.Monospace else null,
                            background = if (inline.code) inlineCodeBackground else Color.Unspecified,
                        )
                    ) {
                        append(inline.text)
                    }
                    is FeedInline.Link -> withLink(
                        LinkAnnotation.Url(
                            inline.url,
                            TextLinkStyles(SpanStyle(color = linkColor)),
                            linkInteractionListener,
                        )
                    ) {
                        append(inline.text)
                    }
                }
            }
        }
    }
    val resolvedStyle = remember(style, fontScale) {
        val scaled = if (fontScale != 1f) {
            style.copy(fontSize = style.fontSize * fontScale, lineHeight = style.lineHeight * fontScale)
        } else {
            style
        }
        scaled.copy(lineHeight = scaled.fontSize * 1.55f)
    }
    Text(
        text = annotated,
        modifier = modifier,
        style = resolvedStyle,
        color = AppContentColors.primaryText(),
    )
}

@Composable
private fun FeedBodySkeleton(modifier: Modifier = Modifier) {
    val pulse = rememberContentSkeletonPulseState()
    val blockColor = rememberContentSkeletonBlockColor(pulse)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(0.92f, 1f, 0.78f, 1f, 0.64f).forEach { fraction ->
            ContentSkeletonBlock(
                color = blockColor,
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(14.dp),
                shape = MaterialTheme.shapes.small,
            )
        }
    }
}

@Composable
private fun FeedArticleImage(
    url: String,
    alt: String,
    pageIndex: Int,
    galleryRects: MutableMap<Int, androidx.compose.ui.geometry.Rect>,
    modifier: Modifier = Modifier,
    onClick: (androidx.compose.ui.geometry.Rect?) -> Unit,
) {
    var failed by remember(url) { mutableStateOf(false) }
    val sourceRect = rememberImagePreviewSourceRect()
    val sourceHidden = isImagePreviewSourceHidden(sourceRect.value)
    if (failed) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(120.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.medium),
            contentAlignment = Alignment.Center,
        ) {
            AppText(alt.ifBlank { "图片无法显示" })
        }
    } else {
        PageAwareAsyncImage(
            dimInDarkTheme = true,
            imageLoader = com.android.purebilibili.core.plugin.feed.PublicContentImageLoader.get(LocalContext.current),
            model = url,
            contentDescription = alt.ifBlank { "查看图片" },
            modifier = modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp)
                .clip(MaterialTheme.shapes.medium)
                .alpha(if (sourceHidden) 0f else 1f)
                .imagePreviewSourceBounds(sourceRect)
                .onGloballyPositioned { coordinates ->
                    galleryRects[pageIndex] = coordinates.boundsInWindow()
                }
                .clickable(
                    interactionSource = null,
                    indication = null,
                    enabled = !sourceHidden,
                ) {
                    prepareImagePreviewSourceTransition(sourceRect.value)
                    onClick(sourceRect.value)
                },
            contentScale = ContentScale.Fit,
            onError = { failed = true },
        )
    }
}

@Composable
private fun QuickAddSubscriptionDialog(
    onDismiss: () -> Unit,
    onAdded: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var urlInput by remember { mutableStateOf("") }
    var titleInput by remember { mutableStateOf("") }
    var groupInput by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AppAlertDialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        title = { AppText("快速添加订阅") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppText(
                    text = "可直接填写 RSS/Atom 地址，或粘贴博客/网站首页自动嗅探订阅地址。",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
                AppOutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    labelText = "网址或订阅地址",
                    placeholderText = "https://example.com",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                AppOutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    labelText = "名称（可选，留空自动识别）",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                AppOutlinedTextField(
                    value = groupInput,
                    onValueChange = { groupInput = it },
                    labelText = "分组（可选）",
                    placeholderText = "技术博客",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                errorMessage?.let { msg ->
                    AppText(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            AppDialogAction(onClick = {
                if (submitting) return@AppDialogAction
                submitting = true
                errorMessage = null
                scope.launch {
                    try {
                        val resolved = withContext(Dispatchers.IO) {
                            resolveSubscriptionCandidate(urlInput, titleInput).mapCatching { candidate ->
                                SubscriptionFeedStore.add(
                                    context = context,
                                    title = candidate.title,
                                    url = candidate.url,
                                    group = groupInput,
                                ).getOrThrow()
                                candidate
                            }
                        }
                        resolved.onSuccess { candidate ->
                            val toastText = if (candidate.discoveredFromPage) {
                                "已自动发现并订阅「${candidate.title}」"
                            } else {
                                "已订阅「${candidate.title}」"
                            }
                            AppStatusPillBus.showOrToast(context, toastText)
                            onAdded()
                        }.onFailure { error ->
                            errorMessage = error.message ?: "添加失败，请检查地址"
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        errorMessage = "添加失败，请稍后重试"
                    } finally {
                        submitting = false
                    }
                }
            }) {
                AppText(if (submitting) "识别中" else "添加")
            }
        },
        dismissButton = {
            AppDialogAction(onClick = { if (!submitting) onDismiss() }) {
                AppText("取消")
            }
        },
    )
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun SavedArticleNotesSheet(
    notes: List<SavedArticleNote>,
    onDismiss: () -> Unit,
    onOpenNoteLink: (SavedArticleNote) -> Unit,
    onDeleteNote: (SavedArticleNote) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 220.dp, max = 560.dp)
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AppText(
                text = "文章笔记（${notes.size}）",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            if (notes.isEmpty()) {
                AppText(
                    text = "还没有保存过文章笔记。在阅读器右上角点击笔记图标，或使用摘录模式即可创建。",
                    color = AppContentColors.secondaryText(),
                    modifier = Modifier.padding(vertical = 20.dp),
                )
            } else {
                LazyColumn(
                    state = rememberStatusBarLazyListState(overlay = true),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    lazyListItems(
                        items = notes,
                        key = { it.link },
                    ) { note ->
                        AppSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .clickable { onOpenNoteLink(note) },
                            color = AppSurfaceTokens.surfaceContainerHigh(),
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    AppText(
                                        text = note.noteTitle.ifBlank { note.articleTitle },
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    AppText(
                                        text = listOfNotNull(
                                            note.sourceTitle.takeIf { it.isNotBlank() },
                                            formatFeedAge(note.updatedAtEpochMs / 1000L).takeIf { it.isNotBlank() },
                                        ).joinToString(" · "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AppContentColors.secondaryText(),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                AppIconButton(onClick = { onDeleteNote(note) }) {
                                    AppIcon(
                                        Icons.Outlined.Delete,
                                        contentDescription = "删除笔记",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
private fun subscriptionSharedKey(item: ParsedFeedItem): String = "subscription:${item.sourceId}:${item.id}"

private fun feedBlocksPlainText(blocks: List<FeedBlock>): String {
    return blocks.joinToString("\n\n") { block ->
        when (block) {
            is FeedBlock.Heading -> inlinePlainText(block.inlines)
            is FeedBlock.Paragraph -> inlinePlainText(block.inlines)
            is FeedBlock.Quote -> inlinePlainText(block.inlines)
            is FeedBlock.Code -> block.text
            is FeedBlock.BulletList -> block.items.joinToString("\n") { "• ${inlinePlainText(it)}" }
            is FeedBlock.NumberedList -> block.items.mapIndexed { index, line ->
                "${index + 1}. ${inlinePlainText(line)}"
            }.joinToString("\n")
            is FeedBlock.Image -> listOf(block.alt, block.caption).filter { it.isNotBlank() }.joinToString(" ")
            is FeedBlock.EmbeddedLink -> "${block.title} ${block.url}"
            FeedBlock.Divider -> "---"
            is FeedBlock.Table -> (listOfNotNull(block.headers.takeIf { it.isNotEmpty() }) + block.rows)
                .joinToString("\n") { row -> row.joinToString(" | ") { inlinePlainText(it).trim() } }
        }
    }.trim()
}

private fun inlinePlainText(inlines: List<FeedInline>): String {
    return inlines.joinToString("") { inline ->
        when (inline) {
            is FeedInline.Text -> inline.text
            is FeedInline.Link -> inline.text
        }
    }
}

private fun copyFeedText(context: android.content.Context, text: String) {
    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
    clipboard.setPrimaryClip(android.content.ClipData.newPlainText("订阅正文", text))
    AppStatusPillBus.showOrToast(context, "已复制正文")
}

internal fun formatFeedAge(epochSec: Long?, nowSec: Long = System.currentTimeMillis() / 1000): String {
    if (epochSec == null || epochSec <= 0L) return ""
    val delta = (nowSec - epochSec).coerceAtLeast(0L)
    return when {
        delta < 60 -> "刚刚"
        delta < 3600 -> "${delta / 60}分钟前"
        delta < 86_400 -> "${delta / 3600}小时前"
        delta < 86_400 * 30 -> "${delta / 86_400}天前"
        else -> Instant.ofEpochSecond(epochSec).atZone(ZoneId.systemDefault()).toLocalDate().toString()
    }
}

private fun shareFeedArticle(context: android.content.Context, item: ParsedFeedItem) {
    val shareText = buildSubscriptionArticleShareText(item.title, item.sourceTitle, item.link)
    val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(android.content.Intent.EXTRA_SUBJECT, item.title)
        putExtra(android.content.Intent.EXTRA_TEXT, shareText)
    }
    context.startActivity(android.content.Intent.createChooser(intent, "分享文章"))
}
