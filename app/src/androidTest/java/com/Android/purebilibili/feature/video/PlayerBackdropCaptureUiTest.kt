package com.android.purebilibili.feature.video

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed
import com.android.purebilibili.core.ui.blur.LocalFoldableChromeBackdropPaused
import com.android.purebilibili.core.ui.liquidglass.policy.GlassQualityTier
import com.android.purebilibili.core.ui.liquidglass.policy.LocalGlassQualityTier
import com.android.purebilibili.feature.video.ui.section.LocalStagePageBackdropOutlet
import com.android.purebilibili.feature.video.ui.section.PlayerPageBackdropCapture
import com.android.purebilibili.feature.video.ui.section.PlayerPageBackdropCaptureEffect
import com.android.purebilibili.feature.video.ui.section.PlayerPageBackdropOutlet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class PlayerBackdropCaptureUiTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun gestureExitKeepsCaptureUntilDisposalAndReopeningRequiresAFreshSurfaceFrame() {
        assumeTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
        val capture = PlayerPageBackdropCapture()
        val controls = mutableStateOf(true)
        val tier = mutableStateOf(GlassQualityTier.T3_FULL)
        rule.setContent {
            CompositionLocalProvider(
                LocalGlassQualityTier provides tier,
                LocalChromeBackdropRecordingAllowed provides true,
                LocalFoldableChromeBackdropPaused provides false,
            ) {
                PlayerPageBackdropCaptureEffect(
                    capture = capture,
                    glassSupported = true,
                    visualWorkActive = true,
                    miniMode = false,
                    overlaysSuppressed = false,
                    requestCapture = { controls.value },
                    hasTextureView = { false },
                )
            }
        }
        val first = rule.runOnIdle { requireNotNull(capture.surfaceFrame) }
        rule.runOnIdle {
            capture.gestureGlassVisible.value = true
            controls.value = false
        }
        rule.runOnIdle {
            assertTrue(first === capture.surfaceFrame)
            capture.gestureGlassVisible.value = false
        }
        rule.runOnIdle {
            assertNull(capture.activePage)
            capture.gestureGlassVisible.value = true
        }
        rule.runOnIdle {
            assertNotSame(first, requireNotNull(capture.surfaceFrame))
            assertNull(capture.readyBackdrop)
            tier.value = GlassQualityTier.T0_SAFE
        }
        rule.runOnIdle { assertNull(capture.activePage) }
    }

    @Test
    fun recordingPausesWithoutHidingThePlayerOrTheStageActions() {
        assumeTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
        val capture = PlayerPageBackdropCapture()
        val outlet = PlayerPageBackdropOutlet()
        val tier = mutableStateOf(GlassQualityTier.T3_FULL)
        val exposed = mutableStateOf(true)
        val folding = mutableStateOf(false)
        val glass = mutableStateOf(true)
        rule.setContent {
            CompositionLocalProvider(
                LocalStagePageBackdropOutlet provides outlet,
                LocalGlassQualityTier provides tier,
                LocalChromeBackdropRecordingAllowed provides exposed.value,
                LocalFoldableChromeBackdropPaused provides folding.value,
            ) {
                PlayerPageBackdropCaptureEffect(
                    capture = capture,
                    glassSupported = glass.value,
                    visualWorkActive = true,
                    miniMode = false,
                    overlaysSuppressed = false,
                    requestCapture = { true },
                    hasTextureView = { true },
                )
                Box(Modifier.size(64.dp).testTag("media").then(capture.videoModifier).background(Color.Blue))
            }
        }

        fun checkRecording(expected: Boolean) {
            rule.waitForIdle()
            val pixels = rule.onNodeWithTag("media").captureToImage().toPixelMap()
            assertTrue(pixels[pixels.width / 2, pixels.height / 2].blue > 0.95f)
            rule.runOnIdle {
                assertTrue(outlet.visible)
                assertEquals(expected, capture.readyBackdrop != null)
                assertEquals(expected, outlet.backdrop != null)
                if (!expected) assertNull(capture.activePage)
            }
        }

        checkRecording(true)
        rule.runOnIdle { tier.value = GlassQualityTier.T0_SAFE }
        checkRecording(false)
        rule.runOnIdle { tier.value = GlassQualityTier.T1_LIGHT }
        checkRecording(true)
        rule.runOnIdle { folding.value = true }
        checkRecording(false)
        rule.runOnIdle { folding.value = false; exposed.value = false }
        checkRecording(false)
        rule.runOnIdle { exposed.value = true }
        checkRecording(true)
        rule.runOnIdle { glass.value = false }
        checkRecording(false)
    }
}
