package com.android.purebilibili.feature.video.ui.pager

import com.android.purebilibili.data.model.response.Owner
import com.android.purebilibili.data.model.response.Page
import com.android.purebilibili.data.model.response.RelatedVideo
import com.android.purebilibili.data.model.response.Stat
import com.android.purebilibili.data.model.response.UgcEpisode
import com.android.purebilibili.data.model.response.UgcSeason
import com.android.purebilibili.data.model.response.ViewInfo
import com.android.purebilibili.feature.video.playback.next.episodesInPublishOrder
import com.android.purebilibili.feature.video.playback.next.isSeasonEpisode

internal data class PortraitCollectionNeighbors(
    val previous: List<Any> = emptyList(),
    val followUps: List<Any> = emptyList(),
)

/**
 * Resolve previous and follow-up items for a multi-P and/or UGC season video inside portrait
 * immersive. Multi-P parts of the current video always take priority before crossing into
 * adjacent UGC season episodes, following [reverseSeason] when ordered.
 *
 * Items within the active collection/multi-P are intentionally exempt from vertical-only
 * recommendation filtering so episodes are never silently skipped.
 */
internal fun shouldExpandPortraitSeasonQueue(
    currentBvid: String,
    initialEntryBvid: String,
    seasonId: Long?,
    activatedSeasonIds: Set<Long>,
): Boolean {
    val normalizedCurrent = currentBvid.trim()
    val normalizedInitial = initialEntryBvid.trim()
    if (normalizedCurrent.isNotEmpty() && normalizedCurrent == normalizedInitial) {
        return true
    }
    val validSeasonId = seasonId?.takeIf { it > 0L } ?: return false
    return validSeasonId in activatedSeasonIds
}

/**
 * 仅在当前合集属于入口合集或用户主动选集激活的合集时，才允许竖屏自动续播与下一集卡片接管为合集连播；
 * 推荐流中偶遇的普通合集视频应继续沿竖屏推荐流下滑切到下一条推荐视频。
 */
internal fun resolvePortraitActiveSeasonPlaybackInfo(
    lastLoadedCollectionInfo: ViewInfo?,
    currentPlayingBvid: String?,
    currentPlayingCid: Long,
    initialEntryBvid: String,
    activatedSeasonIds: Set<Long>,
    isExternalPlaylist: Boolean,
): ViewInfo? {
    if (isExternalPlaylist) return null
    val info = lastLoadedCollectionInfo ?: return null
    if (info.bvid != currentPlayingBvid || !info.isSeasonEpisode()) return null
    val includeSeason = shouldExpandPortraitSeasonQueue(
        currentBvid = info.bvid,
        initialEntryBvid = initialEntryBvid,
        seasonId = info.ugc_season?.id,
        activatedSeasonIds = activatedSeasonIds,
    )
    if (!includeSeason) return null
    return info.copy(cid = currentPlayingCid)
}

