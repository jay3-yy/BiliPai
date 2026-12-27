package com.android.purebilibili.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.R
import com.android.purebilibili.core.ai.AiEndpointCapabilityCache
import com.android.purebilibili.core.ai.AiModelFeature
import com.android.purebilibili.core.ai.AiModelMetadataCache
import com.android.purebilibili.core.ai.AiModelNativeSpec
import com.android.purebilibili.core.ai.AiModelProvider
import com.android.purebilibili.core.ai.AiModelSpecSource
import com.android.purebilibili.core.ai.estimateApproximateAiTokens
import com.android.purebilibili.core.ai.resolveAiModelNativeSpec
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import java.util.Locale

internal data class AssistantContextUsageSnapshot(
    val estimatedTokens: Int,
    val activeHistoryTurns: Int,
    val maxHistoryTurns: Int = ASSISTANT_HISTORY_LIMIT,
    val nativeContextWindowTokens: Int? = null,
) {
    val estimatedLabel: String
        get() = formatEstimatedTokens(estimatedTokens)

    val usageRatio: Float?
        get() {
            val window = nativeContextWindowTokens ?: return null
            if (window <= 0) return null
            return (estimatedTokens.toFloat() / window.toFloat()).coerceIn(0f, 1f)
        }
}

internal fun formatEstimatedTokens(tokens: Int): String = when {
    tokens <= 0 -> "0"
    tokens < 1_000 -> "$tokens"
    tokens < 10_000 -> String.format(Locale.ROOT, "%.1fK", tokens / 1_000.0)
    else -> "${tokens / 1_000}K"
}

internal fun estimateAssistantSessionContextUsage(
    turns: List<AssistantTurn>,
    draft: String = "",
    nativeContextWindowTokens: Int? = null,
): AssistantContextUsageSnapshot {
    val activeTurns = assistantHistory(turns)
    var totalTokens = 0
    for (turn in activeTurns) {
        totalTokens += estimateApproximateAiTokens(turn.question)
        totalTokens += estimateApproximateAiTokens(turn.answer)
    }
    val trimmedDraft = draft.trim()
    if (trimmedDraft.isNotEmpty()) {
        totalTokens += estimateApproximateAiTokens(trimmedDraft)
    }
    return AssistantContextUsageSnapshot(
        estimatedTokens = totalTokens,
        activeHistoryTurns = activeTurns.size,
        maxHistoryTurns = ASSISTANT_HISTORY_LIMIT,
        nativeContextWindowTokens = nativeContextWindowTokens,
    )
}

@Composable
internal fun rememberAiModelNativeSpec(
    modelId: String,
    provider: AiModelProvider,
    endpoint: String,
): AiModelNativeSpec {
    val metadataRevision by AiModelMetadataCache.revision.collectAsStateWithLifecycle()
    val capabilityRevision by AiEndpointCapabilityCache.revision.collectAsStateWithLifecycle()
    return remember(modelId, provider, endpoint, metadataRevision, capabilityRevision) {
        resolveAiModelNativeSpec(
            modelId = modelId,
            provider = provider,
            endpoint = endpoint,
        )
    }
}

