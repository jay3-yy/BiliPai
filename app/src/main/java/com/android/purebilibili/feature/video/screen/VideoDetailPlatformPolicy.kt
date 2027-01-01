package com.android.purebilibili.feature.video.screen

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Build
import android.view.OrientationEventListener
import android.view.Window
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.Player
import androidx.window.layout.WindowMetricsCalculator
import kotlin.math.abs
import com.android.purebilibili.core.store.AppOrientationPolicy
import com.android.purebilibili.core.util.AppDisplayContext
import com.android.purebilibili.core.util.applyPlayerRequestedOrientation

import com.android.purebilibili.core.ui.setWindowNavigationBarColor
import com.android.purebilibili.core.ui.setWindowStatusBarColor
import com.android.purebilibili.core.ui.adaptive.AdaptiveFoldPosture

internal fun shouldUseVideoDetailSharedElementMorph(
    foldPosture: AdaptiveFoldPosture,
): Boolean = foldPosture != AdaptiveFoldPosture.Book &&
    foldPosture != AdaptiveFoldPosture.Tabletop

/**
 * 半折（Book/Tabletop）态下禁用共享元素；一旦当前视频会话经历过半折态，
 * 展开回全平（Flat）后不得重新挂载 sharedElement/sharedBounds，
 * 避免与后台首页卡片重新匹配并闪现封面一帧。
 */
internal fun shouldAttachVideoDetailSharedElementAfterPosture(
    foldPosture: AdaptiveFoldPosture,
    hasEnteredFoldedPosture: Boolean,
): Boolean = !hasEnteredFoldedPosture && shouldUseVideoDetailSharedElementMorph(foldPosture)

internal fun shouldPreserveFullscreenPlaybackPosition(
    playbackState: Int,
    playWhenReady: Boolean,
    positionMs: Long
): Boolean = playWhenReady && positionMs > 0L &&
    (playbackState == Player.STATE_READY || playbackState == Player.STATE_BUFFERING)

internal data class VideoDetailSystemBarsSnapshot(
    val statusBarColor: Int,
    val navigationBarColor: Int,
    val lightStatusBars: Boolean,
    val lightNavigationBars: Boolean,
    val systemBarsBehavior: Int
)

internal fun resolveVideoDetailSystemBarsSnapshot(
    statusBarColor: Int?,
    navigationBarColor: Int?,
    lightStatusBars: Boolean?,
    lightNavigationBars: Boolean?,
    systemBarsBehavior: Int?,
    fallbackColor: Int,
    fallbackLightBars: Boolean,
    fallbackSystemBarsBehavior: Int
): VideoDetailSystemBarsSnapshot {
    return VideoDetailSystemBarsSnapshot(
        statusBarColor = statusBarColor ?: fallbackColor,
        navigationBarColor = navigationBarColor ?: fallbackColor,
        lightStatusBars = lightStatusBars ?: fallbackLightBars,
        lightNavigationBars = lightNavigationBars ?: fallbackLightBars,
        systemBarsBehavior = systemBarsBehavior ?: fallbackSystemBarsBehavior
    )
}

internal fun shouldShowSystemBarsOnVideoDetailExit(): Boolean {
    return true
}

internal data class VideoDetailSystemBarsVisibilityPolicy(
    val hideStatusBars: Boolean,
    val hideNavigationBars: Boolean
)

internal enum class VideoDetailHiddenSystemBars {
    NONE,
    STATUS_BARS,
    SYSTEM_BARS
}

internal data class VideoDetailSystemBarsApplySpec(
    val hiddenBars: VideoDetailHiddenSystemBars,
    val systemBarsBehavior: Int,
    val statusBarColor: Int,
    val navigationBarColor: Int,
    val lightStatusBars: Boolean,
    val lightNavigationBars: Boolean
)

@Suppress("UNUSED_PARAMETER")
internal fun resolveVideoDetailSystemBarsVisibilityPolicy(
    isFullscreenMode: Boolean,
    hideVideoPageStatusBar: Boolean,
    isInPipMode: Boolean,
    isScreenActive: Boolean,
    isPortraitFullscreen: Boolean = false,
    forceShowSystemBarsInPortrait: Boolean = false,
    hideGlobalStatusBar: Boolean = false,
): VideoDetailSystemBarsVisibilityPolicy {
    if (!isScreenActive || isInPipMode) {
        return VideoDetailSystemBarsVisibilityPolicy(
            hideStatusBars = hideGlobalStatusBar && !isInPipMode,
            hideNavigationBars = false
        )
    }
    // Portrait immersive pager: hide status + nav bars for full-bleed playback.
    // forceShow allows the portrait chrome toggle to temporarily restore bars.
    if (isPortraitFullscreen) {
        if (forceShowSystemBarsInPortrait) {
            return VideoDetailSystemBarsVisibilityPolicy(
                hideStatusBars = hideGlobalStatusBar,
                hideNavigationBars = false
            )
        }
        return VideoDetailSystemBarsVisibilityPolicy(
            hideStatusBars = true,
            hideNavigationBars = true
        )
    }
    if (isFullscreenMode) {
        return VideoDetailSystemBarsVisibilityPolicy(
            hideStatusBars = true,
            hideNavigationBars = true
        )
    }
    // This preference used to hide the status bar. It now controls the Compose Haze backdrop
    // above the inline player, so the system icons remain visible and readable.
    return VideoDetailSystemBarsVisibilityPolicy(
        hideStatusBars = hideGlobalStatusBar,
        hideNavigationBars = false
    )
}

internal fun resolveVideoDetailSystemBarsApplySpec(
    visibilityPolicy: VideoDetailSystemBarsVisibilityPolicy,
    useTabletLayout: Boolean,
    isLightBackground: Boolean,
    useCollapsedPlayerChromeAppearance: Boolean = false,
    backgroundColor: Int,
    transparentColor: Int,
    blackColor: Int,
    transientBarsBehavior: Int,
    useTabletPlayerStatusBarBackdrop: Boolean = false,
): VideoDetailSystemBarsApplySpec {
    if (visibilityPolicy.hideNavigationBars) {
        return VideoDetailSystemBarsApplySpec(
            hiddenBars = VideoDetailHiddenSystemBars.SYSTEM_BARS,
            systemBarsBehavior = transientBarsBehavior,
            statusBarColor = blackColor,
            navigationBarColor = blackColor,
            lightStatusBars = false,
            lightNavigationBars = false
        )
    }

    val hiddenBars = if (visibilityPolicy.hideStatusBars) {
        VideoDetailHiddenSystemBars.STATUS_BARS
    } else {
        VideoDetailHiddenSystemBars.NONE
    }
    return if (useTabletLayout) {
        VideoDetailSystemBarsApplySpec(
            hiddenBars = hiddenBars,
            systemBarsBehavior = transientBarsBehavior,
            statusBarColor = if (useTabletPlayerStatusBarBackdrop) transparentColor else backgroundColor,
            navigationBarColor = backgroundColor,
            lightStatusBars = isLightBackground && !useTabletPlayerStatusBarBackdrop,
            lightNavigationBars = isLightBackground
        )
    } else {
        VideoDetailSystemBarsApplySpec(
            hiddenBars = hiddenBars,
            systemBarsBehavior = transientBarsBehavior,
            statusBarColor = transparentColor,
            navigationBarColor = transparentColor,
            lightStatusBars = useCollapsedPlayerChromeAppearance && isLightBackground,
            lightNavigationBars = false
        )
    }
}

