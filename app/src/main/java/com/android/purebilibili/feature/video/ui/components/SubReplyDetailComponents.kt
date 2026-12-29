package com.android.purebilibili.feature.video.ui.components

import android.os.Build
import com.android.purebilibili.app.StatusBarScrollableContent
import com.android.purebilibili.core.ui.appScrollDrivenBottomHairline
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.draw.clip
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.blur.LocalAppLowBlurBudgetForced
import com.android.purebilibili.core.ui.motion.AppMotionEasing
import kotlinx.coroutines.launch
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import com.android.purebilibili.core.ui.AdaptivePullToRefreshBox
import com.android.purebilibili.core.ui.animation.MaybeDissolvableVideoCard
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.data.model.response.ReplyItem
import com.android.purebilibili.feature.dynamic.components.ImagePreviewSourceAnchor
import com.android.purebilibili.feature.dynamic.components.ImagePreviewTextContent
import com.android.purebilibili.feature.video.viewmodel.CommentUiState
import com.android.purebilibili.feature.video.viewmodel.SubReplySortMode
import com.android.purebilibili.feature.video.viewmodel.SubReplyUiState
import com.android.purebilibili.feature.video.viewmodel.resolveVideoCommentSkeletonSlotCount
import kotlinx.coroutines.delay
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppStatusPillBus

const val SUB_REPLY_DETAIL_HEADER_TAG = "subreply_detail_header"
const val SUB_REPLY_DETAIL_CLOSE_TAG = "subreply_detail_close"
const val SUB_REPLY_DETAIL_ROOT_TAG = "subreply_detail_root"
const val SUB_REPLY_DETAIL_LIST_TAG = "subreply_detail_reply_list"
const val SUB_REPLY_DETAIL_SECTION_TAG = "subreply_detail_section"
const val SUB_REPLY_DETAIL_STYLE_TOGGLE_TAG = "subreply_detail_style_toggle"
const val SUB_REPLY_DETAIL_SORT_TAG = "subreply_detail_sort"
const val SUB_REPLY_DETAIL_CONVERSATION_TAG_PREFIX = "subreply_detail_conversation_"
const val SUB_REPLY_DETAIL_ITEM_TAG_PREFIX = "subreply_detail_item_"

const val SUB_REPLY_DETAIL_PARTIAL_TAG = "subreply_detail_partial"

internal data class SubReplyDetailLayoutPolicy(
    val listBottomPaddingDp: Int,
    val headerVerticalPaddingDp: Int,
    val sectionVerticalPaddingDp: Int,
    val sectionDividerThicknessDp: Int,
)


internal data class SubReplyDetailListScrollResetKey(
    val rootReplyId: Long,
    val conversationMode: Boolean,
    val firstConversationReplyId: Long?
)

internal data class SubReplyDetailSavedScrollPosition(
    val index: Int,
    val scrollOffset: Int,
)

internal enum class SubReplyDetailScrollRestoreAction {
    KEEP_POSITION,
    SCROLL_TO_TOP,
    RESTORE_SAVED,
}

internal fun resolveSubReplyDetailScrollRestoreAction(
    previousConversationMode: Boolean?,
    currentConversationMode: Boolean,
    hasSavedPosition: Boolean,
    sortChanged: Boolean = false,
): SubReplyDetailScrollRestoreAction {
    if (sortChanged) return SubReplyDetailScrollRestoreAction.SCROLL_TO_TOP
    if (previousConversationMode == null || previousConversationMode == currentConversationMode) {
        return SubReplyDetailScrollRestoreAction.KEEP_POSITION
    }
    if (previousConversationMode == true && !currentConversationMode && hasSavedPosition) {
        return SubReplyDetailScrollRestoreAction.RESTORE_SAVED
    }
    return SubReplyDetailScrollRestoreAction.SCROLL_TO_TOP
}

internal fun shouldSaveSubReplyDetailScrollBeforeConversationEnter(
    previousConversationMode: Boolean?,
    currentConversationMode: Boolean,
): Boolean {
    return previousConversationMode == false && currentConversationMode
}

internal fun resolveSubReplyDetailLayoutPolicy(): SubReplyDetailLayoutPolicy {
    return SubReplyDetailLayoutPolicy(
        listBottomPaddingDp = 8,
        headerVerticalPaddingDp = 0,
        sectionVerticalPaddingDp = 0,
        sectionDividerThicknessDp = 6,
    )
}


internal fun resolveSubReplyDetailSectionTitle(
    replyCount: Int,
    loadedReplyCount: Int = replyCount,
    showLoadedReplyCount: Boolean = false,
): String {
    val total = replyCount.coerceAtLeast(0)
    val loaded = loadedReplyCount.coerceAtLeast(0)
    return if (showLoadedReplyCount && total > loaded) {
        com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_related_replies_loaded_fmt, total, loaded) ?: "相关回复共${total}条（已加载${loaded}条）"
    } else {
        com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_related_replies_fmt, total) ?: "相关回复共${total}条"
    }
}

internal fun resolveLazyListCanScrollForward(
    lastVisibleIndex: Int,
    lastVisibleEndOffset: Int,
    totalItemsCount: Int,
    viewportEndOffset: Int
): Boolean {
    if (totalItemsCount <= 0 || lastVisibleIndex < 0) return false
    if (lastVisibleIndex < totalItemsCount - 1) return true
    return lastVisibleEndOffset > viewportEndOffset
}

internal fun shouldLoadMoreSubReplyList(
    lastVisibleIndex: Int,
    totalItemsCount: Int,
    isLoading: Boolean,
    isEnd: Boolean,
    prefetchThreshold: Int = 2
): Boolean {
    if (isLoading || isEnd || totalItemsCount <= 0 || lastVisibleIndex < 0) return false
    val triggerIndex = (totalItemsCount - 1 - prefetchThreshold).coerceAtLeast(0)
    return lastVisibleIndex >= triggerIndex
}

internal fun shouldPrefetchSubRepliesWhenListNotScrollable(
    isLoading: Boolean,
    isEnd: Boolean,
    canScrollForward: Boolean
): Boolean {
    if (isLoading || isEnd) return false
    return !canScrollForward
}

internal fun shouldShowSubReplyManualLoadMore(
    isLoading: Boolean,
    isEnd: Boolean
): Boolean {
    if (isLoading || isEnd) return false
    return true
}

internal fun resolveSubReplyDetailDisplayCount(
    rootReply: ReplyItem?,
    loadedReplyCount: Int,
    remoteReplyCount: Int = 0
): Int {
    return maxOf(
        rootReply?.let(::resolveReplyThreadCount) ?: 0,
        remoteReplyCount,
        loadedReplyCount
    ).coerceAtLeast(0)
}

internal fun resolveSubReplyConversationSectionTitle(replyCount: Int): String {
    return com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_conversation_count_fmt, replyCount.coerceAtLeast(0)) ?: "对话共${replyCount.coerceAtLeast(0)}条"
}


internal fun shouldShowSubReplyConversationAction(item: ReplyItem): Boolean {
    return item.root > 0L && item.dialog > 0L && item.parent != item.root
}

internal fun shouldRenderSubReplyConversationAction(
    item: ReplyItem,
    hasConversationHandler: Boolean
): Boolean {
    return hasConversationHandler && shouldShowSubReplyConversationAction(item)
}

