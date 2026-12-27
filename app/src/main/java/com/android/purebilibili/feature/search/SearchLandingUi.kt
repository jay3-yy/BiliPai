package com.android.purebilibili.feature.search

import com.android.purebilibili.core.ui.liquidglass.primitives.withGlassCorners
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppChromeSizeTokens
import com.android.purebilibili.core.ui.rememberPlatformIcon
import com.android.purebilibili.core.ui.rememberAppHistoryIcon

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import com.android.purebilibili.core.ui.components.appActionClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.unit.sp
import com.android.purebilibili.core.ui.components.appDismissImeOnScroll
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.outlined.ClearAll
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.ProvideAppGlassPopupContentColors
import com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced
import com.android.purebilibili.core.ui.popup.appGlassDrawerSurface
import com.android.purebilibili.core.ui.popup.resolveAppGlassSurfaceColor
import com.android.purebilibili.feature.home.components.LiquidGlassTuning
import com.android.purebilibili.feature.home.components.LocalLiquidGlassRenderConfig
import com.android.purebilibili.R
import com.android.purebilibili.core.database.entity.SearchHistory
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.components.AppGlassMenu
import com.android.purebilibili.core.ui.components.AppGlassMenuPlacement
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.LocalAppGlassMenuScope
import com.android.purebilibili.core.ui.components.appGlassMenuAvailable
import com.android.purebilibili.core.ui.components.glassMenuItem
import com.android.purebilibili.core.util.responsiveContentWidth
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.navigation3.BiliPaiNavKey
import com.android.purebilibili.navigation3.NavigationControlMotionGroup
import com.android.purebilibili.navigation3.rememberSystemWindowControlNeighborModifier
import com.android.purebilibili.navigation3.rememberSystemWindowNavigationControl
import top.yukonga.miuix.kmp.blur.Backdrop as MiuixBackdrop
import com.android.purebilibili.core.util.localizedString

private const val SEARCH_HIGHLIGHT_START_TOKEN = "§hl§"
private const val SEARCH_HIGHLIGHT_END_TOKEN = "§/hl§"

internal fun resolveSearchKeywordSectionToggleLabel(enabled: Boolean): String {
    return if (enabled) localizedString(R.string.w14_srch_hide, "隐藏") else localizedString(R.string.w14_srch_show, "显示")
}

internal fun shouldShowSearchKeywordSectionVisibilityToggle(
    hasToggleHandler: Boolean,
): Boolean = hasToggleHandler

internal fun resolveSearchKeywordSectionToggleContentDescription(
    enabled: Boolean,
    title: String,
): String = resolveSearchKeywordSectionToggleLabel(enabled) + title

internal fun resolveSearchKeywordSectionHiddenText(title: String): String {
    return localizedString(R.string.w14_srch_hidden_fmt, "已隐藏$title", title)
}

internal fun shouldUseCompactSearchSectionActions(widthDp: Int, fontScale: Float): Boolean =
    widthDp < 360 || fontScale > 1.3f

internal fun shouldUseOriginalSearchDiscoverStyle(
    showTrendingAction: Boolean
): Boolean = !showTrendingAction

internal fun resolveSearchKeywordSectionColumns(
    requestedColumns: Int,
    showTrendingAction: Boolean
): Int {
    // BiliPai / official search use a fixed 2-column keyword grid for both
    // trending and discover sections.
    return 2
}

internal fun resolveSearchDiscoverOriginalSubtitle(
    subtitle: String?
): String? {
    val normalized = subtitle?.trim().orEmpty()
    return normalized.takeIf { it.isNotBlank() }
}

internal data class SearchDiscoverOriginalCellColors(
    val containerColor: Color,
    val titleColor: Color,
    val subtitleColor: Color,
    val borderColor: Color
)

/**
 * Discover chips stay neutral (surfaceVariant), not brand/theme primary —
 * matches official search / BiliPai “搜索发现” look under all presets.
 */
internal fun resolveSearchDiscoverOriginalCellColors(
    colorScheme: androidx.compose.material3.ColorScheme
): SearchDiscoverOriginalCellColors {
        return if (colorScheme.background.luminance() > 0.5f) {
        SearchDiscoverOriginalCellColors(
            containerColor = colorScheme.surfaceVariant.copy(alpha = 0.5f),
            titleColor = colorScheme.onSurface,
            subtitleColor = colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
            borderColor = colorScheme.outlineVariant.copy(alpha = 0.55f)
        )
    } else {
        SearchDiscoverOriginalCellColors(
            containerColor = colorScheme.surfaceVariant.copy(alpha = 0.55f),
            titleColor = colorScheme.onSurface,
            subtitleColor = colorScheme.onSurfaceVariant.copy(alpha = 0.88f),
            borderColor = colorScheme.outline.copy(alpha = 0.28f)
        )
    }
}

