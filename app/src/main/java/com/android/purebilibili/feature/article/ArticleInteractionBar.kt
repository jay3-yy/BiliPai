package com.android.purebilibili.feature.article
import com.android.purebilibili.feature.share.commentMentionIds
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.android.purebilibili.core.ui.components.LocalAppBulletinController
import com.android.purebilibili.core.ui.components.showOrToast
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.ui.*
import com.android.purebilibili.core.ui.components.*
import com.android.purebilibili.data.model.response.*
import com.android.purebilibili.data.repository.ArticleDetailUiModel
import com.android.purebilibili.data.repository.ArticleRepository
import com.android.purebilibili.feature.dynamic.DynamicViewModel
import com.android.purebilibili.feature.dynamic.components.RepostDialog
import com.android.purebilibili.feature.video.ui.components.CommentDockVisibility
import com.android.purebilibili.feature.video.ui.components.commentDockActionFade
import com.android.purebilibili.feature.video.ui.components.commentDockActionSemantics
import kotlinx.coroutines.launch
import com.android.purebilibili.core.ui.blur.unifiedBlur
import com.android.purebilibili.core.ui.blur.BlurSurfaceType
import com.android.purebilibili.core.ui.blur.currentUnifiedBlurIntensity
import dev.chrisbanes.haze.HazeState
import top.yukonga.miuix.kmp.blur.Backdrop
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.ui.AppStatusPillBus

@Composable
internal fun ArticleInteractionBar(
    article: ArticleDetailUiModel,
    comments: DynamicViewModel,
    onCommentClick: () -> Unit,
    onUserClick: (Long) -> Unit,
    onLinkClick: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
    openCommentRootRpid: Long = 0L,
    openCommentTargetRpid: Long = 0L,
    visibilityState: MutableTransitionState<Boolean>,
    mergeOnScroll: Boolean = false,
    compact: Boolean? = null,
    backdrop: Backdrop? = null,
    hazeState: HazeState? = null,
    onCoveredBlurProgressChange: ((Float) -> Unit)? = null,
) {
    val account by TokenManager.accountIdentity.collectAsStateWithLifecycle()
    // 操作协程与状态同时绑定文章、账号，切换后不接收旧文章的异步结果。
    key(article.articleId, account) {
        ArticleInteractionSession(
            article = article,
            comments = comments,
            onCommentClick = onCommentClick,
            onUserClick = onUserClick,
            onLinkClick = onLinkClick,
            modifier = modifier,
            openCommentRootRpid = openCommentRootRpid,
            openCommentTargetRpid = openCommentTargetRpid,
            visibilityState = visibilityState,
            mergeOnScroll = mergeOnScroll,
            compact = compact,
            backdrop = backdrop,
            hazeState = hazeState,
            onCoveredBlurProgressChange = onCoveredBlurProgressChange,
        )
    }
}

