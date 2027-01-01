package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.feature.comment.rememberCommentLikeAction
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.app.StatusBarScrollToTopHandler

import com.android.purebilibili.core.util.animateScrollToTop

import com.android.purebilibili.core.ui.AppContentColors
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import com.android.purebilibili.feature.video.screen.VideoCommentRefreshContainer
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import com.android.purebilibili.core.ui.components.AppIcon
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.ui.components.AppLiquidGlassBackToTopButton
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.AppText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.data.model.response.EmotePackage
import com.android.purebilibili.data.repository.CommentRepository
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.onSizeChanged
import com.android.purebilibili.core.ui.rememberBackToTopButtonEnabled
import com.android.purebilibili.core.ui.rememberAppBottomSheetMotion
import androidx.compose.ui.graphics.graphicsLayer
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.android.purebilibili.core.ui.InteractiveOverlayProgressVisual
import com.android.purebilibili.core.ui.InteractiveOverlaySurfaceType
import com.android.purebilibili.core.ui.resolveInteractiveOverlayProgressVisual
import com.android.purebilibili.data.model.response.ReplyItem
import com.android.purebilibili.feature.dynamic.components.ImagePreviewDialog
import com.android.purebilibili.feature.dynamic.components.ImagePreviewTextContent
import com.android.purebilibili.feature.dynamic.components.ImagePreviewSourceAnchor
import com.android.purebilibili.feature.video.screen.CommentUrlNavigationTarget
import com.android.purebilibili.feature.video.screen.resolveCommentUrlNavigationTarget
import com.android.purebilibili.feature.video.ui.pager.resolveVideoSubReplySheetMaxHeightFraction
import com.android.purebilibili.feature.video.ui.pager.resolveVideoSubReplySheetScrimAlpha
import com.android.purebilibili.feature.video.ui.pager.resolvePortraitCommentVisibilityProgress
import com.android.purebilibili.feature.video.ui.pager.shouldDismissPortraitCommentSheetByDrag
import com.android.purebilibili.feature.video.ui.pager.shouldOpenPortraitCommentReplyComposer
import com.android.purebilibili.feature.video.ui.pager.shouldOpenPortraitCommentThreadDetail
import com.android.purebilibili.feature.video.viewmodel.CommentSortMode
import com.android.purebilibili.feature.video.viewmodel.FullCommentSearchUiState
import com.android.purebilibili.feature.video.viewmodel.VIDEO_COMMENT_TYPE
import com.android.purebilibili.feature.video.viewmodel.VideoCommentViewModel
import com.android.purebilibili.feature.video.viewmodel.commentComposerDraftKey
import com.android.purebilibili.feature.video.viewmodel.resolveVideoCommentSkeletonSlotCount
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.roundToInt
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.AppStatusPillBus

private const val MAIN_COMMENT_SHEET_HEIGHT_FRACTION = 0.60f
private const val MAIN_COMMENT_SHEET_SCRIM_ALPHA = 0.5f

internal enum class VideoCommentSheetHostContent {
    HIDDEN,
    MAIN_LIST,
    THREAD_DETAIL
}

internal fun resolveVideoCommentSheetHostContent(
    mainSheetVisible: Boolean,
    subReplyVisible: Boolean
): VideoCommentSheetHostContent {
    return when {
        subReplyVisible -> VideoCommentSheetHostContent.THREAD_DETAIL
        mainSheetVisible -> VideoCommentSheetHostContent.MAIN_LIST
        else -> VideoCommentSheetHostContent.HIDDEN
    }
}

internal fun resolveVideoCommentSheetHostHeightFraction(
    hostContent: VideoCommentSheetHostContent = VideoCommentSheetHostContent.MAIN_LIST,
    mainSheetVisible: Boolean,
    screenHeightPx: Int = 0,
    topReservedPx: Int = 0
): Float {
    return when (hostContent) {
        VideoCommentSheetHostContent.MAIN_LIST -> MAIN_COMMENT_SHEET_HEIGHT_FRACTION
        VideoCommentSheetHostContent.THREAD_DETAIL -> resolveVideoSubReplySheetMaxHeightFraction(
            screenHeightPx = screenHeightPx,
            topReservedPx = topReservedPx
        )
        VideoCommentSheetHostContent.HIDDEN -> 0f
    }
}

internal fun resolveVideoCommentSheetHostHeightPx(
    hostContent: VideoCommentSheetHostContent,
    hostHeightPx: Int,
    topReservedPx: Int
): Int {
    if (hostHeightPx <= 0) return 0
    return when (hostContent) {
        VideoCommentSheetHostContent.MAIN_LIST ->
            (hostHeightPx * MAIN_COMMENT_SHEET_HEIGHT_FRACTION)
                .roundToInt()
                .coerceIn(0, hostHeightPx)

        VideoCommentSheetHostContent.THREAD_DETAIL -> {
            val heightFraction = resolveVideoSubReplySheetMaxHeightFraction(
                screenHeightPx = hostHeightPx,
                topReservedPx = topReservedPx
            )
            (hostHeightPx * heightFraction)
                .roundToInt()
                .coerceIn(0, hostHeightPx)
        }

        VideoCommentSheetHostContent.HIDDEN -> 0
    }
}

internal fun resolveVideoCommentSheetHostScrimAlpha(
    mainSheetVisible: Boolean
): Float {
    return if (mainSheetVisible) {
        MAIN_COMMENT_SHEET_SCRIM_ALPHA
    } else {
        resolveVideoSubReplySheetScrimAlpha()
    }
}

internal fun shouldApplyVideoCommentThreadStatusBarPadding(
    mainSheetVisible: Boolean,
    topReservedPx: Int = 0
): Boolean {
    return !mainSheetVisible && topReservedPx <= 0
}

internal enum class VideoCommentPredictiveBackTarget {
    CLOSE_CONVERSATION,
    CLOSE_THREAD,
    DISMISS_SHEET
}

internal fun resolveVideoCommentPredictiveBackTarget(
    subReplyVisible: Boolean,
    conversationActive: Boolean
): VideoCommentPredictiveBackTarget {
    return when {
        subReplyVisible && conversationActive -> VideoCommentPredictiveBackTarget.CLOSE_CONVERSATION
        subReplyVisible -> VideoCommentPredictiveBackTarget.CLOSE_THREAD
        else -> VideoCommentPredictiveBackTarget.DISMISS_SHEET
    }
}

internal fun resolveVideoCommentPredictiveBackProgress(
    inProgress: Boolean,
    progress: Float
): Float {
    if (!inProgress) return 0f
    return progress.coerceIn(0f, 1f)
}

internal fun resolveCommentThreadPredictiveBackOffsetY(
    progress: Float,
    heightPx: Float,
): Float = progress.coerceIn(0f, 1f) * heightPx

internal fun resolveCommentThreadCoveredBlurProgress(threadBackProgress: Float): Float {
    val coveredDepth = (1f - threadBackProgress.coerceIn(0f, 1f))
    return coveredDepth * coveredDepth
}

internal fun shouldInitializeVideoCommentSheetHost(
    mainSheetVisible: Boolean,
    forceInitialize: Boolean
): Boolean {
    return mainSheetVisible || forceInitialize
}

