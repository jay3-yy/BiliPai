package com.android.purebilibili.feature.video.ui.components

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.store.player.PlayerBottomControlPlacement
import com.android.purebilibili.core.store.player.PlayerMenuConfiguration
import com.android.purebilibili.core.store.player.PlayerMenuStore
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppLazyColumn
import com.android.purebilibili.core.ui.components.AppSwitch
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.LocalAppGlassMenuSource
import com.android.purebilibili.core.ui.components.LocalAppGlassPanelDismissAction
import kotlinx.coroutines.launch

internal const val PLAYER_MENU_EDITOR_TITLE = "自定义菜单"

internal interface PlayerMenuEntry {
    val id: String
    val title: String
}

internal data class PlayerBottomControlOption(val title: String, val showInMenuByDefault: Boolean)

private const val ONLY_ON_BOTTOM_BAR = "仅底栏"
private const val ONLY_IN_MORE_MENU = "仅「更多」"

private fun bottomControlPlacementLabel(
    placement: PlayerBottomControlPlacement?,
    option: PlayerBottomControlOption,
    hiddenInMore: Boolean,
): String =
    when (placement) {
        PlayerBottomControlPlacement.BOTTOM_BAR -> ONLY_ON_BOTTOM_BAR
        PlayerBottomControlPlacement.MORE_MENU -> ONLY_IN_MORE_MENU
        null -> when {
            !option.showInMenuByDefault -> ONLY_ON_BOTTOM_BAR
            hiddenInMore -> "默认（底栏显示，更多已隐藏）"
            else -> "默认（底栏和更多均显示）"
        }
    }

internal fun <Entry : PlayerMenuEntry> PlayerMenuConfiguration.orderedEntries(
    defaultEntries: List<Entry>,
): List<Entry> {
    val byId = defaultEntries.associateBy { it.id }
    return (order.mapNotNull(byId::get) + defaultEntries).distinct()
}

internal fun <Entry : PlayerMenuEntry> PlayerMenuConfiguration.visibleEntries(
    defaultEntries: List<Entry>,
    available: Set<Entry>,
    overflowEntries: Set<Entry> = emptySet(),
): List<Entry> = orderedEntries(defaultEntries).filter { entry ->
    entry in available && (entry in overflowEntries || when (bottomControlPlacements[entry.id]) {
        PlayerBottomControlPlacement.BOTTOM_BAR -> false
        PlayerBottomControlPlacement.MORE_MENU -> true
        null -> entry.id !in hidden
    })
}

/** 加载态直接使用该菜单的默认配置，不再让 null 被误判为「配置未就绪 / 不可编辑」。 */
@Composable
internal fun rememberPlayerMenuConfiguration(store: PlayerMenuStore): PlayerMenuConfiguration {
    val context = LocalContext.current
    val initialConfiguration = remember(store) {
        PlayerMenuConfiguration(hidden = store.defaultHidden)
    }
    return remember(context, store) { store.configuration(context) }
        .collectAsStateWithLifecycle(initialValue = initialConfiguration).value
}

internal class PlayerMenuEditorExitGuard {
    var dirty by mutableStateOf(false)
    var saving by mutableStateOf(false)
    var pendingExit by mutableStateOf<(() -> Unit)?>(null)
        private set

    fun request(action: () -> Unit) {
        if (allowDismiss(action)) action()
    }

    fun allowDismiss(action: () -> Unit): Boolean {
        if (saving) return false
        if (!dirty) return true
        pendingExit = action
        return false
    }

    fun resolve(discard: Boolean) {
        val action = pendingExit
        pendingExit = null
        if (discard && action != null) {
            dirty = false
            action()
        }
    }
}

