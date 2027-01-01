package com.android.purebilibili.feature.video.ui.overlay

import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.feature.video.ui.components.favoriteFolderMenuSource
import com.android.purebilibili.core.util.HapticType
import com.android.purebilibili.core.util.rememberHapticFeedback
import com.android.purebilibili.core.ui.components.appActionWithFeedback

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.os.BatteryManager
import com.android.purebilibili.core.ui.components.appGlassMenuSource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.basicMarquee
import com.android.purebilibili.core.ui.components.appCombinedClickable
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import com.android.purebilibili.core.ui.components.appHorizontalScroll as horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ContentScale
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.ui.components.rememberFollowActionWithConfirmation
import com.android.purebilibili.feature.video.ui.feedback.followActionAnchor
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.currentStateAsState
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppIcons
import androidx.compose.ui.unit.constrainHeight
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.VideoOnlineCountLabel
import com.android.purebilibili.feature.video.ui.components.PiliPlusDanmakuGlyph
import com.android.purebilibili.feature.video.ui.components.PiliPlusDanmakuSettingsIcon
import com.android.purebilibili.feature.video.ui.components.PiliPlusDanmakuSendIcon
import com.android.purebilibili.feature.video.ui.components.LocalPlayerPipEntryAction
import com.android.purebilibili.feature.video.ui.components.PlayerPipEntryAction
import com.android.purebilibili.feature.video.ui.feedback.likeBurstAnchor
import kotlinx.coroutines.delay
import java.util.Date
import java.util.Locale
import androidx.compose.material.icons.outlined.Home
import androidx.compose.ui.res.stringResource

private const val TopShortcutButtonSizeDp = 34

