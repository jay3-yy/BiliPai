package com.android.purebilibili.feature.settings

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable

/**
 * 兼容入口：已收口至统一 [Material3AppUpdateDialog]（底层由 `AppAlertDialog` 按当前主题和
 * `popupGlassEnabled` 自动分派至 Miuix `WindowDialog`、液态玻璃弹窗或 MD3 对话框）。
 */
@Composable
internal fun MiuixAppUpdateDialog(
    state: AppUpdateDialogState,
    actions: AppUpdateDialogActions,
    contentScrollState: ScrollState,
) = Material3AppUpdateDialog(
    state = state,
    actions = actions,
    contentScrollState = contentScrollState,
)
