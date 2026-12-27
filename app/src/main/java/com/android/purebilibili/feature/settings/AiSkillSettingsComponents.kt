package com.android.purebilibili.feature.settings

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ai.AiModelProvider
import com.android.purebilibili.core.ai.AiReasoningEffort
import com.android.purebilibili.core.ai.AiSkill
import com.android.purebilibili.core.ai.AiSkillStore
import com.android.purebilibili.core.ai.AiTemperaturePreset
import com.android.purebilibili.core.ai.resolveAiReasoningControlProfile
import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppDialogActionTone
import com.android.purebilibili.core.ui.components.AppAdaptiveSwitch
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppPreferenceGroup
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AssistantModelCapabilitiesSection(
    model: String,
    endpoint: String,
    reasoningEffort: AiReasoningEffort,
    temperaturePreset: AiTemperaturePreset,
    busy: Boolean,
    provider: AiModelProvider = AiModelProvider.forEndpoint(endpoint),
    onChangePrefs: (AiReasoningEffort, AiTemperaturePreset) -> Unit,
) {
    val nativeSpec = rememberAiModelNativeSpec(
        modelId = model,
        provider = provider,
        endpoint = endpoint,
    )
    val reasoningProfile = remember(provider, endpoint, model) {
        resolveAiReasoningControlProfile(provider, endpoint, model)
    }
    AppPreferenceGroup {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AppText("模型原生规格与生成参数", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
            if (model.isNotBlank()) {
                AiModelNativeSpecCard(spec = nativeSpec)
            }
            AppText("思考强度控制", style = MaterialTheme.typography.labelLarge, color = AppContentColors.secondaryText())
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                reasoningProfile.supportedEfforts.forEach { option ->
                    AppFilterChip(
                        selected = reasoningEffort == option,
                        enabled = !busy,
                        onClick = { if (reasoningEffort != option) onChangePrefs(option, temperaturePreset) },
                        label = { AppText(option.label, maxLines = 1) },
                    )
                }
            }
            AppText(
                text = reasoningProfile.officialParamSummary,
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
            )
            AppText("回复创意度（Temperature）", style = MaterialTheme.typography.labelLarge, color = AppContentColors.secondaryText())
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AiTemperaturePreset.entries.forEach { option ->
                    AppFilterChip(
                        selected = temperaturePreset == option,
                        enabled = !busy,
                        onClick = { if (temperaturePreset != option) onChangePrefs(reasoningEffort, option) },
                        label = { AppText(option.label, maxLines = 1) },
                    )
                }
            }
            AppText(
                text = "设为「模型默认」时不附带额外参数，确保所有推理模型与兼容接口稳定响应。",
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
            )
        }
    }
}

