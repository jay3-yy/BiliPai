package com.android.purebilibili.navigation3

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.android.purebilibili.core.ui.transition.VideoCardSourceChromeSnapshot
import com.android.purebilibili.core.ui.transition.VideoCardSourceLayout
import com.android.purebilibili.core.util.HomeCoverReturnPrefetchEntry
import com.android.purebilibili.core.util.resolveHomeCoverReturnPrefetchCandidates
import com.android.purebilibili.core.util.VideoCardPixelOwner

private const val MAX_RETURN_ASPECT_DRIFT_RATIO = 1.35f

/** 窗口旋转、折叠姿态切换或列数重排导致卡片长宽比剧变时，不再硬按旧比例映射返回。 */
internal fun isReturnBoundsCompatibleWithRecordedGeometry(
    original: Rect,
    current: Rect,
): Boolean {
    if (original.width <= 1f || original.height <= 1f ||
        current.width <= 1f || current.height <= 1f
    ) return false
    val originalAspect = original.width / original.height
    val currentAspect = current.width / current.height
    val ratio = if (currentAspect >= originalAspect) {
        currentAspect / originalAspect
    } else {
        originalAspect / currentAspect
    }
    return ratio.isFinite() && ratio <= MAX_RETURN_ASPECT_DRIFT_RATIO
}

/** 来源卡片必须与当前宿主视口存在有效交集，避免旋转或分屏缩放后飞向屏外坐标。 */
internal fun isVideoCardSourceBoundsUsableInHost(
    sourceBounds: Rect?,
    hostBounds: Rect?,
): Boolean {
    val source = sourceBounds?.takeIf {
        it.left.isFinite() && it.top.isFinite() && it.right.isFinite() && it.bottom.isFinite() &&
            it.width > 1f && it.height > 1f
    } ?: return false
    val host = hostBounds?.takeIf { it.width > 1f && it.height > 1f } ?: return true
    return source.right > host.left &&
        source.left < host.right &&
        source.bottom > host.top &&
        source.top < host.bottom
}

internal data class VideoCardSourceGeometry(
    val card: Rect?,
    val cover: Rect?,
    val info: Rect?,
)

/**
 * A click-time snapshot of the source card used for the complete detail round trip.
 *
 * Return geometry is refreshed only through the captured source anchor. The click-time
 * measurements preserve the card's internal proportions, and the anchor identifies the same
 * card even when the list refreshes or the viewport changes.
 */
