package com.android.purebilibili.feature.video

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.purebilibili.feature.video.ui.gesture.TwoFingerSpeedGestureMode
import com.android.purebilibili.feature.video.ui.gesture.detectEdgeSafeDragGestures
import com.android.purebilibili.feature.video.ui.section.VideoPlayerMultiTouchCallbacks
import com.android.purebilibili.feature.video.ui.section.videoPlayerMultiTouchGestures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlayerZoomGestureUiRegressionTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun pinchAndPanKeepPlaybackDragAvailableAfterBothFingersAreReleased() {
        lateinit var player: ExoPlayer
        rule.runOnIdle { player = ExoPlayer.Builder(ApplicationProvider.getApplicationContext()).build() }
        try {
            var scale = 1f
            var panX = 0f
            var panY = 0f
            var multiTouchActive = false
            var playbackDragStarts = 0
            var speedFeedbackCount = 0
            rule.setContent {
                Box(
                    modifier = Modifier
                        .size(240.dp)
                        .testTag("player-viewport")
                        .videoPlayerMultiTouchGestures(
                            currentPlaybackIdentity = "video",
                            player = player,
                            isFullscreen = true,
                            isInPipMode = false,
                            isScreenLocked = false,
                            twoFingerSpeedMode = TwoFingerSpeedGestureMode.Horizontal,
                            playbackSpeedOptions = listOf(1f, 1.5f, 2f),
                            isPortraitFullscreen = false,
                            callbacks = VideoPlayerMultiTouchCallbacks(
                                getScale = { scale },
                                setScale = { scale = it },
                                getPanX = { panX },
                                setPanX = { panX = it },
                                getPanY = { panY },
                                setPanY = { panY = it },
                                setMultiTouchActive = { multiTouchActive = it },
                                isLongPressing = { false },
                                onFinishLongPress = {},
                                isVerticalVideo = { false },
                                getCurrentAudioQuality = { 0 },
                                onHideControlsAndGesture = {},
                                onApplyPlaybackSpeed = { player.setPlaybackSpeed(it) },
                                onShowTwoFingerSpeedFeedback = { speedFeedbackCount++ },
                                isTwoFingerChapterSkipEnabled = { false },
                                getViewPoints = { emptyList() },
                                onChapterSeek = { _, _ -> },
                                isPinchZoomSnapAndBadgeEnabled = { false },
                                onZoomSnappedToFill = {},
                            ),
                        )
                        .pointerInput(Unit) {
                            detectEdgeSafeDragGestures(
                                onDragStart = { playbackDragStarts++ },
                                onDrag = { _, _ -> },
                            )
                        },
                )
            }
            val viewport = rule.onNodeWithTag("player-viewport")
            viewport.performTouchInput {
                val start = Offset(width * 0.15f, 0f)
                val end = Offset(width * 0.30f, 0f)
                down(0, center - start)
                down(1, center + start)
                updatePointerTo(0, center - end)
                updatePointerTo(1, center + end)
                move()
                up(1)
                moveTo(0, center)
            }
            rule.runOnIdle { assertTrue(multiTouchActive) }
            viewport.performTouchInput { up(0) }
            val zoomedScale = rule.runOnIdle {
                assertTrue(scale > 1.5f)
                assertEquals(0, playbackDragStarts)
                scale
            }
            viewport.performTouchInput {
                val span = Offset(width * 0.15f, 0f)
                val pan = Offset(width * 0.25f, 0f)
                down(0, center - span)
                down(1, center + span)
                updatePointerTo(0, center - span + pan)
                updatePointerTo(1, center + span + pan)
                move()
                up(1)
                up(0)
            }
            val zoomedPanX = rule.runOnIdle {
                assertEquals(zoomedScale, scale, 0.001f)
                assertTrue(panX > 0f)
                assertEquals(0, speedFeedbackCount)
                assertEquals(0, playbackDragStarts)
                assertFalse(multiTouchActive)
                panX
            }

            viewport.performTouchInput { swipeRight() }
            rule.runOnIdle {
                assertEquals(1, playbackDragStarts)
                assertEquals(zoomedPanX, panX, 0.001f)
                assertEquals(zoomedScale, scale, 0.001f)
            }
        } finally {
            rule.runOnIdle { player.release() }
        }
    }
}
