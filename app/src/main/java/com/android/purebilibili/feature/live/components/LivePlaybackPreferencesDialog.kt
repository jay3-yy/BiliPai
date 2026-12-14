package com.android.purebilibili.feature.live.components

import com.android.purebilibili.core.util.toUserFriendlyMessage
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.*
import com.android.purebilibili.core.util.NetworkUtils
import com.android.purebilibili.feature.live.livePreferredQualityOptions
import com.android.purebilibili.feature.live.normalizeLiveCdnHost
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.AppDialogAction

@Composable
internal fun LivePlaybackPreferencesDialog(onDismiss: () -> Unit, onQualityChanged: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val wifi by SettingsManager.getLivePreferredQuality(context, true).collectAsStateWithLifecycle(initialValue = 10000)
    val mobile by SettingsManager.getLivePreferredQuality(context, false).collectAsStateWithLifecycle(initialValue = 250)
    val scEnabled by SettingsManager.getLiveSuperChatEnabled(context).collectAsStateWithLifecycle(initialValue = true)
    val autoMiniEnabled by SettingsManager.getLiveAutoMiniPlayerEnabled(context).collectAsStateWithLifecycle(initialValue = true)
    val autoWearMedal by SettingsManager.getLiveAutoWearMedal(context).collectAsStateWithLifecycle(initialValue = false)
    val cdnHost by SettingsManager.getLiveCdnHost(context).collectAsStateWithLifecycle(initialValue = null)
    var editingHost by remember { mutableStateOf(false) }
    var hostDraft by remember { mutableStateOf("") }
    var hostError by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    fun save(action: suspend () -> Unit) {
        if (saving) return
        saving = true
        scope.launch {
            try {
                action()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                AppStatusPillBus.showOrToast(context, error.toUserFriendlyMessage(context.getString(R.string.w12_save_failed_retry)))
            } finally { saving = false }
        }
    }
    if (editingHost) {
        AppAlertDialog(
            onDismissRequest = { if (!saving) editingHost = false },
            title = { AppText(stringResource(R.string.w12_live_cdn_host_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppOutlinedTextField(
                        value = hostDraft,
                        onValueChange = { hostDraft = it; hostError = null },
                        singleLine = true,
                        enabled = !saving,
                        label = { AppText(stringResource(R.string.w12_live_cdn_host_label)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    AppText(hostError ?: stringResource(R.string.w12_live_cdn_host_default_hint), color = AppContentColors.secondaryText())
                }
            },
            confirmButton = {
                AppDialogAction(enabled = !saving, onClick = {
                    normalizeLiveCdnHost(hostDraft).onSuccess { host ->
                        save {
                            SettingsManager.setLiveCdnHost(context, host)
                            editingHost = false
                            onQualityChanged()
                        }
                    }.onFailure { hostError = it.message }
                }) { AppText(stringResource(R.string.w12_save)) }
            },
            dismissButton = { AppDialogAction(enabled = !saving, onClick = { editingHost = false }) { AppText(stringResource(R.string.w12_cancel)) } },
        )
        return
    }
    AppAlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { AppText(stringResource(R.string.w12_live_playback_prefs_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                LiveQualityPreferenceRow(stringResource(R.string.w12_live_wifi_quality), wifi, !saving) { quality ->
                    save {
                        SettingsManager.setLivePreferredQuality(context, quality, true)
                        if (NetworkUtils.isWifi(context)) onQualityChanged()
                    }
                }
                LiveQualityPreferenceRow(stringResource(R.string.w12_live_mobile_quality), mobile, !saving) { quality ->
                    save {
                        SettingsManager.setLivePreferredQuality(context, quality, false)
                        if (!NetworkUtils.isWifi(context)) onQualityChanged()
                    }
                }
                AppText(stringResource(R.string.w12_live_quality_permission_hint), color = AppContentColors.secondaryText())
                AppTextButton(enabled = !saving, onClick = { hostDraft = cdnHost.orEmpty(); hostError = null; editingHost = true }) {
                    AppText(stringResource(R.string.w12_live_cdn_host_value_fmt, cdnHost ?: stringResource(R.string.w12_default)))
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        AppText(stringResource(R.string.w12_live_exit_pip_title))
                        AppText(stringResource(R.string.w12_live_exit_pip_subtitle), color = AppContentColors.secondaryText())
                    }
                    AppSwitch(checked = autoMiniEnabled, enabled = !saving, onCheckedChange = { enabled ->
                        save { SettingsManager.setLiveAutoMiniPlayerEnabled(context, enabled) }
                    })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    AppText(stringResource(R.string.w12_live_show_sc_title))
                    AppSwitch(checked = scEnabled, enabled = !saving, onCheckedChange = { enabled ->
                        save { SettingsManager.setLiveSuperChatEnabled(context, enabled) }
                    })
                }
                AppSwitchPreference(
                    title = stringResource(R.string.w12_live_auto_wear_medal_title),
                    subtitle = stringResource(R.string.w12_live_auto_wear_medal_subtitle),
                    checked = autoWearMedal,
                    enabled = !saving,
                    onCheckedChange = { enabled ->
                        save { SettingsManager.setLiveAutoWearMedal(context, enabled) }
                    },
                )
            }
        },
        confirmButton = { AppDialogAction(enabled = !saving, onClick = onDismiss) { AppText(stringResource(R.string.w12_done)) } },
    )
}

@Composable
private fun LiveQualityPreferenceRow(title: String, quality: Int, enabled: Boolean, onSelect: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val label = livePreferredQualityOptions.firstOrNull { it.first == quality }?.second ?: stringResource(R.string.w12_live_quality_code_fmt, quality)
    com.android.purebilibili.core.ui.components.AppGlassMenuAnchor(onOpen = { expanded = true }, enabled = enabled) {
        AppTextButton(enabled = enabled, onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) { AppText("$title：$label") }
        AppDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            livePreferredQualityOptions.forEach { (code, name) ->
                AppDropdownMenuItem(selected = code == quality, text = { AppText(if (code == quality) stringResource(R.string.w12_live_quality_current_fmt, name) else name) }, onClick = { expanded = false; onSelect(code) })
            }
        }
    }
}
