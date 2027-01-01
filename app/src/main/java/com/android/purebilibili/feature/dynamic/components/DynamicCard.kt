// 文件路径: feature/dynamic/components/DynamicCard.kt
package com.android.purebilibili.feature.dynamic.components

import com.android.purebilibili.core.util.toUserFriendlyMessage

import com.android.purebilibili.core.ui.components.appActionWithFeedback

import com.android.purebilibili.core.ui.adaptive.adaptiveExternalTextDragSource
import com.android.purebilibili.core.ui.adaptive.buildDynamicDragShareText
import com.android.purebilibili.core.ui.AppContentColors

import coil3.network.NetworkHeaders
import coil3.network.httpHeaders

import coil3.request.crossfade
import com.android.purebilibili.core.ui.components.AppContentCard
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppListItem
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import com.android.purebilibili.core.ui.components.resolveUpNameColor

import com.android.purebilibili.core.ui.UserAvatarCornerMarkBadge
import com.android.purebilibili.core.ui.resolveUserAvatarCornerMark
import com.android.purebilibili.core.ui.AppChromeSizeTokens
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.LocalGlobalWallpaperBackdropVisible
import com.android.purebilibili.core.ui.rememberAppDownloadIcon
import com.android.purebilibili.core.ui.resolveGlobalWallpaperProtectiveColor
import com.android.purebilibili.feature.download.BatchDownloadReportDialog
import com.android.purebilibili.feature.download.FeedBatchDownloadModalHost
import com.android.purebilibili.feature.download.FeedBatchDownloadReport
import com.android.purebilibili.feature.download.FeedDownloadVideo
import com.android.purebilibili.feature.download.summarizeBatchDownloadQueueResult

import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.transition.LocalDynamicImagePreviewTextVisible
import com.android.purebilibili.core.ui.transition.LocalDynamicCommentPreviewVisible

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.android.purebilibili.core.ui.components.appActionClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import com.android.purebilibili.navigation3.BiliPaiNavKey
import com.android.purebilibili.navigation3.resolveDynamicCollectionTarget
import com.android.purebilibili.navigation3.rememberSystemWindowNavigationControl
import androidx.compose.foundation.shape.RoundedCornerShape
//  Material Icons
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shape
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.ui.components.AppWindowAction
import com.android.purebilibili.core.ui.components.AppWindowActionMenu
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.TextUnit
import coil3.ImageLoader
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import kotlinx.coroutines.launch
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.util.BilibiliNavigationTarget
import com.android.purebilibili.core.util.BilibiliNavigationTargetParser
import com.android.purebilibili.core.util.hasCommentLocation

import com.android.purebilibili.core.ui.common.AppSelectionContainer
import com.android.purebilibili.core.ui.common.TextSelectionBottomSheet
import com.android.purebilibili.core.ui.common.TextSelectionPolicy
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.LinkInteractionListener
import com.android.purebilibili.core.ui.common.detectTapWithSelectionFriendly
import com.android.purebilibili.core.ui.common.rememberClipboardCopyHandler
import com.android.purebilibili.core.ui.rememberAppMoreIcon
import com.android.purebilibili.core.ui.rememberAppVisibilityOffIcon
import com.android.purebilibili.core.ui.rememberAppWarningIcon
import com.android.purebilibili.core.ui.rememberAppChevronDownIcon
import com.android.purebilibili.core.ui.rememberAppChevronUpIcon
import com.android.purebilibili.core.ui.rememberAppCommentIcon
import com.android.purebilibili.core.ui.rememberAppVisibilityOnIcon
import com.android.purebilibili.core.ui.rememberAppShareIcon
import com.android.purebilibili.core.theme.resolveAccessibleContainerColors
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.rememberAppHistoryIcon
import com.android.purebilibili.core.ui.rememberAppDeleteIcon
import com.android.purebilibili.core.ui.rememberAppLinkIcon
import com.android.purebilibili.data.model.response.DynamicAuthorModule
import com.android.purebilibili.data.model.response.DynamicContentModule
import com.android.purebilibili.data.model.response.DynamicDesc
import com.android.purebilibili.data.repository.SearchRepository
import com.android.purebilibili.core.store.SettingsManager.DynamicDetailImageLayout
import com.android.purebilibili.data.model.response.DynamicItem
import com.android.purebilibili.data.model.response.DrawItem
import com.android.purebilibili.data.model.response.ReplyInteractionData
import com.android.purebilibili.feature.dynamic.resolveDynamicActionButtonSlotWeight
import com.android.purebilibili.feature.dynamic.resolveDynamicActionButtonSpacing
import com.android.purebilibili.feature.dynamic.resolveDynamicCardContentPadding
import com.android.purebilibili.feature.dynamic.resolveDynamicCardOuterPadding
import com.android.purebilibili.feature.dynamic.resolveDynamicLikeState
import com.android.purebilibili.data.model.response.DynamicStatModule
import com.android.purebilibili.data.model.response.DynamicType
import com.android.purebilibili.data.model.response.OpusContentBlock
import com.android.purebilibili.data.model.response.OpusLinkCard
import com.android.purebilibili.data.model.response.OpusMajor
import com.android.purebilibili.data.model.response.OpusPic
import com.android.purebilibili.data.model.response.resolveDynamicCardButtonText
import com.android.purebilibili.data.repository.DynamicRepository
import com.android.purebilibili.feature.dynamic.DynamicDeleteAction
import com.android.purebilibili.feature.dynamic.resolveDynamicDeleteAction
import com.android.purebilibili.feature.web.PublicWebLinkText
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.AppDialogActionTone

internal fun shareDynamicLink(context: android.content.Context, item: DynamicItem) {
    val dynamicUrl = "https://t.bilibili.com/${item.id_str}"
    val description = item.modules.module_dynamic?.desc?.text?.take(100).orEmpty()
    val shareText = "${description.ifBlank { "分享动态" }}\n$dynamicUrl"
    val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(android.content.Intent.EXTRA_TEXT, shareText)
    }
    context.startActivity(android.content.Intent.createChooser(shareIntent, context.getString(R.string.w11_share_dynamic)))
}

@Immutable
data class DynamicCardNavigationActions(
    val onVideoClick: (String) -> Unit,
    val onUserClick: (Long) -> Unit,
    val onBangumiClick: (Long, Long) -> Unit = { _, _ -> },
    val onTopicClick: (Long) -> Unit = {},
    val onTopicKeywordClick: ((String) -> Unit)? = null,
    val onLiveClick: (roomId: Long, title: String, uname: String) -> Unit = { _, _, _ -> },
    val onMusicClick: ((Long) -> Unit)? = null,
    val onCollectionClick: ((Long, Long, String, String) -> Unit)? = null,
    val onCourseClick: ((String, String) -> Unit)? = null,
    val onOpenLink: ((String) -> Unit)? = null,
    val onArticleClick: ((articleId: Long, title: String) -> Unit)? = null,
    val onMatchClick: ((contestId: Long) -> Unit)? = null,
    val onDynamicDetailClick: ((dynamicId: String) -> Unit)? = null,
    val onUnfoldRelatedClick: ((dynamicId: String) -> Unit)? = null,
    val onPrimaryClickOverride: ((DynamicItem) -> Unit)? = null,
)

@Immutable
data class DynamicCardInteractionActions(
    val onCommentClick: (dynamicId: String) -> Unit = {},
    val onRepostClick: (dynamicId: String) -> Unit = {},
    val onLikeClick: (dynamicId: String) -> Unit = {},
    val onLikeClickWithState: ((dynamicId: String, isLiked: Boolean) -> Unit)? = null,
    val onWatchLaterClick: ((aid: Long) -> Unit)? = null,
    val onSaveDynamicClick: (() -> Unit)? = null,
    val onShareToMessageClick: (() -> Unit)? = null,
    val onCheckDynamicClick: (() -> Unit)? = null,
    val onReserveClick: ((DynamicReserveAction, (Result<DynamicReserveResult>) -> Unit) -> Unit)? = null,
    val onDeleteClick: ((DynamicDeleteAction) -> Unit)? = null,
    val onManageAction: (DynamicManageAction) -> Unit = {},
    val onLoadReplyInteractionStatus: ((oid: Long, type: Int, onLoaded: (ReplyInteractionData?) -> Unit) -> Unit)? = null,
)

@Immutable
data class DynamicCardActions(
    val navigation: DynamicCardNavigationActions,
    val interaction: DynamicCardInteractionActions = DynamicCardInteractionActions(),
)

@Immutable
data class DynamicCardPresentation(
    val isDetail: Boolean = false,
    val currentUserMid: Long? = TokenManager.midCache,
    val isLiked: Boolean = false,
    val likeOverride: Boolean? = null,
    val forwardCountDelta: Int = 0,
    val detailImageLayout: DynamicDetailImageLayout = DynamicDetailImageLayout.EXPANDED,
    val allowCopyFullText: Boolean = false,
    val wallpaperColor: androidx.compose.ui.graphics.Color? = null,
    val showDisputeWarning: Boolean? = null,
)

/** 信息流正文最多展示 6 行，溢出后通过「展开更多」进入详情。 */
internal const val DYNAMIC_FEED_TEXT_MAX_LINES = 6

/**
 * 动态卡片 V2。将导航、交互和展示状态分组，避免 Compose/R8 处理超大参数签名。
 */
