package com.android.purebilibili.feature.web

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.android.purebilibili.R
import com.android.purebilibili.core.plugin.feed.BilibiliPreviewLookup
import com.android.purebilibili.core.plugin.feed.PublicContentImageLoader
import com.android.purebilibili.core.plugin.feed.PublicLinkPreview
import com.android.purebilibili.core.plugin.feed.PublicLinkPreviewKind
import com.android.purebilibili.core.plugin.feed.fetchBilibiliLinkPreview
import com.android.purebilibili.core.plugin.feed.fetchBilibiliShortLinkPreview
import com.android.purebilibili.core.plugin.feed.fetchPublicLinkPreview
import com.android.purebilibili.core.plugin.feed.isPublicBilibiliShortLink
import com.android.purebilibili.core.plugin.feed.isPublicBilibiliToyPage
import com.android.purebilibili.core.plugin.feed.publicLinkPreviewCache
import com.android.purebilibili.core.plugin.feed.publicLinkPreviewNegativeCache
import com.android.purebilibili.core.plugin.feed.publicLinkPreviewUrl
import com.android.purebilibili.core.store.DataSaverState
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppHapticScene
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppDropdownMenu
import com.android.purebilibili.core.ui.components.AppDropdownMenuItem
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.components.appCombinedClickable
import com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion
import com.android.purebilibili.core.ui.rememberAppBookmarkIcon
import com.android.purebilibili.core.ui.rememberAppChevronDownIcon
import com.android.purebilibili.core.ui.rememberAppFolderIcon
import com.android.purebilibili.core.ui.rememberAppLinkIcon
import com.android.purebilibili.core.ui.rememberAppMoreIcon
import com.android.purebilibili.core.ui.rememberAppPlayIcon
import com.android.purebilibili.core.ui.rememberAppShareIcon
import com.android.purebilibili.core.ui.rememberAppTvIcon
import com.android.purebilibili.core.ui.rememberAppWatchLaterIcon
import com.android.purebilibili.core.util.BilibiliNavigationTargetParser
import com.android.purebilibili.data.repository.ActionRepository
import kotlinx.coroutines.launch
import okhttp3.HttpUrl

// 先读取保存的选择，避免已关闭的用户在启动时发出预览请求。
internal val LocalLinkPreviewEnabled = compositionLocalOf { false }
internal val LocalLinkPreviewConfig = compositionLocalOf { LinkPreviewConfig() }

private data class PreviewTarget(
    val url: HttpUrl,
    val rawDestination: String,
    val lookup: BilibiliPreviewLookup?,
    val isBilibiliShortLink: Boolean,
    val isBilibiliToyPage: Boolean,
    val jumpHint: String?,
    val end: Int,
    val link: LinkAnnotation,
) {
    val requestKey: HttpUrl get() = lookup?.url ?: url
    val isBilibiliTarget: Boolean get() = lookup != null || isBilibiliShortLink || isBilibiliToyPage
}

