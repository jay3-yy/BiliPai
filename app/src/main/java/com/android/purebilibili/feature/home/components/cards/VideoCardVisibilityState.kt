package com.android.purebilibili.feature.home.components.cards

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberUpdatedState
import com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onVisibilityChanged

/** One observer on the card root; home and card consumers share the actual window visibility. */
internal class VideoCardVisibilityState(pageAllowed: State<Boolean>? = null) {
    var visible by mutableStateOf(false)
        private set

    val imageWorkAllowed = pageAllowed?.let { page -> derivedStateOf { page.value && visible } }

    val observerModifier = Modifier.onVisibilityChanged(
        minFractionVisible = 0.01f,
        minDurationMs = 0L,
    ) { visible = it }
}

internal val LocalHomeCardVisibility = compositionLocalOf<VideoCardVisibilityState?> { null }

@Composable
internal fun rememberVideoCardVisibility(bvid: String, cid: Long): VideoCardVisibilityState =
    LocalHomeCardVisibility.current ?: remember(bvid, cid) { VideoCardVisibilityState() }

/** 首页共享同一份权限，独立卡片仍遵循所在页面和自身的曝光状态。 */
@Composable
internal fun rememberCardImageWorkAllowed(visibility: VideoCardVisibilityState): State<Boolean> {
    visibility.imageWorkAllowed?.let { return it }
    val page = rememberUpdatedState(LocalPageImageLoadingAllowed.current)
    return remember(visibility, page) { derivedStateOf { page.value && visibility.visible } }
}