internal fun resolvePortraitCollectionNeighbors(
    info: ViewInfo,
    currentCid: Long = info.cid,
    enabled: Boolean = true,
    reverseSeason: Boolean = false,
    includeSeason: Boolean = true,
): PortraitCollectionNeighbors {
    if (!enabled) return PortraitCollectionNeighbors()

    val validPages = info.pages.filter { it.cid > 0L }
    val previousPages: List<Any>
    val nextPages: List<Any>
    if (validPages.size > 1) {
        val currentPageIndex = validPages.indexOfFirst { it.cid == currentCid }
            .takeIf { it >= 0 }
            ?: validPages.indexOfFirst { it.cid == info.cid }.coerceAtLeast(0)
        previousPages = validPages.take(currentPageIndex).map { page ->
            toPortraitMultiPageItem(info = info, page = page)
        }
        nextPages = validPages.drop(currentPageIndex + 1).map { page ->
            toPortraitMultiPageItem(info = info, page = page)
        }
    } else {
        previousPages = emptyList()
        nextPages = emptyList()
    }

    val season = if (includeSeason) info.ugc_season else null
    val previousSeason: List<Any>
    val nextSeason: List<Any>
    if (season != null) {
        val orderedEpisodes = season.episodesInPublishOrder()
            .let { if (reverseSeason) it.reversed() else it }
            .filter { episode ->
                episode.bvid.trim().isNotEmpty() || episode.aid > 0L
            }
        val currentBvid = info.bvid.trim()
        val currentEpIndex = orderedEpisodes.indexOfFirst { episode ->
            val episodeBvid = episode.bvid.trim().ifBlank {
                if (episode.aid > 0L) "av${episode.aid}" else ""
            }
            (currentBvid.isNotEmpty() && episodeBvid == currentBvid) ||
                (currentCid > 0L && episode.cid == currentCid)
        }
        if (currentEpIndex >= 0) {
            previousSeason = orderedEpisodes.take(currentEpIndex).map { episode ->
                toPortraitSeasonEpisodeItem(
                    episode = episode,
                    season = season,
                    fallbackOwner = info.owner,
                )
            }
            nextSeason = orderedEpisodes.drop(currentEpIndex + 1).map { episode ->
                toPortraitSeasonEpisodeItem(
                    episode = episode,
                    season = season,
                    fallbackOwner = info.owner,
                )
            }
        } else {
            previousSeason = emptyList()
            nextSeason = emptyList()
        }
    } else {
        previousSeason = emptyList()
        nextSeason = emptyList()
    }

    return PortraitCollectionNeighbors(
        previous = previousSeason + previousPages,
        followUps = nextPages + nextSeason,
    )
}

private fun toPortraitMultiPageItem(
    info: ViewInfo,
    page: Page,
): Any {
    val partTitle = page.part.ifBlank { "P${page.page.coerceAtLeast(1)}" }
    val base = RelatedVideo(
        aid = info.aid,
        bvid = info.bvid,
        cid = page.cid,
        title = partTitle,
        pic = info.pic,
        owner = info.owner,
        stat = info.stat,
        duration = page.duration.toInt().coerceAtLeast(0),
        pubdate = info.pubdate,
    )
    return if (info.ugc_season != null) {
        buildPortraitCollectionPageItem(
            existing = base,
            targetBvid = info.bvid,
            targetCid = page.cid,
            collectionContext = info.ugc_season,
        )
    } else {
        base
    }
}

private fun toPortraitSeasonEpisodeItem(
    episode: UgcEpisode,
    season: UgcSeason,
    fallbackOwner: Owner,
): ViewInfo {
    val episodeBvid = episode.bvid.trim().ifBlank {
        if (episode.aid > 0L) "av${episode.aid}" else ""
    }
    val arc = episode.arc
    return ViewInfo(
        bvid = episodeBvid,
        aid = episode.aid.takeIf { it > 0L } ?: (arc?.aid ?: 0L),
        cid = episode.cid,
        title = episode.title.ifBlank { arc?.title.orEmpty() }.ifBlank { episodeBvid },
        pic = arc?.pic?.ifBlank { season.cover } ?: season.cover,
        owner = fallbackOwner,
        stat = arc?.stat ?: Stat(),
        pubdate = arc?.pubdate ?: 0L,
        pages = episode.pages,
        ugc_season = season,
    )
}

/**
 * Legacy follow-up helper kept for callers/tests expecting [RelatedVideo] follow-ups.
 */
internal fun resolvePortraitCollectionFollowUps(
    info: ViewInfo,
    currentCid: Long = info.cid,
    onlyVertical: Boolean = false,
    minVerticalRatio: Float = 1.0f,
    enabled: Boolean = true,
    reverseSeason: Boolean = false,
): List<RelatedVideo> {
    if (!enabled) return emptyList()
    val neighbors = resolvePortraitCollectionNeighbors(
        info = info,
        currentCid = currentCid,
        enabled = true,
        reverseSeason = reverseSeason,
    )
    return neighbors.followUps.mapNotNull { item ->
        when (item) {
            is RelatedVideo -> item
            is ViewInfo -> RelatedVideo(
                aid = item.aid,
                bvid = item.bvid,
                cid = item.cid,
                title = item.title,
                pic = item.pic,
                owner = item.owner,
                stat = item.stat,
                duration = item.pages.firstOrNull { it.cid == item.cid }?.duration?.toInt()?.coerceAtLeast(0) ?: 0,
                pubdate = item.pubdate,
            )
            else -> null
        }
    }
}