internal fun resolveSubReplyConversationItems(
    anchorReply: ReplyItem,
    subReplies: List<ReplyItem>
): List<ReplyItem> {
    val dialogId = anchorReply.dialog
    val parentId = anchorReply.parent
    val anchorId = anchorReply.rpid
    val filtered = subReplies.filter { candidate ->
        candidate.rpid == anchorId ||
            (dialogId > 0 && (
                candidate.dialog == dialogId ||
                    candidate.rpid == dialogId ||
                    candidate.parent == dialogId
                )) ||
            (parentId > 0 && (
                candidate.rpid == parentId ||
                    candidate.parent == parentId
                ))
    }
    return filtered.ifEmpty { listOf(anchorReply) }.distinctBy { it.rpid }
}

internal fun resolveSubReplyDetailListScrollResetKey(
    rootReplyId: Long,
    effectiveConversationMode: Boolean,
    visibleReplies: List<ReplyItem>
): SubReplyDetailListScrollResetKey {
    return SubReplyDetailListScrollResetKey(
        rootReplyId = rootReplyId,
        conversationMode = effectiveConversationMode,
        firstConversationReplyId = if (effectiveConversationMode) {
            visibleReplies.firstOrNull()?.rpid
        } else {
            null
        }
    )
}

internal fun resolveSubReplyTargetListIndex(
    rootReplyId: Long,
    visibleReplies: List<ReplyItem>,
    targetReplyId: Long,
    threadRows: List<SubReplyThreadRow> = emptyList(),
): Int? {
    if (targetReplyId <= 0L) return null
    if (targetReplyId == rootReplyId) return 0
    val replyIndex = if (threadRows.isEmpty()) {
        visibleReplies.indexOfFirst { it.rpid == targetReplyId }
    } else {
        threadRows.indexOfFirst { it.replyId == targetReplyId }
    }
    return replyIndex.takeIf { it >= 0 }?.plus(1)
}


@Composable
internal fun SubReplyInitialContent(
    isLoading: Boolean,
    error: String?,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val appearance = rememberVideoCommentAppearance()
    Column(modifier.fillMaxSize().background(appearance.panelColor)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppText(
                text = stringResource(R.string.w10v_comment_detail),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.weight(1f),
            )
            AppIconButton(onClick = onDismiss, modifier = Modifier.testTag(SUB_REPLY_DETAIL_CLOSE_TAG)) {
                AppIcon(Icons.Outlined.Close, contentDescription = stringResource(R.string.w10v_close_comment_detail))
            }
        }
        AppHorizontalDivider(thickness = 0.5.dp, color = appearance.dividerColor)
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            if (isLoading) {
                AdaptiveLoadingIndicator()
            } else {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AppText(
                        text = error ?: stringResource(R.string.w10v_replies_load_failed),
                        textAlign = TextAlign.Center,
                        color = appearance.secondaryTextColor,
                    )
                    AppTextButton(onClick = onRetry) { AppText(stringResource(R.string.w10v_retry)) }
                }
            }
        }
    }
}

@Composable
internal fun VideoInlineSubReplyDetailContent(
    state: SubReplyUiState,
    commentState: CommentUiState,
    emoteMap: Map<String, String>,
    maxTimestampMs: Long?,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit,
    onSortModeChange: (SubReplySortMode) -> Unit,
    onDismiss: () -> Unit,
    onRootCommentClick: () -> Unit,
    onTimestampClick: ((Long) -> Unit)?,
    onImagePreview: ((List<String>, Int, ImagePreviewSourceAnchor?, ImagePreviewTextContent?) -> Unit)?,
    onReplyClick: (ReplyItem) -> Unit,
    onConversationClick: (ReplyItem) -> Unit,
    onConversationBack: () -> Unit,
    onDissolveStart: (Long) -> Unit,
    onDeleteComment: (Long) -> Unit,
    onCheckCommentFraud: (ReplyItem) -> Unit = {},
    onCommentLike: (Long) -> Unit,
    onCommentHate: (Long) -> Unit,
    onReportComment: (Long, Int) -> Unit,
    onToggleTopComment: (ReplyItem) -> Unit = {},
    onUrlClick: (String) -> Unit,
    showIdentityDecorations: Boolean,
    onAvatarClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rootReply = state.rootReply
    if (!state.visible) return
    com.android.purebilibili.core.ui.LocalNavigationBackHandler(enabled = true) {
        onDismiss()
    }
    if (rootReply == null && state.items.isEmpty()) {
        SubReplyInitialContent(
            isLoading = state.isLoading,
            error = state.error,
            onRetry = onRefresh,
            onDismiss = onDismiss,
            modifier = modifier,
        )
        return
    }

    // Inline hosts replace the main list directly, unlike window sheets and the
    // portrait overlay host. Give this panel its own full-height bottom-up entry.
    val motion = com.android.purebilibili.core.ui.rememberAppBottomSheetMotion()
    val motionEnabled = !motion.reducedMotion &&
        com.android.purebilibili.core.ui.LocalAppThemeConfig.current.uiEntranceAnimationEnabled
    val entranceProgress = remember(state.threadRootId) {
        Animatable(if (motionEnabled) 1f else 0f)
    }
    LaunchedEffect(state.threadRootId, motionEnabled) {
        if (motionEnabled) {
            entranceProgress.animateTo(0f, animationSpec = motion.dragSettleSpec)
        } else {
            entranceProgress.snapTo(0f)
        }
    }


    SubReplyDetailContent(
        rootReply = rootReply,
        subReplies = state.items,
        sortMode = state.sortMode,
        error = state.error,
        onSortModeChange = onSortModeChange,
        remoteReplyCount = state.totalCount,
        isLoading = state.isLoading,
        isRefreshing = state.isRefreshing,
        isEnd = state.isEnd,
        paginationPage = state.page,
        emoteMap = emoteMap,
        onLoadMore = onLoadMore,
        onRefresh = onRefresh,
        onDismiss = onDismiss,
        applyStatusBarPadding = false,
        onRootCommentClick = onRootCommentClick,
        onTimestampClick = onTimestampClick,
        upMid = state.upMid.takeIf { it > 0L } ?: commentState.upMid,
        showUpFlag = commentState.showUpFlag,
        onImagePreview = onImagePreview,
        onReplyClick = onReplyClick,
        onConversationClick = onConversationClick,
        onConversationBack = onConversationBack,
        isConversationMode = state.conversationAnchor != null,
        conversationAnchorId = state.conversationAnchor?.rpid ?: 0L,
        dissolvingIds = state.dissolvingIds,
        currentMid = commentState.currentMid,
        onDissolveStart = onDissolveStart,
        onDeleteComment = onDeleteComment,
        onCheckCommentFraud = onCheckCommentFraud,
        onCommentLike = onCommentLike,
        onCommentHate = onCommentHate,
        onReportComment = onReportComment,
        onToggleTopComment = onToggleTopComment,
        pinnedReplyIds = commentState.pinnedReplyIds,
        menuCallbacks = ReplyMenuCallbacks(
            onReport = { reply, reason -> onReportComment(reply.rpid, reason) },
            onCheckFraud = onCheckCommentFraud,
            onToggleTop = onToggleTopComment,
        ),
        likedComments = commentState.likedComments,
        hatedComments = commentState.hatedComments,
        onUrlClick = onUrlClick,
        showIdentityDecorations = showIdentityDecorations,
        onAvatarClick = onAvatarClick,
        maxTimestampMs = maxTimestampMs,
        targetReplyId = state.targetReplyId,
        modifier = modifier.graphicsLayer {
            translationY = size.height * entranceProgress.value.coerceIn(0f, 1f)
        },
    )
}

