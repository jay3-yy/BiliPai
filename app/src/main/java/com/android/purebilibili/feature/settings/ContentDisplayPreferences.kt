package com.android.purebilibili.feature.settings

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.R
import com.android.purebilibili.core.store.AiReplyDisplayMode
import com.android.purebilibili.core.store.AiReplyEngineMode
import com.android.purebilibili.core.store.ContentDisplaySettings
import com.android.purebilibili.core.store.ContentFilterRules
import com.android.purebilibili.core.store.ContentFilterSnapshot
import com.android.purebilibili.core.store.DualEngineDownloadSource
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.components.AppLinearProgressIndicator
import com.android.purebilibili.core.ui.components.AppPreference
import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.core.ui.components.AppSliderDialogPreference
import com.android.purebilibili.data.repository.dualengine.DualEngineFilterConfig
import com.android.purebilibili.data.repository.dualengine.DualEngineModelPack
import com.android.purebilibili.feature.comment.dualengine.DualEngineDownloadState
import com.android.purebilibili.feature.comment.dualengine.DualEngineModelStatus
import com.android.purebilibili.feature.comment.dualengine.DualEngineModelStore
import com.android.purebilibili.feature.comment.dualengine.DualEngineOrtLoader
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppContentCard
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppPreferenceDivider
import com.android.purebilibili.core.ui.components.AppSwitchPreference
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.AppTextField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import com.android.purebilibili.core.util.localizedString
import com.android.purebilibili.core.ui.AppDialogAction

@Composable
internal fun ContentDisplayPreferences() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusViewingHideStats by remember(context) {
        SettingsManager.getFocusViewingHideStatsEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    SettingsCardGroup {
        SettingsItemAnchor("content.focus_viewing_hide_stats") {
            AppSwitchPreference(
                title = stringResource(R.string.w16a_disc_focus_watch),
                subtitle = stringResource(R.string.w16b_cd_focus_watch_sub),
                icon = Icons.Outlined.VisibilityOff,
                checked = focusViewingHideStats,
                onCheckedChange = { enabled ->
                    scope.launch { SettingsManager.setFocusViewingHideStatsEnabled(context, enabled) }
                },
            )
        }
        AppPreferenceDivider()
        listOf(
            Triple(ContentDisplaySettings.SHOW_MEMBER_SHOP, SettingsIconRole.MEMBER_SHOP, localizedString(R.string.w16b_cd_member_shop_sub, "开启后显示 UP 主提供的小店入口")),
            Triple(ContentDisplaySettings.DYNAMIC_WARNING, SettingsIconRole.DYNAMIC_CONTENT_NOTICE, localizedString(R.string.w16b_cd_dyn_warn_sub, "显示动态中的风险与争议提示")),
            Triple(ContentDisplaySettings.BLOCK_GOODS_DYNAMIC, SettingsIconRole.BLOCK_GOODS_DYNAMIC, localizedString(R.string.w16b_cd_blk_goods_dyn_sub, "过滤商品卡片动态及其转发，刷新列表后生效")),
            Triple(ContentDisplaySettings.BLOCK_GOODS_REPLY, SettingsIconRole.BLOCK_GOODS_REPLY, localizedString(R.string.w16b_cd_blk_goods_rep_sub, "过滤包含商品信息的评论及回复，重新加载评论后生效")),
        ).forEachIndexed { index, (id, role, description) ->
            val enabled by remember(context, id) { ContentDisplaySettings.observe(context, id) }
                .collectAsStateWithLifecycle(initialValue = ContentDisplaySettings.defaultEnabled(id))
            if (index > 0) AppPreferenceDivider()
            SettingsItemAnchor(id) {
                AppSwitchPreference(
                    title = ContentDisplaySettings.title(id),
                    subtitle = description,
                    icon = rememberSettingsSemanticIcon(role),
                    checked = enabled,
                    onCheckedChange = { scope.launch { ContentDisplaySettings.set(context, id, it) } },
                )
            }
        }
    }
}

