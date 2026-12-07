// File: feature/video/ui/overlay/TopControlBar.kt
package com.android.purebilibili.feature.video.ui.overlay.glass

import com.android.purebilibili.feature.video.ui.components.favoriteFolderMenuSource
import com.android.purebilibili.core.util.HapticType
import com.android.purebilibili.core.util.rememberHapticFeedback

import com.android.purebilibili.feature.video.ui.overlay.*

import com.android.purebilibili.core.ui.MediaContrastPalette

import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.rememberAppBookmarkIcon
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.VideoOnlineCountLabel
import com.android.purebilibili.core.ui.components.VideoOnlineCountLeadingWidth

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import com.android.purebilibili.core.ui.components.appHorizontalScroll as horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import com.android.purebilibili.core.ui.components.appGlassMenuSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.positionInWindow
import com.android.purebilibili.feature.video.ambient.LocalAmbientPresentation
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.components.appPressHighlightPressSpec
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.currentStateAsState
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import com.android.purebilibili.core.ui.AppIcons
import com.android.purebilibili.feature.video.ui.feedback.likeBurstAnchor
import com.android.purebilibili.core.ui.components.AppIconButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Cast
import androidx.compose.material.icons.outlined.Comment
import kotlinx.coroutines.delay
import java.util.Date
import java.util.Locale
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

internal fun shouldShowDislikeInTopControlBar(widthDp: Int): Boolean = widthDp >= 980
internal fun shouldShowInteractiveActionsInTopControlBar(
    showFullscreenActionItems: Boolean
): Boolean = showFullscreenActionItems
/**
 * 顶栏是否加状态栏 padding。
 *
 * 以 [statusBarVisible] 为准；全屏时系统栏通常已隐藏，应传 false。
 * [isFullscreen] 仅作兼容旧调用：未显式传 statusBarVisible 时，全屏仍 pad
 *（隐藏栏时 inset 为 0，无视觉影响）。
 */
internal fun shouldApplyStatusBarPaddingToTopControlBar(
    isFullscreen: Boolean = false,
    statusBarVisible: Boolean = isFullscreen,
): Boolean = com.android.purebilibili.feature.video.screen
    .shouldApplyStatusBarPaddingToVideoPlayerChrome(statusBarVisible = statusBarVisible)
internal fun shouldPollTopControlBarClock(
    showCurrentTime: Boolean,
    hostLifecycleStarted: Boolean
): Boolean = showCurrentTime && hostLifecycleStarted
internal fun shouldPollTopControlBarBattery(
    showBatteryLevel: Boolean,
    hostLifecycleStarted: Boolean
): Boolean = showBatteryLevel && hostLifecycleStarted

internal enum class BatteryChargeTone {
    CRITICAL,
    LOW,
    NORMAL
}

internal data class LandscapeBatteryVisualState(
    val percent: Int,
    val fillFraction: Float,
    val chargeTone: BatteryChargeTone
) {
    val displayText: String
        get() = "$percent%"
}

internal fun resolveLandscapeBatteryVisualState(percent: Int?): LandscapeBatteryVisualState? {
    val normalizedPercent = percent?.coerceIn(0, 100) ?: return null
    val chargeTone = when {
        normalizedPercent <= 15 -> BatteryChargeTone.CRITICAL
        normalizedPercent <= 35 -> BatteryChargeTone.LOW
        else -> BatteryChargeTone.NORMAL
    }
    return LandscapeBatteryVisualState(
        percent = normalizedPercent,
        fillFraction = normalizedPercent / 100f,
        chargeTone = chargeTone
    )
}

internal data class LandscapeTopStatusInfo(
    val battery: LandscapeBatteryVisualState? = null,
    val currentTimeText: String? = null
) {
    val isVisible: Boolean
        get() = battery != null || !currentTimeText.isNullOrBlank()
}

internal fun resolveLandscapeTopStatusInfo(
    showBatteryLevel: Boolean,
    batteryLevelPercent: Int?,
    showCurrentTime: Boolean,
    currentTimeText: String
): LandscapeTopStatusInfo {
    return LandscapeTopStatusInfo(
        battery = if (showBatteryLevel) resolveLandscapeBatteryVisualState(batteryLevelPercent) else null,
        currentTimeText = currentTimeText.takeIf { showCurrentTime }
    )
}

internal fun shouldShowLandscapeMetaRow(
    hasStatusInfo: Boolean,
    onlineCount: String
): Boolean = hasStatusInfo || onlineCount.isNotBlank()

