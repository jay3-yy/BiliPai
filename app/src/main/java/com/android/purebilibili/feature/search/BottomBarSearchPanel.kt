@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.android.purebilibili.feature.search

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.CommentWindowNavigation
import com.android.purebilibili.core.ui.components.AppLiquidAwareSearchField
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.data.model.response.SearchSuggestTag
import com.android.purebilibili.data.repository.SearchRepository
import com.android.purebilibili.feature.home.components.LocalBottomBarSuggestionConfig
import com.android.purebilibili.feature.home.components.rememberBottomBarSuggestionViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal const val BOTTOM_BAR_SUGGEST_DEBOUNCE_MS: Long = 300L
internal const val BOTTOM_BAR_SUGGEST_LIMIT: Int = 8

/**
 * 底栏联想真机诊断固定 tag。临时手段：用户用 debug 包复现后导出 runtime.log，
 * 按 `BottomSuggestDiag` 过滤即可看到输入门控、数据加载与显示路径的完整链路；
 * 根因定位后是否保留由用户决定。
 */
internal const val BOTTOM_SUGGEST_DIAG_TAG = "BottomSuggestDiag"

/** 纯映射：保留官方建议顺序，过滤空词，最多展示 8 条。 */
internal fun List<SearchSuggestTag>.toBottomBarSuggestions(): List<SearchSuggestionUiModel> =
    map { it.toSearchSuggestionUiModel() }
        .filter { it.keyword.isNotBlank() }
        .take(BOTTOM_BAR_SUGGEST_LIMIT)

/** 全局关键词联想的默认 loader，供注入配置与 ViewModel 默认值共用。 */
internal suspend fun loadGlobalBottomBarSuggestions(keyword: String): List<SearchSuggestionUiModel> =
    SearchRepository.getSuggestRich(keyword)
        .getOrDefault(emptyList())
        .map { it.toSearchSuggestionUiModel() }
        .filter { it.keyword.isNotBlank() }
        .take(BOTTOM_BAR_SUGGEST_LIMIT)

/**
 * 底栏搜索面板的输入状态：只负责联想词防抖加载，提交与跳转由宿主导航层处理。
 *
 * 竞态用单调递增的 generation 守卫：结果只在「发起它的那次输入」仍是最新输入时写入。
 * 旧实现把当前 query 存在可变字段里再与结果比对，防抖协程恢复时读到的可能已被下一次
 * 输入改写，导致合法结果被误判为过期而丢弃；同时新输入不清空旧结果，面板会一直显示
 * 上一次的联想甚至完全不刷新。
 */
internal class BottomBarSearchPanelViewModel(
    private val loadSuggest: suspend (String) -> Result<List<SearchSuggestTag>> = { keyword ->
        SearchRepository.getSuggest(keyword)
    },
    /** 可注入的联想数据源；默认仍走官方 suggest，动态页可换成关注 UP 过滤。 */
    private val suggestionLoader: suspend (String) -> List<SearchSuggestionUiModel> = { keyword ->
        loadSuggest(keyword).getOrDefault(emptyList()).toBottomBarSuggestions()
    },
) : ViewModel() {
    private val _suggestions = MutableStateFlow<List<SearchSuggestionUiModel>>(emptyList())
    val suggestions: StateFlow<List<SearchSuggestionUiModel>> = _suggestions.asStateFlow()

    private var suggestJob: Job? = null
    private var generation: Long = 0L

    fun updateQuery(rawQuery: String) {
        val nextGeneration = ++generation
        suggestJob?.cancel()
        val trimmed = rawQuery.trim()
        Logger.d(BOTTOM_SUGGEST_DIAG_TAG) {
            "stage=input, gen=$nextGeneration, qLen=${rawQuery.length}, " +
                "trimLen=${trimmed.length}, qBlank=${trimmed.isEmpty()}"
        }
        // 任何新输入都先清空旧结果：空词直接收起，非空词等防抖结果再显示。
        _suggestions.value = emptyList()
        if (trimmed.isEmpty()) return
        suggestJob = viewModelScope.launch {
            delay(BOTTOM_BAR_SUGGEST_DEBOUNCE_MS)
            val loaded = runCatching { suggestionLoader(trimmed) }
            (loaded.exceptionOrNull() as? kotlinx.coroutines.CancellationException)?.let { throw it }
            val models = loaded.getOrDefault(emptyList())
            val stale = nextGeneration != generation
            // 过期结果依旧不能覆盖较新输入的结果，诊断只额外记录是否被采用。
            if (!stale) _suggestions.value = models
            Logger.d(BOTTOM_SUGGEST_DIAG_TAG) {
                "stage=result, ok=${loaded.isSuccess}, gen=$nextGeneration, stale=$stale, " +
                    "raw=${models.size}, applied=${!stale}, " +
                    "err=${loaded.exceptionOrNull()?.javaClass?.simpleName ?: "-"}, " +
                    "size=${_suggestions.value.size}"
            }
        }
    }

    fun clear() {
        generation++
        suggestJob?.cancel()
        _suggestions.value = emptyList()
    }

    override fun onCleared() {
        generation++
        suggestJob?.cancel()
        super.onCleared()
    }
}

