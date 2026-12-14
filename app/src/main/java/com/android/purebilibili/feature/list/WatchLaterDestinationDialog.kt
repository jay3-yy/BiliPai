package com.android.purebilibili.feature.list

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.core.store.WatchLaterDestination
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.appVerticalScroll
import com.android.purebilibili.data.model.response.FavFolder
import com.android.purebilibili.data.repository.matchesWatchLaterDestination
import kotlinx.coroutines.launch
import java.io.IOException
import com.android.purebilibili.core.ui.AppDialogAction

@Composable
internal fun WatchLaterDestinationDialog(
    identity: AccountSessionIdentity,
    folders: List<FavFolder>,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var current by remember(identity) { mutableStateOf<Long?>(null) }
    var busy by remember(identity) { mutableStateOf(true) }
    var failure by remember(identity) { mutableStateOf<String?>(null) }
    LaunchedEffect(identity) {
        try {
            current = WatchLaterDestination.read(identity)
        } catch (e: IOException) {
            failure = "无法读取保存位置，请重新选择"
        } finally {
            busy = false
        }
    }
    fun select(id: Long?) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                WatchLaterDestination.save(identity, id)
                onDismiss()
            } catch (e: IOException) {
                failure = "保存失败，请重试"
            } catch (e: IllegalStateException) {
                if (identity != com.android.purebilibili.core.store.TokenManager.accountIdentity.value) onDismiss()
                else throw e
            } finally {
                busy = false
            }
        }
    }
    AppAlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { AppText("稍后再看保存位置") },
        text = {
            Column(Modifier.appVerticalScroll(rememberScrollState())) {
                AppText("仅影响当前账号。选择收藏夹后，请在该收藏夹查看新保存的视频。原列表保持不变。")
                failure?.let { AppText(it) }
                AppTextButton(onClick = { select(null) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    AppText(if (current == null && !busy && failure == null) "当前 · 官方稍后再看" else "官方稍后再看")
                }
                folders.forEach { folder ->
                    val id = resolveFavoriteFolderMediaId(folder)
                    if (folder.matchesWatchLaterDestination(identity.mid, id)) {
                        AppTextButton(onClick = { select(id) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                            AppText(if (current == id) "当前 · ${folder.title}" else folder.title)
                        }
                    }
                }
            }
        },
        dismissButton = { AppDialogAction(onClick = onDismiss, enabled = !busy) { AppText("取消") } },
    )
}