/**
 * Shared Android PiliPlus HeaderControl for inline/fullscreen and portrait/landscape.
 * Each button owns its material; title, status and action rows never become glass capsules.
 * Nullable actions permit isolated previews. Production callers supply every applicable handler.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TopControlBar(
    title: String,
    onlineCount: String = "",
    isFullscreen: Boolean,
    statusBarVisible: Boolean = isFullscreen,
    showBatteryLevel: Boolean = false,
    showCurrentTime: Boolean = true,
    showInteractiveActions: Boolean = true,
    likeCount: Long? = null,
    favoriteCount: Long? = null,
    commentCount: Long? = null,
    onBack: () -> Unit,
    isLiked: Boolean = false,
    likeStatusKnown: Boolean,
    isCoined: Boolean = false,
    allowDislikeAction: Boolean = true,
    onLikeClick: (() -> Unit)? = null,
    onDislikeClick: (() -> Unit)? = null,
    onCoinClick: (() -> Unit)? = null,
    shareMenuSource: com.android.purebilibili.core.ui.components.AppGlassMenuSource? = null,
    onShareClick: (() -> Unit)? = null,
    onCastClick: (() -> Unit)? = null,
    showCastButton: Boolean = true,
    onMoreClick: (() -> Unit)? = null,
    isFavorited: Boolean = false,
    onFavoriteClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    isPortrait: Boolean = LocalConfiguration.current.orientation == Configuration.ORIENTATION_PORTRAIT,
    horizontalScreen: Boolean = true,
    isFileSource: Boolean = false,
    isUgc: Boolean = true,
    onHomeClick: (() -> Unit)? = null,
    moreMenuSource: com.android.purebilibili.core.ui.components.AppGlassMenuSource? = null,
    danmakuMenuSource: com.android.purebilibili.core.ui.components.AppGlassMenuSource? = null,
    onAudioClick: (() -> Unit)? = null,
    isAudioOnly: Boolean = false,
    onSendDanmakuClick: (() -> Unit)? = null,
    danmakuEnabled: Boolean = true,
    onDanmakuToggle: (() -> Unit)? = null,
    onDanmakuSettingsClick: (() -> Unit)? = null,
    showPipButton: Boolean = false,
    onPipClick: (() -> Unit)? = null,
    onLikeLongClick: (() -> Unit)? = null,
    onFavoriteLongClick: (() -> Unit)? = null,
    isDisliked: Boolean = false,
    showSponsorSubmitButton: Boolean = false,
    sponsorSubmitDescription: String = stringResource(R.string.w9v_entry_sponsor_contribute),
    onSponsorSubmitClick: (() -> Unit)? = null,
    showSponsorSegmentsButton: Boolean = false,
    onSponsorSegmentsClick: (() -> Unit)? = null,
    onCommentClick: (() -> Unit)? = null,
    onRelatedVideosClick: (() -> Unit)? = null,
    onAiSummaryClick: (() -> Unit)? = null,
    coinCount: Long? = null,
    shareCount: Long? = null,
    commentsVisible: Boolean = false,
    relatedVideosVisible: Boolean = false,
    aiSummaryVisible: Boolean = false,
    simplifiedPortrait: Boolean = false,
    authorKey: String = "",
    authorName: String = "",
    authorFace: String = "",
    authorMid: Long = 0L,
    isFollowing: Boolean = false,
    followStatusKnown: Boolean = false,
    onFollowClick: () -> Unit = {},
    onAuthorClick: (() -> Unit)? = null,
    extraActions: (@Composable () -> Unit)? = null,
    topShortcut: (@Composable () -> Unit)? = null,
    onTopShortcutCapacityChanged: ((Boolean) -> Unit)? = null,
    showUpperBar: Boolean = true,
) {
    val policy = resolveTopControlBarLayoutPolicy(
        isPortrait = isPortrait,
        isFullscreen = isFullscreen,
        horizontalScreen = horizontalScreen,
        isFileSource = isFileSource,
        isUgc = isUgc,
        showFullscreenActionItems = showInteractiveActions,
    )
    val visibleCounts = rememberVisibleFullscreenCounts()
    val visibleTopBarItems = rememberVisibleFullscreenTopBarItems()
    val showCounts = isFullscreen
    fun visibleCount(kind: com.android.purebilibili.core.store.FullscreenActionCount, value: Long?): Long? =
        value.takeIf { showCounts && kind in visibleCounts }
    fun showTopItem(item: com.android.purebilibili.core.store.FullscreenTopBarItem): Boolean =
        shouldShowFullscreenTopBarItem(
            isFullscreen = isFullscreen,
            simplifiedPortrait = simplifiedPortrait,
            item = item,
            visibleTopBarItems = visibleTopBarItems,
        )
    val context = LocalContext.current
    val pipEntryAction = LocalPlayerPipEntryAction.current
    val pipButtonLabel = stringResource(
        if (pipEntryAction == PlayerPipEntryAction.SystemPip) R.string.w9v_entry_pip
        else R.string.w9v_entry_mini_player
    )
    val pipButtonIcon = if (pipEntryAction == PlayerPipEntryAction.SystemPip) {
        Icons.Outlined.PictureInPicture
    } else {
        Icons.Outlined.PictureInPictureAlt
    }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateAsState()
    val hostStarted = lifecycleState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)
    val clockVisible = !simplifiedPortrait && policy.showStatus && showCurrentTime &&
        showTopItem(com.android.purebilibili.core.store.FullscreenTopBarItem.STATUS)
    val batteryVisible = !simplifiedPortrait && policy.showStatus && showBatteryLevel &&
        showTopItem(com.android.purebilibili.core.store.FullscreenTopBarItem.STATUS)
    val currentTime by produceState(initialValue = formatCurrentTime(), clockVisible, hostStarted) {
        if (!shouldPollTopControlBarClock(clockVisible, hostStarted)) return@produceState
        while (true) {
            value = formatCurrentTime()
            delay((60_000L - System.currentTimeMillis() % 60_000L).coerceAtLeast(1_000L))
        }
    }
    val batteryPercent by produceState<Int?>(initialValue = null, batteryVisible, hostStarted) {
        if (!shouldPollTopControlBarBattery(batteryVisible, hostStarted)) {
            value = null
            return@produceState
        }
        while (true) {
            value = resolveBatteryLevelPercent(context)
            delay(30_000L)
        }
    }
    val glass = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled
    // 仅收紧竖屏内嵌玻璃按钮的组内间距，原生与全屏保留既有几何。
    val buttonSpacing = if (glass) {
        if (!isFullscreen && isPortrait) 2.dp else 4.dp
    } else 0.dp
    val motionEnabled = LocalComponentMotionEnabled.current
    val showPortraitAuthor = simplifiedPortrait && isFullscreen && authorName.isNotBlank()
    val showLandscapeAuthor = shouldShowLandscapeTopBarAuthor(
        isFullscreen = isFullscreen,
        isPortrait = isPortrait,
        simplifiedPortrait = simplifiedPortrait,
        authorName = authorName,
    )
    val hasTitle = policy.showTitle && (title.isNotEmpty() || showPortraitAuthor)
    val haptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.VIDEO_ACTIONS)
    val likeClick: (() -> Unit)? = onLikeClick?.let { action ->
        { haptic(HapticType.LIGHT); action() }
    }
    val triplePress = rememberPiliHeaderTriplePressState()
    val likeGesture = if (likeStatusKnown && onLikeClick != null && onLikeLongClick != null) {
        piliHeaderLikeGesture(triplePress, isLiked && isCoined && isFavorited, requireNotNull(likeClick), onLikeLongClick)
    } else null

    val tabletopUpperHeight = com.android.purebilibili.core.util.LocalTabletopVideoHostHeightDp.current
    val tabletopLowerTop = com.android.purebilibili.core.util.LocalTabletopLowerControlTopDp.current
        ?: tabletopUpperHeight
    val relocateSecondaryToTabletopLower = isFullscreen && !simplifiedPortrait && tabletopUpperHeight != null
    val showCommentBtn = onCommentClick != null &&
        showTopItem(com.android.purebilibili.core.store.FullscreenTopBarItem.COMMENT)
    val showRelatedBtn = onRelatedVideosClick != null &&
        showTopItem(com.android.purebilibili.core.store.FullscreenTopBarItem.RELATED)
    val showAiSummaryBtn = onAiSummaryClick != null &&
        showTopItem(com.android.purebilibili.core.store.FullscreenTopBarItem.AI_SUMMARY)
    val showLikeBtn = policy.showEngagement && onLikeClick != null &&
        showTopItem(com.android.purebilibili.core.store.FullscreenTopBarItem.LIKE)
    val showDislikeBtn = policy.showEngagement && policy.showDislike && allowDislikeAction && onDislikeClick != null &&
        showTopItem(com.android.purebilibili.core.store.FullscreenTopBarItem.DISLIKE)
    val showCoinBtn = policy.showEngagement && onCoinClick != null &&
        showTopItem(com.android.purebilibili.core.store.FullscreenTopBarItem.COIN)
    val showFavoriteBtn = policy.showEngagement && onFavoriteClick != null &&
        showTopItem(com.android.purebilibili.core.store.FullscreenTopBarItem.FAVORITE)
    val showShareBtn = policy.showEngagement && onShareClick != null &&
        showTopItem(com.android.purebilibili.core.store.FullscreenTopBarItem.SHARE)
    // 侧栏入口属于浏览功能，不随点赞、投币等互动快捷键一起隐藏。
    val hasSecondaryActionRow = !simplifiedPortrait &&
        (showCommentBtn || showRelatedBtn || showAiSummaryBtn || showLikeBtn || showDislikeBtn || showCoinBtn || showFavoriteBtn || showShareBtn)

    val secondaryActionRow: @Composable (Boolean, Boolean) -> Unit = { centered, addTopPadding ->
        Row(
            modifier = Modifier
                .then(if (centered) Modifier else Modifier.fillMaxWidth())
                // 两排玻璃轮廓留出独立呼吸空间；原生控件保持原有间距。
                .then(if (!centered && addTopPadding && glass) Modifier.padding(top = 6.dp) else Modifier)
                .horizontalScroll(rememberScrollState())
                // 角标伸出按钮的部分也必须位于滚动视口内；两种材质共用此边界。
                // 弹性按压会向四周撑开玻璃外壳，滚动视口需同时预留起点与底部空间。
                .padding(
                    start = PlayerActionCountStartOverflow,
                    top = PlayerActionCountTopOverflow,
                    end = resolveTopControlBarSecondaryRowEndPaddingDp(
                        isPortrait = isPortrait,
                        centered = centered,
                        countEndOverflowDp = PlayerActionCountEndOverflow.value.toInt(),
                    ).dp,
                    bottom = PlayerActionCountBottomOverflow,
                ),
            horizontalArrangement = when {
                centered && glass -> Arrangement.spacedBy(buttonSpacing, Alignment.CenterHorizontally)
                centered -> Arrangement.Center
                glass -> Arrangement.spacedBy(buttonSpacing, Alignment.End)
                else -> Arrangement.End
            },
        ) {
            if (showCommentBtn) {
                HeaderIcon(Icons.Outlined.Forum, stringResource(R.string.w9v_comment), requireNotNull(onCommentClick),
                    active = commentsVisible, iconSize = 18,
                    count = visibleCount(com.android.purebilibili.core.store.FullscreenActionCount.COMMENT, commentCount))
            }
            if (showRelatedBtn) {
                HeaderIcon(Icons.Outlined.VideoLibrary, stringResource(R.string.w9v_entry_related), requireNotNull(onRelatedVideosClick),
                    active = relatedVideosVisible, iconSize = 18)
            }
            if (showAiSummaryBtn) {
                HeaderButton(stringResource(R.string.w9v_entry_ai_summary), requireNotNull(onAiSummaryClick), active = aiSummaryVisible) {
                    com.android.purebilibili.core.ui.ClientAiSummaryIcon(
                        modifier = Modifier.size(18.dp),
                        description = null,
                    )
                }
            }
            if (showLikeBtn) {
                Box(Modifier.likeBurstAnchor()) {
                    HeaderIcon(
                        if (likeStatusKnown && isLiked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                        stringResource(if (likeStatusKnown) R.string.w9v_like else R.string.w9v_like_status_pending),
                        requireNotNull(likeClick), active = likeStatusKnown && isLiked, iconSize = 18,
                        gestureModifier = likeGesture, progressProvider = { triplePress.progress },
                        count = visibleCount(com.android.purebilibili.core.store.FullscreenActionCount.LIKE, likeCount),
                    )
                }
            }
            if (showDislikeBtn) {
                HeaderIcon(
                    if (isDisliked) Icons.Filled.ThumbDown else Icons.Outlined.ThumbDown,
                    stringResource(R.string.w9v_dislike), requireNotNull(onDislikeClick), active = isDisliked, iconSize = 18,
                )
            }
            if (showCoinBtn) {
                HeaderIcon(
                    AppIcons.BiliCoin, stringResource(R.string.w9v_coin), { haptic(HapticType.LIGHT); requireNotNull(onCoinClick)() }, active = isCoined,
                    progressProvider = { triplePress.progress }, iconSize = 18,
                    count = visibleCount(com.android.purebilibili.core.store.FullscreenActionCount.COIN, coinCount),
                )
            }
            if (showFavoriteBtn) {
                HeaderIcon(
                    if (isFavorited) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    stringResource(R.string.w9v_favorite), { haptic(HapticType.LIGHT); requireNotNull(onFavoriteClick)() }, active = isFavorited, iconSize = 18,
                    onLongClick = onFavoriteLongClick, progressProvider = { triplePress.progress },
                    modifier = Modifier.favoriteFolderMenuSource(),
                    count = visibleCount(com.android.purebilibili.core.store.FullscreenActionCount.FAVORITE, favoriteCount),
                )
            }
            if (showShareBtn) {
                val shareAction = requireNotNull(onShareClick)
                HeaderIcon(
                    Icons.Outlined.Share, stringResource(R.string.w9v_share), shareAction, iconSize = 18,
                    modifier = shareMenuSource?.let { Modifier.appGlassMenuSource(it, onOpen = shareAction) } ?: Modifier,
                    count = visibleCount(com.android.purebilibili.core.store.FullscreenActionCount.SHARE, shareCount),
                )
            }
        }
    }

    val topBarContent: @Composable (Modifier) -> Unit = { columnModifier ->
        Column(
            modifier = columnModifier
                .fillMaxWidth()
                .windowInsetsPadding(playerControlHorizontalInsets(isFullscreen, isPortrait))
                .playerControlTopSafeArea(isFullscreen, isPortrait, statusBarVisible)
                // 竖屏全屏顶栏贴近挖孔，避免控件下压遮挡视频画面。
                .padding(vertical = (when {
                    isFullscreen && isPortrait -> 4
                    !isFullscreen && isPortrait -> 8
                    else -> policy.verticalPaddingDp
                }).dp),
        ) {
            PiliHeaderSlots(
                hasTitle = hasTitle,
                allowSeparateTitleRow = isFullscreen,
                alignEdgesToTop = showPortraitAuthor,
                shortcut = topShortcut,
                shortcutWidth = TopShortcutButtonSizeDp.dp + buttonSpacing,
                onShortcutCapacityChanged = onTopShortcutCapacityChanged,
                left = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(buttonSpacing)) {
                        HeaderIcon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.w9v_back), onBack, iconSize = if (glass) 15 else 20)
                        if (onHomeClick != null && showTopItem(com.android.purebilibili.core.store.FullscreenTopBarItem.HOME)) {
                            HeaderIcon(Icons.Outlined.Home, stringResource(R.string.w9v_home), onHomeClick)
                        }
                    }
                },
                right = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(buttonSpacing)) {
                        if (glass) {
                            if (clockVisible || (batteryVisible && batteryPercent != null)) {
                                PlayerControlGlassDock(
                                    enabled = true,
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
                                ) {
                                    Row(
                                        modifier = Modifier.heightIn(min = policy.buttonHeightDp.dp).padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        if (batteryVisible) batteryPercent?.let { HeaderStatusText("$it%") }
                                        if (clockVisible) HeaderStatusText(currentTime)
                                    }
                                }
                            }
                        } else {
                            if (batteryVisible) {
                                batteryPercent?.let { HeaderStatusText("$it%") }
                                Spacer(Modifier.width(10.dp))
                            }
                            if (clockVisible) HeaderStatusText(currentTime)
                        }
                        val showAudioButton = onAudioClick != null && (
                            simplifiedPortrait ||
                                (policy.showAudio &&
                                    showTopItem(com.android.purebilibili.core.store.FullscreenTopBarItem.AUDIO))
                        )
                        if (showAudioButton) {
                            HeaderIcon(
                                icon = Icons.Outlined.Headphones,
                                description = stringResource(if (isAudioOnly) R.string.w9v_entry_exit_listen_video else R.string.w9v_entry_listen_video),
                                onClick = onAudioClick!!,
                                active = isAudioOnly,
                            )
                        }
                        if (!simplifiedPortrait && policy.showCast && showCastButton && onCastClick != null &&
                            showTopItem(com.android.purebilibili.core.store.FullscreenTopBarItem.CAST)
                        ) {
                            HeaderIcon(Icons.Outlined.Cast, stringResource(R.string.w9v_entry_cast), onCastClick)
                        }
                        val nearbyHandoff = if (com.android.purebilibili.feature.nearby.NEARBY_HANDOFF_ENABLED) {
                            com.android.purebilibili.feature.nearby.LocalNearbyHandoff.current
                        } else null
                        if (nearbyHandoff != null &&
                            showTopItem(com.android.purebilibili.core.store.FullscreenTopBarItem.NEARBY_HANDOFF)
                        ) {
                            HeaderButton(
                                description = com.android.purebilibili.feature.nearby.NEARBY_TITLE,
                                onClick = nearbyHandoff.openDevices,
                            ) {
                                com.android.purebilibili.feature.nearby.NearbyTopBarIconContent(
                                    tint = Color.White,
                                    iconSize = 20.dp,
                                )
                            }
                        }
                        if (!simplifiedPortrait && !isFileSource && showSponsorSubmitButton && onSponsorSubmitClick != null &&
                            showTopItem(com.android.purebilibili.core.store.FullscreenTopBarItem.SPONSOR)
                        ) {
                            HeaderButton(sponsorSubmitDescription, onSponsorSubmitClick) {
                                PiliPlusDanmakuGlyph("\uE814", sponsorSubmitDescription, Color.White, 20.dp)
                            }
                        }
                        if (!simplifiedPortrait && showSponsorSegmentsButton && onSponsorSegmentsClick != null &&
                            showTopItem(com.android.purebilibili.core.store.FullscreenTopBarItem.SPONSOR)
                        ) {
                            HeaderButton(stringResource(R.string.w9v_entry_sponsor_segments), onSponsorSegmentsClick) { HeaderAdvertisementIcon() }
                        }
                        if (!simplifiedPortrait && policy.showDanmakuActions) {
                            if (onSendDanmakuClick != null &&
                                showTopItem(com.android.purebilibili.core.store.FullscreenTopBarItem.SEND_DANMAKU)
                            ) {
                                HeaderButton(stringResource(R.string.w9v_entry_send_danmaku), onSendDanmakuClick) {
                                    PiliPlusDanmakuSendIcon(tint = Color.White, size = 20.dp)
                                }
                            }
                            if (onDanmakuToggle != null &&
                                showTopItem(com.android.purebilibili.core.store.FullscreenTopBarItem.DANMAKU_TOGGLE)
                            ) {
                                val description = stringResource(if (danmakuEnabled) R.string.w9v_danmaku_turn_off else R.string.w9v_danmaku_turn_on)
                                HeaderButton(description, onDanmakuToggle) {
                                    PiliPlusDanmakuGlyph(
                                        if (danmakuEnabled) "\uE803" else "\uE802",
                                        description,
                                        if (danmakuEnabled) com.android.purebilibili.core.ui.AppSurfaceTokens.primary() else Color.White,
                                        20.dp,
                                    )
                                }
                            }
                        }
                        if (!simplifiedPortrait && onDanmakuSettingsClick != null &&
                            showTopItem(com.android.purebilibili.core.store.FullscreenTopBarItem.DANMAKU_SETTINGS)
                        ) {
                            HeaderButton(stringResource(R.string.w9v_danmaku_settings_title), onDanmakuSettingsClick, modifier = danmakuMenuSource?.let { Modifier.appGlassMenuSource(it, onOpen = onDanmakuSettingsClick) } ?: Modifier) {
                                PiliPlusDanmakuSettingsIcon(tint = Color.White, size = 20.dp)
                            }
                        }
                        if (!simplifiedPortrait && showPipButton && onPipClick != null &&
                            showTopItem(com.android.purebilibili.core.store.FullscreenTopBarItem.PIP)
                        ) {
                            HeaderIcon(pipButtonIcon, pipButtonLabel, onPipClick)
                        }
                        if (!simplifiedPortrait) extraActions?.invoke()
                        if (onMoreClick != null) {
                            HeaderIcon(
                                Icons.Outlined.MoreVert,
                                stringResource(if (simplifiedPortrait) R.string.w9v_more else R.string.w9v_more_settings),
                                onMoreClick,
                                modifier = moreMenuSource?.let {
                                    Modifier.appGlassMenuSource(
                                        it,
                                        onOpen = onMoreClick,
                                        trackAnchorWhenDisabled = true,
                                    )
                                } ?: Modifier,
                            )
                        }
                    }
                },
                title = {
                    // 精简竖屏排列作者信息与单行标题；其余布局保留各自的标题材质与间距。
                    PlayerControlGlassDock(
                        enabled = glass && !simplifiedPortrait,
                        modifier = Modifier
                            .padding(horizontal = if (simplifiedPortrait) 12.dp else 0.dp)
                            .padding(end = if (isPortrait) 0.dp else 10.dp),
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
                    ) {
                        Column(
                            modifier = if (glass && !simplifiedPortrait) Modifier
                                .heightIn(min = policy.buttonHeightDp.dp)
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                            else Modifier,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            if (showPortraitAuthor) {
                                PortraitPlayerAuthorRow(
                                    authorKey = authorKey,
                                    authorName = authorName,
                                    authorFace = authorFace,
                                    isFollowing = isFollowing,
                                    followStatusKnown = followStatusKnown,
                                    onFollowClick = onFollowClick,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 6.dp),
                                )
                            }
                            val titleMarqueeGate = com.android.purebilibili.core.ui.rememberDecorativeAnimationGate()
                            AppText(
                                text = title, color = Color.White,
                                fontSize = if (showPortraitAuthor) 13.sp else policy.titleFontSp.sp,
                                lineHeight = if (showPortraitAuthor) 17.sp else 19.sp,
                                maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                                modifier = titleMarqueeGate.modifier.then(
                                    if (motionEnabled && !simplifiedPortrait && titleMarqueeGate.active) {
                                        Modifier.basicMarquee(
                                            iterations = Int.MAX_VALUE,
                                            spacing = androidx.compose.foundation.MarqueeSpacing(30.dp),
                                            velocity = 30.dp,
                                        )
                                    } else {
                                        Modifier
                                    }
                                ),
                                tapToCopyEnabled = false,
                            )
                            if (!simplifiedPortrait && onlineCount.isNotBlank()) {
                                VideoOnlineCountLabel(color = Color.White) {
                                    AppText(
                                        text = onlineCount,
                                        color = Color.White,
                                        fontSize = policy.onlineCountFontSp.sp,
                                        lineHeight = 13.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        tapToCopyEnabled = false,
                                    )
                                }
                            }
                        }
                    }
                },
            )
            if (!relocateSecondaryToTabletopLower && (showLandscapeAuthor || hasSecondaryActionRow)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (glass) Modifier.padding(top = 6.dp) else Modifier),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (showLandscapeAuthor) {
                        LandscapeTopBarAuthorCluster(
                            authorKey = authorKey,
                            authorName = authorName,
                            authorFace = authorFace,
                            isFollowing = isFollowing,
                            followStatusKnown = followStatusKnown,
                            onFollowClick = onFollowClick,
                            onAuthorClick = onAuthorClick,
                            glass = glass,
                            minHeightDp = policy.buttonHeightDp,
                        )
                    }
                    if (hasSecondaryActionRow) {
                        Box(modifier = Modifier.weight(1f)) {
                            secondaryActionRow(false, false)
                        }
                    }
                }
            } else if (relocateSecondaryToTabletopLower && showLandscapeAuthor) {
                LandscapeTopBarAuthorCluster(
                    authorKey = authorKey,
                    authorName = authorName,
                    authorFace = authorFace,
                    isFollowing = isFollowing,
                    followStatusKnown = followStatusKnown,
                    onFollowClick = onFollowClick,
                    onAuthorClick = onAuthorClick,
                    glass = glass,
                    minHeightDp = policy.buttonHeightDp,
                    modifier = Modifier.then(if (glass) Modifier.padding(top = 6.dp) else Modifier),
                )
            }
        }
    }

    PlayerControlTouchBounds(height = policy.buttonHeightDp.dp) {
        if (relocateSecondaryToTabletopLower && tabletopUpperHeight != null) {
            Box(modifier = modifier.fillMaxSize()) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = showUpperBar,
                    enter = androidx.compose.animation.fadeIn(OverlayChromeFadeSpec),
                    exit = androidx.compose.animation.fadeOut(OverlayChromeFadeSpec),
                    modifier = Modifier.align(Alignment.TopCenter),
                ) {
                    topBarContent(Modifier)
                }
                if (hasSecondaryActionRow) {
                    // 悬停全屏将次级互动快捷栏下沉到铰链下缘以下的常驻操控区，避免压住上半屏画面与物理铰链。
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(top = (tabletopLowerTop ?: tabletopUpperHeight) + 12.dp)
                            .windowInsetsPadding(playerControlHorizontalInsets(isFullscreen, isPortrait)),
                        contentAlignment = Alignment.Center,
                    ) {
                        secondaryActionRow(true, false)
                    }
                }
            }
        } else {
            topBarContent(modifier)
        }
    }
}

/** 横屏全屏顶部 UP 主信息区：头像与昵称点击可在右侧展开其投稿列表，右侧为关注/已关注按钮。 */
@Composable
internal fun LandscapeTopBarAuthorCluster(
    authorKey: String,
    authorName: String,
    authorFace: String,
    isFollowing: Boolean,
    followStatusKnown: Boolean,
    onFollowClick: () -> Unit,
    onAuthorClick: (() -> Unit)?,
    glass: Boolean,
    minHeightDp: Int,
    modifier: Modifier = Modifier,
) {
    val followAction = rememberFollowActionWithConfirmation(
        targetKey = authorKey,
        userName = authorName,
        isFollowing = followStatusKnown && isFollowing,
        onFollowClick = onFollowClick,
    )
    PlayerControlGlassDock(
        enabled = glass,
        modifier = modifier,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = minHeightDp.dp)
                .padding(horizontal = if (glass) 6.dp else 0.dp, vertical = if (glass) 2.dp else 0.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier
                    .heightIn(min = minHeightDp.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(50))
                    .then(
                        if (onAuthorClick != null) {
                            Modifier.clickable(
                                role = Role.Button,
                                onClickLabel = stringResource(R.string.vp_ov_view_up_videos_fmt, authorName),
                                onClick = onAuthorClick,
                            )
                        } else {
                            Modifier
                        }
                    )
                    .padding(end = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (authorFace.isNotBlank()) {
                    PageAwareAsyncImage(
                        model = FormatUtils.fixImageUrl(authorFace),
                        contentDescription = stringResource(R.string.w9v_author_avatar_fmt, authorName),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape),
                    )
                } else {
                    AppIcon(
                        imageVector = Icons.Outlined.AccountCircle,
                        contentDescription = stringResource(R.string.w9v_author_avatar_fmt, authorName),
                        tint = Color.White,
                        modifier = Modifier.size(26.dp),
                    )
                }
                AppText(
                    text = authorName,
                    color = Color.White,
                    fontSize = 13.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 128.dp),
                    tapToCopyEnabled = false,
                )
            }
            PlayerControlTextAction(
                text = when {
                    !followStatusKnown -> stringResource(R.string.w9v_follow_pending)
                    isFollowing -> stringResource(R.string.w9v_followed)
                    else -> stringResource(R.string.w9v_follow_plus)
                },
                description = when {
                    !followStatusKnown -> stringResource(R.string.w9v_follow_recheck)
                    isFollowing -> stringResource(R.string.w9v_followed_tap_unfollow)
                    else -> stringResource(R.string.w9v_follow_author_fmt, authorName)
                },
                onClick = followAction,
                selected = followStatusKnown && isFollowing,
                height = 28.dp,
                modifier = Modifier.followActionAnchor(),
            )
        }
    }
}

