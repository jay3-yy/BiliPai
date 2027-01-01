package com.android.purebilibili.feature.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.core.store.WatchLaterDestination
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.components.AppSingleChoiceRow
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.appVerticalScroll
import com.android.purebilibili.data.model.response.FavFolder
import com.android.purebilibili.data.repository.matchesWatchLaterDestination
import kotlinx.coroutines.launch
import java.io.IOException

@Composable
internal fun WatchLaterDestinationDialog(
    identity: AccountSessionIdentity,
    folders: List<FavFolder>,
    onDestinationSaved: ((Long?) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val readFailedMessage = stringResource(R.string.w13_wl_dest_read_failed)
    val saveFailedMessage = stringResource(R.string.w13_wl_dest_save_failed)
    val officialLabel = stringResource(R.string.w13_wl_dest_official)
    var current by remember(identity) { mutableStateOf<Long?>(null) }
    var busy by remember(identity) { mutableStateOf(true) }
    var failure by remember(identity) { mutableStateOf<String?>(null) }
    LaunchedEffect(identity) {
        try {
            current = WatchLaterDestination.read(identity)
        } catch (e: IOException) {
            failure = readFailedMessage
        } finally {
            busy = false
        }
    }
    fun select(id: Long?) {
        if (busy) return
        busy = true
        failure = null
        scope.launch {
            try {
                WatchLaterDestination.save(identity, id)
                current = id
                onDestinationSaved?.invoke(id)
                onDismiss()
            } catch (e: IOException) {
                failure = saveFailedMessage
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
        title = { AppText(stringResource(R.string.w13_wl_dest_title)) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .appVerticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.ExtraSmall),
            ) {
                AppText(
                    text = stringResource(R.string.w13_wl_dest_desc),
                    color = AppContentColors.secondaryText(),
                )
                failure?.let { AppText(it, color = AppContentColors.error()) }
                val officialSelected = current == null && !busy && failure == null
                AppSingleChoiceRow(
                    selected = officialSelected,
                    onClick = { if (!busy) select(null) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    AppText(
                        text = if (officialSelected) stringResource(R.string.w13_wl_dest_current_fmt, officialLabel) else officialLabel,
                        modifier = Modifier.weight(1f),
                    )
                }
                folders.forEach { folder ->
                    val id = resolveFavoriteFolderMediaId(folder)
                    if (folder.matchesWatchLaterDestination(identity.mid, id)) {
                        val isSelected = current == id
                        AppSingleChoiceRow(
                            selected = isSelected,
                            onClick = { if (!busy) select(id) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            AppText(
                                text = if (isSelected) stringResource(R.string.w13_wl_dest_current_fmt, folder.title) else folder.title,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            AppDialogAction(onClick = onDismiss, enabled = !busy) {
                AppText(stringResource(R.string.common_cancel))
            }
        },
    )
}
