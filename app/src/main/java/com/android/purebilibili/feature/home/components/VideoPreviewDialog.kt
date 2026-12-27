package com.android.purebilibili.feature.home.components

import com.android.purebilibili.feature.plugin.FeedVideoStatusBadges
import com.android.purebilibili.core.plugin.bpx.BpxActionTarget
import com.android.purebilibili.feature.plugin.bpx.rememberBpxMenu
import com.android.purebilibili.core.plugin.bpx.cardActionContext
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.store.RecommendationBlockField
import com.android.purebilibili.feature.home.actionLabel
import com.android.purebilibili.feature.home.prefill
import com.android.purebilibili.feature.home.components.BlockCreatorMode
import com.android.purebilibili.core.player.withAppVideoDecoderDiagnostics
import com.android.purebilibili.core.player.withAppVideoDecoderPreference
import com.android.purebilibili.core.player.withDynamicScheduling
import com.android.purebilibili.feature.video.state.withCompactPreviewLoadControl

import com.android.purebilibili.core.ui.AppContentColors

import coil3.request.crossfade
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator

import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.AppChromeSizeTokens

import com.android.purebilibili.core.ui.MediaContrastPalette

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.ui.components.AppText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.request.ImageRequest
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.AppDialogBackState
import com.android.purebilibili.core.ui.AppDialogPredictiveBackHandler
import com.android.purebilibili.core.ui.AppRichHapticPattern
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.ProvideOuterCornerRadius
import com.android.purebilibili.core.ui.adaptive.appHighFrameRateHint
import com.android.purebilibili.core.ui.appDialogBackMotion
import com.android.purebilibili.core.ui.appDirectionalHairlineBorder
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import com.android.purebilibili.core.ui.rememberRichHapticFeedback
import com.android.purebilibili.core.ui.rememberAppClearIcon
import com.android.purebilibili.core.ui.rememberAppPhotoIcon
import com.android.purebilibili.core.ui.rememberAppPlayIcon
import com.android.purebilibili.core.ui.rememberAppShareIcon
import com.android.purebilibili.core.ui.rememberAppVisibilityOffIcon
import com.android.purebilibili.core.ui.rememberAppWatchLaterIcon
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.LocalBottomBarContentPadding
import com.android.purebilibili.core.ui.NowPlayingBarOverlayAvoidancePadding
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.rememberNowPlayingBarOverlayVisible
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.data.model.response.VideoItem
import androidx.compose.material.icons.Icons
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.util.HapticType
import com.android.purebilibili.core.util.rememberHapticFeedback
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.media3.common.Player

import androidx.compose.material.icons.rounded.Fullscreen
import com.android.purebilibili.core.ui.blur.unifiedBlur
import com.android.purebilibili.core.ui.blur.shouldAllowRenderEffectBackedHazeEffect
import com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.blur.blur
import androidx.compose.ui.zIndex

internal fun shouldEnableSaveCoverAction(coverUrl: String): Boolean = coverUrl.isNotBlank()

internal fun shouldShowBlockCreatorAction(creatorMid: Long): Boolean = creatorMid > 0L

/** 屏蔽账号动作模式：仅本地生效，或本地保存并同时调用 B 站拉黑。 */
enum class BlockCreatorMode { LOCAL_ONLY, LOCAL_AND_REMOTE }

/**
 * iOS 3D Touch style Preview Dialog
 */
