package com.android.purebilibili.feature.audio.screen

import com.android.purebilibili.core.store.SettingsManager
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MusicMoreMenuGroupingPolicyTest {

    @Test
    fun `style support filter hides album-only controls in podcast mode and podcast-only controls in album mode`() {
        assertTrue(isMusicMoreMenuEntrySupportedForStyle(MusicMoreMenuEntry.COVER_STYLE, SettingsManager.MusicPlayerUiStyle.ALBUM))
        assertTrue(isMusicMoreMenuEntrySupportedForStyle(MusicMoreMenuEntry.TITLE_COLLAPSE, SettingsManager.MusicPlayerUiStyle.ALBUM))
        assertFalse(isMusicMoreMenuEntrySupportedForStyle(MusicMoreMenuEntry.PODCAST_VIDEO_PREVIEW, SettingsManager.MusicPlayerUiStyle.ALBUM))
        assertFalse(isMusicMoreMenuEntrySupportedForStyle(MusicMoreMenuEntry.PODCAST_CARD_SUBTITLE_OVERLAY, SettingsManager.MusicPlayerUiStyle.ALBUM))

        assertFalse(isMusicMoreMenuEntrySupportedForStyle(MusicMoreMenuEntry.COVER_STYLE, SettingsManager.MusicPlayerUiStyle.PODCAST))
        assertFalse(isMusicMoreMenuEntrySupportedForStyle(MusicMoreMenuEntry.TITLE_COLLAPSE, SettingsManager.MusicPlayerUiStyle.PODCAST))
        assertTrue(isMusicMoreMenuEntrySupportedForStyle(MusicMoreMenuEntry.PODCAST_VIDEO_PREVIEW, SettingsManager.MusicPlayerUiStyle.PODCAST))
        assertTrue(isMusicMoreMenuEntrySupportedForStyle(MusicMoreMenuEntry.PODCAST_CARD_SUBTITLE_OVERLAY, SettingsManager.MusicPlayerUiStyle.PODCAST))

        assertTrue(isMusicMoreMenuEntrySupportedForStyle(MusicMoreMenuEntry.SPEED, SettingsManager.MusicPlayerUiStyle.ALBUM))
        assertTrue(isMusicMoreMenuEntrySupportedForStyle(MusicMoreMenuEntry.SPEED, SettingsManager.MusicPlayerUiStyle.PODCAST))

        assertFalse(isMusicMoreMenuEntrySupportedForStyle(MusicMoreMenuEntry.COVER_STYLE, SettingsManager.MusicPlayerUiStyle.LYRICS_ONLY))
        assertFalse(isMusicMoreMenuEntrySupportedForStyle(MusicMoreMenuEntry.TITLE_COLLAPSE, SettingsManager.MusicPlayerUiStyle.LYRICS_ONLY))
        assertFalse(isMusicMoreMenuEntrySupportedForStyle(MusicMoreMenuEntry.PODCAST_VIDEO_PREVIEW, SettingsManager.MusicPlayerUiStyle.LYRICS_ONLY))
        assertFalse(isMusicMoreMenuEntrySupportedForStyle(MusicMoreMenuEntry.PODCAST_CARD_SUBTITLE_OVERLAY, SettingsManager.MusicPlayerUiStyle.LYRICS_ONLY))
        assertTrue(isMusicMoreMenuEntrySupportedForStyle(MusicMoreMenuEntry.LYRICS_STYLE, SettingsManager.MusicPlayerUiStyle.LYRICS_ONLY))
        assertTrue(isMusicMoreMenuEntrySupportedForStyle(MusicMoreMenuEntry.SPEED, SettingsManager.MusicPlayerUiStyle.LYRICS_ONLY))
    }

    @Test
    fun `default entries group into playback appearance and tools without empty groups`() {
        val sections = resolveMusicMoreMenuSections(
            entries = listOf(
                MusicMoreMenuEntry.SPEED,
                MusicMoreMenuEntry.SHARE,
                MusicMoreMenuEntry.PODCAST_VIDEO_PREVIEW,
                MusicMoreMenuEntry.SLEEP_TIMER,
            ),
            hasCustomOrder = false,
        )

        assertEquals(
            listOf(
                MusicMoreMenuGroup.PLAYBACK,
                MusicMoreMenuGroup.APPEARANCE,
                MusicMoreMenuGroup.TOOLS,
            ),
            sections.map { it.group },
        )
        assertEquals(
            listOf(MusicMoreMenuEntry.SPEED, MusicMoreMenuEntry.SLEEP_TIMER),
            sections[0].entries,
        )
        assertEquals(
            listOf(MusicMoreMenuEntry.PODCAST_VIDEO_PREVIEW),
            sections[1].entries,
        )
        assertEquals(
            listOf(MusicMoreMenuEntry.SHARE),
            sections[2].entries,
        )
    }

    @Test
    fun `custom user order preserves flat ordering without regrouping`() {
        val customEntries = listOf(
            MusicMoreMenuEntry.SHARE,
            MusicMoreMenuEntry.SPEED,
            MusicMoreMenuEntry.THEME_COLOR,
        )
        val sections = resolveMusicMoreMenuSections(
            entries = customEntries,
            hasCustomOrder = true,
        )

        assertEquals(1, sections.size)
        assertEquals(null, sections.first().group)
        assertEquals(customEntries, sections.first().entries)
    }
}