internal fun resolvePortraitMultiPageFollowUps(
    info: ViewInfo,
    currentCid: Long = info.cid,
    onlyVertical: Boolean = false,
    minVerticalRatio: Float = 1.0f,
): List<RelatedVideo> {
    val pages = info.pages.filter { it.cid > 0L }
    if (pages.size <= 1) return emptyList()

    val currentIndex = pages.indexOfFirst { it.cid == currentCid }
        .takeIf { it >= 0 }
        ?: pages.indexOfFirst { it.cid == info.cid }.coerceAtLeast(0)

    return pages.drop(currentIndex + 1).mapNotNull { page ->
        val effectiveDimension = page.dimension?.takeIf { it.width > 0 && it.height > 0 } ?: info.dimension
        val pageIsVertical = effectiveDimension?.takeIf { it.width > 0 && it.height > 0 }
            ?.isVerticalAtRatio(minVerticalRatio)
        if (onlyVertical && pageIsVertical != true) return@mapNotNull null
        RelatedVideo(
            aid = info.aid,
            bvid = info.bvid,
            cid = page.cid,
            title = page.part.ifBlank { "P${page.page.coerceAtLeast(1)}" },
            pic = info.pic,
            owner = info.owner,
            stat = info.stat,
            duration = page.duration.toInt().coerceAtLeast(0),
            pubdate = info.pubdate,
            isVertical = pageIsVertical,
        )
    }
}

/**
 * Whether auto-continue (CONTINUE_CURRENT_LOGIC) should advance to [nextItem].
 * True for multi-P or an explicitly selected season episode already present in the pager;
 * false for the normal related feed.
 */
internal fun shouldPortraitAutoContinueToNextItem(
    currentItem: Any?,
    nextItem: Any?,
    currentLoadedInfo: ViewInfo? = null
): Boolean {
    val current = currentItem?.let(::resolvePortraitPagePlaybackIdentity) ?: return false
    val next = nextItem?.let(::resolvePortraitPagePlaybackIdentity) ?: return false
    if (current.bvid.isBlank() || next.bvid.isBlank()) return false

    // Multi-P: same bvid, different cid.
    if (current.bvid == next.bvid && next.cid > 0L && next.cid != current.cid) {
        return true
    }

    // Season: next episode listed in current video's ugc_season.
    val season = currentLoadedInfo?.ugc_season ?: return false
    if (currentLoadedInfo.bvid.trim() != current.bvid) return false
    val episodes = season.sections.flatMap { it.episodes }
    return episodes.any { episode ->
        val episodeBvid = episode.bvid.trim().ifBlank {
            if (episode.aid > 0L) "av${episode.aid}" else ""
        }
        episodeBvid == next.bvid || (next.cid > 0L && episode.cid == next.cid)
    }
}

/**
 * Insert collection previous items immediately before [currentPage] and follow-ups immediately
 * after [currentPage], skipping bvids/cids already present anywhere in [pageItems].
 */
internal fun resolvePortraitCollectionBidirectionalInjectionPlan(
    pageItems: List<Any>,
    currentPage: Int,
    neighbors: PortraitCollectionNeighbors,
): PortraitCollectionNeighbors {
    if (currentPage !in pageItems.indices) return PortraitCollectionNeighbors()
    if (neighbors.previous.isEmpty() && neighbors.followUps.isEmpty()) return PortraitCollectionNeighbors()

    val existingKeys = pageItems.mapNotNull { item ->
        resolvePortraitPagePlaybackIdentity(item)?.let { identity ->
            portraitCollectionIdentityKey(identity.bvid, identity.cid)
        }
    }.toMutableSet()

    fun filterUnique(candidates: List<Any>): List<Any> = candidates.filter { candidate ->
        val identity = resolvePortraitPagePlaybackIdentity(candidate) ?: return@filter false
        val bvid = identity.bvid.trim()
        if (bvid.isEmpty()) return@filter false
        val key = portraitCollectionIdentityKey(bvid, identity.cid)
        if (key in existingKeys) return@filter false
        existingKeys += key
        true
    }

    return PortraitCollectionNeighbors(
        previous = filterUnique(neighbors.previous),
        followUps = filterUnique(neighbors.followUps),
    )
}