internal fun formatAiModelChipLabel(
    modelId: String,
    spec: AiModelNativeSpec,
): String {
    val ctx = spec.contextWindowLabel
    return when {
        ctx != null -> "$modelId · $ctx"
        AiModelFeature.VISION in spec.features -> "$modelId · 视觉"
        else -> modelId
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AiModelNativeSpecCard(
    spec: AiModelNativeSpec,
    contextUsage: AssistantContextUsageSnapshot? = null,
    modifier: Modifier = Modifier,
) {
    val accent = AppContentColors.accent()
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = AppSurfaceTokens.surfaceContainer(),
        border = BorderStroke(0.75.dp, AppSurfaceTokens.outline().copy(alpha = 0.2f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AiProviderLogoBadge(vendor = spec.vendor, size = 24.dp)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    AppText(
                        text = spec.modelId.ifBlank { "未选择模型" },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = AppContentColors.primaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    AppText(
                        text = spec.vendor.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = when (spec.source) {
                        AiModelSpecSource.REMOTE_METADATA -> accent.copy(alpha = 0.14f)
                        AiModelSpecSource.VENDOR_OFFICIAL -> AppSurfaceTokens.surfaceContainerHigh()
                        AiModelSpecSource.INFERRED -> AppSurfaceTokens.surfaceContainerHigh()
                    },
                ) {
                    AppText(
                        text = spec.source.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = if (spec.source == AiModelSpecSource.REMOTE_METADATA) accent else AppContentColors.secondaryText(),
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AiModelSpecMetricTile(
                    label = "厂家原生上下文",
                    value = spec.contextWindowLabel?.let { "$it tokens" } ?: "接口未标明",
                    emphasized = spec.contextWindowLabel != null,
                    modifier = Modifier.weight(1f),
                )
                AiModelSpecMetricTile(
                    label = "最大输出长度",
                    value = spec.maxOutputLabel?.let { "$it tokens" } ?: "接口未标明",
                    emphasized = spec.maxOutputLabel != null,
                    modifier = Modifier.weight(1f),
                )
            }

            if (spec.orderedFeatures.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    spec.orderedFeatures.forEach { feature ->
                        val featureLabel = if (feature == AiModelFeature.REASONING) {
                            when (spec.reasoningToggleable) {
                                true -> "深度思考 · 可开关"
                                false -> "深度思考 · 常驻"
                                null -> feature.label
                            }
                        } else {
                            feature.label
                        }
                        AiModelFeatureBadgePill(feature = feature, label = featureLabel)
                    }
                }
            }

            if (spec.unsupportedByProbe.isNotEmpty() || spec.reasoningParamUnsupportedByProbe) {
                val unsupportedLabels = buildList {
                    spec.unsupportedByProbe.forEach { add(it.label) }
                    if (spec.reasoningParamUnsupportedByProbe) add("思考强度参数")
                }.joinToString("、")
                AppText(
                    text = "实测当前接口暂不支持：$unsupportedLabels（已自动兼容降级）",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
            }

            if (contextUsage != null && (contextUsage.activeHistoryTurns > 0 || contextUsage.estimatedTokens > 0)) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    val windowPart = spec.contextWindowLabel?.let { " / $it tokens" } ?: " tokens"
                    AppText(
                        text = "当前对话上下文：约 ${contextUsage.estimatedLabel}$windowPart · 已携带近 ${contextUsage.activeHistoryTurns}/${contextUsage.maxHistoryTurns} 轮",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(),
                    )
                    contextUsage.usageRatio?.let { ratio ->
                        LinearProgressIndicator(
                            progress = { ratio.coerceAtLeast(0.02f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = accent,
                            trackColor = AppSurfaceTokens.surfaceContainerHigh(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiModelSpecMetricTile(
    label: String,
    value: String,
    emphasized: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = AppSurfaceTokens.surfaceContainerHigh(),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            AppText(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = AppContentColors.secondaryText(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            AppText(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (emphasized) AppContentColors.primaryText() else AppContentColors.secondaryText(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AiModelFeatureBadgePill(
    feature: AiModelFeature,
    label: String,
) {
    val accent = AppContentColors.accent()
    val icon = when (feature) {
        AiModelFeature.VISION -> rememberSettingsVector(R.drawable.ph_image_24, R.drawable.ms_image_24)
        AiModelFeature.REASONING -> settingsAssistantIcon()
        AiModelFeature.TOOLS -> rememberSettingsVector(R.drawable.ph_sliders_24, R.drawable.ms_tune_24)
        AiModelFeature.DOCUMENT -> rememberSettingsVector(R.drawable.ph_book_open_24, R.drawable.ms_list_alt_24)
        AiModelFeature.VIDEO -> rememberSettingsVector(R.drawable.ph_play_circle_24, R.drawable.ms_video_settings_24)
        else -> null
    }
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = accent.copy(alpha = 0.11f),
        border = BorderStroke(0.5.dp, accent.copy(alpha = 0.22f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (icon != null) {
                AppIcon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(13.dp),
                )
            }
            AppText(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
