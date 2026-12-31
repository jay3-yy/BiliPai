@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package com.android.purebilibili.feature.plugin.bpx

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.plugin.PluginChange
import com.android.purebilibili.core.plugin.bpx.BpxActionTarget
import com.android.purebilibili.core.plugin.bpx.BpxMount
import com.android.purebilibili.core.plugin.bpx.BpxPreviewPackage
import com.android.purebilibili.core.plugin.bpx.BpxSettingsPolicy
import com.android.purebilibili.core.plugin.bpx.BpxTrustStatus
import com.android.purebilibili.core.plugin.bpx.InstalledBpxRecord
import com.android.purebilibili.core.plugin.bpx.canInherit
import com.android.purebilibili.core.plugin.bpx.inheritedSettings
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.appSectionLabelTextStyle
import com.android.purebilibili.core.ui.components.AppAdaptiveSwitch
import com.android.purebilibili.core.ui.components.AppPreferenceDivider
import com.android.purebilibili.core.ui.components.AppPrimaryButton
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.appVerticalScroll

/**
 * 安装 / 原子更新审计面板：
 * - 首屏聚焦扩展身份、信任状态、核心简介、生效位置与权限边界；
 * - 技术校验细节（扩展 ID、SHA-256、签名公钥指纹）收敛到可展开核验行，避免信息墙挤压配置表单；
 * - 底部操作区独立分隔并适配导航栏与键盘安全区，兼顾 MD3 / Miuix / 液态玻璃三路径。
 */
@Composable
fun BpxInstallAuditSheet(
    preview: BpxPreviewPackage,
    existingRecord: InstalledBpxRecord?,
    installing: Boolean,
    onDismiss: () -> Unit,
    onInspectSource: () -> Unit,
    onOpenCreatorSpace: (Long) -> Unit,
    onConfirmInstall: (settings: Map<String, String>, enableAfterInstall: Boolean) -> Unit,
) {
    val manifest = preview.manifest
    val requiresApproval = existingRecord != null && !preview.canInherit(existingRecord)
    val requiredFields = manifest.settings
    val drafts = remember(preview, existingRecord) {
        mutableStateMapOf<String, String>().apply {
            putAll(
                BpxSettingsPolicy.resolveEffectiveValues(
                    fields = requiredFields,
                    savedValues = preview.inheritedSettings(existingRecord),
                )
            )
        }
    }
    var validationErrors by remember(preview, existingRecord) {
        mutableStateOf<Map<String, String>>(emptyMap())
    }
    var enableAfterInstall by remember(preview, existingRecord) {
        mutableStateOf(!requiresApproval && (existingRecord?.enabled ?: true))
    }
    var detailsExpanded by remember(preview) { mutableStateOf(false) }

    val maxSheetHeight = LocalConfiguration.current.screenHeightDp.dp * 0.86f
    val isUpdate = existingRecord != null
    val originLabel = remember(preview.sourceOrigin) { formatBpxOriginLabel(preview.sourceOrigin) }

    AppModalBottomSheet(
        onDismissRequest = { if (!installing) onDismiss() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxSheetHeight)
                .imePadding(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .appVerticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BpxInstallHeader(
                    preview = preview,
                    originLabel = originLabel,
                    existingVersion = existingRecord?.manifest?.version,
                )

                if (requiresApproval) {
                    AppSurface(
                        shape = AppShapes.container(ContainerLevel.Card),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        AppText(
                            text = "此更新的发布者身份未能延续，或申请的权限、挂载位置有变化。替换后原设置和密钥不会转交，新版默认停用，请先核对来源和权限。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                }

                if (manifest.description.isNotBlank()) {
                    AppText(
                        text = manifest.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppContentColors.secondaryText(),
                    )
                }

                preview.changelog?.takeIf { it.isNotBlank() }?.let { notes ->
                    AppSurface(
                        shape = AppShapes.container(ContainerLevel.Card),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            AppText(
                                text = "更新说明",
                                style = appSectionLabelTextStyle(),
                                fontWeight = FontWeight.SemiBold,
                                color = AppContentColors.primaryText(),
                            )
                            AppText(
                                text = notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.primaryText(),
                            )
                        }
                    }
                }

                // 来源、源码审计与技术校验统一归组（统一卡片底色，避免多重灰/紫跳变）
                BpxVerificationGroupCard(
                    preview = preview,
                    originLabel = originLabel,
                    detailsExpanded = detailsExpanded,
                    onToggleDetails = { detailsExpanded = !detailsExpanded },
                    onInspectSource = onInspectSource,
                    onOpenCreatorSpace = onOpenCreatorSpace,
                )

                // 挂载点与权限清单
                BpxPermissionAuditCard(preview = preview)

                // 初始配置（使用同一卡片容器包裹，视觉层次统一）
                if (requiredFields.isNotEmpty()) {
                    AppSurface(
                        shape = AppShapes.container(ContainerLevel.Card),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            AppText(
                                text = "初始配置",
                                style = appSectionLabelTextStyle(),
                                fontWeight = FontWeight.SemiBold,
                                color = AppContentColors.primaryText(),
                            )
                            BpxSettingsForm(
                                fields = requiredFields,
                                values = drafts.toMap(),
                                errors = validationErrors,
                                onValueChange = { key, value ->
                                    drafts[key] = value
                                    if (key in validationErrors) validationErrors = validationErrors - key
                                },
                            )
                        }
                    }
                }

                // 安装后立即启用开关
                AppSurface(
                    shape = AppShapes.container(ContainerLevel.Card),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { enableAfterInstall = !enableAfterInstall }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            AppText(
                                text = "安装后立即启用",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = AppContentColors.primaryText(),
                            )
                            AppText(
                                text = "关闭后仅写入本地，稍后可在扩展列表手动开启",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText(),
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        AppAdaptiveSwitch(
                            checked = enableAfterInstall,
                            onCheckedChange = { enableAfterInstall = it },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
            }

            // 固定底部操作栏：明确分隔线 + 导航栏安全留白 + 对称按钮几何
            AppPreferenceDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppSurface(
                    onClick = { if (!installing) onDismiss() },
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 46.dp),
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        AppText(
                            text = "取消",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                            color = AppContentColors.primaryText(),
                        )
                    }
                }
                AppPrimaryButton(
                    text = when {
                        installing -> "校验并安装中…"
                        requiresApproval -> "授权并替换"
                        isUpdate -> "确认更新"
                        else -> "授权并安装"
                    },
                    enabled = !installing,
                    isLoading = installing,
                    onClick = {
                        val snapshot = drafts.toMap()
                        val errs = BpxSettingsPolicy.validate(requiredFields, snapshot)
                        if (enableAfterInstall && errs.isNotEmpty()) {
                            validationErrors = errs
                        } else {
                            onConfirmInstall(snapshot, enableAfterInstall)
                        }
                    },
                    modifier = Modifier
                        .weight(1.6f)
                        .heightIn(min = 46.dp),
                )
            }
        }
    }
}

