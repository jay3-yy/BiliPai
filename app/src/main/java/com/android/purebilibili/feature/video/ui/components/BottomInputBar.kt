package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.core.ui.components.appActionClickable
import com.android.purebilibili.core.ui.components.appActionWithFeedback

import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.components.AppFloatingActionButton
import com.android.purebilibili.core.ui.BottomBarScrollHideIntent
import com.android.purebilibili.core.ui.BottomBarScrollHideState
import com.android.purebilibili.core.ui.BottomBarScrollHideTopRevealPx
import com.android.purebilibili.core.ui.reduceBottomBarScrollHideDelta

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.text.handwriting.handwritingDetector
import com.android.purebilibili.core.ui.components.appCombinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.outlined.Edit
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.appElasticPress
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.ui.components.AppText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.store.AppNavigationSettings
import com.android.purebilibili.core.store.HomeSettings
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.resolveGlobalLiquidGlassReuseEnabled
import com.android.purebilibili.core.theme.calculateContrastRatio
import com.android.purebilibili.core.ui.rememberAppBookmarkIcon
import com.android.purebilibili.core.ui.rememberAppCoinIcon
import com.android.purebilibili.core.ui.rememberAppLikeFilledIcon
import com.android.purebilibili.core.ui.rememberAppLikeIcon
import com.android.purebilibili.core.ui.rememberAppShareIcon
import com.android.purebilibili.feature.home.components.BottomBarMatchedReusableLiquidDock
import com.android.purebilibili.feature.home.components.resolveFloatingDockGeometryScale
import com.android.purebilibili.feature.home.components.resolveSharedBottomBarCapsuleShape
import com.android.purebilibili.feature.settings.rememberSettingsHomeConfiguration
import top.yukonga.miuix.kmp.blur.Backdrop
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

internal const val BOTTOM_INPUT_BAR_PLACEHOLDER_MIN_CONTRAST = 4.5f

internal fun resolveBottomInputBarPlaceholderTextColor(
    inputContainerColor: Color,
    onSurfaceColor: Color,
    onSurfaceVariantColor: Color
): Color {
    return listOf(
        onSurfaceColor,
        onSurfaceVariantColor,
        if (inputContainerColor.luminance() < 0.5f) Color.White else Color.Black
    ).firstOrNull { candidate ->
        calculateContrastRatio(candidate, inputContainerColor) >= BOTTOM_INPUT_BAR_PLACEHOLDER_MIN_CONTRAST
    } ?: onSurfaceColor
}

/** The caller supplies the effective glass setting for this comment entry. */
internal fun shouldUseFloatingLiquidBottomInputBar(
    androidNativeLiquidGlassEnabled: Boolean
): Boolean = resolveGlobalLiquidGlassReuseEnabled(androidNativeLiquidGlassEnabled)

@Composable
internal fun rememberVideoCommentBarGlassEnabled(): Boolean {
    val context = LocalContext.current
    val homeSettings by remember(context) { SettingsManager.getHomeSettings(context) }
        .collectAsStateWithLifecycle(initialValue = remember { SettingsManager.getInitialHomeSettings() })
    return shouldUseFloatingLiquidBottomInputBar(homeSettings.commentBarGlassEnabled)
}

private val CommentReplyButtonMargin = AppSpacingTokens.Large
private val CommentReplyButtonMaxHeight = 60.dp
private val CompactCommentButtonHeight = 48.dp

@Composable
private fun commentReplyButtonInsets(): WindowInsets =
    WindowInsets.navigationBars.union(WindowInsets.displayCutout)

@Composable
internal fun commentReplyButtonBottomInset(): Dp =
    commentReplyButtonInsets().asPaddingValues().calculateBottomPadding()

internal fun resolveBottomInputBarContentBottomPadding(
    showBar: Boolean,
    floatingLiquidGlass: Boolean,
    showActionButtonsFallback: Boolean,
    replyButtonBottomInset: Dp = 0.dp,
    compactCommentButton: Boolean = false,
): Dp {
    if (!showBar) {
        return if (showActionButtonsFallback) 84.dp else 12.dp
    }
    return if (compactCommentButton) {
        CompactCommentButtonHeight + CommentReplyButtonMargin + AppSpacingTokens.Small + replyButtonBottomInset
    } else if (floatingLiquidGlass) {
        112.dp
    } else {
        CommentReplyButtonMaxHeight + CommentReplyButtonMargin + AppSpacingTokens.Small + replyButtonBottomInset
    }
}

internal const val BOTTOM_INPUT_BAR_ACTIONS_MIN_WIDTH_DP = 380

