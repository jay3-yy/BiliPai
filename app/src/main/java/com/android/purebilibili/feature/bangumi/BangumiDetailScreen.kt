// 文件路径: feature/bangumi/BangumiDetailScreen.kt
package com.android.purebilibili.feature.bangumi

import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.app.StatusBarScrollableContent
import com.android.purebilibili.app.rememberStatusBarLazyGridState

import com.android.purebilibili.core.ui.components.rememberContentImageDimFilter
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.resolveFilledButtonContainerColor
import com.android.purebilibili.core.ui.resolveFilledButtonContentColor
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.components.AppSingleChoiceRow
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppHorizontalDivider

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import com.android.purebilibili.core.ui.components.AppLazyRow as LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import com.android.purebilibili.core.ui.components.AppLazyVerticalGrid as LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
//  Material Icons
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.purebilibili.core.theme.resolveAdaptivePrimaryAccentColors
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppHapticScene
import com.android.purebilibili.core.ui.AppInteractionColors
import com.android.purebilibili.core.ui.ImmersiveAppScaffold as AppScaffold
import com.android.purebilibili.core.ui.AppTopBar
import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppStatusBadge
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.util.HapticType
import com.android.purebilibili.core.util.rememberHapticFeedback
import com.android.purebilibili.data.model.response.BangumiDetail
import com.android.purebilibili.data.model.response.BangumiEpisode
import com.android.purebilibili.core.util.LocalWindowSizeClass
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import com.android.purebilibili.core.util.responsiveContentWidth
// [重构] 使用提取的可复用组件
import com.android.purebilibili.feature.bangumi.ui.detail.RatingRow
import com.android.purebilibili.feature.bangumi.ui.detail.rememberBangumiEpisodeProgressLookup
import com.android.purebilibili.feature.bangumi.ui.detail.FollowButton
import com.android.purebilibili.feature.bangumi.ui.detail.SeasonSelector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.skeleton.PosterDetailSkeleton
import com.android.purebilibili.feature.video.screen.VideoDetailBackdropAfterReveal
import com.android.purebilibili.navigation3.BiliPaiNavKey
import com.android.purebilibili.navigation3.NavigationControlMotionGroup
import com.android.purebilibili.navigation3.rememberSystemWindowControlNeighborModifier
import com.android.purebilibili.navigation3.rememberSystemWindowNavigationControl
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults

/**
 * 番剧详情页面
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BangumiDetailScreen(
    seasonId: Long,
    epId: Long = 0,
    mediaId: Long = 0,
    onBack: () -> Unit,
    onEpisodeClick: (Long, BangumiEpisode) -> Unit,  // 点击剧集播放
    onSeasonClick: (Long) -> Unit = {},        //  点击切换季度
    onReviewsClick: (Long, String) -> Unit = { _, _ -> },
    onUserClick: (Long) -> Unit = {},
    viewModel: BangumiViewModel = viewModel(),
    modifier: Modifier = Modifier,
    contentTransitionReady: Boolean = true,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Keep the entering container stable while bounds animate. Never replace loaded content on return.
    val detailState = if (contentTransitionReady) uiState.detailState else BangumiDetailState.Loading
    val contentRevealAlpha = com.android.purebilibili.core.ui.transition.rememberSharedCardDetailRevealAlpha(
        entryKey = seasonId,
        contentTransitionReady = contentTransitionReady,
        contentLoaded = detailState !is BangumiDetailState.Loading,
    )
    val glassEnabled = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled
    val revealComplete by remember(contentRevealAlpha) {
        derivedStateOf { contentRevealAlpha.value >= 1f }
    }

    // 加载详情
    LaunchedEffect(seasonId, epId, mediaId) {
        viewModel.loadSeasonDetail(seasonId = seasonId, epId = epId, mediaId = mediaId)
    }

    AppScaffold(
        modifier = modifier,
        blurContentReady = detailState !is BangumiDetailState.Loading && (!glassEnabled || revealComplete),
        topBar = {
            val isCourse = (detailState as? BangumiDetailState.Success)?.detail?.let {
                it.seasonType == 10
            } == true
            AppTopBar(
                title = stringResource(if (isCourse) R.string.sm_bgm_course_detail else R.string.sm_bgm_detail),
                navigationIcon = {
                    AppIconButton(onClick = onBack) {
                        AppIcon(rememberAppBackIcon(), contentDescription = stringResource(R.string.common_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent
                )
            )
        }
    ) { paddingValues ->
        VideoDetailBackdropAfterReveal(
            reveal = contentRevealAlpha,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                alpha = if (detailState is BangumiDetailState.Loading) 1f else contentRevealAlpha.value
            },
        ) {
            when (val state = detailState) {
                is BangumiDetailState.Loading -> {
                    PosterDetailSkeleton(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(paddingValues),
                    )
                }
                is BangumiDetailState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(paddingValues),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            AppText(
                                text = state.message,
                                color = AppContentColors.error()
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            AppButton(
                                onClick = {
                                    viewModel.loadSeasonDetail(
                                        seasonId = seasonId,
                                        epId = epId,
                                        mediaId = mediaId
                                    )
                                }
                            ) {
                                AppText(stringResource(R.string.common_retry))
                            }
                        }
                    }
                }
                is BangumiDetailState.Success -> {
                    val actionSeasonId = resolveBangumiActionSeasonId(
                        routeSeasonId = seasonId,
                        detailSeasonId = state.detail.seasonId
                    )
                    if (LocalWindowSizeClass.current.shouldUseSplitLayout) {
                        TabletBangumiDetailContent(
                            detail = state.detail,
                            paddingValues = paddingValues,
                            onEpisodeClick = { episode -> onEpisodeClick(actionSeasonId, episode) },
                            onSeasonClick = onSeasonClick,
                            onFollowStatusSelect = { status ->
                                viewModel.updateFollowStatus(actionSeasonId, status)
                            },
                            onReviewsClick = onReviewsClick,
                            onUserClick = onUserClick
                        )
                    } else {
                        MobileBangumiDetailContent(
                            detail = state.detail,
                            paddingValues = paddingValues,
                            onEpisodeClick = { episode -> onEpisodeClick(actionSeasonId, episode) },
                            onSeasonClick = onSeasonClick,
                            onFollowStatusSelect = { status ->
                                viewModel.updateFollowStatus(actionSeasonId, status)
                            },
                            onReviewsClick = onReviewsClick,
                            onUserClick = onUserClick
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BangumiDetailActionRow(
    detail: BangumiDetail,
    buttonMinWidth: Dp,
    onReviewsClick: (Long, String) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable FlowRowScope.(hasReview: Boolean) -> Unit,
) = NavigationControlMotionGroup {
    val review = if (canReviewBangumi(detail.mediaId, detail.rights)) {
        val shape = if (LocalAppUiStyle.current == AppUiStyle.MIUIX) {
            RoundedCornerShape(MiuixButtonDefaults.CornerRadius)
        } else {
            ButtonDefaults.outlinedShape
        }
        rememberSystemWindowNavigationControl(BiliPaiNavKey.BangumiReview(detail.mediaId, detail.title), shape) {
            onReviewsClick(detail.mediaId, detail.title)
        }
    } else null
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        content(this, review != null)
        if (review != null) {
            AppOutlinedButton(
                onClick = review.onClick,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .widthIn(min = buttonMinWidth)
                    .heightIn(min = 48.dp)
                    .then(review.modifier),
            ) {
                AppText(stringResource(R.string.sm_bgm_review), maxLines = 1, softWrap = false)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TabletBangumiDetailContent(
    detail: BangumiDetail,
    paddingValues: PaddingValues,
    onEpisodeClick: (BangumiEpisode) -> Unit,
    onSeasonClick: (Long) -> Unit,
    onFollowStatusSelect: (Int) -> Unit,
    onReviewsClick: (Long, String) -> Unit,
    onUserClick: (Long) -> Unit = {}
) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    // 状态管理
    val context = LocalContext.current
    val isFollowing = isBangumiFollowed(detail.userStatus)
    val coverUrl = if (detail.seasonType == 10) {
        FormatUtils.resolveVideoCoverUrl(detail.cover, useLowQuality = false)
    } else {
        FormatUtils.fixImageUrl(detail.cover)
    }
    var showFollowStatusDialog by remember { mutableStateOf(false) }

    // 选集相关状态
    var showJumpDialog by remember { mutableStateOf(false) }
    var jumpInputText by remember { mutableStateOf("") }
    var jumpErrorMessage by remember { mutableStateOf<String?>(null) }
    var episodesDescending by remember(detail.seasonId) { mutableStateOf(false) }
    var selectedEpisodePage by remember(detail.seasonId, detail.episodes?.size) {
        mutableIntStateOf(0)
    }
    val allEpisodes = detail.episodes.orEmpty()
    val orderedEpisodes = remember(allEpisodes, episodesDescending) {
        orderBangumiEpisodes(allEpisodes, episodesDescending)
    }
    val episodesPerPage = 50
    val episodePageCount = resolveBangumiEpisodePageCount(orderedEpisodes.size, episodesPerPage)
    val displayedEpisodes = remember(orderedEpisodes, selectedEpisodePage) {
        if (episodePageCount <= 1) {
            orderedEpisodes
        } else {
            val safePage = selectedEpisodePage.coerceIn(0, episodePageCount - 1)
            val start = safePage * episodesPerPage
            orderedEpisodes.subList(start, minOf(start + episodesPerPage, orderedEpisodes.size))
        }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
    ) {
        // LEFT PANE: Info & Introduction (40%)
        Column(
            modifier = Modifier
                .weight(4f)
                .fillMaxHeight()
                .padding(end = 24.dp)
                .responsiveContentWidth() // Double check constraint
                .background(MaterialTheme.colorScheme.surface)
        ) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header (Cover + Title)
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Cover
                        PageAwareAsyncImage(
                            colorFilter = rememberContentImageDimFilter(),
                            model = coverUrl,
                            contentDescription = detail.title,
                            modifier = Modifier
                                .width(140.dp)
                                .aspectRatio(0.75f)
                                .clip(AppShapes.container(ContainerLevel.Card)),
                            contentScale = ContentScale.Crop
                        )

                        Spacer(modifier = Modifier.width(16.dp))

                        // Title & Stats
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppText(
                                text = detail.title,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = AppContentColors.primaryText(),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )

                            // Rating
                            detail.rating?.let { rating ->
                                if (rating.score > 0) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        AppIcon(
                                            Icons.Outlined.Star,
                                            contentDescription = null,
                                            tint = AppContentColors.rating(), // Assuming this is available
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        AppText(
                                            text = String.format("%.1f", rating.score),
                                            color = AppContentColors.rating(),
                                            fontWeight = FontWeight.Bold
                                        )
                                        AppText(
                                            text = stringResource(R.string.sm_bgm_rating_count, rating.count),
                                            color = AppContentColors.secondaryText(),
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }

                            // Stats
                            detail.stat?.let { stat ->
                                val isCourse = detail.seasonType == 10
                                val followVerb = stringResource(if (isCourse) R.string.sm_bgm_verb_collect else R.string.sm_bgm_verb_follow)
                                AppText(
                                    text = stringResource(R.string.sm_bgm_stats_line, com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, stat.views), com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, stat.favorites), followVerb),
                                    color = AppContentColors.secondaryText(),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }

                // UP 主信息（课堂/课程或合作视频）
                detail.upInfo?.let { up ->
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(AppShapes.container(ContainerLevel.Card))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                .clickable(enabled = up.mid > 0L) { onUserClick(up.mid) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PageAwareAsyncImage(
                                model = FormatUtils.fixImageUrl(up.avatar),
                                contentDescription = up.uname,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                AppText(
                                    text = up.uname,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val subText = if (up.follower > 0L) {
                                    stringResource(R.string.sm_bgm_followers, com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, up.follower))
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
                }

                // Action Buttons
                item {
                    val isCourse = detail.seasonType == 10
                    val targetEpisode = remember(detail) {
                        val lastEpId = detail.userStatus?.progress?.lastEpId ?: 0L
                        detail.episodes?.firstOrNull { it.id == lastEpId } ?: detail.episodes?.firstOrNull()
                    }
                    val actionButtonMinWidth = (120f * LocalDensity.current.fontScale.coerceAtLeast(1f)).dp
                    BangumiDetailActionRow(
                        detail = detail,
                        buttonMinWidth = actionButtonMinWidth,
                        onReviewsClick = onReviewsClick,
                        modifier = Modifier.fillMaxWidth(),
                    ) { hasReview ->
                        if (targetEpisode != null) {
                            AppButton(
                                onClick = { onEpisodeClick(targetEpisode) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .widthIn(min = actionButtonMinWidth)
                                    .heightIn(min = 48.dp)
                                    .then(if (hasReview) rememberSystemWindowControlNeighborModifier() else Modifier),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = resolveFilledButtonContainerColor(MaterialTheme.colorScheme),
                                    contentColor = resolveFilledButtonContentColor(MaterialTheme.colorScheme)
                                )
                            ) {
                                AppIcon(
                                    Icons.Outlined.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                val playLabel = if (isCourse) {
                                    stringResource(if ((detail.userStatus?.progress?.lastEpId ?: 0L) > 0L) R.string.sm_bgm_continue_learn else R.string.sm_bgm_start_learn)
                                } else {
                                    stringResource(if ((detail.userStatus?.progress?.lastEpId ?: 0L) > 0L) R.string.sm_bgm_continue_watch else R.string.sm_bgm_play_now)
                                }
                                AppText(
                                    text = playLabel,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        // Follow Button
                        AppButton(
                            onClick = {
                                if (isFollowing) {
                                    showFollowStatusDialog = true
                                } else {
                                    onFollowStatusSelect(BANGUMI_FOLLOW_STATUS_WATCHING)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isFollowing || targetEpisode != null) MaterialTheme.colorScheme.surfaceVariant else AppContentColors.accent(),
                                contentColor = if (isFollowing || targetEpisode != null) AppContentColors.secondaryText() else AppContentColors.onAccent()
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(min = actionButtonMinWidth)
                                .heightIn(min = 48.dp)
                                .then(if (hasReview) rememberSystemWindowControlNeighborModifier() else Modifier),
                        ) {
                            AppIcon(
                                if (isFollowing) Icons.Outlined.Check else Icons.Outlined.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            AppText(
                                text = if (isCourse) {
                                    stringResource(if (isFollowing) R.string.sm_bgm_collected else R.string.sm_bgm_verb_collect)
                                } else {
                                    resolveBangumiFollowStatusLabel(detail.userStatus)
                                },
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                item {
                    BangumiDetailMetaSection(detail = detail)
                }

                // Introduction
                if (detail.evaluate.isNotEmpty()) {
                    item {
                        Column {
                            AppText(
                                text = stringResource(R.string.sm_bgm_synopsis),
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            AppText(
                                text = detail.evaluate,
                                color = AppContentColors.secondaryText(),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }

                // 课程概述图片 (PUGV brief images)
                if (!detail.briefImgs.isNullOrEmpty()) {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppText(
                                text = stringResource(R.string.sm_bgm_course_overview),
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium
                            )
                            detail.briefImgs.orEmpty().forEach { briefImg ->
                                if (briefImg.url.isNotBlank()) {
                                    val ratio = (1f / briefImg.aspectRatio.coerceAtLeast(0.1f)).coerceIn(0.2f, 5f)
                                    PageAwareAsyncImage(
                                        colorFilter = rememberContentImageDimFilter(),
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
                if (detail.actors.isNotBlank() || detail.staff.isNotBlank()) {
                    item {
                        BangumiCreditsSection(
                            detail = detail,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // RIGHT PANE: Episodes & Seasons (60%)
        Column(
            modifier = Modifier
                .weight(6f)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha=0.3f)) // Distinct background
        ) {
            // Re-implementing correctly using a single LazyVerticalGrid
            LazyVerticalGrid(
                state = rememberStatusBarLazyGridState(),
                columns = GridCells.Adaptive(160.dp),
                contentPadding = PaddingValues(24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                 // Header: Episodes Title
                 if (allEpisodes.isNotEmpty()) {
                     item(key = "episode_header", contentType = "episode_header", span = { GridItemSpan(maxLineSpan) }) {
                         Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom=8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppText(
                                text = stringResource(R.string.sm_bgm_episodes_count, allEpisodes.size),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AppTextButton(onClick = {
                                    episodesDescending = !episodesDescending
                                    selectedEpisodePage = 0
                                }) { AppText(stringResource(if (episodesDescending) R.string.sm_bgm_order_desc else R.string.sm_bgm_order_asc)) }
                                AppTextButton(onClick = {
                                    jumpInputText = ""
                                    jumpErrorMessage = null
                                    showJumpDialog = true
                                }) { AppText(stringResource(R.string.sm_bgm_jump)) }
                            }
                        }
                     }

                     if (episodePageCount > 1) {
                         item(key = "episode_pages", contentType = "episode_pages", span = { GridItemSpan(maxLineSpan) }) {
                             LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                 items(episodePageCount, key = { it }, contentType = { "bangumi_episode_page_chip" }) { page ->
                                     val selected = page == selectedEpisodePage
                                     AppSurface(
                                         onClick = { selectedEpisodePage = page },
                                         color = if (selected) AppContentColors.accent() else MaterialTheme.colorScheme.surfaceVariant,
                                         shape = AppShapes.container(ContainerLevel.Card)
                                     ) {
                                         AppText(
                                             text = resolveBangumiEpisodePageLabel(
                                                 episodeCount = allEpisodes.size,
                                                 page = page,
                                                 episodesPerPage = episodesPerPage,
                                                 descending = episodesDescending
                                             ),
                                             modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                             style = MaterialTheme.typography.bodySmall,
                                             color = if (selected) AppContentColors.onAccent() else AppContentColors.secondaryText()
                                         )
                                     }
                                 }
                             }
                         }
                     }

                     items(displayedEpisodes, key = { "episode_${it.id}" }, contentType = { "episode_chip" }) { episode ->
                         EpisodeChip(
                             seasonId = detail.seasonId,
                             episode = episode,
                             alignGridTitles = true,
                             progressFraction = rememberBangumiEpisodeProgressLookup()(episode),
                             onClick = { onEpisodeClick(episode) }
                         )
                     }
                 }

                 detail.section.orEmpty()
                     .filter { !it.episodes.isNullOrEmpty() }
                     .forEachIndexed { index, section ->
                         val sectionKey = section.id.takeIf { it > 0L }?.toString() ?: "position_$index"
                         item(key = "section_header_$sectionKey", contentType = "section_header", span = { GridItemSpan(maxLineSpan) }) {
                             AppText(
                                 text = resolveBangumiSectionTitle(section, index),
                                 modifier = Modifier.padding(top = 24.dp, bottom = 8.dp),
                                 style = MaterialTheme.typography.titleLarge,
                                 fontWeight = FontWeight.Bold
                             )
                         }

                         items(section.episodes.orEmpty(), key = { "section_${sectionKey}_episode_${it.id}" }, contentType = { "episode_chip" }) { episode ->
                             EpisodeChip(
                                 seasonId = detail.seasonId,
                                 episode = episode,
                                 alignGridTitles = true,
                                 progressFraction = rememberBangumiEpisodeProgressLookup()(episode),
                                 onClick = { onEpisodeClick(episode) }
                             )
                         }
                     }

                 // Related Seasons
                 if (!detail.seasons.isNullOrEmpty() && detail.seasons.orEmpty().size > 1) {
                     item(key = "related_seasons_header", contentType = "section_header", span = { GridItemSpan(maxLineSpan) }) {
                         AppText(
                            text = stringResource(R.string.sm_bgm_related_seasons),
                            modifier = Modifier.padding(top = 24.dp, bottom = 8.dp),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                     }

                     items(detail.seasons.orEmpty(), key = { "related_season_${it.seasonId}" }, contentType = { "related_season" }) { season ->
                         val isCurrentSeason = season.seasonId == detail.seasonId
                         AppSurface(
                            onClick = { if (!isCurrentSeason) onSeasonClick(season.seasonId) },
                            shape = AppShapes.container(ContainerLevel.Chip),
                            color = if (isCurrentSeason) AppContentColors.accent() else MaterialTheme.colorScheme.surface,
                            modifier = Modifier.height(48.dp) // Fixed height for consistency
                         ) {
                             Box(contentAlignment = Alignment.Center) {
                                 AppText(
                                    text = season.seasonTitle.ifEmpty { season.title },
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isCurrentSeason) AppContentColors.onAccent() else AppContentColors.primaryText(),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                             }
                         }
                     }
                 }
            }
        }
    }

    // Dialogs (Shared logic)
    if (showJumpDialog && !detail.episodes.isNullOrEmpty()) {
         AppAlertDialog(
            onDismissRequest = { showJumpDialog = false },
            title = { AppText(stringResource(R.string.sm_bgm_jump_dialog_title)) },
            text = {
                Column {
                    AppOutlinedTextField(
                        value = jumpInputText,
                        onValueChange = {
                            jumpInputText = it.filter { char -> char.isDigit() }
                            jumpErrorMessage = null
                        },
                        label = { AppText(stringResource(R.string.sm_bgm_jump_field_label, detail.episodes.orEmpty().size)) },
                        singleLine = true,
                        isError = jumpErrorMessage != null,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (jumpErrorMessage != null) {
                        AppText(
                            text = jumpErrorMessage!!,
                            color = AppContentColors.error(),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            },
            confirmButton = {
                AppTextButton(
                    onClick = {
                        val epNumber = jumpInputText.toIntOrNull()
                        if (epNumber == null || epNumber < 1 || epNumber > detail.episodes.orEmpty().size) {
                            jumpErrorMessage = context.getString(R.string.sm_bgm_jump_range_err, detail.episodes.orEmpty().size)
                        } else {
                            val targetEpisode = detail.episodes.orEmpty().getOrNull(epNumber - 1)
                            if (targetEpisode != null) {
                                onEpisodeClick(targetEpisode)
                            }
                            showJumpDialog = false
                        }
                    }
                ) { AppText(stringResource(R.string.sm_bgm_jump)) }
            },
            dismissButton = {
                AppTextButton(onClick = { showJumpDialog = false }) { AppText(stringResource(R.string.common_cancel)) }
            }
        )
    }
    if (showFollowStatusDialog) {
        val isCourse = detail.seasonType == 10
        BangumiFollowStatusDialog(
            currentStatus = detail.userStatus?.followStatus ?: 0,
            isCourse = isCourse,
            onSelect = { status ->
                showFollowStatusDialog = false
                onFollowStatusSelect(status)
            },
            onDismiss = { showFollowStatusDialog = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MobileBangumiDetailContent(
    detail: BangumiDetail,
    paddingValues: PaddingValues,
    onEpisodeClick: (BangumiEpisode) -> Unit,
    onSeasonClick: (Long) -> Unit,
    onFollowStatusSelect: (Int) -> Unit,
    onReviewsClick: (Long, String) -> Unit,
    onUserClick: (Long) -> Unit = {}
) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    //  [修复] 使用 detail 本身作为 key，这样当 ViewModel 更新 detail 时，状态会正确同步
    val context = LocalContext.current
    val isFollowing = isBangumiFollowed(detail.userStatus)
    val coverUrl = if (detail.seasonType == 10) {
        FormatUtils.resolveVideoCoverUrl(detail.cover, useLowQuality = false)
    } else {
        FormatUtils.fixImageUrl(detail.cover)
    }
    var showFollowStatusDialog by remember { mutableStateOf(false) }

    //  [修复] 移除 LaunchedEffect，避免重置用户的点击状态
    // 状态同步现在通过 remember 的 key 来实现

    //  选集相关状态（必须在函数顶层定义）
    var showEpisodeSheet by remember { mutableStateOf(false) }
    var showJumpDialog by remember { mutableStateOf(false) }
    var jumpInputText by remember { mutableStateOf("") }
    var jumpErrorMessage by remember { mutableStateOf<String?>(null) }
    var selectedPreviewPage by remember(detail.seasonId, detail.episodes?.size) {
        mutableIntStateOf(0)
    }
    var episodesDescending by remember(detail.seasonId) { mutableStateOf(false) }
    val orderedEpisodes = remember(detail.episodes, episodesDescending) {
        orderBangumiEpisodes(detail.episodes.orEmpty(), episodesDescending)
    }

    val detailListState = androidx.compose.foundation.lazy.rememberLazyListState()
    StatusBarScrollableContent(detailListState)
    val heroHeight = 320.dp
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = detailListState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            // 头部封面和信息
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(heroHeight)
                ) {
                    BangumiDetailHeroBackdrop(
                        listState = detailListState,
                        height = heroHeight,
                        topInset = paddingValues.calculateTopPadding(),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        // 封面背景（模糊）
                        PageAwareAsyncImage(
                            colorFilter = rememberContentImageDimFilter(),
                            model = coverUrl,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )

                        // 渐变遮罩
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Black.copy(alpha = 0.3f),
                                            Color.Black.copy(alpha = 0.8f)
                                        )
                                    )
                                )
                        )
                    }

                    // 信息区域
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(paddingValues)
                            .padding(16.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        // 封面图
                        PageAwareAsyncImage(
                            colorFilter = rememberContentImageDimFilter(),
                            model = coverUrl,
                            contentDescription = detail.title,
                            modifier = Modifier
                                .width(120.dp)
                                .aspectRatio(0.75f)
                                .clip(AppShapes.container(ContainerLevel.Chip)),
                            contentScale = ContentScale.Crop
                        )

                        Spacer(modifier = Modifier.width(16.dp))

                        // 标题和信息
                        Column(
                            modifier = Modifier.weight(1f)
                        ) {
                            AppText(
                                text = detail.title,
                                color = Color.White,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            // 评分
                            detail.rating?.let { rating ->
                                if (rating.score > 0) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        AppIcon(
                                            Icons.Outlined.Star,
                                            contentDescription = null,
                                            tint = AppContentColors.rating(),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        AppText(
                                            text = String.format("%.1f", rating.score),
                                            color = AppContentColors.rating(),
                                            fontWeight = FontWeight.Bold
                                        )
                                        AppText(
                                            text = stringResource(R.string.sm_bgm_rating_count, rating.count),
                                            color = Color.White.copy(alpha = 0.7f),
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            // 更新状态
                            detail.newEp?.desc?.let { desc ->
                                AppText(
                                    text = desc,
                                    color = Color.White.copy(alpha = 0.7f),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            // 播放量
                            detail.stat?.let { stat ->
                                val isCourse = detail.seasonType == 10
                                val followVerb = stringResource(if (isCourse) R.string.sm_bgm_verb_collect else R.string.sm_bgm_verb_follow)
                                AppText(
                                    text = stringResource(R.string.sm_bgm_stats_line, com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, stat.views), com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, stat.favorites), followVerb),
                                    color = Color.White.copy(alpha = 0.7f),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }

            // UP 主信息（课堂/课程或合作视频）
            detail.upInfo?.let { up ->
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .clip(AppShapes.container(ContainerLevel.Card))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .clickable(enabled = up.mid > 0L) { onUserClick(up.mid) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PageAwareAsyncImage(
                            model = FormatUtils.fixImageUrl(up.avatar),
                            contentDescription = up.uname,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            AppText(
                                text = up.uname,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val subText = if (up.follower > 0L) {
                                stringResource(R.string.sm_bgm_followers, com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, up.follower))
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
            }

            // 操作按钮
            item {
                val isCourse = detail.seasonType == 10
                val targetEpisode = remember(detail) {
                    val lastEpId = detail.userStatus?.progress?.lastEpId ?: 0L
                    detail.episodes?.firstOrNull { it.id == lastEpId } ?: detail.episodes?.firstOrNull()
                }
                val actionButtonMinWidth = (120f * LocalDensity.current.fontScale.coerceAtLeast(1f)).dp
                BangumiDetailActionRow(
                    detail = detail,
                    buttonMinWidth = actionButtonMinWidth,
                    onReviewsClick = onReviewsClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) { hasReview ->
                    if (targetEpisode != null) {
                        AppButton(
                            onClick = { onEpisodeClick(targetEpisode) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(min = actionButtonMinWidth)
                                .heightIn(min = 48.dp)
                                .then(if (hasReview) rememberSystemWindowControlNeighborModifier() else Modifier),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = resolveFilledButtonContainerColor(MaterialTheme.colorScheme),
                                contentColor = resolveFilledButtonContentColor(MaterialTheme.colorScheme)
                            )
                        ) {
                            AppIcon(
                                Icons.Outlined.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            val playLabel = if (isCourse) {
                                stringResource(if ((detail.userStatus?.progress?.lastEpId ?: 0L) > 0L) R.string.sm_bgm_continue_learn else R.string.sm_bgm_start_learn)
                            } else {
                                stringResource(if ((detail.userStatus?.progress?.lastEpId ?: 0L) > 0L) R.string.sm_bgm_continue_watch else R.string.sm_bgm_play_now)
                            }
                            AppText(
                                text = playLabel,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    // 追番/收藏按钮
                    if (isFollowing) {
                        //  已追番/已收藏：使用带边框的样式，更清晰可见
                        AppOutlinedButton(
                            onClick = {
                                showFollowStatusDialog = true
                            },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = AppContentColors.accent()
                            ),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                AppContentColors.accent()
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(min = actionButtonMinWidth)
                                .heightIn(min = 48.dp)
                                .then(if (hasReview) rememberSystemWindowControlNeighborModifier() else Modifier),
                        ) {
                            AppIcon(
                                Icons.Outlined.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            AppText(
                                text = if (isCourse) stringResource(R.string.sm_bgm_collected) else localizedBangumiFollowStatusLabel(detail.userStatus),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    } else {
                        //  未追番/未收藏：使用填充的主色按钮
                        AppButton(
                            onClick = {
                                onFollowStatusSelect(BANGUMI_FOLLOW_STATUS_WATCHING)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (targetEpisode != null) MaterialTheme.colorScheme.surfaceVariant else resolveFilledButtonContainerColor(MaterialTheme.colorScheme),
                                contentColor = if (targetEpisode != null) AppContentColors.secondaryText() else resolveFilledButtonContentColor(MaterialTheme.colorScheme)
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(min = actionButtonMinWidth)
                                .heightIn(min = 48.dp)
                                .then(if (hasReview) rememberSystemWindowControlNeighborModifier() else Modifier),
                        ) {
                            AppIcon(
                                Icons.Outlined.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            AppText(
                                text = stringResource(if (isCourse) R.string.sm_bgm_verb_collect else R.string.sm_bgm_verb_follow),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            item {
                BangumiDetailMetaSection(
                    detail = detail,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            // 简介（折叠：默认 3 行省略，点击展开/收起）
            if (detail.evaluate.isNotEmpty()) {
                item {
                    var isEvaluateExpanded by remember(detail.seasonId) {
                        mutableStateOf(false)
                    }
                    var isEvaluateOverflowing by remember(detail.seasonId) {
                        mutableStateOf(false)
                    }
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        AppText(
                            text = stringResource(R.string.sm_bgm_synopsis),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        AppText(
                            text = detail.evaluate,
                            color = AppContentColors.secondaryText(),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = if (isEvaluateExpanded) Int.MAX_VALUE else 3,
                            overflow = TextOverflow.Ellipsis,
                            onTextLayout = { isEvaluateOverflowing = it.hasVisualOverflow },
                            modifier = Modifier.clickable(
                                enabled = isEvaluateOverflowing || isEvaluateExpanded
                            ) {
                                isEvaluateExpanded = !isEvaluateExpanded
                            }
                        )
                    }
                }
            }

            // 课程概述图片 (PUGV brief images)
            if (!detail.briefImgs.isNullOrEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppText(
                            text = stringResource(R.string.sm_bgm_course_overview),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        detail.briefImgs.orEmpty().forEach { briefImg ->
                            if (briefImg.url.isNotBlank()) {
                                val ratio = (1f / briefImg.aspectRatio.coerceAtLeast(0.1f)).coerceIn(0.2f, 5f)
                                PageAwareAsyncImage(
                                    colorFilter = rememberContentImageDimFilter(),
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
            if (detail.actors.isNotBlank() || detail.staff.isNotBlank()) {
                item {
                    BangumiCreditsSection(
                        detail = detail,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }

            // 剧集列表
            if (!detail.episodes.isNullOrEmpty()) {
                item {
                    val previewHaptic = rememberHapticFeedback(AppHapticScene.MENUS)
                    val allEpisodes = detail.episodes.orEmpty()
                    //  选集标题和快速跳转
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        AppText(
                            text = stringResource(R.string.sm_bgm_episodes_count, allEpisodes.size),
                            modifier = Modifier
                                .clip(AppShapes.container(ContainerLevel.Pill))
                                .clickable {
                                    previewHaptic(HapticType.LIGHT)
                                    showEpisodeSheet = true
                                }
                                .padding(vertical = 2.dp),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppTextButton(onClick = {
                                previewHaptic(HapticType.LIGHT)
                                episodesDescending = !episodesDescending
                                selectedPreviewPage = 0
                            }) {
                                AppText(stringResource(if (episodesDescending) R.string.sm_bgm_order_desc else R.string.sm_bgm_order_asc))
                            }
                            if (allEpisodes.size > 12) {
                                AppSurface(
                                    onClick = {
                                        previewHaptic(HapticType.LIGHT)
                                        jumpInputText = ""
                                        jumpErrorMessage = null
                                        showJumpDialog = true
                                    },
                                    color = Color.Transparent
                                ) {
                                    AppText(
                                        text = stringResource(R.string.sm_bgm_jump),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        style = com.android.purebilibili.core.ui.appCompactChipBaseTextStyle(),
                                        color = AppContentColors.secondaryText()
                                    )
                                }
                            }
                        }
                    }
                }

                //  分页选择器（超过50集时显示）
                if (detail.episodes.orEmpty().size > 50) {
                    item(key = "episode_preview_pages", contentType = "episode_pages") {
                        val pageHaptic = rememberHapticFeedback(AppHapticScene.MENUS)
                        val episodesPerPage = 50
                        val allEpisodes = detail.episodes.orEmpty()
                        val totalPages = (allEpisodes.size + episodesPerPage - 1) / episodesPerPage
                        val pageSelection = AppInteractionColors.miuixContentSelection()

                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(bottom = 8.dp)
                        ) {
                            items(totalPages, key = { it }) { page ->
                                val isCurrentPage = page == selectedPreviewPage

                                AppSurface(
                                    onClick = {
                                        if (page != selectedPreviewPage) {
                                            pageHaptic(HapticType.LIGHT)
                                            selectedPreviewPage = page
                                        }
                                    },
                                    color = if (isCurrentPage) {
                                        pageSelection?.backgroundColor ?: AppContentColors.accent()
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    shape = AppShapes.container(ContainerLevel.Card)
                                ) {
                                    AppText(
                                        text = resolveBangumiEpisodePageLabel(
                                            episodeCount = allEpisodes.size,
                                            page = page,
                                            episodesPerPage = episodesPerPage,
                                            descending = episodesDescending
                                        ),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isCurrentPage) {
                                            pageSelection?.contentColor ?: AppContentColors.onAccent()
                                        } else {
                                            AppContentColors.secondaryText()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                //  剧集预览（只显示前6个，点击展开完整列表）
                item(key = "episode_preview", contentType = "episode_preview") {
                    val previewHaptic = rememberHapticFeedback(AppHapticScene.MENUS)
                    val progressLookup = rememberBangumiEpisodeProgressLookup()
                    val previewEpisodes = if (detail.episodes.orEmpty().size > 50) {
                        val window = resolveBangumiEpisodePreviewWindow(
                            episodeCount = detail.episodes.orEmpty().size,
                            selectedPage = selectedPreviewPage,
                            episodesPerPage = 50,
                            previewCount = 6
                        )
                        orderedEpisodes.subList(window.startIndex, window.endExclusive)
                    } else {
                        orderedEpisodes.take(6)
                    }

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(previewEpisodes, key = { it.id }, contentType = { "bangumi_episode_chip" }) { episode ->
                            EpisodeChip(
                                seasonId = detail.seasonId,
                                episode = episode,
                                progressFraction = progressLookup(episode),
                                onClick = {
                                    previewHaptic(HapticType.LIGHT)
                                    onEpisodeClick(episode)
                                }
                            )
                        }

                        // 更多按钮
                        if (detail.episodes.orEmpty().size > 6) {
                            item {
                                AppSurface(
                                    onClick = { showEpisodeSheet = true },
                                    modifier = Modifier
                                        .width(80.dp)
                                        .aspectRatio(16f / 9f),
                                    shape = AppShapes.container(ContainerLevel.Chip),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            AppIcon(
                                                Icons.Outlined.MoreHoriz,
                                                contentDescription = stringResource(R.string.common_more),
                                                tint = AppContentColors.secondaryText()
                                            )
                                            AppText(
                                                text = stringResource(R.string.sm_bgm_all_episodes, detail.episodes.orEmpty().size),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = AppContentColors.secondaryText()
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            detail.section.orEmpty()
                .filter { !it.episodes.isNullOrEmpty() }
                .forEachIndexed { index, section ->
                    val sectionKey = section.id.takeIf { it > 0L }?.toString() ?: "position_$index"
                    item(key = "section_preview_$sectionKey", contentType = "section_preview") {
                        BangumiSectionPreview(
                            seasonId = detail.seasonId,
                            title = resolveBangumiSectionTitle(section, index),
                            episodes = section.episodes.orEmpty(),
                            onEpisodeClick = onEpisodeClick,
                            modifier = Modifier.padding(top = 10.dp)
                        )
                    }
                }

            // 相关季度
            if (!detail.seasons.isNullOrEmpty() && detail.seasons.orEmpty().size > 1) {
                item(key = "related_seasons_header", contentType = "section_header") {
                    AppText(
                        text = stringResource(R.string.sm_bgm_related_seasons),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(detail.seasons.orEmpty(), key = { it.seasonId }) { season ->
                            val isCurrentSeason = season.seasonId == detail.seasonId
                            AppSurface(
                                modifier = Modifier.clickable {
                                    if (!isCurrentSeason) {
                                        onSeasonClick(season.seasonId)
                                    }
                                },
                                shape = AppShapes.container(ContainerLevel.Chip),
                                color = if (isCurrentSeason) {
                                    AppContentColors.accent()
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                }
                            ) {
                                AppText(
                                    text = season.seasonTitle.ifEmpty { season.title },
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isCurrentSeason) {
                                        AppContentColors.onAccent()
                                    } else {
                                        AppContentColors.primaryText()
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        //  快速跳转对话框（在 LazyColumn 外部）
        if (showJumpDialog && !detail.episodes.isNullOrEmpty()) {
            val totalEpisodes = detail.episodes.orEmpty().size
            val submitJump: () -> Unit = {
                val epNumber = jumpInputText.toIntOrNull()
                if (epNumber == null || epNumber < 1 || epNumber > totalEpisodes) {
                    jumpErrorMessage = context.getString(R.string.sm_bgm_jump_range_err, totalEpisodes)
                } else {
                    val targetEpisode = detail.episodes.orEmpty().getOrNull(epNumber - 1)
                    if (targetEpisode != null) {
                        onEpisodeClick(targetEpisode)
                    }
                    showJumpDialog = false
                }
            }
            com.android.purebilibili.core.ui.AppAlertDialog(
                onDismissRequest = { showJumpDialog = false },
                title = { AppText(stringResource(R.string.sm_bgm_jump_dialog_title)) },
                text = {
                    Column {
                        AppOutlinedTextField(
                            value = jumpInputText,
                            onValueChange = {
                                jumpInputText = it.filter { char -> char.isDigit() }
                                jumpErrorMessage = null
                            },
                            label = { AppText(stringResource(R.string.sm_bgm_jump_field_label, totalEpisodes)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Go,
                            ),
                            keyboardActions = KeyboardActions(
                                onGo = { submitJump() },
                                onDone = { submitJump() },
                            ),
                            isError = jumpErrorMessage != null,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (jumpErrorMessage != null) {
                            AppText(
                                text = jumpErrorMessage!!,
                                color = AppContentColors.error(),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                },
                confirmButton = {
                    com.android.purebilibili.core.ui.AppDialogAction(onClick = submitJump) {
                        AppText(stringResource(R.string.sm_bgm_jump))
                    }
                },
                dismissButton = {
                    com.android.purebilibili.core.ui.AppDialogAction(onClick = { showJumpDialog = false }) {
                        AppText(stringResource(R.string.common_cancel))
                    }
                }
            )
        }

        //  官方风格：底部弹出选集面板（在 LazyColumn 外部）
        if (showEpisodeSheet && !detail.episodes.isNullOrEmpty()) {
            EpisodeSelectionSheet(
                detail = detail,
                onDismiss = { showEpisodeSheet = false },
                onEpisodeClick = { episode ->
                    onEpisodeClick(episode)
                    showEpisodeSheet = false
                },
                onSeasonClick = onSeasonClick
            )
        }
        if (showFollowStatusDialog) {
            val isCourse = detail.seasonType == 10
            BangumiFollowStatusDialog(
                currentStatus = detail.userStatus?.followStatus ?: 0,
                isCourse = isCourse,
                onSelect = { status ->
                    showFollowStatusDialog = false
                    onFollowStatusSelect(status)
                },
                onDismiss = { showFollowStatusDialog = false }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BangumiDetailMetaSection(
    detail: BangumiDetail,
    modifier: Modifier = Modifier
) {
    val metaChips = remember(detail) { resolveBangumiDetailMetaChips(detail) }
    val restrictionLabels = remember(detail) { resolveBangumiRestrictionLabels(detail) }
    if (metaChips.isEmpty() && restrictionLabels.isEmpty()) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (metaChips.isNotEmpty()) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                metaChips.forEach { chip ->
                    AppStatusBadge(
                        label = chip,
                        emphasized = false,
                    )
                }
            }
        }
        if (restrictionLabels.isNotEmpty()) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                restrictionLabels.forEach { label ->
                    AppStatusBadge(
                        label = label,
                        emphasized = true,
                    )
                }
            }
        }
    }
}

@Composable
private fun BangumiCreditsSection(
    detail: BangumiDetail,
    modifier: Modifier = Modifier
) {
    AppSurface(
        modifier = modifier,
        shape = AppShapes.container(ContainerLevel.Card),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AppText(
                text = stringResource(R.string.sm_bgm_credits),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            detail.actors.takeIf { it.isNotBlank() }?.let { actors ->
                BangumiCreditRow(label = stringResource(R.string.sm_bgm_actors), value = actors)
            }
            detail.staff.takeIf { it.isNotBlank() }?.let { staff ->
                BangumiCreditRow(label = stringResource(R.string.sm_bgm_staff), value = staff)
            }
        }
    }
}

@Composable
private fun BangumiCreditRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AppText(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = AppContentColors.accent(),
            fontWeight = FontWeight.Medium
        )
        AppText(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = AppContentColors.secondaryText()
        )
    }
}

@Composable
private fun BangumiSectionPreview(
    seasonId: Long,
    title: String,
    episodes: List<BangumiEpisode>,
    onEpisodeClick: (BangumiEpisode) -> Unit,
    modifier: Modifier = Modifier
) {
    if (episodes.isEmpty()) return
    Column(modifier = modifier.fillMaxWidth()) {
        AppText(
            text = title,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(episodes.take(20), key = { it.id }) { episode ->
                EpisodeChip(
                    seasonId = seasonId,
                    episode = episode,
                    progressFraction = rememberBangumiEpisodeProgressLookup()(episode),
                    onClick = { onEpisodeClick(episode) }
                )
            }
        }
    }
}

@Composable
private fun BangumiFollowStatusDialog(
    currentStatus: Int,
    isCourse: Boolean = false,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(stringResource(if (isCourse) R.string.sm_bgm_collect_status else R.string.sm_bgm_follow_status)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BANGUMI_FOLLOW_STATUS_OPTIONS.forEach { option ->
                    AppSingleChoiceRow(
                        selected = currentStatus == option.status,
                        onClick = { onSelect(option.status) },
                        shape = AppShapes.container(ContainerLevel.Chip),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                            AppText(
                                text = option.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (currentStatus == option.status) {
                                    FontWeight.SemiBold
                                } else {
                                    FontWeight.Normal
                                },
                                color = AppSurfaceTokens.onSurfaceContainerHigh(),
                                modifier = Modifier.weight(1f)
                            )
                    }
                }
            }
        },
        confirmButton = {
            AppTextButton(onClick = { onSelect(BANGUMI_FOLLOW_STATUS_UNFOLLOW) }) {
                AppText(stringResource(if (isCourse) R.string.sm_bgm_uncollect else R.string.sm_bgm_unfollow))
            }
        },
        dismissButton = {
            AppTextButton(onClick = onDismiss) {
                AppText(stringResource(R.string.common_close))
            }
        }
    )
}

@Composable
private fun EpisodeChip(
    seasonId: Long,
    episode: BangumiEpisode,
    progressFraction: Float? = null,
    alignGridTitles: Boolean = false,
    onClick: () -> Unit
) {
    val transition = rememberBangumiEpisodeCardTransition(seasonId, episode, onClick)
    val titleMaxLines = if (alignGridTitles) {
        com.android.purebilibili.core.ui.videoCardTitleMaxLines(1)
    } else Int.MAX_VALUE
    val titleOverflow = if (alignGridTitles) {
        com.android.purebilibili.core.ui.videoCardTitleOverflow()
    } else TextOverflow.Clip
    //  带封面图的设计，集数和标题在同一行
    Column(
        modifier = Modifier
            .width(120.dp)
            .then(transition.modifier)
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = if (transition.enabled) null else androidx.compose.foundation.LocalIndication.current,
                onClick = transition.onClick,
            )
    ) {
        // 缩略图
        AppSurface(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f),
            shape = AppShapes.container(ContainerLevel.Chip),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Box {
                PageAwareAsyncImage(
                    colorFilter = rememberContentImageDimFilter(),
                    model = FormatUtils.fixImageUrl(episode.cover),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )

                // 角标（如：会员）
                if (episode.badge.isNotEmpty()) {
                    com.android.purebilibili.feature.bangumi.ui.list.BangumiBadge(
                        text = episode.badge,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp),
                    )
                }

                // 单集观看进度条
                if (progressFraction != null && progressFraction > 0f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progressFraction.coerceIn(0f, 1f))
                                .fillMaxHeight()
                                .background(AppContentColors.accent())
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        //  集数和标题在同一行：数字在左，标题在右
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            // 集数数字
            AppText(
                text = episode.title.ifEmpty { episode.id.toString() },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = AppContentColors.primaryText(),
                maxLines = titleMaxLines,
                overflow = titleOverflow,
            )

            // 标题
            if (episode.longTitle.isNotEmpty()) {
                Spacer(modifier = Modifier.width(6.dp))
                AppText(
                    text = episode.longTitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = AppContentColors.secondaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/**
 *  官方风格：底部弹出选集面板
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EpisodeSelectionSheet(
    detail: BangumiDetail,
    onDismiss: () -> Unit,
    onEpisodeClick: (BangumiEpisode) -> Unit,
    onSeasonClick: (Long) -> Unit,
    currentEpisodeId: Long = 0L,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val selectionHaptic = rememberHapticFeedback(AppHapticScene.MENUS)
    val sourceEpisodes = detail.episodes.orEmpty()
    var episodesDescending by remember(detail.seasonId) { mutableStateOf(false) }
    val episodesPerPage = 50
    val currentSourceIndex = sourceEpisodes.indexOfFirst { it.id == currentEpisodeId }
    val initialIndex = currentSourceIndex.coerceAtLeast(0)
    var selectedPage by remember(detail.seasonId, currentEpisodeId, sourceEpisodes.size) {
        mutableIntStateOf(initialIndex / episodesPerPage)
    }
    val episodes = remember(sourceEpisodes, episodesDescending) {
        orderBangumiEpisodes(sourceEpisodes, episodesDescending)
    }
    val totalPages = resolveBangumiEpisodePageCount(episodes.size, episodesPerPage)
    val currentEpisodePage = if (currentSourceIndex >= 0) {
        resolveBangumiEpisodePageForOrder(
            episodeCount = sourceEpisodes.size,
            sourceIndex = currentSourceIndex,
            episodesPerPage = episodesPerPage,
            descending = episodesDescending,
        )
    } else {
        null
    }

    com.android.purebilibili.core.ui.AppModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,  // 使用自定义标题栏
        windowInsets = WindowInsets(0.dp)  //  沉浸式
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.8f)  // 占屏幕80%高度
                .navigationBarsPadding()  //  底部安全区域
        ) {
            //  标题栏
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                AppText(
                    text = stringResource(R.string.sm_bgm_episodes_count, detail.episodes?.size ?: 0),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (totalPages > 1 && currentEpisodePage != null && selectedPage != currentEpisodePage) {
                        AppTextButton(onClick = {
                            selectionHaptic(HapticType.LIGHT)
                            selectedPage = currentEpisodePage
                        }) {
                            AppText(stringResource(R.string.sm_bgm_locate_current))
                        }
                    }
                    AppTextButton(onClick = {
                        selectionHaptic(HapticType.LIGHT)
                        val nextDescending = !episodesDescending
                        episodesDescending = nextDescending
                        selectedPage = if (currentSourceIndex >= 0) {
                            resolveBangumiEpisodePageForOrder(
                                episodeCount = sourceEpisodes.size,
                                sourceIndex = currentSourceIndex,
                                episodesPerPage = episodesPerPage,
                                descending = nextDescending,
                            )
                        } else {
                            0
                        }
                    }) {
                        AppText(stringResource(if (episodesDescending) R.string.sm_bgm_order_desc else R.string.sm_bgm_order_asc))
                    }
                    AppIconButton(onClick = onDismiss) {
                        AppIcon(
                            Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.common_close),
                            tint = AppContentColors.secondaryText()
                        )
                    }
                }
            }

            //  季度标签（如果有多个季度）
            if (!detail.seasons.isNullOrEmpty() && detail.seasons.orEmpty().size > 1) {
                val chipSelection = AppInteractionColors.miuixContentSelection()
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    items(detail.seasons.orEmpty(), key = { it.seasonId }) { season ->
                        val isCurrentSeason = season.seasonId == detail.seasonId

                        AppSurface(
                            onClick = {
                                if (!isCurrentSeason) {
                                    selectionHaptic(HapticType.LIGHT)
                                    onSeasonClick(season.seasonId)
                                    onDismiss()
                                }
                            },
                            shape = AppShapes.container(ContainerLevel.Card),
                            color = if (isCurrentSeason) {
                                chipSelection?.backgroundColor ?: AppContentColors.accent()
                            } else {
                                Color.Transparent
                            }
                        ) {
                            AppText(
                                text = season.seasonTitle.ifEmpty { season.title },
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isCurrentSeason) FontWeight.Bold else FontWeight.Normal,
                                color = if (isCurrentSeason) {
                                    chipSelection?.contentColor ?: AppContentColors.onAccent()
                                } else {
                                    AppContentColors.secondaryText()
                                }
                            )
                        }
                    }
                }
            }

            //  更新信息
            detail.newEp?.desc?.let { desc ->
                AppText(
                    text = desc,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText()
                )
            }

            AppHorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
            )

            //  分页选择器（超过50集时显示）
            if (totalPages > 1) {
                val pageListState = rememberLazyListState(initialFirstVisibleItemIndex = selectedPage)
                LaunchedEffect(selectedPage, totalPages) {
                    pageListState.animateScrollToItem(selectedPage.coerceIn(0, (totalPages - 1).coerceAtLeast(0)))
                }
                val pageSelection = AppInteractionColors.miuixContentSelection()

                LazyRow(
                    state = pageListState,
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    items(totalPages, key = { it }) { page ->
                        val isCurrentPage = page == selectedPage

                        AppSurface(
                            onClick = {
                                if (page != selectedPage) {
                                    selectionHaptic(HapticType.LIGHT)
                                    selectedPage = page
                                }
                            },
                            color = if (isCurrentPage) {
                                pageSelection?.backgroundColor ?: AppContentColors.accent()
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            shape = AppShapes.container(ContainerLevel.Card)
                        ) {
                            AppText(
                                text = resolveBangumiEpisodePageLabel(
                                    episodeCount = episodes.size,
                                    page = page,
                                    episodesPerPage = episodesPerPage,
                                    descending = episodesDescending
                                ),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isCurrentPage) {
                                    pageSelection?.contentColor ?: AppContentColors.onAccent()
                                } else {
                                    AppContentColors.secondaryText()
                                }
                            )
                        }
                    }
                }
            }

            //  剧集列表（两列网格布局）
            val displayEpisodes = if (totalPages > 1) {
                val pageStart = selectedPage * episodesPerPage
                val pageEnd = minOf(pageStart + episodesPerPage, episodes.size)
                episodes.subList(pageStart, pageEnd)
            } else {
                episodes
            }
            val progressLookup = rememberBangumiEpisodeProgressLookup()

            val episodeGridState = androidx.compose.runtime.key(selectedPage, episodesDescending) {
                androidx.compose.foundation.lazy.grid.rememberLazyGridState(
                    initialFirstVisibleItemIndex = displayEpisodes.indexOfFirst { it.id == currentEpisodeId }.coerceAtLeast(0),
                )
            }
            StatusBarScrollableContent(episodeGridState, overlay = true)
            LazyVerticalGrid(
                columns = GridCells.Adaptive(172.dp),
                state = episodeGridState,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(
                    count = displayEpisodes.size,
                    key = { index -> displayEpisodes[index].id },
                    contentType = { index ->
                        if (displayEpisodes[index].id == currentEpisodeId) "playing_episode" else "episode"
                    },
                ) { index ->
                    val episode = displayEpisodes[index]
                    EpisodeListItem(
                        episode = episode,
                        isPlaying = episode.id == currentEpisodeId,
                        progressFraction = progressLookup(episode),
                        onClick = {
                            selectionHaptic(HapticType.LIGHT)
                            onEpisodeClick(episode)
                        }
                    )
                }
            }
        }
    }
}

/**
 *  官方风格：剧集列表项（用于底部面板）
 */