internal fun resolveVideoDetailStableStatusBarHeightDp(
    visibleStatusBarHeightDp: Float,
    statusBarIgnoringVisibilityHeightDp: Float,
    hideStatusBars: Boolean
): Float {
    fun sanitize(value: Float): Float {
        return value.takeIf { it.isFinite() }?.coerceAtLeast(0f) ?: 0f
    }

    val visibleInset = sanitize(visibleStatusBarHeightDp)
    val stableInset = sanitize(statusBarIgnoringVisibilityHeightDp)
    return if (hideStatusBars) {
        stableInset.coerceAtLeast(visibleInset)
    } else {
        visibleInset
    }
}

/** 状态栏隐藏后视频画布贴顶，顶部交互控件单独避让屏幕开孔。 */
internal fun resolveVideoDetailPortraitPlayerTopInsetDp(
    stableStatusBarHeightDp: Float,
    hideStatusBars: Boolean,
): Float {
    if (hideStatusBars) return 0f
    return stableStatusBarHeightDp
        .takeIf { it.isFinite() }
        ?.coerceAtLeast(0f)
        ?: 0f
}

/**
 * 播放器顶部控件是否应避让系统状态栏。
 *
 * - 状态栏可见（普通详情和「播放页沉浸状态栏」）→ 必须 padding，防重叠
 * - 状态栏已隐藏时，开孔避让由控件的安全区布局处理
 */
internal fun shouldApplyStatusBarPaddingToVideoPlayerChrome(
    statusBarVisible: Boolean,
): Boolean = statusBarVisible

internal fun shouldRestoreSystemBarsDuringVideoDetailExitTransition(
    isExitTransitionInProgress: Boolean,
    isActuallyLeaving: Boolean,
    isCommittedCardReturn: Boolean = false,
): Boolean {
    if (!isExitTransitionInProgress) return false
    if (isActuallyLeaving) return false
    return isCommittedCardReturn
}

/**
 * 预测返回手势开始退出时会提前 restore 状态栏；若手势取消、详情仍留在栈顶，
 * 需重新激活沉浸式，否则会一直停在非沉浸（常见为黑底状态栏）。
 */
internal fun shouldReactivateVideoDetailSystemBarsAfterCancelledExit(
    isExitTransitionInProgress: Boolean,
    isActuallyLeaving: Boolean,
    isScreenActive: Boolean,
): Boolean {
    if (isExitTransitionInProgress) return false
    if (isActuallyLeaving) return false
    return !isScreenActive
}

/** 从相关视频等上层页预测返回后，底层详情重新成为栈顶时需强制重套系统栏。 */
internal fun shouldReapplyVideoDetailSystemBarsAfterBecomingTop(
    wasKeepLoadedContentForBackPreview: Boolean,
    keepLoadedContentForBackPreview: Boolean,
    isActuallyLeaving: Boolean,
): Boolean {
    if (isActuallyLeaving) return false
    return wasKeepLoadedContentForBackPreview && !keepLoadedContentForBackPreview
}

internal fun applyVideoDetailSystemBarsSpec(
    window: Window,
    insetsController: WindowInsetsControllerCompat,
    spec: VideoDetailSystemBarsApplySpec
) {
    when (spec.hiddenBars) {
        VideoDetailHiddenSystemBars.SYSTEM_BARS -> {
            insetsController.hide(WindowInsetsCompat.Type.systemBars())
        }
        VideoDetailHiddenSystemBars.STATUS_BARS -> {
            insetsController.hide(WindowInsetsCompat.Type.statusBars())
            insetsController.show(WindowInsetsCompat.Type.navigationBars())
        }
        VideoDetailHiddenSystemBars.NONE -> {
            insetsController.show(WindowInsetsCompat.Type.systemBars())
        }
    }
    insetsController.systemBarsBehavior = spec.systemBarsBehavior
    insetsController.isAppearanceLightStatusBars = spec.lightStatusBars
    insetsController.isAppearanceLightNavigationBars = spec.lightNavigationBars
    setWindowStatusBarColor(window, spec.statusBarColor)
    setWindowNavigationBarColor(window, spec.navigationBarColor)
}


internal fun Context.findActivity(): Activity? {
    var context = this
    while (context is ContextWrapper) {
        if (context is Activity) return context
        context = context.baseContext
    }
    return null
}

internal fun isWindowBoundsSmallerThanMaximum(
    currentWidth: Int,
    currentHeight: Int,
    maximumWidth: Int,
    maximumHeight: Int,
    tolerancePx: Int = 4
): Boolean {
    if (currentWidth <= 0 || currentHeight <= 0 || maximumWidth <= 0 || maximumHeight <= 0) {
        return false
    }
    // 仅桌面任务栏/状态栏/显示区兼容内缩（<= 6%）不视为自由小窗，防止平板被误判而放弃横屏全屏。
    val widthSignificantlySmaller =
        currentWidth + tolerancePx < maximumWidth && currentWidth * 100L < maximumWidth * 94L
    val heightSignificantlySmaller =
        currentHeight + tolerancePx < maximumHeight && currentHeight * 100L < maximumHeight * 94L
    return widthSignificantlySmaller || heightSignificantlySmaller
}

internal fun shouldInferFloatingWindowFromBounds(
    currentBoundsSmallerThanMaximum: Boolean,
    isFoldableCoverWindow: Boolean,
): Boolean = currentBoundsSmallerThanMaximum && !isFoldableCoverWindow

/**
 * 部分 vivo/iQOO 系统悬浮窗不会稳定上报 [Activity.isInMultiWindowMode]。
 * 此时以当前窗口小于最大可用窗口作为兜底，让方向策略仍能识别系统自由小窗；
 * 小窗全屏会按播放器方向请求处理，PiP 则继续走独立宽高比策略。
 */
