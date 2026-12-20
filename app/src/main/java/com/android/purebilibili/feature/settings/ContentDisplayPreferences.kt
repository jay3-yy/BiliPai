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
import com.android.purebilibili.feature.comment.dualengine.DualEngineModelStore
import com.android.purebilibili.feature.comment.dualengine.DualEngineOrtLoader
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppPreferenceDivider
import com.android.purebilibili.core.ui.components.AppSwitchPreference
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.AppTextField
import kotlinx.coroutines.launch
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
    val runtimeSize = DualEngineModelPack.formatSize(
        DualEngineModelPack.runtimeDownloadBytes(DualEngineOrtLoader.preferredAbi()),
    )
    val modelSize = DualEngineModelPack.formatSize(DualEngineModelPack.MODEL_ZIP_BYTES)
    LaunchedEffect(context) {
        DualEngineModelStore.attach(context)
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
            onSelectionChange = { mode ->
                scope.launch { ContentFilterRules.setAiReplyDisplayMode(context, mode) }
            },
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
            onSelectionChange = { mode ->
                scope.launch {
                    ContentFilterRules.setAiReplyEngineMode(context, mode)
                    if (mode == AiReplyEngineMode.DUAL_ENGINE) {
                        DualEngineModelStore.refreshFromDisk()
                        if (DualEngineModelStore.status.value.state != DualEngineDownloadState.READY) {
                            dialogDownloadSource = downloadSource.prefValue
                            confirmDownload = true
                        }
                    }
                }
            },
        )
        if (engineMode == AiReplyEngineMode.DUAL_ENGINE) {
            AppPreferenceDivider()
            AppSliderDialogPreference(
                title = stringResource(R.string.ai_reply_filter_strength_title),
                subtitle = stringResource(R.string.ai_reply_filter_strength_hint),
                value = threshold,
                onValueChange = { value ->
                    scope.launch { ContentFilterRules.setDualEngineAiThreshold(context, value) }
                },
                valueRange = DualEngineFilterConfig.MIN_AI_THRESHOLD..DualEngineFilterConfig.MAX_AI_THRESHOLD,
                steps = 44,
                valueFormatter = { value -> "${(DualEngineFilterConfig.clampAiThreshold(value) * 100).toInt()}%" },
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
                onSelectionChange = { source ->
                    DualEngineModelStore.downloadSource = source
                    scope.launch { ContentFilterRules.setDualEngineDownloadSource(context, source) }
                },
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
                onClick = {
                    if (modelStatus.state == DualEngineDownloadState.READY) {
                        confirmDelete = true
                    } else if (modelStatus.state != DualEngineDownloadState.DOWNLOADING) {
                        dialogDownloadSource = downloadSource.prefValue
                        confirmDownload = true
                    }
                },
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
                    onClick = {
                        scope.launch {
                            DualEngineModelStore.deleteDownloaded()
                            DualEngineModelStore.ensureDownloaded()
                        }
                    },
                )
            }
        }
    }
    if (confirmDownload) AppAlertDialog(
        onDismissRequest = { confirmDownload = false },
        title = { AppText(stringResource(R.string.ai_reply_filter_model_download_title)) },
        text = {
            Column {
                AppText(
                    stringResource(
                        R.string.ai_reply_filter_model_download_message,
                        runtimeSize,
                        modelSize,
                    )
                )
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
                    selectedValue = dialogDownloadSource,
                    onSelectionChange = { dialogDownloadSource = it },
                )
            }
        },
        confirmButton = {
            AppDialogAction(onClick = {
                val selected = DualEngineDownloadSource.fromPref(dialogDownloadSource)
                confirmDownload = false
                DualEngineModelStore.downloadSource = selected
                scope.launch {
                    ContentFilterRules.setDualEngineDownloadSource(context, selected)
                    DualEngineModelStore.ensureDownloaded()
                }
            }) { AppText(stringResource(R.string.ai_reply_filter_model_download_confirm)) }
        },
        dismissButton = {
            AppDialogAction(onClick = { confirmDownload = false }) {
                AppText(stringResource(android.R.string.cancel))
            }
        },
    )
    if (confirmDelete) AppAlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { AppText(stringResource(R.string.ai_reply_filter_model_delete_title)) },
        text = { AppText(stringResource(R.string.ai_reply_filter_model_delete_message)) },
        confirmButton = {
            AppDialogAction(onClick = {
                confirmDelete = false
                scope.launch { DualEngineModelStore.deleteDownloaded() }
            }) { AppText(stringResource(R.string.ai_reply_filter_model_delete_confirm)) }
        },
        dismissButton = {
            AppDialogAction(onClick = { confirmDelete = false }) {
                AppText(stringResource(android.R.string.cancel))
            }
        },
    )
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
