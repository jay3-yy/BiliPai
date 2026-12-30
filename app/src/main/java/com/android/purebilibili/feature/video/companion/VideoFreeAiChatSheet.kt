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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import com.android.purebilibili.R
import com.android.purebilibili.core.ai.AiImageAttachment
import com.android.purebilibili.core.ai.AiReasoningEffort
import com.android.purebilibili.core.ai.estimateApproximateAiTokens
import com.android.purebilibili.core.ai.formatAiModelNativeInlineSummary
import com.android.purebilibili.core.ai.inferAiProviderSlotVendor
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.components.AppContentCard
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppLazyColumn
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppPreferenceGroup
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.feature.settings.AiChatComposerPill
import com.android.purebilibili.feature.settings.AiChatComposerShell
import com.android.purebilibili.feature.settings.AiChatMiniActionButton
import com.android.purebilibili.feature.settings.AiChatReasoningBlock
import com.android.purebilibili.feature.settings.AiChatUsageMetaRow
import com.android.purebilibili.feature.settings.AiProviderLogoBadge
import com.android.purebilibili.feature.settings.AssistantMarkdownContent
import com.android.purebilibili.feature.settings.AssistantSessionRecord
import com.android.purebilibili.feature.settings.IntelligentUiAction
import com.android.purebilibili.feature.settings.formatEstimatedTokens
import com.android.purebilibili.feature.settings.rememberAiModelNativeSpec
import com.android.purebilibili.feature.settings.rememberSettingsVector
import com.android.purebilibili.feature.settings.settingsAssistantIcon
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
    onSelectSession: (String) -> Unit = {},
    onRefreshPosition: () -> Unit,
    onToggleSpoilerSafe: () -> Unit,
    onSelectInsight: (CompanionInsightKind?) -> Unit,
    onToggleVideoInfo: () -> Unit,
    onToggleSubtitles: () -> Unit,
    onCaptureFrame: () -> Unit,
    onAttachImageUri: (Uri) -> Unit,
    onRemoveAttachedImage: (Int) -> Unit,
    onTogglePinnedSkill: (String) -> Unit,
    onCycleReasoningEffort: () -> Unit = {},
    onSeekTimestampSec: (Long) -> Unit,
    onBlockedSeek: (String) -> Unit = {},
    onAppendToDraft: (Long) -> Unit,
) {
    if (!state.visible) return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()
    val insight = state.insight
    val positionMs = state.snapshot?.positionMs ?: 0L
    val visibleTurns = remember(state.spoilerSafe, state.turns, positionMs) {
        if (state.spoilerSafe) {
            state.turns.filter { it.protectedUntilMs != null && it.protectedUntilMs <= positionMs }
        } else {
            state.turns
        }
    }
    val reversedVisibleTurns = remember(visibleTurns) { visibleTurns.asReversed() }
    val previewState = rememberLazyListState()
    var insightDrawerExpanded by remember { mutableStateOf(false) }
    var historyDrawerExpanded by remember { mutableStateOf(false) }
    val canSend = state.config?.isReady == true && !state.generating &&
        (insight?.ready ?: state.draft.isNotBlank())
    val keyboard = LocalSoftwareKeyboardController.current
    val configured = state.config?.isReady == true
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.85f).dp
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) onAttachImageUri(uri)
    }

    LaunchedEffect(insight?.kind) {
        if (insight != null) previewState.scrollToItem(0)
    }
    LaunchedEffect(visibleTurns.size) {
        if (visibleTurns.isNotEmpty()) {
            listState.scrollToItem(0)
        }
    }

    val activeSpec = if (state.config?.isReady == true) {
        rememberAiModelNativeSpec(
            modelId = state.config.model,
            provider = state.config.provider,
            endpoint = state.config.endpoint,
        )
    } else null
    val estimatedContextTokens = remember(
        visibleTurns,
        state.draft,
        state.attachVideoInfo,
        state.attachSubtitles,
        state.snapshot?.videoTitle,
        state.snapshot?.cues?.size,
    ) {
        var total = 0
        for (t in visibleTurns.takeLast(6)) {
            if (t.status == VideoFreeChatTurnStatus.COMPLETE) {
                total += estimateApproximateAiTokens(t.question) + estimateApproximateAiTokens(t.answer)
            }
        }
        val d = state.draft.trim()
        if (d.isNotEmpty()) total += estimateApproximateAiTokens(d)
        val snap = state.snapshot
        if (snap != null && state.attachVideoInfo) {
            total += estimateApproximateAiTokens(snap.videoTitle) + estimateApproximateAiTokens(snap.videoDescription.take(600))
        }
        if (snap != null && state.attachSubtitles && snap.cues.isNotEmpty()) {
            val subChars = snap.cues.sumOf { it.content.length + 10 }.coerceAtMost(10_000)
            total += (subChars / 2).coerceAtLeast(1)
        }
        total
    }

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
            VideoFreeChatHeader(
                config = state.config,
                nativeSpec = activeSpec,
                estimatedContextTokens = estimatedContextTokens,
                hasTurns = visibleTurns.isNotEmpty(),
                hasHistory = state.sessions.isNotEmpty(),
                historyExpanded = historyDrawerExpanded,
                generating = state.generating,
                onToggleHistory = { historyDrawerExpanded = !historyDrawerExpanded },
                onRefreshPosition = onRefreshPosition,
                onNewChat = {
                    historyDrawerExpanded = false
                    onNewChat()
                },
            )

            if (historyDrawerExpanded && state.sessions.isNotEmpty()) {
                VideoFreeChatHistoryStrip(
                    sessions = state.sessions,
                    activeSessionId = state.activeSessionId,
                    enabled = !state.generating,
                    onSelect = { sessionId ->
                        historyDrawerExpanded = false
                        onSelectSession(sessionId)
                    },
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(top = 6.dp),
                color = AppSurfaceTokens.divider().copy(alpha = 0.25f),
            )

            AppLazyColumn(
                state = if (insight != null) previewState else listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                reverseLayout = insight == null && visibleTurns.isNotEmpty(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(top = 10.dp, bottom = 12.dp),
            ) {
                if (insight != null) {
                    item(key = "insight_preview", contentType = "insight_preview") {
                        CompanionInsightPreview(
                            insight = insight,
                            endpoint = state.config?.takeIf { it.isReady }?.endpoint,
                            onSelect = onSelectInsight,
                            onSeek = onSeekTimestampSec,
                        )
                    }
                } else if (visibleTurns.isEmpty()) {
                    item(key = "empty_intro", contentType = "intro") {
                        VideoFreeChatEmptyState(
                            configured = configured,
                            hasSubtitles = state.subtitleCount > 0,
                            spoilerSafe = state.spoilerSafe,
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
                    items(reversedVisibleTurns, key = { it.id }, contentType = { "turn" }) { turn ->
                        VideoFreeChatTurnCard(
                            turn = turn,
                            contextWindowTokens = activeSpec?.contextWindowTokens,
                            onSeekTimestampSec = onSeekTimestampSec,
                            onBlockedSeek = onBlockedSeek,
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

                if (insightDrawerExpanded) {
                    val availableInsights = if (state.spoilerSafe) {
                        SPOILER_SAFE_INSIGHTS
                    } else {
                        CompanionInsightKind.entries
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        availableInsights.forEach { kind ->
                            val selected = insight?.kind == kind
                            AiChatComposerPill(
                                label = kind.title,
                                selected = selected,
                                enabled = !state.generating,
                                onClick = {
                                    keyboard?.hide()
                                    onSelectInsight(if (selected) null else kind)
                                    insightDrawerExpanded = false
                                },
                            )
                        }
                    }
                }

                VideoFreeChatContextCapsules(
                    positionMs = state.snapshot?.positionMs,
                    loadingSubtitles = state.loadingSubtitles,
                    subtitleCount = state.subtitleCount,
                    spoilerSafe = state.spoilerSafe,
                    activeInsightKind = insight?.kind,
                    insightDrawerExpanded = insightDrawerExpanded,
                    attachVideoInfo = state.attachVideoInfo,
                    attachSubtitles = state.attachSubtitles,
                    generating = state.generating,
                    onToggleSpoilerSafe = {
                        insightDrawerExpanded = false
                        onToggleSpoilerSafe()
                    },
                    onToggleInsightDrawer = {
                        if (state.spoilerSafe) {
                            keyboard?.hide()
                            val peaksSelected = insight?.kind == CompanionInsightKind.PEAKS
                            onSelectInsight(if (peaksSelected) null else CompanionInsightKind.PEAKS)
                        } else {
                            insightDrawerExpanded = !insightDrawerExpanded
                        }
                    },
                    onToggleVideoInfo = onToggleVideoInfo,
                    onToggleSubtitles = onToggleSubtitles,
                )

                VideoFreeChatComposer(
                    state = state,
                    configured = configured,
                    canSend = canSend,
                    insight = insight,
                    onEditDraft = onEditDraft,
                    onSend = {
                        keyboard?.hide()
                        onSend(null)
                    },
                    onStop = onStop,
                    onCaptureFrame = onCaptureFrame,
                    onPickGalleryImage = {
                        imagePicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onRemoveAttachedImage = onRemoveAttachedImage,
                    onCycleReasoningEffort = onCycleReasoningEffort,
                    onTogglePinnedSkill = onTogglePinnedSkill,
                )
            }
        }
    }
}

@Composable
private fun VideoFreeChatComposer(
    state: VideoFreeAiChatUiState,
    configured: Boolean,
    canSend: Boolean,
    insight: CompanionInsight?,
    onEditDraft: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onCaptureFrame: () -> Unit,
    onPickGalleryImage: () -> Unit,
    onRemoveAttachedImage: (Int) -> Unit,
    onCycleReasoningEffort: () -> Unit,
    onTogglePinnedSkill: (String) -> Unit,
) {
    val accent = AppContentColors.accent()
    val canAddImage = !state.spoilerSafe && state.attachedImages.size < 2 && !state.capturingFrame && !state.generating
    val reasoningEffort = state.config?.reasoningEffort ?: AiReasoningEffort.AUTO
    val videoSkills = remember(state.skills) {
        state.skills.filter { it.enabled && (it.id == "visual-deep-dive" || !it.isBuiltin) }
    }

    AiChatComposerShell(
        draft = state.draft,
        onEditDraft = onEditDraft,
        placeholder = when {
            !configured -> "请先在「设置 → 插件中心 → BiliPai AI」配置 API Key"
            insight != null -> insight.kind.prompt
            state.spoilerSafe -> "只问已播放内容，或输入想了解的梗…"
            else -> "结合视频、评论或弹幕提问…"
        },
        enabled = configured && !state.generating,
        canSend = canSend,
        generating = state.generating,
        onSend = onSend,
        onStop = onStop,
        maxLines = 4,
        imeAction = if (configured) ImeAction.Send else ImeAction.Done,
        headerContent = if (!state.spoilerSafe && state.attachedImages.isNotEmpty()) {
            {
                VideoFreeChatAttachedImagesRow(
                    images = state.attachedImages,
                    enabled = !state.generating,
                    onRemove = onRemoveAttachedImage,
                )
            }
        } else null,
        toolbarContent = {
            if (configured) {
                AppIconButton(
                    onClick = onCaptureFrame,
                    enabled = canAddImage,
                    modifier = Modifier.size(36.dp),
                ) {
                    AppIcon(
                        imageVector = rememberSettingsVector(R.drawable.ph_video_camera_24, R.drawable.ms_video_camera_back_24),
                        contentDescription = if (state.capturingFrame) "正在截帧" else "附带当前画面",
                        tint = if (canAddImage) AppContentColors.secondaryText() else AppContentColors.disabled(),
                        modifier = Modifier.size(19.dp),
                    )
                }
                AppIconButton(
                    onClick = onPickGalleryImage,
                    enabled = canAddImage,
                    modifier = Modifier.size(36.dp),
                ) {
                    AppIcon(
                        imageVector = rememberSettingsVector(R.drawable.ph_image_24, R.drawable.ms_image_24),
                        contentDescription = "添加相册图片",
                        tint = if (canAddImage) AppContentColors.secondaryText() else AppContentColors.disabled(),
                        modifier = Modifier.size(19.dp),
                    )
                }
                AiChatComposerPill(
                    label = "思考·${reasoningEffort.shortLabel}",
                    selected = reasoningEffort != AiReasoningEffort.AUTO,
                    enabled = !state.generating,
                    icon = rememberSettingsVector(R.drawable.ph_sliders_24, R.drawable.ms_tune_24),
                    onClick = onCycleReasoningEffort,
                )
                videoSkills.forEach { skill ->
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
        trailingAction = if (insight?.ready == true && !state.generating) {
            {
                Surface(
                    onClick = onSend,
                    enabled = canSend,
                    shape = RoundedCornerShape(18.dp),
                    color = if (canSend) accent else AppSurfaceTokens.surfaceContainer(),
                    modifier = Modifier.heightIn(min = 36.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppText(
                            text = "发送分析",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (canSend) AppContentColors.onAccent() else AppContentColors.disabled(),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        } else null,
    )
}

@Composable
private fun VideoFreeChatHeader(
    config: com.android.purebilibili.core.ai.AiSharedModelConfig?,
    nativeSpec: com.android.purebilibili.core.ai.AiModelNativeSpec?,
    estimatedContextTokens: Int,
    hasTurns: Boolean,
    hasHistory: Boolean,
    historyExpanded: Boolean,
    generating: Boolean,
    onToggleHistory: () -> Unit,
    onRefreshPosition: () -> Unit,
    onNewChat: () -> Unit,
) {
    val contextSummary = remember(nativeSpec, estimatedContextTokens) {
        val winLabel = nativeSpec?.contextWindowLabel
        when {
            estimatedContextTokens > 0 && winLabel != null ->
                "约 ${formatEstimatedTokens(estimatedContextTokens)}/$winLabel 上下文"
            estimatedContextTokens > 0 ->
                "约 ${formatEstimatedTokens(estimatedContextTokens)} tokens"
            nativeSpec != null ->
                formatAiModelNativeInlineSummary(nativeSpec, includeOutput = false, maxFeatureCount = 2)
            else -> ""
        }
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
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                AppText(
                    text = if (config?.isReady == true) {
                        config.profileName.ifBlank { "BiliPai AI" }
                    } else {
                        "BiliPai AI"
                    },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val sub = if (config?.isReady == true) {
                    if (contextSummary.isNotEmpty()) "${config.model} · $contextSummary" else config.model
                } else {
                    "尚未配置 API Key"
                }
                AppText(
                    text = sub,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (hasHistory) {
                AppIconButton(
                    enabled = !generating,
                    onClick = onToggleHistory,
                    modifier = Modifier.size(38.dp),
                ) {
                    AppIcon(
                        imageVector = rememberSettingsVector(
                            R.drawable.ph_clock_counter_clockwise_24,
                            R.drawable.ms_history_24,
                        ),
                        contentDescription = if (historyExpanded) "收起历史对话" else "共享历史对话",
                        tint = when {
                            generating -> AppContentColors.disabled()
                            historyExpanded -> AppContentColors.accent()
                            else -> AppContentColors.secondaryText()
                        },
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            AppIconButton(
                enabled = !generating,
                onClick = onRefreshPosition,
                modifier = Modifier.size(38.dp),
            ) {
                AppIcon(
                    imageVector = rememberSettingsVector(R.drawable.ph_arrows_clockwise_24, R.drawable.ms_refresh_24),
                    contentDescription = "刷新播放进度",
                    tint = if (!generating) AppContentColors.secondaryText() else AppContentColors.disabled(),
                    modifier = Modifier.size(20.dp),
                )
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
}

@Composable
private fun VideoFreeChatHistoryStrip(
    sessions: List<AssistantSessionRecord>,
    activeSessionId: String?,
    enabled: Boolean,
    onSelect: (String) -> Unit,
) {
    val accent = AppContentColors.accent()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 2.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        AppText(
            text = "共享历史对话（与 BiliPai AI 助手同步）",
            style = MaterialTheme.typography.labelSmall,
            color = AppContentColors.secondaryText(),
            modifier = Modifier.padding(horizontal = 2.dp),
        )
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(
                items = sessions.take(12),
                key = { it.id },
                contentType = { "shared_history_session" },
            ) { session ->
                val active = session.id == activeSessionId
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) accent.copy(alpha = 0.14f) else AppSurfaceTokens.surfaceContainer(),
                    border = BorderStroke(
                        0.75.dp,
                        if (active) accent.copy(alpha = 0.45f) else AppSurfaceTokens.outline().copy(alpha = 0.18f),
                    ),
                    modifier = Modifier
                        .widthIn(min = 132.dp, max = 210.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = enabled) { onSelect(session.id) },
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        AppText(
                            text = session.title,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = if (active) accent else AppContentColors.primaryText(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val sourceTag = if (session.sourceVideoBvid != null) "视频伴读" else "AI 助手"
                        AppText(
                            text = "$sourceTag · ${session.turns.size} 轮",
                            style = MaterialTheme.typography.labelSmall,
                            color = AppContentColors.secondaryText(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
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
    spoilerSafe: Boolean,
    onPickPrompt: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AppText(
            text = if (spoilerSafe) {
                "防剧透已开启。只分析已播放范围内的字幕和高能点，暂不附带旧对话、图片、评论或弹幕原文。"
            } else if (configured) {
                "可对照热评与最新评论，查找高能点，或解释刚才的弹幕梗。样本可先预览再发送。"
            } else {
                "请先前往「设置 → 插件中心 → BiliPai AI」导入你自己的 API Key，即可在任意视频页自由提问。"
            },
            style = MaterialTheme.typography.bodySmall,
            color = AppContentColors.secondaryText(),
        )
        if (configured) {
            val prompts = if (spoilerSafe) {
                listOf("只总结目前已播放的内容", "刚才这段提到了哪些概念？")
            } else if (hasSubtitles) {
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
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 10.dp),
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
                            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)),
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

private val SPOILER_SAFE_INSIGHTS = listOf(CompanionInsightKind.PEAKS)

@Composable
private fun VideoFreeChatContextCapsules(
    positionMs: Long?,
    loadingSubtitles: Boolean,
    subtitleCount: Int,
    spoilerSafe: Boolean,
    activeInsightKind: CompanionInsightKind?,
    insightDrawerExpanded: Boolean,
    attachVideoInfo: Boolean,
    attachSubtitles: Boolean,
    generating: Boolean,
    onToggleSpoilerSafe: () -> Unit,
    onToggleInsightDrawer: () -> Unit,
    onToggleVideoInfo: () -> Unit,
    onToggleSubtitles: () -> Unit,
) {
    val posLabel = remember(positionMs) {
        positionMs?.let { formatVideoNoteTimestamp(it / 1000L) } ?: "00:00"
    }
    val hasSubtitles = subtitleCount > 0 || loadingSubtitles
    val subtitleLabel = when {
        loadingSubtitles -> "字幕加载中…"
        subtitleCount > 0 -> "字幕 · ${subtitleCount}句"
        else -> "无字幕"
    }
    val insightChipLabel = when {
        spoilerSafe -> CompanionInsightKind.PEAKS.title
        activeInsightKind != null -> "分析 · ${activeInsightKind.title}"
        else -> "评论/弹幕"
    }
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item(key = "cap_video") {
            AiChatComposerPill(
                label = if (spoilerSafe) "位置 · $posLabel" else "视频 · $posLabel",
                selected = attachVideoInfo,
                icon = rememberSettingsVector(R.drawable.ph_play_circle_24, R.drawable.ms_play_circle_outline_24),
                onClick = onToggleVideoInfo,
            )
        }
        if (hasSubtitles) {
            item(key = "cap_sub") {
                AiChatComposerPill(
                    label = subtitleLabel,
                    selected = attachSubtitles && subtitleCount > 0,
                    enabled = subtitleCount > 0 && !loadingSubtitles,
                    icon = rememberSettingsVector(R.drawable.ph_subtitles_24, R.drawable.ms_subtitles_24),
                    onClick = onToggleSubtitles,
                )
            }
        }
        item(key = "cap_insights", contentType = "toggle") {
            AiChatComposerPill(
                label = insightChipLabel,
                selected = activeInsightKind != null || insightDrawerExpanded,
                enabled = !generating,
                icon = rememberSettingsVector(R.drawable.ph_chats_24, R.drawable.ms_comment_24),
                onClick = onToggleInsightDrawer,
            )
        }
        item(key = "spoiler_safe", contentType = "toggle") {
            AiChatComposerPill(
                label = if (spoilerSafe) "防剧透 · 已开" else "防剧透",
                selected = spoilerSafe,
                enabled = !generating,
                icon = rememberSettingsVector(R.drawable.ph_shield_check_24, R.drawable.ms_shield_24),
                onClick = onToggleSpoilerSafe,
            )
        }
        if (!hasSubtitles) {
            item(key = "cap_sub_empty") {
                AiChatComposerPill(
                    label = subtitleLabel,
                    selected = false,
                    enabled = false,
                    icon = rememberSettingsVector(R.drawable.ph_subtitles_24, R.drawable.ms_subtitles_24),
                    onClick = onToggleSubtitles,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VideoFreeChatTurnCard(
    turn: VideoFreeChatTurn,
    contextWindowTokens: Int? = null,
    onSeekTimestampSec: (Long) -> Unit,
    onBlockedSeek: (String) -> Unit,
    onAskFollowup: (String) -> Unit,
    onAppendToDraft: () -> Unit,
) {
    val context = LocalContext.current
    val accent = AppContentColors.accent()
    val codeBg = AppSurfaceTokens.surfaceContainerHigh()
    var copied by remember(turn.id, turn.answer) { mutableStateOf(false) }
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
                turn.insightSummary?.let { summary ->
                    AppText(summary, style = MaterialTheme.typography.labelSmall, color = AppSurfaceTokens.onPrimaryContainer())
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
                    AiChatReasoningBlock(
                        reasoning = turn.reasoning,
                        isStreamingReasoning = turn.status == VideoFreeChatTurnStatus.GENERATING && turn.answer.isEmpty(),
                        stateKey = turn.id,
                    )
                }
                CompanionPeakButtons(turn.peaks, onSeekTimestampSec)
                if (turn.answer.isNotEmpty()) {
                    AssistantMarkdownContent(
                        markdown = turn.answer,
                        accentColor = accent,
                        codeBgColor = codeBg,
                        isStreaming = turn.status == VideoFreeChatTurnStatus.GENERATING,
                        turnStateKey = "video_turn_${turn.id}",
                        onIntelligentUiAction = { action ->
                            when (action) {
                                is IntelligentUiAction.SeekVideo -> {
                                    val allowedByContext = (turn.protectedUntilMs == null && turn.insightSummary == null) ||
                                        turn.peaks.any { it.startSec == action.timeSec } ||
                                        (turn.protectedUntilMs != null && turn.insightSummary == null &&
                                            action.timeSec <= turn.protectedUntilMs / 1000L)
                                    if (allowedByContext) {
                                        onSeekTimestampSec(action.timeSec)
                                    } else {
                                        onBlockedSeek("当前模式下仅允许跳转到已核验的时间点。")
                                    }
                                }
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
                            AiChatComposerPill(
                                label = formatVideoNoteTimestamp(sec),
                                selected = false,
                                icon = rememberSettingsVector(R.drawable.ph_play_circle_24, R.drawable.ms_play_circle_outline_24),
                                onClick = { onSeekTimestampSec(sec) },
                            )
                        }
                    }
                }
                if (turn.status != VideoFreeChatTurnStatus.GENERATING) {
                    turn.usage?.takeIf { it.hasAnyData }?.let { usage ->
                        AiChatUsageMetaRow(
                            usage = usage,
                            contextWindowTokens = contextWindowTokens,
                        )
                    }
                }
                if (turn.status != VideoFreeChatTurnStatus.GENERATING && turn.answer.isNotBlank()) {
                    HorizontalDivider(
                        modifier = Modifier.padding(top = 2.dp),
                        color = AppSurfaceTokens.divider().copy(alpha = 0.25f),
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        AiChatMiniActionButton(
                            icon = if (copied) {
                                rememberSettingsVector(R.drawable.ph_check_24, R.drawable.ms_check_24)
                            } else {
                                rememberSettingsVector(R.drawable.ph_copy_24, R.drawable.ms_content_copy_24)
                            },
                            label = if (copied) "已复制" else "复制",
                            tint = if (copied) accent else AppContentColors.secondaryText(),
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("BiliPai AI", turn.answer))
                                copied = true
                            },
                        )
                        AiChatMiniActionButton(
                            icon = rememberSettingsVector(R.drawable.ph_note_pencil_24, R.drawable.ms_edit_note_24),
                            label = if (turn.appendedToDraft) "已追加草稿" else "追加到笔记草稿",
                            tint = AppContentColors.secondaryText(),
                            enabled = !turn.appendedToDraft,
                            onClick = onAppendToDraft,
                        )
                    }
                }
            }
        }
    }
}
