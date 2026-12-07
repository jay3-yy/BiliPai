package com.android.purebilibili.feature.settings.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.components.AppSlider
import com.android.purebilibili.core.ui.components.LocalContentImageDarkTheme
import com.android.purebilibili.core.ui.foldable.FOLDABLE_UNFOLD_FLAT_SETTLE_DEGREES
import com.android.purebilibili.core.ui.foldable.FOLDABLE_UNFOLD_FLIP_DEFAULT_SWAP_DEGREES
import com.android.purebilibili.core.ui.foldable.FOLDABLE_UNFOLD_HOVER_ZONE_MAX_DEGREES
import com.android.purebilibili.core.ui.foldable.FOLDABLE_UNFOLD_HOVER_ZONE_MIN_DEGREES
import com.android.purebilibili.core.ui.foldable.FoldableFormFactor
import com.android.purebilibili.core.ui.foldable.FoldableUnfoldFoldMode
import com.android.purebilibili.core.ui.foldable.FoldableUnfoldFrostIntensity
import com.android.purebilibili.core.ui.foldable.LocalFoldableHingeMotion
import com.android.purebilibili.core.ui.foldable.foldableUnfoldPreviewEffect
import com.android.purebilibili.core.ui.foldable.formatFoldableHingeDiagnosticsReport
import com.android.purebilibili.core.ui.foldable.rememberDetectedFoldableFormFactor
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.android.purebilibili.core.ui.AppStatusPillBus

/**
 * 折叠屏铰链磨砂动效实时预览卡：
 * 直接复用运行期 AGSL 着色器，支持横折大屏（Book）与竖折小折（Flip）两种形态预览、
 * 拖动铰链角度或一键试播展开，切换磨砂强度与翻折模式时即刻可见。
 */
