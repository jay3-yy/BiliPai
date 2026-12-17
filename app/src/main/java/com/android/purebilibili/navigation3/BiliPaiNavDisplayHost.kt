package com.android.purebilibili.navigation3

import com.android.purebilibili.core.performance.performanceCaptureScroll
import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.activity.compose.LocalActivity
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.toSize
import androidx.navigation3.runtime.NavBackStack
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.android.purebilibili.feature.settings.LocalSettingsContainerOwner
import com.android.purebilibili.feature.settings.LocalSettingsContainerSources
import com.android.purebilibili.feature.settings.SettingsSharedContainerSources
import com.android.purebilibili.feature.settings.screen.settingsHasPersistentPanes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.globalWallpaperAwareBackground
import com.android.purebilibili.feature.home.shouldRenderGlobalHomeWallpaperBackdrop
import com.android.purebilibili.core.store.HomeWallpaperEffectScope
import com.android.purebilibili.core.ui.LocalGlobalWallpaperBackdropVisible
import com.android.purebilibili.core.ui.wallpaper.LocalGlobalWallpaperBackdropSource
import com.android.purebilibili.core.ui.wallpaper.sharedGlobalWallpaperBackground
import com.android.purebilibili.core.ui.LocalSharedTransitionEnabled
import com.android.purebilibili.core.ui.transition.LocalSystemVideoCardCaptureEnabled
import com.android.purebilibili.core.ui.LocalVideoDetailNavigationTransitionScope
import com.android.purebilibili.core.ui.NavigationEntryTransition
import com.android.purebilibili.core.ui.transition.LocalClickToPlayEnabled
import com.android.purebilibili.core.ui.transition.LocalDynamicImagePreviewTextVisible
import com.android.purebilibili.core.ui.transition.LocalDynamicCommentPreviewVisible
import com.android.purebilibili.core.ui.transition.LocalVideoCardSharedElementSourceRoute
import com.android.purebilibili.core.ui.transition.LocalMiuixVideoCardTransitionState
import com.android.purebilibili.core.ui.transition.LocalVideoCardTransitionBackgroundState
import com.android.purebilibili.core.ui.transition.MiuixVideoCardTransitionState
import com.android.purebilibili.core.ui.transition.VideoCardTransitionBackgroundState
import com.android.purebilibili.core.ui.transition.VideoCardTransitionExposure
import com.android.purebilibili.core.ui.transition.LocalVideoCardTransitionClock
import com.android.purebilibili.core.ui.transition.LocalPredictiveBackBackgroundState
import com.android.purebilibili.core.ui.transition.rememberPredictiveBackBackgroundState
import com.android.purebilibili.core.ui.transition.VideoCardTransitionClock
import com.android.purebilibili.core.ui.transition.VideoCardTransitionHostDepthLayer
import com.android.purebilibili.core.ui.transition.rememberVideoCardTransitionSnapshotHandle
import com.android.purebilibili.core.ui.transition.resolveVideoCardTransitionExposure
import com.android.purebilibili.core.ui.transition.resolveVideoCardTransitionMotionTier
import com.android.purebilibili.core.ui.transition.LocalVideoTransitionAdaptiveInfo
import com.android.purebilibili.core.ui.transition.VideoCardMorphSprings
import com.android.purebilibili.core.ui.transition.resolveVideoCardMorphResponseScale
import com.android.purebilibili.core.ui.transition.resolveVideoHeroMotionSpec
import com.android.purebilibili.core.ui.transition.VideoCardTransitionBackgroundPhase
import com.android.purebilibili.core.ui.transition.VideoCardTransitionSettleState
import com.android.purebilibili.core.ui.transition.shouldPublishVideoCardReturnLanding
import com.android.purebilibili.core.ui.transition.VideoCardTransitionDiagnostics
import com.android.purebilibili.core.ui.transition.LocalVideoSharedTransitionSpeedSettings
import com.android.purebilibili.core.ui.transition.LocalNavBackButtonAnchorOwner
import com.android.purebilibili.core.ui.transition.LocalNavBackButtonAnchorRegistry
import com.android.purebilibili.core.ui.transition.LocalNavBackButtonAutoLabel
import com.android.purebilibili.core.ui.transition.LocalNavBackButtonEntryRootRef
import com.android.purebilibili.core.ui.transition.NavBackButtonEntryRootRef
import com.android.purebilibili.core.ui.transition.resolvePredictiveBackGestureBlurProgress
import com.android.purebilibili.core.ui.transition.shouldReleaseHostOwnedDepthLayer
import com.android.purebilibili.core.ui.transition.shouldUseHostOwnedVideoCardTransitionSnapshot
import com.android.purebilibili.core.ui.adaptive.MotionTier
import com.android.purebilibili.core.util.CardPositionManager
import com.android.purebilibili.navigation3.predictiveback.VideoCardBackCompletionPolicy
import com.android.purebilibili.navigation3.predictiveback.BiliPaiPredictiveBackAnimationStyle
import com.android.purebilibili.navigation3.predictiveback.BiliPaiPredictiveBackExitDirection
import com.android.purebilibili.navigation3.predictiveback.MIUIX_PREDICTIVE_BACK_DEFAULT_MAX_PROGRESS_PERCENT
import com.android.purebilibili.navigation3.predictiveback.biliPaiMiuixNavTransition
import com.android.purebilibili.navigation3.predictiveback.miuixVideoCardNavTransition
import com.android.purebilibili.navigation3.predictiveback.MiuixVideoCardContentScale
import com.android.purebilibili.navigation3.predictiveback.resolveMiuixVideoCardContentScaleForSourceLayout
import com.android.purebilibili.navigation3.predictiveback.MiuixVideoCardTransitionProgress
import com.android.purebilibili.navigation3.predictiveback.resolveMiuixVideoCardBackingColor
import com.android.purebilibili.navigation3.predictiveback.shouldUseMiuixPredictiveBackProgress
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import top.yukonga.miuix.kmp.nav.core.NavCornerClipMode
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.LocalNavEntryTransition
import top.yukonga.miuix.kmp.nav.core.LocalNavTransitionScope
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavRole
import top.yukonga.miuix.kmp.nav.transition.NavTransition

internal class BiliPaiProgrammaticBackDispatcher {
    private var callback: (() -> Unit)? = null

    fun register(callback: () -> Unit) {
        this.callback = callback
    }

    fun unregister(callback: () -> Unit) {
        if (this.callback === callback) this.callback = null
    }

    fun dispatch(): Boolean {
        val action = callback ?: return false
        action()
        return true
    }
}

/** 共享容器飞行、预测返回或离场阶段暂缓目标页玻璃/Haze 离屏录制，落稳近全屏后再恢复。 */
internal fun shouldPauseContainerDestinationBackdropRecording(
    ownsContainerPresentation: Boolean,
    isRemoving: Boolean,
    hasActiveGesture: Boolean,
    relativeDepth: Float,
): Boolean = ownsContainerPresentation && (
    isRemoving ||
        hasActiveGesture ||
        (relativeDepth.isFinite() && relativeDepth <= -0.02f)
    )

