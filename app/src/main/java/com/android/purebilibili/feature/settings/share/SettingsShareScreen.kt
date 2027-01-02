@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.android.purebilibili.feature.settings.share

import com.android.purebilibili.app.rememberStatusBarLazyListState

import androidx.compose.foundation.clickable

import com.android.purebilibili.core.ui.AppContentColors

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.AppDialogActionTone
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.purebilibili.BuildConfig
import com.android.purebilibili.R
import com.android.purebilibili.feature.settings.SettingsPageScrollHost
import com.android.purebilibili.feature.settings.rememberOriginalThemeAwareSettingsIcon
import com.android.purebilibili.feature.settings.rememberSettingsVector
import com.android.purebilibili.feature.settings.settingsIconResource
import com.android.purebilibili.feature.settings.ui.SettingsPageScaffold
import com.android.purebilibili.feature.settings.ui.settingsScrollContentPadding
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.components.AppPreference
import com.android.purebilibili.core.ui.components.AppPreferenceDivider
import com.android.purebilibili.core.ui.components.AppPreferenceGroup
import com.android.purebilibili.core.ui.components.AppPreferenceSectionTitle
import com.android.purebilibili.core.ui.components.AppSwitchPreference
import top.yukonga.miuix.kmp.icon.MiuixIcons
import com.android.purebilibili.core.ui.toCachedImageVector
import top.yukonga.miuix.kmp.icon.symbol.Report
import top.yukonga.miuix.kmp.icon.symbol.Tasks
import com.android.purebilibili.core.util.localizedString
import com.android.purebilibili.core.ui.AppStatusPillBus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsShareScreen(
    onBack: () -> Unit,
    viewModel: SettingsShareViewModel = viewModel()
) {
    val context = LocalContext.current
    val screenTitle = stringResource(R.string.settings_share_title)
    val backLabel = stringResource(R.string.common_back)
    val shareChooserTitle = stringResource(R.string.settings_share_chooser_title)
    val shareOpenFailed = stringResource(R.string.settings_share_open_failed)
    val importConfirmLabel = stringResource(R.string.settings_share_import_confirm)
    val viewSkippedLabel = stringResource(R.string.settings_share_view_skipped)
    val cancelLabel = stringResource(R.string.common_cancel)
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showSaveProfileDialog by remember { mutableStateOf(false) }
    var profileName by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        com.android.purebilibili.core.util.AnalyticsHelper.logScreenView("SettingsShareScreen")
        viewModel.loadSavedProfiles()
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            com.android.purebilibili.core.util.AnalyticsHelper.logBackupAction("settings_share", "export")
            viewModel.exportToUri(uri)
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            com.android.purebilibili.core.util.AnalyticsHelper.logBackupAction("settings_share", "import")
            viewModel.loadImportPreview(uri)
        }
    }

    LaunchedEffect(uiState.pendingShareUri) {
        val shareUri = uiState.pendingShareUri ?: return@LaunchedEffect
        runCatching {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, shareUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, shareChooserTitle))
        }.onFailure {
            AppStatusPillBus.showOrToast(
                context,
                it.message ?: shareOpenFailed,
            )
        }
        viewModel.consumeShareUri(shareUri)
    }

    val bottomContentPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var pendingRestoreProfile by remember { mutableStateOf<SavedSettingsProfile?>(null) }
    var pendingDeleteProfile by remember { mutableStateOf<SavedSettingsProfile?>(null) }

    SettingsPageScaffold(
        title = screenTitle,
        onBack = onBack,
        backContentDescription = backLabel,
        bottomContentPadding = bottomContentPadding,
        scrollHost = SettingsPageScrollHost.External,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = rememberStatusBarLazyListState(),
                modifier = Modifier.fillMaxSize(),
                contentPadding = settingsScrollContentPadding(extraBottom = bottomContentPadding + 24.dp),
            ) {
            item {
                AppPreferenceSectionTitle(stringResource(R.string.w8s_cf_detail_cur_status))
                AppPreferenceGroup {
                    // 状态放 subtitle，避免右侧 value 窄列把长文案拆成「操作」单独一行。
                    AppPreference(
                        icon = if (uiState.isBusy) rememberSettingsVector(R.drawable.ph_dots_three_circle_24, R.drawable.ms_pending_fill_24) else rememberSettingsVector(R.drawable.ph_clock_afternoon_24, R.drawable.ms_history_fill_24),
                        title = if (uiState.isBusy) stringResource(R.string.w16a_processing) else stringResource(R.string.w16a_shr_recent_status),
                        subtitle = uiState.statusMessage ?: stringResource(R.string.w16a_shr_no_ops),
                        onClick = if (uiState.statusMessage != null) ({ viewModel.clearStatus() }) else null,
                        iconTint = if (uiState.isBusy) AppContentColors.warning() else AppContentColors.success(),
                        showChevron = false
                    )
                }
            }

            item {
                AppPreferenceSectionTitle(stringResource(R.string.w16a_notes_title))
                AppPreferenceGroup {
                    AppPreference(
                        icon = rememberSettingsVector(R.drawable.ph_list_checks_24) { rememberOriginalThemeAwareSettingsIcon(R.drawable.ms_task_alt_24, MiuixIcons.Symbol.Tasks.toCachedImageVector()) },
                        title = stringResource(R.string.w16a_shr_included),
                        subtitle = stringResource(R.string.w16a_shr_included_desc),
                        onClick = null,
                        iconTint = AppContentColors.secondaryText(),
                        showChevron = false
                    )
                    AppPreferenceDivider(startIndent = 66.dp)
                    AppPreference(
                        icon = rememberSettingsVector(R.drawable.ph_lock_24, R.drawable.ms_lock_fill_24),
                        title = stringResource(R.string.w16a_shr_excluded),
                        subtitle = stringResource(R.string.w16a_shr_excluded_desc),
                        onClick = null,
                        iconTint = AppContentColors.secondaryText(),
                        showChevron = false
                    )
                }
            }

            item {
                AppPreferenceSectionTitle(stringResource(R.string.w16a_shr_export_opts))
                AppPreferenceGroup {
                    AppSwitchPreference(
                        title = stringResource(R.string.w16a_shr_inc_dev_info),
                        subtitle = stringResource(R.string.w16a_shr_inc_dev_info_desc),
                        checked = uiState.includeDeviceDebug,
                        onCheckedChange = viewModel::setIncludeDeviceDebug,
                        icon = rememberSettingsVector(R.drawable.ph_flag_24) { rememberOriginalThemeAwareSettingsIcon(R.drawable.ms_report_24, MiuixIcons.Symbol.Report.toCachedImageVector()) },
                        iconTint = AppContentColors.secondaryText(),
                    )
                }
            }

            item {
                AppPreferenceSectionTitle(stringResource(R.string.sm_live_section_actions))
                if (com.android.purebilibili.core.theme.LocalAppUiStyle.current == com.android.purebilibili.core.theme.AppUiStyle.MATERIAL3) {
                    MaterialSettingsTransferActions(
                        enabled = !uiState.isBusy,
                        onExport = {
                            exportLauncher.launch(buildSettingsShareFileName(
                                appVersion = BuildConfig.VERSION_NAME,
                                epochMs = System.currentTimeMillis(),
                            ))
                        },
                        onShare = { viewModel.prepareShare() },
                        onImport = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                        onSave = { profileName = ""; showSaveProfileDialog = true },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                } else                 AppPreferenceGroup {
                    AppPreference(
                        icon = rememberSettingsVector(R.drawable.ph_download_simple_24, R.drawable.ms_download_fill_24),
                        title = stringResource(R.string.w16a_shr_export_file),
                        subtitle = if (uiState.includeDeviceDebug) {
                            stringResource(R.string.w16a_shr_export_file_dbg)
                        } else {
                            stringResource(R.string.w16a_shr_export_file_sub)
                        },
                        onClick = if (!uiState.isBusy) ({
                            exportLauncher.launch(
                                buildSettingsShareFileName(
                                    appVersion = BuildConfig.VERSION_NAME,
                                    epochMs = System.currentTimeMillis()
                                )
                            )
                        }) else null,
                        iconTint = AppContentColors.secondaryText()
                    )
                    AppPreferenceDivider(startIndent = 66.dp)
                    AppPreference(
                        icon = rememberSettingsVector(R.drawable.ph_share_network_24, R.drawable.ms_share_fill_24),
                        title = stringResource(R.string.w16a_shr_share_file),
                        subtitle = stringResource(R.string.w16a_shr_share_file_sub),
                        onClick = if (!uiState.isBusy) ({ viewModel.prepareShare() }) else null,
                        iconTint = AppContentColors.secondaryText()
                    )
                    AppPreferenceDivider(startIndent = 66.dp)
                    AppPreference(
                        icon = rememberSettingsVector(R.drawable.ph_file_arrow_up_24, R.drawable.ms_upload_file_fill_24),
                        title = stringResource(R.string.w15_sub_import_file),
                        subtitle = stringResource(R.string.w16a_shr_import_sub),
                        onClick = if (!uiState.isBusy) ({ importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }) else null,
                        iconTint = AppContentColors.secondaryText()
                    )
                }
            }

            item {
                AppPreferenceSectionTitle(stringResource(R.string.w16a_shr_local_profiles))
                AppPreferenceGroup {
                    if (com.android.purebilibili.core.theme.LocalAppUiStyle.current != com.android.purebilibili.core.theme.AppUiStyle.MATERIAL3) {
                        AppPreference(
                            icon = rememberSettingsVector(R.drawable.ph_archive_24, R.drawable.ms_download_fill_24),
                            title = stringResource(R.string.w16a_shr_save_profile),
                            subtitle = stringResource(R.string.w16a_shr_save_prof_sub),
                            onClick = if (!uiState.isBusy) ({
                                profileName = ""
                                showSaveProfileDialog = true
                            }) else null,
                            iconTint = AppContentColors.secondaryText(),
                        )
                    }
                    if (com.android.purebilibili.core.theme.LocalAppUiStyle.current == com.android.purebilibili.core.theme.AppUiStyle.MATERIAL3 && uiState.savedProfiles.isEmpty()) {
                        com.android.purebilibili.core.ui.components.AppText(
                            stringResource(R.string.w16a_shr_no_profiles),
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText(),
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                    val deleteIcon = rememberSettingsVector(R.drawable.ph_trash_24, R.drawable.ms_delete_outline_24)
                    val tapRestoreText = stringResource(R.string.w16a_shr_tap_restore)
                    val deleteLabel = stringResource(R.string.w11_delete)
                    uiState.savedProfiles.forEachIndexed { index, profile ->
                        if (index > 0 || com.android.purebilibili.core.theme.LocalAppUiStyle.current != com.android.purebilibili.core.theme.AppUiStyle.MATERIAL3) {
                            AppPreferenceDivider(startIndent = 66.dp)
                        }
                        val savedTimeText = remember(profile.exportedAtIso) {
                            formatSavedProfileTimestamp(profile.exportedAtIso)
                        }
                        AppPreference(
                            icon = rememberSettingsVector(
                                settingsIconResource(R.drawable.ph_arrow_u_down_left_24, R.drawable.ms_restore_24),
                            ),
                            title = profile.name,
                            subtitle = if (savedTimeText != null) {
                                stringResource(R.string.w20_shr_saved_at_tap_restore_fmt, savedTimeText, tapRestoreText)
                            } else {
                                tapRestoreText
                            },
                            onClick = if (!uiState.isBusy) ({ pendingRestoreProfile = profile }) else null,
                            iconTint = AppContentColors.secondaryText(),
                            showChevron = false,
                            trailingContent = {
                                AppIconButton(
                                    enabled = !uiState.isBusy,
                                    onClick = { pendingDeleteProfile = profile },
                                ) {
                                    AppIcon(
                                        imageVector = deleteIcon,
                                        contentDescription = "$deleteLabel ${profile.name}",
                                        tint = AppContentColors.error(),
                                    )
                                }
                            },
                        )
                    }
                }
            }

            item {
                AppPreferenceSectionTitle(stringResource(R.string.w16a_shr_file_fmt))
                AppPreferenceGroup {
                    AppPreference(
                        icon = rememberSettingsVector(R.drawable.ph_brackets_curly_24, R.drawable.ms_data_object_fill_24),
                        title = stringResource(R.string.w16a_shr_json_pkg),
                        subtitle = stringResource(R.string.w16a_shr_json_pkg_desc),
                        value = stringResource(R.string.w16a_shr_schema_ver_fmt, SETTINGS_SHARE_SCHEMA_VERSION),
                        onClick = null,
                        iconTint = AppContentColors.secondaryText(),
                        showChevron = false
                    )
                }
            }
            }

            if (uiState.isBusy) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    AdaptiveLoadingIndicator()
                }
            }
        }
    }

    val pendingImportSession = uiState.pendingImportSession
    if (showSaveProfileDialog) {
        val trimmedName = profileName.trim()
        val matchingProfile = remember(trimmedName, uiState.savedProfiles) {
            if (trimmedName.isBlank()) null
            else uiState.savedProfiles.firstOrNull { it.name.trim() == trimmedName }
        }
        val matchingTime = remember(matchingProfile?.exportedAtIso) {
            matchingProfile?.exportedAtIso?.let(::formatSavedProfileTimestamp)
        }
        AppAlertDialog(
            onDismissRequest = { showSaveProfileDialog = false },
            title = { AppText(stringResource(R.string.w16a_shr_save_dlg_title)) },
            text = {
                Column {
                    AppTextField(
                        value = profileName,
                        onValueChange = { profileName = it.take(80) },
                        label = localizedString(R.string.w16a_shr_prof_name_lbl, "配置名称"),
                        placeholder = stringResource(R.string.w16a_shr_prof_name_hint),
                        singleLine = true,
                    )
                    if (matchingProfile != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        AppText(
                            text = if (matchingTime != null) {
                                stringResource(R.string.w20_shr_overwrite_hint_time_fmt, matchingTime)
                            } else {
                                stringResource(R.string.w20_shr_overwrite_hint)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.warning(),
                        )
                    }
                }
            },
            confirmButton = {
                AppDialogAction(
                    enabled = trimmedName.isNotBlank(),
                    onClick = {
                        viewModel.saveCurrentProfile(
                            name = trimmedName,
                            overwriteProfile = matchingProfile,
                        )
                        showSaveProfileDialog = false
                    },
                ) {
                    AppText(
                        if (matchingProfile != null) stringResource(R.string.w20_shr_overwrite_save)
                        else stringResource(R.string.w11_save)
                    )
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { showSaveProfileDialog = false }) {
                    AppText(cancelLabel)
                }
            },
        )
    }
    pendingRestoreProfile?.let { profile ->
        val savedTimeText = remember(profile.exportedAtIso) {
            formatSavedProfileTimestamp(profile.exportedAtIso)
        }
        AppAlertDialog(
            onDismissRequest = { pendingRestoreProfile = null },
            title = { AppText(profile.name) },
            text = {
                AppText(
                    if (savedTimeText != null) {
                        stringResource(
                            R.string.w20_shr_saved_at_restore_dlg_fmt,
                            savedTimeText,
                            stringResource(R.string.w16a_shr_tap_restore),
                        )
                    } else {
                        stringResource(R.string.w16a_shr_tap_restore)
                    }
                )
            },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        pendingRestoreProfile = null
                        viewModel.restoreSavedProfile(profile)
                    },
                ) { AppText(stringResource(R.string.w11_confirm)) }
            },
            dismissButton = {
                AppDialogAction(onClick = { pendingRestoreProfile = null }) {
                    AppText(cancelLabel)
                }
            },
        )
    }
    pendingDeleteProfile?.let { profile ->
        val savedTimeText = remember(profile.exportedAtIso) {
            formatSavedProfileTimestamp(profile.exportedAtIso)
        }
        AppAlertDialog(
            onDismissRequest = { pendingDeleteProfile = null },
            title = { AppText(stringResource(R.string.w20_shr_del_dlg_title)) },
            text = {
                AppText(
                    if (savedTimeText != null) {
                        stringResource(R.string.w20_shr_del_dlg_msg_time_fmt, profile.name, savedTimeText)
                    } else {
                        stringResource(R.string.w20_shr_del_dlg_msg_fmt, profile.name)
                    }
                )
            },
            confirmButton = {
                AppDialogAction(
                    tone = AppDialogActionTone.DESTRUCTIVE,
                    onClick = {
                        pendingDeleteProfile = null
                        viewModel.deleteSavedProfile(profile)
                    },
                ) { AppText(stringResource(R.string.w11_delete)) }
            },
            dismissButton = {
                AppDialogAction(onClick = { pendingDeleteProfile = null }) {
                    AppText(cancelLabel)
                }
            },
        )
    }
    if (pendingImportSession != null) {
        var showRawKeys by remember(pendingImportSession) { mutableStateOf(false) }
        AppAlertDialog(
            onDismissRequest = { viewModel.dismissImportPreview() },
            title = {
                AppText(
                    text = localizedString(R.string.w16a_shr_import_dlg_title, "导入设置"),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AppText(
                        text = buildImportPreviewSummary(pendingImportSession),
                        color = AppContentColors.secondaryText()
                    )
                    if (showRawKeys && pendingImportSession.preview.skippedKeys.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        AppText(
                            text = pendingImportSession.preview.skippedKeys.joinToString(separator = "\n"),
                            color = AppContentColors.secondaryText()
                        )
                    }
                }
            },
            confirmButton = {
                AppDialogAction(onClick = { viewModel.confirmImport() }) {
                    AppText(importConfirmLabel)
                }
            },
            dismissButton = {
                AppDialogAction(
                    onClick = {
                        if (pendingImportSession.preview.skippedKeys.isNotEmpty() && !showRawKeys) {
                            showRawKeys = true
                        } else {
                            viewModel.dismissImportPreview()
                        }
                    }
                ) {
                    AppText(
                        if (pendingImportSession.preview.skippedKeys.isNotEmpty() && !showRawKeys) {
                            viewSkippedLabel
                        } else {
                            cancelLabel
                        }
                    )
                }
            }
        )
    }
}

