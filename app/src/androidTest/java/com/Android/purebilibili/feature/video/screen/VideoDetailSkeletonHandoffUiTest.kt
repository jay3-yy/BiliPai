package com.android.purebilibili.feature.video.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class VideoDetailSkeletonHandoffUiTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun skeletonTracksThePlayerWithoutReversingWhenTheInlineLayoutRetargets() {
        val targetHeight = mutableStateOf(100.dp)
        val useLayoutWidth = mutableStateOf(true)
        rule.setContent {
            CompositionLocalProvider(LocalComponentMotionEnabled provides true) {
                val collapse = remember {
                    InlinePlayerCollapseMotion(mutableStateOf(0f), targetHeight)
                }
                val displayedHeight = rememberVideoDetailInlineExpandedHeight(
                    bvid = "video",
                    targetHeight = targetHeight.value,
                    defaultPreviewHeight = 100.dp,
                )
                val inlineHeight = rememberPhoneInlinePlayerHeight(
                    collapseMotion = collapse,
                    topInset = 0.dp,
                    theaterActive = false,
                    expandForSharedReturn = false,
                    windowHeightDp = 240f,
                    targetExpandedHeight = targetHeight.value,
                    displayedExpandedHeight = displayedHeight,
                )
                Column(Modifier.size(width = 180.dp, height = 240.dp)) {
                    Box(
                        Modifier.fillMaxWidth().continuousPlayerViewportHeight(
                            progressProvider = { 0f },
                            inlineHeightProvider = { inlineHeight.value },
                            fullscreenHeight = 240.dp,
                            enabled = false,
                            preferLayoutWidthInline = useLayoutWidth.value,
                            inlineVideoAspectRatioProvider = { 180f / displayedHeight.value.value },
                        ),
                    )
                    Box(Modifier.size(20.dp).testTag("skeleton-top"))
                }
            }
        }
        fun skeletonTop() = rule.onNodeWithTag("skeleton-top").fetchSemanticsNode().boundsInRoot.top
        val initialTop = skeletonTop()
        rule.mainClock.autoAdvance = false
        rule.runOnIdle { targetHeight.value = 155.dp }
        val positions = mutableListOf(initialTop)
        repeat(5) {
            rule.mainClock.advanceTimeByFrame()
            positions += skeletonTop()
        }
        val firstTarget = initialTop + with(rule.density) { 55.dp.toPx() }
        assertTrue("The viewport should be moving before it changes layout", positions.last() in initialTop..firstTarget)
        rule.runOnIdle {
            useLayoutWidth.value = false
            targetHeight.value = 185.dp
        }
        repeat(14) {
            rule.mainClock.advanceTimeByFrame()
            positions += skeletonTop()
        }

        assertTrue(
            "Skeleton moved upward during an expansion: $positions",
            positions.zipWithNext().all { (before, after) -> after >= before },
        )
        assertEquals(with(rule.density) { 85.dp.toPx() }, positions.last() - initialTop, 1f)
    }

    @Test
    fun seededDetailsWaitBehindStaticSkeletonWithoutAnExtraRevealOnRelease() {
        val entryReady = mutableStateOf(false)
        rule.setContent {
            MaterialTheme {
                VideoDetailSkeletonHandoff(
                    identity = "video",
                    ready = true,
                    loading = false,
                    entryContentReady = entryReady.value,
                    modifier = Modifier.size(200.dp),
                    skeleton = { Box(Modifier.size(100.dp).testTag("skeleton")) },
                    content = { Box(Modifier.size(100.dp).testTag("content")) },
                )
            }
        }
        rule.onNodeWithTag("skeleton").assertIsDisplayed()
        rule.onNodeWithTag("content").assertDoesNotExist()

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
