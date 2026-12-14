package com.android.purebilibili.feature.audio.screen

import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.components.appElasticPress
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.platform.LocalConfiguration
import com.android.purebilibili.core.ui.AppModalBottomSheet
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import com.android.purebilibili.core.ui.components.AppButton as Button
import com.android.purebilibili.core.ui.components.AppCard as Card
import com.android.purebilibili.core.ui.components.AppCardDefaults as CardDefaults
import com.android.purebilibili.core.ui.components.AppCheckbox as Checkbox
import com.android.purebilibili.core.ui.components.AppCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import com.android.purebilibili.core.ui.components.AppIcon as Icon
import com.android.purebilibili.core.ui.components.AppIconButton as IconButton
import com.android.purebilibili.core.ui.components.AppLinearProgressIndicator as LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.ui.components.AppOutlinedButton as OutlinedButton
import com.android.purebilibili.core.ui.components.AppOutlinedTextField as OutlinedTextField
import com.android.purebilibili.core.ui.components.AppText as Text
import com.android.purebilibili.core.ui.components.AppTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.android.purebilibili.core.store.LocalPlaylist
import com.android.purebilibili.core.store.LocalPlaylistItem
import com.android.purebilibili.core.store.LocalPlaylistStore
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.data.model.response.FavFolder
import com.android.purebilibili.data.repository.ActionRepository
import com.android.purebilibili.data.repository.ContentRequestException
import com.android.purebilibili.data.repository.ExternalPlaylistRepository
import com.android.purebilibili.data.repository.SearchRepository
import com.android.purebilibili.data.repository.VideoRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.AppDialogAction

