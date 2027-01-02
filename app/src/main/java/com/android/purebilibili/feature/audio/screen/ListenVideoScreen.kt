package com.android.purebilibili.feature.audio.screen

import com.android.purebilibili.app.rememberStatusBarLazyListState

import com.android.purebilibili.app.rememberStatusBarLazyGridState

import com.android.purebilibili.navigation.tabSelectedPage
import com.android.purebilibili.navigation.tabIndicatorPosition
import com.android.purebilibili.core.ui.AppContentColors

import com.android.purebilibili.navigation.animatePagerSelection

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import com.android.purebilibili.core.ui.common.verticalPriorityHorizontalPagerSwipe
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import com.android.purebilibili.core.ui.components.AppLazyVerticalGrid as LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import com.android.purebilibili.core.ui.components.AppHorizontalPager as HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppCircularProgressIndicator
import com.android.purebilibili.core.ui.components.AppDropdownMenu
import com.android.purebilibili.core.ui.components.AppDropdownMenuItem
import com.android.purebilibili.core.ui.components.AppGlassMenuAnchor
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
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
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
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.MoreHoriz
import com.android.purebilibili.core.store.LISTEN_SECTION_KEY_LOCAL
import com.android.purebilibili.core.store.LISTEN_SECTION_KEY_PLAYLISTS
import com.android.purebilibili.core.store.ListenSectionLastPlayed
import com.android.purebilibili.core.store.ListenVideoBlacklistEntry
import com.android.purebilibili.core.store.ListenVideoBlacklistStore
import com.android.purebilibili.core.store.filterBlacklistedPlaylistItems
import com.android.purebilibili.core.store.LocalAudioTrack
import com.android.purebilibili.core.store.LocalPlaylist
import com.android.purebilibili.core.store.LocalPlaylistItem
import com.android.purebilibili.core.store.formatListenSectionLastPlayedSubtitle
import com.android.purebilibili.core.store.shouldShowListenSectionLastPlayedCard
import com.android.purebilibili.feature.video.player.ExternalPlaylistSource
import com.android.purebilibili.feature.audio.local.AddToMixedPlaylistSheet
import com.android.purebilibili.feature.audio.local.CreateMixedPlaylistDialog
import com.android.purebilibili.feature.audio.local.LocalAudioLibraryPage
import com.android.purebilibili.feature.audio.local.LocalAudioManageSheet
import com.android.purebilibili.feature.audio.local.LocalAudioPermissionHelper
import com.android.purebilibili.feature.audio.local.LocalAudioPickerMode
import com.android.purebilibili.feature.audio.local.LocalAudioPickerSheet
import com.android.purebilibili.feature.audio.local.LocalAudioTrackDeleteDialogs
import com.android.purebilibili.feature.audio.local.LocalAudioUiState
import com.android.purebilibili.feature.audio.local.LocalAudioViewModel
import com.android.purebilibili.feature.audio.local.MixedPlaylistDetailSheet
import com.android.purebilibili.feature.audio.local.TrackMixActionSheet
import com.android.purebilibili.feature.audio.local.toLocalPlaylistItem
import com.android.purebilibili.feature.audio.local.toPlaylistItem
import com.android.purebilibili.feature.video.player.PlaylistItem
import com.android.purebilibili.feature.audio.library.ListenVideoAlbum
import com.android.purebilibili.feature.audio.library.ListenVideoArtist
import com.android.purebilibili.feature.audio.library.ListenVideoPlaylist
import com.android.purebilibili.feature.audio.library.ListenVideoSection
import com.android.purebilibili.feature.audio.library.ListenVideoSectionPreferences
import com.android.purebilibili.feature.audio.library.ListenVideoTrack
import com.android.purebilibili.feature.audio.library.displayTitle
import com.android.purebilibili.feature.audio.library.filterListenVideoAlbums
import com.android.purebilibili.feature.audio.library.filterListenVideoArtists
import com.android.purebilibili.feature.audio.library.filterListenVideoPlaylists
import com.android.purebilibili.feature.audio.library.reconcileListenVideoSectionPreferences
import com.android.purebilibili.feature.audio.library.resolveDefaultListenVideoSection
import com.android.purebilibili.feature.audio.library.resolveVisibleListenVideoSections
import com.android.purebilibili.feature.audio.library.serializeHiddenListenVideoSections
import com.android.purebilibili.feature.audio.library.toggleListenVideoSectionVisibility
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
    onPlayPlaylistItems: (List<PlaylistItem>, Int, Boolean) -> Unit = { items, startIndex, _ ->
        val tracks = items.map {
            ListenVideoTrack(
                bvid = it.bvid,
                cid = it.cid,
                title = it.title,
                coverUrl = it.cover,
                durationMs = it.duration * 1_000L,
                artistId = 0L,
                artistName = it.owner,
                artistAvatarUrl = it.ownerFace,
            )
        }
        items.getOrNull(startIndex)?.let { onPlayTracks(tracks, it.bvid) }
    },
    onNowPlayingClick: (bvid: String, coverUrl: String) -> Unit,
    onLogin: () -> Unit,
    onPlayCollection: (mediaId: Long, seasonId: Long, title: String) -> Unit,
    onPlayFromHistory: (bvid: String, cid: Long, positionMs: Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ListenVideoViewModel = viewModel(),
    localAudioViewModel: LocalAudioViewModel = viewModel(),
) {
    val context = LocalContext.current
    val miniPlayerManager = remember(context) { MiniPlayerManager.getInstance(context) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val localState by localAudioViewModel.uiState.collectAsStateWithLifecycle()
    var showPlayHistory by rememberSaveable { mutableStateOf(false) }
    var showSleepTimerDialog by rememberSaveable { mutableStateOf(false) }
    var showSectionCustomizeDialog by rememberSaveable { mutableStateOf(false) }
    var showBlacklistSheet by rememberSaveable { mutableStateOf(false) }
    var showLocalManageSheet by rememberSaveable { mutableStateOf(false) }
    val blacklistEntries by ListenVideoBlacklistStore.entriesFlow.collectAsStateWithLifecycle()
    val blockedBvids by ListenVideoBlacklistStore.blockedBvidsFlow.collectAsStateWithLifecycle()
    LaunchedEffect(context) {
        ListenVideoBlacklistStore.ensureLoaded(context)
    }
    val hiddenSectionsRaw by remember(context) {
        SettingsManager.getListenVideoHiddenSectionsRaw(context)
    }.collectAsStateWithLifecycle(initialValue = null)
    val defaultSectionRaw by remember(context) {
        SettingsManager.getListenVideoDefaultSectionRaw(context)
    }.collectAsStateWithLifecycle(initialValue = null)
    val sectionPrefsLoaded = hiddenSectionsRaw != null && defaultSectionRaw != null
    val sectionPrefs = remember(hiddenSectionsRaw, defaultSectionRaw) {
        reconcileListenVideoSectionPreferences(hiddenSectionsRaw, defaultSectionRaw)
    }
    val prefsScope = rememberCoroutineScope()

    LaunchedEffect(sectionPrefsLoaded, sectionPrefs) {
        if (sectionPrefsLoaded) {
            viewModel.syncConfiguredSection(
                defaultSection = sectionPrefs.defaultSection,
                visibleSections = sectionPrefs.visibleSections,
            )
        }
    }
    var showCreatePlaylistDialog by rememberSaveable { mutableStateOf(false) }
    var showImportExternalDialog by rememberSaveable { mutableStateOf(false) }
    var selectedMixedPlaylistId by rememberSaveable { mutableStateOf<String?>(null) }
    var addLocalToPlaylistId by rememberSaveable { mutableStateOf<String?>(null) }
    var openedLocalGroup by remember { mutableStateOf<Pair<String, List<LocalAudioTrack>>?>(null) }
    var actionTargetItem by remember { mutableStateOf<Triple<PlaylistItem, LocalPlaylistItem, String?>?>(null) }
    var pendingAddToPlaylistItems by remember { mutableStateOf<List<LocalPlaylistItem>?>(null) }
    var createPlaylistWithPendingItems by remember { mutableStateOf(false) }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            localAudioViewModel.scanMediaStore()
        } else {
            localAudioViewModel.onPermissionDenied()
        }
    }
    val safFolderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            localAudioViewModel.addSafFolder(uri)
        }
    }

    LaunchedEffect(localAudioViewModel) {
        localAudioViewModel.messages.collect { message ->
            AppStatusPillBus.showOrToast(context, message)
        }
    }

    val requestDeviceMusicScan: () -> Unit = {
        if (LocalAudioPermissionHelper.hasReadAudioPermission(context)) {
            localAudioViewModel.scanMediaStore()
        } else {
            audioPermissionLauncher.launch(LocalAudioPermissionHelper.requiredReadAudioPermission())
        }
    }
    val openAppPermissionSettings: () -> Unit = {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }
    }
    val enqueueSingleNext: (PlaylistItem) -> Unit = { item ->
        if (PlaylistManager.enqueuePlayNext(item)) {
            AppStatusPillBus.showOrToast(context, context.getString(R.string.local_audio_added_next_fmt, item.title))
        } else {
            AppStatusPillBus.showOrToast(context, context.getString(R.string.local_audio_already_in_queue))
        }
    }
    val enqueueSingleEnd: (PlaylistItem) -> Unit = { item ->
        if (PlaylistManager.enqueueToEnd(item)) {
            AppStatusPillBus.showOrToast(context, context.getString(R.string.local_audio_added_queue_fmt, item.title))
        } else {
            AppStatusPillBus.showOrToast(context, context.getString(R.string.local_audio_already_in_queue))
        }
    }
    val enqueueBatchEnd: (List<PlaylistItem>) -> Unit = { items ->
        val allowed = filterBlacklistedPlaylistItems(items, blockedBvids)
        var added = 0
        allowed.forEach { if (PlaylistManager.enqueueToEnd(it)) added += 1 }
        if (added > 0) {
            AppStatusPillBus.showOrToast(context, context.getString(R.string.local_audio_batch_added_queue_fmt, added))
        } else if (allowed.isEmpty() && items.isNotEmpty()) {
            AppStatusPillBus.showOrToast(context, context.getString(R.string.listen_blacklist_all_hidden))
        } else {
            AppStatusPillBus.showOrToast(context, context.getString(R.string.local_audio_already_in_queue))
        }
    }
    val localSleepTimer by miniPlayerManager.sleepTimer.collectAsStateWithLifecycle()
    val remoteSleepTimer by miniPlayerManager.remoteSleepTimer.collectAsStateWithLifecycle()
    val audioSessionActive by com.android.purebilibili.feature.audio.player.AudioNowPlayingSession.active
        .collectAsStateWithLifecycle()
    val activeSleepTimer = localSleepTimer?.resolveForPlayer(miniPlayerManager.player)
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

    val accountIdentity by TokenManager.accountIdentity.collectAsStateWithLifecycle()
    val accountMid = accountIdentity.mid ?: 0L
    val localLastPlayed by remember(context) {
        PlayHistoryStore.sectionLastPlayed(context, LISTEN_SECTION_KEY_LOCAL)
    }.collectAsStateWithLifecycle(initialValue = null)
    val playlistLastPlayed by remember(context, accountMid) {
        PlayHistoryStore.sectionLastPlayed(context, LISTEN_SECTION_KEY_PLAYLISTS, accountMid)
    }.collectAsStateWithLifecycle(initialValue = null)
    val visibleLocalLastPlayed = localLastPlayed.takeIf {
        shouldShowListenSectionLastPlayedCard(it, nowPlaying?.bvid)
    }
    val visiblePlaylistLastPlayed = playlistLastPlayed.takeIf {
        shouldShowListenSectionLastPlayedCard(it, nowPlaying?.bvid)
    }
    val recordLocalLastPlayed: (LocalAudioTrack) -> Unit = { track ->
        prefsScope.launch {
            PlayHistoryStore.saveSectionLastPlayed(
                context = context,
                record = ListenSectionLastPlayed(
                    section = LISTEN_SECTION_KEY_LOCAL,
                    itemId = track.id,
                    title = track.title,
                    subtitle = track.artist.ifBlank { track.album.ifBlank { track.formatLabel } },
                    coverUrl = track.coverUri.ifBlank { track.folderCoverUri },
                    durationMs = track.durationMs,
                    savedAtMs = System.currentTimeMillis(),
                ),
            )
        }
    }
    val recordPlaylistLastPlayed: (ListenSectionLastPlayed) -> Unit = { record ->
        prefsScope.launch {
            PlayHistoryStore.saveSectionLastPlayed(
                context = context,
                record = record,
                accountMid = accountMid,
            )
        }
    }
    val resumeLocalLastPlayed: (ListenSectionLastPlayed) -> Unit = { record ->
        viewModel.pauseBackgroundLoading()
        val tracks = localState.tracks
        val matchedIndex = tracks.indexOfFirst { it.id == record.itemId }
        if (matchedIndex >= 0) {
            val playlistItems = tracks.map { it.toPlaylistItem() }
            if (record.positionMs > 0L) {
                PlaylistManager.setExternalPlaylist(
                    items = playlistItems,
                    startIndex = matchedIndex,
                    source = ExternalPlaylistSource.FAVORITE,
                )
                onPlayFromHistory(record.itemId, record.cid, record.positionMs)
            } else {
                onPlayPlaylistItems(playlistItems, matchedIndex, false)
            }
        } else {
            onPlayFromHistory(record.itemId, record.cid, record.positionMs)
        }
    }
    val resumePlaylistLastPlayed: (ListenSectionLastPlayed) -> Unit = { record ->
        viewModel.pauseBackgroundLoading()
        val mixed = record.mixedPlaylistId.takeIf { it.isNotBlank() }?.let { pid ->
            localState.localPlaylists.firstOrNull { it.id == pid }
        }
        when {
            mixed != null && mixed.items.isNotEmpty() -> {
                val items = mixed.items.map { it.toPlaylistItem() }
                val idx = items.indexOfFirst { it.bvid == record.itemId }.coerceAtLeast(0)
                if (record.positionMs > 0L) {
                    PlaylistManager.setExternalPlaylist(
                        items = items,
                        startIndex = idx,
                        source = ExternalPlaylistSource.FAVORITE,
                    )
                    val target = items[idx]
                    onPlayFromHistory(target.bvid, target.cid, record.positionMs)
                } else {
                    onPlayPlaylistItems(items, idx, false)
                }
            }
            record.itemId.isNotBlank() -> {
                onPlayFromHistory(record.itemId, record.cid, record.positionMs)
            }
            record.playlistMediaId > 0L -> {
                onPlayCollection(record.playlistMediaId, 0L, record.title)
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        ListenVideoScreen(
            state = state,
            localState = localState,
            sectionPrefs = sectionPrefs,
            nowPlaying = nowPlaying,
            localLastPlayed = visibleLocalLastPlayed,
            playlistLastPlayed = visiblePlaylistLastPlayed,
            onResumeLocalLastPlayed = resumeLocalLastPlayed,
            onResumePlaylistLastPlayed = resumePlaylistLastPlayed,
            sleepTimerActive = activeSleepTimer != null,
            onNowPlayingClick = onNowPlayingClick,
            onRefresh = {
                viewModel.refresh()
                if (localState.settings.enabled && !localState.isScanning) {
                    localAudioViewModel.rescanAll()
                }
            },
            onOpenHistory = { showPlayHistory = true },
            onOpenSleepTimer = { showSleepTimerDialog = true },
            onOpenSectionCustomize = { showSectionCustomizeDialog = true },
            onOpenBlacklist = { showBlacklistSheet = true },
            onSectionSelected = viewModel::selectSection,
            onPlaylistSelected = viewModel::openPlaylist,
            onPlaylistQuickPlay = { playlist ->
                recordPlaylistLastPlayed(
                    ListenSectionLastPlayed(
                        section = LISTEN_SECTION_KEY_PLAYLISTS,
                        itemId = "",
                        title = playlist.title,
                        subtitle = context.getString(R.string.w13_aud_track_count_fmt, playlist.trackCount),
                        coverUrl = playlist.coverUrl,
                        playlistMediaId = playlist.mediaId,
                        savedAtMs = System.currentTimeMillis(),
                    )
                )
                viewModel.pauseBackgroundLoading()
                onPlayCollection(playlist.mediaId, 0L, playlist.title)
            },
            onMixedPlaylistSelected = { playlist -> selectedMixedPlaylistId = playlist.id },
            onMixedPlaylistQuickPlay = { playlist ->
                if (playlist.items.isNotEmpty()) {
                    val playableItems = filterBlacklistedPlaylistItems(
                        playlist.items.map { it.toPlaylistItem() },
                        blockedBvids,
                    )
                    if (playableItems.isEmpty()) {
                        AppStatusPillBus.showOrToast(context, context.getString(R.string.listen_blacklist_all_hidden))
                        return@ListenVideoScreen
                    }
                    val first = playableItems.first()
                    recordPlaylistLastPlayed(
                        ListenSectionLastPlayed(
                            section = LISTEN_SECTION_KEY_PLAYLISTS,
                            itemId = first.bvid,
                            title = first.title.ifBlank { playlist.name },
                            subtitle = playlist.name,
                            coverUrl = first.cover,
                            durationMs = first.duration * 1_000L,
                            mixedPlaylistId = playlist.id,
                            savedAtMs = System.currentTimeMillis(),
                        )
                    )
                    viewModel.pauseBackgroundLoading()
                    onPlayPlaylistItems(playableItems, 0, false)
                }
            },
            onCreateMixedPlaylist = {
                createPlaylistWithPendingItems = false
                showCreatePlaylistDialog = true
            },
            onImportExternalPlaylist = { showImportExternalDialog = true },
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
                if (state.section == ListenVideoSection.PLAYLISTS) {
                    tracks.firstOrNull { it.bvid == bvid }?.let { track ->
                        recordPlaylistLastPlayed(
                            ListenSectionLastPlayed(
                                section = LISTEN_SECTION_KEY_PLAYLISTS,
                                itemId = track.bvid,
                                cid = track.cid,
                                title = track.title,
                                subtitle = state.selectedTitle.ifBlank { track.artistName },
                                coverUrl = track.coverUrl,
                                durationMs = track.durationMs,
                                savedAtMs = System.currentTimeMillis(),
                            )
                        )
                    }
                }
                viewModel.closeDetail()
                viewModel.pauseBackgroundLoading()
                onPlayTracks(tracks, bvid)
            },
            onTrackMore = { track ->
                val pItem = PlaylistItem(
                    bvid = track.bvid,
                    cid = track.cid,
                    title = track.title,
                    cover = track.coverUrl,
                    owner = track.artistName,
                    ownerFace = track.artistAvatarUrl,
                    duration = track.durationMs / 1_000L,
                )
                val lItem = LocalPlaylistItem(
                    bvid = track.bvid,
                    title = track.title,
                    cover = track.coverUrl,
                    owner = track.artistName,
                    durationSec = track.durationMs / 1_000L,
                )
                actionTargetItem = Triple(pItem, lItem, null)
            },
            onAddAllTracksToQueue = { tracks ->
                enqueueBatchEnd(
                    tracks.map { track ->
                        PlaylistItem(
                            bvid = track.bvid,
                            cid = track.cid,
                            title = track.title,
                            cover = track.coverUrl,
                            owner = track.artistName,
                            ownerFace = track.artistAvatarUrl,
                            duration = track.durationMs / 1_000L,
                        )
                    }
                )
            },
            onLocalRequestScanDevice = requestDeviceMusicScan,
            onLocalPickFolder = { safFolderPickerLauncher.launch(null) },
            onLocalOpenAppSettings = openAppPermissionSettings,
            onLocalCancelScan = localAudioViewModel::cancelScan,
            onLocalSelectBrowseTab = localAudioViewModel::selectBrowseTab,
            onLocalOpenManage = { showLocalManageSheet = true },
            onLocalPlayTracks = { tracks, startIndex, shuffle ->
                val resolvedIndex = startIndex.coerceIn(0, (tracks.size - 1).coerceAtLeast(0))
                tracks.getOrNull(resolvedIndex)?.let(recordLocalLastPlayed)
                viewModel.pauseBackgroundLoading()
                onPlayPlaylistItems(tracks.map { it.toPlaylistItem() }, startIndex, shuffle)
            },
            onLocalOpenGroup = { title, tracks -> openedLocalGroup = title to tracks },
            onLocalTrackActions = { track ->
                actionTargetItem = Triple(track.toPlaylistItem(), track.toLocalPlaylistItem(), null)
            },
            onLogin = onLogin,
            modifier = Modifier.fillMaxSize()
        )
    }

    ListenVideoLocalOverlays(
        localState = localState,
        localAudioViewModel = localAudioViewModel,
        showLocalManageSheet = showLocalManageSheet,
        onDismissLocalManageSheet = { showLocalManageSheet = false },
        requestDeviceMusicScan = requestDeviceMusicScan,
        onLaunchSafFolderPicker = { safFolderPickerLauncher.launch(null) },
        openedLocalGroup = openedLocalGroup,
        onDismissLocalGroup = { openedLocalGroup = null },
        selectedMixedPlaylistId = selectedMixedPlaylistId,
        onSelectMixedPlaylistId = { selectedMixedPlaylistId = it },
        addLocalToPlaylistId = addLocalToPlaylistId,
        onSetAddLocalToPlaylistId = { addLocalToPlaylistId = it },
        actionTargetItem = actionTargetItem,
        onSetActionTargetItem = { actionTargetItem = it },
        pendingAddToPlaylistItems = pendingAddToPlaylistItems,
        onSetPendingAddToPlaylistItems = { pendingAddToPlaylistItems = it },
        showCreatePlaylistDialog = showCreatePlaylistDialog,
        onSetShowCreatePlaylistDialog = { showCreatePlaylistDialog = it },
        createPlaylistWithPendingItems = createPlaylistWithPendingItems,
        onSetCreatePlaylistWithPendingItems = { createPlaylistWithPendingItems = it },
        showImportExternalDialog = showImportExternalDialog,
        onDismissImportExternalDialog = { showImportExternalDialog = false },
        onPauseBackgroundLoading = viewModel::pauseBackgroundLoading,
        onPlayPlaylistItems = onPlayPlaylistItems,
        onRecordLocalLastPlayed = recordLocalLastPlayed,
        onRecordPlaylistLastPlayed = recordPlaylistLastPlayed,
        enqueueSingleNext = enqueueSingleNext,
        enqueueSingleEnd = enqueueSingleEnd,
        enqueueBatchEnd = enqueueBatchEnd,
        onAddToListenBlacklist = { item ->
            prefsScope.launch {
                val added = ListenVideoBlacklistStore.add(
                    context = context,
                    entry = ListenVideoBlacklistEntry(
                        bvid = item.bvid,
                        title = item.title,
                        coverUrl = item.cover,
                        owner = item.owner,
                    ),
                )
                PlaylistManager.removeQueuedItemsByBvid(item.bvid)
                val messageRes = if (added) R.string.listen_blacklist_added_toast else R.string.listen_blacklist_already_toast
                AppStatusPillBus.showOrToast(context, context.getString(messageRes))
            }
        },
    )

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

    if (showSectionCustomizeDialog) {
        ListenVideoSectionsCustomizeDialog(
            prefs = sectionPrefs,
            showDefaultSectionPicker = true,
            blacklistCount = blacklistEntries.size,
            onOpenBlacklist = { showBlacklistSheet = true },
            onSave = { nextHidden, nextDefault ->
                prefsScope.launch {
                    val visible = resolveVisibleListenVideoSections(nextHidden)
                    val reconciledDefault = resolveDefaultListenVideoSection(nextDefault.name, visible)
                    SettingsManager.updateListenVideoSectionPreferences(
                        context = context,
                        hiddenSectionsRaw = serializeHiddenListenVideoSections(nextHidden),
                        defaultSectionRaw = reconciledDefault.name,
                    )
                }
            },
            onDismiss = { showSectionCustomizeDialog = false },
        )
    }

    if (showBlacklistSheet) {
        ListenVideoBlacklistSheet(
            entries = blacklistEntries,
            onRemove = { entry ->
                prefsScope.launch {
                    ListenVideoBlacklistStore.remove(context, entry.bvid)
                    AppStatusPillBus.showOrToast(
                        context,
                        context.getString(R.string.listen_blacklist_restored_toast),
                    )
                }
            },
            onClearAll = {
                prefsScope.launch {
                    ListenVideoBlacklistStore.clear(context)
                    AppStatusPillBus.showOrToast(
                        context,
                        context.getString(R.string.listen_blacklist_cleared_toast),
                    )
                }
            },
            onDismiss = { showBlacklistSheet = false },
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
    localState: LocalAudioUiState = LocalAudioUiState(),
    sectionPrefs: ListenVideoSectionPreferences = ListenVideoSectionPreferences(),
    nowPlaying: ListenVideoNowPlaying?,
    localLastPlayed: ListenSectionLastPlayed? = null,
    playlistLastPlayed: ListenSectionLastPlayed? = null,
    onResumeLocalLastPlayed: (ListenSectionLastPlayed) -> Unit = {},
    onResumePlaylistLastPlayed: (ListenSectionLastPlayed) -> Unit = {},
    sleepTimerActive: Boolean = false,
    onNowPlayingClick: (bvid: String, coverUrl: String) -> Unit,
    onRefresh: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSleepTimer: () -> Unit = {},
    onOpenSectionCustomize: () -> Unit = {},
    onOpenBlacklist: (() -> Unit)? = null,
    onSectionSelected: (ListenVideoSection) -> Unit,
    onPlaylistSelected: (ListenVideoPlaylist) -> Unit,
    onPlaylistQuickPlay: (ListenVideoPlaylist) -> Unit = onPlaylistSelected,
    onMixedPlaylistSelected: (LocalPlaylist) -> Unit = {},
    onMixedPlaylistQuickPlay: (LocalPlaylist) -> Unit = {},
    onCreateMixedPlaylist: () -> Unit = {},
    onImportExternalPlaylist: () -> Unit = {},
    onAlbumCoverNeeded: (Long, String, Boolean) -> Unit,
    onAlbumSelected: (ListenVideoAlbum) -> Unit,
    onAlbumQuickPlay: (ListenVideoAlbum) -> Unit = onAlbumSelected,
    onArtistSelected: (ListenVideoArtist) -> Unit,
    onArtistQuickPlay: (ListenVideoArtist) -> Unit = onArtistSelected,
    onCloseDetail: () -> Unit,
    onRetryDetail: () -> Unit,
    onRetryIndex: () -> Unit,
    onTrackSelected: (List<ListenVideoTrack>, String) -> Unit,
    onTrackMore: ((ListenVideoTrack) -> Unit)? = null,
    onAddAllTracksToQueue: ((List<ListenVideoTrack>) -> Unit)? = null,
    onLocalRequestScanDevice: () -> Unit = {},
    onLocalPickFolder: () -> Unit = {},
    onLocalOpenAppSettings: () -> Unit = {},
    onLocalCancelScan: () -> Unit = {},
    onLocalSelectBrowseTab: (com.android.purebilibili.feature.audio.local.LocalAudioBrowseTab) -> Unit = {},
    onLocalOpenManage: () -> Unit = {},
    onLocalPlayTracks: (List<LocalAudioTrack>, Int, Boolean) -> Unit = { _, _, _ -> },
    onLocalOpenGroup: (String, List<LocalAudioTrack>) -> Unit = { _, _ -> },
    onLocalTrackActions: (LocalAudioTrack) -> Unit = {},
    onLogin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visibleSections = sectionPrefs.visibleSections
    val context = LocalContext.current
    val sectionLabels = remember(visibleSections, context) {
        visibleSections.map { it.displayTitle(context) }
    }
    LaunchedEffect(Unit) {
        com.android.purebilibili.core.util.AnalyticsHelper.logScreenView("ListenVideoScreen")
    }
    val initialPageIndex = visibleSections.indexOf(state.section).takeIf { it >= 0 }
        ?: visibleSections.indexOf(sectionPrefs.defaultSection).coerceAtLeast(0)
    val pagerState = key(visibleSections) {
        rememberPagerState(
            initialPage = initialPageIndex,
            pageCount = { visibleSections.size }
        )
    }
    LaunchedEffect(visibleSections, state.section, pagerState) {
        val targetIndex = visibleSections.indexOf(state.section)
        if (targetIndex >= 0 && targetIndex != pagerState.currentPage && !pagerState.isScrollInProgress) {
            pagerState.scrollToPage(targetIndex)
        }
    }
    var isSearchExpanded by rememberSaveable { mutableStateOf(false) }
    var searchFocusTrigger by remember { mutableIntStateOf(0) }
    var filterQuery by rememberSaveable { mutableStateOf("") }
    val searchFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(isSearchExpanded, searchFocusTrigger) {
        if (isSearchExpanded && searchFocusTrigger > 0) {
            withFrameNanos { }
            runCatching { searchFocusRequester.requestFocus() }
            keyboardController?.show()
        } else if (!isSearchExpanded) {
            keyboardController?.hide()
        }
    }
    BackHandler(enabled = isSearchExpanded) {
        isSearchExpanded = false
        filterQuery = ""
        keyboardController?.hide()
    }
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

    LaunchedEffect(pagerState, visibleSections) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                visibleSections.getOrNull(page)?.let { section ->
                    if (section != state.section) {
                        onSectionSelected(section)
                    }
                }
            }
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize()
    ) {
        val availableWidthDp = maxWidth.value.toInt()
        val availableHeightDp = maxHeight.value.toInt()
        val layout = resolveListenVideoLayout(availableWidthDp)
        val isCompactHeight = isCompactHeightListenVideo(availableHeightDp)
        val useDetailSidePane = shouldShowListenVideoDetailSidePane(availableWidthDp, availableHeightDp)
        val collapseHeaderSecondaryActions = shouldCollapseListenVideoHeaderActions(availableWidthDp)
        val maxContentWidthDp = resolveListenVideoMaxContentWidthDp(availableWidthDp)
        val hasSelectedDetail = state.selectedTitle.isNotBlank()

        BackHandler(enabled = useDetailSidePane && hasSelectedDetail) {
            onCloseDetail()
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(listenBackdropSource.modifier)
                .background(backgroundBrush),
        )
        Column(
            modifier = Modifier
                .then(
                    if (maxContentWidthDp != null) {
                        Modifier
                            .widthIn(max = maxContentWidthDp.dp)
                            .align(Alignment.TopCenter)
                    } else {
                        Modifier
                    }
                )
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            ListenVideoHeader(
                nowPlaying = nowPlaying,
                isRefreshing = state.isLoading,
                isSearchExpanded = isSearchExpanded,
                hasActiveFilter = filterQuery.isNotBlank(),
                sleepTimerActive = sleepTimerActive,
                isCompactHeight = isCompactHeight,
                isWideLayout = layout == ListenVideoLayout.WIDE_GRID,
                collapseSecondaryActions = collapseHeaderSecondaryActions,
                onNowPlayingClick = onNowPlayingClick,
                onToggleSearch = {
                    if (isSearchExpanded) {
                        isSearchExpanded = false
                        filterQuery = ""
                        keyboardController?.hide()
                    } else {
                        isSearchExpanded = true
                        searchFocusTrigger += 1
                    }
                },
                onOpenSleepTimer = onOpenSleepTimer,
                onOpenSectionCustomize = onOpenSectionCustomize,
                onRefresh = onRefresh,
                onOpenHistory = onOpenHistory,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = 20.dp,
                        vertical = if (isCompactHeight) 6.dp else 12.dp,
                    )
            )
            if (isSearchExpanded) {
                AppOutlinedTextField(
                    value = filterQuery,
                    onValueChange = { filterQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, bottom = if (isCompactHeight) 6.dp else 10.dp),
                    placeholderText = stringResource(R.string.w13_aud_filter_hint),
                    singleLine = true,
                    focusRequester = searchFocusRequester,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() }),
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
            if (visibleSections.size > 1) {
                BottomBarLiquidSegmentedControl(
                    // Glass indicator fills the measured slot; native geometry keeps its defaults.
                    liquidGlassAdaptIndicatorToLabel = !com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled,
                    items = sectionLabels,
                    selectedIndex = pagerState.tabSelectedPage.coerceIn(0, visibleSections.lastIndex),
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
                Spacer(modifier = Modifier.height(if (isCompactHeight) 4.dp else 8.dp))
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = false,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalPriorityHorizontalPagerSwipe(pagerState),
                ) { page ->
                    val pageSection = visibleSections.getOrElse(page) { sectionPrefs.defaultSection }
                    ListenVideoPage(
                        section = pageSection,
                        state = state,
                        localState = localState,
                        localLastPlayed = localLastPlayed,
                        playlistLastPlayed = playlistLastPlayed,
                        onResumeLocalLastPlayed = onResumeLocalLastPlayed,
                        onResumePlaylistLastPlayed = onResumePlaylistLastPlayed,
                        filteredPlaylists = filteredPlaylists,
                        filteredAlbums = filteredAlbums,
                        filteredArtists = filteredArtists,
                        filterQuery = filterQuery,
                        onClearFilter = { filterQuery = "" },
                        layout = layout,
                        isCompactHeight = isCompactHeight,
                        onPlaylistSelected = onPlaylistSelected,
                        onPlaylistQuickPlay = onPlaylistQuickPlay,
                        onMixedPlaylistSelected = onMixedPlaylistSelected,
                        onMixedPlaylistQuickPlay = onMixedPlaylistQuickPlay,
                        onCreateMixedPlaylist = onCreateMixedPlaylist,
                        onImportExternalPlaylist = onImportExternalPlaylist,
                        onAlbumCoverNeeded = onAlbumCoverNeeded,
                        onAlbumSelected = onAlbumSelected,
                        onAlbumQuickPlay = onAlbumQuickPlay,
                        onArtistSelected = onArtistSelected,
                        onArtistQuickPlay = onArtistQuickPlay,
                        onLocalRequestScanDevice = onLocalRequestScanDevice,
                        onLocalPickFolder = onLocalPickFolder,
                        onLocalOpenAppSettings = onLocalOpenAppSettings,
                        onLocalCancelScan = onLocalCancelScan,
                        onLocalSelectBrowseTab = onLocalSelectBrowseTab,
                        onLocalOpenManage = onLocalOpenManage,
                        onLocalPlayTracks = onLocalPlayTracks,
                        onLocalOpenGroup = onLocalOpenGroup,
                        onLocalTrackActions = onLocalTrackActions,
                        onRetryIndex = onRetryIndex,
                        onRefresh = onRefresh,
                        onLogin = onLogin,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                AnimatedVisibility(
                    visible = useDetailSidePane && hasSelectedDetail,
                    enter = expandHorizontally(expandFrom = Alignment.End) + fadeIn(),
                    exit = shrinkHorizontally(shrinkTowards = Alignment.End) + fadeOut(),
                ) {
                    val sidePaneBottomPadding = resolveListenVideoBottomPaddingDp(
                        bottomDockClearanceDp = com.android.purebilibili.core.ui.LocalBottomBarContentPadding.current.value,
                        isCompactHeight = isCompactHeight,
                    ).dp
                    AppSurface(
                        modifier = Modifier
                            .width(380.dp)
                            .fillMaxHeight()
                            .padding(end = 20.dp, top = 6.dp, bottom = sidePaneBottomPadding.coerceAtMost(96.dp)),
                        shape = AppShapes.borderedContainer(ContainerLevel.Card),
                        color = AppSurfaceTokens.surface().copy(alpha = 0.78f),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            AppContentColors.primaryText().copy(alpha = 0.12f),
                        ),
                    ) {
                        ListenVideoTrackSheet(
                            title = state.selectedTitle,
                            tracks = state.selectedTracks,
                            isLoading = state.isDetailLoading,
                            error = state.detailError,
                            blacklistedCount = state.selectedBlacklistedCount,
                            onOpenBlacklist = onOpenBlacklist,
                            onClose = onCloseDetail,
                            onRetry = onRetryDetail,
                            onTrackSelected = onTrackSelected,
                            onAddAllToQueue = onAddAllTracksToQueue?.let { addAll ->
                                { addAll(state.selectedTracks) }
                            },
                            onTrackMore = onTrackMore,
                            applyNavigationBarsPadding = false,
                            compactHeader = false,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }

        if (hasSelectedDetail && !useDetailSidePane) {
            AppModalBottomSheet(
                onDismissRequest = onCloseDetail,
                containerColor = AppSurfaceTokens.surface().copy(alpha = 0.96f)
            ) {
                ListenVideoTrackSheet(
                    title = state.selectedTitle,
                    tracks = state.selectedTracks,
                    isLoading = state.isDetailLoading,
                    error = state.detailError,
                    blacklistedCount = state.selectedBlacklistedCount,
                    onOpenBlacklist = onOpenBlacklist,
                    onClose = onCloseDetail,
                    onRetry = onRetryDetail,
                    onTrackSelected = onTrackSelected,
                    onAddAllToQueue = onAddAllTracksToQueue?.let { addAll ->
                        { addAll(state.selectedTracks) }
                    },
                    onTrackMore = onTrackMore,
                    applyNavigationBarsPadding = true,
                    compactHeader = isCompactHeight,
                    modifier = Modifier.fillMaxWidth()
                )
            }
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
    isCompactHeight: Boolean,
    isWideLayout: Boolean,
    collapseSecondaryActions: Boolean,
    onNowPlayingClick: (bvid: String, coverUrl: String) -> Unit,
    onToggleSearch: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenSectionCustomize: () -> Unit,
    onRefresh: () -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val inlineNowPlaying = nowPlaying != null && (isCompactHeight || isWideLayout)
    val actionButtonSize = resolveListenVideoHeaderActionButtonSizeDp(isCompactHeight).dp
    var moreMenuExpanded by remember { mutableStateOf(false) }
    var moreMenuMounted by remember { mutableStateOf(false) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 6.dp else 10.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (inlineNowPlaying) 8.dp else 0.dp),
        ) {
            Column(modifier = if (inlineNowPlaying) Modifier else Modifier.weight(1f)) {
                AppText(
                    text = stringResource(R.string.w13_listen_video),
                    style = if (isCompactHeight) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!isCompactHeight) {
                    AppText(
                        text = stringResource(R.string.w13_aud_library_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppContentColors.secondaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (inlineNowPlaying) {
                ListenVideoCompactNowPlayingPill(
                    item = nowPlaying,
                    onClick = { onNowPlayingClick(nowPlaying.bvid, nowPlaying.coverUrl) },
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
                )
            }
            AppIconButton(onClick = onToggleSearch, modifier = Modifier.size(actionButtonSize)) {
                AppIcon(
                    imageVector = MusicPlayerIcons.Search,
                    contentDescription = stringResource(if (isSearchExpanded) R.string.w13_aud_collapse_filter_cd else R.string.w13_aud_filter_content_cd),
                    tint = if (isSearchExpanded || hasActiveFilter) AppContentColors.accent() else AppContentColors.primaryText(),
                    modifier = Modifier.size(20.dp),
                )
            }
            AppIconButton(onClick = onOpenSleepTimer, modifier = Modifier.size(actionButtonSize)) {
                AppIcon(
                    imageVector = MusicPlayerIcons.Timer,
                    contentDescription = stringResource(R.string.w13_sleep_timer),
                    tint = if (sleepTimerActive) AppContentColors.accent() else AppContentColors.primaryText(),
                    modifier = Modifier.size(20.dp),
                )
            }
            AppIconButton(onClick = onOpenHistory, modifier = Modifier.size(actionButtonSize)) {
                AppIcon(
                    imageVector = MusicPlayerIcons.History,
                    contentDescription = stringResource(R.string.w13_recent_played),
                    modifier = Modifier.size(20.dp),
                )
            }
            if (collapseSecondaryActions) {
                AppGlassMenuAnchor(onOpen = {
                    moreMenuMounted = true
                    moreMenuExpanded = true
                }) {
                    AppIconButton(
                        onClick = {
                            moreMenuMounted = true
                            moreMenuExpanded = true
                        },
                        modifier = Modifier.size(actionButtonSize),
                    ) {
                        AppIcon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = stringResource(R.string.w8h_sub_menu),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    if (moreMenuMounted || moreMenuExpanded) {
                        AppDropdownMenu(
                            expanded = moreMenuExpanded,
                            onDismissRequest = { moreMenuExpanded = false },
                        ) {
                            AppDropdownMenuItem(
                                text = { AppText("自定义顶部分类") },
                                leadingIcon = {
                                    AppIcon(
                                        imageVector = MusicPlayerIcons.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                onClick = {
                                    moreMenuExpanded = false
                                    onOpenSectionCustomize()
                                },
                            )
                            AppDropdownMenuItem(
                                text = { AppText(stringResource(R.string.w13_aud_refresh_library_cd)) },
                                leadingIcon = {
                                    AppIcon(
                                        imageVector = MusicPlayerIcons.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                enabled = !isRefreshing,
                                onClick = {
                                    moreMenuExpanded = false
                                    onRefresh()
                                },
                            )
                        }
                    }
                }
            } else {
                AppIconButton(onClick = onOpenSectionCustomize, modifier = Modifier.size(actionButtonSize)) {
                    AppIcon(
                        imageVector = MusicPlayerIcons.Edit,
                        contentDescription = "自定义顶部分类",
                        modifier = Modifier.size(20.dp),
                    )
                }
                AppIconButton(
                    onClick = onRefresh,
                    enabled = !isRefreshing,
                    modifier = Modifier.size(actionButtonSize)
                ) {
                    AppIcon(
                        imageVector = MusicPlayerIcons.Refresh,
                        contentDescription = stringResource(R.string.w13_aud_refresh_library_cd),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        if (!inlineNowPlaying) {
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
}

@Composable
private fun ListenVideoCompactNowPlayingPill(
    item: ListenVideoNowPlaying,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sizedCover = remember(item.coverUrl) {
        FormatUtils.buildSizedImageUrl(item.coverUrl, width = 120, height = 120)
    }
    Box(
        modifier = modifier,
        contentAlignment = Alignment.CenterEnd,
    ) {
        AppSurface(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .clickable(onClick = onClick),
            shape = AppShapes.container(ContainerLevel.Pill),
            color = AppSurfaceTokens.surface().copy(alpha = 0.64f),
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                AppContentColors.accent().copy(alpha = 0.45f),
            ),
        ) {
            Row(
                modifier = Modifier.padding(start = 6.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PageAwareAsyncImage(
                    model = sizedCover,
                    contentDescription = null,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop,
                )
                Column(modifier = Modifier.widthIn(max = 220.dp)) {
                    AppText(
                        text = item.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (item.artist.isNotBlank()) {
                        AppText(
                            text = item.artist,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall,
                            color = AppContentColors.secondaryText(),
                        )
                    }
                }
                AppIcon(
                    imageVector = MusicPlayerIcons.LyricsNote,
                    contentDescription = stringResource(R.string.w13_now_playing),
                    tint = AppContentColors.accent(),
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
private fun ListenVideoPage(
    section: ListenVideoSection,
    state: ListenVideoUiState,
    localState: LocalAudioUiState,
    localLastPlayed: ListenSectionLastPlayed?,
    playlistLastPlayed: ListenSectionLastPlayed?,
    onResumeLocalLastPlayed: (ListenSectionLastPlayed) -> Unit,
    onResumePlaylistLastPlayed: (ListenSectionLastPlayed) -> Unit,
    filteredPlaylists: List<ListenVideoPlaylist>,
    filteredAlbums: List<ListenVideoAlbum>,
    filteredArtists: List<ListenVideoArtist>,
    filterQuery: String,
    onClearFilter: () -> Unit,
    layout: ListenVideoLayout,
    isCompactHeight: Boolean,
    onPlaylistSelected: (ListenVideoPlaylist) -> Unit,
    onPlaylistQuickPlay: (ListenVideoPlaylist) -> Unit,
    onMixedPlaylistSelected: (LocalPlaylist) -> Unit,
    onMixedPlaylistQuickPlay: (LocalPlaylist) -> Unit,
    onCreateMixedPlaylist: () -> Unit,
    onImportExternalPlaylist: () -> Unit,
    onAlbumCoverNeeded: (Long, String, Boolean) -> Unit,
    onAlbumSelected: (ListenVideoAlbum) -> Unit,
    onAlbumQuickPlay: (ListenVideoAlbum) -> Unit,
    onArtistSelected: (ListenVideoArtist) -> Unit,
    onArtistQuickPlay: (ListenVideoArtist) -> Unit,
    onLocalRequestScanDevice: () -> Unit,
    onLocalPickFolder: () -> Unit,
    onLocalOpenAppSettings: () -> Unit,
    onLocalCancelScan: () -> Unit,
    onLocalSelectBrowseTab: (com.android.purebilibili.feature.audio.local.LocalAudioBrowseTab) -> Unit,
    onLocalOpenManage: () -> Unit,
    onLocalPlayTracks: (List<LocalAudioTrack>, Int, Boolean) -> Unit,
    onLocalOpenGroup: (String, List<LocalAudioTrack>) -> Unit,
    onLocalTrackActions: (LocalAudioTrack) -> Unit,
    onRetryIndex: () -> Unit,
    onRefresh: () -> Unit,
    onLogin: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (section == ListenVideoSection.LOCAL) {
        LocalAudioLibraryPage(
            state = localState,
            filterQuery = filterQuery,
            layout = layout,
            isCompactHeight = isCompactHeight,
            lastPlayed = localLastPlayed,
            onResumeLastPlayed = onResumeLocalLastPlayed,
            onClearFilter = onClearFilter,
            onRequestScanDevice = onLocalRequestScanDevice,
            onPickFolder = onLocalPickFolder,
            onOpenAppSettings = onLocalOpenAppSettings,
            onCancelScan = onLocalCancelScan,
            onSelectBrowseTab = onLocalSelectBrowseTab,
            onOpenManage = onLocalOpenManage,
            onPlayTracks = onLocalPlayTracks,
            onOpenGroup = onLocalOpenGroup,
            onTrackActions = onLocalTrackActions,
            modifier = modifier,
        )
        return
    }
    if (section == ListenVideoSection.PLAYLISTS) {
        val filteredMixed = remember(localState.localPlaylists, filterQuery) {
            val normalized = filterQuery.trim()
            if (normalized.isEmpty()) localState.localPlaylists
            else localState.localPlaylists.filter { playlist ->
                playlist.name.contains(normalized, ignoreCase = true) ||
                    playlist.items.any { it.title.contains(normalized, ignoreCase = true) }
            }
        }
        ListenVideoPlaylistPage(
            playlists = filteredPlaylists,
            mixedPlaylists = filteredMixed,
            lastPlayed = playlistLastPlayed,
            onResumeLastPlayed = onResumePlaylistLastPlayed,
            isLoggedIn = state.isLoggedIn,
            isBiliLoading = state.isLoading,
            biliError = state.error.takeIf { state.playlists.isEmpty() },
            filterQuery = filterQuery,
            onClearFilter = onClearFilter,
            layout = layout,
            isCompactHeight = isCompactHeight,
            onSelected = onPlaylistSelected,
            onQuickPlay = onPlaylistQuickPlay,
            onMixedSelected = onMixedPlaylistSelected,
            onMixedQuickPlay = onMixedPlaylistQuickPlay,
            onCreateMixedPlaylist = onCreateMixedPlaylist,
            onImportExternalPlaylist = onImportExternalPlaylist,
            onRetryBili = onRefresh,
            onLogin = onLogin,
            modifier = modifier,
        )
        return
    }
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

        section == ListenVideoSection.ALBUMS -> ListenVideoAlbumPage(
            albums = filteredAlbums,
            filterQuery = filterQuery,
            onClearFilter = onClearFilter,
            layout = layout,
            isCompactHeight = isCompactHeight,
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

        else -> ListenVideoArtistPage(
            artists = filteredArtists,
            filterQuery = filterQuery,
            onClearFilter = onClearFilter,
            layout = layout,
            isCompactHeight = isCompactHeight,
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

@Composable
private fun ListenVideoPlaylistPage(
    playlists: List<ListenVideoPlaylist>,
    mixedPlaylists: List<LocalPlaylist>,
    lastPlayed: ListenSectionLastPlayed? = null,
    onResumeLastPlayed: (ListenSectionLastPlayed) -> Unit = {},
    isLoggedIn: Boolean,
    isBiliLoading: Boolean,
    biliError: String?,
    filterQuery: String,
    onClearFilter: () -> Unit,
    layout: ListenVideoLayout,
    isCompactHeight: Boolean,
    onSelected: (ListenVideoPlaylist) -> Unit,
    onQuickPlay: (ListenVideoPlaylist) -> Unit,
    onMixedSelected: (LocalPlaylist) -> Unit,
    onMixedQuickPlay: (LocalPlaylist) -> Unit,
    onCreateMixedPlaylist: () -> Unit,
    onImportExternalPlaylist: () -> Unit,
    onRetryBili: () -> Unit,
    onLogin: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (playlists.isEmpty() && mixedPlaylists.isEmpty() && filterQuery.isNotBlank()) {
        ListenVideoMessage(
            title = stringResource(R.string.w13_aud_no_matching_playlist_fmt, filterQuery.trim()),
            actionLabel = stringResource(R.string.w13_clear_filter),
            onAction = onClearFilter,
            modifier = modifier
        )
        return
    }
    if (layout == ListenVideoLayout.WIDE_GRID) {
        val fullLineSpan: androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope.() -> GridItemSpan = {
            GridItemSpan(maxLineSpan)
        }
        LazyVerticalGrid(
            state = rememberStatusBarLazyGridState(),
            columns = GridCells.Adaptive(240.dp),
            modifier = modifier,
            contentPadding = libraryContentPadding(isCompactHeight),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (lastPlayed != null) {
                item(key = "playlist_last_played", span = fullLineSpan, contentType = "section_last_played") {
                    ListenSectionLastPlayedCard(
                        record = lastPlayed,
                        onClick = { onResumeLastPlayed(lastPlayed) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            item(key = "playlist_actions_row", span = fullLineSpan, contentType = "playlist_actions") {
                Box(modifier = Modifier.fillMaxWidth()) {
                    ListenVideoPlaylistActionsRow(
                        onCreateMixedPlaylist = onCreateMixedPlaylist,
                        onImportExternalPlaylist = onImportExternalPlaylist,
                        modifier = Modifier.widthIn(max = 520.dp),
                    )
                }
            }
            if (mixedPlaylists.isNotEmpty()) {
                item(key = "section_custom_playlists", span = fullLineSpan, contentType = "section_header") {
                    AppText(
                        text = stringResource(R.string.local_audio_section_custom_playlists),
                        style = MaterialTheme.typography.labelLarge,
                        color = AppContentColors.secondaryText(),
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                items(mixedPlaylists, key = { "mixed_${it.id}" }, contentType = { "mixed_playlist_card" }) { mixed ->
                    val localCount = remember(mixed.items) { mixed.items.count { it.isLocalAudio } }
                    val cover = mixed.coverUrl.ifBlank { mixed.items.firstOrNull { it.cover.isNotBlank() }?.cover.orEmpty() }
                    MusicEntityCard(
                        title = mixed.name,
                        subtitle = if (localCount > 0) {
                            stringResource(R.string.local_audio_playlist_mixed_count_fmt, mixed.items.size, localCount)
                        } else {
                            stringResource(R.string.w13_aud_playlist_count_fmt, mixed.items.size)
                        },
                        coverUrl = cover,
                        fallbackIcon = Icons.Filled.LibraryMusic,
                        onClick = { onMixedSelected(mixed) },
                        onQuickPlay = { onMixedQuickPlay(mixed) },
                        alignTitleLines = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            item(key = "section_bili_folders", span = fullLineSpan, contentType = "section_header") {
                AppText(
                    text = stringResource(R.string.local_audio_section_bili_folders),
                    style = MaterialTheme.typography.labelLarge,
                    color = AppContentColors.secondaryText(),
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            when {
                !isLoggedIn -> {
                    item(key = "bili_login_prompt", span = fullLineSpan, contentType = "login_prompt") {
                        ListenVideoBiliLoginCard(onLogin = onLogin)
                    }
                }

                isBiliLoading -> {
                    item(key = "bili_loading", span = fullLineSpan, contentType = "loading") {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(120.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            AdaptiveLoadingIndicator()
                        }
                    }
                }

                biliError != null -> {
                    item(key = "bili_error", span = fullLineSpan, contentType = "error") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppText(
                                text = biliError,
                                style = MaterialTheme.typography.bodyMedium,
                                color = AppContentColors.secondaryText(),
                                modifier = Modifier.weight(1f),
                            )
                            AppTextButton(onClick = onRetryBili) {
                                AppText(stringResource(R.string.w13_retry))
                            }
                        }
                    }
                }

                playlists.isEmpty() -> {
                    item(key = "bili_empty", span = fullLineSpan, contentType = "empty") {
                        AppText(
                            text = stringResource(R.string.w13_aud_no_playable_folders),
                            style = MaterialTheme.typography.bodyMedium,
                            color = AppContentColors.secondaryText(),
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    }
                }

                else -> {
                    items(playlists, key = ListenVideoPlaylist::mediaId, contentType = { "playlist_card" }) { playlist ->
                        MusicEntityCard(
                            title = playlist.title,
                            subtitle = stringResource(R.string.w13_aud_playlist_count_fmt, playlist.trackCount),
                            coverUrl = playlist.coverUrl,
                            fallbackIcon = Icons.Filled.LibraryMusic,
                            onClick = { onSelected(playlist) },
                            onQuickPlay = { onQuickPlay(playlist) },
                            alignTitleLines = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
        return
    }
    LazyColumn(
        state = rememberStatusBarLazyListState(),
        modifier = modifier,
        contentPadding = libraryContentPadding(isCompactHeight),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (lastPlayed != null) {
            item(key = "playlist_last_played", contentType = "section_last_played") {
                ListenSectionLastPlayedCard(
                    record = lastPlayed,
                    onClick = { onResumeLastPlayed(lastPlayed) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        item(key = "playlist_actions_row", contentType = "playlist_actions") {
            ListenVideoPlaylistActionsRow(
                onCreateMixedPlaylist = onCreateMixedPlaylist,
                onImportExternalPlaylist = onImportExternalPlaylist,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (mixedPlaylists.isNotEmpty()) {
            item(key = "section_custom_playlists", contentType = "section_header") {
                AppText(
                    text = stringResource(R.string.local_audio_section_custom_playlists),
                    style = MaterialTheme.typography.labelLarge,
                    color = AppContentColors.secondaryText(),
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            items(mixedPlaylists, key = { "mixed_${it.id}" }, contentType = { "mixed_playlist_card" }) { mixed ->
                val localCount = remember(mixed.items) { mixed.items.count { it.isLocalAudio } }
                val cover = mixed.coverUrl.ifBlank { mixed.items.firstOrNull { it.cover.isNotBlank() }?.cover.orEmpty() }
                MusicEntityCard(
                    title = mixed.name,
                    subtitle = if (localCount > 0) {
                        stringResource(R.string.local_audio_playlist_mixed_count_fmt, mixed.items.size, localCount)
                    } else {
                        stringResource(R.string.w13_aud_playlist_count_fmt, mixed.items.size)
                    },
                    coverUrl = cover,
                    fallbackIcon = Icons.Filled.LibraryMusic,
                    onClick = { onMixedSelected(mixed) },
                    onQuickPlay = { onMixedQuickPlay(mixed) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item(key = "section_bili_folders", contentType = "section_header") {
            AppText(
                text = stringResource(R.string.local_audio_section_bili_folders),
                style = MaterialTheme.typography.labelLarge,
                color = AppContentColors.secondaryText(),
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        when {
            !isLoggedIn -> {
                item(key = "bili_login_prompt", contentType = "login_prompt") {
                    ListenVideoBiliLoginCard(onLogin = onLogin)
                }
            }

            isBiliLoading -> {
                item(key = "bili_loading", contentType = "loading") {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(120.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        AdaptiveLoadingIndicator()
                    }
                }
            }

            biliError != null -> {
                item(key = "bili_error", contentType = "error") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppText(
                            text = biliError,
                            style = MaterialTheme.typography.bodyMedium,
                            color = AppContentColors.secondaryText(),
                            modifier = Modifier.weight(1f),
                        )
                        AppTextButton(onClick = onRetryBili) {
                            AppText(stringResource(R.string.w13_retry))
                        }
                    }
                }
            }

            playlists.isEmpty() -> {
                item(key = "bili_empty", contentType = "empty") {
                    AppText(
                        text = stringResource(R.string.w13_aud_no_playable_folders),
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppContentColors.secondaryText(),
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                }
            }

            else -> {
                items(playlists, key = ListenVideoPlaylist::mediaId, contentType = { "playlist_card" }) { playlist ->
                    MusicEntityCard(
                        title = playlist.title,
                        subtitle = stringResource(R.string.w13_aud_playlist_count_fmt, playlist.trackCount),
                        coverUrl = playlist.coverUrl,
                        fallbackIcon = Icons.Filled.LibraryMusic,
                        onClick = { onSelected(playlist) },
                        onQuickPlay = { onQuickPlay(playlist) },
                        alignTitleLines = false,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun ListenVideoPlaylistActionsRow(
    onCreateMixedPlaylist: () -> Unit,
    onImportExternalPlaylist: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AppSurface(
            onClick = onCreateMixedPlaylist,
            shape = AppShapes.container(ContainerLevel.Card),
            color = AppSurfaceTokens.surface().copy(alpha = 0.68f),
            border = androidx.compose.foundation.BorderStroke(1.dp, AppContentColors.primaryText().copy(alpha = 0.12f)),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                AppIcon(
                    imageVector = Icons.Outlined.AddCircleOutline,
                    contentDescription = null,
                    tint = AppContentColors.accent(),
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                AppText(
                    text = stringResource(R.string.local_audio_create_playlist),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        AppSurface(
            onClick = onImportExternalPlaylist,
            shape = AppShapes.container(ContainerLevel.Card),
            color = AppSurfaceTokens.surface().copy(alpha = 0.68f),
            border = androidx.compose.foundation.BorderStroke(1.dp, AppContentColors.primaryText().copy(alpha = 0.12f)),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                AppIcon(
                    imageVector = MusicPlayerIcons.Queue,
                    contentDescription = null,
                    tint = AppContentColors.accent(),
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                AppText(
                    text = stringResource(R.string.local_audio_import_external_playlist),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ListenVideoBiliLoginCard(
    onLogin: () -> Unit,
) {
    AppSurface(
        shape = AppShapes.borderedContainer(ContainerLevel.Card),
        color = AppSurfaceTokens.surface().copy(alpha = 0.62f),
        border = androidx.compose.foundation.BorderStroke(1.dp, AppContentColors.primaryText().copy(alpha = 0.12f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                AppText(
                    text = stringResource(R.string.local_audio_login_bili_card_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                AppText(
                    text = stringResource(R.string.local_audio_login_bili_card_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
            }
            Spacer(Modifier.width(12.dp))
            AppButton(onClick = onLogin) {
                AppText(stringResource(R.string.w13_go_login))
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
    isCompactHeight: Boolean,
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
                contentPadding = libraryContentPadding(isCompactHeight),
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
                contentPadding = libraryContentPadding(isCompactHeight),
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
    isCompactHeight: Boolean,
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
                contentPadding = libraryContentPadding(isCompactHeight),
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
                contentPadding = libraryContentPadding(isCompactHeight),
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
                        onError = {
                            if (albumId != null ||
                                sizedCoverUrl.startsWith("${com.android.purebilibili.core.store.LOCAL_AUDIO_COVER_SCHEME}://")
                            ) {
                                imageFailed = true
                            }
                        },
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
            AppIconButton(onClick = onQuickPlay, modifier = Modifier.size(44.dp)) {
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
    blacklistedCount: Int = 0,
    onOpenBlacklist: (() -> Unit)? = null,
    onClose: () -> Unit,
    onRetry: () -> Unit,
    onTrackSelected: (List<ListenVideoTrack>, String) -> Unit,
    onAddAllToQueue: (() -> Unit)? = null,
    onTrackMore: ((ListenVideoTrack) -> Unit)? = null,
    applyNavigationBarsPadding: Boolean = true,
    compactHeader: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = if (applyNavigationBarsPadding) modifier.navigationBarsPadding() else modifier,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = if (compactHeader) 4.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                AppText(
                    text = title,
                    style = if (compactHeader) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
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
                if (onAddAllToQueue != null) {
                    AppTextButton(onClick = onAddAllToQueue) {
                        AppText(stringResource(R.string.local_audio_add_all_to_queue))
                    }
                }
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
                title = stringResource(
                    if (blacklistedCount > 0) R.string.listen_blacklist_all_hidden
                    else R.string.w13_aud_no_playable_in_list
                ),
                actionLabel = if (blacklistedCount > 0 && onOpenBlacklist != null) {
                    stringResource(R.string.listen_blacklist_manage_action)
                } else null,
                onAction = { onOpenBlacklist?.invoke() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
            )

            else -> LazyColumn(
                state = rememberStatusBarLazyListState(),
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 20.dp)
            ) {
                if (blacklistedCount > 0) {
                    item(key = "blacklist_hidden_banner", contentType = { "blacklist_banner" }) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = onOpenBlacklist != null) { onOpenBlacklist?.invoke() }
                                .padding(horizontal = 20.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppText(
                                text = stringResource(R.string.listen_blacklist_hidden_banner_fmt, blacklistedCount),
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText(),
                                modifier = Modifier.weight(1f),
                            )
                            if (onOpenBlacklist != null) {
                                AppText(
                                    text = stringResource(R.string.listen_blacklist_manage_action),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AppContentColors.accent(),
                                )
                            }
                        }
                    }
                }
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
                        if (onTrackMore != null) {
                            AppIconButton(
                                onClick = { onTrackMore(track) },
                                modifier = Modifier.size(40.dp),
                            ) {
                                AppIcon(
                                    Icons.Outlined.MoreHoriz,
                                    contentDescription = stringResource(R.string.local_audio_track_actions_cd),
                                    modifier = Modifier.size(18.dp),
                                    tint = AppContentColors.secondaryText(),
                                )
                            }
                        } else {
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ListenVideoLocalOverlays(
    localState: LocalAudioUiState,
    localAudioViewModel: LocalAudioViewModel,
    showLocalManageSheet: Boolean,
    onDismissLocalManageSheet: () -> Unit,
    requestDeviceMusicScan: () -> Unit,
    onLaunchSafFolderPicker: () -> Unit,
    openedLocalGroup: Pair<String, List<LocalAudioTrack>>?,
    onDismissLocalGroup: () -> Unit,
    selectedMixedPlaylistId: String?,
    onSelectMixedPlaylistId: (String?) -> Unit,
    addLocalToPlaylistId: String?,
    onSetAddLocalToPlaylistId: (String?) -> Unit,
    actionTargetItem: Triple<PlaylistItem, LocalPlaylistItem, String?>?,
    onSetActionTargetItem: (Triple<PlaylistItem, LocalPlaylistItem, String?>?) -> Unit,
    pendingAddToPlaylistItems: List<LocalPlaylistItem>?,
    onSetPendingAddToPlaylistItems: (List<LocalPlaylistItem>?) -> Unit,
    showCreatePlaylistDialog: Boolean,
    onSetShowCreatePlaylistDialog: (Boolean) -> Unit,
    createPlaylistWithPendingItems: Boolean,
    onSetCreatePlaylistWithPendingItems: (Boolean) -> Unit,
    showImportExternalDialog: Boolean,
    onDismissImportExternalDialog: () -> Unit,
    onPauseBackgroundLoading: () -> Unit,
    onPlayPlaylistItems: (List<PlaylistItem>, Int, Boolean) -> Unit,
    onRecordLocalLastPlayed: (LocalAudioTrack) -> Unit,
    onRecordPlaylistLastPlayed: (ListenSectionLastPlayed) -> Unit,
    enqueueSingleNext: (PlaylistItem) -> Unit,
    enqueueSingleEnd: (PlaylistItem) -> Unit,
    enqueueBatchEnd: (List<PlaylistItem>) -> Unit,
    onAddToListenBlacklist: ((PlaylistItem) -> Unit)? = null,
) {
    val overlayScope = rememberCoroutineScope()
    var pendingRemoveLocalTrack by remember { mutableStateOf<LocalAudioTrack?>(null) }
    var pendingDeleteLocalFileTrack by remember { mutableStateOf<LocalAudioTrack?>(null) }
    var pendingSystemDeleteTrack by remember { mutableStateOf<LocalAudioTrack?>(null) }
    val systemDeleteLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val confirmedTrack = pendingSystemDeleteTrack
        pendingSystemDeleteTrack = null
        if (result.resultCode == android.app.Activity.RESULT_OK && confirmedTrack != null) {
            localAudioViewModel.completeConfirmedFileDelete(confirmedTrack)
        }
    }

    if (showLocalManageSheet) {
        LocalAudioManageSheet(
            state = localState,
            onDismiss = onDismissLocalManageSheet,
            onScanDevice = requestDeviceMusicScan,
            onRescanAll = localAudioViewModel::rescanAll,
            onAddSafFolder = onLaunchSafFolderPicker,
            onRemoveSafFolder = { folder -> localAudioViewModel.removeSafFolder(folder.treeUri) },
            onMinDurationChange = localAudioViewModel::setMinDurationSec,
            onSkipSystemSoundsChange = localAudioViewModel::setSkipSystemSounds,
            onRestoreHiddenTracks = localAudioViewModel::restoreHiddenTracks,
            onClearAll = localAudioViewModel::clearAllLocalMusic,
        )
    }

    openedLocalGroup?.let { (groupTitle, groupTracks) ->
        val liveTrackIds = remember(localState.tracks) {
            localState.tracks.mapTo(HashSet(localState.tracks.size)) { it.id }
        }
        val liveGroupTracks = remember(groupTracks, liveTrackIds) {
            groupTracks.filter { it.id in liveTrackIds }
        }
        LaunchedEffect(liveGroupTracks.isEmpty()) {
            if (liveGroupTracks.isEmpty()) onDismissLocalGroup()
        }
        if (liveGroupTracks.isNotEmpty()) {
        AppModalBottomSheet(
            onDismissRequest = onDismissLocalGroup,
            containerColor = AppSurfaceTokens.surface().copy(alpha = 0.96f),
        ) {
            ListenVideoTrackSheet(
                title = groupTitle,
                tracks = liveGroupTracks.map {
                    ListenVideoTrack(
                        bvid = it.id,
                        cid = 0L,
                        title = it.title,
                        coverUrl = it.displayCoverModel,
                        durationMs = it.durationMs,
                        artistId = 0L,
                        artistName = it.artist.ifBlank { it.album.ifBlank { it.formatLabel } },
                        artistAvatarUrl = "",
                    )
                },
                isLoading = false,
                error = null,
                onClose = onDismissLocalGroup,
                onRetry = {},
                onTrackSelected = { _, bvid ->
                    val idx = liveGroupTracks.indexOfFirst { it.id == bvid }.coerceAtLeast(0)
                    liveGroupTracks.getOrNull(idx)?.let(onRecordLocalLastPlayed)
                    onDismissLocalGroup()
                    onPauseBackgroundLoading()
                    onPlayPlaylistItems(liveGroupTracks.map { it.toPlaylistItem() }, idx, false)
                },
                onAddAllToQueue = {
                    enqueueBatchEnd(liveGroupTracks.map { it.toPlaylistItem() })
                },
                onTrackMore = { track ->
                    liveGroupTracks.firstOrNull { it.id == track.bvid }?.let { local ->
                        onSetActionTargetItem(Triple(local.toPlaylistItem(), local.toLocalPlaylistItem(), null))
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        }
    }

    val activeMixedPlaylist = remember(localState.localPlaylists, selectedMixedPlaylistId) {
        selectedMixedPlaylistId?.let { id -> localState.localPlaylists.firstOrNull { it.id == id } }
    }
    if (activeMixedPlaylist != null) {
        MixedPlaylistDetailSheet(
            playlist = activeMixedPlaylist,
            onPlayAt = { index ->
                activeMixedPlaylist.items.getOrNull(index)?.let { item ->
                    onRecordPlaylistLastPlayed(
                        ListenSectionLastPlayed(
                            section = LISTEN_SECTION_KEY_PLAYLISTS,
                            itemId = item.bvid,
                            title = item.title.ifBlank { activeMixedPlaylist.name },
                            subtitle = activeMixedPlaylist.name,
                            coverUrl = item.cover,
                            durationMs = item.durationSec * 1_000L,
                            mixedPlaylistId = activeMixedPlaylist.id,
                            savedAtMs = System.currentTimeMillis(),
                        )
                    )
                }
                onSelectMixedPlaylistId(null)
                onPauseBackgroundLoading()
                onPlayPlaylistItems(activeMixedPlaylist.items.map { it.toPlaylistItem() }, index, false)
            },
            onAddAllToQueue = {
                enqueueBatchEnd(activeMixedPlaylist.items.map { it.toPlaylistItem() })
            },
            onAddLocalSongs = { onSetAddLocalToPlaylistId(activeMixedPlaylist.id) },
            onItemActions = { item ->
                onSetActionTargetItem(Triple(item.toPlaylistItem(), item, activeMixedPlaylist.id))
            },
            onDeletePlaylist = {
                localAudioViewModel.deleteMixedPlaylist(activeMixedPlaylist.id)
                onSelectMixedPlaylistId(null)
            },
            onDismiss = { onSelectMixedPlaylistId(null) },
        )
    }

    val targetPlaylistForLocalPicker = remember(localState.localPlaylists, addLocalToPlaylistId) {
        addLocalToPlaylistId?.let { id -> localState.localPlaylists.firstOrNull { it.id == id } }
    }
    if (targetPlaylistForLocalPicker != null) {
        LocalAudioPickerSheet(
            mode = LocalAudioPickerMode.PLAYLIST,
            onDismiss = { onSetAddLocalToPlaylistId(null) },
            onConfirm = { tracks ->
                localAudioViewModel.addItemsToMixedPlaylist(
                    playlist = targetPlaylistForLocalPicker,
                    items = tracks.map { it.toLocalPlaylistItem() },
                )
            },
        )
    }

    actionTargetItem?.let { (playlistItem, localItem, sourceMixedPlaylistId) ->
        val matchedLocalTrack = remember(playlistItem.bvid, localState.tracks) {
            if (playlistItem.isLocalAudio) {
                localState.tracks.firstOrNull { it.id == playlistItem.bvid }
            } else {
                null
            }
        }
        TrackMixActionSheet(
            title = playlistItem.title.ifBlank { playlistItem.bvid },
            subtitle = playlistItem.owner,
            onPlayNext = { enqueueSingleNext(playlistItem) },
            onAddToQueue = { enqueueSingleEnd(playlistItem) },
            onAddToPlaylist = { onSetPendingAddToPlaylistItems(listOf(localItem)) },
            onRemoveFromPlaylist = sourceMixedPlaylistId?.let { pid ->
                { localAudioViewModel.removeItemFromMixedPlaylist(pid, playlistItem.bvid) }
            },
            onRemoveFromLocalLibrary = if (matchedLocalTrack != null && sourceMixedPlaylistId == null) {
                { pendingRemoveLocalTrack = matchedLocalTrack }
            } else null,
            onDeleteLocalFile = if (matchedLocalTrack != null && sourceMixedPlaylistId == null) {
                { pendingDeleteLocalFileTrack = matchedLocalTrack }
            } else null,
            onAddToListenBlacklist = if (!playlistItem.isLocalAudio && onAddToListenBlacklist != null) {
                { onAddToListenBlacklist(playlistItem) }
            } else null,
            onDismiss = { onSetActionTargetItem(null) },
        )
    }

    val deleteFilePlaylistCount = remember(pendingDeleteLocalFileTrack?.id, localState.localPlaylists) {
        val trackId = pendingDeleteLocalFileTrack?.id ?: return@remember 0
        localState.localPlaylists.count { pl -> pl.items.any { it.bvid == trackId } }
    }
    LocalAudioTrackDeleteDialogs(
        pendingRemoveTrack = pendingRemoveLocalTrack,
        pendingDeleteFileTrack = pendingDeleteLocalFileTrack,
        referencedPlaylistCount = deleteFilePlaylistCount,
        onDismissRemove = { pendingRemoveLocalTrack = null },
        onConfirmRemove = { track ->
            pendingRemoveLocalTrack = null
            localAudioViewModel.removeTrackFromLibrary(track)
        },
        onDismissDeleteFile = { pendingDeleteLocalFileTrack = null },
        onConfirmDeleteFile = { track ->
            pendingDeleteLocalFileTrack = null
            overlayScope.launch {
                val result = localAudioViewModel.requestDeleteLocalTrackFile(track)
                if (result is com.android.purebilibili.feature.audio.local.LocalAudioFileDeleteResult.NeedsSystemConfirmation) {
                    pendingSystemDeleteTrack = track
                    systemDeleteLauncher.launch(
                        androidx.activity.result.IntentSenderRequest.Builder(result.intentSender).build()
                    )
                }
            }
        },
    )

    pendingAddToPlaylistItems?.let { itemsToAdd ->
        AddToMixedPlaylistSheet(
            playlists = localState.localPlaylists,
            onSelectPlaylist = { target ->
                localAudioViewModel.addItemsToMixedPlaylist(target, itemsToAdd)
            },
            onCreateNewPlaylist = {
                onSetCreatePlaylistWithPendingItems(true)
                onSetShowCreatePlaylistDialog(true)
            },
            onDismiss = {
                if (!createPlaylistWithPendingItems) {
                    onSetPendingAddToPlaylistItems(null)
                }
            },
        )
    }

    if (showCreatePlaylistDialog) {
        CreateMixedPlaylistDialog(
            onDismiss = {
                onSetShowCreatePlaylistDialog(false)
                if (createPlaylistWithPendingItems) {
                    onSetCreatePlaylistWithPendingItems(false)
                    onSetPendingAddToPlaylistItems(null)
                }
            },
            onCreate = { name ->
                val initial = if (createPlaylistWithPendingItems) pendingAddToPlaylistItems.orEmpty() else emptyList()
                localAudioViewModel.createMixedPlaylist(name, initial)
                onSetCreatePlaylistWithPendingItems(false)
                onSetPendingAddToPlaylistItems(null)
            },
        )
    }

    if (showImportExternalDialog) {
        ExternalPlaylistImportDialog(
            onDismiss = onDismissImportExternalDialog,
            onSaved = { saved ->
                if (saved.items.isNotEmpty()) {
                    val first = saved.items.first()
                    onRecordPlaylistLastPlayed(
                        ListenSectionLastPlayed(
                            section = LISTEN_SECTION_KEY_PLAYLISTS,
                            itemId = first.bvid,
                            title = first.title.ifBlank { saved.name },
                            subtitle = saved.name,
                            coverUrl = first.cover,
                            durationMs = first.durationSec * 1_000L,
                            mixedPlaylistId = saved.id,
                            savedAtMs = System.currentTimeMillis(),
                        )
                    )
                    onPauseBackgroundLoading()
                    onPlayPlaylistItems(saved.items.map { it.toPlaylistItem() }, 0, false)
                }
            },
        )
    }
}

@Composable
internal fun ListenSectionLastPlayedCard(
    record: ListenSectionLastPlayed,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sizedCover = remember(record.coverUrl) {
        if (record.coverUrl.startsWith("http", ignoreCase = true)) {
            FormatUtils.buildSizedImageUrl(record.coverUrl, width = 160, height = 160)
        } else {
            record.coverUrl
        }
    }
    val subtitle = remember(record.subtitle, record.positionMs, record.durationMs) {
        formatListenSectionLastPlayedSubtitle(record)
    }
    AppSurface(
        modifier = modifier.clickable(onClick = onClick),
        shape = AppShapes.container(ContainerLevel.Card),
        color = AppSurfaceTokens.surface().copy(alpha = 0.62f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            AppContentColors.accent().copy(alpha = 0.30f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (sizedCover.isNotBlank()) {
                PageAwareAsyncImage(
                    model = sizedCover,
                    contentDescription = null,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(AppShapes.container(ContainerLevel.Field)),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(AppShapes.container(ContainerLevel.Field))
                        .background(AppContentColors.accent().copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(
                        imageVector = MusicPlayerIcons.LyricsNote,
                        contentDescription = null,
                        tint = AppContentColors.accent(),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(
                        imageVector = MusicPlayerIcons.History,
                        contentDescription = null,
                        tint = AppContentColors.accent(),
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    AppText(
                        text = "上次在听",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.accent(),
                    )
                }
                AppText(
                    text = record.title.ifBlank { record.itemId },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.SemiBold,
                )
                if (subtitle.isNotBlank()) {
                    AppText(
                        text = subtitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            AppIcon(
                imageVector = MusicPlayerIcons.Play,
                contentDescription = "继续播放",
                tint = AppContentColors.accent(),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun libraryContentPadding(isCompactHeight: Boolean = false): PaddingValues {
    val bottomDockClearance = com.android.purebilibili.core.ui.LocalBottomBarContentPadding.current
    val bottomPadding = resolveListenVideoBottomPaddingDp(
        bottomDockClearanceDp = bottomDockClearance.value,
        isCompactHeight = isCompactHeight,
    ).dp
    return PaddingValues(
        start = 20.dp,
        top = if (isCompactHeight) 6.dp else 10.dp,
        end = 20.dp,
        bottom = bottomPadding,
    )
}