@Composable
internal fun AssistantSkillsManagerSection(
    app: Application,
    identity: AccountSessionIdentity,
    busy: Boolean,
    onFeedback: (String, Boolean) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val skillStore = remember(identity) { AiSkillStore(identity) }
    var skills by remember(identity) { mutableStateOf<List<AiSkill>>(emptyList()) }
    var showImportDialog by remember { mutableStateOf(false) }
    var editingSkill by remember { mutableStateOf<AiSkill?>(null) }
    var deleteCandidate by remember { mutableStateOf<AiSkill?>(null) }

    LaunchedEffect(app, identity) {
        try {
            AiSkillStore.skillsFlow(app).collect { list -> skills = list }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            Unit
        }
    }

    val enabledCount = skills.count { it.enabled }
    AppPreferenceGroup {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    AppText(
                        text = "Skills 技能（$enabledCount/${skills.size} 已启用）",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    )
                    AppText(
                        text = "按需渐进加载，省 Token；支持内置场景与粘贴导入标准 SKILL.md",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
                AppTextButton(
                    enabled = !busy,
                    onClick = {
                        editingSkill = null
                        showImportDialog = true
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp),
                ) {
                    AppText("+ 导入/新建")
                }
            }

            skills.forEach { skill ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        val tag = if (skill.isBuiltin) "内置" else "自定义"
                        AppText(
                            text = "${skill.name} · $tag",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        AppText(
                            text = skill.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText(),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (!skill.isBuiltin) {
                        AppTextButton(
                            enabled = !busy,
                            onClick = { deleteCandidate = skill },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                            modifier = Modifier.heightIn(min = 36.dp),
                        ) {
                            AppText("删除", color = AppContentColors.error())
                        }
                    }
                    AppAdaptiveSwitch(
                        checked = skill.enabled,
                        enabled = !busy,
                        onCheckedChange = { checked ->
                            scope.launch {
                                try {
                                    skillStore.toggleSkill(app, skill.id, checked)
                                } catch (cancel: CancellationException) {
                                    throw cancel
                                } catch (err: Exception) {
                                    onFeedback(err.message ?: "更新 Skill 状态失败", false)
                                }
                            }
                        },
                    )
                }
            }
        }
    }

    if (showImportDialog) {
        AiSkillMarkdownEditorDialog(
            initialSkill = editingSkill,
            onDismiss = { showImportDialog = false },
            onSaveMarkdown = { raw ->
                scope.launch {
                    try {
                        val saved = skillStore.importSkillMarkdown(app, raw)
                        showImportDialog = false
                        onFeedback("已保存 Skill「${saved.name}」", true)
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (err: Exception) {
                        onFeedback(err.message ?: "导入 Skill 失败", false)
                    }
                }
            },
        )
    }

    deleteCandidate?.let { target ->
        AppAlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { AppText("删除自定义 Skill") },
            text = { AppText("确认删除「${target.name}」？此操作不会影响模型配置或内置 Skill。") },
            confirmButton = {
                AppDialogAction(
                    tone = AppDialogActionTone.DESTRUCTIVE,
                    onClick = {
                        deleteCandidate = null
                        scope.launch {
                            try {
                                skillStore.deleteCustomSkill(app, target.id)
                                onFeedback("已删除 Skill「${target.name}」", true)
                            } catch (cancel: CancellationException) {
                                throw cancel
                            } catch (err: Exception) {
                                onFeedback(err.message ?: "删除失败", false)
                            }
                        }
                    },
                ) { AppText("删除") }
            },
            dismissButton = {
                AppDialogAction(onClick = { deleteCandidate = null }) { AppText("取消") }
            },
        )
    }
}

@Composable
private fun AiSkillMarkdownEditorDialog(
    initialSkill: AiSkill?,
    onDismiss: () -> Unit,
    onSaveMarkdown: (String) -> Unit,
) {
    val template = remember {
        """
        ---
        name: 视频学习笔记专家
        description: 当用户发来教学视频字幕或截图希望提炼知识点与复习题时使用
        triggers: 学习, 复习, 考点, 提炼
        ---
        请先提炼 3-5 条核心结论，再按时间点列出关键概念，最后给出 2 道自测问题帮助巩固记忆。
        """.trimIndent()
    }
    var rawText by remember(initialSkill) {
        mutableStateOf(
            if (initialSkill == null) "" else buildString {
                append("---\nname: ").append(initialSkill.name).append('\n')
                append("description: ").append(initialSkill.description).append('\n')
                append("---\n").append(initialSkill.instructions)
            }
        )
    }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText("导入 SKILL.md / 新建技能") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppText(
                    text = "支持标准 SKILL.md（含 YAML frontmatter）或直接写 `# 标题` + 正文。仅作为指令模板，不执行代码。",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
                AppOutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it.take(4500) },
                    placeholderText = template,
                    minLines = 6,
                    maxLines = 12,
                    modifier = Modifier.fillMaxWidth(),
                )
                AppTextButton(
                    onClick = { rawText = template },
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                    modifier = Modifier.heightIn(min = 36.dp),
                ) {
                    AppText("填入示例模板")
                }
            }
        },
        confirmButton = {
            AppDialogAction(
                enabled = rawText.isNotBlank(),
                onClick = { onSaveMarkdown(rawText) },
            ) { AppText("保存 Skill") }
        },
        dismissButton = {
            AppDialogAction(onClick = onDismiss) { AppText("取消") }
        },
    )
}
