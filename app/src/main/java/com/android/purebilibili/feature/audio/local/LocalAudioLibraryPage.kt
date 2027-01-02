package com.android.purebilibili.feature.audio.local

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.app.rememberStatusBarLazyGridState
import com.android.purebilibili.app.rememberStatusBarLazyListState
import com.android.purebilibili.core.store.ListenSectionLastPlayed
import com.android.purebilibili.core.store.LocalAudioFolder
import com.android.purebilibili.core.store.LocalAudioTrack
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.LocalBottomBarContentPadding
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppCircularProgressIndicator
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppLazyColumn
import com.android.purebilibili.core.ui.components.AppLazyVerticalGrid
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppSwitch
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.feature.audio.screen.ListenSectionLastPlayedCard
import com.android.purebilibili.feature.audio.screen.ListenVideoLayout
import com.android.purebilibili.feature.audio.screen.MusicPlayerIcons
import com.android.purebilibili.feature.audio.screen.resolveListenVideoBottomPaddingDp

@Composable
internal fun LocalAudioLibraryPage(
    state: LocalAudioUiState,
    filterQuery: String,
    layout: ListenVideoLayout,
    isCompactHeight: Boolean = false,
    lastPlayed: ListenSectionLastPlayed? = null,
    onResumeLastPlayed: (ListenSectionLastPlayed) -> Unit = {},
    onClearFilter: () -> Unit,
    onRequestScanDevice: () -> Unit,
    onPickFolder: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onCancelScan: () -> Unit,
    onSelectBrowseTab: (LocalAudioBrowseTab) -> Unit,
    onOpenManage: () -> Unit,
    onPlayTracks: (tracks: List<LocalAudioTrack>, startIndex: Int, shuffle: Boolean) -> Unit,
    onOpenGroup: (title: String, tracks: List<LocalAudioTrack>) -> Unit,
    onTrackActions: (LocalAudioTrack) -> Unit,
    modifier: Modifier = Modifier,
) {
    val filteredTracks = remember(state.tracks, filterQuery) {
        filterLocalAudioTracks(state.tracks, filterQuery)
    }
    val unknownAlbum = stringResource(R.string.local_audio_unknown_album)
    val unknownArtist = stringResource(R.string.local_audio_unknown_artist)
    val folders = remember(filteredTracks) { groupLocalAudioByFolder(filteredTracks) }
    val albums = remember(filteredTracks, unknownAlbum) { groupLocalAudioByAlbum(filteredTracks, unknownAlbum) }
    val artists = remember(filteredTracks, unknownArtist) { groupLocalAudioByArtist(filteredTracks, unknownArtist) }

    val showOnboarding = !state.settings.enabled && state.tracks.isEmpty() && !state.isScanning
    if (showOnboarding) {
        LocalAudioOnboardingCard(
            permissionDenied = state.permissionDenied,
            isCompactHeight = isCompactHeight,
            onRequestScanDevice = onRequestScanDevice,
            onPickFolder = onPickFolder,
            onOpenAppSettings = onOpenAppSettings,
            modifier = modifier,
        )
        return
    }

    // 将顶部扫描提示、上次在听、工具栏与子分类作为可滚动头部融入列表，
    // 向上滚动时自然收起，大幅提升手机端一屏可见歌曲数。
    val headerContent: @Composable (androidx.compose.ui.unit.Dp) -> Unit = { horizontalPadding ->
        Column(modifier = Modifier.fillMaxWidth()) {
            if (state.isScanning) {
                LocalAudioScanProgressBanner(
                    progress = state.scanProgress,
                    onCancel = onCancelScan,
                )
            }
            if (state.permissionDenied) {
                LocalAudioPermissionNoticeBanner(
                    onPickFolder = onPickFolder,
                    onOpenAppSettings = onOpenAppSettings,
                )
            }
            if (lastPlayed != null) {
                ListenSectionLastPlayedCard(
                    record = lastPlayed,
                    onClick = { onResumeLastPlayed(lastPlayed) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalPadding, vertical = 6.dp),
                )
            }
            LocalAudioToolbar(
                trackCount = state.tracks.size,
                hasTracks = filteredTracks.isNotEmpty(),
                isScanning = state.isScanning,
                horizontalPadding = horizontalPadding,
                onPlayAll = {
                    if (filteredTracks.isNotEmpty()) onPlayTracks(filteredTracks, 0, false)
                },
                onShuffleAll = {
                    if (filteredTracks.isNotEmpty()) onPlayTracks(filteredTracks, 0, true)
                },
                onOpenManage = onOpenManage,
            )
            LocalAudioSubTabStrip(
                selected = state.browseTab,
                onSelected = onSelectBrowseTab,
                horizontalPadding = horizontalPadding,
            )
        }
    }

    when {
        filteredTracks.isEmpty() && !state.isScanning -> {
            Column(modifier = modifier.fillMaxSize()) {
                headerContent(20.dp)
                LocalAudioEmptyState(
                    filterQuery = filterQuery,
                    onClearFilter = onClearFilter,
                    onPickFolder = onPickFolder,
                    onOpenManage = onOpenManage,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        state.browseTab == LocalAudioBrowseTab.ALL_SONGS -> {
            LocalAudioTrackList(
                tracks = filteredTracks,
                unknownArtist = unknownArtist,
                isCompactHeight = isCompactHeight,
                headerContent = { headerContent(20.dp) },
                onTrackClick = { index -> onPlayTracks(filteredTracks, index, false) },
                onTrackActions = onTrackActions,
                modifier = modifier.fillMaxSize(),
            )
        }

        state.browseTab == LocalAudioBrowseTab.FOLDERS -> {
            LocalAudioGroupCollection(
                items = folders,
                layout = layout,
                isCompactHeight = isCompactHeight,
                headerContent = headerContent,
                keySelector = LocalAudioFolderGroup::key,
                titleSelector = LocalAudioFolderGroup::name,
                subtitleSelector = { group ->
                    stringResource(R.string.w13_aud_playlist_count_fmt, group.tracks.size)
                },
                coverSelector = LocalAudioFolderGroup::coverModel,
                fallbackIcon = Icons.Filled.Folder,
                circularCover = false,
                onClick = { group -> onOpenGroup(group.name, group.tracks) },
                onQuickPlay = { group -> onPlayTracks(group.tracks, 0, false) },
                modifier = modifier.fillMaxSize(),
            )
        }

        state.browseTab == LocalAudioBrowseTab.ALBUMS -> {
            LocalAudioGroupCollection(
                items = albums,
                layout = layout,
                isCompactHeight = isCompactHeight,
                headerContent = headerContent,
                keySelector = LocalAudioAlbumGroup::key,
                titleSelector = LocalAudioAlbumGroup::title,
                subtitleSelector = { group ->
                    group.artist.ifBlank {
                        stringResource(R.string.w13_aud_album_count_fmt, group.tracks.size)
                    }
                },
                coverSelector = LocalAudioAlbumGroup::coverModel,
                fallbackIcon = Icons.Filled.Album,
                circularCover = false,
                onClick = { group -> onOpenGroup(group.title, group.tracks) },
                onQuickPlay = { group -> onPlayTracks(group.tracks, 0, false) },
                modifier = modifier.fillMaxSize(),
            )
        }

        else -> {
            LocalAudioGroupCollection(
                items = artists,
                layout = layout,
                isCompactHeight = isCompactHeight,
                headerContent = headerContent,
                keySelector = LocalAudioArtistGroup::key,
                titleSelector = LocalAudioArtistGroup::name,
                subtitleSelector = { group ->
                    stringResource(R.string.w13_aud_artist_count_fmt, group.tracks.size)
                },
                coverSelector = LocalAudioArtistGroup::coverModel,
                fallbackIcon = Icons.Filled.Person,
                circularCover = true,
                onClick = { group -> onOpenGroup(group.name, group.tracks) },
                onQuickPlay = { group -> onPlayTracks(group.tracks, 0, false) },
                modifier = modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun LocalAudioOnboardingCard(
    permissionDenied: Boolean,
    isCompactHeight: Boolean,
    onRequestScanDevice: () -> Unit,
    onPickFolder: () -> Unit,
    onOpenAppSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bottomClearance = resolveListenVideoBottomPaddingDp(
        bottomDockClearanceDp = LocalBottomBarContentPadding.current.value,
        isCompactHeight = isCompactHeight,
    ).dp
    Box(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
                start = 20.dp,
                end = 20.dp,
                top = if (isCompactHeight) 8.dp else 16.dp,
                bottom = bottomClearance,
            ),
        contentAlignment = Alignment.Center,
    ) {
        AppSurface(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth(),
            shape = AppShapes.borderedContainer(ContainerLevel.Card),
            color = AppSurfaceTokens.surface().copy(alpha = 0.72f),
            border = BorderStroke(1.dp, AppContentColors.primaryText().copy(alpha = 0.12f)),
        ) {
            Column(
                modifier = Modifier.padding(if (isCompactHeight) 16.dp else 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 8.dp else 12.dp),
            ) {
                if (!isCompactHeight) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        AppIcon(
                            imageVector = Icons.Filled.LibraryMusic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
                AppText(
                    text = stringResource(R.string.local_audio_onboarding_title),
                    style = if (isCompactHeight) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                AppText(
                    text = stringResource(R.string.local_audio_onboarding_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppContentColors.secondaryText(),
                )
                if (permissionDenied) {
                    AppText(
                        text = stringResource(R.string.local_audio_permission_denied),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.error(),
                    )
                }
                if (isCompactHeight) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AppButton(
                            onClick = onRequestScanDevice,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                        ) {
                            AppText(
                                text = stringResource(R.string.local_audio_scan_device_btn),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        AppOutlinedButton(
                            onClick = onPickFolder,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                        ) {
                            AppIcon(
                                imageVector = Icons.Outlined.FolderOpen,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            AppText(
                                text = stringResource(R.string.local_audio_pick_folder_btn),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.height(4.dp))
                    AppButton(
                        onClick = onRequestScanDevice,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                    ) {
                        AppText(stringResource(R.string.local_audio_scan_device_btn))
                    }
                    AppOutlinedButton(
                        onClick = onPickFolder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                    ) {
                        AppIcon(
                            imageVector = Icons.Outlined.FolderOpen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        AppText(stringResource(R.string.local_audio_pick_folder_btn))
                    }
                }
                AppText(
                    text = stringResource(R.string.local_audio_pick_folder_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = AppContentColors.secondaryText(),
                )
                if (permissionDenied) {
                    AppTextButton(onClick = onOpenAppSettings) {
                        AppText(stringResource(R.string.local_audio_open_settings))
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalAudioScanProgressBanner(
    progress: LocalAudioScanProgress,
    onCancel: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AppCircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        AppText(
            text = if (progress.currentFolder.isNotBlank()) {
                stringResource(R.string.local_audio_scanning_folder_fmt, progress.currentFolder, progress.matchedTracks)
            } else {
                stringResource(R.string.local_audio_scanning_fmt, progress.matchedTracks)
            },
            style = MaterialTheme.typography.bodySmall,
            color = AppContentColors.secondaryText(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        AppTextButton(onClick = onCancel) {
            AppText(stringResource(R.string.local_audio_scan_cancel))
        }
    }
}

@Composable
private fun LocalAudioPermissionNoticeBanner(
    onPickFolder: () -> Unit,
    onOpenAppSettings: () -> Unit,
) {
    AppSurface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        shape = AppShapes.container(ContainerLevel.Card),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AppText(
                text = stringResource(R.string.local_audio_permission_denied),
                style = MaterialTheme.typography.bodySmall,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppTextButton(onClick = onPickFolder) {
                    AppText(stringResource(R.string.local_audio_pick_folder_btn))
                }
                AppTextButton(onClick = onOpenAppSettings) {
                    AppText(stringResource(R.string.local_audio_open_settings))
                }
            }
        }
    }
}

@Composable
private fun LocalAudioToolbar(
    trackCount: Int,
    hasTracks: Boolean,
    isScanning: Boolean,
    horizontalPadding: androidx.compose.ui.unit.Dp = 20.dp,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onOpenManage: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AppText(
            text = stringResource(R.string.local_audio_summary_fmt, trackCount),
            style = MaterialTheme.typography.bodyMedium,
            color = AppContentColors.secondaryText(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (hasTracks) {
            AppSurface(
                onClick = onPlayAll,
                shape = AppShapes.container(ContainerLevel.Pill),
                color = AppContentColors.accent(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AppIcon(
                        imageVector = MusicPlayerIcons.Play,
                        contentDescription = null,
                        tint = AppContentColors.onAccent(),
                        modifier = Modifier.size(14.dp),
                    )
                    AppText(
                        text = stringResource(R.string.local_audio_play_all),
                        style = MaterialTheme.typography.labelMedium,
                        color = AppContentColors.onAccent(),
                    )
                }
            }
            AppIconButton(onClick = onShuffleAll, modifier = Modifier.size(40.dp)) {
                AppIcon(
                    imageVector = Icons.Outlined.Shuffle,
                    contentDescription = stringResource(R.string.local_audio_shuffle_all),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        AppIconButton(
            onClick = onOpenManage,
            enabled = !isScanning,
            modifier = Modifier.size(40.dp),
        ) {
            AppIcon(
                imageVector = Icons.Outlined.Tune,
                contentDescription = stringResource(R.string.local_audio_manage),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun LocalAudioSubTabStrip(
    selected: LocalAudioBrowseTab,
    onSelected: (LocalAudioBrowseTab) -> Unit,
    horizontalPadding: androidx.compose.ui.unit.Dp = 20.dp,
) {
    val tabs = listOf(
        LocalAudioBrowseTab.ALL_SONGS to R.string.local_audio_subtab_songs,
        LocalAudioBrowseTab.FOLDERS to R.string.local_audio_subtab_folders,
        LocalAudioBrowseTab.ALBUMS to R.string.local_audio_subtab_albums,
        LocalAudioBrowseTab.ARTISTS to R.string.local_audio_subtab_artists,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = horizontalPadding, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        tabs.forEach { (tab, labelRes) ->
            val isSelected = tab == selected
            AppSurface(
                onClick = { onSelected(tab) },
                shape = AppShapes.container(ContainerLevel.Pill),
                color = if (isSelected) {
                    AppContentColors.accent().copy(alpha = 0.16f)
                } else {
                    AppSurfaceTokens.surface().copy(alpha = 0.56f)
                },
                border = BorderStroke(
                    1.dp,
                    if (isSelected) AppContentColors.accent().copy(alpha = 0.5f)
                    else AppContentColors.primaryText().copy(alpha = 0.1f),
                ),
            ) {
                AppText(
                    text = stringResource(labelRes),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isSelected) AppContentColors.accent() else AppContentColors.secondaryText(),
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun LocalAudioTrackList(
    tracks: List<LocalAudioTrack>,
    unknownArtist: String,
    isCompactHeight: Boolean,
    headerContent: @Composable () -> Unit,
    onTrackClick: (Int) -> Unit,
    onTrackActions: (LocalAudioTrack) -> Unit,
    modifier: Modifier = Modifier,
) {
    val bottomClearance = resolveListenVideoBottomPaddingDp(
        bottomDockClearanceDp = LocalBottomBarContentPadding.current.value,
        isCompactHeight = isCompactHeight,
    ).dp
    AppLazyColumn(
        state = rememberStatusBarLazyListState(),
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(top = 0.dp, bottom = bottomClearance),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item(key = "local_audio_header", contentType = "local_audio_header") {
            headerContent()
        }
        itemsIndexed(
            items = tracks,
            key = { _, track -> track.id },
            contentType = { _, _ -> "local_audio_track_row" },
        ) { index, track ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 12.dp)
                    .clip(AppShapes.container(ContainerLevel.Card))
                    .clickable { onTrackClick(index) }
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LocalAudioCoverThumbnail(
                    coverModel = track.displayCoverModel,
                    sizeDp = 48,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    AppText(
                        text = track.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.SemiBold,
                    )
                    AppText(
                        text = formatLocalAudioSubtitle(
                            artist = track.artist,
                            album = track.album,
                            formatLabel = track.formatLabel,
                            durationMs = track.durationMs,
                            unknownArtistLabel = unknownArtist,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
                AppIconButton(
                    onClick = { onTrackActions(track) },
                    modifier = Modifier.size(44.dp),
                ) {
                    AppIcon(
                        imageVector = Icons.Outlined.MoreHoriz,
                        contentDescription = stringResource(R.string.local_audio_track_actions_cd),
                        tint = AppContentColors.secondaryText(),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun <T> LocalAudioGroupCollection(
    items: List<T>,
    layout: ListenVideoLayout,
    isCompactHeight: Boolean,
    headerContent: @Composable (androidx.compose.ui.unit.Dp) -> Unit,
    keySelector: (T) -> String,
    titleSelector: (T) -> String,
    subtitleSelector: @Composable (T) -> String,
    coverSelector: (T) -> String,
    fallbackIcon: ImageVector,
    circularCover: Boolean,
    onClick: (T) -> Unit,
    onQuickPlay: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val bottomClearance = resolveListenVideoBottomPaddingDp(
        bottomDockClearanceDp = LocalBottomBarContentPadding.current.value,
        isCompactHeight = isCompactHeight,
    ).dp
    if (layout == ListenVideoLayout.WIDE_GRID) {
        AppLazyVerticalGrid(
            state = rememberStatusBarLazyGridState(),
            columns = GridCells.Adaptive(220.dp),
            modifier = modifier,
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = bottomClearance),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(
                key = "local_group_header",
                span = { GridItemSpan(maxLineSpan) },
                contentType = "local_audio_header",
            ) {
                headerContent(0.dp)
            }
            items(items, key = keySelector, contentType = { "local_group_card" }) { item ->
                LocalAudioGroupCard(
                    title = titleSelector(item),
                    subtitle = subtitleSelector(item),
                    coverModel = coverSelector(item),
                    fallbackIcon = fallbackIcon,
                    circularCover = circularCover,
                    onClick = { onClick(item) },
                    onQuickPlay = { onQuickPlay(item) },
                )
            }
        }
    } else {
        AppLazyColumn(
            state = rememberStatusBarLazyListState(),
            modifier = modifier,
            contentPadding = PaddingValues(bottom = bottomClearance),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "local_group_header", contentType = "local_audio_header") {
                headerContent(20.dp)
            }
            items(items, key = keySelector, contentType = { "local_group_card" }) { item ->
                Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                    LocalAudioGroupCard(
                        title = titleSelector(item),
                        subtitle = subtitleSelector(item),
                        coverModel = coverSelector(item),
                        fallbackIcon = fallbackIcon,
                        circularCover = circularCover,
                        onClick = { onClick(item) },
                        onQuickPlay = { onQuickPlay(item) },
                    )
                }
            }
        }
    }
}

@Composable
private fun LocalAudioGroupCard(
    title: String,
    subtitle: String,
    coverModel: String,
    fallbackIcon: ImageVector,
    circularCover: Boolean,
    onClick: () -> Unit,
    onQuickPlay: () -> Unit,
) {
    var failed by remember(coverModel) { mutableStateOf(false) }
    AppSurface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 84.dp)
            .clickable(onClick = onClick),
        shape = AppShapes.borderedContainer(ContainerLevel.Card),
        color = AppSurfaceTokens.surface().copy(alpha = 0.62f),
        border = BorderStroke(1.dp, AppContentColors.primaryText().copy(alpha = 0.12f)),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(if (circularCover) CircleShape else AppShapes.container(ContainerLevel.Dialog))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                if (coverModel.isNotBlank() && !failed) {
                    PageAwareAsyncImage(
                        model = coverModel,
                        onError = { failed = true },
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    AppIcon(
                        imageVector = fallbackIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                AppText(
                    text = title,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                AppText(
                    text = subtitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
            }
            AppIconButton(onClick = onQuickPlay, modifier = Modifier.size(44.dp)) {
                AppIcon(
                    imageVector = MusicPlayerIcons.Play,
                    contentDescription = stringResource(R.string.w13_aud_play_title_fmt, title),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun LocalAudioEmptyState(
    filterQuery: String,
    onClearFilter: () -> Unit,
    onPickFolder: () -> Unit,
    onOpenManage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        AppIcon(
            imageVector = Icons.Filled.LibraryMusic,
            contentDescription = null,
            tint = AppContentColors.accent(),
            modifier = Modifier.size(44.dp),
        )
        Spacer(Modifier.height(12.dp))
        AppText(
            text = if (filterQuery.isNotBlank()) {
                stringResource(R.string.local_audio_no_match_fmt, filterQuery.trim())
            } else {
                stringResource(R.string.local_audio_empty_after_scan)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = AppContentColors.secondaryText(),
        )
        Spacer(Modifier.height(14.dp))
        if (filterQuery.isNotBlank()) {
            AppButton(onClick = onClearFilter, modifier = Modifier.height(48.dp)) {
                AppText(stringResource(R.string.w13_clear_filter))
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppButton(onClick = onPickFolder, modifier = Modifier.height(48.dp)) {
                    AppText(stringResource(R.string.local_audio_pick_folder_btn))
                }
                AppOutlinedButton(onClick = onOpenManage, modifier = Modifier.height(48.dp)) {
                    AppText(stringResource(R.string.local_audio_manage))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LocalAudioManageSheet(
    state: LocalAudioUiState,
    onDismiss: () -> Unit,
    onScanDevice: () -> Unit,
    onRescanAll: () -> Unit,
    onAddSafFolder: () -> Unit,
    onRemoveSafFolder: (LocalAudioFolder) -> Unit,
    onMinDurationChange: (Int) -> Unit,
    onSkipSystemSoundsChange: (Boolean) -> Unit,
    onRestoreHiddenTracks: () -> Unit = {},
    onClearAll: () -> Unit,
) {
    var showClearConfirm by remember { mutableStateOf(false) }
    val durationPresets = listOf(0, 15, 30, 60)

    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = AppSurfaceTokens.surface().copy(alpha = 0.98f),
        useWindowPredictiveBack = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppText(
                    text = stringResource(R.string.local_audio_manage_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                AppIconButton(onClick = onDismiss) {
                    AppIcon(
                        imageVector = MusicPlayerIcons.Close,
                        contentDescription = stringResource(R.string.w13_close),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppButton(
                    onClick = {
                        onDismiss()
                        if (state.settings.mediaStoreEnabled || state.folders.isNotEmpty()) {
                            onRescanAll()
                        } else {
                            onScanDevice()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    AppText(
                        stringResource(
                            if (state.settings.mediaStoreEnabled || state.folders.isNotEmpty()) R.string.local_audio_rescan
                            else R.string.local_audio_scan_device_btn
                        )
                    )
                }
                AppOutlinedButton(
                    onClick = {
                        onDismiss()
                        onAddSafFolder()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    AppText(stringResource(R.string.local_audio_add_folder))
                }
            }

            if (!state.settings.mediaStoreEnabled) {
                AppOutlinedButton(
                    onClick = {
                        onDismiss()
                        onScanDevice()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    AppText(stringResource(R.string.local_audio_scan_device_btn))
                }
            }

            if (state.folders.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppText(
                        text = stringResource(R.string.local_audio_added_folders),
                        style = MaterialTheme.typography.labelLarge,
                        color = AppContentColors.secondaryText(),
                    )
                    state.folders.forEach { folder ->
                        AppSurface(
                            shape = AppShapes.container(ContainerLevel.Card),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AppIcon(
                                    imageVector = Icons.Filled.Folder,
                                    contentDescription = null,
                                    tint = AppContentColors.accent(),
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    AppText(
                                        text = folder.displayName,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    AppText(
                                        text = stringResource(R.string.w13_aud_playlist_count_fmt, folder.trackCount),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AppContentColors.secondaryText(),
                                    )
                                }
                                AppIconButton(onClick = { onRemoveSafFolder(folder) }) {
                                    AppIcon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = stringResource(R.string.local_audio_remove_folder),
                                        tint = AppContentColors.error(),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppText(
                    text = stringResource(R.string.local_audio_filter_short_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = AppContentColors.secondaryText(),
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    durationPresets.forEach { seconds ->
                        val selected = state.settings.minDurationSec == seconds
                        AppSurface(
                            onClick = { onMinDurationChange(seconds) },
                            shape = AppShapes.container(ContainerLevel.Pill),
                            color = if (selected) AppContentColors.accent() else MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            AppText(
                                text = if (seconds == 0) {
                                    stringResource(R.string.local_audio_filter_short_off)
                                } else {
                                    stringResource(R.string.local_audio_filter_short_sec_fmt, seconds)
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) AppContentColors.onAccent() else AppContentColors.secondaryText(),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSkipSystemSoundsChange(!state.settings.skipSystemSounds) }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppText(
                    text = stringResource(R.string.local_audio_skip_system_sounds),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                AppSwitch(
                    checked = state.settings.skipSystemSounds,
                    onCheckedChange = onSkipSystemSoundsChange,
                )
            }

            AppText(
                text = stringResource(R.string.local_audio_privacy_note),
                style = MaterialTheme.typography.labelSmall,
                color = AppContentColors.secondaryText(),
            )

            if (state.settings.hiddenTrackIds.isNotEmpty()) {
                AppOutlinedButton(
                    onClick = {
                        onDismiss()
                        onRestoreHiddenTracks()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                ) {
                    AppText(stringResource(R.string.w20_local_restore_hidden_fmt, state.settings.hiddenTrackIds.size))
                }
            }

            if (state.tracks.isNotEmpty() || state.folders.isNotEmpty() || state.settings.enabled) {
                AppTextButton(
                    onClick = { showClearConfirm = true },
                    modifier = Modifier.align(Alignment.End),
                ) {
                    AppText(
                        text = stringResource(R.string.local_audio_clear_all),
                        color = AppContentColors.error(),
                    )
                }
            }
        }
    }

    if (showClearConfirm) {
        AppAlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { AppText(stringResource(R.string.local_audio_clear_confirm_title)) },
            text = { AppText(stringResource(R.string.local_audio_clear_confirm_msg)) },
            confirmButton = {
                AppDialogAction(
                    tone = com.android.purebilibili.core.ui.AppDialogActionTone.DESTRUCTIVE,
                    onClick = {
                        showClearConfirm = false
                        onClearAll()
                        onDismiss()
                    },
                ) {
                    AppText(stringResource(R.string.local_audio_clear_all))
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { showClearConfirm = false }) {
                    AppText(stringResource(R.string.w10v_cancel))
                }
            },
        )
    }
}
