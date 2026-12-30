// 文件路径: feature/video/SponsorSkipUI.kt
package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.feature.video.viewmodel.SponsorContributionEditorAction
import com.android.purebilibili.feature.video.viewmodel.SponsorContributionDraftFields
import com.android.purebilibili.data.model.response.SponsorActionType
import com.android.purebilibili.core.ui.components.AppTextField
import com.android.purebilibili.core.ui.components.AppSingleChoicePreference
import com.android.purebilibili.core.ui.components.AppChoiceOption
import com.android.purebilibili.core.ui.resolveAppExpandedContentDialogLayoutPolicy
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppTextButton

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.rememberAppClearIcon
import com.android.purebilibili.data.model.response.SponsorCategory
import com.android.purebilibili.feature.plugin.sponsorBlockAllowedActionTypes
import com.android.purebilibili.data.model.response.SponsorSegment
import com.android.purebilibili.feature.video.viewmodel.SponsorContributionPhase
import com.android.purebilibili.feature.video.viewmodel.SponsorContributionUiState
import com.android.purebilibili.feature.video.viewmodel.SponsorMuteBannerUiState
import com.android.purebilibili.feature.video.viewmodel.SponsorUndoSkipUiState
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

/**
 * 空降助手跳过按钮 UI
 * 显示在视频右下角，允许用户跳过广告片段
 */
