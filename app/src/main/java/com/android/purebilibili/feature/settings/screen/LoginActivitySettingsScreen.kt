package com.android.purebilibili.feature.settings

import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppListItem
import com.android.purebilibili.core.ui.components.AppPreferenceSectionTitle
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.feature.settings.ui.SettingsPageScaffold

@Composable
internal fun LoginActivitySettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    model: LoginActivityViewModel = viewModel(),
) {
    val identity by TokenManager.accountIdentity.collectAsStateWithLifecycle()
    val rawState by model.state.collectAsStateWithLifecycle()
    val state = rawState.takeIf { it.identity == identity } ?: LoginActivityUiState(identity = identity)
    LaunchedEffect(model) { model.refresh() }
    LoginActivitySettingsContent(state, model::refresh, model::loadDevices, model::loadRecords, onBack, modifier)
}

@Composable
internal fun LoginActivitySettingsContent(
    state: LoginActivityUiState,
    onRefresh: () -> Unit,
    onRetryDevices: () -> Unit,
    onRetryRecords: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val loggedIn = (state.identity.mid ?: 0L) > 0L
    val devicesTitle = stringResource(R.string.w8s_la_devices_title)
    val devicesEmpty = stringResource(R.string.w8s_la_devices_empty)
    val recordsTitle = stringResource(R.string.w8s_la_records_title)
    val recordsEmpty = stringResource(R.string.w8s_la_records_empty)
    SettingsPageScaffold(
        title = settingsDestinationCopy(SettingsSearchTarget.LOGIN_ACTIVITY).title,
        onBack = onBack,
        backContentDescription = stringResource(R.string.w8s_action_back),
        bottomContentPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
        modifier = modifier,
        actions = {
            AppTextButton(onClick = onRefresh, enabled = loggedIn && !state.devices.loading && !state.records.loading) {
                AppText(stringResource(R.string.w8s_action_refresh))
            }
        },
        lazyListContent = {
            item(key = "account") {
                AppText(
                    if (loggedIn) stringResource(R.string.w8s_la_logged_in_hint, state.identity.mid ?: 0L)
                    else stringResource(R.string.w8s_la_logged_out_hint),
                    modifier = Modifier.padding(16.dp),
                )
            }
            if (loggedIn) {
                loginActivitySection("devices", devicesTitle, devicesEmpty, state.devices, onRetryDevices) { device ->
                    AppListItem(
                        headlineContent = { AppText(device.deviceName?.takeIf { it.isNotBlank() } ?: stringResource(R.string.w8s_la_unknown_device)) },
                        overlineContent = if (device.isCurrentDevice == true) ({ AppText(stringResource(R.string.w8s_la_this_device), color = AppContentColors.secondaryText()) }) else null,
                        supportingContent = {
                            Column {
                                AppText(stringResource(R.string.w8s_la_last_login_format, device.latestLoginAt?.takeIf { it.isNotBlank() } ?: stringResource(R.string.w8s_unknown)))
                                AppText(stringResource(R.string.w8s_la_source_format, device.source?.takeIf { it.isNotBlank() } ?: stringResource(R.string.w8s_unknown)))
                            }
                        },
                    )
                }
                loginActivitySection("records", recordsTitle, recordsEmpty, state.records, onRetryRecords) { record ->
                    AppListItem(
                        headlineContent = { AppText(record.timeAt?.takeIf { it.isNotBlank() } ?: stringResource(R.string.w8s_la_time_unknown)) },
                        supportingContent = {
                            Column {
                                AppText("IP: ${record.ip?.takeIf { it.isNotBlank() } ?: stringResource(R.string.w8s_unknown)}")
                                AppText(stringResource(R.string.w8s_la_geo_format, record.geo?.takeIf { it.isNotBlank() } ?: stringResource(R.string.w8s_unknown)))
                            }
                        },
                    )
                }
            }
        },
    )
}

private fun <T> LazyListScope.loginActivitySection(
    key: String,
    title: String,
    emptyText: String,
    section: LoginActivitySection<T>,
    onRetry: () -> Unit,
    itemContent: @Composable (T) -> Unit,
) {
    item(key = "${key}_title") { AppPreferenceSectionTitle(title) }
    if (section.loading) {
        item(key = "${key}_loading") { AppText(stringResource(R.string.w8s_loading_ellipsis), Modifier.padding(16.dp)) }
    }
    section.error?.let { error ->
        item(key = "${key}_error") {
            Column(Modifier.padding(horizontal = 16.dp)) {
                AppText(if (section.items != null) stringResource(R.string.w8s_la_keep_last_suffix, error) else error)
                AppTextButton(onClick = onRetry, enabled = !section.loading) { AppText(stringResource(R.string.w8s_action_retry)) }
            }
        }
    }
    val items = section.items
    if (items != null) {
        if (items.isEmpty() && !section.loading && section.error == null) {
            item(key = "${key}_empty") { AppText(emptyText, Modifier.padding(16.dp)) }
        }
        itemsIndexed(items, key = { index, _ -> "${key}_$index" }) { _, value -> itemContent(value) }
    } else if (!section.loading && section.error == null) {
        item(key = "${key}_pending") { AppText(stringResource(R.string.w8s_la_pending), Modifier.padding(16.dp)) }
    }
}
