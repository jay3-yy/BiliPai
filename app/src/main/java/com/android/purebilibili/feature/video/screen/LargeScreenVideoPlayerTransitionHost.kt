package com.android.purebilibili.feature.video.screen

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import com.android.purebilibili.core.ui.transition.VideoCardTransitionBackgroundState
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackUiState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer

import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.zIndex
import coil3.request.ImageRequest
import com.android.purebilibili.core.ui.components.suppressGlobalImagePlaceholder
import coil3.request.crossfade
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.feature.video.ui.overlay.InlineVideoStatusBarBackdrop
import com.android.purebilibili.feature.video.ui.overlay.InlineVideoStatusBarState
import com.android.purebilibili.feature.video.ui.overlay.rememberVideoDetailOpeningCoverImage
import com.android.purebilibili.core.ui.transition.MiuixVideoCardTransitionState
import com.android.purebilibili.core.ui.transition.VideoCardTransitionBackgroundPhase
import com.android.purebilibili.core.util.CardPositionManager
import com.android.purebilibili.core.util.homeCoverDecodePolicy
import com.android.purebilibili.navigation3.predictiveback.MiuixVideoCardInverseScale
import com.android.purebilibili.navigation3.predictiveback.resolveMiuixVideoCardInverseScaleForDepth
import kotlin.math.abs
import kotlin.math.roundToInt

internal fun Modifier.videoDetailTransitionChrome(alphaProvider: () -> Float): Modifier =
    graphicsLayer { alpha = alphaProvider().coerceIn(0f, 1f) }

/** 仅在绘制阶段按转场进度衰减侧栏与影院底色，不触发重组也不额外建离屏层。 */
internal fun Modifier.videoDetailTransitionSurface(
    color: Color,
    alphaProvider: () -> Float,
): Modifier = drawBehind {
    val alpha = alphaProvider().coerceIn(0f, 1f)
    if (alpha > 0.001f) drawRect(color, alpha = alpha)
}

/** Measurements are consumed in layout/draw, never in composition. */
internal class LargeScreenVideoTransitionGeometry {
    private var root: LayoutCoordinates? = null
    private var player: LayoutCoordinates? = null
    val playerOrigin = mutableStateOf(Offset.Zero)
    var playerBoundsInRoot by mutableStateOf<Rect?>(null)
        private set
    var rootSize: Size = Size.Zero
        private set
    var freezeBoundsUpdates: Boolean = false

    fun recordRoot(coordinates: LayoutCoordinates) {
        if (coordinates.size.width <= 0 || coordinates.size.height <= 0) return
        root = coordinates
        rootSize = Size(coordinates.size.width.toFloat(), coordinates.size.height.toFloat())
        updateOrigin()
    }

    fun recordPlayer(coordinates: LayoutCoordinates) {
        if (coordinates.size.width <= 0 || coordinates.size.height <= 0) return
        player = coordinates
        updateOrigin()
    }

    private fun updateOrigin() {
        if (freezeBoundsUpdates && playerBoundsInRoot != null) return
        val ancestor = root?.takeIf { it.isAttached } ?: return
        val coordinates = player?.takeIf { it.isAttached } ?: return
        val bounds = ancestor.localBoundingBoxOf(coordinates, clipBounds = false)
        if (bounds.width <= 1f || bounds.height <= 1f) return
        playerBoundsInRoot = bounds
        val next = bounds.topLeft
        val previous = playerOrigin.value
        if (abs(previous.x - next.x) > 0.5f || abs(previous.y - next.y) > 0.5f) {
            playerOrigin.value = next
        }
    }
}

// The player and side pane share one system icon appearance, so both need a dark backdrop.
private const val LargeScreenStatusBarScrimAlpha = 0.55f

@Composable
internal fun LargeScreenVideoStatusBarBackdrop(
    state: InlineVideoStatusBarState,
    geometry: LargeScreenVideoTransitionGeometry,
    bvid: String,
    modifier: Modifier = Modifier,
) {
    if (!state.enabled || state.height <= 0.dp) return
    val openingCover = rememberVideoDetailOpeningCoverImage(bvid)
    Box(
        modifier.fillMaxWidth().height(state.height).background(Color.Black),
    ) {
        InlineVideoStatusBarBackdrop(
            state = state,
            residentCover = state.coverImage,
            openingCover = openingCover,
            darkStatusBarIcons = null,
            scrimAlpha = LargeScreenStatusBarScrimAlpha,
            modifier = Modifier.layout { measurable, constraints ->
                val bounds = geometry.playerBoundsInRoot
                val left = bounds?.left?.roundToInt()?.coerceIn(0, constraints.maxWidth) ?: 0
                val right = bounds?.right?.roundToInt()?.coerceIn(left, constraints.maxWidth) ?: left
                val placeable = measurable.measure(Constraints.fixed(right - left, constraints.maxHeight))
                layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(left, 0) }
            },
        )
    }
}