@Composable
private fun EpisodeListItem(
    episode: BangumiEpisode,
    isPlaying: Boolean,
    progressFraction: Float? = null,
    onClick: () -> Unit
) {
    val selectedColors = AppInteractionColors.miuixContentSelection()
        ?: resolveAdaptivePrimaryAccentColors(MaterialTheme.colorScheme)
    AppSurface(
        onClick = onClick,
        enabled = !isPlaying,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { selected = isPlaying },
        shape = AppShapes.container(ContainerLevel.Card),
        color = if (isPlaying) selectedColors.backgroundColor else Color.Transparent,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 缩略图
            Box(
                modifier = Modifier
                    .width(80.dp)
                    .aspectRatio(16f / 9f)
                    .clip(AppShapes.container(ContainerLevel.Tag))
            ) {
                PageAwareAsyncImage(
                    colorFilter = rememberContentImageDimFilter(),
                    model = FormatUtils.fixImageUrl(episode.cover),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )

                // 单集观看进度条
                if (progressFraction != null && progressFraction > 0f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progressFraction.coerceIn(0f, 1f))
                                .fillMaxHeight()
                                .background(AppContentColors.accent())
                        )
                    }
                }

                // VIP 角标
                if (episode.badge.isNotEmpty()) {
                    com.android.purebilibili.feature.bangumi.ui.list.BangumiBadge(
                        text = episode.badge,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(2.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            // 剧集信息
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // 集数
                    AppText(
                        text = episode.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.Medium,
                        color = if (isPlaying) selectedColors.contentColor else AppContentColors.primaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isPlaying) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(selectedColors.contentColor)
                        )
                    }
                    if (episode.duration > 0L) {
                        AppText(
                            text = FormatUtils.formatDuration((episode.duration / 1000L).toInt()),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isPlaying) {
                                selectedColors.contentColor.copy(alpha = 0.8f)
                            } else {
                                AppContentColors.secondaryText()
                            }
                        )
                    }
                }

                // 标题区预留一行，使同排剧集在大字号下仍然等高。
                AppText(
                    text = episode.longTitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isPlaying) {
                        selectedColors.contentColor.copy(alpha = 0.85f)
                    } else {
                        AppContentColors.secondaryText()
                    },
                    minLines = 1,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}


@Composable
private fun localizedBangumiFollowStatusLabel(
    userStatus: com.android.purebilibili.data.model.response.UserStatus?,
): String {
    if (userStatus?.follow != 1) return stringResource(R.string.sm_bgm_verb_follow)
    return when (userStatus.followStatus) {
        1 -> stringResource(R.string.sm_bgm_status_want)
        2 -> stringResource(R.string.sm_bgm_status_watching)
        3 -> stringResource(R.string.sm_bgm_status_watched)
        else -> stringResource(R.string.sm_bgm_status_followed)
    }
}
