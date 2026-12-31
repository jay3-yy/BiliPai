package com.android.purebilibili.feature.plugin

import com.android.purebilibili.core.plugin.BuiltinPluginIds

import com.android.purebilibili.core.ui.AppContentColors

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.android.purebilibili.core.plugin.BuiltinPlugin
import com.android.purebilibili.core.plugin.feed.FeedConditionalStore
import com.android.purebilibili.core.plugin.feed.FeedReadingStore
import com.android.purebilibili.core.plugin.feed.SavedSubscriptionFeed
import com.android.purebilibili.core.plugin.feed.SubscriptionFeedStore
import com.android.purebilibili.core.plugin.feed.buildSubscriptionOpml
import com.android.purebilibili.core.plugin.feed.resolveOrderedSubscriptionCategories
import com.android.purebilibili.core.plugin.feed.resolveSubscriptionCandidate
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppCheckbox
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppSwitch
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.feature.home.subscription.SubscriptionCategoryInputSection
import com.android.purebilibili.feature.home.subscription.SubscriptionCategoryManagerSheet
import com.android.purebilibili.feature.home.subscription.computeSubscriptionGroupSummaries
import com.android.purebilibili.plugin.sdk.PluginCapability
import com.android.purebilibili.plugin.sdk.PluginCapabilityManifest
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.util.localizedString

class SubscriptionFeedPlugin : BuiltinPlugin {
    override val id: String = BuiltinPluginIds.SUBSCRIPTION_FEED
    override val name: String get() = localizedString(R.string.w15_sub_name, "订阅")
    override val description: String get() = localizedString(R.string.w15_sub_desc, "关注喜欢的网站，在首页集中阅读更新；支持 RSS、Atom 和 OPML 导入。")
    override val version: String = "1.0.0"
    override val author: String = "BiliPai"
    override val capabilityManifest: PluginCapabilityManifest = PluginCapabilityManifest(
        pluginId = BuiltinPluginIds.SUBSCRIPTION_FEED,
        displayName = name,
        version = version,
        apiVersion = 1,
        entryClassName = SubscriptionFeedPlugin::class.java.name,
        capabilities = setOf(
            PluginCapability.FEED_SOURCE,
            PluginCapability.NETWORK,
            PluginCapability.PLUGIN_STORAGE,
        ),
    )

    @Composable
    override fun SettingsContent() {
        SubscriptionFeedSettings(Modifier.fillMaxWidth().padding(horizontal = 16.dp))
    }

    @Composable
    override fun SettingsContent(modifier: Modifier) {
        SubscriptionFeedSettings(modifier)
    }
}

