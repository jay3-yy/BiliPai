package com.android.purebilibili.data.repository

import com.android.purebilibili.data.model.response.WatchLaterItem
import com.android.purebilibili.data.model.response.FavFolder
import com.android.purebilibili.data.model.response.FavFolderSource
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WatchLaterStatusPolicyTest {
    @Test
    fun destinationOnlyMatchesOwnedFolderOfCurrentAccountByMediaId() {
        val folder = FavFolder(id = 42, fid = 99, mid = 7)
        assertTrue(folder.matchesWatchLaterDestination(7, 42))
        assertFalse(folder.matchesWatchLaterDestination(7, 99))
        assertTrue(folder.copy(id = 0).matchesWatchLaterDestination(7, 99))
        assertFalse(folder.matchesWatchLaterDestination(8, 42))
        assertFalse(folder.matchesWatchLaterDestination(null, 42))
        assertFalse(folder.copy(source = FavFolderSource.SUBSCRIBED).matchesWatchLaterDestination(7, 42))
    }


    @Test
    fun `watch later status matches the current aid from server items`() {
        assertTrue(isWatchLaterAid(listOf(WatchLaterItem(aid = 42L)), 42L))
        assertFalse(isWatchLaterAid(listOf(WatchLaterItem(aid = 41L)), 42L))
    }
}