/** 竖屏全屏显示当前 UP 主；未知关注状态与未关注分开呈现，取关复用确认流程。 */
@Composable
internal fun PortraitPlayerAuthorRow(
    authorKey: String,
    authorName: String,
    authorFace: String,
    authorMid: Long = 0L,
    isFollowing: Boolean,
    followStatusKnown: Boolean,
    onFollowClick: () -> Unit,
    modifier: Modifier = Modifier,
    onAuthorClick: (() -> Unit)? = null,
    onOpenLiveRoom: ((String) -> Unit)? = null,
) {
    val followAction = rememberFollowActionWithConfirmation(
        targetKey = authorKey,
        userName = authorName,
        isFollowing = followStatusKnown && isFollowing,
        onFollowClick = onFollowClick,
    )
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.weight(1f, fill = false).then(
                if (onAuthorClick != null) Modifier
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClickLabel = stringResource(R.string.w9v_view_author_profile_fmt, authorName), onClick = onAuthorClick)
                else Modifier,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (authorFace.isNotBlank()) {
                PageAwareAsyncImage(
                    model = FormatUtils.fixImageUrl(authorFace),
                    contentDescription = stringResource(R.string.w9v_author_avatar_fmt, authorName),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .border(0.8.dp, Color.White.copy(alpha = 0.45f), CircleShape),
                )
            } else {
                AppIcon(
                    imageVector = Icons.Outlined.AccountCircle,
                    contentDescription = stringResource(R.string.w9v_author_avatar_fmt, authorName),
                    tint = Color.White,
                    modifier = Modifier.size(30.dp),
                )
            }
            AppText(
                text = authorName,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                style = TextStyle(
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.6f),
                        offset = Offset(0f, 1.5f),
                        blurRadius = 6f,
                    ),
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
                tapToCopyEnabled = false,
            )
        }
        if (authorMid > 0L) {
            com.android.purebilibili.feature.video.ui.section.VideoOwnerLiveBadge(
                ownerMid = authorMid,
                modifier = Modifier.padding(start = 2.dp),
                onOpenLiveRoom = onOpenLiveRoom,
            )
        }
        val followSelected = followStatusKnown && isFollowing
        val followLabel = when {
            !followStatusKnown -> stringResource(R.string.w9v_follow_pending)
            isFollowing -> stringResource(R.string.w9v_followed)
            else -> stringResource(R.string.w9v_follow_plus)
        }
        val followDescription = when {
            !followStatusKnown -> stringResource(R.string.w9v_follow_recheck)
            isFollowing -> stringResource(R.string.w9v_followed_tap_unfollow)
            else -> stringResource(R.string.w9v_follow_author_fmt, authorName)
        }
        val followContainerColor = when {
            !followStatusKnown -> Color.White.copy(alpha = 0.14f)
            isFollowing -> Color.White.copy(alpha = 0.18f)
            else -> AppContentColors.accent()
        }
        val followContentColor = when {
            !followStatusKnown -> Color.White.copy(alpha = 0.82f)
            isFollowing -> Color.White.copy(alpha = 0.94f)
            else -> AppContentColors.onAccent()
        }
        Box(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .followActionAnchor()
                .semantics(mergeDescendants = true) {
                    contentDescription = followDescription
                    selected = followSelected
                }
                .appCombinedClickable(
                    role = Role.Button,
                    onClick = appActionWithFeedback(com.android.purebilibili.core.ui.AppHapticScene.VIDEO_ACTIONS, followAction),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .heightIn(min = 26.dp)
                    .clip(RoundedCornerShape(50))
                    .background(followContainerColor)
                    .then(
                        if (!followStatusKnown || isFollowing) {
                            Modifier.border(0.7.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(50))
                        } else Modifier,
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                AppText(
                    text = followLabel,
                    color = followContentColor,
                    fontSize = 12.sp,
                    fontWeight = if (followStatusKnown && !isFollowing) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    tapToCopyEnabled = false,
                )
            }
        }
    }
}