private data class SubReplyDetailPage(
    val key: Triple<Long, Boolean, Long>,
    val rootReply: ReplyItem?,
    val replies: List<ReplyItem>,
    val threadRows: List<SubReplyThreadRow>,
    val connectsRoot: Boolean,
    val collapsedBranches: Set<Long>,
    val conversationMode: Boolean,
    val listState: LazyListState,
    val isRefreshing: Boolean,
    val isLoading: Boolean,
    val isEnd: Boolean,
    val error: String?,
    val showManualLoadMore: Boolean,
    val replyDisplayCount: Int,
    val sortMode: SubReplySortMode,
)

private class SubReplyPagingViewport(var page: Int)

private fun preserveSubReplyPagingAnchor(
    listState: LazyListState,
    visibleRows: List<SubReplyThreadRow>,
    allRows: List<SubReplyThreadRow>,
    collapsedBranches: Set<Long>,
) {
    val firstIndex = listState.firstVisibleItemIndex
    if (firstIndex == 0) return
    val layoutInfo = listState.layoutInfo
    val firstReplyId = layoutInfo.visibleItemsInfo.firstOrNull { it.index == firstIndex }?.key as? Long
        ?: return
    // A late parent can move a reply outside LazyColumn's nearby key lookup window.
    val newIndex = visibleRows.indexOfFirst { it.replyId == firstReplyId } + 1
    if (newIndex > 0) {
        if (newIndex != firstIndex) {
            listState.requestScrollToItem(newIndex, listState.firstVisibleItemScrollOffset)
        }
        return
    }

    // A newly attached reply can be hidden by a branch the reader already collapsed.
    val visibleBranch = allRows.collapsedBranchesHiding(firstReplyId, collapsedBranches).firstOrNull()
    val branchIndex = visibleRows.indexOfFirst { it.replyId == visibleBranch } + 1
    if (branchIndex > 0) listState.requestScrollToItem(branchIndex)
}

