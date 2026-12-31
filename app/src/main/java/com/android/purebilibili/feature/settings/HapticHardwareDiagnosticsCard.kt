package com.android.purebilibili.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppHapticHardwareDiagnostics
import com.android.purebilibili.core.ui.AppHapticHardwareTier
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.observeHapticHardwareDiagnostics

internal data class HapticDiagnosticsSummary(
    val tierLabel: String,
    val capabilityDetail: String,
    val officialTrackMode: String,
)

internal fun formatHapticDiagnosticsSummary(
    diagnostics: AppHapticHardwareDiagnostics,
): HapticDiagnosticsSummary {
    val tierLabel = when (diagnostics.tier) {
        AppHapticHardwareTier.ENVELOPE_API36 -> "Tier 0 · API 36 逐点包络"
        AppHapticHardwareTier.COMPOSITION_PRIMITIVES -> "Tier 1 · 硬件原语编排"
        AppHapticHardwareTier.PREDEFINED_HAL -> "Tier 2 · HAL 预置波形"
        AppHapticHardwareTier.VIEW_FALLBACK -> "Tier 3 · 系统紧致回退"
        AppHapticHardwareTier.UNAVAILABLE -> "未检测到马达硬件"
        AppHapticHardwareTier.PROBING -> "正在读取马达能力"
    }
    val detailParts = buildList {
        if (diagnostics.supportedPrimitiveNames.isNotEmpty()) {
            add("原语：${diagnostics.supportedPrimitiveNames.joinToString(" · ")}")
        }
        if (diagnostics.supportedPredefinedNames.isNotEmpty()) {
            add("HAL 预置：${diagnostics.supportedPredefinedNames.joinToString(" · ")}")
        }
        val maxSize = diagnostics.envelopeMaxSize
        val minSeg = diagnostics.envelopeMinSegmentMs
        if (maxSize != null && minSeg != null) {
            add("包络上限：$maxSize 点 / 最小 ${minSeg}ms")
        }
        if (diagnostics.hasVibrator && diagnostics.tier != AppHapticHardwareTier.PROBING) {
            add(if (diagnostics.hasAmplitudeControl) "振幅控制：支持" else "振幅控制：不支持")
        }
    }
    val capabilityDetail = if (detailParts.isNotEmpty()) {
        detailParts.joinToString("\n")
    } else if (!diagnostics.hasVibrator) {
        "当前设备未报告可用振动器，触感反馈将自动静默。"
    } else {
        "使用系统标准 View 触感常量回退。"
    }
    val officialTrackMode = when {
        !diagnostics.hasVibrator -> "不可用"
        diagnostics.tier == AppHapticHardwareTier.PROBING -> "初始化中"
        diagnostics.envelopeMaxSize != null -> "官方振动轨：逐点包络 + 瞬态原语"
        diagnostics.supportedPrimitiveNames.isNotEmpty() && diagnostics.hasAmplitudeControl ->
            "官方振动轨：瞬态原语 + 振幅波形"
        diagnostics.hasAmplitudeControl -> "官方振动轨：振幅波形"
        else -> "官方振动轨：基础单脉冲"
    }
    return HapticDiagnosticsSummary(
        tierLabel = tierLabel,
        capabilityDetail = capabilityDetail,
        officialTrackMode = officialTrackMode,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HapticHardwareDiagnosticsCard(modifier: Modifier = Modifier) {
    val diagnostics by observeHapticHardwareDiagnostics().collectAsStateWithLifecycle()
    val summary = remember(diagnostics) { formatHapticDiagnosticsSummary(diagnostics) }
    AppSurface(
        modifier = modifier.fillMaxWidth(),
        shape = AppShapes.container(ContainerLevel.Card),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                AppText(
                    text = "本机马达能力",
                    style = MaterialTheme.typography.titleSmall,
                    color = AppContentColors.primaryText(),
                )
                AppText(
                    text = summary.tierLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            AppText(
                text = summary.officialTrackMode,
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.primaryText().copy(alpha = 0.85f),
            )
            AppText(
                text = summary.capabilityDetail,
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
            )
        }
    }
}