@Composable
internal fun PublicWebLinkText(
    text: AnnotatedString,
    enabled: Boolean = true,
    density: LinkPreviewDensity = LinkPreviewDensity.STANDARD,
    forceManualLoad: Boolean = false,
    resolveUrl: (LinkAnnotation.Clickable) -> String? = { null },
    content: @Composable (Modifier, (TextLayoutResult) -> Unit) -> Unit,
) {
    val config = LocalLinkPreviewConfig.current
    val previewEnabled = enabled && (config.enabled || LocalLinkPreviewEnabled.current)
    if (!previewEnabled) {
        content(Modifier) {}
        return
    }
    val targets = remember(text, resolveUrl, config.scope) {
        text.getLinkAnnotations(0, text.length).mapNotNull { annotation ->
            val link = annotation.item
            if (link.linkInteractionListener == null) return@mapNotNull null
            val url = when (link) {
                is LinkAnnotation.Url -> link.url
                is LinkAnnotation.Clickable -> resolveUrl(link)
                else -> null
            } ?: return@mapNotNull null
            val destination = BilibiliNavigationTargetParser.unwrapBrowserUrl(url) ?: url
            val page = publicLinkPreviewUrl(destination) ?: return@mapNotNull null
            val lookup = BilibiliPreviewLookup.forPage(page)
            val isShortLink = isPublicBilibiliShortLink(page)
            val isToyPage = isPublicBilibiliToyPage(page)
            val isBilibiliTarget = lookup != null || isShortLink || isToyPage
            if (!isPreviewTargetAllowedByScope(config.scope, isBilibiliTarget)) {
                return@mapNotNull null
            }
            if (!isBilibiliTarget && !shouldAttemptLinkPreview(page.toString())) {
                return@mapNotNull null
            }
            PreviewTarget(
                url = page,
                rawDestination = destination,
                lookup = lookup,
                isBilibiliShortLink = isShortLink,
                isBilibiliToyPage = isToyPage,
                jumpHint = extractLocalLinkJumpHint(destination),
                end = annotation.end,
                link = link,
            )
        }
    }
    if (targets.isEmpty()) {
        content(Modifier) {}
        return
    }

    val context = LocalContext.current
    val dataSaverState = remember(context) { DataSaverState.get(context) }
    // 读取响应状态确保网络变化时刷新 Wi-Fi 快照，不触发主线程 Binder IPC。
    dataSaverState.active.value
    val isOnWifi = dataSaverState.isOnWifi
    val autoLoad = shouldAutoLoadLinkPreview(
        loadMode = config.loadMode,
        isOnWifi = isOnWifi,
        forceManualLoad = forceManualLoad,
    )

    var visibleTextEnd by remember(text.text) { mutableStateOf(0) }
    var textVisible by remember { mutableStateOf(false) }
    var extraLinksExpanded by remember(text.text) { mutableStateOf(false) }
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val pageAllowsLoading = LocalPageImageLoadingAllowed.current && lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    val reduceMotion = rememberSystemReduceMotion()

    Column(modifier = Modifier.fillMaxWidth()) {
        content(Modifier.onVisibilityChanged(minDurationMs = 250L, minFractionVisible = 0f) { textVisible = it }) { layout ->
            visibleTextEnd = when {
                layout.lineCount == 0 -> 0
                layout.hasVisualOverflow -> layout.getLineEnd(layout.lineCount - 1, visibleEnd = true)
                else -> text.length
            }
        }
        val distinctVisible = targets.asSequence()
            .filter { it.end <= visibleTextEnd }
            .distinctBy { it.requestKey }
            .toList()
        val displayCount = resolveVisibleLinkPreviewCount(distinctVisible.size, extraLinksExpanded)
        val hiddenCount = resolveHiddenLinkPreviewCount(distinctVisible.size, extraLinksExpanded)

        for (target in distinctVisible.take(displayCount)) {
            key(target.requestKey) {
                var preview by remember { mutableStateOf(publicLinkPreviewCache.peek(target.requestKey)) }
                var manualRequested by remember { mutableStateOf(false) }
                var manualLoading by remember { mutableStateOf(false) }
                var manualFailed by remember { mutableStateOf(false) }
                val canLoad = pageAllowsLoading && textVisible
                val shouldFetch = canLoad && preview == null && (autoLoad || manualRequested)
                LaunchedEffect(shouldFetch, manualRequested) {
                    if (shouldFetch) {
                        if (manualRequested) {
                            publicLinkPreviewNegativeCache.clear(target.requestKey)
                            manualLoading = true
                            manualFailed = false
                        }
                        val loaded = when {
                            target.lookup != null -> fetchBilibiliLinkPreview(target.lookup)
                            target.isBilibiliShortLink -> fetchBilibiliShortLinkPreview(target.url)
                            else -> fetchPublicLinkPreview(target.url)
                        }
                        preview = loaded
                        if (manualRequested) {
                            manualLoading = false
                            if (loaded == null) {
                                manualFailed = true
                                manualRequested = false
                                AppStatusPillBus.info(
                                    context.getString(R.string.link_preview_manual_load_failed),
                                )
                            }
                        }
                    }
                }
                if (preview == null && !autoLoad) {
                    PublicWebLinkManualTriggerChip(
                        host = target.url.host,
                        loading = manualLoading,
                        failed = manualFailed,
                        onLoad = {
                            if (!manualLoading) {
                                manualFailed = false
                                manualRequested = true
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(
                                start = AppSpacingTokens.Small,
                                top = AppSpacingTokens.ExtraSmall,
                                end = AppSpacingTokens.Small,
                            )
                            .widthIn(max = 440.dp)
                            .fillMaxWidth(),
                    )
                }
                AnimatedVisibility(
                    visible = preview != null,
                    enter = if (reduceMotion) EnterTransition.None else fadeIn() + expandVertically(),
                    exit = ExitTransition.None,
                ) {
                    preview?.let { resolvedPreview ->
                        PublicWebLinkPreviewCard(
                            preview = resolvedPreview,
                            fallbackHost = target.url.host,
                            fallbackUrl = target.url.toString(),
                            rawDestination = target.rawDestination,
                            jumpHint = target.jumpHint,
                            density = density,
                            pageAllowsLoading = pageAllowsLoading,
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .padding(
                                    start = AppSpacingTokens.Small,
                                    top = AppSpacingTokens.ExtraSmall,
                                    end = AppSpacingTokens.Small,
                                )
                                .widthIn(max = 440.dp)
                                .fillMaxWidth(),
                            onClick = { target.link.linkInteractionListener?.onClick(target.link) },
                        )
                    }
                }
            }
        }

        if (hiddenCount > 0) {
            PublicWebLinkOverflowChip(
                hiddenCount = hiddenCount,
                onExpand = { extraLinksExpanded = true },
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(
                        start = AppSpacingTokens.Small,
                        top = AppSpacingTokens.ExtraSmall,
                        end = AppSpacingTokens.Small,
                    )
                    .widthIn(max = 440.dp),
            )
        }
    }
}

@Composable
private fun PublicWebLinkManualTriggerChip(
    host: String,
    loading: Boolean,
    failed: Boolean,
    onLoad: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = when {
        loading -> stringResource(R.string.link_preview_manual_loading, host)
        failed -> stringResource(R.string.link_preview_manual_retry, host)
        else -> stringResource(R.string.link_preview_manual_tap, host)
    }
    AppSurface(
        onClick = onLoad,
        enabled = !loading,
        modifier = modifier,
        shape = AppShapes.container(ContainerLevel.Card),
        color = AppSurfaceTokens.surfaceContainer(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = AppSpacingTokens.Medium,
                    vertical = AppSpacingTokens.Small,
                ),
            horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (loading) {
                AdaptiveLoadingIndicator(modifier = Modifier.size(16.dp))
            } else {
                AppIcon(
                    imageVector = rememberAppLinkIcon(),
                    contentDescription = null,
                    tint = AppContentColors.link(),
                    modifier = Modifier.size(16.dp),
                )
            }
            AppText(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (failed) AppContentColors.secondaryText() else AppContentColors.link(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                tapToCopyEnabled = false,
            )
        }
    }
}

@Composable
private fun PublicWebLinkOverflowChip(
    hiddenCount: Int,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AppSurface(
        onClick = onExpand,
        modifier = modifier,
        shape = AppShapes.container(ContainerLevel.Pill),
        color = AppSurfaceTokens.surfaceContainerHigh(),
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = AppSpacingTokens.Medium,
                vertical = AppSpacingTokens.ExtraSmall,
            ),
            horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.ExtraSmall),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(
                imageVector = rememberAppChevronDownIcon(),
                contentDescription = null,
                tint = AppContentColors.link(),
                modifier = Modifier.size(16.dp),
            )
            AppText(
                text = stringResource(R.string.link_preview_expand_more, hiddenCount),
                style = MaterialTheme.typography.labelMedium,
                color = AppContentColors.link(),
                tapToCopyEnabled = false,
            )
        }
    }
}

