package com.android.purebilibili.feature.video.screen

import android.content.pm.ActivityInfo
import com.android.purebilibili.core.util.AppDisplayContext
import com.android.purebilibili.core.util.AppDisplayNaturalOrientation
import com.android.purebilibili.core.util.AppFoldPosture
import com.android.purebilibili.core.util.AppFoldableDisplayRole
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AudioModeOrientationPolicyTest {

    @Test
    fun `portrait audio mode offers landscape`() {
        assertEquals("横屏", resolveAudioModeOrientationActionLabel(isLandscape = false))
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
            resolveAudioModeRequestedOrientation(isLandscape = false)
        )
    }

    @Test
    fun `landscape audio mode offers portrait`() {
        assertEquals("竖屏", resolveAudioModeOrientationActionLabel(isLandscape = true))
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
            resolveAudioModeRequestedOrientation(isLandscape = true)
        )
    }

    @Test
    fun `entering audio mode releases inherited portrait lock so foldable can unfold seamlessly`() {
        val coverContext = AppDisplayContext(
            currentWindowWidthDp = 393,
            currentWindowHeightDp = 852,
            foldableDisplayRole = AppFoldableDisplayRole.Cover,
            naturalOrientation = AppDisplayNaturalOrientation.Portrait,
        )
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED,
            resolveAudioModeEntryRequestedOrientation(
                currentRequestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
                displayContext = coverContext,
            )
        )
    }

    @Test
    fun `entering audio mode keeps explicit landscape orientation on standard display`() {
        val standardContext = AppDisplayContext(
            currentWindowWidthDp = 852,
            currentWindowHeightDp = 393,
            foldableDisplayRole = AppFoldableDisplayRole.Standard,
            naturalOrientation = AppDisplayNaturalOrientation.Portrait,
        )
        assertNull(
            resolveAudioModeEntryRequestedOrientation(
                currentRequestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
                displayContext = standardContext,
            )
        )
    }

    @Test
    fun `exiting audio mode after unfolding from cover to inner does not restore stale portrait lock`() {
        val innerContext = AppDisplayContext(
            currentWindowWidthDp = 768,
            currentWindowHeightDp = 840,
            foldableDisplayRole = AppFoldableDisplayRole.Inner,
            naturalOrientation = AppDisplayNaturalOrientation.Portrait,
        )
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED,
            resolveAudioModeExitRequestedOrientation(
                originalOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
                entryDisplayRole = AppFoldableDisplayRole.Cover,
                exitDisplayContext = innerContext,
            )
        )
    }

    @Test
    fun `exiting audio mode on same display role restores original orientation`() {
        val standardContext = AppDisplayContext(
            currentWindowWidthDp = 393,
            currentWindowHeightDp = 852,
            foldableDisplayRole = AppFoldableDisplayRole.Standard,
            naturalOrientation = AppDisplayNaturalOrientation.Portrait,
        )
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
            resolveAudioModeExitRequestedOrientation(
                originalOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
                entryDisplayRole = AppFoldableDisplayRole.Standard,
                exitDisplayContext = standardContext,
            )
        )
    }

    @Test
    fun `tabletop posture releases orientation on entry and exit`() {
        val tabletopContext = AppDisplayContext(
            currentWindowWidthDp = 768,
            currentWindowHeightDp = 840,
            foldableDisplayRole = AppFoldableDisplayRole.Inner,
            foldPosture = AppFoldPosture.Tabletop,
        )
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED,
            resolveAudioModeEntryRequestedOrientation(
                currentRequestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
                displayContext = tabletopContext,
            )
        )
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED,
            resolveAudioModeExitRequestedOrientation(
                originalOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
                entryDisplayRole = AppFoldableDisplayRole.Inner,
                exitDisplayContext = tabletopContext,
            )
        )
    }
}