@Composable
private fun ArticleInteractionSession(
    article: ArticleDetailUiModel,
    comments: DynamicViewModel,
    onCommentClick: () -> Unit,
    onUserClick: (Long) -> Unit,
    onLinkClick: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
    openCommentRootRpid: Long = 0L,
    openCommentTargetRpid: Long = 0L,
    visibilityState: MutableTransitionState<Boolean>,
    mergeOnScroll: Boolean,
    compact: Boolean?,
    backdrop: Backdrop? = null,
    hazeState: HazeState? = null,
    onCoveredBlurProgressChange: ((Float) -> Unit)? = null,
) {
    val context = LocalContext.current
    val bulletinController = LocalAppBulletinController.current
    val scope = rememberCoroutineScope()
    var info by remember { mutableStateOf<ArticleInfoData?>(null) }
    var infoLoading by remember { mutableStateOf(true) }
    var retry by remember { mutableIntStateOf(0) }
    var likeBusy by remember { mutableStateOf(false) }
    var favoriteBusy by remember { mutableStateOf(false) }
    var showRepost by remember { mutableStateOf(false) }
    val commentState by comments.commentUiState.collectAsStateWithLifecycle()
    val commentId = article.dynamicId.ifBlank { "article:${article.articleId}" }
    val knownCommentCount = commentState.totalCount.toLong().takeIf {
        commentState.dynamicId == commentId && !commentState.isLoading && commentState.refreshError == null
    }
    LaunchedEffect(knownCommentCount) {
        knownCommentCount?.let { count ->
            info = info?.let { it.copy(stats = (it.stats ?: ArticleStats()).copy(reply = count)) }
        }
    }
    val commentItem = remember(article, info) {
        DynamicItem(
            id_str = article.dynamicId.ifBlank { "article:${article.articleId}" },
            type = "DYNAMIC_TYPE_ARTICLE",
            basic = DynamicBasic(comment_id_str = article.articleId.toString(), comment_type = 12),
            modules = DynamicModules(
                module_author = DynamicAuthorModule(mid = article.authorMid, name = article.authorName, face = article.authorFace),
                module_stat = DynamicStatModule(comment = StatItem(count = (info?.stats?.reply ?: article.stats?.reply)?.coerceIn(0L, Int.MAX_VALUE.toLong())?.toInt() ?: 0)),
            ),
        )
    }
    fun notify(message: String) = AppStatusPillBus.showOrToast(context, message)
    LaunchedEffect(retry) {
        infoLoading = true
        ArticleRepository.getArticleInfo(article.articleId).fold(
            onSuccess = { info = it.copy(stats = mergeArticleInteractionStats(it.stats, article.stats)) },
            onFailure = { notify(it.message ?: context.getString(R.string.w15_art_interact_err)) },
        )
        infoLoading = false
    }
    val selectedCommentId by comments.selectedDynamicId.collectAsStateWithLifecycle()
    var routeHandled by remember(article.articleId, openCommentRootRpid, openCommentTargetRpid) { mutableStateOf(false) }
    LaunchedEffect(article.articleId, selectedCommentId, openCommentRootRpid, openCommentTargetRpid) {
        if (!routeHandled || selectedCommentId != commentId) {
            val root = if (!routeHandled) {
                openCommentRootRpid.coerceAtLeast(0L)
            } else 0L
            val target = if (!routeHandled) openCommentTargetRpid.coerceAtLeast(0L) else 0L
            routeHandled = true
            comments.openCommentSheet(commentItem, rootReplyId = root, targetReplyId = target)
        }
    }
    DisposableEffect(comments) {
        onDispose { comments.closeCommentSheet() }
    }
    fun onRepostClick() {
        if (TokenManager.csrfCache.isNullOrBlank()) notify(context.getString(R.string.w15_please_login)) else showRepost = true
    }

    fun onFavoriteClick() {
        if (favoriteBusy || infoLoading) return
        if (TokenManager.csrfCache.isNullOrBlank()) { notify(context.getString(R.string.w15_please_login)); return }
        val current = info
        if (current == null) { retry++; return }
        favoriteBusy = true
        scope.launch {
            try {
                val next = !current.favorite
                ArticleRepository.setFavorite(article.articleId, next).fold(
                    onSuccess = {
                        val latest = info ?: current
                        info = latest.copy(favorite = next)
                        notify(context.getString(if (next) R.string.w15_fav_ok else R.string.w15_fav_removed))
                    },
                    onFailure = { notify(it.message ?: context.getString(R.string.w15_fav_fail)) },
                )
            } finally { favoriteBusy = false }
        }
    }

    fun onCommentJump() {
        onCommentClick()
    }

    fun onLikeClick() {
        if (likeBusy || infoLoading) return
        if (TokenManager.csrfCache.isNullOrBlank()) {
            bulletinController.showOrToast(context, context.getString(R.string.w15_please_login))
            return
        }
        val current = info
        if (current == null) { retry++; return }
        likeBusy = true
        scope.launch {
            try {
                val next = !current.like
                ArticleRepository.setLike(article, next).fold(
                    onSuccess = {
                        val latest = info ?: current
                        info = latest.copy(like = next)
                        bulletinController.showOrToast(
                            context,
                            context.getString(if (next) R.string.w15_like_ok else R.string.w15_like_removed),
                        )
                    },
                    onFailure = {
                        bulletinController.showOrToast(context, it.message ?: context.getString(R.string.w15_like_fail))
                    },
                )
            } finally { likeBusy = false }
        }
    }

    ArticleInteractionBarContent(
        state = ArticleActionsUiState(
            info = info,
            canRepost = article.dynamicId.isNotBlank(),
            likeEnabled = !likeBusy && !infoLoading,
            favoriteEnabled = !favoriteBusy && !infoLoading,
        ),
        onRepost = ::onRepostClick,
        onFavorite = ::onFavoriteClick,
        onComment = ::onCommentJump,
        onLike = ::onLikeClick,
        visibilityState = visibilityState,
        mergeOnScroll = mergeOnScroll,
        compact = compact,
        backdrop = backdrop,
        hazeState = hazeState,
        modifier = modifier,
    )
    ArticleCommentOverlays(
        viewModel = comments,
        article = article,
        onUserClick = onUserClick,
        onLinkClick = onLinkClick,
        onCoveredBlurProgressChange = onCoveredBlurProgressChange,
    )
    if (showRepost) {
        RepostDialog(onDismiss = { showRepost = false }, contentKey = "article:${article.articleId}") { text, alsoComment, richContents, topic, done ->
            // 显式按专栏评论目标同步，不能按动态 ID 推断专栏的评论区。
            comments.repostDynamic(article.dynamicId, text, false, richContents, topic) { success, message ->
                if (success) {
                    showRepost = false
                    if (alsoComment && text.isNotBlank()) {
                        scope.launch {
                            com.android.purebilibili.data.repository.CommentRepository.addCommentForSubject(
                                oid = article.articleId, type = 12, message = text,
                                atNameToMid = richContents.commentMentionIds(),
                            ).fold(
                                onSuccess = { notify(context.getString(R.string.w15_repost_comment_ok)) },
                                onFailure = { notify(context.getString(R.string.w15_repost_comment_fail)) },
                            )
                        }
                    } else notify(message)
                } else notify(message)
                done(success)
            }
        }
    }
}

