@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.feature.video.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import com.android.purebilibili.core.ui.AppModalBottomSheet
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.android.purebilibili.core.ui.components.LocalAppBulletinController
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.android.purebilibili.core.player.PlayerVolumeController
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.data.model.response.Page
import com.android.purebilibili.feature.audio.lyrics.BiliSubtitleLyricsPolicy
import com.android.purebilibili.feature.audio.lyrics.LyricSource
import com.android.purebilibili.feature.audio.player.AudioNowPlayingSession
import com.android.purebilibili.feature.audio.player.MusicPlayerUiState
import com.android.purebilibili.feature.audio.player.MusicLyricCandidateUi
import com.android.purebilibili.feature.audio.player.MusicQueueItemUi
import com.android.purebilibili.feature.audio.screen.MusicPlayerContent
import com.android.purebilibili.feature.audio.viewmodel.MusicViewModel
import com.android.purebilibili.feature.video.player.MiniPlayerManager
import com.android.purebilibili.core.store.PlayHistoryEntry
import com.android.purebilibili.core.store.PlayHistoryStore
import com.android.purebilibili.core.store.PlayLastSession
import com.android.purebilibili.feature.video.player.PlaylistItem
import com.android.purebilibili.feature.video.player.PlaylistManager
import com.android.purebilibili.feature.video.subtitle.buildSubtitleTrackOptions
import com.android.purebilibili.feature.video.usecase.playPlayerFromUserAction
import com.android.purebilibili.feature.video.playback.audio.resolveAudioQualityControlPresentation
import com.android.purebilibili.feature.video.share.VideoShareSheet
import com.android.purebilibili.feature.video.share.buildVideoSharePayload
import com.android.purebilibili.feature.video.ui.components.CollectionSheet
import com.android.purebilibili.feature.video.ui.components.PlayerEpisodeMenu
import com.android.purebilibili.feature.video.ui.components.PlaybackSpeed
import com.android.purebilibili.feature.video.ui.components.formatPlayerMenuTimerValue
import com.android.purebilibili.feature.video.ui.components.SpeedSelectionMenuDialog
import com.android.purebilibili.feature.video.ui.components.VideoCommentSheetHost
import com.android.purebilibili.feature.video.ui.components.commentThreadNavigationBlur
import com.android.purebilibili.feature.video.viewmodel.VideoCommentViewModel
import com.android.purebilibili.feature.video.viewmodel.VideoEngagementViewModel
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackUiState
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

private data class AudioPlaybackSnapshot(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1f
)

private fun minimizeAudioModeToBottomBar(
    context: android.content.Context,
    scope: kotlinx.coroutines.CoroutineScope,
    miniPlayerManager: MiniPlayerManager,
    info: com.android.purebilibili.data.model.response.ViewInfo,
    displayTitle: String,
    durationMs: Long,
    localAudioUri: String? = null,
    localAlbum: String = "",
    onMinimize: () -> Unit,
) {
    val isLocalAudio = com.android.purebilibili.core.store.isLocalAudioId(info.bvid)
    if (info.bvid.isNotBlank() && (info.cid > 0L || isLocalAudio)) {
        val existingQueueItem = PlaylistManager.playlist.value.firstOrNull { it.bvid == info.bvid }
        PlaylistManager.adoptCurrentPlayback(
            PlaylistItem(
                bvid = info.bvid,
                cid = info.cid,
                title = displayTitle,
                cover = info.pic,
                owner = info.owner.name,
                duration = durationMs.coerceAtLeast(0L) / 1000L,
                ownerFace = if (isLocalAudio) "" else FormatUtils.fixImageUrl(info.owner.face),
                localAudioUri = localAudioUri ?: existingQueueItem?.localAudioUri,
                localAlbum = localAlbum.ifBlank { existingQueueItem?.localAlbum.orEmpty() },
                localLyricsUri = existingQueueItem?.localLyricsUri,
                localFilePath = existingQueueItem?.localFilePath.orEmpty(),
            )
        )
    }
    AudioNowPlayingSession.markListening(preferAudioMode = true)
    miniPlayerManager.exitMiniMode(animate = false)
    if (!SettingsManager.getAudioNowPlayingBarEnabledSync(context)) {
        scope.launch { SettingsManager.setAudioNowPlayingBarEnabled(context, true) }
    }
    onMinimize()
}

internal fun resolveAudioModeTrackTitle(
    videoTitle: String,
    currentCid: Long,
    pages: List<Page>
): String {
    if (pages.size <= 1 && videoTitle.isNotBlank()) return videoTitle

    return pages.firstOrNull { it.cid == currentCid }
        ?.part
        ?.takeIf { it.isNotBlank() }
        ?: videoTitle
}

/** 对外分享用视频标题，避免分 P 名/曲目 override 顶掉真实标题。 */
internal fun resolveAudioModeShareTitle(
    videoTitle: String,
    displayTitle: String,
): String {
    return videoTitle.trim().ifBlank { displayTitle.trim() }
}

internal data class AudioModeLyricMetadata(
    val title: String,
    val artist: String
)

internal fun resolveAudioModeLyricMetadata(
    trackTitle: String,
    fallbackArtist: String
): AudioModeLyricMetadata {
    val match = Regex(
        """^\s*(?:P?\d{1,4}\s*[.、:：_-]\s*)?(.+?)\s+[-–—]\s+(.+?)\s*$""",
        RegexOption.IGNORE_CASE
    ).matchEntire(trackTitle)
    return AudioModeLyricMetadata(
        title = match?.groupValues?.getOrNull(1)?.trim().orEmpty().ifBlank { trackTitle },
        artist = match?.groupValues?.getOrNull(2)?.trim().orEmpty().ifBlank { fallbackArtist }
    )
}

internal data class AudioModeDisplayQueueEntry(
    val playlistIndex: Int = -1,
    val pageIndex: Int? = null,
    val bvid: String = "",
    val cid: Long = 0L,
    val isSubItem: Boolean = false,
)

internal data class AudioModeDisplayQueue(
    val items: List<MusicQueueItemUi>,
    val entries: List<AudioModeDisplayQueueEntry>,
    val currentIndex: Int,
    val hasExpandedExternalSubItems: Boolean,
)

