package com.android.purebilibili.feature.video.screen

import android.content.Context
import android.content.res.Configuration
import android.net.Uri
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore
import com.android.purebilibili.feature.video.viewmodel.VideoComposerDraftState
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackUiState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.data.model.response.EmotePackage
import com.android.purebilibili.data.model.response.MentionSearchUser
import com.android.purebilibili.core.plugin.bpx.BpxComposerVideoContext
import com.android.purebilibili.feature.video.ui.components.CommentInputDialog
import com.android.purebilibili.feature.video.ui.components.DanmakuSendDialog
import com.android.purebilibili.feature.video.ui.components.shouldUseInlineDanmakuComposer
import com.android.purebilibili.feature.video.viewmodel.CommentComposerDraft
import com.android.purebilibili.feature.video.viewmodel.CommentMention
import com.android.purebilibili.feature.video.viewmodel.CommentUiState
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackViewModel
import com.android.purebilibili.feature.video.viewmodel.commentComposerDraftKey
import kotlinx.coroutines.launch

@androidx.compose.runtime.Stable
internal data class VideoDetailInputOverlayLayoutInfo(
    val screenHeightPx: Int,
    val topReservedPx: State<Int>,
)

@Immutable
private data class DanmakuInputSnapshot(
    val visible: Boolean,
    val isSending: Boolean,
    val vipColorAvailable: Boolean,
    val initialColor: Int,
    val initialMode: Int,
    val initialFontSize: Int,
    val initialText: String,
    val initialAttentionCommand: Boolean,
)

@Immutable
private data class DanmakuInputActions(
    val dismiss: () -> Unit,
    val send: (String, Int, Int, Int, Boolean) -> Unit,
    val updateDraft: (String, Boolean) -> Unit,
    val updateSelection: (Int, Int, Int) -> Unit,
)

@Immutable
private data class CommentInputSnapshot(
    val visible: Boolean,
    val draftKey: String,
    val isSending: Boolean,
    val replyToName: String?,
    val inputHint: String,
    val canInputComment: Boolean,
    val emotePackages: List<EmotePackage>,
    val mentionUsers: List<MentionSearchUser>,
    val isMentionSearching: Boolean,
    val mentionSearchError: String?,
    val draft: CommentComposerDraft,
)

@Immutable
private data class CommentInputActions(
    val dismiss: () -> Unit,
    val searchMentions: (String) -> Unit,
    val updateDraft: (String, List<Uri>, Boolean, List<CommentMention>) -> Unit,
    val send: (String, List<Uri>, Boolean) -> Unit,
)

internal class DetailInputState(
    val showDanmaku: State<Boolean>,
    val sendingDanmaku: State<Boolean>,
    val drafts: State<VideoComposerDraftState>,
    val playback: State<VideoPlaybackUiState>,
    val preferences: State<DanmakuSettingsStore.SendPreferences>,
)