@Composable
fun DynamicCardV2(
    item: DynamicItem,
    gifImageLoader: ImageLoader,
    actions: DynamicCardActions,
    presentation: DynamicCardPresentation = DynamicCardPresentation(),
) {
    val onVideoClick = actions.navigation.onVideoClick
    val onBangumiClick = actions.navigation.onBangumiClick
    val onUserClick = actions.navigation.onUserClick
    val onTopicClick = actions.navigation.onTopicClick
    val onTopicKeywordClick = actions.navigation.onTopicKeywordClick
    val onLiveClick = actions.navigation.onLiveClick
    val onMusicClick = actions.navigation.onMusicClick
    val onOpenLink = actions.navigation.onOpenLink
    val onArticleClick = actions.navigation.onArticleClick
    val onMatchClick = actions.navigation.onMatchClick
    val onDynamicDetailClick = actions.navigation.onDynamicDetailClick
    val onUnfoldRelatedClick = actions.navigation.onUnfoldRelatedClick
    val onPrimaryClickOverride = actions.navigation.onPrimaryClickOverride
    val onReserveClick = actions.interaction.onReserveClick
    val onDeleteClick = actions.interaction.onDeleteClick
    val onManageAction = actions.interaction.onManageAction
    val isDetail = presentation.isDetail
    val currentUserMid = presentation.currentUserMid
    val isLiked = presentation.isLiked
    val likeOverride = presentation.likeOverride
    val forwardCountDelta = presentation.forwardCountDelta
    val detailImageLayout = presentation.detailImageLayout

    if (!item.visible) return
    var shareImagePreview by remember(item.id_str) { mutableStateOf(false) }
    if (shareImagePreview) {
        com.android.purebilibili.feature.share.ShareImagePreviewSheet(
            document = com.android.purebilibili.feature.share.dynamicShareDocument(item),
            loadDocument = {
                val complete = DynamicRepository.getDynamicDetail(item.id_str).getOrThrow()
                com.android.purebilibili.feature.share.dynamicShareDocument(complete)
            },
            onDismiss = { shareImagePreview = false },
        )
    }
    val openDynamicDetail = remember(item, onDynamicDetailClick) {
        onDynamicDetailClick?.let { callback ->
            { id: String ->
                DynamicRepository.rememberDynamicDetailSeed(item)
                callback(id)
            }
        }
    }
    val author = item.modules.module_author
    val content = item.modules.module_dynamic
    val stat = item.modules.module_stat
    val effectiveIsLiked = resolveDynamicLikeState(
        localOverride = likeOverride,
        localLiked = isLiked,
        serverLiked = stat?.like?.status,
    )
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val dynamicPreviewTextVisible = LocalDynamicImagePreviewTextVisible.current
    val authorTimeText = remember(context, author?.pub_time, author?.pub_ts) {
        author?.let {
            resolveDynamicAuthorTimeText(
                pubTime = it.pub_time,
                pubTs = it.pub_ts
            ) { ts, now -> com.android.purebilibili.core.util.LocalizedFormatUtils.formatPublishTime(context, ts, now) }
        }.orEmpty()
    }
    val opus = content?.major?.opus
    val (fullOpusContentBlocks, renderableOpusPics, visibleDynamicDesc, hasFullOpusDetailContent) =
        rememberDynamicBody(content, isDetail)
    val type = DynamicType.fromApiValue(item.type)
    val cardClickAction = remember(item) { resolveDynamicCardPrimaryAction(item) }
    val watchLaterAid = remember(item) { resolveDynamicWatchLaterAid(item) }
    val deleteAction = remember(item) { resolveDynamicDeleteAction(item) }
    val menuCapabilities = remember(item, currentUserMid) {
        resolveDynamicMenuCapabilities(item, currentUserMid)
    }
    var pendingDeleteAction by remember(item.id_str) { mutableStateOf<DynamicDeleteAction?>(null) }
    var pendingBlockAuthor by remember(item.id_str) { mutableStateOf<DynamicManageAction.BlockAuthor?>(null) }
    var pendingVoteId by remember(item.id_str) { mutableStateOf<Long?>(null) }
    var pendingDownloadVideos by remember(item.id_str) { mutableStateOf<List<FeedDownloadVideo>?>(null) }
    var pendingDownloadReport by remember(item.id_str) { mutableStateOf<FeedBatchDownloadReport?>(null) }
    //  附加内容卡（相关游戏 / 投稿 / 商品 / 预约 / 投票 / 赛事 / 充电抽奖）统一映射，
    //  与详情页 opus 正文段落里的 link_card 走同一个模型和同一个组件，
    //  这样信息流与详情页的版式、高度、交互完全一致，进入详情不再闪烁。
    val additionalLinkCard = remember(content?.additional, fullOpusContentBlocks) {
        resolveDynamicLinkCard(content?.additional)?.takeUnless { card ->
            fullOpusContentBlocks.any { block ->
                block is OpusContentBlock.LinkCard && block.card.linkCardIdentity() == card.linkCardIdentity()
            }
        }
    }
    //  附加内容卡的跳转分发：信息流与详情页共用同一套解析，
    //  避免同一个链接在列表里走外链、进详情却打开 App 内页面。
    val openContentUrl: (String) -> Unit = { raw ->
        val target = if (raw.startsWith("//")) "https:$raw" else raw
        if (onOpenLink != null && com.android.purebilibili.feature.web.shouldAttemptInstantArticle(target)) {
            onOpenLink(target)
        } else {
            openDynamicUrl(uriHandler, target)
        }
    }
    val openLinkCardTarget: (OpusLinkCard) -> Unit = { linkCard ->
        when (val action = resolveDynamicOpusLinkCardAction(linkCard)) {
            is DynamicOpusLinkCardAction.OpenVideo -> onVideoClick(action.videoId)
            is DynamicOpusLinkCardAction.OpenDynamicDetail -> openDynamicDetail?.invoke(action.dynamicId)
            is DynamicOpusLinkCardAction.OpenArticle -> onArticleClick?.invoke(action.articleId, action.title)
            is DynamicOpusLinkCardAction.OpenLive -> onLiveClick(
                action.roomId,
                linkCard.title.ifBlank { context.getString(R.string.w11_live_room) },
                author?.name.orEmpty()
            )
            is DynamicOpusLinkCardAction.OpenUser -> onUserClick(action.mid)
            is DynamicOpusLinkCardAction.OpenBangumi -> onBangumiClick(action.seasonId, action.epId)
            is DynamicOpusLinkCardAction.OpenMatch -> {
                // 赛事卡优先走宿主注入的原生详情回调；动态宿主的 onOpenLink 也会把
                // match 链接解析到原生页面，两者都未接线时退回原外链行为。
                when {
                    onMatchClick != null && action.contestId > 0L -> onMatchClick(action.contestId)
                    onOpenLink != null -> onOpenLink(linkCard.jumpUrl)
                    else -> openContentUrl(linkCard.jumpUrl)
                }
            }
            is DynamicOpusLinkCardAction.OpenExternalUrl -> openContentUrl(action.url)
            DynamicOpusLinkCardAction.None -> Unit
        }
    }
    //  [新增] 评论互动设置弹窗状态
    var showReplyInteractionDialog by remember(item.id_str) { mutableStateOf<ReplyInteractionData?>(null) }
    var replyInteractionOid by remember(item.id_str) { mutableLongStateOf(0L) }
    var replyInteractionType by remember(item.id_str) { mutableIntStateOf(0) }
    val isCurrentlyTop = item.modules.module_tag?.text == "置顶"
    val isPrimaryClickEnabled = remember(cardClickAction, onArticleClick, openDynamicDetail, onPrimaryClickOverride) {
        shouldEnableDynamicCardPrimaryClick(
            action = cardClickAction,
            hasArticleClick = onArticleClick != null,
            hasDynamicDetailClick = openDynamicDetail != null,
            hasPrimaryClickOverride = onPrimaryClickOverride != null
        )
    }

    val openPrimaryArticle: () -> Unit = {
        dispatchDynamicCardPrimaryClick(
            item = item,
            action = cardClickAction,
            onPrimaryClickOverride = onPrimaryClickOverride,
            onVideoClick = onVideoClick,
            onBangumiClick = onBangumiClick,
            onArticleClick = onArticleClick,
            onDynamicDetailClick = openDynamicDetail,
            onUserClick = onUserClick,
            onLiveClick = onLiveClick,
        )
    }
    val primaryContainerTarget = when (val action = cardClickAction) {
        is DynamicCardPrimaryAction.OpenArticle -> if (onArticleClick != null) {
            com.android.purebilibili.navigation3.BiliPaiNavKey.ArticleDetail(action.articleId, action.title)
        } else null
        is DynamicCardPrimaryAction.OpenDynamicDetail -> if (openDynamicDetail != null) {
            com.android.purebilibili.navigation3.BiliPaiNavKey.DynamicDetail(action.dynamicId)
        } else null
        else -> null
    }
    val primaryContainer = if (!isDetail && onPrimaryClickOverride == null && primaryContainerTarget != null) {
        com.android.purebilibili.core.ui.rememberNativeCardContainerTransition(
            primaryContainerTarget,
            openPrimaryArticle,
        )
    } else null

    pendingVoteId?.let { voteId ->
        DynamicVoteDialog(
            voteId = voteId,
            dynamicId = item.id_str,
            onDismiss = { pendingVoteId = null }
        )
    }

    FeedBatchDownloadModalHost(
        request = pendingDownloadVideos,
        onDismissRequest = { pendingDownloadVideos = null },
        onCompleted = { completed ->
            if (completed.failures.isNotEmpty()) {
                pendingDownloadReport = completed
            } else {
                AppStatusPillBus.showOrToast(
                    context,
                    summarizeBatchDownloadQueueResult(completed.result),
                )
            }
        },
    )

    pendingDownloadReport?.let { completed ->
        BatchDownloadReportDialog(
            report = completed,
            onDismiss = { pendingDownloadReport = null },
        )
    }

    pendingDeleteAction?.let { action ->
        AppAlertDialog(
            onDismissRequest = { pendingDeleteAction = null },
            title = { AppText(action.title) },
            text = { AppText(action.content) },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        pendingDeleteAction = null
                        onDeleteClick?.invoke(action)
                    }
                , tone = AppDialogActionTone.DESTRUCTIVE) {
                    AppText(action.confirmText)
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { pendingDeleteAction = null }) {
                    AppText(action.cancelText)
                }
            }
        )
    }

    pendingBlockAuthor?.let { action ->
        AppAlertDialog(
            onDismissRequest = { pendingBlockAuthor = null },
            title = { AppText(stringResource(R.string.w11_block_up_title)) },
            text = { AppText(stringResource(R.string.w11_block_up_confirm_fmt, action.authorName)) },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        pendingBlockAuthor = null
                        onManageAction(action)
                    },
                 tone = AppDialogActionTone.DESTRUCTIVE) { AppText(stringResource(R.string.w11_block)) }
            },
            dismissButton = {
                AppDialogAction(onClick = { pendingBlockAuthor = null }) { AppText(stringResource(R.string.w11_cancel)) }
            },
        )
    }

    DynamicReplySettingsDialog(
        showReplyInteractionDialog = showReplyInteractionDialog,
        replyInteractionOid = replyInteractionOid,
        replyInteractionType = replyInteractionType,
        onManageAction = onManageAction,
        onDismissRequest = { showReplyInteractionDialog = null },
    )

    val hasOuterWallpaperCard = !isDetail && LocalGlobalWallpaperBackdropVisible.current
    val wallpaperSurface = if (hasOuterWallpaperCard) {
        val shape = AppShapes.container(ContainerLevel.Card)
        val fill = presentation.wallpaperColor ?: resolveGlobalWallpaperProtectiveColor(
            AppSurfaceTokens.chromeBackground(),
            lightAlpha = 0.71f,
            darkAlpha = 0.78f,
        )
        Modifier
            .padding(horizontal = AppSpacingTokens.ExtraSmall, vertical = AppSpacingTokens.ExtraSmall)
            .background(fill, shape)
            .border(AppSurfaceTokens.OutlineWidth, AppContentColors.primaryText().copy(alpha = 0.10f), shape)
    } else Modifier
    val outerCardCornerDp = AppShapes.containerCornerDp(ContainerLevel.Card)
    androidx.compose.runtime.CompositionLocalProvider(
        com.android.purebilibili.core.ui.LocalContainerOuterCornerDp provides
            if (hasOuterWallpaperCard) outerCardCornerDp else com.android.purebilibili.core.ui.LocalContainerOuterCornerDp.current,
    ) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = resolveDynamicCardOuterPadding())
            .then(
                if (!isDetail) {
                    Modifier.adaptiveExternalTextDragSource(
                            label = "BiliPai Dynamic",
                            textProvider = {
                                buildDynamicDragShareText(
                                    dynamicId = item.id_str,
                                    summary = visibleDynamicDesc?.text.orEmpty(),
                                )
                            },
                            previewTitleProvider = {
                                visibleDynamicDesc?.text?.takeIf { it.isNotBlank() }
                                    ?: author?.name?.takeIf { it.isNotBlank() }?.let { context.getString(R.string.w11_user_dynamic_title_fmt, it) }
                                    ?: context.getString(R.string.w11_dynamic_id_title_fmt, item.id_str)
                            },
                        )
                } else {
                    Modifier
                }
            )
            .then(wallpaperSurface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = resolveDynamicCardContentPadding())
                .padding(
                    top = if (isDetail) AppSpacingTokens.Medium else AppSpacingTokens.ExtraSmall,
                    bottom = if (isDetail) AppSpacingTokens.None else AppSpacingTokens.ExtraSmall,
                )
                .then(primaryContainer?.modifier ?: Modifier)
                .appActionClickable(enabled = isPrimaryClickEnabled) {
                    if (primaryContainer != null) {
                        if (primaryContainerTarget is com.android.purebilibili.navigation3.BiliPaiNavKey.DynamicDetail) {
                            DynamicRepository.rememberDynamicDetailSeed(item)
                        }
                        primaryContainer.onClick()
                    } else openPrimaryArticle()
                }
        ) {
        val context = LocalContext.current
        val requestDownloadVideo = remember {
            { video: FeedDownloadVideo -> pendingDownloadVideos = listOf(video) }
        }
        val requestDownloadVideoByBvid = remember {
            { bvid: String, title: String ->
                pendingDownloadVideos = listOf(FeedDownloadVideo(bvid = bvid, title = title))
            }
        }

        DynamicCardHeader(
            wallpaperCard = hasOuterWallpaperCard,
            item = item,
            author = author,
            authorTimeText = authorTimeText,
            navigation = actions.navigation,
            interaction = actions.interaction,
            openDynamicDetail = openDynamicDetail,
            allowCopyFullText = presentation.allowCopyFullText,
            menuCapabilities = menuCapabilities,
            cardClickAction = cardClickAction,
            watchLaterAid = watchLaterAid,
            isCurrentlyTop = isCurrentlyTop,
            deleteAction = deleteAction,
            onDownloadVideo = requestDownloadVideo,
            onShareImage = { shareImagePreview = true },
            onReplySettingsLoaded = { oid, type, data ->
                replyInteractionOid = oid
                replyInteractionType = type
                showReplyInteractionDialog = data
            },
            onBlockAuthor = { pendingBlockAuthor = it },
            onRequestDelete = { pendingDeleteAction = it },
        )

        //  风险提示条（module_dispute：如“视频内含有危险行为，请勿模仿”，点击打开 jump_url）
        item.modules.module_dispute?.takeIf(::shouldShowDynamicDispute)?.let { dispute ->
            val showDispute = presentation.showDisputeWarning ?: androidx.compose.runtime.remember(context) {
                com.android.purebilibili.core.store.ContentDisplaySettings.observe(
                    context, com.android.purebilibili.core.store.ContentDisplaySettings.DYNAMIC_WARNING
                )
            }.collectAsStateWithLifecycle(initialValue = false).value
            if (showDispute) {
                val disputeColors = resolveAccessibleContainerColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    contentColor = AppContentColors.secondaryText(),
                    backgroundColor = MaterialTheme.colorScheme.surface,
                    fallbackContentColors = listOf(
                        AppContentColors.primaryText(),
                        MaterialTheme.colorScheme.onBackground,
                    ),
                )
                val disputeClickModifier = if (dispute.jump_url.isNotBlank()) {
                    Modifier.appActionClickable {
                        val target = if (dispute.jump_url.startsWith("//")) {
                            "https:${dispute.jump_url}"
                        } else {
                            dispute.jump_url
                        }
                        uriHandler.openUri(target)
                    }
                } else {
                    Modifier
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = AppSpacingTokens.Medium)
                        .clip(AppShapes.container(ContainerLevel.Chip))
                        .background(disputeColors.containerColor)
                        .then(disputeClickModifier)
                        .padding(
                            horizontal = AppSpacingTokens.Small,
                            vertical = AppSpacingTokens.Small
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppIcon(
                        rememberAppWarningIcon(),
                        contentDescription = null,
                        modifier = Modifier.size(AppSpacingTokens.Small + AppSpacingTokens.Micro),
                        tint = disputeColors.contentColor
                    )
                    Spacer(modifier = Modifier.width(AppSpacingTokens.ExtraSmall))
                    AppText(
                        dispute.title.ifBlank { dispute.desc },
                        fontSize = MaterialTheme.typography.labelMedium.fontSize,
                        color = disputeColors.contentColor
                    )
                }
            }
        }

        //  动态内容文字（支持@高亮 / 表情）；优先可渲染表情的 desc 或 opus summary
        val visibleOpusSummaryDescForBody = remember(opus?.summary, renderableOpusPics) {
            val currentOpus = opus ?: return@remember null
            currentOpus.summary?.let { summary ->
                resolveDynamicOpusSummaryDescForImages(
                    text = summary.text,
                    richTextNodes = summary.rich_text_nodes,
                    hasImages = renderableOpusPics.isNotEmpty()
                )
            }
        }
        val preferredBodyDesc = resolvePreferredDynamicDesc(
            primary = visibleDynamicDesc,
            fallback = visibleOpusSummaryDescForBody
        )
        val leadingTopicsResult = remember(
            content?.topic,
            preferredBodyDesc,
            fullOpusContentBlocks,
            hasFullOpusDetailContent,
        ) {
            extractDynamicLeadingTopics(
                officialTopic = content?.topic,
                desc = preferredBodyDesc,
                opusBlocks = if (hasFullOpusDetailContent) fullOpusContentBlocks else emptyList(),
            )
        }
        val bodyDescForCard = leadingTopicsResult.remainingDesc
        val effectiveOpusContentBlocks = if (hasFullOpusDetailContent) {
            leadingTopicsResult.remainingOpusBlocks
        } else {
            fullOpusContentBlocks
        }
        if (leadingTopicsResult.topics.isNotEmpty()) {
            DynamicTopicLabelRow(
                topics = leadingTopicsResult.topics,
                onTopicClick = onTopicClick,
                onTopicKeywordClick = onTopicKeywordClick,
                modifier = Modifier.padding(bottom = AppSpacingTokens.Micro),
            )
        }

        // 动态标题 (Opus / 专栏 / 带标题图文，统一定位在正文与媒体卡片最上方，对齐 PiliPlus)
        val dynamicCardTitle = remember(opus?.title, content?.major?.article?.title) {
            resolveDynamicHeadlineTitle(
                opus = opus,
                article = content?.major?.article
            )
        }
        if (dynamicCardTitle != null) {
            AppText(
                text = dynamicCardTitle,
                fontSize = MaterialTheme.typography.titleMedium.fontSize,
                fontWeight = FontWeight.Bold,
                color = AppContentColors.primaryText(),
                maxLines = if (isDetail) Int.MAX_VALUE else 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = AppSpacingTokens.Small)
            )
        }

        // 失效/删除动态占位提示（对齐 PiliPlus 的 noneWidget 处理）
        val isNoneMajor = content?.major?.type == "MAJOR_TYPE_NONE" || item.type == "DYNAMIC_TYPE_NONE"
        if (isNoneMajor) {
            val tips = content?.major?.none?.tips?.trim()?.takeIf { it.isNotEmpty() } ?: stringResource(R.string.w11_dynamic_invalid_or_deleted)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = AppSpacingTokens.Small)
                    .clip(AppShapes.container(ContainerLevel.Chip))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    .padding(horizontal = AppSpacingTokens.Medium, vertical = AppSpacingTokens.Small),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIcon(
                    rememberAppWarningIcon(),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = AppContentColors.secondaryText()
                )
                Spacer(modifier = Modifier.width(AppSpacingTokens.Small))
                AppText(
                    text = tips,
                    fontSize = MaterialTheme.typography.bodySmall.fontSize,
                    color = AppContentColors.secondaryText()
                )
            }
        }

        val dynamicCardEmoteMap = remember(content?.desc, opus?.summary, preferredBodyDesc, fullOpusContentBlocks) {
            buildMap {
                putAll(collectDynamicEmojiUrlMap(content?.desc?.rich_text_nodes.orEmpty()))
                putAll(collectDynamicEmojiUrlMap(opus?.summary?.rich_text_nodes.orEmpty()))
                putAll(collectDynamicEmojiUrlMap(preferredBodyDesc?.rich_text_nodes.orEmpty()))
                fullOpusContentBlocks.forEach { block ->
                    if (block is OpusContentBlock.Text) {
                        putAll(collectDynamicEmojiUrlMap(block.richTextNodes))
                    }
                }
            }
        }
        DynamicCardBodyText(
            item = item,
            preferredBodyDesc = bodyDescForCard,
            hasFullOpusDetailContent = hasFullOpusDetailContent,
            isDetail = isDetail,
            showWebLinkPreviews = !menuCapabilities.isPrivate,
            navigation = actions.navigation,
            openDynamicDetail = openDynamicDetail,
            dynamicCardEmoteMap = dynamicCardEmoteMap,
            onVoteClick = { pendingVoteId = it },
        )

        DynamicCardInteractionPreview(
            item = item,
            isDetail = isDetail,
            navigation = actions.navigation,
            dynamicCardEmoteMap = dynamicCardEmoteMap,
        )

        //  视频类型动态 - 大图预览
        content?.major?.archive?.let { archive ->
            val playableBvid = resolveArchivePlayableBvid(archive)
            val fallbackTitle = stringResource(R.string.w11_dynamic_video_fallback)
            val videoMenuConfig = remember(
                archive,
                author,
                fallbackTitle,
                actions.interaction.onWatchLaterClick,
            ) {
                resolveDynamicArchiveVideoMenuConfig(
                    archive = archive,
                    author = author,
                    fallbackTitle = fallbackTitle,
                    onWatchLaterClick = actions.interaction.onWatchLaterClick,
                    onDownloadVideo = requestDownloadVideoByBvid,
                )
            }
            VideoCardLarge(
                archive = archive,
                sourceIdentity = playableBvid ?: archive.bvid,
                publishTs = author?.pub_ts ?: 0L,
                onClick = {
                    playableBvid?.let(onVideoClick)
                        ?: openDynamicDetail?.invoke(item.id_str)
                },
                sharedElementKey = com.android.purebilibili.core.ui.transition.videoPlayerSharedElementKey(archive.bvid),
                menuConfig = videoMenuConfig,
            )
            Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))
        }

        content?.major?.pgc?.let { pgc ->
            val bangumiTarget = resolveArchiveBangumiTarget(pgc)
            VideoCardLarge(
                archive = pgc,
                sourceIdentity = bangumiTarget?.let { "bangumi_${it.seasonId}" } ?: pgc.bvid,
                publishTs = author?.pub_ts ?: 0L,
                cornerBadgeText = stringResource(R.string.w11_bangumi),
                onClick = {
                    bangumiTarget?.let { onBangumiClick(it.seasonId, it.epId) }
                        ?: openDynamicDetail?.invoke(item.id_str)
                },
                sharedElementKey = com.android.purebilibili.core.ui.transition.videoPlayerSharedElementKey(
                    pgc.bvid.ifBlank { item.id_str }
                )
            )
            Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))
        }

        DynamicCardDrawMedia(
            item = item,
            content = content,
            author = author,
            visibleDynamicDesc = visibleDynamicDesc,
            gifImageLoader = gifImageLoader,
            isDetail = isDetail,
            hasFullOpusDetailContent = hasFullOpusDetailContent,
            fullOpusContentBlocks = fullOpusContentBlocks,
            renderableOpusPics = renderableOpusPics,
            dynamicPreviewTextVisible = dynamicPreviewTextVisible,
        )

        DynamicOpusMedia(
            item = item,
            content = content,
            renderableOpusPics = renderableOpusPics,
            fullOpusContentBlocks = effectiveOpusContentBlocks,
            preferredBodyDesc = bodyDescForCard,
            gifImageLoader = gifImageLoader,
            isDetail = isDetail,
            detailImageLayout = detailImageLayout,
            navigation = actions.navigation,
            openDynamicDetail = openDynamicDetail,
            dynamicCardEmoteMap = dynamicCardEmoteMap,
            showWebLinkPreviews = !menuCapabilities.isPrivate,
            dynamicPreviewTextVisible = dynamicPreviewTextVisible,
            onReserveClick = onReserveClick,
            onVoteClick = { pendingVoteId = it },
            openLinkCardTarget = openLinkCardTarget,
            openContentUrl = openContentUrl,
            author = author,
            visibleDynamicDesc = visibleDynamicDesc,
            hasFullOpusDetailContent = hasFullOpusDetailContent,
        )

        DynamicCardArticleImages(
            item = item,
            content = content,
            author = author,
            visibleDynamicDesc = visibleDynamicDesc,
            gifImageLoader = gifImageLoader,
            isDetail = isDetail,
            dynamicPreviewTextVisible = dynamicPreviewTextVisible,
        )

        val hasVisibleBodyContent = shouldRenderDynamicRichText(bodyDescForCard) ||
            (hasFullOpusDetailContent && effectiveOpusContentBlocks.isNotEmpty()) ||
            dynamicCardTitle != null ||
            content?.major?.draw?.items?.isNotEmpty() == true ||
            renderableOpusPics.isNotEmpty() ||
            content?.major?.archive != null ||
            content?.major?.pgc != null ||
            content?.major?.article != null ||
            content?.major?.live != null ||
            content?.major?.live_rcmd != null ||
            content?.major?.ugc_season != null ||
            item.orig != null

        DynamicCardAttachedMedia(
            item = item,
            content = content,
            author = author,
            navigation = actions.navigation,
            openDynamicDetail = openDynamicDetail,
            openContentUrl = openContentUrl,
            hasVisibleBodyContent = hasVisibleBodyContent,
            onWatchLaterClick = actions.interaction.onWatchLaterClick,
            onDownloadVideo = requestDownloadVideoByBvid,
        )

        //  转发动态 - 嵌套显示原始内容
        if (type == DynamicType.FORWARD && item.orig != null) {
            val checkedItemOrig = requireNotNull(item.orig)
            ForwardedContent(
                orig = checkedItemOrig,
                onVideoClick = onVideoClick,
                onBangumiClick = onBangumiClick,
                onUserClick = onUserClick,
                onTopicClick = onTopicClick,
                onTopicKeywordClick = onTopicKeywordClick,
                onDynamicDetailClick = openDynamicDetail,
                onArticleClick = onArticleClick,
                onLiveClick = onLiveClick,
                onMusicClick = onMusicClick,
                onWatchLaterClick = actions.interaction.onWatchLaterClick,
                onDownloadVideo = requestDownloadVideoByBvid,
                gifImageLoader = gifImageLoader,
                defaultPreviewTextVisible = dynamicPreviewTextVisible,
                collapseWebLinks = isDetail,
                showWebLinkPreviews = !menuCapabilities.isPrivate,
                isDetail = isDetail,
            )
            Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))
        }

        additionalLinkCard?.let { linkCard ->
            DynamicLinkCardSlot(
                card = linkCard,
                dynamicId = item.id_str,
                onReserveClick = onReserveClick,
                onVoteClick = { voteId -> pendingVoteId = voteId },
                onOpenCard = openLinkCardTarget,
                onOpenUrl = { url -> openContentUrl(url) },
            )
            Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))
        }

        DynamicCardActionBar(
            item = item,
            stat = stat,
            forwardCountDelta = forwardCountDelta,
            effectiveIsLiked = effectiveIsLiked,
            interaction = actions.interaction,
        )
        }

        if (!isDetail) {
            DynamicCardFeedFooter(item, onUnfoldRelatedClick)
        }
    }
    }
}