@Composable
fun VideoPreviewDialog(
    video: VideoItem,
    onDismiss: () -> Unit,
    onWatchLater: () -> Unit,
    onShare: () -> Unit,
    onSaveCover: (() -> Unit)? = null,
    onDownloadVideo: (() -> Unit)? = null,
    onStartBatchDownload: (() -> Unit)? = null,
    onPlay: () -> Unit, // Navigate to Full Screen
    onNotInterested: (() -> Unit)? = null,
    isNotInterestedDissolving: Boolean = false,
    onNotInterestedDissolveComplete: () -> Unit = {},
    keepOpenDuringNotInterestedDissolve: Boolean = false,
    onBlockCreator: ((BlockCreatorMode) -> Unit)? = null,
    onGetPreviewUrl: suspend (String, Long) -> String? = { _, _ -> null }, // [New] Fetch Url
    hazeState: dev.chrisbanes.haze.HazeState? = null,
    miuixBackdrop: Backdrop? = null,
    backgroundBlurEnabled: Boolean = true,
    modifier: Modifier = Modifier,
    onRecommendationBlock: ((RecommendationBlockField) -> Unit)? = null,
    onZoneBlock: (() -> Unit)? = null,
    onTagBlock: (() -> Unit)? = null,
) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    val haptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.VIDEO_ACTIONS)
    val menuRichHaptic = rememberRichHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.MENUS)
    val uiStyle = LocalAppUiStyle.current
    val reducedMotion = LocalSystemReduceMotion.current || !LocalComponentMotionEnabled.current
    val peekSession = LocalVideoPreviewPeekSession.current
    val liftProgress = remember(video.bvid) { Animatable(if (reducedMotion) 1f else 0f) }
    val targetCardBoundsRef = remember(video.bvid) { arrayOfNulls<Rect>(1) }
    val previewBackState = remember(video.bvid) { AppDialogBackState() }
    val menuAnchors = remember(video.bvid) { LinkedHashMap<String, PreviewMenuAnchor>() }
    var hoveredMenuId by remember(video.bvid) { mutableStateOf<String?>(null) }
    val latestMenuRichHaptic by androidx.compose.runtime.rememberUpdatedState(menuRichHaptic)
    LaunchedEffect(video.bvid, reducedMotion, uiStyle) {
        if (reducedMotion) {
            liftProgress.snapTo(1f)
        } else {
            liftProgress.animateTo(
                targetValue = 1f,
                animationSpec = AppMotionTokens.resolveSpatialEmphasizedSpec(uiStyle, visibilityThreshold = 0.001f),
            )
        }
    }
    LaunchedEffect(peekSession, video.bvid) {
        val session = peekSession ?: return@LaunchedEffect
        snapshotFlow { session.activePointerRootOffset }.collect { pointerOffset ->
            val liveTargets = menuAnchors.values.mapNotNull { anchor ->
                val coords = anchor.coordinates?.takeIf { it.isAttached } ?: return@mapNotNull null
                VideoPreviewMenuHitTarget(
                    id = anchor.id,
                    boundsInRoot = coords.boundsInRoot(),
                    onTrigger = anchor.onTrigger,
                )
            }
            val nextHovered = resolveVideoPreviewHoveredItemId(
                pointerRootOffset = pointerOffset,
                targets = liveTargets,
            )
            if (nextHovered != hoveredMenuId) {
                hoveredMenuId = nextHovered
                if (nextHovered != null) {
                    latestMenuRichHaptic(AppRichHapticPattern.MENU_TICK)
                }
            }
        }
    }
    LaunchedEffect(peekSession, video.bvid) {
        val session = peekSession ?: return@LaunchedEffect
        var lastHandledSeq = session.releaseRequestSeq
        snapshotFlow { session.releaseRequestSeq }.collect { seq ->
            if (seq == lastHandledSeq) return@collect
            lastHandledSeq = seq
            val activeHovered = hoveredMenuId
            val wasSlideSelect = session.lastReleaseWasSlideSelect
            hoveredMenuId = null
            session.clearPointer()
            when (resolveVideoPreviewReleaseOutcome(activeHovered, isSlideSelectGesture = wasSlideSelect)) {
                VideoPreviewReleaseOutcome.TRIGGER_HOVERED -> {
                    menuAnchors[activeHovered]?.onTrigger?.invoke()
                }
                VideoPreviewReleaseOutcome.KEEP_OPEN -> Unit
            }
        }
    }
    val context = LocalContext.current
    val clearIcon = rememberAppClearIcon()
    val photoIcon = rememberAppPhotoIcon()
    val playIcon = rememberAppPlayIcon()
    val shareIcon = rememberAppShareIcon()
    val blockCreatorIcon = rememberAppVisibilityOffIcon()
    val watchLaterIcon = rememberAppWatchLaterIcon()
    val downloadIcon = com.android.purebilibili.core.ui.rememberAppDownloadIcon()
    val batchDownloadIcon = com.android.purebilibili.core.ui.rememberAppCollectionIcon()
    val safeDrawingPadding = WindowInsets.safeDrawing.asPaddingValues()
    val bottomBarPadding = maxOf(
        LocalBottomBarContentPadding.current,
        safeDrawingPadding.calculateBottomPadding(),
    )
    // LocalBottomBarContentPadding 已统一包含悬浮播放条避让高度。
    val nowPlayingPadding = AppSpacingTokens.None
    val allowBackgroundBlur = backgroundBlurEnabled &&
        shouldAllowRenderEffectBackedHazeEffect(android.os.Build.VERSION.SDK_INT) &&
        !isLowBlurBudgetForced()
    val backgroundBlurRadiusPx = with(LocalDensity.current) { 24.dp.toPx() }
    val backgroundBlurModifier = when {
        allowBackgroundBlur && miuixBackdrop != null -> remember(miuixBackdrop, backgroundBlurRadiusPx) {
            Modifier.drawBackdrop(
                backdrop = miuixBackdrop,
                shape = { RectangleShape },
                effects = { blur(backgroundBlurRadiusPx, backgroundBlurRadiusPx) },
            )
        }
        allowBackgroundBlur && hazeState != null -> Modifier.unifiedBlur(hazeState = hazeState)
        else -> Modifier
    }

    // Playback State
    var isPlaying by remember(video.bvid, video.cid) { androidx.compose.runtime.mutableStateOf(false) }
    var videoUrl by remember(video.bvid, video.cid) { androidx.compose.runtime.mutableStateOf<String?>(null) }
    var isLoading by remember(video.bvid, video.cid) { androidx.compose.runtime.mutableStateOf(false) }
    val currentGetPreviewUrl by androidx.compose.runtime.rememberUpdatedState(onGetPreviewUrl)
    val previewWorkActive = com.android.purebilibili.core.ui.rememberVisualWorkActive()

    // Fetch URL when isPlaying becomes true
    androidx.compose.runtime.LaunchedEffect(video.bvid, video.cid, isPlaying, previewWorkActive) {
        if (!isPlaying || !previewWorkActive) {
            isLoading = false
        } else if (videoUrl == null) {
            isLoading = true
            try {
                videoUrl = kotlinx.coroutines.withTimeoutOrNull(12_000L) {
                    currentGetPreviewUrl(video.bvid, video.cid)
                }
                if (videoUrl.isNullOrBlank()) {
                    isLoading = false
                    isPlaying = false
                    com.android.purebilibili.core.ui.AppStatusPillBus.info(context.getString(R.string.preview_unavailable_toast))
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                isLoading = false
                isPlaying = false
                com.android.purebilibili.core.ui.AppStatusPillBus.error(context.getString(R.string.preview_load_failed_toast))
            }
        }
    }

    // 同窗预测返回：绑定当前导航作用域，左右边缘轻滑实时回缩预览卡片；正在播放预览时先停播再退出。
    val extensions = if (video.bvid.isNotBlank() && !isNotInterestedDissolving) {
        rememberBpxMenu(BpxActionTarget.CARD, video.bvid to video.cid, onDismiss) { video.cardActionContext() }
    } else null
    AppDialogPredictiveBackHandler(
        state = previewBackState,
        enabled = !isNotInterestedDissolving && extensions?.showing != true,
        windowScoped = false,
        onBackCompleted = {
            if (!isNotInterestedDissolving) {
                if (isPlaying) {
                    isPlaying = false
                } else {
                    onDismiss()
                }
            }
        },
    )

    val cardCornerDp = AppShapes.containerCornerDp(ContainerLevel.Card)
    val cardShape = AppShapes.container(ContainerLevel.Card)
    val highFrameRateActive by remember(liftProgress, previewBackState) {
        derivedStateOf { liftProgress.isRunning || previewBackState.progress > 0f }
    }

    Box(
        modifier = modifier
            .clickable(
                enabled = !isNotInterestedDissolving,
                interactionSource = null,
                indication = null,
                onClick = { onDismiss() } // Always dismiss on background click
            ),
        contentAlignment = Alignment.Center
    ) {
        // Sample only the sibling feed source. The foreground menu/player stays sharp,
        // and the scrim is drawn over the blurred background rather than underneath it.
        Box(
            Modifier.matchParentSize()
                .then(backgroundBlurModifier)
                .graphicsLayer {
                    val backFactor = 1f - previewBackState.progress
                    alpha = (liftProgress.value * backFactor).coerceIn(0f, 1f)
                }
                .background(MediaContrastPalette.Scrim.copy(alpha = 0.6f))
        )
        com.android.purebilibili.core.ui.animation.MaybeDissolvableVideoCard(
            isDissolving = isNotInterestedDissolving,
            onDissolveComplete = onNotInterestedDissolveComplete,
            cardId = "preview-not-interested-${video.bvid}",
            preset = com.android.purebilibili.core.ui.animation.DissolveAnimationPreset.TELEGRAM_FAST,
            collapseAfterDissolve = false,
            publishGlobalDissolveState = false,
            modifier = Modifier
                .padding(
                    start = AppSpacingTokens.Small,
                    top = safeDrawingPadding.calculateTopPadding() + AppSpacingTokens.Small,
                    end = AppSpacingTokens.Small,
                    bottom = bottomBarPadding + nowPlayingPadding + AppSpacingTokens.Small,
                )
                .width(AppSpacingTokens.TripleExtraLarge * 6 + AppSpacingTokens.Medium)
                .onGloballyPositioned { coords ->
                    if (coords.isAttached && targetCardBoundsRef[0] == null) {
                        targetCardBoundsRef[0] = coords.boundsInRoot()
                    }
                }
                .graphicsLayer {
                    val transform = resolveVideoPreviewLiftTransform(
                        progress = liftProgress.value,
                        sourceBoundsInRoot = peekSession?.sourceBoundsInRoot,
                        targetBoundsInRoot = targetCardBoundsRef[0],
                    )
                    translationX = transform.translationX
                    translationY = transform.translationY
                    scaleX = transform.scaleX
                    scaleY = transform.scaleY
                    alpha = liftProgress.value.coerceIn(0f, 1f)
                }
                .appHighFrameRateHint(active = highFrameRateActive, reducedMotion = reducedMotion)
                .appDialogBackMotion(state = previewBackState) { previewBackState.progress },
        ) {
            ProvideOuterCornerRadius(cardCornerDp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    // Remove padding between items by putting them in one Surface
                    .clip(cardShape)
                    .appDirectionalHairlineBorder(shape = cardShape)
                    .clickable(enabled = false) {}, // Prevent clicks from passing through to background
                horizontalAlignment = Alignment.CenterHorizontally
            ) {

                AppSurface(
                    color = AppSurfaceTokens.cardContainer(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                            // 1. Media Area (Cover or Player)
                            val previewCoverAspectRatio = com.android.purebilibili.core.ui.videoCardCoverAspectRatio()
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(previewCoverAspectRatio)
                                    .background(MediaContrastPalette.Scrim)
                                    .clickable { // Toggle Play/Pause
                                        haptic(HapticType.MEDIUM)
                                        isPlaying = !isPlaying
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                // Cover Image (Always visible as background or placeholder)
                                PageAwareAsyncImage(
                                    model = ImageRequest.Builder(LocalContext.current)
                                        .data(FormatUtils.fixImageUrl(video.pic))
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = com.android.purebilibili.feature.home.resolveHomeFeedCoverContentScale(previewCoverAspectRatio)
                                )
                                // Video Player (Visible when playing)
                                if (isPlaying) {
                                    videoUrl?.let { url ->
                                        DisposableVideoPlayer(
                                            url = url,
                                            onLoadingChanged = { isLoading = it },
                                            onPlaybackError = {
                                                videoUrl = null
                                                isLoading = false
                                                isPlaying = false
                                                com.android.purebilibili.core.ui.AppStatusPillBus.error(context.getString(R.string.preview_playback_failed_toast))
                                            },
                                        )
                                    }

                                    // Loading Indicator
                                    if (isLoading) {
                                        AdaptiveLoadingIndicator(
                                            color = MediaContrastPalette.Foreground,
                                            size = AppSpacingTokens.DoubleExtraLarge - AppSpacingTokens.Micro,
                                        )
                                    }
                                } else {
                                    // Play Icon Overlay (Hint that it's clickable)
                                    AppIcon(
                                        imageVector = playIcon,
                                        contentDescription = stringResource(R.string.preview_play_video_desc),
                                        tint = MediaContrastPalette.Foreground.copy(alpha = 0.8f),
                                        modifier = Modifier
                                            .size(AppChromeSizeTokens.MinimumTouchTarget)
                                            .background(MediaContrastPalette.Scrim.copy(alpha = 0.3f), androidx.compose.foundation.shape.CircleShape)
                                            .padding(AppSpacingTokens.Medium)
                                    )
                                }
                                FeedVideoStatusBadges(
                                    bvid = video.bvid,
                                    labels = video.statusLabels,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(AppSpacingTokens.Small),
                                )
                            }

                            // 2. Title & Info
                            Column(
                                modifier = Modifier.padding(
                                    horizontal = AppSpacingTokens.Large,
                                    vertical = AppSpacingTokens.Medium,
                                ),
                            ) {
                                AppText(
                                    text = video.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(AppSpacingTokens.ExtraSmall))
                                AppText(
                                    text = stringResource(
                                        R.string.preview_video_views_meta,
                                        video.owner.name,
                                        com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, video.stat.view.toLong()),
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppContentColors.secondaryText()
                                )
                            }

                            MenuDivider()

                            // 3. Action Menu (Integrated — 支持直接点按及长按不松手连续滑选)
                            val registerMenuAnchor = remember(menuAnchors) {
                                { id: String, coords: LayoutCoordinates?, onTrigger: () -> Unit ->
                                    if (coords == null) {
                                        menuAnchors.remove(id)
                                    } else {
                                        val existing = menuAnchors[id]
                                        if (existing != null) {
                                            existing.coordinates = coords
                                            existing.onTrigger = onTrigger
                                        } else {
                                            menuAnchors[id] = PreviewMenuAnchor(id, coords, onTrigger)
                                        }
                                    }
                                    Unit
                                }
                            }
                            val canonicalVideoBvid = com.android.purebilibili.core.util.IdUtils.resolveCanonicalBvid(
                                rawBvid = video.bvid,
                                fallbackAid = video.aid,
                            )
                            val canBlockZone = onZoneBlock != null && (
                                com.android.purebilibili.feature.plugin.zoneNamesForVideo(video).isNotEmpty() ||
                                    canonicalVideoBvid != null
                            )
                            val canBlockTag = onTagBlock != null && canonicalVideoBvid != null
                            if (onRecommendationBlock != null || canBlockZone || canBlockTag) {
                                val fields = remember(video.title, video.owner.name, onRecommendationBlock) {
                                    if (onRecommendationBlock == null) emptyList()
                                    else RecommendationBlockField.entries.filter { it.prefill(video).isNotBlank() }
                                }
                                if (fields.isNotEmpty()) {
                                    Row(Modifier.fillMaxWidth()) {
                                        fields.forEach { field ->
                                            val id = "recommend_block_" + field.name
                                            PreviewMenuItem(
                                                itemId = id,
                                                text = stringResource(field.actionLabel),
                                                modifier = Modifier.weight(1f),
                                                icon = null,
                                                isHovered = hoveredMenuId == id,
                                                onRegisterAnchor = registerMenuAnchor,
                                                onClick = {
                                                    haptic(HapticType.LIGHT)
                                                    onDismiss()
                                                    onRecommendationBlock?.invoke(field)
                                                },
                                            )
                                        }
                                    }
                                }
                                if (canBlockZone || canBlockTag) {
                                    if (fields.isNotEmpty()) MenuDivider()
                                    Row(Modifier.fillMaxWidth()) {
                                        if (canBlockZone) {
                                            val zoneId = "recommend_block_zone"
                                            PreviewMenuItem(
                                                itemId = zoneId,
                                                text = stringResource(R.string.rec_block_zone),
                                                modifier = Modifier.weight(1f),
                                                icon = null,
                                                isHovered = hoveredMenuId == zoneId,
                                                onRegisterAnchor = registerMenuAnchor,
                                                onClick = {
                                                    haptic(HapticType.LIGHT)
                                                    onDismiss()
                                                    onZoneBlock?.invoke()
                                                },
                                            )
                                        }
                                        if (canBlockTag) {
                                            val tagId = "recommend_block_tag"
                                            PreviewMenuItem(
                                                itemId = tagId,
                                                text = stringResource(R.string.rec_block_tag),
                                                modifier = Modifier.weight(1f),
                                                icon = null,
                                                isHovered = hoveredMenuId == tagId,
                                                onRegisterAnchor = registerMenuAnchor,
                                                onClick = {
                                                    haptic(HapticType.LIGHT)
                                                    onDismiss()
                                                    onTagBlock?.invoke()
                                                },
                                            )
                                        }
                                    }
                                }
                                if (fields.isNotEmpty() || canBlockZone || canBlockTag) {
                                    MenuDivider()
                                }
                            }
                            PreviewMenuItem(
                                itemId = "play",
                                text = stringResource(
                                    if (isPlaying) R.string.preview_fullscreen_play else R.string.preview_play_now
                                ),
                                icon = if (isPlaying) Icons.Rounded.Fullscreen else playIcon,
                                isHovered = hoveredMenuId == "play",
                                onRegisterAnchor = registerMenuAnchor,
                                onClick = {
                                    haptic(HapticType.MEDIUM)
                                    onPlay() // Go to Full Screen
                                    onDismiss()
                                }
                            )

                            MenuDivider()

                            PreviewMenuItem(
                                itemId = "watch_later",
                                text = stringResource(R.string.bottom_nav_watch_later_desc),
                                icon = watchLaterIcon,
                                isHovered = hoveredMenuId == "watch_later",
                                onRegisterAnchor = registerMenuAnchor,
                                onClick = {
                                    haptic(HapticType.MEDIUM)
                                    onWatchLater()
                                    onDismiss()
                                }
                            )

                            if (onDownloadVideo != null) {
                                MenuDivider()
                                PreviewMenuItem(
                                    itemId = "download",
                                    text = stringResource(R.string.preview_download_video),
                                    icon = downloadIcon,
                                    isHovered = hoveredMenuId == "download",
                                    onRegisterAnchor = registerMenuAnchor,
                                    onClick = {
                                        onDismiss()
                                        onDownloadVideo()
                                    },
                                )
                            }
                            if (onStartBatchDownload != null) {
                                MenuDivider()
                                PreviewMenuItem(
                                    itemId = "batch_download",
                                    text = stringResource(R.string.preview_batch_download),
                                    icon = batchDownloadIcon,
                                    isHovered = hoveredMenuId == "batch_download",
                                    onRegisterAnchor = registerMenuAnchor,
                                    onClick = {
                                        onDismiss()
                                        onStartBatchDownload()
                                    },
                                )
                            }

                            if (onSaveCover != null && shouldEnableSaveCoverAction(video.pic)) {
                                MenuDivider()
                                PreviewMenuItem(
                                    itemId = "save_cover",
                                    text = stringResource(R.string.preview_save_cover),
                                    icon = photoIcon,
                                    isHovered = hoveredMenuId == "save_cover",
                                    onRegisterAnchor = registerMenuAnchor,
                                    onClick = {
                                        haptic(HapticType.MEDIUM)
                                        onSaveCover()
                                        onDismiss()
                                    }
                                )
                            }

                            MenuDivider()

                            PreviewMenuItem(
                                itemId = "share",
                                text = stringResource(R.string.common_share),
                                icon = shareIcon,
                                isHovered = hoveredMenuId == "share",
                                onRegisterAnchor = registerMenuAnchor,
                                onClick = {
                                    haptic(HapticType.LIGHT)
                                    onShare()
                                    onDismiss()
                                }
                            )

                            if (extensions != null) {
                                MenuDivider()
                                PreviewMenuItem(
                                    itemId = "bpx_actions",
                                    text = stringResource(R.string.bpx_actions),
                                    icon = com.android.purebilibili.core.ui.rememberAppMoreIcon(),
                                    isHovered = hoveredMenuId == "bpx_actions",
                                    onRegisterAnchor = registerMenuAnchor,
                                    onClick = extensions.showPicker,
                                )
                            }

                            if (onBlockCreator != null && shouldShowBlockCreatorAction(video.owner.mid)) {
                                MenuDivider()
                                PreviewMenuItem(
                                    itemId = "block_creator",
                                    text = stringResource(
                                        if (onRecommendationBlock != null) R.string.rec_block_uid else R.string.space_block_user,
                                    ),
                                    icon = blockCreatorIcon,
                                    isDestructive = true,
                                    isHovered = hoveredMenuId == "block_creator",
                                    onRegisterAnchor = registerMenuAnchor,
                                    onClick = {
                                        haptic(HapticType.HEAVY)
                                        onBlockCreator(BlockCreatorMode.LOCAL_AND_REMOTE)
                                        onDismiss()
                                    }
                                )
                            }

                            if (onNotInterested != null) {
                                MenuDivider()
                                PreviewMenuItem(
                                    itemId = "not_interested",
                                    text = stringResource(R.string.preview_not_interested),
                                    icon = clearIcon,
                                    isDestructive = true,
                                    isHovered = hoveredMenuId == "not_interested",
                                    onRegisterAnchor = registerMenuAnchor,
                                    onClick = {
                                        haptic(HapticType.HEAVY)
                                        onNotInterested()
                                        if (!keepOpenDuringNotInterestedDissolve) onDismiss()
                                    }
                                )
                            }
                    }
                }
            }
            }
        }
    }
}

