package com.android.purebilibili.feature.profile

import com.android.purebilibili.core.ui.liquidglass.primitives.withGlassCorners
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.app.StatusBarScrollToTopHandler
import com.android.purebilibili.navigation3.NavigationControlMotionGroup
import com.android.purebilibili.core.player.withDynamicScheduling
import com.android.purebilibili.feature.video.state.withCompactPreviewLoadControl
import com.android.purebilibili.core.util.animateScrollToTop

import com.android.purebilibili.core.util.responsiveContentWidth

import com.android.purebilibili.navigation.isTabSelectionInProgress
import com.android.purebilibili.navigation.tabIndicatorPosition
import com.android.purebilibili.data.model.AccountLedgerKind
import com.android.purebilibili.core.ui.motion.AppMotionEasing
import com.android.purebilibili.core.ui.AppContentColors

import com.android.purebilibili.feature.personal.PersonalMediaCardFrame
import com.android.purebilibili.core.ui.components.VideoListLayoutToggle
import com.android.purebilibili.core.ui.components.resolveVideoListColumns
import com.android.purebilibili.core.ui.components.rememberVideoListLayoutControl
import com.android.purebilibili.core.ui.components.videoListBoundsAnimation
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.runtime.key
import coil3.request.crossfade
import coil3.request.placeholder
import com.android.purebilibili.core.ui.resolveFilledButtonContainerColor
import com.android.purebilibili.core.ui.resolveFilledButtonContentColor
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.appGentleActionClickable
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppCircularProgressIndicator
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import com.android.purebilibili.core.ui.AppSpacingTokens

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import com.android.purebilibili.core.ui.components.appHorizontalScroll as horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import com.android.purebilibili.navigation3.BiliPaiNavKey
import com.android.purebilibili.navigation3.rememberSystemWindowNavigationControl
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.QrCodeScanner
import com.android.purebilibili.feature.login.OfficialQrAuthorizationDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.geometry.Rect
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.core.ui.transition.LocalDynamicImagePreviewTextVisible
import com.android.purebilibili.core.ui.rememberNativeCardContainerTransition
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.size.Scale
import java.io.File
import com.android.purebilibili.core.theme.DarkBackground
import com.android.purebilibili.core.theme.DarkSurface
import com.android.purebilibili.core.theme.DarkSurfaceVariant
import com.android.purebilibili.core.theme.resolveAccessibleContainerColors
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.util.PickGalleryVisualMedia
import com.android.purebilibili.feature.home.UserState
import kotlin.math.roundToInt
import com.android.purebilibili.feature.dynamic.components.ImagePreviewDialog
import com.android.purebilibili.feature.dynamic.components.isImagePreviewSourceHidden
import com.android.purebilibili.feature.dynamic.components.prepareImagePreviewSourceTransition
import com.android.purebilibili.feature.dynamic.components.rememberImagePreviewSourceRect
import com.android.purebilibili.feature.dynamic.components.imagePreviewSourceBounds
import com.android.purebilibili.feature.dynamic.components.resolveImagePreviewPlaceholderCacheKey
import com.android.purebilibili.feature.dynamic.components.ImagePreviewTextContent
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.resolveAppContentDialogLayoutPolicy
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.components.AppPrimaryButton
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import com.android.purebilibili.core.ui.components.AppDropdownMenu
import com.android.purebilibili.core.ui.components.AppDropdownMenuItem
import com.android.purebilibili.core.ui.components.AppWindowAction
import com.android.purebilibili.core.ui.components.AppWindowActionMenu
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppLinearProgressIndicator
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.AppScaffold
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.AppTopBar
import com.android.purebilibili.core.ui.AppTopBarStyle
import com.android.purebilibili.feature.home.components.BiliPaiImmersiveTopBar
import com.android.purebilibili.feature.home.components.shouldUseBiliPaiProgressiveTopBlur
import com.android.purebilibili.core.ui.blur.ChromeBackdropSource
import com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource
import com.android.purebilibili.core.ui.AppSplitLayout
import com.android.purebilibili.core.ui.TopReadabilityChrome
import com.android.purebilibili.core.ui.globalWallpaperAwareBackground
import com.android.purebilibili.core.ui.LocalGlobalWallpaperBackdropVisible
import com.android.purebilibili.core.ui.resolveGlobalWallpaperProtectiveColor
import com.android.purebilibili.core.ui.wallpaper.sharedGlobalWallpaperBackground
import com.android.purebilibili.core.ui.LocalBottomBarContentPadding
import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.android.purebilibili.core.ui.rememberAppBookmarkIcon
import com.android.purebilibili.core.ui.rememberAppChevronDownIcon
import com.android.purebilibili.core.ui.rememberAppDownloadIcon
import com.android.purebilibili.core.ui.rememberAppFolderIcon
import com.android.purebilibili.core.ui.rememberAppHistoryIcon
import com.android.purebilibili.core.ui.rememberAppInboxIcon
import com.android.purebilibili.core.ui.rememberAppCommentIcon
import com.android.purebilibili.core.ui.rememberAppLikeIcon
import com.android.purebilibili.core.ui.rememberAppMoreIcon
import com.android.purebilibili.core.ui.rememberAppLockIcon
import com.android.purebilibili.core.ui.rememberAppPhotoIcon
import com.android.purebilibili.core.ui.rememberAppProfileAddIcon
import com.android.purebilibili.core.ui.rememberAppRefreshIcon
import com.android.purebilibili.core.ui.rememberAppRestoreIcon
import com.android.purebilibili.core.ui.rememberAppSettingsIcon
import com.android.purebilibili.core.ui.rememberAppShareIcon
import com.android.purebilibili.core.ui.rememberAppChevronForwardIcon
import com.android.purebilibili.core.ui.rememberAppDeleteIcon
import com.android.purebilibili.core.ui.rememberAppLinkIcon
import com.android.purebilibili.core.ui.rememberAppSemanticVisualPolicy
import com.android.purebilibili.core.ui.AppSemanticAccentRole
import com.android.purebilibili.core.ui.UserAvatarCornerMarkBadge
import com.android.purebilibili.core.ui.resolveUserAvatarCornerMark
import com.android.purebilibili.core.ui.components.UserLevelBadge
import com.android.purebilibili.core.ui.rememberAppWarningIcon
import com.android.purebilibili.core.ui.rememberAppWatchLaterIcon
import com.android.purebilibili.core.ui.wallpaper.ProfileWallpaperTransform
import com.android.purebilibili.core.ui.wallpaper.WallpaperLuminanceBand
import com.android.purebilibili.core.ui.wallpaper.WallpaperTransform
import com.android.purebilibili.feature.home.components.cards.WallpaperPaletteRequest
import com.android.purebilibili.feature.home.components.cards.WallpaperPaletteStore
import com.android.purebilibili.core.util.LocalWindowSizeClass
import com.android.purebilibili.core.util.WindowWidthSizeClass
import com.android.purebilibili.core.ui.components.AppPreference
import com.android.purebilibili.core.ui.components.AppPreferenceGridItem
import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.core.ui.components.AppThemeAdaptiveTabRow
import com.android.purebilibili.R
import com.android.purebilibili.core.store.StoredAccountSession
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.data.model.response.FavFolder
import com.android.purebilibili.data.model.response.FollowBangumiItem
import com.android.purebilibili.data.model.response.SpaceAggregateArchiveItem
import com.android.purebilibili.data.model.response.SpaceDynamicItem
import com.android.purebilibili.data.model.response.SpaceVideoItem
import com.android.purebilibili.feature.dynamic.DynamicDeleteAction
import com.android.purebilibili.feature.settings.rememberSettingsVector
import com.android.purebilibili.feature.space.resolveSpaceAggregateVideoId
import com.android.purebilibili.feature.space.resolveSpaceBannerAlignment
import com.android.purebilibili.feature.space.resolveSpaceBannerColorFilter
import com.android.purebilibili.feature.plugin.rememberSponsorFeedBadgeLabel
import com.android.purebilibili.core.ui.common.contentTabPagerGestures
import com.android.purebilibili.core.ui.common.rememberContentTabPager
import com.android.purebilibili.core.ui.components.AppHorizontalPager
import androidx.compose.foundation.pager.PagerState
import com.android.purebilibili.feature.settings.AppThemeMode
import androidx.compose.ui.input.nestedscroll.nestedScroll

import com.android.purebilibili.core.ui.blur.rememberRecoverableHazeState
import com.android.purebilibili.core.ui.blur.recoverableBlurEnabled
import com.android.purebilibili.core.ui.blur.shouldAllowRenderEffectBackedHazeEffect
import com.android.purebilibili.core.ui.blur.BlurSurfaceType
import dev.chrisbanes.haze.HazeState
import com.android.purebilibili.core.ui.blur.hazeSourceCompat
import com.android.purebilibili.core.ui.blur.unifiedBlur

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.lazy.grid.items
import com.android.purebilibili.core.ui.adaptive.AppHingePaneLayout
import com.android.purebilibili.core.ui.motion.emphasizedEnterTween
import com.android.purebilibili.core.ui.motion.emphasizedExitTween
import com.android.purebilibili.core.util.AppHingeOrientation
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import androidx.compose.ui.geometry.Offset
import com.android.purebilibili.core.store.navigation.PhoneDockPlacement
import com.android.purebilibili.feature.home.components.LocalVerticalPhoneDockSpace
import com.android.purebilibili.feature.home.components.verticalPhoneDockProtectedEdges
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.unit.times
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppDialogActionTone


internal fun shouldEnableProfileHeaderLoginClick(isLogin: Boolean): Boolean = !isLogin

internal fun resolveProfileWallpaperActionColumnCount(screenWidthDp: Int): Int {
    return if (screenWidthDp < 360) 2 else 3
}

internal enum class ProfileWallpaperActionLabelMode {
    SINGLE_LINE,
    TWO_LINE
}

internal fun resolveProfileWallpaperActionLabelMode(
    screenWidthDp: Int,
    columnCount: Int
): ProfileWallpaperActionLabelMode {
    return if (columnCount == 3 && screenWidthDp in 360 until 430) {
        ProfileWallpaperActionLabelMode.TWO_LINE
    } else {
        ProfileWallpaperActionLabelMode.SINGLE_LINE
    }
}

internal fun resolveProfileWallpaperActionTitleLines(
    title: String,
    labelMode: ProfileWallpaperActionLabelMode
): List<String> {
    if (labelMode == ProfileWallpaperActionLabelMode.SINGLE_LINE || title.length <= 2) {
        return listOf(title)
    }
    return listOf(title.take(2), title.drop(2))
}

internal fun resolveProfileWallpaperBlendBandDp(topBannerHeightDp: Float): Float {
    return 196f
}

internal fun resolveProfileWallpaperDecodeSizePx(screenWidthDp: Int, density: Float): Pair<Int, Int> {
    val widthPx = (screenWidthDp.coerceAtLeast(320) * density)
        .toInt()
        .coerceIn(720, 1440)
    return widthPx to (widthPx * 16 / 9).coerceAtLeast(1280)
}

internal fun resolveProfileWallpaperActionBlurEnabled(
    headerBlurEnabled: Boolean,
    bottomBarBlurEnabled: Boolean
): Boolean {
    return headerBlurEnabled || bottomBarBlurEnabled
}

internal fun shouldRenderProfileImmersiveBackground(
    hasTopPhoto: Boolean,
    deferImmersiveRenderBudget: Boolean
): Boolean {
    // A decoded static wallpaper is cheap to retain and is part of the persistent profile
    // chrome. Dropping it during a bottom-tab transition produces a visible blank flash.
    // The transition budget still applies to the skin video layer below.
    return hasTopPhoto
}

internal fun resolveProfileTopBarScrimAlpha(
    isImmersive: Boolean,
    collapsedFraction: Float
): Float {
    return 0f
}

internal const val PROFILE_PINNED_TOP_CHROME_FADE_RANGE_PX = 120

/** 0 at rest over the banner, 1 after the header has scrolled under the pinned chrome. */
internal fun resolveProfilePinnedTopChromeScrim(
    firstVisibleItemIndex: Int,
    firstVisibleItemScrollOffset: Int,
    fadeRangePx: Int = PROFILE_PINNED_TOP_CHROME_FADE_RANGE_PX,
): Float {
    if (firstVisibleItemIndex > 0) return 1f
    if (fadeRangePx <= 0) return 0f
    return (firstVisibleItemScrollOffset.toFloat() / fadeRangePx).coerceIn(0f, 1f)
}

internal fun resolveProfileLightStatusBars(
    isImmersive: Boolean,
    useSplitLayout: Boolean,
    isDarkTheme: Boolean
): Boolean {
    if (!useSplitLayout && isImmersive) return false
    return !isDarkTheme
}

internal fun shouldPinProfileTopBarOnScroll(useSplitLayout: Boolean): Boolean = true

internal fun shouldShowProfileHistoryService(bottomBarVisibleTabIds: Collection<String>): Boolean {
    return bottomBarVisibleTabIds.none { it.equals("HISTORY", ignoreCase = true) }
}

