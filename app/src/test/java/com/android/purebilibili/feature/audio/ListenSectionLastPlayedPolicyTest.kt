package com.android.purebilibili.feature.audio

import com.android.purebilibili.core.store.LISTEN_SECTION_KEY_LOCAL
import com.android.purebilibili.core.store.LISTEN_SECTION_KEY_PLAYLISTS
import com.android.purebilibili.core.store.ListenSectionLastPlayed
import com.android.purebilibili.core.store.PlayHistoryStore
import com.android.purebilibili.core.store.formatListenSectionLastPlayedSubtitle
import com.android.purebilibili.core.store.resolveListenSectionLastPlayedProgressUpdate
import com.android.purebilibili.core.store.shouldShowListenSectionLastPlayedCard
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ListenSectionLastPlayedPolicyTest {

    @Test
    fun localAndPlaylistKeysAreIsolatedAndPlaylistsAreAccountScoped() {
        val localKeyAcc1 = PlayHistoryStore.sectionLastPlayedKeyName(LISTEN_SECTION_KEY_LOCAL, 1001L)
        val localKeyAcc2 = PlayHistoryStore.sectionLastPlayedKeyName(LISTEN_SECTION_KEY_LOCAL, 2002L)
        val playlistKeyAcc1 = PlayHistoryStore.sectionLastPlayedKeyName(LISTEN_SECTION_KEY_PLAYLISTS, 1001L)
        val playlistKeyAcc2 = PlayHistoryStore.sectionLastPlayedKeyName(LISTEN_SECTION_KEY_PLAYLISTS, 2002L)

        assertEquals(localKeyAcc1, localKeyAcc2)
        assertNotEquals(localKeyAcc1, playlistKeyAcc1)
        assertNotEquals(playlistKeyAcc1, playlistKeyAcc2)
    }

    @Test
    fun progressUpdateOnlyUpdatesMatchingSectionRecord() {
        val localRecord = ListenSectionLastPlayed(
            section = LISTEN_SECTION_KEY_LOCAL,
            itemId = "local:track-1",
            title = "Local Song",
            durationMs = 240_000L,
        )
        val playlistRecord = ListenSectionLastPlayed(
            section = LISTEN_SECTION_KEY_PLAYLISTS,
            itemId = "BV1abc123",
            cid = 99L,
            title = "Bili Track",
            durationMs = 300_000L,
        )

        // Playing the local track updates only the local record, never the playlist record.
        val updatedLocal = resolveListenSectionLastPlayedProgressUpdate(
            existing = localRecord,
            playingItemId = "local:track-1",
            playingCid = 0L,
            positionMs = 83_000L,
            durationMs = 240_000L,
            savedAtMs = 1_000L,
        )
        assertEquals(83_000L, updatedLocal?.positionMs)
        assertNull(
            resolveListenSectionLastPlayedProgressUpdate(
                existing = playlistRecord,
                playingItemId = "local:track-1",
                playingCid = 0L,
                positionMs = 83_000L,
                durationMs = 240_000L,
                savedAtMs = 1_000L,
            )
        )

        // Playing a different cid for the same bvid does not overwrite another part's progress.
        assertNull(
            resolveListenSectionLastPlayedProgressUpdate(
                existing = playlistRecord,
                playingItemId = "BV1abc123",
                playingCid = 100L,
                positionMs = 50_000L,
                durationMs = 300_000L,
                savedAtMs = 2_000L,
            )
        )
    }

    @Test
    fun visibilityHidesDuplicateNowPlayingItemAndFormatsProgressSubtitle() {
        val record = ListenSectionLastPlayed(
            section = LISTEN_SECTION_KEY_PLAYLISTS,
            itemId = "BV1abc123",
            title = "Night Drive",
            subtitle = "My Favorites",
            positionMs = 83_000L,
            durationMs = 255_000L,
        )
        assertTrue(shouldShowListenSectionLastPlayedCard(record, nowPlayingBvid = null))
        assertTrue(shouldShowListenSectionLastPlayedCard(record, nowPlayingBvid = "local:track-1"))
        assertFalse(shouldShowListenSectionLastPlayedCard(record, nowPlayingBvid = "BV1abc123"))
        assertFalse(shouldShowListenSectionLastPlayedCard(null, nowPlayingBvid = null))

        assertEquals(
            "My Favorites · 上次听到 01:23 / 04:15",
            formatListenSectionLastPlayedSubtitle(record),
        )
        assertEquals(
            "My Favorites",
            formatListenSectionLastPlayedSubtitle(record.copy(positionMs = 0L)),
        )
    }
}
