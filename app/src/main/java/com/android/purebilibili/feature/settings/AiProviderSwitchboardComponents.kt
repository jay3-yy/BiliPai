package com.android.purebilibili.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ai.AiModelProvider
import com.android.purebilibili.core.ai.AiProfileLatencySortKey
import com.android.purebilibili.core.ai.AiProfileSortMode
import com.android.purebilibili.core.ai.AiProviderProfileSnapshot
import com.android.purebilibili.core.ai.AiSceneId
import com.android.purebilibili.core.ai.formatAiModelNativeInlineSummary
import com.android.purebilibili.core.ai.inferAiProviderSlotVendor
import com.android.purebilibili.core.ai.isLocalAiHttpEndpoint
import com.android.purebilibili.core.ai.isPrivateLanHttpEndpoint
import com.android.purebilibili.core.ai.sortAiProviderProfiles
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppContentCard
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppPreferenceGroup
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.transition.sharedCardContainerBounds
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

internal sealed interface AiProviderLatencyState {
    data object Idle : AiProviderLatencyState
    data object Testing : AiProviderLatencyState
    data class Success(val latencyMs: Long) : AiProviderLatencyState
    data class Failed(@StringRes val messageRes: Int) : AiProviderLatencyState
}

internal fun AiProviderLatencyState.toSortKey(): AiProfileLatencySortKey = when (this) {
    is AiProviderLatencyState.Success -> AiProfileLatencySortKey(successLatencyMs = latencyMs)
    is AiProviderLatencyState.Failed -> AiProfileLatencySortKey(failed = true)
    AiProviderLatencyState.Idle, AiProviderLatencyState.Testing -> AiProfileLatencySortKey()
}