internal data class VideoCardTransitionSession(
    val bvid: String,
    val sourceRoute: String?,
    val sourceKey: String?,
    val cardBounds: Rect?,
    val coverBounds: Rect?,
    /**
     * 点击时冻结的**信息面**（标题/统计/UP/日期）矩形，供重建来源卡壳的信息板落位。
     *
     * 与 [cardBounds]/[coverBounds] 同一坐标系（Root），因此三者可以互相做相对运算。
     */
    val infoBounds: Rect? = null,
    val sourceCornerDp: Int?,
    val cardSourceDirection: BiliPaiNavCardSourceDirection,
    val coverIdentity: String?,
    val cardFullyVisible: Boolean,
    val isSingleColumnCard: Boolean,
    val sourceLayout: VideoCardSourceLayout,
    val sourceChromeSnapshot: VideoCardSourceChromeSnapshot?,
    /** Navigation-host origin frozen at click, so the landing rect stays in one coordinate space. */
    val hostOriginInRoot: Offset = Offset.Zero,
    val sourcePixelOwner: VideoCardPixelOwner? = null,
    val sourceAnchor: com.android.purebilibili.core.ui.transition.VideoCardSourceAnchor? = null,
    val hasCompleteSourcePixels: Boolean = false,
    val returnCovers: List<HomeCoverReturnPrefetchEntry> = emptyList(),
    // Keep the measured proportions when the source is temporarily outside the resized viewport.
    private val recordedGeometry: VideoCardSourceGeometry =
        VideoCardSourceGeometry(cardBounds, coverBounds, infoBounds),
) {
    val sourceInstanceId: Long?
        get() = sourcePixelOwner?.sourceInstanceId

    val hasUsableSourceGeometry: Boolean
        get() = cardBounds != null && (cardFullyVisible || hasCompleteSourcePixels)

    fun refreshedForReturn(): VideoCardTransitionSession {
        val anchor = sourceAnchor ?: return this
        val fullyVisibleBounds = anchor.boundsInRoot()
        // 与进入共用部分可见策略；落位不会使已经完整捕获的整卡像素变成局部截图。
        val currentBounds = fullyVisibleBounds ?: anchor.boundsInRoot(allowPartial = hasCompleteSourcePixels)
        return withReturnBounds(currentBounds, fullyVisible = fullyVisibleBounds != null).copy(
            sourceCornerDp = anchor.cornerRadiusDp() ?: sourceCornerDp,
        )
    }

    /** 封面和信息面保持卡片内的实测相对位置，不重新按宽高比猜测布局。 */
    internal fun withReturnBounds(current: Rect?, fullyVisible: Boolean = true): VideoCardTransitionSession {
        val original = recordedGeometry.card
        if (current == null || original == null ||
            !isReturnBoundsCompatibleWithRecordedGeometry(original, current)
        ) {
            return copy(cardBounds = null, coverBounds = null, infoBounds = null, cardFullyVisible = false)
        }
        fun Rect.relocate() = Rect(
            current.left + (left - original.left) * current.width / original.width,
            current.top + (top - original.top) * current.height / original.height,
            current.left + (right - original.left) * current.width / original.width,
            current.top + (bottom - original.top) * current.height / original.height,
        )
        return copy(
            cardBounds = current,
            coverBounds = recordedGeometry.cover?.relocate(),
            infoBounds = recordedGeometry.info?.relocate(),
            cardFullyVisible = fullyVisible,
        )
    }

    companion object {
        fun create(
            bvid: String,
            source: BiliPaiVideoSource,
            recordedSourceKey: String?,
            cardBounds: Rect?,
            coverBounds: Rect? = null,
            infoBounds: Rect? = null,
            sourceCornerDp: Int?,
            cardSourceDirection: BiliPaiNavCardSourceDirection,
            coverIdentity: String?,
            cardFullyVisible: Boolean,
            isSingleColumnCard: Boolean,
            sourceLayout: VideoCardSourceLayout = VideoCardSourceLayout.COVER_ONLY,
            sourceChromeSnapshot: VideoCardSourceChromeSnapshot? = null,
            hostOriginInRoot: Offset = Offset.Zero,
            sourcePixelOwner: VideoCardPixelOwner? = null,
            sourceAnchor: com.android.purebilibili.core.ui.transition.VideoCardSourceAnchor? = null,
            hasCompleteSourcePixels: Boolean = false,
            visibleCovers: List<HomeCoverReturnPrefetchEntry> = emptyList(),
        ): VideoCardTransitionSession {
            val normalizedBvid = bvid.trim()
            val sourceBvid = source.key
                ?.substringAfterLast(':', missingDelimiterValue = "")
                ?.trim()
            val ownsRecordedGeometry = normalizedBvid.isNotEmpty() &&
                sourceBvid == normalizedBvid &&
                source.key != null && source.key == recordedSourceKey
            val chrome = sourceChromeSnapshot.takeIf { ownsRecordedGeometry }
            val clickedCover = chrome?.let {
                HomeCoverReturnPrefetchEntry(
                    normalizedBvid, it.coverUrl, it.coverCacheKey, it.coverDecodeWidthPx, it.coverDecodeHeightPx,
                )
            }
            return VideoCardTransitionSession(
                bvid = normalizedBvid,
                sourceAnchor = sourceAnchor,
                hasCompleteSourcePixels = ownsRecordedGeometry && hasCompleteSourcePixels,
                sourceRoute = normalizeBiliPaiVideoSourceRoute(source.route),
                sourceKey = source.key?.trim()?.takeIf(String::isNotEmpty),
                cardBounds = cardBounds?.takeIf { ownsRecordedGeometry }?.let {
                    Rect(it.left, it.top, it.right, it.bottom)
                },
                coverBounds = coverBounds?.takeIf { ownsRecordedGeometry }?.let {
                    Rect(it.left, it.top, it.right, it.bottom)
                },
                infoBounds = infoBounds?.takeIf { ownsRecordedGeometry }?.let {
                    Rect(it.left, it.top, it.right, it.bottom)
                },
                sourceCornerDp = sourceCornerDp
                    ?.takeIf { ownsRecordedGeometry }
                    ?.coerceAtLeast(0),
                cardSourceDirection = cardSourceDirection.takeIf { ownsRecordedGeometry }
                    ?: BiliPaiNavCardSourceDirection.NONE,
                coverIdentity = coverIdentity?.trim()?.takeIf(String::isNotEmpty),
                cardFullyVisible = ownsRecordedGeometry && cardFullyVisible,
                isSingleColumnCard = isSingleColumnCard,
                sourceLayout = sourceLayout,
                sourceChromeSnapshot = chrome,
                returnCovers = resolveHomeCoverReturnPrefetchCandidates(
                    visibleEntries = visibleCovers,
                    sourceBvid = normalizedBvid,
                    clickedCover = clickedCover,
                ),
                hostOriginInRoot = hostOriginInRoot,
                sourcePixelOwner = sourcePixelOwner.takeIf {
                    ownsRecordedGeometry && it?.sourceKey == source.key
                },
            )
        }
    }
}
