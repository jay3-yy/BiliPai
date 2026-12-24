package com.android.purebilibili.feature.settings.screen

import com.android.purebilibili.app.StatusBarScrollableContent
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.purebilibili.feature.settings.SettingsSearchHistorySection
import com.android.purebilibili.feature.settings.SettingsSearchQuickTopicsSection
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.android.purebilibili.feature.settings.warmSettingsSearchCatalog
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.LocalBottomBarVisible
import com.android.purebilibili.core.ui.LocalBottomBarContentPadding
import com.android.purebilibili.core.ui.components.AppLazyColumn
import com.android.purebilibili.core.ui.animation.LocalAppNavigationEntranceReady
import com.android.purebilibili.core.ui.animation.EntranceGroup
import com.android.purebilibili.core.util.LocalWindowSizeClass
import com.android.purebilibili.feature.settings.SettingsPageScrollHost
import com.android.purebilibili.feature.settings.SettingsRootCategory
import com.android.purebilibili.feature.settings.SettingsRootCategoryEntranceSection
import com.android.purebilibili.feature.settings.SettingsSearchBarSection
import com.android.purebilibili.feature.settings.useSettingsSearchContentBackdrop
import com.android.purebilibili.feature.settings.SettingsSearchEmptyState
import com.android.purebilibili.feature.settings.PROCESS_MEMORY_SETTING_ID
import com.android.purebilibili.feature.settings.SettingsSearchFocusController
import com.android.purebilibili.feature.settings.SettingsSearchResult
import com.android.purebilibili.feature.settings.SettingsSearchResultRow
import com.android.purebilibili.feature.settings.SettingsViewModel
import com.android.purebilibili.feature.settings.resolveSettingsContentBottomPadding
import com.android.purebilibili.feature.settings.resolveSettingsSearchResults
import com.android.purebilibili.feature.settings.shouldStartSettingsEntrance
import com.android.purebilibili.feature.settings.ui.SettingsPageScaffold
import com.android.purebilibili.feature.settings.ui.settingsScrollContentPadding
import dev.chrisbanes.haze.HazeState
import top.yukonga.miuix.kmp.blur.Backdrop

