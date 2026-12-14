package com.android.purebilibili.feature.video.ui.section

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlayerPageBackdropPolicyTest {
    @Test
    fun losingRecordingPermissionStopsEvenAnExitFadeWithoutChangingTheSurface() {
        for (controls in listOf(false, true)) {
            for (fading in listOf(false, true)) {
                fun capture(allowed: Boolean) = shouldCapturePlayerPageBackdrop(
                    glassSupported = true,
                    controlsRequestCapture = controls,
                    controlsExitVisible = fading,
                    visualWorkActive = true,
                    miniMode = false,
                    overlaysSuppressed = false,
                    recordingAllowed = allowed,
                )
                assertFalse(capture(false))
                if (controls || fading) assertTrue(capture(true)) else assertFalse(capture(true))
            }
        }
        assertFalse(shouldUsePlayerPageTexture(hdr = false, existingTextureRequest = false))
    }

    @Test
    fun morphHidesGlassCaptureWithoutChangingTheRetainedVideoSurface() {
        assertFalse(shouldCapturePlayerPageBackdrop(true, true, true, true, false, true))
        assertTrue(shouldUsePlayerPageTexture(hdr = false, existingTextureRequest = true))
        // 取消返回，控制层可见时立刻恢复；普通淡出尾段仍允许采样。
        assertTrue(shouldCapturePlayerPageBackdrop(true, true, false, true, false, false))
        assertTrue(shouldCapturePlayerPageBackdrop(true, false, true, true, false, false))
        assertFalse(shouldCapturePlayerPageBackdrop(true, false, false, true, false, false))
    }

    @Test
    fun backgroundAndMiniPlayerCannotResumePageSampling() {
        assertFalse(shouldCapturePlayerPageBackdrop(true, true, true, false, false, false))
        assertFalse(shouldCapturePlayerPageBackdrop(true, true, true, true, true, false))
        assertFalse(shouldCapturePlayerPageBackdrop(false, true, true, true, false, false))
    }

    @Test
    fun onlySupportedPlayerSurfacesUsePageGlass() {
        fun supported(
            enabled: Boolean = true,
            fullscreen: Boolean = true,
            portrait: Boolean = false,
            hdr: Boolean = false,
            anime4k: Boolean = false,
            audio: Boolean = false,
            pip: Boolean = false,
            inline: Boolean = false,
        ) = supportsPlayerPageGlass(enabled, fullscreen, portrait, hdr, anime4k, audio, pip, inline)

        assertTrue(supported())
        assertTrue(supported(fullscreen = false, inline = true))
        assertFalse(supported(fullscreen = false, inline = true, enabled = false))
        assertFalse(supported(fullscreen = false, inline = true, hdr = true))
        assertTrue(supported(fullscreen = false, inline = true, portrait = true))
        assertFalse(supported(enabled = false))
        assertFalse(supported(fullscreen = false))
        assertTrue(supported(portrait = true))
        assertFalse(supported(hdr = true))
        assertFalse(supported(anime4k = true))
        assertFalse(supported(audio = true))
        assertFalse(supported(pip = true))
    }

    @Test
    fun glassRecordingDoesNotRequireTextureOrWindowDanmaku() {
        assertTrue(shouldCapturePlayerPageBackdrop(true, true, false, true, false, false))
        val texture = shouldUsePlayerPageTexture(hdr = false, existingTextureRequest = false)
        assertFalse(texture)
        assertTrue(
            com.android.purebilibili.feature.video.danmaku.shouldUseIndependentDanmakuSurface(
                useTextureVideoSurface = texture,
                anime4kActive = false,
                isInPipMode = false,
                sdkInt = android.os.Build.VERSION_CODES.TIRAMISU,
                preferCompatibleTextureSurface = false,
            )
        )
        assertTrue(shouldUsePlayerPageTexture(hdr = false, existingTextureRequest = true))
        assertFalse(shouldUsePlayerPageTexture(hdr = true, existingTextureRequest = true))
    }

    @Test
    fun inWindowFullscreenKeepsSdrTextureWithPlayerGlassOff() {
        fun usesTexture(hdr: Boolean) = shouldUsePlayerPageTexture(
            hdr = hdr,
            existingTextureRequest = false,
            inWindowFullscreenHost = true,
        )

        assertTrue(usesTexture(hdr = false))
        assertFalse(usesTexture(hdr = true))
    }
}
