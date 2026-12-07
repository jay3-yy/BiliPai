package com.android.purebilibili.feature.settings.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppPrimaryButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.appVerticalScroll
import com.android.purebilibili.core.ui.foldable.FOLDABLE_UNFOLD_MAX_VALID_RAW_ANGLE_DEGREES
import com.android.purebilibili.core.ui.foldable.FOLDABLE_UNFOLD_MOVEMENT_THRESHOLD_DEGREES
import com.android.purebilibili.core.ui.foldable.FoldableDiagnosticFinding
import com.android.purebilibili.core.ui.foldable.FoldableDiagnosticIssueCode
import com.android.purebilibili.core.ui.foldable.FoldableDiagnosticSeverity
import com.android.purebilibili.core.ui.foldable.FoldableDiagnosticSnapshot
import com.android.purebilibili.core.ui.foldable.FoldableHingeCandidateDescriptor
import com.android.purebilibili.core.ui.foldable.FoldableHostGateSnapshot
import com.android.purebilibili.core.ui.foldable.LocalFoldableHingeDiagnosticsTelemetry
import com.android.purebilibili.core.ui.foldable.LocalFoldableHingeMotion
import com.android.purebilibili.core.ui.foldable.diagnoseFoldableUnfoldIssues
import com.android.purebilibili.core.ui.foldable.formatFoldableHingeDiagnosticsReport
import com.android.purebilibili.core.ui.foldable.isCoarseHingeAngleSensor
import com.android.purebilibili.core.ui.foldable.isNearCoarseHingeStop
import com.android.purebilibili.core.ui.foldable.observeDistinctHingeAngle
import com.android.purebilibili.core.ui.foldable.registerHingeSensorWithFallback
import com.android.purebilibili.core.ui.foldable.rememberDetectedFoldableFormFactor
import com.android.purebilibili.core.ui.foldable.selectPreferredHingeCandidateIndex
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import com.android.purebilibili.core.util.declaresFoldableHingeAngleSensor
import com.android.purebilibili.core.util.findFoldableHingeAngleSensors
import com.android.purebilibili.core.util.findSuspiciousUnmatchedFoldableSensors
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt
import com.android.purebilibili.core.ui.AppStatusPillBus

private class StandaloneProbeCandidate(val sensor: Sensor) {
    var events = 0
    var lastSampleAtMs: Long? = null
    var registeredOk: Boolean? = null
    var delayLabel: String? = null
    var error: String? = null
    var lastRaw: Float? = null
    var lastSignificantAngle: Float? = null
    val distinctRounded = LinkedHashSet<Int>()
    val resolution: Float
        get() = sensor.resolution.takeIf { it.isFinite() && it > 0f } ?: 1f
    val isStandard: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && sensor.type == Sensor.TYPE_HINGE_ANGLE
    val hasObservedFineAngle: Boolean
        get() = distinctRounded.any { !isNearCoarseHingeStop(it.toFloat()) }
    val looksCoarse: Boolean
        get() = isCoarseHingeAngleSensor(
            resolutionDegrees = sensor.resolution,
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
        val delayPart = delayLabel?.let { ",delay=$it" }.orEmpty()
        val errPart = error?.let { ",err=$it" }.orEmpty()
        val rawPart = lastRaw?.let { ",last=${"%.1f".format(it)}" }.orEmpty()
        return "${sensor.name}(type=${sensor.type},std=$isStandard,res=${sensor.resolution}," +
            "range=${sensor.maximumRange},mode=$mode,wake=${sensor.isWakeUpSensor}," +
            "reg=${registeredOk ?: "na"}$delayPart$errPart,ev=$events$rawPart)"
    }
}

private data class StandaloneSensorProbeState(
    val candidateCount: Int = 0,
    val candidateSummaries: List<String> = emptyList(),
    val activeSensorName: String? = null,
    val isStandard: Boolean = false,
    val isCoarse: Boolean = false,
    val registered: Boolean = false,
    val registrationError: String? = null,
    val latestAngleDegrees: Int? = null,
    val totalRawEvents: Long = 0L,
    val movedEvents: Long = 0L,
    val rejectedEvents: Long = 0L,
    val lastRejectedRaw: Float? = null,
    val gyroRegistered: Boolean = false,
    val gyroEvents: Long = 0L,
)

