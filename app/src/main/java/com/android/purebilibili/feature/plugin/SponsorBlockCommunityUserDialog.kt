package com.android.purebilibili.feature.plugin

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppHapticScene
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.AppTextField
import com.android.purebilibili.core.ui.components.appActionWithFeedback
import com.android.purebilibili.core.ui.components.appVerticalScroll
import com.android.purebilibili.core.ui.resolveAppContentDialogLayoutPolicy
import com.android.purebilibili.data.repository.SponsorBlockRepository
import com.android.purebilibili.core.ui.AppDialogActionTone

internal fun formatSponsorBlockMaskedUserId(userId: String): String {
    val trimmed = userId.trim()
    if (trimmed.isEmpty()) return ""
    return if (trimmed.length <= 8) trimmed else "${trimmed.take(8)}…"
}

private sealed interface CommunityUserInfoState {
    data object Loading : CommunityUserInfoState
    data class Ready(val info: SponsorBlockRepository.CommunityUserInfo) : CommunityUserInfoState
    data class Error(val message: String) : CommunityUserInfoState
}

@Composable
internal fun SponsorBlockCommunityUserDialog(
    serverBaseUrl: String,
    currentUserId: String,
    initialUserInfo: SponsorBlockRepository.CommunityUserInfo?,
    onUserInfoLoaded: (SponsorBlockRepository.CommunityUserInfo) -> Unit,
    onSaveUserId: (String) -> Unit,
    onRegenerateUserId: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var userIdDraft by rememberSaveable(currentUserId) { mutableStateOf(currentUserId) }
    var reloadNonce by remember { mutableIntStateOf(0) }
    var infoState by remember(currentUserId) {
        mutableStateOf<CommunityUserInfoState>(
            initialUserInfo?.let(CommunityUserInfoState::Ready) ?: CommunityUserInfoState.Loading
        )
    }
    var showRegenerateConfirm by remember { mutableStateOf(false) }

    val trimmedDraft = userIdDraft.trim()
    val hasDraftChange = trimmedDraft != currentUserId
    val draftError = if (hasDraftChange) validateSponsorBlockUserId(trimmedDraft) else null

    LaunchedEffect(serverBaseUrl, currentUserId, reloadNonce) {
        if (initialUserInfo != null && reloadNonce == 0) {
            infoState = CommunityUserInfoState.Ready(initialUserInfo)
            return@LaunchedEffect
        }
        infoState = CommunityUserInfoState.Loading
        SponsorBlockRepository.getCommunityUserInfo(serverBaseUrl, currentUserId)
            .onSuccess { info ->
                onUserInfoLoaded(info)
                infoState = CommunityUserInfoState.Ready(info)
            }
            .onFailure { error ->
                infoState = CommunityUserInfoState.Error(
                    error.message ?: context.getString(R.string.w15_sb_user_read_err)
                )
            }
    }

    if (showRegenerateConfirm) {
        AppAlertDialog(
            onDismissRequest = { showRegenerateConfirm = false },
            title = { AppText(stringResource(R.string.w15_sb_regen_uid_q)) },
            text = {
                AppText(
                    text = stringResource(R.string.w15_sb_user_regen_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppContentColors.secondaryText(),
                    textAlign = TextAlign.Start,
                )
            },
            dismissButton = {
                AppDialogAction(onClick = { showRegenerateConfirm = false }) {
                    AppText(stringResource(R.string.w15_cancel))
                }
            },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        showRegenerateConfirm = false
                        onRegenerateUserId()
                    },
                 tone = AppDialogActionTone.DESTRUCTIVE) {
                    AppText(
                        text = stringResource(R.string.w15_sb_regen_confirm),
                    )
                }
            },
        )
    }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        contentLayout = resolveAppContentDialogLayoutPolicy(),
        title = { AppText(stringResource(R.string.w15_sb_user_id)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .appVerticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CommunityIdentityCard(
                    userId = currentUserId,
                    onCopyClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(
                            ClipData.newPlainText(context.getString(R.string.w15_sb_user_id), currentUserId)
                        )
                        AppStatusPillBus.showOrToast(context, context.getString(R.string.w15_sb_uid_copied))
                    },
                )

                CommunityProfileStatsCard(
                    state = infoState,
                    onRetry = { reloadNonce += 1 },
                )

                AppHorizontalDivider()

                AppTextField(
                    value = userIdDraft,
                    onValueChange = { userIdDraft = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = stringResource(R.string.w15_sb_user_edit_id),
                    singleLine = true,
                    isError = draftError != null,
                    supportingText = if (draftError != null) {
                        { AppText(draftError) }
                    } else null,
                )

                AppText(
                    text = stringResource(R.string.w15_sb_uid_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                    textAlign = TextAlign.Start,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Start,
                ) {
                    AppTextButton(
                        onClick = appActionWithFeedback(AppHapticScene.MENUS) { showRegenerateConfirm = true },
                    ) {
                        AppText(
                            text = stringResource(R.string.w15_sb_regen_uid),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        },
        dismissButton = {
            AppDialogAction(onClick = onDismiss) {
                AppText(stringResource(if (hasDraftChange) R.string.w15_cancel else R.string.w15_close))
            }
        },
        confirmButton = {
            AppDialogAction(
                enabled = hasDraftChange && draftError == null,
                onClick = { onSaveUserId(trimmedDraft) },
            ) {
                AppText(stringResource(R.string.w15_save))
            }
        },
    )
}

@Composable
private fun CommunityIdentityCard(
    userId: String,
    onCopyClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.container(ContainerLevel.Card))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppText(
                text = stringResource(R.string.w15_sb_user_current_id),
                style = MaterialTheme.typography.labelMedium,
                color = AppContentColors.secondaryText(),
            )
            AppTextButton(onClick = appActionWithFeedback(AppHapticScene.MENUS, onCopyClick)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AppIcon(Icons.Outlined.ContentCopy, null, Modifier.size(14.dp))
                    AppText(stringResource(R.string.w15_copy))
                }
            }
        }
        AppText(
            text = userId,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            color = AppContentColors.primaryText(),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Start,
        )
    }
}

@Composable
private fun CommunityProfileStatsCard(
    state: CommunityUserInfoState,
    onRetry: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.container(ContainerLevel.Card))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.35f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        when (state) {
            CommunityUserInfoState.Loading -> {
                AppText(
                    text = stringResource(R.string.w15_sb_user_stats_loading),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                    textAlign = TextAlign.Start,
                )
            }
            is CommunityUserInfoState.Error -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppText(
                        text = state.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Start,
                    )
                    AppTextButton(onClick = onRetry) {
                        AppText(stringResource(R.string.w15_sb_wrapped_retry))
                    }
                }
            }
            is CommunityUserInfoState.Ready -> {
                val info = state.info
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CommunityStatCell(
                        label = stringResource(R.string.w15_sb_user_stat_name),
                        value = info.userName.ifBlank { stringResource(R.string.w15_sb_anon_user) },
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(24.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    )
                    CommunityStatCell(
                        label = stringResource(R.string.w15_sb_user_stat_segments),
                        value = "${info.segmentCount}",
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(24.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    )
                    CommunityStatCell(
                        label = stringResource(R.string.w15_sb_user_stat_saved),
                        value = stringResource(R.string.w15_sb_user_stat_minutes_fmt, info.minutesSaved.toInt()),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun CommunityStatCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        AppText(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = AppContentColors.primaryText(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        AppText(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = AppContentColors.secondaryText(),
            maxLines = 1,
        )
    }
}