private data class ArticleActionsUiState(
    val info: ArticleInfoData?,
    val canRepost: Boolean,
    val likeEnabled: Boolean,
    val favoriteEnabled: Boolean,
)

@Composable
private fun ArticleInteractionBarContent(
    state: ArticleActionsUiState,
    onRepost: () -> Unit,
    onFavorite: () -> Unit,
    onComment: () -> Unit,
    onLike: () -> Unit,
    visibilityState: MutableTransitionState<Boolean>,
    mergeOnScroll: Boolean,
    compact: Boolean?,
    backdrop: Backdrop?,
    hazeState: HazeState?,
    modifier: Modifier = Modifier,
) {
    val config = LocalAppThemeConfig.current
    CommentDockVisibility(
        visibilityState = visibilityState,
        glassEnabled = config.liquidGlassEnabled,
        mergeOnExit = mergeOnScroll,
        compact = compact,
    ) { barMotion, mergeProgress, interactionsEnabled, actionsEnabled ->
        val mergeTowardStart = compact != null
        val secondaryAction = Modifier.commentDockActionSemantics(actionsEnabled)
        val commentAction: @Composable (Modifier) -> Unit = { actionModifier ->
            ArticleAction(
                label = stringResource(R.string.w15_comments), icon = rememberAppCommentIcon(),
                modifier = actionModifier,
                interactionAllowed = interactionsEnabled, onClick = onComment,
            )
        }
        val actions: @Composable RowScope.() -> Unit = {
            ArticleAction(
                label = stringResource(R.string.w15_repost), icon = rememberAppShareIcon(),
                modifier = secondaryAction.weight(1f).commentDockActionFade(mergeProgress, index = 2),
                enabled = state.canRepost, interactionAllowed = actionsEnabled, onClick = onRepost,
            )
            ArticleAction(
                label = stringResource(R.string.w15_favorite), icon = rememberAppCollectionIcon(),
                modifier = secondaryAction.weight(1f).commentDockActionFade(mergeProgress, index = 1),
                selected = state.info?.favorite == true, toggleable = true,
                enabled = state.favoriteEnabled, interactionAllowed = actionsEnabled, onClick = onFavorite,
            )
            if (config.liquidGlassEnabled) {
                Spacer(Modifier.weight(1f))
            } else {
                commentAction(Modifier.weight(1f))
            }
            ArticleAction(
                label = stringResource(R.string.w15_like),
                icon = if (state.info?.like == true) rememberAppLikeFilledIcon() else rememberAppLikeIcon(),
                modifier = secondaryAction.weight(1f).commentDockActionFade(mergeProgress, index = 0),
                selected = state.info?.like == true, toggleable = true,
                enabled = state.likeEnabled, interactionAllowed = actionsEnabled, onClick = onLike,
            )
        }
        Box(
            modifier = modifier
                .then(barMotion)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            val shape = com.android.purebilibili.feature.home.components.resolveSharedBottomBarCapsuleShape()
            val dockModifier = Modifier.widthIn(max = 304.dp).fillMaxWidth()
            val rowModifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ArticleActionRowInset, vertical = 2.dp)
            if (config.liquidGlassEnabled) {
                com.android.purebilibili.feature.home.components.BottomBarMatchedReusableLiquidDock(
                    shape = shape,
                    modifier = dockModifier.height(ArticleGlassDockHeight),
                    backdrop = backdrop,
                    reuseEnabled = true,
                    elasticFeedbackEnabled = interactionsEnabled,
                    shellLensIntensity = com.android.purebilibili.feature.home.components.resolveFloatingDockGeometryScale(ArticleGlassDockHeight.value),
                    captureShellForContent = false,
                    shellModifier = Modifier.articleCommentDockLayout(mergeProgress, mergeTowardStart, isShell = true),
                ) {
                    Row(
                        rowModifier.fillMaxHeight(),
                        verticalAlignment = Alignment.CenterVertically,
                        content = actions,
                    )
                    commentAction(
                        Modifier
                            .matchParentSize()
                            .articleCommentDockLayout(mergeProgress, mergeTowardStart, isShell = false),
                    )
                }
            } else {
                val frosted = config.bottomBarBlurEnabled && hazeState != null
                val surface = if (frosted) com.android.purebilibili.feature.home.components.resolveBottomBarSurfaceColor(
                    surfaceColor = AppSurfaceTokens.surfaceContainer(), blurEnabled = true,
                    blurIntensity = currentUnifiedBlurIntensity(),
                ) else AppSurfaceTokens.surfaceContainer()
                Box(
                    modifier = dockModifier
                        .clip(shape)
                        .then(if (frosted && hazeState != null) Modifier.unifiedBlur(
                            hazeState = hazeState,
                            surfaceType = BlurSurfaceType.BOTTOM_BAR,
                        ) else Modifier)
                        .background(surface),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(rowModifier, verticalAlignment = Alignment.CenterVertically, content = actions)
                }
            }
        }
    }
}

