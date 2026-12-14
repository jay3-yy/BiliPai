package com.android.purebilibili.feature.login

import com.android.purebilibili.core.ui.AppContentColors

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.ui.AppDialogAction

@Composable
internal fun OfficialQrAuthorizationContent(
    modifier: Modifier = Modifier,
    viewModel: OfficialQrAuthorizationViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    DisposableEffect(viewModel) {
        viewModel.reset()
        onDispose { viewModel.reset() }
    }
    OfficialQrAuthorizationPanel(
        state = state, onConfirm = viewModel::confirm, onReset = viewModel::reset,
        modifier = modifier,
        scanner = {
            BiliPaiTransferScanner(
                onCode = viewModel::scan, onError = viewModel::scannerFailed, singleShot = true, acceptAnyQr = true,
                modifier = Modifier.fillMaxWidth(),
                previewModifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(MaterialTheme.shapes.large)
                    .background(Color.Black),
            )
        },
    )
}

@Composable
internal fun OfficialQrAuthorizationPanel(
    state: QrAuthorizationState,
    onConfirm: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
    scanner: @Composable () -> Unit,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when (state) {
            QrAuthorizationState.Idle -> {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AppText(
                        stringResource(R.string.w14_qr_auth_title_hint),
                        style = MaterialTheme.typography.bodyLarge,
                        color = AppContentColors.primaryText(),
                    )
                    AppText(
                        stringResource(R.string.w14_qr_auth_sub_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
                scanner()
                AppText(
                    stringResource(R.string.w14_qr_auth_align_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                    textAlign = TextAlign.Center,
                )
            }
            QrAuthorizationState.LoginRequired -> AppText(stringResource(R.string.w14_qr_auth_login_required))
            QrAuthorizationState.Checking, QrAuthorizationState.Authorizing -> {
                AdaptiveLoadingIndicator()
                AppText(stringResource(if (state == QrAuthorizationState.Checking) R.string.w14_qr_auth_checking else R.string.w14_qr_auth_authorizing))
            }
            is QrAuthorizationState.Ready -> {
                AppText(stringResource(R.string.w14_qr_auth_confirm_device_fmt, state.type.localizedLabel()), style = MaterialTheme.typography.titleMedium)
                AppText(stringResource(R.string.w14_qr_auth_account_fmt, state.accountName.ifBlank { "UID ${state.mid}" }, state.mid),
                    textAlign = TextAlign.Center)
                state.location?.let { AppText(stringResource(R.string.w14_qr_auth_location_fmt, it), textAlign = TextAlign.Center) }
                if (state.locationDiffers) {
                    AppText(stringResource(R.string.w14_qr_auth_diff_loc_warn),
                        color = AppContentColors.error(), textAlign = TextAlign.Center)
                }
                AppButton(onClick = onConfirm, modifier = Modifier.fillMaxWidth().testTag("qr_authorization_confirm")) {
                    AppText(stringResource(R.string.w14_qr_auth_confirm_btn))
                }
                var showAgreement by remember { mutableStateOf(false) }
                com.android.purebilibili.core.ui.components.AppTextButton(
                    onClick = { showAgreement = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    AppText(
                        stringResource(R.string.w14_qr_auth_terms_notice),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                        textAlign = TextAlign.Center,
                    )
                }
                if (showAgreement) {
                    com.android.purebilibili.feature.agreement.UserAgreementReviewDialog(
                        onDismiss = { showAgreement = false }
                    )
                }
                AppOutlinedButton(onClick = onReset, modifier = Modifier.fillMaxWidth()) { AppText(stringResource(R.string.w14_qr_auth_cancel_rescan)) }
            }
            is QrAuthorizationState.Authorized -> {
                AppText(stringResource(R.string.w14_qr_auth_authorized_fmt, state.type.localizedLabel()), style = MaterialTheme.typography.titleMedium)
                AppText(stringResource(R.string.w14_qr_auth_check_other_dev), textAlign = TextAlign.Center)
                AppButton(onClick = onReset, modifier = Modifier.fillMaxWidth()) { AppText(stringResource(R.string.w14_qr_auth_continue_scan)) }
            }
            is QrAuthorizationState.Failed -> {
                AppText(state.message, color = AppContentColors.error(), textAlign = TextAlign.Center)
                AppOutlinedButton(onClick = onReset, modifier = Modifier.fillMaxWidth()) { AppText(stringResource(R.string.w14_qr_auth_rescan)) }
            }
        }
    }
}

@Composable
internal fun OfficialQrAuthorizationDialog(onDismiss: () -> Unit) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(stringResource(R.string.w14_qr_auth_sheet_title), style = MaterialTheme.typography.titleLarge) },
        text = {
            OfficialQrAuthorizationContent(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()))
        },
        confirmButton = { AppDialogAction(onClick = onDismiss) { AppText(stringResource(R.string.w14_close)) } },
    )
}