@Composable
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
// Shared media behavior only: MD3, Miuix and glass keep their existing layout/style.
fun DisposableVideoPlayer(
    url: String,
    modifier: Modifier = Modifier,
    onLoadingChanged: (Boolean) -> Unit = {},
    onPlaybackError: () -> Unit = {},
    onFirstFrame: () -> Unit = {},
) {
    val context = LocalContext.current
    val visualWorkActive = com.android.purebilibili.core.ui.rememberVisualWorkActive()
    val currentOnLoadingChanged by androidx.compose.runtime.rememberUpdatedState(onLoadingChanged)
    val currentOnPlaybackError by androidx.compose.runtime.rememberUpdatedState(onPlaybackError)
    val currentOnFirstFrame by androidx.compose.runtime.rememberUpdatedState(onFirstFrame)
    val player = remember(context, url) {
        val upstream = com.android.purebilibili.core.player.PlaybackHttpDataSourceFactory.create(
            headers = mapOf("Referer" to "https://www.bilibili.com/", "User-Agent" to "Mozilla/5.0"),
        )
        ExoPlayer.Builder(context)
            .withCompactPreviewLoadControl()
            .withDynamicScheduling()
            .setRenderersFactory(
                androidx.media3.exoplayer.DefaultRenderersFactory(context).withAppVideoDecoderPreference(context)
            )
            .setMediaSourceFactory(androidx.media3.exoplayer.source.DefaultMediaSourceFactory(upstream))
            .build().withAppVideoDecoderDiagnostics(context).apply {
                repeatMode = Player.REPEAT_MODE_ONE
                volume = 0f
                trackSelectionParameters = trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_AUDIO, true)
                    .build()
            }
    }

    androidx.compose.runtime.DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                currentOnLoadingChanged(playbackState == Player.STATE_BUFFERING)
            }

            override fun onRenderedFirstFrame() {
                currentOnFirstFrame()
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                currentOnLoadingChanged(false)
                currentOnPlaybackError()
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }
    androidx.compose.runtime.LaunchedEffect(player, url) {
        currentOnLoadingChanged(true)
        player.setMediaItem(MediaItem.fromUri(url))
        player.prepare()
    }
    androidx.compose.runtime.LaunchedEffect(player, visualWorkActive) {
        player.playWhenReady = visualWorkActive
    }
    com.android.purebilibili.core.ui.foldable.ReportActiveFoldableSurfaceView(active = true)
    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                useController = false
                resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
            }
        },
        update = { it.player = player },
        onRelease = { it.player = null },
        modifier = modifier.fillMaxSize(),
    )
}

