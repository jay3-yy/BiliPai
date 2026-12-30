package com.android.purebilibili.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.ai.AiTokenUsage
import com.android.purebilibili.core.ai.formatAiTokenCount
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import java.util.Locale

/**
 * 统一的 AI 思考过程折叠条，在设置页助手与视频伴侣弹窗间共用。
 */
@Composable
internal fun AiChatReasoningBlock(
    reasoning: String,
    isStreamingReasoning: Boolean,
    modifier: Modifier = Modifier,
    stateKey: Any? = null,
) {
    var expanded by remember(stateKey, isStreamingReasoning) { mutableStateOf(isStreamingReasoning) }
    Surface(
        onClick = { expanded = !expanded },
        shape = RoundedCornerShape(12.dp),
        color = AppSurfaceTokens.surfaceContainer(),
        border = BorderStroke(0.75.dp, AppSurfaceTokens.outline().copy(alpha = 0.18f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AppIcon(
                    imageVector = settingsAssistantIcon(),
                    contentDescription = null,
                    tint = AppContentColors.secondaryText(),
                    modifier = Modifier.size(15.dp),
                )
                AppText(
                    text = if (isStreamingReasoning) "深度思考中…" else "思考过程（${reasoning.length} 字）",
                    style = MaterialTheme.typography.labelMedium,
                    color = AppContentColors.secondaryText(),
                    modifier = Modifier.weight(1f),
                )
                AppIcon(
                    imageVector = if (expanded) {
                        rememberSettingsVector(R.drawable.ph_caret_up_24, R.drawable.ms_keyboard_arrow_up_24)
                    } else {
                        rememberSettingsVector(R.drawable.ph_caret_down_24, R.drawable.ms_keyboard_arrow_down_24)
                    },
                    contentDescription = if (expanded) "收起" else "展开",
                    tint = AppContentColors.secondaryText(),
                    modifier = Modifier.size(15.dp),
                )
            }
            if (expanded) {
                SelectionContainer {
                    AppText(
                        text = reasoning,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
            }
        }
    }
}

/**
 * 统一的 AI 消息底部轻量操作按钮（复制、追问、追加草稿等）。
 */
@Composable
internal fun AiChatMiniActionButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val resolvedTint = if (enabled) tint else AppContentColors.disabled()
    AppTextButton(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
        modifier = modifier.heightIn(min = 34.dp),
    ) {
        AppIcon(
            imageVector = icon,
            contentDescription = null,
            tint = resolvedTint,
            modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(5.dp))
        AppText(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = resolvedTint,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/**
 * 统一的 AI 输入栏紧凑工具胶囊。
 */
@Composable
internal fun AiChatComposerPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    trailingContent: (@Composable RowScope.() -> Unit)? = null,
) {
    val accent = AppContentColors.accent()
    val containerColor = when {
        !enabled -> AppSurfaceTokens.surfaceContainer().copy(alpha = 0.55f)
        selected -> accent.copy(alpha = 0.14f)
        else -> AppSurfaceTokens.surfaceContainer()
    }
    val contentColor = when {
        !enabled -> AppContentColors.disabled()
        selected -> accent
        else -> AppContentColors.secondaryText()
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        modifier = modifier.heightIn(min = 32.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (icon != null) {
                AppIcon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(14.dp),
                )
            }
            AppText(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            trailingContent?.invoke(this)
        }
    }
}

/**
 * 统一的 AI 一体化输入容器（顶部附件/状态槽 + 单行不折行占位输入框 + 底部工具栏 + 发送/停止键）。
 */
@Composable
internal fun AiChatComposerShell(
    draft: String,
    onEditDraft: (String) -> Unit,
    placeholder: String,
    enabled: Boolean,
    canSend: Boolean,
    generating: Boolean,
    onSend: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
    maxLines: Int = 5,
    imeAction: ImeAction = ImeAction.Send,
    sendContentDescription: String = "发送",
    stopLabel: String = "停止",
    headerContent: (@Composable ColumnScope.() -> Unit)? = null,
    toolbarContent: @Composable RowScope.() -> Unit = {},
    trailingAction: (@Composable () -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val accent = AppContentColors.accent()
    val borderColor = if (focused) {
        accent.copy(alpha = 0.65f)
    } else {
        AppSurfaceTokens.outline().copy(alpha = 0.24f)
    }
    val textStyle = MaterialTheme.typography.bodyLarge.copy(
        color = if (enabled) AppContentColors.primaryText() else AppContentColors.disabled(),
    )

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = AppSurfaceTokens.surfaceContainerHigh(),
        border = BorderStroke(if (focused) 1.25.dp else 0.75.dp, borderColor),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            headerContent?.invoke(this)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 15.dp, end = 15.dp, top = 11.dp, bottom = 2.dp),
            ) {
                if (draft.isEmpty()) {
                    AppText(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyLarge,
                        color = AppContentColors.secondaryText().copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = draft,
                    onValueChange = onEditDraft,
                    enabled = enabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 24.dp)
                        .onFocusChanged { focused = it.isFocused },
                    textStyle = textStyle,
                    cursorBrush = SolidColor(accent),
                    maxLines = maxLines,
                    keyboardOptions = KeyboardOptions(imeAction = imeAction),
                    keyboardActions = KeyboardActions(onSend = { if (canSend) onSend() }),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 8.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    toolbarContent()
                    if (draft.isNotEmpty() && !generating) {
                        AppIconButton(
                            onClick = { onEditDraft("") },
                            modifier = Modifier.size(36.dp),
                        ) {
                            AppIcon(
                                imageVector = rememberSettingsVector(R.drawable.ph_x_24, R.drawable.ms_close_24),
                                contentDescription = "清空输入",
                                tint = AppContentColors.secondaryText(),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
                when {
                    generating -> Surface(
                        onClick = onStop,
                        shape = RoundedCornerShape(20.dp),
                        color = AppContentColors.error().copy(alpha = 0.14f),
                        modifier = Modifier.heightIn(min = 38.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            AppIcon(
                                imageVector = rememberSettingsVector(R.drawable.ph_stop_circle_24, R.drawable.ms_stop_circle_24),
                                contentDescription = null,
                                tint = AppContentColors.error(),
                                modifier = Modifier.size(18.dp),
                            )
                            AppText(
                                text = stopLabel,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                color = AppContentColors.error(),
                            )
                        }
                    }
                    trailingAction != null -> trailingAction()
                    else -> Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable(
                                enabled = canSend,
                                role = Role.Button,
                                onClick = onSend,
                            )
                            .semantics { contentDescription = sendContentDescription },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(
                                    if (canSend) accent else AppSurfaceTokens.surfaceContainer(),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            AppIcon(
                                imageVector = rememberSettingsVector(R.drawable.ph_arrow_up_24, R.drawable.ms_keyboard_arrow_up_24),
                                contentDescription = null,
                                tint = if (canSend) AppContentColors.onAccent() else AppContentColors.disabled(),
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

internal fun formatAiUsageTokenCount(tokens: Int): String = when {
    tokens >= 1_000_000 -> String.format(java.util.Locale.US, "%.1fM", tokens / 1_000_000.0)
    tokens >= 10_000 -> String.format(java.util.Locale.US, "%.1fk", tokens / 1_000.0)
    tokens >= 1_000 -> String.format(java.util.Locale.US, "%.2fk", tokens / 1_000.0).replace(Regex("\\.?0+k$"), "k")
    else -> tokens.toString()
}

/**
 * 统一的 AI 单轮用量与提示词缓存命中率详情条，在设置页助手与视频伴侣弹窗共用。
 */
@OptIn(ExperimentalLayoutApi::class)
internal fun formatAiContextWindowUsageLabel(
    promptTokens: Int,
    contextWindowTokens: Int?,
): String? {
    if (promptTokens <= 0 || contextWindowTokens == null || contextWindowTokens <= 0) return null
    val windowLabel = formatAiTokenCount(contextWindowTokens) ?: return null
    val pct = (promptTokens.toDouble() * 100.0) / contextWindowTokens.toDouble()
    val pctText = when {
        pct < 1.0 -> "<1%"
        pct < 10.0 -> String.format(Locale.ROOT, "%.1f%%", pct)
        else -> "${pct.toInt().coerceAtMost(100)}%"
    }
    return "上下文 ${formatAiUsageTokenCount(promptTokens)}/$windowLabel ($pctText)"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AiChatUsageMetaRow(
    usage: AiTokenUsage,
    contextWindowTokens: Int? = null,
    modifier: Modifier = Modifier,
) {
    if (!usage.hasAnyData) return
    val accent = AppContentColors.accent()
    val cacheHitRate = usage.cacheHitRatePercent
    val contextLabel = remember(usage.promptTokens, contextWindowTokens) {
        formatAiContextWindowUsageLabel(usage.promptTokens, contextWindowTokens)
    }

    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (usage.promptTokens > 0) {
            UsageMetaPill(text = "输入 ${formatAiUsageTokenCount(usage.promptTokens)}")
        }
        if (usage.completionTokens > 0) {
            val outText = if (usage.reasoningTokens > 0) {
                "输出 ${formatAiUsageTokenCount(usage.completionTokens)} · 思考 ${formatAiUsageTokenCount(usage.reasoningTokens)}"
            } else {
                "输出 ${formatAiUsageTokenCount(usage.completionTokens)}"
            }
            UsageMetaPill(text = outText)
        }
        if (usage.promptTokens <= 0 && usage.completionTokens <= 0 && usage.effectiveTotalTokens > 0) {
            UsageMetaPill(text = "总计 ${formatAiUsageTokenCount(usage.effectiveTotalTokens)}")
        }
        if (contextLabel != null) {
            UsageMetaPill(text = contextLabel)
        }
        if (cacheHitRate != null) {
            val hit = cacheHitRate > 0
            val cacheLabel = when {
                hit -> "缓存命中 $cacheHitRate% (${formatAiUsageTokenCount(usage.cachedPromptTokens)})"
                usage.cacheCreationTokens > 0 -> "缓存写入 ${formatAiUsageTokenCount(usage.cacheCreationTokens)}"
                else -> "缓存 0%"
            }
            UsageMetaPill(
                text = cacheLabel,
                highlighted = hit,
                accent = accent,
            )
        }
    }
}

@Composable
private fun UsageMetaPill(
    text: String,
    highlighted: Boolean = false,
    accent: Color = AppContentColors.accent(),
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (highlighted) accent.copy(alpha = 0.13f) else AppSurfaceTokens.surfaceContainer(),
    ) {
        AppText(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (highlighted) FontWeight.Medium else FontWeight.Normal,
            ),
            color = if (highlighted) accent else AppContentColors.secondaryText(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}