@Composable
internal fun SubReplyDetailContent(
    rootReply: ReplyItem?,
    subReplies: List<ReplyItem>,
    sortMode: SubReplySortMode,
    error: String?,
    isLoading: Boolean,
    isRefreshing: Boolean = false,
    isEnd: Boolean,
    emoteMap: Map<String, String>,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit,
    onSortModeChange: (SubReplySortMode) -> Unit,
    onDismiss: () -> Unit,
    applyStatusBarPadding: Boolean = false,
    onRootCommentClick: (() -> Unit)? = null,
    onTimestampClick: ((Long) -> Unit)? = null,
    upMid: Long = 0,
    showUpFlag: Boolean = false,
    onImagePreview: ((List<String>, Int, ImagePreviewSourceAnchor?, ImagePreviewTextContent?) -> Unit)? = null,
    onReplyClick: ((ReplyItem) -> Unit)? = null,
    onConversationClick: ((ReplyItem) -> Unit)? = null,
    onConversationBack: (() -> Unit)? = null,
    isConversationMode: Boolean = false,
    conversationAnchorId: Long = 0L,
    dissolvingIds: Set<Long> = emptySet(),
    currentMid: Long = 0,
    onDissolveStart: ((Long) -> Unit)? = null,
    onDeleteComment: ((Long) -> Unit)? = null,
    onCheckCommentFraud: ((ReplyItem) -> Unit)? = null,
    onCommentLike: ((Long) -> Unit)? = null,
    onCommentHate: ((Long) -> Unit)? = null,
    onReportComment: ((Long, Int) -> Unit)? = null,
    onToggleTopComment: ((ReplyItem) -> Unit)? = null,
    pinnedReplyIds: Set<Long> = emptySet(),
    menuCallbacks: ReplyMenuCallbacks? = null,
    likedComments: Set<Long> = emptySet(),
    hatedComments: Set<Long> = emptySet(),
    onUrlClick: ((String) -> Unit)? = null,
    showIdentityDecorations: Boolean = true,
    onAvatarClick: ((String) -> Unit)? = null,
    maxTimestampMs: Long? = null,
    remoteReplyCount: Int = 0,
    targetReplyId: Long = 0,
    headerDragModifier: Modifier = Modifier,
    // 嵌入楼中楼的列表先还原播放器，再将剩余下拉交给刷新和拖拽关闭；窗口弹层保持默认。
    listModifier: Modifier = Modifier,
    modifier: Modifier = Modifier,
    paginationPage: Int = 1,
    statusBarScrollEnabled: Boolean = true,
) {
    val layoutPolicy = remember {
        resolveSubReplyDetailLayoutPolicy()
    }
    val appearance = rememberVideoCommentAppearance()
    // 首屏骨架按视口高度铺够槽位：少铺会让列表在数据到达时被撑长、整体跳一下。
    val commentSkeletonSlotCount = resolveVideoCommentSkeletonSlotCount(
        LocalConfiguration.current.screenHeightDp
    )
    val context = LocalContext.current
    val threadRootId = rootReply?.rpid?.takeIf { it > 0L }
        ?: subReplies.firstOrNull { it.root > 0L }?.root ?: 0L
    val showLoadedReplyCount by SettingsManager.getSubReplyLoadedCountEnabled(context)
        .collectAsStateWithLifecycle(initialValue = false)
    val threadedRepliesEnabled by remember(context) { SettingsManager.getSubReplyThreadedEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = false)
    val styleMorphScope = rememberCoroutineScope()
    val styleMorphState = rememberSubReplyStyleMorphState(targetThreaded = threadedRepliesEnabled)
    val lowBlurBudgetForced = LocalAppLowBlurBudgetForced.current
    val avatarPushEnabled = rememberCommentAvatarPushEnabled()
    var wasRefreshing by remember(threadRootId) { mutableStateOf(false) }
    LaunchedEffect(isRefreshing, error) {
        if (wasRefreshing && !isRefreshing && error != null) {
            AppStatusPillBus.showOrToast(context, error)
        }
        wasRefreshing = isRefreshing
    }
    var highlightedTargetId by remember(threadRootId) { mutableLongStateOf(0L) }
    var targetReplyHandled by rememberSaveable(threadRootId, targetReplyId) { mutableStateOf(false) }
    var targetReplyMissing by rememberSaveable(threadRootId, targetReplyId) { mutableStateOf(false) }
    LaunchedEffect(highlightedTargetId) {
        if (highlightedTargetId <= 0L) return@LaunchedEffect
        delay(1_400)
        highlightedTargetId = 0L
    }
    var conversationAnchor by remember(threadRootId) { mutableStateOf<ReplyItem?>(null) }
    // 与 LazyListState 一起恢复，避免重建后用首次进场逻辑覆盖已保存的位置。
    var previousConversationMode by rememberSaveable(threadRootId) { mutableStateOf<Boolean?>(null) }
    var previousSortMode by rememberSaveable(threadRootId) { mutableIntStateOf(sortMode.apiMode) }
    var savedListIndex by rememberSaveable(threadRootId) { mutableIntStateOf(-1) }
    var savedListOffset by rememberSaveable(threadRootId) { mutableIntStateOf(0) }
    val savedListScroll = if (savedListIndex >= 0) {
        SubReplyDetailSavedScrollPosition(savedListIndex, savedListOffset)
    } else null
    val visibleReplies = remember(subReplies, conversationAnchor, isConversationMode) {
        val anchor = conversationAnchor
        if (anchor == null || isConversationMode) {
            subReplies
        } else {
            resolveSubReplyConversationItems(
                anchorReply = anchor,
                subReplies = subReplies
            )
        }
    }
    val localConversationMode = conversationAnchor != null
    val effectiveConversationMode = isConversationMode || localConversationMode
    val activeConversationId = conversationAnchor?.rpid ?: conversationAnchorId
    val showThreadedReplies = styleMorphState.displayedThreaded && rootReply != null && !effectiveConversationMode
    val threadConnectorColor = remember(appearance) { appearance.resolveThreadConnectorColor() }
    var collapsedBranches by remember(threadRootId, rootReply?.oid, targetReplyId) {
        mutableStateOf(emptySet<Long>())
    }
    val threadRows = if (showThreadedReplies) {
        // 内容更新可复用结构，父子关系或列表顺序变化时重新计算连线。
        val threadLinks = remember(visibleReplies) { visibleReplies.subReplyThreadLinks() }
        remember(threadRootId, threadLinks) { buildSubReplyThreadRows(threadRootId, threadLinks) }
    } else {
        emptyList()
    }
    val hidingTarget = remember(threadRows, targetReplyId, targetReplyHandled, collapsedBranches) {
        if (targetReplyHandled) emptySet()
        else threadRows.collapsedBranchesHiding(targetReplyId, collapsedBranches)
    }
    val displayedCollapsedBranches = remember(collapsedBranches, hidingTarget) { collapsedBranches - hidingTarget }
    val displayedThreadRows = remember(threadRows, displayedCollapsedBranches) {
        threadRows.visibleThreadRows(displayedCollapsedBranches)
    }
    val hasHiddenThreadReplies = displayedThreadRows.size < threadRows.size
    val connectsRoot = remember(threadRows) {
        threadRows.any { it.depth == 1 && it.showsParentElbow }
    }
    val allRepliesListState = key(threadRootId) { rememberLazyListState() }
    val conversationListState = key(threadRootId, activeConversationId) { rememberLazyListState() }
    // Keep separate states: the outgoing list must not jump when the next level resets.
    val listState = if (effectiveConversationMode) conversationListState else allRepliesListState
    val pagingViewport = remember(listState, sortMode) { SubReplyPagingViewport(paginationPage) }
    SideEffect {
        val pageAppended = paginationPage > pagingViewport.page
        pagingViewport.page = paginationPage
        if (pageAppended && showThreadedReplies && (targetReplyId <= 0L || targetReplyHandled)) {
            preserveSubReplyPagingAnchor(listState, displayedThreadRows, threadRows, displayedCollapsedBranches)
        }
    }
    StatusBarScrollableContent(listState, enabled = statusBarScrollEnabled, overlay = true)
    val detailReplyDisplayCount = remember(rootReply, subReplies.size, remoteReplyCount) {
        resolveSubReplyDetailDisplayCount(
            rootReply = rootReply,
            loadedReplyCount = subReplies.size,
            remoteReplyCount = remoteReplyCount
        )
    }
    val listScrollResetKey = remember(
        threadRootId,
        effectiveConversationMode,
        visibleReplies.firstOrNull()?.rpid
    ) {
        resolveSubReplyDetailListScrollResetKey(
            rootReplyId = threadRootId,
            effectiveConversationMode = effectiveConversationMode,
            visibleReplies = visibleReplies
        )
    }
    val captureListScrollForConversation: () -> Unit = {
        savedListIndex = allRepliesListState.firstVisibleItemIndex
        savedListOffset = allRepliesListState.firstVisibleItemScrollOffset
    }
    val canScrollForwardState = remember(listState) {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val lastVisibleItem = layoutInfo.visibleItemsInfo.lastOrNull()
            resolveLazyListCanScrollForward(
                lastVisibleIndex = lastVisibleItem?.index ?: -1,
                lastVisibleEndOffset = (lastVisibleItem?.offset ?: 0) + (lastVisibleItem?.size ?: 0),
                totalItemsCount = layoutInfo.totalItemsCount,
                viewportEndOffset = layoutInfo.viewportEndOffset
            )
        }
    }
    val locatingThreadTarget = targetReplyId > 0L && !targetReplyHandled && !effectiveConversationMode && rootReply != null
    val paginationAllowed = !isLoading && !isRefreshing && !isEnd && error == null &&
        !localConversationMode && !locatingThreadTarget
    val shouldLoadMore by remember(listState, canScrollForwardState, hasHiddenThreadReplies, paginationAllowed) {
        derivedStateOf {
            if (!paginationAllowed) return@derivedStateOf false
            val layoutInfo = listState.layoutInfo
            if (layoutInfo.totalItemsCount == 0) return@derivedStateOf false
            if (hasHiddenThreadReplies) {
                // A collapsed list can keep the footer visible for several page responses.
                !canScrollForwardState.value
            } else {
                shouldLoadMoreSubReplyList(
                    lastVisibleIndex = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1,
                    totalItemsCount = layoutInfo.totalItemsCount,
                    isLoading = false,
                    isEnd = false,
                ) || shouldPrefetchSubRepliesWhenListNotScrollable(
                    isLoading = false,
                    isEnd = false,
                    canScrollForward = canScrollForwardState.value,
                )
            }
        }
    }
    val collapsedPagingTail = if (hasHiddenThreadReplies) {
        displayedThreadRows.size to displayedThreadRows.last().replyId
    } else null
    var lastCollapsedPagingTail by remember(listState, sortMode, displayedCollapsedBranches, isRefreshing) {
        mutableStateOf<Pair<Int, Long>?>(null)
    }
    val showManualLoadMore = remember(
        visibleReplies.size,
        detailReplyDisplayCount,
        isLoading,
        isEnd,
        localConversationMode
    ) {
        !localConversationMode &&
            shouldShowSubReplyManualLoadMore(
                isLoading = isLoading,
                isEnd = isEnd
            )
    }
    LaunchedEffect(listState, shouldLoadMore, paginationPage, visibleReplies.size, collapsedPagingTail) {
        if (shouldLoadMore && (collapsedPagingTail == null || collapsedPagingTail != lastCollapsedPagingTail)) {
            lastCollapsedPagingTail = collapsedPagingTail
            onLoadMore()
        }
    }
    LaunchedEffect(threadRootId, effectiveConversationMode, activeConversationId, sortMode) {
        val previousMode = previousConversationMode
        val currentMode = listScrollResetKey.conversationMode
        when (
            resolveSubReplyDetailScrollRestoreAction(
                previousConversationMode = previousMode,
                currentConversationMode = currentMode,
                hasSavedPosition = savedListScroll != null,
                sortChanged = previousSortMode != sortMode.apiMode,
            )
        ) {
            SubReplyDetailScrollRestoreAction.KEEP_POSITION -> Unit
            SubReplyDetailScrollRestoreAction.RESTORE_SAVED -> {
                val saved = savedListScroll
                if (saved != null) {
                    listState.scrollToItem(
                        index = saved.index,
                        scrollOffset = saved.scrollOffset,
                    )
                } else {
                    listState.scrollToItem(0)
                }
            }
            SubReplyDetailScrollRestoreAction.SCROLL_TO_TOP -> {
                if (
                    shouldSaveSubReplyDetailScrollBeforeConversationEnter(
                        previousConversationMode = previousMode,
                        currentConversationMode = currentMode,
                    ) && savedListScroll == null
                ) {
                    captureListScrollForConversation()
                }
                listState.scrollToItem(0)
            }
        }
        previousConversationMode = currentMode
        previousSortMode = sortMode.apiMode
    }
    LaunchedEffect(threadRootId, targetReplyId, visibleReplies, displayedThreadRows, isLoading, isEnd, effectiveConversationMode, activeConversationId, rootReply, error, paginationPage) {
        if (targetReplyId <= 0L) {
            highlightedTargetId = 0L
            return@LaunchedEffect
        }
        // This is an entry-time navigation request, not a persistent scroll anchor.
        // Loading/refreshing changes the effect keys but must not replay the jump.
        val locateFallbackTarget = rootReply == null && isConversationMode && activeConversationId == targetReplyId
        if (targetReplyHandled || (effectiveConversationMode && !locateFallbackTarget)) return@LaunchedEffect
        // The retained target is already present while DialogList is loading. Wait for its
        // context before consuming the one-shot jump, otherwise it highlights the placeholder.
        if (locateFallbackTarget && (isLoading || error != null)) return@LaunchedEffect
        val targetIndex = resolveSubReplyTargetListIndex(
            rootReplyId = threadRootId,
            visibleReplies = visibleReplies,
            targetReplyId = targetReplyId,
            threadRows = displayedThreadRows,
        )
        when {
            targetIndex != null -> {
                // Commit the entry jump without a long animation that a page update
                // could cancel after the navigation request has already been consumed.
                listState.scrollToItem(targetIndex)
                collapsedBranches = displayedCollapsedBranches
                targetReplyHandled = true
                highlightedTargetId = targetReplyId
            }
            error == null && !isLoading && !isEnd && rootReply != null -> onLoadMore()
            error == null && !isLoading && isEnd && rootReply != null -> {
                targetReplyHandled = true
                targetReplyMissing = true
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(appearance.panelColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .appScrollDrivenBottomHairline(
                    scrollOffsetPxProvider = {
                        if (listState.firstVisibleItemIndex > 0) 100f
                        else listState.firstVisibleItemScrollOffset.toFloat()
                    },
                )
                .then(if (applyStatusBarPadding) Modifier.statusBarsPadding() else Modifier)
                .padding(
                    start = 16.dp,
                    end = 8.dp,
                    top = layoutPolicy.headerVerticalPaddingDp.dp,
                    bottom = layoutPolicy.headerVerticalPaddingDp.dp
                )
                .then(headerDragModifier)
                .testTag(SUB_REPLY_DETAIL_HEADER_TAG)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CommentCascadingContent(
                        targetState = effectiveConversationMode,
                        contentKey = { it },
                        isDeeper = { it },
                    ) { conversationMode ->
                        AppText(
                            text = stringResource(if (conversationMode) R.string.w10v_conversation_detail else R.string.w10v_comment_detail),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = appearance.primaryTextColor,
                        )
                    }
                    if (rootReply == null && (!isLoading || effectiveConversationMode)) {
                        val partialCd = stringResource(
                            if (effectiveConversationMode) R.string.w10v_subreply_fallback_conv
                            else R.string.w10v_subreply_fallback_target
                        )
                        AppText(
                            text = stringResource(R.string.w10v_partial_results),
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .testTag(SUB_REPLY_DETAIL_PARTIAL_TAG)
                                .clearAndSetSemantics {
                                    contentDescription = partialCd
                                },
                            color = appearance.secondaryTextColor,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                AppIconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag(SUB_REPLY_DETAIL_CLOSE_TAG)
                ) {
                    AppIcon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close",
                        tint = appearance.primaryTextColor
                    )
                }
            }
        }
        if (targetReplyMissing && !effectiveConversationMode) {
            AppText(
                text = stringResource(R.string.w10v_target_reply_missing),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                color = appearance.secondaryTextColor,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )
        }

        CommentCascadingContent(
            targetState = SubReplyDetailPage(
                key = Triple(threadRootId, effectiveConversationMode, activeConversationId),
                rootReply = rootReply,
                replies = visibleReplies,
                threadRows = displayedThreadRows,
                connectsRoot = connectsRoot,
                collapsedBranches = displayedCollapsedBranches,
                conversationMode = effectiveConversationMode,
                listState = listState,
                isRefreshing = isRefreshing,
                isLoading = isLoading,
                isEnd = isEnd || localConversationMode,
                error = error,
                showManualLoadMore = showManualLoadMore,
                replyDisplayCount = detailReplyDisplayCount,
                sortMode = sortMode,
            ),
            contentKey = { it.key },
            isDeeper = { it.conversationMode },
            modifier = Modifier.fillMaxWidth().weight(1f),
        ) { page ->
            val pageActive = page.key == Triple(threadRootId, effectiveConversationMode, activeConversationId)
            val rootReply = page.rootReply
            val visibleReplies = page.replies
            val effectiveConversationMode = page.conversationMode
            val listState = page.listState
            val isRefreshing = page.isRefreshing
            val isLoading = page.isLoading
            val isEnd = page.isEnd
            val error = page.error
            val showManualLoadMore = page.showManualLoadMore
            val detailReplyDisplayCount = page.replyDisplayCount
            val sortMode = page.sortMode
            AdaptivePullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val maxThreadIndent = resolveMaxSubReplyThreadIndent(maxWidth)
                    LazyColumn(
                    state = listState,
                    modifier = listModifier
                        .fillMaxSize()
                        .testTag(SUB_REPLY_DETAIL_LIST_TAG),
                    contentPadding = PaddingValues(bottom = layoutPolicy.listBottomPaddingDp.dp)
                ) {
                    item(key = "root_reply") {
                        val threaded = page.threadRows.isNotEmpty()
                        val connectRoot = page.connectsRoot
                        val sectionStartPadding = if (threaded) {
                            resolveReplyItemLayoutPolicy().dividerStartPaddingDp.dp
                        } else {
                            16.dp
                        }
                        if (rootReply != null) {
                            val rootMenuBindings = resolveSubReplyDetailRowBindings(
                                item = rootReply,
                                currentMid = currentMid,
                                upMid = upMid,
                                pinnedReplyIds = pinnedReplyIds,
                                menuCallbacks = menuCallbacks,
                                onReportComment = onReportComment,
                                onCheckCommentFraud = onCheckCommentFraud,
                                onToggleTopComment = onToggleTopComment,
                            )
                            // The page transition owns reveal; avoid resizing the lazy-list anchor again.
                            Box(
                                modifier = Modifier.testTag(SUB_REPLY_DETAIL_ROOT_TAG).then(
                                    if (connectRoot) Modifier.subReplyRootConnector(
                                        color = threadConnectorColor,
                                        startBelowAvatar = true,
                                    ) else Modifier,
                                ),
                            ) {
                                ReplyItemView(
                                    avatarListState = listState.takeIf { avatarPushEnabled && !threaded },
                                    avatarItemKey = "root_reply",
                                    item = rootReply,
                                    isPinned = rootMenuBindings.isPinned,
                                    hideSubPreview = true,
                                    boundAvatarToItem = true,
                                    showIdentityDecorations = showIdentityDecorations,
                                    onClick = {},
                                    onSubClick = { _, _ -> onReplyClick?.invoke(rootReply) },
                                    upMid = upMid,
                                    emoteMap = emoteMap,
                                    showUpFlag = showUpFlag,
                                    onTimestampClick = onTimestampClick,
                                    onImagePreview = onImagePreview,
                                    onReplyClick = { onReplyClick?.invoke(rootReply) },
                                    onDeleteClick = onDeleteComment?.takeIf {
                                        currentMid > 0 && rootReply.mid == currentMid
                                    }?.let { delete -> { delete(rootReply.rpid) } },
                                    onCheckFraudClick = rootMenuBindings.onCheckFraudClick,
                                    onLikeClick = { onCommentLike?.invoke(rootReply.rpid) },
                                    onHateClick = { onCommentHate?.invoke(rootReply.rpid) },
                                    isLiked = rootReply.rpid in likedComments,
                                    isHated = rootReply.rpid in hatedComments,
                                    onUrlClick = onUrlClick,
                                    maxTimestampMs = maxTimestampMs,
                                    onReportClick = rootMenuBindings.onReportClick,
                                    canToggleTop = rootMenuBindings.canToggleTop,
                                    onToggleTopClick = rootMenuBindings.onToggleTopClick,
                                    onAvatarClick = { onAvatarClick?.invoke(it) ?: Unit },
                                )
                            }
                        }
                        Column(
                            modifier = if (connectRoot) Modifier.subReplyRootConnector(threadConnectorColor)
                            else Modifier,
                        ) {
                            AppHorizontalDivider(
                                thickness = layoutPolicy.sectionDividerThicknessDp.dp,
                                color = appearance.sectionDividerColor
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        start = sectionStartPadding,
                                        end = 16.dp,
                                        top = layoutPolicy.sectionVerticalPaddingDp.dp,
                                        bottom = layoutPolicy.sectionVerticalPaddingDp.dp,
                                    )
                                    .testTag(SUB_REPLY_DETAIL_SECTION_TAG),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AppText(
                                    modifier = Modifier.weight(1f),
                                    text = when {
                                        effectiveConversationMode ->
                                            resolveSubReplyConversationSectionTitle(replyCount = visibleReplies.size)
                                        rootReply == null && !isLoading -> stringResource(R.string.w10v_target_reply)
                                        else -> resolveSubReplyDetailSectionTitle(
                                            replyCount = detailReplyDisplayCount,
                                            loadedReplyCount = visibleReplies.size,
                                            showLoadedReplyCount = showLoadedReplyCount,
                                        )
                                    },
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = appearance.primaryTextColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (effectiveConversationMode && rootReply != null) {
                                    AppText(
                                        text = stringResource(R.string.w10v_back_all_replies),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = appearance.sortTint,
                                        modifier = Modifier
                                            .clickable {
                                                if (isConversationMode) {
                                                    onConversationBack?.invoke()
                                                } else {
                                                    conversationAnchor = null
                                                }
                                            }
                                            .sizeIn(minHeight = 48.dp)
                                            .wrapContentHeight()
                                            .padding(horizontal = 4.dp, vertical = 6.dp)
                                    )
                                } else if (rootReply != null) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        SubReplyStyleToggleButton(
                                            threaded = threadedRepliesEnabled,
                                            enabled = !isLoading,
                                            tint = appearance.sortTint,
                                            onToggle = {
                                                val nextThreaded = !threadedRepliesEnabled
                                                styleMorphState.requestAnimatedToggle()
                                                collapsedBranches = emptySet()
                                                styleMorphScope.launch {
                                                    SettingsManager.setSubReplyThreadedEnabled(context, nextThreaded)
                                                }
                                            },
                                        )
                                        Row(
                                            modifier = Modifier
                                                .testTag(SUB_REPLY_DETAIL_SORT_TAG)
                                                .clickable(enabled = !isLoading) { onSortModeChange(sortMode.toggled()) }
                                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                                .padding(horizontal = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            AppIcon(
                                                imageVector = Icons.AutoMirrored.Outlined.Sort,
                                                contentDescription = stringResource(R.string.w10v_switch_subreply_sort),
                                                tint = appearance.sortTint,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            AppText(
                                                text = sortMode.label,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                color = appearance.sortTint
                                            )
                                        }
                                    }
                                }
                            }
                            AppHorizontalDivider(
                                thickness = 0.5.dp,
                                color = appearance.dividerColor
                            )
                        }
                    }

                    items(
                        count = if (page.threadRows.isEmpty()) visibleReplies.size else page.threadRows.size,
                        key = { index -> page.threadRows.getOrNull(index)?.replyId ?: visibleReplies[index].rpid },
                        contentType = { "sub_reply" },
                    ) { index ->
                        val threadRow = page.threadRows.getOrNull(index)
                        val item = visibleReplies[threadRow?.sourceIndex ?: index]
                        val itemMorphModifier = Modifier.subReplyStyleMorphLayer(
                            state = styleMorphState,
                            itemIndex = index,
                            blurEnabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                                !lowBlurBudgetForced.value,
                        )
                        MaybeDissolvableVideoCard(
                            isDissolving = pageActive && item.rpid in dissolvingIds,
                            onDissolveComplete = { if (pageActive) onDeleteComment?.invoke(item.rpid) },
                            cardId = "subreply_detail_${item.rpid}",
                            publishGlobalDissolveState = false,
                            // 树状行共享连续的连接线，分支增减时跟随列表布局一次落位。
                            modifier = (if (threadRow == null) {
                                videoCommentItemModifier(animatePlacement = true).padding(bottom = 1.dp)
                            } else {
                                Modifier
                            }).then(itemMorphModifier),
                        ) {
                            val backgroundColor by animateColorAsState(
                                targetValue = if (item.rpid == highlightedTargetId) {
                                    appearance.accentColor.copy(alpha = 0.14f)
                                } else {
                                    appearance.panelColor
                                },
                                animationSpec = tween(durationMillis = 280),
                                label = "subReplyTargetHighlight",
                            )
                            SubReplyThreadRowContent(
                                row = threadRow,
                                collapsed = item.rpid in page.collapsedBranches,
                                lineColor = threadConnectorColor,
                                actionColor = appearance.actionTint,
                                onToggle = {
                                    collapsedBranches = if (item.rpid in page.collapsedBranches) {
                                        collapsedBranches - item.rpid
                                    } else {
                                        collapsedBranches + item.rpid
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                maxIndent = maxThreadIndent,
                            ) { indent ->
                                val itemMenuBindings = resolveSubReplyDetailRowBindings(
                                    item = item,
                                    currentMid = currentMid,
                                    upMid = upMid,
                                    pinnedReplyIds = pinnedReplyIds,
                                    menuCallbacks = menuCallbacks,
                                    onReportComment = onReportComment,
                                    onCheckCommentFraud = onCheckCommentFraud,
                                    onToggleTopComment = onToggleTopComment,
                                )
                                ReplyItemView(
                                    modifier = Modifier
                                        .padding(start = indent)
                                        .testTag("$SUB_REPLY_DETAIL_ITEM_TAG_PREFIX${item.rpid}"),
                                    // 树状连线以头像为锚，子回复头像固定在行内。
                                    avatarListState = listState.takeIf { avatarPushEnabled && threadRow == null },
                                    item = item,
                                    isPinned = itemMenuBindings.isPinned,
                                    containerColor = backgroundColor,
                                    hideSubPreview = true,
                                    showIdentityDecorations = showIdentityDecorations,
                                    onClick = {},
                                    onSubClick = { _, _ -> onReplyClick?.invoke(item) },
                                    upMid = upMid,
                                    emoteMap = emoteMap,
                                    showUpFlag = showUpFlag,
                                    onTimestampClick = onTimestampClick,
                                    onImagePreview = onImagePreview,
                                    onReplyClick = { onReplyClick?.invoke(item) },
                                    onDeleteClick = (onDissolveStart ?: onDeleteComment)?.takeIf {
                                        currentMid > 0 && item.mid == currentMid
                                    }?.let { delete -> { delete(item.rpid) } },
                                    onCheckFraudClick = itemMenuBindings.onCheckFraudClick,
                                    onLikeClick = { onCommentLike?.invoke(item.rpid) },
                                    onHateClick = { onCommentHate?.invoke(item.rpid) },
                                    isLiked = item.rpid in likedComments,
                                    isHated = item.rpid in hatedComments,
                                    onUrlClick = onUrlClick,
                                    maxTimestampMs = maxTimestampMs,
                                    onReportClick = itemMenuBindings.onReportClick,
                                    canToggleTop = itemMenuBindings.canToggleTop,
                                    onToggleTopClick = itemMenuBindings.onToggleTopClick,
                                    onAvatarClick = { onAvatarClick?.invoke(it) ?: Unit },
                                    enableAiFeedback = true,
                                    threadReplyToName = threadRow?.takeIf { it.depth > maxThreadIndent }
                                        ?.parentSourceIndex?.let { visibleReplies[it].member.uname },
                                    threadParentUnavailable = threadRow?.parentUnavailable == true,
                                    onConversationClick = if (shouldRenderSubReplyConversationAction(item, true)) {
                                        {
                                            captureListScrollForConversation()
                                            if (onConversationClick != null) {
                                                onConversationClick(item)
                                            } else {
                                                conversationAnchor = item
                                            }
                                        }
                                    } else null,
                                )
                            }
                        }
                    }

                    if (isLoading && visibleReplies.isEmpty()) {
                        // 骨架拆成多个独立 lazy item（而不是 1 个 item 里塞 4 行）：数据到达时是
                        // 一个槽位换一个槽位，列表锚点不失效，不会整体跳一下。
                        videoCommentSkeletonItems(
                            slotCount = commentSkeletonSlotCount,
                            keyPrefix = "subreply_skeleton_",
                        )
                    }

                    item(key = "footer") {
                        when {
                            error != null && !isLoading -> {
                                AppText(
                                    text = stringResource(R.string.w10v_error_tap_retry_fmt, error),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(onClick = if (rootReply == null && !effectiveConversationMode) onRefresh else onLoadMore)
                                        .sizeIn(minHeight = 48.dp)
                                        .padding(16.dp),
                                    textAlign = TextAlign.Center,
                                    color = appearance.sortTint,
                                )
                            }
                            isLoading && !isRefreshing && visibleReplies.isNotEmpty() -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AdaptiveLoadingIndicator()
                                }
                            }
                            showManualLoadMore -> {
                                AppText(
                                    text = stringResource(R.string.w10v_load_more_replies),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(onClick = onLoadMore)
                                        .padding(horizontal = 16.dp, vertical = 18.dp),
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = appearance.sortTint
                                )
                            }
                            isEnd && !isLoading && !isRefreshing && rootReply != null -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 24.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    AppText(
                                        text = stringResource(R.string.w10v_no_more_replies),
                                        color = appearance.secondaryTextColor,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                    }
                }
                }
            }
        }
    }
}