@Composable
internal fun <Entry : PlayerMenuEntry> PlayerMenuEditor(
    configuration: PlayerMenuConfiguration,
    defaultEntries: List<Entry>,
    availableEntries: Set<Entry>,
    onBack: () -> Unit,
    onSave: suspend (PlayerMenuConfiguration) -> Unit,
    onSaved: () -> Unit,
    exitGuard: PlayerMenuEditorExitGuard,
    modifier: Modifier = Modifier,
    topShortcutEntries: List<Entry> = emptyList(),
    bottomControlOptions: Map<Entry, PlayerBottomControlOption> = emptyMap(),
    playbackSettingsEntries: Set<Entry> = emptySet(),
    defaultHiddenIds: Set<String> = emptySet(),
) {
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var order by remember { mutableStateOf(configuration.orderedEntries(defaultEntries)) }
    var hidden by remember { mutableStateOf(configuration.hidden) }
    var topShortcut by remember {
        mutableStateOf(topShortcutEntries.firstOrNull { it.id == configuration.topShortcutId })
    }
    var bottomPlacements by remember { mutableStateOf(configuration.bottomControlPlacements) }
    var originalOrder by remember { mutableStateOf(order) }
    var originalHidden by remember { mutableStateOf(hidden) }
    var originalTopShortcut by remember { mutableStateOf(topShortcut) }
    var originalPlacements by remember { mutableStateOf(bottomPlacements) }
    val saving = exitGuard.saving
    var saveFailed by remember { mutableStateOf(false) }
    var draggedEntry by remember { mutableStateOf<Entry?>(null) }
    val dragCenter = remember { mutableFloatStateOf(0f) }
    val canEdit = !saving && draggedEntry == null
    // 偏好是异步读取的：配置真正到达时若用户尚未改动草稿，同步一次，避免用默认值覆盖已保存配置。
    LaunchedEffect(configuration) {
        if (!exitGuard.dirty && !exitGuard.saving) {
            val loadedOrder = configuration.orderedEntries(defaultEntries)
            val loadedShortcut = topShortcutEntries.firstOrNull { it.id == configuration.topShortcutId }
            order = loadedOrder
            hidden = configuration.hidden
            topShortcut = loadedShortcut
            bottomPlacements = configuration.bottomControlPlacements
            originalOrder = loadedOrder
            originalHidden = configuration.hidden
            originalTopShortcut = loadedShortcut
            originalPlacements = configuration.bottomControlPlacements
        }
    }
    SideEffect {
        exitGuard.dirty = order != originalOrder || hidden != originalHidden ||
            topShortcut != originalTopShortcut || bottomPlacements != originalPlacements
    }
    if (exitGuard.pendingExit != null) {
        AppAlertDialog(
            onDismissRequest = { exitGuard.resolve(discard = false) },
            title = { AppText("放弃未保存的修改？") },
            confirmButton = {
                AppTextButton(onClick = { exitGuard.resolve(discard = true) }) { AppText("放弃修改") }
            },
            dismissButton = {
                AppTextButton(onClick = { exitGuard.resolve(discard = false) }) { AppText("继续编辑") }
            },
        )
    }

    fun move(from: Int, to: Int) {
        order = order.toMutableList().apply { add(to, removeAt(from)) }
    }

    Column(modifier) {
        PlayerSettingsRow("返回", onClick = if (canEdit) ({ exitGuard.request(onBack) }) else null)
        AppLazyColumn(
            modifier = Modifier.weight(1f, fill = false),
            state = listState,
            userScrollEnabled = draggedEntry == null,
        ) {
            item {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    AppText(PLAYER_MENU_EDITOR_TITLE)
                    AppText("关闭开关可隐藏条目，长按右侧手柄可排序。修改仅保存在草稿中，点击底部「保存」后生效。")
                    AppText("预览播放设置等被固定位置的条目不适用显示开关，请用上方的位置选项调整。")
                    if (playbackSettingsEntries.isNotEmpty()) {
                        AppText("「${PLAYER_PLAYBACK_SETTINGS_TITLE}」入口随组内第一个可见条目排序。")
                    }
                }
                if (topShortcutEntries.isNotEmpty()) {
                    val noShortcut = "仅在「更多」中显示"
                    PlayerSettingsPopupRow(
                        title = PLAYER_TOP_SHORTCUT_TITLE,
                        current = topShortcut?.title ?: noShortcut,
                        options = listOf(noShortcut) + topShortcutEntries.map { it.title },
                        enabled = canEdit,
                    ) { index ->
                        topShortcut = topShortcutEntries.getOrNull(index - 1)?.also { entry ->
                            hidden = hidden - entry.id
                        }
                    }
                    AppText("顶栏空间不足时，所选操作仍会显示在「更多」中。", Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                }
                if (bottomControlOptions.isNotEmpty()) {
                    AppText("底栏放不下时，画质和倍速会移到「更多」。", Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                }
                bottomControlOptions.forEach { (entry, option) ->
                    val placements = if (option.showInMenuByDefault) {
                        listOf(null, PlayerBottomControlPlacement.BOTTOM_BAR, PlayerBottomControlPlacement.MORE_MENU)
                    } else {
                        listOf(null, PlayerBottomControlPlacement.MORE_MENU)
                    }
                    PlayerSettingsPopupRow(
                        title = option.title,
                        current = bottomControlPlacementLabel(bottomPlacements[entry.id], option, entry.id in hidden),
                        options = placements.map { bottomControlPlacementLabel(it, option, entry.id in hidden) },
                        enabled = canEdit,
                    ) { index ->
                        val placement = placements[index]
                        bottomPlacements = if (placement == null) bottomPlacements - entry.id
                        else bottomPlacements + (entry.id to placement)
                    }
                }
            }
            itemsIndexed(order, key = { _, entry -> entry.id }, contentType = { _, _ -> "player_menu_entry" }) { index, entry ->
                val dragging = draggedEntry == entry
                val title = entry.title
                val placement = bottomPlacements[entry.id]
                    ?: PlayerBottomControlPlacement.BOTTOM_BAR.takeIf { bottomControlOptions[entry]?.showInMenuByDefault == false }
                val placementLabel = when (placement) {
                    PlayerBottomControlPlacement.BOTTOM_BAR -> ONLY_ON_BOTTOM_BAR
                    PlayerBottomControlPlacement.MORE_MENU -> ONLY_IN_MORE_MENU
                    null -> null
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(if (dragging) 1f else 0f)
                        .graphicsLayer {
                            val info = if (draggedEntry == entry) {
                                listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == entry.id }
                            } else null
                            translationY = if (info == null) 0f else dragCenter.floatValue - info.offset - info.size / 2f
                        }
                        .padding(start = 16.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).padding(end = 8.dp, top = 8.dp, bottom = 8.dp)) {
                        AppText(title)
                        if (entry == topShortcut) {
                            AppText(PLAYER_TOP_SHORTCUT_TITLE, color = AppContentColors.secondaryText())
                        }
                        placementLabel?.let { AppText(it, color = AppContentColors.secondaryText()) }
                        if (entry in playbackSettingsEntries) {
                            AppText(PLAYER_PLAYBACK_SETTINGS_TITLE, color = AppContentColors.secondaryText())
                        }
                        if (entry !in availableEntries) {
                            AppText("当前不可用", color = AppContentColors.secondaryText())
                        }
                    }
                    if (placement != null || entry == topShortcut) {
                        // 固定位置的条目永远无法用「显示 / 隐藏」开关改变，
                        // 渲染成永远不可点的开关会让用户误以为开关失灵。
                        AppText(
                            text = if (entry == topShortcut) "置顶操作始终显示" else "由位置选项控制",
                            color = AppContentColors.secondaryText(),
                            modifier = Modifier.padding(end = 8.dp),
                        )
                    } else {
                        AppSwitch(
                            checked = entry.id !in hidden,
                            onCheckedChange = { checked ->
                                hidden = if (checked) hidden - entry.id else hidden + entry.id
                            },
                            enabled = canEdit,
                            modifier = Modifier.semantics { contentDescription = "在更多中显示$title" },
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .semantics {
                                contentDescription = "长按拖动$title"
                                customActions = if (!canEdit) emptyList() else buildList {
                                    if (index > 0) add(CustomAccessibilityAction("上移") { move(index, index - 1); true })
                                    if (index < order.lastIndex) add(CustomAccessibilityAction("下移") { move(index, index + 1); true })
                                }
                            }
                            .focusable(canEdit)
                            .pointerInput(entry, saving) {
                                if (saving) return@pointerInput
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == entry.id }?.let { info ->
                                            draggedEntry = entry
                                            dragCenter.floatValue = info.offset + info.size / 2f
                                        }
                                    },
                                    onDragEnd = { draggedEntry = null },
                                    onDragCancel = { draggedEntry = null },
                                    onDrag = { change, amount ->
                                        if (draggedEntry != entry) return@detectDragGesturesAfterLongPress
                                        change.consume()
                                        val layout = listState.layoutInfo
                                        val top = layout.viewportStartOffset.toFloat()
                                        val bottom = layout.viewportEndOffset.toFloat()
                                        val center = (dragCenter.floatValue + amount.y).coerceIn(top, bottom)
                                        dragCenter.floatValue = center
                                        val from = order.indexOf(entry)
                                        // 编辑说明占用列表的第一个位置。
                                        val source = layout.visibleItemsInfo.firstOrNull { it.index == from + 1 }
                                        val target = layout.visibleItemsInfo.firstOrNull { item ->
                                            if (item.index == 0 || center < item.offset || center >= item.offset + item.size) {
                                                return@firstOrNull false
                                            }
                                            val midpoint = item.offset + item.size / 2f
                                            // 不等高的行交换后，手柄仍可能暂时压在上一行上。
                                            (item.index > from + 1 && amount.y > 0 && center >= midpoint) ||
                                                (item.index < from + 1 && amount.y < 0 && center <= midpoint)
                                        }
                                        if (source?.key == entry.id && target != null) move(from, target.index - 1)
                                        val edge = 48.dp.toPx()
                                        val scroll = when {
                                            amount.y < 0f && center < top + edge -> -12.dp.toPx()
                                            amount.y > 0f && center > bottom - edge -> 12.dp.toPx()
                                            else -> 0f
                                        }
                                        if (scroll != 0f) listState.dispatchRawDelta(scroll)
                                    },
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        AppIcon(Icons.Outlined.DragHandle, null, tint = AppContentColors.secondaryText())
                    }
                }
            }
        }
        if (saveFailed) {
            AppAlertDialog(
                onDismissRequest = { saveFailed = false },
                title = { AppText("保存失败") },
                text = { AppText("菜单配置未能保存，当前草稿仍在。请重试；持续失败时检查应用存储权限。") },
                confirmButton = {
                    AppTextButton(onClick = { saveFailed = false }) { AppText("知道了") }
                },
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            AppTextButton(
                onClick = {
                    order = defaultEntries
                    hidden = defaultHiddenIds
                    topShortcut = null
                    bottomPlacements = emptyMap()
                },
                enabled = canEdit,
            ) { AppText("恢复默认") }
            AppTextButton(
                onClick = {
                    val draft = PlayerMenuConfiguration(
                        order = order.map { it.id },
                        hidden = hidden,
                        topShortcutId = topShortcut?.id,
                        bottomControlPlacements = bottomPlacements,
                    )
                    exitGuard.saving = true
                    saveFailed = false
                    scope.launch {
                        try {
                            onSave(draft)
                            // 保存成功后同步基线，避免玻璃弹层延迟返回时又被判定为「有未保存修改」。
                            originalOrder = order
                            originalHidden = hidden
                            originalTopShortcut = topShortcut
                            originalPlacements = bottomPlacements
                            exitGuard.dirty = false
                            onSaved()
                        } catch (_: Exception) {
                            saveFailed = true
                        } finally {
                            exitGuard.saving = false
                        }
                    }
                },
                enabled = canEdit,
            ) { AppText(if (saving) "保存中…" else "保存") }
        }
    }
}