internal fun isActivityInMultiWindowOrFloatingMode(
    activity: Activity,
    displayContext: AppDisplayContext? = null,
): Boolean {
    // PiP 有独立播放与方向策略，不能仅因窗口边界较小而归入普通悬浮窗。
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity.isInPictureInPictureMode) {
        return false
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && activity.isInMultiWindowMode) {
        return true
    }

    return runCatching {
        val calculator = WindowMetricsCalculator.getOrCreate()
        val currentBounds = calculator.computeCurrentWindowMetrics(activity).bounds
        val maximumBounds = calculator.computeMaximumWindowMetrics(activity).bounds
        val isCoverWindow = displayContext?.isFoldableCoverWindow ?: run {
            val density = activity.resources.displayMetrics.density.takeIf { it > 0f } ?: 1f
            com.android.purebilibili.core.util.isFoldableCoverWindow(
                smallestScreenWidthDp = activity.resources.configuration.smallestScreenWidthDp,
                currentWindowWidthDp = (currentBounds.width() / density).toInt(),
                currentWindowHeightDp = (currentBounds.height() / density).toInt(),
                maximumWidthDp = (maximumBounds.width() / density).toInt(),
                maximumHeightDp = (maximumBounds.height() / density).toInt(),
            )
        }
        shouldInferFloatingWindowFromBounds(
            currentBoundsSmallerThanMaximum = isWindowBoundsSmallerThanMaximum(
                currentWidth = currentBounds.width(),
                currentHeight = currentBounds.height(),
                maximumWidth = maximumBounds.width(),
                maximumHeight = maximumBounds.height()
            ),
            isFoldableCoverWindow = isCoverWindow,
        )
    }.getOrDefault(false)
}

internal enum class VideoDetailFullscreenRequest {
    None,
    Default,
    SingleVideoPortrait,
}

internal fun shouldHoldPortraitAfterPhoneExit(
    appOrientationPolicy: AppOrientationPolicy,
    systemAutoRotateEnabled: Boolean,
): Boolean = when (appOrientationPolicy) {
    AppOrientationPolicy.AUTO -> true
    AppOrientationPolicy.FOLLOW_SYSTEM -> systemAutoRotateEnabled
    AppOrientationPolicy.LOCK_LANDSCAPE -> false
}

// 跟随系统时只借用传感器确认手动全屏后的横持姿态，随后由系统接管旋转。
internal fun shouldHandManualFullscreenBackToSystem(
    appOrientationPolicy: AppOrientationPolicy,
    systemAutoRotateEnabled: Boolean,
    manualFullscreenRequested: Boolean,
): Boolean = appOrientationPolicy == AppOrientationPolicy.FOLLOW_SYSTEM &&
    systemAutoRotateEnabled && manualFullscreenRequested

// 直播和离线页单独保存全屏状态。手动请求结束后，窗口方向同时决定布局和方向归属。
internal fun resolveSystemPlayerOrientationOverride(
    policy: AppOrientationPolicy,
    systemAutoRotateEnabled: Boolean,
    orientationDriven: Boolean,
    manualFullscreenRequested: Boolean,
    manualPortraitHoldActive: Boolean,
    isScreenLocked: Boolean,
): Int? {
    if (policy != AppOrientationPolicy.FOLLOW_SYSTEM || !systemAutoRotateEnabled ||
        !orientationDriven || manualFullscreenRequested
    ) return null
    if (manualPortraitHoldActive) return ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    if (isScreenLocked) return null
    return ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
}

internal fun toggleVideoDetailFullscreen(
    activity: Activity?,
    isOrientationDrivenFullscreen: Boolean,
    isFullscreenMode: Boolean,
    isCompactDevice: Boolean,
    fullscreenMode: com.android.purebilibili.core.store.FullscreenMode,
    systemAutoRotateEnabled: Boolean,
    isVerticalVideo: Boolean,
    preferPortraitForFlatFoldable: Boolean = false,
    horizontalAdaptationEnabled: Boolean = false,
    appOrientationPolicy: com.android.purebilibili.core.store.AppOrientationPolicy =
        com.android.purebilibili.core.store.AppOrientationPolicy.AUTO,
    displayContext: AppDisplayContext? = null,
    onFullscreenRequestChange: (VideoDetailFullscreenRequest) -> Unit,
    onManualPortraitHoldActiveChange: (Boolean) -> Unit,
    onOrientationApplied: ((Int) -> Unit)? = null,
) {
    if (activity == null) return
    val effectiveHorizontalAdaptation =
        com.android.purebilibili.core.util.resolveEffectiveHorizontalAdaptationEnabled(
            horizontalAdaptationEnabled = horizontalAdaptationEnabled,
            appOrientationPolicy = appOrientationPolicy,
        )

    val isInMultiWindowMode = isActivityInMultiWindowOrFloatingMode(
        activity = activity,
        displayContext = displayContext,
    )
    if (isInMultiWindowMode && !isCompactDevice) {
        // 大屏/折叠屏分屏与自由小窗内一律走窗口内全屏：不向系统请求横竖屏轴旋转，
        // 避免右侧播放页点全屏时把整块物理屏幕（连同左侧动态等窗口）一起旋转或锁死方向。
        val nextFullscreen = !isFullscreenMode
        onFullscreenRequestChange(
            if (nextFullscreen) VideoDetailFullscreenRequest.Default
            else VideoDetailFullscreenRequest.None
        )
        onManualPortraitHoldActiveChange(false)
        activity.applyPlayerRequestedOrientation(
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED,
            displayContext = displayContext,
        )
        return
    }
    if (isOrientationDrivenFullscreen && isInMultiWindowMode && isFullscreenMode) {
        onFullscreenRequestChange(VideoDetailFullscreenRequest.None)
        if (appOrientationPolicy == com.android.purebilibili.core.store.AppOrientationPolicy.FOLLOW_SYSTEM) {
            onManualPortraitHoldActiveChange(false)
            activity.applyPlayerRequestedOrientation(
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED,
                displayContext = displayContext,
            )
        } else {
            onManualPortraitHoldActiveChange(true)
            activity.applyPlayerRequestedOrientation(
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
                displayContext = displayContext,
            )
        }
        return
    }

    if (!isOrientationDrivenFullscreen) {
        val nextRequestedFullscreen = !isFullscreenMode
        onFullscreenRequestChange(
            if (nextRequestedFullscreen) VideoDetailFullscreenRequest.Default
            else VideoDetailFullscreenRequest.None
        )
        if (!nextRequestedFullscreen) {
            if (appOrientationPolicy == com.android.purebilibili.core.store.AppOrientationPolicy.LOCK_LANDSCAPE) {
                activity.applyPlayerRequestedOrientation(
                    requestedOrientation = resolveCurrentExactLandscapeOrientation(activity.requestedOrientation)
                        ?: ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
                    displayContext = displayContext,
                )
            } else if (
                appOrientationPolicy == com.android.purebilibili.core.store.AppOrientationPolicy.AUTO &&
                isCompactDevice &&
                fullscreenMode == com.android.purebilibili.core.store.FullscreenMode.VERTICAL
            ) {
                activity.applyPlayerRequestedOrientation(
                    requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
                    displayContext = displayContext,
                )
            } else if (
                isLandscapeRequestedOrientation(activity.requestedOrientation) ||
                fullscreenMode == com.android.purebilibili.core.store.FullscreenMode.VERTICAL
            ) {
                activity.applyPlayerRequestedOrientation(
                    requestedOrientation = if (
                        appOrientationPolicy == com.android.purebilibili.core.store.AppOrientationPolicy.AUTO &&
                        isCompactDevice &&
                        !effectiveHorizontalAdaptation
                    ) {
                        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    } else {
                        ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    },
                    displayContext = displayContext,
                )
            }
        }
        return
    }

    if (isFullscreenMode) {
        onFullscreenRequestChange(VideoDetailFullscreenRequest.None)
        val holdPortrait = shouldHoldPortraitAfterPhoneExit(appOrientationPolicy, systemAutoRotateEnabled)
        onManualPortraitHoldActiveChange(holdPortrait)
        val exitOrientation = if (holdPortrait) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            else com.android.purebilibili.core.util.resolveAppBaseRequestedOrientation(appOrientationPolicy)
        if (activity.applyPlayerRequestedOrientation(
                requestedOrientation = exitOrientation,
                displayContext = displayContext,
            )
        ) {
            onOrientationApplied?.invoke(
                if (holdPortrait || exitOrientation == ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED) {
                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                } else {
                    exitOrientation
                }
            )
        }
        return
    }

    val targetOrientation = resolvePhoneFullscreenEnterOrientation(
        fullscreenMode = fullscreenMode,
        isVerticalVideo = isVerticalVideo,
        preferPortraitForFlatFoldable = preferPortraitForFlatFoldable
    ) ?: ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

    onFullscreenRequestChange(
        if (targetOrientation == ActivityInfo.SCREEN_ORIENTATION_PORTRAIT) {
            VideoDetailFullscreenRequest.SingleVideoPortrait
        } else {
            VideoDetailFullscreenRequest.Default
        }
    )
    onManualPortraitHoldActiveChange(false)
    if (activity.applyPlayerRequestedOrientation(
            requestedOrientation = targetOrientation,
            displayContext = displayContext,
        )
    ) {
        onOrientationApplied?.invoke(targetOrientation)
    }
}

