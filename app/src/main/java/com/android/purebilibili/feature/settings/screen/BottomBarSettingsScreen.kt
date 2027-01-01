// 文件路径: feature/settings/BottomBarSettingsScreen.kt
package com.android.purebilibili.feature.settings

import com.android.purebilibili.app.StatusBarScrollableContent

import com.android.purebilibili.core.store.navigation.NavigationSettingsStore
import com.android.purebilibili.core.store.navigation.PhoneDockPlacement
import com.android.purebilibili.core.store.navigation.SidebarPlacement

import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppHorizontalDivider

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress // [New]
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import androidx.compose.ui.input.pointer.pointerInput // [New]
import androidx.compose.ui.zIndex // [New]
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloatAsState // [New]
import androidx.compose.animation.core.snap // [New]
import androidx.compose.animation.core.spring // [New]
import androidx.compose.ui.platform.LocalDensity // [New]
import androidx.compose.ui.geometry.Offset // [New]
import androidx.compose.ui.input.pointer.PointerInputChange // [New]
import com.android.purebilibili.core.util.rememberHapticFeedback // [New]
import com.android.purebilibili.core.util.HapticType // [New]
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.store.HomeHeaderCollapseMode
import com.android.purebilibili.core.store.HomeTopLayoutOrder
import com.android.purebilibili.core.store.HomeTopRightAction
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.HomeTopTabSettings
import com.android.purebilibili.feature.home.resolveHomeTopTabLimit
import com.android.purebilibili.data.model.response.SearchType
import com.android.purebilibili.feature.search.defaultSearchFilterTabOrder
import com.android.purebilibili.feature.search.resolveSearchFilterTabs
import com.android.purebilibili.core.theme.LocalSettingsLiquidGlassEnabled
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.AppSemanticIconFamily
import com.android.purebilibili.core.ui.rememberAppSemanticVisualPolicy
import com.android.purebilibili.core.ui.adaptive.resolveDeviceUiProfile
import com.android.purebilibili.core.ui.adaptive.resolveEffectiveMotionTier
import com.android.purebilibili.feature.settings.ui.SettingsPageScaffold
import com.android.purebilibili.feature.settings.ui.settingsScrollContentPadding
import com.android.purebilibili.core.util.LocalWindowSizeClass
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import com.android.purebilibili.core.util.resolveWindowWidthSizeClass
import com.android.purebilibili.core.util.resolveDockPlacementForLayout
import kotlinx.coroutines.launch
import com.android.purebilibili.core.ui.components.*
import com.android.purebilibili.core.ui.animation.EntranceGroup
import com.android.purebilibili.core.ui.animation.entrance
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.purebilibili.core.ui.AppDialogAction

/**
 *  底栏项目配置
 */
data class BottomBarTabConfig(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val isDefault: Boolean = true  // 是否为默认项（默认项不可删除）
)

data class TopTabConfig(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val fixedVisible: Boolean = false
)

@Composable
internal fun resolveBottomBarTabIcon(
    id: String,
    iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL,
): ImageVector = resolveSettingsNavigationPreviewIcon(
    tabId = id,
    iconFamily = iconFamily,
    selected = false,
    bottomBar = true,
)

@Composable
internal fun resolveTopTabIcon(
    id: String,
    iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL,
): ImageVector = resolveSettingsNavigationPreviewIcon(id, iconFamily, selected = false)

/**
 * 所有可用的底栏项目
 */
@Composable
internal fun resolveAllBottomBarTabs(
    iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL,
): List<BottomBarTabConfig> = listOf(
    BottomBarTabConfig("HOME", stringResource(R.string.bottom_nav_home), resolveBottomBarTabIcon("HOME", iconFamily), isDefault = true),
    BottomBarTabConfig("DYNAMIC", stringResource(R.string.bottom_nav_dynamic), resolveBottomBarTabIcon("DYNAMIC", iconFamily), isDefault = true),
    BottomBarTabConfig("STORY", stringResource(R.string.bottom_nav_story), resolveBottomBarTabIcon("STORY", iconFamily), isDefault = false),
    BottomBarTabConfig("HISTORY", stringResource(R.string.bottom_nav_history), resolveBottomBarTabIcon("HISTORY", iconFamily), isDefault = true),
    BottomBarTabConfig("LISTEN_VIDEO", stringResource(R.string.bottom_nav_listen_video), resolveBottomBarTabIcon("LISTEN_VIDEO", iconFamily), isDefault = true),
    BottomBarTabConfig("PROFILE", stringResource(R.string.bottom_nav_profile), resolveBottomBarTabIcon("PROFILE", iconFamily), isDefault = true),
    BottomBarTabConfig("FAVORITE", stringResource(R.string.bottom_nav_favorite), resolveBottomBarTabIcon("FAVORITE", iconFamily), isDefault = false),
    BottomBarTabConfig("FAVORITE_SUBSCRIBED", stringResource(R.string.bottom_nav_favorite_subscribed), resolveBottomBarTabIcon("FAVORITE_SUBSCRIBED", iconFamily), isDefault = false),
    BottomBarTabConfig("SUBSCRIPTIONS", stringResource(R.string.bottom_nav_subscriptions), resolveBottomBarTabIcon("SUBSCRIPTIONS", iconFamily), isDefault = false),
    BottomBarTabConfig("LIVE", stringResource(R.string.bottom_nav_live), resolveBottomBarTabIcon("LIVE", iconFamily), isDefault = false),
    BottomBarTabConfig("WATCHLATER", stringResource(R.string.bottom_nav_watch_later), resolveBottomBarTabIcon("WATCHLATER", iconFamily), isDefault = false),
    BottomBarTabConfig("SETTINGS", stringResource(R.string.bottom_nav_settings), resolveBottomBarTabIcon("SETTINGS", iconFamily), isDefault = false),
    BottomBarTabConfig("PLUGINS", stringResource(R.string.plugins_center_title), resolveBottomBarTabIcon("PLUGINS", iconFamily), isDefault = false)
)

private val defaultTopTabIds = listOf("RECOMMEND", "FOLLOW", "POPULAR", "LIVE", "GAME")

@Composable
internal fun resolveAllTopTabs(
    iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL,
): List<TopTabConfig> = listOf(
    TopTabConfig("RECOMMEND", stringResource(R.string.home_category_recommend), resolveTopTabIcon("RECOMMEND", iconFamily)),
    TopTabConfig("FOLLOW", stringResource(R.string.home_category_follow), resolveTopTabIcon("FOLLOW", iconFamily)),
    TopTabConfig("POPULAR", stringResource(R.string.home_category_popular), resolveTopTabIcon("POPULAR", iconFamily)),
    TopTabConfig("LIVE", stringResource(R.string.home_category_live), resolveTopTabIcon("LIVE", iconFamily)),
    TopTabConfig("ANIME", stringResource(R.string.home_category_anime), resolveTopTabIcon("ANIME", iconFamily)),
    TopTabConfig("GAME", stringResource(R.string.home_category_game), resolveTopTabIcon("GAME", iconFamily)),
    TopTabConfig("PARTITION", stringResource(R.string.home_category_partition), resolveTopTabIcon("PARTITION", iconFamily)),
    TopTabConfig("KNOWLEDGE", stringResource(R.string.home_category_knowledge), resolveTopTabIcon("KNOWLEDGE", iconFamily)),
    TopTabConfig("TECH", stringResource(R.string.home_category_tech), resolveTopTabIcon("TECH", iconFamily)),
    TopTabConfig("SUBSCRIPTIONS", stringResource(R.string.home_category_subscriptions), resolveTopTabIcon("SUBSCRIPTIONS", iconFamily))
)