@Composable
private fun PublicWebLinkPreviewCard(
    preview: PublicLinkPreview,
    fallbackHost: String,
    fallbackUrl: String,
    rawDestination: String,
    jumpHint: String?,
    density: LinkPreviewDensity,
    pageAllowsLoading: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val darkTheme = com.android.purebilibili.core.ui.isAppInDarkTheme()
    val fallbackSurface = AppSurfaceTokens.surface().toArgb()
    val fallbackText = AppContentColors.primaryText().toArgb()
    val fallbackAccent = AppContentColors.accent().toArgb()
    val fallbackMiuix = com.android.purebilibili.core.theme.LocalAppUiStyle.current == com.android.purebilibili.core.theme.AppUiStyle.MIUIX
    val linkColor = AppContentColors.link()
    val accentColor = if (preview.isLiveActive) AppContentColors.error() else linkColor
    val cardShape = AppShapes.container(ContainerLevel.Card)
    val displayHost = preview.resolvedHost ?: fallbackHost
    val shareUrl = if (preview.kind == PublicLinkPreviewKind.WEB) {
        rawDestination
    } else {
        preview.canonicalUrl?.toString() ?: fallbackUrl
    }
    val canOpenInReader = preview.kind == PublicLinkPreviewKind.WEB && shouldAttemptInstantArticle(rawDestination)
    val useCompact = shouldUseCompactPreviewLayout(density, preview)

    var cardVisible by remember { mutableStateOf(false) }
    var imageFailed by remember(preview.imageUrl) { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var addingWatchLater by remember(preview.videoAid) { mutableStateOf(false) }

    val badgeLabel = resolvePreviewBadgeLabel(preview, canOpenInReader)
    val badgeIcon = resolvePreviewBadgeIcon(preview.kind)
    val openLabel = stringResource(R.string.link_preview_open_cd, badgeLabel)
    val moreLabel = stringResource(R.string.common_more)

    val moreAnchor: @Composable () -> Unit = {
        PublicWebLinkCardMoreAnchor(
            expanded = menuExpanded,
            onToggle = { menuExpanded = true },
            onDismiss = { menuExpanded = false },
            preview = preview,
            canOpenInReader = canOpenInReader,
            addingWatchLater = addingWatchLater,
            onAddWatchLater = { aid ->
                if (addingWatchLater) return@PublicWebLinkCardMoreAnchor
                addingWatchLater = true
                scope.launch {
                    val result = ActionRepository.toggleWatchLater(aid = aid, add = true)
                    addingWatchLater = false
                    result.onSuccess {
                        AppStatusPillBus.success(
                            context.getString(R.string.link_preview_watch_later_added),
                        )
                    }.onFailure { error ->
                        AppStatusPillBus.error(
                            error.message?.takeIf(String::isNotBlank)
                                ?: context.getString(R.string.link_preview_watch_later_failed),
                        )
                    }
                }
            },
            onOpenExternalBrowser = {
                val opened = openExternalWebWithPrivacyFallback(
                    context = context,
                    url = rawDestination,
                    title = preview.title,
                    darkTheme = darkTheme,
                    surfaceColor = fallbackSurface,
                    textColor = fallbackText,
                    accentColor = fallbackAccent,
                    miuix = fallbackMiuix,
                )
                if (!opened) {
                    runCatching { uriHandler.openUri(rawDestination) }.onFailure {
                        AppStatusPillBus.showOrToast(
                            context,
                            context.getString(R.string.w15_web_no_app),
                        )
                    }
                }
            },
            onCopyLink = { copyPreviewLink(context, shareUrl) },
            onShareLink = { sharePreviewLink(context, preview.title, shareUrl) },
        )
    }

    AppSurface(
        modifier = modifier.onVisibilityChanged(minFractionVisible = 0f) { cardVisible = it },
        shape = cardShape,
        color = AppSurfaceTokens.surfaceContainer(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .drawWithContent {
                    drawContent()
                    val railWidth = 3.dp.toPx()
                    val railStart = if (layoutDirection == LayoutDirection.Ltr) 0f else size.width - railWidth
                    drawRect(
                        color = accentColor,
                        topLeft = Offset(railStart, 0f),
                        size = Size(railWidth, size.height),
                    )
                },
        ) {
            val clickableModifier = Modifier
                .fillMaxWidth()
                .appCombinedClickable(
                    onClickLabel = openLabel,
                    onLongClickLabel = moreLabel,
                    role = Role.Button,
                    longPressScene = AppHapticScene.LONG_PRESS,
                    onClick = onClick,
                    onLongClick = { menuExpanded = true },
                )

            if (useCompact) {
                PublicWebLinkCompactBody(
                    preview = preview,
                    badgeLabel = badgeLabel,
                    badgeIcon = badgeIcon,
                    accentColor = accentColor,
                    displayHost = displayHost,
                    jumpHint = jumpHint,
                    imageFailed = imageFailed,
                    loadingAllowed = pageAllowsLoading && cardVisible,
                    onImageError = { imageFailed = true },
                    modifier = clickableModifier,
                    moreAnchor = moreAnchor,
                )
            } else {
                PublicWebLinkStandardBody(
                    preview = preview,
                    badgeLabel = badgeLabel,
                    badgeIcon = badgeIcon,
                    accentColor = accentColor,
                    displayHost = displayHost,
                    jumpHint = jumpHint,
                    imageFailed = imageFailed,
                    loadingAllowed = pageAllowsLoading && cardVisible,
                    onImageError = { imageFailed = true },
                    modifier = clickableModifier,
                    moreAnchor = moreAnchor,
                )
            }
        }
    }
}

@Composable
private fun PublicWebLinkCompactBody(
    preview: PublicLinkPreview,
    badgeLabel: String,
    badgeIcon: ImageVector,
    accentColor: Color,
    displayHost: String,
    jumpHint: String?,
    imageFailed: Boolean,
    loadingAllowed: Boolean,
    onImageError: () -> Unit,
    modifier: Modifier,
    moreAnchor: @Composable () -> Unit,
) {
    Row(
        modifier = modifier.padding(
            start = AppSpacingTokens.Medium,
            top = AppSpacingTokens.Small,
            end = AppSpacingTokens.ExtraSmall,
            bottom = AppSpacingTokens.Small,
        ),
        horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Micro),
        ) {
            PublicWebLinkHeaderRow(
                badgeLabel = badgeLabel,
                badgeIcon = badgeIcon,
                accentColor = accentColor,
                displayHost = displayHost,
                jumpHint = jumpHint,
            )
            AppText(
                text = preview.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                tapToCopyEnabled = false,
            )
            val secondaryLine = preview.metaLine?.takeIf(String::isNotBlank)
                ?: preview.description.takeIf(String::isNotBlank)
            if (secondaryLine != null) {
                AppText(
                    text = secondaryLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    tapToCopyEnabled = false,
                )
            }
        }

        preview.imageUrl?.takeUnless { imageFailed }?.let { image ->
            val imageModifier = if (preview.isAvatarImage) {
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
            } else {
                Modifier
                    .width(88.dp)
                    .height(56.dp)
                    .clip(RoundedCornerShape(8.dp))
            }
            PageAwareAsyncImage(
                model = image.toString(),
                contentDescription = null,
                imageLoader = PublicContentImageLoader.forLinkPreview(LocalContext.current),
                contentScale = ContentScale.Crop,
                loadingAllowed = loadingAllowed,
                onError = { onImageError() },
                modifier = imageModifier,
            )
        }

        moreAnchor()
    }
}