@Composable
fun SettingsSearchScreen(
    viewModel: SettingsViewModel = viewModel(),
    onBack: () -> Unit,
    onSearchResultClick: (SettingsSearchResult) -> Unit,
    onCategoryClick: (SettingsRootCategory) -> Unit = {},
    mainHazeState: HazeState? = null,
) {
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val nearbyHandoff = com.android.purebilibili.feature.nearby.LocalNearbyHandoff.current
    val searchInput = rememberTextFieldState()
    val settingsState by viewModel.state.collectAsStateWithLifecycle()
    val searchHistory by viewModel.searchHistory.collectAsStateWithLifecycle(initialValue = emptyList())
    val windowSizeClass = LocalWindowSizeClass.current
    val bottomBarVisible = LocalBottomBarVisible.current
    val navigationTransitionRunning =
        !LocalAppNavigationEntranceReady.current.value
    val rootEntranceStartWhen = shouldStartSettingsEntrance(
        entranceEnabled = true,
        navigationTransitionRunning = navigationTransitionRunning,
    )
    val bottomInset = resolveSettingsContentBottomPadding(
        navigationBarsBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
        bottomBarVisible = bottomBarVisible,
        isBottomBarFloating = false,
        bottomBarLabelMode = 0,
        isTablet = windowSizeClass.isTablet,
    )
    val liveContentBottomPadding = maxOf(bottomInset, LocalBottomBarContentPadding.current)
    val contentBottomPadding = com.android.purebilibili.core.ui.rememberStickyBottomBarContentPadding(
        autoHideEnabled = true,
        liveBottomPadding = liveContentBottomPadding,
        isBottomBarVisible = bottomBarVisible,
    )

    val pinGlassSearch = useSettingsSearchContentBackdrop()
    val searchHeader: @Composable (Backdrop?) -> Unit = { backdrop ->
        SettingsSearchBarSection(
            state = searchInput,
            onSearch = { viewModel.recordSearchQuery(searchInput.text.toString()) },
            autoFocusEnabled = !navigationTransitionRunning,
            contentBackdrop = backdrop,
        )
    }

    val inlineSearchHeader: @Composable () -> Unit = { searchHeader(null) }

    SettingsPageScaffold(
        title = stringResource(R.string.settings_search_results_title),
        onBack = onBack,
        backContentDescription = stringResource(R.string.common_back),
        bottomContentPadding = bottomInset,
        scrollHost = SettingsPageScrollHost.External,
        header = inlineSearchHeader.takeUnless { pinGlassSearch },
        glassSearchHeader = searchHeader.takeIf { pinGlassSearch },
    ) {
        val searchQuery by remember(searchInput) {
            derivedStateOf { searchInput.text.toString() }
        }
        val listState = rememberSaveable(saver = LazyListState.Saver) {
            LazyListState()
        }
        LaunchedEffect(searchQuery) {
            if (listState.firstVisibleItemIndex != 0 || listState.firstVisibleItemScrollOffset != 0) {
                listState.scrollToItem(0)
            }
        }
        StatusBarScrollableContent(listState)
        val foldableUnfoldEffectSupported = com.android.purebilibili.core.ui.foldable.rememberFoldableUnfoldEffectSupported(
            adaptiveInfo = com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo.current,
        )
        val searchResults = rememberSettingsSearchResults(searchQuery, foldableUnfoldEffectSupported)
        AppLazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = settingsScrollContentPadding(
                extraTop = 8.dp,
                extraBottom = contentBottomPadding + 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when {
                searchQuery.isBlank() -> {
                    item(key = "hidden_gems", contentType = "hidden_gems") {
                        EntranceGroup(startWhen = rootEntranceStartWhen) {
                            SettingsRootCategoryEntranceSection {
                                com.android.purebilibili.feature.settings.SettingsHiddenGemsSpotlightCard(
                                    onExploreGem = { gem ->
                                        searchInput.setTextAndPlaceCursorAtEnd(gem.searchQuery)
                                        viewModel.recordSearchQuery(gem.searchQuery)
                                    },
                                )
                            }
                        }
                    }
                    item(key = "quick_topics", contentType = "quick_topics") {
                        EntranceGroup(startWhen = rootEntranceStartWhen) {
                            SettingsRootCategoryEntranceSection {
                                SettingsSearchQuickTopicsSection(
                                    onTopicClick = { topic ->
                                        searchInput.setTextAndPlaceCursorAtEnd(topic)
                                        viewModel.recordSearchQuery(topic)
                                    },
                                )
                            }
                        }
                    }
                    item(key = "history", contentType = "history") {
                        EntranceGroup(startWhen = rootEntranceStartWhen) {
                            SettingsRootCategoryEntranceSection {
                                SettingsSearchHistorySection(
                                    history = searchHistory,
                                    onQueryClick = {
                                        searchInput.setTextAndPlaceCursorAtEnd(it)
                                        viewModel.recordSearchQuery(it)
                                    },
                                    onDelete = viewModel::deleteSearchHistory,
                                    onClear = viewModel::clearSearchHistory,
                                )
                            }
                        }
                    }
                }
                searchResults == null -> item(key = "searching", contentType = "searching") {
                    DelayedSearchProgress()
                }
                searchResults.isEmpty() -> item(key = "empty", contentType = "empty") {
                    SettingsSearchEmptyState(
                        onClearQuery = { searchInput.clearText() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                else -> items(
                    items = searchResults,
                    key = { it.settingId },
                    contentType = { "setting_result" },
                ) { result ->
                    SettingsSearchResultRow(
                        result = result,
                        settingsState = settingsState,
                        query = searchQuery,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            viewModel.recordSearchQuery(searchQuery)
                            keyboard?.hide()
                            if (result.settingId == PROCESS_MEMORY_SETTING_ID ||
                                result.settingId == com.android.purebilibili.feature.settings.SETTINGS_ASSISTANT_SETTING_ID
                            ) {
                                SettingsSearchFocusController.clear()
                            } else {
                                SettingsSearchFocusController.submit(
                                    result.target, result.focusId,
                                    result.settingId.takeUnless { it.startsWith("legacy.") },
                                    query = searchQuery,
                                )
                            }
                            if (result.target == com.android.purebilibili.feature.settings.SettingsSearchTarget.NEARBY_HANDOFF) {
                                nearbyHandoff?.openDeviceManager?.invoke()
                            } else onSearchResultClick(result)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun DelayedSearchProgress() {
    val visible by androidx.compose.runtime.produceState(false) {
        kotlinx.coroutines.delay(150)
        value = true
    }
    if (visible) {
        androidx.compose.foundation.layout.Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = androidx.compose.ui.Alignment.Center,
        ) {
            com.android.purebilibili.core.ui.components.AppCircularProgressIndicator()
        }
    }
}

@Composable
internal fun rememberSettingsSearchResults(
    query: String,
    foldable: Boolean,
    maxResults: Int = Int.MAX_VALUE,
): List<SettingsSearchResult>? {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales.toLanguageTags()
    val aliases = remember(context, locale, foldable) {
        mutableStateOf<Map<String, List<String>>?>(null)
    }
    LaunchedEffect(aliases) {
        aliases.value = withContext(Dispatchers.Default) {
            val termsById = buildSettingsAliases(context)
            warmSettingsSearchCatalog(foldable, termsById)
            termsById
        }
    }
    val terms = aliases.value ?: return null
    if (query.isBlank()) return emptyList()
    // 新查询开始时不保留上一条可点击的搜索结果。
    val results = remember(query, aliases, maxResults) { mutableStateOf<List<SettingsSearchResult>?>(null) }
    LaunchedEffect(results) {
        results.value = withContext(Dispatchers.Default) {
            resolveSettingsSearchResults(query, maxResults, foldable, terms)
        }
    }
    return results.value
}

private fun buildSettingsAliases(context: android.content.Context): Map<String, List<String>> =
    buildMap<String, List<String>> {
        com.android.purebilibili.feature.settings.settingsSearchEntryIds.forEach { settingId ->
            val terms = buildList {
                com.android.purebilibili.feature.settings.settingsSearchResultTitleResource(settingId)
                    ?.let { add(context.getString(it)) }
                com.android.purebilibili.feature.settings.settingsSearchResultSummaryResource(settingId)
                    ?.let { add(context.getString(it)) }
                com.android.purebilibili.feature.settings.settingItemTitleOrNull(settingId, context)
                    ?.let { add(it) }
            }.distinct()
            if (terms.isNotEmpty()) put(settingId, terms)
        }
    }
