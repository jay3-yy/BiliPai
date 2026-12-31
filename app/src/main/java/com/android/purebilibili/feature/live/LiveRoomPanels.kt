package com.android.purebilibili.feature.live

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.text.input.TextFieldValue

@Stable
internal class LiveRoomPanels(
    val showSendDanmakuSheetState: MutableState<Boolean>,
    val showEmoticonSheetState: MutableState<Boolean>,
    val danmakuDraftState: MutableState<TextFieldValue>,
) {
    var showSendDanmakuSheet by showSendDanmakuSheetState
    var showEmoticonSheet by showEmoticonSheetState
    var danmakuDraft by danmakuDraftState
    val medalVisible = mutableStateOf(false)
    var showDanmakuSettingsDialog by mutableStateOf(false)
    var showPlayerInfoDialog by mutableStateOf(false)
    var showShutdownTimerDialog by mutableStateOf(false)
    var showUnfollowConfirmDialog by mutableStateOf(false)
    var showContributionRankSheet by mutableStateOf(false)
    var contributionRankInitialType by mutableStateOf(com.android.purebilibili.data.repository.LiveContributionRankType.ONLINE)
    var showMoreRoomsSheet by mutableStateOf(false)
    var showShareMessageSheet by mutableStateOf(false)
    var fansPanelUrl by mutableStateOf<String?>(null)
    val showBlockDialogState = mutableStateOf(false)
    var showBlockDialog by showBlockDialogState
    val showVolumeDialogState = mutableStateOf(false)
    var showVolumeDialog by showVolumeDialogState
    val showPlaybackPreferencesState = mutableStateOf(false)
    var showPlaybackPreferences by showPlaybackPreferencesState
    val showStreamSourceSheetState = mutableStateOf(false)
    var showStreamSourceSheet by showStreamSourceSheetState
    val reportTargetState = mutableStateOf<LiveDanmakuItem?>(null)
    var reportTarget by reportTargetState

    var controlMenuOpen by mutableStateOf(false)
    private var superChatWindow by mutableStateOf<WindowInfo?>(null)
    private var chatMenuWindow by mutableStateOf<WindowInfo?>(null)

    fun onSuperChatWindow(window: WindowInfo, attached: Boolean) {
        if (attached) superChatWindow = window
        else if (superChatWindow === window) superChatWindow = null
    }

    fun onChatMenuWindow(window: WindowInfo, attached: Boolean) {
        if (attached) chatMenuWindow = window
        else if (chatMenuWindow === window) chatMenuWindow = null
    }

    val chatWindowFocused: Boolean
        get() = superChatWindow?.isWindowFocused == true || chatMenuWindow?.isWindowFocused == true

    val blocksPlayerInput by derivedStateOf(structuralEqualityPolicy()) {
        controlMenuOpen || superChatWindow != null || chatMenuWindow != null ||
            showDanmakuSettingsDialog || showStreamSourceSheet || showVolumeDialog ||
            showPlaybackPreferences || showPlayerInfoDialog || showShutdownTimerDialog ||
            showUnfollowConfirmDialog ||
            showContributionRankSheet || showMoreRoomsSheet || showSendDanmakuSheet || showEmoticonSheet ||
            showBlockDialog || medalVisible.value || reportTarget != null || fansPanelUrl != null || showShareMessageSheet
    }

    fun acknowledgeMessage(message: String) {
        if (danmakuDraft.text.trim() != message) return
        danmakuDraft = TextFieldValue("")
        closeInput()
    }

    fun closeInput() {
        showSendDanmakuSheet = false
        showEmoticonSheet = false
    }
}

@Composable
internal fun rememberLiveRoomPanels(): LiveRoomPanels {
    val input = rememberSaveable { mutableStateOf(false) }
    val emotes = rememberSaveable { mutableStateOf(false) }
    val draft = rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    return remember { LiveRoomPanels(input, emotes, draft) }
}