@Composable
internal fun BiliPaiNavDisplayHost(
    backStack: NavBackStack<BiliPaiNavKey>,
    activeMainHostRoute: String? = null,
    wallpaperEffectScope: HomeWallpaperEffectScope = HomeWallpaperEffectScope.DEFAULT,
    cardTransitionEnabled: Boolean = true,
    videoCardTransitionEnabled: Boolean = cardTransitionEnabled,
    sharedContainerFallbackEnabled: Boolean = false,
    providedNavigationSharedSources: SettingsSharedContainerSources? = null,
    systemVideoCardCaptureEnabled: Boolean = false,
    systemWindowEntry: BiliPaiNavKey? = null,
    videoMiniPlayerDeparture: Boolean = false,
    videoTransitionRealtimeBlurEnabled: Boolean = false,
    isLightBackground: Boolean = false,
    reduceMotion: Boolean = false,
    wrapInSharedTransitionLayout: Boolean = true,
    videoSharedTransitionDurationMillis: Int,
    videoCardClock: VideoCardTransitionClock,
    predictiveBackAnimationStyle: BiliPaiPredictiveBackAnimationStyle =
        BiliPaiPredictiveBackAnimationStyle.MIUIX,
    predictiveBackExitDirection: BiliPaiPredictiveBackExitDirection =
        BiliPaiPredictiveBackExitDirection.ALWAYS_RIGHT,
    miuixTransitionBlurEnabled: Boolean = true,
    miuixPredictiveBackMaxProgressPercent: Int =
        MIUIX_PREDICTIVE_BACK_DEFAULT_MAX_PROGRESS_PERCENT,
    settingsContainerMorphEnabled: Boolean = true,
    sourceMetadata: BiliPaiNavSourceMetadata,
    programmaticBackDispatcher: BiliPaiProgrammaticBackDispatcher,
    preferWholeCardReturn: Boolean = false,
    allowFullScreenSwipeBack: Boolean = true,
    onBack: () -> Unit,
    onInterceptVideoBack: () -> Boolean = { false },
    onOpenCardContainer: (BiliPaiNavKey) -> Unit = { backStack.add(it) },
    onPrepareVideoCardSharedReturn: () -> Boolean = { false },
    onPrepareVideoCardGesture: () -> Unit = {},
    onStartMiniPlayerBackGesture: (() -> Float) -> Boolean = { false },
    onCancelVideoCardGesture: () -> Unit = {},
    pendingRelatedReturnCount: Int = 0,
    relatedReturnRequestId: Long = 0L,
    onRelatedVideoDetailReturned: (Long, Long) -> Boolean = { _, _ -> false },
    videoSourceGeneration: Long = 0L,
    isTopEntryNavigationSettled: Boolean = false,
    forceCardTransitionResetSignal: Int = 0,
    modifier: Modifier = Modifier,
    content: @Composable (BiliPaiNavKey) -> Unit,
) = BoxWithConstraints(modifier = modifier) {
    val context = LocalContext.current
    val stackSnapshot = backStack.toList()
    val fullScreenSwipeBackEnabled by remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getFullScreenSwipeBackEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    val videoFreeDragReturnEnabled by remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getVideoFreeDragReturnEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    val predictiveGestureEnabled = com.android.purebilibili.core.ui.LocalPredictiveBackGestureEnabled.current
    val settingsPersistentPanes = settingsHasPersistentPanes()
    val density = LocalDensity.current.density
    val hostView = LocalView.current
    val hostActivity = LocalActivity.current
    val videoTransitionAdaptiveInfo = LocalVideoTransitionAdaptiveInfo.current
    var hostWindowCornerRadii by remember { mutableStateOf<WindowCornerRadii?>(null) }
    val hostBounds = if (constraints.hasBoundedWidth && constraints.hasBoundedHeight) {
        Rect(0f, 0f, constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
    } else null
    val speedSettings = LocalVideoSharedTransitionSpeedSettings.current
    // Resolve geometry once in host-local px. Never independently retime individual layers.
    val heroMotion = remember(
        sourceMetadata.sourceBounds,
        hostBounds,
        density,
        videoSharedTransitionDurationMillis,
        reduceMotion,
        videoTransitionAdaptiveInfo,
        speedSettings.motionConfig,
    ) {
        resolveVideoHeroMotionSpec(
            baseDurationMillis = videoSharedTransitionDurationMillis,
            sourceBounds = sourceMetadata.sourceBounds,
            targetBounds = hostBounds,
            density = density,
            reducedMotion = reduceMotion,
            adaptiveInfo = videoTransitionAdaptiveInfo,
            motionConfig = speedSettings.motionConfig,
        )
    }
    val videoCardMorphSprings = remember(heroMotion) {
        VideoCardMorphSprings.forHeroMotionSpec(heroMotion)
    }
    val latestVideoCardMorphSprings by rememberUpdatedState(videoCardMorphSprings)
    val application = context.applicationContext as Application
    val visualGuard = com.android.purebilibili.core.ui.performance.LocalRuntimeVisualGuard.current
    val navBackButtonMorphRegistry = remember(hostView) { NavBackButtonMorphRegistry(hostView) }
    val liquidGlassEnabledState = rememberUpdatedState(
        com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled,
    )
    val lowBlurBudgetState = com.android.purebilibili.core.ui.blur.LocalAppLowBlurBudgetForced.current
    val reducedMotionState = rememberUpdatedState(reduceMotion)
    val videoFreeDragReturnEnabledState = rememberUpdatedState(videoFreeDragReturnEnabled)
    val componentMotionEnabledState = rememberUpdatedState(
        com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current,
    )
    // 在图层阶段读取运行时预算，降级不重建整棵导航树；玻璃与原生路径共用此保护。
    val navBlurMotionTierProvider = remember(visualGuard) {
        {
            val decision = visualGuard.value
            if (decision.forceLowBlurBudget) MotionTier.Reduced else decision.effectiveMotionTier
        }
    }
    val diagnosticConfiguration by rememberUpdatedState(
        "preset=${speedSettings.motionConfig.preset.storageValue} " +
            "curve=${speedSettings.motionConfig.curve.storageValue} " +
            "duration=${speedSettings.motionConfig.durationMillis} " +
            "return_ratio=${speedSettings.motionConfig.returnDurationRatio} " +
            "realtime_blur=$videoTransitionRealtimeBlurEnabled " +
            "predictive_style=$predictiveBackAnimationStyle reduced_motion=$reduceMotion",
    )
    val cardTiming = remember(speedSettings.motionConfig, videoSharedTransitionDurationMillis) {
        com.android.purebilibili.core.ui.transition.CardMotionTiming(
            speedSettings.motionConfig, videoSharedTransitionDurationMillis,
        )
    }
    val latestBackStack by rememberUpdatedState(backStack)
    val settingsContainerEnabled = settingsContainerMorphEnabled &&
        !settingsPersistentPanes && !reduceMotion
    // 重新开启后只使用新点击登记的来源，已在栈中的页面不会恢复旧的共享边界。
    val settingsContainerSources = remember(settingsContainerEnabled) { SettingsSharedContainerSources() }
    // 颜色按当前主题读取，不能以调色动画的每一帧重建容器转场。
    val settingsContainerPageColor = rememberUpdatedState(AppSurfaceTokens.groupedListContainer())
    val settingsContainerSnapshot = settingsContainerSources.sources.toMap()
    val availableSettingsContainerTransitions = remember(
        settingsContainerSnapshot, videoTransitionRealtimeBlurEnabled, navBlurMotionTierProvider,
        stackSnapshot, cardTiming,
    ) {
        settingsContainerSnapshot.mapValues { (target, source) ->
            SettingsSharedContainerTransition(
                origin = source,
                destinationZIndex = stackSnapshot.indexOf(target).toFloat(),
                pageColor = { settingsContainerPageColor.value },
                realtimeBlurEnabled = videoTransitionRealtimeBlurEnabled,
                blurMotionTier = navBlurMotionTierProvider,
                cardTiming = cardTiming,
                returning = { target !in latestBackStack },
            )
        }
    }
    val settingsContainerTransitions = if (!settingsContainerEnabled) emptyMap() else
        availableSettingsContainerTransitions.filterKeys { target ->
            isSettingsContainerBoundary(
                enabled = settingsContainerEnabled,
                backStack = stackSnapshot,
                target = target,
                owner = settingsContainerSnapshot[target]?.owner,
            )
        }
    LaunchedEffect(backStack, settingsContainerSources) {
        // 离场 entry 保留自己的转场对象；返回动画结束后立即清除来源。
        // 必须在 snapshotFlow 内读取实时 backStack，避免新点击写入 sources 时被旧 activeKeys 抢跑误删。
        snapshotFlow {
            val activeKeys = backStack.toSet()
            settingsContainerSources.sources.entries
                .filter { (target, origin) -> target !in activeKeys && origin.sharedBounds == null }
                .map { it.key }
        }.collect { staleKeys ->
            for (target in staleKeys) {
                val origin = settingsContainerSources.sources[target] ?: continue
                if (target in backStack || origin.sharedBounds != null) continue
                settingsContainerSources.sources.remove(target)
                if (origin.captureGeneration > 0 && origin !in settingsContainerSources.sources.values) {
                    origin.discardPendingCapture()
                }
            }
        }
    }
    val navigationSharedEnabled = sharedContainerFallbackEnabled && !reduceMotion &&
        com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current
    // 列表卡片被底栏/顶栏部分遮挡时，sharedBounds 仍按完整未裁切尺寸抬入 Overlay 展开。
    val navigationSharedSources = providedNavigationSharedSources ?: remember(navigationSharedEnabled) {
        SettingsSharedContainerSources(allowPartial = true)
    }
    val chatSpaceEnabled = !settingsPersistentPanes &&
        (settingsContainerMorphEnabled || sharedContainerFallbackEnabled) &&
        !reduceMotion && com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current
    val chatSpaceSources = remember(chatSpaceEnabled) {
        SettingsSharedContainerSources(allowPartial = true)
    }
    val chatSpaceSnapshot = chatSpaceSources.sources.toMap()
    val navigationSharedSnapshot = navigationSharedSources.sources.toMap()
    val navigationContainerTransitions = remember(
        navigationSharedEnabled, navigationSharedSnapshot, stackSnapshot,
        settingsPersistentPanes, activeMainHostRoute, videoTransitionRealtimeBlurEnabled,
        navBlurMotionTierProvider, cardTiming, heroMotion, videoFreeDragReturnEnabled, reduceMotion,
    ) {
        if (!navigationSharedEnabled) emptyMap() else
            navigationSharedSnapshot.filter { (target, origin) ->
                isSettingsContainerBoundary(true, stackSnapshot, target, origin.owner) &&
                    !isSettingsPaneNavigation(settingsPersistentPanes, origin.owner, target, activeMainHostRoute)
            }.mapValues { (target, origin) ->
                SettingsSharedContainerTransition(
                    origin = origin,
                    destinationZIndex = stackSnapshot.indexOf(target).toFloat(),
                    pageColor = { settingsContainerPageColor.value },
                    realtimeBlurEnabled = videoTransitionRealtimeBlurEnabled,
                    blurMotionTier = navBlurMotionTierProvider,
                    navigationControlFallback = true,
                    freeDragPreview = (target is BiliPaiNavKey.VideoDetail ||
                        target is BiliPaiNavKey.Live ||
                        target is BiliPaiNavKey.BangumiPlayer) &&
                        videoFreeDragReturnEnabled && !reduceMotion,
                    cardTiming = cardTiming,
                    videoHeroMotionSpec = heroMotion,
                    returning = { target !in latestBackStack },
                )
            }
    }
    val availableChatSpaceTransitions: Map<BiliPaiNavKey, ChatSpaceTransition> = remember(
        chatSpaceEnabled,
        chatSpaceSnapshot,
        cardTiming,
    ) {
        if (!chatSpaceEnabled) emptyMap() else
            chatSpaceSnapshot.mapNotNull { (target, origin) ->
                val peer = origin.sourceIdentity as? ChatSpaceSource ?: return@mapNotNull null
                if (target !is BiliPaiNavKey.Space || target.mid != peer.mid) return@mapNotNull null
                target to ChatSpaceTransition(
                    peer = peer,
                    origin = origin,
                    sources = chatSpaceSources,
                    cardTiming = cardTiming,
                ) {
                    target !in latestBackStack
                }
            }.toMap()
    }
    val chatSpaceTransitions: Map<BiliPaiNavKey, ChatSpaceTransition> =
        if (!chatSpaceEnabled) emptyMap() else
            availableChatSpaceTransitions.filterKeys { target ->
                isSettingsContainerBoundary(
                    enabled = true,
                    backStack = stackSnapshot,
                    target = target,
                    owner = chatSpaceSnapshot[target]?.owner,
                )
            }
    LaunchedEffect(backStack, chatSpaceSources) {
        snapshotFlow {
            val activeKeys = backStack.toSet()
            chatSpaceSources.sources.entries
                .filter { (target, _) -> target !in activeKeys }
                .map { it.key }
        }.collect { staleKeys ->
            for (target in staleKeys) {
                if (target !in backStack) {
                    chatSpaceSources.sources.remove(target)
                }
            }
        }
    }
    val allNavigationContainerTransitions: Map<BiliPaiNavKey, NavTransition> =
        navigationContainerTransitions + chatSpaceTransitions
    LaunchedEffect(backStack, navigationSharedSources) {
        // 离场返回期间保留仍在参与 sharedBounds 的 origin，返回卸载后立即清理。
        // 必须在 snapshotFlow 内读取实时 backStack，避免新点击写入 sources 时被旧 activeKeys 抢跑误删导致退化侧滑。
        snapshotFlow {
            val activeKeys = backStack.toSet()
            navigationSharedSources.sources.entries
                .filter { (target, origin) -> target !in activeKeys && origin.sharedBounds == null }
                .map { it.key }
        }.collect { staleKeys ->
            for (target in staleKeys) {
                val sources = navigationSharedSources.sources
                val origin = sources[target] ?: continue
                if (target in backStack || origin.sharedBounds != null) continue
                sources.remove(target)
                // 快速返回时目标可能从未挂载，不能依赖目的地的 onDispose 回收预录图层。
                if (origin.captureGeneration > 0 && origin !in sources.values) {
                    origin.discardPendingCapture()
                }
            }
        }
    }
    val liveContainerSources = remember { com.android.purebilibili.feature.settings.SettingsContainerSources() }
    val liveContainerEnabled = cardTransitionEnabled && !reduceMotion &&
        com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current
    val liveContainerSnapshot = liveContainerSources.sources.toMap()
    val liveContainerPageColor = rememberUpdatedState(
        com.android.purebilibili.feature.live.resolveLiveBiliPaiRoomColorTokens().baseBackgroundColor,
    )
    val webContainerPageColor = rememberUpdatedState(androidx.compose.material3.MaterialTheme.colorScheme.surface)
    val articleContainerPageColor = rememberUpdatedState(androidx.compose.material3.MaterialTheme.colorScheme.background)
    val liveContainerIsLightBackground = rememberUpdatedState(isLightBackground)
    val availableLiveContainerTransitions = remember(
        liveContainerSnapshot, videoSharedTransitionDurationMillis,
        videoTransitionRealtimeBlurEnabled, navBlurMotionTierProvider,
        videoTransitionAdaptiveInfo, hostBounds, density, cardTiming,
        videoFreeDragReturnEnabled, reduceMotion,
    ) {
        liveContainerSnapshot.mapValues { (target, source) ->
            val articleTarget = target is BiliPaiNavKey.ArticleDetail || target is BiliPaiNavKey.DynamicDetail
            val bangumiPlayerTarget = target is BiliPaiNavKey.BangumiPlayer
            val generalContainer = target is BiliPaiNavKey.Web || target is BiliPaiNavKey.Space || target is BiliPaiNavKey.BangumiDetail
            val containerResponseScale = resolveVideoCardMorphResponseScale(
                adaptiveInfo = videoTransitionAdaptiveInfo,
                sourceBounds = source.bounds,
                targetBounds = hostBounds,
                density = density,
                largeScreenScalingEnabled = speedSettings.motionConfig.largeScreenDurationScalingEnabled,
            )
            SettingsContainerTransition(
                source = source,
                pageColor = { when {
                    target is BiliPaiNavKey.BangumiPlayer -> androidx.compose.ui.graphics.Color.Black
                    articleTarget -> articleContainerPageColor.value
                    generalContainer -> webContainerPageColor.value
                    else -> liveContainerPageColor.value
                } },
                durationMillis = if (generalContainer) SETTINGS_CONTAINER_DURATION_MILLIS
                    else videoSharedTransitionDurationMillis.coerceAtLeast(1),
                // 专栏、动态、番剧播放与直播复用冻结降采样两档静态模糊，避免对实时列表逐帧全分辨率模糊。
                videoCardMotionEnabled = articleTarget || bangumiPlayerTarget,
                customTiming = cardTiming.takeIf { it.hasCustomTiming && !articleTarget && !bangumiPlayerTarget },
                cardBackgroundEffectsEnabled = articleTarget || bangumiPlayerTarget ||
                    target is BiliPaiNavKey.Live || target is BiliPaiNavKey.LiveAreaDetail,
                useSharedSnapshotBlur = articleTarget || bangumiPlayerTarget ||
                    target is BiliPaiNavKey.Live || target is BiliPaiNavKey.LiveAreaDetail,
                realtimeBlurEnabled = videoTransitionRealtimeBlurEnabled,
                isLightBackground = { liveContainerIsLightBackground.value },
                blurMotionTierProvider = navBlurMotionTierProvider,
                springResponseScale = containerResponseScale,
                motionConfig = speedSettings.motionConfig,
                windowCornerRadiiProvider = { hostWindowCornerRadii ?: WindowCornerRadii() },
                adaptiveInfo = videoTransitionAdaptiveInfo,
                freeDragEnabled = (target is BiliPaiNavKey.Live || target is BiliPaiNavKey.BangumiPlayer) &&
                    videoFreeDragReturnEnabled && !reduceMotion,
            )
        }
    }
    val liveContainerTransitions = if (!liveContainerEnabled) emptyMap() else
        availableLiveContainerTransitions.filterKeys { target ->
            (target is BiliPaiNavKey.BangumiPlayer || target is BiliPaiNavKey.Live || target is BiliPaiNavKey.LiveAreaDetail || target is BiliPaiNavKey.ArticleDetail || target is BiliPaiNavKey.DynamicDetail || target is BiliPaiNavKey.Web || target is BiliPaiNavKey.Space || target is BiliPaiNavKey.BangumiDetail) && isSettingsContainerBoundary(
                enabled = true,
                backStack = stackSnapshot,
                target = target,
                owner = liveContainerSnapshot[target]?.owner,
            )
        }
    LaunchedEffect(backStack, liveContainerSources) {
        snapshotFlow {
            val activeKeys = backStack.toSet()
            liveContainerSources.sources.entries
                .filter { (target, source) -> target !in activeKeys && !source.returnInFlight() }
                .map { it.key }
        }.collect { staleKeys ->
            for (target in staleKeys) {
                val source = liveContainerSources.sources[target] ?: continue
                if (target !in backStack && !source.returnInFlight()) {
                    liveContainerSources.sources.remove(target)
                }
            }
        }
    }
    val currentKey = stackSnapshot.lastOrNull()
    val performanceWindow = LocalView.current.rootView
    val performanceDestination = remember(currentKey, activeMainHostRoute.takeIf { currentKey == BiliPaiNavKey.MainHost }) { Any() }
    SideEffect {
        com.android.purebilibili.core.performance.PerformanceCapture.setPage(
            performanceWindow,
            if (currentKey == BiliPaiNavKey.MainHost) activeMainHostRoute else currentKey?.toLegacyRoute(),
            performanceDestination,
        )
    }
    val latestOnBack by rememberUpdatedState(onBack)
    val latestInterceptVideoBack by rememberUpdatedState(onInterceptVideoBack)
    val latestPrepareReturn by rememberUpdatedState(onPrepareVideoCardSharedReturn)
    val latestPrepareGesture by rememberUpdatedState(onPrepareVideoCardGesture)
    val latestRelatedReturn by rememberUpdatedState(onRelatedVideoDetailReturned)
    val latestPreferWholeCardReturn by rememberUpdatedState(preferWholeCardReturn)
    val videoDetailOwnedBySharedContainer = navigationSharedEnabled && (
        stackSnapshot.any { it is BiliPaiNavKey.VideoDetail && it in navigationContainerTransitions } ||
            navigationSharedSnapshot.any { (target, origin) ->
                target is BiliPaiNavKey.VideoDetail && origin.sharedBounds != null
            }
        )
    val cardMorphMode = if (videoDetailOwnedBySharedContainer) {
        BiliPaiVideoCardMorphMode.NONE
    } else {
        resolveBiliPaiVideoCardMorphMode(
            cardTransitionEnabled = videoCardTransitionEnabled,
            reduceMotion = reduceMotion,
            sourceRoute = sourceMetadata.sourceRoute,
            hasUsableSourceBounds = isVideoCardSourceBoundsUsableInHost(
                sourceBounds = sourceMetadata.sourceBounds,
                hostBounds = hostBounds,
            ),
        )
    }
    val cardMorphAvailable = cardMorphMode != BiliPaiVideoCardMorphMode.NONE
    var relatedReturnTransitionObserved by remember(videoSourceGeneration) { mutableStateOf(false) }
    val style = if (reduceMotion) {
        // NONE 仅关闭预测跟手，仍有普通侧滑；减少动态效果使用真正的零时长过渡。
        BiliPaiPredictiveBackAnimationStyle.NO_TRANSITION
    } else {
        predictiveBackAnimationStyle
    }
    // NONE 仍播放普通页面返回；只有零时长过渡无需等待导航暴露阶段。
    val videoReturnAnimated = cardMorphAvailable || style != BiliPaiPredictiveBackAnimationStyle.NO_TRANSITION
    val performBack = remember(
        backStack,
        cardMorphAvailable,
        sourceMetadata.sourceRoute,
    ) {
        back@{
            val leavingKey = backStack.lastOrNull()
            if (leavingKey is BiliPaiNavKey.VideoDetail) {
                if (latestInterceptVideoBack()) return@back
                VideoCardTransitionDiagnostics.measureWork("return_prepare") { latestPrepareReturn() }
                if (cardMorphAvailable) {
                    videoCardClock.beginReturning(sourceMetadata.sourceRoute, videoCardClock.depthProgress())
                }
            }
            latestOnBack()
        }
    }

    DisposableEffect(programmaticBackDispatcher, performBack) {
        programmaticBackDispatcher.register(performBack)
        onDispose { programmaticBackDispatcher.unregister(performBack) }
    }

    val globalTransition = remember(
        style,
        predictiveBackExitDirection,
        isLightBackground,
        miuixTransitionBlurEnabled,
        miuixPredictiveBackMaxProgressPercent,
        navBlurMotionTierProvider,
    ) {
        biliPaiMiuixNavTransition(
            animation = style,
            exitDirection = predictiveBackExitDirection,
            isLightBackground = isLightBackground,
            miuixTransitionBlurEnabled = miuixTransitionBlurEnabled,
            miuixPredictiveBackMaxProgressPercent =
                miuixPredictiveBackMaxProgressPercent,
            blurMotionTierProvider = navBlurMotionTierProvider,
        )
    }
    val predictiveBackExcludedTransition = remember(
        globalTransition,
        style,
        predictiveBackExitDirection,
        isLightBackground,
        miuixTransitionBlurEnabled,
        navBlurMotionTierProvider,
    ) {
        if (shouldUseMiuixPredictiveBackProgress(style, enabled = true)) {
            biliPaiMiuixNavTransition(
                animation = BiliPaiPredictiveBackAnimationStyle.MIUIX,
                exitDirection = predictiveBackExitDirection,
                isLightBackground = isLightBackground,
                miuixTransitionBlurEnabled = miuixTransitionBlurEnabled,
                miuixPredictiveBackProgressEnabled = false,
                blurMotionTierProvider = navBlurMotionTierProvider,
            )
        } else {
            globalTransition
        }
    }
    // A restored parent session must not keep the departed child's scope at depth -1.
    val motionDurationScale = androidx.compose.runtime.rememberCoroutineScope()
        .coroutineContext[androidx.compose.ui.MotionDurationScale]
    val videoCardTransitionProgress = remember(sourceMetadata.sourceKey, videoSourceGeneration, motionDurationScale) {
        MiuixVideoCardTransitionProgress(
            durationScaleProvider = { motionDurationScale?.scaleFactor ?: 1f },
            springSetProvider = { latestVideoCardMorphSprings },
        )
    }
    // 卡片形变开启时优先使用专属过渡，缺少来源时使用固定回退；关闭后使用当前页面过渡。
    val videoFallbackTransition = resolveVideoCardFallbackTransition(
        cardTransitionEnabled = videoCardTransitionEnabled,
        animationStyle = style,
        globalTransition = globalTransition,
        cardEnabledFallback = if (reduceMotion) globalTransition else
            top.yukonga.miuix.kmp.nav.transition.NavTransitions.MiuixDefault,
    )
    val observedVideoFallbackTransition = remember(
        videoFallbackTransition,
        videoCardTransitionProgress,
    ) {
        videoCardTransitionProgress.observe(videoFallbackTransition)
    }
    val returningProvider = remember(videoCardClock) {
        { videoCardClock.phase != VideoCardTransitionBackgroundPhase.OPENING }
    }
    val videoCardContentScale = resolveMiuixVideoCardContentScaleForSourceLayout(
        sourceLayout = sourceMetadata.sourceLayout,
        fullscreen = false,
    )
    val navCornerRadius = rememberDeviceCornerRadius(defaultRadius = 0.dp)
    // 设备未上报圆角时保留方角，与透明窗口及系统窗口的实际边界一致。
    val effectiveDeviceCornerDp = navCornerRadius
    val sourceCoverCornerDp = sourceMetadata.sourceChromeSnapshot?.coverPresentation?.cornerRadiusDp
    val useFullscreenVideoSwitchTransition =
        com.android.purebilibili.navigation3.predictiveback.shouldUseFullscreenVideoSwitchTransition(
            targetKey = stackSnapshot.lastOrNull(),
            cardMorphAvailable = cardMorphAvailable,
        )
    val videoCardTransition = remember(
        videoMiniPlayerDeparture,
        cardMorphAvailable,
        useFullscreenVideoSwitchTransition,
        reduceMotion,
        sourceMetadata.sourceBounds,
        sourceMetadata.sourceCornerDp,
        sourceMetadata.sourceLayout,
        videoSharedTransitionDurationMillis,
        heroMotion,
        videoCardTransitionProgress,
        observedVideoFallbackTransition,
        videoCardContentScale,
        effectiveDeviceCornerDp,
        sourceCoverCornerDp,
    ) {
        if (videoMiniPlayerDeparture) {
            com.android.purebilibili.navigation3.predictiveback.pagePresetNavTransition(
                BiliPaiPredictiveBackAnimationStyle.FADE_IN,
            )
        } else if (cardMorphAvailable) {
            miuixVideoCardNavTransition(
                sourceBounds = sourceMetadata.sourceBounds,
                sourceCornerDp = sourceMetadata.sourceCornerDp,
                durationMillis = videoSharedTransitionDurationMillis,
                fallback = observedVideoFallbackTransition,
                progress = videoCardTransitionProgress,
                contentScale = videoCardContentScale,
                heroMotionSpec = heroMotion,
                returningProvider = returningProvider,
                deviceCornerDp = effectiveDeviceCornerDp,
                sourceLayout = sourceMetadata.sourceLayout,
                sourceCoverCornerDp = sourceCoverCornerDp,
                windowCornerRadiiProvider = { hostWindowCornerRadii },
            )
        } else if (useFullscreenVideoSwitchTransition) {
            videoCardTransitionProgress.observe(
                com.android.purebilibili.navigation3.predictiveback.fullscreenVideoSwitchNavTransition(
                    reduceMotion = reduceMotion,
                )
            )
        } else {
            observedVideoFallbackTransition
        }
    }
    val fullscreenVideoCardTransition = remember(
        videoMiniPlayerDeparture,
        cardMorphAvailable,
        sourceMetadata.sourceBounds,
        sourceMetadata.sourceCornerDp,
        sourceMetadata.sourceLayout,
        videoSharedTransitionDurationMillis,
        heroMotion,
        videoCardTransitionProgress,
        observedVideoFallbackTransition,
        effectiveDeviceCornerDp,
        sourceCoverCornerDp,
    ) {
        if (videoMiniPlayerDeparture) {
            com.android.purebilibili.navigation3.predictiveback.pagePresetNavTransition(
                BiliPaiPredictiveBackAnimationStyle.FADE_IN,
            )
        } else if (cardMorphAvailable) {
            miuixVideoCardNavTransition(
                sourceBounds = sourceMetadata.sourceBounds,
                sourceCornerDp = sourceMetadata.sourceCornerDp,
                durationMillis = videoSharedTransitionDurationMillis,
                fallback = observedVideoFallbackTransition,
                progress = videoCardTransitionProgress,
                contentScale = MiuixVideoCardContentScale.CropCenter,
                heroMotionSpec = heroMotion,
                returningProvider = returningProvider,
                deviceCornerDp = effectiveDeviceCornerDp,
                sourceLayout = sourceMetadata.sourceLayout,
                sourceCoverCornerDp = sourceCoverCornerDp,
                windowCornerRadiiProvider = { hostWindowCornerRadii },
            )
        } else {
            observedVideoFallbackTransition
        }
    }

    DisposableEffect(cardMorphAvailable, videoCardClock, videoCardTransitionProgress) {
        videoCardClock.bindNavigationDriver(
            if (cardMorphAvailable) ({ videoCardTransitionProgress.effectsDepthOrNull() }) else null,
            if (cardMorphAvailable) ({ videoCardTransitionProgress.maskDepthOrNull() }) else null,
        )
        onDispose { videoCardClock.bindNavigationDriver(null) }
    }
    // 卡片转场唯一逐帧驱动：详情 entry 的 transformEntry 会在同一帧挂多层 graphicsLayer，
    // 每层都读 visualDepth 且该函数会推进状态机。这里每帧只在这里打一次帧序号，
    // 让同帧内的重复读取走帧内记忆（见 MiuixVideoCardTransitionProgress.visualDepthMemoized），
    // 避免状态机同帧被推进多次。
    //
    // 只在**会动**的相位打拍：OPENING / RETURNING 才有逐帧插值。HELD 是稳态（用户正在看
    // 详情），此时不持有帧回调，避免长时间播放期间空转。帧序号跨帧单调递增，因此每次进入
    // 活动相位都从新序号开始，不会命中上一段的缓存。
    // 落位冲量是否已在本轮返回里发布过：morph 末段提前发布一次后，
    // Idle 收尾与兜底路径不再重发，避免替换事件把压缩弹簧重置回起点。
    val landingPublishedForReturn = remember { mutableStateOf(false) }
    val latestLandingSourceKey by rememberUpdatedState(sourceMetadata.sourceKey)
    val latestLandingSourceLayout by rememberUpdatedState(sourceMetadata.sourceLayout)
    val hostVisualActive = com.android.purebilibili.core.ui.rememberVisualWorkActive()
    LaunchedEffect(cardMorphAvailable, videoCardTransitionProgress, videoCardClock, hostVisualActive) {
        if (!cardMorphAvailable || !hostVisualActive) return@LaunchedEffect
        snapshotFlow {
            when (videoCardClock.phase) {
                VideoCardTransitionBackgroundPhase.OPENING,
                VideoCardTransitionBackgroundPhase.RETURNING,
                -> true
                // HELD 稳态一般不需要逐帧，但预测返回手势/取消恢复期间仍会逐帧变化，
                // 此时也要打拍，才能让同帧多层读走同一份采样。
                else -> videoCardTransitionProgress.isGestureInProgress() ||
                    videoCardClock.gestureRestoreInProgress
            }
        }.collectLatest { active ->
            if (!active) {
                landingPublishedForReturn.value = false
                return@collectLatest
            }
            while (true) {
                withFrameNanos {
                    // 苹果式单弹簧连续落位：由卡片自身弹簧平滑收束入槽，不在落位后再发布二次补回弹。
                    videoCardTransitionProgress.advanceTransitionFrame()
                }
            }
        }
    }
    var previousStack by remember { mutableStateOf(stackSnapshot) }
    LaunchedEffect(stackSnapshot, cardMorphAvailable) {
        val previous = previousStack
        previousStack = stackSnapshot
        if (!cardMorphAvailable) {
            videoCardClock.snapClearAndIdle()
            if (!stackSnapshot.any { it is BiliPaiNavKey.VideoDetail }) {
                CardPositionManager.clearNativeVideoCardLayers()
            }
            return@LaunchedEffect
        }
        val previousTop = previous.lastOrNull()
        val openedCardDestination = isCardMorphDestinationNavKey(currentKey) &&
            stackSnapshot.size > previous.size
        val returnedFromCardDestination = isCardMorphDestinationNavKey(previousTop) &&
            stackSnapshot.size < previous.size
        when {
            openedCardDestination -> {
                videoCardClock.beginOpeningIfNeeded(sourceMetadata.sourceRoute)
            }
            returnedFromCardDestination -> {
                videoCardClock.beginReturning(sourceMetadata.sourceRoute,
                    startDepth = videoCardClock.depthProgress())
            }
        }
    }
    LaunchedEffect(
        cardMorphAvailable,
        videoCardTransitionProgress,
        heroMotion,
        sourceMetadata.sourceKey,
        currentKey,
    ) {
        if (!cardMorphAvailable) return@LaunchedEffect
        fun finishCardReturn() {
            landingPublishedForReturn.value = false
            videoCardClock.followNavigationDriver(VideoCardTransitionSettleState.Idle)
            videoCardTransitionProgress.clear()
        }
        // Coarse states only: no frame-rate composition reads or competing fallback jobs.
        snapshotFlow { videoCardTransitionProgress.settleStateOrNull() }.collect { state ->
            if (state == null) {
                if (isCardMorphDestinationNavKey(currentKey)) return@collect
                if (videoCardClock.phase == VideoCardTransitionBackgroundPhase.IDLE) return@collect
                // A pop can dispose its final transition scope without a last Idle transform.
                // Give NavDisplay one frame to bind any outgoing scope, then release a retained
                // HELD/RETURNING phase once the card destination is no longer on top.
                withFrameNanos { }
                if (
                    videoCardTransitionProgress.settleStateOrNull() == null &&
                    !isCardMorphDestinationNavKey(currentKey)
                ) {
                    finishCardReturn()
                }
                return@collect
            }
            if (state == VideoCardTransitionSettleState.Idle) {
                // LiveNavTransitionScope reads the shared navigation presentation even after
                // its video entry leaves. Release it before another route reuses that driver.
                finishCardReturn()
            } else {
                videoCardClock.followNavigationDriver(state, videoCardTransitionProgress.releaseVelocity())
            }
            VideoCardTransitionDiagnostics.onMotionPhase(
                state, heroMotion, sourceMetadata.sourceLayout, diagnosticConfiguration,
            )
        }
    }
    val stackHasCardMorphDestination = hasCardMorphDestination(stackSnapshot)
    val cardTransitionProgressSettle = videoCardTransitionProgress.settleStateOrNull()
    val cardTransitionGestureActive = videoCardTransitionProgress.isGestureInProgress()
    val cardTransitionDriverIdle =
        videoCardClock.phase == VideoCardTransitionBackgroundPhase.IDLE &&
            cardTransitionProgressSettle == null &&
            videoCardClock.settleState == VideoCardTransitionSettleState.Idle
    // Plan A: Reconcile from current state when no card morph destination remains on the stack
    // and the host navigation has already settled, catching dropped NavDisplay Idle transforms.
    LaunchedEffect(
        cardMorphAvailable,
        stackHasCardMorphDestination,
        isTopEntryNavigationSettled,
        cardTransitionDriverIdle,
        cardTransitionGestureActive,
    ) {
        if (!cardMorphAvailable) return@LaunchedEffect
        if (!shouldResetStuckCardTransition(
                hasCardMorphDestinationOnStack = stackHasCardMorphDestination,
                isCardTransitionIdle = cardTransitionDriverIdle,
                isCardGestureInProgress = cardTransitionGestureActive,
                isHostNavigationSettled = isTopEntryNavigationSettled,
            )
        ) {
            return@LaunchedEffect
        }
        withFrameNanos { }
        val stillIdle = videoCardClock.phase == VideoCardTransitionBackgroundPhase.IDLE &&
            videoCardTransitionProgress.settleStateOrNull() == null &&
            videoCardClock.settleState == VideoCardTransitionSettleState.Idle
        if (shouldResetStuckCardTransition(
                hasCardMorphDestinationOnStack = hasCardMorphDestination(backStack),
                isCardTransitionIdle = stillIdle,
                isCardGestureInProgress = videoCardTransitionProgress.isGestureInProgress(),
                isHostNavigationSettled = isTopEntryNavigationSettled,
            )
        ) {
            com.android.purebilibili.core.util.Logger.w(
                "BiliPaiNavDisplayHost",
                "Reconciling stale card transition state after stack settled: phase=${videoCardClock.phase}, settle=${videoCardTransitionProgress.settleStateOrNull()}",
            )
            landingPublishedForReturn.value = false
            videoCardClock.followNavigationDriver(VideoCardTransitionSettleState.Idle)
            videoCardTransitionProgress.clear()
        }
    }
    // Plan C: Source-level timeout watchdog if NavDisplay neither settled nor delivered Idle.
    LaunchedEffect(
        cardMorphAvailable,
        stackHasCardMorphDestination,
        cardTransitionDriverIdle,
        cardTransitionGestureActive,
    ) {
        if (!cardMorphAvailable) return@LaunchedEffect
        if (!shouldForceResetCardTransitionOnTimeout(
                hasCardMorphDestinationOnStack = stackHasCardMorphDestination,
                isCardTransitionIdle = cardTransitionDriverIdle,
                isCardGestureInProgress = cardTransitionGestureActive,
            )
        ) {
            return@LaunchedEffect
        }
        kotlinx.coroutines.delay(CARD_TRANSITION_STUCK_RECOVERY_TIMEOUT_MS)
        val stillIdle = videoCardClock.phase == VideoCardTransitionBackgroundPhase.IDLE &&
            videoCardTransitionProgress.settleStateOrNull() == null &&
            videoCardClock.settleState == VideoCardTransitionSettleState.Idle
        if (shouldForceResetCardTransitionOnTimeout(
                hasCardMorphDestinationOnStack = hasCardMorphDestination(backStack),
                isCardTransitionIdle = stillIdle,
                isCardGestureInProgress = videoCardTransitionProgress.isGestureInProgress(),
            )
        ) {
            com.android.purebilibili.core.util.Logger.w(
                "BiliPaiNavDisplayHost",
                "Card transition timed out (${CARD_TRANSITION_STUCK_RECOVERY_TIMEOUT_MS}ms) without destination on stack; forcing Idle (phase=${videoCardClock.phase}, settle=${videoCardTransitionProgress.settleStateOrNull()})",
            )
            videoCardClock.followNavigationDriver(VideoCardTransitionSettleState.Idle)
            videoCardTransitionProgress.clear()
        }
    }
    LaunchedEffect(forceCardTransitionResetSignal) {
        if (forceCardTransitionResetSignal <= 0) return@LaunchedEffect
        if (!videoCardTransitionProgress.isGestureInProgress() &&
            !hasCardMorphDestination(backStack) &&
            (videoCardClock.phase != VideoCardTransitionBackgroundPhase.IDLE ||
                videoCardTransitionProgress.settleStateOrNull() != null ||
                videoCardClock.settleState != VideoCardTransitionSettleState.Idle)
        ) {
            com.android.purebilibili.core.util.Logger.w(
                "BiliPaiNavDisplayHost",
                "User interaction forced card transition reset (phase=${videoCardClock.phase}, settle=${videoCardTransitionProgress.settleStateOrNull()})",
            )
            videoCardClock.followNavigationDriver(VideoCardTransitionSettleState.Idle)
            videoCardTransitionProgress.clear()
        }
    }

    // Retain click-time pixels for the entire detail round trip, including child pages and
    // cancelled back gestures. An Idle driver alone does not prove the owning entry has left.
    val sourceCardOwnerRetained = stackSnapshot.any { key ->
        key is BiliPaiNavKey.VideoDetail &&
            key.sourceRoute == sourceMetadata.sourceRoute &&
            sourceMetadata.sourceKey == "${key.sourceRoute}:${key.bvid}"
    }
    LaunchedEffect(videoCardClock, cardMorphAvailable, videoCardClock.phase, sourceCardOwnerRetained) {
        if (!cardMorphAvailable || sourceCardOwnerRetained ||
            videoCardClock.phase != VideoCardTransitionBackgroundPhase.IDLE
        ) {
            return@LaunchedEffect
        }
        val retiringLayer = CardPositionManager.lastClickedNativeCardLayer
        val retiringSourceKey = CardPositionManager.lastClickedVideoSourceKey
        withFrameNanos { }
        withFrameNanos { }
        if (videoCardClock.phase == VideoCardTransitionBackgroundPhase.IDLE &&
            CardPositionManager.lastClickedNativeCardLayer === retiringLayer &&
            CardPositionManager.lastClickedVideoSourceKey == retiringSourceKey
        ) {
            CardPositionManager.clearNativeVideoCardLayers()
        }
    }

    val videoCardSnapshotHandle = rememberVideoCardTransitionSnapshotHandle()
    val transitionMotionTier = resolveVideoCardTransitionMotionTier(reduceMotion)
    // Card depth blur and generic Miuix return blur have separate user controls.
    val effectiveVideoCardBlurEnabled = videoTransitionRealtimeBlurEnabled
    val videoCardProgressProvider = remember(
        cardMorphAvailable,
        videoCardClock,
        videoCardTransitionProgress,
    ) {
        {
            if (cardMorphAvailable) {
                videoCardTransitionProgress.depthOrNull() ?: videoCardClock.depthProgress()
            } else {
                videoCardClock.depthProgress()
            }
        }
    }
    val videoCardGestureProvider = remember(cardMorphAvailable, videoCardTransitionProgress) {
        { cardMorphAvailable && videoCardTransitionProgress.isGestureInProgress() }
    }
    val videoCardExposure = remember(
        videoCardClock,
        videoCardGestureProvider,
        videoCardTransitionProgress,
    ) {
        // Readable from composition or draw: only exposure boundaries propagate, never frames.
        derivedStateOf(structuralEqualityPolicy()) {
            val settleState = videoCardTransitionProgress.settleStateOrNull()
            val effectivePhase = when (settleState) {
                // Reveal the list slot on the same endpoint frame that removes the flying
                // entry; waiting for the clock collector can expose an empty slot for a frame.
                VideoCardTransitionSettleState.Idle -> VideoCardTransitionBackgroundPhase.IDLE
                VideoCardTransitionSettleState.AutoReturn -> VideoCardTransitionBackgroundPhase.RETURNING
                else -> videoCardClock.phase
            }
            val effectiveRestore = videoCardClock.gestureRestoreInProgress ||
                settleState == VideoCardTransitionSettleState.CancelRestore
            resolveVideoCardTransitionExposure(
                phase = effectivePhase,
                predictiveBackInProgress = videoCardGestureProvider(),
                gestureRestoreInProgress = effectiveRestore,
            )
        }
    }
    val videoCardExposureProvider = remember(videoCardExposure) { { videoCardExposure.value } }
    val effectiveVideoCardExposure = videoCardExposureProvider()
    // Ordinary related-video slides have no card clock. Read their actual navigation settle
    // instead of restoring the parent's morph while the child is still moving off screen.
    val fallbackReturnExposure by remember(videoCardTransitionProgress) {
        derivedStateOf {
            when (videoCardTransitionProgress.settleStateOrNull()) {
                VideoCardTransitionSettleState.AutoReturn -> VideoCardTransitionExposure.Returning
                VideoCardTransitionSettleState.CancelRestore -> VideoCardTransitionExposure.Restoring
                VideoCardTransitionSettleState.InteractiveSeek -> VideoCardTransitionExposure.BackPreview
                VideoCardTransitionSettleState.Idle,
                VideoCardTransitionSettleState.Held,
                null -> VideoCardTransitionExposure.Idle
                else -> VideoCardTransitionExposure.Opening
            }
        }
    }
    val relatedReturnExposure =
        if (cardMorphAvailable) effectiveVideoCardExposure else fallbackReturnExposure
    LaunchedEffect(
        pendingRelatedReturnCount,
        relatedReturnRequestId,
        videoSourceGeneration,
        relatedReturnExposure,
        videoReturnAnimated,
    ) {
        val restoreDecision = resolveRelatedReturnSourceRestoreDecision(
            restorePending = pendingRelatedReturnCount > 0,
            transitionObserved = relatedReturnTransitionObserved,
            transitionAnimated = videoReturnAnimated,
            exposure = relatedReturnExposure,
        )
        relatedReturnTransitionObserved = restoreDecision.transitionObserved
        if (restoreDecision.shouldRestore) {
            // The nested source geometry remains immutable through the complete predictive
            // settle. Only arm the parent's older session after the navigation driver is idle.
            if (latestRelatedReturn(videoSourceGeneration, relatedReturnRequestId)) {
                relatedReturnTransitionObserved = false
            }
        }
    }
    LaunchedEffect(effectiveVideoCardExposure, videoCardClock.phase) {
        // 新点击可在旧 Idle effect 执行前同步开启会话，不能清空刚接手的背景层。
        // 必须同时监听 videoCardClock.phase：端点帧 exposure 会先于 clock.phase 落到 Idle，
        // 若只以 exposure 为 key，clock.phase 晚一拍归位后将永久漏调 releaseSession。
        if (shouldReleaseHostOwnedDepthLayer(effectiveVideoCardExposure) &&
            shouldReleaseHostOwnedDepthLayer(videoCardExposureProvider()) &&
            videoCardClock.phase == VideoCardTransitionBackgroundPhase.IDLE
        ) {
            videoCardSnapshotHandle.releaseSession()
            return@LaunchedEffect
        }
        // 详情页稳态停留超过短时快速返回窗口后，主动释放整屏 Offscreen 离屏缓存与
        // 被 RenderNode 钉住的首页封面；后续返回手势由源页按 needsSourceRefresh 重录。
        if (effectiveVideoCardExposure == VideoCardTransitionExposure.SettledHidden &&
            videoCardClock.phase == VideoCardTransitionBackgroundPhase.HELD &&
            videoCardSnapshotHandle.state.hasRecordedContent
        ) {
            kotlinx.coroutines.delay(5_000L)
            if (videoCardExposureProvider() == VideoCardTransitionExposure.SettledHidden &&
                videoCardClock.phase == VideoCardTransitionBackgroundPhase.HELD
            ) {
                videoCardSnapshotHandle.releaseSession()
                videoCardSnapshotHandle.state.markSourceDetachedForRefresh()
            }
        }
    }
    val currentBackTarget = stackSnapshot.getOrNull(stackSnapshot.lastIndex - 1)
    // 只以真正会改变「被捕获数据」的值作为键。provider 一律是上面已 remember 的稳定引用，
    // 把它们放进键里会让任意一次重组都重建整个 state —— 下游模糊/缩放/圆角/scrim effect
    // 全部换新实例，本帧参数不连续，视觉上就是「闪一下」。state 只捕获引用，读值发生在
    // 下游 draw/graphicsLayer，因此不需要随 provider 重建。
    val transitionBackgroundState = remember(
        videoCardProgressProvider,
        videoCardExposureProvider,
        sourceMetadata.sourceKey,
        sourceMetadata.sourceRoute,
        sourceMetadata.sourceCornerDp,
        sourceMetadata.sourceBounds,
        videoCardSnapshotHandle,
        transitionMotionTier,
        isLightBackground,
        effectiveVideoCardBlurEnabled,
    ) {
        VideoCardTransitionBackgroundState(
            progressProvider = videoCardProgressProvider,
            blurProgressProvider = videoCardClock::depthProgress,
            maskProgressProvider = { videoCardClock.maskProgress() },
            sourceRouteProvider = { sourceMetadata.sourceRoute },
            sourceKeyProvider = { sourceMetadata.sourceKey },
            phaseProvider = { videoCardClock.phase },
            exposureProvider = videoCardExposureProvider,
            sourceCornerDpProvider = { sourceMetadata.sourceCornerDp },
            sourceBoundsProvider = { sourceMetadata.sourceBounds },
            snapshotHandle = videoCardSnapshotHandle,
            isReturnGestureInProgressProvider = videoCardGestureProvider,
            isGestureRestoreInProgressProvider = { videoCardClock.gestureRestoreInProgress },
            preferWholeCardReturnProvider = { latestPreferWholeCardReturn },
            motionTierProvider = { transitionMotionTier },
            isLightBackgroundProvider = { isLightBackground },
            realtimeBlurEnabledProvider = { effectiveVideoCardBlurEnabled },
        )
    }
    val videoCardLayoutWidthProvider = remember(videoCardTransitionProgress) {
        {
            videoCardTransitionProgress.layoutWidthOr(
                fallback = 1f, // overwritten after first transformEntry bind
            )
        }
    }
    val videoCardLayoutHeightProvider = remember(videoCardTransitionProgress) {
        {
            videoCardTransitionProgress.layoutHeightOr(
                fallback = 1f,
            )
        }
    }
    val miuixCardTransitionState = remember(
        cardMorphAvailable,
        heroMotion,
        videoCardProgressProvider,
        videoCardGestureProvider,
        videoCardLayoutWidthProvider,
        videoCardLayoutHeightProvider,
        sourceMetadata.sourceBounds,
        sourceMetadata.sourceCoverBounds,
        sourceMetadata.sourceInfoBounds,
        sourceMetadata.sourceLayout,
        sourceMetadata.sourceChromeSnapshot,
    ) {
        MiuixVideoCardTransitionState(
            enabled = cardMorphAvailable,
            motionSpec = heroMotion,
            progressProvider = videoCardProgressProvider,
            isGestureInProgressProvider = videoCardGestureProvider,
            layoutWidthProvider = videoCardLayoutWidthProvider,
            layoutHeightProvider = videoCardLayoutHeightProvider,
            sourceBoundsProvider = { sourceMetadata.sourceBounds },
            sourceCoverBoundsProvider = { sourceMetadata.sourceCoverBounds },
            sourceInfoBoundsProvider = { sourceMetadata.sourceInfoBounds },
            sourceLayout = sourceMetadata.sourceLayout,
            sourceChromeSnapshot = sourceMetadata.sourceChromeSnapshot,
        )
    }
    // 预测返回使用最新栈目标和手势进度；固定 provider 身份，避免 push/pop 重建入口包装。
    val predictiveBackBackgroundState = rememberPredictiveBackBackgroundState(
        progressProvider = {
            if (!miuixTransitionBlurEnabled || !isCardMorphDestinationNavKey(currentKey)) {
                0f
            } else {
                videoCardTransitionProgress.gestureBackProgress()
                    ?.takeIf { cardMorphAvailable }
                    ?.let { resolvePredictiveBackGestureBlurProgress(it) }
                    ?: 0f
            }
        },
        targetKey = currentBackTarget,
        motionTier = transitionMotionTier,
        isLightBackground = isLightBackground,
    )

    val roundAllCorners = style == BiliPaiPredictiveBackAnimationStyle.AOSP ||
        style == BiliPaiPredictiveBackAnimationStyle.SCALE ||
        style == BiliPaiPredictiveBackAnimationStyle.CLASSIC ||
        style == BiliPaiPredictiveBackAnimationStyle.ZOOM
    // Video-card morph owns all four corners. Keeping NavDisplay's Leading clip enabled here
    // applies a second, device-radius clip only to the left edge and makes it visibly rounder
    // than the right edge during return.
    val videoCardMorphOwnsCorners = cardMorphAvailable && (
        isCardMorphDestinationNavKey(currentKey) ||
            effectiveVideoCardExposure == VideoCardTransitionExposure.Opening ||
            effectiveVideoCardExposure == VideoCardTransitionExposure.BackPreview ||
            effectiveVideoCardExposure == VideoCardTransitionExposure.Returning ||
            effectiveVideoCardExposure == VideoCardTransitionExposure.Restoring
    )
    val enableHostCornerClip = !videoCardMorphOwnsCorners
    // The retained source page already owns blur/scrim through the video-card depth layer.
    // Miuix's generic covered-entry dim can be resolved from the lower VideoDetail transition
    // during nested related-video navigation, which darkens that page a second time.
    val hostDimAmount = if (videoCardMorphOwnsCorners) 0f else 0.5f
    val backdropColor = AppSurfaceTokens.surface()
    val videoCardBackingColor = resolveMiuixVideoCardBackingColor(sourceMetadata.sourceRoute, backdropColor)
    val effects = remember(
        navCornerRadius,
        roundAllCorners,
        enableHostCornerClip,
        hostDimAmount,
        backdropColor,
        videoCardMorphOwnsCorners,
    ) {
        NavDisplayEffects(
            enableCornerClip = enableHostCornerClip,
            cornerClipRadius = if (roundAllCorners && navCornerRadius <= 0.dp) 32.dp else navCornerRadius,
            cornerClipMode = if (roundAllCorners) {
                NavCornerClipMode.All
            } else {
                NavCornerClipMode.Leading
            },
            dimAmount = hostDimAmount,
            // The fixed host backing must sit BELOW the retained source snapshot. A second
            // opaque backing inside NavDisplay would cover that snapshot on its preparation frame.
            backdropColor = if (videoCardMorphOwnsCorners) Color.Unspecified else backdropColor,
        )
    }
    // 全屏滑动返回默认关闭（仅系统边缘预测返回），可在设置中开启。
    // 开启后仅对列表/设置等纵向页面生效，播放器、详情、WebView 等
    // 横滑冲突页面始终禁用（见 BiliPaiNavEntryProvider）。
    val swipeBackDirection = if (allowFullScreenSwipeBack && fullScreenSwipeBackEnabled && predictiveGestureEnabled) {
        when (LocalLayoutDirection.current) {
            LayoutDirection.Rtl -> NavSwipeDirection.RightToLeft
            LayoutDirection.Ltr -> NavSwipeDirection.LeftToRight
        }
    } else {
        NavSwipeDirection.None
    }
    val interceptPredictiveBack =
        (!predictiveGestureEnabled || style == BiliPaiPredictiveBackAnimationStyle.NONE) && backStack.size > 1
    val globalWallpaperVisible = LocalGlobalWallpaperBackdropVisible.current
    val hasSharedWallpaperBacking = LocalGlobalWallpaperBackdropSource.current != null
    val clickToPlayEnabled by remember(context) { com.android.purebilibili.core.store.SettingsManager.getClickToPlay(context) }
        .collectAsStateWithLifecycle(
            initialValue = remember(context) { com.android.purebilibili.core.store.SettingsManager.getClickToPlaySync(context) }
        )
    val dynamicImagePreviewTextVisible by remember(context) { com.android.purebilibili.core.store.SettingsManager.getDynamicImagePreviewTextVisible(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    val dynamicCommentPreviewVisible by remember(context) { com.android.purebilibili.core.store.home.DynamicSettingsStore.observeCommentPreviewVisible(context) }
        .collectAsStateWithLifecycle(initialValue = false)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .performanceCaptureScroll()
            .onGloballyPositioned { coordinates ->
                settingsContainerSources.hostOrigin = coordinates.positionInRoot()
                settingsContainerSources.hostSize = coordinates.size
                navigationSharedSources.hostOrigin = coordinates.positionInRoot()
                navigationSharedSources.hostSize = coordinates.size
                chatSpaceSources.hostOrigin = coordinates.positionInRoot()
                chatSpaceSources.hostSize = coordinates.size
                liveContainerSources.hostOrigin = coordinates.positionInRoot()
                liveContainerSources.hostSize = coordinates.size
                val resolvedCorners = resolveWindowCornerRadii(
                    view = hostView,
                    destinationInWindow = Rect(coordinates.positionInWindow(), coordinates.size.toSize()),
                    isInMultiWindow = hostActivity?.isInMultiWindowMode == true,
                )
                if (hostWindowCornerRadii != resolvedCorners) {
                    hostWindowCornerRadii = resolvedCorners
                }
            }
            .background(
                if (videoCardMorphOwnsCorners) {
                    videoCardBackingColor
                } else if (globalWallpaperVisible) {
                    Color.Transparent
                } else {
                    AppSurfaceTokens.groupedListContainer()
                }
            ),
    ) {
        VideoCardTransitionHostDepthLayer(
            enabled = cardMorphAvailable &&
                shouldUseHostOwnedVideoCardTransitionSnapshot(sourceMetadata.sourceRoute),
            snapshotHandle = videoCardSnapshotHandle,
            progressProvider = videoCardProgressProvider,
            phaseProvider = { videoCardClock.phase },
            exposureProvider = videoCardExposureProvider,
            isGestureRestoreInProgressProvider = { videoCardClock.gestureRestoreInProgress },
            motionTierProvider = { transitionMotionTier },
            isLightBackgroundProvider = { isLightBackground },
            realtimeBlurEnabledProvider = { effectiveVideoCardBlurEnabled },
            sourceBoundsProvider = { sourceMetadata.sourceBounds },
            maskProgressProvider = { videoCardClock.maskProgress() },
            blurRadiusScaleProvider = { speedSettings.motionConfig.blurRhythm.blurRadiusScale },
            blurProgressProvider = transitionBackgroundState.blurProgressProvider,
            wallpaperBackdropVisible = globalWallpaperVisible,
        )
        // content / onOpenCardContainer 是上游每次重组都会新建的 lambda 实例，直接放进
        // remember 键会让下面的稳定化完全失效。用 rememberUpdatedState 包装成恒定引用：
        // 调用时经状态读取拿最新实例，捕获值不经过 entryProvider 重建链路传播。
        val latestOnOpenCardContainer by rememberUpdatedState(onOpenCardContainer)
        val stableOnOpenCardContainer =
            remember { { key: BiliPaiNavKey -> latestOnOpenCardContainer(key) } }
        val latestNavEntryContent by rememberUpdatedState(content)
        val stableNavEntryContent: @Composable (BiliPaiNavKey) -> Unit =
            remember { { key: BiliPaiNavKey -> latestNavEntryContent(key) } }
        // 返回能力只让返回处理器失效；返回事件执行时读取最新动作。
        // 不以每次 push/pop 的栈快照重建所有入口的内容包装函数。
        val latestEntryBack = rememberUpdatedState(performBack)
        val stableEntryBack = remember { { latestEntryBack.value() } }
        val entryBackEnabled = rememberUpdatedState(interceptPredictiveBack)
        // 容器资格只在入口首次挂载时冻结；栏目路由只由壁纸判断消费。
        // 两者不应因过滤目录或切换底栏而重建所有入口的注册内容。
        val latestLiveContainerTransitions = rememberUpdatedState(liveContainerTransitions)
        val latestMainHostRoute = rememberUpdatedState(activeMainHostRoute)
        val latestWallpaperEffectScope = rememberUpdatedState(wallpaperEffectScope)
        // 内容 lambda 以前只作为 NavDisplay 的尾部字面量存在：宿主任何一次无关重组
        //（曝光边界、设置流、窗口焦点……）都会生成新实例，令 entryProvider 与全部
        // NavEntry 连带重建、所有在场 entry 的宿主跟着重组。这里按真实输入 remember，
        // 转场对象及内容实际使用的配置变化时才重建；栈变化由下方注册表处理。
        val navEntryContent: @Composable (BiliPaiNavKey) -> Unit = remember(
            stableOnOpenCardContainer,
            liveContainerEnabled,
            settingsContainerEnabled,
            settingsContainerMorphEnabled,
            settingsPersistentPanes,
            settingsContainerSources,
            navigationSharedSources,
            navigationSharedEnabled,
            chatSpaceEnabled,
            chatSpaceSources,
            settingsContainerPageColor,
            liveContainerSources,
            latestLiveContainerTransitions,
            globalWallpaperVisible,
            hasSharedWallpaperBacking,
            latestMainHostRoute,
            latestWallpaperEffectScope,
            videoCardClock,
            transitionBackgroundState,
            miuixCardTransitionState,
            predictiveBackBackgroundState,
            videoCardTransitionEnabled,
            systemVideoCardCaptureEnabled,
            systemWindowEntry,
            stableEntryBack,
            entryBackEnabled,
            backStack,
            sourceMetadata,
            clickToPlayEnabled,
            dynamicImagePreviewTextVisible,
            dynamicCommentPreviewVisible,
            application,
            navBackButtonMorphRegistry,
            navBlurMotionTierProvider,
            stableNavEntryContent,
        ) {
            { key ->
                // 返回尚未落位时可开始另一张卡片的转场。旧 entry 保留自身的文字、
                // 几何和进度驱动，不能因同样来自首页而接收新卡片的快照。
                var retainedCardTransition by remember(key) {
                    mutableStateOf(MiuixVideoCardTransitionState())
                }
                val entryCardTransitionState = resolveVideoCardEntryTransitionState(
                    key = key,
                    source = sourceMetadata,
                    current = miuixCardTransitionState,
                    retained = retainedCardTransition,
                )
                SideEffect { retainedCardTransition = entryCardTransitionState }
                // Freeze this per entry so popping the key cannot remove its backing during exit.
                val opaqueVideoChild = remember(key) {
                    shouldUseOpaqueVideoChildBackground(key, backStack)
                }
                // 静态壁纸回放本身就是不透明底图，可遮住栈底播放器。
                val entryWallpaperVisible = globalWallpaperVisible &&
                    (!opaqueVideoChild || hasSharedWallpaperBacking) &&
                    if (key == BiliPaiNavKey.MainHost) {
                        shouldRenderGlobalHomeWallpaperBackdrop(
                            effectScope = latestWallpaperEffectScope.value,
                            currentRoute = key.routeBase,
                            mainHostTabRoute = latestMainHostRoute.value,
                        )
                    } else {
                        shouldRenderGlobalHomeWallpaperBackdrop(
                            effectScope = latestWallpaperEffectScope.value,
                            key = key,
                        )
                    }
                // 每个直播 entry 固定表面类型，返回动画或目录清理时不重新绑定播放器。
                val liveContainerEntry = remember(key) { latestLiveContainerTransitions.value.containsKey(key) }
                // 冻结该页入栈时的真实父页键，确保离场返回动画期间返回胶囊文字不闪烁消失。
                val frozenParentKey = remember(key) {
                    val idx = backStack.indexOf(key)
                    if (idx > 0) backStack[idx - 1] else null
                }
                val entryConfiguration = androidx.compose.ui.platform.LocalConfiguration.current
                val accountUnreadTotal = if (key is BiliPaiNavKey.Chat && frozenParentKey == BiliPaiNavKey.Inbox) {
                    val messageSnapshot by com.android.purebilibili.feature.message.ForegroundMessageSync.snapshot
                        .collectAsStateWithLifecycle()
                    val activeAccountIdentity by com.android.purebilibili.core.store.TokenManager.accountIdentity
                        .collectAsStateWithLifecycle()
                    messageSnapshot
                        ?.takeIf { it.identity == activeAccountIdentity }
                        ?.unread
                        ?.total
                } else null
                val autoBackLabel = remember(
                    key,
                    frozenParentKey,
                    settingsPersistentPanes,
                    entryConfiguration.screenWidthDp,
                    entryConfiguration.fontScale,
                    accountUnreadTotal,
                    context,
                ) {
                    resolveNavBackButtonParentLabel(
                        currentKey = key,
                        parentKey = frozenParentKey,
                        settingsPersistentPanes = settingsPersistentPanes,
                        screenWidthDp = entryConfiguration.screenWidthDp,
                        fontScale = entryConfiguration.fontScale,
                        unreadTotal = accountUnreadTotal,
                    ) { parent -> resolveLocalizedParentBackLabelText(context, parent) }
                }
                ProvideBiliPaiMotionEntry(
                    interceptPredictiveBack = entryBackEnabled,
                    onBack = stableEntryBack,
                ) {
                    CompositionLocalProvider(
                        com.android.purebilibili.core.ui.LocalNativeCardNavigate provides stableOnOpenCardContainer,
                        com.android.purebilibili.core.ui.LocalNativeArticleCardMotionEnabled provides liveContainerEnabled,
                        com.android.purebilibili.feature.space.LocalShopContainerMotionEnabled provides
                            (liveContainerEnabled && settingsContainerMorphEnabled),
                        com.android.purebilibili.feature.live.LocalLiveCardContainerSources provides
                            (if (liveContainerEnabled) liveContainerSources else null),
                        com.android.purebilibili.feature.live.LocalLiveCardContainerOwner provides key,
                        com.android.purebilibili.feature.live.LocalLiveCardContainerActive provides liveContainerEntry,
                        LocalSettingsContainerSources provides
                            (if (settingsContainerEnabled) settingsContainerSources else null),
                        LocalSettingsContainerOwner provides key,
                        LocalNavBackButtonAnchorRegistry provides navBackButtonMorphRegistry,
                        LocalNavBackButtonAnchorOwner provides key.takeIf { it != BiliPaiNavKey.MainHost },
                        LocalNavBackButtonAutoLabel provides autoBackLabel,
                        LocalNavigationSharedContainerSources provides
                            (if (navigationSharedEnabled) navigationSharedSources else null),
                        LocalChatSpaceSources provides
                            (if (chatSpaceEnabled) chatSpaceSources else null),
                        LocalGlobalWallpaperBackdropVisible provides entryWallpaperVisible,
                        LocalVideoCardSharedElementSourceRoute provides key.toLegacyRoute(),
                        LocalVideoCardTransitionClock provides videoCardClock,
                        LocalVideoCardTransitionBackgroundState provides transitionBackgroundState,
                        LocalMiuixVideoCardTransitionState provides entryCardTransitionState,
                        LocalPredictiveBackBackgroundState provides predictiveBackBackgroundState,
                        LocalClickToPlayEnabled provides clickToPlayEnabled,
                        LocalDynamicImagePreviewTextVisible provides dynamicImagePreviewTextVisible,
                        LocalDynamicCommentPreviewVisible provides dynamicCommentPreviewVisible,
                        LocalSharedTransitionEnabled provides videoCardTransitionEnabled,
                        LocalSystemVideoCardCaptureEnabled provides systemVideoCardCaptureEnabled,
                    ) {
                        ProvideNavViewModelApplicationExtras(application) {
                            val chatSpace = LocalNavEntryTransition.current as? ChatSpaceTransition
                            val settingsTransition = LocalNavEntryTransition.current as? SettingsSharedContainerTransition
                            val sharedContainerEnabled = if (settingsTransition?.navigationControlFallback == true) {
                                navigationSharedEnabled
                            } else settingsContainerEnabled
                            // 安卓共享容器也负责来源失效时的淡入，详情的入场归属随路由保持稳定。
                            val navigationOwnsSharedContainer =
                                sharedContainerEnabled && settingsTransition?.navigationControlFallback == true
                            // 来源丢失时目标仍由容器淡出，原生 Surface 与壁纸不能中途切回普通页面。
                            val containerOwnsPresentation = navigationOwnsSharedContainer ||
                                (sharedContainerEnabled && settingsTransition?.origin?.available == true)
                            val navScope = LocalNavTransitionScope.current
                            // 逐帧深度与手势对象必须在 derivedStateOf 内读取，只在布尔边界翻转时通知重组，
                            // 避免共享元素动画每帧触发整个首页与详情页入口重组。
                            val coveredBySharedContainer by remember(
                                key,
                                navScope,
                                navigationSharedEnabled,
                                navigationSharedSources,
                            ) {
                                derivedStateOf(structuralEqualityPolicy()) {
                                    navigationSharedEnabled &&
                                        navigationSharedSources.sources.values.any { origin ->
                                            origin.owner == key && (
                                                navScope.relativeDepth > 0.02f ||
                                                    (navScope.isRunning && navScope.relativeDepth > 0f) ||
                                                    origin.sharedBounds?.isMorphing == true
                                                )
                                        }
                                }
                            }
                            val selfSharedSurfaceBlocked by remember(
                                navScope,
                                containerOwnsPresentation,
                            ) {
                                derivedStateOf(structuralEqualityPolicy()) {
                                    // 展开首帧（prepareEnterFrame 等待期间）relativeDepth <= -0.02f 时即需隐藏原生 Surface，
                                    // 避免动画尚未起跑前短暂闪现 SurfaceView 导致黑框与事务卡顿；
                                    // 展开贴近全屏（>-0.02f）且非返回/手势时提前交还播放器 Surface。
                                    containerOwnsPresentation && !navScope.isSharedReturnReceiver() && (
                                        navScope.isRemoving ||
                                            navScope.gesture != null ||
                                            navScope.relativeDepth <= -0.02f
                                        )
                                }
                            }
                            val sharedSurfaceBlocked = coveredBySharedContainer || selfSharedSurfaceBlocked
                            // TextureView 随父页一起参与裁切和缩放。只保留直接来源页的画面，
                            // 避免推荐卡刚展开时父播放器闪回封面；独立 Surface 继续受遮挡门控。
                            val sharedTextureSurfaceVisible = if (coveredBySharedContainer) {
                                key is BiliPaiNavKey.VideoDetail && navigationSharedSources.sources.any { (child, origin) ->
                                    origin.owner == key && retainRelatedParentTexture(key, child, latestBackStack.lastOrNull())
                                }
                            } else {
                                !selfSharedSurfaceBlocked || settingsTransition?.navigationControlFallback == true
                            }
                            val replayWallpaperInsideContainer =
                                containerOwnsPresentation && entryWallpaperVisible && hasSharedWallpaperBacking
                            val entryRootRef = remember(key) { NavBackButtonEntryRootRef() }
                            val sharedLiveTextureState = remember(key) { NavigationSharedLiveTextureState() }
                            val videoFreeDragRegionState = remember(key) { VideoFreeDragRegionState() }
                            val freeDragDriver = top.yukonga.miuix.kmp.nav.gesture.LocalNavFreeDragDriver.current
                            val liveContainerTransition = LocalNavEntryTransition.current as? SettingsContainerTransition
                            val liveOrBangumiContainerOwns =
                                (key is BiliPaiNavKey.Live || key is BiliPaiNavKey.BangumiPlayer) &&
                                    (liveContainerTransition != null || key in liveContainerTransitions)
                            val videoFreeDragEligible = (
                                ((key is BiliPaiNavKey.VideoDetail ||
                                    key is BiliPaiNavKey.Live ||
                                    key is BiliPaiNavKey.BangumiPlayer) && navigationOwnsSharedContainer) ||
                                    liveOrBangumiContainerOwns
                                ) &&
                                videoFreeDragReturnEnabledState.value &&
                                !reducedMotionState.value
                            val containerBounds = if (chatSpace != null) {
                                chatSpace.container(navScope)
                            } else if (settingsTransition != null && sharedContainerEnabled) {
                                BindNavBackButtonMorphSession(
                                    registry = navBackButtonMorphRegistry,
                                    sourceOwner = settingsTransition.origin.owner,
                                    destinationOwner = key,
                                    navScope = navScope,
                                    isReturning = {
                                        settingsTransition.origin.sharedBounds?.hasOpened ?: (key !in latestBackStack)
                                    },
                                    liquidGlassEnabled = { liquidGlassEnabledState.value },
                                    lowBlurBudgetForced = { lowBlurBudgetState.value },
                                    motionTier = navBlurMotionTierProvider,
                                    reducedMotion = {
                                        reducedMotionState.value || !componentMotionEnabledState.value
                                    },
                                )
                                settingsSharedContainerDestination(
                                    origin = settingsTransition.origin,
                                    navScope = LocalNavTransitionScope.current,
                                    // 全局壁纸固定在窗口中，展开容器时让来源底色淡出到壁纸。
                                    color = if (entryWallpaperVisible) {
                                        Color.Transparent
                                    } else {
                                        settingsContainerPageColor.value
                                    },
                                    destinationZIndex = settingsTransition.destinationZIndex,
                                    scaleDestinationToWidth = settingsTransition.scaleDestinationToWidth,
                                    opaqueSourceBacking = !settingsTransition.navigationControlFallback,
                                    cardTiming = settingsTransition.cardTiming,
                                    morphSprings = settingsTransition.morphSprings,
                                    liveVideoTextureActive = { sharedLiveTextureState.active },
                                    freeDragReturnEnabled = {
                                        videoFreeDragReturnEnabledState.value && (
                                            key is BiliPaiNavKey.VideoDetail ||
                                                key is BiliPaiNavKey.Live ||
                                                key is BiliPaiNavKey.BangumiPlayer
                                            )
                                    },
                                    wallpaperBacking = if (replayWallpaperInsideContainer) {
                                        Modifier.sharedGlobalWallpaperBackground(settingsContainerPageColor.value)
                                    } else Modifier,
                                    liquidGlassEnabled = { liquidGlassEnabledState.value },
                                    lowBlurBudgetForced = { lowBlurBudgetState.value },
                                    motionTier = navBlurMotionTierProvider,
                                    reducedMotion = reducedMotionState.value,
                                )
                            } else Modifier
                            val chatSpaceOwnsOuterBacking = chatSpace != null
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .videoDetailFreeDragReturnHost(
                                        enabled = videoFreeDragEligible,
                                        driver = freeDragDriver,
                                        regionState = videoFreeDragRegionState,
                                        hostOriginYProvider = {
                                            if (liveOrBangumiContainerOwns) {
                                                liveContainerSources.hostOrigin.y
                                            } else {
                                                navigationSharedSources.hostOrigin.y
                                            }
                                        },
                                    ),
                            ) {
                            Box(
                                modifier = Modifier.fillMaxSize().then(containerBounds).then(
                                    if (replayWallpaperInsideContainer || chatSpaceOwnsOuterBacking) {
                                        Modifier
                                    } else if (entryWallpaperVisible) {
                                        Modifier.globalWallpaperAwareBackground()
                                    } else if (opaqueVideoChild) {
                                        Modifier.background(AppSurfaceTokens.groupedListContainer().copy(alpha = 1f))
                                    } else Modifier
                                ),
                            ) {
                                chatSpace?.Background(navScope, AppSurfaceTokens.chromeBackground())
                                // 共享容器（视频/直播/番剧/空间/设置子页等）飞行期间暂缓目标页玻璃/Haze 离屏录制，只在边界翻转时更新。
                                val containerBackdropHost = liveOrBangumiContainerOwns || containerOwnsPresentation || chatSpace != null
                                val containerBackdropPaused by remember(navScope, containerBackdropHost) {
                                    derivedStateOf(structuralEqualityPolicy()) {
                                        shouldPauseContainerDestinationBackdropRecording(containerBackdropHost, navScope.isRemoving, navScope.gesture != null, navScope.relativeDepth)
                                    }
                                }
                                // 窗口首屏及共享容器的内容随各自的转场入场。
                                CompositionLocalProvider(
                                    com.android.purebilibili.core.ui.animation.LocalNavigationOwnsContentEntrance
                                        provides (chatSpace != null || containerOwnsPresentation || key == systemWindowEntry),
                                    LocalNavigationSharedContainerDestination provides navigationOwnsSharedContainer,
                                    LocalNavigationSharedSurfaceVisible provides !sharedSurfaceBlocked,
                                    LocalNavigationSharedTextureSurfaceVisible provides sharedTextureSurfaceVisible,
                                    LocalNavigationSharedLiveTextureState provides
                                        if (navigationOwnsSharedContainer || liveOrBangumiContainerOwns) {
                                            sharedLiveTextureState
                                        } else {
                                            null
                                        },
                                    LocalVideoFreeDragRegionState provides
                                        if (videoFreeDragEligible) videoFreeDragRegionState else null,
                                    com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed provides
                                        (com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed.current &&
                                            !containerBackdropPaused),
                                    LocalNavBackButtonEntryRootRef provides entryRootRef,
                                    com.android.purebilibili.core.ui.LocalTopBarActionTransition provides
                                        navigationActionModifier(
                                            scope = navScope,
                                            enabled = (chatSpace != null || containerOwnsPresentation) &&
                                                liquidGlassEnabledState.value && !reducedMotionState.value &&
                                                com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current,
                                            motionTier = navBlurMotionTierProvider,
                                        ),
                                ) {
                                    Box(
                                        Modifier
                                            .fillMaxSize()
                                            .onGloballyPositioned { entryRootRef.coordinates = it }
                                            .then(chatSpace?.content(navScope) ?: Modifier)
                                            .then(
                                                if (!chatSpaceOwnsOuterBacking) {
                                                    Modifier
                                                } else if (entryWallpaperVisible) {
                                                    Modifier.globalWallpaperAwareBackground()
                                                } else if (opaqueVideoChild) {
                                                    Modifier.background(AppSurfaceTokens.groupedListContainer().copy(alpha = 1f))
                                                } else Modifier
                                            )
                                    ) {
                                        VideoDetailPredictiveBackFreezeHost(
                                            enabled = shouldFreezeVideoDetailPredictiveBack(key),
                                            scope = navScope,
                                            modifier = Modifier
                                                .fillMaxSize(),
                                        ) {
                                            stableNavEntryContent(key)
                                        }
                                    }
                                }
                                if (chatSpace != null) ChatSpaceIdentity(chatSpace, navScope)
                            }
                            }
                            if (chatSpace != null) ChatSpaceBackMorphOverlay(chatSpace, navScope)
                        }
                    }
                }
            }
        }
        val routeMotion: top.yukonga.miuix.kmp.nav.core.NavEntryBuilder.() -> Unit = remember(
            swipeBackDirection,
            stackSnapshot,
            settingsPersistentPanes,
            settingsContainerTransitions,
            allNavigationContainerTransitions,
            liveContainerTransitions,
            activeMainHostRoute,
            globalTransition,
            predictiveBackExcludedTransition,
            videoCardTransition,
            fullscreenVideoCardTransition,
        ) {
            {
                biliPaiNavEntries(
                    swipeBackDirection = swipeBackDirection,
                    settingsBackStack = stackSnapshot,
                    settingsPersistentPanes = settingsPersistentPanes,
                    settingsContainerTransitions = settingsContainerTransitions,
                    navigationContainerTransitions = allNavigationContainerTransitions,
                    liveContainerTransitions = liveContainerTransitions,
                    activeMainHostRoute = activeMainHostRoute,
                    pageTransition = globalTransition,
                    predictiveBackExcludedTransition = predictiveBackExcludedTransition,
                    videoCardTransition = videoCardTransition,
                    fullscreenVideoCardTransition = fullscreenVideoCardTransition,
                )
            }
        }
        val navDisplayContent: @Composable () -> Unit = {
            BiliPaiAndroidXNavDisplay(
                backStack = backStack,
                onBack = performBack,
                onBackProgressStarted = { progress ->
                    if (backStack.lastOrNull() is BiliPaiNavKey.VideoDetail &&
                        !onStartMiniPlayerBackGesture(progress)
                    ) {
                        latestPrepareGesture()
                    }
                },
                onBackCancelled = {
                    if (backStack.lastOrNull() is BiliPaiNavKey.VideoDetail) onCancelVideoCardGesture()
                },
                transition = globalTransition,
                effects = effects,
                backCompletionPolicy = if (
                    (cardMorphAvailable || videoDetailOwnedBySharedContainer) &&
                        isCardMorphDestinationNavKey(currentKey)
                ) {
                    VideoCardBackCompletionPolicy
                } else null,
                motion = routeMotion,
                content = navEntryContent,
            )
        }
        if (wrapInSharedTransitionLayout) {
            SettingsSharedTransitionLayout(
                enabled = settingsContainerEnabled || navigationSharedEnabled,
            ) {
                navDisplayContent()
            }
        } else {
            navDisplayContent()
        }
        NavBackButtonMorphOverlay(registry = navBackButtonMorphRegistry)
    }
}

@Composable
private fun ProvideBiliPaiMotionEntry(
    interceptPredictiveBack: androidx.compose.runtime.State<Boolean>,
    onBack: () -> Unit,
    content: @Composable () -> Unit,
) {
    val navigationEventState = rememberNavigationEventState(NavigationEventInfo.None)
    NavigationBackHandler(
        state = navigationEventState,
        isBackEnabled = interceptPredictiveBack.value,
        onBackCompleted = onBack,
    )
    ObserveNavEntryPerformance()
    val exposed = top.yukonga.miuix.kmp.nav.core.LocalNavEntryContentVisible.current
    val transitionScope = LocalNavTransitionScope.current
    val gestureActiveState = remember(transitionScope) {
        derivedStateOf(structuralEqualityPolicy()) { transitionScope.gesture != null }
    }
    val entryTransition = remember(transitionScope, gestureActiveState) {
        object : NavigationEntryTransition {
            override val isTop: Boolean get() = transitionScope.role == NavRole.Top
            override val isRunning: Boolean get() = transitionScope.isRunning
            override val isRemoving: Boolean get() = transitionScope.isRemoving
            override val gestureActive: Boolean get() = gestureActiveState.value
            override val relativeDepth: Float get() = transitionScope.relativeDepth
        }
    }
    // 材质共用曝光边界：遮挡后暂停图片与背景录制，返回手势露出时恢复。
    // 不以 RESUMED 替代曝光，否则转场中仍可见的两页会丢失背景采样。
    CompositionLocalProvider(
        LocalVideoDetailNavigationTransitionScope provides entryTransition,
        com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed provides
            (com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed.current && exposed),
        com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed provides
            (com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed.current && exposed),
    ) {
        com.android.purebilibili.core.ui.animation.ProvideNavigationEntranceState(
            isEntryReady = {
                com.android.purebilibili.core.ui.animation.isNavigationEntryReadyForEntrance(
                    transitionScope.role,
                    transitionScope.isRunning,
                )
            },
            content = content,
        )
    }
}

/** 转场采集只更新诊断状态，动画开始和结束不应使入口内容重新组合。 */
@Composable
private fun ObserveNavEntryPerformance() {
    val performanceOwner = remember { Any() }
    val performanceWindow = LocalView.current.rootView
    val performanceTransition = LocalNavTransitionScope.current
    val navigationTransitionRunning = performanceTransition.isRunning
    val performanceGestureActive by remember(performanceTransition) {
        derivedStateOf(structuralEqualityPolicy()) { performanceTransition.gesture != null }
    }
    val performancePhase = performanceTransition.settle?.phase?.name
    val performanceChange = if (performanceGestureActive || performancePhase == "Commit" || performancePhase == "Cancel") {
        "gesture_back"
    } else when (performanceTransition.change) {
        top.yukonga.miuix.kmp.nav.runtime.NavChange.None -> "none"
        top.yukonga.miuix.kmp.nav.runtime.NavChange.Push -> "push"
        top.yukonga.miuix.kmp.nav.runtime.NavChange.Pop -> "pop"
        is top.yukonga.miuix.kmp.nav.runtime.NavChange.MultiPush -> "multi_push"
        is top.yukonga.miuix.kmp.nav.runtime.NavChange.MultiPop -> "multi_pop"
        top.yukonga.miuix.kmp.nav.runtime.NavChange.Replace -> "replace"
        top.yukonga.miuix.kmp.nav.runtime.NavChange.ReplaceAll -> "replace_all"
    }
    SideEffect {
        com.android.purebilibili.core.performance.PerformanceCapture.setTransition(performanceWindow, performanceOwner, navigationTransitionRunning, performanceChange, performancePhase)
    }
    DisposableEffect(performanceWindow, performanceOwner) {
        onDispose { com.android.purebilibili.core.performance.PerformanceCapture.setTransition(performanceWindow, performanceOwner, false, disposed = true) }
    }
}

@Composable
private fun ProvideNavViewModelApplicationExtras(
    application: Application,
    content: @Composable () -> Unit,
) {
    val navEntryOwner = LocalViewModelStoreOwner.current
    if (navEntryOwner == null) {
        content()
        return
    }
    val patchedOwner = remember(navEntryOwner, application) {
        buildNavViewModelStoreOwner(navEntryOwner, application)
    }
    CompositionLocalProvider(LocalViewModelStoreOwner provides patchedOwner) {
        content()
    }
}

private fun buildNavViewModelStoreOwner(
    navEntryOwner: ViewModelStoreOwner,
    application: Application,
): ViewModelStoreOwner {
    val defaultFactoryOwner = navEntryOwner as? HasDefaultViewModelProviderFactory
    val defaultCreationExtras = defaultFactoryOwner?.defaultViewModelCreationExtras
        ?: CreationExtras.Empty
    val patchedCreationExtras = MutableCreationExtras(defaultCreationExtras).apply {
        set(ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY, application)
    }
    return object : ViewModelStoreOwner, HasDefaultViewModelProviderFactory {
        override val viewModelStore = navEntryOwner.viewModelStore
        override val defaultViewModelProviderFactory =
            defaultFactoryOwner?.defaultViewModelProviderFactory
                ?: ViewModelProvider.AndroidViewModelFactory.getInstance(application)
        override val defaultViewModelCreationExtras: CreationExtras = patchedCreationExtras
    }
}
