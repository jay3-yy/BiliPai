package com.android.purebilibili.feature.audio.bgm

import com.android.purebilibili.feature.comment.rememberCommentLikeAction
import com.android.purebilibili.app.StatusBarScrollableContent

import com.android.purebilibili.core.ui.components.rememberContentImageDimFilter
import com.android.purebilibili.core.ui.AppSurfaceTokens

import com.android.purebilibili.core.ui.AppContentColors

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.MediaStore
import androidx.compose.foundation.layout.*
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import com.android.purebilibili.core.ui.components.AppLazyVerticalGrid as LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.android.purebilibili.core.ui.common.AppSelectionContainer as SelectionContainer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel as composeViewModel
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage as AsyncImage
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.ui.*
import com.android.purebilibili.core.ui.components.*
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.data.model.response.*
import com.android.purebilibili.feature.home.components.cards.ElegantVideoCard
import com.android.purebilibili.feature.dynamic.components.ImagePreviewDialog
import com.android.purebilibili.feature.video.ui.components.*
import com.android.purebilibili.feature.video.viewmodel.*
import kotlinx.coroutines.flow.distinctUntilChanged
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.ui.AppStatusPillBus

@Composable
internal fun BgmDetailScreen(
    musicId: String,
    aid: Long,
    cid: Long,
    showVideos: Boolean,
    onBack: () -> Unit,
    onVideosClick: () -> Unit,
    onVideoClick: (String, Long, String) -> Unit,
    onUserClick: (Long) -> Unit,
    onCommentClick: (Long, Long, Long, Int) -> Unit,
    onLinkClick: (String) -> Unit,
    onLogin: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BgmDetailViewModel = composeViewModel(),
    commentViewModel: VideoCommentViewModel = composeViewModel(key = "bgm-comments-$musicId"),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val comments by commentViewModel.commentState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val bulletinController = LocalAppBulletinController.current
    var composer by rememberSaveable(musicId) { mutableStateOf(false) }
    var emotePackages by remember { mutableStateOf<List<EmotePackage>>(emptyList()) }
    LaunchedEffect(composer) {
        if (composer && emotePackages.isEmpty()) emotePackages = com.android.purebilibili.data.repository.CommentRepository.getEmotePackages().getOrDefault(emptyList())
    }
    LaunchedEffect(musicId, aid, cid, showVideos) { viewModel.initialize(musicId, aid, cid, showVideos) }
    val info = state.detail?.musicComment
    LaunchedEffect(info?.oid, info?.pageType, showVideos, state.loading, state.revision) {
        if (!state.loading && !showVideos && info != null && info.oid > 0 && state.detail?.flowAttr?.noComment != true) {
            commentViewModel.init(aid = info.oid, commentType = resolveBgmCommentType(info), expectedReplyCount = info.nums)
        }
    }
    LaunchedEffect(viewModel, context, bulletinController) {
        viewModel.messages.collect { bulletinController.showOrToast(context, it) }
    }
    LaunchedEffect(commentViewModel, context) {
        commentViewModel.sendErrorEvents.collect { message ->
            AppStatusPillBus.showOrToast(context, message, longDuration = true)
        }
    }
    LaunchedEffect(comments.composerDrafts.sessionId, comments.composerDrafts.completedSessionId) {
        if (comments.composerDrafts.completedSessionId == comments.composerDrafts.sessionId) {
            composer = false
        }
    }
    fun compose(reply: ReplyItem? = null) {
        if (TokenManager.sessDataCache.isNullOrBlank()) { onLogin(); return }
        if (!comments.canInputComment) { AppStatusPillBus.showOrToast(context, context.getString(R.string.w13_aud_comment_disabled)); return }
        if (reply == null) commentViewModel.cancelReply() else commentViewModel.replyTo(reply)
        commentViewModel.beginCommentDraft()
        composer = true
    }
    CommentFraudFeedbackHost(
        commentViewModel = commentViewModel,
        onDeleteShadowBanned = commentViewModel::deleteCommentForFraudResult,
    )
    CompositionLocalProvider(
        com.android.purebilibili.feature.share.LocalReplyShareContext provides
            com.android.purebilibili.feature.share.bgmReplyShareContext(
                musicId = musicId,
                title = state.detail?.musicTitle.orEmpty(),
                cover = state.detail?.mvCover.orEmpty(),
            ),
    ) {
        BgmDetailContent(
            state = state, comments = comments, showVideos = showVideos,
            onBack = onBack, onRetry = {
                if (!state.updatingWish) { commentViewModel.clearForVideoChange(); viewModel.refresh() }
            }, onVideosClick = onVideosClick,
            onVideoClick = onVideoClick, onUserClick = onUserClick, onWish = viewModel::toggleWish,
            onShare = {
                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, "${state.detail?.musicTitle.orEmpty()} https://music.bilibili.com/h5/music-detail?music_id=${android.net.Uri.encode(musicId)}")
                }, context.getString(R.string.w13_aud_share_music)))
            },
            onCompose = { compose() }, onReply = { compose(it) },
            onSort = commentViewModel::setSortMode, onLoadMore = commentViewModel::loadComments,
            onCommentClick = { root, target -> info?.let { onCommentClick(it.oid, root, target, resolveBgmCommentType(it)) } },
            onCommentLike = rememberCommentLikeAction(commentViewModel::likeComment), onCommentHate = commentViewModel::hateComment,
            onCommentDelete = commentViewModel::deleteComment,
            menuCallbacks = commentViewModel.replyMenuCallbacks(),
            onLinkClick = onLinkClick, modifier = modifier,
        )
    }
    val composerSessionId = comments.composerDrafts.sessionId
    val composerReplyRpid = comments.replyTarget?.rpid
    val composerDraft = comments.composerDrafts.drafts[commentComposerDraftKey(composerReplyRpid)]
    val composerKey = remember(info?.oid, info?.pageType, composerReplyRpid, composerSessionId) {
        "bgm:${info?.oid}:${info?.let(::resolveBgmCommentType)}:$composerReplyRpid:$composerSessionId"
    }
    CommentInputDialog(
        visible = composer,
        draftKey = composerKey,
        onDismiss = {
            if (commentViewModel.commentState.value.composerDrafts.sessionId == composerSessionId) {
                composer = false
                commentViewModel.cancelReply()
            }
        },
        onSend = { text, images, sync ->
            val latest = commentViewModel.commentState.value
            if (composer && latest.composerDrafts.sessionId == composerSessionId &&
                latest.composerDrafts.completedSessionId != composerSessionId &&
                latest.replyTarget?.rpid == composerReplyRpid && !latest.isSending
            ) {
                commentViewModel.updateCommentDraft(composerSessionId, composerReplyRpid, text, images, sync)
                commentViewModel.sendComment(text, images, sync)
            }
        },
        isSending = comments.isSending, replyToName = comments.replyTarget?.member?.uname,
        inputHint = if (comments.replyTarget == null) comments.rootInputHint else comments.childInputHint,
        canInputComment = comments.canInputComment, emotePackages = emotePackages,
        initialText = composerDraft?.text.orEmpty(),
        initialImageUris = composerDraft?.imageUris.orEmpty(),
        initialSyncToDynamic = composerDraft?.syncToDynamic ?: false,
        onDraftChange = { text, images, sync ->
            commentViewModel.updateCommentDraft(composerSessionId, composerReplyRpid, text, images, sync)
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BgmDetailContent(
    state: BgmDetailUiState,
    comments: CommentUiState,
    showVideos: Boolean,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onVideosClick: () -> Unit,
    onVideoClick: (String, Long, String) -> Unit,
    onUserClick: (Long) -> Unit,
    onWish: () -> Unit,
    onShare: () -> Unit,
    onCompose: () -> Unit,
    onReply: (ReplyItem) -> Unit,
    onSort: (CommentSortMode) -> Unit,
    onLoadMore: () -> Unit,
    onCommentClick: (Long, Long) -> Unit,
    onCommentLike: (Long) -> Unit,
    onCommentHate: (Long) -> Unit,
    onCommentDelete: (Long) -> Unit,
    menuCallbacks: ReplyMenuCallbacks,
    onLinkClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    var previewImages by remember { mutableStateOf<List<String>>(emptyList()) }
    var previewIndex by remember { mutableIntStateOf(0) }
    val listState = rememberLazyListState()
    StatusBarScrollableContent(listState)
    val detail = state.detail
    val canComment = detail?.musicComment?.oid?.let { it > 0 } == true && detail?.flowAttr?.noComment != true
    val nowPlayingAvoidance = if (rememberNowPlayingBarOverlayVisible()) {
        NowPlayingBarOverlayAvoidancePadding
    } else {
        0.dp
    }
    AppScaffold(
        modifier = modifier,
        topBar = { AppTopBar(
            title = stringResource(if (showVideos) R.string.w13_aud_videos_using_music else R.string.w13_aud_music_detail),
            navigationIcon = { AppIconButton(onClick = onBack) { AppIcon(rememberAppBackIcon(), stringResource(R.string.w13_back)) } },
            actions = { AppTextButton(onClick = onRetry, enabled = !state.loading && !state.updatingWish) { AppText(stringResource(R.string.w13_refresh)) } },
        ) },
        bottomBar = {
            if (detail != null && !showVideos) {
                AppSurface {
                    Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            if (detail.flowAttr?.noShare != true) AppTextButton(onClick = onShare, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { AppText(stringResource(R.string.w13_share)) }
                            AppTextButton(onClick = onWish, enabled = !state.updatingWish && !state.loading, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                                AppText("${stringResource(if (detail.wishListen) R.string.w13_liked else R.string.w13_like)} ${com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, detail.wishCount.toLong())}",
                                    color = if (detail.wishListen) AppContentColors.accent() else AppContentColors.primaryText())
                            }
                        }
                        Spacer(Modifier.height(nowPlayingAvoidance))
                    }
                }
            } else if (nowPlayingAvoidance > 0.dp) {
                Spacer(Modifier.fillMaxWidth().navigationBarsPadding().height(nowPlayingAvoidance))
            }
        },
        floatingActionButton = {
            if (canComment && !showVideos && !state.loading) {
                AppButton(
                    onClick = onCompose,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { AppText(stringResource(R.string.w13_write_comment)) }
            }
        },
    ) { padding ->
        when {
            state.loading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { AppCircularProgressIndicator() }
            state.error != null -> Column(Modifier.fillMaxSize().padding(padding), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                AppText(state.error)
                AppTextButton(onClick = onRetry) { AppText(stringResource(R.string.w13_retry)) }
            }
            detail != null && showVideos -> BgmVideos(detail, state.videos, onVideoClick, Modifier.fillMaxSize().padding(padding))
            detail != null -> BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
                val wide = maxWidth >= 840.dp
                val commentsEnabled = canComment
                LaunchedEffect(listState, commentsEnabled) {
                    if (commentsEnabled) snapshotFlow {
                        val layout = listState.layoutInfo
                        (layout.visibleItemsInfo.lastOrNull()?.index ?: -1) >= layout.totalItemsCount - 3
                    }.distinctUntilChanged().collect { if (it) onLoadMore() }
                }
                val commentList: @Composable (Modifier, Boolean) -> Unit = { listModifier, includeDetails ->
                    LazyColumn(modifier = listModifier, state = listState, contentPadding = PaddingValues(bottom = 100.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (includeDetails) {
                            item(key = "music-info", contentType = "music_info") { BgmInfoCard(detail, onVideosClick, onVideoClick, onUserClick, Modifier.fillMaxWidth().padding(12.dp)) }
                            item(key = "heat-chart", contentType = "heat_chart") { BgmHeatChart(detail.hotSongHeat?.songHeat.orEmpty(), Modifier.fillMaxWidth().padding(16.dp)) }
                        }
                        if (commentsEnabled) {
                            item(key = "comment-sort", contentType = "comment_sort") { CommentSortHeader(comments.replyCount, comments.sortMode, onSort) }
                            items(comments.replies, key = { "reply-${it.rpid}" }, contentType = { "reply_item" }) { reply ->
                                val menuBindings = resolveReplyMenuBindings(
                                    item = reply,
                                    currentMid = comments.currentMid,
                                    upMid = comments.upMid,
                                    pinnedReplyIds = comments.pinnedReplyIds,
                                    callbacks = menuCallbacks,
                                )
                                ReplyItemView(
                                    item = reply, onClick = { onCommentClick(reply.rpid, 0) },
                                    upMid = comments.upMid,
                                    showUpFlag = comments.showUpFlag,
                                    isPinned = menuBindings.isPinned,
                                    onSubClick = { root, target -> onCommentClick(root.rpid, target) },
                                    onAvatarClick = { it.toLongOrNull()?.let(onUserClick) },
                                    isLiked = reply.rpid in comments.likedComments,
                                    isHated = reply.rpid in comments.hatedComments,
                                    onLikeClick = { onCommentLike(reply.rpid) }, onHateClick = { onCommentHate(reply.rpid) },
                                    onReplyClick = { onReply(reply) }, onUrlClick = onLinkClick,
                                    onImagePreview = { images, index, _, _ -> previewImages = images; previewIndex = index },
                                    onDeleteClick = if (comments.currentMid > 0L && resolveReplyMemberMid(reply) == comments.currentMid) ({ onCommentDelete(reply.rpid) }) else null,
                                    onReportClick = menuBindings.onReportClick,
                                    onCheckFraudClick = menuBindings.onCheckFraudClick,
                                    canToggleTop = menuBindings.canToggleTop,
                                    onToggleTopClick = menuBindings.onToggleTopClick,
                                )
                            }
                            item(key = "comment-status", contentType = "comment_status") {
                                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    when {
                                        comments.isRepliesLoading -> AppCircularProgressIndicator()
                                        comments.repliesError != null -> { AppText(comments.repliesError); AppTextButton(onClick = onLoadMore) { AppText(stringResource(R.string.w13_retry)) } }
                                        comments.replies.isEmpty() -> {
                                            EmptyState(message = stringResource(R.string.w13_aud_no_comments_yet))
                                            AppTextButton(onClick = onCompose, modifier = Modifier.heightIn(min = 48.dp)) { AppText(stringResource(R.string.w13_write_comment)) }
                                        }
                                        !comments.isRepliesEnd -> AppTextButton(onClick = onLoadMore) { AppText(stringResource(R.string.w13_load_more)) }
                                        else -> AppText(stringResource(R.string.w13_aud_no_more_comments), style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        } else item("comments-unavailable") { AppText(stringResource(R.string.w13_aud_comments_closed), modifier = Modifier.padding(24.dp)) }
                    }
                }
                if (wide) Row(Modifier.fillMaxSize()) {
                    LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 100.dp)) {
                        item { BgmInfoCard(detail, onVideosClick, onVideoClick, onUserClick, Modifier.fillMaxWidth().padding(12.dp)) }
                        item { BgmHeatChart(detail.hotSongHeat?.songHeat.orEmpty(), Modifier.fillMaxWidth().padding(16.dp)) }
                    }
                    commentList(Modifier.weight(1f), false)
                } else commentList(Modifier.fillMaxSize(), true)
            }
        }
    }
    if (previewImages.isNotEmpty()) ImagePreviewDialog(images = previewImages, initialIndex = previewIndex, onDismiss = { previewImages = emptyList() })
}

@Composable
private fun BgmInfoCard(
    detail: BgmDetailData,
    onVideosClick: () -> Unit,
    onVideoClick: (String, Long, String) -> Unit,
    onUserClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    val context = LocalContext.current
    var cover by rememberSaveable { mutableStateOf(false) }
    fun copy(text: String) {
        (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText(context.getString(R.string.w13_music), text))
        AppStatusPillBus.showOrToast(context, context.getString(R.string.w13_copied))
    }
    AppSurface(modifier = modifier, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AppSurface(onClick = { cover = true }, modifier = Modifier.size(80.dp), shape = RoundedCornerShape(12.dp)) {
                    val sizedCover = remember(detail.mvCover) {
                        FormatUtils.buildSizedImageUrl(detail.mvCover, width = 240, height = 240)
                    }
                    PageAwareAsyncImage(
                        model = sizedCover,
                        contentDescription = stringResource(R.string.w13_aud_cover_cd),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        colorFilter = rememberContentImageDimFilter(),
                    )
                }
                Column(Modifier.weight(1f)) {
                    AppTextButton(onClick = {
                        val intent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
                            putExtra(android.app.SearchManager.QUERY, detail.musicTitle)
                            putExtra(MediaStore.EXTRA_MEDIA_TITLE, detail.musicTitle)
                            putExtra(MediaStore.EXTRA_MEDIA_ARTIST, detail.originArtist.ifBlank { detail.originArtistList })
                            putExtra(MediaStore.EXTRA_MEDIA_ALBUM, detail.album)
                        }
                        try { context.startActivity(intent) } catch (_: android.content.ActivityNotFoundException) { copy(detail.musicTitle) }
                    }, contentPadding = PaddingValues(0.dp), modifier = Modifier.heightIn(min = 48.dp)) {
                        AppText(detail.musicTitle.ifBlank { stringResource(R.string.w13_aud_unknown_music) }, style = MaterialTheme.typography.titleMedium)
                    }
                    detail.artistsList.forEach { artist ->
                        AppTextButton(onClick = { if (artist.mid > 0) onUserClick(artist.mid) else copy(artist.name) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.heightIn(min = 48.dp)) {
                            if (artist.face.isNotBlank()) {
                                val sizedFace = remember(artist.face) {
                                    FormatUtils.buildSizedImageUrl(artist.face, width = 96, height = 96)
                                }
                                PageAwareAsyncImage(
                                    model = sizedFace,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(24.dp).clip(CircleShape),
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                            AppText("${artist.identity}：${artist.name}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (detail.musicPublish.isNotBlank()) AppText(stringResource(R.string.w13_aud_release_date_fmt, detail.musicPublish), style = MaterialTheme.typography.bodySmall, color = AppSurfaceTokens.onSurfaceVariantSummary())
                }
            }
            SelectionContainer {
                AppText(listOfNotNull(
                    detail.originArtist.ifBlank { detail.originArtistList }.takeIf { it.isNotBlank() }?.let { stringResource(R.string.w13_aud_origin_artist_fmt, it) },
                    detail.album.takeIf { it.isNotBlank() }?.let { stringResource(R.string.w13_aud_album_fmt, it) },
                    detail.musicSource.takeIf { it.isNotBlank() }?.let { stringResource(R.string.w13_aud_source_fmt, it) },
                ).joinToString("\n"), style = MaterialTheme.typography.bodyMedium)
            }
            val achievements = (detail.achievement + listOf(detail.musicRank, detail.recreationRank)).filter { it.isNotBlank() }.distinct()
            if (achievements.isNotEmpty()) AppText(achievements.joinToString(" · "), style = MaterialTheme.typography.labelMedium, color = AppContentColors.accent())
            Row {
                AppTextButton(onClick = { copy(detail.musicTitle) }, modifier = Modifier.heightIn(min = 48.dp)) { AppText(stringResource(R.string.w13_aud_copy_title)) }
                if (detail.mvCid > 0 && (detail.mvBvid.isNotBlank() || detail.mvAid > 0)) AppTextButton(onClick = { onVideoClick(detail.mvBvid.ifBlank { "av${detail.mvAid}" }, detail.mvCid, detail.mvCover) }, modifier = Modifier.heightIn(min = 48.dp)) { AppText(stringResource(R.string.w13_aud_watch_mv)) }
            }
            AppHorizontalDivider()
            AppText(stringResource(R.string.w13_aud_hot_rank), style = MaterialTheme.typography.labelMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { AppText(com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, detail.hotSongHeat?.lastHeat ?: detail.musicHot)); AppText(stringResource(R.string.w13_aud_heat), style = MaterialTheme.typography.bodySmall) }
                Column(Modifier.weight(1f)) { AppText(com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, detail.listenPv)); AppText(stringResource(R.string.w13_aud_total_plays), style = MaterialTheme.typography.bodySmall) }
                AppTextButton(onClick = onVideosClick, modifier = Modifier.weight(1f).heightIn(min = 48.dp), contentPadding = PaddingValues(0.dp)) {
                    Column { AppText(com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, detail.musicRelation.toLong())); AppText(stringResource(R.string.w13_aud_used_videos_arrow), style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
    if (cover && detail.mvCover.isNotBlank()) ImagePreviewDialog(
        images = listOf(FormatUtils.fixImageUrl(detail.mvCover)), initialIndex = 0,
        onDismiss = { cover = false },
    )
}

@Composable
private fun BgmVideos(detail: BgmDetailData, videos: List<BgmRecommendVideo>, onVideoClick: (String, Long, String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        AppText(stringResource(R.string.w13_aud_title_video_count_fmt, detail.musicTitle, videos.size), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(16.dp))
        if (videos.isEmpty()) AppEmptyState(
            title = stringResource(R.string.w13_aud_no_videos_using),
            presentation = AppContentStatePresentation.INLINE,
            modifier = Modifier.fillMaxWidth(),
        )
        else BoxWithConstraints(modifier = Modifier.weight(1f)) {
            val density = androidx.compose.ui.platform.LocalDensity.current
            val columns = with(density) {
                val contentWidth = (maxWidth.roundToPx() - 24.dp.roundToPx()).coerceAtLeast(0)
                val spacing = 12.dp.roundToPx()
                ((contentWidth + spacing) / (160.dp.roundToPx() + spacing)).coerceAtLeast(1)
            }
            val alignRows = columns > 1 && !LocalFullVideoCardContentVisible.current
            val bgmCardWidthDp = ((maxWidth.value - 24f - 12f * (columns - 1).coerceAtLeast(0)) / columns.coerceAtLeast(1)).coerceAtLeast(120f)
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val videoKeys = com.android.purebilibili.feature.list.resolveCommonListRenderKeys(videos.map { "${it.bvid}:${it.cid}" })
                val alignedRows = if (alignRows) {
                    com.android.purebilibili.feature.home.resolveHomeFeedAlignedRows(videos.size, columns)
                } else emptyList()
                val renderVideo: @Composable (Int, Modifier) -> Unit = { index, cardModifier ->
                    val video = videos[index]
                    Column(modifier = cardModifier) {
                        ElegantVideoCard(
                            video = VideoItem(id = video.aid.takeIf { it > 0 } ?: video.cid,
                                aid = video.aid, bvid = video.bvid, cid = video.cid, title = video.title, pic = video.cover,
                                owner = Owner(mid = video.mid, name = video.upNickName), stat = Stat(view = video.play, danmaku = video.danmu), duration = video.duration),
                            index = index,
                            animationEnabled = false,
                            glassEnabled = false,
                            blurEnabled = false,
                            compactCornerFooter = true,
                            bottomAlignedMetadata = alignRows,
                            singleColumn = columns == 1,
                            cardWidthDp = bgmCardWidthDp,
                            modifier = if (alignRows) Modifier.weight(1f, fill = true) else Modifier,
                            onClick = { _, _ -> onVideoClick(video.bvid, video.cid, video.cover) },
                        )
                        val labels = remember(video.labelList, video.label) {
                            (video.labelList.map { it.name } + video.label).filter { it.isNotBlank() }.joinToString(" · ")
                        }
                        if (labels.isNotEmpty()) AppText(labels, style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (!alignRows) {
                    itemsIndexed(videos, key = { index, _ -> videoKeys[index] }, contentType = { _, _ -> "bgm_video" }) { index, _ -> renderVideo(index, Modifier) }
                } else {
                    alignedRows.forEach { row ->
                        item(key = "bgm_video_row_${videoKeys[row.first]}", contentType = "bgm_video_row", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                            com.android.purebilibili.feature.home.HomeAlignedVideoRow(
                                indices = row,
                                itemKeys = videoKeys,
                                columns = columns,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                                content = renderVideo,
                            )
                        }
                    }
                }
            }
        }
    }
}
