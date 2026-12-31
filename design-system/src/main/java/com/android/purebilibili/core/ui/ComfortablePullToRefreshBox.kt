package com.android.purebilibili.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComfortablePullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    state: PullToRefreshState = rememberPullToRefreshState(),
    contentAlignment: Alignment = Alignment.TopStart,
    enabled: Boolean = true,
    indicator: @Composable BoxScope.() -> Unit = {
        AdaptivePullToRefreshDefaultIndicator(
            isRefreshing = isRefreshing,
            state = state,
        )
    },
    content: @Composable BoxScope.() -> Unit,
) {
    val wheelReleaseModifier = rememberPullToRefreshMouseWheelReleaseModifier(
        enabled = enabled,
        isRefreshing = isRefreshing,
        isPulled = { state.distanceFraction > 0.001f && !state.isAnimating },
    )
    Box(
        modifier
            .pullToRefresh(
                state = state,
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                enabled = enabled,
                threshold = resolvePullRefreshThresholdDp().dp
            )
            .then(wheelReleaseModifier),
        contentAlignment = contentAlignment,
    ) {
        content()
        if (enabled || isRefreshing) indicator()
    }
}