/**
 * 首页底栏「搜索」的面板形态：宿主已经提供玻璃/实色双态弹层材质，
 * 输入框用 inheritPopupGlass 复用宿主材质，列表直接复用搜索页联想条目。
 */
@Composable
fun BottomBarSearchPanel(
    visible: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel = rememberBottomBarSuggestionViewModel()
    val suggestionConfig = LocalBottomBarSuggestionConfig.current
    // 面板正文由 AppModalBottomSheet 挂在独立 Dialog 窗口；用 lifecycle 版本收集会受该窗口
    // 生命周期状态影响（IME/焦点切换时可能停在 STARTED 以下而停止收集），这里直接收集。
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val scrollState = rememberScrollState()
    var isScrollInProgress by remember { mutableStateOf(false) }

    LaunchedEffect(scrollState.isScrollInProgress) {
        isScrollInProgress = scrollState.isScrollInProgress
    }
    LaunchedEffect(visible) {
        if (visible) {
            focusRequester.requestFocus()
            keyboardController?.show()
        } else {
            keyboardController?.hide()
            query = ""
            viewModel.clear()
        }
    }

    /** 空词只关面板；有效词关面板后再交给导航层跳转搜索页。 */
    fun finishWith(keyword: String?) {
        keyboardController?.hide()
        onDismiss()
        if (!keyword.isNullOrBlank()) {
            onSubmit(keyword.trim())
        }
    }

    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        visible = visible,
        dismissOnBackPress = false,
        useWindowPredictiveBack = false,
        modifier = modifier,
    ) {
        // 返回处理器必须绑定弹层自己的 Dialog 窗口，否则会被窗口回调吞掉，
        // 父组合的 BackHandler 永远收不到事件；放在 content 内也能阻止事件穿透到下层页面。
        CommentWindowNavigation {
            val density = LocalDensity.current
            val imeInsets = WindowInsets.ime
            val imeVisible by remember(density, imeInsets) {
                derivedStateOf { imeInsets.getBottom(density) > 0 }
            }
            val panelBackState = rememberNavigationEventState(NavigationEventInfo.None)
            NavigationBackHandler(
                state = panelBackState,
                isBackEnabled = visible,
                onBackCompleted = {
                    if (imeVisible) keyboardController?.hide() else onDismiss()
                },
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            AppLiquidAwareSearchField(
                query = query,
                onQueryChange = { next ->
                    query = next
                    viewModel.updateQuery(next)
                },
                onSearch = { finishWith(query) },
                autoFocusEnabled = true,
                focusRequester = focusRequester,
                inheritPopupGlass = true,
                isScrollInProgressProvider = { isScrollInProgress },
                modifier = Modifier.fillMaxWidth(),
            )
            if (suggestions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                // 联想列表自带滚动容器：8 条建议超出高度上限时仍可逐条滚到，
                // 同时限制面板总高度，输入框留在 IME 上方不被挤出可视区。
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    SearchSuggestionList(
                        suggestions = suggestions,
                        onSuggestionClick = { suggestion ->
                            keyboardController?.hide()
                            onDismiss()
                            suggestionConfig.onSuggestionClick(suggestion)
                        },
                    )
                }
            }
        }
    }
}