internal fun resolveNextPlayerHeightOffset(
    currentOffsetPx: Float,
    deltaPx: Float,
    minOffsetPx: Float,
    maxOffsetPx: Float = 0f,
    minUpdateDeltaPx: Float = 0.75f
): Float? {
    if (abs(deltaPx) < minUpdateDeltaPx) return null
    val nextOffset = (currentOffsetPx + deltaPx).coerceIn(minOffsetPx, maxOffsetPx)
    return if (abs(nextOffset - currentOffsetPx) < minUpdateDeltaPx) {
        null
    } else {
        nextOffset
    }
}

internal fun resolveIsPlayerCollapsed(
    swipeHidePlayerEnabled: Boolean,
    playerHeightOffsetPx: Float,
    videoHeightPx: Float,
    collapseTolerancePx: Float = 10f
): Boolean {
    if (!swipeHidePlayerEnabled || videoHeightPx <= collapseTolerancePx) return false
    return playerHeightOffsetPx <= (-videoHeightPx + collapseTolerancePx)
}

internal fun resolveIsPlaybackPausedForCollapse(
    playWhenReady: Boolean,
    playbackState: Int
): Boolean {
    // 播放结束后 Media3 可能仍保留 playWhenReady=true，但对折叠交互来说它已是静止态。
    // 其余情况仍按用户暂停意图判断，避免把缓冲态误判为“暂停时可缩小”。
    return playbackState == Player.STATE_ENDED || !playWhenReady
}

internal fun shouldUseTabletVideoLayout(
    isExpandedScreen: Boolean,
    isTabletDevice: Boolean
): Boolean {
    return isExpandedScreen && isTabletDevice
}

internal fun shouldUseOrientationDrivenFullscreen(
    isCompactDevice: Boolean
): Boolean {
    return isCompactDevice
}

internal fun shouldRotateToPortraitOnSplitBack(
    useTabletLayout: Boolean,
    isCompactDevice: Boolean,
    orientation: Int,
    horizontalAdaptationEnabled: Boolean = false,
    appOrientationPolicy: com.android.purebilibili.core.store.AppOrientationPolicy =
        com.android.purebilibili.core.store.AppOrientationPolicy.AUTO,
): Boolean {
    if (appOrientationPolicy != com.android.purebilibili.core.store.AppOrientationPolicy.AUTO) {
        return false
    }
    return !horizontalAdaptationEnabled &&
        useTabletLayout &&
        isCompactDevice &&
        orientation == Configuration.ORIENTATION_LANDSCAPE
}

internal fun shouldShowDetachedVideoCommentThreadHost(
    useTabletLayout: Boolean
): Boolean {
    return !useTabletLayout
}

internal fun resolveVideoDetailCommentThreadHostMainSheetVisible(
    useEmbeddedPresentation: Boolean,
    subReplyVisible: Boolean
): Boolean {
    // 楼中楼直接覆盖在视频详情页上方，不额外铺设一层“主评论列表”，
    // 从而在预测返回手势过程中直接露出底层的原视频详情页（保留“简介/评论/发弹幕”栏与原本的滚动位置）。
    return false
}

internal fun shouldForceInitializeDetachedCommentThreadHostForRoute(
    routeCommentRootRpid: Long,
    aid: Long,
    hasHandledRouteComment: Boolean
): Boolean {
    return routeCommentRootRpid > 0L && aid > 0L && !hasHandledRouteComment
}

internal fun shouldApplyPhoneAutoRotatePolicy(
    isCompactDevice: Boolean
): Boolean {
    return isCompactDevice
}

internal fun resolveVideoDetailFullscreenMode(
    isOrientationDrivenFullscreen: Boolean,
    isLandscape: Boolean,
    userRequestedFullscreen: Boolean,
    isInMultiWindowMode: Boolean,
    manualPortraitHoldActive: Boolean = false,
    isPortraitFullscreen: Boolean = false,
): Boolean {
    if (isPortraitFullscreen) return false
    if (!isOrientationDrivenFullscreen) return userRequestedFullscreen
    // In freeform/split-screen the user toggle is authoritative while Android applies
    // the requested orientation. Do not let stale landscape config re-enter fullscreen.
    if (isInMultiWindowMode || manualPortraitHoldActive) return userRequestedFullscreen
    return isLandscape
}

