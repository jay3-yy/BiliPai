package com.android.purebilibili.feature.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppDialogActionTone
import com.android.purebilibili.core.ui.AppHapticScene
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppCheckbox
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.rememberAppHapticFeedback

enum class ProfileDashboardModule(val id: String) {
    QUICK_SHORTCUTS("quick_shortcuts"),
    ANNUAL_REPORT("annual_report"),
    PERSONAL_RECAP("personal_recap"),
    FAVORITE_SHORTCUTS("favorite_shortcuts");

    companion object {
        private val byId = entries.associateBy(ProfileDashboardModule::id)
        fun fromId(id: String): ProfileDashboardModule? = byId[id.trim()]
    }
}

enum class ProfileQuickShortcut(val id: String) {
    OFFLINE_CACHE("offline_cache"),
    HISTORY("history"),
    SUBSCRIPTIONS("subscriptions"),
    WATCH_LATER("watch_later");

    companion object {
        private val byId = entries.associateBy(ProfileQuickShortcut::id)
        fun fromId(id: String): ProfileQuickShortcut? = byId[id.trim()]
    }
}

fun ProfileSpaceMainTab.stableId(): String = when (this) {
    ProfileSpaceMainTab.HOME -> "home"
    ProfileSpaceMainTab.DYNAMIC -> "dynamic"
    ProfileSpaceMainTab.CONTRIBUTION -> "contribution"
    ProfileSpaceMainTab.FAVORITE -> "favorite"
    ProfileSpaceMainTab.BANGUMI -> "bangumi"
}

fun profileSpaceMainTabFromId(id: String): ProfileSpaceMainTab? = when (id.trim()) {
    "home" -> ProfileSpaceMainTab.HOME
    "dynamic" -> ProfileSpaceMainTab.DYNAMIC
    "contribution" -> ProfileSpaceMainTab.CONTRIBUTION
    "favorite" -> ProfileSpaceMainTab.FAVORITE
    "bangumi" -> ProfileSpaceMainTab.BANGUMI
    else -> null
}

enum class ProfileHomeModule(val id: String) {
    BANGUMI("bangumi"),
    COIN_VIDEOS("coin_videos"),
    LIKE_VIDEOS("like_videos"),
    CONTRIBUTIONS("contributions"),
    SERVICES("services");

    companion object {
        private val byId = entries.associateBy(ProfileHomeModule::id)
        fun fromId(id: String): ProfileHomeModule? = byId[id.trim()]
    }
}

internal fun ProfileSpaceHomeSection.toProfileHomeModuleOrNull(): ProfileHomeModule? = when (this) {
    ProfileSpaceHomeSection.FAVORITES -> null
    ProfileSpaceHomeSection.BANGUMI -> ProfileHomeModule.BANGUMI
    ProfileSpaceHomeSection.COIN_VIDEOS -> ProfileHomeModule.COIN_VIDEOS
    ProfileSpaceHomeSection.LIKE_VIDEOS -> ProfileHomeModule.LIKE_VIDEOS
    ProfileSpaceHomeSection.CONTRIBUTIONS -> ProfileHomeModule.CONTRIBUTIONS
    ProfileSpaceHomeSection.SERVICES -> ProfileHomeModule.SERVICES
}

internal fun ProfileHomeModule.toProfileSpaceHomeSection(): ProfileSpaceHomeSection = when (this) {
    ProfileHomeModule.BANGUMI -> ProfileSpaceHomeSection.BANGUMI
    ProfileHomeModule.COIN_VIDEOS -> ProfileSpaceHomeSection.COIN_VIDEOS
    ProfileHomeModule.LIKE_VIDEOS -> ProfileSpaceHomeSection.LIKE_VIDEOS
    ProfileHomeModule.CONTRIBUTIONS -> ProfileSpaceHomeSection.CONTRIBUTIONS
    ProfileHomeModule.SERVICES -> ProfileSpaceHomeSection.SERVICES
}

