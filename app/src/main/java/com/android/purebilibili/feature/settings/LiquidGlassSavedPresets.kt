package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.ui.AppContentColors

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.feature.settings.share.SavedSettingsProfile
import com.android.purebilibili.feature.settings.share.SettingsShareService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.ui.AppStatusPillBus

@Composable
internal fun LiquidGlassSavedPresets(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val service = remember(context.applicationContext) { SettingsShareService(context.applicationContext) }
    val scope = rememberCoroutineScope()
    var profiles by remember { mutableStateOf<List<SavedSettingsProfile>>(emptyList()) }
    var busy by remember { mutableStateOf(true) }
    var showSave by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<SavedSettingsProfile?>(null) }

    fun notify(message: String) {
        AppStatusPillBus.showOrToast(context, message)
    }

    // Serialize button operations and always release the busy state on cancellation.
    fun runOperation(operation: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                operation()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                notify(error.message ?: localizedString(R.string.w16b_lg_pres_op_fail, "预设操作失败"))
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(service) {
        try {
            profiles = service.listLiquidGlassProfiles()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            notify(error.message ?: localizedString(R.string.w16b_lg_pres_read_fail, "读取预设失败"))
        } finally {
            busy = false
        }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            AppText(
                text = localizedString(R.string.w16b_lg_my_presets, "我的液态玻璃预设"),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            AppTextButton(enabled = !busy, onClick = {
                name = ""
                showSave = true
            }) {
                AppText(localizedString(R.string.w16b_lg_save_current, "保存当前"))
            }
        }
        AppText(
            text = localizedString(R.string.w16b_lg_my_presets_sub, "保存当前调节参数，点击名称一键恢复；分享的 JSON 可通过下方“导入设置”恢复。"),
            style = MaterialTheme.typography.bodySmall,
            color = AppContentColors.secondaryText(),
        )
        if (profiles.isEmpty()) {
            AppText(
                text = if (busy) localizedString(R.string.w16b_lg_loading_presets, "正在读取预设…") else localizedString(R.string.w16b_lg_no_presets, "还没有保存的预设"),
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
            )
        }
        profiles.forEach { profile ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                AppTextButton(
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        runOperation {
                            service.restoreLiquidGlassProfile(profile)
                            notify(localizedString(R.string.w16b_lg_pres_restored_fmt, "已恢复：${profile.name}", profile.name))
                        }
                    },
                ) {
                    AppText(
                        text = profile.name,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    AppTextButton(enabled = !busy, onClick = {
                        runOperation {
                            val uri = service.shareLiquidGlassProfile(profile)
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "application/json"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                putExtra(Intent.EXTRA_TEXT, localizedString(R.string.w16b_lg_pres_share_subj_fmt, "BiliPai 液态玻璃预设：${profile.name}", profile.name))
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(intent, localizedString(R.string.w16b_lg_pres_share_title, "分享液态玻璃预设")))
                        }
                    }) { AppText(localizedString(R.string.w11_share, "分享")) }
                    AppTextButton(enabled = !busy, onClick = { deleteTarget = profile }) {
                        AppText(localizedString(R.string.w11_delete, "删除"))
                    }
                }
            }
        }
    }

    if (showSave) {
        AppAlertDialog(
            onDismissRequest = { if (!busy) showSave = false },
            title = { AppText(localizedString(R.string.w16b_lg_pres_save_title, "保存液态玻璃预设")) },
            text = {
                AppOutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
                    labelText = localizedString(R.string.w16b_lg_pres_name_lbl, "预设名称"),
                    placeholderText = localizedString(R.string.w16b_lg_pres_name_hint, "例如：清晰通透"),
                    singleLine = true,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                AppDialogAction(enabled = !busy && name.isNotBlank(), onClick = {
                    val presetName = name.trim()
                    runOperation {
                        service.saveLiquidGlassProfile(presetName)
                        profiles = service.listLiquidGlassProfiles()
                        showSave = false
                        notify(localizedString(R.string.w16b_lg_pres_saved, "预设已保存"))
                    }
                }) { AppText(if (busy) localizedString(R.string.w16b_saving, "正在保存") else localizedString(R.string.w11_save, "保存")) }
            },
            dismissButton = {
                AppDialogAction(enabled = !busy, onClick = { showSave = false }) { AppText(localizedString(R.string.w11_cancel, "取消")) }
            },
        )
    }

    deleteTarget?.let { profile ->
        AppAlertDialog(
            onDismissRequest = { if (!busy) deleteTarget = null },
            title = { AppText(localizedString(R.string.w16b_lg_pres_del_title, "删除预设？")) },
            text = { AppText(stringResource(R.string.w16b_lg_pres_del_msg_fmt, profile.name)) },
            confirmButton = {
                AppDialogAction(
                    tone = com.android.purebilibili.core.ui.AppDialogActionTone.DESTRUCTIVE,
                    onClick = {
                    runOperation {
                        service.deleteLiquidGlassProfile(profile)
                        profiles = service.listLiquidGlassProfiles()
                        deleteTarget = null
                    }
                }) { AppText(localizedString(R.string.w11_delete, "删除")) }
            },
            dismissButton = {
                AppDialogAction(enabled = !busy, onClick = { deleteTarget = null }) { AppText(localizedString(R.string.w11_cancel, "取消")) }
            },
        )
    }
}
