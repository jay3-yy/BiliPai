package com.android.purebilibili.feature.settings.share

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

data class SettingsShareUiState(
    val isBusy: Boolean = false,
    val statusMessage: String? = null,
    val pendingImportSession: SettingsShareImportSession? = null,
    val pendingShareUri: Uri? = null,
    /** 导出时附带设备/显示调试信息，默认开启供 UI 问题排查。 */
    val includeDeviceDebug: Boolean = true,
    val savedProfiles: ImmutableList<SavedSettingsProfile> = persistentListOf(),
)

class SettingsShareViewModel(
    application: Application,
    private val service: SettingsShareServiceContract =
        SettingsShareService(application.applicationContext)
) : AndroidViewModel(application) {

    constructor(application: Application) : this(
        application = application,
        service = SettingsShareService(application.applicationContext)
    )

    private val _uiState = MutableStateFlow(SettingsShareUiState())
    val uiState: StateFlow<SettingsShareUiState> = _uiState.asStateFlow()

    fun clearStatus() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun setIncludeDeviceDebug(enabled: Boolean) {
        _uiState.update { it.copy(includeDeviceDebug = enabled) }
    }

    fun loadSavedProfiles() {
        viewModelScope.launch {
            service.listSavedProfiles().onSuccess { profiles ->
                val immutableProfiles = profiles.toImmutableList()
                _uiState.update { it.copy(savedProfiles = immutableProfiles) }
            }
        }
    }

    fun saveCurrentProfile(
        name: String,
        overwriteProfile: SavedSettingsProfile? = null,
    ) {
        val isOverwrite = overwriteProfile != null
        runAction(localizedString(R.string.w16a_shr_saving, "正在保存配置…"), localizedString(R.string.w16a_shr_save_fail, "保存配置失败，请稍后重试")) {
            service.saveCurrentProfile(
                name = name,
                overwriteFileName = overwriteProfile?.fileName,
            ).fold(
                onSuccess = { profile ->
                    _uiState.update { current ->
                        val updatedProfiles = (listOf(profile) + current.savedProfiles
                            .filterNot { it.fileName == profile.fileName })
                            .sortedByDescending { it.exportedAtIso }
                            .toImmutableList()
                        current.copy(
                            savedProfiles = updatedProfiles,
                            statusMessage = if (isOverwrite) {
                                localizedString(R.string.w20_shr_overwritten_fmt, "已覆盖配置：${profile.name}", profile.name)
                            } else {
                                localizedString(R.string.w16a_shr_saved_fmt, "已保存配置：${profile.name}", profile.name)
                            },
                        )
                    }
                },
                onFailure = { error ->
                    if (error is kotlinx.coroutines.CancellationException) throw error
                    _uiState.update {
                        it.copy(statusMessage = error.message ?: localizedString(R.string.w16a_shr_save_fail, "保存配置失败，请稍后重试"))
                    }
                },
            )
        }
    }

    fun deleteSavedProfile(profile: SavedSettingsProfile) {
        runAction(
            localizedString(R.string.w20_shr_deleting, "正在删除配置…"),
            localizedString(R.string.w20_shr_del_fail, "删除配置失败，请稍后重试"),
        ) {
            service.deleteSavedProfile(profile).fold(
                onSuccess = {
                    _uiState.update { current ->
                        current.copy(
                            savedProfiles = current.savedProfiles
                                .filterNot { it.fileName == profile.fileName }
                                .toImmutableList(),
                            statusMessage = localizedString(R.string.w20_shr_deleted_fmt, "已删除配置：${profile.name}", profile.name),
                        )
                    }
                },
                onFailure = { error ->
                    if (error is kotlinx.coroutines.CancellationException) throw error
                    _uiState.update {
                        it.copy(statusMessage = error.message ?: localizedString(R.string.w20_shr_del_fail, "删除配置失败，请稍后重试"))
                    }
                },
            )
        }
    }

    fun restoreSavedProfile(profile: SavedSettingsProfile) {
        runAction(localizedString(R.string.w16a_shr_restoring, "正在恢复配置…"), localizedString(R.string.w16a_shr_rest_fail, "恢复配置失败，请稍后重试")) {
            service.restoreSavedProfile(profile).fold(
                onSuccess = { result ->
                    _uiState.update {
                        it.copy(statusMessage = localizedString(R.string.w16a_shr_restored_fmt, "已恢复 ${profile.name}（${result.appliedKeys.size} 项）", profile.name, result.appliedKeys.size))
                    }
                },
                onFailure = { error ->
                    if (error is kotlinx.coroutines.CancellationException) throw error
                    _uiState.update {
                        it.copy(statusMessage = error.message ?: localizedString(R.string.w16a_shr_rest_fail, "恢复配置失败，请稍后重试"))
                    }
                },
            )
        }
    }

    fun exportToUri(uri: Uri) {
        val includeDeviceDebug = _uiState.value.includeDeviceDebug
        runAction(
            loadingMessage = localizedString(R.string.w16a_shr_exporting, "正在导出设置…"),
            fallbackError = localizedString(R.string.vp_ov_export_failed, "导出失败，请稍后重试")
        ) {
            service.exportToUri(uri = uri, includeDeviceDebug = includeDeviceDebug)
                .fold(
                    onSuccess = {
                        _uiState.update {
                            it.copy(
                                statusMessage = if (includeDeviceDebug) {
                                    localizedString(R.string.w16a_shr_exported_dbg, "已导出设置文件（含设备调试信息）")
                                } else {
                                    localizedString(R.string.w16a_shr_exported, "已导出设置文件")
                                },
                                pendingShareUri = null
                            )
                        }
                    },
                    onFailure = { error ->
                        if (error is kotlinx.coroutines.CancellationException) throw error
                        _uiState.update {
                            it.copy(statusMessage = error.message ?: localizedString(R.string.vp_ov_export_failed, "导出失败，请稍后重试"))
                        }
                    }
                )
        }
    }

    fun prepareShare() {
        val includeDeviceDebug = _uiState.value.includeDeviceDebug
        runAction(
            loadingMessage = localizedString(R.string.w16a_shr_sharing, "正在生成分享文件…"),
            fallbackError = localizedString(R.string.w16a_shr_share_fail, "分享文件生成失败，请稍后重试")
        ) {
            service.createShareUri(includeDeviceDebug = includeDeviceDebug)
                .fold(
                    onSuccess = { uri ->
                        _uiState.update {
                            it.copy(
                                pendingShareUri = uri,
                                statusMessage = if (includeDeviceDebug) {
                                    localizedString(R.string.w16a_shr_shared_dbg, "已生成分享文件（含设备调试信息）")
                                } else {
                                    localizedString(R.string.w16a_shr_shared, "已生成分享文件")
                                }
                            )
                        }
                    },
                    onFailure = { error ->
                        if (error is kotlinx.coroutines.CancellationException) throw error
                        _uiState.update {
                            it.copy(statusMessage = error.message ?: localizedString(R.string.w16a_shr_share_fail, "分享文件生成失败，请稍后重试"))
                        }
                    }
                )
        }
    }

    fun consumeShareUri(expectedUri: Uri? = null) {
        _uiState.update {
            if (expectedUri == null || it.pendingShareUri == expectedUri) {
                it.copy(pendingShareUri = null)
            } else {
                it
            }
        }
    }

    fun loadImportPreview(uri: Uri) {
        runAction(
            loadingMessage = localizedString(R.string.w16a_shr_reading, "正在读取设置文件…"),
            fallbackError = localizedString(R.string.w16a_shr_read_fail, "导入文件读取失败，请检查文件内容")
        ) {
            service.readImportSession(uri)
                .fold(
                    onSuccess = { session ->
                        _uiState.update {
                            it.copy(
                                pendingImportSession = session,
                                statusMessage = null
                            )
                        }
                    },
                    onFailure = { error ->
                        if (error is kotlinx.coroutines.CancellationException) throw error
                        _uiState.update {
                            it.copy(
                                pendingImportSession = null,
                                statusMessage = error.message ?: localizedString(R.string.w16a_shr_read_fail, "导入文件读取失败，请检查文件内容")
                            )
                        }
                    }
                )
        }
    }

    fun dismissImportPreview() {
        _uiState.update { it.copy(pendingImportSession = null) }
    }

    fun confirmImport() {
        val session = _uiState.value.pendingImportSession ?: return
        runAction(
            loadingMessage = localizedString(R.string.w16a_shr_applying, "正在应用设置…"),
            fallbackError = localizedString(R.string.w16a_shr_import_fail, "导入失败，请稍后重试")
        ) {
            service.applyImport(session)
                .fold(
                    onSuccess = { result ->
                        val appliedCount = result.appliedKeys.size
                        val skippedCount = result.skippedKeys.size
                        _uiState.update {
                            it.copy(
                                pendingImportSession = null,
                                statusMessage = buildImportStatusMessage(appliedCount, skippedCount)
                            )
                        }
                    },
                    onFailure = { error ->
                        if (error is kotlinx.coroutines.CancellationException) throw error
                        _uiState.update {
                            it.copy(statusMessage = error.message ?: localizedString(R.string.w16a_shr_import_fail, "导入失败，请稍后重试"))
                        }
                    }
                )
        }
    }

    internal fun setPendingImportSessionForTest(session: SettingsShareImportSession?) {
        _uiState.update { it.copy(pendingImportSession = session) }
    }

    private fun runAction(
        loadingMessage: String,
        fallbackError: String,
        action: suspend () -> Unit
    ) {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    statusMessage = loadingMessage
                )
            }
            try {
                action()
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(statusMessage = error.message ?: fallbackError)
                }
            } finally {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }
}

internal class SettingsShareViewModelFactory(
    private val application: Application
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SettingsShareViewModel::class.java)) {
            return SettingsShareViewModel(application) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

private fun buildImportStatusMessage(appliedCount: Int, skippedCount: Int): String {
    return if (skippedCount > 0) {
        localizedString(R.string.w16a_shr_imp_skip_fmt, "已导入 $appliedCount 项设置，已跳过 $skippedCount 项", appliedCount, skippedCount)
    } else {
        localizedString(R.string.w16a_shr_imp_cnt_fmt, "已导入 $appliedCount 项设置", appliedCount)
    }
}