private val SAVED_PROFILE_TIME_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

internal fun formatSavedProfileTimestamp(
    exportedAtIso: String,
    zoneId: ZoneId = ZoneId.systemDefault(),
): String? {
    val trimmed = exportedAtIso.trim()
    if (trimmed.isEmpty()) return null
    return runCatching {
        Instant.parse(trimmed).atZone(zoneId).format(SAVED_PROFILE_TIME_FORMATTER)
    }.getOrNull()
}

private fun buildImportPreviewSummary(session: SettingsShareImportSession): String {
    val sectionSummary = session.preview.importableSections
        .joinToString(separator = " / ") { it.label }
        .ifBlank { localizedString(R.string.w16a_shr_no_import_sec, "无可导入分类") }
    val skippedCount = session.preview.skippedKeys.size
    val skippedSummary = if (skippedCount > 0) {
        localizedString(R.string.w16a_shr_skip_cnt_fmt, "将跳过 $skippedCount 项本机专属或未知配置", skippedCount)
    } else {
        localizedString(R.string.w16a_shr_skip_none, "没有需要跳过的项目")
    }
    return buildString {
        appendLine(localizedString(R.string.w16a_shr_prev_name_fmt, "配置名：${session.profile.profileName}", session.profile.profileName))
        appendLine(localizedString(R.string.w16a_shr_prev_ver_fmt, "来源版本：${session.profile.appVersion}", session.profile.appVersion))
        appendLine(localizedString(R.string.w16a_shr_prev_time_fmt, "导出时间：${session.profile.exportedAtIso}", session.profile.exportedAtIso))
        appendLine(localizedString(R.string.w16a_shr_prev_secs_fmt, "可导入分类：$sectionSummary", sectionSummary))
        append(skippedSummary)
    }.trim()
}