@Composable
private fun DynamicCardFeedFooter(
    item: DynamicItem,
    onUnfoldRelatedClick: ((String) -> Unit)?,
) {
    // 折叠入口与可点击正文并列，点击折叠入口只展开相关动态。
    val foldStatement = resolveDynamicFoldStatement(item.modules.module_fold)
    if (foldStatement != null) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = resolveDynamicCardContentPadding())
                .clip(AppShapes.container(ContainerLevel.Chip))
                .appActionClickable(enabled = onUnfoldRelatedClick != null) {
                    onUnfoldRelatedClick?.invoke(item.id_str)
                }
                .padding(
                    horizontal = AppSpacingTokens.Small,
                    vertical = AppSpacingTokens.Small,
                ),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val foldUsers = item.modules.module_fold?.users.orEmpty().take(3)
            if (foldUsers.isNotEmpty()) {
                val foldFaceContext = LocalContext.current
                val foldFaceSizePx = with(LocalDensity.current) { 22.dp.roundToPx().coerceIn(48, 128) }
                Box(modifier = Modifier.height(22.dp)) {
                    foldUsers.forEachIndexed { index, user ->
                        val foldFaceRequest = remember(foldFaceContext, user.face, foldFaceSizePx) {
                            coil3.request.ImageRequest.Builder(foldFaceContext)
                                .data(user.face.let { if (it.startsWith("http://")) it.replace("http://", "https://") else it })
                                .size(foldFaceSizePx)
                                .crossfade(false)
                                .build()
                        }
                        PageAwareAsyncImage(
                            model = foldFaceRequest,
                            contentDescription = null,
                            modifier = Modifier
                                .offset(x = (index * 14).dp)
                                .size(22.dp)
                                .clip(CircleShape)
                                .border(AppSurfaceTokens.OutlineWidth, AppSurfaceTokens.surface(), CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    }
                }
                Spacer(modifier = Modifier.width(AppSpacingTokens.Small))
            }
            AppText(
                foldStatement,
                fontSize = MaterialTheme.typography.labelSmall.fontSize,
                color = AppContentColors.secondaryText()
            )
            Spacer(modifier = Modifier.width(AppSpacingTokens.ExtraSmall))
            AppIcon(
                rememberAppChevronDownIcon(),
                contentDescription = null,
                modifier = Modifier.size(AppSpacingTokens.Small + AppSpacingTokens.ExtraSmall),
                tint = AppContentColors.secondaryText()
            )
        }
    }

    if (LocalGlobalWallpaperBackdropVisible.current) return
    AppHorizontalDivider(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.32f),
        thickness = AppSpacingTokens.Micro * 0.35f
    )
}

@Composable
private fun DynamicReplySettingsDialog(
    showReplyInteractionDialog: ReplyInteractionData?,
    replyInteractionOid: Long,
    replyInteractionType: Int,
    onManageAction: (DynamicManageAction) -> Unit,
    onDismissRequest: () -> Unit,
) {
    // 评论互动设置包括评论精选和评论开关。
    showReplyInteractionDialog?.let { interactionData ->
        val selection = interactionData.up_reply_selection
        val reply = interactionData.up_reply
        val selectionEnabled = selection?.status == 1
        val replyEnabled = reply?.status == 1
        AppAlertDialog(
            onDismissRequest = onDismissRequest,
            title = { AppText(stringResource(R.string.w11_comment_interaction_settings)) },
            text = {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppShapes.container(ContainerLevel.Chip))
                            .appActionClickable(enabled = selection?.can_modify == true) {
                                onDismissRequest()
                                onManageAction(
                                    DynamicManageAction.SetReplySubject(
                                        oid = replyInteractionOid,
                                        replyType = replyInteractionType,
                                        action = resolveDynamicReplySelectionAction(selectionEnabled)
                                    )
                                )
                            }
                            .padding(
                                horizontal = AppSpacingTokens.Medium,
                                vertical = AppSpacingTokens.Medium,
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIcon(
                            rememberAppCommentIcon(),
                            contentDescription = null,
                            modifier = Modifier.size(AppSpacingTokens.Large),
                            tint = AppContentColors.primaryText()
                        )
                        Spacer(modifier = Modifier.width(AppSpacingTokens.Small))
                        AppText(
                            stringResource(if (selectionEnabled) R.string.w11_stop_selected_comments else R.string.w11_enable_selected_comments),
                            color = if (selection?.can_modify == true) {
                                AppContentColors.primaryText()
                            } else {
                                AppContentColors.secondaryText().copy(0.5f)
                            }
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppShapes.container(ContainerLevel.Chip))
                            .appActionClickable(enabled = reply?.can_modify == true) {
                                onDismissRequest()
                                onManageAction(
                                    DynamicManageAction.SetReplySubject(
                                        oid = replyInteractionOid,
                                        replyType = replyInteractionType,
                                        action = resolveDynamicReplyOpenAction(replyEnabled)
                                    )
                                )
                            }
                            .padding(
                                horizontal = AppSpacingTokens.Medium,
                                vertical = AppSpacingTokens.Medium,
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIcon(
                            rememberAppVisibilityOffIcon(),
                            contentDescription = null,
                            modifier = Modifier.size(AppSpacingTokens.Large),
                            tint = AppContentColors.primaryText()
                        )
                        Spacer(modifier = Modifier.width(AppSpacingTokens.Small))
                        AppText(
                            stringResource(if (replyEnabled) R.string.w11_disable_comments else R.string.w11_restore_comments),
                            color = if (reply?.can_modify == true) {
                                AppContentColors.primaryText()
                            } else {
                                AppContentColors.secondaryText().copy(0.5f)
                            }
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                AppDialogAction(onClick = onDismissRequest) {
                    AppText(stringResource(R.string.w11_cancel))
                }
            }
        )
    }
}

@Composable
private fun DynamicCardHeader(
    wallpaperCard: Boolean,
    item: DynamicItem,
    author: DynamicAuthorModule?,
    authorTimeText: String,
    navigation: DynamicCardNavigationActions,
    interaction: DynamicCardInteractionActions,
    openDynamicDetail: ((String) -> Unit)?,
    allowCopyFullText: Boolean,
    menuCapabilities: DynamicMenuCapabilities,
    cardClickAction: DynamicCardPrimaryAction,
    watchLaterAid: Long?,
    isCurrentlyTop: Boolean,
    deleteAction: DynamicDeleteAction?,
    onDownloadVideo: (FeedDownloadVideo) -> Unit,
    onShareImage: () -> Unit,
    onReplySettingsLoaded: (Long, Int, ReplyInteractionData) -> Unit,
    onBlockAuthor: (DynamicManageAction.BlockAuthor) -> Unit,
    onRequestDelete: (DynamicDeleteAction) -> Unit,
) {
    val context = LocalContext.current
    val onArticleClick = navigation.onArticleClick
    val onBangumiClick = navigation.onBangumiClick
    val onCollectionClick = navigation.onCollectionClick
    val onLiveClick = navigation.onLiveClick
    val onUserClick = navigation.onUserClick
    val onVideoClick = navigation.onVideoClick
    val onCheckDynamicClick = interaction.onCheckDynamicClick
    val onDeleteClick = interaction.onDeleteClick
    val onLoadReplyInteractionStatus = interaction.onLoadReplyInteractionStatus
    val onManageAction = interaction.onManageAction
    val onShareToMessageClick = interaction.onShareToMessageClick
    val onWatchLaterClick = interaction.onWatchLaterClick

    //  用户头部（头像 + 名称 + 时间 + 更多）
    if (author != null) {
        val authorClickMid = remember(item) { resolveDynamicAuthorClickMid(item) }
        val ugcSeason = item.modules.module_dynamic?.major?.ugc_season
        val onAuthorHeaderClick = {
            if (authorClickMid != null) {
                dispatchDynamicCardPrimaryAction(
                    action = DynamicCardPrimaryAction.OpenUser(authorClickMid),
                    onVideoClick = onVideoClick,
                    onBangumiClick = onBangumiClick,
                    onArticleClick = onArticleClick,
                    onDynamicDetailClick = openDynamicDetail,
                    onUserClick = onUserClick,
                    onLiveClick = onLiveClick
                )
            } else if (ugcSeason != null && ugcSeason.id > 0L && onCollectionClick != null) {
                onCollectionClick(ugcSeason.id, ugcSeason.mid, ugcSeason.title, ugcSeason.jump_url)
            }
        }

        val authorTarget = when {
            authorClickMid != null -> BiliPaiNavKey.Space(authorClickMid)
            ugcSeason != null && ugcSeason.id > 0L && onCollectionClick != null ->
                resolveDynamicCollectionTarget(ugcSeason.id, ugcSeason.mid, ugcSeason.title, ugcSeason.jump_url)
            else -> null
        }
        val authorControl = authorTarget?.let {
            rememberSystemWindowNavigationControl(
                it,
                AppShapes.container(ContainerLevel.Card),
                onAuthorHeaderClick,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f).then(authorControl?.modifier ?: Modifier),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 头像
                val authorProfileCd = stringResource(R.string.w11_view_profile_cd_fmt, author.name)
                DynamicAuthorFace(
                    faceUrl = author.face,
                    officialType = author.official_verify?.type,
                    vipStatus = author.vip?.status,
                    faceSize = AppSpacingTokens.DoubleExtraLarge + AppSpacingTokens.Small,
                    modifier = Modifier
                        .size(AppChromeSizeTokens.MinimumTouchTarget)
                        .semantics { contentDescription = authorProfileCd }
                        .appActionClickable(enabled = authorClickMid != null || (ugcSeason != null && ugcSeason.id > 0L && onCollectionClick != null)) {
                            (authorControl?.onClick ?: onAuthorHeaderClick)()
                        },
                )

                Spacer(modifier = Modifier.width(AppSpacingTokens.Medium))

                Column(modifier = Modifier.weight(1f)) {
                    AppText(
                        author.name,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = MaterialTheme.typography.bodyMedium.fontSize,
                        color = resolveUpNameColor(
                            vipStatus = author.vip?.status ?: 0,
                            vipType = author.vip?.type ?: 0,
                            onSurface = AppContentColors.primaryText(),
                            secondary = com.android.purebilibili.core.ui.components.userVipPink(),
                        ),
                        modifier = Modifier.appActionClickable(enabled = authorClickMid != null || (ugcSeason != null && ugcSeason.id > 0L && onCollectionClick != null)) {
                            (authorControl?.onClick ?: onAuthorHeaderClick)()
                        }
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppText(
                            text = authorTimeText + author.pub_action.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty(),
                            fontSize = MaterialTheme.typography.labelSmall.fontSize,
                            color = if (wallpaperCard) AppContentColors.primaryText() else AppContentColors.secondaryText().copy(0.6f),
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        author.decorate?.let { decorate ->
                            DynamicAuthorDecoration(
                                decorate = decorate,
                                modifier = Modifier.padding(start = AppSpacingTokens.ExtraSmall),
                            )
                        }
                    }
                }
            }

            //  置顶标（module_tag：B 站固定返回 "置顶"，对齐 BiliPai 作者区头部样式）
            if (shouldShowDynamicPinnedTag(item.modules.module_tag)) {
                Box(
                    modifier = Modifier
                        .padding(start = AppSpacingTokens.ExtraSmall)
                        .border(
                            width = AppSurfaceTokens.OutlineWidth,
                            color = AppContentColors.accent(),
                            shape = AppShapes.container(ContainerLevel.Tag)
                        )
                        .padding(
                            horizontal = AppSpacingTokens.ExtraSmall,
                            vertical = AppSpacingTokens.Micro
                        )
                ) {
                    AppText(
                        item.modules.module_tag?.text.orEmpty(),
                        fontSize = MaterialTheme.typography.labelSmall.fontSize,
                        color = AppContentColors.accent()
                    )
                }
            }

            val moreIcon = rememberAppMoreIcon()
            val linkIcon = rememberAppLinkIcon()
            val shareIcon = rememberAppShareIcon()
            val historyIcon = rememberAppHistoryIcon()
            val deleteIcon = rememberAppDeleteIcon()
            val visibilityOffIcon = rememberAppVisibilityOffIcon()
            val chevronUpIcon = rememberAppChevronUpIcon()
            val visibilityOnIcon = rememberAppVisibilityOnIcon()
            val commentIcon = rememberAppCommentIcon()
            val downloadIcon = rememberAppDownloadIcon()
            val warningIcon = rememberAppWarningIcon()
            val errorTint = AppContentColors.error()
            val fullText = if (allowCopyFullText) {
                remember(item) { resolveDynamicFullText(item) }
            } else ""
            val copyFullText = if (fullText.isNotBlank()) rememberClipboardCopyHandler() else null
            var showFreeCopySheet by remember(item.id_str, fullText) { mutableStateOf(false) }
            val offerTranslation = remember(fullText) { shouldOfferDynamicTranslation(fullText) }
            AppWindowActionMenu(
                groups = listOf(
                    buildList {
                        add(
                            AppWindowAction(
                                label = stringResource(R.string.w11_copy_link),
                                icon = linkIcon,
                                onClick = {
                                    val dynamicUrl = "https://t.bilibili.com/${item.id_str}"
                                    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                                        as android.content.ClipboardManager
                                    clipboard.setPrimaryClip(
                                        android.content.ClipData.newPlainText(context.getString(R.string.w11_dynamic_link_label), dynamicUrl)
                                    )
                                    AppStatusPillBus.showOrToast(
                                        context,
                                        context.getString(R.string.w11_link_copied))
                                },
                            )
                        )
                        if (copyFullText != null) {
                            add(
                                AppWindowAction(
                                    label = stringResource(R.string.w11_copy_full_text),
                                    icon = Icons.Outlined.ContentCopy,
                                    onClick = { copyFullText(fullText, context.getString(R.string.w11_dynamic_full_text_label)) },
                                )
                            )
                            add(
                                AppWindowAction(
                                    label = stringResource(R.string.vp_cmt_act_free_copy),
                                    icon = Icons.Filled.SelectAll,
                                    onClick = { showFreeCopySheet = true },
                                )
                            )
                        }
                        if (offerTranslation) {
                            add(
                                AppWindowAction(
                                    label = stringResource(R.string.w11_translate_text),
                                    icon = Icons.Outlined.Translate,
                                    onClick = {
                                        if (!launchSystemTextTranslation(context, fullText)) {
                                            AppStatusPillBus.showOrToast(
                                                context,
                                                context.getString(R.string.w11_no_translator_app)
                                            )
                                        }
                                    },
                                )
                            )
                        }
                        add(
                            AppWindowAction(
                                label = stringResource(R.string.w11_share_dynamic),
                                icon = shareIcon,
                                onClick = { shareDynamicLink(context, item) },
                            )
                        )
                        if (watchLaterAid != null && onWatchLaterClick != null) {
                            add(
                                AppWindowAction(
                                    label = stringResource(R.string.w11_watch_later),
                                    icon = historyIcon,
                                    waitForGlassDismissal = false,
                                    onClick = { onWatchLaterClick(watchLaterAid) },
                                )
                            )
                        }
                        val dynamicVideoForDownload = remember(item, cardClickAction, context) {
                            val openAction = cardClickAction as? DynamicCardPrimaryAction.OpenVideo
                            val bvid = openAction?.bvid?.takeIf { it.startsWith("BV", ignoreCase = true) }
                            if (bvid == null) {
                                null
                            } else {
                                val major = (item.orig ?: item).modules.module_dynamic?.major
                                val title = major?.archive?.title?.takeIf(String::isNotBlank)
                                    ?: major?.ugc_season?.title?.takeIf(String::isNotBlank)
                                    ?: major?.ugc_season?.archive?.title?.takeIf(String::isNotBlank)
                                    ?: context.getString(R.string.w11_dynamic_video_fallback)
                                FeedDownloadVideo(bvid = bvid, title = title)
                            }
                        }
                        if (dynamicVideoForDownload != null) {
                            add(
                                AppWindowAction(
                                    label = stringResource(R.string.w11_cache_video),
                                    icon = downloadIcon,
                                    onClick = { onDownloadVideo(dynamicVideoForDownload) },
                                )
                            )
                        }
                        run {
                            add(
                                AppWindowAction(
                                    label = stringResource(R.string.w11_save_share_images),
                                    icon = historyIcon,
                                    onClick = { onShareImage() },
                                )
                            )
                        }
                        val canShareToMessage = item.basic?.comment_type in setOf(11, 17) &&
                            item.modules.module_author?.mid != null
                        if (onShareToMessageClick != null && canShareToMessage) {
                            add(
                                AppWindowAction(
                                    label = stringResource(R.string.w11_share_to_message),
                                    icon = shareIcon,
                                    onClick = onShareToMessageClick,
                                )
                            )
                        }
                        if (onCheckDynamicClick != null && menuCapabilities.isOwnDynamic) {
                            add(
                                AppWindowAction(
                                    label = stringResource(R.string.w11_check_dynamic),
                                    icon = warningIcon,
                                    onClick = onCheckDynamicClick,
                                )
                            )
                        }
                    },
                    buildList {
                        if (!menuCapabilities.isOwnDynamic) {
                            add(
                                AppWindowAction(
                                    label = stringResource(R.string.w11_not_interested),
                                    icon = visibilityOffIcon,
                                    onClick = {
                                        onManageAction(DynamicManageAction.NotInterested(item.id_str))
                                    },
                                )
                            )
                        }
                        if (menuCapabilities.canToggleTop) {
                            add(
                                AppWindowAction(
                                    label = resolveDynamicPinnedMenuLabel(isCurrentlyTop),
                                    icon = chevronUpIcon,
                                    onClick = {
                                        onManageAction(
                                            DynamicManageAction.ToggleTop(item.id_str, isCurrentlyTop)
                                        )
                                    },
                                )
                            )
                        }
                        if (menuCapabilities.canSetVisibility) {
                            add(
                                AppWindowAction(
                                    label = resolveDynamicVisibilityMenuLabel(
                                        isPrivate = menuCapabilities.isPrivate
                                    ),
                                    icon = visibilityOnIcon,
                                    onClick = {
                                        onManageAction(
                                            DynamicManageAction.SetVisibility(
                                                dynamicId = item.id_str,
                                                dynType = resolveDynamicDynType(item),
                                                isPrivate = !menuCapabilities.isPrivate
                                            )
                                        )
                                    },
                                )
                            )
                        }
                        if (menuCapabilities.canManageComments) {
                            add(
                                AppWindowAction(
                                    label = stringResource(R.string.w11_comment_interaction_settings),
                                    icon = commentIcon,
                                    onClick = {
                                        val oid = resolveDynamicReplySubjectOid(item)
                                        if (oid == null || onLoadReplyInteractionStatus == null) {
                                            AppStatusPillBus.showOrToast(
                                                context,
                                                context.getString(R.string.w11_reply_settings_unsupported))
                                        } else {
                                            onLoadReplyInteractionStatus(
                                                oid,
                                                resolveDynamicReplySubjectType(item)
                                            ) { data ->
                                                if (data == null) {
                                                    AppStatusPillBus.showOrToast(
                                                        context,
                                                        context.getString(R.string.w11_fetch_reply_settings_failed))
                                                } else {
                                                    onReplySettingsLoaded(oid, resolveDynamicReplySubjectType(item), data)
                                                }
                                            }
                                        }
                                    },
                                )
                            )
                        }
                        if (menuCapabilities.canBlockAuthor) {
                            add(
                                AppWindowAction(
                                    label = stringResource(R.string.w11_block_this_up),
                                    icon = visibilityOffIcon,
                                    onClick = {
                                        onBlockAuthor(
                                            DynamicManageAction.BlockAuthor(
                                                authorMid = author.mid,
                                                authorName = author.name.ifBlank { context.getString(R.string.w11_this_user) },
                                                authorFace = author.face,
                                            )
                                        )
                                    },
                                )
                            )
                        }
                    },
                    buildList {
                        if (menuCapabilities.canEdit) {
                            add(
                                AppWindowAction(
                                    label = stringResource(R.string.w11_edit_dynamic),
                                    onClick = {
                                        onManageAction(
                                            DynamicManageAction.Edit(
                                                dynamicId = item.id_str,
                                                initialDraft = resolveDynamicEditDraft(item),
                                                replyOid = resolveDynamicReplySubjectOid(item),
                                                replyType = resolveDynamicReplySubjectType(item),
                                            )
                                        )
                                    },
                                )
                            )
                        }
                        if (deleteAction != null && onDeleteClick != null) {
                            add(
                                AppWindowAction(
                                    label = deleteAction.label,
                                    icon = deleteIcon,
                                    iconTint = errorTint,
                                    onClick = { onRequestDelete(deleteAction) },
                                )
                            )
                        }
                        if (menuCapabilities.canReport) {
                            add(
                                AppWindowAction(
                                    label = stringResource(R.string.w11_report),
                                    icon = warningIcon,
                                    iconTint = errorTint,
                                    onClick = {
                                        onManageAction(
                                            DynamicManageAction.Report(
                                                dynamicId = item.id_str,
                                                authorMid = author.mid
                                            )
                                        )
                                    },
                                )
                            )
                        }
                    },
                ),
            ) {
                AppIcon(
                    moreIcon,
                    contentDescription = stringResource(R.string.w11_more),
                    tint = if (wallpaperCard) AppContentColors.primaryText() else AppContentColors.secondaryText().copy(0.5f)
                )
            }
            if (showFreeCopySheet && fullText.isNotBlank()) {
                TextSelectionBottomSheet(
                    text = fullText,
                    title = stringResource(R.string.w11_select_dynamic_content),
                    onDismiss = { showFreeCopySheet = false },
                )
            }
        }
        Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))
    }
}