/** 竖屏全屏仅保留常用互动；固定槽位让未知、零值和长计数不改变布局。 */
@Composable
internal fun PortraitEngagementRail(
    isLiked: Boolean,
    likeStatusKnown: Boolean,
    isCoined: Boolean,
    isFavorited: Boolean,
    likeCount: Long?,
    commentCount: Long?,
    favoriteCount: Long?,
    coinCount: Long?,
    shareCount: Long?,
    onLike: () -> Unit,
    onTriple: () -> Unit,
    onCoin: () -> Unit,
    onComment: (() -> Unit)?,
    onFavorite: () -> Unit,
    onQuickFavorite: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
    shareMenuSource: com.android.purebilibili.core.ui.components.AppGlassMenuSource? = null,
    whiteFilledIcons: Boolean = false,
) {
    val triplePress = rememberPiliHeaderTriplePressState()
    val haptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.VIDEO_ACTIONS)
    val likeClick = { haptic(HapticType.LIGHT); onLike() }
    val gesture = if (likeStatusKnown) {
        piliHeaderLikeGesture(triplePress, isLiked && isCoined && isFavorited, likeClick, onTriple)
    } else null
    // 竖屏互动栏始终直接展示图标与下方计数，不跟随横屏数量或玻璃设置。
    Box(modifier = modifier) {
        Column(
            modifier = Modifier
                .width(64.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.likeBurstAnchor()) {
                PortraitRailAction(
                    icon = if (whiteFilledIcons || (likeStatusKnown && isLiked)) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                    label = stringResource(R.string.w9v_like), onClick = onLike,
                    active = likeStatusKnown && isLiked,
                    whiteFilledIcon = whiteFilledIcons,
                    gestureModifier = gesture, progressProvider = { triplePress.progress },
                    count = likeCount,
                    reserveCountSpace = true,
                )
            }
            if (onComment != null) {
                PortraitRailAction(
                    icon = if (whiteFilledIcons) Icons.Filled.ChatBubble else Icons.Outlined.Forum,
                    label = stringResource(R.string.w9v_comment), onClick = onComment,
                    whiteFilledIcon = whiteFilledIcons,
                    count = commentCount,
                    reserveCountSpace = true,
                )
            }
            PortraitRailAction(
                icon = if (whiteFilledIcons) ImageVector.vectorResource(R.drawable.ic_portrait_coin_filled_24) else AppIcons.BiliCoin,
                label = stringResource(R.string.w9v_coin), onClick = onCoin,
                active = isCoined, progressProvider = { triplePress.progress },
                whiteFilledIcon = whiteFilledIcons,
                count = coinCount, reserveCountSpace = true,
            )
            PortraitRailAction(
                icon = if (whiteFilledIcons || isFavorited) Icons.Filled.Star else Icons.Outlined.StarBorder,
                label = stringResource(R.string.w9v_favorite), onClick = onFavorite, active = isFavorited,
                whiteFilledIcon = whiteFilledIcons,
                onLongClick = onQuickFavorite, modifier = Modifier.favoriteFolderMenuSource(),
                progressProvider = { triplePress.progress },
                count = favoriteCount,
                reserveCountSpace = true,
            )
            PortraitRailAction(
                icon = if (whiteFilledIcons) ImageVector.vectorResource(R.drawable.ms_share_fill_24) else Icons.Outlined.Share,
                label = stringResource(R.string.w9v_share), onClick = onShare,
                whiteFilledIcon = whiteFilledIcons,
                count = shareCount, reserveCountSpace = true,
                modifier = shareMenuSource?.let { Modifier.appGlassMenuSource(it, onOpen = onShare) } ?: Modifier,
            )
        }
    }
}

