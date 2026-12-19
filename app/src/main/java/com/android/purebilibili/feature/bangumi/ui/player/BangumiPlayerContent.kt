@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

// 文件路径: feature/bangumi/ui/player/BangumiPlayerContent.kt
package com.android.purebilibili.feature.bangumi.ui.player

import com.android.purebilibili.feature.comment.rememberCommentLikeAction
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.navigation.tabSelectedPage
import com.android.purebilibili.navigation.tabIndicatorPosition
import com.android.purebilibili.feature.video.viewmodel.CommentSubjectKey
import com.android.purebilibili.feature.video.viewmodel.resolveReplyCount
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppIcons
import com.android.purebilibili.core.ui.AppInteractionColors
import com.android.purebilibili.core.ui.rememberAppDownloadIcon
import com.android.purebilibili.core.ui.rememberAppShareIcon
import com.android.purebilibili.core.ui.rememberAppWatchLaterIcon
import com.android.purebilibili.feature.video.ui.section.BiliActionButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.Star

import com.android.purebilibili.navigation.animatePagerSelection
import com.android.purebilibili.core.ui.resolveFilledButtonContainerColor
import com.android.purebilibili.core.ui.resolveFilledButtonContentColor
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.components.AppSingleChoiceRow
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppHorizontalDivider

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import com.android.purebilibili.core.ui.components.AppLazyRow as LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import com.android.purebilibili.core.ui.common.verticalPriorityHorizontalPagerSwipe
import com.android.purebilibili.core.ui.components.AppHorizontalPager as HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import com.android.purebilibili.core.ui.AppHapticScene
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.AppTextButtonDefaults
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.util.HapticType
import com.android.purebilibili.core.util.rememberHapticFeedback
import com.android.purebilibili.feature.video.ui.components.replyMenuCallbacks
import com.android.purebilibili.core.theme.resolveAdaptivePrimaryAccentColors
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.data.model.response.BangumiDetail
import com.android.purebilibili.data.model.response.BangumiEpisode
import com.android.purebilibili.data.model.response.EmotePackage
import com.android.purebilibili.data.repository.CommentRepository
import com.android.purebilibili.feature.bangumi.BANGUMI_FOLLOW_STATUS_OPTIONS
import com.android.purebilibili.feature.bangumi.BANGUMI_FOLLOW_STATUS_UNFOLLOW
import com.android.purebilibili.feature.bangumi.BANGUMI_FOLLOW_STATUS_WATCHING
import com.android.purebilibili.feature.bangumi.isBangumiFollowed
import com.android.purebilibili.feature.video.ui.components.CommentFraudFeedbackHost
import com.android.purebilibili.feature.video.screen.VideoContentTabBar
import com.android.purebilibili.navigation3.FreezeScrollableDuringPredictiveBack
import com.android.purebilibili.feature.video.ui.components.SubReplySheet
import com.android.purebilibili.feature.video.ui.components.commentThreadNavigationBlur
import com.android.purebilibili.feature.video.ui.components.CommentInputDialog
import com.android.purebilibili.feature.video.viewmodel.VideoCommentViewModel
import com.android.purebilibili.feature.video.viewmodel.commentComposerDraftKey
import androidx.compose.ui.geometry.Rect
import com.android.purebilibili.feature.dynamic.components.ImagePreviewDialog
import com.android.purebilibili.feature.dynamic.components.ImagePreviewPageMotion
import com.android.purebilibili.feature.dynamic.components.ImagePreviewSourceAnchor
import com.android.purebilibili.feature.dynamic.components.ImagePreviewTextContent
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.AppDialogAction

/** 同一份番剧内容在普通页面、大屏分栏和全屏评论抽屉中的展示范围。 */
enum class BangumiPlayerContentMode {
    Tabs,
    Introduction,
    Comments,
    CommentOverlay,
}

/**
 * 番剧播放内容区域
 */
