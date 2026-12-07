package com.android.purebilibili.feature.home.subscription

import com.android.purebilibili.app.StatusBarScrollToTopHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppScaffold
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.AppTopBar
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.LocalBottomBarContentPadding
import com.android.purebilibili.core.ui.components.AppDropdownMenu
import com.android.purebilibili.core.ui.components.AppDropdownMenuItem
import com.android.purebilibili.core.ui.components.AppGlassMenuAnchor
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppText
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow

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
    var notesRequestId by remember { mutableIntStateOf(0) }
    var markAllReadRequestId by remember { mutableIntStateOf(0) }
    var toolbarState by remember { mutableStateOf(SubscriptionFeedToolbarState()) }
    var moreMenuExpanded by remember { mutableStateOf(false) }
    val glassChrome = LocalAppThemeConfig.current.liquidGlassEnabled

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

    AppScaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            if (!isArticleOpen) {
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
        },
    ) { innerPadding ->
        val innerTop = innerPadding.calculateTopPadding()
        val bottomPadding = maxOf(innerPadding.calculateBottomPadding(), bottomBarPadding)
        val feedContentPadding = remember(innerTop, bottomPadding) {
            PaddingValues(
                top = innerTop + AppSpacingTokens.Small,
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
        SubscriptionFeedPage(
            pageActive = pageActive,
            contentPadding = feedContentPadding,
            articleContentPadding = articlePadding,
            scrollToTopRequestId = scrollToTopRequestId,
            onArticleOpenChanged = { isArticleOpen = it },
            onOpenPluginSettings = onOpenPluginSettings,
            externalToolbarEnabled = true,
            externalSearchExpanded = searchExpanded,
            onExternalSearchExpandedChange = { searchExpanded = it },
            externalRefreshRequestId = refreshRequestId,
            externalQuickAddRequestId = quickAddRequestId,
            externalNotesRequestId = notesRequestId,
            externalMarkAllReadRequestId = markAllReadRequestId,
            onToolbarStateChanged = { toolbarState = it },
        )
    }
}
