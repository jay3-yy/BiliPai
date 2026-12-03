package com.android.purebilibili.core.ui.foldable

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.SystemClock
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.AppHapticScene
import com.android.purebilibili.core.ui.AppRichHapticPattern
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.performance.LocalRuntimeVisualGuard
import com.android.purebilibili.core.ui.rememberRichHapticFeedback
import com.android.purebilibili.core.util.AppFoldPosture
import com.android.purebilibili.core.util.AppFoldableDisplayRole
import com.android.purebilibili.core.util.AppHingeOrientation
import com.android.purebilibili.core.util.AppWindowAdaptiveInfo
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.core.util.findFoldableHingeAngleSensors
import com.android.purebilibili.core.util.hasFoldableHingeAngleSensor
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private const val FOLDABLE_UNFOLD_LOG_TAG = "FoldableUnfold"
private const val FOLDABLE_UNFOLD_SENSOR_SAMPLING_US = 8_000
private const val FOLDABLE_UNFOLD_EYE_DISTANCE_MM = 520f
private const val FOLDABLE_UNFOLD_FINE_RECENT_WINDOW_MS = 1_000L

/**
 * 两遍可分离 AGSL 折叠屏磨砂玻璃折射着色器（Pass 1：沿折痕平行轴 1D 高斯模糊）：
 * - 折痕平行轴上每个像素到折痕的距离恒定，按距离计算的模糊半径几何精确；
 * - 25 点 1D 采样与 Pass 2 串联组成 625 点等效 2D 高斯，消除单遍随机盘采样的颗粒噪点；
 * - 未翻动侧与贴近折痕区域单点早退，避免无谓带宽开销。
 */
private const val FOLDABLE_UNFOLD_PASS1_AGSL = """
uniform shader content;
uniform float2 resolution;
uniform float tiltDegrees;
uniform float hingePos;
uniform float horizontalAxis;
uniform float paneSide;
uniform float blurSpread;
uniform float maxBlurRadiusPx;

half4 main(float2 fragCoord) {
    if (resolution.x <= 1.0 || resolution.y <= 1.0) {
        return content.eval(fragCoord);
    }
    float tilt = radians(clamp(tiltDegrees, 0.0, 42.0));
    if (tilt < 0.0005) {
        return content.eval(fragCoord);
    }

    float2 p = mix(fragCoord, fragCoord.yx, horizontalAxis);
    float side = mix(-1.0, 1.0, step(hingePos, p.x));
    if (paneSide * side < -0.5) {
        return content.eval(fragCoord);
    }

    float distFromHinge = abs(p.x - hingePos);
    float liftGap = distFromHinge * sin(tilt);
    float rawRadius = liftGap * blurSpread;
    float safeMaxR = max(maxBlurRadiusPx, 1.0);
    float radius = safeMaxR * (1.0 - exp(-rawRadius / safeMaxR));
    if (radius < 0.45) {
        return content.eval(fragCoord);
    }

    float2 parallelDir = mix(float2(0.0, 1.0), float2(1.0, 0.0), horizontalAxis);
    float stepPx = radius / 12.0;
    half4 center = content.eval(fragCoord);
    half3 accum = center.rgb;
    float weightSum = 1.0;

    for (int i = 1; i <= 12; i++) {
        float fi = float(i);
        float norm = fi / 12.0;
        float w = exp(-2.5 * norm * norm);
        float2 offset = parallelDir * (fi * stepPx);
        float2 c1 = clamp(fragCoord + offset, float2(1.0, 1.0), resolution - float2(1.0, 1.0));
        float2 c2 = clamp(fragCoord - offset, float2(1.0, 1.0), resolution - float2(1.0, 1.0));
        accum += (content.eval(c1).rgb + content.eval(c2).rgb) * half(w);
        weightSum += 2.0 * w;
    }

    return half4(accum / half(weightSum), center.a);
}
"""

/**
 * 两遍可分离 AGSL 折叠屏磨砂玻璃折射着色器（Pass 2：透视折角 + 沿折痕垂直轴 1D 高斯 + 光学衰减与折痕脊线）：
 * - 采样坐标按当前半屏侧夹紧到折痕边界，避免对侧清晰半屏内容跨折痕渗色；
 * - 去除未模糊红蓝通道混入，保持纯光学散射磨砂，消除深色文字紫绿彩边与锐边透出；
 * - 液态玻璃开启时仅增强折痕脊线高光与轻微雾面通透感，原生 MD3/Miuix 保持克制纯磨砂。
 */
private const val FOLDABLE_UNFOLD_PASS2_AGSL = """
uniform shader content;
uniform float2 resolution;
uniform float tiltDegrees;
uniform float hingePos;
uniform float eyePos;
uniform float eyeDistancePx;
uniform float horizontalAxis;
uniform float paneSide;
uniform float blurSpread;
uniform float maxBlurRadiusPx;
uniform float attenuationFactor;
uniform float minLightKeep;
uniform float creaseHighlightStrength;
uniform float creaseOnly;
uniform float isDarkTheme;
uniform float liquidGlassAccent;

half4 main(float2 fragCoord) {
    if (resolution.x <= 1.0 || resolution.y <= 1.0) {
        return content.eval(fragCoord);
    }
    float tilt = radians(clamp(tiltDegrees, 0.0, 42.0));
    if (tilt < 0.0005) {
        return content.eval(fragCoord);
    }

    float2 p = mix(fragCoord, fragCoord.yx, horizontalAxis);
    float2 bounds = mix(resolution, resolution.yx, horizontalAxis);

    float side = mix(-1.0, 1.0, step(hingePos, p.x));
    if (paneSide * side < -0.5) {
        return content.eval(fragCoord);
    }

    float distFromHinge = abs(p.x - hingePos);
    float halfSpan = max(max(hingePos, bounds.x - hingePos), 1.0);
    float tiltFactor = clamp(tilt / radians(32.0), 0.0, 1.0);
    float creaseNorm = distFromHinge / max(halfSpan * 0.032, 4.0);
    if (creaseOnly > 0.5 && creaseNorm > 3.0) {
        return content.eval(fragCoord);
    }
    float creaseBand = exp(-(creaseNorm * creaseNorm));
    float glassCreaseBoost = mix(1.0, 1.25, liquidGlassAccent);
    if (creaseOnly > 0.5) {
        half4 base = content.eval(fragCoord);
        float luma = float(dot(base.rgb, half3(0.299, 0.587, 0.114)));
        float darkSheenScale = mix(1.0, 0.34 + 0.48 * luma, isDarkTheme);
        float sheen = creaseBand * creaseHighlightStrength * glassCreaseBoost * darkSheenScale * tiltFactor;
        half3 rgb = base.rgb + half3(half(sheen)) * base.a;
        return half4(clamp(rgb, half3(0.0), half3(base.a)), base.a);
    }
    float edgeFraction = clamp(distFromHinge / halfSpan, 0.0, 1.0);

    float projectedX = hingePos + side * distFromHinge * cos(tilt);
    float liftGap = distFromHinge * sin(tilt);
    float depth = max(eyeDistancePx - liftGap * 0.72, eyeDistancePx * 0.35);

    float2 eye = float2(eyePos, bounds.y * 0.5);
    float2 glassPoint = float2(projectedX, p.y);
    float2 rawSampleAxis = eye + (glassPoint - eye) * (eyeDistancePx / depth);
    float minAxisX = mix(1.0, min(hingePos + 0.5, bounds.x - 1.0), step(0.0, side));
    float maxAxisX = mix(max(hingePos - 0.5, 1.0), bounds.x - 1.0, step(0.0, side));
    float2 clampedSampleAxis = float2(
        clamp(rawSampleAxis.x, minAxisX, maxAxisX),
        clamp(rawSampleAxis.y, 1.0, bounds.y - 1.0)
    );
    float2 sampleCoord = mix(clampedSampleAxis, clampedSampleAxis.yx, horizontalAxis);

    float rawRadius = liftGap * blurSpread;
    float safeMaxR = max(maxBlurRadiusPx, 1.0);
    float radius = safeMaxR * (1.0 - exp(-rawRadius / safeMaxR));

    float dimByRadius = exp(-attenuationFactor * radius);
    float edgeSoftVignette = 1.0 - 0.10 * edgeFraction * edgeFraction * tiltFactor;
    float lightKeep = clamp(dimByRadius * edgeSoftVignette, minLightKeep, 1.0);

    half4 sampleCenter = content.eval(sampleCoord);
    half srcAlpha = sampleCenter.a;

    if (radius < 0.45) {
        half3 baseRgb = sampleCenter.rgb;
        float luma = float(dot(baseRgb, half3(0.299, 0.587, 0.114)));
        float darkSheenScale = mix(1.0, 0.34 + 0.48 * luma, isDarkTheme);
        float creaseSheen = creaseBand * creaseHighlightStrength * glassCreaseBoost * darkSheenScale * tiltFactor;
        half3 crisp = baseRgb * half(lightKeep) + half3(half(creaseSheen)) * srcAlpha;
        return half4(clamp(crisp, half3(0.0), half3(srcAlpha)), srcAlpha);
    }

    float stepPx = radius / 12.0;
    half3 accum = sampleCenter.rgb;
    float weightSum = 1.0;

    for (int i = 1; i <= 12; i++) {
        float fi = float(i);
        float norm = fi / 12.0;
        float w = exp(-2.5 * norm * norm);
        float delta = fi * stepPx;
        float2 axis1 = float2(clamp(clampedSampleAxis.x + delta, minAxisX, maxAxisX), clampedSampleAxis.y);
        float2 axis2 = float2(clamp(clampedSampleAxis.x - delta, minAxisX, maxAxisX), clampedSampleAxis.y);
        float2 c1 = mix(axis1, axis1.yx, horizontalAxis);
        float2 c2 = mix(axis2, axis2.yx, horizontalAxis);
        accum += (content.eval(c1).rgb + content.eval(c2).rgb) * half(w);
        weightSum += 2.0 * w;
    }

    half3 frosted = accum / half(weightSum);

    float luma = float(dot(frosted, half3(0.299, 0.587, 0.114)));
    float darkSheenScale = mix(1.0, 0.34 + 0.48 * luma, isDarkTheme);
    float creaseSheen = creaseBand * creaseHighlightStrength * glassCreaseBoost * darkSheenScale * tiltFactor;
    float radiusBlend = smoothstep(0.45, 2.5, radius);
    float glassLiftBoost = mix(1.0, 1.35, liquidGlassAccent);
    float ambientLift = mix(0.036, 0.014, isDarkTheme) * glassLiftBoost * edgeFraction * tiltFactor * radiusBlend;
    float grainNoise = fract(sin(dot(fragCoord, float2(12.9898, 78.233))) * 43758.5453) - 0.5;
    float frostGrain = grainNoise * mix(0.016, 0.010, isDarkTheme) * edgeFraction * tiltFactor * radiusBlend;
    half3 glassLit = frosted * half(lightKeep) + half3(half(ambientLift + creaseSheen + frostGrain)) * srcAlpha;
    return half4(clamp(glassLit, half3(0.0), half3(srcAlpha)), srcAlpha);
}
"""

