@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.android.purebilibili.feature.video.ui.section

import com.android.purebilibili.core.ui.AppContentColors

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.rememberModalBottomSheetState
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.data.model.response.AiSummaryData
import com.android.purebilibili.feature.video.note.VideoNoteEditorDocument
import com.android.purebilibili.feature.video.note.VideoNoteUiState
import com.android.purebilibili.feature.video.ui.components.EpisodeSelectionSheet
import com.android.purebilibili.feature.video.viewmodel.AiSummaryPromptState
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

/**
 * 信息行右端提供 AI 总结与视频笔记入口，内容在各自面板中展示。
 */
@Composable
fun VideoSupplementStatsActions(
    showAiSummary: Boolean,
    showNote: Boolean,
    onAiSummaryClick: () -> Unit,
    onNoteClick: () -> Unit,
    modifier: Modifier = Modifier,
    showAiCompanion: Boolean = false,
    onAiCompanionClick: () -> Unit = {},
    companionTriggerModifier: Modifier = Modifier,
) {
    if (!showAiSummary && !showNote && !showAiCompanion) return
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showAiCompanion) {
            SupplementEntryIcon(
                icon = Icons.Outlined.AutoAwesome,
                label = "BiliPai AI，结合当前视频自由提问",
                onClick = onAiCompanionClick,
                modifier = companionTriggerModifier,
            )
        }
        if (showAiSummary) {
            Box(
                Modifier
                    .size(width = 26.dp, height = 20.dp)
                    .clickable(onClickLabel = stringResource(R.string.w10v_ai_summary), onClick = onAiSummaryClick),
                contentAlignment = Alignment.Center,
            ) {
                com.android.purebilibili.core.ui.ClientAiSummaryIcon(Modifier.size(18.dp))
            }
        }
        if (showNote) {
            SupplementEntryIcon(
                icon = Icons.Outlined.EditNote,
                label = stringResource(R.string.w10v_video_notes),
                onClick = onNoteClick,
            )
        }
    }
}

@Composable
private fun SupplementEntryIcon(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // 统计区右侧入口与首行统计文字垂直居中对齐，图标保持 18dp。
    Box(
        modifier = modifier
            .size(width = 26.dp, height = 20.dp)
            .clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        com.android.purebilibili.core.ui.components.AppIcon(
            imageVector = icon,
            contentDescription = label,
            tint = AppContentColors.secondaryText(),
            modifier = Modifier.size(18.dp),
        )
    }
}

/**
 * AI 总结面板：竖屏播放器下方以内联面板展开（不遮挡视频），其余场景以底部弹窗展示。
 */
@Composable
fun AiSummarySheet(
    visible: Boolean,
    aiSummary: AiSummaryData?,
    promptState: AiSummaryPromptState?,
    onDismiss: () -> Unit,
    onTimestampClick: ((Long) -> Unit)?,
    onRetry: () -> Unit,
    onCreateNoteDraft: () -> Unit,
    inlinePanel: Boolean = false,
) {
    if (!visible) return
    EpisodeSelectionSheet(
        onDismiss = onDismiss,
        inlinePanel = inlinePanel,
    ) { requestDismiss ->
        com.android.purebilibili.feature.video.screen.VideoUiWorkConsumerEffect(
            com.android.purebilibili.feature.video.playback.policy.VideoUiWorkKind.AI_SUMMARY,
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (inlinePanel) Modifier.fillMaxSize() else Modifier),
        ) {
            if (inlinePanel) {
                AiSummaryInlineDragHandle(onDismiss = requestDismiss)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (inlinePanel) Modifier.weight(1f) else Modifier)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp),
            ) {
                if (hasAiSummaryContent(aiSummary)) {
                    AiSummaryPanelBody(
                        aiSummary = requireNotNull(aiSummary),
                        onTimestampClick = onTimestampClick,
                        onCreateNoteDraftClick = {
                            requestDismiss()
                            onCreateNoteDraft()
                        },
                    )
                } else {
                    AiSummaryPromptCard(
                        promptState = promptState
                            ?: com.android.purebilibili.feature.video.viewmodel.initialAiSummaryPromptState(),
                        onActionClick = onRetry,
                    )
                }
            }
        }
    }
}

