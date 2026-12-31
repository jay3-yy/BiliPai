package com.android.purebilibili.feature.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppHapticScene
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppCheckbox
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.rememberAppBookmarkIcon
import com.android.purebilibili.core.ui.rememberAppDownloadIcon
import com.android.purebilibili.core.ui.rememberAppHapticFeedback
import com.android.purebilibili.core.ui.rememberAppHistoryIcon
import com.android.purebilibili.core.ui.rememberAppInboxIcon
import com.android.purebilibili.core.ui.rememberAppLikeIcon
import com.android.purebilibili.core.ui.rememberAppTvIcon
import com.android.purebilibili.core.ui.rememberAppWatchLaterIcon

enum class HomeDrawerMenuItem(val id: String) {
    ACCOUNT_SWITCH("account_switch"),
    OFFLINE_CACHE("offline_cache"),
    HISTORY("history"),
    BANGUMI("bangumi"),
    FAVORITE("favorite"),
    LIKED_VIDEOS("liked_videos"),
    WATCH_LATER("watch_later"),
    INBOX("inbox"),
    LISTEN_VIDEO("listen_video");

    companion object {
        private val byId = entries.associateBy(HomeDrawerMenuItem::id)
        fun fromId(id: String): HomeDrawerMenuItem? = byId[id.trim()]
    }
}

val DEFAULT_HOME_DRAWER_ITEM_ORDER_IDS: List<String> = HomeDrawerMenuItem.entries.map { it.id }

fun normalizeHomeDrawerItemOrderIds(orderIds: List<String>): List<String> {
    val valid = orderIds
        .mapNotNull { HomeDrawerMenuItem.fromId(it)?.id }
        .distinct()
    val missing = DEFAULT_HOME_DRAWER_ITEM_ORDER_IDS.filterNot { it in valid }
    return valid + missing
}

fun parseHomeDrawerItemOrder(raw: String?): List<HomeDrawerMenuItem> {
    val ids = if (raw.isNullOrBlank()) {
        DEFAULT_HOME_DRAWER_ITEM_ORDER_IDS
    } else {
        normalizeHomeDrawerItemOrderIds(raw.split(','))
    }
    return ids.mapNotNull(HomeDrawerMenuItem::fromId)
}

fun serializeHomeDrawerItemOrderIds(orderIds: List<String>): String =
    normalizeHomeDrawerItemOrderIds(orderIds).joinToString(",")

fun moveHomeDrawerItem(orderIds: List<String>, id: String, delta: Int): List<String> {
    val normalized = normalizeHomeDrawerItemOrderIds(orderIds)
    val index = normalized.indexOf(id)
    if (index < 0) return normalized
    val targetIndex = (index + delta).coerceIn(0, normalized.lastIndex)
    if (targetIndex == index) return normalized
    return normalized.toMutableList().apply {
        val moved = removeAt(index)
        add(targetIndex, moved)
    }
}

fun moveHomeDrawerItemTo(orderIds: List<String>, fromIndex: Int, toIndex: Int): List<String> {
    val normalized = normalizeHomeDrawerItemOrderIds(orderIds)
    if (fromIndex !in normalized.indices) return normalized
    val targetIndex = toIndex.coerceIn(0, normalized.lastIndex)
    if (targetIndex == fromIndex) return normalized
    return normalized.toMutableList().apply {
        val moved = removeAt(fromIndex)
        add(targetIndex, moved)
    }
}

fun normalizeHomeDrawerHiddenItemIds(hiddenIds: Collection<String>): Set<String> =
    hiddenIds.mapNotNull { HomeDrawerMenuItem.fromId(it)?.id }.toSet()

fun parseHomeDrawerHiddenItemIds(raw: String?): Set<String> =
    if (raw.isNullOrBlank()) emptySet() else normalizeHomeDrawerHiddenItemIds(raw.split(','))

fun serializeHomeDrawerHiddenItemIds(hiddenIds: Collection<String>): String {
    val normalized = normalizeHomeDrawerHiddenItemIds(hiddenIds)
    return HomeDrawerMenuItem.entries.filter { it.id in normalized }.joinToString(",") { it.id }
}

fun resolveVisibleHomeDrawerItems(
    orderIds: List<String>,
    hiddenIds: Set<String>,
    includeAccountSwitch: Boolean,
): List<HomeDrawerMenuItem> {
    val normalizedHidden = normalizeHomeDrawerHiddenItemIds(hiddenIds)
    return normalizeHomeDrawerItemOrderIds(orderIds)
        .mapNotNull(HomeDrawerMenuItem::fromId)
        .filter { item ->
            item.id !in normalizedHidden &&
                (item != HomeDrawerMenuItem.ACCOUNT_SWITCH || includeAccountSwitch)
        }
}

