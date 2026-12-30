package com.android.purebilibili.feature.video.screen

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.OrientationEventListener
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.android.purebilibili.core.store.AppOrientationPolicy
import com.android.purebilibili.core.store.FullscreenMode
import com.android.purebilibili.core.util.AppDisplayContext
import com.android.purebilibili.core.util.PlayerRotationSensitivity
import com.android.purebilibili.core.util.applyPlayerRequestedOrientation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun rememberSystemAutoRotateEnabled(
    context: Context = LocalContext.current,
): State<Boolean> {
    val rotationResolver = context.applicationContext.contentResolver
    val state = remember(rotationResolver) {
        mutableStateOf(
            Settings.System.getInt(
                rotationResolver,
                Settings.System.ACCELEROMETER_ROTATION,
                0,
            ) != 0
        )
    }
    DisposableEffect(rotationResolver) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                state.value = Settings.System.getInt(
                    rotationResolver,
                    Settings.System.ACCELEROMETER_ROTATION,
                    0,
                ) != 0
            }
        }
        rotationResolver.registerContentObserver(
            Settings.System.getUriFor(Settings.System.ACCELEROMETER_ROTATION),
            false,
            observer,
        )
        onDispose { rotationResolver.unregisterContentObserver(observer) }
    }
    return state
}

// 同一保护期只安排一次唤醒。到期后按最新角度和当时的窗口状态重新判断。
internal class PhoneRotationSettler(
    private val scope: CoroutineScope,
    private val reevaluate: (Int) -> Unit,
) {
    private var pending: Job? = null
    private var latestDegrees = 0

    fun deferIfNeeded(
        degrees: Int,
        candidate: Int?,
        nowMs: Long,
        lastLandscapeMs: Long?,
        lastPortraitMs: Long?,
    ): Boolean {
        val remaining = resolvePhoneAutoRotateRemainingSettleMs(
            candidateOrientation = candidate,
            lastLandscapeAppliedAtMs = lastLandscapeMs,
            lastPortraitAppliedAtMs = lastPortraitMs,
            nowMs = nowMs,
        )
        if (remaining == 0L) {
            cancel()
            return false
        }
        latestDegrees = degrees
        if (pending == null) {
            pending = scope.launch {
                delay(remaining)
                pending = null
                reevaluate(latestDegrees)
            }
        }
        return true
    }

    fun cancel() {
        pending?.cancel()
        pending = null
    }
}