/**
 *  导航设置页面
 * 支持底栏、顶部标签和平板侧边栏配置
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BottomBarSettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel(),
) {
    val androidLiquidGlassEnabled = rememberSettingsHomeConfiguration().bottomDockGlassEnabled
    val navigation = rememberDetailNavigation(SettingsSearchTarget.BOTTOM_BAR, onBack, navigationDetails)
    val screenTitle = stringResource(navigation.page?.title ?: R.string.bottom_bar_management_title)
    val backLabel = stringResource(R.string.common_back)
    val bottomContentPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    SettingsPageScaffold(
        title = screenTitle,
        onBack = navigation.back,
        backContentDescription = backLabel,
        bottomContentPadding = bottomContentPadding,
        scrollHost = SettingsPageScrollHost.External,
    ) {
        CompositionLocalProvider(LocalSettingsLiquidGlassEnabled provides androidLiquidGlassEnabled) {
            BottomBarSettingsContent(navigation = navigation, viewModel = viewModel)
        }
    }
}

@Composable
private fun BottomBarSettingsContent(
    navigation: DetailNavigation,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = viewModel(),
) {
    val context = LocalContext.current
    val iconFamily = rememberAppSemanticVisualPolicy().effectiveIconFamily
    val windowSizeClass = LocalWindowSizeClass.current
    val adaptiveInfo = LocalAppWindowAdaptiveInfo.current
    val displayContext = adaptiveInfo.displayContext
    val isMiuix = LocalAppUiStyle.current == AppUiStyle.MIUIX
    val standaloneHorizontalPadding = if (isMiuix) 16.dp else 0.dp
    val bottomInset = maxOf(
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
        com.android.purebilibili.core.ui.LocalBottomBarContentPadding.current,
    )
    val scope = rememberCoroutineScope()
    val videoCompanionEnabled by remember(context) {
        SettingsManager.getVideoCompanionEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    val listState = navigation.list
    val page = navigation.page
    StatusBarScrollableContent(listState)
    SettingsSectionFocusEffect(
        listState = listState,
        target = SettingsSearchTarget.BOTTOM_BAR,
        sectionKeys = page?.keys ?: listOf("navigation_intro", "navigation_links", "navigation_hint"),
        legacyKeys = bottomBarLegacyKeys,
    )
    val homeConfiguration = rememberSettingsHomeConfiguration()
    val navigationConfiguration = rememberSettingsNavigationConfiguration()
    // 与首页 MiuixBottomBar 保持一致：Miuix 主题下底栏预览与项目列表统一使用 Miuix 官方图标。
    val bottomBarIconFamily = if (isMiuix) AppSemanticIconFamily.MIUIX else iconFamily
    val allBottomBarTabs = resolveAllBottomBarTabs(bottomBarIconFamily)
    val allTopTabs = resolveAllTopTabs(iconFamily)


    // 读取当前配置
    val order = navigationConfiguration.bottomBarOrder
    val visibleTabs = navigationConfiguration.bottomBarVisibleTabs
    val topTabSettings by remember(context) { SettingsManager.getHomeTopTabSettings(context) }
        .collectAsStateWithLifecycle(initialValue = HomeTopTabSettings())
    val topTabLimit = resolveHomeTopTabLimit(
        widthClass = resolveWindowWidthSizeClass(displayContext.currentWindowWidthDp.dp),
        availableTabCount = allTopTabs.size,
    )
    val searchFilterTabOrder by remember(context) { SettingsManager.getSearchFilterTabOrder(context) }
        .collectAsStateWithLifecycle(initialValue = defaultSearchFilterTabOrder.map { it.value })
    val hideTopTabs = homeConfiguration.hideTopTabs
    val topTabLabelMode = homeConfiguration.topTabLabelMode
    val bottomBarLabelMode = homeConfiguration.bottomBarLabelMode
    val homeTopLayoutOrder = homeConfiguration.homeTopLayoutOrder
    val homeHeaderCollapseMode = com.android.purebilibili.feature.home.policy.resolveHomeRecommendationHeaderCollapseMode(
        homeConfiguration.homeHeaderCollapseMode
    )

    val homeTopRightAction = homeConfiguration.homeTopRightAction
    val isBottomBarFloating = homeConfiguration.isBottomBarFloating
    val navigationIconCrossScaleEnabled = homeConfiguration.navigationIconCrossScaleEnabled
    val bottomBarSearchEnabled = homeConfiguration.isBottomBarSearchEnabled
    val bottomBarSearchPanelEnabled by remember(context) {
        SettingsManager.getBottomBarSearchPanelEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    val bottomBarSearchInsideDock = homeConfiguration.bottomBarSearchInsideDock
    val keepHomeTopSearch = homeConfiguration.keepHomeTopSearchWithBottomSearch
    val bottomBarScrollCompactEnabled = homeConfiguration.bottomBarScrollCompactEnabled
    val linkedDockMergeOnScrollEnabled = homeConfiguration.linkedDockMergeOnScrollEnabled
    val listScopedSearchEnabled = homeConfiguration.listScopedSearchEnabled
    val isLargeScreenCapable = windowSizeClass.isTabletDevice ||
        displayContext.isKnownFoldableDevice
    val isVerticalDock = resolveDockPlacementForLayout(
        windowSizeClass = windowSizeClass,
        foldPosture = adaptiveInfo.posture,
        requestedPlacement = navigationConfiguration.phoneDockPlacement,
    ) != PhoneDockPlacement.Horizontal
    val tabletUseSidebar = navigationConfiguration.tabletUseSidebar
    val sidebarAccountSwitcherEnabled = navigationConfiguration.sidebarAccountSwitcherEnabled

    // 未编辑时接收首次加载；开始编辑后不让旧保存回传重置草稿。
    val storedTopTabOrder = (topTabSettings.orderIds + allTopTabs.map { it.id })
        .distinct()
        .filter { id -> allTopTabs.any { it.id == id } }
    // 窄窗口只限制新启用的数量，已经启用的宽屏标签仍保留在配置里。
    val storedTopTabVisible = storedTopTabOrder.filter { it in topTabSettings.visibleIds }.toSet()
    var localOrder by rememberSettingsEditState(order)
    var localVisibleTabs by rememberSettingsEditState(visibleTabs)
    var localTopTabOrder by rememberSettingsEditState(storedTopTabOrder)
    var localTopTabVisible by rememberSettingsEditState(storedTopTabVisible)
    var localSearchFilterTabOrder by rememberSettingsEditState(resolveSearchFilterTabs(searchFilterTabOrder))

    // [新增] 监听顺序变化并保存
    fun onOrderChanged(fromIndex: Int, toIndex: Int) {
        val currentVisibleTabsList = localOrder.filter { it in localVisibleTabs }
        if (fromIndex in currentVisibleTabsList.indices && toIndex in currentVisibleTabsList.indices) {
            val fromId = currentVisibleTabsList[fromIndex]
            val toId = currentVisibleTabsList[toIndex]

            val globalFrom = localOrder.indexOf(fromId)
            val globalTo = localOrder.indexOf(toId)

            if (globalFrom != -1 && globalTo != -1) {
                // 交换位置
                val newOrder = localOrder.toMutableList()
                val item = newOrder.removeAt(globalFrom)
                newOrder.add(globalTo, item)
                localOrder = newOrder
            }
        }
    }

    val itemLabels = navigationConfiguration.bottomBarItemLabels

    val visibilityMode = navigationConfiguration.savedBottomBarVisibilityMode

    // 保存配置
    fun saveConfig() {
        viewModel.saveBottomBarConfiguration(localOrder, localVisibleTabs)
    }

    fun saveTopTabConfig() {
        viewModel.saveTopTabConfiguration(localTopTabOrder, localTopTabVisible)
    }

    fun moveTopTab(tabId: String, direction: Int) {
        val visibleOrder = localTopTabOrder.filter { it in localTopTabVisible }
        val from = visibleOrder.indexOf(tabId)
        if (from < 0) return
        val to = (from + direction).coerceIn(0, visibleOrder.lastIndex)
        if (to == from) return

        val toId = visibleOrder[to]
        val globalFrom = localTopTabOrder.indexOf(tabId)
        val globalTo = localTopTabOrder.indexOf(toId)
        if (globalFrom < 0 || globalTo < 0) return

        val mutable = localTopTabOrder.toMutableList()
        val item = mutable.removeAt(globalFrom)
        mutable.add(globalTo, item)
        localTopTabOrder = mutable
        saveTopTabConfig()
    }

    fun saveSearchFilterTabOrder() {
        viewModel.saveSearchTabOrder(localSearchFilterTabOrder.map { it.value })
    }

    fun moveSearchFilterTab(type: SearchType, direction: Int) {
        val from = localSearchFilterTabOrder.indexOf(type)
        if (from < 0) return
        val to = (from + direction).coerceIn(0, localSearchFilterTabOrder.lastIndex)
        if (to == from) return

        val mutable = localSearchFilterTabOrder.toMutableList()
        val item = mutable.removeAt(from)
        mutable.add(to, item)
        localSearchFilterTabOrder = mutable
        saveSearchFilterTabOrder()
    }

    EntranceGroup {
    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize(),
        contentPadding = settingsScrollContentPadding(
            extraHorizontal = if (isMiuix) 0.dp else 16.dp,
            extraVertical = 16.dp,
            extraBottom = bottomInset,
        ),
    ) {
            if (page == null) {
                // 说明文字
                item(key = "navigation_intro") {
                    Box(modifier = Modifier.entrance().padding(horizontal = standaloneHorizontalPadding)) {
                        AppText(
                            text = stringResource(R.string.bottom_bar_settings_intro),
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText()
                        )
                    }
                }

                item(key = "navigation_links", contentType = "settings_links") {
                    SettingsDetailLinks(navigation.links, navigation.open)
                }
                // 重置按钮
                item(key = "navigation_hint") {
                    Box(
                        modifier = Modifier.entrance()
                            .padding(horizontal = standaloneHorizontalPadding),
                    ) {
                        Column {
                            Spacer(modifier = Modifier.height(16.dp))
                            AppOutlinedButton(
                                onClick = {
                                    localOrder = listOf("HOME", "DYNAMIC", "HISTORY", "LISTEN_VIDEO", "PROFILE")
                                    localVisibleTabs = setOf("HOME", "DYNAMIC", "HISTORY", "LISTEN_VIDEO", "PROFILE")
                                    localTopTabOrder = defaultTopTabIds
                                    localTopTabVisible = defaultTopTabIds.toSet()
                                    localSearchFilterTabOrder = defaultSearchFilterTabOrder
                                    saveConfig()
                                    saveTopTabConfig()
                                    saveSearchFilterTabOrder()
                                    scope.launch {
                                        // 重置为设备类型默认：平板开侧栏，手机开底栏
                                        SettingsManager.setTabletUseSidebar(context, isLargeScreenCapable)
                                        SettingsManager.clearBottomBarItemLabels(context)
                                        NavigationSettingsStore.setStartupBottomTabId(context, "")
                                        NavigationSettingsStore.setPhoneDockPlacement(context, PhoneDockPlacement.Horizontal)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = AppContentColors.accent()
                                )
                            ) {
                                AppIcon(rememberSettingsVector(R.drawable.ph_arrows_clockwise_24, R.drawable.ms_refresh_24), contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                AppText(stringResource(R.string.nav_reset_to_default))
                            }
                        }
                    }
                }
            }
            if (page == SettingsDetail.Dock) {
                // 底部导航
                item(key = "navigation_display_title") {
                    Box(modifier = Modifier.entrance()) {
                        AppPreferenceSectionTitle(stringResource(R.string.nav_section_bottom))
                    }
                }

                item(key = "navigation_display") {
                    Box(modifier = Modifier.entrance()) {
                        AppPreferenceGroup {
                            SettingsItemAnchor("navigation.visibility_mode") {
                                SettingsItemAnchor("navigation.bottom_bar_scroll_compact_enabled") {
                                    SettingsItemAnchor("navigation.linked_dock_merge_on_scroll_enabled") {
                                        val currentScrollDisplayMode = resolveBottomBarScrollDisplayMode(
                                            visibilityMode = visibilityMode,
                                            scrollCompactEnabled = bottomBarScrollCompactEnabled,
                                            linkedDockMergeEnabled = linkedDockMergeOnScrollEnabled,
                                        )
                                        val scrollDisplayOptions = remember {
                                            BottomBarScrollDisplayMode.entries.map { mode ->
                                                AppSegmentOption(mode, mode.label, description = mode.description)
                                            }
                                        }
                                        SettingsSingleChoicePreference(
                                            icon = rememberSettingsVector(R.drawable.ph_eye_24, R.drawable.ms_visibility_24),
                                            iconTint = AppContentColors.secondaryText(),
                                            title = settingItemTitle("navigation.visibility_mode"),
                                            subtitle = currentScrollDisplayMode.description,
                                            options = scrollDisplayOptions,
                                            selectedValue = currentScrollDisplayMode,
                                            onSelectionChange = { mode ->
                                                scope.launch {
                                                    applyBottomBarScrollDisplayMode(context, mode)
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                            AppPreferenceDivider()
                            SettingsSingleChoicePreference(
                                icon = rememberSettingsVector(R.drawable.ph_tag_simple_24, R.drawable.ms_label_24),
                                iconTint = AppContentColors.secondaryText(),
                                title = stringResource(R.string.nav_label_style_title),
                                options = listOf(
                                    AppSegmentOption(0, stringResource(R.string.nav_label_icon_and_text)),
                                    AppSegmentOption(1, stringResource(R.string.nav_label_icon_only)),
                                    AppSegmentOption(2, stringResource(R.string.nav_label_text_only)),
                                ),
                                selectedValue = bottomBarLabelMode,
                                optionLeading = { value -> SettingsOptionPreviewThumb(SettingsOptionPreview.Labels(value)) },
                                onSelectionChange = { mode ->
                                    scope.launch { SettingsManager.setBottomBarLabelMode(context, mode) }
                                },
                            )
                        }
                    }
                }
                // 当前底栏预览
                item(key = "navigation_current_title") {
                    Box(modifier = Modifier.entrance()) {
                        AppPreferenceSectionTitle(stringResource(R.string.nav_section_current_bottom_bar))
                    }
                }

                item(key = "navigation_current") {
                    Box(modifier = Modifier.entrance().padding(horizontal = standaloneHorizontalPadding)) {
                        BottomBarPreview(
                            tabs = localOrder.filter { it in localVisibleTabs }
                                .mapNotNull { id -> allBottomBarTabs.find { it.id == id } }
                                .map { tab -> tab.copy(label = itemLabels[tab.id] ?: tab.label) },
                            labelMode = bottomBarLabelMode,
                            searchEnabled = bottomBarSearchEnabled,
                            searchInsideDock = bottomBarSearchInsideDock,
                            onMove = { from, to -> onOrderChanged(from, to) },
                            onDragEnd = { saveConfig() }
                        )
                    }
                }

                // 可用项目列表
                item(key = "navigation_available_title") {
                    Box(modifier = Modifier.entrance()) {
                        AppPreferenceSectionTitle(stringResource(R.string.nav_section_available_items))
                    }
                }

                item(key = "navigation_available") {
                    Box(modifier = Modifier.entrance()) {
                        AppPreferenceGroup {
                            allBottomBarTabs.forEachIndexed { index, tab ->
                                if (index > 0) {
                                    AppHorizontalDivider(modifier = Modifier.padding(start = 56.dp))
                                }
                                BottomBarTabItem(
                                    tab = tab,
                                    customLabel = itemLabels[tab.id].orEmpty(),
                                    isVisible = tab.id in localVisibleTabs,
                                    canToggle = if (tab.id in localVisibleTabs) {
                                        // 已显示的项目：至少保留 2 个可见
                                        localVisibleTabs.size > 2
                                    } else {
                                        // 未显示的项目：最多显示 5 个
                                        localVisibleTabs.size < 5
                                    },
                                    onToggle = { visible ->
                                        localVisibleTabs = if (visible) {
                                            localVisibleTabs + tab.id
                                        } else {
                                            localVisibleTabs - tab.id
                                        }
                                        // 如果是新增项目，加到顺序末尾
                                        if (visible && tab.id !in localOrder) {
                                            localOrder = localOrder + tab.id
                                        }
                                        if (!visible && navigationConfiguration.startupBottomTabId == tab.id) {
                                            scope.launch { NavigationSettingsStore.setStartupBottomTabId(context, "") }
                                        }
                                        saveConfig()
                                    },
                                    onLabelChange = { label ->
                                        scope.launch {
                                            SettingsManager.setBottomBarItemLabel(context, tab.id, label)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                // 顺序调整说明
                item(key = "navigation_restore") {
                    Box(
                        modifier = Modifier.entrance()
                            .padding(horizontal = standaloneHorizontalPadding),
                    ) {
                        Column {
                            Spacer(modifier = Modifier.height(8.dp))
                            AppText(
                                text = stringResource(R.string.nav_drag_reorder_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText()
                            )
                        }
                    }
                }
            }
            if (page == SettingsDetail.Behavior) {
                item(key = "navigation_behavior_title") {
                    Box(modifier = Modifier.entrance()) {
                        AppPreferenceSectionTitle(stringResource(R.string.nav_section_behavior))
                    }
                }
                item(key = "navigation_behavior") {
                    Box(modifier = Modifier.entrance()) {
                        AppPreferenceGroup {
                            SettingsItemAnchor("navigation.phone_dock_placement") {
                                SettingsSingleChoicePreference(
                                    icon = rememberSettingsSemanticIcon(SettingsIconRole.NAVIGATION_DOCK_PLACEMENT),
                                    title = settingItemTitle("navigation.phone_dock_placement", context),
                                    subtitle = stringResource(R.string.navigation_dock_placement_summary),
                                    options = remember {
                                        PhoneDockPlacement.entries.map { AppSegmentOption(it, it.label) }
                                    },
                                    selectedValue = navigationConfiguration.phoneDockPlacement,
                                    onSelectionChange = { placement ->
                                        scope.launch { NavigationSettingsStore.setPhoneDockPlacement(context, placement) }
                                    },
                                    iconTint = AppContentColors.secondaryText(),
                                )
                            }
                            AppPreferenceDivider()
                            run {
                                val visibleStartupIds = navigationConfiguration.orderedVisibleTabIds
                                val startupOptions = buildList {
                                    add(AppSegmentOption("", stringResource(R.string.nav_startup_tab_follow_first)))
                                    visibleStartupIds.forEach { tabId ->
                                        val tab = allBottomBarTabs.firstOrNull { it.id == tabId }
                                        if (tab != null) {
                                            val label = itemLabels[tabId]?.takeIf { it.isNotBlank() } ?: tab.label
                                            add(AppSegmentOption(tabId, label))
                                        }
                                    }
                                }
                                val selectedStartupId = navigationConfiguration.startupBottomTabId
                                    .takeIf { id -> id.isNotBlank() && startupOptions.any { it.value == id } }
                                    .orEmpty()
                                SettingsItemAnchor("navigation.startup_bottom_tab_id") {
                                    SettingsSingleChoicePreference(
                                        icon = rememberSettingsSemanticIcon(SettingsIconRole.HOME_FEED),
                                        title = stringResource(R.string.nav_startup_tab_title),
                                        subtitle = stringResource(R.string.nav_startup_tab_summary),
                                        options = startupOptions,
                                        selectedValue = selectedStartupId,
                                        onSelectionChange = { tabId ->
                                            scope.launch { NavigationSettingsStore.setStartupBottomTabId(context, tabId) }
                                        },
                                        iconTint = AppContentColors.secondaryText(),
                                    )
                                }
                            }
                            AppPreferenceDivider()
                            SettingsItemAnchor("navigation.is_bottom_bar_floating") {
                                val uiSkinState = com.android.purebilibili.core.plugin.skin.LocalUiSkinState.current
                                val skinRestrictions = remember(uiSkinState) {
                                    com.android.purebilibili.core.plugin.skin.resolveUiSkinSettingRestrictions(uiSkinState)
                                }
                                val lockedBySkin = skinRestrictions.restrictBottomBarFloating
                                AppSwitchPreference(
                                    icon = rememberSettingsSemanticIcon(SettingsIconRole.FLOATING_BOTTOM_BAR),
                                    title = settingItemTitle("navigation.is_bottom_bar_floating"),
                                    subtitle = when {
                                        lockedBySkin -> "已由皮肤「${skinRestrictions.activeSkinName.orEmpty()}」接管为贴底底栏，停用皮肤后自动恢复"
                                        isVerticalDock -> stringResource(R.string.nav_floating_bar_vertical_summary)
                                        else -> stringResource(R.string.nav_floating_bar_horizontal_summary)
                                    },
                                    checked = if (lockedBySkin) false else (isBottomBarFloating || isVerticalDock),
                                    enabled = !isVerticalDock && !lockedBySkin,
                                    onCheckedChange = { enabled ->
                                        scope.launch { SettingsManager.setBottomBarFloating(context, enabled) }
                                    },
                                    iconTint = AppContentColors.secondaryText(),
                                )
                            }
                            AppPreferenceDivider()
                            SettingsItemAnchor("navigation.navigation_icon_cross_scale_enabled") {
                                AppSwitchPreference(
                                    icon = rememberSettingsSemanticIcon(SettingsIconRole.NAV_ICON_CROSS_SCALE),
                                    title = settingItemTitle("navigation.navigation_icon_cross_scale_enabled"),
                                    subtitle = stringResource(R.string.nav_icon_cross_scale_summary),
                                    checked = navigationIconCrossScaleEnabled,
                                    onCheckedChange = { enabled ->
                                        scope.launch {
                                            SettingsManager.setNavigationIconCrossScaleEnabled(context, enabled)
                                        }
                                    },
                                    iconTint = AppContentColors.secondaryText(),
                                )
                            }
                            AppPreferenceDivider()
                            SettingsItemAnchor("navigation.bottom_bar_search_enabled") {
                                AppSwitchPreference(
                                    icon = rememberSettingsSemanticIcon(SettingsIconRole.BOTTOM_BAR_SEARCH),
                                    title = settingItemTitle("navigation.bottom_bar_search_enabled"),
                                    subtitle = stringResource(R.string.nav_bottom_search_summary),
                                    checked = bottomBarSearchEnabled,
                                    onCheckedChange = { enabled ->
                                        scope.launch { SettingsManager.setBottomBarSearchEnabled(context, enabled) }
                                    },
                                    iconTint = AppContentColors.secondaryText(),
                                )
                            }
                            if (bottomBarSearchEnabled) {
                                AppPreferenceDivider()
                                SettingsItemAnchor("navigation.bottom_bar_search_inside_dock") {
                                    AppSwitchPreference(
                                        icon = rememberSettingsSemanticIcon(SettingsIconRole.BOTTOM_BAR_SEARCH_INSIDE_DOCK),
                                        title = settingItemTitle("navigation.bottom_bar_search_inside_dock"),
                                        subtitle = stringResource(R.string.nav_search_inside_dock_summary),
                                        checked = bottomBarSearchInsideDock,
                                        onCheckedChange = { enabled ->
                                            scope.launch { SettingsManager.setBottomBarSearchInsideDock(context, enabled) }
                                        },
                                        iconTint = AppContentColors.secondaryText(),
                                    )
                                }
                                AppPreferenceDivider()
                                SettingsItemAnchor("navigation.bottom_bar_search_open_panel_enabled") {
                                    AppSwitchPreference(
                                        icon = rememberSettingsSemanticIcon(SettingsIconRole.BOTTOM_BAR_SEARCH),
                                        title = settingItemTitle("navigation.bottom_bar_search_open_panel_enabled"),
                                        subtitle = stringResource(R.string.nav_search_panel_summary),
                                        checked = bottomBarSearchPanelEnabled,
                                        onCheckedChange = { enabled ->
                                            scope.launch {
                                                SettingsManager.setBottomBarSearchPanelEnabled(context, enabled)
                                            }
                                        },
                                        iconTint = AppContentColors.secondaryText(),
                                    )
                                }
                                AppPreferenceDivider()
                                SettingsItemAnchor("navigation.keep_home_top_search") {
                                    AppSwitchPreference(
                                        icon = rememberSettingsSemanticIcon(SettingsIconRole.KEEP_TOP_SEARCH),
                                        title = settingItemTitle("navigation.keep_home_top_search"),
                                        subtitle = stringResource(R.string.nav_keep_top_search_summary),
                                        checked = keepHomeTopSearch,
                                        onCheckedChange = { enabled ->
                                            scope.launch { SettingsManager.setKeepHomeTopSearchWithBottomSearch(context, enabled) }
                                        },
                                        iconTint = AppContentColors.secondaryText(),
                                    )
                                }
                                AppPreferenceDivider()
                                SettingsItemAnchor("navigation.list_scoped_search_enabled") {
                                    AppSwitchPreference(
                                        icon = rememberSettingsSemanticIcon(SettingsIconRole.LIST_SCOPED_SEARCH),
                                        title = settingItemTitle("navigation.list_scoped_search_enabled"),
                                        subtitle = stringResource(R.string.nav_list_scoped_search_summary),
                                        checked = listScopedSearchEnabled,
                                        onCheckedChange = { enabled ->
                                            scope.launch {
                                                SettingsManager.setListScopedSearchEnabled(context, enabled)
                                            }
                                        },
                                        iconTint = AppContentColors.secondaryText(),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (page == SettingsDetail.Tabs) {
                // 顶部标签
                item(key = "navigation_top_tabs_title") {
                    Box(modifier = Modifier.entrance()) {
                        AppPreferenceSectionTitle(stringResource(R.string.nav_section_top_tabs))
                    }
                }

                item(key = "navigation_top_tabs") {
                    Box(modifier = Modifier.entrance()) {
                        AppPreferenceGroup {
                            SettingsItemAnchor("navigation.hide_top_tabs") {
                                AppSwitchPreference(
                                    icon = rememberSettingsVector(R.drawable.ph_eye_slash_24, R.drawable.ms_visibility_off_24),
                                    iconTint = AppContentColors.secondaryText(),
                                    title = settingItemTitle("navigation.hide_top_tabs"),
                                    subtitle = stringResource(R.string.nav_hide_top_tabs_summary),
                                    checked = hideTopTabs,
                                    onCheckedChange = { hide ->
                                        scope.launch { SettingsManager.setHideTopTabs(context, hide) }
                                    },
                                )
                            }
                            if (!hideTopTabs) {
                                AppPreferenceDivider()
                                SettingsSingleChoicePreference(
                                    icon = rememberSettingsVector(R.drawable.ph_list_bullets_24, R.drawable.ms_list_alt_24),
                                    iconTint = AppContentColors.secondaryText(),
                                    title = stringResource(R.string.nav_top_tab_style_title),
                                    options = listOf(
                                        AppSegmentOption(SettingsManager.TopTabLabelMode.ICON_AND_TEXT, stringResource(R.string.nav_label_icon_and_text)),
                                        AppSegmentOption(SettingsManager.TopTabLabelMode.ICON_ONLY, stringResource(R.string.nav_label_icon_only)),
                                        AppSegmentOption(SettingsManager.TopTabLabelMode.TEXT_ONLY, stringResource(R.string.nav_label_text_only)),
                                    ),
                                    selectedValue = topTabLabelMode,
                                    optionLeading = { value -> SettingsOptionPreviewThumb(SettingsOptionPreview.Labels(value, atTop = true)) },
                                    onSelectionChange = { mode ->
                                        scope.launch { SettingsManager.setTopTabLabelMode(context, mode) }
                                    },
                                )
                            }
                            AppPreferenceDivider()
                            SettingsSingleChoicePreference(
                                icon = if (homeTopRightAction == HomeTopRightAction.INBOX) {
                                    rememberSettingsVector(R.drawable.ph_envelope_simple_24, R.drawable.ms_mail_24)
                                } else {
                                    rememberSettingsVector(R.drawable.ph_gear_24, R.drawable.ms_settings_24)
                                },
                                iconTint = AppContentColors.secondaryText(),
                                title = stringResource(R.string.nav_top_right_entry_title),
                                options = HomeTopRightAction.entries.map { action ->
                                    AppSegmentOption(action, action.label)
                                },
                                selectedValue = homeTopRightAction,
                                onSelectionChange = { action ->
                                    scope.launch { SettingsManager.setHomeTopRightAction(context, action) }
                                },
                            )
                            AppPreferenceDivider()
                            SettingsItemAnchor("navigation.home_avatar_drawer") {
                                AppSwitchPreference(
                                    icon = rememberSettingsSemanticIcon(SettingsIconRole.HOME_AVATAR_DRAWER),
                                    iconTint = AppContentColors.secondaryText(),
                                    title = settingItemTitle("navigation.home_avatar_drawer"),
                                    subtitle = stringResource(R.string.nav_home_avatar_drawer_summary),
                                    checked = homeConfiguration.homeAvatarDrawerEnabled,
                                    onCheckedChange = { enabled ->
                                        scope.launch { SettingsManager.setHomeAvatarDrawerEnabled(context, enabled) }
                                    },
                                )
                            }
                            AppPreferenceDivider()
                            SettingsItemAnchor("navigation.home_top_tab_swipe_drawer") {
                                AppSwitchPreference(
                                    icon = rememberSettingsSemanticIcon(SettingsIconRole.HOME_TOP_TAB_SWIPE_DRAWER),
                                    iconTint = AppContentColors.secondaryText(),
                                    title = settingItemTitle("navigation.home_top_tab_swipe_drawer"),
                                    subtitle = stringResource(R.string.nav_top_tab_swipe_drawer_summary),
                                    checked = homeConfiguration.homeTopTabSwipeDrawerEnabled,
                                    enabled = !hideTopTabs,
                                    onCheckedChange = { enabled ->
                                        scope.launch { SettingsManager.setHomeTopTabSwipeDrawerEnabled(context, enabled) }
                                    },
                                )
                            }
                            AppPreferenceDivider()
                            SettingsItemAnchor("navigation.home_drawer_item_order") {
                                var showDrawerOrderDialog by remember { mutableStateOf(false) }
                                val drawerItemOrder by remember(context) {
                                    SettingsManager.getHomeDrawerItemOrder(context)
                                }.collectAsStateWithLifecycle(
                                    initialValue = com.android.purebilibili.feature.home.components.DEFAULT_HOME_DRAWER_ITEM_ORDER_IDS
                                )
                                val drawerHiddenItems by remember(context) {
                                    SettingsManager.getHomeDrawerHiddenItems(context)
                                }.collectAsStateWithLifecycle(
                                    initialValue = emptySet()
                                )
                                com.android.purebilibili.core.ui.components.AppPreference(
                                    icon = rememberSettingsVector(R.drawable.ph_list_24, R.drawable.ms_reorder_24),
                                    iconTint = AppContentColors.secondaryText(),
                                    title = stringResource(R.string.drawer_reorder_dialog_title),
                                    subtitle = stringResource(R.string.drawer_reorder_menu_summary),
                                    onClick = { showDrawerOrderDialog = true },
                                )
                                if (showDrawerOrderDialog) {
                                    com.android.purebilibili.feature.home.components.HomeDrawerOrderDialog(
                                        currentOrderIds = drawerItemOrder,
                                        currentHiddenIds = drawerHiddenItems,
                                        onSave = { nextOrder, nextHidden ->
                                            scope.launch {
                                                SettingsManager.setHomeDrawerMenuConfig(context, nextOrder, nextHidden)
                                            }
                                        },
                                        onDismiss = { showDrawerOrderDialog = false },
                                    )
                                }
                            }
                            if (!hideTopTabs) {
                                AppPreferenceDivider()
                                SettingsSingleChoicePreference(
                                    icon = rememberSettingsVector(R.drawable.ph_list_24, R.drawable.ms_reorder_24),
                                    iconTint = AppContentColors.secondaryText(),
                                    title = stringResource(R.string.nav_home_top_layout_title),
                                    options = HomeTopLayoutOrder.entries.map { order ->
                                        AppSegmentOption(order, order.label)
                                    },
                                    selectedValue = homeTopLayoutOrder,
                                    optionLeading = { value -> SettingsOptionPreviewThumb(SettingsOptionPreview.HeaderOrder(
                                        searchFirst = value == HomeTopLayoutOrder.SEARCH_THEN_TABS,
                                    )) },
                                    onSelectionChange = { order ->
                                        scope.launch { SettingsManager.setHomeTopLayoutOrder(context, order) }
                                    },
                                )
                            }
                            AppPreferenceDivider()
                            HeaderCollapseLivePreview(
                                collapseSearch = homeHeaderCollapseMode.collapseSearch,
                                collapseTabs = homeHeaderCollapseMode.collapseTabs,
                                restoreOnReverseScroll = homeHeaderCollapseMode != HomeHeaderCollapseMode.SHOW_AT_TOP_ONLY,
                                showTabsRow = !hideTopTabs,
                                searchFirst = homeTopLayoutOrder == HomeTopLayoutOrder.SEARCH_THEN_TABS,
                            )
                            SettingsItemAnchor("appearance.is_header_collapse_enabled") {
                                SettingsSingleChoicePreference(
                                    icon = rememberSettingsVector(R.drawable.ph_detective_24, R.drawable.ms_troubleshoot_24),
                                    iconTint = AppContentColors.secondaryText(),
                                    title = settingItemTitle("appearance.is_header_collapse_enabled"),
                                    subtitle = homeHeaderCollapseMode.description,
                                    optionLeading = { value -> SettingsOptionPreviewThumb(SettingsOptionPreview.HeaderCollapse(
                                        searchVisible = !value.collapseSearch, tabsVisible = !value.collapseTabs,
                                    )) },
                                    options = buildList {
                                        add(AppSegmentOption(HomeHeaderCollapseMode.OFF, stringResource(R.string.nav_header_collapse_off)))
                                        add(AppSegmentOption(HomeHeaderCollapseMode.SEARCH_ONLY, stringResource(R.string.nav_header_collapse_search_only)))
                                        add(AppSegmentOption(HomeHeaderCollapseMode.TABS_ONLY, stringResource(R.string.nav_header_collapse_tabs_only)))
                                        add(AppSegmentOption(HomeHeaderCollapseMode.BOTH, stringResource(R.string.nav_header_collapse_both)))
                                        add(AppSegmentOption(HomeHeaderCollapseMode.SHOW_AT_TOP_ONLY, stringResource(R.string.nav_header_collapse_top_only)))
                                    },
                                    selectedValue = homeHeaderCollapseMode,
                                    onSelectionChange = { mode ->
                                        scope.launch { SettingsManager.setHomeHeaderCollapseMode(context, mode) }
                                    },
                                )
                            }
                            if (!hideTopTabs) {
                                AppHorizontalDivider()
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                AppText(
                                    text = if (topTabLimit < allTopTabs.size) {
                                        stringResource(R.string.home_top_tabs_compact_limit, topTabLimit)
                                    } else {
                                        stringResource(R.string.home_top_tabs_wide_description)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppContentColors.secondaryText()
                                )

                                val visibleTopOrder = localTopTabOrder.filter { it in localTopTabVisible }
                                AppText(
                                    text = stringResource(R.string.home_top_tabs_enabled),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AppContentColors.secondaryText()
                                )
                                visibleTopOrder.forEachIndexed { index, id ->
                                    val tab = allTopTabs.firstOrNull { it.id == id } ?: return@forEachIndexed
                                    val showIcon = topTabLabelMode != SettingsManager.TopTabLabelMode.TEXT_ONLY
                                    val showText = topTabLabelMode != SettingsManager.TopTabLabelMode.ICON_ONLY
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(AppShapes.container(ContainerLevel.Card))
                                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (showIcon) {
                                            AppIcon(
                                                imageVector = tab.icon,
                                                contentDescription = if (showText) null else tab.label,
                                                tint = AppContentColors.accent(),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        if (showIcon && showText) Spacer(modifier = Modifier.width(10.dp))
                                        if (showText) {
                                            AppText(
                                                text = tab.label,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = AppContentColors.primaryText(),
                                                modifier = Modifier.weight(1f)
                                            )
                                        } else {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                        if (tab.fixedVisible) {
                                            AppText(
                                                text = stringResource(R.string.nav_tab_fixed),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = AppContentColors.secondaryText()
                                            )
                                        }
                                        AppIconButton(
                                            onClick = { moveTopTab(tab.id, -1) },
                                            enabled = !tab.fixedVisible && index > 0
                                        ) {
                                            AppIcon(
                                                rememberSettingsVector(R.drawable.ph_caret_up_24, R.drawable.ms_keyboard_arrow_up_24),
                                                contentDescription = stringResource(R.string.common_move_up),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        AppIconButton(
                                            onClick = { moveTopTab(tab.id, 1) },
                                            enabled = !tab.fixedVisible && index < visibleTopOrder.lastIndex
                                        ) {
                                            AppIcon(
                                                rememberSettingsVector(R.drawable.ph_caret_down_24, R.drawable.ms_keyboard_arrow_down_24),
                                                contentDescription = stringResource(R.string.common_move_down),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))
                                AppText(
                                    text = stringResource(R.string.nav_available_tabs),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AppContentColors.secondaryText()
                                )
                                allTopTabs.forEach { tab ->
                                    val isVisibleTab = tab.id in localTopTabVisible
                                    val canToggle = if (tab.fixedVisible) {
                                        false
                                    } else if (isVisibleTab) {
                                        localTopTabVisible.size > 2
                                    } else {
                                        localTopTabVisible.size < topTabLimit
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AppText(
                                            text = tab.label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = AppContentColors.primaryText(),
                                            modifier = Modifier.weight(1f)
                                        )
                                        AppAdaptiveSwitch(
                                            checked = isVisibleTab,
                                            onCheckedChange = { checked ->
                                                if (!canToggle) return@AppAdaptiveSwitch
                                                localTopTabVisible = if (checked) {
                                                    localTopTabVisible + tab.id
                                                } else {
                                                    localTopTabVisible - tab.id
                                                }
                                                if (checked && tab.id !in localTopTabOrder) {
                                                    localTopTabOrder = localTopTabOrder + tab.id
                                                }
                                                saveTopTabConfig()
                                            },
                                            enabled = canToggle
                                        )
                                    }
                                }
                            }
                            }
                        }
                    }
                }

                // 首页分区
                item(key = "navigation_partition_title") {
                    Box(modifier = Modifier.entrance()) {
                        AppPreferenceSectionTitle(stringResource(R.string.nav_section_partition))
                    }
                }
                item(key = "navigation_partition") {
                    Box(modifier = Modifier.entrance()) {
                        AppPreferenceGroup {
                            SettingsItemAnchor("navigation.partition_side_rail_position") {
                                SettingsSingleChoicePreference(
                                    icon = rememberSettingsSemanticIcon(SettingsIconRole.PARTITION_RAIL_POSITION),
                                    iconTint = AppContentColors.secondaryText(),
                                    title = settingItemTitle("navigation.partition_side_rail_position"),
                                    subtitle = stringResource(R.string.nav_partition_rail_summary),
                                    options = listOf(
                                        AppSegmentOption(false, stringResource(R.string.common_left)),
                                        AppSegmentOption(true, stringResource(R.string.common_right)),
                                    ),
                                    selectedValue = homeConfiguration.partitionSideRailOnRight,
                                    onSelectionChange = { onRight ->
                                        scope.launch { SettingsManager.setPartitionSideRailOnRight(context, onRight) }
                                    },
                                )
                            }
                        }
                    }
                }

            }
            if (page == SettingsDetail.Search) {
                // 搜索分类栏
                item(key = "navigation_search_tabs_title") {
                    Box(modifier = Modifier.entrance()) {
                        AppPreferenceSectionTitle(stringResource(R.string.nav_section_search_tabs))
                    }
                }

                item(key = "navigation_search_tabs") {
                    Box(modifier = Modifier.entrance()) {
                        AppPreferenceGroup {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                AppText(
                                    text = stringResource(R.string.nav_search_tabs_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppContentColors.secondaryText()
                                )
                                AppText(
                                    text = stringResource(R.string.nav_search_tabs_order_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AppContentColors.secondaryText()
                                )
                                localSearchFilterTabOrder.forEachIndexed { index, type ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(AppShapes.container(ContainerLevel.Card))
                                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AppText(
                                            text = type.displayName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = AppContentColors.primaryText(),
                                            modifier = Modifier.weight(1f)
                                        )
                                        AppIconButton(
                                            onClick = { moveSearchFilterTab(type, -1) },
                                            enabled = index > 0
                                        ) {
                                            AppIcon(
                                                rememberSettingsVector(R.drawable.ph_caret_up_24, R.drawable.ms_keyboard_arrow_up_24),
                                                contentDescription = stringResource(R.string.common_move_up),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        AppIconButton(
                                            onClick = { moveSearchFilterTab(type, 1) },
                                            enabled = index < localSearchFilterTabOrder.lastIndex
                                        ) {
                                            AppIcon(
                                                rememberSettingsVector(R.drawable.ph_caret_down_24, R.drawable.ms_keyboard_arrow_down_24),
                                                contentDescription = stringResource(R.string.common_move_down),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 搜索页展示
                item(key = "navigation_search_display_title") {
                    Box(modifier = Modifier.entrance()) {
                        AppPreferenceSectionTitle(stringResource(R.string.nav_section_search_display))
                    }
                }

                item(key = "navigation_search_display") {
                    Box(modifier = Modifier.entrance()) {
                        SearchLandingPreferencesSection()
                    }
                }
            }
            if (page == SettingsDetail.Sidebar) {
                // 平板导航
                item(key = "navigation_tablet_title") {
                    Box(modifier = Modifier.entrance()) {
                        AppPreferenceSectionTitle(stringResource(R.string.nav_section_tablet))
                    }
                }

                item(key = "navigation_tablet") {
                    Box(modifier = Modifier.entrance()) {
                        AppPreferenceGroup {
                            SettingsItemAnchor("navigation.video_companion_enabled") {
                                AppSwitchPreference(
                                    icon = com.android.purebilibili.feature.settings.rememberSettingsSemanticIcon(
                                        com.android.purebilibili.feature.settings.SettingsIconRole.VIDEO_COMPANION,
                                    ),
                                    title = settingItemTitle("navigation.video_companion_enabled", context),
                                    subtitle = stringResource(R.string.video_companion_summary),
                                    checked = videoCompanionEnabled,
                                    onCheckedChange = { enabled ->
                                        scope.launch { SettingsManager.setVideoCompanionEnabled(context, enabled) }
                                    },
                                    iconTint = AppContentColors.secondaryText(),
                                )
                            }
                            AppPreferenceDivider()
                            SettingsItemAnchor("navigation.tablet_use_sidebar") {
                                AppSwitchPreference(
                                    icon = rememberSettingsVector(R.drawable.ph_sidebar_simple_24, R.drawable.ms_view_sidebar_24),
                                    title = settingItemTitle("navigation.tablet_use_sidebar"),
                                    subtitle = if (isVerticalDock) {
                                        stringResource(R.string.navigation_dock_placement_overrides_sidebar)
                                    } else if (isLargeScreenCapable) {
                                        stringResource(R.string.nav_tablet_sidebar_large_summary)
                                    } else {
                                        stringResource(R.string.nav_tablet_sidebar_default_summary)
                                    },
                                    checked = tabletUseSidebar && !isVerticalDock,
                                    enabled = !isVerticalDock,
                                    onCheckedChange = { checked ->
                                        scope.launch {
                                            SettingsManager.setTabletUseSidebar(context, checked)
                                        }
                                    },
                                    iconTint = AppContentColors.secondaryText()
                                )
                            }
                            if (tabletUseSidebar && !isVerticalDock) {
                                AppPreferenceDivider()
                                SettingsItemAnchor("navigation.tablet_sidebar_placement") {
                                    SettingsSingleChoicePreference(
                                        icon = rememberSettingsSemanticIcon(SettingsIconRole.NAVIGATION_DOCK_PLACEMENT),
                                        title = settingItemTitle("navigation.tablet_sidebar_placement"),
                                        subtitle = stringResource(R.string.nav_tablet_sidebar_placement_summary),
                                        options = remember {
                                            SidebarPlacement.entries.map { AppSegmentOption(it, it.label) }
                                        },
                                        selectedValue = navigationConfiguration.sidebarPlacement,
                                        onSelectionChange = { placement ->
                                            scope.launch {
                                                NavigationSettingsStore.setSidebarPlacement(context, placement)
                                            }
                                        },
                                        iconTint = AppContentColors.secondaryText(),
                                    )
                                }
                            }
                            AppPreferenceDivider()
                            SettingsItemAnchor("navigation.sidebar_account_switcher_enabled") {
                                AppSwitchPreference(
                                    icon = rememberSettingsVector(R.drawable.ph_arrows_left_right_24, R.drawable.ms_swap_horiz_24),
                                    title = settingItemTitle("navigation.sidebar_account_switcher_enabled"),
                                    subtitle = stringResource(R.string.nav_sidebar_account_switcher_summary),
                                    checked = sidebarAccountSwitcherEnabled,
                                    enabled = tabletUseSidebar && !isVerticalDock,
                                    onCheckedChange = { checked ->
                                        scope.launch {
                                            SettingsManager.setSidebarAccountSwitcherEnabled(context, checked)
                                        }
                                    },
                                    iconTint = AppContentColors.secondaryText()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    }


/**
 * 底栏预览组件（支持长按拖拽排序）
 */
