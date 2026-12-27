package com.android.purebilibili.feature.video.companion

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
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
import com.android.purebilibili.core.ai.AiImageAttachment
import com.android.purebilibili.core.ai.AiReasoningEffort
import com.android.purebilibili.core.ai.formatAiModelNativeInlineSummary
import com.android.purebilibili.core.ai.inferAiProviderSlotVendor
import com.android.purebilibili.feature.settings.rememberAiModelNativeSpec
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppContentCard
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppLazyColumn
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppPreferenceGroup
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.feature.settings.AiProviderLogoBadge
import com.android.purebilibili.feature.settings.AssistantMarkdownContent
import com.android.purebilibili.feature.settings.IntelligentUiAction
import com.android.purebilibili.feature.video.note.formatVideoNoteTimestamp
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun VideoFreeAiChatSheet(
    state: VideoFreeAiChatUiState,
    onDismiss: () -> Unit,
    onEditDraft: (String) -> Unit,
    onSend: (String?) -> Unit,
    onStop: () -> Unit,
    onNewChat: () -> Unit,
    onRefreshPosition: () -> Unit,
    onToggleVideoInfo: () -> Unit,
    onToggleSubtitles: () -> Unit,
    onCaptureFrame: () -> Unit,
    onAttachImageUri: (Uri) -> Unit,
    onRemoveAttachedImage: (Int) -> Unit,
    onTogglePinnedSkill: (String) -> Unit,
    onCycleReasoningEffort: () -> Unit = {},
    onSeekTimestampSec: (Long) -> Unit,
    onAppendToDraft: (Long) -> Unit,
) {
    if (!state.visible) return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()
    val keyboard = LocalSoftwareKeyboardController.current
    val configured = state.config?.isReady == true
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.85f).dp
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) onAttachImageUri(uri)
    }

    LaunchedEffect(state.turns.size) {
        if (state.turns.isNotEmpty()) {
            listState.scrollToItem(0)
        }
    }

    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxHeight)
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            VideoFreeChatHeader(
                config = state.config,
                hasTurns = state.turns.isNotEmpty(),
                generating = state.generating,
                onRefreshPosition = onRefreshPosition,
                onNewChat = onNewChat,
            )

            AppLazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                reverseLayout = state.turns.isNotEmpty(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
            ) {
                if (state.turns.isEmpty()) {
                    item(key = "empty_intro") {
                        VideoFreeChatEmptyState(
                            configured = configured,
                            hasSubtitles = state.subtitleCount > 0,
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
                    items(state.turns.asReversed(), key = { it.id }) { turn ->
                        VideoFreeChatTurnCard(
                            turn = turn,
                            onSeekTimestampSec = onSeekTimestampSec,
                            onAskFollowup = { prompt ->
                                if (configured && !state.generating) {
                                    keyboard?.hide()
                                    onSend(prompt)
                                }
                            },
                            onAppendToDraft = { onAppendToDraft(turn.id) },
                        )
                    }
                }
            }

            state.inlineMessage?.let { msg ->
                AppText(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.inlineIsError) AppContentColors.error() else AppContentColors.accent(),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }

            if (state.attachedImages.isNotEmpty()) {
                VideoFreeChatAttachedImagesRow(
                    images = state.attachedImages,
                    enabled = !state.generating,
                    onRemove = onRemoveAttachedImage,
                )
            }

            VideoFreeChatContextCapsules(
                state = state,
                onToggleVideoInfo = onToggleVideoInfo,
                onToggleSubtitles = onToggleSubtitles,
                onCaptureFrame = onCaptureFrame,
                onPickGalleryImage = {
                    imagePicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onCycleReasoningEffort = onCycleReasoningEffort,
                onTogglePinnedSkill = onTogglePinnedSkill,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppOutlinedTextField(
                    value = state.draft,
                    onValueChange = onEditDraft,
                    placeholderText = if (configured) "结合视频/画面随便问，或聊任何话题…" else "请先在「设置 → 插件中心 → BiliPai AI」配置 API Key",
                    enabled = configured && !state.generating,
                    maxLines = 3,
                    modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = {
                        if (configured && state.draft.isNotBlank() && !state.generating) {
                            keyboard?.hide()
                            onSend(null)
                        }
                    }),
                )
                if (state.generating) {
                    AppTextButton(onClick = onStop, modifier = Modifier.heightIn(min = 48.dp)) {
                        AppText("停止", color = AppContentColors.error())
                    }
                } else {
                    AppButton(
                        enabled = configured && state.draft.isNotBlank(),
                        onClick = {
                            keyboard?.hide()
                            onSend(null)
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        AppText("发送")
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoFreeChatHeader(
    config: com.android.purebilibili.core.ai.AiSharedModelConfig?,
    hasTurns: Boolean,
    generating: Boolean,
    onRefreshPosition: () -> Unit,
    onNewChat: () -> Unit,
) {
    val nativeSpec = if (config?.isReady == true) {
        rememberAiModelNativeSpec(
            modelId = config.model,
            provider = config.provider,
            endpoint = config.endpoint,
        )
    } else null
    val specSummary = remember(nativeSpec) {
        nativeSpec?.let { formatAiModelNativeInlineSummary(it, includeOutput = false, maxFeatureCount = 3) }.orEmpty()
    }
    val vendor = remember(config?.provider, config?.endpoint, config?.model) {
        if (config?.isReady == true) inferAiProviderSlotVendor(config.provider, config.endpoint, config.model) else null
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (vendor != null) {
                AiProviderLogoBadge(vendor = vendor, size = 26.dp)
            }
            Column(modifier = Modifier.weight(1f)) {
                AppText(
                    text = "BiliPai AI",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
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
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            AppTextButton(
                enabled = !generating,
                onClick = onRefreshPosition,
                modifier = Modifier.heightIn(min = 40.dp),
            ) {
                AppText("刷新进度")
            }
            if (hasTurns) {
                AppTextButton(
                    enabled = !generating,
                    onClick = onNewChat,
                    modifier = Modifier.heightIn(min = 40.dp),
                ) {
                    AppText("新对话")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VideoFreeChatEmptyState(
    configured: Boolean,
    hasSubtitles: Boolean,
    onPickPrompt: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AppText(
            text = if (configured) {
                "支持多模态画面识别、深度思考展开、字幕理解与 Skill 技能；下方胶囊可自由开关上下文。"
            } else {
                "请先前往「设置 → 插件中心 → BiliPai AI」导入你自己的 API Key，即可在任意视频页自由提问。"
            },
            style = MaterialTheme.typography.bodySmall,
            color = AppContentColors.secondaryText(),
        )
        if (configured) {
            val prompts = if (hasSubtitles) {
                listOf("总结这个视频的核心内容", "刚才这一段在讲什么？", "整理成带时间点的笔记", "解释里面提到的专业概念")
            } else {
                listOf("根据标题和简介说说这个视频讲什么", "帮我识别画面里的内容", "帮我起草一条互动评论")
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
private fun VideoFreeChatAttachedImagesRow(
    images: List<AiImageAttachment>,
    enabled: Boolean,
    onRemove: (Int) -> Unit,
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(images, key = { idx, img -> "${idx}_${img.byteSize}_${img.width}" }) { index, attachment ->
            val bitmap = remember(attachment.base64Data) {
                runCatching {
                    val bytes = Base64.decode(attachment.base64Data, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                }.getOrNull()
            }
            AppContentCard(
                containerColor = AppSurfaceTokens.surfaceContainer(),
                contentPadding = PaddingValues(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = "已附带图片 ${index + 1}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)),
                        )
                    }
                    AppText(
                        text = attachment.label.ifBlank { "${attachment.width}×${attachment.height}" },
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(),
                    )
                    AppTextButton(
                        enabled = enabled,
                        onClick = { onRemove(index) },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                        modifier = Modifier.heightIn(min = 32.dp),
                    ) {
                        AppText("×", color = AppContentColors.error())
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoFreeChatContextCapsules(
    state: VideoFreeAiChatUiState,
    onToggleVideoInfo: () -> Unit,
    onToggleSubtitles: () -> Unit,
    onCaptureFrame: () -> Unit,
    onPickGalleryImage: () -> Unit,
    onCycleReasoningEffort: () -> Unit,
    onTogglePinnedSkill: (String) -> Unit,
) {
    val posLabel = state.snapshot?.let { formatVideoNoteTimestamp(it.positionMs / 1000L) } ?: "00:00"
    val subtitleLabel = when {
        state.loadingSubtitles -> "字幕加载中…"
        state.subtitleCount > 0 -> "字幕 · ${state.subtitleCount}句"
        else -> "无字幕"
    }
    val canAddImage = state.attachedImages.size < 2 && !state.capturingFrame && !state.generating
    val effort = state.config?.reasoningEffort ?: AiReasoningEffort.AUTO
    val videoSkills = remember(state.skills) {
        state.skills.filter { it.enabled && (it.id == "visual-deep-dive" || !it.isBuiltin) }
    }
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "cap_video") {
            AppFilterChip(
                selected = state.attachVideoInfo,
                onClick = onToggleVideoInfo,
                label = { AppText("视频 · $posLabel", maxLines = 1) },
            )
        }
        item(key = "cap_sub") {
            AppFilterChip(
                selected = state.attachSubtitles && state.subtitleCount > 0,
                enabled = state.subtitleCount > 0 && !state.loadingSubtitles,
                onClick = onToggleSubtitles,
                label = { AppText(subtitleLabel, maxLines = 1) },
            )
        }
        item(key = "cap_reasoning") {
            AppFilterChip(
                selected = effort != AiReasoningEffort.AUTO,
                enabled = !state.generating && state.config?.isReady == true,
                onClick = onCycleReasoningEffort,
                label = { AppText("思考·${effort.shortLabel}", maxLines = 1) },
            )
        }
        item(key = "cap_frame") {
            AppFilterChip(
                selected = false,
                enabled = canAddImage,
                onClick = onCaptureFrame,
                label = { AppText(if (state.capturingFrame) "截帧中…" else "+ 当前画面", maxLines = 1) },
            )
        }
        item(key = "cap_gallery") {
            AppFilterChip(
                selected = false,
                enabled = canAddImage,
                onClick = onPickGalleryImage,
                label = { AppText("+ 相册图片", maxLines = 1) },
            )
        }
        items(videoSkills, key = { "skill_${it.id}" }) { skill ->
            AppFilterChip(
                selected = state.pinnedSkillId == skill.id,
                enabled = !state.generating,
                onClick = { onTogglePinnedSkill(skill.id) },
                label = { AppText("Skill: ${skill.name}", maxLines = 1) },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VideoFreeChatTurnCard(
    turn: VideoFreeChatTurn,
    onSeekTimestampSec: (Long) -> Unit,
    onAskFollowup: (String) -> Unit,
    onAppendToDraft: () -> Unit,
) {
    val context = LocalContext.current
    val accent = AppContentColors.accent()
    val codeBg = AppSurfaceTokens.surfaceContainerHigh()
    var copied by remember(turn.id, turn.answer) { mutableStateOf(false) }
    var reasoningExpanded by remember(turn.id, turn.answer.isEmpty()) {
        mutableStateOf(turn.status == VideoFreeChatTurnStatus.GENERATING && turn.answer.isEmpty())
    }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AppContentCard(
            modifier = Modifier.align(Alignment.End).widthIn(max = 420.dp),
            containerColor = AppSurfaceTokens.primaryContainer(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (turn.attachedImageCount > 0) {
                    AppText(
                        text = "已附带 ${turn.attachedImageCount} 张图片",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppSurfaceTokens.onPrimaryContainer().copy(alpha = 0.78f),
                    )
                }
                AppText(turn.question, color = AppSurfaceTokens.onPrimaryContainer())
            }
        }
        AppPreferenceGroup {
            Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (turn.status == VideoFreeChatTurnStatus.GENERATING) {
                    AppText(
                        text = if (turn.thinking && turn.answer.isEmpty()) "正在深度思考…" else "正在回答…",
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                if (!turn.usedSkillName.isNullOrBlank()) {
                    AppText(
                        text = "已启用 Skill：${turn.usedSkillName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
                if (turn.reasoning.isNotBlank()) {
                    AppContentCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = AppSurfaceTokens.surfaceContainer(),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                AppText(
                                    text = "思考过程（${turn.reasoning.length} 字）",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AppContentColors.secondaryText(),
                                )
                                AppTextButton(
                                    onClick = { reasoningExpanded = !reasoningExpanded },
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                    modifier = Modifier.heightIn(min = 28.dp),
                                ) {
                                    AppText(if (reasoningExpanded) "收起" else "展开")
                                }
                            }
                            if (reasoningExpanded) {
                                SelectionContainer {
                                    AppText(
                                        text = turn.reasoning,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AppContentColors.secondaryText(),
                                    )
                                }
                            }
                        }
                    }
                }
                if (turn.answer.isNotEmpty()) {
                    AssistantMarkdownContent(
                        markdown = turn.answer,
                        accentColor = accent,
                        codeBgColor = codeBg,
                        isStreaming = turn.status == VideoFreeChatTurnStatus.GENERATING,
                        turnStateKey = "video_turn_${turn.id}",
                        onIntelligentUiAction = { action ->
                            when (action) {
                                is IntelligentUiAction.SeekVideo -> onSeekTimestampSec(action.timeSec)
                                is IntelligentUiAction.AskFollowup -> onAskFollowup(action.prompt)
                                else -> Unit
                            }
                        },
                    )
                }
                if (turn.truncated) {
                    AppText(
                        text = "回答达到长度上限，可继续追问。",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
                turn.errorMessage?.let { err ->
                    AppText(err, style = MaterialTheme.typography.bodySmall, color = AppContentColors.error())
                }
                if (turn.status != VideoFreeChatTurnStatus.GENERATING && turn.timestampsSec.isNotEmpty()) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        turn.timestampsSec.forEach { sec ->
                            AppOutlinedButton(
                                onClick = { onSeekTimestampSec(sec) },
                                modifier = Modifier.heightIn(min = 36.dp),
                            ) {
                                AppText(formatVideoNoteTimestamp(sec))
                            }
                        }
                    }
                }
                if (turn.status != VideoFreeChatTurnStatus.GENERATING && turn.answer.isNotBlank()) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        AppTextButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("BiliPai AI", turn.answer))
                                copied = true
                            },
                            modifier = Modifier.heightIn(min = 40.dp),
                        ) {
                            AppText(if (copied) "已复制" else "复制")
                        }
                        AppTextButton(
                            enabled = !turn.appendedToDraft,
                            onClick = onAppendToDraft,
                            modifier = Modifier.heightIn(min = 40.dp),
                        ) {
                            AppText(if (turn.appendedToDraft) "已追加草稿" else "追加到笔记草稿")
                        }
                    }
                }
            }
        }
    }
}
