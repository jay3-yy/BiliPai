// 私信收件箱页面
package com.android.purebilibili.feature.message

import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.app.rememberStatusBarLazyListState

import com.android.purebilibili.navigation3.NavigationControlMotionGroup
import com.android.purebilibili.navigation3.LocalNavigationControlMotionGroup
import com.android.purebilibili.navigation3.rememberNavigationControlMotionGroup
import com.android.purebilibili.core.ui.components.appActionClickable
import com.android.purebilibili.core.ui.components.appActionWithFeedback
import com.android.purebilibili.navigation3.BiliPaiNavKey
import com.android.purebilibili.navigation3.rememberSystemWindowControlNeighborModifier
import com.android.purebilibili.navigation3.rememberSystemWindowNavigationControl

import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.UserAvatarCornerMarkBadge
import com.android.purebilibili.core.ui.resolveUserAvatarCornerMark
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.asyncListItemMotion
import com.android.purebilibili.core.ui.components.rememberAsyncListMotionPhase

import androidx.compose.foundation.background
import com.android.purebilibili.core.ui.components.appCombinedClickable
import androidx.activity.compose.BackHandler
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.platform.LocalContext
import com.android.purebilibili.core.store.MessageCenterPreferences
import androidx.compose.foundation.layout.*
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.feature.message.MessageAppScaffold as AppScaffold
import com.android.purebilibili.core.ui.AppTopBar
import com.android.purebilibili.core.ui.rememberAppSemanticVisualPolicy
import com.android.purebilibili.core.ui.AdaptivePullToRefreshBox
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppDropdownMenu
import com.android.purebilibili.core.ui.components.AppDropdownMenuItem
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppSnackbar
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.android.purebilibili.data.model.response.SessionItem
import com.android.purebilibili.core.ui.AppSurfaceTokens
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.skeleton.ContentSkeletonBlock
import com.android.purebilibili.core.ui.skeleton.rememberStaticSkeletonBlockColor
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.util.resolveSingleColumnFeedMaxWidth
import com.android.purebilibili.core.util.responsiveContentWidth
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.AppDialogAction

/**
 * 会话行的 lazy item 身份。骨架行与真实会话行共用同一个 contentType，加载完成时
 * LazyList 才能在原地替换 item，而不是「整批删除 + 整批新增」重建可视区。
 */
internal const val MESSAGE_SESSION_ROW_CONTENT_TYPE = "message_session_row"

