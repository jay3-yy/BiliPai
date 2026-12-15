package com.android.purebilibili.feature.audio.screen

import com.android.purebilibili.app.rememberStatusBarLazyListState

import com.android.purebilibili.app.rememberStatusBarLazyGridState

import com.android.purebilibili.navigation.tabSelectedPage
import com.android.purebilibili.navigation.tabIndicatorPosition
import com.android.purebilibili.core.ui.AppContentColors

import com.android.purebilibili.navigation.animatePagerSelection

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import com.android.purebilibili.core.ui.common.verticalPriorityHorizontalPagerSwipe
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import com.android.purebilibili.core.ui.components.AppLazyVerticalGrid as LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import com.android.purebilibili.core.ui.components.AppHorizontalPager as HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Person
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppCircularProgressIndicator
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import android.os.SystemClock
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.ui.AppChromeSizeTokens
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.util.FormatUtils
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage as AsyncImage
import com.android.purebilibili.feature.audio.library.ListenVideoAlbum
import com.android.purebilibili.feature.audio.library.ListenVideoArtist
import com.android.purebilibili.feature.audio.library.ListenVideoPlaylist
import com.android.purebilibili.feature.audio.library.ListenVideoSection
import com.android.purebilibili.feature.audio.library.ListenVideoTrack
import com.android.purebilibili.feature.audio.library.filterListenVideoAlbums
import com.android.purebilibili.feature.audio.library.filterListenVideoArtists
import com.android.purebilibili.feature.audio.library.filterListenVideoPlaylists
import com.android.purebilibili.feature.audio.player.PlaybackSleepTimer
import com.android.purebilibili.feature.audio.viewmodel.ListenVideoUiState
import com.android.purebilibili.feature.audio.viewmodel.ListenVideoViewModel
import com.android.purebilibili.feature.home.components.BottomBarLiquidSegmentedControl
import com.android.purebilibili.feature.video.player.MiniPlayerManager
import com.android.purebilibili.feature.video.player.PlaylistManager
import com.android.purebilibili.feature.video.screen.AudioModeSleepTimerDialog
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import com.android.purebilibili.R
import com.android.purebilibili.core.store.PlayHistoryStore
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.feature.video.screen.AudioStartupAutoPlayGuard
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.ui.AppStatusPillBus

internal data class ListenVideoNowPlaying(
    val bvid: String,
    val title: String,
    val artist: String,
    val coverUrl: String
)

