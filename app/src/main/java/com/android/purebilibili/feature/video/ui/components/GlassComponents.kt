package com.android.purebilibili.feature.video.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Cover duration overlay. Matches the home feed shadow text, not a black capsule. */
@Composable
fun GlassDurationTag(
    duration: String,
    modifier: Modifier = Modifier
) {
    com.android.purebilibili.feature.home.components.cards.VideoCardCoverDurationText(
        text = duration,
        modifier = modifier,
    )
}
