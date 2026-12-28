package com.android.purebilibili.feature.web

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import com.android.purebilibili.app.StatusBarScrollableContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.purebilibili.core.plugin.feed.FeedBlock
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppScaffold
import androidx.compose.ui.graphics.toArgb
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.isAppInDarkTheme
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.AppTopBar
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppDropdownMenu
import com.android.purebilibili.core.ui.components.AppDropdownMenuItem
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.android.purebilibili.core.ui.rememberAppMoreIcon
import com.android.purebilibili.core.ui.rememberAppShareIcon
import com.android.purebilibili.feature.dynamic.components.ImagePreviewDialog
import com.android.purebilibili.feature.home.subscription.FeedReadingBlock
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.ui.AppStatusPillBus

@Composable
internal fun InstantArticleScreen(
    url: String,
    initialTitle: String,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    onOpenLink: (String) -> Unit,
    onNativeRedirect: (String) -> Unit,
    onFallbackToBrowser: ((url: String, title: String) -> Unit)? = null,
) {
    val model: InstantArticleViewModel = viewModel(key = "instant-article:$url")
    val state by model.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val darkTheme = isAppInDarkTheme()
    val surfaceColor = AppSurfaceTokens.surface().toArgb()
    val textColor = AppContentColors.primaryText().toArgb()
    val accentColor = AppContentColors.accent().toArgb()
    val isMiuix = LocalAppUiStyle.current == AppUiStyle.MIUIX

    val openInPrivacyFallback: (String, String) -> Unit = { targetUrl, targetTitle ->
        val opened = openExternalWebWithPrivacyFallback(
            context = context,
            url = targetUrl,
            title = targetTitle.ifBlank { initialTitle },
            darkTheme = darkTheme,
            surfaceColor = surfaceColor,
            textColor = textColor,
            accentColor = accentColor,
            miuix = isMiuix,
        )
        if (!opened) {
            runCatching { uriHandler.openUri(targetUrl) }.onFailure {
                AppStatusPillBus.showOrToast(context, context.getString(R.string.w15_web_no_app))
            }
        }
    }

    LaunchedEffect(url, model) { model.load(url) }
    LaunchedEffect(state) {
        when (val current = state) {
            is InstantArticleUiState.NativeRedirect -> onNativeRedirect(current.url)
            is InstantArticleUiState.FallbackToBrowser -> {
                val resolvedTitle = current.title.ifBlank { initialTitle }
                if (onFallbackToBrowser != null) {
                    onFallbackToBrowser(current.url, resolvedTitle)
                } else {
                    openInPrivacyFallback(current.url, resolvedTitle)
                    onBack()
                }
            }
            else -> Unit
        }
    }
    InstantArticleContent(
        state = state,
        sourceUrl = url,
        initialTitle = initialTitle,
        modifier = modifier,
        onBack = onBack,
        onRetry = { model.load(url, force = true) },
        onOpenLink = onOpenLink,
        onOpenOriginal = {
            val original = when (val current = state) {
                is InstantArticleUiState.Content -> current.url
                is InstantArticleUiState.FallbackToBrowser -> current.url
                else -> url
            }
            val title = (state as? InstantArticleUiState.Content)?.title.orEmpty()
            openInPrivacyFallback(original, title)
        },
        onCopyLink = {
            val targetUrl = when (val current = state) {
                is InstantArticleUiState.Content -> current.url
                is InstantArticleUiState.FallbackToBrowser -> current.url
                else -> url
            }
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            if (clipboard != null) {
                clipboard.setPrimaryClip(
                    ClipData.newPlainText(context.getString(R.string.w15_web_instant_read), targetUrl),
                )
                AppStatusPillBus.info(context.getString(R.string.link_preview_copied_toast))
            }
        },
        onShareLink = {
            val contentState = state as? InstantArticleUiState.Content
            val targetUrl = contentState?.url ?: url
            val shareTitle = contentState?.title?.ifBlank { initialTitle } ?: initialTitle
            val shareText = if (shareTitle.isNotBlank()) "$shareTitle\n$targetUrl" else targetUrl
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, shareText)
            }
            runCatching {
                context.startActivity(
                    Intent.createChooser(intent, context.getString(R.string.link_preview_action_share_link)),
                )
            }.onFailure {
                AppStatusPillBus.showOrToast(context, context.getString(R.string.external_link_unavailable))
            }
        },
    )
}