@Composable
fun SponsorSkipButton(
    segment: SponsorSegment?,
    visible: Boolean,
    onSkip: () -> Unit,
    onDismiss: () -> Unit,
    onVote: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val clearIcon = rememberAppClearIcon()

    AnimatedVisibility(
        visible = visible && segment != null,
        enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(tween(200)),
        exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(tween(200)),
        modifier = modifier
    ) {
        segment?.let { seg ->
            AppSurface(
                modifier = Modifier
                    .padding(16.dp)
                    .clip(AppShapes.container(ContainerLevel.Card)),
                color = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // 类别标签
                    AppText(
                        text = seg.categoryName,
                        color = MaterialTheme.colorScheme.inversePrimary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium
                    )

                    // 跳过按钮
                    AppSurface(
                        modifier = Modifier
                            .clip(AppShapes.container(ContainerLevel.Chip))
                            .clickable { onSkip() },
                        color = AppContentColors.accent()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AppIcon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.w9v_skip),
                                tint = AppContentColors.onAccent(),
                                modifier = Modifier.size(16.dp)
                            )
                            AppText(
                                text = stringResource(R.string.w9v_skip),
                                color = AppContentColors.onAccent(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (onVote != null) {
                        AppTextButton(onClick = { onVote(1) }) { AppText(stringResource(R.string.w9v_useful), color = MaterialTheme.colorScheme.inverseOnSurface) }
                        AppTextButton(onClick = { onVote(0) }) { AppText(stringResource(R.string.w9v_inaccurate), color = MaterialTheme.colorScheme.inverseOnSurface) }
                    }

                    // 关闭按钮
                    AppIconButton(onClick = onDismiss) {
                        AppIcon(
                            imageVector = clearIcon,
                            contentDescription = stringResource(R.string.w9v_ignore),
                            tint = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.6f),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SponsorContributionOverlay(
    state: SponsorContributionUiState,
    onEdit: (SponsorContributionEditorAction) -> Unit,
    onSubmit: () -> Unit,
    onCancel: () -> Unit,
) {
    if (!state.showsReview) return
    var confirming by remember { mutableStateOf(false) }
    val editable = state.phase == SponsorContributionPhase.REVIEW
    val complete = state.phase == SponsorContributionPhase.SUCCESS
    val canSubmit = state.drafts.isNotEmpty() && state.drafts.all { it.validatedDraft(state.durationMs) != null }
    val destination = when {
        state.sendsRemotely && state.savesLocally -> stringResource(R.string.w9v_sponsor_send_remote_and_local_fmt, state.serverBaseUrl)
        state.sendsRemotely -> stringResource(R.string.w9v_sponsor_send_remote_fmt, state.serverBaseUrl)
        else -> stringResource(R.string.w9v_sponsor_save_to_local_db)
    }
    AppAlertDialog(
        onDismissRequest = {
            if (confirming) confirming = false
            else if (state.phase != SponsorContributionPhase.SUBMITTING) onCancel()
        },
        contentLayout = resolveAppExpandedContentDialogLayoutPolicy(),
        title = {
            AppText(
                when {
                    state.remoteSyncFailed -> stringResource(R.string.w9v_sponsor_remote_failed)
                    complete -> stringResource(R.string.w9v_sponsor_complete)
                    state.phase == SponsorContributionPhase.SUBMITTING -> stringResource(R.string.w9v_sponsor_submitting)
                    confirming -> stringResource(R.string.w9v_sponsor_confirm_count_fmt, state.drafts.size)
                    else -> stringResource(R.string.w9v_sponsor_edit_segments)
                }
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (editable && !confirming) {
                    state.drafts.forEachIndexed { index, draft ->
                        key(draft.id) {
                            SponsorDraftEditor(
                                draft = draft,
                                number = index + 1,
                                durationMs = state.durationMs,
                                onEdit = onEdit,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    AppTextButton(onClick = { onEdit(SponsorContributionEditorAction.Add) }) {
                        AppText(stringResource(R.string.w9v_sponsor_add_segment))
                    }
                }
                if (!complete) {
                    AppText(destination, color = AppContentColors.secondaryText(), style = MaterialTheme.typography.bodySmall)
                }
                state.message?.let { message ->
                    AppText(
                        message,
                        color = if (complete && !state.remoteSyncFailed) AppContentColors.primaryText()
                        else AppContentColors.error(),
                    )
                }
            }
        },
        confirmButton = {
            when {
                complete && state.remoteSyncFailed -> AppDialogAction(onClick = onSubmit) { AppText(stringResource(R.string.w9v_retry_submit)) }
                complete -> AppDialogAction(onClick = onCancel) { AppText(stringResource(R.string.w9v_done)) }
                confirming -> AppDialogAction(onClick = {
                    confirming = false
                    onSubmit()
                }) { AppText(stringResource(R.string.w9v_confirm_submit)) }
                editable -> AppDialogAction(
                    enabled = canSubmit,
                    onClick = { if (state.sendsRemotely) confirming = true else onSubmit() },
                ) {
                    AppText(stringResource(if (state.sendsRemotely) R.string.w9v_submit_segments else R.string.w9v_save_locally))
                }
                else -> AppText(stringResource(R.string.w9v_please_wait))
            }
        },
        dismissButton = {
            when {
                confirming -> AppDialogAction(onClick = { confirming = false }) { AppText(stringResource(R.string.w9v_menu_continue_editing)) }
                editable -> AppDialogAction(onClick = onCancel) { AppText(stringResource(R.string.w9v_cancel)) }
                complete && state.remoteSyncFailed -> AppDialogAction(onClick = onCancel) { AppText(stringResource(R.string.w9v_done)) }
            }
        },
    )
}

@Composable
private fun SponsorDraftEditor(
    draft: SponsorContributionDraftFields,
    number: Int,
    durationMs: Long,
    onEdit: (SponsorContributionEditorAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lfmtSponsorCtx = androidx.compose.ui.platform.LocalContext.current
    val categoryOptions = remember(lfmtSponsorCtx) {
        SponsorCategory.ALL_CATEGORIES.map { AppChoiceOption(it, SponsorCategory.getCategoryName(it)) }
    }
    val actionOptions = remember(draft.category, lfmtSponsorCtx) {
        sponsorBlockAllowedActionTypes(draft.category).map { AppChoiceOption(it, sponsorActionTypeLabel(it, lfmtSponsorCtx)) }
    }
    val valid = draft.validatedDraft(durationMs) != null
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppText(stringResource(R.string.w9v_segment_num_fmt, number), style = MaterialTheme.typography.titleSmall)
            AppTextButton(onClick = { onEdit(SponsorContributionEditorAction.Remove(draft.id)) }) {
                AppText(stringResource(R.string.w9v_remove))
            }
        }
        AppSingleChoicePreference(
            title = stringResource(R.string.w9v_category),
            selectedValue = draft.category,
            options = categoryOptions,
            onValueChange = { onEdit(SponsorContributionEditorAction.SetCategory(draft.id, it)) },
        )
        AppSingleChoicePreference(
            title = stringResource(R.string.w9v_action),
            selectedValue = draft.actionType,
            options = actionOptions,
            onValueChange = { onEdit(SponsorContributionEditorAction.SetActionType(draft.id, it)) },
        )
        if (draft.actionType != SponsorActionType.FULL) {
            SponsorDraftTimeField(draft, start = true, onEdit = onEdit)
            if (draft.actionType != SponsorActionType.POI) {
                SponsorDraftTimeField(draft, start = false, onEdit = onEdit)
            }
            if (!valid) {
                AppText(
                    stringResource(R.string.w9v_sponsor_time_invalid),
                    color = AppContentColors.error(),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (draft.actionType == SponsorActionType.SKIP) {
            AppTextButton(
                enabled = valid,
                onClick = { onEdit(SponsorContributionEditorAction.Preview(draft.id)) },
            ) { AppText(stringResource(R.string.w9v_sponsor_preview_skip)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SponsorDraftTimeField(
    draft: SponsorContributionDraftFields,
    start: Boolean,
    onEdit: (SponsorContributionEditorAction) -> Unit,
) {
    AppTextField(
        modifier = Modifier.fillMaxWidth(),
        value = if (start) draft.start else draft.end,
        onValueChange = { onEdit(SponsorContributionEditorAction.SetTime(draft.id, start, it)) },
        label = stringResource(if (start) R.string.w9v_sponsor_start else R.string.w9v_sponsor_end),
        placeholder = "00:00.000",
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AppTextButton(onClick = { onEdit(SponsorContributionEditorAction.SetBoundary(draft.id, start, true)) }) {
            AppText(stringResource(if (start) R.string.w9v_sponsor_set_start_current else R.string.w9v_sponsor_set_end_current))
        }
        AppTextButton(onClick = { onEdit(SponsorContributionEditorAction.SetBoundary(draft.id, start, false)) }) {
            AppText(stringResource(if (start) R.string.w9v_sponsor_set_beginning else R.string.w9v_sponsor_set_ending))
        }
    }
}

private fun sponsorActionTypeLabel(actionType: String, context: android.content.Context? = null): String = when (actionType) {
    SponsorActionType.SKIP -> context?.getString(R.string.w9v_skip) ?: "跳过"
    SponsorActionType.MUTE -> context?.getString(R.string.w9v_sponsor_action_mute) ?: "静音"
    SponsorActionType.FULL -> context?.getString(R.string.w9v_sponsor_action_full) ?: "整段标记"
    SponsorActionType.POI -> context?.getString(R.string.w9v_sponsor_action_poi) ?: "定位"
    else -> actionType
}

/**
 * 自动跳过后可交互撤销条（Unskip）
 * 显示在视频右下角，支持一键回到片段起点或快速反馈误标
 */
@Composable
fun SponsorUndoSkipBanner(
    state: SponsorUndoSkipUiState?,
    visible: Boolean,
    onUndo: () -> Unit,
    onDownvote: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clearIcon = rememberAppClearIcon()

    AnimatedVisibility(
        visible = visible && state != null,
        enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(tween(200)),
        exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(tween(200)),
        modifier = modifier,
    ) {
        state?.let { undo ->
            val containerShape = AppShapes.container(ContainerLevel.Card)
            AppSurface(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(containerShape),
                shape = containerShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(
                    width = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                ),
                shadowElevation = 8.dp,
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppText(
                        text = stringResource(
                            R.string.w9v_sponsor_undo_skipped_fmt,
                            undo.categoryName,
                            undo.savedSeconds,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    AppSurface(
                        modifier = Modifier
                            .clip(AppShapes.container(ContainerLevel.Chip))
                            .clickable(onClick = onUndo),
                        color = AppContentColors.accent(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            AppIcon(
                                imageVector = Icons.AutoMirrored.Outlined.Undo,
                                contentDescription = stringResource(R.string.w9v_sponsor_undo_action),
                                tint = AppContentColors.onAccent(),
                                modifier = Modifier.size(14.dp),
                            )
                            AppText(
                                text = stringResource(R.string.w9v_sponsor_undo_action),
                                color = AppContentColors.onAccent(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    AppTextButton(onClick = onDownvote) {
                        AppText(
                            text = stringResource(R.string.w9v_inaccurate),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    AppIconButton(onClick = onDismiss) {
                        AppIcon(
                            imageVector = clearIcon,
                            contentDescription = stringResource(R.string.w9v_close),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * 空降助手静音片段状态恢复条
 * 静音期间常驻右下角，避免用户误判为无声，并支持一键恢复声音
 */
@Composable
fun SponsorMuteBanner(
    state: SponsorMuteBannerUiState?,
    visible: Boolean,
    onUnmute: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible && state != null,
        enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(tween(200)),
        exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(tween(200)),
        modifier = modifier,
    ) {
        state?.let { mute ->
            val containerShape = AppShapes.container(ContainerLevel.Card)
            AppSurface(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(containerShape),
                shape = containerShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(
                    width = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                ),
                shadowElevation = 8.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppIcon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeOff,
                        contentDescription = null,
                        tint = AppContentColors.accent(),
                        modifier = Modifier.size(16.dp),
                    )
                    AppText(
                        text = stringResource(R.string.w9v_sponsor_muted_banner_fmt, mute.categoryName),
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    AppSurface(
                        modifier = Modifier
                            .clip(AppShapes.container(ContainerLevel.Chip))
                            .clickable(onClick = onUnmute),
                        color = AppContentColors.accent(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            AppIcon(
                                imageVector = Icons.Outlined.VolumeUp,
                                contentDescription = stringResource(R.string.w9v_sponsor_unmute_now),
                                tint = AppContentColors.onAccent(),
                                modifier = Modifier.size(14.dp),
                            )
                            AppText(
                                text = stringResource(R.string.w9v_sponsor_unmute_now),
                                color = AppContentColors.onAccent(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 自动跳过提示 Toast
 * 屏幕顶部短暂显示
 */
@Composable
fun SponsorSkipToast(
    message: String?,
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible && message != null,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
        modifier = modifier
    ) {
        message?.let {
            AppSurface(
                modifier = Modifier
                    .padding(top = 60.dp, start = 16.dp, end = 16.dp)
                    .clip(AppShapes.container(ContainerLevel.Floating)),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppIcon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(16.dp)
                    )
                    AppText(
                        text = it,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}