@Composable
internal fun AiReplyFilterPreference() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val rules by remember(context) { ContentFilterRules.observeSettings(context) }
        .collectAsStateWithLifecycle<ContentFilterSnapshot?>(initialValue = null)
    var editing by rememberSaveable { mutableStateOf(false) }
    var originalUids by rememberSaveable { mutableStateOf("") }
    var allowedUids by rememberSaveable { mutableStateOf("") }
    val allowedMids = remember(allowedUids) {
        allowedUids.lineSequence().map(String::trim).filter(String::isNotEmpty).map(String::toLongOrNull).toList()
    }
    val valid = allowedMids.all { it != null && it > 0L }
    val allowlistTitle = stringResource(R.string.ai_reply_filter_allowlist)
    val engineMode = rules?.aiReplyEngineMode ?: AiReplyEngineMode.HEURISTIC
    val displayMode = rules?.aiReplyDisplayMode ?: AiReplyDisplayMode.FOLD
    val threshold = DualEngineFilterConfig.clampAiThreshold(
        rules?.dualEngineAiThreshold ?: DualEngineFilterConfig.DEFAULT_AI_THRESHOLD,
    )
    val downloadSource = rules?.dualEngineDownloadSource ?: DualEngineDownloadSource.OFFICIAL
    val modelStatus by DualEngineModelStore.status.collectAsStateWithLifecycle()
    var confirmDownload by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var dialogDownloadSource by rememberSaveable { mutableStateOf(DualEngineDownloadSource.OFFICIAL.prefValue) }
    val runtimeSize = remember {
        DualEngineModelPack.formatSize(
            DualEngineModelPack.runtimeDownloadBytes(DualEngineOrtLoader.preferredAbi()),
        )
    }
    val modelSize = remember {
        DualEngineModelPack.formatSize(DualEngineModelPack.MODEL_ZIP_BYTES)
    }
    LaunchedEffect(context) {
        withContext(Dispatchers.IO) {
            DualEngineModelStore.attach(context)
        }
    }
    LaunchedEffect(downloadSource) {
        DualEngineModelStore.downloadSource = downloadSource
    }

    AppSwitchPreference(
        title = stringResource(R.string.ai_reply_filter_title),
        subtitle = stringResource(R.string.ai_reply_filter_description),
        checked = rules?.hideAiReplies == true,
        enabled = rules != null,
        onCheckedChange = { enabled ->
            scope.launch { ContentFilterRules.setAiReplyFilterEnabled(context, enabled) }
        },
        icon = rememberSettingsSemanticIcon(SettingsIconRole.AI_COMMENT_FILTER),
        titleTrailingContent = {
            AppIconButton(
                modifier = Modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .semantics { contentDescription = allowlistTitle },
                enabled = rules != null,
                onClick = {
                    rules?.let { current ->
                        originalUids = current.aiReplyAllowedMids.sorted().joinToString("\n")
                        allowedUids = originalUids
                        editing = true
                    }
                },
            ) {
                AppIcon(
                    painter = painterResource(settingsIconResource(R.drawable.ph_shield_24, R.drawable.ms_verified_user_24)),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
            }
        },
    )
    if (rules?.hideAiReplies == true) {
        AiReplyDualEngineSettings(
            displayMode = displayMode,
            engineMode = engineMode,
            threshold = threshold,
            downloadSource = downloadSource,
            modelStatus = modelStatus,
            runtimeSize = runtimeSize,
            modelSize = modelSize,
            onDisplayModeChange = { mode ->
                scope.launch { ContentFilterRules.setAiReplyDisplayMode(context, mode) }
            },
            onEngineModeChange = { mode ->
                scope.launch {
                    ContentFilterRules.setAiReplyEngineMode(context, mode)
                    if (mode == AiReplyEngineMode.DUAL_ENGINE) {
                        withContext(Dispatchers.IO) { DualEngineModelStore.refreshFromDisk() }
                        if (DualEngineModelStore.status.value.state != DualEngineDownloadState.READY) {
                            dialogDownloadSource = downloadSource.prefValue
                            confirmDownload = true
                        }
                    }
                }
            },
            onThresholdChange = { value ->
                scope.launch { ContentFilterRules.setDualEngineAiThreshold(context, value) }
            },
            onDownloadSourceChange = { source ->
                DualEngineModelStore.downloadSource = source
                scope.launch { ContentFilterRules.setDualEngineDownloadSource(context, source) }
            },
            onModelItemClick = {
                if (modelStatus.state == DualEngineDownloadState.READY) {
                    confirmDelete = true
                } else if (modelStatus.state != DualEngineDownloadState.DOWNLOADING) {
                    dialogDownloadSource = downloadSource.prefValue
                    confirmDownload = true
                }
            },
            onRedownloadClick = { DualEngineModelStore.startRedownload() },
        )
    }
    if (confirmDownload) {
        DualEngineDownloadDialog(
            runtimeSize = runtimeSize,
            modelSize = modelSize,
            selectedSourcePref = dialogDownloadSource,
            onSourcePrefChange = { dialogDownloadSource = it },
            onConfirm = {
                val selected = DualEngineDownloadSource.fromPref(dialogDownloadSource)
                confirmDownload = false
                DualEngineModelStore.downloadSource = selected
                scope.launch {
                    ContentFilterRules.setDualEngineDownloadSource(context, selected)
                    DualEngineModelStore.startDownload()
                }
            },
            onDismiss = { confirmDownload = false },
        )
    }
    if (confirmDelete) {
        DualEngineDeleteDialog(
            onConfirm = {
                confirmDelete = false
                DualEngineModelStore.startDelete()
            },
            onDismiss = { confirmDelete = false },
        )
    }
    if (editing) AppAlertDialog(
        onDismissRequest = { editing = false },
        title = { AppText(allowlistTitle) },
        text = {
            AppTextField(
                value = allowedUids,
                onValueChange = { allowedUids = it },
                singleLine = false,
                minLines = 2,
                maxLines = 4,
                label = stringResource(R.string.ai_reply_filter_uid_label),
                isError = !valid,
                supportingText = {
                    AppText(stringResource(
                        if (valid) R.string.ai_reply_filter_allowlist_hint else R.string.ai_reply_filter_invalid_uid
                    ))
                },
            )
        },
        confirmButton = {
            AppDialogAction(enabled = valid, onClick = {
                val original = originalUids.lineSequence().mapNotNull(String::toLongOrNull).toSet()
                val desired = allowedMids.filterNotNull().toSet()
                scope.launch {
                    ContentFilterRules.updateAiReplyAllowlist(context, desired - original, original - desired)
                    editing = false
                }
            }) { AppText(stringResource(R.string.ai_reply_filter_save)) }
        },
        dismissButton = {
            AppDialogAction(onClick = { editing = false }) { AppText(stringResource(android.R.string.cancel)) }
        },
    )
}