private val ArticleActionRowInset = 4.dp
private val ArticleGlassDockHeight = 52.dp
private const val ARTICLE_ACTION_SLOT_COUNT = 4
private const val ARTICLE_COMMENT_SLOT_INDEX = 2

// 外壳与评论热区使用同一组收拢坐标，最终落在同一个圆内。
private fun Modifier.articleCommentDockLayout(
    mergeProgress: (() -> Float)?,
    mergeTowardStart: Boolean,
    isShell: Boolean,
): Modifier {
    if (isShell && mergeProgress == null) return this
    return layout { measurable, constraints ->
        val barWidth = constraints.maxWidth
        val barHeight = constraints.maxHeight
        val inset = ArticleActionRowInset.roundToPx().coerceAtMost(barWidth / 2)
        val slotWidth = (barWidth - 2 * inset) / ARTICLE_ACTION_SLOT_COUNT
        val commentLeft = inset + slotWidth * ARTICLE_COMMENT_SLOT_INDEX
        val diameter = minOf(barHeight, barWidth)
        val compactLeft = if (mergeTowardStart) 0 else {
            (commentLeft + (slotWidth - diameter) / 2).coerceIn(0, barWidth - diameter)
        }
        val progress = mergeProgress?.invoke() ?: 0f
        val left = lerp(if (isShell) 0 else commentLeft, compactLeft, progress)
        val right = lerp(if (isShell) barWidth else commentLeft + slotWidth, compactLeft + diameter, progress)
        val width = right - left
        val height = lerp(barHeight, diameter, progress)
        val child = measurable.measure(constraints.copy(
            minWidth = width,
            maxWidth = width,
            minHeight = height,
            maxHeight = height,
        ))
        layout(barWidth, barHeight) { child.placeRelative(left, (barHeight - height) / 2) }
    }
}

@Composable
private fun ArticleAction(
    label: String, icon: ImageVector,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    toggleable: Boolean = false,
    enabled: Boolean = true,
    interactionAllowed: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = AppTextButtonDefaults.colors()
    AppTextButton(onClick = onClick, enabled = enabled && interactionAllowed,
        colors = if (enabled && !interactionAllowed) {
            colors.copy(disabledContainerColor = colors.containerColor, disabledContentColor = colors.contentColor)
        } else colors,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
        modifier = modifier.heightIn(min = 48.dp).semantics(mergeDescendants = true) {
        contentDescription = label
        if (toggleable) this.selected = selected
    }) {
        CompositionLocalProvider(
            LocalAppButtonSlotColorCorrectionEnabled provides
                ((!enabled || interactionAllowed) && LocalAppButtonSlotColorCorrectionEnabled.current),
        ) {
            AppIcon(icon, contentDescription = null, modifier = Modifier.size(20.dp),
                tint = if (selected) androidx.compose.material3.MaterialTheme.colorScheme.primary else AppContentColors.secondaryText())
        }
    }
}

