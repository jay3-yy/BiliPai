package com.android.purebilibili.feature.home.subscription

import com.android.purebilibili.app.StatusBarScrollToTopHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.R
import com.android.purebilibili.core.plugin.BuiltinPluginIds
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.ui.AppHapticScene
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.AppTopBar
import com.android.purebilibili.core.ui.ImmersiveAppScaffold
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.LocalBottomBarContentPadding
import com.android.purebilibili.core.ui.rememberAppHapticFeedback
import com.android.purebilibili.core.ui.components.AppDropdownMenu
import com.android.purebilibili.core.ui.components.AppDropdownMenuItem
import com.android.purebilibili.core.ui.components.AppGlassMenuAnchor
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.util.LocalWindowSizeClass
import com.android.purebilibili.feature.home.GridPinchColumnHudPill
import com.android.purebilibili.feature.home.effectiveGridColumnCountForWindow
import com.android.purebilibili.feature.home.gridColumnPinchEnabled
import com.android.purebilibili.feature.home.rememberFeedGridColumnPreference
import com.android.purebilibili.feature.home.resolveHomeFeedPinchColumnBounds
import com.android.purebilibili.feature.settings.rememberSettingsHomeConfiguration
import com.android.purebilibili.feature.settings.settingsAssistantIcon
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