@Composable
internal fun HomeDrawerMenuItem.displayTitle(): String = when (this) {
    HomeDrawerMenuItem.ACCOUNT_SWITCH -> stringResource(R.string.home_switch_account)
    HomeDrawerMenuItem.OFFLINE_CACHE -> stringResource(R.string.drawer_offline_cache)
    HomeDrawerMenuItem.HISTORY -> stringResource(R.string.bottom_nav_history_desc)
    HomeDrawerMenuItem.BANGUMI -> stringResource(R.string.drawer_bangumi_films)
    HomeDrawerMenuItem.FAVORITE -> stringResource(R.string.drawer_my_favorites)
    HomeDrawerMenuItem.LIKED_VIDEOS -> stringResource(R.string.drawer_my_likes)
    HomeDrawerMenuItem.WATCH_LATER -> stringResource(R.string.bottom_nav_watch_later_desc)
    HomeDrawerMenuItem.INBOX -> stringResource(R.string.drawer_message_center)
    HomeDrawerMenuItem.LISTEN_VIDEO -> stringResource(R.string.w13_listen_video)
}

@Composable
internal fun rememberHomeDrawerMenuIcon(item: HomeDrawerMenuItem): ImageVector = when (item) {
    HomeDrawerMenuItem.ACCOUNT_SWITCH -> Icons.Outlined.SwapHoriz
    HomeDrawerMenuItem.OFFLINE_CACHE -> rememberAppDownloadIcon()
    HomeDrawerMenuItem.HISTORY -> rememberAppHistoryIcon()
    HomeDrawerMenuItem.BANGUMI -> rememberAppTvIcon()
    HomeDrawerMenuItem.FAVORITE -> rememberAppBookmarkIcon()
    HomeDrawerMenuItem.LIKED_VIDEOS -> rememberAppLikeIcon()
    HomeDrawerMenuItem.WATCH_LATER -> rememberAppWatchLaterIcon()
    HomeDrawerMenuItem.INBOX -> rememberAppInboxIcon()
    HomeDrawerMenuItem.LISTEN_VIDEO -> Icons.Outlined.LibraryMusic
}