@Composable
internal fun rememberFoldableUnfoldEffectSupported(
    adaptiveInfo: AppWindowAdaptiveInfo,
): Boolean {
    val context = LocalContext.current
    val hasSensor = remember(context) { context.hasFoldableHingeAngleSensor() }
    val learnedProfile by remember(context) {
        SettingsManager.getFoldableLearnedHingeProfile(context)
    }.collectAsStateWithLifecycle(initialValue = FoldableLearnedHingeProfile())
    var observedFoldingFeature by remember(context) { mutableStateOf(false) }
    val hasFoldingFeature = adaptiveInfo.posture != AppFoldPosture.None
    if (hasFoldingFeature && !observedFoldingFeature) {
        SideEffect { observedFoldingFeature = true }
    }
    val hasLearnedFoldableEvidence = learnedProfile.foldSplitsLong != null ||
        learnedProfile.formFactor != FoldableFormFactor.UNKNOWN
    return isFoldableUnfoldEffectSupported(
        sdkInt = Build.VERSION.SDK_INT,
        hasHingeAngleSensor = hasSensor,
        isKnownFoldableDevice = adaptiveInfo.displayContext.isKnownFoldableDevice ||
            hasFoldingFeature || observedFoldingFeature || hasLearnedFoldableEvidence,
    )
}

@Composable
internal fun rememberDetectedFoldableFormFactor(
    adaptiveInfo: AppWindowAdaptiveInfo,
): FoldableFormFactor {
    val context = LocalContext.current
    val hasSensor = remember(context) { context.hasFoldableHingeAngleSensor() }
    val learnedProfile by remember(context) {
        SettingsManager.getFoldableLearnedHingeProfile(context)
    }.collectAsStateWithLifecycle(initialValue = FoldableLearnedHingeProfile())
    val display = adaptiveInfo.displayContext
    return resolveFoldableFormFactor(
        currentWidthDp = display.currentWindowWidthDp,
        currentHeightDp = display.currentWindowHeightDp,
        maximumWidthDp = display.maximumWindowWidthDp,
        maximumHeightDp = display.maximumWindowHeightDp,
        hingeOrientation = adaptiveInfo.foldingFeature.hingeOrientation,
        hasHingeAngleSensor = hasSensor,
        learnedFormFactor = learnedProfile.formFactor,
    )
}

@Immutable
internal data class FoldableHingeDiagnostics(
    val activeSensorName: String? = null,
    val isStandardSensor: Boolean = false,
    val isCoarseSensor: Boolean = false,
    val latestAngleDegrees: Int? = null,
    val shadersReady: Boolean = false,
    val candidateSummaries: List<String> = emptyList(),
)

internal data class FoldableHostGateSnapshot(
    val userEnabled: Boolean = true,
    val supported: Boolean = false,
    val reduceMotion: Boolean = false,
    val isPipMode: Boolean = false,
    val isMultiWindow: Boolean = false,
    val hasActiveSurfaceView: Boolean = false,
    val forceLowBlurBudget: Boolean = false,
    val shadersReady: Boolean = false,
    val isHardwareAccelerated: Boolean = true,
) {
    fun formatSummary(): String =
        "user=$userEnabled,supported=$supported,reduceMotion=$reduceMotion," +
            "pip=$isPipMode,multiWin=$isMultiWindow,surfaceView=$hasActiveSurfaceView,lowBlur=$forceLowBlurBudget"
}

/**
 * 纯普通内存遥测容器（不触发任何 Compose Snapshot 订阅或重组），
 * 仅在打开折叠屏诊断面板或复制报告时读取，零运行时性能开销。
 */
internal class FoldableHingeDiagnosticTelemetry {
    @Volatile var shaderError: String? = null
    @Volatile var sensorRegistered: Boolean = false
    @Volatile var sensorRegistrationError: String? = null
    @Volatile var gyroRegistered: Boolean = false
    @Volatile var gyroEventCount: Long = 0L
    @Volatile var totalRawHingeEvents: Long = 0L
    @Volatile var movedHingeEvents: Long = 0L
    @Volatile var baselineHingeEvents: Long = 0L
    @Volatile var rejectedHingeEvents: Long = 0L
    @Volatile var lastRejectedRawAngle: Float? = null
    @Volatile var candidateDroppedEvents: Long = 0L
    @Volatile var roleTransitionCount: Int = 0
    @Volatile var postureTransitionCount: Int = 0
    @Volatile var fallbackPulseCount: Int = 0
    @Volatile var lifecycleStartCount: Int = 0
    @Volatile var lifecycleStopCount: Int = 0
    @Volatile var maxObservedTiltDegrees: Float = 0f
    @Volatile var appliedRenderFrames: Long = 0L
    @Volatile var maxAppliedTiltDegrees: Float = 0f
    @Volatile var lastAppliedGeometry: String? = null
    @Volatile var renderBlockedByLowBlurCount: Long = 0L
    @Volatile var renderBlockedBySurfaceViewCount: Long = 0L
    @Volatile var renderBlockedByMultiWinCount: Long = 0L
    @Volatile var renderBlockedByPipCount: Long = 0L
    @Volatile var renderBlockedByHwAccelCount: Long = 0L
    @Volatile var candidateSnapshotProvider: () -> List<String> = { emptyList() }
    @Volatile var candidateCountProvider: () -> Int = { 0 }
    @Volatile var gateSnapshotProvider: () -> FoldableHostGateSnapshot = { FoldableHostGateSnapshot() }
    @Volatile var gateSummaryProvider: () -> String = { gateSnapshotProvider().formatSummary() }

    fun recordTilt(tiltDegrees: Float) {
        if (tiltDegrees.isFinite() && tiltDegrees > maxObservedTiltDegrees) {
            maxObservedTiltDegrees = tiltDegrees
        }
    }

    fun recordRenderBlocked(gates: FoldableHostGateSnapshot) {
        if (!gates.isHardwareAccelerated) renderBlockedByHwAccelCount += 1L
        if (gates.isPipMode) renderBlockedByPipCount += 1L
        if (gates.isMultiWindow) renderBlockedByMultiWinCount += 1L
        if (gates.hasActiveSurfaceView) renderBlockedBySurfaceViewCount += 1L
        if (gates.forceLowBlurBudget) renderBlockedByLowBlurCount += 1L
    }

    fun recordRenderEffectApplied(
        tiltDegrees: Float,
        hingePosPx: Float,
        paneSide: Float,
        isHorizontal: Boolean,
        maxBlurRadiusPx: Float,
    ) {
        appliedRenderFrames += 1L
        if (tiltDegrees.isFinite() && tiltDegrees > maxAppliedTiltDegrees) {
            maxAppliedTiltDegrees = tiltDegrees
        }
        lastAppliedGeometry =
            "hinge=${hingePosPx.roundToInt()}px,side=${"%.0f".format(paneSide)}," +
                "horiz=$isHorizontal,maxR=${maxBlurRadiusPx.roundToInt()}px"
    }

    fun formatEventSummary(): String =
        "raw=$totalRawHingeEvents,moved=$movedHingeEvents,baseline=$baselineHingeEvents," +
            "rejected=$rejectedHingeEvents${lastRejectedRawAngle?.let { "(last=${"%.1f".format(it)})" }.orEmpty()}," +
            "dropped=$candidateDroppedEvents,fallbackPulses=$fallbackPulseCount"

    fun formatLifecycleSummary(): String =
        "starts=$lifecycleStartCount,stops=$lifecycleStopCount," +
            "roleSwaps=$roleTransitionCount,postureChanges=$postureTransitionCount"

    fun formatRenderBlockSummary(): String =
        "lowBlur=$renderBlockedByLowBlurCount,surfaceView=$renderBlockedBySurfaceViewCount," +
            "multiWin=$renderBlockedByMultiWinCount,pip=$renderBlockedByPipCount,hwAccel=$renderBlockedByHwAccelCount"
}

@Stable
internal class FoldableHingeMotionState(
    val tiltDegreesState: State<Float>,
    val progressState: State<Float>,
    val autoMovingPhysicalSideState: State<Int?>,
    val paneBlurAllowedState: State<Boolean>,
    val learnedFoldSplitsLongState: State<Boolean?>,
    val formFactorState: State<FoldableFormFactor>,
    val displayRoleState: State<AppFoldableDisplayRole>,
    val rootFrostedEffectActiveProvider: () -> Boolean,
    val shouldPauseBackdropState: State<Boolean>,
    val diagnosticsState: State<FoldableHingeDiagnostics>,
    val telemetry: FoldableHingeDiagnosticTelemetry,
    val triggerDiagnosticTestPulse: () -> Unit = {},
)

internal val LocalFoldableHingeMotion =
    staticCompositionLocalOf<FoldableHingeMotionState?> { null }

internal val LocalFoldableHingeDiagnosticsTelemetry =
    staticCompositionLocalOf<FoldableHingeDiagnosticTelemetry?> { null }

/**
 * 折叠瞬态期间协同暂停底层 Chrome Backdrop 重录制，避免全屏 AGSL 磨砂与底层双层实时模糊叠跑抢占 GPU 帧预算；
 * 仅由本轻量边界消费 [FoldableHingeMotionState.shouldPauseBackdropState]，避免根部 Activity 整树重组。
 */
@Composable
internal fun ProvideFoldableBackdropRecordingGate(
    motionState: FoldableHingeMotionState?,
    content: @Composable () -> Unit,
) {
    val parentPaused = com.android.purebilibili.core.ui.blur.LocalFoldableChromeBackdropPaused.current
    val paused = motionState?.shouldPauseBackdropState?.value == true
    CompositionLocalProvider(
        com.android.purebilibili.core.ui.blur.LocalFoldableChromeBackdropPaused provides (parentPaused || paused),
        content = content,
    )
}

/**
 * 全局折叠屏动效宿主：供 MainActivity、VideoActivity（含 NavigationCardActivity）统一装配。
 * - 提供 [LocalFoldableHingeMotion] 与 [LocalFoldableSurfaceViewRegistry] 给整棵窗口子树（含全屏/小窗覆盖层）；
 * - 返回应挂载在主内容根 Box 上的 [Modifier]，在图层阶段惰性读取热降级与 SurfaceView 计数，零根重组、零 Shader 重编。
 */