@Composable
private fun AiReplyDualEngineSettings(
    displayMode: AiReplyDisplayMode,
    engineMode: AiReplyEngineMode,
    threshold: Float,
    downloadSource: DualEngineDownloadSource,
    modelStatus: DualEngineModelStatus,
    runtimeSize: String,
    modelSize: String,
    onDisplayModeChange: (AiReplyDisplayMode) -> Unit,
    onEngineModeChange: (AiReplyEngineMode) -> Unit,
    onThresholdChange: (Float) -> Unit,
    onDownloadSourceChange: (DualEngineDownloadSource) -> Unit,
    onModelItemClick: () -> Unit,
    onRedownloadClick: () -> Unit,
) {
    AppPreferenceDivider()
    SettingsSingleChoicePreference(
        title = stringResource(R.string.ai_reply_filter_display_title),
        subtitle = stringResource(
            if (displayMode == AiReplyDisplayMode.HIDE) {
                R.string.ai_reply_filter_display_hide_summary
            } else {
                R.string.ai_reply_filter_display_fold_summary
            }
        ),
        options = listOf(
            AppSegmentOption(
                AiReplyDisplayMode.FOLD,
                stringResource(R.string.ai_reply_filter_display_fold),
            ),
            AppSegmentOption(
                AiReplyDisplayMode.HIDE,
                stringResource(R.string.ai_reply_filter_display_hide),
            ),
        ),
        selectedValue = displayMode,
        onSelectionChange = onDisplayModeChange,
    )
    AppPreferenceDivider()
    SettingsSingleChoicePreference(
        title = stringResource(R.string.ai_reply_filter_engine_title),
        subtitle = stringResource(
            if (engineMode == AiReplyEngineMode.DUAL_ENGINE) {
                R.string.ai_reply_filter_engine_dual_summary
            } else {
                R.string.ai_reply_filter_engine_heuristic_summary
            }
        ),
        options = listOf(
            AppSegmentOption(
                AiReplyEngineMode.HEURISTIC,
                stringResource(R.string.ai_reply_filter_engine_heuristic),
            ),
            AppSegmentOption(
                AiReplyEngineMode.DUAL_ENGINE,
                stringResource(R.string.ai_reply_filter_engine_dual),
            ),
        ),
        selectedValue = engineMode,
        onSelectionChange = onEngineModeChange,
    )
    if (engineMode != AiReplyEngineMode.DUAL_ENGINE) return
    AppPreferenceDivider()
    AppSliderDialogPreference(
        title = stringResource(R.string.ai_reply_filter_strength_title),
        subtitle = stringResource(R.string.ai_reply_filter_strength_hint),
        value = threshold,
        onValueChange = onThresholdChange,
        valueRange = DualEngineFilterConfig.MIN_AI_THRESHOLD..DualEngineFilterConfig.MAX_AI_THRESHOLD,
        steps = 44,
        valueFormatter = { value -> "${(DualEngineFilterConfig.clampAiThreshold(value) * 100f).roundToInt()}%" },
    )
    AppPreferenceDivider()
    SettingsSingleChoicePreference(
        title = stringResource(R.string.ai_reply_filter_download_source_title),
        subtitle = stringResource(
            if (downloadSource == DualEngineDownloadSource.MIRROR) {
                R.string.ai_reply_filter_download_source_mirror_summary
            } else {
                R.string.ai_reply_filter_download_source_official_summary
            }
        ),
        options = listOf(
            AppSegmentOption(
                DualEngineDownloadSource.OFFICIAL,
                stringResource(R.string.ai_reply_filter_download_source_official),
            ),
            AppSegmentOption(
                DualEngineDownloadSource.MIRROR,
                stringResource(R.string.ai_reply_filter_download_source_mirror),
            ),
        ),
        selectedValue = downloadSource,
        onSelectionChange = onDownloadSourceChange,
    )
    AppPreferenceDivider()
    val statusText = when (modelStatus.state) {
        DualEngineDownloadState.READY -> stringResource(
            R.string.ai_reply_filter_model_ready,
            DualEngineModelPack.formatSize(modelStatus.installedBytes),
        )
        DualEngineDownloadState.DOWNLOADING -> stringResource(
            R.string.ai_reply_filter_model_downloading,
            (modelStatus.progress * 100).toInt().coerceIn(0, 100),
            runtimeSize,
            modelSize,
        )
        DualEngineDownloadState.FAILED -> stringResource(
            R.string.ai_reply_filter_model_failed,
            modelStatus.error ?: stringResource(R.string.ai_reply_filter_model_failed_generic),
        )
        DualEngineDownloadState.MISSING -> stringResource(
            R.string.ai_reply_filter_model_missing,
            runtimeSize,
            modelSize,
        )
    }
    AppPreference(
        title = stringResource(R.string.ai_reply_filter_model_title),
        subtitle = statusText,
        onClick = onModelItemClick,
    )
    if (modelStatus.state == DualEngineDownloadState.DOWNLOADING) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            AppLinearProgressIndicator(
                progress = { modelStatus.progress },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    if (modelStatus.state == DualEngineDownloadState.READY) {
        AppPreference(
            title = stringResource(R.string.ai_reply_filter_model_redownload),
            subtitle = stringResource(R.string.ai_reply_filter_model_redownload_summary, runtimeSize, modelSize),
            onClick = onRedownloadClick,
        )
    }
}

@Composable
private fun DualEngineDownloadDialog(
    runtimeSize: String,
    modelSize: String,
    selectedSourcePref: String,
    onSourcePrefChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sectionContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(stringResource(R.string.ai_reply_filter_model_download_title)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AppText(
                    text = stringResource(R.string.ai_reply_filter_model_download_intro),
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                    color = AppContentColors.secondaryText(),
                    textAlign = TextAlign.Start,
                    modifier = Modifier.fillMaxWidth(),
                )
                AppContentCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = sectionContainerColor,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        DualEngineDownloadPayloadRow(
                            name = stringResource(R.string.ai_reply_filter_model_download_runtime_name),
                            files = "libonnxruntime.so · libonnxruntime4j_jni.so",
                            size = stringResource(R.string.ai_reply_filter_model_download_approx_size, runtimeSize),
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                        )
                        DualEngineDownloadPayloadRow(
                            name = stringResource(R.string.ai_reply_filter_model_download_model_name),
                            files = "builtin_yubagu_onnx_v4.zip",
                            size = modelSize,
                        )
                    }
                }
                AppContentCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = sectionContainerColor,
                ) {
                    SettingsSingleChoicePreference(
                        title = stringResource(R.string.ai_reply_filter_download_source_title),
                        options = listOf(
                            AppSegmentOption(
                                DualEngineDownloadSource.OFFICIAL.prefValue,
                                stringResource(R.string.ai_reply_filter_download_source_official),
                            ),
                            AppSegmentOption(
                                DualEngineDownloadSource.MIRROR.prefValue,
                                stringResource(R.string.ai_reply_filter_download_source_mirror),
                            ),
                        ),
                        selectedValue = selectedSourcePref,
                        onSelectionChange = onSourcePrefChange,
                    )
                }
            }
        },
        confirmButton = {
            AppDialogAction(onClick = onConfirm) {
                AppText(stringResource(R.string.ai_reply_filter_model_download_confirm))
            }
        },
        dismissButton = {
            AppDialogAction(onClick = onDismiss) {
                AppText(stringResource(android.R.string.cancel))
            }
        },
    )
}

@Composable
private fun DualEngineDownloadPayloadRow(
    name: String,
    files: String,
    size: String,
) {
    val accentColor = AppContentColors.accent()
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            AppText(
                text = name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = AppContentColors.primaryText(),
                textAlign = TextAlign.Start,
            )
            AppText(
                text = files,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 16.sp),
                color = AppContentColors.secondaryText().copy(alpha = 0.8f),
                textAlign = TextAlign.Start,
            )
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(accentColor.copy(alpha = 0.12f))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            AppText(
                text = size,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = accentColor,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun DualEngineDeleteDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(stringResource(R.string.ai_reply_filter_model_delete_title)) },
        text = { AppText(stringResource(R.string.ai_reply_filter_model_delete_message)) },
        confirmButton = {
            AppDialogAction(onClick = onConfirm) {
                AppText(stringResource(R.string.ai_reply_filter_model_delete_confirm))
            }
        },
        dismissButton = {
            AppDialogAction(onClick = onDismiss) {
                AppText(stringResource(android.R.string.cancel))
            }
        },
    )
}