/**
 * Top Control Bar Component
 *
 * Redesigned to match official Bilibili landscape layout:
 * - Left: Back button, bounded fullscreen title/status dock; inline title marquee
 * - Right: Action buttons (Like, Dislike, Coin, Share, Cast, More)
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TopControlBar(
    title: String,
    onlineCount: String = "",
    isFullscreen: Boolean,
    /** 系统状态栏是否仍显示；显示时顶栏必须 statusBarsPadding。 */
    statusBarVisible: Boolean = isFullscreen,
    showBatteryLevel: Boolean = false,
    showCurrentTime: Boolean = true,
    showInteractiveActions: Boolean = true,
    likeCount: Long? = null,
    favoriteCount: Long? = null,
    commentCount: Long? = null,
    onBack: () -> Unit,
    onHomeClick: (() -> Unit)? = null,
    // Interactions
    isLiked: Boolean = false,
    likeStatusKnown: Boolean,
    isCoined: Boolean = false,
    allowDislikeAction: Boolean = true,
    onLikeClick: () -> Unit = {},
    onDislikeClick: () -> Unit = {},
    onCoinClick: () -> Unit = {},
    shareMenuSource: com.android.purebilibili.core.ui.components.AppGlassMenuSource? = null,
    onShareClick: () -> Unit = {},
    onCommentClick: (() -> Unit)? = null,
    onAiSummaryClick: (() -> Unit)? = null,
    aiSummaryVisible: Boolean = false,
    onAudioClick: (() -> Unit)? = null,
    onCastClick: () -> Unit = {}, // Added Cast callback
    showCastButton: Boolean = true,
    onMoreClick: () -> Unit = {},
    isLoggedIn: Boolean = true,
    backButtonStartPaddingDp: Int? = null,
    actionEndPaddingDp: Int? = null,
    isFavorited: Boolean = false,
    onFavoriteClick: () -> Unit = {},
    coinCount: Long? = null,
    shareCount: Long? = null,
    onActionDockBoundsChanged: (androidx.compose.ui.geometry.Rect) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val visibleCounts = rememberVisibleFullscreenCounts()
    val visibleTopBarItems = rememberVisibleFullscreenTopBarItems()
    val showCounts = isFullscreen
    fun visibleCount(kind: com.android.purebilibili.core.store.FullscreenActionCount, value: Long?): Long? =
        value.takeIf { showCounts && kind in visibleCounts }
    val context = LocalContext.current
    val displayCutoutInsets = WindowInsets.displayCutout
    val haptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.VIDEO_ACTIONS)
    val configuration = LocalConfiguration.current
    val isLandscapeFullscreen = isFullscreen &&
        configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    fun showTopItem(item: com.android.purebilibili.core.store.FullscreenTopBarItem): Boolean =
        !isLandscapeFullscreen || item in visibleTopBarItems
    val homeVisible = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE &&
        onHomeClick != null &&
        showTopItem(com.android.purebilibili.core.store.FullscreenTopBarItem.HOME)
    val ambient = LocalAmbientPresentation.current
    var rowOrigin by remember { mutableStateOf<Offset?>(null) }
    var rowWidthPx by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val videoContentBounds = remember(ambient) {
        derivedStateOf {
            ambient?.current?.contentBoundsInWindow ?: ambient?.videoBoundsInWindow?.invoke()
        }
    }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateAsState()
    val hostLifecycleStarted = lifecycleState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)
    val layoutPolicy = remember(configuration.screenWidthDp, isFullscreen) {
        val base = resolveTopControlBarLayoutPolicy(widthDp = configuration.screenWidthDp)
        if (isFullscreen) base.copy(
            horizontalPaddingDp = PlayerChromeLayout.EdgePaddingDp,
            verticalPaddingDp = 8,
            buttonSizeDp = PlayerChromeLayout.CircularButtonSizeDp,
            iconSizeDp = 24,
            titleFontSp = 15,
            timeFontSp = 12,
            actionSpacingDp = PlayerChromeLayout.ActionGapDp,
            backToTitleSpacingDp = PlayerChromeLayout.ActionGapDp,
            onlineCountStartPaddingDp = 60,
        ) else base
    }
    val showDislikeAction = remember(configuration.screenWidthDp, allowDislikeAction, showInteractiveActions) {
        allowDislikeAction &&
            showInteractiveActions &&
            shouldShowDislikeInTopControlBar(widthDp = configuration.screenWidthDp)
    }
    val showInteractiveActionGroup = remember(showInteractiveActions) {
        shouldShowInteractiveActionsInTopControlBar(
            showFullscreenActionItems = showInteractiveActions
        )
    }
    val currentTimeText by produceState(initialValue = formatCurrentTime(), showCurrentTime, hostLifecycleStarted) {
        if (!shouldPollTopControlBarClock(showCurrentTime, hostLifecycleStarted)) {
            value = formatCurrentTime()
            return@produceState
        }
        while (true) {
            value = formatCurrentTime()
            val now = System.currentTimeMillis()
            val nextMinuteDelay = (60_000L - (now % 60_000L)).coerceAtLeast(1_000L)
            delay(nextMinuteDelay)
        }
    }
    val batteryLevelPercent by produceState<Int?>(initialValue = null, showBatteryLevel, hostLifecycleStarted) {
        if (!shouldPollTopControlBarBattery(showBatteryLevel, hostLifecycleStarted)) {
            value = null
            return@produceState
        }
        while (true) {
            value = resolveBatteryLevelPercent(context)
            delay(30_000L)
        }
    }
    val statusItemVisible = showTopItem(com.android.purebilibili.core.store.FullscreenTopBarItem.STATUS)
    val statusInfo = remember(currentTimeText, batteryLevelPercent, showBatteryLevel, showCurrentTime, statusItemVisible) {
        resolveLandscapeTopStatusInfo(
            showBatteryLevel = showBatteryLevel && statusItemVisible,
            batteryLevelPercent = batteryLevelPercent,
            showCurrentTime = showCurrentTime && statusItemVisible,
            currentTimeText = currentTimeText
        )
    }
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    // Only glass fullscreen separates More into a circle aligned with the lock button.
    val glassControls = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled
    val separateGlassMore = isFullscreen &&
        com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled
    // Glass fullscreen aligns the two-line title and actions to one shell height.
    // Native MD3/Miuix retain their existing title geometry and button sizing.
    val alignedGlassDockHeight = if (separateGlassMore) {
        with(density) {
            maxOf(layoutPolicy.buttonSizeDp.dp, 18.sp.toDp() + 14.sp.toDp() + 8.dp)
        }
    } else null
    val favoriteIcon = rememberAppBookmarkIcon()
    val leftSectionStartOffset = if (isFullscreen && backButtonStartPaddingDp != null) {
        val cutoutStart = with(density) {
            displayCutoutInsets.getLeft(density, layoutDirection).toDp()
        }
        backButtonStartPaddingDp.dp - cutoutStart - layoutPolicy.horizontalPaddingDp.dp
    } else 0.dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (isFullscreen) Modifier.windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)) else Modifier)
            .playerControlTopSafeArea(
                isFullscreen = isFullscreen,
                isPortrait = configuration.orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT,
                statusBarVisible = statusBarVisible,
            )
            .padding(
                horizontal = layoutPolicy.horizontalPaddingDp.dp,
                // 竖屏全屏顶栏贴近挖孔，避免控件下压遮挡视频画面。
                vertical = if (isFullscreen && configuration.orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT) {
                    4.dp
                } else {
                    layoutPolicy.verticalPaddingDp.dp
                }
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned {
                    rowOrigin = it.positionInWindow()
                    rowWidthPx = it.size.width
                }
                .layout { measurable, constraints ->
                    val bounds = videoContentBounds.value
                    val origin = rowOrigin
                    val alignedEndInset = if (isFullscreen && actionEndPaddingDp != null) {
                        (actionEndPaddingDp.dp.roundToPx() -
                            displayCutoutInsets.getRight(this, layoutDirection) -
                            layoutPolicy.horizontalPaddingDp.dp.roundToPx()).coerceAtLeast(0)
                    } else 0
                    val videoInset = if (isFullscreen && !separateGlassMore && bounds != null && origin != null && constraints.hasBoundedWidth) {
                        resolveTopActionsVideoInsetPx(
                            rowLeftPx = origin.x,
                            rowWidthPx = constraints.maxWidth,
                            videoRightPx = bounds.right,
                            clearancePx = 12.dp.roundToPx(),
                        )
                    } else 0
                    val inset = maxOf(alignedEndInset, videoInset)
                    val width = (constraints.maxWidth - inset).coerceAtLeast(0)
                    val childConstraints = if (inset > 0) constraints.copy(
                        minWidth = (constraints.minWidth - inset).coerceAtLeast(0),
                        maxWidth = width,
                    ) else constraints
                    val placeable = measurable.measure(childConstraints)
                    layout(placeable.width + inset, placeable.height) {
                        placeable.placeRelative(0, 0)
                    }
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            // --- Left Section: Back & Info ---
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .absoluteOffset(x = leftSectionStartOffset)
            ) {
                // Back Button
                PlayerControlGlassDock(
                    enabled = isFullscreen || glassControls,
                    shape = androidx.compose.foundation.shape.CircleShape,
                ) {
                    AppIconButton(
                        onClick = onBack,
                        modifier = Modifier.size(layoutPolicy.buttonSizeDp.dp)
                    ) {
                        AppIcon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                            contentDescription = "Back",
                            tint = Color.White,
                            modifier = Modifier.size(layoutPolicy.iconSizeDp.dp)
                        )
                    }
                }

                if (homeVisible) {
                    Spacer(Modifier.width(layoutPolicy.actionSpacingDp.dp))
                    PlayerControlGlassDock(
                        enabled = isFullscreen || glassControls,
                        shape = androidx.compose.foundation.shape.CircleShape,
                    ) {
                        AppIconButton(
                            onClick = requireNotNull(onHomeClick),
                            modifier = Modifier.size(layoutPolicy.buttonSizeDp.dp),
                        ) {
                            AppIcon(
                                imageVector = Icons.Outlined.Home,
                                contentDescription = stringResource(R.string.w9v_home),
                                tint = Color.White,
                                modifier = Modifier.size(layoutPolicy.iconSizeDp.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = if (separateGlassMore) Modifier.layout { _, constraints ->
                    val bounds = videoContentBounds.value
                    val origin = rowOrigin
                    val defaultGap = layoutPolicy.backToTitleSpacingDp.dp.roundToPx()
                    val titleStart = if (bounds != null && origin != null) {
                        kotlin.math.ceil(bounds.left + 12.dp.toPx() - origin.x -
                            leftSectionStartOffset.toPx() - layoutPolicy.buttonSizeDp.dp.toPx() -
                            (if (homeVisible) (layoutPolicy.buttonSizeDp + layoutPolicy.actionSpacingDp).dp.toPx() else 0f)).toInt()
                    } else defaultGap
                    val gap = maxOf(defaultGap, titleStart).coerceIn(0, constraints.maxWidth)
                    layout(gap, 0) {}
                } else Modifier.width(layoutPolicy.backToTitleSpacingDp.dp))

                if (isFullscreen) {
                    AdaptivePlayerTitleInfoDock(
                        title = title,
                        statusInfo = statusInfo,
                        onlineCount = onlineCount,
                        alignedGlassHeight = alignedGlassDockHeight,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    val titleMarqueeGate = com.android.purebilibili.core.ui.rememberDecorativeAnimationGate()
                    // 标题与右侧图标保持同一行
                    AppText(
                        text = title,
                        color = Color.White,
                        fontSize = layoutPolicy.titleFontSp.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .then(titleMarqueeGate.modifier)
                            .then(if (titleMarqueeGate.active) Modifier.basicMarquee() else Modifier)
                    )
                }
            }

            Spacer(modifier = Modifier.width(layoutPolicy.sectionGapDp.dp)) // Space between text and actions

            // 横屏互动入口各自提供圆形材质，不再包裹整组底板。
            PlayerControlGlassDock(
                enabled = false,
                modifier = (if (isFullscreen || glassControls) Modifier.layout { measurable, constraints ->
                    // Reserve the back button and minimum title dock before measuring actions.
                    val reservedWidth = (layoutPolicy.buttonSizeDp * 2 +
                        layoutPolicy.backToTitleSpacingDp + layoutPolicy.sectionGapDp).dp.roundToPx()
                    val actionWidth = (constraints.maxWidth - reservedWidth).coerceAtLeast(0)
                    val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = actionWidth))
                    layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
                } else Modifier).onGloballyPositioned {
                    if (isFullscreen) onActionDockBoundsChanged(it.boundsInWindow())
                },
            ) {
                Row(
                    modifier = if (isFullscreen || glassControls) Modifier
                        .horizontalScroll(rememberScrollState())
                        // 在固定按钮行高度之外预留角标空间，避免滚动容器裁掉数字顶部与右缘。
                        .padding(
                            start = com.android.purebilibili.feature.video.ui.overlay.PlayerActionCountStartOverflow,
                            top = com.android.purebilibili.feature.video.ui.overlay.PlayerActionCountTopOverflow,
                            end = com.android.purebilibili.feature.video.ui.overlay.PlayerActionCountEndOverflow,
                            bottom = com.android.purebilibili.feature.video.ui.overlay.PlayerActionCountBottomOverflow,
                        )
                        .padding(horizontal = 4.dp)
                        .then(
                            alignedGlassDockHeight?.let { height ->
                                Modifier.height(
                                    height + com.android.purebilibili.feature.video.ui.overlay.PlayerActionCountBottomOverflow
                                )
                            } ?: Modifier
                        )
                    else Modifier,
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (isFullscreen || glassControls) 6.dp else layoutPolicy.actionSpacingDp.dp)
                ) {
                    if (showInteractiveActionGroup) {
                        if (showTopItem(com.android.purebilibili.core.store.FullscreenTopBarItem.LIKE)) {
                            // Like
                            Box(modifier = Modifier.likeBurstAnchor()) {
                                ActionIcon(
                                    glassEnabled = isFullscreen || glassControls,
                                    icon = if (likeStatusKnown && isLiked) Icons.Rounded.ThumbUp else Icons.Outlined.ThumbUp,
                                    contentDescription = stringResource(if (likeStatusKnown) R.string.w9v_like else R.string.w9v_like_status_pending),
                                    count = visibleCount(com.android.purebilibili.core.store.FullscreenActionCount.LIKE, likeCount),
                                    isActive = likeStatusKnown && isLiked,
                                    onClick = { haptic(HapticType.LIGHT); onLikeClick() },
                                    buttonSizeDp = layoutPolicy.buttonSizeDp,
                                    iconSizeDp = layoutPolicy.iconSizeDp
                                )
                            }
                        }

                        if (showDislikeAction && !separateGlassMore &&
                            showTopItem(com.android.purebilibili.core.store.FullscreenTopBarItem.DISLIKE)
                        ) {
                            // Dislike
                            ActionIcon(
                                glassEnabled = isFullscreen || glassControls,
                                icon = Icons.Outlined.ThumbDown,
                                contentDescription = stringResource(R.string.w9v_dislike_plain),
                                isActive = false,
                                onClick = onDislikeClick,
                                buttonSizeDp = layoutPolicy.buttonSizeDp,
                                iconSizeDp = layoutPolicy.iconSizeDp
                            )
                        }

                        if (showTopItem(com.android.purebilibili.core.store.FullscreenTopBarItem.COIN)) {
                            // Coin
                            ActionIcon(
                                glassEnabled = isFullscreen || glassControls,
                                icon = AppIcons.BiliCoin,
                                contentDescription = stringResource(R.string.w9v_coin),
                                count = visibleCount(com.android.purebilibili.core.store.FullscreenActionCount.COIN, coinCount),
                                isActive = isCoined,
                                onClick = { haptic(HapticType.LIGHT); onCoinClick() },
                                buttonSizeDp = layoutPolicy.buttonSizeDp,
                                iconSizeDp = layoutPolicy.iconSizeDp
                            )
                        }

                        // Glass fullscreen completes the engagement group; native keeps its actions.
                        if (separateGlassMore &&
                            showTopItem(com.android.purebilibili.core.store.FullscreenTopBarItem.FAVORITE)
                        ) {
                            ActionIcon(
                                glassEnabled = isFullscreen || glassControls,
                                icon = favoriteIcon,
                                contentDescription = stringResource(if (isFavorited) R.string.w9v_favorited_manage else R.string.w9v_favorite),
                                modifier = Modifier.favoriteFolderMenuSource(),
                                count = visibleCount(com.android.purebilibili.core.store.FullscreenActionCount.FAVORITE, favoriteCount),
                                isActive = isFavorited,
                                onClick = { haptic(HapticType.LIGHT); onFavoriteClick() },
                                buttonSizeDp = layoutPolicy.buttonSizeDp,
                                iconSizeDp = layoutPolicy.iconSizeDp,
                            )
                        }

                        if (showDislikeAction && separateGlassMore &&
                            showTopItem(com.android.purebilibili.core.store.FullscreenTopBarItem.DISLIKE)
                        ) {
                            // Dislike
                            ActionIcon(
                                glassEnabled = isFullscreen || glassControls,
                                icon = Icons.Outlined.ThumbDown,
                                contentDescription = stringResource(R.string.w9v_dislike_plain),
                                isActive = false,
                                onClick = onDislikeClick,
                                buttonSizeDp = layoutPolicy.buttonSizeDp,
                                iconSizeDp = layoutPolicy.iconSizeDp
                            )
                        }

                        if (showTopItem(com.android.purebilibili.core.store.FullscreenTopBarItem.SHARE)) {
                            // Share
                            ActionIcon(
                                glassEnabled = isFullscreen || glassControls,
                                icon = Icons.Outlined.Share,
                                contentDescription = stringResource(R.string.w9v_share),
                                modifier = shareMenuSource?.let { Modifier.appGlassMenuSource(it, onOpen = onShareClick) } ?: Modifier,
                                count = visibleCount(com.android.purebilibili.core.store.FullscreenActionCount.SHARE, shareCount),
                                isActive = false,
                                onClick = onShareClick,
                                buttonSizeDp = layoutPolicy.buttonSizeDp,
                                iconSizeDp = layoutPolicy.iconSizeDp
                            )
                        }
                    }

                    if (onAudioClick != null && isLandscapeFullscreen &&
                        showTopItem(com.android.purebilibili.core.store.FullscreenTopBarItem.AUDIO)
                    ) {
                        ActionIcon(
                            glassEnabled = isFullscreen || glassControls,
                            icon = Icons.Outlined.Headphones,
                            contentDescription = stringResource(R.string.w9v_entry_listen_video),
                            isActive = false,
                            onClick = onAudioClick,
                            buttonSizeDp = layoutPolicy.buttonSizeDp,
                            iconSizeDp = layoutPolicy.iconSizeDp
                        )
                    }

                    if (showCastButton && showTopItem(com.android.purebilibili.core.store.FullscreenTopBarItem.CAST)) {
                        ActionIcon(
                            glassEnabled = isFullscreen || glassControls,
                            icon = Icons.Outlined.Cast,
                            contentDescription = stringResource(R.string.w9v_entry_cast),
                            isActive = false,
                            onClick = onCastClick,
                            buttonSizeDp = layoutPolicy.buttonSizeDp,
                            iconSizeDp = layoutPolicy.iconSizeDp
                        )
                    }

                    val nearbyHandoff = if (com.android.purebilibili.feature.nearby.NEARBY_HANDOFF_ENABLED) {
                        com.android.purebilibili.feature.nearby.LocalNearbyHandoff.current
                    } else null
                    if (nearbyHandoff != null &&
                        showTopItem(com.android.purebilibili.core.store.FullscreenTopBarItem.NEARBY_HANDOFF)
                    ) {
                        PlayerControlGlassDock(
                            enabled = isFullscreen || glassControls,
                            shape = androidx.compose.foundation.shape.CircleShape,
                        ) {
                            AppIconButton(
                                onClick = nearbyHandoff.openDevices,
                                modifier = Modifier.size(layoutPolicy.buttonSizeDp.dp),
                            ) {
                                com.android.purebilibili.feature.nearby.NearbyTopBarIconContent(
                                    tint = Color.White,
                                    iconSize = layoutPolicy.iconSizeDp.dp,
                                )
                            }
                        }
                    }

                    if (onCommentClick != null && showTopItem(com.android.purebilibili.core.store.FullscreenTopBarItem.COMMENT)) {
                        ActionIcon(
                            glassEnabled = isFullscreen || glassControls,
                            icon = Icons.Outlined.Comment,
                            contentDescription = stringResource(R.string.w9v_comment_section),
                            count = visibleCount(com.android.purebilibili.core.store.FullscreenActionCount.COMMENT, commentCount),
                            isActive = false,
                            onClick = onCommentClick,
                            buttonSizeDp = layoutPolicy.buttonSizeDp,
                            iconSizeDp = layoutPolicy.iconSizeDp
                        )
                    }

                    if (onAiSummaryClick != null && showTopItem(com.android.purebilibili.core.store.FullscreenTopBarItem.AI_SUMMARY)) {
                        PlayerControlGlassDock(
                            enabled = isFullscreen || glassControls,
                            shape = androidx.compose.foundation.shape.CircleShape,
                        ) {
                            AppIconButton(
                                onClick = onAiSummaryClick,
                                modifier = Modifier.size(layoutPolicy.buttonSizeDp.dp),
                            ) {
                                com.android.purebilibili.core.ui.ClientAiSummaryIcon(
                                    modifier = Modifier.size(layoutPolicy.iconSizeDp.dp),
                                    description = stringResource(R.string.w9v_entry_ai_summary),
                                )
                            }
                        }
                    }

                    // More (Three dots)
                    if (!separateGlassMore) {
                        PlayerControlGlassDock(enabled = glassControls, shape = androidx.compose.foundation.shape.CircleShape) {
                            AppIconButton(
                                onClick = onMoreClick,
                                modifier = Modifier.size(layoutPolicy.buttonSizeDp.dp)
                            ) {
                                AppIcon(
                                    imageVector = Icons.Outlined.MoreVert,
                                    contentDescription = stringResource(R.string.w9v_more),
                                    tint = Color.White,
                                    modifier = Modifier.size(layoutPolicy.iconSizeDp.dp)
                                )
                            }
                        }
                    }
                }
            }
            if (separateGlassMore) {
                // 标题与操作底板都避开黑边，独立圆钮保留屏幕安全区位置。
                Spacer(modifier = Modifier.layout { _, constraints ->
                    val bounds = videoContentBounds.value
                    val origin = rowOrigin
                    val defaultGap = PlayerChromeLayout.ActionGapDp.dp.roundToPx()
                    val actionEndGap = if (bounds != null && origin != null && rowWidthPx > 0) {
                        kotlin.math.ceil(origin.x + rowWidthPx -
                            layoutPolicy.buttonSizeDp.dp.toPx() - bounds.right + 12.dp.toPx()).toInt()
                    } else defaultGap
                    val gap = maxOf(defaultGap, actionEndGap).coerceIn(0, constraints.maxWidth)
                    layout(gap, 0) {}
                })
                PlayerControlGlassDock(
                    enabled = true,
                    shape = androidx.compose.foundation.shape.CircleShape,
                ) {
                    AppIconButton(
                        onClick = onMoreClick,
                        modifier = Modifier.size(layoutPolicy.buttonSizeDp.dp),
                    ) {
                        AppIcon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = stringResource(R.string.w9v_more),
                            tint = Color.White,
                            modifier = Modifier.size(layoutPolicy.iconSizeDp.dp),
                        )
                    }
                }
            }
        }

        if (!isFullscreen && shouldShowLandscapeMetaRow(statusInfo.isVisible, onlineCount)) {
            Column(
                modifier = Modifier.padding(
                    start = layoutPolicy.onlineCountStartPaddingDp.dp,
                    top = layoutPolicy.timeBottomSpacingDp.dp
                ),
                verticalArrangement = Arrangement.spacedBy(layoutPolicy.onlineCountTopPaddingDp.dp)
            ) {
                statusInfo.battery?.let { battery ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BatteryStatusIcon(
                            state = battery,
                            modifier = Modifier.size(
                                width = (layoutPolicy.timeFontSp + 14).dp,
                                height = (layoutPolicy.timeFontSp + 4).dp
                            )
                        )
                        AppText(
                            text = battery.displayText,
                            color = resolveBatteryStatusTint(battery).copy(alpha = 0.95f),
                            fontSize = layoutPolicy.timeFontSp.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        statusInfo.currentTimeText?.let { timeText ->
                            AppText(
                                text = timeText,
                                color = Color.White.copy(alpha = 0.88f),
                                fontSize = layoutPolicy.timeFontSp.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                } ?: statusInfo.currentTimeText?.let { timeText ->
                    AppText(
                        text = timeText,
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = layoutPolicy.timeFontSp.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                if (onlineCount.isNotEmpty()) {
                    val color = Color.White.copy(alpha = 0.8f)
                    VideoOnlineCountLabel(color = color) {
                        AppText(
                            text = onlineCount,
                            color = color,
                            fontSize = layoutPolicy.onlineCountFontSp.sp,
                            fontWeight = FontWeight.Normal,
                        )
                    }
                }
            }
        }
    }
}

/** Collapse the whole horizontal title capsule before the action dock squeezes its content. */
@Composable
private fun AdaptivePlayerTitleInfoDock(
    title: String,
    statusInfo: LandscapeTopStatusInfo,
    onlineCount: String,
    modifier: Modifier = Modifier,
    alignedGlassHeight: Dp? = null,
) {
    val motionEnabled = LocalComponentMotionEnabled.current
    val layoutDirection = LocalLayoutDirection.current
    val textMeasurer = rememberTextMeasurer()
    val baseTextStyle = if (com.android.purebilibili.core.theme.LocalAppUiStyle.current ==
        com.android.purebilibili.core.theme.AppUiStyle.MIUIX) {
        top.yukonga.miuix.kmp.theme.MiuixTheme.textStyles.main
    } else LocalTextStyle.current
    val metaTextStyle = baseTextStyle.copy(fontSize = 11.sp, lineHeight = 14.sp)
    val density = LocalDensity.current
    // 最小宽度按当前主题真实字形预留完整状态；时间变化与宽度动画都不能裁掉分钟。
    val minimumStatusWidth = with(density) {
        val battery = statusInfo.battery
        val batteryWidth = if (battery != null) {
            22.dp + 6.dp + textMeasurer.measure(
                battery.displayText, style = metaTextStyle, maxLines = 1, softWrap = false,
            ).size.width.toDp()
        } else 0.dp
        val time = statusInfo.currentTimeText?.takeIf { it.isNotBlank() }
        val timeWidth = if (time != null) {
            listOf(time, "88:88", "23:59", "00:00").maxOf { value ->
                textMeasurer.measure(value, style = metaTextStyle, maxLines = 1, softWrap = false).size.width
            }.toDp()
        } else 0.dp
        batteryWidth + timeWidth + (if (battery != null && time != null) 6.dp else 0.dp) + 32.dp
    }
    // 两行取较宽者作为内容宽度，避免短标题沿用长标题的固定胶囊长度。
    val naturalWidth = with(density) {
        val titleWidth = textMeasurer.measure(
            title,
            style = baseTextStyle.copy(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            softWrap = false,
        ).size.width.toDp()
        val metaParts = listOfNotNull(
            statusInfo.battery?.displayText,
            statusInfo.currentTimeText?.takeIf { it.isNotBlank() },
            onlineCount.takeIf { it.isNotBlank() },
        )
        val metaWidth = metaParts.sumOf { textMeasurer.measure(
            it, style = metaTextStyle, maxLines = 1, softWrap = false,
        ).size.width }.toDp() +
            (if (statusInfo.battery != null) 28.dp else 0.dp) +
            (if (onlineCount.isNotBlank()) VideoOnlineCountLeadingWidth else 0.dp) +
            (6 * (metaParts.size - 1).coerceAtLeast(0)).dp
        maxOf(maxOf(titleWidth, metaWidth) + 32.dp, minimumStatusWidth)
    }
    BoxWithConstraints(
        modifier = modifier.heightIn(min = alignedGlassHeight ?: 48.dp),
        contentAlignment = if (layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl) {
            Alignment.CenterEnd
        } else {
            Alignment.CenterStart
        },
    ) {
        // Use the actual player slot: side panes can leave much less room than the window.
        // Keep a circular glass affordance at the collapsed endpoint so the title does not
        // vanish into an unexplained gap beside the back button.
        val hasRoom = maxWidth >= maxOf(minimumStatusWidth, PlayerChromeLayout.CircularButtonSizeDp.dp)
        val collapsedSize = PlayerChromeLayout.CircularButtonSizeDp.dp
        val targetWidth = if (hasRoom) naturalWidth.coerceIn(maxOf(collapsedSize, minimumStatusWidth), maxOf(minimumStatusWidth, maxWidth.coerceAtMost(420.dp))) else collapsedSize
        val animatedWidth = animateFloatAsState(
            targetValue = targetWidth.value,
            animationSpec = if (motionEnabled) appPressHighlightPressSpec() else snap(),
            label = "playerTitleHorizontalWidth",
        )
        val expandedFraction = animateFloatAsState(
            targetValue = if (hasRoom) 1f else 0f,
            animationSpec = if (motionEnabled) appPressHighlightPressSpec() else snap(),
            label = "playerTitleHorizontalContent",
        )
        val dockWidth = animatedWidth.value
            .coerceIn(
                (if (hasRoom) maxOf(collapsedSize, minimumStatusWidth) else collapsedSize).value,
                maxWidth.coerceAtLeast(collapsedSize).value,
            )
            .dp
        Box(
            modifier = Modifier
                .width(dockWidth)
                // The dock owns its rounded shell and elastic transform. Clipping this
                // stationary slot cuts off the capsule and labels during either drag axis.
                .heightIn(min = alignedGlassHeight ?: 48.dp),
            contentAlignment = if (layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl) {
                Alignment.CenterEnd
            } else {
                Alignment.CenterStart
            },
        ) {
            PlayerTitleInfoDock(
                title = title,
                statusInfo = statusInfo,
                onlineCount = onlineCount,
                alignedGlassHeight = alignedGlassHeight,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = expandedFraction.value.coerceIn(0f, 1f) },
            )
            PlayerControlGlassDock(
                enabled = true,
                modifier = Modifier
                    .requiredSize(collapsedSize)
                    .graphicsLayer { alpha = (1f - expandedFraction.value).coerceIn(0f, 1f) },
                shape = androidx.compose.foundation.shape.CircleShape,
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().heightIn(min = alignedGlassHeight ?: 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(
                        imageVector = Icons.Outlined.MoreHoriz,
                        contentDescription = stringResource(R.string.w9v_video_title_cd),
                        tint = Color.White.copy(alpha = 0.82f),
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
}

/**
 * A finite width keeps the title from displacing the action dock. Long titles scroll inside that
 * width while motion is enabled (the pre-liquid-glass behaviour), and fall back to a single-line
 * ellipsis when motion is off.
 */
@Composable
private fun PlayerTitleInfoDock(
    title: String,
    statusInfo: LandscapeTopStatusInfo,
    onlineCount: String,
    modifier: Modifier = Modifier,
    alignedGlassHeight: Dp? = null,
) {
    val titleMarqueeGate = com.android.purebilibili.core.ui.rememberDecorativeAnimationGate()
    PlayerControlGlassDock(
        enabled = true,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .then(
                    alignedGlassHeight?.let { Modifier.height(it) }
                        ?: Modifier.heightIn(min = 48.dp)
                )
                .padding(
                    horizontal = 14.dp,
                    vertical = if (alignedGlassHeight != null) 3.dp else 8.dp,
                ),
            verticalArrangement = if (alignedGlassHeight != null) {
                Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
            } else {
                Arrangement.spacedBy(4.dp)
            },
        ) {
            AppText(
                text = title,
                color = Color.White,
                fontSize = 14.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                // 长标题在胶囊宽度内滚动；不可见/失焦/关闭动效后回到单行省略号。
                modifier = titleMarqueeGate.modifier.then(
                    if (titleMarqueeGate.active) Modifier.basicMarquee() else Modifier
                ),
            )
            if (shouldShowLandscapeMetaRow(statusInfo.isVisible, onlineCount)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    statusInfo.battery?.let { battery ->
                        BatteryStatusIcon(
                            state = battery,
                            modifier = Modifier.size(width = 22.dp, height = 13.dp),
                        )
                        AppText(
                            text = battery.displayText,
                            color = resolveBatteryStatusTint(battery).copy(alpha = 0.95f),
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    statusInfo.currentTimeText?.let { time ->
                        AppText(
                            text = time,
                            color = Color.White.copy(alpha = 0.86f),
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    if (onlineCount.isNotBlank()) {
                        val color = Color.White.copy(alpha = 0.72f)
                        VideoOnlineCountLabel(
                            color = color,
                            modifier = Modifier.weight(1f, fill = false),
                        ) {
                            AppText(
                                text = onlineCount,
                                color = color,
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

private val GLASS_TOP_BAR_TIME_FORMATTER: java.time.format.DateTimeFormatter =
    java.time.format.DateTimeFormatter.ofPattern("HH:mm")

private fun formatCurrentTime(): String =
    java.time.LocalTime.now().format(GLASS_TOP_BAR_TIME_FORMATTER)

private fun resolveBatteryLevelPercent(context: Context): Int? {
    return runCatching {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        if (level < 0 || scale <= 0) return@runCatching null
        (level * 100f / scale).toInt().coerceIn(0, 100)
    }.getOrNull()
}

@Composable
private fun BatteryStatusIcon(
    state: LandscapeBatteryVisualState,
    modifier: Modifier = Modifier
) {
    val tint = resolveBatteryStatusTint(state)
    Canvas(modifier = modifier) {
        val strokeWidth = size.height * 0.12f
        val terminalWidth = size.width * 0.09f
        val bodyWidth = size.width - terminalWidth - strokeWidth
        val bodyHeight = size.height * 0.76f
        val bodyTop = (size.height - bodyHeight) / 2f
        val cornerRadius = CornerRadius(bodyHeight * 0.18f, bodyHeight * 0.18f)
        val innerPadding = strokeWidth * 1.1f
        val fillWidth = ((bodyWidth - innerPadding * 2f) * state.fillFraction).coerceAtLeast(0f)

        drawRoundRect(
            color = Color.White.copy(alpha = 0.92f),
            topLeft = Offset(0f, bodyTop),
            size = Size(bodyWidth, bodyHeight),
            cornerRadius = cornerRadius,
            style = Stroke(width = strokeWidth)
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.92f),
            topLeft = Offset(bodyWidth + strokeWidth * 0.35f, size.height * 0.34f),
            size = Size(terminalWidth, size.height * 0.28f),
            cornerRadius = CornerRadius(terminalWidth / 2f, terminalWidth / 2f)
        )
        if (fillWidth > 0f) {
            drawRoundRect(
                color = tint,
                topLeft = Offset(innerPadding, bodyTop + innerPadding),
                size = Size(fillWidth, bodyHeight - innerPadding * 2f),
                cornerRadius = CornerRadius(cornerRadius.x / 1.5f, cornerRadius.y / 1.5f)
            )
        }
    }
}

private fun resolveBatteryStatusTint(
    state: LandscapeBatteryVisualState
): Color {
    return when (state.chargeTone) {
        BatteryChargeTone.CRITICAL -> MediaContrastPalette.Error
        BatteryChargeTone.LOW -> MediaContrastPalette.Warning
        BatteryChargeTone.NORMAL -> Color.White.copy(alpha = 0.92f)
    }
}

@Composable
private fun ActionIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    isActive: Boolean,
    onClick: () -> Unit,
    buttonSizeDp: Int = 32,
    iconSizeDp: Int = 24,
    enabled: Boolean = true,
    glassEnabled: Boolean = false,
    count: Long? = null,
    modifier: Modifier = Modifier,
) {
    CountedPlayerAction(count = count, iconSize = iconSizeDp.dp, modifier = modifier) {
        PlayerControlGlassDock(enabled = glassEnabled && enabled, shape = androidx.compose.foundation.shape.CircleShape) {
            AppIconButton(
                onClick = onClick,
                enabled = enabled,
                modifier = Modifier.size(buttonSizeDp.dp)
            ) {
                AppIcon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = if (!enabled) Color.White.copy(alpha = 0.38f) else if (isActive) AppContentColors.accent() else Color.White,
                    modifier = Modifier.size(iconSizeDp.dp)
                )
            }
        }
    }
}

/** Reserve the real video's right black bar plus a small margin for glass refraction. */
internal fun resolveTopActionsVideoInsetPx(
    rowLeftPx: Float,
    rowWidthPx: Int,
    videoRightPx: Float,
    clearancePx: Int,
): Int = kotlin.math.ceil((rowLeftPx + rowWidthPx - videoRightPx + clearancePx).toDouble())
    .toInt()
    .coerceIn(0, (rowWidthPx * 0.4f).toInt().coerceAtLeast(0))
