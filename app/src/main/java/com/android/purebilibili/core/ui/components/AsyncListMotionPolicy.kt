package com.android.purebilibili.core.ui.components

import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridItemScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.motion.AppMotionTokens

internal enum class AsyncListMotionPhase {
    Empty,
    Skeleton,
    InitialContent,
    SubsequentContent,
}

internal fun resolveAsyncListMotionPhase(
    initialContentPresented: Boolean,
    showSkeleton: Boolean,
    contentAvailable: Boolean,
): AsyncListMotionPhase = when {
    showSkeleton -> AsyncListMotionPhase.Skeleton
    !contentAvailable -> AsyncListMotionPhase.Empty
    !initialContentPresented -> AsyncListMotionPhase.InitialContent
    else -> AsyncListMotionPhase.SubsequentContent
}

@Composable
internal fun rememberAsyncListMotionPhase(
    scopeKey: Any?,
    showSkeleton: Boolean,
    contentAvailable: Boolean,
): AsyncListMotionPhase {
    var initialContentPresented by remember(scopeKey) { mutableStateOf(false) }
    LaunchedEffect(scopeKey, showSkeleton, contentAvailable) {
        if (!showSkeleton && contentAvailable) {
            initialContentPresented = true
        }
    }
    return resolveAsyncListMotionPhase(
        initialContentPresented = initialContentPresented,
        showSkeleton = showSkeleton,
        contentAvailable = contentAvailable,
    )
}

private data class AsyncListMotionSpecs(
    val fade: androidx.compose.animation.core.FiniteAnimationSpec<Float>,
    val placement: androidx.compose.animation.core.FiniteAnimationSpec<IntOffset>,
    val enabled: Boolean,
)

@Composable
private fun rememberAsyncListMotionSpecs(enabled: Boolean): AsyncListMotionSpecs {
    val motionEnabled = enabled &&
        LocalAppThemeConfig.current.uiEntranceAnimationEnabled &&
        LocalComponentMotionEnabled.current &&
        !LocalSystemReduceMotion.current
    return AsyncListMotionSpecs(
        fade = AppMotionTokens.standardSpec<Float>(),
        placement = remember { AppMotionTokens.resolveSpatialSpec<IntOffset>() },
        enabled = motionEnabled,
    )
}

@Composable
internal fun LazyItemScope.asyncListItemMotion(
    phase: AsyncListMotionPhase,
    enabled: Boolean = true,
): Modifier {
    val specs = rememberAsyncListMotionSpecs(enabled)
    return when (phase) {
        AsyncListMotionPhase.Skeleton -> if (specs.enabled) {
            Modifier.animateItem(
                fadeInSpec = specs.fade,
                placementSpec = null,
                fadeOutSpec = specs.fade,
            )
        } else Modifier
        AsyncListMotionPhase.SubsequentContent -> if (specs.enabled) {
            Modifier.animateItem(
                fadeInSpec = null,
                placementSpec = specs.placement,
                fadeOutSpec = null,
            )
        } else Modifier
        AsyncListMotionPhase.Empty,
        AsyncListMotionPhase.InitialContent -> Modifier
    }
}

@Composable
internal fun LazyGridItemScope.asyncGridItemMotion(
    phase: AsyncListMotionPhase,
    enabled: Boolean = true,
): Modifier {
    val specs = rememberAsyncListMotionSpecs(enabled)
    return when (phase) {
        AsyncListMotionPhase.Skeleton -> if (specs.enabled) {
            Modifier.animateItem(
                fadeInSpec = specs.fade,
                placementSpec = null,
                fadeOutSpec = specs.fade,
            )
        } else Modifier
        AsyncListMotionPhase.SubsequentContent -> if (specs.enabled) {
            Modifier.animateItem(
                fadeInSpec = null,
                placementSpec = specs.placement,
                fadeOutSpec = null,
            )
        } else Modifier
        AsyncListMotionPhase.Empty,
        AsyncListMotionPhase.InitialContent -> Modifier
    }
}

@Composable
internal fun LazyStaggeredGridItemScope.asyncStaggeredItemMotion(
    phase: AsyncListMotionPhase,
    enabled: Boolean = true,
): Modifier {
    val specs = rememberAsyncListMotionSpecs(enabled)
    return when (phase) {
        AsyncListMotionPhase.Skeleton -> if (specs.enabled) {
            Modifier.animateItem(
                fadeInSpec = specs.fade,
                placementSpec = null,
                fadeOutSpec = specs.fade,
            )
        } else Modifier
        AsyncListMotionPhase.SubsequentContent -> if (specs.enabled) {
            Modifier.animateItem(
                fadeInSpec = null,
                placementSpec = specs.placement,
                fadeOutSpec = null,
            )
        } else Modifier
        AsyncListMotionPhase.Empty,
        AsyncListMotionPhase.InitialContent -> Modifier
    }
}
