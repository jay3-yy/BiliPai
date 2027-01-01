// 文件路径: feature/search/SearchScreen.kt
package com.android.purebilibili.feature.search

import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.navigation.isTabSelectionInProgress
import com.android.purebilibili.navigation.tabSelectedPage
import com.android.purebilibili.navigation.tabIndicatorPosition
import com.android.purebilibili.feature.home.effectiveGridColumnCountForWindow
import com.android.purebilibili.feature.home.effectiveGridColumnCountCompact
import com.android.purebilibili.core.ui.common.HOME_PAGER_HORIZONTAL_LOCK_SLOP_MULTIPLIER
import com.android.purebilibili.core.ui.common.verticalPriorityHorizontalPagerSwipe
import com.android.purebilibili.navigation3.pageFreeDragNestedScroll
import com.android.purebilibili.core.ui.components.resolveAppCountedTabLabel
import com.android.purebilibili.core.ui.components.appCountedTabOption
import com.android.purebilibili.core.ui.adaptive.adaptiveCardHoverEffect
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.rememberBottomBarScrollHideConnection
import com.android.purebilibili.feature.home.LocalHomeFeedScrollInProgress
import com.android.purebilibili.feature.home.LocalHomeScrollOffset

import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import com.android.purebilibili.core.util.HtmlEntityUtils
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.components.rememberVideoListLayoutControl
import coil3.request.crossfade
import com.android.purebilibili.core.ui.components.AppAssistChip
import com.android.purebilibili.core.ui.components.AppLiquidGlassBackToTopButton
import com.android.purebilibili.core.ui.components.AppCheckbox
import com.android.purebilibili.core.ui.components.AppDropdownMenu
import com.android.purebilibili.core.ui.components.AppDropdownMenuItem
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppInputChip
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.KeepScrollableTabSelectionVisible
import com.android.purebilibili.core.ui.components.liquidDockScrollViewport
import com.android.purebilibili.navigation.animatePagerSelection
import com.android.purebilibili.core.util.BilibiliNavigationTarget
import com.android.purebilibili.data.model.response.MatchContestInfo
import com.android.purebilibili.data.model.response.MatchContestTeam
import com.android.purebilibili.data.model.response.resolveMatchContestLogoUrl
import com.android.purebilibili.navigation.SearchSubmitAction
import com.android.purebilibili.navigation.resolveSearchSubmitAction
import com.android.purebilibili.core.store.CommonListHeaderCollapseMode
import com.android.purebilibili.feature.list.resolveCommonListHeaderOffsetAfterContentScroll
import com.android.purebilibili.feature.list.resolveCommonListHeaderOffsetForSettledContent

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.android.purebilibili.core.ui.components.appActionClickable
import com.android.purebilibili.core.ui.components.AppHorizontalPager as HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
//  Material Icons
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.animation.core.animate
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.Job
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.activity.compose.BackHandler
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppScaffold
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.ui.components.AppTabRowIndicatorPresentation
import com.android.purebilibili.core.theme.resolveAccessibleContainerColors
import com.android.purebilibili.core.ui.AppChromeSizeTokens
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.rememberContentCardSurfaceSpec
import com.android.purebilibili.feature.home.components.BottomBarLiquidSegmentedControl
import com.android.purebilibili.feature.home.components.resolveHomeTopSearchContainerShape
import com.android.purebilibili.feature.home.components.BiliPaiImmersiveTopBar
import com.android.purebilibili.feature.home.components.shouldUseBiliPaiProgressiveTopBlur
import com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced
import top.yukonga.miuix.kmp.blur.Backdrop as MiuixBackdrop
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt
import com.android.purebilibili.core.ui.LocalGlobalWallpaperBackdropVisible
import com.android.purebilibili.core.ui.videoCardTitleMaxLines
import com.android.purebilibili.feature.home.components.cards.HorizontalVideoCardFrame
import com.android.purebilibili.feature.home.components.cards.wallpaperCardBlurSample
import com.android.purebilibili.core.ui.videoCardTitleOverflow
import com.android.purebilibili.core.ui.OfficialVerifyAvatarBadge
import com.android.purebilibili.core.ui.UserAvatarCornerMarkBadge
import com.android.purebilibili.core.ui.resolveUserAvatarCornerMark
import com.android.purebilibili.core.ui.globalWallpaperAwareBackground
import com.android.purebilibili.core.ui.resolveGlobalWallpaperProtectiveColor
import com.android.purebilibili.core.ui.resolveBottomSafeAreaPadding
import com.android.purebilibili.core.ui.AppTopChromePolicy
import com.android.purebilibili.core.ui.AppTopTabPresentation
import com.android.purebilibili.core.ui.rememberAppTopChromePolicy
import com.android.purebilibili.core.ui.rememberAppChromeLiquidGlassEnabled
import com.android.purebilibili.core.ui.rememberAppSemanticVisualPolicy
import com.android.purebilibili.core.ui.rememberBackToTopButtonEnabled
import com.android.purebilibili.core.ui.rememberAppChevronDownIcon
import com.android.purebilibili.core.ui.rememberAppClearIcon
import com.android.purebilibili.core.ui.resolveOfficialVerifyBadge
import com.android.purebilibili.core.ui.components.UserLevelBadge
import com.android.purebilibili.core.ui.components.UpBadgeName
import com.android.purebilibili.feature.home.components.cards.VideoCardCoverDurationText
import com.android.purebilibili.feature.home.components.cards.HorizontalVideoStatRow
import com.android.purebilibili.feature.home.resolveHomeFeedCardLayout
import com.android.purebilibili.feature.home.resolveReturnAnimationSuppressionDurationMs
import com.android.purebilibili.core.store.HomeDurationStyle
import com.android.purebilibili.core.store.HomeFeedCardStyle
import com.android.purebilibili.core.store.HomeSettings
import com.android.purebilibili.core.store.DEFAULT_CARD_TRANSITION_ENABLED
import com.android.purebilibili.core.store.SettingsManager  //  读取动画设置
import com.android.purebilibili.data.repository.SearchOrder
import com.android.purebilibili.data.repository.SearchDuration
import com.android.purebilibili.data.repository.SearchLiveOrder
import com.android.purebilibili.data.repository.SearchOrderSort
import com.android.purebilibili.data.repository.SearchArticleCategory
import com.android.purebilibili.data.repository.SearchPhotoCategory
import com.android.purebilibili.data.repository.SearchUpOrder
import com.android.purebilibili.data.repository.SearchUserType
import com.android.purebilibili.data.repository.resolveSearchDurationFilterLabel
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.util.animateScrollToTop
import com.android.purebilibili.core.util.shouldShowScrollToTop
import com.android.purebilibili.core.ui.adaptive.resolveDeviceUiProfile
import com.android.purebilibili.core.ui.adaptive.resolveEffectiveMotionTier
import coil3.request.ImageRequest
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.android.purebilibili.core.util.responsiveContentWidth
import com.android.purebilibili.core.ui.blur.rememberRecoverableHazeState
import com.android.purebilibili.core.ui.blur.recoverableBlurEnabled
import com.android.purebilibili.core.ui.blur.shouldAllowRenderEffectBackedHazeEffect
import com.android.purebilibili.core.ui.blur.hazeSourceCompat
import com.android.purebilibili.core.ui.blur.unifiedBlur
import com.android.purebilibili.core.ui.motion.continuityTween
import com.android.purebilibili.core.util.LocalWindowSizeClass
import com.android.purebilibili.data.model.response.HotItem
import com.android.purebilibili.data.model.response.SearchArticleItem
import com.android.purebilibili.data.model.response.SearchLiveUserItem
import com.android.purebilibili.data.model.response.SearchPhotoItem
import com.android.purebilibili.data.model.response.SearchType
import com.android.purebilibili.data.model.response.SearchTopicItem
import com.android.purebilibili.navigation3.BiliPaiNavKey
import com.android.purebilibili.navigation3.rememberSystemWindowNavigationControl
import kotlinx.coroutines.launch

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import com.android.purebilibili.core.util.localizedString

private val SearchVideoCardBottomScrimBrush = Brush.verticalGradient(
    colors = listOf(
        Color.Transparent,
        Color.Black.copy(alpha = 0.6f),
    )
)

internal fun shouldShowSearchHotSection(
    hotItemCount: Int,
    hotSearchEnabled: Boolean
): Boolean = hotSearchEnabled && hotItemCount > 0

internal fun shouldShowSearchHotHeader(
    hotItemCount: Int,
    hotSearchEnabled: Boolean
): Boolean = hotItemCount > 0

internal data class SearchTopBarLayoutSpec(
    val showInlineHotToggle: Boolean,
    val placeholderMaxLines: Int
)

internal fun resolveSearchTopBarLayoutSpec(): SearchTopBarLayoutSpec {
    return SearchTopBarLayoutSpec(
        showInlineHotToggle = false,
        placeholderMaxLines = 1
    )
}

internal const val SEARCH_INPUT_LINE_HEIGHT_SP = 20

/** Total vertical padding around the search controls. */
internal const val SEARCH_TOP_BAR_VERTICAL_PADDING_DP = 4

internal fun resolveSearchTopBarVerticalPaddingDp(liquidGlassEnabled: Boolean, showResults: Boolean): Int =
    SEARCH_TOP_BAR_VERTICAL_PADDING_DP

internal fun resolveSearchTopBarRowMinHeightDp(
    inputHeightDp: Int,
    verticalPaddingDp: Int = SEARCH_TOP_BAR_VERTICAL_PADDING_DP
): Int = maxOf(48, inputHeightDp) + verticalPaddingDp

internal fun resolveSearchInputHeightDp(
    minHeightDp: Int,
    lineHeightDp: Float,
    fontSizeDp: Float,
): Int = maxOf(minHeightDp, ceil(maxOf(lineHeightDp, fontSizeDp) + 8f).toInt())

@Composable
internal fun searchInputTextStyle(): androidx.compose.ui.text.TextStyle =
    if (LocalAppUiStyle.current == AppUiStyle.MIUIX) {
        top.yukonga.miuix.kmp.theme.MiuixTheme.textStyles.main
    } else {
        MaterialTheme.typography.bodyLarge
    }

@Composable
internal fun rememberSearchInputHeightDp(minHeightDp: Int): Int {
    val density = LocalDensity.current
    val fontSize = searchInputTextStyle().fontSize
    // Miuix 下无论液态玻璃是否开启，统一使用同一输入框高度，避免切换材质导致顶栏跳变。
    val nativeMinimum = if (LocalAppUiStyle.current == AppUiStyle.MIUIX) {
        top.yukonga.miuix.kmp.basic.SearchBarDefaults.InputFieldMinHeight.value.toInt()
    } else minHeightDp
    val minimum = maxOf(minHeightDp, nativeMinimum)
    return remember(minimum, density, fontSize) {
        with(density) {
            resolveSearchInputHeightDp(
                minHeightDp = minimum,
                lineHeightDp = SEARCH_INPUT_LINE_HEIGHT_SP.sp.toDp().value,
                fontSizeDp = fontSize.toDp().value,
            )
        }
    }
}

internal fun shouldOmitSearchInputLeadingIcon(
    tabPresentation: AppTopTabPresentation,
): Boolean = tabPresentation == AppTopTabPresentation.MATERIAL_UNDERLINE

internal fun resolveSearchTopBarHeaderColor(
    surfaceColor: Color,
    backgroundAlpha: Float,
    globalWallpaperVisible: Boolean,
    useHeaderBlur: Boolean
): Color {
    return if (globalWallpaperVisible) {
        resolveGlobalWallpaperProtectiveColor(surfaceColor)
    } else if (useHeaderBlur) {
        Color.Transparent
    } else {
        surfaceColor.copy(alpha = backgroundAlpha)
    }
}

internal fun shouldUseSearchTopBarHeaderBlur(
    headerBlurRequested: Boolean,
    hazeSourceEnabled: Boolean,
    globalWallpaperVisible: Boolean
): Boolean = headerBlurRequested && hazeSourceEnabled && !globalWallpaperVisible

internal fun shouldUseSearchSolidTopChrome(
    headerBlurRequested: Boolean,
    progressiveBlurRequested: Boolean,
): Boolean = !headerBlurRequested && !progressiveBlurRequested

/** Search chrome sizes and semantic shape levels for actions and content surfaces. */
/** Shared alignment and spacing for the search field, type tabs and order rail. */
internal data class SearchComponentSpacingSpec(
    val horizontalPaddingDp: Int,
    val resultRailHorizontalPaddingDp: Int,
    val rowVerticalPaddingDp: Int,
    val actionGapDp: Int,
)

internal fun resolveSearchComponentSpacingSpec(uiStyle: AppUiStyle): SearchComponentSpacingSpec =
    when (uiStyle) {
        AppUiStyle.MATERIAL3 -> SearchComponentSpacingSpec(16, 8, 0, 12)
        AppUiStyle.MIUIX -> SearchComponentSpacingSpec(12, 8, 0, 8)
    }

internal data class SearchChromeVisualSpec(
    val inputHeightDp: Int,
    /** Search-action hit target beside the field, using the same capsule curvature. */
    val actionShapeLevel: ContainerLevel,
    val useFilledSearchAction: Boolean,
    /** Suggestion / history / discover surface cards. */
    val suggestionShapeLevel: ContainerLevel,
    val clearActionSizeDp: Int,
    val submitActionSizeDp: Int,
    val actionIconSizeDp: Int,
    val horizontalGapDp: Int,
    val inputHorizontalPaddingDp: Int,
    val chipHeightDp: Int,
    val compactChipHeightDp: Int,
    val chipShapeLevel: ContainerLevel,
    val chipHorizontalPaddingDp: Int
)

internal fun resolveSearchInputShape(
    chromePolicy: AppTopChromePolicy,
): androidx.compose.ui.graphics.Shape = resolveHomeTopSearchContainerShape(chromePolicy)

internal fun resolveSearchChromeVisualSpec(
    chromePolicy: AppTopChromePolicy,
): SearchChromeVisualSpec {
    val compactChrome = chromePolicy.compactChromeSpec
    return SearchChromeVisualSpec(
        inputHeightDp = minOf(compactChrome.primaryHeightDp, 40),
        actionShapeLevel = ContainerLevel.Pill,
        useFilledSearchAction = chromePolicy.tabPresentation != AppTopTabPresentation.MOVING_CAPSULE,
        suggestionShapeLevel = ContainerLevel.Card,
        clearActionSizeDp = minOf(compactChrome.secondaryButtonSizeDp, 40),
        submitActionSizeDp = minOf(compactChrome.secondaryButtonSizeDp, 40),
        actionIconSizeDp = minOf(compactChrome.iconSizeDp, 20),
        horizontalGapDp = compactChrome.standardGapDp,
        inputHorizontalPaddingDp = compactChrome.inputHorizontalPaddingDp,
        chipHeightDp = compactChrome.chipHeightDp,
        compactChipHeightDp = compactChrome.compactChipHeightDp,
        chipShapeLevel = ContainerLevel.Pill,
        chipHorizontalPaddingDp = compactChrome.chipHorizontalPaddingDp,
    )
}

internal data class SearchHomeContentMotionSpec(
    val fadeInDurationMillis: Int,
    val fadeOutDurationMillis: Int,
    val sizeTransformDurationMillis: Int,
    val enterFromTop: Boolean,
    val exitTowardTop: Boolean,
    val enterOffsetDp: Int,
    val exitOffsetDp: Int
)

internal fun resolveSearchHomeContentMotionSpec(
    reducedMotion: Boolean
): SearchHomeContentMotionSpec {
    return if (reducedMotion) {
        SearchHomeContentMotionSpec(
            fadeInDurationMillis = 90,
            fadeOutDurationMillis = 80,
            sizeTransformDurationMillis = 120,
            enterFromTop = true,
            exitTowardTop = true,
            enterOffsetDp = 0,
            exitOffsetDp = 0
        )
    } else {
        SearchHomeContentMotionSpec(
            fadeInDurationMillis = 320,
            fadeOutDurationMillis = 220,
            sizeTransformDurationMillis = 380,
            enterFromTop = true,
            exitTowardTop = true,
            enterOffsetDp = 18,
            exitOffsetDp = 14
        )
    }
}

internal fun shouldApplyInitialSearchKeyword(
    initialKeyword: String,
    currentQuery: String,
    showResults: Boolean
): Boolean {
    val normalizedKeyword = initialKeyword.trim()
    if (normalizedKeyword.isBlank()) return false
    return normalizedKeyword != currentQuery || !showResults
}

internal fun resolveSearchExpandedHeaderHeightPx(
    measuredTopBarHeightPx: Int,
    collapsibleHeightPx: Int,
    headerOffsetPx: Float,
    pinSearchInput: Boolean,
    collapseEnabled: Boolean,
): Int {
    if (!collapseEnabled || !pinSearchInput || collapsibleHeightPx <= 0) {
        return measuredTopBarHeightPx.coerceAtLeast(0)
    }
    val collapsedLowerHeightPx = (collapsibleHeightPx + headerOffsetPx.roundToInt())
        .coerceIn(0, collapsibleHeightPx)
    val collapsedShrinkPx = (collapsibleHeightPx - collapsedLowerHeightPx).coerceAtLeast(0)
    return (measuredTopBarHeightPx + collapsedShrinkPx).coerceAtLeast(0)
}

internal fun shouldApplySearchHeaderPreScroll(
    source: NestedScrollSource,
    isAtTop: Boolean,
): Boolean = source == NestedScrollSource.UserInput || isAtTop

internal fun SearchType.usesSearchResultGrid(): Boolean =
    this == SearchType.ALL || this == SearchType.VIDEO || this == SearchType.ARTICLE

internal fun shouldUseVerticalSearchArticleCard(gridColumns: Int): Boolean = gridColumns > 1

internal fun shouldShowSearchBackToTop(
    firstVisibleItemIndex: Int,
    firstVisibleItemScrollOffset: Int,
    offsetThresholdPx: Int = 280
): Boolean {
    return shouldShowScrollToTop(
        firstVisibleItemIndex = firstVisibleItemIndex,
        firstVisibleItemScrollOffset = firstVisibleItemScrollOffset,
        offsetThresholdPx = offsetThresholdPx,
    )
}

internal fun resolveSearchSubmitKeyword(
    query: String,
    suggestedKeyword: String
): String {
    val normalizedQuery = query.trim()
    if (normalizedQuery.isNotBlank()) return normalizedQuery
    return suggestedKeyword.trim()
}

internal enum class SearchFilterControl {
    VIDEO_ORDER,
    VIDEO_DURATION,
    VIDEO_TID,
    UP_ORDER,
    UP_ORDER_SORT,
    UP_USER_TYPE,
    LIVE_ORDER,
    ARTICLE_ORDER,
    ARTICLE_CATEGORY,
    PHOTO_ORDER,
    PHOTO_CATEGORY
}

internal val defaultSearchFilterTabOrder: List<SearchType> = listOf(
    SearchType.ALL,
    SearchType.BANGUMI,
    SearchType.MEDIA_FT,
    SearchType.LIVE,
    SearchType.UP,
    SearchType.ARTICLE
)

internal fun resolveSearchFilterTabs(
    savedOrder: List<String> = emptyList()
): List<SearchType> {
    // Match PiliPlus' active search tabs. Video results are integrated into 综合.
    val activeTypes = defaultSearchFilterTabOrder.toSet()
    val knownByValue = SearchType.entries
        .filter { it in activeTypes }
        .associateBy(SearchType::value)
    val saved = savedOrder.mapNotNull(knownByValue::get).distinct()
    // Older saved layouts may omit 综合; preserve the user's remaining active order.
    val ordered = if (SearchType.ALL in saved) saved else listOf(SearchType.ALL) + saved
    val remaining = defaultSearchFilterTabOrder.filterNot(ordered::contains)
    return ordered + remaining
}

internal fun resolveSearchDefaultPlaceholder(): String {
    return localizedString(R.string.w14_srch_placeholder, "搜索视频、番剧、影视、直播、UP主、专栏等...")
}

internal fun resolveSearchUpUserTypeFilterLabel(userType: SearchUserType): String {
    return when (userType) {
        SearchUserType.ALL -> localizedString(R.string.w14_srch_user_type, "用户类型")
        else -> userType.displayName
    }
}

internal fun resolveSearchTypeForPagerPage(
    page: Int,
    tabs: List<SearchType> = resolveSearchFilterTabs()
): SearchType {
    return tabs.getOrNull(page) ?: SearchType.ALL
}