@Composable
private fun SubscriptionFeedSettings(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val revision by SubscriptionFeedStore.revision.collectAsStateWithLifecycle()
    var title by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var addGroup by remember { mutableStateOf("") }
    var importText by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var adding by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    var selecting by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var confirmBatchDelete by remember { mutableStateOf(false) }
    var batchGroupDialogVisible by remember { mutableStateOf(false) }
    var categoryManagerVisible by remember { mutableStateOf(false) }
    var editingFeed by remember { mutableStateOf<SavedSubscriptionFeed?>(null) }
    var feedFilterQuery by remember { mutableStateOf("") }
    var selectedManageGroup by remember { mutableStateOf<String?>(null) }
    var feeds by remember { mutableStateOf<List<SavedSubscriptionFeed>>(emptyList()) }
    var savedCategories by remember { mutableStateOf<List<String>>(emptyList()) }
    val existingCategories = remember(feeds, savedCategories) {
        resolveOrderedSubscriptionCategories(feeds.map { it.group }, savedCategories)
    }
    val groupSummaries = remember(feeds, savedCategories) {
        computeSubscriptionGroupSummaries(feeds, savedCategories)
    }
    val hasNamedGroups = remember(groupSummaries) { groupSummaries.any { it.group.isNotEmpty() } }
    val displayedFeeds = remember(feeds, feedFilterQuery, selectedManageGroup) {
        val q = feedFilterQuery.trim()
        feeds.filter { feed ->
            val matchesGroup = selectedManageGroup == null || feed.group.trim() == selectedManageGroup
            val matchesQuery = q.isEmpty() ||
                feed.title.contains(q, ignoreCase = true) ||
                feed.url.contains(q, ignoreCase = true) ||
                feed.group.contains(q, ignoreCase = true)
            matchesGroup && matchesQuery
        }
    }
    LaunchedEffect(revision) {
        feeds = SubscriptionFeedStore.list(context)
        savedCategories = SubscriptionFeedStore.listCategories(context)
    }
    LaunchedEffect(feeds, groupSummaries) {
        selectedIds = selectedIds.intersect(feeds.map { it.id }.toSet())
        if (feeds.isEmpty()) selecting = false
        val activeGroup = selectedManageGroup
        if (activeGroup != null && groupSummaries.none { it.group == activeGroup }) {
            selectedManageGroup = null
        }
    }
    // 兜底：进入设置页时补全历史遗留的占位标题（上次后台补全未完成的条目）。
    LaunchedEffect(Unit) {
        com.android.purebilibili.core.coroutines.AppScope.ioScope.launch {
            com.android.purebilibili.core.plugin.feed.refreshMissingSubscriptionTitles(context)
        }
    }
    val importLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            importing = true
            try {
                val text = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            decodeSubscriptionFile(input.readBytes())
                        }.orEmpty()
                    }.getOrElse { "" }
                }
                applySubscriptionImport(context, text) { message, _ ->
                    error = message
                }
            } catch (failure: Exception) {
                if (failure is kotlinx.coroutines.CancellationException) throw failure
                error = context.getString(R.string.w15_sub_import_err)
            } finally {
                importing = false
            }
        }
    }
    val exportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/xml"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val opml = buildSubscriptionOpml(SubscriptionFeedStore.listBlocking(context))
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        output.write(opml.toByteArray(Charsets.UTF_8))
                    } ?: error(context.getString(R.string.w15_sub_write_err))
                }
                error = null
            } catch (failure: Exception) {
                if (failure is kotlinx.coroutines.CancellationException) throw failure
                error = context.getString(R.string.w15_sub_export_err)
            }
        }
    }
    Column(
        modifier = modifier.padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AppText(
            text = stringResource(R.string.w15_sub_intro),
            color = AppContentColors.secondaryText(),
            style = MaterialTheme.typography.bodyMedium,
        )
        AppOutlinedTextField(
            value = url,
            onValueChange = { url = it },
            labelText = stringResource(R.string.w15_sub_url_label),
            placeholderText = "https://example.com 或 https://example.com/feed.xml",
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        AppOutlinedTextField(
            value = title,
            onValueChange = { title = it },
            labelText = stringResource(R.string.w15_sub_name_opt_label),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        SubscriptionCategoryInputSection(
            value = addGroup,
            onValueChange = { addGroup = it },
            existingCategories = existingCategories,
            labelText = stringResource(R.string.w8h_sub_group_label),
            placeholderText = stringResource(R.string.w15_sub_group_example),
        )
        AppButton(
            onClick = {
                adding = true
                scope.launch {
                    try {
                        val result = withContext(Dispatchers.IO) {
                            resolveSubscriptionCandidate(url, title).mapCatching { candidate ->
                                SubscriptionFeedStore.add(context, candidate.title, candidate.url, addGroup).getOrThrow()
                                candidate
                            }
                        }
                        result.onSuccess { candidate ->
                            title = ""
                            url = ""
                            addGroup = ""
                            error = if (candidate.discoveredFromPage) {
                                context.getString(R.string.w15_sub_added_discovered_fmt, candidate.title)
                            } else {
                                null
                            }
                        }.onFailure { error = it.message }
                    } catch (failure: Exception) {
                        if (failure is kotlinx.coroutines.CancellationException) throw failure
                        error = context.getString(R.string.w15_sub_add_err)
                    } finally {
                        adding = false
                    }
                }
            },
            enabled = !adding,
            modifier = Modifier.align(Alignment.End),
        ) {
            AppText(stringResource(if (adding) R.string.w15_sub_detecting else R.string.w15_add))
        }
        AppOutlinedTextField(
            value = importText,
            onValueChange = { importText = it },
            labelText = stringResource(R.string.w15_sub_batch_import),
            placeholderText = stringResource(R.string.w15_sub_batch_hint),
            modifier = Modifier.fillMaxWidth(),
            minLines = 4,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        ) {
            AppTextButton(
                onClick = { exportLauncher.launch("bilipai-subscriptions.opml") },
                enabled = feeds.isNotEmpty() && !importing,
            ) {
                AppText(stringResource(R.string.w15_sub_export_opml))
            }
            AppTextButton(
                onClick = { importLauncher.launch(arrayOf("*/*")) },
                enabled = !importing,
            ) {
                AppText(stringResource(R.string.w15_sub_import_file))
            }
            AppButton(
                onClick = {
                    importing = true
                    scope.launch {
                        try {
                            val resolved = withContext(Dispatchers.IO) {
                                resolveImportPayload(importText)
                            }
                            applySubscriptionImport(context, resolved) { message, added ->
                                error = message
                                if (added) {
                                    importText = ""
                                }
                            }
                        } catch (failure: Exception) {
                            if (failure is kotlinx.coroutines.CancellationException) throw failure
                            error = context.getString(R.string.w15_sub_import_file_err)
                        } finally {
                            importing = false
                        }
                    }
                },
                enabled = !importing,
            ) {
                AppText(stringResource(if (importing) R.string.w15_sub_importing else R.string.w15_sub_one_click_import))
            }
        }
        error?.let { AppText(it) }
        if (feeds.isNotEmpty()) {
            if (hasNamedGroups) {
                AppSurface(
                    shape = MaterialTheme.shapes.medium,
                    color = AppSurfaceTokens.surfaceContainerHigh(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            AppText(
                                text = stringResource(R.string.w15_sub_opml_groups),
                                style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (selectedManageGroup != null) {
                                    AppTextButton(onClick = { selectedManageGroup = null }) {
                                        AppText(stringResource(R.string.w15_sub_view_all_groups))
                                    }
                                }
                                AppTextButton(onClick = { categoryManagerVisible = true }) {
                                    AppText(stringResource(R.string.w8h_sub_cat_manage))
                                }
                            }
                        }
                        groupSummaries.forEach { summary ->
                            val isFilteredGroup = selectedManageGroup == summary.group
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.small)
                                    .clickable {
                                        selectedManageGroup = if (isFilteredGroup) null else summary.group
                                    }
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                AppFilterChip(
                                    selected = isFilteredGroup,
                                    onClick = {
                                        selectedManageGroup = if (isFilteredGroup) null else summary.group
                                    },
                                    label = {
                                        AppText(
                                            text = summary.group.ifEmpty { stringResource(R.string.w15_sub_ungrouped) },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                )
                                AppText(
                                    text = stringResource(R.string.w15_sub_enabled_count_fmt, summary.enabledCount, summary.totalCount),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppContentColors.secondaryText(),
                                    modifier = Modifier.weight(1f),
                                )
                                AppSwitch(
                                    checked = summary.allEnabled,
                                    onCheckedChange = { checked ->
                                        scope.launch {
                                            SubscriptionFeedStore.setGroupEnabled(context, summary.group, checked)
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
            if (feeds.size > 4) {
                AppOutlinedTextField(
                    value = feedFilterQuery,
                    onValueChange = { feedFilterQuery = it },
                    labelText = stringResource(R.string.w15_sub_filter_label),
                    placeholderText = stringResource(R.string.w15_sub_filter_hint),
                    singleLine = true,
                    leadingIcon = { AppIcon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = if (feedFilterQuery.isNotEmpty()) {
                        {
                            AppIconButton(onClick = { feedFilterQuery = "" }) {
                                AppIcon(Icons.Outlined.Close, contentDescription = stringResource(R.string.w15_clear_filter))
                            }
                        }
                    } else null,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                AppText(
                    if (selecting) stringResource(R.string.w15_sub_sel_count_fmt, selectedIds.size, feeds.size)
                    else if (feedFilterQuery.isNotBlank() || selectedManageGroup != null) stringResource(R.string.w15_sub_shown_count_fmt, displayedFeeds.size, feeds.size)
                    else stringResource(R.string.w15_sub_added_count_fmt, feeds.size),
                    color = AppContentColors.secondaryText(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (!hasNamedGroups && !selecting) {
                        AppTextButton(onClick = { categoryManagerVisible = true }) {
                            AppText(stringResource(R.string.w8h_sub_cat_manage))
                        }
                    }
                    AppTextButton(onClick = {
                        selecting = !selecting
                        selectedIds = emptySet()
                    }) { AppText(stringResource(if (selecting) R.string.w15_cancel else R.string.w15_batch_manage)) }
                }
            }
            if (selecting) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppTextButton(onClick = {
                        val visibleIds = displayedFeeds.map { it.id }.toSet()
                        selectedIds = if (visibleIds.isNotEmpty() && visibleIds.all { it in selectedIds }) {
                            selectedIds - visibleIds
                        } else {
                            selectedIds + visibleIds
                        }
                    }) {
                        val visibleIds = displayedFeeds.map { it.id }
                        val allVisibleSelected = visibleIds.isNotEmpty() && visibleIds.all { it in selectedIds }
                        AppText(stringResource(if (allVisibleSelected) R.string.w15_deselect_all else R.string.w15_select_all))
                    }
                    AppTextButton(
                        onClick = {
                            val ids = selectedIds.toSet()
                            scope.launch { SubscriptionFeedStore.setEnabledForIds(context, ids, true) }
                        },
                        enabled = selectedIds.isNotEmpty(),
                    ) { AppText(stringResource(R.string.w15_enable)) }
                    AppTextButton(
                        onClick = {
                            val ids = selectedIds.toSet()
                            scope.launch { SubscriptionFeedStore.setEnabledForIds(context, ids, false) }
                        },
                        enabled = selectedIds.isNotEmpty(),
                    ) { AppText(stringResource(R.string.w15_disable)) }
                    AppTextButton(
                        onClick = { batchGroupDialogVisible = true },
                        enabled = selectedIds.isNotEmpty(),
                    ) { AppText(stringResource(R.string.w15_sub_change_group)) }
                    AppButton(
                        onClick = { confirmBatchDelete = true },
                        enabled = selectedIds.isNotEmpty(),
                    ) { AppText(stringResource(R.string.w15_delete_count_fmt, selectedIds.size)) }
                }
            }
        }
        displayedFeeds.forEach { feed ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (selecting) Modifier.toggleable(
                            value = feed.id in selectedIds,
                            role = Role.Checkbox,
                            onValueChange = { checked ->
                                selectedIds = if (checked) selectedIds + feed.id else selectedIds - feed.id
                            },
                        ) else Modifier.clickable { editingFeed = feed }
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (selecting) {
                    AppCheckbox(checked = feed.id in selectedIds, onCheckedChange = null)
                }
                Column(modifier = Modifier.weight(1f)) {
                    AppText(
                        text = feed.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (feed.enabled) {
                            AppContentColors.primaryText()
                        } else {
                            AppContentColors.secondaryText()
                        },
                    )
                    AppText(
                        text = if (feed.group.isBlank()) feed.url else "${feed.group} · ${feed.url}",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = AppContentColors.secondaryText(),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (!selecting) {
                    AppTextButton(
                        onClick = { editingFeed = feed },
                        modifier = Modifier.widthIn(max = 104.dp),
                    ) {
                        AppText(
                            text = if (feed.group.isBlank()) stringResource(R.string.w15_edit) else feed.group,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    AppSwitch(
                        checked = feed.enabled,
                        onCheckedChange = { checked ->
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    SubscriptionFeedStore.setEnabled(context, feed.id, checked)
                                }
                            }
                        },
                    )
                    AppTextButton(onClick = {
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                runCatching { FeedConditionalStore.clear(context, setOf(feed.url)) }
                                runCatching { FeedReadingStore.removeForSources(context, setOf("builtin:${feed.id}")) }
                                SubscriptionFeedStore.remove(context, feed.id)
                            }
                        }
                    }) {
                        AppText(stringResource(R.string.w15_delete))
                    }
                }
            }
        }
    }
    editingFeed?.let { feed ->
        var titleInput by remember(feed.id) { mutableStateOf(feed.title) }
        var urlInput by remember(feed.id) { mutableStateOf(feed.url) }
        var groupInput by remember(feed.id) { mutableStateOf(feed.group) }
        var editError by remember(feed.id) { mutableStateOf<String?>(null) }
        AppAlertDialog(
            onDismissRequest = { editingFeed = null },
            title = { AppText(stringResource(R.string.w15_sub_edit_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppOutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        labelText = stringResource(R.string.w15_name),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    AppOutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        labelText = stringResource(R.string.w15_sub_feed_url),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    SubscriptionCategoryInputSection(
                        value = groupInput,
                        onValueChange = { groupInput = it },
                        existingCategories = existingCategories,
                        labelText = stringResource(R.string.w15_sub_group_hint_label),
                        placeholderText = stringResource(R.string.w15_sub_group_example),
                    )
                    editError?.let { msg ->
                        AppText(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            confirmButton = {
                AppDialogAction(onClick = {
                    val target = feed
                    scope.launch {
                        val result = SubscriptionFeedStore.updateFeed(
                            context = context,
                            id = target.id,
                            title = titleInput,
                            url = urlInput,
                            group = groupInput,
                        )
                        result.onSuccess { updated ->
                            if (updated.url != target.url) {
                                runCatching { FeedConditionalStore.clear(context, setOf(target.url)) }
                            }
                            editingFeed = null
                        }.onFailure { failure ->
                            editError = failure.message ?: context.getString(R.string.w15_save_failed)
                        }
                    }
                }) { AppText(stringResource(R.string.w15_save)) }
            },
            dismissButton = {
                AppDialogAction(onClick = { editingFeed = null }) { AppText(stringResource(R.string.w15_cancel)) }
            },
        )
    }
    if (batchGroupDialogVisible) {
        var batchGroupInput by remember { mutableStateOf("") }
        AppAlertDialog(
            onDismissRequest = { batchGroupDialogVisible = false },
            title = { AppText(stringResource(R.string.w15_sub_batch_group_title)) },
            text = {
                SubscriptionCategoryInputSection(
                    value = batchGroupInput,
                    onValueChange = { batchGroupInput = it },
                    existingCategories = existingCategories,
                    labelText = stringResource(R.string.w15_sub_batch_group_label),
                    placeholderText = stringResource(R.string.w15_sub_group_example),
                )
            },
            confirmButton = {
                AppDialogAction(onClick = {
                    val ids = selectedIds.toSet()
                    val targetGroup = batchGroupInput
                    batchGroupDialogVisible = false
                    scope.launch {
                        SubscriptionFeedStore.setGroupForIds(context, ids, targetGroup)
                    }
                }) { AppText(stringResource(R.string.w15_save)) }
            },
            dismissButton = {
                AppDialogAction(onClick = { batchGroupDialogVisible = false }) { AppText(stringResource(R.string.w15_cancel)) }
            },
        )
    }
    if (categoryManagerVisible) {
        SubscriptionCategoryManagerSheet(
            onDismiss = { categoryManagerVisible = false },
            onCategoryRenamed = { oldName, newName ->
                if (selectedManageGroup == oldName) {
                    selectedManageGroup = newName
                }
            },
            onCategoryDeleted = { deletedName ->
                if (selectedManageGroup == deletedName) {
                    selectedManageGroup = null
                }
            },
        )
    }
    if (confirmBatchDelete) {
        AppAlertDialog(
            onDismissRequest = { confirmBatchDelete = false },
            title = { AppText(stringResource(R.string.w15_sub_del_selected_title)) },
            text = { AppText(stringResource(R.string.w15_sub_del_selected_desc_fmt, selectedIds.size)) },
            confirmButton = {
                AppDialogAction(
                    tone = com.android.purebilibili.core.ui.AppDialogActionTone.DESTRUCTIVE,
                    onClick = {
                    // 固定本次删除目标，避免下面清空选择后协程读取到空集合。
                    val idsToRemove = selectedIds.toSet()
                    val removedUrls = feeds.filter { it.id in idsToRemove }.map { it.url }.toSet()
                    val removedSourceIds = idsToRemove.map { "builtin:$it" }.toSet()
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            runCatching { FeedConditionalStore.clear(context, removedUrls) }
                            runCatching { FeedReadingStore.removeForSources(context, removedSourceIds) }
                            SubscriptionFeedStore.removeAll(context, idsToRemove)
                        }
                    }
                    selectedIds = emptySet()
                    selecting = false
                    confirmBatchDelete = false
                }) { AppText(stringResource(R.string.w15_delete)) }
            },
            dismissButton = {
                AppDialogAction(onClick = { confirmBatchDelete = false }) { AppText(stringResource(R.string.w15_cancel)) }
            },
        )
    }
}

private fun decodeSubscriptionFile(bytes: ByteArray): String {
    if (bytes.size >= 3 &&
        bytes[0] == 0xEF.toByte() &&
        bytes[1] == 0xBB.toByte() &&
        bytes[2] == 0xBF.toByte()
    ) {
        return bytes.copyOfRange(3, bytes.size).toString(Charsets.UTF_8)
    }
    if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
        return bytes.toString(Charsets.UTF_16LE)
    }
    if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
        return bytes.toString(Charsets.UTF_16BE)
    }
    return bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF")
}

private suspend fun resolveImportPayload(raw: String): String {
    val text = raw.trim()
    if (!text.contains('\n') && com.android.purebilibili.core.plugin.feed.isHttpFeedUrl(text)) {
        val body = com.android.purebilibili.core.plugin.feed.fetchFeedXml(text).getOrNull()
        if (body != null && (body.contains("<opml", ignoreCase = true) || body.contains("<outline", ignoreCase = true))) {
            return body
        }
    }
    return text
}

private suspend fun applySubscriptionImport(
    context: android.content.Context,
    text: String,
    onResult: (String?, Boolean) -> Unit,
) {
    val imported = withContext(Dispatchers.IO) {
        com.android.purebilibili.core.plugin.feed.parseSubscriptionImport(text)
    }
    if (imported.isEmpty()) {
        onResult(localizedString(R.string.w15_sub_no_urls_parsed, "没有解析到订阅地址"), false)
        return
    }
    // 导入本身零网络请求：条目即时入库，缺标题的用地址占位，后台再逐个补全。
    val added = withContext(Dispatchers.IO) { SubscriptionFeedStore.addAll(context, imported) }
    if (added == 0) {
        onResult(localizedString(R.string.w15_sub_all_exist_fmt, "这 ${imported.size} 个地址都已经在列表里", imported.size), false)
        return
    }
    val skipped = imported.size - added
    onResult(

        when {
            skipped > 0 -> localizedString(R.string.w15_sub_imported_skip_fmt, "已导入 $added 个订阅，跳过 $skipped 个无效或重复地址；标题将自动补全", added, skipped)
            else -> localizedString(R.string.w15_sub_imported_ok_fmt, "已导入 $added 个订阅；标题将自动补全", added)
        },
        true,
    )
    // 用应用级作用域：离开设置页也继续补全，多次导入由 resolver 内部互斥串行。
    com.android.purebilibili.core.coroutines.AppScope.ioScope.launch {
        com.android.purebilibili.core.plugin.feed.refreshMissingSubscriptionTitles(context)
    }
}