@Composable
private fun BottomBarPreview(
    tabs: List<BottomBarTabConfig>,
    labelMode: Int,
    searchEnabled: Boolean = false,
    searchInsideDock: Boolean = false,
    onMove: (Int, Int) -> Unit,
    onDragEnd: () -> Unit
) {
    // 触感反馈
    val haptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.ADJUSTMENT)
    val searchPreviewIcon = rememberSettingsVector(R.drawable.ph_magnifying_glass_24, R.drawable.ms_search_24)
    val showInlineSearch = searchEnabled && searchInsideDock
    val showDetachedSearch = searchEnabled && !searchInsideDock
    val totalSlots = (tabs.size + if (showInlineSearch) 1 else 0).coerceAtLeast(1)

    // 拖拽状态
    var draggingItemIndex by remember { mutableStateOf<Int?>(null) }
    var draggingItemCenter by remember { mutableFloatStateOf(0f) }
    val dockGlassDecision = com.android.purebilibili.core.ui.liquidglass.policy.currentLiquidGlassDecision(
        scene = com.android.purebilibili.core.ui.AppLiquidGlassScene.BOTTOM_DOCK,
    )
    val previewDark = com.android.purebilibili.core.ui.isAppInDarkTheme()
    val previewGlassShellColor = if (previewDark) {
        Color(0xFF1F2229).copy(alpha = 0.68f)
    } else {
        Color.White.copy(alpha = 0.72f)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
    val previewDockContent: @Composable () -> Unit = {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 8.dp)
        ) {
            val totalWidth = maxWidth
            val itemWidth = totalWidth / totalSlots
            val draggableWidth = itemWidth * tabs.size.coerceAtLeast(1)
            val density = LocalDensity.current

            // 全局手势检测区域
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .zIndex(20f) // 确保在最上层接收触摸事件
                    .pointerInput(tabs.size, itemWidth) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { offset ->
                                if (tabs.isEmpty() || offset.x > draggableWidth.toPx()) return@detectDragGesturesAfterLongPress
                                val index = (offset.x / itemWidth.toPx()).toInt().coerceIn(0, tabs.lastIndex)
                                draggingItemIndex = index
                                draggingItemCenter = offset.x.coerceIn(0f, draggableWidth.toPx())
                                haptic.invoke(HapticType.MEDIUM)
                            },
                            onDragEnd = {
                                if (draggingItemIndex != null) {
                                    draggingItemIndex = null
                                    onDragEnd()
                                }
                            },
                            onDragCancel = {
                                if (draggingItemIndex != null) {
                                    draggingItemIndex = null
                                    onDragEnd()
                                }
                            },
                            onDrag = { change, dragAmount ->
                                if (draggingItemIndex == null) return@detectDragGesturesAfterLongPress
                                change.consume()
                                draggingItemCenter = (draggingItemCenter + dragAmount.x).coerceIn(0f, draggableWidth.toPx())

                                // 计算新索引
                                val newIndex = (draggingItemCenter / itemWidth.toPx()).toInt()
                                    .coerceIn(0, tabs.lastIndex)

                                if (newIndex != draggingItemIndex) {
                                    if (draggingItemIndex != null) {
                                        onMove(draggingItemIndex!!, newIndex)
                                        draggingItemIndex = newIndex
                                        haptic.invoke(HapticType.LIGHT)
                                    }
                                }
                            }
                        )
                    }
            )

            tabs.forEachIndexed { index, tab ->
                key(tab.id) {
                    val isDragging = index == draggingItemIndex
                    val zIndex = if (isDragging) 10f else 0f
                    val scale by androidx.compose.animation.core.animateFloatAsState(if (isDragging) 1.2f else 1f, label = "scale")

                    // 计算目标 X 位置
                    val targetX = if (isDragging) {
                         // 拖拽时：跟随手指中心
                         with(density) { draggingItemCenter.toDp() - (itemWidth / 2) }
                    } else {
                        // 静止时：网格位置
                        itemWidth * index
                    }

                    val animatedX by androidx.compose.animation.core.animateDpAsState(
                        targetValue = targetX,
                        animationSpec = if (isDragging) androidx.compose.animation.core.snap() else androidx.compose.animation.core.spring(),
                        label = "offset"
                    )

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(itemWidth)
                            .offset { IntOffset(x = animatedX.roundToPx(), y = 0) }
                            .zIndex(zIndex)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                            }
                            // 移除单独的 pointerInput
                    ) {
                        val showIcon = labelMode != 2
                        val showText = labelMode != 1
                        if (showIcon) {
                            AppIcon(
                                imageVector = tab.icon,
                                contentDescription = if (showText) null else tab.label,
                                tint = if (index == 0 && !isDragging) AppContentColors.accent() else AppContentColors.secondaryText(),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        if (showIcon && showText) Spacer(modifier = Modifier.height(2.dp))
                        if (showText) {
                            AppText(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (index == 0 && !isDragging) AppContentColors.accent() else AppContentColors.secondaryText()
                            )
                        }
                    }
                }
            }

            if (showInlineSearch) {
                val showIcon = labelMode != 2
                val showText = labelMode != 1
                val searchText = stringResource(R.string.common_search)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(itemWidth)
                        .offset { IntOffset(x = (itemWidth * tabs.size).roundToPx(), y = 0) }
                ) {
                    if (showIcon) {
                        AppIcon(
                            imageVector = searchPreviewIcon,
                            contentDescription = if (showText) null else searchText,
                            tint = AppContentColors.secondaryText(),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    if (showIcon && showText) Spacer(modifier = Modifier.height(2.dp))
                    if (showText) {
                        AppText(
                            text = searchText,
                            style = MaterialTheme.typography.labelSmall,
                            color = AppContentColors.secondaryText()
                        )
                    }
                }
            }
        }
    }
    if (dockGlassDecision.useGlassSurface) {
        com.android.purebilibili.core.ui.liquidglass.primitives.GlassSurface(
            modifier = Modifier.weight(1f),
            shape = androidx.compose.foundation.shape.CircleShape,
            containerColor = previewGlassShellColor,
            rimHighlightAlpha = if (previewDark) 0.24f else 0.36f,
        ) {
            previewDockContent()
        }
    } else {
        AppSurface(
            modifier = Modifier
                .weight(1f)
                .clip(AppShapes.container(ContainerLevel.Dialog)),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            tonalElevation = 2.dp,
            content = previewDockContent,
        )
    }
    if (showDetachedSearch) {
        if (dockGlassDecision.useGlassSurface) {
            com.android.purebilibili.core.ui.liquidglass.primitives.GlassSurface(
                modifier = Modifier.size(48.dp),
                shape = androidx.compose.foundation.shape.CircleShape,
                containerColor = previewGlassShellColor,
                rimHighlightAlpha = if (previewDark) 0.24f else 0.36f,
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(
                    imageVector = searchPreviewIcon,
                    contentDescription = stringResource(R.string.common_search),
                    tint = AppContentColors.secondaryText(),
                    modifier = Modifier.size(22.dp),
                )
            }
        } else {
            AppSurface(
                modifier = Modifier
                    .size(48.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                tonalElevation = 2.dp,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    AppIcon(
                        imageVector = searchPreviewIcon,
                        contentDescription = stringResource(R.string.common_search),
                        tint = AppContentColors.secondaryText(),
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
    }
}

/**
 * 底栏项目单项
 */
@Composable
private fun BottomBarTabItem(
    tab: BottomBarTabConfig,
    customLabel: String,
    isVisible: Boolean,
    canToggle: Boolean,
    onToggle: (Boolean) -> Unit,
    onLabelChange: (String) -> Unit,
) {
    //  名称编辑弹窗状态
    var showLabelEditor by remember { mutableStateOf(false) }
    var labelDraft by remember(customLabel) { mutableStateOf(customLabel) }
    val displayLabel = customLabel.ifBlank { tab.label }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 图标 - 与其他设置条目一致,跟随主题样式
        AppIcon(
            imageVector = tab.icon,
            contentDescription = null,
            tint = AppContentColors.secondaryText(),
            modifier = Modifier.size(24.dp)
        )

        Spacer(modifier = Modifier.width(16.dp))

        // 名称
        Column(
            modifier = Modifier
                .weight(1f)
                .clickable {
                    labelDraft = customLabel
                    showLabelEditor = true
                }
                .padding(vertical = 4.dp)
        ) {
            AppText(
                text = displayLabel,
                style = MaterialTheme.typography.bodyLarge,
                color = AppContentColors.primaryText()
            )
            AppText(
                text = if (customLabel.isBlank()) {
                    stringResource(R.string.nav_bottom_tab_custom_hint)
                } else {
                    stringResource(R.string.nav_bottom_tab_default_hint, tab.label)
                },
                style = MaterialTheme.typography.labelSmall,
                color = AppContentColors.secondaryText()
            )
        }

        // 开关
        AppAdaptiveSwitch(
            checked = isVisible,
            onCheckedChange = { newValue -> if (canToggle) onToggle(newValue) },
            enabled = canToggle
        )
    }

    if (showLabelEditor) {
        com.android.purebilibili.core.ui.AppAlertDialog(
            onDismissRequest = { showLabelEditor = false },
            title = { AppText(stringResource(R.string.nav_bottom_tab_edit_title, tab.label)) },
            text = {
                AppTextField(
                    value = labelDraft,
                    onValueChange = { labelDraft = it.take(12) },
                    modifier = Modifier.fillMaxWidth(),
                    label = stringResource(R.string.nav_bottom_tab_field_label),
                    placeholder = tab.label,
                    supportingText = {
                        AppText(stringResource(R.string.nav_bottom_tab_supporting_text))
                    },
                )
            },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        onLabelChange(labelDraft)
                        showLabelEditor = false
                    }
                ) {
                    AppText(stringResource(R.string.common_save))
                }
            },
            dismissButton = {
                AppDialogAction(
                    onClick = {
                        onLabelChange("")
                        showLabelEditor = false
                    }
                ) {
                    AppText(stringResource(R.string.common_reset_default))
                }
            },
        )
    }
}
