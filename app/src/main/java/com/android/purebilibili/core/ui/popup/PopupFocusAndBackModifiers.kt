package com.android.purebilibili.core.ui.popup

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import com.android.purebilibili.core.ui.CommentWindowNavigation
import com.android.purebilibili.core.ui.components.AppSingleChoicePopupRequest

/**
 * 弹窗键盘焦点接管与预测性返回绑定：
 * - 键盘模式下打开时将焦点迁入弹层；
 * - 在同窗评论返回栈之上注册预测性返回手势，支持嵌套返回与收缩预览。
 */
@Composable
internal fun PopupFocusAndBackEffect(
    request: AppSingleChoicePopupRequest,
    morph: PopupMorphState,
    menuFocus: FocusRequester,
    controller: AppGlassChoicePopupController,
) {
    val inputModeManager = LocalInputModeManager.current
    LaunchedEffect(request, inputModeManager.inputMode) {
        if (request.menu?.requestKeyboardFocus != false && inputModeManager.inputMode == InputMode.Keyboard) {
            withFrameNanos { }
            menuFocus.requestFocus()
        }
    }
    val activeMenu = request.menu
    CommentWindowNavigation {
        AppGlassPopupPredictiveBackHandler(
            state = morph.predictiveBack,
            gesturesEnabled = morph.opening,
            predictiveShrinkEnabled = activeMenu?.canNavigateBack?.invoke() != true,
            onGestureStarted = controller::cancelPress,
            onBackCompleted = controller::requestBackNavigation,
        )
    }
}

/**
 * 弹窗外层焦点围栏、Escape 退出、无障碍窗格语义与空白处点击关闭拦截。
 * 关闭动画期间立即放行底层页面手势，避免点选菜单项后底层列表短暂无法滑动。
 */
internal fun Modifier.popupOverlayFocusAndDismiss(
    menuFocus: FocusRequester,
    title: String,
    opening: Boolean,
    onBackNavigation: () -> Unit,
    onUserDismiss: () -> Unit,
): Modifier = this
    .focusRequester(menuFocus)
    .focusProperties { onExit = { cancelFocusChange() } }
    .focusGroup()
    .onPreviewKeyEvent {
        if (it.key == Key.Escape && it.type == KeyEventType.KeyUp) {
            onBackNavigation()
            true
        } else false
    }
    .semantics {
        if (title.isNotBlank()) paneTitle = title
        isTraversalGroup = true
    }
    .then(
        if (opening) {
            Modifier.pointerInput(Unit) { detectTapGestures { onUserDismiss() } }
        } else {
            Modifier
        },
    )