/** 仅显示图标与已知计数；无计数的操作收紧高度，名称保留在无障碍语义中。 */
@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun PortraitRailAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    whiteFilledIcon: Boolean = false,
    count: Long? = null,
    reserveCountSpace: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    gestureModifier: Modifier? = null,
    progressProvider: () -> Float = { 0f },
) {
    val accent = AppContentColors.accent()
    val feedbackClick = appActionWithFeedback(com.android.purebilibili.core.ui.AppHapticScene.VIDEO_ACTIONS, onClick)
    Column(
        modifier = modifier
            .width(64.dp)
            .heightIn(min = if (reserveCountSpace) 68.dp else 48.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = label
                selected = active
                if (gestureModifier != null) {
                    role = Role.Button
                    onClick(action = { feedbackClick(); true })
                }
            }
            .then(gestureModifier ?: Modifier.appCombinedClickable(
                longPressScene = com.android.purebilibili.core.ui.AppHapticScene.VIDEO_ACTIONS,
                role = Role.Button, onClick = feedbackClick, onLongClick = onLongClick,
            ))
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .then(
                    if (whiteFilledIcon) {
                        Modifier.drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color.Black.copy(alpha = 0.28f), Color.Transparent),
                                    center = center,
                                    radius = size.minDimension * 0.52f,
                                ),
                                radius = size.minDimension * 0.52f,
                            )
                        }
                    } else Modifier,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(32.dp)) {
                val p = progressProvider()
                if (p > 0f) {
                    drawArc(accent, -90f, -360f * p, useCenter = false, style = Stroke(2.dp.toPx()))
                }
            }
            if (whiteFilledIcon) {
                AppIcon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.Black.copy(alpha = 0.34f),
                    modifier = Modifier.offset(y = 1.dp).size(26.dp),
                )
            }
            AppIcon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) accent else Color.White,
                modifier = Modifier.size(26.dp),
            )
        }
        if (count != null) {
            AppText(
                text = formatPlayerActionCount(count, androidx.compose.ui.platform.LocalContext.current),
                color = Color.White,
                fontSize = if (whiteFilledIcon) 11.5.sp else 11.sp,
                lineHeight = 16.sp,
                fontWeight = if (whiteFilledIcon) FontWeight.Medium else null,
                style = if (whiteFilledIcon) {
                    TextStyle(
                        fontFeatureSettings = "tnum",
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.72f),
                            offset = Offset(0f, 1.5f),
                            blurRadius = 5f,
                        ),
                    )
                } else {
                    TextStyle(fontFeatureSettings = "tnum")
                },
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                tapToCopyEnabled = false,
                modifier = Modifier.widthIn(max = 60.dp),
            )
        } else if (reserveCountSpace) {
            Spacer(Modifier.height(16.dp))
        }
    }
}

