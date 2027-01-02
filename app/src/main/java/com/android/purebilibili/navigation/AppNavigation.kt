// 文件路径: navigation/AppNavigation.kt
package com.android.purebilibili.navigation

import com.android.purebilibili.feature.home.components.cards.WallpaperPalette
import com.android.purebilibili.core.ui.wallpaper.WallpaperTransform
import androidx.compose.runtime.State
import androidx.compose.runtime.MutableState
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.transition.VideoCardSourceAnchor
import kotlinx.coroutines.flow.first
import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.SystemClock
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext
import com.android.purebilibili.data.model.response.FavoriteSection
import com.android.purebilibili.feature.bangumi.BangumiChannel
import com.android.purebilibili.feature.home.components.cards.WallpaperPaletteRequest
import com.android.purebilibili.feature.home.components.cards.WallpaperPaletteResult
import com.android.purebilibili.feature.home.components.cards.WallpaperPaletteStore
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.compose.runtime.getValue //  新增
import androidx.compose.runtime.LaunchedEffect // 新增
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.material3.MaterialTheme
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.android.purebilibili.app.LocalStatusBarScrollToTopEnabled
import com.android.purebilibili.core.ui.components.LocalAppGlassMenuActive
import com.android.purebilibili.feature.video.player.isXiaomiHyperIslandDevice
import com.android.purebilibili.feature.article.ArticleDetailScreen
import com.android.purebilibili.feature.article.shouldUseArticleNoOpRouteTransition
import com.android.purebilibili.feature.audio.library.resolveListenVideoPlaybackSelection
import com.android.purebilibili.feature.audio.player.AudioNowPlayingSession
import com.android.purebilibili.feature.audio.screen.AudioNowPlayingBar
import com.android.purebilibili.feature.audio.screen.AudioNowPlayingBarPresenceHost
import com.android.purebilibili.feature.audio.screen.rememberAudioNowPlayingCover
import com.android.purebilibili.feature.audio.screen.AudioNowPlayingBarState
import com.android.purebilibili.feature.audio.screen.ListenVideoRoute
import com.android.purebilibili.feature.audio.screen.isAudioNowPlayingPlayerDestination
import com.android.purebilibili.feature.audio.screen.resolveAudioNowPlayingVisible
import com.android.purebilibili.feature.home.components.LinkedDockNowPlayingSlot
import com.android.purebilibili.feature.home.components.LinkedDockPhase
import com.android.purebilibili.feature.home.components.resolveLinkedDockPhaseOnAudioChange
import com.android.purebilibili.feature.home.HomeVideoClickRequest
import com.android.purebilibili.feature.home.HomeVideoClickSource
import com.android.purebilibili.feature.home.HomeCategory
import com.android.purebilibili.feature.home.PopularSubCategory
import com.android.purebilibili.feature.home.HomeScreen
import com.android.purebilibili.feature.home.HomeHeaderControl
import com.android.purebilibili.feature.home.HomeHeaderReturn
import com.android.purebilibili.navigation3.isPlaybackWindowKey
import com.android.purebilibili.feature.home.HomeViewModel
import com.android.purebilibili.core.util.applyPlayerRequestedOrientation
import com.android.purebilibili.core.util.WindowHeightSizeClass
import com.android.purebilibili.core.ui.foldable.FoldableHingePaneSide
import com.android.purebilibili.core.ui.foldable.foldableHingePaneParallax
import com.android.purebilibili.core.ui.wallpaper.LocalHomeWallpaperSelection
import com.android.purebilibili.core.ui.wallpaper.LocalWallpaperPlaybackCoordinator
import com.android.purebilibili.core.ui.wallpaper.WallpaperPlaybackCoordinator
import com.android.purebilibili.core.store.home.HomeWallpaperSelection
import com.android.purebilibili.core.ui.wallpaper.LocalGlobalWallpaperUri
import com.android.purebilibili.core.ui.wallpaper.LocalGlobalWallpaperBackdropSource
import com.android.purebilibili.feature.home.shouldRenderRootHomeWallpaperMedia
import com.android.purebilibili.feature.home.LocalRootOwnsMovingWallpaper
import com.android.purebilibili.feature.home.DepthSyncedGlobalHomeWallpaperBackdrop
import com.android.purebilibili.feature.home.resolveHomeWallpaperBackdropAppearance
import com.android.purebilibili.feature.home.resolveHomeWallpaperUri
import com.android.purebilibili.feature.home.shouldExposeGlobalHomeWallpaperChrome
import com.android.purebilibili.feature.home.shouldRenderGlobalHomeWallpaperBackdrop
import com.android.purebilibili.feature.login.LoginScreen
import com.android.purebilibili.feature.home.components.resolveHomeTopAvatarInnerSize
import com.android.purebilibili.feature.profile.ProfileAvatarEntrance
import com.android.purebilibili.feature.profile.ProfileScreen
import com.android.purebilibili.feature.profile.AccountSwitchDialog
import com.android.purebilibili.feature.search.ArticleNavigationTarget
import com.android.purebilibili.feature.search.resolveArticleNavigationTarget
import com.android.purebilibili.feature.search.SearchEntryMotionSource
import com.android.purebilibili.feature.search.SearchScreen
import com.android.purebilibili.feature.search.BOTTOM_BAR_SUGGEST_LIMIT
import com.android.purebilibili.feature.search.SearchSuggestionKind
import com.android.purebilibili.feature.search.SearchSuggestionUiModel
import com.android.purebilibili.feature.search.loadGlobalBottomBarSuggestions
import com.android.purebilibili.feature.settings.SettingsScreen
import com.android.purebilibili.feature.settings.resolveSettingsCategoryNavKey
import com.android.purebilibili.feature.settings.resolveSettingsSearchNavigation
import com.android.purebilibili.feature.settings.screen.SettingsCategoryScreen
import com.android.purebilibili.feature.settings.screen.SettingsSearchScreen
import com.android.purebilibili.feature.settings.screen.SettingsTabletNavEntryShell
import com.android.purebilibili.feature.settings.AppearanceSettingsScreen
import com.android.purebilibili.feature.settings.PlaybackSettingsScreen
import com.android.purebilibili.feature.settings.SettingsViewModel
import com.android.purebilibili.feature.settings.SettingsViewModelFactory
import com.android.purebilibili.feature.settings.SettingsSharedContainerSources
import com.android.purebilibili.feature.settings.LocalSettingsContainerOwner
import com.android.purebilibili.feature.settings.share.SettingsShareViewModel
import com.android.purebilibili.feature.settings.share.SettingsShareViewModelFactory
import com.android.purebilibili.feature.settings.webdav.WebDavBackupViewModel
import com.android.purebilibili.feature.settings.webdav.WebDavBackupViewModelFactory
import com.android.purebilibili.feature.list.CommonListScreen
import com.android.purebilibili.feature.list.HistoryViewModel
import com.android.purebilibili.feature.list.LikedVideosViewModel
import com.android.purebilibili.feature.list.FavoriteViewModel
import com.android.purebilibili.feature.list.FavoriteCollectionRoute
import com.android.purebilibili.feature.list.toDetailKey
import com.android.purebilibili.feature.list.HistoryNavigationKind
import com.android.purebilibili.feature.list.resolveHistoryCardContainerTarget
import com.android.purebilibili.feature.list.ListScopedSearchChannelKind
import com.android.purebilibili.feature.list.resolveListScopedSearchChannelKind
import com.android.purebilibili.feature.list.resolveHistoryNavigationKind
import com.android.purebilibili.feature.list.resolveHistoryPlaybackCid
import com.android.purebilibili.feature.list.resolveHistoryResumePositionMs
import com.android.purebilibili.feature.video.screen.VideoDetailScreen
import com.android.purebilibili.feature.video.player.ExternalPlaylistSource
import com.android.purebilibili.feature.video.SystemNowPlayingReturnHost
import com.android.purebilibili.feature.video.player.MiniPlayerManager
import com.android.purebilibili.feature.video.ui.overlay.NowPlayingBarLanding
import com.android.purebilibili.feature.video.player.PlaylistManager
import com.android.purebilibili.feature.dynamic.DYNAMIC_SEARCH_DIAG_TAG
import com.android.purebilibili.feature.dynamic.DynamicScreen
import com.android.purebilibili.feature.dynamic.DynamicScrollRequest
import com.android.purebilibili.feature.dynamic.DynamicViewModel
import com.android.purebilibili.feature.dynamic.LocalDynamicScrollChannel
import com.android.purebilibili.feature.dynamic.searchDynamicAuthors
import com.android.purebilibili.feature.dynamic.toSearchSuggestionUiModel
import com.android.purebilibili.feature.dynamic.components.ImagePreviewOverlayHost
import com.android.purebilibili.feature.dynamic.components.ImagePreviewPageMotion
import com.android.purebilibili.feature.live.shouldStopLivePlaybackOnRouteDispose
import com.android.purebilibili.core.util.CardPositionManager
import com.android.purebilibili.core.util.HomeCoverReturnPrefetch
import com.android.purebilibili.core.util.HomeCoverViewport
import com.android.purebilibili.feature.home.components.cards.LocalHomeCoverViewport
import com.android.purebilibili.core.util.prefetchHomeCoverImages
import com.android.purebilibili.core.util.BilibiliNavigationTarget
import com.android.purebilibili.core.util.BilibiliNavigationTargetParser
import com.android.purebilibili.resolveShortcutRoute
import com.android.purebilibili.shouldNavigateToVideoFromNotification
import com.android.purebilibili.core.ui.transition.LocalPredictiveBackBackgroundState
import com.android.purebilibili.core.ui.transition.LocalVideoCardSharedElementSourceRoute
import com.android.purebilibili.core.ui.transition.LocalVideoCardTransitionBackgroundState
import com.android.purebilibili.core.ui.adaptive.toAdaptiveFoldPosture
import com.android.purebilibili.core.ui.adaptive.HingeOcclusionInputShield
import com.android.purebilibili.core.ui.transition.LocalVideoSharedTransitionSpeedSettings
import com.android.purebilibili.core.ui.transition.LocalVideoTransitionAdaptiveInfo
import com.android.purebilibili.core.ui.transition.NowPlayingBarHandoffState
import com.android.purebilibili.core.ui.transition.VideoTransitionAdaptiveInfo
import com.android.purebilibili.core.ui.transition.rememberVideoCardTransitionClock
import com.android.purebilibili.core.ui.transition.VideoCardTransitionVisualTimeline
import com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion
import com.android.purebilibili.core.ui.transition.VideoSharedTransitionSpeedSettings
import com.android.purebilibili.core.ui.transition.resolveVideoSharedTransitionDurationMillis
import com.android.purebilibili.core.ui.transition.predictiveBackBackgroundEffect
import com.android.purebilibili.core.ui.transition.pinSourcePageDuringSharedTransition
import com.android.purebilibili.core.ui.transition.shouldApplyPredictiveBackBlurToRoute
import com.android.purebilibili.core.ui.transition.shouldApplyVideoCardTransitionBackgroundToRoute
import com.android.purebilibili.core.ui.transition.shouldApplyVideoCardTransitionSnapshotOnRouteShell
import com.android.purebilibili.core.ui.transition.shouldShowVideoCardTransitionSourceChrome
import com.android.purebilibili.core.ui.transition.shouldDriveVideoCardTransitionChromeByProgress
import com.android.purebilibili.core.ui.transition.isVideoCardTransitionBottomBarSource
import com.android.purebilibili.core.ui.transition.resolveVideoCardTransitionChromeBottomBarRoute
import com.android.purebilibili.core.ui.transition.resolveVideoCardTransitionChromeReveal
import com.android.purebilibili.core.ui.transition.videoCardTransitionChromeReveal
import com.android.purebilibili.core.ui.transition.resolveVideoCardTransitionBackgroundScaleReduction
import com.android.purebilibili.core.ui.transition.resolveVideoCardTransitionBackgroundSource
import com.android.purebilibili.core.ui.transition.resolveVideoCardTransitionExposure
import com.android.purebilibili.core.ui.transition.VideoCardTransitionExposure
import com.android.purebilibili.core.ui.transition.VideoCardTransitionSettleState
import com.android.purebilibili.core.ui.transition.shouldUseHostOwnedVideoCardTransitionSnapshot
import com.android.purebilibili.core.ui.transition.shouldUseRealtimeVideoCardTransitionBackgroundBlur
import com.android.purebilibili.core.ui.transition.videoCardTransitionBackgroundEffect
import com.android.purebilibili.core.ui.transition.videoCardTransitionLiveBackgroundEffect
import androidx.compose.runtime.mutableFloatStateOf
import com.android.purebilibili.navigation3.rememberBiliPaiNavBackStack
import com.android.purebilibili.data.model.response.BgmInfo

import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.rememberCoroutineScope
import com.android.purebilibili.core.ui.blur.hazeSourceCompat
import com.android.purebilibili.core.ui.blur.shouldAllowRuntimeShaderBackedHazeEffect
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.CompositionLocalProvider
// [LayerBackdrop] miuix-blur 用于全局底栏真实背景折射。
import com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource
import com.android.purebilibili.core.ui.LocalSetBottomBarVisible
import com.android.purebilibili.core.ui.LocalBottomBarVisible
import com.android.purebilibili.core.ui.LocalBottomBarContentPadding
import com.android.purebilibili.core.ui.rememberAppBottomBarContentPadding
import com.android.purebilibili.core.ui.LocalGlobalWallpaperBackdropVisible
import com.android.purebilibili.core.ui.motion.emphasizedEnterTween
import com.android.purebilibili.core.ui.motion.emphasizedExitTween
import com.android.purebilibili.core.ui.motion.softLandingSpring
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import com.android.purebilibili.core.util.LocalWindowSizeClass
import com.android.purebilibili.core.util.VideoDetailPresentationInput
import com.android.purebilibili.core.util.VideoDetailPresentationMode
import com.android.purebilibili.core.util.resolveCompanionPaneWidthFraction
import com.android.purebilibili.core.util.resolveVideoDetailPresentation
import com.android.purebilibili.core.util.resolveDockPlacementForLayout
import com.android.purebilibili.core.util.shouldUseSidebarNavigationForLayout
import com.android.purebilibili.core.plugin.skin.rememberUiSkinState
// import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass (Removed)
// import androidx.compose.material3.windowsizeclass.WindowHeightSizeClass (Removed)
// import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass (Removed)
// import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi (Removed)
import com.android.purebilibili.feature.home.components.FrostedBottomBar
import com.android.purebilibili.feature.home.components.BottomNavItem
import com.android.purebilibili.feature.home.components.BottomBarSuggestionConfig
import com.android.purebilibili.feature.home.components.BottomBarSuggestionSource
import com.android.purebilibili.feature.home.components.LocalBottomBarSuggestionConfig
import com.android.purebilibili.feature.home.components.resolveBottomBarSuggestionSource
import com.android.purebilibili.feature.home.components.BottomBarMatchedDockEdge
import com.android.purebilibili.feature.home.components.BottomBarMatchedDockVisibility
import com.android.purebilibili.feature.home.components.LiquidGlassRenderConfig
import com.android.purebilibili.feature.home.components.LocalLiquidGlassRenderConfig
import com.android.purebilibili.feature.home.components.LocalVerticalPhoneDockSpace
import com.android.purebilibili.feature.home.components.VerticalPhoneDockSpace
import com.android.purebilibili.feature.home.components.resolveVerticalPhoneDockWidth
import com.android.purebilibili.feature.home.components.resolveLiquidGlassTuning
import com.android.purebilibili.feature.home.components.rememberBottomBarUiSkinDecoration
import com.android.purebilibili.feature.home.components.rememberDynamicPublishSkinDecoration
import com.android.purebilibili.feature.home.components.rememberHomeUiSkinDecoration
import com.android.purebilibili.feature.profile.shouldShowProfileHistoryService
import com.android.purebilibili.core.store.AppNavigationSettings
import com.android.purebilibili.core.store.navigation.PhoneDockPlacement
import com.android.purebilibili.core.store.AccountSessionStore
import com.android.purebilibili.core.store.HomeWallpaperEffectScope
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.navigation.NavigationSettingsStore
import com.android.purebilibili.core.store.resolveEffectiveHomeSettings
import com.android.purebilibili.core.util.NetworkUtils
import com.android.purebilibili.navigation3.BiliPaiNavDisplayHost
import com.android.purebilibili.navigation3.LocalNavigationSharedContainerSources
import com.android.purebilibili.navigation3.SettingsSharedTransitionLayout
import com.android.purebilibili.navigation3.shouldUseOpaqueVideoChildBackground
import com.android.purebilibili.feature.settings.SettingsRootCategory
import com.android.purebilibili.feature.settings.canonicalSettingsRootCategory
import com.android.purebilibili.feature.settings.screen.settingsHasPersistentPanes
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.navigation3.BiliPaiProgrammaticBackDispatcher
import com.android.purebilibili.navigation3.BiliPaiNavCardSourceDirection
import com.android.purebilibili.navigation3.BiliPaiNavEntryContentRole
import com.android.purebilibili.navigation3.BiliPaiNavKey
import com.android.purebilibili.navigation3.resolveDynamicCollectionTarget
import com.android.purebilibili.navigation3.BiliPaiNavSourceMetadata
import com.android.purebilibili.navigation3.BiliPaiReturnSessionState
import com.android.purebilibili.navigation3.BiliPaiVideoSource
import com.android.purebilibili.navigation3.RETURN_SESSION_RECONCILE_GRACE_MS
import com.android.purebilibili.navigation3.RETURN_SESSION_STALE_TIMEOUT_MS
import com.android.purebilibili.navigation3.ReturnSessionReconciliationAction
import com.android.purebilibili.navigation3.VideoCardTransitionSession
import com.android.purebilibili.navigation3.hasCardMorphDestination
import com.android.purebilibili.navigation3.hasReturningDetailDestination
import com.android.purebilibili.navigation3.resolveReturnSessionReconciliationAction
import com.android.purebilibili.navigation3.legacyRouteToBiliPaiNavKey
import com.android.purebilibili.navigation3.popBiliPaiNavKey
import com.android.purebilibili.navigation3.popAudioModeToNowPlayingBackStack
import com.android.purebilibili.navigation3.popBiliPaiNavKeyToRoot
import com.android.purebilibili.navigation3.pushBiliPaiNavKey
import com.android.purebilibili.navigation3.continueArticleReading
import com.android.purebilibili.navigation3.openReadingArticleCollection
import com.android.purebilibili.navigation3.openArticleFromCollection
import com.android.purebilibili.navigation3.pushOrReplaceSettingsCategoryNavKey
import com.android.purebilibili.navigation3.resolveBiliPaiBackGestureDecision
import com.android.purebilibili.navigation3.resolveBiliPaiNavCardSourceDirection
import com.android.purebilibili.navigation3.resolveBiliPaiNavEntryContentRole
import com.android.purebilibili.navigation3.resolveRemovedNavigation3SaveableStateKeys
import com.android.purebilibili.navigation3.resolveNavigation3SaveableStateKey
import com.android.purebilibili.navigation3.resolveBiliPaiNavSourceMetadata
import com.android.purebilibili.navigation3.relativeToHost
import com.android.purebilibili.navigation3.shouldBindVideoDetailBackPreviewPlayer
import com.android.purebilibili.navigation3.shouldActivateVideoDetailPlaybackSession
import com.android.purebilibili.navigation3.shouldRecoverVideoPlayerAfterBackCancellation
import com.android.purebilibili.navigation3.resolveBiliPaiVideoSource
import com.android.purebilibili.navigation3.predictiveback.BiliPaiPredictiveBackAnimationStyle
import com.android.purebilibili.navigation3.predictiveback.BiliPaiPredictiveBackExitDirection
import com.android.purebilibili.navigation3.resolveInitialBiliPaiBackStack
import com.android.purebilibili.navigation3.toLegacyRoute
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier // 确保 Modifier 被导入
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.foundation.layout.Box // 确保 Box 被导入
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize // 确保 fillMaxSize 被导入
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.clip
import com.android.purebilibili.feature.home.components.FrostedSideBar
import com.android.purebilibili.feature.privacy.PrivacyAuthenticationReason
import com.android.purebilibili.feature.privacy.PrivacyAuthenticationRequest
import com.android.purebilibili.feature.privacy.PrivacyAuthenticationResult
import com.android.purebilibili.feature.privacy.PrivacyNavigationTarget
import com.android.purebilibili.feature.privacy.isPrivacyProtectedNavigationTarget
import com.android.purebilibili.feature.privacy.shouldRequirePrivacyAuthentication
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.util.localizedString
import com.android.purebilibili.core.ui.AppStatusPillBus

// @OptIn(ExperimentalMaterial3WindowSizeClassApi::class) (Removed)
// 转场时钟卡住多久后强制当作空闲，避免整页后台工作被永久挡掉。
private const val CARD_TRANSITION_STUCK_TIMEOUT_MS = 1_500L

@Composable
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
fun AppNavigation(
    //  小窗管理器
    miniPlayerManager: MiniPlayerManager? = null,
    //  PiP 支持参数
    //  PiP 支持参数
    isInPipMode: Boolean = false,
    pendingVideoId: String? = null,
    pendingShortcutRoute: String? = null,
    pendingNavigationRoute: String? = null,
    explicitStartupNavigation: Boolean = false,
    resolvingExternalLink: Boolean = false,
    pendingAppShortcutNavIndex: Int? = null,
    onPendingVideoIdConsumed: (String) -> Unit = {},
    onPendingShortcutRouteConsumed: (String) -> Unit = {},
    onPendingNavigationRouteConsumed: (String) -> Unit = {},
    onPendingAppShortcutNavIndexConsumed: (Int) -> Unit = {},
    initialSearchKeyword: String? = null,
    onInitialSearchKeywordConsumed: (String) -> Unit = {},
    onVideoDetailEnter: () -> Unit = {},
    onVideoDetailExit: () -> Unit = {},
    onAudioModeEnter: () -> Unit = {},
    onAudioModeExit: () -> Unit = {},
    onSurfaceViewPlaybackRouteChanged: (Boolean) -> Unit = {},
    onPrivacyAuthenticationRequired: (
        PrivacyAuthenticationRequest,
        (PrivacyAuthenticationResult) -> Unit
    ) -> Unit = { _, onResult ->
        onResult(PrivacyAuthenticationResult.Failure(localizedString(R.string.w15_priv_no_lock, "请先设置系统锁屏后再解锁隐私内容")))
    },
    mainHazeState: dev.chrisbanes.haze.HazeState? = null, //  全局 Haze 状态
    bulletinController: com.android.purebilibili.core.ui.components.AppBulletinController? = null,
    onBrandFeedbackBottomInsetChanged: (androidx.compose.ui.unit.Dp) -> Unit = {},
    entryDialogsBlocked: Boolean = false,
    initialVideoRoute: String? = null,
    videoActivityPlaybackActive: Boolean = true,
    onVideoActivityHome: (() -> Unit)? = null,
) {
    val coroutineScope = rememberCoroutineScope()
    val miniPlayerMotion = com.android.purebilibili.feature.video.ui.overlay.LocalVideoMiniPlayerMotion.current
    val videoDetailViewModelOwners = remember {
        mutableMapOf<BiliPaiNavKey.VideoDetail, ViewModelStoreOwner>()
    }
    
    // 单一首页视觉配置源：减少根导航层多路 DataStore 收集导致的全局重组。
    val context = androidx.compose.ui.platform.LocalContext.current
    val hostActivity = context.findActivity() as androidx.activity.ComponentActivity
    val statusBarScrollToTopEnabled = remember { isXiaomiHyperIslandDevice() } && !LocalAppGlassMenuActive.current
    var officialVideoChildActive by rememberSaveable { mutableStateOf(false) }
    val hostWindowFocused = androidx.compose.ui.platform.LocalWindowInfo.current.isWindowFocused
    val navigationWindowLifecycleOwner = LocalLifecycleOwner.current
    val navigationWindowLifecycle by navigationWindowLifecycleOwner.lifecycle.currentStateAsState()
    // Activity 之间的转场保留 STARTED 时仍露出的来源窗口，停止后暂停图片与采样。
    val navigationWindowVisible = navigationWindowLifecycle.isAtLeast(Lifecycle.State.STARTED)
    val hostWindowResumed = navigationWindowLifecycle.isAtLeast(Lifecycle.State.RESUMED)
    LaunchedEffect(hostWindowFocused) {
        if (hostWindowFocused) officialVideoChildActive = false
    }
    DisposableEffect(navigationWindowLifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                officialVideoChildActive = false
            }
        }
        navigationWindowLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { navigationWindowLifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(officialVideoChildActive, hostWindowFocused, hostWindowResumed) {
        if (shouldClearOfficialVideoChildActiveOnWindowState(
                officialVideoChildActive = officialVideoChildActive,
                hostWindowFocused = hostWindowFocused,
                hostResumed = hostWindowResumed,
            )
        ) {
            kotlinx.coroutines.delay(OFFICIAL_VIDEO_CHILD_STALE_TIMEOUT_MS)
            if (shouldClearOfficialVideoChildActiveOnWindowState(
                    officialVideoChildActive = officialVideoChildActive,
                    hostWindowFocused = hostWindowFocused,
                    hostResumed = hostWindowResumed,
                )
            ) {
                com.android.purebilibili.core.util.Logger.w(
                    "AppNavigation",
                    "officialVideoChildActive remained true while host stayed focused & resumed; resetting",
                )
                officialVideoChildActive = false
            }
        }
    }
    val homeViewModel by remember(hostActivity) {
        lazy { androidx.lifecycle.ViewModelProvider(hostActivity)[HomeViewModel::class.java] }
    }
    val videoActivityWindowVisible = if (initialVideoRoute != null) {
        // 原生 Dialog 会接管窗口焦点，但宿主页面仍可见，不能因此撤掉菜单。
        // 分屏多窗口中未获焦的一侧可能停在 STARTED 但仍可见，同样保留活跃态。
        // 动画和逐帧工作继续在各自的 rememberVisualWorkActive 门控中检查焦点。
        com.android.purebilibili.core.ui.adaptive.shouldTreatChildWindowAsVisible(
            visualWorkAllowed = com.android.purebilibili.core.ui.LocalVisualWorkAllowed.current,
            lifecycleState = navigationWindowLifecycle,
            isInMultiWindowMode = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N &&
                hostActivity.isInMultiWindowMode,
        )
    } else true
    val windowConfiguration = androidx.compose.ui.platform.LocalConfiguration.current
    val windowDensity = androidx.compose.ui.platform.LocalDensity.current
    val windowLayoutDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
    val miniPlayerChromeProfile = com.android.purebilibili.core.ui.rememberAppPlayerChromeProfile()
    androidx.compose.runtime.SideEffect {
        CardPositionManager.invalidateVideoSourceIfWindowChanged(
            screenWidth = with(windowDensity) { windowConfiguration.screenWidthDp.dp.toPx() },
            screenHeight = with(windowDensity) { windowConfiguration.screenHeightDp.dp.toPx() },
        )
    }
    val application = remember(context) { context.applicationContext as Application }
    val navigationFocusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val navigationKeyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    // 设置页共用窗口级状态，但只在真正装配设置入口时创建；普通导航不启动缓存目录扫描。
    val settingsViewModel by remember(hostActivity, application) {
        lazy {
            androidx.lifecycle.ViewModelProvider(
                hostActivity, SettingsViewModelFactory(application),
            )[SettingsViewModel::class.java]
        }
    }
    val resolvedPrivacyAuthenticationEnabled by remember(context) {
        SettingsManager.getPrivacyContentAuthenticationEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = null)
    val privacyAuthenticationEnabled = resolvedPrivacyAuthenticationEnabled == true
    var privacySessionUnlocked by remember { mutableStateOf(false) }
    val privacyLifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(privacyLifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) {
                privacySessionUnlocked = false
            }
        }
        privacyLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { privacyLifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(privacyAuthenticationEnabled) {
        if (!privacyAuthenticationEnabled) {
            privacySessionUnlocked = false
        }
    }
    val uriHandler = LocalUriHandler.current
    // Resolve once before mounting navigation chrome. A default settings object can
    // otherwise publish the wrong glass tuning for the first frame after cold start.
    val resolvedHomeSettings by remember(context) { SettingsManager.getHomeSettings(context) }
        .collectAsStateWithLifecycle<com.android.purebilibili.core.store.HomeSettings?>(
            initialValue = null,
            context = kotlin.coroutines.EmptyCoroutineContext,
        )
    // 由宿主持有标签配置，底栏切回首页时首帧直接复用当前真实值。
    val resolvedHomeTopTabSettings by remember(context) { SettingsManager.getHomeTopTabSettings(context) }
        .collectAsStateWithLifecycle<com.android.purebilibili.core.store.HomeTopTabSettings?>(
            initialValue = null,
            context = kotlin.coroutines.EmptyCoroutineContext,
        )
    val homeTopTabSettings = resolvedHomeTopTabSettings ?: return
    val homeSettings = resolvedHomeSettings ?: return
    val uiSkinState by rememberUiSkinState(context)
    val skinAwareHomeSettings = remember(homeSettings, uiSkinState) {
        com.android.purebilibili.core.plugin.skin.resolveUiSkinHomeSettings(
            homeSettings = homeSettings,
            uiSkinState = uiSkinState,
        )
    }
    val effectiveHomeSettings = remember(skinAwareHomeSettings) {
        resolveEffectiveHomeSettings(
            homeSettings = skinAwareHomeSettings,
        )
    }
    val liquidGlassRenderConfig = remember(
        skinAwareHomeSettings.liquidGlassProgress,
        skinAwareHomeSettings.liquidGlassAdvancedSettings,
        skinAwareHomeSettings.liquidGlassReadabilityMode,
        skinAwareHomeSettings.bottomBarLiquidGlassPreset,
        skinAwareHomeSettings.navigationIconCrossScaleEnabled,
    ) {
        LiquidGlassRenderConfig(
            tuning = resolveLiquidGlassTuning(
                progress = skinAwareHomeSettings.liquidGlassProgress,
                advancedSettings = skinAwareHomeSettings.liquidGlassAdvancedSettings,
                readabilityMode = skinAwareHomeSettings.liquidGlassReadabilityMode,
            ),
            preset = skinAwareHomeSettings.bottomBarLiquidGlassPreset,
            navigationIconCrossScaleEnabled = skinAwareHomeSettings.navigationIconCrossScaleEnabled,
        )
    }
    val bottomBarUiSkinDecoration = rememberBottomBarUiSkinDecoration(uiSkinState)
    val homeUiSkinDecoration = rememberHomeUiSkinDecoration(uiSkinState)
    val dynamicPublishSkinDecoration = rememberDynamicPublishSkinDecoration(uiSkinState)
    val appearance = remember(skinAwareHomeSettings) {
        resolveAppNavigationAppearance(
            homeSettings = skinAwareHomeSettings,
        )
    }
    // 仅在系统窗口接手时播放卡片转场，其余入口沿用普通页面转场。
    val cardTransitionEnabled = false
    val videoTransitionRealtimeBlurEnabled by remember(context) {
        SettingsManager.getVideoTransitionRealtimeBlurEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    val isBottomBarBlurEnabled = appearance.bottomBarBlurEnabled
    val bottomBarLabelMode = appearance.bottomBarLabelMode
    val isBottomBarFloating = appearance.bottomBarFloating
    val showUpBadges by remember(context) { SettingsManager.getHomeUpBadgesVisible(context) }
        .collectAsStateWithLifecycle(initialValue = false)
    val showUpAvatars by remember(context) { SettingsManager.getHomeUpAvatarsVisible(context) }
        .collectAsStateWithLifecycle(initialValue = false)
    val bottomBarSearchPanelEnabled by remember(context) {
        SettingsManager.getBottomBarSearchPanelEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = false)

    // 🔒 [防抖] 全局导航防抖机制 - 防止快速点击导致页面重复加载
    val lastNavigationTime = androidx.compose.runtime.remember { androidx.compose.runtime.mutableLongStateOf(0L) }
    val canNavigate: (Boolean) -> Boolean = { bypassDebounce ->
        val currentTime = System.currentTimeMillis()
        val canNav = canProceedWithNavigation(
            currentTimeMillis = currentTime,
            lastNavigationTimeMillis = lastNavigationTime.longValue,
            debounceWindowMillis = 300L,
            bypassDebounce = bypassDebounce
        )
        if (canNav) {
            lastNavigationTime.longValue = currentTime
            CardPositionManager.recordNavigationDebounceGrant(currentTime)
        }
        canNav
    }
    var inAppSearchKeyword by remember { mutableStateOf<String?>(null) }
    var searchEntryMotionSource by remember { mutableStateOf(SearchEntryMotionSource.NONE) }
    var searchEntryMotionKey by remember { mutableIntStateOf(0) }
    var bottomBarSearchLaunchKey by remember { mutableIntStateOf(0) }
    val navigation3ReturnSessionState = remember { mutableStateOf(BiliPaiReturnSessionState()) }
    var navigation3ReturnSession by navigation3ReturnSessionState
    val videoNavigationRequests = remember {
        com.android.purebilibili.navigation3.VideoNavigationRequestTracker()
    }
    val effectiveInitialSearchKeyword = inAppSearchKeyword ?: initialSearchKeyword
    val consumeInitialSearchKeyword: (String) -> Unit = { consumedKeyword ->
        if (inAppSearchKeyword == consumedKeyword) {
            inAppSearchKeyword = null
        } else {
            onInitialSearchKeywordConsumed(consumedKeyword)
        }
    }
    // Read the persisted order before mounting the pager: page 0 is the user's first tab.
    val navigationSettingsFlow = remember(context) {
        kotlinx.coroutines.flow.flow<AppNavigationSettings?> {
            NavigationSettingsStore.ensureListenVideoBottomTabMigration(context)
            SettingsManager.getAppNavigationSettings(context).collect { emit(it) }
        }
    }
    val resolvedAppNavigationSettings by navigationSettingsFlow
        .collectAsStateWithLifecycle(initialValue = null)
    val appNavigationSettings = resolvedAppNavigationSettings ?: return
    val applyPortraitStartupPreference = !explicitStartupNavigation && initialVideoRoute == null
    val cachedPortraitStartupRoute = remember(context, applyPortraitStartupPreference) {
        if (applyPortraitStartupPreference) SettingsManager.getCachedLaunchToPortraitFeedOnStartup(context)
        else false
    }
    val resolvedPortraitStartupRoute by produceState<Boolean?>(
        initialValue = cachedPortraitStartupRoute,
        key1 = context,
        key2 = applyPortraitStartupPreference,
    ) {
        if (value == null) {
            value = try {
                SettingsManager.resolveLaunchToPortraitFeedOnStartup(context)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                false
            }
        }
    }
    // 缓存缺失时等待 DataStore 首值；先用 false 建栈会让恢复备份后的本次启动进错首页。
    val launchToPortraitFeedOnStartupAtInit = resolvedPortraitStartupRoute ?: return

    // 直播、番剧等非视频独立窗口按显式入口处理，不恢复内存终止快照。
    val windowInitialKey = initialVideoRoute?.let(::legacyRouteToBiliPaiNavKey)
    val isChildWindow = initialVideoRoute != null
    val systemWindowEntry = windowInitialKey?.takeIf {
        (hostActivity as? com.android.purebilibili.feature.video.VideoActivity)?.hasOfficialCardSession == true
    }
    val nonVideoWindowEntry = windowInitialKey != null && windowInitialKey !is BiliPaiNavKey.VideoDetail
    val hasPendingExternalNavigation = resolvingExternalLink || pendingVideoId != null ||
        pendingShortcutRoute != null || pendingNavigationRoute != null || initialSearchKeyword != null
    val memoryRecovery = com.android.purebilibili.navigation3.rememberFairMemoryNavigationRecovery(
        context = context,
        explicitEntry = explicitStartupNavigation || hasPendingExternalNavigation || nonVideoWindowEntry,
        expectedVideoBvid = (windowInitialKey as? BiliPaiNavKey.VideoDetail)?.bvid,
    ) ?: return
    val recoveredNavigation = memoryRecovery.snapshot?.navigation

    val videoSharedTransitionSpeedSettings = remember(homeSettings.cardTransitionMotionConfig) {
        VideoSharedTransitionSpeedSettings.fromMotionConfig(homeSettings.cardTransitionMotionConfig)
    }
    val windowSizeClass = LocalWindowSizeClass.current
    val appWindowAdaptiveInfo = LocalAppWindowAdaptiveInfo.current
    val videoTransitionAdaptiveInfo = remember(windowSizeClass, appWindowAdaptiveInfo) {
        VideoTransitionAdaptiveInfo(
            widthSizeClass = windowSizeClass.widthSizeClass,
            foldPosture = appWindowAdaptiveInfo.posture.toAdaptiveFoldPosture(),
        )
    }
    val videoSharedTransitionDurationMillis = remember(videoSharedTransitionSpeedSettings, videoTransitionAdaptiveInfo) {
        resolveVideoSharedTransitionDurationMillis(videoSharedTransitionSpeedSettings, videoTransitionAdaptiveInfo)
    }
    val videoCardTransitionClock = rememberVideoCardTransitionClock()
    val systemReduceMotion = rememberSystemReduceMotion()
    val playbackHandoffMotionAllowed = !systemReduceMotion &&
        com.android.purebilibili.core.ui.LocalAppThemeConfig.current.uiEntranceAnimationEnabled
    val miniPlayerMotionEnabled = hostWindowFocused && hostWindowResumed && !isInPipMode &&
        playbackHandoffMotionAllowed
    val latestSystemNowPlayingReturnAllowed by rememberUpdatedState(
        playbackHandoffMotionAllowed && appearance.cardTransitionEnabled && !isInPipMode,
    )
    val sharedVideoCardTransitionEnabled = appearance.cardTransitionEnabled && !systemReduceMotion
    // 保留页面的点击回调也在点击时读取当前方式。
    val systemCardTransitionMethod by rememberUpdatedState(homeSettings.cardTransitionMethod)
    val sharedContainerFallbackEnabled by rememberUpdatedState(
        sharedVideoCardTransitionEnabled && (
            homeSettings.cardTransitionMethod == com.android.purebilibili.core.store.CardTransitionMethod.AUTO ||
                homeSettings.cardTransitionMethod == com.android.purebilibili.core.store.CardTransitionMethod.ANDROID_SHARED
            ),
    )
    // 听视频小横条与导航树共用同一份共享容器来源，底栏不在 NavDisplay 条目作用域内。
    val navigationSharedSources = remember { SettingsSharedContainerSources(allowPartial = true) }
    val settingsSharedLayoutEnabled = !systemReduceMotion &&
        (appNavigationSettings.settingsContainerMorphEnabled || sharedContainerFallbackEnabled)
    val systemCardTransitionEnabled by rememberUpdatedState(
        sharedVideoCardTransitionEnabled &&
            homeSettings.cardTransitionMethod != com.android.purebilibili.core.store.CardTransitionMethod.ANDROID_SHARED &&
            homeSettings.cardTransitionMethod != com.android.purebilibili.core.store.CardTransitionMethod.STANDARD,
    )
    androidx.compose.runtime.SideEffect {
        // The method preference selects new launches. An existing system window keeps its return path.
        (hostActivity as? com.android.purebilibili.feature.video.VideoActivity)
            ?.updateOfficialReturnMotion(sharedVideoCardTransitionEnabled, videoTransitionRealtimeBlurEnabled)
    }
    val videoCardSourceTrackingEnabled = sharedVideoCardTransitionEnabled
    val effectiveVideoCardTransitionDurationMillis = if (systemReduceMotion) {
        VideoCardTransitionVisualTimeline.REDUCED_MOTION_DURATION_MILLIS
    } else {
        videoSharedTransitionDurationMillis
    }
    val linkPreviewEnabled by remember(context) { SettingsManager.getLinkPreviewEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = false)
    val linkPreviewScope by remember(context) { SettingsManager.getLinkPreviewScope(context) }
        .collectAsStateWithLifecycle(initialValue = SettingsManager.LinkPreviewScope.ALL_PUBLIC)
    val linkPreviewLoadMode by remember(context) { SettingsManager.getLinkPreviewLoadMode(context) }
        .collectAsStateWithLifecycle(initialValue = SettingsManager.LinkPreviewLoadMode.AUTO)
    val linkPreviewConfig = remember(linkPreviewEnabled, linkPreviewScope, linkPreviewLoadMode) {
        com.android.purebilibili.feature.web.LinkPreviewConfig(
            enabled = linkPreviewEnabled,
            scope = linkPreviewScope,
            loadMode = linkPreviewLoadMode,
        )
    }
    val searchAutocompleteEnabled by remember(context) { SettingsManager.getSearchAutocompleteEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    val homeCoverViewport = remember { HomeCoverViewport() }
    CompositionLocalProvider(
            LocalHomeCoverViewport provides homeCoverViewport,
            LocalVideoSharedTransitionSpeedSettings provides videoSharedTransitionSpeedSettings,
            com.android.purebilibili.feature.web.LocalLinkPreviewEnabled provides linkPreviewEnabled,
            com.android.purebilibili.feature.web.LocalLinkPreviewConfig provides linkPreviewConfig,
            LocalVideoTransitionAdaptiveInfo provides videoTransitionAdaptiveInfo,
            LocalLiquidGlassRenderConfig provides liquidGlassRenderConfig,
            com.android.purebilibili.feature.home.components.cards.LocalHomeCardDynamicTintEnabled provides
                effectiveHomeSettings.homeCardDynamicTintEnabled,
            com.android.purebilibili.feature.home.components.cards.LocalHomeCardFixedBlurEnabled provides
                effectiveHomeSettings.homeCardFixedBlurEnabled,
            com.android.purebilibili.feature.home.components.cards.LocalHomeCardFrostedGlassEnabled provides
                effectiveHomeSettings.homeCardFrostedGlassEnabled,
            com.android.purebilibili.core.plugin.skin.LocalUiSkinState provides uiSkinState,
        ) {
        // [新增] 全局底栏状态管理
        val initialNavigationBackStack = remember(
            launchToPortraitFeedOnStartupAtInit,
            initialVideoRoute,
            recoveredNavigation,
        ) {
            if (recoveredNavigation != null) {
                val savedStack = recoveredNavigation.backStack
                if (initialVideoRoute == null && savedStack.first() != BiliPaiNavKey.MainHost) {
                    listOf(BiliPaiNavKey.MainHost) + savedStack
                } else savedStack
            } else if (initialVideoRoute != null) {
                listOf(legacyRouteToBiliPaiNavKey(initialVideoRoute))
            } else {
                resolveInitialBiliPaiBackStack(
                    openPortraitFeedOnStartup = launchToPortraitFeedOnStartupAtInit
                )
            }
        }
        val navigation3BackStack = key(memoryRecovery.snapshot?.savedAtMs) {
            rememberBiliPaiNavBackStack(initialNavigationBackStack)
        }
        val navigation3SaveableStateHolder = key(memoryRecovery.snapshot?.savedAtMs) {
            rememberSaveableStateHolder()
        }
        androidx.compose.runtime.SideEffect {
            (hostActivity as? com.android.purebilibili.feature.video.VideoActivity)?.let { activity ->
                activity.updateOfficialCardReturnAtRoot(
                    atRoot = initialVideoRoute != null && navigation3BackStack.size == 1,
                    hasPlaybackDestination = activity is NavigationCardActivity &&
                        navigation3BackStack.any { it.isPlaybackWindowKey() },
                )
            }
        }
        fun replaceNavigation3BackStack(keys: List<BiliPaiNavKey>) {
            val replacementStack = keys.ifEmpty { listOf(BiliPaiNavKey.MainHost) }
            if (navigation3BackStack.toList() == replacementStack) return
            if (replacementStack.size < navigation3BackStack.size) {
                // 返回上一页后立即释放入场防抖窗口，避免反复打开/关闭首页卡片时再次点击被误吞。
                lastNavigationTime.longValue = 0L
                CardPositionManager.clearNavigationDebounceGrant()
            }
            videoNavigationRequests.invalidate()
            val removedStateKeys = resolveRemovedNavigation3SaveableStateKeys(
                currentStack = navigation3BackStack,
                replacementStack = replacementStack,
            )
            // NavDisplay rejects an empty stack. clear()+addAll() as two observable writes can
            // expose an empty intermediate frame when a bottom-tab switch races recomposition.
            Snapshot.withMutableSnapshot {
                navigation3BackStack.clear()
                navigation3BackStack.addAll(replacementStack)
            }
            // SaveableStateHolder intentionally retains disposed providers. Media detail keys are
            // session-scoped, so without explicit eviction every watched video remains in the
            // Activity saved-state Bundle and eventually causes TransactionTooLargeException.
            removedStateKeys.forEach(navigation3SaveableStateHolder::removeState)
        }
        val navigation3ProgrammaticBackDispatcher = remember {
            BiliPaiProgrammaticBackDispatcher()
        }
        var predictiveBackCancelRecovery by remember {
            mutableStateOf<Pair<BiliPaiNavKey?, Int>>(null to 0)
        }
        var accountSessionRefreshGeneration by rememberSaveable { mutableIntStateOf(0) }
        val currentNavigation3Key = navigation3BackStack.lastOrNull()
        val currentRoute = currentNavigation3Key?.toLegacyRoute()
        com.android.purebilibili.feature.message.ForegroundMessageSyncHost(
            messagePageOpen = currentRoute == ScreenRoutes.Inbox.route ||
                currentRoute?.startsWith("chat/") == true ||
                currentRoute?.startsWith("message/") == true,
            enabled = !isInPipMode && !hasPendingExternalNavigation,
        )
        NavigationRouteOrientationEffect(
            currentNavigation3Key = currentNavigation3Key,
            context = context,
            onSurfaceViewPlaybackRouteChanged = onSurfaceViewPlaybackRouteChanged,
        )

        val navWallpaperState = rememberAppNavigationWallpaperState(
            context = context,
            isTablet = windowSizeClass.isTablet,
            effectiveHomeSettings = effectiveHomeSettings,
            videoCardTransitionClock = videoCardTransitionClock,
        )
        val homeWallpaperSelection = navWallpaperState.homeWallpaperSelection
        val configuredHomeWallpaperUri = navWallpaperState.configuredHomeWallpaperUri
        val wallpaperPlaybackCoordinator = navWallpaperState.wallpaperPlaybackCoordinator
        val splashWallpaperUri = navWallpaperState.splashWallpaperUri
        val globalHomeWallpaperUri = navWallpaperState.globalHomeWallpaperUri
        val backgroundColor = navWallpaperState.backgroundColor
        val wallpaperIsStatic = navWallpaperState.wallpaperIsStatic
        val wallpaperTransform = navWallpaperState.wallpaperTransform
        val wallpaperEffectsEnabled = navWallpaperState.wallpaperEffectsEnabled
        val wallpaperViewport = navWallpaperState.wallpaperViewport
        val deferGlobalWallpaperPalette = navWallpaperState.deferGlobalWallpaperPalette
        val foregroundSettling = navWallpaperState.foregroundSettling
        val wallpaperPalette = navWallpaperState.wallpaperPalette
        val isLightBackground = navWallpaperState.isLightBackground
        val isDataSaverActiveForGlobalWallpaper = navWallpaperState.isDataSaverActiveForGlobalWallpaper
        val activeVideoPlaybackIdentities = remember { mutableMapOf<Long, Pair<String, Long>>() }
        NavigationVideoRouteExitEffect(
            currentNavigation3Key = currentNavigation3Key,
            currentRoute = currentRoute,
            navigation3BackStack = navigation3BackStack,
            miniPlayerManager = miniPlayerManager,
            resolveExpectedBvid = { key ->
                resolveVideoDetailKeyForPlaybackExit(key, activeVideoPlaybackIdentities).bvid
            },
        )

        var navigationHostOriginInRoot by remember { mutableStateOf(Offset.Zero) }
        var sidebarAccountSwitcherVisible by rememberSaveable { mutableStateOf(false) }
        var sidebarAccountSessionGeneration by remember { mutableIntStateOf(0) }
        val sidebarAccountSnapshot by produceState<com.android.purebilibili.core.store.AccountSessionSnapshot?>(
            initialValue = null,
            key1 = context,
            key2 = accountSessionRefreshGeneration,
            key3 = sidebarAccountSessionGeneration,
        ) {
            value = withContext(Dispatchers.IO) {
                AccountSessionStore.readSnapshot(context)
            }
        }
        val sidebarAccounts = sidebarAccountSnapshot?.accounts.orEmpty()
        val sidebarActiveAccountMid = sidebarAccountSnapshot?.activeAccountMid
        val sidebarPlaybackAccountMid = sidebarAccountSnapshot?.playbackAccountMid
        val playerInteractionSettings by remember(context) { SettingsManager.getPlayerInteractionSettings(context) }
            .collectAsStateWithLifecycle(
                initialValue = com.android.purebilibili.core.store.PlayerInteractionSettings(),
                context = kotlin.coroutines.EmptyCoroutineContext
            )
        val bottomBarVisibilityMode = appNavigationSettings.bottomBarVisibilityMode
        // 玻璃、MD3 与 Miuix 共用优先级：整栏隐藏时不再响应 Dock 下滑收缩。
        val bottomBarHomeSettings = remember(effectiveHomeSettings, bottomBarVisibilityMode) {
            resolveBottomBarScrollSettings(effectiveHomeSettings, bottomBarVisibilityMode)
        }
        val orderedVisibleTabIds = appNavigationSettings.orderedVisibleTabIds
        val visibleBottomBarItems = remember(orderedVisibleTabIds) {
            resolveVisibleBottomBarItems(orderedVisibleTabIds)
        }
        val isSearchInBottomBar = bottomBarHomeSettings.isBottomBarSearchEnabled &&
            bottomBarHomeSettings.bottomBarSearchInsideDock
        val isBottomBarSearchSelected = isSearchInBottomBar &&
            currentNavigation3Key is BiliPaiNavKey.Search
        val visibleBottomBarRoutes = remember(visibleBottomBarItems, isSearchInBottomBar) {
            buildSet {
                visibleBottomBarItems.forEach { add(it.route) }
                if (isSearchInBottomBar) {
                    add(ScreenRoutes.Search.route)
                }
            }
        }
        val mainBottomPagerState = key(memoryRecovery.snapshot?.savedAtMs) {
            rememberMainBottomPagerState(
                pageCount = visibleBottomBarItems.size,
                initialPage = resolveBottomBarInitialPage(
                    recoveredBottomRoute = recoveredNavigation?.bottomRoute,
                    windowInitialRoute = windowInitialKey?.toLegacyRoute(),
                    visibleItems = visibleBottomBarItems,
                    startupBottomRoute = resolveStartupBottomTabRoute(
                        appNavigationSettings.startupBottomTabId
                    ),
                ),
                reduceMotion = systemReduceMotion,
            )
        }
        fun switchMainBottomPagerPage(page: Int) {
            if (mainBottomPagerState.selectedPage != page) videoNavigationRequests.invalidate()
            mainBottomPagerState.switchToPage(page)
        }
        fun snapMainBottomPagerPage(page: Int) {
            if (mainBottomPagerState.selectedPage != page) videoNavigationRequests.invalidate()
            mainBottomPagerState.snapToPage(page)
        }
        RegisterBottomPagerFairMemoryState(
            activity = hostActivity,
            backStack = navigation3BackStack,
            visibleBottomBarItems = visibleBottomBarItems,
            mainBottomPagerState = mainBottomPagerState,
        )
        val bottomPagerDraggingProvider = remember { { false } }
        val bottomPagerSaveableStateHolder = key(memoryRecovery.snapshot?.savedAtMs) {
            rememberSaveableStateHolder()
        }
        LaunchedEffect(visibleBottomBarItems, mainBottomPagerState.selectedPage) {
            val lastPage = visibleBottomBarItems.lastIndex
            if (lastPage >= 0 && mainBottomPagerState.selectedPage > lastPage) {
                switchMainBottomPagerPage(lastPage)
            }
        }
        val currentBottomNavItem = remember(
            mainBottomPagerState.selectedPage,
            visibleBottomBarItems
        ) {
            resolveBottomPagerItemForPage(
                page = mainBottomPagerState.selectedPage,
                visibleItems = visibleBottomBarItems
            )
        }
        var homeHeaderReturn by remember { mutableStateOf<HomeHeaderReturn?>(null) }
        var inAppProfileAvatarEntrance by remember { mutableStateOf<ProfileAvatarEntrance?>(null) }
        val profileEntrySelected = currentNavigation3Key == BiliPaiNavKey.Profile ||
            (currentNavigation3Key == BiliPaiNavKey.MainHost && currentBottomNavItem == BottomNavItem.PROFILE)
        LaunchedEffect(profileEntrySelected, inAppProfileAvatarEntrance) {
            if (!profileEntrySelected) inAppProfileAvatarEntrance = null
        }
        // A new tab visit is distinct even if the history pager page was uncomposed
        // while away. Playback navigation leaves the selected tab and this identity intact.
        val historyBrowsingSessionKey = remember(currentBottomNavItem) { Any() }
        val exposeGlobalHomeWallpaperChrome = if (
            currentNavigation3Key != null && currentNavigation3Key != BiliPaiNavKey.MainHost
        ) {
            shouldExposeGlobalHomeWallpaperChrome(
                effectScope = effectiveHomeSettings.homeWallpaperEffectScope,
                hasWallpaperUri = globalHomeWallpaperUri.isNotBlank(),
                key = currentNavigation3Key,
            )
        } else {
            shouldExposeGlobalHomeWallpaperChrome(
                effectScope = effectiveHomeSettings.homeWallpaperEffectScope,
                hasWallpaperUri = globalHomeWallpaperUri.isNotBlank(),
                currentRoute = currentRoute,
                mainHostTabRoute = currentBottomNavItem.route,
            )
        }
        val globalWallpaperEnabled = effectiveHomeSettings.homeWallpaperEffectScope.usesRootWallpaper &&
            effectiveHomeSettings.homeWallpaperEffectMode !=
            com.android.purebilibili.core.store.HomeWallpaperEffectMode.OFF &&
            globalHomeWallpaperUri.isNotBlank()
        val sharedStaticWallpaper = globalWallpaperEnabled && wallpaperIsStatic
        val globalWallpaperSource = if (sharedStaticWallpaper) {
            key(
                globalHomeWallpaperUri,
                effectiveHomeSettings.homeWallpaperEffectMode,
                effectiveHomeSettings.homeWallpaperCustomBlurDp,
                effectiveHomeSettings.homeWallpaperDimPercent,
                wallpaperTransform,
                backgroundColor,
                wallpaperViewport.value.width,
                wallpaperViewport.value.height,
            ) {
                // LayerBackdrop retains its recorded source between page switches. Recreate
                // that source when the app viewport changes (rotation / fold / window resize)
                // so destinations never replay a layer recorded at the previous orientation.
                // 静态壁纸固定视口边界，开启离屏光栅化可将模糊与 4 层遮罩合成为单张纹理供后续帧复用。
                com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource(
                    recordingEnabled = com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed.current &&
                        navigationWindowVisible,
                    rasterizeContent = true,
                )
            }
        } else null
        val renderRootWallpaper = shouldRenderRootHomeWallpaperMedia(
            globalWallpaperEnabled = globalWallpaperEnabled,
            isStaticWallpaper = wallpaperIsStatic,
            activeRouteUsesWallpaper = exposeGlobalHomeWallpaperChrome,
        )
        val globalHomeWallpaperAppearance = remember(
            globalHomeWallpaperUri,
            effectiveHomeSettings.homeWallpaperEffectMode,
            effectiveHomeSettings.homeWallpaperCustomBlurDp,
            effectiveHomeSettings.homeWallpaperDimPercent,
            renderRootWallpaper,
            isLightBackground,
            isDataSaverActiveForGlobalWallpaper
        ) {
            resolveHomeWallpaperBackdropAppearance(
                hasWallpaper = renderRootWallpaper && globalHomeWallpaperUri.isNotBlank(),
                effectMode = effectiveHomeSettings.homeWallpaperEffectMode,
                isDarkTheme = !isLightBackground,
                isDataSaverActive = isDataSaverActiveForGlobalWallpaper,
                customBlurRadiusDp = effectiveHomeSettings.homeWallpaperCustomBlurDp,
                customDimPercent = effectiveHomeSettings.homeWallpaperDimPercent,
            )
        }
        val aboutEntry = currentNavigation3Key as? BiliPaiNavKey.SettingsCategory
        val customAboutCoversWallpaper = !wallpaperIsStatic && exposeGlobalHomeWallpaperChrome &&
            aboutEntry != null && canonicalSettingsRootCategory(aboutEntry.category) == SettingsRootCategory.SYSTEM_ABOUT &&
            LocalAppUiStyle.current == AppUiStyle.MIUIX && !settingsHasPersistentPanes()
        val opaqueVideoChildCoversWallpaper = !wallpaperIsStatic && exposeGlobalHomeWallpaperChrome &&
            currentNavigation3Key != null && shouldUseOpaqueVideoChildBackground(currentNavigation3Key, navigation3BackStack)
        val bottomBarItemColors = appNavigationSettings.bottomBarItemColors
        val bottomBarItemLabels = appNavigationSettings.bottomBarItemLabels

        val phoneDockPlacement = resolveDockPlacementForLayout(
            windowSizeClass = windowSizeClass,
            foldPosture = appWindowAdaptiveInfo.posture,
            requestedPlacement = appNavigationSettings.phoneDockPlacement,
        )
        val useSideNavigation = shouldUseSidebarNavigationForLayout(
            windowSizeClass = windowSizeClass,
            tabletUseSidebar = appNavigationSettings.tabletUseSidebar,
            foldPosture = appWindowAdaptiveInfo.posture,
            dockPlacement = phoneDockPlacement,
        )
        val verticalDockSpace = remember(phoneDockPlacement, bottomBarLabelMode, useSideNavigation) {
            if (phoneDockPlacement == PhoneDockPlacement.Horizontal || useSideNavigation) null
            else VerticalPhoneDockSpace(phoneDockPlacement, resolveVerticalPhoneDockWidth(bottomBarLabelMode))
        }
        val usesFloatingDock = isBottomBarFloating || phoneDockPlacement != PhoneDockPlacement.Horizontal
        // 独立听视频横条按实际内容区定位，随侧栏展开、收起与窗口变化重新测量。
        // 宽度仅在测量阶段读取，玻璃、MD3 与 Miuix 共用相同的避让边界。
        var navigationContentWidthPx by remember { mutableIntStateOf(0) }
        val companionState = rememberAppNavigationCompanionPaneState(
            context = context,
            windowDensity = windowDensity,
            navigationContentWidthPx = navigationContentWidthPx,
            windowSizeClass = windowSizeClass,
            appWindowAdaptiveInfo = appWindowAdaptiveInfo,
            currentNavigation3Key = currentNavigation3Key,
            homeViewModel = homeViewModel,
            navigation3BackStack = navigation3BackStack,
            mainBottomPagerState = mainBottomPagerState,
            visibleBottomBarItems = visibleBottomBarItems,
            officialVideoChildActive = officialVideoChildActive,
        )
        var companionVideoDetailKey by companionState.companionVideoDetailKeyState
        var companionPlaybackIdentity by companionState.companionPlaybackIdentityState
        var companionSourceKey by companionState.companionSourceKeyState
        var companionImmersivePlayback by companionState.companionImmersivePlaybackState
        // 导航回调可能早于偏好加载完成就被保留，点击时与分栏关闭逻辑读取同一份状态。
        val videoCompanionEnabled by companionState.videoCompanionEnabledState
        val companionContentWidth = companionState.companionContentWidth
        val companionPaneState = companionState.companionPaneState
        val companionSessionVisible = companionState.companionSessionVisible
        val returnHomeFromVideoChain = companionState.returnHomeFromVideoChain
        fun shouldReplaceVideoChain(): Boolean = returnHomeFromVideoChain &&
            (navigation3BackStack.lastOrNull() is BiliPaiNavKey.VideoDetail ||
                companionVideoDetailKey != null && navigation3BackStack.lastOrNull() == companionSourceKey)
        val companionCanSplit = companionState.companionCanSplit
        val companionVisibleMode = companionState.companionVisibleMode
        val companionVideoDetailVisible = companionState.companionVideoDetailVisible
        val companionVideoFillsWindow = companionState.companionVideoFillsWindow
        val feedPaneVisible = companionState.feedPaneVisible
        val companionPaneWidth = companionState.companionPaneWidth
        val useCompanionFeedWidth = companionState.useCompanionFeedWidth
        val companionFeedWidth = companionState.companionFeedWidth
        val sourcePaneWindowSizeClass = companionState.sourcePaneWindowSizeClass
        val sourcePaneAdaptiveInfo = companionState.sourcePaneAdaptiveInfo
        // 由所有入口共用的底栏内部显隐状态。进视频前先置为隐藏，避免返回到主入口后再补一次隐藏动画。
        var isBottomBarVisible by remember(launchToPortraitFeedOnStartupAtInit) {
            mutableStateOf(!launchToPortraitFeedOnStartupAtInit)
        }
        // [修复] 平板模式下(宽度>=600dp)，进入设置页(Settings.route)时隐藏底栏
        // 因为平板设置页使用 SplitLayout，已经有自己的内部导航结构，不需要底栏
        val isTabletLayout = windowSizeClass.isTablet
        val navMotionSpec = remember(isTabletLayout, cardTransitionEnabled) {
            resolveAppNavigationMotionSpec(
                isTabletLayout = isTabletLayout,
                cardTransitionEnabled = cardTransitionEnabled
            )
        }
        fun markVideoReturnSession(): BiliPaiReturnSessionState {
            navigation3ReturnSession = navigation3ReturnSession.markReturning(SystemClock.uptimeMillis())
            return navigation3ReturnSession
        }
        val isAtMainHostRoot = navigation3BackStack.lastOrNull() == BiliPaiNavKey.MainHost
        val bottomBarBackTargetPage = resolveBottomBarBackTargetPage(visibleBottomBarItems)
        val rootBottomItem = visibleBottomBarItems[bottomBarBackTargetPage]
        val systemBackAction = remember(
            isAtMainHostRoot,
            currentBottomNavItem,
            rootBottomItem,
            initialVideoRoute,
            navigation3BackStack.size,
        ) {
            if (initialVideoRoute != null && navigation3BackStack.size == 1) AppSystemBackAction.FINISH_ACTIVITY
            else resolveAppSystemBackAction(
                isAtMainHostRoot = isAtMainHostRoot,
                currentBottomItem = currentBottomNavItem,
                rootBottomItem = rootBottomItem,
            )
        }
        fun currentNavigation3SourceMetadata() = resolveBiliPaiNavSourceMetadata(
            sourceKey = navigation3ReturnSession.transitionSession?.sourceKey
                ?: navigation3ReturnSession.lastVideoSourceKey,
            sourceRoute = navigation3ReturnSession.transitionSession?.sourceRoute
                ?: navigation3ReturnSession.lastVideoSourceRoute,
            clickedBoundsRecorded = navigation3ReturnSession.transitionSession
                ?.hasUsableSourceGeometry
                ?: false,
            cardFullyVisible = navigation3ReturnSession.transitionSession
                ?.cardFullyVisible
                ?: false,
            cardSourceDirection = navigation3ReturnSession.transitionSession
                ?.cardSourceDirection
                ?: navigation3ReturnSession.lastCardSourceDirection,
            sourceCornerDp = navigation3ReturnSession.transitionSession?.sourceCornerDp,
            coverIdentity = navigation3ReturnSession.transitionSession?.coverIdentity,
            sourceBounds = navigation3ReturnSession.transitionSession?.cardBounds,
            sourceCoverBounds = navigation3ReturnSession.transitionSession?.coverBounds,
            sourceInfoBounds = navigation3ReturnSession.transitionSession?.infoBounds,
            sourceLayout = navigation3ReturnSession.transitionSession?.sourceLayout
                ?: com.android.purebilibili.core.ui.transition.VideoCardSourceLayout.COVER_ONLY,
            sourceChromeSnapshot = navigation3ReturnSession.transitionSession?.sourceChromeSnapshot,
        )
        fun refreshVideoCardReturnGeometry() {
            if (!sharedVideoCardTransitionEnabled) return
            navigation3ReturnSession = navigation3ReturnSession.copy(
                transitionSession = navigation3ReturnSession.transitionSession?.refreshedForReturn()
                    ?.copy(hostOriginInRoot = navigationHostOriginInRoot),
            )
        }
        fun captureCardSourceDirectionForSession(cardFullyVisible: Boolean): BiliPaiNavCardSourceDirection {
            return resolveBiliPaiNavCardSourceDirection(
                clickedBoundsRecorded = CardPositionManager.lastClickedCardBounds != null,
                cardFullyVisible = cardFullyVisible,
                isSingleColumnCard = CardPositionManager.isSingleColumnCard,
                normalizedCenterX = CardPositionManager.lastClickedCardCenter?.x
            )
        }
        fun captureVideoCardTransitionSession(
            bvid: String,
            source: BiliPaiVideoSource,
            coverIdentity: String?,
            useRecordedCardSource: Boolean = true,
        ): VideoCardTransitionSession {
            val anchor = if (useRecordedCardSource) {
                com.android.purebilibili.core.ui.transition.VideoCardSourceInstances.takeAnchor(bvid)
            } else null
            // 各来源使用自身实际视口裁剪，不套用首页固定顶栏高度。
            // 完整录制层可还原被视口裁切的整卡；窗口截图来源仍要求完整可见。
            val sourceLayer = CardPositionManager.nativeCardLayerForOwner(CardPositionManager.videoCardPixelOwnerFor(source.key))
            val hasCompleteSourcePixels = sourceLayer != null && !sourceLayer.isReleased &&
                sourceLayer.size.width > 1 && sourceLayer.size.height > 1
            val cardFullyVisible = anchor?.boundsInRoot() != null
            val measuredSourceBounds = anchor?.boundsInRoot(allowPartial = hasCompleteSourcePixels)
            return VideoCardTransitionSession.create(
                bvid = bvid,
                source = source,
                recordedSourceKey = CardPositionManager.lastClickedVideoSourceKey
                    .takeIf { useRecordedCardSource },
                cardBounds = measuredSourceBounds,
                coverBounds = CardPositionManager.lastClickedCoverBounds,
                infoBounds = CardPositionManager.lastClickedInfoBounds,
                sourceCornerDp = CardPositionManager.lastClickedVideoSourceCornerDp,
                cardSourceDirection = captureCardSourceDirectionForSession(cardFullyVisible),
                coverIdentity = coverIdentity,
                cardFullyVisible = cardFullyVisible,
                isSingleColumnCard = CardPositionManager.isSingleColumnCard,
                sourceLayout = CardPositionManager.lastClickedVideoSourceLayout,
                sourceChromeSnapshot = CardPositionManager.lastClickedVideoSourceChromeSnapshot,
                hostOriginInRoot = navigationHostOriginInRoot,
                sourcePixelOwner = CardPositionManager.videoCardPixelOwnerFor(source.key),
                sourceAnchor = anchor,
                hasCompleteSourcePixels = hasCompleteSourcePixels,
                visibleCovers = if (useRecordedCardSource && source.route?.substringBefore('?') == ScreenRoutes.Home.route) {
                    homeCoverViewport.snapshot()
                } else emptyList(),
            )
        }
        // Freeze the source before direction/offline lookups can suspend. A related click
        // replaces the previous home-card globals, which may be invalidated while those
        // lookups are pending; late capture then loses the first nested card morph.
        fun captureVideoCardNavigationSession(
            bvid: String,
            sourceRoute: String?,
            coverUrl: String?,
            useRecordedCardSource: Boolean,
        ): VideoCardTransitionSession {
            val matchedRoute = resolveVideoCardSourceRouteForNavigation(
                currentRoute = navigation3BackStack.lastOrNull()?.toLegacyRoute(),
                videoBvid = bvid,
                lastClickedVideoSourceKey = CardPositionManager.lastClickedVideoSourceKey,
                visibleBottomBarRoutes = visibleBottomBarRoutes,
            )
            val source = resolveBiliPaiVideoSource(
                bvid = bvid,
                explicitSourceRoute = sourceRoute ?: matchedRoute.takeIf { useRecordedCardSource },
                currentKey = navigation3BackStack.lastOrNull(),
                previousSourceRoute = navigation3ReturnSession.lastVideoSourceRoute,
            )
            return captureVideoCardTransitionSession(bvid, source, coverUrl, useRecordedCardSource)
        }
        var lastVideoDetailOpenId by remember { mutableLongStateOf(0L) }
        val preparedVideoPlayers = remember {
            mutableMapOf<Long, com.android.purebilibili.feature.video.screen.PreparedVideoEntry>()
        }
        DisposableEffect(preparedVideoPlayers) {
            onDispose {
                preparedVideoPlayers.values.forEach { it.dispose() }
                preparedVideoPlayers.clear()
            }
        }
        val retainedVideoOpenIds = navigation3BackStack.filterIsInstance<BiliPaiNavKey.VideoDetail>()
            .map { it.openId }.toSet()
        androidx.compose.runtime.SideEffect {
            val removed = preparedVideoPlayers.keys.filter { it !in retainedVideoOpenIds }
            removed.forEach { preparedVideoPlayers.remove(it)?.dispose() }
            if (activeVideoPlaybackIdentities.size > 16) {
                activeVideoPlaybackIdentities.keys.retainAll(retainedVideoOpenIds)
            }
        }
        var lastLiveAreaDetailOpenId by remember { mutableLongStateOf(0L) }
        var lastSearchOpenId by remember { mutableLongStateOf(0L) }
        fun prepareVideoPlaybackForNavigationExit(
            videoKey: BiliPaiNavKey.VideoDetail,
            targetKey: BiliPaiNavKey?,
            audioNowPlayingPrepared: Boolean = false,
        ) {
            val manager = miniPlayerManager ?: return
            val effectiveKey = resolveVideoDetailKeyForPlaybackExit(videoKey, activeVideoPlaybackIdentities)
            // Returning to a retained detail is a session replacement, not a mini/audio exit.
            if (targetKey is BiliPaiNavKey.VideoDetail) {
                manager.markLeavingByNavigation(expectedBvid = effectiveKey.bvid, forceStop = true)
                return
            }
            if (audioNowPlayingPrepared || manager.prepareAudioNowPlayingForNavigationExit(effectiveKey.bvid)) {
                manager.markLeavingByNavigation(
                    expectedBvid = effectiveKey.bvid,
                    audioNowPlayingPrepared = true,
                    deferPlaybackStop = com.android.purebilibili.feature.video.screen
                        .shouldDeferPlaybackStopForSharedLiveReturn(
                            cardTransitionEnabled = cardTransitionEnabled,
                            hasSourceRoute = !videoKey.sourceRoute.isNullOrBlank(),
                        ),
                )
                return
            }
            if (manager.shouldShowInAppMiniPlayer()) {
                manager.enterMiniMode()
            } else if (shouldMarkNavigationLeaveBeforeVideoExit(isMiniMode = manager.isMiniMode)) {
                // 卡片过渡开启时延后停播：完整进入后再返回需要 live surface 跟壳缩。
                manager.markLeavingByNavigation(
                    expectedBvid = effectiveKey.bvid,
                    deferPlaybackStop = com.android.purebilibili.feature.video.screen
                        .shouldDeferPlaybackStopForSharedLiveReturn(
                            cardTransitionEnabled = cardTransitionEnabled,
                            hasSourceRoute = !videoKey.sourceRoute.isNullOrBlank(),
                        ),
                )
            }
        }
        // 📺⌨️ 伴随面板：Expanded+ 窗口内普通横屏视频不推返回栈，feed 驻留左侧。
        // 面板内容挂在主宿主层，整卡转场时钟与返回会话零接触（P0 隔离）。
        fun currentCompanionVideoKey(): BiliPaiNavKey.VideoDetail? {
            val entry = companionVideoDetailKey ?: return null
            val (bvid, cid) = companionPlaybackIdentity ?: (entry.bvid to entry.cid)
            val manager = miniPlayerManager?.takeIf {
                it.currentBvid == bvid && (cid <= 0L || it.currentCid == cid)
            }
            return entry.copy(
                bvid = bvid,
                cid = manager?.currentCid ?: cid,
                coverUrl = manager?.currentCover ?: entry.coverUrl.takeIf { bvid == entry.bvid }.orEmpty(),
                title = manager?.currentTitle ?: entry.title.takeIf { bvid == entry.bvid }.orEmpty(),
                resumePositionMs = manager?.player?.currentPosition?.coerceAtLeast(0L)
                    ?: entry.resumePositionMs.takeIf { bvid == entry.bvid && cid == entry.cid } ?: 0L,
            )
        }
        fun startAutomaticMiniPlayerHandoff(
            targetKey: BiliPaiNavKey?,
            stillLeavingSource: () -> Boolean,
            onCommit: () -> Unit,
        ): Boolean {
            if (!miniPlayerMotionEnabled || targetKey is BiliPaiNavKey.VideoDetail) return false
            val motion = miniPlayerMotion ?: return false
            val manager = miniPlayerManager ?: return false
            val player = manager.player ?: return false
            if (manager.isMiniMode || !manager.shouldShowInAppMiniPlayer()) return false
            return motion.tryStart(
                player = player,
                canCommit = stillLeavingSource,
                onCommit = { hasMotion ->
                    if (hasMotion) {
                        if (manager.player === player && manager.shouldShowInAppMiniPlayer()) {
                            // Transfer ownership before the departing page disposes its surface.
                            manager.enterMiniMode()
                        } else {
                            motion.handoff?.let { motion.finish(it) }
                        }
                    }
                    onCommit()
                },
            )
        }

        fun canReturnToNowPlayingBar(
            videoKey: BiliPaiNavKey.VideoDetail,
            targetKey: BiliPaiNavKey,
            hasCardReturnSource: Boolean = true,
        ): Boolean {
            if (!sharedVideoCardTransitionEnabled || !miniPlayerMotionEnabled || isPlayerDestinationKey(targetKey) ||
                (windowConfiguration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE &&
                    !windowSizeClass.isTablet) ||
                com.android.purebilibili.feature.audio.screen.hasAudioNowPlayingConflictingBottomBarDestination(
                    targetKey.toLegacyRoute(),
                )
            ) return false

            val effectiveKey = resolveVideoDetailKeyForPlaybackExit(videoKey, activeVideoPlaybackIdentities)
            // 从播放条展开的会话已经有对应的返回源，继续沿用原有的一镜到底。
            val sourceSession = navigation3ReturnSession.transitionSession
            if (hasCardReturnSource && sourceSession != null && sourceSession.bvid == effectiveKey.bvid &&
                sourceSession.sourceChromeSnapshot?.isNowPlayingBar == true &&
                sourceSession.refreshedForReturn().hasUsableSourceGeometry
            ) return false
            return miniPlayerManager?.canPrepareAudioNowPlayingForNavigationExit(effectiveKey.bvid) == true
        }

        fun startNowPlayingBarHandoff(
            videoKey: BiliPaiNavKey.VideoDetail,
            targetKey: BiliPaiNavKey?,
            stillLeavingSource: () -> Boolean,
            hasCardReturnSource: Boolean = true,
            onCommit: (audioNowPlayingPrepared: Boolean) -> Unit,
        ): Boolean {
            if (targetKey == null || !canReturnToNowPlayingBar(videoKey, targetKey, hasCardReturnSource)) return false
            val motion = miniPlayerMotion ?: return false
            val manager = miniPlayerManager ?: return false
            val player = manager.player ?: return false
            val effectiveKey = resolveVideoDetailKeyForPlaybackExit(videoKey, activeVideoPlaybackIdentities)
            val landing = NowPlayingBarLanding(effectiveKey.bvid, manager.currentCid) {
                navigation3BackStack.lastOrNull() == targetKey && companionVideoDetailKey == null
            }
            return motion.tryStart(
                player = player,
                nowPlayingLanding = landing,
                canCommit = stillLeavingSource,
                onCommit = { hasMotion ->
                    val playbackMatches = manager.player === player &&
                        manager.currentBvid == landing.bvid && manager.currentCid == landing.cid
                    val prepared = if (playbackMatches) {
                        manager.prepareAudioNowPlayingForNavigationExit(effectiveKey.bvid)
                    } else false
                    if (hasMotion && !prepared) motion.handoff?.let { motion.finish(it) }
                    onCommit(prepared)
                    landing.committed = hasMotion && prepared
                },
            )
        }

        fun closeCompanionVideoDetail(
            targetKey: BiliPaiNavKey? = navigation3BackStack.lastOrNull(),
            forceStopPlayback: Boolean = false,
            audioNowPlayingPrepared: Boolean = false,
        ) {
            val key = currentCompanionVideoKey() ?: return
            if (companionPaneState.mode != CompanionPaneMode.Split) companionPaneState.restoreSplit()
            companionImmersivePlayback = false
            companionVideoDetailKey = null
            companionPlaybackIdentity = null
            companionSourceKey = null
            onVideoDetailExit()
            if (forceStopPlayback) {
                miniPlayerManager?.let { manager ->
                    manager.isNavigatingToVideo = true
                    manager.markLeavingByNavigation(expectedBvid = key.bvid, forceStop = true)
                    if (manager.isMiniMode) manager.exitMiniMode(animate = false)
                    if (targetKey !is BiliPaiNavKey.VideoDetail) {
                        manager.isNavigatingToVideo = false
                    }
                }
                if (com.android.purebilibili.feature.audio.player.AudioNowPlayingSession.active.value) {
                    com.android.purebilibili.feature.audio.player.AudioNowPlayingSession.dismiss()
                }
            } else {
                prepareVideoPlaybackForNavigationExit(key, targetKey, audioNowPlayingPrepared)
            }
        }
        fun returnFromCompanionVideoDetail() {
            val source = currentCompanionVideoKey() ?: return
            val sourceEntry = companionVideoDetailKey
            val targetKey = navigation3BackStack.lastOrNull()
            val stillLeavingSource = {
                companionVideoDetailKey == sourceEntry && navigation3BackStack.lastOrNull() == targetKey
            }
            val started = startAutomaticMiniPlayerHandoff(
                targetKey = targetKey,
                stillLeavingSource = stillLeavingSource,
                onCommit = { closeCompanionVideoDetail(targetKey) },
            ) || startNowPlayingBarHandoff(
                videoKey = source,
                targetKey = targetKey,
                stillLeavingSource = stillLeavingSource,
                hasCardReturnSource = false,
                onCommit = { prepared ->
                    closeCompanionVideoDetail(targetKey, audioNowPlayingPrepared = prepared)
                },
            )
            if (!started) closeCompanionVideoDetail(targetKey)
        }

        var companionHostSessionId by remember { mutableLongStateOf(0L) }
        fun BiliPaiNavKey.VideoDetail.usesSpecialCompanionEntryMode(): Boolean =
            startAudio || autoPortrait || directPortraitEntry || fullscreen ||
                commentRootRpid > 0L || commentTargetRpid > 0L

        fun canReuseCompanionHostFor(
            previous: BiliPaiNavKey.VideoDetail?,
            incoming: BiliPaiNavKey.VideoDetail,
        ): Boolean = com.android.purebilibili.feature.video.screen.shouldReuseCompanionVideoDetailHost(
            hasPreviousHost = previous != null,
            previousUsesSpecialEntryMode = previous?.usesSpecialCompanionEntryMode() == true,
            incomingUsesSpecialEntryMode = incoming.usesSpecialCompanionEntryMode(),
            incomingHasExplicitLinkSeek = incoming.linkStartPositionMs != null,
            incomingOpenId = incoming.openId,
        )

        fun handoffCompanionPlaybackForIncomingVideo(
            incomingBvid: String,
            incomingCid: Long,
            reusingCompanionHost: Boolean = false,
        ) {
            val previousKey = companionVideoDetailKey
            val switchingVideo = previousKey == null ||
                previousKey.bvid != incomingBvid ||
                previousKey.cid != incomingCid
            if (!switchingVideo) return
            miniPlayerManager?.let { manager ->
                manager.isNavigatingToVideo = true
                if (!reusingCompanionHost) {
                    manager.haltForeignPlaybackForIncomingVideo(incomingBvid)
                }
                if (manager.isMiniMode) manager.exitMiniMode(animate = false)
                if (!reusingCompanionHost && previousKey != null && previousKey.bvid != incomingBvid) {
                    manager.markLeavingByNavigation(expectedBvid = previousKey.bvid, forceStop = true)
                }
            }
            if (com.android.purebilibili.feature.audio.player.AudioNowPlayingSession.active.value &&
                (previousKey != null || miniPlayerManager?.currentBvid != incomingBvid)
            ) {
                com.android.purebilibili.feature.audio.player.AudioNowPlayingSession.dismiss()
            }
        }
        // 共用普通视频入口选择分栏，列表来源不再限定为首页。
        fun tryOpenCompanionVideoDetail(key: BiliPaiNavKey): Boolean {
            val originKey = navigation3BackStack.lastOrNull()
            if (key !is BiliPaiNavKey.VideoDetail || shouldReplaceVideoChain()) return false
            val candidate = key.copy(initialVertical = key.initialVertical ||
                com.android.purebilibili.data.repository.VideoRepository.getCachedVerticalFlag(key.bvid) == true)
            if (!shouldOpenVideoCompanion(
                    key = candidate,
                    origin = originKey,
                    enabled = videoCompanionEnabled,
                    window = windowSizeClass,
                    posture = appWindowAdaptiveInfo.posture,
                    shouldAvoidHinge = appWindowAdaptiveInfo.shouldAvoidHinge,
                )) return false
            videoNavigationRequests.invalidate()
            if (companionPaneState.mode != CompanionPaneMode.Split) companionPaneState.restoreSplit()
            navigationFocusManager.clearFocus()
            navigationKeyboardController?.hide()
            val resolvedIncomingKey = if (candidate.linkStartPositionMs != null) {
                val openId = maxOf(SystemClock.uptimeMillis(), lastVideoDetailOpenId + 1L)
                lastVideoDetailOpenId = openId
                candidate.copy(openId = openId)
            } else candidate
            val reuseHost = canReuseCompanionHostFor(companionVideoDetailKey, resolvedIncomingKey)
            if (!reuseHost) {
                companionHostSessionId += 1L
            }
            handoffCompanionPlaybackForIncomingVideo(
                incomingBvid = resolvedIncomingKey.bvid,
                incomingCid = resolvedIncomingKey.cid,
                reusingCompanionHost = reuseHost,
            )
            companionImmersivePlayback = false
            companionSourceKey = originKey
            companionPlaybackIdentity = resolvedIncomingKey.bvid to resolvedIncomingKey.cid
            companionVideoDetailKey = resolvedIncomingKey
            onVideoDetailEnter()
            return true
        }

        fun pushResolvedNavigation3KeyDirect(
            key: BiliPaiNavKey,
            sharedSource: VideoCardSourceAnchor? = null,
            reportTransitionMethod: Boolean = false,
        ) {
            val currentSearch = navigation3BackStack.lastOrNull() as? BiliPaiNavKey.Search
            val requestedSearchKeyword = (key as? BiliPaiNavKey.Search)?.keyword
            // Guard before allocating openId: repeated entrance taps belong to the same page.
            if (currentSearch != null && requestedSearchKeyword == currentSearch.keyword) return
            val sessionScopedKey = when (key) {
                is BiliPaiNavKey.VideoDetail -> {
                    if (key.openId > 0L) {
                        key
                    } else {
                        val nextOpenId = maxOf(
                            SystemClock.uptimeMillis(),
                            lastVideoDetailOpenId + 1L,
                        )
                        lastVideoDetailOpenId = nextOpenId
                        key.copy(openId = nextOpenId)
                    }
                }
                is BiliPaiNavKey.LiveAreaDetail -> {
                    if (key.openId > 0L) {
                        key
                    } else {
                        val nextOpenId = maxOf(
                            SystemClock.uptimeMillis(),
                            lastLiveAreaDetailOpenId + 1L,
                        )
                        lastLiveAreaDetailOpenId = nextOpenId
                        key.copy(openId = nextOpenId)
                    }
                }
                is BiliPaiNavKey.Search -> {
                    if (key.openId > 0L) {
                        key
                    } else {
                        val nextOpenId = maxOf(
                            SystemClock.uptimeMillis(),
                            lastSearchOpenId + 1L,
                        )
                        lastSearchOpenId = nextOpenId
                        key.copy(openId = nextOpenId)
                    }
                }
                else -> key
            }
            val nextStack = when (sessionScopedKey) {
                is BiliPaiNavKey.VideoDetail -> if (shouldReplaceVideoChain()) {
                    val homeIndex = visibleBottomBarItems.indexOf(BottomNavItem.HOME)
                    if (homeIndex >= 0) switchMainBottomPagerPage(homeIndex)
                    listOf(BiliPaiNavKey.MainHost, sessionScopedKey)
                } else {
                    pushBiliPaiNavKey(navigation3BackStack, sessionScopedKey)
                }
                is BiliPaiNavKey.SettingsCategory -> pushOrReplaceSettingsCategoryNavKey(
                    currentStack = navigation3BackStack,
                    key = sessionScopedKey,
                )
                else -> pushBiliPaiNavKey(
                    currentStack = navigation3BackStack,
                    key = sessionScopedKey,
                )
            }
            if (companionVideoDetailKey != null &&
                nextStack.lastOrNull() != navigation3BackStack.lastOrNull()
            ) {
                closeCompanionVideoDetail(
                    targetKey = sessionScopedKey,
                    forceStopPlayback = isPlayerDestinationKey(sessionScopedKey),
                )
            }
            if (nextStack.lastOrNull() != navigation3BackStack.lastOrNull()) {
                // openId 等会话键在此确定；来源必须绑定最终入栈的完整键。
                val sharedActivated = sharedSource?.prepareSharedFallback(sessionScopedKey) == true
                if (reportTransitionMethod && sharedVideoCardTransitionEnabled) {
                    if (sharedActivated) {
                        com.android.purebilibili.feature.video.SystemVideoCardTransition.recordAndroidSharedOpen()
                    } else {
                        com.android.purebilibili.feature.video.SystemVideoCardTransition.recordStandardOpen()
                    }
                }
            }
            replaceNavigation3BackStack(nextStack)
        }
        fun pushNavigation3KeyDirect(
            key: BiliPaiNavKey,
            sharedSource: VideoCardSourceAnchor? = null,
            reportTransitionMethod: Boolean = false,
        ) {
            if (tryOpenCompanionVideoDetail(key)) return
            pushResolvedNavigation3KeyDirect(
                com.android.purebilibili.feature.bangumi.resolveBangumiPlaybackEntry(key),
                sharedSource = sharedSource,
                reportTransitionMethod = reportTransitionMethod,
            )
        }
        fun pushNavigation3KeyWithSourceImpl(
            key: BiliPaiNavKey,
            beforeNavigation: (() -> Unit)?,
            sharedSource: VideoCardSourceAnchor?,
            reportTransitionMethod: Boolean = false,
        ) {
            val target = key.toPrivacyNavigationTarget()
            if (
                shouldRequirePrivacyAuthentication(
                    privacyAuthenticationEnabled = privacyAuthenticationEnabled,
                    privacySessionUnlocked = privacySessionUnlocked,
                    target = target
                )
            ) {
                onPrivacyAuthenticationRequired(
                    PrivacyAuthenticationRequest(PrivacyAuthenticationReason.OPEN_PRIVACY_CONTENT)
                ) { result ->
                    when (result) {
                        PrivacyAuthenticationResult.Success -> {
                            privacySessionUnlocked = true
                            beforeNavigation?.invoke()
                            pushNavigation3KeyDirect(key, sharedSource, reportTransitionMethod)
                        }
                        is PrivacyAuthenticationResult.Failure -> {
                            AppStatusPillBus.showOrToast(context, result.message)
                        }
                    }
                }
            } else {
                beforeNavigation?.invoke()
                pushNavigation3KeyDirect(key, sharedSource, reportTransitionMethod)
            }
        }
        fun pushNavigation3KeyImpl(key: BiliPaiNavKey, beforeNavigation: (() -> Unit)?) {
            pushNavigation3KeyWithSourceImpl(key, beforeNavigation, null, false)
        }
        // 页面只捕获下面的 State 容器，导航事件触发时才读取最新实现。
        // 不把当前路由、返回会话和认证状态展开到每个页面的点击 lambda 捕获中；
        // 导航状态变化不会仅因事件回调换实例就使保留页面失去跳过重组的机会。
        val latestPushNavigation3Key = rememberLatestNavigationCallback(::pushNavigation3KeyImpl)
        val latestPushNavigation3WithSource = rememberLatestNavigationCallback(::pushNavigation3KeyWithSourceImpl)
        fun createSystemNowPlayingReturnHost(): SystemNowPlayingReturnHost? {
            if (hostActivity !is com.android.purebilibili.MainActivity) return null
            val motion = miniPlayerMotion ?: return null
            val target = navigation3BackStack.lastOrNull() ?: return null
            val bottomPage = mainBottomPagerState.selectedPage
            val targetRoute = if (target == BiliPaiNavKey.MainHost) {
                visibleBottomBarItems.getOrNull(bottomPage)?.route
            } else {
                target.toLegacyRoute()
            }
            if (targetRoute == null || isPlayerDestinationKey(target) ||
                isAudioNowPlayingPlayerDestination(targetRoute) ||
                com.android.purebilibili.feature.audio.screen.hasAudioNowPlayingConflictingBottomBarDestination(targetRoute) ||
                (windowConfiguration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE &&
                    !windowSizeClass.isTablet)
            ) return null
            return SystemNowPlayingReturnHost(motion) {
                latestSystemNowPlayingReturnAllowed && companionVideoDetailKey == null &&
                    navigation3BackStack.lastOrNull() == target &&
                    (target != BiliPaiNavKey.MainHost || mainBottomPagerState.selectedPage == bottomPage)
            }
        }

        /** 直播、番剧等窗口可承接目标：系统一镜到底优先，未启动窗口时保持原窗口内导航。 */
        fun navigateToSystemCardWindowOrPushImpl(
            key: BiliPaiNavKey,
            useRecordedCardSource: Boolean,
            fallback: ((VideoCardSourceAnchor?) -> Unit)? = null,
            isCurrent: () -> Boolean = { true },
            onReturn: ((com.android.purebilibili.navigation3.SystemWindowMotionPhase) -> Unit)? = null,
            profileAvatarEntrance: ProfileAvatarEntrance? = null,
        ) {
            if (tryOpenCompanionVideoDetail(key)) return
            val resolvedKey = com.android.purebilibili.feature.bangumi.resolveBangumiPlaybackEntry(key)
            val reportTransitionMethod = resolvedKey.isPlaybackWindowKey()
            val navigationRequest = videoNavigationRequests.begin(
                navigation3BackStack, navigation3ReturnSession.sourceGeneration,
            )
            val sourcePage = mainBottomPagerState.selectedPage
            fun isNavigationCurrent(): Boolean =
                mainBottomPagerState.selectedPage == sourcePage &&
                    videoNavigationRequests.isCurrent(
                        navigationRequest, navigation3BackStack, navigation3ReturnSession.sourceGeneration,
                    ) && isCurrent()
            var sharedFallback: VideoCardSourceAnchor? = null
            fun commitInApp() {
                val anchor = sharedFallback.takeIf { sharedContainerFallbackEnabled }
                if (fallback != null) {
                    fallback(anchor)
                } else {
                    latestPushNavigation3WithSource.value(
                        resolvedKey,
                        null,
                        anchor,
                        reportTransitionMethod,
                    )
                }
            }
            val identity = com.android.purebilibili.navigation3.resolveSystemWindowCardIdentity(resolvedKey)
                ?: return commitInApp()
            val session = captureVideoCardNavigationSession(
                bvid = identity,
                sourceRoute = null,
                coverUrl = null,
                useRecordedCardSource = useRecordedCardSource,
            )
            sharedFallback = session.sourceAnchor
            // 报告已有独立 Web 窗口，先在当前导航栈完成卡片展开，避免再嵌套一个导航窗口。
            if (sharedContainerFallbackEnabled && resolvedKey is BiliPaiNavKey.Web &&
                com.android.purebilibili.feature.web.isAnnualReportUrl(resolvedKey.url)
            ) return commitInApp()
            // 隐私受保护入口不拉起独立系统窗口，但保留 sharedFallback 交由应用内鉴权后播放共享容器动画。
            if (resolvedPrivacyAuthenticationEnabled != false &&
                isPrivacyProtectedNavigationTarget(resolvedKey.toPrivacyNavigationTarget())
            ) return commitInApp()
            // 导航卡片窗口（设置、个人主页等非播放窗口）不再嵌套打开同类窗口：每层窗口
            // 复用同一套首页入口，放行会让头像等入口层层堆叠新窗口并逐级退出。播放窗口
            // 的承接不受影响，来源窗口继续走原有准入校验。
            if (hostActivity is com.android.purebilibili.navigation.NavigationCardActivity &&
                !resolvedKey.isPlaybackWindowKey()
            ) {
                return commitInApp()
            }
            val transitionMethod = systemCardTransitionMethod
            if (!com.android.purebilibili.feature.video.SystemVideoCardTransition.canAttempt(
                    systemCardTransitionEnabled, session, hostActivity, transitionMethod,
                )
            ) {
                return commitInApp()
            }
            coroutineScope.launch {
                val opened = com.android.purebilibili.feature.video.SystemVideoCardTransition.tryOpen(
                    activity = hostActivity,
                    request = if (resolvedKey is BiliPaiNavKey.VideoDetail) {
                        com.android.purebilibili.feature.video.VideoOpenRequest.fromKey(resolvedKey)
                    } else com.android.purebilibili.feature.video.VideoOpenRequest(
                        bvid = (resolvedKey as? BiliPaiNavKey.AudioMode)?.sourceBvid.orEmpty(),
                        initialRoute = resolvedKey.toLegacyRoute(),
                    ),
                    source = session,
                    realtimeBlurEnabled = videoTransitionRealtimeBlurEnabled,
                    sourceBackgroundColor = backgroundColor.toArgb(),
                    method = transitionMethod,
                    reportMethod = reportTransitionMethod,
                    isCurrent = { systemCardTransitionEnabled && isNavigationCurrent() },
                    onReturn = onReturn,
                    profileAvatarEntrance = profileAvatarEntrance,
                    nowPlayingReturnHost = if (resolvedKey is BiliPaiNavKey.VideoDetail) {
                        createSystemNowPlayingReturnHost()
                    } else null,
                )
                if (opened) {
                    officialVideoChildActive = true
                } else if (
                    isNavigationCurrent() &&
                    (hostActivity.window.decorView.hasWindowFocus() || hostWindowResumed)
                ) {
                    // 截图随窗口几何失效或弹窗刚关闭尚未交还焦点时，仍有效的点击继续走普通导航。
                    commitInApp()
                }
            }
        }
        val latestOpenSystemCard = rememberUpdatedState<(BiliPaiNavKey, Boolean) -> Unit>(
            { key, useRecordedSource -> navigateToSystemCardWindowOrPushImpl(key, useRecordedSource) }
        )
        fun navigateToSystemCardWindowOrPush(key: BiliPaiNavKey, useRecordedCardSource: Boolean = true) {
            latestOpenSystemCard.value(key, useRecordedCardSource)
        }
        fun navigateWithRecordedCardSource(
            key: BiliPaiNavKey,
            fallback: (VideoCardSourceAnchor?) -> Unit,
        ): Boolean {
            val privacyBlockedForSystemWindow = resolvedPrivacyAuthenticationEnabled != false &&
                isPrivacyProtectedNavigationTarget(key.toPrivacyNavigationTarget())
            if (!sharedVideoCardTransitionEnabled ||
                (privacyBlockedForSystemWindow && !sharedContainerFallbackEnabled)
            ) return false
            // 平板设置侧栏可再次打开搜索，沿用当前栈里已有的入口。
            if (key == BiliPaiNavKey.SettingsSearch && key in navigation3BackStack) return false
            val identity = com.android.purebilibili.navigation3.resolveSystemWindowCardIdentity(key) ?: return false
            if (!com.android.purebilibili.core.ui.transition.VideoCardSourceInstances.hasClickedAnchor(identity)) return false
            navigateToSystemCardWindowOrPushImpl(
                key,
                useRecordedCardSource = true,
                fallback = fallback,
                isCurrent = {
                    resolvedPrivacyAuthenticationEnabled == false ||
                        !isPrivacyProtectedNavigationTarget(key.toPrivacyNavigationTarget())
                },
            )
            return true
        }
        val latestNavigateWithRecordedCardSource = rememberLatestNavigationCallback(::navigateWithRecordedCardSource)
        fun pushNavigation3Key(key: BiliPaiNavKey, beforeNavigation: (() -> Unit)? = null) {
            val push: (VideoCardSourceAnchor?) -> Unit = { sharedSource ->
                latestPushNavigation3WithSource.value(key, beforeNavigation, sharedSource, key.isPlaybackWindowKey())
            }
            if (beforeNavigation != null || !latestNavigateWithRecordedCardSource.value(key, push)) push(null)
        }
        fun replaceNavigation3TopWithKey(key: BiliPaiNavKey) {
            if (initialVideoRoute != null && navigation3BackStack.size == 1) {
                replaceNavigation3BackStack(listOf(com.android.purebilibili.feature.bangumi.resolveBangumiPlaybackEntry(key)))
                return
            }
            replaceNavigation3BackStack(pushBiliPaiNavKey(
                currentStack = popBiliPaiNavKey(navigation3BackStack),
                key = com.android.purebilibili.feature.bangumi.resolveBangumiPlaybackEntry(key),
            ))
        }
        fun requestBottomPagerPageForRoute(route: String, beforeNavigation: (() -> Unit)? = null): Boolean {
            if (isChildWindow) return false
            val page = resolveBottomPagerPageForRoute(
                route = route,
                visibleItems = visibleBottomBarItems
            ) ?: return false
            val target = legacyRouteToBiliPaiNavKey(route).toPrivacyNavigationTarget()
            val performPagerNavigation = {
                beforeNavigation?.invoke()
                // Same-level bottom tabs switch directly through the pager. Keep Nav3 out of the
                // path when MainHost is already the sole destination.
                val resettingStack = shouldResetNavigation3BackStackForBottomPager(navigation3BackStack)
                if (resettingStack) {
                    (navigation3BackStack.lastOrNull() as? BiliPaiNavKey.VideoDetail)?.let { leavingVideo ->
                        prepareVideoPlaybackForNavigationExit(leavingVideo, BiliPaiNavKey.MainHost)
                    }
                    replaceNavigation3BackStack(listOf(BiliPaiNavKey.MainHost))
                    snapMainBottomPagerPage(page)
                } else {
                    switchMainBottomPagerPage(page)
                }
            }
            if (
                shouldRequirePrivacyAuthentication(
                    privacyAuthenticationEnabled = privacyAuthenticationEnabled,
                    privacySessionUnlocked = privacySessionUnlocked,
                    target = target
                )
            ) {
                onPrivacyAuthenticationRequired(
                    PrivacyAuthenticationRequest(PrivacyAuthenticationReason.OPEN_PRIVACY_CONTENT)
                ) { result ->
                    when (result) {
                        PrivacyAuthenticationResult.Success -> {
                            privacySessionUnlocked = true
                            performPagerNavigation()
                        }
                        is PrivacyAuthenticationResult.Failure -> {
                            AppStatusPillBus.showOrToast(context, result.message)
                        }
                    }
                }
            } else {
                performPagerNavigation()
            }
            return true
        }
        /**
         * key 版统一导航入口：防抖判定 → 底栏 tab 拦截（切 Pager 页）→ 否则 push key。
         * legacyRoute 只用于防抖 bypass 与底栏页匹配两个判定，与字符串路由版逐字等价。
         */
        fun pushNavigation3TargetImpl(key: BiliPaiNavKey, beforeNavigation: (() -> Unit)?) {
            val legacyRoute = key.toLegacyRoute()
            if (!canNavigate(shouldBypassNavigationDebounceForRoute(legacyRoute))) return
            if (isChildWindow && key == BiliPaiNavKey.Home && onVideoActivityHome != null) {
                beforeNavigation?.invoke()
                onVideoActivityHome()
                return
            }
            val openInApp: (VideoCardSourceAnchor?) -> Unit = { sharedSource ->
                if (!requestBottomPagerPageForRoute(legacyRoute, beforeNavigation)) {
                    latestPushNavigation3WithSource.value(key, beforeNavigation, sharedSource, key.isPlaybackWindowKey())
                }
            }
            val preferBottomPager = shouldPreferInAppBottomPagerOverSystemCardWindow(
                targetRoute = legacyRoute,
                visibleBottomBarItems = visibleBottomBarItems,
                isChildWindow = isChildWindow,
                bottomBarAlwaysHidden = bottomBarVisibilityMode == SettingsManager.BottomBarVisibilityMode.ALWAYS_HIDDEN,
                useSideNavigation = useSideNavigation,
            )
            if (beforeNavigation != null || preferBottomPager || !latestNavigateWithRecordedCardSource.value(key, openInApp)) openInApp(null)
        }
        val latestPushNavigation3Target = rememberLatestNavigationCallback(::pushNavigation3TargetImpl)
        fun pushNavigation3Target(key: BiliPaiNavKey, beforeNavigation: (() -> Unit)? = null) {
            latestPushNavigation3Target.value(key, beforeNavigation)
        }
        fun openHomeTopActionImpl(key: BiliPaiNavKey, control: HomeHeaderControl, recordSource: () -> Boolean) {
            val route = key.toLegacyRoute()
            if (!canNavigate(shouldBypassNavigationDebounceForRoute(route))) return
            val profileAvatarEntrance = if (key == BiliPaiNavKey.Profile && control == HomeHeaderControl.AVATAR) {
                ProfileAvatarEntrance(resolveHomeTopAvatarInnerSize())
            } else null
            fun openInApp(sharedSource: VideoCardSourceAnchor? = null) {
                val prepareNavigation: () -> Unit = {
                    // 顶栏搜索不能沿用上次底栏搜索的入场/退出来源。
                    if (control == HomeHeaderControl.SEARCH) searchEntryMotionSource = SearchEntryMotionSource.NONE
                    if (profileAvatarEntrance != null) inAppProfileAvatarEntrance = profileAvatarEntrance
                }
                if (!requestBottomPagerPageForRoute(route, prepareNavigation)) {
                    latestPushNavigation3WithSource.value(key, prepareNavigation, sharedSource, key.isPlaybackWindowKey())
                }
            }
            // 首页顶部头像优先保留系统一镜到底卡片转场；其余顶栏入口若目标已在底栏承载则切应用内 Pager。
            if (
                control != HomeHeaderControl.AVATAR &&
                shouldPreferInAppBottomPagerOverSystemCardWindow(
                    targetRoute = route,
                    visibleBottomBarItems = visibleBottomBarItems,
                    isChildWindow = isChildWindow,
                    bottomBarAlwaysHidden = bottomBarVisibilityMode == SettingsManager.BottomBarVisibilityMode.ALWAYS_HIDDEN,
                    useSideNavigation = useSideNavigation,
                )
            ) {
                openInApp()
                return
            }
            // 隐私入口的认证及解锁状态属于当前导航宿主；开启应用内共享容器时仍采集来源锚点，鉴权由应用内导航执行。
            val protected = isPrivacyProtectedNavigationTarget(key.toPrivacyNavigationTarget())
            fun canUseCardTransition() = sharedVideoCardTransitionEnabled &&
                (sharedContainerFallbackEnabled || !protected || resolvedPrivacyAuthenticationEnabled == false)
            if (!canUseCardTransition() || !recordSource()) {
                openInApp()
                return
            }
            var systemReturn: HomeHeaderReturn? = null
            navigateToSystemCardWindowOrPushImpl(
                key = key,
                useRecordedCardSource = true,
                fallback = { sharedSource -> openInApp(sharedSource) },
                profileAvatarEntrance = profileAvatarEntrance,
                isCurrent = {
                    navigation3BackStack.lastOrNull() == BiliPaiNavKey.MainHost &&
                        (!protected || resolvedPrivacyAuthenticationEnabled == false)
                },
                onReturn = { phase ->
                    val previous = systemReturn
                    val landing = if (previous == null ||
                        phase == com.android.purebilibili.navigation3.SystemWindowMotionPhase.RETURNING
                    ) {
                        HomeHeaderReturn(control, landingFromSystemWindow = true).also {
                            systemReturn = it
                            homeHeaderReturn = it
                        }
                    } else {
                        previous
                    }
                    landing.updateSystemPhase(phase)
                },
            )
        }
        val latestOpenHomeTopAction = rememberLatestNavigationCallback(::openHomeTopActionImpl)
        fun openFavoritePgc(channel: BangumiChannel) {
            pushNavigation3Key(
                BiliPaiNavKey.FavoritePgc(cinema = channel == BangumiChannel.CINEMA),
            )
        }
        fun pushNavigation3Route(route: String, beforeNavigation: (() -> Unit)? = null) {
            pushNavigation3Target(legacyRouteToBiliPaiNavKey(route), beforeNavigation)
        }
        fun navigateToSearchFromBottomBar() {
            pushNavigation3Key(BiliPaiNavKey.Search()) {
                searchEntryMotionSource = SearchEntryMotionSource.BOTTOM_BAR
                searchEntryMotionKey += 1
            }
        }
        fun navigateToPortraitStoryInNavigation3(
            seed: PortraitStoryNavigationSeed,
            sourceRoute: String? = null,
            pendingTransitionSession: VideoCardTransitionSession? = null,
            fromExternalLink: Boolean = false,
            onNavigationCommitted: (() -> Unit)? = null,
        ) {
            if (!fromExternalLink && !canNavigate(false)) return
            isBottomBarVisible = false
            val matchedVisibleCardRoute = resolveVideoCardSourceRouteForNavigation(
                currentRoute = navigation3BackStack.lastOrNull()?.toLegacyRoute(),
                videoBvid = seed.bvid,
                lastClickedVideoSourceKey = CardPositionManager.lastClickedVideoSourceKey,
                visibleBottomBarRoutes = visibleBottomBarRoutes
            )
            val source = resolveBiliPaiVideoSource(
                bvid = seed.bvid,
                explicitSourceRoute = sourceRoute ?: matchedVisibleCardRoute,
                currentKey = navigation3BackStack.lastOrNull(),
                previousSourceRoute = navigation3ReturnSession.lastVideoSourceRoute
            )
            if (source.route != null) {
                val transitionSession = pendingTransitionSession ?: captureVideoCardTransitionSession(
                    bvid = seed.bvid,
                    source = source,
                    coverIdentity = seed.coverUrl,
                )
                navigation3ReturnSession = navigation3ReturnSession
                    .recordTransitionSession(
                        session = transitionSession,
                        preserveCurrentSession = navigation3BackStack.any {
                            it is BiliPaiNavKey.VideoDetail
                        },
                    )
                    .markDetailEntered(SystemClock.uptimeMillis())
            }
            pushNavigation3Key(
                BiliPaiNavKey.Story(
                    seedBvid = seed.bvid,
                    seedCid = seed.cid,
                    seedCover = seed.coverUrl,
                    sourceRoute = source.route,
                    openId = SystemClock.uptimeMillis()
                ),
                beforeNavigation = {
                    onNavigationCommitted?.invoke()
                    // 竖屏流使用独立播放器，即使同一视频也不能保留旧小窗。
                    miniPlayerManager?.let { manager ->
                        if (manager.isMiniMode) manager.dismiss()
                        else manager.haltForeignPlaybackForIncomingVideo(seed.bvid)
                    }
                },
            )
        }
        fun navigateToVideoRouteInNavigation3(
            route: String,
            sourceRoute: String?,
            skipPortraitStoryResolution: Boolean = false,
            useRecordedCardSource: Boolean = true,
            pendingTransitionSession: VideoCardTransitionSession? = null,
            fromExternalLink: Boolean = false,
            switchDirection: String = "",
            onNavigationCommitted: (() -> Unit)? = null,
        ) {
            val parsedKey = legacyRouteToBiliPaiNavKey(route).let { key ->
                if (key is BiliPaiNavKey.VideoDetail &&
                    com.android.purebilibili.data.repository.VideoRepository.getCachedVerticalFlag(key.bvid) == true
                ) key.copy(initialVertical = true) else key
            }
            val videoKey = parsedKey as? BiliPaiNavKey.VideoDetail
            if (videoKey != null && tryOpenCompanionVideoDetail(videoKey.copy(sourceRoute = sourceRoute))) return
            val transitionSession = pendingTransitionSession ?: captureVideoCardNavigationSession(
                bvid = videoKey?.bvid.orEmpty(),
                sourceRoute = sourceRoute,
                coverUrl = videoKey?.coverUrl,
                useRecordedCardSource = useRecordedCardSource,
            )
            val hasLinkLocation = videoKey != null && (
                videoKey.commentRootRpid > 0L || videoKey.commentTargetRpid > 0L || videoKey.linkStartPositionMs != null
            )
            if (!skipPortraitStoryResolution && !hasLinkLocation &&
                videoKey?.suppressPortraitAutoEnter != true && !shouldReplaceVideoChain()
            ) {
                resolvePortraitStoryNavigationSeed(
                    directPortraitStoryEntry = playerInteractionSettings.directPortraitStoryEntry,
                    isVerticalVideo = videoKey?.initialVertical == true,
                    startAudio = videoKey?.startAudio == true,
                    bvid = videoKey?.bvid.orEmpty(),
                    cid = videoKey?.cid ?: 0L,
                    coverUrl = videoKey?.coverUrl.orEmpty(),
                    cardTransitionEnabled = appearance.cardTransitionEnabled,
                )?.let { seed ->
                    navigateToPortraitStoryInNavigation3(
                        seed,
                        sourceRoute = sourceRoute,
                        pendingTransitionSession = transitionSession,
                        fromExternalLink = fromExternalLink,
                        onNavigationCommitted = onNavigationCommitted,
                    )
                    return
                }
                // 未知方向由详情加载后按竖屏直达设置处理，导航不等待额外接口。
            }
            // Resolve redirects first. Reserving the debounce slot before delegating to
            // Story makes that same click reject itself.
            if (!fromExternalLink && !canNavigate(false)) return
            val navigationRequest = videoNavigationRequests.begin(
                navigation3BackStack, navigation3ReturnSession.sourceGeneration,
            )
            val key = when (parsedKey) {
                is BiliPaiNavKey.VideoDetail -> {
                    val morphDirectPortrait = !parsedKey.suppressPortraitAutoEnter && parsedKey.linkStartPositionMs == null && (
                        resolveDirectPortraitDetailMorphEntry(
                            directPortraitStoryEntry = playerInteractionSettings.directPortraitStoryEntry,
                            cardTransitionEnabled = appearance.cardTransitionEnabled,
                            isVerticalVideo = parsedKey.initialVertical || parsedKey.directPortraitEntry,
                            coverUrl = parsedKey.coverUrl,
                            startAudio = parsedKey.startAudio,
                        ) || parsedKey.directPortraitEntry
                    )
                    parsedKey.copy(
                        // 点击会话已校验来源身份；首帧标题与动画是否启用无关。
                        title = parsedKey.title.ifBlank { transitionSession.sourceChromeSnapshot?.title.orEmpty() },
                        sourceRoute = transitionSession.sourceRoute,
                        autoPortrait = parsedKey.autoPortrait || morphDirectPortrait,
                        initialVertical = parsedKey.initialVertical || morphDirectPortrait,
                        directPortraitEntry = morphDirectPortrait,
                        switchDirection = switchDirection.ifBlank { parsedKey.switchDirection },
                    )
                }
                else -> parsedKey
            }
            transitionSession.sourcePixelOwner?.let { owner ->
                com.android.purebilibili.core.performance.PerformanceCapture.recordDataEvent(
                    "video_detail", "navigation_requested", owner.clickNs,
                )
            }
            fun commitInAppVideoNavigation(targetKey: BiliPaiNavKey = key): Boolean {
                val videoBvid = videoKey?.bvid.orEmpty()
                // 异步准备期间列表可能已滚动或重排，沿用同一来源实例的最新边界。
                val openingSession = if (targetKey is BiliPaiNavKey.VideoDetail &&
                    targetKey.openId in preparedVideoPlayers && transitionSession.sourceAnchor != null
                ) transitionSession.refreshedForReturn().copy(hostOriginInRoot = navigationHostOriginInRoot)
                else transitionSession
                val previousSession = navigation3ReturnSession
                navigation3ReturnSession = previousSession
                    .recordTransitionSession(
                        session = openingSession,
                        preserveCurrentSession = !shouldReplaceVideoChain() &&
                            navigation3BackStack.any { it is BiliPaiNavKey.VideoDetail },
                    )
                    .markDetailEntered(SystemClock.uptimeMillis())
                val previousTop = navigation3BackStack.lastOrNull()
                val fromDetail = previousTop is BiliPaiNavKey.VideoDetail && onNavigationCommitted != null
                fun handOffPlayback() {
                    miniPlayerManager?.isNavigatingToVideo = true
                    if (videoBvid.isNotBlank()) {
                        miniPlayerManager?.haltForeignPlaybackForIncomingVideo(videoBvid)
                    }
                    miniPlayerManager?.exitMiniMode(animate = false)
                }
                if (!fromDetail) handOffPlayback()
                latestPushNavigation3WithSource.value(
                    targetKey,
                    null,
                    openingSession.sourceAnchor.takeIf { sharedContainerFallbackEnabled && !fromExternalLink },
                    targetKey is BiliPaiNavKey.VideoDetail && !fromExternalLink,
                )
                // 预备播放器期间窗口可能已具备开分栏的条件。仅实际入栈才提交独立详情。
                if (navigation3BackStack.lastOrNull() == previousTop) {
                    if (fromDetail) navigation3ReturnSession = previousSession
                    return false
                }
                // 详情压详情：入栈后、暂停旧播放器前，先让父页保存真实播放意图。
                onNavigationCommitted?.invoke()
                if (fromDetail) handOffPlayback()
                return true
            }
            // 外链可能在窗口获得焦点前送达，先进入详情，由详情页初始化播放器。
            if (fromExternalLink) {
                commitInAppVideoNavigation()
                return
            }
            suspend fun prepareAndCommitInAppVideoNavigation() {
                if (!videoNavigationRequests.isCurrent(
                        navigationRequest, navigation3BackStack, navigation3ReturnSession.sourceGeneration,
                    )
                ) return
                // 只有共享卡片入口需要让完整详情从形变首帧参与；普通导航先推入封面。
                if (key !is BiliPaiNavKey.VideoDetail || key.sourceRoute.isNullOrBlank() ||
                    (transitionSession.cardBounds == null && transitionSession.sourceAnchor == null) ||
                    !shouldEnableVideoDetailSharedTransition(
                        cardTransitionEnabled = sharedVideoCardTransitionEnabled,
                        sourceRoute = key.sourceRoute,
                    )
                ) {
                    commitInAppVideoNavigation()
                    return
                }
                val manager = MiniPlayerManager.getInstance(context)
                if (com.android.purebilibili.feature.video.state.shouldReuseMiniPlayerAtEntry(
                        isMiniPlayerActive = manager.isActive,
                        miniPlayerBvid = manager.currentBvid,
                        miniPlayerCid = manager.currentCid,
                        hasMiniPlayerInstance = manager.player != null,
                        requestBvid = key.bvid,
                        requestCid = key.cid,
                    )) {
                    commitInAppVideoNavigation()
                    return
                }
                // 安卓共享容器已持有来源卡。由目标页用同尺寸封面承接，播放器与详情请求在入场期间并行准备。
                if (sharedContainerFallbackEnabled && !shouldReplaceVideoChain() &&
                    transitionSession.sourceAnchor != null &&
                    com.android.purebilibili.navigation3.canOpenRelatedVideoWithPreview(
                        key, navigation3BackStack.lastOrNull(), transitionSession.sourceKey,
                    )
                ) {
                    commitInAppVideoNavigation()
                    return
                }
                val entryAccount = com.android.purebilibili.core.store.TokenManager.accountIdentity.value
                val metadata = com.android.purebilibili.feature.video.screen.startVideoEntryMetadata(
                    coroutineScope, key.bvid, key.cid,
                )
                var entry: com.android.purebilibili.feature.video.screen.PreparedVideoEntry? = null
                var published = false
                var openId = 0L
                try {
                    val pending = com.android.purebilibili.feature.video.state.prepareVideoDetailPlayer(context)
                    entry = com.android.purebilibili.feature.video.screen.PreparedVideoEntry(pending, metadata)
                    if (entryAccount != com.android.purebilibili.core.store.TokenManager.accountIdentity.value) return
                    if (!videoNavigationRequests.isCurrent(
                            navigationRequest, navigation3BackStack, navigation3ReturnSession.sourceGeneration,
                        ) || !(hostActivity.window.decorView.hasWindowFocus() || hostWindowResumed)
                    ) return
                    openId = maxOf(SystemClock.uptimeMillis(), lastVideoDetailOpenId + 1L)
                    lastVideoDetailOpenId = openId
                    preparedVideoPlayers[openId] = entry
                    published = commitInAppVideoNavigation(key.copy(openId = openId))
                } finally {
                    if (!published) {
                        preparedVideoPlayers.remove(openId)
                        if (entry == null) metadata?.cancel() else entry.dispose()
                    }
                }
            }
            val transitionMethod = systemCardTransitionMethod
            // Keep the video chain in this window so Back can reveal the retained Home host.
            if (key is BiliPaiNavKey.VideoDetail && !returnHomeFromVideoChain &&
                com.android.purebilibili.feature.video.SystemVideoCardTransition.canAttempt(
                    systemCardTransitionEnabled, transitionSession, hostActivity, transitionMethod,
                )
            ) {
                coroutineScope.launch {
                    val isCurrent = {
                        videoNavigationRequests.isCurrent(
                            navigationRequest, navigation3BackStack, navigation3ReturnSession.sourceGeneration,
                        )
                    }
                    val opened = com.android.purebilibili.feature.video.SystemVideoCardTransition.tryOpen(
                        activity = hostActivity,
                        request = com.android.purebilibili.feature.video.VideoOpenRequest.fromKey(key),
                        source = transitionSession,
                        realtimeBlurEnabled = videoTransitionRealtimeBlurEnabled,
                        sourceBackgroundColor = backgroundColor.toArgb(),
                        method = transitionMethod,
                        isCurrent = { systemCardTransitionEnabled && isCurrent() },
                        nowPlayingReturnHost = createSystemNowPlayingReturnHost(),
                    )
                    if (opened) {
                        onNavigationCommitted?.invoke()
                        officialVideoChildActive = true
                    } else if (
                        isCurrent() &&
                        (hostActivity.window.decorView.hasWindowFocus() || hostWindowResumed)
                    ) {
                        prepareAndCommitInAppVideoNavigation()
                    }
                }
            } else {
                coroutineScope.launch { prepareAndCommitInAppVideoNavigation() }
            }
        }
        fun navigateToVideoInNavigation3Impl(
            bvid: String,
            cid: Long,
            coverUrl: String,
            // 从全屏播放中 push 新详情页时，把全屏意图带到新路由，避免中途掉出全屏。
            fullscreen: Boolean,
            startAudio: Boolean,
            autoPortrait: Boolean,
            resumePositionMs: Long,
            initialVertical: Boolean,
            directPortraitEntry: Boolean,
            sourceRoute: String?,
            skipPortraitStoryResolution: Boolean,
            useRecordedCardSource: Boolean,
            pendingTransitionSession: VideoCardTransitionSession?,
            title: String,
            fromExternalLink: Boolean,
            switchDirection: String,
            onNavigationCommitted: (() -> Unit)?,
        ) {
            // 统一兜底：调用方没有显式给出竖屏结论时，用列表预取缓存补全。
            // 这样所有入口（首页/搜索/历史/UP/动态/赛事/收藏…）都不必逐个传参。
            val navigationVertical = initialVertical ||
                com.android.purebilibili.data.repository.VideoRepository
                    .getCachedVerticalFlag(bvid) == true
            if (tryOpenCompanionVideoDetail(BiliPaiNavKey.VideoDetail(
                    bvid = bvid, cid = cid, coverUrl = coverUrl, title = title,
                    fullscreen = fullscreen, startAudio = startAudio, autoPortrait = autoPortrait,
                    resumePositionMs = resumePositionMs, initialVertical = navigationVertical,
                    directPortraitEntry = directPortraitEntry, sourceRoute = sourceRoute,
                    switchDirection = switchDirection,
                ))) {
                onNavigationCommitted?.invoke()
                return
            }
            val transitionSession = pendingTransitionSession ?: captureVideoCardNavigationSession(
                bvid = bvid,
                sourceRoute = sourceRoute,
                coverUrl = coverUrl,
                useRecordedCardSource = useRecordedCardSource,
            )
            val morphDirectPortrait = resolveDirectPortraitDetailMorphEntry(
                directPortraitStoryEntry = playerInteractionSettings.directPortraitStoryEntry,
                cardTransitionEnabled = appearance.cardTransitionEnabled,
                isVerticalVideo = navigationVertical || directPortraitEntry,
                coverUrl = coverUrl,
                startAudio = startAudio,
            ) || directPortraitEntry
            if (!skipPortraitStoryResolution && !shouldReplaceVideoChain()) {
                resolvePortraitStoryNavigationSeed(
                    directPortraitStoryEntry = playerInteractionSettings.directPortraitStoryEntry,
                    isVerticalVideo = navigationVertical,
                    startAudio = startAudio,
                    bvid = bvid,
                    cid = cid,
                    coverUrl = coverUrl,
                    cardTransitionEnabled = appearance.cardTransitionEnabled,
                )?.let { seed ->
                    navigateToPortraitStoryInNavigation3(
                        seed,
                        sourceRoute = sourceRoute,
                        pendingTransitionSession = transitionSession,
                        fromExternalLink = fromExternalLink,
                        onNavigationCommitted = onNavigationCommitted,
                    )
                    return
                }
            }
            val isNetworkAvailable = NetworkUtils.isNetworkAvailable(context)
            if (!isNetworkAvailable && !com.android.purebilibili.feature.download.DownloadManager.isInitialized.value) {
                val navigationRequest = videoNavigationRequests.begin(
                    navigation3BackStack, navigation3ReturnSession.sourceGeneration,
                )
                coroutineScope.launch {
                    com.android.purebilibili.feature.download.DownloadManager.awaitInitialization()
                    if (!videoNavigationRequests.isCurrent(
                            navigationRequest, navigation3BackStack, navigation3ReturnSession.sourceGeneration,
                        )
                    ) return@launch
                    navigateToVideoInNavigation3Impl(
                        bvid = bvid,
                        cid = cid,
                        coverUrl = coverUrl,
                        fullscreen = fullscreen,
                        startAudio = startAudio,
                        autoPortrait = autoPortrait,
                        resumePositionMs = resumePositionMs,
                        initialVertical = navigationVertical,
                        directPortraitEntry = directPortraitEntry,
                        sourceRoute = sourceRoute,
                        skipPortraitStoryResolution = skipPortraitStoryResolution,
                        useRecordedCardSource = useRecordedCardSource,
                        pendingTransitionSession = transitionSession,
                        title = title,
                        fromExternalLink = fromExternalLink,
                        switchDirection = switchDirection,
                        onNavigationCommitted = onNavigationCommitted,
                    )
                }
                return
            }
            val offlineTask = com.android.purebilibili.feature.download.resolveOfflineVideoNavigationTask(
                // 下载进度仅在点击时用于离线分流，不应让整个导航树订阅进度更新。
                tasks = com.android.purebilibili.feature.download.DownloadManager.tasks.value.values,
                bvid = bvid,
                cid = cid,
                isNetworkAvailable = isNetworkAvailable
            )
            if (offlineTask != null) {
                val key = BiliPaiNavKey.OfflineVideoPlayer(taskId = offlineTask.id)
                if (fromExternalLink) latestPushNavigation3Key.value(key, null)
                else pushNavigation3Target(key, beforeNavigation = onNavigationCommitted)
                return
            }
            if (!isNetworkAvailable) {
                AppStatusPillBus.showOrToast(context, context.getString(R.string.w15_nav_offline_only))
                return
            }
            val videoRoute = resolveStandardVideoRoute(
                bvid = bvid,
                cid = cid,
                coverUrl = coverUrl,
                startAudio = startAudio,
                autoPortrait = autoPortrait || morphDirectPortrait,
                fullscreen = fullscreen,
                resumePositionMs = resumePositionMs,
                initialVertical = navigationVertical || morphDirectPortrait,
                directPortraitEntry = morphDirectPortrait,
                title = title,
            )
            // 列表/缓存已知竖屏仍直达；未知方向先展示详情，由详情实际信息决定全屏。
            navigateToVideoRouteInNavigation3(
                route = videoRoute,
                sourceRoute = sourceRoute,
                skipPortraitStoryResolution = true,
                useRecordedCardSource = useRecordedCardSource,
                pendingTransitionSession = transitionSession,
                fromExternalLink = fromExternalLink,
                switchDirection = switchDirection,
                onNavigationCommitted = onNavigationCommitted,
            )
        }
        val latestNavigateToVideo = rememberLatestNavigationCallback(::navigateToVideoInNavigation3Impl)
        fun navigateToVideoInNavigation3(
            bvid: String,
            cid: Long = 0L,
            coverUrl: String = "",
            // 从全屏播放中 push 新详情页时，把全屏意图带到新路由，避免中途掉出全屏。
            fullscreen: Boolean = false,
            startAudio: Boolean = false,
            autoPortrait: Boolean = shouldAutoEnterPortraitForStandardVideoNavigation(),
            resumePositionMs: Long = 0L,
            initialVertical: Boolean = false,
            directPortraitEntry: Boolean = false,
            sourceRoute: String? = null,
            skipPortraitStoryResolution: Boolean = false,
            useRecordedCardSource: Boolean = true,
            pendingTransitionSession: VideoCardTransitionSession? = null,
            title: String = "",
            fromExternalLink: Boolean = false,
            switchDirection: String = "",
            onNavigationCommitted: (() -> Unit)? = null,
        ) {
            latestNavigateToVideo.value(
                bvid, cid, coverUrl, fullscreen, startAudio, autoPortrait,
                resumePositionMs, initialVertical, directPortraitEntry, sourceRoute,
                skipPortraitStoryResolution, useRecordedCardSource, pendingTransitionSession, title, fromExternalLink,
                switchDirection, onNavigationCommitted,
            )
        }
        fun navigateToHomeVideoInNavigation3Impl(
            request: HomeVideoClickRequest,
            onNavigationCommitted: (() -> Unit)?,
        ) {
            when (val target = resolveHomeNavigationTarget(request)) {
                is HomeNavigationTarget.Video -> {
                    val intent = resolveHomeVideoNavigationIntent(request)
                    if (intent != null) {
                        val navigateToVideo = {
                            navigateToVideoInNavigation3(
                                bvid = intent.bvid,
                                cid = intent.cid,
                                coverUrl = intent.coverUrl,
                                title = request.title,
                                autoPortrait = true,
                                initialVertical = intent.isVerticalVideo,
                                sourceRoute = intent.sourceRoute ?: ScreenRoutes.Home.route,
                                onNavigationCommitted = onNavigationCommitted,
                            )
                        }
                        navigateToVideo()
                    } else {
                        navigateToVideoRouteInNavigation3(
                            route = target.route,
                            sourceRoute = request.sourceRoute ?: ScreenRoutes.Home.route,
                            onNavigationCommitted = onNavigationCommitted,
                        )
                    }
                }
                is HomeNavigationTarget.DynamicDetail -> {
                    pushNavigation3Target(BiliPaiNavKey.DynamicDetail(target.dynamicId))
                }
                is HomeNavigationTarget.BangumiDetail -> {
                    navigateToSystemCardWindowOrPush(BiliPaiNavKey.BangumiDetail(seasonId = 0L, epId = target.episodeId))
                }
                null -> Unit
            }
        }
        val latestNavigateToHomeVideo = rememberLatestNavigationCallback(::navigateToHomeVideoInNavigation3Impl)
        fun navigateToHomeVideoInNavigation3(
            request: HomeVideoClickRequest,
            onNavigationCommitted: (() -> Unit)? = null,
        ) {
            latestNavigateToHomeVideo.value(request, onNavigationCommitted)
        }
        // 普通导航沿用路由和返回会话，卡片的几何变化不再使来源页和退出页一起失效。
        // 玻璃、MD3、Miuix 共用此边界，各自的普通页面转场照常运行。
        val navigation3SourceMetadata = if (sharedVideoCardTransitionEnabled) {
            currentNavigation3SourceMetadata().relativeToHost(
                navigation3ReturnSession.transitionSession?.hostOriginInRoot
                    ?: navigationHostOriginInRoot,
            )
        } else {
            remember { BiliPaiNavSourceMetadata() }
        }
        val previousNavigation3Key = navigation3BackStack.getOrNull(navigation3BackStack.lastIndex - 1)
        val activeBottomTabRoute = resolveActiveBottomTabRoute(
            currentKey = currentNavigation3Key,
            currentBottomItem = currentBottomNavItem
        )
        // `activeBottomTabRoute` follows the top-most destination (for example `video/...`)
        // and is intentionally used by bottom-bar visibility. Shared-card return matching needs
        // the page retained inside MainHost instead, even while VideoDetail is on top.
        val activeMainHostRoute = currentBottomNavItem.route
        val backGestureDecision = remember(
            sharedVideoCardTransitionEnabled,
            systemBackAction,
            currentNavigation3Key,
            previousNavigation3Key,
            navigation3SourceMetadata,
            activeMainHostRoute,
        ) {
            resolveBiliPaiBackGestureDecision(
                cardTransitionEnabled = sharedVideoCardTransitionEnabled,
                systemBackAction = systemBackAction,
                currentKey = currentNavigation3Key,
                previousKey = previousNavigation3Key,
                sourceMetadata = navigation3SourceMetadata,
                activeMainHostRoute = activeMainHostRoute,
            )
        }
        // 返回首页后队列可继续；取消手势或开启新详情时释放旧队列。
        val homeCoverPrefetch = remember { HomeCoverReturnPrefetch() }
        LaunchedEffect(currentNavigation3Key, navigation3ReturnSession.sourceGeneration) {
            if (currentNavigation3Key is BiliPaiNavKey.VideoDetail) homeCoverPrefetch.cancel()
        }
        fun maybePrefetchHomeCoversForVideoReturn(preview: Boolean) {
            val detail = currentNavigation3Key as? BiliPaiNavKey.VideoDetail ?: return
            val session = navigation3ReturnSession.transitionSession ?: return
            if (session.bvid != detail.bvid || session.returnCovers.isEmpty() ||
                SettingsManager.isDataSaverActive(context)
            ) return
            homeCoverPrefetch.start(coroutineScope) {
                prefetchHomeCoverImages(context, session.returnCovers, cacheOnly = preview)
            }
        }
        // 预测返回样式/方向从设置读取。style 为 legacy 存储值(默认 "scale"),
        // 经 fromStorageValue 归一化后由策略层按 routeTransition 分发,不再改变 handler 选择;
        // exitDirection 默认 "auto" 时走 autoDerived(卡片来源方向),显式值(follow_gesture /
        // always_left / always_right)直接覆盖。
        val predictiveBackAnimationStyle =
            BiliPaiPredictiveBackAnimationStyle.fromStorageValue(
                appNavigationSettings.predictiveBackAnimationStyle,
            )
        val predictiveBackExitDirection = BiliPaiPredictiveBackExitDirection.fromStorageValue(
            appNavigationSettings.predictiveBackExitDirection
        )
        val shouldInterceptTabBack = backGestureDecision.interceptSystemBack
        val isVideoDetailDestination = isVideoDetailRoute(currentRoute)
        val videoCardSettleState = videoCardTransitionClock.settleState
        val videoCardChromeExposure = resolveVideoCardTransitionExposure(
            phase = videoCardTransitionClock.phase,
            predictiveBackInProgress = videoCardSettleState ==
                VideoCardTransitionSettleState.InteractiveSeek,
            gestureRestoreInProgress = videoCardSettleState ==
                VideoCardTransitionSettleState.CancelRestore ||
                videoCardTransitionClock.gestureRestoreInProgress,
        )
        val sourceIsBottomBarDestination = isVideoCardTransitionBottomBarSource(
            sourceRoute = videoCardTransitionClock.sourceRoute,
            visibleBottomBarRoutes = visibleBottomBarRoutes,
        )
        val videoCardSourceChromeVisible = shouldShowVideoCardTransitionSourceChrome(
            isVideoDetailDestination = isVideoDetailDestination,
            exposure = videoCardChromeExposure,
            sourceIsBottomBarDestination = sourceIsBottomBarDestination,
        )
        val driveBottomBarByProgress = shouldDriveVideoCardTransitionChromeByProgress(
            cardTransitionEnabled = cardTransitionEnabled,
            exposure = videoCardChromeExposure,
            sourceIsBottomBarDestination = sourceIsBottomBarDestination,
        )
        // 两种横条宿主共用过渡阶段；不依赖底栏是否挂载，也不逐帧读取过渡进度。
        val pauseNowPlayingArtworkRotation = cardTransitionEnabled && when (videoCardChromeExposure) {
            VideoCardTransitionExposure.Opening,
            VideoCardTransitionExposure.BackPreview,
            VideoCardTransitionExposure.Returning,
            VideoCardTransitionExposure.Restoring -> true
            VideoCardTransitionExposure.Idle,
            VideoCardTransitionExposure.SettledHidden -> false
        }
        val bottomBarMountRoute = resolveVideoCardTransitionChromeBottomBarRoute(
            isVideoDetailDestination = isVideoDetailDestination,
            activeBottomTabRoute = activeBottomTabRoute,
            retainedTabRoute = currentBottomNavItem.route,
        )
        val isSettingsScreen = activeBottomTabRoute == ScreenRoutes.Settings.route
        val shouldHideBottomBarOnTablet = isTabletLayout && isSettingsScreen

        // [UX] 底栏仅在“用户配置为可见的一级入口”显示；Story 始终沉浸式隐藏。
        val isBottomBarDestination = shouldShowBottomBarForNavigation(
            activeRoute = activeBottomTabRoute,
            visibleBottomBarRoutes = visibleBottomBarRoutes,
            useSideNavigation = false,
            shouldHideBottomBarOnTablet = false,
            shouldDeferReveal = false,
            isChildWindow = isChildWindow,
        )
        val shouldDeferBottomBarReveal = shouldDeferBottomBarRevealOnVideoReturn(
            isReturningFromDetail = navigation3ReturnSession.isReturningFromDetail,
            activeBottomTabRoute = activeBottomTabRoute,
            cardTransitionEnabled = cardTransitionEnabled
        )
        val bottomBarMountGate = shouldShowBottomBarForNavigation(
            activeRoute = bottomBarMountRoute,
            visibleBottomBarRoutes = visibleBottomBarRoutes,
            useSideNavigation = useSideNavigation,
            shouldHideBottomBarOnTablet = shouldHideBottomBarOnTablet,
            shouldDeferReveal = false,
            isChildWindow = isChildWindow,
        )
        val sideBarRouteGate = shouldShowBottomBarForNavigation(
            activeRoute = bottomBarMountRoute,
            visibleBottomBarRoutes = visibleBottomBarRoutes,
            useSideNavigation = false,
            shouldHideBottomBarOnTablet = shouldHideBottomBarOnTablet,
            shouldDeferReveal = false,
            isChildWindow = isChildWindow,
        )
        // Every video detail needs the full content width, including non-fullscreen playback.
        // A transparent sidebar still reserves space in the Row.
        val sideBarMountGate = shouldMountSidebarForNavigation(
            routeAllowsSidebar = sideBarRouteGate,
            isVideoDetailDestination = isVideoDetailDestination || companionVideoFillsWindow
        )
        val showBottomBar = shouldShowBottomBarForNavigation(
            activeRoute = bottomBarMountRoute,
            visibleBottomBarRoutes = visibleBottomBarRoutes,
            useSideNavigation = useSideNavigation,
            shouldHideBottomBarOnTablet = shouldHideBottomBarOnTablet,
            shouldDeferReveal = shouldDeferBottomBarReveal,
            isChildWindow = isChildWindow,
        )
        
        // 核心可见性逻辑：
        // 1. 永久隐藏模式 -> 始终隐藏
        // 2. 始终显示模式 -> 始终显示
        // 3. 向下浏览时隐藏模式 -> 由子页面通过 LocalSetBottomBarVisible 控制，初始为 true
        // 根据模式强制重置状态（防止模式切换后状态卡死）
        LaunchedEffect(bottomBarVisibilityMode) {
            isBottomBarVisible = true
        }

        // 视频详情页只通过可见性退出底栏，避免写入隐藏状态后返回首页卡住。
        LaunchedEffect(
            currentRoute,
            activeBottomTabRoute,
            isBottomBarDestination,
            navigation3ReturnSession.isReturningFromDetail,
            navigation3ReturnSession.isQuickReturnFromDetail,
            cardTransitionEnabled
        ) {
            if (!isBottomBarDestination) return@LaunchedEffect
            if (
                shouldDelayBottomBarRevealAfterVideoReturn(
                    isReturningFromDetail = navigation3ReturnSession.isReturningFromDetail,
                    isBottomBarDestination = isBottomBarDestination,
                    cardTransitionEnabled = cardTransitionEnabled
                )
            ) {
                kotlinx.coroutines.delay(
                    resolveVideoReturnBottomBarRevealDelayMs(
                        cardTransitionEnabled = cardTransitionEnabled,
                        isQuickReturnFromDetail = navigation3ReturnSession.isQuickReturnFromDetail
                    )
                )
            }
            isBottomBarVisible = true
        }
        
        // 最终决定是否显示：
        // - 必须是用户配置的可见主入口页面
        // - 不是侧边栏模式
        // - 不是故事模式
        // - 且 (模式为始终显示 OR (模式为向下浏览时隐藏 AND 当前状态为可见))
        // - 且 模式不是永久隐藏
        val audioDockState = rememberAppNavigationAudioAndDockState(
            context = context,
            miniPlayerMotion = miniPlayerMotion,
            currentNavigation3Key = currentNavigation3Key,
            companionVideoDetailKey = companionVideoDetailKey,
            bottomBarHomeSettings = bottomBarHomeSettings,
            sharedContainerFallbackEnabled = sharedContainerFallbackEnabled,
            navigationSharedSources = navigationSharedSources,
            navigation3BackStack = navigation3BackStack,
            videoCardChromeExposure = videoCardChromeExposure,
            feedPaneVisible = feedPaneVisible,
            showBottomBar = showBottomBar,
            driveBottomBarByProgress = driveBottomBarByProgress,
            videoCardSourceChromeVisible = videoCardSourceChromeVisible,
            sourceIsBottomBarDestination = sourceIsBottomBarDestination,
            bottomBarVisibilityMode = bottomBarVisibilityMode,
            isBottomBarVisible = isBottomBarVisible,
            onShowBottomBar = { isBottomBarVisible = true },
            currentBottomNavItem = currentBottomNavItem,
            bottomBarMountGate = bottomBarMountGate,
            verticalDockSpace = verticalDockSpace,
            useSideNavigation = useSideNavigation,
            usesFloatingDock = usesFloatingDock,
            hasBottomBarUiSkinDecoration = bottomBarUiSkinDecoration != null,
            phoneDockPlacement = phoneDockPlacement,
            onBrandFeedbackBottomInsetChanged = onBrandFeedbackBottomInsetChanged,
        )
        val audioNowPlayingBarEnabled = audioDockState.audioNowPlayingBarEnabled
        val audioNowPlayingBarOpensAudioMode = audioDockState.audioNowPlayingBarOpensAudioMode
        val audioNowPlayingBarDeleteButton = audioDockState.audioNowPlayingBarDeleteButton
        val audioNowPlayingActive = audioDockState.audioNowPlayingActive
        val audioNowPlayingItem = audioDockState.audioNowPlayingItem
        val audioNowPlayingCover = audioDockState.audioNowPlayingCover
        val nowPlayingVideoHandoff = audioDockState.nowPlayingVideoHandoff
        val nowPlayingLanding = audioDockState.nowPlayingLanding
        var linkedDockPhase by audioDockState.linkedDockPhaseState
        val hasActiveAudioPlayback = audioDockState.hasActiveAudioPlayback
        val scrollOffsetState = audioDockState.scrollOffsetState
        val activeSharedNowPlayingOrigin = audioDockState.activeSharedNowPlayingOrigin
        val sharedNowPlayingTransitionVisible = audioDockState.sharedNowPlayingTransitionVisible
        val finalBottomBarVisible = audioDockState.finalBottomBarVisible
        val collapseLinkedPlaybackDock = audioDockState.collapseLinkedPlaybackDock
        val bottomBarVisibilityState = audioDockState.bottomBarVisibilityState
        val bottomBarCanMount = audioDockState.bottomBarCanMount
        val centerAudioBelowSideDock = audioDockState.centerAudioBelowSideDock
        val dockHostsAudioBar = audioDockState.dockHostsAudioBar
        val bottomBarReservesSpace = audioDockState.bottomBarReservesSpace
        val bottomBarContentPadding = audioDockState.bottomBarContentPadding

        val setBottomBarVisible: (Boolean) -> Unit = remember {
            bottomBarSetter@{ visible: Boolean ->
                if (isBottomBarVisible != visible) {
                    isBottomBarVisible = visible
                }
            }
        }

        // [新增] 首页回顶事件通道 (Channel based event bus)
        val scrollChannels = rememberAppNavigationScrollChannels()
        val homeScrollChannel = scrollChannels.homeScrollChannel
        val dynamicScrollChannel = scrollChannels.dynamicScrollChannel
        val historyScrollChannel = scrollChannels.historyScrollChannel
        val profileScrollChannel = scrollChannels.profileScrollChannel
        val favoriteScrollChannel = scrollChannels.favoriteScrollChannel
        val favoriteSubscribedScrollChannel = scrollChannels.favoriteSubscribedScrollChannel
        val subscriptionsScrollChannel = scrollChannels.subscriptionsScrollChannel
        val liveScrollChannel = scrollChannels.liveScrollChannel
        val watchLaterScrollChannel = scrollChannels.watchLaterScrollChannel
        val searchReselectChannel = scrollChannels.searchReselectChannel
        fun requestSearchFromBottomBar() {
            if (isSearchInBottomBar && currentNavigation3Key is BiliPaiNavKey.Search) {
                searchReselectChannel.trySend(Unit)
                return
            }
            // 「底栏搜索联想」只控制胶囊上方的联想框，不改变胶囊展开与提交跳转。
            bottomBarSearchLaunchKey += 1
            navigateToSearchFromBottomBar()
        }
        val historyListScopedSearchChannel = scrollChannels.historyListScopedSearchChannel
        val favoriteListScopedSearchChannel = scrollChannels.favoriteListScopedSearchChannel
        val watchLaterListScopedSearchChannel = scrollChannels.watchLaterListScopedSearchChannel
        val dynamicListScopedSearchChannel = scrollChannels.dynamicListScopedSearchChannel
        val dynamicUserSelectionChannel = scrollChannels.dynamicUserSelectionChannel
        // 与 DynamicScreen 显式共享同一实例：底栏联想与动态页侧栏读同一份关注列表。
        val dynamicViewModel: DynamicViewModel = viewModel()
        val dynamicUnreadDisplay = rememberDynamicUnreadDisplay(
            visibleBottomBarItems = visibleBottomBarItems,
            currentNavigation3Key = currentNavigation3Key,
            isInPipMode = isInPipMode,
            hostWindowFocused = hostWindowFocused,
            navigationWindowLifecycle = navigationWindowLifecycle,
        )

        val handleNavItemClick: (BottomNavItem) -> Unit = { item ->
            val isOnMainHost = currentNavigation3Key == BiliPaiNavKey.MainHost
            when (resolveBottomBarSelectionAction(currentBottomNavItem, item, isOnMainHost = isOnMainHost)) {
                BottomBarSelectionAction.NAVIGATE -> {
                    requestBottomPagerPageForRoute(item.route)
                }
                BottomBarSelectionAction.RESELECT -> when (item) {
                    BottomNavItem.HOME -> homeScrollChannel.trySend(
                        com.android.purebilibili.feature.home.HomeScrollRequest.SCROLL_TO_TOP
                    )
                    BottomNavItem.DYNAMIC -> dynamicScrollChannel.trySend(DynamicScrollRequest.SCROLL_TO_TOP_OR_REFRESH)
                    BottomNavItem.HISTORY -> historyScrollChannel.trySend(Unit)
                    BottomNavItem.PROFILE -> profileScrollChannel.trySend(Unit)
                    BottomNavItem.FAVORITE -> favoriteScrollChannel.trySend(Unit)
                    BottomNavItem.FAVORITE_SUBSCRIBED -> favoriteSubscribedScrollChannel.trySend(Unit)
                    BottomNavItem.SUBSCRIPTIONS -> subscriptionsScrollChannel.trySend(Unit)
                    BottomNavItem.LIVE -> liveScrollChannel.trySend(Unit)
                    BottomNavItem.WATCHLATER -> watchLaterScrollChannel.trySend(Unit)
                    else -> Unit
                }
            }
        }
        // ⌨️ Ctrl+数字：按当前底栏可见顺序切换，复用 dock 点击语义（含重选回顶部）。
        LaunchedEffect(pendingAppShortcutNavIndex) {
            pendingAppShortcutNavIndex?.let { index ->
                visibleBottomBarItems.getOrNull(index)?.let(handleNavItemClick)
                onPendingAppShortcutNavIndexConsumed(index)
            }
        }
        NavigationBottomTabGamepadEffect(
            visibleBottomBarItems = visibleBottomBarItems,
            currentBottomNavItem = currentBottomNavItem,
            handleNavItemClick = handleNavItemClick,
            currentNavigation3Key = currentNavigation3Key,
            hostWindowFocused = hostWindowFocused,
        )

        fun pushSearchRouteInNavigation3(keyword: String) {
            val normalizedKeyword = keyword.trim()
            if (normalizedKeyword.isNotEmpty()) {
                pushNavigation3Key(BiliPaiNavKey.Search(keyword = normalizedKeyword)) {
                    inAppSearchKeyword = normalizedKeyword
                }
            }
        }

        fun openBilibiliNativeTargetInNavigation3(target: BilibiliNavigationTarget): Boolean {
            return dispatchNativeLinkNavigation(
                target = target,
                onVideo = { navigateToVideoInNavigation3(it, 0L, "", useRecordedCardSource = false) },
                onSearch = { pushSearchRouteInNavigation3(it) },
                onKey = { key ->
                    if (key is BiliPaiNavKey.VideoDetail && (key.cid > 0L || key.linkStartPositionMs != null)) {
                        navigateToVideoRouteInNavigation3(
                            route = key.toLegacyRoute(),
                            sourceRoute = null,
                            skipPortraitStoryResolution = true,
                            useRecordedCardSource = false,
                        )
                    } else {
                        pushNavigation3Key(key)
                    }
                },
                onRoute = { pushNavigation3Route(it) },
                onPopularFeed = { popularTarget ->
                    dispatchPopularFeedFromLink(
                        context = context,
                        target = popularTarget,
                        navigation3BackStack = navigation3BackStack,
                        visibleBottomBarItems = visibleBottomBarItems,
                        switchMainBottomPagerPage = ::switchMainBottomPagerPage,
                        homeViewModel = homeViewModel,
                        replaceNavigation3BackStack = ::replaceNavigation3BackStack,
                    )
                },
            )
        }
        fun openArticleInNavigation3(articleId: Long, title: String) {
            when (val target = resolveArticleNavigationTarget(articleId)) {
                is ArticleNavigationTarget.NativeArticle -> pushNavigation3Key(BiliPaiNavKey.ArticleDetail(target.articleId, title))
                is ArticleNavigationTarget.NativeDynamic -> pushNavigation3Key(BiliPaiNavKey.DynamicDetail(target.dynamicId))
                null -> Unit
            }
        }
        // 短链展开和分 P 定位期间，共用一个链接请求。
        val linkOpenGate = remember { com.android.purebilibili.feature.web.LinkOpenGate() }
        val externalWebDarkTheme = com.android.purebilibili.core.ui.isAppInDarkTheme()
        val externalWebSurfaceColor = com.android.purebilibili.core.ui.AppSurfaceTokens.surface().toArgb()
        val externalWebTextColor = com.android.purebilibili.core.ui.AppContentColors.primaryText().toArgb()
        val externalWebAccentColor = com.android.purebilibili.core.ui.AppContentColors.accent().toArgb()
        val externalWebMiuix = com.android.purebilibili.core.theme.LocalAppUiStyle.current == AppUiStyle.MIUIX
        fun openBilibiliLinkInNavigation3(rawLink: String) {
            dispatchOpenBilibiliLink(
                context = context,
                coroutineScope = coroutineScope,
                linkOpenGate = linkOpenGate,
                rawLink = rawLink,
                navigation3BackStack = navigation3BackStack,
                companionVideoDetailKeyProvider = { companionVideoDetailKey },
                canNavigate = { canNavigate(false) },
                openNativeTarget = ::openBilibiliNativeTargetInNavigation3,
                pushKey = { pushNavigation3Key(it) },
                openExternalUri = { targetUrl ->
                    val opened = com.android.purebilibili.feature.web.openExternalWebWithPrivacyFallback(
                        context = context,
                        url = targetUrl,
                        title = com.android.purebilibili.feature.web.peekCachedPreviewTitle(targetUrl).orEmpty(),
                        darkTheme = externalWebDarkTheme,
                        surfaceColor = externalWebSurfaceColor,
                        textColor = externalWebTextColor,
                        accentColor = externalWebAccentColor,
                        miuix = externalWebMiuix,
                        preferNativeApp = true,
                    )
                    if (!opened) uriHandler.openUri(targetUrl)
                },
            )
        }
        val submitSearchKeywordInNavigation3: (String) -> Unit = { keyword ->
            when (val action = resolveSearchSubmitAction(keyword)) {
                SearchSubmitAction.Ignore -> Unit
                is SearchSubmitAction.OpenLink -> openBilibiliLinkInNavigation3(action.url)
                is SearchSubmitAction.OpenSearch -> pushSearchRouteInNavigation3(action.keyword)
                is SearchSubmitAction.OpenNativeTarget -> {
                    val target = action.target
                    if (target is BilibiliNavigationTarget.Video && target.needsPageCid) {
                        openBilibiliLinkInNavigation3(keyword)
                    } else {
                        openBilibiliNativeTargetInNavigation3(target)
                    }
                }
            }
        }
        val submitBottomBarSearchKeyword: (String) -> Unit = { keyword ->
            dispatchBottomBarSearchKeyword(
                keyword = keyword,
                bottomBarSearchEnabled = effectiveHomeSettings.isBottomBarSearchEnabled,
                listScopedSearchEnabled = effectiveHomeSettings.listScopedSearchEnabled,
                currentNavigation3Key = currentNavigation3Key,
                currentBottomNavItem = currentBottomNavItem,
                historyListScopedSearchChannel = historyListScopedSearchChannel,
                favoriteListScopedSearchChannel = favoriteListScopedSearchChannel,
                watchLaterListScopedSearchChannel = watchLaterListScopedSearchChannel,
                dynamicListScopedSearchChannel = dynamicListScopedSearchChannel,
                onFallbackSubmitSearch = submitSearchKeywordInNavigation3,
            )
        }
        fun openDynamicContentLinkInNavigation3Impl(rawLink: String) {
            // Rich text also contains app/search schemes. Preserve their existing
            // system handler when the native HTTP link resolver cannot handle them.
            if (resolveBilibiliLinkNavigationAction(rawLink) == BilibiliLinkNavigationAction.None) {
                runCatching { uriHandler.openUri(rawLink) }
            } else {
                openBilibiliLinkInNavigation3(rawLink)
            }
        }
        val latestOpenDynamicContentLink = rememberLatestNavigationCallback(::openDynamicContentLinkInNavigation3Impl)
        fun openDynamicContentLinkInNavigation3(rawLink: String) {
            latestOpenDynamicContentLink.value(rawLink)
        }
        fun openMessageLinkInNavigation3(rawLink: String) {
            val target = BilibiliNavigationTargetParser.parse(rawLink)
            if (target is BilibiliNavigationTarget.Video && target.needsPageCid) {
                openBilibiliLinkInNavigation3(rawLink)
                return
            }
            dispatchMessageLinkNavigation(
                rawLink = rawLink,
                currentRoute = currentRoute,
                onVideo = { navigateToVideoInNavigation3(it, 0L, "") },
                onVideoRoute = { route, source ->
                    navigateToVideoRouteInNavigation3(route = route, sourceRoute = source)
                },
                onKey = { pushNavigation3Key(it) },
                onRoute = { pushNavigation3Route(it) },
                onShortLink = ::openBilibiliLinkInNavigation3,
            )
        }
        AppNavigationPendingRouteEffects(
            pendingVideoId = pendingVideoId,
            pendingShortcutRoute = pendingShortcutRoute,
            pendingNavigationRoute = pendingNavigationRoute,
            navigation3BackStack = navigation3BackStack,
            currentRoute = currentRoute,
            miniPlayerManager = miniPlayerManager,
            navigateToVideoInNavigation3 = { bvid ->
                navigateToVideoInNavigation3(
                    bvid = bvid,
                    useRecordedCardSource = false,
                    fromExternalLink = true,
                )
            },
            onPendingVideoIdConsumed = onPendingVideoIdConsumed,
            pushNavigation3Route = ::pushNavigation3Route,
            onPendingShortcutRouteConsumed = onPendingShortcutRouteConsumed,
            openBilibiliLinkInNavigation3 = ::openBilibiliLinkInNavigation3,
            requestBottomPagerPageForRoute = { requestBottomPagerPageForRoute(it) },
            onPushLegacyNavKey = { key -> latestPushNavigation3Key.value(key, null) },
            onPendingNavigationRouteConsumed = onPendingNavigationRouteConsumed,
        )
        // [New] Global Scroll Offset State
        val homeFeedScrollInProgressState = remember { androidx.compose.runtime.mutableStateOf(false) }
        var forceCardTransitionResetSignal by remember { mutableIntStateOf(0) }
        val mainHostNavigationReady = remember { mutableStateOf<androidx.compose.runtime.State<Boolean>?>(null) }
        val transitionSettleGate = rememberAppNavigationTransitionSettleGate(
            videoCardTransitionClock = videoCardTransitionClock,
            navigation3BackStack = navigation3BackStack,
            mainBottomPagerState = mainBottomPagerState,
            mainHostNavigationReady = mainHostNavigationReady,
            navigation3ReturnSession = navigation3ReturnSession,
            navigation3ReturnSessionState = navigation3ReturnSessionState,
        )
        val isMainHostTop = transitionSettleGate.isMainHostTop
        val navSettledNow = transitionSettleGate.navSettledNow
        val effectiveNavSettled = transitionSettleGate.effectiveNavSettled
        val effectiveCardIdle = transitionSettleGate.effectiveCardIdle
        val hasReturningDetailOnStack = transitionSettleGate.hasReturningDetailOnStack
        val cardTransitionGestureActive = transitionSettleGate.cardTransitionGestureActive
        var navigationSettleTimedOut by transitionSettleGate.navigationSettleTimedOutState
        fun bottomPagerBackgroundWorkAllowedNow() = shouldAllowBottomPagerBackgroundWork(
            isMainHostTop = isMainHostTop,
            isCardTransitionIdle = effectiveCardIdle,
            isPagerNavigating = mainBottomPagerState.isNavigating,
            isNavigationSettled = effectiveNavSettled,
        )
        LaunchedEffect(currentRoute, currentBottomNavItem) {
            scrollOffsetState.floatValue = 0f
            homeFeedScrollInProgressState.value = false
        }

        val isLandscapeNowPlaying =
            androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
                android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val effectiveAudioDockRoute = bottomBarMountRoute ?: currentRoute
        val isPlayerNowPlayingDestination = !sharedNowPlayingTransitionVisible && (
            companionVideoDetailVisible ||
                isAudioNowPlayingPlayerDestination(effectiveAudioDockRoute)
            )
        val showAudioNowPlayingInDock = resolveAudioNowPlayingVisible(
            sessionActive = audioNowPlayingActive,
            isOnAudioModeScreen = !sharedNowPlayingTransitionVisible &&
                currentNavigation3Key is BiliPaiNavKey.AudioMode,
            isInPipMode = isInPipMode,
            hasCurrentItem = audioNowPlayingItem != null,
            barEnabled = audioNowPlayingBarEnabled,
            isInMiniMode = miniPlayerManager?.isMiniMode == true,
            isLandscape = isLandscapeNowPlaying,
            isTabletLayout = isTabletLayout,
            isPlayerDestination = isPlayerNowPlayingDestination
        )
        val isReturningSameAudioVideo = navigation3ReturnSession.isReturningFromDetail &&
            navigation3ReturnSession.transitionSession?.bvid == audioNowPlayingItem?.bvid
        val suppressIndependentBarForReturnTransition = isReturningSameAudioVideo &&
            (hasReturningDetailOnStack || !effectiveCardIdle || cardTransitionGestureActive)
        val isPlayerIndependentDestination = !sharedNowPlayingTransitionVisible && (
            companionVideoDetailVisible ||
                isAudioNowPlayingPlayerDestination(currentRoute) ||
                suppressIndependentBarForReturnTransition
            )
        val isHomeSearchWithSideDock = verticalDockSpace != null &&
            currentBottomNavItem == BottomNavItem.HOME &&
            (currentNavigation3Key is BiliPaiNavKey.Search || currentNavigation3Key == BiliPaiNavKey.LiveSearch)
        val hasOwnBottomBarDestination = !sharedNowPlayingTransitionVisible && (
            (isHomeSearchWithSideDock && !(isBottomBarSearchSelected && centerAudioBelowSideDock)) ||
                com.android.purebilibili.feature.audio.screen.hasAudioNowPlayingConflictingBottomBarDestination(currentRoute)
            )
        val showAudioNowPlayingIndependent = resolveAudioNowPlayingVisible(
            sessionActive = audioNowPlayingActive,
            isOnAudioModeScreen = !sharedNowPlayingTransitionVisible &&
                currentNavigation3Key is BiliPaiNavKey.AudioMode,
            isInPipMode = isInPipMode,
            hasCurrentItem = audioNowPlayingItem != null,
            barEnabled = audioNowPlayingBarEnabled,
            isInMiniMode = miniPlayerManager?.isMiniMode == true,
            isVideoDetailDestination = !sharedNowPlayingTransitionVisible && isVideoDetailDestination,
            isLandscape = isLandscapeNowPlaying,
            isTabletLayout = isTabletLayout,
            isPlayerDestination = isPlayerIndependentDestination,
            hasOwnBottomBar = hasOwnBottomBarDestination,
        )

        // [LayerBackdrop] Create backdrop for bottom bar refraction effect.
        // Capture the wallpaper and navigation content together so transparent wallpaper-aware
        // pages feed the same background into the floating dock as Home.
        // 网页有独立渲染树；玻璃和原生模糊都不能由祖先再次把它录入背景层。
        // 检查整个栈，覆盖网页上方的详情页及返回网页过程，避免来回切换录制状态。
        val navigationBackdropCaptureEnabled = navigation3BackStack.none {
            it is BiliPaiNavKey.Web &&
                !com.android.purebilibili.feature.web.shouldOpenWebUrlExternally(it.url)
        }
        val floatingBackdropDemand = remember { com.android.purebilibili.core.ui.blur.FloatingChromeBackdropDemand() }
        val homeDockFeed = remember { com.android.purebilibili.feature.home.HomeDockFeed() }
        val rootOwnsMovingWallpaper = globalWallpaperEnabled && !wallpaperIsStatic
        val canBorrowHomeDockBackdrop = com.android.purebilibili.feature.home.canReuseHomeDockBackdropSource(
            isMainHostTop = isMainHostTop,
            isHomeTabSelected = currentBottomNavItem == BottomNavItem.HOME,
            navSettledNow = navSettledNow,
            effectiveCardIdle = effectiveCardIdle,
            cardTransitionGestureActive = cardTransitionGestureActive,
            companionVideoDetailVisible = companionVideoDetailVisible,
            rootOwnsMovingWallpaper = rootOwnsMovingWallpaper,
            navigationWindowVisible = navigationWindowVisible,
            floatingBackdropDemandActive = floatingBackdropDemand.isRequired,
        )
        val backdropAndMotion = rememberAppNavigationBottomBarBackdropState(
            bulletinController = bulletinController,
            navigationBackdropCaptureEnabled = navigationBackdropCaptureEnabled,
            bottomDockGlassEnabled = bottomBarHomeSettings.bottomDockGlassEnabled,
            nowPlayingGlassEnabled = effectiveHomeSettings.nowPlayingGlassEnabled,
            showAudioNowPlayingInDock = showAudioNowPlayingInDock,
            isBottomBarBlurEnabled = isBottomBarBlurEnabled,
            videoCardTransitionClock = videoCardTransitionClock,
            bottomBarCanMount = bottomBarCanMount,
            driveBottomBarByProgress = driveBottomBarByProgress,
            sharedNowPlayingTransitionVisible = sharedNowPlayingTransitionVisible,
            bottomBarVisibilityState = bottomBarVisibilityState,
            isVideoDetailDestination = isVideoDetailDestination,
            videoCardChromeExposure = videoCardChromeExposure,
            dockHostsAudioBar = dockHostsAudioBar,
            showAudioNowPlayingIndependent = showAudioNowPlayingIndependent,
            floatingBackdropDemand = floatingBackdropDemand,
            useSideNavigation = useSideNavigation,
            hasMainHazeState = mainHazeState != null,
            homeDockFeed = homeDockFeed,
            canBorrowHomeDockBackdrop = canBorrowHomeDockBackdrop,
            cardTransitionEnabled = cardTransitionEnabled,
            sharedVideoCardTransitionEnabled = sharedVideoCardTransitionEnabled,
            systemReduceMotion = systemReduceMotion,
            backgroundColor = backgroundColor,
            navigationWindowVisible = navigationWindowVisible,
            cardAnimationEnabled = homeSettings.cardAnimationEnabled,
            predictiveBackAnimationStyle = predictiveBackAnimationStyle,
        )
        val appBulletinController = backdropAndMotion.appBulletinController
        val bulletinBlurAllowed = backdropAndMotion.bulletinBlurAllowed
        val recordBottomBarBackdrop = backdropAndMotion.recordBottomBarBackdrop
        val bottomBarBackdropSource = backdropAndMotion.bottomBarBackdropSource
        val bottomBarBackdrop = backdropAndMotion.dockBackdrop
        val floatingChromeBackdrop = backdropAndMotion.floatingChromeBackdrop
        val dockHazeState = backdropAndMotion.sharedHomeHaze ?: mainHazeState
        val attachMainHazeSource = backdropAndMotion.attachMainHazeSource
        val componentMotionEnabled = backdropAndMotion.componentMotionEnabled
        val nowPlayingOverlayPadding = if (showAudioNowPlayingInDock || showAudioNowPlayingIndependent) {
            com.android.purebilibili.core.ui.NowPlayingBarOverlayAvoidancePadding
        } else {
            0.dp
        }
        AppNavigationChromeCompositionLocals(
            navigationWindowVisible = navigationWindowVisible,
            homeSettings = homeSettings,
            appNavigationSettings = appNavigationSettings,
            playerInteractionSettings = playerInteractionSettings,
            componentMotionEnabled = componentMotionEnabled,
            systemReduceMotion = systemReduceMotion,
            videoCardSourceTrackingEnabled = videoCardSourceTrackingEnabled,
            bottomBarBackdrop = floatingChromeBackdrop,
            floatingBackdropDemand = floatingBackdropDemand,
            appBulletinController = appBulletinController,
            onPushKey = ::pushNavigation3Key,
            onPushTarget = ::pushNavigation3Target,
            setBottomBarVisible = setBottomBarVisible,
            bottomBarVisible = finalBottomBarVisible && !driveBottomBarByProgress,
            bottomBarContentPadding = bottomBarContentPadding + nowPlayingOverlayPadding,
            verticalDockSpace = verticalDockSpace.takeIf { bottomBarReservesSpace },
            globalWallpaperEnabled = globalWallpaperEnabled,
            wallpaperIsStatic = wallpaperIsStatic,
            homeWallpaperSelection = homeWallpaperSelection,
            wallpaperPlaybackCoordinator = wallpaperPlaybackCoordinator,
            globalWallpaperSource = globalWallpaperSource,
            globalHomeWallpaperUri = globalHomeWallpaperUri,
            wallpaperPalette = wallpaperPalette,
            showUpBadges = showUpBadges,
            showUpAvatars = showUpAvatars,
            mainHazeState = mainHazeState,
            homeScrollChannel = homeScrollChannel,
            dynamicScrollChannel = dynamicScrollChannel,
            scrollOffsetState = scrollOffsetState,
            homeFeedScrollInProgressState = homeFeedScrollInProgressState,
        ) {
            fun markNavigation3VideoReturnBeforeBackAction(targetKey: BiliPaiNavKey?) {
                val fromRoute = navigation3BackStack.lastOrNull()?.toLegacyRoute()
                val targetRoute = targetKey?.toLegacyRoute()
                if (isVideoDetailRoute(fromRoute) && isVideoCardReturnTargetRoute(targetRoute)) {
                    refreshVideoCardReturnGeometry()
                    markVideoReturnSession()
                }
            }

            fun commitVideoDetailExit(
                videoKey: BiliPaiNavKey.VideoDetail,
                targetKey: BiliPaiNavKey?,
                audioNowPlayingPrepared: Boolean = false,
                popAction: () -> Unit,
            ) {
                if (miniPlayerMotion?.handoff == null) {
                    markNavigation3VideoReturnBeforeBackAction(targetKey = targetKey)
                } else {
                    navigation3ReturnSession = navigation3ReturnSession.clearReturning()
                }
                com.android.purebilibili.core.ui.transition.VideoCardTransitionDiagnostics
                    .measureWork("playback_exit_cleanup") {
                        prepareVideoPlaybackForNavigationExit(videoKey, targetKey, audioNowPlayingPrepared)
                    }
                val before = navigation3BackStack.toList()
                popAction()
                repeat(
                    com.android.purebilibili.navigation3.countSuccessfulVideoDetailPops(
                        before, navigation3BackStack,
                    )
                ) {
                    navigation3ReturnSession = navigation3ReturnSession.recordSuccessfulVideoDetailPop()
                }
            }

            fun startMiniPlayerExit(
                videoKey: BiliPaiNavKey.VideoDetail,
                targetKey: BiliPaiNavKey?,
                popAction: () -> Unit,
            ): Boolean = startAutomaticMiniPlayerHandoff(
                targetKey = targetKey,
                stillLeavingSource = { navigation3BackStack.lastOrNull() == videoKey },
                onCommit = { commitVideoDetailExit(videoKey, targetKey, popAction = popAction) },
            )

            fun startVideoDetailExit(
                videoKey: BiliPaiNavKey.VideoDetail,
                targetKey: BiliPaiNavKey?,
                popAction: () -> Unit,
            ): Boolean = startMiniPlayerExit(videoKey, targetKey, popAction) ||
                startNowPlayingBarHandoff(
                    videoKey = videoKey,
                    targetKey = targetKey,
                    stillLeavingSource = { navigation3BackStack.lastOrNull() == videoKey },
                    onCommit = { prepared -> commitVideoDetailExit(videoKey, targetKey, prepared, popAction) },
                )

            fun popVideoDetailWithSharedReturnState(
                videoKey: BiliPaiNavKey.VideoDetail,
                targetKey: BiliPaiNavKey?,
                popAction: () -> Unit,
            ) {
                if (!startVideoDetailExit(videoKey, targetKey, popAction)) {
                    commitVideoDetailExit(videoKey, targetKey, popAction = popAction)
                }
            }

            var nowPlayingBackPreview by remember(currentNavigation3Key) { mutableStateOf(false) }

            fun startVideoMiniPlayerBackGesture(progress: () -> Float): Boolean {
                if (!miniPlayerMotionEnabled || companionSessionVisible ||
                    systemBackAction != AppSystemBackAction.NAVIGATE_UP
                ) return false
                val source = navigation3BackStack.lastOrNull() as? BiliPaiNavKey.VideoDetail ?: return false
                val destination = navigation3BackStack.getOrNull(navigation3BackStack.lastIndex - 1)
                if (destination is BiliPaiNavKey.VideoDetail) return false
                val motion = miniPlayerMotion ?: return false
                val manager = miniPlayerManager ?: return false
                val player = manager.player ?: return false
                if (manager.isMiniMode || !manager.shouldShowInAppMiniPlayer()) return false
                val target = motion.initialTarget(
                    windowWidthDp = windowConfiguration.screenWidthDp,
                    windowHeightDp = windowConfiguration.screenHeightDp,
                    density = windowDensity,
                    layoutDirection = windowLayoutDirection,
                    videoAspectRatio = manager.videoAspectRatio,
                    cardLeftPx = CardPositionManager.lastClickedCardBounds?.left,
                    entryFromLeft = manager.entryFromLeft,
                    cornerRadiusDp = { layout ->
                        com.android.purebilibili.feature.video.ui.overlay.resolveMiniPlayerOverlayShellVisual(
                            layout,
                            miniPlayerChromeProfile,
                        ).cardCornerRadiusDp
                    },
                ) ?: return false
                return motion.startBackGesture(player, target, progress) {
                    navigation3BackStack.lastOrNull() == source && manager.player === player
                }
            }

            fun prepareNowPlayingBackPreview(): Boolean {
                if (companionSessionVisible || systemBackAction != AppSystemBackAction.NAVIGATE_UP) return false
                val source = navigation3BackStack.lastOrNull() as? BiliPaiNavKey.VideoDetail ?: return false
                val target = navigation3BackStack.getOrNull(navigation3BackStack.lastIndex - 1) ?: return false
                val player = miniPlayerManager?.player ?: return false
                if (!canReturnToNowPlayingBar(source, target) ||
                    miniPlayerMotion?.hasReturnSource(player) != true
                ) return false
                // 安卓共享元素容器已绑定当前详情页时，不在手势途中通过 nowPlayingBackPreview 卸载共享容器，
                // 避免预测返回预览失效以及取消返回时重挂载容器导致闪屏；提交返回仍由 interceptVideoBackForPlaybackHandoff 接管。
                if (sharedContainerFallbackEnabled && source in navigationSharedSources.sources) {
                    return false
                }
                // 预测阶段保留页面预览。播放条封面在提交返回后才可测量。
                nowPlayingBackPreview = true
                return true
            }

            fun interceptVideoBackForPlaybackHandoff(): Boolean {
                if (companionSessionVisible || systemBackAction != AppSystemBackAction.NAVIGATE_UP) return false
                val videoKey = navigation3BackStack.lastOrNull() as? BiliPaiNavKey.VideoDetail ?: return false
                val previousKey = navigation3BackStack.getOrNull(navigation3BackStack.lastIndex - 1)
                val started = startVideoDetailExit(videoKey, previousKey) {
                    replaceNavigation3BackStack(popBiliPaiNavKey(navigation3BackStack))
                }
                if (!started) miniPlayerMotion?.discardBackGesture()
                return started
            }

            val exitLiveRoom = rememberLiveRoomExit(
                context = context,
                manager = miniPlayerManager,
                currentRoom = { navigation3BackStack.lastOrNull() as? BiliPaiNavKey.Live },
                pop = { replaceNavigation3BackStack(popBiliPaiNavKey(navigation3BackStack)) },
            )
            var inboxConversationVisible by remember { mutableStateOf(false) }
            val performSystemBackAction: () -> Unit = {
                if (companionSessionVisible) {
                    if (companionCanSplit && companionPaneState.mode != CompanionPaneMode.Split) {
                        companionPaneState.restoreSplit()
                    } else {
                        returnFromCompanionVideoDetail()
                    }
                } else when (systemBackAction) {
                    AppSystemBackAction.RETURN_TO_ROOT_TAB -> switchMainBottomPagerPage(bottomBarBackTargetPage)
                    AppSystemBackAction.NAVIGATE_UP -> {
                        val previousKey = navigation3BackStack.getOrNull(navigation3BackStack.lastIndex - 1)
                        val currentVideoKey = navigation3BackStack.lastOrNull() as? BiliPaiNavKey.VideoDetail
                        val currentLiveKey = navigation3BackStack.lastOrNull() as? BiliPaiNavKey.Live
                        if (currentLiveKey != null) {
                            exitLiveRoom(currentLiveKey)
                        } else if (currentVideoKey != null) {
                            popVideoDetailWithSharedReturnState(
                                videoKey = currentVideoKey,
                                targetKey = previousKey
                            ) {
                                replaceNavigation3BackStack(popBiliPaiNavKey(navigation3BackStack))
                            }
                        } else {
                            replaceNavigation3BackStack(popBiliPaiNavKey(navigation3BackStack))
                        }
                    }
                    AppSystemBackAction.FINISH_ACTIVITY -> context.findActivity()?.finish()
                }
            }
            com.android.purebilibili.core.ui.popup.AppGlassPopupHost(
                glassAvailable = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.popupGlassEnabled &&
                    com.android.purebilibili.core.ui.blur.shouldAllowHomeChromeLiquidGlass(android.os.Build.VERSION.SDK_INT),
                tuning = liquidGlassRenderConfig.tuning,
            ) {
            val imagePreviewPageMotion = remember { ImagePreviewPageMotion() }
            Box(modifier = Modifier.fillMaxSize().then(imagePreviewPageMotion.backdropModifier)) {
            // 账号弹层必须在同窗宿主内组合，才能取得玻璃容器和菜单锚点的 presenter。
            if (sidebarAccountSwitcherVisible) {
                AppNavigationSidebarAccountSwitchDialogHost(
                    context = context,
                    coroutineScope = coroutineScope,
                    snapshot = sidebarAccountSnapshot,
                    homeViewModel = homeViewModel,
                    onDismiss = { sidebarAccountSwitcherVisible = false },
                    onAddAccount = {
                        sidebarAccountSwitcherVisible = false
                        pushNavigation3Key(BiliPaiNavKey.Login)
                    },
                    onSidebarSessionUpdated = { sidebarAccountSessionGeneration += 1 },
                    onAccountActivated = {
                        sidebarAccountSessionGeneration += 1
                        accountSessionRefreshGeneration += 1
                    },
                )
            }
            val isRightSidebar = appNavigationSettings.sidebarPlacement ==
                com.android.purebilibili.core.store.navigation.SidebarPlacement.Right
            Row(modifier = Modifier.fillMaxSize()) {
                if (!isRightSidebar) {
                    AppNavigationSideBarSlot(
                        context = context,
                        coroutineScope = coroutineScope,
                        visible = windowSizeClass.shouldUseSideNavigation && sideBarMountGate,
                        useSideNavigation = useSideNavigation,
                        isRightSidebar = false,
                        navMotionSpec = navMotionSpec,
                        exposeWallpaper = globalWallpaperEnabled && exposeGlobalHomeWallpaperChrome,
                        currentItem = currentBottomNavItem,
                        onItemClick = handleNavItemClick,
                        scrollChannels = scrollChannels,
                        hazeState = if (isBottomBarBlurEnabled) mainHazeState else null,
                        visibleItems = visibleBottomBarItems,
                        homeSettings = bottomBarHomeSettings,
                        appNavigationSettings = appNavigationSettings,
                        uiSkinDecoration = bottomBarUiSkinDecoration,
                        onAccountSwitchClick = if (appNavigationSettings.sidebarAccountSwitcherEnabled) {
                            { sidebarAccountSwitcherVisible = true }
                        } else null,
                    )
                }
                // 这里原本挂着 animateContentSize()。它在全屏根节点上做两件坏事：
                // 强制该节点每次都 measure 两遍（一次拿目标尺寸、一次按动画插值），
                // 并隐式加上 clipToBounds。而这个 Box 的尺寸只随键盘/系统栏/旋转变化，
                // 对这类变化做尺寸补间没有观感价值，代价却压在每一帧的测量上。
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .onSizeChanged { navigationContentWidthPx = it.width },
                ) {
                // ===== 内容层 (hazeSource) =====
                // 这个 Box 包裹全局壁纸和所有导航内容，作为底栏模糊/折射的源
                // [LayerBackdrop] Apply layerBackdrop before the bottom bar sibling so the dock
                // captures wallpaper + page content, but never captures itself.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (recordBottomBarBackdrop) bottomBarBackdropSource?.modifier ?: Modifier else Modifier)
                        // [Fix] 将内容标记为全局底栏模糊的源
                        // 必须添加 hazeSource，否则底栏的 hazeEffect 无法获取背景内容，导致模糊失效
                        .then(
                            if (attachMainHazeSource && mainHazeState != null) {
                                Modifier.hazeSourceCompat(mainHazeState)
                            } else {
                                Modifier
                            }
                        )
                ) {
                    DepthSyncedGlobalHomeWallpaperBackdrop(
                        wallpaperUri = globalHomeWallpaperUri,
                        appearance = globalHomeWallpaperAppearance,
                        baseColor = backgroundColor,
                        depthProgressProvider = {
                            videoCardTransitionClock.depthProgress()
                        },
                        depthPhaseProvider = {
                            videoCardTransitionClock.phase
                        },
                        depthGestureRestoreProvider = {
                            videoCardTransitionClock.gestureRestoreInProgress
                        },
                        sourceBoundsProvider = {
                            navigation3SourceMetadata.sourceBounds
                        },
                        isDataSaverActive = isDataSaverActiveForGlobalWallpaper,
                        isLightBackground = isLightBackground,
                        realtimeBlurEnabled = videoTransitionRealtimeBlurEnabled,
                        playbackEnabled = !wallpaperIsStatic && exposeGlobalHomeWallpaperChrome &&
                            hostWindowFocused && hostWindowResumed && !isInPipMode && !systemReduceMotion &&
                            !officialVideoChildActive && !customAboutCoversWallpaper && !opaqueVideoChildCoversWallpaper,
                        isStaticWallpaper = wallpaperIsStatic,
                        modifier = Modifier
                            .onSizeChanged { wallpaperViewport.value = it }
                            .then(globalWallpaperSource?.modifier ?: Modifier),
                    )
                fun bottomPagerNavKeyForItem(item: BottomNavItem): BiliPaiNavKey {
                    return when (item) {
                        BottomNavItem.HOME -> BiliPaiNavKey.Home
                        BottomNavItem.DYNAMIC -> BiliPaiNavKey.Dynamic
                        BottomNavItem.STORY -> BiliPaiNavKey.Story()
                        BottomNavItem.HISTORY -> BiliPaiNavKey.History
                        BottomNavItem.LISTEN_VIDEO -> BiliPaiNavKey.ListenVideo
                        BottomNavItem.PROFILE -> BiliPaiNavKey.Profile
                        BottomNavItem.FAVORITE -> BiliPaiNavKey.Favorite
                        BottomNavItem.FAVORITE_SUBSCRIBED -> BiliPaiNavKey.FavoriteSubscribed
                        BottomNavItem.SUBSCRIPTIONS -> BiliPaiNavKey.Subscriptions
                        BottomNavItem.LIVE -> BiliPaiNavKey.LiveList
                        BottomNavItem.WATCHLATER -> BiliPaiNavKey.WatchLater
                        BottomNavItem.SETTINGS -> BiliPaiNavKey.Settings
                        BottomNavItem.PLUGINS -> BiliPaiNavKey.PluginsSettings()
                    }
                }

                fun mainHostBottomBarRoute(): String {
                    return currentBottomNavItem.route
                }

                fun shouldShowMainHostBottomBar(): Boolean {
                    val route = mainHostBottomBarRoute()
                    return shouldShowBottomBarForNavigation(
                        activeRoute = route,
                        visibleBottomBarRoutes = visibleBottomBarRoutes,
                        useSideNavigation = useSideNavigation,
                        shouldHideBottomBarOnTablet = isTabletLayout && route == ScreenRoutes.Settings.route,
                        // 返回时延后露出的是根层导航栏，来源页自身的可见性和布局保持不变。
                        shouldDeferReveal = false,
                        isChildWindow = isChildWindow,
                    )
                }

                fun resolveMainHostBottomBarVisible(): Boolean {
                    return shouldShowMainHostBottomBar() &&
                        resolveBottomBarVisibleForMode(
                            mode = bottomBarVisibilityMode,
                            scrollVisible = isBottomBarVisible,
                        )
                }

                @Composable
                fun VideoCardTransitionBackgroundRouteContent(
                    key: BiliPaiNavKey,
                    content: @Composable () -> Unit
                ) {
                    val entryRoute = key.toLegacyRoute()
                    val backgroundState = LocalVideoCardTransitionBackgroundState.current
                    val predictiveBackState = LocalPredictiveBackBackgroundState.current
                    // 与 BiliPaiNavDisplayHost 每个 entry 的壁纸可见性同一套判定：全局壁纸
                    // 开启时跳过卡片景深的不透明缩放间隙填充，避免缩放边缘露出与壁纸
                    // 不一致的白/黑实色（卡片形变只作用于来源路由，不会有不透明视频子页）。
                    val wallpaperBackdropVisible = globalWallpaperEnabled &&
                        if (key == BiliPaiNavKey.MainHost) {
                            shouldRenderGlobalHomeWallpaperBackdrop(
                                effectScope = effectiveHomeSettings.homeWallpaperEffectScope,
                                currentRoute = entryRoute,
                                mainHostTabRoute = activeMainHostRoute,
                            )
                        } else {
                            shouldRenderGlobalHomeWallpaperBackdrop(
                                effectScope = effectiveHomeSettings.homeWallpaperEffectScope,
                                key = key,
                            )
                        }
                    val backgroundSource = resolveVideoCardTransitionBackgroundSource(
                        sourceRoute = backgroundState.sourceRouteProvider(),
                    )
                    val backgroundScaleReduction = resolveVideoCardTransitionBackgroundScaleReduction(
                        backgroundSource
                    )
                    val shouldApplyBackground = cardTransitionEnabled &&
                        shouldApplyVideoCardTransitionBackgroundToRoute(
                            entryRoute = entryRoute,
                            sourceRoute = backgroundState.sourceRouteProvider(),
                            activeMainHostRoute = activeMainHostRoute
                        )
                    val useHostOwnedBackgroundSnapshot =
                        shouldUseHostOwnedVideoCardTransitionSnapshot(
                            backgroundState.sourceRouteProvider()
                        )
                    // 只订阅本入口是否成为返回背景，不随无关返回目标的切换更新整页包装。
                    val predictiveBlurEnabled = appNavigationSettings.miuixTransitionBlurEnabled
                    val shouldApplyPredictiveBlur by remember(key, predictiveBackState, shouldApplyBackground, predictiveBlurEnabled) {
                        derivedStateOf {
                            predictiveBlurEnabled && shouldApplyPredictiveBackBlurToRoute(
                                entryKey = key,
                                targetBackKey = predictiveBackState.targetKeyProvider(),
                                videoCardBackgroundApplied = shouldApplyBackground,
                            )
                        }
                    }
                    val routeModifier = Modifier
                        .fillMaxSize()
                        .let { baseModifier ->
                            baseModifier
                                .let { modifier ->
                                    if (shouldApplyBackground) {
                                        val pinnedModifier = modifier
                                            .pinSourcePageDuringSharedTransition()
                                        val applyHostOwnedSnapshotOnRoute =
                                            useHostOwnedBackgroundSnapshot &&
                                                shouldApplyVideoCardTransitionSnapshotOnRouteShell(
                                                    entryRoute = entryRoute,
                                                    sourceRoute = backgroundState.sourceRouteProvider(),
                                                    activeMainHostRoute = activeMainHostRoute,
                                                )
                                        if (applyHostOwnedSnapshotOnRoute) {
                                            pinnedModifier.videoCardTransitionBackgroundEffect(
                                                progressProvider = backgroundState.progressProvider,
                                                blurProgressProvider = backgroundState.blurProgressProvider,
                                                maskProgressProvider = backgroundState.maskProgressProvider,
                                                phaseProvider = backgroundState.phaseProvider,
                                                exposureProvider = backgroundState.exposureProvider,
                                                isGestureRestoreInProgressProvider = backgroundState.isGestureRestoreInProgressProvider,
                                                motionTierProvider = backgroundState.motionTierProvider,
                                                isLightBackgroundProvider = backgroundState.isLightBackgroundProvider,
                                                realtimeBlurEnabledProvider = {
                                                    shouldUseRealtimeVideoCardTransitionBackgroundBlur(
                                                        realtimeBlurEnabled = videoTransitionRealtimeBlurEnabled,
                                                    )
                                                },
                                                scaleReductionProvider = {
                                                    backgroundScaleReduction
                                                },
                                                sourceBoundsProvider = backgroundState.sourceBoundsProvider,
                                                snapshotHandle = backgroundState.snapshotHandle,
                                                wallpaperBackdropVisibleProvider = { wallpaperBackdropVisible },
                                            )
                                        } else if (!useHostOwnedBackgroundSnapshot) {
                                            pinnedModifier.videoCardTransitionLiveBackgroundEffect(
                                                progressProvider = backgroundState.progressProvider,
                                                blurProgressProvider = backgroundState.blurProgressProvider,
                                                maskProgressProvider = backgroundState.maskProgressProvider,
                                                phaseProvider = backgroundState.phaseProvider,
                                                exposureProvider = backgroundState.exposureProvider,
                                                isGestureRestoreInProgressProvider = backgroundState.isGestureRestoreInProgressProvider,
                                                motionTierProvider = backgroundState.motionTierProvider,
                                                isLightBackgroundProvider = backgroundState.isLightBackgroundProvider,
                                                realtimeBlurEnabledProvider = {
                                                    shouldUseRealtimeVideoCardTransitionBackgroundBlur(
                                                        realtimeBlurEnabled = videoTransitionRealtimeBlurEnabled,
                                                    )
                                                },
                                                scaleReductionProvider = {
                                                    backgroundScaleReduction
                                                },
                                                sourceBoundsProvider = backgroundState.sourceBoundsProvider,
                                                wallpaperBackdropVisibleProvider = { wallpaperBackdropVisible },
                                            )
                                        } else {
                                            pinnedModifier
                                        }
                                    } else {
                                        modifier
                                    }
                                }
                                .let { modifier ->
                                    if (shouldApplyPredictiveBlur) {
                                        modifier.predictiveBackBackgroundEffect(
                                            progressProvider = predictiveBackState.progressProvider,
                                            motionTierProvider = predictiveBackState.motionTierProvider,
                                            isLightBackgroundProvider = predictiveBackState.isLightBackgroundProvider,
                                        )
                                    } else {
                                        modifier
                                    }
                                }
                        }
                    Box(modifier = routeModifier) {
                        content()
                    }
                }

                @Composable
                fun RenderDynamicDestination(
                    dynamicKey: BiliPaiNavKey.DynamicDetail,
                    contentReady: Boolean = true,
                    onBack: () -> Unit,
                ) {
                    CompositionLocalProvider(
                        LocalVideoCardSharedElementSourceRoute provides dynamicKey.toLegacyRoute()
                    ) {
                        com.android.purebilibili.feature.dynamic.DynamicDetailScreen(
                            dynamicId = dynamicKey.dynamicId,
                            onOpenLink = ::openDynamicContentLinkInNavigation3,
                            contentTransitionReady = contentReady,
                            openCommentRootRpid = dynamicKey.commentRootRpid,
                            openCommentTargetRpid = dynamicKey.commentTargetRpid,
                            openComments = dynamicKey.openComments,
                            onBack = onBack,
                            onVideoClick = { bvid -> navigateToVideoInNavigation3(bvid, 0L, "") },
                            onBangumiClick = { seasonId, epId ->
                                navigateToSystemCardWindowOrPush(
                                    BiliPaiNavKey.BangumiDetail(seasonId = seasonId, epId = epId)
                                )
                            },
                            onUserClick = { mid -> pushNavigation3Key(BiliPaiNavKey.Space(mid)) },
                            onMatchClick = { contestId ->
                                pushNavigation3Key(BiliPaiNavKey.MatchInfo(contestId))
                            },
                            onTopicClick = { topicId ->
                                if (topicId > 0L) {
                                    pushNavigation3Key(BiliPaiNavKey.TopicDetail(topicId))
                                }
                            },
                            onTopicKeywordClick = { keyword ->
                                pushSearchRouteInNavigation3(keyword)
                            },
                            onArticleClick = { articleId, title ->
                                pushNavigation3Key(
                                    BiliPaiNavKey.ArticleDetail(articleId = articleId, title = title)
                                )
                            },
                            onLiveClick = { roomId, title, uname ->
                                navigateToSystemCardWindowOrPush(
                                    BiliPaiNavKey.Live(roomId = roomId.toString(), title = title, uname = uname)
                                )
                            },
                            onMusicClick = { musicId ->
                                if (musicId > 0L) pushNavigation3Key(BiliPaiNavKey.MusicDetail(musicId))
                            },
                            onCollectionClick = { mediaId, ownerMid, title, url ->
                                resolveDynamicCollectionTarget(mediaId, ownerMid, title, url)?.let { pushNavigation3Key(it) }
                            },
                            onCourseClick = { url, title ->
                                val courseNav = com.android.purebilibili.feature.bangumi.policy.parseCourseNavigation(url)
                                if (courseNav != null) {
                                    pushNavigation3Key(
                                        BiliPaiNavKey.BangumiPlayer(
                                            seasonId = courseNav.seasonId,
                                            epId = courseNav.epId,
                                            isCourse = true
                                        )
                                    )
                                } else if (url.isNotBlank()) {
                                    pushNavigation3Key(BiliPaiNavKey.Web(url = url, title = title))
                                }
                            },
                            onDynamicDetailClick = { targetDynamicId ->
                                pushNavigation3Key(BiliPaiNavKey.DynamicDetail(targetDynamicId))
                            },
                        )
                    }
                }

                @Composable
                fun RenderSpaceDestination(
                    spaceKey: BiliPaiNavKey.Space,
                    contentReady: Boolean = true,
                    onBack: () -> Unit,
                ) {
                    com.android.purebilibili.feature.space.SpaceScreen(
                        mid = spaceKey.mid,
                        targetBvid = spaceKey.targetBvid,
                        onWebVideosClick = { name, type, id ->
                            pushNavigation3Key(BiliPaiNavKey.SpaceWebVideos(spaceKey.mid, name, type, id))
                        },
                        contentTransitionReady = contentReady,
                        onBack = onBack,
                        onCommentLinkClick = ::openDynamicContentLinkInNavigation3,
                        onVideoClick = { bvid, cid, resumePositionMs ->
                            navigateToVideoInNavigation3(
                                bvid = bvid,
                                cid = cid,
                                coverUrl = "",
                                resumePositionMs = resumePositionMs,
                                // UP 主页投稿列表已预取过判定，命中则首帧直接进竖屏。
                                initialVertical = com.android.purebilibili.data.repository.VideoRepository
                                    .getCachedVerticalFlag(bvid) ?: false,
                                sourceRoute = spaceKey.toLegacyRoute()
                            )
                        },
                        onAudioClick = { sid ->
                            pushNavigation3Key(BiliPaiNavKey.MusicDetail(sid))
                        },
                        onMatchClick = { contestId ->
                            pushNavigation3Key(BiliPaiNavKey.MatchInfo(contestId))
                        },
                        onBangumiClick = { seasonId ->
                            if (seasonId > 0L) {
                                navigateToSystemCardWindowOrPush(BiliPaiNavKey.BangumiDetail(seasonId = seasonId))
                            }
                        },
                        onCheeseClick = { seasonId ->
                            if (seasonId > 0L) {
                                pushNavigation3Key(
                                    BiliPaiNavKey.BangumiPlayer(
                                        seasonId = seasonId,
                                        epId = 0L,
                                        isCourse = true
                                    )
                                )
                            }
                        },
                        onAccountPageClick = { page ->
                            pushNavigation3Key(when (page) {
                                com.android.purebilibili.feature.space.SpaceAccountPage.EDIT_PROFILE -> BiliPaiNavKey.ProfileAccountEdit
                                com.android.purebilibili.feature.space.SpaceAccountPage.LOGIN_ACTIVITY -> BiliPaiNavKey.LoginActivitySettings
                                com.android.purebilibili.feature.space.SpaceAccountPage.COINS -> BiliPaiNavKey.AccountLedger(com.android.purebilibili.data.model.AccountLedgerKind.COINS)
                                com.android.purebilibili.feature.space.SpaceAccountPage.EXPERIENCE -> BiliPaiNavKey.AccountLedger(com.android.purebilibili.data.model.AccountLedgerKind.EXPERIENCE)
                                com.android.purebilibili.feature.space.SpaceAccountPage.PRIVACY -> BiliPaiNavKey.SpacePrivacySettings
                            })
                        },
                        onWebClick = { url, title ->
                            navigateToSystemCardWindowOrPush(BiliPaiNavKey.Web(url = url, title = title))
                        },
                        onLiveClick = { roomId, title, uname ->
                            if (roomId > 0L) {
                                navigateToSystemCardWindowOrPush(
                                    BiliPaiNavKey.Live(
                                        roomId = roomId.toString(),
                                        title = title,
                                        uname = uname
                                    )
                                )
                            }
                        },
                        onDynamicDetailClick = { dynamicId ->
                            pushNavigation3Key(BiliPaiNavKey.DynamicDetail(dynamicId))
                        },
                        onTopicClick = { topicId ->
                            if (topicId > 0L) {
                                pushNavigation3Key(BiliPaiNavKey.TopicDetail(topicId))
                            }
                        },
                        onTopicKeywordClick = { keyword ->
                            pushSearchRouteInNavigation3(keyword)
                        },
                        onArticleCollectionClick = { id, title ->
                            pushNavigation3Key(BiliPaiNavKey.ArticleCollection(id, title))
                        },
                        onArticleClick = { articleId, title ->
                            openArticleInNavigation3(articleId, title)
                        },
                        onViewAllClick = { type, id, mid, title, ownerName ->
                            if (type.equals("coin", ignoreCase = true)) {
                                pushNavigation3Key(
                                    BiliPaiNavKey.LikedVideos(
                                        mid = mid,
                                        ownerName = ownerName,
                                        isCoinArchive = true,
                                    )
                                )
                            } else if (type.equals("like", ignoreCase = true) || type.equals("liked", ignoreCase = true)) {
                                pushNavigation3Key(
                                    BiliPaiNavKey.LikedVideos(
                                        mid = mid,
                                        ownerName = ownerName
                                    )
                                )
                            } else {
                                pushNavigation3Key(
                                    BiliPaiNavKey.SeasonSeriesDetail(
                                        type = type,
                                        id = id,
                                        mid = mid,
                                        title = title,
                                        ownerName = ownerName
                                    )
                                )
                            }
                        },
                        onLikedVideosClick = { upMid, upName ->
                            pushNavigation3Key(
                                BiliPaiNavKey.LikedVideos(
                                    mid = upMid,
                                    ownerName = upName
                                )
                            )
                        },
                        onMessageClick = { talkerId, userName, userFace ->
                            pushNavigation3Key(
                                BiliPaiNavKey.Chat(
                                    talkerId = talkerId,
                                    sessionType = 1,
                                    userName = userName,
                                    userFace = userFace
                                )
                            )
                        },
                        onFollowingClick = { followingMid ->
                            pushNavigation3Key(BiliPaiNavKey.Following(followingMid))
                        },
                        onFansClick = { fansMid ->
                            pushNavigation3Key(
                                BiliPaiNavKey.Following(mid = fansMid, fans = true)
                            )
                        },
                        onUpowerRankClick = { upMid, upName, upCount ->
                            pushNavigation3Key(
                                BiliPaiNavKey.UpowerRank(
                                    mid = upMid,
                                    name = upName,
                                    count = upCount
                                )
                            )
                        },
                        onMemberGuardClick = { guardMid, guardName, guardCount ->
                            pushNavigation3Key(
                                BiliPaiNavKey.MemberGuard(
                                    mid = guardMid,
                                    name = guardName,
                                    count = guardCount
                                )
                            )
                        },
                        viewModel = androidx.lifecycle.viewmodel.compose.viewModel(key = "space:${spaceKey.mid}"),
                        sharedTransitionScope = null,
                        animatedVisibilityScope = null
                    )
                }

                @Composable
                fun RenderBangumiDestination(
                    bangumiKey: BiliPaiNavKey.BangumiDetail,
                    onBack: () -> Unit,
                    onSeasonChange: (Long) -> Unit,
                    contentReady: Boolean = true,
                ) {
                    com.android.purebilibili.feature.bangumi.BangumiDetailScreen(
                        seasonId = bangumiKey.seasonId,
                        viewModel = androidx.lifecycle.viewmodel.compose.viewModel(key = "bangumi:${bangumiKey.seasonId}"),
                        contentTransitionReady = contentReady,
                        epId = bangumiKey.epId,
                        mediaId = bangumiKey.mediaId,
                        onBack = onBack,
                        onEpisodeClick = { actionSeasonId, episode ->
                            navigateToSystemCardWindowOrPush(
                                com.android.purebilibili.feature.bangumi.resolveBangumiEpisodeNavKey(
                                    seasonId = actionSeasonId,
                                    episode = episode,
                                )
                            )
                        },
                        onSeasonClick = onSeasonChange,
                        onReviewsClick = { mediaId, title ->
                            if (mediaId > 0L) {
                                pushNavigation3Key(
                                    BiliPaiNavKey.BangumiReview(
                                        mediaId = mediaId,
                                        title = title
                                    )
                                )
                            }
                        },
                        onUserClick = { mid -> pushNavigation3Key(BiliPaiNavKey.Space(mid)) }
                    )
                }

                val esportsHomeKey = BiliPaiNavKey.Web(
                    url = buildEsportsMatchHomeUrl(dark = com.android.purebilibili.core.ui.isAppInDarkTheme()),
                    title = stringResource(R.string.w15_match_esports),
                    mobileUserAgent = true,
                )

                fun openEsportsDestination(target: BiliPaiNavKey) {
                    if (navigation3BackStack.getOrNull(navigation3BackStack.lastIndex - 1) == target) {
                        performSystemBackAction()
                    } else {
                        pushNavigation3Key(target)
                    }
                }

                @Composable
                fun RenderHomeEntryContent(key: BiliPaiNavKey, isBottomPagerPageActive: Boolean, isBottomPagerPageVisibleDuringNavigation: Boolean) {
                    HomeScreen(
                        dockFeed = homeDockFeed,
                        viewModel = homeViewModel,
                        homeTopTabSettings = homeTopTabSettings,
                        availableFeedWidth = companionFeedWidth,
                        onWeeklySeriesClick = { pushNavigation3Key(BiliPaiNavKey.WeeklySeries()) },
                        onVideoClick = { request, onNavigationCommitted ->
                            navigateToHomeVideoInNavigation3(request, onNavigationCommitted)
                        },
                        companionPaneEnabled = videoCompanionEnabled,
                        onCompanionVideoClick = { request -> navigateToHomeVideoInNavigation3(request) },
                        onProfileClick = { pushNavigation3Target(BiliPaiNavKey.Profile) },
                        onDrawerProfileClick = { avatarSize ->
                            pushNavigation3Target(BiliPaiNavKey.Profile) {
                                inAppProfileAvatarEntrance = ProfileAvatarEntrance(avatarSize)
                            }
                        },
                        onLogout = {
                            coroutineScope.launch {
                                com.android.purebilibili.data.repository.SessionRepository.signOut(context)
                                com.android.purebilibili.core.util.AnalyticsHelper.syncUserContext(
                                    mid = null,
                                    isVip = false,
                                    privacyModeEnabled = SettingsManager.isPrivacyModeEnabledSync(context)
                                )
                                com.android.purebilibili.core.util.AnalyticsHelper.logLogout()
                                homeViewModel.refresh()
                            }
                        },
                        onAccountSwitchClick = if (
                            appNavigationSettings.sidebarAccountSwitcherEnabled
                        ) {
                            { sidebarAccountSwitcherVisible = true }
                        } else {
                            null
                        },
                        onSettingsClick = { pushNavigation3Target(BiliPaiNavKey.Settings) },
                        onHeaderNavigate = { target, control, recordSource ->
                            latestOpenHomeTopAction.value(target, control, recordSource)
                        },
                        headerReturn = homeHeaderReturn,
                        onPluginsClick = { pushNavigation3Key(BiliPaiNavKey.PluginsSettings()) },
                        onDynamicClick = { pushNavigation3Target(BiliPaiNavKey.Dynamic) },
                        onHistoryClick = { pushNavigation3Target(BiliPaiNavKey.History) },
                        onPartitionClick = { pushNavigation3Key(BiliPaiNavKey.Partition) },
                        partitionVideoSourceRoute = ScreenRoutes.Partition.route,
                        onPartitionVideoClick = { video ->
                            navigateToVideoInNavigation3(
                                bvid = video.bvid,
                                cid = video.cid,
                                coverUrl = video.pic,
                                initialVertical = video.isVertical,
                                sourceRoute = ScreenRoutes.Partition.route
                            )
                        },
                        onLiveClick = { roomId, title, uname ->
                            navigateToSystemCardWindowOrPush(BiliPaiNavKey.Live(roomId = roomId.toString(), title = title, uname = uname))
                        },
                        onBangumiClick = { initialType ->
                            pushNavigation3Target(BiliPaiNavKey.Bangumi(initialType))
                        },
                        onCategoryClick = { tid, name ->
                            pushNavigation3Target(BiliPaiNavKey.Category(tid, name))
                        },
                        onFavoriteClick = { pushNavigation3Target(BiliPaiNavKey.Favorite) },
                        onLikedVideosClick = { pushNavigation3Target(BiliPaiNavKey.LikedVideos()) },
                        onLiveListClick = { pushNavigation3Target(BiliPaiNavKey.LiveList) },
                        onLiveSearchClick = { pushNavigation3Key(BiliPaiNavKey.LiveSearch) },
                        onLiveMatchClick = { openEsportsDestination(esportsHomeKey) },
                        liveMatchTarget = esportsHomeKey,
                        onLiveAreaClick = { pushNavigation3Key(BiliPaiNavKey.LiveArea) },
                        onLiveFollowingClick = { pushNavigation3Key(BiliPaiNavKey.LiveFollowing) },
                        onLiveAreaDetailClick = { parentAreaId, areaId, title ->
                            pushNavigation3Key(
                                BiliPaiNavKey.LiveAreaDetail(
                                    parentAreaId = parentAreaId,
                                    areaId = areaId,
                                    title = title
                                )
                            )
                        },
                        onBangumiSeasonClick = { seasonId ->
                            navigateToSystemCardWindowOrPush(BiliPaiNavKey.BangumiDetail(seasonId = seasonId))
                        },
                        onOpenFavoritePgc = ::openFavoritePgc,
                        onBangumiEpisodeClick = { seasonId, epId ->
                            navigateToSystemCardWindowOrPush(
                                BiliPaiNavKey.BangumiDetail(seasonId = seasonId, epId = epId)
                            )
                        },
                        onWatchLaterClick = { pushNavigation3Target(BiliPaiNavKey.WatchLater) },
                        onDownloadClick = { pushNavigation3Target(BiliPaiNavKey.DownloadList) },
                        onInboxClick = { pushNavigation3Target(BiliPaiNavKey.Inbox) },
                        onListenVideoClick = { pushNavigation3Target(BiliPaiNavKey.ListenVideo) },
                        onStoryClick = { pushNavigation3Key(BiliPaiNavKey.Story()) },
                        onSpaceClick = { mid ->
                            pushNavigation3Target(BiliPaiNavKey.Space(mid))
                        },
                        globalHazeState = mainHazeState,
                        // 保留首页布局供卡片落位，过渡结束后再恢复 Pager/锚点及业务工作。
                        // 玻璃与原生材质共用活跃门控，不改变各自布局和视觉参数。
                        isTopLevelActive = isBottomPagerPageActive && !hasPendingExternalNavigation &&
                            currentNavigation3Key == BiliPaiNavKey.MainHost &&
                            currentBottomNavItem == BottomNavItem.HOME,
                        pageOnScreen = feedPaneVisible && currentNavigation3Key == BiliPaiNavKey.MainHost &&
                            currentBottomNavItem == BottomNavItem.HOME,
                        visibleDuringNavigation = isBottomPagerPageVisibleDuringNavigation,
                        isReturningFromVideoDetail = navigation3ReturnSession.isReturningFromDetail,
                        isQuickReturningFromVideoDetail = navigation3ReturnSession.isQuickReturnFromDetail,
                        onVideoDetailReturnAnimationConsumed = {
                            navigation3ReturnSession = navigation3ReturnSession.clearReturning()
                        },
                        onRecoverStaleTransitionGate = {
                            if (navigation3ReturnSession.isReturningFromDetail) {
                                navigation3ReturnSession = navigation3ReturnSession.clearReturning()
                            }
                            forceCardTransitionResetSignal += 1
                            navigationSettleTimedOut = true
                        },
                    )
                }

                @Composable
                fun RenderListenVideoEntryContent(key: BiliPaiNavKey) {
                    ListenVideoRoute(
                        onPlayFromHistory = { bvid, cid, positionMs ->
                            pushNavigation3Key(
                                BiliPaiNavKey.AudioMode(
                                    sourceBvid = bvid,
                                    sourceCid = cid,
                                    sourceResumePositionMs = positionMs,
                                    autoPlayOnEntry = true,
                                )
                            )
                        },
                        onPlayCollection = { mediaId, seasonId, title ->
                            pushNavigation3Key(
                                BiliPaiNavKey.AudioMode(
                                    collectionMediaId = mediaId,
                                    collectionSeasonId = seasonId,
                                    collectionTitle = title,
                                    autoPlayOnEntry = true,
                                )
                            )
                        },
                        onNowPlayingClick = { bvid, _ ->
                            pushNavigation3Key(
                                BiliPaiNavKey.AudioMode(sourceBvid = bvid)
                            )
                        },
                        onPlayTracks = { tracks, clickedBvid ->
                            val blocked = com.android.purebilibili.core.store.ListenVideoBlacklistStore.currentBlockedBvids()
                            val playableTracks = if (blocked.isEmpty()) {
                                tracks
                            } else {
                                tracks.filter { track ->
                                    val bvid = track.bvid.trim()
                                    bvid == clickedBvid.trim() || bvid !in blocked
                                }
                            }
                            val selection = resolveListenVideoPlaybackSelection(
                                tracks = playableTracks,
                                clickedBvid = clickedBvid
                            )
                            if (selection.items.isNotEmpty() && selection.startIndex >= 0) {
                                PlaylistManager.setExternalPlaylist(
                                    items = selection.items,
                                    startIndex = selection.startIndex,
                                    source = ExternalPlaylistSource.FAVORITE
                                )
                                val clickedTrack = tracks.firstOrNull {
                                    it.bvid == clickedBvid
                                }
                                pushNavigation3Key(
                                    BiliPaiNavKey.AudioMode(
                                        sourceBvid = clickedBvid,
                                        sourceCid = clickedTrack?.cid ?: 0L,
                                        autoPlayOnEntry = true,
                                    )
                                )
                            }
                        },
                        onPlayPlaylistItems = { items, startIndex, shuffle ->
                            if (items.isNotEmpty()) {
                                val resolvedIndex = if (shuffle && items.size > 1) {
                                    kotlin.random.Random.nextInt(items.size)
                                } else {
                                    startIndex.coerceIn(0, items.lastIndex)
                                }
                                PlaylistManager.setExternalPlaylist(
                                    items = items,
                                    startIndex = resolvedIndex,
                                    source = ExternalPlaylistSource.FAVORITE,
                                )
                                if (shuffle) {
                                    PlaylistManager.setShuffleEnabled(true)
                                }
                                val target = items[resolvedIndex]
                                pushNavigation3Key(
                                    BiliPaiNavKey.AudioMode(
                                        sourceBvid = target.bvid,
                                        sourceCid = target.cid,
                                        autoPlayOnEntry = true,
                                    )
                                )
                            }
                        },
                        onLogin = { pushNavigation3Key(BiliPaiNavKey.Login) }
                    )
                }

                @Composable
                fun RenderHistoryEntryContent(key: BiliPaiNavKey, isBottomPagerPageActive: Boolean, isBottomPagerHosted: Boolean) {
                    val historyViewModel: HistoryViewModel = viewModel()
                    val historySearchKey = key as? BiliPaiNavKey.HistorySearch
                    // Keep a history browsing session through playback and return.
                    // Background-work availability changes during card transitions
                    // must not trigger a new server ordering.
                    val historySessionSelected = !isBottomPagerHosted ||
                        currentBottomNavItem == BottomNavItem.HISTORY
                    androidx.compose.runtime.LaunchedEffect(
                        historyViewModel,
                        historySessionSelected,
                        historyBrowsingSessionKey,
                    ) {
                        if (historySessionSelected) {
                            historyViewModel.enterBrowsingSession(
                                sessionKey = historyBrowsingSessionKey.takeIf { isBottomPagerHosted }
                            )
                        }
                    }
                    CommonListScreen(
                        viewModel = historyViewModel,
                        onBack = { performSystemBackAction() },
                        onGoToLogin = { pushNavigation3Key(BiliPaiNavKey.Login) },
                        globalHazeState = mainHazeState,
                        scrollToTopChannel = historyScrollChannel,
                        isCurrentPage = isBottomPagerPageActive,
                        initialSearchQuery = historySearchKey?.query.orEmpty(),
                        isSearchDestination = historySearchKey != null,
                        onOpenSearchDestination = null,
                        listScopedSearchChannel = historyListScopedSearchChannel.takeIf { isBottomPagerHosted },
                        onRecapUpsClick = { window, stats ->
                            pushNavigation3Key(
                                BiliPaiNavKey.PersonalRecapUps(
                                    window = window,
                                    stats = stats.copy(watchTimestampsMs = emptyList()),
                                )
                            )
                        },
                        onOpenPersonalRecap = {
                            pushNavigation3Key(BiliPaiNavKey.PersonalRecap)
                        },
                        onOpenAiAnalysis = {
                            com.android.purebilibili.feature.settings.AssistantPersonalContextEntryBus.stage(
                                com.android.purebilibili.feature.settings.AssistantPersonalContextEntryRequest(
                                    source = com.android.purebilibili.feature.settings.PersonalContextSource.WATCH_HISTORY,
                                    accountGeneration = com.android.purebilibili.core.store.TokenManager.accountIdentity.value.generation,
                                )
                            )
                            pushNavigation3Key(BiliPaiNavKey.SettingsAssistant)
                        },
                        onUpClick = { mid -> pushNavigation3Target(BiliPaiNavKey.Space(mid)) },
                        onVideoClick = { lookupKey, cid, cover, isVertical ->
                            val historyItem = historyViewModel.getHistoryItem(lookupKey)
                            val resolvedCid = resolveHistoryPlaybackCid(
                                clickedCid = cid,
                                historyItem = historyItem
                            )
                            val resumePositionMs = resolveHistoryResumePositionMs(historyItem)
                            when (resolveHistoryNavigationKind(historyItem)) {
                                HistoryNavigationKind.PGC -> {
                                    val target = historyItem?.let(::resolveHistoryCardContainerTarget)
                                    if (target != null) {
                                        navigateToSystemCardWindowOrPush(target)
                                    } else {
                                        navigateToVideoInNavigation3(
                                            lookupKey,
                                            resolvedCid,
                                            cover,
                                            resumePositionMs = resumePositionMs,
                                            initialVertical = isVertical,
                                            sourceRoute = ScreenRoutes.History.route
                                        )
                                    }
                                }
                                HistoryNavigationKind.CHEESE -> {
                                    if (historyItem != null && (historyItem.seasonId > 0 || historyItem.epid > 0)) {
                                        pushNavigation3Key(
                                            BiliPaiNavKey.BangumiPlayer(
                                                seasonId = historyItem.seasonId,
                                                epId = historyItem.epid,
                                                resumePositionMs = resumePositionMs,
                                                isCourse = true
                                            )
                                        )
                                    } else {
                                        navigateToVideoInNavigation3(
                                            lookupKey,
                                            resolvedCid,
                                            cover,
                                            resumePositionMs = resumePositionMs,
                                            initialVertical = isVertical,
                                            sourceRoute = ScreenRoutes.History.route
                                        )
                                    }
                                }
                                HistoryNavigationKind.LIVE -> {
                                    if (historyItem != null && historyItem.roomId > 0) {
                                        pushNavigation3Target(
                                            BiliPaiNavKey.Live(
                                                roomId = historyItem.roomId.toString(),
                                                title = historyItem.videoItem.title,
                                                uname = historyItem.videoItem.owner.name
                                            )
                                        )
                                    } else {
                                        navigateToVideoInNavigation3(
                                            lookupKey,
                                            resolvedCid,
                                            cover,
                                            resumePositionMs = resumePositionMs,
                                            initialVertical = isVertical,
                                            sourceRoute = ScreenRoutes.History.route
                                        )
                                    }
                                }
                                HistoryNavigationKind.ARTICLE -> {
                                    openArticleInNavigation3(
                                        historyItem?.videoItem?.id ?: 0L,
                                        historyItem?.videoItem?.title.orEmpty(),
                                    )
                                }
                                HistoryNavigationKind.VIDEO -> {
                                    navigateToVideoInNavigation3(
                                        lookupKey,
                                        resolvedCid,
                                        cover,
                                        resumePositionMs = resumePositionMs,
                                        initialVertical = isVertical,
                                        sourceRoute = ScreenRoutes.History.route
                                    )
                                }
                            }
                        }
                    )
                }

                @Composable
                fun RenderDynamicEntryContent(
                    key: BiliPaiNavKey,
                    isBottomPagerPageActive: Boolean,
                    isBottomPagerHosted: Boolean,
                ) {
                    // 只有当前真正在前台的动态页实例收集通道，避免 pager 页与独立 Dynamic
                    // 路由两个实例竞争同一条 CONFLATED channel，把关键词交给隐藏实例。
                    val receivesDynamicScope = (isBottomPagerHosted && currentNavigation3Key == BiliPaiNavKey.MainHost) ||
                        (key == BiliPaiNavKey.Dynamic && currentNavigation3Key == BiliPaiNavKey.Dynamic)
                    DynamicScreen(
                        viewModel = dynamicViewModel,
                        listScopedSearchChannel = dynamicListScopedSearchChannel.takeIf { receivesDynamicScope },
                        dynamicUserSelectionChannel = dynamicUserSelectionChannel.takeIf { receivesDynamicScope },
                        onOpenLink = ::openDynamicContentLinkInNavigation3,
                        isCurrentPage = isBottomPagerPageActive,
                        onVideoClick = { bvid ->
                            navigateToVideoInNavigation3(
                                bvid = bvid,
                                cid = 0L,
                                coverUrl = "",
                                // 动态里的视频同样优先用预取缓存，命中则首帧直接进竖屏。
                                initialVertical = com.android.purebilibili.data.repository.VideoRepository
                                    .getCachedVerticalFlag(bvid) ?: false,
                                sourceRoute = ScreenRoutes.Dynamic.route
                            )
                        },
                        onBangumiClick = { seasonId, epId ->
                            if (seasonId > 0L || epId > 0L) {
                                if (epId > 0L) {
                                    // 动态里的番剧卡带集数信息，直接播放该集
                                    navigateToSystemCardWindowOrPush(
                                        BiliPaiNavKey.BangumiPlayer(
                                            seasonId = seasonId,
                                            epId = epId
                                        )
                                    )
                                } else {
                                    navigateToSystemCardWindowOrPush(BiliPaiNavKey.BangumiDetail(seasonId = seasonId, epId = epId))
                                }
                            }
                        },
                        onArticleClick = { articleId, title ->
                            openArticleInNavigation3(articleId, title)
                        },
                        onDynamicDetailClick = { dynamicId ->
                            pushNavigation3Target(BiliPaiNavKey.DynamicDetail(dynamicId))
                        },
                        onUserClick = { mid -> pushNavigation3Target(BiliPaiNavKey.Space(mid)) },
                        onTopicClick = { topicId ->
                            if (topicId > 0L) {
                                pushNavigation3Key(BiliPaiNavKey.TopicDetail(topicId))
                            }
                        },
                        onTopicKeywordClick = { keyword ->
                            pushSearchRouteInNavigation3(keyword)
                        },
                        onLiveClick = { roomId, title, uname ->
                            navigateToSystemCardWindowOrPush(BiliPaiNavKey.Live(roomId = roomId.toString(), title = title, uname = uname))
                        },
                        onMusicClick = { musicId ->
                            if (musicId > 0L) pushNavigation3Key(BiliPaiNavKey.MusicDetail(musicId))
                        },
                        onCollectionClick = { mediaId, ownerMid, title, url ->
                            resolveDynamicCollectionTarget(mediaId, ownerMid, title, url)?.let { pushNavigation3Key(it) }
                        },
                        onCourseClick = { url, title ->
                            val courseNav = com.android.purebilibili.feature.bangumi.policy.parseCourseNavigation(url)
                            if (courseNav != null) {
                                pushNavigation3Key(
                                    BiliPaiNavKey.BangumiPlayer(
                                        seasonId = courseNav.seasonId,
                                        epId = courseNav.epId,
                                        isCourse = true
                                    )
                                )
                            } else if (url.isNotBlank()) {
                                pushNavigation3Key(BiliPaiNavKey.Web(url = url, title = title))
                            }
                        },
                        onBack = { pushNavigation3Target(BiliPaiNavKey.Home) },
                        onLoginClick = { pushNavigation3Key(BiliPaiNavKey.Login) },
                        onHomeClick = { pushNavigation3Target(BiliPaiNavKey.Home) },
                        onOpenWatchLaterPage = { pushNavigation3Key(BiliPaiNavKey.WatchLater) },
                        onOpenHistoryPage = { pushNavigation3Key(BiliPaiNavKey.History) },
                        publishSkinDecoration = dynamicPublishSkinDecoration,
                        globalHazeState = mainHazeState
                    )
                }

                @Composable
                fun RenderSearchEntryContent(key: BiliPaiNavKey) {
                    val homeUser by homeViewModel.user.collectAsStateWithLifecycle(
                        context = kotlin.coroutines.EmptyCoroutineContext
                    )
                    val searchKey = key as? BiliPaiNavKey.Search
                    val initialSearchKeyword = searchKey?.keyword?.takeIf { it.isNotBlank() }
                        ?: effectiveInitialSearchKeyword.orEmpty()
                    com.android.purebilibili.feature.search.SearchResultContainerHost(
                        content = { openUpResult, openBangumiResult, _, sourceVisible ->
                            SearchScreen(
                                userFace = homeUser.face,
                                initialKeyword = initialSearchKeyword,
                                onInitialKeywordConsumed = consumeInitialSearchKeyword,
                                entryMotionSource = searchEntryMotionSource,
                                entryMotionKey = searchEntryMotionKey,
                                onEntryMotionConsumed = { consumedKey ->
                                    if (consumedKey == searchEntryMotionKey) {
                                        searchEntryMotionSource = SearchEntryMotionSource.NONE
                                    }
                                },
                                isReturningFromVideoDetail = navigation3ReturnSession.isReturningFromDetail,
                                isQuickReturningFromVideoDetail =
                                    navigation3ReturnSession.isQuickReturnFromDetail,
                                onVideoDetailReturnAnimationConsumed = {
                                    navigation3ReturnSession = navigation3ReturnSession.clearReturning()
                                },
                                onBack = { performSystemBackAction() },
                                onOpenTrending = { pushNavigation3Key(BiliPaiNavKey.SearchTrending) },
                                onWatchLaterClick = { pushNavigation3Key(BiliPaiNavKey.WatchLater) },
                                onOpenSearchLink = ::openBilibiliLinkInNavigation3,
                                onNavigateSearchTarget = { target ->
                                    openBilibiliNativeTargetInNavigation3(target)
                                },
                                onVideoClick = { bvid, cid, coverUrl, isVertical ->
                                    navigateToVideoInNavigation3(
                                        bvid = bvid,
                                        cid = cid,
                                        coverUrl = coverUrl,
                                        initialVertical = isVertical,
                                        sourceRoute = ScreenRoutes.Search.route
                                    )
                                },
                                onWebClick = { url, title ->
                                    pushNavigation3Target(BiliPaiNavKey.Web(url = url, title = title))
                                },
                                onUpClick = { mid -> pushNavigation3Target(BiliPaiNavKey.Space(mid)) },
                                onBangumiClick = { seasonId ->
                                    if (seasonId > 0L) {
                                        navigateToSystemCardWindowOrPush(BiliPaiNavKey.BangumiDetail(seasonId = seasonId))
                                    }
                                },
                                onUpResultClick = openUpResult,
                                onBangumiResultClick = openBangumiResult,
                                backEnabled = sourceVisible,
                                publishBottomBarScroll = bottomBarCanMount && isBottomBarSearchSelected &&
                                    currentNavigation3Key == key,
                                reselectChannel = scrollChannels.searchReselectChannel.takeIf {
                                    currentNavigation3Key == key
                                },
                                onCheeseClick = { seasonId, epId ->
                                    pushNavigation3Key(
                                        BiliPaiNavKey.BangumiPlayer(
                                            seasonId = seasonId,
                                            epId = epId,
                                            isCourse = true
                                        )
                                    )
                                },
                                onLiveClick = { roomId, title, uname ->
                                    navigateToSystemCardWindowOrPush(BiliPaiNavKey.Live(roomId = roomId.toString(), title = title, uname = uname))
                                },
                                onTopicClick = { topicId ->
                                    if (topicId > 0L) {
                                        pushNavigation3Key(BiliPaiNavKey.TopicDetail(topicId))
                                    }
                                },
                                onArticleClick = { articleId, title ->
                                    openArticleInNavigation3(articleId, title)
                                },
                                onAvatarClick = {
                                    if (homeUser.isLogin) {
                                        pushNavigation3Target(BiliPaiNavKey.Profile)
                                    } else {
                                        pushNavigation3Key(BiliPaiNavKey.Login)
                                    }
                                }
                            )
                        },
                        destination = { target, close, replace, ready, modifier ->
                            Box(modifier) {
                                when (target.kind) {
                                    com.android.purebilibili.feature.search.SearchCardKind.UP ->
                                        RenderSpaceDestination(BiliPaiNavKey.Space(target.id), contentReady = ready, onBack = close)
                                    com.android.purebilibili.feature.search.SearchCardKind.BANGUMI ->
                                        RenderBangumiDestination(
                                            BiliPaiNavKey.BangumiDetail(target.id),
                                            onBack = close,
                                            onSeasonChange = { replace(target.copy(id = it)) },
                                            contentReady = ready,
                                        )
                                    com.android.purebilibili.feature.search.SearchCardKind.ARTICLE ->
                                        ArticleDetailScreen(
                                            articleId = target.id,
                                            initialTitle = target.title,
                                            onAdjacentArticleClick = { id, title ->
                                                if (id > 0L && id != target.id) replace(target.copy(id = id, title = title))
                                            },
                                            onArticleClick = { id, title -> pushNavigation3Key(BiliPaiNavKey.ArticleDetail(id, title)) },
                                            onCollectionClick = { id, title, current ->
                                                replaceNavigation3BackStack(openReadingArticleCollection(
                                                    navigation3BackStack, id, title, current,
                                                ))
                                            },
                                            onLinkClick = { url -> openBilibiliLinkInNavigation3(url) },
                                            onOpenWeb = { url -> pushNavigation3Key(BiliPaiNavKey.Web(url, localizedString(R.string.w15_article, "专栏"))) },
                                            contentTransitionReady = ready,
                                            backHandlerEnabled = false,
                                            onBack = { close() },
                                            onUserClick = { mid ->
                                                if (mid > 0L) pushNavigation3Key(BiliPaiNavKey.Space(mid))
                                            },
                                        )
                                    com.android.purebilibili.feature.search.SearchCardKind.DYNAMIC ->
                                        RenderDynamicDestination(
                                            BiliPaiNavKey.DynamicDetail(target.dynamicId),
                                            contentReady = ready,
                                            onBack = close,
                                        )
                                }
                            }
                        },
                    )
                }

                @Composable
                fun RenderSearchTrendingEntryContent(key: BiliPaiNavKey) {
                    com.android.purebilibili.feature.search.SearchTrendingScreen(
                        onBack = { performSystemBackAction() },
                        onKeywordClick = submitSearchKeywordInNavigation3
                    )
                }

                @Composable
                fun RenderTopicDetailEntryContent(key: BiliPaiNavKey) {
                    val topicKey = key as BiliPaiNavKey.TopicDetail
                    com.android.purebilibili.feature.search.TopicDetailScreen(
                        topicId = topicKey.topicId,
                        onBack = { performSystemBackAction() },
                        onVideoClick = { bvid -> navigateToVideoInNavigation3(bvid, 0L, "") },
                        onBangumiClick = { seasonId, epId ->
                            if (seasonId > 0L || epId > 0L) {
                                if (epId > 0L) {
                                    // 动态里的番剧卡带集数信息，直接播放该集
                                    navigateToSystemCardWindowOrPush(
                                        BiliPaiNavKey.BangumiPlayer(
                                            seasonId = seasonId,
                                            epId = epId
                                        )
                                    )
                                } else {
                                    navigateToSystemCardWindowOrPush(
                                        BiliPaiNavKey.BangumiDetail(seasonId = seasonId, epId = epId)
                                    )
                                }
                            }
                        },
                        onUserClick = { mid -> pushNavigation3Key(BiliPaiNavKey.Space(mid)) },
                        onMatchClick = { contestId ->
                            pushNavigation3Key(BiliPaiNavKey.MatchInfo(contestId))
                        },
                        onTopicClick = { nestedTopicId ->
                            if (nestedTopicId > 0L) {
                                pushNavigation3Key(BiliPaiNavKey.TopicDetail(nestedTopicId))
                            }
                        },
                        onTopicKeywordClick = { keyword ->
                            pushSearchRouteInNavigation3(keyword)
                        },
                        onLiveClick = { roomId, title, uname ->
                            navigateToSystemCardWindowOrPush(BiliPaiNavKey.Live(roomId = roomId.toString(), title = title, uname = uname))
                        },
                        onMusicClick = { musicId ->
                            if (musicId > 0L) pushNavigation3Key(BiliPaiNavKey.MusicDetail(musicId))
                        },
                        onCollectionClick = { mediaId, ownerMid, title, url ->
                            resolveDynamicCollectionTarget(mediaId, ownerMid, title, url)?.let { pushNavigation3Key(it) }
                        },
                        onCourseClick = { url, title ->
                            val courseNav = com.android.purebilibili.feature.bangumi.policy.parseCourseNavigation(url)
                            if (courseNav != null) {
                                pushNavigation3Key(
                                    BiliPaiNavKey.BangumiPlayer(
                                        seasonId = courseNav.seasonId,
                                        epId = courseNav.epId,
                                        isCourse = true
                                    )
                                )
                            } else if (url.isNotBlank()) {
                                pushNavigation3Key(BiliPaiNavKey.Web(url = url, title = title))
                            }
                        },
                        onArticleClick = { articleId, title ->
                            pushNavigation3Key(
                                BiliPaiNavKey.ArticleDetail(articleId = articleId, title = title)
                            )
                        },
                        onDynamicDetailClick = { dynamicId ->
                            pushNavigation3Key(BiliPaiNavKey.DynamicDetail(dynamicId))
                        }
                    )
                }

                @Composable
                fun RenderProfileEntryContent(key: BiliPaiNavKey, isBottomPagerPageActive: Boolean, isBottomPagerHosted: Boolean) {
                    val navigateFromProfile: (BiliPaiNavKey) -> Unit = { target ->
                        pushNavigation3Target(target)
                    }
                    val avatarEntrance = if (key == BiliPaiNavKey.Profile && profileEntrySelected) {
                        inAppProfileAvatarEntrance ?: if (systemWindowEntry == key && !isBottomPagerHosted) {
                            (hostActivity as? com.android.purebilibili.feature.video.VideoActivity)?.profileAvatarEntrance
                        } else null
                    } else null
                    ProfileScreen(
                        avatarEntrance = avatarEntrance,
                        initialEditAccount = key == BiliPaiNavKey.ProfileAccountEdit,
                        isCurrentPage = isBottomPagerPageActive,
                        accountSessionRefreshGeneration = accountSessionRefreshGeneration,
                        onBack = {
                            if (isBottomPagerHosted) pushNavigation3Target(BiliPaiNavKey.Home)
                            else performSystemBackAction()
                        },
                        onGoToLogin = { pushNavigation3Key(BiliPaiNavKey.Login) },
                        onLogoutSuccess = { homeViewModel.refresh() },
                        onAccountSwitchSuccess = { homeViewModel.refresh() },
                        onSettingsClick = { navigateFromProfile(BiliPaiNavKey.Settings) },
                        onAccountLedgerClick = { kind -> pushNavigation3Key(BiliPaiNavKey.AccountLedger(kind)) },
                        onCommentSourceClick = { url -> openBilibiliLinkInNavigation3(url) },
                        onSearchClick = { navigateFromProfile(BiliPaiNavKey.Search()) },
                        onHistoryClick = { navigateFromProfile(BiliPaiNavKey.History) },
                        onAnnualReportClick = { report ->
                            val account = com.android.purebilibili.core.store.TokenManager.accountIdentity.value
                            if ((account.mid ?: 0L) > 0L) navigateToSystemCardWindowOrPush(report)
                            else pushNavigation3Key(BiliPaiNavKey.Login)
                        },
                        onPersonalRecapClick = { pushNavigation3Key(BiliPaiNavKey.PersonalRecap) },
                        showHistoryService = shouldShowProfileHistoryService(
                            visibleBottomBarItems.map { it.name }
                        ),
                        onFavoriteClick = { navigateFromProfile(BiliPaiNavKey.Favorite) },
                        onSubscriptionClick = {
                            pushNavigation3Key(BiliPaiNavKey.FavoriteSubscribed)
                        },
                        onFavoriteFolderClick = { mediaId, ownerMid, title ->
                            pushNavigation3Key(
                                BiliPaiNavKey.SeasonSeriesDetail(
                                    type = "favorite",
                                    id = mediaId,
                                    mid = ownerMid,
                                    title = title
                                )
                            )
                        },
                        onFollowingClick = { mid -> navigateFromProfile(BiliPaiNavKey.Following(mid)) },
                        onFansClick = { mid ->
                            pushNavigation3Key(
                                BiliPaiNavKey.Following(mid = mid, fans = true)
                            )
                        },
                        onDownloadClick = { navigateFromProfile(BiliPaiNavKey.DownloadList) },
                        onWatchLaterClick = { navigateFromProfile(BiliPaiNavKey.WatchLater) },
                        onInboxClick = { navigateFromProfile(BiliPaiNavKey.Inbox) },
                        onVideoClick = { bvid -> navigateToVideoInNavigation3(bvid, 0L, "") },
                        onBangumiClick = { seasonId, epId ->
                            if (seasonId > 0L || epId > 0L) {
                                if (epId > 0L) {
                                    // 动态里的番剧卡带集数信息，直接播放该集
                                    navigateToSystemCardWindowOrPush(
                                        BiliPaiNavKey.BangumiPlayer(
                                            seasonId = seasonId,
                                            epId = epId
                                        )
                                    )
                                } else {
                                    navigateToSystemCardWindowOrPush(
                                        BiliPaiNavKey.BangumiDetail(seasonId = seasonId, epId = epId)
                                    )
                                }
                            }
                        },
                        onBangumiMoreClick = { navigateFromProfile(BiliPaiNavKey.Bangumi(initialType = 1)) },
                        skinBackgroundImagePath = homeUiSkinDecoration?.profileBackgroundImagePath,
                        skinSquaredBackgroundImagePath = homeUiSkinDecoration?.profileSquaredBackgroundImagePath,
                        skinVideoBackgroundPath = homeUiSkinDecoration?.profileVideoBackgroundPath,
                        skinVideoPlayMode = homeUiSkinDecoration?.profileVideoPlayMode,
                        deferImmersiveRenderBudget = resolveBottomPagerRenderBudget(
                            isNavigating = mainBottomPagerState.isNavigating,
                        ).deferProfileImmersiveBackground,
                        scrollToTopChannel = profileScrollChannel
                    )
                }

                @Composable
                fun RenderVideoDetailEntryContent(key: BiliPaiNavKey) {
                    val videoKey = key as BiliPaiNavKey.VideoDetail
                    val activity = context as? android.app.Activity
                    val videoDetailOwner = LocalViewModelStoreOwner.current
                    var isNavigatingToAudioMode by remember(videoKey) { mutableStateOf(false) }
                    DisposableEffect(videoKey, videoDetailOwner) {
                        if (videoDetailOwner != null) {
                            videoDetailViewModelOwners[videoKey] = videoDetailOwner
                        }
                        onDispose {
                            if (videoDetailViewModelOwners[videoKey] === videoDetailOwner) {
                                videoDetailViewModelOwners.remove(videoKey)
                            }
                        }
                    }
                    LaunchedEffect(navigation3BackStack.lastOrNull(), videoKey) {
                        if (navigation3BackStack.lastOrNull() == videoKey) {
                            isNavigatingToAudioMode = false
                        }
                    }
                    val isImmediateVideoBackPreview =
                        navigation3BackStack.getOrNull(
                            navigation3BackStack.lastIndex - 1
                        ) == videoKey
                    val bindVideoBackPreviewPlayer =
                        isImmediateVideoBackPreview &&
                            shouldBindVideoDetailBackPreviewPlayer(
                                currentKey = navigation3BackStack.lastOrNull(),
                                previewKey = videoKey,
                            )
                    val activateVideoBackPreviewPlayback =
                        bindVideoBackPreviewPlayer &&
                            navigation3ReturnSession.isReturningFromDetail
                    val videoDetailPlaybackSessionActive =
                        shouldActivateVideoDetailPlaybackSession(
                            currentKey = navigation3BackStack.lastOrNull(),
                            detailKey = videoKey,
                            isImmediateBackPreview = isImmediateVideoBackPreview,
                            activateBackPreviewPlayback = activateVideoBackPreviewPlayback,
                        )
                    val latestNavTopIsVideo by rememberUpdatedState(
                        navigation3BackStack.lastOrNull() is BiliPaiNavKey.VideoDetail
                    )

                    DisposableEffect(videoKey.bvid) {
                        miniPlayerManager?.isNavigatingToVideo = false
                        miniPlayerManager?.resetNavigationFlag()
                        onVideoDetailEnter()
                        onDispose {
                            val stillInVideoRoute = latestNavTopIsVideo

                            if (!stillInVideoRoute) {
                                onVideoDetailExit()
                            } else {
                                com.android.purebilibili.core.util.Logger.d(
                                    "AppNavigation",
                                    "Skip onVideoDetailExit because Navigation3 destination is still video"
                                )
                            }

                            if (shouldClearReturningStateWhenDisposingVideoDestination(stillInVideoRoute)) {
                                navigation3ReturnSession = navigation3ReturnSession.clearReturning()
                            }

                            if (
                                !stillInVideoRoute &&
                                activity?.isChangingConfigurations != true &&
                                !isNavigatingToAudioMode
                            ) {
                                prepareVideoPlaybackForNavigationExit(
                                    videoKey,
                                    navigation3BackStack.lastOrNull(),
                                )
                            }
                        }
                    }

                    androidx.compose.runtime.SideEffect {
                        if (videoDetailPlaybackSessionActive) {
                            (hostActivity as? com.android.purebilibili.feature.video.VideoActivity)
                                ?.updateOwnedVideoBvid(
                                    resolveVideoDetailKeyForPlaybackExit(
                                        videoKey,
                                        activeVideoPlaybackIdentities,
                                    ).bvid
                                )
                        }
                    }

                    VideoDetailScreen(
                        bvid = videoKey.bvid,
                        preparedPlayer = preparedVideoPlayers[videoKey.openId]?.player,
                        sourceClickNs = navigation3ReturnSession.transitionSession
                            ?.takeIf { it.bvid == videoKey.bvid && it.sourceRoute == videoKey.sourceRoute }
                            ?.sourcePixelOwner?.clickNs,
                        coverUrl = videoKey.coverUrl,
                        title = videoKey.title,
                        cid = videoKey.cid,
                        onUpClick = { mid -> pushNavigation3Target(BiliPaiNavKey.Space(mid)) },
                        onUpClickWithVideo = { mid, targetBvid ->
                            pushNavigation3Key(BiliPaiNavKey.Space(mid = mid, targetBvid = targetBvid))
                        },
                        miniPlayerManager = miniPlayerManager,
                        isInPipMode = isInPipMode,
                        isVisible = videoDetailPlaybackSessionActive && videoActivityWindowVisible && !officialVideoChildActive &&
                            navigation3BackStack.lastOrNull() !is BiliPaiNavKey.AudioMode,
                        isPlaybackSessionActive = videoDetailPlaybackSessionActive && videoActivityPlaybackActive &&
                            !officialVideoChildActive,
                        isOrientationOwner = videoActivityWindowVisible && navigation3BackStack.lastOrNull() == videoKey,
                        onPlaybackIdentityChanged = { activeBvid, activeCid ->
                            activeVideoPlaybackIdentities[videoKey.openId] = activeBvid to activeCid
                            if (videoDetailPlaybackSessionActive) {
                                (hostActivity as? com.android.purebilibili.feature.video.VideoActivity)
                                    ?.updateOwnedVideoBvid(activeBvid)
                            }
                        },
                        startInFullscreen = videoKey.fullscreen,
                        startAudioFromRoute = videoKey.startAudio,
                        autoEnterPortraitFromRoute = videoKey.autoPortrait,
                        initialVerticalFromRoute = videoKey.initialVertical,
                        directPortraitEntryFromRoute = videoKey.directPortraitEntry,
                        resumePositionMsFromRoute = videoKey.resumePositionMs,
                        linkStartPositionMs = videoKey.linkStartPositionMs,
                        suppressPortraitAutoEnter = videoKey.suppressPortraitAutoEnter,
                        initialAutoPlayFromRoute = videoKey.initialAutoPlay,
                        openCommentRootRpidFromRoute = videoKey.commentRootRpid,
                        openCommentTargetRpidFromRoute = videoKey.commentTargetRpid,
                        sourceRouteForSharedElement = videoKey.sourceRoute,
                        keepLoadedContentForBackPreview = isImmediateVideoBackPreview,
                        bindLivePlayerForBackPreview = bindVideoBackPreviewPlayer,
                        predictiveBackCancelRecoveryGeneration =
                            predictiveBackCancelRecovery
                                .takeIf { (route, _) -> route == videoKey }?.second ?: 0,
                        isReturningFromDetail = navigation3ReturnSession.isReturningFromDetail,
                        isQuickReturningFromDetail = navigation3ReturnSession.isQuickReturnFromDetail,
                        onMarkReturningFromDetail = {
                            markVideoReturnSession()
                        },
                        onClearReturningFromDetail = {
                            navigation3ReturnSession = navigation3ReturnSession.clearReturning()
                        },
                        transitionEnabled = shouldEnableVideoDetailSharedTransition(
                            cardTransitionEnabled = sharedVideoCardTransitionEnabled,
                            sourceRoute = videoKey.sourceRoute,
                        ),
                        transitionEnterDurationMillis = navMotionSpec.slowFadeDurationMillis,
                        onBack = {
                            if (!navigation3ProgrammaticBackDispatcher.dispatch()) {
                                performSystemBackAction()
                            }
                        },
                        onHomeClick = {
                            if (onVideoActivityHome != null) onVideoActivityHome()
                            else popVideoDetailWithSharedReturnState(
                                videoKey = videoKey,
                                targetKey = BiliPaiNavKey.MainHost
                            ) {
                                // 先把 bottom pager 静默切到 HOME（被详情页遮挡，切换不可见），
                                // 再 pop 至 MainHost 触发与系统返回相同的横向过渡。
                                val homeIndex = visibleBottomBarItems.indexOf(BottomNavItem.HOME)
                                if (homeIndex >= 0) {
                                    switchMainBottomPagerPage(homeIndex)
                                }
                                replaceNavigation3BackStack(
                                    popBiliPaiNavKeyToRoot(navigation3BackStack)
                                )
                            }
                        },
                        onNavigateToAudioMode = {
                            isNavigatingToAudioMode = true
                            pushNavigation3Key(
                                BiliPaiNavKey.AudioMode(
                                    sourceBvid = videoKey.bvid,
                                    sourceCid = videoKey.cid,
                                    sourceResumePositionMs = videoKey.resumePositionMs
                                )
                            )
                        },
                        onNavigateToSearch = { pushNavigation3Key(BiliPaiNavKey.Search()) },
                        onSearchKeywordClick = submitSearchKeywordInNavigation3,
                        onOpenBilibiliLink = ::openBilibiliLinkInNavigation3,
                        onRedirectToBangumi = { url ->
                            if (currentNavigation3Key == videoKey) {
                                when (val target = BilibiliNavigationTargetParser.parse(url)) {
                                    is BilibiliNavigationTarget.BangumiEpisode -> replaceNavigation3TopWithKey(
                                        BiliPaiNavKey.BangumiDetail(seasonId = 0L, epId = target.epId)
                                    )
                                    is BilibiliNavigationTarget.BangumiSeason -> replaceNavigation3TopWithKey(
                                        BiliPaiNavKey.BangumiDetail(seasonId = target.seasonId)
                                    )
                                    else -> openBilibiliLinkInNavigation3(url)
                                }
                            }
                        },
                        onReplaceVideoDetail = { targetBvid, targetCid, targetCover, resumePositionMs ->
                            val normalizedBvid = targetBvid.trim()
                            if (normalizedBvid.isBlank() || normalizedBvid == videoKey.bvid) {
                                false
                            } else {
                                val nextOpenId = maxOf(
                                    SystemClock.uptimeMillis(),
                                    lastVideoDetailOpenId + 1L,
                                )
                                lastVideoDetailOpenId = nextOpenId
                                miniPlayerManager?.isNavigatingToVideo = true
                                // The portrait recommendation has no matching source card
                                // in the retained page. Clear the old card session so back
                                // cannot morph the new video into the first video's card.
                                navigation3ReturnSession = navigation3ReturnSession
                                    .recordVideoSourceRoute(null)
                                replaceNavigation3TopWithKey(
                                    BiliPaiNavKey.VideoDetail(
                                        bvid = normalizedBvid,
                                        cid = targetCid.coerceAtLeast(0L),
                                        coverUrl = targetCover,
                                        resumePositionMs = resumePositionMs.coerceAtLeast(0L),
                                        openId = nextOpenId,
                                    )
                                )
                                true
                            }
                        },
                        onVideoClick = { vid, options, onCommitted ->
                            val targetCid = options?.getLong(
                                com.android.purebilibili.feature.video.screen.VIDEO_NAV_TARGET_CID_KEY
                            ) ?: 0L
                            val coverUrl = options?.getString(
                                com.android.purebilibili.feature.video.screen.VIDEO_NAV_COVER_URL_KEY
                            ).orEmpty()
                            // 全屏中点击下一集/相关视频：新详情页要继承全屏意图与封面，
                            // 否则会中途掉出全屏。
                            val startInFullscreen =
                                com.android.purebilibili.feature.video.screen
                                    .resolveVideoNavigationStartInFullscreen(options)
                            // 列表阶段预取到的横竖屏结论，直接用于新详情页首帧布局。
                            val isVertical = com.android.purebilibili.feature.video.screen
                                .resolveVideoNavigationIsVertical(options)
                            val switchDirection = com.android.purebilibili.feature.video.screen
                                .resolveVideoNavigationSwitchDirection(options)
                            navigateToVideoInNavigation3(
                                bvid = vid,
                                cid = targetCid,
                                coverUrl = coverUrl,
                                fullscreen = startInFullscreen,
                                initialVertical = isVertical ?: false,
                                sourceRoute = "video/${videoKey.bvid}",
                                switchDirection = switchDirection,
                                onNavigationCommitted = onCommitted,
                            )
                        },
                        onBgmClick = { bgm ->
                            val musicId = bgm.musicId.ifBlank {
                                (BilibiliNavigationTargetParser.parse(bgm.jumpUrl) as? BilibiliNavigationTarget.Music)?.musicId.orEmpty()
                            }
                            if (musicId.isNotBlank()) {
                                pushNavigation3Key(BiliPaiNavKey.BgmDetail(musicId, cid = videoKey.cid))
                            } else if (bgm.jumpUrl.isNotBlank()) {
                                pushNavigation3Key(BiliPaiNavKey.Web(bgm.jumpUrl, context.getString(R.string.w15_nav_discover_music)))
                            }
                        },
                    )
                }

                @Composable
                fun RenderVideoDetailCompanionEntryContent(
                    key: BiliPaiNavKey,
                    hostSessionId: Long,
                ) {
                    val videoKey = key as BiliPaiNavKey.VideoDetail
                    // 同一伴随会话内复用 ViewModelStoreOwner 以支持零重建页内换片；
                    // 关闭伴随栏或切换到特殊入口模式时销毁旧作用域，避免跨会话污染。
                    val paneViewModelStoreOwner = remember(hostSessionId, application) {
                        object : androidx.lifecycle.ViewModelStoreOwner,
                            androidx.lifecycle.HasDefaultViewModelProviderFactory {
                            override val viewModelStore: androidx.lifecycle.ViewModelStore =
                                androidx.lifecycle.ViewModelStore()
                            // 详情各 ViewModel 共用面板作用域，并通过 Application 工厂创建。
                            override val defaultViewModelProviderFactory: androidx.lifecycle.ViewModelProvider.Factory =
                                androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.getInstance(application)
                        }
                    }
                    DisposableEffect(paneViewModelStoreOwner) {
                        onDispose { paneViewModelStoreOwner.viewModelStore.clear() }
                    }
                    // 对齐普通详情页：伴随面板进入后清零 isNavigatingToVideo，避免平板横屏退出时小窗与底部播放条被拦掉。
                    DisposableEffect(videoKey.bvid, hostSessionId) {
                        miniPlayerManager?.isNavigatingToVideo = false
                        miniPlayerManager?.resetNavigationFlag()
                        onDispose { }
                    }
                    CompositionLocalProvider(
                        androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner provides paneViewModelStoreOwner,
                    ) {
                        VideoDetailScreen(
                            bvid = videoKey.bvid,
                            coverUrl = videoKey.coverUrl,
                            title = videoKey.title,
                            cid = videoKey.cid,
                            onUpClick = { mid -> pushNavigation3Target(BiliPaiNavKey.Space(mid)) },
                            onUpClickWithVideo = { mid, targetBvid ->
                                pushNavigation3Key(BiliPaiNavKey.Space(mid = mid, targetBvid = targetBvid))
                            },
                            miniPlayerManager = miniPlayerManager,
                            isInPipMode = isInPipMode,
                            // 搜索、空间等页面覆盖主宿主后，面板停止可见页面工作。
                            isVisible = companionVideoDetailVisible,
                            isPlaybackSessionActive = companionSessionVisible,
                            isOrientationOwner = companionVideoDetailVisible,
                            onImmersivePlaybackChanged = { immersive ->
                                if (companionHostSessionId == hostSessionId && companionVideoDetailKey != null) {
                                    companionImmersivePlayback = immersive
                                }
                            },
                            onPlaybackIdentityChanged = { bvid, cid ->
                                if (companionHostSessionId == hostSessionId && companionVideoDetailKey != null) {
                                    companionPlaybackIdentity = bvid to cid
                                }
                            },
                            startInFullscreen = videoKey.fullscreen,
                            startAudioFromRoute = videoKey.startAudio,
                            autoEnterPortraitFromRoute = videoKey.autoPortrait,
                            initialVerticalFromRoute = videoKey.initialVertical,
                            directPortraitEntryFromRoute = videoKey.directPortraitEntry,
                            resumePositionMsFromRoute = videoKey.resumePositionMs,
                            linkStartPositionMs = videoKey.linkStartPositionMs,
                            suppressPortraitAutoEnter = videoKey.suppressPortraitAutoEnter,
                            initialAutoPlayFromRoute = videoKey.initialAutoPlay,
                            openCommentRootRpidFromRoute = videoKey.commentRootRpid,
                            openCommentTargetRpidFromRoute = videoKey.commentTargetRpid,
                            sourceRouteForSharedElement = videoKey.sourceRoute,
                            keepLoadedContentForBackPreview = false,
                            bindLivePlayerForBackPreview = false,
                            predictiveBackCancelRecoveryGeneration = 0,
                            isReturningFromDetail = false,
                            isQuickReturningFromDetail = false,
                            onMarkReturningFromDetail = {},
                            onClearReturningFromDetail = {},
                            // 面板不参与整卡 morph：转场时钟路径（P0）完全隔离。
                            transitionEnabled = false,
                            onBack = { returnFromCompanionVideoDetail() },
                            onHomeClick = { returnFromCompanionVideoDetail() },
                            onNavigateToAudioMode = {
                                closeCompanionVideoDetail()
                                pushNavigation3Key(
                                    BiliPaiNavKey.AudioMode(
                                        sourceBvid = videoKey.bvid,
                                        sourceCid = videoKey.cid,
                                        sourceResumePositionMs = videoKey.resumePositionMs
                                    )
                                )
                            },
                            onNavigateToSearch = { pushNavigation3Key(BiliPaiNavKey.Search()) },
                            onSearchKeywordClick = submitSearchKeywordInNavigation3,
                            onOpenBilibiliLink = ::openBilibiliLinkInNavigation3,
                            onRedirectToBangumi = { url -> openBilibiliLinkInNavigation3(url) },
                            onReplaceVideoDetail = { targetBvid, targetCid, targetCover, resumePositionMs ->
                                val normalizedBvid = targetBvid.trim()
                                if (normalizedBvid.isBlank() || normalizedBvid == videoKey.bvid) {
                                    false
                                } else {
                                    val resolvedCid = targetCid.coerceAtLeast(0L)
                                    val targetKey = BiliPaiNavKey.VideoDetail(
                                        bvid = normalizedBvid,
                                        cid = resolvedCid,
                                        coverUrl = targetCover,
                                        resumePositionMs = resumePositionMs.coerceAtLeast(0L),
                                    )
                                    val reuseHost = canReuseCompanionHostFor(companionVideoDetailKey, targetKey)
                                    if (!reuseHost) {
                                        companionHostSessionId += 1L
                                    }
                                    handoffCompanionPlaybackForIncomingVideo(
                                        incomingBvid = normalizedBvid,
                                        incomingCid = resolvedCid,
                                        reusingCompanionHost = reuseHost,
                                    )
                                    companionImmersivePlayback = false
                                    companionPlaybackIdentity = normalizedBvid to resolvedCid
                                    companionVideoDetailKey = targetKey
                                    true
                                }
                            },
                            onVideoClick = companionClick@{ vid, options, onCommitted ->
                                val targetCid = options?.getLong(
                                    com.android.purebilibili.feature.video.screen.VIDEO_NAV_TARGET_CID_KEY
                                ) ?: 0L
                                val coverUrl = options?.getString(
                                    com.android.purebilibili.feature.video.screen.VIDEO_NAV_COVER_URL_KEY
                                ).orEmpty()
                                val targetKey = BiliPaiNavKey.VideoDetail(
                                    bvid = vid,
                                    cid = targetCid,
                                    coverUrl = coverUrl,
                                    fullscreen = com.android.purebilibili.feature.video.screen
                                        .resolveVideoNavigationStartInFullscreen(options),
                                    initialVertical = (com.android.purebilibili.feature.video.screen
                                        .resolveVideoNavigationIsVertical(options) ?: false) ||
                                        com.android.purebilibili.data.repository.VideoRepository
                                            .getCachedVerticalFlag(vid) == true,
                                    sourceRoute = "video/${videoKey.bvid}",
                                    switchDirection = com.android.purebilibili.feature.video.screen
                                        .resolveVideoNavigationSwitchDirection(options),
                                )
                                // 分栏由当前宿主同步接管，同一媒体无需触发离场。
                                if (targetKey.bvid == videoKey.bvid && targetKey.cid == videoKey.cid) return@companionClick
                                onCommitted()
                                if (shouldOpenVideoCompanion(
                                        key = targetKey,
                                        origin = companionSourceKey,
                                        enabled = videoCompanionEnabled,
                                        window = windowSizeClass,
                                        posture = appWindowAdaptiveInfo.posture,
                                        shouldAvoidHinge = appWindowAdaptiveInfo.shouldAvoidHinge,
                                    )
                                ) {
                                    // 面板内点相关视频：复用宿主原地换片，不进返回栈。
                                    val reuseHost = canReuseCompanionHostFor(companionVideoDetailKey, targetKey)
                                    if (!reuseHost) {
                                        companionHostSessionId += 1L
                                    }
                                    handoffCompanionPlaybackForIncomingVideo(
                                        incomingBvid = targetKey.bvid,
                                        incomingCid = targetKey.cid,
                                        reusingCompanionHost = reuseHost,
                                    )
                                    companionImmersivePlayback = false
                                    companionPlaybackIdentity = targetKey.bvid to targetKey.cid
                                    companionVideoDetailKey = targetKey
                                } else {
                                    handoffCompanionPlaybackForIncomingVideo(targetKey.bvid, targetKey.cid)
                                    closeCompanionVideoDetail(
                                        targetKey = targetKey,
                                        forceStopPlayback = true,
                                    )
                                    pushResolvedNavigation3KeyDirect(targetKey)
                                }
                            },
                            onBgmClick = { bgm ->
                                val musicId = bgm.musicId.ifBlank {
                                    (BilibiliNavigationTargetParser.parse(bgm.jumpUrl) as? BilibiliNavigationTarget.Music)?.musicId.orEmpty()
                                }
                                if (musicId.isNotBlank()) {
                                    pushNavigation3Key(BiliPaiNavKey.BgmDetail(musicId, cid = videoKey.cid))
                                } else if (bgm.jumpUrl.isNotBlank()) {
                                    pushNavigation3Key(BiliPaiNavKey.Web(bgm.jumpUrl, context.getString(R.string.w15_nav_discover_music)))
                                }
                            },
                        )
                    }
                }

                @Composable
                fun VideoDetailCompanionPane(modifier: Modifier = Modifier) {
                    val paneKey = companionVideoDetailKey ?: return
                    val paneWindowSizeClass = windowSizeClass.copy(
                        widthDp = companionPaneWidth,
                        widthSizeClass = com.android.purebilibili.core.util
                            .resolveWindowWidthSizeClass(companionPaneWidth),
                    )
                    val paneLifecycleOwner = androidx.lifecycle.compose.rememberLifecycleOwner(
                        maxLifecycle = if (companionVideoDetailVisible) Lifecycle.State.RESUMED else Lifecycle.State.CREATED,
                    )
                    Box(
                        modifier = modifier.background(MaterialTheme.colorScheme.background),
                    ) {
                        CompositionLocalProvider(
                            // 详情只使用右栏的布局宽度；底栏占位由左侧列表独立承担。
                            LocalLifecycleOwner provides paneLifecycleOwner,
                            LocalStatusBarScrollToTopEnabled provides (
                                statusBarScrollToTopEnabled && companionVideoDetailVisible &&
                                    !isInPipMode && !hasPendingExternalNavigation
                            ),
                            com.android.purebilibili.feature.video.screen.LocalVideoCompanionPane provides companionCanSplit,
                            com.android.purebilibili.feature.video.screen.LocalCompanionVideoFillsWindow provides
                                companionVideoFillsWindow.takeIf {
                                    companionCanSplit && companionPaneState.mode == CompanionPaneMode.Split
                                },
                            LocalWindowSizeClass provides paneWindowSizeClass,
                            LocalAppWindowAdaptiveInfo provides appWindowAdaptiveInfo.copy(windowSizeClass = paneWindowSizeClass),
                            com.android.purebilibili.core.ui.LocalVisualWorkAllowed provides (
                                com.android.purebilibili.core.ui.LocalVisualWorkAllowed.current && companionVideoDetailVisible
                            ),
                            com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed provides
                                (com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed.current && companionVideoDetailVisible),
                            com.android.purebilibili.core.ui.blur.LocalProgressiveBackdropExposed provides
                                (com.android.purebilibili.core.ui.blur.LocalProgressiveBackdropExposed.current && companionVideoDetailVisible),
                            com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed provides
                                (com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed.current &&
                                    companionVideoDetailVisible && !companionPaneState.isDragging),
                            LocalBottomBarVisible provides false,
                            LocalBottomBarContentPadding provides 0.dp,
                        ) {
                            // 同一伴随会话内保持组合与播放器宿主，仅特殊入口模式变化时重建。
                            key(companionHostSessionId) {
                                RenderVideoDetailCompanionEntryContent(
                                    key = paneKey,
                                    hostSessionId = companionHostSessionId,
                                )
                            }
                        }
                    }
                }

                @Composable
                fun RenderWatchLaterEntryContent(
                    key: BiliPaiNavKey,
                    isBottomPagerPageActive: Boolean,
                    isBottomPagerHosted: Boolean,
                ) {
                    val watchLaterViewModel: com.android.purebilibili.feature.watchlater.WatchLaterViewModel = viewModel()
                    val watchLaterSearchKey = key as? BiliPaiNavKey.WatchLaterSearch
                    androidx.compose.runtime.LaunchedEffect(
                        watchLaterViewModel,
                        isBottomPagerPageActive
                    ) {
                        if (isBottomPagerPageActive) {
                            watchLaterViewModel.loadData(
                                showLoading = watchLaterViewModel.uiState.value.items.isEmpty()
                            )
                        }
                    }
                    com.android.purebilibili.feature.watchlater.WatchLaterScreen(
                        onBack = { performSystemBackAction() },
                        onGoToLogin = { pushNavigation3Key(BiliPaiNavKey.Login) },
                        initialSearchQuery = watchLaterSearchKey?.query.orEmpty(),
                        isSearchDestination = watchLaterSearchKey != null,
                        onOpenSearchDestination = if (watchLaterSearchKey == null) {
                            { query -> pushNavigation3Key(BiliPaiNavKey.WatchLaterSearch(query)) }
                        } else null,
                        listScopedSearchChannel = watchLaterListScopedSearchChannel.takeIf { isBottomPagerHosted },
                        onVideoClick = { bvid, cid, resumePositionMs ->
                            navigateToVideoInNavigation3(
                                bvid = bvid,
                                cid = cid,
                                coverUrl = "",
                                resumePositionMs = resumePositionMs,
                                sourceRoute = ScreenRoutes.WatchLater.route
                            )
                        },
                        onPlayAllAudioClick = { bvid, cid, resumePositionMs ->
                            pushNavigation3Key(
                                BiliPaiNavKey.AudioMode(
                                    sourceBvid = bvid,
                                    sourceCid = cid,
                                    sourceResumePositionMs = resumePositionMs
                                )
                            )
                        },
                        viewModel = watchLaterViewModel,
                        globalHazeState = mainHazeState,
                        isCurrentPage = isBottomPagerPageActive,
                        scrollToTopChannel = watchLaterScrollChannel
                    )
                }

                @Composable
                fun RenderLiveListEntryContent(key: BiliPaiNavKey, isBottomPagerPageActive: Boolean) {
                    val liveHeaderUser by homeViewModel.user.collectAsStateWithLifecycle()
                    com.android.purebilibili.feature.live.LiveListScreen(
                        isCurrentPage = isBottomPagerPageActive,
                        user = liveHeaderUser,
                        onAvatarClick = {
                            if (liveHeaderUser.isLogin) {
                                pushNavigation3Target(BiliPaiNavKey.Profile)
                            } else {
                                pushNavigation3Key(BiliPaiNavKey.Login)
                            }
                        },
                        onBack = { performSystemBackAction() },
                        // 底栏/顶栏进入的主直播首页：无返回箭头，与 BiliPai 主 tab 一致。
                        showNavigationBack = false,
                        scrollToTopChannel = liveScrollChannel,
                        onLiveClick = { roomId, title, uname ->
                            navigateToSystemCardWindowOrPush(BiliPaiNavKey.Live(roomId = roomId.toString(), title = title, uname = uname))
                        },
                        onSearchClick = { pushNavigation3Key(BiliPaiNavKey.LiveSearch) },
                        onMatchClick = { openEsportsDestination(esportsHomeKey) },
                        matchTarget = esportsHomeKey,
                        onAreaListClick = { pushNavigation3Key(BiliPaiNavKey.LiveArea) },
                        onFollowingClick = { pushNavigation3Key(BiliPaiNavKey.LiveFollowing) },
                        onUserClick = { mid -> pushNavigation3Key(BiliPaiNavKey.Space(mid)) },
                        onAreaDetailClick = { parentAreaId, areaId, title ->
                            pushNavigation3Key(
                                BiliPaiNavKey.LiveAreaDetail(
                                    parentAreaId = parentAreaId,
                                    areaId = areaId,
                                    title = title
                                )
                            )
                        },
                        globalHazeState = mainHazeState
                    )
                }

                @Composable
                fun RenderInboxEntryContent(key: BiliPaiNavKey) {
                    com.android.purebilibili.feature.message.MessageCenterScreen(
                        onBack = { performSystemBackAction() },
                        onConversationVisibilityChanged = { inboxConversationVisible = it },
                        onOpenConversationWindow = { chatKey, fallback ->
                            latestNavigateWithRecordedCardSource.value(chatKey) { sharedSource ->
                                if (sharedSource != null) {
                                    latestPushNavigation3WithSource.value(chatKey, null, sharedSource, false)
                                } else {
                                    fallback()
                                }
                            }
                        },
                        onTopItemClick = { destination ->
                            when (destination) {
                                com.android.purebilibili.feature.message.MessageCenterDestination.ReplyMe ->
                                    pushNavigation3Key(BiliPaiNavKey.ReplyMe)
                                com.android.purebilibili.feature.message.MessageCenterDestination.AtMe ->
                                    pushNavigation3Key(BiliPaiNavKey.AtMe)
                                com.android.purebilibili.feature.message.MessageCenterDestination.LikeMe ->
                                    pushNavigation3Key(BiliPaiNavKey.LikeMe)
                                com.android.purebilibili.feature.message.MessageCenterDestination.SystemNotice ->
                                    pushNavigation3Key(BiliPaiNavKey.SystemNotice)
                            }
                        },
                        onNavigateToVideo = { bvid ->
                            navigateToVideoInNavigation3(bvid, 0L, "")
                        },
                        onOpenBilibiliLink = ::openBilibiliLinkInNavigation3
                    )
                }

                @Composable
                fun RenderFavoriteEntryContent(
                    key: BiliPaiNavKey,
                    isBottomPagerPageActive: Boolean,
                    isBottomPagerHosted: Boolean,
                ) {
                    val favoriteViewModel: FavoriteViewModel = viewModel()
                    val favoriteSearchKey = key as? BiliPaiNavKey.FavoriteSearch
                    val initialSection = when ((key as? BiliPaiNavKey.FavoritePgc)?.cinema) {
                        true -> FavoriteSection.CINEMA
                        false -> FavoriteSection.BANGUMI
                        null -> FavoriteSection.VIDEO
                    }
                    CommonListScreen(
                        viewModel = favoriteViewModel,
                        onBack = { performSystemBackAction() },
                        onGoToLogin = { pushNavigation3Key(BiliPaiNavKey.Login) },
                        globalHazeState = mainHazeState,
                        scrollToTopChannel = if (key == BiliPaiNavKey.FavoriteSubscribed) {
                            favoriteSubscribedScrollChannel
                        } else {
                            favoriteScrollChannel
                        },
                        isCurrentPage = isBottomPagerPageActive,
                        initialFavoriteSection = initialSection,
                        initialSearchQuery = favoriteSearchKey?.query.orEmpty(),
                        initialFavoriteSearchScope = favoriteSearchKey?.scope
                            ?: com.android.purebilibili.data.model.response.FavoriteSearchScope.CURRENT_FOLDER,
                        initialFavoriteSubscribed = key == BiliPaiNavKey.FavoriteSubscribed ||
                            favoriteSearchKey?.subscribed == true,
                        isSearchDestination = favoriteSearchKey != null,
                        onOpenSearchDestination = if (favoriteSearchKey == null) {
                            { query, subscribed ->
                                pushNavigation3Key(
                                    BiliPaiNavKey.FavoriteSearch(query = query, subscribed = subscribed)
                                )
                            }
                        } else null,
                        listScopedSearchChannel = favoriteListScopedSearchChannel.takeIf { isBottomPagerHosted },
                        onVideoClick = { bvid, cid, cover, isVertical ->
                            navigateToVideoInNavigation3(
                                bvid = bvid,
                                cid = cid,
                                coverUrl = cover,
                                initialVertical = isVertical,
                                sourceRoute = ScreenRoutes.Favorite.route
                            )
                        },
                        onUpClick = { mid ->
                            pushNavigation3Target(BiliPaiNavKey.Space(mid))
                        },
                        onFavoriteBangumiClick = { seasonId ->
                            navigateToSystemCardWindowOrPush(BiliPaiNavKey.BangumiDetail(seasonId = seasonId))
                        },
                        onFavoriteCheeseClick = { seasonId ->
                            pushNavigation3Key(
                                BiliPaiNavKey.BangumiPlayer(
                                    seasonId = seasonId,
                                    epId = 0L,
                                    isCourse = true
                                )
                            )
                        },
                        onFavoriteArticleClick = { opusId, _ ->
                            if (opusId > 0L) pushNavigation3Key(BiliPaiNavKey.DynamicDetail(opusId.toString()))
                        },
                        onFavoriteTopicClick = { topicId ->
                            pushNavigation3Key(BiliPaiNavKey.TopicDetail(topicId))
                        },
                        onFavoriteWebClick = { url, title ->
                            if (url.isNotBlank()) {
                                pushNavigation3Target(BiliPaiNavKey.Web(url = url, title = title))
                            }
                        },
                        onFavoriteFolderClick = { mediaId, ownerMid, title, ownerName ->
                            pushNavigation3Key(
                                BiliPaiNavKey.SeasonSeriesDetail(
                                    type = "favorite",
                                    id = mediaId,
                                    mid = ownerMid,
                                    title = title,
                                    ownerName = ownerName
                                )
                            )
                        },
                        onCollectionClick = { route ->
                            pushNavigation3Key(route.toDetailKey())
                        },
                        onPlayAllAudioClick = { bvid, cid ->
                            pushNavigation3Key(
                                BiliPaiNavKey.AudioMode(
                                    sourceBvid = bvid,
                                    sourceCid = cid
                                )
                            )
                        },
                        onOpenAiAnalysis = { folderId ->
                            com.android.purebilibili.feature.settings.AssistantPersonalContextEntryBus.stage(
                                com.android.purebilibili.feature.settings.AssistantPersonalContextEntryRequest(
                                    source = com.android.purebilibili.feature.settings.PersonalContextSource.FAVORITE_FOLDERS,
                                    selectedFolderId = folderId,
                                    accountGeneration = com.android.purebilibili.core.store.TokenManager.accountIdentity.value.generation,
                                )
                            )
                            pushNavigation3Key(BiliPaiNavKey.SettingsAssistant)
                        },
                    )
                }

                @Composable
                fun RenderLikedVideosEntryContent(key: BiliPaiNavKey) {
                    val likedVideosKey = key as? BiliPaiNavKey.LikedVideos
                    val targetMid = likedVideosKey?.mid?.takeIf { it > 0L }
                    val ownerName = likedVideosKey?.ownerName?.takeIf { it.isNotBlank() }.orEmpty()
                    val isCoinArchive = likedVideosKey?.isCoinArchive == true
                    val context = androidx.compose.ui.platform.LocalContext.current
                    val application = context.applicationContext as android.app.Application
                    val likedVideosViewModel: LikedVideosViewModel = viewModel(
                        key = "${if (isCoinArchive) "coin_videos" else "liked_videos"}_${targetMid ?: "self"}",
                        factory = com.android.purebilibili.feature.list.LikedVideosViewModelFactory(
                            application = application,
                            targetMid = targetMid,
                            ownerName = ownerName,
                            isCoinArchive = isCoinArchive,
                        )
                    )
                    val sourceRoute = key.toLegacyRoute()
                    CommonListScreen(
                        viewModel = likedVideosViewModel,
                        onBack = { performSystemBackAction() },
                        onGoToLogin = { pushNavigation3Key(BiliPaiNavKey.Login) },
                        onUpClick = { mid -> pushNavigation3Target(BiliPaiNavKey.Space(mid)) },
                        isCurrentPage = top.yukonga.miuix.kmp.nav.core.LocalNavEntryContentVisible.current,
                        globalHazeState = mainHazeState,
                        onOpenAiAnalysis = {
                            com.android.purebilibili.feature.settings.AssistantPersonalContextEntryBus.stage(
                                com.android.purebilibili.feature.settings.AssistantPersonalContextEntryRequest(
                                    source = com.android.purebilibili.feature.settings.PersonalContextSource.LIKED_VIDEOS,
                                    accountGeneration = com.android.purebilibili.core.store.TokenManager.accountIdentity.value.generation,
                                )
                            )
                            pushNavigation3Key(BiliPaiNavKey.SettingsAssistant)
                        },
                        onVideoClick = { bvid, cid, cover, isVertical ->
                            navigateToVideoInNavigation3(
                                bvid = bvid,
                                cid = cid,
                                coverUrl = cover,
                                initialVertical = isVertical,
                                sourceRoute = sourceRoute
                            )
                        }
                    )
                }

                @Composable
                fun RenderLoginEntryContent(key: BiliPaiNavKey) {
                    LoginScreen(
                        onClose = { performSystemBackAction() },
                        onLoginSuccess = {
                            accountSessionRefreshGeneration += 1
                            performSystemBackAction()
                            homeViewModel.refresh()
                        }
                    )
                }

                @Composable
                fun RenderStoryEntryContent(
                    key: BiliPaiNavKey,
                    isBottomPagerPageActive: Boolean,
                    isFeedEntrySelected: Boolean,
                ) {
                    val storyKey = key as BiliPaiNavKey.Story
                    com.android.purebilibili.feature.story.StoryScreen(
                        seedBvid = storyKey.seedBvid,
                        seedCid = storyKey.seedCid,
                        seedCover = storyKey.seedCover,
                        seedTitle = storyKey.seedTitle,
                        sourceRoute = storyKey.sourceRoute,
                        transitionEnabled = cardTransitionEnabled,
                        isActive = isBottomPagerPageActive,
                        isFeedEntrySelected = isFeedEntrySelected,
                        isInPipMode = isInPipMode,
                        onBack = { performSystemBackAction() },
                        onOpenVideoDetail = { bvid, cid, coverUrl, positionMs ->
                            pushNavigation3Target(
                                BiliPaiNavKey.VideoDetail(
                                    bvid = bvid,
                                    cid = cid,
                                    coverUrl = coverUrl,
                                    resumePositionMs = positionMs.coerceAtLeast(0L),
                                    suppressPortraitAutoEnter = true,
                                )
                            )
                        },
                        onUserClick = { mid -> pushNavigation3Target(BiliPaiNavKey.Space(mid)) },
                        onSearchClick = { pushNavigation3Key(BiliPaiNavKey.Search()) },
                        onOpenBilibiliLink = ::openBilibiliLinkInNavigation3,
                    )
                }

                @Composable
                fun RenderAudioModeEntryContent(key: BiliPaiNavKey) {
                    val audioModeKey = key as BiliPaiNavKey.AudioMode
                    val previousVideoKey = remember(audioModeKey) {
                        navigation3BackStack
                            .takeWhile { it != audioModeKey }
                            .lastOrNull() as? BiliPaiNavKey.VideoDetail
                    }
                    val sharedVideoOwner =
                        previousVideoKey?.let(videoDetailViewModelOwners::get)
                    val viewModel: com.android.purebilibili.feature.video.viewmodel.VideoPlaybackViewModel =
                        if (sharedVideoOwner != null) {
                            viewModel(viewModelStoreOwner = sharedVideoOwner)
                        } else {
                            viewModel()
                        }
                    DisposableEffect(Unit) {
                        onAudioModeEnter()
                        onDispose {
                            onAudioModeExit()
                        }
                    }
                    val initialLoadRequest = rememberAudioModeInitialLoadRequest(
                        key = audioModeKey,
                        playbackOwner = viewModel,
                        hasDisplayState = {
                            viewModel.uiState.value is
                                com.android.purebilibili.feature.video.viewmodel.VideoPlaybackUiState.Success &&
                                viewModel.currentPlayer != null
                        },
                    )
                    val renderAudioPlayer: @Composable (String, Long) -> Unit = { bvid, cid ->
                        com.android.purebilibili.feature.video.screen.AudioModeScreen(
                            viewModel = viewModel,
                            onBack = { performSystemBackAction() },
                            onMinimizeToBar = {
                                miniPlayerManager?.exitMiniMode(animate = false)
                                isBottomBarVisible = true
                                replaceNavigation3BackStack(
                                    popAudioModeToNowPlayingBackStack(navigation3BackStack)
                                )
                            },
                            onVideoModeClick = { currentBvid, currentCid ->
                                val shouldOpenDifferentVideo = shouldNavigateAudioModeBackToCurrentVideo(
                                    previousVideoBvid = previousVideoKey?.bvid,
                                    currentVideoBvid = currentBvid,
                                )
                                if (!shouldOpenDifferentVideo && previousVideoKey != null) {
                                    performSystemBackAction()
                                } else {
                                    val keepFullscreen = context.resources.configuration.orientation ==
                                        android.content.res.Configuration.ORIENTATION_LANDSCAPE
                                    replaceNavigation3BackStack(
                                        popBiliPaiNavKey(navigation3BackStack)
                                    )
                                    navigateToVideoInNavigation3(
                                        bvid = currentBvid,
                                        cid = currentCid,
                                        coverUrl = "",
                                        fullscreen = keepFullscreen,
                                    )
                                }
                            },
                            onUserClick = { mid ->
                                if (mid > 0L) pushNavigation3Target(BiliPaiNavKey.Space(mid))
                            },
                            onOpenBilibiliLink = ::openBilibiliLinkInNavigation3,
                            isInPipMode = isInPipMode,
                            initialBvid = bvid,
                            initialCid = cid,
                            initialResumePositionMs = initialLoadRequest?.resumePositionMs ?: 0L,
                            autoPlayOnEntry = audioModeKey.autoPlayOnEntry,
                            titleOverride = audioModeKey.collectionTitle.takeIf { bvid.isBlank() && it.isNotBlank() },
                        )
                    }
                    if (audioModeKey.collectionMediaId > 0L || audioModeKey.collectionSeasonId > 0L) {
                        com.android.purebilibili.feature.audio.screen.ListenVideoCollectionPlayer(
                            mediaId = audioModeKey.collectionMediaId,
                            seasonId = audioModeKey.collectionSeasonId,
                            title = audioModeKey.collectionTitle,
                            onBack = { performSystemBackAction() },
                            player = renderAudioPlayer,
                        )
                    } else {
                        renderAudioPlayer(initialLoadRequest?.bvid.orEmpty(), initialLoadRequest?.cid ?: 0L)
                    }
                }

                @Composable
                fun RenderSeasonSeriesDetailEntryContent(key: BiliPaiNavKey) {
                    val seasonSeriesKey = key as BiliPaiNavKey.SeasonSeriesDetail
                    val viewModel: com.android.purebilibili.feature.space.SeasonSeriesDetailViewModel =
                        viewModel()
                    LaunchedEffect(
                        seasonSeriesKey.type,
                        seasonSeriesKey.id,
                        seasonSeriesKey.ownerName
                    ) {
                        val savedSortOrder = if (
                            seasonSeriesKey.type == com.android.purebilibili.feature.space.SpaceCollectionDetailType.FAVORITE.raw
                        ) {
                            com.android.purebilibili.feature.space.FavoriteDetailSortOrder.fromStorageKey(
                                SettingsManager.getFavoriteDetailSortOrder(context).first()
                            )
                        } else {
                            com.android.purebilibili.feature.space.FavoriteDetailSortOrder.NEWEST_FIRST
                        }
                        val savedArchiveOrder = com.android.purebilibili.core.store.resolveStoredCollectionArchiveOrder(
                            SettingsManager.getCollectionArchiveOrdersRaw(context).first(),
                            seasonSeriesKey.type,
                            seasonSeriesKey.id,
                        )
                        viewModel.init(
                            seasonSeriesKey.type,
                            seasonSeriesKey.id,
                            seasonSeriesKey.mid,
                            seasonSeriesKey.title,
                            seasonSeriesKey.ownerName,
                            initialSortOrder = savedSortOrder,
                            initialArchiveOrder = savedArchiveOrder,
                        )
                    }
                    val seasonSeriesSourceRoute =
                        com.android.purebilibili.navigation3.normalizeBiliPaiVideoSourceRoute(
                            seasonSeriesKey.toLegacyRoute()
                        ) ?: seasonSeriesKey.toLegacyRoute()

                    CompositionLocalProvider(
                        LocalVideoCardSharedElementSourceRoute provides seasonSeriesSourceRoute
                    ) {
                        CommonListScreen(
                            viewModel = viewModel,
                            onBack = { performSystemBackAction() },
                            onGoToLogin = { pushNavigation3Key(BiliPaiNavKey.Login) },
                            isCurrentPage = top.yukonga.miuix.kmp.nav.core.LocalNavEntryContentVisible.current,
                            favoriteCollectionSharedElementRoute = FavoriteCollectionRoute(
                                type = seasonSeriesKey.type,
                                id = seasonSeriesKey.id,
                                mid = seasonSeriesKey.mid,
                                title = seasonSeriesKey.title,
                                ownerName = seasonSeriesKey.ownerName,
                                sharedElementTransition = seasonSeriesKey.sharedElementTransition
                            ),
                            onOpenAiAnalysis = { folderId ->
                                com.android.purebilibili.feature.settings.AssistantPersonalContextEntryBus.stage(
                                    com.android.purebilibili.feature.settings.AssistantPersonalContextEntryRequest(
                                        source = com.android.purebilibili.feature.settings.PersonalContextSource.FAVORITE_FOLDERS,
                                        selectedFolderId = folderId ?: seasonSeriesKey.id,
                                        accountGeneration = com.android.purebilibili.core.store.TokenManager.accountIdentity.value.generation,
                                    )
                                )
                                pushNavigation3Key(BiliPaiNavKey.SettingsAssistant)
                            },
                            onVideoClick = { bvid, cid, cover, isVertical ->
                                navigateToVideoInNavigation3(
                                    bvid = bvid,
                                    cid = cid,
                                    coverUrl = cover,
                                    initialVertical = isVertical,
                                    sourceRoute = seasonSeriesSourceRoute
                                )
                            },
                            onUpClick = { mid ->
                                pushNavigation3Target(BiliPaiNavKey.Space(mid))
                            },
                            onCollectionClick = { route ->
                                pushNavigation3Key(route.toDetailKey())
                            }
                        )
                    }
                }

                @Composable
                fun RenderNativeMusicEntryContent(key: BiliPaiNavKey) {
                    val nativeMusicKey = key as BiliPaiNavKey.NativeMusic
                    com.android.purebilibili.feature.audio.screen.MusicDetailScreen(
                        musicTitle = nativeMusicKey.title.ifEmpty { stringResource(R.string.w15_nav_bgm) },
                        bvid = nativeMusicKey.bvid,
                        cid = nativeMusicKey.cid,
                        onBack = { performSystemBackAction() },
                        onVideoModeClick = { currentBvid, currentCid ->
                            replaceNavigation3BackStack(
                                popBiliPaiNavKey(navigation3BackStack)
                            )
                            navigateToVideoInNavigation3(currentBvid, currentCid, "")
                        },
                        onUserClick = { mid ->
                            if (mid > 0L) pushNavigation3Target(BiliPaiNavKey.Space(mid))
                        },
                    )
                }

                @Composable
                fun RenderSpaceEntryContent(key: BiliPaiNavKey) {
                    RenderSpaceDestination(key as BiliPaiNavKey.Space) { performSystemBackAction() }
                }

                @Composable
                fun RenderWebEntryContent(key: BiliPaiNavKey) {
                    val webKey = key as BiliPaiNavKey.Web
                    val isEsportsHome = webKey.url.substringBefore('?') == ESPORTS_MATCH_HOME
                    // This is the content-link destination only. RSS "open original"
                    // still calls WebViewScreen directly and keeps its external-browser policy.
                    if (com.android.purebilibili.feature.web.shouldAttemptInstantArticle(webKey.url)) {
                        val fallbackDark = com.android.purebilibili.core.ui.isAppInDarkTheme()
                        val fallbackSurface = com.android.purebilibili.core.ui.AppSurfaceTokens.surface().toArgb()
                        val fallbackText = com.android.purebilibili.core.ui.AppContentColors.primaryText().toArgb()
                        val fallbackAccent = com.android.purebilibili.core.ui.AppContentColors.accent().toArgb()
                        val fallbackMiuix = com.android.purebilibili.core.theme.LocalAppUiStyle.current == AppUiStyle.MIUIX
                        com.android.purebilibili.feature.web.InstantArticleScreen(
                            url = webKey.url,
                            initialTitle = webKey.title,
                            onBack = { performSystemBackAction() },
                            onOpenLink = ::openBilibiliLinkInNavigation3,
                            onNativeRedirect = { url ->
                                replaceNavigation3BackStack(popBiliPaiNavKey(navigation3BackStack))
                                openBilibiliLinkInNavigation3(url)
                            },
                            onFallbackToBrowser = { fallbackUrl, fallbackTitle ->
                                replaceNavigation3BackStack(popBiliPaiNavKey(navigation3BackStack))
                                val opened = com.android.purebilibili.feature.web.openExternalWebWithPrivacyFallback(
                                    context = context,
                                    url = fallbackUrl,
                                    title = fallbackTitle,
                                    darkTheme = fallbackDark,
                                    surfaceColor = fallbackSurface,
                                    textColor = fallbackText,
                                    accentColor = fallbackAccent,
                                    miuix = fallbackMiuix,
                                )
                                if (!opened) {
                                    runCatching { uriHandler.openUri(fallbackUrl) }
                                }
                            },
                        )
                    } else com.android.purebilibili.feature.web.WebViewScreen(
                        url = webKey.url,
                        title = webKey.title.ifEmpty { null },
                        mobileUserAgent = webKey.mobileUserAgent,
                        active = navigation3BackStack.lastOrNull() == webKey,
                        keepHistoryOnNativeLink = isEsportsHome,
                        onBack = { performSystemBackAction() },
                        extraActionLabel = if (isEsportsHome) stringResource(R.string.w15_nav_native_match) else null,
                        onExtraAction = if (isEsportsHome) {
                            { openEsportsDestination(BiliPaiNavKey.LiveMatch) }
                        } else null,
                        onNativeLink = { url ->
                            if (!isEsportsHome) {
                                replaceNavigation3BackStack(popBiliPaiNavKey(navigation3BackStack))
                            }
                            openBilibiliLinkInNavigation3(url)
                        },
                        onVideoClick = { bvid ->
                            if (!isEsportsHome) {
                                replaceNavigation3BackStack(popBiliPaiNavKey(navigation3BackStack))
                            }
                            navigateToVideoInNavigation3(bvid, 0L, "")
                        },
                        onSpaceClick = { mid ->
                            replaceNavigation3TopWithKey(BiliPaiNavKey.Space(mid))
                        },
                        onLiveClick = { roomId ->
                            val liveKey = BiliPaiNavKey.Live(roomId = roomId.toString())
                            if (isEsportsHome) pushNavigation3Key(liveKey)
                            else replaceNavigation3TopWithKey(liveKey)
                        },
                        onDynamicClick = { dynamicId ->
                            replaceNavigation3TopWithKey(BiliPaiNavKey.DynamicDetail(dynamicId))
                        },
                        onBangumiClick = { seasonId, epId, mediaId ->
                            replaceNavigation3TopWithKey(
                                BiliPaiNavKey.BangumiDetail(
                                    seasonId = seasonId,
                                    epId = epId,
                                    mediaId = mediaId
                                )
                            )
                        },
                        onMusicClick = { musicId ->
                            val musicRoute = ScreenRoutes.createMusicRoute(musicId)
                            if (musicRoute != null) {
                                replaceNavigation3TopWithKey(legacyRouteToBiliPaiNavKey(musicRoute))
                            } else {
                                replaceNavigation3BackStack(
                                    popBiliPaiNavKey(navigation3BackStack)
                                )
                            }
                        },
                        onMatchClick = { contestId ->
                            val matchKey = BiliPaiNavKey.MatchInfo(contestId)
                            if (isEsportsHome) pushNavigation3Key(matchKey)
                            else replaceNavigation3TopWithKey(matchKey)
                        },
                        onArticleCollectionClick = { id ->
                            replaceNavigation3TopWithKey(BiliPaiNavKey.ArticleCollection(id))
                        }
                    )
                }

                @Composable
                fun RenderDynamicDetailEntryContent(key: BiliPaiNavKey) {
                    RenderDynamicDestination(key as BiliPaiNavKey.DynamicDetail) { performSystemBackAction() }
                }

                @Composable
                fun RenderArticleCollectionEntryContent(key: BiliPaiNavKey) {
                    val collectionKey = key as BiliPaiNavKey.ArticleCollection
                    com.android.purebilibili.feature.article.ArticleCollectionScreen(
                        collectionId = collectionKey.collectionId,
                        initialTitle = collectionKey.title,
                        currentArticleId = collectionKey.currentArticleId,
                        onBack = { performSystemBackAction() },
                        onUserClick = { mid -> if (mid > 0L) pushNavigation3Key(BiliPaiNavKey.Space(mid)) },
                        onArticleClick = { id, title ->
                            replaceNavigation3BackStack(openArticleFromCollection(
                                navigation3BackStack, collectionKey.collectionId, id, title,
                            ))
                        },
                        onOpenWeb = { url -> pushNavigation3Key(BiliPaiNavKey.Web(url, collectionKey.title)) },
                    )
                }

                @Composable
                fun RenderSubscriptionArticleEntryContent(key: BiliPaiNavKey) {
                    val subArticleKey = key as BiliPaiNavKey.SubscriptionArticle
                    com.android.purebilibili.feature.home.subscription.SubscriptionArticleRouteScreen(
                        articleKey = subArticleKey.articleKey,
                        onBack = { performSystemBackAction() },
                        onNavigateArticle = { target ->
                            val targetKey = com.android.purebilibili.core.plugin.feed.feedItemKey(target)
                            val updated = navigation3BackStack.dropLast(1) +
                                BiliPaiNavKey.SubscriptionArticle(articleKey = targetKey)
                            replaceNavigation3BackStack(updated)
                        },
                        onOpenWeb = { url ->
                            pushNavigation3Key(
                                BiliPaiNavKey.Web(
                                    url = url,
                                    title = localizedString(R.string.w8h_sub_source_web, "原文网页"),
                                )
                            )
                        },
                    )
                }

                @Composable
                fun RenderArticleDetailEntryContent(key: BiliPaiNavKey) {
                    val articleKey = key as BiliPaiNavKey.ArticleDetail
                    val latestNavTopStillDetail by rememberUpdatedState(
                        navigation3BackStack.lastOrNull().let {
                            it is BiliPaiNavKey.ArticleDetail || it is BiliPaiNavKey.VideoDetail
                        }
                    )
                    DisposableEffect(articleKey.articleId) {
                        onDispose {
                            if (!latestNavTopStillDetail && navigation3ReturnSession.isReturningFromDetail) {
                                navigation3ReturnSession = navigation3ReturnSession.clearReturning()
                            }
                        }
                    }
                    ArticleDetailScreen(
                        articleId = articleKey.articleId,
                        backHandlerEnabled = false,
                        initialTitle = articleKey.title,
                        openCommentRootRpid = articleKey.commentRootRpid,
                        openCommentTargetRpid = articleKey.commentTargetRpid,
                        onArticleClick = { id, title -> pushNavigation3Key(BiliPaiNavKey.ArticleDetail(id, title)) },
                        onAdjacentArticleClick = { id, title ->
                            navigation3ReturnSession = navigation3ReturnSession.clearReturning()
                            replaceNavigation3BackStack(continueArticleReading(
                                navigation3BackStack, articleKey.articleId, id, title,
                            ))
                        },
                        onCollectionClick = { id, title, current ->
                            replaceNavigation3BackStack(openReadingArticleCollection(
                                navigation3BackStack, id, title, current,
                            ))
                        },
                        onLinkClick = { url -> openBilibiliLinkInNavigation3(url) },
                        onOpenWeb = { url -> pushNavigation3Key(BiliPaiNavKey.Web(url, localizedString(R.string.w15_article, "专栏"))) },
                        transitionEnabled = cardTransitionEnabled,
                        onBack = { useSharedReturn ->
                            navigation3ReturnSession = if (useSharedReturn) {
                                navigation3ReturnSession.markReturning(SystemClock.uptimeMillis())
                            } else {
                                navigation3ReturnSession.clearReturning()
                            }
                            replaceNavigation3BackStack(
                                popBiliPaiNavKey(navigation3BackStack)
                            )
                        },
                        onUserClick = { mid ->
                            if (mid > 0) {
                                pushNavigation3Key(BiliPaiNavKey.Space(mid))
                            }
                        }
                    )
                }

                @Composable
                fun RenderBangumiDetailEntryContent(key: BiliPaiNavKey) {
                    RenderBangumiDestination(
                        key as BiliPaiNavKey.BangumiDetail,
                        onBack = { performSystemBackAction() },
                        onSeasonChange = { replaceNavigation3TopWithKey(BiliPaiNavKey.BangumiDetail(seasonId = it)) },
                    )
                }

                val latestSecondaryNavActions = rememberUpdatedState(
                    AppSecondaryNavActions(
                        onBack = { performSystemBackAction() },
                        onPushKey = { pushNavigation3Key(it) },
                        onPushTarget = { pushNavigation3Target(it) },
                        onReplaceTop = { replaceNavigation3TopWithKey(it) },
                        onNavigateToSystemCardWindowOrPush = { navigateToSystemCardWindowOrPush(it) },
                        onNavigateToVideo = { bvid, cid, coverUrl, initialVertical, sourceRoute ->
                            navigateToVideoInNavigation3(
                                bvid = bvid,
                                cid = cid,
                                coverUrl = coverUrl,
                                initialVertical = initialVertical,
                                sourceRoute = sourceRoute,
                            )
                        },
                        onOpenBilibiliLink = ::openBilibiliLinkInNavigation3,
                        onOpenMessageLink = ::openMessageLinkInNavigation3,
                        onOpenDynamicLink = ::openDynamicContentLinkInNavigation3,
                        onPushSearch = ::pushSearchRouteInNavigation3,
                        onOpenNativeTarget = { target -> openBilibiliNativeTargetInNavigation3(target) },
                        onOpenFavoritePgc = ::openFavoritePgc,
                        onOpenEsportsHome = { openEsportsDestination(esportsHomeKey) },
                    )
                )
                val secondaryNavActions = remember {
                    AppSecondaryNavActions(
                        onBack = { latestSecondaryNavActions.value.onBack() },
                        onPushKey = { latestSecondaryNavActions.value.onPushKey(it) },
                        onPushTarget = { latestSecondaryNavActions.value.onPushTarget(it) },
                        onReplaceTop = { latestSecondaryNavActions.value.onReplaceTop(it) },
                        onNavigateToSystemCardWindowOrPush = { latestSecondaryNavActions.value.onNavigateToSystemCardWindowOrPush(it) },
                        onNavigateToVideo = { bvid, cid, coverUrl, initialVertical, sourceRoute ->
                            latestSecondaryNavActions.value.onNavigateToVideo(bvid, cid, coverUrl, initialVertical, sourceRoute)
                        },
                        onOpenBilibiliLink = { latestSecondaryNavActions.value.onOpenBilibiliLink(it) },
                        onOpenMessageLink = { latestSecondaryNavActions.value.onOpenMessageLink(it) },
                        onOpenDynamicLink = { latestSecondaryNavActions.value.onOpenDynamicLink(it) },
                        onPushSearch = { latestSecondaryNavActions.value.onPushSearch(it) },
                        onOpenNativeTarget = { latestSecondaryNavActions.value.onOpenNativeTarget(it) },
                        onOpenFavoritePgc = { latestSecondaryNavActions.value.onOpenFavoritePgc(it) },
                        onOpenEsportsHome = { latestSecondaryNavActions.value.onOpenEsportsHome() },
                    )
                }

                @Composable
                fun RenderNavigationContent(
                    key: BiliPaiNavKey,
                    isBottomPagerPageActive: Boolean = true,
                    isBottomPagerPageVisibleDuringNavigation: Boolean = false,
                    isBottomPagerHosted: Boolean = false,
                ) {
                    val contentRole = resolveBiliPaiNavEntryContentRole(key)
                    when (contentRole) {
                        BiliPaiNavEntryContentRole.MAIN_HOST -> {
                            val entranceReady = com.android.purebilibili.core.ui.animation.LocalAppNavigationEntranceReady.current
                            DisposableEffect(entranceReady) {
                                mainHostNavigationReady.value = entranceReady
                                onDispose {
                                    if (mainHostNavigationReady.value === entranceReady) mainHostNavigationReady.value = null
                                }
                            }
                            // 装饰性工作等待导航落位；目标页的数据收集由独立生命周期控制。
                            // 图片曝光仍走独立可见性门控；玻璃、MD3 与 Miuix 共用此工作边界。
                            val mainHostTransitionScope =
                                com.android.purebilibili.core.ui.LocalVideoDetailNavigationTransitionScope.current
                            // Include the preparation frame before the settle coroutine starts.
                            // Derived state only invalidates content when the page crosses the
                            // fully covered boundary, not for every animation frame.
                            val mainHostStillExposed by remember(mainHostTransitionScope) {
                                derivedStateOf { (mainHostTransitionScope?.relativeDepth ?: 0f) < 1f }
                            }
                            // MainHost 的布局属于底部当前页，不属于覆盖它的详情页。
                            // 底栏暂时退场或延后露出时仍保留来源页占位，避免首页及离屏
                            // 切页参与者一起重组、重新测量；玻璃、MD3、Miuix 沿用各自尺寸。
                            val mainHostBottomBarVisible = resolveMainHostBottomBarVisible()
                            // 滚动隐藏 Dock 时保留这一侧的占位，分区选择器不会跟着换边或切换形态。
                            val mainHostVerticalDockSpace = verticalDockSpace.takeIf {
                                shouldShowMainHostBottomBar() &&
                                    bottomBarVisibilityMode != SettingsManager.BottomBarVisibilityMode.ALWAYS_HIDDEN
                            }
                            val mainHostBottomBarContentPadding = rememberAppBottomBarContentPadding(
                                navigationBarsBottom = WindowInsets.navigationBars
                                    .asPaddingValues()
                                    .calculateBottomPadding(),
                                reserveBottomBar = mainHostBottomBarVisible,
                                isBottomBarFloating = usesFloatingDock,
                                hasUiSkinDecoration = bottomBarUiSkinDecoration != null,
                                isVerticalDock = phoneDockPlacement != PhoneDockPlacement.Horizontal,
                            )
                            CompositionLocalProvider(
                                LocalBottomBarVisible provides mainHostBottomBarVisible,
                                LocalBottomBarContentPadding provides (mainHostBottomBarContentPadding + nowPlayingOverlayPadding),
                                LocalVerticalPhoneDockSpace provides mainHostVerticalDockSpace,
                            ) {
                                // MainHost 已由 NavDisplay entry 外层的
                                // VideoCardTransitionBackgroundRouteContent 持有唯一冻结层。
                                // 此处不能再给 Pager 页挂同一个 snapshotHandle：嵌套
                                // GraphicsLayer.record 会递归录制自身，返回时只剩 shared 卡片、
                                // 来源页变黑。页面路由仍通过 Local source route 提供给卡片匹配。
                                Box(modifier = Modifier.fillMaxSize()) {
                                    // 伴随面板打开时 feed 收窄让位，右侧驻留详情；关闭即回满宽。
                                    MainBottomPagerHost(
                                        modifier = Modifier.fillMaxSize(),
                                        state = mainBottomPagerState,
                                        visibleItems = visibleBottomBarItems,
                                    ) { page, slotItem ->
                                        val pageLifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
                                        // Visible transition participants retain their covers;
                                        // inactive pages still use the normal background work budget.
                                        // 此处只会挂载转场两端及被连续点击中断的退出页。
                                        val pageVisibleDuringNavigation = mainBottomPagerState.isNavigating ||
                                            (mainHostStillExposed && currentNavigation3Key == BiliPaiNavKey.Settings &&
                                                page == mainBottomPagerState.settledPage)
                                        // 目标页立即加载；退出页复用已解码图片静态绘制，避免 GIF、
                                        // 未完成请求和连续切页残留的退出页与目标页争用转场帧。
                                        // 仅依赖目标页身份，不等待转场时钟或后台工作预算恢复。
                                        val pageImageLoadingAllowed =
                                            com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed.current &&
                                                page == mainBottomPagerState.selectedPage
                                        val pageKey = bottomPagerNavKeyForItem(slotItem)
                                        bottomPagerSaveableStateHolder.SaveableStateProvider(
                                            resolveBottomPagerSaveableStateKey(slotItem)
                                        ) {
                                            CompositionLocalProvider(
                                                LocalWindowSizeClass provides (
                                                    if (slotItem == BottomNavItem.HOME) windowSizeClass else sourcePaneWindowSizeClass
                                                ),
                                                LocalAppWindowAdaptiveInfo provides (
                                                    if (slotItem == BottomNavItem.HOME) appWindowAdaptiveInfo else sourcePaneAdaptiveInfo
                                                ),
                                                LocalGlobalWallpaperBackdropVisible provides (
                                                    globalWallpaperEnabled && shouldRenderGlobalHomeWallpaperBackdrop(
                                                        effectScope = effectiveHomeSettings.homeWallpaperEffectScope,
                                                        key = pageKey,
                                                    )
                                                ),
                                                com.android.purebilibili.core.ui.LocalVisualWorkAllowed provides (
                                                    page == mainBottomPagerState.settledPage &&
                                                        bottomPagerBackgroundWorkAllowedNow() && feedPaneVisible
                                                ),
                                                LocalVideoCardSharedElementSourceRoute provides pageKey.toLegacyRoute(),
                                                com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed provides (
                                                    pageImageLoadingAllowed && feedPaneVisible
                                                ),
                                            ) {
                                                MainHostTabBackScope(
                                                    enabled = page == mainBottomPagerState.settledPage &&
                                                        page == mainBottomPagerState.selectedPage &&
                                                        !mainBottomPagerState.isNavigating,
                                                ) {
                                                    RenderNavigationContent(
                                                        key = pageKey,
                                                        isBottomPagerPageActive = page == mainBottomPagerState.selectedPage &&
                                                            currentNavigation3Key == BiliPaiNavKey.MainHost &&
                                                            pageLifecycleState.isAtLeast(Lifecycle.State.STARTED) &&
                                                            !officialVideoChildActive && feedPaneVisible,
                                                        isBottomPagerPageVisibleDuringNavigation = pageVisibleDuringNavigation && feedPaneVisible,
                                                        isBottomPagerHosted = true,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        BiliPaiNavEntryContentRole.HOME ->
                            RenderHomeEntryContent(key, isBottomPagerPageActive, isBottomPagerPageVisibleDuringNavigation)
                        BiliPaiNavEntryContentRole.LISTEN_VIDEO ->
                            RenderListenVideoEntryContent(key)
                        BiliPaiNavEntryContentRole.PERSONAL_RECAP,
                        BiliPaiNavEntryContentRole.PERSONAL_RECAP_UPS,
                        BiliPaiNavEntryContentRole.AICU_QUERY,
                        BiliPaiNavEntryContentRole.ACCOUNT_LEDGER,
                        BiliPaiNavEntryContentRole.FOLLOWING,
                        BiliPaiNavEntryContentRole.UPOWER_RANK,
                        BiliPaiNavEntryContentRole.MEMBER_GUARD,
                        BiliPaiNavEntryContentRole.DOWNLOAD_LIST,
                        BiliPaiNavEntryContentRole.OFFLINE_VIDEO_PLAYER,
                        BiliPaiNavEntryContentRole.LIVE_SEARCH,
                        BiliPaiNavEntryContentRole.LIVE_AREA,
                        BiliPaiNavEntryContentRole.LIVE_AREA_DETAIL,
                        BiliPaiNavEntryContentRole.LIVE_MATCH,
                        BiliPaiNavEntryContentRole.LIVE_FOLLOWING,
                        BiliPaiNavEntryContentRole.REPLY_ME,
                        BiliPaiNavEntryContentRole.AT_ME,
                        BiliPaiNavEntryContentRole.LIKE_ME,
                        BiliPaiNavEntryContentRole.SYSTEM_NOTICE,
                        BiliPaiNavEntryContentRole.CHAT,
                        BiliPaiNavEntryContentRole.PARTITION,
                        BiliPaiNavEntryContentRole.CATEGORY,
                        BiliPaiNavEntryContentRole.BANGUMI,
                        BiliPaiNavEntryContentRole.BANGUMI_PLAYER,
                        BiliPaiNavEntryContentRole.WEEKLY_SERIES,
                        BiliPaiNavEntryContentRole.BGM_DETAIL,
                        BiliPaiNavEntryContentRole.MUSIC_DETAIL,
                        BiliPaiNavEntryContentRole.SPACE_WEB_VIDEOS,
                        BiliPaiNavEntryContentRole.MATCH_INFO,
                        BiliPaiNavEntryContentRole.COMMENT_DETAIL,
                        BiliPaiNavEntryContentRole.LIVE,
                        BiliPaiNavEntryContentRole.BANGUMI_REVIEW ->
                            RenderAppSecondaryNavigationDestination(
                                key = key,
                                role = contentRole,
                                context = context,
                                miniPlayerManager = miniPlayerManager,
                                returnSession = navigation3ReturnSession,
                                actions = secondaryNavActions,
                            )
                        BiliPaiNavEntryContentRole.HISTORY ->
                            RenderHistoryEntryContent(key, isBottomPagerPageActive, isBottomPagerHosted)
                        BiliPaiNavEntryContentRole.DYNAMIC ->
                            RenderDynamicEntryContent(key, isBottomPagerPageActive, isBottomPagerHosted)
                        BiliPaiNavEntryContentRole.SEARCH ->
                            RenderSearchEntryContent(key)
                        BiliPaiNavEntryContentRole.SEARCH_TRENDING ->
                            RenderSearchTrendingEntryContent(key)
                        BiliPaiNavEntryContentRole.TOPIC_DETAIL ->
                            RenderTopicDetailEntryContent(key)
                        BiliPaiNavEntryContentRole.PROFILE ->
                            RenderProfileEntryContent(key, isBottomPagerPageActive, isBottomPagerHosted)
                        BiliPaiNavEntryContentRole.VIDEO_DETAIL ->
                            RenderVideoDetailEntryContent(key)
                        BiliPaiNavEntryContentRole.ONBOARDING,
                        BiliPaiNavEntryContentRole.SETTINGS,
                        BiliPaiNavEntryContentRole.SETTINGS_CATEGORY,
                        BiliPaiNavEntryContentRole.PROCESS_MEMORY,
                        BiliPaiNavEntryContentRole.PERFORMANCE_HISTORY,
                        BiliPaiNavEntryContentRole.SETTINGS_SEARCH,
                        BiliPaiNavEntryContentRole.SETTINGS_ASSISTANT,
                        BiliPaiNavEntryContentRole.OPEN_SOURCE_LICENSES,
                        BiliPaiNavEntryContentRole.APPEARANCE_SETTINGS,
                        BiliPaiNavEntryContentRole.HOME_SETTINGS,
                        BiliPaiNavEntryContentRole.ICON_SETTINGS,
                        BiliPaiNavEntryContentRole.THEME_SKINS,
                        BiliPaiNavEntryContentRole.ANIMATION_SETTINGS,
                        BiliPaiNavEntryContentRole.PLAYBACK_SETTINGS,
                        BiliPaiNavEntryContentRole.PERMISSION_SETTINGS,
                        BiliPaiNavEntryContentRole.SPACE_PRIVACY_SETTINGS,
                        BiliPaiNavEntryContentRole.LOGIN_ACTIVITY_SETTINGS,
                        BiliPaiNavEntryContentRole.MESSAGE_NOTIFICATION_SETTINGS,
                        BiliPaiNavEntryContentRole.CUSTOM_PUSH_SETTINGS,
                        BiliPaiNavEntryContentRole.PLUGINS_SETTINGS,
                        BiliPaiNavEntryContentRole.PLUGIN_CENTER_DETAIL,
                        BiliPaiNavEntryContentRole.CONTENT_FILTER_HISTORY,
                        BiliPaiNavEntryContentRole.JS_PLUGIN_CONTENT,
                        BiliPaiNavEntryContentRole.BPX_CHANNEL,
                        BiliPaiNavEntryContentRole.EXTERNAL_MEDIA,
                        BiliPaiNavEntryContentRole.BOTTOM_BAR_SETTINGS,
                        BiliPaiNavEntryContentRole.SETTINGS_SHARE,
                        BiliPaiNavEntryContentRole.WEB_DAV_BACKUP,
                        BiliPaiNavEntryContentRole.TIPS_SETTINGS,
                        BiliPaiNavEntryContentRole.KEYBOARD_SHORTCUTS_SETTINGS,
                        BiliPaiNavEntryContentRole.GAMEPAD_CONTROL_SETTINGS,
                        BiliPaiNavEntryContentRole.BLOCKED_LIST_SETTINGS,
                        BiliPaiNavEntryContentRole.COMMENT_FRAUD_HISTORY_SETTINGS ->
                            RenderAppSettingsNavigationDestination(
                                key = key,
                                role = contentRole,
                                isBottomPagerHosted = isBottomPagerHosted,
                                settingsViewModelProvider = { settingsViewModel },
                                application = application,
                                mainHazeState = mainHazeState,
                                navigation3BackStack = navigation3BackStack,
                                onReplaceBackStack = ::replaceNavigation3BackStack,
                                onSystemBack = performSystemBackAction,
                                onPushKey = { pushNavigation3Key(it) },
                                onPushTarget = { pushNavigation3Target(it) },
                                onNavigateToVideo = { bvid, cid, coverUrl, onCommitted ->
                                    navigateToVideoInNavigation3(
                                        bvid, cid, coverUrl,
                                        skipPortraitStoryResolution = onCommitted != null,
                                        onNavigationCommitted = onCommitted,
                                    )
                                },
                                privacyLocked = privacyAuthenticationEnabled && !privacySessionUnlocked,
                                onRequestPrivacyUnlock = { onUnlocked ->
                                    if (!privacyAuthenticationEnabled || privacySessionUnlocked) {
                                        onUnlocked()
                                    } else {
                                        onPrivacyAuthenticationRequired(
                                            PrivacyAuthenticationRequest(PrivacyAuthenticationReason.OPEN_PRIVACY_CONTENT),
                                        ) { result ->
                                            when (result) {
                                                PrivacyAuthenticationResult.Success -> {
                                                    privacySessionUnlocked = true
                                                    onUnlocked()
                                                }
                                                is PrivacyAuthenticationResult.Failure -> {
                                                    AppStatusPillBus.showOrToast(context, result.message)
                                                }
                                            }
                                        }
                                    }
                                },
                            )
                        BiliPaiNavEntryContentRole.WATCH_LATER ->
                            RenderWatchLaterEntryContent(key, isBottomPagerPageActive, isBottomPagerHosted)
                        BiliPaiNavEntryContentRole.LIVE_LIST ->
                            RenderLiveListEntryContent(key, isBottomPagerPageActive)
                        BiliPaiNavEntryContentRole.INBOX ->
                            RenderInboxEntryContent(key)
                        BiliPaiNavEntryContentRole.FAVORITE ->
                            RenderFavoriteEntryContent(key, isBottomPagerPageActive, isBottomPagerHosted)
                        BiliPaiNavEntryContentRole.SUBSCRIPTIONS ->
                            com.android.purebilibili.feature.home.subscription.SubscriptionBottomTabScreen(
                                pageActive = isBottomPagerPageActive,
                                isBottomPagerHosted = isBottomPagerHosted,
                                scrollToTopChannel = subscriptionsScrollChannel.takeIf { isBottomPagerHosted },
                                onBack = { performSystemBackAction() },
                                onOpenPluginSettings = { pushNavigation3Key(BiliPaiNavKey.PluginsSettings()) },
                            )
                        BiliPaiNavEntryContentRole.LIKED_VIDEOS ->
                            RenderLikedVideosEntryContent(key)
                        BiliPaiNavEntryContentRole.LOGIN ->
                            RenderLoginEntryContent(key)
                        BiliPaiNavEntryContentRole.STORY ->
                            RenderStoryEntryContent(
                                key,
                                isBottomPagerPageActive,
                                isFeedEntrySelected = !isBottomPagerHosted ||
                                    visibleBottomBarItems.getOrNull(mainBottomPagerState.settledPage) == BottomNavItem.STORY,
                            )
                        BiliPaiNavEntryContentRole.AUDIO_MODE ->
                            RenderAudioModeEntryContent(key)
                        BiliPaiNavEntryContentRole.SEASON_SERIES_DETAIL ->
                            RenderSeasonSeriesDetailEntryContent(key)
                        BiliPaiNavEntryContentRole.NATIVE_MUSIC ->
                            RenderNativeMusicEntryContent(key)
                        BiliPaiNavEntryContentRole.SPACE ->
                            RenderSpaceEntryContent(key)
                        BiliPaiNavEntryContentRole.WEB ->
                            RenderWebEntryContent(key)
                        BiliPaiNavEntryContentRole.DYNAMIC_DETAIL ->
                            RenderDynamicDetailEntryContent(key)
                        BiliPaiNavEntryContentRole.ARTICLE_COLLECTION ->
                            RenderArticleCollectionEntryContent(key)
                        BiliPaiNavEntryContentRole.ARTICLE_DETAIL ->
                            RenderArticleDetailEntryContent(key)
                        BiliPaiNavEntryContentRole.SUBSCRIPTION_ARTICLE ->
                            RenderSubscriptionArticleEntryContent(key)
                        BiliPaiNavEntryContentRole.BANGUMI_DETAIL ->
                            RenderBangumiDetailEntryContent(key)
                    }
                }

                LaunchedEffect(companionVideoDetailKey, videoCompanionEnabled) {
                    if (companionVideoDetailKey != null && !videoCompanionEnabled) {
                        closeCompanionVideoDetail()
                    }
                }
                LaunchedEffect(useCompanionFeedWidth) {
                    if (!useCompanionFeedWidth) companionPaneState.cancelDrag()
                }
                LaunchedEffect(
                    currentNavigation3Key,
                    miniPlayerMotion,
                    windowConfiguration.screenWidthDp,
                    windowConfiguration.screenHeightDp,
                    windowDensity.density,
                ) {
                    miniPlayerMotion?.discardBackGesture()
                }
                Box(Modifier.fillMaxSize().then(if (companionSessionVisible) Modifier.clipToBounds() else Modifier)) {
                val companionPaneMotionState = rememberCompanionPaneMotionState(
                    paneVisible = companionVideoDetailVisible,
                    videoFillsWindow = companionVideoFillsWindow,
                    reducedMotion = systemReduceMotion,
                    activeVideoIdentity = companionVideoDetailKey?.let { "${it.bvid}:${it.cid}" },
                )
                val playbackOwnsNavigationMotion =
                    miniPlayerMotion?.ownsNavigationMotion == true || nowPlayingBackPreview
                val systemWindowCaptureNeeded = remember(hostActivity, homeSettings.cardTransitionMethod, systemCardTransitionEnabled) {
                    systemCardTransitionEnabled &&
                        com.android.purebilibili.feature.video.SystemVideoCardTransition
                            .deviceCapability(hostActivity, homeSettings.cardTransitionMethod)
                            .usesSystemWindow
                }
                BiliPaiNavDisplayHost(
                    backStack = navigation3BackStack,
                    systemWindowEntry = systemWindowEntry,
                    onOpenCardContainer = { navigateToSystemCardWindowOrPush(it) },
                    activeMainHostRoute = activeBottomTabRoute,
                    wallpaperEffectScope = effectiveHomeSettings.homeWallpaperEffectScope,
                    cardTransitionEnabled = cardTransitionEnabled && !systemReduceMotion,
                    sharedContainerFallbackEnabled = sharedContainerFallbackEnabled && !playbackOwnsNavigationMotion,
                    providedNavigationSharedSources = navigationSharedSources,
                    systemVideoCardCaptureEnabled = systemWindowCaptureNeeded && !playbackOwnsNavigationMotion,
                    videoMiniPlayerDeparture = playbackOwnsNavigationMotion,
                    videoTransitionRealtimeBlurEnabled = videoTransitionRealtimeBlurEnabled,
                    isLightBackground = isLightBackground,
                    reduceMotion = systemReduceMotion,
                    wrapInSharedTransitionLayout = false,
                    videoSharedTransitionDurationMillis =
                        effectiveVideoCardTransitionDurationMillis,
                    videoCardClock = videoCardTransitionClock,
                    predictiveBackAnimationStyle = predictiveBackAnimationStyle,
                    predictiveBackExitDirection = predictiveBackExitDirection,
                    miuixTransitionBlurEnabled =
                        appNavigationSettings.miuixTransitionBlurEnabled,
                    miuixPredictiveBackMaxProgressPercent =
                        appNavigationSettings.miuixPredictiveBackMaxProgressPercent,
                    sourceMetadata = navigation3SourceMetadata,
                    programmaticBackDispatcher = navigation3ProgrammaticBackDispatcher,
                    // List cover waits for the live handoff window; list info is native throughout return.
                    settingsContainerMorphEnabled =
                        appNavigationSettings.settingsContainerMorphEnabled,
                    preferWholeCardReturn = false,
                    // 会话、伴随面板与强手势/冲突页使用各自的返回入口，外层横滑会冲突或预览错误的页面。
                    allowFullScreenSwipeBack = !companionSessionVisible &&
                        !(currentNavigation3Key == BiliPaiNavKey.Inbox && inboxConversationVisible) &&
                        com.android.purebilibili.navigation3.shouldAllowFullScreenSwipeBackForKey(currentNavigation3Key),
                    onBack = { performSystemBackAction() },
                    onInterceptVideoBack = { interceptVideoBackForPlaybackHandoff() },
                    onPrepareVideoCardGesture = {
                        com.android.purebilibili.core.performance.PerformanceCapture.recordDataEvent(
                            "video_detail", "return_preview",
                        )
                        refreshVideoCardReturnGeometry()
                        maybePrefetchHomeCoversForVideoReturn(preview = true)
                    },
                    onStartMiniPlayerBackGesture = { progress ->
                        startVideoMiniPlayerBackGesture(progress) || prepareNowPlayingBackPreview()
                    },
                    onCancelVideoCardGesture = {
                        com.android.purebilibili.core.performance.PerformanceCapture.recordDataEvent(
                            "video_detail", "return_cancelled",
                        )
                        homeCoverPrefetch.cancel()
                        nowPlayingBackPreview = false
                        val miniPlayerRestoring = miniPlayerMotion?.cancelBackGesture() == true
                        val cancelledRoute = navigation3BackStack.lastOrNull()
                        if (!miniPlayerRestoring && shouldRecoverVideoPlayerAfterBackCancellation(
                                currentKey = cancelledRoute,
                                targetKey = navigation3BackStack.getOrNull(navigation3BackStack.lastIndex - 1),
                            )
                        ) {
                            predictiveBackCancelRecovery = cancelledRoute to (predictiveBackCancelRecovery.second + 1)
                        }
                    },
                    onPrepareVideoCardSharedReturn = {
                        com.android.purebilibili.core.performance.PerformanceCapture.recordDataEvent(
                            "video_detail", "return_commit_requested",
                        )
                        // 普通返回(顶部按钮/系统手势提交)兜底预热。
                        maybePrefetchHomeCoversForVideoReturn(preview = false)
                        val previousKey =
                            navigation3BackStack.getOrNull(navigation3BackStack.lastIndex - 1)
                        markNavigation3VideoReturnBeforeBackAction(targetKey = previousKey)
                        navigation3ReturnSession.isQuickReturnFromDetail
                    },
                    pendingRelatedReturnCount = navigation3ReturnSession.pendingRelatedReturnCount,
                    relatedReturnRequestId = navigation3ReturnSession.relatedReturnRequestId,
                    onRelatedVideoDetailReturned = { generation, requestId ->
                        val restored = navigation3ReturnSession
                            .restorePendingRelatedReturns(generation, requestId)
                        if (restored !== navigation3ReturnSession) {
                            navigation3ReturnSession = restored
                            CardPositionManager.restoreVideoSource(
                                sourceKey = restored.lastVideoSourceKey,
                                sourceOwner = restored.transitionSession?.sourcePixelOwner,
                            )
                            true
                        } else false
                    },
                    videoSourceGeneration = navigation3ReturnSession.sourceGeneration,
                    isTopEntryNavigationSettled = isMainHostTop && navSettledNow,
                    forceCardTransitionResetSignal = forceCardTransitionResetSignal,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (companionSessionVisible) Modifier.layout { measurable, constraints ->
                                val widthDp = constraints.maxWidth.toDp().value
                                val feedWidth = if (useCompanionFeedWidth) {
                                    (constraints.maxWidth * companionPaneState.measuredFeedFraction(widthDp)).toInt()
                                } else constraints.maxWidth
                                val placeable = measurable.measure(constraints.copy(minWidth = feedWidth, maxWidth = feedWidth))
                                layout(constraints.maxWidth, placeable.height) {
                                    if (feedPaneVisible) placeable.placeRelative(0, 0)
                                }
                            }.clipToBounds() else Modifier,
                        )
                        .companionFeedPaneMotion(
                            motionState = companionPaneMotionState,
                            layoutDirection = windowLayoutDirection,
                            active = (companionSessionVisible && feedPaneVisible) ||
                                companionPaneMotionState.isFeedCloseSettling,
                        )
                        .foldableHingePaneParallax(
                            side = FoldableHingePaneSide.Start,
                            isDualPane = companionSessionVisible && useCompanionFeedWidth && !companionVideoFillsWindow,
                            hingeOrientation = appWindowAdaptiveInfo.foldingFeature.hingeOrientation,
                        )
                        .onGloballyPositioned { coordinates ->
                            navigationHostOriginInRoot = coordinates.positionInRoot()
                        },
                ) { key ->
                    navigation3SaveableStateHolder.SaveableStateProvider(
                        key = resolveNavigation3SaveableStateKey(key)
                    ) {
                        VideoCardTransitionBackgroundRouteContent(key) {
                            val feedLifecycleOwner = androidx.lifecycle.compose.rememberLifecycleOwner(
                                maxLifecycle = if (feedPaneVisible) Lifecycle.State.RESUMED else Lifecycle.State.CREATED,
                            )
                            CompositionLocalProvider(
                                LocalLifecycleOwner provides feedLifecycleOwner,
                                LocalStatusBarScrollToTopEnabled provides (
                                    statusBarScrollToTopEnabled && key == currentNavigation3Key && feedPaneVisible &&
                                        !companionVideoDetailVisible && !isInPipMode && !hasPendingExternalNavigation
                                ),
                                com.android.purebilibili.core.ui.blur.LocalProgressiveBackdropExposed provides
                                    (com.android.purebilibili.core.ui.blur.LocalProgressiveBackdropExposed.current && feedPaneVisible),
                                com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed provides
                                    (com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed.current &&
                                        feedPaneVisible && !companionPaneState.isDragging),
                                LocalWindowSizeClass provides (
                                    if (key == BiliPaiNavKey.MainHost) windowSizeClass else sourcePaneWindowSizeClass
                                ),
                                LocalAppWindowAdaptiveInfo provides (
                                    if (key == BiliPaiNavKey.MainHost) appWindowAdaptiveInfo else sourcePaneAdaptiveInfo
                                ),
                                com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed provides (
                                    com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed.current && feedPaneVisible
                                ),
                                com.android.purebilibili.core.ui.LocalVisualWorkAllowed provides
                                    (key == currentNavigation3Key && feedPaneVisible),
                                com.android.purebilibili.feature.video.screen.LocalCompanionActiveVideoBvid provides
                                    (companionPlaybackIdentity?.first ?: companionVideoDetailKey?.bvid)
                                        .takeIf { companionSessionVisible && companionCanSplit },
                                com.android.purebilibili.feature.plugin.bpx.LocalExternalMediaLauncher provides { launchId ->
                                    pushNavigation3Key(BiliPaiNavKey.ExternalMedia(launchId))
                                },
                                com.android.purebilibili.feature.plugin.bpx.LocalBpxChannelLauncher provides { extensionId, mountId ->
                                    pushNavigation3Key(BiliPaiNavKey.BpxChannel(extensionId, mountId))
                                },
                            ) {
                                RenderNavigationContent(key)
                            }
                        }
                    }
                }
                // 伴随面板：feed 驻留左侧，详情引擎整体挂主宿主层右栏。
                if (companionVideoDetailKey != null) {
                    VideoDetailCompanionPane(
                        modifier = Modifier
                            .fillMaxSize()
                            .layout { measurable, constraints ->
                                val widthDp = constraints.maxWidth.toDp().value
                                // 沉浸播放临时占满内容区，不改变用户提交的分栏比例；三种材质共用。
                                val videoWidth = if (companionVideoFillsWindow) constraints.maxWidth else
                                    (constraints.maxWidth * companionPaneState.measuredVideoFraction(widthDp)).toInt()
                                val placeable = measurable.measure(constraints.copy(minWidth = videoWidth, maxWidth = videoWidth))
                                layout(constraints.maxWidth, placeable.height) {
                                    if (companionVideoDetailVisible) {
                                        placeable.placeRelative(constraints.maxWidth - videoWidth, 0)
                                    }
                                }
                            }
                            .clipToBounds()
                            .companionVideoPaneMotion(
                                motionState = companionPaneMotionState,
                                layoutDirection = windowLayoutDirection,
                            )
                            .foldableHingePaneParallax(
                                side = FoldableHingePaneSide.End,
                                isDualPane = companionSessionVisible && useCompanionFeedWidth && !companionVideoFillsWindow,
                                hingeOrientation = appWindowAdaptiveInfo.foldingFeature.hingeOrientation,
                            ),
                    )
                    if (useCompanionFeedWidth && !companionImmersivePlayback) CompanionPaneDivider(
                        state = companionPaneState,
                        contentWidth = companionContentWidth,
                        modifier = Modifier.zIndex(2f),
                    )
                }
                } // global companion layout
                }
                // 必须画在内容之上：挂在内容之前会被首页不透明内容整块盖住，只在侧栏下方的透明缝隙露出。
                AppUpdateHighlightsBridge(
                    mainBottomPagerState = mainBottomPagerState,
                    homeFeedScrollInProgressState = homeFeedScrollInProgressState,
                    allowAutomaticBase = !entryDialogsBlocked &&
                        com.android.purebilibili.feature.settings.highlights.isHomeRouteForAutomaticHighlights(
                            isMainHostTop = currentNavigation3Key == BiliPaiNavKey.MainHost,
                            isHomeBottomTab = currentBottomNavItem == BottomNavItem.HOME,
                            currentRoute = currentRoute,
                            homeRoute = ScreenRoutes.Home.route,
                        ) &&
                        !foregroundSettling && !deferGlobalWallpaperPalette &&
                        !companionSessionVisible && !sidebarAccountSwitcherVisible &&
                        !isBottomBarSearchSelected &&
                        !isInPipMode && miniPlayerManager?.isPlaying != true &&
                        miniPlayerManager?.isMiniMode != true &&
                        !hasPendingExternalNavigation,
                    onAnnualReport = { report -> navigateToSystemCardWindowOrPush(report) },
                )
            } // End of Content Box
            if (isRightSidebar) {
                AppNavigationSideBarSlot(
                    context = context,
                    coroutineScope = coroutineScope,
                    visible = windowSizeClass.shouldUseSideNavigation && sideBarMountGate,
                    useSideNavigation = useSideNavigation,
                    isRightSidebar = true,
                    navMotionSpec = navMotionSpec,
                    exposeWallpaper = globalWallpaperEnabled && exposeGlobalHomeWallpaperChrome,
                    currentItem = currentBottomNavItem,
                    onItemClick = handleNavItemClick,
                    scrollChannels = scrollChannels,
                    hazeState = if (isBottomBarBlurEnabled) mainHazeState else null,
                    visibleItems = visibleBottomBarItems,
                    homeSettings = bottomBarHomeSettings,
                    appNavigationSettings = appNavigationSettings,
                    uiSkinDecoration = bottomBarUiSkinDecoration,
                    onAccountSwitchClick = if (appNavigationSettings.sidebarAccountSwitcherEnabled) {
                        { sidebarAccountSwitcherVisible = true }
                    } else null,
                )
            }
            } // End of navigation content row

            AppNavigationBottomChromeAndOverlays(
                context = context,
                coroutineScope = coroutineScope,
                audioDockState = audioDockState,
                scrollChannels = scrollChannels,
                backdropAndMotion = backdropAndMotion,
                mainHazeState = mainHazeState,
                appNavigationSettings = appNavigationSettings,
                effectiveHomeSettings = effectiveHomeSettings,
                bottomBarHomeSettings = bottomBarHomeSettings,
                appWindowAdaptiveInfo = appWindowAdaptiveInfo,
                windowSizeClass = windowSizeClass,
                navigation3ReturnSession = navigation3ReturnSession,
                videoCardTransitionClock = videoCardTransitionClock,
                videoCardChromeExposure = videoCardChromeExposure,
                videoCardSourceChromeVisible = videoCardSourceChromeVisible,
                activeBottomTabRoute = activeBottomTabRoute,
                currentNavigation3Key = currentNavigation3Key,
                currentBottomNavItem = currentBottomNavItem,
                mainBottomPagerState = mainBottomPagerState,
                bottomPagerDraggingProvider = bottomPagerDraggingProvider,
                dynamicViewModel = dynamicViewModel,
                dynamicUnreadDisplay = dynamicUnreadDisplay,
                miniPlayerManager = miniPlayerManager,
                navigationSharedSources = navigationSharedSources,
                companionPaneState = companionPaneState,
                companionFeedWidth = companionFeedWidth,
                companionSessionVisible = companionSessionVisible,
                companionImmersivePlayback = companionImmersivePlayback,
                companionContentWidth = companionContentWidth,
                navMotionSpec = navMotionSpec,
                driveBottomBarByProgress = driveBottomBarByProgress,
                showAudioNowPlayingInDock = showAudioNowPlayingInDock,
                showAudioNowPlayingIndependent = showAudioNowPlayingIndependent,
                pauseNowPlayingArtworkRotation = pauseNowPlayingArtworkRotation,
                isReturningSameAudioVideo = isReturningSameAudioVideo,
                isBottomBarBlurEnabled = isBottomBarBlurEnabled,
                isBottomBarFloating = isBottomBarFloating,
                phoneDockPlacement = phoneDockPlacement,
                verticalDockSpace = verticalDockSpace,
                isRightSidebar = isRightSidebar,
                isTabletLayout = isTabletLayout,
                navigationContentWidthPx = navigationContentWidthPx,
                inboxConversationVisible = inboxConversationVisible,
                globalWallpaperEnabled = globalWallpaperEnabled,
                exposeGlobalHomeWallpaperChrome = exposeGlobalHomeWallpaperChrome,
                liquidGlassRenderConfig = liquidGlassRenderConfig,
                floatingBackdropDemand = floatingBackdropDemand,
                bottomBarSearchPanelEnabled = bottomBarSearchPanelEnabled,
                searchAutocompleteEnabled = searchAutocompleteEnabled,
                bottomBarSearchLaunchKey = bottomBarSearchLaunchKey,
                bottomBarLabelMode = bottomBarLabelMode,
                visibleBottomBarItems = visibleBottomBarItems,
                bottomBarUiSkinDecoration = bottomBarUiSkinDecoration,
                homeFeedScrollInProgressState = homeFeedScrollInProgressState,
                isBottomBarSearchSelected = isBottomBarSearchSelected,
                shouldInterceptTabBack = shouldInterceptTabBack,
                performSystemBackAction = performSystemBackAction,
                appBulletinController = appBulletinController,
                imagePreviewPageMotion = imagePreviewPageMotion,
                canShowProcessMemoryOverlay = hostWindowFocused && hostWindowResumed && !isInPipMode &&
                    !entryDialogsBlocked && currentNavigation3Key != BiliPaiNavKey.ProcessMemory,
                onNavItemClick = handleNavItemClick,
                onSearchClick = { requestSearchFromBottomBar() },
                onSearchKeywordSubmit = submitBottomBarSearchKeyword,
                onNavigateToSystemCardWindowOrPush = { key, useRecorded ->
                    navigateToSystemCardWindowOrPush(key, useRecordedCardSource = useRecorded)
                },
                onNavigateToVideoRoute = { route, sourceRoute, useRecorded ->
                    navigateToVideoRouteInNavigation3(
                        route = route,
                        sourceRoute = sourceRoute,
                        useRecordedCardSource = useRecorded,
                    )
                },
                onPushTarget = { pushNavigation3Target(it) },
                onOpenProcessMemoryDetails = { pushNavigation3Key(BiliPaiNavKey.ProcessMemory) },
            )
        } // End of Main Box
            } // Same-window glass menus
        } // End of CompositionLocalProvider
    }
}

private fun dispatchPopularFeedFromLink(
    context: android.content.Context,
    target: BilibiliNavigationTarget.PopularFeed,
    navigation3BackStack: List<BiliPaiNavKey>,
    visibleBottomBarItems: List<BottomNavItem>,
    switchMainBottomPagerPage: (Int) -> Unit,
    homeViewModel: HomeViewModel,
    replaceNavigation3BackStack: (List<BiliPaiNavKey>) -> Unit,
) {
    if (navigation3BackStack.firstOrNull() != BiliPaiNavKey.MainHost) {
        val popularLink = buildString {
            append("bilibili://popular/")
            append(target.subCategoryKey)
            target.weeklyNumber?.takeIf { it > 0 }?.let { append("?number=$it") }
        }
        context.startActivity(
            android.content.Intent(context, com.android.purebilibili.MainActivity::class.java).apply {
                addFlags(
                    android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
                putExtra(com.android.purebilibili.EXTRA_PENDING_NAVIGATION_ROUTE, popularLink)
            }
        )
        context.findActivity()?.finish()
    } else {
        val homeIndex = visibleBottomBarItems.indexOf(BottomNavItem.HOME)
        if (homeIndex >= 0) {
            switchMainBottomPagerPage(homeIndex)
        }
        homeViewModel.switchPopularSubCategory(
            when (target.subCategoryKey) {
                "weekly" -> PopularSubCategory.WEEKLY
                "rank" -> PopularSubCategory.RANKING
                "all", "precious" -> PopularSubCategory.PRECIOUS
                else -> PopularSubCategory.COMPREHENSIVE
            }
        )
        homeViewModel.switchCategory(HomeCategory.POPULAR)
        replaceNavigation3BackStack(popBiliPaiNavKeyToRoot(navigation3BackStack))
    }
}

private fun dispatchOpenBilibiliLink(
    context: android.content.Context,
    coroutineScope: kotlinx.coroutines.CoroutineScope,
    linkOpenGate: com.android.purebilibili.feature.web.LinkOpenGate,
    rawLink: String,
    navigation3BackStack: List<BiliPaiNavKey>,
    companionVideoDetailKeyProvider: () -> BiliPaiNavKey.VideoDetail?,
    canNavigate: () -> Boolean,
    openNativeTarget: (BilibiliNavigationTarget) -> Boolean,
    pushKey: (BiliPaiNavKey) -> Unit,
    openExternalUri: (String) -> Unit,
) {
    if (!linkOpenGate.tryAcquire(SystemClock.elapsedRealtime())) return

    var resolving = false
    try {
        val action = resolveBilibiliLinkNavigationAction(rawLink)
        val nativeTarget = (action as? BilibiliLinkNavigationAction.NativeTarget)?.target
        val shortUrl = (action as? BilibiliLinkNavigationAction.InAppWeb)?.url
            ?.takeIf(::isBilibiliShortWebLink)
        if (shortUrl != null || (nativeTarget is BilibiliNavigationTarget.Video && nativeTarget.needsPageCid)) {
            val sourceStack = navigation3BackStack.toList()
            val sourcePane = companionVideoDetailKeyProvider()
            val job = coroutineScope.launch {
                val target = nativeTarget ?: shortUrl?.let { BilibiliNavigationTargetParser.resolve(it) }
                val resolved = if (target is BilibiliNavigationTarget.Video) target.resolvePageCid() else target
                if (navigation3BackStack.toList() != sourceStack || companionVideoDetailKeyProvider() != sourcePane) {
                    return@launch
                }
                when {
                    target is BilibiliNavigationTarget.Video && resolved == null -> {
                        AppStatusPillBus.showOrToast(
                            context,
                            com.android.purebilibili.R.string.video_link_part_unavailable,
                        )
                    }
                    resolved != null && openNativeTarget(resolved) -> Unit
                    shortUrl != null && canNavigate() -> pushKey(BiliPaiNavKey.Web(shortUrl))
                    else -> Unit
                }
            }
            resolving = true
            job.invokeOnCompletion { linkOpenGate.release() }
            return
        }

        when (action) {
            is BilibiliLinkNavigationAction.NativeTarget -> openNativeTarget(action.target)
            is BilibiliLinkNavigationAction.InAppWeb -> {
                if (canNavigate()) pushKey(BiliPaiNavKey.Web(action.url))
            }
            is BilibiliLinkNavigationAction.External -> {
                if (com.android.purebilibili.feature.web.shouldAttemptInstantArticle(action.url)) {
                    val cachedTitle = com.android.purebilibili.feature.web.peekCachedPreviewTitle(action.url).orEmpty()
                    pushKey(BiliPaiNavKey.Web(action.url, title = cachedTitle))
                } else {
                    runCatching { openExternalUri(action.url) }
                }
            }
            BilibiliLinkNavigationAction.None -> Unit
        }
    } finally {
        if (!resolving) linkOpenGate.release()
    }
}

private fun dispatchBottomBarSearchKeyword(
    keyword: String,
    bottomBarSearchEnabled: Boolean,
    listScopedSearchEnabled: Boolean,
    currentNavigation3Key: BiliPaiNavKey?,
    currentBottomNavItem: BottomNavItem,
    historyListScopedSearchChannel: kotlinx.coroutines.channels.Channel<String>,
    favoriteListScopedSearchChannel: kotlinx.coroutines.channels.Channel<String>,
    watchLaterListScopedSearchChannel: kotlinx.coroutines.channels.Channel<String>,
    dynamicListScopedSearchChannel: kotlinx.coroutines.channels.Channel<String>,
    onFallbackSubmitSearch: (String) -> Unit,
) {
    val listScopedSearchActive = com.android.purebilibili.feature.list.isListScopedSearchActive(
        bottomBarSearchEnabled = bottomBarSearchEnabled,
        listScopedSearchEnabled = listScopedSearchEnabled,
    )
    val channelKind = if (currentNavigation3Key == BiliPaiNavKey.Dynamic) {
        ListScopedSearchChannelKind.DYNAMIC
    } else {
        resolveListScopedSearchChannelKind(currentBottomNavItem.name)
    }
    val dynamicScopeReachable = channelKind == ListScopedSearchChannelKind.DYNAMIC &&
        (currentNavigation3Key == BiliPaiNavKey.MainHost ||
            currentNavigation3Key == BiliPaiNavKey.Dynamic)
    val scopedHostReachable = currentNavigation3Key == BiliPaiNavKey.MainHost || dynamicScopeReachable
    val scopedChannel = if (listScopedSearchActive && scopedHostReachable) {
        when (channelKind) {
            ListScopedSearchChannelKind.HISTORY -> historyListScopedSearchChannel
            ListScopedSearchChannelKind.FAVORITE -> favoriteListScopedSearchChannel
            ListScopedSearchChannelKind.WATCH_LATER -> watchLaterListScopedSearchChannel
            ListScopedSearchChannelKind.DYNAMIC -> dynamicListScopedSearchChannel
            ListScopedSearchChannelKind.NONE -> null
        }
    } else {
        null
    }
    val submitAction = resolveSearchSubmitAction(keyword)
    com.android.purebilibili.core.util.Logger.w(DYNAMIC_SEARCH_DIAG_TAG) {
        "stage=submit, active=$listScopedSearchActive, " +
            "bottomSearch=$bottomBarSearchEnabled, " +
            "listScoped=$listScopedSearchEnabled, " +
            "host=${currentNavigation3Key?.javaClass?.simpleName}, " +
            "hostMatch=${currentNavigation3Key == BiliPaiNavKey.MainHost}, " +
            "dynamicNav=${currentNavigation3Key == BiliPaiNavKey.Dynamic}, " +
            "bottomItem=${currentBottomNavItem.name}, kind=$channelKind, " +
            "channelNull=${scopedChannel == null}, " +
            "actionKind=${submitAction::class.simpleName}, qLen=${keyword.trim().length}"
    }
    if (scopedChannel != null && submitAction is SearchSubmitAction.OpenSearch) {
        val normalizedKeyword = keyword.trim()
        val sendResult = scopedChannel.trySend(normalizedKeyword)
        com.android.purebilibili.core.util.Logger.w(DYNAMIC_SEARCH_DIAG_TAG) {
            "stage=send, kind=$channelKind, sent=${sendResult.isSuccess}, " +
                "qLen=${normalizedKeyword.length}"
        }
    } else {
        onFallbackSubmitSearch(keyword)
    }
}

@Composable
private fun AppNavigationPendingRouteEffects(
    pendingVideoId: String?,
    pendingShortcutRoute: String?,
    pendingNavigationRoute: String?,
    navigation3BackStack: List<BiliPaiNavKey>,
    currentRoute: String?,
    miniPlayerManager: MiniPlayerManager?,
    navigateToVideoInNavigation3: (String) -> Unit,
    onPendingVideoIdConsumed: (String) -> Unit,
    pushNavigation3Route: (String) -> Unit,
    onPendingShortcutRouteConsumed: (String) -> Unit,
    openBilibiliLinkInNavigation3: (String) -> Unit,
    requestBottomPagerPageForRoute: (String) -> Boolean,
    onPushLegacyNavKey: (BiliPaiNavKey) -> Unit,
    onPendingNavigationRouteConsumed: (String) -> Unit,
) {
    LaunchedEffect(pendingVideoId) {
        pendingVideoId?.let { videoId ->
            val currentVideoBvid = (navigation3BackStack.lastOrNull() as? BiliPaiNavKey.VideoDetail)?.bvid
            if (
                shouldNavigateToVideoFromNotification(
                    currentRoute = currentRoute,
                    currentBvid = currentVideoBvid,
                    targetBvid = videoId,
                )
            ) {
                miniPlayerManager?.isNavigatingToVideo = true
                navigateToVideoInNavigation3(videoId)
            }
            onPendingVideoIdConsumed(videoId)
        }
    }
    LaunchedEffect(pendingShortcutRoute) {
        pendingShortcutRoute?.let { route ->
            resolveShortcutRoute(route)?.let { targetRoute ->
                pushNavigation3Route(targetRoute)
            }
            onPendingShortcutRouteConsumed(route)
        }
    }
    LaunchedEffect(pendingNavigationRoute) {
        pendingNavigationRoute?.let { route ->
            if (route.startsWith("bilibili://", ignoreCase = true) ||
                route.startsWith("bili://", ignoreCase = true)
            ) {
                openBilibiliLinkInNavigation3(route)
            } else if (!requestBottomPagerPageForRoute(route)) {
                onPushLegacyNavKey(legacyRouteToBiliPaiNavKey(route))
            }
            onPendingNavigationRouteConsumed(route)
        }
    }
}

private class AppNavigationTransitionSettleGate(
    val isMainHostTop: Boolean,
    val navSettledNow: Boolean,
    val effectiveNavSettled: Boolean,
    val effectiveCardIdle: Boolean,
    val hasReturningDetailOnStack: Boolean,
    val cardTransitionGestureActive: Boolean,
    val navigationSettleTimedOutState: MutableState<Boolean>,
)

@Composable
private fun rememberAppNavigationTransitionSettleGate(
    videoCardTransitionClock: com.android.purebilibili.core.ui.transition.VideoCardTransitionClock,
    navigation3BackStack: List<BiliPaiNavKey>,
    mainBottomPagerState: MainBottomPagerState,
    mainHostNavigationReady: MutableState<androidx.compose.runtime.State<Boolean>?>,
    navigation3ReturnSession: BiliPaiReturnSessionState,
    navigation3ReturnSessionState: MutableState<BiliPaiReturnSessionState>,
): AppNavigationTransitionSettleGate {
    val cardTransitionIdleNow = videoCardTransitionClock.phase ==
        com.android.purebilibili.core.ui.transition.VideoCardTransitionBackgroundPhase.IDLE &&
        videoCardTransitionClock.settleState == VideoCardTransitionSettleState.Idle
    val cardTransitionGestureActive =
        videoCardTransitionClock.settleState == VideoCardTransitionSettleState.InteractiveSeek
    val hasCardMorphTargetOnStack = hasCardMorphDestination(navigation3BackStack)
    var cardTransitionTimedOut by remember { androidx.compose.runtime.mutableStateOf(false) }
    LaunchedEffect(cardTransitionIdleNow, hasCardMorphTargetOnStack, cardTransitionGestureActive) {
        if (cardTransitionIdleNow || hasCardMorphTargetOnStack) {
            cardTransitionTimedOut = false
            return@LaunchedEffect
        }
        if (cardTransitionGestureActive) return@LaunchedEffect
        kotlinx.coroutines.delay(CARD_TRANSITION_STUCK_TIMEOUT_MS)
        com.android.purebilibili.core.util.Logger.w(
            "AppNavigation",
            "Card transition timed out (${CARD_TRANSITION_STUCK_TIMEOUT_MS}ms); releasing background work gate",
        )
        cardTransitionTimedOut = true
    }
    val isMainHostTop = navigation3BackStack.lastOrNull() == BiliPaiNavKey.MainHost
    val navSettledNow = mainHostNavigationReady.value?.value == true
    val navigationSettleTimedOutState = remember { mutableStateOf(false) }
    var navigationSettleTimedOut by navigationSettleTimedOutState
    LaunchedEffect(
        isMainHostTop,
        navSettledNow,
        mainBottomPagerState,
        cardTransitionGestureActive,
    ) {
        if (!isMainHostTop || navSettledNow) {
            navigationSettleTimedOut = false
            return@LaunchedEffect
        }
        snapshotFlow { mainBottomPagerState.isNavigating }.collectLatest { isPagerNavigating ->
            if (!shouldArmNavigationSettleTimeout(
                    isMainHostTop = isMainHostTop,
                    isNavigationSettled = navSettledNow,
                    isPagerNavigating = isPagerNavigating,
                    isCardGestureInProgress = cardTransitionGestureActive,
                )
            ) {
                return@collectLatest
            }
            kotlinx.coroutines.delay(CARD_TRANSITION_STUCK_TIMEOUT_MS)
            com.android.purebilibili.core.util.Logger.w(
                "AppNavigation",
                "MainHost navigation settle timed out (${CARD_TRANSITION_STUCK_TIMEOUT_MS}ms); releasing background work gate",
            )
            navigationSettleTimedOut = true
        }
    }
    val hasReturningDetailOnStack = hasReturningDetailDestination(navigation3BackStack)
    val effectiveNavSettled = navSettledNow || navigationSettleTimedOut
    val effectiveCardIdle = cardTransitionIdleNow || cardTransitionTimedOut
    val returnReconcileAction = resolveReturnSessionReconciliationAction(
        isReturningFromDetail = navigation3ReturnSession.isReturningFromDetail,
        hasReturningDetailOnStack = hasReturningDetailOnStack,
        isNavigationSettled = effectiveNavSettled,
        isCardTransitionIdle = effectiveCardIdle,
        isCardGestureInProgress = cardTransitionGestureActive,
    )
    NavigationReturnSessionCleanupEffect(
        returnReconcileAction = returnReconcileAction,
        hasReturningDetailOnStack = hasReturningDetailOnStack,
        navigation3BackStack = navigation3BackStack,
        returnSessionState = navigation3ReturnSessionState,
    )
    return AppNavigationTransitionSettleGate(
        isMainHostTop = isMainHostTop,
        navSettledNow = navSettledNow,
        effectiveNavSettled = effectiveNavSettled,
        effectiveCardIdle = effectiveCardIdle,
        hasReturningDetailOnStack = hasReturningDetailOnStack,
        cardTransitionGestureActive = cardTransitionGestureActive,
        navigationSettleTimedOutState = navigationSettleTimedOutState,
    )
}

@Composable
private fun rememberAppNavigationBottomBarSuggestionConfig(
    currentBottomNavItem: BottomNavItem,
    bottomBarSearchEnabled: Boolean,
    listScopedSearchEnabled: Boolean,
    bottomBarSearchAutocompleteEnabled: Boolean,
    dynamicViewModel: com.android.purebilibili.feature.dynamic.DynamicViewModel,
    dynamicUserSelectionChannel: kotlinx.coroutines.channels.Channel<Long>,
    submitBottomBarSearchKeyword: (String) -> Unit,
    onNavigateToSystemCardWindowOrPush: (BiliPaiNavKey) -> Unit,
    onPushTarget: (BiliPaiNavKey) -> Unit,
): BottomBarSuggestionConfig {
    val bottomBarListScopedSearchActive =
        com.android.purebilibili.feature.list.isListScopedSearchActive(
            bottomBarSearchEnabled = bottomBarSearchEnabled,
            listScopedSearchEnabled = listScopedSearchEnabled,
        )
    val bottomBarSuggestionSource = resolveBottomBarSuggestionSource(
        currentNavItem = currentBottomNavItem,
        bottomBarSearchSuggestionEnabled = bottomBarSearchAutocompleteEnabled,
        listScopedSearchActive = bottomBarListScopedSearchActive,
    )
    val dynamicSuggestionLoader: suspend (String) -> List<SearchSuggestionUiModel> = { keyword ->
        dynamicViewModel.prepareAuthorSearch()
        searchDynamicAuthors(dynamicViewModel.followedUsers.value, keyword)
            .take(BOTTOM_BAR_SUGGEST_LIMIT)
            .map { it.toSearchSuggestionUiModel() }
    }
    val stableDynamicSuggestionLoader = remember(dynamicViewModel) { dynamicSuggestionLoader }
    val latestBottomBarKeywordSubmit = rememberUpdatedState(submitBottomBarSearchKeyword)
    val latestNavigateToSystemCard by rememberUpdatedState(onNavigateToSystemCardWindowOrPush)
    val latestPushTarget by rememberUpdatedState(onPushTarget)
    return remember(
        bottomBarSuggestionSource,
        stableDynamicSuggestionLoader,
        dynamicUserSelectionChannel,
        latestBottomBarKeywordSubmit,
    ) {
        BottomBarSuggestionConfig(
            source = bottomBarSuggestionSource,
            loader = if (bottomBarSuggestionSource == BottomBarSuggestionSource.FOLLOWED_UP) {
                stableDynamicSuggestionLoader
            } else {
                ::loadGlobalBottomBarSuggestions
            },
            onSuggestionClick = { suggestion ->
                when (suggestion.kind) {
                    SearchSuggestionKind.FOLLOWED_UP -> {
                        suggestion.uid?.let { uid -> dynamicUserSelectionChannel.trySend(uid) }
                    }
                    SearchSuggestionKind.UP_DIRECT -> {
                        val roomId = suggestion.roomId
                        val uid = suggestion.uid
                        when {
                            suggestion.isLive && roomId != null && roomId > 0L ->
                                latestNavigateToSystemCard(
                                    BiliPaiNavKey.Live(
                                        roomId = roomId.toString(),
                                        title = suggestion.keyword,
                                        uname = suggestion.keyword,
                                    )
                                )
                            uid != null && uid > 0L ->
                                latestPushTarget(BiliPaiNavKey.Space(uid))
                            else -> latestBottomBarKeywordSubmit.value(suggestion.keyword)
                        }
                    }
                    SearchSuggestionKind.PGC_DIRECT -> {
                        val seasonId = suggestion.seasonId
                        if (seasonId != null && seasonId > 0L) {
                            latestNavigateToSystemCard(BiliPaiNavKey.BangumiDetail(seasonId = seasonId))
                        } else {
                            latestBottomBarKeywordSubmit.value(suggestion.keyword)
                        }
                    }
                    SearchSuggestionKind.KEYWORD ->
                        latestBottomBarKeywordSubmit.value(suggestion.keyword)
                }
            },
        )
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.AppNavigationGlobalOverlayHosts(
    shouldInterceptTabBack: Boolean,
    performSystemBackAction: () -> Unit,
    hasVisibleAudioNowPlayingBar: Boolean,
    bottomBarContentPadding: androidx.compose.ui.unit.Dp,
    appBulletinController: com.android.purebilibili.core.ui.components.AppBulletinController,
    bottomBarBackdrop: top.yukonga.miuix.kmp.blur.Backdrop?,
    bulletinBlurAllowed: Boolean,
    floatingBackdropDemand: com.android.purebilibili.core.ui.blur.FloatingChromeBackdropDemand,
    companionSessionVisible: Boolean,
    companionImmersivePlayback: Boolean,
    imagePreviewPageMotion: ImagePreviewPageMotion,
    appWindowAdaptiveInfo: com.android.purebilibili.core.util.AppWindowAdaptiveInfo,
    canShowProcessMemoryOverlay: Boolean,
    onOpenProcessMemoryDetails: () -> Unit,
) {
    MainHostTabBackHandler(
        enabled = shouldInterceptTabBack,
        onReturnToRootTab = performSystemBackAction,
    )

    val bulletinBottomInset = if (hasVisibleAudioNowPlayingBar) {
        bottomBarContentPadding + com.android.purebilibili.core.ui.NowPlayingBarOverlayAvoidancePadding
    } else {
        bottomBarContentPadding
    }
    com.android.purebilibili.core.ui.components.AppFloatingBulletinHost(
        controller = appBulletinController,
        bottomInset = bulletinBottomInset,
        backdrop = bottomBarBackdrop,
        allowRealtimeBlur = bulletinBlurAllowed,
        onAcquireBackdrop = { floatingBackdropDemand.acquire(it) },
        onReleaseBackdrop = { floatingBackdropDemand.release(it) },
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .zIndex(90f),
    )

    // 主宿主只有一个返回栈条目时，返回键优先关闭右侧面板。
    androidx.activity.compose.BackHandler(enabled = companionSessionVisible && !companionImmersivePlayback) {
        performSystemBackAction()
    }

    ImagePreviewOverlayHost(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(100f),
        pageMotion = imagePreviewPageMotion,
    )

    HingeOcclusionInputShield(
        adaptiveInfo = appWindowAdaptiveInfo,
        modifier = Modifier
            .fillMaxSize()
            .zIndex(101f),
    )

    com.android.purebilibili.core.performance.ProcessMemoryOverlayHost(
        canShow = canShowProcessMemoryOverlay,
        onOpenDetails = onOpenProcessMemoryDetails,
        modifier = Modifier.fillMaxSize().zIndex(102f),
    )

    // 性能采集开启期间的全局录制提示，任意页面可见并可就地停止。
    com.android.purebilibili.core.performance.PerformanceCaptureOverlayHost(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(102f),
    )
}

@Composable
private fun NavigationRouteOrientationEffect(
    currentNavigation3Key: BiliPaiNavKey?,
    context: Context,
    onSurfaceViewPlaybackRouteChanged: (Boolean) -> Unit,
) {
    var previousOrientationDestination by remember { mutableStateOf(currentNavigation3Key) }
    var retainedLandscapeTrigger by remember { mutableIntStateOf(0) }
    val appOrientationPolicy = com.android.purebilibili.core.util.LocalAppOrientationPolicy.current
    val latestOnSurfaceViewPlaybackRouteChanged by rememberUpdatedState(onSurfaceViewPlaybackRouteChanged)
    val orientationActivity = remember(context) { context.findActivity() }
    val destinationOwnsOrientation = currentNavigation3Key is BiliPaiNavKey.VideoDetail ||
        currentNavigation3Key is BiliPaiNavKey.BangumiPlayer ||
        currentNavigation3Key is BiliPaiNavKey.Live ||
        currentNavigation3Key is BiliPaiNavKey.OfflineVideoPlayer ||
        currentNavigation3Key is BiliPaiNavKey.ExternalMedia ||
        currentNavigation3Key is BiliPaiNavKey.AudioMode
    LaunchedEffect(currentNavigation3Key, appOrientationPolicy) {
        latestOnSurfaceViewPlaybackRouteChanged(
            com.android.purebilibili.core.ui.foldable.isSurfaceViewPlaybackNavKey(currentNavigation3Key)
        )
        val leavingPlayer = previousOrientationDestination is BiliPaiNavKey.VideoDetail ||
            previousOrientationDestination is BiliPaiNavKey.BangumiPlayer ||
            previousOrientationDestination is BiliPaiNavKey.Live ||
            previousOrientationDestination is BiliPaiNavKey.OfflineVideoPlayer ||
            previousOrientationDestination is BiliPaiNavKey.ExternalMedia ||
            previousOrientationDestination is BiliPaiNavKey.AudioMode
        val keepLandscape = (previousOrientationDestination is BiliPaiNavKey.VideoDetail) &&
            orientationActivity?.let {
                com.android.purebilibili.feature.video.VideoActivityLauncher.consumeLandscapeBack(it)
            } == true
        previousOrientationDestination = currentNavigation3Key
        if (!destinationOwnsOrientation && (leavingPlayer || previousOrientationDestination == currentNavigation3Key)) {
            // 普通退出按全局方向策略恢复方向；显式横屏返回将当前方向交给上一页。
            // 按导航所有权交接，避免等退场组件销毁时覆盖新播放器的方向。
            val baseOrientation =
                com.android.purebilibili.core.util.resolveAppBaseRequestedOrientation(appOrientationPolicy)
            orientationActivity?.applyPlayerRequestedOrientation(
                if (keepLandscape) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                else baseOrientation,
            )
            if (keepLandscape) {
                retainedLandscapeTrigger++
            }
        }
    }
    com.android.purebilibili.feature.video.screen.ReleaseRetainedLandscapeOrientationEffect(
        activity = orientationActivity,
        active = !destinationOwnsOrientation,
        appOrientationPolicy = appOrientationPolicy,
        retainedLandscapeTrigger = retainedLandscapeTrigger,
    )
}

internal fun resolveVideoDetailKeyForPlaybackExit(
    videoKey: BiliPaiNavKey.VideoDetail,
    activeIdentities: Map<Long, Pair<String, Long>>,
): BiliPaiNavKey.VideoDetail {
    val (activeBvid, activeCid) = activeIdentities[videoKey.openId] ?: return videoKey
    val normalizedBvid = activeBvid.trim()
    if (normalizedBvid.isBlank()) return videoKey
    return if (normalizedBvid == videoKey.bvid && (activeCid <= 0L || activeCid == videoKey.cid)) {
        videoKey
    } else {
        videoKey.copy(
            bvid = normalizedBvid,
            cid = activeCid.takeIf { it > 0L } ?: videoKey.cid,
        )
    }
}

@Composable
private fun NavigationVideoRouteExitEffect(
    currentNavigation3Key: BiliPaiNavKey?,
    currentRoute: String?,
    navigation3BackStack: List<BiliPaiNavKey>,
    miniPlayerManager: MiniPlayerManager?,
    resolveExpectedBvid: (BiliPaiNavKey.VideoDetail) -> String = { it.bvid },
) {
    var previousRouteForStopPolicy by remember { mutableStateOf<String?>(null) }
    var previousVideoKeyForStopPolicy by remember { mutableStateOf<BiliPaiNavKey.VideoDetail?>(null) }
    val currentVideoKeyForStopPolicy = currentNavigation3Key as? BiliPaiNavKey.VideoDetail

    LaunchedEffect(currentRoute, currentVideoKeyForStopPolicy) {
        if (shouldStopPlaybackEagerlyOnVideoRouteExit(
                previousRouteForStopPolicy,
                currentRoute,
                isVideoEntryRetained = previousVideoKeyForStopPolicy?.let { it in navigation3BackStack } == true,
            )
        ) {
            if (miniPlayerManager?.isMiniMode != true) {
                miniPlayerManager?.markLeavingByNavigation(
                    expectedBvid = previousVideoKeyForStopPolicy?.let(resolveExpectedBvid)
                )
            }
        }
        previousRouteForStopPolicy = currentRoute
        previousVideoKeyForStopPolicy = currentVideoKeyForStopPolicy
    }
}

@Composable
private fun rememberNavigationWallpaperPalette(
    context: Context,
    globalHomeWallpaperUri: String,
    wallpaperTransform: WallpaperTransform,
    wallpaperViewport: State<IntSize>,
    backgroundColor: Color,
    wallpaperIsStatic: Boolean,
    wallpaperEffectsEnabled: Boolean,
    includeBlurredWallpaperViewport: Boolean,
    deferGlobalWallpaperPalette: Boolean,
    foregroundSettling: Boolean,
): WallpaperPalette? {
    var wallpaperPaletteResult by remember { mutableStateOf<WallpaperPaletteResult?>(null) }
    val wallpaperPalette by remember(
        globalHomeWallpaperUri, wallpaperTransform, wallpaperViewport, backgroundColor,
        includeBlurredWallpaperViewport, wallpaperIsStatic, wallpaperEffectsEnabled,
    ) {
        derivedStateOf {
            wallpaperPaletteResult?.takeIf {
                it.request.uri == globalHomeWallpaperUri && it.request.transform == wallpaperTransform &&
                    it.request.viewport == wallpaperViewport.value && it.request.baseColor == backgroundColor &&
                    it.request.includeBlurredViewport == includeBlurredWallpaperViewport &&
                    wallpaperIsStatic && wallpaperEffectsEnabled
            }?.palette
        }
    }
    LaunchedEffect(globalHomeWallpaperUri, wallpaperTransform, backgroundColor, wallpaperIsStatic,
        deferGlobalWallpaperPalette, foregroundSettling, wallpaperEffectsEnabled, includeBlurredWallpaperViewport) {
        if (!wallpaperEffectsEnabled || !wallpaperIsStatic || globalHomeWallpaperUri.isBlank()) {
            wallpaperPaletteResult = null
            return@LaunchedEffect
        }
        if (deferGlobalWallpaperPalette || foregroundSettling) return@LaunchedEffect
        snapshotFlow { wallpaperViewport.value }.collectLatest { viewport ->
            if (viewport.width <= 0 || viewport.height <= 0) return@collectLatest
            // Resize events cancel the previous request; never sample on every drag frame.
            delay(140)
            val request = WallpaperPaletteRequest(
                uri = globalHomeWallpaperUri,
                viewport = viewport,
                transform = wallpaperTransform,
                baseColor = backgroundColor,
                includeBlurredViewport = includeBlurredWallpaperViewport,
            )
            val palette = WallpaperPaletteStore.loadWallpaperPalette(context, request)
            currentCoroutineContext().ensureActive()
            wallpaperPaletteResult = WallpaperPaletteResult(request, palette)
        }
    }
    return wallpaperPalette
}

@Composable
private fun rememberDynamicUnreadDisplay(
    visibleBottomBarItems: List<BottomNavItem>,
    currentNavigation3Key: BiliPaiNavKey?,
    isInPipMode: Boolean,
    hostWindowFocused: Boolean,
    navigationWindowLifecycle: Lifecycle.State,
): State<Int> {
    val dynamicBadgeIdentity by com.android.purebilibili.core.store.TokenManager.accountIdentity
        .collectAsStateWithLifecycle()
    var dynamicUnreadCount by remember(dynamicBadgeIdentity) { mutableIntStateOf(0) }
    val dynamicBadgeContext = androidx.compose.ui.platform.LocalContext.current
    val dynamicBadgeMode by com.android.purebilibili.core.store.MessageCenterPreferences.dynamicBadgeMode(dynamicBadgeContext)
        .collectAsStateWithLifecycle(initialValue = com.android.purebilibili.core.store.UnreadBadgeMode.NUMBER)
    // 未读标记形态只作用于展示层：隐藏整体关闭，红点模式用哨兵值替换计数，数字模式原样透传。
    val dynamicUnreadDisplay = remember(dynamicBadgeIdentity, dynamicBadgeMode) {
        derivedStateOf {
            when (dynamicBadgeMode) {
                com.android.purebilibili.core.store.UnreadBadgeMode.HIDDEN -> 0
                com.android.purebilibili.core.store.UnreadBadgeMode.DOT ->
                    if (dynamicUnreadCount > 0) com.android.purebilibili.feature.home.components.BOTTOM_BAR_DYNAMIC_BADGE_DOT else 0
                com.android.purebilibili.core.store.UnreadBadgeMode.NUMBER -> dynamicUnreadCount
            }
        }
    }
    val dynamicUnreadPollingEnabled = visibleBottomBarItems.contains(BottomNavItem.DYNAMIC) &&
        dynamicBadgeMode != com.android.purebilibili.core.store.UnreadBadgeMode.HIDDEN
    val dynamicUnreadWorkActive = currentNavigation3Key == BiliPaiNavKey.MainHost &&
        !isInPipMode && hostWindowFocused && dynamicBadgeIdentity.mid != null &&
        navigationWindowLifecycle.isAtLeast(Lifecycle.State.RESUMED)
    LaunchedEffect(dynamicBadgeIdentity) {
        com.android.purebilibili.data.repository.DynamicRepository.unreadClearedSignal.collect { clearedIdentity ->
            if (clearedIdentity == dynamicBadgeIdentity) {
                dynamicUnreadCount = 0
            }
        }
    }
    LaunchedEffect(dynamicBadgeIdentity, dynamicUnreadPollingEnabled, dynamicUnreadWorkActive) {
        if (!dynamicUnreadPollingEnabled) {
            dynamicUnreadCount = 0
            return@LaunchedEffect
        }
        if (!dynamicUnreadWorkActive) return@LaunchedEffect
        while (true) {
            com.android.purebilibili.data.repository.DynamicRepository.getDynamicUpdateCount(
                advanceBaseline = false
            )
                .onSuccess { count -> dynamicUnreadCount = count }
            kotlinx.coroutines.delay(60_000L)
        }
    }
    return dynamicUnreadDisplay
}

@Composable
private fun NavigationBottomTabGamepadEffect(
    visibleBottomBarItems: List<BottomNavItem>,
    currentBottomNavItem: BottomNavItem,
    handleNavItemClick: (BottomNavItem) -> Unit,
    currentNavigation3Key: BiliPaiNavKey?,
    hostWindowFocused: Boolean,
) {
    // 🎮 手柄 LB/RB 切换底栏与 Y 键回顶刷新，复用同一套底栏导航语义。
    val latestVisibleBottomItems by rememberUpdatedState(visibleBottomBarItems)
    val latestCurrentBottomItem by rememberUpdatedState(currentBottomNavItem)
    val latestHandleNavItemClick by rememberUpdatedState(handleNavItemClick)
    val latestCurrentNavKey by rememberUpdatedState(currentNavigation3Key)
    val latestHostWindowFocused by rememberUpdatedState(hostWindowFocused)
    LaunchedEffect(Unit) {
        com.android.purebilibili.core.input.gamepad.GamepadControlEngine.navigationActions.collect { action ->
            if (latestCurrentNavKey != BiliPaiNavKey.MainHost || !latestHostWindowFocused) return@collect
            when (action) {
                is com.android.purebilibili.core.input.gamepad.GamepadNavigationAction.SwitchBottomTabDelta -> {
                    val items = latestVisibleBottomItems
                    if (items.size <= 1) return@collect
                    val currentIndex = items.indexOf(latestCurrentBottomItem).coerceAtLeast(0)
                    val nextIndex = Math.floorMod(currentIndex + action.delta, items.size)
                    latestHandleNavItemClick(items[nextIndex])
                }
                com.android.purebilibili.core.input.gamepad.GamepadNavigationAction.ReselectCurrentTab -> {
                    latestHandleNavItemClick(latestCurrentBottomItem)
                }
                else -> Unit
            }
        }
    }
}

@Composable
private fun NavigationReturnSessionCleanupEffect(
    returnReconcileAction: ReturnSessionReconciliationAction,
    hasReturningDetailOnStack: Boolean,
    navigation3BackStack: List<BiliPaiNavKey>,
    returnSessionState: MutableState<BiliPaiReturnSessionState>,
) {
    var navigation3ReturnSession by returnSessionState
    LaunchedEffect(returnReconcileAction, navigation3ReturnSession.isReturningFromDetail) {
        if (returnReconcileAction != ReturnSessionReconciliationAction.WAIT_FOR_SUPPRESSION_WINDOW) {
            return@LaunchedEffect
        }
        kotlinx.coroutines.delay(RETURN_SESSION_RECONCILE_GRACE_MS)
        if (navigation3ReturnSession.isReturningFromDetail &&
            !hasReturningDetailDestination(navigation3BackStack)
        ) {
            com.android.purebilibili.core.util.Logger.w(
                "AppNavigation",
                "Reconciling stale returning session after stack & transition settled",
            )
            navigation3ReturnSession = navigation3ReturnSession.clearReturning()
        }
    }
    LaunchedEffect(navigation3ReturnSession.isReturningFromDetail, hasReturningDetailOnStack) {
        if (!navigation3ReturnSession.isReturningFromDetail || hasReturningDetailOnStack) {
            return@LaunchedEffect
        }
        kotlinx.coroutines.delay(RETURN_SESSION_STALE_TIMEOUT_MS)
        if (navigation3ReturnSession.isReturningFromDetail &&
            !hasReturningDetailDestination(navigation3BackStack)
        ) {
            com.android.purebilibili.core.util.Logger.w(
                "AppNavigation",
                "Returning session timed out (${RETURN_SESSION_STALE_TIMEOUT_MS}ms); forcing clearReturning",
            )
            navigation3ReturnSession = navigation3ReturnSession.clearReturning()
        }
    }
}

@androidx.compose.runtime.Stable
private class AppNavigationWallpaperState(
    val homeWallpaperSelection: HomeWallpaperSelection,
    val configuredHomeWallpaperUri: String,
    val wallpaperPlaybackCoordinator: WallpaperPlaybackCoordinator,
    val splashWallpaperUri: String,
    val globalHomeWallpaperUri: String,
    val backgroundColor: Color,
    val wallpaperIsStatic: Boolean,
    val wallpaperTransform: WallpaperTransform,
    val wallpaperEffectsEnabled: Boolean,
    val wallpaperViewport: MutableState<IntSize>,
    val deferGlobalWallpaperPalette: Boolean,
    val foregroundSettling: Boolean,
    val wallpaperPalette: WallpaperPalette?,
    val isLightBackground: Boolean,
    val isDataSaverActiveForGlobalWallpaper: Boolean,
)

@Composable
private fun rememberAppNavigationWallpaperState(
    context: Context,
    isTablet: Boolean,
    effectiveHomeSettings: com.android.purebilibili.core.store.HomeSettings,
    videoCardTransitionClock: com.android.purebilibili.core.ui.transition.VideoCardTransitionClock,
): AppNavigationWallpaperState {
    val homeWallpaperSelection by remember(context) { SettingsManager.getHomeWallpaperSelection(context) }
        .collectAsStateWithLifecycle(initialValue = HomeWallpaperSelection())
    val backgroundColor = MaterialTheme.colorScheme.background
    val isLightBackground = remember(backgroundColor) { backgroundColor.luminance() > 0.5f }
    val effectiveHomeWallpaperSelection = remember(homeWallpaperSelection, isLightBackground) {
        homeWallpaperSelection.resolveForTheme(isDarkTheme = !isLightBackground)
    }
    val configuredHomeWallpaperUri = effectiveHomeWallpaperSelection.uri
    val wallpaperPlaybackCoordinator = remember { WallpaperPlaybackCoordinator() }
    val splashWallpaperUri by remember(context) { SettingsManager.getSplashWallpaperUri(context) }
        .collectAsStateWithLifecycle(initialValue = "")
    val globalHomeWallpaperUri = remember(configuredHomeWallpaperUri, splashWallpaperUri) {
        resolveHomeWallpaperUri(
            homeWallpaperUri = configuredHomeWallpaperUri,
            splashWallpaperUri = splashWallpaperUri,
        )
    }
    val wallpaperIsStatic = com.android.purebilibili.core.ui.wallpaper.rememberIsStaticWallpaper(globalHomeWallpaperUri)
    val wallpaperTransform = if (isTablet) effectiveHomeWallpaperSelection.tabletTransform
        else effectiveHomeWallpaperSelection.mobileTransform
    val wallpaperEffectsEnabled = effectiveHomeSettings.homeWallpaperEffectMode !=
        com.android.purebilibili.core.store.HomeWallpaperEffectMode.OFF
    val includeBlurredWallpaperViewport =
        effectiveHomeSettings.homeCardDynamicTintEnabled || effectiveHomeSettings.homeCardFixedBlurEnabled ||
            effectiveHomeSettings.homeCardFrostedGlassEnabled
    val wallpaperViewport = remember { mutableStateOf(IntSize.Zero) }
    val deferGlobalWallpaperPalette by remember(videoCardTransitionClock) {
        derivedStateOf {
            videoCardTransitionClock.phase !=
                com.android.purebilibili.core.ui.transition.VideoCardTransitionBackgroundPhase.IDLE
        }
    }
    val foregroundSettling by com.android.purebilibili.core.lifecycle.ForegroundSettleBudget
        .isSettling
        .collectAsStateWithLifecycle()
    val wallpaperPalette = rememberNavigationWallpaperPalette(
        context = context,
        globalHomeWallpaperUri = globalHomeWallpaperUri,
        wallpaperTransform = wallpaperTransform,
        wallpaperViewport = wallpaperViewport,
        backgroundColor = backgroundColor,
        wallpaperIsStatic = wallpaperIsStatic,
        wallpaperEffectsEnabled = wallpaperEffectsEnabled,
        includeBlurredWallpaperViewport = includeBlurredWallpaperViewport,
        deferGlobalWallpaperPalette = deferGlobalWallpaperPalette,
        foregroundSettling = foregroundSettling,
    )
    val globalWallpaperDataSaverMode by remember(context) {
        SettingsManager.getDataSaverMode(context)
    }.collectAsStateWithLifecycle(initialValue = SettingsManager.DataSaverMode.OFF)
    val isDataSaverActiveForGlobalWallpaper = remember(context, globalWallpaperDataSaverMode) {
        when (globalWallpaperDataSaverMode) {
            SettingsManager.DataSaverMode.OFF -> false
            SettingsManager.DataSaverMode.ALWAYS -> true
            SettingsManager.DataSaverMode.MOBILE_ONLY ->
                com.android.purebilibili.core.util.NetworkUtils.isMobileData(context)
        }
    }
    return AppNavigationWallpaperState(
        homeWallpaperSelection = effectiveHomeWallpaperSelection,
        configuredHomeWallpaperUri = configuredHomeWallpaperUri,
        wallpaperPlaybackCoordinator = wallpaperPlaybackCoordinator,
        splashWallpaperUri = splashWallpaperUri,
        globalHomeWallpaperUri = globalHomeWallpaperUri,
        backgroundColor = backgroundColor,
        wallpaperIsStatic = wallpaperIsStatic,
        wallpaperTransform = wallpaperTransform,
        wallpaperEffectsEnabled = wallpaperEffectsEnabled,
        wallpaperViewport = wallpaperViewport,
        deferGlobalWallpaperPalette = deferGlobalWallpaperPalette,
        foregroundSettling = foregroundSettling,
        wallpaperPalette = wallpaperPalette,
        isLightBackground = isLightBackground,
        isDataSaverActiveForGlobalWallpaper = isDataSaverActiveForGlobalWallpaper,
    )
}

@androidx.compose.runtime.Stable
private class AppNavigationScrollChannels(
    val homeScrollChannel: kotlinx.coroutines.channels.Channel<com.android.purebilibili.feature.home.HomeScrollRequest>,
    val dynamicScrollChannel: kotlinx.coroutines.channels.Channel<DynamicScrollRequest>,
    val historyScrollChannel: kotlinx.coroutines.channels.Channel<Unit>,
    val profileScrollChannel: kotlinx.coroutines.channels.Channel<Unit>,
    val favoriteScrollChannel: kotlinx.coroutines.channels.Channel<Unit>,
    val favoriteSubscribedScrollChannel: kotlinx.coroutines.channels.Channel<Unit>,
    val subscriptionsScrollChannel: kotlinx.coroutines.channels.Channel<Unit>,
    val liveScrollChannel: kotlinx.coroutines.channels.Channel<Unit>,
    val watchLaterScrollChannel: kotlinx.coroutines.channels.Channel<Unit>,
    val searchReselectChannel: kotlinx.coroutines.channels.Channel<Unit>,
    val historyListScopedSearchChannel: kotlinx.coroutines.channels.Channel<String>,
    val favoriteListScopedSearchChannel: kotlinx.coroutines.channels.Channel<String>,
    val watchLaterListScopedSearchChannel: kotlinx.coroutines.channels.Channel<String>,
    val dynamicListScopedSearchChannel: kotlinx.coroutines.channels.Channel<String>,
    val dynamicUserSelectionChannel: kotlinx.coroutines.channels.Channel<Long>,
)

@Composable
private fun rememberAppNavigationScrollChannels(): AppNavigationScrollChannels = remember {
    AppNavigationScrollChannels(
        homeScrollChannel = kotlinx.coroutines.channels.Channel(kotlinx.coroutines.channels.Channel.CONFLATED),
        dynamicScrollChannel = kotlinx.coroutines.channels.Channel(kotlinx.coroutines.channels.Channel.CONFLATED),
        historyScrollChannel = kotlinx.coroutines.channels.Channel(kotlinx.coroutines.channels.Channel.CONFLATED),
        profileScrollChannel = kotlinx.coroutines.channels.Channel(kotlinx.coroutines.channels.Channel.CONFLATED),
        favoriteScrollChannel = kotlinx.coroutines.channels.Channel(kotlinx.coroutines.channels.Channel.CONFLATED),
        favoriteSubscribedScrollChannel = kotlinx.coroutines.channels.Channel(kotlinx.coroutines.channels.Channel.CONFLATED),
        subscriptionsScrollChannel = kotlinx.coroutines.channels.Channel(kotlinx.coroutines.channels.Channel.CONFLATED),
        liveScrollChannel = kotlinx.coroutines.channels.Channel(kotlinx.coroutines.channels.Channel.CONFLATED),
        watchLaterScrollChannel = kotlinx.coroutines.channels.Channel(kotlinx.coroutines.channels.Channel.CONFLATED),
        searchReselectChannel = kotlinx.coroutines.channels.Channel(kotlinx.coroutines.channels.Channel.CONFLATED),
        historyListScopedSearchChannel = kotlinx.coroutines.channels.Channel(kotlinx.coroutines.channels.Channel.CONFLATED),
        favoriteListScopedSearchChannel = kotlinx.coroutines.channels.Channel(kotlinx.coroutines.channels.Channel.CONFLATED),
        watchLaterListScopedSearchChannel = kotlinx.coroutines.channels.Channel(kotlinx.coroutines.channels.Channel.CONFLATED),
        dynamicListScopedSearchChannel = kotlinx.coroutines.channels.Channel(kotlinx.coroutines.channels.Channel.CONFLATED),
        dynamicUserSelectionChannel = kotlinx.coroutines.channels.Channel(kotlinx.coroutines.channels.Channel.CONFLATED),
    )
}

@androidx.compose.runtime.Stable
private class AppNavigationAudioAndDockState(
    val audioNowPlayingBarEnabled: Boolean,
    val audioNowPlayingBarOpensAudioMode: Boolean,
    val audioNowPlayingBarDeleteButton: State<Boolean>,
    val audioNowPlayingActive: Boolean,
    val audioNowPlayingItem: com.android.purebilibili.feature.video.player.PlaylistItem?,
    val audioNowPlayingCover: com.android.purebilibili.feature.audio.screen.AudioNowPlayingCover?,
    val nowPlayingVideoHandoff: com.android.purebilibili.feature.video.ui.overlay.VideoMiniPlayerHandoff?,
    val nowPlayingLanding: com.android.purebilibili.feature.video.ui.overlay.NowPlayingBarLanding?,
    val linkedDockPhaseState: MutableState<LinkedDockPhase>,
    val hasActiveAudioPlayback: Boolean,
    val scrollOffsetState: androidx.compose.runtime.MutableFloatState,
    val activeSharedNowPlayingOrigin: com.android.purebilibili.feature.settings.SettingsSharedContainerOrigin?,
    val sharedNowPlayingTransitionVisible: Boolean,
    val finalBottomBarVisible: Boolean,
    val collapseLinkedPlaybackDock: Boolean,
    val bottomBarVisibilityState: MutableTransitionState<Boolean>,
    val bottomBarCanMount: Boolean,
    val centerAudioBelowSideDock: Boolean,
    val dockHostsAudioBar: Boolean,
    val bottomBarReservesSpace: Boolean,
    val bottomBarContentPadding: androidx.compose.ui.unit.Dp,
)

@Composable
private fun rememberAppNavigationAudioAndDockState(
    context: Context,
    miniPlayerMotion: com.android.purebilibili.feature.video.ui.overlay.VideoMiniPlayerMotion?,
    currentNavigation3Key: BiliPaiNavKey?,
    companionVideoDetailKey: BiliPaiNavKey.VideoDetail?,
    bottomBarHomeSettings: com.android.purebilibili.core.store.HomeSettings,
    sharedContainerFallbackEnabled: Boolean,
    navigationSharedSources: SettingsSharedContainerSources,
    navigation3BackStack: List<BiliPaiNavKey>,
    videoCardChromeExposure: VideoCardTransitionExposure,
    feedPaneVisible: Boolean,
    showBottomBar: Boolean,
    driveBottomBarByProgress: Boolean,
    videoCardSourceChromeVisible: Boolean,
    sourceIsBottomBarDestination: Boolean,
    bottomBarVisibilityMode: SettingsManager.BottomBarVisibilityMode,
    isBottomBarVisible: Boolean,
    onShowBottomBar: () -> Unit,
    currentBottomNavItem: BottomNavItem,
    bottomBarMountGate: Boolean,
    verticalDockSpace: VerticalPhoneDockSpace?,
    useSideNavigation: Boolean,
    usesFloatingDock: Boolean,
    hasBottomBarUiSkinDecoration: Boolean,
    phoneDockPlacement: PhoneDockPlacement,
    onBrandFeedbackBottomInsetChanged: (androidx.compose.ui.unit.Dp) -> Unit,
): AppNavigationAudioAndDockState {
    val audioNowPlayingBarEnabled by remember(context) { SettingsManager.getAudioNowPlayingBarEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    val audioNowPlayingBarOpensAudioModePreference by remember(context) {
        SettingsManager.getAudioNowPlayingBarOpensAudioMode(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    val audioNowPlayingPreferAudioMode by AudioNowPlayingSession.preferAudioModeReturn
        .collectAsStateWithLifecycle()
    val audioNowPlayingBarOpensAudioMode =
        audioNowPlayingBarOpensAudioModePreference || audioNowPlayingPreferAudioMode
    val audioNowPlayingBarDeleteButton = remember(context) { SettingsManager.getAudioNowPlayingBarDeleteButton(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    val audioNowPlayingActive by AudioNowPlayingSession.active.collectAsStateWithLifecycle()
    val audioNowPlayingItem = PlaylistManager.currentItem.collectAsStateWithLifecycle(
        initialValue = PlaylistManager.currentItemSnapshot(),
    ).value
    val audioNowPlayingCover = audioNowPlayingItem?.let { rememberAudioNowPlayingCover(it.bvid, it.cover) }
    val nowPlayingVideoHandoff = remember(miniPlayerMotion) {
        derivedStateOf { miniPlayerMotion?.handoff?.takeIf { it.nowPlayingLanding?.committed == true } }
    }.value
    val nowPlayingLanding = nowPlayingVideoHandoff?.nowPlayingLanding
    val latestOnShowBottomBar by rememberUpdatedState(onShowBottomBar)
    LaunchedEffect(
        nowPlayingLanding, currentNavigation3Key, companionVideoDetailKey, audioNowPlayingActive,
        audioNowPlayingItem?.bvid, audioNowPlayingItem?.cid,
    ) {
        if (nowPlayingLanding == null || nowPlayingVideoHandoff == null) return@LaunchedEffect
        val currentAudioItem = PlaylistManager.playlist.value.getOrNull(PlaylistManager.currentIndex.value)
        if (!nowPlayingLanding.isDestinationCurrent() || !AudioNowPlayingSession.active.value ||
            currentAudioItem?.bvid != nowPlayingLanding.bvid || currentAudioItem?.cid != nowPlayingLanding.cid
        ) {
            miniPlayerMotion?.finish(nowPlayingVideoHandoff)
        } else {
            latestOnShowBottomBar()
        }
    }
    val linkedDockPhaseState = rememberSaveable { mutableStateOf(LinkedDockPhase.Expanded) }
    val hasActiveAudioPlayback = audioNowPlayingActive &&
        audioNowPlayingItem != null && audioNowPlayingBarEnabled
    val linkedSearchMergeEnabled = bottomBarHomeSettings.isBottomBarSearchEnabled &&
        bottomBarHomeSettings.linkedDockMergeOnScrollEnabled
    LaunchedEffect(hasActiveAudioPlayback, linkedSearchMergeEnabled) {
        val reconciled = resolveLinkedDockPhaseOnAudioChange(
            linkedDockPhaseState.value, hasActiveAudioPlayback, linkedSearchMergeEnabled,
        )
        if (reconciled != linkedDockPhaseState.value) {
            linkedDockPhaseState.value = reconciled
        }
    }
    val scrollOffsetState = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val activeSharedNowPlayingOrigin = if (sharedContainerFallbackEnabled && audioNowPlayingItem != null) {
        val barIdentity = com.android.purebilibili.navigation3.NowPlayingSharedIdentity(
            audioNowPlayingItem.bvid, audioNowPlayingItem.cid,
        )
        navigationSharedSources.sources.entries.firstOrNull { (target, origin) ->
            origin.sourceIdentity == barIdentity &&
                (target is BiliPaiNavKey.VideoDetail || target is BiliPaiNavKey.AudioMode) &&
                (target in navigation3BackStack || origin.sharedBounds != null)
        }?.value
    } else null
    val sharedNowPlayingTransitionVisible by remember(activeSharedNowPlayingOrigin, videoCardChromeExposure) {
        derivedStateOf {
            activeSharedNowPlayingOrigin != null && (
                videoCardChromeExposure in setOf(
                    VideoCardTransitionExposure.Opening,
                    VideoCardTransitionExposure.BackPreview,
                    VideoCardTransitionExposure.Returning,
                    VideoCardTransitionExposure.Restoring,
                ) ||
                    activeSharedNowPlayingOrigin.sharedBounds?.navigationScope?.value?.let {
                        it.isRunning || it.isRemoving || it.isGestureActive
                    } == true
                )
        }
    }
    val sharedNowPlayingOwnerOnBottomBar = activeSharedNowPlayingOrigin?.owner == BiliPaiNavKey.MainHost
    // 侧栏模式没有底栏：听视频/卡片转场不得临时挂载或揭示底栏。
    val dockTransitionRevealAllowed = !useSideNavigation
    val finalBottomBarVisible = feedPaneVisible &&
        (
            (showBottomBar && (driveBottomBarByProgress || videoCardSourceChromeVisible)) ||
                (dockTransitionRevealAllowed && sharedNowPlayingTransitionVisible &&
                    (sourceIsBottomBarDestination || sharedNowPlayingOwnerOnBottomBar))
            ) &&
        resolveBottomBarVisibleForMode(
            mode = bottomBarVisibilityMode,
            scrollVisible = isBottomBarVisible,
        )
    val collapseLinkedPlaybackDock by remember(
        isBottomBarVisible,
        currentBottomNavItem,
        scrollOffsetState,
        bottomBarVisibilityMode,
    ) {
        derivedStateOf {
            bottomBarVisibilityMode != SettingsManager.BottomBarVisibilityMode.SCROLL_HIDE &&
                (!isBottomBarVisible ||
                    (currentBottomNavItem in setOf(BottomNavItem.DYNAMIC, BottomNavItem.LIVE) && scrollOffsetState.floatValue > 50f))
        }
    }
    val bottomBarVisibilityState = remember { MutableTransitionState(finalBottomBarVisible) }
    bottomBarVisibilityState.targetState = finalBottomBarVisible
    val bottomBarCanMount =
        feedPaneVisible &&
            bottomBarVisibilityMode != SettingsManager.BottomBarVisibilityMode.ALWAYS_HIDDEN &&
            (
                bottomBarMountGate ||
                    (dockTransitionRevealAllowed && (driveBottomBarByProgress || sharedNowPlayingTransitionVisible)) ||
                    bottomBarVisibilityState.currentState ||
                    bottomBarVisibilityState.targetState
            )
    val centerAudioBelowSideDock = bottomBarCanMount && verticalDockSpace != null
    val dockHostsAudioBar = bottomBarCanMount && !centerAudioBelowSideDock
    val bottomBarReservesSpace = bottomBarCanMount &&
        !driveBottomBarByProgress &&
        (bottomBarVisibilityState.currentState || bottomBarVisibilityState.targetState)
    val bottomBarContentPadding = rememberAppBottomBarContentPadding(
        navigationBarsBottom = WindowInsets.navigationBars
            .asPaddingValues()
            .calculateBottomPadding(),
        reserveBottomBar = bottomBarReservesSpace && !useSideNavigation,
        isBottomBarFloating = usesFloatingDock,
        hasUiSkinDecoration = hasBottomBarUiSkinDecoration,
        isVerticalDock = phoneDockPlacement != PhoneDockPlacement.Horizontal,
    )
    val latestBrandFeedbackInsetCallback by androidx.compose.runtime.rememberUpdatedState(onBrandFeedbackBottomInsetChanged)
    LaunchedEffect(bottomBarContentPadding) {
        latestBrandFeedbackInsetCallback(bottomBarContentPadding)
    }
    return AppNavigationAudioAndDockState(
        audioNowPlayingBarEnabled = audioNowPlayingBarEnabled,
        audioNowPlayingBarOpensAudioMode = audioNowPlayingBarOpensAudioMode,
        audioNowPlayingBarDeleteButton = audioNowPlayingBarDeleteButton,
        audioNowPlayingActive = audioNowPlayingActive,
        audioNowPlayingItem = audioNowPlayingItem,
        audioNowPlayingCover = audioNowPlayingCover,
        nowPlayingVideoHandoff = nowPlayingVideoHandoff,
        nowPlayingLanding = nowPlayingLanding,
        linkedDockPhaseState = linkedDockPhaseState,
        hasActiveAudioPlayback = hasActiveAudioPlayback,
        scrollOffsetState = scrollOffsetState,
        activeSharedNowPlayingOrigin = activeSharedNowPlayingOrigin,
        sharedNowPlayingTransitionVisible = sharedNowPlayingTransitionVisible,
        finalBottomBarVisible = finalBottomBarVisible,
        collapseLinkedPlaybackDock = collapseLinkedPlaybackDock,
        bottomBarVisibilityState = bottomBarVisibilityState,
        bottomBarCanMount = bottomBarCanMount,
        centerAudioBelowSideDock = centerAudioBelowSideDock,
        dockHostsAudioBar = dockHostsAudioBar,
        bottomBarReservesSpace = bottomBarReservesSpace,
        bottomBarContentPadding = bottomBarContentPadding,
    )
}

@androidx.compose.runtime.Stable
private class AppNavigationCompanionPaneState(
    val companionVideoDetailKeyState: MutableState<BiliPaiNavKey.VideoDetail?>,
    val companionPlaybackIdentityState: MutableState<Pair<String, Long>?>,
    val companionSourceKeyState: MutableState<BiliPaiNavKey?>,
    val companionImmersivePlaybackState: MutableState<Boolean>,
    val videoCompanionEnabledState: State<Boolean>,
    val companionContentWidth: androidx.compose.ui.unit.Dp,
    val companionPaneState: CompanionPaneState,
    val companionSessionVisible: Boolean,
    val returnHomeFromVideoChain: Boolean,
    val companionCanSplit: Boolean,
    val companionVisibleMode: CompanionPaneMode,
    val companionVideoDetailVisible: Boolean,
    val companionVideoFillsWindow: Boolean,
    val feedPaneVisible: Boolean,
    val companionPaneWidth: androidx.compose.ui.unit.Dp,
    val useCompanionFeedWidth: Boolean,
    val companionFeedWidth: androidx.compose.ui.unit.Dp?,
    val sourcePaneWindowSizeClass: com.android.purebilibili.core.util.WindowSizeClass,
    val sourcePaneAdaptiveInfo: com.android.purebilibili.core.util.AppWindowAdaptiveInfo,
)

@Composable
private fun rememberAppNavigationCompanionPaneState(
    context: Context,
    windowDensity: androidx.compose.ui.unit.Density,
    navigationContentWidthPx: Int,
    windowSizeClass: com.android.purebilibili.core.util.WindowSizeClass,
    appWindowAdaptiveInfo: com.android.purebilibili.core.util.AppWindowAdaptiveInfo,
    currentNavigation3Key: BiliPaiNavKey?,
    homeViewModel: HomeViewModel,
    navigation3BackStack: List<BiliPaiNavKey>,
    mainBottomPagerState: MainBottomPagerState,
    visibleBottomBarItems: List<BottomNavItem>,
    officialVideoChildActive: Boolean,
): AppNavigationCompanionPaneState {
    val companionVideoDetailKeyState = remember { mutableStateOf<BiliPaiNavKey.VideoDetail?>(null) }
    val companionPlaybackIdentityState = remember { mutableStateOf<Pair<String, Long>?>(null) }
    val companionSourceKeyState = remember { mutableStateOf<BiliPaiNavKey?>(null) }
    val companionImmersivePlaybackState = remember { mutableStateOf(false) }
    val companionVideoDetailKey = companionVideoDetailKeyState.value
    val companionSourceKey = companionSourceKeyState.value
    val companionImmersivePlayback = companionImmersivePlaybackState.value
    val videoCompanionEnabledState = remember(context) {
        SettingsManager.getVideoCompanionEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    val savedCompanionSplitFraction by remember(context) {
        SettingsManager.getVideoCompanionSplitFraction(context)
    }.collectAsStateWithLifecycle(initialValue = null)
    val companionContentWidth = with(windowDensity) {
        navigationContentWidthPx.takeIf { it > 0 }?.toDp() ?: windowSizeClass.widthDp
    }
    val companionPaneState = rememberSaveable(saver = CompanionPaneState.Saver) {
        CompanionPaneState(1f - resolveCompanionPaneWidthFraction(companionContentWidth.value.toInt()))
    }
    LaunchedEffect(savedCompanionSplitFraction, companionContentWidth) {
        savedCompanionSplitFraction?.let { persisted ->
            companionPaneState.applyPersistedSplitFraction(persisted, companionContentWidth.value)
        }
    }
    LaunchedEffect(companionPaneState.splitCommitRevision) {
        if (companionPaneState.splitCommitRevision > 0) {
            SettingsManager.setVideoCompanionSplitFraction(context, companionPaneState.splitFraction)
        }
    }
    val companionSessionVisible = companionVideoDetailKey != null &&
        currentNavigation3Key == companionSourceKey
    val returnHomeFromVideoChain by remember(context) {
        NavigationSettingsStore.getReturnHomeFromVideoChain(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    val companionCanSplit = companionVideoDetailKey?.let { key ->
        resolveVideoDetailPresentation(
            VideoDetailPresentationInput(
                isExpandedWindow = windowSizeClass.isExpandedScreen &&
                    windowSizeClass.heightSizeClass != WindowHeightSizeClass.Compact,
                foldPosture = appWindowAdaptiveInfo.posture,
                isVerticalVideo = key.initialVertical,
                requestsLandscapeFullscreen = key.fullscreen,
                shouldAvoidHinge = appWindowAdaptiveInfo.shouldAvoidHinge,
            )
        ) == VideoDetailPresentationMode.COMPANION_PANE
    } == true
    val companionVisibleMode = companionPaneState.visibleMode(companionCanSplit, companionImmersivePlayback)
    val companionVideoDetailVisible = companionSessionVisible &&
        companionVisibleMode != CompanionPaneMode.Feed
    val companionVideoFillsWindow = companionSessionVisible && companionVisibleMode == CompanionPaneMode.Video
    val feedPaneVisible = !companionVideoFillsWindow
    val homeRefreshPaneVisible by rememberUpdatedState(feedPaneVisible)
    DisposableEffect(homeViewModel, navigation3BackStack, mainBottomPagerState, visibleBottomBarItems) {
        homeViewModel.isHomeForegroundRefreshRoute = {
            shouldAllowHomeForegroundRefreshForRoute(
                topKey = navigation3BackStack.lastOrNull(),
                selectedItem = resolveBottomPagerItemForPage(
                    page = mainBottomPagerState.selectedPage,
                    visibleItems = visibleBottomBarItems,
                ),
                feedPaneVisible = homeRefreshPaneVisible,
                officialVideoChildActive = officialVideoChildActive,
            )
        }
        onDispose { homeViewModel.isHomeForegroundRefreshRoute = null }
    }
    val companionPaneWidth = if (companionVideoDetailKey != null) {
        if (companionVideoFillsWindow) companionContentWidth else
            companionContentWidth * companionPaneState.metadataVideoFraction(companionContentWidth.value)
    } else 0.dp
    val useCompanionFeedWidth = companionSessionVisible && companionCanSplit
    val companionFeedWidth = if (useCompanionFeedWidth) {
        companionContentWidth * companionPaneState.metadataFeedFraction(companionContentWidth.value)
    } else null
    val sourcePaneWindowSizeClass = companionFeedWidth?.let { width ->
        windowSizeClass.copy(
            widthDp = width,
            widthSizeClass = com.android.purebilibili.core.util.resolveWindowWidthSizeClass(width),
        )
    } ?: windowSizeClass
    val sourcePaneAdaptiveInfo = appWindowAdaptiveInfo.copy(windowSizeClass = sourcePaneWindowSizeClass)
    return AppNavigationCompanionPaneState(
        companionVideoDetailKeyState = companionVideoDetailKeyState,
        companionPlaybackIdentityState = companionPlaybackIdentityState,
        companionSourceKeyState = companionSourceKeyState,
        companionImmersivePlaybackState = companionImmersivePlaybackState,
        videoCompanionEnabledState = videoCompanionEnabledState,
        companionContentWidth = companionContentWidth,
        companionPaneState = companionPaneState,
        companionSessionVisible = companionSessionVisible,
        returnHomeFromVideoChain = returnHomeFromVideoChain,
        companionCanSplit = companionCanSplit,
        companionVisibleMode = companionVisibleMode,
        companionVideoDetailVisible = companionVideoDetailVisible,
        companionVideoFillsWindow = companionVideoFillsWindow,
        feedPaneVisible = feedPaneVisible,
        companionPaneWidth = companionPaneWidth,
        useCompanionFeedWidth = useCompanionFeedWidth,
        companionFeedWidth = companionFeedWidth,
        sourcePaneWindowSizeClass = sourcePaneWindowSizeClass,
        sourcePaneAdaptiveInfo = sourcePaneAdaptiveInfo,
    )
}

@androidx.compose.runtime.Stable
private class AppNavigationBottomBarBackdropState(
    val appBulletinController: com.android.purebilibili.core.ui.components.AppBulletinController,
    val bulletinBlurAllowed: Boolean,
    val recordBottomBarBackdrop: Boolean,
    val bottomBarBackdropSource: com.android.purebilibili.core.ui.blur.ChromeBackdropSource?,
    val dockBackdrop: top.yukonga.miuix.kmp.blur.Backdrop?,
    val floatingChromeBackdrop: top.yukonga.miuix.kmp.blur.Backdrop?,
    val sharedHomeHaze: dev.chrisbanes.haze.HazeState?,
    val attachMainHazeSource: Boolean,
    val componentMotionEnabled: Boolean,
)

@Composable
private fun rememberAppNavigationBottomBarBackdropState(
    bulletinController: com.android.purebilibili.core.ui.components.AppBulletinController?,
    navigationBackdropCaptureEnabled: Boolean,
    bottomDockGlassEnabled: Boolean,
    nowPlayingGlassEnabled: Boolean,
    showAudioNowPlayingInDock: Boolean,
    isBottomBarBlurEnabled: Boolean,
    videoCardTransitionClock: com.android.purebilibili.core.ui.transition.VideoCardTransitionClock,
    bottomBarCanMount: Boolean,
    driveBottomBarByProgress: Boolean,
    sharedNowPlayingTransitionVisible: Boolean,
    bottomBarVisibilityState: MutableTransitionState<Boolean>,
    isVideoDetailDestination: Boolean,
    videoCardChromeExposure: VideoCardTransitionExposure,
    dockHostsAudioBar: Boolean,
    showAudioNowPlayingIndependent: Boolean,
    floatingBackdropDemand: com.android.purebilibili.core.ui.blur.FloatingChromeBackdropDemand,
    useSideNavigation: Boolean,
    hasMainHazeState: Boolean,
    homeDockFeed: com.android.purebilibili.feature.home.HomeDockFeed,
    canBorrowHomeDockBackdrop: Boolean,
    cardTransitionEnabled: Boolean,
    sharedVideoCardTransitionEnabled: Boolean,
    systemReduceMotion: Boolean,
    backgroundColor: Color,
    navigationWindowVisible: Boolean,
    cardAnimationEnabled: Boolean,
    predictiveBackAnimationStyle: BiliPaiPredictiveBackAnimationStyle,
): AppNavigationBottomBarBackdropState {
    val appBulletinController = bulletinController ?: com.android.purebilibili.core.ui.components.rememberAppBulletinController()
    val bulletinBlurAllowed = !com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced()
    val bulletinGlassEnabled = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled &&
        bulletinBlurAllowed
    val navigationGlassEnabled = bottomDockGlassEnabled || nowPlayingGlassEnabled
    val shouldCaptureBottomBarBackdrop = navigationBackdropCaptureEnabled &&
        (navigationGlassEnabled || isBottomBarBlurEnabled || bulletinGlassEnabled)
    val bottomBarHasCardReveal by remember(videoCardTransitionClock) {
        derivedStateOf {
            resolveVideoCardTransitionChromeReveal(videoCardTransitionClock.depthProgress()) > 0f
        }
    }
    val hasBottomBarBackdropConsumer = bottomBarCanMount &&
        (!driveBottomBarByProgress || sharedNowPlayingTransitionVisible || bottomBarHasCardReveal) &&
        (bottomBarVisibilityState.currentState || bottomBarVisibilityState.targetState ||
            !bottomBarVisibilityState.isIdle)
    val rawRecordBottomBarBackdrop = com.android.purebilibili.core.ui.transition.shouldRecordVideoCardFloatingBackdrop(
        liquidGlassEnabled = navigationGlassEnabled,
        isVideoDetailDestination = isVideoDetailDestination,
        exposure = videoCardChromeExposure,
        hasBottomBarConsumer = hasBottomBarBackdropConsumer &&
            com.android.purebilibili.core.ui.transition.bottomDockNeedsBackdrop(
                dockGlass = bottomDockGlassEnabled,
                dockBlur = isBottomBarBlurEnabled,
                audioGlass = nowPlayingGlassEnabled,
                hostsAudio = dockHostsAudioBar,
                audioVisible = showAudioNowPlayingInDock,
                retainingAudio = floatingBackdropDemand.hasDockedAudio,
            ),
        hasAudioBarConsumer = !dockHostsAudioBar && showAudioNowPlayingIndependent &&
            (nowPlayingGlassEnabled || isBottomBarBlurEnabled),
        hasFloatingConsumer = floatingBackdropDemand.isRequired,
    )
    val dockRequestsHomeBackdrop = canBorrowHomeDockBackdrop && rawRecordBottomBarBackdrop
    val sharedFeed = if (dockRequestsHomeBackdrop) {
        homeDockFeed.source?.takeIf { it.isReady }
    } else null
    val recordBottomBarBackdrop = rawRecordBottomBarBackdrop && sharedFeed == null
    val dockRequestsHomeHaze = com.android.purebilibili.feature.home.shouldReuseHomeDockHaze(
        canReuseHomeDockBackdrop = canBorrowHomeDockBackdrop,
        navigationBackdropCaptureEnabled = navigationBackdropCaptureEnabled,
        isBottomBarBlurEnabled = isBottomBarBlurEnabled,
        hasDockHazeConsumer = hasBottomBarBackdropConsumer || showAudioNowPlayingIndependent,
        useSideNavigation = useSideNavigation,
    )
    val sharedHomeHaze = if (dockRequestsHomeHaze) homeDockFeed.hazeState else null
    androidx.compose.runtime.SideEffect {
        if (homeDockFeed.dockRequestsBackdrop != dockRequestsHomeBackdrop) {
            homeDockFeed.dockRequestsBackdrop = dockRequestsHomeBackdrop
        }
        if (homeDockFeed.dockRequestsHaze != dockRequestsHomeHaze) {
            homeDockFeed.dockRequestsHaze = dockRequestsHomeHaze
        }
    }
    val attachMainHazeSource = com.android.purebilibili.feature.home.shouldAttachNavigationMainHazeSource(
        navigationBackdropCaptureEnabled = navigationBackdropCaptureEnabled,
        isBottomBarBlurEnabled = isBottomBarBlurEnabled,
        hasMainHazeState = hasMainHazeState,
        navigationWindowVisible = navigationWindowVisible,
        isVideoDetailDestination = isVideoDetailDestination,
        recordBottomBarBackdrop = rawRecordBottomBarBackdrop,
        hasMainHazeConsumer = useSideNavigation || hasBottomBarBackdropConsumer ||
            showAudioNowPlayingIndependent || floatingBackdropDemand.isRequired,
        reusingHomeHaze = sharedHomeHaze != null,
    )
    val rasterizeNavigationBackdrop =
        com.android.purebilibili.core.ui.transition.shouldRasterizeVideoCardChromeBackdrop(
            liquidGlassEnabled = navigationGlassEnabled,
            cardTransitionEnabled = cardTransitionEnabled,
            reduceMotion = systemReduceMotion,
            recordingAllowed = recordBottomBarBackdrop,
            exposure = videoCardChromeExposure,
        )
    val bottomBarBackdropSource = if (shouldCaptureBottomBarBackdrop) {
        rememberChromeBackdropSource(
            recordingBackground = backgroundColor,
            isolateContentDrawing = true,
            recordingEnabled = recordBottomBarBackdrop && navigationWindowVisible,
            rasterizeContent = rasterizeNavigationBackdrop,
        )
    } else null
    val outerBackdrop = bottomBarBackdropSource?.backdrop
    val dockBackdrop = sharedFeed?.backdrop ?: outerBackdrop
    val componentMotionEnabled = com.android.purebilibili.core.ui.resolveComponentMotionEnabled(
        entranceEnabled = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.uiEntranceAnimationEnabled,
        cardEntranceEnabled = cardAnimationEnabled,
        cardTransitionEnabled = sharedVideoCardTransitionEnabled,
        navigationEnabled = predictiveBackAnimationStyle != BiliPaiPredictiveBackAnimationStyle.NONE,
        systemReduceMotion = systemReduceMotion,
    )
    return AppNavigationBottomBarBackdropState(
        appBulletinController = appBulletinController,
        bulletinBlurAllowed = bulletinBlurAllowed,
        recordBottomBarBackdrop = recordBottomBarBackdrop,
        bottomBarBackdropSource = bottomBarBackdropSource,
        dockBackdrop = dockBackdrop,
        floatingChromeBackdrop = outerBackdrop,
        sharedHomeHaze = sharedHomeHaze,
        attachMainHazeSource = attachMainHazeSource,
        componentMotionEnabled = componentMotionEnabled,
    )
}

@Composable
private fun AppNavigationChromeCompositionLocals(
    navigationWindowVisible: Boolean,
    homeSettings: com.android.purebilibili.core.store.HomeSettings,
    appNavigationSettings: com.android.purebilibili.core.store.AppNavigationSettings,
    playerInteractionSettings: com.android.purebilibili.core.store.PlayerInteractionSettings,
    componentMotionEnabled: Boolean,
    systemReduceMotion: Boolean,
    videoCardSourceTrackingEnabled: Boolean,
    bottomBarBackdrop: top.yukonga.miuix.kmp.blur.Backdrop?,
    floatingBackdropDemand: com.android.purebilibili.core.ui.blur.FloatingChromeBackdropDemand,
    appBulletinController: com.android.purebilibili.core.ui.components.AppBulletinController,
    onPushKey: (BiliPaiNavKey, (() -> Unit)?) -> Unit,
    onPushTarget: (BiliPaiNavKey, (() -> Unit)?) -> Unit,
    setBottomBarVisible: (Boolean) -> Unit,
    bottomBarVisible: Boolean,
    bottomBarContentPadding: androidx.compose.ui.unit.Dp,
    verticalDockSpace: VerticalPhoneDockSpace?,
    globalWallpaperEnabled: Boolean,
    wallpaperIsStatic: Boolean,
    homeWallpaperSelection: HomeWallpaperSelection,
    wallpaperPlaybackCoordinator: WallpaperPlaybackCoordinator,
    globalWallpaperSource: com.android.purebilibili.core.ui.blur.ChromeBackdropSource?,
    globalHomeWallpaperUri: String,
    wallpaperPalette: WallpaperPalette?,
    showUpBadges: Boolean,
    showUpAvatars: Boolean,
    mainHazeState: dev.chrisbanes.haze.HazeState?,
    homeScrollChannel: kotlinx.coroutines.channels.Channel<com.android.purebilibili.feature.home.HomeScrollRequest>,
    dynamicScrollChannel: kotlinx.coroutines.channels.Channel<DynamicScrollRequest>,
    scrollOffsetState: androidx.compose.runtime.MutableFloatState,
    homeFeedScrollInProgressState: MutableState<Boolean>,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed provides
            (com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed.current && navigationWindowVisible),
        com.android.purebilibili.core.ui.blur.LocalProgressiveBackdropExposed provides
            (com.android.purebilibili.core.ui.blur.LocalProgressiveBackdropExposed.current && navigationWindowVisible),
        com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed provides
            (com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed.current && navigationWindowVisible),
        com.android.purebilibili.feature.settings.LocalSettingsHomeConfiguration provides homeSettings,
        com.android.purebilibili.feature.settings.LocalSettingsNavigationConfiguration provides appNavigationSettings,
        com.android.purebilibili.feature.settings.LocalSettingsPlayerConfiguration provides playerInteractionSettings,
        com.android.purebilibili.core.ui.LocalComponentMotionEnabled provides componentMotionEnabled,
        com.android.purebilibili.core.ui.liquidglass.policy.LocalAppLiquidGlassSceneSettings provides
            homeSettings.liquidGlassScenes,
        com.android.purebilibili.core.ui.animation.LocalLiquidIndicatorWobbleEnabled provides
            appNavigationSettings.liquidIndicatorWobbleEnabled,
        com.android.purebilibili.core.ui.components.LocalAppTopBarIconDecorator provides
            com.android.purebilibili.core.ui.components.BiliPaiTopBarIconDecorator,
        com.android.purebilibili.core.ui.LocalSystemReduceMotion provides systemReduceMotion,
        com.android.purebilibili.core.ui.transition.LocalVideoCardSourceTrackingEnabled provides
            videoCardSourceTrackingEnabled,
        com.android.purebilibili.core.ui.LocalAppPopupSurfaceRenderer provides
            com.android.purebilibili.core.ui.components.BiliPaiPopupSurfaceRenderer,
        com.android.purebilibili.core.ui.blur.LocalFloatingChromeBackdrop provides
            bottomBarBackdrop,
        com.android.purebilibili.core.ui.blur.LocalFloatingChromeBackdropDemand provides
            floatingBackdropDemand,
        com.android.purebilibili.core.ui.components.LocalAppBulletinController provides
            appBulletinController,
        com.android.purebilibili.feature.aicu.LocalAicuNavigation provides { uid: Long? ->
            onPushKey(BiliPaiNavKey.AicuQuery(uid = uid ?: 0L), null)
        },
        com.android.purebilibili.feature.settings.highlights.LocalUpdateHighlightNavigator provides { action ->
            when (action) {
                com.android.purebilibili.feature.settings.highlights.UpdateHighlightAction.OPEN_PLUGINS_SETTINGS ->
                    onPushKey(BiliPaiNavKey.PluginsSettings(), null)
                com.android.purebilibili.feature.settings.highlights.UpdateHighlightAction.OPEN_DOWNLOAD_LIST ->
                    onPushTarget(BiliPaiNavKey.DownloadList, null)
                com.android.purebilibili.feature.settings.highlights.UpdateHighlightAction.OPEN_ICON_SETTINGS ->
                    onPushKey(BiliPaiNavKey.IconSettings, null)
                com.android.purebilibili.feature.settings.highlights.UpdateHighlightAction.OPEN_LISTEN_VIDEO ->
                    onPushTarget(BiliPaiNavKey.ListenVideo, null)
                com.android.purebilibili.feature.settings.highlights.UpdateHighlightAction.OPEN_PERSONAL_RECAP ->
                    onPushTarget(BiliPaiNavKey.PersonalRecap, null)
                com.android.purebilibili.feature.settings.highlights.UpdateHighlightAction.OPEN_WATCH_LATER ->
                    onPushTarget(BiliPaiNavKey.WatchLater, null)
                com.android.purebilibili.feature.settings.highlights.UpdateHighlightAction.OPEN_CUSTOM_PUSH_SETTINGS ->
                    onPushKey(BiliPaiNavKey.CustomPushSettings, null)
                com.android.purebilibili.feature.settings.highlights.UpdateHighlightAction.OPEN_PLAYBACK_SETTINGS ->
                    onPushKey(BiliPaiNavKey.PlaybackSettings, null)
                com.android.purebilibili.feature.settings.highlights.UpdateHighlightAction.OPEN_DECODER_SETTINGS -> {
                    com.android.purebilibili.feature.settings.SettingsSearchFocusController.submit(
                        target = com.android.purebilibili.feature.settings.SettingsSearchTarget.PLAYBACK,
                        focusId = com.android.purebilibili.feature.settings.SettingsSearchFocusIds.PLAYBACK_DECODER,
                        settingId = "playback.hw_decode",
                    )
                    onPushKey(BiliPaiNavKey.PlaybackSettings, null)
                }
                com.android.purebilibili.feature.settings.highlights.UpdateHighlightAction.OPEN_APPEARANCE_SETTINGS ->
                    onPushKey(BiliPaiNavKey.AppearanceSettings, null)
                com.android.purebilibili.feature.settings.highlights.UpdateHighlightAction.OPEN_IMAGE_DISPLAY_SETTINGS -> {
                    com.android.purebilibili.feature.settings.SettingsSearchFocusController.submit(
                        target = com.android.purebilibili.feature.settings.SettingsSearchTarget.APPEARANCE,
                        focusId = "content_image_display_title",
                    )
                    onPushKey(BiliPaiNavKey.AppearanceSettings, null)
                }
                com.android.purebilibili.feature.settings.highlights.UpdateHighlightAction.OPEN_HOME_SETTINGS ->
                    onPushKey(BiliPaiNavKey.HomeSettings, null)
                com.android.purebilibili.feature.settings.highlights.UpdateHighlightAction.OPEN_BOTTOM_BAR_SETTINGS ->
                    onPushKey(BiliPaiNavKey.BottomBarSettings, null)
                com.android.purebilibili.feature.settings.highlights.UpdateHighlightAction.OPEN_STORAGE_SETTINGS ->
                    onPushKey(
                        BiliPaiNavKey.SettingsCategory(
                            com.android.purebilibili.feature.settings.SettingsRootCategory.STORAGE_BACKUP
                        ),
                        null,
                    )
                com.android.purebilibili.feature.settings.highlights.UpdateHighlightAction.OPEN_SETTINGS ->
                    onPushKey(BiliPaiNavKey.Settings, null)
                com.android.purebilibili.feature.settings.highlights.UpdateHighlightAction.REVIEW_AGREEMENT,
                com.android.purebilibili.feature.settings.highlights.UpdateHighlightAction.OPEN_DONATE,
                com.android.purebilibili.feature.settings.highlights.UpdateHighlightAction.PREVIEW_CMF -> Unit
            }
        },
        LocalSetBottomBarVisible provides setBottomBarVisible,
        LocalBottomBarVisible provides bottomBarVisible,
        LocalBottomBarContentPadding provides bottomBarContentPadding,
        LocalVerticalPhoneDockSpace provides verticalDockSpace,
        LocalGlobalWallpaperBackdropVisible provides globalWallpaperEnabled,
        LocalRootOwnsMovingWallpaper provides (globalWallpaperEnabled && !wallpaperIsStatic),
        LocalHomeWallpaperSelection provides homeWallpaperSelection,
        LocalWallpaperPlaybackCoordinator provides wallpaperPlaybackCoordinator,
        LocalGlobalWallpaperBackdropSource provides globalWallpaperSource,
        LocalGlobalWallpaperUri provides globalHomeWallpaperUri,
        com.android.purebilibili.feature.home.components.cards.LocalWallpaperPalette provides
            wallpaperPalette,
        com.android.purebilibili.core.ui.LocalUpBadgeVisibility provides
            com.android.purebilibili.core.ui.UpBadgeVisibility(
                showBadges = showUpBadges,
                showAvatars = showUpAvatars,
            ),
        com.android.purebilibili.core.ui.LocalVideoCardCoverAspectRatio provides
            com.android.purebilibili.feature.home.resolveHomeFeedCoverAspectRatio(homeSettings.homeFeedCardStyle),
        com.android.purebilibili.core.ui.LocalFullVideoCardContentVisible provides
            homeSettings.showFullVideoCardContent,
        com.android.purebilibili.core.ui.LocalVideoCardLongPressEnabled provides
            homeSettings.videoCardLongPressActionEnabled,
        com.android.purebilibili.core.ui.LocalVideoCardOpenUpSpace provides
            homeSettings.videoCardOpenUpSpace,
        com.android.purebilibili.core.ui.LocalMainHazeState provides mainHazeState,
        com.android.purebilibili.core.ui.LocalWallpaperHazeState provides null,
        com.android.purebilibili.feature.home.LocalHomeScrollChannel provides homeScrollChannel,
        LocalDynamicScrollChannel provides dynamicScrollChannel,
        com.android.purebilibili.feature.home.LocalHomeScrollOffset provides scrollOffsetState,
        com.android.purebilibili.feature.home.LocalHomeFeedScrollInProgress provides
            homeFeedScrollInProgressState,
        content = content,
    )
}

@Composable
private fun RegisterBottomPagerFairMemoryState(
    activity: androidx.activity.ComponentActivity?,
    backStack: List<BiliPaiNavKey>,
    visibleBottomBarItems: List<BottomNavItem>,
    mainBottomPagerState: MainBottomPagerState,
) {
    if (activity == null) return
    val settledRoute = visibleBottomBarItems.getOrNull(mainBottomPagerState.settledPage)?.route.orEmpty()
    com.android.purebilibili.navigation3.RegisterFairMemoryNavigationState(
        activity = activity,
        backStack = backStack,
        bottomRoute = settledRoute,
    ) {
        com.android.purebilibili.core.lifecycle.FairMemoryNavigationState(
            backStack = backStack.toList(),
            bottomRoute = visibleBottomBarItems.getOrNull(mainBottomPagerState.settledPage)?.route.orEmpty(),
        )
    }
}

@Composable
private fun AppUpdateHighlightsBridge(
    mainBottomPagerState: MainBottomPagerState,
    homeFeedScrollInProgressState: State<Boolean>,
    allowAutomaticBase: Boolean,
    onAnnualReport: (BiliPaiNavKey) -> Unit,
) {
    com.android.purebilibili.feature.settings.highlights.UpdateHighlightsHost(
        onAnnualReport = onAnnualReport,
        isFeedScrolling = homeFeedScrollInProgressState.value,
        allowAutomatic = allowAutomaticBase && !mainBottomPagerState.isNavigating,
    )
}

/** Only the first preference emission can defer a back commit. Never pop a replacement room. */
@Composable
private fun rememberLiveRoomExit(
    context: Context,
    manager: MiniPlayerManager?,
    currentRoom: () -> BiliPaiNavKey.Live?,
    pop: () -> Unit,
): (BiliPaiNavKey.Live) -> Unit {
    val preference = remember(context) { SettingsManager.getLiveAutoMiniPlayerEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = null)
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val latestRoom = androidx.compose.runtime.rememberUpdatedState(currentRoom)
    val latestPop = androidx.compose.runtime.rememberUpdatedState(pop)
    val latestManager = androidx.compose.runtime.rememberUpdatedState(manager)
    return remember(scope, preference) {
        var pending: kotlinx.coroutines.Job? = null
        val commit: (BiliPaiNavKey.Live, Boolean) -> Unit = { room, enabled ->
            if (latestRoom.value() === room) {
                val owner = latestManager.value
                val roomId = room.roomId.toLongOrNull() ?: 0L
                val retained = owner?.prepareLiveMiniPlayerOnExit(roomId, enabled) == true
                if (!retained && owner?.isLiveMode == true && owner.currentRoomId == roomId) {
                    owner.markLeavingByNavigation(forceStop = true)
                }
                latestPop.value()
            }
        }
        val exit: (BiliPaiNavKey.Live) -> Unit = { room ->
            pending?.cancel()
            val enabled = preference.value
            if (enabled != null) commit(room, enabled)
            else pending = scope.launch {
                val loaded = androidx.compose.runtime.snapshotFlow { preference.value }.first { it != null }
                if (loaded != null) commit(room, loaded)
            }
        }
        exit
    }
}

@Composable
private fun AppNavigationSideBarSlot(
    context: Context,
    coroutineScope: kotlinx.coroutines.CoroutineScope,
    visible: Boolean,
    useSideNavigation: Boolean,
    isRightSidebar: Boolean,
    navMotionSpec: AppNavigationMotionSpec,
    exposeWallpaper: Boolean,
    currentItem: BottomNavItem,
    onItemClick: (BottomNavItem) -> Unit,
    scrollChannels: AppNavigationScrollChannels,
    hazeState: dev.chrisbanes.haze.HazeState?,
    visibleItems: List<BottomNavItem>,
    homeSettings: com.android.purebilibili.core.store.HomeSettings,
    appNavigationSettings: com.android.purebilibili.core.store.AppNavigationSettings,
    uiSkinDecoration: com.android.purebilibili.feature.home.components.BottomBarUiSkinDecoration?,
    onAccountSwitchClick: (() -> Unit)?,
) {
    if (!visible) return
    AnimatedVisibility(
        visible = useSideNavigation,
        enter = slideInHorizontally(
            animationSpec = softLandingSpring(),
            initialOffsetX = { if (isRightSidebar) it else -it },
        ) + fadeIn(animationSpec = emphasizedEnterTween(navMotionSpec.slowFadeDurationMillis)),
        exit = slideOutHorizontally(
            animationSpec = emphasizedExitTween(navMotionSpec.fastFadeDurationMillis),
            targetOffsetX = { if (isRightSidebar) it else -it },
        ) + fadeOut(animationSpec = emphasizedExitTween(navMotionSpec.fastFadeDurationMillis)),
    ) {
        CompositionLocalProvider(
            LocalGlobalWallpaperBackdropVisible provides exposeWallpaper,
        ) {
            FrostedSideBar(
                currentItem = currentItem,
                onItemClick = onItemClick,
                firstItemModifier = Modifier,
                onHomeDoubleTap = {
                    scrollChannels.homeScrollChannel.trySend(
                        com.android.purebilibili.feature.home.HomeScrollRequest.SCROLL_TO_TOP_AND_REFRESH
                    )
                },
                onDynamicDoubleTap = {
                    scrollChannels.dynamicScrollChannel.trySend(
                        DynamicScrollRequest.SCROLL_TO_TOP_AND_REFRESH
                    )
                },
                hazeState = hazeState,
                visibleItems = visibleItems,
                itemColorIndices = appNavigationSettings.bottomBarItemColors,
                itemLabels = appNavigationSettings.bottomBarItemLabels,
                homeSettings = homeSettings,
                uiSkinDecoration = uiSkinDecoration,
                sidebarExpanded = appNavigationSettings.sidebarExpanded,
                isRightSidebar = isRightSidebar,
                onSidebarExpandedChange = { expanded ->
                    coroutineScope.launch {
                        SettingsManager.setSidebarExpanded(context, expanded)
                    }
                },
                onToggleSidebar = {
                    coroutineScope.launch {
                        SettingsManager.setTabletUseSidebar(context, false)
                    }
                },
                onAccountSwitchClick = onAccountSwitchClick,
            )
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.AppNavigationBottomChromeAndOverlays(
    context: Context,
    coroutineScope: kotlinx.coroutines.CoroutineScope,
    audioDockState: AppNavigationAudioAndDockState,
    scrollChannels: AppNavigationScrollChannels,
    backdropAndMotion: AppNavigationBottomBarBackdropState,
    mainHazeState: dev.chrisbanes.haze.HazeState?,
    appNavigationSettings: com.android.purebilibili.core.store.AppNavigationSettings,
    effectiveHomeSettings: com.android.purebilibili.core.store.HomeSettings,
    bottomBarHomeSettings: com.android.purebilibili.core.store.HomeSettings,
    appWindowAdaptiveInfo: com.android.purebilibili.core.util.AppWindowAdaptiveInfo,
    windowSizeClass: com.android.purebilibili.core.util.WindowSizeClass,
    navigation3ReturnSession: com.android.purebilibili.navigation3.BiliPaiReturnSessionState,
    videoCardTransitionClock: com.android.purebilibili.core.ui.transition.VideoCardTransitionClock,
    videoCardChromeExposure: com.android.purebilibili.core.ui.transition.VideoCardTransitionExposure,
    videoCardSourceChromeVisible: Boolean,
    activeBottomTabRoute: String?,
    currentNavigation3Key: BiliPaiNavKey?,
    currentBottomNavItem: BottomNavItem,
    mainBottomPagerState: MainBottomPagerState,
    bottomPagerDraggingProvider: () -> Boolean,
    dynamicViewModel: DynamicViewModel,
    dynamicUnreadDisplay: State<Int>,
    miniPlayerManager: MiniPlayerManager?,
    navigationSharedSources: SettingsSharedContainerSources,
    companionPaneState: CompanionPaneState,
    companionFeedWidth: androidx.compose.ui.unit.Dp?,
    companionSessionVisible: Boolean,
    companionImmersivePlayback: Boolean,
    companionContentWidth: androidx.compose.ui.unit.Dp,
    navMotionSpec: AppNavigationMotionSpec,
    driveBottomBarByProgress: Boolean,
    showAudioNowPlayingInDock: Boolean,
    showAudioNowPlayingIndependent: Boolean,
    pauseNowPlayingArtworkRotation: Boolean,
    isReturningSameAudioVideo: Boolean,
    isBottomBarBlurEnabled: Boolean,
    isBottomBarFloating: Boolean,
    phoneDockPlacement: com.android.purebilibili.core.store.navigation.PhoneDockPlacement,
    verticalDockSpace: com.android.purebilibili.feature.home.components.VerticalPhoneDockSpace?,
    isRightSidebar: Boolean,
    isTabletLayout: Boolean,
    navigationContentWidthPx: Int,
    inboxConversationVisible: Boolean,
    globalWallpaperEnabled: Boolean,
    exposeGlobalHomeWallpaperChrome: Boolean,
    liquidGlassRenderConfig: com.android.purebilibili.feature.home.components.LiquidGlassRenderConfig,
    floatingBackdropDemand: com.android.purebilibili.core.ui.blur.FloatingChromeBackdropDemand,
    bottomBarSearchPanelEnabled: Boolean,
    searchAutocompleteEnabled: Boolean,
    bottomBarSearchLaunchKey: Int,
    bottomBarLabelMode: Int,
    visibleBottomBarItems: List<BottomNavItem>,
    bottomBarUiSkinDecoration: com.android.purebilibili.feature.home.components.BottomBarUiSkinDecoration?,
    homeFeedScrollInProgressState: State<Boolean>,
    isBottomBarSearchSelected: Boolean,
    shouldInterceptTabBack: Boolean,
    performSystemBackAction: () -> Unit,
    appBulletinController: com.android.purebilibili.core.ui.components.AppBulletinController,
    imagePreviewPageMotion: com.android.purebilibili.feature.dynamic.components.ImagePreviewPageMotion,
    canShowProcessMemoryOverlay: Boolean,
    onNavItemClick: (BottomNavItem) -> Unit,
    onSearchClick: () -> Unit,
    onSearchKeywordSubmit: (String) -> Unit,
    onNavigateToSystemCardWindowOrPush: (BiliPaiNavKey, Boolean) -> Unit,
    onNavigateToVideoRoute: (String, String?, Boolean) -> Unit,
    onPushTarget: (BiliPaiNavKey) -> Unit,
    onOpenProcessMemoryDetails: () -> Unit,
) {
    val audioNowPlayingItem = audioDockState.audioNowPlayingItem
    val audioNowPlayingCover = audioDockState.audioNowPlayingCover
    val nowPlayingLanding = audioDockState.nowPlayingLanding
    val nowPlayingVideoHandoff = audioDockState.nowPlayingVideoHandoff
    val dockHostsAudioBar = audioDockState.dockHostsAudioBar
    val centerAudioBelowSideDock = audioDockState.centerAudioBelowSideDock
    val hasActiveAudioPlayback = audioDockState.hasActiveAudioPlayback
    val bottomBarCanMount = audioDockState.bottomBarCanMount
    val sharedNowPlayingTransitionVisible = audioDockState.sharedNowPlayingTransitionVisible
    var linkedDockPhase by audioDockState.linkedDockPhaseState
    val bottomBarBackdrop = backdropAndMotion.dockBackdrop
    val dockHazeState = backdropAndMotion.sharedHomeHaze ?: mainHazeState

    // 发布“听视频小横条是否悬浮在内容上方”，供首页/动态等悬浮元素避让
    androidx.compose.runtime.SideEffect {
        com.android.purebilibili.feature.audio.player.AudioNowPlayingSession
            .publishBarOverlayVisible(
                showAudioNowPlayingInDock || showAudioNowPlayingIndependent
            )
    }

    val nowPlayingSourceRoute = activeBottomTabRoute ?: ScreenRoutes.Home.route
    val capsuleOwnsNowPlayingPixels =
        navigation3ReturnSession.transitionSession?.sourceChromeSnapshot?.isNowPlayingBar == true &&
            videoCardChromeExposure in setOf(
                VideoCardTransitionExposure.Opening,
                VideoCardTransitionExposure.BackPreview,
                VideoCardTransitionExposure.Returning,
                VideoCardTransitionExposure.Restoring,
            )
    val audioNowPlayingHandoff = when {
        nowPlayingLanding != null && nowPlayingVideoHandoff != null &&
            nowPlayingLanding.bvid == audioNowPlayingItem?.bvid &&
            nowPlayingLanding.cid == audioNowPlayingItem?.cid -> NowPlayingBarHandoffState.Landing(
                targetBvid = nowPlayingLanding.bvid,
                revealProvider = nowPlayingVideoHandoff::nowPlayingBarReveal,
            )
        !sharedNowPlayingTransitionVisible && (
            capsuleOwnsNowPlayingPixels ||
                (navigation3ReturnSession.isReturningFromDetail && driveBottomBarByProgress)
            ) -> NowPlayingBarHandoffState.Returning(
            targetBvid = navigation3ReturnSession.transitionSession?.bvid,
            isSourceOwner = capsuleOwnsNowPlayingPixels || videoCardSourceChromeVisible,
            morphDepthProvider = { videoCardTransitionClock.depthProgress() },
        )
        else -> NowPlayingBarHandoffState.Idle
    }

    val bottomBarAlignment = Modifier.align(Alignment.BottomCenter)
    val sideDockSearchAnchor = remember(phoneDockPlacement) {
        mutableStateOf<com.android.purebilibili.feature.home.components.SideDockSearchAnchor?>(null)
    }
    val bottomBarSearchAutocompleteEnabled = bottomBarSearchPanelEnabled && searchAutocompleteEnabled
    val bottomBarSuggestionConfig = rememberAppNavigationBottomBarSuggestionConfig(
        currentBottomNavItem = currentBottomNavItem,
        bottomBarSearchEnabled = effectiveHomeSettings.isBottomBarSearchEnabled,
        listScopedSearchEnabled = effectiveHomeSettings.listScopedSearchEnabled,
        bottomBarSearchAutocompleteEnabled = bottomBarSearchAutocompleteEnabled,
        dynamicViewModel = dynamicViewModel,
        dynamicUserSelectionChannel = scrollChannels.dynamicUserSelectionChannel,
        submitBottomBarSearchKeyword = onSearchKeywordSubmit,
        onNavigateToSystemCardWindowOrPush = { onNavigateToSystemCardWindowOrPush(it, true) },
        onPushTarget = onPushTarget,
    )
    val nowPlayingContainerOwner = audioDockState.activeSharedNowPlayingOrigin?.owner
        ?: if (bottomBarCanMount) BiliPaiNavKey.MainHost else (currentNavigation3Key ?: BiliPaiNavKey.MainHost)
    CompositionLocalProvider(
        LocalGlobalWallpaperBackdropVisible provides
            (globalWallpaperEnabled && exposeGlobalHomeWallpaperChrome),
        LocalNavigationSharedContainerSources provides navigationSharedSources,
        LocalSettingsContainerOwner provides nowPlayingContainerOwner,
        com.android.purebilibili.feature.home.components.LocalSideDockSearchAnchor provides
            sideDockSearchAnchor.takeIf { centerAudioBelowSideDock && hasActiveAudioPlayback },
        LocalBottomBarSuggestionConfig provides bottomBarSuggestionConfig,
    ) {
        if (bottomBarCanMount) {
            AppNavigationBottomBarDock(
                context = context,
                coroutineScope = coroutineScope,
                bottomBarAlignment = bottomBarAlignment,
                companionFeedWidth = companionFeedWidth,
                companionSessionVisible = companionSessionVisible,
                companionContentWidth = companionContentWidth,
                companionPaneState = companionPaneState,
                driveBottomBarByProgress = driveBottomBarByProgress,
                sharedNowPlayingTransitionVisible = sharedNowPlayingTransitionVisible,
                depthProgressProvider = { videoCardTransitionClock.depthProgress() },
                bottomBarVisibilityState = audioDockState.bottomBarVisibilityState,
                isReturningFromDetail = navigation3ReturnSession.isReturningFromDetail,
                navMotionSpec = navMotionSpec,
                finalBottomBarVisible = audioDockState.finalBottomBarVisible,
                showAudioNowPlayingInDock = dockHostsAudioBar && showAudioNowPlayingInDock,
                hasIndependentSideDockPlayback = centerAudioBelowSideDock && hasActiveAudioPlayback,
                audioNowPlayingItem = audioNowPlayingItem,
                audioNowPlayingCover = audioNowPlayingCover,
                miniPlayerManager = miniPlayerManager,
                pauseNowPlayingArtworkRotation = pauseNowPlayingArtworkRotation,
                showDeleteButton = audioDockState.audioNowPlayingBarDeleteButton.value,
                nowPlayingSourceRoute = nowPlayingSourceRoute,
                audioNowPlayingHandoff = audioNowPlayingHandoff,
                audioNowPlayingBarOpensAudioMode = audioDockState.audioNowPlayingBarOpensAudioMode,
                nowPlayingGlassEnabled = effectiveHomeSettings.nowPlayingGlassEnabled,
                isBottomBarBlurEnabled = isBottomBarBlurEnabled,
                mainHazeState = dockHazeState,
                bottomBarBackdrop = bottomBarBackdrop,
                liquidGlassRenderConfig = liquidGlassRenderConfig,
                isBottomBarFloating = isBottomBarFloating,
                phoneDockPlacement = phoneDockPlacement,
                isBookPosture = appWindowAdaptiveInfo.posture == com.android.purebilibili.core.util.AppFoldPosture.Book,
                currentBottomNavItem = currentBottomNavItem,
                onNavItemClick = onNavItemClick,
                homeScrollChannel = scrollChannels.homeScrollChannel,
                dynamicScrollChannel = scrollChannels.dynamicScrollChannel,
                onSearchClick = onSearchClick,
                onSearchKeywordSubmit = onSearchKeywordSubmit,
                bottomBarSearchSuggestionEnabled = bottomBarSearchAutocompleteEnabled,
                bottomBarSearchLaunchKey = bottomBarSearchLaunchKey,
                bottomBarLabelMode = bottomBarLabelMode,
                visibleBottomBarItems = visibleBottomBarItems,
                bottomBarItemColors = appNavigationSettings.bottomBarItemColors,
                bottomBarItemLabels = appNavigationSettings.bottomBarItemLabels,
                dynamicUnreadDisplay = dynamicUnreadDisplay,
                bottomBarHomeSettings = bottomBarHomeSettings,
                isPagerTransitionRunning = resolveBottomPagerRenderBudget(
                    isNavigating = mainBottomPagerState.isNavigating,
                ).isTransitionRunning,
                isFeedScrollInProgress = homeFeedScrollInProgressState.value,
                collapseLinkedPlaybackDock = audioDockState.collapseLinkedPlaybackDock,
                mainBottomPagerState = mainBottomPagerState,
                bottomPagerDraggingProvider = bottomPagerDraggingProvider,
                bottomBarUiSkinDecoration = bottomBarUiSkinDecoration,
                linkedDockPhase = linkedDockPhase,
                onLinkedDockPhaseChange = { linkedDockPhase = it },
                isTopLevelDestination = currentNavigation3Key == BiliPaiNavKey.MainHost,
                isBottomBarSearchSelected = isBottomBarSearchSelected,
                canToggleSidebar = windowSizeClass.shouldUseSideNavigation,
                onNavigateToSystemCardWindowOrPush = onNavigateToSystemCardWindowOrPush,
                onNavigateToVideoRoute = onNavigateToVideoRoute,
                onPushTarget = onPushTarget,
            )
        }
        if (!dockHostsAudioBar && audioNowPlayingItem != null && audioNowPlayingCover != null) {
            AppNavigationIndependentAudioNowPlayingHost(
                context = context,
                bottomBarAlignment = bottomBarAlignment,
                audioNowPlayingItem = audioNowPlayingItem,
                audioNowPlayingCover = audioNowPlayingCover,
                miniPlayerManager = miniPlayerManager,
                currentNavigation3Key = currentNavigation3Key,
                inboxConversationVisible = inboxConversationVisible,
                showAudioNowPlayingIndependent = showAudioNowPlayingIndependent,
                driveBottomBarByProgress = driveBottomBarByProgress,
                isReturningSameAudioVideo = isReturningSameAudioVideo,
                navigationContentWidthPx = navigationContentWidthPx,
                isSidebarAtEnd = isRightSidebar,
                isTabletLayout = isTabletLayout,
                sideDockPlacement = verticalDockSpace?.placement.takeIf { centerAudioBelowSideDock },
                compactSideDockPlayback = centerAudioBelowSideDock &&
                    bottomBarHomeSettings.linkedDockMergeOnScrollEnabled &&
                    linkedDockPhase == LinkedDockPhase.Playback,
                onExpandSideDockPlayback = { linkedDockPhase = LinkedDockPhase.Expanded },
                nowPlayingGlassEnabled = effectiveHomeSettings.nowPlayingGlassEnabled,
                bottomBarBackdrop = bottomBarBackdrop,
                floatingBackdropDemand = floatingBackdropDemand,
                pauseNowPlayingArtworkRotation = pauseNowPlayingArtworkRotation,
                showDeleteButton = audioDockState.audioNowPlayingBarDeleteButton.value,
                nowPlayingSourceRoute = nowPlayingSourceRoute,
                audioNowPlayingHandoff = audioNowPlayingHandoff,
                audioNowPlayingBarOpensAudioMode = audioDockState.audioNowPlayingBarOpensAudioMode,
                isBottomBarBlurEnabled = isBottomBarBlurEnabled,
                mainHazeState = dockHazeState,
                liquidGlassRenderConfig = liquidGlassRenderConfig,
                onNavigateToSystemCardWindowOrPush = onNavigateToSystemCardWindowOrPush,
                onNavigateToVideoRoute = onNavigateToVideoRoute,
                onPushTarget = onPushTarget,
            )
        }
    }

    AppNavigationGlobalOverlayHosts(
        shouldInterceptTabBack = shouldInterceptTabBack,
        performSystemBackAction = performSystemBackAction,
        hasVisibleAudioNowPlayingBar = audioNowPlayingItem != null &&
            audioNowPlayingCover != null &&
            ((dockHostsAudioBar && showAudioNowPlayingInDock) ||
                (!dockHostsAudioBar && showAudioNowPlayingIndependent)),
        bottomBarContentPadding = audioDockState.bottomBarContentPadding,
        appBulletinController = appBulletinController,
        bottomBarBackdrop = bottomBarBackdrop,
        bulletinBlurAllowed = backdropAndMotion.bulletinBlurAllowed,
        floatingBackdropDemand = floatingBackdropDemand,
        companionSessionVisible = companionSessionVisible,
        companionImmersivePlayback = companionImmersivePlayback,
        imagePreviewPageMotion = imagePreviewPageMotion,
        appWindowAdaptiveInfo = appWindowAdaptiveInfo,
        canShowProcessMemoryOverlay = canShowProcessMemoryOverlay,
        onOpenProcessMemoryDetails = onOpenProcessMemoryDetails,
    )
    com.android.purebilibili.feature.video.ui.components.SleepTimerFinishedDialogHost(miniPlayerManager = miniPlayerManager)
}