/**
 * Insert collection follow-ups immediately after [currentPage], before unrelated feed items.
 * Skips bvids/cids already present later in the list.
 */
internal fun resolvePortraitCollectionInjectionPlan(
    pageItems: List<Any>,
    currentPage: Int,
    followUps: List<RelatedVideo>
): List<RelatedVideo> {
    if (followUps.isEmpty()) return emptyList()
    if (currentPage !in pageItems.indices) return emptyList()

    val existingKeys = pageItems.mapNotNull { item ->
        resolvePortraitPagePlaybackIdentity(item)?.let { identity ->
            portraitCollectionIdentityKey(identity.bvid, identity.cid)
        }
    }.toMutableSet()

    return followUps.filter { candidate ->
        val bvid = candidate.bvid.trim()
        if (bvid.isEmpty()) return@filter false
        val key = portraitCollectionIdentityKey(bvid, candidate.cid)
        if (key in existingKeys) return@filter false
        existingKeys += key
        true
    }
}

internal fun portraitCollectionIdentityKey(bvid: String, cid: Long): String {
    val normalized = bvid.trim()
    return if (cid > 0L) "$normalized#$cid" else normalized
}

/**
 * Find a pager index for a multi-P / season selection from the detail sheet.
 * Prefer exact bvid+cid; fall back to bvid-only when cid is unknown.
 */
internal fun resolvePortraitCollectionPageIndex(
    pageItems: List<Any>,
    targetBvid: String,
    targetCid: Long
): Int {
    val normalizedBvid = targetBvid.trim()
    if (normalizedBvid.isEmpty()) return -1
    if (targetCid > 0L) {
        val exact = pageItems.indexOfFirst { candidate ->
            val identity = resolvePortraitPagePlaybackIdentity(candidate) ?: return@indexOfFirst false
            identity.bvid == normalizedBvid && identity.cid == targetCid
        }
        if (exact >= 0) return exact
    }
    return pageItems.indexOfFirst { candidate ->
        val identity = resolvePortraitPagePlaybackIdentity(candidate) ?: return@indexOfFirst false
        identity.bvid == normalizedBvid && (targetCid <= 0L || identity.cid <= 0L)
    }
}

/**
 * Keep the UGC-season identity on an explicitly selected collection page.
 * Recommendation pages normally stay lightweight [RelatedVideo] values, but a collection click
 * carries screen data that [RelatedVideo] cannot represent and therefore promotes the target to
 * [ViewInfo]. The subsequent detail response will enrich this seed without dropping the season.
 */
internal fun buildPortraitCollectionPageItem(
    existing: Any?,
    targetBvid: String,
    targetCid: Long,
    collectionContext: UgcSeason?,
): Any {
    val normalizedBvid = targetBvid.trim()
    val normalizedCid = targetCid.coerceAtLeast(0L)
    return when (existing) {
        is ViewInfo -> existing.copy(
            bvid = normalizedBvid.ifBlank { existing.bvid },
            cid = normalizedCid.takeIf { it > 0L } ?: existing.cid,
            ugc_season = collectionContext ?: existing.ugc_season,
        )
        is RelatedVideo -> {
            if (collectionContext == null) {
                existing
            } else {
                toViewInfoForPortraitDetail(existing).copy(
                    cid = normalizedCid.takeIf { it > 0L } ?: existing.cid,
                    ugc_season = collectionContext,
                )
            }
        }
        else -> {
            if (collectionContext == null) {
                RelatedVideo(bvid = normalizedBvid, cid = normalizedCid, title = normalizedBvid)
            } else {
                ViewInfo(
                    bvid = normalizedBvid,
                    cid = normalizedCid,
                    title = normalizedBvid,
                    ugc_season = collectionContext,
                )
            }
        }
    }
}