/**
 * 左右操作先按自然尺寸测量；全屏标题空间不足时独占下一行。
 * 由实际播放器宽度判断，因此左右侧栏、窄窗口和大字体共用同一条布局路径。
 * 材质只由各控件负责，不改变玻璃、MD3、Miuix 的字号、按钮尺寸或默认间距。
 */
@Composable
private fun PiliHeaderSlots(
    hasTitle: Boolean,
    allowSeparateTitleRow: Boolean,
    alignEdgesToTop: Boolean,
    left: @Composable () -> Unit,
    right: @Composable () -> Unit,
    title: @Composable () -> Unit,
    shortcut: (@Composable () -> Unit)?,
    shortcutWidth: Dp,
    onShortcutCapacityChanged: ((Boolean) -> Unit)?,
) {
    Layout(
        content = {
            Box { left() }
            Box { right() }
            if (hasTitle) Box { title() }
            if (onShortcutCapacityChanged != null) {
                Box(
                    modifier = Modifier.onSizeChanged { onShortcutCapacityChanged(it.width > 0) },
                    contentAlignment = Alignment.CenterStart,
                ) { shortcut?.invoke() }
            }
        },
        modifier = Modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val natural = Constraints(maxHeight = constraints.maxHeight)
        val leftPlaceable = measurables[0].measure(natural)
        val rightPlaceable = measurables[1].measure(natural)
        // 至少为八个标题字及材质内边距留出空间，避免标题退化成竖长窄条。
        val minimumTitleWidth = 128.sp.roundToPx() + 34.dp.roundToPx()
        val width = constraints.maxWidth
        val baseEdgeWidth = leftPlaceable.width + rightPlaceable.width
        val shortcutPlaceable = if (onShortcutCapacityChanged != null) {
            val slotWidth = shortcutWidth.roundToPx()
            // 按未缩放的实际控件宽度预留位置，快捷键不挤压现有按钮或标题。
            val availableWidth = width - baseEdgeWidth - (if (hasTitle) minimumTitleWidth else 0)
            val measuredWidth = if (availableWidth >= slotWidth) slotWidth else 0
            measurables[if (hasTitle) 3 else 2].measure(natural.copy(minWidth = measuredWidth, maxWidth = measuredWidth))
                .takeIf { shortcut != null && measuredWidth > 0 }
        } else null
        val edgeWidth = baseEdgeWidth + (shortcutPlaceable?.width ?: 0)
        val scale = if (edgeWidth > width) width.toFloat() / edgeWidth else 1f
        val separateTitleRow = hasTitle && allowSeparateTitleRow &&
            width - edgeWidth < minimumTitleWidth
        val edgeHeight = maxOf(leftPlaceable.height, rightPlaceable.height, shortcutPlaceable?.height ?: 0)
        val titleRowGap = if (separateTitleRow) 4.dp.roundToPx() else 0
        val titlePlaceable = if (hasTitle) measurables[2].measure(
            Constraints(
                maxWidth = if (separateTitleRow) width else (width - edgeWidth).coerceAtLeast(0),
                maxHeight = constraints.maxHeight,
            ),
        ) else null
        val rowHeight = if (separateTitleRow) edgeHeight else maxOf(edgeHeight, titlePlaceable?.height ?: 0)
        val height = constraints.constrainHeight(
            rowHeight + if (separateTitleRow) titleRowGap + (titlePlaceable?.height ?: 0) else 0,
        )
        layout(width, height) {
            if (scale < 1f) {
                leftPlaceable.placeRelativeWithLayer(0, ((rowHeight - leftPlaceable.height * scale) / 2).toInt()) {
                    scaleX = scale; scaleY = scale; transformOrigin = TransformOrigin(0f, 0f)
                }
                rightPlaceable.placeRelativeWithLayer(
                    (leftPlaceable.width * scale).toInt(), ((rowHeight - rightPlaceable.height * scale) / 2).toInt(),
                ) {
                    scaleX = scale; scaleY = scale; transformOrigin = TransformOrigin(0f, 0f)
                }
            } else {
                leftPlaceable.placeRelative(0, if (alignEdgesToTop) 0 else (rowHeight - leftPlaceable.height) / 2)
                rightPlaceable.placeRelative(width - rightPlaceable.width, if (alignEdgesToTop) 0 else (rowHeight - rightPlaceable.height) / 2)
                shortcutPlaceable?.placeRelative(
                    width - rightPlaceable.width - shortcutPlaceable.width,
                    if (alignEdgesToTop) 0 else (rowHeight - shortcutPlaceable.height) / 2,
                )
            }
            titlePlaceable?.placeRelative(
                if (separateTitleRow) 0 else leftPlaceable.width,
                if (separateTitleRow) rowHeight + titleRowGap else (rowHeight - titlePlaceable.height) / 2,
            )
        }
    }
}

