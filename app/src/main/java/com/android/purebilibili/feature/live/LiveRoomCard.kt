package com.android.purebilibili.feature.live

import com.android.purebilibili.core.ui.AppContentColors

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.systemGestureExclusion
import com.android.purebilibili.core.ui.components.appCombinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import com.android.purebilibili.core.ui.adaptive.onSecondaryClick
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.size
import com.android.purebilibili.core.ui.components.appGlassMenuSource
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalDensity
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.AppTypographyTokens
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.LocalGlobalWallpaperBackdropVisible
import com.android.purebilibili.core.ui.resolveGlobalWallpaperProtectiveColor
import com.android.purebilibili.feature.home.components.cards.LocalWallpaperPalette
import com.android.purebilibili.feature.home.components.cards.wallpaperCardBlurSample
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.LocalAnimatedVisibilityScope
import com.android.purebilibili.core.ui.LocalSharedTransitionScope
import com.android.purebilibili.core.ui.transition.liveCoverSharedElementKey
import com.android.purebilibili.core.ui.rememberAppTopChromePolicy
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource

private val liveCoverGradient = Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.54f)))

@androidx.compose.runtime.Immutable
internal data class LiveRoomCardUiModel(
    val roomId: Long,
    val title: String,
    val coverUrl: String,
    val hostName: String,
    val viewerCount: Int?,
    val areaName: String,
    val viewerText: String = "",
    val feedback: List<com.android.purebilibili.data.model.response.LiveFeedbackGroup> = emptyList(),
)

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun LiveRoomCard(
    model: LiveRoomCardUiModel,
    onClick: () -> Unit,
    onLongPress: ((androidx.compose.ui.geometry.Rect) -> Unit)? = null,
    onBoundsChanged: ((androidx.compose.ui.geometry.Rect) -> Unit)? = null,
    enableSharedCoverTransition: Boolean = false,
    modifier: Modifier = Modifier,
    onFeedback: ((com.android.purebilibili.core.ui.components.AppGlassMenuSource) -> Unit)? = null,
    searchResult: Boolean = false,
) {
    val topChromePolicy = rememberAppTopChromePolicy()
    val visualSpec = androidx.compose.runtime.remember(topChromePolicy.tabPresentation) { resolveLiveVisualSpec(topChromePolicy.tabPresentation) }
    val metrics = visualSpec.homeMetrics
    val sharedTransitionScope = LocalSharedTransitionScope.current
    val animatedVisibilityScope = LocalAnimatedVisibilityScope.current
    val cardColor = AppSurfaceTokens.cardContainer()
    val wallpaperVisible = LocalGlobalWallpaperBackdropVisible.current
    val wallpaperSample = LocalWallpaperPalette.current?.blurredViewport.takeIf { wallpaperVisible }
    val infoBackground = if (wallpaperVisible) {
        val plate = resolveGlobalWallpaperProtectiveColor(cardColor, lightAlpha = 0.68f, darkAlpha = 0.75f)
        if (wallpaperSample != null) {
            Modifier.wallpaperCardBlurSample(wallpaperSample, wallpaperCoordinates = null).background(plate)
        } else Modifier.background(plate)
    } else Modifier
    val containerTransition = rememberLiveCardContainerTransition(
        roomId = model.roomId,
        title = model.title,
        hostName = model.hostName,
        color = cardColor,
        cornerRadius = metrics.cardRadiusDp.dp,
        onClick = onClick,
        enabled = enableSharedCoverTransition,
    )

    val boundsCallback by rememberUpdatedState(onBoundsChanged)
    // 仅持有 LayoutCoordinates 引用，长按或右键时惰性计算 boundsInWindow()，
    // 避免直播列表滚动时每帧遍历坐标树并回写快照状态。
    val cardCoordsRef = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val resolveCardBounds: () -> Rect? = {
        cardCoordsRef[0]?.takeIf { it.isAttached }?.boundsInWindow()
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(containerTransition.modifier)
            .onPlaced { coordinates ->
                cardCoordsRef[0] = coordinates
                boundsCallback?.let { callback ->
                    callback(coordinates.boundsInWindow())
                }
            }
            .onSecondaryClick(onLongPress?.let { callback -> { _: Offset ->
                resolveCardBounds()?.let(callback)
            } })
            .appCombinedClickable(
                onClick = containerTransition.onClick,
                onLongClick = { resolveCardBounds()?.let { bounds -> onLongPress?.invoke(bounds) } },
                role = Role.Button
            )
    ) {
    AppSurface(
        shape = RoundedCornerShape(metrics.cardRadiusDp.dp),
        color = if (wallpaperVisible) Color.Transparent else cardColor,
        border = null,
        tonalElevation = AppSpacingTokens.None,
        shadowElevation = AppSpacingTokens.None,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            LiveRoomCover(
                modifier = Modifier.fillMaxWidth(),
                sharedElementModifier = if (
                    enableSharedCoverTransition &&
                    !containerTransition.enabled &&
                    sharedTransitionScope != null &&
                    animatedVisibilityScope != null
                ) {
                    with(sharedTransitionScope) {
                        Modifier.sharedElement(
                            sharedContentState = rememberSharedContentState(
                                key = liveCoverSharedElementKey(model.roomId),
                            ),
                            animatedVisibilityScope = animatedVisibilityScope,
                        )
                    }
                } else {
                    Modifier
                },
            ) {
                PageAwareAsyncImage(
                    dimInDarkTheme = true,
                    model = model.coverUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .background(liveCoverGradient),
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(
                            horizontal = 10.dp,
                            vertical = 4.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppText(
                        text = if (searchResult) model.hostName else model.areaName.ifBlank { stringResource(R.string.w12_live_room) },
                        color = LiveStatusPalette.MediaContent.copy(alpha = 0.92f),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    val lfmtLiveCtx = androidx.compose.ui.platform.LocalContext.current
                    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
                    val viewerLabel = androidx.compose.runtime.remember(model.viewerText, model.viewerCount, configuration, lfmtLiveCtx) {
                        model.viewerText.ifBlank {
                            model.viewerCount?.let { count ->
                                val formatted = formatLiveViewerCount(count) { value ->
                                    com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtLiveCtx, value)
                                }
                                lfmtLiveCtx.getString(R.string.w12_live_watched_fmt, formatted)
                            }.orEmpty()
                        }
                    }
                    if (viewerLabel.isNotEmpty()) {
                        Spacer(Modifier.width(AppSpacingTokens.Small))
                        AppText(
                            text = viewerLabel,
                            color = LiveStatusPalette.MediaContent,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = AppTypographyTokens.TabularNumerals
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 110.dp),
                        )
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = ((if (searchResult) 60 else visualSpec.roomCardDetailsMinHeightDp) * LocalDensity.current.fontScale).dp)
                    .then(infoBackground)
                    .padding(start = 5.dp, top = 8.dp, end = if (model.feedback.isNotEmpty() && onFeedback != null) 48.dp else 5.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                AppText(
                    text = model.title,
                    color = AppContentColors.primaryText(),
                    style = MaterialTheme.typography.bodyMedium.copy(letterSpacing = 0.3.sp),
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!searchResult) {
                AppText(
                    text = model.hostName,
                    color = AppContentColors.secondaryText(),
                    style = MaterialTheme.typography.bodySmall,
                    minLines = 1,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                }
            }
        }
    }
    if (model.feedback.isNotEmpty() && onFeedback != null) {
        val feedbackSource = com.android.purebilibili.core.ui.components.rememberAppGlassMenuSource()
        com.android.purebilibili.core.ui.components.AppIconButton(
            onClick = { onFeedback(feedbackSource) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(48.dp)
                .systemGestureExclusion()
                .appGlassMenuSource(feedbackSource, onOpen = { onFeedback(feedbackSource) }),
        ) {
            com.android.purebilibili.core.ui.components.AppIcon(
                androidx.compose.material.icons.Icons.Outlined.MoreVert,
                contentDescription = stringResource(R.string.w12_live_dislike_feedback_cd),
                tint = AppContentColors.secondaryText(),
                modifier = Modifier.size(17.dp),
            )
        }
    }
    }
}

@Composable
internal fun LiveRoomCover(
    modifier: Modifier = Modifier,
    sharedElementModifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.aspectRatio(LIVE_ROOM_COVER_ASPECT_RATIO).then(sharedElementModifier),
        content = content,
    )
}