@Composable
internal fun PhoneAutoRotateSensorEffect(
    activity: Activity?,
    displayContext: AppDisplayContext,
    enabled: Boolean,
    appOrientationPolicy: AppOrientationPolicy,
    autoRotateEnabled: Boolean,
    systemAutoRotateEnabled: Boolean,
    isOrientationDrivenFullscreen: Boolean,
    fullscreenMode: FullscreenMode = FullscreenMode.AUTO,
    isFullscreenMode: Boolean,
    manualFullscreenRequested: Boolean,
    manualPortraitHoldActive: Boolean,
    isInMultiWindowMode: Boolean,
    isInPictureInPictureMode: Boolean,
    isPortraitFullscreen: Boolean = false,
    landscapeHoldEnabled: Boolean,
    rotationSensitivity: PlayerRotationSensitivity,
    onReleaseManualPortraitHold: () -> Unit,
    onClearManualFullscreenRequest: () -> Unit,
    onSensorEnterLandscape: (() -> Unit)? = null,
    onSensorExitToPortrait: (() -> Unit)? = null,
    lastLandscapeAppliedAtMsState: MutableState<Long?> = remember { mutableStateOf(null) },
    lastPortraitAppliedAtMsState: MutableState<Long?> = remember { mutableStateOf(null) },
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateAsState()
    val windowInfo = LocalWindowInfo.current
    val isWindowFocused = windowInfo.isWindowFocused

    val shouldObserve = enabled &&
        activity != null &&
        lifecycleState.isAtLeast(Lifecycle.State.RESUMED) &&
        isWindowFocused &&
        isOrientationDrivenFullscreen &&
        shouldObservePhoneAutoRotate(
            autoRotateEnabled = autoRotateEnabled,
            isCompactDevice = isOrientationDrivenFullscreen,
            isOrientationDrivenFullscreen = isOrientationDrivenFullscreen,
            fullscreenMode = fullscreenMode,
            manualPortraitHoldActive = manualPortraitHoldActive,
            isInMultiWindowMode = isInMultiWindowMode,
            isInPictureInPictureMode = isInPictureInPictureMode,
            isPortraitFullscreen = isPortraitFullscreen,
            observeWhenAutoRotateDisabled = displayContext.isFoldableCoverWindow,
            isFullscreenMode = isFullscreenMode,
            manualFullscreenRequested = manualFullscreenRequested,
            systemAutoRotateEnabled = systemAutoRotateEnabled,
        )

    LaunchedEffect(shouldObserve) {
        if (!shouldObserve) {
            lastLandscapeAppliedAtMsState.value = null
            lastPortraitAppliedAtMsState.value = null
        }
    }

    val latestEnabled = rememberUpdatedState(enabled)
    LaunchedEffect(appOrientationPolicy, systemAutoRotateEnabled, manualPortraitHoldActive) {
        if (manualPortraitHoldActive && appOrientationPolicy == AppOrientationPolicy.FOLLOW_SYSTEM &&
            !systemAutoRotateEnabled
        ) {
            onReleaseManualPortraitHold()
        }
    }
    val latestHandBackToSystem = rememberUpdatedState(
        shouldHandManualFullscreenBackToSystem(
            appOrientationPolicy, systemAutoRotateEnabled, manualFullscreenRequested,
        )
    )
    val latestAutoRotateEnabled = rememberUpdatedState(autoRotateEnabled)
    val latestManualFullscreenRequested = rememberUpdatedState(manualFullscreenRequested)
    val latestManualPortraitHoldActive = rememberUpdatedState(manualPortraitHoldActive)
    val latestLandscapeHoldEnabled = rememberUpdatedState(autoRotateEnabled && landscapeHoldEnabled)
    val latestRotationSensitivity = rememberUpdatedState(
        if (autoRotateEnabled) rotationSensitivity else PlayerRotationSensitivity.STANDARD
    )
    val latestOrientationDriven = rememberUpdatedState(isOrientationDrivenFullscreen)
    val latestDisplayContext = rememberUpdatedState(displayContext)
    val latestOnReleaseManualPortraitHold = rememberUpdatedState(onReleaseManualPortraitHold)
    val latestOnClearManualFullscreenRequest = rememberUpdatedState(onClearManualFullscreenRequest)
    val latestOnSensorEnterLandscape = rememberUpdatedState(onSensorEnterLandscape)
    val latestOnSensorExitToPortrait = rememberUpdatedState(onSensorExitToPortrait)

    val scope = rememberCoroutineScope()
    DisposableEffect(
        context, activity, lifecycleOwner, shouldObserve, appOrientationPolicy, autoRotateEnabled,
        systemAutoRotateEnabled, manualFullscreenRequested, manualPortraitHoldActive, fullscreenMode,
    ) {
        val hostActivity = activity
        if (!shouldObserve || hostActivity == null) {
            return@DisposableEffect onDispose {}
        }

        val orientationListener = object : OrientationEventListener(context) {
            val settler = PhoneRotationSettler(scope, ::onOrientationChanged)

            override fun onOrientationChanged(orientation: Int) {
                if (
                    !latestEnabled.value ||
                    !lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) ||
                    !windowInfo.isWindowFocused ||
                    orientation == ORIENTATION_UNKNOWN
                ) {
                    settler.cancel()
                    return
                }

                val thresholds = latestRotationSensitivity.value.thresholds
                if (latestManualPortraitHoldActive.value) {
                    if (
                        shouldReleasePhoneManualPortraitHold(
                            orientationDegrees = orientation,
                            portraitSnapDegrees = thresholds.portraitSnap,
                        )
                    ) {
                        latestOnReleaseManualPortraitHold.value()
                    }
                    return
                }

                val sensorAutoRotate = latestAutoRotateEnabled.value
                val manualFullscreen = latestManualFullscreenRequested.value
                if (!sensorAutoRotate && !manualFullscreen) return

                val isCurrentlyLandscape =
                    hostActivity.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
                val candidate = resolvePhoneAutoRotateRequestedOrientation(
                    orientationDegrees = orientation,
                    isCurrentlyLandscape = isCurrentlyLandscape,
                    landscapeHoldEnabled = latestLandscapeHoldEnabled.value,
                    useExactLandscapeSide = latestOrientationDriven.value,
                    allowPortraitTransitions = shouldAllowPhoneSensorPortraitTransition(
                        autoRotateEnabled = sensorAutoRotate,
                        manualFullscreenRequested = manualFullscreen,
                    ),
                    portraitSnapDegrees = thresholds.portraitSnap,
                    landscapeEnterMinDegrees = thresholds.landscapeEnterMin,
                    landscapeEnterMaxDegrees = thresholds.landscapeEnterMax,
                    landscapeKeepMinDegrees = thresholds.landscapeKeepMin,
                    landscapeKeepMaxDegrees = thresholds.landscapeKeepMax,
                    manualFullscreenRequested = manualFullscreen,
                )
                // 保护期只推迟写入方向，横持动作必须立即确认，否则快速回正会被手动请求挡住。
                val handBackToSystem = latestHandBackToSystem.value
                val releaseManual = shouldReleaseManualFullscreenRequestAfterSensorTarget(
                    manualFullscreenRequested = manualFullscreen,
                    sensorTargetOrientation = candidate,
                    autoRotateEnabled = sensorAutoRotate || handBackToSystem,
                )
                if (releaseManual) {
                    latestOnClearManualFullscreenRequest.value()
                    if (handBackToSystem) return
                }
                val nowMs = SystemClock.elapsedRealtime()
                val deferred = settler.deferIfNeeded(
                    degrees = orientation,
                    candidate = candidate,
                    nowMs = nowMs,
                    lastLandscapeMs = lastLandscapeAppliedAtMsState.value,
                    lastPortraitMs = lastPortraitAppliedAtMsState.value,
                )
                if (deferred) return
                val targetToApply = candidate ?: return

                val applied = hostActivity.applyPlayerRequestedOrientation(
                    requestedOrientation = targetToApply,
                    displayContext = latestDisplayContext.value,
                )
                if (targetToApply == ActivityInfo.SCREEN_ORIENTATION_PORTRAIT) {
                    if (applied) {
                        latestOnClearManualFullscreenRequest.value()
                        latestOnSensorExitToPortrait.value?.invoke()
                        lastPortraitAppliedAtMsState.value = nowMs
                        lastLandscapeAppliedAtMsState.value = null
                    }
                } else if (isLandscapeRequestedOrientation(targetToApply)) {
                    if (applied) {
                        if (sensorAutoRotate) {
                            latestOnSensorEnterLandscape.value?.invoke()
                        }
                        lastLandscapeAppliedAtMsState.value = nowMs
                        lastPortraitAppliedAtMsState.value = null
                    }
                }
            }
        }

        if (orientationListener.canDetectOrientation()) {
            orientationListener.enable()
        }

        onDispose {
            orientationListener.settler.cancel()
            orientationListener.disable()
        }
    }
}

