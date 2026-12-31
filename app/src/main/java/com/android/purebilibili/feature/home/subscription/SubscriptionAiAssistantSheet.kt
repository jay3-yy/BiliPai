package com.android.purebilibili.feature.home.subscription

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.ai.AiReasoningEffort
import com.android.purebilibili.core.ai.formatAiModelNativeInlineSummary
import com.android.purebilibili.core.ai.inferAiProviderSlotVendor
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.components.AppContentCard
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppLazyColumn
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.feature.settings.AiChatComposerPill
import com.android.purebilibili.feature.settings.AiChatComposerShell
import com.android.purebilibili.feature.settings.AiChatMiniActionButton
import com.android.purebilibili.feature.settings.AiChatReasoningBlock
import com.android.purebilibili.feature.settings.AiChatUsageMetaRow
import com.android.purebilibili.feature.settings.AiProviderLogoBadge
import com.android.purebilibili.feature.settings.AssistantMarkdownContent
import com.android.purebilibili.feature.settings.rememberAiModelNativeSpec
import com.android.purebilibili.feature.settings.rememberSettingsVector
import com.android.purebilibili.feature.settings.settingsAssistantIcon

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun SubscriptionAiAssistantSheet(
    state: SubscriptionAiUiState,
    onDismiss: () -> Unit,
    onEditDraft: (String) -> Unit,
    onSend: (String?) -> Unit,
    onStop: () -> Unit,
    onNewChat: () -> Unit,
    onToggleAttachContext: () -> Unit,
    onTogglePinnedSkill: (String) -> Unit,
    onCycleReasoningEffort: () -> Unit,
    onSaveTurnToNote: (Long) -> Unit,
) {
    if (!state.visible) return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()
    val reversedTurns = remember(state.turns) { state.turns.asReversed() }
    val keyboard = LocalSoftwareKeyboardController.current
    val configured = state.config?.isReady == true
    val canSend = configured && !state.generating && state.draft.isNotBlank()
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.85f).dp
    val isArticleMode = state.context is SubscriptionAiContext.Article

    LaunchedEffect(state.turns.size) {
        if (state.turns.isNotEmpty()) {
            listState.scrollToItem(0)
        }
    }

    val activeSpec = if (configured) {
        rememberAiModelNativeSpec(
            modelId = state.config.model,
            provider = state.config.provider,
            endpoint = state.config.endpoint,
        )
    } else null

    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxHeight)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 14.dp)
                .padding(bottom = 10.dp),
        ) {
            SubscriptionAiHeader(
                config = state.config,
                nativeSpec = activeSpec,
                hasTurns = state.turns.isNotEmpty(),
                generating = state.generating,
                onNewChat = onNewChat,
            )

            HorizontalDivider(
                modifier = Modifier.padding(top = 6.dp),
                color = AppSurfaceTokens.divider().copy(alpha = 0.25f),
            )

            AppLazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                reverseLayout = state.turns.isNotEmpty(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(top = 10.dp, bottom = 12.dp),
            ) {
                if (state.turns.isEmpty()) {
                    item(key = "rss_ai_empty", contentType = "rss_ai_empty") {
                        SubscriptionAiEmptyState(
                            configured = configured,
                            context = state.context,
                            onPickPrompt = { prompt ->
                                if (configured) {
                                    keyboard?.hide()
                                    onSend(prompt)
                                } else {
                                    onEditDraft(prompt)
                                }
                            },
                        )
                    }
                } else {
                    items(reversedTurns, key = { it.id }, contentType = { "rss_ai_turn" }) { turn ->
                        SubscriptionAiTurnCard(
                            turn = turn,
                            canSaveToNote = isArticleMode,
                            contextWindowTokens = activeSpec?.contextWindowTokens,
                            onSaveToNote = { onSaveTurnToNote(turn.id) },
                        )
                    }
                }
            }

            HorizontalDivider(
                color = AppSurfaceTokens.divider().copy(alpha = 0.28f),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.inlineMessage?.let { msg ->
                    AppText(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.inlineIsError) AppContentColors.error() else AppContentColors.accent(),
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }

                state.context?.let { ctx ->
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AiChatComposerPill(
                            label = if (ctx is SubscriptionAiContext.Article) {
                                "附带正文 · ${ctx.badgeTitle}"
                            } else {
                                "附带列表 · ${ctx.badgeTitle}"
                            },
                            selected = state.attachContext,
                            enabled = !state.generating,
                            onClick = onToggleAttachContext,
                        )
                    }
                }

                val reasoningEffort = state.config?.reasoningEffort ?: AiReasoningEffort.AUTO
                val customSkills = remember(state.skills) {
                    state.skills.filter { it.enabled && !it.isBuiltin }
                }

                AiChatComposerShell(
                    draft = state.draft,
                    onEditDraft = onEditDraft,
                    placeholder = when {
                        !configured -> "请先在「设置 → 插件中心 → BiliPai AI」配置 API Key"
                        isArticleMode -> "针对这篇文章提问、总结或提炼笔记…"
                        else -> "总结这些订阅更新，或自由提问…"
                    },
                    enabled = configured && !state.generating,
                    canSend = canSend,
                    generating = state.generating,
                    onSend = {
                        keyboard?.hide()
                        onSend(null)
                    },
                    onStop = onStop,
                    maxLines = 4,
                    imeAction = if (configured) ImeAction.Send else ImeAction.Done,
                    toolbarContent = {
                        if (configured) {
                            AiChatComposerPill(
                                label = "思考·${reasoningEffort.shortLabel}",
                                selected = reasoningEffort != AiReasoningEffort.AUTO,
                                enabled = !state.generating,
                                icon = rememberSettingsVector(R.drawable.ph_sliders_24, R.drawable.ms_tune_24),
                                onClick = onCycleReasoningEffort,
                            )
                            customSkills.forEach { skill ->
                                AiChatComposerPill(
                                    label = skill.name,
                                    selected = state.pinnedSkillId == skill.id,
                                    enabled = !state.generating,
                                    icon = settingsAssistantIcon(),
                                    onClick = { onTogglePinnedSkill(skill.id) },
                                )
                            }
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun SubscriptionAiHeader(
    config: com.android.purebilibili.core.ai.AiSharedModelConfig?,
    nativeSpec: com.android.purebilibili.core.ai.AiModelNativeSpec?,
    hasTurns: Boolean,
    generating: Boolean,
    onNewChat: () -> Unit,
) {
    val specSummary = remember(nativeSpec) {
        nativeSpec?.let { formatAiModelNativeInlineSummary(it, includeOutput = false, maxFeatureCount = 2) }.orEmpty()
    }
    val vendor = remember(config?.provider, config?.endpoint, config?.model) {
        if (config?.isReady == true) inferAiProviderSlotVendor(config.provider, config.endpoint, config.model) else null
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (vendor != null) {
                AiProviderLogoBadge(vendor = vendor, size = 28.dp)
            } else {
                AppIcon(
                    imageVector = settingsAssistantIcon(),
                    contentDescription = null,
                    tint = AppContentColors.accent(),
                    modifier = Modifier.size(24.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                AppText(
                    text = if (config?.isReady == true) {
                        config.profileName.ifBlank { "BiliPai AI · 订阅助手" }
                    } else {
                        "BiliPai AI · 订阅助手"
                    },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val sub = if (config?.isReady == true) {
                    if (specSummary.isNotEmpty()) "${config.model} · $specSummary" else config.model
                } else {
                    "尚未配置 API Key"
                }
                AppText(
                    text = sub,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (hasTurns) {
            AppIconButton(
                enabled = !generating,
                onClick = onNewChat,
                modifier = Modifier.size(38.dp),
            ) {
                AppIcon(
                    imageVector = rememberSettingsVector(R.drawable.ph_note_pencil_24, R.drawable.ms_edit_note_24),
                    contentDescription = "新对话",
                    tint = if (!generating) AppContentColors.secondaryText() else AppContentColors.disabled(),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubscriptionAiEmptyState(
    configured: Boolean,
    context: SubscriptionAiContext?,
    onPickPrompt: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AppText(
            text = when {
                !configured -> "请先前往「设置 → 插件中心 → BiliPai AI」配置你自己的 API Key，即可在订阅流和文章页随时召唤 AI 助手。"
                context is SubscriptionAiContext.Article -> "已读取当前文章内容，可直接总结要点、拆解结构、解释专业概念，或把结果一键存为文章笔记。"
                else -> "已读取当前筛选下的订阅列表，可帮你快速筛选高价值更新、按主题汇总简报。"
            },
            style = MaterialTheme.typography.bodySmall,
            color = AppContentColors.secondaryText(),
        )
        if (configured) {
            val prompts = when (context) {
                is SubscriptionAiContext.Article -> listOf(
                    "3 句话总结这篇文章的核心观点",
                    "提炼文章结构大纲与关键论据",
                    "解释文中提到的专业术语和背景",
                    "帮我整理成可直接保存的阅读笔记",
                )
                is SubscriptionAiContext.FeedList -> listOf(
                    "挑出当前列表里最值得看的 5 篇并说明理由",
                    "按主题把这些订阅更新整理成今日简报",
                    "哪些文章偏向深度长文，哪些是快讯？",
                    "用一句话概括每篇文章讲了什么",
                )
                null -> listOf(
                    "帮我规划一套高效的 RSS 信息筛选方法",
                )
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                prompts.forEach { prompt ->
                    AppOutlinedButton(
                        onClick = { onPickPrompt(prompt) },
                        modifier = Modifier.heightIn(min = 40.dp),
                    ) {
                        AppText(prompt, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun SubscriptionAiTurnCard(
    turn: SubscriptionAiTurn,
    canSaveToNote: Boolean,
    contextWindowTokens: Int?,
    onSaveToNote: () -> Unit,
) {
    val context = LocalContext.current
    val accent = AppContentColors.accent()
    val codeBg = AppSurfaceTokens.surfaceContainerHigh()

    AppContentCard(
        containerColor = AppSurfaceTokens.surfaceContainer(),
        contentPadding = PaddingValues(12.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppText(
                text = turn.question,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = AppContentColors.primaryText(),
            )

            if (turn.reasoning.isNotBlank() || turn.thinking) {
                AiChatReasoningBlock(
                    reasoning = turn.reasoning.ifBlank { "正在思考…" },
                    isStreamingReasoning = turn.status == SubscriptionAiTurnStatus.GENERATING && turn.thinking,
                    stateKey = turn.id,
                )
            }

            if (turn.answer.isNotBlank()) {
                AssistantMarkdownContent(
                    markdown = turn.answer,
                    accentColor = accent,
                    codeBgColor = codeBg,
                    isStreaming = turn.status == SubscriptionAiTurnStatus.GENERATING,
                    turnStateKey = "rss_turn_${turn.id}",
                )
            } else if (turn.status == SubscriptionAiTurnStatus.GENERATING && !turn.thinking) {
                AppText(
                    text = "正在生成回复…",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
            }

            if (turn.status == SubscriptionAiTurnStatus.FAILED && !turn.errorMessage.isNullOrBlank()) {
                AppText(
                    text = turn.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.error(),
                )
            }

            turn.usage?.let { usage ->
                AiChatUsageMetaRow(
                    usage = usage,
                    contextWindowTokens = contextWindowTokens,
                )
            }

            if (turn.status != SubscriptionAiTurnStatus.GENERATING && turn.answer.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AiChatMiniActionButton(
                        icon = rememberSettingsVector(R.drawable.ph_copy_24, R.drawable.ms_content_copy_24),
                        label = "复制",
                        tint = AppContentColors.secondaryText(),
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            clipboard?.setPrimaryClip(ClipData.newPlainText("RSS AI 回复", turn.answer))
                            AppStatusPillBus.showOrToast(context, "已复制回复内容")
                        },
                    )
                    if (canSaveToNote) {
                        AiChatMiniActionButton(
                            icon = rememberSettingsVector(R.drawable.ph_note_pencil_24, R.drawable.ms_edit_note_24),
                            label = if (turn.savedToNote) "已存入笔记" else "存入文章笔记",
                            tint = if (turn.savedToNote) AppContentColors.secondaryText() else accent,
                            enabled = !turn.savedToNote,
                            onClick = onSaveToNote,
                        )
                    }
                }
            }
        }
    }
}