@Composable
internal fun FoldableUnfoldEffectHost(
    adaptiveInfo: AppWindowAdaptiveInfo,
    isPipMode: Boolean,
    isDarkTheme: Boolean,
    liquidGlassEnabled: Boolean,
    content: @Composable (rootEffectModifier: Modifier) -> Unit,
) {
    val context = LocalContext.current
    val hostView = LocalView.current
    val supported = rememberFoldableUnfoldEffectSupported(adaptiveInfo = adaptiveInfo)
    val userEnabled by remember(context) {
        SettingsManager.getFoldableUnfoldEffectEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    val intensity by remember(context) {
        SettingsManager.getFoldableUnfoldEffectIntensity(context)
    }.collectAsStateWithLifecycle(initialValue = FoldableUnfoldFrostIntensity.STANDARD)
    val foldMode by remember(context) {
        SettingsManager.getFoldableUnfoldEffectMode(context)
    }.collectAsStateWithLifecycle(initialValue = FoldableUnfoldFoldMode.AUTO)
    val surfaceViewRegistry = remember { FoldableSurfaceViewRegistry() }
    val runtimeVisualGuardState = LocalRuntimeVisualGuard.current
    val reduceMotion = LocalSystemReduceMotion.current
    val latestPipMode = rememberUpdatedState(isPipMode)
    val latestMultiWindow = rememberUpdatedState(adaptiveInfo.displayContext.isInMultiWindowMode)

    val motionActive = shouldTrackFoldableHingeMotion(
        enabledByUser = userEnabled,
        supported = supported,
        reduceMotion = reduceMotion,
        isInPipMode = isPipMode,
        isInMultiWindowMode = adaptiveInfo.displayContext.isInMultiWindowMode,
    )
    val shaderMounted = shouldMountFoldableUnfoldShaderLayer(
        enabledByUser = userEnabled,
        supported = supported,
        reduceMotion = reduceMotion,
    )
    val telemetry = remember { FoldableHingeDiagnosticTelemetry() }
    val latestUserEnabled = rememberUpdatedState(userEnabled)
    val latestSupported = rememberUpdatedState(supported)
    val latestReduceMotion = rememberUpdatedState(reduceMotion)
    val compiledShaders = if (shaderMounted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        rememberFoldableUnfoldShaders(onError = { error -> telemetry.shaderError = error })
    } else {
        null
    }
    val latestShadersReady = rememberUpdatedState(compiledShaders != null)
    telemetry.gateSnapshotProvider = {
        FoldableHostGateSnapshot(
            userEnabled = latestUserEnabled.value,
            supported = latestSupported.value,
            reduceMotion = latestReduceMotion.value,
            isPipMode = latestPipMode.value,
            isMultiWindow = latestMultiWindow.value,
            hasActiveSurfaceView = surfaceViewRegistry.hasActiveSurfaceView,
            forceLowBlurBudget = runtimeVisualGuardState.value.forceLowBlurBudget,
            shadersReady = latestShadersReady.value,
            isHardwareAccelerated = hostView.isHardwareAccelerated,
        )
    }
    val rootRenderActiveProvider: () -> Boolean = remember(
        hostView,
        surfaceViewRegistry,
        runtimeVisualGuardState,
    ) {
        {
            hostView.isHardwareAccelerated &&
                !latestPipMode.value &&
                !latestMultiWindow.value &&
                !surfaceViewRegistry.hasActiveSurfaceView &&
                !runtimeVisualGuardState.value.forceLowBlurBudget
        }
    }
    val motionState = rememberFoldableHingeMotionState(
        enabled = motionActive,
        adaptiveInfo = adaptiveInfo,
        intensity = intensity,
        foldMode = foldMode,
        shadersReady = compiledShaders != null,
        telemetry = telemetry,
        rootFrostedEffectActiveProvider = {
            compiledShaders != null && rootRenderActiveProvider()
        },
    )
    val rootEffectModifier = Modifier.foldableUnfoldFrostedEffect(
        mounted = shaderMounted,
        renderActiveProvider = rootRenderActiveProvider,
        adaptiveInfo = adaptiveInfo,
        intensity = intensity,
        foldMode = foldMode,
        isDarkTheme = isDarkTheme,
        liquidGlassEnabled = liquidGlassEnabled,
        motionState = motionState,
        precompiledShaders = compiledShaders,
    )

    CompositionLocalProvider(
        LocalFoldableHingeMotion provides motionState,
        LocalFoldableHingeDiagnosticsTelemetry provides telemetry,
        LocalFoldableSurfaceViewRegistry provides surfaceViewRegistry,
    ) {
        ProvideFoldableBackdropRecordingGate(motionState = motionState) {
            content(rootEffectModifier)
        }
    }
}

@Composable
internal fun rememberFoldableHingeMotionState(
    enabled: Boolean,
    adaptiveInfo: AppWindowAdaptiveInfo,
    intensity: FoldableUnfoldFrostIntensity = FoldableUnfoldFrostIntensity.STANDARD,
    foldMode: FoldableUnfoldFoldMode = FoldableUnfoldFoldMode.AUTO,
    shadersReady: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
    telemetry: FoldableHingeDiagnosticTelemetry = remember { FoldableHingeDiagnosticTelemetry() },
    rootFrostedEffectActiveProvider: () -> Boolean = { true },
): FoldableHingeMotionState? {
    if (!enabled) return null
    val latestIntensity = rememberUpdatedState(intensity)
    val latestFoldMode = rememberUpdatedState(foldMode)
    val latestRootActiveProvider = rememberUpdatedState(rootFrostedEffectActiveProvider)
    val engineResult = rememberFoldableUnfoldTiltEngine(
        enabled = true,
        adaptiveInfo = adaptiveInfo,
        intensity = intensity,
        foldMode = foldMode,
        shadersReady = shadersReady,
        telemetry = telemetry,
    )
    val progressState = remember(engineResult.tiltState) {
        derivedStateOf {
            resolveFoldableHingeNormalizedProgress(
                tiltDegrees = engineResult.tiltState.value,
                intensity = latestIntensity.value,
            )
        }
    }
    val paneBlurAllowedState = remember(engineResult) {
        derivedStateOf {
            canRenderFoldableUnfoldBlur(
                foldMode = latestFoldMode.value,
                displayRole = engineResult.displayRoleState.value,
                autoMovingPhysicalSide = engineResult.autoMovingPhysicalSideState.value,
            )
        }
    }
    val shouldPauseBackdropState = remember(engineResult.tiltState, paneBlurAllowedState) {
        derivedStateOf {
            shouldPauseChromeBackdropDuringFold(
                tiltDegrees = engineResult.tiltState.value,
                rootFrostedEffectActive = paneBlurAllowedState.value && latestRootActiveProvider.value(),
            )
        }
    }
    return remember(engineResult, progressState, shouldPauseBackdropState, telemetry) {
        FoldableHingeMotionState(
            tiltDegreesState = engineResult.tiltState,
            progressState = progressState,
            autoMovingPhysicalSideState = engineResult.autoMovingPhysicalSideState,
            paneBlurAllowedState = paneBlurAllowedState,
            learnedFoldSplitsLongState = engineResult.learnedFoldSplitsLongState,
            formFactorState = engineResult.formFactorState,
            displayRoleState = engineResult.displayRoleState,
            rootFrostedEffectActiveProvider = { latestRootActiveProvider.value() },
            shouldPauseBackdropState = shouldPauseBackdropState,
            diagnosticsState = engineResult.diagnosticsState,
            telemetry = telemetry,
            triggerDiagnosticTestPulse = engineResult.triggerDiagnosticTestPulse,
        )
    }
}

@Composable
internal fun Modifier.foldableUnfoldFrostedEffect(
    mounted: Boolean,
    renderActiveProvider: () -> Boolean,
    adaptiveInfo: AppWindowAdaptiveInfo,
    intensity: FoldableUnfoldFrostIntensity = FoldableUnfoldFrostIntensity.STANDARD,
    foldMode: FoldableUnfoldFoldMode = FoldableUnfoldFoldMode.AUTO,
    isDarkTheme: Boolean = false,
    liquidGlassEnabled: Boolean = false,
    motionState: FoldableHingeMotionState? = null,
    precompiledShaders: Pair<RuntimeShader, RuntimeShader>? = null,
): Modifier {
    if (!mounted || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        return this
    }
    val resolvedMotion = motionState ?: rememberFoldableHingeMotionState(
        enabled = true,
        adaptiveInfo = adaptiveInfo,
        intensity = intensity,
        foldMode = foldMode,
        rootFrostedEffectActiveProvider = renderActiveProvider,
    ) ?: return this
    return applyFoldableUnfoldRuntimeShader(
        tiltState = resolvedMotion.tiltDegreesState,
        autoMovingPhysicalSideState = resolvedMotion.autoMovingPhysicalSideState,
        paneBlurAllowedState = resolvedMotion.paneBlurAllowedState,
        learnedFoldSplitsLongState = resolvedMotion.learnedFoldSplitsLongState,
        formFactorState = resolvedMotion.formFactorState,
        displayRoleState = resolvedMotion.displayRoleState,
        renderActiveProvider = renderActiveProvider,
        adaptiveInfo = adaptiveInfo,
        intensity = intensity,
        foldMode = foldMode,
        isDarkTheme = isDarkTheme,
        liquidGlassEnabled = liquidGlassEnabled,
        precompiledShaders = precompiledShaders,
        telemetry = resolvedMotion.telemetry,
    )
}

/**
 * 供 HDR / Anime4K SurfaceView 视频页的非播放器侧栏使用：
 * 当根级 AGSL 磨砂因 SurfaceView 让位时，对评论/简介面板施加局部磨砂折射，播放器本身零遮挡。
 */
@Composable
internal fun Modifier.foldablePaneFallbackFrostedEffect(
    adaptiveInfo: AppWindowAdaptiveInfo,
    intensity: FoldableUnfoldFrostIntensity = FoldableUnfoldFrostIntensity.STANDARD,
    isDarkTheme: Boolean = false,
    liquidGlassEnabled: Boolean = false,
    enabled: Boolean = true,
): Modifier {
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return this
    val motionState = LocalFoldableHingeMotion.current ?: return this
    return applyFoldableUnfoldRuntimeShader(
        tiltState = motionState.tiltDegreesState,
        autoMovingPhysicalSideState = motionState.autoMovingPhysicalSideState,
        paneBlurAllowedState = motionState.paneBlurAllowedState,
        learnedFoldSplitsLongState = motionState.learnedFoldSplitsLongState,
        formFactorState = motionState.formFactorState,
        displayRoleState = motionState.displayRoleState,
        renderActiveProvider = { !motionState.rootFrostedEffectActiveProvider() },
        adaptiveInfo = adaptiveInfo,
        intensity = intensity,
        foldMode = FoldableUnfoldFoldMode.SYMMETRIC,
        isDarkTheme = isDarkTheme,
        liquidGlassEnabled = liquidGlassEnabled,
        localPaneCenteredHinge = true,
    )
}

/**
 * 设置页实时交互预览专用 Modifier：直接驱动同一份 AGSL 着色器，支持 Book 横折与 Flip 竖折两种形态预览。
 */
@Composable
internal fun Modifier.foldableUnfoldPreviewEffect(
    hingeAngleProvider: () -> Float,
    intensity: FoldableUnfoldFrostIntensity,
    foldMode: FoldableUnfoldFoldMode,
    isDarkTheme: Boolean,
    liquidGlassEnabled: Boolean,
    formFactor: FoldableFormFactor = FoldableFormFactor.BOOK,
): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return this
    val shaders = rememberFoldableUnfoldShaders() ?: return this
    val (pass1Shader, pass2Shader) = shaders
    val context = LocalContext.current
    val density = LocalDensity.current
    val pxPerMm = remember(context, density) {
        val xdpi = context.resources.displayMetrics.xdpi
        if (xdpi.isFinite() && xdpi > 40f) xdpi / 25.4f else (density.density * 160f) / 25.4f
    }
    val densityScale = density.density
    val latestAngleProvider = rememberUpdatedState(hingeAngleProvider)
    val latestProfile = rememberUpdatedState(resolveFoldableUnfoldShaderProfile(intensity))
    val latestIntensity = rememberUpdatedState(intensity)
    val latestFoldMode = rememberUpdatedState(foldMode)
    val latestDark = rememberUpdatedState(isDarkTheme)
    val latestLiquidGlass = rememberUpdatedState(liquidGlassEnabled)
    val latestFormFactor = rememberUpdatedState(formFactor)

    return this.graphicsLayer {
        val w = size.width
        val h = size.height
        val angle = latestAngleProvider.value()
        val isFlip = latestFormFactor.value == FoldableFormFactor.FLIP
        val paneSide = when (latestFoldMode.value) {
            FoldableUnfoldFoldMode.SYMMETRIC -> 0f
            FoldableUnfoldFoldMode.SINGLE_LEFT -> -1f
            FoldableUnfoldFoldMode.SINGLE_RIGHT -> 1f
            FoldableUnfoldFoldMode.AUTO -> if (isFlip) -1f else 1f
        }
        val swapDegrees = if (isFlip) {
            FOLDABLE_UNFOLD_FLIP_DEFAULT_SWAP_DEGREES
        } else {
            FOLDABLE_UNFOLD_DEFAULT_SWAP_DEGREES
        }
        val tilt = resolveFoldableUnfoldTargetTiltDegrees(
            hingeAngleDegrees = angle,
            displayRole = AppFoldableDisplayRole.Inner,
            isHingeMoving = true,
            intensity = latestIntensity.value,
            swapHingeDegrees = swapDegrees,
            isSinglePaneMoving = paneSide != 0f,
            formFactor = latestFormFactor.value,
            foldPosture = if (isFlip && angle in FOLDABLE_UNFOLD_HOVER_ZONE_MIN_DEGREES..FOLDABLE_UNFOLD_HOVER_ZONE_MAX_DEGREES) {
                AppFoldPosture.Tabletop
            } else {
                AppFoldPosture.None
            },
            angularSpeedDps = 20f,
        )
        if (tilt < FOLDABLE_UNFOLD_TILT_EPSILON || w <= 1f || h <= 1f) {
            renderEffect = null
            clip = false
            return@graphicsLayer
        }
        val profile = latestProfile.value
        val normalizedAttenuation = resolveNormalizedAttenuationFactor(
            baseAttenuationFactor = profile.attenuationFactor,
            pxPerMm = pxPerMm,
        )
        val hingePos = if (isFlip) h * 0.5f else w * 0.5f
        val horizontalAxis = if (isFlip) 1f else 0f
        val blurSpread = profile.blurSpread * 1.15f
        val maxBlurRadiusPx = profile.maxBlurRadiusDp * densityScale * 0.65f
        pass1Shader.setFloatUniform("resolution", w, h)
        pass1Shader.setFloatUniform("tiltDegrees", tilt)
        pass1Shader.setFloatUniform("hingePos", hingePos)
        pass1Shader.setFloatUniform("horizontalAxis", horizontalAxis)
        pass1Shader.setFloatUniform("paneSide", paneSide)
        pass1Shader.setFloatUniform("blurSpread", blurSpread)
        pass1Shader.setFloatUniform("maxBlurRadiusPx", maxBlurRadiusPx)

        pass2Shader.setFloatUniform("resolution", w, h)
        pass2Shader.setFloatUniform("tiltDegrees", tilt)
        pass2Shader.setFloatUniform("hingePos", hingePos)
        pass2Shader.setFloatUniform("eyePos", hingePos)
        pass2Shader.setFloatUniform("eyeDistancePx", FOLDABLE_UNFOLD_EYE_DISTANCE_MM * pxPerMm * 0.65f)
        pass2Shader.setFloatUniform("horizontalAxis", horizontalAxis)
        pass2Shader.setFloatUniform("paneSide", paneSide)
        pass2Shader.setFloatUniform("blurSpread", blurSpread)
        pass2Shader.setFloatUniform("maxBlurRadiusPx", maxBlurRadiusPx)
        pass2Shader.setFloatUniform("attenuationFactor", normalizedAttenuation)
        pass2Shader.setFloatUniform("minLightKeep", profile.minLightKeep)
        pass2Shader.setFloatUniform("creaseHighlightStrength", profile.creaseHighlightStrength)
        pass2Shader.setFloatUniform("creaseOnly", 0f)
        pass2Shader.setFloatUniform("isDarkTheme", if (latestDark.value) 1f else 0f)
        pass2Shader.setFloatUniform("liquidGlassAccent", if (latestLiquidGlass.value) 1f else 0f)
        val pass1Effect = RenderEffect.createRuntimeShaderEffect(pass1Shader, "content")
        val pass2Effect = RenderEffect.createRuntimeShaderEffect(pass2Shader, "content")
        renderEffect = RenderEffect.createChainEffect(pass2Effect, pass1Effect).asComposeRenderEffect()
        clip = true
    }
}

