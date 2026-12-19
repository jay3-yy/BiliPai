@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.android.purebilibili.feature.plugin.bpx

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.plugin.bpx.BpxCompatibility
import com.android.purebilibili.core.plugin.bpx.BpxOfflineCodec
import com.android.purebilibili.core.plugin.bpx.BpxPreviewPackage
import com.android.purebilibili.core.plugin.bpx.BpxRegistryExtensionEntry
import com.android.purebilibili.core.plugin.bpx.BpxRegistryManager
import com.android.purebilibili.core.plugin.bpx.InstalledBpxRecord
import com.android.purebilibili.core.plugin.bpx.LoadedBpxRegistry
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppAdaptiveSwitch
import com.android.purebilibili.core.ui.components.AppCompactInputField
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppPreferenceDivider
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.AppTextField
import com.android.purebilibili.feature.settings.rememberSettingsVector

private val SLOT_FILTER_OPTIONS = listOf(
    "" to "全部",
    "detail.companion" to "详情伴侣",
    "action.menu" to "快捷菜单",
    "player.track" to "播放器轨道",
    "player.control" to "播放控制",
    "home.lens" to "推荐重排",
    "channel.feed" to "独立频道",
    "search.source" to "聚合搜索",
    "community.craft" to "评论增强",
    "comment.composer" to "评论扩展键盘",
    "feed.pipe" to "内容过滤",
    "theme.skin" to "界面主题",
)

private val SLOT_LABELS = SLOT_FILTER_OPTIONS.toMap()

private fun formatSlotLabels(slots: List<String>): String =
    slots.distinct().joinToString(" · ") { slot -> SLOT_LABELS[slot] ?: slot }

/**
 * 扩展安全模式横幅（当存在连续异常触发熔断自动禁用的扩展时，清晰点名并提供直达诊断入口）。
 */