@Composable
private fun DynamicCardBodyText(
    item: DynamicItem,
    preferredBodyDesc: DynamicDesc?,
    hasFullOpusDetailContent: Boolean,
    isDetail: Boolean,
    showWebLinkPreviews: Boolean,
    navigation: DynamicCardNavigationActions,
    openDynamicDetail: ((String) -> Unit)?,
    dynamicCardEmoteMap: Map<String, String>,
    onVoteClick: (Long) -> Unit,
) {
    val onArticleClick = navigation.onArticleClick
    val onBangumiClick = navigation.onBangumiClick
    val onLiveClick = navigation.onLiveClick
    val onMusicClick = navigation.onMusicClick
    val onOpenLink = navigation.onOpenLink
    val onTopicClick = navigation.onTopicClick
    val onTopicKeywordClick = navigation.onTopicKeywordClick
    val onUserClick = navigation.onUserClick
    val onVideoClick = navigation.onVideoClick

    if (!hasFullOpusDetailContent) preferredBodyDesc?.let { desc ->
        if (shouldRenderDynamicRichText(desc)) {
            // 信息流按实际排版折叠，换行较多的短文本与窄窗口同样受行数限制。
            // 详情页保留全文；转发引用遵循相同的行数限制。
            var bodyTextOverflow by remember(item.id_str, desc, isDetail) { mutableStateOf(false) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = AppSpacingTokens.Medium),
            ) {
                Column {
                    RichTextContent(
                        onLinkClick = onOpenLink,
                        desc = desc,
                        collapseWebLinks = isDetail,
                        showWebLinkPreviews = showWebLinkPreviews,
                        onUserClick = onUserClick,
                        onTopicClick = onTopicClick,
                        onTopicKeywordClick = onTopicKeywordClick,
                        onVoteClick = onVoteClick,
                        onVideoClick = onVideoClick,
                        onDynamicDetailClick = openDynamicDetail,
                        onBangumiClick = onBangumiClick,
                        onArticleClick = onArticleClick,
                        onLiveClick = onLiveClick,
                        onMusicClick = onMusicClick,
                        maxLines = if (!isDetail) DYNAMIC_FEED_TEXT_MAX_LINES else Int.MAX_VALUE,
                        overflow = if (!isDetail) TextOverflow.Ellipsis else TextOverflow.Clip,
                        onTextLayout = { bodyTextOverflow = it.hasVisualOverflow },
                        extraEmoteUrlMap = dynamicCardEmoteMap,
                    )
                    if (!isDetail && bodyTextOverflow && openDynamicDetail != null) {
                        AppText(
                            text = stringResource(R.string.w11_expand_more),
                            fontSize = MaterialTheme.typography.bodySmall.fontSize,
                            color = AppContentColors.accent(),
                            modifier = Modifier
                                .padding(top = AppSpacingTokens.ExtraSmall)
                                .clip(AppShapes.container(ContainerLevel.Chip))
                                .appActionClickable(onClick = { openDynamicDetail?.invoke(item.id_str) })
                                .padding(vertical = AppSpacingTokens.Micro),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DynamicCardInteractionPreview(
    item: DynamicItem,
    isDetail: Boolean,
    navigation: DynamicCardNavigationActions,
    dynamicCardEmoteMap: Map<String, String>,
) {
    val context = LocalContext.current
    val onOpenLink = navigation.onOpenLink
    val onUserClick = navigation.onUserClick

    //  互动条：UP 主觉得很赞 / 相关评论提示
    val commentPreviewVisible = !isDetail && LocalDynamicCommentPreviewVisible.current
    val interactionItems = remember(item, commentPreviewVisible) {
        resolveVisibleDynamicInteractionItems(item, commentPreviewVisible)
    }
    if (interactionItems.isNotEmpty()) {
        val interactionBarColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = AppSpacingTokens.ExtraSmall, bottom = AppSpacingTokens.Medium)
                .drawBehind {
                    val strokeWidth = 1.5.dp.toPx()
                    drawLine(
                        color = interactionBarColor,
                        start = Offset(0f, 0f),
                        end = Offset(0f, size.height),
                        strokeWidth = strokeWidth
                    )
                }
                .padding(start = AppSpacingTokens.Small),
            verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Micro)
        ) {
            interactionItems.forEach { preview ->
                val interactionItem = preview.item
                val desc = interactionItem.desc ?: return@forEach
                val previewTarget = preview.commentTarget
                val onPreviewClick: (() -> Unit)? =
                    if (previewTarget != null) {
                        {
                            DynamicRepository.rememberDynamicDetailSeed(item)
                            val url = buildString {
                                append("bilibili://following/detail/${previewTarget.dynamicId}?tab=comment")
                                if (previewTarget.commentRootRpid > 0L) {
                                    append("&root_reply_id=${previewTarget.commentRootRpid}")
                                }
                                if (previewTarget.commentTargetRpid > 0L) {
                                    append("&target_id=${previewTarget.commentTargetRpid}")
                                }
                            }
                            if (onOpenLink != null) {
                                onOpenLink(url)
                            } else {
                                val intent = android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse(url),
                                ).setPackage(context.packageName)
                                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                if (runCatching { context.startActivity(intent) }.isFailure) {
                                    AppStatusPillBus.showOrToast(context, context.getString(R.string.w11_cannot_open_comments))
                                }
                            }
                        }
                    } else null
                Row(
                    modifier = if (onPreviewClick != null) {
                        Modifier
                            .fillMaxWidth()
                            .appActionClickable(
                                onClickLabel = stringResource(R.string.w11_view_comments),
                                role = androidx.compose.ui.semantics.Role.Button,
                                onClick = onPreviewClick,
                            )
                    } else Modifier,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(
                        imageVector = if (interactionItem.type == 1) {
                            Icons.Outlined.ChatBubbleOutline
                        } else {
                            Icons.Outlined.ThumbUp
                        },
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                        tint = AppContentColors.secondaryText()
                    )
                    Spacer(modifier = Modifier.width(AppSpacingTokens.ExtraSmall))
                    RichTextContent(
                        onLinkClick = onOpenLink,
                        desc = desc,
                        collapseWebLinks = isDetail,
                        onUserClick = onUserClick,
                        onTextTap = onPreviewClick,
                        enableInlineSelection = false,
                        fontSize = MaterialTheme.typography.bodySmall.fontSize,
                        lineHeight = MaterialTheme.typography.bodySmall.lineHeight,
                        extraEmoteUrlMap = dynamicCardEmoteMap,
                    )
                }
            }
        }
    }
}

@Composable
private fun DynamicCardDrawMedia(
    item: DynamicItem,
    content: DynamicContentModule?,
    author: DynamicAuthorModule?,
    visibleDynamicDesc: DynamicDesc?,
    gifImageLoader: ImageLoader,
    isDetail: Boolean,
    hasFullOpusDetailContent: Boolean,
    fullOpusContentBlocks: List<OpusContentBlock>,
    renderableOpusPics: List<OpusPic>,
    dynamicPreviewTextVisible: Boolean,
) {
    //  图片类型动态（支持GIF + 点击预览）。详情若已拉到完整 opus 正文，不再叠一层九宫格预览。
    content?.major?.draw?.takeIf {
        shouldRenderDynamicDrawGrid(
            hasFullOpusImageContent = hasFullOpusDetailContent &&
                fullOpusContentBlocks.any {
                    it is OpusContentBlock.Image ||
                        (it is OpusContentBlock.Divider && it.pic != null)
                },
            opusPics = renderableOpusPics,
        )
    }?.let { draw ->
        var selectedImageIndex by remember { mutableIntStateOf(-1) }
        var sourceAnchor by remember { mutableStateOf<ImagePreviewSourceAnchor?>(null) }
        val renderableDrawItems = remember(draw.items) {
            resolveRenderableDrawItems(draw.items)
        }
        val drawPreviewText = remember(author?.name, visibleDynamicDesc?.text) {
            ImagePreviewTextContent(
                headline = author?.name.orEmpty(),
                body = visibleDynamicDesc?.text.orEmpty()
            )
        }

        DrawGridV2(
            items = renderableDrawItems,
            gifImageLoader = gifImageLoader,
            maxDisplayImages = resolveDynamicOpusPreviewImageLimit(isDetail),
            onImagePreviewClick = { index, anchor ->
                val action = resolveDynamicCardMediaAction(item, index)
                if (action is DynamicCardMediaAction.PreviewImages) {
                    selectedImageIndex = action.initialIndex
                    sourceAnchor = anchor
                }
            }
        )
        Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))

        // 全屏图片预览
        if (selectedImageIndex >= 0) {
            ImagePreviewDialog(
                livePhotoVideos = buildMap {
                    content?.major?.opus?.pics.orEmpty().forEach { pic ->
                        normalizeLivePhotoVideoUrl(pic.live_url)?.let { liveUrl ->
                            put(pic.url, liveUrl)
                            put(normalizeImageUrl(pic.url), liveUrl)
                        }
                    }
                    content?.major?.draw?.items.orEmpty().forEach { pic ->
                        normalizeLivePhotoVideoUrl(pic.live_url)?.let { liveUrl ->
                            put(pic.src, liveUrl)
                            put(normalizeImageUrl(pic.src), liveUrl)
                        }
                    }
                },
                images = renderableDrawItems.map { it.src },
                initialIndex = selectedImageIndex,
                sourceRect = sourceAnchor?.rect,
                sourceRects = sourceAnchor?.galleryRects.orEmpty(),
                sourceKey = sourceAnchor?.sourceKey,
                sourceCornerRadiusDp = sourceAnchor?.cornerRadiusDp
                    ?: resolveDrawGridCornerRadiusDp().toFloat(),
                textContent = drawPreviewText,
                defaultTextVisible = dynamicPreviewTextVisible,
                onDismiss = { selectedImageIndex = -1 }
            )
        }
    }
}

