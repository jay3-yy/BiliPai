package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.appElasticPress

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.resolveAppContentDialogLayoutPolicy
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppLinearProgressIndicator
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.ui.AppDialogAction

/** Unified adaptive update dialog backed by [AppAlertDialog] and design-system facades. */
@Composable
internal fun Material3AppUpdateDialog(
    state: AppUpdateDialogState,
    actions: AppUpdateDialogActions,
    contentScrollState: ScrollState,
) {
    val isDownloading = state.downloadState.isActiveDownload()
    AppAlertDialog(
        onDismissRequest = actions.onDismissRequest,
        contentLayout = resolveAppContentDialogLayoutPolicy(),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    AppText(
                        text = if (state.showReleaseNotesOnly) stringResource(R.string.w16a_upd_changelog_title) else stringResource(R.string.w16a_upd_available_title),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    AppText(
                        text = stringResource(R.string.w16a_upd_ver_fmt, state.update.latestVersion),
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppContentColors.secondaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                AppIconButton(
                    onClick = actions.onDismissRequest,
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).appElasticPress(),
                ) {
                    AppIcon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = localizedString(R.string.w15_off, "关闭"),
                    )
                }
            }
        },
        text = {
            Material3UpdateContent(state = state, actions = actions, scrollState = contentScrollState)
        },
        confirmButton = {
            if (state.showPrimaryAction) {
                AppDialogAction(
                    onClick = actions.onPrimaryAction,
                    enabled = !isDownloading,
                    modifier = Modifier.appElasticPress(enabled = !isDownloading),
                ) {
                    AppText(
                        text = appUpdatePrimaryLabel(state.downloadState, state.hasAsset),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        },
        dismissButton = if (!state.showSecondaryAction) {
            null
        } else {
            {
                AppDialogAction(
                    onClick = if (isDownloading) {
                        actions.onCancelDownload
                    } else {
                        actions.onDismissRequest
                    },
                    modifier = Modifier.appElasticPress(),
                ) {
                    AppText(
                        text = if (isDownloading) stringResource(R.string.w16a_upd_cancel_dl) else stringResource(R.string.w10v_later),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        },
    )
}

@Composable
private fun Material3UpdateContent(
    state: AppUpdateDialogState,
    actions: AppUpdateDialogActions,
    scrollState: ScrollState,
    modifier: Modifier = Modifier,
) {
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val contentMaxHeightDp = remember(screenHeightDp) {
        resolveAppUpdateScrollableContentMaxHeight(
            screenHeightDp = screenHeightDp,
            heightFraction = 0.48f,
            minHeightDp = 180,
            maxHeightDp = 380,
        )
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // 容器高度受限时让出空间给下载渠道按钮，日志自身滚动。
                .weight(1f, fill = false)
                .heightIn(max = contentMaxHeightDp.dp)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (state.downloadState.status != AppUpdateDownloadStatus.IDLE) {
                Material3DownloadStatus(state = state.downloadState)
            }
            Material3VersionCard(state = state)
            Material3ReleaseNotes(releaseNotes = state.update.releaseNotes)
        }
        AppUpdateDownloadChannels(state = state, actions = actions)
    }
}

@Composable
private fun Material3VersionCard(
    state: AppUpdateDialogState,
    modifier: Modifier = Modifier,
) {
    AppSurface(
        modifier = modifier.fillMaxWidth(),
        shape = AppShapes.container(ContainerLevel.Card),
        color = AppSurfaceTokens.surfaceContainerHigh(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Material3VersionValue(
                    label = localizedString(R.string.w16a_upd_cur_ver, "当前版本"),
                    value = state.update.currentVersion,
                    modifier = Modifier.weight(1f),
                )
                Material3VersionValue(
                    label = localizedString(R.string.w16a_upd_target_ver, "更新至"),
                    value = state.update.latestVersion,
                    emphasized = true,
                    modifier = Modifier.weight(1f),
                )
            }
            state.preferredAssetName?.takeUnless { state.showReleaseNotesOnly }?.let { assetName ->
                AppText(
                    text = stringResource(R.string.w16a_upd_asset_fmt, assetName),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun Material3VersionValue(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        AppText(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = AppContentColors.secondaryText(),
            maxLines = 1,
        )
        AppText(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = if (emphasized) AppContentColors.accent() else AppContentColors.primaryText(),
            fontWeight = if (emphasized) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            softWrap = false,
        )
    }
}

@Composable
private fun Material3DownloadStatus(
    state: AppUpdateDownloadState,
    modifier: Modifier = Modifier,
) {
    AppSurface(
        modifier = modifier.fillMaxWidth(),
        shape = AppShapes.container(ContainerLevel.Card),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AppText(
                text = appUpdateStatusText(state),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            if (state.isActiveDownload()) {
                if (state.totalBytes > 0L) {
                    AppLinearProgressIndicator(
                        progress = { state.progress },
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    AppLinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
            if (state.status == AppUpdateDownloadStatus.COMPLETED) {
                AppText(
                    text = if (state.checksumProvided) {
                        stringResource(R.string.w16a_upd_sha_ok)
                    } else {
                        stringResource(R.string.w16a_upd_no_sha_info)
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun Material3ReleaseNotes(
    releaseNotes: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AppText(
            text = localizedString(R.string.about_current_release_title, "本次更新"),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        parseUpdateReleaseNotes(releaseNotes).forEach { block ->
            when (block) {
                is AppUpdateReleaseNotesBlock.Heading -> AppText(
                    text = block.text,
                    style = if (block.level == 1) {
                        MaterialTheme.typography.titleMedium
                    } else {
                        MaterialTheme.typography.titleSmall
                    },
                    fontWeight = FontWeight.SemiBold,
                )
                is AppUpdateReleaseNotesBlock.Bullet -> Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppText(text = "•", color = AppContentColors.accent())
                    AppText(
                        text = block.text,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppContentColors.secondaryText(),
                    )
                }
                AppUpdateReleaseNotesBlock.Divider -> AppHorizontalDivider()
                is AppUpdateReleaseNotesBlock.Paragraph -> AppText(
                    text = block.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppContentColors.secondaryText(),
                )
            }
        }
    }
}
