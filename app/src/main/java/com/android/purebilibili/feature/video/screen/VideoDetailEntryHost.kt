package com.android.purebilibili.feature.video.screen

import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.components.rememberContentImageDimFilter
import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.exoplayer.ExoPlayer
import coil3.BitmapImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.android.purebilibili.core.lifecycle.PendingResource
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.TabletCommentPanelWidthPreset
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.LocalHideGlobalStatusBar
import com.android.purebilibili.core.ui.components.suppressGlobalImagePlaceholder
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import com.android.purebilibili.core.util.LocalWindowSizeClass
import com.android.purebilibili.feature.video.VideoDetailEntryCover
import com.android.purebilibili.feature.video.state.prepareVideoDetailPlayer
import com.android.purebilibili.feature.video.ui.overlay.rememberVideoDetailOpeningCoverImage
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import com.android.purebilibili.core.cooldown.PlaybackCooldownManager
import com.android.purebilibili.core.cooldown.CooldownStatus
import com.android.purebilibili.data.repository.SharedContentRepository
import kotlinx.coroutines.flow.first

/** 与播放器构造并行，只使用账号隔离的详情缓存。正式播放仍独立确认分 P 和权限。 */
internal fun startVideoEntryMetadata(scope: CoroutineScope, bvid: String, cid: Long): Job? {
    if (!bvid.startsWith("BV")) return null
    val account = com.android.purebilibili.core.store.TokenManager.accountIdentity.value
    return scope.launch(Dispatchers.IO) {
        if (account == com.android.purebilibili.core.store.TokenManager.accountIdentity.value &&
            PlaybackCooldownManager.getCooldownStatus(bvid) is CooldownStatus.Ready
        ) {
            SharedContentRepository.detail(bvid, requestedCid = cid)
        }
    }
}

internal class PreparedVideoEntry(
    val player: PendingResource<ExoPlayer>,
    private val metadata: Job?,
) {
    fun dispose() {
        metadata?.cancel()
        player.dispose()
    }
}

internal fun shouldShowVideoDetailOpeningPreview(
    hasMountedStateHolder: Boolean,
    reuseAtEntry: Boolean,
    hasPreparedPlayer: Boolean,
): Boolean = !hasMountedStateHolder && !reuseAtEntry && !hasPreparedPlayer

internal fun shouldSkipVideoDetailEntryPlayerPrepare(
    hasMountedStateHolder: Boolean,
    reuseAtEntry: Boolean,
): Boolean = hasMountedStateHolder || reuseAtEntry

/** 详情接管前由入场协程持有新实例；返回或切走当前路由时释放尚未交接的实例。 */
@Composable
internal fun rememberVideoDetailEntryPlayer(
    context: Context,
    bvid: String,
    cid: Long,
    preparedPlayer: PendingResource<ExoPlayer>?,
    reuseAtEntry: Boolean,
    canPrepare: Boolean,
): PendingResource<ExoPlayer>? {
    val entryPlayer = remember(context, bvid, cid) {
        mutableStateOf(preparedPlayer?.takeIf { it.isAvailable })
    }
    val prepareAllowed = rememberUpdatedState(canPrepare)
    LaunchedEffect(entryPlayer, reuseAtEntry) {
        if (reuseAtEntry || entryPlayer.value != null) return@LaunchedEffect
        snapshotFlow { prepareAllowed.value }.first { it }
        startVideoEntryMetadata(this, bvid, cid)
        val pending = prepareVideoDetailPlayer(context)
        try {
            // 构造期间页面可能已被覆盖，等会话重新可用再创建完整详情。
            if (!prepareAllowed.value) snapshotFlow { prepareAllowed.value }.first { it }
            entryPlayer.value = pending
            awaitCancellation()
        } finally {
            pending.dispose()
        }
    }
    return entryPlayer.value
}

@Composable
internal fun rememberVideoDetailHorizontalAdaptation(context: Context): State<Boolean> {
    val windowSizeClass = LocalWindowSizeClass.current
    val display = LocalAppWindowAdaptiveInfo.current.displayContext
    return remember(context) {
        SettingsManager.getHorizontalAdaptationEnabled(context)
    }.collectAsStateWithLifecycle(
        initialValue = windowSizeClass.isTabletDevice || display.isKnownFoldableDevice,
    )
}