@Immutable
data class ProfileLayoutCustomization(
    val dashboardOrder: List<ProfileDashboardModule> = ProfileDashboardModule.entries,
    val hiddenDashboardModules: Set<ProfileDashboardModule> = emptySet(),
    val quickShortcutOrder: List<ProfileQuickShortcut> = ProfileQuickShortcut.entries,
    val hiddenQuickShortcuts: Set<ProfileQuickShortcut> = emptySet(),
    val tabOrder: List<ProfileSpaceMainTab> = ProfileSpaceMainTab.entries,
    val hiddenTabs: Set<ProfileSpaceMainTab> = emptySet(),
    val homeOrder: List<ProfileHomeModule> = ProfileHomeModule.entries,
    val hiddenHomeModules: Set<ProfileHomeModule> = emptySet(),
) {
    val hiddenCount: Int
        get() = hiddenDashboardModules.size +
            hiddenQuickShortcuts.size +
            hiddenTabs.size +
            hiddenHomeModules.size
}

private fun <T> normalizeModuleOrder(
    raw: String?,
    all: List<T>,
    parse: (String) -> T?,
): List<T> {
    if (raw.isNullOrBlank()) return all
    val valid = raw.split(',').mapNotNull { parse(it.trim()) }.distinct()
    val missing = all.filterNot { it in valid }
    return valid + missing
}

private fun <T> parseHiddenModules(
    raw: String?,
    parse: (String) -> T?,
): Set<T> {
    if (raw.isNullOrBlank()) return emptySet()
    return raw.split(',').mapNotNull { parse(it.trim()) }.toSet()
}

private fun <T> moveModule(order: List<T>, item: T, delta: Int): List<T> {
    val index = order.indexOf(item)
    if (index < 0) return order
    val target = (index + delta).coerceIn(0, order.lastIndex)
    if (target == index) return order
    return order.toMutableList().apply {
        val moved = removeAt(index)
        add(target, moved)
    }
}

private fun <T> moveModuleTo(order: List<T>, fromIndex: Int, toIndex: Int): List<T> {
    if (fromIndex !in order.indices) return order
    val target = toIndex.coerceIn(0, order.lastIndex)
    if (target == fromIndex) return order
    return order.toMutableList().apply {
        val moved = removeAt(fromIndex)
        add(target, moved)
    }
}

fun parseProfileLayoutCustomization(
    dashboardOrderRaw: String?,
    hiddenDashboardRaw: String?,
    homeOrderRaw: String?,
    hiddenHomeRaw: String?,
    quickShortcutOrderRaw: String? = null,
    hiddenQuickShortcutsRaw: String? = null,
    tabOrderRaw: String? = null,
    hiddenTabsRaw: String? = null,
): ProfileLayoutCustomization = ProfileLayoutCustomization(
    dashboardOrder = normalizeModuleOrder(
        dashboardOrderRaw,
        ProfileDashboardModule.entries,
        ProfileDashboardModule::fromId,
    ),
    hiddenDashboardModules = parseHiddenModules(hiddenDashboardRaw, ProfileDashboardModule::fromId),
    quickShortcutOrder = normalizeModuleOrder(
        quickShortcutOrderRaw,
        ProfileQuickShortcut.entries,
        ProfileQuickShortcut::fromId,
    ),
    hiddenQuickShortcuts = parseHiddenModules(hiddenQuickShortcutsRaw, ProfileQuickShortcut::fromId),
    tabOrder = normalizeModuleOrder(
        tabOrderRaw,
        ProfileSpaceMainTab.entries,
        ::profileSpaceMainTabFromId,
    ),
    hiddenTabs = parseHiddenModules(hiddenTabsRaw, ::profileSpaceMainTabFromId),
    homeOrder = normalizeModuleOrder(
        homeOrderRaw,
        ProfileHomeModule.entries,
        ProfileHomeModule::fromId,
    ),
    hiddenHomeModules = parseHiddenModules(hiddenHomeRaw, ProfileHomeModule::fromId),
)

fun serializeProfileDashboardOrder(order: List<ProfileDashboardModule>): String =
    order.distinct().joinToString(",") { it.id }