/**
 * 书本双栏（Start/End 绕 Y 轴）与 Flip/桌立上下双屏（Top/Bottom 绕 X 轴）随铰链实时联动：
 * 纯 graphicsLayer 阶段读取，零重组，并在根级 AGSL 生效时收敛为不露边微景深。
 */
@Composable
internal fun Modifier.foldableHingePaneParallax(
    side: FoldableHingePaneSide,
    enabled: Boolean = true,
    isDualPane: Boolean = true,
    hingeOrientation: AppHingeOrientation = AppHingeOrientation.Vertical,
): Modifier {
    val active = shouldApplyFoldableHingePaneParallax(
        enabled = enabled,
        isDualPane = isDualPane,
        hingeOrientation = hingeOrientation,
        side = side,
    )
    if (!active) return this
    val motionState = LocalFoldableHingeMotion.current ?: return this
    return this.graphicsLayer {
        val progress = motionState.progressState.value
        if (progress <= 0.001f) {
            scaleX = 1f
            scaleY = 1f
            translationX = 0f
            translationY = 0f
            rotationX = 0f
            rotationY = 0f
            return@graphicsLayer
        }
        val transform = resolveFoldableHingePaneTransform(
            progress = progress,
            side = side,
            rootFrostedEffectActive = motionState.rootFrostedEffectActiveProvider(),
        )
        transformOrigin = when (side) {
            FoldableHingePaneSide.Start -> TransformOrigin(1f, 0.5f)
            FoldableHingePaneSide.End -> TransformOrigin(0f, 0.5f)
            FoldableHingePaneSide.Top -> TransformOrigin(0.5f, 1f)
            FoldableHingePaneSide.Bottom -> TransformOrigin(0.5f, 0f)
        }
        cameraDistance = 16f * density
        scaleX = transform.scale
        scaleY = transform.scale
        translationX = transform.translationXDp * density
        translationY = transform.translationYDp * density
        rotationX = transform.rotationXDegrees
        rotationY = transform.rotationYDegrees
    }
}

/**
 * 底部悬浮栏随铰链展开/合盖实时微缩与上浮视差：纯 graphicsLayer 阶段读取，零重组，
 * 不改变原生/玻璃底栏的布局几何与模糊采样边界。
 */
@Composable
internal fun Modifier.foldableHingeDockParallax(
    enabled: Boolean = true,
): Modifier {
    if (!enabled) return this
    val motionState = LocalFoldableHingeMotion.current ?: return this
    return this.graphicsLayer {
        val progress = motionState.progressState.value
        if (progress <= 0.001f) {
            scaleX = 1f
            scaleY = 1f
            translationY = 0f
            alpha = 1f
            return@graphicsLayer
        }
        val transform = resolveFoldableHingeDockTransform(progress = progress)
        transformOrigin = TransformOrigin(0.5f, 1f)
        scaleX = transform.scale
        scaleY = transform.scale
        translationY = transform.translationYDp * density
        alpha = transform.alpha
    }
}

private class HingeCandidateStats(val sensor: Sensor) {
    var events = 0
    var lastSampleAtMs: Long? = null
    var lastRawAngle: Float? = null
    var registeredOk: Boolean? = null
    var registeredDelayLabel: String? = null
    var registrationError: String? = null
    val distinctRounded = LinkedHashSet<Int>()
    val rawResolution: Float
        get() = sensor.resolution
    val resolution: Float
        get() = sensor.resolution.takeIf { it.isFinite() && it > 0f } ?: 1f
    val isStandard: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && sensor.type == Sensor.TYPE_HINGE_ANGLE
    val hasObservedFineAngle: Boolean
        get() = distinctRounded.any { angle -> !isNearCoarseHingeStop(angle.toFloat()) }
    val looksCoarse: Boolean
        get() = isCoarseHingeAngleSensor(
            resolutionDegrees = rawResolution,
            observedEventCount = events,
            distinctRoundedAngles = distinctRounded,
            hasObservedFineAngle = hasObservedFineAngle,
        )

    fun formatSummary(): String {
        val mode = when (sensor.reportingMode) {
            Sensor.REPORTING_MODE_CONTINUOUS -> "cont"
            Sensor.REPORTING_MODE_ON_CHANGE -> "onChange"
            Sensor.REPORTING_MODE_ONE_SHOT -> "oneShot"
            Sensor.REPORTING_MODE_SPECIAL_TRIGGER -> "special"
            else -> "${sensor.reportingMode}"
        }
        val errPart = registrationError?.let { ",err=$it" }.orEmpty()
        val delayPart = registeredDelayLabel?.let { ",delay=$it" }.orEmpty()
        val rawPart = lastRawAngle?.let { ",last=${"%.1f".format(it)}" }.orEmpty()
        return "${sensor.name}(type=${sensor.type},std=$isStandard,res=$rawResolution,range=${sensor.maximumRange}," +
            "mode=$mode,wake=${sensor.isWakeUpSensor},reg=${registeredOk ?: "na"}$delayPart$errPart,ev=$events$rawPart)"
    }
}

internal data class HingeSensorRegistrationOutcome(
    val registered: Boolean,
    val delayLabel: String? = null,
    val error: String? = null,
)