private fun formatSuspiciousSensorSummary(sensor: Sensor): String {
    val mode = when (sensor.reportingMode) {
        Sensor.REPORTING_MODE_CONTINUOUS -> "cont"
        Sensor.REPORTING_MODE_ON_CHANGE -> "onChange"
        Sensor.REPORTING_MODE_ONE_SHOT -> "oneShot"
        Sensor.REPORTING_MODE_SPECIAL_TRIGGER -> "special"
        else -> "${sensor.reportingMode}"
    }
    return "${sensor.name}(type=${sensor.type},str=${sensor.stringType.orEmpty()}," +
        "res=${sensor.resolution},range=${sensor.maximumRange},mode=$mode,wake=${sensor.isWakeUpSensor})"
}

/**
 * 为设置页入口生成简洁的一行折叠屏诊断摘要。
 */
@Composable
internal fun rememberFoldableDiagnosticsEntrySubtitle(): String {
    val context = LocalContext.current
    val hostView = LocalView.current
    val adaptiveInfo = LocalAppWindowAdaptiveInfo.current
    val motionState = LocalFoldableHingeMotion.current
    val telemetry = motionState?.telemetry ?: LocalFoldableHingeDiagnosticsTelemetry.current
    val hasFeature = remember(context) { context.declaresFoldableHingeAngleSensor() }
    val sensorCount = remember(context) {
        context.getSystemService(SensorManager::class.java)?.findFoldableHingeAngleSensors()?.size ?: 0
    }
    val gates = telemetry?.gateSnapshotProvider?.invoke() ?: FoldableHostGateSnapshot(
        supported = false,
        isMultiWindow = adaptiveInfo.displayContext.isInMultiWindowMode,
        isHardwareAccelerated = hostView.isHardwareAccelerated,
    )
    val diagnostics = motionState?.diagnosticsState?.value
    val findings = diagnoseFoldableUnfoldIssues(
        FoldableDiagnosticSnapshot(
            sdkInt = Build.VERSION.SDK_INT,
            supported = gates.supported,
            hasFeatureHingeAngle = hasFeature,
            userEnabled = gates.userEnabled,
            reduceMotion = gates.reduceMotion,
            isInMultiWindowMode = gates.isMultiWindow,
            isInPipMode = gates.isPipMode,
            isHardwareAccelerated = hostView.isHardwareAccelerated,
            shadersReady = diagnostics?.shadersReady ?: gates.shadersReady,
            shaderError = telemetry?.shaderError,
            candidateCount = telemetry?.candidateCountProvider?.invoke()?.takeIf { it > 0 } ?: sensorCount,
            sensorRegistered = telemetry?.sensorRegistered == true,
            sensorRegistrationError = telemetry?.sensorRegistrationError,
            isCoarseSensor = diagnostics?.isCoarseSensor == true,
            totalRawHingeEvents = telemetry?.totalRawHingeEvents ?: 0L,
            movedHingeEvents = telemetry?.movedHingeEvents ?: 0L,
            rejectedHingeEvents = telemetry?.rejectedHingeEvents ?: 0L,
            lastRejectedRawAngle = telemetry?.lastRejectedRawAngle,
            gyroRegistered = telemetry?.gyroRegistered == true,
            gyroEventCount = telemetry?.gyroEventCount ?: 0L,
            roleTransitionCount = telemetry?.roleTransitionCount ?: 0,
            postureTransitionCount = telemetry?.postureTransitionCount ?: 0,
            fallbackPulseCount = telemetry?.fallbackPulseCount ?: 0,
            lifecycleStopCount = telemetry?.lifecycleStopCount ?: 0,
            maxObservedTiltDegrees = telemetry?.maxObservedTiltDegrees ?: 0f,
            appliedRenderFrames = telemetry?.appliedRenderFrames ?: 0L,
            renderBlockedByLowBlurCount = telemetry?.renderBlockedByLowBlurCount ?: 0L,
            renderBlockedBySurfaceViewCount = telemetry?.renderBlockedBySurfaceViewCount ?: 0L,
            hasObservedHingeInteraction = (telemetry?.roleTransitionCount ?: 0) > 0 ||
                (telemetry?.postureTransitionCount ?: 0) > 0,
        )
    )
    val errorCount = findings.count { it.severity == FoldableDiagnosticSeverity.ERROR }
    val warningCount = findings.count { it.severity == FoldableDiagnosticSeverity.WARNING }
    return when {
        errorCount > 0 -> stringResource(R.string.animation_foldable_unfold_diag_entry_errors, errorCount)
        warningCount > 0 -> stringResource(R.string.animation_foldable_unfold_diag_entry_warnings, warningCount)
        diagnostics?.latestAngleDegrees != null -> stringResource(
            R.string.animation_foldable_unfold_diag_entry_healthy_angle,
            diagnostics.latestAngleDegrees,
        )
        else -> stringResource(R.string.animation_foldable_unfold_diag_entry_subtitle)
    }
}

