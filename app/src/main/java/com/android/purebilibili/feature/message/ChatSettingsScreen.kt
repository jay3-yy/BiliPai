package com.android.purebilibili.feature.message

import com.android.purebilibili.app.StatusBarScrollableContent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.AppTopBar
import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.android.purebilibili.core.ui.components.*
import com.android.purebilibili.core.util.responsiveContentWidth
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource

@Composable
internal fun ChatSettingsScreen(
    talkerId: Long,
    userName: String,
    state: ChatUiState,
    model: ChatViewModel,
    onBack: () -> Unit,
    onOpenLink: (String) -> Unit,
) {
    com.android.purebilibili.core.ui.LocalNavigationBackHandler(enabled = true) { onBack() }
    LaunchedEffect(talkerId) { model.loadChatUser(); model.loadSessionControlInfo() }
    DisposableEffect(model) {
        onDispose { model.clearSessionControlError() }
    }
    var confirmBlock by remember { mutableStateOf(false) }
    var confirmIntercept by remember { mutableStateOf(false) }
    val info = state.sessionControlInfo
    val webThemeQuery = if (com.android.purebilibili.core.ui.AppSurfaceTokens.surface().luminance() < 0.5f) "native.theme=2&night=1" else "native.theme=1&night=0"
    val enabled = !state.isSessionControlUpdating && !state.isSessionControlLoading
    val canOpenPeerSpace = canOpenChatPeerSpace(
        sessionType = 1,
        talkerId = talkerId,
        hasSpaceProfile = state.userInfo?.hasSpaceProfile,
    )
    MessageAppScaffold(topBar = { AppTopBar(title = stringResource(R.string.w14_msg_chat_settings), navigationIcon = { AppIconButton(onClick = onBack) { AppIcon(rememberAppBackIcon(), stringResource(R.string.w14_back)) } }) }) { padding ->
        val scrollState = rememberScrollState()
        StatusBarScrollableContent(scrollState, enabled = !confirmBlock && !confirmIntercept)
        Column(Modifier.fillMaxSize().responsiveContentWidth().padding(padding).verticalScroll(scrollState)) {
            MessageSettingRow(
                title = state.userInfo?.name ?: userName,
                subtitle = if (canOpenPeerSpace) "UID: $talkerId" else "",
                enabled = canOpenPeerSpace,
                onClick = { if (canOpenPeerSpace) onOpenLink("bilibili://space/$talkerId") },
            ) {
                PageAwareAsyncImage(
                    model = state.userInfo?.face,
                    contentDescription = stringResource(R.string.w14_avatar_cd),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(48.dp).clip(CircleShape),
                )
            }
            MessageSettingRow(stringResource(R.string.w14_msg_dnd), enabled = enabled && info.isDnd != null, onClick = model::toggleDnd) {
                AppSwitch(info.isDnd == true, { model.toggleDnd() }, enabled = enabled && info.isDnd != null)
            }
            if (info.showPushSetting) MessageSettingRow(stringResource(R.string.w14_msg_receive_push), enabled = enabled && info.pushMuted != null, onClick = model::togglePushMuted) {
                AppSwitch(info.pushMuted == false, { model.togglePushMuted() }, enabled = enabled && info.pushMuted != null)
            }
            MessageSettingRow(stringResource(R.string.w14_msg_pin_chat), enabled = enabled && info.isPinned != null, onClick = model::togglePinned) {
                AppSwitch(info.isPinned == true, { model.togglePinned() }, enabled = enabled && info.isPinned != null)
            }
            MessageSettingRow(stringResource(R.string.w14_msg_block_user), enabled = enabled && info.followStatus != null,
                onClick = { if (info.followStatus == 128) model.toggleBlocked() else confirmBlock = true }) {
                AppSwitch(info.followStatus == 128, { if (info.followStatus == 128) model.toggleBlocked() else confirmBlock = true }, enabled = enabled && info.followStatus != null)
            }
            MessageSettingRow(stringResource(if (info.isIntercept == true) R.string.w14_msg_unintercept else R.string.w14_msg_intercept), enabled = enabled && info.isIntercept != null,
                onClick = { if (info.isIntercept == true) model.toggleIntercept() else confirmIntercept = true })
            MessageSettingRow(stringResource(R.string.w14_report), onClick = { onOpenLink("https://account.bilibili.com/h5/account-h5/gr/report?navhide=1&targetmid=$talkerId&$webThemeQuery") })
            if (info.isLimit == true) AppText(stringResource(R.string.w14_msg_session_limited), Modifier.padding(16.dp))
            if (info.reportLimit == true) AppText(stringResource(R.string.w14_msg_report_limited), Modifier.padding(16.dp))
            state.sessionControlError?.let { errorEvent ->
                LaunchedEffect(errorEvent.id, model) {
                    kotlinx.coroutines.delay(3_000L)
                    model.consumeSessionControlError(errorEvent.id)
                }
                AppText(errorEvent.message, Modifier.padding(16.dp))
            }
            AppTextButton(onClick = model::loadSessionControlInfo, enabled = !state.isSessionControlLoading) { AppText(stringResource(R.string.w14_msg_refresh_status)) }
        }
    }
    if (confirmBlock) MessageConfirmDialog(stringResource(R.string.w14_msg_confirm_block_title), stringResource(R.string.w14_msg_confirm_block_desc), onDismiss = { confirmBlock = false }) { confirmBlock = false; model.toggleBlocked() }
    if (confirmIntercept) MessageConfirmDialog(stringResource(R.string.w14_msg_intercept), stringResource(R.string.w14_msg_confirm_intercept_desc), onDismiss = { confirmIntercept = false }) { confirmIntercept = false; model.toggleIntercept() }
}
