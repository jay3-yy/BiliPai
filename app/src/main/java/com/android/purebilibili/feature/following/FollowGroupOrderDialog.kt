package com.android.purebilibili.feature.following

import com.android.purebilibili.app.StatusBarScrollableContent

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.components.*
import com.android.purebilibili.data.model.response.RelationTagItem
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.util.localizedString
import com.android.purebilibili.core.ui.AppDialogAction

@Composable
internal fun FollowGroupOrderDialog(
    ownerMid: Long,
    onDismiss: () -> Unit,
    onSaved: (AccountSessionIdentity, List<RelationTagItem>) -> Unit,
    modifier: Modifier = Modifier,
    model: FollowGroupOrderViewModel = viewModel(key = "follow_group_order_$ownerMid"),
) {
    val identity by TokenManager.accountIdentity.collectAsStateWithLifecycle()
    val state by model.state.collectAsStateWithLifecycle()
    val latestDismiss by rememberUpdatedState(onDismiss)
    val latestSaved by rememberUpdatedState(onSaved)
    LaunchedEffect(model, identity) {
        if (identity.mid != ownerMid || ownerMid <= 0L || state.identity != identity) latestDismiss()
        else model.load()
    }
    LaunchedEffect(state.saved, state.identity) {
        if (state.saved && state.identity == identity) {
            model.consumeSaved()
            latestSaved(identity, state.draft)
            latestDismiss()
        }
    }
    if (identity.mid == ownerMid && state.identity == identity) {
        FollowGroupOrderContent(state, model::move, model::save, model::load, onDismiss, modifier)
    }
}

