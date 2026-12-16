package com.android.purebilibili.feature.space

import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.data.model.response.SpaceTagItem
import com.android.purebilibili.data.repository.UpRealNameInfo
import com.android.purebilibili.data.repository.UpRealNameRepository
import com.android.purebilibili.data.repository.UpRealNameResult

private const val SPACE_REAL_NAME_URI_PREFIX = "bilibili://space/realname/"

internal fun resolveSpaceRealNameMid(tag: SpaceTagItem, fallbackMid: Long): Long? {
    val uri = tag.uri.trim()
    if (uri.startsWith(SPACE_REAL_NAME_URI_PREFIX, ignoreCase = true)) {
        val rawMid = uri
            .substring(SPACE_REAL_NAME_URI_PREFIX.length)
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
        rawMid.toLongOrNull()?.takeIf { it > 0L }?.let { return it }
    }
    return fallbackMid.takeIf { tag.type == "real_name" && it > 0L }
}

private sealed interface SpaceRealNameDialogState {
    data object Loading : SpaceRealNameDialogState
    data class Ready(val info: UpRealNameInfo) : SpaceRealNameDialogState
    data class Failed(val message: String) : SpaceRealNameDialogState
    data class Restricted(val message: String) : SpaceRealNameDialogState
}

@Composable
internal fun SpaceRealNameDialog(
    mid: Long,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var state by remember(mid) { mutableStateOf<SpaceRealNameDialogState>(SpaceRealNameDialogState.Loading) }
    var retryToken by remember(mid) { mutableIntStateOf(0) }
    LaunchedEffect(mid, retryToken) {
        state = SpaceRealNameDialogState.Loading
        state = when (val result = UpRealNameRepository.getUpRealName(mid)) {
            is UpRealNameResult.Success -> SpaceRealNameDialogState.Ready(result.info)
            is UpRealNameResult.Failure -> SpaceRealNameDialogState.Failed(result.message)
            is UpRealNameResult.Restricted -> SpaceRealNameDialogState.Restricted(result.message)
        }
    }

    val loadingTitle = stringResource(R.string.w14_space_real_name_loading)
    val loadingBody = stringResource(R.string.w14_space_real_name_loading_body)
    val fallbackTitle = stringResource(R.string.w14_space_real_name_title)
    val failedTitle = stringResource(R.string.w14_space_real_name_failed)
    val retryLabel = stringResource(R.string.w14_space_real_name_retry)
    val closeLabel = stringResource(R.string.w14_close)
    val openBilibiliLabel = stringResource(R.string.w14_space_real_name_open_bilibili)
    val openFailedMessage = stringResource(R.string.w14_space_real_name_open_failed)

    val title = when (val current = state) {
        SpaceRealNameDialogState.Loading -> loadingTitle
        is SpaceRealNameDialogState.Ready -> current.info.name.ifBlank {
            current.info.rejectTitle.ifBlank { fallbackTitle }
        }
        is SpaceRealNameDialogState.Failed -> failedTitle
        is SpaceRealNameDialogState.Restricted -> failedTitle
    }
    val body = when (val current = state) {
        SpaceRealNameDialogState.Loading -> loadingBody
        is SpaceRealNameDialogState.Ready -> if (current.info.name.isBlank()) {
            current.info.rejectText.ifBlank { null }
        } else {
            null
        }
        is SpaceRealNameDialogState.Failed -> current.message
        is SpaceRealNameDialogState.Restricted -> current.message
    }
    val canRetry = state is SpaceRealNameDialogState.Failed
    val canOpenBilibili = state is SpaceRealNameDialogState.Restricted
    val openInBilibili = {
        val intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("bilibili://space/realname/$mid"),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
            onDismiss()
        } catch (_: Exception) {
            state = SpaceRealNameDialogState.Restricted(openFailedMessage)
        }
    }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(title) },
        text = if (body != null) {
            @Composable { AppText(body) }
        } else {
            null
        },
        confirmButton = {
            if (canRetry) {
                AppDialogAction(onClick = { retryToken++ }) {
                    AppText(retryLabel)
                }
            } else if (canOpenBilibili) {
                AppDialogAction(onClick = openInBilibili) {
                    AppText(openBilibiliLabel)
                }
            }
        },
        dismissButton = {
            AppDialogAction(onClick = onDismiss) {
                AppText(closeLabel)
            }
        },
    )
}