internal fun shouldObserveRetainedLandscapeRelease(
    active: Boolean,
    appOrientationPolicy: com.android.purebilibili.core.store.AppOrientationPolicy,
    currentRequestedOrientation: Int?,
): Boolean {
    if (!active) return false
    if (appOrientationPolicy == com.android.purebilibili.core.store.AppOrientationPolicy.LOCK_LANDSCAPE) {
        return false
    }
    return currentRequestedOrientation != null &&
        isVideoDrivenLandscapeOrientationLock(currentRequestedOrientation)
}

/**
 * 监听「横屏返回上一级并保持横屏」遗留在非播放器页面的横屏锁；
 * 当设备物理姿态竖直回正时立即释放回基础方向策略，避免首页卡死在横屏无法旋转。
 */
@Composable
internal fun ReleaseRetainedLandscapeOrientationEffect(
    activity: Activity?,
    active: Boolean,
    appOrientationPolicy: com.android.purebilibili.core.store.AppOrientationPolicy,
    retainedLandscapeTrigger: Int,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateAsState()
    val windowInfo = LocalWindowInfo.current
    val isWindowFocused = windowInfo.isWindowFocused
    val canObserve = active &&
        activity != null &&
        lifecycleState.isAtLeast(Lifecycle.State.RESUMED) &&
        isWindowFocused

    DisposableEffect(context, activity, canObserve, appOrientationPolicy, retainedLandscapeTrigger) {
        val hostActivity = activity
        if (
            !canObserve ||
            hostActivity == null ||
            !shouldObserveRetainedLandscapeRelease(
                active = active,
                appOrientationPolicy = appOrientationPolicy,
                currentRequestedOrientation = hostActivity.requestedOrientation,
            )
        ) {
            return@DisposableEffect onDispose {}
        }

        val orientationListener = object : OrientationEventListener(context) {
            override fun onOrientationChanged(orientation: Int) {
                if (
                    !lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) ||
                    !windowInfo.isWindowFocused ||
                    orientation == ORIENTATION_UNKNOWN
                ) return
                if (!isVideoDrivenLandscapeOrientationLock(hostActivity.requestedOrientation)) {
                    disable()
                    return
                }
                if (shouldReleasePhoneManualPortraitHold(orientationDegrees = orientation)) {
                    hostActivity.applyPlayerRequestedOrientation(
                        requestedOrientation = com.android.purebilibili.core.util.resolveAppBaseRequestedOrientation(
                            appOrientationPolicy
                        ),
                    )
                    disable()
                }
            }
        }

        if (orientationListener.canDetectOrientation()) {
            orientationListener.enable()
        }

        onDispose {
            orientationListener.disable()
        }
    }
}