internal fun resolveActiveVideoDimension(
    info: com.android.purebilibili.data.model.response.ViewInfo?,
    targetCid: Long,
): com.android.purebilibili.data.model.response.Dimension? {
    if (info == null) return null
    if (targetCid > 0L) {
        info.pages.firstOrNull { it.cid == targetCid }
            ?.dimension
            ?.takeIf { it.width > 0 && it.height > 0 }
            ?.let { return it }
    }
    return info.dimension?.takeIf { it.width > 0 && it.height > 0 }
}

/**
 * 解析当前视频的已知竖屏状态：
 * 1. 播放器实际解码出的视频帧尺寸（真值，防止接口 dimension/rotate 异常导致误判）；
 * 2. 当前分 P 或稿件接口返回的真实 dimension（覆盖路由传入的软提示）；
 * 3. 路由携带的初始竖屏提示（仅在当前稿件尚未拿到真实尺寸前兜底）。
 */
internal fun resolveKnownVerticalVideo(
    decodedPlayerVertical: Boolean?,
    apiDimension: com.android.purebilibili.data.model.response.Dimension?,
    isRouteInitialVideo: Boolean,
    initialVerticalFromRoute: Boolean,
): Boolean? = when {
    decodedPlayerVertical != null -> decodedPlayerVertical
    apiDimension != null && apiDimension.width > 0 && apiDimension.height > 0 -> apiDimension.isVertical
    isRouteInitialVideo && initialVerticalFromRoute -> true
    else -> null
}

internal fun shouldProvideFullscreenCommentPanel(
    isFullscreenMode: Boolean,
    isPipMode: Boolean,
    isPortraitFullscreen: Boolean,
): Boolean = isFullscreenMode && !isPipMode && !isPortraitFullscreen