internal fun registerHingeSensorWithFallback(
    sensorManager: SensorManager,
    listener: SensorEventListener,
    sensor: Sensor,
): HingeSensorRegistrationOutcome {
    val attempts = listOf(
        FOLDABLE_UNFOLD_SENSOR_SAMPLING_US to "8ms",
        SensorManager.SENSOR_DELAY_GAME to "GAME",
        SensorManager.SENSOR_DELAY_UI to "UI",
        SensorManager.SENSOR_DELAY_NORMAL to "NORMAL",
    )
    var lastError: String? = null
    for ((delay, label) in attempts) {
        val ok = try {
            sensorManager.registerListener(listener, sensor, delay)
        } catch (error: SecurityException) {
            lastError = "SecurityException($label): ${error.message.orEmpty().take(80)}"
            false
        } catch (error: RuntimeException) {
            lastError = "${error.javaClass.simpleName}($label): ${error.message.orEmpty().take(80)}"
            false
        }
        if (ok) {
            return HingeSensorRegistrationOutcome(registered = true, delayLabel = label, error = null)
        }
    }
    return HingeSensorRegistrationOutcome(
        registered = false,
        delayLabel = null,
        error = lastError ?: "registerListener=false",
    )
}

private class HingeMotionSignal {
    @Volatile var latestAngleDegrees: Float? = null
    @Volatile var lastSignificantAngleDegrees: Float? = null
    @Volatile var velocityDegreesPerSecond: Float = 0f
    @Volatile var lastEventAtMs: Long = 0L
    @Volatile var lastMovementAtMs: Long = 0L
    @Volatile var lastFineMovementAtMs: Long = 0L
    @Volatile var stalled: Boolean = false
    @Volatile var stallAngleDegrees: Float? = null
    @Volatile var wasAtRestPose: Boolean = true
    @Volatile var wasActivelyUnfolding: Boolean = false
    @Volatile var lastDetentAtMs: Long = 0L
    @Volatile var isCoarseSensor: Boolean = false
    @Volatile var learnedProfile: FoldableLearnedHingeProfile = FoldableLearnedHingeProfile()
    var learnedProfileLoaded = false
    val autoSideSamples = FoldableAutoSideSamples()
    private var autoSideHorizontalAxis: Boolean? = null
    private var autoSideDisplayRotation: Int? = null
    var calibratedImuThisGesture: Boolean = false
    @Volatile var fallbackPulseTiltDegrees: Float = 0f
    @Volatile var fallbackPulseHoldUntilMs: Long = 0L
    @Volatile var lastAngleBeforeStopDegrees: Float? = null
    @Volatile var lastStoppedAtMs: Long = 0L

    fun updateAutoSideFrame(isHorizontalAxis: Boolean, displayRotation: Int?) {
        if (autoSideHorizontalAxis != isHorizontalAxis || autoSideDisplayRotation != displayRotation) {
            autoSideHorizontalAxis = isHorizontalAxis
            autoSideDisplayRotation = displayRotation
            autoSideSamples.clear()
        }
    }

    fun hasRecentFineMovement(nowMs: Long): Boolean =
        !isCoarseSensor && lastFineMovementAtMs > 0L &&
            nowMs - lastFineMovementAtMs <= FOLDABLE_UNFOLD_FINE_RECENT_WINDOW_MS

    fun resetAngleTracking() {
        latestAngleDegrees = null
        lastSignificantAngleDegrees = null
        velocityDegreesPerSecond = 0f
        lastEventAtMs = 0L
        lastMovementAtMs = 0L
        lastFineMovementAtMs = 0L
        stalled = false
        stallAngleDegrees = null
        wasAtRestPose = true
        wasActivelyUnfolding = false
    }

    fun recordStopBeforeBackground(nowMs: Long) {
        val current = latestAngleDegrees
        if (current != null && current.isFinite()) {
            lastAngleBeforeStopDegrees = current
            lastStoppedAtMs = nowMs
        }
    }

    fun resetSessionForBackground() {
        resetAngleTracking()
        autoSideSamples.clear()
        calibratedImuThisGesture = false
        fallbackPulseTiltDegrees = 0f
        fallbackPulseHoldUntilMs = 0L
    }
}

private class FoldableUnfoldTiltEngineResult(
    val tiltState: State<Float>,
    val autoMovingPhysicalSideState: State<Int?>,
    val learnedFoldSplitsLongState: State<Boolean?>,
    val formFactorState: State<FoldableFormFactor>,
    val displayRoleState: State<AppFoldableDisplayRole>,
    val diagnosticsState: State<FoldableHingeDiagnostics>,
    val triggerDiagnosticTestPulse: () -> Unit,
)