private fun resolveSubReplyDetailRowBindings(
    item: ReplyItem,
    currentMid: Long,
    upMid: Long,
    pinnedReplyIds: Set<Long>,
    menuCallbacks: ReplyMenuCallbacks?,
    onReportComment: ((Long, Int) -> Unit)?,
    onCheckCommentFraud: ((ReplyItem) -> Unit)?,
    onToggleTopComment: ((ReplyItem) -> Unit)?,
): ResolvedReplyMenuBindings {
    if (menuCallbacks != null) {
        return resolveReplyMenuBindings(
            item = item,
            currentMid = currentMid,
            upMid = upMid,
            pinnedReplyIds = pinnedReplyIds,
            callbacks = menuCallbacks,
        )
    }
    return ResolvedReplyMenuBindings(
        isPinned = item.rpid in pinnedReplyIds,
        onReportClick = onReportComment?.let { report -> { reason -> report(item.rpid, reason) } },
        onCheckFraudClick = if (onCheckCommentFraud != null && currentMid > 0L && resolveReplyMemberMid(item) == currentMid) {
            { onCheckCommentFraud.invoke(item) }
        } else null,
        canToggleTop = onToggleTopComment != null && shouldShowReplyTopAction(
            currentMid = currentMid,
            upMid = upMid,
            item = item,
        ),
        onToggleTopClick = { onToggleTopComment?.invoke(item) },
    )
}