/**
 * Import an external playlist, match its tracks to Bilibili videos, and save the local playlist.
 * The dialog controls follow the active app theme; the result list is lazy for large playlists.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExternalPlaylistImportDialog(
    onDismiss: () -> Unit,
    onSaved: ((LocalPlaylist) -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var inputText by remember { mutableStateOf("") }
    var fetchError by remember { mutableStateOf<String?>(null) }
    var fetching by remember { mutableStateOf(false) }
    var playlist by remember { mutableStateOf<ExternalPlaylistRepository.ExternalPlaylistMeta?>(null) }

    var matching by remember { mutableStateOf(false) }
    var matchCompleted by remember { mutableIntStateOf(0) }
    var matchTotal by remember { mutableIntStateOf(0) }
    var matchingTrackTitle by remember { mutableStateOf("") }
    var matchResults by remember {
        mutableStateOf<List<ExternalPlaylistRepository.MatchOutcome>>(emptyList())
    }
    var matchJob by remember { mutableStateOf<Job?>(null) }
    // 未勾选的曲目序号；默认全选，因此只需记录被取消勾选的那些。
    var excludedIndices by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var showCancelMatchConfirm by remember { mutableStateOf(false) }

    // 收藏到 B 站收藏夹
    var showFavoritePicker by remember { mutableStateOf(false) }
    var favoriteFolders by remember { mutableStateOf<List<FavFolder>>(emptyList()) }
    var favoriteFoldersLoading by remember { mutableStateOf(false) }
    var favoriteFoldersError by remember { mutableStateOf<String?>(null) }
    var selectedFolderIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var favoriting by remember { mutableStateOf(false) }
    var favoriteJob by remember { mutableStateOf<Job?>(null) }
    var favoriteProcessed by remember { mutableIntStateOf(0) }
    var favoriteTotal by remember { mutableIntStateOf(0) }
    var favoriteSucceeded by remember { mutableIntStateOf(0) }
    var favoriteFailed by remember { mutableIntStateOf(0) }

    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var manualKeyword by remember { mutableStateOf("") }
    var manualSearching by remember { mutableStateOf(false) }
    var manualResults by remember {
        mutableStateOf<List<ExternalPlaylistRepository.MatchedVideo>>(emptyList())
    }

    LaunchedEffect(context) {
        ExternalPlaylistRepository.loadImportCheckpoint(context)?.let { checkpoint ->
            playlist = checkpoint.playlist
            matchResults = checkpoint.outcomes.map { ExternalPlaylistRepository.MatchOutcome(it.track, it.video) }
            matchTotal = checkpoint.playlist.tracks.size
            matchCompleted = checkpoint.completedCount
        }
    }

    fun dismissEditing() {
        editingIndex = null
        manualResults = emptyList()
        manualKeyword = ""
    }

    fun startMatching(resume: Boolean = false) {
        val meta = playlist ?: return
        matching = true
        matchTotal = meta.tracks.size
        val startIndex = if (resume) matchCompleted.coerceIn(0, meta.tracks.size) else 0
        if (!resume || matchResults.size != meta.tracks.size) {
            matchCompleted = 0
            matchResults = meta.tracks.map { ExternalPlaylistRepository.MatchOutcome(it, null) }
        }
        if (!resume) excludedIndices = emptySet()
        scope.launch {
            ExternalPlaylistRepository.saveImportCheckpoint(
                context,
                ExternalPlaylistRepository.ImportCheckpoint(meta, matchResults, matchCompleted),
            )
        }
        matchJob = scope.launch {
            ExternalPlaylistRepository.matchTracks(meta.tracks, startIndex) { completed, _, outcome ->
                matchCompleted = completed
                matchingTrackTitle = outcome.track.title
                matchResults = matchResults.toMutableList().also { list ->
                    if (completed - 1 in list.indices) list[completed - 1] = outcome
                }
                ExternalPlaylistRepository.saveImportCheckpoint(
                    context,
                    ExternalPlaylistRepository.ImportCheckpoint(meta, matchResults, completed),
                )
            }
            matching = false
        }
    }

    fun savePlaylist() {
        val meta = playlist ?: return
        val items = matchResults.mapIndexedNotNull { index, outcome ->
            if (index in excludedIndices) return@mapIndexedNotNull null
            outcome.video?.let { video ->
                LocalPlaylistItem(
                    bvid = video.bvid,
                    title = video.title,
                    cover = video.cover,
                    owner = video.author,
                    durationSec = video.durationSec,
                )
            }
        }
        if (items.isEmpty()) return
        scope.launch {
            val local = LocalPlaylist(
                id = UUID.randomUUID().toString(),
                name = meta.name,
                coverUrl = meta.coverUrl,
                source = meta.source.name.lowercase(),
                createdAtMs = System.currentTimeMillis(),
                items = items,
            )
            LocalPlaylistStore.savePlaylist(context, local)
            ExternalPlaylistRepository.clearImportCheckpoint(context)
            onSaved?.invoke(local)
            val message = if (onSaved != null) {
                context.getString(R.string.w13_aud_saved_play_fmt, items.size)
            } else {
                context.getString(R.string.w13_aud_saved_local_fmt, items.size)
            }
            AppStatusPillBus.showOrToast(context, message)
            onDismiss()
        }
    }

    fun stopMatching() {
        matchJob?.cancel()
        matchJob = null
        matching = false
    }

    /** 取消匹配：清空当前歌单与匹配结果，回到填写歌单链接的页面。 */
    fun cancelMatchAndReset() {
        showCancelMatchConfirm = false
        matchJob?.cancel()
        matchJob = null
        matching = false
        playlist = null
        matchResults = emptyList()
        matchCompleted = 0
        matchTotal = 0
        matchingTrackTitle = ""
        excludedIndices = emptySet()
        dismissEditing()
        scope.launch { ExternalPlaylistRepository.clearImportCheckpoint(context) }
    }

    fun loadFavoriteFolders() {
        if (favoriteFoldersLoading) return
        favoriteFoldersLoading = true
        favoriteFoldersError = null
        scope.launch {
            ActionRepository.getFavoriteFolders()
                .onSuccess { folders ->
                    favoriteFolders = folders
                    val stillValid = folders.any { it.id in selectedFolderIds }
                    if (!stillValid) {
                        selectedFolderIds = folders.firstOrNull()?.let { setOf(it.id) } ?: emptySet()
                    }
                }
                .onFailure { favoriteFoldersError = it.message ?: context.getString(R.string.w13_fav_folders_failed) }
            favoriteFoldersLoading = false
        }
    }

    fun openFavoritePicker() {
        scope.launch {
            withContext(Dispatchers.IO) { TokenManager.awaitRestore() }
            val loggedIn = (TokenManager.midCache ?: 0L) > 0L && !TokenManager.csrfCache.isNullOrBlank()
            if (!loggedIn) {
                AppStatusPillBus.showOrToast(context, context.getString(R.string.w13_aud_login_to_fav))
                return@launch
            }
            showFavoritePicker = true
            if (favoriteFolders.isEmpty()) loadFavoriteFolders()
        }
    }

    fun stopFavoriting() {
        favoriteJob?.cancel()
        favoriteJob = null
        favoriting = false
    }

    fun startFavoriting() {
        if (favoriting) return
        val videos = matchResults.mapIndexedNotNull { index, outcome ->
            if (index in excludedIndices) return@mapIndexedNotNull null
            outcome.video
        }
        if (videos.isEmpty()) return
        val folderIds = selectedFolderIds
        if (folderIds.isEmpty()) {
            AppStatusPillBus.showOrToast(context, context.getString(R.string.w13_aud_pick_folder))
            return
        }
        favoriteProcessed = 0
        favoriteSucceeded = 0
        favoriteFailed = 0
        favoriteTotal = videos.size
        favoriting = true
        favoriteJob = scope.launch {
            var stopReason: String? = null
            try {
                for (video in videos) {
                    if (!isActive) break
                    val aid = video.aid.takeIf { it > 0L }
                        ?: VideoRepository.getVideoInfoOnly(bvid = video.bvid).getOrNull()?.aid
                    if (aid == null || aid <= 0L) {
                        favoriteFailed += 1
                    } else {
                        ActionRepository.updateFavoriteFolders(
                            aid = aid,
                            addFolderIds = folderIds,
                            removeFolderIds = emptySet(),
                        ).onSuccess {
                            favoriteSucceeded += 1
                        }.onFailure { error ->
                            favoriteFailed += 1
                            stopReason = when ((error as? ContentRequestException)?.code) {
                                -101 -> context.getString(R.string.w13_login_expired)
                                -509, -412, 34004 -> context.getString(R.string.w13_rate_limited)
                                else -> null
                            }
                        }
                    }
                    favoriteProcessed += 1
                    if (stopReason != null) break
                    delay(FAVORITE_INTERVAL_MS)
                }
            } finally {
                val stopped = !isActive
                favoriting = false
                favoriteJob = null
                val summary = buildString {
                    if (stopped) append(context.getString(R.string.w13_aud_fav_stopped_prefix))
                    append(context.getString(R.string.w13_aud_fav_success_fmt, favoriteSucceeded))
                    if (favoriteFailed > 0) append(context.getString(R.string.w13_aud_fav_failed_fmt, favoriteFailed))
                    stopReason?.let { append("（$it）") }
                }
                AppStatusPillBus.showOrToast(context, summary, longDuration = true)
            }
        }
    }

    val panelMaxHeight = LocalConfiguration.current.screenHeightDp.dp * 0.9f
    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        useWindowPredictiveBack = true,
    ) {
        // 表单、操作区和歌曲共用滚动视口，键盘或短窗口不挤掉歌曲列表。
        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = panelMaxHeight),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        ) {
            item(key = "import_header", contentType = "header") {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.w13_aud_import_playlist),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onDismiss, modifier = Modifier.appElasticPress()) {
                            Icon(MusicPlayerIcons.Close, contentDescription = stringResource(R.string.w13_close), modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
            val meta = playlist
            if (meta == null) {
                item(key = "playlist_input", contentType = "input") {
                    Column {
                        Text(
                            text = stringResource(R.string.w13_aud_import_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = AppContentColors.secondaryText(),
                        )
                        Spacer(Modifier.height(16.dp))
                        com.android.purebilibili.core.ui.ProvideAppHapticScene(com.android.purebilibili.core.ui.AppHapticScene.TEXT) {
                            OutlinedTextField(
                                value = inputText,
                                onValueChange = { inputText = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text(stringResource(R.string.w13_aud_playlist_url_label)) },
                                singleLine = true,
                            )
                        }
                        fetchError?.let { message ->
                            Spacer(Modifier.height(8.dp))
                            Text(message, color = AppContentColors.error(), style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = {
                                if (fetching) return@Button
                                fetching = true
                                fetchError = null
                                scope.launch {
                                    val parsed = ExternalPlaylistRepository.parsePlaylistInput(inputText)
                                    val sourceAndId = when {
                                        parsed != null -> parsed
                                        inputText.trim().matches(Regex("\\d{4,}")) -> {
                                            ExternalPlaylistRepository.Source.NETEASE to inputText.trim()
                                        }
                                        else -> null
                                    }
                                    if (sourceAndId == null) {
                                        fetchError = context.getString(R.string.w13_aud_invalid_playlist_url)
                                    } else {
                                        ExternalPlaylistRepository.fetchPlaylist(sourceAndId.first, sourceAndId.second)
                                            .onSuccess { fetched ->
                                                if (fetched.tracks.isEmpty()) fetchError = context.getString(R.string.w13_aud_empty_or_private_playlist)
                                                else {
                                                    playlist = fetched
                                                    matchResults = fetched.tracks.map {
                                                        ExternalPlaylistRepository.MatchOutcome(it, null)
                                                    }
                                                    matchCompleted = 0
                                                    matchTotal = fetched.tracks.size
                                                    excludedIndices = emptySet()
                                                    ExternalPlaylistRepository.saveImportCheckpoint(
                                                        context,
                                                        ExternalPlaylistRepository.ImportCheckpoint(
                                                            fetched,
                                                            matchResults,
                                                            completedCount = 0,
                                                        ),
                                                    )
                                                }
                                            }
                                            .onFailure { fetchError = it.message ?: context.getString(R.string.w13_aud_fetch_playlist_failed) }
                                    }
                                    fetching = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth().appElasticPress(enabled = !fetching),
                            enabled = !fetching,
                        ) {
                            Text(stringResource(if (fetching) R.string.w13_aud_fetching_playlist else R.string.w13_aud_fetch_playlist_btn))
                        }
                    }
                }
            } else {
                val completed = !matching && matchResults.isNotEmpty() && matchCompleted >= matchTotal
                val matchedCount = matchResults.count { it.video != null }
                val matchedIndices = matchResults.indices.filter { matchResults[it].video != null }
                val selectedCount = matchedIndices.count { it !in excludedIndices }
                val allSelected = matchedIndices.isNotEmpty() && selectedCount == matchedIndices.size
                val outcomes = matchResults.ifEmpty {
                    meta.tracks.map { ExternalPlaylistRepository.MatchOutcome(it, null) }
                }
                item(key = "playlist_controls", contentType = "controls") {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = meta.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = stringResource(R.string.w13_aud_meta_tracks_fmt, meta.author, meta.tracks.size),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppContentColors.secondaryText(),
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        when {
                            matching -> {
                                LinearProgressIndicator(
                                    progress = { (matchCompleted.toFloat() / matchTotal.coerceAtLeast(1)).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Text(
                                    text = stringResource(R.string.w13_aud_matching_track_fmt, matchingTrackTitle, matchCompleted, matchTotal),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AppContentColors.secondaryText(),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
                                )
                                OutlinedButton(
                                    onClick = { stopMatching() },
                                    modifier = Modifier.fillMaxWidth().appElasticPress(),
                                ) {
                                    Text(stringResource(R.string.w13_aud_stop_match))
                                }
                            }

                            completed -> {
                                Text(
                                    text = if (matchedCount == 0) {
                                        stringResource(R.string.w13_aud_no_matched_tracks)
                                    } else {
                                        stringResource(R.string.w13_aud_matched_selected_fmt, matchedCount, matchResults.size, selectedCount)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (matchedCount == 0) AppContentColors.error() else AppContentColors.secondaryText(),
                                    modifier = Modifier.padding(bottom = 8.dp),
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { openFavoritePicker() },
                                        enabled = selectedCount > 0 && !favoriting,
                                        modifier = Modifier.weight(1f).appElasticPress(enabled = selectedCount > 0 && !favoriting),
                                    ) {
                                        Text(stringResource(R.string.w13_aud_fav_to_folder))
                                    }
                                    OutlinedButton(
                                        onClick = { startMatching(resume = false) },
                                        enabled = !favoriting,
                                        modifier = Modifier.weight(1f).appElasticPress(enabled = !favoriting),
                                    ) {
                                        Text(stringResource(R.string.w13_aud_rematch))
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Button(
                                    onClick = { savePlaylist() },
                                    enabled = selectedCount > 0 && !favoriting,
                                    modifier = Modifier.fillMaxWidth().appElasticPress(enabled = selectedCount > 0 && !favoriting),
                                ) {
                                    Text(if (selectedCount > 0) stringResource(R.string.w13_aud_save_play_count_fmt, selectedCount) else stringResource(R.string.w13_aud_save_play))
                                }
                            }

                            else -> {
                                if (matchTotal > 0) {
                                    LinearProgressIndicator(
                                        progress = { (matchCompleted.toFloat() / matchTotal.coerceAtLeast(1)).coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Text(
                                        text = if (matchCompleted > 0) {
                                            stringResource(R.string.w13_aud_matched_resume_fmt, matchCompleted, matchTotal)
                                        } else {
                                            stringResource(R.string.w13_aud_total_tracks_hint_fmt, matchTotal)
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AppContentColors.secondaryText(),
                                        modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
                                    )
                                }
                                if (matchCompleted in 1 until matchTotal) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { startMatching(resume = true) },
                                            modifier = Modifier.weight(1f).appElasticPress(),
                                        ) {
                                            Text(stringResource(R.string.w13_aud_resume_match))
                                        }
                                        OutlinedButton(
                                            onClick = { showCancelMatchConfirm = true },
                                            modifier = Modifier.weight(1f).appElasticPress(),
                                        ) {
                                            Text(stringResource(R.string.w13_aud_cancel_match))
                                        }
                                    }
                                } else {
                                    Button(
                                        onClick = { startMatching(resume = false) },
                                        modifier = Modifier.fillMaxWidth().appElasticPress(),
                                    ) {
                                        Text(stringResource(R.string.w13_aud_start_match))
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))

                        if (!matching && matchedIndices.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !favoriting) {
                                        if (!favoriting) {
                                            excludedIndices = if (allSelected) matchedIndices.toSet() else emptySet()
                                        }
                                    }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = allSelected,
                                    onCheckedChange = { checked ->
                                        excludedIndices = if (checked) emptySet() else matchedIndices.toSet()
                                    },
                                    enabled = !favoriting,
                                )
                                Text(
                                    text = stringResource(R.string.w13_aud_select_all_matched_fmt, selectedCount, matchedIndices.size),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppContentColors.secondaryText(),
                                )
                            }
                        }
                    }
                }
                // 匹配只替换视频，曲目顺序不变；行身份绑定歌单与曲目位置。
                itemsIndexed(
                    outcomes,
                    key = { index, _ -> "${meta.source}:${meta.playlistId}:track:$index" },
                    contentType = { _, _ -> "track" },
                ) { index, outcome ->
                    Column(
                        modifier = Modifier.padding(bottom = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Card(
                            modifier = Modifier.clickable(enabled = matchResults.isNotEmpty() && !matching && !favoriting) {
                                if (matchResults.isNotEmpty() && !matching && !favoriting) {
                                    if (editingIndex == index) {
                                        dismissEditing()
                                    } else {
                                        editingIndex = index
                                        manualKeyword = ExternalPlaylistRepository
                                            .buildSearchQueryForManualMatch(outcome.track)
                                        manualResults = emptyList()
                                    }
                                }
                            },
                            colors = CardDefaults.colors(
                                containerColor = if (com.android.purebilibili.core.ui.isMiuixNonGlassEnabled()) {
                                    com.android.purebilibili.core.ui.AppSurfaceTokens.cardContainer()
                                } else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.62f),
                            ),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = outcome.video != null && index !in excludedIndices,
                                    onCheckedChange = { checked ->
                                        excludedIndices = if (checked) {
                                            excludedIndices - index
                                        } else {
                                            excludedIndices + index
                                        }
                                    },
                                    enabled = outcome.video != null && !matching && !favoriting,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${index + 1}. ${outcome.track.title}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = outcome.video?.let { "${it.author} · ${it.title}" }
                                            ?: outcome.track.artists.joinToString("/").ifBlank { stringResource(R.string.w13_aud_unmatched) },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (outcome.video != null) AppContentColors.secondaryText()
                                        else AppContentColors.error().copy(alpha = 0.86f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                outcome.video?.cover?.takeIf { it.isNotBlank() }?.let { cover ->
                                    PageAwareAsyncImage(
                                        model = cover,
                                        contentDescription = null,
                                        modifier = Modifier.size(42.dp).clip(AppShapes.container(ContainerLevel.Chip)),
                                        contentScale = ContentScale.Crop,
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (editingIndex == index) dismissEditing() else {
                                            editingIndex = index
                                            manualKeyword = ExternalPlaylistRepository
                                                .buildSearchQueryForManualMatch(outcome.track)
                                            manualResults = emptyList()
                                        }
                                    },
                                    enabled = matchResults.isNotEmpty() && !matching && !favoriting,
                                    modifier = Modifier.appElasticPress(
                                        enabled = matchResults.isNotEmpty() && !matching && !favoriting,
                                    ),
                                ) {
                                    Icon(MusicPlayerIcons.Edit, contentDescription = stringResource(R.string.w13_aud_manual_fix_cd), modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        if (editingIndex == index) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                com.android.purebilibili.core.ui.ProvideAppHapticScene(com.android.purebilibili.core.ui.AppHapticScene.TEXT) {
                                    OutlinedTextField(
                                        value = manualKeyword,
                                        onValueChange = { manualKeyword = it },
                                        modifier = Modifier.weight(1f),
                                        label = { Text(stringResource(R.string.w13_aud_search_bili_video)) },
                                        singleLine = true,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        if (manualKeyword.isNotBlank() && !manualSearching) {
                                            scope.launch {
                                                manualSearching = true
                                                SearchRepository.search(keyword = manualKeyword)
                                                    .onSuccess { (items, _) ->
                                                        manualResults = items.take(8).map {
                                                            ExternalPlaylistRepository.MatchedVideo(
                                                                bvid = it.bvid,
                                                                title = it.title,
                                                                cover = it.pic,
                                                                author = it.owner.name,
                                                                durationSec = it.duration.toLong(),
                                                                aid = it.id,
                                                            )
                                                        }
                                                    }
                                                manualSearching = false
                                            }
                                        }
                                    },
                                    enabled = manualKeyword.isNotBlank() && !manualSearching, modifier = Modifier.appElasticPress(enabled = manualKeyword.isNotBlank() && !manualSearching),
                                ) {
                                    Text(stringResource(if (manualSearching) R.string.w13_searching else R.string.w13_search))
                                }
                            }
                            manualResults.forEach { video ->
                                Card(
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        matchResults = matchResults.toMutableList().also { list ->
                                            list[index] = ExternalPlaylistRepository.MatchOutcome(list[index].track, video)
                                        }
                                        // 手动修正后默认勾选，避免被之前的“全不选”遗漏。
                                        excludedIndices = excludedIndices - index
                                        scope.launch {
                                            ExternalPlaylistRepository.saveImportCheckpoint(
                                                context,
                                                ExternalPlaylistRepository.ImportCheckpoint(
                                                    meta,
                                                    matchResults,
                                                    matchCompleted,
                                                ),
                                            )
                                        }
                                        dismissEditing()
                                    },
                                    colors = CardDefaults.colors(
                                        containerColor = if (com.android.purebilibili.core.ui.isMiuixNonGlassEnabled()) {
                                            com.android.purebilibili.core.ui.AppSurfaceTokens.cardContainer()
                                        } else MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.7f),
                                    ),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        PageAwareAsyncImage(
                                            model = video.cover,
                                            contentDescription = null,
                                            modifier = Modifier.size(width = 64.dp, height = 42.dp)
                                                .clip(AppShapes.container(ContainerLevel.Chip)),
                                            contentScale = ContentScale.Crop,
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text(video.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(video.author, style = MaterialTheme.typography.bodySmall,
                                                color = AppContentColors.secondaryText())
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (completed) {
                    item(key = "playlist_hint", contentType = "hint") {
                        Text(
                            text = stringResource(R.string.w13_aud_manual_fix_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = AppContentColors.secondaryText(),
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
        }
    }

    if (showCancelMatchConfirm) {
        AppAlertDialog(
            onDismissRequest = { showCancelMatchConfirm = false },
            title = { Text(stringResource(R.string.w13_aud_cancel_match_title)) },
            text = { Text(stringResource(R.string.w13_aud_cancel_match_msg)) },
            confirmButton = {
                AppDialogAction(onClick = { cancelMatchAndReset() }) {
                    Text(stringResource(R.string.w13_aud_cancel_match))
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { showCancelMatchConfirm = false }) {
                    Text(stringResource(R.string.w13_aud_resume_match))
                }
            },
        )
    }

    if (showFavoritePicker) {
        FavoriteFolderPickerDialog(
            playlistName = playlist?.name.orEmpty(),
            matchedCount = matchResults.withIndex().count { (index, outcome) ->
                outcome.video != null && index !in excludedIndices
            },
            folders = favoriteFolders,
            loading = favoriteFoldersLoading,
            error = favoriteFoldersError,
            selectedIds = selectedFolderIds,
            favoriting = favoriting,
            processed = favoriteProcessed,
            total = favoriteTotal,
            succeeded = favoriteSucceeded,
            failed = favoriteFailed,
            onToggleFolder = { folderId ->
                selectedFolderIds = if (folderId in selectedFolderIds) {
                    selectedFolderIds - folderId
                } else {
                    selectedFolderIds + folderId
                }
            },
            onRetry = { loadFavoriteFolders() },
            onStart = { startFavoriting() },
            onStop = { stopFavoriting() },
            onBack = { if (!favoriting) showFavoritePicker = false },
        )
    }
}

private const val FAVORITE_INTERVAL_MS = 300L

/** 收藏夹选择使用标准对话框，收藏进行中保留停止操作并禁止关闭。 */
@Composable
private fun FavoriteFolderPickerDialog(
    playlistName: String,
    matchedCount: Int,
    folders: List<FavFolder>,
    loading: Boolean,
    error: String?,
    selectedIds: Set<Long>,
    favoriting: Boolean,
    processed: Int,
    total: Int,
    succeeded: Int,
    failed: Int,
    onToggleFolder: (Long) -> Unit,
    onRetry: () -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onBack: () -> Unit,
) {
    AppAlertDialog(
        onDismissRequest = { if (!favoriting) onBack() },
        properties = DialogProperties(
            dismissOnBackPress = !favoriting,
            dismissOnClickOutside = !favoriting,
        ),
        title = { Text(stringResource(R.string.w13_aud_fav_to_bili_title)) },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                item(key = "favorite_summary") {
                    Text(
                        text = stringResource(R.string.w13_aud_fav_count_subtitle_fmt, playlistName, matchedCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (favoriting) {
                    item(key = "favorite_progress") {
                        Column {
                            LinearProgressIndicator(
                                progress = { if (total > 0) processed.toFloat() / total else 0f },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                text = stringResource(R.string.w13_aud_favoriting_progress_fmt, processed, total, succeeded, failed),
                                style = MaterialTheme.typography.labelSmall,
                                color = AppContentColors.secondaryText(),
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                    }
                }
                when {
                    loading -> item(key = "favorite_loading") {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            com.android.purebilibili.core.ui.components.AppCircularProgressIndicator(modifier = Modifier.size(32.dp))
                        }
                    }
                    error != null -> item(key = "favorite_error") {
                        Column {
                            Text(error, color = AppContentColors.error(), style = MaterialTheme.typography.bodyMedium)
                            OutlinedButton(onClick = onRetry, enabled = !favoriting) { Text(stringResource(R.string.w13_retry)) }
                        }
                    }
                    folders.isEmpty() -> item(key = "favorite_empty") {
                        Text(stringResource(R.string.w13_aud_no_fav_folders), color = AppContentColors.secondaryText())
                    }
                    else -> itemsIndexed(folders, key = { _, folder -> folder.id }, contentType = { _, _ -> "import_folder" }) { _, folder ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !favoriting) { onToggleFolder(folder.id) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = folder.id in selectedIds,
                                onCheckedChange = { onToggleFolder(folder.id) },
                                enabled = !favoriting,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = folder.title.ifBlank { stringResource(R.string.w13_aud_unnamed_folder) },
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = stringResource(R.string.w13_items_count_fmt, folder.media_count),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppContentColors.secondaryText(),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            AppDialogAction(
                onClick = { if (favoriting) onStop() else onStart() },
                enabled = favoriting || (matchedCount > 0 && selectedIds.isNotEmpty()),
            ) {
                Text(
                    when {
                        favoriting -> stringResource(R.string.w13_aud_stop_fav)
                        matchedCount <= 0 -> stringResource(R.string.w13_aud_no_videos_to_fav)
                        selectedIds.isEmpty() -> stringResource(R.string.w13_aud_select_folders_hint)
                        selectedIds.size == 1 -> stringResource(R.string.w13_aud_fav_n_tracks_fmt, matchedCount)
                        else -> stringResource(R.string.w13_aud_fav_n_to_m_fmt, matchedCount, selectedIds.size)
                    },
                )
            }
        },
        dismissButton = {
            AppDialogAction(onClick = onBack, enabled = !favoriting) { Text(stringResource(R.string.w13_back)) }
        },
    )
}