@Composable
private fun AiSummaryInlineDragHandle(
    onDismiss: () -> Unit,
) {
    val dismissThresholdPx = with(LocalDensity.current) { 48.dp.toPx() }
    var dragDistancePx by remember { mutableFloatStateOf(0f) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(35.dp)
            .clickable(onClickLabel = stringResource(R.string.w10v_close_ai_summary), onClick = onDismiss)
            .draggable(
                orientation = Orientation.Vertical,
                state = rememberDraggableState { delta ->
                    dragDistancePx = (dragDistancePx + delta).coerceAtLeast(0f)
                },
                onDragStopped = { velocity ->
                    if (dragDistancePx >= dismissThresholdPx || velocity > 800f) {
                        onDismiss()
                    }
                    dragDistancePx = 0f
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(32.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(AppContentColors.accent()),
        )
    }
}

@Composable
internal fun LandscapeAiSummaryDrawerContent(
    aiSummary: AiSummaryData?,
    aiSummaryPrompt: AiSummaryPromptState?,
    onTimestampClick: ((Long) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val hasSummary = hasAiSummaryContent(aiSummary)
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
    ) {
        if (hasSummary && aiSummary != null) {
            AiSummaryPanelBody(
                aiSummary = aiSummary,
                onTimestampClick = onTimestampClick,
                onCreateNoteDraftClick = {},
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppText(
                    text = aiSummaryPrompt?.title ?: stringResource(R.string.w10v_ai_summary_none_current),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = AppContentColors.primaryText(),
                )
                aiSummaryPrompt?.message?.takeIf { it.isNotBlank() }?.let { detail ->
                    AppText(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
            }
        }
    }
}

@Composable
private fun AiSummaryPanelBody(
    aiSummary: AiSummaryData,
    onTimestampClick: ((Long) -> Unit)?,
    onCreateNoteDraftClick: () -> Unit,
) {
    val modelResult = aiSummary.modelResult ?: return
    val summary = modelResult.summary.trim()
    val outline = modelResult.outline
    val accentColor = AppContentColors.accent()
    val primaryTextColor = AppContentColors.primaryText()

    SelectionContainer {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (summary.isNotEmpty()) {
                AppText(
                    text = summary,
                    style = MaterialTheme.typography.bodyLarge,
                    color = primaryTextColor,
                    modifier = Modifier.padding(horizontal = 14.dp),
                )
                if (outline.isNotEmpty()) {
                    AppHorizontalDivider(
                        thickness = 6.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f),
                        modifier = Modifier.padding(vertical = 7.dp),
                    )
                }
            }

            if (outline.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                ) {
                    outline.forEachIndexed { index, outlineItem ->
                        if (index != 0) {
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                        if (outlineItem.title.isNotBlank()) {
                            AppText(
                                text = outlineItem.title,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = primaryTextColor,
                            )
                        }
                        if (outlineItem.partOutline.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            outlineItem.partOutline.forEach { part ->
                                val timestampText = formatAiSummaryTimestamp(part.timestamp)
                                val annotated = buildAnnotatedString {
                                    if (onTimestampClick != null) {
                                        withLink(
                                            LinkAnnotation.Clickable(
                                                tag = "ai_summary_ts_${part.timestamp}",
                                                styles = TextLinkStyles(
                                                    style = SpanStyle(
                                                        color = accentColor,
                                                        fontFeatureSettings = "tnum",
                                                    ),
                                                ),
                                                linkInteractionListener = {
                                                    onTimestampClick(part.timestamp * 1000L)
                                                },
                                            ),
                                        ) {
                                            append(timestampText)
                                        }
                                    } else {
                                        append(timestampText)
                                    }
                                    append(' ')
                                    append(part.content)
                                }
                                AppText(
                                    text = annotated,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = primaryTextColor,
                                    modifier = Modifier.padding(bottom = 2.dp),
                                )
                            }
                        } else if (outlineItem.timestamp >= 0L && onTimestampClick != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            val timestampText = formatAiSummaryTimestamp(outlineItem.timestamp)
                            val annotated = buildAnnotatedString {
                                withLink(
                                    LinkAnnotation.Clickable(
                                        tag = "ai_summary_section_ts_${outlineItem.timestamp}",
                                        styles = TextLinkStyles(
                                            style = SpanStyle(
                                                color = accentColor,
                                                fontFeatureSettings = "tnum",
                                            ),
                                        ),
                                        linkInteractionListener = {
                                            onTimestampClick(outlineItem.timestamp * 1000L)
                                        },
                                    ),
                                ) {
                                    append(timestampText)
                                }
                            }
                            AppText(
                                text = annotated,
                                style = MaterialTheme.typography.bodyMedium,
                                color = accentColor,
                            )
                        }
                    }
                }
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.End,
    ) {
        VideoDetailSecondaryButton(onClick = onCreateNoteDraftClick) {
            com.android.purebilibili.core.ui.ClientAiSummaryIcon(Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            AppText(stringResource(R.string.w10v_gen_note_draft))
        }
    }
}

/** Bottom sheet hosting the video note list and its actions. */
@Composable
fun VideoNoteListSheet(
    visible: Boolean,
    noteState: VideoNoteUiState,
    isLoggedIn: Boolean,
    onDismiss: () -> Unit,
    onCreateOrEditClick: () -> Unit,
    onOfficialEditorClick: () -> Unit = {},
    onRetryClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onShareClick: (VideoNoteEditorDocument) -> Unit,
    onPublicNoteClick: (Long, String) -> Unit,
    onAuthorClick: (Long) -> Unit = {},
    onLoadMore: () -> Unit = {},
) {
    if (!visible) return
    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
        ) {
            VideoNoteCard(
                noteState = noteState,
                isLoggedIn = isLoggedIn,
                onCreateOrEditClick = onCreateOrEditClick,
                onRetryClick = onRetryClick,
                onDeleteClick = onDeleteClick,
                onShareClick = onShareClick,
                onPublicNoteClick = onPublicNoteClick,
                onAuthorClick = onAuthorClick,
                onLoadMore = onLoadMore,
                defaultCollapsed = false,
            )
            VideoNoteSheetFooter(
                isLoggedIn = isLoggedIn,
                onOfficialEditorClick = onOfficialEditorClick,
                onCreateOrEditClick = onCreateOrEditClick,
            )
        }
    }
}

/** PiliPlus 式底部操作栏：官方 H5 编辑器 + 内置编辑器双入口。 */
@Composable
private fun VideoNoteSheetFooter(
    isLoggedIn: Boolean,
    onOfficialEditorClick: () -> Unit,
    onCreateOrEditClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AppButton(
            onClick = onOfficialEditorClick,
            enabled = isLoggedIn,
            modifier = Modifier.weight(1f),
        ) {
            AppText(stringResource(if (isLoggedIn) R.string.w10v_start_note else R.string.w10v_login_to_note))
        }
        AppButton(
            onClick = onCreateOrEditClick,
            modifier = Modifier.weight(1f),
        ) {
            AppText(stringResource(R.string.w10v_built_in_editor))
        }
    }
    if (!isLoggedIn) {
        AppText(
            text = stringResource(R.string.w10v_official_note_login_hint),
            style = MaterialTheme.typography.labelSmall,
            color = AppContentColors.secondaryText(),
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}