@Composable
private fun DynamicOpusMedia(
    item: DynamicItem,
    content: DynamicContentModule?,
    renderableOpusPics: List<OpusPic>,
    fullOpusContentBlocks: List<OpusContentBlock>,
    preferredBodyDesc: DynamicDesc?,
    gifImageLoader: ImageLoader,
    isDetail: Boolean,
    detailImageLayout: DynamicDetailImageLayout,
    navigation: DynamicCardNavigationActions,
    openDynamicDetail: ((String) -> Unit)?,
    dynamicCardEmoteMap: Map<String, String>,
    showWebLinkPreviews: Boolean,
    dynamicPreviewTextVisible: Boolean,
    onReserveClick: ((DynamicReserveAction, (Result<DynamicReserveResult>) -> Unit) -> Unit)?,
    onVoteClick: (Long) -> Unit,
    openLinkCardTarget: (OpusLinkCard) -> Unit,
    openContentUrl: (String) -> Unit,
    author: DynamicAuthorModule?,
    visibleDynamicDesc: DynamicDesc?,
    hasFullOpusDetailContent: Boolean,
) {
    //  [新增] Opus 图文动态 (新版格式)
    content?.major?.opus?.let { opus ->
        var selectedImageIndex by remember { mutableIntStateOf(-1) }
        var sourceAnchor by remember { mutableStateOf<ImagePreviewSourceAnchor?>(null) }
        val opusExpandedSourceRects = remember(renderableOpusPics) {
            mutableMapOf<Int, androidx.compose.ui.geometry.Rect>()
        }
        val opusImageInsetDp = resolveDynamicCardContentPadding()
        val opusExpandedImageCornerRadiusDp = AppShapes.concentricInnerCornerDp(
            inset = opusImageInsetDp,
            fallbackLevel = ContainerLevel.Card,
            minCorner = 8.dp,
        ).value
        val opusExpandedImageShape = AppShapes.concentricInnerShape(
            inset = opusImageInsetDp,
            fallbackLevel = ContainerLevel.Card,
            minCorner = 8.dp,
        )
        val visibleOpusSummaryDesc = remember(opus.summary, renderableOpusPics) {
            opus.summary?.let { summary ->
                resolveDynamicOpusSummaryDescForImages(
                    text = summary.text,
                    richTextNodes = summary.rich_text_nodes,
                    hasImages = renderableOpusPics.isNotEmpty()
                )
            }
        }
        val opusPreviewText = remember(author?.name, visibleDynamicDesc?.text, visibleOpusSummaryDesc?.text) {
            val body = visibleDynamicDesc?.text.takeUnless { it.isNullOrBlank() }
                ?: visibleOpusSummaryDesc?.text.orEmpty()
            ImagePreviewTextContent(
                headline = author?.name.orEmpty(),
                body = body
            )
        }

        // 正文与标题已在上方统一渲染；此处按需渲染正文内容块与图片列表

        // 显示图片 (转换为 DrawItem 格式复用现有组件)
        if (hasFullOpusDetailContent) {
            val contiguousImageRun = remember(isDetail, fullOpusContentBlocks) {
                if (isDetail) extractContiguousOpusImageRun(fullOpusContentBlocks) else null
            }
            if (contiguousImageRun != null) {
                val opusPicDimensionsByUrl = remember(renderableOpusPics) {
                    renderableOpusPics
                        .filter { it.url.isNotBlank() && it.width > 0 && it.height > 0 }
                        .associateBy { it.url }
                }
                val resolvedMorphImages = remember(contiguousImageRun.images, opusPicDimensionsByUrl) {
                    contiguousImageRun.images.map { pic ->
                        opusPicDimensionsByUrl[pic.url]?.let { known ->
                            if (pic.width > 0 && pic.height > 0) pic
                            else pic.copy(width = known.width, height = known.height)
                        } ?: pic
                    }
                }
                val previewImages = remember(renderableOpusPics) { renderableOpusPics.map { it.url } }
                val opusSelectableBodyText = remember(fullOpusContentBlocks) {
                    buildOpusSelectableBodyText(fullOpusContentBlocks)
                }
                AppSelectionContainer(
                    sheetText = opusSelectableBodyText.ifBlank { null },
                    sheetTitle = stringResource(R.string.w11_select_dynamic_content),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (contiguousImageRun.prefixBlocks.isNotEmpty()) {
                            DynamicOpusFullBody(
                                item = item,
                                content = content,
                                renderableOpusPics = renderableOpusPics,
                                fullOpusContentBlocks = contiguousImageRun.prefixBlocks,
                                preferredBodyDesc = preferredBodyDesc,
                                gifImageLoader = gifImageLoader,
                                isDetail = isDetail,
                                detailImageLayout = detailImageLayout,
                                navigation = navigation,
                                openDynamicDetail = openDynamicDetail,
                                dynamicCardEmoteMap = dynamicCardEmoteMap,
                                showWebLinkPreviews = showWebLinkPreviews,
                                dynamicPreviewTextVisible = dynamicPreviewTextVisible,
                                onReserveClick = onReserveClick,
                                onVoteClick = onVoteClick,
                                openLinkCardTarget = openLinkCardTarget,
                                openContentUrl = openContentUrl,
                                opus = opus,
                                opusPreviewText = opusPreviewText,
                                opusExpandedImageShape = opusExpandedImageShape,
                                opusExpandedImageCornerRadiusDp = opusExpandedImageCornerRadiusDp,
                                opusExpandedSourceRects = opusExpandedSourceRects,
                                emitTrailingThumbnailGrid = false,
                                wrapInSelectionContainer = false,
                            )
                        }
                        DisableSelection {
                            DynamicOpusImageLayoutMorph(
                                images = resolvedMorphImages,
                                layout = detailImageLayout,
                                enabled = true,
                                contentDescription = opus.title.orEmpty(),
                                gridCornerRadiusDp = resolveDrawGridCornerRadiusDp().toFloat(),
                                expandedCornerRadiusDp = opusExpandedImageCornerRadiusDp,
                                expandedSpacing = AppSpacingTokens.Medium,
                                previewSourceRects = opusExpandedSourceRects,
                                onImageClick = { index, anchor ->
                                    val url = resolvedMorphImages.getOrNull(index)?.url
                                    val mappedIndex = url?.let { previewImages.indexOf(it) }?.takeIf { it >= 0 } ?: index
                                    selectedImageIndex = mappedIndex
                                    sourceAnchor = anchor
                                },
                            )
                        }
                        Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))
                        if (contiguousImageRun.suffixBlocks.isNotEmpty()) {
                            DynamicOpusFullBody(
                                item = item,
                                content = content,
                                renderableOpusPics = renderableOpusPics,
                                fullOpusContentBlocks = contiguousImageRun.suffixBlocks,
                                preferredBodyDesc = preferredBodyDesc,
                                gifImageLoader = gifImageLoader,
                                isDetail = isDetail,
                                detailImageLayout = detailImageLayout,
                                navigation = navigation,
                                openDynamicDetail = openDynamicDetail,
                                dynamicCardEmoteMap = dynamicCardEmoteMap,
                                showWebLinkPreviews = showWebLinkPreviews,
                                dynamicPreviewTextVisible = dynamicPreviewTextVisible,
                                onReserveClick = onReserveClick,
                                onVoteClick = onVoteClick,
                                openLinkCardTarget = openLinkCardTarget,
                                openContentUrl = openContentUrl,
                                opus = opus,
                                opusPreviewText = opusPreviewText,
                                opusExpandedImageShape = opusExpandedImageShape,
                                opusExpandedImageCornerRadiusDp = opusExpandedImageCornerRadiusDp,
                                opusExpandedSourceRects = opusExpandedSourceRects,
                                emitTrailingThumbnailGrid = false,
                                wrapInSelectionContainer = false,
                            )
                        }
                    }
                }
                if (selectedImageIndex >= 0) {
                    ImagePreviewDialog(
                        livePhotoVideos = buildMap {
                            content?.major?.opus?.pics.orEmpty().forEach { pic ->
                                normalizeLivePhotoVideoUrl(pic.live_url)?.let { liveUrl ->
                                    put(pic.url, liveUrl)
                                    put(normalizeImageUrl(pic.url), liveUrl)
                                }
                            }
                            content?.major?.draw?.items.orEmpty().forEach { pic ->
                                normalizeLivePhotoVideoUrl(pic.live_url)?.let { liveUrl ->
                                    put(pic.src, liveUrl)
                                    put(normalizeImageUrl(pic.src), liveUrl)
                                }
                            }
                        },
                        images = previewImages,
                        initialIndex = selectedImageIndex,
                        sourceRect = sourceAnchor?.rect,
                        sourceRects = sourceAnchor?.galleryRects.orEmpty(),
                        sourceKey = sourceAnchor?.sourceKey,
                        sourceCornerRadiusDp = sourceAnchor?.cornerRadiusDp
                            ?: resolveDrawGridCornerRadiusDp().toFloat(),
                        textContent = opusPreviewText,
                        defaultTextVisible = dynamicPreviewTextVisible,
                        onDismiss = { selectedImageIndex = -1 },
                    )
                }
            } else {
                DynamicDetailImageLayoutContentTransition(
                    layout = detailImageLayout,
                    enabled = isDetail,
                ) { animatedLayout ->
                    DynamicOpusFullBody(
                        item = item,
                        content = content,
                        renderableOpusPics = renderableOpusPics,
                        fullOpusContentBlocks = fullOpusContentBlocks,
                        preferredBodyDesc = preferredBodyDesc,
                        gifImageLoader = gifImageLoader,
                        isDetail = isDetail,
                        detailImageLayout = animatedLayout,
                        navigation = navigation,
                        openDynamicDetail = openDynamicDetail,
                        dynamicCardEmoteMap = dynamicCardEmoteMap,
                        showWebLinkPreviews = showWebLinkPreviews,
                        dynamicPreviewTextVisible = dynamicPreviewTextVisible,
                        onReserveClick = onReserveClick,
                        onVoteClick = onVoteClick,
                        openLinkCardTarget = openLinkCardTarget,
                        openContentUrl = openContentUrl,
                        opus = opus,
                        opusPreviewText = opusPreviewText,
                        opusExpandedImageShape = opusExpandedImageShape,
                        opusExpandedImageCornerRadiusDp = opusExpandedImageCornerRadiusDp,
                        opusExpandedSourceRects = opusExpandedSourceRects,
                    )
                }
            }
        } else if (renderableOpusPics.isNotEmpty()) {
            val expandOpusFallbackImages = shouldExpandDynamicOpusFallbackImages(
                isDetail = isDetail,
                imageLayout = detailImageLayout,
            )
            if (isDetail) {
                DynamicOpusImageLayoutMorph(
                    images = renderableOpusPics,
                    layout = detailImageLayout,
                    enabled = true,
                    contentDescription = opus.title.orEmpty(),
                    gridCornerRadiusDp = resolveDrawGridCornerRadiusDp().toFloat(),
                    expandedCornerRadiusDp = opusExpandedImageCornerRadiusDp,
                    expandedSpacing = AppSpacingTokens.Medium,
                    previewSourceRects = opusExpandedSourceRects,
                    onImageClick = { index, anchor ->
                        val action = resolveDynamicCardMediaAction(item, index)
                        if (action is DynamicCardMediaAction.PreviewImages) {
                            selectedImageIndex = action.initialIndex
                            sourceAnchor = anchor
                        }
                    },
                )
                Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))
            } else {
                val drawItems = renderableOpusPics.map { pic ->
                    DrawItem(
                        src = pic.url,
                        width = pic.width,
                        height = pic.height,
                        live_url = pic.live_url
                    )
                }
                DrawGridV2(
                    items = drawItems,
                    gifImageLoader = gifImageLoader,
                    maxDisplayImages = resolveDynamicOpusPreviewImageLimit(isDetail = false),
                    onImagePreviewClick = { index, anchor ->
                        val action = resolveDynamicCardMediaAction(item, index)
                        if (action is DynamicCardMediaAction.PreviewImages) {
                            selectedImageIndex = action.initialIndex
                            sourceAnchor = anchor
                        }
                    }
                )
                Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))
            }

            // 全屏图片预览
            if (selectedImageIndex >= 0) {
                ImagePreviewDialog(
                    livePhotoVideos = buildMap {
                        content?.major?.opus?.pics.orEmpty().forEach { pic ->
                            normalizeLivePhotoVideoUrl(pic.live_url)?.let { liveUrl ->
                                put(pic.url, liveUrl)
                                put(normalizeImageUrl(pic.url), liveUrl)
                            }
                        }
                        content?.major?.draw?.items.orEmpty().forEach { pic ->
                            normalizeLivePhotoVideoUrl(pic.live_url)?.let { liveUrl ->
                                put(pic.src, liveUrl)
                                put(normalizeImageUrl(pic.src), liveUrl)
                            }
                        }
                    },
                    images = renderableOpusPics.map { it.url },
                    initialIndex = selectedImageIndex,
                    sourceRect = sourceAnchor?.rect,
                    sourceRects = sourceAnchor?.galleryRects.orEmpty(),
                    sourceKey = sourceAnchor?.sourceKey,
                    sourceCornerRadiusDp = sourceAnchor?.cornerRadiusDp ?: if (expandOpusFallbackImages) {
                        opusExpandedImageCornerRadiusDp
                    } else {
                        resolveDrawGridCornerRadiusDp().toFloat()
                    },
                    textContent = opusPreviewText,
                    defaultTextVisible = dynamicPreviewTextVisible,
                    onDismiss = { selectedImageIndex = -1 }
                )
            }
        }
    }
}

internal fun buildOpusSelectableBodyText(blocks: List<OpusContentBlock>): String {
    return blocks.mapNotNull { block ->
        when (block) {
            is OpusContentBlock.Text -> normalizeDynamicBodyText(block.text).takeIf { it.isNotBlank() }
            is OpusContentBlock.Heading -> block.text.trim().takeIf { it.isNotBlank() }
            is OpusContentBlock.Quote -> block.text.trim().takeIf { it.isNotBlank() }
            is OpusContentBlock.ListBlock -> block.items.mapIndexed { index, listItem ->
                if (block.ordered) "${index + 1}. $listItem" else "• $listItem"
            }.joinToString("\n").takeIf { it.isNotBlank() }
            is OpusContentBlock.Code -> block.text.takeIf { it.isNotBlank() }
            is OpusContentBlock.Divider,
            is OpusContentBlock.Image,
            is OpusContentBlock.LinkCard -> null
        }
    }.joinToString("\n")
}

@Composable
private fun DynamicOpusFullBody(
    item: DynamicItem,
    content: DynamicContentModule?,
    renderableOpusPics: List<OpusPic>,
    fullOpusContentBlocks: List<OpusContentBlock>,
    preferredBodyDesc: DynamicDesc?,
    gifImageLoader: ImageLoader,
    isDetail: Boolean,
    detailImageLayout: DynamicDetailImageLayout,
    navigation: DynamicCardNavigationActions,
    openDynamicDetail: ((String) -> Unit)?,
    dynamicCardEmoteMap: Map<String, String>,
    showWebLinkPreviews: Boolean,
    dynamicPreviewTextVisible: Boolean,
    onReserveClick: ((DynamicReserveAction, (Result<DynamicReserveResult>) -> Unit) -> Unit)?,
    onVoteClick: (Long) -> Unit,
    openLinkCardTarget: (OpusLinkCard) -> Unit,
    openContentUrl: (String) -> Unit,
    opus: OpusMajor,
    opusPreviewText: ImagePreviewTextContent,
    opusExpandedImageShape: Shape,
    opusExpandedImageCornerRadiusDp: Float,
    opusExpandedSourceRects: MutableMap<Int, androidx.compose.ui.geometry.Rect>,
    emitTrailingThumbnailGrid: Boolean = true,
    wrapInSelectionContainer: Boolean = true,
) {
    val expandOpusDetailImages = shouldExpandDynamicOpusDetailImages(detailImageLayout)
    val previewImages = remember(renderableOpusPics) {
        renderableOpusPics.map { it.url }
    }
    // 正文段落和图片列表可能只有一处带尺寸，按 URL 补齐后再测量图片。
    val opusPicDimensionsByUrl = remember(renderableOpusPics) {
        renderableOpusPics
            .filter { it.url.isNotBlank() && it.width > 0 && it.height > 0 }
            .associateBy { it.url }
    }
    var fullContentSelectedImageIndex by remember { mutableIntStateOf(-1) }
    var thumbnailSourceAnchor by remember {
        mutableStateOf<ImagePreviewSourceAnchor?>(null)
    }
    val thumbnailItems = remember(renderableOpusPics) {
        renderableOpusPics.map { pic ->
            DrawItem(
                src = pic.url,
                width = pic.width,
                height = pic.height,
                live_url = pic.live_url,
            )
        }
    }
    val opusSelectableBodyText = remember(fullOpusContentBlocks) {
        buildOpusSelectableBodyText(fullOpusContentBlocks)
    }

    val renderBlocks: @Composable () -> Unit = {
        DynamicOpusBlocksContent(
            item = item,
            fullOpusContentBlocks = fullOpusContentBlocks,
            preferredBodyDesc = preferredBodyDesc,
            gifImageLoader = gifImageLoader,
            isDetail = isDetail,
            expandOpusDetailImages = expandOpusDetailImages,
            previewImages = previewImages,
            opusPicDimensionsByUrl = opusPicDimensionsByUrl,
            thumbnailItems = thumbnailItems,
            navigation = navigation,
            openDynamicDetail = openDynamicDetail,
            dynamicCardEmoteMap = dynamicCardEmoteMap,
            showWebLinkPreviews = showWebLinkPreviews,
            onReserveClick = onReserveClick,
            onVoteClick = onVoteClick,
            openLinkCardTarget = openLinkCardTarget,
            openContentUrl = openContentUrl,
            opus = opus,
            opusExpandedImageShape = opusExpandedImageShape,
            opusExpandedImageCornerRadiusDp = opusExpandedImageCornerRadiusDp,
            opusExpandedSourceRects = opusExpandedSourceRects,
            emitTrailingThumbnailGrid = emitTrailingThumbnailGrid,
            onOpenImagePreview = { index, anchor ->
                fullContentSelectedImageIndex = index
                thumbnailSourceAnchor = anchor
            },
        )
    }

    if (wrapInSelectionContainer) {
        AppSelectionContainer(
            sheetText = opusSelectableBodyText.ifBlank { null },
            sheetTitle = stringResource(R.string.w11_select_dynamic_content),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                renderBlocks()
            }
        }
    } else {
        renderBlocks()
    }

    if (fullContentSelectedImageIndex >= 0) {
        ImagePreviewDialog(
            livePhotoVideos = buildMap {
                content?.major?.opus?.pics.orEmpty().forEach { pic ->
                    normalizeLivePhotoVideoUrl(pic.live_url)?.let { liveUrl ->
                        put(pic.url, liveUrl)
                        put(normalizeImageUrl(pic.url), liveUrl)
                    }
                }
                content?.major?.draw?.items.orEmpty().forEach { pic ->
                    normalizeLivePhotoVideoUrl(pic.live_url)?.let { liveUrl ->
                        put(pic.src, liveUrl)
                        put(normalizeImageUrl(pic.src), liveUrl)
                    }
                }
            },
            images = previewImages,
            initialIndex = fullContentSelectedImageIndex,
            sourceRect = thumbnailSourceAnchor?.rect,
            sourceRects = thumbnailSourceAnchor?.galleryRects.orEmpty(),
            sourceKey = thumbnailSourceAnchor?.sourceKey,
            sourceCornerRadiusDp = thumbnailSourceAnchor?.cornerRadiusDp
                ?: resolveDrawGridCornerRadiusDp().toFloat(),
            textContent = opusPreviewText,
            defaultTextVisible = dynamicPreviewTextVisible,
            onDismiss = { fullContentSelectedImageIndex = -1 }
        )
    }
}