internal fun resolveSearchPagerPageForType(
    currentType: SearchType,
    tabs: List<SearchType> = resolveSearchFilterTabs()
): Int {
    return tabs.indexOf(currentType).takeIf { it >= 0 } ?: 0
}

internal fun resolveSearchResultPageState(
    state: SearchUiState,
    searchType: SearchType
): SearchResultPageUiState {
    return if (state.searchType == searchType) {
        state.toCurrentSearchResultPage()
    } else {
        state.resultPages[searchType] ?: SearchResultPageUiState(query = state.submittedQuery)
    }
}

internal fun resolveSearchFilterControls(
    currentType: SearchType,
    currentUpOrder: SearchUpOrder
): List<SearchFilterControl> {
    return when (currentType) {
        // PiliPlus 综合页在筛选视频时切换到 video/type API。
        SearchType.ALL,
        SearchType.VIDEO -> listOf(
            SearchFilterControl.VIDEO_ORDER,
            SearchFilterControl.VIDEO_DURATION,
            SearchFilterControl.VIDEO_TID
        )
        SearchType.UP -> buildList {
            add(SearchFilterControl.UP_ORDER)
            if (currentUpOrder != SearchUpOrder.DEFAULT) {
                add(SearchFilterControl.UP_ORDER_SORT)
            }
            add(SearchFilterControl.UP_USER_TYPE)
        }
        SearchType.LIVE -> listOf(SearchFilterControl.LIVE_ORDER)
        SearchType.BANGUMI,
        SearchType.MEDIA_FT,
        SearchType.LIVE_USER -> emptyList()
        SearchType.ARTICLE -> listOf(
            SearchFilterControl.ARTICLE_ORDER,
            SearchFilterControl.ARTICLE_CATEGORY
        )
        SearchType.PHOTO -> listOf(
            SearchFilterControl.PHOTO_ORDER,
            SearchFilterControl.PHOTO_CATEGORY
        )
        SearchType.TOPIC -> emptyList()
    }
}

internal fun resolveSearchResultLazyItemKey(
    searchType: SearchType,
    index: Int,
    textKey: String = "",
    numericKey: Long = 0L,
    secondaryNumericKey: Long = 0L
): String {
    val normalizedTextKey = textKey.trim()
    return when {
        normalizedTextKey.isNotEmpty() -> "${searchType.value}:$index:text:$normalizedTextKey"
        numericKey > 0L -> "${searchType.value}:$index:id:$numericKey"
        secondaryNumericKey > 0L -> "${searchType.value}:$index:secondary:$secondaryNumericKey"
        else -> "${searchType.value}:local:$index"
    }
}

internal data class SearchHighlightedTextSegment(
    val text: String,
    val highlighted: Boolean
)