internal fun shouldShowBottomInputBarActionButtons(
    showActionButtons: Boolean,
    availableWidthDp: Int
): Boolean = showActionButtons && availableWidthDp >= BOTTOM_INPUT_BAR_ACTIONS_MIN_WIDTH_DP

private const val COMMENT_DOCK_REPLY_WEIGHT = 0.9f
private const val COMMENT_DOCK_ACTIONS_WEIGHT = 1.1f
private val CommentDockGap = AppSpacingTokens.Small

@Composable
internal fun rememberCommentBarScrollVisible(
    autoHideOnScroll: Boolean,
    scrollSourceKey: Any? = Unit,
    scrollPositionProvider: () -> Pair<Int, Int>?,
): Boolean {
    var isVisible by remember(scrollSourceKey) { mutableStateOf(true) }
    val currentScrollPositionProvider by rememberUpdatedState(scrollPositionProvider)
    LaunchedEffect(autoHideOnScroll, scrollSourceKey) {
        if (!autoHideOnScroll) {
            isVisible = true
            return@LaunchedEffect
        }
        var previousPosition: Pair<Int, Int>? = null
        var scrollHideState = BottomBarScrollHideState()
        snapshotFlow { currentScrollPositionProvider() }
            .filterNotNull()
            .distinctUntilChanged()
            .collect { currentPosition ->
                val previous = previousPosition
                previousPosition = currentPosition
                if (previous == null) return@collect
                val (previousItem, previousOffset) = previous
                val (currentItem, currentOffset) = currentPosition
                if (currentItem != previousItem) {
                    scrollHideState = BottomBarScrollHideState()
                    isVisible = currentItem < previousItem
                } else {
                    val update = reduceBottomBarScrollHideDelta(
                        previousState = scrollHideState,
                        deltaY = (previousOffset - currentOffset).toFloat(),
                        isAtTop = currentItem == 0 && currentOffset < BottomBarScrollHideTopRevealPx,
                    )
                    scrollHideState = update.state
                    update.intent?.let { isVisible = it == BottomBarScrollHideIntent.SHOW }
                }
            }
    }
    return !autoHideOnScroll || isVisible
}