@Composable
private fun DynamicOpusBlocksContent(
    item: DynamicItem,
    fullOpusContentBlocks: List<OpusContentBlock>,
    preferredBodyDesc: DynamicDesc?,
    gifImageLoader: ImageLoader,
    isDetail: Boolean,
    expandOpusDetailImages: Boolean,
    previewImages: List<String>,
    opusPicDimensionsByUrl: Map<String, OpusPic>,
    thumbnailItems: List<DrawItem>,
    navigation: DynamicCardNavigationActions,
    openDynamicDetail: ((String) -> Unit)?,
    dynamicCardEmoteMap: Map<String, String>,
    showWebLinkPreviews: Boolean,
    onReserveClick: ((DynamicReserveAction, (Result<DynamicReserveResult>) -> Unit) -> Unit)?,
    onVoteClick: (Long) -> Unit,
    openLinkCardTarget: (OpusLinkCard) -> Unit,
    openContentUrl: (String) -> Unit,
    opus: OpusMajor,
    opusExpandedImageShape: Shape,
    opusExpandedImageCornerRadiusDp: Float,
    opusExpandedSourceRects: MutableMap<Int, androidx.compose.ui.geometry.Rect>,
    emitTrailingThumbnailGrid: Boolean,
    onOpenImagePreview: (Int, ImagePreviewSourceAnchor?) -> Unit,
) {
    val context = LocalContext.current
    val onArticleClick = navigation.onArticleClick
    val onBangumiClick = navigation.onBangumiClick
    val onLiveClick = navigation.onLiveClick
    val onMusicClick = navigation.onMusicClick
    val onOpenLink = navigation.onOpenLink
    val onTopicClick = navigation.onTopicClick
    val onTopicKeywordClick = navigation.onTopicKeywordClick
    val onUserClick = navigation.onUserClick
    val onVideoClick = navigation.onVideoClick

    var thumbnailGridEmitted = false
    fullOpusContentBlocks.forEach { block ->
        if (shouldEmitOpusThumbnailGridAtBlock(
                block = block,
                thumbnailGridEmitted = thumbnailGridEmitted,
                hasThumbnailItems = thumbnailItems.isNotEmpty(),
                expandImages = expandOpusDetailImages,
            )
        ) {
            thumbnailGridEmitted = true
            DisableSelection {
                DrawGridV2(
                    items = thumbnailItems,
                    gifImageLoader = gifImageLoader,
                    maxDisplayImages = resolveDynamicOpusPreviewImageLimit(isDetail),
                    onImagePreviewClick = onOpenImagePreview,
                )
            }
            Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))
        }
        when (block) {
            is OpusContentBlock.Text -> {
                val blockText = normalizeDynamicBodyText(block.text)
                val richBlockDesc = resolveDynamicOpusTextBlockRichDesc(
                    blockText = blockText,
                    preferredDesc = preferredBodyDesc,
                    blockRichTextNodes = block.richTextNodes,
                )
                if (richBlockDesc != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = AppSpacingTokens.Medium),
                    ) {
                        RichTextContent(
                            onLinkClick = onOpenLink,
                            desc = richBlockDesc,
                            collapseWebLinks = isDetail,
                            showWebLinkPreviews = showWebLinkPreviews,
                            wrapInSelectionContainer = false,
                            onUserClick = onUserClick,
                            onTopicClick = onTopicClick,
                            onTopicKeywordClick = onTopicKeywordClick,
                            onVoteClick = onVoteClick,
                            onVideoClick = onVideoClick,
                            onDynamicDetailClick = openDynamicDetail,
                            onBangumiClick = onBangumiClick,
                            onArticleClick = onArticleClick,
                            onLiveClick = onLiveClick,
                            onMusicClick = onMusicClick,
                            extraEmoteUrlMap = dynamicCardEmoteMap,
                        )
                    }
                } else if (blockText.isNotBlank()) {
                    AppText(
                        text = blockText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = AppContentColors.primaryText(),
                        textAlign = resolveOpusTextAlign(block.alignment),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = AppSpacingTokens.Medium)
                    )
                }
            }
            is OpusContentBlock.Heading -> {
                AppText(
                    text = block.text,
                    style = when (block.level) {
                        1 -> MaterialTheme.typography.headlineSmall
                        3 -> MaterialTheme.typography.titleMedium
                        else -> MaterialTheme.typography.titleLarge
                    },
                    fontWeight = FontWeight.SemiBold,
                    color = AppContentColors.primaryText(),
                    textAlign = resolveOpusTextAlign(block.alignment),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            top = AppSpacingTokens.Small,
                            bottom = AppSpacingTokens.Medium,
                        ),
                )
            }
            is OpusContentBlock.Quote -> {
                AppContentCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = AppSpacingTokens.Medium),
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    contentPadding = PaddingValues(AppSpacingTokens.Medium),
                ) {
                    AppText(
                        text = block.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = AppContentColors.secondaryText(),
                        textAlign = resolveOpusTextAlign(block.alignment),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            is OpusContentBlock.ListBlock -> {
                val listText = block.items.mapIndexed { index, listItem ->
                    if (block.ordered) "${index + 1}. $listItem" else "• $listItem"
                }.joinToString("\n")
                AppText(
                    text = listText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = AppContentColors.primaryText(),
                    textAlign = resolveOpusTextAlign(block.alignment),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = AppSpacingTokens.Medium,
                            bottom = AppSpacingTokens.Medium,
                        ),
                )
            }
            is OpusContentBlock.Code -> {
                AppContentCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = AppSpacingTokens.Medium),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentPadding = PaddingValues(AppSpacingTokens.Medium),
                ) {
                    AppText(
                        text = block.text,
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = FontFamily.Monospace,
                        color = AppContentColors.primaryText(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            is OpusContentBlock.Divider -> {
                DisableSelection {
                    val dividerPic = block.pic
                    if (dividerPic != null) {
                        val resolvedDividerPic = remember(dividerPic, opusPicDimensionsByUrl) {
                            opusPicDimensionsByUrl[dividerPic.url]?.let { known ->
                                if (dividerPic.width > 0 && dividerPic.height > 0) dividerPic
                                else dividerPic.copy(width = known.width, height = known.height)
                            } ?: dividerPic
                        }
                        val dividerAspectRatio = if (resolvedDividerPic.width > 0 && resolvedDividerPic.height > 0) {
                            resolvedDividerPic.width.toFloat() / resolvedDividerPic.height.toFloat()
                        } else {
                            16f / 9f
                        }
                        val dividerRequest = remember(context, resolvedDividerPic.url) {
                            coil3.request.ImageRequest.Builder(context)
                                .data(resolvedDividerPic.url)
                                .httpHeaders(DYNAMIC_BILIBILI_REFERER_HEADERS)
                                .build()
                        }
                        if (expandOpusDetailImages) {
                            PageAwareAsyncImage(
                                model = dividerRequest,
                                contentDescription = stringResource(R.string.w11_divider_cd),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        Modifier.aspectRatio(dividerAspectRatio)
                                    )
                                    .padding(vertical = AppSpacingTokens.Small),
                                contentScale = ContentScale.FillWidth,
                            )
                        }
                    } else {
                        AppHorizontalDivider(
                            modifier = Modifier.padding(vertical = AppSpacingTokens.Medium),
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                    }
                }
            }
            is OpusContentBlock.Image -> {
                DisableSelection {
                    val resolvedPic = remember(block.pic, opusPicDimensionsByUrl) {
                        opusPicDimensionsByUrl[block.pic.url]?.let { known ->
                            if (block.pic.width > 0 && block.pic.height > 0) block.pic
                            else block.pic.copy(width = known.width, height = known.height)
                        } ?: block.pic
                    }
                    val currentImageIndex = previewImages.indexOf(resolvedPic.url)
                    val aspectRatio = remember(resolvedPic.width, resolvedPic.height) {
                        if (resolvedPic.width > 0 && resolvedPic.height > 0) {
                            resolvedPic.width.toFloat() / resolvedPic.height.toFloat()
                        } else {
                            // Keep the node measurable while the API omits
                            // dimensions; the image can then load without
                            // collapsing and disappearing on recomposition.
                            4f / 3f
                        }
                    }
                    val imageRequest = remember(context, resolvedPic.url) {
                        val cacheKey = resolveImagePreviewPlaceholderCacheKey(resolvedPic.url) ?: resolvedPic.url
                        coil3.request.ImageRequest.Builder(context)
                            .data(cacheKey)
                            .memoryCacheKey(cacheKey)
                            .placeholderMemoryCacheKey(cacheKey)
                            .httpHeaders(DYNAMIC_BILIBILI_REFERER_HEADERS)
                            .crossfade(false)
                            .build()
                    }
                    if (expandOpusDetailImages) {
                        val expandedImageSourceRect = rememberImagePreviewSourceRect()
                        PageAwareAsyncImage(
                            dimInDarkTheme = true,
                            model = imageRequest,
                            contentDescription = opus.title.orEmpty(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (aspectRatio > 0f) {
                                        Modifier.aspectRatio(aspectRatio)
                                    } else {
                                        Modifier
                                    }
                                )
                                .clip(opusExpandedImageShape)
                                .imagePreviewSourceBounds(expandedImageSourceRect)
                                .imagePreviewGallerySourceBounds(
                                    target = opusExpandedSourceRects,
                                    pageIndex = currentImageIndex,
                                )
                                .alpha(if (isImagePreviewSourceHidden { expandedImageSourceRect.value }) 0f else 1f)
                                .appActionClickable(
                                    interactionSource = null,
                                    indication = null,
                                    enabled = currentImageIndex in previewImages.indices,
                                ) {
                                    val anchor = expandedImageSourceRect.value?.let {
                                        ImagePreviewSourceAnchor(
                                            rect = it,
                                            cornerRadiusDp = opusExpandedImageCornerRadiusDp,
                                            galleryRects = opusExpandedSourceRects.toMap(),
                                        )
                                    }
                                    prepareImagePreviewSourceTransition(anchor?.rect)
                                    onOpenImagePreview(currentImageIndex, anchor)
                                },
                            contentScale = ContentScale.FillWidth
                        )
                        Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))
                    }
                }
            }
            is OpusContentBlock.LinkCard -> {
                DisableSelection {
                    DynamicLinkCardSlot(
                        card = block.card,
                        dynamicId = item.id_str,
                        modifier = Modifier.padding(bottom = AppSpacingTokens.Medium),
                        onReserveClick = onReserveClick,
                        onVoteClick = onVoteClick,
                        onOpenCard = openLinkCardTarget,
                        onOpenUrl = { url -> openContentUrl(url) },
                    )
                }
            }
        }
    }

    if (emitTrailingThumbnailGrid && !expandOpusDetailImages && !thumbnailGridEmitted && thumbnailItems.isNotEmpty()) {
        thumbnailGridEmitted = true
        DisableSelection {
            DrawGridV2(
                items = thumbnailItems,
                gifImageLoader = gifImageLoader,
                maxDisplayImages = resolveDynamicOpusPreviewImageLimit(isDetail),
                onImagePreviewClick = onOpenImagePreview,
            )
        }
        Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))
    }
}

@Composable
private fun DynamicCardArticleImages(
    item: DynamicItem,
    content: DynamicContentModule?,
    author: DynamicAuthorModule?,
    visibleDynamicDesc: DynamicDesc?,
    gifImageLoader: ImageLoader,
    isDetail: Boolean,
    dynamicPreviewTextVisible: Boolean,
) {
    content?.major?.article?.let { article ->
        val articleCovers = remember(article.covers) { resolveArticleCoverUrls(article) }
        if (articleCovers.isNotEmpty()) {
            var selectedImageIndex by remember { mutableIntStateOf(-1) }
            var sourceAnchor by remember { mutableStateOf<ImagePreviewSourceAnchor?>(null) }
            val articlePreviewText = remember(author?.name, visibleDynamicDesc?.text, article.title, article.desc) {
                val body = visibleDynamicDesc?.text
                    .takeUnless { it.isNullOrBlank() }
                    ?: article.desc.ifBlank { article.title }
                ImagePreviewTextContent(
                    headline = author?.name.orEmpty(),
                    body = body
                )
            }
            val drawItems = remember(article.covers) { resolveArticleCoverDrawItems(article) }
            DrawGridV2(
                items = drawItems,
                gifImageLoader = gifImageLoader,
                maxDisplayImages = resolveDynamicOpusPreviewImageLimit(isDetail),
                onImagePreviewClick = { index, anchor ->
                    val action = resolveDynamicCardMediaAction(item, index)
                    if (action is DynamicCardMediaAction.PreviewImages) {
                        selectedImageIndex = action.initialIndex
                        sourceAnchor = anchor
                    }
                }
            )
            Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))

            if (selectedImageIndex >= 0) {
                ImagePreviewDialog(
                livePhotoVideos = buildMap {
                    content?.major?.opus?.pics.orEmpty().forEach { pic ->
                        normalizeLivePhotoVideoUrl(pic.live_url)?.let { liveUrl ->
                            put(pic.url, liveUrl)
                            put(normalizeImageUrl(pic.url), liveUrl)
                        }
                    }
                    content?.major?.draw?.items.orEmpty().forEach { pic ->
                        normalizeLivePhotoVideoUrl(pic.live_url)?.let { liveUrl ->
                            put(pic.src, liveUrl)
                            put(normalizeImageUrl(pic.src), liveUrl)
                        }
                    }
                },
                    images = articleCovers,
                    initialIndex = selectedImageIndex,
                    sourceRect = sourceAnchor?.rect,
                    sourceRects = sourceAnchor?.galleryRects.orEmpty(),
                    sourceKey = sourceAnchor?.sourceKey,
                    sourceCornerRadiusDp = sourceAnchor?.cornerRadiusDp
                        ?: resolveDrawGridCornerRadiusDp().toFloat(),
                    textContent = articlePreviewText,
                    defaultTextVisible = dynamicPreviewTextVisible,
                    onDismiss = { selectedImageIndex = -1 }
                )
            }
        }
    }
}

@Composable
private fun DynamicCardAttachedMedia(
    item: DynamicItem,
    content: DynamicContentModule?,
    author: DynamicAuthorModule?,
    navigation: DynamicCardNavigationActions,
    openDynamicDetail: ((String) -> Unit)?,
    openContentUrl: (String) -> Unit,
    hasVisibleBodyContent: Boolean = false,
    onWatchLaterClick: ((Long) -> Unit)? = null,
    onDownloadVideo: ((bvid: String, title: String) -> Unit)? = null,
) {
    val onArticleClick = navigation.onArticleClick
    val onBangumiClick = navigation.onBangumiClick
    val onCollectionClick = navigation.onCollectionClick
    val onCourseClick = navigation.onCourseClick
    val onLiveClick = navigation.onLiveClick
    val onMusicClick = navigation.onMusicClick
    val onUserClick = navigation.onUserClick
    val onVideoClick = navigation.onVideoClick

    //  [新增] 合集/剧集动态
    content?.major?.ugc_season?.let { season ->
        val seasonArchive = resolveUgcSeasonArchiveFallback(season)
        val playableBvid = resolveUgcSeasonPlayableBvid(season)
        if (seasonArchive != null) {
            val fallbackTitle = stringResource(R.string.w11_dynamic_video_fallback)
            val seasonMenuConfig = remember(
                season,
                seasonArchive,
                author,
                fallbackTitle,
                onWatchLaterClick,
                onDownloadVideo,
            ) {
                resolveDynamicUgcSeasonVideoMenuConfig(
                    season = season,
                    seasonArchive = seasonArchive,
                    author = author,
                    fallbackTitle = fallbackTitle,
                    onWatchLaterClick = onWatchLaterClick,
                    onDownloadVideo = onDownloadVideo,
                )
            }
            VideoCardLarge(
                archive = seasonArchive,
                sourceIdentity = playableBvid ?: seasonArchive.bvid,
                publishTs = author?.pub_ts ?: 0L,
                onClick = {
                    playableBvid?.let(onVideoClick)
                        ?: openDynamicDetail?.invoke(item.id_str)
                },
                isCollection = true,
                collectionTitle = season.title,
                sharedElementKey = com.android.purebilibili.core.ui.transition.videoPlayerSharedElementKey(
                    seasonArchive.bvid
                ),
                menuConfig = seasonMenuConfig,
            )
            Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))
        } else {
            AppText(
                 stringResource(R.string.w11_collection_prefix_fmt, season.title),
                 fontWeight = FontWeight.Bold,
                 color = AppContentColors.accent()
            )
             Spacer(modifier = Modifier.height(AppSpacingTokens.Small))
        }
    }

    //  直播推荐动态
    content?.major?.live_rcmd?.let { liveRcmd ->
        LiveCard(
            liveRcmd = liveRcmd,
            modifier = Modifier.fillMaxWidth(),
            onLiveClick = { roomId, title, uname ->
                dispatchDynamicCardPrimaryAction(
                    action = DynamicCardPrimaryAction.OpenLive(roomId, title, uname),
                    onVideoClick = onVideoClick,
                    onBangumiClick = onBangumiClick,
                    onArticleClick = onArticleClick,
                    onDynamicDetailClick = openDynamicDetail,
                    onUserClick = onUserClick,
                    onLiveClick = onLiveClick
                )
            }
        )
        Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))
    }

    content?.major?.live?.let { live ->
        LiveMajorCard(
            live = live,
            modifier = Modifier.fillMaxWidth(),
            onLiveClick = { roomId, title, uname ->
                dispatchDynamicCardPrimaryAction(
                    action = DynamicCardPrimaryAction.OpenLive(roomId, title, uname),
                    onVideoClick = onVideoClick,
                    onBangumiClick = onBangumiClick,
                    onArticleClick = onArticleClick,
                    onDynamicDetailClick = openDynamicDetail,
                    onUserClick = onUserClick,
                    onLiveClick = onLiveClick
                )
            }
        )
        Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))
    }

    content?.major?.subscription_new?.live_rcmd?.let { liveRcmd ->
        LiveCard(
            liveRcmd = liveRcmd,
            modifier = Modifier.fillMaxWidth(),
            onLiveClick = { roomId, title, uname ->
                dispatchDynamicCardPrimaryAction(
                    action = DynamicCardPrimaryAction.OpenLive(roomId, title, uname),
                    onVideoClick = onVideoClick,
                    onBangumiClick = onBangumiClick,
                    onArticleClick = onArticleClick,
                    onDynamicDetailClick = openDynamicDetail,
                    onUserClick = onUserClick,
                    onLiveClick = onLiveClick
                )
            }
        )
        Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))
    }

    content?.major?.music?.takeIf { it.title.isNotBlank() }?.let { music ->
        val musicId = music.id.removePrefix("au").removePrefix("AU").toLongOrNull()
        DynamicNativeLinkCard(
            title = music.title,
            subtitle = music.label,
            cover = music.cover,
            kindLabel = stringResource(R.string.w11_music),
            actionLabel = stringResource(R.string.w11_play),
            enabled = musicId != null || music.jump_url.isNotBlank(),
            onClick = {
                if (musicId != null && onMusicClick != null) {
                    onMusicClick(musicId)
                } else if (music.jump_url.isNotBlank()) {
                    openContentUrl(music.jump_url)
                }
            },
        )
        Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))
    }

    content?.major?.medialist?.takeIf { it.title.isNotBlank() }?.let { mediaList ->
        val mediaId = mediaList.id.toLongOrNull() ?: 0L
        val ownerMid = item.modules.module_author?.mid ?: 0L
        DynamicNativeLinkCard(
            transitionTarget = if (onCollectionClick != null) {
                resolveDynamicCollectionTarget(mediaId, ownerMid, mediaList.title, mediaList.jump_url)
            } else null,
            title = mediaList.title,
            subtitle = mediaList.sub_title.ifBlank { stringResource(R.string.w11_favorites_folder) },
            cover = mediaList.cover,
            kindLabel = mediaList.badge?.text.orEmpty().ifBlank { stringResource(R.string.w11_favorites_folder) },
            actionLabel = stringResource(R.string.w11_open),
            enabled = mediaList.id.toLongOrNull() != null || mediaList.jump_url.isNotBlank(),
            onClick = {
                onCollectionClick?.invoke(
                    mediaId,
                    ownerMid,
                    mediaList.title,
                    mediaList.jump_url,
                )
                    ?: openContentUrl(mediaList.jump_url)
            },
        )
        Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))
    }

    content?.major?.courses?.takeIf { it.title.isNotBlank() }?.let { course ->
        DynamicNativeLinkCard(
            title = course.title,
            subtitle = listOf(course.sub_title, course.desc)
                .filter(String::isNotBlank)
                .distinct()
                .joinToString(" · "),
            cover = course.cover,
            kindLabel = course.badge?.text.orEmpty().ifBlank { stringResource(R.string.w11_course) },
            actionLabel = stringResource(R.string.w11_open),
            enabled = course.jump_url.isNotBlank(),
            onClick = {
                onCourseClick?.invoke(course.jump_url, course.title)
                    ?: openContentUrl(course.jump_url)
            },
        )
        Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))
    }

    resolveDynamicMajorCard(
        // Music and subscription cards have dedicated native renderers above.
        major = content?.major?.takeUnless {
            it.music != null || it.subscription_new != null || it.medialist != null || it.courses != null
        },
        darkTheme = com.android.purebilibili.core.ui.isAppInDarkTheme(),
        isOnlyFans = item.basic?.is_only_fans == true,
        hasVisibleBodyContent = hasVisibleBodyContent,
    )?.let { majorCard ->
        DynamicNativeLinkCard(
            title = majorCard.title,
            subtitle = majorCard.subtitle,
            cover = majorCard.cover,
            kindLabel = majorCard.kindLabel,
            actionLabel = majorCard.actionLabel,
            enabled = majorCard.enabled && majorCard.jumpUrl.isNotBlank(),
            onClick = { openContentUrl(majorCard.jumpUrl) },
        )
        Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))
    }
}

