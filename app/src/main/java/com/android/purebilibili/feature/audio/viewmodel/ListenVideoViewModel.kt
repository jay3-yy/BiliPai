package com.android.purebilibili.feature.audio.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.purebilibili.core.coroutines.AccountScopedRequests
import com.android.purebilibili.core.store.ListenVideoBlacklistStore
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.data.model.response.FavFolder
import com.android.purebilibili.data.model.response.FavoriteData
import com.android.purebilibili.feature.audio.library.BilibiliListenVideoLibraryDataSource
import com.android.purebilibili.feature.audio.library.ListenVideoAlbum
import com.android.purebilibili.feature.audio.library.ListenVideoArtist
import com.android.purebilibili.feature.audio.library.ListenVideoLibraryDataSource
import com.android.purebilibili.feature.audio.library.ListenVideoLibraryLoader
import com.android.purebilibili.feature.audio.library.ListenVideoPlaylist
import com.android.purebilibili.feature.audio.library.ListenVideoSection
import com.android.purebilibili.feature.audio.library.ListenVideoTrack
import com.android.purebilibili.feature.audio.library.filterBlacklistedListenTracks
import com.android.purebilibili.feature.audio.library.listenVideoIndexKey
import com.android.purebilibili.feature.audio.library.mapListenVideoAlbums
import com.android.purebilibili.feature.audio.library.mapListenVideoArtists
import com.android.purebilibili.feature.audio.library.mapListenVideoPlaylists
import com.android.purebilibili.feature.audio.library.toListenVideoTrackOrNull
import com.android.purebilibili.feature.list.isFavoriteRiskControlError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

@androidx.compose.runtime.Immutable
internal data class ListenVideoUiState(
    val generation: Long = 0L,
    val isLoggedIn: Boolean = true,
    val isLoading: Boolean = false,
    val isIndexing: Boolean = false,
    val indexedFolderCount: Int = 0,
    val totalFolderCount: Int = 0,
    val section: ListenVideoSection = ListenVideoSection.PLAYLISTS,
    val playlists: List<ListenVideoPlaylist> = emptyList(),
    val albums: List<ListenVideoAlbum> = emptyList(),
    val artists: List<ListenVideoArtist> = emptyList(),
    val selectedTitle: String = "",
    val selectedTracks: List<ListenVideoTrack> = emptyList(),
    val selectedBlacklistedCount: Int = 0,
    val isDetailLoading: Boolean = false,
    val detailError: String? = null,
    val failedFolderIds: Set<Long> = emptySet(),
    val error: String? = null
)