/** 首屏会话骨架行数。与真实首屏页大小同量级，避免加载完成后列表长度突变。 */
private const val MESSAGE_SESSION_SKELETON_ROW_COUNT = 8

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
    onBack: () -> Unit,
    onTopItemClick: (MessageCenterDestination) -> Unit,
    onSessionClick: (talkerId: Long, sessionType: Int, userName: String) -> Unit,
    paneWidth: Dp,
    conversationWindowEnabled: Boolean = false,
    onOpenLink: (String) -> Unit = {},
    viewModel: InboxViewModel = viewModel()
) {
    val accountIdentity by com.android.purebilibili.core.store.TokenManager.accountIdentity.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var lastForegroundSnapshot by remember(accountIdentity) { mutableStateOf(ForegroundMessageSync.snapshot.value) }
    LaunchedEffect(lifecycle, viewModel, accountIdentity) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            ForegroundMessageSync.snapshot.collect { snapshot ->
                if (snapshot != null && snapshot !== lastForegroundSnapshot) {
                    lastForegroundSnapshot = snapshot
                    viewModel.refreshFromForeground(snapshot)
                }
            }
        }
    }
    // 进出消息中心本地清空角标，退出不还原（官方 cleanUnread）。
    val cleanMid = accountIdentity.mid ?: com.android.purebilibili.core.store.TokenManager.midCache ?: 0L
    LaunchedEffect(cleanMid) {
        com.android.purebilibili.core.store.MessageBadgeCleanState.clean(cleanMid)
    }
    DisposableEffect(cleanMid) {
        onDispose {
            com.android.purebilibili.core.store.MessageBadgeCleanState.clean(cleanMid)
        }
    }
    val outsideActionLimit = if (paneWidth < 360.dp) 0 else 2
    val webThemeQuery = if (AppSurfaceTokens.surface().luminance() < 0.5f) "native.theme=2&night=1" else "native.theme=1&night=0"
    val disabledLikesFlow = remember(context) { MessageCenterPreferences.disabledLikes(context) }
    val disabledLikes by disabledLikesFlow.collectAsStateWithLifecycle(initialValue = false)
    val rawUiState by viewModel.uiState.collectAsStateWithLifecycle()
    val uiState = rawUiState.takeIf { it.accountIdentity == accountIdentity }
        ?: InboxUiState(accountIdentity = accountIdentity)
    var auxiliaryPages by rememberSaveable(accountIdentity) { mutableStateOf<List<String>>(emptyList()) }
    var pendingBatch by remember(accountIdentity) { mutableStateOf<Int?>(null) }
    val goBack = { if (!viewModel.back()) onBack() }
    com.android.purebilibili.core.ui.LocalNavigationBackHandler(enabled = uiState.pageType != 1) { goBack() }
    if (auxiliaryPages.isNotEmpty()) {
        MessageAuxiliaryPage(
            page = auxiliaryPages.last(),
            onBack = { auxiliaryPages = auxiliaryPages.dropLast(1) },
            onPage = { next -> auxiliaryPages = if (next.startsWith("contacts:") && auxiliaryPages.last().startsWith("contacts:")) auxiliaryPages.dropLast(1) + next else auxiliaryPages + next },
            onOpenLink = onOpenLink,
            modifier = Modifier.fillMaxSize(),
        )
        return
    }
    val openMenuItem: (com.android.purebilibili.data.repository.ImMenuItem) -> Unit = { item ->
        when (item.type) {
            1, 9 -> pendingBatch = item.type
            2 -> auxiliaryPages = listOf("settings:0")
            8 -> auxiliaryPages = listOf("contacts:following")
            4 -> {
                val id = Regex("""/(\d{3,})""").find(item.url)?.groupValues?.get(1)?.toLongOrNull()
                if (id != null) onSessionClick(id, 1, item.title) else if (item.url.isNotBlank()) onOpenLink(item.url)
            }
            else -> if (item.url.isNotBlank()) onOpenLink(item.url) else AppStatusPillBus.showOrToast(context, context.getString(R.string.pm_msg_entry_unavailable))
        }
    }
    if (pendingBatch != null) MessageConfirmDialog(
        title = stringResource(if (pendingBatch == 1) R.string.pm_msg_mark_all_read_title else R.string.pm_msg_clear_list_title),
        content = stringResource(if (pendingBatch == 1) R.string.pm_msg_mark_all_read_confirm else R.string.pm_msg_clear_list_confirm),
        onDismiss = { pendingBatch = null },
    ) { if (pendingBatch == 1) viewModel.markAllRead() else viewModel.clearSessions(); pendingBatch = null }
    var lastAutoLoadEndTs by remember(accountIdentity) { mutableLongStateOf(0L) }
    var pendingRemoveSession by remember(accountIdentity) { mutableStateOf<SessionItem?>(null) }
    val conversationMotionGroup = if (conversationWindowEnabled) {
        rememberNavigationControlMotionGroup(landAdjacentOnly = true)
    } else null

    LaunchedEffect(uiState.sessions.firstOrNull()?.talker_id, uiState.isRefreshing, uiState.isLoading) {
        if (uiState.isRefreshing || uiState.isLoading) {
            lastAutoLoadEndTs = 0L
        }
    }

    AppScaffold(
        blurContentReady = !uiState.isLoading,
        topBar = {
            AppTopBar(
                title = uiState.title,
                navigationIcon = {
                    AppIconButton(onClick = goBack) {
                        AppIcon(rememberAppBackIcon(), contentDescription = stringResource(R.string.common_back))
                    }
                },
                actions = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (uiState.pageType == 1) {
                            AppIconButton(onClick = { onOpenLink("https://www.bilibili.com/h5/follow/newFans?navhide=1&$webThemeQuery") }) { AppIcon(Icons.Outlined.PersonAdd, stringResource(R.string.pm_msg_new_fans)) }
                        }
                        val visibleOutside = remember(uiState.outside, outsideActionLimit) {
                            uiState.outside.filter { it.type in setOf(1, 2, 4, 8, 9) }.take(outsideActionLimit)
                        }
                        visibleOutside.forEach { item ->
                            val icon = when (item.type) {
                                1 -> Icons.Outlined.DoneAll
                                2 -> Icons.Outlined.Settings
                                4 -> Icons.Outlined.SmartDisplay
                                8 -> Icons.Outlined.Contacts
                                else -> Icons.Outlined.DeleteSweep
                            }
                            AppIconButton(onClick = { openMenuItem(item) }, enabled = !uiState.isBatchOperating) { AppIcon(icon, item.title) }
                        }
                        val overflow = remember(uiState.menu, uiState.outside, visibleOutside) {
                            uiState.menu + uiState.outside.filter { it !in visibleOutside }
                        }
                        var expanded by remember { mutableStateOf(false) }
                        if (overflow.isNotEmpty()) {
                            com.android.purebilibili.core.ui.components.AppGlassMenuAnchor(onOpen = { expanded = true }) {
                                AppIconButton(onClick = { expanded = true }, enabled = !uiState.isBatchOperating) { AppIcon(Icons.Default.MoreVert, stringResource(R.string.common_more)) }
                                AppDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                    overflow.forEach { item -> AppDropdownMenuItem(text = { AppText(item.title) }, onClick = { expanded = false; openMenuItem(item) }) }
                                }
                            }
                        }
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .responsiveContentWidth(maxWidth = resolveSingleColumnFeedMaxWidth())
        ) {
            // 首页快捷入口在加载期间保留，仅替换会话行；分类子页使用独立列表。
            AdaptivePullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = { viewModel.refresh() },
                indicatorTopInset = paddingValues.calculateTopPadding()
            ) {
                val listMotionPhase = rememberAsyncListMotionPhase(
                    scopeKey = uiState.pageType,
                    showSkeleton = uiState.isLoading,
                    contentAvailable = uiState.sessions.isNotEmpty(),
                )
                LazyColumn(
                    state = rememberStatusBarLazyListState(),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = paddingValues.calculateTopPadding() + 8.dp, bottom = paddingValues.calculateBottomPadding() + 8.dp)
                ) {
                    if (uiState.pageType == 1) {
                        item(key = "message_center_shortcut_row") {
                            val shortcutItems = remember(uiState.feedUnreadData, disabledLikes) {
                                buildMessageCenterTopItems(uiState.feedUnreadData).map {
                                    if (disabledLikes && it.destination == MessageCenterDestination.LikeMe) it.copy(unreadCount = 0) else it
                                }
                            }
                            MessageCenterTopShortcutRow(
                                items = shortcutItems,
                                onItemClick = { destination ->
                                    if (disabledLikes && destination == MessageCenterDestination.LikeMe) AppStatusPillBus.showOrToast(context, context.getString(R.string.pm_msg_disabled_toast))
                                    else onTopItemClick(destination)
                                }
                            )
                        }
                    }

                    when {
                        uiState.isLoading -> {
                            items(
                                count = MESSAGE_SESSION_SKELETON_ROW_COUNT,
                                key = { index -> "message_session_skeleton_$index" },
                                contentType = { MESSAGE_SESSION_ROW_CONTENT_TYPE }
                            ) { index ->
                                SessionListItemSkeleton(
                                    slotIndex = index,
                                    modifier = asyncListItemMotion(listMotionPhase),
                                )
                            }
                        }

                        uiState.error != null && uiState.sessions.isEmpty() -> {
                            item(key = "message_inbox_error") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .fillParentMaxHeight(0.6f),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    AppText(uiState.error)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    AppButton(onClick = { viewModel.loadSessions() }) {
                                        AppText(stringResource(R.string.common_retry))
                                    }
                                }
                            }
                        }

                        uiState.sessions.isEmpty() -> {
                            item(key = "message_inbox_empty") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .fillParentMaxHeight(0.5f),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AppText(
                                        text = stringResource(R.string.pm_msg_no_inbox),
                                        color = AppContentColors.secondaryText()
                                    )
                                }
                            }
                        }

                        else -> {
                            uiState.error?.let { error ->
                                item(key = "message_inbox_refresh_error") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        AppText(error, modifier = Modifier.weight(1f))
                                        AppTextButton(onClick = { viewModel.refresh() }) {
                                            AppText(stringResource(R.string.common_retry))
                                        }
                                    }
                                }
                            }
                            items(
                                items = uiState.sessions,
                                key = InboxSessionPaginationPolicy::resolveSessionKey,
                                contentType = { MESSAGE_SESSION_ROW_CONTENT_TYPE }
                            ) { session ->
                                if (
                                    uiState.hasMore &&
                                    uiState.endTs > 0L &&
                                    uiState.endTs != lastAutoLoadEndTs &&
                                    session == uiState.sessions.lastOrNull() &&
                                    !uiState.isLoadingMore &&
                                    uiState.loadMoreError == null
                                ) {
                                    LaunchedEffect(session.talker_id, session.session_type, uiState.endTs) {
                                        lastAutoLoadEndTs = uiState.endTs
                                        viewModel.loadMoreSessions()
                                    }
                                }
                                val userInfo = uiState.userInfoMap[session.talker_id]
                                val imEntry = viewModel.entry(session)
                                val conversationTarget: BiliPaiNavKey? = when {
                                    imEntry?.systemNotice == true -> BiliPaiNavKey.SystemNotice
                                    conversationWindowEnabled && imEntry?.isPrivate == true &&
                                        imEntry.folderPage == null && session.talker_id > 0L ->
                                        BiliPaiNavKey.Chat(session.talker_id, sessionType = 1)
                                    else -> null
                                }
                                Box(modifier = asyncListItemMotion(listMotionPhase)) {
                                    CompositionLocalProvider(LocalNavigationControlMotionGroup provides conversationMotionGroup) {
                                        SessionListItem(
                                            session = session,
                                            userInfo = userInfo,
                                            conversationTarget = conversationTarget,
                                            onClick = {
                                                val userName = InboxUserInfoResolver.resolveDisplayName(
                                                    cached = userInfo,
                                                    session = session
                                                )
                                                val entry = viewModel.entry(session)
                                                if (!viewModel.openFolder(session)) {
                                                    when {
                                                        entry?.systemNotice == true -> onTopItemClick(MessageCenterDestination.SystemNotice)
                                                        entry?.isPrivate == true -> onSessionClick(session.talker_id, 1, userName)
                                                        !entry?.chatUrl.isNullOrBlank() -> onOpenLink(entry.chatUrl)
                                                        session.talker_id > 0 -> onSessionClick(session.talker_id, session.session_type, userName)
                                                    }
                                                }
                                            },
                                            onAvatarClick = imEntry
                                                ?.takeIf { it.isPrivate }
                                                ?.profileMid
                                                ?.takeIf { mid -> mid > 0L && userInfo?.hasSpaceProfile != false }
                                                ?.let { mid -> { onOpenLink("bilibili://space/$mid") } },
                                            onRemove = { pendingRemoveSession = session },
                                            onMarkRead = { viewModel.markRead(session) },
                                            isPrivate = imEntry?.isPrivate == true,
                                            unreadDot = imEntry?.unreadDot == true,
                                            unreadLabel = imEntry?.unreadLabel.orEmpty(),
                                            pendantUrl = imEntry?.pendantUrl.orEmpty(),
                                            officialType = imEntry?.officialType,
                                            vipColor = imEntry?.vipColor == true,
                                            userLabel = imEntry?.userLabel.orEmpty(),
                                            onToggleTop = { viewModel.toggleTop(session) },
                                            onToggleDnd = { viewModel.toggleDnd(session) },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (uiState.hasMore && !uiState.isLoading) {
                        item(key = "message_inbox_load_more") {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                if (uiState.isLoadingMore) {
                                    com.android.purebilibili.core.ui.CutePersonLoadingIndicator(
                                        size = 24.dp
                                    )
                                } else {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        uiState.loadMoreError?.let { error -> AppText(error) }
                                        AppTextButton(onClick = { viewModel.loadMoreSessions() }) {
                                            AppText(stringResource(if (uiState.loadMoreError != null) R.string.common_retry else R.string.pm_msg_load_more))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            uiState.operationError?.let { errorEvent ->
                LaunchedEffect(errorEvent.id, viewModel) {
                    kotlinx.coroutines.delay(3_000L)
                    viewModel.consumeOperationError(errorEvent.id)
                }
                AppSnackbar(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp),
                    action = {
                        AppTextButton(onClick = { viewModel.consumeOperationError(errorEvent.id) }) {
                            AppText(stringResource(R.string.pm_msg_got_it))
                        }
                    }
                ) {
                    AppText(errorEvent.message)
                }
            }
        }
    }

    pendingRemoveSession?.let { session ->
        AppAlertDialog(
            onDismissRequest = { pendingRemoveSession = null },
            title = { AppText(stringResource(R.string.pm_msg_delete_session_title)) },
            text = { AppText(stringResource(R.string.pm_msg_delete_session_msg)) },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        viewModel.removeSession(session)
                        pendingRemoveSession = null
                    }
                ) {
                    AppText(stringResource(R.string.common_delete))
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { pendingRemoveSession = null }) {
                    AppText(stringResource(R.string.common_cancel))
                }
            }
        )
    }



}

@Composable
private fun MessageCenterTopShortcutRow(
    items: List<MessageCenterTopItem>,
    onItemClick: (MessageCenterDestination) -> Unit
) = NavigationControlMotionGroup(landAdjacentOnly = true) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        val columns = 4
        val rows = remember(items, columns) { items.chunked(columns) }

        Column {
            rows.forEachIndexed { rowIndex, rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { item ->
                        MessageCenterShortcutCard(
                            item = item,
                            modifier = Modifier.weight(1f),
                            onClick = { onItemClick(item.destination) }
                        )
                    }

                    repeat(columns - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                if (rowIndex != rows.lastIndex) {
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
        }
    }
}

@Composable
private fun MessageCenterShortcutCard(
    item: MessageCenterTopItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val target = when (item.destination) {
        MessageCenterDestination.ReplyMe -> BiliPaiNavKey.ReplyMe
        MessageCenterDestination.AtMe -> BiliPaiNavKey.AtMe
        MessageCenterDestination.LikeMe -> BiliPaiNavKey.LikeMe
        MessageCenterDestination.SystemNotice -> BiliPaiNavKey.SystemNotice
    }
    val control = rememberSystemWindowNavigationControl(target, AppShapes.container(ContainerLevel.Card), onClick)
    val icon = when (item.destination) {
        MessageCenterDestination.ReplyMe -> androidx.compose.material.icons.Icons.Outlined.ChatBubbleOutline
        MessageCenterDestination.AtMe -> androidx.compose.material.icons.Icons.Outlined.AlternateEmail
        MessageCenterDestination.LikeMe -> Icons.Outlined.ThumbUp
        MessageCenterDestination.SystemNotice -> androidx.compose.material.icons.Icons.Outlined.NotificationsNone
    }
    Column(
        modifier.then(control.modifier).appActionClickable(onClick = control.onClick).padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            AppSurface(modifier = Modifier.size(44.dp), shape = CircleShape, color = AppSurfaceTokens.surfaceContainer()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { AppIcon(icon, item.title, tint = AppContentColors.accent(), modifier = Modifier.size(20.dp)) }
            }
            if (item.unreadCount > 0) MessageUnreadBadge(
                text = if (item.unreadCount > 99) "99+" else item.unreadCount.toString(),
                modifier = Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = (-4).dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        AppText(item.title, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

@Composable
internal fun MessageUnreadBadge(
    text: String,
    modifier: Modifier = Modifier,
    isDot: Boolean = false
) {
    if (isDot) {
        // 纯未读点：8dp 实心圆，骑在头像右上边缘，不走计数胶囊的尺寸与内边距。
        Box(
            modifier = modifier
                .size(8.dp)
                .background(color = AppContentColors.accent(), shape = CircleShape)
        )
        return
    }
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 16.dp, minHeight = 16.dp)
            .background(
                color = AppContentColors.accent(),
                shape = AppShapes.container(ContainerLevel.Chip)
            )
            .padding(horizontal = 4.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center
    ) {
        AppText(
            text = text,
            tapToCopyEnabled = false,
            color = AppContentColors.onAccent(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/**
 * 会话行骨架。
 *
 * 尺寸严格对齐 [SessionListItem]：分组卡片模式外层 12dp/3dp、行内 16dp/10dp；非分组模式
 * 外层 0、行内 16dp/12dp；头像 48dp。头像 48dp 高于两侧文字列，因此行高由头像决定，
 * 骨架与真实行高一致——这是消除「换内容时行位置跳」的关键。
 *
 * 颜色用 [rememberStaticSkeletonBlockColor] 固定色，不参与呼吸脉冲：呼吸中的灰块与随后的
 * 内容淡入叠加，观感上就是「闪」。
 */
@Composable
private fun SessionListItemSkeleton(
    modifier: Modifier = Modifier,
    slotIndex: Int = 0,
) {
    val useGroupedListCards = rememberAppSemanticVisualPolicy().prefersGroupedListCards
    val blockColor = rememberStaticSkeletonBlockColor()
    AppSurface(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = if (useGroupedListCards) 12.dp else 0.dp,
                vertical = if (useGroupedListCards) 3.dp else 0.dp
            ),
        shape = if (useGroupedListCards) {
            AppShapes.container(ContainerLevel.Card)
        } else {
            RectangleShape
        },
        color = if (useGroupedListCards) {
            AppSurfaceTokens.surfaceContainer()
        } else {
            Color.Transparent
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = if (useGroupedListCards) 10.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ContentSkeletonBlock(
                color = blockColor,
                shape = CircleShape,
                modifier = Modifier.size(48.dp)
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                ContentSkeletonBlock(
                    color = blockColor,
                    modifier = Modifier
                        .fillMaxWidth(if (slotIndex % 3 == 0) 0.40f else 0.30f)
                        .height(16.dp)
                )
                Spacer(modifier = Modifier.height(4.dp))
                ContentSkeletonBlock(
                    color = blockColor,
                    modifier = Modifier
                        .fillMaxWidth(if (slotIndex % 2 == 0) 0.72f else 0.58f)
                        .height(14.dp)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                ContentSkeletonBlock(
                    color = blockColor,
                    modifier = Modifier
                        .width(40.dp)
                        .height(12.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                ContentSkeletonBlock(
                    color = blockColor,
                    shape = CircleShape,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
internal fun SessionListItem(
    session: SessionItem,
    userInfo: UserBasicInfo? = null,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    onToggleTop: () -> Unit,
    onToggleDnd: () -> Unit,
    onMarkRead: () -> Unit = {},
    isPrivate: Boolean = true,
    unreadDot: Boolean = false,
    unreadLabel: String = "",
    pendantUrl: String = "",
    officialType: Int? = null,
    vipColor: Boolean = false,
    userLabel: String = "",
    onAvatarClick: (() -> Unit)? = null,
    conversationTarget: BiliPaiNavKey? = null,
) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    var showMenu by remember { mutableStateOf(false) }
    val useGroupedListCards = rememberAppSemanticVisualPolicy().prefersGroupedListCards

    val displayName = InboxUserInfoResolver.resolveDisplayName(
        cached = userInfo,
        session = session
    )
    val displayAvatar = InboxUserInfoResolver.resolveDisplayAvatar(
        cached = userInfo,
        session = session
    )

    val shape = if (useGroupedListCards) AppShapes.container(ContainerLevel.Card) else RectangleShape
    val conversation = conversationTarget?.let { rememberSystemWindowNavigationControl(it, shape, onClick) }
    val returnMotion = conversation?.modifier ?: rememberSystemWindowControlNeighborModifier()
    AppSurface(
        modifier = Modifier
            .fillMaxWidth()
            .appCombinedClickable(
                onClick = appActionWithFeedback(conversation?.onClick ?: onClick),
                onLongClick = { showMenu = true },
            )
            .messageSecondaryClick { showMenu = true }
            .padding(horizontal = if (useGroupedListCards) 12.dp else 0.dp, vertical = if (useGroupedListCards) 3.dp else 0.dp)
            .then(returnMotion),
        shape = shape,
        color = when {
            useGroupedListCards && session.top_ts > 0 -> AppSurfaceTokens.secondaryContainer().copy(alpha = 0.55f)
            useGroupedListCards -> AppSurfaceTokens.surfaceContainer()
            session.top_ts > 0 -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
            else -> Color.Transparent
        }
    ) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = if (useGroupedListCards) 10.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box {
            Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                val hasPendant = pendantUrl.isNotBlank()
                PageAwareAsyncImage(
                    model = displayAvatar,
                    contentDescription = stringResource(R.string.pm_msg_avatar),
                    modifier = Modifier
                        .fillMaxSize(if (hasPendant) 0.72f else 1f)
                        .clip(CircleShape)
                        .then(if (onAvatarClick != null) Modifier.appActionClickable(onClick = onAvatarClick) else Modifier)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentScale = ContentScale.Crop
                )
                if (hasPendant) {
                    PageAwareAsyncImage(
                        model = pendantUrl,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )
                }
                UserAvatarCornerMarkBadge(
                    mark = resolveUserAvatarCornerMark(officialType, if (vipColor) 1 else 0, session.live_status == 1),
                    modifier = Modifier.align(Alignment.BottomEnd),
                    badgeSize = 14.dp,
                )
            }

            if (session.is_dnd != 1 && (session.unread_count > 0 || unreadDot || unreadLabel.isNotBlank())) {
                val badgeText = when {
                    unreadLabel.isNotBlank() -> unreadLabel
                    unreadDot -> "•"
                    session.unread_count > 99 -> "99+"
                    else -> session.unread_count.toString()
                }
                MessageUnreadBadge(
                    text = badgeText,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(
                            x = if (badgeText == "•") 4.dp else 2.dp,
                            y = if (badgeText == "•") (-4).dp else (-2).dp
                        ),
                    isDot = badgeText == "•"
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppText(
                    text = displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = if (vipColor) com.android.purebilibili.core.ui.components.userVipPink() else Color.Unspecified,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )

                if (userLabel.isNotBlank()) {
                    Spacer(modifier = Modifier.width(AppSpacingTokens.ExtraSmall))
                    AppText(
                        text = userLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(),
                        maxLines = 1,
                        modifier = Modifier
                            .background(
                                AppContentColors.secondaryText().copy(alpha = 0.08f),
                                AppShapes.container(ContainerLevel.Tag)
                            )
                            .padding(horizontal = AppSpacingTokens.ExtraSmall, vertical = 1.dp)
                    )
                }

                if (session.top_ts > 0) {
                    Spacer(modifier = Modifier.width(AppSpacingTokens.ExtraSmall))
                    AppText(
                        text = stringResource(R.string.pm_msg_pinned_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.accent(),
                        modifier = Modifier
                            .background(
                                AppContentColors.accent().copy(alpha = 0.1f),
                                AppShapes.container(ContainerLevel.Tag)
                            )
                            .padding(horizontal = AppSpacingTokens.ExtraSmall, vertical = 1.dp)
                    )
                }

                if (session.live_status == 1) {
                    Spacer(modifier = Modifier.width(4.dp))
                    MessageSmallFlag(text = stringResource(R.string.pm_msg_live_badge))
                }
                if (session.is_dnd == 1) {
                    Spacer(modifier = Modifier.width(4.dp))
                    MessageSmallFlag(text = stringResource(R.string.pm_msg_dnd_badge))
                }

                if (session.is_intercept == 1) {
                    Spacer(modifier = Modifier.width(4.dp))
                    MessageSmallFlag(text = stringResource(R.string.pm_msg_intercepted_badge))
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            AppText(
                text = MessagePreviewParser.parseSessionPreview(
                    content = session.last_msg?.content,
                    msgType = session.last_msg?.msg_type ?: 1
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = AppContentColors.secondaryText(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Column(horizontalAlignment = Alignment.End) {
            AppText(
                text = com.android.purebilibili.core.util.LocalizedFormatUtils.formatPublishTime(lfmtContext, session.last_msg?.timestamp ?: 0),
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText()
            )


        }
    }
    }
    if (showMenu) MessageActionDialog(
        actions = buildList {
            add(MessageAction(stringResource(if (session.top_ts > 0) R.string.pm_msg_unpin_chat else R.string.pm_msg_pinned_badge), onToggleTop))
            if (isPrivate) {
                if (session.unread_count > 0 || unreadDot || unreadLabel.isNotBlank()) add(MessageAction(stringResource(R.string.pm_msg_mark_read), onMarkRead))
                add(MessageAction(stringResource(if (session.is_dnd == 1) R.string.pm_msg_dnd_off else R.string.pm_msg_dnd_on), onToggleDnd))
                add(MessageAction(stringResource(R.string.common_delete), onRemove))
            }
        },
        onDismiss = { showMenu = false },
    )

}

@Composable
private fun MessageSmallFlag(text: String) {
    AppText(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = AppContentColors.accent(),
        modifier = Modifier
            .background(
                AppContentColors.accent().copy(alpha = 0.1f),
                AppShapes.container(ContainerLevel.Tag)
            )
            .padding(horizontal = AppSpacingTokens.ExtraSmall, vertical = 1.dp)
    )
}

