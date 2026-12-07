package com.android.purebilibili.feature.search

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.android.purebilibili.data.repository.SearchRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

@androidx.compose.runtime.Immutable
data class SearchTrendingUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val items: List<SearchKeywordUiModel> = emptyList(),
    val pinnedCount: Int = 0,
    val error: String? = null
)

class SearchTrendingViewModel(
    application: Application
) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow(SearchTrendingUiState())
    val uiState = _uiState.asStateFlow()
    private var refreshJob: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        // A pull refresh and the toolbar action can arrive back-to-back. Cancel the
        // previous request so an older response cannot overwrite the newest ranking.
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            val showInitialLoading = _uiState.value.items.isEmpty()
            _uiState.update {
                it.copy(
                    isLoading = showInitialLoading,
                    isRefreshing = !showInitialLoading,
                    error = null
                )
            }
            SearchRepository.getTrendingKeywords(limit = 30)
                .onSuccess { bundle ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            items = bundle.allItems.map { item -> item.toSearchKeywordUiModel() },
                            pinnedCount = bundle.pinnedItems.size
                        )
                    }
                }
                .onFailure { throwable ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            error = throwable.message ?: localizedString(R.string.w14_srch_hot_load_err, "热搜加载失败")
                        )
                    }
                }
        }
    }
}