internal fun resolvePhoneFullscreenEnterOrientation(
    fullscreenMode: com.android.purebilibili.core.store.FullscreenMode,
    isVerticalVideo: Boolean,
    preferPortraitForFlatFoldable: Boolean = false
): Int? {
    return when (fullscreenMode) {
        com.android.purebilibili.core.store.FullscreenMode.NONE -> null
        com.android.purebilibili.core.store.FullscreenMode.VERTICAL -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        com.android.purebilibili.core.store.FullscreenMode.HORIZONTAL -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        com.android.purebilibili.core.store.FullscreenMode.AUTO -> {
            if (isVerticalVideo || preferPortraitForFlatFoldable) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
    }
}

internal fun shouldKeepManualFullscreenRequest(
    manualFullscreenRequested: Boolean,
    hasEnteredFullscreenDuringRequest: Boolean,
    isFullscreenMode: Boolean
): Boolean {
    if (!manualFullscreenRequested) return false
    if (isFullscreenMode) return true
    return !hasEnteredFullscreenDuringRequest
}

@Composable
internal fun ManualFullscreenRequestLifecycleEffect(
    manualFullscreenRequested: Boolean,
    isFullscreenMode: Boolean,
    requestEnvironmentKey: Any? = Unit,
    onReleaseManualFullscreenRequest: () -> Unit
) {
    var hasEnteredFullscreenDuringRequest by rememberSaveable(requestEnvironmentKey) {
        mutableStateOf(false)
    }
    val latestOnReleaseManualFullscreenRequest by rememberUpdatedState(
        onReleaseManualFullscreenRequest
    )

    LaunchedEffect(requestEnvironmentKey, manualFullscreenRequested, isFullscreenMode) {
        if (manualFullscreenRequested && isFullscreenMode) {
            hasEnteredFullscreenDuringRequest = true
            return@LaunchedEffect
        }

        if (
            !shouldKeepManualFullscreenRequest(
                manualFullscreenRequested = manualFullscreenRequested,
                hasEnteredFullscreenDuringRequest = hasEnteredFullscreenDuringRequest,
                isFullscreenMode = isFullscreenMode
            )
        ) {
            if (manualFullscreenRequested) {
                latestOnReleaseManualFullscreenRequest()
            }
            hasEnteredFullscreenDuringRequest = false
        }
    }
}

internal fun resolvePhoneVideoRequestedOrientation(
    autoRotateEnabled: Boolean,
    fullscreenMode: com.android.purebilibili.core.store.FullscreenMode,
    isCompactDevice: Boolean,
    isOrientationDrivenFullscreen: Boolean,
    isFullscreenMode: Boolean,
    manualFullscreenRequested: Boolean = false,
    manualPortraitHoldActive: Boolean = false,
    isVerticalVideo: Boolean = false,
    isPortraitFullscreen: Boolean = false,
    currentRequestedOrientation: Int? = null,
    isInMultiWindowMode: Boolean = false,
    isInPictureInPictureMode: Boolean = false,
    preferPortraitForFlatFoldable: Boolean = false,
    preserveExactLandscapeSide: Boolean = true,
    isCurrentlyLandscape: Boolean = false,
    systemAutoRotateEnabled: Boolean = autoRotateEnabled,
    appOrientationPolicy: com.android.purebilibili.core.store.AppOrientationPolicy =
        com.android.purebilibili.core.store.AppOrientationPolicy.AUTO,
): Int? {
    // A size class alone can classify a tablet or a large phone as a foldable. Keep this
    // preference out of compact layouts even if an upstream caller misclassifies the device.
    val preferPortraitForFoldableInnerScreen =
        !isCompactDevice && preferPortraitForFlatFoldable
    // Player/API dimensions describe the encoded video, not the requested device posture. On a
    // tablet they must never turn a manual landscape fullscreen request into portrait (metadata
    // may be stale or rotated). Video-directed orientation remains a phone-only behavior.
    val isVerticalVideoForOrientation = isCompactDevice && isVerticalVideo
    // PiliPlus Android also requests the physical orientation inside resizable system
    // windows. Keep that path for compact devices; only PiP has its own aspect-ratio policy.
    if ((isInMultiWindowMode && !isCompactDevice) || isInPictureInPictureMode) {
        return null
    }
    // 竖屏刷视频是独立沉浸体验，不在这里写入 requestedOrientation。
    if (isPortraitFullscreen) {
        return null
    }
    if (appOrientationPolicy == com.android.purebilibili.core.store.AppOrientationPolicy.LOCK_LANDSCAPE) {
        if (isInMultiWindowMode) return null
        return resolveCurrentExactLandscapeOrientation(currentRequestedOrientation)
            ?: ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }
    // Freeform bounds can still report landscape from the previous window. A normal
    // phone detail entry stays portrait until the user explicitly enters fullscreen.
    if (isInMultiWindowMode && isCompactDevice &&
        !isFullscreenMode && !manualFullscreenRequested
    ) {
        return if (appOrientationPolicy == com.android.purebilibili.core.store.AppOrientationPolicy.FOLLOW_SYSTEM) {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }
    if (!shouldApplyPhoneAutoRotatePolicy(isCompactDevice)) {
        return when {
            isFullscreenMode || manualFullscreenRequested -> {
                val fullscreenOrientation = resolvePhoneFullscreenEnterOrientation(
                    fullscreenMode = fullscreenMode,
                    isVerticalVideo = isVerticalVideoForOrientation,
                    preferPortraitForFlatFoldable = preferPortraitForFoldableInnerScreen
                )
                resolveStableOrientationWhenAutoRotateDisabled(
                    requestedOrientation = fullscreenOrientation,
                    currentRequestedOrientation = currentRequestedOrientation,
                    autoRotateEnabled = autoRotateEnabled || systemAutoRotateEnabled
                )
            }
            appOrientationPolicy == com.android.purebilibili.core.store.AppOrientationPolicy.AUTO &&
                autoRotateEnabled -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
            else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
    if (fullscreenMode == com.android.purebilibili.core.store.FullscreenMode.NONE) {
        return null
    }
    if (fullscreenMode == com.android.purebilibili.core.store.FullscreenMode.VERTICAL) {
        return if (appOrientationPolicy == com.android.purebilibili.core.store.AppOrientationPolicy.FOLLOW_SYSTEM) {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }
    if (appOrientationPolicy == com.android.purebilibili.core.store.AppOrientationPolicy.FOLLOW_SYSTEM) {
        if (manualPortraitHoldActive && systemAutoRotateEnabled && isOrientationDrivenFullscreen) {
            return ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        return if (manualFullscreenRequested) {
            val fullscreenOrientation = resolvePhoneFullscreenEnterOrientation(
                fullscreenMode = fullscreenMode,
                isVerticalVideo = isVerticalVideo,
                preferPortraitForFlatFoldable = preferPortraitForFoldableInnerScreen
            ) ?: ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            preserveCurrentExactLandscapeSideWhileFullscreen(
                requestedOrientation = fullscreenOrientation,
                currentRequestedOrientation = currentRequestedOrientation,
                isFullscreenMode = isFullscreenMode || manualFullscreenRequested,
                preserveExactLandscapeSide = preserveExactLandscapeSide,
            )
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
    if (!isOrientationDrivenFullscreen) {
        return null
    }
    if (manualPortraitHoldActive) {
        return ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }
    if (resolveEffectivePhoneAutoRotateEnabled(
            autoRotateEnabled = autoRotateEnabled,
            manualPortraitHoldActive = manualPortraitHoldActive
        )
    ) {
        return when {
            manualFullscreenRequested -> {
                val fullscreenOrientation = resolvePhoneFullscreenEnterOrientation(
                    fullscreenMode = fullscreenMode,
                    isVerticalVideo = isVerticalVideo,
                    preferPortraitForFlatFoldable = preferPortraitForFoldableInnerScreen
                ) ?: ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                preserveCurrentExactLandscapeSideWhileFullscreen(
                    requestedOrientation = fullscreenOrientation,
                    currentRequestedOrientation = currentRequestedOrientation,
                    isFullscreenMode = isFullscreenMode || manualFullscreenRequested,
                    preserveExactLandscapeSide = preserveExactLandscapeSide,
                )
            }
            // Preserve the listener's physical side across fullscreen configuration updates.
            // Releasing it to SENSOR_LANDSCAPE can snap back on phone ROMs too.
            isFullscreenMode -> preserveCurrentExactLandscapeSideWhileFullscreen(
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
                currentRequestedOrientation = currentRequestedOrientation,
                isFullscreenMode = true,
                preserveExactLandscapeSide = preserveExactLandscapeSide,
            )
            // Configuration describes the current window orientation. Display rotation is
            // relative to the display's natural orientation and cannot identify a fixed
            // landscape side across foldables and vendor rotation configurations. Keep
            // sensor ownership until the orientation listener has selected an exact side.
            isCurrentlyLandscape ->
                resolveCurrentExactLandscapeOrientation(currentRequestedOrientation)
                    ?: ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            else -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }
    return if (manualFullscreenRequested) {
        val fullscreenOrientation = resolvePhoneFullscreenEnterOrientation(
            fullscreenMode = fullscreenMode,
            isVerticalVideo = isVerticalVideo,
            preferPortraitForFlatFoldable = preferPortraitForFoldableInnerScreen
        ) ?: ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        // The app switch controls portrait/fullscreen transitions. A manual fullscreen
        // still follows both landscape sides when system rotation is enabled.
        if (autoRotateEnabled || systemAutoRotateEnabled) {
            preserveCurrentExactLandscapeSideWhileFullscreen(
                requestedOrientation = fullscreenOrientation,
                currentRequestedOrientation = currentRequestedOrientation,
                isFullscreenMode = isFullscreenMode || manualFullscreenRequested,
                preserveExactLandscapeSide = preserveExactLandscapeSide,
            )
        } else {
            resolveStableOrientationWhenAutoRotateDisabled(
                requestedOrientation = fullscreenOrientation,
                currentRequestedOrientation = currentRequestedOrientation,
                autoRotateEnabled = false
            )
        }
    } else if (systemAutoRotateEnabled) {
        // 系统自动旋转已开启且用户未手动锁竖屏或强制横屏时，交还系统方向（UNSPECIFIED），
        // 由系统自然处理横竖屏双向切换，不再无条件锁死竖屏。
        ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    } else {
        // 系统与应用自动横竖屏均关闭时，内嵌播放固定竖屏并清理残留的横屏方向请求。
        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }
}

private fun resolveStableOrientationWhenAutoRotateDisabled(
    requestedOrientation: Int?,
    currentRequestedOrientation: Int?,
    autoRotateEnabled: Boolean
): Int? {
    if (
        autoRotateEnabled ||
        requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    ) {
        return requestedOrientation
    }
    // 无精确侧时交给传感器选边，避免固定 LANDSCAPE 把方向翻到另一侧。
    return resolveCurrentExactLandscapeOrientation(currentRequestedOrientation)
        ?: ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
}

internal fun resolvePhoneAutoRotateRequestedOrientation(
    orientationDegrees: Int,
    isCurrentlyLandscape: Boolean,
    useExactLandscapeSide: Boolean = true,
    allowPortraitTransitions: Boolean = true,
    landscapeHoldEnabled: Boolean = false,
    portraitSnapDegrees: Int = 25,
    landscapeEnterMinDegrees: Int = 60,
    landscapeEnterMaxDegrees: Int = 120,
    landscapeKeepMinDegrees: Int = 40,
    landscapeKeepMaxDegrees: Int = 140,
    manualFullscreenRequested: Boolean = false,
): Int? {
    if (orientationDegrees == OrientationEventListener.ORIENTATION_UNKNOWN) return null
    val normalized = ((orientationDegrees % 360) + 360) % 360

    val uprightPortraitStable = isPhoneOrientationUprightPortraitStable(
        orientationDegrees = normalized,
        portraitSnapDegrees = portraitSnapDegrees
    )
    val portraitStable = isPhoneOrientationPortraitStable(
        orientationDegrees = normalized,
        portraitSnapDegrees = portraitSnapDegrees
    )
    val exactLandscapeEntry = resolveExactLandscapeOrientation(
        orientationDegrees = normalized,
        minLeftSideTopDegrees = landscapeEnterMinDegrees,
        maxLeftSideTopDegrees = landscapeEnterMaxDegrees,
        minRightSideTopDegrees = landscapeEnterMinDegrees + 180,
        maxRightSideTopDegrees = landscapeEnterMaxDegrees + 180
    )
    val exactLandscapeKeep = resolveExactLandscapeOrientation(
        orientationDegrees = normalized,
        minLeftSideTopDegrees = landscapeKeepMinDegrees,
        maxLeftSideTopDegrees = landscapeKeepMaxDegrees,
        minRightSideTopDegrees = landscapeKeepMinDegrees + 180,
        maxRightSideTopDegrees = landscapeKeepMaxDegrees + 180
    )

    // 按钮可以先把窗口转横。只有手机进入横持角度才解除保护，不能用较宽的保持区间。
    if (manualFullscreenRequested) {
        if (exactLandscapeEntry == null) return null
        return if (useExactLandscapeSide) exactLandscapeEntry else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }

    return when {
        // Track the physical side on phones and foldable covers. Some ROMs stop following
        // SENSOR_LANDSCAPE after entry; exact requests keep both sides reachable.
        isCurrentlyLandscape && exactLandscapeKeep != null -> if (useExactLandscapeSide) {
            exactLandscapeKeep
        } else {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        // Already landscape: only 0° exits to portrait. 180° is the midpoint of a
        // landscape-to-landscape flip; treating it as portrait makes cover screens
        // recognize the other side, then snap back to the original 90° landscape.
        // 横屏保持开启时不因倾回竖屏退出横屏，仅手动退出（manualPortraitHold）返回竖屏。
        isCurrentlyLandscape && uprightPortraitStable && allowPortraitTransitions && !landscapeHoldEnabled ->
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        !isCurrentlyLandscape && portraitStable && allowPortraitTransitions ->
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        !isCurrentlyLandscape && exactLandscapeEntry != null -> if (useExactLandscapeSide) {
            exactLandscapeEntry
        } else {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        else -> null
    }
}

internal const val PHONE_AUTO_ROTATE_LANDSCAPE_SETTLE_MS = 500L

internal fun resolvePhoneAutoRotateRemainingSettleMs(
    candidateOrientation: Int?,
    lastLandscapeAppliedAtMs: Long?,
    nowMs: Long,
    landscapeSettleMs: Long = PHONE_AUTO_ROTATE_LANDSCAPE_SETTLE_MS,
    lastPortraitAppliedAtMs: Long? = null,
    portraitSettleMs: Long = PHONE_AUTO_ROTATE_LANDSCAPE_SETTLE_MS,
): Long {
    if (candidateOrientation == null) return 0L
    if (
        candidateOrientation == ActivityInfo.SCREEN_ORIENTATION_PORTRAIT &&
        lastLandscapeAppliedAtMs != null
    ) {
        return (landscapeSettleMs - (nowMs - lastLandscapeAppliedAtMs)).coerceAtLeast(0L)
    }
    if (
        isLandscapeRequestedOrientation(candidateOrientation) &&
        lastPortraitAppliedAtMs != null
    ) {
        return (portraitSettleMs - (nowMs - lastPortraitAppliedAtMs)).coerceAtLeast(0L)
    }
    return 0L
}

internal fun resolvePhoneAutoRotateTargetToApply(
    candidateOrientation: Int?,
    lastLandscapeAppliedAtMs: Long?,
    nowMs: Long,
    landscapeSettleMs: Long = PHONE_AUTO_ROTATE_LANDSCAPE_SETTLE_MS,
    lastPortraitAppliedAtMs: Long? = null,
    portraitSettleMs: Long = PHONE_AUTO_ROTATE_LANDSCAPE_SETTLE_MS,
): Int? {
    if (candidateOrientation == null) return null
    val remainingSettleMs = resolvePhoneAutoRotateRemainingSettleMs(
        candidateOrientation = candidateOrientation,
        lastLandscapeAppliedAtMs = lastLandscapeAppliedAtMs,
        nowMs = nowMs,
        landscapeSettleMs = landscapeSettleMs,
        lastPortraitAppliedAtMs = lastPortraitAppliedAtMs,
        portraitSettleMs = portraitSettleMs,
    )
    if (remainingSettleMs > 0L) return null
    return candidateOrientation
}

internal fun resolveCurrentExactLandscapeOrientation(
    currentRequestedOrientation: Int?,
): Int? {
    when (currentRequestedOrientation) {
        ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
        ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE -> return currentRequestedOrientation
    }
    return null
}

private fun preserveCurrentExactLandscapeSideWhileFullscreen(
    requestedOrientation: Int,
    currentRequestedOrientation: Int?,
    isFullscreenMode: Boolean,
    preserveExactLandscapeSide: Boolean,
): Int {
    if (
        !preserveExactLandscapeSide ||
        !isFullscreenMode ||
        requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    ) {
        return requestedOrientation
    }
    return resolveCurrentExactLandscapeOrientation(
        currentRequestedOrientation = currentRequestedOrientation,
    ) ?: requestedOrientation
}

private fun resolveExactLandscapeOrientation(
    orientationDegrees: Int,
    minLeftSideTopDegrees: Int,
    maxLeftSideTopDegrees: Int,
    minRightSideTopDegrees: Int,
    maxRightSideTopDegrees: Int
): Int? {
    return when {
        withinWrappedRange(
            orientationDegrees,
            minLeftSideTopDegrees,
            maxLeftSideTopDegrees
        ) -> ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
        withinWrappedRange(
            orientationDegrees,
            minRightSideTopDegrees,
            maxRightSideTopDegrees
        ) -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        else -> null
    }
}

internal fun isLandscapeRequestedOrientation(requestedOrientation: Int): Boolean {
    return requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE ||
        requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE ||
        requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
}

/**
 * 详情页/全屏路径会写入的横屏锁。连切相关视频时若把这类值当成「进入前方向」快照，
 * 退出会再次写回横屏，导致首页也横屏。
 */
internal fun isVideoDrivenLandscapeOrientationLock(requestedOrientation: Int): Boolean {
    return requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE ||
        requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE ||
        requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE ||
        requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
}

/**
 * 进入详情时记录「离开后应恢复」的方向。已是视频横屏锁时改记 UNSPECIFIED，
 * 避免旧详情 dispose 延迟恢复前、新详情把横屏锁当成入口快照。
 */
internal fun resolveVideoDetailEntryOrientationSnapshot(
    currentRequestedOrientation: Int?
): Int {
    val current = currentRequestedOrientation
        ?: return ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    return if (isVideoDrivenLandscapeOrientationLock(current)) {
        ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    } else {
        current
    }
}

internal fun resolveEffectivePhoneAutoRotateEnabled(
    autoRotateEnabled: Boolean,
    manualPortraitHoldActive: Boolean
): Boolean {
    return autoRotateEnabled && !manualPortraitHoldActive
}

/**
 * A fullscreen-button press may force landscape while the phone is still physically upright.
 * Do not interpret that already-existing portrait posture as a rotate-back gesture. Once the
 * sensor observes a real landscape posture, the manual intent is released and normal automatic
 * portrait exit is enabled again.
 */
internal fun shouldAllowPhoneSensorPortraitTransition(
    autoRotateEnabled: Boolean,
    manualFullscreenRequested: Boolean,
): Boolean = autoRotateEnabled && !manualFullscreenRequested

internal fun shouldReleaseManualFullscreenRequestAfterSensorTarget(
    manualFullscreenRequested: Boolean,
    sensorTargetOrientation: Int?,
    autoRotateEnabled: Boolean = true,
): Boolean = autoRotateEnabled && manualFullscreenRequested &&
    sensorTargetOrientation != null &&
    isLandscapeRequestedOrientation(sensorTargetOrientation)

internal fun shouldObservePhoneAutoRotate(
    autoRotateEnabled: Boolean,
    isCompactDevice: Boolean,
    isOrientationDrivenFullscreen: Boolean,
    fullscreenMode: com.android.purebilibili.core.store.FullscreenMode,
    manualPortraitHoldActive: Boolean,
    isInMultiWindowMode: Boolean = false,
    isInPictureInPictureMode: Boolean = false,
    isPortraitFullscreen: Boolean = false,
    observeWhenAutoRotateDisabled: Boolean = false,
    isFullscreenMode: Boolean = false,
    manualFullscreenRequested: Boolean = false,
    systemAutoRotateEnabled: Boolean = true,
): Boolean {
    if (!systemAutoRotateEnabled && !autoRotateEnabled) return false
    // A cover display may be classified as a compact phone when its metrics refresh.
    // Keep tracking both landscape sides throughout fullscreen, regardless of that label.
    // Even with the app's auto-rotate switch off, an explicit fullscreen exit holds
    // portrait until the device is upright. Keep observing long enough to release it.
    if (!autoRotateEnabled && !observeWhenAutoRotateDisabled && !isFullscreenMode &&
        !manualFullscreenRequested && !manualPortraitHoldActive) return false
    if (isInMultiWindowMode || isInPictureInPictureMode) return false
    // BiliPai-style: vertical immersive FS is not kicked by gravity / sensor landscape.
    if (isPortraitFullscreen) return false
    if (!shouldApplyPhoneAutoRotatePolicy(isCompactDevice)) return false
    if (!isOrientationDrivenFullscreen) return false
    if (fullscreenMode == com.android.purebilibili.core.store.FullscreenMode.NONE) return false
    if (fullscreenMode == com.android.purebilibili.core.store.FullscreenMode.VERTICAL) return false
    return true
}

internal fun shouldReleasePhoneManualPortraitHold(
    orientationDegrees: Int,
    portraitSnapDegrees: Int = 25
): Boolean {
    if (orientationDegrees == OrientationEventListener.ORIENTATION_UNKNOWN) return false
    // 仅在真正竖直回正（0° ± snap）时释放手动竖屏保持；180° 倒置可能是横屏翻转中点，不得误释放。
    return isPhoneOrientationUprightPortraitStable(
        orientationDegrees = orientationDegrees,
        portraitSnapDegrees = portraitSnapDegrees
    )
}

private fun isPhoneOrientationUprightPortraitStable(
    orientationDegrees: Int,
    portraitSnapDegrees: Int
): Boolean {
    val normalized = ((orientationDegrees % 360) + 360) % 360
    return withinWrappedRange(normalized, 0, portraitSnapDegrees) ||
        withinWrappedRange(normalized, 360 - portraitSnapDegrees, 359)
}

private fun isPhoneOrientationPortraitStable(
    orientationDegrees: Int,
    portraitSnapDegrees: Int
): Boolean {
    val normalized = ((orientationDegrees % 360) + 360) % 360
    return isPhoneOrientationUprightPortraitStable(normalized, portraitSnapDegrees) ||
        withinWrappedRange(normalized, 180 - portraitSnapDegrees, 180 + portraitSnapDegrees)
}

private fun withinWrappedRange(
    value: Int,
    min: Int,
    max: Int
): Boolean {
    return if (min <= max) {
        value in min..max
    } else {
        value >= min || value <= max
    }
}

internal fun resolveVideoDetailExitRequestedOrientation(
    originalRequestedOrientation: Int?
): Int {
    val original = originalRequestedOrientation
        ?: return ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    return if (isVideoDrivenLandscapeOrientationLock(original)) {
        ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    } else {
        original
    }
}

internal fun shouldEnablePortraitExperience(): Boolean {
    return true
}

/**
 * 评论底栏随翻页进度的可见度:Pager 位置距评论页每近一页,可见度线性上升。
 * 用于把布尔门控的二值弹出替换为跟手的淡入淡出(滑到一半即可见一半)。
 */
internal fun resolveVideoDetailCommentBarProgress(
    pagerPosition: Float,
    commentTabIndex: Int,
): Float = (1f - kotlin.math.abs(pagerPosition - commentTabIndex)).coerceIn(0f, 1f)

internal fun shouldShowVideoDetailBottomInteractionBar(
    useTabletLayout: Boolean,
    selectedTabIndex: Int,
    isFullscreenMode: Boolean,
    isPortraitFullscreen: Boolean,
    isCommentInputVisible: Boolean,
    isCommentThreadVisible: Boolean,
    isFavoriteFolderDialogVisible: Boolean,
    isExternalPlaylistQueueBarVisible: Boolean
): Boolean {
    return !useTabletLayout &&
        selectedTabIndex == VIDEO_CONTENT_COMMENT_TAB_INDEX &&
        !isFullscreenMode &&
        !isPortraitFullscreen &&
        !isCommentInputVisible &&
        !isFavoriteFolderDialogVisible &&
        !isExternalPlaylistQueueBarVisible
}

internal fun shouldShowVideoDetailActionButtons(): Boolean {
    return true
}

// VideoContentSection 已提取到 VideoContentSection.kt
// VideoTagsRow 和 VideoTagChip 也已提取到 VideoContentSection.kt
