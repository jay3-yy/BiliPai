package com.android.purebilibili.feature.web

import com.android.purebilibili.app.StatusBarScrollableContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.purebilibili.core.plugin.feed.FeedBlock
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppScaffold
import com.android.purebilibili.core.ui.AppTopBar
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.rememberAppBackIcon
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
) {
    val model: InstantArticleViewModel = viewModel(key = "instant-article:$url")
    val state by model.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    LaunchedEffect(url, model) { model.load(url) }
    LaunchedEffect(state) {
        (state as? InstantArticleUiState.NativeRedirect)?.let { onNativeRedirect(it.url) }
    }
    InstantArticleContent(
        state = state,
        initialTitle = initialTitle,
        modifier = modifier,
        onBack = onBack,
        onRetry = { model.load(url, force = true) },
        onOpenLink = onOpenLink,
        onOpenOriginal = {
            val original = (state as? InstantArticleUiState.Content)?.url ?: url
            runCatching { uriHandler.openUri(original) }.onFailure {
                AppStatusPillBus.showOrToast(context, context.getString(R.string.w15_web_no_app))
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
    initialTitle: String,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onOpenLink: (String) -> Unit,
    onOpenOriginal: () -> Unit,
) {
    val content = state as? InstantArticleUiState.Content
    val imageUrls = remember(content) {
        content?.blocks?.filterIsInstance<FeedBlock.Image>()?.map { it.url }?.distinct().orEmpty()
    }
    val imageCoords = remember(content) { mutableMapOf<Int, androidx.compose.ui.layout.LayoutCoordinates>() }
    var imageRequest by remember(content) { mutableStateOf<InstantArticleImageRequest?>(null) }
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
                },
            )
        },
    ) { padding ->
        when (state) {
            InstantArticleUiState.Loading, is InstantArticleUiState.NativeRedirect -> Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) { AdaptiveLoadingIndicator() }
            is InstantArticleUiState.Unavailable -> Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            ) {
                AppText(state.message)
                AppText(
                    stringResource(R.string.w15_web_retry_or_orig),
                    color = AppContentColors.secondaryText(),
                )
                AppTextButton(onClick = onRetry) { AppText(stringResource(R.string.w15_retry_load)) }
                AppTextButton(onClick = onOpenOriginal) { AppText(stringResource(R.string.w15_web_open_orig)) }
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
                        textScale = 1f,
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
