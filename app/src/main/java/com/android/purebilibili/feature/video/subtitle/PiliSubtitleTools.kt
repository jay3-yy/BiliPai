package com.android.purebilibili.feature.video.subtitle

import com.android.purebilibili.core.util.toUserFriendlyMessage

import com.android.purebilibili.core.ui.components.AppTextButton as TextButton
import com.android.purebilibili.core.ui.components.AppSlider as Slider
import com.android.purebilibili.core.ui.AppAlertDialog as AlertDialog

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.adaptive.ExternalSubtitleDropBridge
import com.android.purebilibili.core.ui.adaptive.findHostActivity
import com.android.purebilibili.core.ui.adaptive.windowDropToken
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import com.android.purebilibili.data.repository.SubtitleContentRepository
import com.android.purebilibili.feature.video.ui.components.PlayerSubtitleAppearance
import com.android.purebilibili.feature.video.ui.components.PlayerSubtitleSettingsPanel
import com.android.purebilibili.feature.video.ui.overlay.SubtitleControlCallbacks
import com.android.purebilibili.feature.video.ui.overlay.SubtitleControlUiState
import com.android.purebilibili.feature.video.ui.section.resolveSubtitleBottomOffsetPx
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppStatusPillBus

class PiliSubtitleTools internal constructor(
    val controls: SubtitleControlUiState,
    val callbacks: SubtitleControlCallbacks,
    val onLoadSubtitle: () -> Unit,
    val onSaveSubtitle: () -> Unit,
    val onSubtitleSettings: () -> Unit,
    internal val session: PiliSubtitleSession,
    internal val rendersAcquiredTracks: Boolean,
    internal val player: Player?,
    internal val appearance: PlayerSubtitleAppearance,
) {
    val externalSelected: Boolean get() = session.selectedTrackKey != null
}

private data class SubtitleExportRequest(val identity: SubtitleDocumentIdentity, val text: String)

