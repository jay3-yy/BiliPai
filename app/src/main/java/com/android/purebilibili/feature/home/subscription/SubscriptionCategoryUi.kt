package com.android.purebilibili.feature.home.subscription

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.itemsIndexed as lazyListItemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.R
import com.android.purebilibili.app.rememberStatusBarLazyListState
import com.android.purebilibili.core.plugin.feed.DeletedSubscriptionCategorySnapshot
import com.android.purebilibili.core.plugin.feed.SavedSubscriptionFeed
import com.android.purebilibili.core.plugin.feed.SubscriptionFeedStore
import com.android.purebilibili.core.plugin.feed.resolveOrderedSubscriptionCategories
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppStatusPillAction
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.components.AppAssistChip
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppCheckbox
import com.android.purebilibili.core.ui.components.AppDropdownMenu
import com.android.purebilibili.core.ui.components.AppDropdownMenuItem
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppGlassMenuAnchor
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppLazyColumn
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.appHorizontalScroll
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * 订阅阅读页的横向分类切换栏：
 * - 单击即切换分类（再次点击已选中的具名/未分类项回到全部）
 * - 每个分类按需显示未读数
 * - 尾部固定「管理分类」入口，避免长按成为唯一路径
 */
@Composable
internal fun SubscriptionCategoryBar(
    items: List<SubscriptionCategoryChipItem>,
    selectedGroup: String?,
    onSelectGroup: (String?) -> Unit,
    onOpenCategoryManager: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .appHorizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { chip ->
                val isSelected = selectedGroup == chip.group
                val baseLabel = when (chip.group) {
                    null -> stringResource(R.string.w8h_sub_cat_all)
                    "" -> stringResource(R.string.w8h_sub_cat_uncategorized)
                    else -> chip.group
                }
                val labelText = if (chip.group != null && chip.unreadCount > 0) {
                    "$baseLabel · ${chip.unreadCount}"
                } else {
                    baseLabel
                }
                AppFilterChip(
                    selected = isSelected,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val next = if (chip.group != null && isSelected) null else chip.group
                        onSelectGroup(next)
                    },
                    leadingIcon = if (isSelected) {
                        {
                            AppIcon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else null,
                    label = {
                        AppText(
                            text = labelText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 148.dp),
                        )
                    },
                )
            }
        }
        AppIconButton(onClick = onOpenCategoryManager) {
            AppIcon(
                imageVector = Icons.Outlined.Tune,
                contentDescription = stringResource(R.string.w8h_sub_cat_manage),
            )
        }
    }
}

/**
 * 可复用的分类输入框 + 已有分类快速选择条。
 * 用于快速添加、插件设置添加/编辑、批量改分类以及卡片长按快速归类。
 */
@Composable
fun SubscriptionCategoryInputSection(
    value: String,
    onValueChange: (String) -> Unit,
    existingCategories: List<String>,
    labelText: String,
    placeholderText: String,
    modifier: Modifier = Modifier,
) {
    val trimmedValue = value.trim()
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AppOutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            labelText = labelText,
            placeholderText = placeholderText,
            singleLine = true,
            trailingIcon = if (value.isNotEmpty()) {
                {
                    AppIconButton(onClick = { onValueChange("") }) {
                        AppIcon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.w8h_sub_cat_clear),
                        )
                    }
                }
            } else null,
            modifier = Modifier.fillMaxWidth(),
        )
        if (existingCategories.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .appHorizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppFilterChip(
                    selected = trimmedValue.isEmpty(),
                    onClick = { onValueChange("") },
                    label = { AppText(stringResource(R.string.w8h_sub_cat_uncategorized)) },
                )
                existingCategories.forEach { category ->
                    AppFilterChip(
                        selected = trimmedValue == category,
                        onClick = { onValueChange(if (trimmedValue == category) "" else category) },
                        label = {
                            AppText(
                                text = category,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 136.dp),
                            )
                        },
                    )
                }
            }
        }
    }
}