@Composable
private fun DynamicCardActionBar(
    item: DynamicItem,
    stat: DynamicStatModule?,
    forwardCountDelta: Int,
    effectiveIsLiked: Boolean,
    interaction: DynamicCardInteractionActions,
) {
    val onCommentClick = interaction.onCommentClick
    val onLikeClick = interaction.onLikeClick
    val onLikeClickWithState = interaction.onLikeClickWithState
    val onRepostClick = interaction.onRepostClick

    //  [修复] 底部操作栏：转发、评论、点赞 - 始终显示
    val statModule = stat ?: DynamicStatModule()  // 使用默认值避免按钮消失
    val actionButtonWeight = resolveDynamicActionButtonSlotWeight()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = AppSpacingTokens.ExtraSmall),
        horizontalArrangement = Arrangement.spacedBy(resolveDynamicActionButtonSpacing())
    ) {
        // 转发按钮
        ActionButton(
            count = (statModule.forward.count + forwardCountDelta).coerceAtLeast(0),
            label = stringResource(R.string.w11_forward),
            enabled = !statModule.forward.forbidden,
            onClick = { onRepostClick(item.id_str) },
            modifier = Modifier.weight(actionButtonWeight)
        )

        // 评论按钮
        ActionButton(
            count = statModule.comment.count,
            label = stringResource(R.string.w11_comments),
            // forbidden 代表评论操作受限；仍允许进入详情查看已有评论。
            enabled = item.id_str.isNotBlank(),
            onClick = {
                DynamicRepository.rememberDynamicDetailSeed(item)
                onCommentClick(item.id_str)
            },
            modifier = Modifier.weight(actionButtonWeight)
        )

        // 点赞按钮
        ActionButton(
            count = statModule.like.count,
            label = stringResource(R.string.w11_like),
            isActive = effectiveIsLiked,
            onClick = {
                onLikeClickWithState?.invoke(item.id_str, effectiveIsLiked)
                    ?: onLikeClick(item.id_str)
            },
            modifier = Modifier.weight(actionButtonWeight)
        )
    }
}

private fun resolveOpusTextAlign(alignment: Int): TextAlign = when (alignment) {
    1 -> TextAlign.Center
    2 -> TextAlign.End
    else -> TextAlign.Start
}

/**
 * 信息流、图文详情与专栏正文共用的附加内容卡片入口。
 *
 * 这里只负责预约会话与点击分发，展示与版式交给 [DynamicLinkCard]。
 * 页面传入会话时由页面负责关闭，滚出视口不会丢失预约回写。
 */
@Composable
internal fun DynamicLinkCardSlot(
    card: OpusLinkCard,
    dynamicId: String,
    modifier: Modifier = Modifier,
    onReserveClick: ((DynamicReserveAction, (Result<DynamicReserveResult>) -> Unit) -> Unit)?,
    onVoteClick: (Long) -> Unit,
    onOpenCard: (OpusLinkCard) -> Unit,
    onOpenUrl: (String) -> Unit,
    onUnavailableClick: ((OpusLinkCard) -> Unit)? = null,
    reserveSession: DynamicReserveCardSession? = null,
) {
    val context = LocalContext.current
    val account by com.android.purebilibili.core.store.TokenManager.accountIdentity.collectAsStateWithLifecycle()
    val session = remember(card, dynamicId, account, reserveSession) { reserveSession ?: DynamicReserveCardSession(card) }
    val feedbackActive = remember(session) { java.util.concurrent.atomic.AtomicBoolean(true) }
    val visualWorkAllowed by androidx.compose.runtime.rememberUpdatedState(com.android.purebilibili.core.ui.LocalVisualWorkAllowed.current)
    androidx.compose.runtime.DisposableEffect(session, reserveSession) {
        onDispose {
            feedbackActive.set(false)
            if (reserveSession == null) session.close()
        }
    }
    val shownCard = session.shownCard
    val reserveUi = remember(shownCard, dynamicId, onReserveClick != null) {
        resolveDynamicReserveUi(shownCard, dynamicId)?.let { ui ->
            ui.copy(actionEnabled = ui.actionEnabled &&
                (ui.actionJumpUrl.isNotBlank() || (onReserveClick != null && dynamicId.isNotBlank())))
        }
    }
    val matchUi = remember(shownCard) { resolveDynamicMatchUi(shownCard) }
    val onReserveAction: (() -> Unit)? = when {
        reserveUi == null -> null
        reserveUi.actionJumpUrl.isNotBlank() -> ({ onOpenUrl(reserveUi.actionJumpUrl) })
        onReserveClick != null -> ({
            if (com.android.purebilibili.core.store.TokenManager.accountIdentity.value == account &&
                reserveUi.actionEnabled && session.begin()) {
                onReserveClick(reserveUi.action) { result ->
                    if (com.android.purebilibili.core.store.TokenManager.accountIdentity.value == account && session.complete(result)) {
                        if (feedbackActive.get() && visualWorkAllowed) {
                            result.onFailure { error ->
                                AppStatusPillBus.showOrToast(context, error.toUserFriendlyMessage(context.getString(R.string.w11_reserve_failed)))
                            }
                        }
                    }
                }
            }
        })
        else -> null
    }
    DynamicLinkCard(
        card = shownCard,
        modifier = modifier,
        reserveUi = reserveUi,
        matchUi = matchUi,
        reserveSubmitting = session.submitting,
        onReserveAction = onReserveAction,
        clickEnabled = shownCard.jumpUrl.isNotBlank() || resolveDynamicLinkCardVoteId(shownCard) != null ||
            reserveUi?.descriptionJumpUrl?.isNotBlank() == true ||
            (shownCard.type == "LINK_CARD_TYPE_ITEM_NULL" && onUnavailableClick != null),
        onClick = {
            val voteId = resolveDynamicLinkCardVoteId(shownCard)
            when {
                shownCard.type == "LINK_CARD_TYPE_ITEM_NULL" && onUnavailableClick != null -> onUnavailableClick(shownCard)
                voteId != null -> onVoteClick(voteId)
                shownCard.jumpUrl.isNotBlank() -> onOpenCard(shownCard)
                reserveUi?.descriptionJumpUrl?.isNotBlank() == true -> onOpenUrl(reserveUi.descriptionJumpUrl)
            }
        },
    )
}

