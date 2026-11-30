package com.android.bilipai.tv.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.android.bilipai.tv.ui.LocalTvInteractive
import com.android.purebilibili.core.ui.AppSpacingTokens

/** State feedback is passive; the recovery action is the only focus target. */
@Composable
internal fun TvStateFeedback(
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
    requester: FocusRequester,
    modifier: Modifier = Modifier,
    requestInitialFocus: Boolean = true,
) {
    val interactive = LocalTvInteractive.current
    LaunchedEffect(requester, interactive) { if (interactive && requestInitialFocus) requester.requestFocus() }
    Box(modifier.fillMaxSize()) {
        Column(Modifier.align(Alignment.Center).padding(AppSpacingTokens.Large),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Large)) {
            Text(message, style = MaterialTheme.typography.bodyLarge)
            TvAppButton(onAction, Modifier.focusRequester(requester)) { Text(actionLabel) }
        }
    }
}