@Composable
internal fun ListenVideoRoute(
    onPlayTracks: (List<ListenVideoTrack>, String) -> Unit,
    onNowPlayingClick: (bvid: String, coverUrl: String) -> Unit,
    onLogin: () -> Unit,
    onPlayCollection: (mediaId: Long, seasonId: Long, title: String) -> Unit,
    onPlayFromHistory: (bvid: String, cid: Long, positionMs: Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ListenVideoViewModel = viewModel()
) {
    val context = LocalContext.current
    val miniPlayerManager = remember(context) { MiniPlayerManager.getInstance(context) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showPlayHistory by rememberSaveable { mutableStateOf(false) }
    var showSleepTimerDialog by rememberSaveable { mutableStateOf(false) }
    val localSleepTimer by miniPlayerManager.sleepTimer.collectAsStateWithLifecycle()
    val remoteSleepTimer by miniPlayerManager.remoteSleepTimer.collectAsStateWithLifecycle()
    val sleepTimerFinishedEvent by miniPlayerManager.sleepTimerFinishedEvent.collectAsStateWithLifecycle()
    val audioSessionActive by com.android.purebilibili.feature.audio.player.AudioNowPlayingSession.active
        .collectAsStateWithLifecycle()
    val activeSleepTimer = localSleepTimer?.takeIf { it.player === miniPlayerManager.player }?.timer
        ?: remoteSleepTimer.takeIf { miniPlayerManager.isActive }
    val sleepTimerMinutes = (activeSleepTimer as? PlaybackSleepTimer.Countdown)?.minutes
    val sleepAfterCurrent = activeSleepTimer is PlaybackSleepTimer.AfterCurrent
    val playlistState by PlaylistManager.uiState.collectAsStateWithLifecycle(
        initialValue = com.android.purebilibili.feature.video.player.PlaylistUiState()
    )
    val activeBvid = miniPlayerManager.currentBvid?.takeIf { it.isNotBlank() }
    val activeTitle = miniPlayerManager.currentTitle
    val activeOwner = miniPlayerManager.currentOwner
    val activeCover = miniPlayerManager.currentCover
    val hasActivePlayback = miniPlayerManager.isActive && (audioSessionActive || miniPlayerManager.isPlaying || activeBvid != null)
    val nowPlaying = remember(
        hasActivePlayback,
        activeBvid,
        activeTitle,
        activeOwner,
        activeCover,
        playlistState.playlist,
        playlistState.currentIndex,
    ) {
        if (!hasActivePlayback) {
            null
        } else if (activeBvid != null) {
            val playlistMatch = playlistState.playlist.firstOrNull { it.bvid == activeBvid }
            ListenVideoNowPlaying(
                bvid = activeBvid,
                title = activeTitle.ifBlank { playlistMatch?.title.orEmpty() },
                artist = activeOwner.ifBlank { playlistMatch?.owner.orEmpty() },
                coverUrl = activeCover.ifBlank { playlistMatch?.cover.orEmpty() },
            )
        } else {
            playlistState.playlist.getOrNull(playlistState.currentIndex)?.let { item ->
                ListenVideoNowPlaying(
                    bvid = item.bvid,
                    title = item.title,
                    artist = item.owner,
                    coverUrl = item.cover
                )
            }
        }
    }

    LaunchedEffect(Unit) {
        val guard = AudioStartupAutoPlayGuard
        if (guard.handled) return@LaunchedEffect
        val identity = TokenManager.accountIdentity.value
        if (SettingsManager.getListenVideoAutoResume(context).firstOrNull() != true) return@LaunchedEffect
        val session = PlayHistoryStore.lastSession(context).firstOrNull()
        if (guard.handled || identity != TokenManager.accountIdentity.value) return@LaunchedEffect
        guard.handled = true
        if (session == null || session.bvid.isBlank() || miniPlayerManager.isActive ||
            PlaylistManager.playlist.value.isNotEmpty() || state.selectedTitle.isNotBlank() || showPlayHistory
        ) return@LaunchedEffect
        viewModel.pauseBackgroundLoading()
        onPlayFromHistory(session.bvid, session.cid, session.positionMs)
    }

    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        viewModel.resumeBackgroundLoading()
    }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_PAUSE) {
        viewModel.pauseBackgroundLoading()
    }

    Box(modifier = modifier.fillMaxSize()) {
        ListenVideoScreen(
            state = state,
            nowPlaying = nowPlaying,
            sleepTimerActive = activeSleepTimer != null,
            onNowPlayingClick = onNowPlayingClick,
            onRefresh = viewModel::refresh,
            onOpenHistory = { showPlayHistory = true },
            onOpenSleepTimer = { showSleepTimerDialog = true },
            onSectionSelected = viewModel::selectSection,
            onPlaylistSelected = viewModel::openPlaylist,
            onPlaylistQuickPlay = { playlist ->
                viewModel.pauseBackgroundLoading()
                onPlayCollection(playlist.mediaId, 0L, playlist.title)
            },
            onAlbumCoverNeeded = viewModel::setAlbumCoverNeeded,
            onAlbumSelected = viewModel::openAlbum,
            onAlbumQuickPlay = { album ->
                viewModel.pauseBackgroundLoading()
                onPlayCollection(0L, album.seasonId, album.title)
            },
            onArtistSelected = viewModel::openArtist,
            onArtistQuickPlay = { artist ->
                artist.tracks.firstOrNull()?.let { first ->
                    viewModel.pauseBackgroundLoading()
                    onPlayTracks(artist.tracks, first.bvid)
                }
            },
            onCloseDetail = viewModel::closeDetail,
            onRetryDetail = viewModel::retryDetail,
            onRetryIndex = viewModel::retryFailedIndex,
            onTrackSelected = { tracks, bvid ->
                viewModel.closeDetail()
                viewModel.pauseBackgroundLoading()
                onPlayTracks(tracks, bvid)
            },
            onLogin = onLogin,
            modifier = Modifier.fillMaxSize()
        )
        com.android.purebilibili.feature.video.ui.components.SleepTimerGoodnightOverlay(
            event = sleepTimerFinishedEvent,
            onExtend15Minutes = { miniPlayerManager.extendAfterSleepTimer() },
            onDismiss = {
                sleepTimerFinishedEvent?.let { miniPlayerManager.consumeSleepTimerFinishedEvent(it.id) }
            },
            extendLabel = stringResource(R.string.w13_aud_extend_15m),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        )
    }

    if (showPlayHistory) {
        PlayHistorySheet(
            onPlay = { entry ->
                showPlayHistory = false
                viewModel.pauseBackgroundLoading()
                onPlayFromHistory(entry.bvid, entry.cid, 0L)
            },
            onDismiss = { showPlayHistory = false },
        )
    }

    if (showSleepTimerDialog) {
        val currentPlayingItem = playlistState.playlist.getOrNull(playlistState.currentIndex)
        val activeAfterCurrentTarget = currentPlayingItem?.let { it.bvid to it.cid }
            ?: activeBvid?.let { it to miniPlayerManager.currentCid }
        AudioModeSleepTimerDialog(
            currentMinutes = sleepTimerMinutes,
            sleepAfterCurrent = sleepAfterCurrent,
            onSleepAfterCurrent = if (activeAfterCurrentTarget != null || sleepAfterCurrent) {
                {
                    val applied = if (sleepAfterCurrent) {
                        miniPlayerManager.setActiveSleepTimer(null)
                    } else if (activeAfterCurrentTarget != null) {
                        miniPlayerManager.setActiveSleepTimer(
                            PlaybackSleepTimer.AfterCurrent(
                                activeAfterCurrentTarget.first,
                                activeAfterCurrentTarget.second,
                            )
                        )
                    } else {
                        false
                    }
                    if (!applied) {
                        AppStatusPillBus.showOrToast(context, context.getString(R.string.w13_aud_start_playback_for_timer))
                    } else if (sleepAfterCurrent) {
                        AppStatusPillBus.showOrToast(context, context.getString(R.string.w13_aud_timer_cancelled))
                    } else {
                        AppStatusPillBus.showOrToast(context, context.getString(R.string.w13_aud_pause_after_track))
                    }
                    showSleepTimerDialog = false
                }
            } else {
                null
            },
            onDismiss = { showSleepTimerDialog = false },
            onSelectPreset = { minutes ->
                val timer = minutes?.let {
                    PlaybackSleepTimer.Countdown(it, SystemClock.elapsedRealtime() + it * 60_000L)
                }
                if (!miniPlayerManager.setActiveSleepTimer(timer)) {
                    AppStatusPillBus.showOrToast(context, context.getString(R.string.w13_aud_start_playback_for_timer))
                } else {
                    AppStatusPillBus.showOrToast(
                        context,
                        if (minutes == null) context.getString(R.string.w13_aud_timer_cancelled) else context.getString(R.string.w13_aud_stop_in_minutes_fmt, minutes))
                }
                showSleepTimerDialog = false
            },
            onConfirmCustom = { minutes ->
                val timer = PlaybackSleepTimer.Countdown(
                    minutes,
                    SystemClock.elapsedRealtime() + minutes * 60_000L
                )
                if (!miniPlayerManager.setActiveSleepTimer(timer)) {
                    AppStatusPillBus.showOrToast(context, context.getString(R.string.w13_aud_start_playback_for_timer))
                } else {
                    AppStatusPillBus.showOrToast(context, context.getString(R.string.w13_aud_stop_in_minutes_fmt, minutes))
                }
                showSleepTimerDialog = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ListenVideoScreen(
    state: ListenVideoUiState,
    nowPlaying: ListenVideoNowPlaying?,
    sleepTimerActive: Boolean = false,
    onNowPlayingClick: (bvid: String, coverUrl: String) -> Unit,
    onRefresh: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSleepTimer: () -> Unit = {},
    onSectionSelected: (ListenVideoSection) -> Unit,
    onPlaylistSelected: (ListenVideoPlaylist) -> Unit,
    onPlaylistQuickPlay: (ListenVideoPlaylist) -> Unit = onPlaylistSelected,
    onAlbumCoverNeeded: (Long, String, Boolean) -> Unit,
    onAlbumSelected: (ListenVideoAlbum) -> Unit,
    onAlbumQuickPlay: (ListenVideoAlbum) -> Unit = onAlbumSelected,
    onArtistSelected: (ListenVideoArtist) -> Unit,
    onArtistQuickPlay: (ListenVideoArtist) -> Unit = onArtistSelected,
    onCloseDetail: () -> Unit,
    onRetryDetail: () -> Unit,
    onRetryIndex: () -> Unit,
    onTrackSelected: (List<ListenVideoTrack>, String) -> Unit,
    onLogin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sectionLabels = listOf(stringResource(R.string.w13_aud_tab_playlists), stringResource(R.string.w13_aud_tab_albums), stringResource(R.string.w13_aud_tab_artists))
    LaunchedEffect(Unit) {
        com.android.purebilibili.core.util.AnalyticsHelper.logScreenView("ListenVideoScreen")
    }
    val pagerState = rememberPagerState(
        initialPage = state.section.ordinal,
        pageCount = { ListenVideoSection.entries.size }
    )
    var isSearchExpanded by rememberSaveable { mutableStateOf(false) }
    var filterQuery by rememberSaveable { mutableStateOf("") }
    val filteredPlaylists = remember(state.playlists, filterQuery) {
        filterListenVideoPlaylists(state.playlists, filterQuery)
    }
    val filteredAlbums = remember(state.albums, filterQuery) {
        filterListenVideoAlbums(state.albums, filterQuery)
    }
    val filteredArtists = remember(state.artists, filterQuery) {
        filterListenVideoArtists(state.artists, filterQuery)
    }
    val scope = rememberCoroutineScope()
    val listenBackdropSource = com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource()
    val listenBackdrop = listenBackdropSource.backdrop
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val chromeBackground = AppSurfaceTokens.chromeBackground()
    val backgroundBrush = remember(primaryContainer, chromeBackground) {
        Brush.verticalGradient(
            listOf(
                primaryContainer.copy(alpha = 0.34f),
                chromeBackground,
                chromeBackground
            )
        )
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page -> onSectionSelected(ListenVideoSection.entries[page]) }
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize()
    ) {
        val layout = resolveListenVideoLayout(maxWidth.value.toInt())
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(listenBackdropSource.modifier)
                .background(backgroundBrush),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            ListenVideoHeader(
                nowPlaying = nowPlaying,
                isRefreshing = state.isLoading,
                isSearchExpanded = isSearchExpanded,
                hasActiveFilter = filterQuery.isNotBlank(),
                sleepTimerActive = sleepTimerActive,
                onNowPlayingClick = onNowPlayingClick,
                onToggleSearch = {
                    if (isSearchExpanded) {
                        isSearchExpanded = false
                        filterQuery = ""
                    } else {
                        isSearchExpanded = true
                    }
                },
                onOpenSleepTimer = onOpenSleepTimer,
                onRefresh = onRefresh,
                onOpenHistory = onOpenHistory,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            )
            if (isSearchExpanded) {
                AppOutlinedTextField(
                    value = filterQuery,
                    onValueChange = { filterQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, bottom = 10.dp),
                    placeholderText = stringResource(R.string.w13_aud_filter_hint),
                    singleLine = true,
                    leadingIcon = {
                        AppIcon(MusicPlayerIcons.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    },
                    trailingIcon = if (filterQuery.isNotEmpty()) {
                        {
                            AppIconButton(onClick = { filterQuery = "" }) {
                                AppIcon(MusicPlayerIcons.Close, contentDescription = stringResource(R.string.w13_clear_filter), modifier = Modifier.size(16.dp))
                            }
                        }
                    } else {
                        null
                    },
                )
            }
            BottomBarLiquidSegmentedControl(
                // Glass indicator fills the measured slot; native geometry keeps its defaults.
                liquidGlassAdaptIndicatorToLabel = !com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled,
                items = sectionLabels,
                selectedIndex = pagerState.tabSelectedPage,
                onSelected = { index ->
                    scope.launch { animatePagerSelection(pagerState, index) }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                height = AppChromeSizeTokens.BottomBarMatchedSegmentedControlHeightDp.dp,
                indicatorHeight = AppChromeSizeTokens.BottomBarMatchedSegmentedIndicatorHeightDp.dp,
                // Center only the compact glass rail; native tabs retain their layout.
                centerGlassContent = true,
                preferInlineContentStyle = false,
                miuixBackdrop = listenBackdrop,
                liquidGlassEffectsEnabled = true,
                dragSelectionEnabled = sectionLabels.size > 1,
                tapPressRefractionEnabled = true,
                indicatorPositionProvider = {
                    pagerState.tabIndicatorPosition
                },
                isScrollInProgressProvider = { pagerState.isScrollInProgress },
                externalPagerMotionEffectsEnabled = true,
            )
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = false,
                modifier = Modifier.weight(1f)
                    .verticalPriorityHorizontalPagerSwipe(pagerState),
            ) { page ->
                ListenVideoPage(
                    section = ListenVideoSection.entries[page],
                    state = state,
                    filteredPlaylists = filteredPlaylists,
                    filteredAlbums = filteredAlbums,
                    filteredArtists = filteredArtists,
                    filterQuery = filterQuery,
                    onClearFilter = { filterQuery = "" },
                    layout = layout,
                    onPlaylistSelected = onPlaylistSelected,
                    onPlaylistQuickPlay = onPlaylistQuickPlay,
                    onAlbumCoverNeeded = onAlbumCoverNeeded,
                    onAlbumSelected = onAlbumSelected,
                    onAlbumQuickPlay = onAlbumQuickPlay,
                    onArtistSelected = onArtistSelected,
                    onArtistQuickPlay = onArtistQuickPlay,
                    onRetryIndex = onRetryIndex,
                    onRefresh = onRefresh,
                    onLogin = onLogin,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    if (state.selectedTitle.isNotBlank()) {
        AppModalBottomSheet(
            onDismissRequest = onCloseDetail,
            containerColor = AppSurfaceTokens.surface().copy(alpha = 0.96f)
        ) {
            ListenVideoTrackSheet(
                title = state.selectedTitle,
                tracks = state.selectedTracks,
                isLoading = state.isDetailLoading,
                error = state.detailError,
                onClose = onCloseDetail,
                onRetry = onRetryDetail,
                onTrackSelected = onTrackSelected,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ListenVideoHeader(
    nowPlaying: ListenVideoNowPlaying?,
    isRefreshing: Boolean,
    isSearchExpanded: Boolean,
    hasActiveFilter: Boolean,
    sleepTimerActive: Boolean,
    onNowPlayingClick: (bvid: String, coverUrl: String) -> Unit,
    onToggleSearch: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onRefresh: () -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                AppText(
                    text = stringResource(R.string.w13_listen_video),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                AppText(
                    text = stringResource(R.string.w13_aud_library_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppContentColors.secondaryText()
                )
            }
            AppIconButton(onClick = onToggleSearch, modifier = Modifier.size(40.dp)) {
                AppIcon(
                    imageVector = MusicPlayerIcons.Search,
                    contentDescription = stringResource(if (isSearchExpanded) R.string.w13_aud_collapse_filter_cd else R.string.w13_aud_filter_content_cd),
                    tint = if (isSearchExpanded || hasActiveFilter) AppContentColors.accent() else AppContentColors.primaryText(),
                    modifier = Modifier.size(20.dp),
                )
            }
            AppIconButton(onClick = onOpenSleepTimer, modifier = Modifier.size(40.dp)) {
                AppIcon(
                    imageVector = MusicPlayerIcons.Timer,
                    contentDescription = stringResource(R.string.w13_sleep_timer),
                    tint = if (sleepTimerActive) AppContentColors.accent() else AppContentColors.primaryText(),
                    modifier = Modifier.size(20.dp),
                )
            }
            AppIconButton(onClick = onOpenHistory, modifier = Modifier.size(40.dp)) {
                AppIcon(
                    imageVector = MusicPlayerIcons.History,
                    contentDescription = stringResource(R.string.w13_recent_played),
                    modifier = Modifier.size(20.dp),
                )
            }
            AppIconButton(
                onClick = onRefresh,
                enabled = !isRefreshing,
                modifier = Modifier.size(40.dp)
            ) {
                AppIcon(
                    imageVector = MusicPlayerIcons.Refresh,
                    contentDescription = stringResource(R.string.w13_aud_refresh_library_cd),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        nowPlaying?.let { item ->
            val sizedNowPlayingCover = remember(item.coverUrl) {
                FormatUtils.buildSizedImageUrl(item.coverUrl, width = 160, height = 160)
            }
            AppSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNowPlayingClick(item.bvid, item.coverUrl) },
                shape = AppShapes.container(ContainerLevel.Card),
                color = AppSurfaceTokens.surface().copy(alpha = 0.58f),
                // primary 描边区分「正在播放」与下方实体卡
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    AppContentColors.accent().copy(alpha = 0.45f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PageAwareAsyncImage(
                        model = sizedNowPlayingCover,
                        contentDescription = null,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(AppShapes.container(ContainerLevel.Field)),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppIcon(
                                MusicPlayerIcons.LyricsNote,
                                contentDescription = null,
                                tint = AppContentColors.accent(),
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            AppText(
                                text = stringResource(R.string.w13_now_playing),
                                style = MaterialTheme.typography.labelSmall,
                                color = AppContentColors.accent()
                            )
                        }
                        AppText(
                            text = item.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.SemiBold
                        )
                        AppText(
                            text = item.artist,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ListenVideoPage(
    section: ListenVideoSection,
    state: ListenVideoUiState,
    filteredPlaylists: List<ListenVideoPlaylist>,
    filteredAlbums: List<ListenVideoAlbum>,
    filteredArtists: List<ListenVideoArtist>,
    filterQuery: String,
    onClearFilter: () -> Unit,
    layout: ListenVideoLayout,
    onPlaylistSelected: (ListenVideoPlaylist) -> Unit,
    onPlaylistQuickPlay: (ListenVideoPlaylist) -> Unit,
    onAlbumCoverNeeded: (Long, String, Boolean) -> Unit,
    onAlbumSelected: (ListenVideoAlbum) -> Unit,
    onAlbumQuickPlay: (ListenVideoAlbum) -> Unit,
    onArtistSelected: (ListenVideoArtist) -> Unit,
    onArtistQuickPlay: (ListenVideoArtist) -> Unit,
    onRetryIndex: () -> Unit,
    onRefresh: () -> Unit,
    onLogin: () -> Unit,
    modifier: Modifier = Modifier
) {
    when {
        !state.isLoggedIn -> ListenVideoMessage(
            title = stringResource(R.string.w13_aud_login_to_view),
            actionLabel = stringResource(R.string.w13_go_login),
            onAction = onLogin,
            modifier = modifier
        )

        state.isLoading -> Box(modifier = modifier, contentAlignment = Alignment.Center) {
            AdaptiveLoadingIndicator()
        }

        state.error != null && state.playlists.isEmpty() -> ListenVideoMessage(
            title = state.error,
            actionLabel = stringResource(R.string.w13_retry),
            onAction = onRefresh,
            modifier = modifier
        )

        else -> when (section) {
            ListenVideoSection.PLAYLISTS -> ListenVideoPlaylistPage(
                playlists = filteredPlaylists,
                filterQuery = filterQuery,
                onClearFilter = onClearFilter,
                layout = layout,
                onSelected = onPlaylistSelected,
                onQuickPlay = onPlaylistQuickPlay,
                modifier = modifier
            )

            ListenVideoSection.ALBUMS -> ListenVideoAlbumPage(
                albums = filteredAlbums,
                filterQuery = filterQuery,
                onClearFilter = onClearFilter,
                layout = layout,
                isIndexing = state.isIndexing,
                indexedCount = state.indexedFolderCount,
                totalCount = state.totalFolderCount,
                failedFolderCount = state.failedFolderIds.size,
                indexErrorMessage = state.error,
                onRetryIndex = onRetryIndex,
                onAlbumCoverNeeded = onAlbumCoverNeeded,
                onSelected = onAlbumSelected,
                onQuickPlay = onAlbumQuickPlay,
                modifier = modifier
            )

            ListenVideoSection.ARTISTS -> ListenVideoArtistPage(
                artists = filteredArtists,
                filterQuery = filterQuery,
                onClearFilter = onClearFilter,
                layout = layout,
                isIndexing = state.isIndexing,
                indexedCount = state.indexedFolderCount,
                totalCount = state.totalFolderCount,
                failedFolderCount = state.failedFolderIds.size,
                indexErrorMessage = state.error,
                onRetryIndex = onRetryIndex,
                onSelected = onArtistSelected,
                onQuickPlay = onArtistQuickPlay,
                modifier = modifier
            )
        }
    }
}

@Composable
private fun ListenVideoPlaylistPage(
    playlists: List<ListenVideoPlaylist>,
    filterQuery: String,
    onClearFilter: () -> Unit,
    layout: ListenVideoLayout,
    onSelected: (ListenVideoPlaylist) -> Unit,
    onQuickPlay: (ListenVideoPlaylist) -> Unit,
    modifier: Modifier = Modifier
) {
    if (playlists.isEmpty()) {
        if (filterQuery.isNotBlank()) {
            ListenVideoMessage(
                title = stringResource(R.string.w13_aud_no_matching_playlist_fmt, filterQuery.trim()),
                actionLabel = stringResource(R.string.w13_clear_filter),
                onAction = onClearFilter,
                modifier = modifier
            )
        } else {
            ListenVideoMessage(stringResource(R.string.w13_aud_no_playable_folders), modifier = modifier)
        }
        return
    }
    if (layout == ListenVideoLayout.WIDE_GRID) {
        LazyVerticalGrid(
            state = rememberStatusBarLazyGridState(),
            columns = GridCells.Adaptive(220.dp),
            modifier = modifier,
            contentPadding = libraryContentPadding(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(playlists, key = ListenVideoPlaylist::mediaId, contentType = { "playlist_card" }) { playlist ->
                MusicEntityCard(
                    title = playlist.title,
                    subtitle = stringResource(R.string.w13_aud_playlist_count_fmt, playlist.trackCount),
                    coverUrl = playlist.coverUrl,
                    fallbackIcon = Icons.Filled.LibraryMusic,
                    onClick = { onSelected(playlist) },
                    onQuickPlay = { onQuickPlay(playlist) },
                    alignTitleLines = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    } else {
        LazyColumn(
            state = rememberStatusBarLazyListState(),
            modifier = modifier,
            contentPadding = libraryContentPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(playlists, key = ListenVideoPlaylist::mediaId, contentType = { "playlist_card" }) { playlist ->
                MusicEntityCard(
                    title = playlist.title,
                    subtitle = stringResource(R.string.w13_aud_playlist_count_fmt, playlist.trackCount),
                    coverUrl = playlist.coverUrl,
                    fallbackIcon = Icons.Filled.LibraryMusic,
                    onClick = { onSelected(playlist) },
                    onQuickPlay = { onQuickPlay(playlist) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun ListenVideoAlbumPage(
    albums: List<ListenVideoAlbum>,
    filterQuery: String,
    onClearFilter: () -> Unit,
    layout: ListenVideoLayout,
    isIndexing: Boolean,
    indexedCount: Int,
    totalCount: Int,
    failedFolderCount: Int,
    indexErrorMessage: String?,
    onRetryIndex: () -> Unit,
    onAlbumCoverNeeded: (Long, String, Boolean) -> Unit,
    onSelected: (ListenVideoAlbum) -> Unit,
    onQuickPlay: (ListenVideoAlbum) -> Unit,
    modifier: Modifier = Modifier
) {
    if (albums.isEmpty() && !isIndexing) {
        if (filterQuery.isNotBlank()) {
            ListenVideoMessage(
                title = stringResource(R.string.w13_aud_no_matching_album_fmt, filterQuery.trim()),
                actionLabel = stringResource(R.string.w13_clear_filter),
                onAction = onClearFilter,
                modifier = modifier
            )
        } else {
            ListenVideoMessage(
                title = if (failedFolderCount > 0) (indexErrorMessage ?: stringResource(R.string.w13_aud_partial_index_failed)) else stringResource(R.string.w13_aud_no_albums_yet),
                actionLabel = if (failedFolderCount > 0) stringResource(R.string.w13_retry) else null,
                onAction = onRetryIndex,
                modifier = modifier
            )
        }
        return
    }
    Column(modifier = modifier) {
        ListenVideoIndexProgress(isIndexing, indexedCount, totalCount)
        if (!isIndexing && failedFolderCount > 0) {
            ListenVideoIndexFailureBanner(
                message = indexErrorMessage ?: stringResource(R.string.w13_aud_folders_unindexed_fmt, failedFolderCount),
                onRetry = onRetryIndex
            )
        }
        if (layout == ListenVideoLayout.WIDE_GRID) {
            LazyVerticalGrid(
                state = rememberStatusBarLazyGridState(),
                columns = GridCells.Adaptive(220.dp),
                modifier = Modifier.weight(1f),
                contentPadding = libraryContentPadding(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(albums, key = ListenVideoAlbum::seasonId, contentType = { "album_card" }) { album ->
                    MusicEntityCard(
                        title = album.title,
                        subtitle = album.artistName.ifBlank { stringResource(R.string.w13_aud_album_count_fmt, album.trackCount) },
                        coverUrl = album.coverUrl,
                        albumId = album.seasonId,
                        onAlbumCoverNeeded = onAlbumCoverNeeded,
                        fallbackIcon = Icons.Filled.Album,
                        onClick = { onSelected(album) },
                        onQuickPlay = { onQuickPlay(album) },
                        alignTitleLines = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        } else {
            LazyColumn(
                state = rememberStatusBarLazyListState(),
                modifier = Modifier.weight(1f),
                contentPadding = libraryContentPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(albums, key = ListenVideoAlbum::seasonId, contentType = { "album_card" }) { album ->
                    MusicEntityCard(
                        title = album.title,
                        subtitle = album.artistName.ifBlank { stringResource(R.string.w13_aud_album_count_fmt, album.trackCount) },
                        coverUrl = album.coverUrl,
                        albumId = album.seasonId,
                        onAlbumCoverNeeded = onAlbumCoverNeeded,
                        fallbackIcon = Icons.Filled.Album,
                        onClick = { onSelected(album) },
                        onQuickPlay = { onQuickPlay(album) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun ListenVideoArtistPage(
    artists: List<ListenVideoArtist>,
    filterQuery: String,
    onClearFilter: () -> Unit,
    layout: ListenVideoLayout,
    isIndexing: Boolean,
    indexedCount: Int,
    totalCount: Int,
    failedFolderCount: Int,
    indexErrorMessage: String?,
    onRetryIndex: () -> Unit,
    onSelected: (ListenVideoArtist) -> Unit,
    onQuickPlay: (ListenVideoArtist) -> Unit,
    modifier: Modifier = Modifier
) {
    if (artists.isEmpty() && !isIndexing) {
        if (filterQuery.isNotBlank()) {
            ListenVideoMessage(
                title = stringResource(R.string.w13_aud_no_matching_artist_fmt, filterQuery.trim()),
                actionLabel = stringResource(R.string.w13_clear_filter),
                onAction = onClearFilter,
                modifier = modifier
            )
        } else {
            ListenVideoMessage(
                title = if (failedFolderCount > 0) (indexErrorMessage ?: stringResource(R.string.w13_aud_partial_index_failed)) else stringResource(R.string.w13_aud_no_artists_yet),
                actionLabel = if (failedFolderCount > 0) stringResource(R.string.w13_retry) else null,
                onAction = onRetryIndex,
                modifier = modifier
            )
        }
        return
    }
    Column(modifier = modifier) {
        ListenVideoIndexProgress(isIndexing, indexedCount, totalCount)
        if (!isIndexing && failedFolderCount > 0) {
            ListenVideoIndexFailureBanner(
                message = indexErrorMessage ?: stringResource(R.string.w13_aud_folders_unindexed_fmt, failedFolderCount),
                onRetry = onRetryIndex
            )
        }
        if (layout == ListenVideoLayout.WIDE_GRID) {
            LazyVerticalGrid(
                state = rememberStatusBarLazyGridState(),
                columns = GridCells.Adaptive(220.dp),
                modifier = Modifier.weight(1f),
                contentPadding = libraryContentPadding(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(artists, key = ListenVideoArtist::mid, contentType = { "artist_card" }) { artist ->
                    MusicEntityCard(
                        title = artist.name,
                        subtitle = stringResource(R.string.w13_aud_artist_count_fmt, artist.tracks.size),
                        coverUrl = artist.avatarUrl,
                        fallbackIcon = Icons.Filled.Person,
                        circularCover = true,
                        onClick = { onSelected(artist) },
                        onQuickPlay = { onQuickPlay(artist) },
                        alignTitleLines = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        } else {
            LazyColumn(
                state = rememberStatusBarLazyListState(),
                modifier = Modifier.weight(1f),
                contentPadding = libraryContentPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(artists, key = ListenVideoArtist::mid, contentType = { "artist_card" }) { artist ->
                    MusicEntityCard(
                        title = artist.name,
                        subtitle = stringResource(R.string.w13_aud_artist_count_fmt, artist.tracks.size),
                        coverUrl = artist.avatarUrl,
                        fallbackIcon = Icons.Filled.Person,
                        circularCover = true,
                        onClick = { onSelected(artist) },
                        onQuickPlay = { onQuickPlay(artist) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun ListenVideoIndexFailureBanner(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AppText(
            text = message,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = AppContentColors.secondaryText(),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        AppTextButton(onClick = onRetry) {
            AppText(stringResource(R.string.w13_retry))
        }
    }
}

@Composable
private fun ListenVideoIndexProgress(
    isIndexing: Boolean,
    indexedCount: Int,
    totalCount: Int,
    modifier: Modifier = Modifier
) {
    if (!isIndexing) return
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppCircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        AppText(
            text = stringResource(R.string.w13_aud_indexing_folders_fmt, indexedCount, totalCount),
            style = MaterialTheme.typography.bodySmall,
            color = AppContentColors.secondaryText()
        )
    }
}

@Composable
private fun MusicEntityCard(
    title: String,
    subtitle: String,
    coverUrl: String,
    fallbackIcon: ImageVector,
    onClick: () -> Unit,
    onQuickPlay: () -> Unit,
    modifier: Modifier = Modifier,
    albumId: Long? = null,
    onAlbumCoverNeeded: ((Long, String, Boolean) -> Unit)? = null,
    circularCover: Boolean = false,
    alignTitleLines: Boolean = false,
) {
    val borderColor = AppContentColors.primaryText().copy(alpha = 0.12f)
    val cardBorder = remember(borderColor) {
        androidx.compose.foundation.BorderStroke(1.dp, borderColor)
    }
    val sizedCoverUrl = remember(coverUrl) {
        FormatUtils.buildSizedImageUrl(coverUrl, width = 240, height = 240)
    }
    var imageFailed by remember(coverUrl) { mutableStateOf(false) }
    val needsCover = sizedCoverUrl.isBlank() || imageFailed
    if (albumId != null && onAlbumCoverNeeded != null && needsCover && LocalPageImageLoadingAllowed.current) {
        DisposableEffect(albumId, coverUrl) {
            onAlbumCoverNeeded(albumId, coverUrl, true)
            onDispose { onAlbumCoverNeeded(albumId, coverUrl, false) }
        }
    }
    AppSurface(
        modifier = modifier
            .heightIn(min = 92.dp)
            .clickable(onClick = onClick),
        shape = AppShapes.borderedContainer(ContainerLevel.Card),
        color = AppSurfaceTokens.surface().copy(alpha = 0.62f),
        border = cardBorder
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(
                        if (circularCover) CircleShape else AppShapes.container(ContainerLevel.Dialog)
                    )
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                if (!needsCover) {
                    PageAwareAsyncImage(
                        model = sizedCoverUrl,
                        onError = { if (albumId != null) imageFailed = true },
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    AppIcon(
                        imageVector = fallbackIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                AppText(
                    text = title,
                    minLines = if (alignTitleLines) 2 else 1,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                AppText(
                    text = subtitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText()
                )
            }
            AppIconButton(onClick = onQuickPlay, modifier = Modifier.size(40.dp)) {
                AppIcon(
                    MusicPlayerIcons.Play,
                    contentDescription = stringResource(R.string.w13_aud_play_title_fmt, title),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun ListenVideoMessage(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: () -> Unit = {}
) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AppIcon(
            Icons.Filled.LibraryMusic,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = AppContentColors.accent()
        )
        Spacer(modifier = Modifier.height(12.dp))
        AppText(title, style = MaterialTheme.typography.titleMedium)
        actionLabel?.let { label ->
            Spacer(modifier = Modifier.height(16.dp))
            AppButton(onClick = onAction, modifier = Modifier.height(48.dp)) {
                AppText(label)
            }
        }
    }
}

@Composable
private fun ListenVideoTrackSheet(
    title: String,
    tracks: List<ListenVideoTrack>,
    isLoading: Boolean,
    error: String?,
    onClose: () -> Unit,
    onRetry: () -> Unit,
    onTrackSelected: (List<ListenVideoTrack>, String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.navigationBarsPadding()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                AppText(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!isLoading && error == null && tracks.isNotEmpty()) {
                    AppText(
                        text = stringResource(R.string.w13_aud_track_count_fmt, tracks.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText()
                    )
                }
            }
            if (!isLoading && error == null && tracks.isNotEmpty()) {
                AppTextButton(onClick = { onTrackSelected(tracks, tracks.first().bvid) }) {
                    AppText(stringResource(R.string.w13_play_all))
                }
            }
            AppIconButton(onClick = onClose) {
                AppIcon(
                    MusicPlayerIcons.Close,
                    contentDescription = stringResource(R.string.w13_aud_close_tracklist_cd),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        when {
            isLoading -> Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
                contentAlignment = Alignment.Center
            ) {
                AdaptiveLoadingIndicator()
            }

            error != null -> ListenVideoMessage(
                title = error,
                actionLabel = stringResource(R.string.w13_retry),
                onAction = onRetry,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
            )

            tracks.isEmpty() -> ListenVideoMessage(
                title = stringResource(R.string.w13_aud_no_playable_in_list),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
            )

            else -> LazyColumn(
                state = rememberStatusBarLazyListState(),
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 20.dp)
            ) {
                items(tracks, key = ListenVideoTrack::bvid, contentType = { "track_row" }) { track ->
                    val sizedTrackCover = remember(track.coverUrl) {
                        FormatUtils.buildSizedImageUrl(track.coverUrl, width = 200, height = 200)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onTrackSelected(tracks, track.bvid) }
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PageAwareAsyncImage(
                            model = sizedTrackCover,
                            contentDescription = null,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(AppShapes.container(ContainerLevel.Field)),
                            contentScale = ContentScale.Crop
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            AppText(
                                track.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = FontWeight.SemiBold
                            )
                            AppText(
                                track.artistName,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText()
                            )
                        }
                        AppIcon(
                            MusicPlayerIcons.Play,
                            contentDescription = stringResource(R.string.w13_aud_play_title_fmt, track.title),
                            modifier = Modifier.size(18.dp),
                            tint = AppContentColors.secondaryText(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun libraryContentPadding(): PaddingValues {
    val bottomDockClearance = com.android.purebilibili.core.ui.LocalBottomBarContentPadding.current
    return PaddingValues(
        start = 20.dp,
        top = 10.dp,
        end = 20.dp,
        bottom = maxOf(120.dp, bottomDockClearance),
    )
}