/** 热搜、历史和发现的更新只使落地页失效，不重新组织页面导航和结果 Pager。 */
@Composable
internal fun SearchLandingStateHost(
    source: State<SearchUiState>,
    historyListState: LazyListState,
    useSplitLayout: Boolean,
    layoutPolicy: SearchLayoutPolicy,
    contentTopPadding: Dp,
    bottomPadding: Dp,
    onToggleHistoryRecording: () -> Unit,
    showHotSection: Boolean,
    showHistorySection: Boolean,
    showDiscoverSection: Boolean,
    hotSearchEnabled: Boolean,
    discoverSectionEnabled: Boolean,
    onToggleHotSearch: () -> Unit,
    onToggleDiscoverSection: () -> Unit,
    onRefreshHot: () -> Unit,
    onOpenTrending: () -> Unit,
    onRefreshDiscover: () -> Unit,
    onKeywordClick: (String) -> Unit,
    historyTransfer: () -> Unit,
    onClearHistory: () -> Unit,
    onDeleteHistory: (SearchHistory) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by remember(source) {
        derivedStateOf(structuralEqualityPolicy()) { source.value.toSearchLandingState() }
    }
    SearchLandingContent(
        hotList = state.hotList,
        hotListError = state.hotListError,
        isRefreshingHotList = state.isRefreshingHotList,
        discoverTitle = state.discoverTitle,
        discoverList = state.discoverList,
        discoverListError = state.discoverListError,
        isRefreshingDiscoverList = state.isRefreshingDiscoverList,
        historyList = state.historyList,
        recordSearchHistory = state.recordSearchHistory,
        globalPrivacyMode = state.globalPrivacyMode,
        historyListState = historyListState,
        useSplitLayout = useSplitLayout,
        layoutPolicy = layoutPolicy,
        contentTopPadding = contentTopPadding,
        bottomPadding = bottomPadding,
        onToggleHistoryRecording = onToggleHistoryRecording,
        showHotSection = showHotSection,
        showHistorySection = showHistorySection,
        showDiscoverSection = showDiscoverSection,
        hotSearchEnabled = hotSearchEnabled,
        discoverSectionEnabled = discoverSectionEnabled,
        onToggleHotSearch = onToggleHotSearch,
        onToggleDiscoverSection = onToggleDiscoverSection,
        onRefreshHot = onRefreshHot,
        onOpenTrending = onOpenTrending,
        onRefreshDiscover = onRefreshDiscover,
        onKeywordClick = onKeywordClick,
        historyTransfer = historyTransfer,
        onClearHistory = onClearHistory,
        onDeleteHistory = onDeleteHistory,
        modifier = modifier,
    )
}