@Composable
internal fun rememberVideoDetailTabletPlayerContent(
    continuousPlayerContent: @Composable (ContinuousPlayerHostLayout) -> Unit,
    continuousPlayerUnitState: State<Float>,
    largeScreenGeometry: LargeScreenVideoTransitionGeometry,
    largeScreenTransition: MiuixVideoCardTransitionState,
    videoCardDepthBackgroundState: VideoCardTransitionBackgroundState,
    returnMediaGeometry: VideoDetailReturnMediaGeometry,
    largeScreenInWindowFullscreenMotion: LargeScreenInWindowFullscreenMotionState,
    fullscreenMotion: LargeScreenInWindowFullscreenMotionState?,
    entryOwnsMiuixCardTransition: Boolean,
    isCommittedCardReturn: Boolean,
    residentCoverSource: VideoDetailResidentCoverSource?,
    isInitialEntryVideo: Boolean = true,
    uiStateHandle: State<VideoPlaybackUiState>,
    autoPlayOnOpen: State<Boolean>,
    playerEntryMediaReady: () -> Boolean,
    entryFirstFrameReveal: State<Float>,
    tabletStatusBarBackdrop: InlineVideoStatusBarState?,
): @Composable (Modifier) -> Unit {
    val uiState by uiStateHandle
    val playbackFailed = uiState is VideoPlaybackUiState.Error ||
        (uiState as? VideoPlaybackUiState.Success)?.mediaSourceFailed == true
    val playerContent: @Composable (Modifier) -> Unit = remember(
        continuousPlayerContent, continuousPlayerUnitState,
        largeScreenGeometry, largeScreenTransition, videoCardDepthBackgroundState,
        returnMediaGeometry, largeScreenInWindowFullscreenMotion, fullscreenMotion,
        entryOwnsMiuixCardTransition, isCommittedCardReturn, residentCoverSource, isInitialEntryVideo,
        uiState is VideoPlaybackUiState.Loading, playbackFailed, autoPlayOnOpen, playerEntryMediaReady,
        entryFirstFrameReveal, tabletStatusBarBackdrop,
    ) {
        { playerModifier ->
            LargeScreenVideoPlayerTransitionHost(
                geometry = largeScreenGeometry,
                mediaGeometry = returnMediaGeometry,
                transition = largeScreenTransition.copy(
                    enabled = largeScreenTransition.enabled && entryOwnsMiuixCardTransition,
                ),
                phaseProvider = videoCardDepthBackgroundState.phaseProvider,
                isReturningProvider = {
                    videoCardDepthBackgroundState.isReturnGestureInProgressProvider() ||
                        videoCardDepthBackgroundState.isGestureRestoreInProgressProvider()
                },
                isCommittedReturn = isCommittedCardReturn,
                coverSource = residentCoverSource,
                entryCoverAlphaProvider = {
                    if (isInitialEntryVideo) {
                        resolveVideoDetailEntryCoverAlpha(
                            autoPlay = autoPlayOnOpen.value,
                            playerMediaReady = playerEntryMediaReady(),
                            playbackFailed = playbackFailed,
                            firstFrameReveal = entryFirstFrameReveal.value,
                        )
                    } else 0f
                },
                detailContentLoading = uiState is VideoPlaybackUiState.Loading,
                modifier = playerModifier,
                exitLayerModifier = Modifier.largeScreenFullscreenExitLayer(
                    largeScreenInWindowFullscreenMotion,
                    inlineBoundsProvider = { largeScreenGeometry.playerBoundsInRoot },
                    windowSizeProvider = { largeScreenGeometry.rootSize },
                ),
            ) { viewportWidth ->
                CompositionLocalProvider(
                    LocalLargeScreenInWindowFullscreenMotion provides fullscreenMotion,
                ) {
                    continuousPlayerContent(
                        ContinuousPlayerHostLayout(
                            modifier = Modifier.fillMaxSize(),
                            viewportWidth = viewportWidth,
                            alpha = continuousPlayerUnitState,
                            scale = continuousPlayerUnitState,
                            isFullscreen = false,
                            contentTopInset = 0.dp,
                            statusBarBackdrop = tabletStatusBarBackdrop,
                        )
                    )
                }
            }
        }
    }
    return playerContent
}