internal fun resolveProfileSkinBackgroundImagePath(
    useSplitLayout: Boolean,
    wideImagePath: String?,
    squaredImagePath: String?,
): String? {
    val preferred = if (useSplitLayout) squaredImagePath else wideImagePath
    val fallback = if (useSplitLayout) wideImagePath else squaredImagePath
    return preferred?.takeIf { it.isNotBlank() } ?: fallback?.takeIf { it.isNotBlank() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProfileScreen(
    viewModel: ProfileViewModel = viewModel(),
    avatarEntrance: ProfileAvatarEntrance? = null,
    isCurrentPage: Boolean = true,
    accountSessionRefreshGeneration: Int = 0,
    initialEditAccount: Boolean = false,
    onBack: () -> Unit,
    onGoToLogin: () -> Unit,
    onLogoutSuccess: () -> Unit,
    onAccountSwitchSuccess: () -> Unit = {},
    onSettingsClick: () -> Unit,
    onAccountLedgerClick: ((AccountLedgerKind) -> Unit)? = null,
    onAnnualReportClick: ((BiliPaiNavKey.Web) -> Unit)? = null,
    onCommentSourceClick: (String) -> Unit = {},
    onSearchClick: () -> Unit = {},
    onHistoryClick: () -> Unit,
    onPersonalRecapClick: (() -> Unit)? = null,
    showHistoryService: Boolean = true,
    onFavoriteClick: () -> Unit,
    onSubscriptionClick: () -> Unit = {},
    onFavoriteFolderClick: (Long, Long, String) -> Unit = { _, _, _ -> },
    onFollowingClick: (Long) -> Unit = {},  //  关注列表点击
    onFansClick: (Long) -> Unit = {},
    onDownloadClick: () -> Unit = {},  //  离线缓存点击
    onWatchLaterClick: () -> Unit = {}, // 稍后再看点击
    onInboxClick: () -> Unit = {},  //  [新增] 私信入口点击
    onVideoClick: (String) -> Unit = {},  // [新增] 视频点击（三连彩蛋跳转用）
    onBangumiClick: (Long, Long) -> Unit = { _, _ -> },
    onBangumiMoreClick: () -> Unit = {},
    skinBackgroundImagePath: String? = null,
    skinSquaredBackgroundImagePath: String? = null,
    skinVideoBackgroundPath: String? = null,
    skinVideoPlayMode: String? = null,
    deferImmersiveRenderBudget: Boolean = false,
    scrollToTopChannel: kotlinx.coroutines.channels.Channel<Unit>? = null
    // [注意] 移除了 globalHazeState - 双 hazeSource 模式与 Haze 库冲突
) {
    var showMyComments by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    com.android.purebilibili.navigation3.SuppressPageFreeDragReturn(showMyComments)
    androidx.activity.compose.BackHandler(enabled = showMyComments && isCurrentPage) { showMyComments = false }
    if (showMyComments) {
        com.android.purebilibili.feature.settings.screen.CommentFraudHistoryScreen(
            onBack = { showMyComments = false },
            archiveMode = true,
            onOpenSource = onCommentSourceClick,
        )
        return
    }
    CompositionLocalProvider(
        LocalProfileLedgerNavigation provides onAccountLedgerClick,
        LocalProfileAnnualReportNavigation provides onAnnualReportClick,
        LocalProfileCommentsNavigation provides { showMyComments = true },
    ) {
        ProfileScreenContent(
            viewModel = viewModel,
            avatarEntrance = avatarEntrance,
            isCurrentPage = isCurrentPage,
            accountSessionRefreshGeneration = accountSessionRefreshGeneration,
            initialEditAccount = initialEditAccount,
            onBack = onBack,
            onGoToLogin = onGoToLogin,
            onLogoutSuccess = onLogoutSuccess,
            onAccountSwitchSuccess = onAccountSwitchSuccess,
            onSettingsClick = onSettingsClick,
            onSearchClick = onSearchClick,
            onHistoryClick = onHistoryClick,
            onPersonalRecapClick = onPersonalRecapClick,
            showHistoryService = showHistoryService,
            onFavoriteClick = onFavoriteClick,
            onSubscriptionClick = onSubscriptionClick,
            onFavoriteFolderClick = onFavoriteFolderClick,
            onFollowingClick = onFollowingClick,
            onFansClick = onFansClick,
            onDownloadClick = onDownloadClick,
            onWatchLaterClick = onWatchLaterClick,
            onInboxClick = onInboxClick,
            onVideoClick = onVideoClick,
            onBangumiClick = onBangumiClick,
            onBangumiMoreClick = onBangumiMoreClick,
            skinBackgroundImagePath = skinBackgroundImagePath,
            skinSquaredBackgroundImagePath = skinSquaredBackgroundImagePath,
            skinVideoBackgroundPath = skinVideoBackgroundPath,
            skinVideoPlayMode = skinVideoPlayMode,
            deferImmersiveRenderBudget = deferImmersiveRenderBudget,
            scrollToTopChannel = scrollToTopChannel,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileScreenContent(
    viewModel: ProfileViewModel = viewModel(),
    avatarEntrance: ProfileAvatarEntrance?,
    isCurrentPage: Boolean = true,
    accountSessionRefreshGeneration: Int = 0,
    initialEditAccount: Boolean = false,
    onBack: () -> Unit,
    onGoToLogin: () -> Unit,
    onLogoutSuccess: () -> Unit,
    onAccountSwitchSuccess: () -> Unit = {},
    onSettingsClick: () -> Unit,
    onSearchClick: () -> Unit = {},
    onHistoryClick: () -> Unit,
    onPersonalRecapClick: (() -> Unit)? = null,
    showHistoryService: Boolean = true,
    onFavoriteClick: () -> Unit,
    onSubscriptionClick: () -> Unit = {},
    onFavoriteFolderClick: (Long, Long, String) -> Unit = { _, _, _ -> },
    onFollowingClick: (Long) -> Unit = {},  //  关注列表点击
    onFansClick: (Long) -> Unit = {},
    onDownloadClick: () -> Unit = {},  //  离线缓存点击
    onWatchLaterClick: () -> Unit = {}, // 稍后再看点击
    onInboxClick: () -> Unit = {},  //  [新增] 私信入口点击
    onVideoClick: (String) -> Unit = {},  // [新增] 视频点击（三连彩蛋跳转用）
    onBangumiClick: (Long, Long) -> Unit = { _, _ -> },
    onBangumiMoreClick: () -> Unit = {},
    skinBackgroundImagePath: String? = null,
    skinSquaredBackgroundImagePath: String? = null,
    skinVideoBackgroundPath: String? = null,
    skinVideoPlayMode: String? = null,
    deferImmersiveRenderBudget: Boolean = false,
    scrollToTopChannel: kotlinx.coroutines.channels.Channel<Unit>? = null
    // [注意] 移除了 globalHazeState - 双 hazeSource 模式与 Haze 库冲突
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val headerBlurEnabled =
        com.android.purebilibili.core.ui.LocalAppThemeConfig.current.headerBlurEnabled
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val activeAccountMid by viewModel.activeAccountMid.collectAsStateWithLifecycle()
    val accountIdentity by com.android.purebilibili.core.store.TokenManager.accountIdentity.collectAsStateWithLifecycle()
    val playbackAccountMid by viewModel.playbackAccountMid.collectAsStateWithLifecycle()
    val purposeAccountMids by viewModel.purposeAccountMids.collectAsStateWithLifecycle()
    val view = LocalView.current
    var showAccountSwitchDialog by remember { mutableStateOf(false) }
    var accountPopupSource by remember { mutableStateOf<com.android.purebilibili.core.ui.components.AppGlassMenuSource?>(null) }
    val windowSizeClass = LocalWindowSizeClass.current
    val photoState = remember(
        accountIdentity.mid, windowSizeClass.shouldUseSplitLayout, LocalConfiguration.current.orientation, LocalDensity.current,
    ) { ProfileAvatarExpansionState() }
    val skinProfileBackgroundPath = remember(
        windowSizeClass.shouldUseSplitLayout,
        skinBackgroundImagePath,
        skinSquaredBackgroundImagePath,
    ) {
        resolveProfileSkinBackgroundImagePath(
            useSplitLayout = windowSizeClass.shouldUseSplitLayout,
            wideImagePath = skinBackgroundImagePath,
            squaredImagePath = skinSquaredBackgroundImagePath,
        )
    }
    val preferSkinBackground by remember(context) { SettingsManager.getProfileBgUseSkin(context) }
        .collectAsStateWithLifecycle(initialValue = false)
    val hasSkinBackground = skinProfileBackgroundPath != null || !skinVideoBackgroundPath.isNullOrBlank()
    val useSkinBackground = preferSkinBackground && hasSkinBackground
    val selectedSkinImagePath = skinProfileBackgroundPath.takeIf { useSkinBackground }
    val selectedSkinVideoPath = skinVideoBackgroundPath.takeIf { useSkinBackground }
    val isDarkTheme = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val signedInProfile = state as? ProfileUiState.Success
    val accountHeaderImages = signedInProfile?.accountHeaderImages
    val accountHeaderPhotos = remember(accountHeaderImages, isDarkTheme) {
        resolveProfileAccountHeaderPhotos(accountHeaderImages, isDarkTheme)
    }
    var accountHeaderIndex by rememberSaveable(signedInProfile?.user?.mid, accountHeaderPhotos) {
        mutableIntStateOf(0)
    }
    val accountHeaderPhoto = (accountHeaderPhotos.getOrNull(accountHeaderIndex) ?: accountHeaderPhotos.firstOrNull())
        .takeIf {
            !useSkinBackground && signedInProfile?.user?.topPhoto.isNullOrEmpty()
        }
    val isLoggedOut = state is ProfileUiState.LoggedOut
    val privacyModeEnabled by remember(context) { SettingsManager.getPrivacyModeEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = remember(context) { SettingsManager.isPrivacyModeEnabledSync(context) })
    val profileLayoutCustomization by remember(context) { SettingsManager.getProfileLayoutCustomization(context) }
        .collectAsStateWithLifecycle(initialValue = ProfileLayoutCustomization())
    var showLayoutCustomizeDialog by remember { mutableStateOf(false) }
    var pendingLongPressModule by remember { mutableStateOf<ProfileLongPressTarget?>(null) }
    val profileActionScope = androidx.compose.runtime.rememberCoroutineScope()
    val togglePrivacyMode: () -> Unit = {
        // 固定本次切换目标，避免保存期间状态更新导致提示反转。
        val targetPrivacyModeEnabled = !privacyModeEnabled
        profileActionScope.launch {
            SettingsManager.setPrivacyModeEnabled(context, targetPrivacyModeEnabled)
            AppStatusPillBus.showOrToast(
                context,
                context.getString(
                    if (targetPrivacyModeEnabled) {
                        R.string.profile_incognito_enabled_toast
                    } else {
                        R.string.profile_incognito_disabled_toast
                    }
                ),
            )
        }
    }
    val themeSwitchTransitionController = com.android.purebilibili.core.theme.LocalThemeSwitchTransitionController.current
    val toggleThemeMode: (androidx.compose.ui.geometry.Offset) -> Unit = { anchor ->
        val commit = {
            profileActionScope.launch {
                SettingsManager.setThemeMode(
                    context,
                    if (isDarkTheme) AppThemeMode.LIGHT else AppThemeMode.DARK,
                )
            }
            Unit
        }
        val controller = themeSwitchTransitionController
        if (controller != null) {
            controller.runTransition(anchorInWindow = anchor, onCommit = commit)
        } else {
            commit()
        }
    }
    val isImmersiveMobileProfile = !windowSizeClass.shouldUseSplitLayout &&
        (useSkinBackground ||
            signedInProfile?.user?.topPhoto?.isNotEmpty() == true || accountHeaderPhoto != null)
    val shouldControlSystemBars = isLoggedOut || isImmersiveMobileProfile
    val lightStatusBars = resolveProfileLightStatusBars(
        isImmersive = shouldControlSystemBars,
        useSplitLayout = windowSizeClass.shouldUseSplitLayout,
        isDarkTheme = isDarkTheme
    )

    // [Blur] Haze State: only expose a source when the platform and runtime guard
    // can actually render it; otherwise every top bar keeps its solid fallback.
    val hazeState = if (headerBlurEnabled &&
        shouldAllowRenderEffectBackedHazeEffect(Build.VERSION.SDK_INT) &&
        !isLowBlurBudgetForced()
    ) {
        rememberRecoverableHazeState()
    } else {
        null
    }
    var profileScrollToTopRequestId by remember { mutableIntStateOf(0) }
    StatusBarScrollToTopHandler(enabled = isCurrentPage && !showAccountSwitchDialog && !initialEditAccount) {
        profileScrollToTopRequestId += 1
    }
    LaunchedEffect(scrollToTopChannel) {
        scrollToTopChannel?.receiveAsFlow()?.collect {
            profileScrollToTopRequestId += 1
        }
    }

    //  设置沉浸式状态栏和导航栏（进入时修改，离开时恢复）
    DisposableEffect(shouldControlSystemBars, lightStatusBars) {
        val window = (context as? Activity)?.window
        val insetsController = if (window != null) {
            WindowInsetsControllerCompat(window, view)
        } else null

        // 保存原始配置
        val originalStatusBarColor = window?.let {
            com.android.purebilibili.core.ui.getWindowStatusBarColor(it)
        } ?: android.graphics.Color.TRANSPARENT
        val originalNavBarColor = window?.let {
            com.android.purebilibili.core.ui.getWindowNavigationBarColor(it)
        } ?: android.graphics.Color.TRANSPARENT
        val originalLightStatusBars = insetsController?.isAppearanceLightStatusBars ?: true
        val originalLightNavigationBars = insetsController?.isAppearanceLightNavigationBars ?: true

        if (shouldControlSystemBars && window != null) {
            com.android.purebilibili.core.ui.AppWindowSystemUiController.ensureEdgeToEdge(window)
            com.android.purebilibili.core.ui.setWindowStatusBarColor(window, Color.Transparent.toArgb())
            com.android.purebilibili.core.ui.setWindowNavigationBarColor(window, Color.Transparent.toArgb())
            insetsController?.isAppearanceLightStatusBars = lightStatusBars
            insetsController?.isAppearanceLightNavigationBars = lightStatusBars
        }

        onDispose {
            // 离开时恢复原始配置
            if (shouldControlSystemBars && window != null && insetsController != null) {
                com.android.purebilibili.core.ui.setWindowStatusBarColor(window, originalStatusBarColor)
                com.android.purebilibili.core.ui.setWindowNavigationBarColor(window, originalNavBarColor)
                insetsController.isAppearanceLightStatusBars = originalLightStatusBars
                insetsController.isAppearanceLightNavigationBars = originalLightNavigationBars
            }
        }
    }

    val profileDataWorkActive = isCurrentPage && com.android.purebilibili.core.ui.rememberVisualWorkActive()
    DisposableEffect(viewModel, profileDataWorkActive) {
        viewModel.setProfilePageActive(profileDataWorkActive)
        onDispose { viewModel.setProfilePageActive(false) }
    }

    ProfilePageLoadEffect(
        isActive = profileDataWorkActive,
        accountSessionRefreshGeneration = accountSessionRefreshGeneration,
        onLoad = viewModel::loadProfile,
    )

    LaunchedEffect(viewModel, context) {
        viewModel.events.collect { message ->
            AppStatusPillBus.showOrToast(context, message)
        }
    }

    LaunchedEffect(Unit) {
        //  [埋点] 页面浏览追踪
        com.android.purebilibili.core.util.AnalyticsHelper.logScreenView("ProfileScreen")
    }

    if (showAccountSwitchDialog) {
        AccountSwitchDialog(
            source = accountPopupSource,
            accounts = accounts,
            activeAccountMid = activeAccountMid,
            playbackAccountMid = playbackAccountMid,
            purposeAccountMids = purposeAccountMids,
            onSetPurpose = { purpose, mid ->
                viewModel.setPurposeAccount(purpose, mid,
                    onSuccess = {
                        onAccountSwitchSuccess()
                        AppStatusPillBus.showOrToast(context, context.getString(R.string.profile_account_purpose_updated_toast))
                    },
                    onFailure = { AppStatusPillBus.showOrToast(context, it) },
                )
            },
            onDismiss = { showAccountSwitchDialog = false },
            onAddAccount = {
                showAccountSwitchDialog = false
                onGoToLogin()
            },
            onSwitch = { mid ->
                showAccountSwitchDialog = false
                viewModel.switchAccount(
                    mid = mid,
                    onSuccess = {
                        onAccountSwitchSuccess()
                        AppStatusPillBus.showOrToast(context, context.getString(R.string.profile_account_switched_toast))
                    },
                    onFailure = { message ->
                        AppStatusPillBus.showOrToast(context, message)
                    }
                )
            },
            onSetPlayback = { mid ->
                viewModel.setPlaybackAccount(
                    mid = mid,
                    onSuccess = {
                        AppStatusPillBus.showOrToast(context, context.getString(
                                if (mid == null) {
                                    R.string.profile_playback_follow_current_toast
                                } else {
                                    R.string.profile_playback_account_set_toast
                                }
                            ))
                    },
                    onFailure = { message -> AppStatusPillBus.showOrToast(context, message) }
                )
            },
            onRemove = { mid ->
                viewModel.removeStoredAccount(
                    mid = mid,
                    onSuccess = {
                        AppStatusPillBus.showOrToast(context, context.getString(R.string.profile_account_removed_toast))
                    },
                    onFailure = { message ->
                        AppStatusPillBus.showOrToast(context, message)
                    }
                )
            }
        )
    }

    CompositionLocalProvider(LocalProfileAccountPopupSource provides { accountPopupSource = it }) {
        //  未登录状态使用沉浸式全屏布局，已登录使用正常 Scaffold
        val currentUiState = state
        val profileProgressiveChrome = rememberProfileProgressiveTopChrome()
        val profileHeaderBlurActive = false
        when (currentUiState) {
            is ProfileUiState.Loading -> {
                ProfileLoadingSkeleton(animated = isCurrentPage)
            }
            is ProfileUiState.LoggedOut -> {
                // [Modified] 游客模式：复用统一 UI，但使用虚拟游客数据
                val guestUser = UserState(
                    isLogin = false,
                    name = stringResource(R.string.profile_guest_tap_login),
                    face = "", // 空头像，UserInfoSection 会处理为默认或占位符
                    mid = 0,
                    level = 0,
                    coin = 0.0,
                    bcoin = 0.0,
                    isVip = false,
                    vipLabel = "",
                    following = 0,
                    follower = 0,

                    dynamic = 0,
                    topPhoto = skinProfileBackgroundPath ?: currentUiState.topPhoto
                )


                Box(modifier = Modifier.fillMaxSize()) {
                    MobileProfileContent(
                        captureBackground = {
                            ProfileBackground(
                                user = guestUser,
                                viewModel = viewModel,
                                deferImmersiveRenderBudget = deferImmersiveRenderBudget,
                                skinVideoBackgroundPath = skinVideoBackgroundPath,
                                skinVideoPlayMode = skinVideoPlayMode,
                                playSkinVideo = isCurrentPage && !initialEditAccount,
                            )
                        },
                        progressiveTopChrome = profileProgressiveChrome,
                        user = guestUser,
                        onLogout = onGoToLogin, // "退出登录" 变为 "登录"
                        onAccountManageClick = { showAccountSwitchDialog = true },
                        onHistoryClick = onGoToLogin, // 游客点击功能需登录
                        showHistoryService = showHistoryService,
                        onFavoriteClick = onGoToLogin,
                        onFollowingClick = { onGoToLogin() },
                        onDownloadClick = onGoToLogin,
                        onWatchLaterClick = onGoToLogin,
                        onInboxClick = onGoToLogin,  //  [新增] 游客点击需登录
                        onVideoClick = { },  // 游客模式不显示三连
                        scrollBehavior = if (shouldPinProfileTopBarOnScroll(useSplitLayout = false)) {
                            TopAppBarDefaults.pinnedScrollBehavior()
                        } else {
                            TopAppBarDefaults.enterAlwaysScrollBehavior()
                        },
                        onBack = onBack,
                        onSettingsClick = onSettingsClick,
                        hazeState = hazeState,
                        // [New] 传递点击头部去登录的回调 (需修改 MobileProfileContent 支持)
                        onHeaderClick = onGoToLogin,
                        paddingValues = PaddingValues(0.dp), // 全屏
                        scrollToTopRequestId = profileScrollToTopRequestId
                    )
                }

            }
            is ProfileUiState.Error -> {
                // 🔧 [新增] 离线/错误状态 - 显示错误信息并提供重试和离线缓存入口
                AppScaffold(
                    topBarIconBackdropSource = profileProgressiveChrome.source,
                    containerColor = MaterialTheme.colorScheme.background,
                    topBar = {
                        BiliPaiImmersiveTopBar(
                            backdrop = profileProgressiveChrome.backdrop,
                            enabled = profileProgressiveChrome.enabled,
                            headerBlurActive = profileHeaderBlurActive,
                        ) {
                        Box {
                            if (!profileProgressiveChrome.enabled) {
                            TopReadabilityChrome(
                                height = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 64.dp,
                                surfaceColor = MaterialTheme.colorScheme.background,
                                surfaceAlpha = 0.86f
                            )
                            }
                            AppTopBar(
                                title = stringResource(R.string.bottom_nav_profile),
                                style = AppTopBarStyle.CENTERED,
                                navigationIcon = {
                                    AppIconButton(onClick = onBack) {
                                        AppIcon(rememberAppBackIcon(), contentDescription = "Back")
                                    }
                                },
                                actions = {
                                    ProfileNavigationIconButton(BiliPaiNavKey.Settings, onSettingsClick) {
                                        AppIcon(rememberAppSettingsIcon(), contentDescription = "Settings")
                                    }
                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = Color.Transparent,
                                    scrolledContainerColor = Color.Transparent
                                )
                            )
                        }
                        }
                    }
                ) { padding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .profileProgressiveBackdrop(profileProgressiveChrome)
                            .globalWallpaperAwareBackground(MaterialTheme.colorScheme.background)
                            .padding(padding)
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        // 错误图标
                        AppIcon(
                            rememberAppWarningIcon(),
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = AppContentColors.secondaryText()
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        AppText(
                            text = currentUiState.message,
                            style = MaterialTheme.typography.bodyLarge,
                            color = AppContentColors.secondaryText()
                        )

                        Spacer(modifier = Modifier.height(24.dp))

                        // 重试按钮
                        AppButton(
                            onClick = { viewModel.loadProfile(force = true) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = resolveFilledButtonContainerColor(MaterialTheme.colorScheme),

                                contentColor = resolveFilledButtonContentColor(MaterialTheme.colorScheme)
                            )
                        ) {
                            AppIcon(rememberAppRefreshIcon(), contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            AppText(stringResource(R.string.common_retry))
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // 离线缓存入口
                        AppOutlinedButton(onClick = onDownloadClick) {
                            AppIcon(rememberAppDownloadIcon(), contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            AppText(stringResource(R.string.profile_view_offline_cache))
                        }
                    }
                }
            }
            is ProfileUiState.Success -> {
                val displayedTopPhoto = selectedSkinImagePath
                    ?: accountHeaderPhoto?.header
                    ?: currentUiState.user.topPhoto
                val decoratedUser = remember(currentUiState.user, displayedTopPhoto) {
                    currentUiState.user.copy(topPhoto = displayedTopPhoto)
                }
                val scrollBehavior = if (shouldPinProfileTopBarOnScroll(windowSizeClass.shouldUseSplitLayout)) {
                    TopAppBarDefaults.pinnedScrollBehavior()
                } else {
                    TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
                }
                val tabletRailScrollState = rememberScrollState()
                val tabletFeedListState = rememberLazyListState()
                val hasTabletBanner = windowSizeClass.shouldUseSplitLayout &&
                    (displayedTopPhoto.isNotEmpty() || !selectedSkinVideoPath.isNullOrBlank())
                val tabletBannerRevealDp = resolveProfileTabletWallpaperRevealHeightDp(
                    useSplitLayout = windowSizeClass.shouldUseSplitLayout,
                    hasWallpaper = hasTabletBanner,
                )
                var tabletFeedTabsHeightPx by remember { mutableIntStateOf(0) }
                val tabletFeedScrollPxState = remember(
                    tabletFeedListState,
                    tabletFeedTabsHeightPx,
                ) {
                    derivedStateOf {
                        val bodyItem = tabletFeedListState.layoutInfo.visibleItemsInfo
                            .firstOrNull { it.index == 1 }
                        resolveProfileTabletFeedScrollOffsetPx(
                            bodyItemOffsetPx = bodyItem?.offset,
                            stickyHeaderHeightPx = tabletFeedTabsHeightPx,
                        )
                    }
                }
                val tabletTopBarScrimProgress by remember(
                    tabletRailScrollState,
                    tabletFeedScrollPxState,
                    windowSizeClass.shouldUseSplitLayout,
                ) {
                    derivedStateOf {
                        if (!windowSizeClass.shouldUseSplitLayout) {
                            0f
                        } else {
                            resolveProfileTabletTopChromeProgress(
                                scrollOffsetPx = resolveProfileTabletScrollOffsetPx(
                                    railScrollPx = tabletRailScrollState.value,
                                    feedScrollPx = tabletFeedScrollPxState.value,
                                ),
                            )
                        }
                    }
                }
                val favoriteFolderShortcuts = remember(currentUiState.favoriteFolders, currentUiState.user.mid) {
                    resolveProfileFavoriteFolderShortcuts(
                        folders = currentUiState.favoriteFolders,
                        ownerMid = currentUiState.user.mid
                    )
                }
                val bannerDensity = LocalDensity.current
                val bannerConfiguration = LocalConfiguration.current
                val profileBannerViewport = remember(
                    bannerConfiguration.screenWidthDp,
                    tabletBannerRevealDp,
                    bannerDensity,
                ) {
                    IntSize(
                        width = with(bannerDensity) { bannerConfiguration.screenWidthDp.dp.roundToPx() },
                        height = with(bannerDensity) { tabletBannerRevealDp.dp.roundToPx() },
                    )
                }
                val profileBannerTopBand = rememberProfileBannerTopBand(
                    imageModel = displayedTopPhoto.takeIf {
                        windowSizeClass.shouldUseSplitLayout &&
                            it.isNotBlank() && selectedSkinVideoPath.isNullOrBlank()
                    },
                    viewport = profileBannerViewport,
                )

                AppScaffold(
                    topBarIconBackdropSource = profileProgressiveChrome.source,
                    modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
                    containerColor = if (LocalGlobalWallpaperBackdropVisible.current) {
                        Color.Transparent
                    } else MaterialTheme.colorScheme.background,
                    // [Immersive] Mobile hides default TopBar, Tablet keeps a compact single-row TopBar
                    topBar = {
                        if (windowSizeClass.shouldUseSplitLayout) {
                            val onSurfaceColor = MaterialTheme.colorScheme.onSurface
                            // 亮头图或被浅色主题提亮的账号头图必须换深色，否则白字消失。
                            val bannerBaseColor = when {
                                !hasTabletBanner -> onSurfaceColor
                                !selectedSkinVideoPath.isNullOrBlank() -> Color.White
                                accountHeaderPhoto?.filterForTheme == true && !isDarkTheme -> Color.Black
                                else -> resolveProfileBannerTopBarContentColor(profileBannerTopBand)
                                    ?: if (isDarkTheme) Color.White else onSurfaceColor
                            }
                            val topContentColor = if (hasTabletBanner) {
                                androidx.compose.ui.graphics.lerp(
                                    bannerBaseColor,
                                    onSurfaceColor,
                                    tabletTopBarScrimProgress,
                                )
                            } else {
                                onSurfaceColor
                            }
                            BiliPaiImmersiveTopBar(
                                backdrop = profileProgressiveChrome.backdrop,
                                enabled = profileProgressiveChrome.enabled,
                                headerBlurActive = false,
                            ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                            ) {
                                if (!profileProgressiveChrome.enabled) {
                                TopReadabilityChrome(
                                    height = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 56.dp,
                                    surfaceColor = MaterialTheme.colorScheme.background,
                                    surfaceAlpha = if (hasTabletBanner) {
                                        0.16f + 0.74f * tabletTopBarScrimProgress
                                    } else {
                                        0.82f
                                    },
                                    hazeState = null,
                                    hazeEnabled = false
                                )
                                }
                                AppTopBar(
                                    title = stringResource(R.string.bottom_nav_profile),
                                    style = AppTopBarStyle.SMALL,
                                    smallTitleColor = topContentColor,
                                    navigationIcon = {
                                        AppIconButton(onClick = onBack) {
                                            AppIcon(rememberAppBackIcon(), contentDescription = "Back", tint = topContentColor)
                                        }
                                    },
                                    actions = {
                                        ProfileTopActions(
                                            compact = false,
                                            privacyModeEnabled = privacyModeEnabled,
                                            onSearchClick = onSearchClick,
                                            onInboxClick = onInboxClick,
                                            onPrivacyClick = togglePrivacyMode,
                                            onAccountClick = { showAccountSwitchDialog = true },
                                            onThemeClick = toggleThemeMode,
                                            onSettingsClick = onSettingsClick,
                                            onCustomizeLayoutClick = { showLayoutCustomizeDialog = true },
                                            tint = topContentColor,
                                        )
                                    },
                                    colors = TopAppBarDefaults.topAppBarColors(
                                        containerColor = Color.Transparent,
                                        scrolledContainerColor = Color.Transparent,
                                        titleContentColor = topContentColor,
                                        navigationIconContentColor = topContentColor,
                                        actionIconContentColor = topContentColor,
                                    )
                                )
                            }
                            }
                        }
                    },
                    contentWindowInsets = if (!windowSizeClass.shouldUseSplitLayout) WindowInsets(0.dp) else ScaffoldDefaults.contentWindowInsets
                ) { padding ->
                    val tabletBannerHeight = if (hasTabletBanner) {
                        resolveProfileTabletBannerHeightDp(
                            topBarInsetDp = padding.calculateTopPadding().value,
                            revealHeightDp = tabletBannerRevealDp,
                        ).dp
                    } else {
                        null
                    }
                    val density = LocalDensity.current
                    val tabletBannerHeightPx = with(density) { (tabletBannerHeight ?: 0.dp).toPx() }
                    val tabletBackgroundMotion = remember(
                        tabletRailScrollState,
                        tabletFeedScrollPxState,
                        tabletBannerHeightPx,
                    ) {
                        ProfileBackgroundMotion(
                            scrollOffsetPx = {
                                resolveProfileTabletScrollOffsetPx(
                                    railScrollPx = tabletRailScrollState.value,
                                    feedScrollPx = tabletFeedScrollPxState.value,
                                )
                            },
                            pullOffsetPx = { 0f },
                            avatarShiftYPx = {
                                resolveProfileTabletBannerParallaxShiftPx(
                                    scrollOffsetPx = resolveProfileTabletScrollOffsetPx(
                                        railScrollPx = tabletRailScrollState.value,
                                        feedScrollPx = tabletFeedScrollPxState.value,
                                    ),
                                    bannerHeightPx = tabletBannerHeightPx,
                                )
                            },
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (windowSizeClass.shouldUseSplitLayout) {
                                    Modifier.profileProgressiveBackdrop(profileProgressiveChrome)
                                } else {
                                    Modifier
                                }
                            ),
                    ) {
                        if (windowSizeClass.shouldUseSplitLayout) {
                            CompositionLocalProvider(
                                LocalProfileBackgroundMotion provides tabletBackgroundMotion.takeIf { hasTabletBanner },
                            ) {
                                ProfileBackground(
                                    user = decoratedUser,
                                    accountHeaderPhoto = accountHeaderPhoto,
                                    viewModel = viewModel,
                                    deferImmersiveRenderBudget = deferImmersiveRenderBudget,
                                    skinVideoBackgroundPath = selectedSkinVideoPath,
                                    skinVideoPlayMode = skinVideoPlayMode,
                                    playSkinVideo = isCurrentPage && !initialEditAccount,
                                    tabletBannerHeight = tabletBannerHeight,
                                )
                            }
                        }

                        ProfileSpaceContent(
                            viewModel = viewModel,
                            avatarEntrance = avatarEntrance,
                            photoState = photoState,
                            pageActive = isCurrentPage,
                            initialEditAccount = initialEditAccount,
                            user = decoratedUser,
                            accountFace = currentUiState.user.face,
                            accountHeaderPhotos = accountHeaderPhotos,
                            accountHeaderIndex = accountHeaderIndex,
                            onAccountHeaderIndexChanged = { accountHeaderIndex = it },
                            preferSkinBackground = preferSkinBackground,
                            onSkinBackgroundChange = if (hasSkinBackground) {
                                { enabled ->
                                    profileActionScope.launch {
                                        SettingsManager.setProfileBgUseSkin(context, enabled)
                                    }
                                }
                            } else null,
                            space = currentUiState.space,
                            editableAccount = currentUiState.editableAccount,
                            favoriteFolderShortcuts = favoriteFolderShortcuts,
                            layoutCustomization = profileLayoutCustomization,
                            onCustomizeLayoutClick = { showLayoutCustomizeDialog = true },
                            onLongPressDashboardModule = { module ->
                                pendingLongPressModule = ProfileLongPressTarget.Dashboard(module)
                            },
                            onLongPressQuickShortcut = { shortcut ->
                                pendingLongPressModule = ProfileLongPressTarget.QuickShortcut(shortcut)
                            },
                            onLongPressHomeModule = { module ->
                                pendingLongPressModule = ProfileLongPressTarget.Home(module)
                            },
                            onTabSelected = viewModel::selectProfileSpaceTab,
                            onSignSave = viewModel::updateProfileSign,
                            onLogout = {
                                viewModel.logout()
                                onLogoutSuccess()
                            },
                            onAccountManageClick = { showAccountSwitchDialog = true },
                            onHistoryClick = onHistoryClick,
                            onPersonalRecapClick = onPersonalRecapClick,
                            showHistoryService = showHistoryService,
                            onFavoriteClick = onFavoriteClick,
                            onSubscriptionClick = onSubscriptionClick,
                            onFavoriteFolderClick = onFavoriteFolderClick,
                            onFollowingClick = { onFollowingClick(currentUiState.user.mid) },
                            onFansClick = { onFansClick(currentUiState.user.mid) },
                            onDownloadClick = onDownloadClick,
                            onWatchLaterClick = onWatchLaterClick,
                            onInboxClick = onInboxClick,
                            onVideoClick = onVideoClick,
                            onContentRetry = viewModel::retrySelectedProfileContent,
                            onDynamicDeleteClick = { action ->
                                viewModel.deleteProfileDynamic(action) { _, message ->
                                    AppStatusPillBus.showOrToast(context, message)
                                }
                            },
                            onBangumiClick = onBangumiClick,
                            onBangumiMoreClick = onBangumiMoreClick,
                            scrollBehavior = scrollBehavior,
                            onBack = onBack,
                            onSettingsClick = onSettingsClick,
                            onSearchClick = onSearchClick,
                            privacyModeEnabled = privacyModeEnabled,
                            onPrivacyClick = togglePrivacyMode,
                            onThemeClick = toggleThemeMode,
                            hazeState = hazeState,
                            paddingValues = padding,
                            isTablet = windowSizeClass.shouldUseSplitLayout,
                            scrollToTopRequestId = profileScrollToTopRequestId,
                            progressiveTopChrome = profileProgressiveChrome,
                            tabletRailScrollState = tabletRailScrollState,
                            tabletFeedListState = tabletFeedListState,
                            onTabletFeedTabsHeightChanged = { height ->
                                if (tabletFeedTabsHeightPx != height) {
                                    tabletFeedTabsHeightPx = height
                                }
                            },
                            captureBackground = {
                                if (!windowSizeClass.shouldUseSplitLayout) {
                                    ProfileBackground(
                                        user = decoratedUser,
                                        accountHeaderPhoto = accountHeaderPhoto,
                                        viewModel = viewModel,
                                        deferImmersiveRenderBudget = deferImmersiveRenderBudget,
                                        skinVideoBackgroundPath = selectedSkinVideoPath,
                                        skinVideoPlayMode = skinVideoPlayMode,
                                        playSkinVideo = isCurrentPage && !initialEditAccount,
                                    )
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    pendingLongPressModule?.let { target ->
        ProfileModuleQuickActionDialog(
            target = target,
            onHide = {
                profileActionScope.launch {
                    when (target) {
                        is ProfileLongPressTarget.Dashboard ->
                            SettingsManager.hideProfileDashboardModule(context, target.module)
                        is ProfileLongPressTarget.QuickShortcut ->
                            SettingsManager.hideProfileQuickShortcut(context, target.shortcut)
                        is ProfileLongPressTarget.Home ->
                            SettingsManager.hideProfileHomeModule(context, target.module)
                    }
                    AppStatusPillBus.showOrToast(
                        context,
                        context.getString(R.string.profile_layout_hidden_toast),
                    )
                }
            },
            onOpenCustomize = { showLayoutCustomizeDialog = true },
            onDismiss = { pendingLongPressModule = null },
        )
    }

    if (showLayoutCustomizeDialog) {
        ProfileLayoutCustomizeDialog(
            current = profileLayoutCustomization,
            onSave = { next ->
                profileActionScope.launch {
                    SettingsManager.saveProfileLayoutCustomization(context, next)
                }
            },
            onDismiss = { showLayoutCustomizeDialog = false },
        )
    }
}

@Composable
private fun BoxScope.ProfileBackground(
    user: UserState,
    viewModel: ProfileViewModel,
    deferImmersiveRenderBudget: Boolean,
    skinVideoBackgroundPath: String? = null,
    skinVideoPlayMode: String? = null,
    playSkinVideo: Boolean = true,
    accountHeaderPhoto: ProfileAccountHeaderPhoto? = null,
    tabletBannerHeight: Dp? = null,
) {
    val windowSizeClass = LocalWindowSizeClass.current
    val isTablet = windowSizeClass.shouldUseSplitLayout
    val hasSkinVideo = !skinVideoBackgroundPath.isNullOrBlank()
    val hasWallpaper = user.topPhoto.isNotEmpty() || hasSkinVideo
    val headerMotion = LocalProfileBackgroundMotion.current
    val bgTransform by remember(viewModel, isTablet) { viewModel.getProfileBgTransform(isTablet) }.collectAsStateWithLifecycle(initialValue = ProfileWallpaperTransform())
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val colorScheme = MaterialTheme.colorScheme
    val isDarkTheme = colorScheme.surface.luminance() < 0.5f
    val globalWallpaperVisible = LocalGlobalWallpaperBackdropVisible.current
    val heroHeight = tabletBannerHeight ?: resolveProfileHeroHeightDp(
        screenHeightDp = configuration.screenHeightDp,
        widthSizeClass = windowSizeClass.widthSizeClass
    ).dp
    val backgroundVisible by remember(headerMotion, heroHeight, density) {
        derivedStateOf {
            headerMotion == null || headerMotion.scrollOffsetPx() <
                (headerMotion.wallpaperBoundaryPx?.invoke() ?: with(density) { heroHeight.toPx() }) +
                headerMotion.pullOffsetPx()
        }
    }
    val wallpaperDecodeSize = remember(configuration.screenWidthDp, density.density) {
        resolveProfileWallpaperDecodeSizePx(
            screenWidthDp = configuration.screenWidthDp,
            density = density.density
        )
    }
    val wallpaperModel = remember(user.topPhoto) {
        File(user.topPhoto).takeIf(File::isAbsolute) ?: user.topPhoto
    }
    val usesAccountHeader = accountHeaderPhoto != null
    val wallpaperRequest = remember(context, wallpaperModel, wallpaperDecodeSize, usesAccountHeader) {
        val builder = ImageRequest.Builder(context)
            .data(wallpaperModel)
            .size(wallpaperDecodeSize.first, wallpaperDecodeSize.second)
            .scale(Scale.FILL)
            // Profile wallpaper is persistent chrome. Fading a local skin asset in from the
            // surface color makes every bottom-tab entry look like a full-screen flash.
            .crossfade(false)
        if (usesAccountHeader) builder.buildForProfileFusion() else builder.build()
    }
    val heroChrome = remember(hasWallpaper, isDarkTheme, colorScheme.onSurface, colorScheme.onSurfaceVariant) {
        resolveProfileHeroChrome(
            hasWallpaper = hasWallpaper,
            isDarkTheme = isDarkTheme,
            onSurfaceColor = colorScheme.onSurface,
            onSurfaceVariantColor = colorScheme.onSurfaceVariant
        )
    }

    if (!globalWallpaperVisible) {
        Box(Modifier.fillMaxSize().background(colorScheme.surface))
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .profileHeaderBackgroundMotion(heroHeight)
            .align(Alignment.TopCenter)
    ) {
        if (shouldRenderProfileImmersiveBackground(user.topPhoto.isNotEmpty(), deferImmersiveRenderBudget)) {
            if (accountHeaderPhoto != null) {
                PageAwareAsyncImage(
                    model = wallpaperRequest,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = resolveSpaceBannerAlignment(accountHeaderPhoto.verticalBias),
                    colorFilter = resolveSpaceBannerColorFilter(
                        isLight = !isDarkTheme,
                        hasFilter = accountHeaderPhoto.filterForTheme,
                    ),
                    modifier = Modifier.fillMaxSize(),
                )
            } else if (user.topPhoto.isNotEmpty()) {
                com.android.purebilibili.core.ui.wallpaper.WallpaperMedia(
                    uri = user.topPhoto,
                    imageModel = wallpaperRequest,
                    playbackEnabled = playSkinVideo && backgroundVisible && !deferImmersiveRenderBudget,
                    alignment = androidx.compose.ui.BiasAlignment(
                        bgTransform.offsetX,
                        bgTransform.offsetY
                    ),
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = bgTransform.scale,
                            scaleY = bgTransform.scale
                        )
                )
            }
            if (hasSkinVideo && !deferImmersiveRenderBudget) {
                ProfileSkinVideoBackground(
                    videoPath = requireNotNull(skinVideoBackgroundPath),
                    playMode = skinVideoPlayMode,
                    playbackEnabled = playSkinVideo && backgroundVisible,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        } else if (hasSkinVideo && !deferImmersiveRenderBudget) {
            ProfileSkinVideoBackground(
                videoPath = requireNotNull(skinVideoBackgroundPath),
                playMode = skinVideoPlayMode,
                playbackEnabled = playSkinVideo && backgroundVisible,
                modifier = Modifier.fillMaxSize(),
            )
        }

        if (isTablet && hasWallpaper && !globalWallpaperVisible) {
            val featherSurface = profileContentBackgroundColor(colorScheme.surface)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0f to Color.Transparent,
                                0.5f to featherSurface.copy(alpha = 0.55f),
                                1f to featherSurface,
                            )
                        )
                    )
            )
        } else if (heroChrome.scrimBottomAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.38f)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = heroChrome.scrimTopAlpha),
                                Color.Black.copy(alpha = heroChrome.scrimBottomAlpha)
                            )
                        )
                    )
            )
        }
    }
}

internal fun resolveProfileSkinVideoRepeatMode(playMode: String?): Int {
    return if (playMode?.trim()?.equals("once", ignoreCase = true) == true) {
        Player.REPEAT_MODE_OFF
    } else {
        Player.REPEAT_MODE_ONE
    }
}

@Composable
@android.annotation.SuppressLint("UnsafeOptInUsageError")
private fun ProfileSkinVideoBackground(
    videoPath: String,
    playMode: String?,
    playbackEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val animationGate = com.android.purebilibili.core.ui.rememberDecorativeAnimationGate(
        respectComponentMotion = false,
    )
    val activePlayback = playbackEnabled && animationGate.active
    val repeatMode = remember(playMode) { resolveProfileSkinVideoRepeatMode(playMode) }
    val player = remember(videoPath) {
        com.android.purebilibili.core.lifecycle.AbandonableResource(
            ExoPlayer.Builder(context)
                .withCompactPreviewLoadControl()
                .withDynamicScheduling()
                .build().apply {
                    trackSelectionParameters = trackSelectionParameters.buildUpon()
                        .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_AUDIO, true)
                        .build()
                },
        ) { it.release() }
    }.value

    DisposableEffect(player, videoPath) {
        player.volume = 0f
        player.repeatMode = repeatMode
        player.setMediaItem(MediaItem.fromUri(Uri.fromFile(File(videoPath))))
        player.prepare()
        onDispose {
            player.release()
        }
    }

    DisposableEffect(player, activePlayback) {
        if (activePlayback) {
            player.play()
        } else {
            player.pause()
        }
        onDispose {
            player.pause()
        }
    }

    SideEffect {
        player.repeatMode = repeatMode
        if (!activePlayback) player.pause()
    }

    AndroidView(
        factory = { viewContext -> ProfileSkinVideoView(viewContext).apply { this.player = player } },
        update = { it.player = player },
        onRelease = { it.player = null },
        modifier = modifier
            .then(animationGate.modifier)
            .clipToBounds(),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileSpaceContent(
    viewModel: ProfileViewModel,
    avatarEntrance: ProfileAvatarEntrance?,
    photoState: ProfileAvatarExpansionState,
    pageActive: Boolean,
    initialEditAccount: Boolean = false,
    user: UserState,
    accountFace: String,
    accountHeaderPhotos: List<ProfileAccountHeaderPhoto>,
    accountHeaderIndex: Int,
    onAccountHeaderIndexChanged: (Int) -> Unit,
    preferSkinBackground: Boolean,
    onSkinBackgroundChange: ((Boolean) -> Unit)?,
    space: ProfileSpaceUiState,
    editableAccount: ProfileEditableAccountState,
    favoriteFolderShortcuts: List<ProfileFavoriteFolderShortcut>,
    layoutCustomization: ProfileLayoutCustomization = ProfileLayoutCustomization(),
    onCustomizeLayoutClick: (() -> Unit)? = null,
    onLongPressDashboardModule: ((ProfileDashboardModule) -> Unit)? = null,
    onLongPressQuickShortcut: ((ProfileQuickShortcut) -> Unit)? = null,
    onLongPressHomeModule: ((ProfileHomeModule) -> Unit)? = null,
    onTabSelected: (ProfileSpaceMainTab) -> Unit,
    onSignSave: (String) -> Unit,
    onLogout: () -> Unit,
    onAccountManageClick: () -> Unit,
    onHistoryClick: () -> Unit,
    onPersonalRecapClick: (() -> Unit)? = null,
    showHistoryService: Boolean,
    onFavoriteClick: () -> Unit,
    onSubscriptionClick: () -> Unit,
    onFavoriteFolderClick: (Long, Long, String) -> Unit,
    onFollowingClick: () -> Unit,
    onFansClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onWatchLaterClick: () -> Unit,
    onInboxClick: () -> Unit,
    onVideoClick: (String) -> Unit,
    onContentRetry: () -> Unit,
    onDynamicDeleteClick: (DynamicDeleteAction) -> Unit,
    onBangumiClick: (Long, Long) -> Unit,
    onBangumiMoreClick: () -> Unit,
    scrollBehavior: TopAppBarScrollBehavior,
    onBack: () -> Unit,
    onSettingsClick: () -> Unit,
    onSearchClick: () -> Unit,
    privacyModeEnabled: Boolean,
    onPrivacyClick: () -> Unit,
    onThemeClick: (androidx.compose.ui.geometry.Offset) -> Unit,
    hazeState: HazeState?,
    paddingValues: PaddingValues,
    isTablet: Boolean,
    scrollToTopRequestId: Int = 0,
    progressiveTopChrome: ProfileProgressiveTopChrome = ProfileProgressiveTopChrome(null, false),
    tabletRailScrollState: androidx.compose.foundation.ScrollState = rememberScrollState(),
    tabletFeedListState: LazyListState = rememberLazyListState(),
    onTabletFeedTabsHeightChanged: (Int) -> Unit = {},
    captureBackground: @Composable BoxScope.() -> Unit = {},
) {
    var showEditDialog by rememberSaveable(user.mid) { mutableStateOf(initialEditAccount) }
    var avatarPreview by remember(user.mid) { mutableStateOf<String?>(null) }
    var avatarPreviewSourceRect by remember(user.mid) { mutableStateOf<Rect?>(null) }
    val avatarPreviewSourceKey = "profile_avatar_${user.mid}"
    val avatarSourceRect = rememberImagePreviewSourceRect()
    val openAvatarPreview: () -> Unit = {
        if (user.face.isNotBlank()) {
            val snapshotRect = avatarSourceRect.value
            avatarPreviewSourceRect = snapshotRect
            prepareImagePreviewSourceTransition(snapshotRect, sourceKey = avatarPreviewSourceKey)
            avatarPreview = user.face
        }
    }
    var accountAvatarPickerMid by rememberSaveable { mutableStateOf<Long?>(null) }
    var accountAvatarCrop by rememberSaveable(user.mid) { mutableStateOf<String?>(null) }
    var accountAvatarConfirmation by rememberSaveable(user.mid) { mutableStateOf<String?>(null) }
    var editingAccountField by remember(user.mid) { mutableStateOf<ProfileAccountField?>(null) }
    var showAccountSignDialog by remember(user.mid) { mutableStateOf(false) }
    var showAccountSexDialog by remember(user.mid) { mutableStateOf(false) }
    var showAdjustmentSheet by remember { mutableStateOf(false) }
    var tempSelectedUri by remember { mutableStateOf<Uri?>(null) }
    val customBackgroundUri by remember(viewModel) { viewModel.getProfileBgUri() }.collectAsStateWithLifecycle(initialValue = null
        )
    val context = LocalContext.current
    val showProfileEditButton by remember(context) { SettingsManager.getShowProfileEditButton(context) }
        .collectAsStateWithLifecycle(initialValue = false)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = PickGalleryVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            tempSelectedUri = uri
            showAdjustmentSheet = true
        }
    }
    val accountAvatarPicker = rememberLauncherForActivityResult(contract = PickGalleryVisualMedia()) { uri: Uri? ->
        val mid = accountAvatarPickerMid
        accountAvatarPickerMid = null
        if (uri != null && mid == user.mid) {
            if (context.contentResolver.getType(uri)?.equals("image/gif", ignoreCase = true) == true) {
                AppStatusPillBus.showOrToast(context, context.getString(R.string.profile_gif_avatar_unsupported))
            } else {
                accountAvatarCrop = uri.toString()
            }
        }
    }
    var showWallpaperSheet by remember { mutableStateOf(false) }
    var showPhotoPickerDialog by remember { mutableStateOf(false) }
    var showWallpaperActionSheet by remember { mutableStateOf(false) }
    val accountHeaderUrls = remember(accountHeaderPhotos) { accountHeaderPhotos.map { it.fullCover } }
    val uiSkinState = com.android.purebilibili.core.plugin.skin.LocalUiSkinState.current
    val currentHeaderPreviewImages = remember(
        accountHeaderUrls,
        preferSkinBackground,
        user.topPhoto,
        uiSkinState,
    ) {
        fun normalizeImageModel(raw: String): String {
            val trimmed = raw.trim()
            return if (trimmed.startsWith("/")) java.io.File(trimmed).toURI().toString() else trimmed
        }
        val activeSkin = uiSkinState.activeSkin?.takeIf { uiSkinState.enabled }
        if (preferSkinBackground && activeSkin != null) {
            buildList {
                if (user.topPhoto.isNotBlank()) add(normalizeImageModel(user.topPhoto))
                activeSkin.assetFilePath(activeSkin.manifest.assets.homeProfileBackground)
                    ?.let(::normalizeImageModel)?.let(::add)
                activeSkin.assetFilePath(activeSkin.manifest.assets.homeProfileSquaredBackground)
                    ?.let(::normalizeImageModel)?.let(::add)
                activeSkin.manifest.assets.spaceBackgrounds.forEach { bg ->
                    activeSkin.assetFilePath(bg.portrait)?.let(::normalizeImageModel)?.let(::add)
                    activeSkin.assetFilePath(bg.landscape)?.let(::normalizeImageModel)?.let(::add)
                }
            }.distinct()
        } else if (accountHeaderUrls.isNotEmpty() && customBackgroundUri.isNullOrEmpty()) {
            accountHeaderUrls
        } else if (user.topPhoto.isNotBlank()) {
            listOf(normalizeImageModel(user.topPhoto))
        } else {
            accountHeaderUrls
        }
    }
    val isPreviewingAccountCarousel = currentHeaderPreviewImages == accountHeaderUrls && accountHeaderUrls.isNotEmpty()
    var accountHeaderPreviewIndex by remember(user.mid, currentHeaderPreviewImages) { mutableStateOf<Int?>(null) }
    val openHeaderPreview: (() -> Unit)? = if (currentHeaderPreviewImages.isEmpty()) null else {
        {
            val initialIdx = if (isPreviewingAccountCarousel) {
                accountHeaderIndex.coerceIn(currentHeaderPreviewImages.indices)
            } else {
                0
            }
            accountHeaderPreviewIndex = initialIdx
        }
    }

    accountHeaderPreviewIndex?.let { index ->
        ImagePreviewDialog(
            images = currentHeaderPreviewImages,
            initialIndex = index.coerceIn(currentHeaderPreviewImages.indices),
            publicContent = isPreviewingAccountCarousel,
            onPageSelected = if (isPreviewingAccountCarousel) onAccountHeaderIndexChanged else null,
            onDismiss = { accountHeaderPreviewIndex = null },
        )
    }
    if (showEditDialog) {
        ProfileEditAccountDialog(
            state = editableAccount,
            mid = user.mid,
            accountFace = accountFace,
            isSaving = space.isSavingSign,
            onDismiss = { showEditDialog = false; if (initialEditAccount) onBack() },
            onEditSign = { showEditDialog = false; showAccountSignDialog = true },
            // 子编辑流程（昵称/生日、性别、头像）叠加在编辑资料之上，返回时回到编辑资料。
            onEditField = { field -> editingAccountField = field },
            onEditSex = { showAccountSexDialog = true },
            onEditAvatar = {
                accountAvatarPickerMid = user.mid
                accountAvatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        )
    }
    var isExpandedAvatarVisible by remember(user.mid) { mutableStateOf(false) }
    avatarPreview?.let { image ->
        val density = LocalDensity.current
        val snapshotRect = avatarPreviewSourceRect
        val radius = if (isExpandedAvatarVisible) {
            0f
        } else {
            snapshotRect?.let { with(density) { (minOf(it.width, it.height) / 2f).toDp().value } } ?: 0f
        }
        ImagePreviewDialog(
            images = listOf(image),
            initialIndex = 0,
            sourceRect = snapshotRect,
            sourceKey = avatarPreviewSourceKey,
            sourceCornerRadiusDp = radius,
            onDismiss = {
                avatarPreview = null
                avatarPreviewSourceRect = null
            },
        )
    }
    accountAvatarCrop?.let { source ->
        com.android.purebilibili.feature.dynamic.components.DynamicImageCropDialog(
            source = source,
            onDismiss = { accountAvatarCrop = null },
            onCropped = { cropped ->
                accountAvatarCrop = null
                accountAvatarConfirmation = cropped
            }
        )
    }
    if (showAccountSignDialog) {
        ProfileAccountSignDialog(
            initialValue = editableAccount.sign,
            onDismiss = { showAccountSignDialog = false; if (initialEditAccount) showEditDialog = true },
            onSave = { sign ->
                showAccountSignDialog = false
                if (initialEditAccount) showEditDialog = true
                onSignSave(sign)
            },
        )
    }
    editingAccountField?.let { field ->
        ProfileAccountFieldDialog(
            field = field,
            initialValue = if (field == ProfileAccountField.NAME) editableAccount.name else editableAccount.birthday,
            onDismiss = { editingAccountField = null },
            onSubmit = { value ->
                editingAccountField = null
                viewModel.updateAccountField(field, value)
            }
        )
    }
    if (showAccountSexDialog) {
        AppAlertDialog(
            onDismissRequest = { showAccountSexDialog = false },
            title = { AppText(stringResource(R.string.profile_edit_sex_title)) },
            text = {
                Column {
                    listOf(
                        stringResource(R.string.profile_sex_male) to "1",
                        stringResource(R.string.profile_sex_female) to "2",
                        stringResource(R.string.profile_sex_secret) to "0",
                    ).forEach { (label, value) ->
                        AppTextButton(onClick = {
                            showAccountSexDialog = false
                            viewModel.updateAccountField(ProfileAccountField.SEX, value)
                        }) { AppText(label) }
                    }
                }
            },
            confirmButton = {
                AppDialogAction(onClick = { showAccountSexDialog = false }) {
                    AppText(stringResource(R.string.common_cancel))
                }
            }
        )
    }
    accountAvatarConfirmation?.let { image ->
        ProfileAvatarConfirmDialog(
            image = image,
            onDismiss = { accountAvatarConfirmation = null },
            onConfirm = { accountAvatarConfirmation = null; viewModel.updateAccountAvatar(Uri.parse(image)) },
        )
    }
    if (showAdjustmentSheet && tempSelectedUri != null) {
        ProfileWallpaperAdjustmentSheet(
            imageUri = tempSelectedUri.toString(),
            initialMobileTransform = ProfileWallpaperTransform(),
            initialTabletTransform = ProfileWallpaperTransform(),
            onDismiss = { showAdjustmentSheet = false },
            onSave = { mobileTransform, tabletTransform ->
                showAdjustmentSheet = false
                tempSelectedUri?.let { uri ->
                    viewModel.updateCustomBackground(uri, mobileTransform, tabletTransform)
                }
            }
        )
    }
    if (showWallpaperSheet) {
        OfficialWallpaperSheet(viewModel = viewModel, onDismiss = { showWallpaperSheet = false })
    }
    if (showWallpaperActionSheet) {
        ProfileWallpaperActionSheet(
            onDismiss = { showWallpaperActionSheet = false },
            onOfficialWallpaperClick = {
                showWallpaperActionSheet = false
                showWallpaperSheet = true
            },
            onLocalAlbumClick = {
                showWallpaperActionSheet = false
                showPhotoPickerDialog = true
            },
            onResetWallpaperClick = {
                showWallpaperActionSheet = false
                viewModel.clearCustomBackground()
            },
            isResetEnabled = preferSkinBackground || !customBackgroundUri.isNullOrEmpty(),
            preferSkinBackground = preferSkinBackground,
            onToggleSkinBackground = if (onSkinBackgroundChange == null) null else {
                {
                    showWallpaperActionSheet = false
                    onSkinBackgroundChange(!preferSkinBackground)
                }
            },
            onAccountHeaderClick = openHeaderPreview?.let { open ->
                {
                    showWallpaperActionSheet = false
                    open()
                }
            },
        )
    }
    if (showPhotoPickerDialog) {
        AppAlertDialog(
            onDismissRequest = { showPhotoPickerDialog = false },
            title = { AppText(stringResource(R.string.profile_pick_photo_title), fontWeight = FontWeight.Bold) },
            text = { AppText(stringResource(R.string.profile_pick_photo_message)) },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        showPhotoPickerDialog = false
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                        )
                    }
                ) {
                    AppText(stringResource(R.string.profile_pick_photo_title))
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { showPhotoPickerDialog = false }) {
                    AppText(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    val hasWallpaper = user.topPhoto.isNotEmpty()
    val tabletWallpaperRevealHeight = resolveProfileTabletWallpaperRevealHeightDp(
        useSplitLayout = isTablet,
        hasWallpaper = hasWallpaper
    ).dp
    val statusBarTopPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val colorScheme = MaterialTheme.colorScheme
    val isDarkTheme = colorScheme.surface.luminance() < 0.5f
    val layoutTokens = remember { resolveProfileLayoutTokens() }
    val contentChrome = remember(colorScheme, isDarkTheme) {
        resolveProfileContentChrome(
            surfaceColor = colorScheme.surface,
            onSurfaceColor = colorScheme.onSurface,
            onSurfaceVariantColor = colorScheme.onSurfaceVariant,
            primaryColor = colorScheme.primary,
            surfaceContainerLowColor = colorScheme.surfaceContainerLow,
            surfaceContainerHighColor = colorScheme.surfaceContainerHigh,
            surfaceContainerHighestColor = colorScheme.surfaceContainerHighest,
            outlineVariantColor = colorScheme.outlineVariant,
            isDarkTheme = isDarkTheme
        )
    }
    val heroChrome = remember(hasWallpaper, isDarkTheme, colorScheme.onSurface, colorScheme.onSurfaceVariant) {
        resolveProfileHeroChrome(
            hasWallpaper = hasWallpaper,
            isDarkTheme = isDarkTheme,
            onSurfaceColor = colorScheme.onSurface,
            onSurfaceVariantColor = colorScheme.onSurfaceVariant
        )
    }
    val profileTabs = remember(layoutCustomization.tabOrder, layoutCustomization.hiddenTabs) {
        resolveVisibleProfileSpaceTabs(layoutCustomization)
    }
    LaunchedEffect(profileTabs, space.selectedTab) {
        if (profileTabs.isNotEmpty() && profileTabs.none { it.tab == space.selectedTab }) {
            onTabSelected(profileTabs.first().tab)
        }
    }
    val mobileListState = rememberLazyListState()
    val selectedPage = profileTabs.indexOfFirst { it.tab == space.selectedTab }.coerceAtLeast(0)
    val pagerState = rememberContentTabPager(
        pageCount = profileTabs.size.coerceAtLeast(1),
        selectedPage = selectedPage,
        onPageSelected = { index -> profileTabs.getOrNull(index)?.let { onTabSelected(it.tab) } },
        prepareNeighbors = {},
    )
    val density = LocalDensity.current
    var identityStatsTopPx by remember(density, statusBarTopPadding) {
        mutableStateOf(with(density) { (statusBarTopPadding + 215.dp).toPx() })
    }
    // Measured text may grow this reserve downward; expanding account details must not move it.
    val profileStatsTopProvider: () -> Float = { identityStatsTopPx }
    // Finish identity collapse before the statistics enter the toolbar.
    val profileCollapseRangeProvider: () -> Float = {
        with(density) {
            (profileStatsTopProvider() - (statusBarTopPadding + 56.dp + 24.dp).toPx())
                .roundToInt()
                .toFloat()
                .coerceAtLeast(1f)
        }
    }
    val profileExpandedFractionProvider: () -> Float = {
        if (mobileListState.firstVisibleItemIndex > 0) 0f else resolveProfileHeaderExpandedFraction(
            mobileListState.firstVisibleItemScrollOffset.toFloat(), profileCollapseRangeProvider(),
        )
    }
    val photoConfiguration = LocalConfiguration.current
    // Pull-down avatar expansion belongs to the portrait phone header.
    // Both MD3/Miuix and both glass states use this same geometry and gesture logic.
    val useFullWidthPhoto = !isTablet &&
        photoConfiguration.orientation != android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val pullExpandContext = LocalContext.current
    val pullExpandMode by remember(pullExpandContext) {
        com.android.purebilibili.core.store.ContentDisplayPreferences
            .profileSpacePullExpandMode(pullExpandContext)
    }.collectAsStateWithLifecycle(
        initialValue = com.android.purebilibili.core.store.ProfileSpacePullExpandMode.FULL_PREVIEW,
    )
    val photoExpansionEnabled = useFullWidthPhoto &&
        user.face.isNotBlank() &&
        pullExpandMode.enablesHeaderExpand
    val photoRangeProvider: () -> Float = {
        (photoState.viewportWidthPx - profileStatsTopProvider()).coerceAtLeast(0f)
    }
    val avatarEntranceScale = rememberProfileAvatarEntranceScale(
        entrance = avatarEntrance,
        pageActive = pageActive,
        photoState = photoState.takeIf { photoExpansionEnabled },
        photoUrl = user.face,
        photoRangeProvider = photoRangeProvider,
        listState = mobileListState,
    )
    val photoFractionProvider: () -> Float = { photoState.fraction(photoRangeProvider()) }
    val photoBottomProvider: () -> Float = { profileStatsTopProvider() + photoState.visualOffsetPx }
    val globalWallpaperVisible = LocalGlobalWallpaperBackdropVisible.current
    val backgroundMotion = ProfileBackgroundMotion(
        scrollOffsetPx = {
            if (mobileListState.firstVisibleItemIndex > 0) Float.POSITIVE_INFINITY
            else mobileListState.firstVisibleItemScrollOffset.toFloat()
        },
        pullOffsetPx = { photoState.visualOffsetPx },
        avatarShiftYPx = {
            with(density) {
                -(statusBarTopPadding + (PROFILE_EXPANDED_AVATAR_TOP_DP + 29f).dp).toPx() *
                    (1f - profileExpandedFractionProvider())
            }
        },
        wallpaperBoundaryPx = profileStatsTopProvider.takeIf { globalWallpaperVisible },
    )
    val photoConnection = rememberProfileAvatarExpansionConnection(
        state = photoState,
        listState = mobileListState,
        enabled = photoExpansionEnabled,
        rangeProvider = photoRangeProvider,
        photoUrl = user.face,
        onExpandToFullPreview = openAvatarPreview.takeIf { pullExpandMode.enablesFullPreview },
    )
    val photoScope = rememberCoroutineScope()
    val photoMotion = com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current &&
        !com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion() &&
        !com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced()
    val collapsePhoto: () -> Unit = {
        photoScope.launch { photoState.settle(false, photoRangeProvider(), 0f, density.density, photoMotion) }
    }
    val photoVisible by remember(photoState) { derivedStateOf { photoState.offsetPx > 0f } }
    SideEffect { isExpandedAvatarVisible = photoVisible }
    // 全图预览展开接管后（或关闭瞬间）静默归位过拉位移，避免展开时底图反向回弹、关闭时精准落回方图。
    LaunchedEffect(avatarPreview) {
        if (avatarPreview != null) {
            kotlinx.coroutines.delay(220L)
            photoState.releaseFullPreviewHold()
        } else {
            photoState.releaseFullPreviewHold()
        }
    }
    com.android.purebilibili.navigation3.SuppressPageFreeDragReturn(photoVisible)
    androidx.activity.compose.BackHandler(enabled = photoVisible) { collapsePhoto() }
    val photoResetRequest = rememberUpdatedState(scrollToTopRequestId to space.selectedTab)
    LaunchedEffect(photoState) {
        snapshotFlow { photoResetRequest.value }.drop(1).collect { photoState.reset() }
    }
    LaunchedEffect(photoExpansionEnabled) {
        if (!photoExpansionEnabled) photoState.reset()
    }
    val profileHeaderFling = rememberProfileHeaderFlingBehavior(mobileListState, profileCollapseRangeProvider)
    val isMobileScrolling by remember(mobileListState) {
        derivedStateOf { mobileListState.isScrollInProgress }
    }
    ObserveProfileScrollToTop(
        requestId = scrollToTopRequestId,
        listState = if (isTablet) tabletFeedListState else mobileListState,
        scrollState = if (isTablet) tabletRailScrollState else null
    )

    var mobileFeedRootTopPx by remember { mutableStateOf(0f) }
    val mobileTabsRootBottomPxRef = remember { floatArrayOf(Float.POSITIVE_INFINITY) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(photoConnection)
            .onSizeChanged {
                if (photoState.viewportWidthPx != it.width) {
                    photoState.viewportWidthPx = it.width
                    photoState.updateExpandedRange(photoRangeProvider())
                }
            },
    ) {
        if (isTablet) {
            val bottomDockClearance = (
                LocalBottomBarContentPadding.current - paddingValues.calculateBottomPadding()
            ).coerceAtLeast(0.dp)
            val tabletMotionEnabled = com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current &&
                !com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion()
            val tabletEntrance = remember(user.mid) {
                Animatable(if (tabletMotionEnabled) 0f else 1f)
            }
            LaunchedEffect(user.mid, tabletMotionEnabled, pageActive) {
                if (!pageActive) return@LaunchedEffect
                if (!tabletMotionEnabled) {
                    tabletEntrance.snapTo(1f)
                } else if (tabletEntrance.value < 1f) {
                    tabletEntrance.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 300, easing = AppMotionEasing.EaseOutQuint),
                    )
                }
            }
            val tabletAdaptiveInfo = LocalAppWindowAdaptiveInfo.current
            val useVerticalHingePanes = tabletAdaptiveInfo.shouldAvoidHinge &&
                tabletAdaptiveInfo.foldingFeature.hingeOrientation == AppHingeOrientation.Vertical
            val (railMinWidthDp, railMaxWidthDp) = resolveProfileTabletRailWidthBoundsDp(
                windowWidthDp = photoConfiguration.screenWidthDp,
            )
            val topFeedPadding = if (hasWallpaper) tabletWallpaperRevealHeight else 12.dp
            val tabletSurfaceChrome = remember(
                isDarkTheme,
                colorScheme.onSurface,
                colorScheme.onSurfaceVariant,
            ) {
                resolveProfileTabletHeaderSurfaceChrome(
                    isDarkTheme = isDarkTheme,
                    onSurfaceColor = colorScheme.onSurface,
                    onSurfaceVariantColor = colorScheme.onSurfaceVariant,
                )
            }
            val renderLeftRail: @Composable (Modifier) -> Unit = { railModifier ->
                Column(
                    modifier = railModifier
                        .graphicsLayer {
                            val p = tabletEntrance.value
                            alpha = p
                            translationY = (1f - p) * 14.dp.toPx()
                        }
                        .verticalScroll(tabletRailScrollState),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    ProfileSpaceHeader(
                        user = user,
                        editableAccount = editableAccount,
                        onAvatarClick = openAvatarPreview,
                        avatarSourceRect = avatarSourceRect,
                        avatarEntranceScale = avatarEntranceScale,
                        compact = true,
                        heroChrome = heroChrome,
                        surfaceChrome = tabletSurfaceChrome,
                        showWallpaperAction = true,
                        showEditProfileButton = showProfileEditButton,
                        onEditClick = { showEditDialog = true },
                        onWallpaperActionClick = { showWallpaperActionSheet = true },
                        onFollowingClick = onFollowingClick,
                        onFansClick = onFansClick,
                        onDynamicsClick = { onTabSelected(ProfileSpaceMainTab.DYNAMIC) },
                        identityAreaMinHeight = tabletWallpaperRevealHeight,
                        modifier = if (hasWallpaper) Modifier else Modifier.padding(top = 12.dp),
                    )
                    ProfileQuickAccessDashboard(
                        favoriteFolderShortcuts = favoriteFolderShortcuts,
                        onDownloadClick = onDownloadClick,
                        onHistoryClick = onHistoryClick,
                        onPersonalRecapClick = onPersonalRecapClick,
                        onSubscriptionClick = onSubscriptionClick,
                        onWatchLaterClick = onWatchLaterClick,
                        onFavoriteClick = onFavoriteClick,
                        onFavoriteFolderClick = onFavoriteFolderClick,
                        contentColor = contentChrome.onSurfaceColor,
                        customization = layoutCustomization,
                        onLongPressModule = onLongPressDashboardModule,
                        onLongPressQuickShortcut = onLongPressQuickShortcut,
                    )
                    Spacer(modifier = Modifier.height(bottomDockClearance + 16.dp))
                }
            }
            val renderRightFeed: @Composable (Modifier) -> Unit = { feedModifier ->
                ProfileSpaceFeedColumn(
                    user = user,
                    space = space,
                    showServicesInHome = false,
                    favoriteFolderShortcuts = favoriteFolderShortcuts,
                    layoutCustomization = layoutCustomization,
                    onLongPressHomeModule = onLongPressHomeModule,
                    onTabSelected = onTabSelected,
                    onFavoriteClick = onFavoriteClick,
                    onFavoriteFolderClick = onFavoriteFolderClick,
                    onBangumiClick = onBangumiClick,
                    onBangumiMoreClick = onBangumiMoreClick,
                    onVideoClick = onVideoClick,
                    onContentRetry = onContentRetry,
                    onHistoryClick = onHistoryClick,
                    showHistoryService = showHistoryService,
                    onDownloadClick = onDownloadClick,
                    onWatchLaterClick = onWatchLaterClick,
                    onInboxClick = onInboxClick,
                    onAccountManageClick = onAccountManageClick,
                    onLogout = onLogout,
                    onDynamicDeleteClick = onDynamicDeleteClick,
                    contentChrome = contentChrome,
                    modifier = feedModifier.graphicsLayer {
                        val p = tabletEntrance.value
                        alpha = p
                        translationY = (1f - p) * 20.dp.toPx()
                    },
                    contentPadding = PaddingValues(
                        top = topFeedPadding,
                        bottom = maxOf(48.dp, bottomDockClearance),
                    ),
                    listState = tabletFeedListState,
                    pagerState = pagerState,
                    onTabsHeightChanged = onTabletFeedTabsHeightChanged,
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (hazeState != null) Modifier.hazeSourceCompat(hazeState) else Modifier)
                    .padding(paddingValues)
                    .then(
                        when (LocalVerticalPhoneDockSpace.current?.placement) {
                            PhoneDockPlacement.Left -> Modifier.windowInsetsPadding(
                                verticalPhoneDockProtectedEdges().only(WindowInsetsSides.Left),
                            )
                            PhoneDockPlacement.Right -> Modifier.windowInsetsPadding(
                                verticalPhoneDockProtectedEdges().only(WindowInsetsSides.Right),
                            )
                            else -> Modifier
                        },
                    ),
            ) {
                if (useVerticalHingePanes) {
                    AppHingePaneLayout(
                        modifier = Modifier.fillMaxSize(),
                        primaryContent = {
                            renderLeftRail(
                                Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp),
                            )
                        },
                        secondaryContent = {
                            renderRightFeed(
                                Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 12.dp),
                            )
                        },
                        applyPaneParallax = true,
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        renderLeftRail(Modifier.widthIn(min = railMinWidthDp.dp, max = railMaxWidthDp.dp))
                        renderRightFeed(Modifier.weight(1f))
                    }
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .profileProgressiveBackdrop(progressiveTopChrome)
                    .then(if (hazeState != null) Modifier.hazeSourceCompat(hazeState) else Modifier)
                    .then(
                        if (globalWallpaperVisible) Modifier.sharedGlobalWallpaperBackground(Color.Transparent)
                        else Modifier.background(colorScheme.surface)
                    ),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                ) {
                    CompositionLocalProvider(LocalProfileBackgroundMotion provides backgroundMotion) {
                        captureBackground()
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .contentTabPagerGestures(
                            pager = pagerState,
                            enabled = profileTabs.size > 1,
                            contentTopPx = { mobileTabsRootBottomPxRef[0] - mobileFeedRootTopPx },
                        ),
                ) {
                    LazyColumn(
                        state = mobileListState,
                        flingBehavior = profileHeaderFling,
                        showScrollBar = false,
                        modifier = Modifier
                            .fillMaxSize()
                            .onGloballyPositioned { mobileFeedRootTopPx = it.boundsInRoot().top },
                        contentPadding = PaddingValues(
                            bottom = maxOf(
                                paddingValues.calculateBottomPadding() + 24.dp,
                                LocalBottomBarContentPadding.current + 24.dp,
                            ),
                        ),
                    ) {
                        item(key = "hero", contentType = "profile_hero") {
                            Box(
                                Modifier.layout { measurable, constraints ->
                                    val extra = photoState.visualOffsetPx.toInt()
                                    val child = measurable.measure(constraints)
                                    layout(child.width, child.height + extra) { child.placeRelative(0, extra) }
                                },
                            ) {
                                ProfileSpaceHeroHeader(
                                    user = user,
                                    editableAccount = editableAccount,
                                    onAvatarClick = openAvatarPreview,
                                    avatarSourceRect = avatarSourceRect,
                                    heroChrome = heroChrome,
                                    layoutTokens = layoutTokens,
                                    showWallpaperAction = false,
                                    showEditProfileButton = showProfileEditButton,
                                    onEditClick = { showEditDialog = true },
                                    onWallpaperActionClick = { showWallpaperActionSheet = true },
                                    onFollowingClick = onFollowingClick,
                                    onFansClick = onFansClick,
                                    onDynamicsClick = { onTabSelected(ProfileSpaceMainTab.DYNAMIC) },
                                    showIdentity = false,
                                    identityReserve = with(density) { profileStatsTopProvider().toDp() },
                                    topClipProvider = {
                                        with(density) { (statusBarTopPadding + 56.dp).toPx() } +
                                            mobileListState.firstVisibleItemScrollOffset.toFloat() - photoState.visualOffsetPx
                                    },
                                )
                            }
                        }
                        item(key = "sheet", contentType = "profile_sheet") {
                            ProfileContentSheet(
                                contentChrome = contentChrome,
                                layoutTokens = layoutTokens,
                            ) {
                                ProfileQuickAccessDashboard(
                                    favoriteFolderShortcuts = favoriteFolderShortcuts,
                                    onDownloadClick = onDownloadClick,
                                    onHistoryClick = onHistoryClick,
                                    onPersonalRecapClick = onPersonalRecapClick,
                                    onSubscriptionClick = onSubscriptionClick,
                                    onWatchLaterClick = onWatchLaterClick,
                                    onFavoriteClick = onFavoriteClick,
                                    onFavoriteFolderClick = onFavoriteFolderClick,
                                    contentColor = contentChrome.onSurfaceColor,
                                    customization = layoutCustomization,
                                    onLongPressModule = onLongPressDashboardModule,
                                    onLongPressQuickShortcut = onLongPressQuickShortcut,
                                )
                                if (profileTabs.isNotEmpty()) {
                                    ProfileSpaceTabs(
                                        selectedTab = space.selectedTab,
                                        onTabSelected = onTabSelected,
                                        tabs = profileTabs,
                                        modifier = Modifier.onGloballyPositioned {
                                            mobileTabsRootBottomPxRef[0] = it.boundsInRoot().bottom
                                        },
                                        pagerState = pagerState,
                                    )
                                    AppHorizontalPager(
                                        state = pagerState,
                                        userScrollEnabled = false,
                                        verticalAlignment = Alignment.Top,
                                        key = { index -> profileTabs.getOrNull(index)?.tab ?: index },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) { page ->
                                        val pageTab = profileTabs.getOrNull(page)?.tab ?: return@AppHorizontalPager
                                        val pageSpace = space.copy(selectedTab = pageTab)
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 240.dp),
                                        ) {
                                            ProfileSpaceTabBody(
                                                user = user,
                                                space = pageSpace,
                                                showServicesInHome = true,
                                                favoriteFolderShortcuts = favoriteFolderShortcuts,
                                                layoutCustomization = layoutCustomization,
                                                onLongPressHomeModule = onLongPressHomeModule,
                                                onFavoriteClick = onFavoriteClick,
                                                onFavoriteFolderClick = onFavoriteFolderClick,
                                                onBangumiClick = onBangumiClick,
                                                onBangumiMoreClick = onBangumiMoreClick,
                                                onVideoClick = onVideoClick,
                                                onContentRetry = onContentRetry,
                                                onHistoryClick = onHistoryClick,
                                                showHistoryService = showHistoryService,
                                                onDownloadClick = onDownloadClick,
                                                onWatchLaterClick = onWatchLaterClick,
                                                onInboxClick = onInboxClick,
                                                onAccountManageClick = onAccountManageClick,
                                                onLogout = onLogout,
                                                onDynamicDeleteClick = onDynamicDeleteClick,
                                                contentChrome = contentChrome,
                                                embeddedInPanel = true,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            ProfileIdentityHeader(
                user = user,
                heroChrome = heroChrome,
                collapsedTextColor = contentChrome.onSurfaceColor,
                statusBarTopPadding = statusBarTopPadding,
                expandedFractionProvider = profileExpandedFractionProvider,
                statsTopProvider = profileStatsTopProvider,
                collapseRangeProvider = profileCollapseRangeProvider,
                onIdentityMeasured = { nameHeight, uidHeight ->
                    val statsTop = resolveProfileIdentityStatsTopPx(
                        statusBarTopPx = with(density) { statusBarTopPadding.toPx() },
                        density = density.density,
                        nameHeightPx = nameHeight,
                        uidHeightPx = uidHeight,
                    )
                    if (identityStatsTopPx != statsTop) {
                        identityStatsTopPx = statsTop
                        photoState.updateExpandedRange(photoRangeProvider())
                    }
                },
                listState = mobileListState,
                flingBehavior = profileHeaderFling,
                onAvatarClick = openAvatarPreview,
                avatarSourceRect = avatarSourceRect,
                avatarEntranceScale = avatarEntranceScale,
                photoState = photoState.takeIf { photoExpansionEnabled },
                photoFractionProvider = photoFractionProvider,
                photoBottomProvider = photoBottomProvider,
                photoScrollConnection = photoConnection,
                onCollapsePhoto = collapsePhoto,
                onHeaderBackgroundClick = openHeaderPreview,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .layout { measurable, constraints ->
                        // The native avatar host must stop above the scrolling statistics.
                        // A full-hero AndroidView intercepts taps even in its transparent area.
                        val toolbarHeight = (statusBarTopPadding + 56.dp).roundToPx()
                        val statsTop = if (mobileListState.firstVisibleItemIndex > 0) {
                            toolbarHeight
                        } else {
                            (profileStatsTopProvider() + photoState.visualOffsetPx).toInt() - mobileListState.firstVisibleItemScrollOffset
                        }
                        val height = statsTop.coerceIn(
                            toolbarHeight.coerceAtMost(constraints.maxHeight),
                            constraints.maxHeight,
                        )
                        val placeable = measurable.measure(
                            constraints.copy(minHeight = height, maxHeight = height)
                        )
                        layout(placeable.width, placeable.height) {
                            placeable.placeRelative(0, 0)
                        }
                    },
            )
            }
            ProfilePinnedSpaceTopBarBackground(
                progressiveTopChrome = progressiveTopChrome,
                statusBarTopPadding = statusBarTopPadding,
                modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
            )
            ProfilePinnedSpaceTopBar(
                listState = mobileListState,
                heroTextColor = heroChrome.textColor,
                contentColor = contentChrome.onSurfaceColor,
                statusBarTopPadding = statusBarTopPadding,
                privacyModeEnabled = privacyModeEnabled,
                onBack = if (photoVisible) collapsePhoto else onBack,
                onSearchClick = onSearchClick,
                onInboxClick = onInboxClick,
                onPrivacyClick = onPrivacyClick,
                onAccountManageClick = onAccountManageClick,
                onThemeClick = onThemeClick,
                onSettingsClick = onSettingsClick,
                onCustomizeLayoutClick = onCustomizeLayoutClick,
                onWallpaperClick = { showWallpaperActionSheet = true },
                onEditClick = { showEditDialog = true },
                topBarBackdrop = progressiveTopChrome.backdrop,
                photoFractionProvider = photoFractionProvider,
                // Only transparent actions sit above the avatar; the chrome background stays below it.
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .zIndex(1f),
            )
            }
        }
    }
}

@Composable
private fun ProfilePinnedSpaceTopBarBackground(
    progressiveTopChrome: ProfileProgressiveTopChrome,
    statusBarTopPadding: Dp,
    modifier: Modifier = Modifier,
) {
    BiliPaiImmersiveTopBar(
        backdrop = progressiveTopChrome.backdrop,
        enabled = progressiveTopChrome.enabled,
        headerBlurActive = false,
        fadeEnabled = if (progressiveTopChrome.enabled) false else null,
        opaqueBackgroundFallback = false,
        modifier = modifier,
    ) {
        Spacer(Modifier.fillMaxWidth().height(statusBarTopPadding + 56.dp))
    }
}

@Composable
private fun ProfilePinnedSpaceTopBar(
    listState: LazyListState,
    heroTextColor: Color,
    contentColor: Color,
    statusBarTopPadding: Dp,
    privacyModeEnabled: Boolean,
    onBack: () -> Unit,
    onSearchClick: () -> Unit,
    onInboxClick: () -> Unit,
    onPrivacyClick: () -> Unit,
    onAccountManageClick: () -> Unit,
    onThemeClick: (androidx.compose.ui.geometry.Offset) -> Unit,
    onSettingsClick: () -> Unit,
    onCustomizeLayoutClick: (() -> Unit)? = null,
    onWallpaperClick: () -> Unit,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier,
    topBarBackdrop: top.yukonga.miuix.kmp.blur.Backdrop? = null,
    photoFractionProvider: () -> Float = { 0f },
) {
    val openLedger = LocalProfileLedgerNavigation.current
    val openComments = LocalProfileCommentsNavigation.current
    val topChromeScrim = remember(listState) {
        derivedStateOf {
            resolveProfilePinnedTopChromeScrim(
                firstVisibleItemIndex = listState.firstVisibleItemIndex,
                firstVisibleItemScrollOffset = listState.firstVisibleItemScrollOffset,
            )
        }
    }
    val topBarIconColorProvider: () -> Color = remember(heroTextColor, contentColor, topChromeScrim) {
        {
            androidx.compose.ui.graphics.lerp(
                heroTextColor,
                contentColor,
                topChromeScrim.value,
            )
        }
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = statusBarTopPadding)
            .height(56.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        var showQrAuthorization by remember { mutableStateOf(false) }
        if (showQrAuthorization) {
            OfficialQrAuthorizationDialog(onDismiss = { showQrAuthorization = false })
        }
        val liquidGlassEnabled = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled
        val resolvedTopBarBackdrop = topBarBackdrop
            ?: com.android.purebilibili.core.ui.components.LocalAppTopBarIconBackdrop.current
        val useTopBarBackdropDecoration = liquidGlassEnabled && resolvedTopBarBackdrop != null
        val haloModifier = if (!useTopBarBackdropDecoration && heroTextColor == Color.White) {
            Modifier
                .clip(CircleShape)
                .drawBehind {
                    val haloAlpha = ((1f - topChromeScrim.value) * (1f - photoFractionProvider())).coerceIn(0f, 1f)
                    if (haloAlpha > 0.001f) {
                        drawRect(Color.Black.copy(alpha = 0.28f * haloAlpha))
                    }
                }
        } else {
            Modifier
        }
        CompositionLocalProvider(
            com.android.purebilibili.core.ui.components.LocalAppTopBarIconBackdrop provides resolvedTopBarBackdrop,
            com.android.purebilibili.core.ui.components.LocalAppTopBarIconDecorationEnabled provides
                useTopBarBackdropDecoration,
        ) {
        AppIconButton(
            onClick = onBack,
            modifier = haloModifier,
        ) {
            ProfilePhotoToolbarIcon(
                imageVector = rememberAppBackIcon(),
                contentDescription = stringResource(R.string.common_back),
                photoFractionProvider = photoFractionProvider,
                normalColorProvider = topBarIconColorProvider,
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        Box(
            modifier = haloModifier,
        ) {
        AppWindowActionMenu(
            onActionSource = LocalProfileAccountPopupSource.current,
            groups = listOf(
                listOf(
                    AppWindowAction(label = stringResource(R.string.common_search), onClick = onSearchClick),
                    AppWindowAction(label = stringResource(R.string.home_top_action_inbox), onClick = onInboxClick),
                    AppWindowAction(label = stringResource(R.string.profile_edit_profile), onClick = onEditClick),
                    AppWindowAction(
                        label = stringResource(R.string.profile_menu_account_records),
                        children = listOf(
                            AppWindowAction(label = stringResource(R.string.home_switch_account), onClick = onAccountManageClick),
                            AppWindowAction(label = stringResource(R.string.profile_menu_qr_authorize), onClick = { showQrAuthorization = true }),
                        ) + ledgerMenuActions(openLedger, openComments),
                    ),
                ),
                listOf(
                    AppWindowAction(
                        label = stringResource(
                            if (privacyModeEnabled) R.string.profile_menu_disable_incognito
                            else R.string.profile_menu_enable_incognito
                        ),
                        onClick = onPrivacyClick,
                    ),
                    AppWindowAction(
                        label = stringResource(R.string.profile_menu_theme_wallpaper),
                        children = listOf(
                            AppWindowAction(
                                label = stringResource(R.string.profile_menu_switch_theme),
                                onClick = { onThemeClick(androidx.compose.ui.geometry.Offset.Unspecified) },
                            ),
                            AppWindowAction(label = stringResource(R.string.profile_menu_change_wallpaper), onClick = onWallpaperClick),
                        ),
                    ),
                ) + listOfNotNull(
                    onCustomizeLayoutClick?.let { action ->
                        AppWindowAction(
                            label = stringResource(R.string.profile_layout_customize_title),
                            onClick = action,
                        )
                    }
                ) + listOf(
                    AppWindowAction(label = stringResource(R.string.bottom_nav_settings), onClick = onSettingsClick),
                ),
            ),
        ) {
            ProfilePhotoToolbarIcon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = stringResource(R.string.common_more),
                photoFractionProvider = photoFractionProvider,
                normalColorProvider = topBarIconColorProvider,
            )
        }
        }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProfileSpaceFeedColumn(
    user: UserState,
    space: ProfileSpaceUiState,
    showServicesInHome: Boolean,
    favoriteFolderShortcuts: List<ProfileFavoriteFolderShortcut>,
    layoutCustomization: ProfileLayoutCustomization = ProfileLayoutCustomization(),
    onLongPressHomeModule: ((ProfileHomeModule) -> Unit)? = null,
    onTabSelected: (ProfileSpaceMainTab) -> Unit,
    onFavoriteClick: () -> Unit,
    onFavoriteFolderClick: (Long, Long, String) -> Unit,
    onBangumiClick: (Long, Long) -> Unit,
    onBangumiMoreClick: () -> Unit,
    onVideoClick: (String) -> Unit,
    onContentRetry: () -> Unit,
    onHistoryClick: () -> Unit,
    showHistoryService: Boolean,
    onDownloadClick: () -> Unit,
    onWatchLaterClick: () -> Unit,
    onInboxClick: () -> Unit,
    onAccountManageClick: () -> Unit,
    onLogout: () -> Unit,
    onDynamicDeleteClick: (DynamicDeleteAction) -> Unit,
    contentChrome: ProfileContentChrome,
    modifier: Modifier,
    contentPadding: PaddingValues,
    listState: LazyListState,
    pagerState: PagerState,
    onTabsHeightChanged: (Int) -> Unit = {},
) {
    var feedRootTopPx by remember { mutableStateOf(0f) }
    val tabsRootBottomPxRef = remember { floatArrayOf(Float.POSITIVE_INFINITY) }
    val tabs = remember(layoutCustomization.tabOrder, layoutCustomization.hiddenTabs) {
        resolveVisibleProfileSpaceTabs(layoutCustomization)
    }
    val density = LocalDensity.current
    val contentTopPx = with(density) { contentPadding.calculateTopPadding().toPx() }
    val isTabsPinned by remember(listState, contentTopPx) {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 ||
                listState.firstVisibleItemScrollOffset > contentTopPx + 4f
        }
    }
    val pinnedTabsBackdrop = profileContentBackgroundColor(contentChrome.surfaceColor).copy(alpha = 0.92f)
    Box(
        modifier = modifier
            .fillMaxHeight()
            .contentTabPagerGestures(
                pager = pagerState,
                enabled = tabs.size > 1,
                contentTopPx = {
                    if (listState.firstVisibleItemIndex > 0) 0f else tabsRootBottomPxRef[0] - feedRootTopPx
                },
            ),
    ) {
        LazyColumn(
            state = listState,
            showScrollBar = false,
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { feedRootTopPx = it.boundsInRoot().top },
            contentPadding = contentPadding,
        ) {
            if (tabs.isNotEmpty()) {
                stickyHeader(key = "tabs", contentType = "profile_tabs") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { onTabsHeightChanged(it.height) }
                            .then(
                                if (isTabsPinned) Modifier.background(pinnedTabsBackdrop)
                                else Modifier
                            )
                            .padding(vertical = 4.dp),
                    ) {
                        ProfileSpaceTabs(
                            selectedTab = space.selectedTab,
                            onTabSelected = onTabSelected,
                            tabs = tabs,
                            modifier = Modifier.onGloballyPositioned {
                                tabsRootBottomPxRef[0] = it.boundsInRoot().bottom
                            },
                            pagerState = pagerState,
                        )
                    }
                }
                item(key = "body", contentType = "profile_tab_body") {
                    AppHorizontalPager(
                        state = pagerState,
                        userScrollEnabled = false,
                        verticalAlignment = Alignment.Top,
                        key = { index -> tabs.getOrNull(index)?.tab ?: index },
                        modifier = Modifier.fillMaxWidth(),
                    ) { page ->
                        val pageTab = tabs.getOrNull(page)?.tab ?: return@AppHorizontalPager
                        val pageSpace = space.copy(selectedTab = pageTab)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 240.dp),
                        ) {
                            ProfileSpaceTabBody(
                                user = user,
                                space = pageSpace,
                                showServicesInHome = showServicesInHome,
                                favoriteFolderShortcuts = favoriteFolderShortcuts,
                                layoutCustomization = layoutCustomization,
                                onLongPressHomeModule = onLongPressHomeModule,
                                onFavoriteClick = onFavoriteClick,
                                onFavoriteFolderClick = onFavoriteFolderClick,
                                onBangumiClick = onBangumiClick,
                                onBangumiMoreClick = onBangumiMoreClick,
                                onVideoClick = onVideoClick,
                                onContentRetry = onContentRetry,
                                onHistoryClick = onHistoryClick,
                                showHistoryService = showHistoryService,
                                onDownloadClick = onDownloadClick,
                                onWatchLaterClick = onWatchLaterClick,
                                onInboxClick = onInboxClick,
                                onAccountManageClick = onAccountManageClick,
                                onLogout = onLogout,
                                onDynamicDeleteClick = onDynamicDeleteClick,
                                contentChrome = contentChrome,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileTopActions(
    compact: Boolean,
    privacyModeEnabled: Boolean,
    onSearchClick: () -> Unit,
    onInboxClick: () -> Unit,
    onPrivacyClick: () -> Unit,
    onAccountClick: () -> Unit,
    onThemeClick: (androidx.compose.ui.geometry.Offset) -> Unit,
    onSettingsClick: () -> Unit,
    tint: Color,
    onWallpaperClick: (() -> Unit)? = null,
    onCustomizeLayoutClick: (() -> Unit)? = null,
) {
    val accountAction = rememberProfileAccountPopupAction(onAccountClick)
    val openLedger = LocalProfileLedgerNavigation.current
    val openComments = LocalProfileCommentsNavigation.current
    var showQrAuthorization by remember { mutableStateOf(false) }
    if (showQrAuthorization) {
        OfficialQrAuthorizationDialog(onDismiss = { showQrAuthorization = false })
    }
    AppIconButton(onClick = { showQrAuthorization = true }) {
        AppIcon(Icons.Rounded.QrCodeScanner, contentDescription = stringResource(R.string.profile_menu_qr_authorize), tint = tint)
    }
    ProfileNavigationIconButton(BiliPaiNavKey.Search(), onSearchClick) {
        AppIcon(Icons.Rounded.Search, contentDescription = stringResource(R.string.common_search), tint = tint)
    }
    ProfileNavigationIconButton(BiliPaiNavKey.Inbox, onInboxClick) {
        AppIcon(rememberAppInboxIcon(), contentDescription = stringResource(R.string.home_top_action_inbox), tint = tint)
    }
    if (!compact) {
        AppIconButton(onClick = onPrivacyClick) {
            AppIcon(
                rememberAppLockIcon(),
                contentDescription = stringResource(
                    if (privacyModeEnabled) R.string.profile_menu_disable_incognito_short
                    else R.string.profile_menu_enable_incognito_short
                ),
                tint = tint,
            )
        }
        AppIconButton(onClick = accountAction.onClick, modifier = accountAction.modifier) {
            AppIcon(rememberAppProfileAddIcon(), contentDescription = stringResource(R.string.home_switch_account), tint = tint)
        }
        var themeToggleAnchor by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Unspecified) }
        AppIconButton(
            onClick = { onThemeClick(themeToggleAnchor) },
            modifier = Modifier.onGloballyPositioned { coordinates ->
                themeToggleAnchor = coordinates.boundsInWindow().center
            },
        ) {
            AppIcon(Icons.Rounded.DarkMode, contentDescription = stringResource(R.string.profile_menu_switch_theme), tint = tint)
        }
        ProfileNavigationIconButton(BiliPaiNavKey.Settings, onSettingsClick) {
            AppIcon(rememberAppSettingsIcon(), contentDescription = stringResource(R.string.bottom_nav_settings), tint = tint)
        }
    } else {
        AppWindowActionMenu(
            onActionSource = LocalProfileAccountPopupSource.current,
            groups = listOf(
                buildList {
                    add(
                        AppWindowAction(
                            label = stringResource(
                                if (privacyModeEnabled) R.string.profile_menu_disable_incognito
                                else R.string.profile_menu_enable_incognito
                            ),
                            onClick = onPrivacyClick,
                        )
                    )
                    add(AppWindowAction(label = stringResource(R.string.home_switch_account), onClick = onAccountClick))
                    addAll(ledgerMenuActions(openLedger, openComments))
                    add(
                        AppWindowAction(
                            label = stringResource(R.string.profile_menu_switch_theme),
                            onClick = { onThemeClick(androidx.compose.ui.geometry.Offset.Unspecified) },
                        ),
                    )
                    onWallpaperClick?.let { action ->
                        add(AppWindowAction(label = stringResource(R.string.profile_menu_change_wallpaper), onClick = action))
                    }
                    onCustomizeLayoutClick?.let { action ->
                        add(AppWindowAction(label = stringResource(R.string.profile_layout_customize_title), onClick = action))
                    }
                    add(AppWindowAction(label = stringResource(R.string.bottom_nav_settings), onClick = onSettingsClick))
                }
            ),
        ) {
                AppIcon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.common_more), tint = tint)
        }
    }
    if (!compact && (openLedger != null || openComments != null || onCustomizeLayoutClick != null)) {
        AppWindowActionMenu(
            groups = listOf(
                ledgerMenuActions(openLedger, openComments) + listOfNotNull(
                    onCustomizeLayoutClick?.let { action ->
                        AppWindowAction(label = stringResource(R.string.profile_layout_customize_title), onClick = action)
                    }
                )
            )
        ) {
            AppIcon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.profile_menu_comment_account_ledger), tint = tint)
        }
    }

}

@Composable
private fun ProfileNavigationIconButton(
    target: BiliPaiNavKey,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val control = rememberSystemWindowNavigationControl(target, CircleShape, onClick)
    AppIconButton(onClick = control.onClick, modifier = control.modifier, content = content)
}

private data class ProfileQuickAccess(
    val label: String,
    val icon: ImageVector,
    val target: BiliPaiNavKey,
    val action: () -> Unit,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProfileQuickAccessDashboard(
    favoriteFolderShortcuts: List<ProfileFavoriteFolderShortcut>,
    onDownloadClick: () -> Unit,
    onHistoryClick: () -> Unit,
    onPersonalRecapClick: (() -> Unit)? = null,
    onSubscriptionClick: () -> Unit,
    onWatchLaterClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    onFavoriteFolderClick: (Long, Long, String) -> Unit,
    contentColor: Color,
    customization: ProfileLayoutCustomization = ProfileLayoutCustomization(),
    onLongPressModule: ((ProfileDashboardModule) -> Unit)? = null,
    onLongPressQuickShortcut: ((ProfileQuickShortcut) -> Unit)? = null,
) = NavigationControlMotionGroup {
    val visibleModules = remember(customization) {
        customization.dashboardOrder.filterNot { it in customization.hiddenDashboardModules }
    }
    val visibleShortcuts = remember(customization.quickShortcutOrder, customization.hiddenQuickShortcuts) {
        resolveVisibleProfileQuickShortcuts(customization)
    }
    val hasVisibleContent = visibleModules.any { module ->
        when (module) {
            ProfileDashboardModule.QUICK_SHORTCUTS -> visibleShortcuts.isNotEmpty()
            ProfileDashboardModule.ANNUAL_REPORT ->
                com.android.purebilibili.feature.web.annualReportAvailable() &&
                    LocalProfileAnnualReportNavigation.current != null
            ProfileDashboardModule.PERSONAL_RECAP -> onPersonalRecapClick != null
            ProfileDashboardModule.FAVORITE_SHORTCUTS -> favoriteFolderShortcuts.isNotEmpty()
        }
    }
    if (!hasVisibleContent) return@NavigationControlMotionGroup

    val offlineLabel = stringResource(R.string.drawer_offline_cache)
    val offlineIcon = rememberAppDownloadIcon()
    val historyLabel = stringResource(R.string.bottom_nav_history)
    val historyIcon = rememberAppHistoryIcon()
    val subscriptionLabel = stringResource(R.string.bottom_nav_subscriptions)
    val subscriptionIcon = rememberAppBookmarkIcon()
    val watchLaterLabel = stringResource(R.string.bottom_nav_watch_later_desc)
    val watchLaterIcon = rememberAppWatchLaterIcon()
    val shortcuts = visibleShortcuts.map { shortcut ->
        shortcut to when (shortcut) {
            ProfileQuickShortcut.OFFLINE_CACHE -> ProfileQuickAccess(offlineLabel, offlineIcon, BiliPaiNavKey.DownloadList, onDownloadClick)
            ProfileQuickShortcut.HISTORY -> ProfileQuickAccess(historyLabel, historyIcon, BiliPaiNavKey.History, onHistoryClick)
            ProfileQuickShortcut.SUBSCRIPTIONS -> ProfileQuickAccess(subscriptionLabel, subscriptionIcon, BiliPaiNavKey.FavoriteSubscribed, onSubscriptionClick)
            ProfileQuickShortcut.WATCH_LATER -> ProfileQuickAccess(watchLaterLabel, watchLaterIcon, BiliPaiNavKey.WatchLater, onWatchLaterClick)
        }
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        visibleModules.forEach { module ->
            when (module) {
                ProfileDashboardModule.QUICK_SHORTCUTS -> if (shortcuts.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        shortcuts.forEach { (shortcut, access) ->
                            val (label, icon, target, action) = access
                            val shape = AppShapes.container(ContainerLevel.Card)
                            val control = rememberSystemWindowNavigationControl(target, shape, action)
                            AppSurface(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 74.dp)
                                    .clip(shape)
                                    .combinedClickable(
                                        onClick = control.onClick,
                                        onLongClick = onLongPressQuickShortcut?.let { cb ->
                                            { cb(shortcut) }
                                        } ?: onLongPressModule?.let { cb ->
                                            { cb(ProfileDashboardModule.QUICK_SHORTCUTS) }
                                        },
                                    )
                                    .then(control.modifier),
                                shape = shape,
                                color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f),
                                border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.24f)),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(AppContentColors.accent().copy(alpha = 0.12f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        AppIcon(
                                            icon,
                                            contentDescription = null,
                                            tint = AppContentColors.accent(),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    AppText(
                                        label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = contentColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
                ProfileDashboardModule.ANNUAL_REPORT -> ProfileAnnualReportCard(
                    contentColor = contentColor,
                    onLongClick = onLongPressModule?.let { cb ->
                        { cb(ProfileDashboardModule.ANNUAL_REPORT) }
                    },
                )
                ProfileDashboardModule.PERSONAL_RECAP -> if (onPersonalRecapClick != null) {
                    ProfileReportCard(
                        BiliPaiNavKey.PersonalRecap, Icons.Outlined.BarChart,
                        stringResource(R.string.history_activity_stats),
                        stringResource(R.string.profile_stats_recap_subtitle), contentColor,
                        onLongClick = onLongPressModule?.let { cb ->
                            { cb(ProfileDashboardModule.PERSONAL_RECAP) }
                        },
                        onClick = onPersonalRecapClick,
                    )
                }
                ProfileDashboardModule.FAVORITE_SHORTCUTS -> if (favoriteFolderShortcuts.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = {},
                                    onLongClick = onLongPressModule?.let { cb ->
                                        { cb(ProfileDashboardModule.FAVORITE_SHORTCUTS) }
                                    },
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppText(
                                stringResource(R.string.bottom_nav_favorite_desc),
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = contentColor,
                            )
                            AppTextButton(onClick = onFavoriteClick) { AppText(stringResource(R.string.search_zone_all)) }
                        }
                        ProfileFavoriteFolderShortcutGrid(
                            shortcuts = favoriteFolderShortcuts,
                            onFavoriteFolderClick = onFavoriteFolderClick,
                            contentColor = contentColor,
                            compactHorizontal = true,
                            onMoreClick = onFavoriteClick,
                        )
                    }
                }
            }
        }
    }
}

private val LocalProfileAnnualReportNavigation =
    androidx.compose.runtime.staticCompositionLocalOf<((BiliPaiNavKey.Web) -> Unit)?> { null }

@Composable
private fun ProfileAnnualReportCard(
    contentColor: Color,
    guest: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    if (!com.android.purebilibili.feature.web.annualReportAvailable()) return
    LocalProfileAnnualReportNavigation.current?.let { openReport ->
        val title = stringResource(R.string.annual_report_title)
        val report = BiliPaiNavKey.Web(
            com.android.purebilibili.feature.web.ANNUAL_REPORT_URL, title,
        )
        ProfileReportCard(
            if (guest) BiliPaiNavKey.Login else report, com.android.purebilibili.core.ui.rememberAppTvIcon(),
            title, stringResource(if (guest) R.string.annual_report_login else R.string.annual_report_subtitle),
            contentColor, onLongClick = onLongClick,
        ) { openReport(report) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProfileReportCard(
    target: BiliPaiNavKey,
    icon: ImageVector,
    title: String,
    subtitle: String,
    contentColor: Color,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val recapShape = AppShapes.container(ContainerLevel.Card)
    val recapControl = rememberSystemWindowNavigationControl(
        target,
        recapShape,
        onClick,
    )
    AppSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(recapShape)
            .combinedClickable(
                onClick = recapControl.onClick,
                onLongClick = onLongClick,
            )
            .then(recapControl.modifier),
        shape = recapShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f),
        border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.24f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(AppContentColors.accent().copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = AppContentColors.accent(),
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                AppText(
                    text = title,
                    style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor,
                )
                AppText(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ProfileSpaceHeroHeader(
    user: UserState,
    editableAccount: ProfileEditableAccountState,
    onAvatarClick: () -> Unit,
    avatarSourceRect: androidx.compose.runtime.MutableState<Rect?>,
    heroChrome: ProfileHeroChrome,
    layoutTokens: ProfileLayoutTokens,
    showWallpaperAction: Boolean,
    showEditProfileButton: Boolean = false,
    onEditClick: () -> Unit,
    onWallpaperActionClick: () -> Unit,
    onFollowingClick: () -> Unit,
    onFansClick: () -> Unit,
    onDynamicsClick: () -> Unit,
    showIdentity: Boolean = true,
    topClipProvider: () -> Float = { 0f },
    identityReserve: Dp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 215.dp,
) {
    val configuration = LocalConfiguration.current
    val windowSizeClass = LocalWindowSizeClass.current
    val colorScheme = MaterialTheme.colorScheme
    // 头像区保留头图，统计区过渡到正文使用的全局壁纸。
    val statisticsBackground = profileContentBackgroundColor(colorScheme.surface)
    val statisticsChrome = if (!showIdentity) resolveProfileHeroChrome(
        hasWallpaper = false,
        isDarkTheme = colorScheme.surface.luminance() < 0.5f,
        onSurfaceColor = colorScheme.onSurface,
        onSurfaceVariantColor = colorScheme.onSurfaceVariant,
    ) else heroChrome
    val heroHeight = resolveProfileHeroHeightDp(
        screenHeightDp = configuration.screenHeightDp,
        widthSizeClass = windowSizeClass.widthSizeClass
    ).dp
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = heroHeight)
            .drawWithContent {
                // Clip only hero metadata; the feed remains available to the backdrop blur.
                clipRect(top = topClipProvider().coerceIn(0f, size.height)) {
                    if (!showIdentity) {
                        val top = identityReserve.toPx().coerceIn(0f, size.height)
                        // 头图底缘与正文底色之间做 96dp 柔和羽化过渡，既消除生硬硬切线，也为昵称与 UID 提供可读护底。
                        val fadeHeight = 96.dp.toPx().coerceAtMost(top)
                        if (fadeHeight > 0f) {
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0f to Color.Transparent,
                                        0.52f to statisticsBackground.copy(alpha = 0.58f),
                                        1f to statisticsBackground,
                                    ),
                                    startY = top - fadeHeight,
                                    endY = top,
                                ),
                                topLeft = androidx.compose.ui.geometry.Offset(0f, top - fadeHeight),
                                size = androidx.compose.ui.geometry.Size(size.width, fadeHeight),
                            )
                        }
                        drawRect(
                            color = statisticsBackground,
                            topLeft = androidx.compose.ui.geometry.Offset(0f, top),
                            size = androidx.compose.ui.geometry.Size(size.width, size.height - top),
                        )
                    }
                    this@drawWithContent.drawContent()
                }
            }
    ) {
        ProfileSpaceHeader(
            user = user,
            editableAccount = editableAccount,
            onAvatarClick = onAvatarClick,
            avatarSourceRect = avatarSourceRect,
            compact = false,
            showIdentity = showIdentity,
            heroChrome = statisticsChrome,
            showWallpaperAction = showWallpaperAction,
            showEditProfileButton = showEditProfileButton,
            onEditClick = onEditClick,
            onWallpaperActionClick = onWallpaperActionClick,
            onFollowingClick = onFollowingClick,
            onFansClick = onFansClick,
            onDynamicsClick = onDynamicsClick,
            modifier = Modifier
                .align(if (showIdentity) Alignment.BottomStart else Alignment.TopStart)
                .padding(
                    top = if (showIdentity) 72.dp else identityReserve,
                    bottom = layoutTokens.heroBottomInsetDp.dp
                )
        )
    }
}

@Composable
private fun ProfileContentSheet(
    contentChrome: ProfileContentChrome,
    layoutTokens: ProfileLayoutTokens,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(profileContentBackgroundColor(contentChrome.surfaceColor))
            .padding(
                top = layoutTokens.contentSheetTopPaddingDp.dp,
                bottom = layoutTokens.contentSheetBottomPaddingDp.dp
            ),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        content = content
    )
}

@Composable
private fun profileContentBackgroundColor(surface: Color): Color =
    if (LocalGlobalWallpaperBackdropVisible.current) {
        resolveGlobalWallpaperProtectiveColor(surface, lightAlpha = 0.65f, darkAlpha = 0.72f)
    } else surface

@Composable
private fun ProfileSpaceHeader(
    user: UserState,
    editableAccount: ProfileEditableAccountState,
    onAvatarClick: () -> Unit,
    avatarSourceRect: androidx.compose.runtime.MutableState<Rect?>,
    compact: Boolean,
    heroChrome: ProfileHeroChrome,
    surfaceChrome: ProfileHeroChrome = heroChrome,
    showWallpaperAction: Boolean,
    showEditProfileButton: Boolean = false,
    onEditClick: () -> Unit,
    onWallpaperActionClick: () -> Unit,
    onFollowingClick: () -> Unit,
    onFansClick: () -> Unit,
    onDynamicsClick: () -> Unit,
    modifier: Modifier = Modifier,
    showIdentity: Boolean = true,
    identityAreaMinHeight: Dp = 0.dp,
    avatarEntranceScale: () -> Float = { 1f },
) = NavigationControlMotionGroup {
    val openLedger = LocalProfileLedgerNavigation.current
    val textColor = heroChrome.textColor
    val surfaceTextColor = surfaceChrome.textColor
    val secondaryColor = surfaceChrome.secondaryTextColor
    val identityTextShadow = remember(heroChrome.textColor) {
        if (heroChrome.textColor == Color.White) {
            Shadow(
                color = Color.Black.copy(alpha = 0.56f),
                offset = Offset(0f, 2f),
                blurRadius = 10f,
            )
        } else {
            null
        }
    }
    val meta = remember(editableAccount.sign, editableAccount.ipLocation, editableAccount.sex) {
        resolveProfileSpaceIdentityMeta(
            sign = editableAccount.sign,
            ipLocation = editableAccount.ipLocation,
            sex = editableAccount.sex
        )
    }
    val metaChipContainer = surfaceChrome.metaChipContainerColor
    val metaChipBorder = surfaceChrome.metaChipBorderColor
    var identityExpanded by remember(user.mid, editableAccount.sign, editableAccount.ipLocation, editableAccount.sex) {
        mutableStateOf(false)
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (showIdentity) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (identityAreaMinHeight > 0.dp) Modifier.heightIn(min = identityAreaMinHeight)
                        else Modifier
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PageAwareAsyncImage(
                        model = user.face,
                        contentDescription = stringResource(R.string.profile_avatar_preview_desc, user.name),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(PROFILE_EXPANDED_AVATAR_SIZE_DP.dp)
                            .graphicsLayer {
                                val scale = avatarEntranceScale()
                                scaleX = scale
                                scaleY = scale
                            }
                            .imagePreviewSourceBounds(avatarSourceRect)
                            .alpha(if (isImagePreviewSourceHidden { avatarSourceRect.value }) 0f else 1f)
                            .clip(CircleShape)
                            .border(2.dp, heroChrome.avatarBorderColor, CircleShape)
                            .clickable(onClick = onAvatarClick),
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppText(
                            text = user.name,
                            color = textColor,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = (if (compact) 22 else 24).sp,
                                shadow = identityTextShadow,
                            ),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        UserLevelBadge(level = user.level, isSeniorMember = user.isSeniorMember)
                        if (user.isVip) com.android.purebilibili.core.ui.components.UserVipBadge(label = user.vipLabel, compact = true)
                    }
                    AppText(
                        text = "UID ${user.mid}",
                        color = heroChrome.secondaryTextColor,
                        style = MaterialTheme.typography.bodySmall.copy(shadow = identityTextShadow),
                    )
                }
            }
        }
        val levelProgress = remember(
            user.currentLevelMinExp,
            user.currentLevelExp,
            user.nextLevelExp,
        ) {
            resolveProfileLevelProgress(
                currentMinExp = user.currentLevelMinExp,
                currentExp = user.currentLevelExp,
                nextExp = user.nextLevelExp,
            )
        }
        val overviewCardShape = AppShapes.container(ContainerLevel.Card)
        AppSurface(
            shape = overviewCardShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f),
            border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ProfileSpaceStat(
                        label = stringResource(R.string.profile_stat_dynamic),
                        value = user.dynamic,
                        color = surfaceTextColor,
                        onClick = onDynamicsClick,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .width(0.6.dp)
                            .height(20.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                    )
                    val statShape = AppShapes.container(ContainerLevel.Card)
                    val following = rememberSystemWindowNavigationControl(BiliPaiNavKey.Following(user.mid), statShape, onFollowingClick)
                    val fans = rememberSystemWindowNavigationControl(BiliPaiNavKey.Following(user.mid, fans = true), statShape, onFansClick)
                    ProfileSpaceStat(
                        label = stringResource(R.string.profile_stat_following),
                        value = user.following,
                        color = surfaceTextColor,
                        onClick = following.onClick,
                        modifier = Modifier.weight(1f).then(following.modifier),
                    )
                    Box(
                        modifier = Modifier
                            .width(0.6.dp)
                            .height(20.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                    )
                    ProfileSpaceStat(
                        label = stringResource(R.string.profile_stat_followers),
                        value = user.follower,
                        color = surfaceTextColor,
                        onClick = fans.onClick,
                        modifier = Modifier.weight(1f).then(fans.modifier),
                    )
                    val identityMotionEnabled = com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current &&
                        !com.android.purebilibili.core.ui.LocalSystemReduceMotion.current
                    val identityArrowRotation = androidx.compose.animation.core.animateFloatAsState(
                        targetValue = if (identityExpanded) 180f else 0f,
                        animationSpec = if (identityMotionEnabled) androidx.compose.animation.core.spring(
                            dampingRatio = 1f, stiffness = 700f,
                        ) else androidx.compose.animation.core.snap(),
                        label = "profileIdentityArrow",
                    )
                    AppIconButton(
                        onClick = { identityExpanded = !identityExpanded },
                        modifier = Modifier.size(36.dp),
                    ) {
                        AppIcon(
                            imageVector = rememberAppChevronDownIcon(),
                            contentDescription = stringResource(
                                if (identityExpanded) R.string.profile_collapse_identity
                                else R.string.profile_expand_identity
                            ),
                            tint = secondaryColor,
                            modifier = Modifier
                                .size(18.dp)
                                .graphicsLayer { rotationZ = identityArrowRotation.value },
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.6.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.24f)),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val coinsControl = rememberSystemWindowNavigationControl(
                                target = if (openLedger != null) BiliPaiNavKey.AccountLedger(AccountLedgerKind.COINS) else null,
                                shape = AppShapes.container(ContainerLevel.Pill),
                                onClick = { openLedger?.invoke(AccountLedgerKind.COINS) },
                            )
                            val expControl = rememberSystemWindowNavigationControl(
                                target = if (openLedger != null) BiliPaiNavKey.AccountLedger(AccountLedgerKind.EXPERIENCE) else null,
                                shape = AppShapes.container(ContainerLevel.Pill),
                                onClick = { openLedger?.invoke(AccountLedgerKind.EXPERIENCE) },
                            )
                            AppText(
                                text = stringResource(
                                    R.string.profile_coin_count,
                                    com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(
                                        androidx.compose.ui.platform.LocalContext.current,
                                        user.coin.toLong(),
                                    ),
                                ),
                                modifier = if (openLedger != null) coinsControl.modifier.clickable(onClick = coinsControl.onClick) else Modifier,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = surfaceTextColor.copy(alpha = 0.86f),
                            )
                            AppText(
                                text = stringResource(
                                    R.string.profile_exp_progress,
                                    levelProgress.currentExp,
                                    levelProgress.nextExp,
                                ),
                                modifier = if (openLedger != null) expControl.modifier.clickable(onClick = expControl.onClick) else Modifier,
                                style = MaterialTheme.typography.labelSmall,
                                color = secondaryColor,
                            )
                        }
                        AppLinearProgressIndicator(
                            progress = { levelProgress.progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(CircleShape),
                            color = AppContentColors.accent(),
                            trackColor = secondaryColor.copy(alpha = 0.18f),
                        )
                    }

                    if (showEditProfileButton) {
                        AppSurface(
                            onClick = onEditClick,
                            shape = AppShapes.container(ContainerLevel.Chip),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                        ) {
                            AppText(
                                text = stringResource(R.string.profile_edit_profile),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                    }
                    if (showWallpaperAction) {
                        ProfileWallpaperMenuButton(
                            contentColor = surfaceChrome.actionButtonContentColor,
                            borderColor = surfaceChrome.actionButtonContentColor.copy(alpha = surfaceChrome.actionButtonBorderAlpha),
                            onClick = onWallpaperActionClick,
                        )
                    }
                }
            }
        }
        ProfileIdentityDrawer(
            meta = meta,
            expanded = identityExpanded,
            contentColor = surfaceTextColor,
            secondaryColor = secondaryColor,
            containerColor = metaChipContainer,
            borderColor = metaChipBorder,
            onEditClick = onEditClick,
        )
    }
}

@Composable
private fun ProfileIdentityDrawer(
    meta: ProfileSpaceIdentityMeta,
    expanded: Boolean,
    contentColor: Color,
    secondaryColor: Color,
    containerColor: Color,
    borderColor: Color,
    onEditClick: (() -> Unit)? = null
) {
    val shape = AppShapes.container(ContainerLevel.Card)
    AnimatedVisibility(
        visible = expanded,
        enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
        exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut()
    ) {
        AppSurface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .then(if (onEditClick != null) Modifier.clickable(onClick = onEditClick) else Modifier),
            shape = shape,
            color = containerColor,
            border = BorderStroke(0.6.dp, borderColor),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppText(
                    text = meta.signText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (meta.signPlaceholder) secondaryColor else contentColor.copy(alpha = 0.86f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ProfileSpaceMetaChip(
                        text = meta.ipText.orEmpty(),
                        contentColor = contentColor.copy(alpha = 0.78f),
                        containerColor = Color.Transparent,
                        borderColor = borderColor
                    )
                    meta.sexText?.let { sexText ->
                        ProfileSpaceMetaChip(
                            text = sexText,
                            contentColor = contentColor.copy(alpha = 0.78f),
                            containerColor = Color.Transparent,
                            borderColor = borderColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileSpaceMetaChip(
    text: String,
    contentColor: Color,
    containerColor: Color,
    borderColor: Color
) {
    if (text.isBlank()) return
    AppSurface(
        shape = AppShapes.container(ContainerLevel.Pill),
        color = containerColor,
        border = BorderStroke(0.6.dp, borderColor)
    ) {
        AppText(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun ProfileSpaceStat(
    label: String,
    value: Int,
    color: Color,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    val width = if (LocalConfiguration.current.screenWidthDp < 360) 60.dp else 72.dp
    Column(
        modifier = modifier
            .width(width)
            .heightIn(min = 48.dp)
            .then(
                if (onClick != null) Modifier.appGentleActionClickable(
                    shape = AppShapes.container(ContainerLevel.Card),
                    onClick = onClick,
                ) else Modifier,
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AppText(
            text = com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, value.toLong()),
            style = MaterialTheme.typography.titleMedium,
            color = color,
            fontWeight = FontWeight.Bold
        )
        AppText(text = label, style = MaterialTheme.typography.labelSmall, color = color.copy(alpha = 0.7f))
    }
}

@Composable
private fun ProfileSpaceTabs(
    selectedTab: ProfileSpaceMainTab,
    onTabSelected: (ProfileSpaceMainTab) -> Unit,
    modifier: Modifier = Modifier,
    pagerState: PagerState,
    tabs: List<ProfileSpaceTabItem> = defaultProfileSpaceTabs(),
) {
    if (tabs.isEmpty()) return
    val chromeSpec = remember { resolveProfileSpaceTabChromeSpec() }
    val selectedIndex = tabs.indexOfFirst { it.tab == selectedTab }.coerceAtLeast(0)
    AppThemeAdaptiveTabRow(
        // Glass indicator fills the measured slot; native geometry keeps its defaults.
        liquidGlassAdaptIndicatorToLabel = !com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled,
        role = com.android.purebilibili.core.ui.components.AppTabRowRole.SECONDARY,
        options = tabs.map { AppSegmentOption(it.tab, it.title) },
        selectedValue = tabs[selectedIndex].tab,
        onSelectionChange = onTabSelected,
        indicatorPositionProvider = { pagerState.tabIndicatorPosition },
        isScrollInProgressProvider = { pagerState.isScrollInProgress || pagerState.isTabSelectionInProgress },
        forceEqualWidth = true,
        scrollable = false,
        dragSelectionEnabled = tabs.size > 1,
        tapPressRefractionEnabled = true,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = chromeSpec.rowHorizontalInsetDp.dp, vertical = 6.dp),
    )
}

@Composable
private fun ProfileSpaceTabBody(
    user: UserState,
    space: ProfileSpaceUiState,
    showServicesInHome: Boolean,
    favoriteFolderShortcuts: List<ProfileFavoriteFolderShortcut>,
    layoutCustomization: ProfileLayoutCustomization = ProfileLayoutCustomization(),
    onLongPressHomeModule: ((ProfileHomeModule) -> Unit)? = null,
    onFavoriteClick: () -> Unit,
    onFavoriteFolderClick: (Long, Long, String) -> Unit,
    onBangumiClick: (Long, Long) -> Unit,
    onBangumiMoreClick: () -> Unit,
    onVideoClick: (String) -> Unit,
    onContentRetry: () -> Unit,
    onHistoryClick: () -> Unit,
    showHistoryService: Boolean,
    onDownloadClick: () -> Unit,
    onWatchLaterClick: () -> Unit,
    onInboxClick: () -> Unit,
    onAccountManageClick: () -> Unit,
    onLogout: () -> Unit,
    onDynamicDeleteClick: (DynamicDeleteAction) -> Unit,
    contentChrome: ProfileContentChrome,
    embeddedInPanel: Boolean = false
) {
    val hasSelectedContent = when (space.selectedTab) {
        ProfileSpaceMainTab.DYNAMIC -> space.dynamicItems.isNotEmpty()
        ProfileSpaceMainTab.FAVORITE -> space.favoriteFolders.isNotEmpty()
        ProfileSpaceMainTab.BANGUMI -> space.bangumiItems.isNotEmpty()
        else -> true
    }
    val contentError = space.contentErrors[space.selectedTab]
    val waitingForInitialContent = space.selectedTab in space.loadingTabs && !hasSelectedContent
    val phase = when {
        !hasSelectedContent && contentError != null -> 0
        waitingForInitialContent -> 1
        else -> 2
    }
    val motionEnabled = com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current &&
        !com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion()
    AnimatedContent(
        targetState = phase,
        transitionSpec = {
            if (!motionEnabled) {
                fadeIn(animationSpec = snap()) togetherWith fadeOut(animationSpec = snap())
            } else {
                (fadeIn(emphasizedEnterTween(180)) +
                    slideInVertically(emphasizedEnterTween(220)) { it / 16 }) togetherWith
                    fadeOut(emphasizedExitTween(120))
            }
        },
        label = "profileTabBodyPhase",
    ) { currentPhase ->
        when (currentPhase) {
            0 -> {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    AppText(contentError.orEmpty())
                    AppTextButton(onClick = onContentRetry) { AppText(stringResource(R.string.w14_retry)) }
                }
            }
            1 -> {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    AppCircularProgressIndicator()
                }
            }
            else -> when (space.selectedTab) {
                ProfileSpaceMainTab.HOME -> ProfileSpaceHome(
                    user = user,
                    space = space,
                    showServices = showServicesInHome,
                    favoriteFolderShortcuts = favoriteFolderShortcuts,
                    layoutCustomization = layoutCustomization,
                    onLongPressHomeModule = onLongPressHomeModule,
                    onFavoriteClick = onFavoriteClick,
                    onFavoriteFolderClick = onFavoriteFolderClick,
                    onBangumiClick = onBangumiClick,
                    onBangumiMoreClick = onBangumiMoreClick,
                    onVideoClick = onVideoClick,
                    onHistoryClick = onHistoryClick,
                    showHistoryService = showHistoryService,
                    onDownloadClick = onDownloadClick,
                    onWatchLaterClick = onWatchLaterClick,
                    onInboxClick = onInboxClick,
                    onAccountManageClick = onAccountManageClick,
                    onLogout = onLogout,
                    contentChrome = contentChrome,
                    embeddedInPanel = embeddedInPanel
                )
                ProfileSpaceMainTab.DYNAMIC -> ProfileDynamicList(
                    items = space.dynamicItems,
                    onVideoClick = onVideoClick,
                    onDeleteClick = onDynamicDeleteClick
                )
                ProfileSpaceMainTab.CONTRIBUTION -> ProfileVideoList(
                    videos = space.contributionVideos,
                    loadState = space.contributionLoadState,
                    onVideoClick = onVideoClick,
                    onRetry = onContentRetry
                )
                ProfileSpaceMainTab.FAVORITE -> ProfileFavoriteFolderList(user.mid, space.favoriteFolders, onFavoriteFolderClick)
                ProfileSpaceMainTab.BANGUMI -> ProfileBangumiList(
                    items = space.bangumiItems,
                    onBangumiClick = onBangumiClick,
                    contentChrome = contentChrome,
                )
            }
        }
    }
}

@Composable
private fun ProfileSpaceHome(
    user: UserState,
    space: ProfileSpaceUiState,
    showServices: Boolean,
    favoriteFolderShortcuts: List<ProfileFavoriteFolderShortcut>,
    layoutCustomization: ProfileLayoutCustomization = ProfileLayoutCustomization(),
    onLongPressHomeModule: ((ProfileHomeModule) -> Unit)? = null,
    onFavoriteClick: () -> Unit,
    onFavoriteFolderClick: (Long, Long, String) -> Unit,
    onBangumiClick: (Long, Long) -> Unit,
    onBangumiMoreClick: () -> Unit,
    onVideoClick: (String) -> Unit,
    onHistoryClick: () -> Unit,
    showHistoryService: Boolean,
    onDownloadClick: () -> Unit,
    onWatchLaterClick: () -> Unit,
    onInboxClick: () -> Unit,
    onAccountManageClick: () -> Unit,
    onLogout: () -> Unit,
    contentChrome: ProfileContentChrome,
    embeddedInPanel: Boolean = false
) {
    val layoutTokens = remember { resolveProfileLayoutTokens() }
    Column(
        modifier = Modifier.padding(
            top = if (embeddedInPanel) 6.dp else 10.dp,
            bottom = if (embeddedInPanel) 0.dp else 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(layoutTokens.sectionSpacingDp.dp)
    ) {
        val availableSections = resolveProfileSpaceHomeSections(
            favoriteFolders = space.favoriteFolders,
            bangumiItems = space.bangumiItems,
            coinVideos = space.coinVideos,
            likeVideos = space.likeVideos,
            contributionVideos = space.contributionVideos,
            includeDashboardOwnedSections = false,
        )
        applyProfileHomeSectionCustomization(availableSections, layoutCustomization).forEach { section ->
            when (section) {
                ProfileSpaceHomeSection.FAVORITES -> ProfileFavoriteFolderStrip(
                    ownerMid = user.mid,
                    folders = space.favoriteFolders,
                    count = space.favoriteFolderCount,
                    onMoreClick = onFavoriteClick,
                    onFolderClick = onFavoriteFolderClick,
                    contentChrome = contentChrome
                )
                ProfileSpaceHomeSection.BANGUMI -> ProfileBangumiStrip(
                    items = space.bangumiItems,
                    count = space.bangumiCount,
                    onMoreClick = onBangumiMoreClick,
                    onBangumiClick = onBangumiClick,
                    contentChrome = contentChrome,
                    onLongClick = onLongPressHomeModule?.let { cb ->
                        { cb(ProfileHomeModule.BANGUMI) }
                    },
                )
                ProfileSpaceHomeSection.COIN_VIDEOS -> ProfileAggregateVideoStrip(
                    title = stringResource(R.string.profile_recent_coined_videos),
                    count = space.coinVideoCount,
                    videos = space.coinVideos,
                    onVideoClick = onVideoClick,
                    contentChrome = contentChrome,
                    onLongClick = onLongPressHomeModule?.let { cb ->
                        { cb(ProfileHomeModule.COIN_VIDEOS) }
                    },
                )
                ProfileSpaceHomeSection.LIKE_VIDEOS -> ProfileAggregateVideoStrip(
                    title = stringResource(R.string.profile_recent_liked_videos),
                    count = space.likeVideoCount,
                    videos = space.likeVideos,
                    onVideoClick = onVideoClick,
                    contentChrome = contentChrome,
                    onLongClick = onLongPressHomeModule?.let { cb ->
                        { cb(ProfileHomeModule.LIKE_VIDEOS) }
                    },
                )
                ProfileSpaceHomeSection.CONTRIBUTIONS -> ProfileVideoStrip(
                    title = stringResource(R.string.profile_contribution_preview),
                    count = space.contributionVideoCount,
                    videos = space.contributionVideos,
                    onVideoClick = onVideoClick,
                    contentChrome = contentChrome,
                    onLongClick = onLongPressHomeModule?.let { cb ->
                        { cb(ProfileHomeModule.CONTRIBUTIONS) }
                    },
                )
                ProfileSpaceHomeSection.SERVICES -> if (showServices) {
                    ProfileSpaceServices(
                        favoriteFolderShortcuts = favoriteFolderShortcuts,
                        onHistoryClick = onHistoryClick,
                        showHistoryService = showHistoryService,
                        onFavoriteClick = onFavoriteClick,
                        onFavoriteFolderClick = onFavoriteFolderClick,
                        onDownloadClick = onDownloadClick,
                        onWatchLaterClick = onWatchLaterClick,
                        onInboxClick = onInboxClick,
                        onAccountManageClick = onAccountManageClick,
                        onLogout = onLogout,
                        contentChrome = contentChrome,
                        embeddedInPanel = embeddedInPanel,
                        onHeaderLongClick = onLongPressHomeModule?.let { cb ->
                            { cb(ProfileHomeModule.SERVICES) }
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProfileSpaceServices(
    favoriteFolderShortcuts: List<ProfileFavoriteFolderShortcut>,
    onHistoryClick: () -> Unit,
    showHistoryService: Boolean,
    onFavoriteClick: () -> Unit,
    onFavoriteFolderClick: (Long, Long, String) -> Unit,
    onDownloadClick: () -> Unit,
    onWatchLaterClick: () -> Unit,
    onInboxClick: () -> Unit,
    onAccountManageClick: () -> Unit,
    onLogout: () -> Unit,
    contentChrome: ProfileContentChrome,
    embeddedInPanel: Boolean = false,
    onHeaderLongClick: (() -> Unit)? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AppText(
            text = stringResource(R.string.profile_my_services),
            style = MaterialTheme.typography.titleMedium,
            color = contentChrome.onSurfaceColor,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = {},
                    onLongClick = onHeaderLongClick,
                )
                .padding(horizontal = 16.dp)
        )
        ServicesSection(
            onHistoryClick = onHistoryClick,
            showHistoryService = showHistoryService,
            onFavoriteClick = onFavoriteClick,
            favoriteFolderShortcuts = favoriteFolderShortcuts,
            onFavoriteFolderClick = onFavoriteFolderClick,
            showFavoriteService = false,
            onDownloadClick = onDownloadClick,
            onWatchLaterClick = onWatchLaterClick,
            onInboxClick = onInboxClick,
            onAccountManageClick = onAccountManageClick,
            onLogout = onLogout,
            containerColor = contentChrome.surfaceColor,
            contentColor = contentChrome.onSurfaceColor,
            borderColor = null,
            embeddedInPanel = embeddedInPanel,
            isLogin = true
        )
    }
}

@Composable
private fun ProfileFavoriteFolderStrip(
    ownerMid: Long,
    folders: List<FavFolder>,
    count: Int,
    onMoreClick: () -> Unit,
    onFolderClick: (Long, Long, String) -> Unit,
    contentChrome: ProfileContentChrome
) {
    val moreControl = rememberSystemWindowNavigationControl(BiliPaiNavKey.Favorite, ButtonDefaults.textShape, onMoreClick)
    ProfileSpaceSection(
        title = stringResource(R.string.bottom_nav_favorite),
        count = count,
        onMoreClick = moreControl.onClick,
        moreModifier = moreControl.modifier,
        textColor = contentChrome.onSurfaceColor
    ) {
        folders.take(6).forEach { folder ->
            ProfileSpacePosterCard(
                title = folder.title,
                subtitle = stringResource(R.string.profile_folder_item_count, folder.media_count),
                imageUrl = folder.cover,
                contentChrome = contentChrome,
                transitionTarget = BiliPaiNavKey.SeasonSeriesDetail("favorite", folder.id, ownerMid, folder.title),
                onClick = { onFolderClick(folder.id, ownerMid, folder.title) }
            )
        }
    }
}

@Composable
private fun ProfileBangumiStrip(
    items: List<FollowBangumiItem>,
    count: Int,
    onMoreClick: () -> Unit,
    onBangumiClick: (Long, Long) -> Unit,
    contentChrome: ProfileContentChrome,
    onLongClick: (() -> Unit)? = null,
) {
    val moreControl = rememberSystemWindowNavigationControl(
        target = BiliPaiNavKey.Bangumi(initialType = 1),
        shape = ButtonDefaults.textShape,
        onClick = onMoreClick,
    )
    ProfileSpaceSection(
        title = stringResource(R.string.home_category_anime),
        count = count,
        onMoreClick = moreControl.onClick,
        textColor = contentChrome.onSurfaceColor,
        moreModifier = moreControl.modifier,
        onHeaderLongClick = onLongClick,
    ) {
        items.take(8).forEach { item ->
            key(item.seasonId, item.firstEp) {
                ProfileBangumiPosterCard(item, contentChrome, onBangumiClick)
            }
        }
    }
}

@Composable
private fun ProfileBangumiPosterCard(
    item: FollowBangumiItem,
    contentChrome: ProfileContentChrome,
    onBangumiClick: (Long, Long) -> Unit,
) {
    ProfileSpacePosterCard(
        title = item.title,
        subtitle = item.progress.ifBlank { item.newEp?.indexShow.orEmpty() },
        imageUrl = item.cover,
        contentChrome = contentChrome,
        onClick = { onBangumiClick(item.seasonId, item.firstEp) },
        transitionTarget = if (item.seasonId > 0L || item.firstEp > 0L) {
            BiliPaiNavKey.BangumiPlayer(seasonId = item.seasonId, epId = item.firstEp)
        } else null,
    )
}

@Composable
private fun ProfileAggregateVideoStrip(
    title: String,
    count: Int,
    videos: List<SpaceAggregateArchiveItem>,
    onVideoClick: (String) -> Unit,
    contentChrome: ProfileContentChrome,
    onLongClick: (() -> Unit)? = null,
) {
    ProfileSpaceSection(
        title = title,
        count = count,
        onMoreClick = {},
        textColor = contentChrome.onSurfaceColor,
        onHeaderLongClick = onLongClick,
    ) {
        videos.take(8).forEach { video ->
            ProfileSpacePosterCard(
                title = video.title,
                subtitle = video.length,
                imageUrl = video.cover,
                contentChrome = contentChrome,
                onClick = {
                    resolveSpaceAggregateVideoId(video)?.let(onVideoClick)
                }
            )
        }
    }
}

@Composable
private fun ProfileVideoStrip(
    title: String,
    count: Int,
    videos: List<SpaceVideoItem>,
    onVideoClick: (String) -> Unit,
    contentChrome: ProfileContentChrome,
    onLongClick: (() -> Unit)? = null,
) {
    ProfileSpaceSection(
        title = title,
        count = count,
        onMoreClick = {},
        textColor = contentChrome.onSurfaceColor,
        onHeaderLongClick = onLongClick,
    ) {
        videos.take(8).forEach { video ->
            ProfileSpacePosterCard(
                title = video.title,
                subtitle = video.length,
                imageUrl = video.pic,
                contentChrome = contentChrome,
                onClick = { video.bvid.takeIf { it.isNotBlank() }?.let(onVideoClick) }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProfileSpaceSection(
    title: String,
    count: Int,
    onMoreClick: () -> Unit,
    textColor: Color = AppContentColors.primaryText(),
    moreModifier: Modifier = Modifier,
    onHeaderLongClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit
) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = {},
                    onLongClick = onHeaderLongClick,
                )
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppText(
                text = if (count > 0) "$title  ${com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, count.toLong())}" else title,
                style = MaterialTheme.typography.titleMedium,
                color = textColor,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            AppTextButton(
                onClick = onMoreClick,
                modifier = moreModifier,
                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 6.dp),
            ) {
                AppText(
                    text = stringResource(R.string.profile_view_more),
                    fontWeight = FontWeight.Medium
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

@Composable
private fun ProfileSpacePosterCard(
    title: String,
    subtitle: String,
    imageUrl: String,
    contentChrome: ProfileContentChrome,
    onClick: () -> Unit,
    transitionTarget: BiliPaiNavKey? = null,
) {
    val cardTokens = remember { resolveProfileCardTokens() }
    val cardShape = AppShapes.borderedContainer(ContainerLevel.Card)
    val cardWidth = cardTokens.widthDp.dp
    val coverHeight = resolveProfileCardCoverHeightDp(cardTokens).dp
    val cardHeight = resolveProfileCardHeightDp(cardTokens).dp
    val folderControl = if (transitionTarget is BiliPaiNavKey.SeasonSeriesDetail) {
        rememberSystemWindowNavigationControl(transitionTarget, cardShape, onClick)
    } else null
    val transition = if (transitionTarget != null && folderControl == null) {
        val density = LocalDensity.current
        val direction = LocalLayoutDirection.current
        val cornerRadius = with(density) {
            AppShapes.transitionCornerRadiusPx(
                shape = cardShape,
                size = Size(cardWidth.toPx(), cardHeight.toPx()),
                layoutDirection = direction,
                density = density,
            ).toDp()
        }
        rememberNativeCardContainerTransition(
            target = transitionTarget,
            onClick = onClick,
            cornerRadius = cornerRadius,
        )
    } else null
    AppSurface(
        modifier = Modifier
            .width(cardWidth)
            .height(cardHeight)
            .then(folderControl?.modifier ?: transition?.modifier ?: Modifier)
            .clip(cardShape)
            .clickable(onClick = folderControl?.onClick ?: transition?.onClick ?: onClick),
        shape = cardShape,
        color = contentChrome.cardMetadataColor,
        border = BorderStroke(0.5.dp, contentChrome.cardBorderColor),
        shadowElevation = contentChrome.cardShadowElevationDp.dp,
        tonalElevation = 0.dp
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(coverHeight)
                    .background(contentChrome.cardContainerColor)
            ) {
                if (imageUrl.isNotBlank()) {
                    PageAwareAsyncImage(
                        model = imageUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                } else {
                    AppIcon(
                        rememberAppFolderIcon(),
                        contentDescription = null,
                        tint = contentChrome.onSurfaceVariantColor.copy(alpha = 0.42f),
                        modifier = Modifier
                            .size(42.dp)
                            .align(Alignment.Center)
                    )
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(cardTokens.metadataHeightDp.dp)
                    .background(contentChrome.cardMetadataColor)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                AppText(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentChrome.onSurfaceColor,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                AppText(
                    text = subtitle.ifBlank { stringResource(R.string.profile_visibility_public) },
                    style = MaterialTheme.typography.labelSmall,
                    color = contentChrome.onSurfaceVariantColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileFavoriteFolderList(ownerMid: Long, folders: List<FavFolder>, onFolderClick: (Long, Long, String) -> Unit) {
    if (folders.isEmpty()) {
        ProfileSpaceEmpty(stringResource(R.string.profile_empty_public_favorites))
        return
    }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        val columns = resolveProfileFavoriteGridColumns(maxWidth.value)
        if (columns <= 1) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                folders.forEach { folder ->
                    ProfileSpaceListRow(
                        target = BiliPaiNavKey.SeasonSeriesDetail("favorite", folder.id, ownerMid, folder.title),
                        title = folder.title,
                        subtitle = stringResource(R.string.profile_folder_item_count, folder.media_count),
                        imageUrl = folder.cover,
                        onClick = { onFolderClick(folder.id, ownerMid, folder.title) }
                    )
                }
            }
        } else {
            val cellWidth = (maxWidth - 10.dp * (columns - 1)) / columns
            FlowRow(
                maxItemsInEachRow = columns,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                folders.forEach { folder ->
                    Box(modifier = Modifier.width(cellWidth)) {
                        ProfileSpaceListRow(
                            target = BiliPaiNavKey.SeasonSeriesDetail("favorite", folder.id, ownerMid, folder.title),
                            title = folder.title,
                            subtitle = stringResource(R.string.profile_folder_item_count, folder.media_count),
                            imageUrl = folder.cover,
                            onClick = { onFolderClick(folder.id, ownerMid, folder.title) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileBangumiList(
    items: List<FollowBangumiItem>,
    onBangumiClick: (Long, Long) -> Unit,
    contentChrome: ProfileContentChrome,
) {
    if (items.isEmpty()) {
        ProfileSpaceEmpty(stringResource(R.string.profile_empty_bangumi))
        return
    }
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items.forEach { item ->
            key(item.seasonId, item.firstEp) {
                ProfileBangumiPosterCard(item, contentChrome, onBangumiClick)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileVideoList(
    videos: List<SpaceVideoItem>,
    loadState: ProfileContributionLoadState,
    onVideoClick: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    when (resolveProfileContributionContentState(loadState, videos.isNotEmpty())) {
        ProfileContributionContentState.LOADING -> {
            Box(modifier = modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                AdaptiveLoadingIndicator()
            }
            return
        }
        ProfileContributionContentState.EMPTY -> {
            ProfileSpaceEmpty(stringResource(R.string.profile_empty_contributions))
            return
        }
        ProfileContributionContentState.ERROR -> {
            Column(
                modifier = modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AppText(stringResource(R.string.profile_contributions_load_failed), color = AppContentColors.secondaryText())
                AppOutlinedButton(onClick = onRetry) { AppText(stringResource(R.string.common_retry)) }
            }
            return
        }
        ProfileContributionContentState.CONTENT -> Unit
    }
    val listLayout = rememberVideoListLayoutControl(defaultSingleColumn = true)
    BoxWithConstraints(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        val columns = resolveVideoListColumns(
            listLayout.singleColumn, maxWidth.value,
        )
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                VideoListLayoutToggle(
                    singleColumn = listLayout.singleColumn,
                    onClick = listLayout.toggle,
                )
            }
            BoxWithConstraints(
                modifier = if (columns == 1) {
                    Modifier.responsiveContentWidth(com.android.purebilibili.core.util.resolveSingleColumnFeedMaxWidth())
                } else Modifier.fillMaxWidth(),
            ) {
                val cardWidth = (maxWidth - 10.dp * (columns - 1)) / columns
                LookaheadScope {
                FlowRow(
                    maxItemsInEachRow = columns,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    videos.forEach { video ->
                        key(video.bvid, video.aid) {
                            val sponsorStatusLabel = rememberSponsorFeedBadgeLabel(video.bvid)
                            Box(modifier = Modifier.videoListBoundsAnimation(
                                scope = this@LookaheadScope,
                                targetModifier = Modifier.width(cardWidth),
                            )) {
                                if (columns == 1) {
                                    PersonalMediaCardFrame(
                                        horizontalCoverMaxWidthDp = com.android.purebilibili.feature.home.components.cards.WIDE_LIST_COVER_MAX_WIDTH_DP,
                                        headlineContent = {
                                            AppText(
                                                video.title,
                                                style = com.android.purebilibili.feature.home.components.cards.horizontalVideoCardTypography().title,
                                                maxLines = com.android.purebilibili.core.ui.videoCardTitleMaxLines(),
                                                overflow = com.android.purebilibili.core.ui.videoCardTitleOverflow(),
                                            )
                                        },
                                        supportingContent = {
                                            com.android.purebilibili.feature.home.components.cards.HorizontalVideoStatRow(
                                                playText = com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, video.play.toLong()),
                                                danmakuText = "",
                                            )
                                        },
                                        coverContent = {
                                            PageAwareAsyncImage(
                                                model = video.pic,
                                                contentDescription = video.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        },
                                        coverOverlayContent = {
                                            com.android.purebilibili.core.ui.components.VideoStatusBadges(
                                                labels = video.statusLabels + listOfNotNull(sponsorStatusLabel),
                                                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
                                            )
                                            com.android.purebilibili.feature.home.components.cards.VideoCardCoverDurationText(
                                                text = video.length,
                                                modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
                                            )
                                        },
                                        onClick = { video.bvid.takeIf { it.isNotBlank() }?.let(onVideoClick) },
                                    )
                                } else {
                                    PersonalMediaCardFrame(
                                        stacked = true,
                                        headlineContent = {
                                            AppText(video.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        },
                                        supportingContent = {
                                            AppText(
                                                stringResource(
                                                    R.string.profile_video_views_duration,
                                                    com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, video.play.toLong()),
                                                    video.length,
                                                ),
                                                style = MaterialTheme.typography.bodySmall,
                                            )
                                        },
                                        coverContent = {
                                            PageAwareAsyncImage(model = video.pic, contentDescription = null,
                                                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                        },
                                        onClick = { video.bvid.takeIf { it.isNotBlank() }?.let(onVideoClick) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun ProfileDynamicList(
    items: List<SpaceDynamicItem>,
    onVideoClick: (String) -> Unit,
    onDeleteClick: (DynamicDeleteAction) -> Unit
) {
    if (items.isEmpty()) {
        ProfileSpaceEmpty(stringResource(R.string.profile_empty_dynamics))
        return
    }
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = PROFILE_TABLET_DYNAMIC_MAX_WIDTH_DP.dp)
                .fillMaxWidth()
                .padding(vertical = 4.dp),
        ) {
            items.forEachIndexed { index, item ->
                ProfileDynamicCard(
                    item = item,
                    onVideoClick = onVideoClick,
                    onDeleteClick = onDeleteClick
                )
                if (index != items.lastIndex) {
                    AppHorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f),
                        thickness = 0.7.dp
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileDynamicCard(
    item: SpaceDynamicItem,
    onVideoClick: (String) -> Unit,
    onDeleteClick: (DynamicDeleteAction) -> Unit
) {
    val author = item.modules.module_author
    val authorName = resolveProfileDynamicAuthorName(item)
    val publishText = resolveProfileDynamicPublishText(item)
    val bodyText = resolveProfileDynamicText(item)
    val orig = item.orig
    val moreIcon = rememberAppMoreIcon()
    val deleteIcon = rememberAppDeleteIcon()
    val linkIcon = rememberAppLinkIcon()
    val context = LocalContext.current
    val deleteAction = remember(item) { resolveProfileDynamicDeleteAction(item) }
    var showMoreMenu by remember(item.id_str) { mutableStateOf(false) }
    var pendingDeleteAction by remember(item.id_str) { mutableStateOf<DynamicDeleteAction?>(null) }

    pendingDeleteAction?.let { action ->
        AppAlertDialog(
            onDismissRequest = { pendingDeleteAction = null },
            icon = { AppIcon(deleteIcon, contentDescription = null) },
            title = { AppText(action.title) },
            text = { AppText(action.content) },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        pendingDeleteAction = null
                        onDeleteClick(action)
                    }
                , tone = AppDialogActionTone.DESTRUCTIVE) {
                    AppText(action.confirmText)
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { pendingDeleteAction = null }) {
                    AppText(action.cancelText)
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            PageAwareAsyncImage(
                model = author?.face.orEmpty(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                AppText(
                    text = authorName,
                    style = MaterialTheme.typography.titleSmall,
                    color = AppContentColors.accent(),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (publishText.isNotBlank()) {
                    AppText(
                        text = publishText,
                        style = MaterialTheme.typography.labelMedium,
                        color = AppContentColors.secondaryText()
                    )
                }
            }
            com.android.purebilibili.core.ui.components.AppGlassMenuAnchor(onOpen = { showMoreMenu = true }) {
                AppIconButton(onClick = { showMoreMenu = true }, modifier = Modifier.size(40.dp)) {
                    AppIcon(
                        imageVector = moreIcon,
                        contentDescription = stringResource(R.string.common_more),
                        tint = AppContentColors.secondaryText(),
                        modifier = Modifier.size(22.dp)
                    )
                }
                AppDropdownMenu(
                    expanded = showMoreMenu,
                    onDismissRequest = { showMoreMenu = false },
                    modifier = if (com.android.purebilibili.core.ui.components.appGlassMenuAvailable()) Modifier
                else Modifier.background(MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    AppDropdownMenuItem(
                        text = { AppText(stringResource(R.string.profile_copy_link)) },
                        leadingIcon = {
                            AppIcon(
                                linkIcon,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        onClick = {
                            showMoreMenu = false
                            val dynamicUrl = "https://t.bilibili.com/${item.id_str}"
                            val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                                as android.content.ClipboardManager
                            clipboard.setPrimaryClip(
                                android.content.ClipData.newPlainText(
                                    context.getString(R.string.profile_dynamic_link_label),
                                    dynamicUrl,
                                )
                            )
                            AppStatusPillBus.showOrToast(context, context.getString(R.string.profile_link_copied))
                        }
                    )
                    if (deleteAction != null) {
                        AppDropdownMenuItem(
                            text = { AppText(deleteAction.label) },
                            leadingIcon = {
                                AppIcon(
                                    deleteIcon,
                                    contentDescription = null,
                                    tint = AppContentColors.error(),
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            onClick = {
                                showMoreMenu = false
                                pendingDeleteAction = deleteAction
                            }
                        )
                    }
                }
            }
        }

        if (bodyText.isNotBlank()) {
            AppText(
                text = bodyText,
                style = MaterialTheme.typography.bodyLarge,
                color = AppContentColors.primaryText(),

                maxLines = 8,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (orig != null) {
            ProfileDynamicOriginalContent(item = orig, onVideoClick = onVideoClick)
        } else {
            ProfileDynamicMajorContent(item = item, onVideoClick = onVideoClick)
        }

        ProfileDynamicActionRow(item = item)
    }
}

@Composable
private fun ProfileDynamicOriginalContent(item: SpaceDynamicItem, onVideoClick: (String) -> Unit) {
    val authorName = resolveProfileDynamicAuthorName(item)
    val text = resolveProfileDynamicText(item)

    AppSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = AppShapes.container(ContainerLevel.Chip),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (authorName.isNotBlank()) {
                AppText(
                    text = "@$authorName",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppContentColors.accent(),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (text.isNotBlank()) {
                AppText(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppContentColors.secondaryText(),

                    maxLines = 8,
                    overflow = TextOverflow.Ellipsis
                )
            }
            ProfileDynamicMajorContent(item = item, onVideoClick = onVideoClick)
        }
    }
}

@Composable
private fun ProfileDynamicMajorContent(item: SpaceDynamicItem, onVideoClick: (String) -> Unit) {
    val dynamic = item.modules.module_dynamic
    val major = dynamic?.major
    val cover = resolveProfileDynamicCover(item)
    val imageUrls = remember(item) { resolveProfileDynamicImageUrls(item) }
    val title = major?.archive?.title
        ?.takeIf { it.isNotBlank() }
        ?: major?.opus?.title?.takeIf { it.isNotBlank() }
        ?: major?.article?.title?.takeIf { it.isNotBlank() }
    val clickableBvid = major?.archive?.bvid?.takeIf { it.isNotBlank() }
    var selectedImageIndex by remember(item.id_str, imageUrls) { mutableIntStateOf(-1) }
    val sourceRectState = com.android.purebilibili.feature.dynamic.components.rememberImagePreviewSourceRect()
    val context = LocalContext.current
    val dynamicPreviewTextVisible = LocalDynamicImagePreviewTextVisible.current
    val previewText = remember(item, title) {
        ImagePreviewTextContent(
            headline = resolveProfileDynamicAuthorName(item),
            body = resolveProfileDynamicText(item).ifBlank { title.orEmpty() }
        )
    }

    if (cover.isBlank() && title.isNullOrBlank()) return

    Column(
        modifier = Modifier.then(
            if (clickableBvid != null) Modifier.clickable { onVideoClick(clickableBvid) } else Modifier
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!title.isNullOrBlank() && title != resolveProfileDynamicText(item)) {
            AppText(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = AppContentColors.primaryText(),
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (cover.isNotBlank()) {
            val coverSourceHidden = isImagePreviewSourceHidden(sourceKey = cover) { sourceRectState.value }
            val coverRequest = remember(context, cover) {
                ImageRequest.Builder(context)
                    .data(cover)
                    .memoryCacheKey(resolveImagePreviewPlaceholderCacheKey(cover) ?: cover)
                    // This image participates in the Hero flight; don't add a second fade
                    // when the source node becomes visible after the return animation.
                    .crossfade(false)
                    .build()
            }
            PageAwareAsyncImage(
                model = coverRequest,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .widthIn(max = PROFILE_TABLET_DYNAMIC_MEDIA_MAX_WIDTH_DP.dp)
                    .fillMaxWidth(0.72f)
                    .aspectRatio(1f)
                    .alpha(if (coverSourceHidden) 0f else 1f)
                    .clip(AppShapes.container(ContainerLevel.Chip))
                    .imagePreviewSourceBounds(sourceRectState)
                    .then(
                        if (clickableBvid == null && imageUrls.isNotEmpty()) {
                            Modifier.clickable(interactionSource = null, indication = null) {
                                prepareImagePreviewSourceTransition(sourceRectState.value, cover)
                                selectedImageIndex = 0
                            }
                        } else {
                            Modifier
                        }
                    )
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
        }
    }

    if (selectedImageIndex >= 0 && imageUrls.isNotEmpty()) {
        ImagePreviewDialog(
            images = imageUrls,
            initialIndex = selectedImageIndex.coerceIn(imageUrls.indices),
            sourceRect = sourceRectState.value,
            sourceCornerRadiusDp = AppShapes.containerCornerDp(ContainerLevel.Chip).value,
            textContent = previewText,
            defaultTextVisible = dynamicPreviewTextVisible,
            onDismiss = { selectedImageIndex = -1 }
        )
    }
}

@Composable
private fun ProfileDynamicActionRow(item: SpaceDynamicItem) {
    val stat = item.modules.module_stat
    val shareIcon = rememberAppShareIcon()
    val commentIcon = rememberAppCommentIcon()
    val likeIcon = rememberAppLikeIcon()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProfileDynamicAction(
            icon = shareIcon,
            text = resolveProfileDynamicActionText(stringResource(R.string.profile_action_forward), stat?.forward?.count ?: 0)
        )
        ProfileDynamicAction(
            icon = commentIcon,
            text = resolveProfileDynamicActionText(stringResource(R.string.profile_action_comment), stat?.comment?.count ?: 0)
        )
        ProfileDynamicAction(
            icon = likeIcon,
            text = resolveProfileDynamicActionText(stringResource(R.string.profile_action_like), stat?.like?.count ?: 0)
        )
    }
}

@Composable
private fun ProfileDynamicAction(icon: ImageVector, text: String) {
    Row(
        modifier = Modifier
            .heightIn(min = 40.dp)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        AppIcon(
            imageVector = icon,
            contentDescription = null,
            tint = AppContentColors.secondaryText(),
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        AppText(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = AppContentColors.secondaryText(),
            maxLines = 1
        )
    }
}

@Composable
private fun ProfileSpaceListRow(
    target: BiliPaiNavKey.SeasonSeriesDetail,
    title: String,
    subtitle: String,
    imageUrl: String,
    onClick: () -> Unit,
) {
    val shape = AppShapes.container(ContainerLevel.Chip)
    val control = rememberSystemWindowNavigationControl(target, shape, onClick)
    AppSurface(
        modifier = Modifier
            .fillMaxWidth()
            .then(control.modifier)
            .clip(shape)
            .clickable(onClick = control.onClick),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(width = 112.dp, height = 64.dp)
                    .clip(AppShapes.container(ContainerLevel.Chip))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (imageUrl.isNotBlank()) {
                    PageAwareAsyncImage(
                        model = imageUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                } else {
                    AppIcon(
                        rememberAppFolderIcon(),
                        contentDescription = null,
                        tint = AppContentColors.secondaryText().copy(alpha = 0.42f)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                AppText(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = AppContentColors.primaryText(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                AppText(
                    text = subtitle.ifBlank { stringResource(R.string.profile_visibility_public) },
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ProfileSpaceEmpty(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(48.dp),
        contentAlignment = Alignment.Center
    ) {
        AppText(text = text, style = MaterialTheme.typography.bodyMedium, color = AppContentColors.secondaryText())
    }
}

@Composable
private fun ProfileEditAccountDialog(
    state: ProfileEditableAccountState,
    mid: Long,
    accountFace: String,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onEditSign: () -> Unit,
    onEditField: (ProfileAccountField) -> Unit,
    onEditSex: () -> Unit,
    onEditAvatar: () -> Unit
) {
    val context = LocalContext.current
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(stringResource(R.string.profile_edit_profile)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                AppText(stringResource(R.string.profile_account_info_section), color = AppContentColors.secondaryText(), style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(start = 12.dp, bottom = 4.dp))
                ProfileAccountEditRow(stringResource(R.string.profile_field_avatar), "", avatar = accountFace, enabled = !isSaving, onClick = onEditAvatar)
                ProfileAccountEditRow(stringResource(R.string.profile_field_nickname), state.name.ifBlank { stringResource(R.string.profile_value_not_shown) }, enabled = !isSaving) {
                    onEditField(ProfileAccountField.NAME)
                }
                ProfileAccountEditRow(stringResource(R.string.profile_field_sex), state.sex.ifBlank { stringResource(R.string.profile_value_not_shown) }, enabled = !isSaving, onClick = onEditSex)
                ProfileAccountEditRow(stringResource(R.string.profile_field_birthday), state.birthday.ifBlank { stringResource(R.string.profile_value_not_shown) }, enabled = !isSaving) {
                    onEditField(ProfileAccountField.BIRTHDAY)
                }
                ProfileAccountEditRow(stringResource(R.string.profile_field_sign), state.sign.ifBlank { stringResource(R.string.profile_value_unset) }, enabled = !isSaving, onClick = onEditSign)
                ProfileAccountEditRow("UID", mid.toString(), onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    clipboard.setPrimaryClip(android.content.ClipData.newPlainText("UID", mid.toString()))
                    AppStatusPillBus.showOrToast(context, context.getString(R.string.profile_uid_copied))
                })
                listOf(
                    stringResource(R.string.profile_avatar_pendant) to "https://www.bilibili.com/h5/mall/pendant/home",
                    stringResource(R.string.profile_bili_verification) to "https://account.bilibili.com/official/mobile/home"
                ).forEach { (label, url) ->
                    ProfileAccountEditRow(label, "", onClick = {
                        try {
                            context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(url)))
                        } catch (_: android.content.ActivityNotFoundException) {
                            AppStatusPillBus.showOrToast(context, context.getString(R.string.profile_open_link_failed))
                        }
                    })
                }
            }
        },
        confirmButton = { AppDialogAction(onClick = onDismiss) { AppText(stringResource(R.string.common_close)) } },
    )
}

@Composable
private fun ProfileAccountEditRow(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    avatar: String? = null,
    onClick: () -> Unit,
) {
    // 标题与内容参与同一行测量，长资料仅占剩余宽度；所有主题与材质共用。
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppText(
            text = title,
            color = AppContentColors.primaryText(),
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.width(12.dp))
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!avatar.isNullOrBlank()) {
                PageAwareAsyncImage(
                    model = avatar,
                    contentDescription = stringResource(R.string.profile_account_avatar_desc),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(36.dp).clip(CircleShape),
                )
                Spacer(Modifier.width(4.dp))
            } else if (value.isNotBlank()) {
                AppText(
                    text = value,
                    color = AppContentColors.secondaryText(),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(4.dp))
            }
            AppIcon(
                com.android.purebilibili.core.ui.rememberAppChevronForwardIcon(),
                contentDescription = null,
                tint = AppContentColors.secondaryText(),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun ProfileAvatarConfirmDialog(
    image: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(stringResource(R.string.profile_preview_avatar_title)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PageAwareAsyncImage(
                    model = image,
                    contentDescription = stringResource(R.string.profile_cropped_avatar_desc),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(144.dp).clip(CircleShape),
                )
                AppText(
                    stringResource(R.string.profile_avatar_submit_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
            }
        },
        confirmButton = { AppDialogAction(onClick = onConfirm) { AppText(stringResource(R.string.profile_submit_avatar)) } },
        dismissButton = { AppDialogAction(onClick = onDismiss) { AppText(stringResource(R.string.common_cancel)) } },
    )
}

@Composable
private fun ProfileAccountSignDialog(
    initialValue: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var sign by remember(initialValue) { mutableStateOf(initialValue) }
    val error = validateProfileSign(sign)
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(stringResource(R.string.profile_edit_sign_title)) },
        text = {
            AppOutlinedTextField(
                value = sign,
                onValueChange = { sign = it.take(70) },
                label = { AppText(stringResource(R.string.profile_field_sign_label)) },
                minLines = 3,
                maxLines = 4,
                isError = error != null,
                supportingText = { AppText(error ?: "${sign.length}/70") },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = { AppDialogAction(onClick = { onSave(sign) }, enabled = error == null && sign != initialValue) { AppText(stringResource(R.string.common_submit)) } },
        dismissButton = { AppDialogAction(onClick = onDismiss) { AppText(stringResource(R.string.common_cancel)) } },
    )
}

@Composable
private fun ProfileAccountFieldDialog(
    field: ProfileAccountField,
    initialValue: String,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    var value by remember(field, initialValue) { mutableStateOf(initialValue) }
    val isName = field == ProfileAccountField.NAME
    val trimmed = value.trim()
    val valid = if (isName) {
        trimmed.isNotEmpty() && trimmed.length <= 16 && trimmed != initialValue
    } else {
        val date = runCatching { java.time.LocalDate.parse(trimmed) }.getOrNull()
        date != null && !date.isAfter(java.time.LocalDate.now()) && trimmed != initialValue
    }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            AppText(
                stringResource(
                    if (isName) R.string.profile_edit_name_title else R.string.profile_edit_birthday_title
                )
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AppOutlinedTextField(
                    value = value,
                    onValueChange = { value = it.take(if (isName) 16 else 10) },
                    label = {
                        AppText(
                            stringResource(
                                if (isName) R.string.profile_field_nickname else R.string.profile_birthday_field_label
                            )
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                AppText(
                    stringResource(
                        if (isName) R.string.profile_edit_name_hint else R.string.profile_edit_birthday_hint
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = { AppDialogAction(onClick = { onSubmit(trimmed) }, enabled = valid) { AppText(stringResource(R.string.profile_confirm_edit)) } },
        dismissButton = { AppDialogAction(onClick = onDismiss) { AppText(stringResource(R.string.common_cancel)) } }
    )
}

private data class ProfileProgressiveTopChrome(
    val source: ChromeBackdropSource?,
    val enabled: Boolean,
) {
    val backdrop: top.yukonga.miuix.kmp.blur.Backdrop?
        get() = source?.takeIf { it.canDrawTopChrome }?.backdrop
}

@Composable
private fun rememberProfileProgressiveTopChrome(): ProfileProgressiveTopChrome {
    val themeConfig = com.android.purebilibili.core.ui.LocalAppThemeConfig.current
    val enabled = shouldUseBiliPaiProgressiveTopBlur(
        enabled = themeConfig.progressiveTopBlurEnabled,
        hasBackdrop = true,
    ) && !isLowBlurBudgetForced()
    val source = if (enabled || themeConfig.liquidGlassEnabled) rememberChromeBackdropSource(
        progressiveTopBlur = enabled,
    ) else null
    return remember(source, enabled) { ProfileProgressiveTopChrome(source, enabled) }
}

/** 采样头图顶部亮度；视频头图或读不到的 URI 返回 null。 */
@Composable
private fun rememberProfileBannerTopBand(
    imageModel: Any?,
    viewport: IntSize,
): WallpaperLuminanceBand? {
    val context = LocalContext.current
    val surfaceColor = MaterialTheme.colorScheme.surface
    var topBand by remember(imageModel, viewport) { mutableStateOf<WallpaperLuminanceBand?>(null) }
    LaunchedEffect(imageModel, viewport) {
        topBand = null
        if (imageModel == null || viewport.width <= 0 || viewport.height <= 0) return@LaunchedEffect
        topBand = WallpaperPaletteStore.loadWallpaperPalette(
            context = context,
            request = WallpaperPaletteRequest(
                uri = imageModel.toString(),
                viewport = viewport,
                transform = WallpaperTransform(),
                baseColor = surfaceColor,
            ),
        )?.readability?.top
    }
    return topBand
}

private fun Modifier.profileProgressiveBackdrop(chrome: ProfileProgressiveTopChrome): Modifier {
    // 录制不依赖就绪状态，消费者只在首次录制完成后读取背景。
    return then(chrome.source?.modifier ?: Modifier)
}

@Composable
fun TabletProfileContent(
    user: UserState,
    onLogout: () -> Unit,
    onAccountManageClick: () -> Unit = {},
    onHistoryClick: () -> Unit,
    showHistoryService: Boolean = true,
    onFavoriteClick: () -> Unit,
    favoriteFolderShortcuts: List<ProfileFavoriteFolderShortcut> = emptyList(),
    onFavoriteFolderClick: (Long, Long, String) -> Unit = { _, _, _ -> },
    onFollowingClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onWatchLaterClick: () -> Unit,
    onInboxClick: () -> Unit = {},
    paddingValues: PaddingValues
) {
    val accountAction = rememberProfileAccountPopupAction(onAccountManageClick)
    AppSplitLayout(
        modifier = Modifier.fillMaxSize().padding(paddingValues),
        primaryRatio = 0.4f,
        primaryContent = {
            // Left Pane: User Info & Stats & VIP
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Transparent) // [Modified] Transparent for immersive bg
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                UserInfoSection(user, centered = true)
                Spacer(modifier = Modifier.height(24.dp))
                UserStatsSection(user, onFollowingClick)
                Spacer(modifier = Modifier.height(24.dp))
                VipBannerSection(user)
                Spacer(modifier = Modifier.weight(1f))
            }
        },
        secondaryContent = {
            // Right Pane: Services
            // [Modified] Glassy Background for Readability
            // Detect theme via MaterialTheme properties
            val isDarkTheme = MaterialTheme.colorScheme.surface.luminance() < 0.5f
            val glassContainerColor = if (isDarkTheme) Color.Black.copy(alpha = 0.3f) else Color.White.copy(alpha = 0.5f)
            val serviceShape = AppShapes.container(ContainerLevel.Floating).withGlassCorners(com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled)
            val glassBorderColor = if (isDarkTheme) Color.White.copy(alpha = 0.1f) else Color.White.copy(alpha = 0.4f)
            val contentColor = if (isDarkTheme) Color.White else Color.Black

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp) // Outer padding
                    .clip(serviceShape)
                    .background(glassContainerColor)
                    .border(1.dp, glassBorderColor, serviceShape)
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    AppText(
                        text = stringResource(R.string.profile_my_services),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = contentColor,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )

                    // [Modified] Use new grid layout
                    ServicesSection(
                        onHistoryClick = onHistoryClick,
                        showHistoryService = showHistoryService,
                        onFavoriteClick = onFavoriteClick,
                        favoriteFolderShortcuts = favoriteFolderShortcuts,
                        onFavoriteFolderClick = onFavoriteFolderClick,
                        onDownloadClick = onDownloadClick,
                        onWatchLaterClick = onWatchLaterClick,
                        onInboxClick = onInboxClick,
                        onAccountManageClick = onAccountManageClick,
                        isTablet = true, // Force tablet mode
                        containerColor = Color.Transparent, // Grid items handle bg
                        contentColor = contentColor,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    Row(modifier = Modifier.fillMaxWidth()) {
                        AppOutlinedButton(
                            onClick = accountAction.onClick,
                            modifier = Modifier.weight(1f).then(accountAction.modifier)
                        ) {
                            AppText(stringResource(R.string.home_switch_account))
                        }

                        Spacer(modifier = Modifier.width(20.dp))

                        AppButton(
                            onClick = onLogout,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.8f),
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            AppText(stringResource(R.string.drawer_logout))
                        }
                    }
                }
            }
        }
    )
}

// Imports moved to top

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MobileProfileContent(
    viewModel: ProfileViewModel = viewModel(),
    user: UserState,
    onLogout: () -> Unit,
    onAccountManageClick: () -> Unit = {},
    onHistoryClick: () -> Unit,
    showHistoryService: Boolean = true,
    onFavoriteClick: () -> Unit,
    favoriteFolderShortcuts: List<ProfileFavoriteFolderShortcut> = emptyList(),
    onFavoriteFolderClick: (Long, Long, String) -> Unit = { _, _, _ -> },
    onFollowingClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onWatchLaterClick: () -> Unit,
    onInboxClick: () -> Unit = {},  //  [新增] 私信入口
    onVideoClick: (String) -> Unit = {},  // [新增] 三连彩蛋跳转
    // [New] Params
    scrollBehavior: TopAppBarScrollBehavior,
    onBack: () -> Unit,
    onSettingsClick: () -> Unit,
    hazeState: HazeState? = null,
    onHeaderClick: () -> Unit = {}, // [New] Support header click for guest login
    paddingValues: PaddingValues = PaddingValues(0.dp),
    scrollToTopRequestId: Int = 0,
    progressiveTopChrome: ProfileProgressiveTopChrome = ProfileProgressiveTopChrome(null, false),
    captureBackground: @Composable BoxScope.() -> Unit = {},
) {
    val windowSizeClass = LocalWindowSizeClass.current

    // 📸 图片选择器
    // [New] Adjustment Sheet State
    var showAdjustmentSheet by remember { mutableStateOf(false) }
    var tempSelectedUri by remember { mutableStateOf<Uri?>(null) }
    val customBackgroundUri by remember(viewModel) { viewModel.getProfileBgUri() }.collectAsStateWithLifecycle(initialValue = null
        )

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = PickGalleryVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            // [Modified] Don't save immediately, show adjustment sheet
            tempSelectedUri = uri
            showAdjustmentSheet = true
        }
    }

    // [New] Adjustment Sheet
    if (showAdjustmentSheet && tempSelectedUri != null) {
        ProfileWallpaperAdjustmentSheet(
            imageUri = tempSelectedUri.toString(),
            initialMobileTransform = ProfileWallpaperTransform(),
            initialTabletTransform = ProfileWallpaperTransform(),
            onDismiss = { showAdjustmentSheet = false },
            onSave = { mobileTransform, tabletTransform ->
                showAdjustmentSheet = false
                tempSelectedUri?.let { uri ->
                    viewModel.updateCustomBackground(uri, mobileTransform, tabletTransform)
                }
            }
        )
    }

    // [New] State for Official Wallpaper Sheet
    var showWallpaperSheet by remember { mutableStateOf(false) }
    var showPhotoPickerDialog by remember { mutableStateOf(false) }
    var showWallpaperActionSheet by remember { mutableStateOf(false) }

    // [New] Sheet
    if (showWallpaperSheet) {
        OfficialWallpaperSheet(viewModel = viewModel, onDismiss = { showWallpaperSheet = false })
    }
    if (showWallpaperActionSheet) {
        ProfileWallpaperActionSheet(
            onDismiss = { showWallpaperActionSheet = false },
            onOfficialWallpaperClick = {
                showWallpaperActionSheet = false
                showWallpaperSheet = true
            },
            onLocalAlbumClick = {
                showWallpaperActionSheet = false
                showPhotoPickerDialog = true
            },
            onResetWallpaperClick = {
                showWallpaperActionSheet = false
                viewModel.clearCustomBackground()
            },
            isResetEnabled = !customBackgroundUri.isNullOrEmpty()
        )
    }

    if (showPhotoPickerDialog) {
        AppAlertDialog(
            onDismissRequest = { showPhotoPickerDialog = false },
            icon = {
                AppIcon(
                    rememberAppPhotoIcon(),
                    contentDescription = null,
                    tint = AppContentColors.accent(),
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                AppText(stringResource(R.string.profile_pick_photo_title), fontWeight = FontWeight.Bold)
            },
            text = {
                AppText(
                    stringResource(R.string.profile_pick_photo_message),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        showPhotoPickerDialog = false
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                        )
                    }
                ) {
                    AppText(stringResource(R.string.profile_pick_photo_title))
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { showPhotoPickerDialog = false }) {
                    AppText(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    val isImmersive = user.topPhoto.isNotEmpty()
    val contentColor = if (isImmersive) Color.White else AppContentColors.primaryText()
    val statusBarTopPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

        // [Modified] Background logic moved to ProfileBackground()
        // No need to duplicate here, but MobileProfileContent is called separately in Split Layout?
        // Ah, MobileProfileContent is independent. Let's keep it simple:
        // Remove background rendering from here since it's now at root?
        // NO, MobileProfileContent is used in the "else" branch of Scaffold content.
        // If we move background to root, it covers everything.
        // So we should REMOVE the background logic from here.

        // However, ProfileBackground checks user.topPhoto.
        // MobileProfileContent already has `isImmersive`.
        // Let's remove the background rendering here.
        // BUT wait, MobileProfileContent is used in LoggedOut state too, where ProfileScreen wrapper might not have user info?
        // LoggedOut wrapper passes guestUser to MobileProfileContent.
        // So ProfileBackground at root should prefer `currentUiState.user` or fallback?
        // ProfileUiState.LoggedOut also has topPhoto.
        // The root Scaffold logic handles Success state.
        // LoggedOut state uses MobileProfileContent directly without Scaffold in "when (currentUiState)".
        // So for LoggedOut, we still need background here, OR wrap LoggedOut in ProfileBackground too.

        // Let's keep duplicate logic for now (safest) OR refactor LoggedOut to use ProfileBackground?
        // Refactoring LoggedOut is better but complex.
        // Let's simply hide the background here IF the parent is already rendering it?
        // No, ProfileScreen calls MobileProfileContent only when !shouldUseSplitLayout.
        // And we added ProfileBackground in the Success branch main Box.
        // So for Mobile + Success, we have double background if we don't remove it here.
        // YES, remove background here.


        // YES, remove background here.

    val guestListState = rememberLazyListState()
    val isGuestScrolling by remember {
        derivedStateOf { guestListState.isScrollInProgress }
    }
    val guestTopChromeScrim = remember(guestListState) {
        derivedStateOf {
            resolveProfilePinnedTopChromeScrim(
                firstVisibleItemIndex = guestListState.firstVisibleItemIndex,
                firstVisibleItemScrollOffset = guestListState.firstVisibleItemScrollOffset,
            )
        }
    }
    val showGuestPinnedTitle by remember(guestTopChromeScrim) {
        derivedStateOf { guestTopChromeScrim.value > 0.4f }
    }
    ObserveProfileScrollToTop(
        requestId = scrollToTopRequestId,
        listState = guestListState
    )
    Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .profileProgressiveBackdrop(progressiveTopChrome)
                    .then(if (hazeState != null) Modifier.hazeSourceCompat(hazeState) else Modifier)
                    .globalWallpaperAwareBackground(MaterialTheme.colorScheme.surface),
            ) {
                captureBackground()
            // 📜 滚动内容
            LazyColumn(
                state = guestListState,
                showScrollBar = false,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    // [Modified] 顶部留白，适配居中顶部栏（64dp + Status Bar ~ 30-40dp）
                    top = 120.dp,
                    bottom = paddingValues.calculateBottomPadding() + 120.dp
                )
            ) {
            item {
                Column {
                    // [UI优化] 移除背景色，透明显示下方 Header 图
                    UserInfoSection(
                        user = user,
                        transparent = isImmersive,
                        onClick = if (shouldEnableProfileHeaderLoginClick(user.isLogin)) {
                            onHeaderClick
                        } else {
                            {}
                        }
                    )
                }
            }
            if (user.isLogin) {
                item { UserStatsSection(user, onFollowingClick, transparent = isImmersive) }
                // [Modified] 删除 VIP 横幅，改为三连图标入口
                item {
                    ProfileTripleActionEntry(
                        onVipClick = { onVideoClick("BV1GJ411x7h7") },
                        on4KClick = { onVideoClick("BV1JsK5eyEuB") }
                    )
                }
            } else {
                item(key = "guest_annual_report", contentType = "profile_report") {
                    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                        ProfileAnnualReportCard(AppContentColors.primaryText(), guest = true)
                    }
                }
            }


            item {

                // [Adaptive Frost] 自适应磨砂玻璃逻辑
                // [Fix] Detect theme via MaterialTheme properties
                val isDarkTheme = MaterialTheme.colorScheme.surface.luminance() < 0.5f

                // 玻璃颜色：深色模式用黑透，浅色模式用白透
                val glassContainerColor = if (isDarkTheme) Color.Black.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.28f)

                // 文字颜色：深色背景用白字，浅色背景用黑字
                val glassContentColor = if (isDarkTheme) Color.White else Color.Black

                // 边框颜色：深色用微白边框，浅色用稍明显白边框(增强质感)
                val glassBorderColor = if (isDarkTheme) Color.White.copy(alpha = 0.1f) else Color.White.copy(alpha = 0.4f)

                ServicesSection(
                    onHistoryClick = onHistoryClick,
                    showHistoryService = showHistoryService,
                    onFavoriteClick = onFavoriteClick,
                    favoriteFolderShortcuts = favoriteFolderShortcuts,
                    onFavoriteFolderClick = onFavoriteFolderClick,
                    onDownloadClick = onDownloadClick,
                    onWatchLaterClick = onWatchLaterClick,
                    onInboxClick = onInboxClick,  //  [新增]
                    onAccountManageClick = onAccountManageClick,
                    onLogout = onLogout,
                    containerColor = if (isImmersive) glassContainerColor else MaterialTheme.colorScheme.surface,
                    contentColor = if (isImmersive) glassContentColor else AppContentColors.primaryText(),
                    borderColor = if (isImmersive) glassBorderColor else null,
                    isLogin = user.isLogin // [New] Pass login status
                )

            }
            // item { Spacer(...) } // Removed
        }
            }

        BiliPaiImmersiveTopBar(
            backdrop = progressiveTopChrome.backdrop,
            enabled = progressiveTopChrome.enabled,
            headerBlurActive = false,
            fadeEnabled = if (progressiveTopChrome.enabled) false else null,
            opaqueBackgroundFallback = false,
            modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
        ) {
        AppTopBar(
            title = if (showGuestPinnedTitle) stringResource(R.string.bottom_nav_profile) else "",
            style = AppTopBarStyle.CENTERED,
            navigationIcon = {
                AppIconButton(onClick = onBack) {
                    AppIcon(rememberAppBackIcon(), contentDescription = "Back", tint = contentColor)
                }
            },
            actions = {
                AppIconButton(onClick = { showWallpaperActionSheet = true }) {
                    AppIcon(rememberAppPhotoIcon(), contentDescription = stringResource(R.string.profile_wallpaper_decorate), tint = contentColor)
                }
                ProfileNavigationIconButton(BiliPaiNavKey.Settings, onSettingsClick) {
                    AppIcon(rememberAppSettingsIcon(), contentDescription = "Settings", tint = contentColor)
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                scrolledContainerColor = Color.Transparent,
                titleContentColor = contentColor,
                actionIconContentColor = contentColor,
                navigationIconContentColor = contentColor
            )
        )
        }
    }
}

@Composable
fun GuestProfileContent(
    onGoToLogin: () -> Unit,
    onBack: () -> Unit,
    onSettingsClick: () -> Unit
) {
    val loginIcon = rememberAppProfileAddIcon()
    val lockIcon = rememberAppLockIcon()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        DarkSurfaceVariant,
                        DarkSurface,
                        DarkBackground
                    )
                )
            )
    ) {
        //  沉浸式顶部栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIconButton(onClick = onBack) {
                AppIcon(rememberAppBackIcon(), contentDescription = "Back", tint = Color.White)
            }
            ProfileNavigationIconButton(BiliPaiNavKey.Settings, onSettingsClick) {
                AppIcon(rememberAppSettingsIcon(), contentDescription = "Settings", tint = Color.White)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp)
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Logo - 使用 3D 蓝色图标
            AppSurface(
                shape = AppShapes.container(ContainerLevel.Floating),
                shadowElevation = 16.dp,
                modifier = Modifier.size(100.dp)
            ) {
                val logoContext = LocalContext.current
                val logoRequest = remember(logoContext) {
                    ImageRequest.Builder(logoContext)
                        .data(com.android.purebilibili.R.mipmap.ic_launcher_3d)
                        .size(256, 256)
                        .crossfade(true)
                        .build()
                }
                PageAwareAsyncImage(
                    model = logoRequest,
                    contentDescription = "BiliPai",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.height(AppSpacingTokens.DoubleExtraLarge))

            AppText(
                text = stringResource(R.string.onboarding_welcome_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            AppText(
                text = stringResource(R.string.profile_guest_welcome_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.6f),
                modifier = Modifier.padding(top = AppSpacingTokens.Small)
            )

            Spacer(modifier = Modifier.height(AppSpacingTokens.TripleExtraLarge))

            //  登录按钮 - 使用现代化渐变按钮
            AppPrimaryButton(
                text = stringResource(R.string.profile_guest_safe_login),
                onClick = onGoToLogin,
                leadingIcon = loginIcon,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            )

            Spacer(modifier = Modifier.height(AppSpacingTokens.Large))

            // 安全提示
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.alpha(0.5f)
            ) {
                AppIcon(
                    lockIcon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(AppSpacingTokens.ExtraSmall))
                AppText(
                    text = stringResource(R.string.profile_guest_login_methods_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
fun UserInfoSection(
    user: UserState,
    centered: Boolean = false,
    transparent: Boolean = false,
    onClick: () -> Unit = {} // [New]
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            //  修复：背景色 (支持透明)
            .background(if (transparent) Color.Transparent else MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick) // [New] Make it clickable
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (centered) Arrangement.Center else Arrangement.Start
    ) {
        // 自身头像与评论区头像对齐：右下角叠加认证/大会员角标（对齐 PiliPlus 我的页）。
        val avatarContext = LocalContext.current
        val avatarRequest = remember(avatarContext, user.face) {
            ImageRequest.Builder(avatarContext)
                .data(FormatUtils.fixImageUrl(user.face))
                .size(256, 256)
                .crossfade(true)
                .placeholder(android.R.color.darker_gray)
                .build()
        }
        Box {
            PageAwareAsyncImage(
                model = avatarRequest,
                contentDescription = null,
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentScale = ContentScale.Crop
            )
            UserAvatarCornerMarkBadge(
                mark = resolveUserAvatarCornerMark(
                    officialType = user.officialVerifyType,
                    vipStatus = if (user.isVip) 1 else 0,
                ),
                modifier = Modifier.align(Alignment.BottomEnd),
                badgeSize = 20.dp,
            )
        }
        if (!centered) {
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                UserInfoText(user, forceWhite = transparent)
            }
        }
    }
    if (centered) {
         Column(horizontalAlignment = Alignment.CenterHorizontally) {
            UserInfoText(user, centered = true)
        }
    }
}

@Composable
private fun ProfileWallpaperMenuButton(
    contentColor: Color,
    borderColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = AppShapes.container(ContainerLevel.Card)
    AppSurface(
        modifier = modifier
            .size(48.dp)
            .clip(shape)
            .appGentleActionClickable(
                shape = shape,
                onClick = onClick,
            ),
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            AppIcon(
                imageVector = rememberAppPhotoIcon(),
                contentDescription = stringResource(R.string.profile_wallpaper_decorate),
                tint = contentColor,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileWallpaperActionSheet(
    onDismiss: () -> Unit,
    onOfficialWallpaperClick: () -> Unit,
    onLocalAlbumClick: () -> Unit,
    onResetWallpaperClick: () -> Unit,
    isResetEnabled: Boolean,
    onAccountHeaderClick: (() -> Unit)? = null,
    preferSkinBackground: Boolean = false,
    onToggleSkinBackground: (() -> Unit)? = null,
) {
    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = AppShapes.container(ContainerLevel.Sheet)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppText(
                text = stringResource(R.string.profile_wallpaper_decorate),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = AppContentColors.primaryText(),
                modifier = Modifier.padding(bottom = 2.dp)
            )
            ProfileWallpaperSheetActionRow(
                title = stringResource(R.string.profile_wallpaper_official),
                icon = rememberAppPhotoIcon(),
                onClick = onOfficialWallpaperClick
            )
            ProfileWallpaperSheetActionRow(
                title = stringResource(R.string.profile_wallpaper_local_album),
                icon = rememberAppFolderIcon(),
                onClick = onLocalAlbumClick
            )
            if (onAccountHeaderClick != null) {
                ProfileWallpaperSheetActionRow(
                    title = stringResource(R.string.profile_view_account_space_header),
                    icon = rememberSettingsVector(R.drawable.ph_images_24, R.drawable.ms_photo_library_24),
                    onClick = onAccountHeaderClick,
                )
            }
            if (onToggleSkinBackground != null) {
                ProfileWallpaperSheetActionRow(
                    title = stringResource(
                        if (preferSkinBackground) R.string.profile_disable_skin_background
                        else R.string.profile_use_skin_background
                    ),
                    icon = rememberSettingsVector(R.drawable.ph_palette_24, R.drawable.ms_palette_24),
                    onClick = onToggleSkinBackground,
                )
            }
            ProfileWallpaperSheetActionRow(
                title = stringResource(R.string.common_reset_default),
                icon = rememberAppRestoreIcon(),
                enabled = isResetEnabled,
                onClick = onResetWallpaperClick
            )
        }
    }
}

@Composable
private fun ProfileWallpaperSheetActionRow(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    enabled: Boolean = true
) {
    val shape = AppShapes.container(ContainerLevel.Card)
    val contentColor = if (enabled) {
        AppContentColors.primaryText()
    } else {
        AppContentColors.primaryText().copy(alpha = 0.38f)
    }
    AppSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(enabled = enabled, onClick = onClick),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (enabled) 0.54f else 0.30f),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AppSurface(
                modifier = Modifier.size(34.dp),
                shape = AppShapes.container(ContainerLevel.Field),
                color = MaterialTheme.colorScheme.surface.copy(alpha = if (enabled) 0.82f else 0.46f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    AppIcon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            AppText(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = contentColor,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ProfileWallpaperActionCard(
    isImmersive: Boolean,
    hazeState: HazeState? = null,
    onOfficialWallpaperClick: () -> Unit,
    onLocalAlbumClick: () -> Unit,
    onResetWallpaperClick: () -> Unit,
    isResetEnabled: Boolean
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val columnCount = remember(configuration.screenWidthDp) {
        resolveProfileWallpaperActionColumnCount(configuration.screenWidthDp)
    }
    val labelMode = remember(configuration.screenWidthDp, columnCount) {
        resolveProfileWallpaperActionLabelMode(
            screenWidthDp = configuration.screenWidthDp,
            columnCount = columnCount
        )
    }
    val appThemeConfig = com.android.purebilibili.core.ui.LocalAppThemeConfig.current
    val headerBlurEnabled = appThemeConfig.headerBlurEnabled
    val bottomBarBlurEnabled = appThemeConfig.bottomBarBlurEnabled
    val blurEnabled = remember(headerBlurEnabled, bottomBarBlurEnabled) {
        resolveProfileWallpaperActionBlurEnabled(
            headerBlurEnabled = headerBlurEnabled,
            bottomBarBlurEnabled = bottomBarBlurEnabled
        )
    }
    val sectionLabelColor = if (isImmersive) {
        Color.White.copy(alpha = 0.76f)
    } else {
        AppContentColors.secondaryText()
    }
    val buttonColor = if (isImmersive) {
        if (blurEnabled) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.16f)
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
    }
    val contentColor = if (isImmersive) Color.White else AppContentColors.primaryText()
    val buttonBorderColor = if (isImmersive) {
        Color.White.copy(alpha = if (blurEnabled) 0.16f else 0.10f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)
    }
    val showSectionLabel = !isImmersive
    val actionRows = listOf(
        ProfileWallpaperActionItem(
            title = stringResource(R.string.profile_wallpaper_official),
            icon = rememberAppPhotoIcon(),
            onClick = onOfficialWallpaperClick
        ),
        ProfileWallpaperActionItem(
            title = stringResource(R.string.profile_wallpaper_local_album),
            icon = rememberAppFolderIcon(),
            onClick = onLocalAlbumClick
        ),
        ProfileWallpaperActionItem(
            title = stringResource(R.string.common_reset_default),
            icon = rememberAppRestoreIcon(),
            enabled = isResetEnabled,
            onClick = onResetWallpaperClick
        )
    ).chunked(columnCount)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = 24.dp,
                end = 24.dp,
                top = if (isImmersive) 2.dp else 10.dp,
                bottom = if (isImmersive) 4.dp else 10.dp
            )
    ) {
        if (showSectionLabel) {
            AppText(
                text = stringResource(R.string.profile_wallpaper_decorate),
                style = MaterialTheme.typography.labelMedium,
                color = sectionLabelColor,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            actionRows.forEach { rowActions ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowActions.forEach { action ->
                        ProfileWallpaperActionButton(
                            modifier = Modifier.weight(1f),
                            title = action.title,
                            titleLines = resolveProfileWallpaperActionTitleLines(
                                title = action.title,
                                labelMode = labelMode
                            ),
                            subtitle = "",
                            icon = action.icon,
                            containerColor = buttonColor,
                            contentColor = contentColor,
                            secondaryColor = Color.Transparent,
                            enabled = action.enabled,
                            blurEnabled = blurEnabled,
                            hazeState = hazeState,
                            borderColor = buttonBorderColor,
                            onClick = action.onClick
                        )
                    }
                    repeat(columnCount - rowActions.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileWallpaperActionButton(
    title: String,
    titleLines: List<String>,
    subtitle: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    secondaryColor: Color,
    onClick: () -> Unit,
    enabled: Boolean = true,
    blurEnabled: Boolean = false,
    hazeState: HazeState? = null,
    borderColor: Color = Color.Transparent,
    modifier: Modifier = Modifier
) {
    val shape = AppShapes.container(ContainerLevel.Floating)
    val effectiveContentColor = if (enabled) contentColor else contentColor.copy(alpha = 0.38f)
    val effectiveSecondaryColor = if (enabled) secondaryColor else secondaryColor.copy(alpha = 0.5f)
    val displayTitle = titleLines.joinToString("\n")
    val titleMaxLines = titleLines.size.coerceAtLeast(1)
    AppSurface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (blurEnabled && hazeState != null) {
                    Modifier.unifiedBlur(
                        hazeState = hazeState,
                        shape = shape
                    )
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .clickable(enabled = enabled, onClick = onClick),
        shape = shape,
        color = if (enabled) containerColor else containerColor.copy(alpha = 0.55f),
        border = BorderStroke(0.5.dp, borderColor),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (titleMaxLines > 1) 58.dp else 46.dp)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppSurface(
                color = Color.White.copy(alpha = if (effectiveContentColor == Color.White) 0.16f else 0.55f),
                shape = AppShapes.container(ContainerLevel.Card)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AppIcon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = effectiveContentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f)
            ) {
                AppText(
                    text = displayTitle,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = effectiveContentColor,
                    maxLines = titleMaxLines,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    AppText(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = effectiveSecondaryColor
                    )
                }
            }
        }
    }
}

@Composable
fun UserInfoText(user: UserState, centered: Boolean = false, forceWhite: Boolean = false) {
    //  修复：用户名颜色 + 阴影
    // 对齐 PiliPlus 我的页：年度大会员用户名染 VIP 粉色（透明表头保持白色保证可读）。
    val contentColor = when {
        forceWhite -> Color.White
        user.isVip && user.vipType == 2 -> com.android.purebilibili.core.ui.components.userVipPink()
        else -> AppContentColors.primaryText()
    }
    val shadow = if (forceWhite) Shadow(color = Color.Black.copy(alpha = 0.5f), blurRadius = 4f) else null

    AppText(
        text = user.name,
        style = MaterialTheme.typography.titleLarge.copy(
            shadow = shadow
        ),
        fontWeight = FontWeight.Bold,
        color = contentColor
    )
    Spacer(modifier = Modifier.height(8.dp)) // Increased spacing
    Row(verticalAlignment = Alignment.CenterVertically) {
        UserLevelBadge(level = user.level, isSeniorMember = user.isSeniorMember)
        Spacer(modifier = Modifier.width(AppSpacingTokens.Small))
        if (user.isVip) {
            // Theme soft pill (same as space header / side drawer), not brand primary pink.
            com.android.purebilibili.core.ui.components.UserVipBadge(
                label = user.vipLabel,
                fontSize = MaterialTheme.typography.labelSmall.fontSize,
                compact = true,
            )
        } else {
            AppSurface(color = MaterialTheme.colorScheme.surfaceVariant, shape = AppShapes.container(ContainerLevel.Tag)) {
                AppText(stringResource(R.string.profile_official_member), style = MaterialTheme.typography.labelSmall, color = AppContentColors.secondaryText(), modifier = Modifier.padding(horizontal = AppSpacingTokens.ExtraSmall, vertical = AppSpacingTokens.Micro))
            }
        }
    }
}

private data class ProfileWallpaperActionItem(
    val title: String,
    val icon: ImageVector,
    val enabled: Boolean = true,
    val onClick: () -> Unit
)

@Composable
fun UserStatsSection(user: UserState, onFollowingClick: () -> Unit = {}, transparent: Boolean = false) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    // 如果背景透明，文字强制为白色
    val textColor = if (transparent) Color.White else AppContentColors.primaryText()
    val labelColor = if (transparent) Color.White.copy(alpha = 0.8f) else AppContentColors.secondaryText()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            //  修复：背景色 (支持透明)
            .background(if (transparent) Color.Transparent else MaterialTheme.colorScheme.surface)
            .padding(bottom = 8.dp), // [Modified] 减少底部间距，使下方服务紧贴 (16.dp -> 8.dp)
        horizontalArrangement = Arrangement.SpaceAround
    ) {
        StatItem(count = com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, user.dynamic.toLong()), label = stringResource(R.string.profile_stat_dynamic), textColor = textColor, labelColor = labelColor)
        StatItem(count = com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, user.following.toLong()), label = stringResource(R.string.profile_stat_following), onClick = onFollowingClick, textColor = textColor, labelColor = labelColor)
        StatItem(count = com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, user.follower.toLong()), label = stringResource(R.string.profile_stat_followers), textColor = textColor, labelColor = labelColor)
        StatItem(count = com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, user.coin.toLong()), label = stringResource(R.string.profile_stat_coins), textColor = textColor, labelColor = labelColor)
    }
}


@Composable
fun StatItem(
    count: String,
    label: String,
    onClick: (() -> Unit)? = null,
    textColor: Color = AppContentColors.primaryText(),
    labelColor: Color = AppContentColors.secondaryText()
) {
    // Detect if we need shadow (heuristic: if text is white)
    val useShadow = textColor == Color.White
    // Stronger shadow for better legibility against bright backgrounds
    val shadow = if (useShadow) Shadow(color = Color.Black.copy(alpha = 0.8f), blurRadius = 4f) else null

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = if (onClick != null) {
            Modifier.clickable { onClick() }
        } else Modifier
    ) {
        //  修复：数字和标签颜色 + 阴影
        AppText(
            text = count,
            fontWeight = FontWeight.Bold,
            color = textColor,
            style = MaterialTheme.typography.titleMedium.copy(shadow = shadow)
        )
        AppText(
            text = label,
            color = if (useShadow) Color.White.copy(alpha = 0.9f) else labelColor, // Whiter label
            style = MaterialTheme.typography.bodySmall.copy(shadow = shadow) // Apply same shadow to label
        )
    }
}

@Composable
fun VipBannerSection(user: UserState) {
    val colorScheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpacingTokens.Large, vertical = AppSpacingTokens.Medium)
            .height(60.dp)
            .clip(AppShapes.container(ContainerLevel.Chip))
            .background(
                colorScheme.tertiaryContainer
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = AppSpacingTokens.Large),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                AppText(
                    text = stringResource(
                        if (user.isVip) R.string.profile_vip_member else R.string.profile_become_vip
                    ),
                    color = colorScheme.onTertiaryContainer,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall
                )
                AppText(
                    text = stringResource(
                        R.string.profile_vip_coins_bcoins,
                        user.coin.toString(),
                        user.bcoin.toString(),
                    ),
                    color = colorScheme.onTertiaryContainer,
                    style = MaterialTheme.typography.labelSmall
                )
            }
            AppText(
                text = stringResource(
                    if (user.isVip) R.string.profile_vip_renew else R.string.profile_vip_activate
                ),
                color = colorScheme.onTertiaryContainer,
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

@Composable
fun ServicesSection(
    onHistoryClick: () -> Unit,
    showHistoryService: Boolean = true,
    onFavoriteClick: () -> Unit,
    favoriteFolderShortcuts: List<ProfileFavoriteFolderShortcut> = emptyList(),
    onFavoriteFolderClick: (Long, Long, String) -> Unit = { _, _, _ -> },
    showFavoriteService: Boolean = true,
    onDownloadClick: () -> Unit = {},
    onWatchLaterClick: () -> Unit = {},
    onInboxClick: () -> Unit = {},  //  [新增] 私信入口
    onAccountManageClick: () -> Unit = {},
    onLogout: () -> Unit = {},
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = AppContentColors.primaryText(),
    borderColor: Color? = null,
    embeddedInPanel: Boolean = false,
    isLogin: Boolean = true,
    isTablet: Boolean = false,
    modifier: Modifier = Modifier,
) = NavigationControlMotionGroup {
    val accountAction = rememberProfileAccountPopupAction(onAccountManageClick)
    val queryAicu = com.android.purebilibili.feature.aicu.LocalAicuNavigation.current
    val downloadIcon = rememberAppDownloadIcon()
    val historyIcon = rememberAppHistoryIcon()
    val bookmarkIcon = rememberAppBookmarkIcon()
    val watchLaterIcon = rememberAppWatchLaterIcon()
    val inboxIcon = rememberAppInboxIcon()
    val accountIcon = rememberAppProfileAddIcon()
    val semanticVisualPolicy = rememberAppSemanticVisualPolicy()
    val primaryAccent = semanticVisualPolicy.resolveAccent(
        AppSemanticAccentRole.PRIMARY,
        AppContentColors.accent(),
    )
    val secondaryAccent = semanticVisualPolicy.resolveAccent(
        AppSemanticAccentRole.SECONDARY,
        MaterialTheme.colorScheme.secondary,
    )
    val tertiaryAccent = semanticVisualPolicy.resolveAccent(
        AppSemanticAccentRole.TERTIARY,
        MaterialTheme.colorScheme.tertiary,
    )

    if (isTablet) {
        val tabletServiceShape = AppShapes.container(ContainerLevel.Card)
        val downloadControl = rememberSystemWindowNavigationControl(BiliPaiNavKey.DownloadList, tabletServiceShape, onDownloadClick)
        val historyControl = rememberSystemWindowNavigationControl(BiliPaiNavKey.History, tabletServiceShape, onHistoryClick)
        val favoriteControl = rememberSystemWindowNavigationControl(BiliPaiNavKey.Favorite, tabletServiceShape, onFavoriteClick)
        val watchLaterControl = rememberSystemWindowNavigationControl(BiliPaiNavKey.WatchLater, tabletServiceShape, onWatchLaterClick)
        val inboxControl = rememberSystemWindowNavigationControl(BiliPaiNavKey.Inbox, tabletServiceShape, onInboxClick)
        val aicuControl = rememberSystemWindowNavigationControl(
            BiliPaiNavKey.AicuQuery(),
            tabletServiceShape,
            onClick = { queryAicu?.invoke(null) },
        )
        val accountSwitchTitle = stringResource(R.string.home_switch_account)
        val items = buildList {
            add(Triple(stringResource(R.string.drawer_offline_cache), downloadIcon, downloadControl))
            if (showHistoryService) add(Triple(stringResource(R.string.bottom_nav_history_desc), historyIcon, historyControl))
            if (showFavoriteService) add(Triple(stringResource(R.string.drawer_my_favorites), bookmarkIcon, favoriteControl))
            add(Triple(stringResource(R.string.bottom_nav_watch_later_desc), watchLaterIcon, watchLaterControl))
            add(Triple(stringResource(R.string.drawer_message_center), inboxIcon, inboxControl))
            if (queryAicu != null) add(Triple(stringResource(R.string.profile_service_aicu_query), historyIcon, aicuControl))
            add(Triple(accountSwitchTitle, accountIcon, null))
        }

        Column(modifier = modifier) {
            Column(
                modifier = Modifier
                    .heightIn(max = ((items.size + 1) / 2) * 160.dp)
            ) {
                items.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        rowItems.forEach { (title, icon, control) ->
                            AppPreferenceGridItem(
                                icon = icon,
                                title = title,
                                onClick = if (title == accountSwitchTitle) accountAction.onClick else (control?.onClick ?: {}),
                                iconTint = contentColor,
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.3f),
                                contentColor = contentColor,
                                modifier = Modifier.weight(1f).then(
                                    if (title == accountSwitchTitle) accountAction.modifier else (control?.modifier ?: Modifier)
                                )
                            )
                        }
                        if (rowItems.size < 2) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            if (showFavoriteService && favoriteFolderShortcuts.isNotEmpty()) {
                Spacer(modifier = Modifier.height(18.dp))
                ProfileFavoriteFolderShortcutGrid(
                    shortcuts = favoriteFolderShortcuts,
                    onFavoriteFolderClick = onFavoriteFolderClick,
                    contentColor = contentColor
                )
            }
        }

    } else {
        val serviceShape = AppShapes.container(ContainerLevel.Card)
        val downloadControl = rememberSystemWindowNavigationControl(BiliPaiNavKey.DownloadList, serviceShape, onDownloadClick)
        val historyControl = rememberSystemWindowNavigationControl(BiliPaiNavKey.History, serviceShape, onHistoryClick)
        val favoriteControl = rememberSystemWindowNavigationControl(BiliPaiNavKey.Favorite, serviceShape, onFavoriteClick)
        val watchLaterControl = rememberSystemWindowNavigationControl(BiliPaiNavKey.WatchLater, serviceShape, onWatchLaterClick)
        val inboxControl = rememberSystemWindowNavigationControl(BiliPaiNavKey.Inbox, serviceShape, onInboxClick)
        val aicuControl = rememberSystemWindowNavigationControl(
            BiliPaiNavKey.AicuQuery(),
            serviceShape,
            onClick = { queryAicu?.invoke(null) },
        )
        val useImmersiveServiceLayout = borderColor != null || embeddedInPanel
        if (useImmersiveServiceLayout) {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val serviceRows: @Composable ColumnScope.() -> Unit = {
                    if (queryAicu != null) {
                        ProfileServiceRow(
                            icon = historyIcon,
                            title = stringResource(R.string.profile_service_aicu_query),
                            onClick = aicuControl.onClick,
                            modifier = aicuControl.modifier,
                            iconTint = secondaryAccent,
                            textColor = contentColor,
                        )
                        ProfileServiceDivider(contentColor)
                    }
                    ProfileServiceRow(
                        icon = downloadIcon,
                        title = stringResource(R.string.drawer_offline_cache),
                        onClick = downloadControl.onClick,
                        modifier = downloadControl.modifier,
                        iconTint = AppContentColors.accent(),
                        textColor = contentColor,
                    )
                    ProfileServiceDivider(contentColor)
                    if (showHistoryService) {
                        ProfileServiceRow(
                            icon = historyIcon,
                            title = stringResource(R.string.bottom_nav_history_desc),
                            onClick = historyControl.onClick,
                            modifier = historyControl.modifier,
                            iconTint = primaryAccent,
                            textColor = contentColor,
                        )
                        ProfileServiceDivider(contentColor)
                    }
                    if (showFavoriteService) {
                        ProfileServiceRow(
                            icon = bookmarkIcon,
                            title = stringResource(R.string.drawer_my_favorites),
                            onClick = favoriteControl.onClick,
                            modifier = favoriteControl.modifier,
                            iconTint = tertiaryAccent,
                            textColor = contentColor,
                        )
                        if (favoriteFolderShortcuts.isNotEmpty()) {
                            ProfileFavoriteFolderShortcutGrid(
                                shortcuts = favoriteFolderShortcuts,
                                onFavoriteFolderClick = onFavoriteFolderClick,
                                contentColor = contentColor,
                                compactHorizontal = true,
                                onMoreClick = onFavoriteClick,
                                modifier = Modifier.padding(start = 58.dp, end = 14.dp, bottom = 10.dp)
                            )
                        }
                        ProfileServiceDivider(contentColor)
                    }
                    ProfileServiceRow(
                        icon = watchLaterIcon,
                        title = stringResource(R.string.bottom_nav_watch_later_desc),
                        onClick = watchLaterControl.onClick,
                        modifier = watchLaterControl.modifier,
                        iconTint = tertiaryAccent,
                        textColor = contentColor,
                    )
                    ProfileServiceDivider(contentColor)
                    ProfileServiceRow(
                        icon = inboxIcon,
                        title = stringResource(R.string.drawer_message_center),
                        onClick = inboxControl.onClick,
                        modifier = inboxControl.modifier,
                        iconTint = secondaryAccent,
                        textColor = contentColor,
                    )
                }
                if (embeddedInPanel) {
                    Column(content = serviceRows)
                } else {
                    ProfileServicesListIsland(
                        containerColor = containerColor,
                        borderColor = borderColor
                    ) {
                        serviceRows()
                    }
                }
                ProfileAccountActionArea(
                    accountIcon = accountIcon,
                    onAccountManageClick = onAccountManageClick,
                    onLogout = onLogout,
                    isLogin = isLogin,
                    textColor = contentColor,
                    containerColor = containerColor,
                    borderColor = if (embeddedInPanel) null else borderColor,
                    embeddedInPanel = embeddedInPanel
                )
            }
        } else {
            AppSurface(
                modifier = modifier
                    .padding(horizontal = 16.dp)
                    .clip(AppShapes.container(ContainerLevel.Floating)),
                color = containerColor,
                shadowElevation = 0.dp,
                tonalElevation = 0.dp // Ensure no extra overlay
            ) {
                Column {
                    if (queryAicu != null) {
                        AppPreference(icon = historyIcon, title = stringResource(R.string.profile_service_aicu_query),
                            onClick = { queryAicu(null) }, iconTint = secondaryAccent, textColor = contentColor)
                    }
                    AppPreference(
                        icon = downloadIcon,
                        title = stringResource(R.string.drawer_offline_cache),
                        onClick = downloadControl.onClick,
                        contentModifier = downloadControl.modifier,
                        iconTint = AppContentColors.accent(),
                        textColor = contentColor
                    )
                    if (showHistoryService) {
                        AppPreference(
                            icon = historyIcon,
                            title = stringResource(R.string.bottom_nav_history_desc),
                            onClick = historyControl.onClick,
                            contentModifier = historyControl.modifier,
                            iconTint = primaryAccent,
                            textColor = contentColor
                        )
                    }
                    if (showFavoriteService) {
                        AppPreference(
                            icon = bookmarkIcon,
                            title = stringResource(R.string.drawer_my_favorites),
                            onClick = favoriteControl.onClick,
                            contentModifier = favoriteControl.modifier,
                            iconTint = tertiaryAccent,
                            textColor = contentColor
                        )
                        if (favoriteFolderShortcuts.isNotEmpty()) {
                            ProfileFavoriteFolderShortcutGrid(
                                shortcuts = favoriteFolderShortcuts,
                                onFavoriteFolderClick = onFavoriteFolderClick,
                                contentColor = contentColor,
                                modifier = Modifier.padding(start = 56.dp, end = 16.dp, bottom = 12.dp)
                            )
                        }
                    }
                    AppPreference(
                        icon = watchLaterIcon,
                        title = stringResource(R.string.bottom_nav_watch_later_desc),
                        onClick = watchLaterControl.onClick,
                        contentModifier = watchLaterControl.modifier,
                        iconTint = tertiaryAccent,
                        textColor = contentColor
                    )
                    AppPreference(
                        icon = inboxIcon,
                        title = stringResource(R.string.drawer_message_center),
                        onClick = inboxControl.onClick,
                        contentModifier = inboxControl.modifier,
                        iconTint = secondaryAccent,
                        textColor = contentColor
                    )
                    Box(accountAction.modifier) {
                        AppPreference(
                            icon = accountIcon,
                            title = stringResource(R.string.home_switch_account),
                            onClick = accountAction.onClick,
                            iconTint = secondaryAccent,
                            textColor = contentColor
                        )
                    }
                    AppPreference(
                        icon = com.android.purebilibili.feature.settings.rememberSettingsSemanticIcon(com.android.purebilibili.feature.settings.SettingsIconRole.ACCOUNT_LOGIN),
                        title = stringResource(if (isLogin) R.string.drawer_logout else R.string.profile_login_now),
                        onClick = onLogout,
                        textColor = if (isLogin) AppContentColors.error() else AppContentColors.accent(),
                        centered = true,
                        showChevron = false
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileServicesListIsland(
    containerColor: Color,
    borderColor: Color?,
    content: @Composable ColumnScope.() -> Unit
) {
    AppSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = AppShapes.container(ContainerLevel.Floating),
        color = containerColor,
        border = borderColor?.let { BorderStroke(0.5.dp, it) },
        shadowElevation = 0.dp,
        tonalElevation = 0.dp
    ) {
        Column(content = content)
    }
}

@Composable
private fun ProfileServiceRow(
    title: String,
    onClick: () -> Unit,
    icon: ImageVector,
    iconTint: Color,
    textColor: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(AppShapes.container(ContainerLevel.Card))
                .background(iconTint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            AppIcon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        AppText(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        AppIcon(
            imageVector = rememberAppChevronForwardIcon(),
            contentDescription = null,
            tint = textColor.copy(alpha = 0.46f),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun ProfileServiceDivider(contentColor: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 68.dp, end = 16.dp)
            .height(0.5.dp)
            .background(contentColor.copy(alpha = 0.12f))
    )
}

@Composable
private fun ProfileAccountActionArea(
    accountIcon: ImageVector,
    onAccountManageClick: () -> Unit,
    onLogout: () -> Unit,
    isLogin: Boolean,
    textColor: Color,
    containerColor: Color,
    borderColor: Color?,
    embeddedInPanel: Boolean = false
) {
    val accountAction = rememberProfileAccountPopupAction(onAccountManageClick)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (embeddedInPanel) {
            ProfileServiceRow(
                icon = accountIcon,
                title = stringResource(R.string.home_switch_account),
                onClick = accountAction.onClick,
                modifier = accountAction.modifier,
                iconTint = MaterialTheme.colorScheme.secondary,
                textColor = textColor
            )
            ProfileServiceDivider(textColor)
        } else {
            ProfileServicesListIsland(
                containerColor = containerColor,
                borderColor = borderColor
            ) {
                ProfileServiceRow(
                    icon = accountIcon,
                    title = stringResource(R.string.home_switch_account),
                    onClick = accountAction.onClick,
                    modifier = accountAction.modifier,
                    iconTint = MaterialTheme.colorScheme.secondary,
                    textColor = textColor
                )
            }
        }
        val logoutShape = AppShapes.container(ContainerLevel.Floating)
        val logoutContainer = if (embeddedInPanel) {
            textColor.copy(alpha = 0.08f)
        } else {
            containerColor.copy(alpha = 0.72f)
        }
        AppSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = logoutShape,
            color = logoutContainer,
            border = if (embeddedInPanel) {
                null
            } else {
                borderColor?.let { BorderStroke(0.5.dp, it.copy(alpha = 0.72f)) }
            },
            shadowElevation = 0.dp,
            tonalElevation = 0.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clickable(onClick = onLogout)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                AppText(
                    text = stringResource(if (isLogin) R.string.drawer_logout else R.string.profile_login_now),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isLogin) AppContentColors.error() else AppContentColors.accent(),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ProfileFavoriteFolderShortcutGrid(
    shortcuts: List<ProfileFavoriteFolderShortcut>,
    onFavoriteFolderClick: (Long, Long, String) -> Unit,
    contentColor: Color,
    compactHorizontal: Boolean = false,
    onMoreClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) = NavigationControlMotionGroup {
    val folderIcon = rememberAppFolderIcon()
    if (compactHorizontal) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            shortcuts.take(3).forEach { shortcut ->
                ProfileFavoriteFolderShortcutChip(
                    shortcut = shortcut,
                    icon = folderIcon,
                    contentColor = contentColor,
                    compact = true,
                    onClick = {
                        onFavoriteFolderClick(shortcut.mediaId, shortcut.ownerMid, shortcut.title)
                    },
                    modifier = Modifier.width(148.dp)
                )
            }
            if (shortcuts.size > 3 && onMoreClick != null) {
                ProfileFavoriteFolderMoreChip(
                    contentColor = contentColor,
                    onClick = onMoreClick,
                    modifier = Modifier.width(112.dp)
                )
            }
        }
        return@NavigationControlMotionGroup
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        shortcuts.chunked(2).forEach { rowShortcuts ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowShortcuts.forEach { shortcut ->
                    ProfileFavoriteFolderShortcutChip(
                        shortcut = shortcut,
                        icon = folderIcon,
                        contentColor = contentColor,
                        onClick = {
                            onFavoriteFolderClick(shortcut.mediaId, shortcut.ownerMid, shortcut.title)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (rowShortcuts.size < 2) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ProfileFavoriteFolderShortcutChip(
    shortcut: ProfileFavoriteFolderShortcut,
    icon: ImageVector,
    contentColor: Color,
    onClick: () -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val shape = AppShapes.container(ContainerLevel.Card)
    val control = rememberSystemWindowNavigationControl(
        BiliPaiNavKey.SeasonSeriesDetail("favorite", shortcut.mediaId, shortcut.ownerMid, shortcut.title),
        shape,
        onClick,
    )
    Row(
        modifier = modifier
            .heightIn(min = if (compact) 48.dp else 52.dp)
            .then(control.modifier)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f))
            .border(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.24f), shape)
            .appGentleActionClickable(
                shape = shape,
                onClick = control.onClick,
            )
            .padding(horizontal = if (compact) 10.dp else 11.dp, vertical = if (compact) 8.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val accentColor = AppContentColors.accent()
        Box(
            modifier = Modifier
                .size(if (compact) 28.dp else 30.dp)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(if (compact) 16.dp else 18.dp),
            )
        }
        Spacer(modifier = Modifier.width(if (compact) 8.dp else 9.dp))
        Column(modifier = Modifier.weight(1f)) {
            AppText(
                text = shortcut.title,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = if (compact) MaterialTheme.typography.labelMedium else com.android.purebilibili.core.ui.appCompactChipBaseTextStyle(),
                fontWeight = FontWeight.SemiBold
            )
            AppText(
                text = stringResource(R.string.profile_folder_item_count, shortcut.mediaCount),
                color = contentColor.copy(alpha = 0.62f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
private fun ProfileFavoriteFolderMoreChip(
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = AppShapes.container(ContainerLevel.Card)
    val control = rememberSystemWindowNavigationControl(BiliPaiNavKey.Favorite, shape, onClick)
    Box(
        modifier = modifier
            .heightIn(min = 42.dp)
            .then(control.modifier)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.18f))
            .appGentleActionClickable(
                shape = shape,
                onClick = control.onClick,
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        AppText(
            text = stringResource(R.string.profile_more_favorite_folders),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
internal fun AccountSwitchDialog(
    accounts: List<StoredAccountSession>,
    activeAccountMid: Long?,
    playbackAccountMid: Long?,
    onDismiss: () -> Unit,
    onAddAccount: () -> Unit,
    onSwitch: (Long) -> Unit,
    onSetPlayback: (Long?) -> Unit,
    onRemove: (Long) -> Unit,
    purposeAccountMids: Map<com.android.purebilibili.core.store.AccountPurpose, Long?>? = null,
    onSetPurpose: ((com.android.purebilibili.core.store.AccountPurpose, Long?) -> Unit)? = null,
    source: com.android.purebilibili.core.ui.components.AppGlassMenuSource? = null,
) {
    val useGlassPurposeControls = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled &&
        android.os.Build.VERSION.SDK_INT >= 33 && com.android.purebilibili.core.ui.components.appGlassMenuAvailable()
    val haptic = com.android.purebilibili.core.ui.rememberAppHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.CONTROLS)
    val hapticEnabled = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.hapticFeedbackEnabled
    val activeAccount = accounts.firstOrNull { it.mid == activeAccountMid }
    val playbackAccount = accounts.firstOrNull { it.mid == playbackAccountMid }
    val activeIsVip = activeAccount?.isVip == true
    val hasVipCandidate = accounts.any { it.isVip && it.mid != activeAccountMid }
    val showPlaybackGuide = !activeIsVip && hasVipCandidate && playbackAccountMid == null
    var pendingRemoveMid by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(pendingRemoveMid) {
        if (pendingRemoveMid != null) {
            kotlinx.coroutines.delay(3_000L)
            pendingRemoveMid = null
        }
    }
    val playbackGuideColors = resolveAccessibleContainerColors(
        containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        backgroundColor = MaterialTheme.colorScheme.surface,
        fallbackContentColors = listOf(
            AppContentColors.primaryText(),
            MaterialTheme.colorScheme.onBackground,
        ),
    )

    val recommendTitle = stringResource(R.string.profile_purpose_recommend_title)
    val recommendSubtitle = stringResource(R.string.profile_purpose_recommend_subtitle)
    val historyTitle = stringResource(R.string.profile_purpose_history_title)
    val historySubtitle = stringResource(R.string.profile_purpose_history_subtitle)
    val playbackTitle = stringResource(R.string.profile_purpose_playback_title)
    val playbackSubtitle = stringResource(R.string.profile_purpose_playback_subtitle)
    val purposeRows = remember(
        recommendTitle,
        recommendSubtitle,
        historyTitle,
        historySubtitle,
        playbackTitle,
        playbackSubtitle,
    ) {
        listOf(
            Triple(
                com.android.purebilibili.core.store.AccountPurpose.RECOMMENDATION,
                recommendTitle,
                recommendSubtitle,
            ),
            Triple(
                com.android.purebilibili.core.store.AccountPurpose.WATCH_HISTORY,
                historyTitle,
                historySubtitle,
            ),
            Triple(
                com.android.purebilibili.core.store.AccountPurpose.PLAYBACK,
                playbackTitle,
                playbackSubtitle,
            ),
        )
    }
    val hasAnyCustomPurpose = purposeAccountMids != null && (
        playbackAccountMid != null ||
            purposeAccountMids[com.android.purebilibili.core.store.AccountPurpose.RECOMMENDATION] != null ||
            purposeAccountMids[com.android.purebilibili.core.store.AccountPurpose.WATCH_HISTORY] != null
        )

    AccountPurposeDialogSurface(
        source = source,
        onDismissRequest = onDismiss,
        title = stringResource(R.string.profile_account_purpose_dialog_title),
        contentLayout = resolveAppContentDialogLayoutPolicy(maxWidthDp = 440, minWidthDp = 320),
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (onSetPurpose != null && purposeAccountMids == null) {
                    AppText(
                        text = stringResource(R.string.profile_account_purpose_loading),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
                if (onSetPurpose != null && purposeAccountMids != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            AppText(
                                text = stringResource(R.string.profile_account_purpose_section),
                                style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
                                fontWeight = FontWeight.SemiBold,
                                color = AppContentColors.secondaryText(),
                            )
                            if (hasAnyCustomPurpose) {
                                AppTextButton(
                                    onClick = {
                                        if (hapticEnabled) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                        purposeRows.forEach { (purpose, _, _) -> onSetPurpose(purpose, null) }
                                    },
                                ) {
                                    AppText(
                                        text = stringResource(R.string.profile_account_purpose_all_follow_main),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AppContentColors.accent(),
                                    )
                                }
                            }
                        }

                        AppSurface(
                            shape = AppShapes.container(ContainerLevel.Card),
                            color = AppSurfaceTokens.surfaceContainerHigh().copy(
                                alpha = if (useGlassPurposeControls) 0.42f else 0.72f
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                val followMainLabel = stringResource(R.string.profile_account_follow_main)
                                val unavailableLabel = stringResource(R.string.profile_account_unavailable)
                                val vipSuffix = stringResource(R.string.profile_account_vip_suffix)
                                purposeRows.forEachIndexed { index, (purpose, title, subtitle) ->
                                    val selectedMid = if (purpose == com.android.purebilibili.core.store.AccountPurpose.PLAYBACK) {
                                        playbackAccountMid
                                    } else {
                                        purposeAccountMids[purpose]
                                    }
                                    val selected = accounts.firstOrNull { it.mid == selectedMid }
                                    val isCustom = selectedMid != null && selected != null
                                    val isUnavailable = selectedMid != null && selected == null
                                    val label = when {
                                        selectedMid == null -> followMainLabel
                                        selected != null -> selected.name.ifBlank { "UID $selectedMid" }
                                        else -> unavailableLabel
                                    }
                                    val actions = listOf(
                                        AppWindowAction(
                                            label = followMainLabel,
                                            selected = selectedMid == null,
                                            onClick = {
                                                if (hapticEnabled) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                                onSetPurpose(purpose, null)
                                            },
                                        )
                                    ) + accounts.filter { it.sessData.isNotBlank() }.map { account ->
                                        val displayName = buildString {
                                            append(account.name.ifBlank { "UID ${account.mid}" })
                                            if (account.isVip && purpose == com.android.purebilibili.core.store.AccountPurpose.PLAYBACK) {
                                                append(vipSuffix)
                                            }
                                        }
                                        AppWindowAction(
                                            label = displayName,
                                            selected = selectedMid == account.mid,
                                            onClick = {
                                                if (hapticEnabled) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                                onSetPurpose(purpose, account.mid)
                                            },
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(1.dp),
                                        ) {
                                            AppText(
                                                text = title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                color = AppContentColors.primaryText(),
                                            )
                                            AppText(
                                                text = subtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = AppContentColors.secondaryText(),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        if (useGlassPurposeControls) {
                                            AccountPurposeGlassAnchor(
                                                label = label,
                                                actions = actions,
                                                isCustom = isCustom,
                                                isUnavailable = isUnavailable,
                                            )
                                        } else {
                                            val valueColor = when {
                                                isUnavailable -> AppContentColors.error()
                                                isCustom -> AppContentColors.accent()
                                                else -> AppContentColors.secondaryText()
                                            }
                                            AppWindowActionMenu(groups = listOf(actions)) {
                                                Row(
                                                    modifier = Modifier
                                                        .widthIn(max = 160.dp)
                                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    AppText(
                                                        text = label,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontWeight = if (isCustom || isUnavailable) FontWeight.Medium else FontWeight.Normal,
                                                        color = valueColor,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f, fill = false),
                                                    )
                                                    AppIcon(
                                                        imageVector = Icons.Default.UnfoldMore,
                                                        contentDescription = null,
                                                        tint = valueColor,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (index < purposeRows.lastIndex) {
                                        AppHorizontalDivider(
                                            modifier = Modifier.padding(horizontal = 12.dp),
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (showPlaybackGuide) {
                    val guideAccount = accounts.firstOrNull { it.isVip && it.mid != activeAccountMid }
                    AppSurface(
                        shape = AppShapes.container(ContainerLevel.Card),
                        color = playbackGuideColors.containerColor,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AppIcon(
                                imageVector = Icons.Outlined.PlayCircle,
                                contentDescription = null,
                                tint = playbackGuideColors.contentColor,
                                modifier = Modifier.size(18.dp),
                            )
                            AppText(
                                text = guideAccount?.let {
                                    stringResource(
                                        R.string.profile_playback_guide_named,
                                        it.name.ifBlank { "UID ${it.mid}" },
                                    )
                                } ?: stringResource(R.string.profile_playback_guide_generic),
                                style = MaterialTheme.typography.bodySmall,
                                color = playbackGuideColors.contentColor,
                                modifier = Modifier.weight(1f),
                            )
                            if (guideAccount != null) {
                                AppTextButton(
                                    onClick = {
                                        if (hapticEnabled) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.Confirm)
                                        if (onSetPurpose != null) {
                                            onSetPurpose(com.android.purebilibili.core.store.AccountPurpose.PLAYBACK, guideAccount.mid)
                                        } else {
                                            onSetPlayback(guideAccount.mid)
                                        }
                                    }
                                ) {
                                    AppText(
                                        text = stringResource(R.string.profile_enable_one_tap),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = playbackGuideColors.contentColor,
                                    )
                                }
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        AppText(
                            text = if (accounts.isNotEmpty()) {
                                stringResource(R.string.profile_saved_accounts_count, accounts.size)
                            } else {
                                stringResource(R.string.profile_saved_accounts)
                            },
                            style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
                            fontWeight = FontWeight.SemiBold,
                            color = AppContentColors.secondaryText(),
                        )
                        AppText(
                            text = stringResource(R.string.profile_tap_account_switch_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = AppContentColors.secondaryText().copy(alpha = 0.72f),
                        )
                    }

                    if (accounts.isEmpty()) {
                        AppText(
                            text = stringResource(R.string.profile_saved_accounts_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText(),
                        )
                    } else {
                        val roleRecommend = stringResource(R.string.profile_role_recommend)
                        val roleHistory = stringResource(R.string.profile_role_history)
                        val rolePlayback = stringResource(R.string.profile_role_playback)
                        accounts.forEach { account ->
                            val isActive = account.mid == activeAccountMid
                            val isPlayback = account.mid == playbackAccountMid
                            val isRecommend = purposeAccountMids?.get(com.android.purebilibili.core.store.AccountPurpose.RECOMMENDATION) == account.mid
                            val isHistory = purposeAccountMids?.get(com.android.purebilibili.core.store.AccountPurpose.WATCH_HISTORY) == account.mid
                            val assignedRoleLabels = buildList {
                                if (isRecommend) add(roleRecommend)
                                if (isHistory) add(roleHistory)
                                if (isPlayback) add(rolePlayback)
                            }
                            val hasActionRow = !isActive || onSetPurpose == null
                            val cardShape = AppShapes.container(ContainerLevel.Card)
                            val confirmingRemove = pendingRemoveMid == account.mid

                            AppSurface(
                                shape = cardShape,
                                color = when {
                                    isActive -> AppContentColors.accent().copy(alpha = if (useGlassPurposeControls) 0.14f else 0.10f)
                                    assignedRoleLabels.isNotEmpty() -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.24f)
                                    else -> AppSurfaceTokens.surfaceContainerHigh().copy(alpha = if (useGlassPurposeControls) 0.36f else 0.65f)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        width = if (isActive) 1.dp else 0.5.dp,
                                        color = if (isActive) {
                                            AppContentColors.accent().copy(alpha = 0.42f)
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f)
                                        },
                                        shape = cardShape,
                                    )
                                    .clip(cardShape),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = !isActive) {
                                            if (hapticEnabled) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.Confirm)
                                            onSwitch(account.mid)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        PageAwareAsyncImage(
                                            model = account.face,
                                            contentDescription = account.name,
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.surface)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            ) {
                                                AppText(
                                                    text = account.name.ifBlank { "UID ${account.mid}" },
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false),
                                                )
                                                if (isActive) {
                                                    AppSurface(
                                                        shape = AppShapes.container(ContainerLevel.Tag),
                                                        color = AppContentColors.accent().copy(alpha = 0.16f),
                                                    ) {
                                                        AppText(
                                                            text = stringResource(R.string.profile_role_primary),
                                                            color = AppContentColors.accent(),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.SemiBold,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                                        )
                                                    }
                                                }
                                                if (account.isVip) {
                                                    AppSurface(
                                                        shape = AppShapes.container(ContainerLevel.Tag),
                                                        color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f),
                                                    ) {
                                                        AppText(
                                                            text = account.vipLabel.ifBlank { stringResource(R.string.profile_vip_tag) },
                                                            color = MaterialTheme.colorScheme.tertiary,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Medium,
                                                            maxLines = 1,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                                        )
                                                    }
                                                }
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                AppText(
                                                    text = "UID ${account.mid}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = AppContentColors.secondaryText(),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false),
                                                )
                                                assignedRoleLabels.forEach { role ->
                                                    AppSurface(
                                                        shape = AppShapes.container(ContainerLevel.Tag),
                                                        color = AppContentColors.accent().copy(alpha = 0.12f),
                                                    ) {
                                                        AppText(
                                                            text = role,
                                                            color = AppContentColors.accent(),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Medium,
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    if (hasActionRow) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            if (onSetPurpose == null) {
                                                if (isPlayback) {
                                                    AppTextButton(onClick = { onSetPlayback(null) }) {
                                                        AppText(
                                                            text = stringResource(R.string.profile_unset_playback_account),
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = AppContentColors.secondaryText(),
                                                        )
                                                    }
                                                } else {
                                                    AppTextButton(onClick = { onSetPlayback(account.mid) }) {
                                                        AppText(
                                                            text = stringResource(
                                                                if (account.isVip) R.string.profile_set_playback_vip
                                                                else R.string.profile_set_playback
                                                            ),
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = if (account.isVip) AppContentColors.accent() else AppContentColors.secondaryText(),
                                                        )
                                                    }
                                                }
                                            }
                                            if (!isActive) {
                                                AppTextButton(
                                                    onClick = {
                                                        if (hapticEnabled) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.Confirm)
                                                        onSwitch(account.mid)
                                                    }
                                                ) {
                                                    AppText(
                                                        text = stringResource(R.string.profile_set_as_primary),
                                                        style = MaterialTheme.typography.labelMedium,
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(2.dp))
                                                AppTextButton(
                                                    onClick = {
                                                        if (confirmingRemove) {
                                                            pendingRemoveMid = null
                                                            onRemove(account.mid)
                                                        } else {
                                                            if (hapticEnabled) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                                            pendingRemoveMid = account.mid
                                                        }
                                                    }
                                                ) {
                                                    AppText(
                                                        text = stringResource(
                                                            if (confirmingRemove) R.string.profile_confirm_remove
                                                            else R.string.profile_remove
                                                        ),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = if (confirmingRemove) FontWeight.SemiBold else FontWeight.Normal,
                                                        color = AppContentColors.error(),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            com.android.purebilibili.core.ui.AppDialogAction(onClick = onAddAccount) {
                AppText(stringResource(R.string.profile_add_account))
            }
        },
        dismissButton = {
            com.android.purebilibili.core.ui.AppDialogAction(onClick = onDismiss) {
                AppText(stringResource(R.string.common_close))
            }
        }
    )
}

/**
 * 个人空间三连彩蛋入口 - 图三样式
 * 显示点赞+投币+收藏三个图标，长按大拇指触发三连动画后弹窗选择
 */
@Composable
fun ProfileTripleActionEntry(
    onVipClick: () -> Unit,
    on4KClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // 引入动画和手势相关
    var isLongPressing by remember { mutableStateOf(false) }
    var longPressProgress by remember { mutableFloatStateOf(0f) }
    var showDialog by remember { mutableStateOf(false) }
    var showCelebration by remember { mutableStateOf(false) }
    val progressDuration = 1500 // 1.5 秒

    val haptic = com.android.purebilibili.core.util.rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.VIDEO_ACTIONS)

    // 进度动画
    val animatedProgress by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isLongPressing) 1f else 0f,
        animationSpec = if (isLongPressing) {
            androidx.compose.animation.core.tween(durationMillis = progressDuration, easing = androidx.compose.animation.core.LinearEasing)
        } else {
            androidx.compose.animation.core.tween(durationMillis = 200, easing = AppMotionEasing.M1Standard)
        },
        label = "tripleProgress",
        finishedListener = { progress ->
            if (progress >= 1f && isLongPressing) {
                haptic(com.android.purebilibili.core.util.HapticType.MEDIUM)
                showCelebration = true
                isLongPressing = false
            }
        }
    )

    LaunchedEffect(animatedProgress) {
        longPressProgress = animatedProgress
    }

    LaunchedEffect(isLongPressing) {
        if (isLongPressing) {
            haptic(com.android.purebilibili.core.util.HapticType.LIGHT)
        }
    }

    // 选择弹窗
    if (showDialog) {
        AppAlertDialog(
            onDismissRequest = { showDialog = false },
            title = { AppText(stringResource(R.string.profile_triple_success_title)) },
            text = { AppText(stringResource(R.string.profile_triple_success_message)) },
            confirmButton = {
                AppDialogAction(onClick = {
                    showDialog = false
                    onVipClick()
                }) {
                    AppText(stringResource(R.string.profile_triple_unlock_vip))
                }
            },
            dismissButton = {
                AppDialogAction(onClick = {
                    showDialog = false
                    on4KClick()
                }) {
                    AppText(stringResource(R.string.profile_triple_unlock_4k))
                }
            }
        )
    }

    Box(
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            isLongPressing = true
                            tryAwaitRelease()
                            isLongPressing = false
                        }
                    )
                },
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val likeIcon = rememberAppLikeIcon()
            val bookmarkIcon = rememberAppBookmarkIcon()
            // 点赞图标 (带进度环)
            com.android.purebilibili.feature.video.ui.section.TripleProgressIcon(
                icon = likeIcon,
                text = "149",
                progress = longPressProgress,
                progressColor = AppContentColors.accent(),
                isActive = false
            )

            // 投币图标
            com.android.purebilibili.feature.video.ui.section.TripleProgressIcon(
                icon = com.android.purebilibili.core.ui.AppIcons.BiliCoin,
                text = "25",
                progress = longPressProgress,
                progressColor = AppContentColors.accent(),
                isActive = false
            )

            // 收藏图标
            com.android.purebilibili.feature.video.ui.section.TripleProgressIcon(
                icon = bookmarkIcon,
                text = "7",
                progress = longPressProgress,
                progressColor = AppContentColors.accent(),
                isActive = false
            )
        }

        if (showCelebration) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                com.android.purebilibili.feature.video.ui.components.TripleSuccessAnimation(
                    visible = true,
                    reducedMotion = false,
                    onAnimationEnd = {
                        showCelebration = false
                        showDialog = true
                    }
                )
            }
        }
    }
}

@Composable
private fun ObserveProfileScrollToTop(
    requestId: Int,
    listState: LazyListState? = null,
    scrollState: androidx.compose.foundation.ScrollState? = null
) {
    LaunchedEffect(requestId) {
        if (requestId <= 0) return@LaunchedEffect
        listState?.let { state ->
            if (state.firstVisibleItemIndex > 0 || state.firstVisibleItemScrollOffset > 0) {
                state.animateScrollToTop()
            }
        }
        scrollState?.let { state ->
            if (state.value > 0) {
                state.animateScrollTo(0)
            }
        }
    }
}
