package com.android.purebilibili.feature.home

import androidx.compose.foundation.pager.PagerScope
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import com.android.purebilibili.core.ui.common.HOME_PAGER_HORIZONTAL_LOCK_SLOP_MULTIPLIER
import com.android.purebilibili.core.ui.components.AppHorizontalPager

internal class HomePagerViewConfiguration(val base: ViewConfiguration) : ViewConfiguration by base {
    override val touchSlop: Float
        get() = base.touchSlop * HOME_PAGER_HORIZONTAL_LOCK_SLOP_MULTIPLIER
}

@Composable
internal fun HomeCategoryPager(
    state: PagerState,
    useNativeGestures: Boolean,
    userScrollEnabled: Boolean,
    modifier: Modifier,
    key: ((Int) -> Any)? = null,
    pageContent: @Composable PagerScope.(Int) -> Unit,
) {
    val base = LocalViewConfiguration.current
    val pagerConfiguration = remember(base, useNativeGestures) {
        if (useNativeGestures) HomePagerViewConfiguration(base) else base
    }
    CompositionLocalProvider(LocalViewConfiguration provides pagerConfiguration) {
        AppHorizontalPager(
            state = state,
            modifier = modifier,
            userScrollEnabled = userScrollEnabled,
            useNativeGestures = useNativeGestures,
            key = key,
        ) { page ->
            val pageScope = this
            // Leave the feed and the hero carousel on the platform slop.
            CompositionLocalProvider(LocalViewConfiguration provides base) {
                pageScope.pageContent(page)
            }
        }
    }
}
