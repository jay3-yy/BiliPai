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
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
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
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel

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
                                contentDescription = "跳过",
                                tint = AppContentColors.onAccent(),
                                modifier = Modifier.size(16.dp)
                            )
                            AppText(
                                text = "跳过",
                                color = AppContentColors.onAccent(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (onVote != null) {
                        AppTextButton(onClick = { onVote(1) }) { AppText("有用", color = MaterialTheme.colorScheme.inverseOnSurface) }
                        AppTextButton(onClick = { onVote(0) }) { AppText("不准确", color = MaterialTheme.colorScheme.inverseOnSurface) }
                    }

                    // 关闭按钮
                    AppIconButton(onClick = onDismiss) {
                        AppIcon(
                            imageVector = clearIcon,
                            contentDescription = "忽略",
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
        state.sendsRemotely && state.savesLocally -> "提交至 ${state.serverBaseUrl}，并保存本地副本"
        state.sendsRemotely -> "提交至 ${state.serverBaseUrl}"
        else -> "保存至本地空降库"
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
                    state.remoteSyncFailed -> "社区提交失败"
                    complete -> "处理完成"
                    state.phase == SponsorContributionPhase.SUBMITTING -> "正在处理片段"
                    confirming -> "确认提交 ${state.drafts.size} 个片段"
                    else -> "编辑空降片段"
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
                        AppText("添加片段")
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
                complete && state.remoteSyncFailed -> AppDialogAction(onClick = onSubmit) { AppText("重试提交") }
                complete -> AppDialogAction(onClick = onCancel) { AppText("完成") }
                confirming -> AppDialogAction(onClick = {
                    confirming = false
                    onSubmit()
                }) { AppText("确认提交") }
                editable -> AppTextButton(
                    enabled = canSubmit,
                    onClick = { if (state.sendsRemotely) confirming = true else onSubmit() },
                ) {
                    AppText(if (state.sendsRemotely) "提交片段" else "保存到本地")
                }
                else -> AppText("请稍候…")
            }
        },
        dismissButton = {
            when {
                confirming -> AppDialogAction(onClick = { confirming = false }) { AppText("继续编辑") }
                editable -> AppDialogAction(onClick = onCancel) { AppText("取消") }
                complete && state.remoteSyncFailed -> AppDialogAction(onClick = onCancel) { AppText("完成") }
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
    val categoryOptions = remember {
        SponsorCategory.ALL_CATEGORIES.map { AppChoiceOption(it, SponsorCategory.getCategoryName(it)) }
    }
    val actionOptions = remember(draft.category) {
        sponsorBlockAllowedActionTypes(draft.category).map { AppChoiceOption(it, sponsorActionTypeLabel(it)) }
    }
    val valid = draft.validatedDraft(durationMs) != null
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppText("片段 $number", style = MaterialTheme.typography.titleSmall)
            AppTextButton(onClick = { onEdit(SponsorContributionEditorAction.Remove(draft.id)) }) {
                AppText("移除")
            }
        }
        AppSingleChoicePreference(
            title = "类别",
            selectedValue = draft.category,
            options = categoryOptions,
            onValueChange = { onEdit(SponsorContributionEditorAction.SetCategory(draft.id, it)) },
        )
        AppSingleChoicePreference(
            title = "动作",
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
                    "时间须在视频范围内，区间终点应晚于起点",
                    color = AppContentColors.error(),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (draft.actionType == SponsorActionType.SKIP) {
            AppTextButton(
                enabled = valid,
                onClick = { onEdit(SponsorContributionEditorAction.Preview(draft.id)) },
            ) { AppText("预览跳过") }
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
        label = if (start) "起点" else "终点",
        placeholder = "00:00.000",
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AppTextButton(onClick = { onEdit(SponsorContributionEditorAction.SetBoundary(draft.id, start, true)) }) {
            AppText(if (start) "起点设为当前" else "终点设为当前")
        }
        AppTextButton(onClick = { onEdit(SponsorContributionEditorAction.SetBoundary(draft.id, start, false)) }) {
            AppText(if (start) "设为开头" else "设为结尾")
        }
    }
}

private fun sponsorActionTypeLabel(actionType: String): String = when (actionType) {
    SponsorActionType.SKIP -> "跳过"
    SponsorActionType.MUTE -> "静音"
    SponsorActionType.FULL -> "整段标记"
    SponsorActionType.POI -> "定位"
    else -> actionType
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
