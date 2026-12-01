package com.android.purebilibili.feature.home

import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import com.android.purebilibili.core.ui.AppShapes

internal fun resolveHomeSkeletonCoverShape(cornerRadius: Dp): Shape {
    return AppShapes.topRounded(cornerRadius)
}

internal fun resolveHomeSkeletonInfoShape(cornerRadius: Dp): Shape {
    return AppShapes.bottomRounded(cornerRadius)
}

/**
 * Show the initial skeleton not only while `isLoading == true`, but also in the cold-start /
 * tab-switch window before `activateHomeFeed` -> `fetchData` sets `isLoading = true`.
 */
internal fun shouldShowHomeInitialSkeleton(
    category: HomeCategory,
    categoryState: CategoryContent,
): Boolean =
    category != HomeCategory.POPULAR &&
        category != HomeCategory.LIVE &&
        categoryState.videos.isEmpty() &&
        categoryState.liveRooms.isEmpty() &&
        categoryState.error == null
