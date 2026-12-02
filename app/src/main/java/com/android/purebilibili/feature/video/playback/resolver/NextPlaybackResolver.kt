package com.android.purebilibili.feature.video.playback.resolver

import com.android.purebilibili.feature.video.player.ExternalPlaylistSource

internal enum class AudioNextPlaybackStrategy {
    PLAY_EXTERNAL_PLAYLIST,
    PAGE_THEN_SEASON_THEN_RELATED
}

internal enum class PlayInOrderNextSource {
    PAGE_OR_SEASON,
    PLAYLIST,
    NONE
}

internal enum class PlaybackNavigationTarget {
    PAGE_OR_SEASON,
    PLAYLIST,
    DIRECT_QUEUE
}

/** 仅收藏夹、稍后再看等显式外部队列在跨视频边界时屏蔽合集；UP 主空间允许先播完分 P 与合集。 */
internal fun shouldExternalPlaylistBlockSeason(
    isExternalPlaylist: Boolean,
    externalPlaylistSource: ExternalPlaylistSource = ExternalPlaylistSource.UNKNOWN
): Boolean = isExternalPlaylist &&
    externalPlaylistSource != ExternalPlaylistSource.SPACE &&
    externalPlaylistSource != ExternalPlaylistSource.NONE

private fun resolvePlayInOrderSource(
    isExternalPlaylist: Boolean,
    externalPlaylistSource: ExternalPlaylistSource = ExternalPlaylistSource.UNKNOWN,
    hasPageTarget: Boolean,
    hasSeasonTarget: Boolean,
    hasPlaylistTarget: Boolean
): PlayInOrderNextSource {
    val blocksSeason = shouldExternalPlaylistBlockSeason(isExternalPlaylist, externalPlaylistSource)
    return when {
        hasPageTarget -> PlayInOrderNextSource.PAGE_OR_SEASON
        !blocksSeason && hasSeasonTarget -> PlayInOrderNextSource.PAGE_OR_SEASON
        hasPlaylistTarget -> PlayInOrderNextSource.PLAYLIST
        else -> PlayInOrderNextSource.NONE
    }
}

internal fun resolvePlayInOrderNextSource(
    isExternalPlaylist: Boolean,
    hasNextPage: Boolean,
    hasNextSeasonEpisode: Boolean,
    hasNextPlaylistItem: Boolean,
    externalPlaylistSource: ExternalPlaylistSource = ExternalPlaylistSource.UNKNOWN,
): PlayInOrderNextSource {
    return resolvePlayInOrderSource(
        isExternalPlaylist = isExternalPlaylist,
        externalPlaylistSource = externalPlaylistSource,
        hasPageTarget = hasNextPage,
        hasSeasonTarget = hasNextSeasonEpisode,
        hasPlaylistTarget = hasNextPlaylistItem
    )
}

internal fun resolvePlayInOrderPreviousSource(
    isExternalPlaylist: Boolean,
    hasPreviousPage: Boolean,
    hasPreviousSeasonEpisode: Boolean,
    hasPreviousPlaylistItem: Boolean,
    externalPlaylistSource: ExternalPlaylistSource = ExternalPlaylistSource.UNKNOWN,
): PlayInOrderNextSource {
    return resolvePlayInOrderSource(
        isExternalPlaylist = isExternalPlaylist,
        externalPlaylistSource = externalPlaylistSource,
        hasPageTarget = hasPreviousPage,
        hasSeasonTarget = hasPreviousSeasonEpisode,
        hasPlaylistTarget = hasPreviousPlaylistItem
    )
}

internal fun resolveAudioNextPlaybackStrategy(
    isExternalPlaylist: Boolean,
    externalPlaylistSource: ExternalPlaylistSource
): AudioNextPlaybackStrategy {
    if (!shouldExternalPlaylistBlockSeason(isExternalPlaylist, externalPlaylistSource)) {
        return AudioNextPlaybackStrategy.PAGE_THEN_SEASON_THEN_RELATED
    }
    return AudioNextPlaybackStrategy.PLAY_EXTERNAL_PLAYLIST
}

internal fun resolvePlaybackNavigationTargets(
    strategy: AudioNextPlaybackStrategy,
    hasPageTarget: Boolean,
    hasSeasonTarget: Boolean,
    hasPlaylistTarget: Boolean
): List<PlaybackNavigationTarget> {
    if (strategy == AudioNextPlaybackStrategy.PLAY_EXTERNAL_PLAYLIST) {
        // Parts stay in the current video; only the video boundary belongs to the external queue.
        return when {
            hasPageTarget -> listOf(PlaybackNavigationTarget.PAGE_OR_SEASON)
            hasPlaylistTarget -> listOf(PlaybackNavigationTarget.PLAYLIST)
            else -> emptyList()
        }
    }

    return buildList {
        if (hasPageTarget || hasSeasonTarget) {
            add(PlaybackNavigationTarget.PAGE_OR_SEASON)
        }
        if (hasPlaylistTarget) {
            add(PlaybackNavigationTarget.PLAYLIST)
        }
        add(PlaybackNavigationTarget.DIRECT_QUEUE)
    }
}