@Composable
internal fun DynamicNativeLinkCard(
    title: String,
    subtitle: String,
    cover: String,
    kindLabel: String,
    actionLabel: String,
    enabled: Boolean,
    actionEnabled: Boolean = true,
    onActionClick: (() -> Unit)? = null,
    transitionTarget: BiliPaiNavKey? = null,
    onClick: () -> Unit,
) {
    val control = rememberSystemWindowNavigationControl(transitionTarget, AppShapes.container(ContainerLevel.Card), onClick)
    AppContentCard(
        modifier = Modifier
            .fillMaxWidth()
            .then(control.modifier)
            .appActionClickable(enabled = enabled, onClick = control.onClick),
        contentPadding = PaddingValues(horizontal = AppSpacingTokens.ExtraSmall)
    ) {
        AppListItem(
            overlineContent = {
                AppText(
                    text = kindLabel,
                    color = AppContentColors.accent()
                )
            },
            headlineContent = {
                AppText(
                    text = title,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.Medium
                )
            },
            supportingContent = subtitle.takeIf { it.isNotBlank() }?.let { supportingText ->
                {
                    AppText(
                        text = supportingText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = AppContentColors.secondaryText()
                    )
                }
            },
            leadingContent = if (cover.isNotBlank()) {
                {
                    PageAwareAsyncImage(
                        dimInDarkTheme = true,
                        model = cover,
                        contentDescription = null,
                        modifier = Modifier
                            .size(width = 88.dp, height = 56.dp)
                            .clip(AppShapes.container(ContainerLevel.Chip)),
                        contentScale = ContentScale.Crop
                    )
                }
            } else {
                null
            },
            trailingContent = actionLabel.takeIf(String::isNotBlank)?.let { label ->
                {
                    val actionCd = stringResource(R.string.w11_action_cd_fmt, label)
                    AppText(
                        text = label,
                        color = if (actionEnabled) AppContentColors.accent()
                        else AppContentColors.secondaryText(),
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .heightIn(min = AppChromeSizeTokens.MinimumTouchTarget)
                            .semantics { contentDescription = actionCd }
                            .then(
                                if (onActionClick != null) Modifier.appActionClickable(
                                    enabled = actionEnabled,
                                    onClick = onActionClick,
                                ) else Modifier
                            )
                            .wrapContentHeight(Alignment.CenterVertically),
                    )
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DynamicTopicLabelRow(
    topics: List<DynamicTopicChipItem>,
    onTopicClick: (Long) -> Unit,
    onTopicKeywordClick: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small),
        verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Micro),
    ) {
        topics.forEach { topic ->
            DynamicTopicLabel(
                topicName = topic.name,
                onClick = {
                    val kw = topic.name.trim().removePrefix("#").removeSuffix("#").trim()
                    val topicId = topic.topicId
                    if (topicId != null && topicId > 0L) {
                        onTopicClick(topicId)
                    } else if (onTopicKeywordClick != null && kw.isNotEmpty()) {
                        onTopicKeywordClick(kw)
                    } else if (kw.isNotEmpty()) {
                        val searchUrl = "bilibili://search?keyword=" + java.net.URLEncoder.encode(kw, java.nio.charset.StandardCharsets.UTF_8.name())
                        val inAppIntent = android.content.Intent(
                            android.content.Intent.ACTION_VIEW,
                            android.net.Uri.parse(searchUrl)
                        ).setPackage(context.packageName)
                            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(inAppIntent) }
                    }
                },
            )
        }
    }
}

@Composable
internal fun DynamicTopicLabel(
    topicName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // 话题入口按文字高度占位，命中范围也与可见框一致：clickable 会按
    // ViewConfiguration.minimumTouchTargetSize 把低于 48dp 的布局向外扩命中，
    // 这里显式清零，避免又撑出一条点得到、看不到的空白。
    val baseViewConfiguration = LocalViewConfiguration.current
    val contentSizedViewConfiguration = remember(baseViewConfiguration) {
        object : ViewConfiguration by baseViewConfiguration {
            override val minimumTouchTargetSize: DpSize = DpSize.Zero
        }
    }
    CompositionLocalProvider(LocalViewConfiguration provides contentSizedViewConfiguration) {
        Row(
            modifier = modifier
                .clip(AppShapes.container(ContainerLevel.Chip))
                .appActionClickable(onClick = onClick),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppText(
                text = "#",
                color = AppContentColors.accent(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.alignByBaseline(),
            )
            Spacer(modifier = Modifier.width(AppSpacingTokens.ExtraSmall))
            AppText(
                text = topicName,
                color = AppContentColors.accent(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.alignByBaseline(),
            )
        }
    }
}

private fun openDynamicUrl(
    uriHandler: androidx.compose.ui.platform.UriHandler,
    rawUrl: String,
) {
    if (rawUrl.isBlank()) return
    val target = when {
        rawUrl.startsWith("//") -> "https:$rawUrl"
        else -> rawUrl
    }
    runCatching { uriHandler.openUri(target) }
}

/**
 *  富文本内容（支持表情、@提及、话题高亮）
 *  解析 API 返回的 rich_text_nodes 来正确渲染表情图片；
 *  若节点仅为纯文本短码，则用表情面板缓存补全图片。
 *
 *  @param onBlankTap 点击非 @/链接区域时回调（转发原文点击跳原动态）
 *  @param onTextTap 整段预览点击，覆盖原生 @/链接与普通文字；不影响长按选择。
 */
@Composable
fun RichTextContent(
    desc: DynamicDesc,
    onUserClick: (Long) -> Unit,
    onTopicClick: (Long) -> Unit = {},
    onTopicKeywordClick: ((String) -> Unit)? = null,
    onVoteClick: (Long) -> Unit = {},
    onBlankTap: (() -> Unit)? = null,
    onVideoClick: ((String) -> Unit)? = null,
    onDynamicDetailClick: ((String) -> Unit)? = null,
    onBangumiClick: ((Long, Long) -> Unit)? = null,
    onArticleClick: ((Long, String) -> Unit)? = null,
    onLiveClick: ((Long, String, String) -> Unit)? = null,
    onMusicClick: ((Long) -> Unit)? = null,
    onLinkClick: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = MaterialTheme.typography.bodyMedium.fontSize,
    fontWeight: FontWeight? = null,
    lineHeight: TextUnit = MaterialTheme.typography.bodyLarge.lineHeight,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    extraEmoteUrlMap: Map<String, String> = emptyMap(),
    collapseWebLinks: Boolean = false,
    showWebLinkPreviews: Boolean = false,
    enableInlineSelection: Boolean = true,
    wrapInSelectionContainer: Boolean = true,
    onTextTap: (() -> Unit)? = null,
    onTextLayout: (androidx.compose.ui.text.TextLayoutResult) -> Unit = {},
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val emoteCatalogSessionKey = DynamicEmoteCatalog.currentSessionKey()
    var catalogEmoteMap by remember(emoteCatalogSessionKey) { mutableStateOf(DynamicEmoteCatalog.snapshot()) }
    if (!DynamicEmoteCatalog.isFullyLoadedFor(emoteCatalogSessionKey)) {
        LaunchedEffect(emoteCatalogSessionKey) {
            catalogEmoteMap = DynamicEmoteCatalog.ensureLoaded()
        }
    }
    val primaryColor = AppContentColors.accent()
    val textColor = AppContentColors.primaryText()
    // 原生链接分发：BasicText 在 Text 内部处理 LinkAnnotation 点击，不再依赖
    // 外层 pointerInput 查表，与划选/卡片长按不再竞争。通过 rememberUpdatedState
    // 持有最新回调并保持 LinkInteractionListener 实例稳定，避免每次重组重建富文本与文本重排。
    val latestLinkHandler by rememberUpdatedState<(String) -> Unit> { payload ->
        val tap = onTextTap
        if (tap != null) {
            tap()
        } else {
            dispatchDynamicRichTextLinkPayload(
                payload = payload,
                context = context,
                uriHandler = uriHandler,
                scope = com.android.purebilibili.core.coroutines.AppScope.mainScope,
                onUserClick = onUserClick,
                onVoteClick = onVoteClick,
                onTopicClick = onTopicClick,
                onTopicKeywordClick = onTopicKeywordClick,
                onVideoClick = onVideoClick,
                onDynamicDetailClick = onDynamicDetailClick,
                onBangumiClick = onBangumiClick,
                onArticleClick = onArticleClick,
                onLiveClick = onLiveClick,
                onMusicClick = onMusicClick,
                onLinkClick = onLinkClick,
            )
        }
    }
    val linkListener = remember {
        LinkInteractionListener { link ->
            latestLinkHandler((link as LinkAnnotation.Clickable).tag)
        }
    }
    val richText = remember(desc, primaryColor, textColor, catalogEmoteMap, extraEmoteUrlMap, collapseWebLinks, linkListener) {
        val mergedEmoteMap = if (extraEmoteUrlMap.isEmpty()) {
            catalogEmoteMap
        } else {
            buildMap(catalogEmoteMap.size + extraEmoteUrlMap.size) {
                putAll(catalogEmoteMap)
                putAll(extraEmoteUrlMap)
            }
        }
        buildDynamicRichText(
            desc = desc,
            primaryColor = primaryColor,
            textColor = textColor,
            extraEmoteUrlMap = mergedEmoteMap,
            linkListener = linkListener,
            collapseWebLinks = collapseWebLinks,
        )
    }
    val annotatedText = richText.annotatedString

    // 仅对实际用到的表情 id 建 InlineContent，并提前缓存 ImageRequest，避免每次重组重建请求
    val inlineContent = remember(context, richText.emojiUrlById) {
        richText.emojiUrlById.mapValues { (_, iconUrl) ->
            val emoteRequest = coil3.request.ImageRequest.Builder(context)
                .data(iconUrl)
                .size(128, 128)
                .crossfade(false)
                .build()
            InlineTextContent(
                Placeholder(
                    width = 1.4.em,
                    height = 1.4.em,
                    placeholderVerticalAlign = PlaceholderVerticalAlign.Center
                )
            ) {
                PageAwareAsyncImage(
                    model = emoteRequest,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
    val copyText = remember(desc.rich_text_nodes, desc.text) {
        val richNodeText = resolveDynamicRichTextNodeDisplayText(desc.rich_text_nodes)
        desc.text.ifBlank { richNodeText }.trim()
    }
    var showTextSelectionSheet by remember(copyText) { mutableStateOf(false) }
    val haptic = com.android.purebilibili.core.ui.rememberAppHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.LONG_PRESS)

    // 保留 BasicText 原生链接点击；启用原地划选时放行长按给 AppSelectionContainer，
    // 未启用原地划选的紧凑预览条沿用长按弹窗选择；轻触空白才走转发/预览回调。
    val textTap = onTextTap ?: onBlankTap
    val hasTextTap = textTap != null
    val blankTapWithFeedback = appActionWithFeedback { textTap?.invoke() }
    val latestBlankTapWithFeedback by rememberUpdatedState(blankTapWithFeedback)
    val textGestureModifier = if (enableInlineSelection) {
        if (hasTextTap) {
            Modifier.pointerInput(annotatedText, hasTextTap) {
                detectTapWithSelectionFriendly(
                    onLongPress = null,
                    onTap = { _: Offset -> latestBlankTapWithFeedback() },
                )
            }
        } else {
            Modifier
        }
    } else {
        Modifier.pointerInput(annotatedText, hasTextTap, copyText) {
            detectTapWithSelectionFriendly(
                onLongPress = {
                    if (copyText.isNotBlank()) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        showTextSelectionSheet = true
                    }
                },
                onTap = if (hasTextTap) { { _: Offset -> latestBlankTapWithFeedback() } } else null,
            )
        }
    }
    val textContent: @Composable () -> Unit = {
        PublicWebLinkText(
            text = annotatedText,
            enabled = showWebLinkPreviews,
            resolveUrl = { (resolveDynamicRichTextLinkAction(it.tag) as? DynamicRichTextLinkAction.Url)?.url },
        ) { previewModifier, onPreviewTextLayout ->
            AppText(
                text = annotatedText,
                inlineContent = inlineContent,
                fontSize = fontSize,
                fontWeight = fontWeight,
                lineHeight = lineHeight,
                maxLines = maxLines,
                overflow = overflow,
                onTextLayout = {
                    onTextLayout(it)
                    onPreviewTextLayout(it)
                },
                color = textColor,
                modifier = modifier.then(textGestureModifier).then(previewModifier)
            )
        }
    }
    if (enableInlineSelection && wrapInSelectionContainer) {
        AppSelectionContainer(
            sheetText = copyText,
            sheetTitle = stringResource(R.string.w11_select_dynamic_content),
            content = textContent,
        )
    } else {
        textContent()
    }

    if (!enableInlineSelection && showTextSelectionSheet) {
        TextSelectionBottomSheet(
            text = copyText,
            title = stringResource(R.string.w11_select_dynamic_content),
            onDismiss = { showTextSelectionSheet = false }
        )
    }
}

/**
 * 原生链接点击的集中分发：payload 由 [resolveDynamicRichTextLinkAction] 解析，
 * 链接载荷复用旧的 BilibiliNavigationTargetParser 路由（in-app 优先，外部兜底）。
 */
private fun dispatchDynamicRichTextLinkPayload(
    payload: String,
    context: android.content.Context,
    uriHandler: androidx.compose.ui.platform.UriHandler,
    scope: kotlinx.coroutines.CoroutineScope,
    onUserClick: ((Long) -> Unit)?,
    onVoteClick: ((Long) -> Unit)?,
    onTopicClick: ((Long) -> Unit)?,
    onTopicKeywordClick: ((String) -> Unit)?,
    onVideoClick: ((String) -> Unit)?,
    onDynamicDetailClick: ((String) -> Unit)?,
    onBangumiClick: ((Long, Long) -> Unit)?,
    onArticleClick: ((Long, String) -> Unit)?,
    onLiveClick: ((Long, String, String) -> Unit)?,
    onMusicClick: ((Long) -> Unit)?,
    onLinkClick: ((String) -> Unit)?,
) {
    when (val action = resolveDynamicRichTextLinkAction(payload)) {
        is DynamicRichTextLinkAction.User ->
            onUserClick?.invoke(action.mid)
        is DynamicRichTextLinkAction.UserName -> scope.launch {
            // Missing AT IDs cannot be inferred from the display text. Resolve an exact
            // account match on tap; ambiguous or unavailable results open user search.
            val matches = SearchRepository.searchUp(action.name).getOrNull()
                ?.first.orEmpty()
                .filter { it.uname == action.name && it.mid > 0L }
                .distinctBy { it.mid }
            val mid = matches.singleOrNull()?.mid
            if (mid != null && onUserClick != null) {
                onUserClick(mid)
            } else {
                val searchUrl = "bilibili://search?keyword=" +
                    java.net.URLEncoder.encode(action.name, java.nio.charset.StandardCharsets.UTF_8.name())
                if (onTopicKeywordClick != null) {
                    onTopicKeywordClick(action.name)
                } else if (onLinkClick != null) {
                    onLinkClick(searchUrl)
                } else {
                    val inAppIntent = android.content.Intent(
                        android.content.Intent.ACTION_VIEW,
                        android.net.Uri.parse(searchUrl)
                    ).setPackage(context.packageName)
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    val launched = runCatching { context.startActivity(inAppIntent) }.isSuccess
                    if (!launched) {
                        openDynamicRichTextLinkExternally(context, searchUrl, uriHandler)
                    }
                }
            }
        }
        is DynamicRichTextLinkAction.Vote ->
            onVoteClick?.invoke(action.voteId)
        is DynamicRichTextLinkAction.TopicId ->
            onTopicClick?.invoke(action.topicId)
        is DynamicRichTextLinkAction.TopicKeyword -> {
            val keyword = action.keyword
            if (onTopicKeywordClick != null) {
                onTopicKeywordClick(keyword)
            } else {
                val searchUrl = "bilibili://search?keyword=" +
                    java.net.URLEncoder.encode(keyword, java.nio.charset.StandardCharsets.UTF_8.name())
                if (onLinkClick != null) {
                    onLinkClick(searchUrl)
                } else {
                    val inAppIntent = android.content.Intent(
                        android.content.Intent.ACTION_VIEW,
                        android.net.Uri.parse(searchUrl)
                    ).setPackage(context.packageName)
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    val launched = runCatching { context.startActivity(inAppIntent) }.isSuccess
                    if (!launched) {
                        openDynamicRichTextLinkExternally(context, searchUrl, uriHandler)
                    }
                }
            }
        }
        is DynamicRichTextLinkAction.Url -> {
            val rawUrl = action.url
            scope.launch {
                val target = BilibiliNavigationTargetParser.parse(rawUrl)
                    ?: if (rawUrl.contains("b23.tv", ignoreCase = true)) {
                        BilibiliNavigationTargetParser.resolve(rawUrl)
                    } else null
                if (target != null) {
                    val handled = if (target.hasCommentLocation ||
                        (target is BilibiliNavigationTarget.Video && target.hasPlaybackLocation)
                    ) false else when (target) {
                        is BilibiliNavigationTarget.Dynamic -> {
                            if (onDynamicDetailClick != null) {
                                onDynamicDetailClick(target.dynamicId)
                                true
                            } else false
                        }
                        is BilibiliNavigationTarget.Video -> {
                            if (onVideoClick != null) {
                                onVideoClick(target.videoId)
                                true
                            } else false
                        }
                        is BilibiliNavigationTarget.Space -> {
                            if (target.mid > 0L) {
                                onUserClick?.invoke(target.mid)
                                true
                            } else false
                        }
                        is BilibiliNavigationTarget.BangumiSeason -> {
                            if (onBangumiClick != null) {
                                onBangumiClick(target.seasonId, target.mediaId)
                                true
                            } else false
                        }
                        is BilibiliNavigationTarget.BangumiEpisode -> {
                            if (onBangumiClick != null) {
                                onBangumiClick(0L, target.epId)
                                true
                            } else false
                        }
                        is BilibiliNavigationTarget.Article -> {
                            if (onArticleClick != null) {
                                onArticleClick(target.articleId, "")
                                true
                            } else false
                        }
                        // 文集交给宿主链接分发，保留文集身份进入对应页面。
                        is BilibiliNavigationTarget.ArticleCollection -> false
                        is BilibiliNavigationTarget.Topic,
                        is BilibiliNavigationTarget.FavoriteFolder -> false
                        is BilibiliNavigationTarget.PopularFeed -> false
                        is BilibiliNavigationTarget.CommentDetail -> false
                        is BilibiliNavigationTarget.Live -> {
                            if (onLiveClick != null) {
                                onLiveClick(target.roomId, "", "")
                                true
                            } else false
                        }
                        is BilibiliNavigationTarget.Music -> {
                            val auSid = target.musicId.removePrefix("au").removePrefix("AU").toLongOrNull()
                            if (auSid != null && onMusicClick != null) {
                                onMusicClick(auSid)
                                true
                            } else false
                        }
                        // 富文本里的赛事链接没有原生详情回调，统一落到末尾的 onLinkClick 兜底。
                        is BilibiliNavigationTarget.Match -> false
                        is BilibiliNavigationTarget.Search -> {
                            if (onTopicKeywordClick != null) {
                                onTopicKeywordClick(target.keyword)
                                true
                            } else {
                                val searchUrl = "bilibili://search?keyword=" +
                                    java.net.URLEncoder.encode(target.keyword, java.nio.charset.StandardCharsets.UTF_8.name())
                                val inAppIntent = android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse(searchUrl)
                                ).setPackage(context.packageName)
                                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                runCatching { context.startActivity(inAppIntent) }.isSuccess
                            }
                        }
                    }
                    if (handled) return@launch
                }

                if (onLinkClick != null) {
                    onLinkClick(rawUrl)
                } else {
                    when (resolveDynamicRichTextOpenMode(rawUrl)) {
                        DynamicRichTextOpenMode.IN_APP -> {
                            val inAppIntent = android.content.Intent(
                                android.content.Intent.ACTION_VIEW,
                                android.net.Uri.parse(rawUrl)
                            ).setPackage(context.packageName)
                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            val launchedInApp = runCatching {
                                context.startActivity(inAppIntent)
                            }.isSuccess
                            if (!launchedInApp) {
                                openDynamicRichTextLinkExternally(
                                    context,
                                    rawUrl,
                                    uriHandler
                                )
                            }
                        }
                        DynamicRichTextOpenMode.EXTERNAL -> {
                            openDynamicRichTextLinkExternally(
                                context,
                                rawUrl,
                                uriHandler
                            )
                        }
                        null -> Unit
                    }
                }
            }
        }
        null -> Unit
    }
}

private fun openDynamicRichTextLinkExternally(
    context: android.content.Context,
    url: String,
    uriHandler: androidx.compose.ui.platform.UriHandler
) {
    val externalIntent = android.content.Intent(
        android.content.Intent.ACTION_VIEW,
        android.net.Uri.parse(url)
    ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)

    val packageManager = context.packageManager
    val externalPackage = packageManager.queryIntentActivities(
        externalIntent,
        android.content.pm.PackageManager.MATCH_DEFAULT_ONLY
    ).firstOrNull { it.activityInfo?.packageName != context.packageName }
        ?.activityInfo
        ?.packageName

    val launchedExternally = if (!externalPackage.isNullOrBlank()) {
        runCatching {
            context.startActivity(externalIntent.setPackage(externalPackage))
        }.isSuccess
    } else {
        false
    }

    if (!launchedExternally) {
        runCatching { uriHandler.openUri(url) }
    }
}

@Composable
private fun DynamicAuthorFace(
    faceUrl: String,
    officialType: Int?,
    vipStatus: Int?,
    faceSize: Dp,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val faceSizePx = with(LocalDensity.current) { faceSize.roundToPx().coerceIn(64, 256) }
    val faceRequest = remember(context, faceUrl, faceSizePx) {
        val normalizedFace = if (faceUrl.startsWith("http://")) faceUrl.replace("http://", "https://") else faceUrl
        coil3.request.ImageRequest.Builder(context)
            .data(normalizedFace)
            .size(faceSizePx)
            .crossfade(false)
            .build()
    }
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Box(modifier = Modifier.size(faceSize)) {
            PageAwareAsyncImage(
                model = faceRequest,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape),
                contentScale = ContentScale.Crop,
            )
            UserAvatarCornerMarkBadge(
                mark = resolveUserAvatarCornerMark(
                    officialType = officialType,
                    vipStatus = vipStatus,
                ),
                modifier = Modifier.align(Alignment.BottomEnd),
                badgeSize = 14.dp,
            )
        }
    }
}

/**
 *  紧凑列表卡片 - 单行显示
 */
@Composable
fun DynamicCardCompact(
    item: DynamicItem,
    onVideoClick: (String) -> Unit,
    onUserClick: (Long) -> Unit
) {
    val author = item.modules.module_author
    val content = item.modules.module_dynamic
    val stat = item.modules.module_stat

    // 获取内容预览文本
    val previewText = content?.desc?.text?.take(50)
        ?: content?.major?.archive?.title
        ?: stringResource(R.string.w11_dynamic_word)

    val authorClickMid = remember(item) { resolveDynamicAuthorClickMid(item) }

    val authorControl = authorClickMid?.let { mid ->
        rememberSystemWindowNavigationControl(BiliPaiNavKey.Space(mid), AppShapes.container(ContainerLevel.Card)) {
            onUserClick(mid)
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .appActionClickable {
                // 如果有视频则跳转视频
                content?.major?.archive
                    ?.let(::resolveArchivePlayableBvid)
                    ?.let(onVideoClick)
                    ?: authorControl?.onClick?.invoke()
            }
            .padding(horizontal = AppSpacingTokens.Large, vertical = AppSpacingTokens.Medium),  //  优化间距
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f).then(authorControl?.modifier ?: Modifier),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 头像
            if (author != null) {
                val forwardedProfileCd = stringResource(R.string.w11_view_profile_cd_fmt, author.name)
                DynamicAuthorFace(
                    faceUrl = author.face,
                    officialType = author.official_verify?.type,
                    vipStatus = author.vip?.status,
                    faceSize = AppSpacingTokens.DoubleExtraLarge + AppSpacingTokens.Medium,
                    modifier = Modifier
                        .size(AppChromeSizeTokens.MinimumTouchTarget)
                        .semantics { contentDescription = forwardedProfileCd }
                        .appActionClickable(enabled = authorClickMid != null) {
                            authorControl?.onClick?.invoke()
                        },
                )

                Spacer(modifier = Modifier.width(AppSpacingTokens.Medium))
            }

            // 内容区
            Column(modifier = Modifier.weight(1f)) {
                // 用户名 + 时间
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppText(
                        author?.name ?: "",
                        fontWeight = FontWeight.Medium,
                        fontSize = MaterialTheme.typography.labelMedium.fontSize,
                        color = AppContentColors.primaryText(),
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.width(AppSpacingTokens.Small))
                    val lfmtCompactCtx = androidx.compose.ui.platform.LocalContext.current
                    AppText(
                        author?.let {
                            resolveDynamicAuthorTimeText(
                                pubTime = it.pub_time,
                                pubTs = it.pub_ts
                            ) { ts, now -> com.android.purebilibili.core.util.LocalizedFormatUtils.formatPublishTime(lfmtCompactCtx, ts, now) }
                        }.orEmpty(),
                        fontSize = MaterialTheme.typography.labelSmall.fontSize,
                        color = AppContentColors.secondaryText().copy(0.5f)
                    )
                }

                Spacer(modifier = Modifier.height(AppSpacingTokens.ExtraSmall))

                // 内容预览
                AppText(
                    previewText,
                    fontSize = MaterialTheme.typography.labelMedium.fontSize,
                    color = AppContentColors.secondaryText(),
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
        }

        // 封面缩略图（如果有视频）
        content?.major?.archive?.let { archive ->
            val coverContext = LocalContext.current
            val coverWidth = AppSpacingTokens.TripleExtraLarge + AppSpacingTokens.DoubleExtraLarge
            val coverHeight = AppSpacingTokens.TripleExtraLarge + AppSpacingTokens.Micro
            val density = LocalDensity.current
            val coverWidthPx = remember(density, coverWidth) { with(density) { coverWidth.roundToPx().coerceIn(96, 480) } }
            val coverHeightPx = remember(density, coverHeight) { with(density) { coverHeight.roundToPx().coerceIn(64, 320) } }
            val compactCoverRequest = remember(coverContext, archive.cover, coverWidthPx, coverHeightPx) {
                coil3.request.ImageRequest.Builder(coverContext)
                    .data(archive.cover.let { if (it.startsWith("http://")) it.replace("http://", "https://") else it })
                    .size(coverWidthPx, coverHeightPx)
                    .crossfade(false)
                    .build()
            }
            Spacer(modifier = Modifier.width(AppSpacingTokens.Medium))
            PageAwareAsyncImage(
                dimInDarkTheme = true,
                model = compactCoverRequest,
                contentDescription = null,
                modifier = Modifier
                    .size(width = coverWidth, height = coverHeight)
                    .clip(AppShapes.container(ContainerLevel.Chip)),
                contentScale = ContentScale.Crop
            )
        }
    }
}

internal val DYNAMIC_BILIBILI_REFERER_HEADERS: NetworkHeaders =
    NetworkHeaders.Builder().set("Referer", "https://www.bilibili.com/").build()

private data class DynamicBody(
    val blocks: List<OpusContentBlock>,
    val pictures: List<OpusPic>,
    val description: DynamicDesc?,
    val full: Boolean,
)

@Composable
private fun rememberDynamicBody(content: DynamicContentModule?, isDetail: Boolean): DynamicBody {
    val opus = content?.major?.opus
    val fullOpusContentBlocks = remember(opus, isDetail) {
        opus?.let { currentOpus ->
            resolveDynamicOpusPresentationBlocks(opus = currentOpus, isDetail = isDetail)
        }.orEmpty()
    }
    val renderableOpusPics = remember(opus, fullOpusContentBlocks) {
        opus?.let { currentOpus ->
            resolveDynamicOpusPreviewPics(currentOpus, fullOpusContentBlocks)
        }.orEmpty()
    }
    val contentHasImages = remember(content?.major?.draw?.items, renderableOpusPics) {
        content?.major?.draw?.items?.let(::resolveRenderableDrawItems)?.isNotEmpty() == true ||
            renderableOpusPics.isNotEmpty()
    }
    val visibleDynamicDesc = remember(content?.desc, contentHasImages) {
        content?.desc?.let { desc ->
            resolveDynamicDescForImages(desc, hasImages = contentHasImages)
        }
    }
    // A detail response can provide rich text blocks without embedding the
    // documented `opus.pics` entries in those blocks. In that case use the
    // image-grid path below so pictures are not hidden after the network
    // response replaces the cached feed item.
    val hasFullOpusDetailContent = remember(opus, fullOpusContentBlocks) {
        opus?.let {
            shouldRenderDynamicOpusBlocksAsFullBody(
                opus = it,
                presentationBlocks = fullOpusContentBlocks,
            )
        } == true
    }
    return remember(fullOpusContentBlocks, renderableOpusPics, visibleDynamicDesc, hasFullOpusDetailContent) {
        DynamicBody(fullOpusContentBlocks, renderableOpusPics, visibleDynamicDesc, hasFullOpusDetailContent)
    }
}
