package com.android.purebilibili.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.home.DynamicSettingsStore
import com.android.purebilibili.feature.dynamic.defaultDynamicTabVisibleIds
import com.android.purebilibili.feature.dynamic.resolveDynamicVisibleTabIdsAfterToggle
import kotlinx.coroutines.launch
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.ui.AppStatusPillBus

@Composable
internal fun HomeFeedSettingsSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val feedSources by remember(context) { SettingsManager.getFeedSources(context) }.collectAsStateWithLifecycle(
        initialValue = remember(context) { SettingsManager.getFeedSourcesSync(context) }
    )
    val incrementalTimelineRefreshEnabled by remember(context) { SettingsManager.getIncrementalTimelineRefresh(context) }
        .collectAsStateWithLifecycle(initialValue = false)
    val dynamicVisibleTabIds by remember(context) { SettingsManager.getDynamicTabVisibleTabs(context) }
        .collectAsStateWithLifecycle(initialValue = defaultDynamicTabVisibleIds)
    val dynamicTabOrder by remember(context) { SettingsManager.getDynamicTabOrder(context) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val dynamicImagePreviewTextVisible by remember(context) { SettingsManager.getDynamicImagePreviewTextVisible(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    val dynamicCommentPreviewVisible by remember(context) { DynamicSettingsStore.observeCommentPreviewVisible(context) }
        .collectAsStateWithLifecycle(initialValue = false)
    val dynamicDetailImageLayout by remember(context) { SettingsManager.getDynamicDetailImageLayout(context) }
        .collectAsStateWithLifecycle(initialValue = remember(context) { SettingsManager.peekDynamicDetailImageLayout(context) })
    val dynamicTopBarCollapseOnScroll by remember(context) {
        SettingsManager.getDynamicTopBarCollapseOnScroll(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    val dynamicFeedLayoutMode by remember(context) {
        SettingsManager.getDynamicFeedLayoutMode(context)
    }.collectAsStateWithLifecycle(initialValue = com.android.purebilibili.core.store.SettingsManager.DynamicFeedLayoutMode.WATERFALL)
    
    FeedApiSection(
        feedSources = feedSources,
        incrementalTimelineRefreshEnabled = incrementalTimelineRefreshEnabled,
        dynamicImagePreviewTextVisible = dynamicImagePreviewTextVisible,
        dynamicCommentPreviewVisible = dynamicCommentPreviewVisible,
        dynamicDetailImageLayout = dynamicDetailImageLayout,
        dynamicTopBarCollapseOnScroll = dynamicTopBarCollapseOnScroll,
        dynamicFeedLayoutMode = dynamicFeedLayoutMode,
        dynamicVisibleTabIds = dynamicVisibleTabIds,
        dynamicTabOrder = dynamicTabOrder,
        onFeedSourcesChange = { sources ->
            scope.launch {
                SettingsManager.setFeedSources(context, sources)
                AppStatusPillBus.showOrToast(
                    context,
                    context.getString(
                        com.android.purebilibili.R.string.settings_feed_api_changed,
                        localizedFeedSourcesSummary(context, sources),
                    ),
                )
            }
        },
        onIncrementalTimelineRefreshChange = { value -> scope.launch { SettingsManager.setIncrementalTimelineRefresh(context, value) } },
        onDynamicImagePreviewTextVisibleChange = { value -> scope.launch { SettingsManager.setDynamicImagePreviewTextVisible(context, value) } },
        onDynamicCommentPreviewVisibleChange = { value -> scope.launch { DynamicSettingsStore.setCommentPreviewVisible(context, value) } },
        onDynamicDetailImageLayoutChange = { value -> scope.launch { SettingsManager.setDynamicDetailImageLayout(context, value) } },
        onDynamicTopBarCollapseOnScrollChange = { value -> scope.launch { SettingsManager.setDynamicTopBarCollapseOnScroll(context, value) } },
        onDynamicFeedLayoutModeChange = { value -> scope.launch { SettingsManager.setDynamicFeedLayoutMode(context, value) } },
        onDynamicTabOrderChange = { value -> scope.launch { SettingsManager.setDynamicTabOrder(context, value) } },
        onDynamicTabVisibilityChange = { tabId ->
            scope.launch { SettingsManager.setDynamicTabVisibleTabs(context, resolveDynamicVisibleTabIdsAfterToggle(dynamicVisibleTabIds, tabId)) }
        },
    )
}

@Composable
internal fun DynamicUpListVisibilityPreference() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val visible by remember(context) { DynamicSettingsStore.observeUpListVisible(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    SettingsItemAnchor("home.dynamic_up_list_visible") {
        com.android.purebilibili.core.ui.components.AppSwitchPreference(
            title = settingItemTitle("home.dynamic_up_list_visible"),
            subtitle = stringResource(R.string.w16b_dyn_up_strip_sub),
            icon = rememberSettingsSemanticIcon(SettingsIconRole.DYNAMIC_UP_LIST),
            checked = visible,
            onCheckedChange = { value -> scope.launch { DynamicSettingsStore.setUpListVisible(context, value) } },
        )
    }
}

@Composable
internal fun DynamicUpListShowSelfPreference() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val visible by remember(context) { DynamicSettingsStore.observeUpListShowSelf(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    SettingsItemAnchor("home.dynamic_up_list_show_self") {
        com.android.purebilibili.core.ui.components.AppSwitchPreference(
            title = settingItemTitle("home.dynamic_up_list_show_self"),
            subtitle = "关闭后动态头像栏不显示本人头像，且不会出现「显示已隐藏」按钮",
            icon = rememberSettingsSemanticIcon(SettingsIconRole.DYNAMIC_UP_LIST_SELF),
            checked = visible,
            onCheckedChange = { value -> scope.launch { DynamicSettingsStore.setUpListShowSelf(context, value) } },
        )
    }
}

@Composable
internal fun LiveTabUnifiedSearchPreference() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val enabled by remember(context) {
        com.android.purebilibili.core.store.home.HomeSettingsStore.observeLiveTabUnifiedSearch(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    SettingsItemAnchor("home.live_tab_unified_search") {
        com.android.purebilibili.core.ui.components.AppSwitchPreference(
            title = "直播区使用统一搜索",
            subtitle = "开启后，在首页直播分页点击顶部搜索栏将进入全站通用搜索，不再限定为只搜直播间与主播",
            icon = rememberSettingsSemanticIcon(SettingsIconRole.KEEP_TOP_SEARCH),
            checked = enabled,
            onCheckedChange = { value ->
                scope.launch {
                    com.android.purebilibili.core.store.home.HomeSettingsStore.setLiveTabUnifiedSearch(context, value)
                }
            },
        )
    }
}

@Composable
internal fun SearchHistoryVisibleLimitPreference() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val limit by remember(context) {
        com.android.purebilibili.core.store.home.HomeSettingsStore.observeSearchHistoryVisibleLimit(context)
    }.collectAsStateWithLifecycle(
        initialValue = com.android.purebilibili.core.store.home.HomeSettingsStore.DEFAULT_SEARCH_HISTORY_VISIBLE_LIMIT,
    )
    var editing by remember { mutableStateOf(false) }
    var inputText by remember(limit) { mutableStateOf(limit.toString()) }

    SettingsItemAnchor("home.search_history_visible_limit") {
        com.android.purebilibili.core.ui.components.AppPreference(
            title = "搜索历史默认展示条数",
            subtitle = "超过该条数后，搜索历史会收进固定高度的可滑动盒子内；设为 0 表示不限制",
            icon = rememberSettingsSemanticIcon(SettingsIconRole.KEEP_TOP_SEARCH),
            value = if (limit == 0) "不限制" else "$limit 条",
            onClick = {
                inputText = limit.toString()
                editing = true
            },
        )
    }

    if (editing) {
        val parsed = inputText.trim().toIntOrNull()
        val valid = parsed != null && parsed >= 0
        com.android.purebilibili.core.ui.AppAlertDialog(
            onDismissRequest = { editing = false },
            title = { com.android.purebilibili.core.ui.components.AppText("搜索历史默认展示条数") },
            text = {
                com.android.purebilibili.core.ui.components.AppTextField(
                    value = inputText,
                    onValueChange = { next ->
                        if (next.length <= 6 && next.all(Char::isDigit)) {
                            inputText = next
                        }
                    },
                    singleLine = true,
                    label = "展示条数（0 为不限制）",
                    isError = inputText.isNotEmpty() && !valid,
                    supportingText = {
                        com.android.purebilibili.core.ui.components.AppText(
                            "默认 0（不限制，全部展开）；填任意正整数（如 20）则超出后在盒子里上下滑动"
                        )
                    },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                    ),
                )
            },
            confirmButton = {
                com.android.purebilibili.core.ui.AppDialogAction(
                    enabled = valid,
                    onClick = {
                        val target = parsed ?: return@AppDialogAction
                        editing = false
                        scope.launch {
                            com.android.purebilibili.core.store.home.HomeSettingsStore
                                .setSearchHistoryVisibleLimit(context, target)
                        }
                    },
                ) {
                    com.android.purebilibili.core.ui.components.AppText(stringResource(R.string.w15_save))
                }
            },
            dismissButton = {
                com.android.purebilibili.core.ui.AppDialogAction(onClick = { editing = false }) {
                    com.android.purebilibili.core.ui.components.AppText(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}

@Composable
internal fun RecommendDedupeMaxImpressionsPreference() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val config by remember(context) {
        com.android.purebilibili.core.store.home.HomeSettingsStore.observeRecommendDedupeConfig(context)
    }.collectAsStateWithLifecycle(
        initialValue = com.android.purebilibili.core.store.home.HomeRecommendDedupeConfig(),
    )
    var editingMaxImpressions by remember { mutableStateOf(false) }
    var maxImpressionsText by remember(config.maxImpressions) { mutableStateOf(config.maxImpressions.toString()) }

    SettingsItemAnchor("home.recommend_dedupe_max_impressions") {
        com.android.purebilibili.core.ui.components.AppPreference(
            title = "首页推荐去重次数上限",
            subtitle = "同视频（按 av/BV 归并）在首页推荐流出现达到此次数后隐藏；设为 0 关闭去重",
            icon = rememberSettingsSemanticIcon(SettingsIconRole.DYNAMIC_RETURN_AUTO_REFRESH),
            value = if (config.maxImpressions == 0) "关闭" else "${config.maxImpressions} 次",
            onClick = {
                maxImpressionsText = config.maxImpressions.toString()
                editingMaxImpressions = true
            },
        )
    }

    if (editingMaxImpressions) {
        val parsed = maxImpressionsText.trim().toIntOrNull()
        val valid = parsed != null && parsed in 0..999
        com.android.purebilibili.core.ui.AppAlertDialog(
            onDismissRequest = { editingMaxImpressions = false },
            title = { com.android.purebilibili.core.ui.components.AppText("首页推荐去重次数上限") },
            text = {
                com.android.purebilibili.core.ui.components.AppTextField(
                    value = maxImpressionsText,
                    onValueChange = { next ->
                        if (next.length <= 3 && next.all(Char::isDigit)) {
                            maxImpressionsText = next
                        }
                    },
                    singleLine = true,
                    label = "最大出现次数（0 为关闭）",
                    isError = maxImpressionsText.isNotEmpty() && !valid,
                    supportingText = {
                        com.android.purebilibili.core.ui.components.AppText(
                            "仅作用于首页推荐流。例如填 5 表示刷到满 5 次后在冷却天数内隐藏；填 1 表示刷到 1 次后即进入冷却"
                        )
                    },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                    ),
                )
            },
            confirmButton = {
                com.android.purebilibili.core.ui.AppDialogAction(
                    enabled = valid,
                    onClick = {
                        val target = parsed ?: return@AppDialogAction
                        editingMaxImpressions = false
                        scope.launch {
                            com.android.purebilibili.core.store.home.HomeSettingsStore
                                .setRecommendDedupeMaxImpressions(context, target)
                        }
                    },
                ) {
                    com.android.purebilibili.core.ui.components.AppText(stringResource(R.string.w15_save))
                }
            },
            dismissButton = {
                com.android.purebilibili.core.ui.AppDialogAction(onClick = { editingMaxImpressions = false }) {
                    com.android.purebilibili.core.ui.components.AppText(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}

@Composable
internal fun RecommendDedupeCooldownDaysPreference() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val config by remember(context) {
        com.android.purebilibili.core.store.home.HomeSettingsStore.observeRecommendDedupeConfig(context)
    }.collectAsStateWithLifecycle(
        initialValue = com.android.purebilibili.core.store.home.HomeRecommendDedupeConfig(),
    )
    val recordedCount by com.android.purebilibili.feature.home.HomeRecommendDedupeStore
        .recordedCountFlow
        .collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(config.cooldownDays) {
        val midKey = com.android.purebilibili.core.store.TokenManager.midCache
            ?.takeIf { it > 0L }?.toString() ?: "guest"
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            com.android.purebilibili.feature.home.HomeRecommendDedupeStore
                .getRecordedCount(context, midKey, config.cooldownDays)
        }
    }
    var editingCooldownDays by remember { mutableStateOf(false) }
    var cooldownDaysText by remember(config.cooldownDays) { mutableStateOf(config.cooldownDays.toString()) }

    SettingsItemAnchor("home.recommend_dedupe_cooldown_days") {
        com.android.purebilibili.core.ui.components.AppPreference(
            title = "推荐去重冷却天数",
            subtitle = "达到次数上限后在此天数内不再推荐，到期自动清零计数（当前已记录 $recordedCount 条，点击可清空）",
            icon = rememberSettingsSemanticIcon(SettingsIconRole.DYNAMIC_RETURN_AUTO_REFRESH),
            value = "${config.cooldownDays} 天",
            onClick = {
                cooldownDaysText = config.cooldownDays.toString()
                editingCooldownDays = true
            },
        )
    }

    if (editingCooldownDays) {
        val parsed = cooldownDaysText.trim().toIntOrNull()
        val valid = parsed != null && parsed in 1..365
        com.android.purebilibili.core.ui.AppAlertDialog(
            onDismissRequest = { editingCooldownDays = false },
            title = { com.android.purebilibili.core.ui.components.AppText("推荐去重冷却天数") },
            text = {
                com.android.purebilibili.core.ui.components.AppTextField(
                    value = cooldownDaysText,
                    onValueChange = { next ->
                        if (next.length <= 3 && next.all(Char::isDigit)) {
                            cooldownDaysText = next
                        }
                    },
                    singleLine = true,
                    label = "冷却天数（1 ~ 365）",
                    isError = cooldownDaysText.isNotEmpty() && !valid,
                    supportingText = {
                        com.android.purebilibili.core.ui.components.AppText(
                            "达到次数上限后在该天数内不再推荐，到期后自动将计数器清零（当前已记录 $recordedCount 条）"
                        )
                    },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                    ),
                )
            },
            confirmButton = {
                com.android.purebilibili.core.ui.AppDialogAction(
                    enabled = valid,
                    onClick = {
                        val target = parsed ?: return@AppDialogAction
                        editingCooldownDays = false
                        scope.launch {
                            com.android.purebilibili.core.store.home.HomeSettingsStore
                                .setRecommendDedupeCooldownDays(context, target)
                        }
                    },
                ) {
                    com.android.purebilibili.core.ui.components.AppText(stringResource(R.string.w15_save))
                }
            },
            dismissButton = {
                androidx.compose.foundation.layout.Row {
                    if (recordedCount > 0) {
                        com.android.purebilibili.core.ui.AppDialogAction(
                            onClick = {
                                com.android.purebilibili.feature.home.HomeRecommendDedupeStore.clearAll(context)
                                com.android.purebilibili.core.ui.AppStatusPillBus.showOrToast(
                                    context,
                                    "已清空推荐去重计数",
                                )
                            },
                        ) {
                            com.android.purebilibili.core.ui.components.AppText("清空记录")
                        }
                    }
                    com.android.purebilibili.core.ui.AppDialogAction(onClick = { editingCooldownDays = false }) {
                        com.android.purebilibili.core.ui.components.AppText(stringResource(R.string.common_cancel))
                    }
                }
            },
        )
    }
}

@Composable
internal fun RecommendDedupeShowCountBadgePreference() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val config by remember(context) {
        com.android.purebilibili.core.store.home.HomeSettingsStore.observeRecommendDedupeConfig(context)
    }.collectAsStateWithLifecycle(
        initialValue = com.android.purebilibili.core.store.home.HomeRecommendDedupeConfig(),
    )
    SettingsItemAnchor("home.recommend_dedupe_show_count_badge") {
        com.android.purebilibili.core.ui.components.AppSwitchPreference(
            title = "显示推荐次数角标",
            subtitle = "在首页推荐视频封面右上角显示小数字标（如 ×3），展示该视频近期被推荐的次数",
            icon = rememberSettingsSemanticIcon(SettingsIconRole.DYNAMIC_UP_UPDATE_RED_DOT),
            checked = config.showCountBadge,
            onCheckedChange = { checked ->
                scope.launch {
                    com.android.purebilibili.core.store.home.HomeSettingsStore
                        .setRecommendDedupeShowCountBadge(context, checked)
                }
            },
        )
    }
}

@Composable
internal fun DynamicUpUpdateRedDotPreference() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val visible by remember(context) { DynamicSettingsStore.observeUpUpdateRedDotVisible(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    SettingsItemAnchor("home.dynamic_up_update_red_dot_visible") {
        com.android.purebilibili.core.ui.components.AppSwitchPreference(
            title = settingItemTitle("home.dynamic_up_update_red_dot_visible"),
            subtitle = stringResource(R.string.feed_dynamic_up_update_red_dot_summary),
            icon = rememberSettingsSemanticIcon(SettingsIconRole.DYNAMIC_UP_UPDATE_RED_DOT),
            checked = visible,
            onCheckedChange = { value -> scope.launch { DynamicSettingsStore.setUpUpdateRedDotVisible(context, value) } },
        )
    }
}

@Composable
internal fun DynamicUpListSortModePreference() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val upListVisible by remember(context) { DynamicSettingsStore.observeUpListVisible(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    val sortMode by remember(context) { DynamicSettingsStore.observeUpListSortMode(context) }
        .collectAsStateWithLifecycle(initialValue = com.android.purebilibili.core.store.home.DynamicUpListSortMode.UPDATES_FIRST)
    SettingsItemAnchor("home.dynamic_up_list_sort_mode") {
        SettingsSingleChoicePreference(
            title = settingItemTitle("home.dynamic_up_list_sort_mode"),
            subtitle = sortMode.summary,
            icon = rememberSettingsSemanticIcon(SettingsIconRole.DYNAMIC_UP_LIST_SORT),
            selectedValue = sortMode.value,
            enabled = upListVisible,
            options = com.android.purebilibili.core.store.home.DynamicUpListSortMode.entries.map {
                com.android.purebilibili.core.ui.components.AppSegmentOption(it.value, it.label)
            },
            onSelectionChange = { value ->
                val mode = com.android.purebilibili.core.store.home.DynamicUpListSortMode.fromValue(value)
                scope.launch { DynamicSettingsStore.setUpListSortMode(context, mode) }
            },
        )
    }
}

@Composable
internal fun DynamicReturnAutoRefreshPreference() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val minutes by remember(context) { DynamicSettingsStore.observeReturnAutoRefreshMinutes(context) }
        .collectAsStateWithLifecycle(initialValue = DynamicSettingsStore.DEFAULT_RETURN_AUTO_REFRESH_MINUTES)
    SettingsItemAnchor("home.dynamic_return_auto_refresh_minutes") {
        SettingsSingleChoicePreference(
            title = settingItemTitle("home.dynamic_return_auto_refresh_minutes"),
            subtitle = "离开动态页超过设定时长且有新动态时，返回动态页自动回顶并刷新；无更新或筛选单个 UP 主时保留浏览位置",
            icon = rememberSettingsSemanticIcon(SettingsIconRole.DYNAMIC_RETURN_AUTO_REFRESH),
            selectedValue = minutes,
            options = DynamicSettingsStore.RETURN_AUTO_REFRESH_MINUTE_OPTIONS.map { option ->
                com.android.purebilibili.core.ui.components.AppSegmentOption(
                    value = option,
                    label = DynamicSettingsStore.formatReturnAutoRefreshMinutesLabel(option),
                )
            },
            onSelectionChange = { selected ->
                scope.launch { DynamicSettingsStore.setReturnAutoRefreshMinutes(context, selected) }
            },
        )
    }
}
