package com.android.purebilibili.feature.settings
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import kotlinx.coroutines.launch
import java.io.File
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString
import com.android.purebilibili.core.ui.AppStatusPillBus

internal const val GITHUB_RELEASE_DOWNLOAD_URL = "https://github.com/jay3-yy/BiliPai/releases/latest"
internal const val GITHUB_TEST_DOWNLOAD_URL = "https://github.com/jay3-yy/BiliPai/releases"

/** Owns update state and delegates rendering to the active theme's native dialog. */
@Composable
internal fun AppUpdateDialogHost(
    update: AppUpdateCheckResult,
    showReleaseNotesOnly: Boolean = false,
    onDismissRequest: () -> Unit,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val preferredAsset = remember(update.assets) { selectPreferredAppUpdateAsset(update.assets) }
    val expectedSha256 = remember(preferredAsset, update.buildMetadata) {
        preferredAsset?.let { resolveAppUpdateExpectedSha256(it, update.buildMetadata) }
    }
    val downloadState by remember(context, update.latestVersion, expectedSha256) {
        AppUpdateDownloadCoordinator.observeState(
            context = context,
            releaseVersion = update.latestVersion,
            checksumProvided = expectedSha256 != null,
        )
    }.collectAsStateWithLifecycle(initialValue = AppUpdateDownloadState())
    val mirrorPreference = rememberAppUpdateMirrorPreference()
    var mirrorSource by remember(mirrorPreference.source) { mutableStateOf(mirrorPreference.source) }
    var editCustomMirror by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val contentScrollState = rememberScrollState()

    fun installIfReady(): Boolean {
        val completedFile = downloadState.filePath
            ?.takeIf { downloadState.status == AppUpdateDownloadStatus.COMPLETED }
            ?.let(::File)
            ?.takeIf(File::exists)
            ?: return false
        val action = installDownloadedAppUpdate(context, completedFile)
        if (action == AppUpdateInstallAction.OPEN_UNKNOWN_SOURCES_SETTINGS) {
            AppStatusPillBus.showOrToast(context, localizedString(R.string.w8s_update_install_unknown_sources, "请先允许安装未知来源应用"))
        }
        return true
    }

    fun startMirrorDownload(customPrefix: String) {
        val asset = preferredAsset ?: return
        val mirrorUrl = resolveAppUpdateMirrorUrl(mirrorSource, customPrefix, asset.downloadUrl)
        if (mirrorUrl == null || !isAppUpdateSha256(expectedSha256)) {
            AppStatusPillBus.showOrToast(context, localizedString(R.string.w16a_upd_mir_no_verify, "此版本无法校验镜像下载，请使用 GitHub 下载"))
            return
        }
        AppUpdateDownloadCoordinator.enqueue(
            context = context,
            asset = asset,
            releaseVersion = update.latestVersion,
            expectedSha256 = expectedSha256,
            mirrorUrl = mirrorUrl,
        )
        scope.launch { contentScrollState.animateScrollTo(0) }
    }

    val onPrimaryAction: () -> Unit = {
        if (!installIfReady()) {
            if (preferredAsset != null) {
                val primaryMirrorUrl = resolvePrimaryAppUpdateMirrorUrl(
                    mirrorEnabled = mirrorPreference.enabled,
                    source = mirrorSource,
                    customPrefix = mirrorPreference.customPrefix,
                    assetUrl = preferredAsset.downloadUrl,
                    expectedSha256 = expectedSha256,
                )
                AppUpdateDownloadCoordinator.enqueue(
                    context = context,
                    asset = preferredAsset,
                    releaseVersion = update.latestVersion,
                    expectedSha256 = expectedSha256,
                    mirrorUrl = primaryMirrorUrl,
                )
            } else {
                uriHandler.openUri(update.releaseUrl)
            }
        }
    }
    val dialogState = AppUpdateDialogState(
        update = update,
        downloadState = downloadState,
        preferredAssetName = preferredAsset?.name,
        hasAsset = preferredAsset != null,
        showReleaseNotesOnly = showReleaseNotesOnly,
        mirrorEnabled = mirrorPreference.enabled,
        mirrorSource = mirrorSource,
    )
    val actions = AppUpdateDialogActions(
        onPrimaryAction = onPrimaryAction,
        onCancelDownload = { AppUpdateDownloadCoordinator.cancel(context) },
        onOpenRelease = { uriHandler.openUri(GITHUB_RELEASE_DOWNLOAD_URL) },
        onOpenTestRelease = { uriHandler.openUri(GITHUB_TEST_DOWNLOAD_URL) },
        onMirrorSelect = { mirrorSource = it },
        onMirrorAction = {
            if (mirrorSource == AppUpdateMirror.CUSTOM && mirrorPreference.customPrefix.isEmpty()) {
                editCustomMirror = true
            } else {
                startMirrorDownload(mirrorPreference.customPrefix)
            }
        },
        onDismissRequest = onDismissRequest,
    )

    when (LocalAppUiStyle.current) {
        AppUiStyle.MATERIAL3 -> Material3AppUpdateDialog(dialogState, actions, contentScrollState)
        AppUiStyle.MIUIX -> MiuixAppUpdateDialog(dialogState, actions, contentScrollState)
    }
    if (editCustomMirror) {
        AppUpdateCustomMirrorDialog(
            initialPrefix = mirrorPreference.customPrefix,
            onConfirm = { prefix ->
                editCustomMirror = false
                scope.launch { SettingsManager.setAppUpdateCustomMirror(context, prefix, useAsDefault = false) }
                startMirrorDownload(prefix)
            },
            onDismiss = { editCustomMirror = false },
        )
    }
}