@Composable
private fun HeaderStatusText(text: String) {
    AppText(
        text = text, color = Color.White, fontSize = 13.sp, maxLines = 1,
        softWrap = false, tapToCopyEnabled = false,
    )
}

@Composable
private fun HeaderAdvertisementIcon() {
    Box(Modifier.size(width = 19.dp, height = 15.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            drawRoundRect(
                Color.White,
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()),
                style = Stroke(1.4.dp.toPx()),
            )
        }
        AppText(
            text = "AD", color = Color.White, fontSize = 8.sp, lineHeight = 10.sp,
            maxLines = 1, softWrap = false, tapToCopyEnabled = false,
        )
    }
}

@Composable
private fun HeaderIcon(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    active: Boolean = false,
    iconSize: Int = 19,
    onLongClick: (() -> Unit)? = null,
    gestureModifier: Modifier? = null,
    progressProvider: () -> Float = { 0f },
    count: Long? = null,
    modifier: Modifier = Modifier,
    buttonSizeDp: Int? = null,
) {
    val progressColor = AppContentColors.accent()
    CountedPlayerAction(count = count, iconSize = iconSize.dp, modifier = modifier) {
        HeaderButton(description, onClick, active, onLongClick, gestureModifier, buttonSizeDp = buttonSizeDp) {
            Canvas(Modifier.size(28.dp)) {
                val p = progressProvider()
                if (p > 0f) {
                    drawArc(progressColor, -90f, -360f * p, useCenter = false, style = Stroke(2.dp.toPx()))
                }
            }
            AppIcon(
                imageVector = icon, contentDescription = null,
                tint = if (active) AppContentColors.accent() else Color.White,
                modifier = Modifier.size(iconSize.dp),
            )
        }
    }
}

