package com.android.purebilibili.feature.settings

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.ai.AiImageAttachment
import com.android.purebilibili.core.ai.AiProviderProfileSnapshot
import com.android.purebilibili.core.ai.formatAiModelNativeInlineSummary
import com.android.purebilibili.core.ai.inferAiProviderSlotVendor
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppDialogActionTone
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppLazyColumn
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppPreference
import com.android.purebilibili.core.ui.components.AppPreferenceGroup
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun formatAssistantSessionTime(updatedAtMs: Long, nowMs: Long = System.currentTimeMillis()): String {
    val diff = (nowMs - updatedAtMs).coerceAtLeast(0L)
    return when {
        diff < 60_000L -> "刚刚"
        diff < 3_600_000L -> "${diff / 60_000L} 分钟前"
        diff < 86_400_000L -> "${diff / 3_600_000L} 小时前"
        diff < 172_800_000L -> "昨天"
        else -> SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(updatedAtMs))
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun AssistantHistorySheet(
    sessions: List<AssistantSessionRecord>,
    activeSessionId: String?,
    busy: Boolean,
    onDismiss: () -> Unit,
    onStartNewChat: () -> Unit,
    onOpenSession: (String) -> Unit,
    onRenameSession: (String, String) -> Unit,
    onTogglePinSession: (String) -> Unit,
    onDeleteSession: (String) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var renamingSession by remember { mutableStateOf<AssistantSessionRecord?>(null) }
    val filtered = remember(sessions, query) {
        val q = query.trim()
        if (q.isEmpty()) sessions
        else sessions.filter { s ->
            s.title.contains(q, ignoreCase = true) ||
                s.turns.any { t ->
                    t.question.contains(q, ignoreCase = true) || t.answer.contains(q, ignoreCase = true)
                }
        }
    }

    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        visible = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                AppText(
                    text = "历史对话（${sessions.size}）",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                )
                AppTextButton(
                    enabled = !busy,
                    onClick = onStartNewChat,
                    modifier = Modifier.heightIn(min = 44.dp),
                ) {
                    AppIcon(
                        imageVector = rememberSettingsVector(R.drawable.ph_plus_24, R.drawable.ms_add_24),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    AppText("新对话")
                }
            }
            if (sessions.isNotEmpty()) {
                AppOutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholderText = "搜索历史对话标题或内容…",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (filtered.isEmpty()) {
                AppText(
                    text = if (sessions.isEmpty()) "暂无保存的历史对话；发送提问后会自动按当前账号保存在本机。" else "未找到匹配的历史对话。",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            } else {
                AppLazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                ) {
                    items(filtered, key = { it.id }, contentType = { "session" }) { session ->
                        AssistantHistorySessionCard(
                            session = session,
                            isActive = session.id == activeSessionId,
                            busy = busy,
                            onOpen = { onOpenSession(session.id) },
                            onTogglePin = { onTogglePinSession(session.id) },
                            onRename = { renamingSession = session },
                            onDelete = { onDeleteSession(session.id) },
                        )
                    }
                }
            }
        }
    }

    renamingSession?.let { target ->
        var draftTitle by remember(target.id) { mutableStateOf(target.title) }
        AppAlertDialog(
            onDismissRequest = { renamingSession = null },
            title = { AppText("重命名对话") },
            text = {
                AppOutlinedTextField(
                    value = draftTitle,
                    onValueChange = { draftTitle = it.take(48) },
                    placeholderText = "输入对话标题",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                AppDialogAction(
                    enabled = draftTitle.isNotBlank(),
                    onClick = {
                        onRenameSession(target.id, draftTitle)
                        renamingSession = null
                    },
                ) { AppText("保存") }
            },
            dismissButton = {
                AppDialogAction(onClick = { renamingSession = null }) {
                    AppText(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}

@Composable
private fun AssistantHistorySessionCard(
    session: AssistantSessionRecord,
    isActive: Boolean,
    busy: Boolean,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    val accent = AppContentColors.accent()
    val preview = session.turns.lastOrNull()?.let { last ->
        last.answer.lineSequence().firstOrNull { it.isNotBlank() } ?: last.question
    }.orEmpty()

    Surface(
        onClick = onOpen,
        enabled = !busy,
        shape = RoundedCornerShape(14.dp),
        color = if (isActive) accent.copy(alpha = 0.1f) else AppSurfaceTokens.surfaceContainer(),
        border = BorderStroke(
            width = if (isActive) 1.dp else 0.75.dp,
            color = if (isActive) accent.copy(alpha = 0.45f) else AppSurfaceTokens.outline().copy(alpha = 0.18f),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (session.pinned) {
                    AppIcon(
                        imageVector = rememberSettingsVector(R.drawable.ph_push_pin_fill_24, R.drawable.ms_collections_bookmark_24),
                        contentDescription = "已置顶",
                        tint = accent,
                        modifier = Modifier.size(14.dp),
                    )
                }
                AppText(
                    text = session.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isActive) accent else AppContentColors.primaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                AppText(
                    text = formatAssistantSessionTime(session.updatedAtMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = AppContentColors.secondaryText(),
                    modifier = Modifier.padding(end = 6.dp),
                )
            }
            if (preview.isNotBlank()) {
                AppText(
                    text = preview,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 6.dp),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                AppText(
                    text = "${session.turns.size} 轮对话${if (isActive) " · 当前" else ""}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isActive) accent else AppContentColors.secondaryText(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIconButton(onClick = onTogglePin, enabled = !busy, modifier = Modifier.size(36.dp)) {
                        AppIcon(
                            imageVector = rememberSettingsVector(
                                if (session.pinned) R.drawable.ph_push_pin_fill_24 else R.drawable.ph_push_pin_24,
                                R.drawable.ms_collections_bookmark_24,
                            ),
                            contentDescription = if (session.pinned) "取消置顶" else "置顶",
                            tint = if (session.pinned) accent else AppContentColors.secondaryText(),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    AppIconButton(onClick = onRename, enabled = !busy, modifier = Modifier.size(36.dp)) {
                        AppIcon(
                            imageVector = rememberSettingsVector(R.drawable.ph_pencil_line_24, R.drawable.ms_edit_note_24),
                            contentDescription = "重命名",
                            tint = AppContentColors.secondaryText(),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    AppIconButton(onClick = onDelete, enabled = !busy, modifier = Modifier.size(36.dp)) {
                        AppIcon(
                            imageVector = rememberSettingsVector(R.drawable.ph_trash_24, R.drawable.ms_delete_outline_24),
                            contentDescription = "删除",
                            tint = AppContentColors.error(),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun AssistantRegenerateModelSheet(
    config: SettingsAssistantModelConfig,
    profiles: List<AiProviderProfileSnapshot>,
    fetchedModels: List<String>,
    busy: Boolean,
    onDismiss: () -> Unit,
    onRegenerateWithModel: (String) -> Unit,
    onRegenerateWithProfile: (String) -> Unit,
) {
    val modelCandidates = remember(config.provider, config.model, config.savedModels, fetchedModels) {
        (listOf(config.model) + config.savedModels + fetchedModels + config.provider.recommendedModels)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(12)
    }
    val otherProfiles = remember(profiles, config.activeProfileId) {
        profiles.filter { it.isReady && it.id != config.activeProfileId }
    }

    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        visible = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                AppText(
                    text = "换模型重新回答",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                )
                AppTextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 44.dp)) {
                    AppText(stringResource(R.string.common_cancel))
                }
            }
            AppText(
                text = "当前配置（${config.profileName.ifBlank { config.provider.displayName() }}）可选模型：",
                style = MaterialTheme.typography.labelLarge,
                color = AppContentColors.secondaryText(),
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                modelCandidates.forEach { modelId ->
                    val chipSpec = rememberAiModelNativeSpec(
                        modelId = modelId,
                        provider = config.provider,
                        endpoint = config.endpoint,
                    )
                    AppFilterChip(
                        selected = modelId == config.model,
                        enabled = !busy,
                        onClick = { onRegenerateWithModel(modelId) },
                        leadingIcon = { AiProviderLogoBadge(vendor = chipSpec.vendor, size = 16.dp) },
                        label = {
                            AppText(
                                formatAiModelChipLabel(modelId, chipSpec),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }
            if (otherProfiles.isNotEmpty()) {
                AppText(
                    text = "或切换其他已保存配置对比回答：",
                    style = MaterialTheme.typography.labelLarge,
                    color = AppContentColors.secondaryText(),
                )
                AppPreferenceGroup {
                    otherProfiles.forEach { snap ->
                        val p = snap.profile
                        val vendor = inferAiProviderSlotVendor(p.provider, p.endpoint, p.model)
                        val slotSpec = rememberAiModelNativeSpec(
                            modelId = p.model,
                            provider = p.provider,
                            endpoint = p.endpoint,
                        )
                        val specSummary = remember(slotSpec) {
                            formatAiModelNativeInlineSummary(slotSpec, includeOutput = false, maxFeatureCount = 3)
                        }
                        AppPreference(
                            title = snap.displayName,
                            subtitle = buildString {
                                append(p.apiFormat.shortLabel)
                                append(" · ")
                                append(p.model)
                                if (specSummary.isNotEmpty()) append(" · ").append(specSummary)
                            },
                            leadingContent = { AiProviderLogoBadge(vendor = vendor, size = 24.dp) },
                            showChevron = false,
                            onClick = if (busy) null else {
                                { onRegenerateWithProfile(snap.id) }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun AssistantImagePreviewDialog(
    attachment: AiImageAttachment,
    index: Int,
    canRemove: Boolean,
    onDismiss: () -> Unit,
    onRemove: () -> Unit,
) {
    val bitmap = remember(attachment.base64Data) {
        runCatching {
            val bytes = Base64.decode(attachment.base64Data, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }
    val sizeKb = (attachment.byteSize / 1024).coerceAtLeast(1)
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            AppText("已附带图片 ${index + 1}（${attachment.width}×${attachment.height} · ${sizeKb} KB）")
        },
        text = {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "图片预览 ${index + 1}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .clip(RoundedCornerShape(12.dp)),
                )
            } else {
                AppText("无法预览该图片", color = AppContentColors.secondaryText())
            }
        },
        confirmButton = {
            AppDialogAction(onClick = onDismiss) { AppText("关闭") }
        },
        dismissButton = {
            if (canRemove) {
                AppDialogAction(
                    tone = AppDialogActionTone.DESTRUCTIVE,
                    onClick = {
                        onRemove()
                        onDismiss()
                    },
                ) { AppText("移除图片") }
            }
        },
    )
}