@Composable
private fun PublicWebLinkStandardBody(
    preview: PublicLinkPreview,
    badgeLabel: String,
    badgeIcon: ImageVector,
    accentColor: Color,
    displayHost: String,
    jumpHint: String?,
    imageFailed: Boolean,
    loadingAllowed: Boolean,
    onImageError: () -> Unit,
    modifier: Modifier,
    moreAnchor: @Composable () -> Unit,
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = AppSpacingTokens.Medium,
                    top = AppSpacingTokens.Small,
                    end = AppSpacingTokens.ExtraSmall,
                    bottom = AppSpacingTokens.Small,
                ),
            horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.ExtraSmall),
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .semantics(mergeDescendants = true) {},
                verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.ExtraSmall),
            ) {
                PublicWebLinkHeaderRow(
                    badgeLabel = badgeLabel,
                    badgeIcon = badgeIcon,
                    accentColor = accentColor,
                    displayHost = displayHost,
                    jumpHint = jumpHint,
                )
                AppText(
                    text = preview.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    tapToCopyEnabled = false,
                )
                preview.metaLine?.takeIf(String::isNotBlank)?.let { meta ->
                    AppText(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        tapToCopyEnabled = false,
                    )
                }
                if (preview.description.isNotBlank()) {
                    AppText(
                        text = preview.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        tapToCopyEnabled = false,
                    )
                }
            }
            moreAnchor()
        }
        preview.imageUrl?.takeUnless { imageFailed }?.let { image ->
            PageAwareAsyncImage(
                model = image.toString(),
                contentDescription = null,
                imageLoader = PublicContentImageLoader.forLinkPreview(LocalContext.current),
                contentScale = ContentScale.Crop,
                loadingAllowed = loadingAllowed,
                onError = { onImageError() },
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PublicWebLinkHeaderRow(
    badgeLabel: String,
    badgeIcon: ImageVector,
    accentColor: Color,
    displayHost: String,
    jumpHint: String?,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small),
        verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Micro),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.ExtraSmall),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(
                imageVector = badgeIcon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(14.dp),
            )
            AppText(
                text = badgeLabel,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
                fontWeight = FontWeight.Medium,
                tapToCopyEnabled = false,
            )
        }
        AppText(
            text = displayHost,
            style = MaterialTheme.typography.labelSmall,
            color = AppContentColors.secondaryText(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            tapToCopyEnabled = false,
        )
        if (!jumpHint.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f))
                    .padding(horizontal = 5.dp, vertical = 1.dp),
            ) {
                AppText(
                    text = jumpHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    tapToCopyEnabled = false,
                )
            }
        }
    }
}