@Composable
internal fun PlayerTopShortcutButton(icon: ImageVector, title: String, onClick: () -> Unit) {
    HeaderIcon(icon, title, onClick, buttonSizeDp = TopShortcutButtonSizeDp)
}

@Composable
internal fun PlayerQuickSeekForwardButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    HeaderButton(description = stringResource(R.string.w9v_seek_forward_90s), onClick = onClick, modifier = modifier) {
        AppText(text = "+90s", color = Color.White, fontSize = 11.sp, maxLines = 1, tapToCopyEnabled = false)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HeaderButton(
    description: String,
    onClick: () -> Unit,
    active: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    gestureModifier: Modifier? = null,
    modifier: Modifier = Modifier,
    buttonSizeDp: Int? = null,
    content: @Composable () -> Unit,
) {
    val feedbackClick = appActionWithFeedback(com.android.purebilibili.core.ui.AppHapticScene.VIDEO_ACTIONS, onClick)
    PlayerControlGlassDock(enabled = true, modifier = modifier, shape = CircleShape) {
        Box(
            modifier = Modifier
                .then(if (buttonSizeDp != null) {
                    Modifier.size(buttonSizeDp.dp)
                } else if (com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled) {
                    Modifier.size(PlayerGlassIconButtonSize)
                } else {
                    Modifier.size(34.dp)
                })
                .semantics(mergeDescendants = true) {
                    contentDescription = description
                    selected = active
                    if (gestureModifier != null) {
                        role = Role.Button
                        onClick(action = { feedbackClick(); true })
                    }
                }
                .then(gestureModifier ?: Modifier.appCombinedClickable(
                    longPressScene = com.android.purebilibili.core.ui.AppHapticScene.VIDEO_ACTIONS,
                    role = Role.Button, onClick = feedbackClick, onLongClick = onLongClick,
                )),
            contentAlignment = Alignment.Center,
        ) { content() }
    }
}

private val TOP_BAR_TIME_FORMATTER: java.time.format.DateTimeFormatter =
    java.time.format.DateTimeFormatter.ofPattern("HH:mm")

private fun formatCurrentTime(): String = java.time.LocalTime.now().format(TOP_BAR_TIME_FORMATTER)

private fun resolveBatteryLevelPercent(context: Context): Int? = runCatching {
    val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
    if (level < 0 || scale <= 0) null else (level * 100f / scale).toInt().coerceIn(0, 100)
}.getOrNull()
