// 文件路径: feature/video/VideoActivity.kt
package com.android.purebilibili.feature.video

import com.android.purebilibili.core.performance.PerformanceCapture
import com.android.purebilibili.core.performance.bindPerformanceCapture
import android.Manifest
import android.app.HandoffActivityData
import android.app.HandoffActivityDataRequestInfo
import android.app.HandoffActivityParams
import android.app.PictureInPictureParams
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.annotation.RequiresApi
import com.android.purebilibili.core.util.Logger
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.metrics.performance.JankStats
import com.android.purebilibili.EXTRA_PENDING_NAVIGATION_ROUTE
import com.android.purebilibili.MainActivity
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.ContentDisplayPreferences
import com.android.purebilibili.core.theme.withDensityScale
import com.android.purebilibili.core.ui.components.LocalContentImageDarkTheme
import com.android.purebilibili.core.ui.components.LocalContentImageSettings
import com.android.purebilibili.core.ui.AppThemeConfig
import com.android.purebilibili.core.ui.common.ProvideAppTextSelectionHost
import com.android.purebilibili.core.ui.AppWindowSystemUiController
import com.android.purebilibili.core.ui.ProvideAppThemeConfig
import com.android.purebilibili.core.ui.blur.BlurIntensity
import com.android.purebilibili.core.ui.performance.AppRuntimeVisualGuardTracker
import com.android.purebilibili.core.ui.performance.ProvideRuntimeVisualGuard
import com.android.purebilibili.core.ui.performance.applyPreferredDisplayMode
import com.android.purebilibili.core.ui.adaptive.toAdaptiveFoldPosture
import com.android.purebilibili.core.ui.transition.LocalVideoTransitionAdaptiveInfo
import com.android.purebilibili.core.ui.transition.VideoTransitionAdaptiveInfo
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import com.android.purebilibili.core.util.LocalWindowSizeClass
import com.android.purebilibili.core.util.calculateWindowSizeClass
import com.android.purebilibili.core.util.rememberAppWindowAdaptiveInfo
import com.android.purebilibili.core.util.applyPlayerRequestedOrientation
import com.android.purebilibili.core.util.resolveAppDisplayContext
import com.android.purebilibili.core.util.resolveSafeAndroidPipRational
import com.android.purebilibili.core.util.shouldUsePhonePlayerOrientation
import com.android.purebilibili.navigation.NavigationCardActivity
import com.android.purebilibili.navigation.ScreenRoutes
import com.android.purebilibili.feature.privacy.authenticatePrivacyAccess
import com.android.purebilibili.feature.video.handoff.PlaybackHandoffCodec
import com.android.purebilibili.feature.video.handoff.PlaybackHandoffPayload
import com.android.purebilibili.feature.video.handoff.PlaybackHandoffRegistry
import com.android.purebilibili.feature.video.player.MiniPlayerManager
import com.android.purebilibili.feature.video.player.buildPipPlaybackRemoteActions
import com.android.purebilibili.feature.video.ui.overlay.LocalVideoWindowReturnCapture
import com.android.purebilibili.feature.video.ui.overlay.VideoMiniPlayerMotion
import com.android.purebilibili.feature.video.screen.isActivityInMultiWindowOrFloatingMode
import androidx.window.layout.WindowMetricsCalculator
// Imports for moved classes
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import com.android.purebilibili.navigation3.toLegacyRoute


private const val TAG = "BiliPlayerActivity"


open class VideoActivity : FragmentActivity() {

    private val isNavigationCardWindow get() = this is NavigationCardActivity
    private var navigationCardHasPlayback = false
    internal val managesPlayback get() = !isNavigationCardWindow || navigationCardHasPlayback
    internal val isAdjacentWindow: Boolean
        get() = intent?.getBooleanExtra(VideoActivityLauncher.EXTRA_ADJACENT_WINDOW, false) == true
    internal var currentOwnedVideoBvid: String? = null
        private set
    private var pendingAdjacentRoute by mutableStateOf<String?>(null)
    private var playbackWindowActive by mutableStateOf(true)
    private var finishingBvid: String? = null
    private var finishingPlayer: androidx.media3.common.Player? = null
    private var finishingAudioNowPlayingPrepared = false
    private var windowReturnCapture: VideoMiniPlayerMotion? = null
    private var capturingNowPlayingReturn = false
    private var officialReturnMotionEnabled = true
    private var officialReturnBlurEnabled = true
    private var officialCardReturnAtRoot = false
    private var officialReturnToSource = true

    internal val hasOfficialCardSession: Boolean
        get() = SystemVideoCardTransition.hasSession(intent.getStringExtra(SystemVideoCardTransition.EXTRA_SESSION))

    internal val profileAvatarEntrance: com.android.purebilibili.feature.profile.ProfileAvatarEntrance?
        get() = SystemVideoCardTransition.profileAvatarEntrance(
            intent.getStringExtra(SystemVideoCardTransition.EXTRA_SESSION)
        )

    internal val usesOfficialCardReturnAtRoot: Boolean
        get() = officialCardReturnAtRoot && officialReturnMotionEnabled &&
            intent.hasExtra(SystemVideoCardTransition.EXTRA_SESSION)

    /** 从嵌套窗口直接跳首页时，首页不是打开本窗口的来源。 */
    internal fun discardOfficialCardReturn() {
        officialReturnToSource = false
    }

    internal fun updateOfficialCardReturnAtRoot(atRoot: Boolean, hasPlaybackDestination: Boolean) {
        officialCardReturnAtRoot = atRoot
        if (isNavigationCardWindow && navigationCardHasPlayback != hasPlaybackDestination) {
            navigationCardHasPlayback = hasPlaybackDestination
            if (hasPlaybackDestination && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                resumedVideoWindow = java.lang.ref.WeakReference(this)
            } else if (resumedVideoWindow?.get() === this) {
                resumedVideoWindow = null
            }
        }
    }

    internal open fun updateOfficialReturnMotion(enabled: Boolean, realtimeBlurEnabled: Boolean) {
        if (officialReturnMotionEnabled == enabled && officialReturnBlurEnabled == realtimeBlurEnabled) return
        officialReturnMotionEnabled = enabled
        officialReturnBlurEnabled = realtimeBlurEnabled
        refreshOfficialReturn("settings_changed")
    }

