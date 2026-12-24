package com.android.purebilibili.feature.home

import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.components.AppBulletinController
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.LocalAppBulletinController
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppDialogActionTone

/** 提示事件及计时在独立组合范围内处理，不让提示变化重组首页分页与导航。 */
@Composable
internal fun HomeRefreshFeedbackHost(
    viewModel: HomeViewModel,
    snackbarHostState: SnackbarHostState,
    currentCategory: HomeCategory,
    isRefreshing: Boolean,
    homeFeedWorkAllowed: Boolean,
    useRegularHomeGrid: Boolean,
    gridStates: Map<HomeCategory, HomeFeedGridState>,
    easterEggEnabled: Boolean,
    refreshDeltaTipText: MutableState<String?>,
    easterEggDialogVisible: MutableState<Boolean>,
    bulletinController: AppBulletinController? = LocalAppBulletinController.current,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val refreshKey by viewModel.refreshKey.collectAsStateWithLifecycle()
    val refreshMessage by viewModel.refreshMessage.collectAsStateWithLifecycle()
    val refreshMessageHandledKey by viewModel.refreshMessageHandledKey.collectAsStateWithLifecycle()
    val refreshNewItemsKey by viewModel.refreshNewItemsKey.collectAsStateWithLifecycle()
    val refreshNewItemsCount by viewModel.refreshNewItemsCount.collectAsStateWithLifecycle()
    val refreshNewItemsHandledKey by viewModel.refreshNewItemsHandledKey.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel, snackbarHostState, bulletinController) {
        viewModel.feedbackEvents.collect { event ->
            val undoTokenId = event.undoTokenId
            val undoLabel = if (undoTokenId != null) context.getString(R.string.w13_undo) else null
            if (bulletinController != null) {
                bulletinController.show(
                    message = event.message,
                    actionLabel = undoLabel,
                    onAction = undoTokenId?.let { id -> { viewModel.undoNotInterested(id) } },
                )
            } else {
                val result = snackbarHostState.showSnackbar(
                    message = event.message,
                    actionLabel = undoLabel,
                    duration = SnackbarDuration.Short
                )
                if (result == SnackbarResult.ActionPerformed && undoTokenId != null) {
                    viewModel.undoNotInterested(undoTokenId)
                }
            }
        }
    }
    val effectMatchHintsEnabled by com.android.purebilibili.core.plugin.PluginStore
        .effectMatchHintsEnabledFlow(context)
        .collectAsStateWithLifecycle(initialValue = false)
    val filterFeedbackEvent by com.android.purebilibili.core.plugin.json.JsonPluginManager.filterFeedbackEvent.collectAsStateWithLifecycle()

    //  当有视频被过滤时显示提示（受「显示插件生效提示」开关控制）
    LaunchedEffect(filterFeedbackEvent?.id, effectMatchHintsEnabled, bulletinController) {
        val event = filterFeedbackEvent ?: return@LaunchedEffect
        try {
            if (effectMatchHintsEnabled && event.count > 0) {
                val message = context.getString(R.string.w8h_filtered_videos_msg, event.count)
                if (bulletinController != null) {
                    bulletinController.show(message = message)
                } else {
                    snackbarHostState.showSnackbar(
                        message = message,
                        duration = SnackbarDuration.Short
                    )
                }
            }
        } finally {
            com.android.purebilibili.core.plugin.json.JsonPluginManager.consumeFilterFeedbackEvent(event.id)
        }
    }

    var showEasterEggDialog by easterEggDialogVisible

    //  [彩蛋] 下拉刷新成功后显示趣味提示（仅在开关开启时）
    LaunchedEffect(refreshKey, easterEggEnabled, bulletinController) {
        val currentRefreshKey = refreshKey
        val message = refreshMessage
        if (
            message != null &&
            shouldHandleRefreshNewItemsEvent(currentRefreshKey, refreshMessageHandledKey) &&
            easterEggEnabled
        ) {
            viewModel.markRefreshMessageHandled(currentRefreshKey)
            if (bulletinController != null) {
                bulletinController.show(
                    message = message,
                    actionLabel = context.getString(R.string.w8h_close_easter_egg),
                    onAction = { showEasterEggDialog = true },
                )
            } else {
                val result = snackbarHostState.showSnackbar(
                    message = message,
                    actionLabel = context.getString(R.string.w8h_close_easter_egg),
                    duration = SnackbarDuration.Short
                )
                if (result == SnackbarResult.ActionPerformed) {
                    showEasterEggDialog = true
                }
            }
        }
    }

    LaunchedEffect(refreshNewItemsKey, isRefreshing, currentCategory, homeFeedWorkAllowed, useRegularHomeGrid) {
        if (!homeFeedWorkAllowed) return@LaunchedEffect
        val refreshKey = refreshNewItemsKey
        if (!shouldHandleRefreshNewItemsEvent(refreshKey, refreshNewItemsHandledKey)) {
            return@LaunchedEffect
        }
        val count = refreshNewItemsCount ?: return@LaunchedEffect
        if (count > 0) {
            val targetGridState = when (currentCategory) {
                HomeCategory.RECOMMEND -> gridStates[HomeCategory.RECOMMEND]
                HomeCategory.FOLLOW -> gridStates[HomeCategory.FOLLOW]
                else -> null
            }
            if (targetGridState != null && shouldResetToTopAfterIncrementalRefresh(
                    currentCategory = currentCategory,
                    newItemsCount = count,
                    isRefreshing = isRefreshing,
                    firstVisibleItemIndex = targetGridState.firstVisibleItemIndex,
                    firstVisibleItemScrollOffset = targetGridState.firstVisibleItemScrollOffset
                )
            ) {
                // 等 PullToRefresh 释放手势后再回顶，避免在手势临界点抢占滚动。
                yield()
                targetGridState.scrollToItem(0)
            }
        }
        refreshDeltaTipText.value = if (count > 0) context.getString(R.string.w8h_new_items_tip, count) else context.getString(R.string.w8h_no_new_items_tip)
        // The scroll/result has been handled; leaving during the tip must not replay it on return.
        viewModel.markRefreshNewItemsHandled(refreshKey)
        try {
            delay(2200)
        } finally {
            refreshDeltaTipText.value = null
        }
    }

    //  [彩蛋] 关闭确认对话框
    if (showEasterEggDialog) {
        AppAlertDialog(
            onDismissRequest = { showEasterEggDialog = false },
            title = {
                AppText(
                    stringResource(R.string.w8h_easter_egg_dialog_title),
                    color = AppContentColors.primaryText()
                )
            },
            text = {
                AppText(
                    stringResource(R.string.w8h_easter_egg_dialog_body),
                    color = AppContentColors.secondaryText()
                )
            },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        coroutineScope.launch {
                            SettingsManager.setEasterEggEnabled(context, false)
                        }
                        showEasterEggDialog = false
                    }
                , tone = AppDialogActionTone.DESTRUCTIVE) { AppText(stringResource(R.string.w8h_close_easter_egg)) }
            },
            dismissButton = {
                AppDialogAction(
                    onClick = { showEasterEggDialog = false }
                ) { AppText(stringResource(R.string.w8h_keep_easter_egg)) }
            },
            containerColor = AppSurfaceTokens.cardContainer()
        )
    }
}