/** Retains the live player's measurement while its cover lands in entry-space source geometry. */
@Composable
internal fun LargeScreenVideoPlayerTransitionHost(
    geometry: LargeScreenVideoTransitionGeometry,
    mediaGeometry: VideoDetailReturnMediaGeometry,
    transition: MiuixVideoCardTransitionState,
    phaseProvider: () -> VideoCardTransitionBackgroundPhase,
    isReturningProvider: () -> Boolean,
    isCommittedReturn: Boolean,
    coverSource: VideoDetailResidentCoverSource?,
    detailContentLoading: Boolean,
    entryCoverAlphaProvider: () -> Float = { 0f },
    modifier: Modifier = Modifier,
    exitLayerModifier: Modifier = Modifier,
    content: @Composable (Dp) -> Unit,
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val fallbackWidthPx = with(density) { configuration.screenWidthDp.dp.toPx() }
    val fallbackHeightPx = with(density) { configuration.screenHeightDp.dp.toPx() }
    val landing = if (transition.enabled) resolveVideoDetailReturnSourceCardLayout(
        viewportWidthPx = transition.layoutWidthProvider().takeIf { it > 1f } ?: fallbackWidthPx,
        sourceBounds = transition.sourceBoundsProvider(),
        sourceCoverBounds = transition.sourceCoverBoundsProvider(),
        sourceLayout = transition.sourceLayout,
        sourceInfoBounds = transition.sourceInfoBoundsProvider(),
    ).takeIf { it.canRender } else null
    val request = remember(context, coverSource) {
        coverSource?.let { source ->
            ImageRequest.Builder(context).data(source.url).apply {
                if (source.decodeWidthPx > 0 && source.decodeHeightPx > 0) {
                    size(source.decodeWidthPx, source.decodeHeightPx)
                    homeCoverDecodePolicy()
                }
            }.placeholderMemoryCacheKey(source.cacheKey)
                .memoryCacheKey(source.cacheKey).diskCacheKey(source.cacheKey)
                .suppressGlobalImagePlaceholder()
                .crossfade(false).build()
        }
    }
    val isNowPlayingBar = transition.sourceChromeSnapshot?.isNowPlayingBar == true
    val nativeBarBitmap = if (transition.enabled && isNowPlayingBar) {
        CardPositionManager.nativeVideoCardBitmapFor(transition.sourceChromeSnapshot)
    } else null
    val isReturning = { isReturningProvider() && isCommittedReturn }
    val sourceChromeAlpha: () -> Float = {
        if (landing == null) 0f else resolveVideoDetailFlyingSourceChromeAlpha(
            morphDepthProgress = transition.progressProvider(),
            phase = phaseProvider(),
            isReturnGestureInProgress = isReturning(),
            sourceLayout = transition.sourceLayout,
            detailContentLoading = detailContentLoading,
            isNowPlayingBar = isNowPlayingBar,
            isCommittedCardReturn = isCommittedReturn,
        )
    }
    val progress: () -> Float = {
        resolveLargeScreenVideoReturnMediaProgress(
            hasLandingGeometry = landing != null,
            phase = phaseProvider(),
            isReturning = isReturning(),
            isCommittedReturn = isCommittedReturn,
            depth = transition.progressProvider(),
            sourceLayout = transition.sourceLayout,
            sourceChromeAlpha = sourceChromeAlpha(),
            isNowPlayingBar = isNowPlayingBar,
        )
    }
    val inverseScale = provider@{
        if (!isCommittedReturn && isReturningProvider()) {
            return@provider MiuixVideoCardInverseScale(1f, 1f)
        }
        val sourceHeight = transition.sourceBoundsProvider()?.height ?: 1f
        val viewportHeight = transition.layoutHeightProvider().takeIf { it > 1f } ?: fallbackHeightPx
        resolveMiuixVideoCardInverseScaleForDepth(
            sourceScaleX = landing?.sourceScale ?: 1f,
            sourceScaleY = (sourceHeight / viewportHeight.coerceAtLeast(1f))
                .coerceIn(0.01f, 1f),
            depth = transition.progressProvider(),
        )
    }
    val origin = { geometry.playerOrigin.value }
    // Bounds stay in source pixels; the media-layout modifier applies the inverse
    // once. Both axes use the uniform content scale to preserve the bitmap's ratio.
    val nativeBarBounds: (() -> Rect?)? = if (nativeBarBitmap != null) {
        { transition.sourceBoundsProvider() }
    } else null
    mediaGeometry.frameProvider = {
        val viewport = mediaGeometry.viewportSize.value
        if (viewport.width <= 0 || viewport.height <= 0) null else {
            val inverse = inverseScale()
            val frame = resolveVideoDetailReturnMediaLayoutFrame(
                containerWidthPx = viewport.width,
                containerHeightPx = viewport.height,
                landingLayout = landing,
                handoffProgress = progress(),
                inverseScaleX = inverse.scaleX,
                inverseScaleY = inverse.scaleY,
                nativeSnapshotBounds = nativeBarBounds?.invoke(),
            )
            // The info facade lives in entry space, outside the split player slot.
            val local = resolveVideoDetailReturnMediaFrameInSlot(frame, origin(), progress())
            local.copy(offsetYPx = local.offsetYPx + origin().y.roundToInt())
        }
    }
    val corner = transition.sourceChromeSnapshot?.coverPresentation?.cornerRadiusDp?.dp
        ?: AppShapes.mediaCoverCornerDp()
    val followsRelatedSidebarDrag = transition.enabled &&
        transition.sourceLayout == com.android.purebilibili.core.ui.transition.VideoCardSourceLayout.SIDE_BY_SIDE
    val playerViewportModifier = modifier
        .layout { measurable, constraints ->
            val baseWidth = constraints.maxWidth
            val windowWidth = transition.layoutWidthProvider().takeIf { it > 1f }?.roundToInt()
                ?: baseWidth
            val isReturning = isCommittedReturn && (
                isReturningProvider() ||
                    phaseProvider() == VideoCardTransitionBackgroundPhase.RETURNING
                )
            val revealProgress = if (followsRelatedSidebarDrag && isReturning) {
                transition.progressProvider()
            } else {
                0f
            }
            val expandedWidth = resolveLargeScreenSidePanelRevealWidthPx(
                baseWidthPx = baseWidth,
                windowWidthPx = windowWidth,
                progress = revealProgress,
            ).coerceAtLeast(baseWidth)
            val placeable = measurable.measure(
                constraints.copy(minWidth = expandedWidth, maxWidth = expandedWidth),
            )
            layout(width = baseWidth, height = placeable.height) {
                // Keep the split slot fixed so the recommendation pane follows its own
                // gesture position; let only the player viewport paint into the revealed gap.
                placeable.placeRelative(0, 0)
            }
        }
        // 先记录未经过退场 graphicsLayer 变换的真实内联槽位几何，再挂载退场变形图层，
        // 避免 localBoundingBoxOf 把缩放平移后的视觉位置反写回 playerBoundsInRoot。
        .onGloballyPositioned(geometry::recordPlayer)
        .then(exitLayerModifier)
    var viewportWidth by remember {
        mutableStateOf(
            mediaGeometry.viewportSize.value.width.takeIf { it > 0 }?.let { with(density) { it.toDp() } }
                ?: transition.layoutWidthProvider().takeIf { it > 1f }?.let { with(density) { it.toDp() } }
                ?: Dp.Unspecified
        )
    }
    Box(modifier = playerViewportModifier.onSizeChanged {
        mediaGeometry.viewportSize.value = it
        if (it.width > 0) {
            viewportWidth = with(density) { it.width.toDp() }
        }
    }) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .videoDetailReturnPlayerLayout(
                landingLayout = landing,
                handoffProgressProvider = progress,
                inverseScaleXProvider = { inverseScale().scaleX },
                inverseScaleYProvider = { inverseScale().scaleY },
                clipCornerDp = corner,
                slotOriginProvider = origin,
            ).graphicsLayer {
                alpha = if (transition.enabled && shouldHideLargeScreenVideoAfterReturn(
                    isCommittedReturn, phaseProvider(),
                )) 0f else if (nativeBarBitmap != null) 1f - sourceChromeAlpha() else 1f
            },
        ) { content(viewportWidth) }
        if (request != null && landing != null) {
            VideoDetailReturnCoverImage(
                request = request,
                contentDescription = null,
                contentScale = if (transition.sourceChromeSnapshot?.coverPresentation?.fitImage == true) {
                    ContentScale.Fit
                } else {
                    ContentScale.Crop
                },
                landingLayout = landing,
                handoffProgressProvider = progress,
                inverseScaleXProvider = { inverseScale().scaleX },
                inverseScaleYProvider = { inverseScale().scaleY },
                slotOriginProvider = origin,
                clipCornerDp = corner,
                modifier = Modifier.fillMaxSize().zIndex(1f),
                alphaProvider = {
                    val hideAfterReturn = shouldHideLargeScreenVideoAfterReturn(
                        isCommittedReturn, phaseProvider(),
                    )
                    if (hideAfterReturn) 0f else if (isCommittedReturn || isReturning()) {
                        sourceChromeAlpha()
                    } else {
                        // 顶栏截图淡出较早时，常驻封面仍要等播放器接管。
                        maxOf(sourceChromeAlpha(), entryCoverAlphaProvider())
                    }
                },
            )
        }
        if (nativeBarBitmap != null && landing != null) {
            Image(
                bitmap = nativeBarBitmap,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier
                    .fillMaxSize()
                    .videoDetailReturnMediaLayout(
                        landingLayout = landing,
                        handoffProgressProvider = { 1f },
                        inverseScaleXProvider = { inverseScale().scaleX },
                        inverseScaleYProvider = { inverseScale().scaleX },
                        nativeSnapshotBoundsProvider = nativeBarBounds,
                        slotOriginProvider = origin,
                        clipCornerDp = corner,
                    )
                    .zIndex(2f)
                    .graphicsLayer { alpha = sourceChromeAlpha() },
            )
        }
    }
}