internal fun buildAudioModeDisplayQueue(
    playlist: List<PlaylistItem>,
    playlistIndex: Int,
    info: com.android.purebilibili.data.model.response.ViewInfo,
    displayTitle: String,
    related: List<com.android.purebilibili.data.model.response.RelatedVideo>,
    localBadgeText: String = "本地",
): AudioModeDisplayQueue {
    if (playlist.isEmpty()) {
        if (info.pages.size > 1) {
            val coverUrl = FormatUtils.fixImageUrl(info.pic)
            val items = info.pages.map { page ->
                MusicQueueItemUi(
                    stableId = "video:${info.bvid}:${page.cid}",
                    title = if (page.part.isNotBlank()) page.part else "$displayTitle P${page.page}",
                    artist = info.owner.name,
                    coverUrl = coverUrl,
                    badgeText = "P${page.page.takeIf { it > 0 } ?: ""}".takeIf { it.length > 1 },
                )
            }
            val entries = info.pages.mapIndexed { pageIdx, page ->
                AudioModeDisplayQueueEntry(
                    pageIndex = pageIdx,
                    bvid = info.bvid,
                    cid = page.cid,
                )
            }
            val currentIdx = info.pages.indexOfFirst { it.cid == info.cid }.takeIf { it >= 0 } ?: 0
            return AudioModeDisplayQueue(
                items = items,
                entries = entries,
                currentIndex = currentIdx,
                hasExpandedExternalSubItems = false,
            )
        }
        if (related.isNotEmpty()) {
            val currentItem = MusicQueueItemUi(
                stableId = "video:${info.bvid}:${info.cid}",
                title = displayTitle,
                artist = info.owner.name,
                coverUrl = FormatUtils.fixImageUrl(info.pic),
            )
            val items = listOf(currentItem) + related.take(10).map { rel ->
                MusicQueueItemUi(
                    stableId = "video:${rel.bvid}:${rel.cid}",
                    title = rel.title,
                    artist = rel.owner.name,
                    coverUrl = FormatUtils.fixImageUrl(rel.pic),
                )
            }
            val entries = listOf(
                AudioModeDisplayQueueEntry(bvid = info.bvid, cid = info.cid)
            ) + related.take(10).map { rel ->
                AudioModeDisplayQueueEntry(bvid = rel.bvid, cid = rel.cid)
            }
            return AudioModeDisplayQueue(
                items = items,
                entries = entries,
                currentIndex = 0,
                hasExpandedExternalSubItems = false,
            )
        }
        return AudioModeDisplayQueue(
            items = listOf(
                MusicQueueItemUi(
                    stableId = "video:${info.bvid}:${info.cid}",
                    title = displayTitle,
                    artist = info.owner.name,
                    coverUrl = FormatUtils.fixImageUrl(info.pic),
                    badgeText = localBadgeText.takeIf {
                        com.android.purebilibili.core.store.isLocalAudioId(info.bvid)
                    },
                )
            ),
            entries = listOf(AudioModeDisplayQueueEntry(bvid = info.bvid, cid = info.cid)),
            currentIndex = 0,
            hasExpandedExternalSubItems = false,
        )
    }

    val canExpandCurrentPages = info.pages.size > 1 && playlist.count { it.bvid == info.bvid } == 1
    val occurrences = mutableMapOf<Pair<String, Long>, Int>()
    val items = ArrayList<MusicQueueItemUi>(playlist.size + if (canExpandCurrentPages) info.pages.size else 0)
    val entries = ArrayList<AudioModeDisplayQueueEntry>(playlist.size + if (canExpandCurrentPages) info.pages.size else 0)
    var hasExpandedExternalSubItems = false
    var resolvedCurrentIndex = -1

    playlist.forEachIndexed { idx, item ->
        if (canExpandCurrentPages && item.bvid == info.bvid) {
            hasExpandedExternalSubItems = playlist.size > 1
            val itemCover = FormatUtils.fixImageUrl(item.cover.ifBlank { info.pic })
            val subtitle = listOf(info.title.takeIf { it.isNotBlank() }, info.owner.name.takeIf { it.isNotBlank() })
                .filterNotNull()
                .joinToString(" · ")
                .ifBlank { item.owner }
            info.pages.forEachIndexed { pageIdx, page ->
                val displayPosition = items.size
                items += MusicQueueItemUi(
                    stableId = "video:${info.bvid}:${page.cid}:sub:$pageIdx",
                    title = page.part.ifBlank { if (pageIdx == 0) info.title else "P${pageIdx + 1}" },
                    artist = subtitle,
                    coverUrl = itemCover,
                    isSubItem = hasExpandedExternalSubItems,
                    badgeText = "P${pageIdx + 1}",
                )
                entries += AudioModeDisplayQueueEntry(
                    playlistIndex = idx,
                    pageIndex = pageIdx,
                    bvid = info.bvid,
                    cid = page.cid,
                    isSubItem = hasExpandedExternalSubItems,
                )
                if (page.cid == info.cid || (resolvedCurrentIndex < 0 && idx == playlistIndex && pageIdx == 0)) {
                    resolvedCurrentIndex = displayPosition
                }
            }
        } else {
            val identity = item.bvid to item.cid
            val occurrence = occurrences.getOrDefault(identity, 0)
            occurrences[identity] = occurrence + 1
            val displayPosition = items.size
            val matchedPageNumber = if (item.bvid == info.bvid && info.pages.size > 1) {
                info.pages.indexOfFirst { it.cid == item.cid }.takeIf { it >= 0 }?.plus(1)
            } else {
                null
            }
            items += MusicQueueItemUi(
                stableId = "video:${item.bvid}:${item.cid}:$occurrence",
                title = item.title,
                artist = item.owner,
                coverUrl = FormatUtils.fixImageUrl(
                    if (item.bvid == info.bvid) item.cover.ifBlank { info.pic } else item.cover
                ),
                badgeText = when {
                    item.isLocalAudio -> localBadgeText
                    matchedPageNumber != null -> "P$matchedPageNumber"
                    else -> null
                },
            )
            entries += AudioModeDisplayQueueEntry(
                playlistIndex = idx,
                bvid = item.bvid,
                cid = item.cid,
            )
            if (idx == playlistIndex) {
                resolvedCurrentIndex = displayPosition
            }
        }
    }

    val safeCurrentIndex = resolvedCurrentIndex.takeIf { it in items.indices }
        ?: playlistIndex.takeIf { it in items.indices }
        ?: 0
    return AudioModeDisplayQueue(
        items = items,
        entries = entries,
        currentIndex = safeCurrentIndex,
        hasExpandedExternalSubItems = hasExpandedExternalSubItems,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AudioModeMusicPlayer(
    viewModel: VideoPlaybackViewModel,
    successState: VideoPlaybackUiState.Success?,
    player: Player?,
    onBack: () -> Unit,
    onMinimizeToBar: (() -> Unit)? = null,
    onVideoModeClick: (String, Long) -> Unit,
    isInPipMode: Boolean,
    showPipButton: Boolean,
    onEnterPip: () -> Unit,
    sleepTimerMinutes: Int?,
    titleOverride: String?,
    liquidGlassEffectsEnabled: Boolean,
    onToggleOrientation: (() -> Unit)? = null,
    orientationActionLabel: String = stringResource(R.string.w10v_landscape),
    engagementViewModel: VideoEngagementViewModel = viewModel(),
    onUserClick: (Long) -> Unit = {},
    onOpenBilibiliLink: ((String) -> Unit)? = null,
) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    if (successState == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(androidx.compose.material3.MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            AdaptiveLoadingIndicator(color = Color.White)
        }
        return
    }

    val context = LocalContext.current
    val info = successState.info
    val isLocalAudio = com.android.purebilibili.core.store.isLocalAudioId(info.bvid)
    val localBadgeLabel = stringResource(R.string.local_audio_badge)
    val displayTitle = resolveAudioModeTrackTitle(
        videoTitle = titleOverride?.takeIf { it.isNotBlank() } ?: info.title,
        currentCid = info.cid,
        pages = info.pages
    )
    val playlist by PlaylistManager.playlist.collectAsStateWithLifecycle()
    val playlistIndex by PlaylistManager.currentIndex.collectAsStateWithLifecycle()
    val playMode by PlaylistManager.playMode.collectAsStateWithLifecycle()
    val shuffleEnabled by PlaylistManager.shuffleEnabled.collectAsStateWithLifecycle()
    val blockedListenBvids by com.android.purebilibili.core.store.ListenVideoBlacklistStore.blockedBvidsFlow.collectAsStateWithLifecycle()
    LaunchedEffect(context) {
        com.android.purebilibili.core.store.ListenVideoBlacklistStore.ensureLoaded(context)
    }
    val playback = rememberAudioPlaybackSnapshot(player)
    val lyricsViewModel = androidx.lifecycle.viewmodel.compose.viewModel<MusicViewModel>(
        key = "audio_mode_lyrics"
    )
    val suppliedLyricsState by lyricsViewModel.uiState.collectAsStateWithLifecycle()
    val lyricsState = suppliedLyricsState.takeIf { it.lyricsOwnerKey == "video:${info.bvid}:${info.cid}" }
        ?: com.android.purebilibili.feature.audio.viewmodel.MusicUiState(isLyricsSearching = true)
    var showCollectionSheet by remember { mutableStateOf(false) }
    var showPageSelector by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showComments by remember { mutableStateOf(false) }
    var commentSheetBlurProgress by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var showShare by remember { mutableStateOf(false) }
    val showFavoriteFolderDialog by viewModel.favoriteFolderDialogVisible.collectAsStateWithLifecycle()
    val engagementState by engagementViewModel.uiState.collectAsStateWithLifecycle()
    val sleepTimerMiniManager = remember(context) { MiniPlayerManager.getInstance(context) }
    val nearbyHandoff = com.android.purebilibili.feature.nearby.LocalNearbyHandoff.current
    val nearbyAudioQualityId = successState.selectedAudioQuality.takeIf { it > 0 } ?: 0
    val nearbyAudioQualityLabel = remember(
        successState.selectedAudioQuality,
        successState.availableAudioQualities,
    ) {
        successState.availableAudioQualities
            .firstOrNull { it.preferenceId == successState.selectedAudioQuality }
            ?.label
            .orEmpty()
    }
    val nearbyAvailableAudioQualities = remember(successState.availableAudioQualities) {
        successState.availableAudioQualities
            .map { it.preferenceId }
            .filter { it > 0 }
    }
    DisposableEffect(
        player,
        info.bvid,
        info.cid,
        displayTitle,
        info.pic,
        isLocalAudio,
        nearbyAudioQualityId,
        nearbyAudioQualityLabel,
        nearbyAvailableAudioQualities,
    ) {
        val activePlayer = player
        if (activePlayer != null && !isLocalAudio && info.bvid.isNotBlank() && info.cid > 0L) {
            com.android.purebilibili.feature.nearby.NearbyPlaybackBridge.bindAudioMode(
                bvid = info.bvid,
                cid = info.cid,
                title = displayTitle,
                cover = info.pic,
                player = activePlayer,
                audioQualityId = nearbyAudioQualityId,
                audioQualityLabel = nearbyAudioQualityLabel,
                availableAudioQualityIds = nearbyAvailableAudioQualities,
                onChangeAudioQuality = viewModel::setAudioQuality,
            )
        }
        onDispose {
            if (activePlayer != null) {
                com.android.purebilibili.feature.nearby.NearbyPlaybackBridge.unbindAudioMode(activePlayer)
            }
        }
    }

    // ---- 播放历史记录与冷启动续播 ----
    val historyScope = rememberCoroutineScope()
    LaunchedEffect(info.bvid, info.cid) {
        PlayHistoryStore.record(
            context = context,
            entry = PlayHistoryEntry(
                bvid = info.bvid,
                cid = info.cid,
                title = displayTitle,
                cover = info.pic,
                owner = info.owner.name,
                durationSec = 0L,
                lastPlayedAtMs = System.currentTimeMillis()
            )
        )
    }
    // 播放中每 5 秒保存续播会话，供「启动自动播放」使用
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(player, playback.isPlaying, info.bvid, info.cid, lifecycleOwner) {
        if (player == null || !playback.isPlaying) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                delay(5_000L)
                if (!player.isPlaying) continue
                val positionMs = player.currentPosition.coerceAtLeast(0L)
                val durationMs = player.duration.coerceAtLeast(0L)
                PlayHistoryStore.saveLastSession(
                    context,
                    PlayLastSession(
                        bvid = info.bvid,
                        cid = info.cid,
                        title = displayTitle,
                        cover = info.pic,
                        owner = info.owner.name,
                        positionMs = positionMs,
                        savedAtMs = System.currentTimeMillis()
                    )
                )
                PlayHistoryStore.updateSectionLastPlayedProgress(
                    context = context,
                    itemId = info.bvid,
                    cid = info.cid,
                    positionMs = positionMs,
                    durationMs = durationMs,
                )
            }
        }
    }
    LaunchedEffect(player, info.bvid, info.cid) {
        if (AudioStartupAutoPlayGuard.handled) return@LaunchedEffect
        val enabled = SettingsManager.getStartupAutoPlayEnabled(context).firstOrNull() == true
        if (AudioStartupAutoPlayGuard.handled) return@LaunchedEffect
        AudioStartupAutoPlayGuard.handled = true
        if (!enabled) return@LaunchedEffect
        val session = PlayHistoryStore.lastSession(context).firstOrNull() ?: return@LaunchedEffect
        if (session.bvid.isBlank()) return@LaunchedEffect
        // 用户已明确打开另一条视频时绝不劫持为旧会话；仅当未指定视频或打开的就是上次曲目时才恢复续播。
        if (info.bvid.isNotBlank() && info.bvid != session.bvid) return@LaunchedEffect
        if (info.bvid == session.bvid) {
            val activePlayer = player ?: return@LaunchedEffect
            if (session.positionMs > 0L && activePlayer.currentPosition <= 1_000L) {
                activePlayer.seekTo(session.positionMs)
            }
            if (!activePlayer.isPlaying) {
                playPlayerFromUserAction(activePlayer)
            }
            return@LaunchedEffect
        }
        if (PlaylistManager.playlist.value.isNotEmpty()) return@LaunchedEffect
        PlaylistManager.addToPlaylist(
            PlaylistItem(
                bvid = session.bvid,
                cid = session.cid,
                title = session.title,
                cover = session.cover,
                owner = session.owner
            )
        )
        viewModel.loadVideo(
            bvid = session.bvid,
            cid = session.cid,
            autoPlay = true,
            fallbackResumePositionMs = session.positionMs,
        )
    }
    val coinSuccessHaptic = rememberUpdatedState(
        com.android.purebilibili.feature.video.ui.components.rememberVideoActionSuccessHaptic()
    )
    val likeBulletinController by rememberUpdatedState(LocalAppBulletinController.current)
    LaunchedEffect(engagementViewModel) {
        engagementViewModel.events.collect { event ->
            if (event is com.android.purebilibili.feature.video.viewmodel.VideoEngagementEvent.Message) {
                val bulletin = likeBulletinController
                if (event.isLikeFeedback && bulletin != null) {
                    bulletin.show(message = event.text)
                } else {
                    viewModel.toast(event.text)
                }
            } else if (event is com.android.purebilibili.feature.video.viewmodel.VideoEngagementEvent.CoinSucceeded &&
                engagementViewModel.uiState.value.subject == event.subject &&
                com.android.purebilibili.feature.video.viewmodel.matchesVideoEngagementAccount(event.accountSession)
            ) {
                coinSuccessHaptic.value()
            }
        }
    }
    val commentViewModel: VideoCommentViewModel = viewModel()
    val currentSpeed = player?.playbackParameters?.speed ?: 1f

    val metadataDurationMs = info.pages
        .firstOrNull { it.cid == info.cid }
        ?.duration
        ?.times(1_000L)
        ?: 0L
    val lyricsDurationMs = playback.durationMs.takeIf { it > 0L } ?: metadataDurationMs
    val lyricMetadata = remember(displayTitle, info.owner.name) {
        resolveAudioModeLyricMetadata(displayTitle, info.owner.name)
    }

    LaunchedEffect(Unit) {
        lyricsViewModel.initPlayer(context)
    }
    val currentLocalQueueItem = remember(playlist, info.bvid, isLocalAudio) {
        if (isLocalAudio) playlist.firstOrNull { it.bvid == info.bvid } else null
    }
    LaunchedEffect(
        info.bvid,
        info.cid,
        displayTitle,
        info.owner.name,
        lyricsDurationMs,
        isLocalAudio,
        successState.playUrl,
        currentLocalQueueItem?.localLyricsUri,
        currentLocalQueueItem?.localFilePath,
    ) {
        if (isLocalAudio) {
            val storedTrack = com.android.purebilibili.feature.audio.local.LocalAudioRepository
                .getTrackById(context, info.bvid)
            lyricsViewModel.loadLyricsForLocalAudio(
                context = context,
                trackId = info.bvid,
                audioUri = successState.playUrl.ifBlank { storedTrack?.contentUri.orEmpty() },
                lyricsUri = currentLocalQueueItem?.localLyricsUri ?: storedTrack?.lyricsUri,
                filePath = currentLocalQueueItem?.localFilePath?.ifBlank { null } ?: storedTrack?.filePath,
                title = lyricMetadata.title,
                artist = lyricMetadata.artist,
                durationMs = lyricsDurationMs,
            )
        } else {
            lyricsViewModel.loadLyricsForVideo(
                title = lyricMetadata.title,
                artist = lyricMetadata.artist,
                bvid = info.bvid,
                cid = info.cid,
                durationMs = lyricsDurationMs,
                originalTitle = displayTitle,
                artistIsUploader = lyricMetadata.artist == info.owner.name,
            )
        }
    }

    val displayQueue = remember(playlist, playlistIndex, info, displayTitle, successState.related, localBadgeLabel) {
        buildAudioModeDisplayQueue(
            playlist = playlist,
            playlistIndex = playlistIndex,
            info = info,
            displayTitle = displayTitle,
            related = successState.related,
            localBadgeText = localBadgeLabel,
        )
    }
    val queue = displayQueue.items
    val sleepAfterCurrent by viewModel.sleepAfterCurrent.collectAsStateWithLifecycle()
    val currentIndex = displayQueue.currentIndex
    val coverUrl = queue.getOrNull(currentIndex)?.coverUrl ?: FormatUtils.fixImageUrl(info.pic)
    val audioNowPlayingBarEnabled by SettingsManager
        .getAudioNowPlayingBarEnabled(context)
        .collectAsStateWithLifecycle(initialValue = true)
    LaunchedEffect(player, info.bvid, info.cid, displayTitle, coverUrl, audioNowPlayingBarEnabled) {
        if (!audioNowPlayingBarEnabled) return@LaunchedEffect
        val exoPlayer = player as? ExoPlayer ?: return@LaunchedEffect
        MiniPlayerManager.getInstance(context).setVideoInfo(
            bvid = info.bvid,
            title = displayTitle,
            cover = coverUrl,
            owner = info.owner.name,
            cid = info.cid,
            aid = info.aid,
            externalPlayer = exoPlayer
        )
    }
    val audioQualityPresentation = remember(
        successState.availableAudioQualities,
        successState.selectedAudioQuality
    ) {
        resolveAudioQualityControlPresentation(
            options = successState.availableAudioQualities,
            selectedAudioQuality = successState.selectedAudioQuality
        )
    }
    val favoriteQuickSaveDefaultFolder by com.android.purebilibili.core.store.FavoriteInteractionSettingsStore
        .getQuickSaveDefaultFolder(LocalContext.current)
        .collectAsStateWithLifecycle(initialValue = false)

    var audioSecondaryTrackKey by remember(info.bvid, info.cid) { mutableStateOf<String?>(null) }
    var audioSecondaryRequestId by remember(info.bvid, info.cid) { androidx.compose.runtime.mutableIntStateOf(0) }
    val secondaryTrack = successState.subtitleTracks.firstOrNull {
        it.trackKey == (audioSecondaryTrackKey ?: successState.subtitleSecondaryTrackKey) &&
            it.trackKey != successState.subtitlePrimaryTrackKey
    }
    val selectedSecondaryCues = androidx.compose.runtime.key(info.bvid, info.cid, secondaryTrack?.trackKey, audioSecondaryTrackKey, audioSecondaryRequestId) {
        androidx.compose.runtime.produceState<Result<List<com.android.purebilibili.feature.video.subtitle.SubtitleCue>>?>(initialValue = null) {
            if (audioSecondaryTrackKey != null && secondaryTrack != null) {
                value = com.android.purebilibili.data.repository.VideoRepository.getSubtitleCues(
                    subtitleUrl = secondaryTrack.subtitleUrl,
                    bvid = info.bvid,
                    cid = info.cid,
                    subtitleId = secondaryTrack.id,
                    subtitleIdStr = secondaryTrack.idStr,
                    subtitleLan = secondaryTrack.lan,
                )
            }
        }
    }
    val audioSecondaryCues = when {
        secondaryTrack == null -> emptyList()
        audioSecondaryTrackKey == null -> successState.subtitleSecondaryCues
        else -> selectedSecondaryCues.value?.getOrNull().orEmpty()
    }
    val subtitleLyrics = remember(
        successState.subtitlePrimaryCues,
        audioSecondaryCues,
        successState.subtitlePrimaryLikelyAi,
        successState.subtitlePrimaryLanguage,
        successState.subtitleTracks,
        successState.subtitlePrimaryTrackKey
    ) {
        val selectedTrack = successState.subtitleTracks.firstOrNull {
            it.trackKey == successState.subtitlePrimaryTrackKey
        }
        BiliSubtitleLyricsPolicy.convertSubtitlesToLyricDocument(
            primaryCues = successState.subtitlePrimaryCues,
            secondaryCues = audioSecondaryCues,
            isAiGenerated = successState.subtitlePrimaryLikelyAi,
            languageLabel = selectedTrack?.lanDoc ?: successState.subtitlePrimaryLanguage
        )
    }
    val subtitleLanguageOptions = remember(successState.subtitleTracks, successState.subtitlePrimaryTrackKey) {
        buildSubtitleTrackOptions(
            tracks = successState.subtitleTracks,
            selectedTrackKey = successState.subtitlePrimaryTrackKey
        ).map { it.trackKey to it.label }
    }
    var subtitleLanguageManuallySelected by remember(info.bvid, info.cid) { mutableStateOf(false) }
    var videoSubtitlesEnabled by rememberSaveable { mutableStateOf(true) }
    var subtitleOffsetMs by remember(info.bvid, info.cid) { mutableStateOf(0L) }
    val adjustedSubtitleLyrics = remember(subtitleLyrics, subtitleOffsetMs) {
        subtitleLyrics?.withOffset(subtitleOffsetMs)
    }

    val effectiveLyrics = remember(
        lyricsState.lyricsDocument,
        adjustedSubtitleLyrics,
        subtitleLanguageManuallySelected,
        videoSubtitlesEnabled,
    ) {
        // 视频字幕与搜索歌词都存在时，按时间轴对齐度取舍，避免错位的搜索歌词盖过本地字幕
        if (!videoSubtitlesEnabled) {
            lyricsState.lyricsDocument
        } else if (subtitleLanguageManuallySelected) {
            BiliSubtitleLyricsPolicy.resolveEffectiveLyrics(
                musicLyrics = null,
                subtitleLyrics = adjustedSubtitleLyrics
            )
        } else {
            BiliSubtitleLyricsPolicy.resolveEffectiveLyricsWithAlignment(
                musicLyrics = lyricsState.lyricsDocument,
                subtitleLyrics = adjustedSubtitleLyrics
            )
        }
    }

    val engagementMatchesSubject = engagementState.subject?.aid == info.aid &&
        engagementState.subject?.bvid == info.bvid
    val activeEntry = displayQueue.entries.getOrNull(currentIndex)
    val activeQueueItem = queue.getOrNull(currentIndex)
    val isLoadedTrackMatchingQueue = activeEntry == null ||
        (activeEntry.bvid == info.bvid && (activeEntry.cid <= 0L || activeEntry.cid == info.cid))
    val effectiveSourceTitle = if (isLoadedTrackMatchingQueue) {
        displayTitle
    } else {
        activeQueueItem?.title?.takeIf { it.isNotBlank() } ?: displayTitle
    }
    val effectiveSourceArtist = if (isLoadedTrackMatchingQueue) {
        info.owner.name
    } else {
        activeQueueItem?.artist.orEmpty()
    }
    val effectiveSourceDescription = if (isLoadedTrackMatchingQueue) info.desc else ""
    Box(
        modifier = Modifier
            .fillMaxSize()
            .commentThreadNavigationBlur { if (showComments) commentSheetBlurProgress else 0f },
    ) {
        MusicPlayerContent(
        sourceState = MusicPlayerUiState(
            title = effectiveSourceTitle,
            artist = effectiveSourceArtist,
            description = effectiveSourceDescription,
            authorAvatarUrl = if (isLoadedTrackMatchingQueue) FormatUtils.fixImageUrl(info.owner.face) else "",
            ownerMid = if (isLoadedTrackMatchingQueue) info.owner.mid else 0L,
            coverUrl = coverUrl,
            isLoading = player == null || !isLoadedTrackMatchingQueue,
            isPlaying = playback.isPlaying && isLoadedTrackMatchingQueue,
            isBuffering = playback.isBuffering || !isLoadedTrackMatchingQueue,
            positionMs = if (isLoadedTrackMatchingQueue) playback.positionMs else 0L,
            durationMs = if (isLoadedTrackMatchingQueue) {
                playback.durationMs.takeIf { it > 0L } ?: metadataDurationMs
            } else {
                0L
            },
            lyrics = if (isLoadedTrackMatchingQueue) effectiveLyrics else null,
            lyricsError = if (!isLoadedTrackMatchingQueue || effectiveLyrics != null) null else lyricsState.lyricsError,
            lyricCandidates = if (isLoadedTrackMatchingQueue) {
                lyricsState.lyricCandidates.map {
                    MusicLyricCandidateUi(it.title, it.artist, it.source.name)
                }
            } else {
                emptyList()
            },
            isLyricsSearching = !isLoadedTrackMatchingQueue || (lyricsState.isLyricsSearching && effectiveLyrics == null),
            queue = queue,
            currentQueueIndex = currentIndex,
            playMode = playMode,
            shuffleEnabled = shuffleEnabled,
            playbackSpeed = playback.playbackSpeed,
            likeCount = if (!isLoadedTrackMatchingQueue) 0 else if (engagementMatchesSubject) engagementState.likeCount else info.stat.like,
            commentCount = if (!isLoadedTrackMatchingQueue) 0 else info.stat.reply,
            favoriteCount = if (!isLoadedTrackMatchingQueue) 0 else if (engagementMatchesSubject) engagementState.favoriteCount else info.stat.favorite,
            shareCount = if (!isLoadedTrackMatchingQueue) 0 else info.stat.share,
        ),
        // Video audio mode owns this player; the position clock stays inside content.
        playbackPositionSource = player,
        playbackPositionIdentity = "${info.bvid}:${info.cid}",
        customizeMoreMenu = true,
        onBack = onBack,
        onMinimize = onMinimizeToBar?.let { minimize ->
            {
                minimizeAudioModeToBottomBar(
                    context = context,
                    scope = historyScope,
                    miniPlayerManager = sleepTimerMiniManager,
                    info = info,
                    displayTitle = displayTitle,
                    durationMs = playback.durationMs.takeIf { it > 0L } ?: metadataDurationMs,
                    localAudioUri = successState.playUrl.takeIf { isLocalAudio },
                    localAlbum = currentLocalQueueItem?.localAlbum.orEmpty(),
                    onMinimize = minimize,
                )
            }
        },
        onPlayPause = { player?.handleAudioModePlayPause() },
        onSeek = { positionMs ->
            player?.seekTo(positionMs)
            player?.let(PlayerVolumeController::applyPreferredVolume)
        },
        onPrevious = { viewModel.playPreviousAudioModeTrack() },
        onNext = { viewModel.playNextAudioModeTrack() },
        onQueueMove = if (playlist.isNotEmpty() && !displayQueue.hasExpandedExternalSubItems) {
            PlaylistManager::moveQueueItem
        } else null,
        onQueueRemove = if (playlist.isNotEmpty()) {
            { displayIdx ->
                val targetEntry = displayQueue.entries.getOrNull(displayIdx)
                if (targetEntry != null && !targetEntry.isSubItem && targetEntry.playlistIndex >= 0 &&
                    targetEntry.playlistIndex != playlistIndex
                ) {
                    PlaylistManager.removeQueueItem(targetEntry.playlistIndex)
                }
            }
        } else null,
        onQueueBlacklist = if (playlist.isNotEmpty()) {
            { displayIdx ->
                val targetEntry = displayQueue.entries.getOrNull(displayIdx)
                val targetItem = targetEntry?.playlistIndex?.let { playlist.getOrNull(it) }
                if (targetEntry != null && targetItem != null && !targetEntry.isSubItem &&
                    !targetItem.isLocalAudio && targetEntry.playlistIndex != playlistIndex
                ) {
                    historyScope.launch {
                        val added = com.android.purebilibili.core.store.ListenVideoBlacklistStore.add(
                            context = context,
                            entry = com.android.purebilibili.core.store.ListenVideoBlacklistEntry(
                                bvid = targetItem.bvid,
                                title = targetItem.title,
                                coverUrl = targetItem.cover,
                                owner = targetItem.owner,
                            ),
                        )
                        PlaylistManager.removeQueuedItemsByBvid(targetItem.bvid)
                        val msgRes = if (added) R.string.listen_blacklist_added_toast else R.string.listen_blacklist_already_toast
                        viewModel.toast(context.getString(msgRes))
                    }
                }
            }
        } else null,
        onQueuePlayNext = if (playlist.isNotEmpty()) {
            { displayIdx ->
                val targetEntry = displayQueue.entries.getOrNull(displayIdx)
                if (targetEntry != null && !targetEntry.isSubItem && targetEntry.playlistIndex >= 0 &&
                    targetEntry.playlistIndex != playlistIndex
                ) {
                    PlaylistManager.playQueueItemNext(targetEntry.playlistIndex)
                }
            }
        } else null,
        onQueueClear = if (playlist.size > 1) PlaylistManager::clearUpcomingQueue else null,
        onImportToQueue = { importedItems ->
            PlaylistManager.setPlaylist(importedItems)
            importedItems.firstOrNull()?.let { first ->
                viewModel.loadVideo(
                    bvid = first.bvid,
                    cid = first.cid,
                    autoPlay = resolveAudioModePageSwitchAutoPlay()
                )
            }
        },
        onAddLocalTracksToQueue = { localItems, playNext ->
            // 确保当前正在播放的曲目位于队列中，再插入或追加本地曲目实现混播
            if (PlaylistManager.playlist.value.isEmpty() && info.bvid.isNotBlank()) {
                PlaylistManager.adoptCurrentPlayback(
                    PlaylistItem(
                        bvid = info.bvid,
                        cid = info.cid,
                        title = displayTitle,
                        cover = coverUrl,
                        owner = info.owner.name,
                        duration = (playback.durationMs.takeIf { it > 0L } ?: metadataDurationMs) / 1_000L,
                        localAudioUri = successState.playUrl.takeIf { isLocalAudio },
                    )
                )
            }
            var addedCount = 0
            if (playNext) {
                localItems.asReversed().forEach { item ->
                    if (PlaylistManager.enqueuePlayNext(item)) addedCount += 1
                }
            } else {
                localItems.forEach { item ->
                    if (PlaylistManager.enqueueToEnd(item)) addedCount += 1
                }
            }
            if (addedCount > 0) {
                viewModel.toast(context.getString(R.string.local_audio_batch_added_queue_fmt, addedCount))
            } else {
                viewModel.toast(context.getString(R.string.local_audio_already_in_queue))
            }
        },
        onPlayFromHistory = { historyBvid, historyCid ->
            viewModel.loadVideo(bvid = historyBvid, cid = historyCid, autoPlay = true)
        },
        onQueueItemSelected = { selectedIndex ->
            val selectedEntry = displayQueue.entries.getOrNull(selectedIndex)
            if (selectedEntry?.pageIndex != null) {
                if (selectedEntry.playlistIndex >= 0 && selectedEntry.playlistIndex != playlistIndex) {
                    PlaylistManager.playAt(selectedEntry.playlistIndex)
                }
                if (selectedEntry.cid == info.cid) {
                    if (player != null && !player.isPlaying) {
                        if (player.playbackState == Player.STATE_ENDED) player.seekTo(0L)
                        playPlayerFromUserAction(player)
                    }
                } else {
                    viewModel.switchPage(
                        pageIndex = selectedEntry.pageIndex,
                        autoPlay = resolveAudioModePageSwitchAutoPlay()
                    )
                }
            } else if (playlist.isNotEmpty()) {
                val index = selectedEntry?.playlistIndex?.takeIf { it >= 0 } ?: selectedIndex
                PlaylistManager.playAt(index)?.let { item ->
                    if (item.bvid == info.bvid && (item.cid == 0L || item.cid == info.cid)) {
                        if (player != null && !player.isPlaying) {
                            if (player.playbackState == Player.STATE_ENDED) player.seekTo(0L)
                            playPlayerFromUserAction(player)
                        }
                    } else {
                        viewModel.loadVideo(
                            bvid = item.bvid,
                            cid = item.cid,
                            autoPlay = resolveAudioModePageSwitchAutoPlay()
                        )
                    }
                }
            } else if (info.pages.size > 1) {
                info.pages.getOrNull(selectedIndex)?.let { page ->
                    viewModel.loadVideo(
                        bvid = info.bvid,
                        cid = page.cid,
                        autoPlay = resolveAudioModePageSwitchAutoPlay()
                    )
                }
            } else if (selectedIndex > 0) {
                successState.related.getOrNull(selectedIndex - 1)?.let { rel ->
                    viewModel.loadVideo(
                        bvid = rel.bvid,
                        cid = rel.cid,
                        autoPlay = resolveAudioModePageSwitchAutoPlay()
                    )
                }
            }
        },
        onPlayModeChange = PlaylistManager::setPlayMode,
        onShuffleEnabledChange = PlaylistManager::setShuffleEnabled,
        onLyricsOffsetChange = { deltaMs ->
            if (effectiveLyrics?.source == LyricSource.BILIBILI) {
                subtitleOffsetMs = (subtitleOffsetMs + deltaMs).coerceIn(-10_000L, 10_000L)
            } else {
                lyricsViewModel.adjustLyricsOffset(deltaMs)
            }
        },
        subtitleLanguageOptions = subtitleLanguageOptions,
        secondarySubtitleLanguageOptions = subtitleLanguageOptions.filter { it.first != successState.subtitlePrimaryTrackKey },
        selectedSecondarySubtitleTrackKey = secondaryTrack?.trackKey,
        onSecondarySubtitleTrackSelected = { trackKey ->
            videoSubtitlesEnabled = true
            subtitleLanguageManuallySelected = true
            audioSecondaryTrackKey = trackKey
            audioSecondaryRequestId += 1
        },
        secondarySubtitleError = selectedSecondaryCues.value?.exceptionOrNull()?.let { context.getString(R.string.w10v_secondary_subtitle_failed) },
        videoSubtitlesEnabled = videoSubtitlesEnabled,
        onVideoSubtitlesEnabledChange = { videoSubtitlesEnabled = it },
        selectedSubtitleTrackKey = successState.subtitlePrimaryTrackKey,
        onSubtitleTrackSelected = { trackKey ->
            videoSubtitlesEnabled = true
            subtitleLanguageManuallySelected = true
            viewModel.selectSubtitleTrack(trackKey)
        },
        onLyricsRetry = lyricsViewModel::retryLyrics,
        onLyricsSearch = lyricsViewModel::searchLyrics,
        onLyricsCandidateSelected = { index ->
            subtitleLanguageManuallySelected = false
            lyricsViewModel.selectLyricsCandidate(index)
        },
        onVideoModeClick = if (isLocalAudio) null else {
            {
                AudioNowPlayingSession.dismiss()
                onVideoModeClick(info.bvid, info.cid)
            }
        },
        onNearbyHandoffClick = if (isLocalAudio) null else nearbyHandoff
            ?.takeIf { com.android.purebilibili.feature.nearby.NEARBY_HANDOFF_ENABLED }
            ?.openDevices,
        onCollectionClick = if (isLocalAudio) null else when {
            info.pages.size > 1 -> ({ showPageSelector = true })
            info.ugc_season != null -> ({ showCollectionSheet = true })
            else -> null
        },
        onBlacklistCurrentClick = if (isLocalAudio || info.bvid.isBlank()) null else {
            {
                val currentBvid = info.bvid
                val entry = com.android.purebilibili.core.store.ListenVideoBlacklistEntry(
                    bvid = currentBvid,
                    title = displayTitle,
                    coverUrl = coverUrl,
                    owner = info.owner.name,
                )
                historyScope.launch {
                    val added = com.android.purebilibili.core.store.ListenVideoBlacklistStore.add(context, entry)
                    val nextItem = PlaylistManager.removeAllItemsByBvidAndAdvance(currentBvid)
                    if (nextItem != null && nextItem.bvid.trim() != currentBvid.trim()) {
                        viewModel.loadVideo(
                            bvid = nextItem.bvid,
                            cid = nextItem.cid,
                            autoPlay = resolveAudioModePageSwitchAutoPlay(),
                        )
                    } else {
                        player?.pause()
                    }
                    viewModel.toast(
                        context.getString(
                            if (added) R.string.listen_blacklist_added_toast else R.string.listen_blacklist_already_toast
                        )
                    )
                }
            }
        },
        onSleepTimerClick = { showSleepTimerDialog = true },
        sleepTimerValue = if (sleepAfterCurrent) stringResource(R.string.w10v_sleep_stop_after_track) else formatPlayerMenuTimerValue(sleepTimerMinutes),
        audioQualityValue = if (isLocalAudio) localBadgeLabel else audioQualityPresentation.currentLabel,
        audioQualityOptions = if (isLocalAudio) emptyList() else successState.availableAudioQualities,
        requestedAudioQuality = if (isLocalAudio) -1 else successState.requestedAudioQuality,
        selectedAudioQuality = if (isLocalAudio) -1 else successState.selectedAudioQuality,
        isHiResAudioSelected = !isLocalAudio && audioQualityPresentation.showHiResBadge,
        isDolbyAudioSelected = !isLocalAudio && audioQualityPresentation.showDolbyBadge,
        onAudioQualitySelected = if (isLocalAudio) null else viewModel::setAudioQuality,
        onPipClick = if (showPipButton) onEnterPip else null,
        onToggleOrientation = onToggleOrientation,
        orientationActionLabel = orientationActionLabel,
        isLiked = !isLocalAudio && isLoadedTrackMatchingQueue && engagementState.likeStatusKnown && engagementMatchesSubject && engagementState.isLiked,
        isLikeStatusKnown = !isLocalAudio && isLoadedTrackMatchingQueue && engagementState.likeStatusKnown && engagementMatchesSubject,
        onLikeClick = if (isLocalAudio) null else {
            {
                if (isLoadedTrackMatchingQueue && engagementState.likeStatusKnown && engagementMatchesSubject) {
                    engagementViewModel.toggleLike(
                        aid = info.aid,
                        bvid = info.bvid,
                        currentlyLiked = engagementState.isLiked
                    )
                }
            }
        },
        onCommentsClick = if (isLocalAudio) null else ({ showComments = true }),
        isFavorited = !isLocalAudio && isLoadedTrackMatchingQueue && engagementMatchesSubject && engagementState.isFavorited,
        onFavoriteClick = if (isLocalAudio) null else {
            {
                when (
                    resolveVideoFavoriteAction(
                        entryPoint = VideoFavoriteEntryPoint.AudioMode,
                        isLongPress = false,
                        quickSaveDefaultFolder = favoriteQuickSaveDefaultFolder,
                    )
                ) {
                    VideoFavoriteAction.ToggleFavorite -> {
                        if (isLoadedTrackMatchingQueue && engagementMatchesSubject) {
                            engagementViewModel.toggleFavorite()
                        }
                    }
                    VideoFavoriteAction.OpenFavoriteFolders -> {
                        if (isLoadedTrackMatchingQueue) {
                            viewModel.showFavoriteFolderDialog(
                                requestedAid = info.aid.takeIf { it > 0L },
                            )
                        }
                    }
                }
            }
        },
        isFollowing = !isLocalAudio && isLoadedTrackMatchingQueue && engagementMatchesSubject && engagementState.isFollowing,
        followStatusKnown = !isLocalAudio && isLoadedTrackMatchingQueue && engagementMatchesSubject && engagementState.followStatusKnown,
        onFollowClick = if (!isLocalAudio && isLoadedTrackMatchingQueue && info.owner.mid > 0L) {
            {
                if (engagementMatchesSubject) {
                    engagementViewModel.toggleFollow(
                        mid = info.owner.mid,
                        currentlyFollowing = engagementState.isFollowing,
                    )
                }
            }
        } else null,
        onAuthorClick = if (!isLocalAudio && isLoadedTrackMatchingQueue && info.owner.mid > 0L) {
            { onUserClick(info.owner.mid) }
        } else null,
        onDownloadClick = if (isLocalAudio) null else ({ viewModel.downloadAudio(context) }),
        onShareClick = if (isLocalAudio) null else ({ showShare = true }),
        onSpeedClick = { showSpeedMenu = true },
        onSpeedSelected = { speed -> viewModel.applyPlaybackSpeedFromUi(speed) },
        speedValue = player?.let { PlaybackSpeed.formatSpeedFull(currentSpeed) },
        isInPipMode = isInPipMode,
        liquidGlassEffectsEnabled = liquidGlassEffectsEnabled
    )
    }

    if (showPageSelector && info.pages.size > 1) {
        PlayerEpisodeMenu(
            pages = info.pages,
            cover = info.pic,
            currentPageIndex = info.pages.indexOfFirst { it.cid == info.cid }.coerceAtLeast(0),
            onDismiss = { showPageSelector = false },
            onPageSelect = { index ->
                info.pages.getOrNull(index)?.let { page ->
                    showPageSelector = false
                    viewModel.loadVideo(
                        bvid = info.bvid,
                        cid = page.cid,
                        autoPlay = resolveAudioModePageSwitchAutoPlay()
                    )
                }
            }
        )
    }

    info.ugc_season?.let { season ->
        if (showCollectionSheet) {
            val filteredSeason = remember(season, blockedListenBvids, info.bvid) {
                if (blockedListenBvids.isEmpty()) {
                    season
                } else {
                    val currentTrimmed = info.bvid.trim()
                    season.copy(
                        sections = season.sections.map { section ->
                            section.copy(
                                episodes = section.episodes.filter { episode ->
                                    val bvid = episode.bvid.trim()
                                    bvid == currentTrimmed || bvid !in blockedListenBvids
                                }
                            )
                        }.filter { it.episodes.isNotEmpty() }
                    )
                }
            }
            CollectionSheet(
                ugcSeason = filteredSeason,
                currentVideoInfo = info,
                currentBvid = info.bvid,
                currentCid = info.cid,
                onDismiss = { showCollectionSheet = false },
                onEpisodeClick = { episode, _ ->
                    showCollectionSheet = false
                    viewModel.loadVideo(
                        bvid = episode.bvid,
                        cid = episode.cid,
                        autoPlay = resolveAudioModeCollectionSwitchAutoPlay()
                    )
                }
            )
        }
    }

    VideoDetailFavoriteFolderOverlayAdapter(
        visible = showFavoriteFolderDialog,
        viewModel = viewModel,
    )

    LaunchedEffect(showComments, info.aid, info.owner.mid) {
        if (showComments) {
            commentViewModel.init(
                aid = info.aid,
                upMid = info.owner.mid,
                expectedReplyCount = info.stat.knownReplyCount
            )
        }
    }
    if (showComments) {
        androidx.compose.runtime.CompositionLocalProvider(
            com.android.purebilibili.feature.share.LocalReplyShareContext provides
                com.android.purebilibili.feature.share.videoReplyShareContext(
                    bvid = info.bvid,
                    title = displayTitle,
                    cover = info.pic,
                    page = info.pages.indexOfFirst { it.cid == info.cid }.coerceAtLeast(0) + 1,
                ),
        ) {
            VideoCommentSheetHost(
                mainSheetVisible = true,
                onDismiss = {
                    commentSheetBlurProgress = 0f
                    showComments = false
                },
                onMainSheetVisibilityProgressChange = { commentSheetBlurProgress = it },
                commentViewModel = commentViewModel,
                aid = info.aid,
                upMid = info.owner.mid,
                expectedReplyCount = info.stat.knownReplyCount,
                onUserClick = onUserClick,
                onOpenBilibiliLink = onOpenBilibiliLink,
                onTimestampClick = { timestampMs -> player?.seekTo(timestampMs) }
            )
        }
    }

    if (showSpeedMenu) {
        SpeedSelectionMenuDialog(
            currentSpeed = currentSpeed,
            onSpeedSelected = { speed ->
                viewModel.applyPlaybackSpeedFromUi(speed)
                showSpeedMenu = false
            },
            onDismiss = { showSpeedMenu = false }
        )
    }

    if (showShare) {
        VideoShareSheet(
            payload = buildVideoSharePayload(
                title = resolveAudioModeShareTitle(
                    videoTitle = info.title,
                    displayTitle = displayTitle,
                ),
                bvid = info.bvid,
                page = info.pages.indexOfFirst { it.cid == info.cid }.coerceAtLeast(0) + 1,
                positionMs = player?.currentPosition?.coerceAtLeast(0L) ?: 0L,
                authorId = info.owner.mid,
                coverUrl = coverUrl,
                upName = info.owner.name,
                playCountText = com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, 
                    info.stat.view.toLong()
                ),
            ),
            onDismiss = { showShare = false }
        )
    }

    if (showSleepTimerDialog) {
        AudioModeSleepTimerDialog(
            currentMinutes = sleepTimerMinutes,
            sleepAfterCurrent = sleepAfterCurrent,
            onSleepAfterCurrent = {
                viewModel.setSleepAfterCurrent(!sleepAfterCurrent)
                showSleepTimerDialog = false
            },
            onDismiss = { showSleepTimerDialog = false },
            onSelectPreset = { minutes ->
                viewModel.setSleepTimer(minutes)
                showSleepTimerDialog = false
            },
            onConfirmCustom = { minutes ->
                viewModel.setSleepTimer(minutes)
                showSleepTimerDialog = false
            }
        )
    }
}

@Composable
private fun rememberAudioPlaybackSnapshot(player: Player?): AudioPlaybackSnapshot {
    var snapshot by remember(player) { mutableStateOf(player.readAudioPlaybackSnapshot()) }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                snapshot = player.readAudioPlaybackSnapshot()
            }
        }
        player?.addListener(listener)
        onDispose { player?.removeListener(listener) }
    }

    return snapshot
}

private fun Player?.readAudioPlaybackSnapshot(): AudioPlaybackSnapshot {
    val player = this ?: return AudioPlaybackSnapshot()
    return AudioPlaybackSnapshot(
        isPlaying = player.isPlaying,
        isBuffering = player.playbackState == Player.STATE_BUFFERING,
        positionMs = player.currentPosition.coerceAtLeast(0L),
        durationMs = player.duration.coerceAtLeast(0L),
        playbackSpeed = player.playbackParameters.speed
    )
}

/** 进程级标记：冷启动自动续播只在每次进程生命周期内触发一次。 */
internal object AudioStartupAutoPlayGuard {
    var handled: Boolean = false
}