fun serializeProfileDashboardHidden(hidden: Set<ProfileDashboardModule>): String =
    ProfileDashboardModule.entries.filter { it in hidden }.joinToString(",") { it.id }

fun serializeProfileQuickShortcutOrder(order: List<ProfileQuickShortcut>): String =
    order.distinct().joinToString(",") { it.id }

fun serializeProfileQuickShortcutHidden(hidden: Set<ProfileQuickShortcut>): String =
    ProfileQuickShortcut.entries.filter { it in hidden }.joinToString(",") { it.id }

fun serializeProfileTabOrder(order: List<ProfileSpaceMainTab>): String =
    order.distinct().joinToString(",") { it.stableId() }

fun serializeProfileTabHidden(hidden: Set<ProfileSpaceMainTab>): String =
    ProfileSpaceMainTab.entries.filter { it in hidden }.joinToString(",") { it.stableId() }

fun serializeProfileHomeOrder(order: List<ProfileHomeModule>): String =
    order.distinct().joinToString(",") { it.id }

fun serializeProfileHomeHidden(hidden: Set<ProfileHomeModule>): String =
    ProfileHomeModule.entries.filter { it in hidden }.joinToString(",") { it.id }

fun moveProfileDashboardModule(
    order: List<ProfileDashboardModule>,
    module: ProfileDashboardModule,
    delta: Int,
): List<ProfileDashboardModule> = moveModule(order, module, delta)

fun moveProfileQuickShortcut(
    order: List<ProfileQuickShortcut>,
    shortcut: ProfileQuickShortcut,
    delta: Int,
): List<ProfileQuickShortcut> = moveModule(order, shortcut, delta)

fun moveProfileTab(
    order: List<ProfileSpaceMainTab>,
    tab: ProfileSpaceMainTab,
    delta: Int,
): List<ProfileSpaceMainTab> = moveModule(order, tab, delta)

fun moveProfileHomeModule(
    order: List<ProfileHomeModule>,
    module: ProfileHomeModule,
    delta: Int,
): List<ProfileHomeModule> = moveModule(order, module, delta)

fun moveProfileDashboardModuleTo(
    order: List<ProfileDashboardModule>,
    fromIndex: Int,
    toIndex: Int,
): List<ProfileDashboardModule> = moveModuleTo(order, fromIndex, toIndex)

fun moveProfileQuickShortcutTo(
    order: List<ProfileQuickShortcut>,
    fromIndex: Int,
    toIndex: Int,
): List<ProfileQuickShortcut> = moveModuleTo(order, fromIndex, toIndex)

fun moveProfileTabTo(
    order: List<ProfileSpaceMainTab>,
    fromIndex: Int,
    toIndex: Int,
): List<ProfileSpaceMainTab> = moveModuleTo(order, fromIndex, toIndex)

fun moveProfileHomeModuleTo(
    order: List<ProfileHomeModule>,
    fromIndex: Int,
    toIndex: Int,
): List<ProfileHomeModule> = moveModuleTo(order, fromIndex, toIndex)

fun resolveVisibleProfileQuickShortcuts(
    customization: ProfileLayoutCustomization,
): List<ProfileQuickShortcut> = customization.quickShortcutOrder
    .filterNot { it in customization.hiddenQuickShortcuts }

fun resolveVisibleProfileSpaceTabs(
    customization: ProfileLayoutCustomization,
): List<ProfileSpaceTabItem> = customization.tabOrder
    .filterNot { it in customization.hiddenTabs }
    .map { tab -> ProfileSpaceTabItem(tab = tab, title = tab.title) }

fun applyProfileHomeSectionCustomization(
    available: List<ProfileSpaceHomeSection>,
    customization: ProfileLayoutCustomization,
): List<ProfileSpaceHomeSection> {
    if (available.isEmpty()) return emptyList()
    val availableSet = available.toSet()
    return buildList {
        if (ProfileSpaceHomeSection.FAVORITES in availableSet) {
            add(ProfileSpaceHomeSection.FAVORITES)
        }
        customization.homeOrder.forEach { module ->
            if (module in customization.hiddenHomeModules) return@forEach
            val section = module.toProfileSpaceHomeSection()
            if (section in availableSet) add(section)
        }
    }
}

