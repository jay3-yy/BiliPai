package com.android.purebilibili.danmaku.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DanmakuDisplayRefreshTest {
    private val fullHd60 = DisplayRefreshMode(modeId = 1, refreshRateHz = 60f, width = 1080, height = 2340)
    private val fullHd120 = DisplayRefreshMode(modeId = 2, refreshRateHz = 120f, width = 1080, height = 2340)
    private val quadHd60 = DisplayRefreshMode(modeId = 3, refreshRateHz = 60f, width = 1440, height = 3088)

    @Test
    fun `auto mode pins the highest refresh rate of the active resolution`() {
        assertEquals(
            120f,
            resolvePinnedDisplayRefreshRateHz(
                activeMode = fullHd120,
                supportedModes = listOf(fullHd60, fullHd120, quadHd60),
                preferredDisplayModeId = 0,
            ),
        )
        assertEquals(
            60f,
            resolvePinnedDisplayRefreshRateHz(
                activeMode = quadHd60,
                supportedModes = listOf(fullHd60, fullHd120, quadHd60),
                preferredDisplayModeId = 0,
            ),
        )
    }

    @Test
    fun `explicit display mode keeps the locked refresh rate`() {
        assertEquals(
            60f,
            resolvePinnedDisplayRefreshRateHz(
                activeMode = fullHd60,
                supportedModes = listOf(fullHd60, fullHd120),
                preferredDisplayModeId = fullHd60.modeId,
            ),
        )
    }

    @Test
    fun `unknown display does not invent a refresh rate`() {
        assertEquals(
            0f,
            resolvePinnedDisplayRefreshRateHz(
                activeMode = null,
                supportedModes = emptyList(),
                preferredDisplayModeId = 0,
            ),
        )
    }

    @Test
    fun `auto and smooth default to peak without load or density limits`() {
        assertEquals(120f, resolveDanmakuPlaybackRefreshRateHz(120f))
        assertEquals(120f, resolveDanmakuPlaybackRefreshRateHz(120f, DanmakuRefreshPreference.SMOOTH))
        assertEquals(60f, resolveDanmakuPlaybackRefreshRateHz(60f))
        assertEquals(0f, resolveDanmakuPlaybackRefreshRateHz(0f))
        assertTrue(shouldForceDanmakuRefreshSwitch(120f))
        assertFalse(shouldForceDanmakuRefreshSwitch(60f))
    }

    @Test
    fun `only auto steps down for sparse comments and sustained load`() {
        fun target(preference: DanmakuRefreshPreference, load: Boolean, has90: Boolean) =
            resolveDanmakuPlaybackRefreshRateHz(120f, preference, load, sparseDanmaku = true, supports90Hz = has90)

        assertEquals(90f, target(DanmakuRefreshPreference.AUTO, false, true))
        assertEquals(120f, target(DanmakuRefreshPreference.AUTO, false, false))
        assertEquals(60f, target(DanmakuRefreshPreference.AUTO, true, true))
        assertEquals(120f, target(DanmakuRefreshPreference.SMOOTH, true, true))
        assertEquals(60f, target(DanmakuRefreshPreference.POWER_SAVING, false, true))
    }

    @Test
    fun `power saving stays at 60Hz and a 60Hz panel cannot invent 120Hz`() {
        assertEquals(60f, resolveDanmakuPlaybackRefreshRateHz(120f, DanmakuRefreshPreference.POWER_SAVING))
        assertEquals(60f, resolveDanmakuPlaybackRefreshRateHz(60f, DanmakuRefreshPreference.SMOOTH))
    }

    @Test
    fun `locked rates vote at least so a 60Hz choice does not pull against 120Hz`() {
        assertEquals(
            DanmakuFrameRateVote.AT_LEAST,
            resolveDanmakuFrameRateVote(60f, 120f, atLeastSupported = true),
        )
        assertEquals(
            DanmakuFrameRateVote.AT_LEAST,
            resolveDanmakuFrameRateVote(120f, 120f, atLeastSupported = true),
        )
        assertEquals(
            DanmakuFrameRateVote.DEFAULT,
            resolveDanmakuFrameRateVote(60f, 120f, atLeastSupported = false),
        )
        assertEquals(
            DanmakuFrameRateVote.EXACT,
            resolveDanmakuFrameRateVote(120f, 120f, atLeastSupported = false),
        )
        assertEquals(
            DanmakuFrameRateVote.DEFAULT,
            resolveDanmakuFrameRateVote(30f, 120f, atLeastSupported = true),
        )
    }

    @Test
    fun `playback display mode follows the target and keeps a user lock`() {
        val landscape60 = DisplayRefreshMode(modeId = 4, refreshRateHz = 60f, width = 2340, height = 1080)
        assertEquals(
            120f,
            resolvePinnedDisplayRefreshRateHz(
                activeMode = landscape60,
                supportedModes = listOf(fullHd60, fullHd120, landscape60),
                preferredDisplayModeId = 0,
            ),
        )
        assertEquals(
            fullHd60.modeId,
            resolvePlaybackDisplayModeId(60f, fullHd120, listOf(fullHd60, fullHd120), userLockedModeId = 0),
        )
        assertEquals(
            fullHd120.modeId,
            resolvePlaybackDisplayModeId(120f, fullHd60, listOf(fullHd60, fullHd120), userLockedModeId = 0),
        )
        assertEquals(
            fullHd120.modeId,
            resolvePlaybackDisplayModeId(120f, landscape60, listOf(fullHd60, fullHd120, landscape60), userLockedModeId = 0),
        )
        assertEquals(
            0,
            resolvePlaybackDisplayModeId(60f, fullHd120, listOf(fullHd60, fullHd120), userLockedModeId = fullHd120.modeId),
        )
    }

    @Test
    fun `video frame rate keeps the last positive reading through jitter and gaps`() {
        assertEquals(24f, stabilizeVideoFrameRateHz(previousHz = 24f, nextHz = 0f))
        assertEquals(24f, stabilizeVideoFrameRateHz(previousHz = 24f, nextHz = 23.976f))
        assertEquals(25f, stabilizeVideoFrameRateHz(previousHz = 24f, nextHz = 25f))
        assertEquals(60f, stabilizeVideoFrameRateHz(previousHz = 30f, nextHz = 60f))
        assertEquals(24f, stabilizeVideoFrameRateHz(previousHz = 0f, nextHz = 24f))
    }

    @Test
    fun `loaded auto display mode ignores a leftover window mode`() {
        assertEquals(
            0,
            resolveEffectiveUserDisplayModeId(
                settingsLoaded = true,
                settingsModeId = 0,
                windowModeId = 2,
                windowModeIsPlaybackOverride = false,
            ),
        )
        assertEquals(
            4,
            resolveEffectiveUserDisplayModeId(
                settingsLoaded = true,
                settingsModeId = 4,
                windowModeId = 2,
                windowModeIsPlaybackOverride = false,
            ),
        )
        assertEquals(
            2,
            resolveEffectiveUserDisplayModeId(
                settingsLoaded = false,
                settingsModeId = 0,
                windowModeId = 2,
                windowModeIsPlaybackOverride = false,
            ),
        )
        assertEquals(
            0,
            resolveEffectiveUserDisplayModeId(
                settingsLoaded = false,
                settingsModeId = 0,
                windowModeId = 2,
                windowModeIsPlaybackOverride = true,
            ),
        )
    }

    @Test
    fun `floor and peak votes lock against divisor drops while thermal 30Hz does not`() {
        assertTrue(shouldLockDanmakuRefreshRate(targetFrameRateHz = 60f, pinnedDisplayRefreshRateHz = 120f))
        assertTrue(shouldLockDanmakuRefreshRate(targetFrameRateHz = 120f, pinnedDisplayRefreshRateHz = 120f))
        assertFalse(shouldLockDanmakuRefreshRate(targetFrameRateHz = 30f, pinnedDisplayRefreshRateHz = 120f))
        assertFalse(shouldLockDanmakuRefreshRate(targetFrameRateHz = 0f, pinnedDisplayRefreshRateHz = 120f))
    }
}
