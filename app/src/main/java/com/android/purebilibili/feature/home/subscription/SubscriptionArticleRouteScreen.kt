package com.android.purebilibili.feature.home.subscription

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.R
import com.android.purebilibili.core.plugin.BuiltinPluginIds
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.plugin.feed.ArticleBookmarkStore
import com.android.purebilibili.core.plugin.feed.FeedReadingStore
import com.android.purebilibili.core.plugin.feed.ParsedFeedItem
import com.android.purebilibili.core.plugin.feed.SavedArticleBookmark
import com.android.purebilibili.core.plugin.feed.feedItemKey
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.feature.dynamic.components.ImagePreviewDialog
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * 顶层 Navigation3 路由承载的 RSS 文章全屏阅读页：
 * 天然覆盖首页顶栏与底栏，复用系统卡片共享容器转场、NavigationBlurBlend 景深模糊与自由拖拽返回。
 */
@Composable
internal fun SubscriptionArticleRouteScreen(
    articleKey: String,
    onBack: () -> Unit,
    onNavigateArticle: (ParsedFeedItem) -> Unit,
    onOpenWeb: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val app = context.applicationContext as Application
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var routeData by remember(articleKey) {
        mutableStateOf(SubscriptionArticleNavSession.resolveCached(articleKey))
    }
    var loadAttempted by remember(articleKey) { mutableStateOf(routeData != null) }
    var readKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var bookmarks by remember { mutableStateOf<List<SavedArticleBookmark>>(emptyList()) }
    val bookmarkRevision by ArticleBookmarkStore.revision.collectAsStateWithLifecycle()
    val pureReading by SubscriptionArticleNavSession.pureReading.collectAsStateWithLifecycle()
    val aiAssistantEnabled by remember {
        PluginManager.pluginsFlow.map { plugins ->
            plugins.firstOrNull { it.plugin.id == BuiltinPluginIds.SETTINGS_ASSISTANT }?.enabled == true
        }
    }.collectAsStateWithLifecycle(
        initialValue = PluginManager.plugins
            .firstOrNull { it.plugin.id == BuiltinPluginIds.SETTINGS_ASSISTANT }?.enabled == true
    )
    val aiController = remember(app, scope) {
        SubscriptionAiAssistantController(app = app, scope = scope)
    }
    val aiState by aiController.state.collectAsStateWithLifecycle()
    LaunchedEffect(aiAssistantEnabled) {
        if (!aiAssistantEnabled) aiController.dismiss()
    }
    DisposableEffect(Unit) {
        onDispose {
            aiController.dismiss()
            SubscriptionArticleNavSession.resetPureReading()
        }
    }

    LaunchedEffect(articleKey) {
        if (routeData == null) {
            routeData = SubscriptionArticleNavSession.resolveOrLoad(context, articleKey)
            loadAttempted = true
        }
        val snapshot = FeedReadingStore.load(context)
        readKeys = snapshot.readKeys.toSet() + articleKey
        runCatching { FeedReadingStore.recordRead(context, articleKey) }
            .onFailure { Logger.w("SubscriptionFeed", "阅读状态保存失败: ${it.message}") }
        SubscriptionArticleNavSession.notifyReadStateChanged()
    }
    LaunchedEffect(bookmarkRevision) {
        bookmarks = ArticleBookmarkStore.listAsync(context)
    }

    var previewImages by remember { mutableStateOf<List<String>>(emptyList()) }
    var previewIndex by remember { mutableIntStateOf(0) }
    var previewSourceRect by remember { mutableStateOf<Rect?>(null) }
    var previewSourceRects by remember { mutableStateOf<Map<Int, Rect>>(emptyMap()) }

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val articlePadding = remember(statusBarTop, navBarBottom) {
        PaddingValues(
            top = statusBarTop + AppSpacingTokens.Small,
            bottom = navBarBottom + AppSpacingTokens.Large,
            start = AppSpacingTokens.Large,
            end = AppSpacingTokens.Large,
        )
    }

    val current = routeData
    if (current == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (loadAttempted) {
                AppTextButton(onClick = onBack) {
                    AppText("文章暂不可用，点击返回")
                }
            }
        }
        return
    }

    val item = current.item
    val key = feedItemKey(item)
    val bookmark = remember(bookmarks, key) { bookmarks.firstOrNull { it.key == key } }
    val cachedBody = current.cachedBody ?: bookmark?.fullBodyHtml

    SubscriptionArticleScreen(
        item = item,
        statusBarScrollEnabled = previewImages.isEmpty(),
        onScrollInProgressChanged = {},
        scrollToTopRequestId = 0,
        contentPadding = articlePadding,
        cachedBody = cachedBody,
        isRead = key in readKeys,
        isFavorite = bookmark?.isFavorite == true,
        isReadLater = bookmark?.isReadLater == true,
        pureReading = pureReading,
        onPureReadingChange = SubscriptionArticleNavSession::setPureReading,
        aiAssistantEnabled = aiAssistantEnabled,
        onOpenArticleAi = { plainText ->
            aiController.open(SubscriptionAiContext.Article(item = item, plainText = plainText))
        },
        previousItem = current.previousItem,
        nextItem = current.nextItem,
        onNavigateArticle = { target ->
            SubscriptionArticleNavSession.recordAdjacentNavigation(target)
            onNavigateArticle(target)
        },
        onToggleFavorite = {
            val wasFavorite = bookmark?.isFavorite == true
            scope.launch {
                runCatching {
                    ArticleBookmarkStore.toggleFavorite(
                        context = context,
                        item = item,
                        fullBodyHtml = cachedBody,
                    )
                }.onSuccess {
                    AppStatusPillBus.showOrToast(
                        context,
                        context.getString(if (wasFavorite) R.string.w8h_sub_fav_removed else R.string.w8h_sub_fav_added),
                    )
                }
            }
        },
        onToggleReadLater = {
            val wasReadLater = bookmark?.isReadLater == true
            scope.launch {
                runCatching {
                    ArticleBookmarkStore.toggleReadLater(
                        context = context,
                        item = item,
                        fullBodyHtml = cachedBody,
                    )
                }.onSuccess {
                    AppStatusPillBus.showOrToast(
                        context,
                        context.getString(if (wasReadLater) R.string.w8h_sub_rl_removed else R.string.w8h_sub_rl_added),
                    )
                }
            }
        },
        onReadChange = { read ->
            readKeys = if (read) readKeys + key else readKeys - key
            scope.launch {
                runCatching {
                    if (read) FeedReadingStore.recordRead(context, key)
                    else FeedReadingStore.setRead(context, key, false)
                }
                SubscriptionArticleNavSession.notifyReadStateChanged()
            }
        },
        onFullBody = { body ->
            SubscriptionArticleNavSession.updateCachedBody(key, body)
            routeData = routeData?.copy(cachedBody = body)
            scope.launch {
                runCatching { FeedReadingStore.saveFullBody(context, key, body) }
                runCatching { ArticleBookmarkStore.updateFullBodyIfSaved(context, key, body) }
            }
        },
        onBack = onBack,
        onOpenUrl = onOpenWeb,
        onOpenImages = { images, index, rect, rects ->
            previewImages = images
            previewIndex = index
            previewSourceRect = rect
            previewSourceRects = rects
        },
        modifier = modifier,
    )

    if (previewImages.isNotEmpty()) {
        ImagePreviewDialog(
            images = previewImages,
            publicContent = true,
            initialIndex = previewIndex.coerceIn(0, previewImages.lastIndex),
            sourceRect = previewSourceRect,
            sourceRects = previewSourceRects,
            sourceCornerRadiusDp = with(density) {
                MaterialTheme.shapes.medium.topStart.toPx(Size.Unspecified, this).toDp().value
            },
            onDismiss = {
                previewImages = emptyList()
                previewSourceRects = emptyMap()
            },
        )
    }

    SubscriptionAiAssistantSheet(
        state = aiState,
        onDismiss = aiController::dismiss,
        onEditDraft = aiController::editDraft,
        onSend = aiController::send,
        onStop = aiController::stopGenerating,
        onNewChat = aiController::newChat,
        onToggleAttachContext = aiController::toggleAttachContext,
        onTogglePinnedSkill = aiController::togglePinnedSkill,
        onCycleReasoningEffort = aiController::cycleReasoningEffort,
        onSaveTurnToNote = aiController::saveTurnToArticleNote,
    )
}