/**
 * 折叠屏铰链动效交互式诊断面板：
 * - 即使宿主未识别为折叠屏、处于多窗口或动效开关关闭，仍能挂载只读实时探针检测传感器与陀螺仪；
 * - 自动分析根因（权限拦截、离散角度、切屏 ON_STOP、多窗口门控、AGSL 着色器异常等）；
 * - 支持一键触发单次测试磨砂脉冲以独立验证 GPU 着色器管线，并支持一键复制完整诊断报告。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FoldableUnfoldDiagnosticsSheet(
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val hostView = LocalView.current
    val adaptiveInfo = LocalAppWindowAdaptiveInfo.current
    val motionState = LocalFoldableHingeMotion.current
    val hostTelemetry = motionState?.telemetry ?: LocalFoldableHingeDiagnosticsTelemetry.current
    val detectedFormFactor = rememberDetectedFoldableFormFactor(adaptiveInfo)
    val hasFeatureHingeAngle = remember(context) { context.declaresFoldableHingeAngleSensor() }

    val suspiciousSensors = remember(context) {
        val sensorManager = context.getSystemService(SensorManager::class.java)
        if (sensorManager == null) {
            emptyList()
        } else {
            val matched = sensorManager.findFoldableHingeAngleSensors()
            sensorManager.findSuspiciousUnmatchedFoldableSensors(matched)
                .map(::formatSuspiciousSensorSummary)
        }
    }

    // 打开面板期间轻量刷新普通内存遥测，关闭后协程自动取消。
    var refreshTick by remember { mutableIntStateOf(0) }
    val initialPosture = remember { adaptiveInfo.posture }
    val initialDisplayRole = remember { adaptiveInfo.displayContext.foldableDisplayRole }
    var observedSheetFoldChange by remember { mutableStateOf(false) }
    if (!observedSheetFoldChange &&
        (adaptiveInfo.posture != initialPosture ||
            adaptiveInfo.displayContext.foldableDisplayRole != initialDisplayRole)
    ) {
        observedSheetFoldChange = true
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(300L)
            refreshTick += 1
        }
    }

    // 当宿主未运行 motionState（例如未被识别为折叠屏、开关关闭或被多窗口门控拦截）时，
    // 面板打开期间自动挂载独立只读探针，实时检查系统是否能注册并回调铰链/陀螺仪事件。
    val useStandaloneProbe = motionState == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
    var probeState by remember { mutableStateOf(StandaloneSensorProbeState()) }
    DisposableEffect(useStandaloneProbe, context) {
        if (!useStandaloneProbe) {
            return@DisposableEffect onDispose {}
        }
        val sensorManager = context.getSystemService(SensorManager::class.java)
        val candidates = sensorManager?.findFoldableHingeAngleSensors().orEmpty()
            .map(::StandaloneProbeCandidate)
        val gyroSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
        var rawEvents = 0L
        var movedEvents = 0L
        var rejectedEvents = 0L
        var lastRejected: Float? = null
        var gyroEvents = 0L
        var latestAngle: Int? = null
        var active: StandaloneProbeCandidate? = candidates.firstOrNull()
        var anyRegistered = false
        var firstError: String? = null
        var gyroRegistered = false

        fun publishProbeState() {
            val chosen = active ?: candidates.firstOrNull()
            probeState = StandaloneSensorProbeState(
                candidateCount = candidates.size,
                candidateSummaries = candidates.map(StandaloneProbeCandidate::formatSummary),
                activeSensorName = chosen?.sensor?.name,
                isStandard = chosen?.isStandard == true,
                isCoarse = chosen?.looksCoarse ?: false,
                registered = anyRegistered,
                registrationError = if (anyRegistered) null else firstError,
                latestAngleDegrees = latestAngle,
                totalRawEvents = rawEvents,
                movedEvents = movedEvents,
                rejectedEvents = rejectedEvents,
                lastRejectedRaw = lastRejected,
                gyroRegistered = gyroRegistered,
                gyroEvents = gyroEvents,
            )
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.sensor.type == Sensor.TYPE_GYROSCOPE) {
                    gyroEvents += 1L
                    if (gyroEvents <= 3L || gyroEvents % 20L == 0L) publishProbeState()
                    return
                }
                val angle = event.values.firstOrNull() ?: return
                if (!angle.isFinite() || angle < -5f || angle > FOLDABLE_UNFOLD_MAX_VALID_RAW_ANGLE_DEGREES) {
                    rejectedEvents += 1L
                    lastRejected = angle
                    publishProbeState()
                    return
                }
                val candidate = candidates.firstOrNull { it.sensor == event.sensor } ?: return
                val nowMs = SystemClock.uptimeMillis()
                candidate.events += 1
                candidate.lastSampleAtMs = nowMs
                candidate.lastRaw = angle
                observeDistinctHingeAngle(candidate.distinctRounded, angle)
                val preferredIndex = selectPreferredHingeCandidateIndex(
                    candidates.map { item ->
                        FoldableHingeCandidateDescriptor(
                            isStandard = item.isStandard,
                            looksCoarse = item.looksCoarse,
                            resolutionDegrees = item.resolution,
                            lastSampleAtMs = item.lastSampleAtMs,
                        )
                    },
                    nowMs = nowMs,
                )
                val preferred = preferredIndex?.let(candidates::get) ?: candidate
                if (preferred !== candidate) {
                    publishProbeState()
                    return
                }
                rawEvents += 1L
                val clamped = angle.coerceIn(0f, 180f)
                val anchor = candidate.lastSignificantAngle
                if (anchor == null) {
                    candidate.lastSignificantAngle = clamped
                } else if (abs(clamped - anchor) >= FOLDABLE_UNFOLD_MOVEMENT_THRESHOLD_DEGREES) {
                    candidate.lastSignificantAngle = clamped
                    movedEvents += 1L
                }
                active = candidate
                latestAngle = clamped.roundToInt()
                publishProbeState()
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        if (sensorManager != null) {
            for (candidate in candidates) {
                val outcome = registerHingeSensorWithFallback(sensorManager, listener, candidate.sensor)
                candidate.registeredOk = outcome.registered
                candidate.delayLabel = outcome.delayLabel
                candidate.error = outcome.error
                if (outcome.registered) {
                    anyRegistered = true
                } else if (firstError == null && outcome.error != null) {
                    firstError = outcome.error
                }
            }
            if (gyroSensor != null) {
                gyroRegistered = runCatching {
                    sensorManager.registerListener(listener, gyroSensor, SensorManager.SENSOR_DELAY_UI)
                }.getOrDefault(false)
            }
        }
        publishProbeState()

        onDispose {
            sensorManager?.unregisterListener(listener)
        }
    }

    // 读取当前帧快照（引用 refreshTick 触发轻量刷新）
    val unusedTick = refreshTick
    val gates = hostTelemetry?.gateSnapshotProvider?.invoke() ?: FoldableHostGateSnapshot(
        supported = false,
        isMultiWindow = adaptiveInfo.displayContext.isInMultiWindowMode,
        isHardwareAccelerated = hostView.isHardwareAccelerated,
    )
    val motionDiag = motionState?.diagnosticsState?.value
    val activeSensorName = motionDiag?.activeSensorName ?: probeState.activeSensorName
    val isStandardSensor = if (motionState != null) motionDiag?.isStandardSensor == true else probeState.isStandard
    val isCoarseSensor = if (motionState != null) motionDiag?.isCoarseSensor == true else probeState.isCoarse
    val latestAngleDegrees = motionDiag?.latestAngleDegrees ?: probeState.latestAngleDegrees
    val candidateSummaries = if (motionState != null) {
        hostTelemetry?.candidateSnapshotProvider?.invoke().orEmpty()
            .ifEmpty { motionDiag?.candidateSummaries.orEmpty() }
    } else {
        probeState.candidateSummaries
    }
    val candidateCount = if (motionState != null) {
        hostTelemetry?.candidateCountProvider?.invoke() ?: candidateSummaries.size
    } else {
        probeState.candidateCount
    }
    val sensorRegistered = if (motionState != null) hostTelemetry?.sensorRegistered == true else probeState.registered
    val sensorRegError = if (motionState != null) hostTelemetry?.sensorRegistrationError else probeState.registrationError
    val totalRawEvents = if (motionState != null) hostTelemetry?.totalRawHingeEvents ?: 0L else probeState.totalRawEvents
    val movedEvents = if (motionState != null) hostTelemetry?.movedHingeEvents ?: 0L else probeState.movedEvents
    val rejectedEvents = if (motionState != null) hostTelemetry?.rejectedHingeEvents ?: 0L else probeState.rejectedEvents
    val lastRejectedRaw = if (motionState != null) hostTelemetry?.lastRejectedRawAngle else probeState.lastRejectedRaw
    val gyroRegistered = if (motionState != null) hostTelemetry?.gyroRegistered == true else probeState.gyroRegistered
    val gyroEvents = if (motionState != null) hostTelemetry?.gyroEventCount ?: 0L else probeState.gyroEvents
    val roleTransitions = hostTelemetry?.roleTransitionCount ?: 0
    val postureTransitions = hostTelemetry?.postureTransitionCount ?: 0
    val fallbackPulses = hostTelemetry?.fallbackPulseCount ?: 0
    val lifecycleStops = hostTelemetry?.lifecycleStopCount ?: 0
    val maxObservedTilt = hostTelemetry?.maxObservedTiltDegrees ?: 0f
    val appliedRenderFrames = hostTelemetry?.appliedRenderFrames ?: 0L
    val maxAppliedTilt = hostTelemetry?.maxAppliedTiltDegrees ?: 0f
    val lastAppliedGeo = hostTelemetry?.lastAppliedGeometry
    val shaderError = hostTelemetry?.shaderError
    val shadersReady = motionDiag?.shadersReady ?: gates.shadersReady
    val formFactor = motionState?.formFactorState?.value ?: detectedFormFactor
    val liveTiltDegrees = motionState?.tiltDegreesState?.value ?: 0f

    val snapshot = FoldableDiagnosticSnapshot(
        sdkInt = Build.VERSION.SDK_INT,
        supported = gates.supported,
        hasFeatureHingeAngle = hasFeatureHingeAngle,
        userEnabled = gates.userEnabled,
        reduceMotion = gates.reduceMotion,
        isInMultiWindowMode = gates.isMultiWindow,
        isInPipMode = gates.isPipMode,
        isHardwareAccelerated = hostView.isHardwareAccelerated,
        shadersReady = shadersReady,
        shaderError = shaderError,
        candidateCount = candidateCount,
        suspiciousUnmatchedSensorCount = suspiciousSensors.size,
        sensorRegistered = sensorRegistered,
        sensorRegistrationError = sensorRegError,
        isCoarseSensor = isCoarseSensor,
        totalRawHingeEvents = totalRawEvents,
        movedHingeEvents = movedEvents,
        rejectedHingeEvents = rejectedEvents,
        lastRejectedRawAngle = lastRejectedRaw,
        gyroRegistered = gyroRegistered,
        gyroEventCount = gyroEvents,
        roleTransitionCount = roleTransitions,
        postureTransitionCount = postureTransitions,
        fallbackPulseCount = fallbackPulses,
        lifecycleStopCount = lifecycleStops,
        maxObservedTiltDegrees = maxObservedTilt,
        appliedRenderFrames = appliedRenderFrames,
        renderBlockedByLowBlurCount = hostTelemetry?.renderBlockedByLowBlurCount ?: 0L,
        renderBlockedBySurfaceViewCount = hostTelemetry?.renderBlockedBySurfaceViewCount ?: 0L,
        hasObservedHingeInteraction = observedSheetFoldChange || roleTransitions > 0 || postureTransitions > 0,
    )
    val findings = remember(snapshot, unusedTick) {
        diagnoseFoldableUnfoldIssues(snapshot)
    }

    val copiedToastText = stringResource(R.string.animation_foldable_unfold_diag_copied)
    val testPulseToastText = stringResource(R.string.animation_foldable_unfold_diag_test_pulse_sent)

    AppModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 580.dp)
                .navigationBarsPadding()
                .appVerticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 4.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AppText(
                    text = stringResource(R.string.animation_foldable_unfold_diag_sheet_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = AppContentColors.primaryText(),
                )
                AppText(
                    text = stringResource(
                        R.string.animation_foldable_unfold_diag_sheet_subtitle,
                        "${Build.MANUFACTURER} ${Build.MODEL}",
                        Build.VERSION.RELEASE,
                        Build.VERSION.SDK_INT,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
            }

            // 1. 自动排查结论卡片
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppText(
                    text = stringResource(R.string.animation_foldable_unfold_diag_section_findings),
                    style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
                    fontWeight = FontWeight.SemiBold,
                    color = AppContentColors.primaryText(),
                )
                findings.forEach { finding ->
                    FoldableDiagnosticFindingCard(finding = finding)
                }
            }

            // 2. 实时监测面板（引导用户在面板打开时直接开合设备）
            val cardShape = AppShapes.container(ContainerLevel.Card)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(AppSurfaceTokens.cardContainer())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppText(
                        text = stringResource(R.string.animation_foldable_unfold_diag_section_live),
                        style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
                        fontWeight = FontWeight.SemiBold,
                        color = AppContentColors.primaryText(),
                    )
                    if (useStandaloneProbe) {
                        AppText(
                            text = stringResource(R.string.animation_foldable_unfold_diag_probe_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                AppText(
                    text = stringResource(R.string.animation_foldable_unfold_diag_live_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
                Spacer(modifier = Modifier.height(2.dp))
                val display = adaptiveInfo.displayContext
                DiagnosticMetricRow(
                    label = stringResource(R.string.animation_foldable_unfold_diag_metric_screen),
                    value = "${display.foldableDisplayRole} · $formFactor · ${display.currentWindowWidthDp}×${display.currentWindowHeightDp}dp" +
                        if (gates.isMultiWindow) " (MultiWin)" else "",
                )
                DiagnosticMetricRow(
                    label = stringResource(R.string.animation_foldable_unfold_diag_metric_posture),
                    value = "${adaptiveInfo.posture} · ${adaptiveInfo.foldingFeature.hingeOrientation} · " +
                        "featureHinge=$hasFeatureHingeAngle",
                )
                DiagnosticMetricRow(
                    label = stringResource(R.string.animation_foldable_unfold_diag_metric_sensor),
                    value = "${activeSensorName ?: "none"} · " +
                        "${latestAngleDegrees?.let { "${it}°" } ?: "--"} · " +
                        "raw=$totalRawEvents / moved=$movedEvents · gyro=$gyroEvents",
                )
                DiagnosticMetricRow(
                    label = stringResource(R.string.animation_foldable_unfold_diag_metric_render),
                    value = "tilt=${"%.1f".format(liveTiltDegrees)}° (max ${"%.1f".format(maxObservedTilt)}°) · " +
                        "frames=$appliedRenderFrames · shader=${if (shadersReady) "OK" else "OFF"}",
                )
                DiagnosticMetricRow(
                    label = stringResource(R.string.animation_foldable_unfold_diag_metric_lifecycle),
                    value = "ON_STOP=$lifecycleStops · roleSwaps=$roleTransitions · posture=$postureTransitions · pulses=$fallbackPulses",
                )
            }

            // 3. 传感器清单（含已匹配与未匹配但名称疑似折叠/霍尔/姿态的传感器）
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(AppSurfaceTokens.cardContainer())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AppText(
                    text = stringResource(
                        R.string.animation_foldable_unfold_diag_section_sensors,
                        candidateSummaries.size,
                        suspiciousSensors.size,
                    ),
                    style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
                    fontWeight = FontWeight.SemiBold,
                    color = AppContentColors.primaryText(),
                )
                if (candidateSummaries.isEmpty()) {
                    AppText(
                        text = stringResource(R.string.animation_foldable_unfold_diag_no_candidates),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                } else {
                    candidateSummaries.forEach { summary ->
                        AppText(
                            text = "• $summary",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = AppContentColors.secondaryText(),
                        )
                    }
                }
                if (suspiciousSensors.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    AppText(
                        text = stringResource(R.string.animation_foldable_unfold_diag_suspicious_header),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                    suspiciousSensors.forEach { summary ->
                        AppText(
                            text = "• $summary",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = AppContentColors.secondaryText(),
                        )
                    }
                }
            }

            // 4. 操作按钮：独立测试 GPU 磨砂脉冲 + 复制完整报告
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppOutlinedButton(
                    onClick = {
                        motionState?.triggerDiagnosticTestPulse?.invoke()
                        AppStatusPillBus.showOrToast(context, testPulseToastText)
                    },
                    enabled = motionState != null && shadersReady,
                    modifier = Modifier.weight(1f),
                ) {
                    AppText(
                        text = stringResource(R.string.animation_foldable_unfold_diag_test_pulse),
                        maxLines = 1,
                    )
                }
                AppPrimaryButton(
                    text = stringResource(R.string.animation_foldable_unfold_diag_copy_full),
                    onClick = {
                        val display = adaptiveInfo.displayContext
                        val boundsText = adaptiveInfo.foldingFeature.hingeBounds?.let { rect ->
                            "[${rect.left},${rect.top}-${rect.right},${rect.bottom}]"
                        }
                        val eventSummary = if (motionState != null && hostTelemetry != null) {
                            hostTelemetry.formatEventSummary()
                        } else {
                            "probeRaw=$totalRawEvents,probeMoved=$movedEvents,rejected=$rejectedEvents${lastRejectedRaw?.let { "(last=${"%.1f".format(it)})" }.orEmpty()}"
                        }
                        val report = formatFoldableHingeDiagnosticsReport(
                            manufacturer = Build.MANUFACTURER,
                            model = Build.MODEL,
                            androidRelease = Build.VERSION.RELEASE,
                            sdkInt = Build.VERSION.SDK_INT,
                            displayRole = display.foldableDisplayRole,
                            formFactor = formFactor,
                            posture = adaptiveInfo.posture,
                            displayRotation = display.displayRotation,
                            windowWidthDp = display.currentWindowWidthDp,
                            windowHeightDp = display.currentWindowHeightDp,
                            hingeOrientation = adaptiveInfo.foldingFeature.hingeOrientation,
                            hingeBoundsText = boundsText,
                            activeSensorName = activeSensorName,
                            isStandardSensor = isStandardSensor,
                            isCoarseSensor = isCoarseSensor,
                            latestAngleDegrees = latestAngleDegrees,
                            shadersReady = shadersReady,
                            isHardwareAccelerated = hostView.isHardwareAccelerated,
                            candidateSummaries = candidateSummaries,
                            gateSummary = gates.formatSummary(),
                            sensorRegistered = sensorRegistered,
                            maxObservedTiltDegrees = maxObservedTilt,
                            appliedRenderFrames = appliedRenderFrames,
                            maxAppliedTiltDegrees = maxAppliedTilt,
                            lastAppliedGeometry = lastAppliedGeo,
                            shaderError = shaderError,
                            hasFeatureHingeAngle = hasFeatureHingeAngle,
                            findings = findings,
                            suspiciousSensorSummaries = suspiciousSensors,
                            gyroSummary = "reg=$gyroRegistered,ev=$gyroEvents",
                            eventSummary = eventSummary,
                            lifecycleSummary = hostTelemetry?.formatLifecycleSummary(),
                            renderBlockSummary = hostTelemetry?.formatRenderBlockSummary(),
                        )
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        if (clipboard != null) {
                            clipboard.setPrimaryClip(ClipData.newPlainText("FoldableHingeDiagnostics", report))
                            AppStatusPillBus.showOrToast(context, copiedToastText)
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun DiagnosticMetricRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        AppText(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = AppContentColors.secondaryText(),
            modifier = Modifier.padding(end = 12.dp),
        )
        AppText(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = AppContentColors.primaryText(),
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

@Composable
private fun FoldableDiagnosticFindingCard(
    finding: FoldableDiagnosticFinding,
) {
    val accentColor = when (finding.severity) {
        FoldableDiagnosticSeverity.ERROR -> MaterialTheme.colorScheme.error
        FoldableDiagnosticSeverity.WARNING -> MaterialTheme.colorScheme.tertiary
        FoldableDiagnosticSeverity.OK -> MaterialTheme.colorScheme.primary
    }
    val badgeText = when (finding.severity) {
        FoldableDiagnosticSeverity.ERROR -> stringResource(R.string.animation_foldable_unfold_diag_sev_error)
        FoldableDiagnosticSeverity.WARNING -> stringResource(R.string.animation_foldable_unfold_diag_sev_warning)
        FoldableDiagnosticSeverity.OK -> stringResource(R.string.animation_foldable_unfold_diag_sev_ok)
    }
    val (title, advice) = resolveDiagnosticFindingCopy(finding.code)
    val borderedShape = AppShapes.borderedContainer(ContainerLevel.Card)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(borderedShape)
            .background(accentColor.copy(alpha = 0.08f))
            .border(
                width = AppSurfaceTokens.OutlineWidth,
                color = accentColor.copy(alpha = 0.28f),
                shape = borderedShape,
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.16f))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
                AppText(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = accentColor,
                )
            }
            AppText(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = AppContentColors.primaryText(),
            )
        }
        AppText(
            text = advice,
            style = MaterialTheme.typography.bodySmall,
            color = AppContentColors.secondaryText(),
        )
        if (finding.detail.isNotBlank()) {
            AppText(
                text = finding.detail,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = AppContentColors.secondaryText(),
            )
        }
    }
}

@Composable
private fun resolveDiagnosticFindingCopy(
    code: FoldableDiagnosticIssueCode,
): Pair<String, String> = when (code) {
    FoldableDiagnosticIssueCode.ANDROID_VERSION_UNSUPPORTED ->
        stringResource(R.string.animation_foldable_unfold_diag_issue_api_title) to
            stringResource(R.string.animation_foldable_unfold_diag_issue_api_desc)
    FoldableDiagnosticIssueCode.NOT_DETECTED_AS_FOLDABLE ->
        stringResource(R.string.animation_foldable_unfold_diag_issue_not_foldable_title) to
            stringResource(R.string.animation_foldable_unfold_diag_issue_not_foldable_desc)
    FoldableDiagnosticIssueCode.USER_SWITCH_DISABLED ->
        stringResource(R.string.animation_foldable_unfold_diag_issue_user_off_title) to
            stringResource(R.string.animation_foldable_unfold_diag_issue_user_off_desc)
    FoldableDiagnosticIssueCode.SYSTEM_REDUCE_MOTION ->
        stringResource(R.string.animation_foldable_unfold_diag_issue_reduce_motion_title) to
            stringResource(R.string.animation_foldable_unfold_diag_issue_reduce_motion_desc)
    FoldableDiagnosticIssueCode.MULTI_WINDOW_BLOCKED ->
        stringResource(R.string.animation_foldable_unfold_diag_issue_multiwin_title) to
            stringResource(R.string.animation_foldable_unfold_diag_issue_multiwin_desc)
    FoldableDiagnosticIssueCode.PIP_MODE_BLOCKED ->
        stringResource(R.string.animation_foldable_unfold_diag_issue_pip_title) to
            stringResource(R.string.animation_foldable_unfold_diag_issue_pip_desc)
    FoldableDiagnosticIssueCode.NO_HARDWARE_ACCELERATION ->
        stringResource(R.string.animation_foldable_unfold_diag_issue_hwaccel_title) to
            stringResource(R.string.animation_foldable_unfold_diag_issue_hwaccel_desc)
    FoldableDiagnosticIssueCode.SHADER_COMPILE_FAILED ->
        stringResource(R.string.animation_foldable_unfold_diag_issue_shader_title) to
            stringResource(R.string.animation_foldable_unfold_diag_issue_shader_desc)
    FoldableDiagnosticIssueCode.NO_HINGE_SENSOR_FOUND ->
        stringResource(R.string.animation_foldable_unfold_diag_issue_no_sensor_title) to
            stringResource(R.string.animation_foldable_unfold_diag_issue_no_sensor_desc)
    FoldableDiagnosticIssueCode.SENSOR_REGISTRATION_FAILED ->
        stringResource(R.string.animation_foldable_unfold_diag_issue_reg_fail_title) to
            stringResource(R.string.animation_foldable_unfold_diag_issue_reg_fail_desc)
    FoldableDiagnosticIssueCode.SENSOR_SILENT_PERMISSION_OR_HAL ->
        stringResource(R.string.animation_foldable_unfold_diag_issue_silent_title) to
            stringResource(R.string.animation_foldable_unfold_diag_issue_silent_desc)
    FoldableDiagnosticIssueCode.SENSOR_SAMPLES_REJECTED ->
        stringResource(R.string.animation_foldable_unfold_diag_issue_rejected_title) to
            stringResource(R.string.animation_foldable_unfold_diag_issue_rejected_desc)
    FoldableDiagnosticIssueCode.SENSOR_EVENTS_NOT_MOVING ->
        stringResource(R.string.animation_foldable_unfold_diag_issue_not_moving_title) to
            stringResource(R.string.animation_foldable_unfold_diag_issue_not_moving_desc)
    FoldableDiagnosticIssueCode.LIFECYCLE_STOPPED_DURING_SWITCH ->
        stringResource(R.string.animation_foldable_unfold_diag_issue_onstop_title) to
            stringResource(R.string.animation_foldable_unfold_diag_issue_onstop_desc)
    FoldableDiagnosticIssueCode.RENDER_BLOCKED_BY_LOW_BLUR_BUDGET ->
        stringResource(R.string.animation_foldable_unfold_diag_issue_lowblur_title) to
            stringResource(R.string.animation_foldable_unfold_diag_issue_lowblur_desc)
    FoldableDiagnosticIssueCode.RENDER_BLOCKED_BY_SURFACE_VIEW ->
        stringResource(R.string.animation_foldable_unfold_diag_issue_surfaceview_title) to
            stringResource(R.string.animation_foldable_unfold_diag_issue_surfaceview_desc)
    FoldableDiagnosticIssueCode.COARSE_SENSOR_FALLBACK_ACTIVE ->
        stringResource(R.string.animation_foldable_unfold_diag_issue_coarse_title) to
            stringResource(R.string.animation_foldable_unfold_diag_issue_coarse_desc)
    FoldableDiagnosticIssueCode.HEALTHY_ACTIVE ->
        stringResource(R.string.animation_foldable_unfold_diag_issue_healthy_title) to
            stringResource(R.string.animation_foldable_unfold_diag_issue_healthy_desc)
}
