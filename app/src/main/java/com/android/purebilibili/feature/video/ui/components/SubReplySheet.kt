package com.android.purebilibili.feature.video.ui.components

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Rect
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.CommentWindowNavigation
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.android.purebilibili.data.model.response.ReplyItem
import com.android.purebilibili.feature.dynamic.components.ImagePreviewTextContent
import com.android.purebilibili.feature.dynamic.components.ImagePreviewSourceAnchor
import com.android.purebilibili.feature.video.viewmodel.SubReplySortMode
import com.android.purebilibili.feature.video.viewmodel.SubReplyUiState

internal fun shouldShowSubReplySheetWindow(
    visible: Boolean,
    navEntryContentVisible: Boolean,
): Boolean = visible && navEntryContentVisible

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubReplySheet(
    state: SubReplyUiState,
    showUpFlag: Boolean = false,
    emoteMap: Map<String, String>,
    onDismiss: () -> Unit,
    onRootCommentClick: (() -> Unit)? = null,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit,
    onSortModeChange: (SubReplySortMode) -> Unit,
    maxHeightFraction: Float = 1f,
    scrimAlpha: Float = 0.32f,
    onTimestampClick: ((Long) -> Unit)? = null,
    onImagePreview: ((List<String>, Int, ImagePreviewSourceAnchor?, ImagePreviewTextContent?) -> Unit)? = null,
    onReplyClick: ((ReplyItem) -> Unit)? = null,
    onConversationClick: ((ReplyItem) -> Unit)? = null,
    onConversationBack: (() -> Unit)? = null,
    // [新增] 删除评论相关
    currentMid: Long = 0,
    onDissolveStart: ((Long) -> Unit)? = null,
    onDeleteComment: ((Long) -> Unit)? = null,
    // [新增] 点赞
    onCommentLike: ((Long) -> Unit)? = null,
    likedComments: Set<Long> = emptySet(),
    onCommentHate: ((Long) -> Unit)? = null,
    hatedComments: Set<Long> = emptySet(),
    onUrlClick: ((String) -> Unit)? = null,
    showIdentityDecorations: Boolean = true,
    onAvatarClick: ((String) -> Unit)? = null,
    pinnedReplyIds: Set<Long> = emptySet(),
    menuCallbacks: ReplyMenuCallbacks? = null,
    onCoveredBlurProgressChange: ((Float) -> Unit)? = null,
    sheetSurfaceModifier: Modifier = Modifier,
) {
    val navEntryContentVisible = top.yukonga.miuix.kmp.nav.core.LocalNavEntryContentVisible.current
    if (shouldShowSubReplySheetWindow(state.visible, navEntryContentVisible)) {
        val rootReply = state.rootReply
        val backState = rememberNavigationEventState(NavigationEventInfo.None)
        val latestPredictiveBackEnabled = rememberUpdatedState(
            com.android.purebilibili.core.ui.LocalPredictiveBackGestureEnabled.current
        )
        val backProgress = remember(backState) { Animatable(0f) }
        LaunchedEffect(backState) {
            snapshotFlow { backState.transitionState }.collectLatest { state ->
                val transition = (state as? NavigationEventTransitionState.InProgress)
                    .takeIf { latestPredictiveBackEnabled.value }
                val target = transition?.latestEvent?.progress ?: 0f
                if (transition != null) {
                    backProgress.snapTo(target)
                } else if (backProgress.value != target) {
                    backProgress.animateTo(target, tween(180))
                }
            }
        }
        val threadDrag = rememberCommentThreadDrag(
            visible = state.visible,
            rootReplyId = state.threadRootId.takeIf { it > 0L },
            onDismiss = onDismiss,
        )
        val latestOnCoveredBlurProgressChange = rememberUpdatedState(onCoveredBlurProgressChange)
        LaunchedEffect(backProgress, threadDrag) {
            snapshotFlow {
                resolveCommentThreadCoveredBlurProgress(
                    maxOf(backProgress.value, threadDrag.revealProgress)
                )
            }.distinctUntilChanged().collect { progress ->
                latestOnCoveredBlurProgressChange.value?.invoke(progress)
            }
        }
        DisposableEffect(Unit) {
            onDispose {
                latestOnCoveredBlurProgressChange.value?.invoke(0f)
            }
        }
        val panelColor = rememberVideoCommentAppearance().panelColor
        val useMiuixSheet = com.android.purebilibili.core.ui.resolveAppModalBottomSheetUsesMiuixWindowHost(
            uiStyle = LocalAppUiStyle.current,
            popupGlassEnabled = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.popupGlassEnabled,
        )
        com.android.purebilibili.core.ui.AppModalBottomSheet(
            onDismissRequest = onDismiss,
            dismissOnBackPress = false,
            // 楼中楼看评论时保持背后视频画面清晰，不触发全窗背景模糊。
            backdropPolicy = com.android.purebilibili.core.ui.AppSheetBackdropPolicy.FORCE_SHARP,
            // 外壳与内容安全区使用同一实色，避免底部露出下层页面材质。
            containerColor = panelColor,
            // 底部安全区由评论面板统一绘制，保留共享弹层与原生材质默认行为。
            windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top),
            // Miuix WindowBottomSheet 内部按 wrapContentHeight + heightIn(max = windowHeight - topInset) 贴底排版；
            // 若在外层 modifier 施加 fillMaxHeight，会把受限面板在全屏高度内垂直居中，导致顶部侵占状态栏且底部露出半个状态栏高度。
            sheetSurfaceModifier = sheetSurfaceModifier
                .then(if (useMiuixSheet) Modifier.fillMaxHeight(maxHeightFraction) else Modifier)
                .background(panelColor)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)),
            modifier = (if (useMiuixSheet) Modifier else Modifier.fillMaxHeight(maxHeightFraction))
                .then(threadDrag.containerModifier)
                .graphicsLayer {
                    translationY = threadDrag.offsetPx.value +
                        resolveCommentThreadPredictiveBackOffsetY(backProgress.value, size.height)
                },
            scrimColor = Color.Black.copy(alpha = scrimAlpha * (1f - threadDrag.revealProgress))
        ) {
            CommentWindowNavigation {
                NavigationBackHandler(
                    state = backState,
                    isBackEnabled = true,
                    onBackCompleted = onDismiss,
                )
                if (rootReply == null && state.items.isEmpty()) {
                    SubReplyInitialContent(
                        isLoading = state.isLoading,
                        error = state.error,
                        onRetry = onRefresh,
                        onDismiss = onDismiss,
                    )
                } else {
                SubReplyDetailContent(
                    headerDragModifier = threadDrag.headerModifier,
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
                    onRootCommentClick = onRootCommentClick,
                    onTimestampClick = onTimestampClick,
                    upMid = state.upMid,
                    showUpFlag = showUpFlag,
                    onImagePreview = onImagePreview,
                    onReplyClick = onReplyClick,
                    onConversationClick = onConversationClick,
                    onConversationBack = onConversationBack,
                    isConversationMode = state.conversationAnchor != null,
                    conversationAnchorId = state.conversationAnchor?.rpid ?: 0L,
                    // [新增] 消散动画相关
                    dissolvingIds = state.dissolvingIds,
                    currentMid = currentMid,
                    onDissolveStart = onDissolveStart,
                    onDeleteComment = onDeleteComment,
                    onCommentLike = onCommentLike,
                    likedComments = likedComments,
                    onCommentHate = onCommentHate,
                    hatedComments = hatedComments,
                    onUrlClick = onUrlClick,
                    showIdentityDecorations = showIdentityDecorations,
                    onAvatarClick = onAvatarClick,
                    pinnedReplyIds = pinnedReplyIds,
                    menuCallbacks = menuCallbacks,
                    targetReplyId = state.targetReplyId
                )
                }
            }
        }
    }
}