internal class ListenVideoViewModel(
    private val dataSource: ListenVideoLibraryDataSource = BilibiliListenVideoLibraryDataSource(),
    private val currentMid: () -> Long = { TokenManager.midCache ?: 0L },
    private val blockedBvidsFlow: StateFlow<Set<String>> = ListenVideoBlacklistStore.blockedBvidsFlow,
) : ViewModel() {
    private var loader = ListenVideoLibraryLoader(dataSource)
    private val _uiState = MutableStateFlow(ListenVideoUiState())
    val uiState = _uiState.asStateFlow()

    private var refreshJob: Job? = null
    private var previewJob: Job? = null
    private var albumPreviewJob: Job? = null
    private var backgroundPaused = false
    private var pagePaused = false
    private var loadedMid = 0L
    private var isFoldersLoading = false
    private var indexJob: Job? = null
    private var detailJob: Job? = null
    private var ownedFolders: List<FavFolder> = emptyList()
    private var collectedFolders: List<FavFolder> = emptyList()
    private val requestedAlbumCovers = linkedMapOf<Long, String>()
    private val attemptedAlbumUrls = mutableMapOf<Long, String>()
    private var albumPreviewsBlocked = false
    private val albumPreviewCovers = mutableMapOf<Long, String>()
    private var indexedResources: List<FavoriteData> = emptyList()
    private val indexedFolderIds = linkedSetOf<Long>()
    private var indexCompleted = false
    private var rawSelectedTracks: List<ListenVideoTrack> = emptyList()
    private var lastDetailTitle = ""
    private var lastDetailAlbumSeasonId: Long? = null
    private var lastDetailRequest: (suspend () -> Result<List<FavoriteData>>)? = null
    private val accountRequests = AccountScopedRequests(viewModelScope)
    private var isPageActive = false
    private var hasUserSelectedSection = false
    private var needsAccountReload = false
    private var backgroundTrimJob: Job? = null

    private val backgroundMemoryTrimListener =
        object : com.android.purebilibili.core.lifecycle.BackgroundManager.BackgroundStateListener {
            override fun onEnterBackground() {
                backgroundTrimJob?.cancel()
                backgroundTrimJob = viewModelScope.launch {
                    delay(com.android.purebilibili.core.lifecycle.DEEP_BACKGROUND_TRIM_DELAY_MS)
                    if (!com.android.purebilibili.core.lifecycle.BackgroundManager.isInBackground) return@launch
                    loader.clearPageCaches()
                }
            }

            override fun onEnterForeground() {
                backgroundTrimJob?.cancel()
                backgroundTrimJob = null
            }
        }

    init {
        com.android.purebilibili.core.lifecycle.BackgroundManager.addListener(backgroundMemoryTrimListener)
        accountRequests.observe {
            refresh(load = isPageActive)
        }
        viewModelScope.launch {
            blockedBvidsFlow.collect { blocked ->
                applyBlacklistFilter(blocked)
            }
        }
    }

    private suspend fun applyBlacklistFilter(blocked: Set<String>) {
        val rawTracksSnapshot = rawSelectedTracks
        val resourcesSnapshot = indexedResources
        val (visibleTracks, hiddenCount, updatedArtists) = withContext(Dispatchers.Default) {
            val visible = filterBlacklistedListenTracks(rawTracksSnapshot, blocked)
            val hidden = (rawTracksSnapshot.size - visible.size).coerceAtLeast(0)
            val artists = if (resourcesSnapshot.isEmpty()) {
                emptyList()
            } else {
                mapListenVideoArtists(resourcesSnapshot, blocked)
            }
            Triple(visible, hidden, artists)
        }
        _uiState.update { state ->
            state.copy(
                artists = updatedArtists,
                selectedTracks = if (state.selectedTitle.isNotBlank()) visibleTracks else state.selectedTracks,
                selectedBlacklistedCount = if (state.selectedTitle.isNotBlank()) hiddenCount else 0,
            )
        }
    }

    override fun onCleared() {
        com.android.purebilibili.core.lifecycle.BackgroundManager.removeListener(backgroundMemoryTrimListener)
        backgroundTrimJob?.cancel()
        super.onCleared()
    }

    fun refresh() = refresh(load = true)

    private fun refresh(load: Boolean) {
        needsAccountReload = !load
        refreshJob?.cancel()
        previewJob?.cancel()
        albumPreviewJob?.cancel()
        indexJob?.cancel()
        detailJob?.cancel()
        backgroundPaused = false
        pagePaused = !load
        loader = ListenVideoLibraryLoader(dataSource)
        ownedFolders = emptyList()
        collectedFolders = emptyList()
        requestedAlbumCovers.clear()
        attemptedAlbumUrls.clear()
        albumPreviewsBlocked = false
        albumPreviewCovers.clear()
        indexedResources = emptyList()
        indexedFolderIds.clear()
        indexCompleted = false
        rawSelectedTracks = emptyList()
        lastDetailTitle = ""
        lastDetailAlbumSeasonId = null
        lastDetailRequest = null
        val generation = _uiState.value.generation + 1L
        val mid = currentMid()
        loadedMid = mid
        isFoldersLoading = mid > 0L
        if (mid <= 0L) {
            ownedFolders = emptyList()
            collectedFolders = emptyList()
            indexedResources = emptyList()
            indexCompleted = false
            lastDetailTitle = ""
            lastDetailRequest = null
            _uiState.value = ListenVideoUiState(
                generation = generation,
                isLoggedIn = false
            )
            return
        }

        _uiState.value = ListenVideoUiState(
            generation = generation,
            section = _uiState.value.section,
            isLoggedIn = true,
            isLoading = true
        )
        if (!load) {
            isFoldersLoading = false
            _uiState.update { it.copy(isLoading = false) }
            return
        }
        val identity = accountRequests.identity
        refreshJob = accountRequests.launch {
            try {
                val (folders, collectedResult) = coroutineScope {
                    val ownedDeferred = async { dataSource.ownedFolders(mid) }
                    val collectedDeferred = async { loader.loadCollectedFolders(mid) }
                    val foldersResult = ownedDeferred.await()
                    if (!accountRequests.isCurrent(identity) || _uiState.value.generation != generation) {
                        collectedDeferred.cancel()
                        return@coroutineScope null
                    }
                    val loadedOwned = foldersResult.getOrElse { error ->
                        collectedDeferred.cancel()
                        isFoldersLoading = false
                        _uiState.update {
                            it.copy(isLoading = false, error = error.userMessage(localizedString(R.string.w13_aud_load_folder_failed, "收藏夹加载失败")))
                        }
                        return@coroutineScope null
                    }
                    ownedFolders = loadedOwned
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            playlists = mapListenVideoPlaylists(loadedOwned),
                            totalFolderCount = loadedOwned.size,
                        )
                    }
                    loadedOwned to collectedDeferred.await()
                } ?: return@launch
                if (!accountRequests.isCurrent(identity) || _uiState.value.generation != generation) return@launch
                ownedFolders = folders
                collectedFolders = collectedResult.getOrDefault(emptyList())
                isFoldersLoading = false
                indexedResources = emptyList()
                indexedFolderIds.clear()
                indexCompleted = false
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        playlists = mapListenVideoPlaylists(ownedFolders),
                        albums = mapListenVideoAlbums(collectedFolders, emptyList()),
                        artists = emptyList(),
                        totalFolderCount = ownedFolders.size,
                        error = collectedResult.exceptionOrNull()?.userMessage(localizedString(R.string.w13_aud_partial_collection_failed, "部分合集加载失败"))
                    )
                }
                if (sectionRequiresBiliIndex(_uiState.value.section)) indexLibrary()
                if (_uiState.value.section == ListenVideoSection.ALBUMS) loadAlbumPreviewCoversIfNeeded()
                if (!backgroundPaused) {
                    previewJob = accountRequests.launch {
                        val previewCovers = loader.loadPlaylistPreviewCovers(ownedFolders)
                        if (!accountRequests.isCurrent(identity) || _uiState.value.generation != generation) return@launch
                        if (previewCovers.isNotEmpty()) {
                            _uiState.update { state ->
                                state.copy(
                                    playlists = state.playlists.map { playlist ->
                                        previewCovers[playlist.mediaId]?.let { cover ->
                                            playlist.copy(coverUrl = cover)
                                        } ?: playlist
                                    }
                                )
                            }
                        }
                    }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                if (accountRequests.isCurrent(identity) && _uiState.value.generation == generation) {
                    isFoldersLoading = false
                    _uiState.update { it.copy(isLoading = false, error = error.userMessage(localizedString(R.string.w13_aud_load_folder_failed, "收藏夹加载失败"))) }
                }
            }
        }
    }

    fun pauseBackgroundLoading() {
        isPageActive = false
        pagePaused = true
        pauseIndexing()
    }

    private fun pauseIndexing() {
        backgroundPaused = true
        previewJob?.cancel()
        albumPreviewJob?.cancel()
        indexJob?.cancel()
        _uiState.update { it.copy(isIndexing = false) }
    }

    fun resumeBackgroundLoading() {
        isPageActive = true
        pagePaused = false
        backgroundPaused = false
        if (needsAccountReload || !accountRequests.isCurrent() ||
            _uiState.value.generation == 0L || loadedMid != currentMid()
        ) {
            refresh()
        } else {
            if (sectionRequiresBiliIndex(_uiState.value.section) && !indexCompleted) {
                indexLibrary()
            }
            if (_uiState.value.section == ListenVideoSection.ALBUMS) {
                loadAlbumPreviewCoversIfNeeded()
            }
        }
    }

    fun selectSection(section: ListenVideoSection) {
        hasUserSelectedSection = true
        updateSection(section)
    }

    fun syncConfiguredSection(
        defaultSection: ListenVideoSection,
        visibleSections: List<ListenVideoSection>,
    ) {
        val current = _uiState.value.section
        val target = when {
            current !in visibleSections -> defaultSection
            !hasUserSelectedSection -> defaultSection
            else -> current
        }
        if (target != current) {
            updateSection(target)
        }
    }

    private fun updateSection(section: ListenVideoSection) {
        _uiState.update { it.copy(section = section) }
        if (sectionRequiresBiliIndex(section) && !indexCompleted) {
            indexLibrary()
        }
        if (section == ListenVideoSection.ALBUMS) {
            loadAlbumPreviewCoversIfNeeded()
        } else {
            albumPreviewJob?.cancel()
        }
    }

    private fun sectionRequiresBiliIndex(section: ListenVideoSection): Boolean =
        section == ListenVideoSection.ALBUMS || section == ListenVideoSection.ARTISTS

    fun setAlbumCoverNeeded(seasonId: Long, failedUrl: String, needed: Boolean) {
        if (!needed) {
            requestedAlbumCovers.remove(seasonId)
            return
        }
        requestedAlbumCovers[seasonId] = failedUrl
        loadAlbumPreviewCoversIfNeeded()
    }

    private fun loadAlbumPreviewCoversIfNeeded() {
        if (backgroundPaused || isFoldersLoading || albumPreviewJob?.isActive == true ||
            albumPreviewsBlocked || _uiState.value.section != ListenVideoSection.ALBUMS ||
            requestedAlbumCovers.isEmpty()
        ) return
        val generation = _uiState.value.generation
        val identity = accountRequests.identity
        albumPreviewJob = accountRequests.launch {
            while (requestedAlbumCovers.isNotEmpty()) {
                val (id, failedUrl) = requestedAlbumCovers.entries.first()
                if (id in attemptedAlbumUrls || _uiState.value.albums.none { it.seasonId == id && it.coverUrl == failedUrl }) {
                    requestedAlbumCovers.remove(id)
                    continue
                }
                val result = loader.loadAlbumPreviewCover(id, failedUrl)
                if (!accountRequests.isCurrent(identity) || _uiState.value.generation != generation) return@launch
                if (result.exceptionOrNull()?.let { isFavoriteRiskControlError(it) } == true) {
                    albumPreviewsBlocked = true
                    return@launch
                }
                if (requestedAlbumCovers[id] == failedUrl) requestedAlbumCovers.remove(id)
                if (_uiState.value.albums.none { it.seasonId == id && it.coverUrl == failedUrl }) continue
                attemptedAlbumUrls[id] = failedUrl
                val cover = result.getOrNull() ?: continue
                albumPreviewCovers[id] = cover
                _uiState.update { it.copy(albums = withPreviewCovers(it.albums)) }
            }
        }
    }

    // 索引计算期间可能刚收到封面，发布时合并当前代次的结果。
    private fun withPreviewCovers(albums: List<ListenVideoAlbum>): List<ListenVideoAlbum> =
        albums.map { album ->
            val cover = albumPreviewCovers[album.seasonId]
            val missing = album.coverUrl.isBlank() || album.coverUrl == attemptedAlbumUrls[album.seasonId]
            if (missing && cover != null) album.copy(coverUrl = cover) else album
        }

    fun openPlaylist(playlist: ListenVideoPlaylist) {
        // Playlist covers are best-effort. Stop their background requests before loading
        // the user-selected folder so the favorite endpoint does not trip HTTP 412.
        pauseIndexing()
        loadDetail(playlist.title) { loader.loadFolder(playlist.mediaId) }
    }

    fun openAlbum(album: ListenVideoAlbum) {
        loadDetail(album.title, albumSeasonId = album.seasonId) { loader.loadAlbum(album.seasonId) }
    }

    fun openArtist(artist: ListenVideoArtist) {
        detailJob?.cancel()
        val rawTracks = if (indexedResources.isNotEmpty()) {
            indexedResources
                .mapNotNull { it.toListenVideoTrackOrNull() }
                .filter { it.artistId == artist.mid }
                .distinctBy { it.bvid }
                .ifEmpty { artist.tracks }
        } else {
            artist.tracks
        }
        rawSelectedTracks = rawTracks
        val blocked = blockedBvidsFlow.value
        val visibleTracks = filterBlacklistedListenTracks(rawTracks, blocked)
        _uiState.update {
            it.copy(
                selectedTitle = artist.name,
                selectedTracks = visibleTracks,
                selectedBlacklistedCount = (rawTracks.size - visibleTracks.size).coerceAtLeast(0),
                isDetailLoading = false,
                detailError = null
            )
        }
    }

    fun closeDetail() {
        detailJob?.cancel()
        rawSelectedTracks = emptyList()
        _uiState.update {
            it.copy(
                selectedTitle = "",
                selectedTracks = emptyList(),
                selectedBlacklistedCount = 0,
                isDetailLoading = false,
                detailError = null
            )
        }
        if (!pagePaused) {
            backgroundPaused = false
            if (sectionRequiresBiliIndex(_uiState.value.section) && !indexCompleted) {
                indexLibrary()
            }
        }
    }

    fun retryDetail() {
        val request = lastDetailRequest ?: return
        loadDetail(lastDetailTitle, lastDetailAlbumSeasonId, request)
    }

    fun retryFailedIndex() {
        if (_uiState.value.failedFolderIds.isEmpty()) return
        indexLibrary(onlyFailed = true)
    }

    private fun indexLibrary(onlyFailed: Boolean = false) {
        if (backgroundPaused || isFoldersLoading || indexJob?.isActive == true || _uiState.value.isLoading) return
        val generation = _uiState.value.generation
        val identity = accountRequests.identity
        val validOwnedFolders = ownedFolders.filter { it.id > 0L }
        val targets = if (onlyFailed) {
            validOwnedFolders.filter { it.id in _uiState.value.failedFolderIds }
        } else {
            validOwnedFolders.filter { it.id !in indexedFolderIds }
        }
        if (targets.isEmpty()) {
            indexCompleted = true
            return
        }
        val baseCompletedCount = if (onlyFailed) 0 else indexedFolderIds.size
        val progressTotalCount = if (onlyFailed) targets.size else validOwnedFolders.size
        _uiState.update {
            it.copy(
                isIndexing = true,
                indexedFolderCount = baseCompletedCount,
                totalFolderCount = progressTotalCount
            )
        }
        indexJob = accountRequests.launch {
            val previousResources = indexedResources
            val result = loader.indexFolders(
                folders = targets,
                onFolderIndexed = { completed, total ->
                    if (accountRequests.isCurrent(identity) && _uiState.value.generation == generation) {
                        val resolvedCompleted = if (onlyFailed) completed else (baseCompletedCount + completed).coerceAtMost(progressTotalCount)
                        val resolvedTotal = if (onlyFailed) total else progressTotalCount
                        _uiState.update {
                            it.copy(indexedFolderCount = resolvedCompleted, totalFolderCount = resolvedTotal)
                        }
                    }
                },
                onResourcesIndexed = { resources ->
                    val blocked = blockedBvidsFlow.value
                    val snapshot = withContext(Dispatchers.Default) {
                        val allResources = (previousResources + resources).distinctBy(FavoriteData::listenVideoIndexKey)
                        Triple(
                            allResources,
                            mapListenVideoArtists(allResources, blocked),
                            mapListenVideoAlbums(collectedFolders, allResources)
                        )
                    }
                    if (accountRequests.isCurrent(identity) && _uiState.value.generation == generation) {
                        indexedResources = snapshot.first
                        _uiState.update { it.copy(artists = snapshot.second, albums = withPreviewCovers(snapshot.third)) }
                    }
                },
            )
            if (!accountRequests.isCurrent(identity) || _uiState.value.generation != generation) return@launch
            val blocked = blockedBvidsFlow.value
            val snapshot = withContext(Dispatchers.Default) {
                val resources = (indexedResources + result.resources).distinctBy(FavoriteData::listenVideoIndexKey)
                Triple(
                    resources,
                    mapListenVideoAlbums(collectedFolders, resources),
                    mapListenVideoArtists(resources, blocked)
                )
            }
            if (!accountRequests.isCurrent(identity) || _uiState.value.generation != generation) return@launch
            indexedResources = snapshot.first
            targets.forEach { folder ->
                if (folder.id !in result.failedFolderIds) {
                    indexedFolderIds += folder.id
                }
            }
            val remainingFailedIds = if (onlyFailed) {
                result.failedFolderIds
            } else {
                (_uiState.value.failedFolderIds - indexedFolderIds) + result.failedFolderIds
            }
            indexCompleted = remainingFailedIds.isEmpty() && validOwnedFolders.all { it.id in indexedFolderIds }
            _uiState.update {
                it.copy(
                    isIndexing = false,
                    albums = withPreviewCovers(snapshot.second),
                    artists = snapshot.third,
                    failedFolderIds = remainingFailedIds,
                    error = remainingFailedIds.takeIf(Set<Long>::isNotEmpty)?.let {
                        if (result.haltedByRiskControl) {
                            localizedString(R.string.w13_aud_fav_risk_paused_fmt, "已触发收藏夹风控，整理已暂停；${it.size} 个收藏夹可稍后重试", it.size)
                        } else {
                            localizedString(R.string.w13_aud_folders_unindexed_fmt, "${it.size} 个收藏夹暂时无法索引", it.size)
                        }
                    }
                )
            }
            if (_uiState.value.section == ListenVideoSection.ALBUMS) {
                loadAlbumPreviewCoversIfNeeded()
            }
        }
    }

    private fun loadDetail(
        title: String,
        albumSeasonId: Long? = null,
        request: suspend () -> Result<List<FavoriteData>>
    ) {
        lastDetailTitle = title
        lastDetailAlbumSeasonId = albumSeasonId
        lastDetailRequest = request
        detailJob?.cancel()
        rawSelectedTracks = emptyList()
        val generation = _uiState.value.generation
        val identity = accountRequests.identity
        _uiState.update {
            it.copy(
                selectedTitle = title,
                selectedTracks = emptyList(),
                selectedBlacklistedCount = 0,
                isDetailLoading = true,
                detailError = null
            )
        }
        detailJob = accountRequests.launch {
            val result = request()
            if (!accountRequests.isCurrent(identity) || _uiState.value.generation != generation) return@launch
            val resources = result.getOrNull().orEmpty()
            if (albumSeasonId != null && albumSeasonId > 0L && albumPreviewCovers[albumSeasonId].isNullOrBlank()) {
                val resolvedCover = resources.asSequence()
                    .map { it.cover.trim() }
                    .firstOrNull(String::isNotEmpty)
                if (!resolvedCover.isNullOrBlank()) {
                    albumPreviewCovers[albumSeasonId] = resolvedCover
                }
            }
            val blocked = blockedBvidsFlow.value
            val detailSnapshot = withContext(Dispatchers.Default) {
                val mergedResources = (indexedResources + resources).distinctBy(FavoriteData::listenVideoIndexKey)
                val tracks = resources
                    .mapNotNull(FavoriteData::toListenVideoTrackOrNull)
                    .distinctBy(ListenVideoTrack::bvid)
                Triple(
                    mergedResources,
                    tracks,
                    Pair(
                        mapListenVideoAlbums(collectedFolders, mergedResources),
                        mapListenVideoArtists(mergedResources, blocked)
                    )
                )
            }
            if (!accountRequests.isCurrent(identity) || _uiState.value.generation != generation) return@launch
            indexedResources = detailSnapshot.first
            rawSelectedTracks = detailSnapshot.second
            val latestBlocked = blockedBvidsFlow.value
            val visibleTracks = filterBlacklistedListenTracks(detailSnapshot.second, latestBlocked)
            _uiState.update {
                it.copy(
                    selectedTracks = visibleTracks,
                    selectedBlacklistedCount = (detailSnapshot.second.size - visibleTracks.size).coerceAtLeast(0),
                    isDetailLoading = false,
                    detailError = result.exceptionOrNull()?.userMessage(localizedString(R.string.w13_aud_content_load_failed, "内容加载失败")),
                    albums = withPreviewCovers(detailSnapshot.third.first),
                    artists = detailSnapshot.third.second
                )
            }
        }
    }
}

private fun Throwable.userMessage(fallback: String): String {
    return message?.trim()?.takeIf(String::isNotEmpty) ?: fallback
}