private val SEARCH_HIGHLIGHT_EM_REGEX =
    Regex("<em[^>]*>(.*?)</em>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
private val SEARCH_HTML_TAG_REGEX = Regex("<.*?>")

internal fun resolveSearchHighlightedTextSegments(rawTitle: String): List<SearchHighlightedTextSegment> {
    if (rawTitle.isBlank()) return emptyList()
    val segments = mutableListOf<SearchHighlightedTextSegment>()
    var cursor = 0
    SEARCH_HIGHLIGHT_EM_REGEX.findAll(rawTitle).forEach { match ->
        if (match.range.first > cursor) {
            val plain = decodeSearchHighlightedText(rawTitle.substring(cursor, match.range.first))
            if (plain.isNotEmpty()) {
                segments += SearchHighlightedTextSegment(plain, highlighted = false)
            }
        }
        val highlighted = decodeSearchHighlightedText(match.groupValues.getOrElse(1) { "" })
        if (highlighted.isNotEmpty()) {
            segments += SearchHighlightedTextSegment(highlighted, highlighted = true)
        }
        cursor = match.range.last + 1
    }
    if (cursor < rawTitle.length) {
        val plain = decodeSearchHighlightedText(rawTitle.substring(cursor))
        if (plain.isNotEmpty()) {
            segments += SearchHighlightedTextSegment(plain, highlighted = false)
        }
    }
    return segments
}

private fun decodeSearchHighlightedText(raw: String): String {
    return HtmlEntityUtils.unescape(raw.replace(SEARCH_HTML_TAG_REGEX, ""))
}

internal data class SearchTypeTabLayoutSpec(
    val horizontalSpacingDp: Int,
    val verticalSpacingDp: Int,
    val horizontalPaddingDp: Int,
    val minHeightDp: Int,
    val fontSizeSp: Int
)

internal fun resolveSearchTypeTabLayoutSpec(widthDp: Int): SearchTypeTabLayoutSpec {
    return if (widthDp < 400) {
        SearchTypeTabLayoutSpec(
            horizontalSpacingDp = 6,
            verticalSpacingDp = 6,
            horizontalPaddingDp = 10,
            minHeightDp = 36,
            fontSizeSp = 13
        )
    } else {
        SearchTypeTabLayoutSpec(
            horizontalSpacingDp = 8,
            verticalSpacingDp = 8,
            horizontalPaddingDp = 16,
            minHeightDp = 40,
            fontSizeSp = 14
        )
    }
}

internal enum class SearchReselectAction {
    IGNORE,
    RETURN_TO_LANDING_AND_FOCUS,
    FOCUS_LANDING_INPUT,
}

internal fun resolveSearchReselectAction(
    backEnabled: Boolean,
    searchWindowInteractive: Boolean,
    showResults: Boolean,
    searchFieldFocused: Boolean,
    searchImeVisible: Boolean,
): SearchReselectAction {
    if (!backEnabled || !searchWindowInteractive) return SearchReselectAction.IGNORE
    if (showResults) return SearchReselectAction.RETURN_TO_LANDING_AND_FOCUS
    return if (!searchFieldFocused || !searchImeVisible) {
        SearchReselectAction.FOCUS_LANDING_INPUT
    } else {
        SearchReselectAction.IGNORE
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalSharedTransitionApi::class)
@Composable
fun SearchScreen(
    viewModel: SearchViewModel = viewModel(),
    userFace: String = "",
    initialKeyword: String = "",
    onInitialKeywordConsumed: (String) -> Unit = {},
    onBack: () -> Unit,
    onOpenTrending: () -> Unit,
    onNavigateSearchTarget: (BilibiliNavigationTarget) -> Boolean,
    onOpenSearchLink: (String) -> Unit,
    onVideoClick: (String, Long, String, Boolean) -> Unit,
    onWebClick: (String, String) -> Unit,
    onUpClick: (Long) -> Unit,  //  点击UP主跳转到空间
    onBangumiClick: (Long) -> Unit, //  点击番剧/影视跳转详情
    onCheeseClick: ((Long, Long) -> Unit)? = null, // 点击课堂跳转
    onLiveClick: (Long, String, String) -> Unit, // [新增] 直播点击
    onTopicClick: (Long) -> Unit,
    onArticleClick: (Long, String) -> Unit,
    onAvatarClick: () -> Unit,
    onWatchLaterClick: (() -> Unit)? = null,
    entryMotionSource: SearchEntryMotionSource = SearchEntryMotionSource.NONE,
    entryMotionKey: Int = 0,
    onEntryMotionConsumed: (Int) -> Unit = {},
    isReturningFromVideoDetail: Boolean = false,
    isQuickReturningFromVideoDetail: Boolean = false,
    onVideoDetailReturnAnimationConsumed: () -> Unit = {},
    onUpResultClick: ((Long, String) -> Unit)? = null,
    onBangumiResultClick: ((Long, String) -> Unit)? = null,
    backEnabled: Boolean = true,
    publishBottomBarScroll: Boolean = false,
    reselectChannel: kotlinx.coroutines.channels.ReceiveChannel<Unit>? = null,
) {
    val topChromePolicy = rememberAppTopChromePolicy()
    val semanticVisualPolicy = rememberAppSemanticVisualPolicy()
    val contentCardSurfaceSpec = rememberContentCardSurfaceSpec()
    val backToTopButtonEnabled = rememberBackToTopButtonEnabled()
    val searchChromeSpec = remember(topChromePolicy) { resolveSearchChromeVisualSpec(topChromePolicy) }
    val searchState = viewModel.uiState.collectAsStateWithLifecycle()
    com.android.purebilibili.core.performance.PerformanceScreenProbe("search")
    val searchQuery = remember(searchState) { derivedStateOf { searchState.value.query } }
    val state by rememberSearchScreenState(searchState)
    // The editable draft is authoritative. VM query is only its search/suggestion projection,
    // never a value to replay into an active IME session.
    val searchInputState = androidx.compose.foundation.text.input.rememberTextFieldState(
        initialText = viewModel.uiState.value.query
    )
    val listLayout = rememberVideoListLayoutControl()
    // Entry-scoped: consuming the initial keyword or returning from a detail must not add a landing.
    val openedWithKeyword = rememberSaveable { initialKeyword.isNotBlank() }
    var consumedInitialKeyword by rememberSaveable { mutableStateOf<String?>(null) }

    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val searchWindowInteractive = backEnabled && LocalWindowInfo.current.isWindowFocused &&
        lifecycleState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
    var restoreVisibleSearchIme by rememberSaveable { mutableStateOf(false) }
    var pendingSearchImeRestore by remember { mutableStateOf(restoreVisibleSearchIme) }
    val configuration = LocalConfiguration.current
    val windowSizeClass = LocalWindowSizeClass.current
    val startupSettled by com.android.purebilibili.core.ui.animation.LocalAppNavigationEntranceReady.current
    var searchFieldFocused by remember { mutableStateOf(false) }
    // 搜索输入框的窗口坐标：联想框以它为锚点走同窗玻璃菜单宿主。
    var searchInputBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var searchQueryClearedAtElapsedMs by remember { mutableLongStateOf(-1L) }
    // Startup autofocus is one-shot; returning from results owns its explicit edit-context restore.
    var autoFocusConsumed by rememberSaveable { mutableStateOf(false) }
    var restoreLandingFocusOnBack by rememberSaveable { mutableStateOf(false) }
    var pendingLandingFocusRestore by remember { mutableStateOf(false) }
    val searchLayoutPolicy = remember(windowSizeClass.widthDp) {
        resolveSearchLayoutPolicy(
            widthDp = windowSizeClass.widthDp.value.toInt()
        )
    }

    //  自动聚焦搜索框
    val searchFocusRequester = remember { androidx.compose.ui.focus.FocusRequester() }

    // 1. 滚动状态监听 (用于列表)
    val historyListState = rememberLazyListState()
    // A new session gets new scroll state. Restoring the same entry keeps its saved position.
    val resultStateKey = remember(state.searchSessionId, state.searchType) {
        state.searchSessionId to state.searchType
    }
    val resultGridState = rememberSaveable(resultStateKey, saver = com.android.purebilibili.core.ui.CompatibleStaggeredGridStateSaver) {
        com.android.purebilibili.core.ui.createCompatibleStaggeredGridState()
    }
    val resultListState = rememberSaveable(resultStateKey, saver = LazyListState.Saver) {
        LazyListState()
    }
    val searchPageExposed = com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed.current &&
        state.showResults && !state.isSearching
    com.android.purebilibili.core.ui.transition.StaggeredGridReturnScrollAnchorEffect(
        isActive = searchPageExposed && state.searchType.usesSearchResultGrid(),
        sessionGeneration = state.searchSessionId,
        gridStateProvider = { resultGridState },
    )
    com.android.purebilibili.core.ui.transition.LazyListReturnScrollAnchorEffect(
        isActive = searchPageExposed && !state.searchType.usesSearchResultGrid(),
        sessionGeneration = state.searchSessionId,
        listStateProvider = { resultListState },
    )
    val shouldShowBackToTop by remember(
        state.showResults,
        state.isSearching,
        state.searchType,
        resultGridState,
        resultListState
    ) {
        derivedStateOf {
            state.showResults &&
                !state.isSearching &&
                if (state.searchType.usesSearchResultGrid()) {
                    shouldShowSearchBackToTop(
                        firstVisibleItemIndex = resultGridState.firstVisibleItemIndex,
                        firstVisibleItemScrollOffset = resultGridState.firstVisibleItemScrollOffset
                    )
                } else {
                    shouldShowSearchBackToTop(
                        firstVisibleItemIndex = resultListState.firstVisibleItemIndex,
                        firstVisibleItemScrollOffset = resultListState.firstVisibleItemScrollOffset
                    )
                }
        }
    }

    // ✨ Haze State
    val hazeState = rememberRecoverableHazeState()

    // 2. 顶部避让高度计算
    val density = LocalDensity.current
    val statusBarHeight = WindowInsets.statusBars
        .union(WindowInsets.displayCutout.only(WindowInsetsSides.Top))
        .getTop(density).let { with(density) { it.toDp() } }
    val inputHeightDp = rememberSearchInputHeightDp(searchChromeSpec.inputHeightDp)

    //  读取动画设置开关
    val context = LocalContext.current
    val searchHintEnabled by remember(context) {
        com.android.purebilibili.core.store.SearchHintSettingsStore.isEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    val displayedSearchHint = state.defaultSearchHint.takeIf { searchHintEnabled }.orEmpty()
    val suggestedSearchKeyword = state.defaultSearchKeyword.takeIf { searchHintEnabled }.orEmpty()
    // 「紧凑型搜索联想框」：关闭（默认）时保持全宽联想页。
    val compactSuggestionStyleEnabled by remember(context) {
        com.android.purebilibili.core.store.SearchSuggestionCompactStyleStore.isEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    val scope = rememberCoroutineScope()
    val savedSearchFilterTabOrder by remember(context) { SettingsManager.getSearchFilterTabOrder(context) }
        .collectAsStateWithLifecycle(
            initialValue = defaultSearchFilterTabOrder.map { it.value }
        )
    val searchTabs = remember(savedSearchFilterTabOrder) {
        resolveSearchFilterTabs(savedSearchFilterTabOrder)
    }
    val searchPagerState = rememberPagerState(
        initialPage = resolveSearchPagerPageForType(state.searchType, searchTabs),
        pageCount = { searchTabs.size }
    )
    var scrollToTopSearchType by remember { mutableStateOf<SearchType?>(null) }
    var scrollToTopRequestId by remember { mutableIntStateOf(0) }
    val deviceUiProfile = remember(windowSizeClass.widthSizeClass) {
        resolveDeviceUiProfile(
            widthSizeClass = windowSizeClass.widthSizeClass
        )
    }
    val cardAnimationEnabled by remember(context) { SettingsManager.getCardAnimationEnabled(context) }.collectAsStateWithLifecycle(initialValue = true)
    val homeDurationStyle by remember(context) { SettingsManager.getHomeDurationStyle(context) }
        .collectAsStateWithLifecycle(initialValue = HomeDurationStyle.OUTSIDE_COVER)
    val compactVideoStatsOnCover by remember(context) { SettingsManager.getCompactVideoStatsOnCover(context) }
        .collectAsStateWithLifecycle(initialValue = false)
    val showHotSection by remember(context) { SettingsManager.getSearchLandingSectionVisible(context, 0) }.collectAsStateWithLifecycle(initialValue = true)
    val showHistorySection by remember(context) { SettingsManager.getSearchLandingSectionVisible(context, 1) }.collectAsStateWithLifecycle(initialValue = true)
    val showDiscoverSection by remember(context) { SettingsManager.getSearchLandingSectionVisible(context, 2) }.collectAsStateWithLifecycle(initialValue = true)
    val hotSearchEnabledPref by remember(context) { SettingsManager.getSearchHotSectionEnabled(context) }.collectAsStateWithLifecycle(initialValue = true)
    val discoverSectionEnabled by remember(context) { SettingsManager.getSearchDiscoverSectionEnabled(context) }.collectAsStateWithLifecycle(initialValue = true)
    val appThemeConfig = com.android.purebilibili.core.ui.LocalAppThemeConfig.current
    val hotSearchEnabled = hotSearchEnabledPref && !appThemeConfig.focusViewingHideStatsEnabled
    val androidNativeLiquidGlassEnabled = appThemeConfig.liquidGlassEnabled
    val effectiveLiquidGlassEnabled = rememberAppChromeLiquidGlassEnabled(
        androidNativeEnabled = androidNativeLiquidGlassEnabled,
    )
    val topBarVerticalPaddingDp = resolveSearchTopBarVerticalPaddingDp(effectiveLiquidGlassEnabled, state.showResults)
    val topBarHeight = resolveSearchTopBarRowMinHeightDp(inputHeightDp, topBarVerticalPaddingDp).dp
    val contentTopPadding = statusBarHeight + topBarHeight
    val headerBlurEnabled = appThemeConfig.headerBlurEnabled
    val progressiveTopBlurEnabled = appThemeConfig.progressiveTopBlurEnabled
    val bottomBarBlurEnabled = appThemeConfig.bottomBarBlurEnabled
    val cardMotionTier = resolveEffectiveMotionTier(
        baseTier = deviceUiProfile.motionTier,
        animationEnabled = cardAnimationEnabled
    )
    val searchCardBlurEnabled = remember(headerBlurEnabled, bottomBarBlurEnabled) {
        resolveSearchCardBlurEnabled(
            headerBlurEnabled = headerBlurEnabled,
            bottomBarBlurEnabled = bottomBarBlurEnabled
        )
    }
    val videoCardAppearance = remember(
        effectiveLiquidGlassEnabled,
        searchCardBlurEnabled,
    ) {
        resolveSearchVideoCardAppearance(
            effectiveLiquidGlassEnabled = effectiveLiquidGlassEnabled,
            blurEnabled = searchCardBlurEnabled,
            showHomeCoverGlassBadges = false,
            showHomeInfoGlassBadges = false,
        )
    }
    val genericResultCardAppearance = remember(
        effectiveLiquidGlassEnabled,
        semanticVisualPolicy.supportsIndependentLiquidGlass,
        contentCardSurfaceSpec.tonalElevationDp,
    ) {
        resolveSearchResultCardAppearance(
            effectiveLiquidGlassEnabled = effectiveLiquidGlassEnabled,
            supportsIndependentLiquidGlass = semanticVisualPolicy.supportsIndependentLiquidGlass,
            tonalElevationDp = contentCardSurfaceSpec.tonalElevationDp.toInt(),
        )
    }
    val cardTransitionEnabled by remember(context) { SettingsManager.getCardTransitionEnabled(context) }.collectAsStateWithLifecycle(initialValue = DEFAULT_CARD_TRANSITION_ENABLED)
    val showOnlineCount by remember(context) { SettingsManager.getShowCardOnlineCount(context) }.collectAsStateWithLifecycle(initialValue = false)
    val homeFeedCardStyle by remember(context) { SettingsManager.getHomeFeedCardStyle(context) }
        .collectAsStateWithLifecycle(initialValue = HomeFeedCardStyle.DEFAULT)
    val homeSettings by remember(context) { SettingsManager.getHomeSettings(context) }
        .collectAsStateWithLifecycle(initialValue = SettingsManager.getInitialHomeSettings())
    val searchContentWidth = resolveSearchContentWidth(
        isExpandedScreen = windowSizeClass.isExpandedScreen,
        widthDp = windowSizeClass.widthDp
    )
    val videoGridColumns = remember(
        searchContentWidth,
        listLayout.singleColumn,
        homeSettings.effectiveGridColumnCountForWindow(windowSizeClass),
        homeSettings.effectiveGridColumnCountCompact,
        homeSettings.homeFeedCardWidthPreset,
        windowSizeClass.widthSizeClass
    ) {
        resolveSearchVideoGridColumns(
            singleColumn = listLayout.singleColumn,
            contentWidthDp = searchContentWidth.value.toInt(),
            fixedColumnCount = com.android.purebilibili.feature.home.resolveHomeFeedStoredColumnCount(
                widthSizeClass = windowSizeClass.widthSizeClass,
                compactColumnCount = homeSettings.effectiveGridColumnCountCompact,
                defaultColumnCount = homeSettings.effectiveGridColumnCountForWindow(windowSizeClass),
            ),
            cardWidthPreset = homeSettings.homeFeedCardWidthPreset,
            widthSizeClass = windowSizeClass.widthSizeClass
        )
    }
    val nativeMiuixGrid = com.android.purebilibili.core.ui.isMiuixNonGlassEnabled()
    val cardLayout = remember(
        homeFeedCardStyle,
        nativeMiuixGrid,
        videoGridColumns,
        windowSizeClass.widthSizeClass,
    ) {
        resolveHomeFeedCardLayout(
            style = homeFeedCardStyle,
            gridColumns = videoGridColumns,
            widthSizeClass = windowSizeClass.widthSizeClass,
            nativeMiuix = nativeMiuixGrid,
        )
    }
    val isSearchResultsScrolling by remember(historyListState, resultGridState, resultListState, searchPagerState) {
        derivedStateOf {
            historyListState.isScrollInProgress ||
                resultGridState.isScrollInProgress ||
                resultListState.isScrollInProgress ||
                searchPagerState.isScrollInProgress
        }
    }
    val dockScrollOffset = LocalHomeScrollOffset.current
    val dockScrolling = LocalHomeFeedScrollInProgress.current
    val publishDockScroll = publishBottomBarScroll && backEnabled
    val dockScrollConnection = rememberBottomBarScrollHideConnection(
        chromeScrollOffset = dockScrollOffset,
        autoHideEnabled = false,
        isAtTop = { false },
        isActivePage = publishDockScroll,
        onVisibilityIntent = {},
        feedScrollInProgress = dockScrolling,
    )
    DisposableEffect(publishDockScroll, dockScrollOffset, dockScrolling) {
        onDispose {
            if (publishDockScroll) {
                dockScrollOffset.floatValue = 0f
                dockScrolling.value = false
            }
        }
    }
    val searchHeaderCollapseMode = homeSettings.commonListHeaderCollapseMode
    val headerScrollDirection = remember(searchHeaderCollapseMode, state.searchType) { floatArrayOf(0f) }
    val isSearchCollapseEnabled = searchHeaderCollapseMode != CommonListHeaderCollapseMode.ALWAYS_VISIBLE
    val pinSearchInput = LocalAppUiStyle.current == AppUiStyle.MIUIX &&
        !appThemeConfig.liquidGlassEnabled
    var searchCollapsibleHeightPx by remember(pinSearchInput) { mutableIntStateOf(0) }
    var searchExpandedHeaderHeightPx by remember(pinSearchInput) { mutableIntStateOf(0) }
    var searchHeaderOffsetPx by remember(pinSearchInput) { mutableFloatStateOf(0f) }
    var searchHeaderSettleJob by remember(pinSearchInput) { mutableStateOf<Job?>(null) }
    var searchHeaderSettleTargetPx by remember(pinSearchInput) { mutableFloatStateOf(0f) }
    val searchStatusBarTopPadding = WindowInsets.statusBars
        .union(WindowInsets.displayCutout.only(WindowInsetsSides.Top))
        .asPaddingValues().calculateTopPadding()
    val searchStatusBarHeightPx = with(density) {
        searchStatusBarTopPadding.toPx()
    }
    val searchCollapseDistancePx = searchCollapsibleHeightPx.toFloat()
    val searchHeaderSettleMotionSpec = AppMotionTokens.emphasizedSpec<Float>()

    val isSearchResultsAtTop by remember(
        state.showResults,
        state.searchType,
        resultGridState,
        resultListState
    ) {
        derivedStateOf {
            if (!state.showResults) {
                true
            } else if (state.searchType.usesSearchResultGrid()) {
                resultGridState.firstVisibleItemIndex == 0 && resultGridState.firstVisibleItemScrollOffset == 0
            } else {
                resultListState.firstVisibleItemIndex == 0 && resultListState.firstVisibleItemScrollOffset == 0
            }
        }
    }

    fun animateSearchHeaderOffsetTo(targetOffsetPx: Float) {
        // 相同目标继续当前动画，避免回顶滚动和位置校正反复重启缓动。
        if (searchHeaderSettleJob?.isActive == true && searchHeaderSettleTargetPx == targetOffsetPx) return
        searchHeaderSettleJob?.cancel()
        searchHeaderSettleJob = null
        searchHeaderSettleTargetPx = targetOffsetPx
        if (kotlin.math.abs(searchHeaderOffsetPx - targetOffsetPx) <= 0.5f) {
            searchHeaderOffsetPx = targetOffsetPx
            return
        }
        searchHeaderSettleJob = scope.launch {
            animate(
                initialValue = searchHeaderOffsetPx,
                targetValue = targetOffsetPx,
                animationSpec = searchHeaderSettleMotionSpec
            ) { value, _ ->
                searchHeaderOffsetPx = value
            }
        }.also { job ->
            job.invokeOnCompletion {
                if (searchHeaderSettleJob === job) {
                    searchHeaderSettleJob = null
                }
            }
        }
    }

    LaunchedEffect(pinSearchInput, isSearchCollapseEnabled, isSearchResultsAtTop) {
        if (!isSearchCollapseEnabled || isSearchResultsAtTop) {
            animateSearchHeaderOffsetTo(0f)
        }
    }

    LaunchedEffect(
        pinSearchInput, searchHeaderCollapseMode, searchCollapseDistancePx, state.showResults, state.searchType,
        resultGridState, resultListState,
    ) {
        snapshotFlow {
            // 滚动期间不读取逐像素变化的 scrollOffset，避免每像素分配对象并唤醒协程。
            if (isSearchResultsScrolling) {
                null
            } else {
                val index = if (state.searchType.usesSearchResultGrid()) {
                    resultGridState.firstVisibleItemIndex
                } else {
                    resultListState.firstVisibleItemIndex
                }
                val offset = if (state.searchType.usesSearchResultGrid()) {
                    resultGridState.firstVisibleItemScrollOffset
                } else {
                    resultListState.firstVisibleItemScrollOffset
                }
                index to offset
            }
        }.collect { settled ->
            if (settled != null) {
                val (index, offset) = settled
                animateSearchHeaderOffsetTo(resolveCommonListHeaderOffsetForSettledContent(
                    firstVisibleItemIndex = if (state.showResults) index else 0,
                    firstVisibleItemScrollOffset = if (state.showResults) offset else 0,
                    maxCollapsePx = searchCollapseDistancePx,
                    currentOffsetPx = searchHeaderOffsetPx,
                    lastScrollDeltaYPx = headerScrollDirection[0],
                    mode = searchHeaderCollapseMode,
                ))
            }
        }
    }
    val latestSearchResultsAtTop by rememberUpdatedState(isSearchResultsAtTop)
    val searchHeaderScrollConnection = remember(
        pinSearchInput, searchHeaderCollapseMode, searchCollapseDistancePx, headerScrollDirection,
    ) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!isSearchCollapseEnabled || searchCollapseDistancePx <= 0f) return Offset.Zero
                if (kotlin.math.abs(available.y) < 0.5f) return Offset.Zero
                if (kotlin.math.abs(available.y) < kotlin.math.abs(available.x)) return Offset.Zero
                // 惯性不在列表中途改变顶栏方向；到顶后的剩余滚动交给展开动画，避免直接归零或被连续回调打断。
                val atTop = latestSearchResultsAtTop
                if (!shouldApplySearchHeaderPreScroll(source = source, isAtTop = atTop)) {
                    return Offset.Zero
                }
                headerScrollDirection[0] = available.y
                if (atTop && available.y > 0f) {
                    animateSearchHeaderOffsetTo(0f)
                    return Offset.Zero
                }
                searchHeaderSettleJob?.cancel()
                searchHeaderSettleJob = null
                searchHeaderOffsetPx = resolveCommonListHeaderOffsetAfterContentScroll(
                    currentOffsetPx = searchHeaderOffsetPx,
                    contentConsumedDeltaYPx = available.y,
                    maxCollapsePx = searchCollapseDistancePx,
                    isAtTop = atTop,
                    mode = searchHeaderCollapseMode,
                )
                return Offset.Zero
            }
        }
    }
    val searchMotionBudget by remember(state.hasQuery, state.isSearching, isSearchResultsScrolling) {
        derivedStateOf {
            resolveSearchMotionBudget(
                hasQuery = state.hasQuery,
                isSearching = state.isSearching,
                isScrolling = isSearchResultsScrolling
            )
        }
    }
    val effectiveSearchMotionBudget = remember(startupSettled, searchMotionBudget) {
        resolveEffectiveSearchMotionBudget(
            startupSettled = startupSettled,
            baseBudget = searchMotionBudget
        )
    }
    val entryMotionSpec = resolveSearchEntryMotionSpec(
        source = if (com.android.purebilibili.core.ui.animation.LocalNavigationOwnsContentEntrance.current) {
            SearchEntryMotionSource.NONE
        } else entryMotionSource,
        reducedMotionBudget = searchMotionBudget == SearchMotionBudget.REDUCED
    )
    val exitMotionSpec = remember(entryMotionKey, configuration.screenHeightDp, entryMotionSpec) {
        resolveSearchExitMotionSpec(
            entrySpec = entryMotionSpec,
            screenHeightDp = configuration.screenHeightDp,
        )
    }
    var exitMotionKey by remember { mutableIntStateOf(0) }
    var exitMotionInProgress by remember { mutableStateOf(false) }
    val exitContentAlphaState = animateFloatAsState(
        // Keep the destination visibly populated until navigation hands off to Home. Fading to
        // zero here leaves only Search's opaque scaffold background for the remainder of the
        // search-field morph, which reads as a white flash.
        targetValue = if (exitMotionInProgress) 0.72f else 1f,
        animationSpec = continuityTween(220),
        label = "searchExitContentAlpha",
    )
    val searchHazeAvailable = shouldAllowRenderEffectBackedHazeEffect(android.os.Build.VERSION.SDK_INT) &&
        recoverableBlurEnabled(hazeState) &&
        !com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced()
    val searchHazeEnabled = searchHazeAvailable && shouldEnableSearchHazeSource(
        isSearching = state.isSearching,
        startupSettled = startupSettled
    )
    val effectiveCardTransitionEnabled = resolveEffectiveSearchCardTransitionEnabled(
        cardTransitionEnabled = cardTransitionEnabled,
        motionBudget = effectiveSearchMotionBudget,
        isReturningFromVideoDetail = isReturningFromVideoDetail
    )
    val returnAnimationSuppressionDurationMs = resolveReturnAnimationSuppressionDurationMs(
        isTabletLayout = windowSizeClass.isTablet,
        cardAnimationEnabled = cardAnimationEnabled,
        cardTransitionEnabled = cardTransitionEnabled,
    )
    LaunchedEffect(returnAnimationSuppressionDurationMs, isReturningFromVideoDetail) {
        if (!isReturningFromVideoDetail) return@LaunchedEffect
        kotlinx.coroutines.delay(returnAnimationSuppressionDurationMs)
        onVideoDetailReturnAnimationConsumed()
    }
    val forceLowBudgetSearchHeaderBlur = remember(state.isSearching, isSearchResultsScrolling) {
        shouldForceLowBudgetSearchHeaderBlur(
            isSearching = state.isSearching,
            isScrollingResults = isSearchResultsScrolling
        )
    }
    val globalWallpaperVisible = LocalGlobalWallpaperBackdropVisible.current
    val shouldUseSearchTopBarBlur = shouldUseSearchTopBarHeaderBlur(
        headerBlurRequested = headerBlurEnabled,
        hazeSourceEnabled = searchHazeEnabled,
        globalWallpaperVisible = globalWallpaperVisible
    )
    val searchUsesSolidChrome = shouldUseSearchSolidTopChrome(
        headerBlurRequested = headerBlurEnabled,
        progressiveBlurRequested = progressiveTopBlurEnabled,
    )
    val searchTopBarHeaderColor = resolveSearchTopBarHeaderColor(
        // Keep the top chrome on the same semantic plane as the Miuix list scaffold.
        // Using Material surface here made the header black while the list stayed gray.
        surfaceColor = AppSurfaceTokens.groupedListContainer(),
        backgroundAlpha = if (searchUsesSolidChrome) 1f else 0.96f,
        globalWallpaperVisible = globalWallpaperVisible,
        useHeaderBlur = shouldUseSearchTopBarBlur
    )
    val dismissSearchKeyboardAndFocus = {
        pendingSearchImeRestore = false
        restoreVisibleSearchIme = false
        pendingLandingFocusRestore = false
        keyboardController?.hide()
        focusManager.clearFocus(force = true)
        searchFieldFocused = false
        autoFocusConsumed = true
    }
    val updateSearchQuery: (String) -> Unit = { query ->
        val currentSearch = viewModel.uiState.value
        if (!currentSearch.showResults && searchFieldFocused && currentSearch.query.isNotEmpty() && query.isEmpty()) {
            searchQueryClearedAtElapsedMs = android.os.SystemClock.elapsedRealtime()
        }
        viewModel.onQueryChange(query)
    }
    val latestUpdateSearchQuery by rememberUpdatedState(updateSearchQuery)
    LaunchedEffect(searchInputState) {
        snapshotFlow { searchInputState.text.toString() }.collect { query ->
            if (query != viewModel.uiState.value.query) latestUpdateSearchQuery(query)
        }
    }
    val searchImeVisible = WindowInsets.isImeVisible
    val clearSearchQuery: () -> Unit = {
        val wasFocused = searchFieldFocused
        if (!wasFocused && !viewModel.uiState.value.showResults) {
            searchQueryClearedAtElapsedMs = android.os.SystemClock.elapsedRealtime()
        }
        searchInputState.setTextAndPlaceCursorAtEnd("")
        updateSearchQuery("")
        // 输入框留在原处，只有清空按钮需要主动进入编辑。
        if ((!wasFocused || !searchImeVisible) && (wasFocused || searchFocusRequester.requestFocus())) {
            keyboardController?.show()
        }
    }
    val submitSearch: (String) -> Unit = submitSearch@{ keyword ->
        val action = resolveSearchSubmitAction(keyword)
        if (action == SearchSubmitAction.Ignore) return@submitSearch
        if (!viewModel.uiState.value.showResults) restoreLandingFocusOnBack = searchFieldFocused
        // 先结束编辑和待恢复任务，再切换内容，避免新位置的焦点通知反向恢复输入法。
        dismissSearchKeyboardAndFocus()
        when (action) {
            SearchSubmitAction.Ignore -> Unit
            is SearchSubmitAction.OpenLink -> {
                viewModel.dismissSuggestions()
                onOpenSearchLink(action.url)
            }
            is SearchSubmitAction.OpenSearch -> {
                if (searchInputState.text.toString() != action.keyword) {
                    searchInputState.setTextAndPlaceCursorAtEnd(action.keyword)
                }
                viewModel.search(action.keyword)
            }
            is SearchSubmitAction.OpenNativeTarget -> {
                viewModel.dismissSuggestions()
                if (!onNavigateSearchTarget(action.target)) {
                    val normalizedKeyword = keyword.trim()
                    if (searchInputState.text.toString() != normalizedKeyword) {
                        searchInputState.setTextAndPlaceCursorAtEnd(normalizedKeyword)
                    }
                    viewModel.search(keyword)
                }
            }
        }
    }

    val handleSearchBack = {
        when (
            resolveSearchBackAction(
                showResults = state.showResults,
                suggestionsVisible = searchState.value.suggestions.isNotEmpty(),
                searchFieldFocused = searchFieldFocused,
                openedWithKeyword = openedWithKeyword,
            )
        ) {
            SearchBackAction.RETURN_TO_LANDING -> {
                pendingLandingFocusRestore = restoreLandingFocusOnBack || searchFieldFocused
                viewModel.exitResultsToLanding()
                if (pendingLandingFocusRestore) viewModel.onQueryChange(searchInputState.text.toString())
                else dismissSearchKeyboardAndFocus()
            }
            SearchBackAction.LEAVE_SEARCH -> {
                dismissSearchKeyboardAndFocus()
                if (exitMotionSpec != null && !exitMotionInProgress) {
                    exitMotionInProgress = true
                    exitMotionKey += 1
                } else if (!exitMotionInProgress) {
                    onBack()
                }
            }
        }
    }

    val interceptSearchBack = backEnabled && (
        resolveSearchBackAction(
            showResults = state.showResults,
            suggestionsVisible = searchState.value.suggestions.isNotEmpty(),
            searchFieldFocused = searchFieldFocused,
            openedWithKeyword = openedWithKeyword,
        ) == SearchBackAction.RETURN_TO_LANDING || exitMotionSpec != null
    )
    com.android.purebilibili.navigation3.SuppressPageFreeDragReturn(searchFieldFocused)
    com.android.purebilibili.core.ui.LocalNavigationBackHandler(
        enabled = interceptSearchBack,
        onBackCompleted = handleSearchBack,
    )

    LaunchedEffect(state.showResults, pendingLandingFocusRestore) {
        if (state.showResults || !pendingLandingFocusRestore) return@LaunchedEffect
        // The same movable input keeps selection; wait until it is placed on the landing surface.
        androidx.compose.runtime.withFrameNanos { }
        if (runCatching { searchFocusRequester.requestFocus() }.isSuccess) {
            keyboardController?.show()
        }
        pendingLandingFocusRestore = false
    }

    val latestHandleBottomBarReselect by rememberUpdatedState {
        when (
            resolveSearchReselectAction(
                backEnabled = backEnabled,
                searchWindowInteractive = searchWindowInteractive,
                showResults = state.showResults,
                searchFieldFocused = searchFieldFocused,
                searchImeVisible = searchImeVisible,
            )
        ) {
            SearchReselectAction.IGNORE -> Unit
            SearchReselectAction.RETURN_TO_LANDING_AND_FOCUS -> {
                pendingLandingFocusRestore = true
                viewModel.exitResultsToLanding()
                viewModel.onQueryChange(searchInputState.text.toString())
            }
            SearchReselectAction.FOCUS_LANDING_INPUT -> {
                if (searchFieldFocused || runCatching { searchFocusRequester.requestFocus() }.isSuccess) {
                    keyboardController?.show()
                }
            }
        }
    }
    LaunchedEffect(reselectChannel) {
        val channel = reselectChannel ?: return@LaunchedEffect
        for (unused in channel) {
            latestHandleBottomBarReselect()
        }
    }

    androidx.compose.runtime.SideEffect {
        if (searchWindowInteractive && !pendingSearchImeRestore) {
            restoreVisibleSearchIme = !state.showResults && searchFieldFocused && searchImeVisible
        }
    }
    LaunchedEffect(searchWindowInteractive, startupSettled, state.showResults, pendingSearchImeRestore) {
        if (!searchWindowInteractive || !startupSettled || state.showResults || !pendingSearchImeRestore) {
            return@LaunchedEffect
        }
        androidx.compose.runtime.withFrameNanos { }
        if (searchFocusRequester.requestFocus()) keyboardController?.show()
        pendingSearchImeRestore = false
    }

    //  [埋点] 页面浏览追踪
    LaunchedEffect(Unit) {
        com.android.purebilibili.core.util.AnalyticsHelper.logScreenView("SearchScreen")
    }

    LaunchedEffect(state.searchType, searchTabs) {
        val targetPage = resolveSearchPagerPageForType(state.searchType, searchTabs)
        // Hard-settle only when the pager is fully idle. Mid-flight corrections would snap the
        // tab indicator while animatePagerSelection is still gliding.
        if (
            !searchPagerState.isTabSelectionInProgress &&
            !searchPagerState.isScrollInProgress &&
            kotlin.math.abs(searchPagerState.currentPageOffsetFraction) <= 0.001f &&
            searchPagerState.currentPage != targetPage
        ) {
            searchPagerState.scrollToPage(targetPage)
        }
    }

    LaunchedEffect(searchPagerState, searchTabs, state.showResults) {
        snapshotFlow { searchPagerState.settledPage }
            .collect { page ->
                if (state.showResults) {
                    viewModel.setSearchType(resolveSearchTypeForPagerPage(page, searchTabs))
                }
            }
    }

    LaunchedEffect(openedWithKeyword, state.showResults, state.hasQuery) {
        // 数据加载与转场并行；带初始关键词的入口不启动无关的落地页请求。
        if (!openedWithKeyword && shouldBootstrapSearchLandingData(
                showResults = state.showResults,
                query = searchState.value.query
            )
        ) {
            viewModel.ensureLandingBootstrap()
        }
    }

    LaunchedEffect(initialKeyword) {
        val normalizedKeyword = initialKeyword.trim()
        if (normalizedKeyword.isEmpty()) {
            consumedInitialKeyword = null
            return@LaunchedEffect
        }
        if (consumedInitialKeyword != normalizedKeyword) {
            consumedInitialKeyword = normalizedKeyword
            val currentSearch = viewModel.uiState.value
            if (shouldApplyInitialSearchKeyword(normalizedKeyword, currentSearch.query, currentSearch.showResults)) {
                searchInputState.setTextAndPlaceCursorAtEnd(normalizedKeyword)
                viewModel.onQueryChange(normalizedKeyword)
                submitSearch(normalizedKeyword)
            }
        }
        onInitialKeywordConsumed(normalizedKeyword)
    }

    val searchTopBarCallbacks = SearchTopBarCallbacks(
        onBack = handleSearchBack,
        onSearch = submitSearch,
        onClearQuery = clearSearchQuery,
        onFocusChanged = { focused ->
            searchFieldFocused = focused
            if (focused) autoFocusConsumed = true
        },
        onEntryMotionFinished = onEntryMotionConsumed,
        onExitMotionFinished = { completedKey ->
            if (exitMotionInProgress && completedKey == exitMotionKey) {
                onBack()
            }
        },
        isScrollInProgressProvider = { isSearchResultsScrolling },
        onInputBoundsChanged = { bounds -> searchInputBounds = bounds },
    )
    // One BasicTextField moves between the results scaffold and the landing overlay.
    // Call sites pass the same edit state, placement, trailing actions, and callbacks so
    // this remembered content does not close over the first composition's state.
    val searchTopBarContent = remember {
        movableContentOf<
            androidx.compose.foundation.text.input.TextFieldState,
            SearchTopBarPlacement,
            (@Composable RowScope.() -> Unit)?,
            SearchTopBarCallbacks,
        > { inputState, placement, trailingActions, callbacks ->
            SearchTopBar(
                textFieldState = inputState,
                onBack = callbacks.onBack,
                onSearch = callbacks.onSearch,
                onClearQuery = callbacks.onClearQuery,
                onFocusChanged = callbacks.onFocusChanged,
                focusRequester = placement.focusRequester,
                placeholder = placement.placeholder,
                suggestedKeyword = placement.suggestedKeyword,
                autoFocusEnabled = placement.autoFocusEnabled,
                reducedMotionBudget = placement.reducedMotionBudget,
                entryMotionSpec = placement.entryMotionSpec,
                entryMotionKey = placement.entryMotionKey,
                onEntryMotionFinished = callbacks.onEntryMotionFinished,
                exitMotionSpec = placement.exitMotionSpec,
                exitMotionKey = placement.exitMotionKey,
                onExitMotionFinished = callbacks.onExitMotionFinished,
                isScrollInProgressProvider = callbacks.isScrollInProgressProvider,
                liquidGlassEnabled = placement.liquidGlassEnabled,
                miuixBackdrop = placement.miuixBackdrop,
                includeStatusBarPadding = placement.includeStatusBarPadding,
                verticalPaddingDp = placement.verticalPaddingDp,
                trailingActions = trailingActions,
                onInputBoundsChanged = callbacks.onInputBoundsChanged,
                isSearching = placement.isSearching,
                modifier = placement.modifier,
            )
        }
    }

    val resultBottomPadding = maxOf(
        resolveBottomSafeAreaPadding(
            navigationBarsBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
            extraBottomPadding = 16.dp
        ),
        com.android.purebilibili.core.ui.LocalBottomBarContentPadding.current,
    )

    val searchSnackbarHostState = remember { androidx.compose.material3.SnackbarHostState() }
    val bulletinController = com.android.purebilibili.core.ui.components.LocalAppBulletinController.current
    LaunchedEffect(viewModel, bulletinController, context) {
        viewModel.watchLaterAddedEvents.collect {
            val addedMessage = context.getString(R.string.watch_later_added_toast)
            val viewAction = context.getString(R.string.watch_later_view_action)
            if (bulletinController != null) {
                bulletinController.show(
                    message = addedMessage,
                    tone = com.android.purebilibili.core.ui.components.AppBulletinTone.Success,
                    actionLabel = viewAction.takeIf { onWatchLaterClick != null },
                    onAction = onWatchLaterClick,
                )
            } else {
                searchSnackbarHostState.currentSnackbarData?.dismiss()
                val result = searchSnackbarHostState.showSnackbar(
                    message = addedMessage,
                    actionLabel = viewAction.takeIf { onWatchLaterClick != null },
                    duration = androidx.compose.material3.SnackbarDuration.Short,
                )
                if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                    onWatchLaterClick?.invoke()
                }
            }
        }
    }

    AppScaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = Color.Transparent,
        topBarBlurHandledExternally = true,
        contentBackdropEnabled = false,
        snackbarHost = {
            if (bulletinController == null) {
                com.android.purebilibili.core.ui.components.AppSnackbarHost(
                    hostState = searchSnackbarHostState,
                    modifier = Modifier.padding(bottom = resultBottomPadding),
                )
            }
        },
        //  移除 bottomBar，搜索栏现在位于顶部 Box 中
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .globalWallpaperAwareBackground()
                .then(
                    if (searchUsesSolidChrome && !globalWallpaperVisible) {
                        Modifier.background(AppSurfaceTokens.groupedListContainer())
                    } else {
                        Modifier
                    }
                )
                .padding(padding)
                .nestedScroll(dockScrollConnection)
        ) {
            val searchChromeSource = if (
                shouldKeepSearchChromeBackdropSource(
                    progressiveTopBlurEnabled = progressiveTopBlurEnabled,
                    liquidGlassEnabled = effectiveLiquidGlassEnabled,
                )
            ) {
                com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource(
                    progressiveTopBlur = progressiveTopBlurEnabled && !headerBlurEnabled,
                )
            } else {
                null
            }
            val searchChromeBackdrop = searchChromeSource?.takeIf { it.canDrawTopChrome }?.backdrop
            val immersiveSearchChrome = shouldUseBiliPaiProgressiveTopBlur(
                enabled = progressiveTopBlurEnabled && !headerBlurEnabled,
                hasBackdrop = searchChromeBackdrop != null,
            ) && !com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced()
            val searchFadeActive = appThemeConfig.progressiveTopFadeEnabled && !headerBlurEnabled
            // --- 列表内容层 ---
            if (state.showResults) {
                AppScaffold(
                    topBarBlurHandledExternally = true,
                    topBarIconBackdropSource = searchChromeSource,
                    modifier = Modifier
                        .responsiveContentWidth(maxWidth = searchContentWidth)
                        .fillMaxSize()
                        .nestedScroll(searchHeaderScrollConnection)
                        .graphicsLayer { alpha = exitContentAlphaState.value },
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    topBar = {
                        val searchChromeSurface = com.android.purebilibili.core.ui.globalWallpaperAwareChromeColor(
                            AppSurfaceTokens.groupedListContainer()
                        )
                        // 分类与排序只采样列表；顶部控件额外采样它们的已渲染像素，避免自采样。
                        val lowerChromeSource = if (effectiveLiquidGlassEnabled) {
                            com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource()
                        } else null
                        val topControlContentBackdrop = if (searchChromeBackdrop != null && lowerChromeSource?.isReady == true) {
                            com.android.purebilibili.feature.home.components.liquid.rememberCombinedBackdrop(
                                searchChromeBackdrop, lowerChromeSource.backdrop,
                            )
                        } else searchChromeBackdrop
                        BiliPaiImmersiveTopBar(
                            backdrop = searchChromeBackdrop,
                            enabled = immersiveSearchChrome,
                            headerBlurActive = shouldUseSearchTopBarBlur && !immersiveSearchChrome,
                            liquidGlassActive = effectiveLiquidGlassEnabled,
                            surfaceColor = searchChromeSurface,
                            iconSurfaceColor = if (immersiveSearchChrome || searchFadeActive) Color.Transparent
                            else searchChromeSurface.copy(alpha = if (shouldUseSearchTopBarBlur) AppSurfaceTokens.FrostedScrimAlpha else searchChromeSurface.alpha),
                            fadeEnabled = searchFadeActive,
                            opaqueBackgroundFallback = !globalWallpaperVisible,
                            extendBelowBounds = false,
                            modifier = Modifier.then(
                                if (immersiveSearchChrome || searchFadeActive) {
                                    Modifier.background(Color.Transparent)
                                } else if (shouldUseSearchTopBarBlur) {
                                    Modifier
                                        .unifiedBlur(
                                            hazeState = hazeState,
                                            surfaceType = com.android.purebilibili.core.ui.blur.BlurSurfaceType.HEADER,
                                        )
                                        .background(
                                            searchChromeSurface
                                                .copy(alpha = AppSurfaceTokens.FrostedScrimAlpha)
                                        )
                                } else {
                                    Modifier.background(searchChromeSurface)
                                }
                            ),
                        ) {
                            val topControlBackdrop = com.android.purebilibili.core.ui.blur.rememberSurfaceOverlayBackdrop(
                                topControlContentBackdrop,
                                com.android.purebilibili.core.ui.components.LocalAppTopBarSurfaceColor.current,
                            )
                            Layout(
                                modifier = if (pinSearchInput || !isSearchCollapseEnabled) Modifier
                                else Modifier.drawWithContent {
                                    if (searchHeaderOffsetPx >= 0f) {
                                        drawContent()
                                    } else {
                                        val top = searchStatusBarHeightPx.coerceIn(0f, size.height)
                                        if (size.height > top) {
                                            val overflow = AppChromeSizeTokens.MinimumTouchTarget.toPx()
                                            clipRect(
                                                left = -overflow,
                                                top = top,
                                                right = size.width + overflow,
                                                bottom = size.height + overflow,
                                            ) { this@drawWithContent.drawContent() }
                                        }
                                    }
                                },
                                content = {
                                    Spacer(
                                        modifier = Modifier.windowInsetsTopHeight(
                                            WindowInsets.statusBars.union(WindowInsets.displayCutout.only(WindowInsetsSides.Top))
                                        )
                                    )
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .then(if (pinSearchInput) Modifier else Modifier.onSizeChanged {
                                                    searchCollapsibleHeightPx = it.height
                                                }),
                                        ) {
                                            searchTopBarContent(
                                                searchInputState,
                                                SearchTopBarPlacement(
                                                    focusRequester = searchFocusRequester,
                                                    placeholder = displayedSearchHint.ifBlank {
                                                        stringResource(R.string.search_default_placeholder)
                                                    },
                                                    suggestedKeyword = suggestedSearchKeyword,
                                                    autoFocusEnabled = false,
                                                    reducedMotionBudget = effectiveSearchMotionBudget == SearchMotionBudget.REDUCED,
                                                    entryMotionSpec = entryMotionSpec,
                                                    entryMotionKey = entryMotionKey,
                                                    exitMotionSpec = exitMotionSpec,
                                                    exitMotionKey = exitMotionKey,
                                                    liquidGlassEnabled = effectiveLiquidGlassEnabled,
                                                    miuixBackdrop = topControlBackdrop,
                                                    includeStatusBarPadding = false,
                                                    verticalPaddingDp = topBarVerticalPaddingDp,
                                                    isSearching = state.isSearching,
                                                    // 返回、输入框和筛选共用前景层，拖拽越过行高时绘制在分类 dock 上方。
                                                    // 只调整兄弟节点绘制顺序，玻璃、MD3 与 Miuix 均保留原有布局和触摸区域。
                                                    modifier = Modifier.zIndex(1f),
                                                ),
                                                if (state.searchType == SearchType.VIDEO || state.searchType == SearchType.ALL) {
                                                    val videoFilters: @Composable RowScope.() -> Unit = {
                                                        SearchVideoFilterActions(
                                                            currentDurations = state.searchDurations,
                                                            currentVideoTid = state.videoTid,
                                                            currentPubTimeType = state.pubTimeType,
                                                            currentPubBegin = state.pubBegin,
                                                            currentPubEnd = state.pubEnd,
                                                            miuixBackdrop = topControlBackdrop,
                                                            onDurationSelect = { viewModel.setSearchDuration(it) },
                                                            onVideoTidChange = { viewModel.setVideoTid(it) },
                                                            onPubTimeTypeChange = { viewModel.setPubTimeType(it) },
                                                            onCustomPubTimeRange = { begin, end ->
                                                                viewModel.setCustomPubTimeRange(begin, end)
                                                            }
                                                        )
                                                    }
                                                    videoFilters
                                                } else {
                                                    null
                                                },
                                                searchTopBarCallbacks,
                                            )
                                            val lowerChromeContent: @Composable () -> Unit = {
                                                //  搜索彩蛋消息横幅
                                                val easterEggMsg = state.easterEggMessage
                                                if (easterEggMsg != null) {
                                                    val easterEggColors = resolveAccessibleContainerColors(
                                                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        backgroundColor = MaterialTheme.colorScheme.surface,
                                                        fallbackContentColors = listOf(
                                                            AppContentColors.primaryText(),
                                                            MaterialTheme.colorScheme.onBackground,
                                                        ),
                                                    )
                                                    AppSurface(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                                        color = easterEggColors.containerColor,
                                                        shape = AppShapes.container(ContainerLevel.Card)
                                                    ) {
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .padding(horizontal = 16.dp, vertical = 12.dp),
                                                            horizontalArrangement = Arrangement.Center,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            AppText(
                                                                text = easterEggMsg,
                                                                color = easterEggColors.contentColor,
                                                                style = MaterialTheme.typography.bodyMedium,
                                                                fontWeight = FontWeight.Medium,
                                                                maxLines = 2,
                                                                overflow = TextOverflow.Ellipsis,
                                                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                                            )
                                                        }
                                                    }
                                                }
                                                SearchResultTypeTabRow(
                                                    tabs = searchTabs,
                                                    pagerState = searchPagerState,
                                                    counts = state.searchTypeCounts,
                                                    miuixBackdrop = searchChromeBackdrop,
                                                    onTabClick = { page, type ->
                                                        if (searchPagerState.currentPage == page && state.searchType == type) {
                                                            scrollToTopSearchType = type
                                                            scrollToTopRequestId += 1
                                                            animateSearchHeaderOffsetTo(0f)
                                                        } else {
                                                            scope.launch { animatePagerSelection(searchPagerState, page) }
                                                            viewModel.setSearchType(type)
                                                        }
                                                    }
                                                )
                                                val showStableFilterBar = resolveSearchFilterControls(
                                                    currentType = state.searchType,
                                                    currentUpOrder = state.upOrder
                                                ).isNotEmpty()
                                                AnimatedVisibility(
                                                    visible = showStableFilterBar,
                                                    enter = fadeIn(animationSpec = tween(90)),
                                                    exit = fadeOut(animationSpec = tween(70))
                                                ) {
                                                    if (state.searchType == SearchType.VIDEO || state.searchType == SearchType.ALL) {
                                                        SearchVideoFilterBar(
                                                            currentOrder = state.searchOrder,
                                                            miuixBackdrop = searchChromeBackdrop,
                                                            onOrderChange = { viewModel.setSearchOrder(it) },
                                                        )
                                                    } else {
                                                        SearchFilterBar(
                                                            currentType = state.searchType,
                                                            currentOrder = state.searchOrder,
                                                            currentDurations = state.searchDurations,
                                                            currentVideoTid = state.videoTid,
                                                            currentUpOrder = state.upOrder,
                                                            currentUpOrderSort = state.upOrderSort,
                                                            currentUpUserType = state.upUserType,
                                                            currentLiveOrder = state.liveOrder,
                                                            currentArticleOrder = state.articleOrder,
                                                            currentArticleCategory = state.articleCategory,
                                                            currentPhotoOrder = state.photoOrder,
                                                            currentPhotoCategory = state.photoCategory,
                                                            onOrderChange = { viewModel.setSearchOrder(it) },
                                                            onDurationToggle = { viewModel.toggleSearchDuration(it) },
                                                            onVideoTidChange = { viewModel.setVideoTid(it) },
                                                            onUpOrderChange = { viewModel.setUpOrder(it) },
                                                            onUpOrderSortChange = { viewModel.setUpOrderSort(it) },
                                                            onUpUserTypeChange = { viewModel.setUpUserType(it) },
                                                            onLiveOrderChange = { viewModel.setLiveOrder(it) },
                                                            onArticleOrderChange = viewModel::setArticleOrder,
                                                            onArticleCategoryChange = viewModel::setArticleCategory,
                                                            onPhotoOrderChange = viewModel::setPhotoOrder,
                                                            onPhotoCategoryChange = viewModel::setPhotoCategory
                                                        )
                                                    }
                                                }
                                                com.android.purebilibili.feature.plugin.bpx.BpxSearchSourcesEntryBar(
                                                    query = remember(state.searchSessionId, state.showResults) {
                                                        searchState.value.query
                                                    },
                                                    onOpenVideo = { bvid -> onVideoClick(bvid, 0L, "", false) },
                                                )
                                            }
                                            if (pinSearchInput && isSearchCollapseEnabled) {
                                                // 分类、排序和提示从输入框下方收起，搜索操作始终可用。
                                                Column(
                                                    modifier = Modifier
                                                        .clipToBounds()
                                                        .layout { measurable, constraints ->
                                                            val placeable = measurable.measure(constraints)
                                                            val height = (placeable.height + searchHeaderOffsetPx.roundToInt())
                                                                .coerceIn(0, placeable.height)
                                                            layout(placeable.width, height) {
                                                                if (height > 0) {
                                                                    placeable.placeRelative(0, height - placeable.height)
                                                                }
                                                            }
                                                        }
                                                        .onSizeChanged { searchCollapsibleHeightPx = it.height },
                                                    content = { lowerChromeContent() },
                                                )
                                            } else if (lowerChromeSource != null) {
                                                Column(modifier = lowerChromeSource.modifier) { lowerChromeContent() }
                                            } else {
                                                lowerChromeContent()
                                            }
                                        }
                                }
                            ) { measurables, constraints ->
                                val placeables = measurables.map { it.measure(constraints) }
                                val width = placeables.maxOfOrNull { it.width }?.coerceIn(constraints.minWidth, constraints.maxWidth)
                                    ?: constraints.minWidth
                                val topInset = placeables.firstOrNull()?.height ?: 0
                                val rawMeasuredHeight = placeables.sumOf { it.height }
                                val expandedHeight = resolveSearchExpandedHeaderHeightPx(
                                    measuredTopBarHeightPx = rawMeasuredHeight,
                                    collapsibleHeightPx = searchCollapsibleHeightPx,
                                    headerOffsetPx = searchHeaderOffsetPx,
                                    pinSearchInput = pinSearchInput,
                                    collapseEnabled = isSearchCollapseEnabled,
                                )
                                if (searchExpandedHeaderHeightPx != expandedHeight) {
                                    searchExpandedHeaderHeightPx = expandedHeight
                                }
                                val offset = if (isSearchCollapseEnabled && !pinSearchInput) {
                                    searchHeaderOffsetPx.toInt()
                                } else 0
                                val height = (rawMeasuredHeight + offset)
                                    .coerceIn(topInset.coerceAtLeast(constraints.minHeight), constraints.maxHeight)
                                layout(width, height) {
                                    placeables.firstOrNull()?.placeRelative(0, 0)
                                    var y = topInset + offset
                                    placeables.drop(1).forEach { placeable ->
                                        placeable.placeRelative(0, y)
                                        y += placeable.height
                                    }
                                }
                            }
                        }
                    },
                ) { resultChromePadding ->
                    // 列表顶部留白固定使用展开态顶栏高度（与首页/常用列表一致），
                    // 避免折叠期间 contentPadding 随顶栏同向收缩导致列表 2 倍速跟手滑动。
                    val resultListTopPadding = if (searchExpandedHeaderHeightPx > 0) {
                        with(density) { searchExpandedHeaderHeightPx.toDp() }
                    } else {
                        resultChromePadding.calculateTopPadding()
                    }
                    com.android.purebilibili.core.ui.adaptive.AppHingeSafeContent(
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        val requestedSkeletonColumns = videoGridColumns
                        val videoGridColumns = if (
                            com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo.current.shouldAvoidHinge
                        ) {
                            com.android.purebilibili.core.ui.adaptive.resolveHingeSafeFeedColumns(
                                requestedSkeletonColumns, maxWidth.value,
                                homeSettings.homeFeedCardWidthPreset.minCardWidthDp ?: 180,
                            )
                        } else requestedSkeletonColumns
                        HorizontalPager(
                            state = searchPagerState,
                            userScrollEnabled = false,
                            modifier = Modifier
                                .fillMaxSize()
                                .then(searchChromeSource?.modifier ?: Modifier)
                                .globalWallpaperAwareBackground()
                                .pageFreeDragNestedScroll()
                                .verticalPriorityHorizontalPagerSwipe(
                                    state = searchPagerState,
                                    horizontalLockSlopMultiplier = HOME_PAGER_HORIZONTAL_LOCK_SLOP_MULTIPLIER,
                                ),
                            beyondViewportPageCount = 0,
                            key = { page -> resolveSearchTypeForPagerPage(page, searchTabs) },
                        ) { page ->
                            val targetSearchType = resolveSearchTypeForPagerPage(page, searchTabs)
                            val searchSortKey: Any = when (targetSearchType) {
                                SearchType.ALL, SearchType.VIDEO -> state.searchOrder
                                SearchType.UP -> state.upOrder to state.upOrderSort
                                SearchType.LIVE -> state.liveOrder
                                SearchType.ARTICLE -> state.articleOrder
                                SearchType.PHOTO -> state.photoOrder
                                else -> Unit
                            }
                            val searchSortDirection = if (
                                targetSearchType == SearchType.UP &&
                                state.upOrderSort == SearchOrderSort.ASC
                            ) -1 else 1
                            val searchSortTransitionModifier =
                                com.android.purebilibili.core.ui.components.rememberListSortBlurTransitionModifier(
                                    sortKey = searchSortKey,
                                    scopeKey = state.searchSessionId to targetSearchType,
                                    direction = searchSortDirection,
                                    loading = state.isSearching,
                                )
                            SearchResultStateHost(
                                source = searchState,
                                searchType = targetSearchType,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(searchSortTransitionModifier),
                            ) { pageResultState ->
                                SearchResultPageContent(
                                    pageResultState = pageResultState,
                                    targetSearchType = targetSearchType,
                                    activeSearchType = state.searchType,
                                    searchSessionId = state.searchSessionId,
                                    resultGridState = resultGridState,
                                    resultListState = resultListState,
                                    scrollToTopSearchType = scrollToTopSearchType,
                                    scrollToTopRequestId = scrollToTopRequestId,
                                    appearance = SearchResultPageAppearance(
                                        singleColumn = listLayout.singleColumn,
                                        searchLayoutPolicy = searchLayoutPolicy,
                                        cardAnimationEnabled = cardAnimationEnabled,
                                        homeDurationStyle = homeDurationStyle,
                                        compactVideoStatsOnCover = compactVideoStatsOnCover,
                                        cardMotionTier = cardMotionTier,
                                        videoCardAppearance = videoCardAppearance,
                                        genericResultCardAppearance = genericResultCardAppearance,
                                        showOnlineCount = showOnlineCount,
                                        homeFeedCardStyle = homeFeedCardStyle,
                                        homeSettings = homeSettings,
                                        videoGridColumns = videoGridColumns,
                                        cardLayout = cardLayout,
                                        searchHazeEnabled = searchHazeEnabled,
                                        effectiveCardTransitionEnabled = effectiveCardTransitionEnabled,
                                        isReturningFromVideoDetail = isReturningFromVideoDetail,
                                        isQuickReturningFromVideoDetail = isQuickReturningFromVideoDetail,
                                    ),
                                    hazeState = hazeState,
                                    resultChromePadding = resultChromePadding,
                                    resultListTopPadding = resultListTopPadding,
                                    resultBottomPadding = resultBottomPadding,
                                    onLoadMore = viewModel::loadMoreResults,
                                    onRetrySearch = { viewModel.search(it, updateDraft = false) },
                                    hasActiveVideoFilters = hasActiveSearchVideoFilters(
                                        durations = state.searchDurations,
                                        videoTid = state.videoTid,
                                        pubTimeType = state.pubTimeType,
                                    ),
                                    onResetVideoFilters = viewModel::resetVideoFilters,
                                    onSwitchSearchType = viewModel::setSearchType,
                                    onWatchLater = viewModel::addToWatchLater,
                                    onNavigateSearchTarget = onNavigateSearchTarget,
                                    onVideoClick = onVideoClick,
                                    onWebClick = onWebClick,
                                    onUpClick = onUpClick,
                                    onBangumiClick = onBangumiClick,
                                    onCheeseClick = onCheeseClick,
                                    onLiveClick = onLiveClick,
                                    onTopicClick = onTopicClick,
                                    onArticleClick = onArticleClick,
                                    onUpResultClick = onUpResultClick,
                                    onBangumiResultClick = onBangumiResultClick,
                                    onSearchKeyword = submitSearch,
                                    onSearchOriginalQuery = { original ->
                                        dismissSearchKeyboardAndFocus()
                                        if (searchInputState.text.toString() != original) {
                                            searchInputState.setTextAndPlaceCursorAtEnd(original)
                                        }
                                        viewModel.searchOriginalQuery(original)
                                    },
                                )
                            }
                        }
                    }
                }
            } else {
                val searchAdaptiveInfo = com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo.current
                val useSplitLayout = shouldUseSearchSplitLayout(
                    widthDp = windowSizeClass.widthDp.value.toInt(),
                    heightSizeClass = windowSizeClass.heightSizeClass,
                    isTabletop = searchAdaptiveInfo.posture == com.android.purebilibili.core.util.AppFoldPosture.Tabletop,
                )
                val openHistoryTransfer = rememberSearchHistoryTransfer(viewModel)
                SearchLandingStateHost(
                    source = searchState,
                    historyListState = historyListState,
                    useSplitLayout = useSplitLayout,
                    layoutPolicy = searchLayoutPolicy,
                    contentTopPadding = contentTopPadding,
                    bottomPadding = resultBottomPadding,
                    onToggleHistoryRecording = viewModel::toggleSearchHistoryRecording,
                    showHotSection = showHotSection,
                    showHistorySection = showHistorySection,
                    showDiscoverSection = showDiscoverSection,
                    hotSearchEnabled = hotSearchEnabled,
                    discoverSectionEnabled = discoverSectionEnabled,
                    onToggleHotSearch = {
                        scope.launch {
                            SettingsManager.setSearchHotSectionEnabled(context, !hotSearchEnabled)
                        }
                    },
                    onToggleDiscoverSection = {
                        scope.launch {
                            SettingsManager.setSearchDiscoverSectionEnabled(
                                context,
                                !discoverSectionEnabled
                            )
                        }
                    },
                    onRefreshHot = viewModel::refreshHotSearch,
                    onOpenTrending = onOpenTrending,
                    onRefreshDiscover = viewModel::refreshDiscover,
                    onKeywordClick = { keyword ->
                        if (
                            shouldAcceptSearchLandingKeywordClick(
                                clearedAtElapsedMs = searchQueryClearedAtElapsedMs,
                                nowElapsedMs = android.os.SystemClock.elapsedRealtime(),
                            )
                        ) {
                            submitSearch(keyword)
                        }
                    },
                    historyTransfer = {
                        dismissSearchKeyboardAndFocus()
                        openHistoryTransfer()
                    },
                    onClearHistory = viewModel::clearHistory,
                    onDeleteHistory = viewModel::deleteHistory,
                    modifier = Modifier
                        .then(searchChromeSource?.modifier ?: Modifier)
                        .globalWallpaperAwareBackground()
                        .graphicsLayer { alpha = exitContentAlphaState.value }
                        .then(
                            if (searchHazeEnabled) Modifier.hazeSourceCompat(state = hazeState) else Modifier
                        )
                )
            }

            // Landing keeps an overlay search bar; results pin it in the scaffold chrome
            // so the type dock stays below it instead of sliding underneath.
            if (!state.showResults) {
            val landingChromeSurface = com.android.purebilibili.core.ui.globalWallpaperAwareChromeColor(
                AppSurfaceTokens.groupedListContainer()
            )
            BiliPaiImmersiveTopBar(
                backdrop = searchChromeBackdrop,
                enabled = immersiveSearchChrome,
                headerBlurActive = shouldUseSearchTopBarBlur && !immersiveSearchChrome,
                liquidGlassActive = effectiveLiquidGlassEnabled,
                surfaceColor = landingChromeSurface,
                iconSurfaceColor = if (immersiveSearchChrome || searchFadeActive) Color.Transparent
                else landingChromeSurface.copy(alpha = if (shouldUseSearchTopBarBlur) AppSurfaceTokens.FrostedScrimAlpha else landingChromeSurface.alpha),
                fadeEnabled = searchFadeActive,
                opaqueBackgroundFallback = !globalWallpaperVisible,
                extendBelowBounds = false,
                modifier = Modifier.align(Alignment.TopCenter),
            ) {
            val landingTopControlBackdrop = com.android.purebilibili.core.ui.blur.rememberSurfaceOverlayBackdrop(
                searchChromeBackdrop,
                com.android.purebilibili.core.ui.components.LocalAppTopBarSurfaceColor.current,
            )
            searchTopBarContent(
                searchInputState,
                SearchTopBarPlacement(
                    focusRequester = searchFocusRequester,
                    placeholder = displayedSearchHint.ifBlank {
                        stringResource(R.string.search_default_placeholder)
                    },
                    suggestedKeyword = suggestedSearchKeyword,
                    autoFocusEnabled = backEnabled && !openedWithKeyword &&
                        com.android.purebilibili.core.ui.LocalVisualWorkAllowed.current &&
                        shouldAutoFocusSearchField(
                            startupSettled = startupSettled,
                            query = searchQuery.value,
                            showResults = state.showResults,
                            autoFocusConsumed = autoFocusConsumed
                        ),
                    reducedMotionBudget = effectiveSearchMotionBudget == SearchMotionBudget.REDUCED,
                    entryMotionSpec = entryMotionSpec,
                    entryMotionKey = entryMotionKey,
                    exitMotionSpec = exitMotionSpec,
                    exitMotionKey = exitMotionKey,
                    liquidGlassEnabled = effectiveLiquidGlassEnabled,
                    miuixBackdrop = landingTopControlBackdrop,
                    includeStatusBarPadding = true,
                    isSearching = state.isSearching,
                    verticalPaddingDp = topBarVerticalPaddingDp,
                    modifier = Modifier
                        .then(
                            if (!immersiveSearchChrome && shouldUseSearchTopBarBlur) {
                                Modifier.unifiedBlur(
                                    hazeState = hazeState,
                                    surfaceType = com.android.purebilibili.core.ui.blur.BlurSurfaceType.HEADER,
                                    isScrolling = isSearchResultsScrolling,
                                    forceLowBudget = forceLowBudgetSearchHeaderBlur
                                )
                            } else {
                                Modifier
                            }
                        )
                        .background(
                            if (immersiveSearchChrome || searchFadeActive || shouldUseSearchTopBarBlur) {
                                Color.Transparent
                            } else {
                                searchTopBarHeaderColor
                            }
                        ),
                ),
                null,
                searchTopBarCallbacks,
            )

            }
            }

            AppLiquidGlassBackToTopButton(
                visible = backToTopButtonEnabled && shouldShowBackToTop,
                statusBarCanScroll = {
                    state.showResults && !searchPagerState.isScrollInProgress &&
                        if (state.searchType.usesSearchResultGrid()) {
                            resultGridState.canScrollBackward
                        } else {
                            resultListState.canScrollBackward
                        }
                },
                onClick = {
                    scope.launch {
                        animateSearchHeaderOffsetTo(0f)
                        if (state.searchType.usesSearchResultGrid()) {
                            resultGridState.animateScrollToTop(fast = true)
                        } else {
                            resultListState.animateScrollToTop(fast = true)
                        }
                    }
                },
                backdrop = searchChromeBackdrop,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(
                        end = 20.dp,
                        bottom = resultBottomPadding + 12.dp
                    ),
            )

            SearchSuggestionsHost(
                source = searchState,
                enabled = searchFieldFocused,
                onSuggestionClick = submitSearch,
                onFillQuery = { filled ->
                    searchInputState.setTextAndPlaceCursorAtEnd(filled)
                    updateSearchQuery(filled)
                },
                onUpDirectClick = { suggestion ->
                    dismissSearchKeyboardAndFocus()
                    viewModel.dismissSuggestions()
                    val roomId = suggestion.roomId
                    val uid = suggestion.uid
                    when {
                        suggestion.isLive && roomId != null && roomId > 0L ->
                            onLiveClick(roomId, suggestion.keyword, suggestion.keyword)
                        uid != null && uid > 0L -> onUpClick(uid)
                        else -> submitSearch(suggestion.keyword)
                    }
                },
                onPgcDirectClick = { suggestion ->
                    dismissSearchKeyboardAndFocus()
                    viewModel.dismissSuggestions()
                    val seasonId = suggestion.seasonId
                    if (seasonId != null && seasonId > 0L) {
                        onBangumiClick(seasonId)
                    } else {
                        submitSearch(suggestion.keyword)
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = contentTopPadding),
                // 两种联想样式均遵循当前液态玻璃设置。
                glassEnabled = effectiveLiquidGlassEnabled,
                backdrop = searchChromeBackdrop,
                tuning = com.android.purebilibili.feature.home.components.LocalLiquidGlassRenderConfig.current.tuning,
                darkTheme = com.android.purebilibili.core.ui.isAppInDarkTheme(),
                onDismiss = { viewModel.dismissSuggestions() },
                // 开启「紧凑型搜索联想框」后回到锚定输入框下方、宽度约等于输入框的圆角下拉框。
                compactStyleEnabled = compactSuggestionStyleEnabled,
                // 仅开关开启时才读取输入框坐标，避免关闭态为滚动中的位置变化重复重组。
                anchorBounds = if (compactSuggestionStyleEnabled) searchInputBounds else null,
                glassDropdownModifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .padding(top = contentTopPadding + 6.dp)
                    .padding(horizontal = searchLayoutPolicy.resultHorizontalPaddingDp.dp)
                    .align(Alignment.TopCenter)
                    .responsiveContentWidth(),
            )
        }
    }
}

