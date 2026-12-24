package com.android.purebilibili.feature.home

import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.feature.home.components.cards.resolveVideoCardCoverCacheKey
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

internal fun isOfficialFourByThreeCoverRatio(coverAspectRatio: Float): Boolean =
    abs(coverAspectRatio - HOME_FEED_OFFICIAL_COVER_ASPECT_RATIO) < 0.01f

/** 4:3 档位优先使用官方 pic_4_3 / cover43 封面，无专用封面或宽屏档位回退原 pic。 */
internal fun VideoItem.resolvePreferredCoverUrl(preferOfficial43: Boolean): String =
    if (preferOfficial43 && pic43.isNotBlank()) pic43 else pic

internal data class HomeCoverRequestSpec(
    val widthPx: Int,
    val heightPx: Int,
    val preferOfficial43Cover: Boolean = false,
    val crop: Boolean = true,
) {
    val cacheKeySuffix: String = if (crop) "source_${widthPx}x$heightPx" else "source_full_${widthPx}x$heightPx"

    // 完整显示档不让 CDN 居中裁切（crop = false），其他档位按卡片框比例裁切（_1c）。
    fun resolveUrl(url: String?): String =
        FormatUtils.buildSizedImageUrl(url, width = widthPx, height = heightPx, crop = crop)
}

/** Shared identity for the visible cover and its ahead-of-scroll preload. */
internal data class HomeCoverImageSource(val url: String, val cacheKey: String)

internal fun resolveHomeCoverImageSource(
    video: VideoItem,
    useLowQualityCover: Boolean,
    requestSpec: HomeCoverRequestSpec? = null,
    coverAspectRatio: Float? = null,
): HomeCoverImageSource {
    val preferOfficial43 = requestSpec?.preferOfficial43Cover
        ?: (coverAspectRatio != null && isOfficialFourByThreeCoverRatio(coverAspectRatio))
    val rawCoverUrl = video.resolvePreferredCoverUrl(preferOfficial43)
    return HomeCoverImageSource(
        url = requestSpec?.resolveUrl(rawCoverUrl)
            ?: FormatUtils.resolveVideoCoverUrl(rawCoverUrl, useLowQuality = useLowQualityCover),
        cacheKey = resolveVideoCardCoverCacheKey(
            video = video,
            useLowQualityCover = useLowQualityCover,
            requestSpec = requestSpec,
            rawCoverUrl = rawCoverUrl,
        ),
    )
}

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
        preferOfficial43Cover = isOfficialFourByThreeCoverRatio(coverAspectRatio),
        crop = coverAspectRatio != HOME_FEED_FULL_COVER_ASPECT_RATIO,
    )
}