@Composable
internal fun rememberTabletCommentPanelWidthPreset(context: Context): State<TabletCommentPanelWidthPreset> =
    remember(context) {
        SettingsManager.getTabletCommentPanelWidthPreset(context)
    }.collectAsStateWithLifecycle(initialValue = TabletCommentPanelWidthPreset.STANDARD)

/** 播放器准备期间只绘制来源封面，玻璃与原生详情共用入场占位。 */
@Composable
internal fun VideoDetailOpeningPreview(
    entryCover: VideoDetailEntryCover,
    coverUrl: String,
    isVertical: Boolean,
    fullscreen: Boolean,
    horizontalAdaptationEnabled: Boolean,
    directPortraitEntry: Boolean,
) {
    val openingCover = rememberVideoDetailOpeningCoverImage(entryCover.bvid)
    val display = LocalAppWindowAdaptiveInfo.current.displayContext
    BoxWithConstraints(Modifier.fillMaxSize().background(AppSurfaceTokens.background())) {
        val width = maxWidth
        val height = maxHeight
        val useLargeLayout = !fullscreen && shouldUseLargeScreenVideoLayout(
            windowWidthDp = width.value,
            windowHeightDp = height.value,
            horizontalAdaptationEnabled = horizontalAdaptationEnabled,
            isFoldableCoverWindow = display.isFoldableCoverWindow,
        )
        val metrics = if (useLargeLayout) {
            resolveLargeScreenVideoMetrics(
                windowWidthDp = width.value,
                windowHeightDp = height.value,
                isVerticalVideo = isVertical,
                enableVerticalExpand = true,
                commentWidthPreset = rememberTabletCommentPanelWidthPreset(LocalContext.current).value,
            )
        } else null
        val insets = if (fullscreen || metrics != null || LocalHideGlobalStatusBar.current) 0.dp else maxOf(
            WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding(),
            WindowInsets.displayCutout.asPaddingValues().calculateTopPadding(),
        )
        val coverWidth = metrics?.playerWidthDp?.dp ?: width
        val usePortraitInline = shouldUseOfficialInlinePortraitDetailExperience(
            useTabletLayout = useLargeLayout,
            isVerticalVideo = isVertical,
            portraitExperienceEnabled = shouldEnablePortraitExperience(),
            directPortraitEntry = directPortraitEntry,
        )
        val coverHeight = when {
            fullscreen -> height
            metrics != null -> metrics.playerHeightDp.dp
            usePortraitInline -> resolvePortraitInlinePlayerLayoutSpec(
                screenWidthDp = width.value,
                screenHeightDp = height.value,
                isCollapsed = false,
                isFoldableCoverWindow = display.isFoldableCoverWindow,
            ).heightDp.dp
            else -> resolvePhoneInlineVideoViewportHeightDp(
                width.value, height.value, display.isFoldableCoverWindow,
            ).dp
        }
        val start = if (metrics?.mode == LargeScreenVideoLayoutMode.VerticalThreePane) {
            width - coverWidth - metrics.sidePaneWidthDp.dp
        } else 0.dp
        Box(
            Modifier
                .align(Alignment.TopStart)
                .offset(x = start)
                .width(coverWidth)
                .background(Color.Black)
                .padding(top = insets)
                .height(coverHeight)
                .onPlaced {
                    entryCover.defaultInlinePreviewPlaced = !fullscreen && metrics == null && !usePortraitInline
                },
        ) {
            if (openingCover != null) {
                Image(openingCover.painter, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else if (coverUrl.isNotBlank()) {
                val context = LocalContext.current
                val request = remember(context, coverUrl) {
                    ImageRequest.Builder(context)
                        .data(FormatUtils.fixImageUrl(coverUrl))
                        .suppressGlobalImagePlaceholder()
                        .crossfade(false)
                        .build()
                }
                PageAwareAsyncImage(
                    colorFilter = rememberContentImageDimFilter(),
                    model = request,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    onSuccess = { success ->
                        (success.result.image as? BitmapImage)?.let(entryCover::retainPreview)
                    },
                )
            }
        }
    }
}