private fun AiSceneId.shortTag(): String = when (this) {
    AiSceneId.SETTINGS_ASSISTANT -> "设置助手"
    AiSceneId.VIDEO_COMPANION -> "视频伴读"
    AiSceneId.BPX_MANAGED_AI -> "托管摘要"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AiProfileSwitchboardSection(
    profiles: List<AiProviderProfileSnapshot>,
    sceneBindings: Map<AiSceneId, String>,
    editingProfileId: String,
    latencyByProfileId: Map<String, AiProviderLatencyState>,
    sortMode: AiProfileSortMode,
    batchTesting: Boolean,
    batchTestDone: Int,
    batchTestTotal: Int,
    busy: Boolean,
    onSortModeChange: (AiProfileSortMode) -> Unit,
    onBatchTestToggle: () -> Unit,
    onQuickSwitch: (AiProviderProfileSnapshot) -> Unit,
    onTestProfile: (AiProviderProfileSnapshot) -> Unit,
    onEditProfile: (AiProviderProfileSnapshot) -> Unit,
    onMoveProfile: (AiProviderProfileSnapshot, Int) -> Unit,
    onDuplicateProfile: (AiProviderProfileSnapshot) -> Unit,
    onExportProfile: (AiProviderProfileSnapshot) -> Unit,
    onDeleteProfile: (AiProviderProfileSnapshot) -> Unit,
    onOpenImport: () -> Unit,
    onOpenPresetPicker: () -> Unit,
    onExportAll: () -> Unit,
) {
    val readyCount = remember(profiles) { profiles.count { it.isReady } }
    val displayedProfiles = remember(profiles, sortMode, latencyByProfileId) {
        val sortKeys = latencyByProfileId.mapValues { (_, st) -> st.toSortKey() }
        sortAiProviderProfiles(profiles, sortMode, sortKeys)
    }
    val scenesByProfileId = remember(sceneBindings) {
        buildMap<String, MutableList<AiSceneId>> {
            for ((scene, profileId) in sceneBindings) {
                getOrPut(profileId) { mutableListOf() }.add(scene)
            }
        }
    }

    AppPreferenceGroup {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                AppText(
                    text = if (profiles.isEmpty()) "模型与服务商配置" else "已保存配置（${profiles.size}）",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                )
                if (profiles.isNotEmpty()) {
                    AppTextButton(
                        enabled = !busy,
                        onClick = onExportAll,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 36.dp),
                    ) {
                        AppText("导出全部")
                    }
                }
            }

            if (profiles.size >= 2) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (readyCount >= 2) {
                        AppOutlinedButton(
                            enabled = !busy || batchTesting,
                            onClick = onBatchTestToggle,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.heightIn(min = 34.dp),
                        ) {
                            AppText(
                                text = if (batchTesting) "停止测速（$batchTestDone/$batchTestTotal）" else "批量并发测速",
                                maxLines = 1,
                            )
                        }
                    }
                    AiProfileSortMode.entries.forEach { mode ->
                        AppFilterChip(
                            selected = sortMode == mode,
                            enabled = !busy,
                            onClick = { onSortModeChange(mode) },
                            label = { AppText(mode.label, maxLines = 1) },
                        )
                    }
                }
            }

            if (profiles.isEmpty()) {
                AppContentCard(
                    contentPadding = PaddingValues(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppText(
                            text = "尚未配置可用模型",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        )
                        AppText(
                            text = "支持一键导入 Magpie（magpie:// / usemagpie.ai）、CC Switch（ccswitch://）、Claude Code JSON、Codex TOML、.env 或本地配置文件，也可直接新建任意中转/官方/局域网模型配置。",
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AppButton(
                                enabled = !busy,
                                onClick = onOpenImport,
                                modifier = Modifier.weight(1f).heightIn(min = 42.dp),
                            ) {
                                AppText("智能导入", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            AppOutlinedButton(
                                enabled = !busy,
                                onClick = onOpenPresetPicker,
                                modifier = sharedCardContainerBounds(
                                    modifier = Modifier.weight(1f).heightIn(min = 42.dp),
                                    key = AI_SETTINGS_SHARED_KEY_BOTTOM_ADD,
                                ),
                            ) {
                                AppText("新建配置", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            } else {
                val showManualReorder = sortMode == AiProfileSortMode.MANUAL && profiles.size >= 2
                displayedProfiles.forEach { snapshot ->
                    val rawIndex = profiles.indexOfFirst { it.id == snapshot.id }
                    AiProfileSwitchboardCard(
                        snapshot = snapshot,
                        boundScenes = scenesByProfileId[snapshot.id].orEmpty(),
                        isEditing = snapshot.id == editingProfileId,
                        latencyState = latencyByProfileId[snapshot.id] ?: AiProviderLatencyState.Idle,
                        canMoveUp = showManualReorder && rawIndex > 0,
                        canMoveDown = showManualReorder && rawIndex in 0 until profiles.lastIndex,
                        busy = busy,
                        onQuickSwitch = { onQuickSwitch(snapshot) },
                        onTest = { onTestProfile(snapshot) },
                        onEdit = { onEditProfile(snapshot) },
                        onMoveUp = { onMoveProfile(snapshot, -1) },
                        onMoveDown = { onMoveProfile(snapshot, +1) },
                        onDuplicate = { onDuplicateProfile(snapshot) },
                        onExport = { onExportProfile(snapshot) },
                        onDelete = { onDeleteProfile(snapshot) },
                        modifier = sharedCardContainerBounds(
                            modifier = Modifier.fillMaxWidth(),
                            key = aiProfileCardSharedKey(snapshot.id),
                        ),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppButton(
                        enabled = !busy,
                        onClick = onOpenPresetPicker,
                        modifier = sharedCardContainerBounds(
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                            key = AI_SETTINGS_SHARED_KEY_BOTTOM_ADD,
                        ),
                    ) {
                        AppText("+ 新建配置", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    AppOutlinedButton(
                        enabled = !busy,
                        onClick = onOpenImport,
                        modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                    ) {
                        AppText("导入配置", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiProfileSwitchboardCard(
    snapshot: AiProviderProfileSnapshot,
    boundScenes: List<AiSceneId>,
    isEditing: Boolean,
    latencyState: AiProviderLatencyState,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    busy: Boolean,
    onQuickSwitch: () -> Unit,
    onTest: () -> Unit,
    onEdit: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDuplicate: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val profile = snapshot.profile
    val vendor = remember(profile.provider, profile.endpoint, profile.model) {
        inferAiProviderSlotVendor(profile.provider, profile.endpoint, profile.model)
    }
    val hostSummary = remember(profile.endpoint, snapshot.isCustomEndpoint, profile.fallbackEndpoints) {
        val host = profile.endpoint.toHttpUrlOrNull()?.host.orEmpty()
        val base = when {
            isPrivateLanHttpEndpoint(profile.endpoint) -> "局域网 · $host"
            isLocalAiHttpEndpoint(profile.endpoint) -> "本地 · $host"
            snapshot.isCustomEndpoint -> "中转 · $host"
            profile.provider == AiModelProvider.CUSTOM -> "自定义 · $host"
            else -> "官方 · $host"
        }
        if (profile.fallbackEndpoints.isNotEmpty()) {
            "$base · +${profile.fallbackEndpoints.size} 备用"
        } else {
            base
        }
    }
    val nativeSpec = rememberAiModelNativeSpec(
        modelId = profile.model,
        provider = profile.provider,
        endpoint = profile.endpoint,
    )
    val nativeSummary = remember(nativeSpec) {
        formatAiModelNativeInlineSummary(nativeSpec, includeOutput = true, maxFeatureCount = 3)
    }
    val extraModelCount = (profile.savedModels.distinct().size - 1).coerceAtLeast(0)

    AppContentCard(
        contentPadding = PaddingValues(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = !busy, onClick = onEdit),
        containerColor = if (snapshot.isActive) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AiProviderLogoBadge(vendor = vendor, size = 32.dp)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppText(
                            text = snapshot.displayName,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = AppSurfaceTokens.surfaceContainerHigh(),
                            border = BorderStroke(0.5.dp, AppSurfaceTokens.outline().copy(alpha = 0.25f)),
                        ) {
                            AppText(
                                text = profile.apiFormat.shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = AppContentColors.secondaryText(),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                        if (snapshot.isActive) {
                            AppText(
                                text = "全局默认",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = AppContentColors.accent(),
                            )
                        } else if (isEditing) {
                            AppText(
                                text = "编辑中",
                                style = MaterialTheme.typography.labelSmall,
                                color = AppContentColors.secondaryText(),
                            )
                        }
                    }
                    if (boundScenes.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            boundScenes.forEach { scene ->
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = AppContentColors.accent().copy(alpha = 0.12f),
                                ) {
                                    AppText(
                                        text = "已绑·${scene.shortTag()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AppContentColors.accent(),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                    )
                                }
                            }
                        }
                    }
                    AppText(
                        text = buildString {
                            append(profile.model.ifBlank { "未填写模型" })
                            if (extraModelCount > 0) append(" · +$extraModelCount 备选")
                            if (!snapshot.isReady) append(" · 待填密钥")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (snapshot.isReady) AppContentColors.primaryText() else AppContentColors.error(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (nativeSummary.isNotEmpty()) {
                        AppText(
                            text = nativeSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = AppContentColors.accent(),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val latencyText = when (latencyState) {
                        AiProviderLatencyState.Idle -> null
                        AiProviderLatencyState.Testing -> "测速中…"
                        is AiProviderLatencyState.Success -> "${latencyState.latencyMs} ms"
                        is AiProviderLatencyState.Failed -> stringResource(latencyState.messageRes)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppText(
                            text = hostSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = AppContentColors.secondaryText(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (latencyText != null) {
                            AppText(
                                text = "· $latencyText",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = when (latencyState) {
                                    is AiProviderLatencyState.Success -> AppContentColors.accent()
                                    is AiProviderLatencyState.Failed -> AppContentColors.error()
                                    else -> AppContentColors.secondaryText()
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (profile.notes.isNotBlank()) {
                        AppText(
                            text = profile.notes,
                            style = MaterialTheme.typography.labelSmall,
                            color = AppContentColors.secondaryText(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (!snapshot.isActive && snapshot.isReady) {
                    AppButton(
                        enabled = !busy,
                        onClick = onQuickSwitch,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 34.dp),
                    ) {
                        AppText("设为默认", maxLines = 1)
                    }
                }
                if (snapshot.isReady) {
                    AppOutlinedButton(
                        enabled = !busy && latencyState !is AiProviderLatencyState.Testing,
                        onClick = onTest,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 34.dp),
                    ) {
                        AppText(
                            if (latencyState is AiProviderLatencyState.Testing) "测速中…" else "测速",
                            maxLines = 1,
                        )
                    }
                }
                AppTextButton(
                    enabled = !busy,
                    onClick = onEdit,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 34.dp),
                ) {
                    AppText(if (isEditing) "编辑中" else "编辑", maxLines = 1)
                }
                if (canMoveUp) {
                    AppTextButton(
                        enabled = !busy,
                        onClick = onMoveUp,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 34.dp),
                    ) {
                        AppText("上移", maxLines = 1)
                    }
                }
                if (canMoveDown) {
                    AppTextButton(
                        enabled = !busy,
                        onClick = onMoveDown,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 34.dp),
                    ) {
                        AppText("下移", maxLines = 1)
                    }
                }
                AppTextButton(
                    enabled = !busy,
                    onClick = onDuplicate,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 34.dp),
                ) {
                    AppText("复制", maxLines = 1)
                }
                AppTextButton(
                    enabled = !busy,
                    onClick = onExport,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 34.dp),
                ) {
                    AppText("导出", maxLines = 1)
                }
                AppTextButton(
                    enabled = !busy,
                    onClick = onDelete,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 34.dp),
                ) {
                    AppText("删除", color = AppContentColors.error(), maxLines = 1)
                }
            }
        }
    }
}