sealed interface ProfileLongPressTarget {
    data class Dashboard(val module: ProfileDashboardModule) : ProfileLongPressTarget
    data class QuickShortcut(val shortcut: ProfileQuickShortcut) : ProfileLongPressTarget
    data class Home(val module: ProfileHomeModule) : ProfileLongPressTarget
}

@Composable
internal fun ProfileDashboardModule.displayTitle(): String = when (this) {
    ProfileDashboardModule.QUICK_SHORTCUTS -> stringResource(R.string.profile_mod_quick_shortcuts)
    ProfileDashboardModule.ANNUAL_REPORT -> stringResource(R.string.profile_mod_annual_report)
    ProfileDashboardModule.PERSONAL_RECAP -> stringResource(R.string.profile_mod_personal_recap)
    ProfileDashboardModule.FAVORITE_SHORTCUTS -> stringResource(R.string.profile_mod_favorite_shortcuts)
}

@Composable
internal fun ProfileQuickShortcut.displayTitle(): String = when (this) {
    ProfileQuickShortcut.OFFLINE_CACHE -> stringResource(R.string.drawer_offline_cache)
    ProfileQuickShortcut.HISTORY -> stringResource(R.string.bottom_nav_history)
    ProfileQuickShortcut.SUBSCRIPTIONS -> stringResource(R.string.bottom_nav_subscriptions)
    ProfileQuickShortcut.WATCH_LATER -> stringResource(R.string.bottom_nav_watch_later_desc)
}

@Composable
internal fun ProfileHomeModule.displayTitle(): String = when (this) {
    ProfileHomeModule.BANGUMI -> stringResource(R.string.home_category_anime)
    ProfileHomeModule.COIN_VIDEOS -> stringResource(R.string.profile_recent_coined_videos)
    ProfileHomeModule.LIKE_VIDEOS -> stringResource(R.string.profile_recent_liked_videos)
    ProfileHomeModule.CONTRIBUTIONS -> stringResource(R.string.profile_contribution_preview)
    ProfileHomeModule.SERVICES -> stringResource(R.string.profile_my_services)
}

@Composable
internal fun ProfileModuleQuickActionDialog(
    target: ProfileLongPressTarget,
    onHide: () -> Unit,
    onOpenCustomize: () -> Unit,
    onDismiss: () -> Unit,
) {
    val moduleTitle = when (target) {
        is ProfileLongPressTarget.Dashboard -> target.module.displayTitle()
        is ProfileLongPressTarget.QuickShortcut -> target.shortcut.displayTitle()
        is ProfileLongPressTarget.Home -> target.module.displayTitle()
    }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(moduleTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppText(
                    text = stringResource(R.string.profile_layout_hide_confirm_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(AppShapes.container(ContainerLevel.Card))
                        .clickable {
                            onDismiss()
                            onOpenCustomize()
                        }
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppText(
                        text = stringResource(R.string.profile_layout_customize_title),
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppContentColors.primaryText(),
                    )
                }
            }
        },
        confirmButton = {
            AppDialogAction(
                tone = AppDialogActionTone.DESTRUCTIVE,
                onClick = {
                    onHide()
                    onDismiss()
                }
            ) {
                AppText(
                    text = stringResource(R.string.profile_layout_hide_module),
                )
            }
        },
        dismissButton = {
            AppDialogAction(onClick = onDismiss) {
                AppText(stringResource(R.string.common_cancel))
            }
        },
    )
}