@Composable
internal fun FollowGroupOrderContent(
    state: FollowGroupOrderState,
    onMove: (Long, Long) -> Unit,
    onSave: () -> Unit,
    onReload: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    var draggedId by remember(state.identity) { mutableStateOf<Long?>(null) }
    val dragCenter = remember { mutableFloatStateOf(0f) }
    val latestGroups by rememberUpdatedState(state.draft)
    val latestMove by rememberUpdatedState(onMove)
    var pendingDiscard by remember(state.identity) { mutableStateOf<String?>(null) }
    val busy = state.loading || state.saving
    val requestDismiss: () -> Unit = {
        if (!state.saving) {
            if (state.dirty) pendingDiscard = "close" else onDismiss()
        }
    }
    val listHeight = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
        .minus(260.dp).coerceIn(64.dp, 420.dp)
    AppAlertDialog(
        modifier = modifier,
        onDismissRequest = requestDismiss,
        title = { AppText(stringResource(R.string.w14_follow_group_order_title)) },
        text = {
            Column {
                AppText(stringResource(R.string.w14_follow_group_order_hint))
                if (state.loading) AppText(stringResource(R.string.w14_loading_groups), Modifier.padding(vertical = 12.dp))
                state.error?.let { AppText(it, Modifier.padding(vertical = 8.dp)) }
                if (state.original != null && state.draft.isEmpty()) AppText(stringResource(R.string.w14_no_custom_groups), Modifier.padding(vertical = 12.dp))
                if (state.draft.isNotEmpty()) {
                    StatusBarScrollableContent(listState, enabled = !busy && draggedId == null, overlay = true)
                    LazyColumn(
                        state = listState,
                        userScrollEnabled = !busy && draggedId == null,
                        modifier = Modifier.fillMaxWidth().heightIn(max = listHeight).appScrollBoundaryHaptics(listState),
                    ) {
                        itemsIndexed(state.draft, key = { _, tag -> tag.tagid }) { index, tag ->
                            val dragging = draggedId == tag.tagid
                            AppListItem(
                                modifier = Modifier
                                    .zIndex(if (dragging) 1f else 0f)
                                    .graphicsLayer {
                                        val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == tag.tagid }
                                        translationY = if (draggedId == tag.tagid && info != null) dragCenter.floatValue - info.offset - info.size / 2f else 0f
                                        shadowElevation = if (draggedId == tag.tagid) 4.dp.toPx() else 0f
                                    },
                                headlineContent = { AppText(tag.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                supportingContent = { AppText(stringResource(R.string.w14_people_count_fmt, tag.count)) },
                                trailingContent = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        AppIconButton(
                                            onClick = { onMove(tag.tagid, state.draft[index - 1].tagid) },
                                            enabled = !busy && draggedId == null && index > 0,
                                        ) { AppIcon(Icons.Outlined.KeyboardArrowUp, stringResource(R.string.w14_spc_move_up_fmt, tag.name)) }
                                        AppIconButton(
                                            onClick = { onMove(tag.tagid, state.draft[index + 1].tagid) },
                                            enabled = !busy && draggedId == null && index < state.draft.lastIndex,
                                        ) { AppIcon(Icons.Outlined.KeyboardArrowDown, stringResource(R.string.w14_spc_move_down_fmt, tag.name)) }
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .semantics {
                                                    contentDescription = localizedString(R.string.w14_spc_drag_fmt, "长按拖动${tag.name}", tag.name)
                                                    customActions = if (busy) emptyList() else buildList {
                                                        if (index > 0) add(CustomAccessibilityAction(localizedString(R.string.w14_move_up, "上移")) { onMove(tag.tagid, state.draft[index - 1].tagid); true })
                                                        if (index < state.draft.lastIndex) add(CustomAccessibilityAction(localizedString(R.string.w14_move_down, "下移")) { onMove(tag.tagid, state.draft[index + 1].tagid); true })
                                                    }
                                                }
                                                .focusable(!busy)
                                                .pointerInput(tag.tagid, busy) {
                                                    if (!busy) detectDragGesturesAfterLongPress(
                                                        onDragStart = {
                                                            listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == tag.tagid }?.let { info ->
                                                                draggedId = tag.tagid
                                                                dragCenter.floatValue = info.offset + info.size / 2f
                                                            }
                                                        },
                                                        onDragEnd = { draggedId = null },
                                                        onDragCancel = { draggedId = null },
                                                        onDrag = { change, amount ->
                                                            if (draggedId == tag.tagid) {
                                                                change.consume()
                                                                val layout = listState.layoutInfo
                                                                val top = layout.viewportStartOffset.toFloat()
                                                                val bottom = layout.viewportEndOffset.toFloat()
                                                                dragCenter.floatValue = (dragCenter.floatValue + amount.y).coerceIn(top, bottom)
                                                                val source = layout.visibleItemsInfo.firstOrNull { it.key == tag.tagid }
                                                                val target = layout.visibleItemsInfo.firstOrNull { it.key != tag.tagid && dragCenter.floatValue >= it.offset && dragCenter.floatValue <= it.offset + it.size }
                                                                // 等上一轮移动完成布局后再交换，避免使用旧位置来回换位。
                                                                if (source?.index == latestGroups.indexOfFirst { it.tagid == tag.tagid } && target != null) {
                                                                    (target.key as? Long)?.let { latestMove(tag.tagid, it) }
                                                                }
                                                                // 只在手指移动时滚动，不启动常驻逐帧任务。
                                                                val edge = 48.dp.toPx()
                                                                val scroll = when {
                                                                    dragCenter.floatValue < top + edge -> -12.dp.toPx()
                                                                    dragCenter.floatValue > bottom - edge -> 12.dp.toPx()
                                                                    else -> 0f
                                                                }
                                                                if (scroll != 0f) listState.dispatchRawDelta(scroll)
                                                            }
                                                        },
                                                    )
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) { AppIcon(Icons.Outlined.DragHandle, null) }
                                    }
                                },
                            )
                        }
                    }
                }
                AppTextButton(
                    enabled = !busy && draggedId == null,
                    onClick = { if (state.dirty) pendingDiscard = "reload" else onReload() },
                ) { AppText(stringResource(if (state.original == null) R.string.w14_retry else R.string.w14_reload_short)) }
            }
        },
        confirmButton = {
            AppDialogAction(onClick = onSave, enabled = state.dirty && !busy && draggedId == null) {
                AppText(stringResource(if (state.saving) R.string.w14_saving else R.string.w14_save))
            }
        },
        dismissButton = { AppDialogAction(onClick = requestDismiss, enabled = !state.saving) { AppText(stringResource(R.string.w14_cancel)) } },
    )
    if (pendingDiscard != null) {
        AppAlertDialog(
            onDismissRequest = { pendingDiscard = null },
            title = { AppText(stringResource(R.string.w14_discard_order_title)) },
            text = { AppText(stringResource(R.string.w14_discard_order_desc)) },
            confirmButton = { AppDialogAction(onClick = {
                val reload = pendingDiscard == "reload"
                pendingDiscard = null
                if (reload) onReload() else onDismiss()
            }) { AppText(stringResource(R.string.w14_discard_changes)) } },
            dismissButton = { AppDialogAction(onClick = { pendingDiscard = null }) { AppText(stringResource(R.string.w14_continue_editing)) } },
        )
    }
}