@Composable
internal fun rememberDetailInputState(
    context: Context,
    viewModel: VideoPlaybackViewModel,
    playback: State<VideoPlaybackUiState>,
): DetailInputState {
    val visible = viewModel.showDanmakuDialog.collectAsStateWithLifecycle()
    val sending = viewModel.isSendingDanmaku.collectAsStateWithLifecycle()
    val drafts = viewModel.composerDrafts.collectAsStateWithLifecycle()
    val preferences = remember(context) { DanmakuSettingsStore.sendPreferences(context) }
        .collectAsStateWithLifecycle(initialValue = DanmakuSettingsStore.SendPreferences())
    return remember(visible, sending, drafts, playback, preferences) {
        DetailInputState(visible, sending, drafts, playback, preferences)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VideoDetailInputOverlayAdapter(
    inputState: DetailInputState,
    context: Context,
    configuration: Configuration,
    viewModel: VideoPlaybackViewModel,
    commentStateHandle: State<CommentUiState>,
    showCommentInput: Boolean,
    isLandscape: Boolean,
    isFullscreenMode: Boolean,
    isPortraitFullscreen: Boolean,
    videoPlayerRootBottomPx: State<Int>,
    hideStatusBars: Boolean,
    currentVideoPositionMsProvider: () -> Long,
): VideoDetailInputOverlayLayoutInfo {
    val visibleStatusBarHeightDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding().value
    val statusBarIgnoringVisibilityHeightDp = WindowInsets.statusBarsIgnoringVisibility
        .asPaddingValues().calculateTopPadding().value
    val fallbackPlayerBottomPx = with(LocalDensity.current) {
        val playerHeight = configuration.screenWidthDp.dp * 9f / 16f
        val stableStatusBar = resolveVideoDetailStableStatusBarHeightDp(
            visibleStatusBarHeightDp = visibleStatusBarHeightDp,
            statusBarIgnoringVisibilityHeightDp = statusBarIgnoringVisibilityHeightDp,
            hideStatusBars = hideStatusBars,
        )
        val playerTopInset = resolveVideoDetailPortraitPlayerTopInsetDp(
            stableStatusBarHeightDp = stableStatusBar,
            hideStatusBars = hideStatusBars,
        ).dp
        (playerHeight + playerTopInset).toPx().toInt()
    }
    val topReservedPx = remember(
        isLandscape,
        isFullscreenMode,
        isPortraitFullscreen,
        videoPlayerRootBottomPx,
        fallbackPlayerBottomPx,
    ) {
        derivedStateOf(structuralEqualityPolicy()) {
            resolveDanmakuDialogTopReservePx(
                isLandscape = isLandscape,
                isFullscreenMode = isFullscreenMode,
                isPortraitFullscreen = isPortraitFullscreen,
                playerBottomPx = videoPlayerRootBottomPx.value.takeIf { it > 0 },
                fallbackPlayerBottomPx = fallbackPlayerBottomPx,
            )
        }
    }

    DetailDanmakuInputHost(context, viewModel, inputState, isFullscreenMode, topReservedPx)
    DetailCommentInputHost(
        viewModel, inputState, commentStateHandle, showCommentInput && !isPortraitFullscreen,
        currentVideoPositionMsProvider,
    )
    val screenHeightPx = with(LocalDensity.current) { configuration.screenHeightDp.dp.roundToPx() }
    return VideoDetailInputOverlayLayoutInfo(screenHeightPx, topReservedPx)
}

// 首次打开前不挂载输入内容。打开后保留宿主，交给弹层完成收起、焦点及草稿交接。
@Composable
private fun DetailDanmakuInputHost(
    context: Context,
    viewModel: VideoPlaybackViewModel,
    inputState: DetailInputState,
    isFullscreenMode: Boolean,
    topReservedPx: State<Int>,
) {
    val visible = inputState.showDanmaku.value && !shouldUseInlineDanmakuComposer(isFullscreenMode)
    val mounted = remember(viewModel) { mutableStateOf(false) }
    if (!visible && !mounted.value) return
    if (visible) SideEffect { mounted.value = true }
    val isSendingDanmaku by inputState.sendingDanmaku
    val composerDrafts by inputState.drafts
    val playbackState by inputState.playback
    val preferences by inputState.preferences
    val preferenceScope = rememberCoroutineScope()
    VideoDetailDanmakuInputOverlayContent(
        snapshot = DanmakuInputSnapshot(
            visible = visible,
            isSending = isSendingDanmaku,
            vipColorAvailable = (playbackState as? VideoPlaybackUiState.Success)?.isVip == true,
            initialColor = preferences.color,
            initialMode = preferences.mode,
            initialFontSize = preferences.fontSize,
            initialText = composerDrafts.danmaku.text,
            initialAttentionCommand = composerDrafts.danmaku.attentionCommand,
        ),
        actions = DanmakuInputActions(
            dismiss = viewModel::hideDanmakuSendDialog,
            send = viewModel::sendDanmaku,
            updateDraft = viewModel::updateDanmakuDraft,
            updateSelection = { color, mode, fontSize ->
                preferenceScope.launch {
                    SettingsManager.setDanmakuSendColor(context, color)
                    SettingsManager.setDanmakuSendMode(context, mode)
                    SettingsManager.setDanmakuSendFontSize(context, fontSize)
                }
            },
        ),
        topReservedPx = topReservedPx,
    )
}

@Composable
private fun DetailCommentInputHost(
    viewModel: VideoPlaybackViewModel,
    inputState: DetailInputState,
    commentStateHandle: State<CommentUiState>,
    visible: Boolean,
    currentVideoPositionMsProvider: () -> Long,
) {
    val mounted = remember(viewModel) { mutableStateOf(false) }
    if (!visible && !mounted.value) return
    if (visible) SideEffect { mounted.value = true }
    val composerDrafts by inputState.drafts
    val isSendingComment by viewModel.isSendingComment.collectAsStateWithLifecycle()
    val replyingToComment by viewModel.replyingToComment.collectAsStateWithLifecycle()
    val emotePackages by viewModel.emotePackages.collectAsStateWithLifecycle()
    val mentionSearchState by viewModel.commentMentionSearchState.collectAsStateWithLifecycle()
    val draftVideoId = composerDrafts.videoId
    val draftSessionId = composerDrafts.comments.sessionId
    val draftReplyRpid = replyingToComment?.rpid
    val draftKey = remember(draftVideoId, draftSessionId, draftReplyRpid) {
        "$draftVideoId:$draftReplyRpid:$draftSessionId"
    }
    val commentDraft = composerDrafts.comments.drafts[commentComposerDraftKey(draftReplyRpid)]
        ?: CommentComposerDraft()
    val commentInputAvailability by remember(commentStateHandle, draftReplyRpid) {
        derivedStateOf(structuralEqualityPolicy()) {
            val state = commentStateHandle.value
            val hint = if (draftReplyRpid != null) state.childInputHint else state.rootInputHint
            hint to state.canInputComment
        }
    }
    val (commentInputHint, canInputComment) = commentInputAvailability
    val bpxVideoContextProvider = remember(viewModel) {
        {
            val info = (viewModel.uiState.value as? VideoPlaybackUiState.Success)?.info
            if (info == null) null
            else BpxComposerVideoContext(
                bvid = info.bvid,
                aid = info.aid,
                cid = info.cid,
                title = info.title,
                desc = info.desc,
                ownerName = info.owner.name,
                ownerMid = info.owner.mid,
                durationSec = info.pages.firstOrNull { it.cid == info.cid }?.duration ?: 0L,
                url = if (info.bvid.isNotBlank()) "https://www.bilibili.com/video/${info.bvid}" else "",
            )
        }
    }
    VideoDetailCommentInputOverlayContent(
        snapshot = CommentInputSnapshot(
            // 竖屏全屏由当前 Pager 页持有输入框，底层详情不能同时弹出并争抢键盘焦点。
            visible = visible,
            draftKey = draftKey,
            isSending = isSendingComment,
            replyToName = replyingToComment?.member?.uname,
            inputHint = commentInputHint,
            canInputComment = canInputComment,
            emotePackages = emotePackages,
            mentionUsers = mentionSearchState.users,
            isMentionSearching = mentionSearchState.isLoading,
            mentionSearchError = mentionSearchState.errorMessage,
            draft = commentDraft,
        ),
        actions = CommentInputActions(
            dismiss = {
                val current = viewModel.composerDrafts.value
                if (current.videoId == draftVideoId && current.comments.sessionId == draftSessionId) {
                    viewModel.hideCommentInputDialog()
                }
            },
            searchMentions = viewModel::searchCommentMentionUsers,
            updateDraft = { text, images, sync, mentions ->
                viewModel.updateCommentDraft(draftVideoId, draftSessionId, draftReplyRpid, text, images, sync, mentions)
            },
            send = { message, imageUris, syncToDynamic ->
                val current = viewModel.composerDrafts.value
                if (current.videoId == draftVideoId && current.comments.sessionId == draftSessionId &&
                    viewModel.replyingToComment.value?.rpid == draftReplyRpid &&
                    viewModel.showCommentDialog.value
                ) {
                    viewModel.sendComment(message, imageUris, syncToDynamic)
                }
            },
        ),
        currentVideoPositionMsProvider = currentVideoPositionMsProvider,
        bpxVideoContextProvider = bpxVideoContextProvider,
    )
}

@Composable
private fun VideoDetailDanmakuInputOverlayContent(
    snapshot: DanmakuInputSnapshot,
    actions: DanmakuInputActions,
    topReservedPx: State<Int>,
) {
    DanmakuSendDialog(
        visible = snapshot.visible,
        onDismiss = actions.dismiss,
        onSend = actions.send,
        isSending = snapshot.isSending,
        vipColorAvailable = snapshot.vipColorAvailable,
        initialColor = snapshot.initialColor,
        initialMode = snapshot.initialMode,
        initialFontSize = snapshot.initialFontSize,
        initialText = snapshot.initialText,
        initialAttentionCommand = snapshot.initialAttentionCommand,
        onDraftChange = actions.updateDraft,
        onSelectionChange = actions.updateSelection,
        topReservedSpace = with(LocalDensity.current) { topReservedPx.value.toDp() },
    )
}

@Composable
private fun VideoDetailCommentInputOverlayContent(
    snapshot: CommentInputSnapshot,
    actions: CommentInputActions,
    currentVideoPositionMsProvider: () -> Long,
    bpxVideoContextProvider: () -> BpxComposerVideoContext?,
) {
    CommentInputDialog(
        visible = snapshot.visible,
        draftKey = snapshot.draftKey,
        onDismiss = actions.dismiss,
        isSending = snapshot.isSending,
        replyToName = snapshot.replyToName,
        inputHint = snapshot.inputHint,
        canInputComment = snapshot.canInputComment,
        emotePackages = snapshot.emotePackages,
        mentionUsers = snapshot.mentionUsers,
        isMentionSearching = snapshot.isMentionSearching,
        mentionSearchError = snapshot.mentionSearchError,
        onMentionSearchQueryChange = actions.searchMentions,
        initialText = snapshot.draft.text,
        initialMentions = snapshot.draft.mentions,
        initialImageUris = snapshot.draft.imageUris,
        initialSyncToDynamic = snapshot.draft.syncToDynamic,
        onDraftChange = actions.updateDraft,
        currentVideoPositionMsProvider = currentVideoPositionMsProvider,
        bpxVideoContextProvider = bpxVideoContextProvider,
        onSend = actions.send,
    )
}