@Composable
internal fun BottomInputBar(
    modifier: Modifier = Modifier,
    floatingLiquidGlass: Boolean,
    isLiked: Boolean,
    likeStatusKnown: Boolean,
    isFavorited: Boolean,
    isCoined: Boolean,
    onLikeClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    onFavoriteLongClick: () -> Unit = {},
    onCoinClick: () -> Unit,
    onShareClick: () -> Unit,
    onCommentClick: () -> Unit,
    backdrop: Backdrop? = null,
    isScrollInProgressProvider: () -> Boolean = { false },
    scrollPositionProvider: () -> Pair<Int, Int>? = { null },
    showActionButtons: Boolean = true,
    compactCommentButton: Boolean = false,
    glassVisibilityState: MutableTransitionState<Boolean>? = null,
) {
    val context = LocalContext.current
    val appNavigationSettings by remember(context) {
        SettingsManager.getAppNavigationSettings(context)
    }.collectAsStateWithLifecycle(initialValue = remember { SettingsManager.getInitialAppNavigationSettings() })
    val autoHideOnScroll = appNavigationSettings.bottomBarVisibilityMode ==
        SettingsManager.BottomBarVisibilityMode.SCROLL_HIDE
    val isVisible = rememberCommentBarScrollVisible(autoHideOnScroll, scrollPositionProvider = scrollPositionProvider)
    if (!floatingLiquidGlass) {
        val reduceMotion = LocalSystemReduceMotion.current
        AnimatedVisibility(
            visible = isVisible,
            modifier = modifier.fillMaxWidth(),
            enter = if (reduceMotion) EnterTransition.None else slideInVertically { it } + fadeIn(),
            exit = if (reduceMotion) ExitTransition.None else slideOutVertically { it } + fadeOut(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        commentReplyButtonInsets().only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                    )
                    .padding(end = CommentReplyButtonMargin, bottom = CommentReplyButtonMargin),
                contentAlignment = Alignment.BottomEnd,
            ) {
                val themeConfig = LocalAppThemeConfig.current
                CompositionLocalProvider(
                    LocalAppThemeConfig provides themeConfig.copy(liquidGlassEnabled = false),
                ) {
                    if (compactCommentButton) {
                        AppSurface(
                            onClick = onCommentClick,
                            shape = AppShapes.container(ContainerLevel.Pill),
                            color = AppSurfaceTokens.cardContainer(),
                            shadowElevation = 3.dp,
                            modifier = Modifier
                                .height(CompactCommentButtonHeight)
                                .handwritingDetector { onCommentClick() },
                        ) {
                            CommentEntryBarContent(
                                textColor = AppContentColors.primaryText(),
                                iconSize = 20.dp,
                                iconSpacing = 6.dp,
                                textStyle = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.fillMaxHeight().padding(horizontal = 16.dp),
                            )
                        }
                    } else {
                        AppFloatingActionButton(onClick = onCommentClick) {
                            AppIcon(
                                imageVector = Icons.AutoMirrored.Filled.Reply,
                                contentDescription = stringResource(R.string.w10v_send_comment),
                            )
                        }
                    }
                }
            }
        }
        return
    }

    BoxWithConstraints(modifier = modifier) {
        val availableWidthDp = maxWidth.value.toInt()
        val effectiveShowActionButtons = shouldShowBottomInputBarActionButtons(
            showActionButtons = showActionButtons && !compactCommentButton,
            availableWidthDp = availableWidthDp,
        )
        val compactOnScroll = effectiveShowActionButtons &&
            appNavigationSettings.bottomBarVisibilityMode == SettingsManager.BottomBarVisibilityMode.ALWAYS_VISIBLE &&
            rememberSettingsHomeConfiguration().linkedDockMergeOnScrollEnabled
        val compact = if (compactOnScroll) {
            !rememberCommentBarScrollVisible(true, scrollPositionProvider = scrollPositionProvider)
        } else null
        val dockVisibility = glassVisibilityState?.apply { targetState = isVisible }
            ?: rememberCommentDockVisibilityState(isVisible)
        CommentDockVisibility(
            visibilityState = dockVisibility,
            glassEnabled = true,
            mergeOnExit = autoHideOnScroll && effectiveShowActionButtons,
            compact = compact,
        ) { barModifier, mergeProgress, interactionsEnabled, actionsEnabled ->
            FloatingLiquidBottomInputBar(
                modifier = barModifier,
                backdrop = backdrop,
                isLiked = isLiked,
                likeStatusKnown = likeStatusKnown,
                isFavorited = isFavorited,
                isCoined = isCoined,
                onLikeClick = onLikeClick,
                onFavoriteClick = onFavoriteClick,
                onFavoriteLongClick = onFavoriteLongClick,
                onCoinClick = onCoinClick,
                onShareClick = onShareClick,
                onCommentClick = onCommentClick,
                isScrollInProgressProvider = isScrollInProgressProvider,
                showActionButtons = effectiveShowActionButtons,
                compactCommentButton = compactCommentButton,
                mergeProgress = mergeProgress,
                mergeTowardStart = compactOnScroll,
                interactionsEnabled = interactionsEnabled,
                actionsEnabled = actionsEnabled,
            )
        }
    }
}

@Composable
internal fun CommentEntryBarContent(
    textColor: Color,
    iconSize: Dp,
    iconSpacing: Dp,
    textStyle: TextStyle,
    modifier: Modifier = Modifier,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(iconSpacing),
    ) {
        AppIcon(
            imageVector = Icons.Outlined.Edit,
            contentDescription = null,
            tint = textColor,
            modifier = Modifier.size(iconSize),
        )
        AppText(
            text = stringResource(R.string.w10v_send_comment),
            modifier = if (trailingContent != null) Modifier.weight(1f, fill = false) else Modifier,
            color = textColor,
            style = textStyle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        trailingContent?.invoke()
    }
}