private class PreviewMenuAnchor(
    val id: String,
    var coordinates: LayoutCoordinates?,
    var onTrigger: () -> Unit,
)

@Composable
private fun PreviewMenuItem(
    itemId: String,
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    modifier: Modifier = Modifier,
    isDestructive: Boolean = false,
    isHovered: Boolean = false,
    onRegisterAnchor: (id: String, coordinates: LayoutCoordinates?, onTrigger: () -> Unit) -> Unit = { _, _, _ -> },
    onClick: () -> Unit,
) {
    val latestOnClick by androidx.compose.runtime.rememberUpdatedState(onClick)
    val latestRegister by androidx.compose.runtime.rememberUpdatedState(onRegisterAnchor)
    DisposableEffect(itemId) {
        onDispose { latestRegister(itemId, null) {} }
    }
    val hoverBgColor by animateColorAsState(
        targetValue = if (isHovered) {
            if (isDestructive) AppContentColors.error().copy(alpha = 0.12f)
            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
        } else {
            Color.Transparent
        },
        animationSpec = AppMotionTokens.effectsSpec(),
        label = "preview_menu_hover_$itemId",
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = AppChromeSizeTokens.MinimumTouchTarget)
            .onGloballyPositioned { coords ->
                if (coords.isAttached) {
                    latestRegister(itemId, coords) { latestOnClick() }
                }
            }
            .background(hoverBgColor)
            .clickable(onClick = onClick)
            .padding(
                horizontal = if (icon == null) AppSpacingTokens.Small else AppSpacingTokens.Large + AppSpacingTokens.ExtraSmall,
                vertical = AppSpacingTokens.ExtraSmall,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Medium),
    ) {
        AppText(
            text = text,
            modifier = Modifier.weight(1f),
            fontSize = if (icon == null) MaterialTheme.typography.labelLarge.fontSize else MaterialTheme.typography.titleMedium.fontSize,
            fontWeight = if (icon == null) FontWeight.SemiBold else FontWeight.Normal,
            textAlign = if (icon == null) androidx.compose.ui.text.style.TextAlign.Center else androidx.compose.ui.text.style.TextAlign.Start,
            color = when {
                isDestructive -> AppContentColors.error()
                icon == null -> AppContentColors.accent()
                else -> AppContentColors.primaryText()
            },
        )
        if (icon != null) AppIcon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isDestructive) AppContentColors.error() else AppContentColors.accent(),
            modifier = Modifier.size(AppSpacingTokens.ExtraLarge - AppSpacingTokens.Micro)
        )
    }
}

@Composable
private fun MenuDivider() {
    AppHorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f),
        thickness = AppSpacingTokens.Micro / 4
    )
}