@Composable
internal fun <Entry : PlayerMenuEntry> PlayerMenuEditorPanel(
    store: PlayerMenuStore,
    configuration: PlayerMenuConfiguration,
    defaultEntries: List<Entry>,
    availableEntries: Set<Entry>,
    onReturnToMenu: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val exitGuard = remember { PlayerMenuEditorExitGuard() }
    // 编辑器居中使用可用窗口宽度，原菜单仍从原按钮展开。
    CompositionLocalProvider(LocalAppGlassMenuSource provides null) {
        PlayerNativeSettingsHost(
            onDismiss = onDismiss,
            allowUserDismiss = { exitGuard.allowDismiss(onDismiss) },
            title = PLAYER_MENU_EDITOR_TITLE,
        ) {
            val dispatchAfterDismiss = LocalAppGlassPanelDismissAction.current
            val returnToMenu = {
                if (dispatchAfterDismiss != null) dispatchAfterDismiss(onReturnToMenu)
                else onReturnToMenu()
            }
            PlayerMenuEditor(
                configuration = configuration,
                defaultEntries = defaultEntries,
                availableEntries = availableEntries,
                onBack = returnToMenu,
                onSave = { store.save(context, it) },
                onSaved = returnToMenu,
                exitGuard = exitGuard,
                defaultHiddenIds = store.defaultHidden,
                modifier = Modifier.fillMaxWidth().then(
                    if (LocalPlayerGlassSettingsSurface.current) Modifier else Modifier.navigationBarsPadding()
                ),
            )
        }
    }
}