internal fun shouldDismissVideoCommentSheetHostOnBackdropTap(
    mainSheetVisible: Boolean
): Boolean {
    return mainSheetVisible
}

internal fun shouldInterceptVideoCommentSheetHostBackdropTap(
    mainSheetVisible: Boolean
): Boolean = mainSheetVisible

internal fun shouldHandleVideoCommentSheetVerticalDrag(
    dragAmountPx: Float,
    currentOffsetPx: Float
): Boolean {
    return dragAmountPx > 0f || currentOffsetPx > 0f
}

internal fun resolveVideoCommentSheetDragTargetOffset(
    currentOffsetPx: Float,
    dragAmountPx: Float
): Float {
    return (currentOffsetPx + dragAmountPx).coerceAtLeast(0f)
}

internal fun resolveVideoCommentSheetDragStartOffset(
    renderedOffsetPx: Float,
    targetOffsetPx: Float
): Float {
    return max(renderedOffsetPx, targetOffsetPx).coerceAtLeast(0f)
}

internal fun resolvePortraitCommentDismissDragTargetOffset(sheetHeightPx: Float): Float {
    return sheetHeightPx.coerceAtLeast(0f)
}

internal fun shouldCompletePortraitCommentDismissDragSettling(
    sheetOffsetPx: Float,
    sheetHeightPx: Float
): Boolean {
    if (sheetHeightPx <= 0f) return true
    return sheetOffsetPx >= sheetHeightPx * 0.98f
}

internal fun resolveVideoCommentSheetDragVisibilityProgress(
    hostContent: VideoCommentSheetHostContent,
    mainSheetVisible: Boolean,
    isDismissDragSettling: Boolean,
    sheetOffsetPx: Float,
    sheetHeightPx: Float,
    hostVisibilityProgress: Float,
    isDragDismissExitPending: Boolean = false
): Float {
    return when {
        (hostContent != VideoCommentSheetHostContent.HIDDEN && mainSheetVisible) ||
            isDismissDragSettling ->
            resolvePortraitCommentVisibilityProgress(
                sheetOffsetPx = sheetOffsetPx,
                sheetHeightPx = sheetHeightPx
            )
        hostContent == VideoCommentSheetHostContent.THREAD_DETAIL &&
            !mainSheetVisible -> 1f
        hostContent == VideoCommentSheetHostContent.HIDDEN && hostVisibilityProgress > 0f ->
            if (isDragDismissExitPending) {
                0f
            } else {
                hostVisibilityProgress.coerceIn(0f, 1f)
            }
        else -> 0f
    }
}

internal fun resolveVideoCommentSheetPresentationProgress(
    hostVisibilityProgress: Float,
    dragVisibilityProgress: Float,
    preferDragProgress: Boolean = false,
    predictiveBackProgress: Float = 0f,
): Float {
    val hostProgress = hostVisibilityProgress.coerceIn(0f, 1f)
    val dragProgress = dragVisibilityProgress.coerceIn(0f, 1f)
    val presentationProgress = when {
        preferDragProgress -> dragProgress
        dragProgress <= 0.001f -> 0f
        // 关闭评论区时 drag 会跟随 host 淡出；避免 host * host 造成视频缩放回弹。
        dragProgress + 0.001f >= hostProgress -> hostProgress
        else -> (hostProgress * dragProgress).coerceIn(0f, 1f)
    }
    return presentationProgress * (1f - predictiveBackProgress.coerceIn(0f, 1f))
}