private const val SUB_REPLY_STYLE_MORPH_OUT_MS = 85
private const val SUB_REPLY_STYLE_MORPH_MAX_BLUR_DP = 7.5f
private const val SUB_REPLY_STYLE_MORPH_EXIT_SHIFT_DP = 4f
private const val SUB_REPLY_STYLE_MORPH_ENTER_SHIFT_DP = 7f
private const val SUB_REPLY_STYLE_MORPH_VERTICAL_SHIFT_DP = 2.5f
private const val SUB_REPLY_STYLE_MORPH_STAGGER_STEP = 0.055f
private const val SUB_REPLY_STYLE_MORPH_MAX_STAGGER_INDEX = 5

private val SubReplyStyleMorphExpandSpring = spring(
    dampingRatio = 0.92f,
    stiffness = 360f,
    visibilityThreshold = 0.001f,
)

private class SubReplyStyleMorphState(
    initialThreaded: Boolean,
) {
    var displayedThreaded by mutableStateOf(initialThreaded)
    val morphProgress = Animatable(0f)
    // +1f = 切向树状（向右展开缩进），-1f = 切回经典（向左收拢平铺）
    var targetDirection: Float = if (initialThreaded) 1f else -1f
    // true = 正在柔焦收束离场，false = 正在清晰对焦入场
    var isExitingPhase: Boolean = false
    internal var animateNextChange: Boolean = false

    fun requestAnimatedToggle() {
        animateNextChange = true
    }
}