internal data class AppUpdateDialogState(
    val update: AppUpdateCheckResult,
    val downloadState: AppUpdateDownloadState,
    val preferredAssetName: String?,
    val hasAsset: Boolean,
    val showReleaseNotesOnly: Boolean,
    val mirrorEnabled: Boolean,
    val mirrorSource: AppUpdateMirror,
) {
    val showPrimaryAction: Boolean get() = !showReleaseNotesOnly || hasAsset
    val showSecondaryAction: Boolean get() = !showReleaseNotesOnly || downloadState.isActiveDownload()
}

internal data class AppUpdateDialogActions(
    val onPrimaryAction: () -> Unit,
    val onCancelDownload: () -> Unit,
    val onOpenRelease: () -> Unit,
    val onOpenTestRelease: () -> Unit,
    val onMirrorSelect: (AppUpdateMirror) -> Unit,
    val onMirrorAction: () -> Unit,
    val onDismissRequest: () -> Unit,
)

internal fun appUpdatePrimaryLabel(state: AppUpdateDownloadState, hasAsset: Boolean): String = when {
    state.status == AppUpdateDownloadStatus.COMPLETED -> localizedString(R.string.w8s_update_install, "安装更新")
    state.status == AppUpdateDownloadStatus.QUEUED -> localizedString(R.string.w16a_upd_wait_dl, "等待下载")
    state.status == AppUpdateDownloadStatus.DOWNLOADING -> localizedString(R.string.sm_dl_status_downloading, "下载中")
    !hasAsset -> localizedString(R.string.w8s_update_go_download, "前往下载")
    else -> localizedString(R.string.w16a_upd_download, "下载更新")
}

internal fun appUpdateStatusText(state: AppUpdateDownloadState): String = when (state.status) {
    AppUpdateDownloadStatus.QUEUED -> localizedString(R.string.w8s_update_queued, "等待网络后开始下载")
    AppUpdateDownloadStatus.DOWNLOADING -> {
        val label = if (state.usedGitHubFallback) localizedString(R.string.w16a_upd_sw_gh, "已切换到 GitHub 下载") else localizedString(R.string.w16a_upd_downloading, "正在下载")
        "$label · ${(state.progress * 100).toInt()}%"
    }
    AppUpdateDownloadStatus.COMPLETED ->
        if (state.usedGitHubFallback) localizedString(R.string.w16a_upd_done_gh, "已从 GitHub 下载，可以安装") else localizedString(R.string.w16a_upd_done, "下载完成，可以安装")
    AppUpdateDownloadStatus.FAILED -> state.errorMessage ?: localizedString(R.string.w16a_upd_fail_retry, "下载失败，请稍后重试")
    AppUpdateDownloadStatus.IDLE -> ""
}

internal fun AppUpdateDownloadState.isActiveDownload(): Boolean {
    return status == AppUpdateDownloadStatus.DOWNLOADING || status == AppUpdateDownloadStatus.QUEUED
}