@Composable
private fun rememberFoldableUnfoldTiltEngine(
    enabled: Boolean,
    adaptiveInfo: AppWindowAdaptiveInfo,
    intensity: FoldableUnfoldFrostIntensity,
    foldMode: FoldableUnfoldFoldMode,
    shadersReady: Boolean,
    telemetry: FoldableHingeDiagnosticTelemetry,
): FoldableUnfoldTiltEngineResult {
    val context = LocalContext.current
    val foldHaptic = rememberRichHapticFeedback(AppHapticScene.NAVIGATION)
    val lifecycleOwner = LocalLifecycleOwner.current
    val persistScope = rememberCoroutineScope()
    val hasSensor = remember(context) { context.hasFoldableHingeAngleSensor() }
    val tiltState = remember { mutableFloatStateOf(0f) }
    var autoMovingPhysicalSide by remember { mutableStateOf<Int?>(null) }
    var diagnosticPulseActive by remember { mutableStateOf(false) }
    val autoMovingPhysicalSideState = remember {
        derivedStateOf { autoMovingPhysicalSide ?: if (diagnosticPulseActive) 0 else null }
    }
    val learnedFoldSplitsLongState = remember { mutableStateOf<Boolean?>(null) }
    var learnedFormFactor by remember { mutableStateOf(FoldableFormFactor.UNKNOWN) }
    val diagnosticsState = remember {
        mutableStateOf(FoldableHingeDiagnostics(shadersReady = shadersReady))
    }
    LaunchedEffect(shadersReady) {
        if (diagnosticsState.value.shadersReady != shadersReady) {
            diagnosticsState.value = diagnosticsState.value.copy(shadersReady = shadersReady)
        }
    }
    val signal = remember { HingeMotionSignal() }
    val wakeChannel = remember { Channel<Unit>(capacity = Channel.CONFLATED) }
    val displayRoleHistory = remember { FoldableUnfoldDisplayRoleHistory() }
    val previousPostureRef = remember { arrayOf<AppFoldPosture?>(null) }

    val resolvedFormFactor = resolveFoldableFormFactor(
        currentWidthDp = adaptiveInfo.displayContext.currentWindowWidthDp,
        currentHeightDp = adaptiveInfo.displayContext.currentWindowHeightDp,
        maximumWidthDp = adaptiveInfo.displayContext.maximumWindowWidthDp,
        maximumHeightDp = adaptiveInfo.displayContext.maximumWindowHeightDp,
        hingeOrientation = adaptiveInfo.foldingFeature.hingeOrientation,
        hasHingeAngleSensor = hasSensor,
        learnedFormFactor = learnedFormFactor,
    )

    val displayContext = adaptiveInfo.displayContext
    val shortSideDp = minOf(displayContext.currentWindowWidthDp, displayContext.currentWindowHeightDp)
    val reportedDisplayRole = resolveEffectiveFoldableDisplayRole(
        rawRole = displayContext.foldableDisplayRole,
        formFactor = resolvedFormFactor,
        currentWidthDp = adaptiveInfo.displayContext.currentWindowWidthDp,
        currentHeightDp = adaptiveInfo.displayContext.currentWindowHeightDp,
        hasCurrentFoldingFeature = adaptiveInfo.posture != AppFoldPosture.None,
    )
    val effectiveDisplayRole = displayRoleHistory.resolveRole(
        role = reportedDisplayRole,
        shortSideDp = shortSideDp,
        isInMultiWindowMode = displayContext.isInMultiWindowMode,
    )

    val currentDisplayRole = rememberUpdatedState(effectiveDisplayRole)
    val currentDisplayRotation = rememberUpdatedState(adaptiveInfo.displayContext.displayRotation)
    val currentHingeOrientation = rememberUpdatedState(adaptiveInfo.foldingFeature.hingeOrientation)
    val currentFoldPosture = rememberUpdatedState(adaptiveInfo.posture)
    val currentFormFactor = rememberUpdatedState(resolvedFormFactor)
    val currentIntensity = rememberUpdatedState(intensity)
    val currentFoldMode = rememberUpdatedState(foldMode)
    val currentWindowAspectSize = rememberUpdatedState(
        displayContext.currentWindowWidthDp.toFloat().coerceAtLeast(1f) to
            displayContext.currentWindowHeightDp.toFloat().coerceAtLeast(1f)
    )

    // 载入持久化自学习切换角、折痕方向与设备形态（Book / Flip）画像。
    LaunchedEffect(context, enabled) {
        if (!enabled) return@LaunchedEffect
        val stored = SettingsManager.getFoldableLearnedHingeProfile(context).first()
        val observedFoldSplitsLong = learnedFoldSplitsLongState.value
        val profile = if (observedFoldSplitsLong == null) {
            learnedFoldSplitsLongState.value = stored.foldSplitsLong
            if (stored.foldSplitsLong != null) learnedFormFactor = stored.formFactor
            stored
        } else {
            stored.copy(
                foldSplitsLong = observedFoldSplitsLong,
                formFactor = learnedFormFactor,
            )
        }
        signal.learnedProfile = profile
        signal.learnedProfileLoaded = true
        if (profile != stored) SettingsManager.saveFoldableLearnedHingeProfile(context, profile)
    }

    // 持久化观测到的折痕方向与 Book / Flip 形态，确保外屏冷启动即命中真实几何锚点。
    LaunchedEffect(
        enabled,
        adaptiveInfo.foldingFeature.hingeOrientation,
        adaptiveInfo.windowSizeClass.widthDp,
        adaptiveInfo.windowSizeClass.heightDp,
        resolvedFormFactor,
    ) {
        if (!enabled) return@LaunchedEffect
        val orientation = adaptiveInfo.foldingFeature.hingeOrientation
        if (orientation == AppHingeOrientation.None) return@LaunchedEffect
        val isWide = adaptiveInfo.windowSizeClass.widthDp >= adaptiveInfo.windowSizeClass.heightDp
        val splitsLong = (orientation == AppHingeOrientation.Vertical) == isWide
        learnedFoldSplitsLongState.value = splitsLong
        learnedFormFactor = resolvedFormFactor
        val updated = signal.learnedProfile.copy(foldSplitsLong = splitsLong, formFactor = resolvedFormFactor)
        if (signal.learnedProfileLoaded && updated != signal.learnedProfile) {
            signal.learnedProfile = updated
            SettingsManager.saveFoldableLearnedHingeProfile(context, updated)
        }
    }

    // 缺少连续角度时，由内外屏的窗口姿态变化驱动磨砂。
    LaunchedEffect(enabled, adaptiveInfo.posture, effectiveDisplayRole) {
        if (!enabled) return@LaunchedEffect
        val previousPosture = previousPostureRef[0]
        val nextPosture = adaptiveInfo.posture
        // 内屏窗口更新期间折痕信息可能暂时为空，避免恢复原姿态时再次起雾。
        if (nextPosture == AppFoldPosture.None && previousPosture != null &&
            effectiveDisplayRole != AppFoldableDisplayRole.Cover
        ) return@LaunchedEffect
        previousPostureRef[0] = nextPosture
        if (previousPosture != null && previousPosture != nextPosture) {
            telemetry.postureTransitionCount += 1
        }
        val nowMs = SystemClock.uptimeMillis()
        if (shouldClearTiltOnPostureChange(previousPosture, nextPosture)) {
            signal.fallbackPulseTiltDegrees = 0f
            signal.fallbackPulseHoldUntilMs = 0L
            signal.stalled = false
            signal.wasAtRestPose = true
            signal.lastMovementAtMs = 0L
            wakeChannel.trySend(Unit)
        } else if (shouldPulseTiltOnPostureHalfOpened(
                previousPosture = previousPosture,
                nextPosture = nextPosture,
                isCoarseSensor = signal.isCoarseSensor,
                hasRecentFineMovement = signal.hasRecentFineMovement(nowMs),
            )
        ) {
            val profile = resolveFoldableUnfoldShaderProfile(currentIntensity.value)
            signal.fallbackPulseTiltDegrees = profile.fallbackPulseTiltDegrees
            signal.fallbackPulseHoldUntilMs = nowMs + FOLDABLE_UNFOLD_ROLE_PULSE_HOLD_MS
            signal.lastMovementAtMs = nowMs
            signal.stalled = false
            telemetry.fallbackPulseCount += 1
            wakeChannel.trySend(Unit)
        }
    }

    LaunchedEffect(
        enabled,
        effectiveDisplayRole,
        shortSideDp,
        displayContext.isInMultiWindowMode,
    ) {
        if (!enabled || displayContext.isInMultiWindowMode) return@LaunchedEffect
        val displayRole = effectiveDisplayRole
        if (!displayRoleHistory.update(displayRole, shortSideDp = shortSideDp)) return@LaunchedEffect
        telemetry.roleTransitionCount += 1
        val nowMs = SystemClock.uptimeMillis()
        val latestAngle = signal.latestAngleDegrees
        val hasUsableFineAngle = !signal.wasAtRestPose && canUseFineAngleForFoldableScreenSwitch(
            hingeAngleDegrees = latestAngle,
            hasRecentFineMovement = signal.hasRecentFineMovement(nowMs),
        )
        val updatedProfile = resolveLearnedSwapHingeProfile(
            current = signal.learnedProfile,
            angleAtPanelSwapDegrees = latestAngle,
            allowLearning = hasUsableFineAngle && signal.learnedProfileLoaded,
        )
        if (updatedProfile != signal.learnedProfile) {
            signal.learnedProfile = updatedProfile
            persistScope.launch {
                SettingsManager.saveFoldableLearnedHingeProfile(context, updatedProfile)
            }
        }
        val profile = resolveFoldableUnfoldShaderProfile(currentIntensity.value)
        if (!hasUsableFineAngle) {
            signal.fallbackPulseTiltDegrees = profile.fallbackPulseTiltDegrees
            signal.fallbackPulseHoldUntilMs = nowMs + FOLDABLE_UNFOLD_ROLE_PULSE_HOLD_MS
            telemetry.fallbackPulseCount += 1
        }
        signal.stalled = false
        signal.lastMovementAtMs = nowMs
        val effectiveSwap = resolveEffectiveSwapHingeDegrees(
            profile = signal.learnedProfile,
            formFactor = currentFormFactor.value,
        )
        val takeoverTilt = resolveFoldableUnfoldTargetTiltDegrees(
            hingeAngleDegrees = latestAngle,
            displayRole = displayRole,
            isHingeMoving = !signal.wasAtRestPose,
            intensity = currentIntensity.value,
            swapHingeDegrees = effectiveSwap,
            fallbackPulseTiltDegrees = signal.fallbackPulseTiltDegrees,
            isSinglePaneMoving = currentFoldMode.value != FoldableUnfoldFoldMode.SYMMETRIC &&
                (currentFoldMode.value != FoldableUnfoldFoldMode.AUTO || (autoMovingPhysicalSide ?: 0) != 0),
            formFactor = currentFormFactor.value,
            foldPosture = currentFoldPosture.value,
            angularSpeedDps = abs(signal.velocityDegreesPerSecond),
        )
        if (takeoverTilt > tiltState.floatValue) {
            tiltState.floatValue = takeoverTilt
        }
        if (nowMs - signal.lastDetentAtMs >= FOLDABLE_UNFOLD_DETENT_COOLDOWN_MS) {
            signal.lastDetentAtMs = nowMs
            foldHaptic(AppRichHapticPattern.BOUNDARY_SNAP)
        }
        wakeChannel.trySend(Unit)
    }

    DisposableEffect(enabled, context, lifecycleOwner, foldMode, foldHaptic) {
        if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            tiltState.floatValue = 0f
            autoMovingPhysicalSide = null
            diagnosticPulseActive = false
            return@DisposableEffect onDispose {}
        }
        val sensorManager = context.getSystemService(SensorManager::class.java)
        val candidates = sensorManager?.findFoldableHingeAngleSensors().orEmpty().map(::HingeCandidateStats)
        val gyroSensor = if (foldMode == FoldableUnfoldFoldMode.AUTO) {
            sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
        } else {
            null
        }
        var activeCandidate: HingeCandidateStats? = null
        signal.isCoarseSensor = candidates.firstOrNull()?.looksCoarse ?: true
        telemetry.candidateCountProvider = { candidates.size }
        telemetry.candidateSnapshotProvider = {
            candidates.map(HingeCandidateStats::formatSummary)
        }
        val initialCandidate = candidates.firstOrNull()
        val candidateSummaries = telemetry.candidateSnapshotProvider()
        diagnosticsState.value = diagnosticsState.value.copy(
            activeSensorName = initialCandidate?.sensor?.name,
            isStandardSensor = initialCandidate?.isStandard == true,
            isCoarseSensor = signal.isCoarseSensor,
            latestAngleDegrees = null,
            candidateSummaries = candidateSummaries,
        )
        var registered = false

        fun selectActiveCandidate(nowMs: Long): HingeCandidateStats? {
            val preferredIndex = selectPreferredHingeCandidateIndex(
                candidates.map { candidate ->
                    FoldableHingeCandidateDescriptor(
                        isStandard = candidate.isStandard,
                        looksCoarse = candidate.looksCoarse,
                        resolutionDegrees = candidate.resolution,
                        lastSampleAtMs = candidate.lastSampleAtMs,
                    )
                },
                nowMs = nowMs,
            ) ?: return null
            val preferred = candidates[preferredIndex]
            if (activeCandidate !== preferred) {
                if (activeCandidate != null) {
                    // 新角度源用自己的首个样本建立基线，避免把源间偏差当成铰链运动。
                    signal.resetAngleTracking()
                }
                activeCandidate = preferred
                Logger.d(
                    FOLDABLE_UNFOLD_LOG_TAG,
                    "active hinge sensor=${preferred.sensor.name} type=${preferred.sensor.type} " +
                        "standard=${preferred.isStandard} res=${preferred.rawResolution} coarse=${preferred.looksCoarse}"
                )
            }
            return preferred
        }

        fun updateAutoSideSelection(isHorizontalAxis: Boolean, displayRotation: Int?) {
            if (signal.isCoarseSensor || (autoMovingPhysicalSide != null && signal.calibratedImuThisGesture)) return
            val motion = signal.autoSideSamples.motionSample() ?: return
            val hasReliableAxis = displayRotation != null && (
                currentDisplayRole.value == AppFoldableDisplayRole.Cover ||
                    currentHingeOrientation.value != AppHingeOrientation.None ||
                    (learnedFoldSplitsLongState.value ?: signal.learnedProfile.foldSplitsLong) != null
                )
            val estimate = resolveFoldableAutoMovingPaneSide(
                hingeDeltaDeg = motion.hingeDeltaDegrees,
                gyroIntegratedRad = motion.gyroIntegratedRad,
                imuPhysicalSide = signal.learnedProfile.imuPhysicalSide,
                isHorizontalHinge = isHorizontalAxis,
                displayRotation = displayRotation,
                hasReliableHingeAxis = hasReliableAxis,
            )
            val selection = resolveFoldableMovingPhysicalSide(
                currentPhysicalSide = autoMovingPhysicalSide,
                estimate = estimate,
                isHorizontalHinge = isHorizontalAxis,
                displayRotation = displayRotation,
            )
            if (selection != autoMovingPhysicalSide) {
                autoMovingPhysicalSide = selection
                wakeChannel.trySend(Unit)
            }
            val observedPhysicalSide = estimate.observedImuPhysicalSide
            if (!signal.calibratedImuThisGesture && signal.learnedProfileLoaded && observedPhysicalSide != null) {
                signal.calibratedImuThisGesture = true
                val updated = signal.learnedProfile.copy(imuPhysicalSide = observedPhysicalSide)
                signal.learnedProfile = updated
                persistScope.launch {
                    SettingsManager.saveFoldableLearnedHingeProfile(context, updated)
                }
            }
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val (winW, winH) = currentWindowAspectSize.value
                val displayRotation = currentDisplayRotation.value
                val isHorizontalAxis = resolveEffectiveIsHorizontalHinge(
                    widthPx = winW,
                    heightPx = winH,
                    displayRole = currentDisplayRole.value,
                    hingeOrientation = currentHingeOrientation.value,
                    displayRotation = displayRotation,
                    learnedFoldSplitsLong = learnedFoldSplitsLongState.value ?: signal.learnedProfile.foldSplitsLong,
                    formFactor = currentFormFactor.value,
                )
                if (foldMode == FoldableUnfoldFoldMode.AUTO) {
                    signal.updateAutoSideFrame(isHorizontalAxis, displayRotation)
                }
                if (event.sensor.type == Sensor.TYPE_GYROSCOPE) {
                    telemetry.gyroEventCount += 1L
                    val values = event.values
                    if (values.size >= 2) {
                        val axisRate = resolveGyroHingeAxisRate(
                            gyroX = values[0],
                            gyroY = values[1],
                            isHorizontalHinge = isHorizontalAxis,
                            displayRotation = displayRotation,
                        )
                        signal.autoSideSamples.recordGyro(event.timestamp, axisRate)
                        updateAutoSideSelection(isHorizontalAxis, displayRotation)
                    }
                    return
                }

                val angle = event.values.firstOrNull() ?: return
                if (!angle.isFinite() || angle < -5f || angle > FOLDABLE_UNFOLD_MAX_VALID_RAW_ANGLE_DEGREES) {
                    telemetry.rejectedHingeEvents += 1L
                    telemetry.lastRejectedRawAngle = angle
                    return
                }
                val stats = candidates.firstOrNull { it.sensor == event.sensor } ?: return
                val nowMs = SystemClock.uptimeMillis()
                stats.lastSampleAtMs = nowMs
                stats.lastRawAngle = angle
                stats.events++
                observeDistinctHingeAngle(stats.distinctRounded, angle)
                if (selectActiveCandidate(nowMs) !== stats) {
                    telemetry.candidateDroppedEvents += 1L
                    return
                }
                telemetry.totalRawHingeEvents += 1L

                val isCoarse = stats.looksCoarse
                signal.isCoarseSensor = isCoarse
                val clampedAngle = angle.coerceIn(0f, 180f)
                val roundedAngle = clampedAngle.roundToInt()
                val currentDiagnostics = diagnosticsState.value
                if (currentDiagnostics.activeSensorName != stats.sensor.name ||
                    currentDiagnostics.isStandardSensor != stats.isStandard ||
                    currentDiagnostics.isCoarseSensor != isCoarse ||
                    currentDiagnostics.latestAngleDegrees != roundedAngle
                ) {
                    diagnosticsState.value = currentDiagnostics.copy(
                        activeSensorName = stats.sensor.name,
                        isStandardSensor = stats.isStandard,
                        isCoarseSensor = isCoarse,
                        latestAngleDegrees = roundedAngle,
                    )
                }
                val previousRaw = signal.latestAngleDegrees
                val previousEventMs = signal.lastEventAtMs

                val decision = evaluateFoldableHingeSample(
                    FoldableHingeSampleInput(
                        previousRawAngle = previousRaw,
                        lastSignificantAngle = signal.lastSignificantAngleDegrees,
                        nextAngle = clampedAngle,
                        stalled = signal.stalled,
                        stallAngle = signal.stallAngleDegrees,
                        wasAtRestPose = signal.wasAtRestPose,
                        wasActivelyUnfolding = signal.wasActivelyUnfolding,
                        nowMs = nowMs,
                        lastDetentAtMs = signal.lastDetentAtMs,
                    )
                )

                if (!isCoarse && previousRaw != null && previousEventMs > 0L &&
                    !decision.isBaselineEstablishment && (decision.moved || !decision.nextAtRestPose)
                ) {
                    val dtS = (nowMs - previousEventMs) / 1000f
                    signal.velocityDegreesPerSecond = if (dtS in 0.004f..0.3f) {
                        val instantVelocity = (clampedAngle - previousRaw) / dtS
                        val prevVelocity = signal.velocityDegreesPerSecond
                        if (prevVelocity == 0f) instantVelocity
                        else prevVelocity + (instantVelocity - prevVelocity) * 0.5f
                    } else {
                        0f
                    }
                } else {
                    signal.velocityDegreesPerSecond = 0f
                }

                signal.latestAngleDegrees = clampedAngle
                signal.lastEventAtMs = nowMs
                signal.lastSignificantAngleDegrees = decision.nextSignificantAngle
                signal.stalled = decision.nextStalled
                if (!decision.nextStalled) {
                    signal.stallAngleDegrees = null
                }
                signal.wasAtRestPose = decision.nextAtRestPose
                signal.wasActivelyUnfolding = decision.nextActivelyUnfolding

                if (decision.isBaselineEstablishment) {
                    telemetry.baselineHingeEvents += 1L
                    // 折叠切屏引发短时 ON_STOP -> ON_START 时，若恢复后首帧角度相对停顿前已大幅变化，
                    // 补发一次过渡脉冲，避免首帧基线吞掉完整开合过程。
                    val stopDeltaMs = if (signal.lastStoppedAtMs > 0L) nowMs - signal.lastStoppedAtMs else -1L
                    if (shouldTriggerShortStopResumePulse(
                            stoppedDurationMs = stopDeltaMs,
                            angleBeforeStop = signal.lastAngleBeforeStopDegrees,
                            firstAngleAfterResume = clampedAngle,
                        )
                    ) {
                        val profile = resolveFoldableUnfoldShaderProfile(currentIntensity.value)
                        signal.fallbackPulseTiltDegrees = profile.fallbackPulseTiltDegrees
                        signal.fallbackPulseHoldUntilMs = nowMs + FOLDABLE_UNFOLD_ROLE_PULSE_HOLD_MS
                        signal.lastMovementAtMs = nowMs
                        signal.lastAngleBeforeStopDegrees = null
                        signal.lastStoppedAtMs = 0L
                        telemetry.fallbackPulseCount += 1
                        wakeChannel.trySend(Unit)
                    } else {
                        signal.lastAngleBeforeStopDegrees = null
                        signal.lastStoppedAtMs = 0L
                    }
                }

                if (decision.triggerFlatDetent) {
                    signal.lastDetentAtMs = nowMs
                    foldHaptic(AppRichHapticPattern.BOUNDARY_SNAP)
                }

                if (foldMode == FoldableUnfoldFoldMode.AUTO && !isCoarse) {
                    signal.autoSideSamples.recordHinge(event.timestamp, clampedAngle, decision)
                    updateAutoSideSelection(isHorizontalAxis, displayRotation)
                }

                if (decision.moved) {
                    telemetry.movedHingeEvents += 1L
                    signal.lastMovementAtMs = nowMs
                    if (decision.crossedOppositeRestPose) {
                        // 二值/粗挡位传感器从 0° 直接跳变到 180°（或反之），补发过渡脉冲确保磨砂可见。
                        val profile = resolveFoldableUnfoldShaderProfile(currentIntensity.value)
                        signal.fallbackPulseTiltDegrees = profile.fallbackPulseTiltDegrees
                        signal.fallbackPulseHoldUntilMs = nowMs + FOLDABLE_UNFOLD_ROLE_PULSE_HOLD_MS
                        telemetry.fallbackPulseCount += 1
                    } else if (!decision.nextAtRestPose &&
                        isLikelyFineHingeStep(
                            isCoarseSensor = isCoarse,
                            previousAngleDegrees = previousRaw,
                            nextAngleDegrees = clampedAngle,
                            hasObservedFineAngle = stats.hasObservedFineAngle,
                        )
                    ) {
                        signal.lastFineMovementAtMs = nowMs
                        diagnosticPulseActive = false
                        signal.fallbackPulseTiltDegrees = 0f
                        signal.fallbackPulseHoldUntilMs = 0L
                    }
                    wakeChannel.trySend(Unit)
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        fun updateRegistration(started: Boolean) {
            if (!started) {
                telemetry.lifecycleStopCount += 1
                signal.recordStopBeforeBackground(SystemClock.uptimeMillis())
                if (registered) sensorManager?.unregisterListener(listener)
                registered = false
                telemetry.sensorRegistered = false
                telemetry.gyroRegistered = false
                candidates.forEach { it.lastSampleAtMs = null }
                activeCandidate = null
                signal.resetSessionForBackground()
                autoMovingPhysicalSide = null
                diagnosticPulseActive = false
                tiltState.floatValue = 0f
                return
            }
            telemetry.lifecycleStartCount += 1
            if (sensorManager == null || candidates.isEmpty()) return
            if (!registered) {
                var anyRegistered = false
                var firstError: String? = null
                for (candidate in candidates) {
                    val outcome = registerHingeSensorWithFallback(
                        sensorManager = sensorManager,
                        listener = listener,
                        sensor = candidate.sensor,
                    )
                    candidate.registeredOk = outcome.registered
                    candidate.registeredDelayLabel = outcome.delayLabel
                    candidate.registrationError = outcome.error
                    if (outcome.registered) {
                        anyRegistered = true
                    } else if (firstError == null && outcome.error != null) {
                        firstError = outcome.error
                    }
                }
                var gyroOk = false
                if (anyRegistered && gyroSensor != null) {
                    gyroOk = runCatching {
                        sensorManager.registerListener(
                            listener,
                            gyroSensor,
                            SensorManager.SENSOR_DELAY_GAME,
                        )
                    }.getOrDefault(false)
                }
                registered = anyRegistered
                telemetry.sensorRegistered = registered
                telemetry.sensorRegistrationError = if (anyRegistered) null else firstError
                telemetry.gyroRegistered = gyroOk
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> updateRegistration(true)
                Lifecycle.Event.ON_STOP -> updateRegistration(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        updateRegistration(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            updateRegistration(false)
        }
    }

    LaunchedEffect(enabled) {
        if (!enabled) {
            tiltState.floatValue = 0f
            return@LaunchedEffect
        }
        while (true) {
            wakeChannel.receive()
            var lastFrameNanos = 0L
            while (true) {
                val nowNanos = withFrameNanos { it }
                val dtSeconds = if (lastFrameNanos == 0L) {
                    1f / 60f
                } else {
                    (nowNanos - lastFrameNanos) / 1_000_000_000f
                }
                lastFrameNanos = nowNanos

                val nowMs = SystemClock.uptimeMillis()
                val ageSeconds = if (signal.lastEventAtMs > 0L) {
                    (nowMs - signal.lastEventAtMs).coerceAtLeast(0L) / 1000f
                } else {
                    1f
                }
                val estimatedAngle = if (signal.isCoarseSensor) {
                    signal.latestAngleDegrees
                } else {
                    estimateFoldableHingeAngle(
                        lastAngleDegrees = signal.latestAngleDegrees,
                        velocityDegreesPerSecond = signal.velocityDegreesPerSecond,
                        ageSeconds = ageSeconds,
                    )
                }
                val activeFormFactor = currentFormFactor.value
                val activePosture = currentFoldPosture.value
                val inHoverZone = isInFoldableHoverZone(
                    hingeAngleDegrees = estimatedAngle,
                    formFactor = activeFormFactor,
                    foldPosture = activePosture,
                )
                val idleDelayMs = resolveFoldableUnfoldIdleClearDelayMs(
                    hingeAngleDegrees = estimatedAngle,
                    isCoarseSensor = signal.isCoarseSensor,
                    formFactor = activeFormFactor,
                    foldPosture = activePosture,
                )
                val isMoving = signal.lastMovementAtMs > 0L &&
                    (nowMs - signal.lastMovementAtMs) <= idleDelayMs

                if (signal.fallbackPulseTiltDegrees > 0f && nowMs >= signal.fallbackPulseHoldUntilMs) {
                    signal.fallbackPulseTiltDegrees = stepFoldableUnfoldTilt(
                        currentTiltDegrees = signal.fallbackPulseTiltDegrees,
                        targetTiltDegrees = 0f,
                        dtSeconds = dtSeconds,
                        isSettlingToRest = true,
                        isSettlingInHoverZone = inHoverZone,
                    )
                }

                val mode = currentFoldMode.value
                val isSinglePaneMoving = when (mode) {
                    FoldableUnfoldFoldMode.SYMMETRIC -> false
                    FoldableUnfoldFoldMode.SINGLE_LEFT,
                    FoldableUnfoldFoldMode.SINGLE_RIGHT -> true
                    FoldableUnfoldFoldMode.AUTO -> (autoMovingPhysicalSide ?: 0) != 0
                }
                val effectiveSwap = resolveEffectiveSwapHingeDegrees(
                    profile = signal.learnedProfile,
                    formFactor = activeFormFactor,
                )
                val angularSpeedDps = abs(signal.velocityDegreesPerSecond)
                val displayRole = currentDisplayRole.value
                val targetTilt = resolveFoldableUnfoldTargetTiltDegrees(
                    hingeAngleDegrees = estimatedAngle,
                    displayRole = displayRole,
                    // 收尾帧仍有运动时间戳，休止态内的角度波动不能重新起雾。
                    isHingeMoving = isMoving && !signal.wasAtRestPose,
                    intensity = currentIntensity.value,
                    swapHingeDegrees = effectiveSwap,
                    fallbackPulseTiltDegrees = signal.fallbackPulseTiltDegrees,
                    isSinglePaneMoving = isSinglePaneMoving,
                    formFactor = activeFormFactor,
                    foldPosture = activePosture,
                    angularSpeedDps = angularSpeedDps,
                )
                val isSettlingToRest = !isMoving && targetTilt < FOLDABLE_UNFOLD_TILT_EPSILON
                val nextTilt = stepFoldableUnfoldTilt(
                    currentTiltDegrees = tiltState.floatValue,
                    targetTiltDegrees = targetTilt,
                    dtSeconds = dtSeconds,
                    isSettlingToRest = isSettlingToRest,
                    angularSpeedDps = angularSpeedDps,
                    isSettlingInHoverZone = inHoverZone,
                )
                tiltState.floatValue = nextTilt
                telemetry.recordTilt(nextTilt)

                val settled = nextTilt < FOLDABLE_UNFOLD_TILT_EPSILON &&
                    targetTilt < FOLDABLE_UNFOLD_TILT_EPSILON &&
                    signal.fallbackPulseTiltDegrees < FOLDABLE_UNFOLD_TILT_EPSILON &&
                    !isMoving
                if (settled) {
                    tiltState.floatValue = 0f
                    signal.velocityDegreesPerSecond = 0f
                    autoMovingPhysicalSide = null
                    diagnosticPulseActive = false
                    signal.autoSideSamples.clearHingeWindow()
                    signal.calibratedImuThisGesture = false
                    val settleAngle = signal.latestAngleDegrees
                    if (settleAngle != null && !signal.wasAtRestPose) {
                        // 半折悬停静止散雾后进入滞回态，防轻点屏幕引起微震闪糊。
                        signal.stalled = true
                        signal.stallAngleDegrees = settleAngle
                    }
                    break
                }
            }
        }
    }

    val triggerDiagnosticTestPulse: () -> Unit = remember(signal, wakeChannel, currentIntensity, telemetry) {
        {
            val nowMs = SystemClock.uptimeMillis()
            val profile = resolveFoldableUnfoldShaderProfile(currentIntensity.value)
            signal.fallbackPulseTiltDegrees = profile.fallbackPulseTiltDegrees
            signal.fallbackPulseHoldUntilMs = nowMs + 420L
            diagnosticPulseActive = true
            signal.lastMovementAtMs = nowMs
            signal.stalled = false
            telemetry.fallbackPulseCount += 1
            wakeChannel.trySend(Unit)
        }
    }

    return remember(
        tiltState,
        autoMovingPhysicalSideState,
        learnedFoldSplitsLongState,
        currentFormFactor,
        currentDisplayRole,
        diagnosticsState,
        triggerDiagnosticTestPulse,
    ) {
        FoldableUnfoldTiltEngineResult(
            tiltState = tiltState,
            autoMovingPhysicalSideState = autoMovingPhysicalSideState,
            learnedFoldSplitsLongState = learnedFoldSplitsLongState,
            formFactorState = currentFormFactor,
            displayRoleState = currentDisplayRole,
            diagnosticsState = diagnosticsState,
            triggerDiagnosticTestPulse = triggerDiagnosticTestPulse,
        )
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun rememberFoldableUnfoldShaders(
    onError: ((String) -> Unit)? = null,
): Pair<RuntimeShader, RuntimeShader>? {
    return remember {
        runCatching {
            RuntimeShader(FOLDABLE_UNFOLD_PASS1_AGSL) to RuntimeShader(FOLDABLE_UNFOLD_PASS2_AGSL)
        }.onFailure { error ->
            val summary = "${error.javaClass.simpleName}: ${error.message.orEmpty().take(160)}"
            onError?.invoke(summary)
            Logger.e(FOLDABLE_UNFOLD_LOG_TAG, "折叠屏铰链磨砂 AGSL 着色器编译失败", error)
        }.getOrNull()
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun Modifier.applyFoldableUnfoldRuntimeShader(
    tiltState: State<Float>,
    autoMovingPhysicalSideState: State<Int?>,
    paneBlurAllowedState: State<Boolean>,
    learnedFoldSplitsLongState: State<Boolean?>,
    formFactorState: State<FoldableFormFactor>,
    displayRoleState: State<AppFoldableDisplayRole>,
    renderActiveProvider: () -> Boolean,
    adaptiveInfo: AppWindowAdaptiveInfo,
    intensity: FoldableUnfoldFrostIntensity,
    foldMode: FoldableUnfoldFoldMode,
    isDarkTheme: Boolean,
    liquidGlassEnabled: Boolean,
    localPaneCenteredHinge: Boolean = false,
    precompiledShaders: Pair<RuntimeShader, RuntimeShader>? = null,
    telemetry: FoldableHingeDiagnosticTelemetry? = null,
): Modifier {
    val shaders = precompiledShaders ?: rememberFoldableUnfoldShaders() ?: return this
    val (pass1Shader, pass2Shader) = shaders
    val context = LocalContext.current
    val density = LocalDensity.current
    val pxPerMm = remember(context, density) {
        val xdpi = context.resources.displayMetrics.xdpi
        if (xdpi.isFinite() && xdpi > 40f) xdpi / 25.4f else (density.density * 160f) / 25.4f
    }
    val densityScale = density.density
    val latestAdaptiveInfo = rememberUpdatedState(adaptiveInfo)
    val latestProfile = rememberUpdatedState(resolveFoldableUnfoldShaderProfile(intensity))
    val latestFoldMode = rememberUpdatedState(foldMode)
    val latestRenderActiveProvider = rememberUpdatedState(renderActiveProvider)
    val latestDark = rememberUpdatedState(isDarkTheme)
    val latestLiquidGlass = rememberUpdatedState(liquidGlassEnabled)

    return this.graphicsLayer {
        val tilt = tiltState.value
        val w = size.width
        val h = size.height
        if (tilt < FOLDABLE_UNFOLD_TILT_EPSILON || w <= 1f || h <= 1f) {
            renderEffect = null
            clip = false
            return@graphicsLayer
        }
        if (!latestRenderActiveProvider.value()) {
            telemetry?.recordRenderBlocked(telemetry.gateSnapshotProvider())
            renderEffect = null
            clip = false
            return@graphicsLayer
        }
        val info = latestAdaptiveInfo.value
        val profile = latestProfile.value
        val foldingFeature = info.foldingFeature
        val activeFormFactor = formFactorState.value
        val effectiveRole = if (localPaneCenteredHinge) {
            AppFoldableDisplayRole.Inner
        } else {
            displayRoleState.value
        }
        val foldMode = latestFoldMode.value
        val autoMovingPhysicalSide = autoMovingPhysicalSideState.value
        val paneBlurAllowed = paneBlurAllowedState.value
        val rawHingeCenter = if (localPaneCenteredHinge) {
            null
        } else {
            foldingFeature.hingeBounds?.let { bounds ->
                if (foldingFeature.hingeOrientation == AppHingeOrientation.Horizontal) {
                    (bounds.top + bounds.bottom) * 0.5f
                } else {
                    (bounds.left + bounds.right) * 0.5f
                }
            }
        }
        val geometry = resolveFoldableShaderGeometry(
            widthPx = w,
            heightPx = h,
            displayRole = effectiveRole,
            hingeOrientation = if (localPaneCenteredHinge) AppHingeOrientation.Vertical else foldingFeature.hingeOrientation,
            hingeCenterAxisPx = rawHingeCenter,
            displayRotation = info.displayContext.displayRotation,
            learnedFoldSplitsLong = learnedFoldSplitsLongState.value,
            foldMode = foldMode,
            autoMovingPhysicalSide = autoMovingPhysicalSide,
            formFactor = activeFormFactor,
        )
        val normalizedAttenuation = resolveNormalizedAttenuationFactor(
            baseAttenuationFactor = profile.attenuationFactor,
            pxPerMm = pxPerMm,
        )
        val horizontalAxis = if (geometry.isHorizontalHinge) 1f else 0f
        val maxBlurRadiusPx = profile.maxBlurRadiusDp * densityScale
        pass2Shader.setFloatUniform("resolution", w, h)
        pass2Shader.setFloatUniform("tiltDegrees", tilt)
        pass2Shader.setFloatUniform("hingePos", geometry.hingePosPx)
        pass2Shader.setFloatUniform("eyePos", geometry.eyePosPx)
        pass2Shader.setFloatUniform("eyeDistancePx", FOLDABLE_UNFOLD_EYE_DISTANCE_MM * pxPerMm)
        pass2Shader.setFloatUniform("horizontalAxis", horizontalAxis)
        pass2Shader.setFloatUniform("paneSide", geometry.paneSide)
        pass2Shader.setFloatUniform("blurSpread", profile.blurSpread)
        pass2Shader.setFloatUniform("maxBlurRadiusPx", maxBlurRadiusPx)
        pass2Shader.setFloatUniform("attenuationFactor", normalizedAttenuation)
        pass2Shader.setFloatUniform("minLightKeep", profile.minLightKeep)
        pass2Shader.setFloatUniform("creaseHighlightStrength", profile.creaseHighlightStrength)
        pass2Shader.setFloatUniform("creaseOnly", if (paneBlurAllowed) 0f else 1f)
        pass2Shader.setFloatUniform("isDarkTheme", if (latestDark.value) 1f else 0f)
        pass2Shader.setFloatUniform("liquidGlassAccent", if (latestLiquidGlass.value) 1f else 0f)
        val pass2Effect = RenderEffect.createRuntimeShaderEffect(pass2Shader, "content")
        renderEffect = if (paneBlurAllowed) {
            pass1Shader.setFloatUniform("resolution", w, h)
            pass1Shader.setFloatUniform("tiltDegrees", tilt)
            pass1Shader.setFloatUniform("hingePos", geometry.hingePosPx)
            pass1Shader.setFloatUniform("horizontalAxis", horizontalAxis)
            pass1Shader.setFloatUniform("paneSide", geometry.paneSide)
            pass1Shader.setFloatUniform("blurSpread", profile.blurSpread)
            pass1Shader.setFloatUniform("maxBlurRadiusPx", maxBlurRadiusPx)
            val pass1Effect = RenderEffect.createRuntimeShaderEffect(pass1Shader, "content")
            RenderEffect.createChainEffect(pass2Effect, pass1Effect).asComposeRenderEffect()
        } else {
            pass2Effect.asComposeRenderEffect()
        }
        clip = true
        telemetry?.recordRenderEffectApplied(
            tiltDegrees = tilt,
            hingePosPx = geometry.hingePosPx,
            paneSide = geometry.paneSide,
            isHorizontal = geometry.isHorizontalHinge,
            maxBlurRadiusPx = if (paneBlurAllowed) maxBlurRadiusPx else 0f,
        )
    }
}