@Composable
private fun PublicWebLinkCardMoreAnchor(
    expanded: Boolean,
    onToggle: () -> Unit,
    onDismiss: () -> Unit,
    preview: PublicLinkPreview,
    canOpenInReader: Boolean,
    addingWatchLater: Boolean,
    onAddWatchLater: (Long) -> Unit,
    onOpenExternalBrowser: () -> Unit,
    onCopyLink: () -> Unit,
    onShareLink: () -> Unit,
) {
    Box(contentAlignment = Alignment.TopEnd) {
        AppIconButton(
            onClick = onToggle,
            modifier = Modifier.size(40.dp),
        ) {
            AppIcon(
                imageVector = rememberAppMoreIcon(),
                contentDescription = stringResource(R.string.common_more),
                tint = AppContentColors.secondaryText(),
                modifier = Modifier.size(18.dp),
            )
        }
        AppDropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismiss,
        ) {
            val videoAid = preview.videoAid?.takeIf { preview.kind == PublicLinkPreviewKind.VIDEO && it > 0L }
            if (videoAid != null) {
                AppDropdownMenuItem(
                    text = { AppText(stringResource(R.string.link_preview_action_watch_later), tapToCopyEnabled = false) },
                    enabled = !addingWatchLater,
                    leadingIcon = {
                        AppIcon(
                            imageVector = rememberAppWatchLaterIcon(),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    onClick = {
                        onDismiss()
                        onAddWatchLater(videoAid)
                    },
                )
            }
            if (canOpenInReader) {
                AppDropdownMenuItem(
                    text = { AppText(stringResource(R.string.link_preview_action_open_browser), tapToCopyEnabled = false) },
                    leadingIcon = {
                        AppIcon(
                            imageVector = Icons.Outlined.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    onClick = {
                        onDismiss()
                        onOpenExternalBrowser()
                    },
                )
            }
            AppDropdownMenuItem(
                text = { AppText(stringResource(R.string.link_preview_action_copy_link), tapToCopyEnabled = false) },
                leadingIcon = {
                    AppIcon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
                onClick = {
                    onDismiss()
                    onCopyLink()
                },
            )
            AppDropdownMenuItem(
                text = { AppText(stringResource(R.string.link_preview_action_share_link), tapToCopyEnabled = false) },
                leadingIcon = {
                    AppIcon(
                        imageVector = rememberAppShareIcon(),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
                onClick = {
                    onDismiss()
                    onShareLink()
                },
            )
        }
    }
}

@Composable
private fun resolvePreviewBadgeLabel(
    preview: PublicLinkPreview,
    canOpenInReader: Boolean,
): String = when (preview.kind) {
    PublicLinkPreviewKind.VIDEO -> stringResource(R.string.link_preview_kind_video)
    PublicLinkPreviewKind.LIVE -> if (preview.isLiveActive) {
        stringResource(R.string.link_preview_live_on)
    } else {
        stringResource(R.string.link_preview_kind_live)
    }
    PublicLinkPreviewKind.BANGUMI -> stringResource(R.string.link_preview_kind_bangumi)
    PublicLinkPreviewKind.SPACE -> stringResource(R.string.link_preview_kind_space)
    PublicLinkPreviewKind.ARTICLE -> stringResource(R.string.link_preview_kind_article)
    PublicLinkPreviewKind.ARTICLE_COLLECTION -> stringResource(R.string.link_preview_kind_collection)
    PublicLinkPreviewKind.FAVORITE_FOLDER -> stringResource(R.string.link_preview_kind_favorite)
    PublicLinkPreviewKind.TOY -> stringResource(R.string.link_preview_kind_toy)
    PublicLinkPreviewKind.WEB -> if (canOpenInReader) {
        stringResource(R.string.w15_web_instant_read)
    } else {
        stringResource(R.string.link_preview_card_label)
    }
}

@Composable
private fun resolvePreviewBadgeIcon(kind: PublicLinkPreviewKind): ImageVector = when (kind) {
    PublicLinkPreviewKind.VIDEO -> rememberAppPlayIcon()
    PublicLinkPreviewKind.LIVE, PublicLinkPreviewKind.BANGUMI -> rememberAppTvIcon()
    PublicLinkPreviewKind.SPACE -> Icons.Outlined.PersonOutline
    PublicLinkPreviewKind.ARTICLE, PublicLinkPreviewKind.ARTICLE_COLLECTION -> rememberAppBookmarkIcon()
    PublicLinkPreviewKind.FAVORITE_FOLDER -> rememberAppFolderIcon()
    PublicLinkPreviewKind.WEB, PublicLinkPreviewKind.TOY -> rememberAppLinkIcon()
}

private fun copyPreviewLink(context: Context, url: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.link_preview_card_label), url))
    AppStatusPillBus.info(context.getString(R.string.link_preview_copied_toast))
}

private fun sharePreviewLink(context: Context, title: String, url: String) {
    val shareText = if (title.isNotBlank()) "$title\n$url" else url
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, context.getString(R.string.link_preview_action_share_link)))
    }.onFailure {
        AppStatusPillBus.showOrToast(context, context.getString(R.string.external_link_unavailable))
    }
}
