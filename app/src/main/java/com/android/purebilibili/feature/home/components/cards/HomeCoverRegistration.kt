package com.android.purebilibili.feature.home.components.cards

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.unit.IntSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.remember
import com.android.purebilibili.core.util.CardPositionManager
import com.android.purebilibili.feature.home.HomeCoverRequestSpec
import com.android.purebilibili.core.util.HomeCoverViewport
import com.android.purebilibili.core.util.HomeCoverReturnPrefetchEntry
import com.android.purebilibili.core.util.HomeCoverReturnPrefetchRegistry

internal val LocalHomeCoverViewport = staticCompositionLocalOf<HomeCoverViewport?> { null }

@Composable
internal fun RegisterVideoCardCover(
    allowed: State<Boolean>,
    bvid: String,
    url: String,
    cacheKey: String,
    spec: HomeCoverRequestSpec?,
    measuredSize: State<IntSize>,
) {
    if (!allowed.value) return
    RegisterVisibleHomeCover(
        allowed = true,
        bvid = bvid,
        url = url,
        cacheKey = cacheKey,
        widthPx = spec?.widthPx ?: measuredSize.value.width,
        heightPx = spec?.heightPx ?: measuredSize.value.height,
    )
}

/** Publish once per visible session and cover identity; leaving keeps the return snapshot. */
@Composable
internal fun RegisterVisibleHomeCover(
    allowed: Boolean,
    bvid: String,
    url: String,
    cacheKey: String,
    widthPx: Int,
    heightPx: Int,
) {
    if (!allowed || widthPx <= 0 || heightPx <= 0) return
    val viewport = LocalHomeCoverViewport.current
    DisposableEffect(viewport, bvid, url, cacheKey, widthPx, heightPx) {
        val entry = HomeCoverReturnPrefetchEntry(bvid.trim(), url, cacheKey, widthPx, heightPx)
        HomeCoverReturnPrefetchRegistry.onCardVisible(entry)
        val owner = viewport?.register(entry)
        onDispose { if (viewport != null && owner != null) viewport.unregister(owner) }
    }
}


internal data class PinnedVideoCardCover(
    val url: String,
    val cacheKey: String,
    val spec: HomeCoverRequestSpec?,
)

/** 只让实际点击的卡片继承冻结图源。父详情恢复后不能使用子详情最后一次点击的快照。 */
@Composable
internal fun rememberPinnedVideoCardCover(
    isSharedReturnTarget: Boolean,
    sourceInstanceId: Long,
    url: String,
    cacheKey: String,
    spec: HomeCoverRequestSpec?,
): PinnedVideoCardCover? {
    if (!shouldPinVideoCardCoverForSharedReturn(isSharedReturnTarget)) return null
    val owner = CardPositionManager.lastClickedVideoPixelOwner
    val snapshot = if (owner?.sourceInstanceId == sourceInstanceId &&
        CardPositionManager.isActiveVideoCardPixelOwner(owner)
    ) CardPositionManager.lastClickedVideoSourceChromeSnapshot else null
    return remember(owner, sourceInstanceId, snapshot) {
        if (snapshot == null || snapshot.coverUrl.isBlank() || snapshot.coverCacheKey.isBlank()) {
            PinnedVideoCardCover(url, cacheKey, spec)
        } else {
            val size = if (snapshot.coverDecodeWidthPx > 0 && snapshot.coverDecodeHeightPx > 0) {
                HomeCoverRequestSpec(snapshot.coverDecodeWidthPx, snapshot.coverDecodeHeightPx)
            } else null
            PinnedVideoCardCover(snapshot.coverUrl, snapshot.coverCacheKey, size)
        }
    }
}