@Composable
fun BangumiPlayerContent(
    detail: BangumiDetail,
    currentEpisode: BangumiEpisode,
    commentViewModel: VideoCommentViewModel,
    onEpisodeClick: (BangumiEpisode) -> Unit,
    onFollowStatusSelect: (Int) -> Unit,
    onUserClick: ((Long) -> Unit)? = null,
    onCommentUrlClick: ((String) -> Unit)? = null,
    onDownloadClick: () -> Unit = {},
    currentEpisodeDownloadProgress: Float = -1f,
    onShareClick: () -> Unit = {},
    isLiked: Boolean = false,
    likeStatusKnown: Boolean = false,
    coinCount: Int = 0,
    onToggleLike: () -> Unit = {},
    onCoin: () -> Unit = {},
    isFavorited: Boolean? = null,
    onFavorite: () -> Unit = {},
    inWatchLater: Boolean? = null,
    watchLaterBusy: Boolean = false,
    onWatchLater: () -> Unit = {},
    onSeasonClick: (Long) -> Unit = {},
    tripleInProgress: Boolean = false,
    onTriple: () -> Unit = {},
    contentMode: BangumiPlayerContentMode = BangumiPlayerContentMode.Tabs,
    isLargeScreenLayout: Boolean = false,
    isVideoPlaying: Boolean = false,
    handleCommentFeedback: Boolean = true,
    onTimestampClick: ((Long) -> Unit)? = null,
    currentVideoPositionMsProvider: () -> Long = { 0L },
    danmakuEnabled: Boolean = false,
    showDanmakuActions: Boolean = false,
    onDanmakuSendClick: () -> Unit = {},
    onDanmakuToggle: () -> Unit = {},
) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.CompositionLocalProvider(
        com.android.purebilibili.feature.share.LocalReplyShareContext provides
            com.android.purebilibili.feature.share.bangumiReplyShareContext(
                episodeId = currentEpisode.id,
                title = detail.title,
                cover = currentEpisode.cover,
            ),
    ) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val ownsCommentUi = contentMode != BangumiPlayerContentMode.Introduction
    CommentFraudFeedbackHost(
        commentViewModel = commentViewModel,
        enabled = handleCommentFeedback && ownsCommentUi,
    )
    LaunchedEffect(handleCommentFeedback, ownsCommentUi, commentViewModel, context) {
        if (!handleCommentFeedback || !ownsCommentUi) return@LaunchedEffect
        commentViewModel.sendErrorEvents.collect { message ->
            AppStatusPillBus.showOrToast(context, message, longDuration = true)
        }
    }
    val showIdentityDecorations by com.android.purebilibili.core.store.SettingsManager
        .getCommentMemberDecorationsEnabled(context).collectAsStateWithLifecycle(initialValue = false)
    val isCourse = detail.seasonType == 10
    val usePortraitIntroduction = !isCourse && !isLargeScreenLayout
    val isFollowing = isBangumiFollowed(detail.userStatus)
    var showFollowStatusDialog by remember { mutableStateOf(false) }
    var showEpisodeSheet by rememberSaveable(detail.seasonId) { mutableStateOf(false) }
    var showDetailPanel by rememberSaveable(detail.seasonId) { mutableStateOf(false) }
    var showCoverPreview by remember(detail.seasonId) { mutableStateOf(false) }
    val introductionListState = rememberLazyListState()
    FreezeScrollableDuringPredictiveBack(introductionListState)
    val liquidGlassEnabled = LocalAppThemeConfig.current.liquidGlassEnabled
    val commentsOnly = contentMode == BangumiPlayerContentMode.Comments ||
        contentMode == BangumiPlayerContentMode.CommentOverlay
    val showTabBar = contentMode == BangumiPlayerContentMode.Tabs ||
        contentMode == BangumiPlayerContentMode.Comments
    val pagerState = rememberPagerState(pageCount = { if (contentMode == BangumiPlayerContentMode.Tabs) 2 else 1 })
    FreezeScrollableDuringPredictiveBack(pagerState)
    val tabSelectionAnimationSpec = com.android.purebilibili.feature.video.screen.rememberVideoContentTabSelectionAnimationSpec()
    val pagerInteractions = remember(pagerState) { MutableInteractionSource() }
    val pagerDragHeld by pagerInteractions.collectIsDraggedAsState()
    val scope = rememberCoroutineScope()
    val selectionBackdropSource = com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource()
    val selectionBackdrop = selectionBackdropSource.backdrop
    val indicatorPositionProvider = remember(pagerState) {
        { pagerState.tabIndicatorPosition }
    }
    val subReplyState by commentViewModel.subReplyState.collectAsStateWithLifecycle()
    val subReplyCoveredBlurProgress = remember(currentEpisode.id) { mutableFloatStateOf(0f) }
    val commentState by commentViewModel.commentState.collectAsStateWithLifecycle()
    val showCommentCount by com.android.purebilibili.core.store.SettingsManager
        .getShowVideoDetailCommentCount(context).collectAsStateWithLifecycle(initialValue = true)
    val commentSubject = if (isCourse) CommentSubjectKey(currentEpisode.id, 33) else CommentSubjectKey(currentEpisode.aid)
    val detailReplyCount = detail.stat?.reply?.coerceIn(0L, Int.MAX_VALUE.toLong())?.toInt()
    val displayedReplyCount = commentState.resolveReplyCount(commentSubject, detailReplyCount)
    val commentTabTitle = if (showCommentCount && displayedReplyCount != null) {
        stringResource(R.string.w12_comments_count_fmt, com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, displayedReplyCount.toLong()))
    } else {
        stringResource(R.string.w12_comments)
    }
    // Seed geometry from detail metadata, not from later comment-state emissions.
    val commentMeasurementTitle = if (showCommentCount && detailReplyCount != null) {
        stringResource(R.string.w12_comments_count_fmt, com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, detailReplyCount.toLong()))
    } else if (isCourse && showCommentCount) {
        // Reserve space while the count is unknown, independently of later comment updates.
        stringResource(R.string.w12_comments_count_fmt, "9999.9")
    } else commentTabTitle
    val introLabel = stringResource(R.string.w12_intro)
    val tabs = if (commentsOnly) listOf(commentTabTitle) else listOf(introLabel, commentTabTitle)
    val commentListState = key(currentEpisode.id) { rememberLazyListState() }
    FreezeScrollableDuringPredictiveBack(commentListState)

    var commentInputVisible by rememberSaveable(currentEpisode.id) { mutableStateOf(false) }
    var emotePackages by remember { mutableStateOf<List<EmotePackage>>(emptyList()) }
    LaunchedEffect(commentInputVisible) {
        if (commentInputVisible && emotePackages.isEmpty()) {
            emotePackages = CommentRepository.getEmotePackages().getOrDefault(emptyList())
        }
    }
    var previewImages by remember(currentEpisode.id) { mutableStateOf<List<String>>(emptyList()) }
    var previewIndex by remember(currentEpisode.id) { mutableIntStateOf(0) }
    var previewSourceRect by remember(currentEpisode.id) { mutableStateOf<ImagePreviewSourceAnchor?>(null) }
    var previewPageMotion by remember(currentEpisode.id) { mutableStateOf<ImagePreviewPageMotion?>(null) }
    val threadPreviewPageMotion = remember { ImagePreviewPageMotion() }
    var previewTextContent by remember(currentEpisode.id) { mutableStateOf<ImagePreviewTextContent?>(null) }

    LaunchedEffect(
        currentEpisode.id,
        commentState.composerDrafts.sessionId,
        commentState.composerDrafts.completedSessionId
    ) {
        if (commentState.composerDrafts.completedSessionId == commentState.composerDrafts.sessionId) {
            commentInputVisible = false
        }
    }

    fun openRootCommentComposer() {
        commentViewModel.cancelReply()
        commentViewModel.beginCommentDraft()
        commentInputVisible = true
    }

    fun openReplyComposer(reply: com.android.purebilibili.data.model.response.ReplyItem) {
        commentViewModel.replyTo(reply)
        commentViewModel.beginCommentDraft()
        commentInputVisible = true
    }

    val tabBarHeightPx = remember { mutableIntStateOf(0) }
    val glassTabTopInset = remember(liquidGlassEnabled, showTabBar) {
        { if (liquidGlassEnabled && showTabBar) tabBarHeightPx.intValue.toFloat() else 0f }
    }
    val contentDensity = androidx.compose.ui.platform.LocalDensity.current
    val introContentPadding = remember(contentDensity, glassTabTopInset) {
        com.android.purebilibili.feature.video.screen.videoContentPadding(
            topPx = glassTabTopInset,
            bottom = 32.dp,
            density = contentDensity,
        )
    }
    val tabBarContent: @Composable (Modifier) -> Unit = { tabModifier ->
        VideoContentTabBar(
            tabs = tabs,
            measurementLabels = if (commentsOnly) listOf(commentMeasurementTitle) else listOf(introLabel, commentMeasurementTitle),
            liquidGlassAdaptIndicatorToLabel = true,
            // 仅玻璃外壳补偿动态首槽留白，对齐下方 16dp 起始边距的封面；原生保持默认布局。
            liquidGlassAlignShellStart = true,
            replyCount = displayedReplyCount ?: 0,
            selectedTabIndex = pagerState.tabSelectedPage,
            onTabSelected = { index ->
                scope.launch { animatePagerSelection(pagerState, index, tabSelectionAnimationSpec) }
            },
            sortMode = commentState.sortMode,
            onSortModeChange = commentViewModel::setSortMode,
            onDanmakuSendClick = onDanmakuSendClick,
            danmakuEnabled = danmakuEnabled,
            onDanmakuToggle = onDanmakuToggle,
            showDanmakuActions = showDanmakuActions,
            showNearbyAction = true,
            modifier = tabModifier,
            miuixBackdrop = if (liquidGlassEnabled) selectionBackdrop else null,
            indicatorPositionProvider = indicatorPositionProvider,
            isScrollInProgressProvider = { pagerState.isScrollInProgress },
            isPagerDraggingProvider = { pagerDragHeld },
            pagerTargetPositionProvider = { pagerState.targetPage.toFloat() },
        )
    }

    val isCinemaSeason = detail.seasonType in listOf(2, 3, 5, 7)
    val pgcFollowLabel = stringResource(if (isCinemaSeason) R.string.w12_pgm_follow_cinema else R.string.w12_pgm_follow_anime)
    val compactFollowButtonHeight = if (contentDensity.fontScale <= 1.5f) {
        Modifier.height(32.dp)
    } else {
        Modifier
    }
    val followButton: @Composable () -> Unit = {
        AppButton(
            onClick = {
                if (isCourse) {
                    if (isFollowing) {
                        onFollowStatusSelect(BANGUMI_FOLLOW_STATUS_UNFOLLOW)
                    } else {
                        onFollowStatusSelect(BANGUMI_FOLLOW_STATUS_WATCHING)
                    }
                } else {
                    if (isFollowing) {
                        showFollowStatusDialog = true
                    } else {
                        onFollowStatusSelect(BANGUMI_FOLLOW_STATUS_WATCHING)
                    }
                }
            },
            modifier = Modifier
                .widthIn(max = 140.dp)
                .then(compactFollowButtonHeight),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
            colors = if (isFollowing) {
                ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = AppContentColors.secondaryText(),
                )
            } else {
                ButtonDefaults.buttonColors(
                    containerColor = resolveFilledButtonContainerColor(MaterialTheme.colorScheme),
                    contentColor = resolveFilledButtonContentColor(MaterialTheme.colorScheme)
                )
            }
        ) {
            val followLabel = if (isCourse) {
                if (isFollowing) stringResource(R.string.w12_pgm_followed_prefix_fmt, stringResource(R.string.w12_favorite)) else stringResource(R.string.w12_favorite)
            } else {
                if (isFollowing) stringResource(R.string.w12_pgm_followed_prefix_fmt, pgcFollowLabel) else pgcFollowLabel
            }
            AppText(
                text = followLabel,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    val playbackHeading: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            AppText(
                text = detail.title,
                modifier = Modifier.weight(1f).clickable(enabled = !isCourse) { showDetailPanel = true },
                style = if (usePortraitIntroduction) {
                    MaterialTheme.typography.titleMedium
                } else {
                    MaterialTheme.typography.titleLarge
                },
                fontWeight = FontWeight.Bold,
                maxLines = if (usePortraitIntroduction) 1 else Int.MAX_VALUE,
                overflow = TextOverflow.Ellipsis,
            )
            followButton()
        }

        if (!usePortraitIntroduction && detail.subtitle.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            AppText(
                text = detail.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (!usePortraitIntroduction) {
            Spacer(modifier = Modifier.height(4.dp))

            val currentPlayingLabel = listOf(currentEpisode.title, currentEpisode.longTitle)
                .filter { it.isNotBlank() }
                .joinToString(" ")
            AppText(
                text = stringResource(R.string.w12_pgm_now_playing_fmt, currentPlayingLabel),
                style = MaterialTheme.typography.bodyMedium,
                color = AppContentColors.accent(),
            )

        }
        if (isCourse) {
            val accessLabel = stringResource(
                when {
                    currentEpisode.playable || currentEpisode.episodeCanView -> R.string.w12_pgm_can_preview
                    detail.hasPaid -> R.string.w12_pgm_purchased
                    else -> R.string.w12_pgm_buy_to_watch
                }
            )
            AppText(
                text = accessLabel,
                style = MaterialTheme.typography.bodySmall,
                color = if (currentEpisode.playable || currentEpisode.episodeCanView) {
                    AppContentColors.accent()
                } else {
                    AppContentColors.secondaryText()
                }
            )
        }
    }
    if (showEpisodeSheet) {
        com.android.purebilibili.feature.bangumi.EpisodeSelectionSheet(
            detail = detail,
            onDismiss = { showEpisodeSheet = false },
            onEpisodeClick = { episode ->
                onEpisodeClick(episode)
                showEpisodeSheet = false
            },
            onSeasonClick = onSeasonClick,
            currentEpisodeId = currentEpisode.id,
        )
    }
    val episodeHaptic = rememberHapticFeedback(AppHapticScene.MENUS)
    val episodeSelectionItems: LazyListScope.() -> Unit = {
        // 剧集选择
        if (!detail.episodes.isNullOrEmpty()) {
            val allEpisodes = detail.episodes.orEmpty()
            item {
                AppHorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                )

                // 选集标题与更新信息；辅助文案使用较小主题字阶，窄屏按项换行。
                val updateDescription = detail.newEp?.desc.orEmpty()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                episodeHaptic(HapticType.LIGHT)
                                showEpisodeSheet = true
                            }
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        AppText(
                            text = stringResource(R.string.sm_bgm_collection),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        if (usePortraitIntroduction) {
                            AppText(
                                text = stringResource(R.string.w12_pgm_now_playing_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = AppContentColors.secondaryText(),
                                maxLines = 1,
                                softWrap = false,
                            )
                            AppText(
                                text = currentEpisode.longTitle.ifBlank { currentEpisode.title },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                            )
                        } else {
                            AppText(
                                text = stringResource(R.string.w12_pgm_episodes_tab_fmt, allEpisodes.size),
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText(),
                            )
                        }
                        if (updateDescription.isNotBlank()) {
                            AppText(
                                text = updateDescription,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = AppContentColors.accent(),
                            )
                        }
                    }

                }
            }

            // 对于超长剧集，添加范围选择器
            if (allEpisodes.size > 50) {
                item {
                    val episodesPerPage = 50
                    val totalPages = (allEpisodes.size + episodesPerPage - 1) / episodesPerPage
                    val currentEpisodeIndex = allEpisodes.indexOfFirst { it.id == currentEpisode.id }
                    var selectedPage by rememberSaveable(detail.seasonId, currentEpisode.id, allEpisodes.size) {
                        mutableIntStateOf(currentEpisodeIndex.coerceAtLeast(0) / episodesPerPage)
                    }
                    val pageListState = rememberLazyListState(initialFirstVisibleItemIndex = selectedPage)
                    FreezeScrollableDuringPredictiveBack(pageListState)
                    LaunchedEffect(selectedPage, totalPages) {
                        pageListState.animateScrollToItem(selectedPage.coerceIn(0, (totalPages - 1).coerceAtLeast(0)))
                    }

                    // 范围选择器
                    LazyRow(
                        state = pageListState,
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        items(totalPages, key = { it }) { page ->
                            val start = page * episodesPerPage + 1
                            val end = minOf((page + 1) * episodesPerPage, allEpisodes.size)
                            val isCurrentPage = page == selectedPage
                            val selection = AppInteractionColors.miuixContentSelection()

                            AppSurface(
                                onClick = {
                                    if (page != selectedPage) {
                                        episodeHaptic(HapticType.LIGHT)
                                        selectedPage = page
                                    }
                                },
                                color = if (isCurrentPage) selection?.backgroundColor ?: AppContentColors.accent()
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                shape = AppShapes.container(ContainerLevel.Dialog)
                            ) {
                                AppText(
                                    text = "$start-$end",
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isCurrentPage) selection?.contentColor ?: AppContentColors.onAccent()
                                        else AppContentColors.secondaryText(),
                                )
                            }
                        }
                    }

                    // 当前页的剧集
                    val pageStart = selectedPage * episodesPerPage
                    val pageEnd = minOf(pageStart + episodesPerPage, allEpisodes.size)
                    val pageEpisodes = allEpisodes.subList(pageStart, pageEnd)

                    BangumiEpisodeChoices(
                        episodes = pageEpisodes,
                        currentEpisodeId = currentEpisode.id,
                        isCourse = isCourse,
                        isLargeScreenLayout = isLargeScreenLayout,
                        onEpisodeClick = onEpisodeClick,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    BangumiEpisodeActionsRow(
                        allEpisodes = allEpisodes,
                        onEpisodeClick = onEpisodeClick,
                        onShowAll = { showEpisodeSheet = true },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            } else {
                // 普通剧集列表
                item {
                    BangumiEpisodeChoices(
                        episodes = allEpisodes,
                        currentEpisodeId = currentEpisode.id,
                        isCourse = isCourse,
                        isLargeScreenLayout = isLargeScreenLayout,
                        onEpisodeClick = onEpisodeClick,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    BangumiEpisodeActionsRow(
                        allEpisodes = allEpisodes,
                        onEpisodeClick = onEpisodeClick,
                        onShowAll = { showEpisodeSheet = true },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
        }

    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (showDetailPanel) {
            BangumiIntroductionPanel(
                detail = detail,
                onDismiss = { showDetailPanel = false },
                onUserClick = { id -> onUserClick?.invoke(id) },
                onOpenWeb = { url, _ -> onCommentUrlClick?.invoke(url) },
                onOpenArticle = { id, _ -> onCommentUrlClick?.invoke("https://www.bilibili.com/read/cv$id") },
                onTagClick = { tag ->
                    onCommentUrlClick?.invoke("https://search.bilibili.com/all?keyword=${android.net.Uri.encode(tag)}")
                },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                // 玻璃采样必须覆盖标签坐标并包含实色背景，且不能录入玻璃控件自身。
                // 玻璃分页覆盖完整内容区，顶部间距放入列表内，滚动内容可经过标签背后。
                // 原生 MD3/Miuix 仍按 Column 顺序放置标签与分页内容。
                .then(
                    if (liquidGlassEnabled) {
                        Modifier
                            .then(selectionBackdropSource.modifier)
                            .background(MaterialTheme.colorScheme.background)
                    } else Modifier
                )
                .commentThreadNavigationBlur {
                    if (ownsCommentUi && subReplyState.visible) subReplyCoveredBlurProgress.floatValue else 0f
                }
        ) {
        if (showTabBar && !liquidGlassEnabled) {
            tabBarContent(Modifier.fillMaxWidth())
        }

        HorizontalPager(
            state = pagerState,
            userScrollEnabled = false,
            modifier = Modifier
                .weight(1f)
                .verticalPriorityHorizontalPagerSwipe(
                    state = pagerState,
                    enabled = contentMode == BangumiPlayerContentMode.Tabs,
                    dragInteractionSource = pagerInteractions,
                    settleAnimationSpec = tabSelectionAnimationSpec.takeIf { liquidGlassEnabled },
                ),
        ) { page ->
            when (if (commentsOnly) 1 else page) {
                0 -> LazyColumn(
                    state = introductionListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = introContentPadding
                ) {
        if (isLargeScreenLayout) {
            item(key = "playback_heading") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (!isCourse && detail.cover.isNotBlank()) {
                        BangumiSeasonPoster(
                            detail = detail,
                            onPreviewCover = { showCoverPreview = true },
                            modifier = Modifier.width(BangumiCompactPosterWidth),
                        )
                    }
                    Column(Modifier.weight(1f)) { playbackHeading() }
                }
            }
            episodeSelectionItems()
        }
        // 手机番剧直接展示海报简介；课程与大屏保留原有信息布局。
        if (usePortraitIntroduction) {
            item {
                BangumiPortraitIntroduction(
                    detail = detail,
                    heading = playbackHeading,
                    onShowDetails = { showDetailPanel = true },
                    onPreviewCover = { showCoverPreview = true },
                    modifier = Modifier.padding(16.dp),
                )
            }
        } else {
            // 标题和信息
            item {
                Column(modifier = Modifier.padding(16.dp)) {
                    // UP 主信息（课堂/课程或合作视频）
                    detail.upInfo?.let { up ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = onUserClick != null && up.mid > 0L) {
                                    onUserClick?.invoke(up.mid)
                                }
                                .padding(bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PageAwareAsyncImage(
                                model = FormatUtils.fixImageUrl(up.avatar),
                                contentDescription = up.uname,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                AppText(
                                    text = up.uname,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val subText = if (up.follower > 0L) {
                                    stringResource(R.string.w12_followers_fmt, com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, up.follower))
                                } else {
                                    up.brief.orEmpty()
                                }
                                if (subText.isNotBlank()) {
                                    AppText(
                                        text = subText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AppContentColors.secondaryText(),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    if (detail.cooperators.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                            contentPadding = PaddingValues(bottom = 10.dp)
                        ) {
                            items(detail.cooperators, key = { it.mid }) { cooperator ->
                                Row(
                                    modifier = Modifier
                                        .sizeIn(minHeight = 48.dp)
                                        .clickable(enabled = cooperator.mid > 0L && onUserClick != null) {
                                            onUserClick?.invoke(cooperator.mid)
                                        },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    PageAwareAsyncImage(
                                        model = FormatUtils.fixImageUrl(cooperator.avatar),
                                        contentDescription = cooperator.uname,
                                        modifier = Modifier.size(32.dp).clip(CircleShape),
                                        contentScale = ContentScale.Crop
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        AppText(
                                            text = cooperator.uname,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        cooperator.role?.takeIf { it.isNotBlank() }?.let {
                                            AppText(
                                                text = it,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = AppContentColors.secondaryText()
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (!isLargeScreenLayout) playbackHeading()

                    Spacer(modifier = Modifier.height(8.dp))

                    detail.stat?.let { stat ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val statText = if (isCourse) {
                                val playText = stringResource(R.string.w12_views_stat_fmt, com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, stat.views))
                                val favText = if (stat.favorites > 0L) stringResource(R.string.w12_favorites_dot_stat_fmt, com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, stat.favorites)) else ""
                                playText + favText
                            } else {
                                stringResource(R.string.w12_pgm_views_dm_fmt, com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, stat.views), com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, stat.danmakus))
                            }
                            AppText(
                                text = statText,
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText()
                            )
                        }
                    }
                }
            }
        }

        if (!isCourse) {
            item {
                var confirmTriple by remember(currentEpisode.id) { mutableStateOf(false) }
                val actionColor = MaterialTheme.colorScheme.primary
                val episodeActionEnabled = currentEpisode.aid > 0L && !tripleInProgress
                val actionButtonHorizontalPadding = 2.dp
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        BiliActionButton(
                            icon = if (likeStatusKnown && isLiked) Icons.Rounded.ThumbUp else Icons.Outlined.ThumbUp,
                            text = if (tripleInProgress) stringResource(R.string.w12_processing) else detail.stat?.likes?.let(FormatUtils::formatStat) ?: stringResource(R.string.w12_like),
                            isActive = likeStatusKnown && isLiked,
                            activeColor = actionColor,
                            enabled = episodeActionEnabled && likeStatusKnown,
                            onClick = onToggleLike,
                            onLongClick = if (currentEpisode.id > 0L && !tripleInProgress) {
                                { confirmTriple = true }
                            } else null,
                            horizontalPadding = actionButtonHorizontalPadding,
                        )
                    }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        BiliActionButton(
                            icon = AppIcons.BiliCoin,
                            text = detail.stat?.coins?.let(FormatUtils::formatStat) ?: stringResource(R.string.w12_coin),
                            isActive = coinCount > 0,
                            activeColor = actionColor,
                            enabled = episodeActionEnabled,
                            onClick = onCoin,
                            horizontalPadding = actionButtonHorizontalPadding,
                        )
                    }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        BiliActionButton(
                            icon = if (isFavorited == true) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                            text = detail.stat?.favorite?.let(FormatUtils::formatStat) ?: stringResource(R.string.w12_favorite),
                            isActive = isFavorited == true,
                            activeColor = actionColor,
                            enabled = episodeActionEnabled,
                            onClick = onFavorite,
                            horizontalPadding = actionButtonHorizontalPadding,
                        )
                    }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        BiliActionButton(
                            icon = rememberAppWatchLaterIcon(),
                            text = stringResource(if (watchLaterBusy) R.string.w12_processing else if (inWatchLater == true) R.string.w12_added else R.string.w12_watchlater_action),
                            isActive = inWatchLater == true,
                            activeColor = actionColor,
                            enabled = currentEpisode.aid > 0L && !watchLaterBusy,
                            onClick = onWatchLater,
                            horizontalPadding = actionButtonHorizontalPadding,
                        )
                    }
                    val canDownloadEpisode = detail.rights?.allowDownload != 0 && currentEpisode.cid > 0L
                    val isEpisodeDownloaded = currentEpisodeDownloadProgress >= 1f
                    val isEpisodeDownloading = currentEpisodeDownloadProgress in 0f..0.99f
                    val downloadLabel = when {
                        isEpisodeDownloaded -> stringResource(R.string.w12_cached)
                        isEpisodeDownloading -> "${(currentEpisodeDownloadProgress * 100).toInt()}%"
                        else -> stringResource(R.string.w12_cache)
                    }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        BiliActionButton(
                            icon = if (isEpisodeDownloaded) Icons.Outlined.Check else rememberAppDownloadIcon(),
                            text = downloadLabel,
                            isActive = isEpisodeDownloaded || isEpisodeDownloading,
                            activeColor = actionColor,
                            enabled = canDownloadEpisode,
                            onClick = onDownloadClick,
                            horizontalPadding = actionButtonHorizontalPadding,
                        )
                    }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        BiliActionButton(
                            icon = rememberAppShareIcon(),
                            text = detail.stat?.share?.let(FormatUtils::formatStat) ?: stringResource(R.string.w12_share),
                            isActive = false,
                            activeColor = actionColor,
                            onClick = onShareClick,
                            horizontalPadding = actionButtonHorizontalPadding,
                        )
                    }

                }
                if (confirmTriple) {
                    AppAlertDialog(
                        onDismissRequest = { confirmTriple = false },
                        title = { AppText(stringResource(R.string.w12_triple_title)) },
                        text = { AppText(stringResource(R.string.w12_pgm_triple_desc)) },
                        confirmButton = {
                            com.android.purebilibili.core.ui.AppDialogAction(onClick = { confirmTriple = false; onTriple() }) { AppText(stringResource(R.string.w12_confirm)) }
                        },
                        dismissButton = {
                            com.android.purebilibili.core.ui.AppDialogAction(onClick = { confirmTriple = false }) { AppText(stringResource(R.string.w12_cancel)) }
                        },
                    )
                }
            }
        }

        if (isCourse) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AppButton(
                        onClick = onDownloadClick,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = AppContentColors.secondaryText()
                        )
                    ) {
                        AppText(stringResource(R.string.w12_pgm_cache_course))
                    }
                    AppButton(
                        onClick = onShareClick,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = AppContentColors.secondaryText()
                        )
                    ) {
                        AppText(stringResource(R.string.w12_pgm_share_course))
                    }
                }
            }
        }

        if (!isCourse && detail.seasons.orEmpty().count { it.seasonId > 0L } > 1) {
            item {
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    AppText(
                        stringResource(R.string.w12_pgm_related_seasons),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(detail.seasons.orEmpty().filter { it.seasonId > 0L }.distinctBy { it.seasonId }, key = { it.seasonId }) { season ->
                            val selected = season.seasonId == detail.seasonId
                            val selection = AppInteractionColors.miuixContentSelection()
                            val buttonColors = AppTextButtonDefaults.colors()
                            val hasTintedSelectionBackground = selected && selection != null
                            AppTextButton(
                                onClick = { onSeasonClick(season.seasonId) },
                                enabled = !selected,
                                colors = if (hasTintedSelectionBackground) buttonColors.copy(
                                    disabledContainerColor = selection.backgroundColor,
                                    disabledContentColor = selection.contentColor,
                                ) else buttonColors,
                                contentPadding = PaddingValues(
                                    horizontal = if (hasTintedSelectionBackground) 10.dp else 0.dp,
                                    vertical = 6.dp,
                                ),
                            ) {
                                val title = season.seasonTitle.ifBlank { season.title }.ifBlank { stringResource(R.string.w12_pgm_season_fallback) }
                                // The current season is non-clickable but remains selected,
                                // so preserve its accent instead of the disabled button tint.
                                CompositionLocalProvider(
                                    com.android.purebilibili.core.ui.LocalAppButtonSlotColorCorrectionEnabled provides !selected,
                                ) {
                                    AppText(
                                        if (selected) stringResource(R.string.w12_live_quality_current_fmt, title) else title,
                                        color = if (selected) selection?.contentColor ?: AppContentColors.accent()
                                            else AppContentColors.primaryText(),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!isLargeScreenLayout) episodeSelectionItems()
        if (!isCourse && detail.section.orEmpty().any { !it.episodes.isNullOrEmpty() }) {
            item(key = "supplementary_episodes") {
                BangumiSupplementarySections(
                    detail = detail,
                    currentEpisodeId = currentEpisode.id,
                    onEpisodeClick = onEpisodeClick,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
        }

        // 简介
        if (!usePortraitIntroduction && detail.evaluate.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(16.dp))
                AppText(
                    text = stringResource(R.string.w12_intro),
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                var descriptionExpanded by rememberSaveable(detail.seasonId) { mutableStateOf(false) }
                var descriptionHasOverflow by remember(detail.seasonId, detail.evaluate) { mutableStateOf(false) }
                AppText(
                    text = detail.evaluate,
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppContentColors.secondaryText(),
                    maxLines = if (isLargeScreenLayout && !descriptionExpanded) 3 else Int.MAX_VALUE,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { result ->
                        if (!descriptionExpanded) descriptionHasOverflow = result.hasVisualOverflow
                    },
                )
                if (isLargeScreenLayout && (descriptionHasOverflow || descriptionExpanded)) {
                    AppTextButton(
                        onClick = { descriptionExpanded = !descriptionExpanded },
                        modifier = Modifier.padding(horizontal = 8.dp),
                    ) {
                        AppText(stringResource(if (descriptionExpanded) R.string.w12_intro_collapse else R.string.w12_intro_expand))
                    }
                }
            }
        }

        // 课程概述图片 (PUGV brief images)
        if (!detail.briefImgs.isNullOrEmpty()) {
            item {
                Spacer(modifier = Modifier.height(16.dp))
                AppText(
                    text = stringResource(R.string.w12_pgm_course_overview),
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    detail.briefImgs.orEmpty().forEach { briefImg ->
                        if (briefImg.url.isNotBlank()) {
                            val ratio = (1f / briefImg.aspectRatio.coerceAtLeast(0.1f)).coerceIn(0.2f, 5f)
                            PageAwareAsyncImage(
                                model = FormatUtils.resolveVideoCoverUrl(
                                    briefImg.url,
                                    useLowQuality = false
                                ),
                                contentDescription = null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(ratio)
                                    .clip(AppShapes.container(ContainerLevel.Card)),
                                contentScale = ContentScale.FillWidth
                            )
                        }
                    }
                }
            }
        }
                }

                1 -> {
                    val hasComments = if (isCourse) (currentEpisode.id > 0L || currentEpisode.aid > 0L) else currentEpisode.aid > 0L
                    if (hasComments) {
                        // 剧集切换后重建列表和搜索状态，不沿用上一集的滚动位置。
                        key(currentEpisode.id) {
                            BangumiCommentPanel(
                                viewModel = commentViewModel,
                                listState = commentListState,
                                modifier = Modifier.fillMaxSize(),
                                isVideoPlaying = isVideoPlaying,
                                isLiked = isLiked,
                                likeStatusKnown = likeStatusKnown,
                                isFavorited = isFavorited == true,
                                isCoined = coinCount > 0,
                                onLikeClick = onToggleLike,
                                onFavoriteClick = onFavorite,
                                onCoinClick = onCoin,
                                onShareClick = onShareClick,
                                showActionButtons = !isCourse,
                                topContentInsetPx = glassTabTopInset,
                                showIdentityDecorations = showIdentityDecorations,
                                onRootCommentClick = ::openRootCommentComposer,
                                onReplyClick = ::openReplyComposer,
                                onUserClick = onUserClick ?: {},
                                onCommentUrlClick = { url -> onCommentUrlClick?.invoke(url) },
                                onTimestampClick = onTimestampClick,
                                maxTimestampMs = currentEpisode.duration.takeIf { it > 0L },
                                onImagePreview = { images, index, rect, textContent ->
                                    previewImages = images
                                    previewIndex = index
                                    previewSourceRect = rect
                                    previewPageMotion = null
                                    previewTextContent = textContent
                                },
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            AppText(
                                text = stringResource(R.string.w12_pgm_no_comments_area),
                                color = AppContentColors.secondaryText()
                            )
                        }
                    }
                }
            }
        }
        }
        // 玻璃标签不能录入自己的采样层，必须作为 Column 的兄弟节点绘制。
        if (liquidGlassEnabled && showTabBar) {
            tabBarContent(
                Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .onSizeChanged { tabBarHeightPx.intValue = it.height }
                    .commentThreadNavigationBlur {
                        if (subReplyState.visible) subReplyCoveredBlurProgress.floatValue else 0f
                    }
            )
        }
        }
    }

    if (showFollowStatusDialog) {
        AppAlertDialog(
            onDismissRequest = { showFollowStatusDialog = false },
            title = { AppText(stringResource(R.string.w12_pgm_follow_status_title_fmt, pgcFollowLabel)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BANGUMI_FOLLOW_STATUS_OPTIONS.asReversed().forEach { option ->
                        AppSingleChoiceRow(
                            selected = detail.userStatus?.followStatus == option.status,
                            enabled = detail.userStatus?.followStatus != option.status,
                            onClick = {
                                showFollowStatusDialog = false
                                onFollowStatusSelect(option.status)
                            },
                            shape = AppShapes.container(ContainerLevel.Chip),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            AppText(
                                text = option.label,
                                color = AppSurfaceTokens.onSurfaceContainerHigh(),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        showFollowStatusDialog = false
                        onFollowStatusSelect(BANGUMI_FOLLOW_STATUS_UNFOLLOW)
                    }
                ) {
                    AppText(stringResource(if (detail.seasonType in listOf(2, 3, 5, 7)) R.string.w12_pgm_unfollow_cinema else R.string.w12_pgm_unfollow_anime))
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { showFollowStatusDialog = false }) {
                    AppText(stringResource(R.string.w12_close))
                }
            }
        )
    }

    if (ownsCommentUi) SubReplySheet(
        state = subReplyState,
        sheetSurfaceModifier = threadPreviewPageMotion.backdropModifier,
        emoteMap = emptyMap(),
        onDismiss = commentViewModel::closeSubReply,
        onCoveredBlurProgressChange = { subReplyCoveredBlurProgress.floatValue = it },
        onLoadMore = commentViewModel::loadMoreSubReplies,
        onRefresh = commentViewModel::refreshSubReplies,
        onSortModeChange = commentViewModel::setSubReplySortMode,
        onCommentLike = rememberCommentLikeAction(commentViewModel::likeComment),
        onCommentHate = commentViewModel::hateComment,
        hatedComments = commentState.hatedComments,
        onDeleteComment = commentViewModel::deleteComment,
        onDissolveStart = commentViewModel::startDissolve,
        showIdentityDecorations = showIdentityDecorations,
        onAvatarClick = { mid ->
            mid.toLongOrNull()?.let {
                commentViewModel.closeSubReply()
                onUserClick?.invoke(it)
            }
        },
        pinnedReplyIds = commentState.pinnedReplyIds,
        menuCallbacks = commentViewModel.replyMenuCallbacks(),
        likedComments = commentState.likedComments,
        currentMid = commentState.currentMid,
        showUpFlag = commentState.showUpFlag,
        onReplyClick = ::openReplyComposer,
        onConversationClick = commentViewModel::openSubReplyConversation,
        onConversationBack = commentViewModel::closeSubReplyConversation,
        onRootCommentClick = ::openRootCommentComposer,
        onUrlClick = onCommentUrlClick,
        onTimestampClick = onTimestampClick,
        onImagePreview = { images, index, rect, textContent ->
            previewImages = images
            previewIndex = index
            previewSourceRect = rect
            previewPageMotion = threadPreviewPageMotion
            previewTextContent = textContent
        }
    )

    if (showCoverPreview) {
        ImagePreviewDialog(
            images = listOf(FormatUtils.fixImageUrl(detail.cover)),
            initialIndex = 0,
            textContent = ImagePreviewTextContent(headline = detail.title),
            publicContent = true,
            onDismiss = { showCoverPreview = false },
        )
    }

    if (previewImages.isNotEmpty()) {
        ImagePreviewDialog(
            images = previewImages,
            initialIndex = previewIndex,
            sourceRect = previewSourceRect?.rect,
            sourceRects = previewSourceRect?.galleryRects.orEmpty(),
            sourceKey = previewSourceRect?.sourceKey,
            sourcePageMotion = previewPageMotion,
            sourceCornerRadiusDp = previewSourceRect?.cornerRadiusDp
                ?: AppShapes.containerCornerDp(ContainerLevel.Field).value,
            textContent = previewTextContent,
            onDismiss = { previewImages = emptyList() }
        )
    }

    val composerSessionId = commentState.composerDrafts.sessionId
    val composerReplyRpid = commentState.replyTarget?.rpid
    val composerDraft = commentState.composerDrafts.drafts[commentComposerDraftKey(composerReplyRpid)]
    val composerKey = remember(currentEpisode.id, currentEpisode.aid, isCourse, composerReplyRpid, composerSessionId) {
        "bangumi:${if (isCourse) currentEpisode.id else currentEpisode.aid}:${if (isCourse) 33 else 1}:$composerReplyRpid:$composerSessionId"
    }
    CommentInputDialog(
        visible = commentInputVisible,
        draftKey = composerKey,
        onDismiss = {
            if (commentViewModel.commentState.value.composerDrafts.sessionId == composerSessionId) {
                commentInputVisible = false
                commentViewModel.cancelReply()
            }
        },
        onSend = { message, imageUris, syncToDynamic ->
            val latest = commentViewModel.commentState.value
            if (commentInputVisible && latest.composerDrafts.sessionId == composerSessionId &&
                latest.composerDrafts.completedSessionId != composerSessionId &&
                latest.replyTarget?.rpid == composerReplyRpid && !latest.isSending
            ) {
                commentViewModel.updateCommentDraft(
                    composerSessionId, composerReplyRpid, message, imageUris, syncToDynamic
                )
                commentViewModel.sendComment(message, imageUris, syncToDynamic)
            }
        },
        isSending = commentState.isSending,
        replyToName = commentState.replyTarget?.member?.uname,
        inputHint = if (commentState.replyTarget == null) commentState.rootInputHint else commentState.childInputHint,
        canInputComment = commentState.canInputComment,
        initialText = composerDraft?.text.orEmpty(),
        initialImageUris = composerDraft?.imageUris.orEmpty(),
        initialSyncToDynamic = composerDraft?.syncToDynamic ?: false,
        onDraftChange = { text, images, sync ->
            commentViewModel.updateCommentDraft(composerSessionId, composerReplyRpid, text, images, sync)
        },
        currentVideoPositionMsProvider = currentVideoPositionMsProvider,
        bpxVideoContextProvider = {
            com.android.purebilibili.core.plugin.bpx.BpxComposerVideoContext(
                bvid = currentEpisode.bvid,
                aid = currentEpisode.aid,
                cid = currentEpisode.cid,
                title = currentEpisode.longTitle.ifBlank { currentEpisode.title },
                durationSec = (currentEpisode.duration / 1000L).coerceAtLeast(0L),
                url = if (currentEpisode.id > 0L) "https://www.bilibili.com/bangumi/play/ep${currentEpisode.id}" else "",
            )
        },
        emotePackages = emotePackages,
    )
    }
}

/**
 * 可选择的集数卡片
 */
@Composable
fun EpisodeChipSelectable(
    episode: BangumiEpisode,
    isSelected: Boolean,
    isCourse: Boolean = false,
    onClick: () -> Unit
) {
    val selectedColors = AppInteractionColors.miuixContentSelection()
        ?: resolveAdaptivePrimaryAccentColors(MaterialTheme.colorScheme)

    if (isCourse) {
        AppSurface(
            modifier = Modifier
                .width(180.dp)
                .heightIn(min = 68.dp)
                .clickable(onClick = onClick),
            shape = AppShapes.container(ContainerLevel.Card),
            color = if (isSelected) {
                selectedColors.backgroundColor
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    AppText(
                        text = episode.title.ifEmpty { stringResource(R.string.w12_pgm_ep_lec_fmt, episode.id) },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) selectedColors.contentColor else AppContentColors.primaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (episode.badge.isNotBlank()) {
                        Spacer(modifier = Modifier.width(4.dp))
                        BangumiEpisodeBadge(episode.badge)
                    }
                }
                if (episode.longTitle.isNotBlank()) {
                    AppText(
                        text = episode.longTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) {
                            selectedColors.contentColor.copy(alpha = 0.8f)
                        } else {
                            AppContentColors.secondaryText()
                        },
                    )
                }
            }
        }
    } else {
        AppSurface(
            modifier = Modifier.clickable(onClick = onClick),
            shape = AppShapes.container(ContainerLevel.Chip),
            color = if (isSelected) selectedColors.backgroundColor else MaterialTheme.colorScheme.surfaceVariant
        ) {
            AppText(
                text = episode.title.ifEmpty { stringResource(R.string.w12_pgm_ep_hua_fmt, episode.id) },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                color = if (isSelected) selectedColors.contentColor else AppContentColors.primaryText(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}

@Composable
private fun BangumiEpisodeActionsRow(
    allEpisodes: List<BangumiEpisode>,
    onEpisodeClick: (BangumiEpisode) -> Unit,
    onShowAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val episodeHaptic = rememberHapticFeedback(AppHapticScene.MENUS)
    var showJumpDialog by remember { mutableStateOf(false) }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
    ) {
        if (allEpisodes.size > 50) {
            AppSurface(
                onClick = {
                    episodeHaptic(HapticType.LIGHT)
                    showJumpDialog = true
                },
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = AppShapes.container(ContainerLevel.Pill),
            ) {
                AppText(
                    text = stringResource(R.string.w12_jump_to),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = AppContentColors.secondaryText(),
                )
            }
        }

        AppSurface(
            onClick = {
                episodeHaptic(HapticType.LIGHT)
                onShowAll()
            },
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = AppShapes.container(ContainerLevel.Pill),
        ) {
            AppText(
                text = stringResource(R.string.w12_pgm_all_episodes_fmt, allEpisodes.size),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelSmall,
                color = AppContentColors.accent(),
            )
        }
    }

    if (showJumpDialog) {
        EpisodeJumpDialog(
            totalEpisodes = allEpisodes.size,
            onJump = { epNumber ->
                val targetEpisode = allEpisodes.getOrNull(epNumber - 1)
                if (targetEpisode != null) {
                    episodeHaptic(HapticType.LIGHT)
                    onEpisodeClick(targetEpisode)
                }
                showJumpDialog = false
            },
            onDismiss = { showJumpDialog = false },
        )
    }
}

/**
 * 快速跳转集数对话框
 */
@Composable
fun EpisodeJumpDialog(
    totalEpisodes: Int,
    onJump: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val invalidEpRangeMsg = stringResource(R.string.w12_pgm_jump_range_err_fmt, totalEpisodes)
    val submitJump: () -> Unit = {
        val epNumber = inputText.toIntOrNull()
        if (epNumber == null || epNumber < 1 || epNumber > totalEpisodes) {
            errorMessage = invalidEpRangeMsg
        } else {
            onJump(epNumber)
        }
    }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(stringResource(R.string.w12_pgm_jump_dialog_title)) },
        text = {
            Column {
                AppOutlinedTextField(
                    value = inputText,
                    onValueChange = {
                        inputText = it.filter { char -> char.isDigit() }
                        errorMessage = null
                    },
                    label = { AppText(stringResource(R.string.w12_pgm_jump_input_label_fmt, totalEpisodes)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Go,
                    ),
                    keyboardActions = KeyboardActions(
                        onGo = { submitJump() },
                        onDone = { submitJump() },
                    ),
                    isError = errorMessage != null,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMessage != null) {
                    AppText(
                        text = errorMessage!!,
                        color = AppContentColors.error(),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        },
        confirmButton = {
            AppDialogAction(onClick = submitJump) {
                AppText(stringResource(R.string.w12_jump_to))
            }
        },
        dismissButton = {
            AppDialogAction(onClick = onDismiss) {
                AppText(stringResource(R.string.w12_cancel))
            }
        }
    )
}

/**
 * 错误内容显示
 */
@Composable
fun BangumiErrorContent(
    message: String,
    isVipRequired: Boolean,
    isLoginRequired: Boolean = false,
    canRetry: Boolean,
    onRetry: () -> Unit,
    onLogin: () -> Unit = {}
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp)
        ) {
            // 根据错误类型显示不同图标
            AppText(
                text = when {
                    isVipRequired -> "👑"
                    isLoginRequired -> ""
                    else -> ""
                },
                style = MaterialTheme.typography.displaySmall
            )
            Spacer(modifier = Modifier.height(16.dp))
            AppText(
                text = message,
                style = MaterialTheme.typography.titleMedium,
                color = AppContentColors.primaryText(),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            if (isVipRequired) {
                Spacer(modifier = Modifier.height(8.dp))
                AppText(
                    text = stringResource(R.string.w12_pgm_vip_required_watch),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppContentColors.accent()
                )
            }
            // 登录按钮
            if (isLoginRequired) {
                Spacer(modifier = Modifier.height(24.dp))
                AppButton(
                    onClick = onLogin,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = resolveFilledButtonContainerColor(MaterialTheme.colorScheme),

                        contentColor = resolveFilledButtonContentColor(MaterialTheme.colorScheme)
                    )
                ) {
                    AppText(stringResource(R.string.w12_go_login))
                }
            }
            if (canRetry) {
                Spacer(modifier = Modifier.height(if (isLoginRequired) 12.dp else 24.dp))
                if (isLoginRequired) {
                    AppTextButton(onClick = onRetry) { AppText(stringResource(R.string.w12_retry)) }
                } else {
                    AppButton(onClick = onRetry) { AppText(stringResource(R.string.w12_retry)) }
                }
            }
        }
    }
}
