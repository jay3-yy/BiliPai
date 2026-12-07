package com.android.purebilibili.feature.search

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced
import com.android.purebilibili.data.model.response.SearchType
import com.android.purebilibili.feature.home.components.LiquidGlassTuning
import top.yukonga.miuix.kmp.blur.Backdrop as MiuixBackdrop

/** 输入文字、联想和正文到达时，页面外壳只在其结构状态改变后重组。 */
@Composable
internal fun rememberSearchScreenState(source: State<SearchUiState>): State<SearchScreenState> =
    remember(source) {
        derivedStateOf(structuralEqualityPolicy()) { source.value.toSearchScreenState() }
    }

/** 每个保留的 Pager 页只读取自身结果；稳定根节点继续由 SearchResultPageHost 持有。 */
@Composable
internal fun SearchResultStateHost(
    source: State<SearchUiState>,
    searchType: SearchType,
    modifier: Modifier = Modifier,
    content: @Composable (SearchResultPageUiState) -> Unit,
) {
    val page by remember(source, searchType) {
        derivedStateOf(structuralEqualityPolicy()) { resolveSearchResultPageState(source.value, searchType) }
    }
    SearchResultPageHost(modifier = modifier) {
        content(page)
    }
}

private data class SearchSuggestionsState(
    val visible: Boolean,
    val suggestions: List<SearchSuggestionUiModel>,
)

@Composable
internal fun SearchSuggestionsHost(
    source: State<SearchUiState>,
    onSuggestionClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    glassDropdownModifier: Modifier = modifier,
    onFillQuery: (String) -> Unit = {},
    onUpDirectClick: (SearchSuggestionUiModel) -> Unit = { onSuggestionClick(it.keyword) },
    onPgcDirectClick: (SearchSuggestionUiModel) -> Unit = { onSuggestionClick(it.keyword) },
    glassEnabled: Boolean = false,
    backdrop: MiuixBackdrop? = null,
    tuning: LiquidGlassTuning? = null,
    darkTheme: Boolean = false,
    anchorBounds: Rect? = null,
    onDismiss: () -> Unit = {},
    enabled: Boolean = true,
) {
    if (!enabled) return
    val state by remember(source) {
        derivedStateOf(structuralEqualityPolicy()) {
            val current = source.value
            SearchSuggestionsState(
                visible = current.query.isNotBlank() &&
                    (!current.showResults || current.query.trim() != current.submittedQuery),
                suggestions = current.suggestions,
            )
        }
    }
    if (state.visible && state.suggestions.isNotEmpty()) {
        val surfaceMode = resolveSearchSuggestionSurfaceMode(
            glassEnabled = glassEnabled,
            hasBackdrop = backdrop != null,
            sdkInt = android.os.Build.VERSION.SDK_INT,
            lowBlurBudgetForced = isLowBlurBudgetForced(),
        )
        if (surfaceMode == SearchSuggestionSurfaceMode.LIQUID_GLASS) {
            SearchSuggestionDropdown(
                suggestions = state.suggestions,
                onSuggestionClick = onSuggestionClick,
                modifier = glassDropdownModifier,
                glassEnabled = true,
                backdrop = backdrop,
                tuning = tuning,
                darkTheme = darkTheme,
                anchorBounds = anchorBounds,
                onDismiss = onDismiss,
                onFillQuery = onFillQuery,
                onUpDirectClick = onUpDirectClick,
                onPgcDirectClick = onPgcDirectClick,
            )
        } else {
            SearchSuggestPage(
                suggestions = state.suggestions,
                onKeywordClick = onSuggestionClick,
                onFillQuery = onFillQuery,
                onUpDirectClick = onUpDirectClick,
                onPgcDirectClick = onPgcDirectClick,
                modifier = modifier,
            )
        }
    }
}