@Composable
private fun BpxInstallHeader(
    preview: BpxPreviewPackage,
    originLabel: String,
    existingVersion: String?,
) {
    val manifest = preview.manifest
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            AppText(
                text = manifest.name.take(1).ifBlank { manifest.author.name.take(1) },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppText(
                    text = manifest.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = AppContentColors.primaryText(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                BpxTrustBadge(trustStatus = preview.trustStatus)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (!existingVersion.isNullOrBlank() && existingVersion != manifest.version) {
                    AppText(
                        text = "v$existingVersion",
                        style = MaterialTheme.typography.labelMedium.copy(
                            textDecoration = TextDecoration.LineThrough,
                        ),
                        color = AppContentColors.secondaryText(),
                    )
                    AppText(
                        text = "→ v${manifest.version}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = AppContentColors.accent(),
                    )
                } else {
                    AppText(
                        text = "v${manifest.version}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = AppContentColors.accent(),
                    )
                }
                AppText(
                    text = "· ${manifest.author.name} · $originLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = AppContentColors.secondaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun BpxVerificationGroupCard(
    preview: BpxPreviewPackage,
    originLabel: String,
    detailsExpanded: Boolean,
    onToggleDetails: () -> Unit,
    onInspectSource: () -> Unit,
    onOpenCreatorSpace: (Long) -> Unit,
) {
    val manifest = preview.manifest
    val creatorMid = manifest.author.biliMid ?: 0L
    AppSurface(
        shape = AppShapes.container(ContainerLevel.Card),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onInspectSource)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    AppText(
                        text = "审查扩展源码",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = AppContentColors.primaryText(),
                    )
                    AppText(
                        text = "安装前未执行脚本，可逐行核查源码与权限声明",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                AppText(
                    text = "查看 →",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = AppContentColors.accent(),
                )
            }

            AppPreferenceDivider()

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleDetails)
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    AppText(
                        text = "签名与校验信息",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = AppContentColors.primaryText(),
                    )
                    AppText(
                        text = "${manifest.id} · ${if (preview.format == "js") "QuickJS 沙盒" else "声明式 JSON"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                AppText(
                    text = if (detailsExpanded) "收起" else "展开",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = AppContentColors.accent(),
                )
            }

            AnimatedVisibility(visible = detailsExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    BpxMetaDetailRow(label = "扩展 ID", value = manifest.id, monospace = true)
                    BpxMetaDetailRow(label = "来源", value = originLabel)
                    BpxMetaDetailRow(label = "源码 SHA-256", value = preview.sha256, monospace = true)
                    preview.signerFingerprint?.takeIf { it.isNotBlank() }?.let { fp ->
                        BpxMetaDetailRow(label = "签名公钥指纹", value = fp, monospace = true)
                    }
                    manifest.licenseNote?.takeIf { it.isNotBlank() }?.let { license ->
                        BpxMetaDetailRow(label = "授权说明", value = license)
                    }
                }
            }

            if (creatorMid > 0L) {
                AppPreferenceDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenCreatorSpace(creatorMid) }
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        AppText(
                            text = manifest.author.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = AppContentColors.primaryText(),
                        )
                        manifest.author.bio?.takeIf { it.isNotBlank() }?.let { bio ->
                            AppText(
                                text = bio,
                                style = MaterialTheme.typography.labelSmall,
                                color = AppContentColors.secondaryText(),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    AppText(
                        text = "访问空间 →",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = AppContentColors.accent(),
                    )
                }
            }
        }
    }
}

