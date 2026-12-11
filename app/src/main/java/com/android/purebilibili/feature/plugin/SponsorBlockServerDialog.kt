package com.android.purebilibili.feature.plugin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppHapticScene
import com.android.purebilibili.core.ui.components.AppRadioButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.AppTextField
import com.android.purebilibili.core.ui.components.appActionWithFeedback
import com.android.purebilibili.core.ui.components.appVerticalScroll
import com.android.purebilibili.core.ui.resolveAppContentDialogLayoutPolicy
import com.android.purebilibili.data.repository.SponsorBlockRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

internal enum class SponsorBlockServerChoice(val labelRes: Int, val url: String?) {
    PRIMARY(R.string.w15_sb_server_primary, SponsorBlockRepository.DEFAULT_BASE_URL),
    BACKUP(R.string.w15_sb_server_backup, SponsorBlockRepository.BACKUP_BASE_URL),
    CUSTOM(R.string.w15_sb_server_custom, null),
}

internal fun sponsorBlockServerChoice(url: String): SponsorBlockServerChoice =
    SponsorBlockServerChoice.entries.firstOrNull { it.url == url } ?: SponsorBlockServerChoice.CUSTOM

internal data class SponsorBlockServerCheck(val url: String, val status: SponsorBlockRepository.ServerStatus)

@Composable
internal fun SponsorBlockServerDialog(
    savedServer: String,
    savedCheck: SponsorBlockServerCheck?,
    checkingServer: String?,
    onDismiss: () -> Unit,
    onSave: (String, SponsorBlockServerCheck?) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var choice by rememberSaveable(savedServer) { mutableStateOf(sponsorBlockServerChoice(savedServer)) }
    var customUrl by rememberSaveable(savedServer) {
        mutableStateOf(savedServer.takeIf { sponsorBlockServerChoice(it) == SponsorBlockServerChoice.CUSTOM }.orEmpty())
    }
    var check by remember { mutableStateOf<SponsorBlockServerCheck?>(null) }
    var pendingCheck by remember { mutableStateOf<Job?>(null) }
    val selectedUrl = choice.url ?: remember(customUrl) {
        normalizeSponsorBlockServerUrl(customUrl)?.let(::resolveSponsorBlockServerUrl)
    }
    val result = check?.takeIf { it.url == selectedUrl } ?: savedCheck?.takeIf { it.url == selectedUrl }
    val checking = pendingCheck != null || (selectedUrl != null && selectedUrl == checkingServer)
    fun cancelCheck() {
        pendingCheck?.cancel()
        pendingCheck = null
    }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        contentLayout = resolveAppContentDialogLayoutPolicy(),
        title = { AppText(stringResource(R.string.w15_sb_community_server)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().appVerticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.fillMaxWidth().selectableGroup()) {
                    SponsorBlockServerChoice.entries.forEach { option ->
                        SponsorBlockServerOption(
                            option = option,
                            selected = choice == option,
                            modifier = Modifier.fillMaxWidth(),
                            onSelect = {
                                if (choice != option) {
                                    cancelCheck()
                                    choice = option
                                }
                            },
                        )
                    }
                }
                if (choice == SponsorBlockServerChoice.CUSTOM) {
                    val invalid = customUrl.isNotBlank() && selectedUrl == null
                    AppTextField(
                        value = customUrl,
                        onValueChange = {
                            cancelCheck()
                            customUrl = it
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = stringResource(R.string.w15_sb_api_addr),
                        placeholder = "https://example.com/api",
                        isError = invalid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        supportingText = if (invalid) {
                            { AppText(stringResource(R.string.w15_sb_enter_http_url)) }
                        } else null,
                    )
                }
                AppText(
                    text = stringResource(R.string.w15_sb_server_fallback_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                    textAlign = TextAlign.Start,
                )
                val statusText = when {
                    checking -> stringResource(R.string.w15_sb_checking_conn)
                    result != null -> if (!result.status.reachable && selectedUrl == SponsorBlockRepository.DEFAULT_BASE_URL) {
                        stringResource(R.string.w15_sb_server_primary_failed, result.status.message)
                    } else result.status.message
                    else -> null
                }
                if (statusText != null) {
                    AppText(
                        text = statusText,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodySmall,
                        color = when {
                            checking -> AppContentColors.secondaryText()
                            result?.status?.reachable == false -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.primary
                        },
                        textAlign = TextAlign.Start,
                    )
                }
                AppTextButton(
                    enabled = selectedUrl != null && !checking,
                    onClick = {
                        val url = selectedUrl ?: return@AppTextButton
                        pendingCheck = scope.launch {
                            val status = SponsorBlockRepository.checkServerStatus(url)
                            ensureActive()
                            check = SponsorBlockServerCheck(url, status)
                            pendingCheck = null
                        }
                    },
                ) { AppText(stringResource(R.string.w15_sb_server_check)) }
            }
        },
        dismissButton = {
            AppDialogAction(onClick = onDismiss) { AppText(stringResource(R.string.w15_cancel)) }
        },
        confirmButton = {
            AppTextButton(
                enabled = selectedUrl != null,
                onClick = { selectedUrl?.let { onSave(it, result) } },
            ) { AppText(stringResource(R.string.w15_save)) }
        },
    )
}

@Composable
private fun SponsorBlockServerOption(
    option: SponsorBlockServerChoice,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onSelect: () -> Unit,
) {
    val select = appActionWithFeedback(AppHapticScene.MENUS, onSelect)
    Row(
        modifier = modifier
            .heightIn(min = 52.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = select)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AppRadioButton(selected = selected, onClick = null)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            AppText(
                text = stringResource(option.labelRes),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Start,
            )
            option.url?.let {
                AppText(
                    text = it.removePrefix("https://").removeSuffix("/api"),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                    textAlign = TextAlign.Start,
                )
            }
        }
    }
}
