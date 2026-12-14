package com.android.purebilibili.core.ui.components

import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppDialogAction

/**
 * Keep the existing follow action, but require an explicit second step before unfollowing.
 * UI state belongs to this target and relationship; changing either discards a pending choice.
 * Shared interaction only: the adaptive dialog preserves each material's native appearance.
 */
@Composable
internal fun rememberFollowActionWithConfirmation(
    targetKey: Any,
    userName: String,
    isFollowing: Boolean,
    onFollowClick: () -> Unit,
): () -> Unit {
    var showConfirmation by remember(targetKey, isFollowing) { mutableStateOf(false) }
    val latestAction = rememberUpdatedState(onFollowClick)
    val latestTarget = rememberUpdatedState(targetKey)
    val latestFollowing = rememberUpdatedState(isFollowing)

    if (showConfirmation && isFollowing) {
        AppAlertDialog(
            onDismissRequest = { showConfirmation = false },
            title = { AppText(stringResource(R.string.w8s_unfollow_title)) },
            text = {
                val name = userName.ifBlank { stringResource(R.string.w8s_unfollow_fallback_up) }
                AppText(stringResource(R.string.w8s_unfollow_confirm_body, name))
            },
            confirmButton = {
                AppDialogAction(onClick = {
                    // Dismiss first to reject repeated taps. A stale dialog must never
                    // toggle a different UP or re-follow someone whose state changed.
                    if (showConfirmation) {
                        showConfirmation = false
                        if (latestTarget.value == targetKey && latestFollowing.value) {
                            latestAction.value()
                        }
                    }
                }) { AppText(stringResource(R.string.w8s_unfollow_continue)) }
            },
            dismissButton = {
                AppDialogAction(onClick = { showConfirmation = false }) { AppText(stringResource(R.string.w8s_action_cancel)) }
            },
        )
    }
    return {
        if (latestTarget.value == targetKey) {
            if (latestFollowing.value) showConfirmation = true else latestAction.value()
        }
    }
}