@Composable
private fun BpxMetaDetailRow(
    label: String,
    value: String,
    monospace: Boolean = false,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        AppText(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = AppContentColors.secondaryText(),
        )
        AppText(
            text = value,
            style = if (monospace) {
                MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace)
            } else {
                MaterialTheme.typography.bodySmall
            },
            color = AppContentColors.primaryText(),
        )
    }
}

@Composable
internal fun BpxTrustBadge(trustStatus: BpxTrustStatus) {
    val (label, bg, fg) = when (trustStatus) {
        BpxTrustStatus.OFFICIAL_REGISTRY -> Triple(
            "官方已验签",
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
        )
        BpxTrustStatus.SIGNATURE_VERIFIED -> Triple(
            "签名已校验",
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
        )
        BpxTrustStatus.COMMUNITY_UNVERIFIED -> Triple(
            "第三方未验签",
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
        )
        BpxTrustStatus.LOCAL_UNVERIFIED -> Triple(
            "本地导入",
            MaterialTheme.colorScheme.surfaceContainerHighest,
            AppContentColors.secondaryText(),
        )
        BpxTrustStatus.SIGNATURE_INVALID -> Triple(
            "签名校验失败",
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
        )
    }
    AppSurface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
    ) {
        AppText(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun BpxPermissionAuditCard(preview: BpxPreviewPackage) {
    val perms = preview.manifest.permissions
    val mounts = preview.manifest.mounts
    AppSurface(
        shape = AppShapes.container(ContainerLevel.Card),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AppText(
                text = "生效位置与权限",
                style = appSectionLabelTextStyle(),
                fontWeight = FontWeight.SemiBold,
                color = AppContentColors.primaryText(),
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                mounts.forEach { mount ->
                    val (slotName, fallbackDesc) = formatMountDisplayPair(mount)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppSurface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        ) {
                            AppText(
                                text = slotName,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = AppContentColors.primaryText(),
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                        AppText(
                            text = mount.title.ifBlank { fallbackDesc },
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                BpxAuditPill("不携带 B 站凭证", emphasized = false)
                if (perms.networkDomains.isEmpty() && !perms.userDomains) {
                    BpxAuditPill("不联网", emphasized = false)
                } else {
                    perms.networkDomains.forEach { domain ->
                        BpxAuditPill("联网: $domain", emphasized = true)
                    }
                    if (perms.userDomains) {
                        BpxAuditPill("自定义 HTTPS 端点", emphasized = true)
                    }
                }
                if (perms.externalPlayback) BpxAuditPill("站内外部播放", emphasized = true)
                if (perms.playerControl) BpxAuditPill(stringResource(R.string.bpx_player_control_permission), emphasized = true)
                if (perms.storage) BpxAuditPill("本机独立存储", emphasized = true)
                if (perms.clipboardWrite) BpxAuditPill("写入剪贴板", emphasized = true)
                if (perms.openExternalLink) BpxAuditPill("打开外部链接", emphasized = true)
                if (perms.draftRead) BpxAuditPill("读取评论草稿", emphasized = true)
                if (perms.managedAi.isNotEmpty()) {
                    BpxAuditPill("托管 AI 摘要", emphasized = true)
                    if (com.android.purebilibili.core.plugin.bpx.inspectBpxManagedAiPermissionAudit(preview.manifest).hasDualSubtitleAndNetworkFlow) {
                        BpxAuditPill("含字幕与联网双通道", emphasized = true)
                    }
                }
                if (perms.events.isNotEmpty()) {
                    for (change in PluginChange.entries) {
                        if (change.wireName in perms.events) {
                            BpxAuditPill("事件 · " + stringResource(change.label()), emphasized = true)
                        }
                    }
                    perms.events.filter { it.startsWith("player.") }.forEach { ev ->
                        BpxAuditPill("播放事件 · ${ev.removePrefix("player.")}", emphasized = true)
                    }
                }
                if ("playbackPosition" in perms.videoContext) {
                    BpxAuditPill(stringResource(R.string.bpx_position_permission), emphasized = true)
                }
                if ("comments" in perms.videoContext && mounts.any { it.target == "comment" }) {
                    BpxAuditPill(stringResource(R.string.bpx_comment_permission), emphasized = true)
                }
                if (perms.videoContext.isNotEmpty()) {
                    BpxAuditPill("视频信息: ${perms.videoContext.joinToString("/")}", emphasized = false)
                }
            }
        }
    }
}

@Composable
private fun BpxAuditPill(
    text: String,
    emphasized: Boolean,
) {
    AppSurface(
        shape = RoundedCornerShape(999.dp),
        color = if (emphasized) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.78f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
    ) {
        AppText(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (emphasized) {
                MaterialTheme.colorScheme.onSecondaryContainer
            } else {
                AppContentColors.secondaryText()
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}

private fun formatBpxOriginLabel(origin: String): String = when {
    origin.startsWith("registry:") -> android.net.Uri.parse(origin.removePrefix("registry:")).host ?: "订阅源"
    origin.startsWith("url:") -> android.net.Uri.parse(origin.removePrefix("url:")).host ?: origin.removePrefix("url:")
    origin == "rollback" -> "本机上一版"
    origin == "dev_server" -> "本地开发推送"
    origin == "offline_code" -> "离线分享码"
    origin == "clipboard_paste" -> "剪贴板粘贴"
    else -> "本地文件"
}

private fun formatMountDisplayPair(mount: BpxMount): Pair<String, String> = when (mount.slot) {
    "feed.pipe" -> "信息流规则" to "过滤与角标改写"
    "detail.companion" -> "详情伴侣" to "视频详情扩展面板"
    "player.track" -> "播放器轨道" to "章节、字幕与外挂弹幕"
    "player.control" -> "播放控制" to "监听事件与受控操作"
    "home.lens" -> "推荐重排" to "首页推荐候选重排"
    "channel.feed" -> "独立频道" to "全屏频道内容源"
    "search.source" -> "聚合搜索" to "关键词扩展检索"
    "media.detail" -> "媒体详情" to "剧集选集与节目单"
    "media.resolve" -> "播放解析" to "按需解析音视频流"
    "community.craft" -> "评论增强" to "评论摘要与刷屏折叠"
    "comment.composer" -> "评论键盘" to "扩展键盘与表情包"
    "theme.skin" -> "界面主题" to "三材质配色方案"
    "action.menu" -> when (BpxActionTarget.resolve(mount.target)) {
        BpxActionTarget.CARD -> "卡片菜单" to "视频卡片快捷动作"
        BpxActionTarget.RELATED -> "相关推荐菜单" to "相关视频快捷动作"
        BpxActionTarget.PLAYER -> "播放器菜单" to "播放器更多快捷动作"
        BpxActionTarget.COMMENT -> "评论菜单" to "单条评论快捷动作"
        else -> "详情菜单" to "视频详情快捷动作"
    }
    else -> mount.slot to mount.slot
}
