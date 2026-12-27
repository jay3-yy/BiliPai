@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package com.android.purebilibili.feature.plugin.bpx

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.plugin.PluginChange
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
import com.android.purebilibili.core.ui.appCompactChipBaseTextStyle
import com.android.purebilibili.core.ui.appSectionLabelTextStyle
import com.android.purebilibili.core.ui.components.AppAdaptiveSwitch
import com.android.purebilibili.core.ui.components.AppPrimaryButton
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.appVerticalScroll

/**
 * 安装 / 原子更新审计面板（借鉴 NagramXF `InstallPluginBottomSheet`）：
 * - 版本对比（更新时旧版本删除线 -> 新版本）与来源可信徽章；
 * - 零执行静态源码审查入口；
 * - 权限边界透明化（精确联网域名、存储读写、上下文范围与零 B 站 Cookie 隔离）；
 * - 使用原生 Settings DSL 渲染必填初始配置；
 * - 支持「安装后立即启用」开关与原子失败回滚。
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
    val maxSheetHeight = LocalConfiguration.current.screenHeightDp.dp * 0.84f
    val isUpdate = existingRecord != null

    AppModalBottomSheet(
        onDismissRequest = { if (!installing) onDismiss() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxSheetHeight)
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .appVerticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BpxInstallHeader(
                    preview = preview,
                    existingVersion = existingRecord?.manifest?.version,
                )

                if (requiresApproval) {
                    AppText(
                        "此更新的发布者身份未能延续，或申请的权限、挂载位置有变化。替换后原设置和密钥不会转交，新版默认停用。请核对来源和权限。",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                AppText("扩展 ID  ${manifest.id}", style = MaterialTheme.typography.bodySmall)
                val origin = preview.sourceOrigin
                val originLabel = when {
                    origin.startsWith("registry:") -> android.net.Uri.parse(origin.removePrefix("registry:")).host ?: "订阅源"
                    origin.startsWith("url:") -> origin.removePrefix("url:")
                    origin == "rollback" -> "本机保留的上一版源码"
                    origin == "dev_server" -> "已配对的本地开发推送"
                    origin == "offline_code" -> "离线分享码"
                    else -> "本地文件"
                }
                AppText("来源  $originLabel", style = MaterialTheme.typography.bodySmall)
                preview.signerFingerprint?.let { fingerprint ->
                    AppText("签名公钥指纹  $fingerprint", style = MaterialTheme.typography.bodySmall)
                }
                if (manifest.description.isNotBlank()) {
                    AppText(
                        text = manifest.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppContentColors.primaryText(),
                    )
                }

                preview.changelog?.takeIf { it.isNotBlank() }?.let { notes ->
                    AppSurface(
                        shape = AppShapes.container(ContainerLevel.Card),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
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

                // 创作者卡片
                AppSurface(
                    shape = AppShapes.container(ContainerLevel.Card),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            AppText(
                                text = manifest.author.name.take(1),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            AppText(
                                text = manifest.author.name,
                                style = appCompactChipBaseTextStyle(),
                                fontWeight = FontWeight.SemiBold,
                                color = AppContentColors.primaryText(),
                            )
                            AppText(
                                text = manifest.author.bio?.takeIf { it.isNotBlank() }
                                    ?: manifest.licenseNote?.takeIf { it.isNotBlank() }
                                    ?: "BiliPai 社区扩展创作者",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = AppContentColors.secondaryText(),
                            )
                        }
                        val mid = manifest.author.biliMid ?: 0L
                        if (mid > 0L) {
                            AppTextButton(onClick = { onOpenCreatorSpace(mid) }) {
                                AppText("访问空间")
                            }
                        }
                    }
                }

                // 源码审查入口
                AppSurface(
                    onClick = onInspectSource,
                    shape = AppShapes.container(ContainerLevel.Card),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            AppText(
                                text = "审查扩展源码",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = AppContentColors.primaryText(),
                            )
                            AppText(
                                text = "安装前未运行任何脚本，可逐行核查源代码与权限声明",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText(),
                            )
                        }
                        AppText(
                            text = "查看 →",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = AppContentColors.accent(),
                        )
                    }
                }

                // 挂载点与权限清单
                BpxPermissionAuditCard(preview = preview)

                // 必填初始配置（原生 DSL）
                if (requiredFields.isNotEmpty()) {
                    AppText(
                        text = "初始配置",
                        style = appSectionLabelTextStyle(),
                        fontWeight = FontWeight.Bold,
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
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            AppText(
                                text = "安装后立即启用",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = AppContentColors.primaryText(),
                            )
                            AppText(
                                text = "关闭后仅写入本地，稍后可在扩展列表中手动开启",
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
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppTextButton(
                    enabled = !installing,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                ) {
                    AppText("取消")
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
                    modifier = Modifier.weight(1.5f),
                )
            }
        }
    }
}

@Composable
private fun BpxInstallHeader(
    preview: BpxPreviewPackage,
    existingVersion: String?,
) {
    val manifest = preview.manifest
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                text = "· ${if (preview.format == "js") "QuickJS 沙盒" else "声明式 JSON"} · SHA-256 ${preview.sha256.take(12)}…",
                style = MaterialTheme.typography.labelSmall,
                color = AppContentColors.secondaryText(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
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
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun BpxPermissionAuditCard(preview: BpxPreviewPackage) {
    val perms = preview.manifest.permissions
    AppSurface(
        shape = AppShapes.container(ContainerLevel.Card),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppText(
                text = "生效位置与权限范围",
                style = appSectionLabelTextStyle(),
                fontWeight = FontWeight.SemiBold,
                color = AppContentColors.primaryText(),
            )
            preview.slotDisplayLabels().forEach { slotText ->
                AppText(
                    text = "• $slotText",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.primaryText(),
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                BpxAuditPill("不携带 B 站登录凭证", emphasized = false)
                if (perms.networkDomains.isEmpty() && !perms.userDomains) {
                    BpxAuditPill("不联网", emphasized = false)
                } else {
                    perms.networkDomains.forEach { domain ->
                        BpxAuditPill("允许联网: $domain", emphasized = true)
                    }
                    if (perms.userDomains) {
                        BpxAuditPill("允许访问你在设置中填写的自定义 HTTPS 端点", emphasized = true)
                    }
                }
                if (perms.events.isNotEmpty()) {
                    for (change in PluginChange.entries) {
                        if (change.wireName in perms.events) BpxAuditPill("监听事件 · " + stringResource(change.label()), emphasized = true)
                    }
                    perms.events.filter { it.startsWith("player.") }.forEach { ev ->
                        BpxAuditPill("播放器事件 · $ev", emphasized = true)
                    }
                }
                if (perms.playerControl) BpxAuditPill(stringResource(R.string.bpx_player_control_permission), emphasized = true)
                if (perms.managedAi.isNotEmpty()) {
                    BpxAuditPill("请求宿主托管 AI 摘要（不接触你的 API Key）", emphasized = true)
                    if (com.android.purebilibili.core.plugin.bpx.inspectBpxManagedAiPermissionAudit(preview.manifest).hasDualSubtitleAndNetworkFlow) {
                        BpxAuditPill("注意：同时含字幕与联网权限", emphasized = true)
                    }
                }
                if (perms.draftRead) BpxAuditPill("读取评论草稿（仅主动点按时）", emphasized = true)
                if (perms.clipboardWrite) BpxAuditPill("写入剪贴板", emphasized = true)
                if (perms.openExternalLink) BpxAuditPill("打开外部 HTTPS 链接", emphasized = true)
                if (perms.storage) {
                    BpxAuditPill("本机独立存储", emphasized = true)
                }
                if ("playbackPosition" in perms.videoContext) {
                    BpxAuditPill(stringResource(R.string.bpx_position_permission), emphasized = true)
                }
                if ("comments" in perms.videoContext && preview.manifest.mounts.any { it.target == "comment" }) {
                    BpxAuditPill(stringResource(R.string.bpx_comment_permission), emphasized = true)
                }
                if (perms.videoContext.isNotEmpty()) {
                    BpxAuditPill("可读取视频信息: ${perms.videoContext.joinToString(" / ")}", emphasized = false)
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
        shape = AppShapes.container(ContainerLevel.Chip),
        color = if (emphasized) {
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
    ) {
        AppText(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (emphasized) {
                MaterialTheme.colorScheme.onTertiaryContainer
            } else {
                AppContentColors.secondaryText()
            },
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}