@Composable
private fun rememberSubReplyStyleMorphState(
    targetThreaded: Boolean,
): SubReplyStyleMorphState {
    val state = remember { SubReplyStyleMorphState(initialThreaded = targetThreaded) }
    val motionAllowed = !LocalSystemReduceMotion.current && LocalComponentMotionEnabled.current
    LaunchedEffect(targetThreaded, motionAllowed) {
        if (state.displayedThreaded == targetThreaded) {
            state.animateNextChange = false
            if (state.morphProgress.value > 0f) {
                state.isExitingPhase = false
                if (motionAllowed) {
                    state.morphProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = SubReplyStyleMorphExpandSpring,
                    )
                } else {
                    state.morphProgress.snapTo(0f)
                }
            }
            return@LaunchedEffect
        }
        val shouldAnimate = state.animateNextChange && motionAllowed
        state.animateNextChange = false
        state.targetDirection = if (targetThreaded) 1f else -1f
        if (!shouldAnimate) {
            state.displayedThreaded = targetThreaded
            state.isExitingPhase = false
            state.morphProgress.snapTo(0f)
            return@LaunchedEffect
        }
        state.isExitingPhase = true
        state.morphProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = SUB_REPLY_STYLE_MORPH_OUT_MS,
                easing = AppMotionEasing.EmphasizedExit,
            ),
        )
        state.displayedThreaded = targetThreaded
        state.isExitingPhase = false
        // 等待新布局完成首帧测量，避免切换帧吃掉弹簧起跑帧导致顿挫。
        withFrameNanos { }
        state.morphProgress.animateTo(
            targetValue = 0f,
            animationSpec = SubReplyStyleMorphExpandSpring,
        )
    }
    return state
}

