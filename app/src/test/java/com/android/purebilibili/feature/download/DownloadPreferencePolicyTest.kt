package com.android.purebilibili.feature.download

import com.android.purebilibili.core.store.DownloadPreferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DownloadPreferencePolicyTest {
    @Test
    fun noRememberedQuality_keepsExistingDefault() {
        assertEquals(80, resolvePreferredDownloadQuality(listOf(120, 80, 64), null, 80))
    }

    @Test
    fun availableRememberedQuality_isSelectedRegardlessOfListOrder() {
        assertEquals(80, resolvePreferredDownloadQuality(listOf(64, 120, 80), 80, 120))
    }

    @Test
    fun unavailableRememberedQuality_usesHighestAvailableAtOrBelowPreference() {
        assertEquals(64, resolvePreferredDownloadQuality(listOf(32, 120, 64), 80, 120))
    }

    @Test
    fun allQualitiesExceedPreference_usesLowestAvailable() {
        assertEquals(64, resolvePreferredDownloadQuality(listOf(120, 80, 64), 32, 120))
    }

    @Test
    fun rememberedSelection_restoresDanmakuDisabled() {
        val state = DownloadPreferenceState(
            DownloadPreferences(rememberSelection = true, quality = 80, includeDanmaku = false),
            initialQuality = 80,
        )
        assertTrue(state.rememberSelection)
        assertFalse(state.includeDanmaku)
        assertEquals(80, state.selectedQuality)
    }

    @Test
    fun rememberedAudio_isRestoredWhenOffered() {
        assertEquals(
            BATCH_DOWNLOAD_AUDIO_QUALITY_ID,
            resolvePreferredDownloadQuality(listOf(120, 80, BATCH_DOWNLOAD_AUDIO_QUALITY_ID), 0, 80),
        )
    }

    @Test
    fun rememberedVideoQuality_ignoresAudioOptionWhenFallingBack() {
        assertEquals(64, resolvePreferredDownloadQuality(listOf(120, 80, 64, 0), 32, 120))
        assertEquals(80, resolvePreferredDownloadQuality(listOf(0, 64, 120, 80), 80, 120))
    }

    @Test
    fun appendBatchAudioOption_addsAudioLastWithoutDuplicating() {
        val withAudio = appendBatchAudioDownloadOption(listOf(80 to "1080P", 64 to "720P"), "音频")
        assertEquals(listOf(80 to "1080P", 64 to "720P", 0 to "音频"), withAudio)
        assertEquals(withAudio, appendBatchAudioDownloadOption(withAudio, "音频"))
    }

    @Test
    fun memoryDisabled_keepsOriginalDanmakuDefault() {
        val state = DownloadPreferenceState(
            DownloadPreferences(rememberSelection = false, includeDanmaku = false),
            initialQuality = 120,
        )
        assertFalse(state.rememberSelection)
        assertTrue(state.includeDanmaku)
    }

    @Test
    fun alignQualitySelection_realignsWhenCurrentSelectionDisappears() {
        val state = DownloadPreferenceState(
            DownloadPreferences(rememberSelection = true, quality = 80),
            initialQuality = 120,
        )
        state.alignQualitySelection(availableQualities = listOf(80, 64, 32), fallbackQuality = 64)
        assertEquals(80, state.selectedQuality)

        state.alignQualitySelection(availableQualities = listOf(80, 64), fallbackQuality = 64)
        assertEquals(80, state.selectedQuality)
    }
}