@Composable
internal fun FoldableUnfoldLivePreviewCard(
    intensity: FoldableUnfoldFrostIntensity,
    foldMode: FoldableUnfoldFoldMode,
    modifier: Modifier = Modifier,
    onOpenDiagnostics: (() -> Unit)? = null,
) {
    val isDarkTheme = LocalContentImageDarkTheme.current
    val liquidGlassEnabled = LocalAppThemeConfig.current.liquidGlassEnabled
    val detectedFormFactor = rememberDetectedFoldableFormFactor(LocalAppWindowAdaptiveInfo.current)
    var previewFormFactor by remember { mutableStateOf(detectedFormFactor) }
    var userSelectedFormFactor by remember { mutableStateOf(false) }
    LaunchedEffect(detectedFormFactor) {
        if (!userSelectedFormFactor && detectedFormFactor != FoldableFormFactor.UNKNOWN) {
            previewFormFactor = detectedFormFactor
        }
    }

    val scope = rememberCoroutineScope()
    val previewAngle = remember { Animatable(98f) }
    var isPlayingDemo by remember { mutableStateOf(false) }

    val isFlip = previewFormFactor == FoldableFormFactor.FLIP
    val roundedAngle = previewAngle.value.roundToInt()
    val isFlat = previewAngle.value >= FOLDABLE_UNFOLD_FLAT_SETTLE_DEGREES
    val isHover = isFlip &&
        previewAngle.value in FOLDABLE_UNFOLD_HOVER_ZONE_MIN_DEGREES..FOLDABLE_UNFOLD_HOVER_ZONE_MAX_DEGREES

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.animation_foldable_unfold_preview_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = when {
                        isFlat -> stringResource(R.string.animation_foldable_unfold_preview_angle_flat, roundedAngle)
                        isHover -> stringResource(R.string.animation_foldable_unfold_preview_angle_hover, roundedAngle)
                        else -> stringResource(R.string.animation_foldable_unfold_preview_angle_folding, roundedAngle)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .clickable {
                            userSelectedFormFactor = true
                            previewFormFactor = if (isFlip) {
                                FoldableFormFactor.BOOK
                            } else {
                                FoldableFormFactor.FLIP
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = if (isFlip) {
                            stringResource(R.string.animation_foldable_unfold_preview_form_flip)
                        } else {
                            stringResource(R.string.animation_foldable_unfold_preview_form_book)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .clickable(enabled = !isPlayingDemo) {
                            scope.launch {
                                isPlayingDemo = true
                                try {
                                    val startAngle = if (isFlip) {
                                        FOLDABLE_UNFOLD_FLIP_DEFAULT_SWAP_DEGREES
                                    } else {
                                        34f
                                    }
                                    previewAngle.snapTo(startAngle)
                                    previewAngle.animateTo(
                                        targetValue = 180f,
                                        animationSpec = tween(
                                            durationMillis = 1250,
                                            easing = FastOutSlowInEasing,
                                        ),
                                    )
                                } finally {
                                    isPlayingDemo = false
                                }
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = if (isPlayingDemo) {
                            stringResource(R.string.animation_foldable_unfold_preview_playing)
                        } else {
                            stringResource(R.string.animation_foldable_unfold_preview_play)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }

        // 迷你折叠屏画布：真正挂入运行期 AGSL 着色器（Book 竖中缝 / Flip 横中缝）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isFlip) 156.dp else 132.dp)
                .clip(RoundedCornerShape(18.dp))
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(18.dp),
                )
                .foldableUnfoldPreviewEffect(
                    hingeAngleProvider = { previewAngle.value },
                    intensity = intensity,
                    foldMode = foldMode,
                    isDarkTheme = isDarkTheme,
                    liquidGlassEnabled = liquidGlassEnabled,
                    formFactor = previewFormFactor,
                ),
        ) {
            if (isFlip) {
                FlipPreviewMockContent(
                    isDarkTheme = isDarkTheme,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                BookPreviewMockContent(
                    isDarkTheme = isDarkTheme,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        AppSlider(
            value = previewAngle.value,
            onValueChange = { nextAngle ->
                scope.launch {
                    previewAngle.snapTo(nextAngle)
                }
            },
            valueRange = 32f..180f,
            modifier = Modifier.fillMaxWidth(),
        )

        FoldableUnfoldDiagnosticsSummary(onOpenDiagnostics = onOpenDiagnostics)
    }
}

@Composable
private fun FoldableUnfoldDiagnosticsSummary(
    onOpenDiagnostics: (() -> Unit)? = null,
) {
    val motionState = LocalFoldableHingeMotion.current
    val diagnostics = motionState?.diagnosticsState?.value
    val adaptiveInfo = LocalAppWindowAdaptiveInfo.current
    val context = LocalContext.current
    val hostView = LocalView.current
    val copiedToastText = stringResource(R.string.animation_foldable_unfold_diag_copied)
    val sensorLabel = when {
        diagnostics?.activeSensorName == null ->
            stringResource(R.string.animation_foldable_unfold_diag_sensor_missing)
        diagnostics.isStandardSensor && !diagnostics.isCoarseSensor ->
            stringResource(R.string.animation_foldable_unfold_diag_sensor_standard_fine)
        diagnostics.isStandardSensor ->
            stringResource(R.string.animation_foldable_unfold_diag_sensor_standard_coarse)
        !diagnostics.isCoarseSensor ->
            stringResource(R.string.animation_foldable_unfold_diag_sensor_vendor_fine)
        else ->
            stringResource(R.string.animation_foldable_unfold_diag_sensor_vendor_coarse)
    }
    val angleLabel = diagnostics?.latestAngleDegrees?.let { angle ->
        stringResource(R.string.animation_foldable_unfold_diag_angle_value, angle)
    } ?: stringResource(R.string.animation_foldable_unfold_diag_angle_pending)
    val shaderLabel = if (diagnostics?.shadersReady == true) {
        stringResource(R.string.animation_foldable_unfold_diag_shader_ready)
    } else {
        stringResource(R.string.animation_foldable_unfold_diag_shader_unavailable)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(
                R.string.animation_foldable_unfold_diag_summary,
                sensorLabel,
                angleLabel,
                shaderLabel,
            ),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .clickable {
                    if (onOpenDiagnostics != null) {
                        onOpenDiagnostics()
                        return@clickable
                    }
                    if (motionState == null || diagnostics == null) return@clickable
                    val display = adaptiveInfo.displayContext
                    val boundsText = adaptiveInfo.foldingFeature.hingeBounds?.let { rect ->
                        "[${rect.left},${rect.top}-${rect.right},${rect.bottom}]"
                    }
                    val telemetry = motionState.telemetry
                    val liveCandidates = telemetry.candidateSnapshotProvider()
                        .ifEmpty { diagnostics.candidateSummaries }
                    val report = formatFoldableHingeDiagnosticsReport(
                        manufacturer = Build.MANUFACTURER,
                        model = Build.MODEL,
                        androidRelease = Build.VERSION.RELEASE,
                        sdkInt = Build.VERSION.SDK_INT,
                        displayRole = display.foldableDisplayRole,
                        formFactor = motionState.formFactorState.value,
                        posture = adaptiveInfo.posture,
                        displayRotation = display.displayRotation,
                        windowWidthDp = display.currentWindowWidthDp,
                        windowHeightDp = display.currentWindowHeightDp,
                        hingeOrientation = adaptiveInfo.foldingFeature.hingeOrientation,
                        hingeBoundsText = boundsText,
                        activeSensorName = diagnostics.activeSensorName,
                        isStandardSensor = diagnostics.isStandardSensor,
                        isCoarseSensor = diagnostics.isCoarseSensor,
                        latestAngleDegrees = diagnostics.latestAngleDegrees,
                        shadersReady = diagnostics.shadersReady,
                        isHardwareAccelerated = hostView.isHardwareAccelerated,
                        candidateSummaries = liveCandidates,
                        gateSummary = telemetry.gateSummaryProvider(),
                        sensorRegistered = telemetry.sensorRegistered,
                        maxObservedTiltDegrees = telemetry.maxObservedTiltDegrees,
                        appliedRenderFrames = telemetry.appliedRenderFrames,
                        maxAppliedTiltDegrees = telemetry.maxAppliedTiltDegrees,
                        lastAppliedGeometry = telemetry.lastAppliedGeometry,
                        shaderError = telemetry.shaderError,
                        eventSummary = telemetry.formatEventSummary(),
                        lifecycleSummary = telemetry.formatLifecycleSummary(),
                        renderBlockSummary = telemetry.formatRenderBlockSummary(),
                    )
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    if (clipboard != null) {
                        clipboard.setPrimaryClip(ClipData.newPlainText("FoldableHingeDiagnostics", report))
                        AppStatusPillBus.showOrToast(context, copiedToastText)
                    }
                }
                .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text(
                text = if (onOpenDiagnostics != null) {
                    stringResource(R.string.animation_foldable_unfold_diag_open_action)
                } else {
                    stringResource(R.string.animation_foldable_unfold_diag_copy)
                },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun BookPreviewMockContent(
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
) {
    val surfaceBg = if (isDarkTheme) Color(0xFF14161D) else Color(0xFFF4F6FB)
    val cardBg = if (isDarkTheme) Color(0xFF1F232F) else Color.White
    val barStrong = if (isDarkTheme) Color(0xFF343B4F) else Color(0xFFDDE3F0)
    val barSoft = if (isDarkTheme) Color(0xFF282D3D) else Color(0xFFEAEFF8)
    val accentPrimary = MaterialTheme.colorScheme.primary
    val accentSecondary = MaterialTheme.colorScheme.tertiary

    Row(
        modifier = modifier
            .background(surfaceBg)
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(12.dp))
                .background(cardBg)
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                accentPrimary.copy(alpha = 0.92f),
                                accentSecondary.copy(alpha = 0.85f),
                            )
                        )
                    ),
                contentAlignment = Alignment.BottomStart,
            ) {
                Box(
                    modifier = Modifier
                        .padding(6.dp)
                        .height(10.dp)
                        .width(44.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.78f))
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.86f)
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(barStrong)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.58f)
                    .height(7.dp)
                    .clip(CircleShape)
                    .background(barSoft)
            )
        }

        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(12.dp))
                .background(cardBg)
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .height(18.dp)
                        .width(18.dp)
                        .clip(CircleShape)
                        .background(accentPrimary.copy(alpha = 0.82f))
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(barStrong)
                )
            }
            repeat(3) { index ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .height(12.dp)
                            .width(12.dp)
                            .clip(CircleShape)
                            .background(
                                if (index == 1) accentSecondary.copy(alpha = 0.75f)
                                else barStrong
                            )
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(if (index == 2) 0.72f else 0.92f)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(barStrong)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.55f)
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(barSoft)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun FlipPreviewMockContent(
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
) {
    val surfaceBg = if (isDarkTheme) Color(0xFF14161D) else Color(0xFFF4F6FB)
    val cardBg = if (isDarkTheme) Color(0xFF1F232F) else Color.White
    val barStrong = if (isDarkTheme) Color(0xFF343B4F) else Color(0xFFDDE3F0)
    val barSoft = if (isDarkTheme) Color(0xFF282D3D) else Color(0xFFEAEFF8)
    val accentPrimary = MaterialTheme.colorScheme.primary
    val accentSecondary = MaterialTheme.colorScheme.tertiary

    Column(
        modifier = modifier
            .background(surfaceBg)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // 上半屏：模拟悬停播放视口
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            accentPrimary.copy(alpha = 0.92f),
                            accentSecondary.copy(alpha = 0.84f),
                        )
                    )
                )
                .padding(8.dp),
            contentAlignment = Alignment.BottomStart,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .height(10.dp)
                        .width(52.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.8f))
                )
                Box(
                    modifier = Modifier
                        .height(10.dp)
                        .width(26.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.48f))
                )
            }
        }

        // 水平折痕线
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        )

        // 下半屏：模拟播控与评论栏
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(cardBg)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .height(16.dp)
                        .width(16.dp)
                        .clip(CircleShape)
                        .background(accentPrimary.copy(alpha = 0.85f))
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(barStrong)
                )
                Box(
                    modifier = Modifier
                        .width(34.dp)
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(accentSecondary.copy(alpha = 0.72f))
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(barStrong)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.52f)
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(barSoft)
            )
        }
    }
}