/** SAF owns permission/filename selection; cue data is read/written only after an actual result. */
@Composable
fun rememberPiliSubtitleTools(
    bvid: String,
    cid: Long,
    player: Player?,
    nativeControls: SubtitleControlUiState,
    nativeCallbacks: SubtitleControlCallbacks,
    nativeTracks: List<SubtitleTrackMeta> = emptyList(),
    isFullscreen: Boolean = false,
    acquireNativeSubtitles: Boolean = false,
    nativeTracksKnown: Boolean = false,
    acquisitionActive: Boolean = true,
    preloadedTracks: List<SubtitleTrackMeta> = emptyList(),
    preloadedCuesByTrackKey: Map<String, List<SubtitleCue>> = emptyMap(),
): PiliSubtitleTools {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val identity = remember(bvid, cid) { SubtitleDocumentIdentity(bvid, cid) }
    val currentIdentity by rememberUpdatedState(identity)
    val currentNativeCallbacks by rememberUpdatedState(nativeCallbacks)
    val session = remember(identity) { PiliSubtitleSessions.get(bvid, cid) }
    val sessionInUse = acquisitionActive && com.android.purebilibili.core.ui.LocalVisualWorkAllowed.current
    DisposableEffect(session, sessionInUse) {
        if (sessionInUse) session.retainDownloadedCues()
        onDispose {
            if (sessionInUse) PiliSubtitleSessions.releaseAfterUiHandoff(session)
        }
    }
    val storedAppearance by remember(context) { SubtitleToolsStore.appearance(context) }
        .collectAsStateWithLifecycle(initialValue = PlayerSubtitleAppearance())
    val positionLocked by remember(context) { SettingsManager.getSubtitlePositionLocked(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    var appearance by remember { mutableStateOf(storedAppearance) }
    LaunchedEffect(storedAppearance) { appearance = storedAppearance }
    var showStyle by remember(identity) { mutableStateOf(false) }
    var showTiming by remember(identity) { mutableStateOf(false) }
    var showExport by remember(identity) { mutableStateOf(false) }
    var busy by remember(identity) { mutableStateOf(false) }
    var importIdentity by remember { mutableStateOf<SubtitleDocumentIdentity?>(null) }
    var exportRequest by remember { mutableStateOf<SubtitleExportRequest?>(null) }
    fun message(text: String) = AppStatusPillBus.showOrToast(context, text, longDuration = true)
    var nativeSelectionSerial by remember(identity) { mutableLongStateOf(0L) }
    suspend fun loadNativeCues(track: SubtitleTrackMeta): List<SubtitleCue> =
        preloadedCuesByTrackKey[track.trackKey]
            ?: session.acquiredCues[track.trackKey]
            ?: SubtitleContentRepository.cues(
                track.subtitleUrl, bvid, cid, track.id, track.idStr, track.lan
            ).getOrThrow()

    val hasPreloadedOfflineTracks = preloadedTracks.isNotEmpty() && preloadedCuesByTrackKey.isNotEmpty()
    val subtitleWorkActive = com.android.purebilibili.core.player.rememberVisiblePlaybackWorkActive()
    LaunchedEffect(
        identity,
        acquireNativeSubtitles,
        nativeTracks,
        nativeTracksKnown,
        preloadedTracks,
        preloadedCuesByTrackKey,
        sessionInUse,
        subtitleWorkActive,
    ) {
        if ((!acquireNativeSubtitles && !hasPreloadedOfflineTracks) || !sessionInUse || !subtitleWorkActive ||
            bvid.isBlank() || cid <= 0L
        ) return@LaunchedEffect
        val cueGeneration = session.downloadedCueGeneration
        val initializationSelectionSerial = nativeSelectionSerial
        try {
            if (hasPreloadedOfflineTracks) {
                val initializeDisplay = !session.acquiredInitialized || session.acquiredTracks.isEmpty()
                val preference = if (initializeDisplay) SettingsManager.getSubtitleAutoPreference(context).first() else null
                if (!subtitleDocumentResultBelongsTo(identity, currentIdentity)) return@LaunchedEffect
                if (!session.replaceOfflineCues(preloadedCuesByTrackKey, cueGeneration)) return@LaunchedEffect

                session.acquiredTracks = preloadedTracks
                val languages = resolveDefaultSubtitleLanguages(preloadedTracks)
                val primary = preloadedTracks.firstOrNull { it.lan == languages.primaryLanguage }
                    ?: preloadedTracks.firstOrNull()
                if (session.selectedTrackKey == null ||
                    (session.importedTracks.none { it.key == session.selectedTrackKey } &&
                        preloadedTracks.none { it.trackKey == session.selectedTrackKey })
                ) {
                    session.selectedTrackKey = primary?.trackKey
                }
                if (preference != null && initializationSelectionSerial == nativeSelectionSerial) {
                    val secondary = preloadedTracks.firstOrNull {
                        it.lan == languages.secondaryLanguage && it.trackKey != primary?.trackKey
                    }
                    session.acquiredSecondaryTrackKey = secondary?.trackKey
                    session.acquiredDisplayMode = resolveSubtitleDisplayModeByAutoPreference(
                        preference = preference,
                        hasPrimaryTrack = primary != null,
                        hasSecondaryTrack = secondary != null,
                        primaryTrackLikelyAi = primary?.let(::isLikelyAiSubtitleTrack) ?: false,
                        secondaryTrackLikelyAi = secondary?.let(::isLikelyAiSubtitleTrack) ?: false,
                        isMuted = player?.volume == 0f,
                        primaryTrackLanguage = primary?.lan,
                        secondaryTrackLanguage = secondary?.lan,
                    )
                } else {
                    session.acquiredSecondaryTrackKey = session.acquiredSecondaryTrackKey?.takeIf { key ->
                        key != session.selectedTrackKey && preloadedTracks.any { it.trackKey == key }
                    }
                    session.acquiredDisplayMode = normalizeSubtitleDisplayMode(
                        session.acquiredDisplayMode,
                        primary != null,
                        session.acquiredSecondaryTrackKey != null,
                    )
                }
                session.acquiredInitialized = true
                return@LaunchedEffect
            }
            if (session.acquiredInitialized) {
                val loaded = session.missingSelectedNativeTracks().associate { it.trackKey to loadNativeCues(it) }
                if (subtitleDocumentResultBelongsTo(identity, currentIdentity)) {
                    session.mergeAcquiredCues(loaded, cueGeneration)
                }
                return@LaunchedEffect
            }
            val tracks = if (nativeTracksKnown || nativeTracks.isNotEmpty()) nativeTracks else withContext(Dispatchers.IO) {
                mapPlayerInfoSubtitleTracks(SubtitleContentRepository.playerInfo(bvid, cid).getOrThrow().subtitle?.subtitles.orEmpty())
            }
            if (!subtitleDocumentResultBelongsTo(identity, currentIdentity)) return@LaunchedEffect
            session.acquiredTracks = tracks
            val languages = resolveDefaultSubtitleLanguages(tracks)
            val primary = tracks.firstOrNull { it.lan == languages.primaryLanguage } ?: tracks.firstOrNull()
            val secondary = tracks.firstOrNull { it.lan == languages.secondaryLanguage && it.trackKey != primary?.trackKey }
            val loaded = listOfNotNull(primary, secondary).associate { it.trackKey to loadNativeCues(it) }
            val preference = SettingsManager.getSubtitleAutoPreference(context).first()
            if (!subtitleDocumentResultBelongsTo(identity, currentIdentity)) return@LaunchedEffect
            if (!session.mergeAcquiredCues(loaded, cueGeneration)) return@LaunchedEffect
            if (initializationSelectionSerial == nativeSelectionSerial) {
                session.acquiredSecondaryTrackKey = secondary?.trackKey
                session.acquiredDisplayMode = resolveSubtitleDisplayModeByAutoPreference(
                    preference = preference,
                    hasPrimaryTrack = primary != null,
                    hasSecondaryTrack = secondary != null,
                    primaryTrackLikelyAi = primary?.let(::isLikelyAiSubtitleTrack) ?: false,
                    secondaryTrackLikelyAi = secondary?.let(::isLikelyAiSubtitleTrack) ?: false,
                    isMuted = player?.volume == 0f,
                    primaryTrackLanguage = primary?.lan,
                    secondaryTrackLanguage = secondary?.lan,
                )
            }
            if (session.selectedTrackKey == null) session.selectedTrackKey = primary?.trackKey
            session.acquiredInitialized = true
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            if (identity == currentIdentity) message(error.toUserFriendlyMessage(context.getString(R.string.w10b_subtitle_load_failed)))
        }
    }
    LaunchedEffect(acquireNativeSubtitles, hasPreloadedOfflineTracks, nativeControls.trackAvailable) {
        if (!acquireNativeSubtitles && !hasPreloadedOfflineTracks && nativeControls.trackAvailable &&
            session.acquiredTracks.any { it.trackKey == session.selectedTrackKey }) {
            session.selectedTrackKey = null
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val request = importIdentity
        importIdentity = null
        if (uri != null && request != null && subtitleDocumentResultBelongsTo(request, currentIdentity)) {
            scope.launch {
                busy = true
                try {
                    val track = withContext(Dispatchers.IO) {
                        val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                            if (cursor.moveToFirst()) cursor.getString(0) else null
                        } ?: uri.lastPathSegment ?: context.getString(R.string.w10b_import_subtitle)
                        val raw = context.contentResolver.openInputStream(uri)?.use { decodeSubtitleDocument(it.readBytes()) }
                            ?: error(context.getString(R.string.w10b_subtitle_file_read_err))
                        name to parseSubtitleDocument(name, raw)
                    }
                    if (subtitleDocumentResultBelongsTo(request, currentIdentity)) {
                        session.append(track.first, track.second)
                        currentNativeCallbacks.onEnabledChange(false)
                    }
                } catch (error: Exception) {
                    if (error is CancellationException) throw error
                    if (request == currentIdentity) message(error.message ?: context.getString(R.string.w10b_subtitle_import_failed))
                } finally { if (request == currentIdentity) busy = false }
            }
        }
    }
    val hostWindowToken = remember(context) {
        context.findHostActivity()?.let(::windowDropToken)
    }
    DisposableEffect(hostWindowToken, identity) {
        if (hostWindowToken == null || identity.bvid.isBlank() || identity.cid <= 0L) {
            return@DisposableEffect onDispose { }
        }
        val unregister = ExternalSubtitleDropBridge
            .registerHandler(hostWindowToken) { dropped ->
                val request = currentIdentity
                if (busy || request.bvid.isBlank() || request.cid <= 0L) {
                    return@registerHandler false
                }
                busy = true
                scope.launch {
                    try {
                        val track = withContext(Dispatchers.IO) {
                            val raw = context.contentResolver.openInputStream(dropped.uri)
                                ?.use { decodeSubtitleDocument(it.readBytes()) }
                                ?: error(context.getString(R.string.w10b_drop_subtitle_read_err))
                            dropped.displayName to parseSubtitleDocument(dropped.displayName, raw)
                        }
                        if (subtitleDocumentResultBelongsTo(request, currentIdentity)) {
                            session.append(track.first, track.second)
                            currentNativeCallbacks.onEnabledChange(false)
                            message(context.getString(R.string.w10b_drop_subtitle_loaded_fmt, track.first))
                        }
                    } catch (error: Exception) {
                        if (error is CancellationException) throw error
                        if (request == currentIdentity) message(error.message ?: context.getString(R.string.w10b_drop_subtitle_import_failed))
                    } finally {
                        dropped.releasePermissions()
                        if (request == currentIdentity) busy = false
                    }
                }
                true
            }
        onDispose(unregister)
    }
    val writeDocument: (android.net.Uri?) -> Unit = { uri ->
        val request = exportRequest
        exportRequest = null
        if (uri != null && request != null && subtitleDocumentResultBelongsTo(request.identity, currentIdentity)) {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val stream = context.contentResolver.openOutputStream(uri, "wt") ?: error(context.getString(R.string.w10b_file_write_stream_err))
                        stream.bufferedWriter(Charsets.UTF_8).use { it.write(request.text) }
                    }
                    if (request.identity == currentIdentity) message(context.getString(R.string.w10b_subtitle_saved))
                } catch (error: Exception) {
                    if (error is CancellationException) throw error
                    if (request.identity == currentIdentity) message(error.message ?: context.getString(R.string.w10b_subtitle_save_failed))
                }
            }
        }
    }
    val jsonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json"), writeDocument)
    val vttLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/vtt"), writeDocument)
    val srtLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/x-subrip"), writeDocument)

    val external = session.importedTracks.firstOrNull { it.key == session.selectedTrackKey }
    val acquired = session.acquiredTracks.firstOrNull { it.trackKey == session.selectedTrackKey }
    val managedNative = (acquireNativeSubtitles || hasPreloadedOfflineTracks) && session.acquiredTracks.isNotEmpty()
    val availableNativeTracks = (nativeTracks + session.acquiredTracks).distinctBy { it.trackKey }
    val nativeOptions = if (managedNative) buildSubtitleTrackOptions(session.acquiredTracks, session.selectedTrackKey)
        else nativeControls.trackOptions
    val options = nativeOptions.map { if (external != null) it.copy(selected = false) else it } +
        session.importedTracks.map { SubtitleTrackOption(it.key, "local", it.name, it.key == session.selectedTrackKey, false) }
    val controls = when {
        external != null -> nativeControls.copy(
            trackAvailable = true, primaryAvailable = true, secondaryAvailable = false,
            enabled = session.externalEnabled, displayMode = if (session.externalEnabled) SubtitleDisplayMode.PRIMARY_ONLY else SubtitleDisplayMode.OFF,
            primaryLabel = external.name, trackOptions = options,
            largeTextEnabled = session.largeTextEnabled, positionLocked = positionLocked,
        )
        managedNative -> nativeControls.copy(
            trackAvailable = true, primaryAvailable = true,
            secondaryAvailable = session.acquiredSecondaryTrackKey != null,
            enabled = session.acquiredDisplayMode != SubtitleDisplayMode.OFF,
            displayMode = session.acquiredDisplayMode,
            primaryLabel = acquired?.let(::resolveSubtitleTrackDisplayLabel) ?: stringResource(R.string.w10b_subtitle_label),
            secondaryLabel = session.acquiredTracks.firstOrNull { it.trackKey == session.acquiredSecondaryTrackKey }?.let(::resolveSubtitleTrackDisplayLabel) ?: stringResource(R.string.w10b_secondary_subtitle_label),
            trackOptions = options, largeTextEnabled = session.largeTextEnabled, positionLocked = positionLocked,
        )
        else -> nativeControls.copy(
            trackAvailable = nativeControls.trackAvailable || session.importedTracks.isNotEmpty(), trackOptions = options
        )
    }
    val callbacks = nativeCallbacks.copy(
        onTrackSelected = { key ->
            val selection = ++nativeSelectionSerial
            if (session.importedTracks.any { it.key == key }) {
                session.selectedTrackKey = key
                session.externalEnabled = true
                currentNativeCallbacks.onEnabledChange(false)
            } else if (managedNative && session.acquiredTracks.any { it.trackKey == key }) {
                val track = session.acquiredTracks.first { it.trackKey == key }
                val cueGeneration = session.downloadedCueGeneration
                scope.launch {
                    try {
                        val cues = loadNativeCues(track)
                        if (identity == currentIdentity && selection == nativeSelectionSerial) {
                            if (!session.mergeAcquiredCues(mapOf(key to cues), cueGeneration)) return@launch
                            if (session.acquiredSecondaryTrackKey == key) {
                                session.acquiredSecondaryTrackKey = session.selectedTrackKey?.takeIf { previous ->
                                    session.acquiredTracks.any { it.trackKey == previous } && previous != key
                                }
                            }
                            session.selectedTrackKey = key
                            session.externalEnabled = true
                            session.acquiredDisplayMode = SubtitleDisplayMode.PRIMARY_ONLY
                        }
                    } catch (error: Exception) {
                        if (error is CancellationException) throw error
                        if (identity == currentIdentity && selection == nativeSelectionSerial) message(error.message ?: context.getString(R.string.w10b_subtitle_load_failed))
                    }
                }
            } else {
                session.selectedTrackKey = null
                currentNativeCallbacks.onTrackSelected(key)
                currentNativeCallbacks.onEnabledChange(true)
            }
        },
        onEnabledChange = { enabled ->
            if (acquired != null && managedNative) {
                session.acquiredDisplayMode = if (enabled) SubtitleDisplayMode.PRIMARY_ONLY else SubtitleDisplayMode.OFF
            } else if (session.selectedTrackKey != null) session.externalEnabled = enabled
            else currentNativeCallbacks.onEnabledChange(enabled)
        },
        onDisplayModeChange = { mode ->
            if (acquired != null && managedNative) {
                session.acquiredDisplayMode = normalizeSubtitleDisplayMode(mode, true, session.acquiredSecondaryTrackKey != null)
            } else if (session.selectedTrackKey != null) session.externalEnabled = mode != SubtitleDisplayMode.OFF
            else currentNativeCallbacks.onDisplayModeChange(mode)
        },
        onLargeTextChange = { enabled ->
            if (session.selectedTrackKey != null) session.largeTextEnabled = enabled
            else currentNativeCallbacks.onLargeTextChange(enabled)
        },
        onPositionLockedChange = { locked ->
            scope.launch { SettingsManager.setSubtitlePositionLocked(context, locked) }
        },
    )

    if (showStyle) PlayerSubtitleSettingsPanel(
        appearance = appearance,
        onAppearanceChange = { value ->
            appearance = normalizeSubtitleAppearance(value)
            val changed = appearance
            scope.launch { SubtitleToolsStore.setAppearance(context, changed) }
        },
        onDismiss = { showStyle = false },
        onTimingSettings = { showTiming = true },
        isFullscreen = isFullscreen,
    )
    if (showTiming) AlertDialog(
        onDismissRequest = { showTiming = false }, title = { Text(stringResource(R.string.w10b_subtitle_offset_title)) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(stringResource(R.string.w10b_subtitle_offset_desc_fmt, session.timeOffsetMs))
            Slider(session.timeOffsetMs.toFloat(), { session.timeOffsetMs = it.roundToInt().toLong() }, valueRange = -60_000f..60_000f)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton({ session.timeOffsetMs = (session.timeOffsetMs - 100L).coerceAtLeast(-60_000L) }) { Text("-100 ms") }
                TextButton({ session.timeOffsetMs = 0L }) { Text(stringResource(R.string.w10b_reset)) }
                TextButton({ session.timeOffsetMs = (session.timeOffsetMs + 100L).coerceAtMost(60_000L) }) { Text("+100 ms") }
            }
        } }, confirmButton = { com.android.purebilibili.core.ui.AppDialogAction(onClick = { showTiming = false }) { Text(stringResource(R.string.w10b_done)) } }
    )
    if (showExport) AlertDialog(
        onDismissRequest = { showExport = false }, title = { Text(stringResource(R.string.w10b_save_subtitle_title)) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
            if (availableNativeTracks.isEmpty() && session.importedTracks.isEmpty()) Text(stringResource(R.string.w10b_no_exportable_subtitles))
            val choices = availableNativeTracks.map { it.trackKey to resolveSubtitleTrackDisplayLabel(it) } + session.importedTracks.map { it.key to it.name }
            choices.forEach { (key, name) ->
                Text(name)
                Row {
                    SubtitleDocumentFormat.entries.forEach { format ->
                        TextButton(enabled = !busy, onClick = {
                            val requestIdentity = identity
                            busy = true
                            scope.launch {
                                try {
                                    val data = session.importedTracks.firstOrNull { it.key == key }?.cues
                                        ?: preloadedCuesByTrackKey[key]
                                        ?: session.acquiredCues[key]
                                        ?: withContext(Dispatchers.IO) {
                                            val track = availableNativeTracks.first { it.trackKey == key }
                                            SubtitleContentRepository.cues(track.subtitleUrl, bvid, cid, track.id, track.idStr, track.lan).getOrThrow()
                                        }
                                    require(data.isNotEmpty()) { context.getString(R.string.w10b_subtitle_content_empty) }
                                    val text = withContext(Dispatchers.Default) { encodeSubtitleDocument(data, format) }
                                    if (subtitleDocumentResultBelongsTo(requestIdentity, currentIdentity)) {
                                        exportRequest = SubtitleExportRequest(requestIdentity, text)
                                        val fileName = "${bvid}_${cid}_${name.replace(Regex("[\\\\/:*?\"<>|]"), "_")}.${format.extension}"
                                        when (format) {
                                            SubtitleDocumentFormat.JSON -> jsonLauncher.launch(fileName)
                                            SubtitleDocumentFormat.WEBVTT -> vttLauncher.launch(fileName)
                                            SubtitleDocumentFormat.SRT -> srtLauncher.launch(fileName)
                                        }
                                        showExport = false
                                    }
                                } catch (error: Exception) {
                                    if (error is CancellationException) throw error
                                    if (requestIdentity == currentIdentity) message(error.message ?: context.getString(R.string.w10b_subtitle_read_failed))
                                } finally { if (requestIdentity == currentIdentity) busy = false }
                            }
                        }) { Text(format.name) }
                    }
                }
            }
        } }, confirmButton = { TextButton({ showExport = false }) { Text(stringResource(R.string.w10b_close)) } }
    )
    return PiliSubtitleTools(controls, callbacks,
        onLoadSubtitle = { if (identity.bvid.isNotBlank() && identity.cid > 0 && !busy) { nativeSelectionSerial++; importIdentity = identity; importLauncher.launch(arrayOf("*/*")) } },
        onSaveSubtitle = { showExport = true }, onSubtitleSettings = { showStyle = true },
        session = session, rendersAcquiredTracks = managedNative, player = player, appearance = appearance)
}

