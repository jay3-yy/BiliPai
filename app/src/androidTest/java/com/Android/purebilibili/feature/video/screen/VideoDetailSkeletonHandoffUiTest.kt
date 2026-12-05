package com.android.purebilibili.feature.video.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.android.purebilibili.feature.video.ui.components.LocalVideoSkeletonAnimationAllowed
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class VideoDetailSkeletonHandoffUiTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun seededDetailsWaitBehindStaticSkeletonWithoutAnExtraRevealOnRelease() {
        val entryReady = mutableStateOf(false)
        var skeletonAnimationAllowed = true
        rule.setContent {
            MaterialTheme {
                VideoDetailSkeletonHandoff(
                    identity = "video",
                    ready = true,
                    loading = false,
                    entryContentReady = entryReady.value,
                    modifier = Modifier.size(200.dp),
                    skeleton = {
                        val allowed = LocalVideoSkeletonAnimationAllowed.current
                        SideEffect { skeletonAnimationAllowed = allowed }
                        Box(Modifier.size(100.dp).testTag("skeleton"))
                    },
                    content = { Box(Modifier.size(100.dp).testTag("content")) },
                )
            }
        }
        rule.onNodeWithTag("skeleton").assertIsDisplayed()
        rule.onNodeWithTag("content").assertDoesNotExist()
        rule.runOnIdle { assertFalse(skeletonAnimationAllowed) }

        rule.mainClock.autoAdvance = false
        rule.runOnIdle { entryReady.value = true }
        rule.mainClock.advanceTimeByFrame()
        rule.onNodeWithTag("content").assertIsDisplayed()
        rule.onNodeWithTag("skeleton").assertDoesNotExist()
    }

    @Test
    fun detailsArrivingBeforeEntryPermissionNeverLeaveAnEmptyPane() {
        val detailsReady = mutableStateOf(false)
        val entryReady = mutableStateOf(false)
        rule.setContent {
            MaterialTheme {
                VideoDetailSkeletonHandoff(
                    identity = "video",
                    ready = detailsReady.value,
                    loading = !detailsReady.value,
                    entryContentReady = entryReady.value,
                    modifier = Modifier.size(200.dp),
                    skeleton = { Box(Modifier.size(100.dp).testTag("skeleton")) },
                    content = { Box(Modifier.size(100.dp).testTag("content")) },
                )
            }
        }
        rule.onNodeWithTag("skeleton").assertIsDisplayed()
        rule.runOnIdle { detailsReady.value = true }
        rule.onNodeWithTag("skeleton").assertIsDisplayed()
        rule.onNodeWithTag("content").assertDoesNotExist()

        rule.runOnIdle { entryReady.value = true }
        rule.onNodeWithTag("content").assertIsDisplayed()
        rule.onNodeWithTag("skeleton").assertDoesNotExist()
    }

    @Test
    fun paneBackingDoesNotShowThroughWhileLateContentFadesIn() {
        val ready = mutableStateOf(false)
        rule.setContent {
            MaterialTheme {
                VideoDetailSkeletonHandoff(
                    identity = "video",
                    ready = ready.value,
                    loading = !ready.value,
                    modifier = Modifier.size(100.dp).background(Color.Red).testTag("pane"),
                    skeleton = { Box(Modifier.fillMaxSize().background(Color.Blue)) },
                    content = { Box(Modifier.fillMaxSize().background(Color.Blue)) },
                )
            }
        }

        rule.mainClock.autoAdvance = false
        rule.runOnIdle { ready.value = true }
        repeat(12) {
            rule.mainClock.advanceTimeByFrame()
            val pixels = rule.onNodeWithTag("pane").captureToImage().toPixelMap()
            val center = pixels[pixels.width / 2, pixels.height / 2]
            assertTrue("Pane backing showed through: $center", center.red < 0.05f && center.blue > 0.95f)
        }
    }
}