@Composable
internal fun ProfileLayoutCustomizeDialog(
    current: ProfileLayoutCustomization,
    onSave: (ProfileLayoutCustomization) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember(current) { mutableStateOf(current) }
    val listState = rememberLazyListState()
    var draggedKey by remember(current) { mutableStateOf<String?>(null) }
    val dragCenter = remember { mutableFloatStateOf(0f) }
    val latestDraft by rememberUpdatedState(draft)
    val dragStartHaptic = rememberAppHapticFeedback(AppHapticScene.LONG_PRESS)
    val reorderHaptic = rememberAppHapticFeedback(AppHapticScene.ADJUSTMENT)
    val itemShape = AppShapes.container(ContainerLevel.Card)
    val dragHandleCd = stringResource(R.string.reorder_drag_handle_cd)
    val moveUpLabel = stringResource(R.string.common_move_up)
    val moveDownLabel = stringResource(R.string.common_move_down)

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(stringResource(R.string.profile_layout_customize_title)) },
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
                        text = stringResource(R.string.profile_layout_customize_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                        modifier = Modifier.weight(1f),
                    )
                    com.android.purebilibili.core.ui.components.AppTextButton(
                        enabled = draggedKey == null,
                        onClick = {
                            draggedKey = null
                            draft = ProfileLayoutCustomization()
                        },
                    ) {
                        AppText(stringResource(R.string.drawer_reorder_reset))
                    }
                }
                LazyColumn(
                    state = listState,
                    userScrollEnabled = draggedKey == null,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp),
                ) {
                    item(key = "header_dashboard") {
                        AppText(
                            text = stringResource(R.string.profile_layout_group_dashboard),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = AppContentColors.secondaryText(),
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    itemsIndexed(
                        items = draft.dashboardOrder,
                        key = { _, module -> "dashboard:${module.id}" },
                    ) { index, module ->
                        val itemKey = "dashboard:${module.id}"
                        val visible = module !in draft.hiddenDashboardModules
                        val dashboardStart = 1
                        val dashboardEnd = draft.dashboardOrder.size
                        ProfileModuleOrderRow(
                            itemKey = itemKey,
                            title = module.displayTitle(),
                            visible = visible,
                            indexInGroup = index,
                            groupSize = draft.dashboardOrder.size,
                            groupStartLazyIndex = dashboardStart,
                            groupEndLazyIndex = dashboardEnd,
                            listState = listState,
                            draggedKey = draggedKey,
                            dragCenter = dragCenter,
                            itemShape = itemShape,
                            dragHandleCd = dragHandleCd,
                            moveUpLabel = moveUpLabel,
                            moveDownLabel = moveDownLabel,
                            onDragStart = {
                                draggedKey = itemKey
                                dragStartHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            onDragEnd = { draggedKey = null },
                            onDragCancel = { draggedKey = null },
                            onReorderHaptic = {
                                reorderHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            },
                            onToggle = {
                                draft = latestDraft.copy(
                                    hiddenDashboardModules = if (module !in latestDraft.hiddenDashboardModules) {
                                        latestDraft.hiddenDashboardModules + module
                                    } else {
                                        latestDraft.hiddenDashboardModules - module
                                    }
                                )
                            },
                            onMoveTo = { from, to ->
                                draft = latestDraft.copy(
                                    dashboardOrder = moveProfileDashboardModuleTo(latestDraft.dashboardOrder, from, to)
                                )
                            },
                            onMoveDelta = { delta ->
                                draft = latestDraft.copy(
                                    dashboardOrder = moveProfileDashboardModule(latestDraft.dashboardOrder, module, delta)
                                )
                            },
                        )
                    }

                    item(key = "header_quick_shortcuts") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            HorizontalDivider(
                                color = AppSurfaceTokens.divider().copy(alpha = 0.4f),
                                modifier = Modifier.padding(top = 4.dp),
                            )
                            AppText(
                                text = stringResource(R.string.profile_layout_group_quick_shortcuts),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = AppContentColors.secondaryText(),
                            )
                        }
                    }
                    itemsIndexed(
                        items = draft.quickShortcutOrder,
                        key = { _, shortcut -> "shortcut:${shortcut.id}" },
                    ) { index, shortcut ->
                        val itemKey = "shortcut:${shortcut.id}"
                        val visible = shortcut !in draft.hiddenQuickShortcuts
                        val shortcutStart = 2 + draft.dashboardOrder.size
                        val shortcutEnd = 1 + draft.dashboardOrder.size + draft.quickShortcutOrder.size
                        ProfileModuleOrderRow(
                            itemKey = itemKey,
                            title = shortcut.displayTitle(),
                            visible = visible,
                            indexInGroup = index,
                            groupSize = draft.quickShortcutOrder.size,
                            groupStartLazyIndex = shortcutStart,
                            groupEndLazyIndex = shortcutEnd,
                            listState = listState,
                            draggedKey = draggedKey,
                            dragCenter = dragCenter,
                            itemShape = itemShape,
                            dragHandleCd = dragHandleCd,
                            moveUpLabel = moveUpLabel,
                            moveDownLabel = moveDownLabel,
                            onDragStart = {
                                draggedKey = itemKey
                                dragStartHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            onDragEnd = { draggedKey = null },
                            onDragCancel = { draggedKey = null },
                            onReorderHaptic = {
                                reorderHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            },
                            onToggle = {
                                draft = latestDraft.copy(
                                    hiddenQuickShortcuts = if (shortcut !in latestDraft.hiddenQuickShortcuts) {
                                        latestDraft.hiddenQuickShortcuts + shortcut
                                    } else {
                                        latestDraft.hiddenQuickShortcuts - shortcut
                                    }
                                )
                            },
                            onMoveTo = { from, to ->
                                draft = latestDraft.copy(
                                    quickShortcutOrder = moveProfileQuickShortcutTo(latestDraft.quickShortcutOrder, from, to)
                                )
                            },
                            onMoveDelta = { delta ->
                                draft = latestDraft.copy(
                                    quickShortcutOrder = moveProfileQuickShortcut(latestDraft.quickShortcutOrder, shortcut, delta)
                                )
                            },
                        )
                    }

                    item(key = "header_tabs") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            HorizontalDivider(
                                color = AppSurfaceTokens.divider().copy(alpha = 0.4f),
                                modifier = Modifier.padding(top = 4.dp),
                            )
                            AppText(
                                text = stringResource(R.string.profile_layout_group_tabs),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = AppContentColors.secondaryText(),
                            )
                        }
                    }
                    itemsIndexed(
                        items = draft.tabOrder,
                        key = { _, tab -> "tab:${tab.stableId()}" },
                    ) { index, tab ->
                        val itemKey = "tab:${tab.stableId()}"
                        val visible = tab !in draft.hiddenTabs
                        val tabStart = 3 + draft.dashboardOrder.size + draft.quickShortcutOrder.size
                        val tabEnd = 2 + draft.dashboardOrder.size + draft.quickShortcutOrder.size + draft.tabOrder.size
                        ProfileModuleOrderRow(
                            itemKey = itemKey,
                            title = stringResource(tab.titleRes),
                            visible = visible,
                            indexInGroup = index,
                            groupSize = draft.tabOrder.size,
                            groupStartLazyIndex = tabStart,
                            groupEndLazyIndex = tabEnd,
                            listState = listState,
                            draggedKey = draggedKey,
                            dragCenter = dragCenter,
                            itemShape = itemShape,
                            dragHandleCd = dragHandleCd,
                            moveUpLabel = moveUpLabel,
                            moveDownLabel = moveDownLabel,
                            onDragStart = {
                                draggedKey = itemKey
                                dragStartHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            onDragEnd = { draggedKey = null },
                            onDragCancel = { draggedKey = null },
                            onReorderHaptic = {
                                reorderHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            },
                            onToggle = {
                                draft = latestDraft.copy(
                                    hiddenTabs = if (tab !in latestDraft.hiddenTabs) {
                                        latestDraft.hiddenTabs + tab
                                    } else {
                                        latestDraft.hiddenTabs - tab
                                    }
                                )
                            },
                            onMoveTo = { from, to ->
                                draft = latestDraft.copy(
                                    tabOrder = moveProfileTabTo(latestDraft.tabOrder, from, to)
                                )
                            },
                            onMoveDelta = { delta ->
                                draft = latestDraft.copy(
                                    tabOrder = moveProfileTab(latestDraft.tabOrder, tab, delta)
                                )
                            },
                        )
                    }

                    item(key = "header_home") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            HorizontalDivider(
                                color = AppSurfaceTokens.divider().copy(alpha = 0.4f),
                                modifier = Modifier.padding(top = 4.dp),
                            )
                            AppText(
                                text = stringResource(R.string.profile_layout_group_home),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = AppContentColors.secondaryText(),
                            )
                        }
                    }
                    itemsIndexed(
                        items = draft.homeOrder,
                        key = { _, module -> "home:${module.id}" },
                    ) { index, module ->
                        val itemKey = "home:${module.id}"
                        val visible = module !in draft.hiddenHomeModules
                        val homeStart = 4 + draft.dashboardOrder.size + draft.quickShortcutOrder.size + draft.tabOrder.size
                        val homeEnd = 3 + draft.dashboardOrder.size + draft.quickShortcutOrder.size + draft.tabOrder.size + draft.homeOrder.size
                        ProfileModuleOrderRow(
                            itemKey = itemKey,
                            title = module.displayTitle(),
                            visible = visible,
                            indexInGroup = index,
                            groupSize = draft.homeOrder.size,
                            groupStartLazyIndex = homeStart,
                            groupEndLazyIndex = homeEnd,
                            listState = listState,
                            draggedKey = draggedKey,
                            dragCenter = dragCenter,
                            itemShape = itemShape,
                            dragHandleCd = dragHandleCd,
                            moveUpLabel = moveUpLabel,
                            moveDownLabel = moveDownLabel,
                            onDragStart = {
                                draggedKey = itemKey
                                dragStartHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            onDragEnd = { draggedKey = null },
                            onDragCancel = { draggedKey = null },
                            onReorderHaptic = {
                                reorderHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            },
                            onToggle = {
                                draft = latestDraft.copy(
                                    hiddenHomeModules = if (module !in latestDraft.hiddenHomeModules) {
                                        latestDraft.hiddenHomeModules + module
                                    } else {
                                        latestDraft.hiddenHomeModules - module
                                    }
                                )
                            },
                            onMoveTo = { from, to ->
                                draft = latestDraft.copy(
                                    homeOrder = moveProfileHomeModuleTo(latestDraft.homeOrder, from, to)
                                )
                            },
                            onMoveDelta = { delta ->
                                draft = latestDraft.copy(
                                    homeOrder = moveProfileHomeModule(latestDraft.homeOrder, module, delta)
                                )
                            },
                        )
                    }
                }
            }
        },
        confirmButton = {
            AppDialogAction(
                enabled = draggedKey == null,
                onClick = {
                    onSave(draft)
                    onDismiss()
                },
            ) {
                AppText(stringResource(R.string.w15_save))
            }
        },
        dismissButton = {
            AppDialogAction(onClick = onDismiss) {
                AppText(stringResource(R.string.common_cancel))
            }
        },
    )
}

