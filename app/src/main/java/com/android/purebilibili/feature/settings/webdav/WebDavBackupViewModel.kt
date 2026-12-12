package com.android.purebilibili.feature.settings.webdav

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.android.purebilibili.core.ui.AppStatusPillBus
import androidx.lifecycle.viewModelScope
import com.android.purebilibili.feature.settings.backup.AppBackupScope
import com.android.purebilibili.feature.settings.backup.formatBackupSize
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

data class WebDavBackupUiState(
    val config: WebDavBackupConfig = WebDavBackupConfig(),
    val selectedScopes: Set<AppBackupScope> = AppBackupScope.entries.toSet(),
    val remoteBackups: List<WebDavBackupEntry> = emptyList(),
    val pendingLocalRestore: LocalBackupInspectionSession? = null,
    val isBusy: Boolean = false,
    val statusMessage: String? = null,
    val restoreRequiresRestart: Boolean = false,
)

internal fun WebDavBackupConfig.sameRemote(other: WebDavBackupConfig): Boolean =
    baseUrl == other.baseUrl && remoteDir == other.remoteDir &&
        username == other.username && password == other.password

internal fun WebDavBackupUiState.withConfig(next: WebDavBackupConfig): WebDavBackupUiState =
    copy(config = next, remoteBackups = if (config.sameRemote(next)) remoteBackups else emptyList())

class WebDavBackupViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val service = WebDavBackupService(appContext)

    private val _uiState = MutableStateFlow(WebDavBackupUiState())
    val uiState: StateFlow<WebDavBackupUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            WebDavBackupStore.getConfig(appContext).collectLatest { config ->
                _uiState.update { it.withConfig(config) }
                WebDavAutoBackupScheduler.sync(appContext, config)
            }
        }
    }

    fun toggleScope(scope: AppBackupScope) {
        _uiState.update { current ->
            if (current.isBusy) return@update current
            val next = if (scope in current.selectedScopes) {
                if (current.selectedScopes.size <= 1) current.selectedScopes else current.selectedScopes - scope
            } else {
                current.selectedScopes + scope
            }
            current.copy(selectedScopes = next)
        }
    }

    fun saveConfig(config: WebDavBackupConfig) {
        viewModelScope.launch {
            WebDavBackupStore.setConfig(appContext, config)
            _uiState.update {
                it.copy(
                    statusMessage = localizedString(R.string.w16a_wd_vm_cfg_saved, "WebDAV 配置已保存"),
                    restoreRequiresRestart = false,
                )
            }
        }
    }

    fun setEnabled(enabled: Boolean) {
        viewModelScope.launch {
            WebDavBackupStore.setEnabled(appContext, enabled)
        }
    }

    fun setMaxRemoteBackups(maxRemoteBackups: Int) {
        viewModelScope.launch {
            WebDavBackupStore.setMaxRemoteBackups(appContext, maxRemoteBackups)
            val label = if (maxRemoteBackups <= 0) "不限制" else localizedString(R.string.w16a_wd_vm_keep_n_fmt, "保留最近 $maxRemoteBackups 份", maxRemoteBackups)
            _uiState.update {
                it.copy(
                    statusMessage = localizedString(R.string.w16a_wd_vm_keep_upd_fmt, "云端快照保留策略已更新：$label", label),
                    restoreRequiresRestart = false,
                )
            }
        }
    }

    fun clearStatus() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun dismissLocalRestore() {
        _uiState.update { it.copy(pendingLocalRestore = null) }
    }

    fun exportLocalBackup(uri: Uri) {
        val scopes = _uiState.value.selectedScopes
        runAction(localizedString(R.string.w16a_wd_vm_exporting_local, "正在导出本地备份…")) {
            service.exportLocalBackup(uri, scopes).fold(
                onSuccess = { exported ->
                    _uiState.update {
                        it.copy(
                            statusMessage = localizedString(R.string.w16a_wd_vm_exported_fmt, "已导出本地备份（${formatBackupSize(exported.sizeBytes)}）", formatBackupSize(exported.sizeBytes)),
                            restoreRequiresRestart = false,
                        )
                    }
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    _uiState.update {
                        it.copy(
                            statusMessage = error.message ?: localizedString(R.string.w16a_wd_vm_export_fail, "本地导出失败"),
                            restoreRequiresRestart = false,
                        )
                    }
                },
            )
        }
    }

    fun inspectLocalBackup(uri: Uri) {
        runAction(localizedString(R.string.w16a_wd_vm_verifying, "正在校验本地备份包…")) {
            service.inspectLocalBackup(uri).fold(
                onSuccess = { session ->
                    _uiState.update {
                        it.copy(
                            pendingLocalRestore = session,
                            statusMessage = localizedString(R.string.w16a_wd_vm_verified_fmt, "已识别 ${session.inspection.restorableEntryCount} 项可恢复数据，请确认恢复", session.inspection.restorableEntryCount),
                            restoreRequiresRestart = false,
                        )
                    }
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    _uiState.update {
                        it.copy(
                            pendingLocalRestore = null,
                            statusMessage = error.message ?: localizedString(R.string.w16a_wd_vm_read_fail, "读取本地备份失败"),
                            restoreRequiresRestart = false,
                        )
                    }
                },
            )
        }
    }

    fun confirmLocalRestore() {
        val session = _uiState.value.pendingLocalRestore ?: return
        val scopes = _uiState.value.selectedScopes
        runAction(localizedString(R.string.w16a_wd_vm_restoring_local, "正在从本地备份恢复…")) {
            service.restoreLocalBackup(session, scopes).fold(
                onSuccess = { report ->
                    _uiState.update {
                        it.copy(
                            pendingLocalRestore = null,
                            statusMessage = localizedString(R.string.w16a_wd_vm_restored_fmt, "已恢复 ${report.restoredCount} 项数据，重启应用后生效", report.restoredCount),
                            restoreRequiresRestart = true,
                        )
                    }
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    _uiState.update {
                        it.copy(
                            pendingLocalRestore = null,
                            statusMessage = error.message ?: localizedString(R.string.w16a_wd_vm_rest_local_fail, "本地恢复失败"),
                            restoreRequiresRestart = false,
                        )
                    }
                },
            )
        }
    }

    fun testConnection() {
        val config = _uiState.value.config
        runAction(localizedString(R.string.w16a_wd_vm_testing, "正在测试连接…")) {
            service.testConnection(config).fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            statusMessage = localizedString(R.string.w16a_wd_vm_conn_ok, "连接成功"),
                            restoreRequiresRestart = false,
                        )
                    }
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    _uiState.update {
                        it.copy(
                            statusMessage = error.message ?: localizedString(R.string.w16a_wd_vm_conn_fail, "连接失败"),
                            restoreRequiresRestart = false,
                        )
                    }
                },
            )
        }
    }

    fun refreshRemoteBackups() {
        val config = _uiState.value.config
        runAction(localizedString(R.string.w16a_wd_vm_listing, "正在读取远端备份…")) {
            service.listBackups(config).fold(
                onSuccess = { list ->
                    _uiState.update {
                        if (!it.config.sameRemote(config)) return@update it
                        it.copy(
                            remoteBackups = list,
                            statusMessage = if (list.isEmpty()) "远端暂无备份" else localizedString(R.string.w16a_wd_vm_list_fmt, "已读取 ${list.size} 条云端备份", list.size),
                            restoreRequiresRestart = false,
                        )
                    }
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    _uiState.update {
                        it.copy(
                            statusMessage = error.message ?: localizedString(R.string.w16a_wd_vm_list_fail, "读取失败"),
                            restoreRequiresRestart = false,
                        )
                    }
                },
            )
        }
    }

    fun backupNow() {
        val config = _uiState.value.config
        val scopes = _uiState.value.selectedScopes
        runAction(localizedString(R.string.w16a_wd_vm_uploading, "正在上传云端备份…")) {
            service.backupNow(config, scopes).fold(
                onSuccess = { entry ->
                    _uiState.update { current ->
                        if (!current.config.sameRemote(config)) return@update current
                        val sorted = (listOf(entry) + current.remoteBackups)
                            .distinctBy { it.fileName }
                            .sortedByDescending { it.lastModifiedEpochMs }
                        val merged = if (config.maxRemoteBackups > 0) {
                            sorted.take(config.maxRemoteBackups)
                        } else {
                            sorted
                        }
                        current.copy(
                            remoteBackups = merged,
                            statusMessage = localizedString(R.string.w16a_wd_vm_uploaded_fmt, "云端备份完成：${entry.fileName}（${formatBackupSize(entry.sizeBytes)}）", entry.fileName, formatBackupSize(entry.sizeBytes)),
                            restoreRequiresRestart = false,
                        )
                    }
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    _uiState.update {
                        it.copy(
                            statusMessage = error.message ?: localizedString(R.string.w16a_wd_vm_upload_fail, "云端备份失败"),
                            restoreRequiresRestart = false,
                        )
                    }
                },
            )
        }
    }

    fun restoreLatest() {
        val config = _uiState.value.config
        val scopes = _uiState.value.selectedScopes
        runAction(localizedString(R.string.w16a_wd_vm_rest_latest, "正在恢复最新云端备份…")) {
            service.restoreLatest(config, scopes).fold(
                onSuccess = { entry ->
                    _uiState.update {
                        it.copy(
                            statusMessage = localizedString(R.string.w16a_wd_vm_rest_done_fmt, "恢复完成：${entry.fileName}，重启应用后生效", entry.fileName),
                            restoreRequiresRestart = true,
                        )
                    }
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    _uiState.update {
                        it.copy(
                            statusMessage = error.message ?: localizedString(R.string.w16a_wd_vm_rest_fail, "恢复失败"),
                            restoreRequiresRestart = false,
                        )
                    }
                },
            )
        }
    }

    fun restoreRemoteBackup(entry: WebDavBackupEntry) {
        val state = _uiState.value
        if (entry !in state.remoteBackups) return
        val config = state.config
        val scopes = state.selectedScopes
        runAction(localizedString(R.string.w16a_wd_vm_rest_name_fmt, "正在恢复 ${entry.fileName}…", entry.fileName)) {
            service.restoreEntry(config, entry, scopes).fold(
                onSuccess = { report ->
                    _uiState.update {
                        it.copy(
                            statusMessage = localizedString(R.string.w16a_wd_vm_rest_cnt_fmt, "已恢复 ${entry.fileName}（${report.restoredCount} 项），重启应用后生效", entry.fileName, report.restoredCount),
                            restoreRequiresRestart = true,
                        )
                    }
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    _uiState.update {
                        it.copy(
                            statusMessage = error.message ?: localizedString(R.string.w16a_wd_vm_rest_fail, "恢复失败"),
                            restoreRequiresRestart = false,
                        )
                    }
                },
            )
        }
    }

    fun deleteRemoteBackup(entry: WebDavBackupEntry) {
        val state = _uiState.value
        if (entry !in state.remoteBackups) return
        val config = state.config
        runAction(localizedString(R.string.w16a_wd_vm_del_name_fmt, "正在删除 ${entry.fileName}…", entry.fileName)) {
            service.deleteBackup(config, entry).fold(
                onSuccess = {
                    _uiState.update { current ->
                        if (!current.config.sameRemote(config)) return@update current
                        current.copy(
                            remoteBackups = current.remoteBackups - entry,
                            statusMessage = localizedString(R.string.w16a_wd_vm_deleted_fmt, "已删除云端备份：${entry.fileName}", entry.fileName),
                            restoreRequiresRestart = false,
                        )
                    }
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    _uiState.update {
                        it.copy(
                            statusMessage = error.message ?: localizedString(R.string.w11_delete_failed, "删除失败"),
                            restoreRequiresRestart = false,
                        )
                    }
                },
            )
        }
    }

    private fun runAction(loadingMessage: String, action: suspend () -> Unit) {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    statusMessage = loadingMessage,
                    restoreRequiresRestart = false,
                )
            }
            AppStatusPillBus.loading(loadingMessage, replaceKey = "webdav_backup_action")
            var completed = false
            try {
                action()
                completed = true
            } finally {
                _uiState.update { it.copy(isBusy = false) }
                val finalMessage = _uiState.value.statusMessage
                if (completed && !finalMessage.isNullOrBlank() && finalMessage != loadingMessage) {
                    AppStatusPillBus.showOrToast(
                        context = appContext,
                        message = finalMessage,
                        replaceKey = "webdav_backup_action",
                    )
                } else {
                    AppStatusPillBus.dismiss()
                }
            }
        }
    }
}

internal class WebDavBackupViewModelFactory(
    private val application: Application
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(WebDavBackupViewModel::class.java)) {
            return WebDavBackupViewModel(application) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
