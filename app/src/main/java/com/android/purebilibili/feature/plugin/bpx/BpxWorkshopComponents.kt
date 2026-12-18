@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.android.purebilibili.feature.plugin.bpx

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.plugin.bpx.BpxRegistryExtensionEntry
import com.android.purebilibili.core.plugin.bpx.BpxRegistryManager
import com.android.purebilibili.core.plugin.bpx.InstalledBpxRecord
import com.android.purebilibili.core.plugin.bpx.LoadedBpxRegistry
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppAdaptiveSwitch
import com.android.purebilibili.core.ui.components.AppPreferenceDivider
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.AppTextField

private val SLOT_FILTER_OPTIONS = listOf(
    "" to "全部",
    "detail.companion" to "详情伴侣",
    "action.menu" to "快捷菜单",
    "player.track" to "播放器轨道",
    "home.lens" to "首页透镜",
    "community.craft" to "评论净化",
    "feed.pipe" to "内容管线",
    "theme.skin" to "光学主题",
)

/**
 * 扩展安全模式横幅（借鉴 NagramXF SafeMode 横幅）：
 * 当存在连续异常触发熔断自动禁用的扩展时，清晰点名并提供一键直达诊断面板。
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
                AppText("查看日志", color = MaterialTheme.colorScheme.onErrorContainer)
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
    modifier: Modifier = Modifier,
) {
    AppSurface(
        modifier = modifier
            .padding(horizontal = 16.dp, vertical = 10.dp)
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
                )
                if (index < extensions.lastIndex) {
                    AppPreferenceDivider()
                }
            }
        }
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
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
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
                        text = record.manifest.name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = AppContentColors.primaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    AppText(
                        text = "v${record.manifest.version}",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(),
                    )
                    AppSurface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ) {
                        AppText(
                            text = if (record.format == "js") "QuickJS" else "JSON",
                            style = MaterialTheme.typography.labelSmall,
                            color = AppContentColors.secondaryText(),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                    }
                    if (record.isTripped) {
                        AppSurface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                        ) {
                            AppText(
                                text = "已熔断",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
                AppText(
                    text = "${record.manifest.author.name} · ${record.manifest.mounts.joinToString { it.slot }}",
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

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (record.manifest.settings.isNotEmpty()) {
                AppTextButton(onClick = onOpenSettings) {
                    AppText("配置")
                }
            }
            AppTextButton(onClick = onInspectSource) {
                AppText("源码")
            }
            AppTextButton(onClick = onOpenDiagnostics) {
                AppText(if (record.isTripped || !record.lastError.isNullOrBlank()) "诊断 (!)" else "日志")
            }
            AppTextButton(onClick = onUninstall) {
                AppText("卸载", color = AppContentColors.error())
            }
        }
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
        modifier = modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AppTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            singleLine = true,
            placeholder = "搜索扩展名称、作者或描述…",
            modifier = Modifier.fillMaxWidth(),
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SLOT_FILTER_OPTIONS.forEach { (slotId, label) ->
                val active = selectedSlot == slotId
                AppSurface(
                    onClick = { selectedSlot = slotId },
                    shape = AppShapes.container(ContainerLevel.Chip),
                    color = if (active) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                ) {
                    AppText(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (active) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            AppContentColors.secondaryText()
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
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
) {
    val q = searchQuery.trim()
    val filteredEntries = remember(loaded.manifest, q, selectedSlot) {
        loaded.manifest?.extensions.orEmpty().filter { entry ->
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
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.container(ContainerLevel.Card)),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
    ) {
        Column(modifier = Modifier.padding(vertical = 8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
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
                AppSurface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (loaded.isOfficial) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                ) {
                    AppText(
                        text = if (loaded.isOfficial) "官方源" else "社区源",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (loaded.isOfficial) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }

            if (loaded.error != null) {
                AppText(
                    text = "加载失败：${loaded.error}",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.error(),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            } else if (filteredEntries.isEmpty()) {
                AppText(
                    text = "当前筛选条件下没有匹配的扩展",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            } else {
                filteredEntries.forEachIndexed { idx, entry ->
                    val installed = installedById[entry.id]
                    val hasUpdate = BpxRegistryManager.hasNewerVersion(entry.version, installed?.manifest?.version)
                    val isFetching = downloadingExtensionId == entry.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                AppText(
                                    text = entry.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = AppContentColors.primaryText(),
                                )
                                if (hasUpdate && installed != null) {
                                    AppSurface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                    ) {
                                        AppText(
                                            text = "v${installed.manifest.version} → v${entry.version}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                        )
                                    }
                                } else {
                                    AppText(
                                        text = "v${entry.version}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AppContentColors.secondaryText(),
                                    )
                                }
                            }
                            if (entry.description.isNotBlank()) {
                                AppText(
                                    text = entry.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppContentColors.secondaryText(),
                                )
                            }
                            AppText(
                                text = entry.slots.joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        AppTextButton(
                            enabled = !isFetching,
                            onClick = { onDownloadEntry(entry) },
                        ) {
                            AppText(
                                when {
                                    isFetching -> "拉取中…"
                                    hasUpdate -> "更新"
                                    installed != null -> "重装"
                                    else -> "获取"
                                }
                            )
                        }
                    }
                    if (idx < filteredEntries.lastIndex) {
                        AppPreferenceDivider()
                    }
                }
            }
        }
    }
}
