package com.android.purebilibili.feature.home.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.purebilibili.feature.search.BottomBarSearchPanelViewModel
import com.android.purebilibili.feature.search.SearchSuggestionUiModel
import com.android.purebilibili.feature.search.loadGlobalBottomBarSuggestions

/**
 * 底栏联想数据来源。动态页在「页内搜索已生效」时展示关注 UP，其余页面保持全局关键词联想。
 *
 * 该策略刻意定义在 home/components：只依赖 [BottomNavItem] 与 search 层的 UI 模型，
 * 不反向依赖 feature/dynamic 的任何类，避免底栏 chrome 与动态页形成模块环。
 */
internal enum class BottomBarSuggestionSource {
    GLOBAL_SUGGEST,
    FOLLOWED_UP,
}

/**
 * 纯函数：按当前底栏页与页内搜索开关决定联想数据源。
 *
 * 只有同时满足「联想开关开启」「页内搜索生效」「当前在动态页」三个条件时才切到关注 UP，
 * 否则一律走全局关键词联想，保证首页/历史/收藏等既有行为零回归。
 */
internal fun resolveBottomBarSuggestionSource(
    currentNavItem: BottomNavItem,
    bottomBarSearchSuggestionEnabled: Boolean,
    listScopedSearchActive: Boolean,
): BottomBarSuggestionSource = when {
    bottomBarSearchSuggestionEnabled &&
        listScopedSearchActive &&
        currentNavItem == BottomNavItem.DYNAMIC -> BottomBarSuggestionSource.FOLLOWED_UP

    else -> BottomBarSuggestionSource.GLOBAL_SUGGEST
}

/**
 * 由导航层在 chrome 边界注入的联想配置。loader 与点击回调都是函数类型，
 * 因此 home/search 层无需知道动态页 ViewModel、channel 等具体实现。
 */
internal data class BottomBarSuggestionConfig(
    val source: BottomBarSuggestionSource = BottomBarSuggestionSource.GLOBAL_SUGGEST,
    val loader: suspend (String) -> List<SearchSuggestionUiModel> = { keyword ->
        loadGlobalBottomBarSuggestions(keyword)
    },
    val onSuggestionClick: (SearchSuggestionUiModel) -> Unit = {},
)

/** 默认配置即原有全局联想，未显式注入的 chrome 调用点无需改动。 */
internal val LocalBottomBarSuggestionConfig = compositionLocalOf { BottomBarSuggestionConfig() }

/** 把注入的 loader 包装成 ViewModelProvider.Factory。 */
internal class BottomBarSuggestionViewModelFactory(
    private val loader: suspend (String) -> List<SearchSuggestionUiModel>,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(BottomBarSearchPanelViewModel::class.java)) {
            return BottomBarSearchPanelViewModel(suggestionLoader = loader) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

/**
 * 两条胶囊宿主（Chrome 内嵌胶囊与 LinkedBottomDock）共用的 ViewModel 获取入口。
 * key 绑定 source：切页导致 source 变化时重建 ViewModel，避免上一页的联想结果残留。
 */
@Composable
internal fun rememberBottomBarSuggestionViewModel(): BottomBarSearchPanelViewModel {
    val config = LocalBottomBarSuggestionConfig.current
    val factory = remember(config.source, config.loader) {
        BottomBarSuggestionViewModelFactory(config.loader)
    }
    return viewModel(
        key = "bottomBarSuggestions:${config.source.name}",
        factory = factory,
    )
}