    private fun refreshOfficialReturn(
        reason: String,
        preparingToFinish: Boolean = false,
        appOwnsReturn: Boolean = false,
    ) =
        SystemVideoCardTransition.refreshReturn(
            this, officialReturnMotionEnabled, officialReturnBlurEnabled, reason,
            returnToSource = officialReturnToSource,
            preparingToFinish = preparingToFinish,
            appOwnsReturn = appOwnsReturn,
        )

    internal fun onOpeningVideoChild() {
        playbackWindowActive = false
    }
    internal fun onVideoChildLaunchRejected() {
        playbackWindowActive = true
    }

    internal fun updateOwnedVideoBvid(bvid: String?) {
        val clean = bvid?.trim().orEmpty()
        if (clean.isNotEmpty()) currentOwnedVideoBvid = clean
    }

    internal fun openAdjacentVideoRequest(request: VideoOpenRequest) {
        updateOwnedVideoBvid(request.bvid)
        pendingAdjacentRoute = request.toInitialRoute()
    }

    internal fun finishStaleAdjacentWindow() {
        finishingBvid = null
        finishingPlayer = null
        finishingAudioNowPlayingPrepared = false
        if (com.android.purebilibili.core.ui.adaptive.shouldFinishAndRemoveAdjacentTask(isAdjacentWindow, isTaskRoot)) {
            finishAndRemoveTask()
        } else {
            super.finish()
        }
    }
    protected var isInPipMode by mutableStateOf(false)
    private var runtimeJankStats: JankStats? = null
    private val runtimeVisualGuardSession = Any()
    private var android17HandoffEnabled = false

    private fun currentPlaybackHandoffPayload(): PlaybackHandoffPayload? {
        if (!managesPlayback || !playbackWindowActive) return null
        PlaybackHandoffRegistry.currentBangumiPayload()?.let { return it }
        val mini = MiniPlayerManager.getInstance(this)
        if (mini.isLiveMode || !mini.isActive) return null
        val bvid = mini.currentBvid?.trim().orEmpty()
        val cid = mini.currentCid
        if (bvid.isBlank() || cid <= 0L) return null
        val durationMs = mini.duration.coerceAtLeast(0L)
        val positionMs = mini.player?.currentPosition
            ?.coerceAtLeast(0L)
            ?.let { pos -> if (durationMs > 0L) pos.coerceAtMost(durationMs) else pos }
            ?: mini.currentPosition.coerceAtLeast(0L)
        return PlaybackHandoffPayload.V1.Video(
            bvid = bvid,
            cid = cid,
            resumePositionMs = positionMs,
            startAudio = false,
        )
    }

    private fun refreshAndroid17HandoffAvailability() {
        if (Build.VERSION.SDK_INT < 37) return
        val shouldEnable = currentPlaybackHandoffPayload() != null
        if (android17HandoffEnabled == shouldEnable) return
        val params = if (shouldEnable) {
            HandoffActivityParams.Builder()
                .setAllowHandoffWithoutPackageInstalled(true)
                .build()
        } else {
            null
        }
        setHandoffEnabled(shouldEnable, params)
        android17HandoffEnabled = shouldEnable
    }

    @RequiresApi(37)
    override fun onHandoffActivityDataRequested(
        handoffRequestInfo: HandoffActivityDataRequestInfo,
    ): HandoffActivityData {
        val payload = currentPlaybackHandoffPayload()
        return if (payload != null) {
            PlaybackHandoffCodec.toPlatformData(payload, ComponentName(this, MainActivity::class.java))
        } else {
            HandoffActivityData.createWebHandoff(Uri.parse("https://www.bilibili.com"))
        }
    }

    @Volatile
    private var assistPrivacyModeEnabled = true

    override fun onProvideAssistContent(outContent: android.app.assist.AssistContent) {
        super.onProvideAssistContent(outContent)
        val snapshot = com.android.purebilibili.feature.video.assist.resolvePlaybackAssistSnapshotFromMemory(
            payload = currentPlaybackHandoffPayload(),
            miniPlayerManager = MiniPlayerManager.getInstance(this),
            privacyModeEnabled = assistPrivacyModeEnabled,
            windowFlags = window?.attributes?.flags ?: 0,
            includePageRegistry = false,
        ) ?: return
        com.android.purebilibili.feature.video.assist.applyPlaybackAssistContent(outContent, snapshot)
    }
    