@Composable
internal fun HomeDrawerOrderDialog(
    currentOrderIds: List<String>,
    currentHiddenIds: Set<String> = emptySet(),
    onSave: (orderIds: List<String>, hiddenIds: Set<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var draftOrder by remember(currentOrderIds) {
        mutableStateOf(normalizeHomeDrawerItemOrderIds(currentOrderIds))
    }
    var draftHidden by remember(currentHiddenIds) {
        mutableStateOf(normalizeHomeDrawerHiddenItemIds(currentHiddenIds))
    }
    val listState = rememberLazyListState()
    var draggedId by remember(currentOrderIds) { mutableStateOf<String?>(null) }
    val dragCenter = remember { mutableFloatStateOf(0f) }
    val latestOrder by rememberUpdatedState(draftOrder)
    val latestHidden by rememberUpdatedState(draftHidden)
    val dragStartHaptic = rememberAppHapticFeedback(AppHapticScene.LONG_PRESS)
    val reorderHaptic = rememberAppHapticFeedback(AppHapticScene.ADJUSTMENT)
    val itemShape = AppShapes.container(ContainerLevel.Card)
    val moveUpLabel = stringResource(R.string.common_move_up)
    val moveDownLabel = stringResource(R.string.common_move_down)
    val dragHandleCd = stringResource(R.string.reorder_drag_handle_cd)

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(stringResource(R.string.drawer_reorder_dialog_title)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppText(
                        text = stringResource(R.string.drawer_reorder_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                        modifier = Modifier.weight(1f),
                    )
                    com.android.purebilibili.core.ui.components.AppTextButton(
                        enabled = draggedId == null,
                        onClick = {
                            draggedId = null
                            draftOrder = DEFAULT_HOME_DRAWER_ITEM_ORDER_IDS
                            draftHidden = emptySet()
                        },
                    ) {
                        AppText(stringResource(R.string.drawer_reorder_reset))
                    }
                }
                LazyColumn(
                    state = listState,
                    userScrollEnabled = draggedId == null,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                ) {
                    itemsIndexed(draftOrder, key = { _, id -> id }) { index, id ->
                        val item = HomeDrawerMenuItem.fromId(id) ?: return@itemsIndexed
                        val dragging = draggedId == id
                        val visible = id !in draftHidden
                        val toggleVisibility = {
                            draftHidden = if (id in latestHidden) latestHidden - id else latestHidden + id
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .zIndex(if (dragging) 1f else 0f)
                                .graphicsLayer {
                                    val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == id }
                                    translationY = if (draggedId == id && info != null) {
                                        dragCenter.floatValue - info.offset - info.size / 2f
                                    } else {
                                        0f
                                    }
                                    scaleX = if (dragging) 1.02f else 1f
                                    scaleY = if (dragging) 1.02f else 1f
                                    shadowElevation = if (dragging) 8.dp.toPx() else 0f
                                    shape = itemShape
                                    clip = true
                                }
                                .background(
                                    if (dragging) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                                    }
                                )
                                .pointerInput(id) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            listState.layoutInfo.visibleItemsInfo
                                                .firstOrNull { it.key == id }
                                                ?.let { info ->
                                                    draggedId = id
                                                    dragCenter.floatValue = info.offset + info.size / 2f
                                                    dragStartHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                }
                                        },
                                        onDragEnd = {
                                            if (draggedId == id) {
                                                reorderHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            draggedId = null
                                        },
                                        onDragCancel = { draggedId = null },
                                        onDrag = { change, amount ->
                                            if (draggedId != id) return@detectDragGesturesAfterLongPress
                                            change.consume()
                                            val layout = listState.layoutInfo
                                            val top = layout.viewportStartOffset.toFloat()
                                            val bottom = layout.viewportEndOffset.toFloat()
                                            val center = (dragCenter.floatValue + amount.y).coerceIn(top, bottom)
                                            dragCenter.floatValue = center
                                            val from = latestOrder.indexOf(id)
                                            val source = layout.visibleItemsInfo.firstOrNull { it.key == id }
                                            val target = layout.visibleItemsInfo.firstOrNull { entry ->
                                                if (entry.key == id || center < entry.offset || center >= entry.offset + entry.size) {
                                                    return@firstOrNull false
                                                }
                                                val midpoint = entry.offset + entry.size / 2f
                                                (entry.index > from && amount.y > 0f && center >= midpoint) ||
                                                    (entry.index < from && amount.y < 0f && center <= midpoint)
                                            }
                                            if (from >= 0 && source?.index == from && target != null) {
                                                draftOrder = moveHomeDrawerItemTo(latestOrder, from, target.index)
                                                reorderHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            val edge = 48.dp.toPx()
                                            val scroll = when {
                                                amount.y < 0f && center < top + edge -> -12.dp.toPx()
                                                amount.y > 0f && center > bottom - edge -> 12.dp.toPx()
                                                else -> 0f
                                            }
                                            if (scroll != 0f) listState.dispatchRawDelta(scroll)
                                        },
                                    )
                                }
                                .toggleable(
                                    value = visible,
                                    enabled = draggedId == null,
                                    role = Role.Checkbox,
                                    onValueChange = { toggleVisibility() },
                                )
                                .padding(start = 6.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppCheckbox(
                                checked = visible,
                                onCheckedChange = null,
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            AppIcon(
                                imageVector = rememberHomeDrawerMenuIcon(item),
                                contentDescription = null,
                                tint = if (visible) {
                                    AppContentColors.secondaryText()
                                } else {
                                    AppContentColors.secondaryText().copy(alpha = 0.45f)
                                },
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            AppText(
                                text = item.displayTitle(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (visible) {
                                    AppContentColors.primaryText()
                                } else {
                                    AppContentColors.secondaryText()
                                },
                                modifier = Modifier.weight(1f),
                            )
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .semantics {
                                        contentDescription = dragHandleCd
                                        customActions = buildList {
                                            if (index > 0) {
                                                add(
                                                    CustomAccessibilityAction(moveUpLabel) {
                                                        draftOrder = moveHomeDrawerItem(latestOrder, id, -1)
                                                        true
                                                    }
                                                )
                                            }
                                            if (index < draftOrder.lastIndex) {
                                                add(
                                                    CustomAccessibilityAction(moveDownLabel) {
                                                        draftOrder = moveHomeDrawerItem(latestOrder, id, 1)
                                                        true
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    .focusable(),
                                contentAlignment = Alignment.Center,
                            ) {
                                AppIcon(
                                    imageVector = Icons.Outlined.DragHandle,
                                    contentDescription = null,
                                    tint = if (dragging) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        AppContentColors.secondaryText()
                                    },
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            AppDialogAction(
                enabled = draggedId == null,
                onClick = {
                    onSave(draftOrder, draftHidden)
                    onDismiss()
                },
            ) {
                AppText(stringResource(R.string.w15_save))
            }
        },
        dismissButton = {
            AppDialogAction(onClick = onDismiss) {
                AppText(stringResource(R.string.w15_cancel))
            }
        },
    )
}
