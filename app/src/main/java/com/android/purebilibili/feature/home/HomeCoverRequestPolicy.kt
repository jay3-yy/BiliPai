package com.android.purebilibili.feature.home

import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.feature.home.components.cards.resolveVideoCardCoverCacheKey
import kotlin.math.ceil
import kotlin.math.roundToInt

internal data class HomeCoverRequestSpec(
    val widthPx: Int,
    val heightPx: Int,
) {
    val cacheKeySuffix: String = "source_${widthPx}x$heightPx"

    // Keep the source image proportional. The card owns fitting or cropping to its frame.
    fun resolveUrl(url: String?): String = FormatUtils.buildSizedImageUrl(url, width = widthPx)
}

/** Shared identity for the visible cover and its ahead-of-scroll preload. */
internal data class HomeCoverImageSource(val url: String, val cacheKey: String)

internal fun resolveHomeCoverImageSource(
    video: VideoItem,
    useLowQualityCover: Boolean,
    requestSpec: HomeCoverRequestSpec? = null,
): HomeCoverImageSource = HomeCoverImageSource(
    url = requestSpec?.resolveUrl(video.pic)
        ?: FormatUtils.resolveVideoCoverUrl(video.pic, useLowQuality = useLowQualityCover),
    cacheKey = resolveVideoCardCoverCacheKey(video, useLowQualityCover, requestSpec),
)

internal fun resolveHomeCoverRequestSpec(
    cardWidthDp: Float,
    density: Float,
    useLowQualityCover: Boolean,
    coverAspectRatio: Float,
): HomeCoverRequestSpec {
    val widthPx = if (useLowQualityCover) {
        240
    } else {
        val sampledWidthPx = ceil(cardWidthDp.coerceAtLeast(0f) * density.coerceAtLeast(0f)).toInt()
        // Small buckets preserve cache reuse across nearby viewport widths.
        (((sampledWidthPx + 31) / 32) * 32).coerceIn(64, 1280)
    }
    return HomeCoverRequestSpec(
        widthPx = widthPx,
        heightPx = (widthPx / coverAspectRatio).roundToInt(),
    )
}