@Composable
fun SubscriptionBottomTabScreen(
    pageActive: Boolean,
    isBottomPagerHosted: Boolean,
    scrollToTopChannel: Channel<Unit>? = null,
    onBack: () -> Unit,
    onOpenPluginSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var scrollToTopRequestId by remember { mutableIntStateOf(0) }
    var isArticleOpen by remember { mutableStateOf(false) }
    var searchExpanded by remember { mutableStateOf(false) }
    var refreshRequestId by remember { mutableIntStateOf(0) }
    var quickAddRequestId by remember { mutableIntStateOf(0) }
    var manageCategoriesRequestId by remember { mutableIntStateOf(0) }
    var notesRequestId by remember { mutableIntStateOf(0) }
    var markAllReadRequestId by remember { mutableIntStateOf(0) }
    var aiAssistantRequestId by remember { mutableIntStateOf(0) }
    var toolbarState by remember { mutableStateOf(SubscriptionFeedToolbarState()) }
    var moreMenuExpanded by remember { mutableStateOf(false) }
    val glassChrome = LocalAppThemeConfig.current.liquidGlassEnabled
    val homeSettings = rememberSettingsHomeConfiguration()
    val windowSizeClass = LocalWindowSizeClass.current
    val coroutineScope = rememberCoroutineScope()
    val haptic = rememberAppHapticFeedback(AppHapticScene.ADJUSTMENT)
    var isPinchPillVisible by remember { mutableStateOf(false) }
    var pinchPillDismissJob by remember { mutableStateOf<Job?>(null) }
    val aiAssistantEnabled by remember {
        PluginManager.pluginsFlow.map { plugins ->
            plugins.firstOrNull { it.plugin.id == BuiltinPluginIds.SETTINGS_ASSISTANT }?.enabled == true
        }
    }.collectAsStateWithLifecycle(
        initialValue = PluginManager.plugins.firstOrNull { it.plugin.id == BuiltinPluginIds.SETTINGS_ASSISTANT }?.enabled == true
    )

    StatusBarScrollToTopHandler(enabled = pageActive && !isArticleOpen && !moreMenuExpanded) {
        scrollToTopRequestId += 1
    }
    LaunchedEffect(scrollToTopChannel) {
        val channel = scrollToTopChannel ?: return@LaunchedEffect
        channel.receiveAsFlow().collect {
            scrollToTopRequestId += 1
        }
    }

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomBarPadding = LocalBottomBarContentPadding.current

    ImmersiveAppScaffold(
        modifier = modifier.fillMaxSize(),
        blurContentReady = pageActive && !isArticleOpen,
        topBar = if (!isArticleOpen) {
            {
                AppTopBar(
                    title = stringResource(R.string.bottom_nav_subscriptions),
                    navigationIcon = {
                        if (!isBottomPagerHosted) {
                            AppIconButton(onClick = onBack) {
                                AppIcon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.w8h_back))
                            }
                        }
                    },
                    actions = {
                        val topBarActions: @Composable () -> Unit = {
                            if (aiAssistantEnabled) {
                                AppIconButton(onClick = { aiAssistantRequestId += 1 }) {
                                    AppIcon(
                                        imageVector = settingsAssistantIcon(),
                                        contentDescription = "AI 订阅助手",
                                    )
                                }
                            }
                            AppIconButton(onClick = { searchExpanded = !searchExpanded }) {
                                AppIcon(
                                    if (searchExpanded) Icons.Outlined.Close else Icons.Outlined.Search,
                                    contentDescription = stringResource(if (searchExpanded) R.string.w8h_sub_close_search else R.string.w8h_sub_search_articles),
                                )
                            }
                            AppIconButton(onClick = { quickAddRequestId += 1 }) {
                                AppIcon(Icons.Outlined.Add, contentDescription = stringResource(R.string.w8h_sub_add))
                            }
                            AppGlassMenuAnchor(onOpen = { moreMenuExpanded = true }) {
                                AppIconButton(onClick = { moreMenuExpanded = true }) {
                                    AppIcon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.w8h_sub_menu))
                                }
                                AppDropdownMenu(
                                    expanded = moreMenuExpanded,
                                    onDismissRequest = { moreMenuExpanded = false },
                                ) {
                                    val progress = toolbarState.refreshProgress
                                    AppDropdownMenuItem(
                                        text = {
                                            AppText(
                                                if (toolbarState.loading && progress != null && progress.second > 0) {
                                                    stringResource(R.string.w8h_sub_refreshing_progress, progress.first.coerceAtMost(progress.second), progress.second)
                                                } else if (toolbarState.loading) {
                                                    stringResource(R.string.w8h_loading_ellipsis)
                                                } else {
                                                    stringResource(R.string.w8h_sub_refresh_action)
                                                }
                                            )
                                        },
                                        leadingIcon = { AppIcon(Icons.Outlined.Refresh, contentDescription = null) },
                                        enabled = !toolbarState.loading,
                                        onClick = {
                                            moreMenuExpanded = false
                                            refreshRequestId += 1
                                        },
                                    )
                                    AppDropdownMenuItem(
                                        text = { AppText(stringResource(R.string.w8h_sub_mark_all_read_count, toolbarState.visibleUnreadCount)) },
                                        leadingIcon = { AppIcon(Icons.Outlined.DoneAll, contentDescription = null) },
                                        enabled = toolbarState.visibleUnreadCount > 0,
                                        onClick = {
                                            moreMenuExpanded = false
                                            markAllReadRequestId += 1
                                        },
                                    )
                                    AppDropdownMenuItem(
                                        text = {
                                            AppText(
                                                if (toolbarState.savedNotesCount > 0) stringResource(R.string.w8h_sub_notes_count, toolbarState.savedNotesCount)
                                                else stringResource(R.string.w8h_sub_notes)
                                            )
                                        },
                                        leadingIcon = { AppIcon(Icons.Outlined.EditNote, contentDescription = null) },
                                        onClick = {
                                            moreMenuExpanded = false
                                            notesRequestId += 1
                                        },
                                    )
                                    AppDropdownMenuItem(
                                        text = { AppText(stringResource(R.string.w8h_sub_cat_manage)) },
                                        leadingIcon = { AppIcon(Icons.Outlined.Folder, contentDescription = null) },
                                        onClick = {
                                            moreMenuExpanded = false
                                            manageCategoriesRequestId += 1
                                        },
                                    )
                                    AppDropdownMenuItem(
                                        text = { AppText(stringResource(R.string.w8h_sub_manage_all)) },
                                        leadingIcon = { AppIcon(Icons.Outlined.Extension, contentDescription = null) },
                                        onClick = {
                                            moreMenuExpanded = false
                                            onOpenPluginSettings()
                                        },
                                    )
                                }
                            }
                        }
                        if (glassChrome) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) { topBarActions() }
                        } else {
                            topBarActions()
                        }
                    },
                )
            }
        } else {
            null
        },
    ) { innerPadding ->
        val innerTop = innerPadding.calculateTopPadding()
        // 锁定列表顶距：打开/关闭文章隐藏顶栏时保持列表位置不变，避免一镜到底起飞与落点瞬间跳位。
        var stableFeedTopPadding by remember { mutableStateOf(innerTop) }
        if (!isArticleOpen && innerTop > 0.dp) {
            stableFeedTopPadding = innerTop
        }
        val effectiveFeedTop = if (isArticleOpen && stableFeedTopPadding > 0.dp) {
            stableFeedTopPadding
        } else {
            innerTop
        }
        val bottomPadding = maxOf(innerPadding.calculateBottomPadding(), bottomBarPadding)
        val feedContentPadding = remember(effectiveFeedTop, bottomPadding) {
            PaddingValues(
                top = effectiveFeedTop + AppSpacingTokens.Small,
                bottom = bottomPadding + AppSpacingTokens.Large,
                start = AppSpacingTokens.Large,
                end = AppSpacingTokens.Large,
            )
        }
        val articlePadding = remember(statusBarTop, bottomPadding) {
            PaddingValues(
                top = statusBarTop + AppSpacingTokens.Small,
                bottom = bottomPadding + AppSpacingTokens.Large,
                start = AppSpacingTokens.Large,
                end = AppSpacingTokens.Large,
            )
        }
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val pinchColumnBounds = resolveHomeFeedPinchColumnBounds(
                widthSizeClass = windowSizeClass.widthSizeClass,
                contentWidthDp = maxWidth.value.toInt(),
            )
            val defaultColumns = homeSettings.effectiveGridColumnCountForWindow(windowSizeClass)
                .coerceIn(pinchColumnBounds)
            val gridColumnPreference = rememberFeedGridColumnPreference(
                settings = homeSettings,
                widthSizeClass = windowSizeClass.widthSizeClass,
                defaultColumns = defaultColumns,
                bounds = pinchColumnBounds,
            )
            val effectiveGridColumns = gridColumnPreference.columns.coerceIn(pinchColumnBounds)
            SubscriptionFeedPage(
                pageActive = pageActive,
                contentPadding = feedContentPadding,
                articleContentPadding = articlePadding,
                scrollToTopRequestId = scrollToTopRequestId,
                gridColumns = effectiveGridColumns,
                pinchEnabled = homeSettings.gridColumnPinchEnabled,
                pinchBounds = pinchColumnBounds,
                onColumnsChange = { newColumns ->
                    gridColumnPreference.onChange(newColumns)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    isPinchPillVisible = true
                    pinchPillDismissJob?.cancel()
                },
                onPinchEnd = { finalColumns ->
                    gridColumnPreference.onGestureEnd(finalColumns)
                    pinchPillDismissJob?.cancel()
                    pinchPillDismissJob = coroutineScope.launch {
                        delay(1000)
                        isPinchPillVisible = false
                    }
                },
                onArticleOpenChanged = { isArticleOpen = it },
                onOpenPluginSettings = onOpenPluginSettings,
                externalToolbarEnabled = true,
                externalSearchExpanded = searchExpanded,
                onExternalSearchExpandedChange = { searchExpanded = it },
                externalRefreshRequestId = refreshRequestId,
                externalQuickAddRequestId = quickAddRequestId,
                externalManageCategoriesRequestId = manageCategoriesRequestId,
                externalNotesRequestId = notesRequestId,
                externalMarkAllReadRequestId = markAllReadRequestId,
                externalAiAssistantRequestId = aiAssistantRequestId,
                onToolbarStateChanged = { toolbarState = it },
            )
            GridPinchColumnHudPill(
                visible = isPinchPillVisible && !isArticleOpen,
                columns = effectiveGridColumns,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = effectiveFeedTop + AppSpacingTokens.Small),
            )
        }
    }
}
