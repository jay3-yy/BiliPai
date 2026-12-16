package com.android.purebilibili.feature.live

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.common.verticalPriorityHorizontalPagerSwipe
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.feature.live.components.LiveChatSection
import kotlinx.coroutines.launch

@Stable
internal class LiveChatState(
    val messages: LazyListState,
    val superChats: LazyListState,
    selected: MutableState<Int>,
    follow: MutableState<Boolean>,
) {
    var selectedTab by selected
    var following by follow
    var collapsed by mutableStateOf(false)
}

@Composable
internal fun rememberLiveChatState(): LiveChatState {
    val messages = rememberLazyListState()
    val superChats = rememberLazyListState()
    val selected = rememberSaveable { mutableIntStateOf(0) }
    val follow = rememberSaveable { mutableStateOf(true) }
    return remember { LiveChatState(messages, superChats, selected, follow) }
}

@Composable
internal fun LiveChatHistoryPane(
    state: LiveChatState,
    viewModel: LivePlayerViewModel,
    preferences: LiveRoomPreferences,
    panels: LiveRoomPanels,
    anchorUid: Long,
    canInteractWithRoom: Boolean,
    isOverlay: Boolean,
    compact: Boolean,
    landscapeInteractionVisible: Boolean,
    active: Boolean,
    onUserClick: (Long) -> Unit,
    openDanmakuInput: () -> Unit,
    addLiveBlockKeyword: (String) -> Unit,
    onChatMenuWindowChanged: (WindowInfo, Boolean) -> Unit,
) {
    val selected = state.selectedTab == 0
    LiveRoomUpdates(viewModel.chatHistory, subscribed = selected) { chatHistory ->
        val visibleMessages = remember(chatHistory, preferences.superChatEnabled) {
            if (preferences.superChatEnabled) chatHistory else chatHistory.filterNot { it.item.isSuperChat }
        }
        LiveChatSection(
            compact = compact,
            messages = visibleMessages,
            anchorUid = anchorUid,
            canInteract = canInteractWithRoom,
            isOverlay = isOverlay,
            onUserClick = onUserClick,
            onAtUser = { item ->
                viewModel.setReplyTarget(item)
                openDanmakuInput()
            },
            onBlockUser = { item ->
                if (item.uid > 0L) {
                    viewModel.shieldUser(item.uid)
                } else {
                    val keyword = item.uname.ifBlank { item.text }
                    if (keyword.isNotBlank()) addLiveBlockKeyword(keyword)
                }
            },
            onReportDanmaku = { item ->
                panels.reportTarget = item
            },
            listState = state.messages,
            followingLatest = state.following,
            onFollowingLatestChange = { state.following = it },
            onMenuWindowChanged = onChatMenuWindowChanged,
            active = (!compact || (landscapeInteractionVisible && !state.collapsed)) &&
                selected && active,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
internal fun LivePrimaryInteractionPanel(
    compact: Boolean = false,
    isOverlay: Boolean = false,
    selectedTab: Int,
    showSuperChat: Boolean,
    superChats: kotlinx.coroutines.flow.StateFlow<List<LiveDanmakuItem>>,
    onSelectedTab: (Int) -> Unit,
    chatContent: @Composable () -> Unit,
    superChatContent: @Composable () -> Unit,
    persistentFooter: (@Composable () -> Unit)? = null,
) {
    val pagerState = rememberPagerState(
        initialPage = selectedTab.coerceIn(0, if (showSuperChat) 1 else 0),
        pageCount = { if (showSuperChat) 2 else 1 },
    )
    val latestOnSelectedTab by rememberUpdatedState(onSelectedTab)
    val pagerScope = rememberCoroutineScope()
    // 点击 SC 入口与手势翻页共用页码；横竖屏恢复时直接定位。
    LaunchedEffect(selectedTab, showSuperChat, pagerState) {
        val target = selectedTab.coerceIn(0, if (showSuperChat) 1 else 0)
        if (pagerState.currentPage != target) pagerState.scrollToPage(target)
        if (selectedTab != target) latestOnSelectedTab(target)
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { latestOnSelectedTab(it) }
    }
    Column(Modifier.fillMaxSize().background(Color.Transparent)) {
        com.android.purebilibili.core.ui.components.AppHorizontalPager(
            state = pagerState,
            userScrollEnabled = false,
            modifier = Modifier.weight(1f)
                .verticalPriorityHorizontalPagerSwipe(pagerState),
        ) { page ->
            Box(Modifier.fillMaxSize().padding(top = if (compact) 0.dp else if (isOverlay) 12.dp else 0.dp, bottom = if (compact) 4.dp else 12.dp)) {
                if (page == 0) {
                    chatContent()
                    // 紧凑悬浮窗的切换入口位于标题栏，不覆盖消息，也不挤占正文高度。
                    if (!compact && showSuperChat) {
                        LiveRoomCountUpdates(superChats) { count ->
                            if (count > 0) AppSurface(
                                onClick = {
                                    pagerScope.launch {
                                        pagerState.animateScrollToPage(1, animationSpec = androidx.compose.animation.core.tween(200))
                                    }
                                },
                                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
                                color = Color.White.copy(alpha = 0.18f),
                            ) {
                                Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                                    AppText(stringResource(R.string.sm_live_sc_count, count.toString()), color = Color.White)
                                }
                            }
                        }
                    }
                } else superChatContent()
            }
        }
        persistentFooter?.invoke()
    }
}