@Composable
fun BpxSafeModeBanner(
    trippedExtensions: List<InstalledBpxRecord>,
    onInspectExtension: (InstalledBpxRecord) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (trippedExtensions.isEmpty()) return
    val first = trippedExtensions.first()
    AppSurface(
        shape = AppShapes.container(ContainerLevel.Card),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                AppText(
                    text = "已自动停用 ${trippedExtensions.size} 个异常扩展",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
                AppText(
                    text = trippedExtensions.joinToString("、") { it.manifest.name } +
                        (first.lastError?.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.9f),
                )
            }
            AppTextButton(onClick = { onInspectExtension(first) }) {
                AppText("查看日志", color = MaterialTheme.colorScheme.onErrorContainer, maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
fun BpxInstalledExtensionsCard(
    extensions: List<InstalledBpxRecord>,
    onToggleEnabled: (InstalledBpxRecord, Boolean) -> Unit,
    onOpenSettings: (InstalledBpxRecord) -> Unit,
    onInspectSource: (InstalledBpxRecord) -> Unit,
    onOpenDiagnostics: (InstalledBpxRecord) -> Unit,
    onUninstall: (InstalledBpxRecord) -> Unit,
    onOpenChannel: ((InstalledBpxRecord) -> Unit)? = null,
    onOpenSearch: ((InstalledBpxRecord) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    AppSurface(
        modifier = modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(AppShapes.container(ContainerLevel.Card)),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
    ) {
        Column {
            extensions.forEachIndexed { index, record ->
                BpxInstalledExtensionRow(
                    record = record,
                    onToggleEnabled = { onToggleEnabled(record, it) },
                    onOpenSettings = { onOpenSettings(record) },
                    onInspectSource = { onInspectSource(record) },
                    onOpenDiagnostics = { onOpenDiagnostics(record) },
                    onUninstall = { onUninstall(record) },
                    onOpenChannel = onOpenChannel?.let { cb -> { cb(record) } },
                    onOpenSearch = onOpenSearch?.let { cb -> { cb(record) } },
                )
                if (index < extensions.lastIndex) {
                    AppPreferenceDivider()
                }
            }
        }
    }
}

@Composable
private fun BpxCompactBadge(
    text: String,
    containerColor: Color,
    contentColor: Color,
) {
    AppSurface(
        shape = RoundedCornerShape(999.dp),
        color = containerColor,
    ) {
        AppText(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun BpxInstalledExtensionRow(
    record: InstalledBpxRecord,
    onToggleEnabled: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onInspectSource: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onUninstall: () -> Unit,
    onOpenChannel: (() -> Unit)? = null,
    onOpenSearch: (() -> Unit)? = null,
) {
    val slotSummary = remember(record.manifest.mounts) {
        formatSlotLabels(record.manifest.mounts.map { it.slot })
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AppText(
                    text = record.manifest.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = AppContentColors.primaryText(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    BpxCompactBadge(
                        text = "v${record.manifest.version}",
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = AppContentColors.secondaryText(),
                    )
                    BpxCompactBadge(
                        text = if (record.format == "js") "QuickJS" else "JSON",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    if (record.isTripped) {
                        BpxCompactBadge(
                            text = "已熔断",
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
                AppText(
                    text = "${record.manifest.author.name} · $slotSummary",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            AppAdaptiveSwitch(
                checked = record.enabled,
                onCheckedChange = onToggleEnabled,
            )
        }

        AppPreferenceDivider()

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (record.enabled && onOpenChannel != null && record.manifest.mounts.any { it.slot == "channel.feed" }) {
                BpxActionPillButton(
                    label = "浏览频道",
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = onOpenChannel,
                )
            }
            if (record.enabled && onOpenSearch != null && record.manifest.mounts.any { it.slot == "search.source" }) {
                BpxActionPillButton(
                    label = "试搜",
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = onOpenSearch,
                )
            }
            if (record.manifest.settings.isNotEmpty()) {
                BpxActionPillButton(
                    label = "配置",
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = onOpenSettings,
                )
            }
            BpxActionPillButton(
                label = "源码",
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = AppContentColors.primaryText(),
                onClick = onInspectSource,
            )
            val hasDiagnosticIssue = record.isTripped || !record.lastError.isNullOrBlank()
            BpxActionPillButton(
                label = if (hasDiagnosticIssue) "诊断 (!)" else "日志",
                containerColor = if (hasDiagnosticIssue) {
                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                contentColor = if (hasDiagnosticIssue) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    AppContentColors.primaryText()
                },
                onClick = onOpenDiagnostics,
            )
            BpxActionPillButton(
                label = "卸载",
                containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                contentColor = AppContentColors.error(),
                onClick = onUninstall,
            )
        }
    }
}

@Composable
private fun BpxActionPillButton(
    label: String,
    containerColor: Color,
    contentColor: Color,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    AppSurface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(999.dp),
        color = containerColor,
    ) {
        AppText(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = if (enabled) contentColor else contentColor.copy(alpha = 0.45f),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Composable
fun BpxRegistryCatalogSection(
    registries: List<LoadedBpxRegistry>,
    installedById: Map<String, InstalledBpxRecord>,
    downloadingExtensionId: String?,
    onDownloadEntry: (LoadedBpxRegistry, BpxRegistryExtensionEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedSlot by remember { mutableStateOf("") }

    Column(
        modifier = modifier.padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AppCompactInputField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            singleLine = true,
            height = 42.dp,
            placeholder = "搜索扩展名称、作者或描述…",
            leadingIcon = {
                AppIcon(
                    imageVector = rememberSettingsVector(R.drawable.ph_magnifying_glass_24, R.drawable.ms_search_24),
                    contentDescription = null,
                    tint = AppContentColors.secondaryText(),
                    modifier = Modifier.size(18.dp),
                )
            },
            trailingIcon = if (searchQuery.isNotEmpty()) {
                {
                    AppIconButton(
                        onClick = { searchQuery = "" },
                        modifier = Modifier.size(28.dp),
                    ) {
                        AppIcon(
                            imageVector = rememberSettingsVector(R.drawable.ph_x_24, R.drawable.ms_close_24),
                            contentDescription = "清除搜索",
                            tint = AppContentColors.secondaryText(),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            } else {
                null
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(
                items = SLOT_FILTER_OPTIONS,
                key = { it.first },
            ) { (slotId, label) ->
                val active = selectedSlot == slotId
                AppSurface(
                    onClick = { selectedSlot = slotId },
                    shape = RoundedCornerShape(999.dp),
                    color = if (active) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                ) {
                    AppText(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (active) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            AppContentColors.secondaryText()
                        },
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
            }
        }

        registries.forEach { loaded ->
            BpxSingleRegistryCard(
                loaded = loaded,
                searchQuery = searchQuery,
                selectedSlot = selectedSlot,
                installedById = installedById,
                downloadingExtensionId = downloadingExtensionId,
                onDownloadEntry = { entry -> onDownloadEntry(loaded, entry) },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}

@Composable
private fun BpxSingleRegistryCard(
    loaded: LoadedBpxRegistry,
    searchQuery: String,
    selectedSlot: String,
    installedById: Map<String, InstalledBpxRecord>,
    downloadingExtensionId: String?,
    onDownloadEntry: (BpxRegistryExtensionEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val q = searchQuery.trim()
    val filteredEntries = remember(loaded.manifest, q, selectedSlot) {
        val revoked = loaded.manifest?.revokedIds.orEmpty().toSet()
        loaded.manifest?.extensions.orEmpty().filter { entry ->
            if (entry.id in revoked) return@filter false
            val slotMatch = selectedSlot.isEmpty() || selectedSlot in entry.slots
            val queryMatch = q.isEmpty() ||
                entry.name.contains(q, ignoreCase = true) ||
                entry.description.contains(q, ignoreCase = true) ||
                entry.authorName.contains(q, ignoreCase = true) ||
                entry.id.contains(q, ignoreCase = true)
            slotMatch && queryMatch
        }
    }

    AppSurface(
        modifier = modifier
            .fillMaxWidth()
            .clip(AppShapes.container(ContainerLevel.Card)),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
    ) {
        Column(modifier = Modifier.padding(vertical = 10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppText(
                    text = loaded.manifest?.name ?: loaded.sourceUrl,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = AppContentColors.primaryText(),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                BpxCompactBadge(
                    text = if (loaded.isOfficial) "官方源" else "社区源",
                    containerColor = if (loaded.isOfficial) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    contentColor = if (loaded.isOfficial) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                )
            }

            if (loaded.error != null) {
                AppText(
                    text = "加载失败：${loaded.error}",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.error(),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
            } else if (filteredEntries.isEmpty()) {
                AppText(
                    text = "当前筛选条件下没有匹配的扩展",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
            } else {
                filteredEntries.forEachIndexed { idx, entry ->
                    BpxRegistryEntryRow(
                        entry = entry,
                        installed = installedById[entry.id],
                        isFetching = downloadingExtensionId == entry.id,
                        onDownload = { onDownloadEntry(entry) },
                    )
                    if (idx < filteredEntries.lastIndex) {
                        AppPreferenceDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun BpxRegistryEntryRow(
    entry: BpxRegistryExtensionEntry,
    installed: InstalledBpxRecord?,
    isFetching: Boolean,
    onDownload: () -> Unit,
) {
    val blocked = BpxCompatibility.reason(entry)
    val hasUpdate = blocked == null && BpxRegistryManager.hasNewerVersion(entry.version, installed?.manifest?.version)
    val slotLabels = remember(entry.slots) { formatSlotLabels(entry.slots) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AppText(
                    text = entry.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = AppContentColors.primaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (hasUpdate && installed != null) {
                    BpxCompactBadge(
                        text = "v${installed.manifest.version} → v${entry.version}",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                } else {
                    AppText(
                        text = "v${entry.version}",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            if (blocked != null) {
                AppText(text = blocked, style = MaterialTheme.typography.bodySmall, color = AppContentColors.primaryText())
            } else if (entry.description.isNotBlank()) {
                AppText(
                    text = entry.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            AppText(
                text = slotLabels,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        BpxActionPillButton(
            label = when {
                blocked != null -> "不兼容"
                isFetching -> "拉取中…"
                hasUpdate -> "更新"
                installed != null -> "重装"
                else -> "获取"
            },
            containerColor = if (installed == null || hasUpdate) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            contentColor = if (installed == null || hasUpdate) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                AppContentColors.primaryText()
            },
            enabled = blocked == null && !isFetching,
            onClick = onDownload,
        )
    }
}

/**
 * 粘贴 `.bpx.js` / `.bpx.json` 源码或 `bilipai://ext/preview` 链接的静态解析弹窗。
 * 适用于 Release 包上的社区扩展测试、AI 生成代码直装及离线预览链接导入。
 */
@Composable
fun BpxPasteImportDialog(
    onDismiss: () -> Unit,
    onPreviewParsed: (BpxPreviewPackage) -> Unit,
) {
    val context = LocalContext.current
    var rawInput by remember { mutableStateOf("") }
    var parseError by remember { mutableStateOf<String?>(null) }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText("粘贴源码或预览链接") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AppText(
                    text = "支持直接粘贴 .bpx.js / .bpx.json 源码（含 AI 代码块）或 bilipai://ext/preview 链接，仅静态校验不执行脚本。",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    AppTextButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val clipText = clipboard?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                            if (clipText.isBlank()) {
                                parseError = "剪贴板为空"
                            } else {
                                rawInput = clipText
                                parseError = null
                            }
                        }
                    ) {
                        AppText("读取剪贴板")
                    }
                }
                AppTextField(
                    value = rawInput,
                    onValueChange = {
                        rawInput = it
                        parseError = null
                    },
                    placeholder = "粘贴 globalThis.BPX = { ... }、JSON 或 bilipai://ext/preview?...",
                    singleLine = false,
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 104.dp),
                )
                parseError?.let { err ->
                    AppText(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.error(),
                    )
                }
            }
        },
        confirmButton = {
            AppDialogAction(
                onClick = {
                    BpxOfflineCodec.parseBpxPasteInput(rawInput)
                        .onSuccess { preview ->
                            onDismiss()
                            onPreviewParsed(preview)
                        }
                        .onFailure { err ->
                            parseError = err.message ?: "无法解析扩展内容"
                        }
                },
                enabled = rawInput.isNotBlank(),
            ) {
                AppText("解析并审查")
            }
        },
        dismissButton = {
            AppDialogAction(onClick = onDismiss) {
                AppText("取消")
            }
        },
    )
}
