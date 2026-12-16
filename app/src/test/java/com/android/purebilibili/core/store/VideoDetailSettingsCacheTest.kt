package com.android.purebilibili.core.store

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.mutablePreferencesOf
import com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class VideoDetailSettingsCacheTest {
    @Test
    fun warmEntryReusesSettingsAndTracksEditsWithoutAnOpenPage() = runTest {
        val source = MutableStateFlow<Preferences>(emptyPreferences())
        val cache = VideoDetailSettingsCache()
        cache.start(backgroundScope, source)
        assertNull(cache.header.value)
        runCurrent()
        val original = requireNotNull(cache.header.value)
        assertTrue(original.showNote)

        cache.start(backgroundScope, source)
        assertSame(original, cache.header.value)
        runCurrent()
        assertEquals(1, source.subscriptionCount.value)

        source.value = mutablePreferencesOf(
            SettingsManager.KEY_VIDEO_NOTE_ENABLED to false,
            SettingsManager.KEY_SHOW_DETAIL_RELATED_VIDEOS to false,
            SettingsManager.KEY_SHOW_ONLINE_COUNT to true,
            DanmakuSettingsStore.KEY_DANMAKU_ENABLED to false,
        )
        runCurrent()
        val updated = requireNotNull(cache.header.value)
        assertFalse(updated.showNote)
        assertFalse(updated.showRelatedVideos)
        assertFalse(updated.danmakuEnabled)
        assertTrue(updated.showOnlineCount)
        assertTrue(requireNotNull(cache.player.value).overlay.showOnlineCount)

        source.value = emptyPreferences()
        runCurrent()
        assertEquals(original, cache.header.value)
        assertFalse(requireNotNull(cache.player.value).overlay.showOnlineCount)
    }
}