private data class InstantArticleImageRequest(
    val images: List<String>,
    val index: Int,
    val rect: Rect?,
    val rects: Map<Int, Rect>,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun InstantArticleContent(
    state: InstantArticleUiState,
    sourceUrl: String,
    initialTitle: String,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onOpenLink: (String) -> Unit,
    onOpenOriginal: () -> Unit,
    onCopyLink: () -> Unit,
    onShareLink: () -> Unit,
) {
    val content = state as? InstantArticleUiState.Content
    val imageUrls = remember(content) {
        content?.blocks?.filterIsInstance<FeedBlock.Image>()?.map { it.url }?.distinct().orEmpty()
    }
    val imageCoords = remember(content) { mutableMapOf<Int, androidx.compose.ui.layout.LayoutCoordinates>() }
    var imageRequest by remember(content) { mutableStateOf<InstantArticleImageRequest?>(null) }
    var textScale by rememberSaveable { mutableFloatStateOf(1f) }
    var menuExpanded by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    StatusBarScrollableContent(listState, enabled = content != null && imageRequest == null)

    AppScaffold(
        modifier = modifier,
        topBar = {
            AppTopBar(
                title = stringResource(R.string.w15_web_instant_read),
                navigationIcon = {
                    AppIconButton(onClick = onBack) {
                        AppIcon(rememberAppBackIcon(), contentDescription = stringResource(R.string.w15_back))
                    }
                },
                actions = {
                    AppTextButton(onClick = onOpenOriginal) { AppText(stringResource(R.string.w15_web_open_orig)) }
                    Box {
                        AppIconButton(onClick = { menuExpanded = true }) {
                            AppIcon(
                                rememberAppMoreIcon(),
                                contentDescription = stringResource(R.string.common_more),
                            )
                        }
                        AppDropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                        ) {
                            val nextScaleLabel = when {
                                textScale < 0.95f -> stringResource(R.string.instant_article_text_scale_standard)
                                textScale > 1.05f -> stringResource(R.string.instant_article_text_scale_small)
                                else -> stringResource(R.string.instant_article_text_scale_large)
                            }
                            AppDropdownMenuItem(
                                text = { AppText(nextScaleLabel, tapToCopyEnabled = false) },
                                leadingIcon = {
                                    AppIcon(
                                        Icons.Outlined.Tune,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    textScale = when {
                                        textScale < 0.95f -> 1f
                                        textScale > 1.05f -> 0.9f
                                        else -> 1.15f
                                    }
                                },
                            )
                            AppDropdownMenuItem(
                                text = { AppText(stringResource(R.string.link_preview_action_copy_link), tapToCopyEnabled = false) },
                                leadingIcon = {
                                    AppIcon(
                                        Icons.Outlined.ContentCopy,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onCopyLink()
                                },
                            )
                            AppDropdownMenuItem(
                                text = { AppText(stringResource(R.string.link_preview_action_share_link), tapToCopyEnabled = false) },
                                leadingIcon = {
                                    AppIcon(
                                        rememberAppShareIcon(),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onShareLink()
                                },
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        when (state) {
            InstantArticleUiState.Loading,
            is InstantArticleUiState.NativeRedirect,
            is InstantArticleUiState.FallbackToBrowser -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(horizontal = 20.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (initialTitle.isNotBlank()) {
                        Column(
                            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AppText(
                                text = initialTitle,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val host = remember(sourceUrl) {
                                runCatching { java.net.URI(sourceUrl).host }.getOrNull().orEmpty()
                            }
                            if (host.isNotBlank()) {
                                AppText(
                                    text = host,
                                    color = AppContentColors.secondaryText(),
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        AdaptiveLoadingIndicator()
                    }
                }
            }
            is InstantArticleUiState.Unavailable -> Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            ) {
                AppText(state.message)
                AppText(
                    stringResource(R.string.w15_web_retry_or_orig),
                    color = AppContentColors.secondaryText(),
                )
                AppButton(onClick = onOpenOriginal) {
                    AppText(stringResource(R.string.w15_web_open_orig), tapToCopyEnabled = false)
                }
                AppOutlinedButton(onClick = onCopyLink) {
                    AppText(stringResource(R.string.link_preview_action_copy_link), tapToCopyEnabled = false)
                }
                AppTextButton(onClick = onRetry) { AppText(stringResource(R.string.w15_retry_load)) }
            }
            is InstantArticleUiState.Content -> LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    Column(
                        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppText(
                            state.title.ifBlank { initialTitle }.ifBlank { stringResource(R.string.w15_web_body_fallback) },
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        AppText(
                            listOf(state.author, runCatching { java.net.URI(state.url).host }.getOrNull().orEmpty())
                                .filter { it.isNotBlank() }.joinToString(" · "),
                            color = AppContentColors.secondaryText(),
                        )
                    }
                }
                itemsIndexed(
                    items = state.blocks,
                    key = { index, block -> "${block::class.simpleName}_$index" },
                    contentType = { _, block -> block::class },
                ) { _, block ->
                    FeedReadingBlock(
                        block = block,
                        textScale = textScale,
                        imageUrls = imageUrls,
                        imageSourceCoords = imageCoords,
                        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                        onOpenUrl = onOpenLink,
                        onOpenImages = { images, index, rect, rects ->
                            imageRequest = InstantArticleImageRequest(images, index, rect, rects)
                        },
                    )
                }
            }
        }
    }
    imageRequest?.let { request ->
        ImagePreviewDialog(
            images = request.images,
            publicContent = true,
            initialIndex = request.index,
            sourceRect = request.rect,
            sourceRects = request.rects,
            sourceCornerRadiusDp = 12f,
            onDismiss = { imageRequest = null },
        )
    }
}