@Composable
fun PiliExternalSubtitleOverlay(
    tools: PiliSubtitleTools,
    isFullscreen: Boolean,
    controlsVisible: Boolean,
    bottomControlsHeightPx: Int,
    modifier: Modifier = Modifier,
    isPortrait: Boolean = false,
    persistentBottomOverlayHeightProvider: () -> Int = { 0 },
) {
    val session = tools.session
    val track = session.importedTracks.firstOrNull { it.key == session.selectedTrackKey }
    val nativeTrack = if (tools.rendersAcquiredTracks) {
        session.acquiredTracks.firstOrNull { it.trackKey == session.selectedTrackKey }
    } else {
        null
    }
    if (track == null && nativeTrack == null) return
    val player = tools.player ?: return
    if (track != null && !session.externalEnabled) return
    if (nativeTrack != null && session.acquiredDisplayMode == SubtitleDisplayMode.OFF) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val offsetFlow = remember(context, isPortrait) {
        if (isPortrait) SettingsManager.getSubtitlePortraitVerticalOffsetFraction(context)
        else SettingsManager.getSubtitleVerticalOffsetFraction(context)
    }
    val storedOffset by offsetFlow.collectAsStateWithLifecycle(initialValue = 0f)
    var verticalOffset by remember(session.identity, isPortrait) { mutableFloatStateOf(storedOffset) }
    var dragging by remember(session.identity, isPortrait) { mutableStateOf(false) }
    LaunchedEffect(storedOffset) { if (!dragging) verticalOffset = storedOffset }
    val mode = if (track != null) SubtitleDisplayMode.PRIMARY_ONLY else session.acquiredDisplayMode
    val primaryCues = track?.cues ?: session.acquiredCues[session.selectedTrackKey].orEmpty()
    val secondaryCues = session.acquiredCues[session.acquiredSecondaryTrackKey].orEmpty()
    val subtitleTimeline = remember(primaryCues, secondaryCues, session.timeOffsetMs) {
        subtitlePositionTimeline(
            primaryCues,
            secondaryCues,
            session.timeOffsetMs,
            endHoldMs = com.android.purebilibili.core.subtitle.SUBTITLE_GAP_HOLD_MS,
        )
    }
    val positionState = com.android.purebilibili.core.player.rememberPlaybackPosition(
        player = player,
        identity = session.identity,
        enabled = primaryCues.isNotEmpty() || secondaryCues.isNotEmpty(),
        timeline = subtitleTimeline,
    )
    val (primaryTextState, secondaryTextState) = rememberSubtitleLineStates(
        positionState = positionState,
        primaryCues = primaryCues,
        secondaryCues = secondaryCues,
        displayMode = mode,
        timeOffsetMs = session.timeOffsetMs,
    )
    PiliExternalSubtitleLinesContent(
        primaryTextProvider = { primaryTextState.value },
        secondaryTextProvider = { secondaryTextState.value },
        tools = tools,
        isFullscreen = isFullscreen,
        controlsVisible = controlsVisible,
        bottomControlsHeightPx = bottomControlsHeightPx,
        isPortrait = isPortrait,
        persistentBottomOverlayHeightProvider = persistentBottomOverlayHeightProvider,
        verticalOffsetProvider = { verticalOffset },
        onVerticalOffsetChange = { verticalOffset = it },
        onDragStateChange = { dragging = it },
        onPersistVerticalOffset = {
            scope.launch {
                if (isPortrait) SettingsManager.setSubtitlePortraitVerticalOffsetFraction(context, verticalOffset)
                else SettingsManager.setSubtitleVerticalOffsetFraction(context, verticalOffset)
            }
        },
        modifier = modifier,
    )
}

