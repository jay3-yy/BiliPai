package com.android.purebilibili.feature.video.companion

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.plugin.BuiltinPluginIds
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.feature.video.note.VideoNoteBlock
import com.android.purebilibili.feature.video.note.VideoNoteUiState
import kotlinx.coroutines.flow.map

@Stable
internal class VideoCompanionHostHandle(
    val enabled: Boolean,
    val triggerModifier: Modifier,
    val openCompanion: () -> Unit,
    internal val controller: VideoFreeAiChatController,
    internal val focusRequester: FocusRequester,
)

@Composable
internal fun rememberVideoCompanionHostHandle(
    bvid: String,
    cid: Long,
    videoNoteState: VideoNoteUiState,
    captureSnapshot: () -> VideoCompanionPlaybackSnapshot?,
    hasActivePlayer: () -> Boolean,
    seekToPositionMs: (Long) -> Unit,
    appendBlocksToDraft: (List<VideoNoteBlock>, Long) -> Boolean,
    captureFrame: suspend () -> com.android.purebilibili.core.ai.AiImageAttachment? = { null },
): VideoCompanionHostHandle {
    val app = LocalContext.current.applicationContext as Application
    val scope = rememberCoroutineScope()
    // 统一跟随唯一的「BiliPai AI」插件开关，无需单独开启或二次授权
    val enabled by remember {
        PluginManager.pluginsFlow.map { plugins ->
            plugins.firstOrNull { it.plugin.id == BuiltinPluginIds.SETTINGS_ASSISTANT }?.enabled == true
        }
    }.collectAsStateWithLifecycle(
        initialValue = PluginManager.plugins.firstOrNull { it.plugin.id == BuiltinPluginIds.SETTINGS_ASSISTANT }?.enabled == true
    )
    val focusRequester = remember { FocusRequester() }

    val latestBvid by rememberUpdatedState(bvid)
    val latestCid by rememberUpdatedState(cid)
    val latestCapture by rememberUpdatedState(captureSnapshot)
    val latestHasActivePlayer by rememberUpdatedState(hasActivePlayer)
    val latestSeek by rememberUpdatedState(seekToPositionMs)
    val latestAppend by rememberUpdatedState(appendBlocksToDraft)
    val latestCaptureFrame by rememberUpdatedState(captureFrame)

    val controller = remember(app, scope) {
        VideoFreeAiChatController(
            app = app,
            scope = scope,
            captureSnapshot = { latestCapture() },
            currentTargetIdentity = { latestBvid to latestCid },
            hasActivePlayer = { latestHasActivePlayer() },
            seekToPositionMs = { latestSeek(it) },
            appendToNoteDraft = { blocks, token -> latestAppend(blocks, token) },
            captureFrame = { latestCaptureFrame() },
        )
    }

    LaunchedEffect(bvid, cid) {
        controller.onVideoTargetChanged(bvid, cid)
    }

    LaunchedEffect(enabled) {
        if (!enabled) controller.dismiss()
    }

    return remember(enabled, controller, focusRequester) {
        VideoCompanionHostHandle(
            enabled = enabled,
            triggerModifier = Modifier.focusRequester(focusRequester),
            openCompanion = { controller.open() },
            controller = controller,
            focusRequester = focusRequester,
        )
    }
}

@Composable
internal fun VideoCompanionOverlayHost(
    handle: VideoCompanionHostHandle,
    onOpenOfficialSummary: () -> Unit,
) {
    val state by handle.controller.state.collectAsStateWithLifecycle()
    VideoFreeAiChatSheet(
        state = state,
        onDismiss = {
            handle.controller.dismiss()
            runCatching { handle.focusRequester.requestFocus() }
        },
        onEditDraft = handle.controller::editDraft,
        onSend = handle.controller::send,
        onStop = handle.controller::stopGenerating,
        onNewChat = handle.controller::newChat,
        onSelectSession = handle.controller::selectSession,
        onRefreshPosition = handle.controller::refreshSnapshotPosition,
        onToggleSpoilerSafe = handle.controller::toggleSpoilerSafe,
        onSelectInsight = handle.controller::selectInsight,
        onToggleVideoInfo = handle.controller::toggleAttachVideoInfo,
        onToggleSubtitles = handle.controller::toggleAttachSubtitles,
        onCaptureFrame = handle.controller::captureCurrentFrame,
        onAttachImageUri = handle.controller::attachImageFromUri,
        onRemoveAttachedImage = handle.controller::removeAttachedImage,
        onTogglePinnedSkill = handle.controller::togglePinnedSkill,
        onCycleReasoningEffort = handle.controller::cycleReasoningEffort,
        onSeekTimestampSec = handle.controller::seekToTimestampSec,
        onBlockedSeek = handle.controller::notifySeekBlocked,
        onAppendToDraft = handle.controller::appendTurnToNoteDraft,
    )
}