private class SearchTopBarPlacement(
    val focusRequester: androidx.compose.ui.focus.FocusRequester,
    val placeholder: String,
    val suggestedKeyword: String,
    val autoFocusEnabled: Boolean,
    val reducedMotionBudget: Boolean,
    val entryMotionSpec: SearchEntryMotionSpec?,
    val entryMotionKey: Int,
    val exitMotionSpec: SearchEntryMotionSpec?,
    val exitMotionKey: Int,
    val liquidGlassEnabled: Boolean,
    val miuixBackdrop: MiuixBackdrop?,
    val includeStatusBarPadding: Boolean,
    val verticalPaddingDp: Int,
    val modifier: Modifier,
    val isSearching: Boolean = false,
)

private class SearchTopBarCallbacks(
    val onBack: () -> Unit,
    val onSearch: (String) -> Unit,
    val onClearQuery: () -> Unit,
    val onFocusChanged: (Boolean) -> Unit,
    val onEntryMotionFinished: (Int) -> Unit,
    val onExitMotionFinished: (Int) -> Unit,
    val isScrollInProgressProvider: () -> Boolean,
    val onInputBoundsChanged: (androidx.compose.ui.geometry.Rect) -> Unit,
)

// 气泡化历史记录：中性 InputChip（AppInputChip），视觉跟随主题层。
@Composable
fun HistoryChip(
    keyword: String,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val clearIcon = rememberAppClearIcon()
    val deleteLabel = stringResource(R.string.common_delete)
    AppInputChip(
        selected = false,
        onClick = onClick,
        label = {
            AppText(
                text = keyword,
                color = AppContentColors.primaryText(),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        trailingIcon = {
            AppIconButton(
                onClick = onDelete,
                modifier = Modifier.size(24.dp)
            ) {
                AppIcon(
                    clearIcon,
                    contentDescription = deleteLabel,
                    tint = AppContentColors.secondaryText().copy(0.5f),
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    )
}

/**
 *  快捷分类入口
 */
@Composable
fun QuickCategory(
    emoji: String,
    label: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .appActionClickable { onClick() }
            .heightIn(min = 48.dp)
            .padding(8.dp)
    ) {
        AppText(text = emoji, style = MaterialTheme.typography.headlineSmall)
        AppText(text = label, style = MaterialTheme.typography.bodySmall, color = AppContentColors.primaryText())
    }
}

// ============================================================================================
// 📱 搜索模块组件提取 (用于平板适配)
// ============================================================================================

/**
 * 💎 搜索发现 / 推荐板块
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchDiscoverySection(
    title: String,
    list: List<String>,
    onItemClick: (String) -> Unit,
    onRefresh: () -> Unit
) {
    Column {
        //  搜索发现 / 个性化推荐
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppText(
                    "💎",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.width(6.dp))
                AppText(
                    title, //  使用动态标题
                    style = MaterialTheme.typography.titleMedium,
                    color = AppContentColors.primaryText()
                )
            }

            // 刷新按钮
            AppTextButton(onClick = onRefresh) {
                AppText(
                    stringResource(R.string.search_shuffle),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText()
                )
            }
        }

        // 动态发现内容
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            list.forEach { keyword -> //  使用动态列表
                AppSurface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = AppShapes.container(ContainerLevel.Chip),
                    modifier = Modifier.appActionClickable { onItemClick(keyword) }
                ) {
                    AppText(
                        keyword,
                        style = MaterialTheme.typography.labelMedium,
                        color = AppContentColors.primaryText(),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

/**
 * 🔥 热门搜索板块
 */
@Composable
fun SearchHotSection(
    hotList: List<HotItem>,
    hotSearchEnabled: Boolean,
    hotColumns: Int = 2,
    onToggleHotSearch: () -> Unit,
    onItemClick: (String) -> Unit
) {
    val showHotBody = shouldShowSearchHotSection(
        hotItemCount = hotList.size,
        hotSearchEnabled = hotSearchEnabled
    )
    if (shouldShowSearchHotHeader(hotList.size, hotSearchEnabled)) {
        Column {
            //  热搜标题
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppText(
                        "", // 🔥
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    AppText(
                        stringResource(R.string.search_hot_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = AppContentColors.primaryText()
                    )
                }
                AppSurface(
                    onClick = onToggleHotSearch,
                    shape = AppShapes.container(ContainerLevel.Card),
                    color = if (hotSearchEnabled) {
                        AppContentColors.accent().copy(alpha = 0.14f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                    }
                ) {
                    AppText(
                        text = stringResource(if (hotSearchEnabled) R.string.search_hot_on else R.string.search_hot_off),
                        color = if (hotSearchEnabled) {
                            AppContentColors.accent()
                        } else {
                            AppContentColors.secondaryText()
                        },
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            if (showHotBody) {
                //  热搜列表 (动态布局)
                val safeColumns = hotColumns.coerceAtLeast(1)
                val displayList = hotList.take(20)

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    displayList.chunked(safeColumns).forEachIndexed { rowIndex, rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowItems.forEachIndexed { indexInRow, hotItem ->
                                val globalIndex = rowIndex * safeColumns + indexInRow
                                val isTop3 = globalIndex < 3

                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .appActionClickable { onItemClick(hotItem.keyword) },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // 排名序号
                                    AppText(
                                        text = "${globalIndex + 1}",
                                        style = com.android.purebilibili.core.ui.appCompactChipBaseTextStyle(),
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                        color = if (isTop3) AppContentColors.accent() else AppContentColors.secondaryText().copy(alpha = 0.5f),
                                        modifier = Modifier.width(24.dp)
                                    )

                                    // 标题
                                    AppText(
                                        text = hotItem.show_name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = AppContentColors.primaryText(),
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                }
                            }
                            // 如果不足一行，补空位占位
                            if (rowItems.size < safeColumns) {
                                Spacer(modifier = Modifier.weight((safeColumns - rowItems.size).toFloat()))
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

/**
 * Search type tabs — same interaction model as home top tabs:
 * floating capsule follows [PagerState.currentPage] + [PagerState.currentPageOffsetFraction]
 * and can be interrupted mid-swipe / mid-animate.
 */
/** PiliPlus 同款分类计数标签:未加载(-1/null)只显示名称,超过 99 显示 99+。 */
internal fun resolveSearchTypeTabLabel(displayName: String, count: Int?): String =
    resolveAppCountedTabLabel(displayName, count)

internal fun resolveSearchTypeTabMeasurementLabel(type: SearchType, count: Int?): String =
    requireNotNull(appCountedTabOption(type, type.displayName, count).measurementLabel)

@Composable
private fun SearchResultTypeTabRow(
    tabs: List<SearchType>,
    pagerState: PagerState,
    counts: Map<SearchType, Int>,
    onTabClick: (Int, SearchType) -> Unit,
    miuixBackdrop: MiuixBackdrop? = null,
) {
    val componentSpacing = resolveSearchComponentSpacingSpec(LocalAppUiStyle.current)
    if (tabs.isEmpty()) return
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val selectedIndex = pagerState.tabSelectedPage.coerceIn(0, tabs.lastIndex)
    val tabLabels = remember(tabs, counts) {
        tabs.map { type ->
            resolveSearchTypeTabLabel(type.displayName, counts[type])
        }
    }
    val glassMeasurementLabels = remember(tabs, counts) {
        tabs.map { type ->
            resolveSearchTypeTabMeasurementLabel(type, counts[type])
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = componentSpacing.resultRailHorizontalPaddingDp.dp,
                vertical = componentSpacing.rowVerticalPaddingDp.dp,
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        val viewportWidthDp = maxWidth.value.roundToInt()
        val useScrollableRail = shouldScrollSearchTypeTabs(
            itemCount = tabs.size,
            viewportWidthDp = viewportWidthDp
        )
        val itemWidthDp = resolveSearchTypeTabAdaptiveItemWidthDp(
            itemCount = tabs.size,
            viewportWidthDp = viewportWidthDp
        )
        val itemWidth = itemWidthDp.dp
        val viewportWidthPx = with(density) { maxWidth.toPx() }
        val itemWidthPx = with(density) { itemWidth.toPx() }
        val containerHorizontalPaddingPx = with(density) { AppSpacingTokens.ExtraSmall.toPx() }
        val dragFollowEdgePaddingPx = with(density) { 12.dp.toPx() }


        KeepScrollableTabSelectionVisible(
            scrollState = scrollState,
            selectedIndex = if (useScrollableRail) selectedIndex else 0,
            itemWidthPx = itemWidthPx,
            contentPaddingPx = containerHorizontalPaddingPx,
            // Glide with the indicator (page + fraction) while the pager is moving; settle when idle.
            focusPosition = {
                if (useScrollableRail) {
                    pagerState.tabIndicatorPosition
                } else {
                    0f
                }
            },
            continuousFollow = { useScrollableRail && pagerState.isScrollInProgress },
        )

        BottomBarLiquidSegmentedControl(
            items = tabLabels,
            // 异步计数只更新文字，槽位和指示器保持同一测量基准。
            liquidGlassMeasurementLabels = glassMeasurementLabels,
            liquidGlassIndicatorMeasurementLabels = glassMeasurementLabels,
            liquidGlassAdaptIndicatorToLabel = true,
            liquidGlassAnimateLabelWidthChanges = false,
            liquidGlassAllowHorizontalOverflow = false,
            // Both renderers center on wide devices; each keeps its own sizing and indicator style.
            centerGlassContent = LocalWindowSizeClass.current.let { it.isTabletDevice && it.isTablet },
            centerNativeContent = LocalWindowSizeClass.current.let { it.isTabletDevice && it.isTablet },
            selectedIndex = selectedIndex,
            onSelected = { index ->
                tabs.getOrNull(index)?.let { onTabClick(index, it) }
            },
            itemWidth = itemWidth.takeIf { useScrollableRail },
            height = AppChromeSizeTokens.BottomBarMatchedSegmentedControlHeightDp.dp,
            indicatorHeight = AppChromeSizeTokens.BottomBarMatchedSegmentedIndicatorHeightDp.dp,
            labelFontSize = MaterialTheme.typography.labelMedium.fontSize,
            allowNativeLabelOverflow = true,
            nativeIndicatorPresentation = AppTabRowIndicatorPresentation.TONAL_PILL,
            miuixBackdrop = miuixBackdrop,
            liquidGlassEffectsEnabled = true,
            tapPressRefractionEnabled = !useScrollableRail,
            dragSelectionEnabled = tabs.size > 1,
            indicatorPositionProvider = {
                pagerState.tabIndicatorPosition
            },
            isScrollInProgressProvider = { pagerState.isScrollInProgress },
            externalPagerMotionEffectsEnabled = true,
            onIndicatorPositionChanged = { position ->
                // Continuous pager motion is owned by KeepScrollableTabSelectionVisible lock-step.
                // Edge-follow remains only for idle indicator nudges so the two never fight.
                if (useScrollableRail && !pagerState.isScrollInProgress) {
                    scrollState.dispatchRawDelta(
                        resolveSearchTypeTabDragScrollDeltaPx(
                            indicatorPosition = position,
                            itemWidthPx = itemWidthPx,
                            viewportWidthPx = viewportWidthPx,
                            currentScrollPx = scrollState.value.toFloat(),
                            containerHorizontalPaddingPx = containerHorizontalPaddingPx,
                            edgePaddingPx = dragFollowEdgePaddingPx
                        )
                    )
                }
            },
            modifier = if (useScrollableRail) {
                // 横向收口在搜索 dock 壳内，纵向保留玻璃指示器按压/滑动光学余量，避免上下被切平。
                Modifier.liquidDockScrollViewport(
                    scrollState = scrollState,
                    verticalOverflow = AppChromeSizeTokens.MinimumTouchTarget,
                    allowNativeOverflow = true,
                )
            } else {
                Modifier.fillMaxWidth()
            },
            scrollState = scrollState.takeIf { useScrollableRail },
        )
    }
}

@Composable
internal fun rememberSearchHighlightedTitle(video: VideoItem): androidx.compose.ui.text.AnnotatedString? {
    val highlightColor = AppContentColors.accent()
    return remember(video.searchHighlightedTitle, highlightColor) {
        val segments = resolveSearchHighlightedTextSegments(video.searchHighlightedTitle)
        if (segments.none { it.highlighted }) {
            null
        } else {
            buildAnnotatedString {
                segments.forEach { segment ->
                    if (segment.highlighted) {
                        pushStyle(
                            SpanStyle(
                                color = highlightColor,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                        append(segment.text)
                        pop()
                    } else {
                        append(segment.text)
                    }
                }
            }
        }
    }
}

/**
 *  搜索筛选条件栏
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchFilterBar(
    currentType: SearchType,
    currentOrder: SearchOrder,
    currentDurations: Set<SearchDuration>,
    currentVideoTid: Int,
    currentUpOrder: SearchUpOrder,
    currentUpOrderSort: SearchOrderSort,
    currentUpUserType: SearchUserType,
    currentLiveOrder: SearchLiveOrder,
    currentArticleOrder: SearchOrder,
    currentArticleCategory: SearchArticleCategory,
    currentPhotoOrder: SearchOrder,
    currentPhotoCategory: SearchPhotoCategory,
    onOrderChange: (SearchOrder) -> Unit,
    onDurationToggle: (SearchDuration) -> Unit,
    onVideoTidChange: (Int) -> Unit,
    onUpOrderChange: (SearchUpOrder) -> Unit,
    onUpOrderSortChange: (SearchOrderSort) -> Unit,
    onUpUserTypeChange: (SearchUserType) -> Unit,
    onLiveOrderChange: (SearchLiveOrder) -> Unit,
    onArticleOrderChange: (SearchOrder) -> Unit,
    onArticleCategoryChange: (SearchArticleCategory) -> Unit,
    onPhotoOrderChange: (SearchOrder) -> Unit,
    onPhotoCategoryChange: (SearchPhotoCategory) -> Unit
) {
    var showOrderMenu by remember { mutableStateOf(false) }
    var showDurationMenu by remember { mutableStateOf(false) }
    var showVideoTidMenu by remember { mutableStateOf(false) }
    var showUpOrderMenu by remember { mutableStateOf(false) }
    var showUpOrderSortMenu by remember { mutableStateOf(false) }
    var showUpUserTypeMenu by remember { mutableStateOf(false) }
    var showLiveOrderMenu by remember { mutableStateOf(false) }
    var showArticleOrderMenu by remember { mutableStateOf(false) }
    var showArticleCategoryMenu by remember { mutableStateOf(false) }
    var showPhotoOrderMenu by remember { mutableStateOf(false) }
    var showPhotoCategoryMenu by remember { mutableStateOf(false) }

    val videoTidOptions = listOf(
            0 to stringResource(R.string.search_zone_all_sections),
            1 to stringResource(R.string.search_zone_animation),
            3 to stringResource(R.string.search_zone_music),
            4 to stringResource(R.string.search_zone_games),
            5 to stringResource(R.string.search_zone_entertainment),
            36 to stringResource(R.string.search_zone_technology),
            119 to stringResource(R.string.search_zone_kichiku),
            160 to stringResource(R.string.search_zone_life),
            181 to stringResource(R.string.search_zone_film_tv)
    )
    val selectedVideoTidName = videoTidOptions.find { it.first == currentVideoTid }?.second
        ?: stringResource(R.string.search_zone_unavailable, currentVideoTid)
    val filterControls = remember(currentType, currentUpOrder) {
        resolveSearchFilterControls(
            currentType = currentType,
            currentUpOrder = currentUpOrder
        )
    }
    if (filterControls.isEmpty()) return

    val useMiuixPresentation = LocalAppUiStyle.current == AppUiStyle.MIUIX
    val filterRowPadding = if (useMiuixPresentation) {
        Modifier.padding(horizontal = AppSpacingTokens.Large, vertical = AppSpacingTokens.Small)
    } else {
        Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
    }
    val chipSpacing = if (useMiuixPresentation) 9.dp else 10.dp
    val centerWideFilters = LocalWindowSizeClass.current.let { it.isTabletDevice && it.isTablet }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(filterRowPadding)
    ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(
                    chipSpacing,
                    if (centerWideFilters) Alignment.CenterHorizontally else Alignment.Start,
                ),
                verticalArrangement = Arrangement.spacedBy(if (useMiuixPresentation) AppSpacingTokens.Small else 8.dp)
            ) {
                if (SearchFilterControl.VIDEO_ORDER in filterControls) {
                com.android.purebilibili.core.ui.components.AppGlassMenuAnchor(onOpen = { showOrderMenu = true }) {
                    FilterMenuChip(
                        text = localizedSearchOrderLabel(currentOrder),
                        highlighted = currentOrder != SearchOrder.TOTALRANK,
                        onClick = { showOrderMenu = true }
                    )
                    AppDropdownMenu(
                        expanded = showOrderMenu,
                        onDismissRequest = { showOrderMenu = false }
                    ) {
                        resolveSearchVideoOrderOptions().forEach { order ->
                            AppDropdownMenuItem(
                                text = { AppText(localizedSearchOrderLabel(order)) },
                                onClick = {
                                    onOrderChange(order)
                                    showOrderMenu = false
                                }
                            )
                        }
                    }
                }
                }

                if (SearchFilterControl.VIDEO_DURATION in filterControls) {
                com.android.purebilibili.core.ui.components.AppGlassMenuAnchor(onOpen = { showDurationMenu = true }) {
                    FilterMenuChip(
                        text = resolveSearchDurationFilterLabel(currentDurations),
                        highlighted = currentDurations.isNotEmpty(),
                        onClick = { showDurationMenu = true }
                    )
                    AppDropdownMenu(
                        expanded = showDurationMenu,
                        onDismissRequest = { showDurationMenu = false }
                    ) {
                        SearchDuration.entries.forEach { duration ->
                            val selected = if (duration == SearchDuration.ALL) {
                                currentDurations.isEmpty()
                            } else {
                                duration in currentDurations
                            }
                            AppDropdownMenuItem(
                                text = { AppText(duration.displayName) },
                                dismissOnClick = false,
                                leadingIcon = {
                                    AppCheckbox(
                                        checked = selected,
                                        onCheckedChange = null
                                    )
                                },
                                onClick = {
                                    onDurationToggle(duration)
                                }
                            )
                        }
                    }
                }
                }

                if (SearchFilterControl.VIDEO_TID in filterControls) {
                com.android.purebilibili.core.ui.components.AppGlassMenuAnchor(onOpen = { showVideoTidMenu = true }) {
                    FilterMenuChip(
                        text = selectedVideoTidName,
                        highlighted = currentVideoTid != 0,
                        onClick = { showVideoTidMenu = true }
                    )
                    AppDropdownMenu(
                        expanded = showVideoTidMenu,
                        onDismissRequest = { showVideoTidMenu = false }
                    ) {
                        videoTidOptions.forEach { (tid, name) ->
                            AppDropdownMenuItem(
                                text = { AppText(name) },
                                onClick = {
                                    onVideoTidChange(tid)
                                    showVideoTidMenu = false
                                }
                            )
                        }
                    }
                }
                }

                if (SearchFilterControl.UP_ORDER in filterControls) {
                com.android.purebilibili.core.ui.components.AppGlassMenuAnchor(onOpen = { showUpOrderMenu = true }) {
                    FilterMenuChip(
                        text = currentUpOrder.displayName,
                        highlighted = currentUpOrder != SearchUpOrder.DEFAULT,
                        onClick = { showUpOrderMenu = true }
                    )
                    AppDropdownMenu(
                        expanded = showUpOrderMenu,
                        onDismissRequest = { showUpOrderMenu = false }
                    ) {
                        SearchUpOrder.entries.forEach { order ->
                            AppDropdownMenuItem(
                                text = { AppText(order.displayName) },
                                selected = order == currentUpOrder,
                                onClick = {
                                    onUpOrderChange(order)
                                    showUpOrderMenu = false
                                }
                            )
                        }
                    }
                }
                }

                if (SearchFilterControl.UP_ORDER_SORT in filterControls) {
                    com.android.purebilibili.core.ui.components.AppGlassMenuAnchor(onOpen = { showUpOrderSortMenu = true }) {
                        FilterMenuChip(
                            text = currentUpOrderSort.displayName,
                            highlighted = true,
                            onClick = { showUpOrderSortMenu = true }
                        )
                        AppDropdownMenu(
                            expanded = showUpOrderSortMenu,
                            onDismissRequest = { showUpOrderSortMenu = false }
                        ) {
                            SearchOrderSort.entries.forEach { sort ->
                                AppDropdownMenuItem(
                                    text = { AppText(sort.displayName) },
                                    onClick = {
                                        onUpOrderSortChange(sort)
                                        showUpOrderSortMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                if (SearchFilterControl.UP_USER_TYPE in filterControls) {
                com.android.purebilibili.core.ui.components.AppGlassMenuAnchor(onOpen = { showUpUserTypeMenu = true }) {
                    FilterMenuChip(
                        text = if (currentUpUserType == SearchUserType.ALL) {
                            stringResource(R.string.search_user_type)
                        } else {
                            resolveSearchUpUserTypeFilterLabel(currentUpUserType)
                        },
                        highlighted = currentUpUserType != SearchUserType.ALL,
                        onClick = { showUpUserTypeMenu = true }
                    )
                    AppDropdownMenu(
                        expanded = showUpUserTypeMenu,
                        onDismissRequest = { showUpUserTypeMenu = false }
                    ) {
                        SearchUserType.entries.forEach { userType ->
                            AppDropdownMenuItem(
                                text = { AppText(userType.displayName) },
                                onClick = {
                                    onUpUserTypeChange(userType)
                                    showUpUserTypeMenu = false
                                }
                            )
                        }
                    }
                }
                }

                if (SearchFilterControl.LIVE_ORDER in filterControls) {
                    com.android.purebilibili.core.ui.components.AppGlassMenuAnchor(onOpen = { showLiveOrderMenu = true }) {
                        FilterMenuChip(
                            text = currentLiveOrder.displayName,
                            highlighted = currentLiveOrder != SearchLiveOrder.ONLINE,
                            onClick = { showLiveOrderMenu = true }
                        )
                        AppDropdownMenu(
                            expanded = showLiveOrderMenu,
                            onDismissRequest = { showLiveOrderMenu = false }
                        ) {
                            SearchLiveOrder.entries.forEach { order ->
                                AppDropdownMenuItem(
                                    text = { AppText(order.displayName) },
                                    selected = order == currentLiveOrder,
                                    onClick = {
                                        onLiveOrderChange(order)
                                        showLiveOrderMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                if (SearchFilterControl.ARTICLE_ORDER in filterControls) {
                    SearchOrderMenu(
                        current = currentArticleOrder,
                        expanded = showArticleOrderMenu,
                        options = SearchOrder.entries,
                        onExpandedChange = { showArticleOrderMenu = it },
                        onSelected = onArticleOrderChange
                    )
                }

                if (SearchFilterControl.ARTICLE_CATEGORY in filterControls) {
                    val articleCategoryOptions = remember { SearchArticleCategory.entries.map { it.displayName } }
                    SearchCategoryMenu(
                        label = currentArticleCategory.displayName,
                        highlighted = currentArticleCategory != SearchArticleCategory.ALL,
                        expanded = showArticleCategoryMenu,
                        options = articleCategoryOptions,
                        onExpandedChange = { showArticleCategoryMenu = it },
                        onSelected = { index ->
                            SearchArticleCategory.entries.getOrNull(index)?.let(onArticleCategoryChange)
                        }
                    )
                }

                if (SearchFilterControl.PHOTO_ORDER in filterControls) {
                    val photoOrderOptions = remember { SearchOrder.entries.filter { it != SearchOrder.ATTENTION } }
                    SearchOrderMenu(
                        current = currentPhotoOrder,
                        expanded = showPhotoOrderMenu,
                        options = photoOrderOptions,
                        onExpandedChange = { showPhotoOrderMenu = it },
                        onSelected = onPhotoOrderChange
                    )
                }

                if (SearchFilterControl.PHOTO_CATEGORY in filterControls) {
                    val photoCategoryOptions = remember { SearchPhotoCategory.entries.map { it.displayName } }
                    SearchCategoryMenu(
                        label = currentPhotoCategory.displayName,
                        highlighted = currentPhotoCategory != SearchPhotoCategory.ALL,
                        expanded = showPhotoCategoryMenu,
                        options = photoCategoryOptions,
                        onExpandedChange = { showPhotoCategoryMenu = it },
                        onSelected = { index ->
                            SearchPhotoCategory.entries.getOrNull(index)?.let(onPhotoCategoryChange)
                        }
                    )
                }
        }
    }
}

@Composable
private fun SearchOrderMenu(
    current: SearchOrder,
    expanded: Boolean,
    options: List<SearchOrder>,
    onExpandedChange: (Boolean) -> Unit,
    onSelected: (SearchOrder) -> Unit
) {
    com.android.purebilibili.core.ui.components.AppGlassMenuAnchor(onOpen = { onExpandedChange(true) }) {
        FilterMenuChip(
            text = current.displayName,
            highlighted = current != SearchOrder.TOTALRANK,
            onClick = { onExpandedChange(true) }
        )
        AppDropdownMenu(expanded = expanded, onDismissRequest = { onExpandedChange(false) }) {
            options.forEach { order ->
                AppDropdownMenuItem(
                    text = { AppText(order.displayName) },
                    selected = order == current,
                    onClick = {
                        onSelected(order)
                        onExpandedChange(false)
                    }
                )
            }
        }
    }
}

@Composable
private fun SearchCategoryMenu(
    label: String,
    highlighted: Boolean,
    expanded: Boolean,
    options: List<String>,
    onExpandedChange: (Boolean) -> Unit,
    onSelected: (Int) -> Unit
) {
    com.android.purebilibili.core.ui.components.AppGlassMenuAnchor(onOpen = { onExpandedChange(true) }) {
        FilterMenuChip(label, highlighted) { onExpandedChange(true) }
        AppDropdownMenu(expanded = expanded, onDismissRequest = { onExpandedChange(false) }) {
            options.forEachIndexed { index, option ->
                AppDropdownMenuItem(
                    text = { AppText(option) },
                    onClick = {
                        onSelected(index)
                        onExpandedChange(false)
                    }
                )
            }
        }
    }
}

@Composable
private fun FilterMenuChip(
    text: String,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    val chevronIcon = rememberAppChevronDownIcon()
    AppFilterChip(
        selected = highlighted,
        onClick = onClick,
        label = {
            AppText(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 2,
                softWrap = true,
                overflow = TextOverflow.Ellipsis
            )
        },
        trailingIcon = {
            AppIcon(
                chevronIcon,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
        }
    )
}

@Composable
private fun rememberSearchResultWallpaperBackgroundModifier(
    shape: Shape,
    baseColor: Color,
    enabled: Boolean,
): Pair<Modifier, Boolean> {
    if (!enabled) return Modifier to false
    val wallpaperPalette = com.android.purebilibili.feature.home.components.cards.LocalWallpaperPalette.current
    val fixedCardBlur = com.android.purebilibili.feature.home.components.cards.LocalHomeCardFixedBlurEnabled.current
    val dynamicTintEnabled =
        com.android.purebilibili.feature.home.components.cards.LocalHomeCardDynamicTintEnabled.current && !fixedCardBlur
    val frostedGlassEnabled =
        com.android.purebilibili.feature.home.components.cards.LocalHomeCardFrostedGlassEnabled.current
    val useFrosted = frostedGlassEnabled || fixedCardBlur
    if (!dynamicTintEnabled && !useFrosted) return Modifier to false

    val cachedWallpaperBlur = wallpaperPalette?.blurredViewport
    val titleColor = AppContentColors.primaryText()
    val subtitleColor = AppContentColors.secondaryText()
    val screenHeightPx = with(LocalDensity.current) {
        LocalConfiguration.current.screenHeightDp.dp.toPx()
    }
    val surfacePalette = if (dynamicTintEnabled && wallpaperPalette != null) {
        remember(wallpaperPalette, baseColor, titleColor, subtitleColor, useFrosted, cachedWallpaperBlur?.colorBounds) {
            com.android.purebilibili.feature.home.components.cards.resolveWallpaperCardSurfacePalette(
                palette = wallpaperPalette,
                defaultContainerColor = baseColor,
                titleColor = titleColor,
                subtitleColor = subtitleColor,
                frostedGlassEnabled = useFrosted,
                isDataSaverActive = false,
                backdropColorBounds = cachedWallpaperBlur?.colorBounds,
            )
        }
    } else null
    val neutralFrostedPlate = if (surfacePalette == null && useFrosted) {
        remember(baseColor, titleColor, subtitleColor, cachedWallpaperBlur?.colorBounds) {
            com.android.purebilibili.feature.home.components.cards.resolveNeutralFrostedCardTint(
                defaultContainerColor = baseColor,
                titleColor = titleColor,
                subtitleColor = subtitleColor,
                backdropColorBounds = cachedWallpaperBlur?.colorBounds,
            )
        }
    } else null

    val realtimeSurface = if (cachedWallpaperBlur == null && useFrosted) {
        com.android.purebilibili.core.ui.components.wallpaperMediaCardSurface(
            containerColor = baseColor,
            shape = shape,
            enabled = true,
        )
    } else null
    val hasBlurBacking = cachedWallpaperBlur != null ||
        (realtimeSurface != null && realtimeSurface.modifier !== Modifier)

    // 模糊不可用且关闭动态取色时保持原生中性实色，不透出未模糊的壁纸。
    if (!hasBlurBacking && surfacePalette == null) return Modifier to false

    val cardCoordinates = remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
    val backdropModifier = when {
        cachedWallpaperBlur != null -> Modifier
            .clip(shape)
            .wallpaperCardBlurSample(cachedWallpaperBlur, wallpaperCoordinates = null)
        realtimeSurface != null && realtimeSurface.modifier !== Modifier -> realtimeSurface.modifier
        else -> Modifier.clip(shape)
    }
    val tintModifier = Modifier
        .onGloballyPositioned { cardCoordinates.value = it }
        .drawBehind {
            val plateColor = when {
                surfacePalette != null -> {
                    val coords = cardCoordinates.value
                    val yFraction = if (coords != null && coords.isAttached && screenHeightPx > 0f) {
                        (coords.positionInRoot().y / screenHeightPx).coerceIn(0f, 1f)
                    } else 0.5f
                    com.android.purebilibili.feature.home.components.cards.interpolateWallpaperColor(
                        surfacePalette,
                        yFraction,
                    )
                }
                neutralFrostedPlate != null -> neutralFrostedPlate
                realtimeSurface != null -> realtimeSurface.containerColor
                else -> baseColor
            }
            drawRect(plateColor)
        }
    return (backdropModifier.then(tintModifier)) to hasBlurBacking
}

@Composable
private fun SearchResultCardSurface(
    appearance: SearchResultCardAppearance,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    navigationTarget: BiliPaiNavKey? = null,
    content: @Composable () -> Unit
) {
    val surfaceSpec = rememberContentCardSurfaceSpec()
    val shape = AppShapes.borderedContainer(surfaceSpec.cornerLevel)
    val baseColor = if (surfaceSpec.usesTonalContainerTreatment) {
        AppSurfaceTokens.surfaceContainer()
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = appearance.containerAlpha)
    }
    val wallpaperVisible = LocalGlobalWallpaperBackdropVisible.current
    val (wallpaperModifier, hasWallpaperBlur) = rememberSearchResultWallpaperBackgroundModifier(
        shape = shape,
        baseColor = baseColor,
        enabled = wallpaperVisible,
    )
    val usesWallpaperSurface = wallpaperModifier !== Modifier
    val color = if (usesWallpaperSurface) Color.Transparent else baseColor
    val isDarkSurface = AppSurfaceTokens.chromeBackground().luminance() < 0.5f
    val border = when {
        usesWallpaperSurface && hasWallpaperBlur -> {
            androidx.compose.foundation.BorderStroke(
                0.6.dp,
                Color.White.copy(alpha = if (isDarkSurface) 0.14f else 0.30f)
            )
        }
        surfaceSpec.usesTonalContainerTreatment -> {
            androidx.compose.foundation.BorderStroke(
                surfaceSpec.borderWidthDp.dp,
                AppSurfaceTokens.divider().copy(alpha = surfaceSpec.borderAlpha)
            )
        }
        appearance.borderAlpha > 0f -> {
            androidx.compose.foundation.BorderStroke(
                0.8.dp,
                Color.White.copy(alpha = appearance.borderAlpha)
            )
        }
        else -> null
    }
    val resolvedTonalElevation = when {
        usesWallpaperSurface -> 0.dp
        surfaceSpec.usesTonalContainerTreatment -> surfaceSpec.tonalElevationDp.dp
        else -> appearance.tonalElevationDp.dp
    }
    val resolvedShadowElevation = when {
        usesWallpaperSurface -> 0.dp
        surfaceSpec.usesTonalContainerTreatment -> surfaceSpec.shadowElevationDp.dp
        else -> appearance.shadowElevationDp.dp
    }
    if (onClick != null) {
        val control = navigationTarget?.let { rememberSystemWindowNavigationControl(it, shape, onClick) }
        AppSurface(
            modifier = modifier
                .fillMaxWidth()
                .then(wallpaperModifier)
                .adaptiveCardHoverEffect(shape = shape)
                .then(control?.modifier ?: Modifier),
            onClick = control?.onClick ?: onClick,
            color = color,
            shape = shape,
            tonalElevation = resolvedTonalElevation,
            shadowElevation = resolvedShadowElevation,
            border = border
        ) {
            content()
        }
    } else {
        AppSurface(
            modifier = modifier
                .fillMaxWidth()
                .then(wallpaperModifier),
            color = color,
            shape = shape,
            tonalElevation = resolvedTonalElevation,
            shadowElevation = resolvedShadowElevation,
            border = border
        ) {
            content()
        }
    }
}

private enum class SearchResultTextRole {
    DENSE_TITLE,
    TITLE,
    BODY,
    METADATA,
    BADGE,
}

@Composable
private fun SearchResultText(
    text: String,
    role: SearchResultTextRole,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    minLines: Int = 1,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    val style = when (role) {
        SearchResultTextRole.DENSE_TITLE -> MaterialTheme.typography.bodySmall
        SearchResultTextRole.TITLE -> MaterialTheme.typography.titleSmall
        SearchResultTextRole.BODY -> MaterialTheme.typography.bodySmall
        SearchResultTextRole.METADATA -> MaterialTheme.typography.labelMedium
        SearchResultTextRole.BADGE -> MaterialTheme.typography.labelSmall
    }
    AppText(
        text = text,
        modifier = modifier,
        color = color,
        style = style,
        fontWeight = fontWeight,
        minLines = minLines,
        maxLines = maxLines,
        overflow = overflow,
    )
}

/**
 *  搜索结果卡片 (显示发布时间)
 */
@Composable
@OptIn(ExperimentalLayoutApi::class)
fun SearchResultCard(
    video: VideoItem,
    index: Int,
    onClick: (String) -> Unit
) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    val useMiuixPresentation = LocalAppUiStyle.current == AppUiStyle.MIUIX
    val coverUrl = remember(video.bvid) {
        FormatUtils.fixImageUrl(if (video.pic.startsWith("//")) "https:${video.pic}" else video.pic)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.container(ContainerLevel.Card))
            .appActionClickable { onClick(video.bvid) }
            .padding(bottom = if (useMiuixPresentation) AppSpacingTokens.Small else 8.dp)
    ) {
        // 封面
        val cardContext = LocalContext.current
        val coverRequest = remember(cardContext, coverUrl) {
            ImageRequest.Builder(cardContext)
                .data(coverUrl)
                .crossfade(150)
                .size(480, 300)
                .build()
        }
        val searchCoverAspectRatio = com.android.purebilibili.core.ui.nonGridVideoCardCoverAspectRatio()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(searchCoverAspectRatio)
                .clip(AppShapes.mediaCover())
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            PageAwareAsyncImage(
                dimInDarkTheme = true,
                model = coverRequest,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = com.android.purebilibili.feature.home.resolveHomeFeedCoverContentScale(searchCoverAspectRatio)
            )

            // 底部渐变
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .align(Alignment.BottomCenter)
                    .background(SearchVideoCardBottomScrimBrush)
            )

            VideoCardCoverDurationText(
                text = FormatUtils.formatDuration(video.duration),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp),
            )

            com.android.purebilibili.feature.plugin.FeedVideoStatusBadges(
                bvid = video.bvid.ifBlank { video.aid.takeIf { it > 0L }?.let { "av$it" }.orEmpty() },
                labels = video.statusLabels,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp),
            )

        }

        Spacer(
            modifier = Modifier.height(
                if (useMiuixPresentation) AppSpacingTokens.Small else 8.dp
            )
        )

        // 标题
        SearchResultText(
            text = video.title,
            role = SearchResultTextRole.DENSE_TITLE,
            minLines = 1,
            maxLines = videoCardTitleMaxLines(),
            overflow = videoCardTitleOverflow(),
            fontWeight = FontWeight.Medium,
            color = AppContentColors.primaryText(),
            modifier = Modifier.padding(horizontal = 2.dp)
        )

        Spacer(
            modifier = Modifier.height(
                if (useMiuixPresentation) AppSpacingTokens.ExtraSmall else 6.dp
            )
        )
        HorizontalVideoStatRow(
            playText = com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, video.stat.view.toLong()),
            danmakuText = if (video.stat.danmaku > 0) {
                com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, video.stat.danmaku.toLong())
            } else {
                ""
            },
            modifier = Modifier.padding(horizontal = 2.dp),
        )

        Spacer(
            modifier = Modifier.height(
                if (useMiuixPresentation) AppSpacingTokens.ExtraSmall else 6.dp
            )
        )

        // UP主 + 发布时间
        FlowRow(
            modifier = Modifier.padding(horizontal = 2.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(
                if (useMiuixPresentation) AppSpacingTokens.ExtraSmall else 2.dp
            ),
            verticalArrangement = Arrangement.spacedBy(
                if (useMiuixPresentation) AppSpacingTokens.ExtraSmall else 2.dp
            )
        ) {
            UpBadgeName(
                name = video.owner.name,
                leadingContent = if (
                    com.android.purebilibili.core.ui.LocalUpBadgeVisibility.current.showAvatars &&
                    video.owner.face.isNotBlank()
                ) {
                    {
                        val ownerFaceRequest = remember(cardContext, video.owner.face) {
                            ImageRequest.Builder(cardContext)
                                .data(FormatUtils.fixImageUrl(video.owner.face))
                                .size(72, 72)
                                .crossfade(false)
                                .build()
                        }
                        PageAwareAsyncImage(
                            model = ownerFaceRequest,
                            contentDescription = null,
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    }
                } else null,
                nameStyle = MaterialTheme.typography.labelSmall,
                nameColor = AppContentColors.secondaryText(),
                badgeTextColor = AppContentColors.secondaryText().copy(alpha = 0.85f),
                badgeBorderColor = AppContentColors.secondaryText().copy(alpha = 0.35f),
                maxLines = Int.MAX_VALUE,
                overflow = TextOverflow.Visible,
                modifier = Modifier.wrapContentWidth()
            )

            //  显示发布时间
            if (video.pubdate > 0) {
                SearchResultText(
                    text = "· ${com.android.purebilibili.core.util.LocalizedFormatUtils.formatPublishTime(lfmtContext, video.pubdate)}",
                    role = SearchResultTextRole.BADGE,
                    color = AppContentColors.secondaryText()
                )
            }
        }
    }
}

/**
 *  UP主搜索结果卡片
 */
@Composable
internal fun UpSearchResultCard(
    upItem: com.android.purebilibili.data.model.response.SearchUpItem,
    appearance: SearchResultCardAppearance,
    onClick: () -> Unit,
    onTransitionClick: ((String) -> Unit)? = null,
    onLiveClick: (() -> Unit)? = null,
) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    val useMiuixPresentation = LocalAppUiStyle.current == AppUiStyle.MIUIX
    val cleanedItem = remember(upItem) { upItem.cleanupFields() }
    val container = com.android.purebilibili.core.ui.rememberNativeCardContainerTransition(
        com.android.purebilibili.navigation3.BiliPaiNavKey.Space(upItem.mid), onClick,
    )

    SearchResultCardSurface(
        appearance = appearance,
        onClick = container.onClick,
        modifier = Modifier.fillMaxWidth().then(container.modifier)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    if (useMiuixPresentation) AppSpacingTokens.Medium else 12.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 头像
            val avatarModifier = Modifier

            val verifyBadge = cleanedItem.official_verify?.let { verify ->
                resolveOfficialVerifyBadge(type = verify.type, desc = verify.desc)
            }
            Box(modifier = avatarModifier.size(42.dp)) {
                val upAvatarContext = LocalContext.current
                val upAvatarRequest = remember(upAvatarContext, cleanedItem.upic) {
                    ImageRequest.Builder(upAvatarContext)
                        .data(cleanedItem.upic)
                        .size(168, 168)
                        .crossfade(false)
                        .build()
                }
                PageAwareAsyncImage(
                    model = upAvatarRequest,
                    contentDescription = cleanedItem.uname,
                    modifier = Modifier
                        .matchParentSize()
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentScale = ContentScale.Crop
                )
                if (cleanedItem.is_live == 1) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(18.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                            .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
                            .padding(4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        com.android.purebilibili.core.ui.components.PlaybackBarsIndicator(
                            isPlaying = true,
                            color = MaterialTheme.colorScheme.onPrimary,
                            contentDescription = stringResource(R.string.search_live_streaming_desc),
                            modifier = Modifier.size(10.dp),
                        )
                    }
                } else if (verifyBadge != null) {
                    OfficialVerifyAvatarBadge(
                        badge = verifyBadge,
                        modifier = Modifier.align(Alignment.BottomEnd)
                    )
                } else {
                    UserAvatarCornerMarkBadge(
                        mark = resolveUserAvatarCornerMark(
                            officialType = null,
                            vipStatus = cleanedItem.vip?.status,
                        ),
                        modifier = Modifier.align(Alignment.BottomEnd),
                        badgeSize = 14.dp,
                    )
                }
            }

            Spacer(
                modifier = Modifier.width(
                    if (useMiuixPresentation) AppSpacingTokens.Medium else 10.dp
                )
            )

            // UP主信息
            Column(modifier = Modifier.weight(1f)) {
                // 名称 + 官方等级标志
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(
                        if (useMiuixPresentation) AppSpacingTokens.ExtraSmall else 6.dp
                    )
                ) {
                    SearchResultText(
                        text = cleanedItem.uname,
                        role = SearchResultTextRole.TITLE,
                        modifier = Modifier.weight(1f, fill = false),
                        fontWeight = FontWeight.Medium,
                        color = AppContentColors.primaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    UserLevelBadge(
                        level = cleanedItem.level,
                        isSeniorMember = cleanedItem.is_senior_member == 1
                    )
                    if (cleanedItem.is_live == 1) {
                        AppSurface(
                            modifier = Modifier.appActionClickable(
                                enabled = (cleanedItem.room_id ?: 0L) > 0L && onLiveClick != null,
                                onClickLabel = stringResource(R.string.search_enter_live_room),
                                onClick = { onLiveClick?.invoke() },
                            ),
                            shape = AppShapes.container(ContainerLevel.Tag),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ) {
                            SearchResultText(
                                text = stringResource(R.string.search_live_now),
                                role = SearchResultTextRole.BADGE,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                            )
                        }
                    }
                }

                Spacer(
                    modifier = Modifier.height(
                        if (useMiuixPresentation) AppSpacingTokens.ExtraSmall else 2.dp
                    )
                )
                SearchResultText(
                    text = stringResource(
                        R.string.search_user_stats,
                        com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, cleanedItem.fans.toLong()),
                        cleanedItem.videos,
                    ),
                    role = SearchResultTextRole.METADATA,
                    color = AppContentColors.secondaryText(),
                )

                if (cleanedItem.usign.isNotBlank()) {
                    SearchResultText(
                        text = cleanedItem.usign,
                        role = SearchResultTextRole.BODY,
                        color = AppContentColors.secondaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (verifyBadge != null && verifyBadge.text.isNotBlank()) {
                    Spacer(
                        modifier = Modifier.height(
                            if (useMiuixPresentation) AppSpacingTokens.ExtraSmall else 2.dp
                        )
                    )
                    SearchResultText(
                        text = verifyBadge.text,
                        role = SearchResultTextRole.METADATA,
                        color = AppContentColors.secondaryText(),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

            }
        }
    }
}

/**
 *  番剧搜索结果卡片
 */
@Composable
internal fun BangumiSearchResultCard(
    item: com.android.purebilibili.data.model.response.BangumiSearchItem,
    appearance: SearchResultCardAppearance,
    onClick: () -> Unit,
    categoryLabel: String? = null,
    onTransitionClick: ((String) -> Unit)? = null,
) {
    val useMiuixPresentation = LocalAppUiStyle.current == AppUiStyle.MIUIX
    val container = com.android.purebilibili.core.ui.rememberNativeCardContainerTransition(
        com.android.purebilibili.navigation3.BiliPaiNavKey.BangumiDetail(item.seasonId), onClick,
    )
    SearchResultCardSurface(
        appearance = appearance,
        onClick = container.onClick,
        modifier = container.modifier,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    if (useMiuixPresentation) AppSpacingTokens.Medium else 12.dp
                ),
            verticalAlignment = Alignment.Top
        ) {
            // 封面
            val bangumiContext = LocalContext.current
            val bangumiCoverRequest = remember(bangumiContext, item.cover) {
                ImageRequest.Builder(bangumiContext)
                    .data(item.cover)
                    .size(240, 330)
                    .crossfade(false)
                    .build()
            }
            PageAwareAsyncImage(
                dimInDarkTheme = true,
                model = bangumiCoverRequest,
                contentDescription = item.title,
                modifier = Modifier
                    .width(80.dp)
                    .height(110.dp)
                    .clip(AppShapes.container(ContainerLevel.Chip))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentScale = ContentScale.Crop
            )

            Spacer(modifier = Modifier.width(AppSpacingTokens.Medium))

            // 番剧信息
            Column(modifier = Modifier.weight(1f)) {
                if (!categoryLabel.isNullOrBlank()) {
                    AppAssistChip(
                        onClick = {},
                        enabled = false,
                        label = {
                            SearchResultText(
                                text = categoryLabel,
                                role = SearchResultTextRole.BADGE,
                            )
                        },
                        modifier = Modifier.height(24.dp)
                    )
                    Spacer(modifier = Modifier.height(AppSpacingTokens.ExtraSmall))
                }
                SearchResultText(
                    text = item.title,
                    role = SearchResultTextRole.TITLE,
                    fontWeight = FontWeight.Medium,
                    color = AppContentColors.primaryText(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(AppSpacingTokens.ExtraSmall))
                // 类型 + 集数
                Row {
                    if (item.seasonTypeName.isNotBlank()) {
                        SearchResultText(
                            text = item.seasonTypeName,
                            role = SearchResultTextRole.METADATA,
                            color = AppContentColors.accent(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(AppSpacingTokens.Small))
                    }
                    if (item.indexShow.isNotBlank()) {
                        SearchResultText(
                            text = item.indexShow,
                            role = SearchResultTextRole.METADATA,
                            color = AppContentColors.secondaryText(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                // 评分
                item.mediaScore?.let { score ->
                    if (score.score > 0) {
                        Spacer(modifier = Modifier.height(AppSpacingTokens.ExtraSmall))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SearchResultText(
                                text = "⭐ ${score.score}",
                                role = SearchResultTextRole.METADATA,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                            Spacer(modifier = Modifier.width(AppSpacingTokens.ExtraSmall))
                            SearchResultText(
                                text = stringResource(R.string.search_bangumi_rating_count, score.userCount),
                                role = SearchResultTextRole.BADGE,
                                color = AppContentColors.secondaryText()
                            )
                        }
                    }
                }
                // 简介
                if (item.desc.isNotBlank()) {
                    Spacer(modifier = Modifier.height(AppSpacingTokens.ExtraSmall))
                    SearchResultText(
                        text = item.desc,
                        role = SearchResultTextRole.BODY,
                        color = AppContentColors.secondaryText(),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * 综合搜索结果中的直播活动卡片（对齐 PiliPlus 的 activity 块）。
 */
@Composable
internal fun SearchActivityResultCard(
    item: com.android.purebilibili.data.model.response.SearchActivityItem,
    appearance: SearchResultCardAppearance,
    onClick: () -> Unit,
) {
    SearchResultCardSurface(
        appearance = appearance,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (item.cover.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .width(128.dp)
                        .height(80.dp)
                        .clip(AppShapes.container(ContainerLevel.Card)),
                ) {
                    PageAwareAsyncImage(
                        model = item.cover,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (item.status == 1) {
                        AppSurface(
                            color = AppContentColors.accent(),
                            shape = AppShapes.container(ContainerLevel.Tag),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp),
                        ) {
                            SearchResultText(
                                text = stringResource(R.string.search_live_now),
                                role = SearchResultTextRole.BADGE,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SearchResultText(
                    text = item.title,
                    role = SearchResultTextRole.TITLE,
                    fontWeight = FontWeight.Medium,
                    color = AppContentColors.primaryText(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.desc.isNotBlank()) {
                    SearchResultText(
                        text = item.desc,
                        role = SearchResultTextRole.METADATA,
                        color = AppContentColors.secondaryText(),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * 综合搜索结果中的赛事卡片：对阵双方队标/队名与比分（或 VS），点击进入原生比赛详情页。
 */
@Composable
internal fun MatchSearchResultCard(
    item: com.android.purebilibili.data.model.response.MatchContestInfo,
    appearance: SearchResultCardAppearance,
    onClick: () -> Unit
) {
    SearchResultCardSurface(
        appearance = appearance,
        onClick = onClick,
        navigationTarget = BiliPaiNavKey.MatchInfo(item.id),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                SearchResultText(
                    text = listOfNotNull(
                        item.season?.title?.takeIf { it.isNotBlank() },
                        item.gameStage.takeIf { it.isNotBlank() }
                    ).joinToString(" · ").ifBlank {
                        stringResource(R.string.search_match_title_fallback)
                    },
                    role = SearchResultTextRole.TITLE,
                    fontWeight = FontWeight.Medium,
                    color = AppContentColors.primaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(AppSpacingTokens.ExtraSmall))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MatchSearchTeamContent(item.homeTeam, Modifier.weight(1f))
                    SearchResultText(
                        text = if (item.contestStatus in 2..3) {
                            "${item.homeScore ?: 0} : ${item.awayScore ?: 0}"
                        } else {
                            "VS"
                        },
                        role = SearchResultTextRole.METADATA,
                        fontWeight = FontWeight.Bold,
                        color = AppContentColors.primaryText(),
                        modifier = Modifier.padding(horizontal = AppSpacingTokens.Small)
                    )
                    MatchSearchTeamContent(item.awayTeam, Modifier.weight(1f))
                }
            }
            Spacer(modifier = Modifier.width(AppSpacingTokens.Medium))
            AppSurface(
                color = if (item.contestStatus == 2) {
                    AppContentColors.accent()
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
                shape = AppShapes.container(ContainerLevel.Tag)
            ) {
                SearchResultText(
                    text = stringResource(
                        when (item.contestStatus) {
                            1 -> R.string.search_match_status_upcoming
                            2 -> R.string.search_live_now
                            3 -> R.string.search_match_status_ended
                            else -> R.string.search_match_status_tbd
                        }
                    ),
                    role = SearchResultTextRole.BADGE,
                    color = if (item.contestStatus == 2) {
                        MaterialTheme.colorScheme.onError
                    } else {
                        AppContentColors.secondaryText()
                    },
                    modifier = Modifier.padding(
                        horizontal = AppSpacingTokens.ExtraSmall,
                        vertical = AppSpacingTokens.Micro,
                    )
                )
            }
        }
    }
}

@Composable
private fun MatchSearchTeamContent(
    team: com.android.purebilibili.data.model.response.MatchContestTeam?,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        val logo = team.resolveMatchContestLogoUrl()
        PageAwareAsyncImage(
            model = logo.ifBlank { null },
            contentDescription = null,
            modifier = Modifier
                .size(28.dp)
                .clip(AppShapes.container(ContainerLevel.Chip)),
            contentScale = ContentScale.Fit
        )
        Spacer(modifier = Modifier.width(AppSpacingTokens.ExtraSmall))
        SearchResultText(
            text = team?.title?.ifBlank { null } ?: stringResource(R.string.search_match_team_tbd),
            role = SearchResultTextRole.METADATA,
            color = AppContentColors.secondaryText(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 *  直播搜索结果卡片
 */
@Composable
internal fun LiveSearchResultCard(
    item: com.android.purebilibili.data.model.response.LiveRoomSearchItem,
    appearance: SearchResultCardAppearance,
    onClick: () -> Unit
) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    val useMiuixPresentation = LocalAppUiStyle.current == AppUiStyle.MIUIX
    SearchResultCardSurface(
        appearance = appearance,
        onClick = onClick,
        navigationTarget = BiliPaiNavKey.Live(roomId = item.roomid.toString(), title = item.title, uname = item.uname),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    if (useMiuixPresentation) AppSpacingTokens.Medium else 12.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 封面
            Box {
                val liveCoverContext = LocalContext.current
                val liveCoverUrl = item.cover.ifBlank { item.uface }
                val liveCoverRequest = remember(liveCoverContext, liveCoverUrl) {
                    ImageRequest.Builder(liveCoverContext)
                        .data(liveCoverUrl)
                        .size(360, 204)
                        .crossfade(false)
                        .build()
                }
                PageAwareAsyncImage(
                    dimInDarkTheme = item.cover.isNotBlank(),
                    model = liveCoverRequest,
                    contentDescription = item.title,
                    modifier = Modifier
                        .width(120.dp)
                        .height(68.dp)
                        .clip(AppShapes.container(ContainerLevel.Chip))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentScale = ContentScale.Crop
                )
                // 直播状态标签
                if (item.live_status == 1) {
                    AppSurface(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(AppSpacingTokens.ExtraSmall),
                        color = AppContentColors.error(),
                        shape = AppShapes.container(ContainerLevel.Tag)
                    ) {
                        SearchResultText(
                            text = stringResource(R.string.search_live_now),
                            role = SearchResultTextRole.BADGE,
                            color = MaterialTheme.colorScheme.onError,
                            modifier = Modifier.padding(
                                horizontal = AppSpacingTokens.ExtraSmall,
                                vertical = AppSpacingTokens.Micro,
                            )
                        )
                    }
                }
                // 在线人数
                if (item.online > 0) {
                    AppSurface(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(AppSpacingTokens.ExtraSmall),
                        color = Color.Black.copy(alpha = 0.6f),
                        shape = AppShapes.container(ContainerLevel.Tag)
                    ) {
                        SearchResultText(
                            text = com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, item.online.toLong()),
                            role = SearchResultTextRole.BADGE,
                            color = Color.White,
                            modifier = Modifier.padding(
                                horizontal = AppSpacingTokens.ExtraSmall,
                                vertical = AppSpacingTokens.Micro,
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(AppSpacingTokens.Medium))

            // 直播信息
            Column(modifier = Modifier.weight(1f)) {
                SearchResultText(
                    text = item.title,
                    role = SearchResultTextRole.TITLE,
                    fontWeight = FontWeight.Medium,
                    color = AppContentColors.primaryText(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(AppSpacingTokens.ExtraSmall))
                // 主播名
                SearchResultText(
                    text = item.uname,
                    role = SearchResultTextRole.METADATA,
                    color = AppContentColors.secondaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(
                    modifier = Modifier.height(
                        if (useMiuixPresentation) AppSpacingTokens.ExtraSmall else 2.dp
                    )
                )
                // 分区
                if (item.area_v2_name.isNotBlank()) {
                    SearchResultText(
                        text = "${item.area_v2_parent_name} · ${item.area_v2_name}",
                        role = SearchResultTextRole.BADGE,
                        color = AppContentColors.secondaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
internal fun SearchLoadMoreIndicator(
    error: String? = null,
    onRetry: (() -> Unit)? = null,
) {
    if (error != null) {
        SearchNativeMessageState(
            title = stringResource(R.string.search_more_failed),
            message = error,
            actionLabel = onRetry?.let { stringResource(R.string.search_retry) },
            onAction = onRetry,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
        )
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            AdaptiveLoadingIndicator(size = 24.dp, strokeWidth = 2.dp)
        }
    }
}

@Composable
internal fun SearchNativeMessageState(
    title: String,
    message: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    primaryAction: Boolean = false
) {
    com.android.purebilibili.core.ui.ContentStateViewport(
        modifier = modifier.padding(24.dp)
    ) {
        AppText(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = AppContentColors.primaryText()
        )
        if (!message.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            AppText(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = AppContentColors.secondaryText()
            )
        }
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(16.dp))
            if (primaryAction) {
                com.android.purebilibili.core.ui.components.AppButton(onClick = onAction) {
                    AppText(actionLabel)
                }
            } else {
                AppTextButton(onClick = onAction) {
                    AppText(actionLabel)
                }
            }
        }
    }
}

@Composable
internal fun LiveUserSearchResultCard(
    item: SearchLiveUserItem,
    appearance: SearchResultCardAppearance,
    target: SearchResultNavigationTarget,
    onClick: () -> Unit
) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    val useMiuixPresentation = LocalAppUiStyle.current == AppUiStyle.MIUIX
    val cleaned = remember(item.uid, item.uname, item.uface) { item.cleanupFields() }
    val navigationTarget = when (target) {
        is SearchResultNavigationTarget.LiveRoom ->
            BiliPaiNavKey.Live(roomId = target.roomId.toString(), title = target.title, uname = target.uname)
        is SearchResultNavigationTarget.Space -> BiliPaiNavKey.Space(target.mid)
        else -> null
    }
    SearchResultCardSurface(
        appearance = appearance,
        onClick = onClick,
        navigationTarget = navigationTarget,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    if (useMiuixPresentation) AppSpacingTokens.Medium else 12.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val liveUserContext = LocalContext.current
            val liveUserAvatarRequest = remember(liveUserContext, cleaned.uface) {
                ImageRequest.Builder(liveUserContext)
                    .data(cleaned.uface)
                    .size(216, 216)
                    .crossfade(false)
                    .build()
            }
            PageAwareAsyncImage(
                model = liveUserAvatarRequest,
                contentDescription = cleaned.uname,
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentScale = ContentScale.Crop
            )
            Spacer(modifier = Modifier.width(AppSpacingTokens.Medium))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SearchResultText(
                        text = cleaned.uname,
                        role = SearchResultTextRole.TITLE,
                        fontWeight = FontWeight.Medium,
                        color = AppContentColors.primaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (cleaned.isLive || cleaned.liveStatus == 1) {
                        Spacer(modifier = Modifier.width(AppSpacingTokens.Small))
                        AppSurface(
                            color = AppContentColors.error(),
                            shape = AppShapes.container(ContainerLevel.Tag)
                        ) {
                            SearchResultText(
                                text = stringResource(R.string.search_live_now),
                                role = SearchResultTextRole.BADGE,
                                color = Color.White,
                                modifier = Modifier.padding(
                                    horizontal = AppSpacingTokens.ExtraSmall,
                                    vertical = AppSpacingTokens.Micro,
                                )
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(AppSpacingTokens.ExtraSmall))
                SearchResultText(
                    text = stringResource(
                        R.string.search_live_followers,
                        com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, cleaned.attentions.toLong()),
                    ),
                    role = SearchResultTextRole.METADATA,
                    color = AppContentColors.secondaryText()
                )
            }
        }
    }
}

@Composable
internal fun TopicSearchResultCard(
    item: SearchTopicItem,
    appearance: SearchResultCardAppearance,
    onClick: () -> Unit
) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    val useMiuixPresentation = LocalAppUiStyle.current == AppUiStyle.MIUIX
    val cleaned = remember(item.topicId, item.title, item.cover) { item.cleanupFields() }
    SearchResultCardSurface(
        appearance = appearance,
        onClick = onClick,
        navigationTarget = BiliPaiNavKey.TopicDetail(cleaned.topicId),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    if (useMiuixPresentation) AppSpacingTokens.Medium else 12.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val topicContext = LocalContext.current
            val topicCoverRequest = remember(topicContext, cleaned.cover) {
                ImageRequest.Builder(topicContext)
                    .data(cleaned.cover)
                    .size(256, 256)
                    .crossfade(false)
                    .build()
            }
            PageAwareAsyncImage(
                dimInDarkTheme = true,
                model = topicCoverRequest,
                contentDescription = cleaned.title,
                modifier = Modifier
                    .size(64.dp)
                    .clip(AppShapes.container(ContainerLevel.Chip))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentScale = ContentScale.Crop
            )
            Spacer(modifier = Modifier.width(AppSpacingTokens.Medium))
            Column(modifier = Modifier.weight(1f)) {
                SearchResultText(
                    text = cleaned.title,
                    role = SearchResultTextRole.TITLE,
                    fontWeight = FontWeight.Medium,
                    color = AppContentColors.primaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (cleaned.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(AppSpacingTokens.ExtraSmall))
                    SearchResultText(
                        text = cleaned.description,
                        role = SearchResultTextRole.BODY,
                        color = AppContentColors.secondaryText(),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(AppSpacingTokens.ExtraSmall))
                SearchResultText(
                    text = stringResource(
                        R.string.search_topic_views,
                        com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, cleaned.view.toLong()),
                    ),
                    role = SearchResultTextRole.METADATA,
                    color = AppContentColors.secondaryText()
                )
            }
        }
    }
}

@Composable
internal fun PhotoSearchResultCard(
    item: SearchPhotoItem,
    appearance: SearchResultCardAppearance
) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    val useMiuixPresentation = LocalAppUiStyle.current == AppUiStyle.MIUIX
    val cleaned = remember(item.id, item.title, item.cover) { item.cleanupFields() }
    SearchResultCardSurface(
        appearance = appearance.copy(
            containerAlpha = appearance.containerAlpha * 0.72f
        ),
        onClick = null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    if (useMiuixPresentation) AppSpacingTokens.Medium else 12.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val photoContext = LocalContext.current
            val photoCoverRequest = remember(photoContext, cleaned.cover) {
                ImageRequest.Builder(photoContext)
                    .data(cleaned.cover)
                    .size(320, 224)
                    .crossfade(false)
                    .build()
            }
            PageAwareAsyncImage(
                dimInDarkTheme = true,
                model = photoCoverRequest,
                contentDescription = cleaned.title,
                modifier = Modifier
                    .size(width = 104.dp, height = 72.dp)
                    .clip(AppShapes.container(ContainerLevel.Chip))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentScale = ContentScale.Crop
            )
            Spacer(modifier = Modifier.width(AppSpacingTokens.Medium))
            Column(modifier = Modifier.weight(1f)) {
                SearchResultText(
                    text = cleaned.title,
                    role = SearchResultTextRole.TITLE,
                    fontWeight = FontWeight.Medium,
                    color = AppContentColors.primaryText(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(AppSpacingTokens.ExtraSmall))
                SearchResultText(
                    text = cleaned.uname,
                    role = SearchResultTextRole.METADATA,
                    color = AppContentColors.secondaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(AppSpacingTokens.ExtraSmall))
                SearchResultText(
                    text = stringResource(
                        R.string.search_photo_stats,
                        cleaned.count,
                        com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, cleaned.view.toLong()),
                        com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, cleaned.like.toLong()),
                    ),
                    role = SearchResultTextRole.BADGE,
                    color = AppContentColors.secondaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(AppSpacingTokens.ExtraSmall))
                SearchResultText(
                    text = stringResource(R.string.search_not_supported),
                    role = SearchResultTextRole.BADGE,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}

@Composable
internal fun ArticleSearchResultCard(
    item: SearchArticleItem,
    appearance: SearchResultCardAppearance,
    onClick: () -> Unit,
    gridColumns: Int = 1,
    coverAspectRatio: Float = com.android.purebilibili.core.ui.nonGridVideoCardCoverAspectRatio(),
    coverRequestSpec: com.android.purebilibili.feature.home.HomeCoverRequestSpec? = null,
) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    val nativeTarget = when (val target = resolveArticleNavigationTarget(item.id)) {
        is ArticleNavigationTarget.NativeArticle -> com.android.purebilibili.navigation3.BiliPaiNavKey.ArticleDetail(target.articleId, item.title)
        is ArticleNavigationTarget.NativeDynamic -> com.android.purebilibili.navigation3.BiliPaiNavKey.DynamicDetail(target.dynamicId)
        null -> null
    }
    val container = nativeTarget?.let {
        com.android.purebilibili.core.ui.rememberNativeCardContainerTransition(it, onClick)
    }
    val useVerticalCard = shouldUseVerticalSearchArticleCard(gridColumns)
    SearchResultCardSurface(
        appearance = appearance,
        // 专栏与图文只走导航卡片容器；关闭动效时仍用同一目标正常跳转，
        // 不回退搜索页内部的共享元素宿主，确保返回回收到这张结果卡片。
        onClick = container?.onClick ?: onClick,
        modifier = container?.modifier ?: Modifier,
    ) {
        val metaLine = buildString {
            val publishTime = com.android.purebilibili.core.util.LocalizedFormatUtils.formatPublishTime(lfmtContext, item.pubTime)
            if (publishTime.isNotBlank()) append(publishTime)
            if (item.categoryName.isNotBlank()) {
                if (isNotEmpty()) append(" · ")
                append(item.categoryName)
            }
        }
        val info: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {
            SearchResultText(
                text = item.title,
                role = SearchResultTextRole.TITLE,
                fontWeight = FontWeight.SemiBold,
                color = AppContentColors.primaryText(),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.imageUrls.isEmpty() && item.description.isNotBlank()) {
                SearchResultText(
                    text = item.description,
                    role = SearchResultTextRole.BODY,
                    color = AppContentColors.secondaryText(),
                    maxLines = if (useVerticalCard) 3 else 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (metaLine.isNotBlank()) {
                SearchResultText(
                    text = metaLine,
                    role = SearchResultTextRole.METADATA,
                    color = AppContentColors.secondaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            SearchResultText(
                text = stringResource(
                    R.string.search_article_stats,
                    com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, item.view.toLong()),
                    com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, item.reply.toLong()),
                    com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, item.like.toLong()),
                ),
                role = SearchResultTextRole.METADATA,
                color = AppContentColors.secondaryText(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (useVerticalCard) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (item.imageUrls.isNotEmpty()) {
                    val articleContext = LocalContext.current
                    val articleCoverUrl = item.imageUrls.first()
                    val decodeWidth = coverRequestSpec?.widthPx ?: 480
                    val decodeHeight = coverRequestSpec?.heightPx ?: 320
                    val articleCoverRequest = remember(articleContext, articleCoverUrl, decodeWidth, decodeHeight) {
                        ImageRequest.Builder(articleContext)
                            .data(FormatUtils.buildSizedImageUrl(articleCoverUrl, width = decodeWidth, height = decodeHeight))
                            .size(decodeWidth, decodeHeight)
                            .crossfade(false)
                            .build()
                    }
                    PageAwareAsyncImage(
                        dimInDarkTheme = true,
                        model = articleCoverRequest,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(coverAspectRatio)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    content = info,
                )
            }
        } else if (item.imageUrls.isNotEmpty()) {
            HorizontalVideoCardFrame(
                coverAspectRatio = com.android.purebilibili.core.ui.nonGridVideoCardCoverAspectRatio(),
                horizontalCoverMaxWidthDp = com.android.purebilibili.feature.home.components.cards.WIDE_LIST_COVER_MAX_WIDTH_DP,
                modifier = Modifier.fillMaxWidth(),
                coverContent = {
                    val articleContext = LocalContext.current
                    val articleCoverUrl = item.imageUrls.first()
                    val articleCoverRequest = remember(articleContext, articleCoverUrl) {
                        ImageRequest.Builder(articleContext)
                            .data(FormatUtils.buildSizedImageUrl(articleCoverUrl, width = 480, height = 320))
                            .size(480, 320)
                            .crossfade(false)
                            .build()
                    }
                    PageAwareAsyncImage(
                        dimInDarkTheme = true,
                        model = articleCoverRequest,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                },
                infoContent = info,
            )
        } else {
            Column(
                modifier = Modifier.fillMaxWidth().padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                content = info,
            )
        }
    }
}