@Composable
private fun FloatingLiquidBottomInputBar(
    modifier: Modifier,
    backdrop: Backdrop?,
    isLiked: Boolean,
    likeStatusKnown: Boolean,
    isFavorited: Boolean,
    isCoined: Boolean,
    onLikeClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    onFavoriteLongClick: () -> Unit = {},
    onCoinClick: () -> Unit,
    onShareClick: () -> Unit,
    onCommentClick: () -> Unit,
    isScrollInProgressProvider: () -> Boolean,
    showActionButtons: Boolean = true,
    compactCommentButton: Boolean,
    mergeProgress: (() -> Float)?,
    mergeTowardStart: Boolean,
    interactionsEnabled: Boolean,
    actionsEnabled: Boolean,
) {
    com.android.purebilibili.core.ui.components.ProvideAppElasticFeedback {
        val shellShape = resolveSharedBottomBarCapsuleShape()
        val inputTextColor = resolveBottomInputBarPlaceholderTextColor(
            inputContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            onSurfaceColor = AppContentColors.primaryText(),
            onSurfaceVariantColor = AppContentColors.secondaryText()
        )
        val barInsets = if (compactCommentButton) {
            Modifier
                .windowInsetsPadding(
                    commentReplyButtonInsets().only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                )
                .padding(end = CommentReplyButtonMargin, bottom = CommentReplyButtonMargin)
        } else {
            val navigationBarBottomPadding = WindowInsets.navigationBars
                .asPaddingValues()
                .calculateBottomPadding()
            Modifier
                .padding(start = 24.dp, end = 24.dp, bottom = 12.dp + navigationBarBottomPadding)
                .widthIn(max = if (showActionButtons) 360.dp else 420.dp)
                .fillMaxWidth()
        }
        val replyHeight = if (compactCommentButton) CompactCommentButtonHeight else 44.dp
        val (replyMotion, actionMotion) =
            rememberCommentDockCapsuleModifiers(mergeProgress, CommentDockGap, mergeTowardStart)

        Box(
            modifier = modifier.fillMaxWidth(),
            contentAlignment = if (compactCommentButton) Alignment.BottomEnd else Alignment.BottomCenter
        ) {
            // Keep the gesture area transparent so the detail list can draw beneath it.
            // Only the interactive capsules are inset; the page already owns the background.
            Row(
                modifier = barInsets,
                horizontalArrangement = if (showActionButtons) Arrangement.spacedBy(CommentDockGap) else Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 胶囊按各自高度缩放透镜。融合时操作胶囊把轮廓交给回复胶囊。
                BottomBarMatchedReusableLiquidDock(
                    shape = shellShape,
                    // Wrap the whole shell, not just its clickable content.
                    modifier = when {
                        compactCommentButton -> Modifier
                        showActionButtons -> Modifier.weight(COMMENT_DOCK_REPLY_WEIGHT)
                        else -> Modifier.fillMaxWidth()
                    }.height(replyHeight).then(replyMotion),
                    backdrop = backdrop,
                    reuseEnabled = true,
                    materialEnabled = true,
                    useNeutralLiquidContainer = true,
                    captureShellForContent = false,
                    elasticFeedbackEnabled = interactionsEnabled,
                    drawShellLens = true,
                    shellLensIntensity = resolveFloatingDockGeometryScale(replyHeight.value),
                    isScrollInProgressProvider = isScrollInProgressProvider,
                ) {
                    CommentEntryBarContent(
                        textColor = inputTextColor,
                        iconSize = 20.dp,
                        iconSpacing = 6.dp,
                        textStyle = MaterialTheme.typography.bodyMedium,
                        modifier = (if (compactCommentButton) Modifier.fillMaxHeight() else Modifier.fillMaxSize())
                            .then(
                                if (interactionsEnabled) {
                                    Modifier.handwritingDetector { onCommentClick() }
                                } else {
                                    Modifier
                                },
                            )
                            .appActionClickable(enabled = interactionsEnabled, role = Role.Button) { onCommentClick() }
                            .padding(horizontal = if (showActionButtons) 12.dp else 16.dp),
                    )
                }

                if (showActionButtons) {
                    BottomBarMatchedReusableLiquidDock(
                        shape = shellShape,
                        modifier = Modifier
                            .weight(COMMENT_DOCK_ACTIONS_WEIGHT)
                            .height(44.dp)
                            .then(actionMotion)
                            .commentDockActionSemantics(actionsEnabled),
                        shellModifier = Modifier.commentDockActionShellFade(mergeProgress, mergeTowardStart),
                        backdrop = backdrop,
                        reuseEnabled = true,
                        materialEnabled = true,
                        useNeutralLiquidContainer = true,
                        captureShellForContent = false,
                        elasticFeedbackEnabled = actionsEnabled,
                        drawShellLens = true,
                        shellLensIntensity = resolveFloatingDockGeometryScale(44f),
                        isScrollInProgressProvider = isScrollInProgressProvider,
                    ) {
                        BottomInputBarActionButtons(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp, vertical = 6.dp),
                            itemSize = 32.dp,
                            iconSize = 19.dp,
                            spreadItems = true,
                            elasticFeedbackEnabled = false,
                            interactionsEnabled = actionsEnabled,
                            mergeProgress = mergeProgress,
                            favoriteIcon = rememberAppBookmarkIcon(),
                            coinIcon = rememberAppCoinIcon(),
                            likeIcon = rememberAppLikeIcon(),
                            likeFilledIcon = rememberAppLikeFilledIcon(),
                            shareIcon = rememberAppShareIcon(),
                            isLiked = isLiked,
                            likeStatusKnown = likeStatusKnown,
                            isFavorited = isFavorited,
                            isCoined = isCoined,
                            onLikeClick = onLikeClick,
                            onFavoriteClick = onFavoriteClick,
                            onFavoriteLongClick = onFavoriteLongClick,
                            onCoinClick = onCoinClick,
                            onShareClick = onShareClick,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomInputBarActionButtons(
    modifier: Modifier = Modifier,
    itemSize: Dp = 48.dp,
    iconSize: Dp = 24.dp,
    itemSpacing: Dp = 4.dp,
    spreadItems: Boolean = false,
    elasticFeedbackEnabled: Boolean = true,
    interactionsEnabled: Boolean,
    mergeProgress: (() -> Float)?,
    favoriteIcon: ImageVector,
    coinIcon: ImageVector,
    likeIcon: ImageVector,
    likeFilledIcon: ImageVector,
    shareIcon: ImageVector,
    isLiked: Boolean,
    likeStatusKnown: Boolean,
    isFavorited: Boolean,
    isCoined: Boolean,
    onLikeClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    onFavoriteLongClick: () -> Unit = {},
    onCoinClick: () -> Unit,
    onShareClick: () -> Unit,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = if (spreadItems) {
            Arrangement.SpaceEvenly
        } else {
            Arrangement.spacedBy(itemSpacing)
        },
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconActionButton(
            modifier = Modifier.commentDockActionFade(mergeProgress, index = 0),
            icon = if (likeStatusKnown && isLiked) likeFilledIcon else likeIcon,
            label = stringResource(if (likeStatusKnown) R.string.w10v_like else R.string.w10v_like_status_pending),
            tint = if (likeStatusKnown && isLiked) AppContentColors.accent() else AppContentColors.primaryText(),
            onClick = onLikeClick,
            itemSize = itemSize,
            enabled = interactionsEnabled,
            elasticFeedbackEnabled = elasticFeedbackEnabled,
            iconSize = iconSize,
            showLabel = false
        )
        IconActionButton(
            modifier = Modifier.commentDockActionFade(mergeProgress, index = 1),
            icon = coinIcon,
            label = stringResource(R.string.w10v_coin),
            tint = if (isCoined) AppContentColors.accent() else AppContentColors.primaryText(),
            onClick = onCoinClick,
            itemSize = itemSize,
            enabled = interactionsEnabled,
            elasticFeedbackEnabled = elasticFeedbackEnabled,
            iconSize = iconSize,
            showLabel = false
        )
        IconActionButton(
            modifier = Modifier.commentDockActionFade(mergeProgress, index = 2),
            icon = favoriteIcon,
            label = stringResource(R.string.w10v_favorite),
            tint = if (isFavorited) AppContentColors.accent() else AppContentColors.primaryText(),
            onClick = onFavoriteClick,
            onLongClick = onFavoriteLongClick,
            itemSize = itemSize,
            enabled = interactionsEnabled,
            elasticFeedbackEnabled = elasticFeedbackEnabled,
            iconSize = iconSize,
            showLabel = false
        )
        com.android.purebilibili.feature.video.share.VideoShareActionAnchor(
            onClick = onShareClick,
            enabled = interactionsEnabled,
        ) { anchoredShare ->
            IconActionButton(
                modifier = Modifier.commentDockActionFade(mergeProgress, index = 3),
                icon = shareIcon,
                label = stringResource(R.string.w10v_share),
                tint = AppContentColors.primaryText(),
                onClick = anchoredShare,
                itemSize = itemSize,
                enabled = interactionsEnabled,
                elasticFeedbackEnabled = elasticFeedbackEnabled,
                iconSize = iconSize,
                showLabel = false
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun IconActionButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    itemSize: Dp,
    iconSize: Dp,
    modifier: Modifier = Modifier,
    showLabel: Boolean = false,
    elasticFeedbackEnabled: Boolean = true,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
) {
    com.android.purebilibili.core.ui.components.ProvideAppElasticFeedback {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = modifier
                .sizeIn(minWidth = itemSize, minHeight = itemSize)
                .appElasticPress(
                    enabled = elasticFeedbackEnabled && enabled,
                    dragEnabled = onLongClick == null,
                )
                .then(
                    if (onLongClick != null) {
                        Modifier.appCombinedClickable(
                            enabled = enabled,
                            role = Role.Button,
                            onClick = appActionWithFeedback(onClick),
                            onLongClick = onLongClick,
                        )
                    } else {
                        Modifier.appActionClickable(enabled = enabled, role = Role.Button, onClick = onClick)
                    }
                )
                .padding(4.dp)
        ) {
            AppIcon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(iconSize)
            )
            if (showLabel) {
                Spacer(modifier = Modifier.height(2.dp))
                AppText(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = tint
                )
            }
        }
    }
}