private class SubReplyStyleBlurCache {
    private var lastRadius = -1f
    private var cachedEffect: BlurEffect? = null

    fun resolve(radiusPx: Float): BlurEffect? {
        if (!radiusPx.isFinite() || radiusPx <= 0.1f) return null
        val quantized = (kotlin.math.round(radiusPx * 2f) / 2f).coerceAtLeast(0.5f)
        if (quantized != lastRadius) {
            lastRadius = quantized
            cachedEffect = BlurEffect(quantized, quantized, TileMode.Clamp)
        }
        return cachedEffect
    }
}

@Composable
private fun Modifier.subReplyStyleMorphLayer(
    state: SubReplyStyleMorphState,
    itemIndex: Int,
    blurEnabled: Boolean,
): Modifier {
    val blurCache = remember { SubReplyStyleBlurCache() }
    val staggerOffset = itemIndex.coerceIn(0, SUB_REPLY_STYLE_MORPH_MAX_STAGGER_INDEX) *
        SUB_REPLY_STYLE_MORPH_STAGGER_STEP
    return graphicsLayer {
        val raw = state.morphProgress.value.coerceIn(0f, 1f)
        if (raw > 0.001f) {
            // 展开阶段对前几条可见项施加极轻级联相位，形成波纹对焦感；收束阶段同步收拢。
            val p = if (state.isExitingPhase || staggerOffset <= 0f) {
                raw
            } else {
                ((raw + staggerOffset * raw) / (1f + staggerOffset)).coerceIn(0f, 1f)
            }
            val dir = state.targetDirection
            // 切向树状：离场向左微退，入场从左向右轻推入槽；切回经典反向。不缩放纵高以保持竖线连续。
            val shiftDp = if (state.isExitingPhase) {
                -dir * SUB_REPLY_STYLE_MORPH_EXIT_SHIFT_DP * p
            } else {
                -dir * SUB_REPLY_STYLE_MORPH_ENTER_SHIFT_DP * p
            }
            translationX = shiftDp * density
            translationY = if (state.isExitingPhase) {
                0f
            } else {
                SUB_REPLY_STYLE_MORPH_VERTICAL_SHIFT_DP * density * p
            }
            // 透明度先于尾段恢复 1f，避免最后几帧文字发灰。
            val alphaProgress = ((p - 0.12f) / 0.88f).coerceIn(0f, 1f)
            alpha = 1f - 0.24f * alphaProgress
            // 光学柔焦使用 SoftClear 曲线：先保留柔焦掩护布局切换，再柔和清焦。
            renderEffect = if (blurEnabled) {
                val blurWeight = AppMotionEasing.SoftClear.transform(p)
                blurCache.resolve(SUB_REPLY_STYLE_MORPH_MAX_BLUR_DP * density * blurWeight)
            } else {
                null
            }
        } else {
            translationX = 0f
            translationY = 0f
            alpha = 1f
            renderEffect = null
        }
    }
}

@Composable
private fun SubReplyStyleToggleButton(
    threaded: Boolean,
    enabled: Boolean,
    tint: Color,
    onToggle: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val motionAllowed = !LocalSystemReduceMotion.current && LocalComponentMotionEnabled.current
    val toggleDescription = stringResource(R.string.sub_reply_style_toggle_desc)
    val currentStyleName = stringResource(
        if (threaded) R.string.sub_reply_style_tree else R.string.sub_reply_style_classic
    )
    Row(
        modifier = Modifier
            .testTag(SUB_REPLY_DETAIL_STYLE_TOGGLE_TAG)
            .clip(RoundedCornerShape(8.dp))
            .semantics(mergeDescendants = true) {
                contentDescription = "$toggleDescription，$currentStyleName"
            }
            .clickable(enabled = enabled, role = Role.Button) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggle()
            }
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        AnimatedContent(
            targetState = threaded,
            transitionSpec = {
                if (!motionAllowed) {
                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                } else {
                    val direction = if (targetState) 1 else -1
                    (fadeIn(tween(180, easing = AppMotionEasing.EmphasizedEnter)) +
                        scaleIn(initialScale = 0.88f, animationSpec = tween(180, easing = AppMotionEasing.EmphasizedEnter)) +
                        slideInVertically(tween(180, easing = AppMotionEasing.EmphasizedEnter)) { direction * it / 4 }) togetherWith
                        (fadeOut(tween(110, easing = AppMotionEasing.EmphasizedExit)) +
                            scaleOut(targetScale = 0.88f, animationSpec = tween(110, easing = AppMotionEasing.EmphasizedExit)) +
                            slideOutVertically(tween(110, easing = AppMotionEasing.EmphasizedExit)) { -direction * it / 4 })
                }
            },
            label = "subReplyStyleToggleContent",
        ) { isThreaded ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                AppIcon(
                    imageVector = if (isThreaded) {
                        ImageVector.vectorResource(R.drawable.ph_tree_structure_24)
                    } else {
                        Icons.AutoMirrored.Outlined.ViewList
                    },
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(16.dp),
                )
                AppText(
                    text = stringResource(
                        if (isThreaded) R.string.sub_reply_style_short_tree
                        else R.string.sub_reply_style_short_classic
                    ),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = tint,
                    maxLines = 1,
                )
            }
        }
    }
}