/**
 * 分类管理弹窗：支持新建、重命名/合并、上下排序、分配订阅源、按分类批量启停和解散（支持撤销）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionCategoryManagerSheet(
    onDismiss: () -> Unit,
    unreadByGroup: Map<String, Int> = emptyMap(),
    initialCreateOpen: Boolean = false,
    initialAssignCategory: String? = null,
    onCategoryRenamed: (oldName: String, newName: String) -> Unit = { _, _ -> },
    onCategoryDeleted: (deletedName: String) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val revision by SubscriptionFeedStore.revision.collectAsStateWithLifecycle()
    var feeds by remember { mutableStateOf<List<SavedSubscriptionFeed>>(emptyList()) }
    var savedCategories by remember { mutableStateOf<List<String>>(emptyList()) }
    var createDialogVisible by remember { mutableStateOf(initialCreateOpen) }
    var renameTarget by remember { mutableStateOf<String?>(null) }
    var deleteTarget by remember { mutableStateOf<SubscriptionGroupSummary?>(null) }
    var assignTarget by remember { mutableStateOf<String?>(initialAssignCategory) }

    LaunchedEffect(revision) {
        feeds = SubscriptionFeedStore.list(context)
        savedCategories = SubscriptionFeedStore.listCategories(context)
    }

    val summaries = remember(feeds, savedCategories) {
        computeSubscriptionGroupSummaries(feeds, savedCategories)
    }
    val namedSummaries = remember(summaries) { summaries.filter { it.group.isNotEmpty() } }
    val ungroupedSummary = remember(summaries) { summaries.firstOrNull { it.group.isEmpty() } }
    val existingCategoryNames = remember(feeds, savedCategories) {
        resolveOrderedSubscriptionCategories(feeds.map { it.group }, savedCategories)
    }

    AppModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 240.dp, max = 580.dp)
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                AppText(
                    text = stringResource(R.string.w8h_sub_cat_manage),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                AppTextButton(onClick = { createDialogVisible = true }) {
                    AppIcon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    AppText(
                        text = stringResource(R.string.w8h_sub_cat_create),
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }

            if (namedSummaries.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AppText(
                        text = stringResource(R.string.w8h_sub_cat_empty_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppContentColors.secondaryText(),
                    )
                    AppButton(
                        onClick = { createDialogVisible = true },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        AppText(stringResource(R.string.w8h_sub_cat_create_first))
                    }
                }
            } else {
                AppLazyColumn(
                    state = rememberStatusBarLazyListState(overlay = true),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    lazyListItemsIndexed(
                        items = namedSummaries,
                        key = { _, summary -> "category:${summary.group}" },
                    ) { index, summary ->
                        SubscriptionCategoryManagerRow(
                            summary = summary,
                            unreadCount = unreadByGroup[summary.group] ?: 0,
                            canMoveUp = index > 0,
                            canMoveDown = index < namedSummaries.lastIndex,
                            onAssignFeeds = { assignTarget = summary.group },
                            onRename = { renameTarget = summary.group },
                            onMoveUp = {
                                scope.launch {
                                    SubscriptionFeedStore.moveCategory(context, summary.group, -1)
                                }
                            },
                            onMoveDown = {
                                scope.launch {
                                    SubscriptionFeedStore.moveCategory(context, summary.group, 1)
                                }
                            },
                            onToggleEnabled = { enabled ->
                                scope.launch {
                                    SubscriptionFeedStore.setGroupEnabled(context, summary.group, enabled)
                                }
                            },
                            onDelete = { deleteTarget = summary },
                        )
                    }
                    if (ungroupedSummary != null) {
                        item(key = "category_ungrouped_summary") {
                            AppSurface(
                                shape = MaterialTheme.shapes.medium,
                                color = AppSurfaceTokens.surfaceContainerHigh(),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        AppText(
                                            text = stringResource(R.string.w8h_sub_cat_uncategorized),
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium,
                                        )
                                        AppText(
                                            text = stringResource(
                                                R.string.w8h_sub_cat_feed_count_fmt,
                                                ungroupedSummary.totalCount,
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = AppContentColors.secondaryText(),
                                        )
                                    }
                                    AppAssistChip(
                                        onClick = { createDialogVisible = true },
                                        label = { AppText(stringResource(R.string.w8h_sub_cat_organize)) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (createDialogVisible) {
        CreateSubscriptionCategoryDialog(
            feeds = feeds,
            existingCategories = existingCategoryNames,
            onDismiss = { createDialogVisible = false },
            onCreated = { createdName, assignedCount ->
                createDialogVisible = false
                val msg = if (assignedCount > 0) {
                    context.getString(R.string.w8h_sub_cat_created_with_feeds, createdName, assignedCount)
                } else {
                    context.getString(R.string.w8h_sub_cat_created, createdName)
                }
                AppStatusPillBus.showOrToast(context, msg)
            },
        )
    }

    renameTarget?.let { oldName ->
        RenameSubscriptionCategoryDialog(
            oldName = oldName,
            existingCategories = existingCategoryNames,
            onDismiss = { renameTarget = null },
            onConfirmed = { newName ->
                scope.launch {
                    val result = SubscriptionFeedStore.renameCategory(context, oldName, newName)
                    result.onSuccess { info ->
                        renameTarget = null
                        onCategoryRenamed(oldName, info.targetName)
                        val msg = if (info.merged) {
                            context.getString(R.string.w8h_sub_cat_merged_fmt, oldName, info.targetName)
                        } else {
                            context.getString(R.string.w8h_sub_cat_renamed_fmt, info.targetName)
                        }
                        AppStatusPillBus.showOrToast(context, msg)
                    }
                }
            },
        )
    }

    assignTarget?.let { categoryName ->
        AssignCategoryFeedsDialog(
            categoryName = categoryName,
            feeds = feeds,
            onDismiss = { assignTarget = null },
            onSaved = { selectedIds ->
                scope.launch {
                    SubscriptionFeedStore.setCategoryFeeds(context, categoryName, selectedIds)
                    assignTarget = null
                    AppStatusPillBus.showOrToast(
                        context,
                        context.getString(R.string.w8h_sub_cat_assigned_fmt, categoryName, selectedIds.size),
                    )
                }
            },
        )
    }

    deleteTarget?.let { target ->
        AppAlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { AppText(stringResource(R.string.w8h_sub_cat_delete_title, target.group)) },
            text = {
                AppText(
                    if (target.totalCount > 0) {
                        stringResource(R.string.w8h_sub_cat_delete_desc_with_feeds, target.totalCount)
                    } else {
                        stringResource(R.string.w8h_sub_cat_delete_desc_empty)
                    }
                )
            },
            confirmButton = {
                AppDialogAction(onClick = {
                    val targetName = target.group
                    deleteTarget = null
                    scope.launch {
                        val snapshot: DeletedSubscriptionCategorySnapshot =
                            SubscriptionFeedStore.deleteCategory(context, targetName)
                        onCategoryDeleted(targetName)
                        AppStatusPillBus.showOrToast(
                            context = context,
                            message = context.getString(R.string.w8h_sub_cat_deleted_fmt, targetName),
                            action = AppStatusPillAction(context.getString(R.string.w8h_sub_cat_undo)) {
                                scope.launch {
                                    SubscriptionFeedStore.restoreDeletedCategory(context, snapshot)
                                }
                            },
                            replaceKey = "sub_cat_delete_$targetName",
                        )
                    }
                }) {
                    AppText(stringResource(R.string.w8h_sub_cat_delete_confirm))
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { deleteTarget = null }) {
                    AppText(stringResource(R.string.w8h_cancel))
                }
            },
        )
    }
}

@Composable
private fun SubscriptionCategoryManagerRow(
    summary: SubscriptionGroupSummary,
    unreadCount: Int,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onAssignFeeds: () -> Unit,
    onRename: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val subtitleParts = buildList {
        if (summary.totalCount == 0) {
            add(stringResource(R.string.w8h_sub_cat_no_feeds))
        } else {
            add(stringResource(R.string.w8h_sub_cat_feed_count_fmt, summary.totalCount))
            if (summary.enabledCount < summary.totalCount) {
                add(stringResource(R.string.w15_sub_enabled_count_fmt, summary.enabledCount, summary.totalCount))
            }
        }
        if (unreadCount > 0) {
            add(stringResource(R.string.w8h_sub_unread_count, unreadCount))
        }
    }
    AppSurface(
        shape = MaterialTheme.shapes.medium,
        color = AppSurfaceTokens.surfaceContainerHigh(),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onAssignFeeds),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AppIcon(
                imageVector = Icons.Outlined.Folder,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                AppText(
                    text = summary.group,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                AppText(
                    text = subtitleParts.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            AppGlassMenuAnchor(onOpen = { menuExpanded = true }) {
                AppIconButton(onClick = { menuExpanded = true }) {
                    AppIcon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.w8h_sub_cat_row_actions),
                    )
                }
                AppDropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    AppDropdownMenuItem(
                        text = { AppText(stringResource(R.string.w8h_sub_cat_assign_feeds)) },
                        leadingIcon = { AppIcon(Icons.Outlined.Folder, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onAssignFeeds()
                        },
                    )
                    AppDropdownMenuItem(
                        text = { AppText(stringResource(R.string.w8h_sub_cat_rename)) },
                        leadingIcon = { AppIcon(Icons.Outlined.Edit, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onRename()
                        },
                    )
                    if (canMoveUp) {
                        AppDropdownMenuItem(
                            text = { AppText(stringResource(R.string.w8h_sub_cat_move_up)) },
                            leadingIcon = { AppIcon(Icons.Outlined.KeyboardArrowUp, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onMoveUp()
                            },
                        )
                    }
                    if (canMoveDown) {
                        AppDropdownMenuItem(
                            text = { AppText(stringResource(R.string.w8h_sub_cat_move_down)) },
                            leadingIcon = { AppIcon(Icons.Outlined.KeyboardArrowDown, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onMoveDown()
                            },
                        )
                    }
                    if (summary.totalCount > 0) {
                        val nextEnabled = !summary.allEnabled
                        AppDropdownMenuItem(
                            text = {
                                AppText(
                                    stringResource(
                                        if (nextEnabled) R.string.w8h_sub_cat_enable_all else R.string.w8h_sub_cat_disable_all
                                    )
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onToggleEnabled(nextEnabled)
                            },
                        )
                    }
                    AppDropdownMenuItem(
                        text = { AppText(stringResource(R.string.w8h_sub_cat_delete)) },
                        leadingIcon = { AppIcon(Icons.Outlined.Delete, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun CreateSubscriptionCategoryDialog(
    feeds: List<SavedSubscriptionFeed>,
    existingCategories: List<String>,
    onDismiss: () -> Unit,
    onCreated: (name: String, assignedCount: Int) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var nameInput by remember { mutableStateOf("") }
    var selectedFeedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var submitting by remember { mutableStateOf(false) }

    val trimmed = nameInput.trim()
    val duplicate = trimmed.isNotEmpty() && trimmed in existingCategories

    AppAlertDialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        title = { AppText(stringResource(R.string.w8h_sub_cat_create)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AppOutlinedTextField(
                    value = nameInput,
                    onValueChange = {
                        nameInput = it
                        errorMessage = null
                    },
                    labelText = stringResource(R.string.w8h_sub_cat_name_label),
                    placeholderText = stringResource(R.string.w8h_sub_group_placeholder),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (duplicate) {
                    AppText(
                        text = stringResource(R.string.w8h_sub_cat_duplicate_hint, trimmed),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                errorMessage?.let { msg ->
                    AppText(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (feeds.isNotEmpty()) {
                    AppText(
                        text = stringResource(R.string.w8h_sub_cat_pick_feeds_optional, selectedFeedIds.size),
                        style = MaterialTheme.typography.labelMedium,
                        color = AppContentColors.secondaryText(),
                    )
                    AppLazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(
                            count = feeds.size,
                            key = { idx -> feeds[idx].id },
                        ) { idx ->
                            val feed = feeds[idx]
                            val checked = feed.id in selectedFeedIds
                            SubscriptionCategoryFeedCheckRow(
                                feed = feed,
                                checked = checked,
                                currentCategory = null,
                                onToggle = { next ->
                                    selectedFeedIds = if (next) selectedFeedIds + feed.id else selectedFeedIds - feed.id
                                },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            AppDialogAction(
                enabled = !submitting && trimmed.isNotEmpty() && !duplicate,
                onClick = {
                    if (submitting) return@AppDialogAction
                    submitting = true
                    val targetIds = selectedFeedIds.toSet()
                    scope.launch {
                        try {
                            val result = SubscriptionFeedStore.createCategory(context, trimmed, targetIds)
                            result.onSuccess { created ->
                                onCreated(created, targetIds.size)
                            }.onFailure { failure ->
                                errorMessage = failure.message
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } finally {
                            submitting = false
                        }
                    }
                },
            ) {
                AppText(stringResource(R.string.w8h_sub_cat_create_confirm))
            }
        },
        dismissButton = {
            AppDialogAction(onClick = { if (!submitting) onDismiss() }) {
                AppText(stringResource(R.string.w8h_cancel))
            }
        },
    )
}

@Composable
private fun RenameSubscriptionCategoryDialog(
    oldName: String,
    existingCategories: List<String>,
    onDismiss: () -> Unit,
    onConfirmed: (String) -> Unit,
) {
    var nameInput by remember(oldName) { mutableStateOf(oldName) }
    val trimmed = nameInput.trim()
    val willMerge = trimmed.isNotEmpty() && trimmed != oldName && trimmed in existingCategories
    val canSubmit = trimmed.isNotEmpty() && trimmed != oldName

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(stringResource(R.string.w8h_sub_cat_rename)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppOutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    labelText = stringResource(R.string.w8h_sub_cat_name_label),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (willMerge) {
                    AppText(
                        text = stringResource(R.string.w8h_sub_cat_merge_warning, oldName, trimmed),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
        confirmButton = {
            AppDialogAction(
                enabled = canSubmit,
                onClick = { onConfirmed(trimmed) },
            ) {
                AppText(
                    stringResource(
                        if (willMerge) R.string.w8h_sub_cat_merge_confirm else R.string.w15_save
                    )
                )
            }
        },
        dismissButton = {
            AppDialogAction(onClick = onDismiss) {
                AppText(stringResource(R.string.w8h_cancel))
            }
        },
    )
}

@Composable
internal fun AssignCategoryFeedsDialog(
    categoryName: String,
    feeds: List<SavedSubscriptionFeed>,
    onDismiss: () -> Unit,
    onSaved: (Set<String>) -> Unit,
) {
    var selectedIds by remember(categoryName, feeds) {
        mutableStateOf(
            feeds.filter { it.group.trim() == categoryName.trim() }.mapTo(LinkedHashSet()) { it.id }.toSet()
        )
    }
    var filterQuery by remember(categoryName) { mutableStateOf("") }
    val visibleFeeds = remember(feeds, filterQuery) {
        val q = filterQuery.trim()
        if (q.isEmpty()) feeds
        else feeds.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.url.contains(q, ignoreCase = true) ||
                it.group.contains(q, ignoreCase = true)
        }
    }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(stringResource(R.string.w8h_sub_cat_assign_title, categoryName)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (feeds.isEmpty()) {
                    AppText(
                        text = stringResource(R.string.w8h_sub_cat_no_saved_feeds),
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppContentColors.secondaryText(),
                    )
                } else {
                    if (feeds.size > 6) {
                        AppOutlinedTextField(
                            value = filterQuery,
                            onValueChange = { filterQuery = it },
                            labelText = stringResource(R.string.w15_sub_filter_label),
                            singleLine = true,
                            leadingIcon = { AppIcon(Icons.Outlined.Search, contentDescription = null) },
                            trailingIcon = if (filterQuery.isNotEmpty()) {
                                {
                                    AppIconButton(onClick = { filterQuery = "" }) {
                                        AppIcon(Icons.Outlined.Close, contentDescription = stringResource(R.string.w15_clear_filter))
                                    }
                                }
                            } else null,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    AppText(
                        text = stringResource(R.string.w8h_sub_cat_selected_feeds_fmt, selectedIds.size, feeds.size),
                        style = MaterialTheme.typography.labelMedium,
                        color = AppContentColors.secondaryText(),
                    )
                    AppLazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(
                            count = visibleFeeds.size,
                            key = { idx -> visibleFeeds[idx].id },
                        ) { idx ->
                            val feed = visibleFeeds[idx]
                            SubscriptionCategoryFeedCheckRow(
                                feed = feed,
                                checked = feed.id in selectedIds,
                                currentCategory = categoryName,
                                onToggle = { next ->
                                    selectedIds = if (next) selectedIds + feed.id else selectedIds - feed.id
                                },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            AppDialogAction(
                enabled = feeds.isNotEmpty(),
                onClick = { onSaved(selectedIds) },
            ) {
                AppText(stringResource(R.string.w15_save))
            }
        },
        dismissButton = {
            AppDialogAction(onClick = onDismiss) {
                AppText(stringResource(R.string.w8h_cancel))
            }
        },
    )
}

@Composable
private fun SubscriptionCategoryFeedCheckRow(
    feed: SavedSubscriptionFeed,
    checked: Boolean,
    currentCategory: String?,
    onToggle: (Boolean) -> Unit,
) {
    val otherGroup = feed.group.trim().takeIf { it.isNotEmpty() && it != currentCategory?.trim() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .toggleable(
                value = checked,
                role = Role.Checkbox,
                onValueChange = onToggle,
            )
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AppCheckbox(checked = checked, onCheckedChange = null)
        Column(modifier = Modifier.weight(1f)) {
            AppText(
                text = feed.title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (otherGroup != null) {
                AppText(
                    text = stringResource(R.string.w8h_sub_cat_current_group_fmt, otherGroup),
                    style = MaterialTheme.typography.labelSmall,
                    color = AppContentColors.secondaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * 文章卡片长按后的快捷改分类弹窗。
 */
@Composable
internal fun AssignSingleFeedCategoryDialog(
    sourceTitle: String,
    initialGroup: String,
    existingCategories: List<String>,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var groupInput by remember(sourceTitle, initialGroup) { mutableStateOf(initialGroup) }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(stringResource(R.string.w8h_sub_cat_set_source_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppText(
                    text = sourceTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                SubscriptionCategoryInputSection(
                    value = groupInput,
                    onValueChange = { groupInput = it },
                    existingCategories = existingCategories,
                    labelText = stringResource(R.string.w8h_sub_group_label),
                    placeholderText = stringResource(R.string.w8h_sub_group_placeholder),
                )
            }
        },
        confirmButton = {
            AppDialogAction(onClick = { onSave(groupInput.trim()) }) {
                AppText(stringResource(R.string.w15_save))
            }
        },
        dismissButton = {
            AppDialogAction(onClick = onDismiss) {
                AppText(stringResource(R.string.w8h_cancel))
            }
        },
    )
}