    //  1. 权限回调
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) Logger.d(TAG, " 通知权限已授予") else com.android.purebilibili.core.util.Logger.w(TAG, " 通知权限被拒绝，媒体控件可能无法显示")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SystemVideoCardTransition.initialRealtimeBlurEnabled(
            intent.getStringExtra(SystemVideoCardTransition.EXTRA_SESSION),
        )?.let { officialReturnBlurEnabled = it }
        lifecycleScope.launch {
            applyPreferredDisplayMode(SettingsManager.getScreenDisplayModeId(this@VideoActivity).first())
        }
        lifecycleScope.launch {
            SettingsManager.getPrivacyModeEnabled(this@VideoActivity).collect { enabled ->
                assistPrivacyModeEnabled = enabled
            }
        }
        val initialDarkTheme = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        val initialSystemBarStyle = com.android.purebilibili.core.ui.resolveEdgeToEdgeSystemBarStyle(initialDarkTheme)
        enableEdgeToEdge(
            statusBarStyle = initialSystemBarStyle,
            navigationBarStyle = initialSystemBarStyle,
        )
        AppWindowSystemUiController.configureEdgeToEdgeHost(this)
        com.android.purebilibili.core.ui.adaptive.installExternalDropTarget(this) { droppedLink ->
            val forward = Intent(this, com.android.purebilibili.MainActivity::class.java)
                .setAction(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, droppedLink)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            startActivity(forward)
        }
        val request = intent.extras?.let(VideoOpenRequest::fromBundle)
        if (request == null) {
            finish()
            return
        }
        updateOwnedVideoBvid(request.bvid)
        if (isAdjacentWindow) {
            VideoActivityLauncher.registerAdjacentWindow(this)
        }
        val entryDisplayContext = resolveAppDisplayContext()
        val entryIsInMultiWindowOrFloatingMode = isActivityInMultiWindowOrFloatingMode(
            activity = this,
            displayContext = entryDisplayContext,
        )
        val initialAppOrientationPolicy = SettingsManager.getAppOrientationPolicySync(this)
        val initialHorizontalAdaptation = SettingsManager.isHorizontalAdaptationEnabledSync(this)
        // 分屏 / 系统小窗（freeform）、全屏入口、横屏适配或自动横竖屏开启时不再在 onCreate 预锁竖屏，
        // 若全局方向策略为锁定横屏则保持横屏，其余普通手机入口维持竖屏策略。
        if (
            !isNavigationCardWindow && savedInstanceState == null &&
            !entryIsInMultiWindowOrFloatingMode
        ) {
            if (initialAppOrientationPolicy == com.android.purebilibili.core.store.AppOrientationPolicy.LOCK_LANDSCAPE) {
                applyPlayerRequestedOrientation(
                    requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
                    displayContext = entryDisplayContext,
                )
            } else if (
                initialAppOrientationPolicy == com.android.purebilibili.core.store.AppOrientationPolicy.AUTO &&
                !initialHorizontalAdaptation &&
                !request.fullscreen &&
                !SettingsManager.isAutoRotateEnabledSync(this) &&
                shouldUsePhonePlayerOrientation(entryDisplayContext)
            ) {
                applyPlayerRequestedOrientation(
                    requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
                    displayContext = entryDisplayContext,
                )
            }
        }

        //  2. 请求权限 (Android 13+)
        if (!isNavigationCardWindow && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        bindPerformanceCapture(kind = "detail", initialRoute = request.toInitialRoute())

        setContent {
            val themeSettings by remember(this@VideoActivity) {
                SettingsManager.getAppThemeSettings(this@VideoActivity)
            }.collectAsStateWithLifecycle(initialValue = SettingsManager.getInitialAppThemeSettings(this@VideoActivity))
            val contentImages by remember(this@VideoActivity) {
                ContentDisplayPreferences.images(this@VideoActivity)
            }.collectAsStateWithLifecycle(initialValue = ContentDisplayPreferences.imageSnapshot)
            val scheduledDarkTheme = com.android.purebilibili.core.theme.rememberScheduledDarkTheme(themeSettings.darkThemeSchedule)
            val themePreference = com.android.purebilibili.feature.settings.resolveThemePreferenceState(
                themeMode = themeSettings.themeMode,
                darkThemeStyle = themeSettings.darkThemeStyle,
                systemInDark = androidx.compose.foundation.isSystemInDarkTheme(),
                scheduledDarkTheme = scheduledDarkTheme.takeIf { themeSettings.darkThemeSchedule.enabled },
            )
            val configuration = LocalConfiguration.current
            val systemDensity = androidx.compose.ui.platform.LocalDensity.current
            val displayMetricsSnapshot = remember(
                configuration.densityDpi,
                configuration.smallestScreenWidthDp,
                themeSettings.appFontSizePreset,
                themeSettings.appUiScalePreset,
                themeSettings.appDpiOverridePercent,
            ) {
                com.android.purebilibili.core.theme.buildDisplayMetricsSnapshot(
                    systemDensityDpi = configuration.densityDpi,
                    smallestScreenWidthDp = configuration.smallestScreenWidthDp,
                    uiScalePreset = themeSettings.appUiScalePreset,
                    fontSizePreset = themeSettings.appFontSizePreset,
                    dpiOverridePercent = themeSettings.appDpiOverridePercent.takeIf { it > 0 },
                )
            }
            val effectiveDensity = remember(systemDensity, displayMetricsSnapshot.effectiveDensityMultiplier) {
                systemDensity.withDensityScale(displayMetricsSnapshot.effectiveDensityMultiplier)
            }
            val scrollFeedbackPreset by remember(this@VideoActivity) {
                ContentDisplayPreferences.spring(this@VideoActivity)
            }.collectAsStateWithLifecycle(initialValue = com.android.purebilibili.core.store.ScrollFeedbackPreset.STANDARD)
            val pagerSwipeSensitivity by remember(this@VideoActivity) {
                SettingsManager.getPagerSwipeSensitivity(this@VideoActivity)
            }.collectAsStateWithLifecycle(initialValue = com.android.purebilibili.core.ui.common.PagerSwipeSensitivity.STANDARD)
            val calculator = remember { WindowMetricsCalculator.getOrCreate() }
            val currentWindowMetrics = remember(
                configuration.screenWidthDp,
                configuration.screenHeightDp,
                configuration.densityDpi,
            ) {
                calculator.computeCurrentWindowMetrics(this@VideoActivity)
            }
            val maximumWindowMetrics = remember(
                configuration.screenWidthDp,
                configuration.screenHeightDp,
                configuration.densityDpi,
            ) {
                calculator.computeMaximumWindowMetrics(this@VideoActivity)
            }
            val materialWindowAdaptiveInfo =
                androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2()
            val windowSizeClass = calculateWindowSizeClass(
                densityMultiplier = displayMetricsSnapshot.effectiveDensityMultiplier,
                metrics = currentWindowMetrics,
                maximumMetrics = maximumWindowMetrics,
                adaptiveWindowSizeClass = materialWindowAdaptiveInfo.windowSizeClass,
            )
            val windowWidthSizeClass = windowSizeClass.widthSizeClass
            val appWindowAdaptiveInfo = rememberAppWindowAdaptiveInfo(
                windowSizeClass = windowSizeClass,
                windowPosture = materialWindowAdaptiveInfo.windowPosture,
            )
            val videoTransitionAdaptiveInfo = remember(
                windowWidthSizeClass,
                appWindowAdaptiveInfo.posture,
            ) {
                VideoTransitionAdaptiveInfo(
                    widthSizeClass = windowWidthSizeClass,
                    foldPosture = appWindowAdaptiveInfo.posture.toAdaptiveFoldPosture(),
                )
            }
            val hideGlobalStatusBar by remember(this@VideoActivity) {
                SettingsManager.getHideGlobalStatusBar(this@VideoActivity)
            }.collectAsStateWithLifecycle(initialValue = remember(this@VideoActivity) {
                SettingsManager.getHideGlobalStatusBarSync(this@VideoActivity)
            })
            val appOrientationPolicy by remember(this@VideoActivity) {
                SettingsManager.getAppOrientationPolicy(this@VideoActivity)
            }.collectAsStateWithLifecycle(initialValue = remember(this@VideoActivity) {
                SettingsManager.getAppOrientationPolicySync(this@VideoActivity)
            })
            LaunchedEffect(hideGlobalStatusBar) {
                com.android.purebilibili.core.ui.applyGlobalStatusBarPolicy(
                    insetsController = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView),
                    hideGlobalStatusBar = hideGlobalStatusBar,
                )
            }
            val appThemeConfig by remember(this@VideoActivity) {
                SettingsManager.getAppThemeConfig(this@VideoActivity)
            }.collectAsStateWithLifecycle(initialValue = remember { SettingsManager.getInitialAppThemeConfig() })
            val commentDisplaySettings by remember(this@VideoActivity) {
                SettingsManager.getCommentDisplaySettings(this@VideoActivity)
            }.collectAsStateWithLifecycle(initialValue = SettingsManager.CommentDisplaySettings())
            val cardDynamicTintEnabled by remember(this@VideoActivity) {
                SettingsManager.getHomeCardDynamicTintEnabled(this@VideoActivity)
            }.collectAsStateWithLifecycle(initialValue = remember { SettingsManager.getInitialHomeCardDynamicTintEnabled() })
            val cardBackgroundMode by remember(this@VideoActivity) {
                SettingsManager.getHomeCardBackgroundMode(this@VideoActivity)
            }.collectAsStateWithLifecycle(initialValue = remember { SettingsManager.getInitialHomeCardBackgroundMode() })
            val cardFrostedGlassEnabled by remember(this@VideoActivity) {
                SettingsManager.getHomeCardFrostedGlassEnabled(this@VideoActivity)
            }.collectAsStateWithLifecycle(initialValue = remember { SettingsManager.getInitialHomeCardFrostedGlassEnabled() })
            val replyPreviewReactions: com.android.purebilibili.feature.video.viewmodel.ReplyPreviewReactionViewModel =
                androidx.lifecycle.viewmodel.compose.viewModel()
            val replyTranslations: com.android.purebilibili.feature.video.viewmodel.ReplyTranslationViewModel =
                androidx.lifecycle.viewmodel.compose.viewModel()
            val subReplyPreviewLikesEnabled = commentDisplaySettings.subReplyPreviewLikesEnabled
            val commentIpLocationEnabled = commentDisplaySettings.commentIpLocationEnabled
            val commentSexEnabled = commentDisplaySettings.commentSexEnabled
            val commentReplyPreviewVisible = commentDisplaySettings.commentReplyPreviewVisible
            val detailedCommentTimeEnabled = commentDisplaySettings.detailedCommentTimeEnabled
            val commentHideSearchKeywords = commentDisplaySettings.commentHideSearchKeywords
            val commentPictureBadgeEnabled = commentDisplaySettings.commentPictureBadgeEnabled
            val liquidGlassEnabled = appThemeConfig.liquidGlassEnabled
            val uiEntranceAnimationEnabled = appThemeConfig.uiEntranceAnimationEnabled
            val edgeToEdgeSystemBarStyle = com.android.purebilibili.core.ui.resolveEdgeToEdgeSystemBarStyle(
                themePreference.useDarkTheme
            )
            LaunchedEffect(themePreference.useDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = edgeToEdgeSystemBarStyle,
                    navigationBarStyle = edgeToEdgeSystemBarStyle,
                )
            }
            val systemReduceMotion = com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion()
            val themeStateKey = remember(
                themeSettings.uiStyle,
                liquidGlassEnabled,
                themeSettings.themeMode,
                themePreference.useDarkTheme,
                themePreference.useAmoledDarkTheme,
                themeSettings.themeColorIndex,
                themeSettings.md3ColorSource,
                themeSettings.md3CustomColorHex,
                themeSettings.themeRoleOverrides,
                themeSettings.seedPaletteStyle,
                themeSettings.colorStyle,
                themeSettings.colorSpec,
                themeSettings.colorContrast,
            ) {
                listOf(
                    themeSettings.uiStyle,
                    liquidGlassEnabled,
                    themeSettings.themeMode,
                    themePreference.useDarkTheme,
                    themePreference.useAmoledDarkTheme,
                    themeSettings.themeColorIndex,
                    themeSettings.md3ColorSource,
                    themeSettings.md3CustomColorHex,
                    themeSettings.themeRoleOverrides,
                    themeSettings.seedPaletteStyle,
                    themeSettings.colorStyle,
                    themeSettings.colorSpec,
                    themeSettings.colorContrast,
                )
            }
            val paletteTransitionEnabled = uiEntranceAnimationEnabled &&
                themeSettings.themeSwitchTransitionStyle != com.android.purebilibili.core.theme.ThemeSwitchTransitionStyle.NONE
            com.android.purebilibili.core.theme.ThemeSwitchSnapshotHost(
                preferredStyle = themeSettings.themeSwitchTransitionStyle,
                animationsEnabled = uiEntranceAnimationEnabled,
                systemReduceMotion = systemReduceMotion,
                themeStateKey = themeStateKey,
            ) {
            com.android.purebilibili.core.theme.PureBiliBiliTheme(
                uiStyle = themeSettings.uiStyle,
                themeMode = themeSettings.themeMode,
                darkTheme = themePreference.useDarkTheme,
                amoledDarkTheme = themePreference.useAmoledDarkTheme,
                themeColorIndex = themeSettings.themeColorIndex,
                md3ColorSource = themeSettings.md3ColorSource,
                md3CustomColorHex = themeSettings.md3CustomColorHex,
                themeRoleOverrides = themeSettings.themeRoleOverrides,
                wallpaperPaletteOverrides = themeSettings.wallpaperPaletteOverrides,
                seedPaletteStyle = themeSettings.seedPaletteStyle,
                colorStyle = themeSettings.colorStyle,
                colorSpec = themeSettings.colorSpec,
                colorContrast = themeSettings.colorContrast,
                fontSizePreset = themeSettings.appFontSizePreset,
                appFontWeightPreset = themeSettings.appFontWeightPreset,
                appLineHeightPreset = themeSettings.appLineHeightPreset,
                appReadingFontSizePreset = themeSettings.appReadingFontSizePreset,
                appFontFileName = themeSettings.appFontFileName,
                appIconStyle = themeSettings.appIconStyle,
                appLineIconColor = themeSettings.appLineIconColor,
                appListItemStyle = themeSettings.appListItemStyle,
                liquidGlassEnabled = liquidGlassEnabled,
                themeTransitionEnabled = paletteTransitionEnabled,
            ) {
                // 与 MainActivity 对齐：没有这两个 provider 时，overlay 里的每个
                // unifiedBlur 会各起一个 DataStore 收集器，且完全读不到运行时视觉守卫。
                ProvideAppThemeConfig(config = appThemeConfig) {
                ProvideRuntimeVisualGuard(widthSizeClass = windowWidthSizeClass) {
                com.android.purebilibili.core.ui.blur.ProvideUnifiedBlurIntensity {
                ProvideAppTextSelectionHost {
                val frameHostView = androidx.compose.ui.platform.LocalView.current
                val returnCapture = remember(frameHostView) {
                    val token = intent.getStringExtra(SystemVideoCardTransition.EXTRA_SESSION)
                    if (SystemVideoCardTransition.hasNowPlayingReturnHost(token)) {
                        VideoMiniPlayerMotion(lifecycleScope, frameHostView)
                    } else {
                        null
                    }
                }
                DisposableEffect(returnCapture) {
                    windowReturnCapture = returnCapture
                    onDispose {
                        if (windowReturnCapture === returnCapture) windowReturnCapture = null
                    }
                }
                val keyboardShortcutOverrides by com.android.purebilibili.core.store.KeyboardShortcutStore
                    .observe(this@VideoActivity)
                    .collectAsState(initial = com.android.purebilibili.core.store.KeyboardShortcutStore.current)
                CompositionLocalProvider(
                    com.android.purebilibili.core.ui.LocalSystemReduceMotion provides systemReduceMotion,
                    com.android.purebilibili.core.ui.LocalComponentMotionEnabled provides
                        (!systemReduceMotion && uiEntranceAnimationEnabled),
                    LocalVideoWindowReturnCapture provides returnCapture,
                    LocalContentImageDarkTheme provides themePreference.useDarkTheme,
                    LocalContentImageSettings provides contentImages,
                    com.android.purebilibili.core.ui.components.LocalScrollFeedbackPreset provides scrollFeedbackPreset,
                    com.android.purebilibili.core.ui.common.LocalPagerSwipeSensitivity provides pagerSwipeSensitivity,
                    androidx.compose.ui.platform.LocalDensity provides effectiveDensity,
                    com.android.purebilibili.core.theme.LocalDisplayMetricsSnapshot provides displayMetricsSnapshot,
                    com.android.purebilibili.core.ui.components.LocalAppSingleChoicePresentation provides
                        themeSettings.singleChoicePresentation,
                    com.android.purebilibili.core.ui.blur.LocalProgressiveBlurRenderer provides
                        com.android.purebilibili.core.ui.blur.rememberWindowProgressiveBlurRenderer(),
                    // 整卡留给窗口开合；播放器首帧只使用实测封面区域。
                    LocalVideoDetailOpeningSeed provides SystemVideoCardTransition.peekOpeningSeed(
                        intent.getStringExtra(SystemVideoCardTransition.EXTRA_SESSION),
                    ),
                    com.android.purebilibili.feature.settings.LocalSettingsThemeConfiguration provides themeSettings,
                    com.android.purebilibili.core.ui.LocalAppPhosphorDrawableResolver provides
                        com.android.purebilibili.core.ui.resolveGlobalPhosphorDrawableResolver(themeSettings.settingsIconGlyphs),
                    com.android.purebilibili.core.ui.LocalHideGlobalStatusBar provides hideGlobalStatusBar,
                    com.android.purebilibili.core.util.LocalAppOrientationPolicy provides appOrientationPolicy,
                    com.android.purebilibili.feature.video.viewmodel.LocalReplyPreviewReactions provides replyPreviewReactions,
                    com.android.purebilibili.feature.video.viewmodel.LocalReplyTranslation provides replyTranslations,
                    com.android.purebilibili.core.ui.LocalSubReplyPreviewLikesEnabled provides subReplyPreviewLikesEnabled,
                    com.android.purebilibili.core.ui.LocalCommentIpLocationEnabled provides commentIpLocationEnabled,
                    com.android.purebilibili.core.ui.LocalCommentSexEnabled provides commentSexEnabled,
                    com.android.purebilibili.core.ui.LocalCommentReplyPreviewVisible provides commentReplyPreviewVisible,
                    com.android.purebilibili.core.ui.LocalDetailedCommentTimeEnabled provides detailedCommentTimeEnabled,
                    com.android.purebilibili.core.ui.LocalCommentHideSearchKeywords provides commentHideSearchKeywords,
                    com.android.purebilibili.core.ui.LocalCommentPictureBadgeEnabled provides commentPictureBadgeEnabled,
                    com.android.purebilibili.feature.aicu.LocalAicuNavigation provides { uid: Long? ->
                        startActivity(android.content.Intent(this@VideoActivity, com.android.purebilibili.MainActivity::class.java).apply {
                            putExtra(com.android.purebilibili.EXTRA_PENDING_NAVIGATION_ROUTE,
                                com.android.purebilibili.navigation.ScreenRoutes.AicuQuery.createRoute(uid))
                        })
                    },
                    LocalWindowSizeClass provides windowSizeClass,
                    com.android.purebilibili.core.ui.LocalAdaptiveScaffoldHazeFactory provides
                        { userEnabled -> com.android.purebilibili.core.ui.blur.rememberAppScaffoldHazeHandle(userEnabled) },
                    LocalAppWindowAdaptiveInfo provides appWindowAdaptiveInfo,
                    com.android.purebilibili.core.ui.adaptive.LocalKeyboardShortcutOverrides provides keyboardShortcutOverrides,
                    com.android.purebilibili.core.ui.adaptive.LocalMouseTextSelectionHoverTracker provides mouseTextSelectionHoverTracker,
                    com.android.purebilibili.core.ui.LocalHingeSafeOverlayRegions provides
                        com.android.purebilibili.core.ui.adaptive.rememberHingeSafeOverlayRegions(
                            adaptiveInfo = appWindowAdaptiveInfo
                        ),
                    LocalVideoTransitionAdaptiveInfo provides videoTransitionAdaptiveInfo,
                    // 与主导航一致：玻璃态下独立播放窗口的对话框也使用统一玻璃表面渲染。
                    com.android.purebilibili.core.ui.LocalAppPopupSurfaceRenderer provides
                        com.android.purebilibili.core.ui.components.BiliPaiPopupSurfaceRenderer,
                    com.android.purebilibili.feature.home.components.cards.LocalHomeCardDynamicTintEnabled provides
                        cardDynamicTintEnabled,
                    com.android.purebilibili.feature.home.components.cards.LocalHomeCardFixedBlurEnabled provides
                        (cardBackgroundMode == com.android.purebilibili.core.store.HomeCardBackgroundMode.FIXED_BLUR),
                    com.android.purebilibili.feature.home.components.cards.LocalHomeCardFrostedGlassEnabled provides
                        cardFrostedGlassEnabled,
                ) {
                val miniForHandoff = MiniPlayerManager.getInstance(this@VideoActivity)
                LaunchedEffect(
                    playbackWindowActive,
                    miniForHandoff.isActive,
                    miniForHandoff.currentBvid,
                    miniForHandoff.currentCid,
                    miniForHandoff.isLiveMode,
                ) {
                    refreshAndroid17HandoffAvailability()
                }
                val isVideoActivityPip = isInPipMode ||
                    miniForHandoff.shouldKeepPlaybackForPipTransition()
                com.android.purebilibili.core.ui.foldable.FoldableUnfoldEffectHost(
                    adaptiveInfo = appWindowAdaptiveInfo,
                    isPipMode = isVideoActivityPip,
                    isDarkTheme = themePreference.useDarkTheme,
                    liquidGlassEnabled = liquidGlassEnabled,
                ) { foldableRootEffectModifier ->
                // VideoDetailScreen handles its own UI state and player initialization
                // 独立播放窗口同样装配同窗玻璃菜单宿主：玻璃态的播放器菜单不再降级到
                // Miuix 独立窗口弹窗在视频面上空采样 backdrop；关闭玻璃时不提供
                // presenter，原生 Miuix / MD3 菜单路径保持不变。
                com.android.purebilibili.core.ui.popup.AppGlassPopupHost(
                    glassAvailable = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.popupGlassEnabled &&
                        com.android.purebilibili.core.ui.blur.shouldAllowHomeChromeLiquidGlass(
                            android.os.Build.VERSION.SDK_INT,
                        ),
                    tuning = com.android.purebilibili.feature.home.components.LocalLiquidGlassRenderConfig.current.tuning,
                ) {
                com.android.purebilibili.feature.nearby.NearbyHandoffHost(
                    miniPlayer = miniForHandoff,
                    onOpenVideo = { nearby ->
                        if (nearby.isVideo && !nearby.audioOnly) {
                            lifecycleScope.launch {
                                VideoActivityLauncher.open(
                                    this@VideoActivity,
                                    VideoOpenRequest(nearby.bvid, nearby.cid, nearby.cover, resumePositionMs = nearby.positionMs),
                                )
                            }
                        } else {
                            startActivity(Intent(this@VideoActivity, com.android.purebilibili.MainActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                putExtra(
                                    com.android.purebilibili.EXTRA_PENDING_NAVIGATION_ROUTE,
                                    com.android.purebilibili.feature.nearby.NearbyPlaybackBridge.toNavigationRoute(nearby),
                                )
                            })
                            finish()
                        }
                    },
                ) {
                Box(
                    modifier = androidx.compose.ui.Modifier
                        .fillMaxSize()
                        .then(foldableRootEffectModifier)
                ) {
                com.android.purebilibili.navigation.AppNavigation(
                    initialVideoRoute = request.toInitialRoute(),
                    explicitStartupNavigation = isAdjacentWindow,
                    pendingNavigationRoute = pendingAdjacentRoute,
                    onPendingNavigationRouteConsumed = { consumed ->
                        if (pendingAdjacentRoute == consumed) pendingAdjacentRoute = null
                    },
                    onPrivacyAuthenticationRequired = this@VideoActivity::authenticatePrivacyAccess,
                    videoActivityPlaybackActive = playbackWindowActive,
                    onVideoActivityHome = this@VideoActivity::returnHomeFromPlayback,
                    miniPlayerManager = MiniPlayerManager.getInstance(this@VideoActivity),
                    isInPipMode = isVideoActivityPip,
                )
                com.android.purebilibili.feature.plugin.GamepadOverlayHost()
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
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // 会话级重置：独立播放器每次可见都视为新会话，清掉跨会话累积的降级记账；
        // 否则一次偶发掉帧会让后续进入长期停留在 Reduced 档位（「越进越卡」）。
        AppRuntimeVisualGuardTracker.beginSession(runtimeVisualGuardSession)
        val existingJankStats = runtimeJankStats
        if (existingJankStats != null) {
            existingJankStats.isTrackingEnabled = true
        } else {
            runtimeJankStats = runCatching {
                JankStats.createAndTrack(window) { frameData ->
                    PerformanceCapture.onFrame(window.decorView, frameData)
                    AppRuntimeVisualGuardTracker.onFrame(
                        session = runtimeVisualGuardSession,
                        frameData = frameData,
                        nowMs = SystemClock.uptimeMillis(),
                    )
                }
            }.onFailure { throwable ->
                Logger.w(TAG, "无法启动独立播放器性能采样", throwable)
            }.getOrNull()
        }
    }

    override fun onResume() {
        super.onResume()
        com.android.purebilibili.core.input.gamepad.GamepadControlEngine.attachActivity(this)
        playbackWindowActive = true
        refreshAndroid17HandoffAvailability()
        refreshOfficialReturn("on_resume")
        if (!managesPlayback) return
        resumedVideoWindow = java.lang.ref.WeakReference(this)
        val mini = MiniPlayerManager.getInstance(this)
        mini.clearUserLeaveHint()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode) {
            mini.updateSystemPipActive(true)
        } else {
            mini.clearPlaybackRoutePipState()
        }
    }

    override fun onPause() {
        com.android.purebilibili.core.input.gamepad.GamepadControlEngine.detachActivity(this)
        if (managesPlayback) {
            MiniPlayerManager.getInstance(this).prepareForBackgroundTransition()
        }
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) {
            mouseTextSelectionHoverTracker.clear()
        }
        com.android.purebilibili.core.input.gamepad.GamepadControlEngine.onActivityWindowFocusChanged(this, hasFocus)
    }

    private val escapeFallbackDispatcher =
        com.android.purebilibili.core.ui.adaptive.ActivityEscapeFallbackDispatcher()

    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        if (com.android.purebilibili.core.input.gamepad.GamepadControlEngine.handleKeyEvent(event)) {
            return true
        }
        if (event.keyCode == android.view.KeyEvent.KEYCODE_ESCAPE) {
            return escapeFallbackDispatcher.dispatch(
                event = event,
                isSuppressed = com.android.purebilibili.core.store.KeyboardShortcutStore.isCapturingShortcut,
                superDispatch = { super.dispatchKeyEvent(it) },
                onBack = { onBackPressedDispatcher.onBackPressed() },
            )
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(ev: android.view.MotionEvent): Boolean {
        if (com.android.purebilibili.core.input.gamepad.GamepadControlEngine.handleGenericMotionEvent(ev)) {
            return true
        }
        return super.dispatchGenericMotionEvent(ev)
    }

    private val primaryMouseTouchScrollAdapter =
        com.android.purebilibili.core.ui.adaptive.PrimaryMouseTouchScrollAdapter()
    private val mouseTextSelectionHoverTracker =
        com.android.purebilibili.core.ui.adaptive.MouseTextSelectionHoverTracker()

    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean {
        com.android.purebilibili.core.input.gamepad.GamepadControlEngine.observeActivityTouchEvent(ev)
        val focused = currentFocus
        val allowMouseTouchScroll = !isInMultiWindowMode &&
            focused?.onCheckIsTextEditor() != true &&
            focused !is android.webkit.WebView &&
            !mouseTextSelectionHoverTracker.isMouseOverSelectionContainer
        return primaryMouseTouchScrollAdapter.dispatch(
            event = ev,
            allowRewrite = allowMouseTouchScroll,
        ) { super.dispatchTouchEvent(it) }
    }

    override fun onProvideKeyboardShortcuts(
        data: MutableList<android.view.KeyboardShortcutGroup>,
        menu: android.view.Menu?,
        deviceId: Int,
    ) {
        data.addAll(
            com.android.purebilibili.core.ui.adaptive.buildAppKeyboardShortcutGroups(
                context = this,
                overrides = com.android.purebilibili.core.store.KeyboardShortcutStore.current,
                includeAppShortcuts = false,
            )
        )
        super.onProvideKeyboardShortcuts(data, menu, deviceId)
    }

    override fun finish() {
        if (capturingNowPlayingReturn) return
        if (!isFinishing && startNowPlayingWindowReturn()) return
        finishPlaybackWindow()
    }

    internal fun finishCoveredWindowForHome() {
        // 被覆盖的父窗口跳过自己的回卡和小横条接管，前台视频负责当前播放的退场。
        super.finish()
    }

    private fun returnHomeFromPlayback() {
        val inMultiWindow = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInMultiWindowMode
        if (
            com.android.purebilibili.core.ui.adaptive.resolveAdjacentWindowHomeAction(
                isAdjacentWindow = isAdjacentWindow,
                isInMultiWindowMode = inMultiWindow,
            ) == com.android.purebilibili.core.ui.adaptive.AdjacentWindowHomeAction.CLOSE_ADJACENT_WINDOW
        ) {
            finish()
            return
        }
        if (SystemVideoCardTransition.returnsDirectlyToHome(this)) {
            finish()
            return
        }
        discardOfficialCardReturn()
        intent.removeExtra("video_parent_is_video")
        if (!VideoActivityLauncher.returnToExistingHome(this)) {
            Logger.d(TAG, "Home return requires task entry: no live MainActivity in the playback parent chain")
            startActivity(Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(EXTRA_PENDING_NAVIGATION_ROUTE, ScreenRoutes.Home.route)
            })
        }
        finish()
    }

    private fun startNowPlayingWindowReturn(): Boolean {
        if (!usesOfficialCardReturnAtRoot || !officialReturnToSource || !playbackWindowActive ||
            !managesPlayback || isInPipMode || !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) ||
            intent.getBooleanExtra("video_parent_is_video", false)
        ) return false
        val capture = windowReturnCapture ?: return false
        val manager = MiniPlayerManager.getInstance(this)
        val bvid = manager.currentBvid ?: return false
        if (!manager.canPrepareAudioNowPlayingForNavigationExit(bvid)) return false
        val player = manager.player ?: return false
        if (!capture.hasReturnSource(player)) return false
        val landing = SystemVideoCardTransition.createNowPlayingLanding(this, bvid, manager.currentCid)
            ?: return false

        capturingNowPlayingReturn = true
        lifecycleScope.launch {
            try {
                val frame = capture.captureWindowReturn(player, landing)
                val handedOff = frame != null && !isFinishing && playbackWindowActive &&
                    lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
                    manager.player === player && manager.currentBvid == landing.bvid &&
                    manager.currentCid == landing.cid &&
                    SystemVideoCardTransition.handOffToNowPlayingBar(this@VideoActivity, frame) {
                        manager.prepareAudioNowPlayingForNavigationExit(bvid)
                    }
                if (!isFinishing && !isDestroyed) finishPlaybackWindow(handedOff)
            } finally {
                capturingNowPlayingReturn = false
            }
        }
        return true
    }

    private fun finishPlaybackWindow(appOwnsReturn: Boolean = false) {
        val preparingToFinish = !isFinishing
        if (preparingToFinish) {
            refreshOfficialReturn("before_finish", preparingToFinish = true, appOwnsReturn = appOwnsReturn)
            if (appOwnsReturn && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                overrideActivityTransition(android.app.Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
            }
            if (playbackWindowActive && managesPlayback) {
                val manager = MiniPlayerManager.getInstance(this)
                if (
                    com.android.purebilibili.core.ui.adaptive.shouldVideoActivityCleanupPlaybackOnExit(
                        ownedBvid = currentOwnedVideoBvid,
                        managerCurrentBvid = manager.currentBvid,
                        managerIsSamePlayer = manager.player != null,
                        isResumedOwner = true,
                    )
                ) {
                    finishingBvid = manager.currentBvid
                    finishingPlayer = manager.player
                    finishingAudioNowPlayingPrepared = appOwnsReturn
                }
            }
        }
        if (com.android.purebilibili.core.ui.adaptive.shouldFinishAndRemoveAdjacentTask(isAdjacentWindow, isTaskRoot)) {
            finishAndRemoveTask()
        } else {
            super.finish()
        }
        if (preparingToFinish) {
            if (appOwnsReturn && Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                @Suppress("DEPRECATION")
                overridePendingTransition(0, 0)
            }
            SystemVideoCardTransition.afterFinish(this)
        }
    }

    override fun onStop() {
        // 关闭窗口的画面先交给系统，再处理自身播放会话，避免返回前先黑屏。
        finishingBvid?.takeIf { bvid ->
            val manager = MiniPlayerManager.getInstance(this)
            com.android.purebilibili.core.ui.adaptive.shouldVideoActivityCleanupPlaybackOnExit(
                ownedBvid = currentOwnedVideoBvid,
                managerCurrentBvid = bvid,
                managerIsSamePlayer = manager.player === finishingPlayer,
                isResumedOwner = resumedVideoWindow?.get() === this,
            ) && manager.currentBvid == bvid
        }?.let { bvid ->
            val manager = MiniPlayerManager.getInstance(this)
            com.android.purebilibili.core.ui.transition.VideoCardTransitionDiagnostics.measureWork("playback_exit_cleanup") {
                if (intent.getBooleanExtra("video_parent_is_video", false)) {
                    manager.markLeavingByNavigation(expectedBvid = bvid, forceStop = true)
                } else if (finishingAudioNowPlayingPrepared || manager.prepareAudioNowPlayingForNavigationExit(bvid)) {
                    manager.markLeavingByNavigation(expectedBvid = bvid, audioNowPlayingPrepared = true)
                } else if (manager.shouldShowInAppMiniPlayer()) {
                    manager.enterMiniMode()
                } else {
                    manager.markLeavingByNavigation(expectedBvid = bvid)
                }
            }
            finishingBvid = null
        }
        finishingBvid = null
        finishingPlayer = null
        finishingAudioNowPlayingPrepared = false
        AppRuntimeVisualGuardTracker.discardActiveWindow(runtimeVisualGuardSession)
        runtimeJankStats?.isTrackingEnabled = false
        super.onStop()
    }
    
    override fun onDestroy() {
        if (!isChangingConfigurations) {
            VideoActivityLauncher.unregisterAdjacentWindow(this)
            VideoActivityLauncher.releaseParent(this)
            SystemVideoCardTransition.release(intent.getStringExtra(SystemVideoCardTransition.EXTRA_SESSION))
        }
        runtimeJankStats?.isTrackingEnabled = false
        runtimeJankStats = null
        if (Build.VERSION.SDK_INT >= 37 && android17HandoffEnabled) {
            setHandoffEnabled(false, null)
            android17HandoffEnabled = false
        }
        if (resumedVideoWindow?.get() === this) resumedVideoWindow = null
        super.onDestroy()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        refreshOfficialReturn("configuration_changed")
    }

    private fun buildPipParams(): PictureInPictureParams {
        val mini = MiniPlayerManager.getInstance(this)
        return PictureInPictureParams.Builder()
            .setAspectRatio(resolveSafeAndroidPipRational(mini.videoWidth, mini.videoHeight))
            .setActions(buildPipPlaybackRemoteActions(this, mini.player))
            .apply {
                mini.resolvePipSourceBoundsPx()?.let(::setSourceRectHint)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setAutoEnterEnabled(mini.shouldEnterPip() && mini.player?.isPlaying == true)
                    setSeamlessResizeEnabled(true)
                }
            }
            .build()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (!managesPlayback) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode) return
        val mini = MiniPlayerManager.getInstance(this)
        mini.markUserLeaveHint()
        mini.refreshMediaSessionBinding()
        mini.updatePlaybackRoutePipRequest(false)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            !mini.shouldEnterPip() || mini.player?.isPlaying != true
        ) return

        try {
            val params = buildPipParams()
            mini.updatePlaybackRoutePipRequest(true)
            if (!enterPictureInPictureMode(params)) {
                mini.updatePlaybackRoutePipRequest(false)
                Logger.w(TAG, "System rejected PiP entry")
            }
        } catch (error: Exception) {
            mini.updatePlaybackRoutePipRequest(false)
            Logger.e(TAG, "Failed to enter PiP", error)
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipMode = isInPictureInPictureMode
        MiniPlayerManager.getInstance(this).updateSystemPipActive(isInPictureInPictureMode)
        Logger.d(TAG, "PiP mode changed: $isInPictureInPictureMode")
    }

    companion object {
        // 子窗口关闭后，父窗口的 onResume 可能先于子窗口的 onStop。
        // 播放所有权已交还时，旧窗口不能再按相同 bvid 停掉父窗口的播放。
        private var resumedVideoWindow: java.lang.ref.WeakReference<VideoActivity>? = null

        fun start(context: Context, bvid: String, options: android.os.Bundle? = null) {
            val activity = context as ComponentActivity
            val request = VideoOpenRequest(
                bvid = bvid,
                cid = options?.getLong(com.android.purebilibili.feature.video.screen.VIDEO_NAV_TARGET_CID_KEY) ?: 0L,
                coverUrl = options?.getString(com.android.purebilibili.feature.video.screen.VIDEO_NAV_COVER_URL_KEY).orEmpty(),
                fullscreen = com.android.purebilibili.feature.video.screen.resolveVideoNavigationStartInFullscreen(options),
                initialVertical = com.android.purebilibili.feature.video.screen.resolveVideoNavigationIsVertical(options) == true,
            )
            activity.lifecycleScope.launch {
                VideoActivityLauncher.open(activity, request)
            }
        }
    }
}