internal fun resolveVideoCommentSheetHostOverlayVisual(
    mainSheetVisible: Boolean,
    presentationProgress: Float,
    maxScrimAlphaOverride: Float? = null
): InteractiveOverlayProgressVisual {
    return resolveInteractiveOverlayProgressVisual(
        presentationProgress = presentationProgress,
        surfaceType = InteractiveOverlaySurfaceType.BOTTOM_SHEET,
        blurActive = mainSheetVisible,
        maxScrimAlpha = maxScrimAlphaOverride
            ?: resolveVideoCommentSheetHostScrimAlpha(mainSheetVisible)
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalAnimationApi::class)
@Composable
fun VideoCommentSheetHost(
    mainSheetVisible: Boolean,
    /** 从横屏恢复时跳过进场动画，避免重新播放滑入和模糊渐入。 */
    instantRestore: Boolean = false,
    onDismiss: () -> Unit,
    /**
     * 覆盖全屏 scrim 的峰值透明度。
     *
     * 详情页楼中楼（嵌入呈现）场景传入 0f：打开子评论时不再盖住播放器上方的阴影，
     * 但 backdrop 点击拦截仍由 [mainSheetVisible] 控制，点背景关闭行为不受影响。
     */
    maxScrimAlphaOverride: Float? = null,
    onMainSheetVisibilityProgressChange: (Float) -> Unit = {},
    commentViewModel: VideoCommentViewModel,
    aid: Long,
    commentType: Int = VIDEO_COMMENT_TYPE,
    upMid: Long = 0,
    expectedReplyCount: Int? = null,
    emoteMap: Map<String, String> = emptyMap(),
    onRootCommentClick: (() -> Unit)? = null,
    onReplyClick: ((ReplyItem) -> Unit)? = null,
    onUserClick: (Long) -> Unit,
    onVideoClick: ((String) -> Unit)? = null,
    onSearchKeywordClick: ((String) -> Unit)? = null,
    onOpenBilibiliLink: ((String) -> Unit)? = null,
    onBackToTop: () -> Unit = {},
    screenHeightPx: Int = 0,
    topReservedPx: Int = 0,
    onTimestampClick: ((Long) -> Unit)? = null,
    maxTimestampMs: Long? = null,
    onImagePreview: ((List<String>, Int, ImagePreviewSourceAnchor?, ImagePreviewTextContent?) -> Unit)? = null,
    forceInitialize: Boolean = false,
    handleFraudEvents: Boolean = true,
    onCoveredBlurProgressChange: ((Float) -> Unit)? = null,
    threadListModifier: Modifier = Modifier,
    pullToRefreshFromTopOnly: Boolean = false,
    preferEndSideSheet: Boolean = false,
    bpxVideoContextProvider: (() -> com.android.purebilibili.core.plugin.bpx.BpxComposerVideoContext?)? = null,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val commentState by commentViewModel.commentState.collectAsStateWithLifecycle()
    val subReplyState by commentViewModel.subReplyState.collectAsStateWithLifecycle()
    val defaultSortMode by remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getCommentDefaultSortMode(context)
    }.collectAsStateWithLifecycle(
        initialValue = remember(context) { com.android.purebilibili.core.store.SettingsManager.getCommentDefaultSortModeSync(context) },
        context = kotlin.coroutines.EmptyCoroutineContext
    )
    val commentMemberDecorationsEnabled by com.android.purebilibili.core.store.SettingsManager
        .getCommentMemberDecorationsEnabled(context)
        .collectAsStateWithLifecycle(initialValue = false
        )
    val preferredSortMode = remember(defaultSortMode) {
        CommentSortMode.fromApiMode(defaultSortMode)
    }
    val hostContent = resolveVideoCommentSheetHostContent(
        mainSheetVisible = mainSheetVisible,
        subReplyVisible = subReplyState.visible
    )
    val scrollMemory = commentViewModel.fullscreenCommentScrollMemory
    val scrollSession = remember(scrollMemory, aid, commentState.sortMode) {
        scrollMemory.open(aid, commentState.sortMode)
    }
    val mainCommentListState = remember(scrollSession) {
        androidx.compose.foundation.lazy.LazyListState(scrollSession.index, scrollSession.offset)
    }
    LaunchedEffect(scrollSession, mainCommentListState, commentState.replies.isNotEmpty()) {
        // 空列表和加载骨架不能把尚未恢复的阅读位置写成顶部。
        if (commentState.replies.isEmpty()) return@LaunchedEffect
        snapshotFlow {
            if (mainCommentListState.layoutInfo.totalItemsCount > 0) {
                mainCommentListState.firstVisibleItemIndex to mainCommentListState.firstVisibleItemScrollOffset
            } else null
        }.collect { position ->
            if (position != null) scrollMemory.save(scrollSession, position.first, position.second)
        }
    }
    val hostVisible = hostContent != VideoCommentSheetHostContent.HIDDEN
    // A host can be mounted already visible when opened from the inline list.
    // Start the sheet transition hidden so that first mount also slides upward.
    // 从横屏恢复时例外：直接以可见状态挂载，不跑进场动画。
    val sheetVisibility = remember { MutableTransitionState(instantRestore && hostVisible) }
    LaunchedEffect(hostVisible) {
        sheetVisibility.targetState = hostVisible
    }
    val scrimAlpha = maxScrimAlphaOverride
        ?: resolveVideoCommentSheetHostScrimAlpha(mainSheetVisible = mainSheetVisible)
    val dismissOnBackdropTap = shouldDismissVideoCommentSheetHostOnBackdropTap(
        mainSheetVisible = mainSheetVisible
    )
    val applyThreadStatusBarPadding = shouldApplyVideoCommentThreadStatusBarPadding(
        mainSheetVisible = mainSheetVisible,
        topReservedPx = topReservedPx
    )
    val motionSpec = rememberAppBottomSheetMotion()
    val commentBackState = rememberNavigationEventState(NavigationEventInfo.None)
    val predictiveMotionEnabled = com.android.purebilibili.core.ui.LocalPredictiveBackGestureEnabled.current &&
        com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current &&
        !com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion()
    var mainBackClosing by remember { mutableStateOf(false) }
    val latestOnDismiss by rememberUpdatedState(onDismiss)
    val latestMotionSpec = rememberUpdatedState(motionSpec)
    val latestPredictiveMotionEnabled = rememberUpdatedState(predictiveMotionEnabled)
    val latestHostContent = rememberUpdatedState(hostContent)
    val latestHostVisible = rememberUpdatedState(hostVisible)
    // 主评论与楼中楼共用返回分发；提交后先走完剩余位移，取消则从当前进度回弹，进度不在组合期读取。
    val mainBackProgress = remember(commentBackState) {
        androidx.compose.animation.core.Animatable(0f)
    }
    LaunchedEffect(commentBackState, mainBackClosing) {
        if (mainBackClosing) {
            mainBackProgress.animateTo(1f, latestMotionSpec.value.dragSettleSpec)
            if (latestHostVisible.value && mainBackProgress.value >= 1f) {
                latestOnDismiss()
            }
            return@LaunchedEffect
        }
        snapshotFlow { commentBackState.transitionState }.collectLatest { state ->
            val transition = state as? NavigationEventTransitionState.InProgress
            val target = resolveVideoCommentPredictiveBackProgress(
                inProgress = latestPredictiveMotionEnabled.value && transition != null &&
                    latestHostContent.value == VideoCommentSheetHostContent.MAIN_LIST,
                progress = transition?.latestEvent?.progress ?: 0f,
            )
            if (transition != null) {
                mainBackProgress.snapTo(target)
            } else if (mainBackProgress.value != target) {
                mainBackProgress.animateTo(target, latestMotionSpec.value.dragSettleSpec)
            }
        }
    }
    LaunchedEffect(hostVisible, sheetVisibility.isIdle, sheetVisibility.currentState) {
        if (!hostVisible && sheetVisibility.isIdle && !sheetVisibility.currentState) {
            mainBackClosing = false
        }
    }
    val appearance = rememberVideoCommentAppearance()
    var isDraggingSheet by remember { mutableStateOf(false) }
    var isDismissDragSettling by remember { mutableStateOf(false) }
    var isDragDismissExitPending by remember { mutableStateOf(false) }
    var sheetDragTargetOffsetPx by remember { mutableFloatStateOf(0f) }
    var mainSheetMeasuredHeightPx by remember { mutableFloatStateOf(0f) }
    val hostVisibilityProgressState = animateFloatAsState(
        targetValue = if (hostVisible) 1f else 0f,
        animationSpec = tween(
            durationMillis = when {
                instantRestore -> 0
                hostVisible -> motionSpec.contentEnterFadeDurationMillis
                else -> motionSpec.contentExitFadeDurationMillis
            }
        ),
        label = "video_comment_host_visibility_progress"
    )
    val sheetDragOffsetPxState = animateFloatAsState(
        targetValue = sheetDragTargetOffsetPx,
        animationSpec = if (isDraggingSheet) tween(0) else motionSpec.dragSettleSpec,
        label = "video_comment_main_sheet_offset"
    )
    val latestMainSheetMeasuredHeightPx = rememberUpdatedState(mainSheetMeasuredHeightPx)
    val latestHostContentForProgress = rememberUpdatedState(hostContent)
    val latestMainSheetVisible = rememberUpdatedState(mainSheetVisible)
    val latestMaxScrimAlphaOverride = rememberUpdatedState(maxScrimAlphaOverride)
    val latestIsDragDismissExitPending = rememberUpdatedState(isDragDismissExitPending)
    val latestSheetDragOffsetPx = sheetDragOffsetPxState
    val latestHostVisibilityProgress = hostVisibilityProgressState
    val readSheetDragVisibilityProgress: () -> Float = remember(sheetDragOffsetPxState, hostVisibilityProgressState) {
        {
            resolveVideoCommentSheetDragVisibilityProgress(
                hostContent = latestHostContentForProgress.value,
                mainSheetVisible = latestMainSheetVisible.value,
                isDismissDragSettling = isDismissDragSettling,
                sheetOffsetPx = sheetDragOffsetPxState.value,
                sheetHeightPx = latestMainSheetMeasuredHeightPx.value,
                hostVisibilityProgress = hostVisibilityProgressState.value,
                isDragDismissExitPending = latestIsDragDismissExitPending.value
            )
        }
    }
    val latestSheetDragVisibilityProgress = rememberUpdatedState(readSheetDragVisibilityProgress)
    val latestPreferDragProgress = rememberUpdatedState(isDraggingSheet || isDismissDragSettling)
    val latestOnMainSheetVisibilityProgressChange = rememberUpdatedState(onMainSheetVisibilityProgressChange)
    LaunchedEffect(mainBackProgress, readSheetDragVisibilityProgress) {
        snapshotFlow {
            resolveVideoCommentSheetPresentationProgress(
                hostVisibilityProgress = latestHostVisibilityProgress.value,
                dragVisibilityProgress = readSheetDragVisibilityProgress(),
                preferDragProgress = latestPreferDragProgress.value,
                predictiveBackProgress = mainBackProgress.value,
            )
        }.distinctUntilChanged().collect { progress ->
            latestOnMainSheetVisibilityProgressChange.value(progress)
        }
    }

    LaunchedEffect(isDismissDragSettling, hostContent) {
        if (!isDismissDragSettling) return@LaunchedEffect
        snapshotFlow {
            shouldCompletePortraitCommentDismissDragSettling(
                sheetOffsetPx = sheetDragOffsetPxState.value,
                sheetHeightPx = latestMainSheetMeasuredHeightPx.value
            )
        }.filter { it }.first()
        isDismissDragSettling = false
        if (hostContent == VideoCommentSheetHostContent.THREAD_DETAIL) {
            commentViewModel.closeSubReply()
        } else {
            onDismiss()
        }
    }
    val readOverlayVisual: () -> com.android.purebilibili.core.ui.InteractiveOverlayProgressVisual =
        remember(mainBackProgress, readSheetDragVisibilityProgress) {
            {
                val presentationProgress = resolveVideoCommentSheetPresentationProgress(
                    hostVisibilityProgress = latestHostVisibilityProgress.value,
                    dragVisibilityProgress = readSheetDragVisibilityProgress(),
                    preferDragProgress = latestPreferDragProgress.value,
                    predictiveBackProgress = mainBackProgress.value,
                )
                resolveVideoCommentSheetHostOverlayVisual(
                    mainSheetVisible = latestMainSheetVisible.value,
                    presentationProgress = presentationProgress,
                    maxScrimAlphaOverride = latestMaxScrimAlphaOverride.value,
                )
            }
        }
    val readBaseOverlayVisual: () -> com.android.purebilibili.core.ui.InteractiveOverlayProgressVisual =
        remember(readSheetDragVisibilityProgress) {
            {
                val basePresentationProgress = resolveVideoCommentSheetPresentationProgress(
                    hostVisibilityProgress = latestHostVisibilityProgress.value,
                    dragVisibilityProgress = readSheetDragVisibilityProgress(),
                    preferDragProgress = latestPreferDragProgress.value,
                    predictiveBackProgress = 0f,
                )
                resolveVideoCommentSheetHostOverlayVisual(
                    mainSheetVisible = latestMainSheetVisible.value,
                    presentationProgress = basePresentationProgress,
                    maxScrimAlphaOverride = latestMaxScrimAlphaOverride.value,
                )
            }
        }

    LaunchedEffect(hostVisible, hostVisibilityProgressState) {
        if (hostVisible) return@LaunchedEffect
        snapshotFlow { hostVisibilityProgressState.value <= 0f }
            .filter { it }
            .first()
        isDraggingSheet = false
        isDismissDragSettling = false
        isDragDismissExitPending = false
        sheetDragTargetOffsetPx = 0f
    }

    var fallbackPreviewVisible by remember { mutableStateOf(false) }
    var fallbackPreviewImages by remember { mutableStateOf<List<String>>(emptyList()) }
    var fallbackPreviewIndex by remember { mutableIntStateOf(0) }
    var fallbackPreviewSourceRect by remember { mutableStateOf<ImagePreviewSourceAnchor?>(null) }
    var fallbackPreviewTextContent by remember { mutableStateOf<ImagePreviewTextContent?>(null) }

    val previewCallback: (List<String>, Int, ImagePreviewSourceAnchor?, ImagePreviewTextContent?) -> Unit =
        onImagePreview ?: { images, index, rect, textContent ->
            fallbackPreviewImages = images
            fallbackPreviewIndex = index
            fallbackPreviewSourceRect = rect
            fallbackPreviewTextContent = textContent
            fallbackPreviewVisible = true
        }

    if (fallbackPreviewVisible && fallbackPreviewImages.isNotEmpty()) {
        ImagePreviewDialog(
            images = fallbackPreviewImages,
            initialIndex = fallbackPreviewIndex,
            sourceRect = fallbackPreviewSourceRect?.rect,
            sourceRects = fallbackPreviewSourceRect?.galleryRects.orEmpty(),
            sourceCornerRadiusDp = fallbackPreviewSourceRect?.cornerRadiusDp
                ?: AppShapes.containerCornerDp(ContainerLevel.Field).value,
            textContent = fallbackPreviewTextContent,
            onDismiss = {
                fallbackPreviewVisible = false
                fallbackPreviewTextContent = null
            }
        )
    }

    var threadBackCompleted by remember { mutableStateOf(false) }
    val threadBackProgress = remember(commentBackState) {
        androidx.compose.animation.core.Animatable(0f)
    }
    LaunchedEffect(commentBackState) {
        snapshotFlow { commentBackState.transitionState }.collectLatest { state ->
            val transition = state as? NavigationEventTransitionState.InProgress
            val target = resolveVideoCommentPredictiveBackProgress(
                inProgress = transition != null &&
                    latestHostContent.value == VideoCommentSheetHostContent.THREAD_DETAIL,
                progress = transition?.latestEvent?.progress ?: 0f,
            )
            if (transition != null) {
                threadBackProgress.snapTo(target)
            } else if (threadBackProgress.value != target) {
                threadBackProgress.animateTo(target, tween(180))
            }
        }
    }
    LaunchedEffect(subReplyState.visible) {
        if (subReplyState.visible) threadBackCompleted = false
    }
    NavigationBackHandler(
        state = commentBackState,
        isBackEnabled = hostVisible,
        onBackCompleted = {
            if (mainBackClosing) return@NavigationBackHandler
            when (
                resolveVideoCommentPredictiveBackTarget(
                    subReplyVisible = subReplyState.visible,
                    conversationActive = subReplyState.conversationAnchor != null
                )
            ) {
                VideoCommentPredictiveBackTarget.CLOSE_CONVERSATION ->
                    commentViewModel.closeSubReplyConversation()
                VideoCommentPredictiveBackTarget.CLOSE_THREAD -> {
                    threadBackCompleted = threadBackProgress.value > 0f
                    commentViewModel.closeSubReply()
                }
                VideoCommentPredictiveBackTarget.DISMISS_SHEET -> {
                    val currentMainBack = mainBackProgress.value
                    if (currentMainBack > 0f) {
                        mainBackClosing = true
                        if (currentMainBack >= 1f) onDismiss()
                    } else onDismiss()
                }
            }
        },
    )
    val threadDrag = rememberCommentThreadDrag(
        visible = subReplyState.visible,
        rootReplyId = subReplyState.threadRootId.takeIf { it > 0L },
        onDismiss = commentViewModel::closeSubReply,
    )
    val latestOnCoveredBlurProgressChange = rememberUpdatedState(onCoveredBlurProgressChange)
    LaunchedEffect(threadBackProgress, threadDrag) {
        snapshotFlow {
            if (latestHostContent.value == VideoCommentSheetHostContent.THREAD_DETAIL) {
                resolveCommentThreadCoveredBlurProgress(
                    maxOf(threadBackProgress.value, threadDrag.revealProgress)
                )
            } else {
                0f
            }
        }.distinctUntilChanged().collect { progress ->
            latestOnCoveredBlurProgressChange.value?.invoke(progress)
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            onCoveredBlurProgressChange?.invoke(0f)
        }
    }

    LaunchedEffect(aid, commentType, mainSheetVisible, forceInitialize, preferredSortMode, upMid, expectedReplyCount) {
        if (shouldInitializeVideoCommentSheetHost(mainSheetVisible, forceInitialize)) {
            commentViewModel.init(
                aid = aid,
                upMid = upMid,
                preferredSortMode = preferredSortMode,
                expectedReplyCount = expectedReplyCount,
                commentType = commentType,
            )
        }
    }

    CommentFraudFeedbackHost(
        commentViewModel = commentViewModel,
        enabled = handleFraudEvents,
        onDeleteShadowBanned = commentViewModel::deleteCommentForFraudResult,
    )
    val menuCallbacks = remember(commentViewModel) { commentViewModel.replyMenuCallbacks() }
    val useBuiltInComposer = onRootCommentClick == null || onReplyClick == null
    var showBuiltInComposer by rememberSaveable(aid, commentType) { mutableStateOf(false) }
    var builtInEmotePackages by remember { mutableStateOf<List<EmotePackage>>(emptyList()) }
    LaunchedEffect(useBuiltInComposer, showBuiltInComposer) {
        if (useBuiltInComposer && showBuiltInComposer && builtInEmotePackages.isEmpty()) {
            builtInEmotePackages = CommentRepository.getEmotePackages().getOrDefault(emptyList())
        }
    }
    LaunchedEffect(useBuiltInComposer, commentViewModel, context) {
        if (!useBuiltInComposer) return@LaunchedEffect
        commentViewModel.sendErrorEvents.collect { message ->
            AppStatusPillBus.showOrToast(context, message, longDuration = true)
        }
    }
    LaunchedEffect(useBuiltInComposer, commentState.composerDrafts.sessionId, commentState.composerDrafts.completedSessionId) {
        if (useBuiltInComposer && commentState.composerDrafts.completedSessionId == commentState.composerDrafts.sessionId) {
            showBuiltInComposer = false
        }
    }
    fun openBuiltInComposer(reply: ReplyItem? = null) {
        if (TokenManager.sessDataCache.isNullOrBlank()) {
            AppStatusPillBus.showOrToast(context, context.getString(R.string.vp_cmt_login_required))
            return
        }
        if (!commentState.canInputComment) {
            AppStatusPillBus.showOrToast(context, commentState.rootInputHint.ifBlank { context.getString(R.string.vp_cmt_disabled_hint) })
            return
        }
        if (reply == null) commentViewModel.cancelReply() else commentViewModel.replyTo(reply)
        commentViewModel.beginCommentDraft()
        showBuiltInComposer = true
    }
    val effectiveOnRootCommentClick = onRootCommentClick ?: { openBuiltInComposer(null) }
    val effectiveOnReplyClick = onReplyClick ?: { reply -> openBuiltInComposer(reply) }

    val openCommentUrl: (String) -> Unit = openCommentUrl@{ rawUrl ->
        val url = rawUrl.trim()
        if (url.isEmpty()) return@openCommentUrl
        if (onOpenBilibiliLink != null) {
            onOpenBilibiliLink(url)
            return@openCommentUrl
        }

        when (val target = resolveCommentUrlNavigationTarget(url)) {
            is CommentUrlNavigationTarget.Video -> {
                if (onVideoClick != null) {
                    onVideoClick(target.videoId)
                    return@openCommentUrl
                }
            }

            is CommentUrlNavigationTarget.Search -> {
                if (onSearchKeywordClick != null) {
                    onSearchKeywordClick(target.keyword)
                    return@openCommentUrl
                }
            }

            is CommentUrlNavigationTarget.Space -> {
                onUserClick(target.mid)
                return@openCommentUrl
            }

            null -> Unit
        }

        runCatching { uriHandler.openUri(url) }
    }

    AnimatedVisibility(
        visible = hostVisible,
        enter = motionSpec.scrimEnter,
        exit = motionSpec.scrimExit
    ) {
        val commentListOwnsScrollToTop = hostVisible && mainSheetVisible &&
            hostContent == VideoCommentSheetHostContent.MAIN_LIST && !showBuiltInComposer
        val threadOwnsScrollToTop = hostContent == VideoCommentSheetHostContent.THREAD_DETAIL &&
            (subReplyState.rootReply != null || subReplyState.items.isNotEmpty()) && !showBuiltInComposer
        // 尚未挂上列表、正在编辑或退出中的弹层继续挡住背景页面的回顶动作。
        StatusBarScrollToTopHandler(
            enabled = !commentListOwnsScrollToTop && !threadOwnsScrollToTop,
            overlay = true,
        ) {}
        val interceptBackdropTap = shouldInterceptVideoCommentSheetHostBackdropTap(
            mainSheetVisible = mainSheetVisible
        )
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (interceptBackdropTap) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                if (dismissOnBackdropTap) {
                                    onDismiss()
                                }
                            }
                        )
                    } else {
                        Modifier
                    }
                )
        ) {
            val density = LocalDensity.current
            val useEndSideSheet = preferEndSideSheet && maxWidth >= 840.dp
            val sideSheetWidth = (maxWidth * 0.36f).coerceIn(360.dp, 440.dp)
            if (!useEndSideSheet) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = readOverlayVisual().scrimAlpha
                        }
                        .background(Color.Black),
                )
            }
            val hostHeightPx = with(density) { maxHeight.toPx().roundToInt() }
            val sheetHeightPx = remember(hostContent, hostHeightPx, topReservedPx) {
                resolveVideoCommentSheetHostHeightPx(
                    hostContent = hostContent,
                    hostHeightPx = hostHeightPx,
                    topReservedPx = topReservedPx
                )
            }
            val sheetHeight = with(density) { sheetHeightPx.toDp() }
            AnimatedVisibility(
                visibleState = sheetVisibility,
                enter = if (useEndSideSheet) {
                    slideInHorizontally(animationSpec = tween(260)) { it } + fadeIn(tween(180))
                } else {
                    motionSpec.contentEnter
                },
                exit = if (useEndSideSheet) {
                    slideOutHorizontally(animationSpec = tween(220)) { it } + fadeOut(tween(160))
                } else {
                    motionSpec.contentExit
                },
                modifier = Modifier.align(if (useEndSideSheet) Alignment.CenterEnd else Alignment.BottomCenter)
            ) {
                AppSurface(
                    modifier = (if (useEndSideSheet) {
                        Modifier
                            .width(sideSheetWidth)
                            .fillMaxHeight()
                            .graphicsLayer {
                                translationX = size.width * mainBackProgress.value
                            }
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .height(sheetHeight)
                            .onSizeChanged { size ->
                                mainSheetMeasuredHeightPx = size.height.toFloat()
                            }
                            .offset { IntOffset(x = 0, y = sheetDragOffsetPxState.value.roundToInt()) }
                            .graphicsLayer {
                                translationY = size.height * mainBackProgress.value
                            }
                    })
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        ),
                    shape = if (useEndSideSheet) {
                        RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp)
                    } else {
                        androidx.compose.ui.graphics.RectangleShape
                    },
                    color = Color.Transparent
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawBehind {
                                if (mainSheetVisible) {
                                    val visual = readBaseOverlayVisual()
                                    drawRect(
                                        appearance.panelColor.copy(
                                            alpha = appearance.panelColor.alpha * visual.surfaceAlphaMultiplier
                                        )
                                    )
                                }
                            }
                            .then(if (useEndSideSheet) Modifier.statusBarsPadding() else Modifier),
                    ) {
                        if (mainSheetVisible && hostContent != VideoCommentSheetHostContent.HIDDEN) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .commentThreadNavigationBlur {
                                        if (latestHostContent.value == VideoCommentSheetHostContent.THREAD_DETAIL) {
                                            resolveCommentThreadCoveredBlurProgress(
                                                maxOf(threadBackProgress.value, threadDrag.revealProgress)
                                            )
                                        } else {
                                            0f
                                        }
                                    },
                            ) {
                                VideoCommentMainList(
                                    viewModel = commentViewModel,
                                    menuCallbacks = menuCallbacks,
                                    showIdentityDecorations = commentMemberDecorationsEnabled,
                                    onRootCommentClick = effectiveOnRootCommentClick,
                                    onReplyClick = effectiveOnReplyClick,
                                    onUserClick = onUserClick,
                                    onCommentUrlClick = openCommentUrl,
                                    onTimestampClick = onTimestampClick,
                                    maxTimestampMs = maxTimestampMs,
                                    onImagePreview = previewCallback,
                                    onRefresh = commentViewModel::refreshComments,
                                    pullToRefreshFromTopOnly = pullToRefreshFromTopOnly,
                                    headerDragModifier = if (useEndSideSheet) {
                                        Modifier
                                    } else {
                                        Modifier.pointerInput(
                                            mainSheetVisible,
                                            hostContent,
                                            mainSheetMeasuredHeightPx,
                                        ) {
                                            if (hostContent != VideoCommentSheetHostContent.MAIN_LIST) {
                                                return@pointerInput
                                            }
                                            detectVerticalDragGestures(
                                            onDragStart = {
                                                isDismissDragSettling = false
                                                isDragDismissExitPending = false
                                                isDraggingSheet = true
                                                sheetDragTargetOffsetPx = resolveVideoCommentSheetDragStartOffset(
                                                    renderedOffsetPx = latestSheetDragOffsetPx.value,
                                                    targetOffsetPx = sheetDragTargetOffsetPx,
                                                )
                                            },
                                            onVerticalDrag = { change, dragAmount ->
                                                if (
                                                    shouldHandleVideoCommentSheetVerticalDrag(
                                                        dragAmountPx = dragAmount,
                                                        currentOffsetPx = sheetDragTargetOffsetPx,
                                                    )
                                                ) {
                                                    change.consume()
                                                    sheetDragTargetOffsetPx = resolveVideoCommentSheetDragTargetOffset(
                                                        currentOffsetPx = sheetDragTargetOffsetPx,
                                                        dragAmountPx = dragAmount,
                                                    )
                                                }
                                            },
                                            onDragEnd = {
                                                isDraggingSheet = false
                                                if (
                                                    shouldDismissPortraitCommentSheetByDrag(
                                                        sheetOffsetPx = sheetDragTargetOffsetPx,
                                                        sheetHeightPx = mainSheetMeasuredHeightPx,
                                                    )
                                                ) {
                                                    isDismissDragSettling = true
                                                    isDragDismissExitPending = true
                                                    sheetDragTargetOffsetPx =
                                                        resolvePortraitCommentDismissDragTargetOffset(
                                                            sheetHeightPx = mainSheetMeasuredHeightPx,
                                                        )
                                                } else {
                                                    sheetDragTargetOffsetPx = 0f
                                                }
                                            },
                                            onDragCancel = {
                                                isDraggingSheet = false
                                                sheetDragTargetOffsetPx = 0f
                                            },
                                        )
                                        }
                                    },
                                    onBackToTop = onBackToTop,
                                    statusBarScrollEnabled = commentListOwnsScrollToTop,
                                    listState = mainCommentListState,
                                )
                            }
                        }
                        AnimatedVisibility(
                            visible = hostContent == VideoCommentSheetHostContent.THREAD_DETAIL,
                            enter = motionSpec.contentEnter,
                            exit = if (threadBackCompleted) androidx.compose.animation.ExitTransition.None else motionSpec.contentExit,
                        ) {
                            val rootReply = subReplyState.rootReply
                            if (rootReply != null || subReplyState.items.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .then(threadDrag.containerModifier)
                                        .graphicsLayer {
                                            translationY = threadDrag.offsetPx.value + resolveCommentThreadPredictiveBackOffsetY(
                                                progress = threadBackProgress.value,
                                                heightPx = size.height,
                                            )
                                        }
                                        .background(appearance.panelColor),
                                ) {
                                    SubReplyDetailContent(
                                        statusBarScrollEnabled = threadOwnsScrollToTop,
                                        listModifier = threadListModifier,
                                        headerDragModifier = threadDrag.headerModifier,
                                        rootReply = rootReply,
                                        subReplies = subReplyState.items,
                                        sortMode = subReplyState.sortMode,
                                        error = subReplyState.error,
                                        onSortModeChange = commentViewModel::setSubReplySortMode,
                                        remoteReplyCount = subReplyState.totalCount,
                                        isLoading = subReplyState.isLoading,
                                        isEnd = subReplyState.isEnd,
                                        paginationPage = subReplyState.page,
                                        emoteMap = emoteMap,
                                        onLoadMore = { commentViewModel.loadMoreSubReplies() },
                                        onRefresh = commentViewModel::refreshSubReplies,
                                        isRefreshing = subReplyState.isRefreshing,
                                        onDismiss = { commentViewModel.closeSubReply() },
                                        applyStatusBarPadding = applyThreadStatusBarPadding,
                                        onRootCommentClick = effectiveOnRootCommentClick,
                                        onTimestampClick = onTimestampClick,
                                        upMid = subReplyState.upMid,
                                        showUpFlag = commentState.showUpFlag,
                                        showIdentityDecorations = commentMemberDecorationsEnabled,
                                        onImagePreview = previewCallback,
                                        onReplyClick = effectiveOnReplyClick,
                                        onConversationClick = commentViewModel::openSubReplyConversation,
                                        onConversationBack = commentViewModel::closeSubReplyConversation,
                                        isConversationMode = subReplyState.conversationAnchor != null,
                                        conversationAnchorId = subReplyState.conversationAnchor?.rpid ?: 0L,
                                        dissolvingIds = subReplyState.dissolvingIds,
                                        currentMid = commentState.currentMid,
                                        onDissolveStart = { rpid -> commentViewModel.startSubDissolve(rpid) },
                                        onDeleteComment = { rpid -> commentViewModel.deleteSubComment(rpid) },
                                        onCheckCommentFraud = commentViewModel::checkCommentFraud,
                                        onCommentLike = rememberCommentLikeAction(commentViewModel::likeComment),
                                        onCommentHate = commentViewModel::hateComment,
                                        onReportComment = commentViewModel::reportComment,
                                        onToggleTopComment = commentViewModel::toggleTopComment,
                                        pinnedReplyIds = commentState.pinnedReplyIds,
                                        menuCallbacks = menuCallbacks,
                                        likedComments = commentState.likedComments,
                                        hatedComments = commentState.hatedComments,
                                        onUrlClick = openCommentUrl,
                                        onAvatarClick = { mid ->
                                            mid.toLongOrNull()?.let(onUserClick)
                                        },
                                        maxTimestampMs = maxTimestampMs,
                                        targetReplyId = subReplyState.targetReplyId
                                    )
                                }
                            } else {
                                SubReplyInitialContent(
                                    isLoading = subReplyState.isLoading,
                                    error = subReplyState.error,
                                    onRetry = commentViewModel::refreshSubReplies,
                                    onDismiss = commentViewModel::closeSubReply,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (useBuiltInComposer) {
        val composerSessionId = commentState.composerDrafts.sessionId
        val composerReplyRpid = commentState.replyTarget?.rpid
        val composerDraft = commentState.composerDrafts.drafts[commentComposerDraftKey(composerReplyRpid)]
        val composerKey = remember(aid, commentType, composerReplyRpid, composerSessionId) {
            "sheet:$aid:$commentType:$composerReplyRpid:$composerSessionId"
        }
        CommentInputDialog(
            visible = showBuiltInComposer,
            draftKey = composerKey,
            onDismiss = {
                if (commentViewModel.commentState.value.composerDrafts.sessionId == composerSessionId) {
                    showBuiltInComposer = false
                    commentViewModel.cancelReply()
                }
            },
            onSend = { text, images, sync ->
                val latest = commentViewModel.commentState.value
                if (showBuiltInComposer &&
                    latest.composerDrafts.sessionId == composerSessionId &&
                    latest.composerDrafts.completedSessionId != composerSessionId &&
                    latest.replyTarget?.rpid == composerReplyRpid &&
                    !latest.isSending
                ) {
                    commentViewModel.sendComment(text, images, sync)
                }
            },
            isSending = commentState.isSending,
            replyToName = commentState.replyTarget?.member?.uname,
            inputHint = if (commentState.replyTarget == null) commentState.rootInputHint else commentState.childInputHint,
            canInputComment = commentState.canInputComment,
            emotePackages = builtInEmotePackages,
            initialText = composerDraft?.text.orEmpty(),
            initialMentions = composerDraft?.mentions.orEmpty(),
            initialImageUris = composerDraft?.imageUris.orEmpty(),
            initialSyncToDynamic = composerDraft?.syncToDynamic ?: false,
            onDraftChange = { text, images, sync, mentions ->
                commentViewModel.updateCommentDraft(composerSessionId, composerReplyRpid, text, images, sync, mentions)
            },
            bpxVideoContextProvider = bpxVideoContextProvider,
        )
    }
}

@Composable
internal fun VideoCommentMainList(
    viewModel: VideoCommentViewModel,
    menuCallbacks: ReplyMenuCallbacks = remember(viewModel) { viewModel.replyMenuCallbacks() },
    showIdentityDecorations: Boolean,
    onRootCommentClick: () -> Unit,
    onReplyClick: (ReplyItem) -> Unit,
    onUserClick: (Long) -> Unit,
    onCommentUrlClick: (String) -> Unit,
    onTimestampClick: ((Long) -> Unit)?,
    maxTimestampMs: Long?,
    onImagePreview: (List<String>, Int, ImagePreviewSourceAnchor?, ImagePreviewTextContent?) -> Unit,
    onRefresh: () -> Unit,
    pullToRefreshFromTopOnly: Boolean = false,
    headerDragModifier: Modifier = Modifier,
    onBackToTop: () -> Unit = {},
    scrollToTopRequest: Int = 0,
    statusBarScrollEnabled: Boolean = false,
    listState: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState(),
) {
    val likeComment = rememberCommentLikeAction(viewModel::likeComment)
    val avatarPushEnabled = rememberCommentAvatarPushEnabled()
    val state by viewModel.commentState.collectAsStateWithLifecycle()
    val fullSearchState by viewModel.fullSearchState.collectAsStateWithLifecycle()
    val fullSearchReplies by viewModel.fullSearchReplies.collectAsStateWithLifecycle()
    val repliesError = state.repliesError
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appearance = rememberVideoCommentAppearance()
    val commentGlassEnabled = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled
    val commentChromeBackdropSource = if (commentGlassEnabled) {
        com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource(
            drawScreenContentDirectly = true,
        )
    } else null
    val commentChromeBackdrop = commentChromeBackdropSource?.backdrop
    // 首屏骨架按视口高度铺够槽位：少铺会让列表在数据到达时被撑长、整体跳一下。
    val commentSkeletonSlotCount = resolveVideoCommentSkeletonSlotCount(
        LocalConfiguration.current.screenHeightDp
    )
    var showCommentSearchSheet by remember { mutableStateOf(false) }
    val latestOnBackToTop by rememberUpdatedState(onBackToTop)
    val shouldShowBackToTop by remember(listState) {
        androidx.compose.runtime.derivedStateOf {
            shouldShowVideoCommentBackToTop(
                firstVisibleItemIndex = listState.firstVisibleItemIndex,
                firstVisibleItemScrollOffset = listState.firstVisibleItemScrollOffset
            )
        }
    }

    LaunchedEffect(scrollToTopRequest) {
        if (scrollToTopRequest <= 0) return@LaunchedEffect
        listState.scrollToItem(0)
        latestOnBackToTop()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        CommentFraudDetectingBanner(isDetecting = state.isDetectingFraud)

        CommentSortHeader(
            count = state.replyCount,
            sortMode = state.sortMode,
            onSortModeChange = { mode ->
                if (mode != state.sortMode) {
                    // 排序切换与列表回顶一起生效，不保留旧排序的滚动锚点。
                    listState.requestScrollToItem(0)
                    viewModel.setSortMode(mode)
                    scope.launch { SettingsManager.setCommentDefaultSortMode(context, mode.apiMode) }
                }
            },
            onSearchClick = { showCommentSearchSheet = true },
            compactTypography = true,
            modifier = Modifier
                .fillMaxWidth()
                .then(headerDragModifier),
        )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                VideoCommentRefreshContainer(
                    isRefreshing = state.isRepliesRefreshing,
                    onRefresh = onRefresh,
                    enabled = true,
                    refreshGestureListState = listState.takeIf { pullToRefreshFromTopOnly },
                    allowContentScrollWhileRefreshing = false,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    val commentSortBlurEnabled =
                        com.android.purebilibili.core.ui.components.rememberCommentSortBlurTransitionEnabled()
                    val commentSortTransitionModifier =
                        com.android.purebilibili.core.ui.components.rememberListSortBlurTransitionModifier(
                            sortKey = state.sortMode,
                            scopeKey = state.replyCountSubject,
                            direction = com.android.purebilibili.core.ui.components.resolveListSortDirection(
                                descending = state.sortMode == CommentSortMode.NEWEST,
                            ),
                            loading = state.isRepliesLoading,
                            enabled = commentSortBlurEnabled,
                        )
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(commentSortTransitionModifier)
                            .then(commentChromeBackdropSource?.modifier ?: Modifier),
                        contentPadding = WindowInsets.navigationBars.asPaddingValues()
                    ) {
                    commentSectionNotice(state.pageControl)
                    if (state.replies.isEmpty() && !state.isRepliesLoading &&
                        !state.isRepliesRefreshing && repliesError == null) {
                        state.pageControl?.emptyMessage()?.takeIf { it.isNotBlank() }?.let { message ->
                            item(key = "comment_server_empty", contentType = "comment_server_empty") {
                                AppText(
                                    text = message,
                                    color = AppContentColors.secondaryText(),
                                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                                )
                            }
                        }
                    }
                    state.voteCard?.let { card ->
                        item(key = "comment_vote_${card.voteId}") {
                            VideoCommentVoteCard(
                                card = card,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                        }
                    }
                    item {
                        AppSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            color = appearance.composerHintBackgroundColor,
                            shape = AppShapes.container(ContainerLevel.Card),
                            onClick = onRootCommentClick
                        ) {
                            AppText(
                                text = stringResource(R.string.vp_cmt_input_placeholder),
                                color = appearance.secondaryTextColor,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                    if (repliesError != null) {
                        item(key = "comment_refresh_error") {
                            com.android.purebilibili.feature.video.ui.components.VideoCommentLoadError(
                                message = repliesError,
                                onRetry = { if (state.replies.isNotEmpty() && !state.isRepliesEnd) viewModel.loadComments() else onRefresh() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(if (state.replies.isEmpty() && state.voteCard == null) Modifier.fillParentMaxHeight(0.7f) else Modifier),
                            )
                        }
                    }
                    if (
                        state.isRepliesLoading &&
                        !state.isRepliesRefreshing &&
                        state.replies.isEmpty()
                    ) {
                        // 骨架拆成多个独立 lazy item（而不是 1 个 item 里塞 5 行）：数据到达时
                        // 是一个槽位换一个槽位，列表锚点不失效，不会整体跳一下。
                        videoCommentSkeletonItems(
                            slotCount = commentSkeletonSlotCount,
                            keyPrefix = "comment_skeleton_",
                        )
                    }

                    items(
                        items = state.replies,
                        key = { it.rpid },
                        contentType = { resolveReplyItemContentType(it) }
                    ) { reply ->
                        val menuBindings = remember(reply, state.currentMid, state.upMid, state.pinnedReplyIds, menuCallbacks) {
                            resolveReplyMenuBindings(
                                item = reply,
                                currentMid = state.currentMid,
                                upMid = state.upMid,
                                pinnedReplyIds = state.pinnedReplyIds,
                                callbacks = menuCallbacks,
                            )
                        }
                        ReplyItemView(
                            modifier = videoCommentItemModifier(),
                            avatarListState = listState.takeIf { avatarPushEnabled },
                            item = reply,
                            upMid = state.upMid,
                            showUpFlag = state.showUpFlag,
                            showIdentityDecorations = showIdentityDecorations,
                            isPinned = menuBindings.isPinned,
                            onClick = {},
                            onSubClick = { parentReply, targetReplyId ->
                                if (shouldOpenPortraitCommentThreadDetail(useEmbeddedPresentation = true)) {
                                    viewModel.openSubReply(parentReply, targetReplyId)
                                }
                            },
                            onTimestampClick = onTimestampClick,
                            maxTimestampMs = maxTimestampMs,
                            onImagePreview = onImagePreview,
                            isLiked = reply.rpid in state.likedComments,
                            onLikeClick = { likeComment(reply.rpid) },
                            onHateClick = { viewModel.hateComment(reply.rpid) },
                            isHated = reply.rpid in state.hatedComments,
                            onReplyClick = {
                                if (shouldOpenPortraitCommentReplyComposer()) {
                                    onReplyClick(reply)
                                }
                            },
                            onCheckFraudClick = menuBindings.onCheckFraudClick,
                            onReportClick = menuBindings.onReportClick,
                            canToggleTop = menuBindings.canToggleTop,
                            onToggleTopClick = menuBindings.onToggleTopClick,
                            onUrlClick = onCommentUrlClick,
                            onAvatarClick = { mid -> mid.toLongOrNull()?.let(onUserClick) ?: Unit }
                        )
                    }

                    item {
                        when {
                            state.isRepliesRefreshing || repliesError != null -> Unit
                            state.isRepliesEnd -> NoMoreFooter()
                            else -> {
                                if (!state.isRepliesLoading) {
                                    LaunchedEffect(
                                        state.replies.size,
                                        state.nextPage,
                                        state.isRepliesLoading,
                                        state.isRepliesRefreshing,
                                        repliesError,
                                        state.isRepliesEnd,
                                    ) {
                                        if (
                                            !state.isRepliesLoading &&
                                            !state.isRepliesRefreshing &&
                                            repliesError == null &&
                                            !state.isRepliesEnd
                                        ) {
                                            viewModel.loadComments()
                                        }
                                    }
                                }
                                if (!(state.isRepliesLoading && state.replies.isEmpty())) {
                                    LoadingFooter()
                                }
                            }
                        }
                    }
                }
                }

                AppLiquidGlassBackToTopButton(
                    visible = rememberBackToTopButtonEnabled() && shouldShowBackToTop,
                    statusBarCanScroll = if (statusBarScrollEnabled) {
                        { !showCommentSearchSheet && listState.canScrollBackward }
                    } else null,
                    statusBarOverlay = true,
                    backdrop = commentChromeBackdrop,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 20.dp, bottom = 20.dp),
                    onClick = {
                        // 回顶时通知父级(竖屏详情)恢复被评论区压缩的播放器。
                        onBackToTop()
                        scope.launch {
                            listState.animateScrollToTop()
                        }
                    }
                )
            }
    }

    if (showCommentSearchSheet) {
        CommentSearchSheet(
            replies = state.replies,
            fullReplies = fullSearchReplies,
            fullSearchState = fullSearchState,
            onLoadAllComments = { viewModel.loadAllCommentsForSearch() },
            onSearchConsumerChanged = viewModel::setFullCommentSearchConsumer,
            upMid = state.upMid,
            onCommentClick = { reply ->
                onReplyClick(reply)
            },
            onSubReplyClick = viewModel::openSubReply,
            onDismiss = { showCommentSearchSheet = false },
            miuixBackdrop = commentChromeBackdrop,
        )
    }
}

@Composable
private fun LoadingFooter() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        AdaptiveLoadingIndicator(strokeWidth = 2.dp)
    }
}

@Composable
private fun NoMoreFooter() {
    val appearance = rememberVideoCommentAppearance()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        AppText(
            text = stringResource(R.string.vp_cmt_no_more),
            color = appearance.secondaryTextColor,
            fontWeight = FontWeight.Normal
        )
    }
}