@Composable
private fun ProfileModuleOrderRow(
    itemKey: String,
    title: String,
    visible: Boolean,
    indexInGroup: Int,
    groupSize: Int,
    groupStartLazyIndex: Int,
    groupEndLazyIndex: Int,
    listState: LazyListState,
    draggedKey: String?,
    dragCenter: MutableFloatState,
    itemShape: Shape,
    dragHandleCd: String,
    moveUpLabel: String,
    moveDownLabel: String,
    onDragStart: () -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onReorderHaptic: () -> Unit,
    onToggle: () -> Unit,
    onMoveTo: (fromIndex: Int, toIndex: Int) -> Unit,
    onMoveDelta: (delta: Int) -> Unit,
) {
    val dragging = draggedKey == itemKey
    val latestIndexInGroup by rememberUpdatedState(indexInGroup)
    val latestGroupStart by rememberUpdatedState(groupStartLazyIndex)
    val latestGroupEnd by rememberUpdatedState(groupEndLazyIndex)
    val latestDraggedKey by rememberUpdatedState(draggedKey)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val latestOnDragCancel by rememberUpdatedState(onDragCancel)
    val latestOnReorderHaptic by rememberUpdatedState(onReorderHaptic)
    val latestOnMoveTo by rememberUpdatedState(onMoveTo)
    val latestOnMoveDelta by rememberUpdatedState(onMoveDelta)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(if (dragging) 1f else 0f)
            .graphicsLayer {
                val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == itemKey }
                translationY = if (dragging && info != null) {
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
            .pointerInput(itemKey) {
                detectDragGesturesAfterLongPress(
                    onDragStart = {
                        listState.layoutInfo.visibleItemsInfo
                            .firstOrNull { it.key == itemKey }
                            ?.let { info ->
                                dragCenter.floatValue = info.offset + info.size / 2f
                                latestOnDragStart()
                            }
                    },
                    onDragEnd = {
                        if (latestDraggedKey == itemKey) {
                            latestOnReorderHaptic()
                        }
                        latestOnDragEnd()
                    },
                    onDragCancel = { latestOnDragCancel() },
                    onDrag = { change, amount ->
                        if (latestDraggedKey != itemKey) return@detectDragGesturesAfterLongPress
                        change.consume()
                        val layout = listState.layoutInfo
                        val top = layout.viewportStartOffset.toFloat()
                        val bottom = layout.viewportEndOffset.toFloat()
                        val groupStart = latestGroupStart
                        val groupEnd = latestGroupEnd
                        val firstVisible = layout.visibleItemsInfo.firstOrNull { it.index == groupStart }
                        val lastVisible = layout.visibleItemsInfo.firstOrNull { it.index == groupEnd }
                        val minCenter = firstVisible?.let { (it.offset + it.size / 2f).coerceAtLeast(top) } ?: top
                        val maxCenter = lastVisible?.let { (it.offset + it.size / 2f).coerceAtMost(bottom) } ?: bottom
                        val center = (dragCenter.floatValue + amount.y).coerceIn(
                            minCenter.coerceAtMost(maxCenter),
                            maxCenter,
                        )
                        dragCenter.floatValue = center
                        val from = latestIndexInGroup
                        val source = layout.visibleItemsInfo.firstOrNull { it.key == itemKey }
                        val expectedSourceIndex = groupStart + from
                        if (from >= 0 && source != null && source.index == expectedSourceIndex) {
                            val target = layout.visibleItemsInfo.firstOrNull { item ->
                                if (item.index !in groupStart..groupEnd ||
                                    item.key == itemKey ||
                                    center < item.offset ||
                                    center >= item.offset + item.size
                                ) {
                                    return@firstOrNull false
                                }
                                val midpoint = item.offset + item.size / 2f
                                (item.index > source.index && amount.y > 0f && center >= midpoint) ||
                                    (item.index < source.index && amount.y < 0f && center <= midpoint)
                            }
                            if (target != null) {
                                latestOnMoveTo(from, target.index - groupStart)
                                latestOnReorderHaptic()
                            }
                        }
                        val edge = 48.dp.toPx()
                        val scroll = when {
                            firstVisible == null && amount.y < 0f && center < top + edge -> -12.dp.toPx()
                            lastVisible == null && amount.y > 0f && center > bottom - edge -> 12.dp.toPx()
                            else -> 0f
                        }
                        if (scroll != 0f) listState.dispatchRawDelta(scroll)
                    },
                )
            }
            .toggleable(
                value = visible,
                enabled = draggedKey == null,
                role = Role.Checkbox,
                onValueChange = { onToggle() },
            )
            .padding(start = 6.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppCheckbox(
            checked = visible,
            onCheckedChange = null,
        )
        Spacer(modifier = Modifier.width(4.dp))
        AppText(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = if (visible) AppContentColors.primaryText() else AppContentColors.secondaryText(),
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .size(48.dp)
                .semantics {
                    contentDescription = dragHandleCd
                    customActions = buildList {
                        if (indexInGroup > 0) {
                            add(
                                CustomAccessibilityAction(moveUpLabel) {
                                    latestOnMoveDelta(-1)
                                    true
                                }
                            )
                        }
                        if (indexInGroup < groupSize - 1) {
                            add(
                                CustomAccessibilityAction(moveDownLabel) {
                                    latestOnMoveDelta(1)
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