@Composable
fun SearchLandingContent(
    historyListState: LazyListState,
    useSplitLayout: Boolean,
    layoutPolicy: SearchLayoutPolicy,
    contentTopPadding: Dp,
    bottomPadding: Dp,
    hotList: List<SearchKeywordUiModel>,
    hotListError: String? = null,
    isRefreshingHotList: Boolean = false,
    discoverTitle: String,
    discoverList: List<SearchKeywordUiModel>,
    discoverListError: String? = null,
    isRefreshingDiscoverList: Boolean = false,
    historyList: List<SearchHistory>,
    recordSearchHistory: Boolean,
    globalPrivacyMode: Boolean,
    onToggleHistoryRecording: () -> Unit,
    showHotSection: Boolean,
    showHistorySection: Boolean,
    showDiscoverSection: Boolean,
    hotSearchEnabled: Boolean,
    discoverSectionEnabled: Boolean,
    onToggleHotSearch: () -> Unit,
    onToggleDiscoverSection: () -> Unit,
    onRefreshHot: () -> Unit,
    onOpenTrending: () -> Unit,
    onRefreshDiscover: () -> Unit,
    onKeywordClick: (String) -> Unit,
    historyTransfer: () -> Unit,
    onClearHistory: () -> Unit,
    onDeleteHistory: (SearchHistory) -> Unit,
    modifier: Modifier = Modifier
) {
    val sectionOrder = remember { resolveSearchLandingSectionOrder() }

    @Composable
    fun TrendingSection() {
        SearchKeywordSection(
            title = stringResource(R.string.w8h_search_hot_title),
            items = hotList,
            columns = layoutPolicy.hotSearchColumns,
            enabled = hotSearchEnabled,
            showTrendingAction = true,
            onToggleEnabled = onToggleHotSearch,
            onOpenTrending = onOpenTrending,
            onRefresh = onRefreshHot,
            error = hotListError,
            isRefreshing = isRefreshingHotList,
            onKeywordClick = onKeywordClick
        )
    }

    @Composable
    fun DiscoverSection() {
        SearchKeywordSection(
            title = discoverTitle,
            items = discoverList,
            columns = layoutPolicy.hotSearchColumns,
            enabled = discoverSectionEnabled,
            showTrendingAction = false,
            onToggleEnabled = onToggleDiscoverSection,
            onRefresh = onRefreshDiscover,
            error = discoverListError,
            isRefreshing = isRefreshingDiscoverList,
            onKeywordClick = onKeywordClick
        )
    }

    val searchLandingContext = androidx.compose.ui.platform.LocalContext.current
    val searchHistoryVisibleLimit by remember(searchLandingContext) {
        com.android.purebilibili.core.store.home.HomeSettingsStore
            .observeSearchHistoryVisibleLimit(searchLandingContext)
    }.collectAsStateWithLifecycle(
        initialValue = com.android.purebilibili.core.store.home.HomeSettingsStore.DEFAULT_SEARCH_HISTORY_VISIBLE_LIMIT,
    )
    val historyColumns = resolveSearchKeywordSectionColumns(
        layoutPolicy.hotSearchColumns,
        showTrendingAction = false,
    )
    val historyMaxVisibleRows = if (searchHistoryVisibleLimit > 0) {
        ((searchHistoryVisibleLimit + historyColumns - 1) / historyColumns).coerceAtLeast(1)
    } else {
        Int.MAX_VALUE
    }
    val historyMaxBoxHeight = if (searchHistoryVisibleLimit > 0) {
        SEARCH_HISTORY_ROW_HEIGHT * historyMaxVisibleRows
    } else {
        Dp.Unspecified
    }
    val historyRows = remember(historyList, historyColumns) { historyList.chunked(historyColumns) }
    var historyExpanded by rememberSaveable { mutableStateOf(true) }
    var showClearHistoryConfirmation by rememberSaveable { mutableStateOf(false) }

    if (showClearHistoryConfirmation) {
        AppAlertDialog(
            onDismissRequest = { showClearHistoryConfirmation = false },
            title = { AppText(stringResource(R.string.search_history_clear_title)) },
            text = { AppText(stringResource(R.string.search_history_clear_message)) },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        showClearHistoryConfirmation = false
                        onClearHistory()
                    },
                    tone = com.android.purebilibili.core.ui.AppDialogActionTone.DESTRUCTIVE,
                ) {
                    AppText(stringResource(R.string.common_clear))
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { showClearHistoryConfirmation = false }) {
                    AppText(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    fun LazyListScope.historySection() {
        item(key = SearchLandingSection.HISTORY.name) {
            SearchHistoryHeader(
                hasHistory = historyRows.isNotEmpty(),
                expanded = historyExpanded,
                onToggleExpanded = { historyExpanded = !historyExpanded },
                recordSearchHistory = recordSearchHistory,
                globalPrivacyMode = globalPrivacyMode,
                onToggleHistoryRecording = onToggleHistoryRecording,
                onTransfer = historyTransfer,
                onClear = { showClearHistoryConfirmation = true },
            )
        }
        if (historyRows.isNotEmpty()) {
            item(key = "history:content") {
                AnimatedVisibility(
                    visible = historyExpanded,
                    enter = expandVertically(
                        animationSpec = com.android.purebilibili.core.ui.motion.AppMotionTokens.emphasizedSpec(),
                        expandFrom = Alignment.Top,
                    ) + fadeIn(
                        animationSpec = com.android.purebilibili.core.ui.motion.AppMotionTokens.standardSpec(),
                    ),
                    exit = shrinkVertically(
                        animationSpec = com.android.purebilibili.core.ui.motion.AppMotionTokens.emphasizedSpec(),
                        shrinkTowards = Alignment.Top,
                    ) + fadeOut(
                        animationSpec = com.android.purebilibili.core.ui.motion.AppMotionTokens.standardSpec(),
                    ),
                ) {
                    val scrollableHistoryBox = !useSplitLayout &&
                        searchHistoryVisibleLimit > 0 &&
                        historyRows.size > historyMaxVisibleRows
                    val historyScrollState = rememberScrollState()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (scrollableHistoryBox) {
                                    Modifier
                                        .clip(AppShapes.container(ContainerLevel.Card))
                                        .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.6f))
                                        .heightIn(max = historyMaxBoxHeight)
                                        .verticalScroll(historyScrollState)
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                } else {
                                    Modifier
                                }
                            ),
                    ) {
                        historyRows.forEach { row ->
                            key("history:${row.first().keyword}") {
                                SearchHistoryRow(
                                    rowItems = row,
                                    columns = historyColumns,
                                    onItemClick = onKeywordClick,
                                    onDelete = onDeleteHistory,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (useSplitLayout) {
        Row(
            modifier = modifier
                .responsiveContentWidth(maxWidth = resolveSearchMaxContentWidth())
                .fillMaxSize()
                .imePadding()
                .appDismissImeOnScroll()
        ) {
            if (showHotSection || showDiscoverSection) LazyColumn(
                modifier = Modifier
                    .weight(layoutPolicy.leftPaneWeight)
                    .fillMaxSize(),
                contentPadding = PaddingValues(
                    top = contentTopPadding,
                    bottom = bottomPadding,
                    start = layoutPolicy.splitOuterPaddingDp.dp,
                    end = layoutPolicy.splitInnerGapDp.dp
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (showHotSection) item { TrendingSection() }
                if (showDiscoverSection) item { DiscoverSection() }
            }
            if (showHistorySection) LazyColumn(
                state = historyListState,
                modifier = Modifier
                    .weight(layoutPolicy.rightPaneWeight)
                    .fillMaxSize(),
                contentPadding = PaddingValues(
                    top = contentTopPadding,
                    bottom = bottomPadding,
                    start = layoutPolicy.splitInnerGapDp.dp,
                    end = layoutPolicy.splitOuterPaddingDp.dp
                )
            ) {
                historySection()
            }
        }
    } else {
        LazyColumn(
            state = historyListState,
            modifier = modifier
                .fillMaxSize()
                .responsiveContentWidth()
                .imePadding()
                .appDismissImeOnScroll(),
            contentPadding = PaddingValues(
                top = contentTopPadding,
                bottom = bottomPadding,
                start = layoutPolicy.resultHorizontalPaddingDp.dp,
                end = layoutPolicy.resultHorizontalPaddingDp.dp
            ),
        ) {
            val visibleSections = sectionOrder.filter { section ->
                when (section) {
                    SearchLandingSection.TRENDING -> showHotSection
                    SearchLandingSection.HISTORY -> showHistorySection
                    SearchLandingSection.DISCOVER -> showDiscoverSection
                }
            }
            visibleSections.forEachIndexed { index, section ->
                if (index > 0) {
                    item(key = "spacing:${section.name}") { Spacer(Modifier.height(16.dp)) }
                }
                when (section) {
                    SearchLandingSection.TRENDING -> item(key = section.name) { TrendingSection() }
                    SearchLandingSection.HISTORY -> historySection()
                    SearchLandingSection.DISCOVER -> item(key = section.name) { DiscoverSection() }
                }
            }
        }
    }
}

/** 联想框表面材质：玻璃与实色共用同一套外壳几何，只有材质参数不同。 */
internal enum class SearchSuggestionSurfaceMode {
    PLAIN,
    LIQUID_GLASS,
}

/**
 * 联想框是否使用液态玻璃：与顶部搜索栏同构判定，场景位由调用方（OTHER_COMPONENTS）决定。
 * 拆成纯函数便于在没有 Compose/Android 环境的单测中覆盖双态。
 */
internal fun resolveSearchSuggestionSurfaceMode(
    glassEnabled: Boolean,
    hasBackdrop: Boolean,
    sdkInt: Int,
    lowBlurBudgetForced: Boolean,
): SearchSuggestionSurfaceMode = if (
    glassEnabled && hasBackdrop && sdkInt >= 33 && !lowBlurBudgetForced
) {
    SearchSuggestionSurfaceMode.LIQUID_GLASS
} else {
    SearchSuggestionSurfaceMode.PLAIN
}

/** 联想框在同窗宿主里的正文策略；只影响本调用，不改变其它 AppGlassMenu 调用点。 */
internal data class SearchSuggestionMenuPolicy(
    val fillContentWidth: Boolean,
    val showScrollbar: Boolean,
    val showScrollHint: Boolean,
    val fitWholeItems: Boolean,
)

/**
 * 联想列表需要占满输入框宽度，分隔线才能延伸到右边缘；
 * 不绘制中间滚动提示（真机上 intrinsic 宽度会让提示落在联想框中间）。
 */
internal fun resolveSearchSuggestionMenuPolicy(): SearchSuggestionMenuPolicy =
    SearchSuggestionMenuPolicy(
        fillContentWidth = true,
        showScrollbar = false,
        showScrollHint = false,
        fitWholeItems = true,
    )

@Composable
fun SearchSuggestionDropdown(
    suggestions: List<SearchSuggestionUiModel>,
    onSuggestionClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    glassEnabled: Boolean = false,
    backdrop: MiuixBackdrop? = null,
    tuning: LiquidGlassTuning? = null,
    darkTheme: Boolean = false,
    anchorBounds: Rect? = null,
    onDismiss: () -> Unit = {},
    /** 需要区分 UP 条目与关键词时由底栏传入；搜索页保持原有字符串回调。 */
    onSuggestionModelClick: ((SearchSuggestionUiModel) -> Unit)? = null,
    onFillQuery: ((String) -> Unit)? = null,
    onUpDirectClick: ((SearchSuggestionUiModel) -> Unit)? = null,
    onPgcDirectClick: ((SearchSuggestionUiModel) -> Unit)? = null,
) {
    if (suggestions.isEmpty()) return
    val handleSuggestionClick: (SearchSuggestionUiModel) -> Unit = { suggestion ->
        if (onSuggestionModelClick != null) onSuggestionModelClick(suggestion)
        else onSuggestionClick(suggestion.keyword)
    }
    val lowBlurBudgetForced = isLowBlurBudgetForced()
    val surfaceMode = resolveSearchSuggestionSurfaceMode(
        glassEnabled = glassEnabled,
        hasBackdrop = backdrop != null,
        sdkInt = android.os.Build.VERSION.SDK_INT,
        lowBlurBudgetForced = lowBlurBudgetForced,
    )
    val glassActive = surfaceMode == SearchSuggestionSurfaceMode.LIQUID_GLASS
    val resolvedBackdrop = backdrop
    val resolvedTuning = tuning ?: LocalLiquidGlassRenderConfig.current.tuning
    val surfaceColor = if (glassActive) {
        resolveAppGlassSurfaceColor(
            darkTheme = darkTheme,
            lowBlurBudget = lowBlurBudgetForced,
            interactivePanel = false,
            mediaBackdrop = false,
            tuning = resolvedTuning,
        )
    } else {
        AppSurfaceTokens.surface()
    }
    val outline = MaterialTheme.colorScheme.outlineVariant.copy(
        alpha = if (glassActive) 0.5f else 0.35f
    )
    val scrollState = rememberScrollState()

    // 首选路径：与视频卡片「更多」弹窗走同一个 AppGlassMenu 同窗宿主，
    // 材质、进入/退出动效、按压反馈全部来自同一实现，不复制参数或魔数。
    // 图层的锚点为输入框下沿：宿主布局会用 anchor.top - overlap 定位，故留出 overlap 的余量。
    if (glassActive && anchorBounds != null && anchorBounds.height > 0f && appGlassMenuAvailable()) {
        val density = LocalDensity.current
        val gapPx = with(density) { 12.dp.toPx() }
        val belowInput = Rect(
            left = anchorBounds.left,
            top = anchorBounds.bottom + gapPx,
            right = anchorBounds.right,
            bottom = anchorBounds.bottom + gapPx,
        )
        val fieldWidth = with(density) { anchorBounds.width.toDp() }
        val menuPolicy = resolveSearchSuggestionMenuPolicy()
        val takenOver = AppGlassMenu(
            expanded = true,
            onDismissRequest = onDismiss,
            anchorBounds = belowInput,
            placement = AppGlassMenuPlacement.ANCHOR_END,
            minWidth = fieldWidth,
            maxWidth = fieldWidth,
            maxHeight = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 0.62f).dp,
            scrollState = scrollState,
            fillContentWidth = menuPolicy.fillContentWidth,
            showScrollbar = menuPolicy.showScrollbar,
            showScrollHint = menuPolicy.showScrollHint,
            fitWholeItems = menuPolicy.fitWholeItems,
            requestKeyboardFocus = false,
            content = {
                ProvideAppGlassPopupContentColors(surfaceColor) {
                    SearchSuggestionList(
                        suggestions = suggestions,
                        onSuggestionClick = handleSuggestionClick,
                        onFillQuery = onFillQuery,
                        onUpDirectClick = onUpDirectClick,
                        onPgcDirectClick = onPgcDirectClick,
                        modifier = Modifier.padding(vertical = 8.dp),
                        dividerColor = outline,
                    )
                }
            },
        )
        if (takenOver) return
    }

    // 兜底：玻璃关闭、backdrop 未就绪或同窗宿主不可用时，保持原有内联外壳，
    // 玻璃关闭时仍是原来的实色 AppSurface，确保零回归。
    val suggestionShape = AppShapes.container(ContainerLevel.Card).withGlassCorners(glassActive)
    AppSurface(
        modifier = modifier.then(
            if (glassActive && resolvedBackdrop != null) {
                Modifier.appGlassDrawerSurface(
                    backdrop = resolvedBackdrop,
                    shape = suggestionShape,
                    darkTheme = darkTheme,
                    tuning = resolvedTuning,
                    forceLowBlurBudget = false,
                )
            } else {
                Modifier
            }
        ),
        shape = suggestionShape,
        tonalElevation = if (glassActive) 0.dp else 8.dp,
        shadowElevation = if (glassActive) 0.dp else 10.dp,
        color = if (glassActive) Color.Transparent else AppSurfaceTokens.surface(),
    ) {
        val content: @Composable () -> Unit = {
            // 非玻璃兜底：顶部搜索变紧凑卡后，联想条目多时会溢出屏幕，
            // 因此给内容加上与锚定玻璃路径一致的 0.62 屏幕高度上限并支持垂直滚动。
            val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.62f).dp
            Box(
                modifier = Modifier
                    .heightIn(max = maxHeight)
                    .verticalScroll(scrollState)
            ) {
                SearchSuggestionList(
                    suggestions = suggestions,
                    onSuggestionClick = handleSuggestionClick,
                    onFillQuery = onFillQuery,
                    onUpDirectClick = onUpDirectClick,
                    onPgcDirectClick = onPgcDirectClick,
                    modifier = Modifier.padding(vertical = 8.dp),
                    dividerColor = outline,
                )
            }
        }
        if (glassActive) {
            ProvideAppGlassPopupContentColors(surfaceColor) { content() }
        } else {
            content()
        }
    }
}

/** 联想条目列表由搜索页下拉框与底栏搜索面板共用，保证富文本高亮、直达卡与分割线一致。 */
@Composable
internal fun SearchSuggestionList(
    suggestions: List<SearchSuggestionUiModel>,
    onSuggestionClick: (SearchSuggestionUiModel) -> Unit,
    modifier: Modifier = Modifier,
    dividerColor: Color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
    onFillQuery: ((String) -> Unit)? = null,
    onUpDirectClick: ((SearchSuggestionUiModel) -> Unit)? = null,
    onPgcDirectClick: ((SearchSuggestionUiModel) -> Unit)? = null,
) {
    if (suggestions.isEmpty()) return
    // 同窗宿主会把正文先按 intrinsic 宽度测量；fillMaxWidth 让分隔线与条目通到弹窗右边缘。
    Column(modifier = modifier.fillMaxWidth()) {
        suggestions.forEachIndexed { index, suggestion ->
            when (suggestion.kind) {
                SearchSuggestionKind.UP_DIRECT -> UpDirectSuggestionRow(
                    item = suggestion,
                    onClick = {
                        onUpDirectClick?.invoke(suggestion) ?: onSuggestionClick(suggestion)
                    },
                )
                SearchSuggestionKind.PGC_DIRECT -> PgcDirectSuggestionRow(
                    item = suggestion,
                    onClick = {
                        onPgcDirectClick?.invoke(suggestion) ?: onSuggestionClick(suggestion)
                    },
                )
                SearchSuggestionKind.KEYWORD -> KeywordSuggestionRow(
                    item = suggestion,
                    onClick = { onSuggestionClick(suggestion) },
                    onFillClick = onFillQuery?.let { fill -> { fill(suggestion.keyword) } },
                )
                SearchSuggestionKind.FOLLOWED_UP -> {
                    // 同窗玻璃菜单内由宿主负责命中项按压、滑选和点击分发；
                    // 普通内联列表（含底栏搜索面板的 Dialog）仍使用原有点击修饰。
                    val clickModifier = if (LocalAppGlassMenuScope.current != null) {
                        Modifier.glassMenuItem(
                            enabled = true,
                            dismissOnClick = true,
                            onClick = { onSuggestionClick(suggestion) },
                        )
                    } else {
                        Modifier.appActionClickable { onSuggestionClick(suggestion) }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(clickModifier)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // 关注 UP 用圆形头像，点击后由导航层直接页内筛选，不需要再输入一次。
                        if (suggestion.avatarUrl.isNullOrBlank()) {
                            AppIcon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = AppContentColors.secondaryText().copy(alpha = 0.7f),
                                modifier = Modifier.size(28.dp)
                            )
                        } else {
                            PageAwareAsyncImage(
                                model = suggestion.avatarUrl,
                                contentDescription = null,
                                modifier = Modifier.size(28.dp).clip(CircleShape),
                            )
                        }
                        Spacer(modifier = Modifier.width(AppSpacingTokens.Medium))
                        AppText(
                            text = androidx.compose.ui.text.AnnotatedString(suggestion.keyword),
                            color = AppContentColors.primaryText(),
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            if (index != suggestions.lastIndex) {
                AppHorizontalDivider(
                    modifier = Modifier.padding(start = 46.dp),
                    color = dividerColor
                )
            }
        }
    }
}

@Composable
private fun SearchKeywordSection(
    title: String,
    items: List<SearchKeywordUiModel>,
    columns: Int,
    enabled: Boolean,
    showTrendingAction: Boolean,
    onRefresh: () -> Unit,
    onKeywordClick: (String) -> Unit,
    error: String? = null,
    isRefreshing: Boolean = false,
    onToggleEnabled: (() -> Unit)? = null,
    onOpenTrending: (() -> Unit)? = null
) {
    val useOriginalDiscoverStyle = shouldUseOriginalSearchDiscoverStyle(showTrendingAction)
    val safeColumns = resolveSearchKeywordSectionColumns(columns, showTrendingAction)
    Column {
        SearchKeywordSectionHeader(
            title = title,
            enabled = enabled,
            showTrendingAction = showTrendingAction,
            onToggleEnabled = onToggleEnabled,
            onOpenTrending = onOpenTrending,
            onRefresh = onRefresh,
            modifier = if (showTrendingAction) Modifier.padding(top = AppSpacingTokens.ExtraSmall) else Modifier,
        )
        val sectionMode = resolveSearchLandingSectionMode(
            enabled = enabled,
            itemCount = items.size,
            isRefreshing = isRefreshing,
            error = error
        )
        when (sectionMode) {
            SearchLandingSectionMode.CONTENT -> {
                val rows = remember(items, safeColumns) { items.chunked(safeColumns) }
                Spacer(modifier = Modifier.height(AppSpacingTokens.ExtraSmall))
                Column(
                    verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.ExtraSmall)
                ) {
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small)
                        ) {
                            rowItems.forEach { item ->
                                if (useOriginalDiscoverStyle) {
                                    SearchDiscoverOriginalCell(
                                        item = item,
                                        modifier = Modifier.weight(1f),
                                        onClick = { onKeywordClick(item.keyword) }
                                    )
                                } else {
                                    SearchKeywordCell(
                                        item = item,
                                        modifier = Modifier.weight(1f),
                                        onClick = { onKeywordClick(item.keyword) }
                                    )
                                }
                            }
                            repeat(safeColumns - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
                if (error != null) {
                    SearchInlineMessage(
                        title = stringResource(R.string.w8h_search_refresh_failed),
                        message = error,
                        actionLabel = stringResource(R.string.w8h_retry),
                        onAction = onRefresh
                    )
                }
            }
            SearchLandingSectionMode.LOADING -> {
                SearchInlineMessage(title = stringResource(R.string.w8h_loading))
            }
            SearchLandingSectionMode.ERROR -> {
                SearchInlineMessage(
                    title = stringResource(com.android.purebilibili.R.string.w8s_load_failed),
                    message = error,
                    actionLabel = stringResource(R.string.w8h_retry),
                    onAction = onRefresh
                )
            }
            SearchLandingSectionMode.EMPTY -> {
                SearchInlineMessage(
                    title = stringResource(com.android.purebilibili.R.string.w8s_empty_content),
                    message = stringResource(R.string.w8h_search_empty_hint),
                    actionLabel = stringResource(R.string.w8h_refresh),
                    onAction = onRefresh
                )
            }
            SearchLandingSectionMode.HIDDEN -> {
                Spacer(modifier = Modifier.height(12.dp))
                AppText(
                    text = stringResource(R.string.w8h_search_hidden_section_format, title),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppContentColors.secondaryText()
                )
            }
        }
    }
}

@Composable
private fun SearchInlineMessage(
    title: String,
    message: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        AppText(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = AppContentColors.secondaryText()
        )
        if (!message.isNullOrBlank()) {
            AppText(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = AppContentColors.secondaryText()
            )
        }
        if (actionLabel != null && onAction != null) {
            AppTextButton(onClick = onAction) {
                AppText(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun SearchKeywordSectionHeader(
    title: String,
    enabled: Boolean,
    showTrendingAction: Boolean,
    onRefresh: () -> Unit,
    onToggleEnabled: (() -> Unit)?,
    onOpenTrending: (() -> Unit)?,
    modifier: Modifier = Modifier,
) = NavigationControlMotionGroup {
    val actionColor = AppContentColors.secondaryText()
    val refreshLabel = stringResource(R.string.common_refresh)
    val iconActionSize = if (com.android.purebilibili.core.ui.isMiuixNonGlassEnabled()) {
        top.yukonga.miuix.kmp.basic.IconButtonDefaults.MinHeight
    } else 48.dp
    val openTrending = onOpenTrending.takeIf { showTrendingAction && enabled }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val useCompactActions = shouldUseCompactSearchSectionActions(
            widthDp = maxWidth.value.toInt(),
            fontScale = LocalDensity.current.fontScale,
        )
        val trending = openTrending?.let { open ->
            val shape = if (useCompactActions) CircleShape else ButtonDefaults.textShape
            rememberSystemWindowNavigationControl(BiliPaiNavKey.SearchTrending, shape, open)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Medium),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppText(
                    text = title,
                    modifier = Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!useCompactActions && trending != null) {
                    SearchKeywordHeaderTextAction(
                        text = stringResource(R.string.w8h_search_full_ranking),
                        icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        onClick = trending.onClick,
                        modifier = trending.modifier,
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.ExtraSmall),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (useCompactActions && trending != null) {
                    AppIconButton(onClick = trending.onClick, modifier = Modifier.size(iconActionSize).then(trending.modifier)) {
                        AppIcon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.w8h_search_full_ranking),
                            tint = actionColor,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                if (enabled) {
                    val refreshMotion = if (trending != null) rememberSystemWindowControlNeighborModifier() else Modifier
                    if (useCompactActions) {
                        AppIconButton(onClick = onRefresh, modifier = Modifier.size(iconActionSize).then(refreshMotion)) {
                            AppIcon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = refreshLabel,
                                tint = actionColor,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else {
                        SearchKeywordHeaderTextAction(
                            text = refreshLabel,
                            icon = Icons.Rounded.Refresh,
                            iconAtStart = true,
                            onClick = onRefresh,
                            modifier = refreshMotion,
                        )
                    }
                }
                val showVisibilityToggle = shouldShowSearchKeywordSectionVisibilityToggle(
                    hasToggleHandler = onToggleEnabled != null,
                )
                if (showVisibilityToggle && onToggleEnabled != null) {
                    val toggleMotion = if (trending != null) rememberSystemWindowControlNeighborModifier() else Modifier
                    AppIconButton(onClick = onToggleEnabled, modifier = Modifier.size(iconActionSize).then(toggleMotion)) {
                        AppIcon(
                            imageVector = if (enabled) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = stringResource(if (enabled) R.string.w8h_search_hide_btn else R.string.w8h_search_show_btn) + title,
                            tint = actionColor,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchKeywordHeaderTextAction(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconAtStart: Boolean = false,
) {
    AppTextButton(
        onClick = onClick,
        modifier = modifier,
        colors = ButtonDefaults.textButtonColors(
            containerColor = Color.Transparent,
            contentColor = AppContentColors.secondaryText(),
        ),
        contentPadding = PaddingValues(horizontal = AppSpacingTokens.ExtraSmall),
    ) {
        if (iconAtStart) {
            AppIcon(imageVector = icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(AppSpacingTokens.ExtraSmall))
        }
        AppText(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
        )
        if (!iconAtStart) {
            Spacer(Modifier.width(AppSpacingTokens.Micro))
            AppIcon(imageVector = icon, contentDescription = null, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun SearchDiscoverOriginalCell(
    item: SearchKeywordUiModel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val displaySubtitle = remember(item.subtitle) {
        resolveSearchDiscoverOriginalSubtitle(item.subtitle)
    }
    val colors = resolveSearchDiscoverOriginalCellColors(MaterialTheme.colorScheme)
    AppSurface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = AppShapes.container(ContainerLevel.Field),
        color = colors.containerColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = AppSpacingTokens.Small, vertical = AppSpacingTokens.ExtraSmall)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppText(
                    text = item.title,
                    modifier = Modifier.weight(1f, fill = false),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Medium,
                        color = colors.titleColor
                    )
                )
                when {
                    item.iconUrl != null -> {
                        Spacer(modifier = Modifier.width(AppSpacingTokens.ExtraSmall))
                        PageAwareAsyncImage(
                            model = item.iconUrl,
                            contentDescription = null,
                            modifier = Modifier.size(width = 20.dp, height = 15.dp)
                        )
                    }
                    item.showLiveBadge -> {
                        Spacer(modifier = Modifier.width(AppSpacingTokens.ExtraSmall))
                        SearchKeywordBadge(
                            text = stringResource(R.string.w8h_live_streaming_badge),
                            containerColor = AppContentColors.error(),
                            contentColor = MaterialTheme.colorScheme.onError
                        )
                    }
                }
            }
            if (item.iconUrl == null && !item.showLiveBadge && !displaySubtitle.isNullOrBlank()) {
                AppText(
                    text = displaySubtitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = colors.subtitleColor
                    )
                )
            }
        }
    }
}

@Composable
private fun SearchKeywordCell(
    item: SearchKeywordUiModel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasTrailing = item.iconUrl != null || item.showLiveBadge || !item.subtitle.isNullOrBlank()
    Row(
        modifier = modifier
            .appActionClickable(onClick = onClick)
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppText(
            text = item.title,
            modifier = Modifier.weight(1f, fill = false),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium
        )
        if (hasTrailing) {
            Spacer(modifier = Modifier.width(3.dp))
            when {
                item.iconUrl != null -> PageAwareAsyncImage(
                    model = item.iconUrl,
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                    modifier = Modifier.height(14.dp).widthIn(max = 20.dp)
                )
                item.showLiveBadge -> SearchKeywordBadge(
                    text = stringResource(R.string.w8h_live_streaming_badge),
                    containerColor = AppContentColors.error(),
                    contentColor = MaterialTheme.colorScheme.onError
                )
                !item.subtitle.isNullOrBlank() -> AppText(
                    text = item.subtitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.outline,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
internal fun SearchKeywordBadge(
    text: String,
    containerColor: Color,
    contentColor: Color
) {
    Box(
        modifier = Modifier
            .background(
                color = containerColor,
                shape = AppShapes.container(ContainerLevel.Tag)
            )
            .padding(horizontal = 5.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center
    ) {
        AppText(
            text = text,
            color = contentColor,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
private val SEARCH_HISTORY_ROW_HEIGHT = 44.dp

@Composable
private fun SearchHistoryHeader(
    hasHistory: Boolean,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    recordSearchHistory: Boolean,
    globalPrivacyMode: Boolean,
    onToggleHistoryRecording: () -> Unit,
    onTransfer: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val expandArrowRotation by animateFloatAsState(
        targetValue = if (expanded) 0f else 180f,
        animationSpec = com.android.purebilibili.core.ui.motion.AppMotionTokens.standardSpec(),
        label = "searchHistoryExpandArrow",
    )
    Column(modifier) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            val recording = shouldRecordSearchHistory(recordSearchHistory, globalPrivacyMode)
            val recordingColor = when {
                globalPrivacyMode -> AppContentColors.secondaryText().copy(alpha = 0.5f)
                recording -> AppContentColors.primaryText()
                else -> AppContentColors.secondaryText().copy(alpha = 0.65f)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppText(
                    text = stringResource(R.string.w8h_search_history_title),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold
                    )
                )
                AppIconButton(
                    onClick = onToggleHistoryRecording,
                    enabled = !globalPrivacyMode,
                    modifier = Modifier.size(width = 40.dp, height = 48.dp),
                ) {
                    AppIcon(
                        imageVector = rememberAppHistoryIcon(),
                        contentDescription = stringResource(
                            if (recording) R.string.w8h_search_history_off_desc
                            else R.string.w8h_search_history_on_desc
                        ),
                        modifier = Modifier
                            .size(20.dp)
                            .offset(x = 3.dp),
                        tint = recordingColor,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(width = 40.dp, height = 48.dp)
                        .appActionClickable(role = Role.Button, onClick = onTransfer),
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(
                        imageVector = rememberPlatformIcon(Icons.Outlined.SwapVert),
                        contentDescription = stringResource(R.string.search_history_transfer),
                        modifier = Modifier
                            .size(16.dp)
                            .offset(x = (-9).dp),
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.ExtraSmall),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                if (hasHistory) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = AppChromeSizeTokens.MinimumTouchTarget)
                            .appActionClickable(role = Role.Button, onClick = onClear)
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppIcon(
                            imageVector = rememberPlatformIcon(Icons.Outlined.ClearAll),
                            contentDescription = stringResource(R.string.w8h_clear),
                            modifier = Modifier.size(18.dp),
                            tint = AppContentColors.primaryText(),
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        AppText(
                            text = stringResource(R.string.w8h_clear),
                            style = MaterialTheme.typography.labelLarge,
                            color = AppContentColors.primaryText(),
                        )
                    }
                }
                if (hasHistory) {
                    AppIconButton(onClick = onToggleExpanded) {
                        AppIcon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = stringResource(if (expanded) R.string.w8h_search_history_collapse else R.string.w8h_search_history_expand),
                            modifier = Modifier
                                .size(20.dp)
                                .graphicsLayer { rotationZ = expandArrowRotation },
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(AppSpacingTokens.ExtraSmall))
        if (!hasHistory) {
            AppText(
                text = stringResource(if (recordSearchHistory && !globalPrivacyMode) R.string.w8h_search_history_empty else R.string.w8h_search_history_incognito_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = AppContentColors.secondaryText(),
            )
        }
    }
}

@Composable
private fun SearchHistoryRow(
    rowItems: List<SearchHistory>,
    columns: Int,
    onItemClick: (String) -> Unit,
    onDelete: (SearchHistory) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small)
    ) {
        rowItems.forEach { history ->
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(AppShapes.container(ContainerLevel.Chip))
                    .appActionClickable { onItemClick(history.keyword) }
                    .heightIn(min = 44.dp)
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppText(
                    text = history.keyword,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = AppContentColors.primaryText(),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(AppShapes.container(ContainerLevel.Chip))
                        .appActionClickable { onDelete(history) },
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.w8h_delete),
                        tint = AppContentColors.secondaryText().copy(0.5f),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
        repeat(columns - rowItems.size) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun rememberSuggestionAnnotatedText(
    richText: String,
    fallback: String
): AnnotatedString {
    val highlightColor = AppContentColors.accent()
    return remember(richText, fallback, highlightColor) {
        buildSuggestionAnnotatedString(
            richText = richText,
            fallback = fallback,
            highlightColor = highlightColor
        )
    }
}

internal fun buildSuggestionAnnotatedString(
    richText: String,
    fallback: String,
    highlightColor: Color
): AnnotatedString {
    val source = richText.ifBlank { fallback }
    val normalized = source
        .replace("<suggest_high_light>", SEARCH_HIGHLIGHT_START_TOKEN)
        .replace("</suggest_high_light>", SEARCH_HIGHLIGHT_END_TOKEN)
        .replace(Regex("<em[^>]*>"), SEARCH_HIGHLIGHT_START_TOKEN)
        .replace("</em>", SEARCH_HIGHLIGHT_END_TOKEN)
        .replace(Regex("<.*?>"), "")

    if (!normalized.contains(SEARCH_HIGHLIGHT_START_TOKEN)) {
        return AnnotatedString(normalized.ifBlank { fallback })
    }

    val builder = AnnotatedString.Builder()
    var remaining = normalized
    while (remaining.isNotEmpty()) {
        val start = remaining.indexOf(SEARCH_HIGHLIGHT_START_TOKEN)
        if (start < 0) {
            builder.append(remaining)
            break
        }
        if (start > 0) {
            builder.append(remaining.substring(0, start))
        }
        val contentStart = start + SEARCH_HIGHLIGHT_START_TOKEN.length
        val end = remaining.indexOf(SEARCH_HIGHLIGHT_END_TOKEN, startIndex = contentStart)
        if (end < 0) {
            builder.append(remaining.substring(contentStart))
            break
        }
        val highlightText = remaining.substring(contentStart, end)
        builder.pushStyle(SpanStyle(color = highlightColor, fontWeight = FontWeight.SemiBold))
        builder.append(highlightText)
        builder.pop()
        remaining = remaining.substring(end + SEARCH_HIGHLIGHT_END_TOKEN.length)
    }
    return builder.toAnnotatedString()
}