@Composable
private fun PiliExternalSubtitleLinesContent(
    primaryTextProvider: () -> String?,
    secondaryTextProvider: () -> String?,
    tools: PiliSubtitleTools,
    isFullscreen: Boolean,
    controlsVisible: Boolean,
    bottomControlsHeightPx: Int,
    isPortrait: Boolean,
    persistentBottomOverlayHeightProvider: () -> Int,
    verticalOffsetProvider: () -> Float,
    onVerticalOffsetChange: (Float) -> Unit,
    onDragStateChange: (Boolean) -> Unit,
    onPersistVerticalOffset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val text = primaryTextProvider()
    val secondaryText = secondaryTextProvider()
    if (text.isNullOrBlank() && secondaryText.isNullOrBlank()) return
    val session = tools.session
    val isTopPlacement = tools.appearance.placement ==
        com.android.purebilibili.feature.video.ui.components.SubtitlePlacement.TOP
    BoxWithConstraints(
        modifier.fillMaxSize(),
        contentAlignment = if (isTopPlacement) Alignment.TopCenter else Alignment.BottomCenter,
    ) {
        val density = LocalDensity.current
        val heightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val navigationInsetPx = WindowInsets.navigationBars.getBottom(density)
        val spatialModifier = Modifier.offset {
            val verticalShiftPx = (heightPx * verticalOffsetProvider()).roundToInt()
            if (isTopPlacement) {
                IntOffset(0, verticalShiftPx)
            } else {
                val bottomOffsetPx = resolveSubtitleBottomOffsetPx(
                    isFullscreen, controlsVisible, tools.controls.positionLocked,
                    navigationInsetPx, bottomControlsHeightPx, density.density,
                    persistentBottomOverlayHeightPx = persistentBottomOverlayHeightProvider(),
                )
                IntOffset(0, verticalShiftPx - bottomOffsetPx)
            }
        }.padding(horizontal = tools.appearance.horizontalPadding.dp)
            .then(
                if (isTopPlacement) {
                    Modifier.padding(top = tools.appearance.bottomPadding.dp)
                } else {
                    Modifier.padding(bottom = tools.appearance.bottomPadding.dp)
                }
            )
            .then(if (tools.controls.positionLocked) Modifier else Modifier.pointerInput(session.identity, heightPx) {
                detectDragGestures(
                    onDragStart = { onDragStateChange(true) },
                    onDragEnd = {
                        onDragStateChange(false)
                        onPersistVerticalOffset()
                    },
                    onDragCancel = { onDragStateChange(false) },
                    onDrag = { change, amount ->
                        onVerticalOffsetChange(
                            normalizeSubtitleVerticalOffsetFraction(verticalOffsetProvider() + amount.y / heightPx)
                        )
                        change.consume()
                    },
                )
            })
        Column(spatialModifier, horizontalAlignment = Alignment.CenterHorizontally) {
            if (!secondaryText.isNullOrBlank()) PiliStyledSubtitleText(
                secondaryText, if (tools.controls.largeTextEnabled) 16 else 14, tools.appearance, isFullscreen,
                color = androidx.compose.ui.graphics.Color(tools.appearance.textColor).copy(alpha = 0.88f))
            if (!text.isNullOrBlank()) PiliStyledSubtitleText(
                text, if (tools.controls.largeTextEnabled) 18 else 16, tools.appearance, isFullscreen)
        }
    }
}
