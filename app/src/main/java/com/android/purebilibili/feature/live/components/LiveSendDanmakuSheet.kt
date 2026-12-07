package com.android.purebilibili.feature.live.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ClearAll
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.LocalNavigationBackHandler
import com.android.purebilibili.core.ui.components.*
import com.android.purebilibili.data.repository.LiveDanmakuPermission
import com.android.purebilibili.feature.live.LiveDanmakuItem
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource

/** 页面底部共用的弹幕编辑器；键盘、表情共用草稿，成功发送后由调用方清理。 */
@Composable
fun LiveSendDanmakuSheet(
    onDismiss: () -> Unit,
    onSend: (String, Int, Int) -> Unit,
    message: TextFieldValue,
    onMessageChange: (TextFieldValue) -> Unit,
    permission: LiveDanmakuPermission = LiveDanmakuPermission(),
    replyTarget: LiveDanmakuItem? = null,
    onOpenEmote: (() -> Unit)? = null,
    isSending: Boolean = false,
    onClearReply: () -> Unit = {},
    emoticonContent: (@Composable () -> Unit)? = null,
    emoticonPackages: List<com.android.purebilibili.data.repository.LiveEmoticonPackage> = emptyList(),
    modifier: Modifier = Modifier,
    medalContent: (@Composable () -> Unit)? = null,
) {
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val showingEmoticons = emoticonContent != null
    val maxLength = permission.maxLength.takeIf { it > 0 } ?: 40
    val canSend = !isSending && permission.canSend && message.text.isNotBlank() && message.text.length <= maxLength
    val dismiss = {
        focusManager.clearFocus(force = true)
        keyboard?.hide()
        onDismiss()
    }
    val send: (String) -> Unit = { text ->
        if (!isSending && permission.canSend && text.isNotBlank() && text.length <= maxLength) {
            onSend(text.trim(), 16777215, 1)
        }
    }
    LocalNavigationBackHandler(enabled = true) { dismiss() }
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .then(if (showingEmoticons) Modifier else Modifier.imePadding())
            .navigationBarsPadding()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
    ) {
        val panelHeight = maxHeight * 0.5f
        Box(Modifier.fillMaxSize().clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClickLabel = stringResource(R.string.w12_live_close_input_keep_draft),
            onClick = dismiss,
        ))
        com.android.purebilibili.core.ui.AppPopupSurface(
            type = com.android.purebilibili.core.ui.AppPopupSurfaceType.SHEET,
            modifier = Modifier.align(Alignment.BottomCenter).widthIn(max = 640.dp).fillMaxWidth(),
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            containerColor = AppSurfaceTokens.surface(),
            tonalElevation = 8.dp,
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 8.dp, top = 2.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIconButton(onClick = { onOpenEmote?.invoke() }, enabled = !isSending) {
                        AppIcon(Icons.Outlined.EmojiEmotions, stringResource(if (showingEmoticons) R.string.w12_live_switch_keyboard else R.string.w12_emote),
                            tint = if (showingEmoticons) AppContentColors.accent() else AppContentColors.secondaryText())
                    }
                    Spacer(Modifier.width(12.dp))
                    LiveRichDanmakuEditor(
                        value = message,
                        onValueChange = onMessageChange,
                        replyName = replyTarget?.uname,
                        onClearReply = onClearReply,
                        packages = emoticonPackages,
                        showingEmoticons = showingEmoticons,
                        isSending = isSending,
                        onSend = send,
                        modifier = Modifier.weight(1f),
                    )
                    if (replyTarget != null) {
                        AppIconButton(onClick = onClearReply, enabled = !isSending, modifier = Modifier.size(30.dp)) {
                            AppIcon(Icons.Outlined.Close, stringResource(R.string.w12_live_cancel_reply_keep_text))
                        }
                    }
                    if (message.text.isNotEmpty()) {
                        AppIconButton(onClick = { onMessageChange(TextFieldValue("")) }, enabled = !isSending) {
                            AppIcon(Icons.Outlined.ClearAll, stringResource(R.string.w12_live_clear_text_keep_reply))
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    AppIconButton(onClick = { send(message.text) }, enabled = canSend) {
                        AppIcon(Icons.AutoMirrored.Outlined.Send, stringResource(if (isSending) R.string.w12_sending else R.string.w12_send),
                            tint = if (canSend) AppContentColors.accent() else AppContentColors.secondaryText())
                    }
                }
                if (medalContent != null) {
                    Box(Modifier.padding(horizontal = 16.dp)) { medalContent() }
                }
                if (!permission.canSend || message.text.length > maxLength) {
                    AppText(
                        if (!permission.canSend) permission.statusText else stringResource(R.string.w12_live_dm_max_chars_hint_fmt, maxLength),
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                        color = AppContentColors.secondaryText(), style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (emoticonContent != null) {
                    Box(Modifier.fillMaxWidth().heightIn(max = panelHeight)) { emoticonContent() }
                }
            }
        }
    }
}
